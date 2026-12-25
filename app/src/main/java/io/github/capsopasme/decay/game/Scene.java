package io.github.capsopasme.decay.game;

/** 天、远山、地形。全部按真实坐标画：主角转身时天地纹丝不动 */
final class Scene {
    private static final int RIDGE = 110;
    /** 镜头会倾斜，四边都要多画一圈 */
    private static final float PAD = 90;

    private final Assets as;
    private final float[] skyU = new float[11];
    private final float[] ridge = new float[(RIDGE + 3) * 2];
    /** 远山/倒山 GPU 三角带 + 顶部 1.3px AA 羽化边（3 行 × (RIDGE+1) 列），避免每帧 CPU 光栅化大 Path */
    private final float[] mxy = new float[(RIDGE + 1) * 6];
    private final int[] mcol = new int[(RIDGE + 1) * 3];
    private final short[] midx = new short[RIDGE * 12];
    /** Early-Z 深度预通道用实心山体不透明内芯缓冲 */
    private final float[] maskXy = new float[COLS * 4];
    private final int[] maskCol = new int[COLS * 2];
    private final Batch batch = new Batch();
    private final Relics relics;

    Scene(Assets as) {
        this.as = as;
        relics = new Relics(as);
        for (int i = 0, o = 0; i < RIDGE; i++) {
            int a = i * 3, b = a + 3;
            midx[o++] = (short) a;
            midx[o++] = (short) (a + 1);
            midx[o++] = (short) b;
            midx[o++] = (short) b;
            midx[o++] = (short) (a + 1);
            midx[o++] = (short) (b + 1);
            midx[o++] = (short) (a + 1);
            midx[o++] = (short) (a + 2);
            midx[o++] = (short) (b + 1);
            midx[o++] = (short) (b + 1);
            midx[o++] = (short) (a + 2);
            midx[o++] = (short) (b + 2);
        }
        java.util.Arrays.fill(maskCol, 0xFF000000);
    }

    /** 残日（蚀日时是黑轮）在画面上的位置和大小 */
    float sunX, sunY, sunSize = 1;
    /** 天黑下来的程度；远山、雾、石头都跟着沉下去，日轮不受影响 */
    private float night;
    /** 当前地界的天色与昏暗，跨界时慢慢过渡 */
    private float tr = 1, tg = 1, tb = 1;
    float gloom;

    void mood(World.Region r, float dt) {
        if (r != null) mood(r.r, r.g, r.b, r.gloom, dt);
    }

    void mood(float r, float g, float b, float dim, float dt) {
        float k = 1 - (float) Math.exp(-1.6f * dt);
        tr += (r - tr) * k;
        tg += (g - tg) * k;
        tb += (b - tb) * k;
        gloom += (dim - gloom) * k;
    }

    private int dusk(int day, int dark) {
        int c = M.mix(day, dark, night);
        int r = Math.min(255, (int) ((c >> 16 & 255) * tr)), g = Math.min(255, (int) ((c >> 8 & 255) * tg)), b = Math.min(255, (int) ((c & 255) * tb));
        return c & 0xFF000000 | r << 16 | g << 8 | b;
    }

    // ---------------------------------------------------------------- 无昼

    /** 领域里：黑日的位置、大小、怒意；天光（0 全黑） */
    float sunR = 150, wrath, light = 1;
    /** 崖沿上映着的赤光，只有领域里有 */
    float ember;
    private final float[] voidU = new float[10];
    private final float[] slab = new float[16];

    /** 它眼睛里头的天：黑日、倒悬的山、漂着的碎石。fold 是上下翻折攒下来的偏移，慢慢抹平，翻折那一瞬天才不会跳 */
    void abyss(Gfx g, View v, float w, float h, float fold) {
        float x = v.camX - World.ABYSS, y = v.camY + fold;
        float sx = w * 0.5f - (x + w * 0.5f) * 0.055f, sy = 262 + 90 * y / (1100 + Math.abs(y));
        voidU[0] = w;
        voidU[1] = h;
        voidU[2] = v.time % 256;
        voidU[3] = x * 0.10f;
        voidU[4] = -y * 0.05f;
        voidU[5] = sx;
        voidU[6] = sy;
        voidU[7] = sunR * (1 + 0.012f * M.sin(v.time * 1.3f));
        voidU[8] = wrath;
        voidU[9] = 0.10f + 0.90f * light;
        g.effect(Shaders.VOID, -PAD, -PAD, w + PAD, h + PAD, voidU, as.noise, null);
        night = 0.66f;
        ember = 1;
        // 倒悬的山：尖朝下，从天顶垂下来
        for (int layer = 0; layer < 2; layer++) {
            float par = layer == 0 ? 0.07f : 0.13f, off = x * par, step = (w + PAD * 2 + 20) / RIDGE, first = (float) Math.floor(off / step) * step, lift = 60 * y / (1100 + Math.abs(y)) * (1 + layer), max = 0;
            for (int i = 0; i <= RIDGE; i++) {
                float wx = first + i * step, n = M.noise(wx / (layer == 0 ? 260f : 190f) + 40 + layer * 9), n2 = M.noise(wx / 61f + 7 + layer * 5);
                float edge = Math.min(1, Math.abs(wx - off - sx) / (430 + 60 * layer)); // 让开黑日
                float yy = -40 + lift + (layer == 0 ? 150 : 105) * n * n * (0.25f + 0.95f * edge) + 34 * n2;
                ridge[i * 2] = wx - off - PAD;
                ridge[i * 2 + 1] = yy;
                max = Math.max(max, yy);
            }
            int c0 = shade(layer == 0 ? 0xFF2A1020 : 0xFF170A14, light);
            int c1 = M.alpha(shade(layer == 0 ? 0xFF4A1826 : 0xFF260E1A, light), 1);
            float yTop = Math.min(-PAD, max), yBot = Math.max(20, max), span = Math.max(yBot - yTop, 0.1f);
            for (int i = 0; i <= RIDGE; i++) {
                float rx = ridge[i * 2], ry = ridge[i * 2 + 1];
                int v0 = i * 3;
                mxy[v0 * 2] = rx;
                mxy[v0 * 2 + 1] = yTop;
                mcol[v0] = c0;
                mxy[v0 * 2 + 2] = rx;
                mxy[v0 * 2 + 3] = ry;
                int cr = M.mix(c0, c1, (ry - yTop) / span);
                mcol[v0 + 1] = cr;
                mxy[v0 * 2 + 4] = rx;
                mxy[v0 * 2 + 5] = ry + 1.3f;
                mcol[v0 + 2] = cr & 0x00FFFFFF;
            }
            g.tris(null, mxy, null, mcol, (RIDGE + 1) * 3, midx, RIDGE * 12, 0, false);
        }
        for (int i = 0; i < 15; i++) { // 远处漂着的碎石
            float depth = 0.10f + 0.16f * M.hash(i * 7), span = w + 300, px = ((M.hash(i * 3) * span * 2 - x * depth - v.time * (5 + 9 * M.hash(i))) % span + span) % span - 150;
            float py = 120 + 520 * M.hash(i * 11) + 12 * M.sin(v.time * 0.5f + i) + 80 * y / (1100 + Math.abs(y)), r = 9 + 26 * M.hash(i * 5) * depth * 4, a = i + v.time * 0.06f * (M.hash(i * 13) - 0.5f);
            for (int q = 0; q < 6; q++) {
                float t = a + q * M.TAU / 6, rr = r * (0.7f + 0.6f * M.hash(i * 17 + q));
                slab[q * 2] = px + M.cos(t) * rr * 1.5f;
                slab[q * 2 + 1] = py + M.sin(t) * rr * 0.75f;
            }
            g.polyGrad(slab, 6, py - r, shade(0xFF5A2230, light), py + r * 0.8f, shade(0xFF1A0A12, light));
        }
    }

    private static int shade(int c, float k) {
        k = 0.12f + 0.88f * k;
        return c & 0xFF000000 | (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
    }

    // ---------------------------------------------------------------- 天与远山

    void sky(Gfx g, View v, float w, float h, float eclipse) {
        skyU[0] = w;
        skyU[1] = h;
        skyU[2] = v.time % 256;
        skyU[3] = v.camX;
        skyU[4] = sunX;
        skyU[5] = sunY;
        skyU[6] = eclipse;
        skyU[7] = sunSize;
        skyU[8] = tr;
        skyU[9] = tg;
        skyU[10] = tb;
        g.effect(Shaders.SKY, -PAD, -PAD, w + PAD, h + PAD, skyU, as.noise, null);
        night = eclipse;
        ember = 0;
        mountains(g, v, w, h, 0.05f, 372, 190, 300, dusk(0xFFB9B4C4, 0xFF2A2338), dusk(0x00C9C6D0, 0x00342C44), 3);
        mountains(g, v, w, h, 0.11f, 446, 150, 230, dusk(0xFF8A839C, 0xFF1E182A), dusk(0x00B4B0BE, 0x002C2438), 11);
        mist(g, v, w, 478, 0.15f, dusk(0x99EDEAE4, 0x50443660));
        mountains(g, v, w, h, 0.22f, 550, 130, 170, dusk(0xFF5B5470, 0xFF130F1C), dusk(0x00A6A2B2, 0x00221C2E), 29);
        mist(g, v, w, 596, 0.32f, dusk(0xAAE6E3E0, 0x5A3C3056));
    }

    private void mountains(Gfx g, View v, float w, float h, float par, float base, float amp, float period,
                           int top, int bottom, int seed) {
        float off = v.camX * par;
        float step = (w + PAD * 2 + 20) / RIDGE;
        float first = (float) Math.floor(off / step) * step;
        float lift = v.camY * par * 0.45f; // 站得越高，远山沉得越低
        if (base - amp * 1.6f + lift > h + PAD) return;
        float min = h;
        for (int i = 0; i <= RIDGE; i++) {
            float wx = first + i * step;
            float n = M.noise(wx / period + seed), n2 = M.noise(wx / (period * 0.31f) + seed * 3);
            float peak = n * n * 1.25f + n2 * 0.28f;
            float y = base - peak * amp + lift + M.noise(wx / 23f + seed) * 9;
            ridge[i * 2] = wx - off - PAD;
            ridge[i * 2 + 1] = y;
            min = Math.min(min, y);
        }
        float y1 = Math.max(base + 62 + lift, min + 0.1f), span = y1 - min;
        float yFloor = Math.max(h + PAD, min);
        for (int i = 0; i <= RIDGE; i++) {
            float rx = ridge[i * 2], ry = ridge[i * 2 + 1];
            int ct = M.mix(top, bottom, (ry - min) / span);
            int v0 = i * 3;
            mxy[v0 * 2] = rx;
            mxy[v0 * 2 + 1] = ry - 1.3f;
            mcol[v0] = ct & 0x00FFFFFF;
            mxy[v0 * 2 + 2] = rx;
            mxy[v0 * 2 + 3] = ry;
            mcol[v0 + 1] = ct;
            mxy[v0 * 2 + 4] = rx;
            mxy[v0 * 2 + 5] = Math.max(ry, Math.min(y1, yFloor));
            mcol[v0 + 2] = bottom;
        }
        g.tris(null, mxy, null, mcol, (RIDGE + 1) * 3, midx, RIDGE * 12, 0, false);
    }

    private void mist(Gfx g, View v, float w, float y, float par, int color) {
        float span = w + 700, lift = v.camY * par * 0.5f;
        if (y + lift > 900 || y + lift < -200) return;
        for (int i = 0; i < 5; i++) {
            float x = ((i * 397 - v.camX * par - v.time * (8 + i * 3)) % span + span) % span - 350;
            float yy = y + 18 * M.sin(i * 2.1f + v.time * 0.3f) + lift;
            g.save();
            g.translate(x, yy);
            g.affine(1, 0, 0, 0.17f, 0, 0);
            g.glow(0, 0, 290, color, false);
            g.restore();
        }
    }

    // ---------------------------------------------------------------- 地形

    /** 画面能看到的世界范围，按镜头倍数放宽 */
    private float seeL, seeR, seeT, seeB;

    /** @param zoom 世界层此刻的倍数；ox、oy 是缩放中心在屏幕上的位置 */
    void look(View v, float w, float h, float zoom, float ox, float oy) {
        float pad = PAD / zoom + 40;
        seeL = v.camX + ox - ox / zoom - pad;
        seeR = v.camX + ox + (w - ox) / zoom + pad;
        seeT = v.camY + v.base - oy + oy / zoom + pad;
        seeB = v.camY + v.base - oy - (h - oy) / zoom - pad;
    }

    private boolean seen(float x0, float x1, float y0, float y1) {
        return x1 > seeL && x0 < seeR && y1 > seeB && y0 < seeT;
    }

    private final float[] caveU = new float[7], waterU = new float[7];

    /** Early-Z 深度预通道：只写入实心山体绝对不透明的内芯，让背后天色/远山/洞壁/水体被 GPU 硬件剔除 */
    void rockMask(Gfx g, View v, World world) {
        for (World.Mass m : world.order) {
            if (!m.solid()) continue;
            float hi = Math.max(m.hi, 0) + (m.hi < 0 ? m.hi : 0), lo = m.under == null ? -9000 : m.low;
            if (!seen(m.x0 - 120, m.x1 + 120, lo, hi + 20)) continue;
            float ix0 = m.joinL ? m.x0 - 2 : m.x0 + 40;
            float ix1 = m.joinR ? m.x1 + 2 : m.x1 - 40;
            if (ix1 <= ix0) continue;
            float a = Math.max(ix0, seeL), b = Math.min(ix1, seeR);
            if (b <= a) continue;
            float step = Math.max(World.STEP * 2, (b - a) / (COLS - 4));
            int n = 0, tick = (int) Math.floor(a / step);
            float bottomFloor = seeB - 100;
            for (float x = a; ; ) {
                float yTop = m.topAt(x) - 10;
                float yBot = m.under == null ? bottomFloor : m.underAt(x) + 10;
                if (yTop < yBot) yTop = yBot;
                float sx = v.sx(x, 0);
                maskXy[n * 2] = sx;
                maskXy[n * 2 + 1] = v.sy(yTop, 0);
                n++;
                maskXy[n * 2] = sx;
                maskXy[n * 2 + 1] = v.sy(yBot, 0);
                n++;
                if (x >= b || n >= COLS * 2 - 2) break;
                x = Math.min(b, ++tick * step);
            }
            if (n >= 4) g.tris(null, maskXy, null, maskCol, n, strip, (n / 2 - 1) * 6, 0, false);
        }
    }

    /** 主角之后的一切地貌。hx、hy、hvx 是主角的真实坐标 */
    void ground(Gfx g, View v, World world, float hx, float hy, float hvx, boolean depthTested) {
        if (seen(5900, 12200, -2400, 160)) { // 洞壁先垫底
            float l = v.sx(Math.max(seeL, 5900), 0), r = v.sx(Math.min(seeR, 12140), 0), t = v.sy(Math.min(seeT, 100), 0), b = v.sy(Math.max(seeB, -2300), 0);
            caveU[0] = v.camX - v.shakeX;
            caveU[1] = v.camY + v.base + v.shakeY;
            caveU[2] = 5980;
            caveU[3] = 6700;
            caveU[4] = 60;
            caveU[5] = -480;
            caveU[6] = v.time % 256;
            if (r > l && b > t) g.effect(Shaders.CAVE, l, t, r, b, caveU, as.noise, null);
        }
        for (World.Relic r : world.relics) {
            float reach = Relics.REACH[r.kind] * r.size;
            if (r.kind != Relics.INSCRIPTION && seen(r.x - reach, r.x + reach, r.y - (r.kind == Relics.SHAFT ? 1300 : 80), r.y + Relics.TALL[r.kind] * r.size + 40)) relics.draw(g, v, r, night, tr, tg, tb);
        }
        for (World.Mass m : world.waters) if (seen(m.x0 - 80, m.x1 + 80, m.top[0] - 360, m.top[0] + 160)) water(g, v, m); // 水先画，池底和岸压在上面
        if (depthTested) g.endDepthTest();
        for (World.Mass m : world.order) if (m.solid()) rock(g, v, m);
        for (World.Relic r : world.relics) if (r.kind == Relics.INSCRIPTION && seen(r.x - 220, r.x + 220, r.y - 800, r.y + 20)) relics.draw(g, v, r, night, tr, tg, tb); // 刻在石面上的字
        for (World.Mass m : world.order) {
            if (m.solid() || !seen(m.x0 - 80, m.x1 + 80, m.top[0] - 360, m.top[0] + 160)) continue;
            switch (m.kind) {
                case World.WATER:
                    break;
                case World.BRIDGE:
                    bridge(g, v, m, hvx);
                    break;
                case World.FLOOR:
                    relics.eave(g, v, m, night, tr, tg, tb);
                    break;
                default:
                    ledge(g, v, m);
                    break;
            }
        }
        batch.begin(g, as.soft, false);
        for (World.Mass m : world.order) {
            if (m.kind > World.LEDGE) continue;
            grassBatched(v, world, m, hx, hy, hvx, false);
        }
        windsBatched(v, world);
        batch.end();
    }

    /** 压在主角身前的：几丛芦苇、镜头跟前虚掉的影子 */
    void front(Gfx g, View v, World world, float hx, float hy, float hvx) {
        batch.begin(g, as.soft, false);
        for (World.Mass m : world.order) if (m.kind == World.ROCK) grassBatched(v, world, m, hx, hy, hvx, true);
        batch.end();
        for (World.Relic r : world.relics) {
            if (r.kind == Relics.SHAFT && seen(r.x - 700, r.x + 700, r.y - 1300, r.y)) relics.shaft(g, v, r, 0.35f);
        }
    }

    private static final int COLS = 64;
    private final float[] rockU = new float[7], xy = new float[COLS * 4], uv = new float[COLS * 4];
    private final int[] col = new int[COLS * 2];
    private final short[] strip = new short[(COLS - 1) * 6];

    {
        for (int i = 0; i + 1 < COLS; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, strip, i * 6, 6);
        }
    }

    private int stone() {
        float k = 1 - 0.36f * night;
        int r = (int) (255 * Math.min(1, k * (0.72f + 0.28f * tr))), g = (int) (255 * Math.min(1, k * (0.72f + 0.28f * tg))), b = (int) (255 * Math.min(1, k * (0.72f + 0.28f * tb)));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private void rock(Gfx g, View v, World.Mass m) {
        float hi = Math.max(m.hi, 0) + (m.hi < 0 ? m.hi : 0), lo = m.under == null ? -9000 : m.low;
        if (!seen(m.x0 - 120, m.x1 + 120, lo, hi + 20)) return;
        // 顶面往下：没有底的一直画到画面底下
        surface(g, v, m, m.top, 1, 0);
        crest(g, v, m);
        if (m.under != null) {
            surface(g, v, m, m.under, -1, 0);
            icicles(g, v, m);
        }
    }

    /** 沿一条起伏的边画一幅石面。dir 为 1 从顶面往下，-1 从洞顶往上 */
    private void surface(Gfx g, View v, World.Mass m, float[] line, int dir, float extra) {
        float x0 = m.joinL ? m.x0 - 96 : m.x0, x1 = m.joinR ? m.x1 + 96 : m.x1;
        float a = Math.max(x0, seeL), b = Math.min(x1, seeR), step = Math.max(World.STEP * 2, (b - a) / (COLS - 4));
        if (b <= a) return;
        int n = 0, c = stone();
        float depth = m.kind == World.ROCK ? dir > 0 ? m.hi - seeB : m.under == null ? 460 : Math.max(460, (m.hi - m.low) * 0.5f + 8) : 74;
        depth = Math.max(depth, 60);
        int tick = (int) Math.floor(a / step);
        for (float x = a; ; ) {
            float y = height(m, line, x), deep = m.under == null ? depth : Math.min(depth, (m.topAt(x) - m.underAt(x)) * 0.5f + 2); // 有顶有底的，两幅在正中相接
            put(n++, v.sx(x, 0), v.sy(y, 0), x - m.x0, 0, c);
            put(n++, v.sx(x, 0), v.sy(y - dir * deep, 0), x - m.x0, deep, c);
            if (x >= b || n >= COLS * 2 - 2) break;
            // 除了首尾，都落在世界坐标的固定刻度上，镜头移动时山形才不会抖
            x = Math.min(b, ++tick * step);
        }
        rockU[0] = m.x1 - m.x0;
        rockU[1] = dir * depth;
        rockU[2] = m.seed % 97;
        rockU[3] = m.kind == World.ROCK ? 0 : 1;
        rockU[4] = m.joinL ? 1 : 0;
        rockU[5] = m.joinR ? 1 : 0;
        rockU[6] = m.mist;
        g.shaded(Shaders.ROCK, rockU, as.noise, null, null, xy, uv, col, n, strip, (n / 2 - 1) * 6, false);
    }

    private static float height(World.Mass m, float[] line, float x) {
        float k = M.clamp((x - m.x0) / World.STEP, 0, line.length - 1.001f);
        int i = (int) k;
        return M.lerp(line[i], line[i + 1], k - i);
    }

    private void put(int k, float x, float y, float u, float w, int c) {
        xy[k * 2] = x;
        xy[k * 2 + 1] = y;
        uv[k * 2] = u;
        uv[k * 2 + 1] = w;
        col[k] = c;
    }

    /** 顶沿压一笔浓墨 */
    private void crest(Gfx g, View v, World.Mass m) {
        int ink = 0xFF282236;
        float a = Math.max(m.x0 - 2, seeL), b = Math.min(m.x1 + 2, seeR), step = 48;
        if (b <= a) return;
        batch.begin(g, as.soft, false);
        float x = a, y = v.sy(m.topAt(x), 0) + 2;
        for (int i = (int) Math.floor(a / step) + 1; x < b; i++) {
            float nx = Math.min(b, i * step);
            float ny = v.sy(m.topAt(nx), 0) + 1 + 2.4f * M.hash(m.seed + i * 7);
            batch.line(v.sx(x, 0) - 1, y, v.sx(nx, 0) + 1, ny, 3.0f + 3.2f * M.hash(m.seed + (i - 1) * 13), 3.0f + 3.2f * M.hash(m.seed + i * 13), ink, ink);
            if (ember > 0) { // 黑日的赤光勾在崖沿上，黑底子里也看得清哪儿能落脚
                int hot = M.alpha(0xFFFF5A64, (0.30f + 0.70f * light) * (0.55f + 0.45f * M.hash(m.seed + i * 3)));
                batch.line(v.sx(x, 0) - 1, y - 3.4f, v.sx(nx, 0) + 1, ny - 3.4f, 1.5f, 1.5f, hot, hot);
            }
            x = nx;
            y = ny;
        }
        batch.end();
    }

    /** 洞顶垂下来的石乳，尖上偶尔挂着一滴水 */
    private void icicles(Gfx g, View v, World.Mass m) {
        batch.begin(g, as.soft, false);
        int first = (int) Math.ceil(Math.max(m.x0 + 30, seeL) / 46), last = (int) Math.floor(Math.min(m.x1 - 30, seeR) / 46);
        for (int i = first; i <= last; i++) {
            float s = M.hash(i * 31 + m.seed), x = i * 46 + 30 * (M.hash(i * 17) - 0.5f);
            float y = m.underAt(x), len = 16 + 150 * s * s * s, wide = 5 + 13 * s;
            float sx = v.sx(x, 0), sy = v.sy(y, 0) - 10;
            batch.line(sx, sy, sx + 3 * (s - 0.5f), sy + len, wide, 0.7f, 0xFF342E48, 0xFF544B70);
            batch.line(sx - wide * 0.4f, sy + 6, sx, sy + len * 0.9f, wide * 0.26f, 0.4f, 0x00786CA0, 0xA0A498CC);
            float drip = (v.time * 0.27f + s * 7) % 1;
            if (s > 0.62f && drip < 0.34f) {
                float d = drip / 0.34f;
                batch.line(sx, sy + len + 620 * d * d, sx, sy + len + 620 * d * d + 7, 1.3f, 0.8f, 0xC0B8C8F0, 0xC0B8C8F0);
            }
        }
        batch.end();
    }

    private void ledge(Gfx g, View v, World.Mass m) {
        float worn = m.kind == World.ROT ? m.worn / World.ROT_TIME : 0;
        if (!m.here()) {
            crumble(g, v, m);
            return;
        }
        g.save();
        if (worn > 0) g.translate(2.6f * worn * M.sin(v.time * 61), 1.8f * worn * M.sin(v.time * 73) + 5 * worn * worn);
        surface(g, v, m, m.top, 1, 0);
        crest(g, v, m);
        if (m.kind == World.ROT) { // 朽石：身上早就满是裂纹，踩上去裂口里透出光
            batch.begin(g, as.soft, false);
            int n = (int) ((m.x1 - m.x0) / 20);
            for (int i = 1; i < n; i++) {
                float x = m.x0 + i * 20 + 10 * (M.hash(m.seed + i * 3) - 0.5f), y = m.topAt(x), len = 20 + 32 * M.hash(m.seed + i * 7);
                float mx = x + 13 * (M.hash(m.seed + i * 11) - 0.5f), ex = x + 24 * (M.hash(m.seed + i * 5) - 0.5f);
                int dark = 0xFF1E182B, hot = M.alpha(0xFFB47CFF, Math.min(1, worn * 1.4f));
                for (int k = 0; k < (worn > 0 ? 2 : 1); k++) {
                    int c = k == 0 ? dark : hot;
                    float wd = k == 0 ? 1.7f : 0.9f;
                    batch.line(v.sx(x, 0), v.sy(y, 0), v.sx(mx, 0), v.sy(y - len * 0.5f, 0), wd, wd * 0.8f, c, c);
                    batch.line(v.sx(mx, 0), v.sy(y - len * 0.5f, 0), v.sx(ex, 0), v.sy(y - len, 0), wd * 0.8f, 0.3f, c, c);
                }
            }
            batch.end();
        }
        g.restore();
    }

    private final float[] tri = new float[10];

    /** 塌下去的那几块，和它们慢慢重新聚拢 */
    private void crumble(Gfx g, View v, World.Mass m) {
        float t = m.gone, back = M.smooth(World.ROT_BACK - 0.7f, World.ROT_BACK, t);
        int n = Math.max(4, (int) ((m.x1 - m.x0) / 26));
        for (int i = 0; i < n; i++) {
            float s = M.hash(m.seed + i * 9), x = m.x0 + (i + 0.5f) * (m.x1 - m.x0) / n, y = m.top[0] - 16 - 20 * s;
            float late = t - 0.10f * s, fall = Math.max(0, late), fade, spin;
            if (back > 0) {
                y -= 46 * (1 - back) * (0.4f + s);
                fade = back * 0.8f;
                spin = (1 - back) * (s - 0.5f) * 3;
            } else {
                if (fall > 1.1f) continue;
                y -= 760 * fall * fall * (0.7f + 0.5f * s) + 30 * fall;
                x += 60 * (s - 0.5f) * fall;
                fade = 1 - M.smooth(0.5f, 1.1f, fall);
                spin = (s - 0.5f) * 5 * fall;
            }
            float r = 15 + 12 * s;
            for (int k = 0; k < 5; k++) {
                float a = spin + s * 9 + k * M.TAU / 5, q = r * (0.75f + 0.5f * M.hash(m.seed + i * 5 + k));
                tri[k * 2] = v.sx(x, 0) + M.cos(a) * q;
                tri[k * 2 + 1] = v.sy(y, 0) + M.sin(a) * q * 0.8f;
            }
            g.poly(tri, 5, M.alpha(0xFF423A58, fade));
        }
    }

    // ---------------------------------------------------------------- 水、桥、风

    private void water(Gfx g, View v, World.Mass m) {
        float l = Math.max(m.x0, seeL), r = Math.min(m.x1, seeR), y = m.top[0];
        if (r <= l || seeB > y) return;
        float t = v.sy(y, 0), b = Math.min(v.sy(seeB, 0), t + (m.x0 > World.ABYSS - 3000 ? 84 : 330)); // 领域里那一潭浅，别从浮岛肚子底下漏出来
        g.save();
        g.translate(v.sx(l, 0), t);
        waterU[0] = v.time % 256;
        waterU[1] = l - m.x0;
        waterU[2] = sunX - v.sx(l, 0);
        waterU[3] = night;
        waterU[4] = tr;
        waterU[5] = tg;
        waterU[6] = tb;
        g.effect(Shaders.WATER, 0, -1, r - l, b - t, waterU, as.noise, null);
        g.restore();
    }

    private void bridge(Gfx g, View v, World.Mass m, float hvx) {
        int n = (int) ((m.x1 - m.x0) / World.STEP);
        boolean torn = m.x0 > 4300 && m.x0 < 5400, tornR = !torn && m.x1 < 5400; // 断口在哪一头
        int rope = 0xFF3E354E, wood = 0xFF524662, lit = 0xFF9488A8;
        batch.begin(g, as.soft, false);
        float px = 0, py = 0, was = 62;
        for (int i = 0; i <= n; i++) {
            float x = Math.min(m.x1, m.x0 + i * World.STEP), y = m.topAt(x), sx = v.sx(x, 0), sy = v.sy(y, 0);
            float end = Math.min(x - m.x0, m.x1 - x), hand = 62 - (torn && x - m.x0 < 130 ? (130 - x + m.x0) * 0.42f : tornR && m.x1 - x < 130 ? (130 - m.x1 + x) * 0.42f : 0);
            if (i > 0) {
                float slope = (sy - py) / (sx - px);
                batch.line(px, py + 5, sx, sy + 5, 2.0f, 2.0f, rope, rope); // 底索
                batch.line(px, py - was + 4 * M.sin(i * 0.7f + v.time), sx, sy - hand + 4 * M.sin(i * 0.7f + 0.7f + v.time), 1.5f, 1.5f, rope, rope); // 扶索
                if (M.hash(m.seed + i * 5) > 0.10f) { // 偶尔缺一块板
                    float cx = (px + sx) / 2, cy = (py + sy) / 2;
                    batch.line(cx - 10, cy - 10 * slope + 1, cx + 10, cy + 10 * slope + 1, 3.6f, 3.6f, wood, wood);
                    batch.line(cx - 9, cy - 9 * slope - 1.6f, cx + 9, cy + 9 * slope - 1.6f, 0.9f, 0.9f, lit, lit);
                }
            }
            if (i % 4 == 2 && end > 20) {
                batch.line(sx, sy + 4, sx, sy - hand, 1.1f, 1.1f, rope, rope);
                if (M.hash(m.seed + i * 3) > 0.45f) { // 系在扶索上的旧符纸
                    float sway = 0.3f * M.sin(v.time * 2.2f + i) - 0.25f - M.clamp(hvx / 2600, -0.3f, 0.3f), len = 24 + 14 * M.hash(i);
                    batch.line(sx, sy - hand, sx + sway * len, sy - hand + len, 4.6f, 3.8f, 0xF0D9CDB8, 0xE0B8A890);
                    batch.line(sx + sway * 5, sy - hand + 6, sx + sway * len * 0.8f, sy - hand + len * 0.8f, 0.9f, 0.9f, 0xE0A8342C, 0xE0A8342C);
                }
            }
            px = sx;
            py = sy;
            was = hand;
        }
        if (torn || tornR) { // 断口：几根绳头、两块板晃荡着垂下去
            float x = torn ? m.x0 : m.x1, y = m.topAt(x), dir = torn ? -1 : 1;
            for (int k = 0; k < 3; k++) {
                float ax = v.sx(x, 0), ay = v.sy(y, 0) + 5 - (k == 2 ? 12 : 0);
                for (int i = 0; i < 6 - k; i++) {
                    float a = 0.28f * dir * (1 - i * 0.18f) + 0.12f * M.sin(v.time * 1.3f + i * 0.5f + k * 2), nx = ax + 26 * M.sin(a), ny = ay + 26 * M.cos(a);
                    batch.line(ax, ay, nx, ny, 1.9f, 1.7f, rope, rope);
                    if (k == 0 && i % 2 == 1) batch.line(nx - 10, ny + 3 * dir, nx + 10, ny - 3 * dir, 3.4f, 3.4f, wood, wood);
                    ax = nx;
                    ay = ny;
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) { // 桥头的石桩
            if (side < 0 ? torn : tornR) continue;
            float x = v.sx(side < 0 ? m.x0 - 8 : m.x1 + 8, 0), y = v.sy(m.topAt(side < 0 ? m.x0 : m.x1), 0);
            batch.line(x, y + 8, x + side * 5, y - 84, 9, 6.5f, 0xFF3A314C, 0xFF524768);
            batch.line(x + 3, y, x + side * 5 + 2, y - 80, 1.6f, 1.2f, 0xA09A8EB4, 0xD0BAB0D4);
        }
        batch.end();
    }

    /** 上升的风：一缕缕往上抽的淡墨（调用方已开启 batch） */
    private void windsBatched(View v, World world) {
        for (World.Wind q : world.winds) {
            if (!seen(q.x0 - 40, q.x1 + 40, q.y0, q.y1)) continue;
            float tall = q.y1 - q.y0;
            for (int i = 0; i < 26; i++) {
                float s = M.hash(i * 7 + 3), run = (v.time * (0.30f + 0.30f * s) * 900 / tall + M.hash(i * 3)) % 1, len = 90 + 190 * M.hash(i * 5);
                float x = q.x0 + (q.x1 - q.x0) * M.hash(i * 11), y = q.y0 + tall * run, fade = M.smooth(0, 0.12f, run) * M.smooth(1, 0.80f, run);
                float bend = 16 * M.sin(run * 9 + i), top = 16 * M.sin(run * 9 + i + 1.1f);
                int c = M.alpha(i % 4 == 0 ? 0x90A884F0 : dusk(0x70F2EEF4, 0x70A89CD0), fade);
                batch.line(v.sx(x + bend, 0), v.sy(y, 0), v.sx(x + top, 0), v.sy(y + len, 0), 0.5f, 2.2f + 2 * s, c & 0xFFFFFF, c);
            }
        }
    }

    // ---------------------------------------------------------------- 草与苇

    /** 草叶随风，人掠过时被带得伏倒；苇地里还立着高高的芦花（调用方已开启 batch） */
    private void grassBatched(View v, World world, World.Mass m, float hx, float hy, float hvx, boolean front) {
        float a = Math.max(m.x0 + 24, seeL), b = Math.min(m.x1 - 14, seeR);
        if (b <= a || m.hi < seeB || m.kind == World.LEDGE && m.hi > seeT) return;
        World.Region region = null;
        int first = (int) Math.ceil(a / 64), last = (int) Math.floor(b / 64);
        for (int i = first; i <= last; i++) {
            float seed = M.hash(m.seed + i * 17), x = i * 64 + M.hash(m.seed + i * 5) * 50;
            if (x > b || x < a) continue;
            float top = m.topAt(x);
            if (top < seeB - 20 || top > seeT || drowned(world, x, top)) continue;
            if (region == null || x < region.x0 || x > region.x1 || top < region.y0 || top > region.y1) region = world.regionAt(x * world.side, top + 5);
            float reed = region == null ? 0.5f : region.reed;
            float near = 1 - M.clamp(Math.abs(hy - top) / 120, 0, 1), gust = M.clamp(Math.abs(hvx) / 900, 0, 2) * near, dir = Math.signum(hvx);
            float sx = v.sx(x, 0), sy = v.sy(top, 0), d = (x - hx) / 95, push = gust * (float) Math.exp(-(d + 0.5f * dir) * (d + 0.5f * dir));
            if (!front && seed > 0.42f - 0.25f * reed && seed < 0.40f + 0.6f * reed) tuft(sx, sy, v.time, x, m.seed + i * 23, seed, push * dir);
            if (reed > 0.8f && M.hash(m.seed + i * 41) < 0.55f * reed - 0.12f) {
                for (int k = 0; k < 4; k++) {
                    float f = M.hash(m.seed + i * 53 + k * 7);
                    if (f > 0.74f == front) stalk(sx + (k - 1.5f) * 15 + 9 * f, sy, v.time, x + k * 30, f, push * dir, front, reed);
                }
            }
        }
    }

    private static boolean drowned(World world, float x, float top) {
        World.Mass[] ws = world.waters;
        for (int i = 0; i < ws.length; i++) {
            World.Mass m = ws[i];
            if (x > m.x0 && x < m.x1 && top < m.top[0]) return top > m.top[0] - 700;
        }
        return false;
    }

    private void tuft(float x, float y, float time, float wx, int key, float seed, float push) {
        int blades = 3 + (int) (seed * 5);
        for (int k = 0; k < blades; k++) {
            float f = M.hash(key + k * 3), len = 9 + f * 21 * seed;
            float bend = -5 - 5 * M.sin(time * 2.1f + wx * 0.013f + k) + (k - blades / 2f) * 3.2f - push * 26;
            float bx = x + (k - blades / 2f) * 3.4f, down = Math.abs(push), mx = bx + bend * 0.32f, my = y - len * 0.58f * (1 - 0.25f * down);
            float ex = bx + bend * 1.15f, ey = y - len * (1 - 0.5f * down);
            int c = k % 3 == 2 ? 0xE060557A : 0xFF3E3552;
            batch.line(bx, y + 3, mx, my, 2.0f, 1.6f, 0xFF2E273D, c);
            batch.line(mx, my, ex, ey, 1.6f, 0.4f, c, c);
        }
    }

    /** 一茎芦苇：弯弯的细秆、几片披下来的长叶、一穗被风吹向一边的白花 */
    private void stalk(float x, float y, float time, float wx, float f, float push, boolean front, float tall) {
        float len = (74 + 92 * f) * tall * (front ? 1.10f : 1), wind = 0.30f + 0.13f * M.sin(time * 1.25f + wx * 0.006f) + 0.05f * M.sin(time * 2.9f + wx * 0.02f) + 0.9f * push;
        int ink = front ? 0xFF322A42 : 0xFF5A506E, leaf = front ? 0xF0443958 : 0xE06E6482, plume = dusk(front ? 0xF0ECE4E8 : 0xE0DDD4DF, 0xD89A8EC4), core = dusk(front ? 0xF0B2A4B0 : 0xD8ADA2B6, 0xD8766A98);
        float px = x, py = y + 4;
        for (int i = 1; i <= 6; i++) { // 越往上弯得越多
            float t = i / 6f, a = -wind * t * t * 1.5f, nx = px + len / 6 * M.sin(a), ny = py - len / 6 * M.cos(a);
            batch.line(px, py, nx, ny, 1.5f - 0.13f * i, 1.4f - 0.13f * i, ink, ink);
            if (i <= 4 && M.hash((int) wx + i * 13) > 0.22f) { // 叶子先往上挑，再顺风垂下去
                float side = i % 2 == 0 ? 1 : -1, l = len * (0.34f - 0.045f * i), mx = nx + side * l * 0.42f - 5 * wind, my = ny - l * 0.42f;
                float ex = nx + side * l * 0.86f - 20 * wind, ey = my + l * (0.10f + 0.10f * i);
                batch.line(nx, ny, mx, my, 0.8f, 1.7f, leaf, leaf);
                batch.line(mx, my, ex, ey, 1.7f, 0.2f, leaf, leaf);
            }
            px = nx;
            py = ny;
        }
        float a = -wind * 1.9f;
        for (int i = 0; i < 9; i++) { // 穗子：一根弯下去的轴，绒毛都朝下风一侧披着
            float t = i / 8f, cx = px + 34 * t * M.sin(a) - 9 * t * t, cy = py - 34 * t * M.cos(a) + 15 * t * t, l = 15 * (1.05f - t) + 4;
            batch.line(cx + 1, cy, cx - l * (0.75f + 0.5f * wind), cy + l * 0.55f, 2.9f - 1.6f * t, 0.3f, i % 3 == 0 ? core : plume, plume & 0xFFFFFF | 0x18000000);
        }
    }

    // ---------------------------------------------------------------- 飘着的

    /** 飘过的墨屑与紫烬：远近大小不一，近的失焦 */
    void motes(Gfx g, View v, float w, float h) {
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 22; i++) {
            float depth = 0.35f + M.hash(i * 7) * 1.1f;
            float span = w + 160;
            float x = ((M.hash(i) * span * 4 - v.camX * depth - v.time * 46 * depth) % span + span) % span - 80;
            float y = ((M.hash(i * 3 + 1) * h + v.camY * depth + v.time * 14 * depth + 26 * M.sin(v.time * 1.1f + i)) % h + h) % h;
            float a = v.time * 1.7f + i, len = (2.0f + 3.4f * M.hash(i * 13)) * (depth > 1.2f ? 2.2f : 1);
            int color = M.alpha(i % 4 == 0 ? 0xAA7B3FD6 : gloom > 0.4f ? 0x907880A8 : 0x7A201A2C, depth > 1.2f ? 0.55f : 1);
            float cx = M.cos(a) * len, cy = M.sin(a) * len * 0.6f;
            batch.line(x - cx, y - cy, x + cx, y + cy, 1.7f * depth, 1.0f * depth, color, color);
        }
        batch.end();
    }

    /** 无昼里那圈亮处（画面坐标）和暗到几分 */
    float poolX, poolY, poolR = 200, poolDark;
    private final float[] filmU = new float[10];

    /** 整个画面最后罩一层：压暗四角；洞里只有人身边看得清 */
    void film(Gfx g, float w, float h, float dark, float eyeX, float eyeY) {
        filmU[0] = w;
        filmU[1] = h;
        filmU[2] = dark;
        filmU[3] = eyeX;
        filmU[4] = eyeY;
        filmU[5] = gloom;
        filmU[6] = poolX;
        filmU[7] = poolY;
        filmU[8] = poolR;
        filmU[9] = poolDark;
        g.effect(Shaders.FILM, 0, 0, w, h, filmU, as.noise, null);
    }
}
