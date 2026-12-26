package io.github.capsopasme.decay.game;

/**
 * 一大张顶点上色的三角网：青绿山水、灯笼、纸鸢全由它画，不用贴图，颜色随季节换。
 * 坐标是画面坐标（y 向下）；{@link #at} 给出一个局部坐标系，画完 {@link #home} 回来。攒够一批才落到画面上。
 */
final class Mesh {
    private static final int VERTS = 9000, IDX = 30000;

    private final float[] xy = new float[VERTS * 2];
    private final int[] col = new int[VERTS];
    private final short[] idx = new short[IDX];
    private int nv, ni;
    private Gfx g;
    private boolean add;

    /** 局部坐标系：x' = a x + c y + e，y' = b x + d y + f */
    private float a = 1, b, c, d = 1, e, f;
    private final float[] stack = new float[6 * 8];
    private int top;
    /** 整体的透明度、往某个颜色偏多少（受击闪白、隔着雾） */
    float fade = 1, tint;
    int tintTo = -1;
    /** 不为 0 时只画剪影：一律用这个颜色，每一笔都胖出 grow，光晕、细线、小零碎都跳过。先这样画一遍再画本体，就是描边 */
    int flat;
    float grow;

    Mesh begin(Gfx g) {
        this.g = g;
        nv = ni = 0;
        top = 0;
        fade = 1;
        tint = 0;
        flat = 0;
        add = false;
        home();
        return this;
    }

    /** 之后画的加色叠上去（发光） */
    void additive(boolean on) {
        if (on == add) return;
        end();
        add = on;
    }

    void end() {
        if (ni > 0) g.tris(null, xy, null, col, nv, idx, ni, 0, add);
        nv = ni = 0;
    }

    private void room(int v, int i) {
        if (nv + v > VERTS || ni + i > IDX) end();
    }

    // ---------------------------------------------------------------- 局部坐标系

    void home() {
        a = d = 1;
        b = c = e = f = 0;
    }

    /** 搬到 (x,y)，转 rot（弧度，顺时针），横竖缩放 */
    void at(float x, float y, float rot, float kx, float ky) {
        float s = M.sin(rot), k = M.cos(rot), e0 = a * x + c * y + e, f0 = b * x + d * y + f;
        float a0 = (a * k + c * s) * kx, b0 = (b * k + d * s) * kx, c0 = (-a * s + c * k) * ky, d0 = (-b * s + d * k) * ky;
        a = a0;
        b = b0;
        c = c0;
        d = d0;
        e = e0;
        f = f0;
    }

    void at(float x, float y) {
        float e0 = a * x + c * y + e;
        f = b * x + d * y + f;
        e = e0;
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

    // ---------------------------------------------------------------- 基本形

    int v(float x, float y, int color) {
        xy[nv * 2] = a * x + c * y + e;
        xy[nv * 2 + 1] = b * x + d * y + f;
        if (flat != 0) color = color >>> 24 > 150 ? flat : 0;
        else if (tint > 0) color = M.mix(color, tintTo & 0xFFFFFF | color & 0xFF000000, tint);
        col[nv] = fade < 1 ? M.alpha(color, fade) : color;
        return nv++;
    }

    void t(int i, int j, int k) {
        idx[ni++] = (short) i;
        idx[ni++] = (short) j;
        idx[ni++] = (short) k;
    }

    void tri(float x0, float y0, float x1, float y1, float x2, float y2, int color) {
        if (flat != 0) {
            float mx = (x0 + x1 + x2) / 3, my = (y0 + y1 + y2) / 3, k = 1 + 2 * grow / (M.hypot(x0 - mx, y0 - my) + 1);
            x0 = mx + (x0 - mx) * k;
            y0 = my + (y0 - my) * k;
            x1 = mx + (x1 - mx) * k;
            y1 = my + (y1 - my) * k;
            x2 = mx + (x2 - mx) * k;
            y2 = my + (y2 - my) * k;
        }
        room(3, 3);
        t(v(x0, y0, color), v(x1, y1, color), v(x2, y2, color));
    }

    /** 四个角依次绕一圈 */
    void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int c0, int c1, int c2, int c3) {
        if (flat != 0 && grow > 0) { // 顺着两组对边各往外推一截
            float ux = x1 - x0 + x2 - x3, uy = y1 - y0 + y2 - y3, wx = x3 - x0 + x2 - x1, wy = y3 - y0 + y2 - y1;
            float ul = grow / (M.hypot(ux, uy) + 0.01f), wl = grow / (M.hypot(wx, wy) + 0.01f);
            ux *= ul;
            uy *= ul;
            wx *= wl;
            wy *= wl;
            x0 -= ux + wx;
            y0 -= uy + wy;
            x1 += ux - wx;
            y1 += uy - wy;
            x2 += ux + wx;
            y2 += uy + wy;
            x3 += wx - ux;
            y3 += wy - uy;
        }
        room(4, 6);
        int i = v(x0, y0, c0), j = v(x1, y1, c1), k = v(x2, y2, c2), l = v(x3, y3, c3);
        t(i, j, k);
        t(i, k, l);
    }

    void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
        quad(x0, y0, x1, y1, x2, y2, x3, y3, color, color, color, color);
    }

    void rect(float l, float t, float r, float b, int above, int below) {
        quad(l, t, r, t, r, b, l, b, above, above, below, below);
    }

    void rect(float l, float t, float r, float b, int color) {
        rect(l, t, r, b, color, color);
    }

    void disc(float x, float y, float r, int color) {
        oval(x, y, r, r, color, color);
    }

    /** 椭圆，上下两色 */
    void oval(float x, float y, float rx, float ry, int above, int below) {
        if (flat != 0) {
            if (Math.max(rx, ry) < 7) return;
            rx += grow;
            ry += grow;
        }
        int n = rx > 60 ? 40 : rx > 22 ? 26 : rx > 7 ? 16 : 10;
        room(n + 1, n * 3);
        int m = v(x, y, M.mix(above, below, 0.5f)), first = nv;
        for (int i = 0; i < n; i++) {
            float t = i * M.TAU / n, s = M.sin(t);
            v(x + M.cos(t) * rx, y + s * ry, M.mix(above, below, 0.5f + 0.5f * s));
        }
        for (int i = 0; i < n; i++) t(m, first + i, first + (i + 1) % n);
    }

    /** 中间实、边上化开的一团 */
    void haze(float x, float y, float rx, float ry, int color) {
        if (flat != 0) return;
        int n = 28;
        room(n + 1, n * 3);
        int m = v(x, y, color), first = nv, out = color & 0xFFFFFF;
        for (int i = 0; i < n; i++) v(x + M.cos(i * M.TAU / n) * rx, y + M.sin(i * M.TAU / n) * ry, out);
        for (int i = 0; i < n; i++) t(m, first + i, first + (i + 1) % n);
    }

    /** 圆环上的一段；两端可以收尖 */
    void arc(float x, float y, float r, float wide, float from, float to, boolean sharp, int color) {
        if (flat != 0) {
            if (wide < 3.5f || r < 9) return;
            wide += grow * 2;
        }
        int n = Math.max(4, (int) (Math.abs(to - from) * (r > 60 ? 7 : 5)));
        room((n + 1) * 2, n * 6);
        int first = nv;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, t = M.lerp(from, to, u), w = sharp ? wide * M.sin(M.PI * M.clamp(u, 0.01f, 0.99f)) : wide, cs = M.cos(t), sn = M.sin(t);
            v(x + cs * (r - w / 2), y + sn * (r - w / 2), color);
            v(x + cs * (r + w / 2), y + sn * (r + w / 2), color);
        }
        for (int i = 0; i < n; i++) {
            int o = first + i * 2;
            t(o, o + 1, o + 2);
            t(o + 2, o + 1, o + 3);
        }
    }

    /** 粗细两端不同的一笔 */
    void line(float x0, float y0, float x1, float y1, float w0, float w1, int c0, int c1) {
        if (flat != 0 && w0 < 3.5f && w1 < 3.5f) return;
        float dx = x1 - x0, dy = y1 - y0, l = M.hypot(dx, dy) + 1e-4f, nx = -dy / l / 2, ny = dx / l / 2;
        quad(x0 + nx * w0, y0 + ny * w0, x1 + nx * w1, y1 + ny * w1, x1 - nx * w1, y1 - ny * w1, x0 - nx * w0, y0 - ny * w0, c0, c1, c1, c0);
    }

    void line(float x0, float y0, float x1, float y1, float w, int color) {
        line(x0, y0, x1, y1, w, w, color, color);
    }

    /** 圆头的一笔 */
    void rod(float x0, float y0, float x1, float y1, float w0, float w1, int color) {
        line(x0, y0, x1, y1, w0, w1, color, color);
        if (w0 > 2) disc(x0, y0, w0 / 2, color);
        if (w1 > 2) disc(x1, y1, w1 / 2, color);
    }

    /** 一弯（二次曲线），粗细从 w0 到 w1 */
    void bend(float x0, float y0, float cx, float cy, float x1, float y1, float w0, float w1, int color) {
        if (flat != 0) {
            if (w0 < 3.5f && w1 < 3.5f) return;
            w0 += grow * 2;
            w1 += grow * 2;
        }
        int n = 10;
        room((n + 1) * 2, n * 6);
        int first = nv;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, k = 1 - u;
            float x = k * k * x0 + 2 * k * u * cx + u * u * x1, y = k * k * y0 + 2 * k * u * cy + u * u * y1;
            float tx = k * (cx - x0) + u * (x1 - cx), ty = k * (cy - y0) + u * (y1 - cy), l = M.hypot(tx, ty) + 1e-4f, w = M.lerp(w0, w1, u) / 2;
            v(x - ty / l * w, y + tx / l * w, color);
            v(x + ty / l * w, y - tx / l * w, color);
        }
        for (int i = 0; i < n; i++) {
            int o = first + i * 2;
            t(o, o + 1, o + 2);
            t(o + 2, o + 1, o + 3);
        }
    }

    /**
     * 过这些点的一个圆润的闭合形，从中心铺开（形状要能从中心看见每一处边）。
     * p 是 x0,y0,x1,y1…；颜色按高低从 above 到 below。
     */
    void shape(float[] p, int above, int below) {
        shape(p, 4, above, below);
    }

    /** cut 是每段切几下：1 就是有棱有角的多边形 */
    void shape(float[] p, int cut, int above, int below) {
        int n = p.length / 2, total = n * cut;
        float mx = 0, my = 0, lo = 1e9f, hi = -1e9f;
        for (int i = 0; i < n; i++) {
            mx += p[i * 2];
            my += p[i * 2 + 1];
            lo = Math.min(lo, p[i * 2 + 1]);
            hi = Math.max(hi, p[i * 2 + 1]);
        }
        mx /= n;
        my /= n;
        room(total + 1, total * 3);
        int m = v(mx, my, M.mix(above, below, (my - lo) / (hi - lo + 1e-3f))), first = nv;
        for (int i = 0; i < n; i++) {
            int i0 = (i + n - 1) % n * 2, i1 = i * 2, i2 = (i + 1) % n * 2, i3 = (i + 2) % n * 2;
            for (int k = 0; k < cut; k++) {
                float u = k / (float) cut, u2 = u * u, u3 = u2 * u;
                float w0 = -0.5f * u3 + u2 - 0.5f * u, w1 = 1.5f * u3 - 2.5f * u2 + 1, w2 = -1.5f * u3 + 2 * u2 + 0.5f * u, w3 = 0.5f * u3 - 0.5f * u2;
                float x = p[i0] * w0 + p[i1] * w1 + p[i2] * w2 + p[i3] * w3, y = p[i0 + 1] * w0 + p[i1 + 1] * w1 + p[i2 + 1] * w2 + p[i3 + 1] * w3;
                if (flat != 0) {
                    float out = grow / (M.hypot(x - mx, y - my) + 0.01f);
                    x += (x - mx) * out;
                    y += (y - my) * out;
                }
                v(x, y, M.mix(above, below, (y - lo) / (hi - lo + 1e-3f)));
            }
        }
        for (int i = 0; i < total; i++) t(m, first + i, first + (i + 1) % total);
    }

    // ---------------------------------------------------------------- 长条：先 strip，再一对一对给上下两点

    private int pairs;

    void strip() {
        pairs = 0;
    }

    void pair(float x0, float y0, int c0, float x1, float y1, int c1) {
        if (nv + 2 > VERTS || ni + 6 > IDX) { // 半路满了：收一批，把上一对抄过来接着画
            int o = nv - 2;
            float ax = xy[o * 2], ay = xy[o * 2 + 1], bx = xy[o * 2 + 2], by = xy[o * 2 + 3];
            int ca = col[o], cb = col[o + 1];
            end();
            if (pairs > 0) {
                xy[0] = ax;
                xy[1] = ay;
                xy[2] = bx;
                xy[3] = by;
                col[0] = ca;
                col[1] = cb;
                nv = 2;
            }
        }
        int i = v(x0, y0, c0), j = v(x1, y1, c1);
        if (pairs++ > 0) {
            t(i - 2, i - 1, i);
            t(i, i - 1, j);
        }
    }
}
