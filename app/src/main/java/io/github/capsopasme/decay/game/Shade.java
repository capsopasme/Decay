package io.github.capsopasme.decay.game;

/**
 * 「朔」：晦的壳碎了之后，剩下的才是它。月尽为晦，月生为朔。
 *
 * 身量和主角相仿，但快得多：平时绕着人忽左忽右，正面打它几乎不疼，飞过去的暗器还会被它让开；
 * 只有它出完一招、或者被借势弹开的那一小会儿露出破绽，才咬得动。全部用真实坐标推演。
 *
 * 掠影：空中先亮出刀线，它顺着线一闪而过；分身：四面都是它，只有头顶有光环的是真的，抢先打中就破；
 * 坠日：悬到头顶钉下来，砸碎脚下的朽石，震波贴地跑；归墟：一轮小黑日把人往里拽；
 * 还日：轮到它让时间停住，四面插满刀，只留一个缺口；无昼：天光全灭，只剩一小圈亮处在走，出了圈就被蚀。
 */
final class Shade extends Nemesis {
    static final float HP = 3800;
    static final float[] GATE = {HP, HP * 0.52f, 0};
    static final String NAME = "朔", LINE = "壳碎了，剩下的才是它";

    static final int ABSENT = 0, ARRIVE = 1, FIGHT = 2, RAGE = 3, FALL = 4;
    static final int STALK = 0, SLASH = 1, SPLIT = 2, PLUNGE = 3, MAW = 4, HALT = 5, NIGHT = 6, OPEN = 7;
    static final String[] MOVES = {"", "掠影", "分身", "坠日", "归墟", "还日", "无昼", ""};
    static final String[] HINTS = {"", "", "有光环的才是真身", "", "", "从缺口出去", "追着亮处走", ""};
    static final float ARRIVE_TIME = 3.6f, RAGE_TIME = 1.9f, FALL_TIME = 4.2f;

    /** 报给 Game 的时刻 */
    static final int BLINK = 0, CUT = 1, SLAM = 2, STONE = 3, BURST = 4, STASIS = 5, RESUME = 6, DARK = 7, DAWN = 8, STAGGER = 9, FURY = 10, DYING = 11, GIVE = 12, LAND = 13, DRAW = 14, PARRY = 15;

    interface Hooks {
        void omen(int what, float x, float y, float power);
    }

    private final Hooks hooks;
    private final Rng rng;

    int state = ABSENT, act = STALK;

    /** 每一招落在人身上的分量 */
    private static final Strike CUTS = Strike.of("掠影", 22, Strike.KNOCK), DARTS = Strike.of("掠影·连", 20, Strike.FLINCH), REAL = Strike.of("分身·真", 26, Strike.KNOCK), FAKE = Strike.of("分身·影", 11, Strike.FLINCH),
            FALLING = Strike.of("坠日", 34, Strike.LAUNCH), TREMOR = Strike.of("震波", 15, Strike.FLINCH), DRAG = Strike.of("归墟·刀", 18, Strike.FLINCH), CORE = Strike.dread("归墟·心", Strike.LAUNCH),
            BLOOM = Strike.of("归墟·炸", 24, Strike.KNOCK), CAGE = Strike.of("还日", 58, Strike.LAUNCH), LURK = Strike.of("无昼·刀", 20, Strike.KNOCK), GLOOM = Strike.blight("无昼·蚀", Strike.FLINCH);

    @Override
    String title() {
        return NAME;
    }

    @Override
    String line() {
        return LINE;
    }

    @Override
    String[] moves() {
        return MOVES;
    }

    @Override
    String[] hints() {
        return HINTS;
    }

    @Override
    float[] gates() {
        return GATE;
    }

    @Override
    boolean open() {
        return state == FIGHT;
    }

    @Override
    boolean winding() {
        if (act == SPLIT && images > 0 || act == PLUNGE && fallStep == 0) return true;
        for (Line l : lines) if (l.mode == 1) return true;
        return false;
    }

    @Override
    boolean tough() {
        return act != OPEN && act != SPLIT;
    }

    @Override
    float faceX() {
        return x;
    }

    @Override
    void bodies(Foe chest, Foe head, int side) {
        head.alive = false;
        chest.head = false;
        chest.alive = state == FIGHT && thin < 0.5f;
        chest.core = 74;
        chest.rx = 26;
        chest.ry = 84;
        chest.x = side * x;
        chest.y = y - 94;
    }

    /** 架势散了：整个人沉下去，比平常的破绽长得多 */
    @Override
    void collapse() {
        if (act == NIGHT || act == HALT && ringAge < 90) { // 天光没回来、刀还插着，收不住
            poise = 0.95f;
            broken = 0;
            return;
        }
        for (Line l : lines) if (l.mode == 1) l.mode = 0;
        if (mawAge < MAW_BURST) mawAge = 99;
        gliding = false;
        bareFor(2.4f);
        flash = 1;
    }

    /** 腰间那一点；脚尖在它下面 {@link #FOOT}，冠顶在上面约 56 */
    float x, y, vx, vy;
    static final float FOOT = 153;

    // ---------------------------------------------------------------- 身段

    /** 朝向 -1 左 1 右；整个人的倾角（画面方向，顺时针为正）；收成一条竖线的程度 */
    float face = -1, rot, thin, show = 1;
    private float wantFace = -1, wantRot, rotV;
    /** 抬着的那只手臂、手里那把刀的角度（刀尖方向，画面方向），刀显出来多少 */
    float arm, bladeRot, bladeShow, nod;
    private float wantArm, wantBlade, wantShow;
    /** 星瞳、吃痛的白闪、裂纹、怒意、散去 */
    float eye = 0.5f, flash, crack, rage, melt, heat;
    private float wantOpen = 0.5f;
    float haloX, haloY, haloSize = 1, haloShow = 1;
    /** 掌上那轮小黑日；慢半拍跟着手 */
    float orbX, orbY, orbShow = 1;
    /** 最近走过的路：袍摆沿着它拖在后面。一格一百二十分之一秒 */
    static final int PAST = 48;
    final float[] hx = new float[PAST], hy = new float[PAST], hr = new float[PAST];

    // ---------------------------------------------------------------- 位移

    private boolean gliding;
    private float gx0, gy0, gx1, gy1, gBow, gT, gTime;
    private float warp = -1, warpX, warpY;
    private float stepIn, evadeCd;
    /** 一闪而过留下的残影与光痕 */
    static final int TRACES = 10;
    final float[] sx0 = new float[TRACES], sy0 = new float[TRACES], sx1 = new float[TRACES], sy1 = new float[TRACES], sAge = new float[TRACES];
    private int nextTrace;

    // ---------------------------------------------------------------- 招式

    /** 一道刀线：先亮着，时辰一到顺着它斩过去 */
    static final class Line {
        float x0, y0, x1, y1, t, wind;
        /** 0 没有 1 亮着 2 正在斩 3 余痕 */
        int mode;
        boolean hit, ride;
        Strike strike;
    }

    static final int LINES = 12;
    final Line[] lines = new Line[LINES];
    static final float CUT_TIME = 0.10f, SCAR = 0.42f;

    /** 分身：第 real 个是真的 */
    static final int IMAGES = 6;
    int images, real;
    final float[] ix = new float[IMAGES], iy = new float[IMAGES];
    float splitX, splitY, splitOn;
    private boolean interrupted;

    /** 坠日的落点、阶段 */
    int fallStep;
    float dropX, dropTop;
    private boolean dropHit;
    static final int WAVES = 6;
    final float[] wx = new float[WAVES], wy = new float[WAVES], wd = new float[WAVES], wt = new float[WAVES];
    private int nextWave;

    /** 归墟 */
    float mawX, mawY, mawAge = 99;
    static final float MAW_FORM = 0.6f, MAW_PULL = 3.2f, MAW_BURST = 3.5f, MAW_END = 3.95f;
    private boolean mawHit;
    /** 此刻把人横着拽过去多快 */
    private float tug;

    /** 还日：时间还停着多久；一圈刀 */
    float stasis, ringX, ringY, ringAge = 99;
    int gap;
    static final int BLADES = 12;
    static final float RING = 310, RAISE = 0.62f, STILL = 1.35f, HOLD = 0.44f, FLY = 0.20f;
    private boolean ringHit;

    /** 无昼：亮处在哪儿、多大；暗到几分；在暗处待了多久 */
    float poolX, poolY, poolR, dark, chill;
    private int node, way = 1;
    private float nextCut;
    static final float NIGHT_TIME = 9.5f;
    /** 亮处绕着走的一圈落脚点（相对领域中心） */
    private static final float[] ROUTE = {-930, 0, -930, 330, -890, 610, -480, 590, 0, 660, 325, 720, 615, 640, 950, 420, 1090, 80, 780, 20, 540, 262, 0, -44, -540, 262};

    private float wait = 1.4f, rest;
    private int last = -1, done, count;
    private float struckAt = -1;

    Shade(long seed, Hooks hooks) {
        this.hooks = hooks;
        rng = new Rng(seed * 19 + 3);
        hp = shown = HP;
        for (int i = 0; i < LINES; i++) lines[i] = new Line();
        java.util.Arrays.fill(sAge, 9);
        java.util.Arrays.fill(wt, 9);
    }

    @Override
    boolean present() {
        return state != ABSENT;
    }

    @Override
    boolean fighting() {
        return state == ARRIVE || state == FIGHT || state == RAGE;
    }

    /** 此刻咬得动 */
    @Override
    boolean bare() {
        return state == FIGHT && act == OPEN;
    }

    float eyeX() {
        return x - 4 * face * -1 + 34 * M.sin(rot);
    }

    float eyeY() {
        return y + 36;
    }

    // ---------------------------------------------------------------- 出场

    void arrive() {
        state = ARRIVE;
        age = t = 0;
        stage = 0;
        hp = shown = HP;
        poise = broken = 0;
        x = World.ABYSS + 420;
        y = 640;
        clear();
        reset();
        act = STALK;
        melt = crack = flash = rage = heat = 0;
        show = haloShow = orbShow = 1;
        thin = 0;
        haloSize = 1;
        face = wantFace = -1;
        last = -1;
    }

    /** 主角重聚：从当前这一段重来 */
    @Override
    void retry() {
        if (state != FIGHT && state != RAGE) return;
        state = FIGHT;
        hp = shown = GATE[stage];
        poise = 0;
        clear();
        go(STALK);
        wait = 1.8f;
    }

    void leave() {
        state = ABSENT;
        clear();
    }

    /** 直接打到某一段、只出某一招（测试与预览用） */
    void skip(int at, int next) {
        arrive();
        state = FIGHT;
        met = true;
        stage = at;
        hp = shown = GATE[at];
        x = World.ABYSS - 480;
        y = 300;
        reset();
        go(STALK);
        wait = 0.5f;
        if (next < 0) wait = 0.5f;
        else if (next == 0) wait = 1e6f;
        else if (next == 8) {
            state = RAGE;
            age = 0;
        } else if (next == 9) {
            state = FALL;
            hp = age = 0;
        } else if (next == OPEN) bareFor(9);
        else if (next > 0) begin(next);
    }

    private void reset() {
        java.util.Arrays.fill(hx, x);
        java.util.Arrays.fill(hy, y);
        java.util.Arrays.fill(hr, rot);
        haloX = orbX = x;
        haloY = orbY = y;
        vx = vy = 0;
    }

    private void clear() {
        for (Line l : lines) l.mode = 0;
        images = 0;
        splitOn = 0;
        mawAge = ringAge = 99;
        stasis = dark = chill = 0;
        poolR = 0;
        gliding = false;
        warp = -1;
        thin = 0;
        java.util.Arrays.fill(wt, 9);
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, World world, Hero hero, Combat c) {
        if (state == ABSENT) return;
        float px = hero.x * world.side, py = hero.y;
        age += dt;
        t += dt;
        clock += dt;
        moveAge += dt;
        settle(dt);
        evadeCd -= dt;
        flash = M.approach(flash, 0, 11, dt);
        heat = M.approach(heat, 0, 3.5f, dt);
        shown = M.approach(shown, hp, flash > 0.1f ? 0.6f : 4, dt);
        for (int i = 0; i < TRACES; i++) sAge[i] += dt;
        wantFace = px > x ? 1 : -1;
        wantRot = 0;
        wantArm = 0.05f * M.sin(clock * 1.4f);
        wantBlade = face > 0 ? 2.5f : 0.64f;
        wantShow = 0;
        wantOpen = 0.5f + 0.06f * M.sin(clock * 1.7f);
        if (state == ARRIVE) arriving(dt);
        else if (state == RAGE) raging(dt);
        else if (state == FALL) falling(dt);
        else fight(dt, world, hero, c, px, py);
        if (state == ABSENT) return;
        move(dt, world);
        for (Line l : lines) stepLine(l, dt, world, hero, c, px, py);
        for (int i = 0; i < WAVES; i++) stepWave(i, dt, world, hero, c, px, py);
        stepMaw(dt, world, hero, c, px, py);
        stepRing(dt, world, hero, c);
        for (Line l : lines) // 刀顺着要走的那条线
            if (l.ride && (l.mode == 2 || l.mode == 1 && l.wind - l.t < 0.22f)) {
                wantBlade = (float) Math.atan2(l.y0 - l.y1, l.x1 - l.x0);
                wantShow = 1;
            }
        body(dt);
    }

    /** 身段都是一根根弹簧追过去 */
    private void body(float dt) {
        face = M.approach(face, wantFace, 16, dt);
        rotV += ((wantRot - rot) * 420 - rotV * 30) * dt;
        rot += rotV * dt;
        arm = M.approach(arm, wantArm, 15, dt);
        bladeRot = turn(bladeRot, wantBlade, 17, dt);
        bladeShow = M.approach(bladeShow, wantShow, wantShow > bladeShow ? 18 : 7, dt);
        eye = M.approach(eye, wantOpen, 10, dt);
        if (state != FALL) {
            rage = M.approach(rage, act == NIGHT || state == RAGE ? 1 : 0.5f * stage, 3, dt);
            crack = M.approach(crack, act == OPEN ? 0.85f : 0.10f + 0.28f * stage, act == OPEN ? 9 : 4, dt);
        }
        System.arraycopy(hx, 0, hx, 1, PAST - 1);
        System.arraycopy(hy, 0, hy, 1, PAST - 1);
        System.arraycopy(hr, 0, hr, 1, PAST - 1);
        hx[0] = x;
        hy[0] = y;
        hr[0] = rot;
        haloX = M.approach(haloX, x + 62 * M.sin(rot), 30, dt);
        haloY = M.approach(haloY, y + 62 * M.cos(rot), 30, dt);
        float ox = x + face * 34, oy = y + 32 + 3 * M.sin(clock * 2.1f);
        orbX = M.approach(orbX, ox, 13, dt);
        orbY = M.approach(orbY, oy, 13, dt);
    }

    static float turn(float a, float b, float rate, float dt) {
        float d = b - a;
        while (d > M.PI) d -= M.TAU;
        while (d < -M.PI) d += M.TAU;
        return b - d * (float) Math.exp(-rate * dt);
    }

    private boolean once(float at, float dt) {
        return age >= at && age - dt < at;
    }

    /** 从黑日正中落下来，不紧不慢 */
    private void arriving(float dt) {
        float k = met ? 0.5f : 1, u = M.clamp(age / (2.2f * k), 0, 1), e = 1 - (1 - u) * (1 - u) * (1 - u);
        x = M.lerp(World.ABYSS + 160, World.ABYSS - 330, e);
        y = M.lerp(1020, 215, e) + 6 * M.sin(clock * 1.2f);
        show = M.smooth(0, 0.35f, u);
        wantFace = -1;
        wantOpen = u < 0.8f ? 0.12f : 0.9f;
        wantArm = 0.10f;
        haloSize = 1 + 0.5f * (1 - e);
        if (once(2.25f * k, dt)) hooks.omen(LAND, x, y, 1);
        if (age > ARRIVE_TIME * k) {
            state = FIGHT;
            met = true;
            go(STALK);
            wait = 0.7f;
        }
    }

    /** 半条命去了：它不再端着 */
    private void raging(float dt) {
        float u = age / RAGE_TIME;
        glideTo(World.ABYSS, 560, 0.5f, 0, u < 0.05f && !gliding);
        wantOpen = u < 0.45f ? 0.03f : 1.2f;
        wantArm = u < 0.45f ? -0.6f : 0.9f;
        haloSize = M.approach(haloSize, u < 0.45f ? 0.6f : 1.5f, 9, dt);
        heat = Math.max(heat, 0.8f * u);
        if (once(RAGE_TIME * 0.45f, dt)) hooks.omen(FURY, x, y, 1);
        if (age >= RAGE_TIME) {
            state = FIGHT;
            begin(NIGHT);
        }
    }

    /** 它停下来，看了看自己的手，把掌上那轮黑日递还给你 */
    private void falling(float dt) {
        gliding = false;
        warp = -1;
        vx = M.approach(vx, 0, 4, dt);
        vy = M.approach(vy, 0, 4, dt);
        x += vx * dt;
        y += vy * dt - 10 * dt;
        thin = 0;
        crack = M.approach(crack, 1.2f, 2.4f, dt);
        wantArm = 0.35f * M.smooth(0.8f, 1.6f, age);
        wantOpen = 0.25f + 0.1f * M.sin(age * 23) * M.smooth(1.2f, 0.2f, age);
        haloShow = M.smooth(1.5f, 0.9f, age);
        haloSize = 1 + 0.8f * M.smooth(0.9f, 1.5f, age);
        melt = M.smooth(1.7f, 3.3f, age);
        rage = M.approach(rage, 0, 3, dt);
        if (once(0.02f, dt)) hooks.omen(DYING, x, y, 1);
        if (once(1.9f, dt)) hooks.omen(GIVE, orbX, orbY, 1);
        orbShow = M.smooth(1.95f, 1.85f, age);
        if (age > FALL_TIME) leave();
    }

    // ---------------------------------------------------------------- 位移

    /** 走一道弧过去；bow 是弧弯出去多少 */
    private void glideTo(float tx, float ty, float time, float bow, boolean start) {
        if (!start) return;
        gliding = true;
        gx0 = x;
        gy0 = y;
        gx1 = tx;
        gy1 = ty;
        gBow = bow;
        gT = 0;
        gTime = time;
    }

    /** 收成一线，下一刻已在别处 */
    private void blink(float tx, float ty) {
        gliding = false;
        warp = 0;
        warpX = tx;
        warpY = ty;
        hooks.omen(BLINK, x, y, 0);
    }

    private static final float WARP = 0.15f;

    private void move(float dt, World world) {
        float ox = x, oy = y;
        if (warp >= 0) {
            float was = warp;
            warp += dt;
            if (was < WARP * 0.45f && warp >= WARP * 0.45f) {
                trace(x, y, warpX, warpY);
                x = ox = warpX;
                y = oy = warpY;
                reset();
                hooks.omen(BLINK, x, y, 1);
            }
            thin = warp < WARP * 0.45f ? M.smooth(0, WARP * 0.45f, warp) : M.smooth(WARP, WARP * 0.45f, warp);
            if (warp >= WARP) {
                warp = -1;
                thin = 0;
            }
        } else if (gliding) {
            gT += dt;
            float u = M.clamp(gT / gTime, 0, 1), e = 1 - (1 - u) * (1 - u) * (1 - u), dx = gx1 - gx0, dy = gy1 - gy0, d = M.hypot(dx, dy) + 1, b = gBow * M.sin(M.PI * e);
            x = M.lerp(gx0, gx1, e) - dy / d * b;
            y = M.lerp(gy0, gy1, e) + dx / d * b;
            if (u >= 1) gliding = false;
        }
        if (state == FIGHT || state == RAGE) {
            vx = (x - ox) / Math.max(dt, 1e-4f);
            vy = (y - oy) / Math.max(dt, 1e-4f);
        }
        float speed = M.hypot(vx, vy);
        if (speed > 420 && warp < 0) { // 走得快就整个人顺着去势倾过去
            float lean = M.clamp(vx / 1500, -1, 1) * 1.15f;
            wantRot += lean;
        }
        if (x < World.ABYSS - 1700) x = World.ABYSS - 1700;
        if (x > World.ABYSS + 1700) x = World.ABYSS + 1700;
    }

    private void trace(float x0, float y0, float x1, float y1) {
        sx0[nextTrace] = x0;
        sy0[nextTrace] = y0;
        sx1[nextTrace] = x1;
        sy1[nextTrace] = y1;
        sAge[nextTrace] = 0;
        nextTrace = (nextTrace + 1) % TRACES;
    }

    /** 别站进石头里，也别飘出场去 */
    private float airY(World world, float ax, float ay) {
        float sim = ax * world.side;
        if (world.solid(sim, ay) != null || world.solid(sim, ay - FOOT * 0.8f) != null) ay = world.clear(sim, ay - FOOT * 0.8f) + FOOT + 30;
        return M.clamp(ay, 90, 1500);
    }

    // ---------------------------------------------------------------- 打斗

    private void go(int a) {
        act = a;
        t = 0;
        done = 0;
        if (a != STALK && a != OPEN) {
            move = a;
            moveAge = 0;
        }
    }

    /** 露出破绽 */
    private void bareFor(float seconds) {
        for (Line l : lines) if (l.mode == 1) l.mode = 0;
        images = 0;
        go(OPEN);
        rest = seconds;
        warp = -1;
        thin = 0;
        hooks.omen(STAGGER, x, y, seconds > 1.4f ? 1 : 0.5f);
    }

    private void stalk(float seconds) {
        go(STALK);
        wait = seconds;
        stepIn = 0.1f;
    }

    private void fight(float dt, World world, Hero hero, Combat c, float px, float py) {
        haloSize = M.approach(haloSize, act == OPEN ? 0.72f : 1 + 0.12f * stage, 6, dt);
        if (c.ultAge >= 0 && c.ultAge < Eclipse.FLOW + 0.4f) { // 他也会这一手：它停下来看着，不躲
            if (act != STALK) {
                clear();
                go(STALK);
            }
            wait = Math.max(wait, 0.9f);
            wantOpen = 1;
            if (!gliding && M.hypot(x - px, y - py - 90) > 520) glideTo(px + (x > px ? 380 : -380), py + 150, 1.1f, 30, true);
            return;
        }
        if (act != NIGHT) dark = M.approach(dark, 0, 5, dt);
        switch (act) {
            case STALK:
                prowl(dt, world, c, px, py);
                break;
            case SLASH:
                slash(dt, world, hero, px, py);
                break;
            case SPLIT:
                split(dt, world, px, py);
                break;
            case PLUNGE:
                plunge(dt, world, hero, c, px, py);
                break;
            case MAW:
                maw(world, hero, px, py);
                break;
            case HALT:
                halt(dt, px, py);
                break;
            case NIGHT:
                night(dt, world, hero, c, px, py);
                break;
            default: // 破绽：单膝似的沉下去，星瞳黯了，裂纹里透着光
                wantRot = -0.16f * face;
                wantArm = -0.75f;
                wantOpen = 0.10f;
                if (!gliding) y = M.approach(y, Math.max(hold(world), 60), 3, dt);
                if (t > rest) stalk(stage == 0 ? rng.range(0.9f, 1.4f) : rng.range(0.45f, 0.85f));
                break;
        }
    }

    /** 喘息的时候慢慢沉到落脚处上方，够得着打 */
    private float hold(World world) {
        float g = world.groundBelow(x * world.side, y);
        return g < -1200 ? y : g + FOOT + 6;
    }

    /** 绕着人忽左忽右；暗器飞过来就让开 */
    private void prowl(float dt, World world, Combat c, float px, float py) {
        stepIn -= dt;
        if (evadeCd <= 0 && threatened(c, world.side)) {
            evadeCd = stage == 0 ? 0.75f : 0.5f;
            float a = rng.range(0.3f, 2.8f), r = rng.range(330, 440);
            float tx = px + M.cos(a) * r, ty = airY(world, tx, py + 90 + M.sin(a) * r * 0.8f);
            blink(tx, ty);
            stepIn = 0.4f;
        } else if (stepIn <= 0 && warp < 0) {
            stepIn = rng.range(0.42f, 0.8f) * (stage == 0 ? 1 : 0.8f);
            float side = rng.next() < 0.62f ? Math.signum(px - x + 0.01f) : Math.signum(x - px + 0.01f); // 多半从头上越到另一边去
            float tx = px + side * rng.range(250, 430), ty = airY(world, tx, py + rng.range(110, 330));
            glideTo(tx, ty, rng.range(0.26f, 0.38f), rng.range(60, 170) * (tx > x ? 1 : -1), true);
        }
        if ((wait -= dt) <= 0 && warp < 0) next(px, py);
    }

    private boolean threatened(Combat c, int side) {
        for (Combat.Blade b : c.blades) {
            if (b.phase != Combat.Blade.FLY) continue;
            float bx = b.x * side, bv = b.vx * side;
            if (Math.abs(b.y - y) < 95 && (x - bx) * bv > 0 && Math.abs(x - bx) < 300) return true;
        }
        if (c.hatPhase == Combat.OUT && M.hypot(c.hatX * side - x, c.hatY - y) < 230) return true;
        return c.devourAge < Combat.DEVOUR_TIME && M.hypot(c.devourX * side - x, c.devourY - y) < 210;
    }

    private void next(float px, float py) {
        float[] odds = {0, 1.2f, 1.0f, 1.0f, stage == 0 ? 0.7f : 0.8f, stage == 0 ? 0 : 1.1f, stage == 0 ? 0 : 0.45f};
        float sum = 0;
        for (int i = 1; i < odds.length; i++) {
            if (i == last) odds[i] = 0;
            sum += odds[i];
        }
        float pick = rng.next() * sum;
        int a = 1;
        while (a < odds.length - 1 && (pick -= odds[a]) > 0) a++;
        begin(a);
    }

    private void begin(int a) {
        last = a;
        go(a);
        interrupted = false;
        fallStep = 0;
        nextCut = 0;
    }

    // ---- 掠影

    private Line line(float x0, float y0, float x1, float y1, float wind, Strike strike, boolean ride) {
        Line best = lines[0];
        for (Line l : lines) if (l.mode == 0) {
            best = l;
            break;
        }
        best.x0 = x0;
        best.y0 = y0;
        best.x1 = x1;
        best.y1 = y1;
        best.t = 0;
        best.wind = wind;
        best.mode = 1;
        best.hit = false;
        best.ride = ride;
        best.strike = strike;
        hooks.omen(DRAW, (x0 + x1) / 2, (y0 + y1) / 2, 0);
        return best;
    }

    /** 穿过人那一点的一条线，角度 a（世界方向） */
    private Line across(float px, float py, float a, float wind, Strike strike, boolean ride) {
        float c = M.cos(a), s = M.sin(a), back = 400, on = 400;
        return line(px - c * back, py - s * back, px + c * on, py + s * on, wind, strike, ride);
    }

    private float lastAngle;

    /** 每一刀换一个角度：横的、斜的、竖的，和上一刀错开 */
    private float angle() {
        float a = lastAngle;
        for (int i = 0; i < 6 && Math.abs(M.sin(a - lastAngle)) < 0.5f; i++) a = rng.range(-0.95f, 0.95f) + (rng.next() < 0.5f ? M.PI : 0);
        lastAngle = a;
        return a;
    }

    private void slash(float dt, World world, Hero hero, float px, float py) {
        count = stage == 0 ? 3 : 5;
        float lead = hero.vx * world.side * 0.10f, cy = py + 78;
        wantShow = 1;
        wantOpen = 0.9f;
        if (stage == 0) { // 一刀一刀来
            float gap = 0.62f;
            if (done < count && t >= done * gap) {
                Line l = across(px + lead, cy, angle(), done == 0 ? 0.50f : 0.40f, CUTS, true);
                blink(l.x0, l.y0);
                done++;
            }
            if (done >= count && t > (count - 1) * gap + 0.40f + 0.30f) bareFor(1.0f);
        } else { // 五道线先一口气亮出来，再依次斩过去
            if (done < count && t >= done * 0.13f) {
                Line l = across(px + lead * (0.6f + done * 0.5f) + rng.range(-30, 30), cy + rng.range(-20, 20), angle(), 0.72f + done * 0.05f, DARTS, true);
                if (done == 0) blink(l.x0, l.y0);
                done++;
            }
            if (done >= count && t > (count - 1) * 0.18f + 0.72f + 0.34f) bareFor(0.95f);
        }
    }

    /** 从 (ax,ay) 到 (bx,by) 扫过去，碰没碰到人 */
    private boolean cut(Hero h, Combat c, World world, float ax, float ay, float bx, float by, float wide, Strike s) {
        boolean landed = sweep(h, c, world, ax, ay, bx, by, wide, s);
        if (landed && c.touched == Combat.PARRIED) parried();
        return landed;
    }

    private void stepLine(Line l, float dt, World world, Hero h, Combat c, float px, float py) {
        if (l.mode == 0) return;
        float was = l.t;
        l.t += dt;
        if (l.mode == 1) {
            if (l.ride && state == FIGHT && l.wind - l.t < 0.16f && warp < 0 && M.hypot(x - l.x0, y - l.y0) > 8 && !gliding) blink(l.x0, l.y0);
            if (l.t >= l.wind) {
                l.mode = 2;
                l.t = 0;
                if (l.ride) {
                    warp = -1;
                    thin = 0;
                    x = l.x0;
                    y = l.y0;
                    reset();
                    glideTo(l.x1, l.y1, CUT_TIME * 1.5f, 0, true);
                    wantFace = face = l.x1 > l.x0 ? 1 : -1;
                }
                hooks.omen(CUT, px, py + 70, l.strike.cost / 30);
            }
        } else if (l.mode == 2) {
            float a = M.clamp((was) / CUT_TIME, 0, 1), b = M.clamp(l.t / CUT_TIME, 0, 1);
            if (!l.hit) l.hit = cut(h, c, world, M.lerp(l.x0, l.x1, a), M.lerp(l.y0, l.y1, a), M.lerp(l.x0, l.x1, b), M.lerp(l.y0, l.y1, b), 36, l.strike);
            if (l.t >= CUT_TIME) {
                l.mode = 3;
                l.t = 0;
            }
        } else if (l.t > SCAR) {
            l.mode = 0;
        }
    }

    // ---- 分身

    static final float SPLIT_WIND = 1.15f;

    private void split(float dt, World world, float px, float py) {
        float wind = stage == 0 ? SPLIT_WIND : 0.95f;
        if (t - dt <= 0) {
            images = stage == 0 ? 4 : 6;
            real = rng.below(images);
            splitX = px;
            splitY = py + 80;
            splitOn = 0;
            blink(splitX, splitY + 300);
        }
        splitOn = M.approach(splitOn, 1, 12, dt);
        if (t < wind * 0.72f) { // 前大半程还跟着人转
            splitX = M.approach(splitX, px, 7, dt);
            splitY = M.approach(splitY, py + 80, 7, dt);
        }
        float spin = 0.5f * M.PI / images + 0.5f * t * (stage == 0 ? 1 : 1.5f);
        if (images > 0 && t < wind) {
            for (int i = 0; i < images; i++) {
                float a = spin + i * M.TAU / images;
                ix[i] = splitX + M.cos(a) * 300;
                iy[i] = splitY + M.sin(a) * 235;
            }
            if (warp < 0 || warp > WARP * 0.45f) {
                x = ix[real];
                y = iy[real];
            } else {
                warpX = ix[real];
                warpY = iy[real];
            }
            wantArm = 0.9f * M.smooth(0.2f, 0.8f, t / wind);
            wantShow = 1;
            wantOpen = 1;
        } else if (images > 0) { // 一齐扑进来
            for (int i = 0; i < images; i++) {
                Line l = line(ix[i], iy[i], 2 * splitX - ix[i], 2 * splitY - iy[i], 0.0f, i == real ? REAL : FAKE, false);
                l.t = 0;
            }
            float tx = 2 * splitX - ix[real], ty = airY(world, tx, 2 * splitY - iy[real]);
            glideTo(tx, ty, 0.2f, 0, true);
            images = 0;
        }
        if (images == 0 && t > wind + 0.35f) bareFor(0.85f);
    }

    // ---- 坠日

    private void plunge(float dt, World world, Hero hero, Combat c, float px, float py) {
        float follow = follow(), lock = LOCK;
        wantOpen = 1;
        if (fallStep == 0) { // 悬到头顶
            if (t - dt <= 0) {
                dropX = px;
                blink(px, py + 560);
            }
            if (t < follow) dropX = M.approach(dropX, px + hero.vx * world.side * 0.05f, 13, dt);
            dropTop = M.approach(dropTop, py, 12, dt);
            if (warp < 0) {
                x = M.approach(x, dropX, 20, dt);
                y = M.approach(y, py + 520 + 50 * M.smooth(follow, follow + lock, t), 10, dt);
            } else {
                warpX = dropX;
            }
            wantArm = -0.5f;
            if (t > follow + lock) {
                fallStep = 1;
                t = 0;
                dropHit = false;
                x = dropX;
                hooks.omen(CUT, x, y, 0.8f);
            }
        } else { // 足尖朝下，钉下来
            float was = y;
            gliding = false;
            y -= (3000 + 5200 * t) * dt;
            wantRot = 0;
            if (!dropHit) dropHit = cut(hero, c, world, x, was - FOOT, x, y - FOOT, 42, FALLING);
            if (act != PLUNGE) return; // 被弹开了
            World.Mass m = world.under(x * world.side, was - FOOT + 4);
            if (m != null && m.topAt(x) >= y - FOOT) {
                if (m.kind == World.ROT) { // 朽石一踩就碎，接着往下坠
                    m.gone = 0;
                    hooks.omen(STONE, x, m.topAt(x), 1);
                } else {
                    y = m.topAt(x) + FOOT;
                    hooks.omen(SLAM, x, y - FOOT, 1);
                    trace(x, y + 500, x, y);
                    for (int s = -1; s <= 1; s += 2) wave(x + s * 30, y - FOOT, s);
                    land();
                }
            } else if (y < World.DEEP) { // 底下是空的：它也从天上落回来
                y += World.FOLD;
                reset();
                if (++done > 1) land();
            }
        }
    }

    static final float LOCK = 0.24f;

    /** 悬在头顶跟着人走多久，之后落点就定死了 */
    float follow() {
        return stage == 0 ? 0.62f : 0.48f;
    }

    private void land() {
        if (stage > 0 && count != -7) { // 后一段连着来两次
            count = -7;
            fallStep = 0;
            t = 0;
            blink(dropX, y + 400);
            t = 1e-4f;
            return;
        }
        count = 0;
        bareFor(stage == 0 ? 1.15f : 1.0f);
    }

    private void wave(float x0, float y0, float dir) {
        wx[nextWave] = x0;
        wy[nextWave] = y0;
        wd[nextWave] = dir;
        wt[nextWave] = 0;
        nextWave = (nextWave + 1) % WAVES;
    }

    static final float WAVE_TIME = 0.62f;

    private void stepWave(int i, float dt, World world, Hero h, Combat c, float px, float py) {
        if (wt[i] >= WAVE_TIME) return;
        wt[i] += dt;
        wx[i] += wd[i] * 860 * dt;
        float g = world.groundBelow(wx[i] * world.side, wy[i] + 50);
        if (g < wy[i] - 60) {
            wt[i] = 9; // 到了崖边就散了
            return;
        }
        wy[i] = g;
        if (Math.abs(px - wx[i]) < 34 && py < g + 56 && py > g - 30) {
            if (c.wound(h.x, g + 30, TREMOR)) wt[i] = 9;
        }
    }

    // ---- 归墟

    private void maw(World world, Hero hero, float px, float py) {
        if (mawAge > 90 && t < 0.1f) {
            float dir = px < World.ABYSS ? 1 : -1;
            mawX = M.clamp(px + dir * rng.range(240, 330), World.ABYSS - 1250, World.ABYSS + 1250);
            mawY = Math.max(py + 190, world.clear(mawX * world.side, py + 190) + 110);
            mawAge = 0;
            mawHit = false;
            blink(mawX, mawY + 190);
        }
        wantArm = mawAge < MAW_BURST ? 1.0f : -0.4f;
        wantOpen = 0.9f;
        // 一边拽，一边还有刀
        float[] when = stage == 0 ? new float[]{1.3f, 2.4f} : new float[]{1.0f, 1.8f, 2.6f};
        if (done < when.length && mawAge > when[done] && mawAge < MAW_PULL) {
            across(px + hero.vx * world.side * 0.12f + tug * 0.42f, py + 78, angle(), 0.50f, DRAG, false);
            done++;
        }
        if (mawAge > MAW_END) bareFor(1.0f);
    }

    private void stepMaw(float dt, World world, Hero h, Combat c, float px, float py) {
        if (mawAge > MAW_END + 0.5f) return;
        mawAge += dt;
        tug = 0;
        float dx = mawX - px, dy = mawY - (py + 74), d = M.hypot(dx, dy) + 1;
        if (mawAge > MAW_FORM && mawAge < MAW_PULL) {
            float pull = 390 * M.smooth(860, 120, d) * M.smooth(MAW_FORM, MAW_FORM + 0.5f, mawAge) * (h.state == Hero.GUARD && h.grounded ? 0.35f : 1); // 架住了，拽得动的就少
            if (c.ultAge < 0 && !h.locked()) {
                tug = dx / d * pull;
                float nx = h.x + dx / d * pull * dt * world.side;
                if (world.solid(nx, h.y + 30) == null && world.solid(nx, h.y + 90) == null) h.x = world.inside(nx);
                if (!h.grounded) h.y += dy / d * pull * 0.8f * dt;
            }
            if (d < 62 && !mawHit) mawHit = c.wound(h.x + 30 * M.sign(dx * world.side), mawY, CORE);
            if (d > 200) mawHit = false;
        }
        if (mawAge >= MAW_BURST && mawAge - dt < MAW_BURST) hooks.omen(BURST, mawX, mawY, 1);
        if (!mawHit) mawHit = ring(h, c, world, mawX, mawY, burstR(), 46, BLOOM);
    }

    /** 炸开的那一圈此刻多大 */
    float burstR() {
        float u = (mawAge - MAW_BURST) / 0.30f;
        return u <= 0 || u > 1 ? 0 : 340 * (1 - (1 - u) * (1 - u));
    }

    // ---- 还日

    private void halt(float dt, float px, float py) {
        if (t - dt <= 0) blink(px + (px < World.ABYSS ? 330 : -330), py + 240);
        wantArm = 0.8f;
        wantOpen = 1.2f;
        if (ringAge > 90 && t >= RAISE) { // 时间停住：人动不了，刀一把一把插到四周
            ringAge = 0;
            ringX = px;
            ringY = py + 76;
            ringHit = false;
            stasis = STILL;
            int[] ways = {0, 0, 1, 5, 6, 6};
            gap = ways[rng.below(6)];
            hooks.omen(STASIS, x, y, 1);
        }
        if (ringAge < 90 && ringAge > STILL + HOLD + FLY + 0.15f) {
            ringAge = 99;
            bareFor(1.35f);
        }
    }

    /** 第 i 把刀不在，是缺口 */
    boolean missing(int i) {
        int d = Math.floorMod(i - gap, BLADES);
        return d <= 1 || d == BLADES - 1;
    }

    private void stepRing(float dt, World world, Hero h, Combat c) {
        if (ringAge > 90) return;
        ringAge += dt;
        if (stasis > 0 && (stasis -= dt) <= 0) hooks.omen(RESUME, x, y, 1);
        float u = (ringAge - STILL - HOLD) / FLY;
        if (u < 0 || u > 1.05f) return;
        if (u * FLY < dt * 1.5f) hooks.omen(CUT, ringX, ringY, 1);
        float was = Math.max(0, u - dt / FLY);
        for (int i = 0; i < BLADES && !ringHit; i++) {
            if (missing(i)) continue;
            float a = i * M.TAU / BLADES, r0 = M.lerp(RING, -60, was * was), r1 = M.lerp(RING, -60, u * u);
            ringHit = cut(h, c, world, ringX + M.cos(a) * (r0 - 60), ringY + M.sin(a) * (r0 - 60), ringX + M.cos(a) * (r1 - 90), ringY + M.sin(a) * (r1 - 90), 26, CAGE);
        }
    }

    // ---- 无昼

    private void night(float dt, World world, Hero hero, Combat c, float px, float py) {
        if (t - dt <= 0) {
            float best = 1e9f;
            for (int i = 0; i < ROUTE.length / 2; i++) {
                float d = M.hypot(World.ABYSS + ROUTE[i * 2] - px, ROUTE[i * 2 + 1] - py);
                if (d < best) {
                    best = d;
                    node = i;
                }
            }
            way = rng.next() < 0.5f ? 1 : -1;
            poolX = px;
            poolY = py + 80;
            chill = 0;
            nextCut = 2.6f;
            blink(World.ABYSS, 620);
            hooks.omen(DARK, x, y, 1);
        }
        float in = M.smooth(0.2f, 1.3f, t), out = M.smooth(NIGHT_TIME - 0.1f, NIGHT_TIME + 0.35f, t);
        dark = in * (1 - out);
        poolR = M.lerp(620, 205 - 25 * M.smooth(2, NIGHT_TIME, t), in);
        wantArm = 0.9f;
        wantOpen = 1.2f;
        if (t > 1.5f && t < NIGHT_TIME) { // 亮处绕着落脚点一个接一个地走
            float tx = World.ABYSS + ROUTE[node * 2], ty = ROUTE[node * 2 + 1] + 84, dx = tx - poolX, dy = ty - poolY, d = M.hypot(dx, dy), go = (t < 2.5f ? 140 : 236) * dt;
            if (d < go + 4) node = Math.floorMod(node + way, ROUTE.length / 2);
            else {
                poolX += dx / d * go;
                poolY += dy / d * go;
            }
            boolean lost = M.hypot(px - poolX, py + 74 - poolY) > poolR + 12;
            chill = lost ? chill + dt : Math.max(0, chill - 2.2f * dt);
            if (chill > 1.1f) {
                chill = 0.15f;
                c.wound(hero.x, py + 74, GLOOM);
            }
            if (t > nextCut && t < NIGHT_TIME - 0.9f) {
                nextCut += rng.range(1.5f, 2.1f);
                Line l = across(px + hero.vx * world.side * 0.12f, py + 78, angle(), 0.62f, LURK, true);
                blink(l.x0, l.y0);
            }
        } else {
            chill = Math.max(0, chill - dt);
        }
        if (t >= NIGHT_TIME + 0.35f) {
            dark = 0;
            hooks.omen(DAWN, x, y, 1);
            glideTo(M.clamp(px + (px < World.ABYSS ? 300 : -300), World.ABYSS - 1400, World.ABYSS + 1400), py + 170, 0.35f, 40, true);
            bareFor(2.0f);
        }
    }

    // ---------------------------------------------------------------- 挨打

    @Override
    void parried() {
        if (state != FIGHT || act == OPEN) return;
        hooks.omen(PARRY, x, y, 1);
        flash = 0.8f;
        images = 0;
        if (act != NIGHT && act != MAW) { // 势被弹散，这一招作废
            gliding = false;
            bareFor(1.15f);
        }
        hit(70, 1);
        unsettle(0.26f);
    }

    /** @return 实际掉了多少血；没破绽时只是蹭破点皮 */
    @Override
    float hurt(float amount, boolean head, float away) {
        if (state != FIGHT || clock == struckAt) return 0;
        struckAt = clock;
        float k = act == OPEN ? 1.15f : 0.20f;
        if (amount >= 800) { // 蚀日
            k = 1;
            amount = 480;
        } else if (act == SPLIT && images > 0 && t > 0.18f) { // 抢在出手之前打中了真身
            k = 1.3f;
            interrupted = true;
        }
        float took = hit(amount * k, k > 0.5f ? 1 : 0.35f);
        if (act == OPEN) x += away * Math.min(16, amount * 0.16f);
        rotV += away * 5 * Math.min(1, amount / 50) * (k > 0.5f ? 1 : 0.3f);
        if (interrupted && state == FIGHT && act == SPLIT) bareFor(1.7f);
        if (state == FIGHT && amount < 400) unsettle(amount / (act == OPEN ? 1500 : 1100));
        return took;
    }

    private float hit(float amount, float bright) {
        float was = hp, gate = GATE[stage + 1];
        hp = Math.max(gate, hp - amount);
        flash = Math.max(flash, M.clamp(0.10f + amount / 130, 0, 0.9f) * bright);
        if (hp <= gate) {
            poise = 0;
            clear();
            age = t = 0;
            act = STALK;
            if (++stage >= 2) {
                stage = 1;
                state = FALL;
            } else {
                state = RAGE;
            }
        }
        return was - hp;
    }
}
