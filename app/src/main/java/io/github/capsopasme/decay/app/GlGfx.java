package io.github.capsopasme.decay.app;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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

    private static final int MAX_VERTS = 32768;
    private static final int MAX_INDICES = 98304;
    private static final int RING = 6;
    private static final int MAP_FLAGS = GLES30.GL_MAP_WRITE_BIT | GLES30.GL_MAP_UNSYNCHRONIZED_BIT;
    // 标准顶点: x, y, u, v (4 floats) + rgba8 (1 int) = 20 bytes; PRIMITIVE 加 px, py (2 floats) = 28 bytes
    private static final int STD_STRIDE = 20;
    private static final int PRIM_STRIDE = 28;
    private static final int VBO_BYTES = MAX_VERTS * PRIM_STRIDE;

    private static final int MODE_NONE = 0, MODE_SOLID = 1, MODE_TEX = 2, MODE_PRIM = 3;

    // ---------------------------------------------------------------- 着色器句柄

    private static final class Prog {
        final int id;
        final int uOrtho, uZ, uTex, uInvTex, uLift;
        final int uNoise, uDens, uInvDens, uContent, uInvContent, uInvVol, uVol;
        final int[] u;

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
            if (floatNames != null) {
                u = new int[floatNames.length];
                for (int i = 0; i < floatNames.length; i++) {
                    String name = "u_" + floatNames[i].substring(0, floatNames[i].indexOf(':'));
                    u[i] = GLES30.glGetUniformLocation(id, name);
                }
            } else {
                u = null;
            }
        }
    }

    private Prog pSolid, pTex, pPrim, pVig, pBlurDown, pBlurSep;
    private int vigResLoc, vigDarkLoc;
    private int blurDownMinLoc, blurDownMaxLoc;
    private int blurSepDirLoc, blurSepMinLoc, blurSepMaxLoc;
    private final Prog[] pGame = new Prog[Paints.ALL];

    /** 着色器用到才编译；开场时 {@link #warm} 先把要用的都编好 */
    private Prog game(int i) {
        if (pGame[i] == null) pGame[i] = new Prog(GlShaders.VS_QUAD, i < GlShaders.GAME_COUNT ? GlShaders.GAME_FS[i] : GlPaint.FS[i - GlShaders.GAME_COUNT], Paints.uniforms(i));
        return pGame[i];
    }

    void warm(int... ids) {
        for (int i : ids) game(i);
    }

    /** 读进来的素材；开场时一帧传一张，跑到新地方就不会顿一下 */
    private static final java.util.ArrayList<Tex> named = new java.util.ArrayList<>();
    private int warmed;

    private void warmNext() {
        while (warmed < named.size()) {
            Tex t = named.get(warmed++);
            if (((GlTex) t.cache).id != 0) continue;
            ensureTex(t);
            return;
        }
    }

    // ---------------------------------------------------------------- GL 缓冲与状态

    private final int[] vbos = new int[RING], ibos = new int[RING];
    private final int[] vaoStdRing = new int[RING], vaoPrimRing = new int[RING];
    private final long[] ringFence = new long[RING];
    private int ringIdx, vbo, ibo, vaoStd, vaoPrim;
    private final ByteBuffer vBuf = ByteBuffer.allocateDirect(VBO_BYTES).order(ByteOrder.nativeOrder());
    private final FloatBuffer vFloat = vBuf.asFloatBuffer();
    private final java.nio.IntBuffer vInt = vBuf.asIntBuffer();
    private final ByteBuffer iBuf = ByteBuffer.allocateDirect(MAX_INDICES * 2).order(ByteOrder.nativeOrder());
    private final ShortBuffer iShort = iBuf.asShortBuffer();
    private int vByteOff, iByteOff;

    private int batchMode = MODE_NONE;
    private int batchTexId, batchTexW, batchTexH, batchLift;
    private boolean batchAdd;
    private int batchVerts, batchIndices;
    private float drawZ = 0.0f;
    private boolean depthPrepass, depthTesting;

    // 屏幕与层状态
    private int screenW, screenH;
    private float scale = 1.0f;
    private int curFbo, curW, curH;
    private float curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY;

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

    /** 整屏的层用几倍采样抹平边缘；硬件不肯就退到 0 */
    private int samples = 4;

    private final Fbo[] layerPool = new Fbo[4];
    private final Fbo[] blurScratch = new Fbo[2];
    private int layerUsed, layerDepth;
    private final Fbo[] openFbos = new Fbo[4];
    private final int[] openPad = new int[4];
    private final int[] openParentFbo = new int[4];
    private final int[] openParentW = new int[4];
    private final int[] openParentH = new int[4];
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

    private static final class GlyphEntry {
        String str;
        int pxSize;
        int x, y, w, h;
        float baseline; // 从位图顶到基线的物理像素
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
    private final int[] invalidateFboDepth = {GLES30.GL_DEPTH_ATTACHMENT};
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
            named.add(t);
            return t;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void initGl() {
        pSolid = new Prog(GlShaders.VS_QUAD, GlShaders.FS_SOLID, null);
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
        pGlowDown = new Prog(GlShaders.VS_QUAD, GlShaders.FS_GLOW_DOWN, null);
        pGlowUp = new Prog(GlShaders.VS_QUAD, GlShaders.FS_GLOW_UP, null);
        glowTintLoc = GLES30.glGetUniformLocation(pGlowUp.id, "u_tint");
        java.util.Arrays.fill(glowPool, null);
        gradeGlowLoc = -2;
        blurSepDirLoc = GLES30.glGetUniformLocation(pBlurSep.id, "u_dir");
        blurSepMinLoc = GLES30.glGetUniformLocation(pBlurSep.id, "u_minUv");
        blurSepMaxLoc = GLES30.glGetUniformLocation(pBlurSep.id, "u_maxUv");
        java.util.Arrays.fill(pGame, null);

        int[] bufs = new int[RING * 2];
        GLES30.glGenBuffers(RING * 2, bufs, 0);
        int[] vaos = new int[RING * 2];
        GLES30.glGenVertexArrays(RING * 2, vaos, 0);
        for (int r = 0; r < RING; r++) {
            vbos[r] = bufs[r * 2];
            ibos[r] = bufs[r * 2 + 1];
            vaoStdRing[r] = vaos[r * 2];
            vaoPrimRing[r] = vaos[r * 2 + 1];
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[r]);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, VBO_BYTES, null, GLES30.GL_STREAM_DRAW);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibos[r]);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, MAX_INDICES * 2, null, GLES30.GL_STREAM_DRAW);

            GLES30.glBindVertexArray(vaoStdRing[r]);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[r]);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibos[r]);
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 0);
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, 8);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, 16);

            GLES30.glBindVertexArray(vaoPrimRing[r]);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[r]);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibos[r]);
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, 0);
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, 8);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, PRIM_STRIDE, 16);
            GLES30.glEnableVertexAttribArray(3);
            GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, 20);
        }
        ringIdx = 0;
        vbo = vbos[0];
        ibo = ibos[0];
        vaoStd = vaoStdRing[0];
        vaoPrim = vaoPrimRing[0];
        java.util.Arrays.fill(ringFence, 0);
        GLES30.glBindVertexArray(0);

        initRockCache();
        initTextAtlas();

        // 清理旧的缓存引用（Surface 重建后）
        for (GlTex gt : allTex) gt.id = 0;
        allTex.clear();
        warmed = 0;
        noiseTexId = 0;
        vByteOff = 0;
        iByteOff = 0;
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
        rcFbo = rcTex = 0;
        taTex = 0;
        taMap.clear();
        rcMap.clear();
        for (RockSlot s : rcSlots) s.valid = false;
        for (int i = 0; i < layerPool.length; i++) layerPool[i] = null;
        for (int i = 0; i < blurScratch.length; i++) blurScratch[i] = null;
        java.util.Arrays.fill(ringFence, 0);
    }

    private void initRockCache() {
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        rcTex = tex[0];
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
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            int[] ids = new int[1];
            GLES30.glGenTextures(1, ids, 0);
            gt.id = ids[0];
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
            } else if (gt.isRg) {
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
                smokeBuf.clear();
                smokeBuf.put(t.rg, 0, t.w * t.h * 2).flip();
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RG8, t.w, t.h, 0, GLES30.GL_RG, GLES30.GL_UNSIGNED_BYTE, smokeBuf);
                gt.version = t.version;
            } else {
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
                ByteBuffer rgba = packRgba(t.px, t.w * t.h);
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, t.w, t.h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, rgba);
                gt.version = t.version;
            }
            allTex.add(gt);
        } else if (t.rg != null && gt.version != t.version) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gt.id);
            smokeBuf.clear();
            smokeBuf.put(t.rg, 0, t.w * t.h * 2).flip();
            GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, t.w, t.h, GLES30.GL_RG, GLES30.GL_UNSIGNED_BYTE, smokeBuf);
            gt.version = t.version;
        } else if (t.px != null && gt.version != t.version) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gt.id);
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

    private void bindNoise(Tex noise) {
        if (noise == null) return;
        int id = ensureTex(noise).id;
        noiseTexId = id;
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id);
    }

    // ---------------------------------------------------------------- 帧生命周期

    void beginFrame(int w, int h, float s) {
        screenW = w;
        screenH = h;
        scale = s;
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
        layerUsed = 0;
        layerDepth = 0;
        matTop = 0;
        ma = md = 1;
        mb = mc = me = mf = 0;
        batchMode = MODE_NONE;
        batchVerts = 0;
        batchIndices = 0;
        drawZ = 0;
        depthPrepass = false;
        depthTesting = false;
        statDraws = 0;
        statFlushes = 0;
        statRockHits = 0;
        statRockMisses = 0;
        // 6 缓冲流式 VBO/IBO 轮转 + fence 同步，杜绝 GPU 读取与 CPU 写入竞态导致的闪屏
        GLES30.glBindVertexArray(0);
        ringIdx = (ringIdx + 1) % RING;
        if (ringFence[ringIdx] != 0) {
            GLES30.glClientWaitSync(ringFence[ringIdx], GLES30.GL_SYNC_FLUSH_COMMANDS_BIT, 1_000_000_000L);
            GLES30.glDeleteSync(ringFence[ringIdx]);
            ringFence[ringIdx] = 0;
        }
        vbo = vbos[ringIdx];
        ibo = ibos[ringIdx];
        vaoStd = vaoStdRing[ringIdx];
        vaoPrim = vaoPrimRing[ringIdx];
        vByteOff = 0;
        iByteOff = 0;

        setOrthoLogical(w, h, s, 0, 0);
        warmNext();
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glViewport(0, 0, w, h);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glColorMask(true, true, true, true);
        GLES30.glDepthMask(true);
        GLES30.glClearColor(0.92f, 0.91f, 0.89f, 1.0f);
        GLES30.glClearDepthf(1.0f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glDepthMask(false);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        // 绑定 noise 到 unit 0 常驻
        if (noiseTexId != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, noiseTexId);
        }
    }

    void endFrame() {
        flush();
        GLES30.glBindVertexArray(0);
        // TBDR 优化：主缓冲 Depth 无需回写 DRAM
        GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateBuf, 0);
        if (ringFence[ringIdx] != 0) GLES30.glDeleteSync(ringFence[ringIdx]);
        ringFence[ringIdx] = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
    }

    private void setOrthoLogical(int pxW, int pxH, float s, float originX, float originY) {
        // x_ndc = (x_logical * s + originX) * (2/pxW) - 1
        // y_ndc = 1 - (y_logical * s + originY) * (2/pxH)
        curOrthoSX = 2.0f * s / pxW;
        curOrthoSY = -2.0f * s / pxH;
        curOrthoOX = 2.0f * originX / pxW - 1.0f;
        curOrthoOY = 1.0f - 2.0f * originY / pxH;
    }

    private void setOrthoPx(int pxW, int pxH) {
        curOrthoSX = 2.0f / pxW;
        curOrthoSY = -2.0f / pxH;
        curOrthoOX = -1.0f;
        curOrthoOY = 1.0f;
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
        GLES30.glDisable(GLES30.GL_BLEND);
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
        GLES30.glEnable(GLES30.GL_BLEND);
        blend(false);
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
        if (layerDepth > 0 && openTight[layerDepth - 1]) {
            int d = layerDepth - 1;
            if (x < openMinX[d]) openMinX[d] = x;
            if (x > openMaxX[d]) openMaxX[d] = x;
            if (y < openMinY[d]) openMinY[d] = y;
            if (y > openMaxY[d]) openMaxY[d] = y;
        }
    }

    // ---------------------------------------------------------------- 颜色工具 (ARGB -> 预乘 RGBA little-endian int)

    private static int premul(int argb) {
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

    // ---------------------------------------------------------------- 批处理刷新

    private void ensureBatch(int mode, int texId, int texW, int texH, int lift, boolean add, int needVerts, int needIdx) {
        int stride = mode == MODE_PRIM ? PRIM_STRIDE : STD_STRIDE;
        boolean same = batchMode == mode && batchAdd == add
                && (mode != MODE_TEX || (batchTexId == texId && batchLift == lift));
        if (!same || batchVerts + needVerts > MAX_VERTS || batchIndices + needIdx > MAX_INDICES
                || (vByteOff + (batchVerts + needVerts) * stride) > VBO_BYTES
                || (iByteOff + (batchIndices + needIdx) * 2) > MAX_INDICES * 2) {
            flush();
            if (vByteOff + needVerts * stride > VBO_BYTES) {
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, VBO_BYTES, null, GLES30.GL_STREAM_DRAW);
                vByteOff = 0;
            }
            if (iByteOff + needIdx * 2 > MAX_INDICES * 2) {
                GLES30.glBindVertexArray(0);
                GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
                GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, MAX_INDICES * 2, null, GLES30.GL_STREAM_DRAW);
                iByteOff = 0;
            }
            batchMode = mode;
            batchTexId = texId;
            batchTexW = texW;
            batchTexH = texH;
            batchLift = lift;
            batchAdd = add;
            batchVerts = 0;
            batchIndices = 0;
            vFloat.clear();
            iShort.clear();
        }
    }

    private void uploadBuffers(int targetVao, int vBase, int vBytes, int iBase, int iBytes) {
        GLES30.glBindVertexArray(targetVao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        vBuf.position(0).limit(vBytes);
        ByteBuffer vDst = (ByteBuffer) GLES30.glMapBufferRange(GLES30.GL_ARRAY_BUFFER, vBase, vBytes, MAP_FLAGS);
        if (vDst != null) {
            vDst.put(vBuf);
            GLES30.glUnmapBuffer(GLES30.GL_ARRAY_BUFFER);
        } else {
            GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, vBase, vBytes, vBuf);
        }
        vBuf.limit(VBO_BYTES);

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
        iBuf.position(0).limit(iBytes);
        ByteBuffer iDst = (ByteBuffer) GLES30.glMapBufferRange(GLES30.GL_ELEMENT_ARRAY_BUFFER, iBase, iBytes, MAP_FLAGS);
        if (iDst != null) {
            iDst.put(iBuf);
            GLES30.glUnmapBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER);
        } else {
            GLES30.glBufferSubData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iBase, iBytes, iBuf);
        }
        iBuf.limit(MAX_INDICES * 2);
    }

    private void flush() {
        if (batchIndices == 0) {
            batchMode = MODE_NONE;
            batchVerts = 0;
            return;
        }
        int stride = batchMode == MODE_PRIM ? PRIM_STRIDE : STD_STRIDE;
        int vBytes = batchVerts * stride;
        int iBytes = batchIndices * 2;
        int vBase = vByteOff;
        int iBase = iByteOff;
        int targetVao = batchMode == MODE_PRIM ? vaoPrim : vaoStd;

        uploadBuffers(targetVao, vBase, vBytes, iBase, iBytes);

        if (!depthPrepass) {
            blend(batchAdd);
        }

        if (batchMode == MODE_SOLID) {
            GLES30.glUseProgram(pSolid.id);
            GLES30.glUniform4f(pSolid.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
            GLES30.glUniform1f(pSolid.uZ, drawZ);
            GLES30.glBindVertexArray(vaoStd);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase + 8);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, vBase + 16);
        } else if (batchMode == MODE_TEX) {
            GLES30.glUseProgram(pTex.id);
            GLES30.glUniform4f(pTex.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
            GLES30.glUniform1f(pTex.uZ, drawZ);
            GLES30.glUniform1i(pTex.uTex, 1);
            GLES30.glUniform2f(pTex.uInvTex, 1.0f / batchTexW, 1.0f / batchTexH);
            if (batchLift == 0) {
                GLES30.glUniform3f(pTex.uLift, 0, 0, 0);
            } else {
                GLES30.glUniform3f(pTex.uLift, ((batchLift >> 16) & 255) / 255f, ((batchLift >> 8) & 255) / 255f, (batchLift & 255) / 255f);
            }
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, batchTexId);
            GLES30.glBindVertexArray(vaoStd);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase + 8);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, vBase + 16);
        } else {
            GLES30.glUseProgram(pPrim.id);
            GLES30.glUniform4f(pPrim.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
            GLES30.glUniform1f(pPrim.uZ, drawZ);
            GLES30.glBindVertexArray(vaoPrim);
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, vBase);
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, vBase + 8);
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, PRIM_STRIDE, vBase + 16);
            GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, PRIM_STRIDE, vBase + 20);
        }

        GLES30.glDrawElements(GLES30.GL_TRIANGLES, batchIndices, GLES30.GL_UNSIGNED_SHORT, iBase);
        statDraws++;
        statFlushes++;

        // 128-byte align for Adreno 740 L2 cache line / glMapBufferRange
        vByteOff = (vBase + vBytes + 127) & ~127;
        iByteOff = (iBase + iBytes + 127) & ~127;
        batchMode = MODE_NONE;
        batchVerts = 0;
        batchIndices = 0;
    }

    private void putStd(float x, float y, float u, float v, int pmCol) {
        int o = batchVerts * 5;
        vFloat.put(o, x);
        vFloat.put(o + 1, y);
        vFloat.put(o + 2, u);
        vFloat.put(o + 3, v);
        vInt.put(o + 4, pmCol);
        trackBounds(x, y);
        batchVerts++;
    }

    private void putPrim(float x, float y, float u, float v, int pmCol, float p0, float p1) {
        int o = batchVerts * 7;
        vFloat.put(o, x);
        vFloat.put(o + 1, y);
        vFloat.put(o + 2, u);
        vFloat.put(o + 3, v);
        vInt.put(o + 4, pmCol);
        vFloat.put(o + 5, p0);
        vFloat.put(o + 6, p1);
        trackBounds(x, y);
        batchVerts++;
    }

    private void putQuadIdx(int base) {
        iShort.put(batchIndices++, (short) base);
        iShort.put(batchIndices++, (short) (base + 1));
        iShort.put(batchIndices++, (short) (base + 2));
        iShort.put(batchIndices++, (short) (base + 2));
        iShort.put(batchIndices++, (short) (base + 1));
        iShort.put(batchIndices++, (short) (base + 3));
    }

    // ---------------------------------------------------------------- 基础图元

    @Override
    public void rect(float l, float t, float r, float b, int color) {
        if ((color >>> 24) == 0) return;
        ensureBatch(MODE_SOLID, 0, 0, 0, 0, false, 4, 6);
        int base = batchVerts, pm = premul(color);
        putStd(tx(l, t), ty(l, t), 0, 0, pm);
        putStd(tx(r, t), ty(r, t), 0, 0, pm);
        putStd(tx(l, b), ty(l, b), 0, 0, pm);
        putStd(tx(r, b), ty(r, b), 0, 0, pm);
        putQuadIdx(base);
    }

    @Override
    public void circle(float x, float y, float r, int color) {
        if (r <= 0 || (color >>> 24) == 0) return;
        float pad = r + 1.5f / scale;
        float ext = pad / r;
        float fw = 1.0f / (r * scale);
        ensureBatch(MODE_PRIM, 0, 0, 0, 0, false, 4, 6);
        int base = batchVerts, pm = premul(color);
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
        int base = batchVerts, pm = premul(color);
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
        float aa = 1.5f / Math.max(scale, 0.1f);
        float e = hw + aa;
        float halfRatio = len * 0.5f / hw;
        float uEnd = (len * 0.5f + e) / hw;
        float vEnd = e / hw;
        float mx = (x1 + x2) * 0.5f, my = (y1 + y2) * 0.5f;
        float lx = ux * (len * 0.5f + e), ly = uy * (len * 0.5f + e);
        float px = nx * e, py = ny * e;
        ensureBatch(MODE_PRIM, 0, 0, 0, 0, false, 4, 6);
        int base = batchVerts, pm = premul(color);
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
        int base = batchVerts;
        for (int i = 0; i < m; i++) {
            putStd(tmpPolyXy[i * 2], tmpPolyXy[i * 2 + 1], 0, 0, tmpTriCol[i]);
        }
        for (int i = 0; i < triCount; i++) {
            iShort.put(batchIndices++, (short) (base + tmpTriIdx[i]));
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
        if (t == null) {
            ensureBatch(MODE_SOLID, 0, 0, 0, 0, add, verts, count);
            int base = batchVerts;
            for (int i = 0; i < verts; i++) {
                float x = xy[i * 2], y = xy[i * 2 + 1];
                putStd(tx(x, y), ty(x, y), 0, 0, premul(colors[i]));
            }
            for (int i = 0; i < count; i++) iShort.put(batchIndices++, (short) (base + idx[i]));
        } else {
            GlTex gt = ensureTex(t);
            ensureBatch(MODE_TEX, gt.id, gt.w, gt.h, lift, add, verts, count);
            int base = batchVerts;
            for (int i = 0; i < verts; i++) {
                float x = xy[i * 2], y = xy[i * 2 + 1];
                putStd(tx(x, y), ty(x, y), uv[i * 2], uv[i * 2 + 1], unpremulTint(colors[i]));
            }
            for (int i = 0; i < count; i++) iShort.put(batchIndices++, (short) (base + idx[i]));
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
        flush();
        bindNoise(noise);
        if (tex != null) ensureTex(tex); // 两张都先传好再绑：上传要占用 1 号单元
        if (map != null) ensureTex(map);
        Prog p = game(shader);
        GLES30.glUseProgram(p.id);
        GLES30.glUniform4f(p.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
        GLES30.glUniform1f(p.uZ, drawZ);
        if (p.uNoise >= 0) GLES30.glUniform1i(p.uNoise, 0);
        if (tex != null && p.uTex >= 0) {
            GlTex gt = ensureTex(tex);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gt.id);
            GLES30.glUniform1i(p.uTex, 1);
            if (p.uInvTex >= 0) GLES30.glUniform2f(p.uInvTex, 1.0f / gt.w, 1.0f / gt.h);
        }
        if (map != null && p.uVol >= 0) {
            GlTex gm = ensureTex(map);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gm.id);
            GLES30.glUniform1i(p.uVol, 2);
            if (p.uInvVol >= 0) GLES30.glUniform2f(p.uInvVol, 1.0f / gm.w, 1.0f / gm.h);
        }
        uploadFloats(p, Paints.uniforms(shader), u);

        int vBytes = verts * STD_STRIDE;
        int iBytes = count * 2;
        GLES30.glBindVertexArray(vaoStd);
        if (vByteOff + vBytes > VBO_BYTES) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, VBO_BYTES, null, GLES30.GL_STREAM_DRAW);
            vByteOff = 0;
        }
        if (iByteOff + iBytes > MAX_INDICES * 2) {
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, MAX_INDICES * 2, null, GLES30.GL_STREAM_DRAW);
            iByteOff = 0;
        }
        vFloat.clear();
        for (int i = 0; i < verts; i++) {
            float x = tx(xy[i * 2], xy[i * 2 + 1]);
            float y = ty(xy[i * 2], xy[i * 2 + 1]);
            int o = i * 5;
            vFloat.put(o, x);
            vFloat.put(o + 1, y);
            vFloat.put(o + 2, uv[i * 2]);
            vFloat.put(o + 3, uv[i * 2 + 1]);
            vInt.put(o + 4, unpremulTint(colors[i]));
            trackBounds(x, y);
        }
        iShort.clear();
        iShort.put(idx, 0, count);

        int vBase = vByteOff, iBase = iByteOff;
        uploadBuffers(vaoStd, vBase, vBytes, iBase, iBytes);

        blend(add);
        GLES30.glBindVertexArray(vaoStd);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase + 8);
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, vBase + 16);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, count, GLES30.GL_UNSIGNED_SHORT, iBase);
        statDraws++;
        vByteOff = (vBase + vBytes + 127) & ~127;
        iByteOff = (iBase + iBytes + 127) & ~127;
    }

    /** 静态 ROCK LRU 瓦片缓存：先单次切换 FBO 烘焙所有缺失瓦片，再合批采样绘制，杜绝 TBDR 反复切换开销 */
    private void drawRockCached(float[] u, Tex noise, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count) {
        if (rcFbo == 0 || verts < 4) return;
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
                        GLES30.glDisable(GLES30.GL_BLEND);
                        Prog p = game(Shaders.ROCK);
                        GLES30.glUseProgram(p.id);
                        GLES30.glUniform4f(p.uOrtho, 2.0f / RC_ATLAS_W, 2.0f / RC_ATLAS_H, -1.0f, -1.0f);
                        GLES30.glUniform1f(p.uZ, 0.0f);
                        if (p.uNoise >= 0) GLES30.glUniform1i(p.uNoise, 0);
                        rockU[0] = sizeX;
                        rockU[1] = dirSign * (ledge > 0.5f ? sizeYAbs : 1000f);
                        rockU[2] = seedI;
                        rockU[3] = ledge;
                        rockU[4] = openX;
                        rockU[5] = openY;
                        rockU[6] = mist;
                        uploadFloats(p, Shaders.FLOATS[Shaders.ROCK], rockU);
                    }
                    bakeRockTile(h, seedI, sizeX, keySizeY, dirSign, ledge, openX, openY, mist, tix, tiy, tileLogical);
                }
            }
        }
        if (baking) {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
            GLES30.glEnable(GLES30.GL_BLEND);
            blend(false);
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
                    int base = batchVerts, pm = unpremulTint(colVal);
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
        flush();
        bindNoise(t0);
        Prog p = game(shader);
        GLES30.glUseProgram(p.id);
        GLES30.glUniform4f(p.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
        GLES30.glUniform1f(p.uZ, drawZ);
        if (p.uNoise >= 0) GLES30.glUniform1i(p.uNoise, 0);
        if (t1 != null) {
            GlTex g1 = ensureTex(t1);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, g1.id);
            if (p.uDens >= 0) {
                GLES30.glUniform1i(p.uDens, 1);
                if (p.uInvDens >= 0) GLES30.glUniform2f(p.uInvDens, 1.0f / g1.w, 1.0f / g1.h);
            } else if (p.uTex >= 0) {
                GLES30.glUniform1i(p.uTex, 1);
                if (p.uInvTex >= 0) GLES30.glUniform2f(p.uInvTex, 1.0f / g1.w, 1.0f / g1.h);
            }
        }
        uploadFloats(p, Paints.uniforms(shader), u);
        blend(false);

        // 对局部坐标着色器（SKY/WATER/CAVE/SMOKE/FILM/VOID），v_uv 是 (l..r, t..b)
        float x0 = tx(l, t), y0 = ty(l, t);
        float x1 = tx(r, t), y1 = ty(r, t);
        float x2 = tx(l, b), y2 = ty(l, b);
        float x3 = tx(r, b), y3 = ty(r, b);
        trackBounds(x0, y0);
        trackBounds(x1, y1);
        trackBounds(x2, y2);
        trackBounds(x3, y3);
        drawRawQuadSkew(x0, y0, x1, y1, x2, y2, x3, y3, l, t, r, b, 0xFFFFFFFF);
        statDraws++;
    }

    private void drawVignetteRing(float l, float t, float r, float b, float resW, float resH, float dark) {
        flush();
        float cx = (l + r) * 0.5f, cy = (t + b) * 0.5f;
        float hw = (r - l) * 0.5f, hh = (b - t) * 0.5f;
        // v = smoothstep(0.40, 0.92, length((p/res - 0.5) * (1.05, 1.22))) => 在 rx=0.3809*w, ry=0.3278*h 内精确为 0
        float rx = resW * 0.370f, ry = resH * 0.318f;
        float rOut = M.hypot(hw, hh) * 1.2f;
        for (int i = 0; i < 16; i++) {
            float a = i * M.TAU / 16.0f;
            float ca = M.cos(a), sa = M.sin(a);
            // 外环包围整个视口，避免四角被内接切掉，由 GPU 自动裁剪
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

        GLES30.glUseProgram(pVig.id);
        GLES30.glUniform4f(pVig.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
        GLES30.glUniform1f(pVig.uZ, drawZ);
        GLES30.glUniform2f(vigResLoc, resW, resH);
        GLES30.glUniform1f(vigDarkLoc, dark);
        blend(false);

        int vBytes = 32 * STD_STRIDE;
        int iBytes = 96 * 2;
        GLES30.glBindVertexArray(vaoStd);
        if (vByteOff + vBytes > VBO_BYTES) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, VBO_BYTES, null, GLES30.GL_STREAM_DRAW);
            vByteOff = 0;
        }
        if (iByteOff + iBytes > MAX_INDICES * 2) {
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, MAX_INDICES * 2, null, GLES30.GL_STREAM_DRAW);
            iByteOff = 0;
        }
        vFloat.clear();
        for (int i = 0; i < 32; i++) {
            int o = i * 5;
            vFloat.put(o, vigRingXy[i * 2]);
            vFloat.put(o + 1, vigRingXy[i * 2 + 1]);
            vFloat.put(o + 2, vigRingUv[i * 2]);
            vFloat.put(o + 3, vigRingUv[i * 2 + 1]);
            vInt.put(o + 4, 0xFFFFFFFF);
        }
        iShort.clear();
        iShort.put(vigRingIdx, 0, 96);

        int vBase = vByteOff, iBase = iByteOff;
        uploadBuffers(vaoStd, vBase, vBytes, iBase, iBytes);

        GLES30.glBindVertexArray(vaoStd);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase + 8);
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, vBase + 16);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, 96, GLES30.GL_UNSIGNED_SHORT, iBase);
        statDraws++;
        vByteOff = (vBase + vBytes + 127) & ~127;
        iByteOff = (iBase + iBytes + 127) & ~127;
    }

    private void drawRawQuad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int pmCol) {
        drawRawQuadSkew(x0, y0, x1, y0, x0, y1, x1, y1, u0, v0, u1, v1, pmCol);
    }

    private void drawRawQuadSkew(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                                 float u0, float v0, float u1, float v1, int pmCol) {
        int vBytes = 4 * STD_STRIDE, iBytes = 6 * 2;
        GLES30.glBindVertexArray(vaoStd);
        if (vByteOff + vBytes > VBO_BYTES) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, VBO_BYTES, null, GLES30.GL_STREAM_DRAW);
            vByteOff = 0;
        }
        if (iByteOff + iBytes > MAX_INDICES * 2) {
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, MAX_INDICES * 2, null, GLES30.GL_STREAM_DRAW);
            iByteOff = 0;
        }
        vFloat.put(0, x0); vFloat.put(1, y0); vFloat.put(2, u0); vFloat.put(3, v0); vInt.put(4, pmCol);
        vFloat.put(5, x1); vFloat.put(6, y1); vFloat.put(7, u1); vFloat.put(8, v0); vInt.put(9, pmCol);
        vFloat.put(10, x2); vFloat.put(11, y2); vFloat.put(12, u0); vFloat.put(13, v1); vInt.put(14, pmCol);
        vFloat.put(15, x3); vFloat.put(16, y3); vFloat.put(17, u1); vFloat.put(18, v1); vInt.put(19, pmCol);
        iShort.put(0, (short) 0); iShort.put(1, (short) 1); iShort.put(2, (short) 2);
        iShort.put(3, (short) 2); iShort.put(4, (short) 1); iShort.put(5, (short) 3);

        int vBase = vByteOff, iBase = iByteOff;
        uploadBuffers(vaoStd, vBase, vBytes, iBase, iBytes);

        GLES30.glBindVertexArray(vaoStd);
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase);
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, STD_STRIDE, vBase + 8);
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_UNSIGNED_BYTE, true, STD_STRIDE, vBase + 16);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, 6, GLES30.GL_UNSIGNED_SHORT, iBase);
        vByteOff = (vBase + vBytes + 127) & ~127;
        iByteOff = (iBase + iBytes + 127) & ~127;
    }

    private void uploadFloats(Prog p, String[] specs, float[] u) {
        int k = 0;
        for (int i = 0; i < specs.length; i++) {
            int loc = p.u[i];
            char arity = specs[i].charAt(specs[i].length() - 1);
            if (loc < 0) {
                k += arity - '0';
                continue;
            }
            switch (arity) {
                case '1':
                    GLES30.glUniform1f(loc, u[k++]);
                    break;
                case '2':
                    GLES30.glUniform2f(loc, u[k++], u[k++]);
                    break;
                case '3':
                    GLES30.glUniform3f(loc, u[k++], u[k++], u[k++]);
                    break;
                default:
                    GLES30.glUniform4f(loc, u[k++], u[k++], u[k++], u[k++]);
                    break;
            }
        }
    }

    // ---------------------------------------------------------------- 离屏层 & 半分辨率高斯模糊

    private Fbo ensureFbo(Fbo[] pool, int idx, int w, int h, boolean withDepth) {
        Fbo f = pool[idx];
        if (f != null && f.w >= w && f.h >= h && (!withDepth || f.depth != 0)) return f;
        if (f != null) {
            GLES30.glDeleteFramebuffers(1, new int[]{f.id}, 0);
            GLES30.glDeleteTextures(1, new int[]{f.tex}, 0);
            if (f.depth != 0) GLES30.glDeleteRenderbuffers(1, new int[]{f.depth}, 0);
            if (f.ms != 0) {
                GLES30.glDeleteFramebuffers(1, new int[]{f.ms}, 0);
                GLES30.glDeleteRenderbuffers(1, new int[]{f.msColor}, 0);
            }
        }
        f = new Fbo();
        f.w = w;
        f.h = h;
        int[] tex = new int[1];
        GLES30.glGenTextures(1, tex, 0);
        f.tex = tex[0];
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, f.tex);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);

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
    private void blend(boolean add) {
        int dst = add ? GLES30.GL_ONE : GLES30.GL_ONE_MINUS_SRC_ALPHA;
        if (lightDepth > 0 && layerDepth == lightDepth) GLES30.glBlendFuncSeparate(GLES30.GL_ONE, dst, add || lumen ? GLES30.GL_ONE : GLES30.GL_ZERO, dst);
        else GLES30.glBlendFunc(GLES30.GL_ONE, dst);
    }

    @Override
    public void openLitLayer() {
        openLayer(0, false);
        lightDepth = layerDepth;
        lumen = false;
    }

    @Override
    public void lumen(boolean on) {
        if (lumen == on) return;
        flush();
        lumen = on;
    }

    // ---------------------------------------------------------------- 泛光：1/4 起逐级缩小，再一级级叠回来，远一级偏冷，光就有了近中远

    private static final int GLOWS = 4;
    private final Fbo[] glowPool = new Fbo[GLOWS];
    private int lightDepth;
    private boolean lumen;
    private Prog pBright, pGlowDown, pGlowUp;
    private int gradeGlowLoc = -2, gradeGlowKLoc, glowTintLoc;

    private void bloom(Fbo src) {
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
        int w = Math.max(2, (src.w + 3) / 4), h = Math.max(2, (src.h + 3) / 4);
        for (int i = 0; i < GLOWS; i++) {
            ensureFbo(glowPool, i, w, h, false);
            w = Math.max(2, (w + 1) / 2);
            h = Math.max(2, (h + 1) / 2);
        }
        Fbo from = src;
        for (int i = 0; i < GLOWS; i++) {
            pass(i == 0 ? pBright : pGlowDown, from, glowPool[i]);
            from = glowPool[i];
        }
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE);
        GLES30.glUseProgram(pGlowUp.id);
        for (int i = GLOWS - 1; i > 0; i--) {
            float cool = i / (float) (GLOWS - 1);
            GLES30.glUniform3f(glowTintLoc, 1.0f - 0.20f * cool, 1.0f - 0.22f * cool, 1.0f + 0.08f * cool);
            pass(pGlowUp, glowPool[i], glowPool[i - 1]);
        }
    }

    private void pass(Prog p, Fbo from, Fbo to) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, to.id);
        GLES30.glViewport(0, 0, to.w, to.h);
        GLES30.glUseProgram(p.id);
        GLES30.glUniform4f(p.uOrtho, 2.0f / to.w, 2.0f / to.h, -1.0f, -1.0f);
        GLES30.glUniform1f(p.uZ, 0.0f);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, from.tex);
        GLES30.glUniform1i(p.uTex, 1);
        GLES30.glUniform2f(p.uInvTex, 1.0f / from.w, 1.0f / from.h);
        drawRawQuad(0, 0, to.w, to.h, 0, 0, 1, 1, 0xFFFFFFFF);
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
        flush();
        int pad = Math.round(padLogical * scale);
        int lw = screenW + pad * 2, lh = screenH + pad * 2;
        boolean whole = padLogical == 0 && !tightBounds, withDepth = layerDepth <= 1 && !tightBounds && !whole; // 不留边的整屏层：边缘靠多重采样
        Fbo f = ensureFbo(layerPool, layerUsed++, lw, lh, withDepth);
        if (whole) multisample(f);
        int d = layerDepth++;
        openFbos[d] = f;
        openPad[d] = pad;
        openParentFbo[d] = curFbo;
        openParentW[d] = curW;
        openParentH[d] = curH;
        openTight[d] = tightBounds;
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
        setOrthoLogical(f.w, f.h, scale, pad, pad);
        // 注意：OpenGL FBO 原点在左下，这里保持 Y 向下投影 (orthoSY < 0)，所以逻辑 (0,0) 在纹理顶部 (y_uv = 1.0)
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
    }

    @Override
    public void closeLayer(float blur, int lens, float[] u, Tex noise) {
        flush();
        int d = --layerDepth;
        Fbo f = openFbos[d];
        // 在切回父 FBO 前仅作废当前离屏层的深度附件；严禁在采样后作废颜色附件（Adreno TBDR 会闪屏）
        if (f.depth != 0) {
            GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invalidateFboDepth, 0);
        }
        if (f.ms != 0 && curFbo == f.ms) { // 合成一份，多重采样的那份随即作废，不必写回内存
            GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, f.ms);
            GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, f.id);
            GLES30.glBlitFramebuffer(0, 0, f.w, f.h, 0, 0, f.w, f.h, GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST);
            GLES30.glInvalidateFramebuffer(GLES30.GL_READ_FRAMEBUFFER, 1, MS_COLOR, 0);
        }
        int pad = openPad[d];
        boolean tight = openTight[d];
        curFbo = openParentFbo[d];
        curW = openParentW[d];
        curH = openParentH[d];
        int mo = d * 6;
        ma = openSavedMat[mo]; mb = openSavedMat[mo + 1]; mc = openSavedMat[mo + 2];
        md = openSavedMat[mo + 3]; me = openSavedMat[mo + 4]; mf = openSavedMat[mo + 5];
        int parentPad = d > 0 ? openPad[d - 1] : 0;
        setOrthoLogical(curW, curH, scale, parentPad, parentPad);
        boolean lit = lightDepth == d + 1;
        if (lit) lightDepth = 0;
        boolean glowing = lit && lens == Paints.GRADE && u != null;
        if (glowing) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, f.tex);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
            bloom(f);
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, curFbo);
        GLES30.glViewport(0, 0, curW, curH);

        if (u != null) {
            // HALT / LENS 全屏着色器：保持父层变换（如倾斜）
            u[0] = scale;
            u[1] = u[2] = pad;
            bindNoise(noise);
            Prog p = game(lens);
            GLES30.glUseProgram(p.id);
            GLES30.glUniform4f(p.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
            GLES30.glUniform1f(p.uZ, 0.0f);
            if (p.uNoise >= 0) GLES30.glUniform1i(p.uNoise, 0);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, f.tex);
            if (lens == Paints.GRADE) { // 柔光直接取缩小的几级
                if (!glowing) {
                    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
                    GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
                }
                if (gradeGlowLoc == -2) {
                    gradeGlowLoc = GLES30.glGetUniformLocation(p.id, "u_glow");
                    gradeGlowKLoc = GLES30.glGetUniformLocation(p.id, "u_glowK");
                }
                if (glowing) {
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE2);
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, glowPool[0].tex);
                    GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
                }
                GLES30.glUniform1i(gradeGlowLoc, 2);
                GLES30.glUniform1f(gradeGlowKLoc, glowing ? 0.54f : 0.0f);
            }
            GLES30.glUniform1i(p.uContent, 1);
            GLES30.glUniform2f(p.uInvContent, 1.0f / f.w, 1.0f / f.h);
            uploadFloats(p, Paints.uniforms(lens), u);
            blend(false);

            float lx = -pad / scale, ly = -pad / scale;
            float rx = (screenW + pad) / scale, ry = (screenH + pad) / scale;
            float x0 = tx(lx, ly), y0 = ty(lx, ly);
            float x1 = tx(rx, ly), y1 = ty(rx, ly);
            float x2 = tx(lx, ry), y2 = ty(lx, ry);
            float x3 = tx(rx, ry), y3 = ty(rx, ry);
            trackBounds(x0, y0);
            trackBounds(x1, y1);
            trackBounds(x2, y2);
            trackBounds(x3, y3);
            drawRawQuadSkew(x0, y0, x1, y1, x2, y2, x3, y3, 0, 0, screenW + 2f * pad, screenH + 2f * pad, 0xFFFFFFFF);
            statDraws++;
        } else if (blur > 0.05f) {
            // 半分辨率可分离高斯模糊：仅处理脏矩形（body 模糊仅 ~15% 画面！）
            float pxL = 0, pxT = 0, pxR = screenW + pad * 2, pxB = screenH + pad * 2;
            if (tight && openMaxX[d] >= openMinX[d]) {
                float margin = blur * scale * 2.5f + 8;
                pxL = Math.max(0, openMinX[d] * scale + pad - margin);
                pxT = Math.max(0, openMinY[d] * scale + pad - margin);
                pxR = Math.min(f.w, openMaxX[d] * scale + pad + margin);
                pxB = Math.min(f.h, openMaxY[d] * scale + pad + margin);
            }
            int hw = Math.max(2, (f.w + 1) / 2), hh = Math.max(2, (f.h + 1) / 2);
            Fbo s0 = ensureFbo(blurScratch, 0, hw, hh, false);
            Fbo s1 = ensureFbo(blurScratch, 1, hw, hh, false);

            // 注意：orthoSY < 0，FBO texture 顶行位于 UV y=1.0
            float minU_f = pxL / f.w, maxU_f = pxR / f.w;
            float minV_f = 1.0f - pxB / f.h, maxV_f = 1.0f - pxT / f.h;
            int sx0 = Math.max(0, (int) (pxL * 0.5f)), sx1 = Math.min(hw, (int) Math.ceil(pxR * 0.5f));
            int sy0 = Math.max(0, (int) ((f.h - pxB) * 0.5f)), sy1 = Math.min(hh, (int) Math.ceil((f.h - pxT) * 0.5f));

            // 1. 降采样 2x
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, s0.id);
            GLES30.glViewport(0, 0, s0.w, s0.h);
            GLES30.glDisable(GLES30.GL_BLEND);
            GLES30.glEnable(GLES30.GL_SCISSOR_TEST);
            GLES30.glScissor(sx0, sy0, Math.max(1, sx1 - sx0), Math.max(1, sy1 - sy0));
            GLES30.glUseProgram(pBlurDown.id);
            GLES30.glUniform4f(pBlurDown.uOrtho, 2.0f / s0.w, 2.0f / s0.h, -1.0f, -1.0f);
            GLES30.glUniform1f(pBlurDown.uZ, 0.0f);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, f.tex);
            GLES30.glUniform1i(pBlurDown.uTex, 1);
            GLES30.glUniform2f(pBlurDown.uInvTex, 1.0f / f.w, 1.0f / f.h);
            GLES30.glUniform2f(blurDownMinLoc, minU_f, minV_f);
            GLES30.glUniform2f(blurDownMaxLoc, maxU_f, maxV_f);
            drawRawQuad(sx0, sy0, sx1, sy1, (sx0 * 2f) / f.w, (sy0 * 2f) / f.h, (sx1 * 2f) / f.w, (sy1 * 2f) / f.h, 0xFFFFFFFF);
            statDraws++;

            // 模糊步长：sigma = blur * scale * 0.577；半分辨率下需要 /2
            float step = Math.max(0.5f, (blur * scale * 0.57735f) * 0.5f * 0.55f);
            float minU_s = (sx0 + 0.5f) / s0.w, maxU_s = Math.max(minU_s, (sx1 - 0.5f) / s0.w);
            float minV_s = (sy0 + 0.5f) / s0.h, maxV_s = Math.max(minV_s, (sy1 - 0.5f) / s0.h);
            // 2. 横向高斯
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, s1.id);
            GLES30.glViewport(0, 0, s1.w, s1.h);
            GLES30.glUseProgram(pBlurSep.id);
            GLES30.glUniform4f(pBlurSep.uOrtho, 2.0f / s1.w, 2.0f / s1.h, -1.0f, -1.0f);
            GLES30.glUniform1f(pBlurSep.uZ, 0.0f);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, s0.tex);
            GLES30.glUniform1i(pBlurSep.uTex, 1);
            GLES30.glUniform2f(blurSepDirLoc, step / s0.w, 0.0f);
            GLES30.glUniform2f(blurSepMinLoc, minU_s, minV_s);
            GLES30.glUniform2f(blurSepMaxLoc, maxU_s, maxV_s);
            drawRawQuad(sx0, sy0, sx1, sy1, (float) sx0 / s0.w, (float) sy0 / s0.h, (float) sx1 / s0.w, (float) sy1 / s0.h, 0xFFFFFFFF);
            statDraws++;

            // 3. 纵向高斯
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, s0.id);
            GLES30.glViewport(0, 0, s0.w, s0.h);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, s1.tex);
            GLES30.glUniform2f(blurSepDirLoc, 0.0f, step / s1.h);
            GLES30.glUniform2f(blurSepMinLoc, (sx0 + 0.5f) / s1.w, (sy0 + 0.5f) / s1.h);
            GLES30.glUniform2f(blurSepMaxLoc, Math.max((sx0 + 0.5f) / s1.w, (sx1 - 0.5f) / s1.w), Math.max((sy0 + 0.5f) / s1.h, (sy1 - 0.5f) / s1.h));
            drawRawQuad(sx0, sy0, sx1, sy1, (float) sx0 / s1.w, (float) sy0 / s1.h, (float) sx1 / s1.w, (float) sy1 / s1.h, 0xFFFFFFFF);
            statDraws++;

            // 4. 合成回父层（仅脏矩形，保持父层变换）
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
            GLES30.glEnable(GLES30.GL_BLEND);
            blend(false);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, curFbo);
            GLES30.glViewport(0, 0, curW, curH);

            GLES30.glUseProgram(pTex.id);
            GLES30.glUniform4f(pTex.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
            GLES30.glUniform1f(pTex.uZ, 0.0f);
            GLES30.glUniform1i(pTex.uTex, 1);
            GLES30.glUniform2f(pTex.uInvTex, 1.0f, 1.0f);
            GLES30.glUniform3f(pTex.uLift, 0, 0, 0);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, s0.tex);
            float u0 = (sx0 + 0.5f) / s0.w, u1 = Math.max(u0, (sx1 - 0.5f) / s0.w);
            float vTop = Math.max((sy0 + 0.5f) / s0.h, (sy1 - 0.5f) / s0.h), vBot = (sy0 + 0.5f) / s0.h;
            float lx = (sx0 * 2f + 1f - pad) / scale, ly = (f.h - (sy1 * 2f - 1f) - pad) / scale;
            float rx = (sx1 * 2f - 1f - pad) / scale, ry = (f.h - (sy0 * 2f + 1f) - pad) / scale;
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
            // 无滤镜直接合成（保持父层变换）
            GLES30.glUseProgram(pTex.id);
            GLES30.glUniform4f(pTex.uOrtho, curOrthoSX, curOrthoSY, curOrthoOX, curOrthoOY);
            GLES30.glUniform1f(pTex.uZ, 0.0f);
            GLES30.glUniform1i(pTex.uTex, 1);
            GLES30.glUniform2f(pTex.uInvTex, 1.0f, 1.0f);
            GLES30.glUniform3f(pTex.uLift, 0, 0, 0);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, f.tex);
            blend(false);
            float lx = -pad / scale, ly = -pad / scale, rx = (f.w - pad) / scale, ry = (f.h - pad) / scale;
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

    @Override
    public void text(String str, float x, float y, float size, int color, int align) {
        if (str == null || str.isEmpty() || (color >>> 24) == 0) return;
        int pxSize = Math.max(8, Math.round(size * scale));
        long key = ((long) str.hashCode() << 16) ^ pxSize;
        GlyphEntry e = taMap.get(key);
        if (e == null || !e.str.equals(str) || e.pxSize != pxSize) {
            e = renderGlyph(str, pxSize, key);
        }
        e.lastUsed = ++taClock;
        float lw = e.w / scale, lh = e.h / scale, baseOff = e.baseline / scale;
        float dx = align == CENTER ? x - lw * 0.5f : align == RIGHT ? x - lw : x;
        float dy = y - baseOff;
        ensureBatch(MODE_TEX, taTex, TA_SIZE, TA_SIZE, 0, false, 4, 6);
        int base = batchVerts, pm = unpremulTint(color);
        putStd(tx(dx, dy), ty(dx, dy), e.x, e.y, pm);
        putStd(tx(dx + lw, dy), ty(dx + lw, dy), e.x + e.w, e.y, pm);
        putStd(tx(dx, dy + lh), ty(dx, dy + lh), e.x, e.y + e.h, pm);
        putStd(tx(dx + lw, dy + lh), ty(dx + lw, dy + lh), e.x + e.w, e.y + e.h, pm);
        putQuadIdx(base);
    }

    private GlyphEntry renderGlyph(String str, int pxSize, long key) {
        flush();
        textPaint.setTextSize(pxSize);
        textPaint.getFontMetrics(textFm);
        int w = Math.max(4, (int) Math.ceil(textPaint.measureText(str)) + 4);
        int h = Math.max(4, (int) Math.ceil(textFm.descent - textFm.ascent) + 4);
        if (taPenX + w + 2 > TA_SIZE) {
            taPenX = 2;
            taPenY += taShelfH + 2;
            taShelfH = 0;
        }
        if (taPenY + h + 2 > TA_SIZE) {
            // 图集满则清空重来
            taPenX = 2;
            taPenY = 2;
            taShelfH = 0;
            taMap.clear();
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float baseline = -textFm.ascent + 2;
        c.drawText(str, 2, baseline, textPaint);

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, taTex);
        GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, taPenX, taPenY, bmp);
        bmp.recycle();

        GlyphEntry e = new GlyphEntry();
        e.str = str;
        e.pxSize = pxSize;
        e.x = taPenX;
        e.y = taPenY;
        e.w = w;
        e.h = h;
        e.baseline = baseline;
        taPenX += w + 2;
        if (h > taShelfH) taShelfH = h;
        taMap.put(key, e);
        return e;
    }

    private static boolean eq(float a, float b) {
        return Math.abs(a - b) < 1e-3f;
    }
}
