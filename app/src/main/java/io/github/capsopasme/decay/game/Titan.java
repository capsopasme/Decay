package io.github.capsopasme.decay.game;

/**
 * 头目：五样庞然大物，{@link Moth}、{@link Wyrm}、{@link Colossus}、{@link Scarab}、{@link Bell} 各有各的身子和招，这里管它们共通的——登场、排招、挨打、收场。
 * 规矩只有一条：每一下从抬手到打着人，再急也留足一秒上下；两下之间也得够人落了地再动。
 */
abstract class Titan {
    static final int MOTH = 0, WYRM = 1, RING = 2, SCARAB = 3, BELL = 4, PUPPETEER = 5, SHIP = 6, SCRIBE = 7, KINDS = 8;
    static final String[] NAME = {"月 蛾", "骸", "天 环", "甲 皇", "熔 钟", "偶 师", "渡 雷", "书 吏"};
    static final int COME = 0, FIGHT = 1, FALL = 2;
    static final int HIGH = Mob.HIGH, LOW = Mob.LOW, TALL = Mob.TALL;

    final Skim game;
    final int kind;
    int hp, most, state;
    boolean live;
    float x, y, t, age, flash;
    /** 掉血的那条慢慢跟上来 */
    float shown;
    float off, lift, base;
    private float rest, hurtRest;
    /** 半血以后；fury 是身上的颜色变过去几成；shade 是把天压暗几成 */
    boolean angry;
    float fury, shade;
    private int last = -1, was = LOW;
    private float giftIn, nightIn;

    /** 排好的几下：使哪一招、冲着哪儿、几秒后开始 */
    private final int[] what = new int[10], lane = new int[10];
    private final float[] when = new float[10];
    private int queued;
    /** 眼下这一下：哪一招、冲着哪儿、起手多久了、抬手多久、收势多久、出没出手 */
    int act = -1, aim;
    float at, wind = 1, tail = 0.4f;
    boolean shot;
    /** 0..1 跟着抬手慢慢旺起来 */
    float charge;
    float fromOff, fromLift;

    Titan(Skim game, int kind) {
        this.game = game;
        this.kind = kind;
    }

    void clear() {
        live = false;
        queued = 0;
        act = -1;
        shade = 0;
    }

    boolean fighting() {
        return state == FIGHT;
    }

    /** 够不够得着：钻到地里、绕到后头去了就先别掷 */
    boolean open() {
        return state == FIGHT;
    }

    /** 身子有一截在地底下：得先画它，再画地 */
    boolean buried() {
        return false;
    }

    void arrive() {
        live = true;
        state = COME;
        t = age = fury = shade = flash = charge = 0;
        off = 1500;
        lift = 660;
        base = game.footing;
        angry = false;
        act = last = -1;
        queued = 0;
        rest = 1.1f;
        most = hp = 700 + 130 * Math.min(4, game.slain);
        shown = 0;
        nightIn = 11;
        giftIn = 6;
        x = game.hero.x + off;
        y = base + lift;
        enter();
        game.slow(0.35f, 0.5f);
        game.jolt(0.7f, 3);
        game.tune.play(Cue.BOSS, kind);
    }

    // ---------------------------------------------------------------- 各家自己的

    abstract void enter();

    abstract float homeX();

    abstract float homeY();

    /** 想好接下来几下，用 {@link #queue} 排上；返回打完歇多久 */
    abstract float plan();

    /** 起手：定下 wind、tail，把要伤人的先放好 */
    abstract void begin();

    /** 抬手结束的那一下 */
    abstract void release();

    /** 这一招里身子怎么动 */
    abstract void perform(float dt);

    /** 每一步都要跟着动的（身子、手） */
    abstract void follow(float dt);

    abstract void draw(Gfx g, View v);

    abstract float muzzleX();

    abstract float muzzleY();

    abstract float girth();

    /** 眼下挨打吃几倍：露了弱点、震懵了的时候大于 1 */
    float soft() {
        return 1;
    }

    /** 被斩回去的东西打在身上 */
    void caught(Peril p) {
        hit(18, p.x, p.y);
    }

    /** 被打断：排着的招全丢掉，当场换成 move，愣 hold 秒 */
    void daze(int move, float hold) {
        queued = 0;
        act = move;
        at = 0;
        shot = true;
        wind = 0.01f;
        tail = hold;
        rest = 0.8f;
        charge = 0;
    }

    /** 要盖在路和敌人上头的那部分：抡过来的手、尾刃 */
    void drawNear(Gfx g, View v) {
    }

    // ---------------------------------------------------------------- 快慢

    float quick() {
        return 1 + 0.08f * Math.min(1.2f, game.course.heat) + (angry ? 0.10f : 0);
    }

    float tell(float seconds) {
        return Math.max(1.08f, seconds / quick());
    }

    /** 挨着的两下至少隔这么久 */
    float gap() {
        return Math.max(1.16f, 1.34f / quick());
    }

    /** 测试用：只使这一招 */
    int want = -1;

    int roll(int... from) {
        if (want >= 0) return want;
        int k = from[game.rng.below(from.length)];
        if (k == last) k = from[game.rng.below(from.length)];
        last = k;
        return k;
    }

    /** 高低多半换着来 */
    int flip() {
        was = game.rng.next() < 0.66f ? 1 - was : was;
        return was;
    }

    void queue(int move, int to, float after) {
        if (queued >= what.length) return;
        what[queued] = move;
        lane[queued] = to;
        when[queued++] = after;
    }

    // ---------------------------------------------------------------- 更新

    /** wdt 在时停时是 0；dt 照常走 */
    void step(float wdt, float dt) {
        if (!live) return;
        flash = Math.max(0, flash - dt * 6);
        hurtRest -= dt;
        fury = M.approach(fury, angry ? 1 : 0, 1.6f, dt);
        shown = M.approach(shown, state == COME ? hp * M.smooth(0.8f, 2.2f, t) : hp, 5, dt);
        Runner h = game.hero;
        if (wdt == 0) { // 冻住了也跟着天地一起往后退得慢一点，好歹还在眼前
            if (state == FIGHT) charge = M.approach(charge, 0, 6, dt);
            if (game.knack.rite >= 0) { // 大招一起，手上那一下就算断了，老老实实停在前头挨着
                act = -1;
                queued = 0;
                rest = Math.max(rest, 1.0f);
                off = M.approach(off, homeX(), 4, dt);
                lift = M.approach(lift, homeY(), 4, dt);
                shade = M.approach(shade, 0, 5, dt);
            }
            x = h.x + off;
            y = base + lift;
            follow(dt);
            return;
        }
        age += dt;
        t += dt;
        float g = game.road.hill(h.x + 300);
        if (g > Road.NONE) base = M.approach(base, g, 2, dt);
        if (state == COME) {
            off = M.approach(off, homeX(), 1.9f, dt);
            lift = M.approach(lift, homeY(), 2.2f, dt);
            if (t > 2.4f) {
                state = FIGHT;
                t = 0;
                game.tune.play(Cue.ROAR, 1 + kind);
                game.jolt(0.8f, 3);
                game.lens.wave(x, y, 260, 30);
            }
        } else if (state == FIGHT) fight(dt);
        else fall(dt);
        x = h.x + off;
        y = base + lift;
        follow(dt);
    }

    private void fight(float dt) {
        if (!angry && hp < most * 0.5f) {
            angry = true;
            rest = Math.max(rest, 1.4f);
            queued = 0;
            game.jolt(0.8f, 3);
            game.lens.wave(x, y, 260, 34);
            game.lens.split(7);
            game.slow(0.4f, 0.4f);
            game.scape.flashColor = 0xFFFFE0C0;
            game.scape.flash = 0.45f;
            game.motes.ring(x, y, 620, 0.7f, 26, game.hero.vx, 0xFFFF9A5A);
            game.motes.burst(Motes.GLOW, x, y, 40, 900, game.hero.vx, 11, 1.1f, 0xFFFF7A2A, 0xFFFFE0A0);
            game.tune.play(Cue.PHASE, 0);
            if (game.hearts < Skim.HEARTS) gift(Loot.HEART);
        }
        if ((nightIn -= dt) < 0) {
            nightIn = 16;
            gift(Loot.NIGHT);
        } else if ((giftIn -= dt) < 0) {
            giftIn = 13;
            gift(!game.darts.armed() && game.rng.next() < 0.55f ? Loot.STAR + game.rng.below(Loot.DARTS) : Loot.FAN + game.rng.below(Loot.SKILLS));
        }
        if (act >= 0) {
            at += dt;
            charge = M.approach(charge, at < wind ? M.clamp(at / wind, 0, 1) : 0, at < wind ? 14 : 6, dt);
            if (!shot && at >= wind) {
                shot = true;
                release();
            }
            perform(dt);
            if (at > wind + tail) act = -1;
        } else {
            charge = M.approach(charge, 0, 6, dt);
            off = M.approach(off, homeX(), 2.4f, dt);
            lift = M.approach(lift, homeY(), 3.4f, dt);
        }
        for (int i = 0; i < queued; i++) when[i] -= dt;
        if (queued > 0 && when[0] <= 0 && act < 0) {
            act = what[0];
            aim = lane[0];
            queued--;
            for (int i = 0; i < queued; i++) {
                what[i] = what[i + 1];
                lane[i] = lane[i + 1];
                when[i] = when[i + 1];
            }
            at = 0;
            shot = false;
            fromOff = off;
            fromLift = lift;
            tail = 0.4f;
            begin();
        }
        if (queued == 0 && act < 0 && (rest -= dt) <= 0) rest = plan();
    }

    void warn(int to) {
        game.warn(to);
    }

    private void gift(int k) {
        float gx = game.hero.x + 1500, g = game.road.hill(gx);
        game.loot(k, gx, (g > Road.NONE ? g : game.footing) + 112);
    }

    // ---------------------------------------------------------------- 要伤人的几样

    /** 一道横贯整条路的光 */
    void ray(float after, int to, float lasts) {
        Peril p = game.peril(Peril.BEAM, x, base);
        if (p == null) return;
        p.foe = true;
        p.wind = after;
        p.last = lasts;
        p.low = to == LOW ? -60 : 58;
        p.high = to == LOW ? 52 : 235;
    }

    /** 抡过来的东西：画的是手、是尾巴，这里只占住那一层 */
    void swing(float after, int to) {
        Peril p = game.peril(Peril.BEAM, x, base);
        if (p == null) return;
        p.foe = true;
        p.note = 1;
        p.wind = after;
        p.last = 0.13f;
        p.low = to == HIGH ? 58 : -40;
        p.high = to == HIGH ? 215 : to == LOW ? 54 : 262;
    }

    void quake(float after, float ahead, boolean tall) {
        Peril p = game.peril(Peril.SHOCK, game.hero.x + ahead, base);
        if (p == null) return;
        p.foe = true;
        p.wind = after;
        p.note = 1;
        p.seed = ahead * Math.max(1, game.hero.pace / 940); // 跑得越快起得越远，留给人反应的工夫不缩水
        p.k = tall ? 4.3f : 1.1f;
    }

    /** 从天上落下来的几根，一根接一根落在他跑到之前 */
    void rain(float after, int n, float step, int look) {
        Runner h = game.hero;
        for (int i = 0; i < n; i++) {
            Peril p = game.peril(Peril.PILLAR, h.x + h.pace * (after + 0.44f + i * step), base);
            if (p == null) return;
            p.foe = true;
            p.wind = after + i * step;
            p.last = 1.5f;
            p.note = look;
        }
    }

    /** 一道声环：after 秒后出手，再过 travel 秒扫到人跟前 */
    void wave(float after, int to, float travel) {
        Peril p = game.peril(Peril.WAVE, x, base);
        if (p == null) return;
        p.foe = true;
        p.wind = after;
        p.last = travel;
        p.seed = homeX();
        p.x = game.hero.x + p.seed;
        p.low = to == LOW ? -10 : 66;
        p.high = to == LOW ? 66 : 236;
    }

    Peril shoot(float style, int to, float k) {
        Peril p = game.peril(Peril.FIRE, x + muzzleX(), y + muzzleY());
        if (p == null) return null;
        p.foe = true;
        p.note = 1;
        p.k = k;
        p.last = style;
        p.low = to == LOW ? 32 : 104;
        p.high = Math.max(p.low, y + muzzleY() - base);
        p.vx = game.hero.pace - 0.88f * Math.min(game.hero.pace, 940); // 迎面撞过来的快慢封顶：跑得再快，弹幕也不催命
        game.jolt(0.2f, 0);
        game.tune.play(Cue.FIRE, 1);
        return p;
    }

    // ---------------------------------------------------------------- 整个身子扑过来

    static final float DASH_FROM = 880;

    float rush() {
        return game.hero.pace * 0.80f + 380;
    }

    static float level(int to) {
        return to == LOW ? 36 : 118;
    }

    /** 先往后、往高处一缩，再扑下来，从后头绕一大圈又从前面冒出来 */
    void dash() {
        float u = at / wind;
        if (u < 1) {
            off = M.lerp(fromOff, DASH_FROM, M.smooth(0, 0.8f, u));
            lift = M.lerp(fromLift, 420, M.smooth(0, 0.7f, u));
            return;
        }
        float s = at - wind;
        off = DASH_FROM - rush() * s;
        lift = M.lerp(M.lerp(420, level(aim), M.smooth(0, 0.45f, s)), 560, M.smooth(-120, -700, off));
    }

    /** 眼下是不是正扑着 */
    boolean dashing() {
        return false;
    }

    /** s 秒后身子会不会撞着人 */
    boolean box(float s, Runner h, float[] o) {
        if (!live || state != FIGHT || !dashing() || game.knack.still()) return false;
        float past = at + s - wind;
        if (past < 0.32f || past > 1.45f) return false;
        float w = DASH_FROM - rush() * past, wx = h.x + h.pace * s + w, g = game.road.hill(wx), c = level(aim), r = aim == LOW ? 32 : 48;
        if (w < -260) return false;
        if (g <= Road.NONE) g = base;
        o[0] = wx - 56;
        o[1] = g + c - r;
        o[2] = wx + 66;
        o[3] = g + c + r;
        return true;
    }

    // ---------------------------------------------------------------- 挨打

    boolean touch(float px, float py) {
        return open() && M.hypot((px - x) * 0.9f, py - y) < girth();
    }

    void hit(int hurt, float px, float py) {
        if (!live || state != FIGHT) return;
        float k = soft();
        hp -= Math.round(hurt * k);
        flash = Math.max(flash, hurt > 2 ? 0.7f : 0.36f);
        game.bonus += hurt * 0.4f;
        if (k > 1) game.motes.burst(Motes.SPARK, px, py, 10, 700, game.hero.vx + 60, 5, 0.42f, 0xFFFFF6D0, 0xFFFFA030); // 打在要害上
        else game.motes.burst(Motes.SPARK, px, py, 4, 460, game.hero.vx + 60, 3.4f, 0.3f, 0xFFF4ECFF, 0xFFB08CFF);
        if (hurtRest <= 0) {
            hurtRest = 0.07f;
            game.tune.play(Cue.HIT, 1);
        }
        if (hp > 0) return;
        hp = 0;
        state = FALL;
        t = 0;
        act = -1;
        queued = 0;
        for (Peril p : game.perils) if (p.live && p.kind >= Peril.FIRE) game.shatter(p, false);
        game.stop(0.16f);
        if (game.phase == Skim.PLAY) game.cine.play(Cine.BOSS, x, y);
        else game.slow(0.22f, 1.1f);
        game.lens.split(12);
        game.lens.wave(x, y, 320, 50);
        game.scape.flashColor = 0xFFFFF4E0;
        game.scape.flash = 0.85f;
        game.jolt(1, 3);
        game.bonus += 300;
        game.slain++;
        game.tune.play(Cue.SLAIN, 0);
    }

    private void fall(float dt) {
        charge = 1;
        shade = M.approach(shade, 0, 4, dt);
        off = M.approach(off, 620, 1.2f, dt);
        lift = Math.max(lift, 120) - (30 + 80 * t) * dt;
        if (game.rng.next() < 0.22f) {
            crumble(x + game.rng.range(-150, 150), y + game.rng.range(-130, 130));
            game.jolt(0.35f, 1);
            game.tune.play(Cue.SMASH, 1);
        }
        if (t < 2.3f) return;
        live = false;
        game.jolt(1, 3);
        shatter();
        for (int i = 0; i < 26; i++) game.loot(Loot.GLINT, game.hero.x + 620 + i * 46, game.footing + 100 + 150 * (0.5f + 0.5f * M.sin(i * 0.5f)));
        if (!game.bossMode) { // 首领模式里打完就收场，不再发坐骑
            game.loot(Loot.HEART, game.hero.x + 1250, game.footing + 150);
            game.loot(Loot.FLOCK + game.rng.below(4), game.hero.x + 2100, game.footing + 160);
        }
        game.course.release(true);
        game.course.bossIn = 72;
    }

    /** 倒下的时候身上这儿那儿迸开一下。各人迸的东西不一样 */
    void crumble(float px, float py) {
        game.motes.burst(Motes.GLOW, px, py, 7, 460, game.hero.vx, 9, 0.8f, 0xFFFFA04A, 0xFFFFF0C0);
        game.motes.ring(px, py, 110, 0.35f, 9, game.hero.vx, 0xFFFFD8A0);
    }

    /** 最后彻底散掉的那一下 */
    void shatter() {
        game.motes.burst(Motes.CHIP, x, y, 50, 1050, game.hero.vx, 20, 1.2f, 0xFF4A3A54, 0xFF1C1424);
        game.motes.burst(Motes.GLOW, x, y, 46, 900, game.hero.vx, 12, 1.2f, 0xFFFFC060, 0xFFFFFFFF);
        game.motes.ring(x, y, 700, 0.7f, 30, game.hero.vx, 0xFFFFE8C0);
    }

    /** 散掉了几成 */
    float melt() {
        return state == FALL ? M.smooth(0.5f, 2.3f, t) : 0;
    }

    void shift(float dx) {
        x += dx;
    }
}
