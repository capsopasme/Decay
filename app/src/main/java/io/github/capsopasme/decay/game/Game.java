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

    // 技能键：斩 笠 噬 莲 蚀
    private static final String[] GLYPH = {"斩", "笠", "噬", "莲", "蚀"};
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
        for (int i = 0; i < GLYPH.length; i++) {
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
        for (int i = 0; i < GLYPH.length; i++) {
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
        view.time = time;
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
            case Hero.ECLIPSE:
                float a = combat.ultAge;
                return a > 1.45f && a < Combat.CLEAVE_AT ? 0.5f : a > Combat.CLEAVE_AT && a < 1.80f ? 0.18f : 1;
            default:
                return 1;
        }
    }

    /** 导演：每帧决定焦点给谁、远景虚到什么程度 */
    private void direct(float dt) {
        float t = hero.t, back = 0, soft = 0, rate = 7, grey = 0;
        float fx0 = hero.x, fy0 = hero.y + 84;
        int shot = Camera.shotOf(combat.ultAge);
        if (combat.ultAge >= 0) {
            float[] blur = {0, 11, 0, 9, 0};
            back = blur[shot];
            if (shot != lastShot) lens.cut(back, 0);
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
        lastShot = shot;
        lens.focus(back, soft, rate);
        lens.fade(grey);
        focusX = M.approach(focusX, fx0, 14, dt);
        focusY = M.approach(focusY, fy0, 14, dt);
        if (combat.lotusAge < 0.5f) lens.wave(combat.lotusX, combat.lotusY, combat.lotusFront(), 34 * (1 - combat.lotusAge / 0.55f));
        lamp = M.approach(lamp, 0, 5, dt);
        body.soul.lamp = lamp;
        if (shot == 2 || shot == 4) { // 日轮在背后：只勾轮廓
            body.soul.lampX = 0.1f;
            body.soul.lampY = -0.55f;
            body.soul.lampZ = 0.05f;
            if (shot == 4) { // 身后换成了浓墨：正面也要亮出来
                body.soul.lampX = 0.5f;
                body.soul.lampZ = 0.35f;
            }
            body.soul.lamp = (shot == 4 ? 1.5f : 1.1f) * scene.sunLit;
        }
    }

    private int lastShot;

    /** 招式打在角色身上的光；(x,y) 朝向光源，屏幕方向 */
    private void shine(float amount, float x, float y) {
        lamp = Math.max(lamp, amount);
        body.soul.lampX = x;
        body.soul.lampY = y;
        body.soul.lampZ = 0.6f;
    }

    private void tick(float dt) {
        time += dt;
        if (auto) drive(dt);
        hero.catching = combat.hatPhase == Combat.BACK && combat.hatX - hero.x < 260 ? 1 : 0;
        hero.step(dt, time);
        int state = hero.state;
        boolean gliding = state == Hero.GLIDE, flipping = state == Hero.FLIP, ulting = state == Hero.ECLIPSE;
        boolean vaulting = state == Hero.VAULT;
        spread = M.approach(spread, gliding || flipping || ulting ? 1 : 0, 7, dt);
        spear = M.approach(spear, state == Hero.DIVE ? 1 : 0, state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding || ulting && hero.t < 2.2f ? 1 : 0, 5, dt);
        float u = flipping ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() ? 1 : 0, 9, dt);
        rouse(dt, state);
        float under = world.groundBelow(hero.x, hero.y + 6);
        body.floor = under;
        body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, flipping && hero.t > 0.06f && hero.t < 0.40f ? 0.7f : vaulting ? 0.5f
                : state == Hero.LAND && hero.t < 0.05f ? 0.6f : 0, dt);
        fx.step(dt);
        combat.step(dt, world, hero.x, hero.y, view.camX + width);
        body.hatAway = combat.hatOut();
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
            0.10f, 0.12f, 0.15f, 0.25f, 0.18f};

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
            {0, 0, 0.28f, 0},
            {0, 8},
            {0, 6, 0.74f, 6}, // 掷笠，再换影过去
            {0, 7},
            {0, 0, 0.26f, 0, 0.92f, 1},
            {0, 9},
            {0, 5, 0.10f, 2, 0.24f, 0, 0.36f, 5, 0.50f, 0}, // 一气呵成：招招打断
            {0, 6},
            {0, 0, 0.1f, 3, 1.15f, 4},
            {0, 2},
            {0, 1},
            {0, 0, 0.26f, 0, 0.80f, 8},
    };
    /** 出手时前方靶子应在的距离区间（0 表示不挑），和脚下至少要剩多长的台子 */
    private static final float[][] RANGE = {
            {300, 820, 420}, {0, 0, 420}, {40, 420, 300}, {360, 780, 420}, {260, 640, 300}, {0, 0, 620}, {200, 800, 500},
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
        } else if (hero.grounded && hero.state == Hero.RUN) {
            autoWait -= dt;
            if (autoWait <= 0 && room > RANGE[plan][2]) {
                float d = combat.nearest(hero.x, hero.y);
                waitClock += dt;
                if (RANGE[plan][1] == 0 || d >= RANGE[plan][0] && d <= RANGE[plan][1] || waitClock > 0.7f) {
                    planStep = 0;
                    planClock = 0;
                    combat.energy = 1;
                    java.util.Arrays.fill(combat.cool, 0);
                }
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
        hero.blink(hx, hy - 118);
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
            fx.pop(hero.x + 78, hero.y + 104, 46);
            surge(0.42f, -260, 60);
            camera.kick(5, 0);
        } else if (combo == 1) {
            combat.volley(hero.x, hero.y);
            fx.pop(hero.x + 72, hero.y + 94, 54);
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
            fx.pop(hero.x + 40, hero.y + 130, 80);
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
        fx.pop(hero.x + 6, hero.y + 142, 40);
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
        surge(1, -300, 700);
        fx.burst(hero.x, hero.y + 60, 20, 420, 24, 0.7f);
        fx.ring(hero.x, hero.y, 220);
        body.burst(hero.x, hero.y + 60, 50, 80, 100, 0.8f);
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 打中

    @Override
    public void hit(float x, float y, boolean kill, int weight) {
        fx.splash(x, y, 3 + weight * 4 + (kill ? 8 : 0), 420, 1, 0.45f);
        if (kill) fx.burst(x, y, 7, 230, 13, 0.4f);
        hitStop = Math.max(hitStop, 0.018f * weight + (kill ? 0.02f : 0));
        if (weight > 0) camera.shake(0.12f + 0.10f * weight);
        hero.refresh();
        if (weight > 0) platform.haptic(Math.min(3, weight));
    }

    @Override
    public void cleaved() {
        surge(1, -1100, 200);
        lens.still(0.11f);
        lens.smear(-120, -60);
        lens.split(14);
        camera.shake(1);
        camera.kick(22, 14);
        hitStop = 0.12f;
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720;
        view.time = time;
        float dark = Arts.eclipse(combat);
        float tilt = camera.place(view, hero.x, anchor(), time);
        body.soul.warm = 1 - dark;
        float z = camera.scale(), ox = view.sx(hero.x, 0), oy = view.base;
        boolean bent = lens.active();
        if (bent) g.openLayer();
        g.save();
        // 倾斜以画面偏下的中心为轴，天和地一起歪
        float c = M.cos(tilt), s = M.sin(tilt), mx = w / 2, my = h * 0.62f;
        g.affine(c, s, -s, c, mx - c * mx + s * my, my - s * mx - c * my);
        sun(w, z, ox, oy);
        boolean soft = Lens.soft(lens.back);
        if (soft) g.openLayer();
        scene.sky(g, view, w, h, dark);
        arts.ultBack(g, combat, w, h);
        if (soft) g.closeLayer(lens.back, null);
        g.save();
        zoomTo(g, z, ox, oy);
        scene.platforms(g, view, world, w, h, hero);
        boolean close = Camera.close(combat.ultAge); // 特写里只留他一个人
        if (Camera.shotOf(combat.ultAge) == 0) arts.lotus(g, view, combat, w, h);
        if (!close) arts.dummies(g, view, combat, w);
        shadow(g);
        fx.behind(g, view, body);
        fx.spear(g, view, hero.rig, hero.vx, hero.vy, spear);
        g.restore();
        arts.ultStroke(g, combat, w, h);
        soft = Lens.soft(lens.body);
        if (soft) g.openLayer();
        g.save();
        zoomTo(g, z, ox, oy);
        body.groundWisp(g, view, hero.x, hero.y);
        body.draw(g, view, hero.rig);
        g.restore();
        if (soft) g.closeLayer(lens.body, null);
        g.save();
        zoomTo(g, z, ox, oy);
        if (!close) {
            arts.blades(g, view, combat);
            arts.devour(g, view, combat);
            arts.hat(g, view, combat, body, time);
            arts.shreds(g, view, combat);
        }
        fx.front(g, view);
        g.restore();
        arts.ultFront(g, combat, w, h);
        fx.screen(g, view, w, h);
        scene.motes(g, view, w, h);
        g.restore();
        if (bent) {
            g.closeLayer(0, lens.params(ox + (view.sx(focusX, 0) - ox) * z, oy + (view.sy(focusY, 0) - oy) * z,
                    ox + (view.sx(lens.waveX(), 0) - ox) * z, oy + (view.sy(lens.waveY(), 0) - oy) * z, z));
        }
        scene.film(g, view, w, h, dark);
        arts.title(g, combat, w, h, safeLeft);
        hud(g);
    }

    /** 世界层以角色脚下为中心缩放 */
    private static void zoomTo(Gfx g, float z, float ox, float oy) {
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
    }

    /** 残日平时挂在右上；蚀日时移到角色身后，把人衬成剪影 */
    private void sun(float w, float z, float ox, float oy) {
        float t = combat.ultAge, k = t < 0 ? 0 : (t < Camera.SHOTS[1] ? 0.5f * M.smooth(0.10f, 0.64f, t) : 1) * M.smooth(Hero.ULT_TIME + 0.2f, Hero.ULT_TIME - 0.7f, t);
        float bodyY = oy + z * (view.sy(hero.y + 96, 0) - oy);
        scene.sunX = M.lerp(w * 0.70f, ox + 16, k);
        scene.sunY = M.lerp(196 + view.camY * 0.12f, bodyY, k);
        scene.sunSize = 1 + 0.95f * k;
        scene.sunLit = t < 0 ? 0 : M.smooth(0.62f, 1.15f, t) * M.smooth(Hero.ULT_TIME - 0.3f, Combat.CLEAVE_AT + 0.35f, t);
    }

    private void shadow(Gfx g) {
        float ground = world.groundBelow(hero.x, hero.y + 4);
        if (ground < -9999) return;
        float k = 1 - M.clamp((hero.y - ground) / 260, 0, 0.8f);
        g.save();
        g.translate(view.sx(hero.x, 0), view.sy(ground, 0) + 2);
        g.affine(1, 0, 0, 0.14f, 0, 0);
        g.glow(-6, 0, 76 * k, M.alpha(0xB0100A18, k), false);
        g.restore();
    }

    private void hud(Gfx g) {
        float right = width - safeRight - 36, left = safeLeft + 40;
        float dark = Camera.shotOf(combat.ultAge) > 0 ? 1 : Arts.eclipse(combat); // 进了分镜，界面全部收起
        if (dark < 0.5f) {
            button(g, right - 34, 46, "慢", slow);
            button(g, right - 140, 46, "演", auto);
        }
        if (moveAge < 1.2f && !shownName.isEmpty() && dark < 0.3f) {
            float a = M.smooth(1.2f, 0.8f, moveAge) * M.smooth(0, 0.08f, moveAge);
            float slide = (1 - M.smooth(0, 0.18f, moveAge)) * -30;
            g.text(shownName, left + slide, 74, 44, M.alpha(M.mix(0xFF1B1228, 0xFFF2ECF8, dark), a), Gfx.LEFT);
            g.line(left + slide, 90, left + slide + 96 * M.smooth(0, 0.35f, moveAge), 88, 3, M.alpha(0xCC6E2BC8, a));
        }
        if (dark < 0.5f) { // 大招演出时把界面收起来
            for (int i = 0; i < GLYPH.length; i++) {
                float wait = 0, seconds = 0;
                if (i >= 1 && i <= 3) {
                    wait = M.clamp(combat.cool[i - 1] / Combat.COOLDOWN[i - 1], 0, 1);
                    seconds = combat.cool[i - 1];
                    if (i == 1 && combat.hatOut()) wait = combat.hatPhase == Combat.BACK ? 1 : 0;
                } else if (i == 4) {
                    wait = 1 - combat.energy;
                }
                arts.button(g, buttonX(i), BUTTON_Y[i], BUTTON_R[i], i == 1 && combat.hatOut() ? "换" : GLYPH[i], wait, seconds, time, buttonPointer[i] >= 0);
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

    private void button(Gfx g, float x, float y, String label, boolean on) {
        g.circle(x, y, 28, on ? 0xD9231636 : 0x40231636);
        g.text(label, x, y + 9, 25, on ? 0xFFEBDDFF : 0xCC231636, Gfx.CENTER);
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
