package io.github.capsopasme.decay.game;

/** 主循环、手势、镜头、演示脚本和极简界面 */
public final class Game implements Hero.Events {
    public interface Platform {
        /** 1 轻 2 中 3 重 */
        void haptic(int strength);
    }

    private static final float STEP = Verlet.H;

    private final Platform platform;
    private final World world;
    private final Scene scene;
    private final Fx fx = new Fx();
    final Hero hero;
    private final HeroBody body;
    private final View view = new View();

    private float width = 1600, safeLeft, safeRight;
    private float acc, time, stepTime, spread, hitStop, comet;
    private float ghostClock, camLag, distance, punch;
    /** 世界层放大倍数 */
    private static final float ZOOM = 1.2f;
    private int moveName;
    private float moveAge = 9;

    boolean auto = true, slow;
    private float autoWait = 1.2f, hintAge;
    private int plan, planStep = -1;
    private float planClock;

    // 手势
    private float downX, downY, downAge;
    private boolean touching, gestured, jumpSent;

    public Game(Platform platform, long seed, Assets assets) {
        this.platform = platform;
        world = new World(seed);
        scene = new Scene(assets);
        hero = new Hero(world, this);
        body = new HeroBody(assets);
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
        return Math.max(460, width * 0.38f);
    }

    // ---------------------------------------------------------------- 输入（逻辑坐标，高 720）

    public void down(float x, float y) {
        if (y < 90 && x > width - safeRight - 250) { // 右上角两个按钮
            if (x > width - safeRight - 120) slow = !slow;
            else setAuto(!auto);
            touching = false;
            return;
        }
        if (auto) setAuto(false);
        downX = x;
        downY = y;
        downAge = 0;
        touching = true;
        gestured = false;
        jumpSent = false;
    }

    public void move(float x, float y) {
        if (!touching || gestured) return;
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

    public void up() {
        if (touching && !gestured && !jumpSent) hero.jump();
        touching = false;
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
        boolean gliding = hero.state == Hero.GLIDE;
        spread = M.approach(spread, gliding || hero.state == Hero.FLIP ? 1 : 0, 7, dt);
        comet = M.approach(comet, hero.state == Hero.DIVE ? 1 : 0, hero.state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding ? 1 : 0, 5, dt);
        float u = hero.state == Hero.FLIP ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, M.smooth(0, 0.12f, u) * M.smooth(1, 0.66f, u), 18, dt);
        body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, hero.state == Hero.FLIP && hero.t > 0.07f && hero.t < Hero.FLIP_TIME - 0.1f, Rig.AN_N, Rig.AN_F);
        fx.step(dt);
        ghostClock -= dt;
        boolean fast = hero.state == Hero.DASH || hero.state == Hero.DIVE;
        if (ghostClock <= 0 && fast) {
            ghostClock = 0.038f;
            fx.ghost(body, hero.rig, 0xFF6B2FC4);
        }
        if (hero.state == Hero.DASH) fx.speedLines = 1;
        if (hero.state == Hero.DIVE) fx.speedLines = Math.max(fx.speedLines, 0.7f);
        if (hero.state == Hero.SLIDE) {
            body.burst(hero.x - 36, hero.y + 8, 1, 14, 5, 0.3f);
            if ((int) (time * 120) % 3 == 0) fx.splash(hero.x + 18, hero.y, 1, 240, 0.7f, 0.3f);
        }
        if (hero.state != Hero.IDLE && hero.state != Hero.SOFT && hero.state != moveName && !Hero.NAMES[hero.state].isEmpty()) {
            if (hero.state != Hero.RUN) {
                moveName = hero.state;
                moveAge = 0;
            }
        }
        distance += Math.max(0, hero.vx) * dt;
        camera(dt);
        world.update(view.camX, width);
        if (hero.y < view.camY - 330) rebirth();
        if (hero.x > 60000) rebase();
    }

    private void camera(float dt) {
        float target = hero.x - anchor();
        // 瞬步时镜头稍慢一拍，人先冲出去
        camLag = M.approach(camLag, hero.state == Hero.DASH ? 130 : 0, hero.state == Hero.DASH ? 9 : 3.2f, dt);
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
        view.camX += d;
        for (int i = 0; i < Rig.COUNT; i++) hero.rig.p[i * 3] += d;
    }

    // ---------------------------------------------------------------- 演示脚本

    private static final String[] PLANS = {"flip", "dive", "dash", "glide", "slide", "airdash"};
    /** 每个招式：{时刻, 动作}，动作 0 跳 1 下 2 冲 3 按住 4 松开 */
    private static final float[][] SCRIPT = {
            {0, 0, 0.24f, 0},
            {0, 0, 0.2f, 0, 0.68f, 1},
            {0, 2},
            {0, 0, 0.1f, 3, 1.15f, 4},
            {0, 1},
            {0, 0, 0.3f, 2},
    };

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
                plan = (plan + 1) % PLANS.length;
                autoWait = 0.75f;
            }
        } else if (hero.grounded && hero.state == Hero.RUN) {
            autoWait -= dt;
            if (autoWait <= 0 && room > 620) {
                planStep = 0;
                planClock = 0;
            }
        }
        // 保命：到崖边就跳，快掉下去了再翻一次
        if (hero.grounded && room > 0 && room < 66 && hero.state != Hero.DASH) hero.jump();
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
            default:
                hero.holding = false;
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
    public void fell() {
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720;
        view.time = time;
        scene.sky(g, view, w, h);
        // 以角色脚下为中心放大世界层；坠星落地时镜头再顶近一下
        float z = ZOOM + 0.09f * punch, ox = view.sx(hero.x, 0), oy = view.base;
        g.save();
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        scene.platforms(g, view, world, w, h);
        shadow(g);
        fx.behind(g, view, body);
        fx.comet(g, view, hero.rig, hero.vx, hero.vy, comet);
        body.draw(g, view, hero.rig);
        fx.drops(g, view);
        g.restore();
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
        if (moveAge < 1.2f && !Hero.NAMES[moveName].isEmpty()) {
            float a = M.smooth(1.2f, 0.8f, moveAge) * M.smooth(0, 0.08f, moveAge);
            float slide = (1 - M.smooth(0, 0.18f, moveAge)) * -30;
            g.text(Hero.NAMES[moveName], left + slide, 74, 44, M.alpha(0xFF1B1228, a), Gfx.LEFT);
            g.line(left + slide, 90, left + slide + 96 * M.smooth(0, 0.35f, moveAge), 88, 3, M.alpha(0xCC6E2BC8, a));
        }
        if (auto) {
            float a = 0.55f + 0.3f * M.sin(time * 3);
            g.text("轻触接管", width / 2, 696, 24, M.alpha(0xFFF2EEF6, a), Gfx.CENTER);
        } else if (hintAge < 8) {
            float a = M.smooth(8, 6.5f, hintAge);
            g.text("点 跳 · 空中再点 侧空翻 · 按住 御风 · 下滑 坠星/掠地 · 右滑 瞬步", width / 2, 696, 23,
                    M.alpha(0xFFF2EEF6, a * 0.9f), Gfx.CENTER);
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
