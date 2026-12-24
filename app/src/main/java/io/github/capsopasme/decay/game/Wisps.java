package io.github.capsopasme.decay.game;

/**
 * 墨丝：绕身游走的水墨烟线。轨迹记在“相对身体”的坐标里，所以跑起来也保持盘绕的弧度，
 * 跳跃下坠时整体慢半拍地甩开。分前后两层画，从身后绕到身前，就是“护身”的感觉。
 */
final class Wisps {
    private static final int COUNT = 9, N = 22;

    private static final class W {
        final float[] t = new float[N * 3];
        float life, age, angle, omega, rx, ry, rz, hy, width, phase, tilt;
        boolean violet;
    }

    private final W[] list = new W[COUNT];
    private final Brush brush = new Brush();
    private final Rng rng = new Rng(77);
    private float record, cx, cy;

    Wisps() {
        for (int i = 0; i < COUNT; i++) list[i] = new W();
    }

    private void spawn(W w, int i) {
        boolean foot = i % 4 == 0;
        w.age = 0;
        w.life = rng.range(1.2f, 2.6f);
        w.angle = rng.range(0, M.TAU);
        w.omega = rng.range(2.4f, 4.6f) * (i % 2 == 0 ? -1 : 1);
        w.rx = foot ? rng.range(24, 46) : rng.range(46, 82);
        w.ry = foot ? rng.range(5, 15) : rng.range(18, 44);
        w.rz = w.rx * 0.8f;
        w.hy = foot ? rng.range(-62, -46) : rng.range(-40, 26);
        w.width = foot ? rng.range(2.4f, 3.6f) : rng.range(3.0f, 6.0f);
        w.phase = rng.range(0, 10);
        w.tilt = rng.range(-0.5f, 0.5f);
        w.violet = i % 3 != 1;
        head(w, 0, w.t);
        for (int k = 1; k < N; k++) System.arraycopy(w.t, 0, w.t, k * 3, 3);
    }

    private void head(W w, float time, float[] out) {
        float c = M.cos(w.angle), s = M.sin(w.angle);
        out[0] = c * w.rx * (c > 0 ? 0.45f : 1) + 8 * M.sin(time * 3.1f + w.phase) - 6;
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

    void draw(Gfx g, View view, Tex soft, boolean front) {
        for (W w : list) {
            if ((w.t[2] >= 0) != front) continue;
            float fade = M.smooth(0, 0.4f, w.age) * M.smooth(w.life, w.life - 0.7f, w.age);
            if (fade <= 0.01f) continue;
            // 身后是浓墨与深紫；绕到身前的只留极淡一缕，不抢身形
            int base = front ? (w.violet ? 0x54A078E8 : 0x3CB4A8CC) : (w.violet ? 0xA8642AC4 : 0xA0241C34);
            strip(g, view, soft, w, w.width * 2.4f, M.alpha(base, 0.30f * fade));
            strip(g, view, soft, w, w.width * 0.7f, M.alpha(base, fade));
        }
    }

    private void strip(Gfx g, View view, Tex soft, W w, float width, int color) {
        float[] t = w.t;
        brush.begin();
        for (int k = 0; k < N; k++) {
            float u = k / (N - 1f);
            float half = width * M.sin(M.PI * (0.04f + 0.96f * u)) * (0.7f + 0.3f * M.sin(k * 0.8f + w.phase));
            brush.add(view.sx(cx + t[k * 3], t[k * 3 + 2]), view.sy(cy + t[k * 3 + 1], t[k * 3 + 2]), half + 0.1f,
                    M.alpha(color, 1 - u * u * 0.85f));
        }
        brush.draw(g, soft, false);
    }
}
