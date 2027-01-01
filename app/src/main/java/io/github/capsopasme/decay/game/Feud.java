package io.github.capsopasme.decay.game;

/**
 * 终极一战之二：血海祖庭，对面是血魔老祖（{@link Ancestor}）。没有机关，就是两个人在一片石坪上打。
 * 打的规矩在 {@link Bout}；这里管登场、换阶段、收场的演出，对掌和黑棺里的较劲，还有整幅画面。
 */
final class Feud extends Bout {
    final Altar altar;
    final AncestorBody flesh;
    final Gale gale;
    final Ancestor boss;
    final Casket casket;
    private final Tex[] shots = new Tex[3];

    static final float INTRO = 5.6f, TURNED = 8.6f, ENDING = 10.5f;
    /** 血浪活过来几成；这会儿涌得多高；收场时天开几成 */
    float alive, swell, dawn;
    private float white, cutin = 9, incant = 9, redden;
    /** 黑棺一起，四下就暗：暗到几成 */
    private float gloom;
    private float[] star = {0, 0, 9};
    /** 地上砸出来的裂：横坐标、多久了 */
    private final float[] gashX = new float[6], gashT = new float[6];
    private int nextGash;

    Feud(Skim skim, Assets.Loader l, long seed) {
        this(skim, l, seed, new AncestorBody(l));
    }

    private Feud(Skim skim, Assets.Loader l, long seed, AncestorBody flesh) {
        this(skim, l, seed, flesh, new Altar(l, flesh.p));
    }

    private Feud(Skim skim, Assets.Loader l, long seed, AncestorBody flesh, Altar altar) {
        super(skim, altar.world, seed);
        this.flesh = flesh;
        this.altar = altar;
        combat.glass = new int[]{0xFF2A1A22, 0xFF8A1C2C, 0xFF4A3A44, 0xFFC8C0CC};
        gale = new Gale(this, flesh.p);
        casket = new Casket(this, flesh.p);
        boss = new Ancestor(this, altar, flesh, gale, seed + 3);
        shots[0] = skim.goreShot;
        for (int i = 1; i < 3; i++) shots[i] = l.load("g_shot" + i);
    }

    // ---------------------------------------------------------------- 交代给 Bout 的

    @Override
    Nemesis foe() {
        return boss;
    }

    @Override
    float foeX() {
        return boss.x;
    }

    @Override
    float foeY() {
        return boss.y;
    }

    @Override
    float foeMid() {
        return boss.act == Ancestor.DOWN ? 44 : 84;
    }

    @Override
    float wide() {
        return Altar.WIDE;
    }

    @Override
    float intro() {
        return INTRO;
    }

    @Override
    void begin() {
        altar.clear();
        gale.clear();
        casket.clear();
        reset(360, 40);
        alive = swell = dawn = white = redden = gloom = 0;
        cutin = incant = 9;
        star[2] = 9;
        java.util.Arrays.fill(gashT, 99);
        boss.arrive();
        hints = skim.visits("goreseen") < 3;
    }

    @Override
    boolean still() {
        return super.still() || casket.caught || boss.clash >= 0;
    }

    @Override
    void field(float dt, float drift) {
        combat.deflect = boss.guarding();
        if (drift <= 1e-5f) return;
        warned = 0;
        altar.step(drift);
        float slow = drift * combat.tempo;
        boss.step(slow);
        casket.step(slow);
        gale.bloody = alive;
        gale.step(slow);
        for (int i = 0; i < gashT.length; i++) gashT[i] += drift;
        if (boss.clash >= 0) hold();
    }

    @Override
    void after(float dt) {
        incant += dt;
        cutin += dt;
        star[2] += dt;
        white = M.approach(white, 0, 5, dt);
        redden = M.approach(redden, 0, 4, dt);
        boolean spell = act == FIGHT && (boss.act == Ancestor.CASKET && boss.beat == 0 || casket.on() || boss.act == Ancestor.CHANT && boss.beat < 2);
        gloom = M.approach(gloom, spell ? 1 : 0, spell ? 7 : 4, dt);
        if (act != SHIFT && act != END && act != RESULT) alive = M.approach(alive, boss.stage == 1 ? 1 : 0, 2, dt);
    }

    @Override
    void music() {
        skim.tune.pump(act >= END ? 0 : 1, act >= END ? Tune.ASHES : Tune.ALTAR, boss.stage == 1 ? 1 : 0.45f, act == FIGHT ? 2 : 0, boss.stage == 1 && act == FIGHT, combat.ultAge >= 0 && Eclipse.halted(combat.ultAge) || boss.shut > 0.98f && !boss.cracked());
    }

    @Override
    boolean swept(float x0, float x1, float y0, float y1, boolean hard) {
        return boss.swept(x0, x1, y0, y1, hard);
    }

    @Override
    float spare() {
        float best = 1e6f, hx = hero.x * world.side, mid = hero.y + 74;
        for (Ancestor.Stone o : boss.stones) if (o.live && o.state < 2 && (o.x - hx) * world.side > -40 && Math.abs(o.y - mid) < 150) best = Math.min(best, Math.abs(o.x - hx) - 60);
        return best;
    }

    @Override
    int lifeColor() {
        return boss.stage == 0 ? 0xFFB8485A : 0xFFFF2E44;
    }

    @Override
    void chip(float x, float y, int weight, boolean tough, float away) {
        if (tough) return;
        gale.hit(x, y, away, 0.25f, weight - 1, 0.62f);
        gale.sparks(x, y, 4 + 3 * weight, 480, away * 200);
        motes.burst(Motes.CHIP, x, y, 1 + weight, 300, away * 160, 4, 0.5f, 0xFF1E1418, 0xFF8A1C2C); // 崩下来的是袍子的碎片
    }

    @Override
    void tint(float[] u) {
        float a = alive * (1 - dawn);
        rgb(u, 15, M.mix(0xFF8C8894, 0xFF3C1622, a));
        rgb(u, 18, M.mix(0xFFF0ECF2, 0xFFFF8C84, a));
        u[24] = 0.20f + 0.14f * a;
        u[25] = 0.26f + 0.18f * a + 0.2f * boss.shut;
        u[31] = M.lerp(1, 0.84f, a); // 血色里一闪，偏暖的白才不发灰
        u[32] = M.lerp(1, 0.80f, a);
        u[33] = white;
    }

    // ---------------------------------------------------------------- 给他用的

    /** 眼里一闪 */
    void glint(float x, float y) {
        star[0] = x;
        star[1] = y;
        star[2] = 0;
    }

    /** 补上的那几下把人一点点顶出去 */
    void nudge(float v) {
        hero.vx = v * world.side;
        surge(0.5f, v * world.side, 90);
        lens.split(4);
        shake(0.25f);
        faint = Math.max(faint, 0.35f);
    }

    void kickTo(float dx, float dy) {
        kick(dx * world.side, dy);
    }

    /** 掌风把斗篷吹起来 */
    void blown(float v) {
        surge(0.9f, v * world.side, 160);
    }

    void ground(float x) {
        gashX[nextGash] = x;
        gashT[nextGash] = 0;
        nextGash = (nextGash + 1) % gashT.length;
    }

    void incant() {
        incant = 0;
    }

    /** 摔出去 */
    void hurl(float dir, float vx, float vy) {
        hero.set(Hero.THROWN);
        hero.vx = dir * vx * world.side;
        hero.vy = vy;
        hero.grounded = false;
        hero.high = true;
        guard = Math.max(guard, 0.7f);
    }

    /** 挑上天：留着手脚，半空里脱得了身 */
    void toss(float vx, float vy) {
        hero.vx = vx * world.side;
        hero.vy = vy;
        hero.y += 6;
        hero.airDashed = hero.flipUsed = false;
        guard = Math.min(guard, 0.34f);
    }

    /** 棺材关不关得住人 */
    boolean grab() {
        if (act != FIGHT || guard > 0 || fading >= 0 || combat.ultAge >= 0) return false;
        hero.guarding = false;
        hero.set(Hero.IDLE);
        hero.vx = hero.vy = 0;
        cancel();
        shake(0.9f);
        lens.split(10);
        return true;
    }

    void freed(float x, float y) {
        guard = 0.9f;
        hero.bounce();
        hero.vy = 420;
        white = 0.35f;
        say("劈开了");
        gale.puff(Gale.CROSS, x, y + 140, 1, 0, 1.3f, 0.34f).wash = 0xFFB0A0FF;
        gale.beam(x, y + 140, 1, 420, 200, 0.3f, true);
        gale.beam(x, y + 140, -1, 420, 200, 0.3f, true);
        gale.air(x, y + 140, 40, 1700, 80);
        lens.still(0.05f);
        lens.split(14);
        lens.rush(0.12f);
        hitStop(0.10f);
        shake(1);
        cue(Cue.COFFIN, 1);
        combat.energy = Math.min(1, combat.energy + 0.12f);
        skim.haptic(3);
    }

    void crushed(float x, float y) {
        guard = 0;
        white = 0.2f;
        gale.puff(Gale.NOVA, x, y + 130, 1, 0, 1.1f, 0.36f).growX = 1.2f;
        cue(Cue.VOID, 1);
        shake(1);
        combat.wound(hero.x, hero.y + 70, Ancestor.TOMB);
        souls = Math.max(god ? 1 : 0, souls - 0.5f);
    }

    /** 两股气浪顶上了：人钉在原地，撑着罩子往前推 */
    private void engage() {
        cue(Cue.SHOCK, 0);
        cue(Cue.WARD, 0);
        cancel();
        if ((boss.x - hero.x * world.side) * world.side < 0) about();
        shake(0.8f);
        hitStop(0.08f);
        lens.split(10);
        white = 0.25f;
        boss.y = altar.floor(boss.x, boss.y + 30);
    }

    private float press;

    private void hold() {
        float d0 = boss.x - hero.x * world.side, way = d0 >= 0 ? 1 : -1; // 气一顶上，两个人各往后滑开，中间才摆得下两道气
        if (Math.abs(d0) < 560) {
            boss.x = M.approach(boss.x, M.clamp(hero.x * world.side + way * 570, 130, Altar.WIDE - 130), 9, STEP);
            float left = 560 - Math.abs(boss.x - hero.x * world.side);
            if (left > 20 && (boss.x < 140 || boss.x > Altar.WIDE - 140)) hero.x = M.approach(hero.x, hero.x - way * world.side * left, 9, STEP);
        }
        hero.guarding = true;
        if (hero.state != Hero.GUARD) hero.set(Hero.GUARD);
        hero.vigor = Math.max(hero.vigor, 60);
        hero.vx = 0;
        guard = 0.1f;
        press = M.approach(press, 0, 8, STEP);
        rumble(0.34f + 0.2f * press);
        float px = meetX();
        if (((int) (time * 120) & 3) == 0) gale.sparks(px, hero.y + 92, 2, 760, 0);
        gale.air(px, hero.y + 92, 90, 0, 22 + 16 * press);
        surge(0.5f, -500, 120);
    }

    /** 顶在哪儿 */
    float meetX() {
        float a = hero.x * world.side + boss.body.dir * -52, b = boss.x + boss.body.dir * 104;
        return M.lerp(a, b, M.clamp(boss.clash, 0.04f, 0.96f));
    }

    void clashed(boolean won) {
        hero.guarding = false;
        hero.set(Hero.IDLE);
        float px = boss.x + boss.body.dir * 60;
        gale.puff(Gale.NOVA, won ? px : hero.x * world.side, hero.y + 92, 1, 0, 1.0f, 0.4f).growX = 2;
        gale.air(px, hero.y + 92, 60, 1900, 100);
        gale.grit(px, hero.y + 30, 18, 720, 0);
        white = 0.3f;
        lens.still(0.06f);
        lens.split(16);
        lens.rush(0.16f);
        hitStop(0.14f);
        shake(1);
        cue(Cue.PALM, 1);
        skim.haptic(3);
        if (won) {
            guard = 0.8f;
            say("推过去了");
            gale.beam(hero.x * world.side - boss.body.dir * 50, hero.y + 96, -boss.body.dir, 900, 230, 0.44f, true);
            altar.smash(boss.x - 300, boss.x + 300, -boss.body.dir);
            combat.energy = Math.min(1, combat.energy + 0.15f);
            souls = Math.min(SOULS, souls + 0.5f);
        } else {
            guard = 0;
            gale.beam(boss.x + boss.body.dir * 80, hero.y + 96, boss.body.dir, 900, 230, 0.44f, false);
            combat.wound(hero.x - 40, hero.y + 70, Ancestor.CLASHED);
        }
    }

    /** 咒念全了：盖子合上 */
    void sealing() {
        cutin = 0;
        cancel();
        guard = Math.max(guard, 1.4f);
        shake(1);
    }

    /** 从里头劈开了整具棺 */
    void sundered(boolean mine) {
        white = 1;
        cutin = 9;
        lens.still(0.08f);
        lens.split(18);
        lens.rush(0.2f);
        shake(1);
        hitStop(0.12f);
        cue(Cue.COFFIN, 1);
        skim.haptic(3);
        say(mine ? "一刀，开棺" : "棺自己裂了");
        float hx = hero.x * world.side;
        gale.puff(Gale.CROSS, hx, hero.y + 120, 1, 0, 2.6f, 0.5f).wash = 0xFFC0B0FF;
        for (int i = 0; i < 3; i++) casket.burstAt(hx + 420 * (i - 1), hero.y + 260);
        souls = Math.min(SOULS, souls + 1);
        guard = 1;
    }

    /** 这一下点在较劲上了 */
    private void tapped() {
        if (casket.caught) casket.tap();
        else if (boss.clash >= 0) {
            boss.clash += 0.075f;
            press = 1;
            cue(Cue.HIT, 0);
            punch(0.02f);
            skim.haptic(1);
        }
    }

    @Override
    void down(int pointer, float x, float y) {
        if (act == FIGHT && (casket.caught || boss.clash >= 0) && !(y < 110 && Math.abs(x - skim.pauseX()) < 60)) {
            auto = false;
            tapped();
            return;
        }
        super.down(pointer, x, y);
    }

    @Override
    void act(int a) {
        if (a == 5 && !still() && boss.meet()) {
            engage();
            return;
        }
        if (a >= 5 && a <= 8 && !still() && boss.cracked()) boss.split(true);
        super.act(a);
    }

    @Override
    void rebirth() {
        casket.clear();
        gale.clear();
        swell = 0;
        cutin = 9;
        super.rebirth();
    }

    // ================================================================ 演出

    @Override
    void shifting() {
        casket.clear();
        super.shifting();
        gale.puff(Gale.NOVA, boss.x, boss.y + 96, 1, 0, 1, 0.4f).growX = 1.4f;
        gale.sparks(boss.x, boss.y + 100, 30, 800, 0);
    }

    @Override
    void finish() {
        if (act == END) return;
        boss.settleAll();
        casket.clear();
        boss.state = Ancestor.FALL;
        boss.t = 0;
        boss.y = altar.floor(boss.x, boss.y + 20);
        gale.puff(Gale.CROSS, boss.x, boss.y + 100, 1, 0, 1.6f, 0.5f).wash = 0xFFC0B0FF;
        gale.air(boss.x, boss.y + 90, 60, 1500, 90);
        super.finish();
    }

    private float startX;

    @Override
    void play(float dt) {
        cut += dt;
        dark = M.approach(dark, 0, 2.2f, dt);
        float hx = hero.x * world.side;
        switch (act) {
            case ENTER:
                flesh.stage = 0;
                flesh.dir = -1;
                flesh.pose(AncestorBody.STAND);
                flesh.step(dt, 0, 0);
                if (at(0.5f, dt)) cue(Cue.TIDE, 0);
                if (at(1.7f, dt)) cue(Cue.BOSS, 0);
                if (at(4.5f, dt)) { // 眼一抬，脚底下荡开一圈灰
                    gale.blast(boss.x, 0, 0.9f, 0.5f);
                    gale.air(boss.x, 60, 40, 1200, 50);
                    gale.dust(boss.x, 0, 14, 0, 420);
                    glint(boss.x - 20, 150);
                    cue(Cue.START, 0);
                    shake(0.5f);
                }
                if (cut > INTRO) {
                    act = FIGHT;
                    boss.state = Ancestor.FIGHT;
                    boss.met = true;
                    boss.begin(Ancestor.IDLE);
                    boss.rest(0.9f);
                }
                break;
            case SHIFT:
                turning(dt, hx);
                break;
            case END:
                ending(dt, hx);
                break;
            default:
                break;
        }
    }

    /** 换血：跪下去，看看自己的手，把背着的那只拿出来；海里的血往他身上倒灌，白发一寸寸变黑 */
    private void turning(float dt, float hx) {
        if (at(0.03f, dt)) startX = boss.x;
        boss.vx = boss.vy = 0;
        boss.y = M.approach(boss.y, altar.floor(boss.x, 400), 6, dt);
        flesh.gone = flesh.spin = 0;
        if (cut < 6.2f) flesh.dir = hx > boss.x ? 1 : -1;
        flesh.stage = cut < 6.35f ? 0 : 1;
        flesh.pose(cut < 0.35f ? AncestorBody.HIT : cut < 1.5f ? AncestorBody.KNEEL : cut < 3.0f ? AncestorBody.LOOK : cut < 4.3f ? AncestorBody.LEFT : cut < 6.35f ? AncestorBody.TURN : cut < 7.9f ? AncestorBody.ROAR : AncestorBody.STAND);
        float pull = M.smooth(4.2f, 5.0f, cut) * M.smooth(6.5f, 6.2f, cut);
        flesh.aura = Math.max(pull, M.smooth(6.3f, 6.5f, cut));
        flesh.shake = 0.7f * pull;
        if (cut < 1.6f && Math.abs(hx - boss.x) < 430) { // 散出来的气把人推开一段：换血的时候谁也别贴着他
            float way = hx >= boss.x ? 1 : -1;
            if (boss.x + way * 440 < 80 || boss.x + way * 440 > Altar.WIDE - 80) boss.x = M.approach(boss.x, boss.x - way * 120, 3, dt);
            hero.x = M.approach(hx, M.clamp(boss.x + way * 440, 80, Altar.WIDE - 80), 5, dt) * world.side;
        }
        flesh.step(dt, 0, -260 * pull);
        if (at(3.1f, dt)) cue(Cue.TICK, 1);
        if (at(4.3f, dt)) cue(Cue.VOID, 0);
        if (pull > 0.1f) { // 一缕缕血从海那边过来
            rumble(0.2f + 0.4f * pull);
            for (int i = 0; i < 3; i++) {
                float a = 0.5f + 0.9f * M.hash((int) (time * 60) * 3 + i), r = 620 + 300 * M.hash((int) (time * 60) * 5 + i), px = boss.x + M.cos(a) * r, py = boss.y + 90 + M.sin(a) * r;
                motes.emit(Motes.SPARK, px, py, (boss.x - px) * 2.1f, (boss.y + 90 - py) * 2.1f + 120, 5.5f, 0.46f, i == 0 ? 0xFFFFB0A8 : 0xFFE8202E);
            }
            if (((int) (cut * 60) % 9) == 0) {
                Gale.Puff f = gale.puff(Gale.WISP, boss.x + 260 * M.cos(cut * 9), boss.y + 150 + 90 * M.sin(cut * 7), M.sin(cut * 5) > 0 ? 1 : -1, 0.6f * M.sin(cut * 4), 0.7f, 0.34f);
                f.vx = (boss.x - f.x) * 2.4f;
                f.vy = (boss.y + 90 - f.y) * 2.4f;
                f.growX = f.growY = -1.6f;
                f.back = true;
            }
        }
        if (cut > 4.2f) alive = Math.max(alive, M.smooth(4.2f, 6.6f, cut));
        swell = pull;
        if (at(6.35f, dt)) { // 炸开
            white = 0.9f;
            Gale.Puff f = gale.puff(Gale.NOVA, boss.x, boss.y + 96, 1, 0, 1.0f, 0.5f);
            f.growX = f.growY = 2.6f;
            gale.blast(boss.x, boss.y, 2.0f, 0.7f);
            gale.air(boss.x, boss.y + 90, 50, 1600, 110);
            gale.dust(boss.x, boss.y, 20, 0, 620);
            altar.rubble(boss.x, boss.y, 12, 620, 0, 0.9f);
            altar.smash(boss.x - 420, boss.x + 420, 1);
            ground(boss.x);
            cue(Cue.BURST, 0);
            cue(Cue.ROAR, 2);
            cue(Cue.SHOCK, 0);
            shake(1);
            lens.split(18);
            lens.rush(0.2f);
            blown((hx > boss.x ? 1 : -1) * 900);
            skim.haptic(3);
        }
        if (cut > TURNED) {
            act = FIGHT;
            alive = 1;
            boss.risen();
        }
    }

    /** 收场：血气散尽，他低头看着自己化成灰；浪塌了，天开了 */
    private void ending(float dt, float hx) {
        flesh.stage = 1;
        flesh.gone = flesh.spin = 0;
        flesh.shake = 0;
        flesh.pose(cut < 0.5f ? AncestorBody.HIT : cut < 1.5f ? AncestorBody.KNEEL : AncestorBody.ASH);
        flesh.aura = 0;
        flesh.ash = M.smooth(3.4f, 8.0f, cut);
        flesh.step(dt, 0, 0);
        if (at(1.5f, dt)) cue(Cue.HUSH, 0);
        if (at(0.9f, dt)) combat.clear();
        dawn = M.smooth(3.0f, 6.5f, cut);
        alive = 1 - M.smooth(3.2f, 6.2f, cut);
        if (at(3.1f, dt)) cue(Cue.ALIGHT, 0);
        if (flesh.ash > 0.02f && flesh.ash < 0.98f) for (int i = 0; i < 2; i++) {
            float h = 170 * flesh.ash * M.hash((int) (time * 60) * 3 + i);
            motes.emit(Motes.PLUME, boss.x + 80 * (M.hash((int) (time * 60) * 7 + i) - 0.4f), boss.y + h + 10, 90 + 140 * M.hash((int) (time * 60) * 5 + i), 120 + 120 * M.hash((int) (time * 60) * 11 + i), 7, 1.6f, i == 0 ? 0xFF5A1822 : 0xFF38303A);
        }
        if (at(7.6f, dt)) cue(Cue.WIN, 0);
        if (cut > ENDING) {
            act = RESULT;
            cut = 0;
            ticks = Math.max(1, Math.round(fought * 10));
            record = skim.boutTime(Skim.GORE, ticks);
        }
    }

    @Override
    void frame(float dt) {
        float hx = hero.x * world.side, hy = hero.y;
        if (act == ENTER) { // 先看那道浪，再一点点推到他跟前
            wantX = cut < 1.3f ? 1420 : 1120;
            wantZ = cut < 1.3f ? 0.66f : 1.05f;
            wantY = 0;
            rate = 1.7f;
        } else if (act == SHIFT) {
            wantX = boss.x + (cut > 6.3f ? 0 : 30 * flesh.dir);
            wantZ = cut < 1.5f ? 1.25f : cut < 4.3f ? 1.5f : cut < 6.3f ? 1.16f : 0.74f;
            wantY = Math.max(0, boss.y - 60);
            rate = cut > 6.3f && cut < 7 ? 9 : 2.6f;
        } else if (act == END || act == RESULT) {
            wantX = (hx + boss.x) / 2;
            wantZ = act == RESULT || cut > 6.5f ? 0.80f : cut > 1.4f ? 1.30f : 1.1f;
            if (cut > 1.4f && cut < 6.5f && act == END) wantX = boss.x;
            wantY = act == END && cut < 6.5f ? Math.max(0, boss.y - 60) : 40;
            rate = 2.0f;
        } else if (casket.caught) {
            wantX = casket.x;
            wantY = casket.y + 20;
            wantZ = 1.22f;
            rate = 6;
        } else if (boss.clash >= 0) {
            wantX = (hx + boss.x) / 2;
            wantZ = 1.16f;
            wantY = Math.max(0, hy - 20);
            rate = 5;
        } else {
            boolean gone = boss.act == Ancestor.CHANT && boss.beat > 1;
            float bx = gone ? hx : boss.x, by = gone ? hy : boss.y;
            both(bx, by, 560, 0.64f, 1.16f);
            if (boss.act == Ancestor.TIDE || boss.tideT >= 0) wantZ = Math.min(wantZ, 0.74f);
            if (boss.act == Ancestor.CHANT && !gone) wantZ = Math.min(wantZ, 0.80f);
            if (casket.on()) wantZ = Math.min(wantZ, 0.90f);
            keep(bx, Math.max(hy, by) + 230);
            rate = warped > 0 ? 9 : 4.6f;
        }
        roll = 0;
    }

    // ================================================================ 绘制

    @Override
    void render(Gfx g) {
        float w = width, h = 720, ult = combat.ultAge;
        int side = world.side;
        place();
        warm(g);
        float dusk = Eclipse.dusk(ult), chest = hero.y + 88 * U, X = mid, Y = py(chest), night = alive * (1 - dawn), shut = boss.shut;
        boolean halted = Eclipse.halted(ult);
        body.soul.side = side;
        body.soul.warm = 0.55f - 0.25f * night;
        g.openLitLayer();
        g.save();
        float tilt = 2.2f * trauma * trauma * (M.noise(time * 23 + 37) - 0.5f) * M.DEG, c = M.cos(tilt), s = M.sin(tilt), mx = w / 2, my = h * 0.62f;
        if (halted) g.openLayer(24, false);
        boolean soft = Lens.soft(lens.back);
        if (soft) g.openLayer(Gfx.LAYER_PAD, false);
        altar.sky(g, mesh, w, h, camX, camY, z, alive, swell);
        altar.ruins(g, w, camX, py(0) - Altar.WALK * z, z, night);
        if (dawn > 0.01f) { // 天开了：一道道光从云里下来
            mesh.begin(g);
            mesh.additive(true);
            for (int i = 0; i < 7; i++) {
                float a = 1.05f + 0.16f * i + 0.03f * M.sin(time * 0.4f + i), len = 1100, k = dawn * (0.055f + 0.03f * M.sin(time * 0.7f + i * 2)), x0 = w * 0.34f + 70 * i, half = 0.035f + 0.03f * M.hash(i);
                for (int q = -1; q <= 1; q += 2) mesh.quad(x0, -60, x0, -60, x0 + M.cos(a + q * half) * len, -60 + M.sin(a + q * half) * len, x0 + M.cos(a) * len, -60 + M.sin(a) * len, M.alpha(0xFFFFF4E4, k * 1.5f), M.alpha(0xFFFFF4E4, k * 1.5f), 0x00FFF4E4, 0x00FFF4E4);
            }
            mesh.end();
        }
        if (soft) g.closeLayer(lens.back, 0, null, null);
        g.save();
        g.affine(c, s, -s, c, mx - (c * mx - s * my), my - (s * mx + c * my));
        if (dusk > 0.01f) g.rect(-80, -80, w + 80, h + 80, M.alpha(0xFF0A0614, 0.72f * dusk));
        if (ult >= 0) {
            eclipse.orb(g, ult, X + 16 * z * side, Y, 1.55f * z);
            g.save();
            mirror(g);
            arts.spirits(g, ult, w, h);
            g.restore();
        }
        float left = land.camX + mid - mid / z - 40, right = land.camX + mid + (w - mid) / z + 40;
        seenL = left + 40;
        seenR = right - 40;
        g.save();
        zoomTo(g);
        altar.ground(g, mesh, land, left, right, night, redden);
        altar.props(g, mesh, land, left, right, night);
        altar.bits(g, land, night, false);
        g.restore();
        if (dusk > 0.01f) g.rect(-80, -80, w + 80, h + 80, M.alpha(0xFF0A0614, 0.34f * dusk));
        if (gloom > 0.01f) { // 黑棺：四下一暗，两个大字立在人后头
            g.rect(-80, -80, w + 80, h + 80, M.alpha(0xFF0A0518, 0.66f * gloom));
        }
        if (shut > 0.01f) { // 黑棺全咏：天地一寸寸暗下去，最后只剩人
            g.rect(-80, -80, w + 80, h + 80, M.alpha(0xFF050308, shut));
            seams(g, w, h);
        }
        if (gloom > 0.01f) banner(g, w);
        g.save();
        zoomTo(g);
        scars(g);
        danger(g);
        flesh.shade(g, mesh, land, boss.x, altar.floor(boss.x, boss.y + 12), boss.y - altar.floor(boss.x, boss.y + 12));
        casket.behind(g, mesh, land);
        sea(g, false);
        gale.draw(g, land, true);
        if (shut < 0.97f) behindHim(g);
        flesh.draw(g, land, boss.x, boss.y);
        if (shut < 0.97f) onHim(g);
        else eyes(g);
        stones(g);
        if (!halted && !casket.caught) actor(g);
        casket.front(g, mesh, land);
        over(g);
        altar.bits(g, land, night, true);
        gale.draw(g, land, false);
        motes.draw(g, as, land, mesh);
        sparkle(g);
        g.restore();
        g.restore();
        if (halted) {
            float palmX = px(tapX * side), palmY = py(tapY);
            float rx = M.clamp(px(riftRealX), -w * 0.05f, w * 1.05f), ry = M.clamp(py(riftRealY), h * 0.10f, h * 0.90f), dx = rx - X, dy = ry - Y;
            if (!riftLocked || M.hypot(dx, dy) < 48) {
                dx = side;
                dy = -0.22f;
            } else if (Math.abs(dy) < Math.abs(dx) * 0.14f) dy = -Math.abs(dx) * 0.18f;
            g.closeLayer(0, Shaders.HALT, eclipse.lens(ult, palmX, palmY, rx, ry, dx, dy, z, time), as.noise);
            eclipse.shards(g, ult, false);
            g.save();
            zoomTo(g);
            actor(g);
            g.restore();
        }
        if (ult >= 0) {
            eclipse.seals(g, ult, view, hero.rig, side, w, z, view.sx(hero.x, 0), oy);
            if (halted) eclipse.shards(g, ult, true);
        }
        g.save();
        mirror(g);
        fx.screen(g, view, w, h);
        g.restore();
        if (shut < 0.5f) altar.drift(g, mesh, w, h, camX, night);
        g.restore();
        g.closeLayer(0, Paints.GRADE, grade(w, X, Y), as.noise);
        if (ult >= 0) eclipse.title(g, ult, w, h, safeLeft);
        film(g, w, h);
        if (dark > 0.01f) g.rect(-4, -4, w + 4, h + 4, M.alpha(0xFF0A0612, dark));
        hud(g, w, h);
    }

    @Override
    void hud(Gfx g, float w, float h) {
        if (act == FIGHT) { // 一阶段天是亮的：顶上压一层暗，招名和提示才读得清
            int c = M.alpha(0xFF0E0A12, 0.50f - 0.16f * alive);
            mesh.begin(g);
            mesh.rect(-4, -4, w + 4, 96, c, M.alpha(c, 0.62f * (c >>> 24) / 255f));
            mesh.rect(-4, 96, w + 4, 210, M.alpha(c, 0.62f * (c >>> 24) / 255f), c & 0xFFFFFF);
            mesh.end();
        }
        super.hud(g, w, h);
    }

    private void warm(Gfx g) {
        if (warms >= 12) return;
        Tex t = warms < 4 ? altar.tex(warms) : warms < 9 ? flesh.p.sheet(warms - 4) : shots[warms - 9];
        altar.image(g, t, 0, 0, 1, 1, -9, -9, -8, -8, 0x01FFFFFF, 0x01FFFFFF);
        warms++;
    }

    /** 地上砸出来的裂：刚砸开是红的，慢慢凉下去 */
    private void scars(Gfx g) {
        for (int i = 0; i < gashT.length; i++) {
            float t = gashT[i];
            if (t > 7) continue;
            float a = M.smooth(7, 4.5f, t), hot = M.smooth(1.3f, 0, t), grow = M.smooth(0, 0.10f, t), x = land.sx(gashX[i], 0), y = land.sy(0, 0) + 6;
            mesh.begin(g);
            for (int k = 0; k < 9; k++) {
                float ang = k * M.TAU / 9 + M.hash(i * 31 + k), len = (90 + 130 * M.hash(i * 17 + k * 3)) * grow, qx = x, qy = y;
                for (int j = 1; j <= 3; j++) {
                    float na = ang + 0.5f * (M.hash(i * 7 + k * 5 + j) - 0.5f), nx = x + M.cos(na) * len * j / 3, ny = y + M.sin(na) * len * 0.24f * j / 3, wd = 5.4f - 1.5f * j;
                    mesh.line(qx, qy, nx, ny, wd + 1.4f, wd - 0.6f, M.alpha(0xFF0E070A, 0.85f * a), M.alpha(0xFF0E070A, 0.6f * a));
                    if (hot > 0.02f) mesh.line(qx, qy, nx, ny, wd * 0.55f, wd * 0.3f, M.alpha(0xFFFF5040, hot), M.alpha(0xFFFF2030, hot * 0.7f));
                    qx = nx;
                    qy = ny;
                }
            }
            mesh.end();
            if (hot > 0.02f) g.glow(x, y, 200, M.alpha(0xFFFF2A30, 0.35f * hot), true);
        }
    }

    /** 要来的重招先在地上亮出来：破空掌一条线，血罡一个圈，推海一道沿 */
    private void danger(Gfx g) {
        Ancestor b = boss;
        if (b.act == Ancestor.GUST && b.beat == 0 || b.act == Ancestor.CLASH && b.clash < 0 && b.beat == 0) {
            float u = b.act == Ancestor.GUST ? M.smooth(0.1f, 0.5f, b.t) : M.smooth(0.3f, 1.1f, b.t), x0 = land.sx(b.x + flesh.dir * 90, 0), x1 = land.sx(b.x + flesh.dir * 1150, 0), y = land.sy(b.y + 112, 0), q = (b.act == Ancestor.GUST ? 46 : 70) * (1.25f - 0.25f * u);
            int c = M.alpha(0xFFFF3040, 0.34f * u);
            mesh.begin(g);
            mesh.quad(x0, y - q, x1, y - q, x1, y, x0, y, c & 0xFFFFFF, 0, 0, c); // 中间红、两边化开的一条路
            mesh.quad(x0, y, x1, y, x1, y + q, x0, y + q, c, 0, 0, c & 0xFFFFFF);
            for (int i = 0; i < 18; i++) { // 气一缕缕往他掌心里倒吸
                float n = (b.t * (1.5f + M.hash(i * 5)) + M.hash(i * 3)) % 1, far = 1 - n, oy = (M.hash(i * 7 + 2) - 0.5f) * 2.3f * q * (0.25f + 0.75f * far), len = 0.05f + 0.10f * far;
                float xa = M.lerp(x0, x1, far * 0.8f), xb = M.lerp(x0, x1, Math.min(1, far * 0.8f + len));
                mesh.line(xa, y + oy, xb, y + oy * 1.12f, 3.2f * u, 0.3f, M.alpha(0xFFFF9A98, 0.85f * u * M.sin(n * M.PI)), 0x00FF6A70);
            }
            mesh.end();
        }
        if (b.act == Ancestor.BURST && b.beat == 0) {
            float u = M.smooth(0, 0.3f, b.t), x = land.sx(b.x, 0), y = land.sy(b.y + 100, 0);
            mesh.begin(g);
            for (int i = 0; i < 5; i++) { // 几段绕着转的弧，越收越紧
                float a = i * M.TAU / 5 + b.t * 5, r = 262 * (1.35f - 0.35f * u);
                for (int k = 0; k < 8; k++) {
                    float a0 = a + k * 0.11f, a1 = a0 + 0.115f, wd = 9 * M.sin((k + 0.5f) / 8 * M.PI) * u;
                    mesh.line(x + M.cos(a0) * r, y + M.sin(a0) * r, x + M.cos(a1) * r, y + M.sin(a1) * r, wd, M.alpha(0xFFFF6A70, 0.85f * u));
                }
            }
            mesh.haze(x, y, 262, 262, M.alpha(0xFFFF2030, 0.22f * u));
            mesh.end();
        }
        for (Ancestor.Spike q : b.spikes) { // 棺钉落下来的地方
            if (!q.live || q.t > 0.6f) continue;
            float u = q.t / 0.58f, gy = altar.floor(q.x, 400), x = land.sx(q.x, 0), y = land.sy(gy, 0);
            mesh.begin(g);
            mesh.haze(x, y, 70 - 26 * u, 11, M.alpha(0xFF050308, 0.4f + 0.5f * u));
            mesh.line(x, y, x, y - 420, 3, 1, M.alpha(0xFFB49CFF, 0.5f * u), 0x00B49CFF);
            mesh.end();
        }
    }

    /** 他身后腾着的气 */
    private void behindHim(Gfx g) {
        float a = flesh.aura * (1 - flesh.gone) * flesh.alpha;
        if (a < 0.05f) return;
        g.glow(land.sx(boss.x, 0), land.sy(boss.y + 90, 0), 230, M.alpha(0xFFFF2034, 0.20f * a), true);
        for (int i = 0; i < 4; i++) {
            float u = (time * (1.25f + 0.2f * i) + i * 0.27f) % 1, k = (0.30f + 0.30f * a) * (0.8f + 0.5f * M.hash(i)), ox = (i - 1.5f) * 42 + 8 * M.sin(time * 3 + i);
            gale.put(g, land, GoreArt.FLAME0 + i, boss.x + ox, boss.y + 12 + 50 * u, i % 2 == 0 ? 1 : -1, 0.10f * M.sin(time * 4 + i), k * (1 - 0.3f * u), k * (0.9f + 0.7f * u), 0.55f * a * M.sin(u * M.PI));
        }
    }

    /** 手上聚着的气、对掌、擒龙手 */
    private void onHim(Gfx g) {
        Ancestor b = boss;
        float d = flesh.dir;
        if (b.act == Ancestor.GUST && b.beat == 0 || b.act == Ancestor.TIDE && b.beat == 0) { // 掌心一团压紧的气
            float u = M.smooth(0, 0.5f, b.t), hx = b.x + d * 36, hy = b.y + 84, r = 30 + 26 * u;
            g.glow(land.sx(hx, 0), land.sy(hy, 0), r * 3, M.alpha(0xFFFF2030, 0.5f * u), true);
            gale.put(g, land, GoreArt.WISP, hx, hy, d, time * 9, 0.30f * (1.4f - 0.4f * u), 0.30f * (1.4f - 0.4f * u), 0.9f * u);
            g.glow(land.sx(hx, 0), land.sy(hy, 0), r * 0.7f, M.alpha(0xFFFFF0E8, 0.9f * u), true);
        }
        if (b.act == Ancestor.CLASH && b.clash < 0 && b.beat == 0) {
            float u = M.smooth(0, 0.7f, b.t), hx = b.x + d * 110, hy = b.y + 128;
            g.glow(land.sx(hx, 0), land.sy(hy, 0), 190 * u, M.alpha(0xFFFF2030, 0.5f), true);
            gale.put(g, land, GoreArt.NOVA, hx, hy, d, -time * 5, 0.30f * u, 0.36f * u, 0.9f * u);
            g.glow(land.sx(hx, 0), land.sy(hy, 0), 44 * u, M.alpha(0xFFFFF0E8, 0.95f), true);
            if (b.t > 0.34f && hero.grounded && Math.abs(hero.x * world.side - b.x) < 640) {
                float p = 0.6f + 0.4f * M.sin(time * 18);
                g.text("普攻 · 对掌", land.sx(hero.x * world.side, 0), land.sy(hero.y + 196, 0), 30, M.alpha(0xFFFFE0C0, p), Gfx.CENTER);
            }
        }
        if (b.act == Ancestor.GRASP && b.beat == 0) {
            float u = M.smooth(0.05f, 0.6f, b.t);
            gale.put(g, land, GoreArt.RAKE, b.x + d * (170 + 150 * u), b.y + 112, d, 0.1f * M.sin(time * 20), 0.7f + 1.1f * u, 0.6f + 0.5f * u, 0.32f * u);
            gale.put(g, land, GoreArt.COIL, b.x + d * 130, b.y + 116, d, M.PI / 2, 0.4f, 0.5f + 0.4f * u, 0.7f * u);
        }
        if (b.clash >= 0) { // 两股气浪顶在一块儿
            float px = meetX(), y = hero.y + 94, from = b.x + d * 96, to = hero.x * world.side - d * 50, f = 0.9f + 0.1f * M.sin(time * 60);
            int fr = ((int) (time * 24) & 1);
            gale.put(g, land, fr == 0 ? GoreArt.BEAM3 : GoreArt.BEAM2, from, y, d, 0, Math.abs(px - from) / 395 + 0.05f, 0.95f * f, 1);
            gale.put(g, land, fr == 0 ? GoreArt.VIOLET1 : GoreArt.VIOLET0, to, y, -d, 0, Math.abs(px - to) / 395 + 0.05f, 0.95f * f, 1);
            gale.put(g, land, GoreArt.NOVA, px, y, 1, time * 7, 0.30f + 0.05f * M.sin(time * 50), 0.46f, 0.9f);
            gale.put(g, land, GoreArt.GUARD, px, y + 20, 1, 0, 0.42f, 0.72f * f, 0.9f);
            gale.put(g, land, GoreArt.GUARD, px, y - 20, 1, M.PI, 0.42f, 0.34f * f, 0.8f);
            g.glow(land.sx(px, 0), land.sy(y, 0), 210, M.alpha(0xFFFFE8F0, 0.28f + 0.2f * press), true);
        }
    }

    /** 棺里只看得见的那双眼 */
    private void eyes(Gfx g) {
        if (boss.darkT < 0) return;
        float t = boss.darkT, a = M.smooth(0, 0.12f, t) * M.smooth(0.95f, 0.7f, t), x = land.sx(boss.darkX, 0), y = land.sy(hero.y + 138, 0), open = M.sin(Math.min(1, t / 0.5f) * M.PI / 2);
        for (int i = 0; i < 2; i++) {
            float ex = x + boss.darkDir * (i == 0 ? 16 : -6);
            g.glow(ex, y, 46, M.alpha(0xFFFF1828, 0.6f * a), true);
            mesh.begin(g).oval(ex, y, 8.5f, 4.4f * open, M.alpha(0xFFFF4A50, a), M.alpha(0xFFE01020, a));
            mesh.oval(ex, y, 3, 3.4f * open, M.alpha(0xFFFFF0E0, a), M.alpha(0xFFFFF0E0, a));
            mesh.end();
        }
        if (t > 0.40f && t < 0.66f) { // 出手前那一线
            float u = (t - 0.40f) / 0.26f;
            mesh.begin(g);
            mesh.additive(true);
            mesh.line(x, y + 50, x + boss.darkDir * 720 * u, y + 50, 7, 0.5f, M.alpha(0xFFFF2030, 0.9f), 0x00FF2030);
            mesh.end();
        }
    }

    /** 一道裂缝的走法：从边上往里，每次对折都往旁边错一点，越分越碎 */
    private static float stray(int seed, float u) {
        float v = 0, amp = 1, f = 3;
        for (int o = 0; o < 4; o++) {
            float q = u * f, i = (float) Math.floor(q), a = M.hash((int) i * 7 + seed * 31 + o * 101) - 0.5f, b = M.hash((int) i * 7 + 7 + seed * 31 + o * 101) - 0.5f;
            v += amp * M.lerp(a, b, q - i);
            amp *= 0.52f;
            f *= 2.3f;
        }
        return v;
    }

    /** {起点横（几分之几屏宽）、从上还是从下、走多深、往哪边斜} */
    private static final float[][] SEAM = {{0.20f, 1, 0.92f, 90}, {0.74f, -1, 0.80f, -120}, {0.47f, 1, 0.70f, -60}, {0.04f, -1, 0.86f, 150}};

    /** 棺里：四壁的雕纹隐隐约约，裂缝一道一道，外头的天光从缝里斜着照进来 */
    private void seams(Gfx g, float w, float h) {
        float n = boss.cracks, deep = M.smooth(0.9f, 1, boss.shut);
        if (deep <= 0.01f) return;
        float wall = deep * (0.05f + 0.05f * n);
        for (int i = -1; i <= 1; i++) casket.slab(g, GoreArt.C_FACE, w * 0.5f + i * w * 0.40f - camX * 0.02f % 40, h + 60, w * 0.40f / 208, (h + 120) / 461, wall);
        if (n <= 0.01f) return;
        float pulse = boss.cracked() ? 0.78f + 0.22f * M.sin(time * 9) : 0.9f;
        g.lumen(true);
        for (int i = 0; i < 4; i++) {
            float a = M.clamp(n - i, 0, 1) * pulse;
            if (a <= 0) continue;
            float[] e = SEAM[i];
            float way = e[1], y0 = way > 0 ? -8 : h + 8, reach = e[2] * h * (0.55f + 0.45f * M.clamp(n - i, 0, 1));
            int parts = 22;
            mesh.begin(g);
            mesh.additive(true);
            for (int k = 0; k < parts; k++) { // 光柱
                float u0 = k / (float) parts, u1 = (k + 1) / (float) parts, b = a * 0.085f * (1 - u0) * (0.5f + 0.9f * M.hash(i * 19 + k));
                float xa = e[0] * w + e[3] * u0 + 120 * stray(i, u0), xb = e[0] * w + e[3] * u1 + 120 * stray(i, u1), ya = y0 + way * reach * u0, yb = y0 + way * reach * u1;
                mesh.quad(xa, ya, xb, yb, xb + 300, yb + 420, xa + 300, ya + 420, M.alpha(0xFFD8D0FF, b), M.alpha(0xFFD8D0FF, b), 0x00D8D0FF, 0x00D8D0FF);
            }
            mesh.end();
            mesh.begin(g);
            for (int k = 0; k < parts; k++) {
                float u0 = k / (float) parts, u1 = (k + 1) / (float) parts, w0 = (boss.cracked() ? 26 : 15) * a * (1 - u0) * (0.55f + 0.7f * M.hash(i * 11 + k)) + 1.2f, w1 = (boss.cracked() ? 26 : 15) * a * (1 - u1) * (0.55f + 0.7f * M.hash(i * 11 + k + 1)) + 0.8f;
                float xa = e[0] * w + e[3] * u0 + 120 * stray(i, u0), xb = e[0] * w + e[3] * u1 + 120 * stray(i, u1), ya = y0 + way * reach * u0, yb = y0 + way * reach * u1;
                mesh.line(xa, ya, xb, yb, w0 + 4, w1 + 4, M.alpha(0xFF8C7AE0, 0.5f * a), M.alpha(0xFF8C7AE0, 0.5f * a));
                mesh.line(xa, ya, xb, yb, w0, w1, M.alpha(0xFFFBF8FF, a), M.alpha(0xFFFBF8FF, a));
                if (k % 5 == 2) { // 岔出去的细缝
                    float s = M.hash(i * 5 + k) < 0.5f ? -1 : 1, px = xb, py = yb;
                    for (int q = 1; q <= 5; q++) {
                        float nx = xb + s * (26 * q + 16 * (M.hash(k * 9 + q + i) - 0.5f)), ny = yb + way * (20 * q + 22 * (M.hash(k * 5 + q * 3 + i) - 0.5f));
                        mesh.line(px, py, nx, ny, w1 * 0.42f * (1 - (q - 1) / 5f) + 0.5f, w1 * 0.42f * (1 - q / 5f) + 0.3f, M.alpha(0xFFEDE8FF, 0.9f * a), M.alpha(0xFFEDE8FF, 0.9f * a));
                        px = nx;
                        py = ny;
                    }
                }
            }
            mesh.end();
            g.glow(e[0] * w + e[3] * 0.1f, y0 + way * 40, 360, M.alpha(0xFFB8A8FF, 0.34f * a), true);
        }
        g.lumen(false);
    }

    private void stones(Gfx g) {
        Puppet p = flesh.p;
        for (Ancestor.Stone s : boss.stones) {
            if (!s.live) continue;
            float x = land.sx(s.x, 0), y = land.sy(s.y, 0), hot = s.state == 0 ? M.smooth(s.go - 0.25f, s.go, s.t) : 1;
            if (s.state > 0) {
                float l = M.hypot(s.vx, s.vy) + 1;
                mesh.begin(g);
                mesh.line(x, y, x - s.vx / l * 190, y + s.vy / l * 190, 54, 2, M.alpha(s.state == 2 ? 0xFF9A80FF : 0xFFFF3A44, 0.5f), 0);
                mesh.end();
            }
            g.glow(x, y, 110, M.alpha(s.state == 2 ? 0xFF8A6CFF : 0xFFFF2A38, 0.35f * hot), true);
            p.begin(g, 4, x, y, 1);
            p.rimColor = s.state == 2 ? 0xFFB8A4FF : 0xFFFF5A60;
            p.rimGain = 0.4f + 0.6f * hot;
            p.at(0, 0, s.rot, 0.46f, 0.46f);
            p.at(0, -100, 0);
            p.put(GoreArt.A_SLAB0 + s.kind);
            p.end();
            p.rimColor = 0xFFC8BCFF;
            p.rimGain = 1;
        }
    }

    /** 盖在人前头的：贴地的气浪、推过来的海、天上钉下来的钉子 */
    private void over(Gfx g) {
        for (Ancestor.Crest c : boss.crests) {
            if (!c.live) continue;
            float a = M.smooth(1.25f, 0.8f, c.t), d = Math.signum(c.v), k = c.tall / 70f;
            for (int i = 2; i >= 0; i--) { // 一丛往前扑的火苗，后头拖着低的
                float u = (time * 9 + i * 0.37f) % 1, x = c.x - d * (i * 40 - 10), s = (0.50f - 0.11f * i) * k * (0.9f + 0.2f * u);
                gale.put(g, land, GoreArt.FLAME0 + (i * 2 + (int) (time * 14)) % 4, x, -4, d, -0.42f * d, s * 0.9f, s, a);
            }
            gale.put(g, land, GoreArt.BLAST1, c.x - d * 30, 0, d, 0, 0.34f * k, 0.5f * k, a * 0.9f);
            g.glow(land.sx(c.x, 0), land.sy(24, 0), 120, M.alpha(0xFFFF2A38, 0.4f * a), true);
        }
        sea(g, true);
        for (Ancestor.Spike s : boss.spikes) {
            if (!s.live) continue;
            float gy = altar.floor(s.x, 400), u = M.clamp((s.t - 0.40f) / 0.18f, 0, 1), y = s.t < 0.58f ? M.lerp(1100, gy - 14, u * u) : gy - 14, a = M.smooth(1.7f, 1.35f, s.t);
            if (s.t > 0.40f) casket.nail(g, land, s.kind, s.x + (s.t < 0.72f && s.t > 0.58f ? 4 * M.sin(s.t * 120) : 0), y, 1.25f, a);
        }
    }

    /** 推过来的血海。大浪立在人后头，人前头只有齐膝的那一道：踩在高处、跳起来的，看得出是从浪上过去的 */
    private void sea(Gfx g, boolean front) {
        if (boss.tideT < 0) return;
        float d = boss.tideDir, x = boss.tideX, in = M.smooth(0, 0.22f, boss.tideT);
        if (!front) {
            g.glow(land.sx(x, 0), land.sy(110, 0), 420, M.alpha(0xFFFF1828, 0.22f * in), true);
            float k = 0.74f * in;
            gale.put(g, land, GoreArt.WAVE, x - d * 230, -30, d, -0.05f * d, k * 0.95f, k * 0.74f, 0.85f);
            gale.put(g, land, GoreArt.WAVE, x - d * 40, -18 + 6 * M.sin(time * 11), d, 0.04f * M.sin(time * 7) * d, k, k * (1 + 0.05f * M.sin(time * 9)), 1);
            return;
        }
        float y = land.sy(0, 0);
        mesh.begin(g);
        for (int i = 0; i < 26; i++) { // 浪后头拖着的一片水，起起伏伏地低下去
            float u0 = i / 26f, u1 = (i + 1) / 26f, a = M.smooth(1, 0.35f, u1), x0 = x + d * (40 - 860 * u0), x1 = x + d * (40 - 860 * u1);
            float h0 = swash(u0, x0) * in, h1 = swash(u1, x1) * in;
            int top = M.alpha(M.mix(0xFFE02838, 0xFF74101E, u0), 0.92f * a), low = M.alpha(0xFF34060C, 0.85f * a);
            mesh.quad(land.sx(x0, 0), y - h0, land.sx(x1, 0), y - h1, land.sx(x1, 0), y + 26, land.sx(x0, 0), y + 26, top, top, low, low);
            mesh.line(land.sx(x0, 0), y - h0, land.sx(x1, 0), y - h1, 3.2f * (1 - u0), 3.2f * (1 - u1), M.alpha(0xFFFFD8D4, 0.8f * a), M.alpha(0xFFFFD8D4, 0.8f * a));
        }
        mesh.end();
        for (int i = 2; i >= 0; i--) {
            float q = (time * 1.9f + i * 0.33f) % 1, k = (0.25f + 0.06f * q) * in;
            gale.put(g, land, GoreArt.WAVE, x - d * (150 * i - 70 * q), -14, d, 0.06f * d * M.sin(time * 8 + i), k * 1.15f, k, i == 0 ? 1 : 0.75f);
        }
        gale.put(g, land, ((int) (time * 16) & 1) == 0 ? GoreArt.BLAST1 : GoreArt.BLAST2, x + d * 30, -8, d, 0, 0.42f, 0.28f, 0.8f * in);
    }

    private float swash(float u, float x) {
        return (52 - 44 * u) * (1 + 0.22f * M.sin(x * 0.021f + time * 9) + 0.12f * M.sin(x * 0.047f - time * 13));
    }

    /** 四角的一闪 */
    private void sparkle(Gfx g) {
        float t = star[2];
        if (t > 0.26f) return;
        float u = t / 0.26f, r = 74 * M.sin(u * M.PI), x = land.sx(star[0], 0), y = land.sy(star[1], 0);
        g.glow(x, y, r * 1.5f, 0x90FF3040, true);
        mesh.begin(g);
        for (int i = 0; i < 4; i++) {
            float a = i * M.PI / 2 + u * 0.7f, b = a + M.PI / 2, l = i % 2 == 0 ? r : r * 0.55f;
            mesh.tri(x + M.cos(a) * l, y + M.sin(a) * l, x + M.cos(b) * 5, y + M.sin(b) * 5, x - M.cos(b) * 5, y - M.sin(b) * 5, 0xFFFFF0EA);
        }
        mesh.end();
    }

    // ---------------------------------------------------------------- 题名、特写、咒文

    private void bars(Gfx g, float w, float h, float b) {
        if (b < 0.5f) return;
        g.rect(-4, -4, w + 4, b, 0xFA060306);
        g.rect(-4, h - b, w + 4, h + 4, 0xFA060306);
    }

    /** 特写：整幅推近，边上压暗 */
    private void close(Gfx g, Tex t, float w, float h, float a, float u, float from, float to, float ax) {
        if (a < 0.005f) return;
        float k = Math.max(w / t.w, h / t.h) * M.lerp(from, to, u), pw = t.w * k, ph = t.h * k, x = (w - pw) * ax, y = (h - ph) * 0.42f;
        altar.image(g, t, 0.5f, 0.5f, t.w - 0.5f, t.h - 0.5f, x, y, x + pw, y + ph, M.alpha(-1, a), M.alpha(-1, a));
    }

    /** 招名立在人后头：不挡招，又躲不开 */
    private void banner(Gfx g, float w) {
        if (boss.act == Ancestor.CHANT) { // 全咏：一句一列，从右往左写满整面天
            if (boss.beat > 0) return;
            for (int i = 0; i <= Math.min(boss.verse, 4); i++) {
                float t = boss.t - i * Ancestor.LINE, a = i == boss.verse ? 1 : 0.30f + 0.3f * M.smooth(0.5f, 0, t - Ancestor.LINE), x = w * (0.71f - 0.135f * i);
                if (i == boss.verse) g.glow(x, 330, 300, M.alpha(i == 4 ? 0xFFFF3040 : 0xFF6A40E0, 0.30f * gloom), true);
                column(g, Ancestor.VERSE[i], x, 214, i == 4 ? 96 : 66, i == 4 ? 104 : 70, M.alpha(i == 4 ? 0xFFFF6A74 : 0xFFEFE6FF, a * gloom), t, 0.07f);
            }
            return;
        }
        if (incant > 1.9f) return;
        float a = M.smooth(0, 0.06f, incant) * M.smooth(1.9f, 1.45f, incant), x = w * 0.45f, drift = 10 * incant;
        g.glow(x, 300, 430, M.alpha(0xFF6A40E0, 0.34f * a), true);
        column(g, "破道之九十", x - 145 - drift, 200, 40, 50, M.alpha(0xFFBFAEF0, a), incant, 0.02f);
        column(g, "黑棺", x + drift * 0.4f, 318, 222, 232, M.alpha(0xFFEFE6FF, 0.92f * a), incant - 0.08f, 0.13f);
    }

    /** 竖着写的一行 */
    private void column(Gfx g, String s, float x, float y, float size, float gap, int c, float t, float each) {
        for (int i = 0; i < s.length(); i++) {
            float in = M.smooth(i * each, i * each + 0.16f, t);
            if (in <= 0) continue;
            String one = s.substring(i, i + 1);
            float yy = y + i * gap, k = size * (1 + 0.5f * (1 - in));
            g.text(one, x + size * 0.05f, yy + size * 0.05f, k, M.alpha(0xD0060306, in * (c >>> 24) / 255f), Gfx.CENTER);
            g.text(one, x, yy, k, M.alpha(c, in * (c >>> 24) / 255f), Gfx.CENTER);
        }
    }

    private void film(Gfx g, float w, float h) {
        if (act == ENTER) {
            float t = cut, a = M.smooth(1.7f, 1.85f, t) * M.smooth(4.45f, 4.2f, t), u = M.smooth(1.7f, 4.4f, t);
            close(g, shots[0], w, h, a, u, 1.16f, 1.04f, 0.5f);
            if (a > 0.005f) {
                mesh.begin(g);
                mesh.quad(w * 0.66f, -4, w + 4, -4, w + 4, h + 4, w * 0.58f, h + 4, 0x00060306, M.alpha(0xE8060306, a), M.alpha(0xE8060306, a), 0x00060306);
                mesh.end();
                column(g, "血魔老祖", w * 0.885f, 232, 116, 122, M.alpha(0xFFF6EEF0, a), t - 2.0f, 0.12f);
                column(g, "让你一只手", w * 0.795f, 268, 34, 44, M.alpha(0xFFFF8A90, a), t - 2.9f, 0.07f);
            }
            bars(g, w, h, 58 * M.smooth(0, 0.6f, t) * M.smooth(INTRO, INTRO - 0.5f, t));
            float in = M.smooth(0.6f, 0, t);
            if (in > 0) g.rect(-4, -4, w + 4, h + 4, M.alpha(0xFF060306, in));
        } else if (act == SHIFT) {
            float t = cut, a = M.smooth(6.95f, 7.02f, t) * M.smooth(8.2f, 8.0f, t), u = M.smooth(6.95f, 8.2f, t);
            bars(g, w, h, 58 * M.smooth(0, 0.5f, t) * M.smooth(TURNED, TURNED - 0.5f, t));
            line(g, w, h, "疼。", t, 1.8f, 3.0f);
            line(g, w, h, "那就两只手。", t, 3.25f, 4.5f);
            close(g, shots[1], w, h, a, u, 1.20f, 1.05f, 0.35f);
            if (a > 0.005f) column(g, "返老还童", w * 0.88f, 222, 104, 112, M.alpha(0xFFFFF0F0, a), t - 7.05f, 0.05f);
        } else if (act == END) {
            float t = cut;
            bars(g, w, h, 58 * M.smooth(0.8f, 1.5f, t));
            line(g, w, h, "好刀。", t, 2.0f, 3.3f);
            line(g, w, h, "原来天是这个颜色。", t, 4.2f, 6.9f);
        }
        if (act != FIGHT) return;
        if (cutin < 1.35f) { // 从棺里往外看，盖子正合上
            float a = M.smooth(0, 0.10f, cutin) * M.smooth(1.35f, 1.0f, cutin), u = cutin / 1.3f, shutIn = M.smooth(0.15f, 0.95f, cutin);
            close(g, shots[2], w, h, a, u, 1.05f, 1.35f, 0.5f);
            float gap = w * 0.5f * (1 - shutIn);
            g.rect(-4, -4, w * 0.5f - gap, h + 4, M.alpha(0xFF030205, a));
            g.rect(w * 0.5f + gap, -4, w + 4, h + 4, M.alpha(0xFF030205, a));
            casket.slab(g, GoreArt.C_FACE, w * 0.5f - gap - w * 0.26f, h + 30, w * 0.52f / 208, (h + 60) / 461, a * shutIn);
            casket.slab(g, GoreArt.C_FACE, w * 0.5f + gap + w * 0.26f, h + 30, -w * 0.52f / 208, (h + 60) / 461, a * shutIn);
            column(g, "破道之九十", w * 0.5f - 190, 200, 44, 56, M.alpha(0xFFCFC2F4, a), cutin - 0.42f, 0.02f);
            column(g, "黑棺", w * 0.5f, 330, 250, 262, M.alpha(0xFFFFF8FF, a), cutin - 0.50f, 0.10f);
        }
        if (boss.act == Ancestor.CHANT && boss.beat == 0) { // 打断了几成
            float q = M.clamp(boss.chantHurt / 900, 0, 1), y = 158, x = w * 0.46f;
            g.line(x - 130, y, x + 130, y, 7, 0xB0140814);
            if (q > 0.01f) g.line(x - 130, y, x - 130 + 260 * q, y, 5, 0xFFFFD890);
        }
        if (boss.act == Ancestor.CHANT && boss.beat > 0 && !boss.cracked()) line(g, w, h, "看那双眼睛从哪边来", boss.t - Ancestor.SEALED, 0.3f, 3.2f);
        if (boss.cracked()) {
            float p = 0.7f + 0.3f * M.sin(time * 10);
            g.text("斩", w * 0.5f + 3, 250, 120, M.alpha(0xC0060306, p), Gfx.CENTER);
            g.text("斩", w * 0.5f, 246, 120, M.alpha(0xFFFFF6EC, p), Gfx.CENTER);
        }
        if (casket.caught || boss.clash >= 0) boss.moveAge = 99; // 较劲的时候不留招名
        if (casket.caught) struggle(g, w, "连点 · 劈开它", casket.crack, 0xFFB49CFF);
        else if (boss.clash >= 0) struggle(g, w, "连点 · 推回去", boss.clash, 0xFF9A80FF);
    }

    /** 较劲的那条 */
    private void struggle(Gfx g, float w, String s, float u, int c) {
        float y = 186, half = 230, x = w * 0.5f, p = 0.75f + 0.25f * M.sin(time * 16);
        g.line(x - half - 3, y, x + half + 3, y, 17, 0xC00A0610);
        g.line(x - half, y, x - half + 2 * half * M.clamp(u, 0, 1), y, 10, c);
        if (boss.clash >= 0) g.line(x - half + 2 * half * M.clamp(u, 0, 1), y, x + half, y, 10, 0xFFE02A3A);
        g.circle(x - half + 2 * half * M.clamp(u, 0, 1), y, 11, 0xFFFFFFFF);
        g.text(s, x + 2, y - 24, 38, M.alpha(0xB0060306, p), Gfx.CENTER);
        g.text(s, x, y - 26, 38, M.alpha(0xFFFFF4E4, p), Gfx.CENTER);
    }

    /** 底下的一句话 */
    private void line(Gfx g, float w, float h, String s, float t, float from, float to) {
        float a = M.smooth(from, from + 0.25f, t) * M.smooth(to, to - 0.3f, t);
        if (a < 0.01f) return;
        g.text(s, w / 2 + 2, h - 84, 36, M.alpha(0xC0060306, a), Gfx.CENTER);
        g.text(s, w / 2, h - 86, 36, M.alpha(0xFFF8F0F2, a), Gfx.CENTER);
    }

    // ---------------------------------------------------------------- 结算

    private int ticks;

    @Override
    void choose(float x, float y) {
        if (Math.abs(y - 622) > 52) return;
        if (Math.abs(x - (width / 2 - 150)) < 130) skim.startBout(Skim.GORE);
        else if (Math.abs(x - (width / 2 + 150)) < 130) skim.leaveBout();
    }

    @Override
    void result(Gfx g, float w, float h) {
        float t = cut, a = M.smooth(0, 0.5f, t), cx = w / 2, k = M.smooth(0.4f, 0.8f, t);
        g.rect(-4, -4, w + 4, h + 4, M.alpha(0xA0080508, a));
        g.glow(cx, 300, 520, M.alpha(0xFFFF6A74, 0.16f * a), true);
        mesh.begin(g);
        Menu.rule(mesh, cx, 190, 300 * M.smooth(0, 0.8f, t), 0xFFFF9AA0, a);
        Menu.rule(mesh, cx, 470, 360 * M.smooth(0.2f, 1, t), 0xFFFFFFFF, a * 0.6f);
        for (int i = 0; i < 2; i++) Menu.plaque(mesh, cx + (i == 0 ? -150 : 150), 622, 122, 40, i == 0 ? 0xFFFFD8D8 : 0xFFB8A0A8, k, i == 0 ? 0.6f + 0.6f * M.sin(time * 2.6f) : 0);
        mesh.end();
        Hud.text(g, "血 魔 老 祖", cx, 150, 64, M.alpha(0xFFFFFFFF, a), Gfx.CENTER);
        Hud.text(g, "尘 归 于 海", cx, 244, 30, M.alpha(0xFFFFD8DA, a), Gfx.CENTER);
        Hud.text(g, Menu.time(ticks), cx, 382, 132 * (1 + 0.25f * (1 - M.smooth(0.2f, 0.6f, t))), M.alpha(0xFFFFFFFF, M.smooth(0.2f, 0.5f, t)), Gfx.CENTER);
        if (record) Hud.text(g, "新纪录", cx, 438, 34, M.alpha(0xFFFFD884, M.smooth(0.7f, 1, t)), Gfx.CENTER);
        else Hud.text(g, "最快 " + Menu.time(skim.bestTime(Skim.GORE)), cx, 436, 26, M.alpha(0xB0FFFFFF, a), Gfx.CENTER);
        String rank = lost == 0 ? "无瑕" : fell == 0 ? "从容" : fell < 3 ? "险胜" : "不死不休";
        Hud.text(g, rank, cx, 540, 56, M.alpha(lost == 0 ? 0xFFFFE6A8 : 0xFFFFECEC, M.smooth(0.9f, 1.3f, t)), Gfx.CENTER);
        Hud.text(g, "再 战", cx - 150, 634, 34, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
        Hud.text(g, "返 回", cx + 150, 634, 34, M.alpha(0xE0FFFFFF, k), Gfx.CENTER);
    }

    // ================================================================ 机器人

    private int flee;
    private float fled, mash;

    @Override
    void before(float dt) {
        if (!auto) return;
        mash -= dt;
        if ((casket.caught || boss.clash >= 0) && mash <= 0) {
            mash = 0.15f;
            tapped();
        }
    }

    @Override
    void drive(float dt) {
        float hx = hero.x * world.side, hy = hero.y, dx = boss.x - hx, dist = Math.abs(dx);
        think -= dt;
        strikeWait -= dt;
        warding = false;
        int worst = -1;
        float soon = 0.55f;
        for (int i = 0; i < warned; i++) {
            int o = i * 5;
            if (hx + 40 < warns[o] || hx - 40 > warns[o + 1] || hy + 130 < warns[o + 2] || hy > warns[o + 3]) continue;
            if (warns[o + 4] > -0.12f && warns[o + 4] < soon) {
                soon = warns[o + 4];
                worst = o;
            }
        }
        for (Ancestor.Stone o : boss.stones) if (o.live && o.state == 1) { // 飞石：到跟前砍回去
            float d = o.x - hx, eta = Math.abs(d) / 1120;
            if (d * o.vx < 0 && eta < 0.30f && strikeWait <= 0) {
                if (d * world.side < 0 && hero.turnable()) about();
                act(5);
                strikeWait = 0.12f;
                steer = 0;
                return;
            }
        }
        if (worst >= 0) {
            float x0 = warns[worst], x1 = warns[worst + 1], low = warns[worst + 2], top = warns[worst + 3], wide = x1 - x0;
            if (boss.act == Ancestor.CLASH && dist < 600 && soon < 0.6f && hero.grounded) {
                if (dx * world.side < 0 && hero.turnable()) about();
                act(5);
                steer = 0;
                return;
            }
            if (top <= 100) { // 贴地的：跳
                if (soon < 0.24f && hero.grounded) hero.jump();
                steer = 0;
                return;
            }
            if (wide > 700 && low > 50) { // 平着过来的一道：滑过去
                if (soon < 0.14f) {
                    if (dx * world.side < 0 && hero.turnable()) about();
                    hero.down();
                }
                steer = 0;
                return;
            }
            boolean melee = wide < 320 && dist < 300 && boss.act != Ancestor.CASKET && boss.act != Ancestor.GRASP;
            if (melee && lazy < 0.55f) { // 架得住的就架，掐着点按
                if (soon < 0.13f) {
                    if (dx * world.side < 0 && hero.turnable()) about();
                    warding = true;
                }
                steer = 0;
                if (soon < 0.13f) return;
            }
            float l = hx - x0 + 60, r = x1 - hx + 60;
            if (time - fled > 0.25f || flee == 0) {
                flee = l < r && x0 > 90 || x1 > Altar.WIDE - 90 ? -1 : 1;
                if (boss.act == Ancestor.GRASP) flee = dist < 430 ? (int) Math.signum(dx) : -(int) Math.signum(dx);
            }
            fled = time;
            steer = flee;
            if (soon < 0.17f && hero.nimble() && think <= 0) {
                dodge(flee);
                think = 0.22f;
                lazy = (lazy * 7.3f + 0.37f) % 1;
            }
            return;
        }
        boolean chance = boss.bare();
        float want = chance ? 70 : 120;
        steer = dist > want + 40 ? Math.signum(dx) : dist < want - 60 ? -Math.signum(dx) : 0;
        if (boss.y > hy + 150 && dist < 460 && think <= 0) {
            hero.jump();
            think = 0.34f;
        }
        if (strikeWait <= 0 && (boss.open() || boss.cracked())) {
            if (dx * world.side < 0 && hero.turnable()) about();
            float level = Math.abs(boss.y + 80 - hy - 90);
            if (combat.energy >= 1 && dist < 900 && hero.grounded && boss.act != Ancestor.CHANT) act(9);
            else if ((chance || boss.guarding()) && dist < 520 && combat.ready(1) && level < 200) act(7);
            else if (dist < 480 && combat.ready(0) && level < 240) act(6);
            else if (dist < 520 && combat.ready(2) && chance) act(8);
            else if (level < 260 && dist < 1200) act(5);
            strikeWait = hero.near ? 0.09f : 0.20f + 0.25f * lazy;
        }
    }

    // ---------------------------------------------------------------- 看画面、自检用

    @Override
    void jumpTo(int n) {
        act = FIGHT;
        cut = INTRO;
        boss.state = Ancestor.FIGHT;
        boss.met = true;
        boss.begin(Ancestor.IDLE);
        boss.rest(0.6f);
        auto = god = true;
        if (n == 2 || n == 4) summon("two");
        if (n == 3) summon("shift");
        if (n == 4) finish();
    }

    @Override
    void summon(String what) {
        if (what.startsWith("k")) { // k1..k12 这就出哪一招
            int a = Integer.parseInt(what.substring(1));
            if (a >= Ancestor.FLURRY && boss.stage == 0) {
                boss.risen();
                alive = 1;
            }
            boss.begin(a);
            if (hero.x * world.side < boss.x) flesh.dir = -1;
            else flesh.dir = 1;
        } else if (what.equals("skip")) cut = INTRO;
        else if (what.equals("two")) {
            boss.risen();
            alive = 1;
        } else if (what.startsWith("hp")) boss.hp = Float.parseFloat(what.substring(2));
        else if (what.equals("shift")) boss.shiftNow();
        else if (what.equals("end")) finish();
        else if (what.equals("idle")) {
            boss.begin(Ancestor.IDLE);
            boss.rest(99);
        } else if (what.equals("guard")) boss.begin(Ancestor.GUARD);
        else if (what.equals("dark")) { // 直接到棺里
            boss.begin(Ancestor.CHANT);
            boss.t = Ancestor.LINE * 5 - 0.05f;
            boss.verse = 4;
        } else if (what.startsWith("at")) leap(Float.parseFloat(what.substring(2)), 60);
        else if (what.startsWith("x")) boss.x = Float.parseFloat(what.substring(1));
        else if (what.equals("ult")) {
            combat.energy = 1;
            act(9);
        } else if (what.equals("down")) hero.down();
        else if (what.equals("tap")) tapped();
        else if (what.startsWith("do")) act(Integer.parseInt(what.substring(2)));
        else if (what.equals("bot")) auto = true;
        else if (what.equals("nobot")) {
            auto = false;
            steer = 0;
        }
        else if (what.equals("god")) god = true;
        else if (what.startsWith("go")) {
            auto = false;
            steer = Float.parseFloat(what.substring(2));
        } else if (what.equals("jump")) hero.jump();
    }
}
