package io.github.capsopasme.decay.game;

/** 手上的本事：七样能捡的技能（手里最多揣四样，各占右下角一个键），和大招「蚀日」。后三样的动静在 {@link Wonders} */
final class Knack {
    private final Skim game;

    static final int SLOTS = 4;
    /** 捡到的技能各占一格：是哪样（-1 空着）、还能用几回 */
    final int[] slot = new int[SLOTS], count = new int[SLOTS];
    static final int[] USES = {2, 1, 1, 2, 1, 2, 1, 1, 2, 1};
    final float[] usedAge = new float[SLOTS], gotAge = new float[SLOTS];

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
        for (int i = 0; i < SLOTS; i++) {
            slot[i] = -1;
            count[i] = 0;
            usedAge[i] = gotAge[i] = 9;
        }
        stillLeft = twinLeft = 0;
        riftX = Road.NONE;
        rite = -1;
        dark = 0;
        energy = 1;
        for (Shot s : shots) s.live = false;
        java.util.Arrays.fill(toothAge, 9);
    }

    boolean ready(int i) {
        return slot[i] >= 0 && count[i] > 0 && game.phase == Skim.PLAY && rite < 0;
    }

    /** 有没有能放的（机器人用） */
    boolean ready() {
        for (int i = 0; i < SLOTS; i++) if (ready(i)) return true;
        return false;
    }

    /** 捡到了：已经有的就添次数，没有的占一个空格 */
    int take(int kind) {
        int use = USES[kind - Loot.FAN], at = -1;
        for (int i = 0; i < SLOTS; i++) if (slot[i] == kind) at = i;
        boolean had = at >= 0;
        for (int i = 0; i < SLOTS && at < 0; i++) if (slot[i] < 0) at = i;
        if (at < 0) { // 四格都满了：顶掉揣得最久的那一样
            at = 0;
            for (int i = 1; i < SLOTS; i++) if (gotAge[i] > gotAge[at]) at = i;
        }
        count[at] = had ? Math.min(use + 2, count[at] + use) : use;
        slot[at] = kind;
        gotAge[at] = -FLIGHT;
        return at;
    }

    /** 捡起来的珠子飞进按键里要这么久 */
    static final float FLIGHT = 0.42f;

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

    /** 放第一样能放的（机器人用） */
    void use() {
        for (int i = 0; i < SLOTS; i++) if (ready(i)) {
            use(i);
            return;
        }
    }

    void use(int i) {
        if (!ready(i)) return;
        Runner h = game.hero;
        usedAge[i] = 0;
        int k = slot[i];
        if (--count[i] <= 0) slot[i] = -1;
        game.jolt(0.35f, 2);
        game.lens.rush(0.05f);
        game.surge(1, -200, 200);
        game.shine(0.9f, 0.6f, -0.4f);
        switch (k) {
            case Loot.FAN:
                game.flair.fan();
                h.toss();
                for (int j = 0; j < 11; j++) {
                    Shot s = toss(h.x + 20, h.y + 80, (j - 5) * 0.22f, 6);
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
                game.flair.clock(stillLeft);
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
            case Loot.VOID:
                game.wonders.abyss();
                break;
            case Loot.BOW:
                game.wonders.moonbow();
                break;
            case Loot.BLOOM:
                game.wonders.spring();
                break;
            case Loot.TIDE:
                game.arcana.tide();
                break;
            case Loot.SEAL:
                game.arcana.seal();
                break;
            case Loot.DISC:
                game.arcana.mirror();
                break;
            case Loot.RIFT:
                riftX = h.x + 60;
                riftEnd = h.x + 1650;
                riftAge = 0;
                h.guard = Math.max(h.guard, 0.5f);
                game.jolt(0.8f, 3);
                game.tune.play(Cue.RIFT, 0);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 影刃

    private static final int SHOTS = 64;

    static final class Shot {
        float x, y, vx, vy, age;
        int hurt;
        boolean live, home, big;
        Peril prey;
        final float[] tx = new float[TRAIL], ty = new float[TRAIL];
        int past;
        float since;
    }

    private static final int TRAIL = 10;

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
            s.home = s.big = false;
            s.prey = null;
            s.past = 0;
            s.since = 1;
            float v = 1750;
            if (angle == 0 && game.boss()) angle = (float) Math.atan2(game.titan.y - y, Math.max(120, game.titan.x - x));
            s.vx = M.cos(angle) * v;
            s.vy = M.sin(angle) * v;
            return s;
        }
        return null;
    }

    private void shots(float dt) {
        Runner h = game.hero;
        for (Shot s : shots) {
            if (!s.live) continue;
            s.age += dt;
            if ((s.since += dt) > 0.014f) { // 走过的路记下几点，刃后头拖一条弯过来的光
                s.since = 0;
                System.arraycopy(s.tx, 0, s.tx, 1, TRAIL - 1);
                System.arraycopy(s.ty, 0, s.ty, 1, TRAIL - 1);
                s.tx[0] = s.x;
                s.ty[0] = s.y;
                if (s.past < TRAIL) s.past++;
            }
            if (s.home && s.age > 0.10f) seek(s, dt);
            s.x += (s.vx + h.pace) * dt;
            s.y += s.vy * dt;
            if (s.age > 1.3f || s.x > h.x + 2000 || s.y < game.road.hill(s.x) - 6) {
                s.live = false;
                continue;
            }
            for (Mob m : game.mobs) if (m.live && Math.abs(m.x - s.x) < 46 && Math.abs(m.midY() - s.y) < (m.elite() ? 130 : 52)) {
                s.live = false;
                game.strike(m, s.big ? 8 : 5);
                break;
            }
            if (!s.live) continue;
            if (game.boss() && game.titan.touch(s.x, s.y)) {
                s.live = false;
                game.titan.hit(s.hurt, s.x, s.y);
                continue;
            }
            if (s.big) for (Peril p : game.perils) if (p.live && p.brittle() && !p.back && Math.abs(p.x - s.x) < 60 && Math.abs(center(p) - s.y) < 80) {
                s.live = false;
                game.shatter(p, true);
                break;
            }
        }
    }

    static float center(Peril p) {
        if (p.kind == Peril.FLAT || p.kind == Peril.PUPPET) return p.y + Math.max(0, p.low) + 60;
        if (p.kind == Peril.INK) return p.y + (p.low + p.high) / 2;
        if (p.kind == Peril.ECHO) return p.y + p.trail.height(p.trail.now - p.delay) + 55;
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

    // ---------------------------------------------------------------- 大招：蚀日

    /** 蓄势，满 1 才放得出；打得越多攒得越快 */
    float energy = 1;
    private static final float TRICKLE = 0.02f;
    /** 演到第几秒；-1 是没在演。时间轴和画面都是 {@link Eclipse} 那一套 */
    float rite = -1;
    private float dark, ultY;
    private int beat;
    private boolean cleft;
    private final float[] stance = new float[Pose.COUNT];
    /** 指尖点过的那一处（世界坐标），涟漪以它为心 */
    float tapX, tapY;
    /** 时空裂痕锁定的敌人目标（世界坐标），跟随敌位而非写死 */
    float riftWX, riftWY;
    boolean riftLocked;

    void gain(float amount) {
        if (rite < 0) energy = Math.min(1, energy + amount);
    }

    boolean canEclipse() {
        Runner h = game.hero;
        return energy >= 1 && rite < 0 && game.phase == Skim.PLAY && game.ride.kind < 0 && h.state != Runner.RIDE && h.state != Runner.DEAD && h.state != Runner.RISEN;
    }

    void eclipse() {
        if (!canEclipse()) return;
        Runner h = game.hero;
        game.arms.cancel();
        energy = 0;
        rite = 0;
        beat = 0;
        cleft = false;
        riftLocked = false;
        pickRiftTarget();
        ultY = Math.max(h.y + (h.grounded ? 128 : 30), game.footing + 128);
        h.board(Pose.ULT_RISE);
        h.vy = 0;
        game.surge(0.7f, -160, 520);
        game.fx.kickOff(h.x, h.y + 6);
        game.fx.ring(h.x, h.y, 200);
        game.body.burst(h.x, h.y + 60, 30, 70, 90, 0.8f);
        game.jolt(0.3f, 2);
        game.tune.play(Cue.RITE, 0);
    }

    /** 根据场上敌人位置动态锁定裂隙中心（Boss -> 精英/小怪 -> 可碎障碍 -> 兜底前方） */
    private void pickRiftTarget() {
        Runner h = game.hero;
        if (game.boss()) {
            riftWX = game.titan.x;
            riftWY = game.titan.y;
            riftLocked = true;
            return;
        }
        Mob pick = null;
        float best = 1e9f;
        for (Mob m : game.mobs) {
            if (!m.live || m.x < h.x - 260 || m.x > h.x + 1500) continue;
            float score = Math.abs(m.x - (h.x + 360)) - (m.elite() ? 500 : 0);
            if (score < best) {
                best = score;
                pick = m;
            }
        }
        if (pick != null) {
            riftWX = pick.x;
            riftWY = pick.midY();
            riftLocked = true;
            return;
        }
        Peril bestP = null;
        best = 1e9f;
        for (Peril p : game.perils) {
            if (!p.live || p.back || p.x < h.x - 80 || p.x > h.x + 1350) continue;
            float score = Math.abs(p.x - (h.x + 340)) - (p.brittle() ? 220 : 0);
            if (score < best) {
                best = score;
                bestP = p;
            }
        }
        if (bestP != null) {
            riftWX = bestP.x;
            riftWY = center(bestP);
            riftLocked = true;
            return;
        }
        riftWX = h.x + 360;
        riftWY = h.y + 92;
        riftLocked = false;
    }

    /** 天地间时间的流速 */
    float flow() {
        return rite < 0 ? 1 : Eclipse.flow(rite);
    }

    float zoom(float z) {
        return rite < Eclipse.STOP ? 0.98f : rite < Eclipse.DRAW ? 0.90f : rite < Eclipse.SHUT ? 0.80f : rite < Eclipse.FLOW ? 0.85f : 0.90f;
    }

    private void rite(float dt) {
        float t = rite += dt;
        Runner h = game.hero;
        h.vx = M.approach(h.vx, t < Eclipse.FLOW + 0.5f ? 0 : h.pace * 0.6f, 7, dt);
        h.x += h.vx * dt;
        h.y = M.approach(h.y, ultY + 5 * M.sin(t * 1.9f), 4.2f, dt);
        h.vy = 0;
        Hero.ULT_CLIP.sample(t, stance);
        h.yaw = stance[Pose.YAW];
        h.stance = stance;
        h.stiff = t > 2.98f && t < 3.2f ? 60 : t < 0.2f ? 12 : 26; // 除了拂袖那一下，都走得很柔
        if (t < Eclipse.STOP + 0.06f) { // 指尖落定的那一处
            Rig r = h.rig;
            tapX = r.x(Rig.HAND_N) - r.oblX * r.z(Rig.HAND_N);
            tapY = r.y(Rig.HAND_N) - Rig.OBL_Y * r.z(Rig.HAND_N);
        }
        if (t < Eclipse.DRAW) pickRiftTarget(); // 斩开前持续校准敌位，起斩一刻锁死
        beats(t);
        if (!cleft && t >= Eclipse.FLOW) cleave();
        if (t >= Hero.ULT_TIME) {
            rite = -1;
            float g = game.road.ground(h.x + h.pace * 0.55f, h.y + 200);
            if (g <= Road.NONE) game.lift(); // 脚下前头是空的：让影子托过去
            else h.release(560);
            h.guard = Math.max(h.guard, 1.8f);
        }
    }

    /** 裂痕闭合后的终段爆破：时间重新流动，断了的东西随震波炸开 */
    private void cleave() {
        cleft = true;
        Runner h = game.hero;
        float bx = riftWX, by = riftWY;
        game.surge(1, -1350, 320);
        game.shine(1.6f, 0.8f, -0.5f);
        game.lens.still(0.06f);
        game.lens.wave(bx, by, 680, 74);
        game.lens.split(18);
        game.lens.rush(0.22f);
        game.lens.smear(-140, 34);
        game.punch();
        game.jolt(1.0f, 3);
        game.motes.ring(bx, by, 720, 0.62f, 32, h.vx * 0.2f, 0xFFF2E8FF);
        game.motes.ring(bx, by, 440, 0.44f, 18, h.vx * 0.2f, 0xFFA478FF);
        game.motes.burst(Motes.CHIP, bx, by, 28, 860, 260, 12, 0.72f, 0xFFF6F0FF, 0xFF8A5CFF);
        game.motes.burst(Motes.SPARK, bx, by, 26, 980, 180, 7, 0.52f, 0xFFFFFFFF, 0xFFC098FF);
        for (Mob m : game.mobs) if (m.live && m.x - h.x < 1500) game.strike(m, 9999);
        for (Peril p : game.perils) if (p.live && (p.brittle() || p.kind >= Peril.FIRE) && p.x > h.x - 400 && p.x < h.x + 1600) game.shatter(p, false);
        Titan b = game.titan;
        if (game.boss()) {
            game.motes.ring(b.x, b.y, 760, 0.66f, 34, h.vx, 0xFFF4ECFF);
            game.lens.wave(b.x, b.y, 460, 62);
            b.hit(Math.round(b.most * 0.34f), b.x, b.y);
        }
        game.tune.play(Cue.VOID, 1);
        game.tune.play(Cue.KILL, 1);
    }

    /** 蚀日的几拍：三印、一点、水波由慢到快轰出、崩开、闭合坍缩、终段爆破与余震 */
    private void beats(float t) {
        float swell = M.clamp((t - Eclipse.STOP) / Eclipse.SPREAD, 0, 1);
        if (swell > 0.25f && swell < 1) {
            float accel = swell * swell * swell;
            game.jolt(0.10f + 0.76f * accel, 0);
            game.lens.rush(0.095f * accel);
        }
        if (beat < 3 && t >= Eclipse.SEALS[beat]) {
            beat++;
            game.surge(0.22f, 0, 120);
            game.shine(0.9f, 0.6f, -0.1f);
            game.punch();
            game.lens.blink(3.4f);
            game.jolt(0, 1);
            game.tune.play(Cue.STAR, 0);
        } else if (beat == 3 && t >= Eclipse.STOP) { // 一指点破水面：极轻一圈涟漪起势
            beat++;
            game.surge(0.24f, -120, 45);
            game.lens.split(2.5f);
            game.punch();
            game.jolt(0, 1);
            game.tune.play(Cue.FREEZE, 0);
        } else if (beat == 4 && t >= Eclipse.STOP + Eclipse.SPREAD * 0.88f) { // 水波加速撞击画面边缘：强冲击
            beat++;
            game.surge(1, -1220, 240);
            game.lens.still(0.025f);
            game.lens.split(12);
            game.lens.rush(0.16f);
            game.punch();
            game.jolt(1.0f, 3);
            game.tune.play(Cue.SHOCK, 0);
        } else if (beat == 5 && t >= Eclipse.DRAW) {
            beat++;
            game.surge(0.8f, -420, 260);
            game.lens.smear(130, -26);
            game.jolt(0, 1);
        } else if (beat == 6 && t >= Eclipse.TEAR) {
            beat++;
            game.surge(1, -1300, 300);
            game.lens.still(0.05f);
            game.lens.split(14);
            game.lens.rush(0.17f);
            game.punch();
            game.jolt(1, 3);
            game.tune.play(Cue.RIFT, 0);
        } else if (beat == 7 && t >= Eclipse.SHUT) {
            beat++;
            game.lens.blink(3);
        } else if (beat == 8 && t >= Eclipse.SHUT + Eclipse.CLOSE - 0.02f) { // 合拢坍缩：向缝内急吸并短暂死寂蓄爆
            beat++;
            game.surge(0.75f, 520, 80);
            game.lens.still(0.048f);
            game.lens.rush(-0.20f);
            game.lens.split(12);
            game.lens.smear(-105, 22);
            game.punch();
            game.jolt(0.92f, 3);
            game.tune.play(Cue.SHOCK, 0);
        } else if (beat == 9 && t >= Eclipse.FLOW + 0.14f) { // 终段冲击二次余震
            beat++;
            game.lens.wave(riftWX, riftWY, 480, 40);
            game.lens.split(9);
            game.lens.rush(0.09f);
            game.jolt(0.68f, 2);
            game.motes.ring(riftWX, riftWY, 560, 0.46f, 20, game.hero.vx * 0.2f, 0xFFD8C2FF);
        }
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt) {
        for (int i = 0; i < SLOTS; i++) {
            usedAge[i] += dt;
            gotAge[i] += dt;
        }
        if (game.phase == Skim.PLAY) gain(TRICKLE * dt);
        if (rite >= 0) rite(dt);
        dark = rite >= 0 ? Eclipse.dusk(rite) : M.approach(dark, 0, 5, dt);
        game.scape.gloom = Math.max(Math.max(dark, Math.max(game.flair.gloom(), Math.max(game.wonders.gloom(), Math.max(game.arcana.gloom(), game.ride.gloom())))), game.titan.live ? 0.9f * game.titan.shade : 0);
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
                    Shot s = toss(twinX(i) + 30, twinY(i) + 76, 0.001f, 3);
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
        for (Mob m : game.mobs) if (m.live && m.x > from - 60 && m.x < riftX && m.hurtAge > 0.3f) game.strike(m, 36);
        Titan b = game.titan;
        if (game.boss() && b.x > from && b.x <= riftX) {
            for (int i = 0; i < 6; i++) b.hit(9, b.x + game.rng.range(-70, 70), b.y + game.rng.range(-70, 70));
            game.jolt(0.8f, 3);
        }
        if (riftX > riftEnd) riftX = Road.NONE;
    }

    void shift(float dx) {
        for (Shot s : shots) {
            s.x += dx;
            for (int i = 0; i < TRAIL; i++) s.tx[i] += dx;
        }
        for (int i = 0; i < TEETH; i++) toothX[i] += dx;
        if (riftX > Road.NONE) {
            riftX += dx;
            riftEnd += dx;
        }
        tapX += dx;
        riftWX += dx;
    }

    // ---------------------------------------------------------------- 绘制

    private float twinX(int i) {
        return game.hero.x + (i == 0 ? -215 : -110) + 10 * M.sin(game.time * 2 + i * 2);
    }

    private float twinY(int i) {
        return game.hero.y + (i == 0 ? 6 : 158) + 11 * M.sin(game.time * 2.7f + i * 3);
    }

    /** 大招那一阵天色往下沉 */
    void night(Gfx g, float w, float h) {
        if (dark > 0.01f) g.rect(-60, -60, w + 60, h + 60, M.alpha(0xFF080414, dark * 0.9f));
        float deep = Math.max(game.wonders.gloom(), game.arcana.gloom()), dusk = game.ride.gloom(), hush = game.flair.gloom();
        if (hush > 0.01f) g.rect(-60, -60, w + 60, h + 60, M.alpha(0xFF0A1238, hush * 0.8f)); // 时停：天色像浸进了深水
        if (deep > 0.01f) g.rect(-60, -60, w + 60, h + 60, M.alpha(0xFF0C0A34, deep * 0.42f)); // 归墟、落月弓：连天一起压下去
        if (dusk > 0.01f) g.rect(-60, -60, w + 60, h + 60, M.alpha(0xFF160C40, dusk)); // 流星划过的那一阵是夜里
    }

    void behind(Gfx g, View v) {
        crystals(g, v);
        if (twinLeft > 0) for (int i = 0; i < 2; i++) {
            if (twinLives < 2 && i == 1) continue;
            clone(g, v, i, Math.min(1, twinLeft * 3) * Math.min(1, (9 - twinLeft) * 3));
        }
    }

    /** 一个分身：脚下一圈影阵，身后一道残影，再有一根影丝连回本体 */
    private void clone(Gfx g, View v, int i, float a) {
        Runner h = game.hero;
        float x = twinX(i), y = twinY(i), time = game.time, sx = v.sx(x, 0), sy = v.sy(y, 0);
        g.glow(sx, sy - 60, 120, M.alpha(0x708A50E0, a), false);
        Mesh m = game.mesh.begin(g);
        m.push();
        m.at(sx, sy + 4, 0, 1, 0.24f);
        m.additive(true);
        m.arc(0, 0, 52, 4, 0, M.TAU, false, M.alpha(0xFF8A60E8, a * 0.55f));
        for (int k = 0; k < 3; k++) {
            float at = time * (i == 0 ? 2.2f : -2.2f) + k * M.TAU / 3;
            m.arc(0, 0, 66, 7, at, at + 1.3f, true, M.alpha(0xFFC8A8FF, a * 0.8f));
        }
        m.pop();
        m.end();
        float cx = v.sx(h.rig.x(Rig.CHEST), 0), cy = v.sy(h.rig.y(Rig.CHEST), 0), ex = cx + (x - h.x), ey = cy - (y - h.y);
        for (int k = 0; k < THREAD; k++) {
            float u = k / (THREAD - 1f), wave = M.sin(M.PI * u);
            thread[k * 4] = M.lerp(cx, ex, u);
            thread[k * 4 + 1] = M.lerp(cy, ey, u) + wave * (20 * M.sin(u * 7 - time * 6 + i * 2) + 26);
            thread[k * 4 + 2] = 0.4f + 2.6f * wave;
            thread[k * 4 + 3] = a * (0.35f + 0.65f * wave);
        }
        game.gear.silk(g, thread, THREAD, 0xFFE8D8FF, 0xFF6A30D0);
        for (int e = 2; e >= 0; e--) { // 影子是靛青的，半透着；越靠后的残影越淡
            float lag = 30 * e, bob = 5 * M.sin(time * 6 - e * 1.4f + i);
            g.save();
            g.translate(x - h.x - lag, -(y - h.y) + (e == 0 ? 0 : bob));
            game.body.mirage(g, v, h.rig, a * (e == 0 ? 0.54f : e == 1 ? 0.22f : 0.10f), 0xFF3848D0, 0xFF6878F8);
            if (e == 0) game.body.ember(g, v, h.rig, a);
            g.restore();
        }
    }

    private static final int THREAD = 18;
    private final float[] thread = new float[THREAD * 4];

    /** 地皮底下顶出来的晶簇：一路高低参差，缝里透着光 */
    private void crystals(Gfx g, View v) {
        boolean any = false;
        for (int i = 0; i < TEETH; i++) any |= toothAge[i] < 0.85f;
        if (!any) return;
        for (int i = 0; i < TEETH; i++) {
            float t = toothAge[i];
            if (t >= 0.85f || (i & 1) != 0) continue;
            float gy = game.road.hill(toothX[i]);
            if (gy > Road.NONE) g.glow(v.sx(toothX[i], 0), v.sy(gy, 0) - 30, 100, M.alpha(0x608A5CFF, M.smooth(0.85f, 0.2f, t)), true);
        }
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < TEETH; i++) {
            float t = toothAge[i];
            if (t >= 0.85f) continue;
            float gy = game.road.hill(toothX[i]);
            if (gy <= Road.NONE) continue;
            float over = 1 + 0.22f * M.sin(M.PI * M.clamp((t - 0.05f) / 0.16f, 0, 1)); // 顶出来的时候冲过头一点
            float rise = M.smooth(0, 0.08f, t) * M.smooth(0.85f, 0.46f, t), x = v.sx(toothX[i], 0), y = v.sy(gy, 0) + 10;
            float tall = toothHeight(i) * rise * over, lean = 16 + 34 * M.hash(i * 7);
            if (rise < 0.02f) continue;
            float wide = (i & 1) == 0 ? 11 + 8 * M.hash(i * 11) : 8;
            spike(m, x - 17, y, x - 30 - lean * 0.2f, y - tall * 0.46f, wide * 0.62f, i + 1);
            spike(m, x + 15, y, x + 26 + lean, y - tall * 0.60f, wide * 0.72f, i + 2);
            spike(m, x, y + 2, x + lean, y - tall, wide, i);
            spike(m, x - 4, y + 8, x + 2 + lean * 0.3f, y - tall * 0.28f, wide * 0.55f, i + 3);
        }
        m.additive(true);
        for (int i = 0; i < TEETH; i++) { // 地缝里的光，和尖上的一点亮
            float t = toothAge[i];
            if (t >= 0.85f) continue;
            float gy = game.road.hill(toothX[i]), l = game.road.hill(toothX[i] - 26), r = game.road.hill(toothX[i] + 26);
            if (gy <= Road.NONE) continue;
            float k = M.smooth(0.85f, 0.3f, t), x = v.sx(toothX[i], 0), y = v.sy(gy, 0) + 12;
            float w = 2 + 4 * M.hash(i * 17);
            if (l > Road.NONE) m.line(x - 26, v.sy(l, 0) + 12 + 5 * M.hash(i * 19), x, y, w * k, 4 * k, M.alpha(0xFF9A70FF, k * 0.8f), M.alpha(0xFFE0D0FF, k));
            if (r > Road.NONE) m.line(x, y, x + 26, v.sy(r, 0) + 12 + 5 * M.hash(i * 23), 4 * k, w * k, M.alpha(0xFFE0D0FF, k), M.alpha(0xFF9A70FF, k * 0.8f));
            if (i % 3 == 0 && t < 0.45f) {
                Gem.twinkle(m, x + 16 + 34 * M.hash(i * 7), y - 10 - toothHeight(i), 30 * M.sin(M.PI * t / 0.45f), 0.4f, 0xFFFFFFFF);
            }
        }
        m.end();
        if (riftX > Road.NONE) { // 领头的那一团
            float gy = game.road.hill(riftX);
            if (gy > Road.NONE) {
                g.glow(v.sx(riftX, 0), v.sy(gy, 0) - 20, 150, 0xD09A70FF, true);
                g.glow(v.sx(riftX, 0), v.sy(gy, 0) - 10, 56, 0xF0F4ECFF, true);
            }
        }
    }

    /** 一高一矮地错开，再掺几根拔尖的 */
    private static float toothHeight(int i) {
        return (i & 1) == 0 ? 96 + 130 * M.hash(i * 3) * M.hash(i * 5 + 2) + (i % 6 == 0 ? 46 : 0) : 46 + 34 * M.hash(i * 9);
    }

    private static void spike(Mesh m, float x0, float y0, float x1, float y1, float w, int seed) {
        Gem.edge(m, x0, y0, x1, y1, w, false, seed, 0xE0140830, 2.2f);
        Gem.crystal(m, x0, y0, x1, y1, w, false, seed, Gem.VIOLET);
    }

    void front(Gfx g, View v) {
        boolean any = false;
        for (Shot s : shots) any |= s.live;
        if (!any) return;
        for (Shot s : shots) if (s.live && s.big) g.glow(v.sx(s.x, 0), v.sy(s.y, 0), 42, 0x808A5CFF, true);
        Mesh m = game.mesh.begin(g);
        for (Shot s : shots) {
            if (!s.live) continue;
            float x = v.sx(s.x, 0), y = v.sy(s.y, 0), d = M.hypot(s.vx, s.vy) + 1, ux = s.vx / d, uy = -s.vy / d, k = s.big ? 1.3f : 0.9f;
            float px = x, py = y;
            for (int i = 0; i < s.past; i++) { // 顺着走过的路拖过去
                float u = (i + 1f) / TRAIL, qx = v.sx(s.tx[i], 0), qy = v.sy(s.ty[i], 0), w0 = 8.4f * k * (1 - u) + 0.4f, w1 = 8.4f * k * (1 - u - 1f / TRAIL) + 0.4f;
                m.line(px, py, qx, qy, w0, Math.max(0.3f, w1), M.alpha(0xFF9A60FF, 0.72f * (1 - u)), M.alpha(0xFF6A38D0, 0.58f * (1 - u - 1f / TRAIL)));
                m.line(px, py, qx, qy, w0 * 0.30f, Math.max(0.2f, w1 * 0.30f), M.alpha(0xFFF4E8FF, 0.95f * (1 - u)), M.alpha(0xFFF4E8FF, 0.7f * (1 - u - 1f / TRAIL)));
                px = qx;
                py = qy;
            }
            // 羽刃：长尖、窄脊、金护手，尾上一点金珠
            float nx = -uy, ny = ux, tipx = x + ux * 38 * k, tipy = y + uy * 38 * k, tailx = x - ux * 13 * k, taily = y - uy * 13 * k, w = 6.4f * k;
            float ax = x + ux * 6 * k, ay = y + uy * 6 * k;
            m.tri(tipx, tipy, ax + nx * w, ay + ny * w, ax, ay, 0xFFFFFFFF);
            m.tri(tipx, tipy, ax, ay, ax - nx * w, ay - ny * w, 0xFFC8B0FF);
            m.tri(ax + nx * w, ay + ny * w, ax, ay, tailx, taily, 0xFF9A78E8);
            m.tri(ax, ay, ax - nx * w, ay - ny * w, tailx, taily, 0xFF4A2E8A);
            m.line(tipx, tipy, tailx, taily, 0.4f, 1.4f, 0xFFFFFFFF, 0x80FFFFFF);
            m.line(tailx + nx * 8 * k, taily + ny * 8 * k, tailx - nx * 8 * k, taily - ny * 8 * k, 2.6f, 2.6f, 0xFFFFD678, 0xFFFFD678);
            m.line(tailx, taily, tailx - ux * 8 * k, taily - uy * 8 * k, 2.2f, 1.6f, 0xFF3A1E70, 0xFF3A1E70);
            m.disc(tailx - ux * 10 * k, taily - uy * 10 * k, 2.6f * k, 0xFFFFE6A8);
        }
        m.end();
    }
}
