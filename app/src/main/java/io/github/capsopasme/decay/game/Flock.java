package io.github.capsopasme.decay.game;

/**
 * 化鸦的鸦群。每只都照群鸟的几条老规矩走：朝自己在队里的位置靠、和身边的同伴对齐、挨太近就让开；
 * 队形顺着领头走过的路往后拖，所以领头一拐，后面是一浪一浪跟过去的。翅膀分两节，爬升时扇、下滑时平展滑翔。
 *
 * 坐标都记成相对领头（主角）的偏移。
 */
final class Flock {
    private static final int N = 78;
    private final float[] x = new float[N], y = new float[N], vx = new float[N], vy = new float[N];
    private final float[] homeX = new float[N], homeY = new float[N], lag = new float[N], size = new float[N], seed = new float[N];
    private final float[] phase = new float[N], flap = new float[N], glide = new float[N], tilt = new float[N];
    /** 远近：0 最远 1 最近；画的时候按这个顺序 */
    private final float[] depth = new float[N];
    private final int[] order = new int[N];
    private float age;

    /** 领头走过的路 */
    interface Path {
        float pastX(float back);

        float pastY(float back);
    }

    /** 鸦群从 (人身上) 炸开 */
    void begin(Rng r) {
        age = 0;
        for (int i = 0; i < N; i++) {
            boolean leader = i == 0;
            float u = leader ? 0 : (float) Math.pow(r.next(), 0.85);
            depth[i] = leader ? 1 : r.next();
            homeX[i] = leader ? 70 : 100 - 390 * u + r.range(-34, 34);
            float wide = 46 + 120 * M.sin(M.PI * Math.min(1, u * 1.15f));
            homeY[i] = leader ? 6 : r.range(-1, 1) * wide * (0.55f + 0.45f * r.next());
            lag[i] = leader ? 0 : u * 30 + r.range(0, 8);
            size[i] = leader ? 66 : (15 + 20 * depth[i]) * r.range(0.85f, 1.15f) + (i < 5 ? 10 : 0);
            seed[i] = r.next();
            phase[i] = r.range(0, M.TAU);
            flap[i] = 1;
            glide[i] = r.range(0.2f, 1.4f);
            float a = r.range(0, M.TAU), s = r.range(250, 900) * (leader ? 0.1f : 1);
            x[i] = r.range(-10, 10);
            y[i] = r.range(10, 80);
            vx[i] = M.cos(a) * s;
            vy[i] = M.sin(a) * s;
            tilt[i] = 0;
            order[i] = i;
        }
        for (int i = 1; i < N; i++) { // 远的先画
            int k = order[i], j = i - 1;
            while (j >= 0 && depth[order[j]] > depth[k]) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = k;
        }
    }

    /**
     * @param gather 收拢几成：到头了鸟群往回聚成人形
     * @param forward 领头往前飞多快
     */
    void step(float dt, float time, float gather, float forward, float leaderVy) {
        age += dt;
        float k = 30 + 60 * gather, damp = 7.5f + 3 * gather;
        for (int i = 0; i < N; i++) {
            float wave = time * 1.9f + homeX[i] * 0.014f;
            float tx = homeX[i] + 22 * M.sin(wave * 1.3f + seed[i] * 6), ty = homeY[i] * (1 + 0.28f * M.sin(wave + 1.2f)) + 26 * M.sin(wave * 1.6f + seed[i] * 3) + 34;
            tx *= 1 - gather;
            ty = M.lerp(ty, 50, gather);
            float ax = (tx - x[i]) * k - vx[i] * damp, ay = (ty - y[i]) * k - vy[i] * damp;
            float nvx = 0, nvy = 0, mates = 0;
            for (int j = 0; j < N; j++) {
                if (j == i) continue;
                float dx = x[i] - x[j], dy = y[i] - y[j], d2 = dx * dx + dy * dy;
                if (d2 > 3600) continue;
                nvx += vx[j];
                nvy += vy[j];
                mates++;
                if (d2 < 900 && gather < 0.5f) { // 挨太近就让
                    float push = (900 - d2) * 2.6f / (M.hypot(dx, dy) + 2);
                    ax += dx * push * 0.12f;
                    ay += dy * push * 0.12f;
                }
            }
            if (mates > 0) {
                ax += (nvx / mates - vx[i]) * 3.2f;
                ay += (nvy / mates - vy[i]) * 3.2f;
            }
            ax += 340 * (M.noise(time * 2.3f + seed[i] * 40) - 0.5f);
            ay += 420 * (M.noise(time * 2.7f + seed[i] * 70 + 9) - 0.5f);
            vx[i] += ax * dt;
            vy[i] += ay * dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            // 爬升就使劲扇，下滑和平飞的时候偶尔收着劲滑一段
            float climb = vy[i] + leaderVy * 0.5f;
            if ((glide[i] -= dt) < 0) glide[i] = 0.5f + 1.3f * M.hash((int) (seed[i] * 997) + (int) (age * 3));
            boolean sail = climb < -110 || climb < 90 && glide[i] < 0.34f && i % 4 == 0;
            flap[i] = M.approach(flap[i], sail ? 0 : 1, sail ? 6 : 12, dt);
            phase[i] += dt * M.TAU * (3.4f + 2.2f * seed[i] + (i == 0 ? -1.6f : 0)) * (0.25f + 0.75f * flap[i]) * (climb > 80 ? 1.25f : 1);
            float aim = (float) Math.atan2(leaderVy + vy[i] * 0.8f, Math.max(200, forward + vx[i]));
            tilt[i] = M.approach(tilt[i], M.clamp(aim, -0.75f, 0.75f), 9, dt);
        }
    }

    private int ink(int c, float d) {
        return M.mix(c, 0xFF7C86C4, 0.42f * (1 - d)); // 远的那几只隔着一层天色
    }

    void draw(Gfx g, View v, Mesh m, Path path, float open, float gather) {
        // 群里垫一团淡淡的紫雾
        float cx = v.sx(path.pastX(10), 0), cy = v.sy(path.pastY(10) + 40, 0);
        g.glow(cx, cy, 250, M.alpha(0x56482AA0, open), false);
        float lx = 0, ly = 0, ls = 0, lt = 0;
        m.begin(g);
        for (int n = 0; n < N; n++) {
            int i = order[n];
            float back = lag[i] * (1 - gather);
            float wx = path.pastX(back) + x[i], wy = path.pastY(back) + y[i];
            float bx = v.sx(wx, 0), by = v.sy(wy, 0), s = size[i] * (0.35f + 0.65f * open);
            float p = phase[i], beat = M.sin(p + 0.42f * M.sin(p)), a = flap[i] * beat * 1.05f + (1 - flap[i]) * (0.20f + 0.05f * M.sin(p)) + 0.08f * flap[i];
            float fade = M.smooth(0, 0.12f, open + (age < 0.3f ? 0.5f : 0));
            m.push();
            m.at(bx, by - (i == 0 ? 0 : 0.06f * s * M.cos(p) * flap[i]), -tilt[i], 1, 1);
            bird(m, s, a, depth[i], fade, seed[i]);
            m.pop();
            if (i == 0) {
                lx = bx;
                ly = by;
                ls = s;
                lt = tilt[i];
            }
        }
        m.end();
        float ex = lx + M.cos(lt) * ls * 0.40f + M.sin(lt) * ls * -0.08f, ey = ly - M.sin(lt) * ls * 0.40f - ls * 0.07f;
        g.glow(ex, ey, ls * 0.20f, M.alpha(0xF0E0C8FF, open), true); // 领头那只眼里有光
        g.glow(ex, ey, ls * 0.62f, M.alpha(0x807A40FF, open), true);
    }

    /** 一只乌鸦，朝右；s 是一扇翅膀多长，a 是翅膀抬起的角度（正的往上） */
    private void bird(Mesh m, float s, float a, float d, float fade, float h) {
        int dark = M.alpha(ink(0xFF130C24, d), fade), under = M.alpha(ink(0xFF2C2050, d), fade), far = M.alpha(ink(0xFF34285C, d), fade),
                sheen = M.alpha(ink(0xFF8E6CE8, d), fade * 0.85f);
        wing(m, s * 0.90f, a * 0.92f + 0.12f, 0.10f * s, -0.04f * s, far, far, 0, 0.34f);
        // 尾：一把扇形
        m.tri(-0.28f * s, -0.04f * s, -0.74f * s, -0.14f * s, -0.62f * s, 0.01f * s, under);
        m.tri(-0.28f * s, 0.02f * s, -0.74f * s, 0.10f * s, -0.62f * s, 0.01f * s, dark);
        m.tri(-0.28f * s, -0.04f * s, -0.62f * s, 0.01f * s, -0.28f * s, 0.05f * s, dark);
        // 身子、颈、头、喙
        m.tri(-0.34f * s, -0.01f * s, 0.06f * s, -0.14f * s, 0.34f * s, -0.12f * s, dark);
        m.tri(-0.34f * s, -0.01f * s, 0.34f * s, -0.12f * s, 0.22f * s, 0.07f * s, dark);
        m.tri(-0.34f * s, -0.01f * s, 0.22f * s, 0.07f * s, -0.02f * s, 0.11f * s, under);
        m.disc(0.35f * s, -0.085f * s, 0.095f * s, dark);
        m.tri(0.40f * s, -0.15f * s, 0.62f * s, -0.055f * s, 0.41f * s, -0.035f * s, under);
        m.line(0.02f * s, -0.135f * s, 0.34f * s, -0.165f * s, Math.max(0.8f, 0.035f * s), sheen);
        wing(m, s, a, 0.02f * s, -0.01f * s, dark, under, sheen, -0.30f);
    }

    /** 一扇翅膀：肩到腕一节，腕到翅尖一节，尖上分出几根初级飞羽。see 是斜着看过去的那点角度：放平时远翅露在上头、近翅垂在下头 */
    private void wing(Mesh m, float s, float a, float ox, float oy, int c, int c2, int sheen, float see) {
        float flat = M.cos(a), up = M.sin(a) + see * flat * flat;
        // 腕、翅尖（翅膀抬起时往后收一点，放平时看得见宽度）
        float wx = ox + 0.02f * s, wy = oy - 0.55f * s * up - 0.06f * s;
        float tx = wx - 0.46f * s - 0.10f * s * flat, ty = wy - 0.56f * s * (M.sin(a * 1.2f) + see * flat * flat) + 0.05f * s;
        float fx = ox + 0.26f * s, fy = oy - 0.02f * s; // 前缘根
        float rx = ox - 0.30f * s, ry = oy + 0.05f * s; // 后缘根
        float mx = wx - 0.34f * s, my = wy + 0.20f * s * (0.35f + 0.65f * flat) + 0.06f * s;
        m.tri(fx, fy, wx, wy, mx, my, c);
        m.tri(fx, fy, mx, my, rx, ry, c2);
        m.tri(wx, wy, tx, ty, mx, my, c);
        for (int k = 0; k < 4; k++) { // 翅尖的飞羽，一根根张开
            float u = 0.30f + 0.23f * k, bx = M.lerp(wx, tx, u), by = M.lerp(wy, ty, u), len = s * (0.30f - 0.03f * k);
            float spread = (0.10f + 0.06f * k) * s * (0.4f + 0.6f * flat);
            m.tri(bx + 0.05f * s, by, M.lerp(bx, mx, 0.35f), M.lerp(by, my, 0.35f), bx - len, by + spread - 0.10f * s * up, k % 2 == 0 ? c : c2);
        }
        if (sheen != 0) {
            float w = Math.max(0.9f, 0.04f * s);
            m.line(fx, fy, wx, wy, w * 1.2f, w, sheen, sheen);
            m.line(wx, wy, tx, ty, w, 0.3f, sheen, sheen & 0xFFFFFF);
        }
    }
}
