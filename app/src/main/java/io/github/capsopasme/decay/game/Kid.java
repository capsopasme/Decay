package io.github.capsopasme.decay.game;

/**
 * 「芥子」，和他长成的「须弥」。罐子里十二颗弹珠，一颗是一处跑过的天地；他没有恶意，只想把你收进去当第十三颗。
 *
 * 三样本事：连（两颗珠子成一对门）、收（把一块地装进珠子）、放（把珠子里的小东西变大）。
 * 每一招都留了一手给对面：弹珠打得回去，伸过门的手拽得出来，攥着的珠子打得掉，藏身处看影子，指头弹下来连他自己一起弹。
 */
final class Kid extends Nemesis {
    static final int GONE = 0, ENTER = 1, FIGHT = 2, SHIFT = 3, FALL = 4;
    static final int IDLE = 0, FLICK = 1, PAIR = 2, PACK = 3, GROW = 4, HIDE = 5, TILT = 6, SNAP = 7, POUR = 8, SWAP = 9, PANIC = 10, BARE = 11, HOLD = 12, WINK = 13, HELPLESS = 14, TUMBLE = 15;
    private static final String[] MOVES = {"", "弹 珠", "连 珠", "收 珠", "放 珠", "捉 迷 藏", "歪 珠", "弹 指", "倒 珠", "对 调", "碎 珠", "", "", "", "", ""};
    private static final String[] HINTS = {"", "打回去", "砍他伸过来的手", "离开光圈 · 再打掉他手里那颗", "", "看影子，哪一个是小孩", "往高处跑，抓住秋千", "影子定住就躲", "", "别站在折线上", "引他往同一处弹三次", "", "", "", "", ""};
    private static final float[] GATES = {12600, 6400, 0};
    /** 剩这么多的时候开始把院子一块块收走 */
    static final float LAST = 1000;
    private final float[] gates = {12600, 6400, 0};
    float lastHp = LAST;
    int diff = 1;

    void setDifficulty(int d) {
        diff = Math.max(0, Math.min(2, d));
        if (diff == 0) {
            gates[0] = 9200;
            gates[1] = 4700;
            lastHp = 750;
        } else if (diff == 2) {
            gates[0] = 16800;
            gates[1] = 8600;
            lastHp = 1350;
        } else {
            gates[0] = GATES[0];
            gates[1] = GATES[1];
            lastHp = LAST;
        }
    }

    float paceScale() {
        return diff == 0 ? 0.86f : diff == 2 ? 1.14f : 1.0f;
    }

    static final Strike MARBLE = Strike.of("弹珠", 18, Strike.KNOCK), PUNCH = Strike.of("连珠", 26, Strike.KNOCK), PACKED = Strike.dread("收珠", Strike.LAUNCH), BRICK = Strike.of("放珠", 30, Strike.KNOCK),
            SPIN = Strike.of("放珠", 14, Strike.KNOCK), TRAIN = Strike.dread("放珠", Strike.LAUNCH), GLOVE = Strike.of("捉迷藏", 20, Strike.KNOCK), FINGER = Strike.dread("弹指", Strike.LAUNCH), WAVE = Strike.of("弹指", 24, Strike.KNOCK),
            ROLL = Strike.of("歪珠", 16, Strike.KNOCK), SPILL = Strike.of("倒珠", 24, Strike.KNOCK), CREASE = Strike.dread("对调", Strike.KNOCK);

    final Duel duel;
    final Yard yard;
    final KidBody body;
    final Rng rng;

    int state = GONE, act = IDLE;
    float x, y, vx, vy;
    boolean grounded = true;
    /** 秋千上坐着 */
    boolean seated;
    /** 第几下、上一下是什么时候 */
    int beat;
    float beatAt;
    private float rest, hurtBurst, burstRest, flash, lastVX, lastVY;
    /** 前几招按顺序亮相，之后打乱着来 */
    private int shown0;
    private final int[] past = {-1, -1};
    int want = -1;

    Kid(Duel duel, Yard yard, Assets.Loader l, long seed) {
        this.duel = duel;
        this.yard = yard;
        body = new KidBody(l);
        rng = new Rng(seed);
        for (int i = 0; i < orbs.length; i++) orbs[i] = new Orb();
        for (int i = 0; i < toys.length; i++) toys[i] = new Toy();
        for (int i = 0; i < waves.length; i++) waves[i] = new Wave();
        for (int i = 0; i < spills.length; i++) spills[i] = new Spill();
        for (int i = 0; i < decks.length; i++) {
            decks[i] = yard.world.slab(World.LEDGE, 0, 48 * (i < 4 ? 6 : 5), 0, 0);
            decks[i].gone = 1;
        }
    }

    // ---------------------------------------------------------------- 名号

    @Override
    String title() {
        return stage == 0 ? "芥子" : "须弥";
    }

    @Override
    String line() {
        return stage == 0 ? "罐子里十二处天地，还差你一颗" : "你在珠子里，珠子在他手里";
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
        return gates;
    }

    @Override
    boolean present() {
        return state != GONE;
    }

    @Override
    boolean fighting() {
        return state == FIGHT || state == SHIFT;
    }

    @Override
    boolean open() {
        return state == FIGHT && !hidden && act != WINK && yard.folding < 0;
    }

    @Override
    boolean bare() {
        return act == BARE || act == TUMBLE || act == HELPLESS;
    }

    @Override
    boolean winding() {
        return act == FLICK && t < 0.6f || act == PACK && t < 1.1f;
    }

    @Override
    float faceX() {
        return x;
    }

    @Override
    void bodies(Foe chest, Foe head, int side) {
        head.alive = false;
        chest.head = false;
        chest.alive = open();
        boolean low = act == BARE || act == FLICK;
        chest.core = low ? 48 : 66;
        chest.rx = low ? 58 : 40;
        chest.ry = low ? 50 : 64;
        chest.x = side * x;
        chest.y = y;
    }

    @Override
    float hurt(float amount, boolean head, float away) {
        if (!open()) return 0;
        if (act == HELPLESS) {
            hp = 0;
            duel.finish();
            return amount;
        }
        float k = bare() ? 1.0f : act == TILT ? 0.8f : 0.52f, took = amount > 800 ? 1300 : amount * k; // 蚀日只有这么一下，按整数算
        float floor = stage == 0 ? gates[1] : 40;
        hp = Math.max(floor, hp - took);
        if (flash < 0.15f) { // 连着挨的时候不能一直白着、扁着
            flash = 1;
            body.squash(-2.2f);
        }
        if (took > 300) duel.ouch();
        burstRest = 1.1f;
        if (!bare()) hurtBurst += took;
        if (act == HOLD && (gripped -= took) <= 0) knock();
        if (stage == 0 && hp <= gates[1]) {
            if (act != TUMBLE) shift();
        } else if (stage == 1 && hp <= lastHp && act != PANIC && !bare()) {
            settleAll();
            begin(PANIC);
        } else if (hurtBurst > 420 && act == IDLE) wink();
        return took;
    }

    /** 被院子、被他自己的把戏伤着：不打折扣 */
    void harm(float amount) {
        if (!open()) return;
        hurt(amount / (bare() ? 1 : act == TILT ? 0.8f : 0.52f), false, 0);
    }

    @Override
    void unsettle(float amount) {
        super.unsettle(amount * (diff == 0 ? 1.25f : diff == 2 ? 0.80f : 1.0f));
    }

    @Override
    void parried() {
        unsettle(0.22f);
    }

    /** 架势散了：一屁股坐下去，两眼冒星 */
    @Override
    void collapse() {
        if (act == PANIC || act == SWAP || act == TILT) {
            poise = 0.6f;
            return;
        }
        if (act == HOLD) knock();
        else dizzy(2.6f);
    }

    @Override
    void retry() {
        if (state != FIGHT && state != SHIFT) return;
        state = FIGHT;
        hp = shown = gates[stage];
        poise = 0;
        settleAll();
        yard.clear();
        java.util.Arrays.fill(yard.lost, false);
        yard.lay();
        x = yard.now(1000);
        y = 0;
        begin(IDLE);
        rest = 1.6f;
    }

    // ---------------------------------------------------------------- 起落

    void arrive() {
        state = ENTER;
        age = t = clock = 0;
        stage = 0;
        hp = shown = gates[0];
        poise = 0;
        shown0 = 0;
        x = 1130 + 186;
        y = 0;
        vx = vy = 0;
        settleAll();
        body.bloom = 0;
        body.gone = 0;
        body.size = 1;
        body.jar = true;
        act = IDLE;
    }

    /** 把正在演的一切收干净：门、珠子、玩具、歪着的院子 */
    void settleAll() {
        for (Orb o : orbs) o.live = false;
        for (Toy o : toys) o.live = false;
        for (Wave w : waves) w.live = false;
        for (Spill s : spills) s.live = false;
        for (World.Mass m : decks) m.gone = 1;
        holeA.want = holeB.want = 0;
        reaching = 0;
        hidden = false;
        seated = false;
        if (gripping != null) {
            if (gripping.state == Yard.AWAY || gripping.state == Yard.RISING) {
                gripping.state = Yard.FALLING;
                gripping.t = 0;
            }
            gripping = null;
        }
        ring = null;
        linked = false;
        tiltWant = 0;
        pourWant = 0;
        finger = -1;
        crease = 0;
        train = -1;
        grounded = false;
        body.spin = 0;
    }

    void rest(float seconds) {
        rest = seconds;
    }

    void hurtTo(float left) {
        hp = left;
    }

    void begin(int a) {
        if (a != FLICK) linked = false;
        act = a;
        t = 0;
        beat = 0;
        beatAt = 0;
        body.spin = 0;
        if (!MOVES[a].isEmpty()) {
            move = a;
            moveAge = 0;
        }
        if (a != IDLE && a != HOLD) seated = false;
        hidden = false;
    }

    /** 摔坐在地上晕一会儿 */
    void dizzy(float seconds) {
        if (state != FIGHT) return;
        if (act == HOLD) release(false);
        holeA.want = holeB.want = 0;
        reaching = 0;
        begin(BARE);
        rest = seconds * (diff == 0 ? 1.25f : diff == 2 ? 0.80f : 1.0f);
        hurtBurst = 0;
        vy = Math.max(vy, 260);
        grounded = false;
        body.squash(-4);
        duel.shake(0.4f);
        duel.cue(Cue.SMASH, 1);
        duel.motes.burst(Motes.GLOW, x, y + 100, 12, 220, 0, 5, 0.8f, 0xFFFFE08A, 0xFFFFF6D8);
    }

    /** 被掀到天上去 */
    void toss(float up, float away) {
        if (state != FIGHT || !open()) return;
        if (act == HOLD) release(false);
        begin(TUMBLE);
        vy = up;
        vx = away;
        grounded = false;
        y += 6;
        duel.cue(Cue.SPRING, 0);
    }

    /** 躲进珠子里，从别处钻出来 */
    void wink() {
        if (act != IDLE) return;
        begin(WINK);
        hurtBurst = 0;
        duel.cue(Cue.WHOOSH, 1);
        sparkle(18);
    }

    void sparkle(int n) {
        duel.motes.burst(Motes.GLOW, x, y + 66, n, 260, 0, 5, 0.6f, 0xFFBFD0FF, 0xFFFFF0C8);
        duel.motes.ring(x, y + 66, 120, 0.5f, 6, 0, 0xB0C8D4FF);
    }

    /** 血见了底一半：小院从珠子外头看是什么样，他这就让你看 */
    private void shift() {
        settleAll();
        state = SHIFT;
        age = t = 0;
        poise = 0;
        act = IDLE;
        duel.shifting();
    }

    void shiftNow() {
        hp = gates[1];
        shift();
    }

    /** 转完了：须弥 */
    void risen() {
        state = FIGHT;
        stage = 1;
        begin(IDLE);
        rest = 1.0f;
        shown0 = 0;
        past[0] = past[1] = -1;
    }

    // ================================================================ 每一步

    /** 主角的真实位置 */
    private float hx, hy;

    void step(float dt) {
        clock += dt;
        t += dt;
        age += dt;
        moveAge += dt;
        settle(dt);
        shown = M.approach(shown, hp, 3, dt);
        flash = M.approach(flash, 0, 9, dt);
        burstRest -= dt;
        if (burstRest <= 0) hurtBurst = Math.max(0, hurtBurst - 300 * dt);
        hx = duel.hero.x * yard.world.side;
        hy = duel.hero.y;
        body.dark = 0;
        if (state == FIGHT) {
            pose(KidBody.CALM);
            fight(dt);
        }
        things(dt);
        motion(dt);
        body.flash = 0.16f * flash;
        body.step(dt, vx, vy, (vx - lastVX) / dt * 0.02f, (vy - lastVY) / dt * 0.02f);
        lastVX = vx;
        lastVY = vy;
    }

    /** 平常站着的样子；各招在上头再改 */
    private void pose(int face) {
        body.whole = -1;
        body.face = face;
        body.handN = body.handF = KidBody.REST;
        body.nx = 34;
        body.ny = -190;
        body.fx = 6;
        body.fy = -188;
        body.lean = body.nod = 0;
        body.legs = stage == 1 ? 3 : 0;
        if (stage == 1) {
            body.nx = 120;
            body.ny = -120;
            body.fx = -120;
            body.fy = -100;
            body.handN = body.handF = KidBody.OPEN;
        }
        if (!grounded && stage == 0) {
            body.legs = 2;
            body.nx = 150;
            body.ny = 10;
            body.fx = -120;
            body.fy = 50;
            body.handN = body.handF = KidBody.OPEN;
        }
    }

    private void look(float at) {
        if (Math.abs(at - x) > 12) body.dir = at > x ? 1 : -1;
    }

    private void fight(float dt) {
        switch (act) {
            case IDLE:
                idle(dt);
                break;
            case FLICK:
                flick(dt);
                break;
            case PAIR:
                pair(dt);
                break;
            case PACK:
                pack(dt);
                break;
            case HOLD:
                hold(dt);
                break;
            case GROW:
                grow(dt);
                break;
            case HIDE:
                hide(dt);
                break;
            case TILT:
                tilt(dt);
                break;
            case SNAP:
                snap(dt);
                break;
            case POUR:
                pour(dt);
                break;
            case SWAP:
                swap(dt);
                break;
            case PANIC:
                panic(dt);
                break;
            case WINK:
                body.gone = t < 0.16f ? t / 0.16f : t > 0.42f ? M.smooth(0.60f, 0.42f, t) : 1;
                if (t > 0.30f && beat == 0) {
                    beat = 1;
                    float far = hx + (hx > Yard.WIDE / 2 ? -1 : 1) * rng.range(700, 1000);
                    x = M.clamp(far, 260, 3340);
                    y = stage == 1 ? 120 : Math.max(0, yard.floor(x, 60));
                    vx = vy = 0;
                    sparkle(18);
                }
                if (t > 0.62f) {
                    body.gone = 0;
                    begin(IDLE);
                    rest = 0.35f;
                }
                break;
            case BARE:
                body.whole = KidArt.S_DIZZY;
                vx = M.approach(vx, 0, 6, dt);
                if (t > rest && grounded) {
                    body.squash(5);
                    begin(IDLE);
                    rest = 0.5f;
                    body.face = KidBody.POUT;
                }
                break;
            case TUMBLE:
                body.face = KidBody.GASP;
                body.legs = 2;
                body.spin += dt * 5.4f * (vx > 0 ? -1 : 1);
                if (t > 0.1f && grounded) {
                    body.spin = 0;
                    duel.shake(0.4f);
                    dizzy(1.7f);
                }
                break;
            case HELPLESS:
                body.face = KidBody.GASP;
                body.legs = 3;
                body.spin = 0.35f * M.sin(t * 1.1f);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 走动

    /** 蹦到 (tx,ty) */
    private void hop(float tx, float ty) {
        tx = M.clamp(tx, 60, Yard.WIDE - 60);
        float d = Math.abs(tx - x), time = 0.46f + d / 1700, up = Math.max(0, ty - y);
        time += up / 1500;
        vx = (tx - x) / time;
        vy = (ty - y) / time + 0.5f * FALL_G * time;
        grounded = false;
        seated = false;
        body.squash(5);
        look(tx);
        duel.cue(Cue.JUMP, 1);
        duel.motes.burst(Motes.CHIP, x, y + 4, 5, 120, 0, 3, 0.4f, 0xFFB09A80, 0xFFD8C8A8);
    }

    private static final float FALL_G = 2100;

    private void motion(float dt) {
        if (state == ENTER || state == SHIFT || state == FALL || act == HELPLESS) return;
        if (seated) {
            vx = yard.seatVX();
            vy = yard.seatVY();
            x = yard.seatX();
            y = yard.seatY() + 4;
            return;
        }
        if (stage == 1 && act != BARE && act != TUMBLE && act != TILT) { // 须弥：脚不沾地
            float wx = M.clamp(goX, 130, Yard.WIDE - 130), wy = goY + 16 * M.sin(clock * 1.9f);
            vx += ((wx - x) * 9 - vx * 5.2f) * dt;
            vy += ((wy - y) * 14 - vy * 6.4f) * dt;
            vx = M.clamp(vx, -1150, 1150);
            x += vx * dt;
            y += vy * dt;
            grounded = false;
            return;
        }
        if (act == TILT && Math.abs(yard.tilt) > 0.08f) vx = M.approach(vx, 460 * Math.signum(yard.tilt), 1.6f, dt);
        float py = y;
        x += vx * dt;
        if (!grounded) {
            vy -= FALL_G * dt;
            y += vy * dt;
        }
        float g = yard.floor(x, Math.max(py, y) + (grounded ? 26 : 2));
        if (grounded) {
            if (g < y - 26) grounded = false;
            else y = g;
        } else if (vy <= 0 && y <= g) {
            y = g;
            float hard = -vy;
            vy = 0;
            if (act != TILT) vx = 0;
            grounded = true;
            body.squash(-3 - hard / 260);
            duel.motes.burst(Motes.CHIP, x, y + 4, 6, 150, 0, 3, 0.4f, 0xFFB09A80, 0xFFD8C8A8);
            duel.kidLanded(hard);
        }
        if (x < 24) x = Yard.WIDE - 40; // 院门相通
        else if (x > Yard.WIDE - 24) x = 40;
        if (y < -420) { // 掉进空的那一块：从天上落回来
            x = M.clamp(hx + 500 * (hx > 1800 ? -1 : 1), 300, 3300);
            y = 900;
            vy = -200;
            vx = 0;
        }
    }

    private float goX, goY;

    /** 两招之间：蹦到院子里某样东西上玩，跟人隔着一段 */
    private void idle(float dt) {
        if (stage == 1) {
            float side = x > hx ? 1 : -1;
            if (hx + side * 460 > 3400 || hx + side * 460 < 200) side = -side;
            goX = hx + side * (430 + 90 * M.sin(clock * 0.7f));
            goY = 110 + 50 * M.sin(clock * 1.1f);
            look(hx);
            body.face = KidBody.GRIN;
            if (t > rest) next();
            return;
        }
        if (seated) {
            body.whole = KidArt.S_RIDE;
            look(hx);
            if (t > rest + 0.5f) next();
            return;
        }
        if (!grounded) {
            body.face = KidBody.GASP;
            return;
        }
        vx = M.approach(vx, 0, 10, dt);
        look(hx);
        body.face = hurtBurst > 60 ? KidBody.POUT : KidBody.GRIN;
        if (hurtBurst > 60) body.whole = -1;
        if (beat == 0 && t > 0.18f) {
            beat = 1;
            World.Mass on = duel.hero.feet;
            float sx = yard.now(Yard.SAW_X), d = hx - sx;
            if (on == yard.plank && Math.abs(d) > 80 && rng.next() < 0.75f) { // 你站在跷跷板这头，他就往那头跳
                hop(sx - 185 * Math.signum(d), Yard.SAW_Y + 60);
                return;
            }
            float r = rng.next();
            if (r < 0.16f && Math.abs(hx - yard.seatX()) > 420) {
                hop(yard.seatX(), yard.seatY() + 10);
                aimSeat = true;
                return;
            }
            float[] s = SPOTS[rng.below(SPOTS.length)];
            float tx = yard.now(s[0]), ty = s[1];
            if (r < 0.55f || Math.abs(tx - hx) < 330 || Math.abs(tx - x) > 1500) { // 地上
                float side = x > hx ? 1 : -1;
                tx = hx + side * rng.range(430, 620);
                if (tx > 3380 || tx < 220) tx = hx - side * rng.range(430, 620);
                ty = 0;
                if (yard.floor(tx, 40) < -10) tx = x;
            }
            hop(tx, ty);
        } else if (t > rest) {
            aimSeat = false;
            next();
        }
    }

    boolean aimSeat;
    /** 爱去的地方：墙头、跷跷板、树枝、树屋、屋顶 */
    private static final float[][] SPOTS = {{420, 198}, {760, 198}, {960, 40}, {1300, 90}, {1910, 392}, {2330, 372}, {2560, 470}, {2650, 720}, {2100, 800}, {3300, 118}};

    private void next() {
        int a;
        if (want >= 0) a = want;
        else if (stage == 0) a = shown0 < 5 ? new int[]{FLICK, PACK, PAIR, GROW, HIDE}[shown0] : pick(FLICK, PAIR, PACK, GROW, HIDE);
        else a = shown0 < 4 ? new int[]{SNAP, TILT, POUR, SWAP}[shown0] : pick(SNAP, TILT, POUR, SWAP, FLICK, PAIR);
        shown0++;
        past[1] = past[0];
        past[0] = a;
        begin(a);
    }

    private int pick(int... from) {
        for (int k = 0; k < 20; k++) {
            int a = from[rng.below(from.length)];
            if (a != past[0] && a != past[1]) return a;
        }
        return from[0];
    }

    private void done(float wait) {
        begin(IDLE);
        float ds = diff == 0 ? 1.35f : diff == 2 ? 0.72f : 1.0f;
        rest = wait * (stage == 1 ? 0.8f : 1) * (1 - 0.45f * heat()) * ds;
    }

    /** 这一段打到几成了：越往后歇得越短，招还会叠着来 */
    float heat() {
        return stage == 0 ? M.clamp((gates[0] - hp) / (gates[0] - gates[1]), 0, 1) : M.clamp((gates[1] - hp) / (gates[1] - lastHp), 0, 1);
    }

    /** 弹珠是从门里绕着出来的：门还开着就接着弹 */
    boolean linked;

    // ================================================================ 弹珠

    /** 一颗弹珠：滚、弹、过门、被打回去 */
    static final class Orb {
        boolean live, mine, bouncy;
        int cell, hits;
        float x, y, vx, vy, r, spin, t, life, warp;
    }

    final Orb[] orbs = new Orb[10];

    Orb orb(float x, float y, float vx, float vy, float r, boolean bouncy) {
        for (Orb o : orbs) {
            if (o.live) continue;
            o.live = true;
            o.mine = false;
            o.bouncy = bouncy;
            o.cell = rng.below(12);
            o.hits = 0;
            o.x = x;
            o.y = y;
            o.vx = vx;
            o.vy = vy;
            o.r = r;
            o.t = 0;
            o.life = 5.2f;
            o.warp = 0;
            return o;
        }
        return orbs[0];
    }

    /** 瞄着的那条线（画虚线用）：起点、方向；0 是没在瞄 */
    float aim;

    private void flick(float dt) {
        int n = stage == 0 ? (hp > gates[0] * 0.8f ? 2 : 3) : 4;
        if (diff == 0) n = Math.max(2, n - 1);
        else if (diff == 2 && stage == 1) n++;
        float gap = stage == 0 ? 0.55f : 0.44f, first = 0.72f;
        if (stage == 1) {
            goX = x;
            goY = 26;
            if (y > 60) t = Math.min(t, 0.2f);
        }
        look(hx);
        boolean down = grounded || stage == 1;
        body.whole = down ? KidArt.S_CROUCH : -1;
        if (down) vx = M.approach(vx, 0, 12, dt);
        if (!grounded && stage == 0) t = Math.min(t, 0.1f);
        if (stage == 0 && grounded && t < 0.08f && beatAt == 0 && Math.abs(x - hx) < 230) { // 贴着脸弹没意思：先蹦开
            float side = x > hx ? 1 : -1, tx = hx + side * 470;
            if (tx > 3380 || tx < 220) tx = hx - side * 470;
            beatAt = 1;
            hop(tx, 0);
        }
        if (linked) {
            first = 0.95f;
            if (down && beatAt < 2 && t > 0.10f) { // 一头挪到自己手边，一头挪到人的另一侧
                beatAt = 2;
                open(holeA, x + 170 * body.dir, y + 66);
                float side = x > hx ? -1 : 1, bx = hx + side * 560;
                if (bx < 150 || bx > Yard.WIDE - 150) bx = hx - side * 560;
                holeB.open = 0;
                open(holeB, bx, Math.max(yard.floor(bx, hy + 40), 0) + 120);
                duel.cue(Cue.SEAL, 0);
            }
            holeRest = 1;
        }
        float into = t - first - gap * beat;
        aim = beat < n && t > 0.12f ? M.smooth(-0.6f, -0.1f, into) : 0;
        if (beat < n && into >= 0) {
            boolean hopper = beat % 2 == 1;
            float s = (stage == 0 ? 690 : 800) + 40 * beat + 70 * heat();
            orb(x + 66 * body.dir, y + 34, s * body.dir, hopper ? 760 : 60, hopper ? 32 : 38, hopper);
            beat++;
            body.squash(4);
            duel.cue(Cue.DART, 2);
            duel.motes.burst(Motes.SPARK, x + 60 * body.dir, y + 30, 6, 300, 0, 3, 0.3f, 0xFFFFF0C0, 0xFFBFD8FF);
        }
        if (t > first + gap * n + 0.35f) {
            aim = 0;
            linked = false;
            done(1.0f);
        }
    }

    /** 珠子打回他身上 */
    private void struckBy(Orb o) {
        o.live = false;
        shatter(o.x, o.y, o.cell, 1);
        duel.hitStop(0.07f);
        duel.shake(0.6f);
        if (act == PANIC || act == SWAP) {
            harm(300);
            return;
        }
        harm(340);
        if (state == FIGHT) dizzy(1.9f);
    }

    /** 一颗珠子碎开：玻璃渣和里头那处天地的光 */
    void shatter(float px, float py, int cell, float k) {
        int c = Marbles.LIGHT[Math.floorMod(cell, 12)];
        duel.motes.burst(Motes.CHIP, px, py, (int) (12 * k), 380 * k, 0, 5, 0.7f, 0xFFE8F2FF, c);
        duel.motes.burst(Motes.GLOW, px, py, (int) (9 * k), 220 * k, 0, 6, 0.6f, c, -1);
        duel.motes.ring(px, py, 150 * k, 0.4f, 6, 0, M.alpha(c, 0.8f));
        duel.cue(Cue.BURST, 1);
    }

    private void orbs(float dt) {
        World w = yard.world;
        for (Orb o : orbs) {
            if (!o.live) continue;
            o.t += dt;
            o.warp -= dt;
            o.life -= dt;
            if (o.life < 0) {
                o.live = false;
                shatter(o.x, o.y, o.cell, 0.4f);
                continue;
            }
            if (o.mine) { // 打回去的：直奔他而去
                float dx = x - o.x, dy = y + 60 - o.y, d = M.hypot(dx, dy) + 1;
                float s = 1500;
                o.vx = M.approach(o.vx, dx / d * s, 9, dt);
                o.vy = M.approach(o.vy, dy / d * s, 9, dt);
                o.x += o.vx * dt;
                o.y += o.vy * dt;
                o.spin += o.vx * dt / o.r;
                if (d < o.r + 56 && open()) struckBy(o);
                continue;
            }
            float py = o.y;
            o.vy -= 1900 * dt;
            o.vx += 900 * M.sin(yard.tilt) * dt;
            o.x += o.vx * dt;
            o.y += o.vy * dt;
            float g = yard.floor(o.x, Math.max(py, o.y) - o.r + 14);
            if (o.y - o.r <= g && o.vy <= 0) {
                o.y = g + o.r;
                if (o.bouncy) {
                    o.vy = 780;
                    duel.cueAt(Cue.TICK, 2, o.x);
                } else o.vy = o.vy < -300 ? -o.vy * 0.35f : 0;
            }
            o.spin += o.vx * dt / o.r;
            if (o.x < 20) {
                o.x += Yard.WIDE - 44;
                yard.gateGlow = 1;
            } else if (o.x > Yard.WIDE - 20) {
                o.x -= Yard.WIDE - 44;
                yard.gateGlow = 1;
            }
            if (o.y < -500) {
                o.live = false;
                continue;
            }
            through(o);
            if (Nemesis.strike(duel.hero, duel.combat, w, o.x - o.r * 0.8f, o.x + o.r * 0.8f, o.y - o.r * 0.8f, o.y + o.r * 0.8f, MARBLE)) {
                if (duel.combat.touched == Combat.PARRIED) returned(o);
                else {
                    o.live = false;
                    shatter(o.x, o.y, o.cell, 0.7f);
                }
            }
        }
    }

    private void through(Orb o) {
        if (o.warp > 0 || holeA.open < 0.8f || holeB.open < 0.8f) return;
        Hole a = M.hypot(o.x - holeA.x, o.y - holeA.y) < 60 ? holeA : M.hypot(o.x - holeB.x, o.y - holeB.y) < 60 ? holeB : null;
        if (a == null) return;
        Hole b = a == holeA ? holeB : holeA;
        o.x = b.x;
        o.y = b.y;
        o.warp = 0.6f;
        if (linked && a == holeA) { // 从那头出来，奔着人去
            o.vx = Math.abs(o.vx) * (hx > b.x ? 1 : -1);
            o.vy = o.bouncy ? 620 : 40;
            duel.cueAt(Cue.DART, 2, b.x);
            duel.motes.ring(b.x, b.y, 110, 0.35f, 6, 0, M.alpha(Marbles.LIGHT[b.cell], 0.9f));
        }
    }

    /** 打回去 */
    void returned(Orb o) {
        o.mine = true;
        o.life = 3;
        o.vx = 1500 * Math.signum(x - o.x);
        o.vy = 300;
        duel.motes.ring(o.x, o.y, 130, 0.35f, 7, 0, 0xE0FFF0C0);
        duel.motes.burst(Motes.SPARK, o.x, o.y, 14, 620, 0, 4, 0.35f, 0xFFFFF2C8, 0xFFFFC27A);
        duel.cue(Cue.DISC, 1);
        duel.hitStop(0.06f);
        duel.shake(0.35f);
    }

    // ================================================================ 连珠

    /** 一颗珠子张成的门 */
    static final class Hole {
        float x, y, open, want, spin, life;
        int cell;
    }

    final Hole holeA = new Hole(), holeB = new Hole();
    /** 从门里伸出来的那只手：朝哪边、伸出来几成 */
    float reaching, reachDir = 1, holeRest;
    private float punchT;

    private void pair(float dt) {
        int n = stage == 0 ? 3 : 4;
        float first = 0.95f, gap = stage == 0 ? 1.28f : 1.06f, strike = 0.80f;
        look(hx);
        vx = M.approach(vx, 0, 10, dt);
        if (stage == 1) {
            goX = x;
            goY = 60;
        }
        body.face = KidBody.GRIN;
        if (t < 0.45f) { // 掏出两颗，一左一右甩出去
            body.nx = 170;
            body.ny = 10;
            body.handN = KidBody.PINCH;
            body.lean = -0.08f;
        } else {
            body.nx = 178;
            body.ny = -46;
            body.handN = t < 0.7f ? KidBody.FLUNG : KidBody.FIST;
            body.lean = 0.10f + 0.12f * reaching;
        }
        if (t > 0.45f && beat == 0) {
            beat = 1;
            open(holeA, x + 112 * body.dir, y + 74);
            holeB.cell = holeA.cell + 5;
            duel.cue(Cue.SEAL, 0);
            punchT = 0;
        }
        int k = (int) ((t - first) / gap);
        float u = t - first - k * gap;
        if (t > first && k < n) {
            if (beat == 1 + k) { // 另一头开在人身边：身后、头顶、跟前轮着来
                beat++;
                int side = k % 3 == 1 ? 1 : -1;
                reachDir = -side * yard.world.side;
                float bx = hx + side * yard.world.side * 200;
                if (bx < 90 || bx > Yard.WIDE - 90) {
                    reachDir = -reachDir;
                    bx = 2 * hx - bx;
                }
                holeB.open = 0;
                open(holeB, bx, hy + 74);
                holeB.want = 1;
                duel.cue(Cue.WIND, 1);
            }
            if (u < strike * 0.62f) { // 先跟着人，再定住
                holeB.x = M.approach(holeB.x, M.clamp(hx - reachDir * 200, 80, Yard.WIDE - 80), 7, dt);
                holeB.y = M.approach(holeB.y, Math.max(hy + 72, 60), 7, dt);
            }
            float was = reaching;
            reaching = u < strike ? 0 : u < strike + 0.07f ? (u - strike) / 0.07f : M.smooth(strike + 0.48f, strike + 0.26f, u);
            if (was <= 0 && reaching > 0) {
                duel.cue(Cue.THROW, 0);
                duel.shake(0.25f);
            }
            duel.warn(holeB.x + Math.min(0, reachDir * REACH), holeB.x + Math.max(0, reachDir * REACH), holeB.y - 40, holeB.y + 40, strike - u);
            if (u > strike && u < strike + 0.22f) Nemesis.strike(duel.hero, duel.combat, yard.world, holeB.x + Math.min(0, reachDir * REACH), holeB.x + Math.max(0, reachDir * REACH), holeB.y - 34, holeB.y + 34, PUNCH);
        } else reaching = 0;
        if (t > first + gap * n + 0.2f) {
            holeRest = 5;
            if (heat() > 0.4f) { // 不收门，接着往门里弹
                linked = true;
                begin(FLICK);
            } else done(0.9f);
        }
    }

    static final float REACH = 236;

    private void open(Hole h, float px, float py) {
        h.x = px;
        h.y = py;
        h.want = 1;
        h.life = 12;
        h.cell = rng.below(12);
        duel.motes.ring(px, py, 90, 0.4f, 5, 0, M.alpha(Marbles.LIGHT[h.cell], 0.9f));
    }

    /** 抓着他伸过来的手，把人从门里拽出来 */
    void yanked() {
        x = holeB.x;
        y = Math.max(0, holeB.y - 60);
        vx = 240 * reachDir;
        sparkle(22);
        reaching = 0;
        harm(260);
        if (state == FIGHT) dizzy(2.2f);
        duel.say("拽出来了");
        duel.hitStop(0.09f);
        duel.shake(0.5f);
    }

    private void holes(float dt) {
        for (int i = 0; i < 2; i++) {
            Hole h = i == 0 ? holeA : holeB;
            h.life -= dt;
            if (act != PAIR && (holeRest <= 0 || h.life <= 0)) h.want = 0;
            h.open = M.approach(h.open, h.want, h.want > 0 ? 11 : 9, dt);
            h.spin += dt * 1.6f;
        }
        if (act != PAIR) holeRest -= dt;
    }

    // ================================================================ 收珠

    Yard.Block ring, gripping;
    float ringAge, gripped;

    private void pack(float dt) {
        look(hx);
        vx = M.approach(vx, 0, 10, dt);
        if (stage == 1) {
            goX = x;
            goY = 90;
        }
        float at = 1.20f;
        if (beat == 0 && (grounded || stage == 1)) {
            Yard.Block b = yard.at(hx);
            if (b == null) b = yard.at(M.clamp(hx, 260, 3340));
            if (b == null || b.state != Yard.WHOLE || yard.lost[b.i]) {
                done(0.3f);
                return;
            }
            if (Math.abs(x - b.mid()) < 260 && stage == 0) { // 自己先让开
                hop(b.mid() + 420 * (b.mid() > 1800 ? -1 : 1), 0);
                t = 0;
                beat = 0;
                if (!grounded && age > 0) moved++;
                if (moved < 2) return;
            }
            moved = 0;
            ring = b;
            ringAge = 0;
            beat = 1;
            t = 0;
            duel.cue(Cue.RITE, 0);
        }
        if (beat == 0) return;
        body.whole = KidArt.S_LIFT;
        ringAge = t / at;
        duel.warn(ring.x(), ring.x() + Yard.BLOCK, -20, 300, at - t);
        if (t > at && beat == 1) {
            beat = 2;
            float l = ring.x();
            if (hx > l - 6 && hx < l + Yard.BLOCK + 6 && hy < 250) duel.combat.wound(duel.hero.x + 10, hy + 30, PACKED);
            ring.state = Yard.RISING;
            ring.t = 0;
            ring.toX = x + 40 * body.dir;
            ring.toY = y + 128;
            gripping = ring;
            gripped = 90;
            yard.lay();
            duel.cue(Cue.VOID, 0);
            duel.shake(0.6f);
            for (int i = 0; i < 16; i++) duel.motes.emit(Motes.CHIP, l + Yard.BLOCK * M.hash(i * 3), 6, (ring.toX - ring.mid()) * 0.7f, 420 + 300 * M.hash(i * 5), 5, 0.8f, 0xFFA89880);
        }
        if (t > at + 0.7f) {
            ring = null;
            begin(HOLD);
        }
    }

    private int moved;

    /** 攥着那块地到处显摆：打疼他，珠子就脱手 */
    private void hold(float dt) {
        body.face = KidBody.GRIN;
        body.handN = KidBody.PINCH;
        body.nx = 150;
        body.ny = 34;
        look(hx);
        if (stage == 1) {
            goX = hx + 480 * (x > hx ? 1 : -1);
            goY = 150;
        } else if (grounded) {
            vx = M.approach(vx, 0, 10, dt);
            if (t - beatAt > 1.35f) {
                beatAt = t;
                beat++;
                float side = x > hx ? 1 : -1, tx = hx + side * rng.range(460, 640);
                if (tx > 3380 || tx < 220) tx = hx - side * rng.range(460, 640);
                hop(tx, 0);
            }
        }
        if (t > 5.2f) {
            release(true);
            done(0.8f);
        }
    }

    /** 珠子脱手：那块地变回一小坨，砸在他自己头上 */
    private void knock() {
        Yard.Block b = gripping;
        if (b == null) return;
        dropped = 0.42f;
        droppedX = x;
        droppedY = y;
        duel.say("脱手了");
        begin(IDLE);
        rest = 9;
        vx = 0;
        body.face = KidBody.GASP;
        shatter(body.dir * 40 + x, y + 128, rng.below(12), 1);
    }

    /** 正往他头上落的那坨地；小于 0 就是没有 */
    float dropped = -1, droppedX, droppedY;

    private void release(boolean gently) {
        if (gripping == null) return;
        gripping.state = Yard.FALLING;
        gripping.t = 0;
        gripping = null;
        if (gently) duel.cue(Cue.SEAL, 1);
    }

    private void gripped(float dt) {
        if (gripping != null && gripping.state == Yard.RISING) {
            gripping.toX = x + 40 * body.dir;
            gripping.toY = y + 128;
        }
        if (dropped < 0) return;
        body.face = KidBody.GASP;
        body.nod = -0.25f;
        dropped -= dt;
        if (dropped >= 0) return;
        dropped = -1;
        duel.shake(0.8f);
        duel.cue(Cue.SLAM, 0);
        duel.motes.burst(Motes.CHIP, x, y + 90, 22, 460, 0, 6, 0.8f, 0xFFB8A488, 0xFF8FA860);
        release(false);
        harm(420);
        if (state == FIGHT) dizzy(2.4f);
    }

    // ================================================================ 放珠

    static final int BLOCK = 0, TOP = 1, LOCO = 2, CAR = 3, TUB = 4, PUNCHER = 5;

    /** 变大的玩具 */
    static final class Toy {
        boolean live, mine;
        int kind, art, deck;
        float x, y, vx, vy, k, rot, t, life, fall, w, h, rest;
    }

    final Toy[] toys = new Toy[14];
    final World.Mass[] decks = new World.Mass[8];
    private static final int[] BRICKS = {YardArt.T_CUBE, YardArt.T_BRICK, YardArt.T_DRUM, YardArt.T_ARCH};
    private static final float[] BRICK_W = {136, 272, 118, 272}, BRICK_H = {122, 116, 152, 146};
    int grown;
    /** 火车还有多久开出来、从哪边；负数就是没有 */
    float train = -1, trainDir = 1;

    Toy toy(int kind, float x, float y) {
        for (Toy o : toys) {
            if (o.live) continue;
            o.live = true;
            o.mine = false;
            o.kind = kind;
            o.x = x;
            o.y = y;
            o.vx = o.vy = o.rot = o.t = o.rest = 0;
            o.k = 1;
            o.deck = -1;
            o.life = 99;
            o.fall = 0;
            return o;
        }
        return toys[0];
    }

    private void grow(float dt) {
        look(hx);
        vx = M.approach(vx, 0, 10, dt);
        body.face = KidBody.GRIN;
        if (t < 0.5f) {
            body.handN = KidBody.PINCH;
            body.nx = 160;
            body.ny = 40;
            body.nod = -0.1f;
            return;
        }
        int kind = grown % 3;
        if (kind == 0) { // 积木一块一块从天上掉
            int n = 4;
            body.handN = KidBody.FLUNG;
            body.nx = 150;
            body.ny = 70;
            if (beat < n && t > 0.6f + 0.62f * beat) {
                int i = (beat + grown / 3) % 4;
                Toy o = toy(BLOCK, M.clamp(hx + duel.hero.vx * yard.world.side * 0.30f, 180, Yard.WIDE - 180), 980);
                o.art = i;
                o.w = BRICK_W[i];
                o.h = BRICK_H[i];
                o.fall = 0.86f; // 影子先到
                o.life = 9;
                beat++;
                body.squash(3);
                duel.cue(Cue.SEAL, 0);
            }
            if (t > 0.6f + 0.62f * n + 0.7f) {
                grown++;
                done(1.0f);
            }
        } else if (kind == 1) { // 陀螺满院子转
            body.handN = KidBody.FLUNG;
            body.nx = 178;
            body.ny = -20;
            if (beat == 0) {
                beat = 1;
                Toy o = toy(TOP, x + 90 * body.dir, y + 30);
                o.vx = 260 * body.dir;
                o.vy = 420;
                o.w = 150;
                o.h = 190;
                o.life = 7;
                duel.cue(Cue.SWING, 2);
            }
            if (t > 1.6f) {
                grown++;
                done(2.2f);
            }
        } else { // 发条火车，从一扇门开进来
            body.handN = KidBody.POINT;
            body.nx = 190;
            body.ny = -10;
            if (beat == 0) {
                beat = 1;
                trainDir = hx > Yard.WIDE / 2 ? 1 : -1;
                train = 1.25f;
                duel.cue(Cue.TOLL, 1);
                duel.say("呜——");
            }
            look(trainDir > 0 ? 0 : Yard.WIDE);
            if (t > 1.9f) {
                grown++;
                done(3.4f);
            }
        }
    }

    private void toys(float dt) {
        World w = yard.world;
        if (train >= 0) {
            yard.gateGlow = Math.max(yard.gateGlow, 1 - train);
            float gx = trainDir > 0 ? 40 : Yard.WIDE - 40;
            duel.warn(trainDir > 0 ? 0 : gx - 300, trainDir > 0 ? gx + 300 : Yard.WIDE, 0, 130, train);
            train -= dt;
            if (train < 0) {
                for (int i = 0; i < 3; i++) {
                    Toy o = toy(i == 0 ? LOCO : CAR, gx - trainDir * (i == 0 ? 0 : 60 + 172 * i), 0);
                    o.art = i;
                    o.vx = 700 * trainDir;
                    o.life = 9.4f;
                    o.w = i == 0 ? 236 : 128;
                    o.h = i == 0 ? 158 : 126;
                    o.deck = 4 + i;
                }
                duel.cue(Cue.RIDE, 1);
            }
        }
        boolean moved = false;
        for (Toy o : toys) {
            if (!o.live) continue;
            o.t += dt;
            o.life -= dt;
            o.rest -= dt;
            switch (o.kind) {
                case BLOCK:
                    block(o, dt, w);
                    break;
                case TOP:
                    top(o, dt, w);
                    break;
                case LOCO:
                case CAR:
                    float px = o.x;
                    o.x += o.vx * dt;
                    if (o.x < -60 || o.x > Yard.WIDE + 60) { // 从这头出去，那头进来
                        o.x -= (Yard.WIDE + 120) * Math.signum(o.vx);
                        px = o.x;
                    }
                    Yard.Block under = yard.at(o.x);
                    o.y = under != null && (under.state != Yard.WHOLE || yard.lost[under.i]) ? M.approach(o.y, 26, 10, dt) : M.approach(o.y, 0, 14, dt); // 空的那块照样开过去
                    deck(o, o.w * 0.86f);
                    if (duel.hero.feet == decks[o.deck] && duel.hero.grounded) duel.carry(o.x - px);
                    if (o.life < 0) {
                        o.live = false;
                        decks[o.deck].gone = 1;
                        duel.motes.burst(Motes.GLOW, o.x, 70, 14, 260, 0, 7, 0.6f, 0xFFFFE0A0, 0xFFFF9A6A);
                        break;
                    }
                    if (o.kind == LOCO) {
                        float f = o.x + o.w * 0.42f * Math.signum(o.vx), b = o.x - o.w * 0.1f * Math.signum(o.vx);
                        if (o.t > 0.1f && hy < o.y + 104 && duel.hero.feet != decks[o.deck]) Nemesis.strike(duel.hero, duel.combat, w, Math.min(f, b), Math.max(f, b), 0, 96, TRAIN);
                        duel.warn(o.x + (o.vx > 0 ? 60 : -420), o.x + (o.vx > 0 ? 420 : -60), 0, 96, 0.3f);
                        if ((int) (o.t * 9) != (int) ((o.t - dt) * 9)) duel.motes.emit(Motes.GLOW, o.x + 62 * Math.signum(o.vx), 180, -o.vx * 0.12f, 130, 15, 0.9f, 0x80E8E0F0);
                    }
                    break;
                case TUB: // 歪着的时候从高处滚下来的桶
                    o.vx += (900 * M.sin(yard.tilt)) * dt;
                    o.x += o.vx * dt;
                    o.rot -= o.vx * dt / (o.h * 0.5f);
                    o.vy -= 1900 * dt;
                    o.y += o.vy * dt;
                    float g = yard.floor(o.x, o.y + 20);
                    if (g > -30 && o.y < g) {
                        o.y = g;
                        o.vy = -o.vy * 0.25f;
                    }
                    duel.warn(o.x + (o.vx > 0 ? -30 : -260), o.x + (o.vx > 0 ? 260 : 30), Math.max(0, o.y), o.y + 90, 0.2f);
                    if (Nemesis.strike(duel.hero, duel.combat, w, o.x - 40, o.x + 40, o.y + 4, o.y + 86, ROLL) || o.life < 0 || o.y < -400 || o.x < -40 || o.x > Yard.WIDE + 40) {
                        o.live = false;
                        crumble(o.x, o.y + 40);
                    }
                    break;
                default: // 弹簧拳套
                    if (o.t > 0.34f && o.t < 0.5f) Nemesis.strike(duel.hero, duel.combat, w, o.x + Math.min(0, o.vx * 210), o.x + Math.max(0, o.vx * 210), 20, 130, GLOVE);
                    if (o.t > 1.3f) o.live = false;
                    break;
            }
        }
    }

    private void crumble(float px, float py) {
        duel.motes.burst(Motes.CHIP, px, py, 14, 420, 0, 7, 0.8f, 0xFF9A6A3A, 0xFFC89A5A);
        duel.cueAt(Cue.SMASH, 0, px);
    }

    /** 给玩具配一块能站的顶 */
    private void deck(Toy o, float w) {
        World.Mass m = decks[o.deck];
        m.gone = -1;
        m.x0 = o.x - w / 2;
        m.x1 = o.x + w / 2;
        java.util.Arrays.fill(m.top, o.y + o.h);
    }

    private void block(Toy o, float dt, World w) {
        if (o.fall > 0) {
            float was = o.fall;
            o.fall -= dt;
            float g = Math.max(yard.floor(o.x, 420), 0);
            o.y = g + 1000 * M.clamp(o.fall / 0.30f, 0, 1.2f);
            duel.warn(o.x - o.w / 2, o.x + o.w / 2, 0, 200, o.fall);
            if (o.fall <= 0) {
                o.y = g;
                o.vy = 1;
                if (Nemesis.strike(duel.hero, duel.combat, w, o.x - o.w * 0.44f, o.x + o.w * 0.44f, g - 10, g + o.h, BRICK) && duel.combat.touched == Combat.PARRIED) {
                    o.live = false; // 借势：连积木一起弹碎
                    crumble(o.x, o.y + 60);
                    return;
                }
                duel.shake(0.55f);
                duel.cueAt(Cue.SLAM, 0, o.x);
                duel.motes.burst(Motes.CHIP, o.x, g + 6, 14, 330, 0, 5, 0.6f, 0xFFB8A488, 0xFFE0D0B0);
                if (Math.abs(x - o.x) < o.w * 0.5f && y < g + o.h && open()) toss(900, 200 * Math.signum(x - o.x + 1));
                o.deck = -1;
                for (int i = 0; i < 4; i++) if (decks[i].gone >= 0) {
                    o.deck = i;
                    decks[i].gone = -1;
                    break;
                }
                for (Toy q : toys) if (q != o && q.live && q.kind == BLOCK && q.fall <= 0 && o.deck < 0) q.life = Math.min(q.life, 0.01f);
            } else if (was > 0.30f && o.fall <= 0.30f) duel.cueAt(Cue.WHOOSH, 0, o.x);
            return;
        }
        float g = 0;
        Yard.Block b = yard.at(o.x);
        if (b != null && (b.state != Yard.WHOLE || yard.lost[b.i])) o.life = Math.min(o.life, 0.2f);
        o.vy = M.approach(o.vy, 0, 7, dt);
        if (o.deck >= 0) deck(o, o.w * 0.94f);
        if (o.life < 0) {
            o.live = false;
            if (o.deck >= 0) decks[o.deck].gone = 1;
            duel.motes.burst(Motes.GLOW, o.x, o.y + o.h / 2, 12, 240, 0, 6, 0.5f, 0xFFFFE6B0, 0xFFBFD0FF);
        }
    }

    private void top(Toy o, float dt, World w) {
        o.rot += dt * (26 + Math.abs(o.vx) * 0.02f);
        float tx = o.mine ? x : hx;
        o.vx += Math.signum(tx - o.x) * (o.mine ? 2600 : 760) * dt;
        o.vx = M.clamp(o.vx, o.mine ? -1300 : -560, o.mine ? 1300 : 560);
        o.vy -= 1900 * dt;
        o.x += o.vx * dt;
        o.y += o.vy * dt;
        float g = yard.floor(o.x, o.y + 24);
        if (o.y < g) {
            o.y = g;
            if (o.vy < -200) duel.motes.burst(Motes.SPARK, o.x, g + 4, 8, 300, 0, 3, 0.3f, 0xFFFFE0A0, -1);
            o.vy = Math.max(0, -o.vy * 0.3f);
        }
        if (o.x < 60 || o.x > Yard.WIDE - 60) {
            o.vx = -o.vx;
            o.x = M.clamp(o.x, 60, Yard.WIDE - 60);
        }
        if ((int) (o.t * 30) != (int) ((o.t - dt) * 30) && o.y <= g + 1) duel.motes.emit(Motes.SPARK, o.x, g + 5, -o.vx * 0.5f + 160 * (M.hash((int) (o.t * 91)) - 0.5f), 150, 2.5f, 0.25f, 0xFFFFD890);
        if (o.mine) {
            if (Math.abs(o.x - x) < 90 && y < o.y + 170 && open()) {
                o.live = false;
                crumble(o.x, o.y + 80);
                harm(300);
                if (state == FIGHT && act != PANIC) toss(820, 260 * Math.signum(o.vx));
                duel.hitStop(0.07f);
            }
        } else {
            Hero h = duel.hero;
            if (h.vy < -60 && hy > o.y + 130 && hy < o.y + 215 && Math.abs(hx - o.x) < 74) { // 踩在柄上：高高弹起来
                h.bounce();
                h.vy = 1180;
                o.vy = -300;
                o.rest = 0.5f;
                duel.cue(Cue.SPRING, 0);
            } else if (o.rest <= 0 && Nemesis.strike(h, duel.combat, w, o.x - 66, o.x + 66, o.y + 10, o.y + 120, SPIN)) {
                if (duel.combat.touched == Combat.PARRIED) bat(o);
                else {
                    o.vx = -o.vx * 0.8f;
                    o.rest = 0.7f;
                }
            }
            duel.warn(o.x - 80 + Math.min(0, o.vx * 0.35f), o.x + 80 + Math.max(0, o.vx * 0.35f), o.y, o.y + 120, 0.25f);
        }
        if (o.life < 0 || o.y < -400) {
            o.live = false;
            crumble(o.x, o.y + 80);
        }
    }

    /** 陀螺被抽了一鞭子，掉头去撞他 */
    void bat(Toy o) {
        o.mine = true;
        o.life = 3;
        o.vx = 900 * Math.signum(x - o.x);
        o.vy = 240;
        duel.motes.burst(Motes.SPARK, o.x, o.y + 80, 16, 600, 0, 4, 0.4f, 0xFFFFF0C0, 0xFFFFB46A);
        duel.cue(Cue.DISC, 1);
        duel.hitStop(0.06f);
    }

    // ================================================================ 捉迷藏

    boolean hidden;
    int den = -1;
    private float giggle;

    private void hide(float dt) {
        if (t < 0.55f) {
            body.face = KidBody.GRIN;
            look(hx);
            body.nx = 60;
            body.ny = 70;
            body.handN = KidBody.OPEN;
            body.gone = M.smooth(0.36f, 0.55f, t);
            if (beat == 0 && t > 0.34f) {
                beat = 1;
                sparkle(20);
                duel.cue(Cue.WHOOSH, 1);
                do den = rng.below(Yard.PROPS); while (Math.abs(yard.propX(den) - hx) < 360 || yard.propGone[den] > 0);
            }
            return;
        }
        hidden = true;
        body.gone = 1;
        x = yard.propX(den);
        y = 0;
        vx = vy = 0;
        grounded = true;
        if (t < 1.5f) { // 一样一样全抖过去，晃你的眼
            int i = (int) ((t - 0.55f) / 0.19f);
            if (i < Yard.PROPS && i + 2 > beat && beat < Yard.PROPS + 1) {
                beat = i + 2;
                yard.propShake[i] = 1;
                yard.propHop[i] = 34;
                duel.cueAt(Cue.TICK, 1, yard.propX(i));
            }
            giggle = 1.0f;
            return;
        }
        giggle -= dt;
        if (giggle < 0) {
            giggle = 2.1f;
            yard.propShake[den] = 0.9f;
            duel.giggle(x, 200);
        }
        if (t > 10) { // 没人找着，自己憋不住了
            burst(true);
            begin(FLICK);
            shown0 = Math.max(shown0, 5);
        }
    }

    /** 从藏身的东西里蹦出来 */
    private void burst(boolean happy) {
        hidden = false;
        body.gone = 0;
        yard.propGone[den] = 9;
        crumble(x, 60);
        y = 40;
        vy = 620;
        grounded = false;
        body.face = happy ? KidBody.GRIN : KidBody.GASP;
        sparkle(14);
    }

    /** 主角打在某样家什上 */
    void poke(int i) {
        if (act != HIDE || !hidden || t < 1.4f || yard.propGone[i] > 0) return;
        if (i == den) {
            burst(false);
            act = IDLE;
            harm(300);
            if (state != FIGHT) return;
            dizzy(3.0f);
            vy = 700;
            duel.say("找到了");
            duel.hitStop(0.08f);
            duel.shake(0.5f);
        } else {
            yard.propGone[i] = 9;
            crumble(yard.propX(i), 60);
            Toy o = toy(PUNCHER, yard.propX(i), 0);
            o.vx = hx > o.x ? 1 : -1;
            duel.cue(Cue.SPRING, 1);
            duel.giggle(yard.propX(den), 200);
        }
    }

    // ================================================================ 歪珠

    float tiltWant, tiltDir = 1;

    private void tilt(float dt) {
        float tell = 1.15f, end = tell + 4.2f;
        if (beat == 0) {
            beat = 1;
            tiltDir = hx > Yard.WIDE / 2 ? -1 : 1; // 往远的那头倒，跑得开
            duel.cue(Cue.TIDE, 0);
        }
        if (t < tell) {
            body.face = KidBody.GRIN;
            body.nx = 178;
            body.ny = 0;
            body.handN = KidBody.OPEN;
            goY = 60;
            goX = x;
            tiltWant = 0.018f * tiltDir * M.sin(t * 22);
            if (t > tell - 0.35f) vy = Math.min(vy, -10);
            return;
        }
        tiltWant = t < end ? 0.21f * tiltDir : 0;
        if (beat == 1) {
            beat = 2;
            grounded = false;
            vy = 200;
            duel.shake(0.7f);
            duel.cue(Cue.SHOCK, 0);
        }
        body.face = KidBody.GASP;
        body.legs = 2;
        body.nx = 150;
        body.ny = 60;
        body.fx = -130;
        body.fy = 60;
        body.handN = body.handF = KidBody.OPEN;
        body.lean = -0.2f;
        body.dir = tiltDir;
        if (t < end - 0.9f && t - tell > 0.55f * (beat - 2)) { // 桶和珠子从高的那头一路滚下来
            float sx = M.clamp(hx - tiltDir * 1000, 60, Yard.WIDE - 60);
            if ((beat & 1) == 0) {
                Toy o = toy(TUB, sx, 180);
                o.vx = 220 * tiltDir;
                o.h = 96;
                o.life = 6;
            } else {
                Orb o = orb(sx, 260, 300 * tiltDir, 0, 34, beat % 4 == 1);
                o.life = 5;
            }
            beat++;
        }
        if (t > end + 0.5f) {
            vx = 0;
            done(0.8f);
        }
    }

    // ================================================================ 弹指

    /** 指头悬在哪儿；阶段：0 跟着，1 定住，2 弹下来。finger 小于 0 就是没有 */
    float finger = -1, fingerX, fingerT;
    int fingerBeat;

    /** 贴地的震波 */
    static final class Wave {
        boolean live;
        float x, v, t;
    }

    final Wave[] waves = new Wave[6];
    static final float TRACK = 1.05f, LOCK = 0.50f;

    private void snap(float dt) {
        int n = 3;
        float gap = 2.0f;
        body.face = KidBody.GRIN;
        body.handN = beat > 0 && t - beatAt < 0.4f ? KidBody.FLUNG : KidBody.FLICK;
        body.nx = 165;
        body.ny = 26;
        look(hx);
        goX = hx + 420 * (x > hx ? 1 : -1);
        goY = 180;
        if (finger < 0) {
            if (beat >= n) {
                if (t - beatAt > 0.9f) done(0.9f);
                return;
            }
            if (t > 0.35f + gap * beat) {
                finger = 0;
                fingerX = hx + 60;
                fingerT = 0;
                fingerBeat = 0;
                beat++;
                duel.cue(Cue.WIND, 0);
            }
        } else beatAt = t;
    }

    /** 天上那根指头：影子先到，定住，再弹 */
    private void finger(float dt) {
        if (finger < 0) return;
        fingerT += dt;
        if (fingerT < TRACK) fingerX = M.approach(fingerX, M.clamp(hx + duel.hero.vx * yard.world.side * 0.12f, 150, Yard.WIDE - 150), 5.5f, dt);
        else if (fingerBeat == 0) {
            fingerBeat = 1;
            duel.cue(Cue.TICK, 2);
        }
        duel.warn(fingerX - 135, fingerX + 135, 0, 900, TRACK + LOCK - fingerT);
        if (fingerT > TRACK + LOCK && fingerBeat == 1) {
            fingerBeat = 2;
            Nemesis.strike(duel.hero, duel.combat, yard.world, fingerX - 112, fingerX + 112, -40, 620, FINGER);
            for (int s = -1; s <= 1; s += 2) for (Wave w : waves) if (!w.live) {
                w.live = true;
                w.x = fingerX;
                w.v = s * 860;
                w.t = 0;
                break;
            }
            duel.shake(1);
            duel.hitStop(0.05f);
            duel.cue(Cue.SLAM, 0);
            duel.cue(Cue.SMASH, 1);
            duel.motes.burst(Motes.CHIP, fingerX, 10, 30, 620, 0, 7, 0.9f, 0xFFB8A488, 0xFFE8E0FF);
            duel.motes.ring(fingerX, 20, 420, 0.5f, 12, 0, 0xC0D8E0FF);
            Yard.Block b = yard.at(fingerX);
            if (b != null && b.state == Yard.WHOLE && !yard.lost[b.i]) {
                b.crack++;
                b.crackAge = 0;
                duel.glassCrack(fingerX, b.crack);
                if (act == PANIC && b.crack >= 3) {
                    duel.breakOut(fingerX);
                    return;
                }
                if (act != PANIC) b.crack = Math.min(b.crack, 2);
            }
            if (Math.abs(x - fingerX) < 130 && y < 420 && open() && act != PANIC) { // 弹着自己了
                finger = -1;
                harm(300);
                if (state == FIGHT) toss(620, 200);
                duel.say("弹着自己了");
                return;
            }
        }
        if (fingerT > TRACK + LOCK + 0.55f) finger = -1;
    }

    private void waves(float dt) {
        for (Wave w : waves) {
            if (!w.live) continue;
            w.t += dt;
            w.x += w.v * dt;
            if (w.t > 1.25f || w.x < 10 || w.x > Yard.WIDE - 10) {
                w.live = false;
                continue;
            }
            float g = yard.floor(w.x, 30);
            if (g < -20) continue;
            duel.warn(w.x + Math.min(-20, w.v * 0.30f), w.x + Math.max(20, w.v * 0.30f), 0, 66, 0.2f);
            Nemesis.strike(duel.hero, duel.combat, yard.world, w.x - 26, w.x + 26, 0, 62 * (1 - 0.5f * w.t), WAVE);
            if ((int) (w.t * 60) != (int) ((w.t - dt) * 60)) duel.motes.emit(Motes.CHIP, w.x, 6, w.v * 0.15f, 260 * (1 - 0.5f * w.t), 4, 0.5f, 0xFFD0C4B0);
        }
    }

    // ================================================================ 倒珠

    /** 倒在哪一半、倒出来的是哪一处（{@link Marbles} 的格）、漫开几成 */
    int pourHalf, pourCell;
    float pourWant, poured, pourAge;
    private float spillRest;
    int pourN;
    /** 会倒出来的几处：熔炉的火、坠云港的雷、朱阙的冰棱、剑冢的剑、书库的墨 */
    static final int[] POURS = {Biome.FORGE, Biome.PALACE, Biome.DOCK, Biome.TOMB, Biome.LIBRARY};

    /** 从那处天地里冒出来的一下 */
    static final class Spill {
        boolean live;
        int kind;
        float x, t, seed;
    }

    final Spill[] spills = new Spill[12];
    static final float BREW = 0.85f;

    float pourX() {
        return Yard.L + Yard.BLOCK * 2 + (pourHalf == 0 ? 0 : 1600);
    }

    private void pour(float dt) {
        float tell = 1.0f, last = 8.2f;
        look(hx);
        goX = hx + 460 * (x > hx ? 1 : -1);
        goY = 230;
        if (beat == 0) {
            beat = 1;
            pourHalf = hx < Yard.FOLD ? 0 : 1;
            pourCell = Marbles.cell(POURS[pourN++ % POURS.length]);
            duel.cue(Cue.TRAVEL, Marbles.OF[pourCell]);
        }
        if (t < tell) {
            body.whole = KidArt.S_LIFT;
            pourAge = 0;
            return;
        }
        body.face = KidBody.GRIN;
        body.nx = 170;
        body.ny = -10;
        body.handN = KidBody.OPEN;
        if (beat == 1) {
            beat = 2;
            pourWant = 1;
            spillRest = 1.0f;
            duel.shake(0.5f);
            duel.cue(Cue.RIFT, 0);
        }
        spillRest -= dt;
        if (spillRest < 0 && t < last - 1.2f) {
            spillRest = 0.62f;
            float c = pourX();
            boolean in = Math.abs(hx - c) < 800;
            spill(in && rng.next() < 0.7f ? hx + rng.range(-40, 40) : c + rng.range(-740, 740));
            if (rng.next() < 0.6f) spill(c + rng.range(-740, 740));
        }
        if (t > last) {
            pourWant = 0;
            done(0.9f);
        }
    }

    private void spill(float px) {
        float c = pourX();
        for (Spill s : spills) if (!s.live) {
            s.live = true;
            s.kind = Marbles.OF[pourCell];
            s.x = M.clamp(px, c - 780, c + 780);
            s.t = 0;
            s.seed = rng.next();
            return;
        }
    }

    private void spills(float dt) {
        poured = M.approach(poured, pourWant, pourWant > 0 ? 2.6f : 4, dt);
        pourAge += dt;
        for (Spill s : spills) {
            if (!s.live) continue;
            float was = s.t;
            s.t += dt;
            duel.warn(s.x - 62, s.x + 62, 0, 420, BREW - s.t);
            if (was < BREW && s.t >= BREW) {
                duel.cueAt(s.kind == Biome.FORGE ? Cue.FIRE : s.kind == Biome.DOCK ? Cue.ZAP : s.kind == Biome.PALACE ? Cue.FREEZE : Cue.SLASH, 1, s.x);
                duel.shake(0.3f);
                int c = Marbles.LIGHT[Marbles.cell(s.kind)];
                duel.motes.burst(Motes.CHIP, s.x, 10, 9, 420, 0, 5, 0.6f, c, -1);
            }
            if (s.t > BREW && s.t < BREW + 0.24f) Nemesis.strike(duel.hero, duel.combat, yard.world, s.x - 46, s.x + 46, 0, 380, SPILL);
            if (s.t > BREW + 0.8f) s.live = false;
        }
    }

    // ================================================================ 对调

    /** 折线亮起来几成 */
    float crease;

    private void swap(float dt) {
        float tell = 1.25f;
        body.face = KidBody.GRIN;
        body.nx = 175;
        body.ny = 10;
        body.fx = -150;
        body.fy = 10;
        body.handN = body.handF = KidBody.OPEN;
        goX = hx + 420 * (x > hx ? 1 : -1);
        goY = 210;
        if (Math.abs(goX - Yard.FOLD) < 200) goX = Yard.FOLD + 260 * Math.signum(goX - Yard.FOLD + 1);
        look(hx);
        int k = beat;
        float u = t - 2.3f * k;
        crease = k < 2 ? M.smooth(0.1f, tell, u) : 0;
        if (k < 2) duel.warn(Yard.FOLD - 100, Yard.FOLD + 100, -50, 900, tell - u);
        if (k < 2 && u > tell) {
            beat++;
            crease = 0;
            if (Math.abs(hx - Yard.FOLD) < 84) duel.combat.wound(duel.hero.x + 12, hy + 60, CREASE);
            duel.fold();
            duel.cue(Cue.MIRROR, 0);
        }
        if (k >= 2 && t > 2.3f + tell + 1.3f) done(0.9f);
    }

    // ================================================================ 碎珠

    private static final int[] ORDER = {0, 7, 1, 6};

    /** 慌了：把院子一块块收走，指头朝着人弹。同一处弹裂三回，珠子就破了 */
    private void panic(float dt) {
        body.face = KidBody.POUT;
        body.whole = t % 6 < 0.9f ? KidArt.S_STOMP : -1;
        body.handN = KidBody.FLICK;
        body.nx = 165;
        body.ny = 20;
        look(hx);
        goX = hx + 380 * (x > hx ? 1 : -1);
        goY = 190;
        if (finger < 0 && t - beatAt > 1.0f) {
            finger = 0;
            fingerX = hx;
            fingerT = 0.15f;
            fingerBeat = 0;
            duel.cue(Cue.WIND, 0);
        } else if (finger >= 0) beatAt = t;
        if (beat < ORDER.length && t > 1.6f + 6.5f * beat) {
            int i = ORDER[beat++];
            Yard.Block b = yard.blocks[i];
            if (b.state == Yard.WHOLE) {
                b.state = Yard.RISING;
                b.t = 0;
                b.toX = x;
                b.toY = y + 120;
                yard.lost[i] = true;
                yard.lay();
                duel.cue(Cue.VOID, 0);
                duel.shake(0.5f);
            }
        }
        if (moveAge > 7) moveAge = 0; // 过一阵再提一回醒
    }

    // ================================================================ 场上的东西

    private void things(float dt) {
        orbs(dt);
        holes(dt);
        gripped(dt);
        toys(dt);
        finger(dt);
        waves(dt);
        spills(dt);
        if (state != FIGHT) aim = 0;
        else if (act != FLICK) aim = 0;
        yard.tilt = M.approach(yard.tilt, state == FIGHT ? tiltWant : 0, Math.abs(tiltWant) > 0.1f ? 4.5f : 7, dt);
    }

    /** 主角一刀（一发）扫过这块地方：碰着的珠子打回去，陀螺掉头，手拽出来，家什打破 */
    boolean swept(float x0, float x1, float y0, float y1, boolean heavy) {
        boolean any = false;
        for (Orb o : orbs) if (o.live && !o.mine && o.x + o.r > x0 && o.x - o.r < x1 && o.y + o.r > y0 && o.y - o.r < y1) {
            if (heavy) returned(o);
            else if (++o.hits >= 3) {
                o.live = false;
                shatter(o.x, o.y, o.cell, 0.7f);
            } else o.vx *= 0.7f;
            any = true;
        }
        for (Toy o : toys) if (o.live && o.kind == TOP && !o.mine && heavy && o.x + 70 > x0 && o.x - 70 < x1 && o.y + 170 > y0 && o.y < y1) {
            bat(o);
            any = true;
        }
        if (act == PAIR && reaching > 0.35f && heavy) {
            float a = holeB.x + Math.min(0, reachDir * REACH * reaching), b = holeB.x + Math.max(0, reachDir * REACH * reaching);
            if (b + 20 > x0 && a - 20 < x1 && holeB.y + 40 > y0 && holeB.y - 40 < y1) {
                yanked();
                any = true;
            }
        }
        if (act == HIDE && hidden) for (int i = 0; i < Yard.PROPS; i++) {
            float px = yard.propX(i), w = Yard.PROP_W[i];
            if (yard.propGone[i] <= 0 && px + w > x0 && px - w < x1 && Yard.PROP_H[i] > y0 && 0 < y1) {
                poke(i);
                any = true;
                break;
            }
        }
        return any;
    }

}
