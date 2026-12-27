package io.github.capsopasme.decay.game;

/**
 * 路上的敌人。位置按“在主角前头多远”来算，跟着他一起往右退，所以每一下出手之前都有足够长的抬手给人看。
 * 模样是一件件雕好的零件拼的，见 {@link Doll}。
 */
final class Mob {
    interface Host {
        Peril peril(int kind, float x, float y);

        /** 开始抬手；lane 见 {@link #HIGH} */
        void windup(Mob m, int lane);

        /** 出手的那一下 */
        void struck(Mob m);

        void gone(Mob m, boolean killed);
    }

    /** 浮灯：吐火；甲团：团起来滚；掠：俯冲；戟卫、镰：精英 */
    static final int LAMP = 0, ROLL = 1, KITE = 2, WARDEN = 3, REAPER = 4;
    static final int COME = 0, WIND = 1, GO = 2, REST = 3, LEAVE = 4;
    /** 冲着头来（滑）；冲着脚来（跳）；一跳过不去（翻） */
    static final int HIGH = 0, LOW = 1, TALL = 2;
    /** 精英的招：横扫、劈地、突刺、回旋两扫、跃劈；飞镰去而复返、刃波、隐现 */
    static final int SWEEP = 0, SLAM = 1, THRUST = 2, WHIRL = 3, LEAP = 4, BOOMER = 5, WAVE = 6, BLINK = 7;

    int kind, state, hp, most;
    float x, y, off, t, age, seed, flash, hurtAge = 9;
    /** 使的哪一招；冲着哪儿来；还剩几下 */
    int act, move, left;
    boolean live, frozen;
    private float hold, lift, heat, tempo = 1, fromOff, fromLift, windFor = 1, goFor = 0.6f;
    private int beats, beat;
    float spin;
    /** 身上的火烧得多旺，慢慢跟着抬手走 */
    private float glow, gone;

    private final Road road;
    private final Host host;
    private final Rng rng;

    Mob(Road road, Host host, Rng rng) {
        this.road = road;
        this.host = host;
        this.rng = rng;
    }

    boolean elite() {
        return kind >= WARDEN;
    }

    void begin(int kind, float heat, Runner h) {
        this.kind = kind;
        this.heat = Math.min(1, heat);
        live = true;
        frozen = false;
        state = COME;
        t = age = flash = spin = glow = gone = 0;
        hurtAge = 9;
        seed = rng.next();
        tempo = 1 + 0.26f * Math.min(1.1f, heat);
        off = 1350;
        hp = most = elite() ? 5 + Math.round(3 * this.heat) : 1;
        left = kind == LAMP ? 2 + (heat > 0.4f ? 1 : 0) : elite() ? 7 : 1;
        hold = kind == WARDEN ? 500 : kind == REAPER ? 480 : 610 + rng.range(-20, 50);
        lift = kind == KITE ? 300 : kind == LAMP ? 210 : kind == WARDEN ? 760 : kind == REAPER ? 420 : 0;
        move = rng.next() < 0.5f ? LOW : HIGH;
        act = kind == WARDEN ? LEAP : -1;
        x = h.x + off;
        y = floor(h) + lift;
        System.arraycopy(POSE[kind == REAPER ? R_IDLE : IDLE], 0, pose, 0, PN);
        System.arraycopy(pose, 0, pose0, 0, PN);
    }

    /** 测试用：精英只使这一招 */
    static int want = -1;
    private float base;

    private float floor(Runner h) {
        float g = road.hill(h.x + off);
        if (g > Road.NONE) base = g;
        return base;
    }

    /** 抬手抬多久。精英再快也留足一秒上下 */
    float wind() {
        return elite() ? windFor : (kind == LAMP ? 0.95f : kind == ROLL ? 0.90f : 0.95f) / tempo;
    }

    /** 精英每一下从抬手到打到人至少这么久 */
    private float tell() {
        return M.lerp(1.30f, 1.05f, heat);
    }

    /** 冲过来的时候比主角快多少 */
    private float rush(Runner h) {
        return h.pace * (kind == KITE ? 0.85f : 0.70f) + 150;
    }

    /** 0..1：抬手抬到几成 */
    float charge() {
        return state == WIND ? M.clamp(t / wind(), 0, 1) : state == GO ? Math.max(0, 1 - t * 3) : 0;
    }

    private void to(int s) {
        state = s;
        t = 0;
        fromOff = off;
        fromLift = lift;
        System.arraycopy(pose, 0, pose0, 0, PN);
    }

    /** 冲着头来的时候身子中心离地多高；冲着脚来的多高 */
    static final float AT_HIGH = 98, AT_LOW = 32;

    void step(float dt, Runner h) {
        if (!live) return;
        hurtAge += dt;
        flash = Math.max(0, flash - dt * 7);
        if (frozen) {
            off = x - h.x;
            if (off < -700) leave();
            return;
        }
        age += dt;
        t += dt;
        float c = charge();
        glow = M.approach(glow, c, c > glow ? 20 : 6, dt);
        if (kind == WARDEN) warden(dt, h);
        else if (kind == REAPER) reaper(dt, h);
        else small(dt, h);
        x = h.x + off;
        y = floor(h) + lift;
        if (off < -720) leave();
    }

    private void leave() {
        live = false;
        host.gone(this, false);
    }

    private void small(float dt, Runner h) {
        float hover = kind == ROLL ? 0 : 7 * M.sin(age * 3.1f + seed * 9);
        switch (state) {
            case COME:
                off = M.approach(off, hold, 3.4f, dt);
                lift = M.approach(lift, (kind == KITE ? 230 : kind == LAMP ? 180 : 0) + hover, 4, dt);
                if (off < hold + 40 && t > 0.35f) aim();
                break;
            case WIND:
                off = M.approach(off, hold + (kind == KITE ? 70 : kind == ROLL ? 24 : 0) * charge(), 6, dt);
                if (kind == LAMP) lift = M.approach(lift, (move == LOW ? AT_LOW + 14 : AT_HIGH + 6) + hover * 0.3f, 7, dt);
                else if (kind == KITE) lift = M.approach(lift, 270 + 30 * charge(), 6, dt);
                else lift = M.approach(lift, move == LOW ? 0 : 34 * charge(), 10, dt);
                spin += dt * charge() * 30;
                if (t >= wind()) {
                    host.struck(this);
                    if (kind == LAMP) {
                        Peril p = host.peril(Peril.FIRE, x - 30, y);
                        if (p != null) {
                            p.note = 1;
                            p.low = move == LOW ? AT_LOW : AT_HIGH;
                            p.vx = h.pace * M.lerp(0.24f, 0.08f, heat);
                        }
                        to(--left > 0 ? REST : LEAVE);
                    } else to(GO);
                }
                break;
            case REST:
                lift = M.approach(lift, 160 + hover, 5, dt);
                if (t > 0.42f / tempo) aim();
                break;
            case GO: {
                off -= rush(h) * dt;
                spin += dt * 24;
                float want = move == LOW ? kind == ROLL ? 0 : AT_LOW : AT_HIGH;
                lift = kind == KITE ? M.lerp(M.lerp(300, want, M.smooth(0, 0.34f, t)), 280, M.smooth(-60, -420, off)) : M.approach(lift, want - (kind == ROLL && move == HIGH ? 36 : 0), 14, dt);
                break;
            }
            case LEAVE: // 泄了气，从头顶边上飘过去：正好一刀，或者踩一脚
                off = fromOff - h.pace * 0.55f * t * M.smooth(0, 0.5f, t);
                lift = M.approach(lift, 92 + hover, 4, dt);
                break;
            default:
                break;
        }
    }

    private void aim() {
        if (rng.next() < 0.62f) move = move == LOW ? HIGH : LOW;
        to(WIND);
        host.windup(this, move);
    }

    // ---------------------------------------------------------------- 精英：架势

    /** 前倾、下蹲、低头；兵器握在哪儿 x、y，仰角，左右（1 指右 -1 指左，中间是冲着观众抡过来） */
    private static final int PN = 7, LEAN = 0, SQUAT = 1, NOD = 2, GX = 3, GY = 4, ANG = 5, KX = 6;
    private static final int IDLE = 0, HIGH_A = 1, HIGH_B = 2, LOW_A = 3, LOW_B = 4, SLAM_A = 5, SLAM_B = 6, STAB_A = 7, STAB_B = 8, LEAP_A = 9, R_IDLE = 10, R_THROW_A = 11, R_THROW_B = 12, R_CUT_A = 13, R_CUT_B = 14, R_FALL = 15, R_LOW_A = 16;
    /** 刃波一弯接一弯隔多久；眼下这一弯是从哪层出去的（-1 是已经在摆下一弯了） */
    private static final float BEAT = 1.24f;
    private int cut;
    private static final float[][] POSE = {
            {0.02f, 0, 0, -0.75f, 0.85f, -1.02f, -1}, // 斜斜横在身前
            {-0.13f, 0.12f, 0.10f, 0.95f, 1.62f, 0.10f, 1}, // 要扫头：戟平平收到身后，刃在头那么高
            {0.17f, 0.10f, -0.12f, -1.05f, 1.45f, -0.04f, -1},
            {0.12f, 1.05f, 0.02f, 0.95f, 0.42f, -0.10f, 1}, // 要扫脚：沉下去，刃贴着地
            {0.34f, 1.20f, -0.20f, -1.10f, 0.30f, 0.08f, -1},
            {-0.22f, -0.15f, 0.22f, 0.12f, 2.75f, -2.20f, -1}, // 要劈：抡过头顶
            {0.48f, 0.95f, -0.25f, -1.35f, 0.75f, 0.34f, -1},
            {-0.10f, 0.55f, 0.05f, 1.55f, 1.42f, 0.0f, -1}, // 要刺：往后一收，刃尖对着人
            {0.30f, 0.45f, -0.18f, -1.75f, 1.45f, 0.0f, -1},
            {-0.30f, -0.4f, 0.30f, 0.15f, 2.9f, -2.35f, -1},
            {0.03f, 0, 0, -1.15f, 0.95f, -1.28f, -1}, // 镰拄在身前
            {-0.20f, 0, 0.12f, 1.25f, 1.35f, -2.45f, -1},
            {0.32f, 0, -0.16f, -1.25f, 1.25f, 0.10f, -1},
            {-0.24f, 0, 0.16f, 0.65f, 2.35f, -2.35f, -1},
            {0.40f, 0, -0.18f, -1.15f, 0.75f, 0.42f, -1},
            {0.10f, 0, 0.0f, 0.15f, 2.55f, -2.25f, -1},
            {0.16f, 0, -0.05f, 1.30f, 0.35f, -0.42f, 1}};
    private final float[] pose = new float[PN], pose0 = new float[PN];

    /** 从 a（-1 是进这个状态时的样子）摆到 b */
    private void pose(int a, int b, float u) {
        for (int i = 0; i < PN; i++) pose[i] = M.lerp(a < 0 ? pose0[i] : POSE[a][i], POSE[b][i], u);
    }

    /** 抡圆了那一下多快 */
    static final float SWING = 0.17f;

    private static float ease(float u) {
        u = M.clamp(u, 0, 1);
        return 1 - (1 - u) * (1 - u) * (1 - u);
    }

    private void lane(float at, int lane, Runner h) {
        Peril p = host.peril(Peril.BEAM, x, y);
        if (p == null) return;
        p.note = 1; // 看不见的：画的是兵器
        p.wind = at;
        p.last = 0.12f;
        p.low = lane == HIGH ? 58 : -40;
        p.high = lane == HIGH ? 215 : 54;
    }

    private void quake(float at, boolean tall, Runner h) {
        Peril p = host.peril(Peril.SHOCK, h.x + 265, y);
        if (p == null) return;
        p.wind = at;
        p.vx = 0;
        p.seed = 265;
        p.note = 1; // 抬手的时候跟着人走
        p.k = tall ? 4.3f : 1.05f;
    }

    /** 接着使哪一招 */
    private void pick(Runner h, int... from) {
        int was = act;
        act = from[rng.below(from.length)];
        if (act == was) act = from[rng.below(from.length)];
        if (want >= 0) act = want;
        if (want < 0 && (heat < 0.22f && act == LEAP || heat < 0.12f && act == WHIRL)) act = SWEEP;
        beat = 0;
        beats = act == WHIRL || act == BOOMER ? 2 : act == WAVE ? 2 + (heat > 0.5f ? 1 : 0) : 1;
        windFor = tell();
        move = act == SWEEP || act == WHIRL || act == BOOMER || act == WAVE ? move == LOW ? rng.next() < 0.65f ? HIGH : LOW : rng.next() < 0.65f ? LOW : HIGH : act == THRUST ? HIGH : act == LEAP ? TALL : LOW;
        goFor = 0.62f;
        switch (act) {
            case SWEEP:
            case THRUST:
                lane(windFor + SWING * 0.55f, move, h);
                break;
            case WHIRL: // 一扫，转一圈，再一扫：两下一高一低
                lane(windFor + SWING * 0.55f, move, h);
                lane(windFor + GAP + SWING * 0.55f, 1 - move, h);
                goFor = GAP + 0.60f;
                break;
            case SLAM:
                quake(windFor, false, h);
                break;
            case BLINK:
                windFor += 0.30f;
                quake(windFor, false, h);
                break;
            case LEAP:
                windFor += 0.15f;
                quake(windFor, true, h);
                break;
            case BOOMER:
                windFor *= 0.86f;
                lane(windFor + CROSS - 0.06f, move, h);
                lane(windFor + 2 * FLY - CROSS - 0.06f, 1 - move, h);
                goFor = 2 * FLY + 0.35f;
                break;
            case WAVE:
                windFor *= 0.80f;
                goFor = (beats - 1) * BEAT + 0.5f;
                break;
            default:
                break;
        }
        to(WIND);
        host.windup(this, move);
    }

    static final float GAP = 1.12f;

    // ---------------------------------------------------------------- 戟卫

    private void warden(float dt, Runner h) {
        switch (state) {
            case COME: { // 从天上砸下来
                float u = M.clamp(t / 0.70f, 0, 1);
                off = M.lerp(680, hold, u);
                lift = 820 * (1 - u * u);
                pose(LEAP_A, SLAM_B, M.smooth(0.78f, 1, u));
                if (u >= 1) {
                    act = SLAM;
                    host.struck(this);
                    to(REST);
                }
                break;
            }
            case REST:
                lift = 0;
                off = M.approach(off, t < 0.45f ? fromOff : hold, 4, dt);
                pose(-1, IDLE, M.smooth(0.25f, 0.70f, t));
                if (t > M.lerp(1.05f, 0.80f, heat)) {
                    if (left-- <= 0) to(LEAVE);
                    else pick(h, SWEEP, SWEEP, SLAM, THRUST, WHIRL, LEAP);
                }
                break;
            case WIND: {
                float u = charge(), at = act == SLAM ? 335 : act == THRUST ? 390 : act == LEAP ? 360 : 235;
                off = M.lerp(fromOff, at, M.smooth(0.10f, 0.85f, u));
                pose(-1, act == SLAM ? SLAM_A : act == THRUST ? STAB_A : act == LEAP ? LEAP_A : move == HIGH ? HIGH_A : LOW_A, ease(u * 1.9f));
                if (act == LEAP) { // 先一沉，蹿到半空，悬一下，再连人带戟砸下来
                    lift = 340 * M.sin(M.PI * 0.5f * M.smooth(0.22f, 0.62f, u)) * (1 - M.smooth(0.86f, 1, u) * M.smooth(0.86f, 1, u));
                    pose[SQUAT] += 1.1f * M.smooth(0, 0.14f, u) * M.smooth(0.30f, 0.20f, u);
                    if (u > 0.86f) pose(LEAP_A, SLAM_B, ease((u - 0.90f) / 0.10f));
                }
                if (t >= windFor) {
                    lift = 0;
                    host.struck(this);
                    to(GO);
                }
                break;
            }
            case GO: {
                float s = t;
                if (act == WHIRL && s > SWING + 0.05f) {
                    if (beat == 0) {
                        beat = 1;
                        System.arraycopy(POSE[move == HIGH ? HIGH_B : LOW_B], 0, pose0, 0, PN);
                        move = 1 - move;
                        host.windup(this, move);
                    }
                    float back = M.smooth(SWING + 0.05f, GAP * 0.62f, s); // 戟绕到身后，再抡出来
                    if (s < GAP) {
                        pose(-1, move == HIGH ? HIGH_A : LOW_A, back);
                        glow = Math.max(glow, M.smooth(0.3f, GAP, s));
                        break;
                    }
                    s -= GAP;
                    if (beat == 1) {
                        beat = 2;
                        host.struck(this);
                    }
                }
                float u = ease(s / SWING);
                if (act == SLAM) pose(SLAM_A, SLAM_B, u);
                else if (act == THRUST) {
                    pose(STAB_A, STAB_B, u);
                    off = M.approach(off, 205, 22, dt);
                } else if (act == LEAP) pose(-1, SLAM_B, 1);
                else pose(move == HIGH ? HIGH_A : LOW_A, move == HIGH ? HIGH_B : LOW_B, u);
                if (act != THRUST) off = M.approach(off, act == LEAP ? 300 : 190, 5, dt);
                if (t > goFor) to(REST);
                break;
            }
            default: // 走了
                lift += (300 + 1500 * t) * dt;
                off += 500 * dt;
                pose(-1, LEAP_A, M.smooth(0, 0.3f, t));
                if (lift > 1200) leave();
        }
    }

    // ---------------------------------------------------------------- 镰

    /** 飞出去到最远要多久；掠过主角是出手后多久 */
    static final float FLY = 1.12f, CROSS = 0.54f;
    /** 镰刀脱手之后在哪儿（离主角多远、离地多高） */
    float bladeX, bladeY;
    boolean thrown;

    private void reaper(float dt, Runner h) {
        float bob = 9 * M.sin(age * 2.2f);
        thrown = false;
        switch (state) {
            case COME:
                off = M.approach(off, hold, 2.6f, dt);
                lift = M.approach(lift, 34 + bob, 3, dt);
                gone = M.smooth(1.0f, 0.2f, t);
                pose(R_IDLE, R_IDLE, 1);
                if (t > 1.5f) to(REST);
                break;
            case REST:
                gone = M.approach(gone, 0, 8, dt);
                off = M.approach(off, hold, 3, dt);
                lift = M.approach(lift, 34 + bob, 4, dt);
                pose(-1, R_IDLE, M.smooth(0.1f, 0.6f, t));
                if (t > M.lerp(1.0f, 0.75f, heat)) {
                    if (left-- <= 0) to(LEAVE);
                    else pick(h, BOOMER, WAVE, BLINK, SLAM);
                }
                break;
            case WIND: {
                float u = charge();
                if (act == BLINK) { // 散成一团影子，再从头顶上冒出来，举着镰停一拍
                    gone = u < 0.34f ? M.smooth(0.02f, 0.26f, u) : M.smooth(0.52f, 0.36f, u);
                    if (u > 0.33f) {
                        off = 285;
                        lift = 300 - 26 * M.smooth(0.5f, 0.88f, u) * -1 - 330 * M.smooth(0.92f, 1, u) * M.smooth(0.92f, 1, u);
                    }
                    pose(R_FALL, u > 0.93f ? R_CUT_B : R_FALL, u > 0.93f ? ease((u - 0.93f) / 0.07f) : 1);
                } else {
                    off = M.lerp(fromOff, act == SLAM ? 330 : 440, M.smooth(0, 0.8f, u));
                    lift = M.approach(lift, 40 + bob * 0.3f + 26 * u, 5, dt);
                    pose(-1, act == BOOMER ? R_THROW_A : act == WAVE && move == LOW ? R_LOW_A : R_CUT_A, ease(u * 1.8f));
                }
                if (t >= windFor) {
                    host.struck(this);
                    to(GO);
                    if (act == WAVE) wave(h);
                }
                break;
            }
            case GO: {
                gone = M.approach(gone, 0, 9, dt);
                float u = ease(t / SWING);
                if (act == BOOMER) {
                    pose(R_THROW_A, R_THROW_B, u);
                    if (t < 2 * FLY) {
                        thrown = true;
                        bladeX = -25 + 455 * M.cos(M.PI * t / FLY);
                        float turn = M.smooth(FLY * 0.78f, FLY * 1.22f, t);
                        bladeY = M.lerp(beat == 0 ? at(move) : at(1 - move), beat == 0 ? at(1 - move) : at(move), turn);
                        if (beat == 0 && t > FLY * 0.62f) {
                            beat = 1;
                            move = 1 - move;
                            host.windup(this, move);
                        }
                        spin += dt * 21;
                    } else pose(R_THROW_B, R_IDLE, M.smooth(2 * FLY, 2 * FLY + 0.3f, t));
                } else if (act == WAVE) {
                    float s = t - beat * BEAT;
                    if (beat + 1 >= beats || s < 0.24f) pose(cut == LOW ? R_LOW_A : R_CUT_A, R_CUT_B, ease(s / SWING));
                    else {
                        if (cut >= 0) { // 收势的时候下一弯从哪层来就已经摆出来了
                            System.arraycopy(POSE[R_CUT_B], 0, pose0, 0, PN);
                            cut = -1;
                            move = rng.next() < 0.7f ? 1 - move : move;
                            host.windup(this, move);
                        }
                        pose(-1, move == LOW ? R_LOW_A : R_CUT_A, ease((s - 0.24f) / 0.42f));
                        glow = Math.max(glow, M.smooth(0.3f, 1.1f, s));
                        if (s > BEAT) {
                            beat++;
                            wave(h);
                            host.struck(this);
                        }
                    }
                } else {
                    pose(R_CUT_A, R_CUT_B, act == BLINK ? 1 : u);
                    lift = M.approach(lift, act == BLINK ? 12 : 26, 8, dt);
                    off = M.approach(off, 235, 5, dt);
                }
                if (t > goFor) to(REST);
                break;
            }
            default:
                gone = M.smooth(0, 0.7f, t);
                lift += 160 * dt;
                if (t > 0.75f) leave();
        }
    }

    private static float at(int lane) {
        return lane == LOW ? 34 : 128;
    }

    /** 一弯脱手的刃波，贴着地或者平着头飞过去 */
    private void wave(Runner h) {
        Peril p = host.peril(Peril.FIRE, x - 60, y + 90);
        if (p == null) return;
        p.note = 1;
        p.last = Peril.CRESCENT;
        p.k = 1.8f;
        p.low = move == LOW ? 34 : 112;
        p.high = Math.max(p.low, 110);
        p.vx = h.pace * M.lerp(0.26f, 0.16f, heat);
        cut = move;
    }

    // ---------------------------------------------------------------- 给人看的

    /** s 秒后会不会撞着人（只有滚过来、扑过来的时候会） */
    boolean box(float s, Runner h, float[] o) {
        if (!live || frozen || elite() || kind == LAMP || state != WIND && state != GO) return false;
        float past = state == GO ? s : s - (wind() - t);
        if (past < 0) return false;
        float at = (state == GO ? off : hold + (kind == KITE ? 70 : 24)) - rush(h) * past, wx = h.x + h.pace * s + at;
        float g = road.hill(wx), c = move == LOW ? kind == ROLL ? 38 : AT_LOW : AT_HIGH + (kind == ROLL ? 4 : 0), r = kind == ROLL ? 32 : 26;
        if (g <= Road.NONE) g = base;
        if (kind == KITE && (state == GO ? t + s : past) < 0.32f) return false;
        o[0] = wx - r - 8;
        o[1] = g + c - r;
        o[2] = wx + r + 8;
        o[3] = g + c + r;
        return true;
    }

    /** 身子中心 */
    float midY() {
        return y + (kind == WARDEN ? 130 : kind == REAPER ? 110 : kind == ROLL ? 36 : 0);
    }

    float reach() {
        return elite() ? 64 : 42;
    }

    void shift(float dx) {
        x += dx;
    }

    // ---------------------------------------------------------------- 模样

    static final float[] IRON = Doll.skin(0x16121E, 0x5E5468, 0x46240E, 0xFFBE5A, 0x2E070D, 0xA8242A, 0xA296E0, 0xFF6A22),
            IVORY = Doll.skin(0x383044, 0xE6DACC, 0x46240E, 0xFFC464, 0x120E22, 0x4A4070, 0xB0A0F0, 0xFF6A22),
            FEATHER = Doll.skin(0x120F1A, 0x4A4258, 0x46240E, 0xF0B050, 0x4A3E44, 0xF0E4D2, 0xA49AE6, 0xFF6A22),
            SHELL = Doll.skin(0x1C1622, 0x6A5C70, 0x4A240C, 0xFFB850, 0x3A1016, 0xB03A30, 0xB0A2EC, 0xFF6A22);
    private float phase;

    void draw(Gfx g, Doll d, View v, Mesh m, Gear gear, float time) {
        if (!live) return;
        float sx = v.sx(x, 0), sy = v.sy(y, 0), c = glow;
        phase = frozen ? 0 : age;
        if (!elite()) g.glow(sx, v.sy(midY(), 0), 80 + 70 * c, M.alpha(0x80FF6A24, 0.25f + 0.75f * c), false);
        switch (kind) {
            case LAMP:
                lamp(g, d, sx, sy, c, time);
                break;
            case ROLL:
                roller(g, d, sx, sy, c, time);
                break;
            case KITE:
                kite(g, d, sx, sy, c, time);
                break;
            case WARDEN:
                if (state == GO) trail(g, gear, v);
                knight(g, d, sx, sy, c, time);
                break;
            default:
                if (state == GO) trail(g, gear, v);
                shade(g, d, v, gear, sx, sy, c, time);
        }
        if (state == WIND) glint(g, m, sx, sy);
    }

    /** 眼睛、刃口此刻在画面哪儿 */
    private float eyeX, eyeY, tipX, tipY;

    /** 抬手的那一点寒光：先亮一下，再越烧越旺 */
    private void glint(Gfx g, Mesh m, float sx, float sy) {
        float c = charge(), x = elite() ? tipX : eyeX, y = elite() ? tipY : eyeY;
        if (kind == REAPER && act == BLINK && c < 0.45f) return;
        float s = M.smooth(0, 0.10f, c) * M.smooth(0.40f, 0.14f, c) * 84 + 18 * c;
        g.glow(x, y, s * 1.1f, 0xB0FF8A3A, false);
        m.begin(g);
        Gem.twinkle(m, x, y, s, c * 1.2f, 0xFFFFF4E0);
        m.end();
    }

    // ---- 浮灯

    private void lamp(Gfx g, Doll d, float sx, float sy, float c, float time) {
        float sway = 0.10f * M.sin(phase * 2.3f), k = 38;
        d.begin(g, sx, sy + 4, k, time, IRON);
        d.charge = c;
        d.flash = flash * 0.6f;
        d.at(0, 0, sway - 0.16f * c);
        for (int i = 0; i < 3; i++) d.rag(0.12f * (i - 1), -0.72f, -0.35f + 0.30f * i, 0.30f + 0.05f * i, 0.24f, phase * 4 + i * 1.7f, 0.45f, -0.5f, 0.7f);
        d.end();
        // 笼里一团火，睁着两只眼
        float x = d.sx(0, -0.05f), y = d.sy(0, -0.05f), r = (15 + 8 * c) * (1 + 0.08f * M.sin(phase * 19));
        g.glow(x, y, r * 3.2f, 0xA0FF5A18, false);
        g.glow(x, y, r * 1.7f, 0xF0FF9A3A, false);
        g.glow(x, y, r, 0xFFFFF0C0, false);
        d.push();
        for (int i = -1; i <= 1; i += 2) { // 两只枯手垂在两边；吐火的时候往前一推
            float up = move == HIGH ? 1 : -0.35f, hx = i * (0.95f - 0.25f * c) - 0.75f * c, hy = -0.35f + 0.10f * M.sin(phase * 3 + i) + 0.7f * c * up;
            d.push();
            d.at(hx, hy, -0.35f * i - 1.25f * c, i * 0.62f, 0.62f);
            d.put(Limb.R_CLAW, i > 0 ? 1 : 0.7f);
            d.pop();
        }
        d.put(Limb.L_LAMP);
        d.pop();
        d.end();
        eyeX = x - 8;
        eyeY = y;
    }

    // ---- 甲团

    private void roller(Gfx g, Doll d, float sx, float sy, float c, float time) {
        float curl = state == GO ? 1 : M.smooth(0.08f, 0.60f, state == WIND ? charge() : 0), k = 36;
        float total = M.lerp(1.55f, M.TAU * 0.88f, curl), rad = 5.0f / total, cy = M.lerp(1.0f - rad, 1.04f, curl);
        if (curl > 0.2f) {
            float r = rad * k * 0.85f;
            g.glow(sx, sy - cy * k, r * 2.0f, M.alpha(0xB0FF5A18, curl), false);
        }
        d.begin(g, sx, sy, k, time, SHELL);
        d.charge = 0.25f + 0.75f * c;
        d.flash = flash * 0.6f;
        d.at(0, cy, curl > 0.5f ? spin : 0);
        int n = 8;
        for (int i = n - 1; i >= 0; i--) {
            float u = i / (n - 1f), a = M.PI / 2 + total * (0.5f - u), big = 0.62f + 0.42f * M.sin(M.PI * M.clamp(0.20f + 0.62f * (1 - u), 0, 1));
            d.push();
            d.at(rad * M.cos(a), rad * M.sin(a), a - M.PI / 2);
            if (i == 0) {
                d.at(-0.20f - 0.12f * (1 - curl), -0.12f, 0.30f * (1 - curl) + 0.06f * M.sin(phase * 11), 0.92f, 0.92f);
                d.put(Limb.B_HEAD);
                eyeX = d.sx(-0.5f, 0.1f);
                eyeY = d.sy(-0.5f, 0.1f);
            } else {
                if (curl < 0.6f) for (int s = 0; s < 2; s++) { // 底下飞快倒着的爪子
                    float w = M.sin(phase * 24 + i * 1.4f + s * 2.4f);
                    d.push();
                    d.at(0.08f - 0.2f * s, -0.25f + 0.10f * Math.max(0, w), 0.5f * w, 0.55f * (1 - curl), 0.55f * (1 - curl));
                    d.put(Limb.R_CLAW, 0.8f);
                    d.pop();
                }
                d.at(0, -0.05f, 0, big, big);
                d.put(Limb.B_PLATE);
            }
            d.pop();
        }
        d.end();
        if (state == GO) g.glow(sx + 30, sy - 40, 60, 0x60FF7A2A, false);
    }

    // ---- 掠

    private void kite(Gfx g, Doll d, float sx, float sy, float c, float time) {
        boolean go = state == GO;
        float dive = go ? M.smooth(0, 0.2f, t) * M.smooth(-420, -60, off) : 0, beat = M.sin(phase * 8.5f);
        float flap = go ? M.lerp(0.95f, 0.20f + 0.10f * M.sin(phase * 34), M.smooth(0, 0.25f, t)) : state == WIND ? M.lerp(beat, 1.0f, M.smooth(0, 0.4f, charge())) : beat;
        float k = 35, tilt = go ? 0.34f * (1 - M.smooth(0.05f, 0.36f, t)) - 0.05f * dive : -0.32f * charge() + 0.05f * beat;
        d.begin(g, sx, sy - 6 * beat, k, time, FEATHER);
        d.charge = c;
        d.flash = flash * 0.6f;
        d.at(0, 0, tilt);
        float back = 0.35f * dive + 0.28f; // 冲下来的时候翅膀往后掠
        d.push(); // 远处那只翅膀
        d.at(0.45f, 0.15f, -back - 0.15f, 0.62f, 0.74f * M.lerp(-0.42f, 0.95f, 0.5f + 0.5f * flap));
        d.put(Limb.K_WING, 0.42f);
        d.pop();
        d.push();
        d.at(1.72f, 0.05f, -0.10f + 0.10f * M.sin(phase * 5), 0.80f, 0.62f + 0.25f * c);
        d.put(Limb.K_TAIL, 0.8f);
        d.pop();
        d.push();
        d.at(-0.05f, 0, -0.10f * tilt);
        d.put(Limb.K_BODY);
        d.pop();
        d.push();
        d.at(0.55f, 0.10f, -back, 0.74f, 0.86f * M.lerp(-0.46f, 1.0f, 0.5f + 0.5f * flap));
        d.put(Limb.K_WING);
        d.pop();
        eyeX = d.sx(-0.8f, 0.3f);
        eyeY = d.sy(-0.8f, 0.3f);
        d.end();
    }

    // ---- 戟卫

    private static final float U = 41;

    private void knight(Gfx g, Doll d, float sx, float sy, float c, float time) {
        float squat = pose[SQUAT], breath = 0.05f * M.sin(phase * 2.2f), hip = 2.95f - squat + breath, wind = -0.10f - 0.10f * M.sin(phase * 1.3f);
        g.glow(sx - 10, sy - 170, 150 + 60 * c, M.alpha(0x60FF5A1C, 0.25f + 0.75f * c), false);
        d.begin(g, sx, sy, U, time, IRON);
        d.charge = c;
        d.flash = flash * 0.55f;
        d.at(0, hip, 0);
        float lean = pose[LEAN];
        d.push();
        d.at(0, 0, lean);
        // 背后一领破披风
        for (int i = 0; i < 3; i++) d.rag(0.95f - 0.42f * i, 1.95f, 0.10f - 0.10f * i - lean, 0.86f + 0.05f * i, 0.62f, phase * 3.2f + i * 1.3f, 0.16f, wind, 0.55f);
        d.pop();
        for (int i = 0; i < 6; i++) { // 袍裾：里头几条压暗，外头几条亮
            int q = i < 3 ? i * 2 - 2 : (i - 3) * 2 - 2;
            boolean in = i < 3;
            d.rag(q * 0.23f + (in ? 0.12f : 0), 0.02f, q * 0.10f + lean * 0.4f, (0.66f - 0.12f * squat + (in ? 0.02f : 0)) * (1 + 0.04f * q), 0.44f, phase * 3.6f + i * 1.1f, 0.13f, wind * 1.6f, in ? 0.5f : 0.95f);
        }
        d.at(0, 0, lean);
        // 戟在哪儿：两只手都握在杆上
        float gx = pose[GX], gy = pose[GY], an = pose[ANG], kx = pose[KX], ca = M.cos(an) * kx, sa = M.sin(an) * kx, far = act == THRUST ? 0.95f : 1.15f;
        float nx = gx - 0.55f * ca, ny = gy - 0.55f * sa, fx = gx + far * ca, fy = gy + far * sa;
        arm(d, -0.62f, 1.74f, fx, fy, -1, 0.55f);
        d.put(Limb.W_CHEST);
        d.push();
        d.at(-0.12f, 2.02f, -lean * 0.7f + pose[NOD] + 0.03f * M.sin(phase * 2.2f + 1));
        d.put(Limb.W_HELM);
        eyeX = d.sx(-0.45f, 0.7f);
        eyeY = d.sy(-0.45f, 0.7f);
        d.pop();
        d.push();
        d.at(gx, gy, an, Math.abs(kx) < 0.08f ? 0.08f : kx, 1);
        d.put(Limb.W_GLAIVE);
        tipX = d.sx(3.3f, -0.9f);
        tipY = d.sy(3.3f, -0.9f);
        d.pop();
        arm(d, 0.52f, 1.70f, nx, ny, -1, 1);
        d.end();
        g.glow(eyeX, eyeY, 16 + 22 * c, 0xA0FF7A2A, false);
    }

    private void arm(Doll d, float x, float y, float hx, float hy, float side, float shade) {
        float k = 0.98f;
        d.reach(x, y, hx, hy, 1.35f * k, 1.20f * k, side);
        d.bone(Limb.W_ARM, x, y, d.ex, d.ey, k, shade);
        d.bone(Limb.W_FORE, d.ex, d.ey, d.hx, d.hy, k, shade);
        d.push();
        d.at(x, y + 0.02f, 0.12f * side * -1, 0.92f, 0.92f);
        d.put(Limb.W_PAUL, shade);
        d.pop();
    }

    // ---- 镰

    private void shade(Gfx g, Doll d, View v, Gear gear, float sx, float sy, float c, float time) {
        float fade = 1 - gone, bob = 0.06f * M.sin(phase * 2.4f);
        if (gone > 0.05f) g.glow(sx, sy - 110, 170, M.alpha(0xC0180E30, M.sin(M.PI * M.clamp(gone, 0, 1))), false);
        g.glow(sx, sy - 120, 150 + 60 * c, M.alpha(0x70FF5A1C, (0.2f + 0.8f * c) * fade), false);
        d.begin(g, sx, sy, U, time, IVORY);
        d.charge = c;
        d.flash = flash * 0.55f;
        d.melt = gone;
        d.at(0, 1.75f + bob, pose[LEAN]);
        float wind = -0.55f;
        for (int i = 0; i < 6; i++) d.rag(1.0f - 0.36f * i, 1.86f, 0.40f - 0.16f * i, 0.90f + 0.10f * M.hash(i), 0.56f, phase * 3.1f + i * 1.7f, 0.22f, wind, 0.42f);
        float gx = pose[GX], gy = pose[GY], an = pose[ANG], kx = pose[KX], ca = M.cos(an) * kx, sa = M.sin(an) * kx;
        boolean bare = thrown;
        float nx = gx - 0.35f * ca, ny = gy - 0.35f * sa, fx = gx + 1.0f * ca, fy = gy + 1.0f * sa;
        if (bare) { // 手空着，张开往前伸，等镰刀回来
            nx = -1.35f;
            ny = 1.7f + 0.1f * M.sin(phase * 5);
            fx = -1.6f;
            fy = 0.9f;
        }
        sleeve(d, -0.55f, 1.72f, fx, fy, 0.5f);
        d.put(Limb.R_RIBS);
        for (int i = 0; i < 4; i++) d.rag(0.85f - 0.40f * i + (i == 3 ? -0.25f : 0), 1.80f - 0.02f * i, 0.30f - 0.20f * i, 0.78f + 0.12f * M.hash(i + 9), i == 2 ? 0.30f : 0.50f, phase * 3.5f + i * 1.9f, 0.20f, wind, i == 2 ? 0.7f : 1);
        d.push();
        d.at(-0.02f, 2.10f, -pose[LEAN] * 0.6f + pose[NOD] + 0.04f * M.sin(phase * 1.9f), 0.96f, 0.96f);
        d.put(Limb.R_HOOD);
        eyeX = d.sx(-0.48f, 0.68f);
        eyeY = d.sy(-0.48f, 0.68f);
        d.pop();
        if (!bare) {
            d.push();
            d.at(gx, gy, an, kx, 1);
            d.put(Limb.R_SCYTHE);
            tipX = d.sx(0.4f, 0.2f);
            tipY = d.sy(0.4f, 0.2f);
            d.pop();
        }
        sleeve(d, 0.60f, 1.70f, nx, ny, 1);
        d.end();
        if (bare) {
            float bx = v.sx(x - off + bladeX, 0), by = v.sy(y - lift + bladeY, 0);
            g.glow(bx, by, 170, 0xA0FF5A20, false);
            for (int i = 0; i < 2; i++) gear.slash(g, bx, by, 128, 100, -spin + i * M.PI + 0.4f, -2.3f, 0xFFFF5A20, 0xFFFFF0D0, 0.7f, 1);
            d.begin(g, bx, by, U * 0.72f, time, IVORY);
            d.charge = 1;
            for (int i = 3; i >= 0; i--) {
                d.push();
                d.at(0, 0, spin * 1.0f - i * 0.30f, 1, 0.80f);
                d.at(-1.6f, 0, 0);
                d.alpha = 1;
                d.put(Limb.R_SCYTHE, 1 - 0.24f * i);
                d.pop();
            }
            d.end();
            tipX = bx;
            tipY = by;
        }
        g.glow(eyeX, eyeY, (12 + 20 * c) * fade, 0xA0FF7A2A, false);
    }

    private final float[] cuff = new float[14];

    private void sleeve(Doll d, float x, float y, float hx, float hy, float shade) {
        float dx = hx - x, dy = hy - y, l = M.hypot(dx, dy) + 1e-4f;
        for (int i = 0; i < 7; i++) {
            float u = i / 6f;
            cuff[i * 2] = x + dx * u * 0.94f;
            cuff[i * 2 + 1] = y + dy * u * 0.94f - 0.42f * M.sin(M.PI * u) + 0.03f * M.sin(phase * 6 - i);
        }
        d.push();
        d.at(hx, hy, (float) Math.atan2(dx, -dy), 0.82f, 0.82f);
        d.at(0, 0.38f, 0);
        d.put(Limb.R_CLAW, shade);
        d.pop();
        d.strip(Limb.RAG, cuff, 7, 0.40f + 0.02f * l, false, shade);
    }

    // ---- 刀光

    private void trail(Gfx g, Gear gear, View v) {
        if (act == LEAP || act == BLINK || act == BOOMER) return;
        float s = t;
        if (act == WHIRL && s > GAP) s -= GAP;
        if (act == WAVE) s = t - beat * BEAT;
        if (s > SWING + 0.26f) return;
        float grow = ease(s / SWING), fade = 1 - M.smooth(SWING * 0.8f, SWING + 0.26f, s), sx = v.sx(x, 0), sy = v.sy(y, 0);
        int a = 0xFFFF4A18, b = 0xFFFFF2D8;
        if (act == THRUST) {
            float yy = sy - 5.0f * U + 40;
            gear.streak(g, sx + 40, yy, sx - 330 * grow, yy, 30 * fade, a, b, fade);
        } else if (act == SLAM || act == WAVE) gear.slash(g, sx - 10, sy - 150, 205, 205, M.PI * 0.62f + 0.2f, -M.PI * 1.35f * grow, a, b, 1, fade);
        else { // 横着抡一圈：压扁了的一大弯
            float yy = sy - (move == HIGH ? 4.7f : 1.75f) * U + 18;
            gear.slash(g, sx - 20, yy, 262, 62, 0.15f, 3.35f * grow, a, b, 1, fade);
        }
    }
}
