package io.github.capsopasme.decay.game;

/**
 * 角色的动作状态机与运动。脚下基准点 (x, y)，y 向上。
 *
 * 打断规则：除大招「蚀日」和翻崖的前半程（身子还在崖下）外，任何动作随时可以被任何动作接管；
 * 锁住的那一小段里按下的招会记着，一解锁立刻放出来。
 *
 * 朝向：他永远以为自己朝 +x。转身时 {@link #flip} 把坐标左右镜像，同时让骨架从 180 度转回来，
 * 画面上就是一次真正的转身，动作、招式都不用分左右写两套。
 */
final class Hero {
    static final int IDLE = 0, RUN = 1, JUMP = 2, FLIP = 3, GLIDE = 4, WINDUP = 5, DIVE = 6, LAND = 7, SOFT = 8, DASH = 9,
            SLIDE = 10, WALL = 11, VAULT = 12;
    /** 从 CUT 起是出招状态 */
    static final int CUT = 13, HAT = 14, DEVOUR = 15, LOTUS = 16, ECLIPSE = 17;
    /** 敛起死气护身；守势耗尽，被震散了架 */
    static final int GUARD = 18, BROKEN = 19;
    static final String[] NAMES = {"", "疾走", "跃空", "翻云", "御风", "蓄势", "坠星", "镇地", "", "瞬步", "掠地",
            "攀壁", "翻崖", "", "笠刃", "鬼面噬", "墨莲葬", "蚀日", "", "破势"};
    static final String[] CUT_NAMES = {"掷影·一线", "掷影·千本", "掷影·悬刃"};
    static final float[] CUT_TIME = {0.32f, 0.34f, 0.72f}, CUT_HIT = {0.045f, 0.055f, 0.01f};
    /** 第三段：几时一齐发出去、几时收指引爆 */
    static final float LOOSE_AT = 0.27f, CLOSE_AT = 0.52f;
    /** 出刃之后再过这么久，下一刀就能接上 */
    private static final float CHAIN = 0.07f;
    private static final float[] CAST_TIME = {0.36f, 0.46f, 0.62f}, CAST_AT = {0.07f, 0.11f, 0.12f};
    static final float ULT_TIME = 5.5f;

    /** 跃空又低又远，翻云直冲高处：一步约 130，再翻约 +370 */
    static final float SPEED = 720, WALK = 190, GRAVITY = 2250, JUMP_V = 735, FLIP_V = 1240, DIVE_V = -2150, FLIP_TIME = 0.66f;
    /** 每秒几个步态周期（一个周期两步） */
    private static final float CADENCE = 2.05f;

    /** 守势：按住就慢慢耗，挡一下按来招的轻重扣；松开歇一会儿才往回长。耗尽就破势，要长满了才能再挡 */
    static final float WARD = 100, WARD_DRAIN = 13, WARD_BACK = 27, WARD_REST = 0.65f, BROKEN_TIME = 0.95f;
    /** 按下之后这么短的时间里正好挡住，就是借势 */
    static final float NICK = 0.17f;
    float ward = WARD;
    boolean shattered, guarding;
    /** 按住了多久；上一次松开到现在多久（连按不算数）；多久没动用守势了 */
    float pressAge = 9, sinceGuard = 9, wardIdle = 9;
    private boolean fresh;

    /** 动作编号，和 {@link Game} 里的一致 */
    private static final int A_JUMP = 0, A_DOWN = 1, A_DASH = 2, A_ATTACK = 5, A_CAST = 6;

    interface Events {
        /** 死气敛起来的那一刻 */
        void warded();

        void jumped();

        void flipped();

        void landed(float power);

        void slammed();

        void dashed();

        void dived();

        /** 脚尖点地 */
        void stepped();

        /** 手抠住了崖壁 */
        void clung(float wallX);

        /** 攀着崖沿翻上去：起手和站稳各报一次 */
        void vaulted(float lipX, float lipY, boolean done);

        /** 普攻出手的那一刻，combo 0..2 */
        void struck(int combo);

        /** 第三段的两个后续：0 众刃齐发 1 收指引爆 */
        void followed(int beat);

        /** 小招脱手：0 笠刃 1 鬼面 2 墨莲 */
        void released(int skill);

        void eclipsed();

        /** 要转身了：整个世界左右镜像 */
        void about();

        /** 蹬着崖壁反身跃出去 */
        void kicked(float wallX);
    }

    float x, y, vx, vy;
    int state = IDLE;
    float t, phase, coyote, buffer, dashCd;
    int combo;
    private boolean queued, fired;
    private int beat;
    private float comboKeep, ultY;
    boolean grounded = true, holding, airDashed, flipUsed;
    /** 腾空后是从高处下来的（翻过，或者掉得很快） */
    boolean high;
    private boolean kicked, mirror;
    private float shift, lock, dip, dipV;

    /** 想往前走多快：0 站住，1 疾走；由 Game 每步给出 */
    float want;
    /** 转身还差多少度；刚蹬过墙的一小会儿不许转回去 */
    private float about, stubborn;
    /** 脚下那块地、它的坡度 */
    World.Mass feet;
    float slope;

    private World.Mass wall;
    private float lipX, lipY, fromX, fromY, vaultTime;
    private int pend = -1;
    private float pendAge;

    final Pose pose = new Pose();
    final Rig rig = new Rig();
    private final float[] aim = new float[Pose.COUNT], legs = new float[Pose.COUNT];

    private final World world;
    private final Events events;

    Hero(World world, Events events) {
        this.world = world;
        this.events = events;
        pose.snap(Pose.IDLE);
        rig.solve(pose.v, x, y);
    }

    void set(int s) {
        state = s;
        t = 0;
        pose.unwind();
    }

    /** 一个动作演完，回到该回的姿态 */
    private int rest() {
        return !grounded ? JUMP : want > 0.1f ? RUN : IDLE;
    }

    /** 想走的速度 */
    private float cruise() {
        if (want <= 0.1f) return 0;
        return want < 0.6f ? WALK : SPEED * (1 - 0.3f * M.clamp(slope, -0.35f, 0.8f));
    }

    /** 此刻转得了身 */
    boolean turnable() {
        if (locked() || stubborn > 0 || state == DIVE || state == WINDUP || state == LAND && t < 0.16f) return false;
        if (state == WALL || state == DASH) return t > 0.12f;
        if (state == GUARD) return true;
        return !acting() || fired && t > 0.2f;
    }

    /** 世界已经镜像过去了：坐标跟着翻，骨架顺势从 180 度转回来 */
    void flip() {
        x = -x;
        vx = -vx;
        lipX = -lipX;
        fromX = -fromX;
        if (state == WALL) {
            wall = null;
            set(JUMP);
            vx = 160;
        }
        if (state == JUMP) mirror = !mirror;
        phase += M.PI;
        slope = -slope;
        pose.reflect();
        about = 180 - about;
        solve();
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3 + 1] += shift;
    }

    /** 解算骨架；转身的角度叠在动作自己的转向上 */
    private void solve() {
        rig.turn = about;
        rig.oblX = Rig.OBL_X * (1 - M.clamp(about, 0, 180) / 90);
        rig.solve(pose.v, x, y);
    }

    // ---------------------------------------------------------------- 操作

    boolean acting() {
        return state >= CUT;
    }

    /** 此刻不能被打断 */
    boolean locked() {
        return state == ECLIPSE || state == VAULT && t < vaultTime * 0.55f || state == BROKEN && t < BROKEN_TIME * 0.8f;
    }

    /** 锁着的时候先记下，解锁再放 */
    private boolean postpone(int action) {
        if (!locked()) return false;
        pend = action;
        pendAge = 0.4f;
        return true;
    }

    private void begin(int s) {
        set(s);
        fired = false;
        queued = false;
        beat = 0;
    }

    void attack() {
        if (postpone(A_ATTACK)) return;
        if (state == CUT) {
            queued = true;
            return;
        }
        combo = comboKeep > 0 ? (combo + 1) % 3 : 0;
        begin(CUT);
    }

    boolean cast(int skill) {
        if (postpone(A_CAST + skill)) return true;
        if (state == HAT + skill) return false;
        begin(HAT + skill);
        return true;
    }

    /** 按下、松开格挡键 */
    void guard(boolean on) {
        if (on == guarding) return;
        guarding = on;
        if (on) {
            fresh = sinceGuard > 0.30f; // 一通乱按碰不出借势
            pressAge = 0;
            raise();
        } else {
            sinceGuard = 0;
        }
    }

    /** 随时可以收招架起来；锁着的、守势见底的不行 */
    private void raise() {
        if (locked() || shattered || state == GUARD || state == VAULT || state == WALL) return;
        set(GUARD);
        events.warded();
    }

    /** 这一下来得正好 */
    boolean nick() {
        return state == GUARD && fresh && pressAge < NICK;
    }

    /** 守势被打空：震退、散架 */
    void shatter(float push) {
        ward = 0;
        shattered = true;
        set(BROKEN);
        vx = push;
        if (!grounded) vy = 240;
    }

    boolean eclipse() {
        if (locked()) return false;
        begin(ECLIPSE);
        ultY = y + (grounded ? 128 : 30);
        World.Mass cliff = world.lip(x, y);
        if (cliff != null) ultY = Math.max(ultY, world.brow(cliff) + 96); // 在崖壁跟前就先升到崖沿之上，黑轮才不会被挡住
        ultY = Math.max(y, Math.min(ultY, world.ceiling(x, y + 60) - 190));
        grounded = false;
        vy = 0;
        high = true;
        events.eclipsed();
        return true;
    }

    void jump() {
        if (postpone(A_JUMP)) return;
        if (state == WALL) {
            if (world.brow(wall) - y < World.REACH && world.open(wall)) vault(wall);
            else kick();
        } else if (grounded || coyote > 0) {
            grounded = false;
            coyote = 0;
            airborne();
            vy = JUMP_V;
            // 正在后蹬的那条腿伸直，另一条提膝
            float u = phase / M.TAU - (float) Math.floor(phase / M.TAU);
            mirror = u < 0.5f;
            set(JUMP);
            events.jumped();
        } else {
            boolean pit = world.groundBelow(x, y) < y - 260;
            World.Mass lip = want > 0 || pit ? world.lip(x, y) : null;
            if (lip != null && (world.brow(lip) - y < 60 || vy > 60 && !flipUsed && world.brow(lip) - y < 330)) lip = null; // 翻一下就上得去，不必攀
            if (lip != null) {
                vault(lip);
            } else if (!flipUsed || pit && !kicked && world.edgeBehind(x, y)) {
                if (flipUsed) kicked = true; // 翻过了还贴着崖边：蹬一脚崖壁再翻一次
                flipUsed = true;
                high = true;
                mirror = false;
                vy = FLIP_V;
                set(FLIP);
                events.flipped();
            } else {
                buffer = 0.14f;
            }
        }
    }

    void down() {
        if (postpone(A_DOWN)) return;
        if (grounded && want <= 0.1f && feet != null && !feet.solid() && feet.kind != World.WATER && vx < 200) { // 站在悬台上：穿下去
            grounded = false;
            y -= 12;
            vy = -120;
            airborne();
            set(JUMP);
        } else if (grounded) {
            if (state != SLIDE) set(SLIDE);
        } else if (state != DIVE && state != WINDUP && state != WALL) {
            set(WINDUP);
            high = true;
            events.dived();
        }
    }

    void dash() {
        if (postpone(A_DASH)) return;
        if (dashCd > 0 || state == WALL || !grounded && airDashed) return;
        if (!grounded) airDashed = true;
        dashCd = 0.45f;
        set(DASH);
        events.dashed();
    }

    /** 打中了东西：空中的翻云和瞬步都回来，可以一直连下去 */
    void refresh() {
        if (grounded) return;
        flipUsed = false;
        airDashed = false;
    }

    /** 离地那一刻，重新给足空中动作 */
    private void airborne() {
        flipUsed = false;
        airDashed = false;
        kicked = false;
        high = false;
    }

    /** 崖太高够不着顶：在壁上一蹬，反身跃出去。两壁之间可以这样一直之字往上 */
    private void kick() {
        float at = world.near(wall);
        events.kicked(at);
        events.about(); // 这里头会调 flip()，wall 从此清空
        airborne();
        vy = 930;
        vx = 540;
        stubborn = 0.24f;
        high = true;
    }

    private void vault(World.Mass p) {
        lipX = world.near(p);
        lipY = world.brow(p);
        fromX = x;
        fromY = y;
        vaultTime = M.clamp(0.40f + M.hypot(lipX - x, lipY - y) / 1700, 0.42f, 0.66f);
        wall = null;
        grounded = false;
        mirror = false;
        vy = 0;
        set(VAULT);
        events.vaulted(lipX, lipY, false);
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, float time) {
        t += dt;
        dashCd -= dt;
        buffer -= dt;
        comboKeep -= dt;
        coyote -= dt;
        stubborn -= dt;
        about = M.approach(about, 0, 15, dt);
        pressAge += dt;
        sinceGuard += dt;
        wardIdle += dt;
        if (state == GUARD) {
            wardIdle = 0;
            ward -= WARD_DRAIN * dt;
            if (!guarding) set(rest());
            else if (ward <= 0) shatter(-120);
        } else if (wardIdle > (shattered ? WARD_REST * 0.5f : WARD_REST)) {
            ward = Math.min(WARD, ward + WARD_BACK * dt);
            if (ward >= WARD) shattered = false;
        }
        if (guarding && state != GUARD && (!acting() || fired && t > 0.26f) && state != DASH && state != DIVE && state != WINDUP && state != LAND) raise();
        if (state == RUN && want <= 0.1f || state == IDLE && want > 0.1f) set(rest());
        if (pend >= 0) {
            pendAge -= dt;
            if (pendAge < 0) pend = -1;
            else if (!locked()) release();
        }
        float go = cruise(), targetVx = grounded ? go : want > 0.1f ? SPEED * Math.min(1, want * 1.3f) : 0;
        switch (state) {
            case DASH:
                targetVx = 1900;
                vy = 0;
                if (t > 0.22f) set(rest());
                break;
            case SLIDE: // 下坡时不停，越滑越快
                targetVx = SPEED * (1.2f + M.clamp(-slope * 1.5f, 0, 0.8f));
                if (t > 0.55f && slope > -0.13f) set(rest());
                break;
            case LAND:
                targetVx = go * 0.30f;
                if (t > 0.42f) set(rest());
                break;
            case SOFT:
                if (t > 0.16f) set(rest());
                break;
            case WINDUP:
                targetVx *= 0.3f;
                vy = M.approach(vy, 90, 26, dt);
                if (t > 0.13f) {
                    set(DIVE);
                    vy = DIVE_V;
                }
                break;
            case DIVE:
                targetVx *= 1.15f;
                break;
            case FLIP:
                if (t > FLIP_TIME) set(JUMP);
                break;
            case JUMP:
                if (holding && t > 0.2f && (vy < -40 || world.windy(x, y))) set(GLIDE);
                if (vy < -900) high = true;
                break;
            case GLIDE:
                if (!holding) set(JUMP);
                break;
            case CUT:
                targetVx *= combo == 2 ? 0.55f : 0.92f;
                if (!fired && t >= CUT_HIT[combo]) {
                    fired = true;
                    events.struck(combo);
                }
                if (combo == 2 && (beat == 0 && t >= LOOSE_AT || beat == 1 && t >= CLOSE_AT)) events.followed(beat++);
                if (queued && combo < 2 && t > CUT_HIT[combo] + CHAIN) {
                    combo++;
                    begin(CUT);
                } else if (t > CUT_TIME[combo]) {
                    boolean again = queued;
                    comboKeep = 0.42f;
                    set(rest());
                    if (again) attack();
                }
                break;
            case HAT:
            case DEVOUR:
            case LOTUS: {
                int k = state - HAT;
                targetVx *= state == LOTUS ? 0.12f : 0.7f;
                if (!fired && t >= CAST_AT[k]) {
                    fired = true;
                    events.released(k);
                }
                if (t > CAST_TIME[k]) set(rest());
                break;
            }
            case GUARD:
                targetVx = grounded ? 0 : targetVx * 0.5f;
                break;
            case BROKEN:
                targetVx = 0;
                if (t > BROKEN_TIME) set(rest());
                break;
            case ECLIPSE:
                targetVx = 0;
                y = M.approach(y, ultY + 5 * M.sin(t * 1.9f), 4.2f, dt);
                vy = 0;
                if (t > ULT_TIME) {
                    set(JUMP);
                    vy = 560; // 收招时轻轻一提，脚下是空的也来得及再翻一次
                    airborne();
                    high = true;
                }
                break;
            default:
                break;
        }
        if (state == VAULT) {
            climb(dt);
        } else if (state == WALL) {
            cling(dt);
        } else {
            boolean snappy = state == DASH || state == DIVE || state == ECLIPSE;
            float ease = grounded ? vx < 0 ? 11 : targetVx < 60 ? 9 : 7 : targetVx < 60 ? 2.4f : vx < 0 ? 8 : 6; // 空中松手只是慢慢收住
            vx = M.approach(vx, targetVx, snappy ? 40 : vx > SPEED * 1.3f && state != SLIDE ? 12 : ease, dt);
            float px = x, py = y;
            x += vx * dt;
            fall(dt);
            collide(px, py);
        }
        x = world.inside(x);
        feet = grounded ? world.under(x, y + 8) : null;
        slope = M.approach(slope, grounded ? world.slope(x, y) : 0, 18, dt);
        if (stride()) {
            int beat = (int) (phase / M.PI);
            phase += dt * M.TAU * cadence();
            if ((int) (phase / M.PI) != beat) events.stepped();
            if (phase > M.TAU * 64) phase -= M.TAU * 64;
        }
        animate(dt, time);
    }

    private void release() {
        int a = pend;
        pend = -1;
        if (a == A_JUMP) jump();
        else if (a == A_DOWN) down();
        else if (a == A_DASH) dash();
        else if (a == A_ATTACK) attack();
        else cast(a - A_CAST);
    }

    private void fall(float dt) {
        if (grounded || state == DASH || state == WINDUP || state == ECLIPSE) return;
        // 顶点稍作滞空；空中出招时身形一顿
        float hang = state == CUT ? (vy < 0 ? 0.22f : 0.8f) : Math.abs(vy) < 170 ? 0.58f : 1;
        if (state == CUT && vy < -220) vy = M.approach(vy, -220, 16, dt);
        if (state >= HAT && state <= LOTUS) { // 空中施术时身形悬住
            hang = 0.3f;
            if (vy < -90) vy = M.approach(vy, -90, 18, dt);
        }
        boolean lifted = state == GLIDE && world.windy(x, y);
        if (state != DIVE && !lifted) vy -= GRAVITY * dt * hang;
        if (state == GLIDE) {
            if (lifted) vy = M.approach(vy, 620, 5, dt); // 风口里被托上去
            else if (vy < -135) vy = M.approach(vy, -135, 12, dt);
        }
        y += vy * dt;
    }

    /** 贴着崖壁慢慢往下滑，等玩家按跳；松开方向就滑得快些 */
    private void cling(float dt) {
        vx = 0;
        x = M.approach(x, world.near(wall) - 30, 26, dt);
        vy = M.approach(vy, t < 0.1f ? -60 : want > 0.1f ? -170 : -430, 12, dt);
        float py = y;
        y += vy * dt;
        float g = world.groundBelow(x, py + 1);
        if (y <= g) land(g);
        else if (world.wallAt(x, x + 60, y + 60, 40) != wall) set(JUMP); // 壁到头了
    }

    /** 翻崖：先沿崖面窜到崖沿，手一撑、整个人倒翻过去，落地接着跑 */
    private void climb(float dt) {
        float u = M.clamp(t / vaultTime, 0, 1), px = x, py = y;
        float reach = M.smooth(0, 0.42f, u), over = M.smooth(0.40f, 1, u);
        x = M.lerp(fromX, lipX - 8, 1 - (1 - reach) * (1 - reach)) + 92 * over;
        y = M.lerp(fromY, lipY - 6, reach) + 34 * M.sin(M.PI * M.clamp((u - 0.42f) / 0.58f, 0, 1)) + 6 * over;
        vx = (x - px) / dt;
        vy = (y - py) / dt;
        if (u >= 1) {
            y = world.groundBelow(x, lipY + 60);
            vy = 0;
            vx = SPEED * 0.9f * Math.min(1, want + 0.3f);
            grounded = true;
            phase = 0;
            dipV = 260;
            set(rest());
            events.vaulted(lipX, lipY, true);
        }
    }

    /** 0 踱步，1 疾走 */
    private float gait() {
        return M.smooth(250, 420, vx);
    }

    private float cadence() {
        return M.lerp(0.95f * M.clamp(vx / WALK, 0.55f, 1.5f), CADENCE * M.clamp(vx / SPEED, 0.62f, 1.12f), gait());
    }

    /** 脚下是否还在跑（出招时上身动、两腿不停） */
    boolean stride() {
        return grounded && vx > 45 && (state == RUN || state == SOFT && want > 0.1f || want > 0.1f && (state == CUT || state == HAT || state == DEVOUR));
    }

    /** 从脚底到斗笠尖 */
    static final float TALL = 136;

    /** 膝或胸口埋进了石头，而且不是一步就能上去的高低 */
    private boolean lodged(float ax, float ay) {
        World.Mass m = world.solid(ax, ay + 26);
        if (m == null) m = world.solid(ax, ay + 104);
        return m != null && m.topAt(ax * world.side) - ay >= 80;
    }

    private void collide(float px, float py) {
        float run = Math.abs(x - px);
        if (vx < 0 && world.wallBehind(px, x - 12, y, 110) != null) {
            x = px;
            vx = 0;
        }
        World.Mass hit = world.wallAt(px, x + 12, y, 110);
        if (hit != null) block(hit, px);
        else if (!grounded && state != ECLIPSE && lodged(x, y) && !lodged(px, py)) { // 浮岛的肚子是斜的，从旁边蹭上去：挡在外头
            x = px;
            vx = 0;
            if (lodged(x, y)) {
                y = py;
                vy = Math.min(vy, 0);
            }
        }
        if (grounded) {
            float g = world.groundBelow(x, y + 8 + run * 1.1f);
            if (g < y - 8 - run * 1.1f) { // 跑出崖边
                grounded = false;
                coyote = 0.12f;
                vy = 0;
                airborne();
                if (state != DASH && !acting()) set(JUMP);
            } else {
                y = g;
            }
        } else if (state != ECLIPSE) {
            if (vy <= 0 || state == DASH) {
                float g = world.groundBelow(x, Math.max(py, y) + 1 + run * 0.9f);
                if (y <= g) {
                    land(g);
                    return;
                }
            } else {
                float top = world.ceiling(x, py + 60);
                if (y + TALL > top) { // 撞了头
                    y = Math.max(py, top - TALL);
                    vy = 0;
                }
            }
            World.Mass in = world.solid(x, y + 3);
            if (in != null) { // 迎着陡坡跳：坡比人升得快
                float g = in.topAt(x * world.side);
                if (g - y < 80) land(g);
            }
        }
    }

    /** 撞上石壁：矮的一步跨上，再高些借力一点而上，更高的就抠住 */
    private void block(World.Mass hit, float px) {
        float rise = world.brow(hit) - y;
        if (rise < 34 && grounded) {
            y += rise;
            dipV = 160;
        } else if (rise < 70) {
            if (!grounded && vy >= 300) return;
            grounded = false;
            vy = (float) Math.sqrt(2 * GRAVITY * (rise + 26));
            if (!acting()) set(JUMP);
            flipUsed = false;
        } else {
            x = Math.min(px, world.near(hit) - 13);
            vx = 0;
            boolean face = world.wallAt(x, x + 60, y + 60, 40) == hit;
            if (!grounded && !acting() && state != WINDUP && vy < 130 && face) {
                wall = hit;
                vy = Math.max(vy, -260);
                set(WALL);
                events.clung(world.near(hit));
            }
        }
    }

    private void land(float g) {
        float impact = -vy;
        y = g;
        vy = 0;
        grounded = true;
        airDashed = false;
        // 先着地的是前面那条腿，步子从它接上
        phase = mirror ? M.PI : 0;
        if (state == DIVE) {
            set(LAND);
            events.slammed();
        } else if (state != DASH && !acting()) {
            set(SOFT);
            wall = null;
            dipV = 700 * M.clamp(impact / 1100, 0.3f, 1.5f); // 屈膝卸力
            events.landed(M.clamp(impact / 1200, 0.2f, 1));
        }
        mirror = false;
        high = false;
        if (buffer > 0) {
            buffer = 0;
            jump();
        }
    }

    // ---------------------------------------------------------------- 动作

    /** 收：双臂抱拢、两腿并紧，整个人裹成一支梭子疾旋一圈；放：转到头戛然而止，负手立在半空 */
    static final Clip FLIP_CLIP = new Clip(
            0f, Pose.turn(Pose.of(10, -4, 10, -4, 2, -36, 10, 30, -40, 10, 32, 24, 5, 34, 50, -14, 5, 8, 60), 0, -8, 0),
            0.09f, Pose.turn(Pose.of(4, 6, 6, 6, 4, 12, 10, 96, 4, 10, 100, 22, 4, 40, 54, 6, 4, 24, 58), 0, 20, 8),
            0.26f, Pose.turn(Pose.of(2, 14, 0, 12, 4, 34, 10, 122, 28, 10, 124, 30, 3, 50, 54, 22, 3, 44, 56), 0, 196, 26),
            0.42f, Pose.turn(Pose.of(2, 4, 8, 12, 4, 0, 12, 78, -8, 12, 80, 32, 5, 62, 48, 4, 5, 26, 56), 0, 350, 8),
            0.50f, Pose.turn(Pose.DESCEND, 0, 360, 0),
            FLIP_TIME, Pose.turn(Pose.DESCEND, 0, 360, 0));

    /** 时刻是占全程的比例 */
    static final Clip VAULT_CLIP = new Clip(
            0f, Pose.turn(Pose.CLING, 0, 0, 0),
            0.26f, Pose.turn(Pose.of(6, -6, 8, 10, 2, 172, 10, 4, -44, 8, 54, 26, 5, 44, 46, 2, 5, 22, 56), 0, 26, 0),
            // 单手撑住崖沿，身子收拢着翻过去
            0.48f, Pose.turn(Pose.of(0, 6, 0, 10, 0, 180, 8, 0, -30, 10, 76, 30, 4, 48, 54, 16, 4, 34, 58), 0, 180, 14),
            0.72f, Pose.turn(Pose.of(8, 6, 6, -2, 0, 60, 14, 36, -40, 9, 60, 58, 5, 66, 30, 16, 5, 56, 48), 0, 316, 6),
            1f, Pose.turn(Pose.of(38, 8, 6, -34, -14, -80, 10, 8, -94, 12, 10, 34, 5, 32, 0, -36, 5, 50, 48), 0, 360, 0));

    private static final Clip DIVE_CLIP = new Clip(0f, Pose.WINDUP, 0.06f, Pose.DIVE);
    private static final Clip SLAM_CLIP = new Clip(0f, Pose.SLAM, 0.10f, Pose.SLAM, 0.42f, Pose.SLAM_HOLD);
    private static final Clip DASH_CLIP = new Clip(0f, Pose.DASH_IN, 0.04f, Pose.DASH, 0.24f, Pose.DASH);
    static final Clip[] CUT_CLIP = {
            new Clip(0f, Pose.FLICK_WIND, 0.03f, Pose.FLICK_WIND, 0.07f, Pose.FLICK, 0.18f, Pose.FLICK, 0.32f, Pose.FLICK_END),
            new Clip(0f, Pose.SWEEP_WIND, 0.03f, Pose.SWEEP_WIND, 0.08f, Pose.SWEEP, 0.20f, Pose.SWEEP, 0.34f, Pose.SWEEP_END),
            new Clip(0f, Pose.SEAL, 0.24f, Pose.SEAL, 0.29f, Pose.POINT, 0.44f, Pose.POINT, 0.52f, Pose.CLOSE, 0.72f, Pose.CLOSE)};
    static final Clip[] CAST_CLIP = {
            new Clip(0f, Pose.HAT_WIND, 0.05f, Pose.HAT_WIND, 0.10f, Pose.HAT_THROW, 0.24f, Pose.HAT_THROW, 0.36f, Pose.HAT_END),
            new Clip(0f, Pose.CALL_WIND, 0.08f, Pose.CALL_WIND, 0.14f, Pose.CALL, 0.46f, Pose.CALL_END),
            new Clip(0f, Pose.LOTUS_GATHER, 0.10f, Pose.LOTUS_GATHER, 0.16f, Pose.LOTUS_BURST, 0.46f, Pose.LOTUS_BURST,
                    0.62f, Pose.LOTUS_END)};
    static final Clip ULT_CLIP = new Clip(0f, Pose.ULT_RISE, 0.24f, Pose.RITE_OPEN, 0.50f, Pose.RITE_A, 0.60f, Pose.RITE_A,
            0.88f, Pose.RITE_B, 0.99f, Pose.RITE_B, 1.12f, Pose.RITE_TURN, 1.22f, Pose.RITE_SWAP, 1.40f, Pose.RITE_C, 1.52f, Pose.RITE_C,
            1.62f, Pose.ULT_REACH, 1.72f, Pose.ULT_HALT, 2.34f, Pose.ULT_HALT, 2.74f, Pose.ULT_STILL, 2.86f, Pose.ULT_STILL,
            3.00f, Pose.ULT_AIM, 3.09f, Pose.ULT_CUT, 3.40f, Pose.ULT_CUT, 3.90f, Pose.ULT_HOLD, 4.10f, Pose.ULT_HOLD,
            4.46f, Pose.ULT_SHUT, 4.68f, Pose.ULT_SHUT, 5.05f, Pose.ULT_REST, 5.5f, Pose.ULT_REST);

    /** 斗笠飞回来时抬手接住；由 Game 置位 */
    float catching;

    /** 上一次挡住到现在多久：手臂被震得一沉 */
    float wardIdleHit = 9;

    private void animate(float dt, float time) {
        float omega = 16, spin = 14;
        wardIdleHit += dt;
        float[] target = aim;
        java.util.Arrays.fill(aim, 0);
        boolean stride = stride();
        dipV += (-1500 * dip - 62 * dipV) * dt;
        dip = Math.max(0, dip + dipV * dt);
        switch (state) {
            case IDLE:
                if (vx > 150 || vx < -150) { // 急停：身子往后一沉，滑出一小段
                    System.arraycopy(vx > 0 ? Pose.STOP : Pose.SKID, 0, aim, 0, Pose.COUNT);
                    omega = 18;
                    break;
                }
                System.arraycopy(Pose.IDLE, 0, aim, 0, Pose.COUNT);
                float b = M.sin(time * 1.9f);
                aim[Pose.PY] += 0.8f * b;
                aim[Pose.HEAD] += 1.5f * M.sin(time * 0.6f);
                aim[Pose.PY] -= dip * 0.6f;
                omega = 8;
                break;
            case RUN:
            case SOFT:
                if (!stride) {
                    System.arraycopy(vx < -60 ? Pose.SKID : Pose.IDLE, 0, aim, 0, Pose.COUNT);
                    aim[Pose.PY] -= dip * 0.8f;
                    omega = vx < -60 ? 24 : 12;
                    break;
                }
                walk(aim);
                if (state == SOFT) { // 落地瞬间两袖还扬着
                    float k = 1 - M.smooth(0, 0.16f, t);
                    aim[Pose.N_SA] += 14 * k;
                    aim[Pose.F_SA] += 14 * k;
                }
                if (catching > 0) {
                    aim[Pose.N_SH] = Pose.CATCH[Pose.N_SH];
                    aim[Pose.N_SA] = Pose.CATCH[Pose.N_SA];
                    aim[Pose.N_EL] = Pose.CATCH[Pose.N_EL];
                }
                break;
            case JUMP:
                if (high) {
                    blend(Pose.DESCEND, Pose.REACH, M.smooth(-700, -1350, vy), aim);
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
                FLIP_CLIP.sample(t, aim);
                omega = 30;
                spin = 70;
                break;
            case GLIDE:
                target = Pose.GLIDE;
                System.arraycopy(target, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = 2 * M.sin(time * 1.4f);
                aim[Pose.YAW] = 8;
                target = aim;
                omega = 9;
                break;
            case WINDUP:
                System.arraycopy(Pose.WINDUP, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = -8;
                omega = 30;
                break;
            case DIVE:
                DIVE_CLIP.sample(t, aim);
                aim[Pose.PITCH] = 6;
                omega = 36;
                spin = 26;
                break;
            case LAND:
                SLAM_CLIP.sample(t, aim);
                omega = t < 0.2f ? 42 : 14;
                break;
            case DASH:
                DASH_CLIP.sample(t, aim);
                omega = 42;
                break;
            case SLIDE:
                target = Pose.SLIDE;
                omega = 22;
                break;
            case WALL:
                System.arraycopy(Pose.CLING, 0, aim, 0, Pose.COUNT);
                omega = 26;
                break;
            case VAULT:
                VAULT_CLIP.sample(M.clamp(t / vaultTime, 0, 1), aim);
                omega = 34;
                spin = 70;
                break;
            case CUT:
                CUT_CLIP[combo].sample(t, aim);
                omega = 48;
                spin = 60;
                break;
            case HAT:
            case DEVOUR:
            case LOTUS:
                CAST_CLIP[state - HAT].sample(t, aim);
                omega = 40;
                break;
            case GUARD: {
                System.arraycopy(Pose.WARD, 0, aim, 0, Pose.COUNT);
                float jolt = M.smooth(0.16f, 0, wardIdleHit);
                aim[Pose.LEAN] -= 9 * jolt;
                aim[Pose.N_EL] += 34 * jolt;
                aim[Pose.PY] -= 5 * jolt;
                omega = 42;
                break;
            }
            case BROKEN:
                blend(Pose.SHATTER, Pose.KNEEL, M.smooth(0.10f, 0.34f, t), aim);
                omega = 26;
                break;
            case ECLIPSE:
                ULT_CLIP.sample(t, aim);
                omega = t > 2.98f && t < 3.2f ? 60 : t < 0.2f ? 12 : 26; // 除了拂袖那一下，都走得很柔
                aim[Pose.PY] += 1.2f * M.sin(time * 1.6f);
                break;
            default:
                break;
        }
        if (stride && state >= CUT && state < GUARD) { // 边跑边出招：上身按招式，腿和重心照旧
            walk(legs);
            System.arraycopy(legs, Pose.N_HIP, aim, Pose.N_HIP, Pose.ROLL - Pose.N_HIP);
            aim[Pose.PY] = legs[Pose.PY];
        }
        pose.follow(target, omega, spin, dt);
        // 进入跑动后很快把脚钉牢，之后完全由 IK 决定落点
        lock = stride ? Math.min(1, lock + dt / 0.11f) : 0;
        pose.lockLegs(target, lock * lock);
        solve();
        ground(dt);
        if (state == VAULT) plant();
    }

    private final float[] slowly = new float[Pose.COUNT];

    /** 脚下这一刻的步态：踱步与疾走之间按速度过渡 */
    private void walk(float[] out) {
        float w = gait(), pace = vx / Rig.S / cadence();
        if (w > 0) Pose.run(phase, Math.min(84, pace * Pose.DUTY), dip, slope, out);
        if (w < 1) {
            Pose.walk(phase, Math.min(66, pace * Pose.WALK_DUTY), dip, slope, slowly);
            if (w <= 0) System.arraycopy(slowly, 0, out, 0, Pose.COUNT);
            else blend(slowly, out, w, out);
        }
    }

    private static void blend(float[] a, float[] b, float k, float[] out) {
        for (int i = 0; i < Pose.COUNT; i++) out[i] = M.lerp(a[i], b[i], k);
    }

    /** 着地时让最低的那只脚踩在地上 */
    private void ground(float dt) {
        float want = 0;
        if (grounded) {
            float s = Rig.S;
            float low = Math.min(Math.min(rig.y(Rig.AN_N), rig.y(Rig.AN_F)) - 14 * s,
                    Math.min(rig.y(Rig.TOE_N), rig.y(Rig.TOE_F)) - 7 * s);
            if (state == SLIDE || state == LAND) {
                low = Math.min(low, Math.min(Math.min(rig.y(Rig.KN_F), rig.y(Rig.KN_N)) - 9 * s, rig.y(Rig.PELVIS) - 16 * s));
            }
            want = (y - low) * (1 - lock);
        }
        shift = M.approach(shift, want, grounded ? 38 : 10, dt);
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3 + 1] += shift;
    }

    /** 倒立那一下，手要实实在在按在崖沿上 */
    private void plant() {
        float u = t / vaultTime, k = M.smooth(0.30f, 0.42f, u) * M.smooth(0.62f, 0.52f, u);
        if (k <= 0) return;
        float dx = (lipX + 12 - rig.x(Rig.HAND_N)) * k, dy = (lipY + 5 - rig.y(Rig.HAND_N)) * k;
        for (int i = 0; i < Rig.COUNT; i++) {
            rig.p[i * 3] += dx;
            rig.p[i * 3 + 1] += dy;
        }
    }

    /** 踩着软东西弹起来：比平地起跳高，空中动作全部给足 */
    void bounce() {
        airborne();
        grounded = false;
        vy = 1020;
        high = true;
        mirror = false;
        set(JUMP);
        pose.snap(Pose.LEAP);
    }

    /** 换位：人消失，下一刻已在斗笠之下 */
    void blink(float nx, float ny) {
        x = nx = world.inside(nx);
        y = Math.max(world.clear(nx, ny), world.groundBelow(nx, ny + 60));
        vx = SPEED * 0.4f * want;
        vy = 330;
        grounded = false;
        airborne();
        high = true;
        mirror = false;
        wall = null;
        shift = 0;
        set(JUMP);
        pose.snap(Pose.CATCH);
        about = 0;
        solve();
    }

    /** 被吸着走：身不由己，手脚都使不上劲 */
    void adrift(float tx, float ty, float k, float dt, float time) {
        if (state != JUMP || grounded) {
            grounded = false;
            airborne();
            high = true;
            mirror = false;
            wall = null;
            set(JUMP);
        }
        x = M.approach(x, tx, k, dt);
        y = M.approach(y, ty, k, dt);
        vx = vy = 0;
        t += dt;
        about = M.approach(about, 0, 15, dt);
        animate(dt, time);
    }

    void rebirth(float nx, float ny) {
        x = nx;
        y = ny;
        vx = 0;
        vy = 0;
        grounded = false;
        airborne();
        high = true;
        wall = null;
        pend = -1;
        ward = WARD;
        shattered = false;
        shift = dip = dipV = 0;
        set(JUMP);
        pose.snap(Pose.DESCEND);
        about = 0;
        solve();
    }
}
