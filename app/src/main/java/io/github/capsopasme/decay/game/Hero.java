package io.github.capsopasme.decay.game;

/** 角色的动作状态机与运动。脚下基准点 (x, y)，y 向上。 */
final class Hero {
    static final int IDLE = 0, RUN = 1, JUMP = 2, FLIP = 3, GLIDE = 4, WINDUP = 5, DIVE = 6, LAND = 7, SOFT = 8, DASH = 9, SLIDE = 10;
    /** 从 CUT 起是出招状态 */
    static final int CUT = 11, HAT = 12, DEVOUR = 13, LOTUS = 14, ECLIPSE = 15;
    static final String[] NAMES = {"", "疾步", "跃空", "侧空翻", "御风", "蓄势", "坠星", "镇地", "", "瞬步", "掠地",
            "", "笠刃", "鬼面噬", "墨莲葬", "蚀日"};
    static final String[] CUT_NAMES = {"墨痕·横抹", "墨痕·反撩", "墨痕·回锋"};
    static final float[] CUT_TIME = {0.25f, 0.27f, 0.46f}, CUT_HIT = {0.065f, 0.075f, 0.17f};
    private static final float[] CAST_TIME = {0.36f, 0.5f, 0.64f}, CAST_AT = {0.12f, 0.19f, 0.2f};
    static final float ULT_TIME = 2.9f;

    static final float SPEED = 650, GRAVITY = 2250, JUMP_V = 880, FLIP_V = 800, DIVE_V = -1850, FLIP_TIME = 0.66f;
    /** 每秒几个步态周期（一个周期两步） */
    private static final float CADENCE = 3.1f;

    interface Events {
        void jumped();

        void flipped();

        void landed(float power);

        void slammed();

        void dashed();

        void dived();

        /** 脚尖点地 */
        void stepped();

        /** 普攻出刃的那一刻，combo 0..2 */
        void struck(int combo);

        /** 小招脱手：0 笠刃 1 鬼面 2 墨莲 */
        void released(int skill);

        void eclipsed();
    }

    float x, y, vx, vy;
    int state = IDLE;
    float t, phase, coyote, buffer, dashCd;
    float roll, pitch, yaw;
    int combo;
    private boolean queued, fired;
    private float comboKeep, ultY;
    boolean grounded = true, holding, airDashed, flipUsed;
    private float shift;

    final Pose pose = new Pose();
    final Rig rig = new Rig();
    private final float[] aim = new float[Pose.COUNT], legs = new float[Pose.COUNT];

    private final World world;
    private final Events events;

    Hero(World world, Events events) {
        this.world = world;
        this.events = events;
        pose.snap(Pose.IDLE);
        rig.solve(pose.v, 0, 0, 0, x, y);
    }

    void set(int s) {
        state = s;
        t = 0;
    }

    void start() {
        if (state == IDLE) set(RUN);
    }

    // ---------------------------------------------------------------- 操作

    boolean acting() {
        return state >= CUT;
    }

    private void begin(int s) {
        set(s);
        fired = false;
        queued = false;
        roll = 0;
    }

    /** 能不能起手一个新动作 */
    private boolean free() {
        return state != DIVE && state != WINDUP && state != ECLIPSE && !(state >= HAT && state <= LOTUS);
    }

    void attack() {
        if (state == IDLE) set(RUN);
        if (state == CUT) {
            queued = true;
            return;
        }
        if (!free()) return;
        combo = comboKeep > 0 ? (combo + 1) % 3 : 0;
        begin(CUT);
    }

    boolean cast(int skill) {
        if (state == IDLE) set(RUN);
        if (!free()) return false;
        begin(HAT + skill);
        return true;
    }

    boolean eclipse() {
        if (state == IDLE) set(RUN);
        if (state == ECLIPSE) return false;
        begin(ECLIPSE);
        ultY = y + (grounded ? 120 : 40);
        grounded = false;
        vy = 0;
        events.eclipsed();
        return true;
    }

    void jump() {
        if (state == IDLE) set(RUN);
        if (state == DIVE || state == WINDUP || state == ECLIPSE) return;
        if (grounded || coyote > 0) {
            grounded = false;
            coyote = 0;
            flipUsed = false;
            airDashed = false;
            vy = JUMP_V;
            roll = 0;
            set(JUMP);
            events.jumped();
        } else if (!flipUsed) {
            flipUsed = true;
            vy = FLIP_V;
            set(FLIP);
            events.flipped();
        } else {
            buffer = 0.14f;
        }
    }

    void down() {
        if (state == IDLE) set(RUN);
        if (state == ECLIPSE) return;
        if (grounded) {
            if (state != LAND) set(SLIDE);
        } else if (state != DIVE && state != WINDUP) {
            set(WINDUP);
            roll = 0;
            events.dived();
        }
    }

    void dash() {
        if (state == IDLE) set(RUN);
        if (dashCd > 0 || state == DIVE || state == WINDUP || state == ECLIPSE || !grounded && airDashed) return;
        if (!grounded) airDashed = true;
        dashCd = 0.55f;
        roll = 0;
        set(DASH);
        events.dashed();
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, float time) {
        t += dt;
        dashCd -= dt;
        buffer -= dt;
        comboKeep -= dt;
        coyote -= dt;
        float targetVx = state == IDLE ? 0 : SPEED;
        switch (state) {
            case DASH:
                targetVx = 1550;
                vy = 0;
                if (t > 0.24f) set(grounded ? RUN : JUMP);
                break;
            case SLIDE:
                targetVx = SPEED * 1.18f;
                if (t > 0.55f) set(RUN);
                break;
            case LAND:
                targetVx = SPEED * 0.42f;
                if (t > 0.46f) set(RUN);
                break;
            case SOFT:
                if (t > 0.15f) set(RUN);
                break;
            case WINDUP:
                targetVx = SPEED * 0.3f;
                vy = M.approach(vy, 60, 26, dt);
                if (t > 0.13f) {
                    set(DIVE);
                    vy = DIVE_V;
                }
                break;
            case DIVE:
                targetVx = SPEED * 1.15f;
                break;
            case FLIP:
                if (t > FLIP_TIME) set(JUMP);
                break;
            case JUMP:
                if (holding && vy < -40 && t > 0.2f) set(GLIDE);
                break;
            case GLIDE:
                if (!holding) set(JUMP);
                break;
            case CUT:
                targetVx = SPEED * (combo == 2 && t < 0.2f ? 1.2f : 0.8f);
                if (!fired && t >= CUT_HIT[combo]) {
                    fired = true;
                    events.struck(combo);
                }
                if (queued && fired && combo < 2 && t > CUT_TIME[combo] * 0.7f) {
                    combo++;
                    begin(CUT);
                } else if (t > CUT_TIME[combo]) {
                    boolean again = queued;
                    comboKeep = 0.42f;
                    set(grounded ? RUN : JUMP);
                    if (again) attack();
                }
                break;
            case HAT:
            case DEVOUR:
            case LOTUS: {
                int k = state - HAT;
                targetVx = SPEED * (state == LOTUS ? 0.22f : 0.62f);
                if (!fired && t >= CAST_AT[k]) {
                    fired = true;
                    events.released(k);
                }
                if (t > CAST_TIME[k]) set(grounded ? RUN : JUMP);
                break;
            }
            case ECLIPSE:
                targetVx = 0;
                y = M.approach(y, ultY + 10 * M.sin(t * 4), 6, dt);
                vy = 0;
                if (t > ULT_TIME) {
                    set(JUMP);
                    vy = 520; // 收招时轻轻一提，脚下是空的也来得及再翻一次
                    flipUsed = false;
                    airDashed = false;
                }
                break;
            default:
                break;
        }
        boolean snappy = state == DASH || state == DIVE || state == ECLIPSE;
        vx = M.approach(vx, targetVx, snappy ? 40 : 7, dt);
        float px = x, py = y;
        x += vx * dt;
        if (!grounded && state != DASH && state != WINDUP && state != ECLIPSE) {
            // 顶点稍作滞空；空中出招时身形一顿
            float hang = state == CUT ? (vy < 0 ? 0.22f : 0.8f) : Math.abs(vy) < 150 ? 0.62f : 1;
            if (state == CUT && vy < -220) vy = M.approach(vy, -220, 16, dt);
            if (state >= HAT && state <= LOTUS) { // 空中施术时身形悬住
                hang = 0.3f;
                if (vy < -90) vy = M.approach(vy, -90, 18, dt);
            }
            if (state != DIVE) vy -= GRAVITY * dt * hang;
            if (state == GLIDE) vy = vy < -135 ? M.approach(vy, -135, 12, dt) : vy;
            y += vy * dt;
        }
        collide(px, py);
        if (stride()) {
            int beat = (int) (phase / M.PI);
            phase += dt * M.TAU * CADENCE * M.clamp(vx / SPEED, 0.55f, 1.2f);
            if ((int) (phase / M.PI) != beat) events.stepped();
        }
        animate(dt, time);
    }

    /** 脚下是否还在走碎步（出招时上身动、两腿不停） */
    boolean stride() {
        return grounded && (state == RUN || state == SOFT || state == CUT && combo < 2 || state == HAT
                || state == DEVOUR);
    }

    private void collide(float px, float py) {
        if (grounded) {
            float g = world.groundBelow(x, y + 6);
            if (g < y - 6) { // 走下崖边
                grounded = false;
                coyote = 0.11f;
                vy = 0;
                flipUsed = false;
                airDashed = false;
                if (state != DASH && !acting()) set(JUMP);
            } else {
                y = g;
            }
        } else if (state != ECLIPSE && (vy <= 0 || state == DASH)) {
            float g = world.groundBelow(x, Math.max(py, y) + 1);
            if (y <= g) land(g);
        }
        // 撞上崖壁：矮的借力一点而上，高的就坠下去
        float wall = world.wallAt(px + 12, x + 12);
        if (!Float.isNaN(wall) && wall > y + 8) {
            if (wall - y < 80) {
                if (grounded || vy < 300) {
                    grounded = false;
                    vy = (float) Math.sqrt(2 * GRAVITY * (wall - y + 26));
                    set(JUMP);
                    flipUsed = false;
                }
            } else {
                x = px;
                vx = 0;
            }
        }
    }

    private void land(float g) {
        float impact = -vy;
        y = g;
        vy = 0;
        grounded = true;
        airDashed = false;
        if (state == DIVE) {
            set(LAND);
            events.slammed();
        } else if (state != DASH && !acting()) {
            set(SOFT);
            events.landed(M.clamp(impact / 1100, 0.2f, 1));
        }
        roll = 0;
        if (buffer > 0) {
            buffer = 0;
            jump();
        }
    }

    private void animate(float dt, float time) {
        float omega = 13, legOmega = 0;
        float[] target = aim;
        float wantPitch = 0, wantYaw = 0;
        switch (state) {
            case IDLE:
                System.arraycopy(Pose.IDLE, 0, aim, 0, Pose.COUNT);
                float b = M.sin(time * 1.9f);
                aim[Pose.PY] += 1.6f * b;
                aim[Pose.N_SA] += 3 * b;
                aim[Pose.HEAD] += 2 * M.sin(time * 0.8f);
                omega = 7;
                break;
            case RUN:
                Pose.run(phase, aim);
                omega = 14;
                legOmega = 46;
                break;
            case JUMP:
                float k = M.smooth(260, -420, vy);
                for (int i = 0; i < Pose.COUNT; i++) aim[i] = M.lerp(Pose.JUMP[i], Pose.FALL[i], k);
                omega = 14;
                break;
            case FLIP: {
                float u = M.clamp(t / FLIP_TIME, 0, 1);
                target = Pose.FLIP;
                omega = u > 0.82f ? 10 : 24;
                // 先侧身、再翻、最后转回；翻转角用缓入缓出，顶点处最快
                float e = u * u * (3 - 2 * u);
                roll = M.TAU * M.lerp(u, e, 0.75f);
                wantYaw = 68 * M.DEG * M.smooth(0, 0.2f, u) * M.smooth(1, 0.72f, u);
                yaw = wantYaw;
                break;
            }
            case GLIDE:
                target = Pose.GLIDE;
                omega = 9;
                wantPitch = 4 * M.DEG * M.sin(time * 2.2f);
                wantYaw = 14 * M.DEG;
                break;
            case WINDUP:
                target = Pose.WINDUP;
                omega = 26;
                wantPitch = -16 * M.DEG;
                break;
            case DIVE:
                target = Pose.DIVE;
                omega = 28;
                wantPitch = 9 * M.DEG;
                break;
            case LAND:
                target = t < 0.26f ? Pose.LAND : Pose.SOFT;
                omega = t < 0.26f ? 30 : 11;
                wantYaw = 10 * M.DEG;
                break;
            case SOFT:
                Pose.run(phase, aim);
                aim[Pose.PY] -= 10;
                omega = 18;
                legOmega = 36;
                break;
            case DASH:
                target = Pose.DASH;
                omega = 34;
                break;
            case SLIDE:
                target = Pose.SLIDE;
                omega = 20;
                break;
            case CUT:
                if (combo == 0) target = t < 0.05f ? Pose.CUT1_WIND : Pose.CUT1;
                else if (combo == 1) target = t < 0.055f ? Pose.CUT2_WIND : Pose.CUT2;
                else {
                    target = t < 0.1f ? Pose.SPIN_WIND : Pose.SPIN;
                    yaw = M.TAU * M.smooth(0.07f, 0.36f, t); // 整个人旋一圈
                }
                omega = 40;
                break;
            case HAT:
                target = t < 0.09f ? Pose.HAT_WIND : Pose.HAT_THROW;
                omega = 34;
                break;
            case DEVOUR:
                target = t < 0.15f ? Pose.CALL_WIND : Pose.CALL;
                omega = t < 0.15f ? 24 : 34;
                break;
            case LOTUS:
                target = t < 0.16f ? Pose.LOTUS_RAISE : Pose.LOTUS_PLANT;
                omega = 32;
                wantYaw = 12 * M.DEG;
                break;
            case ECLIPSE:
                target = t < 0.55f ? Pose.ULT_RISE : t < 1.62f ? Pose.ULT_SPREAD : Pose.ULT_CUT;
                omega = t < 1.62f ? 9 : 36;
                wantYaw = t < 1.62f ? 26 * M.DEG : 0;
                break;
            default:
                break;
        }
        if (stride() && state >= CUT) { // 边走边出招：腿照旧
            Pose.run(phase, legs);
            System.arraycopy(target, 0, aim, 0, Pose.N_HIP);
            System.arraycopy(legs, Pose.N_HIP, aim, Pose.N_HIP, Pose.COUNT - Pose.N_HIP);
            target = aim;
            legOmega = 46;
        }
        pose.follow(target, omega, legOmega > 0 ? legOmega : omega, dt);
        boolean spinning = state == CUT && combo == 2;
        if (!spinning && yaw > M.PI) yaw -= M.TAU; // 转满一圈后别倒着转回去
        if (state != FLIP && !spinning) {
            if (roll != 0) {
                // 从翻转里被打断：就近转正
                float goal = roll > M.PI ? M.TAU : 0;
                roll = M.approach(roll, goal, 18, dt);
                if (Math.abs(roll - goal) < 0.03f) roll = 0;
            }
            yaw = M.approach(yaw, wantYaw, 12, dt);
        }
        pitch = M.approach(pitch, wantPitch, 14, dt);
        rig.solve(pose.v, roll, pitch, yaw, x, y);
        // 着地时让最低的那只脚踩在地上（跑动时留一点踏空的浮起）
        float want = 0;
        if (grounded) {
            float low = Math.min(Math.min(rig.y(Rig.AN_N) - 14, rig.y(Rig.AN_F) - 14),
                    Math.min(rig.y(Rig.TOE_N) - 8, rig.y(Rig.TOE_F) - 8));
            if (state == SLIDE || state == LAND) low = Math.min(low, Math.min(rig.y(Rig.KN_F) - 9, rig.y(Rig.PELVIS) - 18));
            float hover = stride() ? 1 + 4 * Math.max(0, M.sin(phase * 2 - 0.5f)) : state == IDLE ? 0.5f : 0;
            want = y - low + hover;
        }
        shift = M.approach(shift, want, grounded ? 34 : 10, dt);
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3 + 1] += shift;
    }

    void rebirth(float nx, float ny) {
        x = nx;
        y = ny;
        vx = SPEED * 0.6f;
        vy = 0;
        grounded = false;
        flipUsed = false;
        airDashed = false;
        roll = pitch = yaw = 0;
        shift = 0;
        set(JUMP);
        rig.solve(pose.v, 0, 0, 0, x, y);
    }
}
