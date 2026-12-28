package io.github.capsopasme.decay.game;

/**
 * 攒着画浮雕贴图：同一张图、同一套颜色的凑成一批。顶点色不是颜色，见 {@link Paints}：雾、明暗、摆动、不透明度。
 */
final class Relief {
    private static final int QUADS = 700;
    private final float[] xy = new float[QUADS * 8], uv = new float[QUADS * 8];
    private final int[] col = new int[QUADS * 4];
    private final short[] idx = new short[QUADS * 6];
    private int nv, ni;
    private Gfx g;
    private Tex tex, noise;
    final float[] u = new float[17];

    /** 雕出来的那几张图集后头接上灯城的 */
    static final float[][] AT = join();

    private static float[][] join() {
        float[][] a = java.util.Arrays.copyOf(Cut.AT, Cut.AT.length + CityCut.AT.length);
        for (int i = 0; i < CityCut.AT.length; i++) {
            float[] r = CityCut.AT[i].clone();
            r[0] += Cut.SHEETS.length;
            a[Cut.AT.length + i] = r;
        }
        return a;
    }

    Relief(Tex noise) {
        this.noise = noise;
    }

    /** 用这处地方的颜色；fog 是远处要化进去的颜色 */
    void look(Gfx g, float[] s0, float[] l0, float[] s1, float[] l1, float[] fog, float time, float glow) {
        end();
        this.g = g;
        System.arraycopy(s0, 0, u, 0, 3);
        System.arraycopy(l0, 0, u, 3, 3);
        System.arraycopy(s1, 0, u, 6, 3);
        System.arraycopy(l1, 0, u, 9, 3);
        System.arraycopy(fog, 0, u, 12, 3);
        u[15] = time;
        u[16] = glow;
    }

    void use(Tex t) {
        if (t != tex) end();
        tex = t;
    }

    void end() {
        if (ni > 0) g.shaded(Paints.RELIEF, u, noise, tex, null, xy, uv, col, nv, idx, ni, false);
        nv = ni = 0;
    }

    static int code(float fog, float light, float sway, float alpha) {
        return (int) (M.clamp(alpha, 0, 1) * 255) << 24 | (int) (M.clamp(fog, 0, 1) * 255) << 16 | (int) (M.clamp(light, 0, 1) * 255) << 8 | (int) (M.clamp(sway, 0, 1) * 255);
    }

    private int v(float x, float y, float s, float t, int c) {
        xy[nv * 2] = x;
        xy[nv * 2 + 1] = y;
        uv[nv * 2] = s;
        uv[nv * 2 + 1] = t;
        col[nv] = c;
        return nv++;
    }

    void room(int verts, int index) {
        if (nv + verts > col.length || ni + index > idx.length) end();
    }

    /** 左上、右上、右下、左下；上下两行各一个顶点码 */
    void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int top, int low) {
        room(4, 6);
        int a = v(x0, y0, u0, v0, top), b = v(x1, y0, u1, v0, top), c = v(x1, y1, u1, v1, low), d = v(x0, y1, u0, v1, low);
        tri(a, b, c);
        tri(a, c, d);
    }

    void tri(int a, int b, int c) {
        idx[ni++] = (short) a;
        idx[ni++] = (short) b;
        idx[ni++] = (short) c;
    }

    /** 图集里的一件，落脚点对在 (x,y)；flip 左右翻 */
    void put(Tex[] sheets, int cut, float x, float y, float kx, float ky, boolean flip, float sway, int top, int low) {
        float[] c = AT[cut];
        use(sheets[(int) c[0]]);
        float l = x - c[5] * kx, r = l + c[3] * kx, t = y - c[6] * ky, b = t + c[4] * ky, u0 = c[1], u1 = c[1] + c[3];
        if (flip) {
            l = x - (c[3] - c[5]) * kx;
            r = l + c[3] * kx;
            float k = u0;
            u0 = u1;
            u1 = k;
        }
        quad(l, t, r, b, u0, c[2], u1, c[2] + c[4], top, low);
    }

    void put(Tex[] sheets, int cut, float x, float y, float k, boolean flip, int top, int low) {
        put(sheets, cut, x, y, k, k, flip, 0, top, low);
    }

    /** 任意仿射摆放：转 rot 弧度 */
    void spin(Tex[] sheets, int cut, float x, float y, float kx, float ky, float rot, int code) {
        float[] c = AT[cut];
        use(sheets[(int) c[0]]);
        room(4, 6);
        float cs = M.cos(rot), sn = M.sin(rot);
        int first = nv;
        for (int i = 0; i < 4; i++) {
            float px = ((i == 1 || i == 2 ? c[3] : 0) - c[5]) * kx, py = ((i >= 2 ? c[4] : 0) - c[6]) * ky;
            v(x + px * cs - py * sn, y + px * sn + py * cs, c[1] + (i == 1 || i == 2 ? c[3] : 0), c[2] + (i >= 2 ? c[4] : 0), code);
        }
        tri(first, first + 1, first + 2);
        tri(first, first + 2, first + 3);
    }

    // ---------------------------------------------------------------- 长条

    private int pairs;

    void strip() {
        pairs = 0;
    }

    void pair(float x0, float y0, float s0, float t0, int c0, float x1, float y1, float s1, float t1, int c1) {
        if (pairs > 0 && (nv + 2 > col.length || ni + 6 > idx.length)) {
            int o = nv - 2;
            float[] k = {xy[o * 2], xy[o * 2 + 1], uv[o * 2], uv[o * 2 + 1], xy[o * 2 + 2], xy[o * 2 + 3], uv[o * 2 + 2], uv[o * 2 + 3]};
            int a = col[o], b = col[o + 1];
            end();
            v(k[0], k[1], k[2], k[3], a);
            v(k[4], k[5], k[6], k[7], b);
        } else if (pairs == 0) room(2, 0);
        int i = v(x0, y0, s0, t0, c0), j = v(x1, y1, s1, t1, c1);
        if (pairs++ > 0) {
            tri(i - 2, i - 1, i);
            tri(i, i - 1, j);
        }
    }
}
