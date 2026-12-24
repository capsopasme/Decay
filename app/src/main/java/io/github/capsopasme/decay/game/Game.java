package io.github.capsopasme.decay.game;

/** 主循环、手势、镜头、演示脚本和极简界面 */
public final class Game implements Hero.Events, Combat.Hooks {
    public interface Platform {
        /** 1 轻 2 中 3 重 */
        void haptic(int strength);
    }

    private static final float STEP = Verlet.H;

    private final Platform platform;
    private final World world;
    private final Scene scene;
    private final Fx fx;
    private final Arts arts;
    final Combat combat;
    final Hero hero;
    private final HeroBody body;
    private final View view = new View();

    private float width = 1600, safeLeft, safeRight;
    private float acc, time, stepTime, spread, hitStop, comet;
    private float ghostClock, camLag, distance, punch;
    /** 世界层放大倍数 */
    private static final float ZOOM = 1.2f;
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
        return Math.max(430, width * 0.33f); // 跑得快，前方要多留视野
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
        if (hitStop > 0) {
            hitStop -= dt;
            scale *= 0.22f;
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
        stepTime = time;
        if (auto) drive(dt);
        hero.step(dt, time);
        int state = hero.state;
        boolean gliding = state == Hero.GLIDE, flipping = state == Hero.FLIP, ulting = state == Hero.ECLIPSE;
        spread = M.approach(spread, gliding || flipping || ulting ? 1 : 0, 7, dt);
        comet = M.approach(comet, state == Hero.DIVE ? 1 : 0, state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding || ulting && hero.t < 2.2f ? 1 : 0, 5, dt);
        float u = flipping ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, M.smooth(0, 0.12f, u) * M.smooth(1, 0.66f, u), 18, dt);
        boolean airborne = !hero.grounded || state == Hero.LAND;
        body.ink = M.approach(body.ink, airborne ? 1 : 0, airborne ? 20 : 7, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() ? 1 : 0, 9, dt);
        body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, flipping && hero.t > 0.07f && hero.t < Hero.FLIP_TIME - 0.1f, Rig.AN_N, Rig.AN_F);
        fx.inkTrail(hero.rig, !hero.grounded && body.ink > 0.5f && !ulting, dt);
        if (flipping && hero.t > 0.03f) {
            Rig r = hero.rig;
            fx.enso(r.x(Rig.WAIST) - Rig.OBL_X * r.z(Rig.WAIST), r.y(Rig.WAIST) + 12, hero.roll);
        }
        fx.step(dt);
        combat.step(dt, world, hero.x, hero.y, view.camX + width);
        body.hatAway = combat.hatOut;
        ghosting(dt, state);
        if (state == Hero.DASH) fx.speedLines = 1;
        if (state == Hero.DIVE) fx.speedLines = Math.max(fx.speedLines, 0.7f);
        if (state == Hero.RUN) fx.speedLines = Math.max(fx.speedLines, 0.2f);
        if (state == Hero.SLIDE) {
            body.burst(hero.x - 36, hero.y + 8, 1, 14, 5, 0.3f);
            if ((int) (time * 120) % 3 == 0) fx.splash(hero.x + 18, hero.y, 1, 240, 0.7f, 0.3f);
        }
        int name = state == Hero.CUT ? 100 + hero.combo : state;
        if (name != moveName && (name >= 100 || state != Hero.RUN && !Hero.NAMES[state].isEmpty())) {
            moveName = name;
            shownName = state == Hero.CUT ? Hero.CUT_NAMES[hero.combo] : Hero.NAMES[state];
            moveAge = 0;
        }
        if (state == Hero.RUN || state == Hero.SOFT) moveName = 0; // 下次同一招照样报名字
        distance += Math.max(0, hero.vx) * dt;
        camera(dt);
        world.update(view.camX, width);
        if (hero.y < view.camY - 330) rebirth();
        if (hero.x > 60000) rebase();
    }

    /** 残影：冲刺时是紫影，腾空时是一层层淡墨 */
    private void ghosting(float dt, int state) {
        ghostClock -= dt;
        if (ghostClock > 0) return;
        if (state == Hero.DASH || state == Hero.DIVE) {
            ghostClock = 0.036f;
            fx.ghost(body, hero.rig, 0xFFA878F0, 0.3f, 0.6f);
        } else if (!hero.grounded && (state == Hero.JUMP || state == Hero.FLIP || state == Hero.CUT)) {
            ghostClock = 0.075f;
            fx.ghost(body, hero.rig, 0xFFE8E0F8, 0.28f, 0.36f);
        } else if (hero.stride()) {
            ghostClock = 0.11f;
            fx.ghost(body, hero.rig, 0xFFC8BCE0, 0.2f, 0.2f);
        }
    }

    private void camera(float dt) {
        float target = hero.x - anchor();
        // 瞬步时镜头稍慢一拍，人先冲出去
        boolean dashing = hero.state == Hero.DASH;
        camLag = M.approach(camLag, dashing ? 150 : hero.state == Hero.ECLIPSE ? -140 : 0, dashing ? 9 : 3.2f, dt);
        view.camX = target - camLag;
        float ground = world.groundBelow(hero.x, hero.y + 2);
        float wantY;
        if (ground > -9999) wantY = ground * 0.75f + Math.max(0, hero.y - ground - 90) * 0.85f;
        else wantY = Math.max(view.camY - 30, Math.min(view.camY, hero.y));
        view.camY = M.approach(view.camY, wantY, 5.5f, dt);
        punch = M.approach(punch, 0, 4.5f, dt);
        view.shakeX = M.sin(time * 91) * fx.shake;
        view.shakeY = M.cos(time * 77) * fx.shake;
    }

    private void rebirth() {
        World.Platform p = world.next(hero.x - 40);
        if (p == null) return;
        float nx = Math.max(hero.x, p.x0 + 90);
        hero.rebirth(nx, p.top + 190);
        view.camY = p.top * 0.75f;
        view.camX = nx - anchor();
        body.reset(hero.rig);
        combat.clear(nx);
        body.hatAway = false;
        body.burst(nx, hero.y + 90, 40, 50, 90, 0.5f);
        fx.shift(0, 0);
        fx.splash(nx, hero.y + 90, 30, 260, 1, 0.6f);
    }

    /** 跑远之后把坐标归零，避免浮点精度变差 */
    private void rebase() {
        float d = -50000;
        hero.x += d;
        world.shift(d);
        body.shift(d, 0);
        fx.shift(d, 0);
        combat.shift(d);
        view.camX += d;
        for (int i = 0; i < Rig.COUNT; i++) hero.rig.p[i * 3] += d;
    }

    // ---------------------------------------------------------------- 演示脚本

    /** 每个招式：{时刻, 动作}，动作 0 跳 1 下 2 冲 3 按住 4 松开 5 斩 6 笠 7 噬 8 莲 9 蚀 */
    private static final float[][] SCRIPT = { // 开场先把招式过一遍，再演身法
            {0, 5, 0.19f, 5, 0.4f, 5},
            {0, 0, 0.24f, 0},
            {0, 6},
            {0, 7},
            {0, 8},
            {0, 9},
            {0, 0, 0.2f, 0, 0.68f, 1},
            {0, 0, 0.22f, 0, 0.62f, 5, 0.8f, 5},
            {0, 0, 0.1f, 3, 1.15f, 4},
            {0, 2},
            {0, 1},
            {0, 0, 0.3f, 2},
    };
    /** 出手时前方靶子应在的距离区间；0 表示不挑 */
    private static final float[][] RANGE = {
            {190, 330}, {0, 0}, {250, 560}, {260, 620}, {60, 260}, {200, 800},
            {0, 0}, {280, 620}, {0, 0}, {0, 0}, {0, 0}, {0, 0},
    };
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
            if (autoWait <= 0 && room > (plan >= 2 && plan <= 5 ? 380 : 700)) {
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
        // 保命：到崖边就跳，快掉下去了再翻一次
        if (hero.grounded && room > 0 && room < Hero.SPEED * 0.13f && hero.state != Hero.DASH) hero.jump();
        if (!hero.grounded && hero.vy < -250 && !hero.flipUsed && hero.state == Hero.JUMP
                && world.groundBelow(hero.x + hero.vx * 0.18f, hero.y) < -9999) {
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
        body.burst(hero.x, hero.y + 10, 16, 40, 10, 0.3f);
        fx.splash(hero.x, hero.y, 10, 260, 0.6f, 0.35f);
        fx.ring(hero.x, hero.y, 56);
    }

    @Override
    public void flipped() {
        body.burst(hero.x, hero.y + 90, 22, 50, 50, 0.6f);
        fx.splash(hero.x, hero.y + 50, 10, 300, 1, 0.8f);
        platform.haptic(1);
    }

    @Override
    public void landed(float power) {
        body.burst(hero.x, hero.y + 8, (int) (10 + 18 * power), 52, 8, 0.2f);
        fx.splash(hero.x, hero.y, (int) (6 + 16 * power), 300, 0.55f, 0.25f);
        fx.shake = Math.max(fx.shake, 3.5f * power);
    }

    @Override
    public void slammed() {
        hitStop = 0.14f;
        fx.shake = 17;
        fx.flash = 1;
        punch = 1;
        fx.ring(hero.x + 8, hero.y, 250);
        fx.ring(hero.x + 8, hero.y, 140);
        fx.splash(hero.x, hero.y, 70, 700, 0.9f, 0.4f);
        body.burst(hero.x, hero.y + 22, 70, 160, 34, 0.55f);
        platform.haptic(3);
    }

    @Override
    public void dashed() {
        body.burst(hero.x, hero.y + 70, 24, 30, 60, 0.7f);
        fx.splash(hero.x, hero.y + 60, 14, 240, 1, 0.7f);
        platform.haptic(2);
    }

    @Override
    public void dived() {
        hitStop = 0.06f;
        platform.haptic(1);
    }

    @Override
    public void stepped() {
        fx.mark(hero.x + 4, hero.y);
        fx.splash(hero.x - 8, hero.y, 2, 210, 0.45f, 0.3f);
        body.burst(hero.x - 34, hero.y + 7, 1, 8, 3, 0.2f);
    }

    @Override
    public void struck(int combo) {
        combat.cut(combo, hero.x, hero.y);
        fx.splash(hero.x + 150, hero.y + 96, combo == 2 ? 18 : 7, 460, 1, 0.45f);
        body.burst(hero.x + 90, hero.y + 100, combo == 2 ? 14 : 6, 90, 26, 0.55f);
        if (combo == 2) fx.shake = Math.max(fx.shake, 5);
        platform.haptic(1);
    }

    @Override
    public void released(int skill) {
        combat.cool[skill] = Combat.COOLDOWN[skill];
        if (skill == 0) {
            combat.throwHat(hero.x, hero.y);
            body.hatAway = true;
        } else if (skill == 1) {
            combat.devour(hero.x, hero.y);
            body.burst(hero.x + 50, hero.y + 120, 30, 50, 50, 0.9f);
            fx.shake = Math.max(fx.shake, 6);
        } else {
            float ground = world.groundBelow(hero.x, hero.y + 4);
            float base = ground > -9999 && hero.y - ground < 200 ? ground : hero.y;
            combat.lotus(hero.x, base);
            fx.ring(hero.x + 30, base, 260);
            fx.splash(hero.x + 30, base, 46, 620, 1, 0.45f);
            body.burst(hero.x + 30, base + 24, 46, 200, 30, 0.8f);
            fx.shake = Math.max(fx.shake, 9);
        }
        platform.haptic(2);
    }

    @Override
    public void eclipsed() {
        body.burst(hero.x, hero.y + 60, 60, 90, 120, 0.8f);
        fx.ring(hero.x, hero.y, 220);
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 打中

    @Override
    public void hit(float x, float y, boolean kill, int weight) {
        fx.splash(x, y, 4 + weight * 4 + (kill ? 10 : 0), 420, 1, 0.45f);
        hitStop = Math.max(hitStop, 0.025f * weight + (kill ? 0.02f : 0));
        fx.shake = Math.max(fx.shake, 2.2f * weight);
        platform.haptic(Math.min(3, weight));
    }

    @Override
    public void cleaved() {
        fx.flash = 1;
        fx.shake = 24;
        punch = 1;
        hitStop = 0.2f;
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720;
        view.time = time;
        float dark = Arts.eclipse(combat);
        scene.sky(g, view, w, h, dark);
        // 以角色脚下为中心放大世界层；坠星落地时镜头再顶近一下，蚀日时拉远
        float z = ZOOM + 0.09f * punch - 0.12f * dark, ox = view.sx(hero.x, 0), oy = view.base;
        g.save();
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        scene.platforms(g, view, world, w, h);
        g.restore();
        arts.ultBack(g, combat, w, h);
        g.save();
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        arts.lotus(g, view, combat, false);
        arts.dummies(g, view, combat, w);
        shadow(g);
        fx.behind(g, view, body);
        fx.comet(g, view, hero.rig, hero.vx, hero.vy, comet);
        body.groundWisp(g, view, hero.x, hero.y);
        body.draw(g, view, hero.rig);
        arts.lotus(g, view, combat, true);
        arts.slashes(g, view, combat, hero.x, hero.y);
        arts.devour(g, view, combat);
        arts.hat(g, view, combat, body);
        arts.shreds(g, view, combat);
        fx.drops(g, view);
        g.restore();
        arts.ultFront(g, view, combat, w, h, safeLeft);
        fx.screen(g, view, w, h);
        scene.motes(g, view, w, h);
        hud(g);
    }

    private void shadow(Gfx g) {
        float ground = world.groundBelow(hero.x, hero.y + 4);
        if (ground < -9999) return;
        float k = 1 - M.clamp((hero.y - ground) / 260, 0, 0.8f);
        g.save();
        g.translate(view.sx(hero.x, 0), view.sy(ground, 0) + 2);
        g.affine(1, 0, 0, 0.14f, 0, 0);
        g.glow(-8, 0, 92 * k, M.alpha(0xB0100A18, k), false);
        g.restore();
    }

    private void hud(Gfx g) {
        float right = width - safeRight - 36, left = safeLeft + 40;
        button(g, right - 34, 46, "慢", slow);
        button(g, right - 140, 46, "演", auto);
        float dark = Arts.eclipse(combat);
        if (moveAge < 1.2f && !shownName.isEmpty()) {
            float a = M.smooth(1.2f, 0.8f, moveAge) * M.smooth(0, 0.08f, moveAge);
            float slide = (1 - M.smooth(0, 0.18f, moveAge)) * -30;
            g.text(shownName, left + slide, 74, 44, M.alpha(M.mix(0xFF1B1228, 0xFFF2ECF8, dark), a), Gfx.LEFT);
            g.line(left + slide, 90, left + slide + 96 * M.smooth(0, 0.35f, moveAge), 88, 3, M.alpha(0xCC6E2BC8, a));
        }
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
        if (auto) {
            float a = 0.55f + 0.3f * M.sin(time * 3);
            g.text("轻触接管", width / 2, 696, 24, M.alpha(0xFFF2EEF6, a), Gfx.CENTER);
        } else if (hintAge < 8) {
            float a = M.smooth(8, 6.5f, hintAge);
            g.text("点 跳 · 再点 空翻 · 按住 御风 · 下滑 坠星/掠地 · 右滑 瞬步", safeLeft + 40, 696, 22,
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
