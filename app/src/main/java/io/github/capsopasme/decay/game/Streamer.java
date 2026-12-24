package io.github.capsopasme.decay.game;

/** 单链飘带：发丝、领口和腰间的绦带 */
final class Streamer {
    static final int N = 12;

    final Verlet v = new Verlet(N);
    private final float seg, width, phase;
    private final Brush brush = new Brush();
    private final int color;

    Streamer(float length, float width, float phase, int color) {
        this.width = width;
        this.phase = phase;
        this.color = color;
        seg = length / (N - 1);
        for (int i = 0; i + 1 < N; i++) {
            v.link(i, i + 1, seg, 1, false);
            if (i + 2 < N) v.link(i, i + 2, seg * 2, 0.06f, false);
        }
    }

    void reset(float x, float y) {
        for (int i = 0; i < N; i++) v.place(i, x - seg * i, y - i, 0);
    }

    /** stir 同大氅：平息时只是顺风拖着，激荡时才翻飞 */
    void step(float x, float y, float z, float airX, float airY, float stir) {
        clock += Verlet.H * M.lerp(2.6f, 9, stir);
        v.pin(0, x, y, z);
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f), w = M.sin(i * M.lerp(0.42f, 0.8f, stir) - clock + phase);
            v.integrate(i, airX, airY + (30 + 150 * t) * M.lerp(0.45f, 1.25f, stir) * w, 20 * M.sin(i * 0.4f - clock * 0.5f + phase), 5.5f, -240);
        }
        v.solve(2);
    }

    private float clock;

    /** 一条绸：深色的底，朝光那一侧压一道亮边 */
    void draw(Gfx g, View view, Tex soft) {
        float[] p = v.p;
        for (int layer = 0; layer < 2; layer++) {
            brush.begin();
            for (int i = 0; i < N; i++) {
                int a = Math.max(0, i - 1) * 3, b = Math.min(N - 1, i + 1) * 3;
                float tx = p[b] - p[a], ty = p[b + 1] - p[a + 1], d = M.hypot(tx, ty) + 1e-4f, t = i / (N - 1f);
                float w = width * (0.45f + 0.55f * M.sin(M.PI * (0.2f + 0.8f * t))) * (1 - 0.35f * t * t);
                float off = layer == 0 ? 0 : 0.42f * w * (tx < 0 ? -1 : 1);
                brush.add(view.sx(p[i * 3], p[i * 3 + 2]) + ty / d * off, view.sy(p[i * 3 + 1], p[i * 3 + 2]) + tx / d * off,
                        layer == 0 ? w * 1.25f : w * 0.38f, M.alpha(layer == 0 ? M.mix(0xFF0E0918, color, 0.26f) : color, layer == 0 ? 1 : 0.8f * (1 - 0.6f * t)));
            }
            brush.draw(g, soft, false);
        }
    }
}
