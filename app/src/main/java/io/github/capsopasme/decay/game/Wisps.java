package io.github.capsopasme.decay.game;

/**
 * 墨丝：绕身游走的水墨烟线。轨迹记在“相对身体”的坐标里，所以跑起来也保持盘绕的弧度，
 * 跳跃下坠时整体慢半拍地甩开。分前后两层画，从身后绕到身前，就是“护身”的感觉。
 */
final class Wisps {
    private static final int COUNT = 16, N = 22;

    private static final class W {
        final float[] t = new float[N * 3];
        float life, age, angle, omega, rx, ry, rz, hy, width, phase, tilt;
        boolean violet;
    }

    private final W[] list = new W[COUNT];
    private final float[] xy = new float[N * 4];
    private final int[] colors = new int[N * 4];
    private final short[] idx = new short[(N - 1) * 6];
    private final Rng rng = new Rng(77);
    private float record, cx, cy;

    Wisps() {
        for (int i = 0; i < COUNT; i++) list[i] = new W();
        for (int i = 0; i + 1 < N; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
    }

    private void spawn(W w, int i) {
        boolean foot = i % 4 == 0;
        w.age = 0;
        w.life = rng.range(1.2f, 2.6f);
        w.angle = rng.range(0, M.TAU);
        w.omega = rng.range(2.4f, 4.6f) * (i % 2 == 0 ? -1 : 1);
        w.rx = foot ? rng.range(28, 56) : rng.range(56, 104);
        w.ry = foot ? rng.range(6, 18) : rng.range(26, 66);
        w.rz = w.rx * 0.8f;
        w.hy = foot ? rng.range(-72, -52) : rng.range(-44, 70);
        w.width = foot ? rng.range(2.4f, 3.8f) : rng.range(3.0f, 6.4f);
        w.phase = rng.range(0, 10);
        w.tilt = rng.range(-0.8f, 0.8f);
        w.violet = i % 3 != 1;
        head(w, 0, w.t);
        for (int k = 1; k < N; k++) System.arraycopy(w.t, 0, w.t, k * 3, 3);
    }

    private void head(W w, float time, float[] out) {
        float c = M.cos(w.angle), s = M.sin(w.angle);
        out[0] = c * w.rx + 8 * M.sin(time * 3.1f + w.phase) - 6;
        out[1] = w.hy + M.sin(w.angle * 1.7f + w.phase) * w.ry * 0.55f + c * w.rx * w.tilt + w.age * 15;
        out[2] = s * w.rz;
    }

    void reset(float x, float y) {
        cx = x;
        cy = y;
        for (int i = 0; i < COUNT; i++) {
            spawn(list[i], i);
            list[i].age = rng.range(0, list[i].life);
        }
    }

    /** (x,y) 为身体中心；(vx,vy) 为角色速度 */
    void step(float dt, float x, float y, float vx, float vy, float time) {
        cx = x;
        cy = y;
        record += dt;
        boolean push = record >= 1f / 40;
        if (push) record = 0;
        float backX = -30 - vx * 0.11f, backY = 14 - vy * 0.16f;
        for (int i = 0; i < COUNT; i++) {
            W w = list[i];
            w.age += dt;
            if (w.age >= w.life) spawn(w, i);
            w.angle += w.omega * dt;
            float[] t = w.t;
            if (push) System.arraycopy(t, 0, t, 3, (N - 1) * 3);
            head(w, time, t);
            for (int k = 1; k < N; k++) {
                t[k * 3] += (backX + 44 * M.sin(k * 0.62f - time * 6 + w.phase)) * dt;
                t[k * 3 + 1] += (backY + 52 * M.cos(k * 0.54f - time * 5.1f + w.phase * 2)) * dt;
            }
        }
    }

    int count() {
        return COUNT;
    }

    /** 第 i 缕的头部世界坐标，让烟也跟着它走 */
    void headWorld(int i, float[] out) {
        out[0] = cx + list[i].t[0] - Rig.OBL_X * list[i].t[2];
        out[1] = cy + list[i].t[1];
    }

    void draw(Gfx g, View view, boolean front) {
        for (W w : list) {
            if ((w.t[2] >= 0) != front) continue;
            float fade = M.smooth(0, 0.3f, w.age) * M.smooth(w.life, w.life - 0.6f, w.age);
            if (fade <= 0.01f) continue;
            // 身后衬着纸色：浓墨与深紫；身前压在黑袍上：用浅紫灰才看得见
            int base = front ? (w.violet ? 0x96A66CF0 : 0x74B4A8CC) : (w.violet ? 0xB4642AC4 : 0xAC241C34);
            strip(g, view, w, w.width * 2.1f, M.alpha(base, 0.28f * fade));
            strip(g, view, w, w.width * 0.55f, M.alpha(base, fade));
        }
    }

    private void strip(Gfx g, View view, W w, float width, int color) {
        float[] t = w.t;
        for (int k = 0; k < N; k++) {
            int a = Math.max(0, k - 1) * 3, b = Math.min(N - 1, k + 1) * 3;
            float x = view.sx(cx + t[k * 3], t[k * 3 + 2]), y = view.sy(cy + t[k * 3 + 1], t[k * 3 + 2]);
            float dx = t[b] - t[a], dy = -(t[b + 1] - t[a + 1]);
            float d = M.hypot(dx, dy) + 1e-3f;
            float u = k / (N - 1f);
            float half = width * M.sin(M.PI * (0.06f + 0.94f * u)) * (0.7f + 0.3f * M.sin(k * 0.8f + w.phase));
            xy[k * 4] = x - dy / d * half;
            xy[k * 4 + 1] = y + dx / d * half;
            xy[k * 4 + 2] = x + dy / d * half;
            xy[k * 4 + 3] = y - dx / d * half;
            colors[k * 2] = colors[k * 2 + 1] = M.alpha(color, 1 - u * u * 0.85f);
        }
        g.tris(null, xy, null, colors, N * 2, idx, idx.length, 0, false);
    }
}
