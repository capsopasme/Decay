package io.github.capsopasme.decay.game;

/**
 * 画出来的四处天地：赤砂遗都、熔炉深渊、坠云港、禁页书库。和雕刻出来的那几处不同，这里是整张画好的远景、中景、路面和摆件，
 * 只管摆放、接长、压暗；大招那一刻和别处一样整个沉下去。
 */
final class Land {
    private static final int DUNES = 0, FORGE = 1, DOCK = 2, LIBRARY = 3, LANDS = 4;
    private final Tex[] far = new Tex[LANDS], mid = new Tex[LANDS], road = new Tex[LANDS], items = new Tex[LANDS];
    /** 中景里发光的那部分（赤砂没有） */
    private final Tex[] glow = new Tex[LANDS];

    /** 中景：放大几倍、底边落在哪、跟着镜头起伏几成、横向挪几成 */
    private static final float[] MID_K = {1.0f, 1.06f, 1.06f, 1.06f}, MID_BASE = {668, 722, 704, 718}, MID_LIFT = {0.14f, 0.12f, 0.13f, 0.12f};
    private static final double[] MID_PX = {0.11, 0.09, 0.10, 0.09};
    /** 中景脚下化进去的那团气：颜色、浓淡 */
    private static final int[] HAZE = {0xB0785A, 0x3A201C, 0x2C3654, 0x222650};
    private static final float[] HAZE_A = {0.82f, 0.70f, 0.66f, 0.74f};
    /** 垂挂物的明暗、脚下那道沿的颜色、天堑深处的颜色 */
    private static final float[] HANG_SHADE = {0.66f, 0.56f, 0.64f, 0.62f}, PROP_SHADE = {0.80f, 0.74f, 0.80f, 0.76f};
    private static final int[] RIM = {0x57FFD49A, 0x6BFF9A58, 0x66A8C8FF, 0x52CFC0FF}, DEEP = {0x24100E, 0x180604, 0x070B18, 0x090718};

    Land(Assets.Loader l) {
        for (int i = 0; i < LANDS; i++) {
            far[i] = l.load(LandCut.LANDS[i] + "_far");
            mid[i] = l.load(LandCut.LANDS[i] + "_mid");
            road[i] = l.load(LandCut.LANDS[i] + "_road_t");
            items[i] = l.load("s_" + LandCut.LANDS[i]);
            if (i != DUNES) glow[i] = l.load(LandCut.LANDS[i] + "_glow");
        }
    }

    private final float[] xy = new float[8], uv = new float[8];
    private final int[] col = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};
    private float gloom;

    private static float h(int n) {
        return M.hash(n);
    }

    /** 顶点色：k 是明暗，跟着大招一起沉进靛蓝里 */
    private int tone(float k, float a) {
        float d = M.lerp(1, 0.34f, gloom), r = k * M.lerp(1, d * 0.62f, gloom), g = k * M.lerp(1, d * 0.66f, gloom), b = k * M.lerp(1, d, gloom);
        return (int) (M.clamp(a, 0, 1) * 255) << 24 | (int) (M.clamp(r, 0, 1) * 255) << 16 | (int) (M.clamp(g, 0, 1) * 255) << 8 | (int) (M.clamp(b, 0, 1) * 255);
    }

    private void corner(int i, float x, float y, float u, float v) {
        xy[i * 2] = x;
        xy[i * 2 + 1] = y;
        uv[i * 2] = u;
        uv[i * 2 + 1] = v;
    }

    private void box(Gfx g, Tex t, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int top, int low, boolean add) {
        corner(0, x0, y0, u0, v0);
        corner(1, x1, y0, u1, v0);
        corner(2, x0, y1, u0, v1);
        corner(3, x1, y1, u1, v1);
        col[0] = col[1] = top;
        col[2] = col[3] = low;
        g.tris(t, xy, uv, col, 4, QUAD, 6, 0, add);
    }

    /** 图集里的第 cut 件：脚踩点在 (x,y)，横竖各放大多少；lean 是绕顶上中点偏多少 */
    private void item(Gfx g, int land, int cut, float x, float y, float kx, float ky, boolean flip, float lean, int c) {
        float[] r = LandCut.ITEMS[land][cut];
        float wide = (r[2] - r[0]) * kx, tall = (r[3] - r[1]) * ky, top = y - r[4] * ky, u0 = flip ? r[2] : r[0], u1 = flip ? r[0] : r[2];
        corner(0, x - wide / 2, top, u0, r[1]);
        corner(1, x + wide / 2, top, u1, r[1]);
        corner(2, x - wide / 2 + lean * tall, top + tall, u0, r[3]);
        corner(3, x + wide / 2 + lean * tall, top + tall, u1, r[3]);
        col[0] = col[1] = col[2] = col[3] = c;
        g.tris(items[land], xy, uv, col, 4, QUAD, 6, 0, false);
    }

    // ---------------------------------------------------------------- 远处

    void back(Gfx g, int land, float w, float ht, double scroll, float lift, float time, float dark) {
        gloom = dark;
        // 远景是一整张：只在左右余量里极慢地来回挪，永远不露接缝
        Tex t = far[land];
        float k = w * 1.14f / t.w, fw = t.w * k, fh = t.h * k, pan = (fw - w) * (0.5f - 0.5f * (float) Math.cos(scroll / 26000.0));
        float top = -(fh - ht) * 0.45f + lift * 0.03f;
        box(g, t, -pan, top, fw - pan, top + fh, 0, 0, t.w, t.h, tone(1, 1), tone(1, 1), false);
        if (top + fh < ht) g.rect(0, top + fh - 1, w, ht, tone(0.1f, 1));
        if (land == DOCK) lightning(g, -pan + fw * 0.61f, top + fh * 0.36f, fh, w, ht, time);
        // 中景一正一反接着铺
        Tex m = mid[land];
        float mk = MID_K[land], tw = m.w * mk, mh = m.h * mk, base = MID_BASE[land] + lift * MID_LIFT[land];
        double px = scroll * MID_PX[land];
        long i0 = (long) Math.floor(px / tw);
        float flick = land == FORGE ? 0.40f + 0.06f * M.sin(time * 2.3f) + 0.04f * M.sin(time * 7.1f) : 0.55f + 0.05f * M.sin(time * 5.3f) * M.sin(time * 2.9f);
        for (long i = i0; (float) (i * (double) tw - px) < w; i++) {
            float x = (float) (i * (double) tw - px);
            boolean flip = (i & 1) != 0;
            float u0 = flip ? m.w : 0, u1 = flip ? 0 : m.w;
            box(g, m, x, base - mh, x + tw, base, u0, 0, u1, m.h - 0.5f, tone(1, 1), tone(1, 1), false);
            Tex lit = glow[land];
            if (lit != null) box(g, lit, x, base - mh, x + tw, base, flip ? lit.w : 0, 0, flip ? 0 : lit.w, lit.h - 0.5f, tone(1, flick), tone(1, flick), true);
        }
        // 中景脚下化进尘雾（铁水的热气）里
        int haze = HAZE[land];
        float d = 1 - 0.8f * gloom;
        int solid = 0xFF000000 | (int) ((haze >> 16 & 255) * d) << 16 | (int) ((haze >> 8 & 255) * d) << 8 | (int) ((haze & 255) * d);
        box(g, null, 0, base - 90, w, base - 1, 0, 0, 0, 0, solid & 0xFFFFFF, M.alpha(solid, HAZE_A[land]), false);
        int deep = 0xFF000000 | (int) ((solid >> 16 & 255) * 0.20f) << 16 | (int) ((solid >> 8 & 255) * 0.16f) << 8 | (int) ((solid & 255) * 0.18f);
        box(g, null, 0, base - 1, w, ht, 0, 0, 0, 0, M.alpha(solid, HAZE_A[land]), deep, false); // 只有天堑里看得到这一截：越往下越深
        hangers(g, land, w, scroll, lift, time);
        if (land == FORGE) for (int i = 0; i < 4; i++) { // 底下铁水映上来的红光
            double span = w + 500, x = h(i * 13 + 5) * span * 3 - scroll * 0.16;
            x -= span * Math.floor(x / span);
            g.glow((float) x - 250, 690 + lift * 0.14f, 280 + 90 * h(i), M.alpha(0xFFFF5A20, (0.11f + 0.03f * M.sin(time * 1.3f + i * 2)) * (1 - gloom)), true);
        }
    }

    /** 坠云港远处的闪电：隔一阵劈一下，连闪两回，云被照亮一大团 */
    private void lightning(Gfx g, float x, float y, float fh, float w, float ht, float time) {
        float period = 5.3f, at = time % period;
        int n = (int) (time / period);
        if (at > 0.5f || h(n * 17 + 3) < 0.25f) return;
        float a = at < 0.07f ? 1 : at < 0.15f ? 0.25f : at < 0.22f ? 0.85f : M.clamp(1 - (at - 0.22f) / 0.28f, 0, 1) * 0.5f;
        a *= 1 - 0.85f * gloom;
        x += (h(n * 7) - 0.5f) * fh * 0.5f;
        g.glow(x, y, fh * 0.42f, M.alpha(0xFF9AB8FF, 0.55f * a), true);
        g.glow(x, y, fh * 0.16f, M.alpha(0xFFE8F0FF, 0.60f * a), true);
        g.rect(0, 0, w, ht, M.alpha(0xFF8CA8E8, 0.10f * a));
        if (at > 0.2f) return;
        float px = x, py = y - fh * 0.34f; // 一道折来折去的细电光
        for (int i = 0; i < 9; i++) {
            float nx = px + (h(n * 31 + i) - 0.5f) * 56, ny = py + fh * 0.055f;
            bolt(g, px, py, nx, ny, 5 - i * 0.4f, M.alpha(0xFFEAF2FF, a));
            if (i == 3 || i == 6) bolt(g, nx, ny, nx + (h(n + i) - 0.5f) * 130, ny + 46, 2, M.alpha(0xFFBCD0FF, a * 0.8f));
            px = nx;
            py = ny;
        }
    }

    private void bolt(Gfx g, float x0, float y0, float x1, float y1, float wide, int c) {
        float dx = x1 - x0, dy = y1 - y0, l = M.hypot(dx, dy) + 1e-4f, nx = -dy / l * wide / 2, ny = dx / l * wide / 2;
        corner(0, x0 + nx, y0 + ny, 0, 0);
        corner(1, x1 + nx, y1 + ny, 0, 0);
        corner(2, x0 - nx, y0 - ny, 0, 0);
        corner(3, x1 - nx, y1 - ny, 0, 0);
        col[0] = col[1] = col[2] = col[3] = c;
        g.tris(null, xy, uv, col, 4, QUAD, 6, 0, true);
    }

    /** 天堑里头：崖口以下一层层暗下去；熔炉的坑底还映着铁水的红 */
    void pit(Gfx g, int land, float x0, float y0, float x1, float y1, float dark) {
        int deep = DEEP[land];
        if (land == DOCK) { // 坠云港的栈桥悬在半空：底下是云海，只往下淡淡地暗
            float t = Math.max(y0, y1) + 40;
            box(g, null, x0, t, x1, t + 420, 0, 0, 0, 0, deep, 0xB0000000 | deep, false);
            g.glow((x0 + x1) / 2, t + 300, Math.min(420, (x1 - x0) * 0.9f), M.alpha(0xFF6A88D0, 0.16f * (1 - dark)), true);
            return;
        }
        float top = Math.max(y0, y1), mid = top + 120;
        corner(0, x0, y0 + 8, 0, 0);
        corner(1, x1, y1 + 8, 0, 0);
        corner(2, x0, mid, 0, 0);
        corner(3, x1, mid, 0, 0);
        col[0] = col[1] = deep;
        col[2] = col[3] = 0xD0000000 | deep;
        g.tris(null, xy, uv, col, 4, QUAD, 6, 0, false);
        box(g, null, x0, mid, x1, top + 600, 0, 0, 0, 0, 0xD0000000 | deep, 0xFF000000 | deep, false);
        if (land == FORGE) g.glow((x0 + x1) / 2, mid + 190, Math.min(380, (x1 - x0) * 0.75f), M.alpha(0xFFE03A08, 0.34f * (1 - dark)), true);
    }

    /** 从画面顶上垂下来的旗、灯、笼子和料斗，在路后头慢慢晃 */
    private void hangers(Gfx g, int land, float w, double scroll, float lift, float time) {
        double px = scroll * 0.42;
        float gap = 780;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int n = (int) (i * 29 + land * 7 + 3);
            if (h(n) < 0.35f) continue;
            int cut = LandCut.HANG0 + (h(n + 1) < 0.5f ? 0 : 1);
            float x = (float) (i * gap - px) + h(n + 2) * 380, k = LandCut.ITEMS[land][cut][5] * (0.72f + 0.3f * h(n + 3));
            float clear = M.smooth(250, 440, x); // 别压着左上角的血和分数
            if (clear <= 0.01f) continue;
            item(g, land, cut, x, -12 - 36 * h(n + 4) + M.clamp(lift * 0.12f, -24, 24), k, k, false, (land == DOCK ? 0.085f : 0.035f) * M.sin(time * (0.8f + 0.5f * h(n + 5)) + n), tone(HANG_SHADE[land], clear));
        }
    }

    // ---------------------------------------------------------------- 路边

    private static final float GAP = 520;
    /** 摆件里会发光的：{第几件, 横向几成, 从上往下几成, 半径} */
    private static final float[][][] LIT = {{{2, 0.50f, 0.16f, 95}}, {{2, 0.50f, 0.14f, 90}, {4, 0.50f, 0.10f, 110}},
            {{0, 0.15f, 0.645f, 62}, {3, 0.89f, 0.36f, 74}, {4, 0.30f, 0.32f, 108}, {4, 0.885f, 0.44f, 68}},
            {{0, 0.765f, 0.71f, 72}, {2, 0.46f, 0.12f, 82}, {4, 0.50f, 0.15f, 104}}};

    void props(Gfx g, View v, int land, Road.Slab s, float left, float right, double origin, float time, float dark) {
        gloom = dark;
        long i0 = (long) Math.floor((origin + v.camX + left - 400) / GAP);
        for (long i = i0; (float) (i * GAP - origin) < v.camX + right + 400; i++) {
            int n = (int) (i * 23 + 9);
            float x = (float) (i * GAP - origin) + h(n + 1) * 260;
            if (h(n) < 0.40f || x < s.x0 + (s.joined ? 0 : 150) || x > s.x1 - (s.joins ? 0 : 150)) continue;
            int q = (int) (h(n + 2) * LandCut.PROPS * 0.999f);
            float[] r = LandCut.ITEMS[land][LandCut.PROP + q];
            float k = r[5] * (0.85f + 0.28f * h(n + 3)), tall = (r[3] - r[1]) * k, sx = v.sx(x, 0), sy = v.sy(s.at(x), 0) + 9;
            boolean flip = h(n + 5) < 0.35f;
            item(g, land, LandCut.PROP + q, sx, sy - tall + r[4] * k, k, k, flip, 0, tone(PROP_SHADE[land], 1));
            for (float[] lamp : LIT[land]) {
                if ((int) lamp[0] != q) continue;
                float lx = sx + (lamp[1] - 0.5f) * (flip ? -1 : 1) * (r[2] - r[0]) * k, ly = sy - tall * (1 - lamp[2]);
                float flick = (0.88f + 0.12f * M.sin(time * 9 + n) * M.sin(time * 5.3f + n * 2)) * (1 - 0.6f * gloom);
                g.glow(lx, ly, lamp[3] * k * 1.5f, M.alpha(0xFFFF8A34, 0.26f * flick), true);
                g.glow(lx, ly, lamp[3] * k * 0.42f, M.alpha(0xFFFFC874, 0.48f * flick), true);
            }
        }
    }

    // ---------------------------------------------------------------- 脚下

    private static final int COLS = 82, ROWS = 7;
    private final float[] gxy = new float[COLS * ROWS * 2], guv = new float[COLS * ROWS * 2];
    private final int[] gc = new int[COLS * ROWS];
    private final short[] gi = new short[(COLS - 1) * (ROWS - 1) * 6];
    private final float[] depth = new float[ROWS], shade = new float[ROWS], edgeX = new float[COLS], edgeY = new float[COLS];

    private static float edge(float d, float seed) {
        return 8 + 46 * M.noise(d * 0.016f + seed * 40) + 18 * M.noise(d * 0.06f + seed * 9) + d * 0.16f - 18 * M.smooth(30, 0, d);
    }

    /** 甲皇从地里顶出来的石柱：一截砖身，顶上压一层带碎石边的石台。ground 是柱脚下的地有多高 */
    void stele(Gfx g, View v, Road.Slab s, float ground, float dark) {
        gloom = dark;
        Tex t = road[0];
        float walk = LandCut.ROAD[0][0], l = v.sx(s.x0, 0), r = v.sx(s.x1, 0), top = v.sy(s.y[0] + s.press - s.drop, 0), foot = v.sy(ground - 34, 0), u = 200 + s.seed * 1200, in = 34;
        if (foot > top + 26) {
            box(g, t, l + in, top + 22, r - in, foot, u, walk + 14, u + (r - l - 2 * in) * 1.5f, Math.min(t.h - 2, walk + 14 + (foot - top) * 1.5f), tone(0.98f, 1), tone(0.42f, 1), false);
            box(g, t, l + in, top + 22, l + in + 12, foot, u, walk + 14, u + 8, walk + 30, tone(1.0f, 0.55f), tone(0.5f, 0.3f), false); // 左棱受光
        }
        box(g, t, l - 6, top - walk + 2, r + 6, top + 34, u, 0, u + (r - l + 12), walk + 32, tone(1, 1), tone(0.74f, 1), false);
    }

    void hill(Gfx g, View v, int land, Road.Slab s, float left, float right, double origin, float dark) {
        gloom = dark;
        Tex t = road[land];
        float walk = LandCut.ROAD[land][0], from = Math.max(s.x0, v.camX + left - 40), to = Math.min(s.x1, v.camX + right + 40);
        if (to <= from) return;
        int n = Math.min(COLS - 1, Math.max(1, (int) Math.ceil((to - from) / 32)));
        depth[0] = -walk;
        depth[1] = 14;
        depth[2] = 48;
        depth[3] = 96;
        depth[4] = 160;
        depth[5] = t.h - walk - 1;
        depth[6] = 900;
        shade[0] = 1;
        shade[1] = 1;
        shade[2] = 0.94f;
        shade[3] = 0.84f;
        shade[4] = 0.70f;
        shade[5] = 0.40f;
        shade[6] = 0.22f;
        double base = origin % t.w;
        for (int i = 0; i <= n; i++) {
            edgeX[i] = M.lerp(from, to, i / (float) n);
            edgeY[i] = s.at(edgeX[i]);
        }
        int cols = n + 1;
        for (int k = 0; k < ROWS; k++) for (int i = 0; i < cols; i++) {
            float x = edgeX[i], a = x, q = 0, d = Math.max(0, depth[k]);
            if (!s.joined && x < s.x0 + 260) { // 崖边往里收，越深收得越多
                q = 1 - (x - s.x0) / 260;
                a += edge(d, s.seed) * q;
            }
            if (!s.joins && x > s.x1 - 260) {
                float p = 1 - (s.x1 - x) / 260;
                a -= edge(d, s.seed + 1) * p;
                q = Math.max(q, p);
            }
            int at = k * cols + i;
            gxy[at * 2] = v.sx(a, 0);
            gxy[at * 2 + 1] = v.sy(edgeY[i] - depth[k], 0);
            guv[at * 2] = (float) (base + a);
            guv[at * 2 + 1] = Math.min(t.h - 0.5f, Math.max(0.5f, walk + depth[k]));
            gc[at] = tone(shade[k] * (1 - 0.5f * q * q * q), 1);
        }
        int m = 0;
        for (int k = 0; k < ROWS - 1; k++) for (int i = 0; i < n; i++) {
            int a = k * cols + i, b = a + 1, c = a + cols, d = c + 1;
            gi[m++] = (short) a;
            gi[m++] = (short) b;
            gi[m++] = (short) c;
            gi[m++] = (short) c;
            gi[m++] = (short) b;
            gi[m++] = (short) d;
        }
        g.tris(t, gxy, guv, gc, cols * ROWS, gi, m, 0, false);
        // 脚踩的那道沿上镶一线暖光：背景再花也看得清路
        int rim = M.alpha(RIM[land] | 0xFF000000, (RIM[land] >>> 24) / 255f * (1 - 0.6f * gloom));
        for (int i = 0; i < cols; i++) {
            gxy[i * 2] = v.sx(edgeX[i], 0);
            gxy[i * 2 + 1] = v.sy(edgeY[i], 0) - 1;
            gxy[(cols + i) * 2] = gxy[i * 2];
            gxy[(cols + i) * 2 + 1] = gxy[i * 2 + 1] + 9;
            gc[i] = rim;
            gc[cols + i] = rim & 0xFFFFFF;
        }
        g.tris(null, gxy, null, gc, cols * 2, gi, n * 6, 0, true);
    }

    void isle(Gfx g, View v, int land, Road.Slab s, float dark) {
        gloom = dark;
        float wide = s.x1 - s.x0, cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press - s.drop, 0);
        int cut = wide < 380 ? LandCut.SMALL : wide < 700 ? LandCut.MID : LandCut.BIG;
        float[] r = LandCut.ITEMS[land][cut];
        float kx = (wide + 26) / (r[2] - r[0]), ky = M.clamp(kx, 0.62f, 1.0f);
        item(g, land, cut, cx, y, kx, ky, s.seed < 0.5f, 0, tone(0.96f, 1));
    }
}
