package io.github.capsopasme.decay.game;

/**
 * 场地固定的一对一：不再往右跑，左右随便走。主角的身法、招式、手势、镜头、时间的快慢、挨打和格挡的结算都在这儿，
 * 打法是《一念》那一套（{@link Hero} 的身法、{@link Combat} 的招、{@link Nemesis} 的架势）。
 * 每一场自己的场地、对手、演出、画面由子类给：{@link Duel} 是芥子，{@link Feud} 是血魔老祖。
 *
 * {@link Skim} 在 DUEL 这一页把更新、画面、手指全转给它；身子、斗篷、烟这些跟跑酷共用同一份，出去的时候跑酷自己会重置。
 */
abstract class Bout implements Hero.Events, Combat.Hooks {

    static final float STEP = Verlet.H;

    final Skim skim;
    final World world;
    final Hero hero;
    final Combat combat;
    final HeroBody body;
    final Fx fx;
    final Arts arts;
    final Blades blades;
    final Eclipse eclipse;
    final Lens lens;
    final Assets as;
    final Mesh mesh = new Mesh();
    final Motes motes = new Motes();
    final View view = new View(), land = new View();

    static final int SOULS = 5;
    float souls = SOULS;
    float guard, faint;
    /** 上一回真挨打到现在多久 */
    private float unhurt;

    final float sinceHurt() {
        return unhurt;
    }

    float worldTime, time;
    int rite;
    float width = 1600, safeLeft, safeRight;
    float acc, spread, hitStop, warp = 1, spear, slow, slowLeft;
    float ghostClock, waveClock;
    float footing, stood;
    float focusX, focusY;
    float quake = -1, quakeX, quakeY;
    float lamp, tapX, tapY;
    /** 蚀日时空裂痕锁定的敌方坐标（世界真实坐标） */
    float riftRealX, riftRealY;
    boolean riftLocked;
    static final float U = Rig.S / 0.84f;
    int moveName;
    String shownName = "";
    float moveAge = 9;
    static final float[] CALM = {0, 0.05f, 0.10f, 0.42f, 0.12f, 0.20f, 0.70f, 0.30f, 0.12f, 0.95f, 0.22f, 0.10f, 0.40f,
            0.10f, 0.12f, 0.15f, 0.25f, 0.08f, 0.03f, 0.45f, 0.16f, 0.4f, 0.6f, 0.2f};

    /** 机器人替着打（演示、自检） */
    boolean auto;
    // 左手的摇杆：按在哪儿哪儿就是中心
    int stick = -1;
    float stickX, stickY, tipX, tipY, stickFade;
    boolean stickDown;
    /** 想往哪边走（真实方向），-1..1 */
    float steer;
    /**
     * 右手的手势：点一下跳，按住御风，左右滑瞬影，往下滑是滑铲、坠星，往上滑也是跳。
     * 从空处、普攻键、格挡键上起手都行，不必抬指头，隔一小会儿可以接着滑。
     */
    static final class Finger {
        int id = -1, button = -1;
        float x0, y0, age, rest;
        /** 滑过了（抬手不再算点一下）；跳过了、正按着 */
        boolean swiped, leapt;
    }

    final Finger[] fingers = {new Finger(), new Finger(), new Finger(), new Finger()};
    /** 滑这么远就算数；歇这么久才认下一次 */
    static final float SWIPE = 38, AGAIN = 0.15f;

    // 右下角的键，绕着普攻键排成一弧：普攻 格挡 笠 噬 莲 蚀
    // 右下角的键，绕着普攻键排成一弧：普攻 格挡 笠 噬 莲 蚀
    static final int[] ICON = {Arts.KUNAI, Arts.WARD, Arts.HAT, Arts.GHOST, Arts.LOTUS, Arts.SUN};
    static final int[] ACTION = {5, 16, 6, 7, 8, 9};
    static final float[] BUTTON_X = {116, 296, 306, 202, 66, 70}, BUTTON_Y = {588, 634, 498, 408, 394, 262}, BUTTON_R = {74, 54, 46, 46, 46, 54};
    final int[] buttonPointer = {-1, -1, -1, -1, -1, -1};
    float repeat;
    /** 演示和脚本里替玩家按着格挡键 */
    boolean warding, warded;
    /** 挡住的地方（以罩心为原点）、到现在多久；借势那一下的白光；气罩显出来的程度 */
    float wardX, wardY, wardAge = 9, nick, wardShow;
    float lull, hush, winded;
    Strike passed;
    float passing;
    float phase;
    float hintAge;
    /** 头两回进来才教手势 */
    boolean hints;

    /** 这一场：打了多久、挨了几下、散过几回；演到哪儿 */
    float fought;
    int lost, fell;
    /** 0 登场 1 交手 2 转阶段 3 珠子破了 4 收场 5 结算 */
    int act;
    float cut;
    static final int ENTER = 0, FIGHT = 1, SHIFT = 2, BROKEN = 3, END = 4, RESULT = 5;
    boolean record;
    Bout(Skim skim, World world, long seed) {
        this.skim = skim;
        this.world = world;
        as = skim.as;
        body = skim.body;
        fx = skim.fx;
        arts = skim.arts;
        blades = skim.blades;
        eclipse = skim.eclipse();
        lens = skim.lens;
        hero = new Hero(world, this);
        combat = new Combat(seed, this);
    }

    // ---------------------------------------------------------------- 每一场自己的

    /** 对手；他在哪儿（真实坐标）；胸口离脚多高 */
    abstract Nemesis foe();

    abstract float foeX();

    abstract float foeY();

    float foeMid() {
        return 62;
    }

    /** 场地多宽；登场演多久 */
    abstract float wide();

    abstract float intro();

    /** 从头开打 */
    abstract void begin();

    /** 每一步：场地和对手走一步（drift 是天地的钟） */
    abstract void field(float dt, float drift);

    /** 每一帧：演到哪儿了 */
    abstract void play(float dt);

    /** 镜头想去哪儿 */
    abstract void frame(float dt);

    abstract void music();

    abstract void render(Gfx g);

    abstract void result(Gfx g, float w, float h);

    /** 结算页上点了一下 */
    abstract void choose(float x, float y);

    /** 机器人替着打 */
    abstract void drive(float dt);

    /** 看画面、自检用 */
    abstract void jumpTo(int n);

    abstract void summon(String what);

    /** 打在他身上迸什么 */
    abstract void chip(float x, float y, int weight, boolean tough, float away);

    /** 场上能打的东西（他以外的）被扫到没有 */
    boolean swept(float x0, float x1, float y0, float y1, boolean hard) {
        return false;
    }

    /** 离他以外够得着的东西还有多远：贴着这些也出近身刀 */
    float spare() {
        return 1e6f;
    }

    /** 人整个动不了（场地在折） */
    boolean frozen() {
        return false;
    }

    /** 坐在会荡的东西上 */
    boolean riding() {
        return false;
    }

    void before(float dt) {
    }

    void after(float dt) {
    }

    void wander(float dt, boolean riding) {
    }

    /** 重重落下 */
    void pound(boolean hard) {
    }

    /** 飞着的暗器碰上了会拐弯的东西 */
    void bend(Combat.Blade b, float x, float step) {
    }

    /** 除了他，还有什么可以锁 */
    boolean also(float maxDx, float maxDy, float maxDist) {
        return false;
    }

    /** 大招的裂隙另有去处 */
    boolean rift() {
        return false;
    }

    String tag(Strike s) {
        return "";
    }

    int lifeColor() {
        return 0xFFE8A24A;
    }

    String opening() {
        return "破绽";
    }

    float hintStay() {
        return 2.8f;
    }

    void pips(Gfx g) {
    }

    String howto() {
        return "左手拖动走动，往下拖下蹲";
    }

    /** 人摆到 (x,y)，一切从头 */
    void reset(float x, float y) {
        fading = -1;
        dark = 0;
        if (world.side < 0) about();
        hero.rebirth(x, y);
        hero.grounded = false;
        body.reset(hero.rig);
        body.gone = 0;
        body.soul.melt = 0;
        body.hatAway = false;
        combat.clear();
        combat.energy = 0.5f;
        fx.clear();
        blades.clear();
        motes.clear();
        lens.clear();
        cancel();
        souls = SOULS;
        fought = 0;
        lost = fell = 0;
        guard = faint = 0;
        unhurt = 9;
        act = ENTER;
        cut = 0;
        record = false;
        footing = stood = 0;
        camX = x + 550;
        camY = 0;
        zoom = 0.86f;
        zoomV = camXV = camYV = 0;
        pickX = hero.x;
        focusX = hero.x;
        focusY = hero.y;
        moveAge = 9;
        slowLeft = hitStop = 0;
        warp = 1;
        hintAge = 0;
        warms = 0;
    }


    void resize(float w, float left, float right) {
        width = w;
        safeLeft = left;
        safeRight = right;
    }

    // ---------------------------------------------------------------- 给对手用的

    void shake(float a) {
        trauma = Math.max(trauma, a);
        if (a > 0.45f) skim.haptic(a > 0.7f ? 3 : 2);
    }

    void hitStop(float s) {
        hitStop = Math.max(hitStop, s);
    }

    void cue(int id, int a) {
        skim.tune.play(id, a);
    }

    /** 离得远的就轻一点：太远的不响 */
    void cueAt(int id, int a, float x) {
        if (Math.abs(x - hero.x * world.side) < 1300) skim.tune.play(id, a);
    }

    String said = "";
    float saidAge = 9;

    void say(String s) {
        said = s;
        saidAge = 0;
    }

    /** 将要（或正在）危险的一块地方：左右、上下、还有多久。机器人照着它躲 */
    final float[] warns = new float[5 * 48];
    int warned;

    void warn(float x0, float x1, float y0, float y1, float in) {
        if (warned >= 48) return;
        int o = warned++ * 5;
        warns[o] = x0;
        warns[o + 1] = x1;
        warns[o + 2] = y0;
        warns[o + 3] = y1;
        warns[o + 4] = in;
    }

    /** 脚下的东西带着人走 */
    void carry(float dx) {
        hero.x += dx * world.side;
    }

    /** 把人弹上去 */
    void fling(float up) {
        hero.bounce();
        hero.vy = up;
        fx.kickOff(hero.x, hero.y + 6);
        surge(0.9f, 0, -700);
        cue(Cue.SPRING, 1);
        skim.haptic(2);
    }

    /** 人忽然到了别处（真实坐标）：门、井、弹珠门 */
    void leap(float x, float y) {
        float nx = x * world.side, dx = nx - hero.x, dy = y - hero.y;
        hero.x = nx;
        hero.y = y;
        body.shift(dx, dy);
        fx.clear();
        focusX = nx;
        focusY = y;
        stood = footing = Math.max(y, 0);
        fx.gather(nx, y + 66);
        fx.pop(nx, y + 70, 120);
        lens.split(8);
        lens.rush(0.07f);
        shine(1.2f, 0, -0.5f);
        warped = 0.45f;
        skim.haptic(2);
    }

    float warped;

    void shifting() {
        act = SHIFT;
        cut = 0;
        combat.clear();
        body.hatAway = false;
        slow(0.25f, 0.5f);
        hitStop(0.12f);
        shake(0.9f);
        cue(Cue.PHASE, 0);
        cancel();
    }

    /** 最后一下打实了 */
    void finish() {
        if (act == END) return;
        act = END;
        cut = 0;
        slow(0.16f, 0.9f);
        lens.still(0.10f);
        lens.split(16);
        shake(1);
        cue(Cue.SLAIN, 0);
        cancel();
        skim.haptic(3);
    }

    // ---------------------------------------------------------------- 输入（逻辑坐标，高 720）

    float buttonX(int i) {
        return width - safeRight - 26 - BUTTON_X[i];
    }

    void down(int pointer, float x, float y) {
        if (act == RESULT) {
            if (cut > 0.8f) choose(x, y);
            return;
        }
        if (act == ENTER) { // 点一下跳过登场
            if (cut > 0.6f && cut < intro() - 0.7f) cut = intro() - 0.7f;
            return;
        }
        if (y < 110 && Math.abs(x - skim.pauseX()) < 60) {
            skim.paused = true;
            cancel();
            return;
        }
        if (act == SHIFT || act == END) return;
        auto = false;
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

    static final float FULL = 84;

    void move(int pointer, float x, float y) {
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
    void dodge(int to) {
        if (still()) return;
        boolean ahead = to * world.side > 0;
        if (!ahead && (steer * to > 0.1f || !faced()) && hero.turnable()) {
            about();
            ahead = true;
        }
        hero.dash(ahead ? 1 : -1);
    }

    /** 正对着一个敌人 */
    boolean faced() {
        return foeX() * world.side > hero.x;
    }

    void up(int pointer) {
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
    void cancel() {
        java.util.Arrays.fill(buttonPointer, -1);
        for (Finger f : fingers) f.id = -1;
        stick = -1;
        steer = 0;
        hero.holding = false;
        warding = false;
    }
    // ================================================================ 更新

    /** 测试用：打不死 */
    boolean god;
    /** 上一下是挨了什么 */
    String lastHurt = "";
    float hitRest;

    /** 演出里、院子对折的时候，人动不了 */
    boolean still() {
        return act == ENTER || act == SHIFT || act == END || act == RESULT || frozen() || fading >= 0;
    }

    void slow(float rate, float seconds) {
        slow = rate;
        slowLeft = Math.max(slowLeft, seconds);
    }

    void update(float dt) {
        dt = Math.min(dt, 1 / 30f);
        stickFade = M.approach(stickFade, stick >= 0 ? 1 : 0, 12, dt);
        boolean hold = false;
        for (Finger f : fingers) {
            if (f.id < 0) continue;
            f.age += dt;
            f.rest -= dt;
            if (f.button < 0 && !f.swiped && !f.leapt && f.age > 0.075f) { // 按住不动：稍等一下确认不是滑动，就起跳，再按着就是御风
                f.leapt = true;
                if (!still()) hero.jump();
            }
            if (f.leapt && f.age > 0.2f) hold = true;
        }
        if (buttonPointer[0] >= 0 && (repeat -= dt) < 0) { // 按住普攻：自己一段段打下去
            repeat = 0.10f;
            if (hero.state != Hero.DASH && hero.state != Hero.SLIDE) act(5);
        }
        if (!auto) hero.holding = hold;
        if (!still()) hero.guard(warding || buttonPointer[1] >= 0);
        float scale = 1;
        if (slowLeft > 0) {
            slowLeft -= dt;
            scale = slow;
        }
        warp = M.approach(warp, pace() * scale, scale < warp ? 40 : 14, dt);
        scale = warp;
        if (hitStop > 0) {
            hitStop -= dt;
            scale *= 0.10f;
        }
        acc += dt * scale;
        int most = 6;
        while (acc >= STEP && most-- > 0) {
            acc -= STEP;
            tick(STEP);
        }
        if (acc > STEP) acc = 0;
        play(dt);
        fade(dt);
        lens.update(dt);
        direct(dt);
        camera(dt);
        moveAge += dt;
        saidAge += dt;
        hitRest -= dt;
        if (act == FIGHT) {
            hintAge += dt;
            fought += dt;
        }
        after(dt);
        view.time = worldTime;
        view.clock = time;
        music();
    }

    void tick(float dt) {
        time += dt;
        float ult = combat.ultAge, flow = Eclipse.flow(ult), drift = dt * flow; // 天地的钟
        worldTime += drift * (1 - 0.7f * hush);
        guard -= dt;
        unhurt += dt;
        passing -= dt;
        warped -= dt;
        faint = M.approach(faint, 0, 5, dt);
        if (ult >= 0) {
            rites(ult);
            eclipse.rootX = hero.x;
            eclipse.rootY = hero.y;
            eclipse.trace(hero.rig, hero.x, hero.y, ult);
            if (ult < Eclipse.STOP + 0.06f) {
                tapX = hero.rig.x(Rig.HAND_N) - hero.rig.oblX * hero.rig.z(Rig.HAND_N);
                tapY = hero.rig.y(Rig.HAND_N) - Rig.OBL_Y * hero.rig.z(Rig.HAND_N);
            }
            if (ult < Eclipse.DRAW) pickRiftTarget();
        }
        before(dt);
        boolean bound = still();
        if (auto && !bound) drive(dt);
        if (bound) steer = act == ENTER && cut < 1.5f ? 0.4f : 0;
        float go = steer * world.side;
        if (go < -0.1f && hero.turnable()) {
            about();
            go = -go;
        }
        if (bound && act != ENTER && !frozen() && hero.grounded && hero.turnable() && (foeX() - hero.x * world.side) * world.side < -60) about(); // 看着他
        boolean riding = riding(); // 坐在秋千上：左右是使劲荡，不是走
        hero.want = riding ? 0 : Math.max(0, go);
        float reach = Math.min(combat.close(hero.x, hero.y), spare());
        hero.near = reach < (hero.state == Hero.MELEE ? 270 : 205);
        hero.lunge = hero.near && hero.grounded ? M.clamp((reach - 62) / 0.09f, 0, 1500) : 0;
        lull -= dt;
        hush = M.approach(hush, lull > 0 ? 1 : 0, lull > 0 ? 40 : 7, dt);
        combat.tempo = 1 - 0.80f * hush;
        winded = M.approach(winded, 0, 5, dt);
        hero.catching = combat.hatPhase == Combat.BACK && combat.hatX - hero.x < 260 ? 1 : 0;
        boolean frozen = frozen();
        if (!frozen) {
            hero.step(dt, time);
            wander(dt, riding);
        }
        int state = hero.state;
        boolean gliding = state == Hero.GLIDE, flipping = state == Hero.FLIP, ulting = state == Hero.ECLIPSE, vaulting = state == Hero.VAULT;
        spread = M.approach(spread, gliding || flipping || ulting ? 1 : 0, ulting ? 3 : 7, dt);
        spear = M.approach(spear, state == Hero.DIVE ? 1 : 0, state == Hero.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, gliding || ulting && hero.t > Eclipse.STOP + 0.3f && hero.t < Eclipse.DRAW ? 1 : 0, 5, dt);
        float u = flipping ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() && hero.vx > 380 ? 1 : 0, 9, dt);
        rouse(dt, state);
        body.floor = world.groundBelow(hero.x, hero.y + 6);
        body.step(hero.rig, hero.vx, hero.grounded ? 0 : hero.vy, spread, time, true);
        fx.track(hero.rig, flipping && hero.t > 0.06f && hero.t < 0.40f ? 0.7f : vaulting ? 0.5f : state == Hero.LAND && hero.t < 0.05f ? 0.6f : 0, dt);
        fx.step(drift);
        world.step(drift, hero.feet, hero.x, hero.state == Hero.IDLE ? 1500 : 2100);
        field(dt, drift);
        combat.face(foe(), world.side);
        float ex = combat.energy;
        combat.step(dt, flow, world, hero);
        if (combat.ultAge < 0) combat.energy = Math.min(combat.energy, Math.max(ex, ex + dt * 0.022f)); // 攒得慢些，大招留给关键的时候
        sweeps();
        body.hatAway = combat.hatOut();
        body.hugging = state == Hero.GUARD;
        wardAge += dt;
        nick = M.approach(nick, 0, 5.5f, dt);
        wardShow = M.approach(wardShow, state == Hero.GUARD ? 1 : 0, state == Hero.GUARD ? 26 : 14, dt);
        float dt0 = hero.t;
        phase = state != Hero.DASH ? M.approach(phase, 0, 16, dt) : dt0 < Hero.DASH_IN ? 0.55f + 0.45f * dt0 / Hero.DASH_IN : dt0 < Hero.DASH_OUT ? 1 : M.smooth(Hero.DASH_OUT + 0.085f, Hero.DASH_OUT, dt0);
        body.soul.melt = Math.max(0.34f * faint, phase);
        body.gone = Math.max(Math.max(M.smooth(0.62f, 1, phase), M.clamp(warped / 0.45f - 0.35f, 0, 1)), M.smooth(0.1f, 0.6f, fading));
        blades.step(dt);
        if (quake >= 0 && (quake -= dt) < 0) quake();
        ghosting(dt, state);
        wake(dt, state);
        motes.step(drift);
        int name = state == Hero.CUT ? 100 + hero.combo : state == Hero.MELEE ? 110 + hero.combo : state;
        if (name != moveName && (name >= 100 || state != Hero.RUN && !Hero.NAMES[state].isEmpty())) {
            moveName = name;
            shownName = state == Hero.CUT ? Hero.CUT_NAMES[hero.combo] : state == Hero.MELEE ? Hero.MELEE_NAMES[hero.combo] : Hero.NAMES[state];
            moveAge = 0;
        }
        if (state == Hero.RUN || state == Hero.SOFT) moveName = 0;
        if (hero.grounded) footing = stood = hero.y;
        else {
            float ground = world.groundBelow(hero.x, hero.y + 2);
            footing = hero.y > stood ? Math.max(stood, hero.y - 420) : Math.max(ground, hero.y - 300);
        }
    }

    /** 飞出去的暗器、斗笠、鬼面、莲：碰着场上的东西 */
    void sweeps() {
        int s = world.side;
        for (Combat.Blade b : combat.blades) {
            if (b.phase != Combat.Blade.FLY) continue;
            float x = b.x * s, step = b.vx * STEP * s;
            if (swept(Math.min(x, x - step), Math.max(x, x - step), b.y - 8, b.y + 8, false)) {
                b.phase = Combat.Blade.NONE;
                fx.pop(b.x, b.y, 40);
                continue;
            }
            bend(b, x, step);
        }
        if (combat.hatPhase != Combat.HOME) swept(combat.hatX * s - 90, combat.hatX * s + 90, combat.hatY - 70, combat.hatY + 70, combat.hatAge < STEP * 2 || combat.hatPhase != Combat.DWELL);
        if (combat.devourAge < Combat.DEVOUR_TIME) swept(combat.devourX * s - 110, combat.devourX * s + 110, combat.devourY - 110, combat.devourY + 110, true);
        if (combat.lotusAge < 0.3f) {
            float r = combat.lotusFront();
            swept(combat.lotusX * s - r, combat.lotusX * s + r, combat.lotusY - r, combat.lotusY + r, true);
        }
    }

        /** 出手的那几枚往他身上靠一点：他个子小，又总在高低上跳 */
    void aim(int n) {
        if (!foe().open()) return;
        float best = 0, dx = foeX() * world.side - hero.x;
        if (dx < 30 || dx > 1500) return;
        for (Combat.Blade b : combat.blades) {
            if (b.phase == Combat.Blade.NONE || b.phase >= Combat.Blade.STUCK || b.age > STEP * 1.5f && n < 6) continue;
            float want = foeY() + foeMid() - b.y;
            if (Math.abs(want) < 260) b.y += M.clamp(want, -150, 150) * (n == 9 ? 0.75f : 1);
            if (b.phase == Combat.Blade.HOVER) b.oy += M.clamp(want, -150, 150) * 0.6f;
        }
    }

    /** 魂火灭尽：回到这一段的开头，重新聚拢 */
    void rebirth() {
        fell++;
        float x = M.clamp(hero.x * world.side, 400, wide() - 400);
        foe().retry();
        hero.rebirth(x * world.side, 260);
        souls = SOULS;
        guard = 2.0f;
        footing = stood = 0;
        body.reset(hero.rig);
        combat.clear();
        lens.clear();
        quake = -1;
        body.hatAway = false;
        body.burst(hero.x, hero.y + 70, 40, 50, 80, 0.5f);
        fx.clear();
        fx.burst(hero.x, hero.y + 70, 16, 340, 22, 0.4f);
        cue(Cue.START, 0);
        say("再来");
        dark = 1;
    }

    float dark, fading = -1;

    /** 魂火灭了：先慢下来，人散成一缕烟，天黑一下，再从头聚拢 */
    void fade(float dt) {
        if (souls > 0 && fading < 0) return;
        if (act != FIGHT) { // 正好赶上转场：那就算他命大
            souls = Math.max(souls, 1);
            fading = -1;
            return;
        }
        if (fading < 0) {
            fading = 0;
            guard = 9;
            slow(0.22f, 0.55f);
            lens.split(16);
            cue(Cue.DEATH, 0);
            body.burst(hero.x, hero.y + 70, 40, 50, 110, 1.1f);
            fx.burst(hero.x, hero.y + 70, 16, 340, 26, 0.5f);
        }
        fading += dt;
        dark = M.smooth(0.45f, 1.0f, fading);
        if (fading > 1.15f) {
            fading = -1;
            rebirth();
        }
    }

    // ================================================================ 演出

    int beat;

    boolean at(float when, float dt) {
        return cut >= when && cut - dt < when;
    }

    // ================================================================ 镜头

    float camX, camY, zoom = 0.86f, camXV, camYV, zoomV, trauma, punch, kx, ky, kvx, kvy, pickX, roll;

    void punch(float a) {
        punch = Math.max(punch, a);
    }

    void rumble(float a) {
        trauma = Math.max(trauma, a);
    }

    void kick(float dx, float dy) {
        kvx += dx * 34 * world.side;
        kvy += dy * 34;
    }    /** 镜头想去哪儿：{@link #frame} 给 */
    float wantX, wantY, wantZ, rate;

    void camera(float dt) {
        float hx = hero.x * world.side, hy = hero.y;
        rate = 3.6f;
        frame(dt);
        if (Eclipse.showing(combat.ultAge)) {
            float a = combat.ultAge;
            wantZ = a < 1.6f ? M.lerp(1.0f, 1.62f, M.smooth(0, 1.5f, a)) : a < 2.7f ? 0.74f : a < 4.5f ? 0.86f : 0.8f;
            wantX = hx + (foeX() - hx) * M.clamp(a < 1.6f ? 0.05f : 0.35f, 0, 1);
            wantY = Math.max(0, hy - 150);
            rate = 5;
        }
        float half = width / 2 / wantZ, lo = half - 330, hi = wide() + 330 + 260 / wantZ - half;
        if (act != END && act != RESULT) wantX = lo > hi ? wide() / 2 : M.clamp(wantX, lo, hi);
        camXV += ((wantX - camX) * rate * rate - 2 * rate * camXV) * dt;
        camX += camXV * dt;
        camYV += ((wantY - camY) * 30 - 11 * camYV) * dt;
        camY += camYV * dt;
        zoomV += ((wantZ - zoom) * rate * rate * 0.8f - 1.8f * rate * zoomV) * dt;
        zoom = M.clamp(zoom + zoomV * dt, 0.45f, 1.9f);
        trauma = Math.max(0, trauma - 1.9f * dt);
        punch = M.approach(punch, 0, 7, dt);
        kvx += (-520 * kx - 26 * kvx) * dt;
        kvy += (-520 * ky - 26 * kvy) * dt;
        kx += kvx * dt;
        ky += kvy * dt;
    }

    /** 两个人都框进画面：foe 在 (kx0, ky0)，reach 是最远拉到多开。右下角一片是按键，尽量不落到那底下 */
    void both(float kx0, float ky0, float wideGap, float least, float most) {
        float hx = hero.x * world.side, hy = hero.y, dx = M.clamp(kx0 - hx, -1750, 1750), dy = M.clamp(ky0 - hy, -700, 800);
        wantZ = M.clamp(Math.min(width * 0.80f / (Math.abs(dx) + wideGap), 640 / (Math.abs(dy) + 380)), least, most);
        wantX = hx + dx * 0.46f;
    }

    void keep(float kx0, float top) {
        float hx = hero.x * world.side, hy = hero.y, tail = width / 2 - safeRight - 390, head = width / 2 - safeLeft - 130;
        wantX = Math.max(wantX, Math.max(hx, kx0) - tail / wantZ);
        wantX = Math.min(wantX, Math.min(hx, kx0) + head / wantZ);
        wantX = M.clamp(wantX, hx - tail / wantZ, hx + head / wantZ); // 人不出画
        wantY = Math.max(0, top - 520 / wantZ);
        if (hy < 0) wantY = Math.max(-260, hy);
        wantY = Math.min(wantY, Math.max(0, hy + 60));
    }

    /** 时间的快慢：该屏息的地方变稠，出手后立刻放开 */
    float pace() {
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
    void direct(float dt) {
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
        if (combat.lotusAge < 0.5f) lens.wave(combat.lotusX * world.side, combat.lotusY, combat.lotusFront(), 34 * (1 - combat.lotusAge / 0.55f));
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
    void shine(float amount, float x, float y) {
        lamp = Math.max(lamp, amount);
        body.soul.lampX = x;
        body.soul.lampY = y;
        body.soul.lampZ = 0.6f;
    }
    @Override
    public void about() {
        world.side = -world.side;
        hero.flip();
        body.flip(hero.rig);
        fx.flip();
        combat.flip();
        blades.flip();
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
        kick(8, -3);
        skim.haptic(2);
        shownName = "踏壁";
        moveAge = 0;
        moveName = Hero.JUMP;
    }


    void rouse(float dt, int state) {
        float want = CALM[state];
        body.stir = M.approach(body.stir, want, want > body.stir ? 14 : 2.4f, dt);
    }

    /** 出手的一瞬：大氅猛地抖开 */
    void surge(float amount, float gustX, float gustY) {
        body.stir = Math.max(body.stir, amount);
        body.robe.gust(gustX, gustY);
        body.lining.gust(gustX * 0.8f, gustY * 0.8f);
    }

    /** 残影只留给真正快的动作：瞬步、坠星 */
    void ghosting(float dt, int state) {
        ghostClock -= dt;
        if (ghostClock > 0 || state != Hero.DIVE) return;
        ghostClock = 0.034f;
        fx.ghost(body, hero.rig, 0xFFA078E8, 0.24f, 0.5f);
    }

    /** 动作进行中持续留下的痕迹 */
    void wake(float dt, int state) {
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

    boolean onWater() {
        return false;
    }

    void face() {
        float go = steer * world.side;
        if (!hero.turnable() && !(hero.acting() && go < 0 && !hero.locked())) return;
        if (go < -0.1f || Math.abs(go) < 0.1f && combat.nearest(hero.x, hero.y) > 900 && combat.behind(hero.x, hero.y) < 620) about();
    }

    void act(int a) {
        if (still()) return;
        if (a >= 5 && a <= 8 || a == 2) face();
        if (a == 9 && combat.energy >= 1 && foeX() * world.side < hero.x && hero.turnable()) about(); // 结印时要正对着他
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
                if (auto) warding = true;
                hero.guard(true);
                break;
            case 17:
                warding = false;
                break;
            case 18:
                hero.dash(-1);
                break;
            default:
                break;
        }
    }

    /** 换影：再按一次「笠」，人已站在斗笠之下，绞着的力道就地放尽 */
    void swap() {
        if (hero.locked() || combat.hatPhase == Combat.BACK || combat.hatPhase == Combat.OUT && combat.hatAge < 0.12f) return;
        float ox = hero.x, oy = hero.y, hx = combat.hatX, hy = combat.hatY;
        fx.ghost(body, hero.rig, 0xFFB090F0, 0.5f, 0.8f);
        fx.burst(ox, oy + 76, 14, 300, 18, 0.5f);
        hero.blink(hx, hy - 118 * U);
        body.shift(hero.x - ox, hero.y - oy);
        combat.burstHat();
        body.hatAway = false;
        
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
        shake(0.7f);
        skim.haptic(3);
        shownName = "换影";
        moveAge = 0;
        moveName = Hero.JUMP;
    }

    void quake() {
        hitStop = 0.09f;
        lens.still(0.05f);
        lens.wave(world.side * quakeX, quakeY + 20, 60, 46);
        lens.rush(0.09f);
        lens.split(9);
        shake(0.95f);
        punch(0.14f);
        kick(0, 16);
        fx.ring(quakeX, quakeY, 340);
        fx.ring(quakeX, quakeY, 190);
        fx.splash(quakeX, quakeY, 60, 760, 0.9f, 0.4f);
        for (int i = 0; i < 3; i++) fx.dust(quakeX, quakeY, 1, 0);
        body.burst(quakeX, quakeY + 34, 30, 150, 22, 0.3f);
        combat.slam(quakeX, quakeY);
        surge(1, 0, 1100);
        skim.haptic(3);
    }

    // ---------------------------------------------------------------- 事件

    @Override
    public void jumped() {
        cue(Cue.JUMP, 0);
        fx.dust(hero.x - 10, hero.y, 0.25f, -0.4f);
        fx.splash(hero.x, hero.y, 6, 240, 0.6f, 0.35f);
        fx.ring(hero.x, hero.y, 44);
        surge(0.45f, -120, -420);
        kick(0, -3);
    }

    @Override
    public void flipped() {
        cue(Cue.FLIP, 0);
        // 蹬空而起：脚下炸开一圈墨，人直冲上去
        surge(0.8f, -200, -700);
        fx.kickOff(hero.x, hero.y + 6);
        body.burst(hero.x, hero.y + 60, 18, 40, 40, 0.6f);
        kick(0, -7);
        skim.haptic(1);
    }

    @Override
    public void landed(float power) {
        if (power > 0.4f) cue(Cue.LAND, 0);
        if (power > 0.45f) pound(false);
        if (onWater() || world.under(hero.x, hero.y + 6) != null && world.under(hero.x, hero.y + 6).kind == World.WATER) {
            for (int i = 0; i < 3; i++) fx.ripple(hero.x, hero.y, 90 + 130 * i * power);
            fx.splash(hero.x, hero.y + 2, (int) (8 + 26 * power), 460, 1.3f, 0.1f);
        } else {
            fx.dust(hero.x, hero.y, 0.2f + 0.7f * power, -0.15f);
            fx.splash(hero.x, hero.y, (int) (4 + 12 * power), 300, 0.55f, 0.25f);
        }
        if (power > 0.55f) {
            fx.ring(hero.x, hero.y, 110 * power);
            skim.haptic(1);
        }
        shake(0.32f * power);
        kick(0, 7 * power);
    }

    @Override
    public void slammed() {
        cue(Cue.SLAM, 0);
        pound(true);
        // 足尖点地，先是一片寂静；震波随后才到
        quake = 0.075f;
        quakeX = hero.x + 8;
        quakeY = hero.y;
        hitStop = 0.03f;
        skim.haptic(1);
    }

    /** 瞬影起手：人站过的地方留下一道影子，慢慢碎成墨；人已经不在那儿了 */
    @Override
    public void dashed() {
        cue(Cue.WHOOSH, 0);
        fx.shed(body, hero.rig, 0xFFB49CF4);
        fx.blinkFrom(hero.x, hero.y + 66);
        fx.splash(hero.x, hero.y + 60, 8, 260, 1, 0.7f);
        surge(0.9f, -500 * hero.way, 60);
        lens.split(7);
        lens.still(0.018f);
        skim.haptic(1);
    }

    /** 一闪到了头：四散的墨收回来，斗篷被去势猛地往前一甩 */
    @Override
    public void arrived() {
        fx.blinkTo(hero.x, hero.y + 66);
        fx.gather(hero.x, hero.y + 66);
        body.burst(hero.x - 20 * hero.way, hero.y + 62, 16, 30, 60, 0.8f);
        surge(1, 1500 * hero.way, 120);
        if (hero.grounded) fx.dust(hero.x + 22 * hero.way, hero.y, 0.45f, 0.35f * hero.way);
        kick(7 * hero.way, 0);
        punch(0.035f);
        skim.haptic(2);
    }

    /** 体力不够 */
    @Override
    public void winded() {
        winded = 1;
        skim.haptic(1);
    }

    /** 虚蹈：来招擦着影子过去，那一瞬天地慢下来，只有他还走得动 */
    void brushed(float x, float y, Strike s) {
        lull = 0.62f;
        guard = Math.max(guard, lull + 0.12f); // 天地慢着的时候碰不到他，免得刚躲开又撞在停住的刃上
        combat.riposte = 1.1f;
        hero.vigor = Math.min(Hero.VIGOR, hero.vigor + 18);
        combat.energy = Math.min(1, combat.energy + 0.06f);
        if (foe().open()) foe().unsettle(0.10f);
        hitStop = Math.max(hitStop, 0.05f);
        lens.split(10);
        lens.rush(0.07f);
        lens.wave(world.side * hero.x, hero.y + 70, 40, 30);
        punch(0.07f);
        fx.pop(hero.x, hero.y + 72, 90);
        skim.haptic(2);
        shownName = "虚蹈";
        moveAge = 0;
        moveName = Hero.DASH;
    }

    @Override
    public void riposted(float x, float y) {
        cue(Cue.COUNTER, 0);
        shownName = "趁势";
        moveAge = 0;
        hitStop = Math.max(hitStop, 0.08f);
        lens.still(0.035f);
        lens.split(9);
        shake(0.6f);
        punch(0.06f);
        fx.pop(x, y, 140);
        fx.splash(x, y, 16, 680, 1, 0.8f);
        if (foe().open()) foe().unsettle(0.08f);
        skim.haptic(3);
    }

    /** 袖刃出刃 */
    @Override
    public void slashed(int combo) {
        blades.cut(combo, hero.x, hero.y, hero);
        int n = combat.slash(combo, hero.x, hero.y);
        cue(Cue.SLASH, combo);
        float x0 = hero.x - (combo == 3 ? 210 : 40), x1 = hero.x + (combo == 2 ? 300 : 215);
        if (swept(world.side > 0 ? x0 : -x1, world.side > 0 ? x1 : -x0, hero.y - 20, hero.y + 200, true)) n = Math.max(n, 1);
        if (n > 0) { // 打实了：攒回一点体力，越压上去打越撑得住
            hero.vigor = Math.min(Hero.VIGOR, hero.vigor + (hero.shattered ? 0 : combo == 3 ? 10 : 5));
            if (foe().open()) foe().unsettle(combo == 3 ? 0.09f : 0.035f);
        }
        float k = combo == 3 ? 1 : 0.5f + 0.1f * combo;
        surge(k, combo == 3 ? 0 : -520 - 200 * combo, combo == 1 ? 500 : 80);
        if (combo == 3) {
            fx.ring(hero.x, hero.y, 250);
            if (hero.grounded) fx.dust(hero.x, hero.y, 0.7f, 0);
            lens.split(8);
            lens.rush(0.05f);
            punch(0.06f);
        } else if (combo == 2) {
            lens.smear(-40, 0);
        }
        kick(5 + 3 * combo, combo == 1 ? -6 : 1);
        skim.haptic(combo == 3 ? 3 : 1);
    }

    @Override
    public void fell() {
        fx.dust(hero.x, hero.y, 0.9f, 0);
        fx.ring(hero.x, hero.y, 130);
        shake(0.45f);
        kick(0, 9);
        surge(0.7f, 0, 500);
        skim.haptic(2);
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
        skim.haptic(2);
    }

    @Override
    public void dived() {
        cue(Cue.DIVE, 0);
        fx.streakFrom(hero.x, hero.y + 100, 30);
        skim.haptic(1);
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
        shake(0.35f);
        kick(9, 0);
        skim.haptic(2);
    }

    @Override
    public void vaulted(float lipX, float lipY, boolean done) {
        if (done) {
            fx.dust(hero.x, hero.y, 0.4f, 0.2f);
            kick(0, 5);
            return;
        }
        fx.kickOff(hero.x + 14, hero.y + 10);
        fx.puff(lipX + 8, lipY + 6, -40, 60, 13, 1.8f, 0.5f, 0.6f, Fx.DUST);
        fx.splash(lipX + 6, lipY + 2, 8, 220, 0.9f, 0.4f);
        skim.haptic(2);
    }

    @Override
    public void struck(int combo) {
        if (combo == 0) {
            combat.single(hero.x, hero.y);
            aim(1);
            cue(Cue.THROW, 0);
            fx.pop(hero.x + 78 * U, hero.y + 104 * U, 46);
            surge(0.42f, -260, 60);
            kick(5, 0);
        } else if (combo == 1) {
            combat.volley(hero.x, hero.y);
            aim(9);
            cue(Cue.THROW, 1);
            fx.pop(hero.x + 72 * U, hero.y + 94 * U, 54);
            surge(0.55f, -320, 160);
            kick(5, -2);
        } else {
            combat.gather(hero.x, hero.y, Hero.LOOSE_AT - 0.01f);
            surge(0.25f, 0, -260);
        }
        skim.haptic(1);
    }

    @Override
    public void followed(int beat) {
        if (beat == 0) {
            aim(6);
            cue(Cue.THROW, 2);
            fx.pop(hero.x + 40 * U, hero.y + 130 * U, 80);
            surge(1, -620, 200);
            shine(1.1f, 0.6f, -0.6f);
            kick(9, 0);
            shake(0.3f);
            lens.smear(-46, 0);
            lens.split(5);
            skim.haptic(2);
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
        if (hot) cue(Cue.HIT, 1);
        if (!hot) return;
        fx.burst(x, y, 6, 320, 13, 0.5f);
        fx.splash(x, y, 6, 520, 1, 0.5f);
        lens.split(5);
        kick(3, 3);
        shake(0.42f);
        hitStop = Math.max(hitStop, 0.018f);
        skim.haptic(1);
    }

    @Override
    public void hatOpened(float x, float y) {
        fx.pop(x, y, 120);
        fx.ring(x, y - 70, 200);
        lens.wave(world.side * x, y, 60, 22);
        shake(0.45f);
        skim.haptic(2);
    }

    @Override
    public void hatCaught() {
        surge(0.5f, -260, 200);
        fx.pop(hero.x + 6 * U, hero.y + 142 * U, 40);
        skim.haptic(1);
    }

    float lockSimX, lockSimY;
    Foe lockFoe;

    /**
     * 1、2 技能智能索敌：只要目标在施法朝向（前方）且距离合法，即锁定其位置（优先本体，其次场上别的东西，见 {@link #also}）。
     */
    boolean smartLock(float maxDx, float maxDy, float maxDist) {
        lockFoe = null;
        int s = world.side;
        float hx = hero.x, hy = hero.y + 96 * U;
        float best = 1e9f;
        boolean found = false;

        // 1. 优先锁定场上存活的敌方实体（含本体 Foe.CORE）
        for (Foe d : combat.foes) {
            if (!d.alive) continue;
            float tx = d.x, ty = d.y + d.mid();
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx < -40f || dx > maxDx || Math.abs(dy) > maxDy || dist > maxDist) continue;
            float score = dist - (d.kind == Foe.CORE ? 320f : 0f);
            if (score < best) {
                best = score;
                lockFoe = d;
                lockSimX = tx;
                lockSimY = ty;
                found = true;
            }
        }
        if (found) return true;

        return also(maxDx, maxDy, maxDist);
    }

    @Override
    public void released(int skill) {
        combat.cool[skill] = Combat.COOLDOWN[skill];
        cue(Cue.SKILL, skill);
        surge(1, skill == 2 ? -650 : -480, skill == 2 ? 420 : 100);
        if (skill == 0) {
            boolean locked = smartLock(860f, 620f, 920f);
            combat.throwHat(hero.x, hero.y, hero.vx, world, lockFoe, lockSimX, lockSimY, locked);
            if (locked) motes.ring(lockSimX * world.side, lockSimY, 118, 0.22f, 4.5f, 0, 0xE0DCC4FF);
            body.hatAway = true;
            kick(7, 0);
        } else if (skill == 1) {
            boolean locked = smartLock(1180f, 680f, 1260f);
            combat.devour(hero.x, hero.y, hero.vx, lockFoe, lockSimX, lockSimY, locked);
            if (locked) motes.ring(lockSimX * world.side, lockSimY, 134, 0.24f, 5.0f, 0, 0xE0C8A0FF);
            fx.burst(hero.x + 44, hero.y + 98, 12, 260, 18, 0.7f);
            body.burst(hero.x + 40, hero.y + 100, 26, 44, 44, 0.9f);
            shake(0.42f);
            kick(-10, 0);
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
            shake(0.85f);
        }
        skim.haptic(skill == 2 ? 3 : 2);
    }

    @Override
    public void eclipsed() {
        rite = 0;
        riftLocked = false;
        pickRiftTarget();
        cue(Cue.RITE, 0);
        surge(0.7f, -160, 520);
        fx.kickOff(hero.x, hero.y + 6);
        fx.ring(hero.x, hero.y, 200);
        body.burst(hero.x, hero.y + 60, 30, 70, 90, 0.8f);
        skim.haptic(2);
    }

    /** 按敌人实时位置决定时空裂痕坐标（优先本体，其次场上别的东西） */
    void pickRiftTarget() {
        if (foe().open()) {
            riftRealX = foeX();
            riftRealY = foeY() + foeMid() + 12;
            riftLocked = true;
            return;
        }
        if (rift()) return;
        Foe bestF = null;
        float best = 1e9f;
        for (Foe d : combat.foes) {
            if (!d.alive) continue;
            float dist = M.hypot(d.x - hero.x, d.y + d.mid() - (hero.y + 76));
            if (dist < best) {
                best = dist;
                bestF = d;
            }
        }
        if (bestF != null) {
            riftRealX = bestF.x * world.side;
            riftRealY = bestF.y + bestF.mid();
            riftLocked = true;
            return;
        }
        riftRealX = (hero.x + 280) * world.side;
        riftRealY = hero.y + 92;
        riftLocked = false;
    }

    /** 蚀日的几拍：三印、一点、水波由慢到快轰出、崩开、闭合坍缩、终段爆破与余震 */
    void rites(float t) {
        // 水波前段轻缓，后段剧烈加速推向边缘
        float swell = M.clamp((t - Eclipse.STOP) / Eclipse.SPREAD, 0, 1);
        if (swell > 0.25f && swell < 1) {
            float accel = swell * swell * swell;
            rumble(0.10f + 0.85f * accel);
            lens.rush(0.095f * accel);
        }
        if (t > Eclipse.TEAR && t < Eclipse.SHUT) rumble(0.62f * (float) Math.exp(-3.0f * (t - Eclipse.TEAR)));
        float shut = M.clamp((t - Eclipse.SHUT) / Eclipse.CLOSE, 0, 1);
        if (shut > 0 && shut < 1) rumble(0.2f + 0.52f * shut * shut);
        if (rite < 3 && t >= Eclipse.SEALS[rite]) {
            rite++;
            surge(0.22f, 0, 120);
            shine(0.9f, 0.6f, -0.1f);
            punch(0.05f);
            lens.blink(3.4f);
            skim.haptic(1);
        } else if (rite == 3 && t >= Eclipse.STOP) { // 一指点破水面：轻起涟漪
            rite++;
            surge(0.24f, -120, 45);
            lens.split(2.5f);
            punch(0.07f);
            skim.haptic(1);
        } else if (rite == 4 && t >= Eclipse.STOP + Eclipse.SPREAD * 0.88f) { // 水波高速冲击边缘
            rite++;
            cue(Cue.SHOCK, 0);
            surge(1, -1220, 240);
            lens.still(0.025f);
            lens.split(12);
            lens.rush(0.16f);
            shake(1.0f);
            punch(0.12f);
            kick(-18, 6);
            skim.haptic(3);
        } else if (rite == 5 && t >= Eclipse.DRAW) {
            rite++;
            surge(0.8f, -420, 260);
            lens.smear(130, -26);
            skim.haptic(1);
        } else if (rite == 6 && t >= Eclipse.TEAR) {
            rite++;
            cue(Cue.RIFT, 0);
            surge(1, -1300, 300);
            lens.still(0.05f);
            lens.split(14);
            lens.rush(0.17f);
            shake(1);
            punch(0.16f);
            kick(-10, 24);
            skim.haptic(3);
        } else if (rite == 7 && t >= Eclipse.SHUT) {
            rite++;
            lens.blink(3);
        } else if (rite == 8 && t >= Eclipse.SHUT + Eclipse.CLOSE - 0.02f) { // 合拢坍缩：向缝内急吸蓄爆
            rite++;
            cue(Cue.SHOCK, 0);
            surge(0.75f, 520, 80);
            lens.still(0.048f);
            lens.rush(-0.20f);
            lens.split(12);
            lens.smear(-105, 22);
            shake(0.95f);
            punch(0.11f);
            kick(10, -18);
            skim.haptic(3);
        } else if (rite == 9 && t >= Eclipse.FLOW + 0.14f) { // 终段二次余震
            rite++;
            lens.wave(riftRealX, riftRealY, 460, 40);
            lens.split(9);
            lens.rush(0.09f);
            shake(0.68f);
            motes.ring(riftRealX, riftRealY, 520, 0.46f, 20, 0, 0xFFD8C2FF);
            skim.haptic(2);
        }
    }

    // ---------------------------------------------------------------- 小怪

    @Override
    public void warded() {
        if (!auto) warded = true;
        surge(0.30f, 220, 60);
        body.burst(hero.x, hero.y + 70, 8, 30, 50, 0.7f);
        skim.haptic(1);
    }

    /** 挡住了一下：气罩荡开一圈纹，人被震得一沉 */
    int block(float x, float y, Strike s) {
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
            shake(0.75f);
            punch(0.09f);
            kick(9, 3);
            shine(1.6f, 0.7f, -0.2f);
            fx.pop(hx, hy, 170);
            fx.splash(hx, hy, 22, 820, 1, 0.8f);
            fx.ring(hero.x, hero.y, 210);
            surge(1, 700, 200);
            skim.haptic(3);
            cue(Cue.WARD, 1);
            shownName = "借势";
            moveAge = 0;
            if (foe().open()) foe().parried();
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
            shake(0.9f);
            kick(-14, 5);
            fx.pop(cx, cy, 150);
            fx.burst(cx, cy, 16, 520, 24, 0.7f);
            fx.splash(cx, cy, 30, 700, 1, 0.8f);
            body.burst(cx, cy, 34, 60, 70, 0.9f);
            surge(1, -800, 300);
            skim.haptic(3);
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
        shake(0.28f + 0.3f * k);
        kick(-7 * k, 2);
        hitStop = Math.max(hitStop, 0.03f * k);
        skim.haptic(2);
        cue(Cue.WARD, 1);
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
        unhurt = 0;
        souls = Math.max(god ? 1 : 0, souls - 1);
        lost++;
        lastHurt = s.name + tag(s);
        cue(Cue.HURT, 0);
        fx.splash(hero.x, hero.y + 80, 12, 420, 0.9f, 0.7f);
        fx.pop((x + hero.x) / 2, y, 70);
        body.burst(hero.x, hero.y + 70, 22, 40, 60, 0.9f);
        boolean behind = x < hero.x - 4;
        hero.hurt(s, behind);
        surge(0.8f, behind ? 700 : -700, 200);
        lens.split(9 + 3 * s.stun);
        shake(0.5f + 0.18f * s.stun);
        kick((behind ? 9 : -9) * (1 + 0.4f * s.stun), 4);
        hitStop = Math.max(hitStop, 0.05f + 0.03f * s.stun);
        skim.haptic(3);
        return Combat.HURT;
    }

    @Override
    public void bounced(float x, float y) {
        fx.ring(x, y, 90);
        fx.splash(x, y, 8, 320, 1, 0.5f);
        surge(0.7f, -120, -620);
        kick(0, -8);
        skim.haptic(2);
    }

    @Override
    public void spored(float x, float y) {
        fx.puff(x - 20, y + 8, -170, 60, 16, 1.8f, 0.5f, 0.6f, Fx.VIOLET);
        fx.puff(x + 20, y + 8, 170, 60, 16, 1.8f, 0.5f, 0.6f, Fx.VIOLET);
        shake(0.22f);
    }    @Override
    public float carved(float amount, boolean head, float x, float y, float away, int weight) {
        boolean tough = foe().tough();
        float took = foe().hurt(amount, head, away * world.side);
        if (took <= 0) return 0;
        if (hitRest <= 0) {
            cue(Cue.HIT, weight > 1 ? 1 : 0);
            hitRest = 0.06f;
            chip(x * world.side, y, weight, tough, away * world.side);
        }
        if (head && weight > 1) lens.split(5);
        return took;
    }

    /** 命中那一下的亮点 */
    void g0(float x, float y, int c) {
        motes.emit(Motes.GLOW, x, y, 0, 0, 15, 0.11f, c);
    }

    // ---------------------------------------------------------------- 「朔」

    @Override
    public void hit(float x, float y, boolean kill, int weight) {
        fx.splash(x, y, 3 + weight * 4 + (kill ? 8 : 0), 420, 1, 0.45f);
        if (kill) {
            fx.burst(x, y, 7, 230, 13, 0.4f);
            souls = Math.min(SOULS, souls + 0.25f);
        }
        hitStop = Math.max(hitStop, 0.018f * weight + (kill ? 0.02f : 0));
        if (weight > 0) shake(0.12f + 0.10f * weight);
        hero.refresh();
        if (weight > 0) skim.haptic(Math.min(3, weight));
    }

    @Override
    public void cleaved() {
        surge(1, -1280, 320);
        shine(1.6f, 0.8f, -0.5f);
        lens.still(0.06f);
        lens.wave(riftRealX, riftRealY, 640, 72);
        lens.split(18);
        lens.rush(0.22f);
        lens.smear(-135 * world.side, 32);
        shake(1.0f);
        punch(0.14f);
        kick(-14, 22);
        fx.ring(riftRealX * world.side, riftRealY, 420);
        motes.ring(riftRealX, riftRealY, 680, 0.60f, 30, 0, 0xFFF2E8FF);
        motes.ring(riftRealX, riftRealY, 420, 0.42f, 16, 0, 0xFFA478FF);
        motes.burst(Motes.CHIP, riftRealX, riftRealY, 26, 840, 240, 11, 0.70f, 0xFFF6F0FF, 0xFF8A5CFF);
        motes.burst(Motes.SPARK, riftRealX, riftRealY, 24, 960, 160, 7, 0.50f, 0xFFFFFFFF, 0xFFC098FF);
        cue(Cue.VOID, 1);
        cue(Cue.KILL, 1);
        skim.haptic(3);
    }

    // ================================================================ 绘制

    float mid, oy = 580, z;
    int warms;
    /** 画面左右两边是世界里的哪儿 */
    float seenL, seenR;

    float real(float x) {
        return world.side > 0 ? x : width - x;
    }

    void mirror(Gfx g) {
        if (world.side < 0) g.affine(-1, 0, 0, 1, width, 0);
    }

    void zoomTo(Gfx g) {
        g.translate(mid * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
    }

    /** 世界里的一点落在画面哪里 */
    float px(float x) {
        return mid + (land.sx(x, 0) - mid) * z;
    }

    float py(float y) {
        return oy + (land.sy(y, 0) - oy) * z;
    }

    float zoom() {
        return z;
    }

    void place() {
        float w = width, s = trauma * trauma, n = time * 23, hx = hero.x * world.side;
        z = zoom + punch;
        mid = w / 2 + (hx - camX) * z;
        float shX = (34 * s * (M.noise(n) - 0.5f) + 3 * (M.noise(time * 0.55f) - 0.5f) + kx) / z, shY = (30 * s * (M.noise(n + 91) - 0.5f) + 3 * (M.noise(time * 0.43f + 50) - 0.5f) + ky) / z;
        land.base = view.base = oy;
        land.camX = hx - mid;
        land.camY = view.camY = camY;
        land.shakeX = shX;
        land.shakeY = view.shakeY = shY;
        view.shakeX = world.side * shX;
        view.camX = world.side > 0 ? land.camX : -(land.camX + w);
        view.obl = hero.rig.oblX;
        land.obl = 0;
        view.time = land.time = worldTime;
        view.clock = land.clock = time;
    }

    /** 他自己和身边的东西：时停的时候这一层不冻 */
    void actor(Gfx g) {
        g.save();
        mirror(g);
        arts.lotus(g, view, combat, width, 720);
        shadow(g);
        fx.behind(g, view, body);
        blades.draw(g, view, false);
        fx.spear(g, view, hero.rig, hero.vx, hero.vy, spear);
        body.groundWisp(g, view, hero.x, hero.y);
        body.draw(g, view, hero.rig);
        if (wardShow > 0.02f) arts.ward(g, view.sx(M.lerp(hero.rig.x(Rig.PELVIS), hero.rig.x(Rig.NECK), 0.35f) + 1, 0), view.sy(hero.y + 58, 0), time, hero.vigor / Hero.VIGOR, nick, wardX, wardY, wardAge, wardShow);
        blades.draw(g, view, true);
        arts.blades(g, view, combat);
        arts.devour(g, view, combat);
        arts.hat(g, view, combat, body, worldTime);
        arts.shreds(g, view, combat);
        fx.front(g, view);
        g.restore();
        float low = Math.max(Math.max(wardShow, winded), M.smooth(Hero.VIGOR - 0.5f, Hero.VIGOR - 6, hero.vigor));
        if (low > 0.02f && combat.ultAge < 0 && act != END && act != RESULT) arts.vigor(g, land.sx(hero.x * world.side, 0) + winded * 7 * M.sin(time * 70), land.sy(hero.y, 0) - 184, hero.vigor / Hero.VIGOR, hero.shattered, winded, time, low);
    }

    void shadow(Gfx g) {
        float ground = world.groundBelow(hero.x, hero.y + 4);
        if (hero.y - ground > 900) return;
        float k = 1 - M.clamp((hero.y - ground) / 420, 0, 0.75f);
        mesh.begin(g).haze(view.sx(hero.x, 0) - 6, view.sy(ground, 0) + 3, 66 * k, 10 * k, M.alpha(0x90100A28, k));
        mesh.end();
    }

    final float[] post = new float[37];    /** 整屏收尾：各场有各场的天色（{@link #tint}） */
    float[] grade(float w, float fx0, float fy0) {
        float[] u = post;
        lens.into(u, px(focusX * world.side), py(focusY), px(lens.waveX()), py(lens.waveY()), z);
        u[14] = 1e6f;
        u[21] = w * 0.5f;
        u[22] = time;
        u[23] = 0;
        u[26] = dark * 0.5f;
        u[27] = 0.55f;
        u[28] = 0.62f;
        u[29] = 0.82f;
        u[30] = u[31] = u[32] = 1;
        u[33] = 0;
        tint(u);
        return u;
    }

    /** 15..17 背光的颜色，18..20 天光的颜色，24 柔光，25 暗角，33 白闪 */
    abstract void tint(float[] u);

    static void rgb(float[] u, int at, int c) {
        for (int j = 0; j < 3; j++) u[at + j] = (c >> 16 - j * 8 & 255) / 255f;
    }

    // ================================================================ 界面

    void hud(Gfx g, float w, float h) {
        if (act == RESULT) {
            result(g, w, h);
            return;
        }
        boolean quiet = act != FIGHT && act != BROKEN || Eclipse.showing(combat.ultAge);
        if (quiet) return;
        float left = safeLeft + 40;
        if (faint > 0.02f) { // 挨打：四边一红
            int c = M.alpha(0x90E0203A, faint);
            mesh.begin(g);
            mesh.rect(0, 0, w, 90, c, c & 0xFFFFFF);
            mesh.rect(0, h - 90, w, h, c & 0xFFFFFF, c);
            mesh.end();
        }
        arts.soulFire(g, left + 8, 42, souls, SOULS, time);
        float px = skim.pauseX();
        mesh.begin(g);
        mesh.rect(px - 10, 42, px - 4, 66, 0xC0FFFFFF);
        mesh.rect(px + 4, 42, px + 10, 66, 0xC0FFFFFF);
        mesh.end();
        if (moveAge < 1.2f && !shownName.isEmpty()) {
            float a = M.smooth(1.2f, 0.8f, moveAge) * M.smooth(0, 0.08f, moveAge), slide = (1 - M.smooth(0, 0.18f, moveAge)) * -30;
            g.text(shownName, left + slide + 2, 114, 42, M.alpha(0xA0100820, a), Gfx.LEFT);
            g.text(shownName, left + slide, 112, 42, M.alpha(0xFFF6F0FF, a), Gfx.LEFT);
            g.line(left + slide, 128, left + slide + 96 * M.smooth(0, 0.35f, moveAge), 126, 3, M.alpha(0xCCA88CF0, a));
        }
        nemesis(g, w);
        if (saidAge < 1.5f) {
            float a = M.smooth(1.5f, 1.0f, saidAge) * M.smooth(0, 0.08f, saidAge), k = 1 + 0.35f * M.smooth(0.16f, 0, saidAge);
            g.text(said, w / 2 + 3, 233, 54 * k, M.alpha(0xB0100820, a), Gfx.CENTER);
            g.text(said, w / 2, 230, 54 * k, M.alpha(0xFFFFF0C8, a), Gfx.CENTER);
        }
        arts.keysTick(time);
        for (int i = 0; i < ICON.length; i++) {
            float wait = 0, seconds = 0;
            int icon = ICON[i];
            if (i == 0) {
                if (hero.near) icon = Arts.EDGE;
            } else if (i == 1) wait = hero.shattered ? 1 - hero.vigor / Hero.VIGOR : 0;
            else if (i == 5) wait = 1 - combat.energy;
            else {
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
        if (stickFade > 0.02f) arts.stick(g, stickX, stickY, tipX, tipY, FULL, stickFade);
        if (hints && !auto && hintAge < 9 && foe().stage == 0) { // 开头几秒：手怎么放
            float a = M.smooth(9, 7.6f, hintAge) * M.smooth(0, 0.5f, hintAge);
            g.text(howto(), left, 690, 23, M.alpha(0xFFF2EEF6, a * 0.95f), Gfx.LEFT);
            arts.compass(g, w * 0.50f, 560, a, time);
            g.text("盾：按住格挡", buttonX(1) - 70, BUTTON_Y[1] + 22, 22, M.alpha(0xFFF6EEF8, a), Gfx.RIGHT);
            g.text("临身一瞬按下可弹开", buttonX(1) - 70, BUTTON_Y[1] + 52, 22, M.alpha(0xFFF6EEF8, a), Gfx.RIGHT);
        }
    }

    /** 名号、血、架势、正要出的招 */
    void nemesis(Gfx g, float w) {
        Nemesis n = foe();
        float cx = w * 0.46f, half = Math.min(330, w * 0.20f), full = n.gates()[0], y = 40, now = M.clamp(n.hp / full, 0, 1), was = M.clamp(n.shown / full, 0, 1);
        g.text(n.title(), cx - half - 14, y + 13, 34, 0xFFF6EEFF, Gfx.RIGHT);
        g.line(cx - half - 2, y, cx + half + 2, y, 13, 0xB0140C28);
        if (was > 0.002f) g.line(cx - half, y, cx - half + 2 * half * was, y, 7, 0xD0FFF0D8);
        int c0 = lifeColor();
        if (now > 0.002f) {
            g.line(cx - half, y, cx - half + 2 * half * now, y, 7, c0);
            g.line(cx - half, y - 2, cx - half + 2 * half * now, y - 2, 2, M.mix(c0, -1, 0.55f));
        }
        float gate = cx - half + 2 * half * n.gates()[1] / full;
        g.line(gate - 3, y - 9, gate + 3, y + 9, 2.6f, n.stage >= 1 ? 0x80D8D0F0 : 0xFFFFF4E0);
        float r = 0.62f * half, q = Math.max(n.poise, n.broken), hot = M.smooth(0.55f, 1, q);
        g.line(cx - r, y + 16, cx + r, y + 16, 5, 0x90140C28);
        if (q > 0.01f) g.line(cx - r * q, y + 16, cx + r * q, y + 16, 3.4f + 2.6f * n.broken, M.alpha(n.broken > 0.02f ? M.mix(0xFFFFB070, -1, n.broken) : M.mix(0xFFB8A0D8, 0xFFFFC45A, hot), hot > 0.7f ? 0.75f + 0.25f * M.sin(time * 20) : 1));
        if (n.bare()) g.text(opening(), cx + half + 58, y + 12, 28, M.alpha(0xFFFFE8B0, 0.7f + 0.3f * M.sin(time * 16)), Gfx.CENTER);
        if (act != FIGHT) return;
        if (n.moveAge < 1.7f && !n.moves()[n.move].isEmpty()) {
            float a = M.smooth(0, 0.12f, n.moveAge) * M.smooth(1.7f, 1.2f, n.moveAge);
            g.text(n.moves()[n.move], cx + 2, 100, 38, M.alpha(0xA0100820, a), Gfx.CENTER);
            g.text(n.moves()[n.move], cx, 98, 38, M.alpha(0xFFFFD0A0, a), Gfx.CENTER);
        }
        String hint = n.hints()[n.move];
        float stay = hintStay();
        if (n.moveAge < stay && !hint.isEmpty()) {
            float a = M.smooth(0.1f, 0.4f, n.moveAge) * M.smooth(stay, stay - 0.5f, n.moveAge) * (0.82f + 0.18f * M.sin(time * 12));
            g.text(hint, cx + 2, 144, 28, M.alpha(0xA0100820, a), Gfx.CENTER);
            g.text(hint, cx, 142, 28, M.alpha(0xFFF4EEFF, a), Gfx.CENTER);
        }
        pips(g);
    }

    // ================================================================ 机器人：照着危险的地方躲，找破绽打

    float think, strikeWait, lazy;
}
