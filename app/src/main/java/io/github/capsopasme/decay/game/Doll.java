package io.github.capsopasme.decay.game;

/**
 * 怪物：一件件离线雕好的零件（{@link Limb}）按骨架拼起来，光是现打的，所以怎么转、怎么折明暗都对。
 * 坐标是雕刻时的单位，y 向上，原点由 {@link #begin} 定在画面上；{@link #at} 逆时针为正。同一张图集的零件一次画完，后画的盖在上头。
 */
final class Doll {
    private static final int VERTS = 6000, IDX = 24000;
    private final float[] xy = new float[VERTS * 2], uv = new float[VERTS * 2];
    private final int[] col = new int[VERTS];
    private final short[] idx = new short[IDX];
    private int nv, ni;
    private final Tex[] sheets = new Tex[Limb.SHEETS.length];
    private final Tex noise;
    private Gfx g;
    private int sheet = -1;
    private float ox, oy;

    /** x' = a x + c y + e，y' = b x + d y + f */
    private float a = 1, b, c, d = 1, e, f;
    private final float[] stack = new float[6 * 24];
    private int top;

    final float[] u = new float[29];
    /** 整体：蓄力几成、化掉几成、闪白、不透明度 */
    float charge, melt, flash, alpha = 1;

    Doll(Assets.Loader l, Tex noise) {
        this.noise = noise;
        for (int i = 0; i < 1; i++) { // 只剩小怪还用雕出来的零件，都在头一张上；精英和头目换成了画的，见 Puppet
            sheets[i] = l.load(Limb.SHEETS[i]);
            sheets[i].vol = l.load(Limb.SHEETS[i] + "_v");
        }
    }

    /** 主料暗亮、镶边暗亮、第三种料子暗亮、边光、烧起来的颜色 */
    static float[] skin(int s0, int l0, int s1, int l1, int s2, int l2, int rim, int hot) {
        int[] c = {s0, l0, s1, l1, s2, l2, rim, hot};
        float[] o = new float[24];
        for (int i = 0; i < 24; i++) o[i] = (c[i / 3] >> 16 - i % 3 * 8 & 255) / 255f;
        return o;
    }

    static void blend(float[] p, float[] q, float t, float[] out) {
        for (int i = 0; i < 24; i++) out[i] = M.lerp(p[i], q[i], t);
    }

    /** (x,y) 是画面上的位置，k 是一个单位多少像素 */
    Doll begin(Gfx g, float x, float y, float k, float time, float[] skin) {
        this.g = g;
        nv = ni = top = 0;
        sheet = -1;
        ox = x;
        oy = y;
        a = d = k;
        b = c = e = f = 0;
        charge = melt = flash = 0;
        alpha = 1;
        u[0] = time;
        System.arraycopy(skin, 0, u, 1, 24);
        return this;
    }

    void end() {
        if (ni > 0) {
            u[25] = charge;
            u[26] = melt;
            u[27] = flash;
            u[28] = alpha;
            g.shaded(Paints.LIMB, u, noise, sheets[sheet], sheets[sheet].vol, xy, uv, col, nv, idx, ni, false);
        }
        nv = ni = 0;
    }

    void push() {
        int o = top++ * 6;
        stack[o] = a;
        stack[o + 1] = b;
        stack[o + 2] = c;
        stack[o + 3] = d;
        stack[o + 4] = e;
        stack[o + 5] = f;
    }

    void pop() {
        int o = --top * 6;
        a = stack[o];
        b = stack[o + 1];
        c = stack[o + 2];
        d = stack[o + 3];
        e = stack[o + 4];
        f = stack[o + 5];
    }

    void at(float x, float y, float rot, float kx, float ky) {
        float s = M.sin(rot), k = M.cos(rot);
        e += a * x + c * y;
        f += b * x + d * y;
        float a0 = (a * k + c * s) * kx, b0 = (b * k + d * s) * kx, c0 = (c * k - a * s) * ky, d0 = (d * k - b * s) * ky;
        a = a0;
        b = b0;
        c = c0;
        d = d0;
    }

    void at(float x, float y, float rot) {
        at(x, y, rot, 1, 1);
    }

    float sx(float x, float y) {
        return ox + a * x + c * y + e;
    }

    float sy(float x, float y) {
        return oy - (b * x + d * y + f);
    }

    private void room(int part, int v, int i) {
        int s = (int) Limb.AT[part][0];
        if (s != sheet || nv + v > VERTS || ni + i > IDX) end();
        sheet = s;
    }

    private static int code(float cos, float sin, boolean mirror, float shade) {
        int t = (int) (M.clamp(shade, 0, 1) * 127) + (mirror ? 128 : 0);
        return 0xFF000000 | (int) ((cos * 0.5f + 0.5f) * 255 + 0.5f) << 16 | (int) ((sin * 0.5f + 0.5f) * 255 + 0.5f) << 8 | t;
    }

    private int v(float x, float y, float s, float t, int k) {
        xy[nv * 2] = ox + a * x + c * y + e;
        xy[nv * 2 + 1] = oy - (b * x + d * y + f);
        uv[nv * 2] = s;
        uv[nv * 2 + 1] = t;
        col[nv] = k;
        return nv++;
    }

    private void t(int i, int j, int k) {
        idx[ni++] = (short) i;
        idx[ni++] = (short) j;
        idx[ni++] = (short) k;
    }

    private int code(float shade) {
        float h = M.hypot(c, d) + 1e-5f;
        return code(d / h, -c / h, a * d - b * c < 0, shade);
    }

    /** 就地放一件 */
    void put(int part) {
        put(part, 1);
    }

    /** shade：离得远的、背着光的压暗 */
    void put(int part, float shade) {
        room(part, 4, 6);
        float[] p = Limb.AT[part];
        float k = 1 / p[7], l = -p[5] * k, t = p[6] * k, r = l + p[3] * k, w = t - p[4] * k;
        int q = code(shade), i = v(l, t, p[1], p[2], q), j = v(r, t, p[1] + p[3], p[2], q), m = v(l, w, p[1], p[2] + p[4], q), n = v(r, w, p[1] + p[3], p[2] + p[4], q);
        t(i, j, m);
        t(m, j, n);
    }

    /** 从 (x0,y0) 指向 (x1,y1) 的一截肢体：零件是从原点往下长的 */
    void bone(int part, float x0, float y0, float x1, float y1, float k, float shade) {
        push();
        at(x0, y0, (float) Math.atan2(x1 - x0, y0 - y1), k, k);
        put(part, shade);
        pop();
    }

    // ---------------------------------------------------------------- 软的：布、尾巴、触角

    private final float[] line = new float[33 * 2];

    /**
     * 一条破布，从 (x,y) 挂下来：dir 是垂的方向（0 朝下，正的往右飘），越往下越跟着风摆。
     * long_ 是相对原样的长短，wide 是宽窄
     */
    void rag(float x, float y, float dir, float long_, float wide, float time, float wave, float bend, float shade) {
        int n = 11;
        float step = 5f / (n - 1) * long_, px = x, py = y;
        for (int i = 0; i < n; i++) {
            line[i * 2] = px;
            line[i * 2 + 1] = py;
            float w = i / (n - 1f), an = dir + bend * w + wave * (0.25f + w) * M.sin(time - w * 4.2f) + wave * 0.35f * w * M.sin(time * 2.3f - w * 8);
            px += M.sin(an) * step;
            py -= M.cos(an) * step;
        }
        strip(Limb.RAG, line, n, wide, false, shade);
    }

    /** 零件顺着一条线铺：竖着雕的（往下长）从上到下，横着雕的（lying）从左到右 */
    void strip(int part, float[] p, int n, float wide, boolean lying, float shade) {
        room(part, n * 2, (n - 1) * 6);
        float[] q = Limb.AT[part];
        float k = 1 / q[7], h = M.hypot(c, d) + 1e-5f, base = (float) Math.atan2(-c / h, d / h);
        int first = nv;
        for (int i = 0; i < n; i++) {
            int i0 = Math.max(0, i - 1) * 2, i1 = Math.min(n - 1, i + 1) * 2;
            float tx = p[i1] - p[i0], ty = p[i1 + 1] - p[i0 + 1], l = M.hypot(tx, ty) + 1e-5f, w = i / (n - 1f);
            tx /= l;
            ty /= l;
            float th = base + (lying ? (float) Math.atan2(ty, tx) : (float) Math.atan2(tx, -ty));
            int z = code(M.cos(th + M.TAU), M.sin(th + M.TAU), false, shade);
            float nx = -ty, ny = tx; // 左手边
            if (lying) {
                float up = q[6] * k * wide, down = (q[4] - q[6]) * k * wide, s = q[1] + q[3] * w;
                v(p[i * 2] + nx * up, p[i * 2 + 1] + ny * up, s, q[2], z);
                v(p[i * 2] - nx * down, p[i * 2 + 1] - ny * down, s, q[2] + q[4], z);
            } else {
                float r = q[5] * k * wide, o = (q[3] - q[5]) * k * wide, s = q[2] + q[4] * w; // 朝下走的时候，右边是画的左缘
                v(p[i * 2] - nx * r, p[i * 2 + 1] - ny * r, q[1], s, z);
                v(p[i * 2] + nx * o, p[i * 2 + 1] + ny * o, q[1] + q[3], s, z);
            }
        }
        for (int i = 0; i + 1 < n; i++) {
            int o = first + i * 2;
            t(o, o + 1, o + 2);
            t(o + 2, o + 1, o + 3);
        }
    }

    // ---------------------------------------------------------------- 翅膀

    interface Warp {
        /** p：x、y 改成弯过以后的位置，第三格给明暗 */
        void bend(float[] p);
    }

    private final float[] at = new float[3];

    void grid(int part, int nx, int ny, boolean mirror, Warp w) {
        room(part, nx * ny, (nx - 1) * (ny - 1) * 6);
        float[] p = Limb.AT[part];
        float k = 1 / p[7], h = M.hypot(c, d) + 1e-5f;
        int first = nv;
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            float s = i / (nx - 1f), t = j / (ny - 1f);
            at[0] = (s * p[3] - p[5]) * k;
            at[1] = (p[6] - t * p[4]) * k;
            at[2] = 1;
            w.bend(at);
            v(at[0], at[1], p[1] + s * p[3], p[2] + t * p[4], code(d / h, -c / h, mirror, at[2]));
        }
        for (int j = 0; j + 1 < ny; j++) for (int i = 0; i + 1 < nx; i++) {
            int q = first + j * nx + i;
            t(q, q + 1, q + nx);
            t(q + nx, q + 1, q + nx + 1);
        }
    }

    // ---------------------------------------------------------------- 两节胳膊

    float ex, ey;

    /** 肩在 (x0,y0)，手要够到 (x1,y1)，两节长 l0、l1；side 是肘往哪边拐。结果在 ex、ey（肘）和 hx、hy（手） */
    void reach(float x0, float y0, float x1, float y1, float l0, float l1, float side) {
        float dx = x1 - x0, dy = y1 - y0, r = M.clamp(M.hypot(dx, dy), Math.abs(l0 - l1) + 0.02f, l0 + l1 - 0.01f), q = M.hypot(dx, dy) + 1e-5f;
        dx /= q;
        dy /= q;
        float m = (r * r + l0 * l0 - l1 * l1) / (2 * r), n = (float) Math.sqrt(Math.max(0, l0 * l0 - m * m)) * side;
        ex = x0 + dx * m - dy * n;
        ey = y0 + dy * m + dx * n;
        hx = x0 + dx * r;
        hy = y0 + dy * r;
    }

    float hx, hy;
}
