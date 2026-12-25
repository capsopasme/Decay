package io.github.capsopasme.decay.game;

/** 主循环、手势、镜头、演示脚本和极简界面 */
public final class Game implements Hero.Events, Combat.Hooks, Boss.Hooks, Shade.Hooks {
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
    /** view 是主角眼里的画面（他永远朝右）；land 是真实的画面，天地和界面按它画 */
    private final View view = new View(), land = new View();
    private final Camera camera = new Camera();
    private final Lens lens = new Lens();
    private final FoePaint foes;
    final Boss boss;
    /** 「晦」的领域，和它碎壳之后的真身 */
    final Abyss abyss;
    final Shade shade;
    private final ShadePaint phantom;
    private final BossPaint crystal;
    /** 它倒下之后，日头又开始走了 */
    private float dawn, dawnAge = 99;
    private boolean duelling;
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
    /** 镜头参照的地面高度；最近一处站得稳的地方（真实坐标），出事就回到那里 */
    private float footing, stood, safeX, safeY;
    /** 所在地界，和它的题字亮了多久 */
    private World.Region region, next;
    private float regionAge = 9, nextAge;
    /** 摊开的舆图；开着的时候世界停住 */
    private boolean mapOpen;
    private final Atlas atlas = new Atlas();
    /** 镜头焦点（世界坐标），在人和目标之间切换 */
    private float focusX, focusY;
    /** 坠星落地后，震波慢半拍才到 */
    private float quake = -1, quakeX, quakeY;
    private float lamp;
    private float tapX, tapY;
    /** 大招的黑日被石壁挡着，得画到石壁前面来 */
    private boolean veiled;
    /** 出手点按体型缩放 */
    private static final float U = Rig.S / 0.84f;
    private int moveName;
    private String shownName = "";
    private float moveAge = 9;

    boolean auto = true, slow;
    private float autoWait = 1.2f, hintAge;
    private int plan, planStep = -1;
    private float planClock;

    // 左手的摇杆：按在哪儿哪儿就是中心
    private int stick = -1;
    private float stickX, stickY, tipX, tipY, stickFade;
    private boolean stickDown;
    /** 想往哪边走（真实方向），-1..1 */
    private float steer;

    /**
     * 右手的手势：点一下跳，按住御风，左右滑瞬影，往下滑是滑铲、坠星，往上滑也是跳。
     * 从空处、普攻键、格挡键上起手都行，不必抬指头，隔一小会儿可以接着滑。
     */
    private static final class Finger {
        int id = -1, button = -1;
        float x0, y0, age, rest;
        /** 滑过了（抬手不再算点一下）；跳过了、正按着 */
        boolean swiped, leapt;
    }

    private final Finger[] fingers = {new Finger(), new Finger(), new Finger(), new Finger()};
    /** 滑这么远就算数；歇这么久才认下一次 */
    private static final float SWIPE = 38, AGAIN = 0.15f;

    // 右下角的键，绕着普攻键排成一弧：普攻 格挡 笠 噬 莲 蚀
    private static final int[] ICON = {Arts.KUNAI, Arts.WARD, Arts.HAT, Arts.GHOST, Arts.LOTUS, Arts.SUN};
    private static final int[] ACTION = {5, 16, 6, 7, 8, 9};
    static final float[] BUTTON_X = {116, 296, 306, 202, 66, 70}, BUTTON_Y = {588, 634, 498, 408, 394, 262}, BUTTON_R = {74, 54, 46, 46, 46, 54};
    private final int[] buttonPointer = {-1, -1, -1, -1, -1, -1};
    private float repeat;
    /** 演示和脚本里替玩家按着格挡键 */
    private boolean warding, warded;
    /** 挡住的地方（以罩心为原点）、到现在多久；借势那一下的白光；气罩显出来的程度 */
    private float wardX, wardY, wardAge = 9, nick, wardShow;
    /** 虚蹈之后天地慢下来还剩多久、慢到什么程度；体力不够时那条在抖 */
    private float lull, hush, winded;
    /** 刚从身上穿过去的那一招 */
    private Strike passed;
    private float passing;
    /** 化开的程度：瞬影起手时散成墨，到头再凝回来 */
    private float phase;
    /** 近身出的刀光 */
    private final Blades blades;

    public Game(Platform platform, long seed, Assets assets) {
        this.platform = platform;
        world = new World();
        scene = new Scene(assets);
        hero = new Hero(world, this);
        body = new HeroBody(assets);
        fx = new Fx(assets);
        arts = new Arts(assets);
        blades = new Blades(assets);
        foes = new FoePaint(assets);
        eclipse = new Eclipse(assets);
        as = assets;
        combat = new Combat(seed, this);
        boss = new Boss(seed, world, this);
        crystal = new BossPaint(assets);
        abyss = new Abyss(assets);
        shade = new Shade(seed, this);
        phantom = new ShadePaint(assets);
        place(world.startX, world.startY);
    }

    /** 把人放到地图上某处（真实坐标），其余一切从头来 */
    void place(float x, float y) {
        if (world.side < 0) about();
        if (world.inside) world.enter(false);
        abyss.go(Abyss.OUT);
        shade.leave();
        hero.rebirth(x, y + 2);
        safeX = x;
        safeY = stood = footing = y;
        body.reset(hero.rig);
        combat.clear();
        boss.sleep();
        fx.clear();
        camera.snap(y);
        focusX = hero.x;
        focusY = hero.y;
        region = next = null;
        moveName = Hero.JUMP; // 刚落地，不报名字
        moveAge = 9;
        for (int i = 0; i < 60; i++) scene.mood(world.regionAt(hero.x, hero.y), 0.1f);
    }

    public void resize(float w, float left, float right) {
        width = w;
        safeLeft = left;
        safeRight = right;
    }

    private float anchor() {
        return Math.max(400, width * 0.33f); // 跑得快，前方要多留视野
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

    /** 右上角三个小键：舆图、演示、慢放 */
    private float toggleX(int i) {
        return width - safeRight - 70 - 78 * i;
    }

    public void down(int pointer, float x, float y) {
        if (mapOpen) {
            mapOpen = false;
            return;
        }
        if (y < 88) {
            for (int i = 0; i < 3; i++) {
                if (Math.abs(x - toggleX(i)) > 38) continue;
                if (i == 0) slow = !slow;
                else if (i == 1) setAuto(!auto);
                else if (world.inside) {
                    if (abyss.phase == Abyss.IN && shade.state != Shade.FALL) retreat();
                } else mapOpen = true;
                return;
            }
        }
        if (auto) setAuto(false);
        int button = -1;
        for (int i = 0; i < ICON.length; i++) {
            if (M.hypot(x - buttonX(i), y - BUTTON_Y[i]) < BUTTON_R[i] * 1.2f) button = i;
        }
        if (button >= 0) {
            buttonPointer[button] = pointer;
            repeat = 0.26f;
            act(ACTION[button]);
            if (button > 1) return;
        } else if (x < width * 0.44f) {
            stick = pointer;
            stickX = tipX = x;
            stickY = tipY = y;
            stickDown = false;
            return;
        }
        for (Finger f : fingers) {
            if (f.id >= 0) continue;
            f.id = pointer;
            f.button = button;
            f.x0 = x;
            f.y0 = y;
            f.age = f.rest = 0;
            f.swiped = f.leapt = false;
            return;
        }
    }

    private static final float FULL = 84;

    public void move(int pointer, float x, float y) {
        if (pointer == stick) {
            tipX = x;
            tipY = y;
            float dx = x - stickX, dy = y - stickY, far = Math.abs(dx);
            if (far > FULL) stickX = x - FULL * Math.signum(dx); // 拖过头了，中心跟着走，回拨时立刻有反应
            steer = far < 14 ? 0 : (far < 44 ? 0.4f : 1) * Math.signum(dx);
            if (dy > 58 && dy > far * 0.75f) {
                if (!stickDown) hero.down();
                stickDown = true;
            } else if (dy < 36) {
                stickDown = false;
            }
            return;
        }
        for (Finger f : fingers) {
            if (f.id != pointer) continue;
            if (f.rest > 0) { // 刚滑过：起点跟着指头走，等它歇一下
                f.x0 = x;
                f.y0 = y;
                return;
            }
            float dx = x - f.x0, dy = y - f.y0, far = f.button >= 0 ? SWIPE * 1.4f : SWIPE;
            if (Math.max(Math.abs(dx), Math.abs(dy)) < far) return;
            f.swiped = true;
            f.rest = AGAIN;
            hintAge += 1.8f; // 会用了，说明就早些收掉
            f.x0 = x;
            f.y0 = y;
            if (Math.abs(dx) > Math.abs(dy) * 0.85f) {
                f.leapt = false;
                dodge(dx > 0 ? 1 : -1);
            } else if (dy > 0) {
                f.leapt = false;
                hero.down();
            } else {
                f.leapt = true;
                f.age = 0;
                hero.jump();
            }
            return;
        }
    }

    /** 往哪边滑就往哪边瞬影。眼前有敌人、又没推着摇杆，往后滑就是面朝着它撤开 */
    private void dodge(int to) {
        if (shade.stasis > 0 || abyss.bound()) return;
        boolean ahead = to * world.side > 0;
        if (!ahead && (steer * to > 0.1f || !faced()) && hero.turnable()) {
            about();
            ahead = true;
        }
        hero.dash(ahead ? 1 : -1);
    }

    /** 正对着一个敌人 */
    private boolean faced() {
        Nemesis n = rival();
        if (n.fighting()) return n.faceX() * world.side > hero.x;
        return combat.nearest(hero.x, hero.y) < 700;
    }

    public void up(int pointer) {
        if (pointer == stick) {
            stick = -1;
            steer = 0;
            return;
        }
        for (int i = 0; i < ICON.length; i++) {
            if (buttonPointer[i] == pointer) buttonPointer[i] = -1;
        }
        for (Finger f : fingers) {
            if (f.id != pointer) continue;
            if (f.button < 0 && !f.swiped && !f.leapt) hero.jump();
            if (f.button < 0) hintAge += 0.7f;
            f.id = -1;
        }
    }

    /** 切到后台或触摸被系统收走：松开一切，不触发招式 */
    public void cancel() {
        java.util.Arrays.fill(buttonPointer, -1);
        for (Finger f : fingers) f.id = -1;
        stick = -1;
        steer = 0;
        hero.holding = false;
    }

    public void setAuto(boolean on) {
        auto = on;
        planStep = -1;
        autoWait = 0.8f;
        steer = 0;
        hero.holding = false;
        warding = false;
        if (!on) hintAge = 0;
    }

    // ---------------------------------------------------------------- 更新

    public void update(float dt) {
        dt = Math.min(dt, 1 / 30f);
        stickFade = M.approach(stickFade, stick >= 0 ? 1 : 0, 12, dt);
        if (mapOpen) {
            atlas.age += dt;
            return;
        }
        atlas.age = 0;
        boolean hold = false;
        for (Finger f : fingers) {
            if (f.id < 0) continue;
            f.age += dt;
            f.rest -= dt;
            // 在空处按住不动：稍等一下确认不是滑动，就起跳，再按着就是御风
            if (f.button < 0 && !f.swiped && !f.leapt && f.age > 0.075f) {
                f.leapt = true;
                hero.jump();
            }
            if (f.leapt && f.age > 0.2f) hold = true;
        }
        if (buttonPointer[0] >= 0 && (repeat -= dt) < 0) { // 按住普攻：自己一段段打下去
            repeat = 0.10f;
            if (hero.state != Hero.DASH && hero.state != Hero.SLIDE) act(5);
        }
        if (!auto && !scripted) hero.holding = hold;
        if (shade.stasis <= 0 && !abyss.bound()) hero.guard(warding || buttonPointer[1] >= 0);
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
        if (boss.fighting() || boss.state == Boss.FALL && boss.age < 3.3f) {
            int s = boss.stage;
            scene.mood(s == 0 ? 0.95f : s == 1 ? 0.88f : 0.74f, s == 0 ? 0.82f : s == 1 ? 0.68f : 0.52f, s == 0 ? 0.81f : s == 1 ? 0.69f : 0.56f, 0, dt);
        } else {
            scene.mood(region, dt);
        }
        scene.wrath = M.approach(scene.wrath, shade.rage, 2, dt);
        scene.light = 1 - 0.85f * shade.dark;
        dawnAge += dt;
        dawn = M.approach(dawn, boss.beaten ? 1 : 0, 0.5f, dt);
        moveAge += dt;
        hintAge += dt;
        regionAge += dt;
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
            fy0 = hero.y + 104 * U;
            if (ult < Eclipse.STOP) { // 结印：天地虚下去，只看得清这双手
                back = 9 * M.smooth(0.10f, 0.8f, ult);
                rate = 8;
            } else if (ult < Eclipse.STOP + 0.80f) { // 指尖一点，焦点从人身上滑到涟漪上去
                soft = 5.5f * M.smooth(Eclipse.STOP + 0.10f, Eclipse.STOP + 0.45f, ult);
                rate = 10;
            } else if (ult < Eclipse.DRAW) { // 又拉回来：人是实的，冻住的天地是虚的
                back = 6;
                rate = 9;
            } else if (ult < Eclipse.TEAR + 0.30f) { // 裂隙崩开：焦点猛地砸到裂口上
                soft = 6;
                rate = 34;
            } else if (ult < Eclipse.SHUT) { // 越张越慢，焦点也慢慢挪回人
                back = 3.4f * M.smooth(Eclipse.TEAR + 0.55f, Eclipse.SHUT - 0.2f, ult);
                rate = 7;
            } else if (ult < Eclipse.SHUT + Eclipse.CLOSE) { // 两指一合，焦点又回到裂口上
                rate = 14;
            } else if (ult < Eclipse.FLOW) {
                back = 5;
                rate = 24;
            } else {
                rate = 5;
            }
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
        if (hero.state == Hero.DASH && hero.t < Hero.DASH_OUT) lens.smear(-66 * hero.way, 0);
        else if (hero.state == Hero.DASH) lens.settle(dt);
        if (quake >= 0) grey = 0.85f;
        lens.focus(back, soft, rate);
        lens.fade(grey);
        focusX = M.approach(focusX, fx0, 14, dt);
        focusY = M.approach(focusY, fy0, 14, dt);
        if (combat.lotusAge < 0.5f) lens.wave(world.side * combat.lotusX, combat.lotusY, combat.lotusFront(), 34 * (1 - combat.lotusAge / 0.55f));
        lamp = M.approach(lamp, 0, 5, dt);
        body.soul.lamp = lamp;
        if (Eclipse.showing(ult)) { // 黑轮在背后，掌间的光在身前
            float hand = M.smooth(0.3f, 0.6f, ult) * M.smooth(Eclipse.STOP + 0.5f, Eclipse.STOP, ult);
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
        worldTime += drift * (1 - 0.7f * hush);
        guard -= dt;
        passing -= dt;
        faint = M.approach(faint, 0, 5, dt);
        if (ult >= 0) {
            rites(ult);
            eclipse.rootX = hero.x;
            eclipse.rootY = hero.y;
            eclipse.trace(hero.rig, hero.x, hero.y, ult);
            if (ult < Eclipse.STOP + 0.06f) { // 指尖落定的那一处，涟漪从此以它为心
                tapX = hero.rig.x(Rig.HAND_N) - hero.rig.oblX * hero.rig.z(Rig.HAND_N);
                tapY = hero.rig.y(Rig.HAND_N) - Rig.OBL_Y * hero.rig.z(Rig.HAND_N);
            }
        }
        abyss.step(dt);
        passage(dt);
        boolean bound = abyss.bound() || shade.stasis > 0; // 过场里、时间被它停住的时候，人动不了
        if (auto && !bound) drive(dt);
        float go = bound ? 0 : steer * world.side;
        if (go < -0.1f && hero.turnable()) {
            about();
            go = -go;
        }
        hero.want = Math.max(0, go);
        float reach = combat.close(hero.x, hero.y);
        hero.near = reach < (hero.state == Hero.MELEE ? 270 : 205); // 已经贴身打起来了，就多容一步
        hero.lunge = hero.near && hero.grounded ? M.clamp((reach - 62) / 0.09f, 0, 1500) : 0;
        lull -= dt;
        hush = M.approach(hush, lull > 0 ? 1 : 0, lull > 0 ? 40 : 7, dt);
        combat.tempo = 1 - 0.80f * hush;
        winded = M.approach(winded, 0, 5, dt);
        hero.catching = combat.hatPhase == Combat.BACK && combat.hatX - hero.x < 260 ? 1 : 0;
        float still = shade.stasis > 0 ? 0 : 1;
        if (abyss.phase == Abyss.SINK && abyss.age > 0.45f) hero.adrift(boss.eyeX() * world.side, boss.eyeY() - 80, 1.2f + 9 * abyss.swallowed(), dt, time);
        else if (still > 0) hero.step(dt, time);
        int state = hero.state;
        boolean gliding = state == Hero.GLIDE, flipping = state == Hero.FLIP, ulting = state == Hero.ECLIPSE;
        boolean vaulting = state == Hero.VAULT;
        spread = M.approach(spread, gliding || flipping || ulting ? 1 : 0, ulting ? 3 : 7, dt);
        spear = M.approach(spear, state == Hero.DIVE ? 1 : 0, state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding || ulting && hero.t > Eclipse.STOP + 0.3f && hero.t < Eclipse.DRAW ? 1 : 0, 5, dt);
        float u = flipping ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() && hero.vx > 380 ? 1 : 0, 9, dt);
        rouse(dt, state);
        float under = world.groundBelow(hero.x, hero.y + 6);
        body.floor = under;
        if (still > 0) body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, flipping && hero.t > 0.06f && hero.t < 0.40f ? 0.7f : vaulting ? 0.5f
                : state == Hero.LAND && hero.t < 0.05f ? 0.6f : 0, dt);
        drift *= still;
        fx.step(drift);
        world.step(drift, hero.feet, hero.x, hero.state == Hero.IDLE ? 1500 : 2100);
        boss.step(dt * combat.tempo, flow, world, hero, combat);
        if (boss.fighting() != duelling) {
            duelling = boss.fighting();
            if (duelling) combat.hush();
        }
        shade.step(dt * combat.tempo, world, hero, combat);
        phantom.step(dt * combat.tempo, shade);
        combat.face(rival(), world.side);
        if (still > 0) combat.step(dt, flow, world, hero);
        body.hatAway = combat.hatOut();
        body.hugging = state == Hero.GUARD;
        wardAge += dt;
        nick = M.approach(nick, 0, 5.5f, dt);
        wardShow = M.approach(wardShow, state == Hero.GUARD ? 1 : 0, state == Hero.GUARD ? 26 : 14, dt);
        float dt0 = hero.t;
        phase = state != Hero.DASH ? M.approach(phase, 0, 16, dt) : dt0 < Hero.DASH_IN ? 0.55f + 0.45f * dt0 / Hero.DASH_IN : dt0 < Hero.DASH_OUT ? 1 : M.smooth(Hero.DASH_OUT + 0.085f, Hero.DASH_OUT, dt0);
        body.soul.melt = Math.max(0.34f * faint, phase);
        body.gone = M.smooth(0.62f, 1, phase); // 路上没有人，只有一道墨；到了才从墨里聚出来
        blades.step(dt);
        if (quake >= 0 && (quake -= dt) < 0) quake();
        ghosting(dt, state);
        wake(dt, state);
        int name = state == Hero.CUT ? 100 + hero.combo : state == Hero.MELEE ? 110 + hero.combo : state;
        if (name != moveName && (name >= 100 || state != Hero.RUN && !Hero.NAMES[state].isEmpty())) {
            moveName = name;
            shownName = state == Hero.CUT ? Hero.CUT_NAMES[hero.combo] : state == Hero.MELEE ? Hero.MELEE_NAMES[hero.combo] : Hero.NAMES[state];
            moveAge = 0;
        }
        if (state == Hero.RUN || state == Hero.SOFT) moveName = 0; // 下次同一招照样报名字
        distance += Math.max(0, hero.vx) * dt;
        track(dt);
        camera.step(dt, hero, footing, combat.lotusAge, combat.ultAge, width, anchor(), world.side, boss, shade);
        refold();
        if (hero.y < world.bottom) rebirth();
    }

    /** 记下站稳的地方、镜头该以哪儿为准、走进了哪处地界 */
    private void track(float dt) {
        if (hero.grounded) {
            footing = stood = hero.y;
            World.Mass m = hero.feet;
            if (m != null && m.kind != World.ROT && m.kind != World.BRIDGE && world.far(m) - hero.x > 70 && hero.x - world.near(m) > 70) {
                safeX = hero.x * world.side;
                safeY = hero.y;
            }
        } else {
            float ground = world.groundBelow(hero.x, hero.y + 2);
            if (hero.y > stood) footing = Math.max(stood, hero.y - 420); // 从哪儿跳起来的，镜头就还以哪儿为准
            else footing = Math.max(ground, hero.y - 300 - M.clamp(-hero.vy * 0.12f, 0, 170)); // 往下掉时多看一点脚下
        }
        World.Region r = world.regionAt(hero.x, hero.y);
        if (r != next) {
            next = r;
            nextAge = 0;
        }
        nextAge += dt;
        if (next != region && nextAge > 0.35f && next != null) {
            region = next;
            regionAge = 0;
        }
    }

    /** 坠进领域底下的虚空：从天上落回来。镜头、披风一起挪，看上去天地没有断过 */
    private void refold() {
        if (!world.inside || hero.y > World.DEEP) return;
        float up = World.FOLD;
        hero.y += up;
        hero.vy = Math.max(hero.vy, -1150);
        for (int i = 0; i < Rig.COUNT; i++) hero.rig.p[i * 3 + 1] += up;
        body.shift(0, up);
        camera.lift(up);
        footing += up;
        stood += up;
        focusY += up;
        abyss.fold -= up;
        hero.refresh();
    }

    /** 进出领域，落在 (x,y)（真实坐标） */
    private void cross(boolean in, float x, float y) {
        world.enter(in);
        hero.rebirth(x * world.side, y);

        safeX = x;
        safeY = y;
        footing = stood = world.groundBelow(hero.x, y + 4);
        if (footing < -9999) footing = stood = y;
        body.reset(hero.rig);
        body.hatAway = false;
        combat.clear();
        combat.hush();
        fx.clear();
        lens.clear();
        quake = -1;
        camera.snap(footing);
        focusX = hero.x;
        focusY = hero.y;
        region = next = in ? world.regionAt(hero.x, hero.y) : null;
        regionAge = in ? -1.5f : 9;
        for (int i = 0; i < 60; i++) scene.mood(world.regionAt(hero.x, hero.y), 0.1f);
    }

    /** 进出领域的过场：黑日吞人 -> 它睁开眼，你在里头 -> 打完了，领域碎成一地 -> 回到蚀顶 */
    private void passage(float dt) {
        if (abyss.phase == Abyss.OUT && boss.gaping()) {
            abyss.go(Abyss.SINK);
            platform.haptic(3);
        } else if (abyss.phase == Abyss.SINK) {
            float k = abyss.swallowed();
            camera.rumble(0.25f + 0.65f * k);
            lens.rush(-0.05f - 0.16f * k * k);
            lens.split(4 + 9 * k);
            if (abyss.age >= Abyss.SINK_TIME) {
                boss.state = Boss.HOLLOW;
                cross(true, World.ABYSS - 900, 330);
                souls = SOULS;
                combat.energy = Math.max(combat.energy, 0.5f);
                abyss.go(Abyss.OPEN);
            }
        } else if (abyss.phase == Abyss.OPEN && !shade.present() && abyss.age > 1.5f) {
            shade.arrive();
        } else if (abyss.phase == Abyss.IN && shade.state == Shade.FALL && shade.age > 3.1f) {
            abyss.go(Abyss.BREAK);
            camera.shake(0.7f);
            platform.haptic(3);
        } else if (abyss.phase == Abyss.BREAK) {
            if (world.inside && abyss.age > 1.02f) {
                shade.leave();
                cross(false, Boss.HOME - 560, world.groundBelow((Boss.HOME - 560) * world.side, 2400) + 60);
                boss.finish();
            } else if (abyss.age > Abyss.BREAK_TIME) {
                abyss.go(Abyss.OUT);
            }
        }
    }

    /** 不打了，从领域里退出去 */
    private void retreat() {
        shade.leave();
        cross(false, Boss.HOME - 1800, 2120);
        boss.flee();
        abyss.go(Abyss.OUT);
        fx.flash = 1;
        souls = SOULS;
    }

    /** 主角转身：天地不动，他的一切坐标左右镜像 */
    @Override
    public void about() {
        world.side = -world.side;
        hero.flip();
        body.flip(hero.rig);
        fx.flip();
        combat.flip();
        blades.flip();
        camera.flip(width, anchor());
        focusX = -focusX;
        quakeX = -quakeX;
        if (hero.grounded && Math.abs(hero.vx) > 300) { // 急转：脚下犁出一道烟
            fx.dust(hero.x - 14, hero.y, 0.35f, -0.5f);
            surge(0.4f, 260, 60);
        }
    }

    @Override
    public void kicked(float wallX) {
        fx.burst(wallX - 4, hero.y + 50, 8, 260, 14, 0.4f);
        fx.splash(wallX - 4, hero.y + 50, 8, 320, 0.9f, 0.4f);
        surge(0.7f, -200, -500);
        camera.kick(8, -3);
        platform.haptic(2);
        shownName = "踏壁";
        moveAge = 0;
        moveName = Hero.JUMP;
    }

    /** 各状态下的激荡底数。平时压得很低，动静的反差全靠它 */
    private static final float[] CALM = {0, 0.05f, 0.10f, 0.42f, 0.12f, 0.20f, 0.70f, 0.30f, 0.12f, 0.95f, 0.22f, 0.10f, 0.40f,
            0.10f, 0.12f, 0.15f, 0.25f, 0.08f, 0.03f, 0.45f, 0.16f, 0.4f, 0.6f, 0.2f};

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
        if (ghostClock > 0 || state != Hero.DIVE) return;
        ghostClock = 0.034f;
        fx.ghost(body, hero.rig, 0xFFA078E8, 0.24f, 0.5f);
    }

    /** 动作进行中持续留下的痕迹 */
    private void wake(float dt, int state) {
        waveClock += dt;
        boolean beat = waveClock >= 0.022f;
        if (beat) waveClock = 0;
        if (state == Hero.DASH) {
            if (hero.t < Hero.DASH_OUT) {
                fx.blinkTo(hero.x, hero.y + 66);
                fx.rushing(1, hero.vx, 0);
                body.shift(hero.vx * dt * 0.62f, 0); // 斗篷跟着人一起过去，只落后一截
            }
        } else if (state == Hero.DIVE) {
            fx.streakTo(hero.x, hero.y + 90);
            fx.rushing(1, hero.vx, hero.vy);
        } else if (state == Hero.SLIDE && beat) { // 脚跟犁起一溜烟，拖地的手划出火星
            float k = M.smooth(Hero.SLIDE_TIME, 0.05f, hero.t);
            fx.puff(hero.x + 50, hero.y + 6, -260 * k, 70 + 90 * k, 11, 1.9f, 0.40f, 0.6f, Fx.DUST);
            fx.puff(hero.x - 20, hero.y + 4, -160, 26, 8, 2.2f, 0.36f, 0.45f, waveClock == 0 ? Fx.DUST : Fx.VIOLET);
            fx.splash(hero.rig.x(Rig.HAND_F), hero.y + 3, 1, 300 * k + 60, 0.7f, 0.85f);
            body.burst(hero.x - 30, hero.y + 7, 1, 12, 4, 0.3f);
        } else if (state == Hero.WALL && beat) {
            fx.puff(hero.x + 28, hero.y + 96, -60, 130, 8, 1.5f, 0.32f, 0.6f, Fx.DUST);
            fx.splash(hero.x + 28, hero.y + 20, 1, 160, 0.8f, 0.3f);
        } else if (hero.grounded && beat && (state == Hero.IDLE && hero.vx > 260 || hero.vx < -200)) { // 急停、急转时脚下擦出的烟
            fx.puff(hero.x + 24, hero.y + 5, hero.vx * 0.25f, 50, 9, 1.7f, 0.36f, 0.5f, Fx.DUST);
        }
        if (onWater() && beat && hero.state != Hero.IDLE && Math.abs(hero.vx) > 500) fx.splash(hero.x - 16, hero.y + 2, 1, 330, 0.7f, 0.15f);
        if (beat && combat.lotusAge < 0.55f) { // 莲的波前贴着地面推过去，两边都掀起烟尘
            for (int side = -1; side <= 1; side += 2) {
                float x = combat.lotusX + side * combat.lotusFront(), g = world.groundBelow(x, combat.lotusGround + 160);
                if (g < -9999) continue;
                float k = 1 - combat.lotusAge / 0.6f;
                fx.puff(x, g + 10, side * 260, 90 + 190 * k, 14 + 16 * k, 1.8f, 0.5f, 0.6f * k + 0.15f, waveClock == 0 && side > 0 ? Fx.DUST : Fx.VIOLET);
            }
        }
    }

    private boolean onWater() {
        return hero.grounded && hero.feet != null && hero.feet.kind == World.WATER;
    }

    /** 坠底，或者魂火灭尽：回到最近站稳的地方，重新聚拢 */
    private void rebirth() {
        float nx = safeX * world.side;
        hero.rebirth(nx, safeY + 180);
        souls = SOULS;
        guard = 1.6f;
        footing = stood = safeY;
        camera.snap(safeY);
        body.reset(hero.rig);
        combat.clear();
        boss.retry();
        shade.retry();

        lens.clear();
        quake = -1;
        body.hatAway = false;
        body.burst(nx, hero.y + 70, 40, 50, 80, 0.5f);
        fx.clear();
        fx.burst(nx, hero.y + 70, 16, 340, 22, 0.4f);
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
            {0, 2, 0.16f, 5, 0.34f, 5, 0.56f, 5, 0.82f, 5}, // 闪到跟前，袖刃一套打完
    };
    /** 出手时前方小怪应在的距离区间（0 表示不挑），和脚下至少要剩多长的台子 */
    private static final float[][] RANGE = {
            {300, 820, 420}, {360, 780, 420}, {240, 900, 300}, {0, 0, 620}, {40, 460, 300}, {260, 640, 300}, {0, 0, 420},
            {300, 700, 640}, {420, 720, 420}, {0, 0, 620}, {0, 0, 560}, {0, 0, 620}, {0, 0, 620}, {420, 680, 700},
    };
    /** 演示时每隔几道沟故意跑空一次，演一回翻崖 */
    private int pits;
    private boolean daring;
    private float waitClock;

    /** 演示时往哪边走；多久没挪窝了 */
    private int heading = 1;
    private float markX, markAge;

    private void drive(float dt) {
        float tx = hero.x * world.side;
        if (world.inside) {
            shadowed(dt, tx);
            return;
        }
        if (boss.fighting()) {
            duelist(dt, tx);
            return;
        }
        if (tx > world.right - 2600) heading = -1;
        if (tx < -1300) heading = 1;
        steer = heading;
        markAge += dt;
        if (Math.abs(tx - markX) > 260) {
            markX = tx;
            markAge = 0;
        } else if (markAge > 9) { // 实在过不去就掉头
            heading = -heading;
            markAge = 0;
        }
        boolean gust = world.windy(hero.x, hero.y + 20);
        if (gust && world.lip(hero.x, hero.y) == null && world.wallAt(hero.x, hero.x + 420, hero.y, 100) != null) { // 井底有风：站到风里去，张袖让它托上来
            steer = 0;
            if (hero.grounded) hero.jump();
            hero.holding = true;
            return;
        }
        hero.holding = gust && !hero.grounded && hero.vy < 200;
        float room = hero.grounded ? world.room(hero.x, hero.y) : 0;
        spare -= dt;
        if (planStep < 0) restless += dt; // 上一招演完多久了；等久了就不再挑时机
        if (wary(room)) return;
        if (planStep < 0 && spare < 0 && restless < 0.8f && hero.state == Hero.RUN && room > 200) { // 空档里顺手清一清
            float d = combat.nearest(hero.x, hero.y);
            if (d > 60 && d < 640) {
                spare = d < 260 ? 0.12f : 1.3f; // 贴上了就用袖刃一段段打完
                hero.attack();
            }
        }
        if (planStep < 0 && (hero.state == Hero.CUT && hero.combo < 2 || hero.state == Hero.MELEE && hero.combo < 3) && hero.t > 0.08f && combat.nearest(hero.x, hero.y) < 760) hero.attack(); // 要打就打满三段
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
        // 到崖边、壁前就跳；轮到“失足”那回就直接跑空，等够得着崖沿了再翻上去
        if (hero.grounded && room < Hero.SPEED * 0.13f && hero.state != Hero.DASH && !daring) {
            if (++pits % 3 == 2) daring = true;
            else hero.jump();
        }
        if (hero.grounded && room > 300) daring = false;
        if (hero.grounded) return;
        World.Mass lip = world.lip(hero.x, hero.y);
        if (hero.state == Hero.WALL) {
            if (hero.t > 0.28f) hero.jump();
        } else if (hero.state == Hero.JUMP && hero.vy < -250 && (daring ? lip != null && hero.y < world.brow(lip) - 120
                : world.groundBelow(hero.x + hero.vx * 0.18f, hero.y) < hero.y - 420 || lip != null)) {
            hero.jump();
        }
    }

    /** 起跳之后隔多久再翻一下；小于 0 表示不用 */
    private float again = -1;
    private int turnOf;

    /** 演示时和「晦」过招：先看要躲什么，没有威胁才还手 */
    private void duelist(float dt, float tx) {
        planStep = -1;
        spare -= dt;
        hero.holding = false;
        float dx = boss.x - tx, gap = Math.abs(dx), to = dx > 0 ? 1 : -1;
        if (boss.state != Boss.FIGHT) {
            steer = boss.state == Boss.WAKE || gap > 330 && gap < 700 ? 0 : gap <= 330 ? -to : to;
            return;
        }
        if (again > 0 && (again -= dt) <= 0) {
            if (!hero.grounded) hero.jump();
            again = -1;
        }
        float q = boss.stage == 0 ? 1 : boss.stage == 1 ? 0.88f : 0.78f;
        boolean flee = false;
        for (Boss.Edge e : boss.edges) {
            float ahead = (tx - e.x) * e.dir - Boss.HALF;
            boolean soon = e.mode == Boss.Edge.AIM && e.t > Boss.AIM * q - (ahead < 220 ? 0.09f : 0.03f); // 贴得近，刃口一亮就得动
            if (soon || e.mode == Boss.Edge.FLY && e.t < 0.55f) {
                if (ahead > -2 * Boss.HALF && ahead < 420) {
                    if (e.high && hero.grounded && hero.state != Hero.SLIDE) hero.down();
                    else if (!e.high && hero.grounded) hero.jump();
                    else if (!hero.grounded && ahead < 200 && Math.abs(hero.y + 70 - e.y) < 110 && hero.nimble()) hero.dash();
                    return;
                }
            }
            if (e.mode == Boss.Edge.HANG) { // 一直走，别停
                flee = true;
                boolean lock = e.t > Boss.HANG * q;
                if (lock && Math.abs(tx - e.dir) < 60 && e.t > (Boss.HANG + Boss.LOCK) * q - 0.08f && hero.nimble()) hero.dash();
            }
        }
        for (Boss.Orb o : boss.orbs) {
            if (o.mode != Boss.Orb.FLY && o.mode != Boss.Orb.CHARGE) continue;
            flee = true;
            float left = o.mode == Boss.Orb.FLY ? Boss.FLIGHT - o.t : 1;
            if (left < 0.10f && Math.abs(tx - o.toX) < 120 && hero.nimble()) hero.dash();
        }
        if (flee) {
            if (tx < Boss.LEFT - 500) turnOf = 1;
            else if (tx > Boss.RIGHT + 400) turnOf = -1;
            else if (turnOf == 0) turnOf = gap < 500 ? tx < boss.x ? -1 : 1 : (int) to;
            steer = turnOf;
            if (spare < 0 && turnOf == (int) to && gap < 900) {
                spare = 0.5f;
                hero.attack();
            }
            return;
        }
        turnOf = 0;
        if (boss.act == Boss.EMBRACE && boss.t > Boss.GATHER * q - 0.20f && boss.t < Boss.GATHER * q + 0.30f && gap > Boss.SAFE - 20 && gap < Boss.REACH + 120) {
            if (hero.grounded) {
                hero.jump();
                again = 0.13f;
            }
            return;
        }
        if (boss.act == Boss.LANCE) {
            float eta = (tx - boss.beamX) * boss.beamDir / (1240 / Boss.PLOUGH);
            if (boss.beamOn > 0.9f && eta > -0.05f && eta < 0.22f && hero.grounded) {
                hero.jump();
                again = 0.20f;
                return;
            }
        }
        for (int i = 0; i < Boss.VENTS; i++) {
            if (boss.ventT[i] > Boss.VENT_WAIT - 0.12f && boss.ventT[i] < Boss.VENT_WAIT + 0.16f && Math.abs(boss.ventX[i] - tx) < 90 && hero.grounded) {
                hero.jump();
                again = 0.12f;
                return;
            }
        }
        if (boss.act == Boss.GLARE) {
            float hide = tx < Boss.HOME ? Boss.HOME - 960 : Boss.HOME + 960;
            boolean safe = boss.t < Boss.GLARE_WIND + Boss.GLARE_HOLD;
            steer = safe && Math.abs(hide - tx) > 60 ? Math.signum(hide - tx) : 0;
            if (steer != 0 && boss.t > 0.8f && Math.abs(hide - tx) > 260 && hero.nimble()) hero.dash();
            return;
        }
        // 它歇着、垂着头的时候贴上去用袖刃；起手了就拉开
        float like = boss.act == Boss.WEARY || boss.act == Boss.REST ? 250 : 520;
        steer = gap > like + 50 ? to : gap < like - 130 ? -to : 0;
        if (hero.state == Hero.MELEE) steer = 0; // 正打着就别往后退，刀会挥反
        if (boss.act == Boss.WEARY && gap > 520 && gap < 900 && hero.vigor > 60 && hero.nimble() && to * world.side > 0) hero.dash();
        if (spare > 0 || hero.locked()) return;
        if (to * world.side < 0 && hero.turnable()) about();
        spare = hero.near ? 0.12f : 0.24f;
        if (gap > 700) return;
        if (combat.energy >= 1 && (boss.act == Boss.WEARY || boss.act == Boss.REST)) act(9);
        else if (combat.ready(2) && gap < 480) act(8);
        else if (combat.ready(0)) act(6);
        else if (combat.ready(1)) act(7);
        else act(5);
        if (hero.state >= Hero.HAT) spare = 0.5f;
    }

    private float spare, restless, poised;

    /** 演示时在领域里和「朔」周旋：先躲，躲不开就架，它一露破绽就扑上去 */
    private void shadowed(float dt, float tx) {
        planStep = -1;
        spare -= dt;
        hero.holding = false;
        float cy = hero.y + 74, dx = shade.x - tx, gap = Math.abs(dx), to = dx > 0 ? 1 : -1;
        if (again > 0 && (again -= dt) <= 0) {
            if (!hero.grounded) hero.jump();
            again = -1;
        }
        if (poised > 0 && (poised -= dt) <= 0) warding = false;
        if (shade.state != Shade.FIGHT) {
            travel(World.ABYSS - 900, 20);
            return;
        }
        boolean slip = hero.nimble();
        // 刀线：快斩过来的那一下闪过去；还没到时候就先从线上走开
        float away = 0;
        for (Shade.Line l : shade.lines) {
            if (l.mode != 1 && l.mode != 2) continue;
            float lx = l.x1 - l.x0, ly = l.y1 - l.y0, d2 = lx * lx + ly * ly + 1, u = M.clamp(((tx - l.x0) * lx + (cy - l.y0) * ly) / d2, 0, 1), ox = tx - l.x0 - lx * u, oy = cy - l.y0 - ly * u;
            if (M.hypot(ox, oy * 0.62f) > 84) continue;
            float left = l.mode == 2 ? 0 : l.wind - l.t;
            if (left < 0.05f) {
                if (slip) {
                    hero.dash();
                    return;
                }
                if (poised <= 0 && l.mode == 1 && hero.vigor > 40) {
                    act(16);
                    poised = 0.24f;
                    return;
                }
            }
            if (Math.abs(ly) > 0.25f * Math.abs(lx)) away = Math.abs(ox) > 4 ? Math.signum(ox) : steer == 0 ? -to : steer;
            else if (hero.grounded && left < 0.16f && left > 0.05f && !slip) {
                hero.jump();
                return;
            }
        }
        for (int i = 0; i < Shade.WAVES; i++) { // 贴地的震波
            float ahead = (tx - shade.wx[i]) * shade.wd[i];
            if (shade.wt[i] < Shade.WAVE_TIME && ahead > -20 && ahead < 190 && Math.abs(shade.wy[i] - hero.y) < 80 && hero.grounded) {
                hero.jump();
                return;
            }
        }
        if (shade.ringAge < 90) { // 从缺口闪出去；够不着就架住
            float a = shade.gap * M.TAU / Shade.BLADES, out = M.hypot(tx - shade.ringX, cy - shade.ringY), left = Shade.STILL + Shade.HOLD - shade.ringAge;
            steer = Math.signum(M.cos(a));
            if (left > 0 && slip && out < 220 && left < 0.40f) hero.dash();
            else if (left < 0.10f && out < Shade.RING && poised <= 0) {
                act(16);
                poised = 0.36f;
            }
            return;
        }
        if (shade.act == Shade.NIGHT && shade.dark > 0.02f) { // 跟着亮处走
            travel(shade.poolX, shade.poolY - 84);
            if (away != 0 && Math.abs(shade.poolX - tx) < 60) steer = away;
            return;
        }
        if (shade.mawAge < Shade.MAW_END) { // 离那轮小黑日越远越好
            float mx = shade.mawX - tx, d = M.hypot(mx, shade.mawY - cy);
            float r = shade.burstR();
            if (r > 0 && Math.abs(d - r) < 110 && slip) hero.dash();
            else if (d < 620) travel(M.clamp(tx - Math.signum(mx) * 500, World.ABYSS - 1450, World.ABYSS + 1450), hero.grounded ? hero.y : 20);
            else steer = away;
            if (steer != 0 && d < 250 && slip) hero.dash();
            return;
        }
        if (shade.act == Shade.PLUNGE && shade.fallStep == 0) {
            float off = tx - shade.dropX, side = Math.abs(off) > 6 ? Math.signum(off) : tx < World.ABYSS ? 1 : -1;
            steer = side;
            if (shade.t > shade.follow() + Shade.LOCK - 0.05f && Math.abs(off) < 70 && slip) hero.dash();
            return;
        }
        if (shade.act == Shade.SPLIT && shade.images > 0) { // 认准光环，抢在前头打断它
            float rx = shade.ix[shade.real] - tx, ry = shade.iy[shade.real] - cy;
            if (shade.t > Shade.SPLIT_WIND * 0.9f - 0.06f * shade.stage && slip) hero.dash();
            else if (spare < 0 && shade.t > 0.24f && !hero.locked()) {
                if (Math.abs(ry) < 130 || !hero.grounded && Math.abs(ry) < 190) {
                    steer = Math.signum(rx);
                    if (steer * world.side < 0) about();
                    act(combat.ready(1) && Math.abs(rx) < 260 ? 7 : 5);
                    spare = 0.2f;
                } else if (ry > 0 && hero.grounded) {
                    hero.jump();
                    again = 0.10f;
                    spare = 0.1f;
                }
            }
            return;
        }
        if (shade.bare()) { // 偷刀
            float dy = shade.y - 70 - hero.y;
            if (gap > 300 || dy > 210) travel(shade.x - to * 170, shade.y - 150);
            else steer = gap < 90 ? -to : gap > 210 ? to : 0; // 贴到袖刃够得着的地方
            if (gap > 420 && gap < 900 && slip && Math.abs(dy) < 160) hero.dash();
            if (spare > 0 || hero.locked() || gap > 760 || Math.abs(dy) > 260) return;
            if (to * world.side < 0) about();
            if (hero.near) steer = 0;
            spare = hero.near ? 0.10f : 0.16f;
            if (combat.energy >= 1) act(9);
            else if (combat.ready(2) && gap < 420) act(8);
            else if (combat.ready(0) && gap < 420) act(6);
            else if (combat.ready(1) && gap < 330) act(7);
            else act(5);
            if (hero.state >= Hero.HAT) spare = 0.46f;
            return;
        }
        // 平时别站着不动，也别把自己逼到崖边
        if (away != 0) steer = away;
        else travel(Math.abs(tx - World.ABYSS) > 1300 || hero.y > 400 || hero.y < -200 ? World.ABYSS + (tx < World.ABYSS ? -1000 : 1000) : tx + turn(tx) * 200, 20);
        if (spare < 0 && gap < 520 && Math.abs(shade.y - 70 - hero.y) < 150 && hero.turnable()) {
            spare = 0.6f;
            if (to * world.side < 0) about();
            act(5);
        }
    }

    private int turn(float tx) {
        World.Mass m = world.under(hero.x, hero.y + 30);
        if (turnOf == 0) turnOf = 1;
        if (m != null) {
            if (tx > m.x1 - 160) turnOf = -1;
            else if (tx < m.x0 + 160) turnOf = 1;
        }
        return turnOf;
    }

    /** 往某个落脚处去：该跳就跳，跳了够不着就再翻一下，翻完还远就御风 */
    private void travel(float x, float y) {
        float tx = hero.x * world.side, dx = x - tx, up = y - hero.y;
        steer = Math.abs(dx) < 36 ? 0 : Math.signum(dx) * M.clamp(Math.abs(dx) / 160, 0.35f, 1);
        if (hero.state == Hero.WALL) {
            if (hero.t > 0.14f) hero.jump();
            return;
        }
        if (hero.grounded) {
            boolean edge = steer != 0 && steer * world.side > 0 && world.room(hero.x, hero.y) < 90;
            if (up > 70 && Math.abs(dx) < 520 || edge && (up > -160 || Math.abs(dx) > 420)) hero.jump();
            return;
        }
        boolean land = world.groundBelow(hero.x + hero.vx * 0.25f, hero.y) > hero.y - 420;
        if (hero.state == Hero.JUMP && hero.vy < (up > 110 ? 160 : -240) && (up > 40 || !land && Math.abs(dx) > 200)) hero.jump();
        hero.holding = hero.vy < 0 && (!land || Math.abs(dx) > 300) && up < 120;
    }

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
                if (d.alive && d.act == Foe.STRIKE && gap < 210 && hero.nimble()) {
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
                if (d.act == Foe.STRIKE && d.t > 0.46f && Math.abs(gap) < 190 && room > 300 && hero.nimble()) {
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

    /** 出招前先转向：摇杆推着的那边优先；没推，就转向背后逼近的那只 */
    private void face() {
        float go = steer * world.side;
        if (!hero.turnable() && !(hero.acting() && go < 0 && !hero.locked())) return;
        if (go < -0.1f || Math.abs(go) < 0.1f && combat.nearest(hero.x, hero.y) > 900 && combat.behind(hero.x, hero.y) < 620) about();
    }

    private void act(int a) {
        if (shade.stasis > 0 || abyss.bound()) return;
        if (a >= 5 && a <= 8 || a == 2) face();
        if (a == 9 && (boss.fighting() || shade.fighting()) && combat.energy >= 1 && (shade.present() ? shade.x : boss.x) * world.side < hero.x && hero.turnable()) about(); // 结印时要正对着它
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
            case 16: // 键上只管按下；松手由 buttonPointer 看着
                if (scripted || auto) warding = true;
                hero.guard(true);
                break;
            case 17:
                warding = false;
                break;
            case 18:
                hero.dash(-1);
                break;
            default: // 10 往左 11 往右 12 站住 13 踱步往左 14 踱步往右 15 摊开舆图，预览脚本用
                scripted = true;
                if (a == 15) mapOpen = !mapOpen;
                else steer = a == 10 ? -1 : a == 11 ? 1 : a == 13 ? -0.4f : a == 14 ? 0.4f : 0;
                break;
        }
    }

    private boolean scripted;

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
        stood = footing = hero.y;
        surge(1, 0, -500);
        fx.pop(hx, hy, 190);
        fx.burst(hx, hy, 18, 560, 22, 0.6f);
        fx.ring(hx, hy - 60, 260);
        fx.splash(hx, hy, 30, 720, 1, 0.5f);
        lens.still(0.055f);
        lens.wave(world.side * hx, hy, 70, 40);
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
        lens.wave(world.side * quakeX, quakeY + 20, 60, 46);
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
        if (onWater() || world.under(hero.x, hero.y + 6) != null && world.under(hero.x, hero.y + 6).kind == World.WATER) {
            for (int i = 0; i < 3; i++) fx.ripple(hero.x, hero.y, 90 + 130 * i * power);
            fx.splash(hero.x, hero.y + 2, (int) (8 + 26 * power), 460, 1.3f, 0.1f);
        } else {
            fx.dust(hero.x, hero.y, 0.2f + 0.7f * power, -0.15f);
            fx.splash(hero.x, hero.y, (int) (4 + 12 * power), 300, 0.55f, 0.25f);
        }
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

    /** 瞬影起手：人站过的地方留下一道影子，慢慢碎成墨；人已经不在那儿了 */
    @Override
    public void dashed() {
        fx.shed(body, hero.rig, 0xFFB49CF4);
        fx.blinkFrom(hero.x, hero.y + 66);
        fx.splash(hero.x, hero.y + 60, 8, 260, 1, 0.7f);
        surge(0.9f, -500 * hero.way, 60);
        lens.split(7);
        lens.still(0.018f);
        platform.haptic(1);
    }

    /** 一闪到了头：四散的墨收回来，斗篷被去势猛地往前一甩 */
    @Override
    public void arrived() {
        fx.blinkTo(hero.x, hero.y + 66);
        fx.gather(hero.x, hero.y + 66);
        body.burst(hero.x - 20 * hero.way, hero.y + 62, 16, 30, 60, 0.8f);
        surge(1, 1500 * hero.way, 120);
        if (hero.grounded) fx.dust(hero.x + 22 * hero.way, hero.y, 0.45f, 0.35f * hero.way);
        camera.kick(7 * hero.way, 0);
        camera.punch(0.035f);
        platform.haptic(2);
    }

    /** 体力不够 */
    @Override
    public void winded() {
        winded = 1;
        platform.haptic(1);
    }

    /** 虚蹈：来招擦着影子过去，那一瞬天地慢下来，只有他还走得动 */
    private void brushed(float x, float y, Strike s) {
        lull = 0.62f;
        guard = Math.max(guard, lull + 0.12f); // 天地慢着的时候碰不到他，免得刚躲开又撞在停住的刃上
        combat.riposte = 1.1f;
        hero.vigor = Math.min(Hero.VIGOR, hero.vigor + 18);
        combat.energy = Math.min(1, combat.energy + 0.06f);
        if (rival().open()) rival().unsettle(0.10f);
        hitStop = Math.max(hitStop, 0.05f);
        lens.split(10);
        lens.rush(0.07f);
        lens.wave(world.side * hero.x, hero.y + 70, 40, 30);
        camera.punch(0.07f);
        fx.pop(hero.x, hero.y + 72, 90);
        platform.haptic(2);
        shownName = "虚蹈";
        moveAge = 0;
        moveName = Hero.DASH;
    }

    @Override
    public void riposted(float x, float y) {
        shownName = "趁势";
        moveAge = 0;
        hitStop = Math.max(hitStop, 0.08f);
        lens.still(0.035f);
        lens.split(9);
        camera.shake(0.6f);
        camera.punch(0.06f);
        fx.pop(x, y, 140);
        fx.splash(x, y, 16, 680, 1, 0.8f);
        if (rival().open()) rival().unsettle(0.08f);
        platform.haptic(3);
    }

    /** 袖刃出刃 */
    @Override
    public void slashed(int combo) {
        blades.cut(combo, hero.x, hero.y, hero);
        int n = combat.slash(combo, hero.x, hero.y);
        if (n > 0) { // 打实了：攒回一点体力，越压上去打越撑得住
            hero.vigor = Math.min(Hero.VIGOR, hero.vigor + (hero.shattered ? 0 : combo == 3 ? 10 : 5));
            if (rival().open()) rival().unsettle(combo == 3 ? 0.09f : 0.035f);
        }
        float k = combo == 3 ? 1 : 0.5f + 0.1f * combo;
        surge(k, combo == 3 ? 0 : -520 - 200 * combo, combo == 1 ? 500 : 80);
        if (combo == 3) {
            fx.ring(hero.x, hero.y, 250);
            if (hero.grounded) fx.dust(hero.x, hero.y, 0.7f, 0);
            lens.split(8);
            lens.rush(0.05f);
            camera.punch(0.06f);
        } else if (combo == 2) {
            lens.smear(-40, 0);
        }
        camera.kick(5 + 3 * combo, combo == 1 ? -6 : 1);
        platform.haptic(combo == 3 ? 3 : 1);
    }

    @Override
    public void fell() {
        fx.dust(hero.x, hero.y, 0.9f, 0);
        fx.ring(hero.x, hero.y, 130);
        camera.shake(0.45f);
        camera.kick(0, 9);
        surge(0.7f, 0, 500);
        platform.haptic(2);
    }

    @Override
    public void recovered() {
        fx.gather(hero.x, hero.y + 60);
        fx.kickOff(hero.x, hero.y + 6);
        surge(0.9f, 300, -400);
        guard = Math.max(guard, 0.35f);
        shownName = "受身";
        moveAge = 0;
        moveName = Hero.DASH;
        platform.haptic(2);
    }

    /** 眼前的 BOSS */
    Nemesis rival() {
        return shade.present() ? shade : boss;
    }

    @Override
    public void dived() {
        fx.streakFrom(hero.x, hero.y + 100, 30);
        platform.haptic(1);
    }

    @Override
    public void stepped() {
        if (onWater()) {
            fx.ripple(hero.x + 10, hero.y, 70 + 50 * M.smooth(200, 700, hero.vx));
            if (hero.vx > 400) fx.splash(hero.x - 10, hero.y + 2, 4, 300, 1, 0.1f);
            return;
        }
        if (hero.vx < 320) return; // 踱步不扬尘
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
        lens.wave(world.side * x, y, 60, 22);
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
            combat.throwHat(hero.x, hero.y, hero.vx, world);
            body.hatAway = true;
            camera.kick(7, 0);
        } else if (skill == 1) {
            combat.devour(hero.x, hero.y, hero.vx);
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
        int hid = scene.gloom > 0.3f ? 9 : 0; // 背后有多大一片是石头：黑日会不会被挡住
        for (int i = 0; i < 9; i++) {
            float a = i * M.TAU / 8, r = i == 8 ? 0 : 150;
            if (world.solid(hero.x + M.cos(a) * r, hero.y + 170 + M.sin(a) * r) != null) hid++;
        }
        veiled = hid > 3;
        surge(0.7f, -160, 520);
        fx.kickOff(hero.x, hero.y + 6);
        fx.ring(hero.x, hero.y, 200);
        body.burst(hero.x, hero.y + 60, 30, 70, 90, 0.8f);
        platform.haptic(2);
    }

    /** 蚀日的几拍：三印、一点、涟漪漫过、崩开、合拢、时间流动。震动、模糊、推拉都挂在拍子上 */
    private void rites(float t) {
        // 涟漪越快，地动得越厉害；裂隙崩开之后余震渐渐平息；合拢前又隆隆地起来
        float swell = M.clamp((t - Eclipse.STOP) / Eclipse.SPREAD, 0, 1);
        if (swell > 0.1f && swell < 1) {
            camera.rumble(0.18f + 0.62f * swell * swell);
            lens.rush(0.045f * swell * swell);
        }
        if (t > Eclipse.TEAR && t < Eclipse.SHUT) camera.rumble(0.62f * (float) Math.exp(-3.0f * (t - Eclipse.TEAR)));
        float shut = M.clamp((t - Eclipse.SHUT) / Eclipse.CLOSE, 0, 1);
        if (shut > 0 && shut < 1) camera.rumble(0.2f + 0.45f * shut * shut);
        if (rite < 3 && t >= Eclipse.SEALS[rite]) {
            rite++;
            surge(0.22f, 0, 120);
            shine(0.9f, 0.6f, -0.1f);
            camera.punch(0.05f);
            lens.blink(3.4f);
            platform.haptic(1);
        } else if (rite == 3 && t >= Eclipse.STOP) { // 一指点破：极轻的一下，之后才地动山摇
            rite++;
            surge(0.30f, -160, 60);
            lens.split(3);
            camera.punch(0.10f);
            platform.haptic(1);
        } else if (rite == 4 && t >= Eclipse.STOP + Eclipse.SPREAD * 0.93f) { // 涟漪撞上画面的边
            rite++;
            surge(1, -1000, 200);
            lens.split(9);
            lens.rush(0.13f);
            camera.shake(0.95f);
            camera.kick(-16, 5);
            platform.haptic(3);
        } else if (rite == 5 && t >= Eclipse.DRAW) {
            rite++;
            surge(0.8f, -420, 260);
            lens.smear(130, -26);
            platform.haptic(1);
        } else if (rite == 6 && t >= Eclipse.TEAR) {
            rite++;
            surge(1, -1300, 300);
            lens.still(0.05f);
            lens.split(14);
            lens.rush(0.17f);
            camera.shake(1);
            camera.punch(0.16f);
            camera.kick(-10, 24);
            platform.haptic(3);
        } else if (rite == 7 && t >= Eclipse.SHUT) {
            rite++;
            lens.blink(3);
        } else if (rite == 8 && t >= Eclipse.SHUT + Eclipse.CLOSE - 0.02f) { // 合拢：一声闷响
            rite++;
            surge(0.6f, 420, 60);
            lens.rush(-0.16f);
            lens.split(13);
            lens.smear(-90, 18);
            camera.shake(0.92f);
            camera.punch(0.08f);
            camera.kick(8, -16);
            platform.haptic(3);
        }
    }

    // ---------------------------------------------------------------- 小怪

    @Override
    public void warded() {
        if (!auto) warded = true;
        surge(0.30f, 220, 60);
        body.burst(hero.x, hero.y + 70, 8, 30, 50, 0.7f);
        platform.haptic(1);
    }

    /** 挡住了一下：气罩荡开一圈纹，人被震得一沉 */
    private int block(float x, float y, Strike s) {
        float power = s.cost;
        float cx = hero.x, cy = hero.y + 72, dx = (x - cx) / 74, dy = -(y - cy) / 94, d = M.hypot(dx, dy) + 0.01f;
        wardX = dx / d * 0.8f;
        wardY = dy / d * 0.95f;
        if (d < 0.25f) {
            wardX = 0.9f;
            wardY = -0.1f;
        }
        wardAge = 0;
        hero.wardIdleHit = 0;
        float hx = cx + wardX * 74, hy = cy - wardY * 94;
        if (hero.nick()) { // 借势：一点体力不耗，反倒把对面的势弹散
            hero.vigor = Math.min(Hero.VIGOR, hero.vigor + 16);
            combat.riposte = 0.9f;
            guard = 0.42f;
            nick = 1;
            souls = Math.min(SOULS, souls + 0.2f);
            combat.energy = Math.min(1, combat.energy + 0.06f);
            hitStop = Math.max(hitStop, 0.11f);
            lens.still(0.045f);
            lens.split(12);
            lens.rush(0.09f);
            lens.wave(world.side * hx, hy, 40, 46);
            camera.shake(0.75f);
            camera.punch(0.09f);
            camera.kick(9, 3);
            shine(1.6f, 0.7f, -0.2f);
            fx.pop(hx, hy, 170);
            fx.splash(hx, hy, 22, 820, 1, 0.8f);
            fx.ring(hero.x, hero.y, 210);
            surge(1, 700, 200);
            platform.haptic(3);
            shownName = "借势";
            moveAge = 0;
            if (!shade.present() && boss.fighting()) boss.parried(); // 「朔」的由它自己的刀来报
            return Combat.PARRIED;
        }
        hero.vigor -= power;
        guard = 0.17f;
        if (hero.vigor <= 0) { // 体力被打空
            hero.shatter(-420);
            guard = 0.55f;
            hitStop = Math.max(hitStop, 0.09f);
            lens.split(13);
            lens.wave(world.side * hx, hy, 60, 36);
            camera.shake(0.9f);
            camera.kick(-14, 5);
            fx.pop(cx, cy, 150);
            fx.burst(cx, cy, 16, 520, 24, 0.7f);
            fx.splash(cx, cy, 30, 700, 1, 0.8f);
            body.burst(cx, cy, 34, 60, 70, 0.9f);
            surge(1, -800, 300);
            platform.haptic(3);
            shownName = "破势";
            moveAge = 0;
            return Combat.SMASHED;
        }
        float k = s.heft();
        hero.jammed = 0.09f + 0.12f * k; // 挡住也有硬直；瞬影可以从里头直接闪出去
        hero.vx = hero.grounded ? -170 * k * Math.signum(wardX + 0.01f) : hero.vx - 120 * k * Math.signum(wardX + 0.01f);
        fx.pop(hx, hy, 60 + 50 * k);
        fx.splash(hx, hy, (int) (5 + 8 * k), 480, 1, 0.8f);
        surge(0.55f, -320 * k, 120);
        lens.split(5 * k);
        camera.shake(0.28f + 0.3f * k);
        camera.kick(-7 * k, 2);
        hitStop = Math.max(hitStop, 0.03f * k);
        platform.haptic(2);
        return Combat.BLOCKED;
    }

    @Override
    public int wounded(float x, float y, Strike s) {
        if (guard > 0) return Combat.MISS;
        if (hero.immune() && s.dodge) {
            if (hero.brush()) brushed(x, y, s);
            passed = s;
            passing = 0.14f;
            return Combat.MISS;
        }
        if (s == passed && passing > 0) return Combat.MISS; // 同一招已经从身上穿过去了，不许它的尾巴再补一下
        if (hero.state == Hero.GUARD && s.block) return block(x, y, s);
        guard = Strike.GRACE[s.stun];
        lull = 0;
        faint = 1;
        souls = Math.max(auto ? 1 : 0, souls - 1);
        fx.splash(hero.x, hero.y + 80, 12, 420, 0.9f, 0.7f);
        fx.pop((x + hero.x) / 2, y, 70);
        body.burst(hero.x, hero.y + 70, 22, 40, 60, 0.9f);
        boolean behind = x < hero.x - 4;
        hero.hurt(s, behind);
        surge(0.8f, behind ? 700 : -700, 200);
        lens.split(9 + 3 * s.stun);
        camera.shake(0.5f + 0.18f * s.stun);
        camera.kick((behind ? 9 : -9) * (1 + 0.4f * s.stun), 4);
        hitStop = Math.max(hitStop, 0.05f + 0.03f * s.stun);
        platform.haptic(3);
        if (souls <= 0) rebirth();
        return Combat.HURT;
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

    // ---------------------------------------------------------------- 「晦」

    @Override
    public float carved(float amount, boolean head, float x, float y, float away, int weight) {
        Nemesis n = rival();
        boolean tough = n.tough();
        float took = n.hurt(amount, head, away * world.side);
        if (took <= 0) return 0;
        fx.ember = true;
        fx.pop(x, y, tough ? 26 : (head ? 62 : 46) + 13 * weight);
        fx.splash(x, y, tough ? 3 : 3 + 3 * weight, tough ? 300 : 500, 1, tough ? 0.2f : 0.75f);
        fx.ember = false;
        if (head && weight > 1) lens.split(5);
        return took;
    }

    // ---------------------------------------------------------------- 「朔」

    @Override
    public void omen(int what, float tx, float y, float power) {
        float x = tx * world.side;
        fx.ember = true;
        switch (what) {
            case Shade.BLINK:
                fx.splash(x, y, 5, 300, 1, 0.5f);
                if (power > 0) fx.pop(x, y, 40);
                break;
            case Shade.CUT:
                camera.shake(0.22f + 0.16f * power);
                camera.kick(4, -2);
                if (Math.abs(x - hero.x) < 500) lens.split(4);
                platform.haptic(1);
                break;
            case Shade.SLAM:
                fx.ring(x, y, 260);
                fx.dust(x, y, 1, 0);
                fx.splash(x, y, 30, 760, 1.2f, 0.6f);
                lens.split(9);
                lens.wave(tx, y, 50, 34);
                camera.shake(0.85f);
                camera.kick(0, 14);
                platform.haptic(3);
                break;
            case Shade.STONE:
                fx.dust(x, y, 0.8f, 0);
                fx.splash(x, y, 16, 500, 1, 0.3f);
                camera.shake(0.45f);
                platform.haptic(2);
                break;
            case Shade.BURST:
                lens.still(0.045f);
                lens.split(12);
                lens.rush(0.11f);
                lens.wave(tx, y, 60, 60);
                camera.shake(0.9f);
                camera.punch(0.06f);
                combat.shed(x, y, 26);
                platform.haptic(3);
                break;
            case Shade.STASIS: // 轮到它让时间停住
                lens.split(12);
                lens.rush(0.12f);
                camera.shake(0.7f);
                camera.punch(0.10f);
                platform.haptic(3);
                break;
            case Shade.RESUME:
                lens.split(6);
                camera.shake(0.35f);
                platform.haptic(2);
                break;
            case Shade.DARK:
                lens.split(9);
                lens.blink(3);
                camera.shake(0.6f);
                platform.haptic(3);
                break;
            case Shade.DAWN:
                fx.flash = 0.8f;
                lens.split(9);
                camera.shake(0.6f);
                platform.haptic(3);
                break;
            case Shade.STAGGER:
                fx.pop(x, y, 60 + 50 * power);
                lens.split(4 + 4 * power);
                if (power > 0.9f) {
                    hitStop = Math.max(hitStop, 0.07f);
                    camera.shake(0.5f);
                    platform.haptic(2);
                }
                break;
            case Shade.PARRY:
                fx.pop(x, y, 110);
                fx.splash(x, y, 14, 620, 1, 0.6f);
                break;
            case Shade.FURY:
                souls = Math.min(SOULS, souls + 2);
                hitStop = Math.max(hitStop, 0.08f);
                lens.still(0.06f);
                lens.split(15);
                lens.rush(0.16f);
                lens.wave(tx, y, 90, 70);
                camera.shake(1);
                camera.punch(0.09f);
                combat.shed(x, y, 40);
                fx.burst(x, y, 20, 800, 30, 0.6f);
                platform.haptic(3);
                break;
            case Shade.DYING:
                hitStop = Math.max(hitStop, 0.24f);
                lens.still(0.09f);
                lens.split(16);
                camera.shake(1);
                camera.punch(0.12f);
                combat.shed(x, y, 40);
                platform.haptic(3);
                break;
            case Shade.GIVE: // 掌上那轮黑日回到你身上
                fx.streakFrom(x, y, 18);
                fx.streakTo(hero.x, hero.y + 80);
                fx.pop(hero.x, hero.y + 80, 150);
                combat.energy = 1;
                souls = SOULS;
                shine(1.6f, 0, -0.4f);
                surge(1, -400, 500);
                body.burst(hero.x, hero.y + 70, 30, 60, 80, 0.9f);
                platform.haptic(2);
                break;
            case Shade.LAND:
                fx.ring(x, world.groundBelow(x, y), 240);
                fx.burst(x, y - 100, 12, 420, 22, 0.5f);
                lens.split(8);
                lens.wave(tx, y, 50, 36);
                camera.shake(0.55f);
                platform.haptic(3);
                break;
            default:
                break;
        }
        fx.ember = false;
    }

    @Override
    public void toll(int what, float tx, float y, float power) {
        float x = tx * world.side;
        fx.ember = true;
        switch (what) {
            case Boss.ARRIVE: // 日头停住，黑下去：全场静一下
                lens.blink(4);
                lens.wave(tx, y, 60, 26);
                camera.shake(0.45f);
                platform.haptic(2);
                break;
            case Boss.LIGHT:
                lens.split(8);
                lens.wave(tx, y, 40, 30);
                camera.punch(0.05f);
                platform.haptic(1);
                break;
            case Boss.FORM: // 猛然展开
                lens.still(0.06f);
                lens.split(13);
                lens.rush(0.15f);
                lens.wave(tx, y - 200, 120, 60);
                camera.shake(1);
                camera.kick(0, 18);
                camera.punch(0.08f);
                surge(1, -900 * Math.signum(x - hero.x), 300);
                fx.ring(x, boss.floor, 620);
                fx.burst(x, y - 250, 18, 760, 34, 0.6f);
                fx.splash(x, y - 200, 40, 900, 0.8f, 0.6f);
                platform.haptic(3);
                break;
            case Boss.CUT:
                lens.smear(40 * Math.signum(tx - boss.x + 0.01f) * world.side * power, 0);
                camera.shake(0.30f * power);
                camera.kick(5 * power, 0);
                platform.haptic(1);
                break;
            case Boss.SLAM:
                fx.ring(x, y, 150 * power + 60);
                fx.dust(x, y, 0.8f * power, 0);
                fx.splash(x, y, (int) (12 * power), 560, 1.2f, 0.6f);
                camera.shake(0.28f + 0.34f * power);
                camera.kick(0, 9 * power);
                platform.haptic(2);
                break;
            case Boss.BLAST:
                if (Math.abs(x - hero.x) < 700) camera.shake(0.34f);
                fx.splash(x, y, 4, 560, 1.4f, 0.8f);
                break;
            case Boss.CLASP:
                fx.ring(x, y, 420);
                fx.dust(x, y, 1, 0);
                fx.pop(x, y + 70, 190);
                fx.splash(x, y + 40, 26, 760, 1, 0.6f);
                lens.split(9);
                lens.rush(-0.10f);
                camera.shake(0.85f);
                camera.kick(0, 14);
                platform.haptic(3);
                break;
            case Boss.OPEN:
                lens.still(0.05f);
                lens.split(14);
                lens.rush(0.16f);
                camera.shake(0.95f);
                camera.punch(0.06f);
                platform.haptic(3);
                break;
            case Boss.SHINE:
                camera.rumble(0.38f * Math.min(1, power));
                break;
            case Boss.SHED: // 崩开一层
                souls = Math.min(SOULS, souls + 2);
                hitStop = Math.max(hitStop, 0.10f);
                lens.still(0.06f);
                lens.split(14);
                lens.wave(tx, y, 90, 66);
                camera.shake(1);
                camera.punch(0.10f);
                camera.kick(0, 16);
                surge(1, -800 * Math.signum(x - hero.x), 300);
                combat.shed(x, y, 70);
                fx.ring(x, boss.floor, 560);
                fx.burst(x, y, 20, 820, 32, 0.6f);
                platform.haptic(3);
                break;
            case Boss.DYING:
                hitStop = Math.max(hitStop, 0.22f);
                lens.still(0.08f);
                lens.split(16);
                camera.shake(1);
                camera.punch(0.12f);
                combat.shed(x, y - 200, 50);
                platform.haptic(3);
                break;
            case Boss.RELEASE: // 黑日裂开，日头从里头飞回天上
                souls = SOULS;
                combat.energy = 1;
                dawnAge = -1.2f;
                fx.flash = 1;
                lens.rush(0.14f);
                lens.wave(tx, y, 60, 60);
                camera.shake(0.8f);
                fx.burst(x, y, 22, 700, 30, 0.5f);
                combat.shed(x, y, 80);
                platform.haptic(3);
                break;
            default:
                break;
        }
        fx.ember = false;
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
        lens.split(10);
        lens.rush(0.12f);
        camera.shake(0.8f);
        camera.kick(0, 14);
        fx.ring(hero.x, hero.y, 300);
        platform.haptic(3);
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720, ult = combat.ultAge;
        int side = world.side;
        boolean below = world.inside;
        float dark = Math.max(Eclipse.dusk(ult), below ? 0.5f : boss.night);
        boolean held = Eclipse.halted(ult) && ult < Eclipse.TEAR; // 时停冻不住它；裂隙才行
        // 「朔」也会让时间停住：借同一层滤镜，跳过裂隙那一段
        float spell = shade.ringAge > Shade.STILL + 0.80f ? -1 : shade.ringAge < Shade.STILL ? Math.min(Eclipse.STOP + shade.ringAge * 1.05f, Eclipse.DRAW - 0.03f) : Eclipse.FLOW + shade.ringAge - Shade.STILL;
        boolean frozen = spell >= 0 && shade.stasis > 0;
        float tilt = side * camera.place(view, hero.x, anchor(), time); // 倾斜也按真实的左右来
        view.time = land.time = worldTime;
        view.clock = land.clock = time;
        view.obl = hero.rig.oblX;
        land.camX = side > 0 ? view.camX : -(view.camX + w);
        land.camY = view.camY;
        land.shakeX = side * view.shakeX;
        land.shakeY = view.shakeY;
        body.soul.side = side;
        body.soul.warm = (1 - dark) * (1 - scene.gloom);
        float z = camera.scale(), ox = view.sx(hero.x, 0), oy = view.base, mid = real(ox);
        boolean bent = lens.active(), halted = Eclipse.halted(ult) || spell >= 0, deep = Eclipse.showing(ult);
        if (bent) g.openLayer();
        g.save();
        // 倾斜以画面偏下的中心为轴，天和地一起歪
        float c = M.cos(tilt), s = M.sin(tilt), mx = w / 2, my = h * 0.62f;
        g.affine(c, s, -s, c, mx - c * mx + s * my, my - s * mx - c * my);
        sun(w, z, mid, oy);
        if (halted) g.openLayer(); // 时停：除了他，整个天地都收进一层里冻住
        boolean soft = Lens.soft(lens.back);
        if (soft) {
            float bpad = Math.abs(tilt) < 0.001f ? Math.min(Gfx.LAYER_PAD, lens.back * 3 + 12) : Gfx.LAYER_PAD;
            g.openLayer(bpad, false);
        }
        boolean depth = g.supportsDepthPrepass() && !soft;
        if (depth) {
            g.beginDepthPrepass();
            g.save();
            zoomTo(g, z, mid, oy);
            scene.look(land, w, h, z, mid, oy);
            scene.rockMask(g, land, world);
            g.restore();
            g.beginDepthTest();
        }
        if (below) scene.abyss(g, land, w, h, abyss.fold);
        else scene.sky(g, land, w, h, dark);
        eclipse.dial(g, ult, scene.sunX, scene.sunY, scene.sunSize);
        if (ult >= 0) {
            g.save();
            mirror(g);
            arts.spirits(g, ult, w, h);
            g.restore();
        }
        if (soft && !deep) g.closeLayer(lens.back, 0, null, null); // 平时只虚远景；大招里连脚下的地也一起虚
        g.save();
        zoomTo(g, z, mid, oy);
        scene.look(land, w, h, z, mid, oy);
        float tx = hero.x * side, tv = hero.vx * side;
        scene.ground(g, land, world, tx, hero.y, tv, depth);
        if ((veiled || below) && ult >= 0) {
            g.save();
            zoomTo(g, 1 / z, mid, oy); // 黑日按画面坐标画，先把世界的缩放抵消掉
            eclipse.orb(g, ult, scene.sunX, scene.sunY, scene.sunSize);
            g.restore();
        }
        g.save();
        mirror(g);
        arts.lotus(g, view, combat, w, h);
        foes.draw(g, view, combat, hero, w, Math.max(dark, 0.45f * scene.gloom));
        if (!held && boss.present()) {
            g.save();
            mirror(g); // 它按真实坐标画，把镜像抵消掉
            crystal.draw(g, land, boss, false);
            g.restore();
        }
        if (!held && spell < 0 && shade.present()) {
            g.save();
            mirror(g);
            phantom.omens(g, land, shade);
            phantom.draw(g, land, shade);
            g.restore();
        }
        shadow(g);
        fx.behind(g, view, body);
        blades.draw(g, view, false);
        fx.spear(g, view, hero.rig, hero.vx, hero.vy, spear);
        if (halted) skills(g);
        if (frozen) body.draw(g, view, hero.rig); // 人也冻在里头
        g.restore();
        if (halted) scene.front(g, land, world, tx, hero.y, tv);
        g.restore();
        if (soft && deep) g.closeLayer(lens.back, 0, null, null);
        float chest = hero.y + 88 * U;
        if (halted) {
            scene.motes(g, land, w, h);
            float palmX = real(ox + (view.sx(tapX, 0) - ox) * z), palmY = oy + (view.sy(tapY, 0) - oy) * z;
            float riftX = real(ox + (view.sx(hero.x + 30, 0) - ox) * z), riftY = oy + (view.sy(chest, 0) - oy) * z;
            if (spell >= 0) {
                palmX = ox0(land.sx(shade.orbX, 0), mid, z);
                palmY = oy + (land.sy(shade.orbY, 0) - oy) * z;
            }
            g.closeLayer(0, Shaders.HALT, eclipse.lens(spell >= 0 ? spell : ult, side, palmX, palmY, riftX, riftY, z, time), as.noise);
            eclipse.shards(g, ult, false);
        }
        if ((held || spell >= 0) && shade.present()) {
            g.save();
            zoomTo(g, z, mid, oy);
            phantom.omens(g, land, shade);
            phantom.draw(g, land, shade);
            if (spell >= 0) phantom.strikes(g, land, shade);
            g.restore();
        }
        if (held && boss.present()) {
            g.save();
            zoomTo(g, z, mid, oy);
            crystal.draw(g, land, boss, true);
            g.restore();
        }
        g.save();
        zoomTo(g, z, mid, oy);
        if (!halted) crystal.omens(g, land, boss);
        mirror(g);
        reflect(g);
        g.restore();
        soft = Lens.soft(lens.body);
        if (soft) g.openLayer(Math.min(Gfx.LAYER_PAD, lens.body * 3 + 8), true);
        g.save();
        zoomTo(g, z, mid, oy);
        mirror(g);
        body.groundWisp(g, view, hero.x, hero.y);
        if (!frozen) body.draw(g, view, hero.rig);
        if (wardShow > 0.02f) arts.ward(g, view.sx(M.lerp(hero.rig.x(Rig.PELVIS), hero.rig.x(Rig.NECK), 0.35f) + 1, 0), view.sy(hero.y + 58, 0), time, hero.vigor / Hero.VIGOR, nick, wardX, wardY, wardAge, wardShow);
        g.restore();
        if (soft) g.closeLayer(lens.body, 0, null, null);
        float low = Math.max(Math.max(wardShow, winded), M.smooth(Hero.VIGOR - 0.5f, Hero.VIGOR - 6, hero.vigor));
        if (low > 0.02f && ult < 0) { // 体力条跟着人走
            g.save();
            zoomTo(g, z, mid, oy);
            arts.vigor(g, land.sx(tx, 0) + winded * 7 * M.sin(time * 70), land.sy(hero.y, 0) - 184, hero.vigor / Hero.VIGOR, hero.shattered, winded, time, low);
            g.restore();
        }
        if (ult >= 0) eclipse.seals(g, ult, view, hero.rig, side, w, z, ox, oy);
        if (halted) {
            eclipse.shards(g, ult, true);
        } else {
            g.save();
            zoomTo(g, z, mid, oy);
            g.save();
            mirror(g);
            skills(g);
            g.restore();
            crystal.strikes(g, land, boss);
            phantom.strikes(g, land, shade);
            scene.front(g, land, world, tx, hero.y, tv);
            crystal.blaze(g, land, boss, w, h);
            g.restore();
            g.save();
            mirror(g);
            fx.screen(g, view, w, h);
            g.restore();
            scene.motes(g, land, w, h);
        }
        g.restore();
        if (bent) {
            g.closeLayer(0, Shaders.LENS, lens.params(side, real(ox + (view.sx(focusX, 0) - ox) * z), oy + (view.sy(focusY, 0) - oy) * z,
                    real(ox + (view.sx(lens.waveX() * side, 0) - ox) * z), oy + (view.sy(lens.waveY(), 0) - oy) * z, z), null);
        }
        scene.poolX = ox0(land.sx(shade.poolX, 0), mid, z);
        scene.poolY = oy + (land.sy(shade.poolY, 0) - oy) * z;
        scene.poolR = Math.max(1, shade.poolR * z);
        scene.poolDark = shade.dark;
        scene.film(g, w, h, dark, mid, oy + (view.sy(chest, 0) - oy) * z);
        if (shade.dark > 0.05f) {
            g.save();
            zoomTo(g, z, mid, oy);
            phantom.lurk(g, land, shade, world);
            g.restore();
        }
        eclipse.title(g, ult, w, h, safeLeft);
        abyss.draw(g, w, h, real(ox + (view.sx(boss.eyeX() * side, 0) - ox) * z), oy + (view.sy(boss.eyeY(), 0) - oy) * z, z);
        if (mapOpen) atlas.draw(g, world, w, h, tx, hero.y, side, boss.beaten);
        else hud(g);
    }

    /** 世界层里的横坐标，缩放之后落在画面哪里 */
    private static float ox0(float x, float mid, float z) {
        return mid + (x - mid) * z;
    }

    /** 主角眼里的横坐标换成真实画面上的 */
    private float real(float x) {
        return world.side > 0 ? x : width - x;
    }

    /** 之后画的都按主角的左右来 */
    private void mirror(Gfx g) {
        if (world.side < 0) g.affine(-1, 0, 0, 1, width, 0);
    }

    /** 水上的倒影：倒着画一遍披风和身子，淡淡的，被水纹切碎 */
    private void reflect(Gfx g) {
        World.Mass m = world.under(hero.x, hero.y + 8);
        if (m == null || m.kind != World.WATER || hero.y - m.top[0] > 420) return;
        float line = view.sy(m.top[0], 0) + 3, far = hero.y - m.top[0], k = 0.42f * (1 - far / 440);
        g.save();
        g.affine(1, 0, 0, -0.86f, 0, line * 1.86f);
        body.mirage(g, view, hero.rig, k);
        g.restore();
        fx.cuts(g, view, hero.x, line, k);
    }

    /** 压在人身前的招式物 */
    private void skills(Gfx g) {
        blades.draw(g, view, true);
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
        float sx = w * M.lerp(0.70f, 0.46f, dawn), sy = M.clamp(196 + view.camY * 0.03f, 130, 280) - 54 * dawn, size = 1 + 0.12f * dawn;
        if (boss.sun > 0.001f) { // 日头滑到「晦」的头上，缩进那只黑眼睛里
            float e = boss.sun, ax = ox + z * (land.sx(boss.eyeX(), 0) - ox), ay = oy + z * (land.sy(boss.eyeY(), 0) - oy);
            sx = M.lerp(sx, ax, e);
            sy = M.lerp(sy, ay, e) - 60 * M.sin(e * M.PI);
            size = M.lerp(size, 0.36f * z, M.smooth(0, 0.92f, e));
            if (boss.fighting() && (boss.state != Boss.WAKE || boss.reveal > 0)) size = 0.02f;
        }
        scene.sunX = M.lerp(sx, ox + 16, k);
        scene.sunY = M.lerp(sy, bodyY, k);
        scene.sunSize = M.lerp(size, 1.55f, k);
        // 日头还在「晦」眼里：颜色漫回来时黑轮就地收拢，别露出一轮红日来
        if (boss.fighting() && combat.ultAge > Eclipse.FLOW) scene.sunSize *= Math.max(0.012f, M.smooth(Eclipse.FLOW + 0.42f, Eclipse.FLOW + 0.02f, combat.ultAge));
    }

    private void shadow(Gfx g) {
        float ground = world.groundBelow(hero.x, hero.y + 4);
        if (hero.y - ground > 900) return;
        float k = 1 - M.clamp((hero.y - ground) / 260, 0, 0.8f);
        g.save();
        g.translate(view.sx(hero.x, 0), view.sy(ground, 0) + 2);
        g.affine(1, 0, 0, 0.14f, 0, 0);
        g.glow(-6, 0, 70 * k, M.alpha(0xB0100A18, k), false);
        g.restore();
    }

    private void hud(Gfx g) {
        float left = safeLeft + 40;
        float dark = Eclipse.showing(combat.ultAge) || boss.state == Boss.WAKE && !boss.met && boss.age > 0.25f || boss.state == Boss.FALL && boss.age < 5.2f ? 1 : 0; // 演出时界面全部收起
        if (boss.state == Boss.SPENT || abyss.phase == Abyss.SINK || abyss.phase == Abyss.BREAK || abyss.phase == Abyss.OPEN && abyss.age < 2.0f || shade.state == Shade.FALL
                || shade.state == Shade.ARRIVE && !shade.met) dark = 1;
        if (boss.state == Boss.WAKE && !boss.met) title(g, Boss.NAME, Boss.LINE, boss.age - 3.75f, boss.x);
        if (shade.state == Shade.ARRIVE && !shade.met) title(g, Shade.NAME, Shade.LINE, shade.age - 2.2f, shade.x);
        if (abyss.phase == Abyss.OPEN) { // 眼睛睁开，题上这片领域的名字
            float t = abyss.age, a = M.smooth(0.95f, 1.35f, t) * M.smooth(2.7f, 2.1f, t), cx = width / 2;
            if (a > 0.01f) {
                for (int i = 0; i < 2; i++) g.text(i == 0 ? "无" : "昼", cx + (i - 0.5f) * (96 + 26 * M.smooth(0.9f, 2.7f, t)), 566, 62, M.alpha(0xFFFFE9E2, a), Gfx.CENTER);
                g.line(cx - 190 * a, 592, cx + 190 * a, 592, 1.6f, M.alpha(0xFFFF5A64, a));
                g.text("日头在这里，从没有升起过", cx, 628, 24, M.alpha(0xFFFFE9E2, a * 0.85f), Gfx.CENTER);
            }
        }
        if (dark < 0.5f) {
            toggle(g, toggleX(0), 46, Arts.SAND, slow);
            toggle(g, toggleX(1), 46, Arts.AUTO, auto);
            toggle(g, toggleX(2), 46, world.inside ? Arts.LEAVE : Arts.MAP, false);
            arts.soulFire(g, left + 8, 42, souls, SOULS, time);
        }
        if (moveAge < 1.2f && !shownName.isEmpty() && dark < 0.3f) {
            float a = M.smooth(1.2f, 0.8f, moveAge) * M.smooth(0, 0.08f, moveAge);
            float slide = (1 - M.smooth(0, 0.18f, moveAge)) * -30;
            int day = M.mix(0xFF1B1228, 0xFFF2ECF8, M.smooth(0.34f, 0.42f, Math.max(scene.gloom, world.inside ? 1 : boss.night)));
            g.text(shownName, left + slide, 112, 42, M.alpha(day, a), Gfx.LEFT);
            g.line(left + slide, 128, left + slide + 96 * M.smooth(0, 0.35f, moveAge), 126, 3, M.alpha(0xCC6E2BC8, a));
        }
        if (dark < 0.5f) {
            if (boss.fighting() || shade.fighting()) nemesis(g);
            else placard(g);
            arts.keysTick(time);
            for (int i = 0; i < ICON.length; i++) {
                float wait = 0, seconds = 0;
                int icon = ICON[i];
                if (i == 0) {
                    if (hero.near) icon = Arts.EDGE;
                } else if (i == 1) {
                    wait = hero.shattered ? 1 - hero.vigor / Hero.VIGOR : 0;
                } else if (i == 5) {
                    wait = 1 - combat.energy;
                } else {
                    wait = M.clamp(combat.cool[i - 2] / Combat.COOLDOWN[i - 2], 0, 1);
                    seconds = combat.cool[i - 2];
                    if (i == 2 && combat.hatOut()) {
                        icon = Arts.SWAP;
                        wait = combat.hatPhase == Combat.BACK ? 1 : 0;
                    }
                }
                arts.button(g, buttonX(i), BUTTON_Y[i], BUTTON_R[i], icon, wait, seconds, time, buttonPointer[i] >= 0);
            }
            arts.charge(g, buttonX(5), BUTTON_Y[5], BUTTON_R[5], combat.energy);
            if (hero.vigor < Hero.VIGOR - 0.5f) arts.charge(g, buttonX(1), BUTTON_Y[1], BUTTON_R[1], Math.min(0.99f, hero.vigor / Hero.VIGOR));
            if (!warded && !auto && !scripted && (rival().fighting() || combat.nearest(hero.x, hero.y) < 900)) { // 头一回遇敌，指一下格挡键
                float a = 0.65f + 0.35f * M.sin(time * 4);
                g.text("按住格挡 · 临身一瞬按下可弹开", buttonX(1) - 70, BUTTON_Y[1] + 44, 22, M.alpha(0xFFF6EEF8, a), Gfx.RIGHT);
            }
            if (stickFade > 0.02f) arts.stick(g, stickX, stickY, tipX, tipY, FULL, stickFade);
        }
        if (auto && dark < 0.3f) {
            float a = 0.55f + 0.3f * M.sin(time * 3);
            g.text("轻触接管", boss.fighting() || shade.present() ? safeLeft + 118 : width / 2, 696, 24, M.alpha(0xFFF2EEF6, a), Gfx.CENTER);
        } else if (hintAge < 9 && dark < 0.3f && !scripted && !boss.fighting() && !shade.present()) {
            float a = M.smooth(9, 7.5f, hintAge);
            g.text("左手拖动走动", safeLeft + 40, 696, 22, M.alpha(0xFFF2EEF6, a * 0.9f), Gfx.LEFT);
            arts.compass(g, width * 0.50f, 568, a, time);
        }
    }

    /** 走进一处地界：题上它的名字 */
    private void placard(Gfx g) {
        if (dawnAge < 5.4f) {
            float a = M.smooth(0.3f, 1.2f, dawnAge) * M.smooth(5.4f, 4.2f, dawnAge), cx = width / 2;
            g.text("日头又走了一步", cx, 168, 44, M.alpha(0xFF2A1218, a), Gfx.CENTER);
            float half = 190 * M.smooth(0.4f, 1.6f, dawnAge);
            g.line(cx - half, 190, cx + half, 190, 1.6f, M.alpha(0xFF2A1218, a * 0.7f));
            return;
        }
        if (region == null || regionAge > 4.2f) return;
        float a = M.smooth(0.1f, 0.7f, regionAge) * M.smooth(4.2f, 3.2f, regionAge), cx = width / 2, slide = 14 * (1 - M.smooth(0, 0.9f, regionAge));
        int day = M.mix(0xFF1B1228, 0xFFF2ECF8, M.smooth(0.34f, 0.42f, Math.max(scene.gloom, world.inside ? 1 : boss.night))), n = region.name.length();
        int paper = M.mix(0xFFF1EDE6, 0xFF0C0814, M.smooth(0.34f, 0.42f, Math.max(scene.gloom, world.inside ? 1 : boss.night)));
        for (int i = 0; i < 3; i++) { // 垫一片淡淡的雾，压在山石上也认得清
            g.save();
            g.translate(cx + (i - 1) * 120, 152);
            g.affine(1, 0, 0, 0.42f, 0, 0);
            g.glow(0, 0, 230, M.alpha(paper, 0.46f * a), false);
            g.restore();
        }
        String[] chars = region.chars;
        if (chars == null) {
            chars = new String[n];
            for (int i = 0; i < n; i++) chars[i] = region.name.substring(i, i + 1);
            region.chars = chars;
        }
        for (int i = 0; i < n; i++) g.text(chars[i], cx + (i - (n - 1) / 2f) * 74, 150 + slide, 56, M.alpha(day, a), Gfx.CENTER);
        float half = 170 * M.smooth(0.2f, 1.0f, regionAge);
        g.line(cx - half, 172, cx + half, 172, 1.6f, M.alpha(day, a * 0.7f));
        g.text(region.line, cx, 204, 23, M.alpha(day, a * 0.8f), Gfx.CENTER);
    }

    /** BOSS 的名号、血痕、架势、正要出的招 */
    private void nemesis(Gfx g) {
        Nemesis n = rival();
        boolean entering = shade.present() ? shade.state == Shade.ARRIVE : boss.state == Boss.WAKE;
        float[] gates = n.gates();
        float cx = width * 0.42f, half = Math.min(300, width * 0.19f), show = entering ? M.smooth(0, 1.2f, n.age - 0.8f) : 1, full = gates[0];
        if (show > 0.01f) {
            float y = 676, now = M.clamp(n.hp / full, 0, 1), was = M.clamp(n.shown / full, 0, 1);
            g.text(n.title(), cx - half - 34, y + 13, 32, M.alpha(0xFFF4E4E6, show), Gfx.CENTER);
            g.line(cx - half, y, cx + half, y, 9, M.alpha(0xC0381018, show));
            g.line(cx - half, y, cx - half + 2 * half * was * show, y, 5, M.alpha(0xD0F0C8C0, show * (was > 0.002f ? 1 : 0)));
            if (now > 0.002f) g.line(cx - half, y, cx - half + 2 * half * now * show, y, 5, M.alpha(0xFFC41C34, show));
            for (int i = 1; i < gates.length - 1; i++) { // 裂口：打到这里它会崩开一层
                float x = cx - half + 2 * half * gates[i] / full;
                g.line(x - 3, y - 8, x + 3, y + 8, 2.4f, M.alpha(n.stage >= i ? 0x80F0C8C0 : 0xFFF6E6E4, show));
            }
            // 架势：从正中往两边涨，撑满就失势
            float w = 0.62f * half, q = Math.max(n.poise, n.broken), hot = M.smooth(0.55f, 1, q);
            int c = n.broken > 0.02f ? M.mix(0xFFFFB070, 0xFFFFFFFF, n.broken) : M.mix(0xFFB08A6A, 0xFFFFB45A, hot);
            g.line(cx - w, y + 15, cx + w, y + 15, 5, M.alpha(0x90201014, show));
            if (q > 0.01f) g.line(cx - w * q, y + 15, cx + w * q, y + 15, 3.4f + 2.6f * n.broken, M.alpha(c, show * (hot > 0.7f ? 0.75f + 0.25f * M.sin(time * 20) : 1)));
            if (n.bare()) g.text(n.broken > 0.02f || n.t < 0.2f ? "失势" : "破绽", cx + half + 46, y + 10, 26, M.alpha(0xFFFFE0D0, 0.7f + 0.3f * M.sin(time * 16)), Gfx.CENTER);
        }
        if (entering || !n.open()) return;
        if (n.moveAge < 1.7f) {
            float a = M.smooth(0, 0.12f, n.moveAge) * M.smooth(1.7f, 1.2f, n.moveAge);
            g.text(n.moves()[n.move], cx, 650, 34, M.alpha(0xFFFF6A78, a), Gfx.CENTER);
        }
        String hint = n.hints()[n.move];
        if (n.moveAge < 2.4f && !hint.isEmpty()) {
            float a = M.smooth(0.1f, 0.4f, n.moveAge) * M.smooth(2.4f, 1.9f, n.moveAge) * (0.75f + 0.25f * M.sin(time * 14));
            g.text(hint, width / 2, 132, 36, M.alpha(0xFFF6E8E8, a), Gfx.CENTER);
        }
    }

    /** 登场那一下的题名，写在空着的那一边 */
    private void title(Gfx g, String name, String line, float t, float x) {
        float a = M.smooth(0, 0.35f, t) * M.smooth(1.65f, 1.2f, t), rise = 20 * (1 - M.smooth(0, 0.8f, t));
        if (a < 0.01f) return;
        boolean ahead = x > hero.x * world.side;
        float px = width * (world.inside ? ahead ? 0.86f : 0.14f : ahead ? 0.22f : 0.78f), w = 160 * M.smooth(0.05f, 0.7f, t); // 领域里人站得靠中间，题到它身后去
        g.text(name, px + 4, 262 + rise, 168, M.alpha(0xC0140408, a), Gfx.CENTER);
        g.text(name, px, 256 + rise, 168, M.alpha(0xFFE0354C, a), Gfx.CENTER);
        g.line(px - w, 300, px + w, 300, 1.8f, M.alpha(0xFFF4E4E6, a * 0.8f));
        g.text(line, px, 342, 27, M.alpha(0xFFF4E4E6, a), Gfx.CENTER);
    }

    private void toggle(Gfx g, float x, float y, int icon, boolean on) {
        g.circle(x, y, 28, on ? 0xE02E1A4C : 0x59231636);
        arts.icon(g, icon, x, y, 28, on ? 1 : 0.75f, 0);
    }

    // ---------------------------------------------------------------- 测试与预览用

    public float heroX() {
        return hero.x * world.side;
    }

    public float heroY() {
        return hero.y;
    }

    /** 人此刻在画面上的横坐标 */
    float screenX() {
        camera.place(view, hero.x, anchor(), time);
        return real(view.sx(hero.x, 0) - view.shakeX);
    }

    float[] capeX() {
        float[] out = new float[Mantle.N * Mantle.ROWS];
        for (int i = 0; i < out.length; i++) out[i] = body.robe.v.p[i * 3];
        return out;
    }

    public int heroState() {
        return hero.state;
    }

    /** 直接和「晦」打到某一段；move 是它要出的下一招，负数为由它自己挑 */
    public void duel(int stage, int move) {
        boss.skip(world, Math.max(0, Math.min(2, stage)), move);
        if (move < 0) combat.energy = 0; // 先看看平常怎么打
    }

    /** 直接进领域（测试与预览用） */
    public void fall(int stage, int move) {
        boss.husked = true;
        boss.state = Boss.HOLLOW;
        cross(true, World.ABYSS - 900, 40);
        abyss.go(Abyss.IN);
        if (move == 10) { // 从睁眼、它降下来开始看
            abyss.go(Abyss.OPEN);
            return;
        }
        shade.skip(Math.max(0, Math.min(1, stage)), move);
        if (move < 0) combat.energy = 0;
    }

    /** 从地图上某处开始（真实坐标），落在脚下最近的地面上 */
    public void start(float x, float y) {
        float g = world.groundBelow(x * world.side, y + 60);
        place(x, g > World.NONE + 1 ? g : world.groundBelow(x * world.side, 1e6f));
    }

    public float distance() {
        return distance;
    }

    public void press(int action) {
        if (action == 16) warding = true;
        act(action);
    }
}
