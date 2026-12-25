package io.github.capsopasme.decay.game;

/**
 * 蚀顶的主人「晦」：断晷之后，日头落进它眼里，就再没有走过。主角的黑日是从它身上剜走的一块，
 * 所以时停冻得住天地，冻不住它。
 *
 * 全部用真实坐标推演（天地不动，主角转身与它无关），只在和主角、招式打交道时按 {@link World#side} 换算。
 * 每一招都先亮出落点再出手，各有各的躲法：
 *
 * 裁：长刃横斩，低的跳、高的滑；坠针：长刃悬到头顶，定住的一瞬走开；星坠：黑日一颗颗砸下来，别停步；
 * 合抱：双镰自两侧合拢，跳起来，或者干脆贴到它怀里；一线：目光犁过地面，跳过去，身后的裂口随后喷发；
 * 曝：星瞳大睁，光照到哪儿伤到哪儿，躲到碑影里去。
 */
final class Boss extends Nemesis {
    /** 场地：正中、左右能走到的边、再远就算离开了 */
    static final float HOME = 31100, LEFT = 30020, RIGHT = 32180, OUT_L = 28420, OUT_R = 33900;
    /** 以下都是相对脚下的高度：眼、胸口 */
    static final float EYE = 515, CHEST = 230;
    static final float HP = 9000;
    /** 三段各自的上限 */
    static final float[] GATE = {HP, HP * 0.67f, HP * 0.34f, 0};
    static final String NAME = "晦", LINE = "它认得你身上那轮黑日";

    static final int SLEEP = 0, WAKE = 1, FIGHT = 2, BREAK = 3, FALL = 4, GONE = 5;
    /** 壳碎尽了，只剩眼里那轮黑日还悬着；接着它把人吞进领域，外头就空了 */
    static final int SPENT = 6, HOLLOW = 7;
    static final int REST = 0, SWEEP = 1, PIN = 2, ORBS = 3, EMBRACE = 4, LANCE = 5, GLARE = 6, WEARY = 7;
    static final String[] MOVES = {"", "裁", "坠针", "星坠", "合抱", "一线", "曝", ""};
    static final String[] HINTS = {"", "", "", "", "", "", "躲进碑影", ""};
    static final float WAKE_TIME = 5.4f, AGAIN_TIME = 2.2f, BREAK_TIME = 1.9f, FALL_TIME = 7.2f;
    static final float GLARE_WIND = 2.3f, GLARE_HOLD = 1.5f;

    /** 报给 Game 的时刻：黑日到位、星瞳点亮、成形、出刃、砸地、喷发、合拢、睁眼、裂开、归天、咽气 */
    static final int ARRIVE = 0, LIGHT = 1, FORM = 2, CUT = 3, SLAM = 4, BLAST = 5, CLASP = 6, OPEN = 7, SHED = 8, RELEASE = 9, DYING = 10, SHINE = 11;

    interface Hooks {
        /** 坐标是真实坐标 */
        void toll(int what, float x, float y, float power);
    }

    private final Hooks hooks;
    private final Rng rng;

    int state = SLEEP, act = REST;
    float x = HOME, y, vx, floor = 2000;
    /** 上一次离场之后，要先走远了才会再来 */
    boolean beaten;
    private boolean away = true;

    /** 每一招落在人身上的分量 */
    private static final Strike CLEAVE = Strike.of("裁", 28, Strike.KNOCK), NAIL = Strike.of("坠针", 30, Strike.LAUNCH), STARFALL = Strike.of("星坠", 22, Strike.KNOCK),
            HUG = Strike.of("合抱", 36, Strike.LAUNCH), GAZE = Strike.of("一线", 28, Strike.KNOCK), VENT = Strike.of("裂口", 15, Strike.FLINCH), SCORCH = Strike.dread("曝", Strike.KNOCK);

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
    boolean bare() {
        return state == FIGHT && act == WEARY;
    }

    /** 刀正悬着、手臂正张开的时候 */
    @Override
    boolean winding() {
        return act == EMBRACE && t < GATHER * quick() || act == GLARE && t < GLARE_WIND || act == LANCE && t < SQUINT * quick() || edges[0].mode == Edge.AIM || edges[1].mode == Edge.AIM;
    }

    @Override
    float faceX() {
        return eyeX();
    }

    @Override
    void bodies(Foe chest, Foe head, int side) {
        for (int i = 0; i < 2; i++) {
            Foe d = i == 0 ? chest : head;
            d.head = i == 1;
            d.core = CHEST;
            d.rx = d.head ? 44 : 116; // 躯干连着下摆那一圈，贴上去就砍得到
            d.ry = d.head ? 58 : 196;
            d.alive = open();
            d.x = side * (d.head ? eyeX() : x);
            d.y = d.head ? eyeY() - CHEST : floor;
        }
    }

    /** 一口气没上来：架势散了，头垂下去 */
    @Override
    void collapse() {
        if (act == GLARE || act == EMBRACE) { // 这两招收不住，势先记着
            poise = 0.95f;
            broken = 0;
            return;
        }
        clear();
        weary(2.2f);
        stir = 1;
        flash = 1;
    }

    // ---------------------------------------------------------------- 身段（弹簧追着目标走，画的时候直接取用）

    static final int A_L1 = 0, A_L2 = 1, A_R1 = 2, A_R2 = 3, LEAN = 4, NOD = 5, TURN = 6, BOB = 7, HALO = 8, ROLL = 9, HALO_SIZE = 10, WIDE = 11, JOINTS = 12;
    final float[] pose = new float[JOINTS], poseV = new float[JOINTS], want = new float[JOINTS];
    private float stiff = 60;
    /** 星瞳睁多大、看向哪儿（屏幕方向）、怒意、外壳的裂纹、吃痛的白闪、散去的程度、从眼睛往外显形的程度 */
    float open, lookX, lookY, rage, crack, flash, melt = 1, reveal, heat;
    private float wantOpen;
    /** 袍子被拖着走：从肩到摆，一节比一节慢 */
    final float[] lag = new float[7];
    float stir, spin;
    /** 天色压下来的程度；日头挪到它头上的程度 */
    float night, sun;

    /** 一把长刃 */
    static final class Edge {
        static final int REST = 0, AIM = 1, FLY = 2, HANG = 3, FALL = 4, STUCK = 5;
        int mode;
        /** rot 是刀尖的指向（屏幕方向，y 向下），x、y 是刀身正中 */
        float x, y, rot, vx, vy, t, glint, dir, fade = 1;
        boolean high, hit;
        final float[] past = new float[24];
        int marks;
    }

    final Edge[] edges = {new Edge(), new Edge()};
    static final float HALF = 296;
    private int turn, dealt;

    /** 八颗黑日：绕身而行，出招时一颗颗离开轨道 */
    static final class Orb {
        static final int ORBIT = 0, CHARGE = 1, FLY = 2, BOOM = 3, HIDE = 4;
        int mode;
        float a, r, size, tilt, speed, x, y, depth, t, fromX, fromY, toX, toY, show;
    }

    final Orb[] orbs = new Orb[8];

    /** 一线：光点此刻落在哪儿、往哪边走；犁过的地方随后喷发 */
    float beamX, beamFrom, beamDir, beamOn;
    static final int VENTS = 26;
    final float[] ventX = new float[VENTS], ventT = new float[VENTS];
    private int nextVent;
    static final float VENT_WAIT = 0.44f, VENT_TIME = 0.42f;
    /** 合抱：两道弧光离身子多远；小于 0 表示没有 */
    float clasp = -1;
    private boolean claspHit;
    /** 曝的光有多亮 */
    float glare;
    /** 能挡光的碑：横坐标、碑顶离地多高 */
    final float[] stoneX = new float[8], stoneTop = new float[8];
    int stones;

    private float rest = 1, jerk;
    private int last = -1, spree;

    Boss(long seed, World world, Hooks hooks) {
        this.hooks = hooks;
        rng = new Rng(seed * 13 + 9);
        hp = shown = HP;
        for (int i = 0; i < orbs.length; i++) {
            Orb o = orbs[i] = new Orb();
            o.a = i * 2.399f;
            o.r = 190 + 46 * (i % 4) + 30 * M.hash(i * 7);
            o.size = new float[]{0.52f, 0.30f, 0.62f, 0.24f, 0.44f, 0.34f, 0.58f, 0.27f}[i];
            o.tilt = 0.24f + 0.16f * M.hash(i * 5 + 2);
            o.speed = (0.42f + 0.25f * M.hash(i * 3 + 1)) * (i % 3 == 0 ? -1 : 1);
        }
        for (World.Relic r : world.relics) {
            if (r.kind == Relics.STELE && r.x > OUT_L + 900 && r.x < OUT_R - 900 && stones < 8) {
                stoneX[stones] = r.x;
                stoneTop[stones++] = 246 * r.size;
            }
        }
        java.util.Arrays.fill(ventT, 9);
        pose[HALO] = 0.24f;
        pose[HALO_SIZE] = 1;
    }

    @Override
    boolean fighting() {
        return state == WAKE || state == FIGHT || state == BREAK;
    }

    /** 站在场上，看得见 */
    @Override
    boolean present() {
        return state != SLEEP && state != GONE && state != HOLLOW;
    }

    /** 壳已经碎过一回：再来就不必重打，黑日直接把人吞进去 */
    boolean husked;

    /** 黑日胀开要吞人的那一刻 */
    boolean gaping() {
        return state == SPENT && age > (skipped ? 0.9f : 2.3f);
    }

    private boolean skipped;

    /** 领域里的它也倒下了：黑日裂开，把日头还给天 */
    void finish() {
        away = false;
        state = FALL;
        age = 3.05f;
        t = 0;
        x = HOME;
        y = floor + 12;
        melt = reveal = 1;
        sun = 1;
        night = 0.5f;
        husked = false;
        clear();
        for (Edge e : edges) e.fade = 0;
        for (Orb o : orbs) o.show = 0;
        java.util.Arrays.fill(pose, 0);
        pose[HALO_SIZE] = 1;
    }

    /** 从领域里退了出来 */
    void flee() {
        sleep();
        away = true;
    }

    /** 此刻打得动 */
    @Override
    boolean open() {
        return state == FIGHT;
    }

    /** 镜头该不该把它一起框进来 */
    boolean framed() {
        return fighting() || state == SPENT || state == FALL && age < 5.4f;
    }

    float eyeX() {
        return x + EYE * M.sin(pose[LEAN]) * 0.9f + 130 * M.sin(pose[NOD]);
    }

    float eyeY() {
        return y + EYE + pose[BOB] - 34 * Math.abs(pose[NOD]);
    }

    // ---------------------------------------------------------------- 更新

    /** 时停里它走不快，但走得动，像一格一格挣着往前 */
    private static final float DRAG = 0.30f, NOTCH = 0.055f;

    void step(float real, float flow, World world, Hero hero, Combat c) {
        float hx = hero.x * world.side, hy = hero.y;
        watch(hx, hy, world);
        if (state == HOLLOW) return;
        if (state == SLEEP || state == GONE) {
            idle(real);
            return;
        }
        if (flow > 0.9f) {
            advance(real, world, hero, c, hx, hy);
            jerk = 0;
        } else {
            jerk += real * M.lerp(DRAG, 1, flow);
            while (jerk >= NOTCH) {
                jerk -= NOTCH;
                advance(NOTCH, world, hero, c, hx, hy);
            }
        }
    }

    /** 人走进来就醒，走远了就睡回去 */
    private void watch(float hx, float hy, World world) {
        if (state == SLEEP || state == GONE) {
            if (hx < OUT_L - 700 || hx > OUT_R + 900 || hy < 1500) away = true;
            if (away && Math.abs(hx - HOME) < 1330 && hy > 1960) wake(world);
        } else if (state != FALL && state != SPENT && state != HOLLOW && (hx < OUT_L || hx > OUT_R || hy < 1700)) {
            sleep();
            away = true;
        }
    }

    private void wake(World world) {
        state = WAKE;
        age = t = 0;
        away = false;
        beaten = false;
        hp = shown = HP;
        stage = 0;
        x = HOME;
        vx = 0;
        floor = world.groundBelow(HOME * world.side, 2400);
        y = floor + 12;
        act = REST;
        melt = 1;
        reveal = crack = flash = rage = heat = open = wantOpen = 0;
        spree = 0;
        last = -1;
        poise = 0;
        clear();
        java.util.Arrays.fill(poseV, 0);
        for (Edge e : edges) e.fade = 0;
        for (Orb o : orbs) o.show = 0;
        skipped = false;
        if (husked) { // 黑日还悬在断晷正中，等着
            state = SPENT;
            skipped = true;
            stage = 2;
            hp = shown = 0;
            melt = reveal = 1;
        }
    }

    /** 跳过登场，直接打到某一段（测试与预览用）；at 为负由它自己挑招 */
    void skip(World world, int at, int next) {
        wake(world);
        state = FIGHT;
        met = true;
        stage = at;
        hp = shown = GATE[at];
        melt = 0;
        reveal = sun = 1;
        crack = 1 - hp / HP;
        for (Edge e : edges) {
            e.fade = 1;
            e.x = x;
            e.y = y + 300;
            e.rot = M.PI / 2;
        }
        for (Orb o : orbs) o.show = 1;
        go(REST);
        rest = 0.4f;
        if (next == 8) { // 裂壳
            state = BREAK;
            age = 0;
        } else if (next == 9) { // 陨落
            state = SPENT;
            husked = true;
            hp = age = 0;
        } else if (next == WEARY) weary(9);
        else if (next > 0) go(next);
        else if (next == 0) rest = 1e6f;
    }

    void sleep() {
        state = SLEEP;
        age = 0;
        clear();
    }

    /** 主角散形重聚：这一段从头来过，之前打掉的不还 */
    @Override
    void retry() {
        if (!fighting()) return;
        if (state == WAKE) return;
        state = FIGHT;
        hp = shown = GATE[stage];
        go(REST);
        rest = 2.0f;
        clear();
    }

    private void clear() {
        for (Edge e : edges) {
            e.mode = Edge.REST;
            e.marks = 0;
        }
        for (Orb o : orbs) o.mode = Orb.ORBIT;
        java.util.Arrays.fill(ventT, 9);
        beamOn = glare = 0;
        clasp = -1;
    }

    private void idle(float dt) {
        night = M.approach(night, 0, 1.4f, dt);
        sun = M.approach(sun, 0, 1.3f, dt);
        moveAge += dt;
        clock += dt;
    }

    private void go(int a) {
        act = a;
        t = 0;
        dealt = 0;
        if (a != REST && a != WEARY) {
            move = a;
            moveAge = 0;
        }
    }

    private void advance(float dt, World world, Hero hero, Combat c, float hx, float hy) {
        age += dt;
        t += dt;
        clock += dt;
        moveAge += dt;
        settle(dt);
        flash = M.approach(flash, 0, 11, dt);
        heat = M.approach(heat, 0, 3.5f, dt);
        shown = M.approach(shown, hp, flash > 0.1f ? 0.6f : 4, dt);
        stir = M.approach(stir, 0.12f, 2.2f, dt);
        spin += dt * (0.35f + 0.5f * stage + 1.6f * stir);
        stiff = 60;
        relax();
        if (state == WAKE) waking(dt);
        else if (state == BREAK) breaking(dt);
        else if (state == FALL) falling(dt);
        else if (state == SPENT) spent(dt);
        else fight(dt, world, hero, c, hx, hy);
        if (state == SLEEP || state == GONE) return;
        // 眼睛始终追着人，追得很慢，才显得沉
        float ex = hx - eyeX(), ey = eyeY() - (hy + 90), far = M.hypot(ex, ey) + 60;
        lookX = M.approach(lookX, ex / far, 5, dt);
        lookY = M.approach(lookY, ey / far, 5, dt);
        open = M.approach(open, wantOpen, wantOpen > open ? 11 : 7, dt);
        if (state == FIGHT || state == BREAK) {
            rage = M.approach(rage, act == GLARE ? 1 : 0.28f * stage, 3, dt);
            crack = M.approach(crack, M.clamp(1 - hp / HP, 0, 1) * 0.85f, 2, dt);
            night = M.approach(night, act == GLARE && state == FIGHT ? 0.86f : new float[]{0.10f, 0.24f, 0.52f}[stage], 1.6f, dt);
            sun = 1;
        }
        x += vx * dt;
        float drag = -vx * 0.16f;
        for (int i = 1; i < lag.length; i++) {
            float k = i / (lag.length - 1f);
            lag[i] = M.approach(lag[i], drag * k * k * 1.7f, 9 - 6.6f * k, dt);
        }
        for (int i = 0; i < JOINTS; i++) { // 稍欠一点阻尼，大动作收住时会微微一荡
            poseV[i] += ((want[i] - pose[i]) * stiff - poseV[i] * 1.55f * (float) Math.sqrt(stiff)) * dt;
            pose[i] += poseV[i] * dt;
        }
        for (Edge e : edges) stepEdge(e, dt, world, hero, c, hx);
        for (int i = 0; i < orbs.length; i++) stepOrb(orbs[i], i, dt, world, hero, c);
        for (int i = 0; i < VENTS; i++) {
            if (ventT[i] > VENT_WAIT + VENT_TIME) continue;
            float was = ventT[i];
            ventT[i] += dt;
            if (was < VENT_WAIT && ventT[i] >= VENT_WAIT) hooks.toll(BLAST, ventX[i], floor, 0.35f);
            if (ventT[i] > VENT_WAIT && ventT[i] < VENT_WAIT + 0.18f) strike(hero, c, world, ventX[i] - 40, ventX[i] + 40, floor, floor + 190, VENT);
        }
    }

    /** 平常的身段：双臂垂拢在身侧，呼吸似的一起一落 */
    private void relax() {
        float b = M.sin(clock * 1.15f), q = M.sin(clock * 1.15f - 0.7f);
        want[A_L1] = -0.72f + 0.035f * q;
        want[A_L2] = -0.42f + 0.05f * M.sin(clock * 0.9f - 1.2f);
        want[A_R1] = 0.72f - 0.035f * M.sin(clock * 1.05f - 0.9f);
        want[A_R2] = 0.42f - 0.05f * M.sin(clock * 0.83f - 1.7f);
        want[LEAN] = 0.012f * M.sin(clock * 0.6f) + M.clamp(vx * 0.00022f, -0.09f, 0.09f);
        want[NOD] = 0.03f * M.sin(clock * 0.75f + 1);
        want[TURN] = 0;
        want[BOB] = 7 * b;
        want[HALO] = 0.24f + 0.03f * M.sin(clock * 0.7f);
        want[ROLL] = 0.05f * M.sin(clock * 0.5f + 2);
        want[HALO_SIZE] = 1;
        want[WIDE] = 0;
        wantOpen = 0.42f + 0.05f * M.sin(clock * 1.3f);
    }

    /** 两臂一起摆成某个样子；正值向外张 */
    private void arms(float upper, float fore) {
        want[A_L1] = upper;
        want[A_L2] = fore;
        want[A_R1] = -upper;
        want[A_R2] = -fore;
    }

    // ---------------------------------------------------------------- 登场、裂壳、陨落

    private boolean once(float at, float dt) {
        return age >= at && age - dt < at;
    }

    /** 日头从天上滑下来，停在断晷正中，变黑；星瞳点亮，碎晶从它四周凝出一具身子 */
    private void waking(float dt) {
        float k = met ? 0.42f : 1, a = age / k; // 见过面的，不必再从头演一遍
        sun = M.smooth(0, 1.5f, a);
        night = 0.62f * M.smooth(0.4f, 1.7f, a) - 0.52f * M.smooth(4.0f, 5.2f, a);
        if (age >= 1.55f * k && age - dt < 1.55f * k) hooks.toll(ARRIVE, eyeX(), eyeY(), 1);
        wantOpen = a < 1.9f ? 0 : a < 3.3f ? 0.20f : 1;
        if (age >= 1.95f * k && age - dt < 1.95f * k) hooks.toll(LIGHT, eyeX(), eyeY(), 1);
        reveal = M.smooth(2.0f, 3.7f, a);
        melt = 1 - M.smooth(2.0f, 3.5f, a);
        heat = Math.max(heat, 0.9f * M.smooth(2.0f, 2.6f, a) * M.smooth(4.2f, 3.4f, a));
        if (a < 3.35f) { // 蜷着
            arms(-1.02f, -0.95f);
            want[NOD] = 0.16f;
            want[BOB] = -46;
            want[HALO_SIZE] = 0.35f;
            want[HALO] = 0.9f;
        } else if (a < 4.6f) { // 猛然展开
            stiff = 170;
            arms(0.30f, 0.34f);
            want[NOD] = -0.05f;
            want[BOB] = 26;
            want[HALO_SIZE] = 1.16f;
            want[WIDE] = 1;
        }
        if (age >= 3.35f * k && age - dt < 3.35f * k) {
            stir = 1;
            hooks.toll(FORM, eyeX(), eyeY(), 1);
        }
        for (int i = 0; i < 2; i++) edges[i].fade = M.smooth(3.35f, 3.7f, a);
        for (int i = 0; i < orbs.length; i++) orbs[i].show = M.smooth(3.4f + i * 0.09f, 3.8f + i * 0.09f, a);
        if (age >= WAKE_TIME * k) {
            state = FIGHT;
            age = 0;
            met = true;
            go(REST);
            rest = 0.5f;
            melt = 0;
            reveal = 1;
        }
    }

    /** 打掉一段：外壳崩开一层，光从裂口里泄出来 */
    private void breaking(float dt) {
        vx = M.approach(vx, 0, 6, dt);
        float u = age / BREAK_TIME;
        stiff = 150;
        if (u < 0.34f) {
            arms(-1.0f, -0.9f);
            want[NOD] = 0.30f;
            want[BOB] = -54;
            want[HALO_SIZE] = 0.72f;
            wantOpen = 0.05f;
            heat = Math.max(heat, u * 2.4f);
        } else {
            arms(0.34f, 0.30f);
            want[NOD] = -0.10f;
            want[BOB] = 30;
            want[HALO_SIZE] = 1.28f;
            want[WIDE] = 1;
            wantOpen = 1;
        }
        if (once(BREAK_TIME * 0.34f, dt)) {
            stir = 1;
            flash = 1;
            hooks.toll(SHED, eyeX(), y + 300, stage);
        }
        if (age >= BREAK_TIME) {
            state = FIGHT;
            age = 0;
            spree = 0;
            if (stage == 2) go(GLARE); // 最后一段，一上来就睁眼
            else {
                go(REST);
                rest = 0.5f;
            }
        }
    }

    /** 壳从裙摆往上烧尽；眼睛反倒越睁越大 */
    private void spent(float dt) {
        vx = M.approach(vx, 0, 5, dt);
        stiff = 26;
        float a = skipped ? age + 1.4f : age;
        crack = M.approach(crack, 1.25f, 3, dt);
        want[A_L1] = -0.95f;
        want[A_L2] = -0.25f;
        want[A_R1] = 0.95f;
        want[A_R2] = 0.25f;
        want[NOD] = 0.30f * M.smooth(0.3f, 1.2f, a) * M.smooth(2.2f, 1.6f, a);
        want[ROLL] = 0.5f * M.smooth(0.6f, 1.8f, a);
        want[HALO_SIZE] = 1 + 0.8f * M.smooth(0.9f, 2.0f, a);
        wantOpen = a < 1.7f ? 0.14f + 0.10f * M.sin(a * 31) * M.smooth(1.6f, 0.4f, a) : 1.3f;
        rage = M.approach(rage, a > 1.7f ? 1.3f : 0, 5, dt);
        melt = skipped ? 1 : M.smooth(0.8f, 2.3f, a);
        heat = Math.max(heat, 0.5f * M.smooth(0.5f, 1.4f, a));
        for (Edge e : edges) e.fade = skipped ? 0 : M.smooth(1.2f, 0.5f, a);
        for (Orb o : orbs) o.show = skipped ? 0 : M.smooth(1.4f, 0.7f, a);
        sun = skipped ? M.approach(sun, 1, 4, dt) : 1;
        night = M.approach(night, 0.72f, 1.6f, dt);
        if (once(0.02f, dt)) hooks.toll(skipped ? ARRIVE : DYING, eyeX(), eyeY(), 0);
    }

    /** 陨落：先是静，然后从裙摆往上一寸寸烧成灰，黑日最后裂开，把日头还给天 */
    private void falling(float dt) {
        vx = M.approach(vx, 0, 5, dt);
        stiff = 26;
        float a = age;
        crack = M.approach(crack, 1.25f, 3, dt);
        want[A_L1] = -0.95f;
        want[A_L2] = -0.25f;
        want[A_R1] = 0.95f;
        want[A_R2] = 0.25f;
        want[NOD] = 0.34f * M.smooth(0.3f, 1.6f, a);
        want[BOB] = -70 * M.smooth(0.6f, 2.6f, a);
        want[ROLL] = 0.5f * M.smooth(0.8f, 2.4f, a);
        want[HALO_SIZE] = 1 + 0.7f * M.smooth(1.2f, 2.8f, a);
        wantOpen = a < 2.6f ? 0.16f + 0.10f * M.sin(a * 31) * M.smooth(2.4f, 0.6f, a) : 1;
        rage = M.approach(rage, a > 2.7f ? 1 : 0, 4, dt);
        melt = M.smooth(1.3f, 3.5f, a);
        heat = Math.max(heat, 0.5f * M.smooth(0.8f, 2.0f, a));
        for (Edge e : edges) e.fade = M.smooth(1.5f, 0.7f, a);
        for (Orb o : orbs) o.show = M.smooth(1.7f, 0.9f, a);
        if (once(0.02f, dt)) hooks.toll(DYING, eyeX(), eyeY(), 0);
        if (once(3.3f, dt)) hooks.toll(RELEASE, eyeX(), eyeY(), 1);
        reveal = 1 - M.smooth(3.3f, 3.55f, a);
        sun = 1 - M.smooth(3.4f, 5.6f, a);
        night = M.lerp(0.5f, 0, M.smooth(2.8f, 4.6f, a));
        if (age >= FALL_TIME) {
            state = GONE;
            beaten = true;
            clear();
        }
    }

    // ---------------------------------------------------------------- 打斗

    private float quick() {
        return stage == 0 ? 1 : stage == 1 ? 0.88f : 0.78f;
    }

    /** 飘到离人不远不近的地方 */
    private void drift(float dt, float to, float most, float rate) {
        vx = M.approach(vx, M.clamp((M.clamp(to, LEFT, RIGHT) - x) * 1.5f, -most, most), rate, dt);
    }

    private void fight(float dt, World world, Hero hero, Combat c, float hx, float hy) {
        float dx = hx - x, q = quick();
        if (act != REST && act != ORBS && act != PIN && act != GLARE) vx = M.approach(vx, 0, 5, dt);
        switch (act) {
            case REST:
                drift(dt, hx + (dx > 0 ? -340 : 340), Math.abs(dx) > 820 ? 430 : 130, 2.2f);
                if (t > rest) next(Math.abs(dx));
                break;
            case SWEEP:
                sweep(q, dx);
                break;
            case PIN:
                drift(dt, hx + (dx > 0 ? -430 : 430), 130, 2);
                pin(q, hx);
                break;
            case ORBS:
                drift(dt, hx + (dx > 0 ? -430 : 430), 130, 2);
                volley(q, hx, hero.vx * world.side);
                break;
            case EMBRACE:
                embrace(dt, q, world, hero, c, hx);
                break;
            case LANCE:
                lance(dt, q, hero, c, hx, hy);
                break;
            case GLARE:
                blaze(dt, hero, c, hx, hy);
                break;
            default: // 喘息：头垂下来，这时打它更疼
                stiff = 34;
                want[NOD] = 0.30f + 0.03f * M.sin(clock * 5);
                want[BOB] = -40;
                want[A_L1] = -0.90f;
                want[A_L2] = -0.12f;
                want[A_R1] = 0.90f;
                want[A_R2] = 0.12f;
                want[HALO_SIZE] = 0.86f;
                wantOpen = 0.13f;
                if (t > rest) {
                    go(REST);
                    rest = 0.55f;
                }
                break;
        }
    }

    private void done(float wait) {
        go(REST);
        rest = wait * quick();
    }

    private void weary(float seconds) {
        go(WEARY);
        rest = seconds;
        spree = 0;
    }

    /** 挑下一招：不连用同一招；人贴得近就合抱；三四招之后总要喘一口气 */
    private void next(float gap) {
        if (++spree > 4) {
            weary(2.1f);
            return;
        }
        float[] odds = {0, 1, 1, 0.9f, gap < 420 ? 1.5f : 0.7f, stage > 0 ? 1.1f : 0, stage > 1 && spree > 1 ? 1.2f : 0};
        float sum = 0;
        for (int i = 1; i < odds.length; i++) {
            if (i == last) odds[i] = 0;
            sum += odds[i];
        }
        float pick = rng.next() * sum;
        int a = 1;
        while (a < odds.length - 1 && (pick -= odds[a]) > 0) a++;
        last = a;
        go(a);
    }

    // 裁：一低一高两道横斩，后段接连而来

    static final float AIM = 0.66f, LOW = 40, HIGH = 128;

    private void sweep(float q, float dx) {
        int count = stage == 0 ? 1 : stage == 1 ? 2 : 3;
        float gap = 0.62f * q;
        if (dealt < count && t >= dealt * gap) {
            Edge e = edges[turn++ & 1];
            if (e.mode == Edge.REST) {
                e.mode = Edge.AIM;
                e.t = 0;
                e.dir = Math.abs(dx) < 30 ? 1 : Math.signum(dx);
                e.high = count == 1 ? rng.next() < 0.45f : dealt == 0; // 先滑过去，再跳起来；第三刀得在空中再翻一下
                e.hit = false;
                dealt++;
            }
        }
        float side = dx > 0 ? 1 : -1;
        want[TURN] = side * 0.5f;
        want[LEAN] = side * (t < AIM * q ? -0.05f : 0.07f);
        if (side > 0) want[A_R1] = t < AIM * q ? 0.95f : 0.05f;
        else want[A_L1] = t < AIM * q ? -0.95f : -0.05f;
        wantOpen = 0.6f;
        if (dealt >= count && t > (count - 1) * gap + AIM * q + 0.75f) done(1.0f);
    }

    // 坠针：长刃悬到头顶，跟着人走，定住，落下

    static final float HANG = 0.46f, LOCK = 0.24f;

    private void pin(float q, float hx) {
        int count = 3 + stage * 2;
        float gap = (HANG + LOCK) * 0.78f * q;
        if (dealt < count && t >= dealt * gap) {
            Edge e = edges[turn & 1];
            if (e.mode == Edge.REST || e.mode == Edge.STUCK && e.t > 0.16f) {
                turn++;
                e.mode = Edge.HANG;
                e.t = 0;
                e.hit = false;
                e.dir = hx;
                dealt++;
            }
        }
        arms(0.10f, 0.22f);
        want[NOD] = -0.06f;
        want[HALO] = 0.34f;
        wantOpen = 0.6f;
        if (dealt >= count && t > count * gap + 0.75f) done(0.9f);
    }

    // 星坠：黑日离开轨道，一颗接一颗

    static final float CHARGE = 0.40f, FLIGHT = 0.60f, BOOM = 0.46f, BLAST_R = 104;

    private void volley(float q, float hx, float hvx) {
        int count = 4 + 2 * stage;
        float gap = 0.34f * q;
        if (dealt < count && t >= 0.15f + dealt * gap) {
            for (int i = 0; i < orbs.length; i++) {
                Orb o = orbs[(i * 3 + dealt) % orbs.length];
                if (o.mode != Orb.ORBIT || o.show < 0.9f) continue;
                o.mode = Orb.CHARGE;
                o.t = 0;
                o.fromX = o.x;
                o.fromY = o.y;
                float lead = dealt % 3 == 2 ? 0 : 0.5f; // 每三颗有一颗砸在脚下，其余的砸在去路上
                o.toX = M.clamp(hx + M.clamp(hvx, -720, 720) * lead * (CHARGE + FLIGHT) + rng.range(-40, 40), OUT_L + 200, OUT_R - 700);
                o.toY = floor;
                break;
            }
            dealt++;
        }
        arms(0.04f, 0.10f);
        want[HALO_SIZE] = 1.12f;
        want[HALO] = 0.40f;
        want[ROLL] = 0.18f * M.sin(t * 4);
        wantOpen = 0.55f;
        if (dealt >= count && t > count * gap + CHARGE + FLIGHT + 0.3f) done(0.9f);
    }

    // 合抱：双镰高高张开，贴着地合拢。怀里反而是空的

    static final float GATHER = 0.86f, REACH = 700, SAFE = 118;

    private void embrace(float dt, float q, World world, Hero hero, Combat c, float hx) {
        float wind = GATHER * q, close = 0.30f;
        if (t < wind) {
            stiff = 74;
            arms(0.42f, 0.55f);
            want[BOB] = 20;
            want[WIDE] = 1;
            want[NOD] = -0.08f;
            wantOpen = 0.8f;
            claspHit = false;
            clasp = -1;
            heat = Math.max(heat, 0.25f * M.smooth(wind - 0.3f, wind, t));
            if (t + dt >= wind) {
                stir = 1;
                hooks.toll(CUT, x, y + 200, 1);
            }
        } else {
            stiff = 300;
            arms(-1.18f, -1.15f);
            want[BOB] = -48;
            want[NOD] = 0.16f;
            float u = (t - wind) / close;
            if (u < 1) {
                clasp = M.lerp(REACH, SAFE - 30, u * u * (1.6f - 0.6f * u));
                if (!claspHit) {
                    for (int s = -1; s <= 1; s += 2) {
                        float at = x + s * clasp;
                        if (Math.abs(hx - x) > SAFE && strike(hero, c, world, at - 44, at + 44, floor, floor + 150, HUG)) claspHit = true;
                    }
                }
                if ((t + dt - wind) / close >= 1) hooks.toll(CLASP, x, floor, 1);
            } else {
                clasp = -1;
                if (t > wind + close + 0.35f) weary(stage == 2 ? 0.7f : 1.0f);
            }
        }
    }

    // 一线：目光落在地上，从它脚边一路犁过去；犁过的地方片刻之后喷发

    static final float SQUINT = 0.80f, PLOUGH = 0.86f;

    private void lance(float dt, float q, Hero hero, Combat c, float hx, float hy) {
        float wind = SQUINT * q;
        int passes = stage == 2 ? 2 : 1, pass = Math.min(passes - 1, (int) (t / (wind + PLOUGH)));
        float u = t - pass * (wind + PLOUGH);
        if (u - dt <= 0 || t - dt <= 0) {
            beamDir = pass == 0 ? hx > x ? 1 : -1 : -beamDir;
            beamFrom = pass == 0 ? x + beamDir * 70 : x - beamDir * 1180;
            if (pass > 0) beamFrom = M.clamp(beamFrom, OUT_L + 250, OUT_R - 750);
        }
        want[NOD] = beamDir * 0.13f;
        want[LEAN] = beamDir * 0.04f;
        arms(-0.35f, -0.1f);
        if (u < wind) {
            beamX = beamFrom;
            beamOn = 0;
            wantOpen = u < wind * 0.6f ? 0.10f : 0.7f;
            return;
        }
        float k = (u - wind) / PLOUGH;
        if (k < 1) {
            if (beamOn == 0) hooks.toll(CUT, eyeX(), eyeY(), 0.7f);
            beamOn = 1;
            wantOpen = 1;
            heat = Math.max(heat, 0.3f);
            float was = beamX;
            beamX = beamFrom + beamDir * 1240 * k;
            while (Math.abs(lastVent - beamX) > 92) {
                lastVent = Math.abs(lastVent - beamX) > 400 ? beamX : lastVent + 92 * Math.signum(beamX - lastVent);
                ventX[nextVent] = lastVent;
                ventT[nextVent] = 0;
                nextVent = (nextVent + 1) % VENTS;
            }
            // 光是斜着下来的：身子每个高度上光在哪儿都不一样
            float ex = eyeX(), top = eyeY() - floor;
            for (float h = 20; h < 140; h += 40) {
                float yy = hy + h * hero.tall() / 138 - floor;
                if (yy < 0 || yy > top) continue;
                float at = M.lerp(beamX, ex, yy / top), old = M.lerp(was, ex, yy / top);
                if (hx + 24 > Math.min(at, old) && hx - 24 < Math.max(at, old)) {
                    c.wound(hero.x, floor + yy, GAZE);
                    break;
                }
            }
        } else if (pass == passes - 1) {
            beamOn = Math.max(0, beamOn - dt * 7);
            wantOpen = 0.3f;
            if (k > 1.0f + 0.62f / PLOUGH) done(1.0f);
        }
    }

    private float lastVent = -1e9f;

    // 曝：回到正中，合眼，天色骤暗；再睁开时，光照得到的地方没有活路

    private void blaze(float dt, Hero hero, Combat c, float hx, float hy) {
        drift(dt, HOME, 900, 4);
        if (t < GLARE_WIND) {
            float k = t / GLARE_WIND;
            arms(-0.98f, -0.8f);
            want[NOD] = 0.12f;
            want[BOB] = -30 + 60 * k;
            want[HALO_SIZE] = 1 - 0.35f * k;
            want[HALO] = M.lerp(0.24f, 0.95f, M.smooth(0.2f, 0.9f, k));
            wantOpen = 0.04f;
            stir = Math.max(stir, 0.5f * k);
            glare = 0.16f * M.smooth(0.25f, 1, k) * (0.8f + 0.2f * M.sin(clock * 22)); // 先漏出一点光，把碑影铺在地上
            heat = Math.max(heat, 0.35f * k);
            if (t + dt >= GLARE_WIND) hooks.toll(OPEN, eyeX(), eyeY(), 1);
        } else if (t < GLARE_WIND + GLARE_HOLD) {
            float k = (t - GLARE_WIND) / GLARE_HOLD;
            stiff = 210;
            arms(0.42f, 0.42f);
            want[WIDE] = 1;
            want[NOD] = -0.06f;
            want[BOB] = 34;
            want[HALO_SIZE] = 1.45f;
            want[HALO] = 0.97f;
            wantOpen = 1.25f;
            stir = 1;
            glare = M.approach(glare, 1.05f + 0.1f * M.sin(clock * 37), 16, dt) * M.smooth(1.0f, 0.88f, k) + 0;
            hooks.toll(SHINE, eyeX(), eyeY(), glare);
            if (k > 0.05f && k < 0.9f && !shaded(hx, hy)) c.wound(hero.x + 60 * M.sign(x - hx) * M.sign(hero.x * hx), hy + 100, SCORCH);
        } else {
            glare = M.approach(glare, 0, 10, dt);
            weary(2.6f);
        }
    }

    /** 人在不在碑影里：看它的眼睛和人的胸口之间有没有隔着一块碑 */
    boolean shaded(float hx, float hy) {
        float ex = eyeX(), ey = eyeY(), px = hx - ex, py = hy + 84 - ey;
        for (int i = 0; i < stones; i++) {
            float gone = stoneX[i] - ex;
            if (px * gone <= 0 || Math.abs(px) < Math.abs(gone) + 4) continue;
            if (ey + py * gone / px < floor + stoneTop[i]) return true;
        }
        return false;
    }

    /** 被借势弹开：裹在壳里的它只是一晃，攒着的势却泄了一大截 */
    @Override
    void parried() {
        if (state != FIGHT) return;
        unsettle(0.30f);
        if (state != FIGHT) return;
        flash = Math.max(flash, 0.7f);
        poseV[NOD] += 1.4f;
        poseV[BOB] -= 90;
        hp = Math.max(GATE[stage + 1] + 1, hp - 60);
    }

    // ---------------------------------------------------------------- 长刃

    private void trace(Edge e) {
        System.arraycopy(e.past, 0, e.past, 3, 21);
        e.past[0] = e.x;
        e.past[1] = e.y;
        e.past[2] = e.rot;
        e.marks = Math.min(8, e.marks + 1);
    }

    private void stepEdge(Edge e, float dt, World world, Hero hero, Combat c, float hx) {
        int side = e == edges[0] ? -1 : 1;
        float q = quick();
        e.t += dt;
        e.glint = M.approach(e.glint, 0, 5, dt);
        switch (e.mode) {
            case Edge.AIM: {
                float k = M.smooth(0, AIM * q * 0.75f, e.t), back = 70 * M.smooth(AIM * q * 0.55f, AIM * q, e.t);
                float level = floor + (e.high ? HIGH : LOW);
                float tx = x - e.dir * (150 + back);
                e.x = M.approach(e.x, tx, 6 + 14 * k, dt);
                e.y = M.approach(e.y, level + 3 * M.sin(e.t * 60) * k, 6 + 14 * k, dt);
                e.rot = turnTo(e.rot, e.dir > 0 ? 0 : M.PI, 13, dt);
                e.glint = Math.max(e.glint, M.smooth(AIM * q - 0.16f, AIM * q, e.t));
                e.marks = 0;
                if (e.t >= AIM * q) {
                    e.mode = Edge.FLY;
                    e.t = 0;
                    e.y = level;
                    e.rot = e.dir > 0 ? 0 : M.PI;
                    e.vx = e.dir * 2500;
                    hooks.toll(CUT, e.x + e.dir * HALF, level, 0.8f);
                }
                break;
            }
            case Edge.FLY:
                trace(e);
                e.x += e.vx * M.lerp(0.25f, 1.08f, M.smooth(0, 0.15f, e.t)) * dt; // 起步稍慢，看得见它动了再躲也来得及
                if (e.t > 0.42f) e.y += (e.t - 0.42f) * 2600 * dt;
                if (e.t < 0.55f && !e.hit) e.hit = strike(hero, c, world, e.x - HALF * 0.86f, e.x + HALF * 0.95f, e.y - 22, e.y + 22, CLEAVE);
                if (e.hit && (c.touched == Combat.BLOCKED || c.touched == Combat.PARRIED)) { // 被挡开：刀打着旋弹回去
                    e.rot += 1.1f * e.dir;
                    home(e);
                }
                if (e.t > 0.66f) home(e);
                break;
            case Edge.HANG: {
                boolean lock = e.t > HANG * q;
                if (!lock) e.dir = M.approach(e.dir, hx, 14, dt);
                float up = floor + HALF + 236 + (lock ? 34 * M.smooth(0, LOCK * q, e.t - HANG * q) : 0);
                e.x = M.approach(e.x, e.dir, 17, dt);
                e.y = M.approach(e.y, up, 13, dt);
                e.rot = turnTo(e.rot, M.PI / 2, 15, dt);
                e.marks = 0;
                if (lock) e.glint = 1;
                if (e.t > (HANG + LOCK) * q) {
                    e.mode = Edge.FALL;
                    e.t = 0;
                    e.x = e.dir;
                    e.rot = M.PI / 2;
                }
                break;
            }
            case Edge.FALL:
                trace(e);
                e.y -= (2600 + 9000 * e.t) * dt;
                if (!e.hit) e.hit = strike(hero, c, world, e.x - 34, e.x + 34, e.y - HALF, e.y + HALF * 0.8f, NAIL);
                if (e.y - HALF < floor - 34) {
                    e.y = floor + HALF - 34;
                    e.mode = Edge.STUCK;
                    e.t = 0;
                    hooks.toll(SLAM, e.x, floor, 0.8f);
                }
                break;
            case Edge.STUCK:
                e.rot = M.PI / 2 + 0.03f * M.sin(e.t * 70) * (float) Math.exp(-e.t * 9);
                if (e.t > 0.42f) home(e);
                break;
            default: { // 垂在身后两侧，刀尖朝下，像一对收拢的翼
                float wide = pose[WIDE], tx = x + side * (206 + 130 * wide) + lag[3] * 0.7f, ty = y + 286 + pose[BOB] * 1.4f + 70 * wide + 6 * M.sin(clock * 1.3f + side);
                float fast = M.lerp(3.5f, 9, M.smooth(0, 0.7f, e.t));
                e.x = M.approach(e.x, tx, fast, dt);
                e.y = M.approach(e.y, ty, fast, dt);
                e.rot = turnTo(e.rot, M.PI / 2 + side * (0.16f - 0.95f * wide) + 0.02f * M.sin(clock * 1.1f + side * 2), fast, dt);
                e.marks = 0;
                if (state == WAKE && e.fade < 0.02f) {
                    e.x = tx + side * 500;
                    e.y = ty + 200;
                }
                break;
            }
        }
    }

    private void home(Edge e) {
        e.mode = Edge.REST;
        e.t = 0;
    }

    private static float turnTo(float a, float b, float rate, float dt) {
        float d = b - a;
        while (d > M.PI) d -= M.TAU;
        while (d < -M.PI) d += M.TAU;
        return b - d * (float) Math.exp(-rate * dt);
    }

    // ---------------------------------------------------------------- 黑日

    private void stepOrb(Orb o, int i, float dt, World world, Hero hero, Combat c) {
        o.a += o.speed * dt * (act == ORBS ? 2.4f : 1);
        float rx = o.r * (1.2f + 0.4f * pose[WIDE]) * M.cos(o.a), sn = M.sin(o.a);
        float ox = x + rx + lag[2] * 0.5f, oy = y + 300 + (i % 3 - 1) * 74 + pose[BOB] * 1.3f - sn * o.r * o.tilt;
        o.t += dt;
        switch (o.mode) {
            case Orb.CHARGE: {
                float k = M.smooth(0, CHARGE, o.t);
                o.x = M.lerp(o.fromX, o.fromX + (o.fromX - x) * 0.25f, k);
                o.y = o.fromY + 120 * k;
                o.depth = 1;
                if (o.t >= CHARGE) {
                    o.mode = Orb.FLY;
                    o.t = 0;
                    o.fromX = o.x;
                    o.fromY = o.y;
                }
                break;
            }
            case Orb.FLY: {
                float u = M.clamp(o.t / FLIGHT, 0, 1), e = u * u * (1.5f - 0.5f * u);
                o.x = M.lerp(o.fromX, o.toX, 0.6f * u + 0.4f * e);
                o.y = M.lerp(o.fromY, o.toY + 24, e) + 130 * M.sin(u * M.PI) * (1 - u);
                if (u >= 1) {
                    o.mode = Orb.BOOM;
                    o.t = 0;
                    hooks.toll(SLAM, o.toX, floor, 0.5f);
                }
                break;
            }
            case Orb.BOOM:
                if (o.t < 0.14f) strike(hero, c, world, o.toX - BLAST_R * 0.8f, o.toX + BLAST_R * 0.8f, floor, floor + 110, STARFALL);
                if (o.t > BOOM) {
                    o.mode = Orb.HIDE;
                    o.t = 0;
                    o.show = 0;
                }
                break;
            case Orb.HIDE:
                o.x = ox;
                o.y = oy;
                if (o.t > 0.9f) {
                    o.show = Math.min(1, o.show + dt * 1.6f);
                    if (o.show >= 1) o.mode = Orb.ORBIT;
                }
                break;
            default:
                o.x = ox;
                o.y = oy;
                o.depth = sn;
                if (state == FIGHT) o.show = Math.min(1, o.show + dt * 2);
                break;
        }
    }

    // ---------------------------------------------------------------- 挨打

    private float struckAt = -1;

    /**
     * @param head 打在星瞳上：更疼
     * @return 实际掉了多少血；0 表示打不动
     */
    @Override
    float hurt(float amount, boolean head, float away) {
        if (state != FIGHT || clock == struckAt) return 0; // 同一波冲击同时扫到头和身子，只算一次
        struckAt = clock;
        amount *= (head ? 1.5f : 1) * (act == WEARY ? 1.35f : 1);
        float gate = GATE[stage + 1], was = hp;
        hp = Math.max(gate, hp - amount);
        flash = Math.max(flash, M.clamp(0.07f + amount / 200, 0, 0.85f));
        float k = M.clamp(amount / 90, 0.1f, 1);
        poseV[LEAN] += away * 0.7f * k;
        poseV[NOD] += away * (head ? 2.6f : 1.0f) * k;
        poseV[BOB] -= 60 * k;
        poseV[ROLL] += away * 1.6f * k;
        if (hp <= gate) {
            poise = 0;
            clear();
            act = REST;
            age = t = 0;
            stage++;
            state = stage >= 3 ? SPENT : BREAK;
            if (stage >= 3) husked = true;
            if (stage >= 3) stage = 2;
        } else {
            unsettle(amount / 1700);
        }
        return was - hp;
    }
}
