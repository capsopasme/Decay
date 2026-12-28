package io.github.capsopasme.decay.game;

/** 坐骑：捡到了就由它带着人飞一阵，什么拦路都撞得碎。开头和收尾都慢半拍，好让人看清楚 */
final class Ride implements Flock.Path {
    private final Skim game;
    final Flock flock = new Flock();
    int kind = -1;
    float t, span;
    private float x, y, x0, y0, base, beat;
    private int combo;

    /** 走过的路，给拖尾和鸟群跟着 */
    private static final int PAST = 240;
    private final float[] px = new float[PAST], py = new float[PAST];
    private int head;

    private static final float[] SPAN = {0, 5.6f, 6.4f, 6.8f, 7.5f, 6.2f, 5.8f};
    /** 镜天：那面镜子有多高（世界坐标）、脚底比人的根高出多少、步子迈到哪儿了、下一粒光屑摆在哪儿 */
    private float sky, sole = 40, root, gait, nextGlint;
    private final float[] stride = new float[Pose.COUNT];
    private static final float SKY = 410, DIVE_EVERY = 1.9f;

    Ride(Skim game) {
        this.game = game;
    }

    void clear() {
        kind = -1;
        t = 0;
        fade = 9;
        upright();
    }

    /** 镜天把重力倒过来了，下来的时候要倒回去 */
    private void upright() {
        if (game.body != null) game.body.robe.pull = game.body.lining.pull = 1;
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
        upright();
        if (k == Loot.GIANT) h.guard = 99;
        else h.board(k == Loot.MANTA ? Runner.FOLDED : k == Loot.RIBBON || k == Loot.COMET ? Runner.SURF : Runner.OPEN);
        if (k == Loot.GLASS) {
            sky = game.footing + SKY;
            root = y;
            sole = 40;
            gait = 0;
            nextGlint = x + 1100;
            Pose.run(0, 70, 0, 0, stride);
            h.stance = stride;
            h.roll = 180;
            game.body.robe.pull = game.body.lining.pull = -1;
            game.tune.play(Cue.MIRROR, 0);
        } else if (k == Loot.COMET) game.tune.play(Cue.COMET, 0);
        h.crouching = false;
        game.slow(0.20f, 0.46f);
        game.lens.rush(0.10f);
        game.lens.split(7);
        game.lens.wave(h.x, h.y + 70, 200, 30);
        game.scape.flashColor = M.mix(Gear.HUE[k], 0xFFFFFFFF, 0.6f);
        game.scape.flash = 0.35f;
        game.jolt(0.5f, 3);
        game.surge(1, -100, -500);
        if (k == Loot.FLOCK) {
            game.fx.burst(h.x, h.y + 70, 26, 620, 26, 0.6f);
            flock.begin(game.rng);
        }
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
        return kind == Loot.GIANT ? 0.62f : kind == Loot.GLASS ? 0.68f : kind == Loot.COMET ? 0.66f : 0.70f;
    }

    /** 镜天显出来几分 */
    float mirrored() {
        return kind == Loot.GLASS ? M.smooth(0, 0.5f, t) * M.smooth(span + 0.1f, span - 0.5f, t) : 0;
    }

    float skyline() {
        return sky;
    }

    /** 流星和镜天把天色压暗一点，自己的光才亮得起来 */
    float gloom() {
        if (kind == Loot.COMET) return 0.54f * M.smooth(0, 0.5f, t) * M.smooth(span + 0.1f, span - 0.6f, t);
        if (kind == Loot.GLASS) return 0.34f * M.smooth(0, 0.6f, t) * M.smooth(span + 0.1f, span - 0.6f, t);
        return 0;
    }

    float tilt() {
        if (kind == Loot.RIBBON) return -0.05f * M.sin(t * 2.1f);
        if (kind == Loot.MANTA) return 0.03f * M.sin(t * 1.4f);
        if (kind == Loot.COMET) return 0.035f * M.sin(M.TAU * t / DIVE_EVERY);
        return 0;
    }

    private static final float LOOP_AT = 2.3f, LOOP = 1.15f, LOOP_R = 190;

    /** 带着人走 */
    void move(float dt) {
        if (kind < 0) return;
        Runner h = game.hero;
        float ox = x, oy = y, g = game.road.hill(x + 200), v = h.pace * (kind == Loot.FLOCK ? 1.75f : kind == Loot.COMET ? 1.9f : 1.55f) * M.smooth(-0.1f, 0.5f, t);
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
            case Loot.GLASS:
                y = M.lerp(y0, sky, M.smooth(0.02f, 0.55f, t));
                break;
            case Loot.COMET: { // 一起一落地俯冲
                float c = 0.5f + 0.5f * M.cos(M.TAU * t / DIVE_EVERY);
                want = base + 46 + 340 * c * (float) Math.sqrt(c);
                y = M.lerp(y0 + 60 * M.sin(M.PI * M.clamp(t / 0.5f, 0, 1)), want, M.smooth(0.05f, 0.7f, t));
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
        else if (kind == Loot.GLASS) mirrorRun(h, dt);
        else if (kind == Loot.COMET) {
            h.stance = t % 1.4f < 0.7f ? Runner.SURF : Runner.CARVE;
            h.pitch = -M.clamp(dir, -52, 52) * 0.85f;
            h.stiff = 16;
        }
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

    /** 头下脚上地在镜面上跑：脚底正好踩着那条线，前头摆一串光屑 */
    private void mirrorRun(Runner h, float dt) {
        gait += dt * M.TAU * 2.7f;
        Pose.run(gait, 70, 0, 0, stride);
        h.stance = stride;
        h.stiff = 40;
        h.roll = 180;
        float top = Math.max(h.rig.y(Rig.AN_N), h.rig.y(Rig.AN_F)) - root; // 骨架是上一帧按 root 摆出来的
        if (t > 0.1f && top > 20) sole = M.approach(sole, top + 12 * Rig.S, 12, dt);
        h.y = y - sole;
        root = h.y;
        if (t < span - 1.4f) while (nextGlint < x + 1250) {
            float wave = M.sin(nextGlint * 0.012f);
            game.loot(Loot.GLINT, nextGlint, sky - 62 - 26 * Math.max(0, wave));
            nextGlint += 82;
        }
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
        if (kind == Loot.COMET) comet(dt, was);
        if (++head >= PAST) head = 0;
        px[head] = x;
        py[head] = y;
        if (kind == Loot.FLOCK && !game.bare) flock.step(dt, game.time, gather(), h.vx, h.vy);
        Motes m = game.motes;
        Rng r = game.rng;
        if (kind == Loot.RIBBON && r.next() < 0.6f) m.emit(Motes.GLOW, x + r.range(-40, 10), y + r.range(-8, 10), h.vx * 0.2f, r.range(-60, 120), r.range(3, 7), 0.7f, r.next() < 0.5f ? 0xFF6CF0D0 : 0xFFB48CFF);
        else if (kind == Loot.MANTA && r.next() < 0.5f) m.emit(Motes.GLOW, x + r.range(-230, -60), y + r.range(-60, 50), h.vx * 0.15f, r.range(-40, 40), r.range(3, 6), 0.9f, 0xFF8CC4FF);
        if (was < LOOP_AT && t >= LOOP_AT && kind == Loot.RIBBON || was < 2.9f && t >= 2.9f && kind == Loot.MANTA) {
            game.slow(0.55f, 0.45f);
            game.tune.play(Cue.WHOOSH, 1);
        }
    }

    /** 流星拖着火尾巴往下扎：扎到底那一下，周围的东西全震碎 */
    private void comet(float dt, float was) {
        Motes m = game.motes;
        Rng r = game.rng;
        Runner h = game.hero;
        for (int i = 0; i < 2; i++) if (r.next() < 0.7f) m.emit(Motes.SPARK, x + r.range(-30, 10), y + r.range(-20, 20), h.vx * 0.25f + r.range(-260, 80), r.range(-220, 260), r.range(3, 6), r.range(0.3f, 0.6f), r.next() < 0.5f ? 0xFFFFC870 : 0xFFFF7AB0);
        float a = was / DIVE_EVERY - 0.5f, b = t / DIVE_EVERY - 0.5f;
        if (was < 0.4f || Math.floor(a) == Math.floor(b)) return; // 还没到底
        for (Peril p : game.perils) if (p.live && p.brittle() && !p.back && p.x > x - 200 && p.x < x + 560) game.shatter(p, true);
        for (Mob mob : game.mobs) if (mob.live && mob.x > x - 160 && mob.x < x + 520) game.strike(mob, 36);
        if (game.boss() && Math.abs(game.titan.x - x) < 620) game.titan.hit(34, game.titan.x - 50, game.titan.y);
        m.ring(x + 40, y, 380, 0.5f, 18, h.vx * 0.9f, 0xFFFFC890);
        m.burst(Motes.SPARK, x + 20, y - 10, 34, 1100, h.vx * 0.9f, 5, 0.6f, 0xFFFFB060, 0xFFFFF0D0);
        game.lens.wave(x + 40, y, 340, 30);
        game.lens.split(6);
        game.jolt(0.55f, 2);
        game.tune.play(Cue.SHOCK, 1);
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
        upright();
        if (k == Loot.GIANT) h.guard = 1.4f;
        else {
            if (k == Loot.GLASS) h.roll = 0;
            h.alight(640);
        }
        game.slow(0.40f, 0.26f);
        game.surge(1, -100, 400);
        game.motes.ring(h.x, h.y + 60, 260, 0.5f, 14, h.vx, Gear.HUE[k]);
        game.motes.burst(k == Loot.FLOCK ? Motes.PLUME : Motes.GLOW, h.x, h.y + 60, 18, 520, h.vx * 0.8f, k == Loot.FLOCK ? 20 : 8, 0.9f, Gear.HUE[k], k == Loot.FLOCK ? 0xFF2A1A48 : 0xFFFFFFFF);
        game.tune.play(Cue.ALIGHT, 0);
    }

    void shift(float dx) {
        x += dx;
        x0 += dx;
        nextGlint += dx;
        for (int i = 0; i < PAST; i++) px[i] += dx;
    }

    /** 快到头了：鸟群往回聚 */
    private float gather() {
        return M.smooth(span - 0.65f, span - 0.08f, t);
    }

    @Override
    public float pastX(float back) { // back 是几步之前
        int i = (head - (int) back % PAST + PAST) % PAST;
        return px[i];
    }

    @Override
    public float pastY(float back) {
        int i = (head - (int) back % PAST + PAST) % PAST;
        return py[i];
    }

    // ---------------------------------------------------------------- 绘制

    private final float[] pts = new float[(AHEAD + BEHIND) * 4];

    void behind(Gfx g, View v) {
        if (kind == Loot.RIBBON) ribbon(g, v, 1);
        else if (kind < 0 && faded == Loot.RIBBON && fade < 0.5f) ribbon(g, v, 1 - fade * 2);
        else if (kind == Loot.MANTA) manta(g, v, 0);
        else if (kind < 0 && faded == Loot.MANTA && fade < 0.7f) manta(g, v, fade / 0.7f);
        else if (kind == Loot.GIANT) giant(g, v, M.smooth(0.05f, 0.5f, t) * M.smooth(span, span - 0.4f, t));
        else if (kind == Loot.GLASS) glass(g, v, M.smooth(0.0f, 0.5f, t), true);
        else if (kind < 0 && faded == Loot.GLASS && fade < 0.7f) glass(g, v, 1 - fade / 0.7f, false);
        else if (kind == Loot.COMET) {
            shower(g, gloom() / 0.54f);
            tails(g, v, M.smooth(0.05f, 0.35f, t));
        }
        else if (kind < 0 && faded == Loot.COMET && fade < 0.45f) tails(g, v, 1 - fade / 0.45f);
    }

    void front(Gfx g, View v) {
        if (kind == Loot.FLOCK) {
            float open = M.smooth(0.0f, 0.35f, t) * M.smooth(span + 0.05f, span - 0.12f, t);
            flock.draw(g, v, game.mesh, this, open, gather());
            if (game.rng.next() < 0.35f) game.motes.emit(Motes.PLUME, x + game.rng.range(-220, 60), y + 40 + game.rng.range(-90, 90), game.hero.vx * 0.3f, game.rng.range(-60, 90), game.rng.range(8, 14), 1.0f, game.rng.next() < 0.5f ? 0xFF241640 : 0xFF6A50B8);
        }
        if (kind == Loot.MANTA || kind < 0 && faded == Loot.MANTA && fade < 0.7f) fish(g, v, kind < 0 ? fade / 0.7f : 0);
        if (kind == Loot.COMET) star(g, v, M.smooth(0.05f, 0.35f, t));
    }

    // ---------------------------------------------------------------- 镜天

    /** 天上的一面水镜：镜面上头是另一片倒过来的天，有一弯月亮，还有他的倒影 */
    private void glass(Gfx g, View v, float k, boolean riding) {
        if (k < 0.02f) return;
        Runner h = game.hero;
        float time = game.time, line = v.sy(sky, 0), z = game.zoom, l = game.ox - game.ox / z - 120, r = game.ox + (game.width - game.ox) / z + 120; // 镜头拉远了，得铺过画面两边
        float mx = game.width * 0.74f, my = line - 190;
        float top = Math.min(line - 520, game.oy - game.oy / z - 80); // 一直铺到画面顶上，别留一道边
        Mesh m = game.mesh.begin(g);
        m.quad(l, top, r, top, r, line, l, line, M.alpha(0xFF0A0C3A, 0.66f * k), M.alpha(0xFF0A0C3A, 0.66f * k), M.alpha(0xFF3A58C0, 0.56f * k), M.alpha(0xFF3A58C0, 0.56f * k));
        m.quad(l, line, r, line, r, line + 34, l, line + 34, M.alpha(0xFF182868, 0.55f * k), M.alpha(0xFF182868, 0.55f * k), 0x00182868, 0x00182868);
        m.end();
        g.glow(mx, my, 210, M.alpha(0x80A8D8FF, k), true);
        m.begin(g); // 一弯月亮
        m.push();
        m.at(mx, my, 0.5f, 1, 1);
        m.arc(-12, 0, 56, 30, -1.55f, 1.55f, true, M.alpha(0xFFF4FAFF, k));
        m.pop();
        m.additive(true);
        for (int i = 0; i < 46; i++) { // 倒过来的天上稀稀的星
            float x = (M.hash(i * 17) * 2200 - (float) ((v.camX * 0.04) % 2200) + 4400) % 2200 - 200, y = line - 40 - 320 * M.hash(i * 7 + 2), tw = 0.55f + 0.45f * M.sin(time * 2.6f + i);
            Gem.twinkle(m, x, y, (3 + 6 * M.hash(i * 3)) * tw, 0, M.alpha(0xFFE8F4FF, k * tw));
        }
        for (int i = 0; i < 58; i++) { // 水光：一道道横着的碎亮，离镜面越近越密
            float d = M.hash(i * 5 + 1), span2 = r - l;
            float x = ((M.hash(i * 13) * span2 - (float) ((v.camX * (0.9f - 0.6f * d)) % span2)) % span2 + span2) % span2 + l;
            float y = line - 5 - d * d * 190, len = (30 + 90 * M.hash(i * 3)) * (1 - 0.5f * d), a = (0.35f + 0.3f * M.sin(time * 3 + i * 2.3f)) * (1 - d) * k;
            m.line(x - len / 2, y, x, y, 0.3f, 2.6f, 0x00BFE4FF, M.alpha(0xFFBFE4FF, a));
            m.line(x, y, x + len / 2, y, 2.6f, 0.3f, M.alpha(0xFFBFE4FF, a), 0x00BFE4FF);
        }
        float reveal = M.smooth(0, 0.45f, t) * (riding ? 1 : 0) + (riding ? 0 : 1), mid = v.sx(h.x, 0), reach = 120 + 2200 * reveal; // 镜面从脚下往两边铺开
        float a0 = Math.max(l, mid - reach), a1 = Math.min(r, mid + reach);
        m.quad(a0, line - 9, mid, line - 9, mid, line + 1, a0, line + 1, 0x008CD8FF, M.alpha(0xFF8CD8FF, 0.55f * k), M.alpha(0xFF8CD8FF, 0.55f * k), 0x008CD8FF);
        m.quad(mid, line - 9, a1, line - 9, a1, line + 1, mid, line + 1, M.alpha(0xFF8CD8FF, 0.55f * k), 0x008CD8FF, 0x008CD8FF, M.alpha(0xFF8CD8FF, 0.55f * k));
        m.line(a0, line, mid, line, 1, 4.4f, 0x00FFFFFF, M.alpha(0xFFFFFFFF, k));
        m.line(mid, line, a1, line, 4.4f, 1, M.alpha(0xFFFFFFFF, k), 0x00FFFFFF);
        if (riding && t > 0.4f) for (int i = 0; i < 4; i++) { // 脚下一圈圈水纹往后淌
            float u = (time * 2.3f + i / 4f) % 1;
            m.push();
            m.at(mid - 170 * u, line, 0, 1, 0.20f);
            m.arc(0, 0, 14 + 110 * u, 9 * (1 - u) + 0.6f, 0, M.TAU, false, M.alpha(0xFFE0F6FF, k * (1 - u)));
            m.pop();
        }
        m.end();
        if (riding) {
            g.save(); // 他的倒影：在镜子那一边是正着的
            g.translate(0, line);
            g.affine(1, 0, 0, -0.92f, 0, 0);
            g.translate(0, -line);
            game.body.mirage(g, v, h.rig, 0.36f * k);
            g.restore();
            g.glow(mid, line, 130, M.alpha(0x909CE8FF, k), true);
        }
    }

    // ---------------------------------------------------------------- 流星

    /** 三股火尾：里头白金、中间橙红、外头紫蓝 */
    private void tails(Gfx g, View v, float k) {
        if (k < 0.02f) return;
        tail(g, v, k * 0.55f, 104, 0, 0, 56, 0xFFFF5A8C, 0xFF2A1A90);
        tail(g, v, k, 54, 8, 0, 48, 0xFFFFB050, 0xFFE83A80);
        tail(g, v, k, 24, 22, 2.1f, 36, 0xFFFFF4D0, 0xFFFF8A40);
        tail(g, v, k * 0.9f, 9, 40, 4.2f, 44, 0xFFC8F0FF, 0xFF6A60FF);
    }

    private void tail(Gfx g, View v, float k, float half, float amp, float turn, int n, int c0, int c1) {
        float time = game.time;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1f), back = i * 3.6f, wob = amp * M.sin(time * 9 - i * 0.33f + turn) * M.smooth(0, 0.25f, u);
            pts[i * 4] = v.sx(pastX(back) + 30 * (1 - u), 0);
            pts[i * 4 + 1] = v.sy(pastY(back) - 6 + wob, 0);
            pts[i * 4 + 2] = half * (1 - u * 0.86f) * (0.55f + 0.45f * M.smooth(0, 0.08f, u)) * (0.92f + 0.08f * M.sin(time * 23 - i + turn));
            pts[i * 4 + 3] = k * (1 - u);
        }
        silk.silk(g, pts, n, c0, c1);
    }

    /** 天上跟着落的一阵小流星 */
    private void shower(Gfx g, float k) {
        if (k < 0.02f) return;
        float z = game.zoom, l = game.ox - game.ox / z, top = game.oy - game.oy / z, wide = game.width / z;
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 9; i++) {
            float life = 1.3f + 1.5f * M.hash(i * 11 + 1), at = game.time / life + M.hash(i * 7);
            int turn = (int) at;
            float u = (at - turn) * life / 0.62f; // 一颗只亮 0.62 秒
            if (u >= 1) continue;
            float x = l + wide * (0.15f + 0.95f * M.hash(i * 31 + turn * 13)), y = top + 40 + 250 * M.hash(i * 17 + turn * 5), far = 0.5f + 0.5f * M.hash(i * 3 + turn);
            float hx = x - 520 * u * far, hy = y + 215 * u * far, a = k * far * M.sin(M.PI * u), len = 190 * far * Math.min(1, u * 3);
            m.line(hx + len * 0.924f, hy - len * 0.382f, hx, hy, 0.2f, 3.4f * far, 0x00FF9AC8, M.alpha(0xFFFFE8D0, a));
            Gem.twinkle(m, hx, hy, 14 * far, 0, M.alpha(0xFFFFFFFF, a));
        }
        for (int i = 0; i < 40; i++) { // 稀稀的星
            float x = l + wide * M.hash(i * 19 + 3), y = top + 330 * M.hash(i * 23 + 9), tw = 0.5f + 0.5f * M.sin(game.time * 2.2f + i * 1.7f);
            Gem.twinkle(m, x, y, (3 + 4 * M.hash(i * 5)) * tw, 0, M.alpha(0xFFE8ECFF, k * tw * 0.9f));
        }
        m.end();
    }

    /** 脚下那颗星 */
    private void star(Gfx g, View v, float k) {
        if (k < 0.02f) return;
        float time = game.time, sx = v.sx(x + 34, 0), sy = v.sy(y - 8, 0);
        g.glow(sx, sy, 260 * k, M.alpha(0x80FF7A58, k), true);
        g.glow(sx, sy, 92 * k, M.alpha(0xF0FFD890, k), true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 6; i++) { // 绕着星核转的几粒碎晶
            float a = time * 5 + i * M.TAU / 6, ex = sx + M.cos(a) * 46, ey = sy + M.sin(a) * 16;
            Gem.crystal(m, ex - 9, ey + 5, ex + 9, ey - 5, 5, true, i, Gem.AMBER);
        }
        m.additive(true);
        Gem.twinkle(m, sx, sy, 128 * k, time * 1.7f, M.alpha(0xFFFFF0D0, k));
        Gem.twinkle(m, sx, sy, 76 * k, -time * 2.3f + 0.8f, M.alpha(0xFFFFFFFF, k));
        m.additive(false);
        m.disc(sx, sy, 20 * k, 0xFFFFFFFF);
        m.end();
    }

    private static final int AHEAD = 8, BEHIND = 52;

    /** 踏光：三股拧在一起的极光绸，脚下荡开一圈圈涟漪，绸上流着碎星 */
    private void ribbon(Gfx g, View v, float k) {
        float time = game.time;
        strand(g, v, k * 0.42f, 74, 0, 0, 0xFF1CD8C8, 0xFF5A2CE0); // 底下一层薄薄的光晕
        strand(g, v, k * 0.80f, 27, 16, M.PI, 0xFF2A4AC8, 0xFF1C0C5A); // 垫一股深的，亮的几股在晴天里才跳得出来
        strand(g, v, k, 29, 27, 0, 0xFF12E8C4, 0xFF6A28F0);
        strand(g, v, k, 15, 34, M.TAU / 3, 0xFFE8FFFF, 0xFF2A90FF);
        strand(g, v, k * 0.95f, 11, 40, 2 * M.TAU / 3, 0xFFFFC0F0, 0xFF9A40FF);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 3; i++) { // 脚下的涟漪
            float u = (time * 2.2f + i / 3f) % 1;
            m.push();
            m.at(v.sx(x + 8, 0), v.sy(y - 8, 0), 0, 1, 0.26f);
            m.arc(0, 0, 18 + 86 * u, 6 * (1 - u) + 0.5f, 0, M.TAU, false, M.alpha(0xFFBFFFF0, k * (1 - u) * 0.8f));
            m.pop();
        }
        for (int j = 0; j < 16; j++) { // 绸上的碎星顺流往后淌
            float u = (j / 16f + time * 0.55f) % 1, back = u * BEHIND * 3.4f, wob = 26 * M.sin(time * 5 - u * 16 + j * 2.1f) * M.smooth(0, 0.2f, u);
            float tw = M.sin(M.PI * ((time * 1.7f + M.hash(j * 9)) % 1));
            Gem.twinkle(m, v.sx(pastX(back), 0), v.sy(pastY(back) - 8 + wob, 0), (7 + 9 * M.hash(j * 3)) * tw * k * (1 - u * 0.6f), j, M.alpha(j % 3 == 0 ? 0xFFFFE8FF : 0xFFC8FFF4, k * (1 - u)));
        }
        m.end();
        g.glow(v.sx(x + 30, 0), v.sy(y - 4, 0), 110 * k, M.alpha(0x904CEBC4, k), true);
        g.glow(v.sx(x + 30, 0), v.sy(y - 4, 0), 34 * k, M.alpha(0xE0FFFFFF, k), true);
    }

    /** 一股绸：amp 是绕着中线拧的幅度，turn 是它在这一拧里排第几 */
    private void strand(Gfx g, View v, float k, float half, float amp, float turn, int c0, int c1) {
        float time = game.time;
        int n = AHEAD + BEHIND;
        for (int i = 0; i < n; i++) {
            float ax, ay, u;
            if (i < AHEAD) { // 脚前头探出去的一小截，往上卷
                float q = (AHEAD - i) / (float) AHEAD;
                ax = x + 24 + 150 * q;
                ay = y + 46 * q * q * (0.7f + 0.3f * M.sin(time * 3 + turn));
                u = 0;
                float wob = amp * 0.4f * q * M.sin(time * 6 + q * 3 + turn);
                pts[i * 4 + 2] = half * (1 - q) * 0.9f + 0.6f;
                pts[i * 4 + 3] = k * (1 - q * 0.8f);
                pts[i * 4] = v.sx(ax, 0);
                pts[i * 4 + 1] = v.sy(ay - 8 + wob, 0);
                continue;
            }
            int j = i - AHEAD;
            float back = j * 3.4f;
            u = j / (BEHIND - 1f);
            float wob = amp * M.sin(time * 5 - j * 0.27f + turn) * M.smooth(0, 0.16f, u) + 9 * M.sin(time * 2.4f - j * 0.12f + turn * 2) * u;
            ax = pastX(back);
            ay = pastY(back);
            pts[i * 4] = v.sx(ax, 0);
            pts[i * 4 + 1] = v.sy(ay - 8 + wob, 0);
            pts[i * 4 + 2] = half * (0.45f + 0.55f * M.sin(M.PI * Math.min(1, 0.22f + u))) * (amp > 0 ? 0.72f + 0.28f * Math.abs(M.cos(time * 5 - j * 0.27f + turn)) : 1);
            pts[i * 4 + 3] = k * (1 - u);
        }
        silk.silk(g, pts, n, c0, c1);
    }

    Gear silk;

    // ---------------------------------------------------------------- 夜鳐

    static final float[] NIGHT = Form.skin(0.075f, 0.080f, 0.20f, 0.10f, 0.14f, 0.36f, 0.50f, 0.70f, 1.0f, 0.46f, 0.88f, 1.0f, 0.42f, 0.35f),
            PALE = Form.skin(0.34f, 0.40f, 0.62f, 0.55f, 0.62f, 0.85f, 0.7f, 0.8f, 1.0f, 0.60f, 0.95f, 1.0f, 0.2f, 0.4f);
    private static final int SPAN_N = 19, CHORD = 7;
    private final float[] fin = new float[SPAN_N * CHORD * 3], tail = new float[14 * 4];

    private void manta(Gfx g, View v, float leave) {
        float u = M.clamp((t - 2.9f) / 1.0f, 0, 1), come = M.smooth(0, 0.6f, t);
        float mx = leave > 0 ? x + leave * 900 : x, my = leave > 0 ? y + leave * leave * 500 : y - 500 * (1 - come);
        float sx = v.sx(mx, 0), sy = v.sy(my + 14, 0), beat = t * 4.6f;
        g.glow(sx - 20, sy + 6, 340, 0x703A6CFF, false);
        for (int tip = -1; tip <= 1; tip += 2) if (tipX[(tip + 1) / 2] != 0) trail(g, v, tipX[(tip + 1) / 2], tipY[(tip + 1) / 2], tip < 0 ? 0.55f : 1, leave); // 翼尖拖两道光
        Form f = game.form.begin(g, sx, sy, BIG, game.time, NIGHT, PALE);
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
        // 背上的星图和两只翼尖落在画面哪儿
        for (int s = 0; s < STARS.length; s++) {
            int o = (STARS[s][0] * CHORD + STARS[s][1]) * 3;
            float a = Math.abs(STARS[s][0] / (SPAN_N - 1f) * 2 - 1), hump = 17 * (1 - a) * (1 - a) * M.sin(M.PI * M.clamp(STARS[s][1] / (CHORD - 1f) * 0.92f + 0.04f, 0, 1));
            float zz = (STARS[s][0] / (SPAN_N - 1f) * 2 - 1) * 132 * (1 - 0.10f * a * Math.abs(M.sin(beat - 1.2f)));
            float wave = M.sin(beat - a * 1.9f) * (float) Math.pow(a, 1.35) * 52 + 10 * a, front = 62 * (1 - (float) Math.pow(a, 1.7)) - 34 * a * a, rear = -56 + 52 * a - 26 * a * a - 20 * (float) Math.pow(a, 6), w = STARS[s][1] / (CHORD - 1f);
            float px = M.lerp(front, rear, w), py = wave + hump + 4;
            starX[s] = f.sx(px, py, zz);
            starY[s] = f.sy(px, py, zz);
        }
        for (int k2 = 0; k2 < 2; k2++) {
            float ss = k2 == 0 ? -1 : 1, wave = M.sin(beat - 1.9f) * 52 + 10, zz = ss * 132 * (1 - 0.10f * Math.abs(M.sin(beat - 1.2f)));
            float ex = f.sx(-10, wave, zz), ey = f.sy(-10, wave, zz);
            tipX[k2] = leave > 0 ? 0 : (ex - v.sx(mx, 0)) / 1;
            tipY[k2] = leave > 0 ? 0 : (ey - v.sy(my, 0));
        }
        f.end();
        constellation(g, leave);
    }

    private static final float BIG = 2.1f;
    /** 星图：翼上几处（展向第几排，弦向第几列） */
    private static final int[][] STARS = {{3, 2}, {5, 4}, {7, 2}, {9, 3}, {11, 2}, {13, 4}, {15, 2}, {8, 5}, {10, 5}};
    private static final int[][] LINKS = {{0, 1}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {3, 7}, {7, 8}, {8, 4}};
    private final float[] starX = new float[STARS.length], starY = new float[STARS.length], tipX = new float[2], tipY = new float[2];
    private final float[] ribbonPts = new float[24 * 4];

    private void constellation(Gfx g, float leave) {
        float show = M.smooth(0.4f, 1.1f, t) * (1 - leave);
        if (show < 0.02f) return;
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int[] l : LINKS) m.line(starX[l[0]], starY[l[0]], starX[l[1]], starY[l[1]], 1.5f, M.alpha(0xFF9CD8FF, 0.55f * show));
        for (int i = 0; i < STARS.length; i++) {
            float tw = 0.65f + 0.35f * M.sin(game.time * 3 + i * 1.9f);
            Gem.twinkle(m, starX[i], starY[i], (7 + (i % 3) * 3) * tw, 0, M.alpha(0xFFFFFFFF, show));
        }
        m.end();
        for (int i = 0; i < STARS.length; i++) g.glow(starX[i], starY[i], 11, M.alpha(0xC08CD0FF, show), true);
    }

    /** 从翼尖拖出去的一道光绸；off 是翼尖相对鳐身的画面偏移 */
    private void trail(Gfx g, View v, float offX, float offY, float k, float leave) {
        float a = M.smooth(0.35f, 1.0f, t) * (1 - leave) * k;
        if (a < 0.02f) return;
        int n = 24;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1f), back = u * 70;
            ribbonPts[i * 4] = v.sx(pastX(back), 0) + offX - 40 * u;
            ribbonPts[i * 4 + 1] = v.sy(pastY(back), 0) + offY * (1 - 0.3f * u) + 7 * M.sin(game.time * 5 - i * 0.45f) * u;
            ribbonPts[i * 4 + 2] = 7 * (1 - u) + 0.6f;
            ribbonPts[i * 4 + 3] = a * (1 - u);
        }
        silk.silk(g, ribbonPts, n, 0xFF9CE4FF, 0xFF5A48E0);
    }

    /** 跟着鳐游的一小群发光的鱼 */
    private void fish(Gfx g, View v, float leave) {
        float come = M.smooth(0.3f, 1.3f, t) * (1 - leave), time = game.time;
        if (come < 0.02f) return;
        Mesh m = game.mesh;
        for (int i = 0; i < 14; i++) {
            float h = M.hash(i * 17 + 3), h2 = M.hash(i * 31 + 7), size = 15 + 15 * h;
            float back = 8 + 58 * h2;
            float fx = pastX(back) - 60 - 210 * h2 + 34 * M.sin(time * 1.3f + i * 2.4f), fy = pastY(back) + 130 * (M.hash(i * 11) - 0.35f) + 24 * M.sin(time * 2.1f + i * 1.7f) - 200 * (1 - come);
            float sx = v.sx(fx, 0), sy = v.sy(fy, 0), tilt = 0.25f * M.cos(time * 2.1f + i * 1.7f), flick = M.sin(time * 11 + i * 2.2f);
            int body = i % 3 == 0 ? 0xFFC8B0FF : 0xFF9CE8FF;
            g.glow(sx, sy, size * 2.6f, M.alpha(body, 0.45f * come), true);
            m.begin(g);
            m.push();
            m.at(sx, sy, -tilt, 1, 1);
            m.oval(size * 0.12f, 0, size * 0.82f, size * 0.33f, M.alpha(body, 0.95f * come), M.alpha(M.mix(body, 0xFF3A40B0, 0.6f), 0.95f * come));
            float wag = flick * size * 0.28f;
            m.tri(-size * 0.52f, 0, -size * 1.45f, -size * 0.48f + wag, -size * 1.05f, wag * 0.7f, M.alpha(body, 0.75f * come));
            m.tri(-size * 0.52f, 0, -size * 1.45f, size * 0.48f + wag, -size * 1.05f, wag * 0.7f, M.alpha(body, 0.6f * come));
            m.tri(size * 0.30f, -size * 0.24f, -size * 0.34f, -size * 0.62f, -size * 0.24f, -size * 0.18f, M.alpha(body, 0.7f * come)); // 背鳍
            m.disc(size * 0.55f, -size * 0.07f, size * 0.08f + 0.8f, M.alpha(0xFFFFFFFF, come));
            m.pop();
            m.end();
        }
    }

    // ---------------------------------------------------------------- 影巨人

    private void giant(Gfx g, View v, float k) {
        if (k < 0.02f) return;
        Runner h = game.hero;
        float s = 3.05f, fx = v.sx(h.x, 0) - 150, ground = game.road.ground(h.x - 60, h.y + 40), fy = v.sy(ground > Road.NONE ? ground : game.footing, 0) + 14;
        float hx = v.sx(h.x, 0), hy = v.sy(h.y, 0), time = game.time, hit = M.clamp(beat / 0.52f, 0, 1); // hit：刚抡下去那一下是 1
        float[] e = game.body.eyePos(h.rig);
        float cx = fx + s * (v.sx(e[0], 0) - hx) - 40, cy = fy + s * (v.sy(e[1], 0) - hy) - 18;
        eclipse(g, cx, cy, k, hit);
        g.glow(fx + 40, fy - 250, 430, M.alpha(0x70401A90, k), false);
        shards(g, fx + 30, fy - 150, k, false);
        g.save();
        g.translate(fx, fy);
        g.affine(s, 0, 0, s, 0, 0);
        g.translate(-hx, -hy);
        game.body.soul.lamp = 0.7f;
        game.body.mirage(g, v, h.rig, 0.92f * k);
        game.body.soul.lamp = 0;
        game.body.ember(g, v, h.rig, k);
        g.restore();
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 9; i++) { // 脚下是一团往上舔的墨焰
            float q = M.hash(i * 13 + 5), bx = fx - 170 + i * 40 + 14 * M.sin(time * 2 + i), tall = (50 + 90 * q) * (0.75f + 0.25f * M.sin(time * 6 + i * 2.1f)) * k;
            float lean = -36 - 40 * q + 14 * M.sin(time * 4.3f + i);
            m.haze(bx + lean * 0.3f, fy - tall * 0.25f, 46, tall * 0.62f, M.alpha(0xFF241050, 0.55f * k));
            m.bend(bx, fy + 2, bx - 4, fy - tall * 0.55f, bx + lean, fy - tall, 15, 0, M.alpha(0xFF5A30B8, 0.30f * k));
        }
        if (hit > 0.05f) { // 抡下去，地上荡开一圈
            float u = 1 - hit;
            m.additive(true);
            m.push();
            m.at(fx + 260, fy, 0, 1, 0.2f);
            m.arc(0, 0, 70 + 360 * u, 16 * (1 - u) + 1, 0, M.TAU, false, M.alpha(0xFFC8A8FF, hit * k));
            m.arc(0, 0, 40 + 250 * u, 7 * (1 - u) + 1, 0, M.TAU, false, M.alpha(0xFFFFFFFF, hit * k * 0.7f));
            m.pop();
            m.additive(false);
        }
        m.end();
        shards(g, fx + 30, fy - 150, k, true);
        if (game.rng.next() < 0.6f) game.fx.puff(h.x - 200 + game.rng.range(-120, 160), h.y + game.rng.range(0, 260), -200, 120, 34, 1.5f, 0.6f, 0.4f, Fx.VIOLET);
    }

    /** 巨人脑后的一轮黑日：细环、缓缓转的刻度和三弯月牙 */
    private void eclipse(Gfx g, float x, float y, float k, float hit) {
        float time = game.time, grow = 1.38f * (0.6f + 0.4f * M.smooth(0.05f, 0.9f, t)) * (1 + 0.06f * hit);
        g.glow(x, y, 215 * grow, M.alpha(0x8A8A50FF, k), false);
        g.glow(x, y, 120 * grow, M.alpha(0x70E0C8FF, k), true);
        Mesh m = game.mesh.begin(g);
        m.disc(x, y, 68 * grow, M.alpha(0xD8140826, k));
        m.additive(true);
        m.arc(x, y, 72 * grow, 5.5f + 4 * hit, 0, M.TAU, false, M.alpha(0xFFE4D4FF, 0.90f * k));
        m.arc(x, y, 104 * grow, 1.6f, 0, M.TAU, false, M.alpha(0xFFB89CFF, 0.55f * k));
        for (int i = 0; i < 3; i++) m.arc(x, y, 88 * grow, 7, time * 0.7f + i * M.TAU / 3, time * 0.7f + i * M.TAU / 3 + 1.25f, true, M.alpha(0xFFC8A8FF, 0.75f * k));
        for (int i = 0; i < 24; i++) {
            float a = -time * 0.35f + i * M.TAU / 24, r0 = 110 * grow, r1 = (i % 3 == 0 ? 132 : 119) * grow;
            m.line(x + M.cos(a) * r0, y + M.sin(a) * r0, x + M.cos(a) * r1, y + M.sin(a) * r1, i % 3 == 0 ? 2.6f : 1.4f, M.alpha(0xFFCDB4FF, (i % 3 == 0 ? 0.8f : 0.45f) * k));
        }
        for (int i = 0; i < 4; i++) {
            float a = -time * 0.35f + i * M.TAU / 4;
            Gem.twinkle(m, x + M.cos(a) * 144 * grow, y + M.sin(a) * 144 * grow, 11 + 6 * hit, 0, M.alpha(0xFFFFFFFF, 0.8f * k));
        }
        m.end();
    }

    /** 绕着巨人转的几片黑晶；front 是转到身前的那一半 */
    private void shards(Gfx g, float x, float y, float k, boolean front) {
        float time = game.time, come = M.smooth(0.2f, 0.9f, t);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 10; i++) {
            float a = time * 0.85f + i * M.TAU / 10, deep = M.sin(a);
            if (deep >= 0 != front) continue;
            float q = M.hash(i * 7 + 2), wide = (230 + 70 * q) * (2 - come);
            float px = x + M.cos(a) * wide, py = y + deep * 52 + (M.hash(i * 3 + 1) - 0.5f) * 250 + 9 * M.sin(time * 2 + i);
            float len = (22 + 24 * q) * (1 + 0.28f * deep) * come, lean = 0.35f * M.sin(time + i * 1.7f);
            float ux = M.sin(lean) * len, uy = -M.cos(lean) * len;
            Gem.edge(m, px - ux, py - uy, px + ux, py + uy, len * 0.30f, true, i, M.alpha(0xFF14062E, k), 2.5f);
            Gem.crystal(m, px - ux, py - uy, px + ux, py + uy, len * 0.30f, true, i, Gem.VIOLET);
        }
        m.end();
        for (int i = 0; i < 10; i++) {
            float a = time * 0.85f + i * M.TAU / 10;
            if (M.sin(a) >= 0 != front) continue;
            float q = M.hash(i * 7 + 2), wide = (230 + 70 * q) * (2 - come);
            g.glow(x + M.cos(a) * wide, y + M.sin(a) * 52 + (M.hash(i * 3 + 1) - 0.5f) * 250, 26, M.alpha(0x708A5CFF, k * come), true);
        }
    }
}
