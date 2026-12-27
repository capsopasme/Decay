package io.github.capsopasme.decay.game;

/**
 * 切面宝石：路上凡是碰得着的都是这一种画法——平整的切面、利落的棱线、一圈深色的描边，和背后雕出来的软石头分得开。
 * 颜色就是意思：红的伤人，金的捡，青的踩上去有好处，琥珀的踩了会塌。
 * 坐标是画面坐标（y 向下）；光总从左上来。
 */
final class Gem {
    /** 描边、最深、暗面、中间、亮面、棱线、背后的光 */
    static final int[] RUBY = {0xFF24040F, 0xFF56082A, 0xFF900E36, 0xFFE0203F, 0xFFFF7A66, 0xFFFFE6D8, 0x80FF2A38},
            GOLD = {0xFF4A2004, 0xFFA85A08, 0xFFD88610, 0xFFFFBC28, 0xFFFFEC9C, 0xFFFFFFF6, 0x90FFB838},
            TEAL = {0xFF04283A, 0xFF08586C, 0xFF0E8C9C, 0xFF28D2CC, 0xFFA4FFF0, 0xFFFFFFFF, 0x7038E8E0},
            VIOLET = {0xFF12062A, 0xFF2C1470, 0xFF4E2AB0, 0xFF8A5CF0, 0xFFD0BCFF, 0xFFFFFFFF, 0x808A5CFF},
            AMBER = {0xFF301404, 0xFF74380C, 0xFFAC6016, 0xFFEE9C38, 0xFFFFDC98, 0xFFFFFAEC, 0x40FFB050};

    private Gem() {
    }

    /**
     * 一根六棱的晶柱：从 (x0,y0) 长到尖 (x1,y1)，半宽 w。both 为真时两头都尖（悬在空中的）。
     * 先用 {@link #edge} 垫一遍描边，再画本体，挨在一起的几根才会连成一丛。
     */
    static void crystal(Mesh m, float x0, float y0, float x1, float y1, float w, boolean both, int seed, int[] c) {
        body(m, x0, y0, x1, y1, w, both, seed, c, 0);
    }

    /** 同一根晶柱往外胖一圈的剪影 */
    static void edge(Mesh m, float x0, float y0, float x1, float y1, float w, boolean both, int seed, int color, float grow) {
        float dx = x1 - x0, dy = y1 - y0, l = M.hypot(dx, dy) + 1e-3f, ux = dx / l * grow, uy = dy / l * grow;
        body(m, x0 - ux * 1.4f, y0 - uy * 1.4f, x1 + ux * 1.9f, y1 + uy * 1.9f, w + grow, both, seed, null, color);
    }

    private static void body(Mesh m, float x0, float y0, float x1, float y1, float w, boolean both, int seed, int[] c, int flat) {
        float dx = x1 - x0, dy = y1 - y0, l = M.hypot(dx, dy) + 1e-3f, ux = dx / l, uy = dy / l, nx = -uy, ny = ux;
        if (nx > 0) { // 让 n 总指着左边，亮面就总在左上
            nx = -nx;
            ny = -ny;
        }
        float h0 = M.hash(seed * 3 + 1), h1 = M.hash(seed * 5 + 2), h2 = M.hash(seed * 7 + 3);
        float r1 = w * (0.18f + 0.26f * h0), r2 = -w * (0.30f + 0.24f * h1), tip = Math.min(l * 0.46f, w * (1.9f + 1.3f * h2)), top = l - tip, foot = both ? tip * 0.8f : 0;
        float a0 = top + tip * 0.16f * h0, a1 = top - tip * 0.14f, a2 = top + tip * 0.06f, a3 = top - tip * 0.20f * h1; // 四条棱收口的高低错开
        float b0 = both ? foot * 0.9f : 0, b1 = both ? foot * 1.1f : 0;
        float lx0 = x0 + nx * w, ly0 = y0 + ny * w, px0 = x0 + nx * r1, py0 = y0 + ny * r1, qx0 = x0 + nx * r2, qy0 = y0 + ny * r2, rx0 = x0 - nx * w, ry0 = y0 - ny * w;
        if (c == null) {
            m.quad(lx0 + ux * b0, ly0 + uy * b0, lx0 + ux * a0, ly0 + uy * a0, rx0 + ux * a3, ry0 + uy * a3, rx0 + ux * b1, ry0 + uy * b1, flat);
            m.tri(lx0 + ux * a0, ly0 + uy * a0, x1, y1, rx0 + ux * a3, ry0 + uy * a3, flat);
            if (both) m.tri(lx0 + ux * b0, ly0 + uy * b0, x0, y0, rx0 + ux * b1, ry0 + uy * b1, flat);
            return;
        }
        int deep = both ? c[2] : c[1], hot = M.mix(c[4], c[5], 0.35f);
        // 柱身三面
        m.quad(lx0 + ux * b0, ly0 + uy * b0, lx0 + ux * a0, ly0 + uy * a0, px0 + ux * a1, py0 + uy * a1, px0 + ux * b1, py0 + uy * b1, c[2], hot, c[4], c[2]);
        m.quad(px0 + ux * b1, py0 + uy * b1, px0 + ux * a1, py0 + uy * a1, qx0 + ux * a2, qy0 + uy * a2, qx0 + ux * b0, qy0 + uy * b0, deep, c[3], M.mix(c[3], c[4], 0.3f), deep);
        m.quad(qx0 + ux * b0, qy0 + uy * b0, qx0 + ux * a2, qy0 + uy * a2, rx0 + ux * a3, ry0 + uy * a3, rx0 + ux * b1, ry0 + uy * b1, c[1], c[2], c[1], c[1]);
        // 尖上三面
        m.tri(lx0 + ux * a0, ly0 + uy * a0, x1, y1, px0 + ux * a1, py0 + uy * a1, M.mix(c[4], c[5], 0.62f));
        m.tri(px0 + ux * a1, py0 + uy * a1, x1, y1, qx0 + ux * a2, qy0 + uy * a2, M.mix(c[3], c[4], 0.62f));
        m.tri(qx0 + ux * a2, qy0 + uy * a2, x1, y1, rx0 + ux * a3, ry0 + uy * a3, M.mix(c[2], c[3], 0.45f));
        if (both) {
            m.tri(lx0 + ux * b0, ly0 + uy * b0, x0, y0, px0 + ux * b1, py0 + uy * b1, c[4]);
            m.tri(px0 + ux * b1, py0 + uy * b1, x0, y0, qx0 + ux * b0, qy0 + uy * b0, c[3]);
            m.tri(qx0 + ux * b0, qy0 + uy * b0, x0, y0, rx0 + ux * b1, ry0 + uy * b1, c[1]);
        }
        // 里头折出来的一道亮
        float s0 = b1 + (top - b1) * (0.20f + 0.3f * h2), s1 = s0 + (top - b1) * 0.34f, mid = (r1 + r2) / 2;
        m.tri(x0 + nx * r1 * 0.8f + ux * s0, y0 + ny * r1 * 0.8f + uy * s0, x0 + nx * mid + ux * s1, y0 + ny * mid + uy * s1, x0 + nx * r2 * 0.9f + ux * (s0 + w * 0.7f), y0 + ny * r2 * 0.9f + uy * (s0 + w * 0.7f), M.alpha(c[4], 0.34f));
        // 棱线
        float e = Math.max(1.1f, w * 0.085f);
        int k = M.alpha(c[5], 0.92f), f = M.alpha(c[5], both ? 0.5f : 0.0f);
        m.line(px0 + ux * b1, py0 + uy * b1, px0 + ux * a1, py0 + uy * a1, e, e, f, k);
        m.line(px0 + ux * a1, py0 + uy * a1, x1, y1, e, e * 0.5f, k, k);
        m.line(px0 + ux * a1, py0 + uy * a1, lx0 + ux * a0, ly0 + uy * a0, e, e * 0.6f, k, k);
        m.line(px0 + ux * a1, py0 + uy * a1, qx0 + ux * a2, qy0 + uy * a2, e * 0.8f, e * 0.6f, M.alpha(k, 0.6f), M.alpha(k, 0.6f));
        m.line(qx0 + ux * a2, qy0 + uy * a2, x1, y1, e * 0.6f, e * 0.4f, M.alpha(k, 0.6f), M.alpha(k, 0.6f));
    }

    // ---------------------------------------------------------------- 多面体

    private static final float[] ICO = new float[36];
    private static final byte[] FACE = {0, 11, 5, 0, 5, 1, 0, 1, 7, 0, 7, 10, 0, 10, 11, 1, 5, 9, 5, 11, 4, 11, 10, 2, 10, 7, 6, 7, 1, 8, 3, 9, 4, 3, 4, 2, 3, 2, 6, 3, 6, 8, 3, 8, 9, 4, 9, 5, 2, 4, 11, 6, 2, 10, 8, 6, 7, 9, 8, 1};
    /** 金币用的八面体：上下两个尖、腰上六个角 */
    private static final float[] CUT = new float[8 * 3];
    private static final byte[] CUT_FACE = new byte[36];

    static {
        float t = 1.618034f, k = 1 / M.hypot(1, t);
        float[] p = {-1, t, 0, 1, t, 0, -1, -t, 0, 1, -t, 0, 0, -1, t, 0, 1, t, 0, -1, -t, 0, 1, -t, t, 0, -1, t, 0, 1, -t, 0, -1, -t, 0, 1};
        for (int i = 0; i < 36; i++) ICO[i] = p[i] * k;
        CUT[1] = 1.0f;
        CUT[4] = -1.0f;
        for (int i = 0; i < 6; i++) {
            float a = i * M.TAU / 6;
            CUT[6 + i * 3] = 0.70f * (float) Math.cos(a);
            CUT[7 + i * 3] = 0.14f;
            CUT[8 + i * 3] = 0.70f * (float) Math.sin(a);
            int n = 2 + (i + 1) % 6;
            CUT_FACE[i * 6] = 0;
            CUT_FACE[i * 6 + 1] = (byte) n;
            CUT_FACE[i * 6 + 2] = (byte) (2 + i);
            CUT_FACE[i * 6 + 3] = 1;
            CUT_FACE[i * 6 + 4] = (byte) (2 + i);
            CUT_FACE[i * 6 + 5] = (byte) n;
        }
    }

    private static final float[] q = new float[64 * 3];
    /** 切得更细的球：八十面 */
    private static final float[] FINE = new float[42 * 3];
    private static final byte[] FINE_FACE = new byte[80 * 3];

    static {
        System.arraycopy(ICO, 0, FINE, 0, 36);
        int[] key = new int[30];
        int n = 0, o = 0;
        for (int i = 0; i < 60; i += 3) {
            int[] c = {FACE[i], FACE[i + 1], FACE[i + 2]}, mid = new int[3];
            for (int e = 0; e < 3; e++) {
                int a = Math.min(c[e], c[(e + 1) % 3]), b = Math.max(c[e], c[(e + 1) % 3]), k = 0;
                while (k < n && key[k] != a * 16 + b) k++;
                if (k == n) {
                    key[n++] = a * 16 + b;
                    float x = ICO[a * 3] + ICO[b * 3], y = ICO[a * 3 + 1] + ICO[b * 3 + 1], z = ICO[a * 3 + 2] + ICO[b * 3 + 2], l = (float) Math.sqrt(x * x + y * y + z * z);
                    FINE[36 + k * 3] = x / l;
                    FINE[37 + k * 3] = y / l;
                    FINE[38 + k * 3] = z / l;
                }
                mid[e] = 12 + k;
            }
            int[] f = {c[0], mid[0], mid[2], c[1], mid[1], mid[0], c[2], mid[2], mid[1], mid[0], mid[1], mid[2]};
            for (int v : f) FINE_FACE[o++] = (byte) v;
        }
    }

    /** 一轮切满了面的月亮 */
    static void moon(Mesh m, float x, float y, float r, float roll, int[] c) {
        solid(m, FINE, 42, FINE_FACE, x, y, r, roll, 0.35f, 0.4f, c, Math.max(1, r * 0.014f));
    }

    /** 一颗二十面的晶球：在画面里转 roll，再歪着 tilt */
    static void ball(Mesh m, float x, float y, float r, float roll, float tilt, int[] c) {
        solid(m, ICO, 12, FACE, x, y, r, roll, tilt, 0, c, Math.max(1.2f, r * 0.035f));
    }

    /** 一枚金币：竖着立、绕自己的轴转 */
    static void coin(Mesh m, float x, float y, float r, float turn, int[] c) {
        solid(m, CUT, 8, CUT_FACE, x, y, r, 0.12f, 0.16f, turn, c, 1.3f);
    }

    /** 先绕竖轴转 yaw，再绕横轴歪 tilt，再在画面里转 roll */
    private static void solid(Mesh m, float[] v, int n, byte[] face, float x, float y, float r, float roll, float tilt, float yaw, int[] c, float line) {
        float cr = M.cos(roll), sr = M.sin(roll), ct = M.cos(tilt), st = M.sin(tilt), cy = M.cos(yaw), sy = M.sin(yaw);
        for (int i = 0; i < n; i++) {
            float a = v[i * 3], b = v[i * 3 + 1], d = v[i * 3 + 2], a1 = a * cy + d * sy, d1 = d * cy - a * sy, b1 = b * ct - d1 * st, d2 = b * st + d1 * ct;
            q[i * 3] = a1 * cr - b1 * sr;
            q[i * 3 + 1] = a1 * sr + b1 * cr;
            q[i * 3 + 2] = d2;
        }
        for (int pass = 0; pass < 2; pass++) for (int f = 0; f < face.length; f += 3) {
            int i = face[f] * 3, j = face[f + 1] * 3, k = face[f + 2] * 3;
            float ax = q[j] - q[i], ay = q[j + 1] - q[i + 1], az = q[j + 2] - q[i + 2], bx = q[k] - q[i], by = q[k + 1] - q[i + 1], bz = q[k + 2] - q[i + 2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-5f;
            float mx = q[i] + q[j] + q[k], my = q[i + 1] + q[j + 1] + q[k + 1], mz = q[i + 2] + q[j + 2] + q[k + 2];
            if (nx * mx + ny * my + nz * mz < 0) l = -l;
            nx /= l;
            ny /= l;
            nz /= l;
            if (nz < 0.02f) continue;
            float x0 = x + q[i] * r, y0 = y - q[i + 1] * r, x1 = x + q[j] * r, y1 = y - q[j + 1] * r, x2 = x + q[k] * r, y2 = y - q[k + 1] * r;
            if (pass == 0) {
                m.flat = c[0];
                m.grow = Math.max(3.2f, r * 0.06f);
                m.tri(x0, y0, x1, y1, x2, y2, c[0]);
                m.flat = 0;
                continue;
            }
            float lit = -0.50f * nx + 0.66f * ny + 0.44f * nz, u = M.clamp(lit * 0.62f + 0.42f, 0, 1);
            int col = u < 0.33f ? M.mix(c[1], c[2], u / 0.33f) : u < 0.68f ? M.mix(c[2], c[3], (u - 0.33f) / 0.35f) : M.mix(c[3], c[4], (u - 0.68f) / 0.32f);
            if (lit > 0.86f) col = M.mix(col, c[5], 0.7f);
            m.tri(x0, y0, x1, y1, x2, y2, col);
            int e = M.alpha(c[5], 0.22f + 0.55f * M.clamp(lit, 0, 1));
            m.line(x0, y0, x1, y1, line, e);
            m.line(x1, y1, x2, y2, line, e);
            m.line(x2, y2, x0, y0, line, e);
        }
    }

    /** 四角的一闪 */
    static void twinkle(Mesh m, float x, float y, float s, float turn, int c) {
        for (int i = 0; i < 4; i++) {
            float a = turn + i * M.PI / 2, ca = M.cos(a), sa = M.sin(a);
            m.tri(x + ca * s, y + sa * s, x - sa * s * 0.13f, y + ca * s * 0.13f, x + sa * s * 0.13f, y - ca * s * 0.13f, c);
        }
    }
}
