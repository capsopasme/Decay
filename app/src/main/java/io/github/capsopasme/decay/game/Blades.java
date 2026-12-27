package io.github.capsopasme.decay.game;

/** 袖刃的刀光：每一段一弯（或一整圈）月牙，跟着人往前带一小截，随即枯掉 */
final class Blades {
    private static final int MOST = 6;
    private final Assets as;

    /** 一弯刀光。中心、横竖半径、倾斜；从哪个角扫到哪个角（画面方向，y 向下）；几秒扫完、几秒散尽 */
    private static final class Moon {
        float x, y, rx, ry, tilt, from, to, time, life = 1, age = 9, thick, hot, seed, wait;
        /** 直刺的那一下：不是弧，是一道长锋 */
        boolean thrust;
        float vx;
    }

    private final Moon[] moons = new Moon[MOST];
    private int next;
    private float seed;
    private final float[] u = new float[7], xy = new float[8], uv = {-112, -112, 112, -112, -112, 112, 112, 112};
    private final int[] col = {-1, -1, -1, -1};
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};
    private final Batch batch = new Batch();

    Blades(Assets as) {
        this.as = as;
        for (int i = 0; i < MOST; i++) moons[i] = new Moon();
    }

    private Moon moon(float x, float y, float rx, float ry, float tilt, float from, float to, float time, float life, float thick, float hot) {
        Moon m = moons[next];
        next = (next + 1) % MOST;
        m.x = x;
        m.y = y;
        m.rx = rx;
        m.ry = ry;
        m.tilt = tilt * M.DEG;
        m.from = from * M.DEG;
        m.to = to * M.DEG;
        m.time = time;
        m.life = life;
        m.thick = thick;
        m.hot = hot;
        m.age = 0;
        m.seed = seed = (seed + 0.37f) % 1;
        m.thrust = false;
        m.vx = 0;
        return m;
    }

    /** 出第 combo 段 */
    void cut(int combo, float x, float y, Hero h) {
        cut(combo, x, y, 0.30f * h.vx);
    }

    /** 放大 k 倍的一刀 */
    void huge(int combo, float x, float y, float v, float k) {
        int from = next;
        cut(combo, x, y, v);
        for (int i = from; i != next; i = (i + 1) % MOST) {
            Moon m = moons[i];
            m.x = x + (m.x - x) * k;
            m.y = y + (m.y - y) * k;
            m.rx *= k;
            m.ry *= k;
            m.time *= 1.5f;
            m.life *= 1.4f;
        }
    }

    /** v 是刀光自己往前带的速度 */
    void cut(int combo, float x, float y, float v) {
        if (combo == 0) { // 掠喉：从内向外平平一抹
            moon(x + 34, y + 96, 158, 60, -9, -196, 62, 0.075f, 0.24f, 0.50f, 0.4f).vx = v;
        } else if (combo == 1) { // 回风：自下而上反手一撩
            moon(x + 22, y + 104, 162, 122, 12, 126, -112, 0.085f, 0.27f, 0.42f, 0.5f).vx = v;
        } else if (combo == 2) { // 穿心：一线
            Moon m = moon(x + 30, y + 88, 290, 34, 0, 0, 0, 0.060f, 0.26f, 0, 1);
            m.thrust = true;
            m.vx = v;
        } else { // 葬月：转足一圈，近大远小；底下再压一道细的
            moon(x + 4, y + 84, 236, 78, -7, 150, 150 + 352, 0.150f, 0.40f, 0.52f, 1);
            moon(x + 2, y + 66, 198, 60, 5, 120, 120 + 340, 0.170f, 0.34f, 0.24f, 0.2f);
        }
    }

    void step(float dt) {
        for (Moon m : moons) {
            if (m.age > m.life) continue;
            m.age += dt;
            m.x += m.vx * dt;
        }
    }

    void clear() {
        for (Moon m : moons) m.age = 9;
    }

    void shift(float dx) {
        for (Moon m : moons) m.x += dx;
    }

    /** 主角转身：跟着镜像 */
    void flip() {
        for (Moon m : moons) {
            m.x = -m.x;
            m.vx = -m.vx;
            m.rx = -m.rx;
        }
    }

    /** 月牙分两半画：远侧那半压在人身后，近侧那半盖在身前 */
    void draw(Gfx g, View v, boolean front) {
        for (Moon m : moons) {
            if (m.age > m.life) continue;
            float x = v.sx(m.x, 0), y = v.sy(m.y, 0);
            if (m.thrust) {
                if (front) lance(g, m, x, y);
                continue;
            }
            float k = M.clamp(m.age / m.time, 0, 1), e = 1 - (1 - k) * (1 - k), span = m.to - m.from, dir = Math.signum(span);
            u[0] = m.from + span * e;
            u[1] = Math.max(0.05f, Math.min(6.2f, Math.abs(span) * Math.min(1, e * 1.05f)));
            u[2] = dir;
            u[3] = m.thick;
            u[4] = M.smooth(m.time * 0.8f, m.life, m.age);
            u[5] = m.seed;
            u[6] = m.hot;
            float c = M.cos(m.tilt), s = M.sin(m.tilt) * Math.signum(m.rx);
            // 上半（远侧）和下半（近侧）各画一次
            float top = front ? 0 : -112, low = front ? 112 : 0;
            if (Math.abs(m.ry) > 100) { // 竖着撩的那一刀整个都在身前
                if (!front) continue;
                top = -112;
            }
            for (int i = 0; i < 4; i++) {
                float a = (i & 1) == 0 ? -112 : 112, b = i < 2 ? top : low;
                uv[i * 2] = a;
                uv[i * 2 + 1] = b;
                float px = a / 100 * m.rx, py = b / 100 * m.ry;
                xy[i * 2] = x + px * c - py * s;
                xy[i * 2 + 1] = y + px * s + py * c;
            }
            g.shaded(Shaders.ARC, u, as.noise, null, null, xy, uv, col, 4, QUAD, 6, false);
        }
    }

    /** 穿心：细长的一道锋，前端最亮，身后两缕被带起来的气 */
    private void lance(Gfx g, Moon m, float x, float y) {
        float k = M.clamp(m.age / m.time, 0, 1), e = 1 - (1 - k) * (1 - k), fade = 1 - M.smooth(m.time, m.life, m.age), dir = Math.signum(m.rx);
        float tip = x + m.rx * e, tail = x + m.rx * 0.9f * M.smooth(m.time * 0.6f, m.life * 0.9f, m.age);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 5; i++) {
            float side = (i - 2) * 7.5f, len = 1 - 0.13f * Math.abs(i - 2);
            float x1 = tail + (tip - tail) * len;
            int ink = M.alpha(0xE0120822, fade), vio = M.alpha(0xD07A3CF0, fade);
            batch.line(tail, y + side * 1.5f, x1, y + side * 0.18f, 1, i == 2 ? 13 * fade + 1 : 6 * fade, ink & 0xFFFFFF, i % 2 == 0 ? ink : vio);
        }
        batch.line(tail, y, tip + 26 * dir, y, 0.6f, 4.6f * fade + 0.4f, M.alpha(0x008A4CF4, 0), M.alpha(0xFFB890FF, fade));
        batch.line(M.lerp(tail, tip, 0.25f), y, tip + 34 * dir, y, 0.4f, 1.9f * fade + 0.3f, 0x00FFFFFF, M.alpha(0xFFFFFAFF, fade));
        batch.end();
        g.glow(tip, y, 60 * fade, M.alpha(0x90A060FF, fade), true);
        // 刺出去的那一圈气环
        float r = 12 + 46 * M.smooth(0, m.life, m.age);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 20; i++) {
            float a0 = i * M.TAU / 20, a1 = (i + 1) * M.TAU / 20, cx = x + m.rx * 0.62f;
            int c = M.alpha(0xB0C8A8FF, fade * 0.8f);
            batch.line(cx + M.cos(a0) * r * 0.26f, y + M.sin(a0) * r, cx + M.cos(a1) * r * 0.26f, y + M.sin(a1) * r, 1.5f * fade, 1.5f * fade, c, c);
        }
        batch.end();
    }
}
