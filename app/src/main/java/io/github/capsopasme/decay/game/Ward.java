package io.github.capsopasme.decay.game;

/**
 * 护体死气：上划紧接着下划，一身死气翻起来把人裹住，替他挡下一次伤。
 * 用一次耗掉三分之一的气，慢慢缓回来。刚好用它挡住了，还白得一个返照的空当。
 */
final class Ward {
    /** 上划之后多快接上下划才算；罩多久；一次耗多少气；每秒缓回多少 */
    static final float WINDOW = 0.28f, HOLD = 1.25f, COST = 1f / 3, REFILL = 1f / 16;
    /** 墨黑的气，边上泛一线尸青 */
    static final int INK = 0xFF0B0712, PALE = 0xFF9CF4CE;

    private final Skim game;
    /** 气，0..1 */
    float qi = 1;
    /** 还罩着多久；起了多久；挡下一下碎开多久了；气不够时闪一下 */
    float left, age = 9, burst = 9, empty = 9;
    /** 起过几回、挡下过几回（自检用） */
    int raised, blocked;

    Ward(Skim game) {
        this.game = game;
    }

    void clear() {
        qi = 1;
        left = 0;
        age = burst = empty = 9;
    }

    /** 起一身死气；气不够返回 false */
    boolean raise() {
        if (left > 0) return true;
        if (qi < COST - 0.002f) {
            empty = 0;
            game.tune.play(Cue.TICK, 0);
            return false;
        }
        qi = Math.max(0, qi - COST);
        left = HOLD;
        age = 0;
        raised++;
        Runner h = game.hero;
        game.motes.ring(h.x, h.y + 60, 150, 0.32f, 9, h.vx, PALE);
        game.motes.burst(Motes.GLOW, h.x, h.y + 30, 10, 300, h.vx, 6, 0.45f, PALE, 0xFF2A5A4A);
        game.surge(0.8f, -120, 520);
        game.jolt(0.18f, 1);
        game.tune.play(Cue.WARD, 0);
        return true;
    }

    /** 挨打的那一下由它接走；没起着返回 false */
    boolean absorb() {
        if (left <= 0) return false;
        left = 0;
        burst = 0;
        blocked++;
        Runner h = game.hero;
        h.guard = Math.max(h.guard, 0.9f);
        game.motes.burst(Motes.CHIP, h.x + 10, h.y + 64, 22, 700, h.vx, 12, 0.6f, PALE, INK);
        game.motes.burst(Motes.SPARK, h.x + 30, h.y + 64, 16, 820, h.vx, 4, 0.4f, 0xFFFFFFFF, PALE);
        game.motes.ring(h.x, h.y + 60, 260, 0.45f, 14, h.vx, PALE);
        game.lens.split(8);
        game.lens.wave(h.x, h.y + 60, 260, 32);
        game.jolt(0.55f, 3);
        game.stop(0.06f);
        game.slow(0.35f, 0.22f);
        game.bonus += 20;
        game.arms.opening(0.8f);
        game.tune.play(Cue.WARD, 1);
        return true;
    }

    /** 贴身躲过一招，气回得快些 */
    void reward() {
        qi = Math.min(1, qi + 0.15f);
    }

    void step(float dt) {
        age += dt;
        burst += dt;
        empty += dt;
        if (left > 0) left -= dt;
        else qi = Math.min(1, qi + dt * REFILL);
    }

    // ---------------------------------------------------------------- 画

    private float strength() {
        return left <= 0 ? 0 : M.smooth(0, 0.12f, age) * (left < 0.3f ? M.clamp(left / 0.3f, 0, 1) * (0.7f + 0.3f * M.sin(age * 40)) : 1);
    }

    /** 一条往上舔的黑焰：根在 (x,y)，高 high，梢头左右摆 */
    private static void tongue(Mesh m, float x, float y, float high, float wide, float sway, float lean, float k) {
        float tx = x + lean + sway, ty = y - high;
        m.bend(x, y, x - sway * 1.4f + lean * 0.35f, y - high * 0.55f, tx, ty, wide + 7, 1.2f, M.alpha(PALE, 0.55f * k));
        m.bend(x, y + 3, x - sway * 1.4f + lean * 0.35f, y - high * 0.52f, tx, ty + 9, wide, 0.4f, M.alpha(INK, 0.94f * k));
    }

    void behind(Gfx g, View v) {
        float k = strength();
        if (k <= 0) return;
        Runner h = game.hero;
        float x = v.sx(h.x, 0), y = v.sy(h.y, 0), t = game.time;
        float cy = y - h.tall() * 0.62f, rise = M.smooth(0, 0.18f, age);
        g.glow(x, cy, 210, M.alpha(0xF0060210, k), false);
        g.glow(x, cy, 170, M.alpha(0x8838C094, k), true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 13; i++) { // 外圈高低不齐的焰舌，跑起来一齐往后拖
            float u = i / 12f * 2 - 1, seed = M.hash(i * 17 + 3), beat = t * (5.5f + 3 * seed) + i * 1.9f;
            float high = (100 + 150 * (1 - u * u * 0.6f) * (0.6f + 0.4f * seed)) * rise * (0.82f + 0.18f * M.sin(beat * 1.3f));
            tongue(m, x + u * 82 + 6 * M.sin(beat), y + 6 - 18 * (1 - Math.abs(u)), high, 30 + 14 * seed, 18 * M.sin(beat), -42 - 20 * seed + u * 34, k * (0.82f + 0.18f * seed));
        }
        m.end();
    }

    /** 罩在身上的一层气壳：里头空透，边上一圈浓墨，再勾一道青白的亮沿，几道光顺着壳走 */
    private static void shell(Mesh m, float x, float y, float rx, float ry, float t, float k) {
        int n = 40;
        for (int pass = 0; pass < 3; pass++) {
            m.strip();
            for (int i = 0; i <= n; i++) {
                float a = i * M.TAU / n, wob = 1 + 0.035f * M.sin(a * 5 + t * 9) + 0.02f * M.sin(a * 9 - t * 13), c = M.cos(a) * wob, s = M.sin(a) * wob;
                float in = pass == 0 ? 0.70f : pass == 1 ? 0.93f : 1, out = pass == 0 ? 0.93f : pass == 1 ? 1 : 1.035f;
                int ci = pass == 0 ? INK & 0xFFFFFF : pass == 1 ? M.alpha(INK, 0.62f * k) : M.alpha(PALE, 0.95f * k);
                int co = pass == 0 ? M.alpha(INK, 0.62f * k) : pass == 1 ? M.alpha(PALE, 0.80f * k) : PALE & 0xFFFFFF;
                m.pair(x + c * rx * in, y + s * ry * in, ci, x + c * rx * out, y + s * ry * out, co);
            }
        }
        for (int i = 0; i < 3; i++) { // 壳上游走的高光
            float a = t * 4.2f + i * M.TAU / 3;
            m.push();
            m.at(x, y, 0, rx / 100, ry / 100);
            m.arc(0, 0, 99, 7, a, a + 0.75f, true, M.alpha(0xFFFFFFFF, 0.95f * k));
            m.pop();
        }
    }

    void front(Gfx g, View v) {
        Runner h = game.hero;
        float x = v.sx(h.x, 0), y = v.sy(h.y, 0), t = game.time;
        float k = strength();
        if (k > 0) {
            float open = 1.5f - 0.5f * M.smooth(0, 0.2f, age), cy = y - h.tall() * 0.62f, r = 112 * open;
            Mesh m = game.mesh.begin(g);
            shell(m, x, cy, 108 * open, 128 * open, t, k);
            for (int i = 0; i < 4; i++) { // 脚边几缕盖在身前
                float seed = M.hash(i * 31 + 11), beat = t * (7 + 2 * seed) + i * 2.3f;
                tongue(m, x - 34 + i * 23, y + 2, 38 + 26 * seed + 8 * M.sin(beat), 13, 8 * M.sin(beat), -26, k * 0.62f);
            }
            for (int i = 0; i < 2; i++) { // 两道绕身的断环
                float a = t * (i == 0 ? 3.1f : -2.4f) + i * 2;
                m.push();
                m.at(x, cy + i * 18 - 8, i == 0 ? -0.22f : 0.3f, 1, 0.36f);
                m.arc(0, 0, r, 6, a, a + 2.4f, true, M.alpha(PALE, 0.9f * k));
                m.arc(0, 0, r, 3.4f, a + M.PI, a + M.PI + 1.7f, true, M.alpha(0xFFE8FFF4, 0.8f * k));
                m.pop();
            }
            for (int i = 0; i < 5; i++) { // 几点磷火
                float a = t * 2.2f + i * M.TAU / 5, px = x + M.cos(a) * r * 1.12f, py = cy + M.sin(a) * r * 0.55f - 6 * M.sin(a * 3);
                m.disc(px, py, 6.5f, M.alpha(INK, k));
                m.disc(px, py, 3.2f, M.alpha(PALE, k));
                m.bend(px, py, px - 14, py + 4, px - 28, py - 8, 4, 0.3f, M.alpha(PALE, 0.45f * k));
            }
            m.end();
        }
        if (burst < 0.5f) { // 挡下一下：气壳炸开
            float u = burst / 0.5f, fade = 1 - u, cy = y - 62, r = 60 + 190 * M.smooth(0, 1, u);
            g.glow(x, cy, r * 1.3f, M.alpha(0x804CE0B0, fade), true);
            Mesh m = game.mesh.begin(g);
            m.arc(x, cy, r, 16 * fade + 1, 0, M.TAU, false, M.alpha(PALE, fade));
            for (int i = 0; i < 14; i++) {
                float a = i * M.TAU / 14 + 0.2f * M.hash(i), c = M.cos(a), s = M.sin(a), in = r * 0.55f, out = r * (1.15f + 0.35f * M.hash(i * 7));
                m.line(x + c * in, cy + s * in, x + c * out, cy + s * out, 22 * fade, 0.5f, M.alpha(INK, fade), M.alpha(INK, 0));
            }
            m.end();
        }
    }
}
