package io.github.capsopasme.decay.game;

/**
 * 主角在跑酷里怎么动：一直往右，脚下的事交给 {@link Road}。骨架、姿势、关键帧都是原来那一套。
 *
 * 地上：跑、跳、滑铲；空中：翻、滑翔、坠地；碰上光带就踩着滑，够得着的崖沿会自己翻上去。
 * 手上的活（掷刃、挥刀）叠在任何动作上头，不耽误脚下。
 */
final class Runner {
    static final int RUN = 0, JUMP = 1, FLIP = 2, GLIDE = 3, SLIDE = 4, WINDUP = 5, DIVE = 6, LAND = 7, SOFT = 8, GRIND = 9,
            TWIRL = 10, VAULT = 11, RIDE = 12, REEL = 13, RISEN = 14, DEAD = 15, SWING = 16;
    /** 自己飞的两样（见 {@link Soar}）：风鸢按住升、松手落；鹤翼半空里想扇几下扇几下 */
    static final int KITE = 1, CRANE = 2;
    /** 吊在荡环上的时候，手比脚高多少 */
    static final float HANDS = 130;

    static final float GRAVITY = 2900, JUMP_V = 1220, FLIP_V = 1390, DIVE_V = -2700, TALL = 108, LOW = 44;
    private static final float CADENCE = 2.05f, COYOTE = 0.10f, BUFFER = 0.14f;
    /** 一口气能滑翔多久 */
    static final float GLIDE_TIME = 1.25f;
    static final float SLIDE_MIN = 0.42f, SLIDE_MOST = 1.35f;

    interface Events {
        void jumped();

        void flipped();

        void landed(float power);

        void slammed();

        void dived();

        void slid();

        void stepped();

        void vaulted();

        /** 被花弹起来 */
        void sprung(Road.Slab bloom);

        /** 乘上了风 */
        void lifted();

        /** 踩上光带 */
        void railed();

        /** 从底下被扔回来，站稳了 */
        void returned();

        /** 一把抓住了荡环 */
        void swung(Road.Loop loop);

        /** 荡到头，撒手飞出去 */
        void flung();
    }

    /** 替机器人探路的那个：谁也不惊动 */
    static final Events QUIET = new Events() {
        public void jumped() {
        }

        public void flipped() {
        }

        public void landed(float power) {
        }

        public void slammed() {
        }

        public void dived() {
        }

        public void slid() {
        }

        public void stepped() {
        }

        public void vaulted() {
        }

        public void sprung(Road.Slab bloom) {
        }

        public void lifted() {
        }

        public void railed() {
        }

        public void returned() {
        }

        public void swung(Road.Loop loop) {
        }

        public void flung() {
        }
    };

    float x, y, vx, vy;
    int state = RUN;
    float t, phase;
    boolean grounded = true;
    Road.Slab feet;
    float slope;
    /** 眼下该跑多快；由 {@link Skim} 每步给出 */
    float pace = 640;
    /** 一时的冲劲：滑坡、坠地攒出来的，慢慢泄掉 */
    float boost;
    /** 还能在空中翻几次；还能滑翔多久 */
    int flips = 1;
    float wind = GLIDE_TIME;
    /** 手指还按着：跳起来之后就是滑翔；下划的那根还按着 */
    boolean holding, crouching;
    private float coyote, buffer, jumpAge = 9;
    private boolean high, mirror, cut;
    /** 无敌还剩多久 */
    float guard;
    /** 正乘着风 */
    boolean aloft;
    /** 眼下靠什么飞：0 没有；{@link #KITE}、{@link #CRANE}。最高飞到哪儿、翅膀扇过几下 */
    int aero, flaps;
    float aeroTop = 1e9f;

    private float fromX, fromY, lipX, lipY, vaultTime, homeX, homeY, riseTime;
    /** 手里攥着的（或者刚撒开的）那一只荡环；起落的摆角、荡一下多久 */
    Road.Loop loop;
    private float swingFrom, swingTo, swingTime;
    /** 掷刃：出手多久了、用哪只手 */
    private float flick = 9;
    private int hand;
    /** 手上正出着的招（见 {@link Arms}）、第几段、出手多久了 */
    int art = Arms.NONE, combo;
    float artT = 9;
    /** 被道具带着的时候摆什么架势 */
    float[] stance = FOLDED;
    /** 骑着的时候，整个人绕前向轴、竖轴、横轴各转了多少；架势跟得多紧 */
    float roll, yaw, pitch, stiff = 12;

    private float shift, lock, dip, dipV;
    final Pose pose = new Pose();
    final Rig rig = new Rig();
    private final float[] aim = new float[Pose.COUNT], other = new float[Pose.COUNT];

    private final Road road;
    private final Events events;
    /** 只算脚下，不摆姿势，也不踩坏东西 */
    private final boolean scout;

    Runner(Road road, Events events) {
        this(road, events, false);
    }

    Runner(Road road, Events events, boolean scout) {
        this.road = road;
        this.events = events;
        this.scout = scout;
    }

    void begin(float nx, float ny) {
        x = nx;
        y = ny;
        vx = pace;
        vy = 0;
        grounded = true;
        feet = road.under(x, y + 40);
        if (feet != null) y = feet.at(x);
        boost = guard = shift = dip = dipV = slope = 0;
        aero = flaps = 0;
        coyote = buffer = 0;
        flick = artT = 9;
        art = Arms.NONE;
        combo = 0;
        holding = crouching = aloft = false;
        loop = null;
        roll = yaw = pitch = 0;
        fresh();
        set(RUN);
        Pose.run(0, 76, 0, 0, aim);
        pose.snap(aim);
        rig.solve(pose.v, x, y);
    }

    /** 探路的从真身此刻的处境出发 */
    void copy(Runner o) {
        x = o.x;
        y = o.y;
        vx = o.vx;
        vy = o.vy;
        state = o.state;
        t = o.t;
        phase = o.phase;
        grounded = o.grounded;
        feet = o.feet;
        slope = o.slope;
        pace = o.pace;
        boost = o.boost;
        flips = o.flips;
        wind = o.wind;
        holding = o.holding;
        crouching = o.crouching;
        coyote = o.coyote;
        buffer = o.buffer;
        jumpAge = o.jumpAge;
        high = o.high;
        mirror = o.mirror;
        cut = o.cut;
        guard = o.guard;
        aloft = o.aloft;
        aero = o.aero;
        aeroTop = o.aeroTop;
        fromX = o.fromX;
        fromY = o.fromY;
        lipX = o.lipX;
        lipY = o.lipY;
        vaultTime = o.vaultTime;
        homeX = o.homeX;
        homeY = o.homeY;
        riseTime = o.riseTime;
        loop = o.loop;
        swingFrom = o.swingFrom;
        swingTo = o.swingTo;
        swingTime = o.swingTime;
    }

    void set(int s) {
        state = s;
        t = 0;
        if (!scout) pose.unwind();
    }

    /** 空中的本钱还满 */
    void fresh() {
        flips = 1;
        wind = GLIDE_TIME;
    }

    private int rest() {
        return grounded ? feet != null && feet.kind == Road.RAIL ? GRIND : RUN : JUMP;
    }

    // ---------------------------------------------------------------- 操作

    private boolean locked() {
        return state == VAULT && t < vaultTime * 0.6f || state == REEL && t < 0.10f || state == RISEN || state == RIDE || state == DEAD;
    }

    void jump() {
        if (state == RIDE) return;
        if (locked()) {
            buffer = BUFFER + 0.06f;
            return;
        }
        if (grounded && road.ceiling(x, y) < y + TALL + 60) return; // 头顶就是石头，蹦不起来
        jumpAge = 0;
        if (state == SWING) { // 半道上撒手：往上蹿
            letGo(1150);
            high = false;
            events.jumped();
        } else if (grounded || coyote > 0) {
            vy = JUMP_V + M.clamp(slope * vx * 0.30f, 0, 120); // 上坡时借一点坡势；下坡不扣
            grounded = false;
            feet = null;
            coyote = buffer = 0;
            high = cut = false;
            fresh();
            float u = phase / M.TAU - (float) Math.floor(phase / M.TAU);
            mirror = u < 0.5f;
            set(JUMP);
            events.jumped();
        } else if (aero == CRANE) { // 扇一下
            vy = Math.max(vy * 0.3f, 0) + 880;
            high = cut = true;
            coyote = buffer = 0;
            flaps++;
            if (state != GLIDE) set(GLIDE);
        } else if (aero == KITE) { // 提一把线：往上蹿一点，再往后全看按不按着
            vy = Math.max(vy, 420);
            high = cut = true;
            if (state != GLIDE) set(GLIDE);
        } else if (flips > 0) {
            flips--;
            high = cut = true;
            mirror = false;
            vy = FLIP_V;
            set(FLIP);
            events.flipped();
        } else buffer = BUFFER;
    }

    /** 刚蹦起来才发现手指是要横着划：那一跳不算数，落回去 */
    void unhop() {
        if (state != JUMP || jumpAge > 0.13f || high) return;
        cut = true;
        vy = Math.min(vy, -700);
    }

    /** 上划紧接着下划是护体，不是要跳：刚离地的那一跳收回来 */
    void retract() {
        if (state != JUMP || jumpAge > 0.3f || high) return;
        cut = true;
        vy = Math.min(vy, -900);
    }

    /** 往下：地上是滑铲，空中是坠地 */
    void down() {
        if (locked()) return;
        if (state == SWING) letGo(0);
        if (grounded) {
            if (state != SLIDE) {
                set(SLIDE);
                events.slid();
            }
        } else if (state != DIVE && state != WINDUP) {
            set(jumpAge < 0.12f ? DIVE : WINDUP); // 刚跳起来就往下划：手指本来就是要滑铲，那一跳不算数
            if (state == DIVE) vy = DIVE_V;
            high = true;
            events.dived();
        }
    }

    /** 掷出一枚；两只手轮着来 */
    void toss() {
        flick = 0;
        hand ^= 1;
    }

    /** 出一招：kind 是袖刃还是掷影，n 是第几段。只管摆架势，判定在 {@link Arms} */
    void art(int kind, int n) {
        settleArms();
        art = kind;
        combo = n;
        artT = 0;
    }

    /** 收招：葬月转过的那一圈不再往回拧 */
    void settleArms() {
        if (art == Arms.NONE) return;
        art = Arms.NONE;
        if (!scout) pose.unwind();
    }

    /** 从悬停里松开：带着一点向上的劲落回路上 */
    void release(float v) {
        guard = 1.8f;
        grounded = false;
        feet = null;
        vy = v;
        fresh();
        high = cut = true;
        mirror = false;
        set(JUMP);
    }

    // ---------------------------------------------------------------- 遭遇

    void hurt() {
        set(REEL);
        guard = 1.5f;
        vx = Math.min(vx, pace) * 0.70f;
        boost = 0;
        if (grounded) vy = 0;
        else vy = Math.max(vy, 260);
    }

    void die() {
        set(DEAD);
        vx = Math.min(vx, 520) * 0.8f;
        vy = 620;
        grounded = false;
        feet = null;
    }

    /** 弹起来：花、踩怪、坠地反弹。turns 为真时在空中连转几圈 */
    void fling(float v, boolean turns) {
        grounded = false;
        feet = null;
        vy = v;
        fresh();
        high = cut = true;
        mirror = false;
        set(turns ? TWIRL : JUMP);
        if (!turns && !scout) pose.snap(Pose.LEAP);
    }

    /** 掉下去了，被从底下扔回到 (hx,hy) */
    void rise(float hx, float hy) {
        fromX = x;
        fromY = y;
        homeX = hx;
        homeY = hy;
        riseTime = M.clamp((hx - x) / (pace * 1.5f), 0.85f, 1.7f);
        guard = riseTime + 1.2f;
        boost = 0;
        fresh();
        set(RISEN);
    }

    /** 从此由道具带着走，位置和架势都归它管 */
    void board(float[] how) {
        grounded = false;
        feet = null;
        guard = 9;
        stance = how;
        stiff = 12;
        roll = yaw = pitch = 0;
        set(RIDE);
    }

    void alight(float v) {
        guard = 1.8f;
        vx = pace * 1.1f;
        fling(v, true);
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, float time) {
        t += dt;
        buffer -= dt;
        coyote -= dt;
        jumpAge += dt;
        guard -= dt;
        flick += dt;
        artT += dt;
        if (art != Arms.NONE && artT > total()) settleArms();
        boost = M.approach(boost, 0, grounded ? 1.1f : 0.5f, dt);
        if (state == RISEN) risen(dt);
        else if (state == SWING) swing(dt);
        else if (state == VAULT) climb(dt);
        else if (state != RIDE) move(dt);
        slope = M.approach(slope, grounded && feet != null ? feet.slope(x) : 0, 20, dt);
        if (stride()) {
            int beat = (int) (phase / M.PI);
            phase += dt * M.TAU * cadence();
            if ((int) (phase / M.PI) != beat) events.stepped();
            if (phase > M.TAU * 64) phase -= M.TAU * 64;
        }
        if (!scout) animate(dt, time);
    }

    private void risen(float dt) {
        float u = M.clamp(t / riseTime, 0, 1), top = Math.max(homeY, fromY) + 430, px = x, py = y, peak = 0.60f;
        x = M.lerp(fromX, homeX, u);
        // 从底下直窜上去，到顶上一翻，再落回地上
        y = u < peak ? M.lerp(fromY, top, 1 - (1 - u / peak) * (1 - u / peak)) : M.lerp(top, homeY, (u - peak) * (u - peak) / ((1 - peak) * (1 - peak)));
        vx = (x - px) / dt;
        vy = (y - py) / dt;
        if (u >= 1) {
            vx = pace;
            vy = 0;
            y = homeY + 1;
            grounded = false;
            set(JUMP);
            events.returned();
        }
    }

    /** 半空里够得着一只环：抓住 */
    private boolean grab() {
        if (state == DIVE || state == WINDUP || state == DEAD || state == REEL || crouching) return false;
        for (Road.Loop q : road.loops) {
            if (!q.live || q.used || q == loop) continue;
            float over = y + HANDS - (q.y - q.len); // 手够着环，或者够着环上头那截绳子都算
            if (x < q.x - 200 || x > q.x + 80 || over < -210 || over > 340) continue;
            loop = q;
            if (!scout) q.used = true;
            swingFrom = M.clamp((float) Math.atan2(x - q.x, Math.max(40, q.y - y - HANDS)), -0.9f, 0.2f);
            swingTo = 0.82f;
            swingTime = M.clamp(q.len * (M.sin(swingTo) - M.sin(swingFrom)) / Math.max(300, pace), 0.24f, 0.60f);
            fromX = x;
            fromY = y;
            grounded = false;
            feet = null;
            coyote = buffer = 0;
            aloft = false;
            fresh();
            set(SWING);
            events.swung(q);
            return true;
        }
        return false;
    }

    /** 绳子眼下偏了多少（弧度） */
    float swingAngle() {
        float u = M.clamp(t / swingTime, 0, 1);
        return M.lerp(swingFrom, swingTo, M.lerp(u, M.smooth(0, 1, u), 0.5f));
    }

    private void swing(float dt) {
        float th = swingAngle(), px = x, py = y, k = M.smooth(0, 0.10f, t);
        x = M.lerp(fromX + pace * t, loop.x + loop.len * M.sin(th), k);
        y = M.lerp(fromY, loop.y - loop.len * M.cos(th) - HANDS, k);
        vx = (x - px) / dt;
        vy = (y - py) / dt;
        if (t >= swingTime) {
            letGo(900);
            set(TWIRL);
            events.flung();
        }
    }

    private void letGo(float up) {
        vx = pace * 1.1f;
        vy = up;
        grounded = false;
        feet = null;
        fresh();
        high = cut = true;
        mirror = false;
        set(JUMP);
    }

    private void climb(float dt) {
        float u = M.clamp(t / vaultTime, 0, 1), reach = M.smooth(0, 0.42f, u), over = M.smooth(0.36f, 1, u);
        x = M.lerp(fromX, lipX - 8, 1 - (1 - reach) * (1 - reach)) + 110 * over;
        y = M.lerp(fromY, lipY - 6, reach) + 34 * M.sin(M.PI * M.clamp((u - 0.42f) / 0.58f, 0, 1)) + 6 * over;
        if (u >= 1) {
            Road.Slab s = road.under(x, lipY + 80);
            y = s != null ? s.at(x) : lipY;
            feet = s;
            grounded = s != null;
            vx = pace;
            vy = 0;
            phase = 0;
            dipV = 260;
            fresh();
            set(rest());
            events.vaulted();
        }
    }

    private void move(float dt) {
        boolean roofed = grounded && road.ceiling(x, y) < y + TALL + 8;
        if (roofed && (state == RUN || state == SOFT || state == JUMP || state == LAND || state == TWIRL || state == FLIP)) { // 头顶压下来了，自己矮身滑过去
            set(SLIDE);
            events.slid();
        }
        float down = M.clamp(-slope, -0.5f, 0.7f);
        float go = pace * (1 + (down > 0 ? 0.42f : 0.22f) * down) + boost, ease = grounded ? 4 : 1.6f;
        if (aero == KITE && grounded && holding && !crouching && (state == RUN || state == SOFT) && road.ceiling(x, y) >= y + TALL + 60) { // 站在地上提着：风筝把人带起来
            takeoff(0);
            vy = 560;
        }
        if (aero != 0 && !grounded && (state == JUMP && t > 0.14f || state == TWIRL && t > 0.5f)) set(GLIDE);
        switch (state) {
            case SLIDE:
                go *= 1.12f + 0.5f * M.clamp(-slope * 1.6f, 0, 0.6f);
                ease = 6;
                if (slope < -0.10f) boost = Math.min(340, boost + 460 * dt);
                if (!roofed && t > SLIDE_MIN && !(crouching && t < SLIDE_MOST) && slope > -0.16f) set(rest());
                break;
            case GRIND:
                go *= 1.14f;
                ease = 3;
                break;
            case LAND:
                if (t > 0.10f) {
                    set(grounded ? feet != null && feet.kind == Road.RAIL ? GRIND : SLIDE : JUMP); // 砸到地上顺势就滑出去
                    if (state == SLIDE) events.slid();
                }
                break;
            case SOFT:
                if (t > 0.16f) set(rest());
                break;
            case WINDUP:
                vy = M.approach(vy, 60, 30, dt);
                if (t > 0.06f) {
                    set(DIVE);
                    vy = DIVE_V;
                }
                break;
            case FLIP:
                if (t > Hero.FLIP_TIME) set(JUMP);
                break;
            case TWIRL:
                if (t > 0.86f || vy < -260) set(JUMP);
                break;
            case JUMP:
                if (holding && t > 0.12f && vy < 30 && wind > 0.05f) set(GLIDE);
                break;
            case GLIDE:
                if (aero != 0) {
                    if (vy < 200) aloft = false;
                    break;
                }
                if (aloft && road.windy(x, y) != null) break;
                wind -= dt;
                if (vy < 200) aloft = false;
                if (!aloft && !holding || wind <= 0) set(JUMP);
                break;
            case REEL:
                go *= 0.78f;
                if (t > 0.34f) set(rest());
                break;
            case DEAD:
                go = grounded ? 0 : vx;
                ease = 3;
                break;
            default:
                break;
        }
        vx = M.approach(vx, go, ease, dt);
        // 跳得早松手，就跳得矮
        if (!cut && !holding && state == JUMP && vy > 480 && t > 0.06f) {
            vy *= 0.88f;
            cut = true;
        }
        float px = x, py = y;
        x += vx * dt;
        if (grounded) walkOn(px);
        else fly(px, py, dt);
        if (buffer > 0 && grounded && !locked()) {
            buffer = 0;
            jump();
        }
    }

    /** 脚踩着地：顺着地形走；坡顶突然往下拐、或者到了断口，就飞出去 */
    private void walkOn(float px) {
        if (feet == null) {
            takeoff(0);
            return;
        }
        if (feet.move != Road.STILL) x += feet.dx; // 台子带着人走
        float was = feet.slope(px) * vx;
        if (feet.kind == Road.CRUMB && feet.drop > 26) { // 脚下塌了
            takeoff(0);
            return;
        }
        if (x > feet.x1) {
            Road.Slab n = road.under(x, y + 46);
            if (n == null || n.at(x) < y - 40) {
                y = feet.at(feet.x1);
                takeoff(was);
                return;
            }
            feet = n;
            if (n.kind == Road.CRUMB && n.worn < 0 && !scout) n.worn = 0;
        }
        if (feet.kind == Road.BRIDGE && !scout) {
            feet.loadX = x;
            feet.loaded = true;
        }
        float g = feet.at(x), now = feet.slope(x) * vx;
        if (!crouching && state != REEL && state != DEAD && state != SLIDE && road.windy(x, g + 20) != null) { // 跑进风口，脚就离了地
            y = g + 4;
            takeoff(420);
            return;
        }
        if (feet.kind == Road.HILL && was > 170 && was - now > 5200 * (x - px) / vx) { // 冲上坡顶
            y = g + 2;
            takeoff(was);
            return;
        }
        y = g;
        vy = 0;
    }

    private void takeoff(float v) {
        grounded = false;
        feet = null;
        vy = M.clamp(v, -400, 1100);
        coyote = COYOTE;
        cut = true;
        high = v > 300;
        fresh();
        if (state != REEL && state != DEAD) set(v > 520 ? TWIRL : JUMP);
    }

    private void fly(float px, float py, float dt) {
        if (aero != 0 && state != WINDUP && state != DIVE && state != DEAD && state != REEL) flying(dt);
        else if (state != WINDUP) {
            float k = Math.abs(vy) < 150 && state != DIVE ? 0.62f : vy < 0 ? 1.12f : 1; // 顶点稍作滞空，落得比升得利落
            if (state == DIVE && vy > -600) set(JUMP); // 半路上被什么弹了起来，坠地就算断了
            if (state != DIVE) vy -= GRAVITY * k * dt;
            if (state == GLIDE && vy < -120) vy = M.approach(vy, -120, 14, dt);
            vy = Math.max(vy, -2400);
        }
        y += vy * dt;
        Road.Roof rock = road.roofAt(x, y);
        if (rock != null && y + LOW > rock.under - 2) { // 撞在石头的迎面上：高处的翻上去，低处的压下来
            if (y > rock.under + 34) {
                y = rock.top;
                vy = Math.max(vy, 0);
            } else {
                y = rock.under - LOW - 4;
                vy = Math.min(vy, -240);
            }
        }
        if (grab()) return;
        if (gusty(dt)) return;
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            if (s.x0 > x) break;
            if (s.x1 < x || s.drop > 40) continue;
            float g = s.at(x), before = s.at(Math.max(px, s.x0));
            if (y > g) continue;
            if (px >= s.x0 && py >= before - 8 && vy <= s.slope(x) * vx + 40 || s.solid() && g - y < 46) {
                land(s, g);
                return;
            }
            if (s.solid() && px > s.x0 + 70) { // 已经在这片山地上头了却陷了下去，托回地面
                land(s, g);
                return;
            }
            if (s.solid()) { // 一头撞在崖壁上：够得着崖沿就翻上去，够不着就贴着往下掉
                if (g - y < 215 && state != DEAD) vault(s);
                else {
                    x = s.x0 - 14;
                    vx = 0;
                }
                return;
            }
        }
    }

    /** 靠风鸢、鹤翼飞着：风鸢提着升、松手缓缓落；鹤翼落得轻，按着就平平地滑 */
    private void flying(float dt) {
        if (aero == KITE) vy = M.approach(vy, holding ? 600 : -250, holding ? (vy > 600 ? 2.4f : 5.5f) : 3.2f, dt);
        else {
            vy -= GRAVITY * (vy < 0 ? 0.55f : 0.72f) * dt;
            if (holding && vy < -110) vy = M.approach(vy, -110, 12, dt);
            vy = Math.max(vy, -760);
        }
        if (vy > 0 && y > aeroTop) vy = M.approach(vy, 0, 6 + (y - aeroTop) / 12, dt);
    }

    /** 在风口里：被一路托上去，按住就张开大氅乘得更猛 */
    private boolean gusty(float dt) {
        if (state == DIVE || state == WINDUP || state == DEAD || crouching) return false;
        Road.Gust g = road.windy(x, y);
        if (g == null) {
            if (vy < 200) aloft = false;
            return false;
        }
        if (!aloft) events.lifted();
        aloft = true;
        fresh();
        high = cut = true;
        vy = M.approach(vy, holding ? 1300 : 1080, 9, dt);
        if (state != GLIDE && (state != FLIP || t > Hero.FLIP_TIME * 0.8f) && state != REEL) set(GLIDE);
        return vy > 0;
    }

    private void vault(Road.Slab s) {
        lipX = s.x0;
        lipY = s.at(s.x0);
        fromX = Math.min(x, s.x0 - 20);
        fromY = y;
        vaultTime = 0.34f;
        guard = Math.max(guard, vaultTime + 0.1f);
        set(VAULT);
    }

    private void land(Road.Slab s, float g) {
        float hit = -vy;
        y = g;
        if (s.kind == Road.SPRING && state != DEAD) {
            if (!scout) s.pressV = -760;
            fling(state == DIVE ? 2150 : 1880, true);
            events.sprung(s);
            return;
        }
        if (!scout) {
            if (s.kind == Road.CRUMB && s.worn < 0) s.worn = 0;
            if (s.kind != Road.HILL) s.pressV = -M.clamp(hit * 0.12f, 20, 160);
        }
        grounded = true;
        feet = s;
        float fall = s.slope(x);
        if (hit > 300 && fall < -0.10f) boost = Math.min(340, boost + hit * 0.16f); // 落在下坡上，把下落的劲换成往前的劲
        vy = 0;
        aloft = false;
        fresh();
        phase = mirror ? M.PI : 0;
        if (state == DIVE) {
            set(LAND);
            boost = Math.max(boost, 150);
            events.slammed();
        } else if (state == DEAD) {
            t = Math.max(t, 0.01f);
        } else if (s.kind == Road.RAIL) {
            set(GRIND);
            events.railed();
        } else if (state != REEL) {
            set(SOFT);
            dipV = 620 * M.clamp(hit / 1100, 0.25f, 1.4f);
            events.landed(M.clamp(hit / 1300, 0.1f, 1));
        }
        mirror = false;
        high = false;
    }

    // ---------------------------------------------------------------- 身子占多大地方

    float tall() {
        return state == SLIDE || state == LAND ? M.lerp(TALL, LOW, M.smooth(0, 0.05f, state == LAND ? 1 : t)) : TALL;
    }

    boolean immune() {
        return guard > 0 || state == VAULT || state == RISEN || state == RIDE || state == DEAD;
    }

    // ---------------------------------------------------------------- 动作

    boolean stride() {
        return grounded && (state == RUN || state == SOFT);
    }

    private float cadence() {
        return CADENCE * M.clamp(vx / Hero.SPEED, 0.70f, 1.72f);
    }

    private void walk(float[] out) {
        float stretch = vx / Rig.S / cadence();
        Pose.run(phase, Math.min(92, stretch * Pose.DUTY), dip, slope, out);
    }

    private static void blend(float[] a, float[] b, float k, float[] out) {
        for (int i = 0; i < Pose.COUNT; i++) out[i] = M.lerp(a[i], b[i], k);
    }

    /** 抱着胳膊站定；压低身子侧滑；张开双臂迎风；单手前指；倒立着抓板 */
    static final float[] FOLDED = Pose.of(-4, -5, 14, 8, -1, 34, -6, 112, 26, -8, 118, 13, 6, 12, 4, -14, 7, 12, 4),
            SURF = Pose.of(10, 12, 26, 6, -30, 74, 40, 10, -64, 46, 12, 58, 16, 66, 2, -30, 16, 70, 8),
            OPEN = Pose.of(-8, -12, 10, 16, 2, 30, 66, 10, -40, 66, 10, 18, 8, 16, 20, -12, 8, 22, 26),
            CARVE = Pose.of(22, 16, -20, 0, -44, 40, 60, 16, 96, 40, 6, 76, 16, 88, 0, -14, 16, 96, 12),
            GRAB = Pose.of(30, 34, 12, -10, -26, 24, 6, 24, -96, 30, 8, 96, 14, 104, 10, 66, 14, 108, 14),
            HANG = Pose.of(6, -16, 10, -8, 0, 168, 8, 10, 150, 18, 22, 26, 6, 36, 34, -10, 6, 52, 56);

    private void animate(float dt, float time) {
        float omega = 16, spin = 14;
        boolean stride = stride();
        dipV += (-1500 * dip - 62 * dipV) * dt;
        dip = Math.max(0, dip + dipV * dt);
        switch (state) {
            case RUN:
            case SOFT:
                walk(aim);
                if (state == SOFT) {
                    float k = 1 - M.smooth(0, 0.16f, t);
                    aim[Pose.N_SA] += 14 * k;
                    aim[Pose.F_SA] += 14 * k;
                }
                break;
            case GRIND: {
                blend(SURF, CARVE, 0.5f + 0.5f * M.sin(time * 2.6f), aim);
                aim[Pose.PITCH] = -(float) Math.toDegrees(Math.atan(slope)) * 0.7f;
                aim[Pose.YAW] = 14;
                omega = 13;
                break;
            }
            case JUMP:
                if (high) {
                    blend(Pose.DESCEND, Pose.REACH, M.smooth(-600, -1300, vy), aim);
                    omega = 13;
                } else {
                    blend(Pose.LEAP_PUSH, Pose.LEAP, M.smooth(0.03f, 0.16f, t), aim);
                    float k = M.smooth(120, -560, vy);
                    for (int i = 0; i < Pose.COUNT; i++) aim[i] = M.lerp(aim[i], Pose.LEAP_FALL[i], k);
                    omega = t < 0.12f ? 30 : 15;
                }
                if (mirror) Pose.swapLegs(aim);
                break;
            case FLIP:
                Hero.FLIP_CLIP.sample(t, aim);
                omega = 30;
                spin = 70;
                break;
            case TWIRL: { // 蜷起来翻两圈，舒展开收住
                Hero.FLIP_CLIP.sample(Math.min(t, 0.40f), aim);
                float u = M.smooth(0, 0.74f, t);
                blend(aim, Pose.DESCEND, M.smooth(0.52f, 0.84f, t), aim);
                aim[Pose.PITCH] = 720 * u;
                aim[Pose.ROLL] = 0;
                omega = 24;
                spin = 90;
                break;
            }
            case GLIDE:
                if (aero == KITE) { // 两手攥着线吊在风筝底下，身子跟着升降前后摆
                    System.arraycopy(HANG, 0, aim, 0, Pose.COUNT);
                    aim[Pose.PITCH] = M.clamp(vy / 40, -8, 16) + 3 * M.sin(time * 2.2f);
                    aim[Pose.YAW] = 12;
                    omega = 12;
                    break;
                }
                System.arraycopy(Pose.GLIDE, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = 2 * M.sin(time * 1.4f);
                aim[Pose.YAW] = 8;
                omega = 11;
                break;
            case WINDUP:
                System.arraycopy(Pose.WINDUP, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = -8;
                omega = 34;
                break;
            case DIVE:
                Hero.DIVE_CLIP.sample(t, aim);
                aim[Pose.PITCH] = 6;
                omega = 36;
                spin = 26;
                break;
            case LAND:
                Hero.SLAM_CLIP.sample(t, aim);
                omega = 42;
                break;
            case SLIDE:
                Hero.SLIDE_CLIP.sample(t, aim);
                aim[Pose.F_SH] += 5 * M.sin(t * 60);
                aim[Pose.PY] += 1.2f * M.sin(t * 74);
                omega = t < 0.14f ? 54 : 30;
                break;
            case SWING:
                System.arraycopy(HANG, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = -(float) Math.toDegrees(swingAngle()) * 0.9f;
                aim[Pose.YAW] = 10;
                omega = 28;
                spin = 60;
                break;
            case VAULT:
                Hero.VAULT_CLIP.sample(M.clamp(t / vaultTime, 0, 1), aim);
                omega = 38;
                spin = 80;
                break;
            case RIDE: {
                System.arraycopy(stance, 0, aim, 0, Pose.COUNT);
                aim[Pose.PY] += 1.6f * M.sin(time * 5);
                aim[Pose.PITCH] = pitch;
                aim[Pose.ROLL] = roll;
                aim[Pose.YAW] = yaw;
                omega = stiff;
                spin = 60;
                break;
            }
            case REEL:
                System.arraycopy(Pose.FLINCH, 0, aim, 0, Pose.COUNT);
                omega = t < 0.08f ? 60 : 22;
                break;
            case RISEN: {
                float u = t / riseTime;
                if (u < 0.5f) blend(Pose.ULT_RISE, Pose.DESCEND, u * 2, aim);
                else {
                    Hero.FLIP_CLIP.sample((u - 0.5f) * 1.5f, aim);
                    spin = 60;
                }
                omega = 20;
                break;
            }
            case DEAD:
                blend(Pose.FLUNG, Pose.LYING, grounded ? M.smooth(0, 0.2f, t) : 0, aim);
                aim[Pose.PITCH] = grounded ? -88 : -46 - 60 * M.smooth(0, 0.6f, t);
                omega = 26;
                spin = 16;
                break;
            default:
                break;
        }
        boolean free = state != DEAD && state != REEL && state != VAULT && state != RIDE && state != SWING;
        if (art != Arms.NONE && free) {
            striking();
            omega = Math.max(omega, art == Arms.MELEE ? 58 : 48);
            spin = Math.max(spin, art == Arms.MELEE ? 80 : 60);
        } else if (flick < 0.26f && free && state != TWIRL && state != FLIP) throwing();
        pose.follow(aim, flick < 0.2f ? Math.max(omega, 42) : omega, spin, dt);
        lock = stride ? Math.min(1, lock + dt / 0.11f) : 0;
        pose.lockLegs(aim, lock * lock);
        rig.solve(pose.v, x, y);
        settle(dt);
        if (state == VAULT) plant();
        else if (state == SWING) hang();
    }

    /** 整个人挂到环上：手对着环 */
    private void hang() {
        float th = swingAngle(), k = M.smooth(0, 0.09f, t);
        float dx = (loop.x + loop.len * M.sin(th) - rig.x(Rig.HAND_N)) * k, dy = (loop.y - loop.len * M.cos(th) - rig.y(Rig.HAND_N)) * k;
        for (int i = 0; i < Rig.COUNT; i++) {
            rig.p[i * 3] += dx;
            rig.p[i * 3 + 1] += dy;
        }
    }

    /** 上身甩一下手，脚下照旧 */
    private void throwing() {
        float[] a = hand == 0 ? Pose.FLICK_WIND : Pose.SWEEP_WIND, b = hand == 0 ? Pose.FLICK : Pose.SWEEP, c = hand == 0 ? Pose.FLICK_END : Pose.SWEEP_END;
        if (flick < 0.045f) blend(a, b, M.smooth(0.01f, 0.045f, flick), other);
        else blend(b, c, M.smooth(0.07f, 0.2f, flick), other);
        overlay(M.smooth(0.26f, 0.15f, flick), hand == 0, hand == 1);
    }

    private float total() {
        return art == Arms.MELEE ? Hero.MELEE_TIME[combo] : Hero.CUT_TIME[combo];
    }

    /** 和 Decay 里一套招式的关键帧：上身按招式走，腿和重心照旧 */
    private void striking() {
        (art == Arms.MELEE ? Hero.MELEE_CLIP : Hero.CUT_CLIP)[combo].sample(artT, other);
        float total = total(), k = M.smooth(total, total - 0.10f, artT);
        overlay(k, true, true);
        aim[Pose.HEAD] = M.lerp(aim[Pose.HEAD], other[Pose.HEAD], k * 0.6f);
        aim[Pose.BEND] = M.lerp(aim[Pose.BEND], other[Pose.BEND], k * 0.6f);
        if (grounded && state != SLIDE && state != LAND) aim[Pose.LEAN] = M.lerp(aim[Pose.LEAN], other[Pose.LEAN], k * 0.6f);
        if (art == Arms.MELEE && combo == 3 && state != FLIP && state != TWIRL) aim[Pose.YAW] = other[Pose.YAW]; // 葬月：整个人转足一圈
    }

    private void overlay(float k, boolean near, boolean far) {
        aim[Pose.TWIST] = M.lerp(aim[Pose.TWIST], other[Pose.TWIST], k);
        for (int i = 0; i < 3; i++) {
            if (near) aim[Pose.N_SH + i] = M.lerp(aim[Pose.N_SH + i], other[Pose.N_SH + i], k);
            if (far) aim[Pose.F_SH + i] = M.lerp(aim[Pose.F_SH + i], other[Pose.F_SH + i], k);
        }
    }

    /** 着地时让最低的那只脚踩在地上 */
    private void settle(float dt) {
        float want = 0;
        if (grounded || state == RIDE && Math.abs(pitch) < 30 && Math.abs(roll) < 30) {
            float s = Rig.S;
            float low = Math.min(Math.min(rig.y(Rig.AN_N), rig.y(Rig.AN_F)) - 14 * s, Math.min(rig.y(Rig.TOE_N), rig.y(Rig.TOE_F)) - 7 * s);
            if (state == DEAD || state == REEL) for (int i = 0; i < Rig.COUNT; i++) low = Math.min(low, rig.y(i) - 8 * s);
            if (state == SLIDE || state == LAND) low = Math.min(low, Math.min(Math.min(rig.y(Rig.KN_F), rig.y(Rig.KN_N)) - 9 * s, rig.y(Rig.PELVIS) - 16 * s));
            want = (y - low) * (1 - lock);
        }
        shift = M.approach(shift, want, grounded ? 38 : state == RIDE ? 24 : 10, dt);
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3 + 1] += shift;
    }

    private void plant() {
        float u = t / vaultTime, k = M.smooth(0.30f, 0.42f, u) * M.smooth(0.62f, 0.52f, u);
        if (k <= 0) return;
        float dx = (lipX + 12 - rig.x(Rig.HAND_N)) * k, dy = (lipY + 5 - rig.y(Rig.HAND_N)) * k;
        for (int i = 0; i < Rig.COUNT; i++) {
            rig.p[i * 3] += dx;
            rig.p[i * 3 + 1] += dy;
        }
    }

    void shift(float dx) {
        x += dx;
        fromX += dx;
        lipX += dx;
        homeX += dx; // 荡环自己跟着路一起挪
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3] += dx;
    }
}
