package io.github.capsopasme.decay.game;

/** 一笔：依次给中心点、半宽和墨色，画成带枯笔纹理的条带。先给的是起笔，后给的是飞白收笔。 */
final class Brush {
    private static final int MAX = 48;

    private final float[] px = new float[MAX], py = new float[MAX], hw = new float[MAX];
    private final int[] pc = new int[MAX];
    private final float[] xy = new float[MAX * 4], uv = new float[MAX * 4];
    private final int[] colors = new int[MAX * 4];
    private final short[] idx = new short[(MAX - 1) * 6];
    private int n;

    Brush() {
        for (int i = 0; i + 1 < MAX; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
    }

    Brush begin() {
        n = 0;
        return this;
    }

    void add(float x, float y, float halfWidth, int color) {
        if (n >= MAX) return;
        px[n] = x;
        py[n] = y;
        hw[n] = halfWidth;
        pc[n] = color;
        n++;
    }

    void draw(Gfx g, Tex tex, boolean additive) {
        if (n < 2) return;
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            float tx = px[b] - px[a], ty = py[b] - py[a];
            float d = M.hypot(tx, ty) + 1e-3f;
            float nx = -ty / d * hw[i], ny = tx / d * hw[i];
            xy[i * 4] = px[i] + nx;
            xy[i * 4 + 1] = py[i] + ny;
            xy[i * 4 + 2] = px[i] - nx;
            xy[i * 4 + 3] = py[i] - ny;
            float u = 1 + i / (n - 1f) * (tex.w - 2);
            uv[i * 4] = u;
            uv[i * 4 + 1] = 1;
            uv[i * 4 + 2] = u;
            uv[i * 4 + 3] = tex.h - 1;
            colors[i * 2] = colors[i * 2 + 1] = pc[i];
        }
        g.tris(tex, xy, uv, colors, n * 2, idx, (n - 1) * 6, 0, additive);
    }
}
