package io.github.capsopasme.decay.game;

/** 老几样本事的排场：刃扇的扇形法阵、凝时的星盘和停在半空的碎光、腾空羽的一对光翼、护身茧的丝、拾起心时绕身的红瓣 */
final class Flair {
    private static final int STARS = 130, THREAD = 26;
    private final Skim game;
    private float fanAge = 9, clockAge = 99, clockSpan, wingAge = 9, wingFold, heartAge = 9;
    private final float[] starX = new float[STARS], starY = new float[STARS], starK = new float[STARS];
    private final float[] thread = new float[THREAD * 4], feather = new float[10];

    private static final int MOTHS = 96;
    private final float[] mx = new float[MOTHS], my = new float[MOTHS], mu = new float[MOTHS], mv = new float[MOTHS], ma = new float[MOTHS], ml = new float[MOTHS], ms = new float[MOTHS];
    private int nextMoth;

    Flair(Skim game) {
        this.game = game;
        java.util.Arrays.fill(ma, 9);
    }

    private final Batch wind = new Batch();

    /** 快到一定份上，身边拉出一道道风线：远的细而慢，近的长而快，画在最前头 */
    void gale(Gfx g, float w, float h, float run, float k) {
        if (k < 0.02f) return;
        wind.begin(g, game.as.soft, true);
        for (int i = 0; i < 34; i++) {
            float near = M.hash(i * 17 + 2), len = (90 + 260 * near) * (0.5f + 0.7f * k), span = w + len + 200;
            float x = w + len - ((run * (0.9f + 1.5f * near) + M.hash(i * 29 + 7) * 9000) % span);
            float y = M.hash(i * 43 + 11);
            y = h * (y < 0.5f ? 0.04f + y * 0.9f : 0.52f + (y - 0.5f) * 0.9f);
            int c = M.alpha(0xFFDCEEFF, k * (0.10f + 0.26f * near * near));
            wind.line(x, y, x + len * 0.3f, y, 0.3f, 1 + 2.2f * near, c & 0xFFFFFF, c);
            wind.line(x + len * 0.3f, y, x + len, y, 1 + 2.2f * near, 0.3f, c, c & 0xFFFFFF);
        }
        wind.end();
    }

    private static final int REMAINS = 6;
    private final int[] lastKind = new int[REMAINS];
    private final float[] lastX = new float[REMAINS], lastY = new float[REMAINS], lastAge = new float[REMAINS];
    private int nextLast;

    /** 小怪倒下的地方留一下子：幽影炸成一丛晶刺，幽鱼化成一摊紫水，猪魔两只翅膀飞散 */
    void leave(int kind, float x, float y) {
        lastKind[nextLast] = kind;
        lastX[nextLast] = x;
        lastY[nextLast] = y;
        lastAge[nextLast] = game.time;
        nextLast = (nextLast + 1) % REMAINS;
    }

    void remains(Gfx g, View v, Puppet p) {
        for (int i = 0; i < REMAINS; i++) {
            float t = (game.time - lastAge[i]) / 0.55f;
            if (t < 0 || t >= 1 || lastAge[i] == 0) continue;
            float x = v.sx(lastX[i], 0), y = v.sy(lastY[i], 0), out = 1 - (1 - t) * (1 - t), fade = 1 - t * t;
            if (lastKind[i] == Mob.ROLL) {
                p.begin(g, Puppet.PIG, x, y, 70);
                p.alpha = fade;
                for (int s = -1; s <= 1; s += 2) {
                    p.push();
                    p.at(s * (0.2f + 1.5f * out), 0.4f + 0.9f * out - 1.7f * t * t, s * -2.6f * t);
                    p.put(s < 0 ? MobArt.P_WING_L : MobArt.P_WING_R);
                    p.pop();
                }
                p.push();
                p.at(-0.7f * out, 0.2f + 1.3f * out - 2.0f * t * t, 3.4f * t);
                p.put(MobArt.P_HEAD);
                p.pop();
                p.alpha = 1;
                p.end();
                continue;
            }
            g.glow(x, y, 80 + 90 * out, M.alpha(0xFF2A0860, 0.55f * fade), false);
            g.glow(x, y, 50 + 60 * out, M.alpha(0xFF8A4CFF, 0.34f * fade), true);
            if (lastKind[i] == Mob.LAMP) {
                p.begin(g, Puppet.WRAITH, x, y + 56, 104);
                p.alpha = fade;
                p.at(0, 0, 0, 0.8f + 0.5f * out, 0.3f + 1.0f * M.smooth(0, 0.35f, t));
                p.put(MobArt.W_SPIKES);
            } else {
                p.begin(g, Puppet.FISH, x, y + 34, 100);
                p.alpha = fade;
                p.at(0, 0, 0, 0.9f + 0.8f * out, 1.0f + 0.5f * out);
                p.put(MobArt.F_SPLASH);
            }
            p.alpha = 1;
            p.end();
        }
    }

    void clear() {
        java.util.Arrays.fill(lastAge, 0);
        fanAge = wingAge = heartAge = 9;
        clockAge = 99;
        clockSpan = 0;
        java.util.Arrays.fill(ma, 9);
    }

    /** 打散的东西不落一地碎渣：化成一群烬蝶飞走 */
    void fell(float x, float y, boolean big) {
        int n = big ? 30 : 7;
        for (int i = 0; i < n; i++) {
            int k = nextMoth = (nextMoth + 1) % MOTHS;
            float a = game.rng.range(0, M.TAU), r = game.rng.range(big ? 20 : 6, big ? 90 : 34), v = game.rng.range(160, big ? 900 : 460);
            mx[k] = x + M.cos(a) * r;
            my[k] = y + M.sin(a) * r * 1.3f;
            mu[k] = M.cos(a) * v + game.hero.vx * 0.55f;
            mv[k] = M.sin(a) * v + 120;
            ma[k] = 0;
            ml[k] = game.rng.range(1.1f, big ? 2.3f : 1.5f);
            ms[k] = game.rng.range(0.6f, big ? 1.5f : 1.1f);
        }
    }

    /** 时停那阵子天色压下去几分，星盘和停住的碎光才看得清 */
    float gloom() {
        return 0.48f * M.smooth(0, 0.22f, clockAge) * M.smooth(clockSpan + 0.3f, clockSpan - 0.25f, clockAge);
    }

    void fan() {
        fanAge = 0;
    }

    /** 时间停 span 秒 */
    void clock(float span) {
        clockAge = 0;
        clockSpan = span;
        Runner h = game.hero;
        int salt = (int) (game.time * 13);
        for (int i = 0; i < STARS; i++) {
            starX[i] = h.x - 520 + 4400 * M.hash(i * 13 + salt); // 他还在跑，前头也得铺满
            starY[i] = h.y - 90 + 470 * M.hash(i * 29 + 5 + salt);
            starK[i] = 0.45f + 0.75f * M.hash(i * 7 + salt);
        }
    }

    void wings() {
        wingAge = 0;
        wingFold = 0;
    }

    void heart() {
        heartAge = 0;
    }

    void step(float dt) {
        fanAge += dt;
        clockAge += dt;
        wingAge += dt;
        heartAge += dt;
        for (int i = 0; i < MOTHS; i++) {
            if (ma[i] >= ml[i]) continue;
            ma[i] += dt;
            float drag = (float) Math.exp(-2.6f * dt);
            mu[i] = mu[i] * drag + 260 * M.sin(ma[i] * 6 + i * 1.7f) * dt + game.hero.vx * 0.35f * (1 - drag);
            mv[i] = mv[i] * drag + 420 * dt + 200 * M.sin(ma[i] * 8 + i) * dt; // 越飘越高
            mx[i] += mu[i] * dt;
            my[i] += mv[i] * dt;
        }
        if (wingAge < 4) wingFold = M.approach(wingFold, game.hero.grounded && wingAge > 0.5f || wingAge > 2.1f ? 1 : 0, 6, dt);
    }

    void shift(float dx) {
        for (int i = 0; i < STARS; i++) starX[i] += dx;
        for (int i = 0; i < MOTHS; i++) mx[i] += dx;
    }

    // ---------------------------------------------------------------- 绘制

    /** 他身后的那些 */
    void behind(Gfx g, View v) {
        if (clockAge < clockSpan + 0.4f) dial(g, v);
        if (fanAge < 0.6f) fanSigil(g, v);
        if (wingAge < 4 && wingFold < 0.97f) wings(g, v);
    }

    /** 他身前的那些 */
    void front(Gfx g, View v) {
        if (clockAge < clockSpan + 0.6f) stars(g, v);
        if (heartAge < 1.0f) petals(g, v);
        butterflies(g, v);
    }

    private void butterflies(Gfx g, View v) {
        boolean any = false;
        for (int i = 0; i < MOTHS; i++) if (ma[i] < ml[i]) {
            any = true;
            float k = M.smooth(ml[i], ml[i] * 0.55f, ma[i]);
            if (i % 3 == 0) g.glow(v.sx(mx[i], 0), v.sy(my[i], 0), 34 * ms[i], M.alpha(0x44FF8850, k), true);
        }
        if (!any) return;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < MOTHS; i++) {
            if (ma[i] >= ml[i]) continue;
            float k = M.smooth(ml[i], ml[i] * 0.55f, ma[i]) * M.smooth(0, 0.08f, ma[i]), s = ms[i] * 1.35f;
            float flap = 0.14f + 0.86f * Math.abs(M.sin(ma[i] * 14 + i * 2.1f)), tilt = M.clamp(mu[i] * 0.0007f, -0.6f, 0.6f);
            int warm = i % 3 == 0 ? 0xFFF0385C : i % 3 == 1 ? 0xFFFF8A30 : 0xFFA860F0;
            int inner = M.alpha(0xFFFFF4D0, k), mid = M.alpha(warm, k), rim = M.alpha(0xFF2C0824, k);
            m.push();
            m.at(v.sx(mx[i], 0), v.sy(my[i], 0), tilt, s, s);
            for (int side = -1; side <= 1; side += 2) {
                float w = side * flap;
                mothWing(m, FORE, w, 1.16f, rim, rim); // 深色的翅缘垫在底下
                mothWing(m, HIND, w, 1.18f, rim, rim);
                mothWing(m, FORE, w, 1, inner, mid);
                mothWing(m, HIND, w, 1, inner, mid);
            }
            m.line(0, -6, 0, 8, 2.4f, 1.2f, rim, rim);
            m.line(0, -6, -3.5f, -12, 0.9f, 0.6f, rim, rim);
            m.line(0, -6, 3.5f, -12, 0.9f, 0.6f, rim, rim);
            m.pop();
        }
        m.end();
    }

    /** 蝶翅的轮廓：头一点是翅根 */
    private static final float[] FORE = {0, -1, 5, -11, 11, -16, 18, -16, 20, -10, 16, -4, 9, -1}, HIND = {0, 1, 9, 0, 15, 4, 14, 10, 9, 13, 4, 9};

    private static void mothWing(Mesh m, float[] p, float w, float grow, int root, int edge) {
        for (int i = 2; i + 3 < p.length; i += 2) {
            float ax = p[i] * w * grow, ay = (p[i + 1] - p[1]) * grow + p[1], bx = p[i + 2] * w * grow, by = (p[i + 3] - p[1]) * grow + p[1];
            m.quad(p[0], p[1], ax, ay, bx, by, p[0], p[1], root, edge, edge, root);
        }
    }

    private void fanSigil(Gfx g, View v) {
        Runner h = game.hero;
        float a = fanAge, spread = M.smooth(0, 0.13f, a), k = M.smooth(0.6f, 0.2f, a), len = 70 + 140 * M.smooth(0, 0.2f, a);
        float cx = v.sx(h.x + 10, 0), cy = v.sy(h.y + 80, 0);
        g.glow(cx, cy, 190 * spread, M.alpha(0x70A070FF, k), true);
        Mesh m = game.mesh.begin(g);
        for (int j = 0; j < 10; j++) { // 扇面
            float p = (j - 5) * 0.22f * spread, q = (j - 4) * 0.22f * spread, in = 58, out = len * 0.94f;
            int near = M.alpha(0xFF8A5CF0, 0.42f * k), far = M.alpha(0xFFE8DCFF, (j % 2 == 0 ? 0.30f : 0.20f) * k);
            m.quad(cx + M.cos(p) * in, cy + M.sin(p) * in, cx + M.cos(p) * out, cy + M.sin(p) * out,
                    cx + M.cos(q) * out, cy + M.sin(q) * out, cx + M.cos(q) * in, cy + M.sin(q) * in, near, far, far, near);
        }
        m.additive(true);
        for (int j = 0; j < 11; j++) { // 扇骨
            float p = (j - 5) * 0.22f * spread, c = M.cos(p), s = M.sin(p);
            m.line(cx + c * 24, cy + s * 24, cx + c * len, cy + s * len, 4.2f, 0.6f, M.alpha(0xFFFFF4FF, k), M.alpha(0xFFB89CFF, 0.4f * k));
            Gem.twinkle(m, cx + c * len, cy + s * len, 13 * k, p, M.alpha(0xFFFFFFFF, k));
        }
        m.arc(cx, cy, len * 0.94f, 3.2f, -1.1f * spread, 1.1f * spread, true, M.alpha(0xFFFFE6A8, k));
        m.arc(cx, cy, 58, 2.2f, -1.1f * spread, 1.1f * spread, true, M.alpha(0xFFFFE6A8, 0.8f * k));
        m.end();
    }

    /** 星盘：指针倒转半圈停住，时间回来的时候整个盘面散开 */
    private void dial(Gfx g, View v) {
        Runner h = game.hero;
        float a = clockAge, out = M.smooth(clockSpan - 0.30f, clockSpan + 0.35f, a);
        float grow = M.smooth(0, 0.34f, a), r = 50 + 168 * grow + 190 * out * out;
        float k = (1 - 0.56f * M.smooth(0.5f, 1.2f, a)) * (1 - out) * M.smooth(0, 0.08f, a);
        if (k < 0.01f) return;
        float cx = v.sx(h.x + 4, 0), cy = v.sy(h.y + 76, 0);
        float wind = 1 - M.smooth(0, 0.85f, a), hand = -M.PI / 2 + 12 * wind + 9 * out; // 倒拨着停下来
        g.glow(cx, cy, r * 1.25f, M.alpha(0x50A8C8FF, k), true);
        g.glow(cx, cy, 118, M.alpha(0xA0C8DCFF, gloom() * 1.6f), true); // 他背后一团冷光，灰下来的身影才立得住
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        int pale = M.alpha(0xFFDCEAFF, k), gold = M.alpha(0xFFFFDFA0, k);
        m.arc(cx, cy, r, 5.0f, 0, M.TAU, false, pale);
        m.arc(cx, cy, r + 11, 1.8f, 0, M.TAU, false, M.alpha(0xFFFFDFA0, k * 0.6f));
        m.arc(cx, cy, r * 0.82f, 2.2f, 0, M.TAU, false, M.alpha(0xFFDCEAFF, k * 0.75f));
        for (int i = 0; i < 60; i++) {
            float t = i * M.TAU / 60 + 0.4f * wind, c = M.cos(t), s = M.sin(t), in = i % 5 == 0 ? 0.86f : 0.92f;
            m.line(cx + c * r * in, cy + s * r * in, cx + c * r * 0.97f, cy + s * r * 0.97f, i % 5 == 0 ? 3.8f : 1.8f, pale);
        }
        for (int i = 0; i < 12; i++) { // 十二颗时辰晶
            float t = i * M.TAU / 12 + 0.4f * wind - 2.4f * out, c = M.cos(t), s = M.sin(t), big = i % 3 == 0 ? 1.55f : 1;
            float x = cx + c * (r + 20 + 60 * out), y = cy + s * (r + 20 + 60 * out), lx = c * 11 * big, ly = s * 11 * big, wx = -s * 4 * big, wy = c * 4 * big;
            m.quad(x - lx, y - ly, x + wx, y + wy, x + lx, y + ly, x - wx, y - wy, i % 3 == 0 ? gold : pale);
        }
        for (int q = 0; q < 2; q++) { // 里头两个错开的方框，慢慢转定
            float turn = q * M.PI / 4 + (q == 0 ? 3 : -3) * wind, rr = r * 0.50f;
            for (int i = 0; i < 4; i++) {
                float t0 = turn + i * M.PI / 2, t1 = t0 + M.PI / 2;
                m.line(cx + M.cos(t0) * rr, cy + M.sin(t0) * rr, cx + M.cos(t1) * rr, cy + M.sin(t1) * rr, 1.2f, M.alpha(0xFFB8D0FF, k * 0.55f));
            }
        }
        hand(m, cx, cy, hand, r * 0.78f, 6.4f, pale);
        hand(m, cx, cy, -M.PI / 2 - 0.9f + 3 * wind + out * 2, r * 0.52f, 9.0f, gold);
        m.disc(cx, cy, 6, gold);
        m.end();
    }

    private static void hand(Mesh m, float cx, float cy, float a, float len, float wide, int color) {
        float c = M.cos(a), s = M.sin(a);
        m.line(cx - c * len * 0.2f, cy - s * len * 0.2f, cx, cy, 0.4f, wide, color, color);
        m.line(cx, cy, cx + c * len, cy + s * len, wide, 0.3f, color, color);
    }

    /** 停在半空的碎光：时间一回来就簌簌落下 */
    private void stars(Gfx g, View v) {
        Runner h = game.hero;
        float a = clockAge, gone = Math.max(0, a - clockSpan), fade = M.smooth(0.6f, 0.05f, gone);
        if (fade < 0.01f) return;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < STARS; i++) {
            float in = M.smooth(0, 0.22f, a - Math.min(0.32f, Math.abs(starX[i] - h.x) / 2600));
            float x = v.sx(starX[i], 0);
            if (in < 0.01f || x < -200 || x > game.width + 400) continue;
            float y = v.sy(starY[i] - 620 * gone * gone * (0.6f + 0.8f * M.hash(i * 3)), 0);
            float s = starK[i], glint = 0.6f + 0.4f * M.sin(game.time * 2.1f + i * 1.9f);
            float turn = M.hash(i * 11) * M.PI + gone * (i % 2 == 0 ? 7 : -7), c = M.cos(turn), n = M.sin(turn), lx = c * 16 * s * in, ly = n * 16 * s * in, wx = -n * 6.2f * s, wy = c * 6.2f * s;
            m.quad(x - lx, y - ly, x + wx, y + wy, x + lx, y + ly, x - wx, y - wy, M.alpha(0xFFEAF4FF, 0.95f * fade), M.alpha(0xFF9CC4FF, 0.75f * fade), M.alpha(0xFF5A7CD8, 0.8f * fade), M.alpha(0xFFC8DCFF, 0.75f * fade));
            if (i % 3 == 0) Gem.twinkle(m, x, y, 17 * s * glint * in, 0, M.alpha(0xFFFFFFFF, fade * glint));
        }
        m.end();
    }

    /** 腾空羽：背后张开一对光翼 */
    private void wings(Gfx g, View v) {
        Runner h = game.hero;
        float open = M.smooth(0, 0.16f, wingAge) * (1 - wingFold), k = M.smooth(0, 0.06f, wingAge) * (1 - wingFold);
        float cx = v.sx(h.rig.x(Rig.CHEST) - 6, 0), cy = v.sy(h.rig.y(Rig.CHEST) + 4, 0);
        g.glow(cx - 60, cy - 30, 170 * open, M.alpha(0x50C8B0FF, k), true);
        float beat = M.sin(wingAge * 11) * Math.max(0.25f, 1 - wingAge * 0.5f);
        wing(g, cx + 30, cy - 8, 0.98f + 0.30f * beat, 1.10f * (0.35f + 0.65f * open), k * 0.66f, 0xFFD8CCFF, 0xFF7A58D8);
        wing(g, cx, cy, 0.56f + 0.50f * beat, 1.48f * (0.35f + 0.65f * open), k, 0xFFFFFFFF, 0xFF9C7CF8);
    }

    /** lift 是翼骨往后上方扬起的角度 */
    private void wing(Gfx g, float sx, float sy, float lift, float size, float k, int root, int tip) {
        Mesh m = game.mesh.begin(g);
        float ex = sx - M.cos(lift) * 64 * size, ey = sy - M.sin(lift) * 64 * size;          // 腕
        float tx = ex - M.cos(lift - 0.28f) * 78 * size, ty = ey - M.sin(lift - 0.28f) * 78 * size; // 翼尖
        for (int i = 0; i < 16; i++) { // 先铺外侧的长飞羽，内侧的压在它上头
            boolean outer = i < 9;
            float u = outer ? 1 - i / 9f : 1 - (i - 9) / 6f;
            float bx = outer ? M.lerp(ex, tx, u) : M.lerp(sx, ex, u), by = outer ? M.lerp(ey, ty, u) : M.lerp(sy, ey, u);
            float dir = outer ? M.lerp(-1.0f, lift - 0.50f, u * u) : M.lerp(-1.30f, -0.95f, u);
            float len = (outer ? 68 + 70 * u : 48 + 20 * u) * size, c = -M.cos(dir), s = -M.sin(dir);
            float wide = (outer ? 8.6f : 9.6f) * size, sag = (outer ? 16 : 9) * size * (1 - 0.5f * u);
            plume(m, bx, by, c, s, len + 2.4f, wide + 2.2f, sag, M.alpha(0xFF3C1C84, 0.55f * k), M.alpha(0xFF3C1C84, 0.20f * k)); // 一圈深边，晴天里才看得清
            plume(m, bx, by, c, s, len, wide, sag, M.alpha(root, 0.96f * k), M.alpha(tip, 0.72f * k));
            m.line(bx, by, bx + c * len * 0.62f, by + s * len * 0.62f + sag * 0.38f, 1.5f, 0.3f, M.alpha(0xFFFFFFFF, k * 0.9f), 0x00FFFFFF);
        }
        for (int i = 0; i < 9; i++) { // 覆羽
            float u = i / 8f, bx = u < 0.5f ? M.lerp(sx, ex, u * 2) : M.lerp(ex, tx, u * 2 - 1), by = u < 0.5f ? M.lerp(sy, ey, u * 2) : M.lerp(ey, ty, u * 2 - 1);
            plume(m, bx, by, 0.42f - u * 1.1f, 0.90f - u * 0.55f, (30 - 6 * u) * size, 7.4f * size, 3 * size, M.alpha(root, k), M.alpha(M.mix(root, tip, 0.45f), 0.9f * k));
        }
        m.additive(true);
        m.line(sx, sy, ex, ey, 10 * size, 7 * size, M.alpha(0xFFFFF8FF, k), M.alpha(0xFFE8DCFF, k));
        m.line(ex, ey, tx, ty, 7 * size, 0.6f, M.alpha(0xFFE8DCFF, k), M.alpha(0xFFB89CFF, 0));
        m.end();
    }

    /** 一根圆头的羽：沿 (c,s) 长出去，尾梢往下垂 sag */
    private static void plume(Mesh m, float bx, float by, float c, float s, float len, float wide, float sag, int c0, int c1) {
        float inv = 1 / M.hypot(c, s), nx = -s * inv, ny = c * inv, px = bx, py = by, pw = wide * 0.45f;
        int pc = c0;
        for (int i = 1; i <= 6; i++) {
            float u = i / 6f, x = bx + c * inv * len * u, y = by + s * inv * len * u + sag * u * u;
            float w = wide * (float) Math.sqrt(Math.max(0, 1 - u * u * u)) * (0.45f + 0.55f * M.smooth(0, 0.45f, u));
            int col = M.mix(c0, c1, u);
            m.quad(px - nx * pw, py - ny * pw, x - nx * w, y - ny * w, x + nx * w, y + ny * w, px + nx * pw, py + ny * pw, pc, col, col, pc);
            px = x;
            py = y;
            pw = w;
            pc = col;
        }
    }

    /** 护身茧：几道丝绕着他打转，几片晶瓣护在外头 */
    void cocoon(Gfx g, View v) {
        Runner h = game.hero;
        float k = M.smooth(0, 0.35f, game.shellAge), time = game.time;
        float cx = v.sx(h.x, 0) - 6, cy = v.sy(h.y + h.tall() * 0.55f, 0), r = (86 + 4 * M.sin(time * 3)) * (1.6f - 0.6f * k);
        g.glow(cx, cy, r * 1.3f, M.alpha(0x6A341A8C, k), false); // 垫一层深紫，雪地、亮天里也看得清
        game.gear.orb(g, cx, cy, r, 0xFFB79AFF, 0.38f * k, 0.6f);
        Mesh rim = game.mesh.begin(g);
        rim.arc(cx, cy, r, 3.4f, 0, M.TAU, false, M.alpha(0xFF8A5CF0, 0.7f * k));
        rim.end();
        for (int s = 0; s < 3; s++) { // 三道斜着的丝环
            float tilt = -0.55f + 0.55f * s + 0.2f * M.sin(time * 0.9f + s), flat = 0.30f + 0.10f * M.sin(time * 1.3f + s * 2), c = M.cos(tilt), n = M.sin(tilt);
            for (int i = 0; i < THREAD; i++) {
                float u = i / (THREAD - 1f), at = time * (2.4f - s * 0.4f) + s * 2.1f + u * 4.6f, px = M.cos(at) * r * 1.06f, py = M.sin(at) * r * flat;
                thread[i * 4] = cx + px * c - py * n;
                thread[i * 4 + 1] = cy + px * n + py * c + (s - 1) * 14;
                thread[i * 4 + 2] = 5.2f * M.sin(M.PI * u) + 0.3f;
                thread[i * 4 + 3] = k * u * (M.sin(at) > 0 ? 1 : 0.55f); // 绕到背后去的那半圈淡一点
            }
            game.gear.silk(g, thread, THREAD, 0xFFF4ECFF, 0xFF6A30DC);
        }
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 5; i++) {
            float at = time * 1.25f + i * M.TAU / 5, x = cx + M.cos(at) * r * 1.12f, y = cy + M.sin(at) * r * 0.42f - 8 * M.sin(at * 2), near = 0.75f + 0.25f * M.sin(at);
            Gem.crystal(m, x, y + 22 * near * k, x + 6 * M.cos(at), y - 22 * near * k, 9 * near * k, true, i, Gem.VIOLET);
        }
        m.additive(true);
        m.arc(cx, cy, r, 2.4f, -2.5f, -0.9f, true, M.alpha(0xFFFFFFFF, 0.8f * k));
        m.arc(cx, cy, r, 1.6f, 0.5f, 1.5f, true, M.alpha(0xFFD8C4FF, 0.6f * k));
        m.end();
    }

    private void petals(Gfx g, View v) {
        Runner h = game.hero;
        float a = heartAge, k = M.smooth(1.0f, 0.6f, a);
        float cx = v.sx(h.x, 0), cy = v.sy(h.y + 10, 0);
        g.glow(cx, cy - 70, 150, M.alpha(0x60FF4060, k), true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 9; i++) {
            float u = M.clamp(a * 1.4f - i * 0.05f, 0, 1), at = i * 2.4f + a * 7, rad = 74 * (1 - u * 0.55f);
            if (u <= 0) continue;
            float x = cx + M.cos(at) * rad * 1.15f, y = cy - 200 * u + M.sin(at) * rad * 0.30f, s = 1.5f + 0.5f * M.sin(at);
            Gem.crystal(m, x - 6 * s, y + 9 * s, x + 6 * s, y - 9 * s, 6 * s * k, true, i, Gem.RUBY);
        }
        m.additive(true);
        for (int i = 0; i < 7; i++) {
            float u = (a * 1.3f + i / 7f) % 1;
            Gem.twinkle(m, cx + 70 * M.sin(i * 2.6f + a * 3), cy - 200 * u, 15 * k * M.sin(M.PI * u), 0, M.alpha(0xFFFFD0D8, k));
        }
        m.end();
    }
}
