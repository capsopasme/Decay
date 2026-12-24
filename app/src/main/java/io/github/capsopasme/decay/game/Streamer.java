package io.github.capsopasme.decay.game;

/** 单链飘带：发丝、领口和腰间的绦带 */
final class Streamer {
    static final int N = 12;

    final Verlet v = new Verlet(N);
    private final float seg, width, phase;
    private final Tex tex;
    private final float[] xy = new float[N * 4], uv = new float[N * 4];
    private final int[] colors = new int[N * 4];
    private final short[] idx = new short[(N - 1) * 6];
    private final int color;

    Streamer(Tex tex, float length, float width, float phase, int color) {
        this.tex = tex;
        this.width = width;
        this.phase = phase;
        this.color = color;
        seg = length / (N - 1);
        for (int i = 0; i + 1 < N; i++) {
            v.link(i, i + 1, seg, 1, false);
            if (i + 2 < N) v.link(i, i + 2, seg * 2, 0.06f, false);
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
        for (int i = 0; i < N; i++) {
            float u = i / (N - 1f) * (tex.w - 1);
            uv[i * 4] = u;
            uv[i * 4 + 1] = 0;
            uv[i * 4 + 2] = u;
            uv[i * 4 + 3] = tex.h - 1;
        }
    }

    void reset(float x, float y) {
        for (int i = 0; i < N; i++) v.place(i, x - seg * i, y - i, 0);
    }

    void step(float x, float y, float z, float airX, float airY, float time) {
        v.pin(0, x, y, z);
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f);
            float w = M.sin(i * 0.8f - time * 10 + phase);
            v.integrate(i, airX, airY + (60 + 190 * t) * w, 30 * M.sin(i * 0.5f - time * 4 + phase), 5.5f, -240);
        }
        v.solve(2);
    }

    private final float[] gas = new float[7]; // 末位 puff=0：飘带保持细丝
    /** 0..1，腾空时飘带收淡，让水墨的身形露出来 */
    float thin;

    void draw(Gfx g, View view, Tex noise) {
        float[] p = v.p;
        for (int i = 0; i < N; i++) {
            int a = Math.max(0, i - 1), b = Math.min(N - 1, i + 1);
            float x = view.sx(p[i * 3], p[i * 3 + 2]), y = view.sy(p[i * 3 + 1], p[i * 3 + 2]);
            float tx = p[b * 3] - p[a * 3], ty = -(p[b * 3 + 1] - p[a * 3 + 1]);
            float d = M.hypot(tx, ty) + 1e-4f;
            float t = i / (N - 1f);
            float w = width * (0.35f + 0.65f * M.sin(M.PI * (0.15f + 0.85f * t))) * (0.8f + 0.2f * M.sin(i * 1.1f - view.time * 6 + phase));
            float nx = -ty / d * w * 1.6f, ny = tx / d * w * 1.6f; // 贴图带了一圈气晕
            xy[i * 4] = x + nx;
            xy[i * 4 + 1] = y + ny;
            xy[i * 4 + 2] = x - nx;
            xy[i * 4 + 3] = y - ny;
            colors[i * 2] = colors[i * 2 + 1] = color;
        }
        gas[0] = tex.w;
        gas[1] = tex.h;
        gas[2] = view.time % 64;
        gas[3] = phase;
        gas[4] = 0.95f - 0.4f * thin;
        gas[5] = 0.8f;
        g.shaded(Shaders.GAS, gas, noise, tex, xy, uv, colors, N * 2, idx, idx.length, false);
    }
}
