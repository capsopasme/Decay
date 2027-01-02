package io.github.capsopasme.decay.app;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.HashMap;

import io.github.capsopasme.decay.game.Gfx;
import io.github.capsopasme.decay.game.M;
import io.github.capsopasme.decay.game.Paints;
import io.github.capsopasme.decay.game.Shaders;
import io.github.capsopasme.decay.game.Tex;

/**
 * 极致性能 OpenGL ES 3.0 渲染后端（Adreno 740 TBDR 优化）：
 * - 全自动批处理（SOLID / TEX / PRIMITIVE / Text Atlas），每帧仅 ~25-45 次 Draw Call
 * - 静态 ROCK LRU 瓦片缓存（3072×2048，24 个 512×512 槽位 + 2px 接缝保护边），免除每帧 10 次噪声采样
 * - Early-Z 深度预通道，硬剔除实心山体背后的 SKY/VOID/CAVE/WATER/远山
 * - FILM 空心环快路径，跳过画面中心 ~38% 全透明像素
 * - 半分辨率可分离高斯模糊 + 动态层留白 + tightBounds（人物模糊仅处理约 15% 画面）
 * - Smoke 直传 GL_RG8，且仅在版本变化（60Hz）时上传
 * - Text LRU 货架图集，文字一次光栅化永久复用
 * - 零逐帧堆分配，流式 VBO/IBO 支持 orphaning，TBDR glInvalidateFramebuffer 跳过回写
 */
final class GlGfx implements Gfx {
    private static final String TAG = "DecayGL";

    private static final int MAX_STD_VERTS = 32768;
    private static final int MAX_PRIM_VERTS = 16384;
    private static final int MAX_INDICES = 98304;
    private static final int SLOTS = 36;
    private static final int FRAME_FENCES = 6;
    /** 离屏世界层渲染缩放（0.75 -> 1800x810，仍高于 720p 原生美术分辨率 12.5%，世界像素填充直降 44%，HUD 保持 100% 原生 2400x1080） */
    private static final float WORLD_SCALE = 0.75f;
    // 标准顶点: x, y, u, v (4 floats) + rgba8 (1 int) = 20 bytes; PRIMITIVE 加 px, py (2 floats) = 28 bytes
    private static final int STD_STRIDE = 20;
    private static final int PRIM_STRIDE = 28;
    private static final int STD_VBO_BYTES = MAX_STD_VERTS * STD_STRIDE;
    private static final int PRIM_VBO_BYTES = MAX_PRIM_VERTS * PRIM_STRIDE;
    private static final int IBO_BYTES = MAX_INDICES * 2;

    private static final int MODE_NONE = 0, MODE_SOLID = 1, MODE_TEX = 2, MODE_PRIM = 3;
    private static final int CMD_SHADED = 4, CMD_EFFECT = 5, CMD_VIG = 6;
    private static final int MAX_CMDS = 512, MAX_CMD_FLOATS = 4096;

    // ---------------------------------------------------------------- 着色器句柄

    private static final class Prog {
        final int id;
        final int uOrtho, uZ, uTex, uInvTex, uLift;
        final int uNoise, uDens, uInvDens, uContent, uInvContent, uInvVol, uVol;
        final int[] u;
        final byte[] uArity;
        final int uFloats;
        final float[] lastU;
        boolean uValid;
        int lastTW = -1, lastTH = -1, lastVW = -1, lastVH = -1, lastDensW = -1, lastDensH = -1;
        int orthoGen = -1;
        float lastZ = Float.NaN;

        Prog(String vs, String fs, String[] floatNames) {
            id = link(vs, fs);
            uOrtho = GLES30.glGetUniformLocation(id, "u_ortho");
            uZ = GLES30.glGetUniformLocation(id, "u_z");
            uTex = GLES30.glGetUniformLocation(id, "u_tex");
            uInvTex = GLES30.glGetUniformLocation(id, "u_invTex");
            uLift = GLES30.glGetUniformLocation(id, "u_lift");
            uNoise = GLES30.glGetUniformLocation(id, "u_noise");
            uDens = GLES30.glGetUniformLocation(id, "u_dens");
            uInvDens = GLES30.glGetUniformLocation(id, "u_invDens");
            uContent = GLES30.glGetUniformLocation(id, "u_content");
            uInvContent = GLES30.glGetUniformLocation(id, "u_invContent");
            uVol = GLES30.glGetUniformLocation(id, "u_vol");
            uInvVol = GLES30.glGetUniformLocation(id, "u_invVol");
            // 纹理采样单元恒定（0=noise, 1=tex/dens/content, 2=vol），编译期一次绑定终身免设
            GLES30.glUseProgram(id);
            if (uNoise >= 0) GLES30.glUniform1i(uNoise, 0);
            if (uTex >= 0) GLES30.glUniform1i(uTex, 1);
            if (uDens >= 0) GLES30.glUniform1i(uDens, 1);
            if (uContent >= 0) GLES30.glUniform1i(uContent, 1);
            if (uVol >= 0) GLES30.glUniform1i(uVol, 2);
            if (floatNames != null) {
                u = new int[floatNames.length];
                uArity = new byte[floatNames.length];
                int sum = 0;
                for (int i = 0; i < floatNames.length; i++) {
                    String s = floatNames[i];
                    String name = "u_" + s.substring(0, s.indexOf(':'));
                    u[i] = GLES30.glGetUniformLocation(id, name);
                    int a = s.charAt(s.length() - 1) - '0';
                    uArity[i] = (byte) a;
                    sum += a;
                }
                uFloats = sum;
            } else {
                u = null;
                uArity = null;
                uFloats = 0;
            }
            lastU = uFloats > 0 ? new float[uFloats] : null;
        }
    }

    private Prog pSolid, pTex, pTexPlain, pPrim, pVig, pBlurDown, pBlurSep, pGradeFast;
    private int vigResLoc, vigDarkLoc;
    private int blurDownMinLoc, blurDownMaxLoc;
    private int blurSepDirLoc, blurSepMinLoc, blurSepMaxLoc;
    private int gfFrameLoc, gfDarkLoc, gfGreyLoc, gfColdLoc, gfFlashLoc, gfGlowLoc, gfGlowKLoc;
    private boolean gfStateValid;
    private int gfLastW, gfLastH, gfLastPad;
    private float gfLastScale, gfLastGlowK, gfLastDark, gfLastGrey;
    private float gfLastCold0, gfLastCold1, gfLastCold2;
    private float gfLastFlash0, gfLastFlash1, gfLastFlash2, gfLastFlash3;
    private int brightBloomLoc;
    private final Prog[] pGame = new Prog[Paints.ALL];

    /** 着色器用到才编译；开场时 {@link #warm} 先把要用的都编好 */
    private Prog game(int i) {
        if (pGame[i] == null) {
            pGame[i] = new Prog(GlShaders.VS_QUAD, i < GlShaders.GAME_COUNT ? GlShaders.GAME_FS[i] : GlPaint.FS[i - GlShaders.GAME_COUNT], Paints.uniforms(i));
            curProgId = pGame[i].id;
        }
        return pGame[i];
    }

    void warm(int... ids) {
        for (int i : ids) game(i);
    }

    /** 读进来的素材；开场时一帧传一张，跑到新地方就不会顿一下 */
    private static final java.util.ArrayList<Tex> named = new java.util.ArrayList<>();
    private int warmed;

    /** 退掉的素材：等到下一帧开头，在 GL 线程里真删 */
    private static final java.util.ArrayList<Tex> freed = new java.util.ArrayList<>();

    static void free(Tex t) {
        synchronized (named) {
            freed.add(t);
        }
    }

    private void sweep() {
        synchronized (named) {
            for (Tex t : freed) {
                GlTex gt = (GlTex) t.cache;
                int at = named.indexOf(t);
                if (at >= 0) {
                    named.remove(at);
                    if (at < warmed) warmed--;
                }
                if (gt == null) continue;
                if (gt.pending != null) gt.pending.recycle();
                gt.pending = null;
                if (gt.id != 0 && !gt.isRg) {
                    tmp1[0] = gt.id;
                    GLES30.glDeleteTextures(1, tmp1, 0);
                    if (curTex1Id == gt.id) curTex1Id = 0;
                    if (curTex2Id == gt.id) curTex2Id = 0;
                    gt.id = 0;
                    allTex.remove(gt);
                }
            }
            freed.clear();
        }
    }

    private void warmNext() {
        if (!freed.isEmpty()) sweep();
        while (warmed < named.size()) {
            Tex t = named.get(warmed++);
            if (((GlTex) t.cache).id != 0) continue;
            ensureTex(t);
            return;
        }
    }

    // ---------------------------------------------------------------- 每 Pass 独立围栏缓冲池、Pass 命令队列与状态

    private final int[] vboStdPool = new int[SLOTS], vboPrimPool = new int[SLOTS], iboPool = new int[SLOTS];
    private final int[] vaoStdPool = new int[SLOTS], vaoPrimPool = new int[SLOTS];
    private final int[] capStd = new int[SLOTS], capPrim = new int[SLOTS], capIdx = new int[SLOTS];
    private final int[] slotFrame = new int[SLOTS];
    private final long[] frameFence = new long[FRAME_FENCES];
    private int nextSlot, frameSlot;
    private int unitVbo, unitVao;
    private int gradeVbo, gradeVao, gradeW, gradeH, gradePad = -1;
    private float gradeScale = Float.NaN;
    private final ByteBuffer vStdBuf = ByteBuffer.allocateDirect(STD_VBO_BYTES).order(ByteOrder.nativeOrder());
    private final FloatBuffer vStdFloat = vStdBuf.asFloatBuffer();
    private final java.nio.IntBuffer vStdInt = vStdBuf.asIntBuffer();
    private final ByteBuffer vPrimBuf = ByteBuffer.allocateDirect(PRIM_VBO_BYTES).order(ByteOrder.nativeOrder());
    private final FloatBuffer vPrimFloat = vPrimBuf.asFloatBuffer();
    private final java.nio.IntBuffer vPrimInt = vPrimBuf.asIntBuffer();
    private final ByteBuffer iBuf = ByteBuffer.allocateDirect(IBO_BYTES).order(ByteOrder.nativeOrder());
    private final ShortBuffer iShort = iBuf.asShortBuffer();
    private final int[] vStdWords = new int[MAX_STD_VERTS * 5];
    private final int[] vPrimWords = new int[MAX_PRIM_VERTS * 7];
    private final short[] iArr = new short[MAX_INDICES];
    private final int[] tmp1 = new int[1];
    private final int[] smokeRing = new int[3];
    private int smokeRingIdx, smokeRingW, smokeRingH;
    private int lastTexInvW = -1, lastTexInvH = -1, lastTexLift = -1;
    private int lastTexPlainInvW = -1, lastTexPlainInvH = -1;
    private int passStdVerts, passPrimVerts, passIdx;
    private boolean tightActive;

    // 零 GC Pass 命令队列：整遍 FBO 绘制仅一次 glMapBufferRange 上传，彻底免除每批次 map/unmap 与 glVertexAttribPointer
    private final int[] cmdKind = new int[MAX_CMDS];
    private final int[] cmdProg = new int[MAX_CMDS];
    private final int[] cmdTex1 = new int[MAX_CMDS];
    private final int[] cmdTex2 = new int[MAX_CMDS];
    private final int[] cmdTexW = new int[MAX_CMDS];
    private final int[] cmdTexH = new int[MAX_CMDS];
    private final int[] cmdVolW = new int[MAX_CMDS];
    private final int[] cmdVolH = new int[MAX_CMDS];
    private final int[] cmdLift = new int[MAX_CMDS];
    private final int[] cmdFlags = new int[MAX_CMDS];
    private final int[] cmdIBase = new int[MAX_CMDS];
    private final int[] cmdICount = new int[MAX_CMDS];
    private final int[] cmdUOff = new int[MAX_CMDS];
    private final int[] cmdNoise = new int[MAX_CMDS];
    private final float[] cmdZ = new float[MAX_CMDS];
    private final float[] cmdFloats = new float[MAX_CMD_FLOATS];
    private int cmdCount, cmdFloatCount;

    private float drawZ = 0.0f;
    private boolean depthPrepass, depthTesting;

    // 屏幕与层状态
    private int screenW, screenH;
    private float scale = 1.0f, curScale = 1.0f;
    private int curFbo, curW, curH;
    private float curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY;
    private int orthoGen;
    // GL 状态缓存：减少驱动层冗余绑定与 Uniform 调用开销
    private int curProgId, curVaoId, curTex1Id, curTex2Id, curNoiseId, curBlendKey;
    private boolean glBlendOn = true;

    // 2x3 仿射矩阵栈: a, b, c, d, e, f (x' = a*x + c*y + e, y' = b*x + d*y + f)
    private final float[] matStack = new float[32 * 6];
    private int matTop;
    private float ma = 1, mb = 0, mc = 0, md = 1, me = 0, mf = 0;

    // 统计信息（--ez perf true 使用）
    int statDraws, statRockHits, statRockMisses, statFlushes;

    // ---------------------------------------------------------------- 离屏层池 & 半分辨率模糊

    private static final class Fbo {
        int id, tex, depth, w, h;
        /** 多重采样的那一份：先画在这儿，收层时再合到 tex 里 */
        int ms, msColor;
    }

    /** 离屏层关闭多重采样（414 PPI + 解析 SDF AA + 贴图 Mipmap 已经足够平滑，立省 41.5MB 显存与 4x TBDR 分块和 Blit Resolve 开销） */
    private int samples = 0;

    private final Fbo[] layerPool = new Fbo[4];
    private final Fbo[] blurScratch = new Fbo[2];
    private int layerUsed, layerDepth;
    private final Fbo[] openFbos = new Fbo[4];
    private final int[] openPad = new int[4];
    private final int[] openParentFbo = new int[4];
    private final int[] openParentW = new int[4];
    private final int[] openParentH = new int[4];
    private final float[] openParentScale = new float[4], openLayerScale = new float[4];
    private final boolean[] openTight = new boolean[4];
    private final float[] openMinX = new float[4], openMinY = new float[4], openMaxX = new float[4], openMaxY = new float[4];
    private final float[] openSavedMat = new float[4 * 6];

    // ---------------------------------------------------------------- 静态贴图 & 噪声 & 烟场

    private final AssetManager assetMgr;

    private static final class GlTex {
        String name;
        int id, w, h, version;
        boolean repeat, isRg;
        Bitmap pending; // 主线程/加载线程解码后延迟到 GL 线程上传
        boolean mipmap;
    }

    private int noiseTexId;
    private final ByteBuffer smokeBuf = ByteBuffer.allocateDirect(128 * 96 * 2).order(ByteOrder.nativeOrder());
    private final java.util.ArrayList<GlTex> allTex = new java.util.ArrayList<>();

    // ---------------------------------------------------------------- 静态 ROCK 瓦片缓存

    private static final int RC_ATLAS_W = 4096, RC_ATLAS_H = 2048;
    private static final int RC_SLOT = 256, RC_GUTTER = 2, RC_USABLE = RC_SLOT - RC_GUTTER * 2;
    private static final int RC_COLS = RC_ATLAS_W / RC_SLOT, RC_ROWS = RC_ATLAS_H / RC_SLOT;
    private static final int RC_SLOTS = RC_COLS * RC_ROWS;
    private int rcFbo, rcTex;
    private float rcScale = 1.5f;
    private int rcClock;

    private static final class RockSlot {
        long key;
        int slot, lastUsed;
        boolean valid;
        int seed, dirSign;
        float sizeX, sizeYAbs, ledge, openX, openY, mist;
        int tx, ty;

        boolean tixMatch(float sx, float sy, int ds, float l, float ox, float oy, float m, int x, int y) {
            return ds == dirSign && x == tx && y == ty
                    && eq(sx, sizeX) && eq(sy, sizeYAbs) && eq(l, ledge)
                    && eq(ox, openX) && eq(oy, openY) && eq(m, mist);
        }
    }

    private final RockSlot[] rcSlots = new RockSlot[RC_SLOTS];
    private final HashMap<Long, RockSlot> rcMap = new HashMap<>(64);
    private final short[] rcQuadIdx = {0, 1, 2, 2, 1, 3};
    private final float[] rcTileUv = new float[8];
    private final float[] rcTileXy = new float[8];
    private final int[] rcTileCol = new int[4];

    // ---------------------------------------------------------------- 文字图集 (LRU Shelf)

    private static final int TA_SIZE = 1024;
    private int taTex;
    private int taPenX = 2, taPenY = 2, taShelfH;
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint.FontMetrics textFm = new Paint.FontMetrics();
    private final HashMap<Long, GlyphEntry> taMap = new HashMap<>(128);
    private final float[] quadXy = new float[8], quadUv = new float[8];
    private final int[] quadCol = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    private static final String[] ASCII_CH = new String[128];

    static {
        for (int i = 0; i < 128; i++) ASCII_CH[i] = String.valueOf((char) i);
    }

    private Bitmap taScratch;
    private Canvas taCanvas;
    private ByteBuffer taRowBuf, taUploadBuf;
    private byte[] taTmpBytes;

    private static final class GlyphEntry {
        String str;
        int pxSize;
        int x, y, w, h;
        float baseline; // 从位图顶到基线的物理像素
        float advance;
        int lastUsed;
    }

    private int taClock;

    // ---------------------------------------------------------------- 复用临时缓冲（零 GC）

    private final float[] tmpPolyXy = new float[512];
    private final int[] tmpPolyIdx = new int[256];
    private final float[] tmpTriXy = new float[1024];
    private final int[] tmpTriCol = new int[512];
    private final short[] tmpTriIdx = new short[1536];
    private final float[] vigRingXy = new float[32 * 2];
    private final float[] vigRingUv = new float[32 * 2];
    private final short[] vigRingIdx = new short[16 * 6];
    private final float[] filmU = new float[10];
    private final int[] invalidateBuf = {GLES30.GL_DEPTH};
    private final int[] invalidateColor = {GLES30.GL_COLOR};
    private final int[] invalidateFboDepth = {GLES30.GL_DEPTH_ATTACHMENT};
    private final int[] invalidateFboColor = {GLES30.GL_COLOR_ATTACHMENT0};
    private final float[] liftVec = new float[3];
    private final float[] rockU = new float[7];
    private final float[] tmpV = new float[4];

    // ---------------------------------------------------------------- 初始化与资源加载

    GlGfx(AssetManager assets) {
        assetMgr = assets;
        textPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        textPaint.setColor(Color.WHITE);
        for (int i = 0; i < RC_SLOTS; i++) {
            rcSlots[i] = new RockSlot();
            rcSlots[i].slot = i;
        }
        // FILM 空心环索引 (16 段外环 + 16 段内环)
        for (int i = 0; i < 16; i++) {
            int n = (i + 1) & 15;
            int o0 = i * 2, i0 = i * 2 + 1, o1 = n * 2, i1 = n * 2 + 1;
            int k = i * 6;
            vigRingIdx[k] = (short) o0;
            vigRingIdx[k + 1] = (short) i0;
            vigRingIdx[k + 2] = (short) o1;
            vigRingIdx[k + 3] = (short) o1;
            vigRingIdx[k + 4] = (short) i0;
            vigRingIdx[k + 5] = (short) i1;
        }
    }

    /** 在 UI/初始化线程解码贴图（不调用 GL），首次绘制时在 GL 线程懒上传 */
    static Tex loadCpu(AssetManager assets, String name) {
        boolean isVol = name.endsWith("_v");
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inPremultiplied = true;
        try (InputStream in = assets.open("art/" + name + ".webp")) {
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null) throw new IOException("解不开贴图 " + name);
            boolean tile = name.endsWith("_t"); // 左右接得上的长条
            Tex t = new Tex(name, b.getWidth(), b.getHeight(), null, tile);
            GlTex gt = new GlTex();
            gt.repeat = tile;
            gt.name = name;
            gt.w = b.getWidth();
            gt.h = b.getHeight();
            gt.version = t.version;
            gt.pending = b;
            gt.mipmap = !isVol;
            t.cache = gt;
            synchronized (named) {
                named.add(t);
            }
            return t;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void initGl() {
        pSolid = new Prog(GlShaders.VS_QUAD, GlShaders.FS_SOLID, null);
        pTexPlain = new Prog(GlShaders.VS_QUAD, GlShaders.FS_TEX_PLAIN, null);
        pTex = new Prog(GlShaders.VS_QUAD, GlShaders.FS_TEX, null);
        pPrim = new Prog(GlShaders.VS_PRIM, GlShaders.FS_PRIM, null);
        pVig = new Prog(GlShaders.VS_QUAD, GlShaders.FS_VIGNETTE, null);
        vigResLoc = GLES30.glGetUniformLocation(pVig.id, "u_res");
        vigDarkLoc = GLES30.glGetUniformLocation(pVig.id, "u_dark");
        pBlurDown = new Prog(GlShaders.VS_QUAD, GlShaders.FS_BLUR_DOWN, null);
        blurDownMinLoc = GLES30.glGetUniformLocation(pBlurDown.id, "u_minUv");
        blurDownMaxLoc = GLES30.glGetUniformLocation(pBlurDown.id, "u_maxUv");
        pBlurSep = new Prog(GlShaders.VS_QUAD, GlShaders.FS_BLUR_SEP, null);
        pBright = new Prog(GlShaders.VS_QUAD, GlShaders.FS_BRIGHT, null);
        brightBloomLoc = GLES30.glGetUniformLocation(pBright.id, "u_bloom");
        pGlowDown = new Prog(GlShaders.VS_QUAD, GlShaders.FS_GLOW_DOWN, null);
        pGlowUp = new Prog(GlShaders.VS_QUAD, GlShaders.FS_GLOW_UP, null);
        glowTintLoc = GLES30.glGetUniformLocation(pGlowUp.id, "u_tint");
        pGradeFast = new Prog(GlShaders.VS_GRADE_FAST, GlShaders.FS_GRADE_FAST, null);
        gfFrameLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_frame");
        gfDarkLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_dark");
        gfGreyLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_grey");
        gfColdLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_cold");
        gfFlashLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_flash");
        gfGlowLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_glow");
        gfGlowKLoc = GLES30.glGetUniformLocation(pGradeFast.id, "u_glowK");
        if (gfGlowLoc >= 0) GLES30.glUniform1i(gfGlowLoc, 2);
        gfStateValid = false;
        java.util.Arrays.fill(glowPool, null);
        gradeGlowLoc = -2;
        blurSepDirLoc = GLES30.glGetUniformLocation(pBlurSep.id, "u_dir");
        blurSepMinLoc = GLES30.glGetUniformLocation(pBlurSep.id, "u_minUv");
        blurSepMaxLoc = GLES30.glGetUniformLocation(pBlurSep.id, "u_maxUv");
        java.util.Arrays.fill(pGame, null);

        int[] bufs = new int[SLOTS * 3];
        GLES30.glGenBuffers(SLOTS * 3, bufs, 0);
        int[] vaos = new int[SLOTS * 2];
        GLES30.glGenVertexArrays(SLOTS * 2, vaos, 0);
        for (int s = 0; s < SLOTS; s++) {
            vboStdPool[s] = bufs[s * 3];
            vboPrimPool[s] = bufs[s * 3 + 1];
            iboPool[s] = bufs[s * 3 + 2];
            vaoStdPool[s] = vaos[s * 2];
            vaoPrimPool[s] = vaos[s * 2 + 1];
            capStd[s] = capPrim[s] = capIdx[s] = 0;
            slotFrame[s] = -1;

            GLES30.glBindVertexArray(vaoStdPool[s]);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboStdPool[s]);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboPool[s]);
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 0);
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 8);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, 16);

            GLES30.glBindVertexArray(vaoPrimPool[s]);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboPrimPool[s]);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboPool[s]);
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, 0);
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, 8);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, PRIM_STRIDE, 16);
            GLES30.glEnableVertexAttribArray(3);
            GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, 20);
        }
        nextSlot = 0;
        frameSlot = 0;
        java.util.Arrays.fill(frameFence, 0);
        // 静态单位全屏四边形（0..1），用于 5 遍 Bloom 零上传绘制
        int[] ub = new int[2], uv = new int[2];
        GLES30.glGenBuffers(2, ub, 0);
        GLES30.glGenVertexArrays(2, uv, 0);
        unitVbo = ub[0];
        unitVao = uv[0];
        gradeVbo = ub[1];
        gradeVao = uv[1];
        gradeW = gradeH = 0;
        gradePad = -1;
        gradeScale = Float.NaN;
        vStdBuf.clear();
        vStdFloat.put(0, 0f); vStdFloat.put(1, 0f); vStdFloat.put(2, 0f); vStdFloat.put(3, 0f); vStdInt.put(4, 0xFFFFFFFF);
        vStdFloat.put(5, 1f); vStdFloat.put(6, 0f); vStdFloat.put(7, 1f); vStdFloat.put(8, 0f); vStdInt.put(9, 0xFFFFFFFF);
        vStdFloat.put(10, 0f); vStdFloat.put(11, 1f); vStdFloat.put(12, 0f); vStdFloat.put(13, 1f); vStdInt.put(14, 0xFFFFFFFF);
        vStdFloat.put(15, 1f); vStdFloat.put(16, 1f); vStdFloat.put(17, 1f); vStdFloat.put(18, 1f); vStdInt.put(19, 0xFFFFFFFF);
        vStdBuf.position(0).limit(4 * STD_STRIDE);
        GLES30.glBindVertexArray(unitVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, unitVbo);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 4 * STD_STRIDE, vStdBuf, GLES30.GL_STATIC_DRAW);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 8);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, 16);
        GLES30.glBindVertexArray(gradeVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gradeVbo);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 8);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, 16);
        vStdBuf.limit(STD_VBO_BYTES);
        GLES30.glBindVertexArray(0);

        // RockCache 改为懒初始化，未用到 Shaders.ROCK 时立省 33.5MB 显存
        initTextAtlas();

        // 清理旧的缓存引用（Surface 重建后）
        for (GlTex gt : allTex) gt.id = 0;
        allTex.clear();
        warmed = 0;
        noiseTexId = 0;
        passStdVerts = passPrimVerts = passIdx = cmdCount = cmdFloatCount = 0;
        curProgId = curVaoId = curTex1Id = curTex2Id = curNoiseId = 0;
        lastTexInvW = lastTexInvH = lastTexLift = -1;
        smokeRing[0] = smokeRing[1] = smokeRing[2] = 0;
        smokeRingIdx = smokeRingW = smokeRingH = 0;
        curBlendKey = -1;
        glBlendOn = true;
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** EGL 上下文销毁前释放状态（仅标记失效，由系统销毁上下文） */
    void onContextLost() {
        for (GlTex gt : allTex) gt.id = 0;
        allTex.clear();
        warmed = 0;
        noiseTexId = 0;
        smokeRing[0] = smokeRing[1] = smokeRing[2] = 0;
        smokeRingIdx = smokeRingW = smokeRingH = 0;
        lastTexInvW = lastTexInvH = lastTexLift = -1;
        lastTexPlainInvW = lastTexPlainInvH = -1;
        tightActive = false;
        gfStateValid = false;
        rcFbo = rcTex = 0;
        taTex = 0;
        unitVbo = unitVao = 0;
        gradeVbo = gradeVao = 0;
        gradeW = gradeH = 0;
        gradePad = -1;
        gradeScale = Float.NaN;
        taMap.clear();
        rcMap.clear();
        for (RockSlot s : rcSlots) s.valid = false;
        for (int i = 0; i < layerPool.length; i++) layerPool[i] = null;
        for (int i = 0; i < blurScratch.length; i++) blurScratch[i] = null;
        java.util.Arrays.fill(frameFence, 0);
        java.util.Arrays.fill(slotFrame, -1);
        java.util.Arrays.fill(capStd, 0);
        java.util.Arrays.fill(capPrim, 0);
        java.util.Arrays.fill(capIdx, 0);
    }

    private void initRockCache() {
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        rcTex = tex[0];
        curTex1Id = rcTex;
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, rcTex);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, RC_ATLAS_W, RC_ATLAS_H, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
        int[] fb = new int[1];
        GLES30.glGenFramebuffers(1, fb, 0);
        rcFbo = fb[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, rcFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, rcTex, 0);
        int st = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER);
        if (st != GLES30.GL_FRAMEBUFFER_COMPLETE) Log.e(TAG, "RockCache FBO incomplete: " + st);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        rcMap.clear();
        for (RockSlot s : rcSlots) s.valid = false;
    }

    private void initTextAtlas() {
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        taTex = tex[0];
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, taTex);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, TA_SIZE, TA_SIZE, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
        taPenX = 2;
        taPenY = 2;
        taShelfH = 0;
        taMap.clear();
    }

    private static int compile(int type, String src) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, src);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetShaderInfoLog(s);
            GLES30.glDeleteShader(s);
            throw new RuntimeException("GLSL compile failed:\n" + log + "\n---SRC---\n" + src);
        }
        return s;
    }

    private static int link(String vs, String fs) {
        int v = compile(GLES30.GL_VERTEX_SHADER, vs);
        int f = compile(GLES30.GL_FRAGMENT_SHADER, fs);
        int p = GLES30.glCreateProgram();
        GLES30.glAttachShader(p, v);
        GLES30.glAttachShader(p, f);
        GLES30.glLinkProgram(p);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        GLES30.glDeleteShader(v);
        GLES30.glDeleteShader(f);
        if (ok[0] == 0) {
            String log = GLES30.glGetProgramInfoLog(p);
            GLES30.glDeleteProgram(p);
            throw new RuntimeException("GLSL link failed:\n" + log);
        }
        return p;
    }

    // ---------------------------------------------------------------- 纹理管理

    private GlTex ensureTex(Tex t) {
        GlTex gt = (GlTex) t.cache;
        if (gt == null) {
            gt = new GlTex();
            gt.w = t.w;
            gt.h = t.h;
            gt.repeat = t.repeat;
            gt.isRg = t.rg != null;
            t.cache = gt;
        }
        if (gt.id == 0) {
            if (gt.isRg) {
                GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
                if (smokeRing[0] == 0 || smokeRingW != t.w || smokeRingH != t.h) {
                    if (smokeRing[0] != 0) GLES30.glDeleteTextures(3, smokeRing, 0);
                    GLES30.glGenTextures(3, smokeRing, 0);
                    smokeRingW = t.w;
                    smokeRingH = t.h;
                    smokeRingIdx = 0;
                    smokeBuf.clear();
                    smokeBuf.put(t.rg, 0, t.w * t.h * 2).flip();
                    for (int i = 0; i < 3; i++) {
                        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, smokeRing[i]);
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
                        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
                        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RG8, t.w, t.h, 0, GLES30.GL_RG, GLES30.GL_UNSIGNED_BYTE, i == 0 ? smokeBuf : null);
                    }
                }
                gt.id = smokeRing[smokeRingIdx];
                curTex1Id = gt.id;
                gt.version = t.version;
                allTex.add(gt);
                return gt;
            }
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glGenTextures(1, tmp1, 0);
            gt.id = tmp1[0];
            curTex1Id = gt.id;
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gt.id);
            int wrap = gt.repeat ? GLES30.GL_REPEAT : GLES30.GL_CLAMP_TO_EDGE;
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, gt.name != null ? GLES30.GL_CLAMP_TO_EDGE : wrap);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
            if (gt.pending == null && gt.name != null) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inScaled = false;
                o.inPreferredConfig = Bitmap.Config.ARGB_8888;
                o.inPremultiplied = true;
                try (InputStream in = assetMgr.open("art/" + gt.name + ".webp")) {
                    gt.pending = BitmapFactory.decodeStream(in, null, o);
                    if (gt.pending == null) throw new IOException("解不开贴图 " + gt.name);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            if (gt.pending != null) {
                GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, gt.pending, 0);
                if (gt.mipmap) {
                    GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
                } else {
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
                }
                gt.pending.recycle();
                gt.pending = null;
                gt.version = t.version;
            } else {
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
                ByteBuffer rgba = packRgba(t.px, t.w * t.h);
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, t.w, t.h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, rgba);
                gt.version = t.version;
            }
            allTex.add(gt);
        } else if (t.rg != null && gt.version != t.version) {
            if (smokeRing[0] != 0 && smokeRingW == t.w && smokeRingH == t.h) {
                smokeRingIdx = (smokeRingIdx + 1) % 3;
                gt.id = smokeRing[smokeRingIdx];
            }
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gt.id);
            curTex1Id = gt.id;
            smokeBuf.clear();
            smokeBuf.put(t.rg, 0, t.w * t.h * 2).flip();
            GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, t.w, t.h, GLES30.GL_RG, GLES30.GL_UNSIGNED_BYTE, smokeBuf);
            gt.version = t.version;
        } else if (t.px != null && gt.version != t.version) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gt.id);
            curTex1Id = gt.id;
            ByteBuffer rgba = packRgba(t.px, t.w * t.h);
            GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, t.w, t.h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, rgba);
            gt.version = t.version;
        }
        return gt;
    }

    private static ByteBuffer packRgba(int[] argb, int n) {
        ByteBuffer buf = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder());
        for (int i = 0; i < n; i++) {
            int c = argb[i];
            int a = (c >>> 24) & 255;
            int r = ((c >> 16) & 255) * a / 255;
            int g = ((c >> 8) & 255) * a / 255;
            int b = (c & 255) * a / 255;
            buf.put((byte) r).put((byte) g).put((byte) b).put((byte) a);
        }
        buf.flip();
        return buf;
    }

    private void bindNoiseId(int id) {
        if (id == 0 || curNoiseId == id) return;
        curNoiseId = id;
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id);
    }

    private void bindNoise(Tex noise) {
        if (noise == null) return;
        int id = ensureTex(noise).id;
        noiseTexId = id;
        bindNoiseId(id);
    }

    // ---------------------------------------------------------------- 帧生命周期

    void beginFrame(int w, int h, float s) {
        screenW = w;
        screenH = h;
        scale = s;
        curScale = s;
        if (Math.abs(rcScale - s) > 0.05f && rcMap.size() > 0) {
            rcScale = s;
            rcMap.clear();
            for (RockSlot slot : rcSlots) slot.valid = false;
        } else {
            rcScale = s;
        }
        curFbo = 0;
        curW = w;
        curH = h;
        curProgId = 0;
        curVaoId = 0;
        curTex1Id = 0;
        curTex2Id = 0;
        curNoiseId = 0;
        lastTexInvW = lastTexInvH = lastTexLift = -1;
        lastTexPlainInvW = lastTexPlainInvH = -1;
        curBlendKey = -1;
        glBlendOn = true;
        layerUsed = 0;
        layerDepth = 0;
        tightActive = false;
        matTop = 0;
        ma = md = 1;
        mb = mc = me = mf = 0;
        passStdVerts = 0;
        passPrimVerts = 0;
        passIdx = 0;
        cmdCount = 0;
        cmdFloatCount = 0;
        drawZ = 0;
        depthPrepass = false;
        depthTesting = false;
        statDraws = 0;
        statFlushes = 0;
        statRockHits = 0;
        statRockMisses = 0;
        // 6 帧围栏轮转：先等 6 帧前那批 Pass 槽位完全离开 GPU，彻底杜绝 Adreno 740 缓冲区读写竞态闪屏
        GLES30.glBindVertexArray(0);
        frameSlot = (frameSlot + 1) % FRAME_FENCES;
        retireFrame(frameSlot);

        setOrthoLogical(w, h, s, 0, 0);
        warmNext();
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glViewport(0, 0, w, h);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glColorMask(true, true, true, true);
        // TBDR 硬件快清主缓冲，彻底跳过旧帧回读并避免边缘分块闪烁
        GLES30.glClearColor(0f, 0f, 0f, 1f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
        GLES30.glEnable(GLES30.GL_BLEND);
        blend(false, false);
        // 绑定 noise 到 unit 0 常驻
        if (noiseTexId != 0) bindNoiseId(noiseTexId);
    }

    private void retireFrame(int fIdx) {
        if (frameFence[fIdx] != 0) {
            GLES30.glClientWaitSync(frameFence[fIdx], GLES30.GL_SYNC_FLUSH_COMMANDS_BIT, 1_000_000_000L);
            GLES30.glDeleteSync(frameFence[fIdx]);
            frameFence[fIdx] = 0;
        }
        for (int s = 0; s < SLOTS; s++) {
            if (slotFrame[s] == fIdx) slotFrame[s] = -1;
        }
    }

    private int acquireSlot() {
        int s = nextSlot;
        nextSlot = (nextSlot + 1) % SLOTS;
        int owner = slotFrame[s];
        if (owner >= 0) {
            if (owner == frameSlot) {
                // 单帧超过 24 遍极端情况：同步当前命令流后安全复用
                GLES30.glFinish();
                for (int i = 0; i < SLOTS; i++) if (slotFrame[i] == frameSlot) slotFrame[i] = -1;
            } else {
                retireFrame(owner);
            }
        }
        slotFrame[s] = frameSlot;
        return s;
    }

    void endFrame() {
        flush();
        bindVao(0);
        if (frameFence[frameSlot] != 0) GLES30.glDeleteSync(frameFence[frameSlot]);
        frameFence[frameSlot] = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    }

    private void setOrthoLogical(int pxW, int pxH, float s, float originX, float originY) {
        // x_ndc = (x_logical * s + originX) * (2/pxW) - 1
        // y_ndc = 1 - (y_logical * s + originY) * (2/pxH)
        curOrthoSX = 2.0f * s / pxW;
        curOrthoSY = -2.0f * s / pxH;
        curOrthoOX = 2.0f * originX / pxW - 1.0f;
        curOrthoOY = 1.0f - 2.0f * originY / pxH;
        orthoGen++;
    }

    private void setOrthoPx(int pxW, int pxH) {
        curOrthoSX = 2.0f / pxW;
        curOrthoSY = -2.0f / pxH;
        curOrthoOX = -1.0f;
        curOrthoOY = 1.0f;
        orthoGen++;
    }

    // ---------------------------------------------------------------- Early-Z 深度预通道

    @Override
    public boolean supportsDepthPrepass() {
        return curFbo == 0 || (layerDepth > 0 && openFbos[layerDepth - 1].depth != 0);
    }

    @Override
    public void beginDepthPrepass() {
        flush();
        depthPrepass = true;
        GLES30.glColorMask(false, false, false, false);
        setBlendEnabled(false);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(true);
        GLES30.glDepthFunc(GLES30.GL_ALWAYS);
        drawZ = 0.2f;
    }

    @Override
    public void beginDepthTest() {
        flush();
        depthPrepass = false;
        depthTesting = true;
        GLES30.glColorMask(true, true, true, true);
        setBlendEnabled(true);
        blend(false, lumen);
        GLES30.glDepthMask(false);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);
        drawZ = 0.5f;
    }

    @Override
    public void endDepthTest() {
        if (!depthTesting && !depthPrepass) return;
        flush();
        depthPrepass = false;
        depthTesting = false;
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        drawZ = 0.0f;
    }

    // ---------------------------------------------------------------- 矩阵栈

    @Override
    public void save() {
        int o = matTop * 6;
        matStack[o] = ma;
        matStack[o + 1] = mb;
        matStack[o + 2] = mc;
        matStack[o + 3] = md;
        matStack[o + 4] = me;
        matStack[o + 5] = mf;
        matTop++;
    }

    @Override
    public void restore() {
        matTop--;
        int o = matTop * 6;
        ma = matStack[o];
        mb = matStack[o + 1];
        mc = matStack[o + 2];
        md = matStack[o + 3];
        me = matStack[o + 4];
        mf = matStack[o + 5];
    }

    @Override
    public void translate(float x, float y) {
        me += ma * x + mc * y;
        mf += mb * x + md * y;
    }

    @Override
    public void affine(float a, float b, float c, float d, float e, float f) {
        float na = ma * a + mc * b;
        float nb = mb * a + md * b;
        float nc = ma * c + mc * d;
        float nd = mb * c + md * d;
        float ne = ma * e + mc * f + me;
        float nf = mb * e + md * f + mf;
        ma = na;
        mb = nb;
        mc = nc;
        md = nd;
        me = ne;
        mf = nf;
    }

    private float tx(float x, float y) {
        return ma * x + mc * y + me;
    }

    private float ty(float x, float y) {
        return mb * x + md * y + mf;
    }

    private void trackBounds(float x, float y) {
        if (tightActive) {
            int d = layerDepth - 1;
            if (x < openMinX[d]) openMinX[d] = x;
            if (x > openMaxX[d]) openMaxX[d] = x;
            if (y < openMinY[d]) openMinY[d] = y;
            if (y > openMaxY[d]) openMaxY[d] = y;
        }
    }

    // ---------------------------------------------------------------- 颜色工具 (ARGB -> 预乘 RGBA little-endian int)

    private static int premul(int argb) {
        if (argb == -1) return -1;
        int a = argb >>> 24;
        if (a == 255) {
            return 0xFF000000 | ((argb & 0xFF) << 16) | (argb & 0xFF00) | ((argb >> 16) & 0xFF);
        }
        if (a == 0) return 0;
        int r = (((argb >> 16) & 255) * a + 127) / 255;
        int g = (((argb >> 8) & 255) * a + 127) / 255;
        int b = ((argb & 255) * a + 127) / 255;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    private static int unpremulTint(int argb) {
        // TEX 贴图本身已预乘：乘颜色时乘 (r*a, g*a, b*a, a) == premul(argb)
        return premul(argb);
    }

    // ---------------------------------------------------------------- Pass 命令队列与每 Pass 独立围栏批量上传

    private void ensureSpace(int needStd, int needPrim, int needIdx, int needCmd, int needFloats) {
        if (passStdVerts + needStd > MAX_STD_VERTS
                || passPrimVerts + needPrim > MAX_PRIM_VERTS
                || passIdx + needIdx > MAX_INDICES
                || cmdCount + needCmd > MAX_CMDS
                || cmdFloatCount + needFloats > MAX_CMD_FLOATS) {
            flush();
        }
    }

    private void ensureBatch(int mode, int texId, int texW, int texH, int lift, boolean add, int needVerts, int needIdx) {
        int flags = (add ? 1 : 0) | (depthPrepass ? 8 : 0) | (lumen ? 16 : 0);
        boolean canMerge = cmdCount > 0 && cmdKind[cmdCount - 1] == mode
                && cmdFlags[cmdCount - 1] == flags && cmdZ[cmdCount - 1] == drawZ
                && (mode != MODE_TEX || (cmdTex1[cmdCount - 1] == texId && cmdLift[cmdCount - 1] == lift));
        ensureSpace(mode == MODE_PRIM ? 0 : needVerts, mode == MODE_PRIM ? needVerts : 0, needIdx, canMerge ? 0 : 1, 0);
        if (canMerge && cmdCount > 0) {
            cmdICount[cmdCount - 1] += needIdx;
            return;
        }
        int c = cmdCount++;
        cmdKind[c] = mode;
        cmdTex1[c] = texId;
        cmdTexW[c] = texW;
        cmdTexH[c] = texH;
        cmdLift[c] = lift;
        cmdFlags[c] = flags;
        cmdIBase[c] = passIdx;
        cmdICount[c] = needIdx;
        cmdZ[c] = drawZ;
    }

    private void useProg(int id) {
        if (curProgId != id) {
            curProgId = id;
            GLES30.glUseProgram(id);
        }
    }

    private void bindVao(int id) {
        if (curVaoId != id) {
            curVaoId = id;
            GLES30.glBindVertexArray(id);
        }
    }

    private void bindTex1(int id) {
        if (curTex1Id != id) {
            curTex1Id = id;
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id);
        }
    }

    private void bindTex2(int id) {
        if (curTex2Id != id) {
            curTex2Id = id;
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id);
        }
    }

    private void setBlendEnabled(boolean on) {
        if (glBlendOn != on) {
            glBlendOn = on;
            if (on) GLES30.glEnable(GLES30.GL_BLEND);
            else GLES30.glDisable(GLES30.GL_BLEND);
        }
    }

    private void syncOrthoZ(Prog p, float z) {
        if (p.orthoGen != orthoGen) {
            p.orthoGen = orthoGen;
            GLES30.glUniform4f(p.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
        }
        if (p.lastZ != z) {
            p.lastZ = z;
            GLES30.glUniform1f(p.uZ, z);
        }
    }

    /** 向独占且已围栏同步的 Pass 槽位从偏移 0 单次上传（免 glMapBufferRange、免 UNSYNCHRONIZED 缓存行竞态、零 DirectByteBuffer 分配） */
    private void uploadSlot(int target, int bufId, int[] caps, int slot, ByteBuffer src, int bytes, int maxCap) {
        GLES30.glBindBuffer(target, bufId);
        src.position(0).limit(bytes);
        if (bytes > caps[slot]) {
            int grow = Math.min(maxCap, Math.max(bytes, Math.max(1024, caps[slot] * 2)));
            GLES30.glBufferData(target, grow, null, GLES30.GL_STREAM_DRAW);
            caps[slot] = grow;
        }
        GLES30.glBufferSubData(target, 0, bytes, src);
        src.limit(maxCap);
    }

    /** 整遍 FBO 绘制独占一个围栏槽位单次上传，零 glVertexAttribPointer 连续分发全部命令 */
    private void flush() {
        if (cmdCount == 0) {
            passStdVerts = passPrimVerts = passIdx = cmdFloatCount = 0;
            return;
        }
        int s = acquireSlot();
        int vaoS = vaoStdPool[s], vaoP = vaoPrimPool[s];
        if (passStdVerts > 0) {
            vStdInt.position(0);
            vStdInt.put(vStdWords, 0, passStdVerts * 5);
            bindVao(vaoS);
            uploadSlot(GLES30.GL_ARRAY_BUFFER, vboStdPool[s], capStd, s, vStdBuf, passStdVerts * STD_STRIDE, STD_VBO_BYTES);
        }
        if (passPrimVerts > 0) {
            vPrimInt.position(0);
            vPrimInt.put(vPrimWords, 0, passPrimVerts * 7);
            bindVao(vaoP);
            uploadSlot(GLES30.GL_ARRAY_BUFFER, vboPrimPool[s], capPrim, s, vPrimBuf, passPrimVerts * PRIM_STRIDE, PRIM_VBO_BYTES);
        }
        if (passIdx > 0) {
            iShort.position(0);
            iShort.put(iArr, 0, passIdx);
            bindVao(passPrimVerts > 0 && passStdVerts == 0 ? vaoP : vaoS);
            uploadSlot(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboPool[s], capIdx, s, iBuf, passIdx * 2, IBO_BYTES);
        }

        int n = cmdCount;
        for (int c = 0; c < n; c++) {
            int kind = cmdKind[c];
            int fl = cmdFlags[c];
            boolean add = (fl & 1) != 0;
            boolean opaque = (fl & 2) != 0;
            boolean prepass = (fl & 8) != 0;
            boolean lum = (fl & 16) != 0;
            float z = cmdZ[c];

            if (!prepass) {
                if (opaque) {
                    setBlendEnabled(false);
                } else {
                    setBlendEnabled(true);
                    blend(add, lum);
                }
            }

            if (kind == MODE_SOLID) {
                useProg(pSolid.id);
                syncOrthoZ(pSolid, z);
                bindVao(vaoS);
            } else if (kind == MODE_TEX) {
                int tw = cmdTexW[c], th = cmdTexH[c], lift = cmdLift[c];
                if (lift == 0) {
                    useProg(pTexPlain.id);
                    syncOrthoZ(pTexPlain, z);
                    if (tw != lastTexPlainInvW || th != lastTexPlainInvH) {
                        lastTexPlainInvW = tw;
                        lastTexPlainInvH = th;
                        GLES30.glUniform2f(pTexPlain.uInvTex, 1.0f / tw, 1.0f / th);
                    }
                } else {
                    useProg(pTex.id);
                    syncOrthoZ(pTex, z);
                    if (tw != lastTexInvW || th != lastTexInvH) {
                        lastTexInvW = tw;
                        lastTexInvH = th;
                        GLES30.glUniform2f(pTex.uInvTex, 1.0f / tw, 1.0f / th);
                    }
                    if (lift != lastTexLift) {
                        lastTexLift = lift;
                        GLES30.glUniform3f(pTex.uLift, ((lift >> 16) & 255) / 255f, ((lift >> 8) & 255) / 255f, (lift & 255) / 255f);
                    }
                }
                bindTex1(cmdTex1[c]);
                bindVao(vaoS);
            } else if (kind == MODE_PRIM) {
                useProg(pPrim.id);
                syncOrthoZ(pPrim, z);
                bindVao(vaoP);
            } else if (kind == CMD_SHADED) {
                if (cmdNoise[c] != 0) bindNoiseId(cmdNoise[c]);
                Prog p = pGame[cmdProg[c]];
                useProg(p.id);
                syncOrthoZ(p, z);
                if (cmdTex1[c] != 0 && p.uTex >= 0) {
                    bindTex1(cmdTex1[c]);
                    int tw = cmdTexW[c], th = cmdTexH[c];
                    if (p.uInvTex >= 0 && (tw != p.lastTW || th != p.lastTH)) {
                        p.lastTW = tw;
                        p.lastTH = th;
                        GLES30.glUniform2f(p.uInvTex, 1.0f / tw, 1.0f / th);
                    }
                }
                if (cmdTex2[c] != 0 && p.uVol >= 0) {
                    bindTex2(cmdTex2[c]);
                    int vw = cmdVolW[c], vh = cmdVolH[c];
                    if (p.uInvVol >= 0 && (vw != p.lastVW || vh != p.lastVH)) {
                        p.lastVW = vw;
                        p.lastVH = vh;
                        GLES30.glUniform2f(p.uInvVol, 1.0f / vw, 1.0f / vh);
                    }
                }
                uploadFloats(p, cmdFloats, cmdUOff[c]);
                bindVao(vaoS);
            } else if (kind == CMD_EFFECT) {
                if (cmdNoise[c] != 0) bindNoiseId(cmdNoise[c]);
                Prog p = pGame[cmdProg[c]];
                useProg(p.id);
                syncOrthoZ(p, z);
                if (cmdTex1[c] != 0) {
                    bindTex1(cmdTex1[c]);
                    int tw = cmdTexW[c], th = cmdTexH[c];
                    if ((fl & 4) != 0) {
                        if (p.uInvDens >= 0 && (tw != p.lastDensW || th != p.lastDensH)) {
                            p.lastDensW = tw;
                            p.lastDensH = th;
                            GLES30.glUniform2f(p.uInvDens, 1.0f / tw, 1.0f / th);
                        }
                    } else if (p.uInvTex >= 0 && (tw != p.lastTW || th != p.lastTH)) {
                        p.lastTW = tw;
                        p.lastTH = th;
                        GLES30.glUniform2f(p.uInvTex, 1.0f / tw, 1.0f / th);
                    }
                }
                uploadFloats(p, cmdFloats, cmdUOff[c]);
                bindVao(vaoS);
            } else { // CMD_VIG
                useProg(pVig.id);
                syncOrthoZ(pVig, z);
                int uo = cmdUOff[c];
                GLES30.glUniform2f(vigResLoc, cmdFloats[uo], cmdFloats[uo + 1]);
                GLES30.glUniform1f(vigDarkLoc, cmdFloats[uo + 2]);
                bindVao(vaoS);
            }

            GLES30.glDrawElements(GLES30.GL_TRIANGLES, cmdICount[c], GLES30.GL_UNSIGNED_SHORT, cmdIBase[c] * 2);
            statDraws++;
        }
        statFlushes++;
        passStdVerts = passPrimVerts = passIdx = cmdCount = cmdFloatCount = 0;
    }

    private int stdBase() {
        return passStdVerts;
    }

    private int primBase() {
        return passPrimVerts;
    }

    private void putStd(float x, float y, float u, float v, int pmCol) {
        int o = passStdVerts * 5;
        vStdWords[o] = Float.floatToRawIntBits(x);
        vStdWords[o + 1] = Float.floatToRawIntBits(y);
        vStdWords[o + 2] = Float.floatToRawIntBits(u);
        vStdWords[o + 3] = Float.floatToRawIntBits(v);
        vStdWords[o + 4] = pmCol;
        trackBounds(x, y);
        passStdVerts++;
    }

    private void putPrim(float x, float y, float u, float v, int pmCol, float p0, float p1) {
        int o = passPrimVerts * 7;
        vPrimWords[o] = Float.floatToRawIntBits(x);
        vPrimWords[o + 1] = Float.floatToRawIntBits(y);
        vPrimWords[o + 2] = Float.floatToRawIntBits(u);
        vPrimWords[o + 3] = Float.floatToRawIntBits(v);
        vPrimWords[o + 4] = pmCol;
        vPrimWords[o + 5] = Float.floatToRawIntBits(p0);
        vPrimWords[o + 6] = Float.floatToRawIntBits(p1);
        trackBounds(x, y);
        passPrimVerts++;
    }

    private void putQuadIdx(int base) {
        short[] ia = iArr;
        int p = passIdx;
        ia[p] = (short) base;
        ia[p + 1] = (short) (base + 1);
        ia[p + 2] = (short) (base + 2);
        ia[p + 3] = (short) (base + 2);
        ia[p + 4] = (short) (base + 1);
        ia[p + 5] = (short) (base + 3);
        passIdx = p + 6;
    }

    // ---------------------------------------------------------------- 基础图元

    @Override
    public void rect(float l, float t, float r, float b, int color) {
        if ((color >>> 24) == 0) return;
        ensureBatch(MODE_SOLID, 0, 0, 0, 0, false, 4, 6);
        int base = stdBase(), pm = premul(color);
        putStd(tx(l, t), ty(l, t), 0, 0, pm);
        putStd(tx(r, t), ty(r, t), 0, 0, pm);
        putStd(tx(l, b), ty(l, b), 0, 0, pm);
        putStd(tx(r, b), ty(r, b), 0, 0, pm);
        putQuadIdx(base);
    }

    @Override
    public void circle(float x, float y, float r, int color) {
        if (r <= 0 || (color >>> 24) == 0) return;
        float pad = r + 1.5f / curScale;
        float ext = pad / r;
        float fw = 1.0f / (r * curScale);
        ensureBatch(MODE_PRIM, 0, 0, 0, 0, false, 4, 6);
        int base = primBase(), pm = premul(color);
        putPrim(tx(x - pad, y - pad), ty(x - pad, y - pad), -ext, -ext, pm, 1.0f, fw);
        putPrim(tx(x + pad, y - pad), ty(x + pad, y - pad), ext, -ext, pm, 1.0f, fw);
        putPrim(tx(x - pad, y + pad), ty(x - pad, y + pad), -ext, ext, pm, 1.0f, fw);
        putPrim(tx(x + pad, y + pad), ty(x + pad, y + pad), ext, ext, pm, 1.0f, fw);
        putQuadIdx(base);
    }

    @Override
    public void glow(float x, float y, float r, int color, boolean add) {
        if (r <= 0 || (color >>> 24) == 0) return;
        ensureBatch(MODE_PRIM, 0, 0, 0, 0, add, 4, 6);
        int base = primBase(), pm = premul(color);
        float kind = add ? -1.0f : 0.0f; // 发光的和当影子用的不是同一条衰减曲线
        putPrim(tx(x - r, y - r), ty(x - r, y - r), -1, -1, pm, kind, 0.0f);
        putPrim(tx(x + r, y - r), ty(x + r, y - r), 1, -1, pm, kind, 0.0f);
        putPrim(tx(x - r, y + r), ty(x - r, y + r), -1, 1, pm, kind, 0.0f);
        putPrim(tx(x + r, y + r), ty(x + r, y + r), 1, 1, pm, kind, 0.0f);
        putQuadIdx(base);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        if (width <= 0 || (color >>> 24) == 0) return;
        float hw = width * 0.5f;
        float dx = x2 - x1, dy = y2 - y1;
        float len = M.hypot(dx, dy);
        float ux = len < 1e-4f ? 1 : dx / len;
        float uy = len < 1e-4f ? 0 : dy / len;
        float nx = -uy, ny = ux;
        float aa = 1.5f / Math.max(curScale, 0.1f);
        float e = hw + aa;
        float halfRatio = len * 0.5f / hw;
        float uEnd = (len * 0.5f + e) / hw;
        float vEnd = e / hw;
        float mx = (x1 + x2) * 0.5f, my = (y1 + y2) * 0.5f;
        float lx = ux * (len * 0.5f + e), ly = uy * (len * 0.5f + e);
        float px = nx * e, py = ny * e;
        ensureBatch(MODE_PRIM, 0, 0, 0, 0, false, 4, 6);
        int base = primBase(), pm = premul(color);
        putPrim(tx(mx - lx - px, my - ly - py), ty(mx - lx - px, my - ly - py), -uEnd, -vEnd, pm, 2.0f, halfRatio);
        putPrim(tx(mx + lx - px, my + ly - py), ty(mx + lx - px, my + ly - py), uEnd, -vEnd, pm, 2.0f, halfRatio);
        putPrim(tx(mx - lx + px, my - ly + py), ty(mx - lx + px, my - ly + py), -uEnd, vEnd, pm, 2.0f, halfRatio);
        putPrim(tx(mx + lx + px, my + ly + py), ty(mx + lx + px, my + ly + py), uEnd, vEnd, pm, 2.0f, halfRatio);
        putQuadIdx(base);
    }

    // ---------------------------------------------------------------- 多边形耳切三角化

    @Override
    public void poly(float[] xy, int n, int color) {
        if (n < 3 || (color >>> 24) == 0) return;
        drawPolyInternal(xy, n, color, false, 0, 0, 0);
    }

    @Override
    public void polyGrad(float[] xy, int n, float y0, int c0, float y1, int c1) {
        if (n < 3 || ((c0 >>> 24) == 0 && (c1 >>> 24) == 0)) return;
        drawPolyInternal(xy, n, c0, true, y0, Math.max(y1, y0 + 0.1f), c1);
    }

    private void drawPolyInternal(float[] xy, int n, int c0, boolean grad, float y0, float y1, int c1) {
        if (n > 256) n = 256;
        // 剔除相邻重复顶点（如魂火尖端），防止耳切法误丢多边形
        int m = 0;
        for (int i = 0; i < n; i++) {
            float px = tx(xy[i * 2], xy[i * 2 + 1]);
            float py = ty(xy[i * 2], xy[i * 2 + 1]);
            if (m > 0) {
                float dx = px - tmpPolyXy[(m - 1) * 2], dy = py - tmpPolyXy[(m - 1) * 2 + 1];
                if (dx * dx + dy * dy < 1e-4f) continue;
            }
            tmpPolyXy[m * 2] = px;
            tmpPolyXy[m * 2 + 1] = py;
            tmpTriCol[m] = premul(grad ? M.mix(c0, c1, (xy[i * 2 + 1] - y0) / (y1 - y0)) : c0);
            m++;
        }
        while (m > 2) {
            float dx = tmpPolyXy[(m - 1) * 2] - tmpPolyXy[0], dy = tmpPolyXy[(m - 1) * 2 + 1] - tmpPolyXy[1];
            if (dx * dx + dy * dy >= 1e-4f) break;
            m--;
        }
        if (m < 3) return;
        // 计算有向面积判断绕序
        float area = 0;
        for (int i = 0; i < m; i++) {
            int j = (i + 1) % m;
            area += tmpPolyXy[i * 2] * tmpPolyXy[j * 2 + 1] - tmpPolyXy[j * 2] * tmpPolyXy[i * 2 + 1];
        }
        if (Math.abs(area) < 1e-3f) return;
        boolean ccw = area > 0;
        for (int i = 0; i < m; i++) {
            tmpPolyIdx[i] = ccw ? i : (m - 1 - i);
        }
        int triCount = earClip(tmpPolyXy, tmpPolyIdx, m, tmpTriIdx);
        if (triCount <= 0) return;
        ensureBatch(MODE_SOLID, 0, 0, 0, 0, false, m, triCount);
        int base = stdBase();
        for (int i = 0; i < m; i++) {
            putStd(tmpPolyXy[i * 2], tmpPolyXy[i * 2 + 1], 0, 0, tmpTriCol[i]);
        }
        for (int i = 0; i < triCount; i++) {
            iArr[passIdx++] = (short) (base + tmpTriIdx[i]);
        }
    }

    private static int earClip(float[] xy, int[] verts, int n, short[] out) {
        int outN = 0;
        int rem = n;
        int guard = n * n + 8;
        int i = 0;
        while (rem > 3 && guard-- > 0) {
            int prev = verts[(i + rem - 1) % rem];
            int curr = verts[i % rem];
            int next = verts[(i + 1) % rem];
            float ax = xy[prev * 2], ay = xy[prev * 2 + 1];
            float bx = xy[curr * 2], by = xy[curr * 2 + 1];
            float cx = xy[next * 2], cy = xy[next * 2 + 1];
            float cross = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
            if (cross > 1e-4f) {
                boolean inside = false;
                for (int k = 0; k < rem; k++) {
                    int vi = verts[k];
                    if (vi == prev || vi == curr || vi == next) continue;
                    float px = xy[vi * 2], py = xy[vi * 2 + 1];
                    float c1 = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
                    float c2 = (cx - bx) * (py - by) - (cy - by) * (px - bx);
                    float c3 = (ax - cx) * (py - cy) - (ay - cy) * (px - cx);
                    if (c1 >= 0 && c2 >= 0 && c3 >= 0) {
                        inside = true;
                        break;
                    }
                }
                if (!inside) {
                    out[outN++] = (short) prev;
                    out[outN++] = (short) curr;
                    out[outN++] = (short) next;
                    for (int k = i % rem; k < rem - 1; k++) verts[k] = verts[k + 1];
                    rem--;
                    i = i % rem;
                    continue;
                }
            }
            i = (i + 1) % rem;
        }
        if (rem == 3) {
            out[outN++] = (short) verts[0];
            out[outN++] = (short) verts[1];
            out[outN++] = (short) verts[2];
        }
        return outN;
    }

    // ---------------------------------------------------------------- 三角形网格

    @Override
    public void tris(Tex t, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, int lift, boolean add) {
        if (count <= 0 || verts <= 0) return;
        boolean fastId = ma == 1f && md == 1f && mb == 0f && mc == 0f && me == 0f && mf == 0f
                && !tightActive;
        if (t == null) {
            ensureBatch(MODE_SOLID, 0, 0, 0, 0, add, verts, count);
            int base = stdBase();
            if (fastId) {
                int[] vw = vStdWords;
                int o = base * 5;
                for (int i = 0; i < verts; i++) {
                    vw[o] = Float.floatToRawIntBits(xy[i * 2]);
                    vw[o + 1] = Float.floatToRawIntBits(xy[i * 2 + 1]);
                    vw[o + 2] = 0;
                    vw[o + 3] = 0;
                    vw[o + 4] = premul(colors[i]);
                    o += 5;
                }
                passStdVerts = base + verts;
            } else {
                for (int i = 0; i < verts; i++) {
                    float x = xy[i * 2], y = xy[i * 2 + 1];
                    putStd(tx(x, y), ty(x, y), 0, 0, premul(colors[i]));
                }
            }
            for (int i = 0; i < count; i++) iArr[passIdx++] = (short) (base + idx[i]);
        } else {
            GlTex gt = ensureTex(t);
            ensureBatch(MODE_TEX, gt.id, gt.w, gt.h, lift, add, verts, count);
            int base = stdBase();
            if (fastId) {
                int[] vw = vStdWords;
                int o = base * 5;
                for (int i = 0; i < verts; i++) {
                    vw[o] = Float.floatToRawIntBits(xy[i * 2]);
                    vw[o + 1] = Float.floatToRawIntBits(xy[i * 2 + 1]);
                    vw[o + 2] = Float.floatToRawIntBits(uv[i * 2]);
                    vw[o + 3] = Float.floatToRawIntBits(uv[i * 2 + 1]);
                    vw[o + 4] = unpremulTint(colors[i]);
                    o += 5;
                }
                passStdVerts = base + verts;
            } else {
                for (int i = 0; i < verts; i++) {
                    float x = xy[i * 2], y = xy[i * 2 + 1];
                    putStd(tx(x, y), ty(x, y), uv[i * 2], uv[i * 2 + 1], unpremulTint(colors[i]));
                }
            }
            for (int i = 0; i < count; i++) iArr[passIdx++] = (short) (base + idx[i]);
        }
    }

    // ---------------------------------------------------------------- 着色器网格 & RockCache

    @Override
    public void shaded(int shader, float[] u, Tex noise, Tex tex, Tex map, float[] xy, float[] uv, int[] colors, int verts,
                       short[] idx, int count, boolean add) {
        if (count <= 0 || verts <= 0) return;
        if (shader == Shaders.ROCK) {
            drawRockCached(u, noise, xy, uv, colors, verts, idx, count);
            return;
        }
        Prog p = game(shader);
        int nid = noise != null ? ensureTex(noise).id : 0;
        if (nid != 0) noiseTexId = nid;
        GlTex gt = tex != null ? ensureTex(tex) : null;
        GlTex gm = map != null ? ensureTex(map) : null;

        ensureSpace(verts, 0, count, 1, p.uFloats);
        int c = cmdCount++;
        cmdKind[c] = CMD_SHADED;
        cmdProg[c] = shader;
        cmdNoise[c] = nid;
        cmdTex1[c] = gt != null ? gt.id : 0;
        cmdTexW[c] = gt != null ? gt.w : 1;
        cmdTexH[c] = gt != null ? gt.h : 1;
        cmdTex2[c] = gm != null ? gm.id : 0;
        cmdVolW[c] = gm != null ? gm.w : 1;
        cmdVolH[c] = gm != null ? gm.h : 1;
        cmdFlags[c] = (add ? 1 : 0) | (lumen ? 16 : 0);
        cmdIBase[c] = passIdx;
        cmdICount[c] = count;
        cmdUOff[c] = cmdFloatCount;
        cmdZ[c] = drawZ;
        if (p.uFloats > 0) {
            System.arraycopy(u, 0, cmdFloats, cmdFloatCount, p.uFloats);
            cmdFloatCount += p.uFloats;
        }
        int base = stdBase();
        boolean fastId = ma == 1f && md == 1f && mb == 0f && mc == 0f && me == 0f && mf == 0f && !tightActive;
        if (fastId) {
            int[] vw = vStdWords;
            int o = base * 5;
            for (int i = 0; i < verts; i++) {
                vw[o] = Float.floatToRawIntBits(xy[i * 2]);
                vw[o + 1] = Float.floatToRawIntBits(xy[i * 2 + 1]);
                vw[o + 2] = Float.floatToRawIntBits(uv[i * 2]);
                vw[o + 3] = Float.floatToRawIntBits(uv[i * 2 + 1]);
                vw[o + 4] = unpremulTint(colors[i]);
                o += 5;
            }
            passStdVerts = base + verts;
        } else {
            for (int i = 0; i < verts; i++) {
                float x = tx(xy[i * 2], xy[i * 2 + 1]);
                float y = ty(xy[i * 2], xy[i * 2 + 1]);
                putStd(x, y, uv[i * 2], uv[i * 2 + 1], unpremulTint(colors[i]));
            }
        }
        for (int i = 0; i < count; i++) iArr[passIdx++] = (short) (base + idx[i]);
    }

    /** 静态 ROCK LRU 瓦片缓存：先单次切换 FBO 烘焙所有缺失瓦片，再合批采样绘制，杜绝 TBDR 反复切换开销 */
    private void drawRockCached(float[] u, Tex noise, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count) {
        if (verts < 4) return;
        if (rcFbo == 0) initRockCache();
        if (rcFbo == 0) return;
        float sizeX = u[0], sizeY = u[1], seed = u[2], ledge = u[3], openX = u[4], openY = u[5], mist = u[6];
        int dirSign = sizeY >= 0 ? 1 : -1;
        float sizeYAbs = Math.abs(sizeY);
        // Shaders.ROCK 仅在 ledge==1 时使用 size.y 幅值，否则仅使用符号；归一化避免随镜头抖动失效缓存
        float keySizeY = ledge > 0.5f ? sizeYAbs : 0f;
        int seedI = Math.round(seed);
        float tileLogical = RC_USABLE / rcScale;
        int cols = verts / 2;

        // Pass 1: 预先烘焙本条带所有缺失瓦片（整条带最多切换 1 次 FBO）
        boolean baking = false;
        boolean wasDepth = depthTesting;
        for (int c = 0; c < cols - 1; c++) {
            int i00 = c * 2, i01 = c * 2 + 1, i10 = (c + 1) * 2, i11 = (c + 1) * 2 + 1;
            float u0 = uv[i00 * 2], u1 = uv[i10 * 2];
            if (Math.abs(u1 - u0) < 1e-4f) continue;
            float vMin = Math.min(uv[i00 * 2 + 1], uv[i10 * 2 + 1]);
            float vMax = Math.max(uv[i01 * 2 + 1], uv[i11 * 2 + 1]);
            int tx0 = (int) Math.floor(Math.min(u0, u1) / tileLogical);
            int tx1 = Math.max(tx0, (int) Math.floor((Math.max(u0, u1) - 1e-3f) / tileLogical));
            int ty0 = (int) Math.floor(vMin / tileLogical);
            int ty1 = Math.max(ty0, (int) Math.floor((vMax - 1e-3f) / tileLogical));
            for (int tix = tx0; tix <= tx1; tix++) {
                for (int tiy = ty0; tiy <= ty1; tiy++) {
                    long h = rockKey(seedI, sizeX, keySizeY, dirSign, ledge, openX, openY, mist, tix, tiy);
                    RockSlot cached = rcMap.get(h);
                    if (cached != null && cached.valid && cached.seed == seedI
                            && cached.tixMatch(sizeX, keySizeY, dirSign, ledge, openX, openY, mist, tix, tiy)) {
                        cached.lastUsed = ++rcClock;
                        continue;
                    }
                    if (!baking) {
                        baking = true;
                        flush();
                        bindNoise(noise);
                        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, rcFbo);
                        GLES30.glViewport(0, 0, RC_ATLAS_W, RC_ATLAS_H);
                        if (wasDepth) GLES30.glDisable(GLES30.GL_DEPTH_TEST);
                        GLES30.glEnable(GLES30.GL_SCISSOR_TEST);
                        setBlendEnabled(false);
                        Prog p = game(Shaders.ROCK);
                        useProg(p.id);
                        p.orthoGen = -1;
                        p.lastZ = 0.0f;
                        GLES30.glUniform4f(p.uOrtho, 2.0f / RC_ATLAS_W, 2.0f / RC_ATLAS_H, -1.0f, -1.0f);
                        GLES30.glUniform1f(p.uZ, 0.0f);
                        rockU[0] = sizeX;
                        rockU[1] = dirSign * (ledge > 0.5f ? sizeYAbs : 1000f);
                        rockU[2] = seedI;
                        rockU[3] = ledge;
                        rockU[4] = openX;
                        rockU[5] = openY;
                        rockU[6] = mist;
                        uploadFloats(p, rockU, 0);
                    }
                    bakeRockTile(h, seedI, sizeX, keySizeY, dirSign, ledge, openX, openY, mist, tix, tiy, tileLogical);
                }
            }
        }
        if (baking) {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
            setBlendEnabled(true);
            blend(false, lumen);
            if (wasDepth) GLES30.glEnable(GLES30.GL_DEPTH_TEST);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, curFbo);
            GLES30.glViewport(0, 0, curW, curH);
        }

        // Pass 2: 全部瓦片已在缓存中，零切换合批绘制
        for (int c = 0; c < cols - 1; c++) {
            int i00 = c * 2, i01 = c * 2 + 1, i10 = (c + 1) * 2, i11 = (c + 1) * 2 + 1;
            float u0 = uv[i00 * 2], u1 = uv[i10 * 2];
            float v0Top = uv[i00 * 2 + 1], v0Bot = uv[i01 * 2 + 1];
            float v1Top = uv[i10 * 2 + 1], v1Bot = uv[i11 * 2 + 1];
            float vMax = Math.max(v0Bot, v1Bot);
            float vMin = Math.min(v0Top, v1Top);

            float x00 = xy[i00 * 2], y00 = xy[i00 * 2 + 1];
            float x01 = xy[i01 * 2], y01 = xy[i01 * 2 + 1];
            float x10 = xy[i10 * 2], y10 = xy[i10 * 2 + 1];
            float x11 = xy[i11 * 2], y11 = xy[i11 * 2 + 1];
            int colVal = colors[i00];

            int tx0 = (int) Math.floor(Math.min(u0, u1) / tileLogical);
            int tx1 = Math.max(tx0, (int) Math.floor((Math.max(u0, u1) - 1e-3f) / tileLogical));
            int ty0 = (int) Math.floor(vMin / tileLogical);
            int ty1 = Math.max(ty0, (int) Math.floor((vMax - 1e-3f) / tileLogical));

            float du = u1 - u0;
            if (Math.abs(du) < 1e-4f) continue;

            for (int tix = tx0; tix <= tx1; tix++) {
                float lu = Math.max(u0, tix * tileLogical);
                float ru = Math.min(u1, (tix + 1) * tileLogical);
                if (ru <= lu + 1e-3f) continue;
                float sL = (lu - u0) / du, sR = (ru - u0) / du;
                float lxT = M.lerp(x00, x10, sL), lyT = M.lerp(y00, y10, sL);
                float lxB = M.lerp(x01, x11, sL), lyB = M.lerp(y01, y11, sL);
                float rxT = M.lerp(x00, x10, sR), ryT = M.lerp(y00, y10, sR);
                float rxB = M.lerp(x01, x11, sR), ryB = M.lerp(y01, y11, sR);
                float lvB = M.lerp(v0Bot, v1Bot, sL), rvB = M.lerp(v0Bot, v1Bot, sR);
                float lvT = M.lerp(v0Top, v1Top, sL), rvT = M.lerp(v0Top, v1Top, sR);

                for (int tiy = ty0; tiy <= ty1; tiy++) {
                    float tvMin = tiy * tileLogical, tvMax = (tiy + 1) * tileLogical;
                    float lBot = Math.min(lvB, tvMax), lTop = Math.max(lvT, tvMin);
                    float rBot = Math.min(rvB, tvMax), rTop = Math.max(rvT, tvMin);
                    if (lBot <= lTop + 1e-3f && rBot <= rTop + 1e-3f) continue;

                    long h = rockKey(seedI, sizeX, keySizeY, dirSign, ledge, openX, openY, mist, tix, tiy);
                    RockSlot slot = rcMap.get(h);
                    if (slot == null) continue;
                    statRockHits++;
                    int sx = (slot.slot % RC_COLS) * RC_SLOT + RC_GUTTER;
                    int sy = (slot.slot / RC_COLS) * RC_SLOT + RC_GUTTER;

                    float dl = Math.max(lvB - lvT, 1e-3f), dr = Math.max(rvB - rvT, 1e-3f);
                    float ftL = (lTop - lvT) / dl, fbL = (lBot - lvT) / dl;
                    float ftR = (rTop - rvT) / dr, fbR = (rBot - rvT) / dr;

                    rcTileXy[0] = M.lerp(lxT, lxB, ftL); rcTileXy[1] = M.lerp(lyT, lyB, ftL);
                    rcTileXy[2] = M.lerp(rxT, rxB, ftR); rcTileXy[3] = M.lerp(ryT, ryB, ftR);
                    rcTileXy[4] = M.lerp(lxT, lxB, fbL); rcTileXy[5] = M.lerp(lyT, lyB, fbL);
                    rcTileXy[6] = M.lerp(rxT, rxB, fbR); rcTileXy[7] = M.lerp(ryT, ryB, fbR);

                    float uL = sx + (lu - tix * tileLogical) * rcScale;
                    float uR = sx + (ru - tix * tileLogical) * rcScale;
                    float vTL = sy + (lTop - tvMin) * rcScale;
                    float vTR = sy + (rTop - tvMin) * rcScale;
                    float vBL = sy + (lBot - tvMin) * rcScale;
                    float vBR = sy + (rBot - tvMin) * rcScale;
                    if (vBL < vTL) vBL = vTL;
                    if (vBR < vTR) vBR = vTR;

                    rcTileUv[0] = uL; rcTileUv[1] = vTL;
                    rcTileUv[2] = uR; rcTileUv[3] = vTR;
                    rcTileUv[4] = uL; rcTileUv[5] = vBL;
                    rcTileUv[6] = uR; rcTileUv[7] = vBR;

                    ensureBatch(MODE_TEX, rcTex, RC_ATLAS_W, RC_ATLAS_H, 0, false, 4, 6);
                    int base = stdBase(), pm = unpremulTint(colVal);
                    putStd(tx(rcTileXy[0], rcTileXy[1]), ty(rcTileXy[0], rcTileXy[1]), rcTileUv[0], rcTileUv[1], pm);
                    putStd(tx(rcTileXy[2], rcTileXy[3]), ty(rcTileXy[2], rcTileXy[3]), rcTileUv[2], rcTileUv[3], pm);
                    putStd(tx(rcTileXy[4], rcTileXy[5]), ty(rcTileXy[4], rcTileXy[5]), rcTileUv[4], rcTileUv[5], pm);
                    putStd(tx(rcTileXy[6], rcTileXy[7]), ty(rcTileXy[6], rcTileXy[7]), rcTileUv[6], rcTileUv[7], pm);
                    putQuadIdx(base);
                }
            }
        }
    }

    private static long rockKey(int seedI, float sizeX, float keySizeY, int dirSign,
                                float ledge, float openX, float openY, float mist, int tix, int tiy) {
        return seedI * 1000003L ^ (tix * 73856093L) ^ (tiy * 19349663L) ^ (Float.floatToIntBits(sizeX) * 83492791L)
                ^ (Float.floatToIntBits(keySizeY) * 49979687L) ^ (Float.floatToIntBits(mist) * 2654435761L)
                ^ (dirSign > 0 ? 1L : 2L) ^ (ledge > 0.5f ? 4L : 8L)
                ^ (openX > 0.5f ? 16L : 32L) ^ (openY > 0.5f ? 64L : 128L);
    }

    private void bakeRockTile(long h, int seedI, float sizeX, float keySizeY, int dirSign,
                              float ledge, float openX, float openY, float mist, int tix, int tiy, float tileLogical) {
        RockSlot pick = rcSlots[0];
        for (int i = 1; i < RC_SLOTS; i++) {
            if (!rcSlots[i].valid || rcSlots[i].lastUsed < pick.lastUsed) {
                pick = rcSlots[i];
                if (!pick.valid) break;
            }
        }
        if (pick.valid) {
            rcMap.remove(pick.key);
        }
        pick.key = h;
        pick.valid = true;
        pick.lastUsed = ++rcClock;
        pick.seed = seedI;
        pick.sizeX = sizeX;
        pick.sizeYAbs = keySizeY;
        pick.dirSign = dirSign;
        pick.ledge = ledge;
        pick.openX = openX;
        pick.openY = openY;
        pick.mist = mist;
        pick.tx = tix;
        pick.ty = tiy;
        rcMap.put(h, pick);
        statRockMisses++;

        int sx = (pick.slot % RC_COLS) * RC_SLOT;
        int sy = (pick.slot / RC_COLS) * RC_SLOT;
        GLES30.glScissor(sx, sy, RC_SLOT, RC_SLOT);
        GLES30.glClearColor(0, 0, 0, 0);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);

        float x0 = sx, y0 = sy, x1 = sx + RC_SLOT, y1 = sy + RC_SLOT;
        float u0 = tix * tileLogical - RC_GUTTER / rcScale;
        float v0 = tiy * tileLogical - RC_GUTTER / rcScale;
        float u1 = u0 + RC_SLOT / rcScale;
        float v1 = v0 + RC_SLOT / rcScale;
        drawRawQuad(x0, y0, x1, y1, u0, v0, u1, v1, 0xFFFFFFFF);
        statDraws++;
    }

    // ---------------------------------------------------------------- 矩形着色器效果 (SKY/SMOKE/WATER/CAVE/FILM/VOID/WAVE/GLARE)

    @Override
    public void effect(int shader, float l, float t, float r, float b, float[] u, Tex t0, Tex t1) {
        if (r <= l || b <= t) return;
        // FILM 空心环快路径：无洞暗、无无昼时跳过画面中心 ~38% 像素
        if (shader == Shaders.FILM && u[5] < 0.001f && u[9] < 0.001f) {
            drawVignetteRing(l, t, r, b, u[0], u[1], u[2]);
            return;
        }
        Prog p = game(shader);
        int nid = t0 != null ? ensureTex(t0).id : 0;
        if (nid != 0) noiseTexId = nid;
        GlTex g1 = t1 != null ? ensureTex(t1) : null;
        // litLayer 内部靠混合方程将 alpha 通道清零作为泛光遮罩，不可关闭 GL_BLEND 否则天空/云层整体泛白
        boolean inLit = lightDepth > 0 && layerDepth == lightDepth;
        boolean opaque = !inLit && (shader == Paints.HEAVEN || shader == Paints.MIRROR || shader == Shaders.SKY);

        ensureSpace(4, 0, 6, 1, p.uFloats);
        int c = cmdCount++;
        cmdKind[c] = CMD_EFFECT;
        cmdProg[c] = shader;
        cmdNoise[c] = nid;
        cmdTex1[c] = g1 != null ? g1.id : 0;
        cmdTexW[c] = g1 != null ? g1.w : 1;
        cmdTexH[c] = g1 != null ? g1.h : 1;
        cmdFlags[c] = (opaque ? 2 : 0) | (p.uDens >= 0 ? 4 : 0) | (lumen ? 16 : 0);
        cmdIBase[c] = passIdx;
        cmdICount[c] = 6;
        cmdUOff[c] = cmdFloatCount;
        cmdZ[c] = drawZ;
        if (p.uFloats > 0) {
            System.arraycopy(u, 0, cmdFloats, cmdFloatCount, p.uFloats);
            cmdFloatCount += p.uFloats;
        }

        // 对局部坐标着色器（SKY/WATER/CAVE/SMOKE/FILM/VOID），v_uv 是 (l..r, t..b)
        int base = stdBase();
        putStd(tx(l, t), ty(l, t), l, t, 0xFFFFFFFF);
        putStd(tx(r, t), ty(r, t), r, t, 0xFFFFFFFF);
        putStd(tx(l, b), ty(l, b), l, b, 0xFFFFFFFF);
        putStd(tx(r, b), ty(r, b), r, b, 0xFFFFFFFF);
        putQuadIdx(base);
    }

    private void drawVignetteRing(float l, float t, float r, float b, float resW, float resH, float dark) {
        float cx = (l + r) * 0.5f, cy = (t + b) * 0.5f;
        float hw = (r - l) * 0.5f, hh = (b - t) * 0.5f;
        // v = smoothstep(0.40, 0.92, length((p/res - 0.5) * (1.05, 1.22))) => 在 rx=0.3809*w, ry=0.3278*h 内精确为 0
        float rx = resW * 0.370f, ry = resH * 0.318f;
        float rOut = M.hypot(hw, hh) * 1.2f;
        for (int i = 0; i < 16; i++) {
            float a = i * M.TAU / 16.0f;
            float ca = M.cos(a), sa = M.sin(a);
            float ox = cx + ca * rOut, oy = cy + sa * rOut;
            float ix = cx + ca * rx, iy = cy + sa * ry;
            vigRingXy[i * 4] = tx(ox, oy);
            vigRingXy[i * 4 + 1] = ty(ox, oy);
            vigRingUv[i * 4] = ox;
            vigRingUv[i * 4 + 1] = oy;
            vigRingXy[i * 4 + 2] = tx(ix, iy);
            vigRingXy[i * 4 + 3] = ty(ix, iy);
            vigRingUv[i * 4 + 2] = ix;
            vigRingUv[i * 4 + 3] = iy;
        }
        ensureSpace(32, 0, 96, 1, 3);
        int c = cmdCount++;
        cmdKind[c] = CMD_VIG;
        cmdFlags[c] = lumen ? 16 : 0;
        cmdIBase[c] = passIdx;
        cmdICount[c] = 96;
        cmdUOff[c] = cmdFloatCount;
        cmdZ[c] = drawZ;
        cmdFloats[cmdFloatCount++] = resW;
        cmdFloats[cmdFloatCount++] = resH;
        cmdFloats[cmdFloatCount++] = dark;
        int base = stdBase();
        for (int i = 0; i < 32; i++) {
            putStd(vigRingXy[i * 2], vigRingXy[i * 2 + 1], vigRingUv[i * 2], vigRingUv[i * 2 + 1], 0xFFFFFFFF);
        }
        for (int i = 0; i < 96; i++) iArr[passIdx++] = (short) (base + vigRingIdx[i]);
    }

    private void drawRawQuad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int pmCol) {
        drawRawQuadSkew(x0, y0, x1, y0, x0, y1, x1, y1, u0, v0, u1, v1, pmCol);
    }

    /** 仅用于 closeLayer / bakeRockTile 立即提交单个全屏四边形（独占围栏槽位，零 glVertexAttribPointer） */
    private void drawRawQuadSkew(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                                 float u0, float v0, float u1, float v1, int pmCol) {
        int s = acquireSlot();
        vStdFloat.put(0, x0); vStdFloat.put(1, y0); vStdFloat.put(2, u0); vStdFloat.put(3, v0); vStdInt.put(4, pmCol);
        vStdFloat.put(5, x1); vStdFloat.put(6, y1); vStdFloat.put(7, u1); vStdFloat.put(8, v0); vStdInt.put(9, pmCol);
        vStdFloat.put(10, x2); vStdFloat.put(11, y2); vStdFloat.put(12, u0); vStdFloat.put(13, v1); vStdInt.put(14, pmCol);
        vStdFloat.put(15, x3); vStdFloat.put(16, y3); vStdFloat.put(17, u1); vStdFloat.put(18, v1); vStdInt.put(19, pmCol);
        iShort.put(0, (short) 0); iShort.put(1, (short) 1); iShort.put(2, (short) 2);
        iShort.put(3, (short) 2); iShort.put(4, (short) 1); iShort.put(5, (short) 3);

        bindVao(vaoStdPool[s]);
        uploadSlot(GLES30.GL_ARRAY_BUFFER, vboStdPool[s], capStd, s, vStdBuf, 4 * STD_STRIDE, STD_VBO_BYTES);
        uploadSlot(GLES30.GL_ELEMENT_ARRAY_BUFFER, iboPool[s], capIdx, s, iBuf, 6 * 2, IBO_BYTES);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, 6, GLES30.GL_UNSIGNED_SHORT, 0);
    }

    private void uploadFloats(Prog p, float[] u, int off) {
        int k = off, c = 0;
        int[] locs = p.u;
        byte[] ar = p.uArity;
        float[] last = p.lastU;
        boolean valid = p.uValid;
        for (int i = 0; i < locs.length; i++) {
            int loc = locs[i];
            int a = ar[i];
            if (loc < 0) {
                k += a;
                c += a;
                continue;
            }
            switch (a) {
                case 1: {
                    float v0 = u[k++];
                    if (!valid || v0 != last[c]) {
                        last[c] = v0;
                        GLES30.glUniform1f(loc, v0);
                    }
                    c++;
                    break;
                }
                case 2: {
                    float v0 = u[k++], v1 = u[k++];
                    if (!valid || v0 != last[c] || v1 != last[c + 1]) {
                        last[c] = v0;
                        last[c + 1] = v1;
                        GLES30.glUniform2f(loc, v0, v1);
                    }
                    c += 2;
                    break;
                }
                case 3: {
                    float v0 = u[k++], v1 = u[k++], v2 = u[k++];
                    if (!valid || v0 != last[c] || v1 != last[c + 1] || v2 != last[c + 2]) {
                        last[c] = v0;
                        last[c + 1] = v1;
                        last[c + 2] = v2;
                        GLES30.glUniform3f(loc, v0, v1, v2);
                    }
                    c += 3;
                    break;
                }
                default: {
                    float v0 = u[k++], v1 = u[k++], v2 = u[k++], v3 = u[k++];
                    if (!valid || v0 != last[c] || v1 != last[c + 1] || v2 != last[c + 2] || v3 != last[c + 3]) {
                        last[c] = v0;
                        last[c + 1] = v1;
                        last[c + 2] = v2;
                        last[c + 3] = v3;
                        GLES30.glUniform4f(loc, v0, v1, v2, v3);
                    }
                    c += 4;
                    break;
                }
            }
        }
        p.uValid = true;
    }

    // ---------------------------------------------------------------- 离屏层 & 半分辨率高斯模糊

    private Fbo ensureFbo(Fbo[] pool, int idx, int w, int h, boolean withDepth) {
        return ensureFbo(pool, idx, w, h, withDepth, false);
    }

    private Fbo ensureFbo(Fbo[] pool, int idx, int w, int h, boolean withDepth, boolean rgb565) {
        Fbo f = pool[idx];
        if (f != null && f.w == w && f.h == h && (!withDepth || f.depth != 0)) return f;
        if (f != null) {
            tmp1[0] = f.id;
            GLES30.glDeleteFramebuffers(1, tmp1, 0);
            tmp1[0] = f.tex;
            GLES30.glDeleteTextures(1, tmp1, 0);
            if (f.depth != 0) {
                tmp1[0] = f.depth;
                GLES30.glDeleteRenderbuffers(1, tmp1, 0);
            }
            if (f.ms != 0) {
                tmp1[0] = f.ms;
                GLES30.glDeleteFramebuffers(1, tmp1, 0);
                tmp1[0] = f.msColor;
                GLES30.glDeleteRenderbuffers(1, tmp1, 0);
            }
        }
        f = new Fbo();
        f.w = w;
        f.h = h;
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        f.tex = tex[0];
        curTex1Id = f.tex;
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, f.tex);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        if (rgb565) {
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGB565, w, h, 0, GLES30.GL_RGB, GLES30.GL_UNSIGNED_SHORT_5_6_5, null);
        } else {
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
        }

        int[] fb = new int[1];
        GLES30.glGenFramebuffers(1, fb, 0);
        f.id = fb[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, f.id);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, f.tex, 0);
        if (withDepth) {
            int[] rb = new int[1];
            GLES30.glGenRenderbuffers(1, rb, 0);
            f.depth = rb[0];
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, f.depth);
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, w, h);
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, f.depth);
        }
        pool[idx] = f;
        return f;
    }

    @Override
    public void openLayer() {
        openLayer(LAYER_PAD, false);
    }

    /**
     * 收尾那一层里，alpha 不当覆盖率用，改记“这儿有多少光”：加色画上去的累加，不透明的盖住就抹掉。
     * 收层时只让这部分泛光，白云雪地不会跟着糊成一片。别的离屏层照旧。
     */
    private void blend(boolean add, boolean lum) {
        boolean lit = lightDepth > 0 && layerDepth == lightDepth;
        int key = (lit ? 4 : 0) | (lum ? 2 : 0) | (add ? 1 : 0);
        if (curBlendKey == key) return;
        curBlendKey = key;
        int dst = add ? GLES30.GL_ONE : GLES30.GL_ONE_MINUS_SRC_ALPHA;
        if (lit) GLES30.glBlendFuncSeparate(GLES30.GL_ONE, dst, add || lum ? GLES30.GL_ONE : GLES30.GL_ZERO, dst);
        else GLES30.glBlendFunc(GLES30.GL_ONE, dst);
    }

    @Override
    public void openLitLayer() {
        float ratio = scale > 1.25f ? WORLD_SCALE : 1.0f;
        openLayerScaled(0, false, scale * ratio);
        lightDepth = layerDepth;
        lumen = false;
        curBlendKey = -1;
    }

    @Override
    public void lumen(boolean on) {
        lumen = on;
    }

    // ---------------------------------------------------------------- 泛光：3 级 RGB565 金字塔 (1/4 -> 1/8 -> 1/16 -> 1/8 -> 1/4)，免 glGenerateMipmap，带宽减半

    private static final int GLOWS = 3;
    private final Fbo[] glowPool = new Fbo[GLOWS];
    private int lightDepth;
    private boolean lumen;
    private Prog pBright, pGlowDown, pGlowUp;
    private int gradeGlowLoc = -2, gradeGlowKLoc, glowTintLoc;

    private void bloom(Fbo src, float uBloom) {
        setBlendEnabled(false);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        int w = Math.max(2, (src.w + 3) / 4), h = Math.max(2, (src.h + 3) / 4);
        for (int i = 0; i < GLOWS; i++) {
            ensureFbo(glowPool, i, w, h, false, true);
            w = Math.max(2, (w + 1) / 2);
            h = Math.max(2, (h + 1) / 2);
        }
        Fbo from = src;
        for (int i = 0; i < GLOWS; i++) {
            Prog p = i == 0 ? pBright : pGlowDown;
            Fbo to = glowPool[i];
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, to.id);
            GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateFboColor, 0);
            GLES30.glViewport(0, 0, to.w, to.h);
            useProg(p.id);
            if (i == 0 && brightBloomLoc >= 0) GLES30.glUniform1f(brightBloomLoc, uBloom);
            if (p.orthoGen != -2) {
                p.orthoGen = -2;
                GLES30.glUniform4f(p.uOrtho, 2.0f, 2.0f, -1.0f, -1.0f);
                GLES30.glUniform1f(p.uZ, 0.0f);
            }
            bindTex1(from.tex);
            GLES30.glUniform2f(p.uInvTex, 1.0f / from.w, 1.0f / from.h);
            bindVao(unitVao);
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
            statDraws++;
            from = to;
        }
        setBlendEnabled(true);
        curBlendKey = -1;
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE);
        useProg(pGlowUp.id);
        for (int i = GLOWS - 1; i > 0; i--) {
            float cool = i / (float) (GLOWS - 1);
            GLES30.glUniform3f(glowTintLoc, 1.0f - 0.20f * cool, 1.0f - 0.22f * cool, 1.0f + 0.08f * cool);
            pass(pGlowUp, glowPool[i], glowPool[i - 1]);
        }
    }

    private void pass(Prog p, Fbo from, Fbo to) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, to.id);
        GLES30.glViewport(0, 0, to.w, to.h);
        useProg(p.id);
        if (p.orthoGen != -2) {
            p.orthoGen = -2;
            GLES30.glUniform4f(p.uOrtho, 2.0f, 2.0f, -1.0f, -1.0f);
            GLES30.glUniform1f(p.uZ, 0.0f);
        }
        bindTex1(from.tex);
        GLES30.glUniform2f(p.uInvTex, 1.0f / from.w, 1.0f / from.h);
        bindVao(unitVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
        statDraws++;
    }

    private void multisample(Fbo f) {
        if (f.ms != 0 || samples == 0) return;
        int[] n = new int[1];
        GLES30.glGenRenderbuffers(1, n, 0);
        f.msColor = n[0];
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, f.msColor);
        GLES30.glRenderbufferStorageMultisample(GLES30.GL_RENDERBUFFER, samples, GLES30.GL_RGBA8, f.w, f.h);
        GLES30.glGenFramebuffers(1, n, 0);
        f.ms = n[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, f.ms);
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_RENDERBUFFER, f.msColor);
        if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE) return;
        Log.w("DecayGL", "多重采样的层开不出来，退回普通的");
        GLES30.glDeleteFramebuffers(1, new int[]{f.ms}, 0);
        GLES30.glDeleteRenderbuffers(1, new int[]{f.msColor}, 0);
        f.ms = f.msColor = 0;
        samples = 0;
    }

    private static final int[] MS_COLOR = {GLES30.GL_COLOR_ATTACHMENT0};

    @Override
    public void openLayer(float padLogical, boolean tightBounds) {
        openLayerScaled(padLogical, tightBounds, curScale);
    }

    private void openLayerScaled(float padLogical, boolean tightBounds, float layerScale) {
        flush();
        int pad = Math.round(padLogical * layerScale);
        int baseW = Math.max(2, Math.round(screenW * (layerScale / scale)));
        int baseH = Math.max(2, Math.round(screenH * (layerScale / scale)));
        int lw = baseW + pad * 2, lh = baseH + pad * 2;
        boolean whole = padLogical == 0 && !tightBounds, withDepth = lightDepth == 0 && layerDepth <= 1 && !tightBounds && !whole;
        Fbo f = ensureFbo(layerPool, layerUsed++, lw, lh, withDepth);
        if (whole && samples > 0) multisample(f);
        int d = layerDepth++;
        openFbos[d] = f;
        openPad[d] = pad;
        openParentFbo[d] = curFbo;
        openParentW[d] = curW;
        openParentH[d] = curH;
        openParentScale[d] = curScale;
        openLayerScale[d] = layerScale;
        openTight[d] = tightBounds;
        tightActive = tightBounds;
        openMinX[d] = 1e9f;
        openMinY[d] = 1e9f;
        openMaxX[d] = -1e9f;
        openMaxY[d] = -1e9f;
        int mo = d * 6;
        openSavedMat[mo] = ma; openSavedMat[mo + 1] = mb; openSavedMat[mo + 2] = mc;
        openSavedMat[mo + 3] = md; openSavedMat[mo + 4] = me; openSavedMat[mo + 5] = mf;
        ma = md = 1; mb = mc = me = mf = 0;

        curFbo = whole && f.ms != 0 ? f.ms : f.id;
        curW = f.w;
        curH = f.h;
        curScale = layerScale;
        setOrthoLogical(f.w, f.h, curScale, pad, pad);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, curFbo);
        GLES30.glViewport(0, 0, f.w, f.h);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glClearColor(0, 0, 0, 0);
        if (f.depth != 0) {
            GLES30.glDepthMask(true);
            GLES30.glClearDepthf(1.0f);
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
            GLES30.glDepthMask(false);
        } else {
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
        }
        curBlendKey = -1;
    }

    @Override
    public void closeLayer(float blur, int lens, float[] u, Tex noise) {
        flush();
        int d = --layerDepth;
        Fbo f = openFbos[d];
        if (f.depth != 0) {
            GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateFboDepth, 0);
        }
        if (f.ms != 0 && curFbo == f.ms) {
            GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, f.ms);
            GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, f.id);
            GLES30.glBlitFramebuffer(0, 0, f.w, f.h, 0, 0, f.w, f.h, GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST);
            GLES30.glInvalidateFramebuffer(GLES30.GL_READ_FRAMEBUFFER, 1, MS_COLOR, 0);
        }
        int pad = openPad[d];
        float fScale = openLayerScale[d];
        boolean tight = openTight[d];
        tightActive = d > 0 && openTight[d - 1];
        curFbo = openParentFbo[d];
        curW = openParentW[d];
        curH = openParentH[d];
        curScale = openParentScale[d];
        int mo = d * 6;
        ma = openSavedMat[mo]; mb = openSavedMat[mo + 1]; mc = openSavedMat[mo + 2];
        md = openSavedMat[mo + 3]; me = openSavedMat[mo + 4]; mf = openSavedMat[mo + 5];
        int parentPad = d > 0 ? openPad[d - 1] : 0;
        setOrthoLogical(curW, curH, curScale, parentPad, parentPad);
        boolean lit = lightDepth == d + 1;
        if (lit) lightDepth = 0;
        curBlendKey = -1;
        boolean glowing = lit && lens == Paints.GRADE && u != null;
        if (glowing) {
            bloom(f, u[24]);
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, curFbo);
        GLES30.glViewport(0, 0, curW, curH);

        if (u != null) {
            u[0] = fScale;
            u[1] = u[2] = pad;
            float lx = -pad / fScale, ly = -pad / fScale;
            float rx = (f.w - pad) / fScale, ry = (f.h - pad) / fScale;
            float x0 = tx(lx, ly), y0 = ty(lx, ly);
            float x1 = tx(rx, ly), y1 = ty(rx, ly);
            float x2 = tx(lx, ry), y2 = ty(lx, ry);
            float x3 = tx(rx, ry), y3 = ty(rx, ry);
            trackBounds(x0, y0);
            trackBounds(x1, y1);
            trackBounds(x2, y2);
            trackBounds(x3, y3);

            boolean fastGrade = lens == Paints.GRADE && u[14] > 2000f
                    && Math.abs(u[6]) < 1e-4f && Math.abs(u[7]) < 0.15f
                    && Math.abs(u[8]) < 0.2f && Math.abs(u[9]) < 0.2f
                    && u[13] < 0.01f;
            boolean opaque = lens == Paints.GRADE || lens == Shaders.HALT;
            setBlendEnabled(!opaque);
            if (!opaque) blend(false, lumen);

            if (fastGrade) {
                useProg(pGradeFast.id);
                syncOrthoZ(pGradeFast, 0.0f);
                bindTex1(f.tex);
                if (glowing) bindTex2(glowPool[0].tex);
                float glowK = glowing ? 0.56f : 0.0f;
                if (!gfStateValid || f.w != gfLastW || f.h != gfLastH) {
                    gfLastW = f.w;
                    gfLastH = f.h;
                    GLES30.glUniform2f(pGradeFast.uInvContent, 1.0f / f.w, 1.0f / f.h);
                }
                if (!gfStateValid || glowK != gfLastGlowK) {
                    gfLastGlowK = glowK;
                    GLES30.glUniform1f(gfGlowKLoc, glowK);
                }
                if (!gfStateValid || u[0] != gfLastScale || pad != gfLastPad) {
                    gfLastScale = u[0];
                    gfLastPad = pad;
                    GLES30.glUniform4f(gfFrameLoc, u[0], u[1], u[2], u[3]);
                }
                if (!gfStateValid || u[25] != gfLastDark) {
                    gfLastDark = u[25];
                    GLES30.glUniform1f(gfDarkLoc, u[25]);
                }
                if (!gfStateValid || u[26] != gfLastGrey) {
                    gfLastGrey = u[26];
                    GLES30.glUniform1f(gfGreyLoc, u[26]);
                }
                if (!gfStateValid || u[27] != gfLastCold0 || u[28] != gfLastCold1 || u[29] != gfLastCold2) {
                    gfLastCold0 = u[27];
                    gfLastCold1 = u[28];
                    gfLastCold2 = u[29];
                    GLES30.glUniform3f(gfColdLoc, u[27], u[28], u[29]);
                }
                if (!gfStateValid || u[30] != gfLastFlash0 || u[31] != gfLastFlash1 || u[32] != gfLastFlash2 || u[33] != gfLastFlash3) {
                    gfLastFlash0 = u[30];
                    gfLastFlash1 = u[31];
                    gfLastFlash2 = u[32];
                    gfLastFlash3 = u[33];
                    GLES30.glUniform4f(gfFlashLoc, u[30], u[31], u[32], u[33]);
                }
                gfStateValid = true;
            } else {
                bindNoise(noise);
                Prog p = game(lens);
                useProg(p.id);
                syncOrthoZ(p, 0.0f);
                bindTex1(f.tex);
                if (lens == Paints.GRADE) {
                    if (gradeGlowLoc == -2) {
                        gradeGlowLoc = GLES30.glGetUniformLocation(p.id, "u_glow");
                        gradeGlowKLoc = GLES30.glGetUniformLocation(p.id, "u_glowK");
                        if (gradeGlowLoc >= 0) GLES30.glUniform1i(gradeGlowLoc, 2);
                    }
                    if (glowing) bindTex2(glowPool[0].tex);
                    GLES30.glUniform1f(gradeGlowKLoc, glowing ? 0.56f : 0.0f);
                }
                if (f.w != p.lastTW || f.h != p.lastTH) {
                    p.lastTW = f.w;
                    p.lastTH = f.h;
                    GLES30.glUniform2f(p.uInvContent, 1.0f / f.w, 1.0f / f.h);
                }
                uploadFloats(p, u, 0);
            }

            if (ma == 1f && md == 1f && mb == 0f && mc == 0f && me == 0f && mf == 0f) {
                if (gradeW != f.w || gradeH != f.h || gradePad != pad || gradeScale != fScale) {
                    gradeW = f.w;
                    gradeH = f.h;
                    gradePad = pad;
                    gradeScale = fScale;
                    vStdBuf.clear();
                    vStdFloat.put(0, lx); vStdFloat.put(1, ly); vStdFloat.put(2, 0f); vStdFloat.put(3, 0f); vStdInt.put(4, 0xFFFFFFFF);
                    vStdFloat.put(5, rx); vStdFloat.put(6, ly); vStdFloat.put(7, f.w); vStdFloat.put(8, 0f); vStdInt.put(9, 0xFFFFFFFF);
                    vStdFloat.put(10, lx); vStdFloat.put(11, ry); vStdFloat.put(12, 0f); vStdFloat.put(13, f.h); vStdInt.put(14, 0xFFFFFFFF);
                    vStdFloat.put(15, rx); vStdFloat.put(16, ry); vStdFloat.put(17, f.w); vStdFloat.put(18, f.h); vStdInt.put(19, 0xFFFFFFFF);
                    vStdBuf.position(0).limit(4 * STD_STRIDE);
                    bindVao(gradeVao);
                    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, gradeVbo);
                    GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 4 * STD_STRIDE, vStdBuf, GLES30.GL_STATIC_DRAW);
                    vStdBuf.limit(STD_VBO_BYTES);
                } else {
                    bindVao(gradeVao);
                }
                GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
            } else {
                drawRawQuadSkew(x0, y0, x1, y1, x2, y2, x3, y3, 0, 0, f.w, f.h, 0xFFFFFFFF);
            }
            if (opaque) setBlendEnabled(true);
            statDraws++;
        } else if (blur > 0.05f) {
            float pxL = 0, pxT = 0, pxR = f.w, pxB = f.h;
            if (tight && openMaxX[d] >= openMinX[d]) {
                float margin = blur * fScale * 2.5f + 8;
                pxL = Math.max(0, openMinX[d] * fScale + pad - margin);
                pxT = Math.max(0, openMinY[d] * fScale + pad - margin);
                pxR = Math.min(f.w, openMaxX[d] * fScale + pad + margin);
                pxB = Math.min(f.h, openMaxY[d] * fScale + pad + margin);
            }
            int hw = Math.max(2, (f.w + 1) / 2), hh = Math.max(2, (f.h + 1) / 2);
            Fbo s0 = ensureFbo(blurScratch, 0, hw, hh, false);
            Fbo s1 = ensureFbo(blurScratch, 1, hw, hh, false);

            boolean useScissor = tight && openMaxX[d] >= openMinX[d];
            float minU_f = pxL / f.w, maxU_f = pxR / f.w;
            float minV_f = 1.0f - pxB / f.h, maxV_f = 1.0f - pxT / f.h;
            int sx0 = Math.max(0, (int) (pxL * 0.5f)), sx1 = Math.min(hw, (int) Math.ceil(pxR * 0.5f));
            int sy0 = Math.max(0, (int) ((f.h - pxB) * 0.5f)), sy1 = Math.min(hh, (int) Math.ceil((f.h - pxT) * 0.5f));
            int ex0 = Math.max(0, sx0 - 2), ex1 = Math.min(hw, sx1 + 2);
            int ey0 = Math.max(0, sy0 - 2), ey1 = Math.min(hh, sy1 + 2);

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, s0.id);
            GLES30.glViewport(0, 0, s0.w, s0.h);
            setBlendEnabled(false);
            if (useScissor) {
                GLES30.glEnable(GLES30.GL_SCISSOR_TEST);
                GLES30.glScissor(ex0, ey0, Math.max(1, ex1 - ex0), Math.max(1, ey1 - ey0));
                GLES30.glClearColor(0, 0, 0, 0);
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
                GLES30.glScissor(sx0, sy0, Math.max(1, sx1 - sx0), Math.max(1, sy1 - sy0));
            } else {
                GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateFboColor, 0);
            }
            useProg(pBlurDown.id);
            pBlurDown.orthoGen = -1;
            GLES30.glUniform4f(pBlurDown.uOrtho, 2.0f / s0.w, 2.0f / s0.h, -1.0f, -1.0f);
            GLES30.glUniform1f(pBlurDown.uZ, 0.0f);
            bindTex1(f.tex);
            GLES30.glUniform2f(pBlurDown.uInvTex, 1.0f / f.w, 1.0f / f.h);
            GLES30.glUniform2f(blurDownMinLoc, minU_f, minV_f);
            GLES30.glUniform2f(blurDownMaxLoc, maxU_f, maxV_f);
            drawRawQuad(sx0, sy0, sx1, sy1, (sx0 * 2f) / f.w, (sy0 * 2f) / f.h, (sx1 * 2f) / f.w, (sy1 * 2f) / f.h, 0xFFFFFFFF);
            statDraws++;

            float step = Math.max(0.5f, (blur * fScale * 0.57735f) * 0.5f * 0.55f);
            float minU_s = (sx0 + 0.5f) / s0.w, maxU_s = Math.max(minU_s, (sx1 - 0.5f) / s0.w);
            float minV_s = (sy0 + 0.5f) / s0.h, maxV_s = Math.max(minV_s, (sy1 - 0.5f) / s0.h);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, s1.id);
            GLES30.glViewport(0, 0, s1.w, s1.h);
            if (useScissor) {
                GLES30.glScissor(ex0, ey0, Math.max(1, ex1 - ex0), Math.max(1, ey1 - ey0));
                GLES30.glClearColor(0, 0, 0, 0);
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
                GLES30.glScissor(sx0, sy0, Math.max(1, sx1 - sx0), Math.max(1, sy1 - sy0));
            } else {
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateFboColor, 0);
            }
            useProg(pBlurSep.id);
            pBlurSep.orthoGen = -1;
            GLES30.glUniform4f(pBlurSep.uOrtho, 2.0f / s1.w, 2.0f / s1.h, -1.0f, -1.0f);
            GLES30.glUniform1f(pBlurSep.uZ, 0.0f);
            bindTex1(s0.tex);
            GLES30.glUniform2f(blurSepDirLoc, step / s0.w, 0.0f);
            GLES30.glUniform2f(blurSepMinLoc, minU_s, minV_s);
            GLES30.glUniform2f(blurSepMaxLoc, maxU_s, maxV_s);
            drawRawQuad(sx0, sy0, sx1, sy1, (float) sx0 / s0.w, (float) sy0 / s0.h, (float) sx1 / s0.w, (float) sy1 / s0.h, 0xFFFFFFFF);
            statDraws++;

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, s0.id);
            GLES30.glViewport(0, 0, s0.w, s0.h);
            if (useScissor) {
                GLES30.glScissor(ex0, ey0, Math.max(1, ex1 - ex0), Math.max(1, ey1 - ey0));
                GLES30.glClearColor(0, 0, 0, 0);
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT);
                GLES30.glScissor(sx0, sy0, Math.max(1, sx1 - sx0), Math.max(1, sy1 - sy0));
            } else {
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateFboColor, 0);
            }
            bindTex1(s1.tex);
            GLES30.glUniform2f(blurSepDirLoc, 0.0f, step / s1.h);
            GLES30.glUniform2f(blurSepMinLoc, (sx0 + 0.5f) / s1.w, (sy0 + 0.5f) / s1.h);
            GLES30.glUniform2f(blurSepMaxLoc, Math.max((sx0 + 0.5f) / s1.w, (sx1 - 0.5f) / s1.w), Math.max((sy0 + 0.5f) / s1.h, (sy1 - 0.5f) / s1.h));
            drawRawQuad(sx0, sy0, sx1, sy1, (float) sx0 / s1.w, (float) sy0 / s1.h, (float) sx1 / s1.w, (float) sy1 / s1.h, 0xFFFFFFFF);
            statDraws++;

            if (useScissor) GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
            setBlendEnabled(true);
            blend(false, lumen);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, curFbo);
            GLES30.glViewport(0, 0, curW, curH);

            useProg(pTex.id);
            syncOrthoZ(pTex, 0.0f);
            lastTexInvW = lastTexInvH = lastTexLift = -1;
            GLES30.glUniform2f(pTex.uInvTex, 1.0f, 1.0f);
            GLES30.glUniform3f(pTex.uLift, 0, 0, 0);
            bindTex1(s0.tex);
            float u0 = (sx0 + 0.5f) / s0.w, u1 = Math.max(u0, (sx1 - 0.5f) / s0.w);
            float vTop = Math.max((sy0 + 0.5f) / s0.h, (sy1 - 0.5f) / s0.h), vBot = (sy0 + 0.5f) / s0.h;
            float lx = (sx0 * 2f + 1f - pad) / fScale, ly = (f.h - (sy1 * 2f - 1f) - pad) / fScale;
            float rx = (sx1 * 2f - 1f - pad) / fScale, ry = (f.h - (sy0 * 2f + 1f) - pad) / fScale;
            float x0 = tx(lx, ly), y0 = ty(lx, ly);
            float x1 = tx(rx, ly), y1 = ty(rx, ly);
            float x2 = tx(lx, ry), y2 = ty(lx, ry);
            float x3 = tx(rx, ry), y3 = ty(rx, ry);
            trackBounds(x0, y0);
            trackBounds(x1, y1);
            trackBounds(x2, y2);
            trackBounds(x3, y3);
            drawRawQuadSkew(x0, y0, x1, y1, x2, y2, x3, y3, u0, vTop, u1, vBot, 0xFFFFFFFF);
            statDraws++;
        } else {
            useProg(pTex.id);
            syncOrthoZ(pTex, 0.0f);
            lastTexInvW = lastTexInvH = lastTexLift = -1;
            GLES30.glUniform2f(pTex.uInvTex, 1.0f, 1.0f);
            GLES30.glUniform3f(pTex.uLift, 0, 0, 0);
            bindTex1(f.tex);
            setBlendEnabled(true);
            blend(false, lumen);
            float lx = -pad / fScale, ly = -pad / fScale, rx = (f.w - pad) / fScale, ry = (f.h - pad) / fScale;
            float x0 = tx(lx, ly), y0 = ty(lx, ly);
            float x1 = tx(rx, ly), y1 = ty(rx, ly);
            float x2 = tx(lx, ry), y2 = ty(lx, ry);
            float x3 = tx(rx, ry), y3 = ty(rx, ry);
            trackBounds(x0, y0);
            trackBounds(x1, y1);
            trackBounds(x2, y2);
            trackBounds(x3, y3);
            drawRawQuadSkew(x0, y0, x1, y1, x2, y2, x3, y3, 0, 1, 1, 0, 0xFFFFFFFF);
            statDraws++;
        }

        layerUsed--;
    }

    // ---------------------------------------------------------------- 文字图集

    private static int quantizePx(int raw) {
        if (raw <= 48) return Math.max(8, ((raw + 1) / 2) * 2);
        if (raw <= 120) return ((raw + 2) / 4) * 4;
        return ((raw + 4) / 8) * 8;
    }

    private static boolean isAsciiDynamic(String s) {
        int len = s.length();
        if (len <= 1) return false;
        for (int i = 0; i < len; i++) {
            char ch = s.charAt(i);
            if (!((ch >= '0' && ch <= '9') || ch == ':' || ch == '.' || ch == '-' || ch == '/'
                    || ch == '%' || ch == ' ' || ch == '+' || ch == 'F' || ch == 'P' || ch == 'S'
                    || ch == 'H' || ch == 'z')) {
                return false;
            }
        }
        return true;
    }

    private GlyphEntry getGlyph(String str, int cachedPx) {
        long key = ((long) str.hashCode() << 16) ^ cachedPx;
        GlyphEntry e = taMap.get(key);
        if (e == null || !e.str.equals(str) || e.pxSize != cachedPx) {
            e = renderGlyph(str, cachedPx, key);
        }
        e.lastUsed = ++taClock;
        return e;
    }

    @Override
    public void text(String str, float x, float y, float size, int color, int align) {
        if (str == null || str.isEmpty() || (color >>> 24) == 0) return;
        float exactPx = Math.max(8f, size * scale);
        int cachedPx = quantizePx(Math.round(exactPx));
        float ratio = exactPx / cachedPx;
        float invScale = ratio / scale;
        int pm = unpremulTint(color);

        if (isAsciiDynamic(str)) {
            int len = str.length();
            float totalAdv = 0f;
            for (int i = 0; i < len; i++) {
                char ch = str.charAt(i);
                GlyphEntry ge = getGlyph(ASCII_CH[ch], cachedPx);
                totalAdv += ge.advance * invScale;
            }
            float curX = align == CENTER ? x - totalAdv * 0.5f : align == RIGHT ? x - totalAdv : x;
            for (int i = 0; i < len; i++) {
                char ch = str.charAt(i);
                GlyphEntry e = getGlyph(ASCII_CH[ch], cachedPx);
                if (ch != ' ') {
                    float lw = e.w * invScale, lh = e.h * invScale, baseOff = e.baseline * invScale;
                    float dx = curX - 2f * invScale;
                    float dy = y - baseOff;
                    ensureBatch(MODE_TEX, taTex, TA_SIZE, TA_SIZE, 0, false, 4, 6);
                    int base = stdBase();
                    putStd(tx(dx, dy), ty(dx, dy), e.x, e.y, pm);
                    putStd(tx(dx + lw, dy), ty(dx + lw, dy), e.x + e.w, e.y, pm);
                    putStd(tx(dx, dy + lh), ty(dx, dy + lh), e.x, e.y + e.h, pm);
                    putStd(tx(dx + lw, dy + lh), ty(dx + lw, dy + lh), e.x + e.w, e.y + e.h, pm);
                    putQuadIdx(base);
                }
                curX += e.advance * invScale;
            }
            return;
        }

        GlyphEntry e = getGlyph(str, cachedPx);
        float lw = e.w * invScale, lh = e.h * invScale, baseOff = e.baseline * invScale;
        float dx = align == CENTER ? x - lw * 0.5f : align == RIGHT ? x - lw : x;
        float dy = y - baseOff;
        ensureBatch(MODE_TEX, taTex, TA_SIZE, TA_SIZE, 0, false, 4, 6);
        int base = stdBase();
        putStd(tx(dx, dy), ty(dx, dy), e.x, e.y, pm);
        putStd(tx(dx + lw, dy), ty(dx + lw, dy), e.x + e.w, e.y, pm);
        putStd(tx(dx, dy + lh), ty(dx, dy + lh), e.x, e.y + e.h, pm);
        putStd(tx(dx + lw, dy + lh), ty(dx + lw, dy + lh), e.x + e.w, e.y + e.h, pm);
        putQuadIdx(base);
    }

    private GlyphEntry renderGlyph(String str, int pxSize, long key) {
        textPaint.setTextSize(pxSize);
        textPaint.getFontMetrics(textFm);
        float adv = textPaint.measureText(str);
        int w = Math.max(4, (int) Math.ceil(adv) + 4);
        int h = Math.max(4, (int) Math.ceil(textFm.descent - textFm.ascent) + 4);
        if (taPenX + w + 2 > TA_SIZE) {
            taPenX = 2;
            taPenY += taShelfH + 2;
            taShelfH = 0;
        }
        if (taPenY + h + 2 > TA_SIZE) {
            // 先冲刷队列，再 orphan 贴图缓冲，避免在飞帧读取到被覆盖的旧字形引起闪烁
            flush();
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, taTex);
            curTex1Id = taTex;
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, TA_SIZE, TA_SIZE, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
            taPenX = 2;
            taPenY = 2;
            taShelfH = 0;
            taMap.clear();
        }
        if (taScratch == null || taScratch.getWidth() < w || taScratch.getHeight() < h) {
            int sw = Math.max(taScratch == null ? 128 : taScratch.getWidth(), (w + 63) & ~63);
            int sh = Math.max(taScratch == null ? 128 : taScratch.getHeight(), (h + 63) & ~63);
            if (taScratch != null) taScratch.recycle();
            taScratch = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
            taCanvas = new Canvas(taScratch);
            int bytes = sw * sh * 4;
            taRowBuf = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
            taUploadBuf = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
            taTmpBytes = new byte[bytes];
        }
        taCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        float baseline = -textFm.ascent + 2;
        taCanvas.drawText(str, 2, baseline, textPaint);

        int sw = taScratch.getWidth();
        int rowBytes = w * 4;
        int strideBytes = sw * 4;
        taRowBuf.clear();
        taScratch.copyPixelsToBuffer(taRowBuf);
        taRowBuf.position(0);
        taUploadBuf.clear();
        if (w == sw) {
            taRowBuf.limit(h * rowBytes);
            taUploadBuf.put(taRowBuf);
        } else {
            for (int row = 0; row < h; row++) {
                taRowBuf.position(row * strideBytes);
                taRowBuf.get(taTmpBytes, row * rowBytes, rowBytes);
            }
            taUploadBuf.put(taTmpBytes, 0, h * rowBytes);
        }
        taUploadBuf.flip();

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, taTex);
        curTex1Id = taTex;
        GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, taPenX, taPenY, w, h, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, taUploadBuf);

        GlyphEntry e = new GlyphEntry();
        e.str = str;
        e.pxSize = pxSize;
        e.x = taPenX;
        e.y = taPenY;
        e.w = w;
        e.h = h;
        e.baseline = baseline;
        e.advance = adv;
        taPenX += w + 2;
        if (h > taShelfH) taShelfH = h;
        taMap.put(key, e);
        return e;
    }

    private static boolean eq(float a, float b) {
        return Math.abs(a - b) < 1e-3f;
    }
}
