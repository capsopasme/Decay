package io.github.capsopasme.decay.game;

/**
 * 画出来的五处天地：赤砂遗都、熔炉深渊、坠云港、禁页书库、水车镇。和雕刻出来的那几处不同，这里是整张画好的远景、中景、路面和摆件，
 * 只管摆放、接长、压暗；大招那一刻和别处一样整个沉下去。
 * 水车镇另有几样活的：风车和水车在转，渠水在淌，烟囱冒烟，彩旗在飘，鸽子见人就飞；偶师一到，天色暗成黄昏，窗子一扇扇亮起来。
 */
final class Land {
    private static final int DUNES = 0, FORGE = 1, DOCK = 2, LIBRARY = 3, VILLAGE = 4, LANDS = 5;
    private final Tex[] far = new Tex[LANDS], mid = new Tex[LANDS], road = new Tex[LANDS], items = new Tex[LANDS];
    /** 中景里发光的那部分（赤砂没有） */
    private final Tex[] glow = new Tex[LANDS];
    /** 水车镇的第二张中景、它的发光层、拆下来的风车叶 */
    private final Tex mid2, glow2, mill;
    /** 水车镇此刻有几分黄昏（别处永远是 0） */
    float dusk;
    private float now;
    private double run;
    private final Mesh mesh = new Mesh();

    /** 中景：放大几倍、底边落在哪、跟着镜头起伏几成、横向挪几成 */
    private static final float[] MID_K = {1.0f, 1.06f, 1.06f, 1.06f, 1.0f}, MID_BASE = {668, 722, 704, 718, 688}, MID_LIFT = {0.14f, 0.12f, 0.13f, 0.12f, 0.13f};
    private static final double[] MID_PX = {0.11, 0.09, 0.10, 0.09, 0.10};
    /** 中景脚下化进去的那团气：颜色、浓淡 */
    private static final int[] HAZE = {0xB0785A, 0x3A201C, 0x2C3654, 0x222650, 0x9CBCCC};
    private static final float[] HAZE_A = {0.82f, 0.70f, 0.66f, 0.74f, 0.45f};
    /** 垂挂物的明暗、脚下那道沿的颜色、天堑深处的颜色 */
    private static final float[] HANG_SHADE = {0.66f, 0.56f, 0.64f, 0.62f, 0.86f}, PROP_SHADE = {0.80f, 0.74f, 0.80f, 0.76f, 0.94f};
    private static final int[] RIM = {0x57FFD49A, 0x6BFF9A58, 0x66A8C8FF, 0x52CFC0FF, 0x40FFF4C8}, DEEP = {0x24100E, 0x180604, 0x070B18, 0x090718, 0x10283A};

    Land(Assets.Loader l) {
        for (int i = 0; i < LANDS; i++) {
            far[i] = l.load(LandCut.LANDS[i] + "_far");
            mid[i] = l.load(LandCut.LANDS[i] + "_mid");
            road[i] = l.load(LandCut.LANDS[i] + "_road_t");
            items[i] = l.load("s_" + LandCut.LANDS[i]);
            if (i != DUNES) glow[i] = l.load(LandCut.LANDS[i] + "_glow");
        }
        mid2 = l.load("village_mid2");
        glow2 = l.load("village_glow2");
        mill = l.load("village_mill");
    }

    private final float[] xy = new float[8], uv = new float[8];
    private final int[] col = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};
    private float gloom;

    private static float h(int n) {
        return M.hash(n);
    }

    private float cr = 1, cg = 1, cb = 1;

    /** 接下来画的这一层，入黄昏时染成什么色 */
    private void cast(int land, float r, float g, float b) {
        float d = land == VILLAGE ? dusk : 0;
        cr = M.lerp(1, r, d);
        cg = M.lerp(1, g, d);
        cb = M.lerp(1, b, d);
    }

    /** 顶点色：k 是明暗，跟着大招一起沉进靛蓝里 */
    private int tone(float k, float a) {
        float d = M.lerp(1, 0.34f, gloom), r = k * cr * M.lerp(1, d * 0.62f, gloom), g = k * cg * M.lerp(1, d * 0.66f, gloom), b = k * cb * M.lerp(1, d, gloom);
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
        now = time;
        run = scroll;
        // 远景是一整张：只在左右余量里极慢地来回挪，永远不露接缝
        Tex t = far[land];
        float k = w * 1.14f / t.w, fw = t.w * k, fh = t.h * k, pan = (fw - w) * (0.5f - 0.5f * (float) Math.cos(scroll / 26000.0));
        float top = -(fh - ht) * 0.45f + lift * 0.03f;
        if (land == VILLAGE) sky(g, t, -pan, top, fw, fh, w, time);
        else {
            cast(land, 1, 1, 1);
            box(g, t, -pan, top, fw - pan, top + fh, 0, 0, t.w, t.h, tone(1, 1), tone(1, 1), false);
        }
        if (top + fh < ht) g.rect(0, top + fh - 1, w, ht, tone(0.1f, 1));
        if (land == DOCK) lightning(g, -pan + fw * 0.61f, top + fh * 0.36f, fh, w, ht, time);
        Tex m = mid[land];
        float mk = MID_K[land], tw = m.w * mk, mh = m.h * mk, base = MID_BASE[land] + lift * MID_LIFT[land];
        double px = scroll * MID_PX[land];
        if (land == VILLAGE) town(g, w, px, base, time);
        else { // 中景一正一反接着铺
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
        }
        // 中景脚下化进尘雾（铁水的热气）里
        int haze = land == VILLAGE ? M.mix(0xFF000000 | HAZE[land], 0xFF5A3C64, dusk) : HAZE[land];
        float d = 1 - 0.8f * gloom;
        int solid = 0xFF000000 | (int) ((haze >> 16 & 255) * d) << 16 | (int) ((haze >> 8 & 255) * d) << 8 | (int) ((haze & 255) * d);
        box(g, null, 0, base - 90, w, base - 1, 0, 0, 0, 0, solid & 0xFFFFFF, M.alpha(solid, HAZE_A[land]), false);
        int deep = 0xFF000000 | (int) ((solid >> 16 & 255) * 0.20f) << 16 | (int) ((solid >> 8 & 255) * 0.16f) << 8 | (int) ((solid & 255) * 0.18f);
        if (land == VILLAGE) canal(g, w, ht, px, base, time);
        else box(g, null, 0, base - 1, w, ht, 0, 0, 0, 0, M.alpha(solid, HAZE_A[land]), deep, false); // 只有天堑里看得到这一截：越往下越深
        if (land == VILLAGE) bunting(g, w, scroll, lift, time);
        else hangers(g, land, w, scroll, lift, time);
        if (land == FORGE) for (int i = 0; i < 4; i++) { // 底下铁水映上来的红光
            double span = w + 500, x = h(i * 13 + 5) * span * 3 - scroll * 0.16;
            x -= span * Math.floor(x / span);
            g.glow((float) x - 250, 690 + lift * 0.14f, 280 + 90 * h(i), M.alpha(0xFFFF5A20, (0.11f + 0.03f * M.sin(time * 1.3f + i * 2)) * (1 - gloom)), true);
        }
    }

    // ---------------------------------------------------------------- 水车镇

    /** 天：白天原样，黄昏时上头沉成紫蓝、天边烧成橘红，再出几颗星 */
    private void sky(Gfx g, Tex t, float x, float top, float fw, float fh, float w, float time) {
        cast(VILLAGE, 0.30f, 0.26f, 0.52f);
        int high = tone(1, 1);
        cast(VILLAGE, 1.0f, 0.62f, 0.50f);
        int rim = tone(1, 1);
        cast(VILLAGE, 0.78f, 0.46f, 0.54f);
        int low = tone(1, 1);
        float split = 0.60f;
        box(g, t, x, top, x + fw, top + fh * split, 0, 0, t.w, t.h * split, high, rim, false);
        box(g, t, x, top + fh * split, x + fw, top + fh, 0, t.h * split, t.w, t.h, rim, low, false);
        cast(VILLAGE, 1, 1, 1);
        if (dusk <= 0.5f) return;
        float a = M.smooth(0.5f, 1, dusk) * (1 - gloom);
        for (int i = 0; i < 22; i++) {
            float sx = h(i * 5 + 2) * w, sy = 14 + h(i * 5 + 3) * 210, tw = 0.6f + 0.4f * M.sin(time * (1.2f + 2 * h(i)) + i * 2.3f);
            g.glow(sx, sy, 2.4f + 2.2f * h(i + 9), M.alpha(0xFFFFF0E0, 0.85f * a * tw), true);
        }
    }

    /** 中景两张轮着接，后一张压住前一张的两头；风车叶另画，慢慢地转 */
    private void town(Gfx g, float w, double px, float base, float time) {
        Tex a = mid[VILLAGE], b = mid2;
        float aw = a.w, ah = a.h, bk = 1.04f, bw = b.w * bk, bh = b.h * bk, over = 140;
        double period = aw + bw - 2 * over;
        long i0 = (long) Math.floor(px / period) - 1;
        cast(VILLAGE, 0.48f, 0.37f, 0.55f);
        int high = tone(1, 1);
        cast(VILLAGE, 0.56f, 0.42f, 0.50f);
        int low = tone(1, 1);
        cast(VILLAGE, 1, 1, 1);
        for (long i = i0; (float) (i * period - px) < w; i++) {
            float x = (float) (i * period - px);
            if (x + aw < 0) continue;
            box(g, a, x, base - ah, x + aw, base, 0, 0, a.w, a.h - 0.5f, high, low, false);
            windows(g, 0, glow[VILLAGE], x, base - ah, aw, ah, w, (int) i, time);
            smoke(g, 0, x, base - ah, 1, w, (int) i, time);
        }
        for (long i = i0; (float) (i * period - px) < w; i++) {
            float x = (float) (i * period - px) + aw - over, y = base + 14 * bk - bh;
            if (x + bw < 0 || x > w) continue;
            box(g, b, x, y, x + bw, y + bh, 0, 0, b.w, b.h - 0.5f, high, low, false);
            windows(g, 1, glow2, x, y, bw, bh, w, (int) i, time);
            smoke(g, 1, x, y, bk, w, (int) i, time);
            float hx = x + LandCut.MILL_X * bk, hy = y + LandCut.MILL_Y * bk, half = mill.w * bk / 2;
            if (hx + half < 0 || hx - half > w) continue;
            spun(g, mill, 0, 0, mill.w, mill.h, hx, hy, half, time * 0.42f + (i & 3) * 0.4f, high);
        }
    }

    /** 把贴图上的一块方图绕中心转 angle 画出来 */
    private void spun(Gfx g, Tex t, float u0, float v0, float u1, float v1, float x, float y, float half, float angle, int c) {
        float cs = M.cos(angle) * half, sn = M.sin(angle) * half;
        corner(0, x - cs + sn, y - sn - cs, u0, v0);
        corner(1, x + cs + sn, y + sn - cs, u1, v0);
        corner(2, x - cs - sn, y - sn + cs, u0, v1);
        corner(3, x + cs - sn, y + sn + cs, u1, v1);
        col[0] = col[1] = col[2] = col[3] = c;
        g.tris(t, xy, uv, col, 4, QUAD, 6, 0, false);
    }

    /** 黄昏里的灯：一组组先后亮起来，亮了就轻轻地跳 */
    private void windows(Gfx g, int which, Tex t, float x, float y, float wide, float tall, float w, int tile, float time) {
        if (dusk <= 0.3f) return;
        float kx = wide / t.w, ky = tall / t.h;
        float[][] boxes = LandCut.LAMPS[which];
        for (int i = 0; i < boxes.length; i++) {
            float[] r = boxes[i];
            float x0 = x + r[0] * kx, x1 = x + r[2] * kx;
            if (x1 < 0 || x0 > w) continue;
            int n = tile * 31 + i * 7 + which * 101;
            float at = 0.34f + 0.56f * h(n), on = M.smooth(at, at + 0.05f, dusk);
            if (on <= 0) continue;
            float flick = 0.90f + 0.10f * M.sin(time * (2.5f + 2 * h(n + 1)) + n);
            int c = M.alpha(0xFFFFFFFF, on * flick * (1 - 0.7f * gloom));
            box(g, t, x0, y + r[1] * ky, x1, y + r[3] * ky, r[0], r[1], r[2], r[3], c, c, true);
        }
    }

    /** 烟囱里一团团往上飘、越飘越淡的炊烟 */
    private void smoke(Gfx g, int which, float x, float y, float k, float w, int tile, float time) {
        int puff = M.mix(0xFFEEF0EC, 0xFF8A6C8C, dusk);
        for (float[] at : LandCut.SMOKE[which]) {
            float sx = x + at[0] * k, sy = y + at[1] * k;
            if (sx < -120 || sx > w + 60) continue;
            for (int j = 0; j < 7; j++) {
                float u = time * 0.11f + j / 7f + h(tile * 13 + j) * 0.05f;
                u -= (float) Math.floor(u);
                float r = 7 + 24 * u, a = 0.34f * (1 - u) * M.smooth(0, 0.14f, u) * (1 - gloom);
                g.glow(sx + 56 * u * u + 7 * M.sin(u * 9 + j), sy - 6 - 120 * u, r, M.alpha(puff, a), false);
            }
        }
    }

    private static final int[] FLAG = {0xF2EAD4, 0x6E90B8, 0x8CA65C, 0xD29468, 0xA888B4};
    private static final float SPAN = 620;
    private final float[] knot = new float[2];

    private void cord(float x0, float y0, float x1, float y1, float sag, float u) {
        knot[0] = M.lerp(x0, x1, u);
        knot[1] = M.lerp(y0, y1, u) + sag * 4 * u * (1 - u);
    }

    /** 街上拉的彩旗串；黄昏时旗子之间的小灯泡一颗颗亮起来 */
    private void bunting(Gfx g, float w, double scroll, float lift, float time) {
        double px = scroll * 0.36;
        long i0 = (long) Math.floor(px / SPAN) - 1;
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1 && dusk <= 0.45f) break;
            Mesh m = pass == 0 ? mesh.begin(g) : null;
            for (long i = i0; (float) (i * (double) SPAN - px) < w; i++) {
                int n = (int) (i * 13 + 5);
                if (h(n) < 0.42f) continue;
                float x0 = (float) (i * (double) SPAN - px), x1 = x0 + SPAN, drift = M.clamp(lift * 0.10f, -20, 20);
                float y0 = 4 + 46 * h((int) i * 7 + 1) + drift, y1 = 4 + 46 * h((int) (i + 1) * 7 + 1) + drift;
                float sag = 72 + 34 * h(n + 2) + 3 * M.sin(time * 1.3f + i);
                if (pass == 0) {
                    float lx = x0, ly = y0;
                    for (int k = 1; k <= 14; k++) {
                        cord(x0, y0, x1, y1, sag, k / 14f);
                        m.line(lx, ly, knot[0], knot[1], 2.2f, M.alpha(0xFF5A4636, 0.85f * M.smooth(250, 440, lx)));
                        lx = knot[0];
                        ly = knot[1];
                    }
                    for (int k = 0; k < 12; k++) {
                        cord(x0, y0, x1, y1, sag, (k + 0.20f) / 12f);
                        float ax = knot[0], ay = knot[1];
                        cord(x0, y0, x1, y1, sag, (k + 0.78f) / 12f);
                        float bx = knot[0], by = knot[1], clear = M.smooth(250, 440, ax);
                        if (clear <= 0.01f || bx < -10 || ax > w + 10) continue;
                        float flap = M.sin(time * (2.6f + h(n + k)) + k * 1.7f + i);
                        int rgb = FLAG[(int) (h(n + k + 31) * 4.99f)];
                        int lit = M.mix(0xFF000000 | rgb, 0xFF241830, 0.50f * dusk + 0.6f * gloom);
                        float tx = (ax + bx) / 2 + 5 * flap, ty = (ay + by) / 2 + 30 + 2 * flap;
                        m.tri(ax, ay, bx, by, tx, ty, M.alpha(lit, 0.94f * clear));
                        m.tri((ax + bx) / 2, (ay + by) / 2, bx, by, tx, ty, M.alpha(M.mix(lit, 0xFF000000, 0.16f), 0.94f * clear)); // 半边背光，旗子才有折
                    }
                } else for (int k = 1; k < 12; k++) {
                    cord(x0, y0, x1, y1, sag, k / 12f);
                    float clear = M.smooth(250, 440, knot[0]);
                    float at = 0.48f + 0.42f * h(n + k + 57), on = M.smooth(at, at + 0.05f, dusk) * clear * (1 - 0.7f * gloom);
                    if (on <= 0.01f || knot[0] < -20 || knot[0] > w + 20) continue;
                    float tw = 0.88f + 0.12f * M.sin(time * 3 + k + i * 5);
                    g.glow(knot[0], knot[1] + 6, 26, M.alpha(0xFFFF9A40, 0.30f * on * tw), true);
                    g.glow(knot[0], knot[1] + 6, 7, M.alpha(0xFFFFE8B0, 0.95f * on * tw), true);
                }
            }
            if (m != null) m.end();
        }
    }

    /** 水面在画面上的高度 */
    private float level;

    /** 街和对岸之间的那条渠：水面、房子的倒影、往后淌的波光。街面把它挡住，只在天堑里看得见 */
    private void canal(Gfx g, float w, float ht, double px, float base, float time) {
        level = base - 80;
        float shade = 0.65f * gloom, wy = level;
        int surf = M.mix(M.mix(0xFF8CCAD0, 0xFFD88C80, dusk), 0xFF000000, shade);
        int body = M.mix(M.mix(0xFF356C7C, 0xFF503462, dusk), 0xFF000000, shade);
        int deep = M.mix(M.mix(0xFF12303E, 0xFF140C20, dusk), 0xFF000000, shade);
        box(g, null, 0, wy, w, wy + 26, 0, 0, 0, 0, surf, body, false);
        box(g, null, 0, wy + 26, w, ht, 0, 0, 0, 0, body, deep, false);
        reflections(g, w, px, base, time);
        box(g, null, 0, wy - 6, w, wy, 0, 0, 0, 0, surf & 0xFFFFFF, surf, false);
        int glint = M.mix(0xFFFFFFFF, 0xFFFFC890, dusk);
        for (int row = 0; row < 5; row++) {
            float gap = 96 + 22 * row, depth = 2 + row * (10 + row * 3), speed = 120 - 14 * row;
            double run1 = run + time * speed;
            long i0 = (long) Math.floor(run1 / gap) - 1;
            for (long i = i0; (float) (i * (double) gap - run1) < w; i++) {
                int n = (int) (i * 17 + row * 5);
                float a = (float) (i * (double) gap - run1) + h(n) * gap * 0.5f, b = a + 16 + 40 * h(n + 1);
                if (b <= 0) continue;
                float y = wy + depth + 2.2f * M.sin(time * 2 + n), thick = 2.6f - 0.25f * row;
                bolt(g, a, y, b, y, thick, M.alpha(glint, (0.55f - 0.08f * row) * (1 - shade)), false);
            }
        }
    }

    /** 对岸的房子倒在水里：一条条横着错开一点，水才像在动 */
    private void reflections(Gfx g, float w, double px, float base, float time) {
        Tex a = mid[VILLAGE], b = mid2;
        float aw = a.w, bk = 1.04f, bw = b.w * bk, over = 140;
        double period = aw + bw - 2 * over;
        long i0 = (long) Math.floor(px / period) - 1;
        cast(VILLAGE, 0.56f, 0.42f, 0.56f);
        for (int layer = 0; layer < 2; layer++) {
            Tex t = layer == 0 ? a : b;
            float k = layer == 0 ? 1 : bk, wide = t.w * k, top = layer == 0 ? base - a.h : base + 14 * bk - b.h * bk, row = (level - top) / k;
            for (long i = i0; (float) (i * period - px) < w; i++) {
                float x = (float) (i * period - px) + (layer == 0 ? 0 : aw - over);
                if (x + wide < 0 || x > w) continue;
                for (int j = 0; j < 9; j++) {
                    float y = level + j * 12, sway = (1.2f + 0.55f * j) * M.sin(time * 2.1f - j * 1.25f);
                    float v0 = row - j * 17, v1 = row - (j + 1) * 17, a0 = 0.50f * (1 - j / 9f), a1 = 0.50f * (1 - (j + 1) / 9f);
                    box(g, t, x + sway, y, x + wide + sway, y + 12, 0, v0, t.w, v1, tone(1, a0), tone(1, a1), false);
                }
            }
        }
        cast(VILLAGE, 1, 1, 1);
    }

    /** 两岸石基脚下的白沫 */
    private void foam(Gfx g, float x0, float x1) {
        int white = M.mix(0xFFFFFFFF, 0xFFFFC890, dusk);
        for (int side = 0; side < 2; side++) {
            float at = side == 0 ? x0 + 152 : x1 - 152, dir = side == 0 ? 1 : -1;
            for (int j = 0; j < 8; j++) {
                float u = now * 0.8f + j / 8f;
                u -= (float) Math.floor(u);
                g.glow(at + dir * (2 + 60 * u), level + 3 + 3 * M.sin(now * 6 + j * 2), 11 - 6 * u, M.alpha(white, 0.75f * (1 - u) * (1 - 0.65f * gloom)), false);
            }
        }
    }

    /** 石板路上啄食的鸽子：人快到跟前就扑棱着往前飞走 */
    void pigeons(Gfx g, View v, Road.Slab s, float left, float right, double origin, float heroX, float time, float dark) {
        float gap = 1180;
        long i0 = (long) Math.floor((origin + v.camX + left - 1100) / gap);
        Mesh m = mesh.begin(g);
        for (long i = i0; (float) (i * (double) gap - origin) < v.camX + right + 200; i++) {
            int n = (int) (i * 37 + 11);
            if (h(n) < 0.40f) continue;
            float cx = (float) (i * (double) gap - origin) + h(n + 1) * 560;
            if (cx < s.x0 + 150 || cx > s.x1 - 220) continue;
            int count = 2 + (int) (h(n + 2) * 2.99f);
            for (int j = 0; j < count; j++) {
                float x = cx + j * 38 + h(n + j + 3) * 20, fear = 300 + 150 * h(n + j * 5 + 7), u = (heroX + fear - x) / 520;
                if (u > 1.7f) continue;
                float y = s.at(x), fly = Math.max(0, u);
                x += fly * (150 + 90 * h(n + j + 9)) + fly * fly * 260;
                y += fly * (260 + 120 * h(n + j + 13)) + fly * fly * 180;
                float sx = v.sx(x, 0), sy = v.sy(y, 0);
                if (sx < left - 60 || sx > right + 60) continue;
                pigeon(m, sx, sy, fly, h(n + j + 17) < 0.5f ? -1 : 1, time + h(n + j + 19) * 9, M.clamp(1 - (u - 1.3f) / 0.4f, 0, 1), dark);
            }
        }
        m.end();
    }

    private int feather(int rgb, float a, float dark) {
        return M.alpha(M.mix(0xFF000000 | rgb, 0xFF1C1830, 0.45f * dusk + 0.6f * dark), a);
    }

    private void pigeon(Mesh m, float x, float y, float fly, float face, float time, float a, float dark) {
        int back = feather(0xA8B0C4, a, dark), belly = feather(0x7A8296, a, dark), wing = feather(0x646C84, a, dark), tip = feather(0x3E4256, a, dark);
        int neck = feather(0x5E8C86, a, dark), beak = feather(0xE8A060, a, dark), eye = feather(0x241818, a, dark);
        if (fly <= 0) {
            float peck = M.sin(time * 2.6f), dip = peck > 0.55f ? M.sin((peck - 0.55f) / 0.45f * M.PI) : 0;
            m.line(x - 4, y - 8, x - 4, y, 2, beak);
            m.line(x + 4, y - 8, x + 4, y, 2, beak);
            m.tri(x - face * 9, y - 15, x - face * 24, y - 9, x - face * 9, y - 8, tip);
            m.oval(x, y - 13, 13, 8.5f, back, belly);
            m.tri(x + face * 2, y - 18, x - face * 17, y - 11, x + face * 3, y - 9, wing);
            float hx = x + face * (10 + 5 * dip), hy = y - 23 + 15 * dip;
            m.line(x + face * 8, y - 15, hx, hy, 7, neck);
            m.disc(hx, hy, 5.2f, back);
            m.tri(hx + face * 4, hy - 1.5f, hx + face * 10, hy + 1 + 2 * dip, hx + face * 4, hy + 2.5f, beak);
            m.disc(hx + face * 1.5f, hy - 1, 1.3f, eye);
            return;
        }
        float beat = M.sin(time * 24), up = -26 * beat;
        m.tri(x - 4, y - 15, x - 20 - 4 * beat, y - 14 + up, x + 8, y - 15, tip); // 里侧的翅膀
        m.tri(x - 9, y - 14, x - 25, y - 8, x - 9, y - 8, tip);
        m.oval(x, y - 13, 13, 7, back, belly);
        m.line(x + 9, y - 15, x + 15, y - 19, 7, neck);
        m.disc(x + 16, y - 20, 4.8f, back);
        m.tri(x + 20, y - 21, x + 26, y - 19, x + 20, y - 18, beak);
        m.tri(x - 6, y - 14, x - 14 - 8 * beat, y - 16 + up, x + 9, y - 15, wing);
        m.tri(x - 14 - 8 * beat, y - 16 + up, x - 25 - 10 * beat, y - 14 + up * 1.15f, x - 4, y - 14, tip);
    }

    // ----------------------------------------------------------------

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
            bolt(g, px, py, nx, ny, 5 - i * 0.4f, M.alpha(0xFFEAF2FF, a), true);
            if (i == 3 || i == 6) bolt(g, nx, ny, nx + (h(n + i) - 0.5f) * 130, ny + 46, 2, M.alpha(0xFFBCD0FF, a * 0.8f), true);
            px = nx;
            py = ny;
        }
    }

    private void bolt(Gfx g, float x0, float y0, float x1, float y1, float wide, int c, boolean add) {
        float dx = x1 - x0, dy = y1 - y0, l = M.hypot(dx, dy) + 1e-4f, nx = -dy / l * wide / 2, ny = dx / l * wide / 2;
        corner(0, x0 + nx, y0 + ny, 0, 0);
        corner(1, x1 + nx, y1 + ny, 0, 0);
        corner(2, x0 - nx, y0 - ny, 0, 0);
        corner(3, x1 - nx, y1 - ny, 0, 0);
        col[0] = col[1] = col[2] = col[3] = c;
        g.tris(null, xy, uv, col, 4, QUAD, 6, 0, add);
    }

    /** 天堑里头：崖口以下一层层暗下去；熔炉的坑底还映着铁水的红 */
    void pit(Gfx g, int land, float x0, float y0, float x1, float y1, float dark) {
        if (land == VILLAGE) { // 渠水早就铺好了（见 canal），这里只添两岸的白沫
            gloom = dark;
            foam(g, x0, x1);
            return;
        }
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
            {{0, 0.765f, 0.71f, 72}, {2, 0.46f, 0.12f, 82}, {4, 0.50f, 0.15f, 104}},
            {{2, 0.66f, 0.22f, 64}}};

    void props(Gfx g, View v, int land, Road.Slab s, float left, float right, double origin, float time, float dark) {
        gloom = dark;
        cast(land, 0.66f, 0.54f, 0.62f);
        long i0 = (long) Math.floor((origin + v.camX + left - 400) / GAP);
        for (long i = i0; (float) (i * GAP - origin) < v.camX + right + 400; i++) {
            int n = (int) (i * 23 + 9);
            float x = (float) (i * GAP - origin) + h(n + 1) * 260;
            if (h(n) < 0.40f || x < s.x0 + (s.joined ? 0 : 150) || x > s.x1 - (s.joins ? 0 : 150)) continue;
            int q = (int) (h(n + 2) * LandCut.PROPS * 0.999f);
            float[] r = LandCut.ITEMS[land][LandCut.PROP + q];
            float k = r[5] * (0.85f + 0.28f * h(n + 3)), tall = (r[3] - r[1]) * k, sx = v.sx(x, 0), sy = v.sy(s.at(x), 0) + 9;
            boolean flip = h(n + 5) < 0.35f;
            if (land == VILLAGE && q == 1) { // 水车：轮子在架子后头转
                float[] w = LandCut.ITEMS[land][LandCut.WHEEL];
                float hub = sx + (LandCut.WHEEL_X - (r[2] - r[0]) / 2) * k * (flip ? -1 : 1);
                spun(g, items[land], w[0], w[1], w[2], w[3], hub, sy - tall + LandCut.WHEEL_Y * k, (w[2] - w[0]) * w[5] / 2 * (0.85f + 0.28f * h(n + 3)), time * 0.6f + n, tone(PROP_SHADE[land], 1));
            }
            item(g, land, LandCut.PROP + q, sx, sy - tall + r[4] * k, k, k, flip, 0, tone(PROP_SHADE[land], 1));
            for (float[] lamp : LIT[land]) {
                if ((int) lamp[0] != q) continue;
                float lx = sx + (lamp[1] - 0.5f) * (flip ? -1 : 1) * (r[2] - r[0]) * k, ly = sy - tall * (1 - lamp[2]);
                float flick = (0.88f + 0.12f * M.sin(time * 9 + n) * M.sin(time * 5.3f + n * 2)) * (1 - 0.6f * gloom);
                if (land == VILLAGE) flick *= 0.16f + 0.84f * dusk; // 白天路灯只剩一点底色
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
        cast(DUNES, 1, 1, 1);
        Tex t = road[0];
        float walk = LandCut.ROAD[0][0], l = v.sx(s.x0, 0), r = v.sx(s.x1, 0), top = v.sy(s.y[0] + s.press - s.drop, 0), foot = v.sy(ground - 34, 0), u = 200 + s.seed * 1200, in = 34;
        if (foot > top + 26) {
            box(g, t, l + in, top + 22, r - in, foot, u, walk + 14, u + (r - l - 2 * in) * 1.5f, Math.min(t.h - 2, walk + 14 + (foot - top) * 1.5f), tone(0.98f, 1), tone(0.42f, 1), false);
            box(g, t, l + in, top + 22, l + in + 12, foot, u, walk + 14, u + 8, walk + 30, tone(1.0f, 0.55f), tone(0.5f, 0.3f), false); // 左棱受光
        }
        box(g, t, l - 6, top - walk + 2, r + 6, top + 34, u, 0, u + (r - l + 12), walk + 32, tone(1, 1), tone(0.74f, 1), false);
    }

    Road paths;

    void hill(Gfx g, View v, int land, Road.Slab s, float left, float right, double origin, float dark) {
        gloom = dark;
        cast(land, 0.60f, 0.48f, 0.59f);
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
            float deep = k == 0 && paths != null ? depth[k] * (1 - paths.bare(x)) : depth[k]; // 铺了别的路面，草皮就剃掉
            gxy[at * 2] = v.sx(a, 0);
            gxy[at * 2 + 1] = v.sy(edgeY[i] - deep, 0);
            guv[at * 2] = (float) (base + a);
            guv[at * 2 + 1] = Math.min(t.h - 0.5f, Math.max(0.5f, walk + deep));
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
        int edge = RIM[land] | 0xFF000000;
        if (land == VILLAGE) edge = M.mix(edge, 0xFFFFB070, dusk);
        int rim = M.alpha(edge, (RIM[land] >>> 24) / 255f * (1 - 0.6f * gloom));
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
        cast(land, 0.66f, 0.54f, 0.62f);
        float wide = s.x1 - s.x0, cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press - s.drop, 0);
        int cut = wide < 380 ? LandCut.SMALL : wide < 700 ? LandCut.MID : LandCut.BIG;
        float[] r = LandCut.ITEMS[land][cut];
        float kx = (wide + 26) / (r[2] - r[0]), ky = M.clamp(kx, 0.62f, 1.0f);
        item(g, land, cut, cx, y, kx, ky, s.seed < 0.5f, 0, tone(0.96f, 1));
    }
}
