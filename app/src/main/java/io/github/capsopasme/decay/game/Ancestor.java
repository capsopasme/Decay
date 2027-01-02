package io.github.capsopasme.decay.game;

/**
 * 「血魔老祖」。不耍花样，就是打：近了一套拳脚，远了一掌隔空，你挡他就抓，你跳他就追上天，你打得急了他也会架、会退、会爆气。
 * 一阶段他只用右手，左手一直背着；被打疼了才把左手拿出来，返老还童，两只手一起上。
 *
 * 他挨打会晃、会飞、会倒地，所以能接连段；只有重招起手的时候扛得住。「破道之九十 · 黑棺」是他的压箱底：
 * 弃咏的那种从你脚下合拢，念全了的那种把整片天地装进去。
 */
final class Ancestor extends Nemesis {
    static final int GONE = 0, ENTER = 1, FIGHT = 2, SHIFT = 3, FALL = 4;
    static final int IDLE = 0, STRING = 1, GUST = 2, STOMP = 3, GRASP = 4, CLIMB = 5, CASKET = 6, FLURRY = 7, STEP = 8, BURST = 9, TIDE = 10, CLASH = 11, CHANT = 12,
            REEL = 13, KNOCKED = 14, DOWN = 15, STAGGER = 16, GUARD = 17, HOP = 18, ACTS = 19;
    private static final String[] MOVES = {"", "连 环 手", "破 空 掌", "震 脚", "擒 龙 手", "登 天", "弃 咏", "双手连环", "血 遁", "血 罡", "推 海", "对 掌", "全 咏", "", "", "", "", "", ""};
    private static final String[] HINTS = {"", "最后一爪看准了弹开", "贴着地滑过去", "跳起来 · 飞石能斩回去", "挡不住，闪开他就空了", "半空里瞬影脱身", "棺盖合上之前冲出去", "", "看血光往哪边收", "收势就停手，骗掉它", "上高处，或者跳过去", "迎上去，按普攻对掌", "趁他念咒，打断他", "", "", "", "", "", ""};
    private static final float[] GATES = {19000, 10200, 0};
    private final float[] gates = {19000, 10200, 0};
    float chantLimit = 900;
    int diff = 1;

    void setDifficulty(int d) {
        diff = Math.max(0, Math.min(2, d));
        if (diff == 0) {
            gates[0] = 13800;
            gates[1] = 7400;
            chantLimit = 650;
        } else if (diff == 2) {
            gates[0] = 25200;
            gates[1] = 13600;
            chantLimit = 1150;
        } else {
            gates[0] = GATES[0];
            gates[1] = GATES[1];
            chantLimit = 900;
        }
    }

    float paceScale() {
        return diff == 0 ? 0.88f : diff == 2 ? 1.13f : 1.0f;
    }

    private float resolveScale() {
        return diff == 0 ? 0.75f : diff == 2 ? 1.25f : 1.0f;
    }

    static final Strike POKE = Strike.of("连环手", 11, Strike.FLINCH), KICKS = Strike.of("连环手", 16, Strike.KNOCK), RIPS = Strike.of("连环手", 26, Strike.LAUNCH), LOWS = Strike.of("连环手", 14, Strike.KNOCK),
            PALM = Strike.of("破空掌", 36, Strike.KNOCK), QUAKE = Strike.of("震脚", 24, Strike.KNOCK), CRAWL = Strike.of("震脚", 16, Strike.KNOCK), STONE = Strike.of("飞石", 16, Strike.KNOCK),
            SEIZE = Strike.dread("擒龙手", Strike.LAUNCH), LIFTS = Strike.of("登天", 24, Strike.LAUNCH), TREADS = Strike.of("登天", 28, Strike.KNOCK), TOMB = Strike.dread("黑棺", Strike.LAUNCH),
            SWIPE = Strike.of("血遁", 20, Strike.KNOCK), NOVA = Strike.of("血罡", 30, Strike.KNOCK), SURF = Strike.of("推海", 30, Strike.KNOCK), CLASHED = Strike.dread("对掌", Strike.LAUNCH), DARK = Strike.of("棺中", 24, Strike.KNOCK), NAILS = Strike.of("棺钉", 18, Strike.KNOCK);

    final Feud feud;
    final Altar altar;
    final AncestorBody body;
    final Gale gale;
    final Rng rng;

    int state = GONE, act = IDLE;
    float x, y, vx, vy;
    boolean grounded = true;
    /** 脚不沾地地悬着 */
    private boolean hover;
    int beat;
    private float mark, rest;
    private int landed;
    private int variant;
    /** 连着挨了几下；这一阵掉了多少血；歇多久算断了 */
    private int juggle;
    private float juggleRest, guardWear, grudge;
    private int parries;
    /** 沉住一口气：这会儿打他掉血，可打不晃 */
    float resolve;
    private final float[] cold = new float[ACTS];
    private int shown0;
    private int last = -1, last2 = -1;
    int want = -1;
    private float hx, hy;

    /** 贴地往外跑的气浪 */
    static final class Crest {
        boolean live;
        float x, v, t, tall;
    }

    final Crest[] crests = new Crest[6];

    /** 震起来的石板：0 升起来悬着 1 朝人飞 2 被斩回去 */
    static final class Stone {
        boolean live;
        int kind, state;
        float x, y, vx, vy, t, rot, spin, go;
    }

    final Stone[] stones = new Stone[4];
    /** 推过来的血浪 */
    float tideX, tideDir, tideT = -1;
    /** 从天上钉下来的棺钉 */
    static final class Spike {
        boolean live;
        float x, t;
        int kind;
    }

    final Spike[] spikes = new Spike[6];
    /** 抓着人 */
    private float held;
    /** 对掌：推到哪儿了（1 是主角赢）；没在对是负数 */
    float clash = -1, clashT;
    /** 全咏：念到第几句；暗了几成；裂了几道 */
    int verse;
    float shut, cracks, chantHurt;
    /** 棺中那一击从哪边来、到哪儿了 */
    float darkX, darkDir, darkT = -1;
    private int chants;

    Ancestor(Feud feud, Altar altar, AncestorBody body, Gale gale, long seed) {
        this.feud = feud;
        this.altar = altar;
        this.body = body;
        this.gale = gale;
        rng = new Rng(seed);
        for (int i = 0; i < crests.length; i++) crests[i] = new Crest();
        for (int i = 0; i < stones.length; i++) stones[i] = new Stone();
        for (int i = 0; i < spikes.length; i++) spikes[i] = new Spike();
    }

    // ---------------------------------------------------------------- 名号

    @Override
    String title() {
        return "血魔老祖";
    }

    @Override
    String line() {
        return stage == 0 ? "让你一只手" : "好些年没用过两只手了";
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
        return state == FIGHT && body.gone < 0.5f && !(act == DOWN && t > 0.34f) && !(act == HOP && t < 0.24f) && !(act == CHANT && beat > 0) && clash < 0;
    }

    @Override
    boolean bare() {
        return act == STAGGER || act == DOWN || act == GRASP && beat == 2 || act == BURST && t > 0.62f;
    }

    @Override
    boolean winding() {
        return act == GUST && beat == 0 || act == STOMP && beat == 0 || act == CASKET && beat == 0 || act == CLASH && t < 0.7f;
    }

    boolean guarding() {
        return act == GUARD;
    }

    @Override
    boolean tough() {
        return guarding();
    }

    /** 正使着劲，打不晃 */
    private boolean steady() {
        if (resolve > 0 && act != KNOCKED && act != DOWN && act != REEL) return true;
        switch (act) {
            case IDLE:
            case REEL:
            case KNOCKED:
            case DOWN:
            case HOP:
                return false;
            case STRING:
            case FLURRY:
                return beat > 1;
            case GUST:
                return t > 0.25f;
            default:
                return true;
        }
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
        boolean low = act == DOWN || act == STAGGER;
        chest.core = low ? 52 : 82;
        chest.rx = act == DOWN ? 74 : 44;
        chest.ry = low ? 54 : 84;
        chest.x = side * x;
        chest.y = y;
    }

    // ---------------------------------------------------------------- 挨打

    @Override
    float hurt(float amount, boolean head, float away) {
        if (!open()) return 0;
        boolean huge = amount > 800;
        if (guarding() && !huge) {
            boolean crush = amount >= 90 && body.dir * away <= 0;
            if (body.dir * away > 0) { // 从背后来的挡不住
                act = IDLE;
                t = 0;
            } else if (crush) {
                feud.say("破防");
                gale.puff(Gale.SHATTER, x + body.dir * 40, y + 96, 1, 0, 0.8f, 0.34f).growX = 1;
                feud.cue(Cue.SMASH, 0);
                feud.hitStop(0.09f);
                feud.shake(0.7f);
                stagger(1.5f);
            } else {
                guardWear += amount;
                vx = away * 90;
                body.shake = 0.5f;
                gale.clank(x + body.dir * 46, y + 104, -body.dir, 0.55f);
                feud.cue(Cue.WARD, 1);
                if (guardWear > 210) { // 看破了：反手就是一下
                    guardWear = 0;
                    counter();
                }
                hp = Math.max(stage == 0 ? gates[1] : 1, hp - amount * 0.10f);
                return amount * 0.10f;
            }
        }
        float k = huge ? 1 : bare() ? 1.0f : act == KNOCKED ? 0.85f : act == CHANT ? 0.8f : steady() ? 0.50f : 0.72f, took = huge ? 1700 : amount * k * 1.12f;
        float floor = stage == 0 ? gates[1] : 0;
        hp = Math.max(floor, hp - took);
        body.flash = Math.max(body.flash, 0.34f);
        body.shake = 1;
        juggleRest = 0.9f;
        grudge += took;
        if (act == CHANT) {
            chantHurt += took;
            if (chantHurt > chantLimit) backfire();
        }
        if (stage == 0 && hp <= gates[1]) {
            shift();
            return took;
        }
        if (stage == 1 && hp <= 0) {
            feud.finish();
            return took;
        }
        if (huge) {
            knock(away * 420, 620);
            return took;
        }
        if (act == STAGGER || act == DOWN || steady()) return took;
        boolean heavy = amount >= 120;
        juggle++;
        if (act == KNOCKED) { // 空中接着打：托一下，托不了几回
            vy = Math.max(vy, juggle < 7 ? 250 : 40);
            vx = away * 120;
            if (juggle >= 8 && y > 40) { // 半空里拧身脱出去
                juggle = 0;
                resolve = 1.4f * resolveScale();
                gale.puff(Gale.WISP, x, y + 90, 1, 0, 0.6f, 0.3f);
                gale.air(x, y + 90, 30, 900, 30);
                hop();
            }
            return took;
        }
        if (heavy) {
            knock(away * 300, 560);
            return took;
        }
        if (amount < 20 && act != REEL) return took; // 细针扎一下不算
        int maxJuggle = diff == 0 ? (stage == 0 ? 7 : 6) : diff == 2 ? (stage == 0 ? 4 : 3) : (stage == 0 ? 5 : 4);
        if (juggle > maxJuggle && t > 0.02f) { // 挨够了，不给你接着打
            escape();
            return took;
        }
        begin(REEL);
        look(x - away);
        vx = away * (grounded ? 150 + amount : 60);
        return took;
    }

    /** 飞起来 */
    private void knock(float away, float up) {
        begin(KNOCKED);
        vx = away;
        vy = up;
        y += 4;
        grounded = false;
        if (away != 0) body.dir = away > 0 ? -1 : 1;
    }

    private void stagger(float seconds) {
        settleHands();
        begin(STAGGER);
        rest = seconds * (diff == 0 ? 1.25f : diff == 2 ? 0.80f : 1.0f);
        vx = -body.dir * 260;
        body.aura = 0;
    }

    private void counter() {
        look(hx);
        begin(stage == 1 && rng.next() < 0.5f ? BURST : STRING);
        if (act == STRING) {
            beat = 1;
            mark = 0;
        }
        feud.say("看破");
    }

    private void escape() {
        juggle = 0;
        resolve = 1.5f * resolveScale();
        grudge = 0;
        if (stage == 1 && cold[BURST] <= 0 && rng.next() < 0.6f) begin(BURST);
        else if (rng.next() < 0.55f) hop();
        else begin(GUARD);
        guardWear = 0;
    }

    /** 飘开一步 */
    private void hop() {
        look(hx);
        begin(HOP);
        float to = x - body.dir * 360;
        float way = to < 200 || to > Altar.WIDE - 200 ? body.dir : -body.dir; // 背后是墙就从人头上过去
        vx = way * 1050;
        vy = way == body.dir ? 640 : 230;
        grounded = false;
        feud.cue(Cue.WHOOSH, 1);
    }

    @Override
    void unsettle(float amount) {
        float ds = diff == 0 ? 1.25f : diff == 2 ? 0.82f : 1.0f;
        super.unsettle(amount * (act == REEL || act == KNOCKED || act == DOWN ? 0.35f : 0.8f) * ds); // 架势是他出招的时候打乱的，不是趁他挨打攒出来的
    }

    @Override
    void parried() {
        unsettle(0.20f);
        gale.clank(x + body.dir * 60, y + 110, body.dir, 0.8f);
        if (act == STRING || act == FLURRY || act == CLIMB || act == STEP || act == CHANT) {
            parries++;
            if (act != CHANT && state == FIGHT && act != STAGGER) stagger(act == STRING || act == FLURRY ? 1.0f : 0.8f);
        }
        if (act == CHANT && beat == 2) cracks = Math.min(4, cracks + 0.5f);
    }

    @Override
    void collapse() {
        if (act == CHANT && beat > 0) {
            poise = 0.7f;
            return;
        }
        if (act == CHANT) {
            backfire();
            return;
        }
        feud.say("破势");
        feud.cue(Cue.SMASH, 1);
        gale.puff(Gale.SHATTER, x, y + 100, 1, 0, 1, 0.4f).growX = 1.2f;
        feud.shake(0.8f);
        feud.hitStop(0.1f);
        stagger(2.5f);
    }

    /** 咒被打断：棺材在他自己手里炸了 */
    private void backfire() {
        shut = 0;
        for (Spike s : spikes) s.live = false;
        feud.say("咒断了");
        gale.puff(Gale.NOVA, x, y + 110, 1, 0, 1.2f, 0.4f).growX = 1.4f;
        gale.air(x, y + 100, 60, 1500, 70);
        feud.casket.burstAt(x, y + 130);
        feud.cue(Cue.BURST, 1);
        feud.cue(Cue.SMASH, 0);
        feud.shake(1);
        feud.hitStop(0.14f);
        feud.lens.split(14);
        hover = false;
        stagger(3.2f);
        vy = 200;
        grounded = false;
    }

    @Override
    void retry() {
        if (state != FIGHT && state != SHIFT) return;
        state = FIGHT;
        hp = shown = gates[stage];
        poise = 0;
        settleAll();
        chants = 0;
        x = M.clamp(hx + (hx > Altar.WIDE / 2 ? -820 : 820), 200, Altar.WIDE - 200);
        y = 0;
        vx = vy = 0;
        grounded = true;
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
        chants = 0;
        x = 1260;
        y = 0;
        vx = vy = 0;
        grounded = true;
        settleAll();
        body.clear();
        body.stage = 0;
        body.aura = 0;
        body.dir = -1;
        body.pose(AncestorBody.STAND);
        act = IDLE;
        last = last2 = want = -1;
        java.util.Arrays.fill(cold, 0);
    }

    void settleAll() {
        for (Crest c : crests) c.live = false;
        for (Stone s : stones) s.live = false;
        for (Spike s : spikes) s.live = false;
        tideT = -1;
        settleHands();
        shut = cracks = 0;
        verse = -1;
        darkT = -1;
        juggle = 0;
        resolve = 0;
        guardWear = grudge = 0;
        body.gone = body.spin = body.lift = body.ash = 0;
        body.alpha = 1;
        hover = false;
    }

    /** 手里正使着的收掉 */
    private void settleHands() {
        held = 0;
        clash = -1;
    }

    void rest(float seconds) {
        rest = seconds;
    }

    void begin(int a) {
        act = a;
        t = 0;
        beat = 0;
        mark = 0;
        landed = -1;
        variant = rng.below(100);
        body.spin = 0;
        body.gone = 0;
        hover = false;
        if (!MOVES[a].isEmpty()) {
            move = a;
            moveAge = 0;
        }
    }

    private void done(float wait) {
        begin(IDLE);
        rest = wait * (diff == 0 ? 1.35f : diff == 2 ? 0.72f : 1.0f);
        body.aura = 0;
    }

    private void shift() {
        settleAll();
        state = SHIFT;
        age = t = 0;
        poise = 0;
        act = IDLE;
        feud.shifting();
    }

    void shiftNow() {
        hp = gates[1];
        shift();
    }

    void risen() {
        state = FIGHT;
        stage = 1;
        hp = shown = gates[1];
        body.stage = 1;
        begin(IDLE);
        rest = 0.7f;
        shown0 = 0;
        last = last2 = -1;
        java.util.Arrays.fill(cold, 0);
    }

    // ================================================================ 每一步

    void step(float dt) {
        clock += dt;
        t += dt;
        age += dt;
        moveAge += dt;
        settle(dt);
        shown = M.approach(shown, hp, 3, dt);
        for (int i = 0; i < ACTS; i++) cold[i] -= dt;
        juggleRest -= dt;
        resolve -= dt;
        if (juggleRest <= 0) {
            juggle = 0;
            grudge = Math.max(0, grudge - 400 * dt);
        }
        hx = feud.hero.x * altar.world.side;
        hy = feud.hero.y;
        body.flash = M.approach(body.flash, 0, 11, dt);
        body.shake = M.approach(body.shake, 0, 9, dt);
        if (state == FIGHT) fight(dt);
        things(dt);
        if (state == FIGHT) motion(dt);
        body.step(dt, vx, vy);
    }

    private void look(float at) {
        if (Math.abs(at - x) > 8) body.dir = at > x ? 1 : -1;
    }

    private float ahead(float d) {
        return x + body.dir * d;
    }

    private boolean once(int n, float when) {
        if (beat != n || t < when) return false;
        beat++;
        return true;
    }

    /**
     * 一下拳脚：from..to 之间碰得着，身前 a..b、离地 y0..y1。每个 id 只打中一回；还没到的时候先替机器人记下。
     * @return 碰到了（挡住也算）
     */
    private boolean blow(int id, float now, float from, float to, float a, float b, float y0, float y1, Strike s, float push) {
        float p = ahead(a), q = ahead(b), l = Math.min(p, q), r = Math.max(p, q);
        if (now < to && landed != id) feud.warn(l, r, y + y0, y + y1, from - now);
        if (now < from || now > to || landed == id) return false;
        if (feud.guard > 0 && feud.sinceHurt() < 0.9f && hx + 24 > l && hx - 24 < r && hy < y + y1 && hy + 130 > y + y0) { // 连着的这几下：人还没缓过来，只推不伤
            landed = id;
            gale.hit(hx, hy + 88, body.dir, push, 0, 1);
            gale.sparks(hx, hy + 88, 6, 520, body.dir * 260);
            feud.nudge(body.dir * 260);
            feud.cue(Cue.FIST, 0);
            feud.hitStop(0.035f);
            return true;
        }
        if (!strike(feud.hero, feud.combat, altar.world, l, r, y + y0, y + y1, s)) return false;
        landed = id;
        contact(push, s);
        return true;
    }

    /** 碰到人的那一下：迸什么、停多久 */
    private void contact(float push, Strike s) {
        int how = feud.combat.touched;
        float cx = hx, cy = hy + feud.hero.mid() + 12;
        if (how == Combat.HURT) {
            gale.hit(cx, cy, body.dir, push, s.stun, 1);
            feud.cue(Cue.FIST, s.stun);
            gale.sparks(cx, cy, 8 + 6 * s.stun, 620, body.dir * 260);
            gale.air(cx, cy, 30, 900, 26 + 18 * s.stun);
        } else if (how == Combat.BLOCKED || how == Combat.PARRIED || how == Combat.SMASHED) gale.clank(M.lerp(cx, x, 0.25f), cy, -body.dir, how == Combat.PARRIED ? 1.1f : 0.8f);
    }

    /** 一道掌风：贴着出手的那只手 */
    private void swish(int[] book, float ox, float oy, float rot, float k, float life) {
        boolean arc = book == Gale.ARC1 || book == Gale.ARC2; // 这两张的弯是朝另一边画的
        Gale.Puff f = gale.puff(book, ahead(ox + (arc ? 34 : 0)), y + oy, arc ? -body.dir : body.dir, arc ? -rot : rot, k, life);
        f.vx = body.dir * 160;
        f.growX = f.growY = 1.1f;
    }

    private void fight(float dt) {
        body.aura = M.approach(body.aura, resolve > 0 && steady() ? 0.9f : stage == 1 ? 0.35f : 0, resolve > 0 ? 9 : 3, dt);
        switch (act) {
            case IDLE:
                idle(dt);
                break;
            case STRING:
                string(dt);
                break;
            case GUST:
                gust(dt);
                break;
            case STOMP:
                stomp(dt);
                break;
            case GRASP:
                grasp(dt);
                break;
            case CLIMB:
                climb(dt);
                break;
            case CASKET:
                casket(dt);
                break;
            case FLURRY:
                flurry(dt);
                break;
            case STEP:
                blink(dt);
                break;
            case BURST:
                burst(dt);
                break;
            case TIDE:
                tide(dt);
                break;
            case CLASH:
                clash(dt);
                break;
            case CHANT:
                chant(dt);
                break;
            case REEL:
                body.pose(AncestorBody.HIT);
                vx = M.approach(vx, 0, 7, dt);
                if (t > 0.30f) done(0.05f + 0.25f * rng.next());
                break;
            case KNOCKED:
                body.pose(AncestorBody.FLY);
                body.spin = 0.10f * M.sin(t * 7);
                body.trail(x, y, 0.05f, 0.2f);
                if (t > 0.06f && altar.smash(x - 60, x + 60, vx)) { // 撞碎了后头的柱子、屏风
                    feud.shake(0.8f);
                    feud.cue(Cue.SMASH, 0);
                    gale.grit(x, y + 90, 16, 520, vx * 0.4f);
                    hp = Math.max(stage == 0 ? gates[1] + 1 : 1, hp - 160);
                    vx *= -0.3f;
                }
                if (grounded && t > 0.1f) {
                    begin(DOWN);
                    gale.dust(x, y, 10, 0, 220);
                    feud.shake(0.35f);
                    feud.cue(Cue.LAND, 0);
                }
                break;
            case DOWN:
                body.pose(t < 0.44f ? AncestorBody.LIE : AncestorBody.KNEEL);
                vx = M.approach(vx, 0, 8, dt);
                if (t > 0.72f) {
                    juggle = 0;
                    resolve = 1.3f * resolveScale();
                    look(hx);
                    if (Math.abs(hx - x) < 260 && rng.next() < 0.4f) { // 起身那一下别压上来
                        if (stage == 1 && cold[BURST] <= 0) begin(BURST);
                        else hop();
                    } else done(0.06f);
                }
                break;
            case STAGGER:
                body.pose(t < 0.4f ? AncestorBody.HIT : AncestorBody.KNEEL);
                vx = M.approach(vx, 0, 5, dt);
                if (t > rest && grounded) {
                    resolve = 1.2f * resolveScale();
                    done(0.12f);
                }
                break;
            case GUARD:
                body.pose(AncestorBody.BLOCK);
                look(hx);
                vx = M.approach(vx, Math.abs(hx - x) > 220 ? body.dir * 190 : 0, 5, dt); // 架着手往前走
                if (t > 0.95f + 0.3f * (variant / 100f)) {
                    guardWear = 0;
                    if (Math.abs(hx - x) < 260) counter();
                    else done(0.05f);
                }
                break;
            case HOP:
                body.pose(vx * body.dir < 0 ? AncestorBody.BACK : AncestorBody.AIR);
                body.trail(x, y, 0.035f, 0.18f);
                if (grounded && t > 0.12f) {
                    vx *= 0.2f;
                    gale.dust(x, y, 5, 0, 140);
                    done(0.05f + 0.12f * rng.next());
                }
                break;
            default:
                break;
        }
    }

    private void motion(float dt) {
        if (hover) {
            x += vx * dt;
            y += vy * dt;
            grounded = false;
        } else {
            float py = y;
            x += vx * dt;
            if (!grounded) {
                vy -= (act == KNOCKED ? 1750 : 2300) * dt;
                y += vy * dt;
            }
            float g = altar.floor(x, Math.max(py, y) + (grounded ? 30 : 2));
            if (grounded) {
                if (g < y - 30) grounded = false;
                else y = M.approach(y, g, 30, dt);
            } else if (vy <= 0 && y <= g) {
                y = g;
                body.squash(-2 - Math.min(5, -vy / 260));
                vy = 0;
                grounded = true;
            }
        }
        float d = x - hx;
        if (Math.abs(d) < 78 && Math.abs(y - hy) < 110 && act != KNOCKED && act != HOP && feud.hero.state != Hero.DASH && !casketed()) { // 两个人不叠在一块儿
            float way = d == 0 ? -body.dir : Math.signum(d);
            x = M.approach(x, hx + way * 78, 16, dt);
            if (vx * way < 0) vx *= 0.2f;
        }
        x = M.clamp(x, 90, Altar.WIDE - 90);
    }

    private boolean casketed() {
        return feud.casket.caught || held > 0;
    }

    // ---------------------------------------------------------------- 两招之间

    /** 负着手踱步，隔着一臂多的距离量你；你一出手他就看情形：架住、飘开，或者硬吃 */
    private void idle(float dt) {
        float d = hx - x, far = Math.abs(d);
        look(hx);
        float gap = stage == 0 ? 330 : 270, go = far > gap + 90 ? 1 : far < gap - 130 ? -0.7f : 0;
        vx = M.approach(vx, go * body.dir * (stage == 0 ? 250 : 400), 5, dt);
        body.pose(Math.abs(vx) > 300 && vx * body.dir > 0 ? AncestorBody.DASH : vx * body.dir < -90 ? AncestorBody.BACK : AncestorBody.STAND);
        int hs = feud.hero.state;
        boolean attack = hs == Hero.MELEE && far < 300 || hs == Hero.CUT && far < 1300 || hs == Hero.HAT || hs == Hero.DEVOUR;
        if (attack && feud.hero.t < 0.05f && cold[GUARD] <= 0 && feud.hero.combo < 2) { // 读到了你的起手
            cold[GUARD] = 0.25f;
            float r = rng.next();
            if (r < (stage == 0 ? 0.34f : 0.30f)) {
                begin(GUARD);
                cold[GUARD] = 2.2f;
                return;
            }
            if (r < 0.46f && far < 300) {
                hop();
                cold[GUARD] = 1.6f;
                return;
            }
        }
        if (t > rest) next();
    }

    private void next() {
        if (want >= 0) {
            int w = want;
            want = -1;
            start(w);
            return;
        }
        float far = Math.abs(hx - x);
        boolean high = hy > 130 && !feud.hero.grounded;
        if (stage == 1 && (chants == 0 && hp < 6000 || chants == 1 && hp < 2300)) {
            chants++;
            start(CHANT);
            return;
        }
        int[] first = stage == 0 ? FIRST0 : FIRST1; // 头几招按次序亮相
        if (shown0 < first.length) {
            start(first[shown0++]);
            return;
        }
        int[] pool = stage == 0 ? POOL0 : POOL1;
        float sum = 0, best = 0;
        float[] w = weigh;
        for (int i = 0; i < pool.length; i++) {
            int a = pool[i];
            float k = cold[a] > 0 ? 0 : 1;
            switch (a) {
                case STRING:
                case FLURRY:
                    k *= far < 480 ? 3.0f : 1.2f;
                    break;
                case GUST:
                    k *= far > 300 ? 2.4f : 0.7f;
                    break;
                case STOMP:
                    k *= 1.4f;
                    break;
                case GRASP:
                    k *= feud.hero.state == Hero.GUARD || feud.hero.sinceGuard < 0.5f ? 4 : far < 650 ? 1.1f : 0;
                    break;
                case CLIMB:
                    k *= high && far < 420 ? 5 : far < 260 ? 1.0f : 0.2f;
                    break;
                case CASKET:
                    k *= 1.5f;
                    break;
                case STEP:
                    k *= far > 380 ? 2.2f : 1;
                    break;
                case TIDE:
                    k *= far > 260 ? 1.5f : 0.8f;
                    break;
                case CLASH:
                    k *= far < 620 && feud.hero.grounded ? 1.7f : 0;
                    break;
                default:
                    break;
            }
            if (a == last) k *= 0.15f;
            if (a == last2) k *= 0.5f;
            sum += w[i] = k;
        }
        float r = rng.next() * sum;
        int pick = pool[0];
        for (int i = 0; i < pool.length; i++) {
            r -= w[i];
            if (r <= 0) {
                pick = pool[i];
                break;
            }
        }
        start(pick);
    }

    private static final int[] FIRST0 = {STRING, GUST, STOMP, GRASP, CLIMB, CASKET}, FIRST1 = {FLURRY, STEP, TIDE, CLASH, CASKET},
            POOL0 = {STRING, GUST, STOMP, GRASP, CLIMB, CASKET}, POOL1 = {FLURRY, STEP, GUST, TIDE, CLASH, GRASP, CLIMB, CASKET, STOMP};
    private static final float[] COLD = {0, 0, 1.5f, 5, 6, 4, 15, 0, 2.5f, 5, 11, 13, 0, 0, 0, 0, 0, 0, 0};
    private final float[] weigh = new float[12];

    private void start(int a) {
        last2 = last;
        last = a;
        cold[a] = COLD[a];
        look(hx);
        begin(a);
    }

    /** 收招以后歇多久 */
    private float breath() {
        return (stage == 0 ? 0.38f : 0.22f) + 0.40f * rng.next();
    }

    // ================================================================ 一阶段：单手

    /** 欺身上去。@return 贴上了 */
    private boolean close(float speed, float near, float most) {
        float d = Math.abs(hx - x);
        if (t < 0.02f) feud.cue(Cue.WHOOSH, 0);
        if (d > near && t < most) {
            look(hx);
            body.pose(AncestorBody.DASH);
            vx = body.dir * speed;
            body.trail(x, y, 0.03f, 0.2f);
            if (((int) (t * 40) & 1) == 0) gale.dust(x - body.dir * 40, y, 1, -body.dir, 200);
            return false;
        }
        vx *= 0.15f;
        beat = 1;
        mark = t;
        look(hx);
        return true;
    }

    /** 连环手：掌、肘、腿，停一拍，挑一爪。有时第三下改扫腿，再一脚踩下来 */
    private void string(float dt) {
        if (beat == 0) {
            close(980, 128, 0.46f);
            return;
        }
        float s = t - mark;
        boolean low = variant < 34 && shown0 > 1;
        vx = M.approach(vx, 0, 9, dt);
        if (s < 0.17f) body.pose(AncestorBody.CHARGE);
        if (tick(s, dt, 0.17f)) {
            lunge(AncestorBody.PALM, 420);
            swish(Gale.BEAM, 60, 112, 0, 0.42f, 0.2f);
            feud.cue(Cue.SWING, 0);
        }
        blow(1, s, 0.18f, 0.28f, 10, 168, 50, 156, POKE, 0.15f);
        if (tick(s, dt, 0.44f)) {
            beat = 2;
            lunge(AncestorBody.SIDE, 460);
            swish(Gale.ARC1, 34, 110, 0.3f, 0.62f, 0.18f);
            feud.cue(Cue.SWING, 1);
        }
        blow(2, s, 0.45f, 0.55f, -6, 138, 44, 166, POKE, 0.1f);
        if (low) { // 扫腿：得跳
            if (s > 0.62f && s < 0.80f) body.pose(AncestorBody.KNEEL);
            if (tick(s, dt, 0.80f)) {
                lunge(AncestorBody.SWEEP, 380);
                swish(Gale.ARC2, 30, 30, -0.9f, 0.62f, 0.2f);
                gale.dust(ahead(80), y, 8, body.dir, 420);
                feud.cue(Cue.SWING, 1);
            }
            blow(3, s, 0.81f, 0.93f, 0, 196, -10, 46, LOWS, 0.3f);
            if (tick(s, dt, 1.06f)) {
                body.pose(AncestorBody.AIR);
                vy = 620;
                vx = M.clamp((hx - x) * 2.2f, -520, 520);
                grounded = false;
                feud.cue(Cue.JUMP, 1);
            }
            if (s > 1.06f && !grounded) {
                body.pose(vy < 60 ? AncestorBody.TREAD : AncestorBody.AIR);
                if (vy < 0) vy -= 2600 * dt;
                feud.warn(x - 150, x + 150, 0, 110, 0.2f);
            }
            if (s > 1.16f && grounded && beat == 2) {
                beat = 3;
                mark = t - 2.0f;
                land(1.0f, QUAKE, 150);
            }
            if (beat == 3 && t - mark > 2.55f) done(breath());
            return;
        }
        if (tick(s, dt, 0.72f)) {
            lunge(AncestorBody.KICK, 520);
            swish(Gale.ARC2, 70, 120, 0.25f, 0.72f, 0.2f);
            feud.cue(Cue.SWING, 1);
        }
        blow(3, s, 0.73f, 0.85f, 10, 206, 62, 190, KICKS, 0.2f);
        if (s > 0.96f && s < 1.26f) { // 停一拍，眼里一亮：最后一爪要来了
            body.pose(AncestorBody.CHARGE);
            look(hx);
            if (tick(s, dt, 1.02f)) {
                feud.cue(Cue.TICK, 1);
                glint(AncestorBody.CHARGE);
            }
        }
        if (tick(s, dt, 1.26f)) {
            lunge(AncestorBody.RIP, 560);
            swish(Gale.RIP, 70, 130, 0, 0.95f, 0.24f);
            Gale.Puff f = gale.puff(Gale.SPIKE, ahead(60), y, body.dir, 0, 0.7f, 0.22f);
            f.growY = 2;
            feud.cue(Cue.CLAW, 0);
            feud.shake(0.3f);
        }
        blow(4, s, 1.27f, 1.40f, 0, 176, 0, 250, RIPS, 1.4f);
        if (s > 1.86f) done(breath());
    }

    private static boolean tick(float s, float dt, float at) {
        return s >= at && s - dt < at;
    }

    private void lunge(int pose, float speed) {
        body.pose(pose);
        body.squash(1.5f);
        vx = body.dir * speed;
        body.trail(x, y, 0, 0.16f);
    }

    /** 眼里（或者指尖）一闪：重的要来了 */
    private void glint(int pose) {
        int was = body.pose;
        body.pose = pose;
        float[] e = body.gaze();
        body.pose = was;
        feud.glint(ahead(e[0]), y + e[1]);
    }

    /** 砸在地上：一圈气浪 */
    private void land(float k, Strike s, float r) {
        gale.blast(x, y, 1.1f * k, 0.46f);
        gale.air(x, y + 30, 40, 1300, 50 * k);
        gale.dust(x, y, 12, 0, 380);
        gale.grit(x, y + 6, 10, 420, 0);
        altar.rubble(x, y, 4, 420, 0, 0.7f);
        feud.shake(0.55f + 0.3f * k);
        feud.cue(Cue.SLAM, 0);
        feud.ground(x);
        altar.smash(x - r, x + r, body.dir);
        if (Math.abs(hx - x) < r && hy < y + 120 && hy > y - 60) {
            if (strike(feud.hero, feud.combat, altar.world, x - r, x + r, y - 20, y + 120, s)) contact(0.5f, s);
        }
    }

    /** 破空掌：一掌推出去半场长的气浪。二阶段左右手各一掌，一高一低 */
    private void gust(float dt) {
        float wind = stage == 0 ? 0.60f : 0.46f;
        vx = M.approach(vx, 0, 7, dt);
        if (beat == 0) {
            look(hx);
            body.pose(AncestorBody.CHARGE);
            body.aura = 0.9f * t / wind;
            body.shake = 0.4f * t / wind;
            feud.warn(Math.min(ahead(40), ahead(1180)), Math.max(ahead(40), ahead(1180)), y + 60, y + 166, wind - t);
            if (t < 0.02f) feud.cue(Cue.WIND, 1);
            if (t > wind - 0.16f && t - dt <= wind - 0.16f) glint(AncestorBody.CHARGE);
            if (once(0, wind)) fire(112, 1180, 150);
            return;
        }
        if (beat == 1) {
            blow(1, t, wind, wind + 0.24f, 30, 1180, 62, 166, PALM, 0.1f);
            if (stage == 1 && t > wind + 0.34f) {
                look(hx);
                body.pose(AncestorBody.CHARGE);
                feud.warn(Math.min(ahead(40), ahead(1100)), Math.max(ahead(40), ahead(1100)), y - 10, y + 84, wind + 0.72f - t);
                if (once(1, wind + 0.72f)) fire(36, 1100, 120);
            } else if (stage == 0 && t > wind + 0.52f) done(breath());
            return;
        }
        blow(2, t, wind + 0.72f, wind + 0.94f, 30, 1100, -10, 84, PALM, 0.1f); // 第二掌贴着地：跳
        if (t > wind + 1.25f) done(breath());
    }

    private void fire(float high, float reach, float thick) {
        body.pose(AncestorBody.THRUST);
        body.squash(-3);
        vx = -body.dir * 220;
        float hand = ahead(86), y0 = y + high;
        gale.beam(hand, y0, body.dir, reach, thick * 1.5f, 0.46f, false);
        Gale.Puff f = gale.puff(Gale.ARC2, ahead(150), y0, -body.dir, 0, 0.9f, 0.26f); // 掌前炸开的一圈
        f.vx = body.dir * 900;
        f.growY = 2.2f;
        f.back = true;
        gale.air(hand + body.dir * 120, y0, 50, 2200, 74);
        for (int i = 0; i < 7; i++) gale.dust(ahead(140 + 140 * i), y, 2, body.dir, 520);
        feud.cue(Cue.PALM, 0);
        feud.shake(0.6f);
        feud.kickTo(body.dir * 12, 0);
        feud.blown(body.dir * 700);
        altar.smash(Math.min(ahead(80), ahead(reach)), Math.max(ahead(80), ahead(reach)), body.dir);
    }

    /** 震脚：两边各跑出去一道气浪，震起来三块石板，悬一下再朝你飞 */
    private void stomp(float dt) {
        vx = M.approach(vx, 0, 8, dt);
        if (beat == 0) {
            look(hx);
            body.pose(AncestorBody.STOMP);
            body.lift = 14 * M.smooth(0, 0.3f, t);
            feud.warn(x - 1000, x + 1000, 0, 70, 0.46f - t + Math.abs(hx - x) / 900);
            feud.warn(x - 170, x + 170, 0, 190, 0.46f - t);
            if (t < 0.02f) feud.cue(Cue.WIND, 0);
            if (once(0, 0.46f)) {
                body.lift = 0;
                body.pose(AncestorBody.CHARGE);
                body.squash(-6);
                gale.blast(x + body.dir * 20, y, 1.35f, 0.52f);
                land(1.2f, QUAKE, 160);
                for (int s = -1; s <= 1; s += 2) crest(x + s * 60, s * 900, 70);
                if (stage == 1) for (int s = -1; s <= 1; s += 2) crest(x + s * 20, s * 560, 70);
                float way = hx > x ? 1 : -1;
                for (int i = 0; i < 3; i++) stone(x + way * (110 + 120 * i), i);
            }
            return;
        }
        if (beat == 1 && t > 0.9f) { // 手一拨
            body.pose(AncestorBody.GRASP);
            look(hx);
            beat = 2;
            feud.cue(Cue.SWING, 0);
        }
        if (t > 1.5f) done(breath());
    }

    private void crest(float at, float v, float tall) {
        for (Crest c : crests) {
            if (c.live) continue;
            c.live = true;
            c.x = at;
            c.v = v;
            c.t = 0;
            c.tall = tall;
            return;
        }
    }

    private void stone(float at, int i) {
        for (Stone s : stones) {
            if (s.live) continue;
            s.live = true;
            s.state = 0;
            s.kind = i % 3;
            s.x = M.clamp(at, 80, Altar.WIDE - 80);
            s.y = -20;
            s.vx = 0;
            s.vy = 860 + 50 * i;
            s.t = 0;
            s.go = 0.56f + 0.17f * i;
            s.rot = rng.range(-0.3f, 0.3f);
            s.spin = rng.range(-3, 3);
            altar.rubble(s.x, 0, 2, 260, 0, 0.6f);
            return;
        }
    }

    /** 擒龙手：隔空抓人，抓着了拽到跟前摔出去。抓空了他自己收不住 */
    private void grasp(float dt) {
        vx = M.approach(vx, 0, 7, dt);
        float reach = 660;
        if (beat == 0) {
            look(hx);
            body.pose(AncestorBody.GRASP);
            body.aura = 0.7f;
            feud.warn(Math.min(ahead(0), ahead(reach)), Math.max(ahead(0), ahead(reach)), y - 20, y + 240, 0.66f - t);
            if (t < 0.02f) feud.cue(Cue.VOID, 0);
            if (((int) (t * 60) % 4) == 0) { // 气往他掌心里倒灌
                float q = rng.range(180, reach);
                feud.motes.emit(Motes.SPARK, ahead(q), y + rng.range(20, 210), -body.dir * 900, 0, 3.4f, 0.24f, 0xFFFF6068);
            }
            if (once(0, 0.66f)) {
                body.pose(AncestorBody.CRUSH);
                body.squash(3);
                Gale.Puff f = gale.puff(Gale.RAKE, ahead(330), y + 110, body.dir, 0, 1.5f, 0.24f);
                f.kx = 1.9f;
                f.vx = -body.dir * 900;
                feud.cue(Cue.CLAW, 1);
                gale.air(ahead(320), y + 110, 260, -900, -46);
                float p = ahead(-10), q = ahead(reach);
                if (strike(feud.hero, feud.combat, altar.world, Math.min(p, q), Math.max(p, q), y - 20, y + 240, SEIZE) && feud.combat.touched == Combat.HURT) {
                    held = 0.42f;
                    beat = 3;
                    mark = t;
                }
            }
            return;
        }
        if (beat == 1 && t > 0.80f) beat = 2; // 抓空了
        if (beat == 2) {
            body.pose(t < 1.1f ? AncestorBody.CRUSH : AncestorBody.STAND);
            if (t > 1.75f) done(0.3f);
            return;
        }
        if (beat >= 3) { // 抓着了：拽过来，往地上一掼，再摔出去
            float s = t - mark, to = ahead(92);
            Hero h = feud.hero;
            if (held > 0) {
                held -= dt;
                h.x = M.approach(hx, to, 15, dt) * altar.world.side;
                h.y = M.approach(h.y, y + 96, 15, dt);
                h.vx = h.vy = 0;
                if (held <= 0) {
                    body.pose(AncestorBody.PALM);
                    feud.hurl(body.dir, 760, 300);
                    gale.hit(to, y + 90, body.dir, 0.2f, 2, 1.2f);
                    gale.beam(ahead(70), y + 108, body.dir, 420, 190, 0.3f, false);
                    gale.air(to, y + 90, 40, 1400, 60);
                    feud.cue(Cue.SMASH, 0);
                    feud.hitStop(0.08f);
                    feud.shake(0.9f);
                }
            }
            if (s > 1.05f) done(breath());
        }
    }

    /** 登天：一爪把人挑上天，闪到上头再踏下来 */
    private void climb(float dt) {
        if (beat == 0) {
            vx = M.approach(vx, 0, 8, dt);
            look(hx);
            body.pose(AncestorBody.CHARGE);
            if (t < 0.02f) {
                feud.cue(Cue.WIND, 0);
                glint(AncestorBody.CHARGE);
            }
            if (t > 0.34f) {
                beat = 1;
                mark = t;
                feud.cue(Cue.WHOOSH, 0);
            }
            return;
        }
        float s = t - mark;
        if (beat == 1) {
            body.pose(AncestorBody.DASH);
            look(hx);
            vx = body.dir * 1250;
            body.trail(x, y, 0.025f, 0.2f);
            feud.warn(Math.min(ahead(0), ahead(330)), Math.max(ahead(0), ahead(330)), y, y + 270, 0.15f);
            if (Math.abs(hx - x) < 100 || s > 0.26f) {
                beat = 2;
                mark = t;
                lunge(AncestorBody.RIP, 200);
                vy = 300;
                grounded = false;
                swish(Gale.RIP, 60, 140, 0, 1.15f, 0.26f);
                Gale.Puff f = gale.puff(Gale.SPIKE, ahead(50), y, body.dir, 0, 1.0f, 0.3f);
                f.growY = 2.4f;
                gale.blast(ahead(50), y, 0.6f, 0.34f);
                feud.cue(Cue.CLAW, 0);
                feud.shake(0.4f);
            }
            return;
        }
        if (beat == 2) {
            vx = M.approach(vx, 0, 9, dt);
            if (blow(1, s, 0, 0.13f, -10, 180, 0, 280, LIFTS, 1.8f) && feud.combat.touched == Combat.HURT) feud.toss(0, 900);
            if (s > 0.24f) { // 人影一虚，已经在上头了
                beat = 3;
                mark = t;
                gale.puff(Gale.WISP, x, y + 90, 1, 0, 0.5f, 0.3f);
                body.gone = 1;
                feud.cue(Cue.WHOOSH, 1);
            }
            return;
        }
        if (beat == 3) {
            hover = true;
            vx = vy = 0;
            x = M.clamp(hx, 120, Altar.WIDE - 120);
            y = Math.min(560, Math.max(hy + 190, 300));
            body.gone = M.smooth(0.16f, 0.04f, s);
            body.pose(AncestorBody.TREAD);
            feud.warn(x - 110, x + 110, 0, y, 0.40f - s);
            if (s > 0.02f && s - dt <= 0.02f) gale.puff(Gale.WISP, x, y + 90, -1, 0, 0.5f, 0.3f);
            if (s > 0.10f && s - dt <= 0.10f) glint(AncestorBody.TREAD);
            if (s > 0.36f) {
                beat = 4;
                mark = t;
                hover = false;
                vy = -2100;
                body.gone = 0;
                feud.cue(Cue.DIVE, 0);
                Gale.Puff f = gale.puff(Gale.SPIKE, x, y + 30, 1, 0, 0.9f, 0.26f);
                f.ky = 1.6f;
                f.vy = -1500;
            }
            return;
        }
        if (beat == 4) {
            body.trail(x, y, 0.02f, 0.2f);
            blow(2, s, 0, 0.6f, -58, 58, -50, 120, TREADS, -1.2f);
            if (grounded) {
                beat = 5;
                mark = t;
                body.pose(AncestorBody.KNEEL);
                land(1.1f, QUAKE, 150);
                crest(x + 50, 760, 60);
                crest(x - 50, -760, 60);
            }
            return;
        }
        vx = M.approach(vx, 0, 9, dt);
        if (s > 0.55f) done(breath());
    }

    /** 破道之九十 · 黑棺（弃咏）：两指一竖，棺材从脚下合拢 */
    private void casket(float dt) {
        vx = M.approach(vx, 0, 7, dt);
        if (beat == 0) {
            look(hx);
            body.pose(AncestorBody.SEAL);
            body.aura = 1;
            if (t < 0.02f) {
                feud.cue(Cue.RITE, 0);
                feud.incant();
            }
            if (once(0, stage == 0 ? 0.50f : 0.36f)) {
                feud.casket.call(hx, altar.floor(hx, hy + 20));
                body.pose(AncestorBody.GRASP);
            }
            return;
        }
        Casket c = feud.casket;
        if (beat == 1) { // 五指一收，盖子合上
            look(c.x);
            if (c.t > Casket.SHUT - 0.18f) body.pose(AncestorBody.CRUSH);
            if (!c.on()) {
                if (c.split) stagger(1.9f);
                else done(0.5f);
            } else if (c.t > Casket.SHUT + 0.35f && !c.caught) beat = 2;
            return;
        }
        if (t > 0.1f) done(0.6f);
    }

    // ================================================================ 二阶段：双手

    /** 双手连环：六下，高的低的混着来，最后抱拳砸下来 */
    private void flurry(float dt) {
        if (beat == 0) {
            close(1240, 132, 0.40f);
            return;
        }
        float s = t - mark;
        boolean other = variant < 50;
        if (beat < 3) vx = M.approach(vx, 0, 9, dt);
        if (s < 0.13f) body.pose(AncestorBody.CHARGE);
        if (tick(s, dt, 0.13f)) {
            lunge(AncestorBody.PALM, 460);
            swish(Gale.BEAM, 64, 112, 0, 0.5f, 0.2f);
            feud.cue(Cue.SWING, 0);
        }
        blow(1, s, 0.14f, 0.23f, 6, 180, 50, 160, POKE, 0.1f);
        if (tick(s, dt, 0.35f)) {
            beat = 2;
            lunge(AncestorBody.SIDE, 480);
            swish(Gale.RAKE, 110, 104, 0, 0.66f, 0.2f);
            feud.cue(Cue.SWING, 1);
        }
        blow(2, s, 0.36f, 0.46f, 6, 200, 50, 160, POKE, 0);
        float a = other ? 0.60f : 0.84f, b = other ? 0.86f : 0.58f; // 先高后低，或者先低后高
        if (tick(s, dt, a)) {
            lunge(AncestorBody.KICK, 560);
            swish(Gale.ARC2, 76, 124, 0.25f, 0.8f, 0.2f);
            feud.cue(Cue.SWING, 1);
        }
        blow(3, s, a + 0.01f, a + 0.11f, 10, 214, 64, 196, KICKS, 0.2f);
        if (s > b - 0.12f && s < b) body.pose(AncestorBody.KNEEL);
        if (tick(s, dt, b)) {
            lunge(AncestorBody.SWEEP, 420);
            Gale.Puff f = gale.puff(Gale.LOW, ahead(90), y, body.dir, 0, 0.55f, 0.26f);
            f.vx = body.dir * 420;
            swish(Gale.ARC2, 50, 28, -0.9f, 0.66f, 0.2f);
            feud.cue(Cue.SWING, 0);
        }
        blow(4, s, b + 0.01f, b + 0.11f, 0, 206, -10, 48, LOWS, 0.3f);
        if (s > 1.0f && s < 1.20f) {
            body.pose(AncestorBody.CHARGE);
            look(hx);
            if (tick(s, dt, 1.04f)) {
                feud.cue(Cue.TICK, 1);
                glint(AncestorBody.CHARGE);
            }
        }
        if (tick(s, dt, 1.20f)) {
            lunge(AncestorBody.RIP, 560);
            swish(Gale.RIP, 70, 130, 0, 1.05f, 0.24f);
            feud.cue(Cue.CLAW, 0);
        }
        blow(5, s, 1.21f, 1.33f, 0, 184, 0, 262, RIPS, 1.4f);
        if (tick(s, dt, 1.50f)) { // 抱拳跳起来
            beat = 3;
            body.pose(AncestorBody.TREAD);
            vy = 700;
            vx = M.clamp((hx - x) * 1.9f, -760, 760);
            grounded = false;
            feud.cue(Cue.JUMP, 1);
            glint(AncestorBody.TREAD);
        }
        if (beat == 3) {
            feud.warn(x - 170, x + 170, 0, 130, 0.25f);
            body.trail(x, y, 0.03f, 0.2f);
            if (vy < 0) vy -= 2800 * dt;
            if (grounded && s > 1.62f) {
                beat = 4;
                mark = t - 3;
                body.pose(AncestorBody.KNEEL);
                land(1.35f, QUAKE, 175);
                crest(x + 60, 820, 66);
                crest(x - 60, -820, 66);
            }
        }
        if (beat == 4 && t - mark > 3.62f) done(breath());
    }

    private float fromX, toX;

    /** 血遁：散成一道血光，从另一头出来。光往哪边收，人就在哪边 */
    private void blink(float dt) {
        vx = 0;
        if (beat == 0) {
            body.pose(AncestorBody.STAND);
            body.gone = M.smooth(0, 0.20f, t);
            if (t < 0.02f) feud.cue(Cue.RIFT, 0);
            if (once(0, 0.20f)) {
                fromX = x;
                float side = variant < 64 ? Math.signum(hx - x) : -Math.signum(hx - x);
                if (side == 0) side = 1;
                toX = hx + side * 150;
                if (toX < 110 || toX > Altar.WIDE - 110) toX = hx - side * 150;
                toX = M.clamp(toX, 110, Altar.WIDE - 110);
                Gale.Puff f = gale.puff(Gale.STREAK, x, y + 92, toX > x ? 1 : -1, 0, 0.9f, 0.34f);
                f.vx = (toX - x) / 0.26f;
                f.kx = Math.max(0.7f, Math.abs(toX - x) / 620);
                gale.sparks(x, y + 90, 14, 420, (toX - x) * 0.8f);
            }
            return;
        }
        float s = t - 0.20f;
        if (beat == 1) {
            body.gone = 1;
            x = M.lerp(fromX, toX, M.smooth(0, 0.26f, s));
            y = altar.floor(x, Math.max(hy + 20, 110));
            if (s > 0.08f) { // 往落点收
                for (int i = 0; i < 1; i++) {
                    float a = rng.range(0, M.TAU), r = rng.range(70, 150);
                    feud.motes.emit(Motes.SPARK, toX + M.cos(a) * r, y + 90 + M.sin(a) * r, -M.cos(a) * r * 5, -M.sin(a) * r * 5, 4, 0.18f, 0xFFFF4050);
                }
            }
            if (s > 0.30f) {
                beat = 2;
                mark = t;
                x = toX;
                body.gone = 0;
                look(hx);
                body.pose(AncestorBody.CHARGE);
                glint(AncestorBody.CHARGE);
                feud.cue(Cue.TICK, 0);
            }
            return;
        }
        float q = t - mark;
        if (q < 0.26f) look(hx);
        if (tick(q, dt, 0.26f)) {
            lunge(AncestorBody.SIDE, 620);
            swish(Gale.RAKE, 120, 104, 0, 0.9f, 0.22f);
            swish(Gale.ARC2, 60, 104, 0, 0.8f, 0.2f);
            feud.cue(Cue.CLAW, 1);
        }
        blow(1, q, 0.27f, 0.38f, -10, 220, 40, 176, SWIPE, 0.1f);
        if (q > 0.40f) vx = M.approach(vx, 0, 9, dt);
        if (q > 0.62f) {
            if (rng.next() < 0.4f) { // 贴着接一套
                start(FLURRY);
                beat = 1;
                mark = 0;
            } else done(breath() * 0.7f);
        }
    }

    /** 血罡：一身的气往外一爆，正打着他的全给震开 */
    private void burst(float dt) {
        vx = M.approach(vx, 0, 8, dt);
        body.pose(t < 0.72f ? AncestorBody.ROAR : AncestorBody.KNEEL);
        if (beat == 0) {
            body.aura = 1;
            body.shake = 0.6f;
            feud.warn(x - 262, x + 262, y - 20, y + 300, 0.40f - t);
            if (t < 0.02f) {
                cold[BURST] = COLD[BURST];
                feud.cue(Cue.WIND, 0);
            }
            if (((int) (t * 60) & 1) == 0) {
                float a = rng.range(0, M.TAU);
                feud.motes.emit(Motes.SPARK, x + M.cos(a) * 190, y + 90 + M.sin(a) * 170, -M.cos(a) * 900, -M.sin(a) * 800, 4, 0.20f, 0xFFFF5058);
            }
            if (once(0, 0.40f)) {
                Gale.Puff f = gale.puff(Gale.NOVA, x, y + 96, body.dir, 0, 0.8f, 0.34f);
                f.growX = f.growY = 3.0f;
                gale.blast(x, y, 1.5f, 0.5f);
                gale.air(x, y + 96, 40, 1700, 90);
                feud.cue(Cue.SHOCK, 0);
                feud.cue(Cue.BURST, 0);
                feud.shake(0.95f);
                feud.lens.split(10);
                altar.smash(x - 260, x + 260, body.dir);
                if (Math.abs(hx - x) < 262 && hy < y + 300 && strike(feud.hero, feud.combat, altar.world, x - 262, x + 262, y - 20, y + 300, NOVA)) contact(0.4f, NOVA);
            }
            return;
        }
        if (t > 1.20f) done(0.25f);
    }

    /** 推海：双掌一推，背后那道血浪真的砸下来，横着扫过整个场子 */
    private void tide(float dt) {
        vx = M.approach(vx, 0, 7, dt);
        if (beat == 0) {
            look(hx);
            body.pose(t < 0.55f ? AncestorBody.CRUSH : AncestorBody.CHARGE);
            body.aura = 1;
            feud.swell = M.smooth(0, 0.85f, t);
            if (t < 0.02f) feud.cue(Cue.TIDE, 0);
            if (once(0, 0.92f)) {
                body.pose(AncestorBody.THRUST);
                body.squash(-4);
                tideDir = body.dir;
                tideX = x + tideDir * 30;
                tideT = 0;
                fire(100, 360, 190);
                feud.cue(Cue.SURGE, 0);
                feud.shake(0.9f);
            }
            return;
        }
        if (t > 1.75f) done(breath());
    }

    /** 对掌：他一掌推过来，你迎上去，两股气浪顶在一块儿 */
    private void clash(float dt) {
        if (clash >= 0) {
            clashT += dt;
            body.pose(AncestorBody.LEFT);
            body.shake = 0.8f;
            float pushScale = diff == 0 ? 0.80f : diff == 2 ? 1.18f : 1.0f;
            clash -= (0.20f + 0.035f * clashT) * pushScale * dt;
            vx = 0;
            if (clash >= 1 || clash <= 0 || clashT > 5.5f) {
                boolean won = clash > 0.5f;
                clash = -1;
                feud.clashed(won);
                if (won) {
                    knock(-body.dir * 620, 520);
                    poise = 0;
                    hp = Math.max(1, hp - 420);
                    juggle = 0;
                    rest = 0;
                    after = 2.2f;
                } else done(0.7f);
            }
            return;
        }
        vx = M.approach(vx, 0, 7, dt);
        look(hx);
        body.pose(AncestorBody.LEFT);
        body.aura = 1;
        body.shake = 0.5f;
        if (t < 0.02f) feud.cue(Cue.WIND, 1);
        if (tick(t, dt, 0.42f)) {
            glint(AncestorBody.LEFT);
            feud.cue(Cue.TICK, 0);
        }
        feud.warn(Math.min(ahead(40), ahead(1100)), Math.max(ahead(40), ahead(1100)), y + 40, y + 190, 1.20f - t);
        if (beat == 0 && t > 1.20f) { // 没人接：这一掌就推出去了
            beat = 1;
            fire(110, 1150, 210);
        }
        if (beat == 1) {
            blow(1, t, 1.20f, 1.44f, 30, 1150, 46, 190, PALM, 0.1f);
            if (t > 1.95f) done(breath());
        }
    }

    private float after;

    /** 主角迎上来了 */
    boolean meet() {
        if (act != CLASH || clash >= 0 || beat != 0 || t < 0.30f) return false;
        float d = (hx - x) * body.dir;
        if (d < 40 || d > 640 || hy > y + 120) return false;
        clash = 0.5f;
        clashT = 0;
        return true;
    }

    // ---------------------------------------------------------------- 黑棺 · 全咏

    static final String[] VERSE = {"潮声止于喉", "旧骨立为墙", "九十钉封四方", "一生血作漆", "落盖"};
    static final float LINE = 0.86f, SEALED = LINE * 5 + 0.9f;

    /** 一句句念。念的时候天上往下掉棺钉，近了能打断；念完，整片天地都在棺里 */
    private void chant(float dt) {
        if (beat == 0) {
            hover = true;
            body.pose(AncestorBody.SEAL);
            body.aura = 1;
            if (t < 0.02f) {
                chantHurt = 0;
                cracks = 0;
                feud.cue(Cue.RITE, 0);
                feud.incant();
            }
            vx = M.approach(vx, M.clamp(Altar.HAND - x, -300, 300), 3, dt);
            vy = ((176 + 10 * M.sin(t * 2)) - y) * 4;
            look(hx);
            int v = (int) (t / LINE);
            if (v != verse && v < VERSE.length) {
                verse = v;
                feud.cue(Cue.TOLL, v == 4 ? 0 : 1);
                feud.shake(0.3f + 0.08f * v);
                gale.air(x, y + 100, 60, 1000, 30 + 10 * v);
                if (v < 4) nail(hx + feud.hero.vx * altar.world.side * 0.35f);
            }
            if (v < 4 && tick(t % LINE, dt, 0.43f)) nail(hx);
            shut = 0.55f * M.smooth(0, LINE * 5, t);
            if (t > LINE * 5) {
                beat = 1;
                mark = t;
                body.pose(AncestorBody.CRUSH);
                feud.cue(Cue.COFFIN, 0);
                feud.sealing();
            }
            return;
        }
        float s = t - mark;
        if (beat == 1) { // 合盖
            shut = M.lerp(0.55f, 1, M.smooth(0.1f, 0.7f, s));
            vx = vy = 0;
            moveAge = 99;
            if (s > 1.15f) {
                beat = 2;
                mark = t;
                darkT = -1;
                body.gone = 1;
                variant = 0;
            }
            return;
        }
        if (beat == 2) { // 漆黑里的四击：先看见眼睛
            hover = true;
            body.gone = 1;
            int k = (int) (s / 1.42f);
            float q = s - k * 1.42f;
            if (k >= 4) {
                beat = 3;
                mark = t;
                darkT = -1;
                cracks = 4;
                feud.cue(Cue.CRACK, 0);
                return;
            }
            if (q < 0.12f && variant == k) { // 从哪一边来
                variant = k + 1;
                darkDir = rng.next() < 0.5f ? 1 : -1;
                if (hx < 500) darkDir = -1;
                if (hx > Altar.WIDE - 500) darkDir = 1;
                darkT = 0;
                darkX = hx - darkDir * 330;
                landed = -1;
                feud.cue(Cue.TICK, 0);
            }
            if (darkT >= 0) {
                darkT += dt;
                if (darkT < 0.50f) darkX = M.approach(darkX, hx - darkDir * 330, 9, dt);
                x = darkX;
                y = Math.max(0, altar.floor(hx, hy + 30));
                body.dir = (int) darkDir;
                if (darkT < 0.80f) feud.warn(hx - 300, hx + 300, 0, 260, 0.66f - darkT);
                if (tick(darkT, dt, 0.64f)) {
                    Gale.Puff f = gale.puff(Gale.RAKE, darkX + darkDir * 330, hy + 84, darkDir, 0, 1.3f, 0.26f);
                    f.kx = 2.2f;
                    f.vx = darkDir * 700;
                    gale.air(hx, hy + 80, 40, 1200, 40);
                    feud.cue(Cue.CLAW, 1);
                    feud.shake(0.5f);
                }
                if (darkT > 0.65f && darkT < 0.78f && landed != 9) {
                    float a = darkX, b = darkX + darkDir * 520;
                    if (strike(feud.hero, feud.combat, altar.world, Math.min(a, b), Math.max(a, b), hy - 10, hy + 200, DARK)) {
                        landed = 9;
                        contact(0.1f, DARK);
                    }
                }
                if (darkT > 1.0f) {
                    darkT = -1;
                    cracks = Math.max(cracks, k + 1);
                }
            }
            return;
        }
        // 裂开了，等你那一刀
        body.gone = 1;
        x = M.clamp(hx + (hx > Altar.WIDE / 2 ? -300 : 300), 200, Altar.WIDE - 200);
        y = 120;
        if (s > 5.5f) split(false);
    }

    /** 棺材从里头被劈开：天光照进来 */
    void split(boolean mine) {
        shut = 0;
        cracks = 0;
        verse = -1;
        hover = false;
        body.gone = 0;
        look(hx);
        feud.sundered(mine);
        if (mine) {
            stagger(3.6f);
            hp = Math.max(1, hp - 500);
            vy = 240;
            grounded = false;
        } else done(0.8f);
    }

    /** 等着被劈开 */
    boolean cracked() {
        return act == CHANT && beat == 3;
    }

    private void nail(float at) {
        for (Spike s : spikes) {
            if (s.live) continue;
            s.live = true;
            s.x = M.clamp(at, 60, Altar.WIDE - 60);
            s.t = 0;
            s.kind = rng.below(3);
            return;
        }
    }

    // ================================================================ 场上的东西

    private void things(float dt) {
        if (after > 0) after -= dt;
        for (Crest c : crests) {
            if (!c.live) continue;
            c.t += dt;
            c.x += c.v * dt;
            if (c.t > 1.25f || c.x < 30 || c.x > Altar.WIDE - 30) {
                c.live = false;
                continue;
            }
            float h = c.tall * M.smooth(1.25f, 0.7f, c.t);
            feud.warn(Math.min(c.x, c.x + c.v * 0.5f) - 30, Math.max(c.x, c.x + c.v * 0.5f) + 30, 0, h, Math.max(0, ((hx - c.x) * Math.signum(c.v) - 30) / Math.abs(c.v)));
            if (((int) (c.t * 60) % 3) == 0) gale.dust(c.x, 0, 1, Math.signum(c.v), 260);
            if (strike(feud.hero, feud.combat, altar.world, c.x - 34, c.x + 34, -10, h, CRAWL)) contact(0.5f, CRAWL);
        }
        for (Stone s : stones) {
            if (!s.live) continue;
            s.t += dt;
            s.rot += s.spin * dt;
            if (s.state == 0) {
                s.vy = s.t < 0.16f ? s.vy : M.approach(s.vy, 0, 12, dt);
                s.y += s.vy * dt;
                if (s.t > s.go - 0.24f) s.spin = M.approach(s.spin, 0, 8, dt);
                if (s.t > s.go) {
                    s.state = 1;
                    s.t = 0;
                    float dx = hx - s.x, dy = hy + 76 - s.y, d = M.hypot(dx, dy) + 1;
                    s.vx = dx / d * 1120;
                    s.vy = dy / d * 1120;
                    s.spin = 9;
                    gale.puff(Gale.LOW, s.x, s.y, 1, (float) Math.atan2(dy, dx) + M.PI / 2, 0.34f, 0.18f);
                    feud.cue(Cue.THROW, 1);
                }
                continue;
            }
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            boolean wall = s.x < 20 || s.x > Altar.WIDE - 20 || s.y < 10 && s.vy < 0;
            if (s.state == 1) {
                float eta = M.hypot(hx - s.x, hy + 70 - s.y) / 1120;
                feud.warn(Math.min(s.x, s.x + s.vx * 0.4f) - 30, Math.max(s.x, s.x + s.vx * 0.4f) + 30, Math.min(s.y, s.y + s.vy * 0.4f) - 40, Math.max(s.y, s.y + s.vy * 0.4f) + 40, eta);
                if (strike(feud.hero, feud.combat, altar.world, s.x - 34, s.x + 34, s.y - 44, s.y + 44, STONE)) {
                    contact(0.1f, STONE);
                    wall = true;
                }
            } else if (Math.abs(s.x - x) < 70 && Math.abs(s.y - y - 90) < 110 && open()) { // 斩回去的：砸他自己
                float way = Math.signum(s.vx);
                unsettle(0.16f);
                harm(330, way);
                gale.hit(s.x, s.y, way, 0.2f, 2, 1.1f);
                feud.cue(Cue.SMASH, 0);
                feud.hitStop(0.06f);
                feud.say("奉还");
                wall = true;
            }
            if (wall || s.t > 1.6f) {
                s.live = false;
                altar.rubble(s.x, s.y, 4, 300, s.vx * 0.2f, 0.7f);
                gale.grit(s.x, s.y, 9, 420, 0);
                feud.cueAt(Cue.CRACK, 0, s.x);
            }
        }
        if (tideT >= 0) {
            tideT += dt;
            float v = 980;
            tideX += tideDir * v * dt;
            feud.swell = M.approach(feud.swell, 0.4f, 1, dt);
            feud.warn(Math.min(tideX, tideX + tideDir * v * 0.6f), Math.max(tideX, tideX + tideDir * v * 0.6f), 0, 92, Math.max(0, ((hx - tideX) * tideDir - 60) / v));
            gale.dust(tideX, 0, 2, tideDir, 620);
            if (((int) (tideT * 60) % 5) == 0) gale.sparks(tideX - tideDir * 40, 110, 3, 380, tideDir * 700);
            altar.smash(tideX - 60, tideX + 60, tideDir);
            if (strike(feud.hero, feud.combat, altar.world, tideX - 66, tideX + 66, -10, 90, SURF)) contact(0.4f, SURF);
            if (tideX < -260 || tideX > Altar.WIDE + 260) tideT = -1;
        }
        for (Spike s : spikes) {
            if (!s.live) continue;
            s.t += dt;
            if (s.t < 0.62f) feud.warn(s.x - 46, s.x + 46, 0, 400, 0.58f - s.t);
            if (s.t >= 0.58f && s.t - dt < 0.58f) {
                float g = altar.floor(s.x, 400);
                gale.puff(Gale.LOW, s.x, g, 1, 0, 0.42f, 0.28f);
                gale.grit(s.x, g + 6, 7, 340, 0);
                feud.shake(0.35f);
                feud.cueAt(Cue.NAIL, s.kind, s.x);
                if (strike(feud.hero, feud.combat, altar.world, s.x - 40, s.x + 40, g - 10, 420, NAILS)) contact(-1, NAILS);
            }
            if (s.t > 1.7f) s.live = false;
        }
        feud.swell = M.approach(feud.swell, tideT >= 0 || act == TIDE && beat == 0 ? feud.swell : 0, 1.4f, dt);
    }

    /** 不打折扣地伤他一下 */
    void harm(float amount, float away) {
        if (!open() && act != CASKET) return;
        hp = Math.max(stage == 0 ? gates[1] : 1, hp - amount);
        body.flash = 0.4f;
        body.shake = 1;
        if (!steady() && act != STAGGER) knock(away * 260, 480);
    }

    /** 主角的刀、暗器扫过 x0..x1、y0..y1：石板斩得回去 */
    boolean swept(float x0, float x1, float y0, float y1, boolean hard) {
        boolean any = false;
        for (Stone s : stones) {
            if (!s.live || s.state == 2 || s.state == 0 && s.t < 0.1f) continue;
            if (s.x + 36 < x0 || s.x - 36 > x1 || s.y + 46 < y0 || s.y - 46 > y1) continue;
            any = true;
            float dx = x - s.x, dy = y + 90 - s.y, d = M.hypot(dx, dy) + 1;
            s.state = 2;
            s.t = 0;
            s.vx = dx / d * 1700;
            s.vy = dy / d * 1700;
            s.spin = -14;
            gale.hit(s.x, s.y, Math.signum(dx), 0, 1, 0.8f);
            feud.cue(Cue.HIT, 1);
            feud.hitStop(0.04f);
        }
        return any;
    }
}
