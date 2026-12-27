package io.github.capsopasme.decay.game;

/** 坐骑：捡到了就由它带着人飞一阵，什么拦路都撞得碎。开头和收尾都慢半拍，好让人看清楚 */
final class Ride {
    private final Skim game;
    int kind = -1;
    float t, span;
    private float x, y, x0, y0, base, beat;
    private int combo;

    /** 走过的路，给拖尾和鸟群跟着 */
    private static final int PAST = 240;
    private final float[] px = new float[PAST], py = new float[PAST];
    private int head;

    private static final float[] SPAN = {0, 5.6f, 6.4f, 6.8f, 7.5f};

    Ride(Skim game) {
        this.game = game;
    }

    void clear() {
        kind = -1;
        t = 0;
        fade = 9;
    }

    void begin(int k) {
        Runner h = game.hero;
        if (kind >= 0) finish();
        kind = k;
        t = beat = 0;
        span = SPAN[k];
        x = x0 = h.x;
        y = y0 = h.y;
        base = game.footing;
        fade = 9;
        for (int i = 0; i < PAST; i++) {
            px[i] = x;
            py[i] = y;
        }
        head = 0;
        if (k != Loot.GIANT) h.board(k == Loot.MANTA ? Runner.FOLDED : k == Loot.RIBBON ? Runner.SURF : Runner.OPEN);
        else h.guard = 99;
        h.crouching = false;
        game.slow(0.20f, 0.46f);
        game.lens.rush(0.10f);
        game.lens.split(7);
        game.lens.wave(h.x, h.y + 70, 200, 30);
        game.scape.flashColor = M.mix(Gear.HUE[k], 0xFFFFFFFF, 0.6f);
        game.scape.flash = 0.35f;
        game.jolt(0.5f, 3);
        game.surge(1, -100, -500);
        if (k == Loot.FLOCK) game.fx.burst(h.x, h.y + 70, 26, 620, 26, 0.6f);
    }

    /** 只有化鸦的时候人才看不见 */
    float gone() {
        if (kind != Loot.FLOCK) return 0;
        return M.smooth(0.05f, 0.32f, t) * M.smooth(span + 0.05f, span - 0.2f, t);
    }

    float melt() {
        return gone();
    }

    float zoom(float z) {
        if (t < 0.32f) return 1.16f;
        return kind == Loot.GIANT ? 0.62f : 0.70f;
    }

    float tilt() {
        if (kind == Loot.RIBBON) return -0.05f * M.sin(t * 2.1f);
        if (kind == Loot.MANTA) return 0.03f * M.sin(t * 1.4f);
        return 0;
    }

    private static final float LOOP_AT = 2.3f, LOOP = 1.15f, LOOP_R = 190;

    /** 带着人走 */
    void move(float dt) {
        if (kind < 0) return;
        Runner h = game.hero;
        float ox = x, oy = y, g = game.road.hill(x + 200), v = h.pace * (kind == Loot.FLOCK ? 1.75f : 1.55f) * M.smooth(-0.1f, 0.5f, t);
        if (g > Road.NONE) base = M.approach(base, g, 1.6f, dt);
        float up = M.smooth(0.05f, 0.8f, t), want;
        x0 += v * dt;
        x = x0;
        switch (kind) {
            case Loot.FLOCK:
                want = base + 205 + 120 * M.sin(t * 2.1f) + 40 * M.sin(t * 4.7f);
                y = M.lerp(y0, want, up);
                break;
            case Loot.RIBBON: {
                want = base + 215 + 105 * M.sin(t * 2.3f - 0.4f);
                float q = M.clamp((t - LOOP_AT) / LOOP, 0, 1), a = M.TAU * (q * q * (3 - 2 * q));
                x = x0 + LOOP_R * M.sin(a);
                y = M.lerp(y0, want, up) + LOOP_R * (1 - M.cos(a));
                break;
            }
            default:
                want = base + 235 + 75 * M.sin(t * 1.5f);
                y = M.lerp(y0 - 30, want, up);
        }
        h.vx = (x - ox) / dt;
        h.vy = (y - oy) / dt;
        h.x = x;
        h.y = y + (kind == Loot.MANTA ? 30 : 0);
        float dir = (float) Math.toDegrees(Math.atan2(y - oy, x - ox));
        if (kind == Loot.RIBBON) surf(h, dir);
        else if (kind == Loot.MANTA) sail(h);
        boolean clear = true;
        for (float a = 0.25f; a < 1.0f && clear; a += 0.12f) clear = game.road.hill(x + h.pace * a) > Road.NONE;
        if (t > span && clear || t > span + 5) finish();
    }

    /** 踏着光带：跟着带子转，隔一阵来一手花活 */
    private void surf(Runner h, float dir) {
        float turn = 0;
        h.stiff = 14;
        if (t > 1.2f && t < 2.0f) { // 凌空转体
            h.yaw = 720 * M.smooth(1.2f, 2.0f, t);
            h.stance = Runner.OPEN;
        } else if (t > 3.7f && t < 4.7f) { // 抓着带子前空翻
            turn = 720 * M.smooth(3.7f, 4.7f, t);
            h.stance = Runner.GRAB;
        } else if (t > 5.2f && t < 5.9f) { // 横滚
            h.roll = 360 * M.smooth(5.2f, 5.9f, t);
            h.stance = Runner.CARVE;
        } else {
            h.yaw = h.roll = 0;
            h.stance = t % 1.6f < 0.8f ? Runner.SURF : Runner.CARVE;
        }
        float q = M.clamp((t - LOOP_AT) / LOOP, 0, 1), round = 360 * (q * q * (3 - 2 * q));
        if (q > 0 && q < 1) h.pitch = -round; // 倒挂着绕一大圈
        else h.pitch = turn - M.clamp(dir, -50, 50) * 0.8f;
        if (t > 3.7f && t < 4.7f) h.y += 90 * M.sin(M.PI * M.clamp(t - 3.7f, 0, 1));
    }

    /** 站在鳐背上：中途它翻个身，人跟着凌空一转 */
    private void sail(Runner h) {
        float u = M.clamp((t - 2.9f) / 1.0f, 0, 1);
        if (u > 0 && u < 1) {
            h.stance = Pose.DESCEND;
            h.y += 170 * M.sin(M.PI * u);
            h.pitch = 360 * M.smooth(0.1f, 0.9f, u);
        } else {
            h.pitch = 0;
            h.stance = t > 4.6f && t < 5.8f ? Runner.OPEN : Runner.FOLDED;
        }
    }

    void step(float dt) {
        fade += dt;
        if (kind < 0) return;
        float was = t;
        t += dt;
        Runner h = game.hero;
        if (kind == Loot.GIANT) {
            x = h.x;
            y = h.y;
            h.guard = 9;
            if (t > 0.6f && (beat -= dt) < 0 && t < span - 0.3f) crush();
            if (h.y < game.sole - 260 && h.state != Runner.RISEN) { // 踩空了，巨人伸手接住
                h.fling(1500, true);
                game.lens.rush(0.04f);
            }
            if (t > span) finish();
        }
        if (++head >= PAST) head = 0;
        px[head] = x;
        py[head] = y;
        Motes m = game.motes;
        Rng r = game.rng;
        if (kind == Loot.RIBBON && r.next() < 0.6f) m.emit(Motes.GLOW, x + r.range(-40, 10), y + r.range(-8, 10), h.vx * 0.2f, r.range(-60, 120), r.range(3, 7), 0.7f, r.next() < 0.5f ? 0xFF6CF0D0 : 0xFFB48CFF);
        else if (kind == Loot.MANTA && r.next() < 0.5f) m.emit(Motes.GLOW, x + r.range(-230, -60), y + r.range(-60, 50), h.vx * 0.15f, r.range(-40, 40), r.range(3, 6), 0.9f, 0xFF8CC4FF);
        if (was < LOOP_AT && t >= LOOP_AT && kind == Loot.RIBBON || was < 2.9f && t >= 2.9f && kind == Loot.MANTA) {
            game.slow(0.55f, 0.45f);
            game.tune.play(Cue.WHOOSH, 1);
        }
    }

    /** 巨人抡一下，前头一大片全碎 */
    private void crush() {
        beat = 0.52f;
        combo = (combo + 1) % 3;
        Runner h = game.hero;
        h.art(Arms.MELEE, combo);
        game.blades.huge(combo == 2 ? 0 : combo, h.x - 60, h.y - 40, h.vx * 1.05f, 3.3f);
        for (Peril p : game.perils) if (p.live && p.brittle() && !p.back && p.x > h.x - 120 && p.x < h.x + 820) game.shatter(p, true);
        for (Mob m : game.mobs) if (m.live && m.x < h.x + 820 && m.x > h.x - 100) game.strike(m, 36);
        if (game.boss()) game.titan.hit(21, game.titan.x - 60, game.titan.y);
        game.jolt(0.55f, 2);
        game.lens.wave(h.x + 320, h.y + 120, 260, 14);
        game.tune.play(Cue.SLASH, 4);
    }

    private float fade = 9;
    private int faded;

    private void finish() {
        Runner h = game.hero;
        int k = kind;
        faded = k;
        fade = 0;
        kind = -1;
        for (Peril p : game.perils) if (p.live && p.kind <= Peril.FIRE && p.x > h.x - 100 && p.x < h.x + h.pace * 1.25f) game.shatter(p, false);
        if (k != Loot.GIANT) h.alight(640);
        else h.guard = 1.4f;
        game.slow(0.40f, 0.26f);
        game.surge(1, -100, 400);
        game.motes.ring(h.x, h.y + 60, 260, 0.5f, 14, h.vx, Gear.HUE[k]);
        game.motes.burst(k == Loot.FLOCK ? Motes.PLUME : Motes.GLOW, h.x, h.y + 60, 18, 520, h.vx * 0.8f, k == Loot.FLOCK ? 20 : 8, 0.9f, Gear.HUE[k], k == Loot.FLOCK ? 0xFF2A1A48 : 0xFFFFFFFF);
        game.tune.play(Cue.ALIGHT, 0);
    }

    void shift(float dx) {
        x += dx;
        x0 += dx;
        for (int i = 0; i < PAST; i++) px[i] += dx;
    }

    private float pastX(float back) { // back 是几步之前
        int i = (head - (int) back % PAST + PAST) % PAST;
        return px[i];
    }

    private float pastY(float back) {
        int i = (head - (int) back % PAST + PAST) % PAST;
        return py[i];
    }

    // ---------------------------------------------------------------- 绘制

    private final float[] pts = new float[60 * 4];

    void behind(Gfx g, View v) {
        if (kind == Loot.RIBBON) ribbon(g, v, 1);
        else if (kind < 0 && faded == Loot.RIBBON && fade < 0.5f) ribbon(g, v, 1 - fade * 2);
        else if (kind == Loot.MANTA) manta(g, v, 0);
        else if (kind < 0 && faded == Loot.MANTA && fade < 0.7f) manta(g, v, fade / 0.7f);
        else if (kind == Loot.GIANT) giant(g, v, M.smooth(0.05f, 0.5f, t) * M.smooth(span, span - 0.4f, t));
    }

    void front(Gfx g, View v) {
        if (kind == Loot.FLOCK) flock(g, v);
    }

    private void ribbon(Gfx g, View v, float k) {
        int n = 60;
        for (int band = 0; band < 2; band++) {
            for (int i = 0; i < n; i++) {
                float back = i * 3.4f, u = i / (n - 1f), w = band == 0 ? 0 : 26 * M.sin(game.time * 6 - i * 0.35f);
                float ax = pastX(back), ay = pastY(back);
                pts[i * 4] = v.sx(ax, 0) + (i == 0 ? 60 : 0);
                pts[i * 4 + 1] = v.sy(ay - 8 + w + 8 * M.sin(game.time * 3 - i * 0.22f) * u, 0);
                pts[i * 4 + 2] = (band == 0 ? 36 : 9) * (0.35f + 0.65f * M.sin(M.PI * Math.min(1, 0.18f + u))) * M.smooth(-0.02f, 0.10f, u);
                pts[i * 4 + 3] = k * (1 - u) * (band == 0 ? 1 : 0.8f);
            }
            gearSilk(g, n, band);
        }
        g.glow(v.sx(x, 0), v.sy(y - 4, 0), 90 * k, M.alpha(0x804CEBC4, k), true);
    }

    private void gearSilk(Gfx g, int n, int band) {
        silk.silk(g, pts, n, band == 0 ? 0xFF16D4BC : 0xFFFFFFFF, band == 0 ? 0xFF7A3CF4 : 0xFF6CE0FF);
    }

    Gear silk;

    private static final int BIRDS = 120;

    /** 一大群影鸦：前头密，后头拖得散，绕着圈子翻涌 */
    private void flock(Gfx g, View v) {
        float open = M.smooth(0.0f, 0.55f, t) * M.smooth(span + 0.1f, span - 0.45f, t), time = game.time;
        float cx = v.sx(x, 0), cy = v.sy(y + 40, 0);
        g.glow(cx, cy, 230, M.alpha(0x60502AA0, open), false);
        g.glow(cx + 20, cy, 80, M.alpha(0x90B090FF, open), false);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < BIRDS; i++) {
            float h0 = M.hash(i * 7 + 1), h1 = M.hash(i * 11 + 5), h2 = M.hash(i * 13 + 9), late = h0 * h0 * 60, a = i * 2.399f + time * (2.2f + 1.4f * h1), wide = (26 + 112 * h2 * h2 + 30 * h0) * (1 + 0.35f * M.sin(time * 2.3f + h0 * 5));
            float ex = pastX(late) + open * (M.cos(a) * wide * 1.25f + 60 * (1 - h0)), ey = pastY(late) + 40 + open * (M.sin(a) * wide * 0.72f + 26 * M.sin(time * 3.1f + h0 * 9));
            float depth = M.sin(a + 0.8f), k = (0.62f + 0.55f * h1) * (1 + 0.30f * depth) * 19 * (0.35f + 0.65f * open), flap = M.sin(time * (15 + 7 * h1) + i * 1.3f);
            float bx = v.sx(ex, 0), by = v.sy(ey, 0), rise = flap * k * 0.95f, tilt = M.cos(a) * 0.35f;
            int dark = depth > 0 ? 0xFF150C26 : 0xFF33235E, lit = depth > 0 ? 0xFF7A56DC : 0xFF5A44A0;
            m.push();
            m.at(bx, by, tilt, 1, 1);
            m.tri(k * 0.40f, -k * 0.06f, -k * 0.26f, 0, -k * 0.16f, -rise * 0.95f - k * 0.10f, lit); // 远翅
            m.tri(-k * 0.16f, -rise * 0.95f - k * 0.10f, -k * 0.18f, -rise * 0.35f, -k * 0.95f, -rise * 1.15f + k * 0.12f, lit);
            m.tri(-k * 1.0f, -k * 0.05f, k * 0.78f, -k * 0.05f, k * 0.12f, k * 0.20f, dark); // 身子和尾
            m.tri(-k * 1.0f, -k * 0.05f, -k * 0.55f, k * 0.08f, -k * 1.18f, k * 0.12f, dark);
            m.tri(k * 0.44f, 0, -k * 0.34f, k * 0.06f, k * 0.08f, -rise * 1.02f + k * 0.12f, dark); // 近翅：到肘，再到翅尖
            m.tri(k * 0.08f, -rise * 1.02f + k * 0.12f, -k * 0.22f, -rise * 0.36f + k * 0.10f, -k * 0.98f, -rise * 1.30f + k * 0.42f, dark);
            m.pop();
        }
        m.end();
        for (int i = 0; i < 9; i++) { // 其中几只眼里有光
            float h0 = M.hash(i * 7 + 1), a = i * 2.399f + time * (2.2f + 1.4f * M.hash(i * 11 + 5)), wide = 34 + 125 * M.hash(i * 13 + 9), late = h0 * h0 * 74;
            g.glow(v.sx(pastX(late) + open * (M.cos(a) * wide * 1.25f + 60 * (1 - h0)) + 10, 0), v.sy(pastY(late) + 41 + open * M.sin(a) * wide * 0.72f, 0), 7, M.alpha(0xFFE0D0FF, open), true);
        }
        if (game.rng.next() < 0.5f) game.motes.emit(Motes.PLUME, x + game.rng.range(-160, 60), y + 40 + game.rng.range(-90, 90), game.hero.vx * 0.3f, game.rng.range(-60, 90), game.rng.range(8, 15), 0.9f, game.rng.next() < 0.5f ? 0xFF2A1A48 : 0xFF7A5CD0);
    }

    // ---------------------------------------------------------------- 夜鳐

    static final float[] NIGHT = Form.skin(0.075f, 0.080f, 0.20f, 0.10f, 0.14f, 0.36f, 0.50f, 0.70f, 1.0f, 0.46f, 0.88f, 1.0f, 0.42f, 0.35f),
            PALE = Form.skin(0.34f, 0.40f, 0.62f, 0.55f, 0.62f, 0.85f, 0.7f, 0.8f, 1.0f, 0.60f, 0.95f, 1.0f, 0.2f, 0.4f);
    private static final int SPAN_N = 19, CHORD = 7;
    private final float[] fin = new float[SPAN_N * CHORD * 3], tail = new float[14 * 4];

    private void manta(Gfx g, View v, float leave) {
        float u = M.clamp((t - 2.9f) / 1.0f, 0, 1), come = M.smooth(0, 0.6f, t);
        float mx = leave > 0 ? x + leave * 900 : x, my = leave > 0 ? y + leave * leave * 500 : y - 500 * (1 - come);
        float sx = v.sx(mx, 0), sy = v.sy(my + 14, 0), beat = t * 4.6f;
        g.glow(sx - 20, sy + 6, 260, 0x603A6CFF, false);
        Form f = game.form.begin(g, sx, sy, 1.62f, game.time, NIGHT, PALE);
        f.melt = leave * 0.9f;
        f.turnZ(M.clamp(game.hero.vy / 1500, -0.35f, 0.35f) * (leave > 0 ? 0 : 1));
        f.turnX(0.50f + M.TAU * M.smooth(0.06f, 0.94f, u));
        f.turnY(-0.42f);
        for (int i = 0; i < SPAN_N; i++) {
            float s = i / (SPAN_N - 1f) * 2 - 1, a = Math.abs(s), front = 62 * (1 - (float) Math.pow(a, 1.7)) - 34 * a * a + 6 * M.sin(a * 9) * (a < 0.35f ? 1 : 0), rear = -56 + 52 * a - 26 * a * a - 20 * (float) Math.pow(a, 6);
            float wave = M.sin(beat - a * 1.9f) * (float) Math.pow(a, 1.35) * 52 + 10 * a, z = s * 132 * (1 - 0.10f * a * Math.abs(M.sin(beat - 1.2f)));
            for (int j = 0; j < CHORD; j++) {
                float w = j / (CHORD - 1f), hump = 17 * (1 - a) * (1 - a) * M.sin(M.PI * M.clamp(w * 0.92f + 0.04f, 0, 1));
                int o = (i * CHORD + j) * 3;
                fin[o] = M.lerp(front, rear, w);
                fin[o + 1] = wave + hump - 5 * w * M.sin(beat - a * 2 - 0.8f);
                fin[o + 2] = z;
            }
        }
        f.skin(0);
        f.sheet(fin, SPAN_N, CHORD, 0.24f, 0.24f, 0);
        for (int i = 0; i < SPAN_N; i++) for (int j = 0; j < CHORD; j++) { // 肚皮：浅色，比背上略小一圈，看得出厚薄
            int o = (i * CHORD + j) * 3;
            float a = Math.abs(i / (SPAN_N - 1f) * 2 - 1);
            fin[o] = fin[o] * 0.97f + 2;
            fin[o + 1] -= (9 * (1 - a) + 2.5f) * (0.4f + 0.6f * M.sin(M.PI * j / (CHORD - 1f)));
        }
        f.skin(1);
        f.sheet(fin, SPAN_N, CHORD, 0, 0, M.cos(0.50f + M.TAU * M.smooth(0.06f, 0.94f, u)) > 0 ? -30 : 30);
        f.skin(0);
        for (int s = -1; s <= 1; s += 2) { // 头前两片卷着的鳍
            f.bend(52, 3, s * 15, 76, 4, s * 25, 90, -10, s * 13, 7, 2, 6, 0.1f, 0.8f);
            f.skin(1);
            f.ball(48, 5, s * 24, 3.8f, 3.4f, 3.8f, 0.8f);
            f.skin(0);
        }
        f.skin(1);
        for (int k = 0; k < 6; k++) f.ball(26 - k * 15, 17 - Math.abs(k - 2) * 2.2f, 0, 2.6f, 1.6f, 2.6f, 0.8f); // 脊上一串灯
        f.skin(0);
        for (int i = 0; i < 14; i++) {
            float q = i / 13f;
            tail[i * 4] = -46 - 190 * q;
            tail[i * 4 + 1] = 4 + 24 * q * M.sin(beat * 0.7f - q * 4.4f);
            tail[i * 4 + 2] = 16 * q * M.sin(beat * 0.5f - q * 3);
            tail[i * 4 + 3] = 5 * (1 - q) + 0.7f;
        }
        f.tube(tail, 14, 0.1f, 1);
        f.end();
    }

    // ---------------------------------------------------------------- 影巨人

    private void giant(Gfx g, View v, float k) {
        if (k < 0.02f) return;
        Runner h = game.hero;
        float s = 3.05f, fx = v.sx(h.x, 0) - 150, ground = game.road.ground(h.x - 60, h.y + 40), fy = v.sy(ground > Road.NONE ? ground : game.footing, 0) + 14;
        float hx = v.sx(h.x, 0), hy = v.sy(h.y, 0);
        g.glow(fx + 40, fy - 250, 430, M.alpha(0x70401A90, k), false);
        g.save();
        g.translate(fx, fy);
        g.affine(s, 0, 0, s, 0, 0);
        g.translate(-hx, -hy);
        game.body.soul.lamp = 0.7f;
        game.body.mirage(g, v, h.rig, 0.90f * k);
        game.body.soul.lamp = 0;
        game.body.ember(g, v, h.rig, k);
        g.restore();
        if (game.rng.next() < 0.6f) game.fx.puff(h.x - 200 + game.rng.range(-120, 160), h.y + game.rng.range(0, 260), -200, 120, 34, 1.5f, 0.6f, 0.4f, Fx.VIOLET);
    }
}
