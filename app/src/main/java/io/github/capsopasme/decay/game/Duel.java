package io.github.capsopasme.decay.game;

/**
 * 终极一战：不再往右跑。芥子园里左右随便走，井、院门、跷跷板、秋千、大树、床单都用得上。
 *
 * 打法是《一念》那一套（{@link Hero} 的身法、{@link Combat} 的招、{@link Nemesis} 的架势），场地是 {@link Yard}，对面是 {@link Kid}。
 * {@link Skim} 在 DUEL 这一页把更新、画面、手指全转给它；身子、斗篷、烟这些跟跑酷共用同一份，出去的时候跑酷自己会重置。
 */
final class Duel implements Hero.Events, Combat.Hooks {
    private static final float STEP = Verlet.H;

    final Skim skim;
    final Yard yard;
    final World world;
    final Hero hero;
    final Combat combat;
    final Kid kid;
    final Giant giant;
    final Marbles marbles;
    final KidStage stage;
    private final HeroBody body;
    private final Fx fx;
    private final Arts arts;
    private final Blades blades;
    private final Eclipse eclipse;
    private final Lens lens;
    private final Assets as;
    final Mesh mesh = new Mesh();
    final Motes motes = new Motes();
    private final View view = new View(), land = new View();
    final Tex shot;

    static final int SOULS = 5;
    float souls = SOULS;
    private float guard, faint;
    float worldTime, time;
    private int rite;
    float width = 1600, safeLeft, safeRight;
    private float acc, spread, hitStop, warp = 1, spear, slow, slowLeft;
    private float ghostClock, waveClock;
    private float footing, stood;
    private float focusX, focusY;
    private float quake = -1, quakeX, quakeY;
    private float lamp, tapX, tapY;
    /** 蚀日时空裂痕锁定的敌方坐标（世界真实坐标） */
    private float riftRealX, riftRealY;
    private boolean riftLocked;
    private static final float U = Rig.S / 0.84f;
    private int moveName;
    private String shownName = "";
    private float moveAge = 9;
    private static final float[] CALM = {0, 0.05f, 0.10f, 0.42f, 0.12f, 0.20f, 0.70f, 0.30f, 0.12f, 0.95f, 0.22f, 0.10f, 0.40f,
            0.10f, 0.12f, 0.15f, 0.25f, 0.08f, 0.03f, 0.45f, 0.16f, 0.4f, 0.6f, 0.2f};

    /** 机器人替着打（演示、自检） */
    boolean auto;
    // 左手的摇杆：按在哪儿哪儿就是中心
    private int stick = -1;
    private float stickX, stickY, tipX, tipY, stickFade;
    private boolean stickDown;
    /** 想往哪边走（真实方向），-1..1 */
    float steer;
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
    private float lull, hush, winded;
    private Strike passed;
    private float passing;
    private float phase;
    private float hintAge;
    /** 头两回进来才教手势 */
    private boolean hints;

    /** 这一场：打了多久、挨了几下、散过几回；演到哪儿 */
    float fought;
    int lost, fell;
    /** 0 登场 1 交手 2 转阶段 3 珠子破了 4 收场 5 结算 */
    int act;
    float cut;
    static final int ENTER = 0, FIGHT = 1, SHIFT = 2, BROKEN = 3, END = 4, RESULT = 5;
    boolean record;

    Duel(Skim skim, Assets.Loader l, long seed) {
        this.skim = skim;
        as = skim.as;
        body = skim.body;
        fx = skim.fx;
        arts = skim.arts;
        blades = skim.blades;
        eclipse = skim.eclipse();
        lens = skim.lens;
        yard = new Yard(l);
        world = yard.world;
        hero = new Hero(world, this);
        combat = new Combat(seed, this);
        combat.glass = new int[]{0xFFEAF3FF, 0xFFBFD0FF, 0xFFE4D8FF, 0xFFFFF0C8};
        marbles = new Marbles(l);
        kid = new Kid(this, yard, l, seed + 3);
        giant = new Giant(kid.body.p);
        shot = skim.kidShot;
        stage = new KidStage(this);
    }

    /** 从头开打 */
    void begin() {
        fading = -1;
        dark = 0;
        yard.clear();
        java.util.Arrays.fill(yard.lost, false);
        yard.lay();
        if (world.side < 0) about();
        hero.rebirth(150, 40);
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
        act = ENTER;
        cut = 0;
        record = false;
        night = 0;
        orb = 9;
        glass = 0;
        java.util.Arrays.fill(crackAge, 99);
        footing = stood = 0;
        kid.arrive();
        camX = 700;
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
        hints = skim.visits("kidseen") < 3;
    }

    void resize(float w, float left, float right) {
        width = w;
        safeLeft = left;
        safeRight = right;
    }

    // ---------------------------------------------------------------- 给 Kid 用的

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

    private String said = "";
    private float saidAge = 9;

    void say(String s) {
        said = s;
        saidAge = 0;
    }

    final float[] gigX = new float[4], gigY = new float[4], gigT = {9, 9, 9, 9};
    private int nextGig;

    void giggle(float x, float y) {
        gigX[nextGig] = x;
        gigY[nextGig] = y;
        gigT[nextGig] = 0;
        nextGig = (nextGig + 1) % 4;
        cueAt(Cue.FIREFLY, 1, x);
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

    /** 他落了地：落在跷跷板上，就把另一头的人掀起来 */
    void kidLanded(float hard) {
        float d = kid.x - Yard.SAW_X - yard.ox[0];
        if (Math.abs(d) > Yard.SAW_R + 10 || kid.y > 190 || kid.y < 20) {
            if (hard > 900) shake(0.25f);
            return;
        }
        yard.slamSaw(kid.x);
        cue(Cue.SPRING, 0);
        float hd = hero.x * world.side - Yard.SAW_X - yard.ox[0];
        if (hero.grounded && hero.feet == yard.plank && hd * d < 0) fling(1260);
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

    private float warped;

    // ---------------------------------------------------------------- 演

    /** 须弥的天亮起来几成；玻璃上的裂纹 */
    float night;
    final float[] crackX = new float[12], crackAge = new float[12];
    final int[] crackN = new int[12];
    private int nextCrack;

    void glassCrack(float x, int n) {
        crackX[nextCrack] = x;
        crackN[nextCrack] = n;
        crackAge[nextCrack] = 0;
        nextCrack = (nextCrack + 1) % 12;
    }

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

    /** 同一处弹了三回：珠子破了，人被气浪掀上去 */
    void breakOut(float x) {
        act = BROKEN;
        cut = 0;
        glass = 0;
        kid.settleAll();
        kid.begin(Kid.HELPLESS);
        kid.hp = 1;
        for (Yard.Block b : yard.blocks) if (Math.abs(b.mid() - x) < 220) {
            b.state = Yard.AWAY;
            b.t = 0;
        }
        yard.lay();
        slow(0.22f, 1.1f);
        lens.still(0.08f);
        shake(1);
        cue(Cue.VOID, 0);
        cue(Cue.BURST, 1);
        fling(1500);
        guard = 3;
        say("珠子破了");
    }

    /** 珠子破开到现在（画碎片用） */
    float glass;

    /** 最后一下打实了 */
    void finish() {
        if (act == END) return;
        act = END;
        cut = 0;
        kid.state = Kid.FALL;
        kid.t = 0;
        slow(0.16f, 0.9f);
        lens.still(0.10f);
        lens.split(16);
        shake(1);
        cue(Cue.SLAIN, 0);
        cancel();
        skim.haptic(3);
    }

    /** 院子对折、对调 */
    private int foldHalf;

    void fold() {
        yard.folding = 0;
        foldHalf = yard.halfAt(M.clamp(hero.x * world.side, Yard.L + 1, Yard.R - 1));
        foldKid = yard.halfAt(M.clamp(kid.x, Yard.L + 1, Yard.R - 1));
        combat.clear();
        body.hatAway = false;
        shake(0.6f);
    }

    private int foldKid;

    private void folding(float dt) {
        if (yard.folding < 0) return;
        float a0 = yard.ox[foldHalf], b0 = yard.oy[foldHalf], c0 = yard.ox[foldKid];
        yard.folding += dt / 0.85f;
        float u = M.clamp(yard.folding, 0, 1), e = u * u * (3 - 2 * u), from = yard.swapped ? 1 : 0, k = M.lerp(from, 1 - from, e), hop = M.sin(u * M.PI);
        yard.ox[0] = 1600 * k;
        yard.ox[1] = -1600 * k;
        yard.oy[0] = 330 * hop; // 一半从上头过，一半从底下钻
        yard.oy[1] = -250 * hop;
        float dx = yard.ox[foldHalf] - a0, dy = yard.oy[foldHalf] - b0;
        float hx = hero.x * world.side;
        if (hx > Yard.L && hx < Yard.R || yard.folding > dt * 2) {
            hero.x += dx * world.side;
            hero.y += dy;
            for (int i = 0; i < Rig.COUNT; i++) { // 这会儿不演动作，骨架得自己搬
                hero.rig.p[i * 3] += dx * world.side;
                hero.rig.p[i * 3 + 1] += dy;
            }
            body.shift(dx * world.side, dy);
        }
        if (kid.stage == 1 && kid.act != Kid.BARE) kid.x += yard.ox[foldKid] - c0;
        if (yard.folding >= 1) {
            yard.folding = -1;
            yard.swapped = !yard.swapped;
            yard.ox[0] = yard.swapped ? 1600 : 0;
            yard.ox[1] = yard.swapped ? -1600 : 0;
            yard.oy[0] = yard.oy[1] = 0;
            yard.lay();
            shake(0.7f);
            cue(Cue.SLAM, 0);
        }
    }

    // ---------------------------------------------------------------- 输入（逻辑坐标，高 720）

    private float buttonX(int i) {
        return width - safeRight - 26 - BUTTON_X[i];
    }

    void down(int pointer, float x, float y) {
        if (act == RESULT) {
            if (cut > 0.8f) stage.choose(x, y);
            return;
        }
        if (act == ENTER) { // 点一下跳过登场
            if (cut > 0.6f && cut < INTRO - 0.7f) cut = INTRO - 0.7f;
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

    private static final float FULL = 84;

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
    private boolean faced() {
        return kid.x * world.side > hero.x;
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
    private float hitRest;
    static final float INTRO = 6.2f, TURNED = 9.4f, ENDING = 12.5f;

    /** 演出里、院子对折的时候，人动不了 */
    boolean still() {
        return act == ENTER || act == SHIFT || act == END || act == RESULT || yard.folding >= 0 || fading >= 0;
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
        for (int i = 0; i < 4; i++) gigT[i] += dt;
        for (int i = 0; i < crackAge.length; i++) crackAge[i] += dt;
        if (act == FIGHT) {
            hintAge += dt;
            fought += dt;
        }
        gaze(dt);
        giant.step(dt);
        view.time = worldTime;
        view.clock = time;
        skim.tune.pump(1, act >= END ? Biome.MOOR : kid.stage == 1 ? Biome.LIBRARY : Biome.VILLAGE, 0.9f, act == FIGHT || act == BROKEN ? 2 : 0, false, combat.ultAge >= 0 && Eclipse.halted(combat.ultAge));
    }

    private float glee, wince;
    private int seenLost;

    /** 天上那张脸：眼珠跟着人走；得手了咧嘴笑，挨疼了张圆嘴，最后困得睁不开 */
    private void gaze(float dt) {
        glee -= dt;
        wince -= dt;
        if (lost != seenLost) {
            seenLost = lost;
            if (lost > 0) glee = 1.6f;
        }
        if (act == SHIFT) giant.look(0.1f * M.sin(cut * 1.3f), orb < 1.4f ? 0.75f : 0.2f);
        else {
            float to = kid.act == Kid.SNAP && kid.finger >= 0 ? kid.fingerX : hero.x * world.side;
            giant.look((to - camX) / 620, 0.62f - (hero.y - camY) / 900);
        }
        giant.mouth = act == SHIFT ? cut > 5.0f ? 1 : 0 : act == BROKEN || wince > 0 || kid.act == Kid.PANIC || kid.act == Kid.HELPLESS ? 2 : glee > 0 || kid.act == Kid.TILT || kid.act == Kid.SWAP ? 1 : 0;
        giant.lid = act == END && cut > 1.2f ? 2 : 0;
    }

    /** 他挨了一下重的 */
    void ouch() {
        wince = 0.7f;
    }

    private void tick(float dt) {
        time += dt;
        float ult = combat.ultAge, flow = Eclipse.flow(ult), drift = dt * flow; // 天地的钟
        worldTime += drift * (1 - 0.7f * hush);
        guard -= dt;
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
        folding(dt);
        boolean bound = still();
        if (auto && !bound) drive(dt);
        if (bound) steer = act == ENTER && cut < 1.5f ? 0.4f : 0;
        float go = steer * world.side;
        if (go < -0.1f && hero.turnable()) {
            about();
            go = -go;
        }
        if (bound && act != ENTER && yard.folding < 0 && hero.grounded && hero.turnable() && (kid.x - hero.x * world.side) * world.side < -60) about(); // 看着他
        boolean riding = hero.grounded && hero.feet == yard.seat; // 坐在秋千上：左右是使劲荡，不是走
        hero.want = riding ? 0 : Math.max(0, go);
        float reach = Math.min(combat.close(hero.x, hero.y), spare());
        hero.near = reach < (hero.state == Hero.MELEE ? 270 : 205);
        hero.lunge = hero.near && hero.grounded ? M.clamp((reach - 62) / 0.09f, 0, 1500) : 0;
        lull -= dt;
        hush = M.approach(hush, lull > 0 ? 1 : 0, lull > 0 ? 40 : 7, dt);
        combat.tempo = 1 - 0.80f * hush;
        winded = M.approach(winded, 0, 5, dt);
        hero.catching = combat.hatPhase == Combat.BACK && combat.hatX - hero.x < 260 ? 1 : 0;
        boolean frozen = yard.folding >= 0;
        if (!frozen) {
            hero.step(dt, time);
            offSeat = riding ? 0 : offSeat + dt;
            if (!hero.grounded && hero.vy > 100 && offSeat < 0.1f) {
                offSeat = 1;
                swung();
            }
            wander(dt);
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
        boolean onSaw = kid.grounded && kid.state == Kid.FIGHT && Math.abs(kid.x - Yard.SAW_X - yard.ox[0]) < Yard.SAW_R && kid.y > 6 && kid.y < 185 || kid.state == Kid.ENTER;
        yard.gust = M.approach(yard.gust, Math.abs(hero.vx) > 500 ? hero.vx * world.side / 700 : 0, 4, dt);
        if (drift > 1e-5f) {
            yard.step(drift, hero.feet, hero.x * world.side, hero.feet == yard.seat ? steer : 0, onSaw ? kid.x : Float.NaN);
            if (yard.carry != 0) carry(yard.carry);
            warned = 0; // 机器人看的是上一步留下的
            kid.step(drift * combat.tempo);
        }
        combat.face(kid, world.side);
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

    /** 离他以外够得着的东西（珠子、陀螺、伸出来的手、家什）还有多远：贴着这些也出近身刀 */
    private float spare() {
        float best = 1e6f, hx = hero.x * world.side, mid = hero.y + 74;
        for (Kid.Orb o : kid.orbs) if (o.live && !o.mine && (o.x - hx) * world.side > -40 && Math.abs(o.y - mid) < 130) best = Math.min(best, Math.abs(o.x - hx) - o.r - 40);
        for (Kid.Toy o : kid.toys) if (o.live && o.kind == Kid.TOP && !o.mine && (o.x - hx) * world.side > -40 && Math.abs(o.y - hero.y) < 160) best = Math.min(best, Math.abs(o.x - hx) - 90);
        if (kid.act == Kid.PAIR && kid.holeB.open > 0.5f && Math.abs(kid.holeB.y - mid) < 130) best = Math.min(best, Math.abs(kid.holeB.x - hx) - 90);
        if (kid.act == Kid.HIDE && kid.hidden) for (int i = 0; i < Yard.PROPS; i++)
            if (yard.propGone[i] <= 0 && (yard.propX(i) - hx) * world.side > -30 && hero.y < 150) best = Math.min(best, Math.abs(yard.propX(i) - hx) - Yard.PROP_W[i]);
        return best;
    }

    /** 门、井、歪着的院子、空了的地：都会把人带走 */
    private void wander(float dt) {
        float x = hero.x * world.side;
        if (act != ENTER) {
            if (x < 26 && (steer < 0 || hero.vx * world.side < 0)) through(Yard.WIDE - 60);
            else if (x > Yard.WIDE - 26 && (steer > 0 || hero.vx * world.side > 0)) through(60);
        }
        x = hero.x * world.side;
        float wx = Yard.WELL_X + yard.ox[1];
        if (Math.abs(x - wx) < 52 && hero.y < Yard.WELL_Y - 26 && hero.y > 6 && hero.vy < 0 && !hero.grounded) { // 跳进井里，从天上掉下来
            boolean diving = hero.state == Hero.DIVE;
            yard.wellGlow = 1;
            cue(Cue.GUST, 0);
            float to = M.clamp(kid.hidden || kid.act == Kid.HELPLESS ? x - 600 : kid.x + kid.vx * 0.3f, 240, 3360);
            leap(to, 1240);
            hero.vy = diving ? -700 : -260;
            if (!diving) hero.set(Hero.JUMP);
            hero.high = true;
            hero.airDashed = hero.flipUsed = false;
            stood = 0;
        }
        holes(x);
        if (Math.abs(yard.tilt) > 0.06f && hero.grounded && hero.state != Hero.DASH) { // 歪着：站不住就往低处滑
            World.Mass f = hero.feet;
            boolean firm = f == yard.seat || f != null && !f.solid() && hero.y > 200;
            if (!firm) {
                carry(430 * M.sin(yard.tilt) / 0.21f * dt);
                if (((int) (time * 30) & 1) == 0) fx.puff(hero.x, hero.y + 5, -120 * world.side * Math.signum(yard.tilt), 30, 7, 1.8f, 0.3f, 0.4f, Fx.DUST);
            }
        }
        if (hero.y < -520) { // 从空的那一块掉下去：绕一圈从天上落回来
            leap(M.clamp(x, 260, 3340), 1180);
            hero.vy = -300;
            hero.flipUsed = hero.airDashed = false;
            stood = 0;
            guard = Math.max(guard, 0.6f);
        }
    }

    private float offSeat = 1;

    /** 从秋千上跳出去：荡得多快就带走多少 */
    private void swung() {
        float vx = yard.seatVX();
        if (Math.abs(vx) < 160) return;
        if (vx * world.side < 0) about();
        hero.vx = Math.max(hero.vx, Math.abs(vx) * 1.25f + 120);
        hero.vy += Math.max(0, yard.seatVY()) * 0.9f + 0.45f * Math.abs(vx);
        cue(Cue.WHOOSH, 0);
        lens.rush(0.05f);
        fx.puff(hero.x, hero.y + 10, -260, 40, 14, 1.8f, 0.4f, 0.5f, Fx.DUST);
        shownName = "荡出去";
        moveName = Hero.JUMP;
        moveAge = 0;
    }

    private float holeWait;

    /** 弹珠张成的门：人也走得过去 */
    private void holes(float x) {
        holeWait -= STEP;
        Kid.Hole a = kid.holeA, b = kid.holeB;
        if (holeWait > 0 || a.open < 0.85f || b.open < 0.85f || kid.reaching > 0.02f) return;
        for (int i = 0; i < 2; i++) {
            Kid.Hole p = i == 0 ? a : b, q = i == 0 ? b : a;
            if (Math.abs(x - p.x) > 42 || Math.abs(hero.y + 70 - p.y) > 84) continue;
            if (kid.act == Kid.PAIR && p == b) continue; // 他正要从这头伸手
            float vy = hero.vy;
            leap(q.x + 50 * world.side, Math.max(q.y - 66, 0));
            hero.vy = Math.max(vy, 120);
            hero.grounded = false;
            holeWait = 0.9f;
            cue(Cue.RIFT, 0);
            shownName = "穿珠";
            moveAge = 0;
            return;
        }
    }

    private void through(float to) {
        yard.gateGlow = 1;
        cue(Cue.WHOOSH, 0);
        leap(to, hero.y);
        moveAge = 0;
        shownName = "过门";
        moveName = Hero.JUMP;
    }

    /** 重重落下：跷跷板那头的他会飞起来；砸在家什上也算打着 */
    private void pound(boolean hard) {
        float x = hero.x * world.side, r = hard ? 150 : 60;
        if (hero.feet == yard.plank || world.under(hero.x, hero.y + 8) == yard.plank) {
            float d = x - Yard.SAW_X - yard.ox[0], k = kid.x - Yard.SAW_X - yard.ox[0];
            yard.slamSaw(x);
            if (kid.grounded && Math.abs(k) < Yard.SAW_R + 20 && kid.y < 200 && k * d < 0 && kid.open()) {
                kid.toss(1280, 120 * Math.signum(k));
                kid.harm(hard ? 380 : 200);
                say("起飞");
                hitStop(0.06f);
            }
        }
        if (hard) kid.swept(x - r, x + r, hero.y - 20, hero.y + 170, true);
    }

    /** 飞出去的暗器、斗笠、鬼面、莲：碰着场上的东西 */
    private void sweeps() {
        int s = world.side;
        for (Combat.Blade b : combat.blades) {
            if (b.phase != Combat.Blade.FLY) continue;
            float x = b.x * s, step = b.vx * STEP * s;
            if (kid.swept(Math.min(x, x - step), Math.max(x, x - step), b.y - 8, b.y + 8, false)) {
                b.phase = Combat.Blade.NONE;
                fx.pop(b.x, b.y, 40);
                continue;
            }
            Kid.Hole p = kid.holeA, q = kid.holeB; // 暗器穿过弹珠门，从那一头出来
            if (p.open < 0.85f || q.open < 0.85f || b.wait < -5) continue;
            for (int i = 0; i < 2; i++) {
                Kid.Hole in = i == 0 ? p : q, out = i == 0 ? q : p;
                if (Math.abs(x - in.x) > 26 + Math.abs(step) || Math.abs(b.y - in.y) > 74) continue;
                b.x = out.x * s + Math.signum(b.vx) * 40;
                b.y = out.y + (b.y - in.y);
                b.fromX = b.x;
                b.wait = -9;
                break;
            }
        }
        if (combat.hatPhase != Combat.HOME) kid.swept(combat.hatX * s - 90, combat.hatX * s + 90, combat.hatY - 70, combat.hatY + 70, combat.hatAge < STEP * 2 || combat.hatPhase != Combat.DWELL);
        if (combat.devourAge < Combat.DEVOUR_TIME) kid.swept(combat.devourX * s - 110, combat.devourX * s + 110, combat.devourY - 110, combat.devourY + 110, true);
        if (combat.lotusAge < 0.3f) {
            float r = combat.lotusFront();
            kid.swept(combat.lotusX * s - r, combat.lotusX * s + r, combat.lotusY - r, combat.lotusY + r, true);
        }
    }

        /** 出手的那几枚往他身上靠一点：他个子小，又总在高低上跳 */
    private void aim(int n) {
        if (!kid.open()) return;
        float best = 0, dx = kid.x * world.side - hero.x;
        if (dx < 30 || dx > 1500) return;
        for (Combat.Blade b : combat.blades) {
            if (b.phase == Combat.Blade.NONE || b.phase >= Combat.Blade.STUCK || b.age > STEP * 1.5f && n < 6) continue;
            float want = kid.y + 62 - b.y;
            if (Math.abs(want) < 260) b.y += M.clamp(want, -150, 150) * (n == 9 ? 0.75f : 1);
            if (b.phase == Combat.Blade.HOVER) b.oy += M.clamp(want, -150, 150) * 0.6f;
        }
    }

    /** 魂火灭尽：回到这一段的开头，重新聚拢 */
    private void rebirth() {
        fell++;
        float x = M.clamp(hero.x * world.side, 400, 3200);
        kid.retry();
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

    private float dark, fading = -1;

    /** 魂火灭了：先慢下来，人散成一缕烟，天黑一下，再从头聚拢 */
    private void fade(float dt) {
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

    private int beat;

    private boolean at(float when, float dt) {
        return cut >= when && cut - dt < when;
    }

    private void play(float dt) {
        cut += dt;
        dark = M.approach(dark, 0, 2.2f, dt);
        KidBody b = kid.body;
        switch (act) {
            case ENTER:
                b.dir = -1;
                b.whole = cut < INTRO - 0.5f ? KidArt.S_RIDE : -1;
                kid.x = Yard.SAW_X + 176;
                kid.y = Math.max(0, yard.floor(kid.x, 200));
                kid.grounded = true;
                if (at(0.3f, dt)) giggle(kid.x, 190);
                if (at(1.7f, dt)) cue(Cue.BOSS, 0);
                if (at(INTRO - 0.5f, dt)) {
                    b.squash(6);
                    cue(Cue.START, 0);
                }
                if (cut > INTRO) {
                    act = FIGHT;
                    kid.state = Kid.FIGHT;
                    kid.met = true;
                    kid.begin(Kid.IDLE);
                    kid.rest(1.1f);
                }
                break;
            case SHIFT:
                turning(dt, b);
                break;
            case BROKEN:
                glass += dt;
                night = M.approach(night, 0.25f, 0.8f, dt);
                kid.x = M.approach(kid.x, 1800, 3, dt);
                kid.y = M.approach(kid.y, 430, 2.2f, dt);
                kid.vx = kid.vy = 0;
                break;
            case END:
                glass += dt;
                ending(dt, b);
                break;
            default:
                if (act == FIGHT && kid.stage == 1) night = M.approach(night, 1, 1.6f, dt);
                break;
        }
    }

    /** 小院从外头看有多大（画面上的半径，屏高的几成）；大于 1.3 就是还在里头 */
    float orb = 9;

    /** 他一生气，把外套一掀：镜头一直往后退，退到珠子外头，天上那张脸就是他 */
    private void turning(float dt, KidBody b) {
        kid.vx = kid.vy = 0;
        kid.grounded = true;
        if (at(0.02f, dt)) sx0 = kid.x;
        float u = M.smooth(0.2f, 0.75f, cut);
        kid.x = M.lerp(sx0, 1800 + 0 * u, u);
        kid.y = 230 * M.sin(u * M.PI);
        b.gone = 0;
        b.dark = 0;
        b.spin = 0;
        b.dir = hero.x * world.side > kid.x ? 1 : -1;
        b.whole = cut < 0.2f ? KidArt.S_DIZZY : cut < 0.75f ? -1 : cut < 1.75f ? KidArt.S_STOMP : cut < 6.8f ? KidArt.S_COAT : -1;
        b.face = KidBody.POUT;
        b.legs = 2;
        if (at(0.95f, dt) || at(1.35f, dt)) {
            b.squash(-5);
            shake(0.5f);
            cue(Cue.LAND, 0);
        }
        if (at(1.75f, dt)) {
            b.squash(6);
            cue(Cue.RIFT, 0);
            kid.sparkle(40);
            lens.wave(kid.x, 90, 60, 40);
        }
        orb = cut < 2.3f ? 2.6f : cut < 7.2f ? M.lerp(2.6f, 0.36f, M.smooth(2.3f, 4.6f, cut)) : M.lerp(0.36f, 2.8f, (float) Math.pow(M.smooth(7.0f, 8.6f, cut), 1.6));
        if (cut > 8.6f) orb = 9;
        if (at(2.3f, dt)) cue(Cue.TIDE, 0);
        if (at(4.9f, dt)) cue(Cue.BOSS, 1);
        if (at(7.0f, dt)) cue(Cue.VOID, 0);
        night = M.smooth(4.6f, 6.0f, cut);
        b.bloom = M.smooth(6.6f, 7.6f, cut);
        if (cut > TURNED) {
            act = FIGHT;
            orb = 9;
            kid.risen();
        }
    }

    private float sx0, sy0;

    /** 收场：他还是个小孩。揉揉眼，打个哈欠，把一颗珠子递给你，睡着了 */
    private void ending(float dt, KidBody b) {
        kid.vx = kid.vy = 0;
        kid.grounded = true;
        kid.act = Kid.IDLE;
        float hx = hero.x * world.side;
        if (at(0.05f, dt)) {
            sx0 = kid.x;
            sy0 = kid.y;
        }
        if (at(0.9f, dt)) { // 天亮，院子一块块长回来
            java.util.Arrays.fill(yard.lost, false);
            for (Yard.Block q : yard.blocks) {
                q.crack = 0;
                if (q.state != Yard.WHOLE) {
                    boolean here = Math.abs(q.mid() - yard.now(2330)) < 420; // 脚底下的先放好
                    q.state = here ? Yard.WHOLE : Yard.FALLING;
                    q.t = here ? 0 : -0.25f * q.i;
                }
            }
            yard.lay();
            combat.clear();
            body.hatAway = false;
            leap(yard.now(2430), 170); // 白茫茫那一瞬挪到树底下：灯在边上，树屋在头顶
            hero.rebirth(hero.x, hero.y); // 身上那股劲也卸了，不然会接着飞到树上去
            sx0 = yard.now(2430) - 380;
            sy0 = 520;
        }
        float home = yard.now(2430) - 196, u = M.smooth(0.9f, 2.8f, cut);
        kid.x = M.lerp(sx0, home, u);
        kid.y = M.lerp(sy0, 0, u * u);
        b.bloom = M.approach(b.bloom, 0, 1.6f, dt);
        b.dir = hx > kid.x ? 1 : -1;
        b.gone = 0;
        b.whole = -1;
        b.legs = cut < 2.7f ? 2 : 0;
        b.nx = 60;
        b.ny = -170;
        b.fx = 0;
        b.fy = -180;
        b.handN = b.handF = KidBody.REST;
        b.spin = cut < 2.7f ? 0.3f * M.sin(cut * 1.6f) * (1 - u) : 0;
        b.lean = 0;
        b.nod = 0;
        b.face = cut < 2.9f ? KidBody.SHUT : cut < 4.0f ? KidBody.CALM : cut < 5.6f ? KidBody.YAWN : cut < 7.7f ? KidBody.CALM : KidBody.SHUT;
        night = M.approach(night, 0, 1.0f, dt);
        if (at(2.75f, dt)) {
            b.squash(-4);
            cue(Cue.ALIGHT, 0);
        }
        if (at(4.0f, dt)) b.squash(3);
        if (cut > 5.7f && cut < 7.6f) { // 递珠子
            b.handN = cut < 6.6f ? KidBody.PINCH : KidBody.OPEN;
            b.nx = 178;
            b.ny = -30;
            b.lean = 0.06f;
        }
        if (at(6.5f, dt)) {
            cue(Cue.HEART, 0);
            motes.ring(kid.x + 60 * b.dir, 80, 140, 0.8f, 6, 0, 0xC0FFF0C0);
        }
        if (cut > 7.8f) b.whole = KidArt.S_SLEEP;
        if (at(7.8f, dt)) b.squash(-3);
        if (at(8.6f, dt)) cue(Cue.WIN, 0);
        if (cut > ENDING) {
            act = RESULT;
            cut = 0;
            stage.settle();
        }
    }

    // ================================================================ 镜头

    private float camX, camY, zoom = 0.86f, camXV, camYV, zoomV, trauma, punch, kx, ky, kvx, kvy, pickX, roll;

    private void punch(float a) {
        punch = Math.max(punch, a);
    }

    private void rumble(float a) {
        trauma = Math.max(trauma, a);
    }

    private void kick(float dx, float dy) {
        kvx += dx * 34 * world.side;
        kvy += dy * 34;
    }

    private void camera(float dt) {
        float hx = hero.x * world.side, hy = hero.y, kx0 = kid.x, ky0 = kid.y, wantZ, wantX, wantY, rate = 3.6f;
        boolean alone = kid.hidden || kid.state == Kid.GONE || kid.act == Kid.WINK;
        if (act == ENTER) {
            wantX = cut < 1.6f ? 900 : 1120;
            wantZ = cut < 1.6f ? 0.82f : 0.95f;
            wantY = 0;
            rate = 1.6f;
        } else if (act == SHIFT) {
            wantX = 1800;
            wantZ = cut < 1.7f ? 1.0f : cut < 2.4f ? 1.35f : 0.62f;
            wantY = 0;
            rate = 3.2f;
        } else if (act == END || act == RESULT) {
            float u = M.smooth(1.2f, 3.4f, act == RESULT ? 9 : cut);
            wantX = M.lerp((hx + kx0) / 2, (hx + kid.x) / 2, u);
            wantZ = act == RESULT || cut > 7.6f ? 1.42f : cut > 3 ? 1.28f : cut < 0.9f ? 1.25f : 0.95f;
            wantY = cut < 1.2f && act == END ? Math.max(0, kid.y - 220) : 0;
            rate = 2.2f;
        } else {
            if (alone) {
                kx0 = hx + 300 * world.side;
                ky0 = 0;
            }
            float dx = M.clamp(kx0 - hx, -1750, 1750), dy = M.clamp(ky0 - hy, -700, 800);
            wantZ = M.clamp(Math.min(width * 0.80f / (Math.abs(dx) + 600), 640 / (Math.abs(dy) + 380)), 0.60f, 0.92f);
            if (kid.act == Kid.HIDE && kid.hidden) wantZ = 0.57f;
            if (kid.act == Kid.TILT || kid.act == Kid.SNAP || kid.act == Kid.PANIC || kid.act == Kid.SWAP) wantZ = Math.min(wantZ, 0.70f);
            if (act == BROKEN) wantZ = Math.min(wantZ, 0.74f);
            if (yard.folding >= 0) wantZ = 0.56f;
            wantX = hx + dx * 0.46f;
            if (kid.act == Kid.HIDE && kid.hidden) wantX = M.lerp(hx, 1680, 0.72f);
            if (yard.folding >= 0) wantX = 1800;
            float tail = width / 2 - safeRight - 390, head = width / 2 - safeLeft - 130; // 右下角一片是按键：两个人都尽量不落到那底下
            wantX = Math.max(wantX, Math.max(hx, kx0) - tail / wantZ);
            wantX = Math.min(wantX, Math.min(hx, kx0) + head / wantZ);
            wantX = M.clamp(wantX, hx - tail / wantZ, hx + head / wantZ); // 人不出画
            float top = Math.max(hy, alone ? 0 : ky0) + 210;
            wantY = Math.max(0, top - 520 / wantZ);
            if (hy < 0) wantY = Math.max(-260, hy);
            wantY = Math.min(wantY, Math.max(0, hy + 60));
            rate = yard.folding >= 0 ? 5 : warped > 0 ? 9 : 4.4f;
        }
        if (Eclipse.showing(combat.ultAge)) {
            float a = combat.ultAge;
            wantZ = a < 1.6f ? M.lerp(1.0f, 1.62f, M.smooth(0, 1.5f, a)) : a < 2.7f ? 0.74f : a < 4.5f ? 0.86f : 0.8f;
            wantX = hx + (kid.x - hx) * M.clamp(a < 1.6f ? 0.05f : 0.35f, 0, 1);
            wantY = Math.max(0, hy - 150);
            rate = 5;
        }
        float half = width / 2 / wantZ, lo = half - 330, hi = Yard.WIDE + 330 + 260 / wantZ - half;
        if (act != END && act != RESULT) wantX = lo > hi ? Yard.WIDE / 2 : M.clamp(wantX, lo, hi);
        camXV += ((wantX - camX) * rate * rate - 2 * rate * camXV) * dt;
        camX += camXV * dt;
        camYV += ((wantY - camY) * 30 - 11 * camYV) * dt;
        camY += camYV * dt;
        zoomV += ((wantZ - zoom) * rate * rate * 0.8f - 1.8f * rate * zoomV) * dt;
        zoom = M.clamp(zoom + zoomV * dt, 0.45f, 1.8f);
        roll = yard.tilt;
        trauma = Math.max(0, trauma - 1.9f * dt);
        punch = M.approach(punch, 0, 7, dt);
        kvx += (-520 * kx - 26 * kvx) * dt;
        kvy += (-520 * ky - 26 * kvy) * dt;
        kx += kvx * dt;
        ky += kvy * dt;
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
    private void shine(float amount, float x, float y) {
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
        return false;
    }

    private void face() {
        float go = steer * world.side;
        if (!hero.turnable() && !(hero.acting() && go < 0 && !hero.locked())) return;
        if (go < -0.1f || Math.abs(go) < 0.1f && combat.nearest(hero.x, hero.y) > 900 && combat.behind(hero.x, hero.y) < 620) about();
    }

    private void act(int a) {
        if (still()) return;
        if (a >= 5 && a <= 8 || a == 2) face();
        if (a == 9 && combat.energy >= 1 && kid.x * world.side < hero.x && hero.turnable()) about(); // 结印时要正对着他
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
    private void swap() {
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

    private void quake() {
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
    private void brushed(float x, float y, Strike s) {
        lull = 0.62f;
        guard = Math.max(guard, lull + 0.12f); // 天地慢着的时候碰不到他，免得刚躲开又撞在停住的刃上
        combat.riposte = 1.1f;
        hero.vigor = Math.min(Hero.VIGOR, hero.vigor + 18);
        combat.energy = Math.min(1, combat.energy + 0.06f);
        if (kid.open()) kid.unsettle(0.10f);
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
        if (kid.open()) kid.unsettle(0.08f);
        skim.haptic(3);
    }

    /** 袖刃出刃 */
    @Override
    public void slashed(int combo) {
        blades.cut(combo, hero.x, hero.y, hero);
        int n = combat.slash(combo, hero.x, hero.y);
        cue(Cue.SLASH, combo);
        float x0 = hero.x - (combo == 3 ? 210 : 40), x1 = hero.x + (combo == 2 ? 300 : 215);
        if (kid.swept(world.side > 0 ? x0 : -x1, world.side > 0 ? x1 : -x0, hero.y - 20, hero.y + 200, true)) n = Math.max(n, 1);
        if (n > 0) { // 打实了：攒回一点体力，越压上去打越撑得住
            hero.vigor = Math.min(Hero.VIGOR, hero.vigor + (hero.shattered ? 0 : combo == 3 ? 10 : 5));
            if (kid.open()) kid.unsettle(combo == 3 ? 0.09f : 0.035f);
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

    private float lockSimX, lockSimY;
    private Foe lockFoe;

    /**
     * 芥子战 1、2 技能智能索敌：只要目标在施法朝向（前方）且距离合法，即锁定其位置（优先本体，其次连珠伸手/小怪/可击飞弹珠与陀螺）。
     * 捉迷藏隐藏期间不泄露真身。
     */
    private boolean smartLock(float maxDx, float maxDy, float maxDist) {
        lockFoe = null;
        int s = world.side;
        float hx = hero.x, hy = hero.y + 96 * U;
        float best = 1e9f;
        boolean found = false;

        // 1. 优先锁定场上存活的敌方实体（含芥子本体 Foe.CORE）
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

        // 2. 连珠伸手：锁定从门洞伸出的手
        if (kid.act == Kid.PAIR && kid.holeB.open > 0.5f) {
            float tx = kid.holeB.x * s, ty = kid.holeB.y;
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx >= -40f && dx <= maxDx && Math.abs(dy) <= maxDy && dist <= maxDist) {
                lockSimX = tx;
                lockSimY = ty;
                return true;
            }
        }

        // 3. 敌方飞行弹珠与旋转陀螺（可借 1/2 技能回击打飞）
        for (Kid.Orb o : kid.orbs) {
            if (!o.live || o.mine) continue;
            float tx = o.x * s, ty = o.y;
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx < -20f || dx > maxDx || Math.abs(dy) > maxDy || dist > maxDist) continue;
            if (dist < best) {
                best = dist;
                lockSimX = tx;
                lockSimY = ty;
                found = true;
            }
        }
        for (Kid.Toy o : kid.toys) {
            if (!o.live || o.kind != Kid.TOP || o.mine) continue;
            float tx = o.x * s, ty = o.y + 42f;
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx < -20f || dx > maxDx || Math.abs(dy) > maxDy || dist > maxDist) continue;
            if (dist < best) {
                best = dist;
                lockSimX = tx;
                lockSimY = ty;
                found = true;
            }
        }
        return found;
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

    /** 芥子战里按敌人实时位置决定时空裂痕坐标（优先芥子本体，其次连珠伸手/场上敌方） */
    private void pickRiftTarget() {
        if (kid.open()) {
            riftRealX = kid.x;
            riftRealY = kid.y + 74;
            riftLocked = true;
            return;
        }
        if (kid.act == Kid.PAIR && kid.holeB.open > 0.5f) {
            riftRealX = kid.holeB.x;
            riftRealY = kid.holeB.y;
            riftLocked = true;
            return;
        }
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
    private void rites(float t) {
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
            if (kid.open()) kid.parried();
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
        souls = Math.max(god ? 1 : 0, souls - 1);
        lost++;
        lastHurt = s.name + (s == Kid.WAVE ? "·震波" : s == Kid.BRICK ? "·积木" : s == Kid.SPIN ? "·陀螺" : s == Kid.TRAIN ? "·火车" : "");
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
    }

    // ---------------------------------------------------------------- 「晦」

    @Override
    public float carved(float amount, boolean head, float x, float y, float away, int weight) {
        Kid n = kid;
        boolean tough = n.tough();
        float took = n.hurt(amount, head, away * world.side);
        if (took <= 0) return 0;
        if (hitRest <= 0) {
            cue(Cue.HIT, weight > 1 ? 1 : 0);
            hitRest = 0.06f;
            float rx = x * world.side;
            if (tough) { // 护着他的是一层珠子壳：叮的一声，荡开一圈，掉几粒玻璃屑
                motes.ring(rx, y, 40 + 12 * weight, 0.24f, 3.5f, 0, 0xB0D2E2FF);
                motes.burst(Motes.CHIP, rx, y, 2 + weight, 260, 60, 3, 0.40f, 0xFFEAF3FF, 0xFFB4C8FF);
                g0(rx, y, 0x70BFD4FF);
            } else { // 打实了：迸一把星子
                motes.ring(rx, y, 64 + 18 * weight, 0.28f, 5, 0, 0xD0FFF0C0);
                motes.burst(Motes.SPARK, rx, y, 5 + 3 * weight, 480, 0, 4, 0.32f, 0xFFFFF6D8, 0xFFFFC27A);
                motes.burst(Motes.GLOW, rx, y, weight, 200, 120, 4, 0.5f, 0xC0FFE6A0, 0xC0FFB8D0);
                g0(rx, y, 0xA0FFE6B0);
            }
        }
        if (head && weight > 1) lens.split(5);
        return took;
    }

    /** 命中那一下的亮点 */
    private void g0(float x, float y, int c) {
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

    private float mid, oy = 580, z;
    private int warms;
    /** 画面左右两边是世界里的哪儿 */
    float seenL, seenR;

    float real(float x) {
        return world.side > 0 ? x : width - x;
    }

    private void mirror(Gfx g) {
        if (world.side < 0) g.affine(-1, 0, 0, 1, width, 0);
    }

    private void zoomTo(Gfx g) {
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

    private void place() {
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

    void render(Gfx g) {
        float w = width, h = 720, ult = combat.ultAge;
        int side = world.side;
        place();
        warm(g);
        float dusk = Eclipse.dusk(ult), chest = hero.y + 88 * U, X = mid, Y = py(chest);
        boolean halted = Eclipse.halted(ult), outside = orb < 2.4f;
        body.soul.side = side;
        body.soul.warm = 1 - 0.6f * night;
        g.openLitLayer();
        g.save();
        if (outside) { // 从珠子外头看：整座院子缩在里头
            giant.outside(g, mesh, w, h, orb, kid.t);
            g.openLayer(0, false);
            g.save();
        }
        float tilt = roll + (2.4f * trauma * trauma * (M.noise(time * 23 + 37) - 0.5f)) * M.DEG, c = M.cos(tilt), s = M.sin(tilt), k0 = 1 + 0.30f * Math.abs(s), mx = w / 2, my = h * 0.62f;
        if (halted) g.openLayer(24, false);
        boolean soft = Lens.soft(lens.back);
        if (soft) g.openLayer(Gfx.LAYER_PAD, false);
        yard.sky(g, mesh, w, h, camX, camY, z, night); // 天不跟着歪：歪的是他手里的院子
        if (night > 0.01f && !outside) giant.sky(g, mesh, w, h, camX, camY, night * M.smooth(1.4f, 0.2f, act == BROKEN || act == END ? glass : 0));
        yard.planes(g, w, camX);
        g.save();
        g.affine(c * k0, s * k0, -s * k0, c * k0, mx - k0 * (c * mx - s * my), my - k0 * (s * mx + c * my));
        yard.street(g, w, camX, py(0), z, night);
        g.restore();
        if (soft) g.closeLayer(lens.back, 0, null, null);
        g.save();
        g.affine(c * k0, s * k0, -s * k0, c * k0, mx - k0 * (c * mx - s * my), my - k0 * (s * mx + c * my));
        stage.pour(g, mesh, w, h);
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
        yard.wash = M.mix(M.mix(0xFFFFFFFF, 0xFFA8AEE8, night), 0xFF4A4468, 0.6f * dusk);
        g.save();
        zoomTo(g);
        stage.clouds(g, land, mesh, left, right);
        yard.back(g, land, mesh, left, right, 0);
        stage.decor(g, land, mesh);
        yard.ground(g, land, mesh, left, right);
        stage.shadows(g, land, mesh);
        stage.under(g, land, mesh);
        yard.boards(g, land, mesh);
        stage.kid(g, land, mesh);
        if (!halted) actor(g);
        yard.front(g, land, mesh, left, right);
        stage.over(g, land, mesh);
        motes.draw(g, as, land, mesh);
        g.restore();
        g.restore();
        if (halted) {
            float palmX = px(tapX * side), palmY = py(tapY);
            float rx = M.clamp(px(riftRealX), -w * 0.05f, w * 1.05f);
            float ry = M.clamp(py(riftRealY), h * 0.10f, h * 0.90f);
            float dx = rx - X, dy = ry - Y;
            if (!riftLocked || M.hypot(dx, dy) < 48) {
                dx = side;
                dy = -0.22f;
            } else if (Math.abs(dy) < Math.abs(dx) * 0.14f) {
                dy = -Math.abs(dx) * 0.18f;
            }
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
        yard.drift(g, w, h, camX);
        yard.near(g, land, w, h);
        g.restore();
        if (outside) {
            g.restore();
            g.closeLayer(0, Paints.ORB, giant.orb(w, orb), null);
        }
        stage.glass(g, mesh, w, h);
        g.closeLayer(0, Paints.GRADE, grade(w, X, Y), as.noise);
        if (ult >= 0) eclipse.title(g, ult, w, h, safeLeft);
        stage.film(g, mesh, w, h);
        if (dark > 0.01f) g.rect(-4, -4, w + 4, h + 4, M.alpha(0xFF0A0612, dark));
        hud(g, w, h);
    }

    static final float ORB_Y = 372;

    /** 贴图头一回用要现传，趁登场一帧传一张，免得打到一半卡一下 */
    private void warm(Gfx g) {
        if (warms >= 11) return;
        Tex t = warms < 3 ? yard.tex(warms) : warms < 5 ? yard.p.sheet(warms - 3) : warms < 9 ? kid.body.p.sheet(warms - 5) : warms == 9 ? marbles.tex : shot;
        yard.image(g, t, 0, 0, 1, 1, -9, -9, -8, -8, 0x01FFFFFF, 0x01FFFFFF);
        warms++;
    }

    /** 他自己和身边的东西：时停的时候这一层不冻 */
    private void actor(Gfx g) {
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

    private void shadow(Gfx g) {
        float ground = world.groundBelow(hero.x, hero.y + 4);
        if (hero.y - ground > 900) return;
        float k = 1 - M.clamp((hero.y - ground) / 420, 0, 0.75f);
        mesh.begin(g).haze(view.sx(hero.x, 0) - 6, view.sy(ground, 0) + 3, 66 * k, 10 * k, M.alpha(0x90100A28, k));
        mesh.end();
    }

    private final float[] post = new float[37];

    /** 整屏收尾：黄昏暖一点，须弥冷一点 */
    private float[] grade(float w, float fx0, float fy0) {
        float[] u = post;
        lens.into(u, px(focusX * world.side), py(focusY), px(lens.waveX()), py(lens.waveY()), z);
        u[14] = 1e6f;
        int sea = M.mix(0xFF5A4A78, 0xFF2E3478, night), sun = M.mix(0xFFFFC890, 0xFFB8C0FF, night);
        for (int j = 0; j < 3; j++) {
            u[15 + j] = (sea >> 16 - j * 8 & 255) / 255f;
            u[18 + j] = (sun >> 16 - j * 8 & 255) / 255f;
        }
        u[21] = w * 0.5f;
        u[22] = time;
        u[23] = 0;
        u[24] = 0.30f + 0.12f * night; // 柔光
        u[25] = 0.30f + 0.10f * night; // 暗角
        float grey = 0;
        u[26] = Math.max(grey, dark * 0.5f);
        u[27] = 0.55f;
        u[28] = 0.62f;
        u[29] = 0.82f;
        u[30] = 1;
        u[31] = 1;
        u[32] = 1;
        u[33] = stage.white();
        return u;
    }

    // ================================================================ 界面

    private void hud(Gfx g, float w, float h) {
        if (act == RESULT) {
            stage.result(g, mesh, w, h);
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
        if (hints && !auto && hintAge < 9 && kid.stage == 0) { // 开头几秒：手怎么放
            float a = M.smooth(9, 7.6f, hintAge) * M.smooth(0, 0.5f, hintAge);
            g.text("左手拖动走动，往下拖下蹲、跳井", left, 690, 23, M.alpha(0xFFF2EEF6, a * 0.95f), Gfx.LEFT);
            arts.compass(g, w * 0.50f, 560, a, time);
            g.text("盾：按住格挡", buttonX(1) - 70, BUTTON_Y[1] + 22, 22, M.alpha(0xFFF6EEF8, a), Gfx.RIGHT);
            g.text("临身一瞬按下可弹开", buttonX(1) - 70, BUTTON_Y[1] + 52, 22, M.alpha(0xFFF6EEF8, a), Gfx.RIGHT);
        }
    }

    /** 名号、血、架势、正要出的招 */
    private void nemesis(Gfx g, float w) {
        Kid n = kid;
        float cx = w * 0.46f, half = Math.min(330, w * 0.20f), full = n.gates()[0], y = 40, now = M.clamp(n.hp / full, 0, 1), was = M.clamp(n.shown / full, 0, 1);
        g.text(n.title(), cx - half - 48, y + 13, 34, 0xFFF6EEFF, Gfx.CENTER);
        g.line(cx - half - 2, y, cx + half + 2, y, 13, 0xB0140C28);
        if (was > 0.002f) g.line(cx - half, y, cx - half + 2 * half * was, y, 7, 0xD0FFF0D8);
        int c0 = n.stage == 0 ? 0xFFE8A24A : 0xFF7A8CFF;
        if (now > 0.002f) {
            g.line(cx - half, y, cx - half + 2 * half * now, y, 7, c0);
            g.line(cx - half, y - 2, cx - half + 2 * half * now, y - 2, 2, M.mix(c0, -1, 0.55f));
        }
        float gate = cx - half + 2 * half * n.gates()[1] / full;
        g.line(gate - 3, y - 9, gate + 3, y + 9, 2.6f, n.stage >= 1 ? 0x80D8D0F0 : 0xFFFFF4E0);
        float r = 0.62f * half, q = Math.max(n.poise, n.broken), hot = M.smooth(0.55f, 1, q);
        g.line(cx - r, y + 16, cx + r, y + 16, 5, 0x90140C28);
        if (q > 0.01f) g.line(cx - r * q, y + 16, cx + r * q, y + 16, 3.4f + 2.6f * n.broken, M.alpha(n.broken > 0.02f ? M.mix(0xFFFFB070, -1, n.broken) : M.mix(0xFFB8A0D8, 0xFFFFC45A, hot), hot > 0.7f ? 0.75f + 0.25f * M.sin(time * 20) : 1));
        if (n.bare()) g.text(n.act == Kid.HELPLESS ? "最后一下" : "破绽", cx + half + 58, y + 12, 28, M.alpha(0xFFFFE8B0, 0.7f + 0.3f * M.sin(time * 16)), Gfx.CENTER);
        if (act != FIGHT) return;
        if (n.moveAge < 1.7f && !n.moves()[n.move].isEmpty()) {
            float a = M.smooth(0, 0.12f, n.moveAge) * M.smooth(1.7f, 1.2f, n.moveAge);
            g.text(n.moves()[n.move], cx + 2, 100, 38, M.alpha(0xA0100820, a), Gfx.CENTER);
            g.text(n.moves()[n.move], cx, 98, 38, M.alpha(0xFFFFD0A0, a), Gfx.CENTER);
        }
        String hint = n.hints()[n.move];
        float stay = n.act == Kid.PANIC ? 5 : 2.8f;
        if (n.moveAge < stay && !hint.isEmpty()) {
            float a = M.smooth(0.1f, 0.4f, n.moveAge) * M.smooth(stay, stay - 0.5f, n.moveAge) * (0.82f + 0.18f * M.sin(time * 12));
            g.text(hint, cx + 2, 144, 28, M.alpha(0xA0100820, a), Gfx.CENTER);
            g.text(hint, cx, 142, 28, M.alpha(0xFFF4EEFF, a), Gfx.CENTER);
        }
        if (n.act == Kid.PANIC) { // 裂到第几回了，点在那块地上头
            for (Yard.Block b : yard.blocks) {
                if (b.crack <= 0 || b.state != Yard.WHOLE || yard.lost[b.i]) continue;
                for (int i = 0; i < 3; i++) g.circle(px(b.mid()) + (i - 1) * 26, py(-70), 8, i < b.crack ? 0xFFFFE0A0 : 0x70FFFFFF);
            }
        }
    }

    // ================================================================ 机器人：照着危险的地方躲，找破绽打

    private float think, strikeWait, lazy;
    private int aimBlock = -1, flee;
    private float fled;

    private void drive(float dt) {
        float hx = hero.x * world.side, hy = hero.y, kx = kid.x, ky = kid.y, dx = kx - hx, dist = Math.abs(dx);
        think -= dt;
        strikeWait -= dt;
        warding = false;
        // 最急的一处危险
        int worst = -1;
        float soon = 0.62f;
        for (int i = 0; i < warned; i++) {
            int o = i * 5;
            if (hx + 46 < warns[o] || hx - 46 > warns[o + 1] || hy + 130 < warns[o + 2] || hy > warns[o + 3]) continue;
            if (warns[o + 4] > -0.15f && warns[o + 4] < soon) {
                soon = warns[o + 4];
                worst = o;
            }
        }
        for (Kid.Orb o : kid.orbs) { // 弹珠：到跟前砍回去
            if (!o.live || o.mine) continue;
            float d = o.x - hx, eta = Math.abs(d) / (Math.abs(o.vx) + 60);
            if (d * o.vx < 0 && Math.abs(o.y - hy - 60) < 150 && eta < 0.42f) {
                if (d * world.side < 0 && hero.turnable()) about();
                if (Math.abs(d) < 190 + Math.abs(o.vx) * 0.09f && strikeWait <= 0) {
                    act(5);
                    strikeWait = 0.10f;
                }
                if (eta < 0.10f && hero.grounded) hero.jump();
                steer = 0;
                return;
            }
        }
        if (worst >= 0) {
            float x0 = warns[worst], x1 = warns[worst + 1], top = warns[worst + 3];
            if (top <= 150) { // 贴地的：跳过去
                if (soon < 0.30f && hero.grounded) hero.jump();
                else if (soon < 0.25f && hero.vy < 60 && hy < 90) hero.jump();
                steer = Math.abs(dx) > 90 ? Math.signum(dx) * 0.4f : 0;
                return;
            }
            float l = hx - x0 + 60, r = x1 - hx + 60;
            if (think > 0.4f || flee == 0 || time - fled > 0.25f) flee = l < r && x0 > 90 || x1 > Yard.WIDE - 90 ? -1 : 1; // 认准一头跑，别来回掉头
            fled = time;
            boolean goL = flee < 0;
            steer = flee;
            float need = (goL ? l : r) / 640;
            if (need > soon - 0.05f && hero.nimble() && think <= 0) {
                dodge(goL ? -1 : 1);
                think = 0.22f;
            }
            return;
        }
        if (kid.act == Kid.PANIC && kid.finger >= 0 && kid.fingerBeat == 0) { // 引他往同一处弹
            if (aimBlock < 0 || yard.lost[aimBlock]) aimBlock = 3;
            float t = yard.blocks[aimBlock].mid() - hx;
            steer = Math.abs(t) > 40 ? Math.signum(t) : 0;
            return;
        }
        boolean chance = kid.bare() || kid.act == Kid.HOLD || kid.act == Kid.TILT;
        if (kid.act == Kid.HIDE && kid.hidden) {
            float t = yard.propX(kid.den) - hx;
            if (kid.t < 2.6f) {
                steer = 0;
                return;
            }
            steer = Math.abs(t) > 120 ? Math.signum(t) : 0;
            if (Math.abs(t) < 170 && strikeWait <= 0) {
                if (t * world.side < 0 && hero.turnable()) about();
                act(5);
                strikeWait = 0.3f;
            }
            return;
        }
        float want = chance ? 80 : kid.grounded && ky < 60 ? 150 : 420;
        if (kid.act == Kid.HELPLESS) want = 40;
        steer = dist > want + 40 ? Math.signum(dx) : dist < want - 130 ? -Math.signum(dx) : 0;
        if (kid.act == Kid.TILT && Math.abs(yard.tilt) > 0.08f) steer = -Math.signum(yard.tilt);
        if (steer != 0) { // 前头是空的就跳
            float a = hx + steer * 90;
            if (yard.floor(a, hy + 20) < -100 && hero.grounded) hero.jump();
            else if (!hero.grounded && hy < 40 && hero.vy < 0 && yard.floor(hx, hy + 10) < -100) hero.jump();
        }
        if (ky > hy + 150 && dist < 460 && think <= 0) {
            hero.jump();
            think = 0.34f;
        }
        if (strikeWait <= 0 && kid.open()) {
            if (dx * world.side < 0 && hero.turnable()) about();
            float level = Math.abs(ky + 60 - hy - 100);
            if (combat.energy >= 1 && kid.stage == 1 && dist < 900 && hero.grounded && kid.act != Kid.PANIC) act(9);
            else if (chance && dist < 520 && combat.ready(1) && level < 160) act(7);
            else if (dist < 480 && combat.ready(0) && level < 220) act(6);
            else if (dist < 520 && combat.ready(2) && chance) act(8);
            else if (level < 230 && dist < 1200) act(5);
            strikeWait = hero.near ? 0.09f : 0.20f + 0.25f * lazy;
        }
    }

    // ---------------------------------------------------------------- 看画面、自检用

    /** 跳过登场，机器人接手：1 一段 2 二段 3 转场 4 收场（冒烟测试用） */
    void jumpTo(int n) {
        act = FIGHT;
        cut = INTRO;
        kid.state = Kid.FIGHT;
        kid.met = true;
        kid.body.whole = -1;
        kid.begin(Kid.IDLE);
        kid.rest(0.6f);
        auto = god = true;
        if (n == 2 || n == 4) summon("two");
        if (n == 3) summon("shift");
        if (n == 4) finish();
    }

    void summon(String what) {
        if (what.startsWith("k")) { // k1..k10 这就出哪一招；k 后头两位是大类加小类
            kid.want = -1;
            int a = Integer.parseInt(what.substring(1));
            if (a >= 6 && kid.stage == 0) {
                kid.risen();
                night = 1;
                kid.body.bloom = 1;
            }
            kid.begin(a);
        } else if (what.startsWith("grow")) {
            kid.grown = what.charAt(4) - '0';
            kid.begin(Kid.GROW);
        } else if (what.equals("skip")) cut = INTRO;
        else if (what.equals("two")) {
            kid.stage = 1;
            kid.hp = kid.shown = kid.gates()[1];
            kid.risen();
            night = 1;
            kid.body.bloom = 1;
        } else if (what.startsWith("pour")) {
            kid.pourN = what.charAt(4) - '0';
        } else if (what.startsWith("hp")) kid.hp = Float.parseFloat(what.substring(2));
        else if (what.equals("half")) kid.hurtTo(kid.gates()[1] + 1);
        else if (what.equals("shift")) {
            kid.begin(Kid.IDLE);
            kid.shiftNow();
        } else if (what.equals("break")) breakOut(hero.x * world.side);
        else if (what.equals("end")) finish();
        else if (what.equals("idle")) {
            kid.begin(Kid.IDLE);
            kid.rest(99);
        } else if (what.startsWith("at")) leap(Float.parseFloat(what.substring(2)), 60);
        else if (what.startsWith("x")) kid.x = Float.parseFloat(what.substring(1));
        else if (what.equals("ult")) {
            combat.energy = 1;
            act(9);
        } else if (what.equals("down")) hero.down();
        else if (what.startsWith("do")) act(Integer.parseInt(what.substring(2)));
        else if (what.equals("bot")) auto = true;
        else if (what.equals("nobot")) auto = false;
        else if (what.startsWith("go")) {
            auto = false;
            steer = Float.parseFloat(what.substring(2));
        } else if (what.equals("jump")) hero.jump();
    }
}
