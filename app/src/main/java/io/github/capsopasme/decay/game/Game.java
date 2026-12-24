package io.github.capsopasme.decay.game;

/** 主循环、手势、镜头、演示脚本和极简界面 */
public final class Game implements Hero.Events, Combat.Hooks {
    public interface Platform {
        /** 1 轻 2 中 3 重 */
        void haptic(int strength);
    }

    private static final float STEP = Verlet.H;

    private final Platform platform;
    final World world;
    private final Scene scene;
    private final Fx fx;
    private final Arts arts;
    final Combat combat;
    final Hero hero;
    private final HeroBody body;
    private final View view = new View();
    private final Camera camera = new Camera();
    private final Lens lens = new Lens();
    private final FoePaint foes;
    private final Eclipse eclipse;
    private final Assets as;

    /** 魂火：挨一下灭一朵，杀敌慢慢续回来；灭尽就地散形重聚 */
    static final int SOULS = 5;
    float souls = SOULS;
    private float guard, faint;
    /** 天地的钟；时停时不走 */
    private float worldTime;
    /** 蚀日放到哪一拍了 */
    private int rite;

    private float width = 1600, safeLeft, safeRight;
    private float acc, time, spread, hitStop, warp = 1, spear;
    private float ghostClock, waveClock, distance;
    /** 最近踩过（或正悬在其上方）的地面高度 */
    private float footing;
    /** 镜头焦点（世界坐标），在人和目标之间切换 */
    private float focusX, focusY;
    /** 坠星落地后，震波慢半拍才到 */
    private float quake = -1, quakeX, quakeY;
    private float lamp;
    /** 出手点按体型缩放 */
    private static final float U = Rig.S / 0.84f;
    private int moveName;
    private String shownName = "";
    private float moveAge = 9;

    boolean auto = true, slow;
    private float autoWait = 1.2f, hintAge;
    private int plan, planStep = -1;
    private float planClock;

    // 手势
    private float downX, downY, downAge;
    private boolean touching, gestured, jumpSent;
    private int gesturePointer = -1;

    // 技能键：掷影 笠 噬 莲 蚀，画的是图案
    private static final int[] ICON = {Arts.KUNAI, Arts.HAT, Arts.GHOST, Arts.LOTUS, Arts.SUN};
    private static final int[] ACTION = {5, 6, 7, 8, 9};
    private static final float[] BUTTON_X = {84, 232, 208, 96, 62}, BUTTON_Y = {612, 650, 540, 476, 360},
            BUTTON_R = {62, 42, 42, 42, 48};
    private final int[] buttonPointer = {-1, -1, -1, -1, -1};
    private final float[] hatHome = new float[2];

    public Game(Platform platform, long seed, Assets assets) {
        this.platform = platform;
        world = new World(seed);
        scene = new Scene(assets);
        hero = new Hero(world, this);
        body = new HeroBody(assets);
        fx = new Fx(assets);
        arts = new Arts(assets);
        foes = new FoePaint(assets);
        eclipse = new Eclipse(assets);
        as = assets;
        combat = new Combat(seed, this);
        body.reset(hero.rig);
        camera.snap(0);
        view.camX = hero.x - anchor();
        world.update(view.camX, width);
    }

    public void resize(float w, float left, float right) {
        width = w;
        safeLeft = left;
        safeRight = right;
        view.camX = hero.x - anchor();
    }

    private float anchor() {
        return Math.max(400, width * 0.31f); // 跑得快，前方要多留视野
    }

    private float buttonX(int i) {
        return width - safeRight - 26 - BUTTON_X[i];
    }

    // ---------------------------------------------------------------- 输入（逻辑坐标，高 720）

    public void down(float x, float y) {
        down(0, x, y);
    }

    public void move(float x, float y) {
        move(0, x, y);
    }

    public void up() {
        up(0);
    }

    public void down(int pointer, float x, float y) {
        if (y < 90 && x > width - safeRight - 250) { // 右上角两个按钮
            if (x > width - safeRight - 120) slow = !slow;
            else setAuto(!auto);
            return;
        }
        for (int i = 0; i < ICON.length; i++) {
            if (M.hypot(x - buttonX(i), y - BUTTON_Y[i]) < BUTTON_R[i] * 1.2f) {
                if (auto) setAuto(false);
                buttonPointer[i] = pointer;
                act(ACTION[i]);
                return;
            }
        }
        if (auto) setAuto(false);
        if (touching && gesturePointer != pointer) up(gesturePointer); // 第二根手指接手
        gesturePointer = pointer;
        downX = x;
        downY = y;
        downAge = 0;
        touching = true;
        gestured = false;
        jumpSent = false;
    }

    public void move(int pointer, float x, float y) {
        if (pointer != gesturePointer || !touching || gestured) return;
        float dx = x - downX, dy = y - downY;
        if (dy > 42 && dy > Math.abs(dx)) {
            gestured = true;
            hero.down();
        } else if (dx > 56 && dx > Math.abs(dy)) {
            gestured = true;
            hero.dash();
        } else if (dy < -42 && !jumpSent) {
            gestured = true;
            hero.jump();
        }
    }

    public void up(int pointer) {
        for (int i = 0; i < ICON.length; i++) {
            if (buttonPointer[i] == pointer) buttonPointer[i] = -1;
        }
        if (pointer != gesturePointer) return;
        if (touching && !gestured && !jumpSent) hero.jump();
        touching = false;
        gesturePointer = -1;
        hero.holding = false;
    }

    /** 切到后台或触摸被系统收走：松开一切，不触发招式 */
    public void cancel() {
        java.util.Arrays.fill(buttonPointer, -1);
        touching = false;
        gesturePointer = -1;
        hero.holding = false;
    }

    public void setAuto(boolean on) {
        auto = on;
        planStep = -1;
        autoWait = 0.8f;
        hero.holding = false;
        if (on) hero.start();
        else {
            hero.start();
            hintAge = 0;
        }
    }

    // ---------------------------------------------------------------- 更新

    public void update(float dt) {
        dt = Math.min(dt, 1 / 30f);
        if (touching && !gestured) {
            downAge += dt;
            // 按住不动：稍等一下确认不是滑动，就起跳，并进入按住状态
            if (!jumpSent && downAge > 0.075f) {
                jumpSent = true;
                hero.jump();
            }
            if (jumpSent && downAge > 0.2f) hero.holding = true;
        }
        float scale = slow ? 0.3f : 1;
        warp = M.approach(warp, pace(), 18, dt);
        scale *= warp;
        if (hitStop > 0) {
            hitStop -= dt;
            scale *= 0.14f;
        }
        acc += dt * scale;
        while (acc >= STEP) {
            acc -= STEP;
            tick(STEP);
        }
        lens.update(dt);
        direct(dt);
        moveAge += dt;
        hintAge += dt;
        view.time = worldTime;
        view.clock = time;
    }

    /** 时间的快慢：该屏息的地方变稠，出手后立刻放开 */
    private float pace() {
        float t = hero.t;
        switch (hero.state) {
            case Hero.FLIP:
                return t > 0.40f && t < 0.62f ? 0.55f : 1; // 立定的一瞬
            case Hero.VAULT:
                return hero.locked() ? 1 : 0.80f;
            case Hero.CUT:
                return hero.combo == 2 && t > 0.14f && t < Hero.LOOSE_AT ? 0.55f : 1;
            case Hero.LOTUS:
                return t > 0.04f && t < 0.12f ? 0.45f : 1;
            default:
                return 1;
        }
    }

    /** 导演：每帧决定焦点给谁、远景虚到什么程度 */
    private void direct(float dt) {
        float t = hero.t, back = 0, soft = 0, rate = 7, grey = 0;
        float fx0 = hero.x, fy0 = hero.y + 84 * U, ult = combat.ultAge;
        if (combat.ultAge >= 0) {
            // 结印时天地虚下去，只看得清这双手；时停一起，全景深一齐收紧
            back = 7.5f * M.smooth(0.15f, 0.9f, ult) * (ult < Eclipse.STOP ? 1 : 0);
            rate = ult < Eclipse.STOP ? 9 : 15;
            fy0 = hero.y + 104 * U;
        } else if (hero.state == Hero.FLIP) {
            back = t > 0.12f && t < 0.60f ? 4.5f : 0; // 倒悬到立定，焦点全在人身上，随后落回天地
            rate = 12;
        } else if (hero.state == Hero.CUT && hero.combo == 2) {
            if (t < Hero.LOOSE_AT) back = 6;
            else if (t < Hero.CLOSE_AT + 0.12f) { // 焦点切到靶上，人反而虚了
                soft = 3.2f;
                fx0 = hero.x + Math.min(560, combat.nearest(hero.x, hero.y));
            }
            rate = 17;
        } else if (hero.state == Hero.LOTUS && t < 0.12f) {
            back = 8;
            grey = 0.75f;
            rate = 24;
        } else if (hero.state == Hero.DEVOUR && t < 0.11f || hero.state == Hero.VAULT) {
            back = 3.5f;
            rate = 12;
        } else if (hero.state == Hero.DIVE) {
            back = 3;
            lens.rush(0.10f);
            fy0 = hero.y - 60;
        } else if (combat.hatPhase == Combat.DWELL && combat.hatAge < 0.42f) {
            soft = 2.2f;
            fx0 = combat.hatX;
            fy0 = combat.hatY;
            rate = 11;
        }
        if (hero.state == Hero.DASH) lens.smear(-74, 0);
        if (quake >= 0) grey = 0.85f;
        lens.focus(back, soft, rate);
        lens.fade(grey);
        focusX = M.approach(focusX, fx0, 14, dt);
        focusY = M.approach(focusY, fy0, 14, dt);
        if (combat.lotusAge < 0.5f) lens.wave(combat.lotusX, combat.lotusY, combat.lotusFront(), 34 * (1 - combat.lotusAge / 0.55f));
        lamp = M.approach(lamp, 0, 5, dt);
        body.soul.lamp = lamp;
        if (Eclipse.showing(ult)) { // 黑轮在背后，掌间的光在身前
            float hand = M.smooth(0.3f, 0.5f, ult) * M.smooth(Eclipse.STOP + 0.5f, Eclipse.STOP, ult);
            float tear = M.smooth(Eclipse.TEAR, Eclipse.TEAR + 0.2f, ult) * M.smooth(Eclipse.SHUT + 0.2f, Eclipse.SHUT, ult);
            body.soul.lampX = 0.55f;
            body.soul.lampY = -0.25f - 0.2f * tear;
            body.soul.lampZ = 0.45f;
            body.soul.lamp = Math.max(lamp, 0.14f * Eclipse.dusk(ult) + 0.26f * hand + 0.40f * tear);
        }
    }

    /** 招式打在角色身上的光；(x,y) 朝向光源，屏幕方向 */
    private void shine(float amount, float x, float y) {
        lamp = Math.max(lamp, amount);
        body.soul.lampX = x;
        body.soul.lampY = y;
        body.soul.lampZ = 0.6f;
    }

    private void tick(float dt) {
        time += dt;
        float ult = combat.ultAge, flow = Eclipse.flow(ult), drift = dt * flow; // 天地的钟
        worldTime += drift;
        guard -= dt;
        faint = M.approach(faint, 0, 5, dt);
        if (ult >= 0) rites(ult);
        if (auto) drive(dt);
        hero.catching = combat.hatPhase == Combat.BACK && combat.hatX - hero.x < 260 ? 1 : 0;
        hero.step(dt, time);
        int state = hero.state;
        boolean gliding = state == Hero.GLIDE, flipping = state == Hero.FLIP, ulting = state == Hero.ECLIPSE;
        boolean vaulting = state == Hero.VAULT;
        spread = M.approach(spread, gliding || flipping || ulting ? 1 : 0, ulting ? 3 : 7, dt);
        spear = M.approach(spear, state == Hero.DIVE ? 1 : 0, state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding || ulting && hero.t > Eclipse.STOP && hero.t < Eclipse.TEAR ? 1 : 0, 5, dt);
        float u = flipping ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() ? 1 : 0, 9, dt);
        rouse(dt, state);
        float under = world.groundBelow(hero.x, hero.y + 6);
        body.floor = under;
        body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, flipping && hero.t > 0.06f && hero.t < 0.40f ? 0.7f : vaulting ? 0.5f
                : state == Hero.LAND && hero.t < 0.05f ? 0.6f : 0, dt);
        fx.step(drift);
        combat.step(dt, flow, world, hero, view.camX + width);
        body.hatAway = combat.hatOut();
        body.soul.melt = 0.34f * faint;
        if (quake >= 0 && (quake -= dt) < 0) quake();
        ghosting(dt, state);
        wake(dt, state);
        int name = state == Hero.CUT ? 100 + hero.combo : state;
        if (name != moveName && (name >= 100 || state != Hero.RUN && !Hero.NAMES[state].isEmpty())) {
            moveName = name;
            shownName = state == Hero.CUT ? Hero.CUT_NAMES[hero.combo] : Hero.NAMES[state];
            moveAge = 0;
        }
        if (state == Hero.RUN || state == Hero.SOFT) moveName = 0; // 下次同一招照样报名字
        distance += Math.max(0, hero.vx) * dt;
        float ground = world.groundBelow(hero.x, hero.y + 2);
        boolean pit = ground < -9999;
        if (!pit) footing = ground;
        camera.step(dt, hero, footing, pit, combat.lotusAge, combat.ultAge, width, anchor());
        view.camX = hero.x - anchor();
        world.update(view.camX, width);
        if (hero.y < footing - 640) rebirth();
        if (hero.x > 60000) rebase();
    }

    /** 各状态下的激荡底数。平时压得很低，动静的反差全靠它 */
    private static final float[] CALM = {0, 0.05f, 0.10f, 0.42f, 0.12f, 0.20f, 0.70f, 0.30f, 0.12f, 0.95f, 0.22f, 0.10f, 0.40f,
            0.10f, 0.12f, 0.15f, 0.25f, 0.08f};

    private void rouse(float dt, int state) {
        float want = CALM[state];
        body.stir = M.approach(body.stir, want, want > body.stir ? 14 : 2.4f, dt);
    }

    /** 出手的一瞬：大氅猛地抖开 */
    private void surge(float amount, float gustX, float gustY) {
        body.stir = Math.max(body.stir, amount);
        body.robe.gust(gustX, gustY);
        body.lining.gust(gustX * 0.8f, gustY * 0.8f);
    }

    /** 残影只留给真正快的动作：瞬步、坠星 */
    private void ghosting(float dt, int state) {
        ghostClock -= dt;
        if (ghostClock > 0 || state != Hero.DASH && state != Hero.DIVE) return;
        ghostClock = 0.034f;
        fx.ghost(body, hero.rig, 0xFFA078E8, 0.24f, 0.5f);
    }

    /** 动作进行中持续留下的痕迹 */
    private void wake(float dt, int state) {
        waveClock += dt;
        boolean beat = waveClock >= 0.022f;
        if (beat) waveClock = 0;
        if (state == Hero.DASH) {
            fx.streakTo(hero.x - 10, hero.y + 62);
            fx.rushing(1, hero.vx, 0);
        } else if (state == Hero.DIVE) {
            fx.streakTo(hero.x, hero.y + 90);
            fx.rushing(1, hero.vx, hero.vy);
        } else if (state == Hero.SLIDE && beat) {
            fx.puff(hero.x + 16, hero.y + 6, -120, 60, 10, 1.6f, 0.34f, 0.55f, Fx.DUST);
            body.burst(hero.x - 30, hero.y + 7, 1, 12, 4, 0.3f);
        } else if (state == Hero.WALL && beat) {
            fx.puff(hero.x + 28, hero.y + 96, -60, 130, 8, 1.5f, 0.32f, 0.6f, Fx.DUST);
            fx.splash(hero.x + 28, hero.y + 20, 1, 160, 0.8f, 0.3f);
        }
        if (beat && combat.lotusAge < 0.55f) { // 莲的波前贴着地面推过去，两边都掀起烟尘
            for (int side = -1; side <= 1; side += 2) {
                float x = combat.lotusX + side * combat.lotusFront(), g = world.groundBelow(x, combat.lotusGround + 160);
                if (g < -9999) continue;
                float k = 1 - combat.lotusAge / 0.6f;
                fx.puff(x, g + 10, side * 260, 90 + 190 * k, 14 + 16 * k, 1.8f, 0.5f, 0.6f * k + 0.15f, waveClock == 0 && side > 0 ? Fx.DUST : Fx.VIOLET);
            }
        }
    }

    private void rebirth() {
        World.Platform p = world.next(hero.x - 40);
        if (p == null) return;
        float nx = Math.max(hero.x, p.x0 + 90);
        hero.rebirth(nx, p.top + 260);
        souls = SOULS;
        guard = 1.6f;
        footing = p.top;
        camera.snap(p.top);
        view.camX = nx - anchor();
        body.reset(hero.rig);
        combat.clear(nx);
        lens.clear();
        quake = -1;
        body.hatAway = false;
        body.burst(nx, hero.y + 70, 40, 50, 80, 0.5f);
        fx.shift(0, 0);
        fx.burst(nx, hero.y + 70, 16, 340, 22, 0.4f);
    }

    /** 跑远之后把坐标归零，避免浮点精度变差 */
    private void rebase() {
        float d = -50000;
        hero.shift(d);
        world.shift(d);
        body.shift(d, 0);
        fx.shift(d, 0);
        combat.shift(d);
        view.camX += d;
    }

    // ---------------------------------------------------------------- 演示脚本

    /** 每个招式：{时刻, 动作}，动作 0 跳 1 下 2 冲 3 按住 4 松开 5 斩 6 笠 7 噬 8 莲 9 蚀 */
    private static final float[][] SCRIPT = { // 开场先把招式过一遍，再演身法
            {0, 5, 0.12f, 5, 0.30f, 5},
            {0, 6, 0.74f, 6}, // 掷笠，再换影过去
            {0, 9},
            {0, 0, 0.26f, 0, 0.92f, 1},
            {0, 8},
            {0, 7},
            {0, 0, 0.28f, 0},
            {0, 5, 0.10f, 2, 0.24f, 0, 0.36f, 5, 0.50f, 0}, // 一气呵成：招招打断
            {0, 6},
            {0, 0, 0.1f, 3, 1.15f, 4},
            {0, 2},
            {0, 1},
            {0, 0, 0.26f, 0, 0.80f, 8},
    };
    /** 出手时前方小怪应在的距离区间（0 表示不挑），和脚下至少要剩多长的台子 */
    private static final float[][] RANGE = {
            {300, 820, 420}, {360, 780, 420}, {240, 900, 300}, {0, 0, 620}, {40, 460, 300}, {260, 640, 300}, {0, 0, 420},
            {300, 700, 640}, {420, 720, 420}, {0, 0, 620}, {0, 0, 560}, {0, 0, 620}, {0, 0, 620},
    };
    /** 演示时每隔几道沟故意跑空一次，演一回翻崖 */
    private int pits;
    private boolean daring;
    private float waitClock;

    private void drive(float dt) {
        if (hero.state == Hero.IDLE) {
            autoWait -= dt;
            if (autoWait <= 0) {
                hero.start();
                autoWait = 1.0f;
            }
            return;
        }
        float room = hero.grounded ? world.room(hero.x, hero.y) : 0;
        spare -= dt;
        if (planStep < 0) restless += dt; // 上一招演完多久了；等久了就不再挑时机
        if (wary(room)) return;
        if (planStep < 0 && spare < 0 && restless < 0.8f && hero.state == Hero.RUN && room > 200) { // 空档里顺手清一清
            float d = combat.nearest(hero.x, hero.y);
            if (d > 180 && d < 640) {
                spare = 1.3f;
                hero.attack();
            }
        }
        if (planStep < 0 && hero.state == Hero.CUT && hero.combo < 2 && hero.t > 0.08f && combat.nearest(hero.x, hero.y) < 760) hero.attack(); // 要打就打满三段
        if (planStep >= 0) {
            float[] s = SCRIPT[plan];
            planClock += dt;
            while (planStep * 2 < s.length && planClock >= s[planStep * 2]) {
                act((int) s[planStep * 2 + 1]);
                planStep++;
            }
            if (planStep * 2 >= s.length && hero.grounded && hero.state == Hero.RUN) {
                planStep = -1;
                plan = (plan + 1) % SCRIPT.length;
                autoWait = 0.25f;
                waitClock = 0;
            }
        } else if (restless > 1.2f && SCRIPT[plan][1] == 9 && hero.state == Hero.JUMP) { // 大招腾空也能放
            begin();
        } else if (hero.grounded && hero.state == Hero.RUN) {
            autoWait -= dt;
            if (autoWait <= 0 && room > (restless > 1.8f ? 220 : RANGE[plan][2])) {
                float d = combat.nearest(hero.x, hero.y);
                waitClock += dt;
                if (RANGE[plan][1] == 0 || d >= RANGE[plan][0] && d <= RANGE[plan][1] || waitClock > 0.7f || restless > 1.8f) begin();
            }
        }
        // 到崖边就跳；轮到“失足”那回就直接跑空，等够得着崖沿了再翻上去
        if (hero.grounded && room > 0 && room < Hero.SPEED * 0.13f && hero.state != Hero.DASH && !daring) {
            if (++pits % 3 == 2) daring = true;
            else hero.jump();
        }
        if (hero.grounded && room > 300) daring = false;
        if (hero.grounded || world.groundBelow(hero.x, hero.y) > -9999) return;
        World.Platform lip = world.lip(hero.x, hero.y);
        if (hero.state == Hero.WALL ? hero.t > 0.28f : hero.state == Hero.JUMP && hero.vy < -250 && (daring
                ? lip != null && hero.y < lip.top - 120
                : world.groundBelow(hero.x + hero.vx * 0.18f, hero.y) < -9999)) {
            hero.jump();
        }
    }

    private float spare, restless;

    /** 开演下一招 */
    private void begin() {
        planStep = 0;
        planClock = restless = 0;
        combat.energy = 1;
        java.util.Arrays.fill(combat.cool, 0);
    }

    private boolean ducked;

    /** 演示时的他看得穿来招：怒菇砸下来就瞬步，拳头和俯冲轮流跳过去、滑过去 */
    private boolean wary(float room) {
        if (hero.locked()) return false;
        if (!hero.grounded) { // 人在空中：眼看要撞上才瞬步
            for (Foe d : combat.foes) {
                float gap = Math.abs(d.x - hero.x - (d.kind == Foe.FROST ? d.punch * d.face : 0));
                if (d.alive && d.act == Foe.STRIKE && gap < 210 && hero.dashCd <= 0 && !hero.airDashed) {
                    hero.dash();
                    return true;
                }
            }
            return false;
        }
        for (Foe d : combat.foes) {
            float gap = d.x - hero.x;
            if (!d.alive || Math.abs(gap) > 640) continue;
            if (d.kind == Foe.SHROOM) {
                if (d.act == Foe.STRIKE && d.t > 0.46f && Math.abs(gap) < 190 && room > 300 && hero.dashCd <= 0) {
                    hero.dash();
                    return true;
                }
            } else if (d.kind == Foe.FROST ? d.act == Foe.WIND && d.t > 0.33f : d.act == Foe.STRIKE && d.t > 0.34f && d.t < 0.42f) {
                ducked = !ducked;
                if (ducked && room > 520) hero.down();
                else hero.jump();
                return true;
            }
        }
        return false;
    }

    private void act(int a) {
        switch (a) {
            case 0:
                hero.jump();
                break;
            case 1:
                hero.down();
                break;
            case 2:
                hero.dash();
                break;
            case 3:
                hero.holding = true;
                break;
            case 4:
                hero.holding = false;
                break;
            case 5:
                hero.attack();
                break;
            case 6:
            case 7:
            case 8:
                if (a == 6 && combat.hatOut()) swap();
                else if (combat.ready(a - 6)) hero.cast(a - 6);
                break;
            case 9:
                if (combat.energy >= 1 && hero.eclipse()) combat.eclipse();
                break;
            default:
                break;
        }
    }

    /** 换影：再按一次「笠」，人已站在斗笠之下，绞着的力道就地放尽 */
    private void swap() {
        if (hero.locked() || combat.hatPhase == Combat.BACK || combat.hatPhase == Combat.OUT && combat.hatAge < 0.12f) return;
        float ox = hero.x, oy = hero.y, hx = combat.hatX, hy = combat.hatY;
        fx.ghost(body, hero.rig, 0xFFB090F0, 0.5f, 0.8f);
        fx.burst(ox, oy + 76, 14, 300, 18, 0.5f);
        hero.blink(hx, hy - 118 * U);
        body.shift(hero.x - ox, hero.y - oy);
        combat.burstHat();
        body.hatAway = false;
        camera.carry(hero.x - ox);
        surge(1, 0, -500);
        fx.pop(hx, hy, 190);
        fx.burst(hx, hy, 18, 560, 22, 0.6f);
        fx.ring(hx, hy - 60, 260);
        fx.splash(hx, hy, 30, 720, 1, 0.5f);
        lens.still(0.055f);
        lens.wave(hx, hy, 70, 40);
        lens.smear(-110, 0);
        shine(1.5f, 0, -1);
        hitStop = Math.max(hitStop, 0.05f);
        camera.shake(0.7f);
        platform.haptic(3);
        shownName = "换影";
        moveAge = 0;
        moveName = Hero.JUMP;
    }

    private void quake() {
        hitStop = 0.09f;
        lens.still(0.05f);
        lens.wave(quakeX, quakeY + 20, 60, 46);
        lens.rush(0.09f);
        lens.split(9);
        camera.shake(0.95f);
        camera.punch(0.14f);
        camera.kick(0, 16);
        fx.ring(quakeX, quakeY, 340);
        fx.ring(quakeX, quakeY, 190);
        fx.splash(quakeX, quakeY, 60, 760, 0.9f, 0.4f);
        for (int i = 0; i < 3; i++) fx.dust(quakeX, quakeY, 1, 0);
        body.burst(quakeX, quakeY + 34, 30, 150, 22, 0.3f);
        combat.slam(quakeX, quakeY);
        surge(1, 0, 1100);
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 事件

    @Override
    public void jumped() {
        fx.dust(hero.x - 10, hero.y, 0.25f, -0.4f);
        fx.splash(hero.x, hero.y, 6, 240, 0.6f, 0.35f);
        fx.ring(hero.x, hero.y, 44);
        surge(0.45f, -120, -420);
        camera.kick(0, -3);
    }

    @Override
    public void flipped() {
        // 蹬空而起：脚下炸开一圈墨，人直冲上去
        surge(0.8f, -200, -700);
        fx.kickOff(hero.x, hero.y + 6);
        body.burst(hero.x, hero.y + 60, 18, 40, 40, 0.6f);
        camera.kick(0, -7);
        platform.haptic(1);
    }

    @Override
    public void landed(float power) {
        fx.dust(hero.x, hero.y, 0.2f + 0.7f * power, -0.15f);
        fx.splash(hero.x, hero.y, (int) (4 + 12 * power), 300, 0.55f, 0.25f);
        if (power > 0.55f) {
            fx.ring(hero.x, hero.y, 110 * power);
            platform.haptic(1);
        }
        camera.shake(0.32f * power);
        camera.kick(0, 7 * power);
    }

    @Override
    public void slammed() {
        // 足尖点地，先是一片寂静；震波随后才到
        quake = 0.075f;
        quakeX = hero.x + 8;
        quakeY = hero.y;
        hitStop = 0.03f;
        platform.haptic(1);
    }

    @Override
    public void dashed() {
        fx.streakFrom(hero.x - 20, hero.y + 62, 34);
        surge(1, -700, 0);
        fx.burst(hero.x, hero.y + 60, 10, 240, 16, 0.5f);
        fx.splash(hero.x, hero.y + 50, 10, 240, 1, 0.7f);
        lens.split(6);
        platform.haptic(2);
    }

    @Override
    public void dived() {
        fx.streakFrom(hero.x, hero.y + 100, 30);
        platform.haptic(1);
    }

    @Override
    public void stepped() {
        fx.puff(hero.x - 26, hero.y + 5, -90, 40, 7, 1.9f, 0.36f, 0.5f, Fx.DUST);
        fx.puff(hero.x - 34, hero.y + 4, -150, 22, 5, 2.1f, 0.30f, 0.45f, Fx.DUST);
        fx.splash(hero.x - 20, hero.y, 1, 200, 0.5f, 0.3f);
    }

    @Override
    public void clung(float wallX) {
        fx.burst(wallX - 6, hero.y + 70, 8, 200, 13, 0.2f);
        fx.splash(wallX - 6, hero.y + 70, 8, 260, 0.8f, 0.2f);
        camera.shake(0.35f);
        camera.kick(9, 0);
        platform.haptic(2);
    }

    @Override
    public void vaulted(float lipX, float lipY, boolean done) {
        if (done) {
            fx.dust(hero.x, hero.y, 0.4f, 0.2f);
            camera.kick(0, 5);
            return;
        }
        fx.kickOff(hero.x + 14, hero.y + 10);
        fx.puff(lipX + 8, lipY + 6, -40, 60, 13, 1.8f, 0.5f, 0.6f, Fx.DUST);
        fx.splash(lipX + 6, lipY + 2, 8, 220, 0.9f, 0.4f);
        platform.haptic(2);
    }

    @Override
    public void struck(int combo) {
        if (combo == 0) {
            combat.single(hero.x, hero.y);
            fx.pop(hero.x + 78 * U, hero.y + 104 * U, 46);
            surge(0.42f, -260, 60);
            camera.kick(5, 0);
        } else if (combo == 1) {
            combat.volley(hero.x, hero.y);
            fx.pop(hero.x + 72 * U, hero.y + 94 * U, 54);
            surge(0.55f, -320, 160);
            camera.kick(5, -2);
        } else {
            combat.gather(hero.x, hero.y, Hero.LOOSE_AT - 0.01f);
            surge(0.25f, 0, -260);
        }
        platform.haptic(1);
    }

    @Override
    public void followed(int beat) {
        if (beat == 0) {
            fx.pop(hero.x + 40 * U, hero.y + 130 * U, 80);
            surge(1, -620, 200);
            shine(1.1f, 0.6f, -0.6f);
            camera.kick(9, 0);
            camera.shake(0.3f);
            lens.smear(-46, 0);
            lens.split(5);
            platform.haptic(2);
        } else {
            combat.detonate();
            surge(0.5f, 0, -200);
        }
    }

    @Override
    public void pierced(float x, float y) {
        fx.splash(x, y, 3, 380, 1, 0.5f);
        fx.pop(x, y, 26);
    }

    @Override
    public void burst(float x, float y, boolean hot) {
        fx.pop(x, y, hot ? 118 : 46);
        if (!hot) return;
        fx.burst(x, y, 6, 320, 13, 0.5f);
        fx.splash(x, y, 6, 520, 1, 0.5f);
        lens.split(5);
        camera.kick(3, 3);
        camera.shake(0.42f);
        hitStop = Math.max(hitStop, 0.018f);
        platform.haptic(1);
    }

    @Override
    public void hatOpened(float x, float y) {
        fx.pop(x, y, 120);
        fx.ring(x, y - 70, 200);
        lens.wave(x, y, 60, 22);
        camera.shake(0.45f);
        platform.haptic(2);
    }

    @Override
    public void hatCaught() {
        surge(0.5f, -260, 200);
        fx.pop(hero.x + 6 * U, hero.y + 142 * U, 40);
        platform.haptic(1);
    }

    @Override
    public void released(int skill) {
        combat.cool[skill] = Combat.COOLDOWN[skill];
        surge(1, skill == 2 ? -650 : -480, skill == 2 ? 420 : 100);
        if (skill == 0) {
            combat.throwHat(hero.x, hero.y, world);
            body.hatAway = true;
            camera.kick(7, 0);
        } else if (skill == 1) {
            combat.devour(hero.x, hero.y);
            fx.burst(hero.x + 44, hero.y + 98, 12, 260, 18, 0.7f);
            body.burst(hero.x + 40, hero.y + 100, 26, 44, 44, 0.9f);
            camera.shake(0.42f);
            camera.kick(-10, 0);
        } else {
            float ground = world.groundBelow(hero.x, hero.y + 4);
            boolean near = ground > -9999 && hero.y - ground < 200;
            // 半个屏幕：镜头此时会拉远，按拉远后的画面算
            combat.lotus(hero.x, hero.y + 76, near ? ground : hero.y, width * 0.5f / 0.88f);
            if (near) {
                fx.ring(hero.x, ground, 330);
                fx.dust(hero.x, ground, 1, 0);
            }
            fx.burst(hero.x, hero.y + 76, 18, 620, 22, 0.6f);
            fx.splash(hero.x, hero.y + 60, 40, 760, 1, 0.5f);
            shine(1.7f, 0, -0.5f);
            lens.still(0.045f);
            lens.rush(0.08f);
            hitStop = Math.max(hitStop, 0.05f);
            camera.shake(0.85f);
        }
        platform.haptic(skill == 2 ? 3 : 2);
    }

    @Override
    public void eclipsed() {
        rite = 0;
        surge(0.7f, -160, 520);
        fx.kickOff(hero.x, hero.y + 6);
        fx.ring(hero.x, hero.y, 200);
        body.burst(hero.x, hero.y + 60, 30, 70, 90, 0.8f);
        platform.haptic(2);
    }

    /** 蚀日的几拍：三印、时停、一划、撕开、合拢 */
    private void rites(float t) {
        if (rite < 3 && t >= Eclipse.SEALS[rite]) {
            rite++;
            surge(0.30f, 0, 90);
            shine(0.9f, 0.6f, -0.1f);
            camera.punch(0.05f);
            lens.split(3.5f);
            platform.haptic(1);
        } else if (rite == 3 && t >= Eclipse.STOP) {
            rite++;
            surge(1, -900, 160);
            lens.still(0.075f);
            lens.rush(0.16f);
            camera.shake(0.62f);
            camera.kick(-14, 0);
            platform.haptic(3);
        } else if (rite == 4 && t >= Eclipse.DRAW) {
            rite++;
            surge(0.5f, -260, 60);
            lens.split(4);
            camera.kick(5, -3);
            platform.haptic(1);
        } else if (rite == 5 && t >= Eclipse.TEAR) {
            rite++;
            camera.shake(0.34f);
            lens.split(5);
            platform.haptic(2);
        } else if (rite == 6 && t >= Eclipse.SHUT + 0.12f) {
            rite++;
            surge(0.35f, 200, 40);
            lens.rush(-0.07f);
            lens.split(8);
            camera.shake(0.48f);
            camera.punch(0.05f);
            platform.haptic(3);
        }
    }

    // ---------------------------------------------------------------- 小怪

    @Override
    public boolean wounded(float x, float y) {
        if (guard > 0 || hero.state == Hero.DASH || hero.state == Hero.DIVE || hero.state == Hero.VAULT || hero.state == Hero.IDLE) return false;
        guard = 1.1f;
        faint = 1;
        souls = Math.max(auto ? 1 : 0, souls - 1);
        fx.splash(hero.x, hero.y + 80, 12, 420, 0.9f, 0.7f);
        fx.pop((x + hero.x) / 2, y, 70);
        body.burst(hero.x, hero.y + 70, 22, 40, 60, 0.9f);
        surge(0.7f, -500, 200);
        lens.split(10);
        camera.shake(0.6f);
        camera.kick(-9, 4);
        hitStop = Math.max(hitStop, 0.06f);
        platform.haptic(3);
        if (souls <= 0) rebirth();
        return true;
    }

    @Override
    public void bounced(float x, float y) {
        fx.ring(x, y, 90);
        fx.splash(x, y, 8, 320, 1, 0.5f);
        surge(0.7f, -120, -620);
        camera.kick(0, -8);
        platform.haptic(2);
    }

    @Override
    public void spored(float x, float y) {
        fx.puff(x - 20, y + 8, -170, 60, 16, 1.8f, 0.5f, 0.6f, Fx.VIOLET);
        fx.puff(x + 20, y + 8, 170, 60, 16, 1.8f, 0.5f, 0.6f, Fx.VIOLET);
        camera.shake(0.22f);
    }

    // ---------------------------------------------------------------- 打中

    @Override
    public void hit(float x, float y, boolean kill, int weight) {
        fx.splash(x, y, 3 + weight * 4 + (kill ? 8 : 0), 420, 1, 0.45f);
        if (kill) {
            fx.burst(x, y, 7, 230, 13, 0.4f);
            souls = Math.min(SOULS, souls + 0.25f);
        }
        hitStop = Math.max(hitStop, 0.018f * weight + (kill ? 0.02f : 0));
        if (weight > 0) camera.shake(0.12f + 0.10f * weight);
        hero.refresh();
        if (weight > 0) platform.haptic(Math.min(3, weight));
    }

    @Override
    public void cleaved() {
        surge(1, -760, 260);
        lens.split(7);
        camera.shake(0.5f);
        fx.ring(hero.x, hero.y, 300);
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720, ult = combat.ultAge;
        view.time = worldTime;
        view.clock = time;
        float dark = Eclipse.dusk(ult);
        float tilt = camera.place(view, hero.x, anchor(), time);
        body.soul.warm = 1 - dark;
        float z = camera.scale(), ox = view.sx(hero.x, 0), oy = view.base;
        boolean bent = lens.active(), halted = Eclipse.halted(ult);
        if (bent) g.openLayer();
        g.save();
        // 倾斜以画面偏下的中心为轴，天和地一起歪
        float c = M.cos(tilt), s = M.sin(tilt), mx = w / 2, my = h * 0.62f;
        g.affine(c, s, -s, c, mx - c * mx + s * my, my - s * mx - c * my);
        sun(w, z, ox, oy);
        if (halted) g.openLayer(); // 时停：除了他，整个天地都收进一层里冻住
        boolean soft = Lens.soft(lens.back);
        if (soft) g.openLayer();
        scene.sky(g, view, w, h, dark);
        eclipse.dial(g, ult, scene.sunX, scene.sunY, scene.sunSize);
        arts.spirits(g, ult, w, h);
        if (soft) g.closeLayer(lens.back, 0, null, null);
        g.save();
        zoomTo(g, z, ox, oy);
        scene.platforms(g, view, world, w, h, hero);
        arts.lotus(g, view, combat, w, h);
        foes.draw(g, view, combat, hero, w, dark);
        shadow(g);
        fx.behind(g, view, body);
        fx.spear(g, view, hero.rig, hero.vx, hero.vy, spear);
        if (halted) skills(g);
        g.restore();
        float chest = hero.y + 88 * U;
        float handX = ox + (view.sx((hero.rig.x(Rig.HAND_N) + hero.rig.x(Rig.HAND_F)) / 2, 0) - ox) * z;
        float handY = oy + (view.sy((hero.rig.y(Rig.HAND_N) + hero.rig.y(Rig.HAND_F)) / 2, 0) - oy) * z;
        if (halted) {
            scene.motes(g, view, w, h);
            float palmX = ox + (view.sx(hero.x + 58 * U, 0) - ox) * z, palmY = oy + (view.sy(hero.y + 112 * U, 0) - oy) * z;
            float riftX = ox + (view.sx(hero.x + 30, 0) - ox) * z, riftY = oy + (view.sy(chest, 0) - oy) * z;
            g.closeLayer(0, Shaders.HALT, eclipse.lens(ult, palmX, palmY, riftX, riftY, z, time), as.noise);
            eclipse.shards(g, ult, false);
        }
        soft = Lens.soft(lens.body);
        if (soft) g.openLayer();
        g.save();
        zoomTo(g, z, ox, oy);
        body.groundWisp(g, view, hero.x, hero.y);
        body.draw(g, view, hero.rig);
        g.restore();
        if (soft) g.closeLayer(lens.body, 0, null, null);
        if (ult >= 0) eclipse.seals(g, ult, handX, handY);
        if (halted) {
            eclipse.shards(g, ult, true);
        } else {
            g.save();
            zoomTo(g, z, ox, oy);
            skills(g);
            g.restore();
            fx.screen(g, view, w, h);
            scene.motes(g, view, w, h);
        }
        g.restore();
        if (bent) {
            g.closeLayer(0, Shaders.LENS, lens.params(ox + (view.sx(focusX, 0) - ox) * z, oy + (view.sy(focusY, 0) - oy) * z,
                    ox + (view.sx(lens.waveX(), 0) - ox) * z, oy + (view.sy(lens.waveY(), 0) - oy) * z, z), null);
        }
        scene.film(g, view, w, h, dark);
        eclipse.title(g, ult, w, h, safeLeft);
        hud(g);
    }

    /** 压在人身前的招式物 */
    private void skills(Gfx g) {
        arts.blades(g, view, combat);
        arts.devour(g, view, combat);
        arts.hat(g, view, combat, body, worldTime);
        arts.shreds(g, view, combat);
        fx.front(g, view);
    }

    /** 世界层以角色脚下为中心缩放 */
    private static void zoomTo(Gfx g, float z, float ox, float oy) {
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
    }

    /** 残日平时挂在右上；蚀日时移到角色身后，把人衬成剪影 */
    private void sun(float w, float z, float ox, float oy) {
        float k = Eclipse.behind(combat.ultAge);
        float bodyY = oy + z * (view.sy(hero.y + 90 * U, 0) - oy);
        scene.sunX = M.lerp(w * 0.70f, ox + 16, k);
        scene.sunY = M.lerp(196 + view.camY * 0.12f, bodyY, k);
        scene.sunSize = 1 + 0.55f * k;
    }

    private void shadow(Gfx g) {
        float ground = world.groundBelow(hero.x, hero.y + 4);
        if (ground < -9999) return;
        float k = 1 - M.clamp((hero.y - ground) / 260, 0, 0.8f);
        g.save();
        g.translate(view.sx(hero.x, 0), view.sy(ground, 0) + 2);
        g.affine(1, 0, 0, 0.14f, 0, 0);
        g.glow(-6, 0, 70 * k, M.alpha(0xB0100A18, k), false);
        g.restore();
    }

    private void hud(Gfx g) {
        float right = width - safeRight - 36, left = safeLeft + 40;
        float dark = Eclipse.showing(combat.ultAge) ? 1 : 0; // 大招演出时界面全部收起
        if (dark < 0.5f) {
            toggle(g, right - 34, 46, Arts.SAND, slow);
            toggle(g, right - 140, 46, Arts.AUTO, auto);
            arts.soulFire(g, left + 8, 42, souls, SOULS, time);
        }
        if (moveAge < 1.2f && !shownName.isEmpty() && dark < 0.3f) {
            float a = M.smooth(1.2f, 0.8f, moveAge) * M.smooth(0, 0.08f, moveAge);
            float slide = (1 - M.smooth(0, 0.18f, moveAge)) * -30;
            g.text(shownName, left + slide, 112, 42, M.alpha(M.mix(0xFF1B1228, 0xFFF2ECF8, dark), a), Gfx.LEFT);
            g.line(left + slide, 128, left + slide + 96 * M.smooth(0, 0.35f, moveAge), 126, 3, M.alpha(0xCC6E2BC8, a));
        }
        if (dark < 0.5f) { // 大招演出时把界面收起来
            for (int i = 0; i < ICON.length; i++) {
                float wait = 0, seconds = 0;
                if (i >= 1 && i <= 3) {
                    wait = M.clamp(combat.cool[i - 1] / Combat.COOLDOWN[i - 1], 0, 1);
                    seconds = combat.cool[i - 1];
                    if (i == 1 && combat.hatOut()) wait = combat.hatPhase == Combat.BACK ? 1 : 0;
                } else if (i == 4) {
                    wait = 1 - combat.energy;
                }
                arts.button(g, buttonX(i), BUTTON_Y[i], BUTTON_R[i], i == 1 && combat.hatOut() ? Arts.SWAP : ICON[i], wait, seconds, time, buttonPointer[i] >= 0);
            }
            arts.charge(g, buttonX(4), BUTTON_Y[4], BUTTON_R[4], combat.energy);
        }
        if (auto && dark < 0.3f) {
            float a = 0.55f + 0.3f * M.sin(time * 3);
            g.text("轻触接管", width / 2, 696, 24, M.alpha(0xFFF2EEF6, a), Gfx.CENTER);
        } else if (hintAge < 8 && dark < 0.3f) {
            float a = M.smooth(8, 6.5f, hintAge);
            g.text("点 跳 · 再点 翻云 · 按住 御风 · 下滑 坠星/掠地 · 右滑 瞬步 · 坠崖时点 翻崖", safeLeft + 40, 696, 22,
                    M.alpha(0xFFF2EEF6, a * 0.9f), Gfx.LEFT);
        }
    }

    private void toggle(Gfx g, float x, float y, int icon, boolean on) {
        g.circle(x, y, 28, on ? 0xE02E1A4C : 0x59231636);
        arts.icon(g, icon, x, y, 28, on ? 1 : 0.75f, 0);
    }

    // ---------------------------------------------------------------- 测试与预览用

    public float heroX() {
        return hero.x;
    }

    public float heroY() {
        return hero.y;
    }

    public int heroState() {
        return hero.state;
    }

    public float distance() {
        return distance;
    }

    public void press(int action) {
        act(action);
    }
}
