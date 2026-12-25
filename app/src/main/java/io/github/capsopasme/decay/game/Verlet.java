package io.github.capsopasme.decay.game;

/** 位置 Verlet 质点系：披风、下摆、飘带共用。固定步长。 */
class Verlet {
    static final float H = 1f / 120;

    final int n;
    final float[] p, q;
    final boolean[] pinned;
    private int[] ca = new int[64], cb = new int[64];
    private int[] ca3 = new int[64], cb3 = new int[64];
    private float[] rest = new float[64], restSq = new float[64], stiff = new float[64];
    private boolean[] ropeOnly = new boolean[64];
    int links;

    Verlet(int n) {
        this.n = n;
        p = new float[n * 3];
        q = new float[n * 3];
        pinned = new boolean[n];
    }

    /** rope 为真时只限制最大距离（可以皱起来） */
    void link(int a, int b, float len, float k, boolean rope) {
        if (links == ca.length) {
            int m = links * 2;
            ca = java.util.Arrays.copyOf(ca, m);
            cb = java.util.Arrays.copyOf(cb, m);
            ca3 = java.util.Arrays.copyOf(ca3, m);
            cb3 = java.util.Arrays.copyOf(cb3, m);
            rest = java.util.Arrays.copyOf(rest, m);
            restSq = java.util.Arrays.copyOf(restSq, m);
            stiff = java.util.Arrays.copyOf(stiff, m);
            ropeOnly = java.util.Arrays.copyOf(ropeOnly, m);
        }
        ca[links] = a;
        cb[links] = b;
        ca3[links] = a * 3;
        cb3[links] = b * 3;
        rest[links] = len;
        restSq[links] = len * len;
        stiff[links] = k;
        ropeOnly[links] = rope;
        links++;
    }

    void place(int i, float x, float y, float z) {
        p[i * 3] = q[i * 3] = x;
        p[i * 3 + 1] = q[i * 3 + 1] = y;
        p[i * 3 + 2] = q[i * 3 + 2] = z;
    }

    void pin(int i, float x, float y, float z) {
        pinned[i] = true;
        p[i * 3] = x;
        p[i * 3 + 1] = y;
        p[i * 3 + 2] = z;
    }

    /** 空气阻力把质点速度拉向气流速度，再加重力 */
    void integrate(int i, float ax, float ay, float az, float drag, float gravity) {
        if (pinned[i]) {
            return;
        }
        int o = i * 3;
        float vx = p[o] - q[o], vy = p[o + 1] - q[o + 1], vz = p[o + 2] - q[o + 2];
        q[o] = p[o];
        q[o + 1] = p[o + 1];
        q[o + 2] = p[o + 2];
        float k = drag * H * H;
        p[o] += vx * 0.996f + (ax - vx / H) * k;
        p[o + 1] += vy * 0.996f + (ay - vy / H) * k + gravity * H * H;
        p[o + 2] += vz * 0.99f + (az - vz / H) * k - p[o + 2] * 0.002f;
    }

    void solve(int iterations) {
        float[] p = this.p, rest = this.rest, restSq = this.restSq, stiff = this.stiff;
        int[] ca = this.ca, cb = this.cb, ca3 = this.ca3, cb3 = this.cb3;
        boolean[] pinned = this.pinned, ropeOnly = this.ropeOnly;
        int links = this.links;
        for (int it = 0; it < iterations; it++) {
            for (int l = 0; l < links; l++) {
                int a = ca3[l], b = cb3[l];
                float dx = p[b] - p[a], dy = p[b + 1] - p[a + 1], dz = p[b + 2] - p[a + 2];
                float d2 = dx * dx + dy * dy + dz * dz;
                if (d2 < 1e-8f || ropeOnly[l] && d2 <= restSq[l]) continue;
                boolean pa = pinned[ca[l]], pb = pinned[cb[l]];
                if (pa && pb) continue;
                float d = (float) Math.sqrt(d2);
                float c = (d - rest[l]) / d * stiff[l];
                if (!pa && !pb) {
                    c *= 0.5f;
                    p[a] += dx * c;
                    p[a + 1] += dy * c;
                    p[a + 2] += dz * c;
                    p[b] -= dx * c;
                    p[b + 1] -= dy * c;
                    p[b + 2] -= dz * c;
                } else if (!pa) {
                    p[a] += dx * c;
                    p[a + 1] += dy * c;
                    p[a + 2] += dz * c;
                } else {
                    p[b] -= dx * c;
                    p[b + 1] -= dy * c;
                    p[b + 2] -= dz * c;
                }
            }
        }
    }

    /** 左右镜像（转身时用） */
    void flip() {
        for (int i = 0; i < n; i++) {
            p[i * 3] = -p[i * 3];
            q[i * 3] = -q[i * 3];
        }
    }

    /** 整体平移（换位时用） */
    void shift(float dx, float dy) {
        for (int i = 0; i < n; i++) {
            p[i * 3] += dx;
            q[i * 3] += dx;
            p[i * 3 + 1] += dy;
            q[i * 3 + 1] += dy;
        }
    }
}
