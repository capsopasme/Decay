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

    private float width = 1600, safeLeft, safeRight;
    private float acc, time, spread, hitStop, warp = 1, spear;
    private float ghostClock, waveClock, distance;
    /** 最近踩过（或正悬在其上方）的地面高度 */
    private float footing;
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
        // 升格：翻云倒悬、翻崖撑手的一瞬，和大招落笔前，时间稍稍变稠
        float want = 1;
        if (hero.state == Hero.FLIP && hero.t > 0.16f && hero.t < 0.40f) want = 0.72f;
        else if (hero.state == Hero.VAULT && !hero.locked()) want = 0.80f;
        else if (combat.ultAge > 1.44f && combat.ultAge < Combat.CLEAVE_AT) want = 0.45f;
        warp = M.approach(warp, want, 16, dt);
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
        moveAge += dt;
        hintAge += dt;
        view.time = time;
    }

    private void tick(float dt) {
        time += dt;
        if (auto) drive(dt);
        hero.catching = combat.hatOut && combat.hatAge > Combat.HAT_TIME * 0.80f ? 1 : 0;
        hero.step(dt, time);
        int state = hero.state;
        boolean gliding = state == Hero.GLIDE, flipping = state == Hero.FLIP, ulting = state == Hero.ECLIPSE;
        boolean vaulting = state == Hero.VAULT;
        spread = M.approach(spread, gliding || flipping || ulting ? 1 : 0, 7, dt);
        spear = M.approach(spear, state == Hero.DIVE ? 1 : 0, state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding || ulting && hero.t < 2.2f ? 1 : 0, 5, dt);
        float u = flipping ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        boolean airborne = !hero.grounded || state == Hero.LAND;
        body.ink = M.approach(body.ink, airborne ? 0.8f : 0, airborne ? 14 : 7, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() ? 1 : 0, 9, dt);
        float under = world.groundBelow(hero.x, hero.y + 6);
        body.floor = under;
        body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, flipping && hero.t > 0.03f && hero.t < 0.50f ? 1 : vaulting ? 0.8f
                : state == Hero.LAND && hero.t < 0.05f ? 0.6f : 0, dt);
        fx.step(dt);
        combat.step(dt, world, hero.x, hero.y, view.camX + width);
        body.hatAway = combat.hatOut;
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
        camera.step(dt, time, hero, footing, pit, combat.lotusAge, combat.ultAge);
        view.camX = hero.x - anchor();
        world.update(view.camX, width);
        if (hero.y < footing - 640) rebirth();
        if (hero.x > 60000) rebase();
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
            {0, 0},
            {0, 0, 0.26f, 0},
            {0, 5, 0.14f, 5, 0.32f, 5},
            {0, 8},
            {0, 6},
            {0, 7},
            {0, 0, 0.24f, 0, 0.80f, 1},
            {0, 9},
            {0, 5, 0.10f, 2, 0.24f, 0, 0.36f, 5, 0.50f, 0}, // 一气呵成：斩、瞬步、跃空、斩、翻云，招招打断
            {0, 0, 0.1f, 3, 1.15f, 4},
            {0, 2},
            {0, 1},
            {0, 0, 0.26f, 0, 0.70f, 8},
    };
    /** 出手时前方靶子应在的距离区间；0 表示不挑 */
    private static final float[][] RANGE = {
            {0, 0}, {0, 0}, {170, 330}, {40, 420}, {250, 560}, {260, 620}, {0, 0}, {200, 800}, {150, 420},
            {0, 0}, {0, 0}, {0, 0}, {0, 0},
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
                autoWait = 0.35f;
                waitClock = 0;
            }
        } else if (hero.grounded && hero.state == Hero.RUN) {
            autoWait -= dt;
            // 原地施术的几套占地小，短台子上也放得开
            if (autoWait <= 0 && room > (plan >= 2 && plan <= 5 || plan == 7 ? 380 : 700)) {
                float d = combat.nearest(hero.x, hero.y);
                waitClock += dt;
                if (RANGE[plan][1] == 0 || d >= RANGE[plan][0] && d <= RANGE[plan][1] || waitClock > 0.9f) {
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
                if (combat.ready(a - 6)) hero.cast(a - 6);
                break;
            case 9:
                if (combat.energy >= 1 && hero.eclipse()) combat.eclipse();
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 事件

    @Override
    public void jumped() {
        fx.dust(hero.x - 10, hero.y, 0.25f, -0.4f);
        fx.splash(hero.x, hero.y, 6, 240, 0.6f, 0.35f);
        fx.ring(hero.x, hero.y, 44);
        camera.kick(0, -3);
    }

    @Override
    public void flipped() {
        // 蹬空而起：脚下炸开一圈墨，人直冲上去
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
        hitStop = 0.12f;
        fx.flash = 0.55f;
        camera.shake(0.95f);
        camera.punch(0.16f);
        camera.kick(0, 16);
        fx.ring(hero.x + 8, hero.y, 250);
        fx.ring(hero.x + 8, hero.y, 140);
        fx.splash(hero.x, hero.y, 60, 700, 0.9f, 0.4f);
        fx.dust(hero.x, hero.y, 1, 0);
        fx.dust(hero.x, hero.y, 1, 0);
        body.burst(hero.x, hero.y + 18, 60, 140, 30, 0.55f);
        combat.slam(hero.x, hero.y);
        platform.haptic(3);
    }

    @Override
    public void dashed() {
        fx.streakFrom(hero.x - 20, hero.y + 62, 34);
        fx.burst(hero.x, hero.y + 60, 10, 240, 16, 0.5f);
        fx.splash(hero.x, hero.y + 50, 10, 240, 1, 0.7f);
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
        combat.cut(combo, hero.x, hero.y);
        fx.splash(hero.x + 140, hero.y + 80, combo == 2 ? 16 : 6, 460, 1, 0.45f);
        body.burst(hero.x + 80, hero.y + 84, combo == 2 ? 12 : 5, 80, 24, 0.55f);
        camera.kick(combo == 1 ? 3 : 6, combo == 1 ? -5 : 1);
        if (combo == 2) camera.shake(0.34f);
        platform.haptic(1);
    }

    @Override
    public void released(int skill) {
        combat.cool[skill] = Combat.COOLDOWN[skill];
        if (skill == 0) {
            combat.throwHat(hero.x, hero.y);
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
            fx.flash = Math.max(fx.flash, 0.7f);
            hitStop = Math.max(hitStop, 0.06f);
            camera.shake(0.85f);
        }
        platform.haptic(skill == 2 ? 3 : 2);
    }

    @Override
    public void eclipsed() {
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
        hitStop = Math.max(hitStop, 0.022f * weight + (kill ? 0.02f : 0));
        camera.shake(0.16f + 0.10f * weight);
        hero.refresh();
        platform.haptic(Math.min(3, weight));
    }

    @Override
    public void cleaved() {
        fx.flash = 1;
        camera.shake(1);
        camera.kick(22, 14);
        hitStop = 0.2f;
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720;
        view.time = time;
        float dark = Arts.eclipse(combat);
        float tilt = camera.place(view, hero.x, anchor(), time);
        body.rim = 0.7f + 0.35f * dark;
        g.save();
        // 倾斜以画面偏下的中心为轴，天和地一起歪
        float c = M.cos(tilt), s = M.sin(tilt), mx = w / 2, my = h * 0.62f;
        g.affine(c, s, -s, c, mx - c * mx + s * my, my - s * mx - c * my);
        float z = camera.scale(), ox = view.sx(hero.x, 0), oy = view.base;
        sun(w, z, ox, oy);
        scene.sky(g, view, w, h, dark);
        g.save();
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        scene.platforms(g, view, world, w, h, hero);
        g.restore();
        arts.ultBack(g, combat, w, h);
        g.save();
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        arts.lotus(g, view, combat, w, h);
        arts.dummies(g, view, combat, w);
        shadow(g);
        fx.behind(g, view, body);
        fx.spear(g, view, hero.rig, hero.vx, hero.vy, spear);
        body.groundWisp(g, view, hero.x, hero.y);
        body.draw(g, view, hero.rig);
        arts.slashes(g, view, combat, hero.x, hero.y);
        arts.devour(g, view, combat);
        arts.hat(g, view, combat, body);
        arts.shreds(g, view, combat);
        fx.front(g, view);
        g.restore();
        arts.ultFront(g, view, combat, w, h);
        fx.screen(g, view, w, h);
        scene.motes(g, view, w, h);
        g.restore();
        scene.film(g, view, w, h, dark);
        arts.title(g, combat, w, h, safeLeft);
        hud(g);
    }

    /** 残日平时挂在右上；蚀日时移到角色身后，把人衬成剪影 */
    private void sun(float w, float z, float ox, float oy) {
        float t = combat.ultAge, k = t < 0 ? 0 : M.smooth(0.15f, 1.15f, t) * M.smooth(Hero.ULT_TIME + 0.2f, Hero.ULT_TIME - 0.7f, t);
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
        float dark = Arts.eclipse(combat);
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
                    if (i == 1 && combat.hatOut) wait = 1;
                } else if (i == 4) {
                    wait = 1 - combat.energy;
                }
                arts.button(g, buttonX(i), BUTTON_Y[i], BUTTON_R[i], GLYPH[i], wait, seconds, time, buttonPointer[i] >= 0);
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
