package io.github.capsopasme.decay.game;

/** 广袖：上沿贴着手臂，下沿是几个垂着的质点，挥臂和下坠时慢半拍地飘起来 */
final class Sleeve {
    private static final int N = 5;
    private static final float[] DROP = {5, 14, 26, 32, 18};

    final Verlet v = new Verlet(N);
    private final float[] top = new float[N * 3];
    private final float[] xy = new float[N * 4], uv = new float[N * 4];
    private final int[] colors = new int[N * 4];
    private final short[] idx = new short[(N - 1) * 6];
    private final int shoulder;
    private boolean placed;

    Sleeve(int shoulder) {
        this.shoulder = shoulder;
        for (int i = 0; i + 1 < N; i++) {
            v.link(i, i + 1, 16, 0.4f, true);
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
        for (int i = 0; i < N; i++) { // 袖褶顺着垂下去的方向：u 从手臂到袖摆，v 从肩到腕
            Mantle.swatch(0.50f, 0.36f + 0.24f * i / (N - 1f), uv, i * 4);
            Mantle.swatch(0.97f, 0.36f + 0.24f * i / (N - 1f), uv, i * 4 + 2);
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

    /** 转身时近侧、远侧对调：两只袖子互换质点再镜像 */
    static void flip(Sleeve a, Sleeve b) {
        for (int i = 0; i < N * 3; i++) {
            float p = a.v.p[i], q = a.v.q[i];
            a.v.p[i] = b.v.p[i];
            a.v.q[i] = b.v.q[i];
            b.v.p[i] = p;
            b.v.q[i] = q;
        }
        a.v.flip();
        b.v.flip();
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

    void draw(Gfx g, View view, Assets as, Soul soul, float stir, int tint) {
        for (int i = 0; i < N; i++) {
            float z = top[i * 3 + 2];
            xy[i * 4] = view.sx(top[i * 3], z);
            xy[i * 4 + 1] = view.sy(top[i * 3 + 1], z);
            xy[i * 4 + 2] = view.sx(v.p[i * 3], v.p[i * 3 + 2]);
            xy[i * 4 + 3] = view.sy(v.p[i * 3 + 1], v.p[i * 3 + 2]);
            colors[i * 2] = colors[i * 2 + 1] = tint;
        }
        int e = (N - 1) * 4, m = N / 2 * 4;
        soul.axes(xy[m] - xy[m + 2], xy[m + 1] - xy[m + 3], xy[e] - xy[0], xy[e + 1] - xy[1]);
        soul.paint(g, as.noise, as.cape, view.clock * (0.6f + 1.6f * stir), 0.6f * stir, xy, uv, colors, N * 2, idx, idx.length);
    }
}
