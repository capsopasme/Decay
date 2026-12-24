package io.github.capsopasme.decay.game;

/** 攒一批同贴图的小片（柔边细条、墨团）一次画完：草叶、墨点、烟尘动辄上百，不能一片一次绘制 */
final class Batch {
    private static final int QUADS = 360;

    private final float[] xy = new float[QUADS * 8], uv = new float[QUADS * 8];
    private final int[] col = new int[QUADS * 4];
    private final short[] idx = new short[QUADS * 6];
    private Tex tex;
    private Gfx g;
    private boolean add;
    private int n;

    Batch() {
        for (int i = 0; i < QUADS; i++) {
            int a = i * 4;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
    }

    Batch begin(Gfx g, Tex tex, boolean add) {
        this.g = g;
        this.tex = tex;
        this.add = add;
        n = 0;
        return this;
    }

    private void corner(int k, float x, float y, float u, float v, int color) {
        int o = n * 4 + k;
        xy[o * 2] = x;
        xy[o * 2 + 1] = y;
        uv[o * 2] = u;
        uv[o * 2 + 1] = v;
        col[o] = color;
    }

    private void next() {
        if (++n == QUADS) end();
    }

    /** 从 (x0,y0) 到 (x1,y1) 的一截，两端半宽和颜色可以不同 */
    void line(float x0, float y0, float x1, float y1, float w0, float w1, int c0, int c1) {
        float dx = x1 - x0, dy = y1 - y0, d = M.hypot(dx, dy) + 1e-3f;
        float nx = -dy / d, ny = dx / d, u1 = tex.w - 1, v1 = tex.h - 0.5f;
        corner(0, x0 + nx * w0, y0 + ny * w0, 1, 0.5f, c0);
        corner(1, x0 - nx * w0, y0 - ny * w0, 1, v1, c0);
        corner(2, x1 + nx * w1, y1 + ny * w1, u1, 0.5f, c1);
        corner(3, x1 - nx * w1, y1 - ny * w1, u1, v1, c1);
        next();
    }

    /** 整张贴图转个角度摆上去 */
    void sprite(float x, float y, float rx, float ry, float rot, int color) {
        float c = M.cos(rot), s = M.sin(rot);
        corner(0, x - rx * c + ry * s, y - rx * s - ry * c, 0.5f, 0.5f, color);
        corner(1, x - rx * c - ry * s, y - rx * s + ry * c, 0.5f, tex.h - 0.5f, color);
        corner(2, x + rx * c + ry * s, y + rx * s - ry * c, tex.w - 0.5f, 0.5f, color);
        corner(3, x + rx * c - ry * s, y + rx * s + ry * c, tex.w - 0.5f, tex.h - 0.5f, color);
        next();
    }

    void end() {
        if (n > 0) g.tris(tex, xy, uv, col, n * 4, idx, n * 6, 0, add);
        n = 0;
    }
}
