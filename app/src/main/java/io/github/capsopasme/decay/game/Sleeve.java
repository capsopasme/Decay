package io.github.capsopasme.decay.game;

/** 广袖：上沿贴着手臂，下沿是几个垂着的质点，挥臂和下坠时慢半拍地飘起来 */
final class Sleeve {
    private static final int N = 5;
    private static final float[] DROP = {6, 16, 29, 35, 20};

    final Verlet v = new Verlet(N);
    private final float[] top = new float[N * 3];
    private final float[] xy = new float[N * 4], uv = new float[N * 4];
    private final int[] colors = new int[N * 4];
    private final short[] idx = new short[(N - 1) * 6];
    private final Tex tex;
    private final int shoulder;
    private boolean placed;

    Sleeve(Tex tex, int shoulder) {
        this.tex = tex;
        this.shoulder = shoulder;
        for (int i = 0; i + 1 < N; i++) {
            v.link(i, i + 1, 16, 0.4f, true);
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
        for (int i = 0; i < N; i++) {
            float u = 1 + i / (N - 1f) * (tex.w - 2);
            uv[i * 4] = u;
            uv[i * 4 + 1] = 2;
            uv[i * 4 + 2] = u;
            uv[i * 4 + 3] = tex.h - 2;
        }
    }

    private void aim(Rig rig) {
        for (int i = 0; i < N; i++) {
            float t = i / (N - 1f);
            int a = t < 0.34f ? shoulder : shoulder + 1;
            float k = t < 0.34f ? M.lerp(0.25f, 1, t / 0.34f) : (t - 0.34f) / 0.66f;
            top[i * 3] = M.lerp(rig.x(a), rig.x(a + 1), k);
            top[i * 3 + 1] = M.lerp(rig.y(a), rig.y(a + 1), k) + 3;
            top[i * 3 + 2] = M.lerp(rig.z(a), rig.z(a + 1), k);
        }
    }

    void reset(Rig rig) {
        aim(rig);
        for (int i = 0; i < N; i++) v.place(i, top[i * 3], top[i * 3 + 1] - DROP[i], top[i * 3 + 2]);
        placed = true;
    }

    void step(Rig rig, float airX, float airY, float time) {
        if (!placed) reset(rig);
        aim(rig);
        float[] p = v.p;
        for (int i = 0; i < N; i++) {
            v.integrate(i, airX * 0.55f, airY * 0.6f + 90 * M.sin(i * 1.3f - time * 9), 0, 4, -520);
            int o = i * 3;
            p[o] += (top[o] - p[o]) * 0.05f;
            p[o + 1] += (top[o + 1] - DROP[i] - p[o + 1]) * 0.04f;
            p[o + 2] += (top[o + 2] - p[o + 2]) * 0.3f;
            float dx = p[o] - top[o], dy = p[o + 1] - top[o + 1];
            float d = M.hypot(dx, dy), max = DROP[i] * 1.15f + 3;
            if (d > max) {
                p[o] = top[o] + dx / d * max;
                p[o + 1] = top[o + 1] + dy / d * max;
            }
        }
        v.solve(2);
    }

    void draw(Gfx g, View view, Tex noise, float[] ink, int tint) {
        for (int i = 0; i < N; i++) {
            float z = top[i * 3 + 2];
            xy[i * 4] = view.sx(top[i * 3], z);
            xy[i * 4 + 1] = view.sy(top[i * 3 + 1], z);
            xy[i * 4 + 2] = view.sx(v.p[i * 3], v.p[i * 3 + 2]);
            xy[i * 4 + 3] = view.sy(v.p[i * 3 + 1], v.p[i * 3 + 2]);
            colors[i * 2] = colors[i * 2 + 1] = tint;
        }
        ink[0] = tex.w;
        ink[1] = tex.h;
        ink[6] *= 0.7f;
        ink[8] = -6; // 袖子的上沿吃光
        g.shaded(Shaders.INK, ink, noise, tex, xy, uv, colors, N * 2, idx, idx.length, false);
    }
}
