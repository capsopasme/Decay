package io.github.capsopasme.decay.game;

/** 手上的本事：影刃、四样能捡的技能、头目战里才有的大招 */
final class Knack {
    private final Skim game;

    /** 手里那样技能和还能用几回 */
    int held = -1, charges;
    static final int[] USES = {2, 1, 1, 2};
    float usedAge = 9, gotAge = 9;

    private float stillLeft, twinLeft, twinRest;
    private int twinLives;
    private float riftX = Road.NONE, riftEnd, riftAge;
    private static final int TEETH = 40;
    private final float[] toothX = new float[TEETH], toothAge = new float[TEETH];
    private int nextTooth;

    Knack(Skim game) {
        this.game = game;
        for (int i = 0; i < SHOTS; i++) shots[i] = new Shot();
        clear();
    }

    void clear() {
        held = -1;
        charges = 0;
        stillLeft = twinLeft = 0;
        riftX = Road.NONE;
        rite = -1;
        for (Shot s : shots) s.live = false;
        java.util.Arrays.fill(toothAge, 9);
    }

    boolean ready() {
        return held >= 0 && charges > 0 && game.phase == Skim.PLAY && rite < 0;
    }

    void take(int kind) {
        int use = USES[kind - Loot.FAN];
        charges = held == kind ? Math.min(use + 2, charges + use) : use;
        held = kind;
        gotAge = 0;
    }

    boolean still() {
        return stillLeft > 0;
    }

    /** 分身替他挨一下 */
    boolean guarded() {
        if (twinLeft <= 0 || twinLives <= 0) return false;
        twinLives--;
        Runner h = game.hero;
        game.fx.burst(h.x - 70, h.y + 60, 18, 460, 20, 0.9f);
        if (twinLives == 0) twinLeft = Math.min(twinLeft, 0.25f);
        return true;
    }

    void use() {
        if (!ready()) return;
        Runner h = game.hero;
        usedAge = 0;
        int k = held;
        if (--charges <= 0) held = -1;
        game.jolt(0.35f, 2);
        game.lens.rush(0.05f);
        game.surge(1, -200, 200);
        game.shine(0.9f, 0.6f, -0.4f);
        switch (k) {
            case Loot.FAN:
                h.toss();
                for (int i = 0; i < 11; i++) {
                    Shot s = toss(h.x + 20, h.y + 80, (i - 5) * 0.22f, 2);
                    if (s != null) {
                        s.home = true;
                        s.big = true;
                    }
                }
                game.motes.ring(h.x + 30, h.y + 80, 210, 0.35f, 12, h.vx, 0xFFB89CFF);
                game.tune.play(Cue.THROW, 1);
                break;
            case Loot.STILL:
                stillLeft = 3.4f;
                game.lens.wave(h.x, h.y + 70, 420, 46);
                game.lens.split(9);
                game.motes.ring(h.x, h.y + 70, 1100, 0.7f, 22, h.vx, 0xFFE0ECFF);
                game.slow(0.2f, 0.25f);
                game.tune.play(Cue.FREEZE, 0);
                break;
            case Loot.TWIN:
                twinLeft = 9;
                twinLives = 2;
                twinRest = 0.4f;
                game.fx.shed(game.body, h.rig, 0xFFD0A0FF);
                game.fx.burst(h.x, h.y + 60, 22, 560, 22, 0.8f);
                game.tune.play(Cue.SKILL, 1);
                break;
            default:
                riftX = h.x + 60;
                riftEnd = h.x + 1650;
                riftAge = 0;
                h.guard = Math.max(h.guard, 0.5f);
                game.jolt(0.8f, 3);
                game.tune.play(Cue.RIFT, 0);
        }
    }

    // ---------------------------------------------------------------- 影刃

    private static final int SHOTS = 64;

    static final class Shot {
        float x, y, vx, vy, age;
        int hurt;
        boolean live, home, big, wave;
        Peril prey;
    }

    private final Shot[] shots = new Shot[SHOTS];

    /** angle 是往上偏多少 */
    Shot toss(float x, float y, float angle, int hurt) {
        for (Shot s : shots) {
            if (s.live) continue;
            s.live = true;
            s.x = x;
            s.y = y;
            s.age = 0;
            s.hurt = hurt;
            s.home = s.big = s.wave = false;
            s.prey = null;
            float v = 1750;
            if (angle == 0 && game.boss()) angle = (float) Math.atan2(game.titan.y - y, Math.max(120, game.titan.x - x));
            s.vx = M.cos(angle) * v;
            s.vy = M.sin(angle) * v;
            return s;
        }
        return null;
    }

    /** 头目战里那一刀脱手飞出去：一弯刃光，路上的火弹一并斩碎 */
    void wave(float x, float y) {
        Shot s = toss(x, y, 0, 5);
        if (s == null) return;
        s.wave = true;
        game.motes.ring(x, y, 130, 0.25f, 9, game.hero.vx, 0xFFD8C4FF);
    }

    private void shots(float dt) {
        Runner h = game.hero;
        for (Shot s : shots) {
            if (!s.live) continue;
            s.age += dt;
            if (s.home && s.age > 0.10f) seek(s, dt);
            s.x += (s.vx + h.pace) * dt;
            s.y += s.vy * dt;
            if (s.age > 1.3f || s.x > h.x + 2000 || s.y < game.road.hill(s.x) - 6) {
                s.live = false;
                continue;
            }
            for (Mob m : game.mobs) if (m.live && Math.abs(m.x - s.x) < 46 && Math.abs(m.midY() - s.y) < (m.elite() ? 130 : 52)) {
                s.live = false;
                game.strike(m, s.big ? 1 : 1);
                break;
            }
            if (!s.live) continue;
            if (game.boss() && game.titan.touch(s.x, s.y)) {
                s.live = false;
                game.titan.hit(s.hurt, s.x, s.y);
                continue;
            }
            if (s.wave) for (Peril p : game.perils) if (p.live && p.kind == Peril.FIRE && !p.back && M.hypot(p.x - s.x, p.y - s.y) < 110) game.shatter(p, true);
            if (s.big) for (Peril p : game.perils) if (p.live && p.brittle() && !p.back && Math.abs(p.x - s.x) < 60 && Math.abs(center(p) - s.y) < 80) {
                s.live = false;
                game.shatter(p, true);
                break;
            }
        }
    }

    private static float center(Peril p) {
        return p.kind == Peril.THORN ? p.y + 30 : p.kind == Peril.GATE ? p.y + 100 : p.kind == Peril.BALL ? p.y - Peril.CHAIN * M.cos(p.angle(0)) : p.y;
    }

    /** 追着最近的跑 */
    private void seek(Shot s, float dt) {
        float bx = 0, by = 0, best = 1e9f, cost;
        if (game.boss()) {
            bx = game.titan.x;
            by = game.titan.y + 60 * M.sin(s.age * 9 + s.vy);
            best = 0;
        }
        for (Mob m : game.mobs) if (m.live && m.x > s.x - 40 && (cost = m.x - s.x) < best) {
            best = cost;
            bx = m.x;
            by = m.midY();
        }
        for (Peril p : game.perils) if (p.live && p.brittle() && !p.back && p.x > s.x && p.x < game.hero.x + 1500 && (cost = p.x - s.x + 200 + 340 * M.hash(System.identityHashCode(p) + System.identityHashCode(s))) < best) {
            best = cost;
            bx = p.x;
            by = center(p);
        }
        if (best > 1e8f) return;
        float dx = bx - s.x, dy = by - s.y, d = M.hypot(dx, dy) + 1, v = 1750, k = 1 - (float) Math.exp(-11 * dt);
        s.vx += (dx / d * v - s.vx) * k;
        s.vy += (dy / d * v - s.vy) * k;
    }

    // ---------------------------------------------------------------- 大招：夜落星沉

    /** 演到第几秒；-1 是没在演 */
    float rite = -1;
    private float dark, riteX, riteY;
    private int fallen;
    static final int STARS = 46;
    private static final float RISE = 0.75f, HANG = 1.75f, END = 3.5f;

    void charge() {
        if (!game.boss() && game.phase == Skim.PLAY && !game.titan.live) return;
        Runner h = game.hero;
        if (game.ride.kind >= 0) return;
        rite = 0;
        fallen = 0;
        riteX = h.x;
        riteY = h.y;
        h.board(Pose.ULT_RISE);
        h.stiff = 10;
        for (Peril p : game.perils) if (p.live && p.kind >= Peril.FIRE) p.live = false;
        game.slow(0.45f, 0.5f);
        game.lens.rush(0.12f);
        game.jolt(0.5f, 3);
        game.surge(1, 0, -600);
        game.tune.play(Cue.RITE, 0);
    }

    float zoom(float z) {
        return rite < RISE ? 0.92f : rite < HANG ? 0.70f : 0.66f;
    }

    private final float[] stance = new float[Pose.COUNT];

    private void rite(float dt) {
        float was = rite;
        rite += dt;
        Runner h = game.hero;
        riteX += h.pace * dt;
        float top = game.footing + 300;
        h.vx = h.pace;
        h.x = riteX;
        h.y = M.lerp(riteY, top, 1 - (1 - M.smooth(0, RISE, rite)) * (1 - M.smooth(0, RISE, rite))) + 7 * M.sin(rite * 3);
        h.vy = 0;
        Hero.ULT_CLIP.sample(rite < HANG ? rite * 1.0f : 1.66f + (rite - HANG) * 0.2f, stance);
        h.yaw = stance[Pose.YAW];
        h.stance = stance;
        h.stiff = 18;
        game.body.wings = Math.max(game.body.wings, 0.8f);
        game.body.stir = Math.max(game.body.stir, 0.75f);
        if (was < HANG && rite >= HANG) {
            game.jolt(0.5f, 3);
            game.surge(1, -200, 500);
            game.tune.play(Cue.STAR, 0);
        }
        while (fallen < STARS && rite > landAt(fallen)) {
            Titan b = game.titan;
            float x = b.x + 170 * (M.hash(fallen * 5 + 1) - 0.5f), y = b.y + 190 * (M.hash(fallen * 7 + 3) - 0.5f);
            game.motes.burst(Motes.SPARK, x, y, 5, 700, h.vx, 4, 0.4f, 0xFFFFF2D0, 0xFFC8B0FF);
            if (b.live) b.hit(Math.max(1, Math.round(b.most * 0.34f / STARS)), x, y);
            game.jolt(0.35f, fallen % 6 == 0 ? 1 : 0);
            if (fallen % 3 == 0) game.tune.play(Cue.STAR, 1);
            fallen++;
        }
        if (rite >= END) {
            rite = -1;
            game.scape.flashColor = 0xFFFFFFFF;
            game.scape.flash = 0.8f;
            Titan b = game.titan;
            if (b.live) {
                game.motes.ring(b.x, b.y, 620, 0.6f, 30, h.vx, 0xFFE8DCFF);
                game.lens.wave(b.x, b.y, 300, 50);
            }
            game.jolt(1, 3);
            h.alight(420);
            game.tune.play(Cue.KILL, 1);
        }
    }

    private static float landAt(int i) {
        return HANG + 0.30f + 1.15f * i / STARS;
    }

    /** 天黑下来，升起一轮大得过分的月亮 */
    void night(Gfx g, float w, float h) {
        if (dark < 0.01f) return;
        g.rect(-60, -60, w + 60, h + 60, M.alpha(0xF2080518, dark));
        float x = game.ox + 40, y = 300;
        g.glow(x, y, 620 * dark, M.alpha(0x905038B0, dark), false);
        float r = 206 * (0.6f + 0.4f * dark);
        g.circle(x, y, r, M.alpha(0xFFDCD2FA, dark));
        g.circle(x + 7, y - 6, r * 0.945f, M.alpha(0xFFE8E1FD, dark));
        g.circle(x + 15, y - 13, r * 0.86f, M.alpha(0xFFF4F0FF, dark));
        for (int i = 0; i < 9; i++) { // 月面上几块淡淡的海
            float a = i * 2.4f, d = r * 0.68f * (float) Math.sqrt((i + 0.6f) / 9);
            g.glow(x + M.cos(a) * d, y + M.sin(a) * d, r * (0.16f + 0.16f * M.hash(i * 3 + 1)), M.alpha(0x4C9A8AD0, dark), false);
        }
    }

    private void stars(Gfx g, View v) {
        if (rite < 0) return;
        Mesh m = game.mesh.begin(g);
        Titan b = game.titan;
        for (int i = 0; i < STARS; i++) {
            float at = landAt(i), born = 0.55f + 0.9f * M.hash(i * 3 + 2);
            if (rite < born || rite > at + 0.02f) continue;
            float sx = game.hero.x - 520 + 1900 * M.hash(i * 17 + 4), sy = game.footing + 330 + 420 * M.hash(i * 19 + 8), go = M.clamp((rite - at + 0.26f) / 0.26f, 0, 1), e = go * go;
            float tx = b.x + 170 * (M.hash(i * 5 + 1) - 0.5f), ty = b.y + 190 * (M.hash(i * 7 + 3) - 0.5f);
            float x = v.sx(M.lerp(sx, tx, e), 0), y = v.sy(M.lerp(sy, ty, e), 0), show = M.smooth(born, born + 0.25f, rite), s = (10 + 12 * M.hash(i)) * show;
            float dx = v.sx(tx, 0) - v.sx(sx, 0), dy = v.sy(ty, 0) - v.sy(sy, 0), d = M.hypot(dx, dy) + 1;
            dx /= d;
            dy /= d;
            if (go <= 0) { // 还悬着：四角星，慢慢转成刃尖朝下
                float tw = 1 + 0.25f * M.sin(rite * 9 + i);
                m.haze(x, y, s * 3, s * 3, 0x60B8A0FF);
                for (int k = 0; k < 4; k++) {
                    float a = k * M.PI / 2, len = s * tw * (k % 2 == 1 ? 1.7f : 1);
                    m.tri(x + M.cos(a) * len, y + M.sin(a) * len, x - M.sin(a) * s * 0.16f, y + M.cos(a) * s * 0.16f, x + M.sin(a) * s * 0.16f, y - M.cos(a) * s * 0.16f, 0xFFFFFFFF);
                }
            } else { // 坠下来：一柄拖着长尾的光刃
                float len = 340 * M.sin(M.PI * M.clamp(0.12f + go * 0.88f, 0, 1)) + 50;
                m.line(x - dx * len, y - dy * len, x, y, 0.5f, 15, 0x007A5CFF, 0xB07A5CFF);
                m.line(x - dx * len * 0.8f, y - dy * len * 0.8f, x, y, 0.3f, 6, 0x00FFFFFF, 0xFFFFFFFF);
                m.tri(x + dx * 36, y + dy * 36, x - dy * 8, y + dx * 8, x + dy * 8, y - dx * 8, 0xFFFFFFFF);
            }
        }
        m.end();
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt) {
        usedAge += dt;
        gotAge += dt;
        dark = M.approach(dark, rite >= 0 && rite < END - 0.15f ? 1 : 0, 5, dt);
        if (rite >= 0) rite(dt);
        game.scape.gloom = Math.max(dark, game.titan.live ? 0.9f * game.titan.shade : 0);
        shots(dt);
        for (int i = 0; i < TEETH; i++) toothAge[i] += dt;
        if (stillLeft > 0 && (stillLeft -= dt) <= 0) {
            game.lens.split(6);
            game.lens.wave(game.hero.x, game.hero.y + 70, 300, 24);
            game.tune.play(Cue.FREEZE, 1);
        }
        if (twinLeft > 0) {
            twinLeft -= dt;
            if ((twinRest -= dt) < 0) {
                twinRest = game.boss() ? 0.30f : 0.42f;
                boolean prey = game.boss();
                for (Mob m : game.mobs) prey |= m.live && m.off < 1100;
                if (prey) for (int i = 0; i < 2; i++) {
                    Shot s = toss(twinX(i) + 30, twinY(i) + 76, 0.001f, 1);
                    if (s != null) s.home = true;
                }
                if (twinLeft <= 0.4f) game.fx.burst(game.hero.x - 60, game.hero.y + 60, 12, 360, 16, 0.8f);
            }
        }
        if (riftX > Road.NONE) rift(dt);
    }

    /** 紫晶一路顶破地皮窜出去 */
    private void rift(float dt) {
        riftAge += dt;
        float from = riftX;
        riftX += 2700 * dt;
        for (float x = (float) Math.ceil(from / 44) * 44; x < riftX; x += 44) {
            float g = game.road.hill(x);
            if (g <= Road.NONE) continue;
            nextTooth = (nextTooth + 1) % TEETH;
            toothX[nextTooth] = x;
            toothAge[nextTooth] = 0;
            game.motes.burst(Motes.CHIP, x, g + 20, 2, 420, 200, 8, 0.6f, 0xFF8A6CFF, 0xFF3A2C60);
            game.jolt(0.3f, 0);
        }
        for (Peril p : game.perils) if (p.live && p.brittle() && p.kind != Peril.BALL && p.x > from - 60 && p.x < riftX) game.shatter(p, true);
        for (Mob m : game.mobs) if (m.live && m.x > from - 60 && m.x < riftX && m.hurtAge > 0.3f) game.strike(m, 3);
        Titan b = game.titan;
        if (game.boss() && b.x > from && b.x <= riftX) {
            for (int i = 0; i < 6; i++) b.hit(3, b.x + game.rng.range(-70, 70), b.y + game.rng.range(-70, 70));
            game.jolt(0.8f, 3);
        }
        if (riftX > riftEnd) riftX = Road.NONE;
    }

    void shift(float dx) {
        for (Shot s : shots) s.x += dx;
        for (int i = 0; i < TEETH; i++) toothX[i] += dx;
        if (riftX > Road.NONE) {
            riftX += dx;
            riftEnd += dx;
        }
        riteX += dx;
    }

    // ---------------------------------------------------------------- 绘制

    private float twinX(int i) {
        return game.hero.x + (i == 0 ? -96 : -44) + 10 * M.sin(game.time * 2 + i * 2);
    }

    private float twinY(int i) {
        return game.hero.y + (i == 0 ? 14 : 92) + 9 * M.sin(game.time * 2.7f + i * 3);
    }

    void behind(Gfx g, View v) {
        if (rite >= 0) {
            float x = v.sx(game.hero.x, 0), y = v.sy(game.hero.y + 70, 0);
            g.glow(x, y, 260, M.alpha(0x80A890FF, dark), false);
        }
        crystals(g, v);
        if (twinLeft > 0) for (int i = 0; i < 2; i++) {
            if (twinLives < 2 && i == 1) continue;
            float a = Math.min(1, twinLeft * 3) * 0.72f;
            g.glow(v.sx(twinX(i), 0), v.sy(twinY(i) + 60, 0), 110, M.alpha(0x608A50E0, a), false);
            g.save();
            g.translate(twinX(i) - game.hero.x, -(twinY(i) - game.hero.y));
            game.body.mirage(g, v, game.hero.rig, a);
            game.body.ember(g, v, game.hero.rig, a);
            g.restore();
        }
    }

    private void crystals(Gfx g, View v) {
        boolean any = false;
        for (int i = 0; i < TEETH; i++) any |= toothAge[i] < 0.8f;
        if (!any) return;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < TEETH; i++) {
            float t = toothAge[i];
            if (t >= 0.8f) continue;
            float rise = M.smooth(0, 0.07f, t) * M.smooth(0.8f, 0.45f, t), gy = game.road.hill(toothX[i]);
            if (gy <= Road.NONE) continue;
            float x = v.sx(toothX[i], 0), y = v.sy(gy, 0) + 8, h = (96 + 74 * M.hash(i * 3)) * rise, lean = 26 + 14 * M.hash(i * 7);
            m.haze(x + lean * 0.5f, y - h * 0.4f, 60, 70, M.alpha(0x507A5CFF, rise));
            for (int k = -1; k <= 1; k++) {
                float hh = h * (k == 0 ? 1 : 0.6f), bx = x + k * 15, tx = bx + lean * (0.6f + 0.4f * k) + k * 12;
                m.quad(bx - 9, y, tx, y - hh, tx + 1, y - hh, bx + 2, y, 0xFF5A3CC0, 0xFFF0E8FF, 0xFFF0E8FF, 0xFF8A68F0);
                m.quad(bx + 2, y, tx + 1, y - hh, tx + 2, y - hh, bx + 11, y, 0xFF3A2590, 0xFFC8B0FF, 0xFFC8B0FF, 0xFF2A1A68);
            }
        }
        m.end();
    }

    void front(Gfx g, View v) {
        stars(g, v);
        boolean any = false;
        for (Shot s : shots) any |= s.live;
        if (!any) return;
        Mesh m = game.mesh.begin(g);
        for (Shot s : shots) {
            if (!s.live) continue;
            float x = v.sx(s.x, 0), y = v.sy(s.y, 0), d = M.hypot(s.vx, s.vy) + 1, ux = s.vx / d, uy = -s.vy / d, k = s.big ? 1.35f : 1, len = Math.min(150, s.age * 1500 + 20) * k;
            if (s.wave) {
                float turn = (float) Math.atan2(uy, ux), grow = M.smooth(0, 0.12f, s.age);
                m.push();
                m.at(x - ux * 60, y - uy * 60, turn, grow, grow);
                for (int q = 3; q >= 0; q--) m.arc(-14 * q, 0, 82, 30 - 5 * q, -1.15f, 1.15f, true, M.alpha(0xFF8A4CFF, 0.55f - 0.13f * q));
                m.arc(2, 0, 88, 13, -1.05f, 1.05f, true, 0xFFE0CCFF);
                m.arc(5, 0, 91, 5, -0.95f, 0.95f, true, 0xFFFFFFFF);
                m.pop();
                continue;
            }
            m.line(x - ux * len, y - uy * len, x, y, 0.5f, 9 * k, 0x008A4CFF, 0xB08A4CFF);
            m.line(x - ux * len * 0.7f, y - uy * len * 0.7f, x, y, 0.3f, 3 * k, 0x00FFFFFF, 0xE0F0E0FF);
            // 刃：一枚细长的菱形，上亮下暗
            float nx = -uy, ny = ux, w = 5.2f * k, f = 24 * k, b = 13 * k;
            m.tri(x + ux * f, y + uy * f, x - ux * b, y - uy * b, x + nx * -w, y + ny * -w, 0xFFE8DCFF);
            m.tri(x + ux * f, y + uy * f, x - ux * b, y - uy * b, x + nx * w, y + ny * w, 0xFF4A2E8A);
        }
        m.end();
    }
}
