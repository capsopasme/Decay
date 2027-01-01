package io.github.capsopasme.decay.game;

/**
 * 路上的敌人。位置按“在主角前头多远”来算，跟着他一起往右退，所以每一下出手之前都有足够长的抬手给人看。
 * 模样是画好的部件拼起来再拧一拧，见 {@link Puppet} 和 {@link MobArt}。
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

    /** 幽影：掷蚀球；猪魔：团起来滚；幽鱼：俯冲；戟卫、镰、石狮、碑傀：精英（后两位在 {@link Idol} 里） */
    static final int LAMP = 0, ROLL = 1, KITE = 2, WARDEN = 3, REAPER = 4, LION = 5, STELE = 6, KINDS = 7;
    static final int COME = 0, WIND = 1, GO = 2, REST = 3, LEAVE = 4;
    /** 冲着头来（滑）；冲着脚来（跳）；一跳过不去（翻） */
    static final int HIGH = 0, LOW = 1, TALL = 2;
    /** 精英的招：横扫、劈地、突刺、回旋两扫、跃劈；飞镰去而复返、刃波、隐现 */
    static final int SWEEP = 0, SLAM = 1, THRUST = 2, WHIRL = 3, LEAP = 4, BOOMER = 5, WAVE = 6, BLINK = 7;
    /** 石狮：越过头顶再从背后拨球、滚绣球、吼完一顿、石化砸落；碑傀：两刀犁地、灯焰、立碑、双剑 */
    static final int POUNCE = 8, PLAY = 9, ROAR = 10, DROP = 11, PLOW = 12, WISPS = 13, GRAVES = 14, SHUTTLE = 15;

    int kind, state, hp, most;
    float x, y, off, t, age, seed, flash, hurtAge = 9;
    /** 使的哪一招；冲着哪儿来；还剩几下 */
    int act, move, left;
    boolean live, frozen;
    float hold, lift, heat, tempo = 1, fromOff, fromLift, windFor = 1, goFor = 0.6f;
    int beats, beat;
    float spin;
    /** 身上的火烧得多旺，慢慢跟着抬手走 */
    float glow, gone;

    final Road road;
    final Host host;
    final Rng rng;
    private final Idol idol = new Idol(this);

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
        hp = most = elite() ? 110 + Math.round(60 * this.heat) : 1;
        left = kind == LAMP ? 2 + (heat > 0.4f ? 1 : 0) : elite() ? 7 : 1;
        hold = kind == WARDEN ? 500 : kind == REAPER ? 480 : 610 + rng.range(-20, 50);
        lift = kind == KITE ? 300 : kind == LAMP ? 210 : kind == WARDEN ? 760 : kind == REAPER ? 420 : 0;
        move = rng.next() < 0.5f ? LOW : HIGH;
        act = kind == WARDEN ? LEAP : -1;
        x = h.x + off;
        y = floor(h) + lift;
        System.arraycopy(POSE[kind == REAPER ? R_IDLE : IDLE], 0, pose, 0, PN);
        System.arraycopy(pose, 0, pose0, 0, PN);
        if (kind >= LION) idol.begin();
    }

    /** 测试用：精英只使这一招 */
    static int want = -1;
    private float base;

    float floor(Runner h) {
        float g = road.hill(h.x + off);
        if (g > Road.NONE) base = g;
        return base;
    }

    /** 抬手抬多久。精英再快也留足一秒上下 */
    float wind() {
        return elite() ? windFor : (kind == LAMP ? 0.95f : kind == ROLL ? 0.90f : 0.95f) / tempo;
    }

    /** 精英每一下从抬手到打到人至少这么久 */
    float tell() {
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

    void to(int s) {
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
        else if (kind >= LION) idol.step(dt, h);
        else small(dt, h);
        x = h.x + off;
        y = floor(h) + lift;
        if (off < -720) leave();
    }

    void leave() {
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
                            p.last = Peril.SHADE;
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

    static float ease(float u) {
        u = M.clamp(u, 0, 1);
        return 1 - (1 - u) * (1 - u) * (1 - u);
    }

    void lane(float at, int lane, Runner h) {
        Peril p = host.peril(Peril.BEAM, x, y);
        if (p == null) return;
        p.foe = true;
        p.note = 1; // 看不见的：画的是兵器
        p.wind = at;
        p.last = 0.12f;
        p.low = lane == HIGH ? 58 : -40;
        p.high = lane == HIGH ? 215 : 54;
    }

    Peril quake(float at, boolean tall, Runner h) {
        Peril p = host.peril(Peril.SHOCK, h.x + 265, y);
        if (p == null) return null;
        p.foe = true;
        p.wind = at;
        p.vx = 0;
        p.seed = 265;
        p.note = 1; // 抬手的时候跟着人走
        p.k = tall ? 4.3f : 1.05f;
        return p;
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

    static final float GAP = 1.12f, ROW = 1.30f;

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
        p.foe = true;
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
        return y + (kind == LION ? 120 : kind == STELE ? 175 : kind == WARDEN ? 130 : kind == REAPER ? 110 : kind == ROLL ? 36 : 0);
    }

    float reach() {
        return elite() ? 64 : 42;
    }

    void shift(float dx) {
        idol.shift(dx);
        x += dx;
    }

    // ---------------------------------------------------------------- 模样

    private float phase;

    void draw(Gfx g, Puppet q, View v, Mesh m, Gear gear, float time) {
        if (!live) return;
        float sx = v.sx(x, 0), sy = v.sy(y, 0), c = glow;
        phase = frozen ? 0 : age + seed * 7;
        if (kind >= LION) {
            idol.draw(g, q, v, m, gear, sx, sy);
            return;
        }
        if (!elite()) { // 身后垫一团暗紫，深色的身子在夜里也认得出；要出手了转成暖色
            float my = v.sy(midY(), 0);
            g.glow(sx, my, 118 + 56 * c, M.alpha(0xFF2A0E52, 0.50f), false);
            g.glow(sx, my, 92 + 70 * c, M.alpha(M.mix(0xFF8A5CF0, 0xFFFF6A30, c), (gear.game.scape.here == Biome.GHOST ? 0.46f : 0.25f) + 0.40f * c), true); // 鬼域底色暗，衬亮些
        }
        switch (kind) {
            case LAMP:
                wraith(g, q, sx, sy, c);
                break;
            case ROLL:
                pig(g, q, sx, sy, c);
                break;
            case KITE:
                fish(g, q, sx, sy, c);
                break;
            case WARDEN:
                if (state == GO) trail(g, gear, v);
                knight(g, q, sx, sy, c);
                break;
            default:
                if (state == GO) trail(g, gear, v);
                shade(g, q, v, gear, sx, sy, c);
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

    // ---- 幽影：飘着的黑袍人，掷一颗蚀球

    /** 衣摆：越往下摆得越开 */
    private final Puppet.Warp cloak = q -> {
        float down = Math.max(0, 0.08f - q[1]);
        q[0] += 0.11f * down * M.sin(phase * 5.2f + q[1] * 7) + 0.07f * down * down;
        q[1] += 0.03f * down * M.sin(phase * 7.1f + q[0] * 9);
    };

    private void wraith(Gfx g, Puppet p, float sx, float sy, float c) {
        float u = state == WIND ? M.smooth(0.02f, 0.26f, charge()) : state == REST ? M.smooth(0.22f, 0, t) : 0, k = 170, lean = 0.05f * M.sin(phase * 2.3f) - 0.10f * u;
        p.begin(g, Puppet.WRAITH, sx, sy, k);
        p.outline = 2.6f;
        p.charge = c;
        p.flash = flash * 0.55f;
        if (u < 0.99f) {
            p.push();
            p.at(0, 0, lean + (state == LEAVE ? 0.22f : 0));
            p.alpha = 1 - u * u;
            p.grid(MobArt.W_FLOAT, 6, 12, cloak);
            p.pop();
        }
        if (u > 0.01f) {
            p.push();
            p.at(0.04f, 0, lean * 0.6f, 1.36f, 1.36f);
            p.alpha = 1 - (1 - u) * (1 - u);
            p.grid(MobArt.W_CAST, 8, 7, cloak);
            p.pop();
        }
        p.alpha = 1;
        p.end();
        eyeX = sx + k * M.lerp(-0.20f, -0.28f, u);
        eyeY = sy - k * M.lerp(0.34f, 0.14f, u);
        g.glow(eyeX, eyeY, 17, M.alpha(0xFFB48CFF, 0.85f + 0.15f * M.sin(phase * 9)), true);
        if (u > 0.3f) { // 手上那颗蚀球越攒越大
            float ox = sx - k * 0.45f, oy = sy - k * 0.01f, r = 12 + 26 * charge();
            g.glow(ox, oy, r * 2.6f, M.alpha(0xFF8A4CFF, 0.5f * u), true);
            g.lumen(true);
            g.glow(ox, oy, r * 1.25f, M.alpha(0xFF10041C, u), false);
            g.circle(ox, oy, r * 0.62f, M.alpha(0xFF12061E, u));
            g.lumen(false);
            g.glow(ox - r * 0.3f, oy - r * 0.3f, r * 0.5f, M.alpha(0xFFE8D8FF, 0.8f * u), true);
        }
    }

    // ---- 猪魔：扑扇着破翅膀小跑过来，团成一个肉球滚你

    private final Puppet.Warp drape = q -> {
        float down = Math.max(0, -q[1]);
        q[0] += 0.14f * down * M.sin(phase * 8 + q[1] * 6) + 0.20f * down * down;
    };

    private void pig(Gfx g, Puppet p, float sx, float sy, float c) {
        float curl = state == GO ? 1 : state == WIND ? M.smooth(0.10f, 0.66f, charge()) : 0, k = 92;
        boolean trot = state == COME || state == REST;
        float bob = trot ? Math.abs(M.sin(phase * 7)) * 5 : 0, flap = M.sin(phase * (state == LEAVE ? 16 : 10));
        float cy = sy - M.lerp(90, 50, curl) - bob;
        if (curl > 0.3f) { // 滚起来以后脚下一摊劲风
            g.glow(sx + 8, sy - 6, 62, M.alpha(0xFF6A3CA8, 0.45f * curl), false);
            if (state == GO) for (int i = 0; i < 3; i++) {
                float yy = sy - 14 - i * 24, a = 0.55f - 0.12f * i;
                g.line(sx + 34, yy, sx + 104 + 26 * M.sin(phase * 31 + i * 2), yy, 3.2f - i * 0.6f, M.alpha(0xFFD8C4FF, a));
            }
        }
        float squish = 1 + 0.06f * M.sin(spin * 2) * curl, ball = 1 + 0.22f * curl; // 团起来的时候整个鼓一圈
        p.begin(g, Puppet.PIG, sx, cy, k);
        p.outline = 1.8f;
        p.charge = c;
        p.flash = flash * 0.55f;
        p.at(0, 0, curl > 0.5f ? spin : -0.14f * c + (trot ? 0.05f * M.sin(phase * 7) : 0), squish * ball, (2 - squish) * ball);
        float in = 1 - curl * 0.62f;
        p.push(); // 远翅、远手、斗篷垫在后头
        p.at(M.lerp(0.34f, 0.10f, curl), M.lerp(0.30f, 0.16f, curl), M.lerp(0.22f + 0.42f * flap, -1.25f, curl), M.lerp(1.12f, 0.72f, curl), 1.08f);
        p.put(MobArt.P_WING_R, 0.86f);
        p.pop();
        p.push();
        p.at(M.lerp(-0.34f, -0.12f, curl), M.lerp(0.32f, 0.18f, curl), M.lerp(-0.22f - 0.42f * flap, 1.35f, curl), M.lerp(0.98f, 0.66f, curl), 1.0f);
        p.put(MobArt.P_WING_L, 0.78f);
        p.pop();
        p.push();
        p.at(0.16f, 0.36f, 0, in, in);
        p.grid(MobArt.P_CAPE, 8, 7, drape);
        p.pop();
        p.push();
        p.at(0.40f * in, 0.20f * in, 0.30f + 0.20f * (trot ? M.sin(phase * 7 + 2) : 0) - 0.9f * curl, in, in);
        p.put(MobArt.P_ARM_FAR, 0.80f);
        p.pop();
        p.push(); // 腿：小跑时一颠一颠
        p.at(0.03f, M.lerp(-0.33f, -0.10f, curl), (trot ? 0.09f * M.sin(phase * 14) : 0) + 0.5f * curl, in, in * (1 - (trot ? 0.06f * Math.abs(M.sin(phase * 7)) : 0)));
        p.put(MobArt.P_LEGS, 0.95f);
        p.pop();
        p.put(MobArt.P_TORSO);
        p.push(); // 脑袋：抬手时一低，滚起来缩进肚子
        p.at(M.lerp(-0.05f, -0.16f, curl), M.lerp(0.36f, 0.14f, curl), 0.05f * M.sin(phase * 3.4f) + 0.5f * curl, M.lerp(1.12f, 0.9f, curl), M.lerp(1.12f, 0.9f, curl));
        p.put(MobArt.P_HEAD);
        p.pop();
        p.push();
        p.at(-0.38f * in, 0.14f * in, -0.18f - 0.55f * c * (1 - curl) + 0.16f * (trot ? M.sin(phase * 7) : 0) + 1.0f * curl, in, in);
        p.put(MobArt.P_ARM);
        p.pop();
        p.end();
        eyeX = sx - k * M.lerp(0.34f, 0.2f, curl);
        eyeY = cy - k * M.lerp(0.66f, 0.2f, curl);
        g.glow(eyeX, eyeY, 10, M.alpha(0xFFFF5060, 0.9f * (1 - curl)), true);
    }

    // ---- 幽鱼：在半空游，缩成一团攒劲，再拖着一道紫水扑下来

    /** 鱼尾：越往后甩得越开 */
    private final Puppet.Warp wag = q -> {
        float back = M.smooth(0.05f, 1.05f, q[0]);
        q[1] += 0.13f * back * M.sin(phase * 9 - q[0] * 3.6f) + 0.03f * Math.max(0, -q[1]) * M.sin(phase * 6 + q[0] * 6);
        q[0] += 0.03f * back * M.sin(phase * 9);
    };

    private void fish(Gfx g, Puppet p, float sx, float sy, float c) {
        float k = 126, go = state == GO ? M.smooth(0, 0.12f, t) : 0, coil = state == WIND ? M.smooth(0.04f, 0.34f, charge()) : state == GO ? 1 - go : 0;
        float dive = state == GO ? M.smooth(0, 0.34f, t) * M.smooth(-420, -60, off) : 0;
        float tilt = state == GO ? 0.42f * (1 - dive) - 0.30f * M.smooth(-60, -420, off) : 0.05f * M.sin(phase * 2.1f) - 0.28f * coil;
        p.begin(g, Puppet.FISH, sx, sy, k);
        p.outline = 2.4f;
        p.charge = c;
        p.flash = flash * 0.55f;
        p.at(0, 0, tilt);
        float swim = Math.max(0, 1 - coil - go);
        if (swim > 0.01f) {
            p.alpha = M.smooth(0, 0.6f, swim);
            p.grid(MobArt.F_SWIM, 14, 6, wag);
        }
        if (coil > 0.01f) {
            p.push();
            p.at(-0.02f, 0, 0, 1.45f, 1.45f);
            p.alpha = M.smooth(0, 0.6f, coil);
            p.grid(MobArt.F_CURL, 7, 5, wag);
            p.pop();
        }
        if (go > 0.01f) {
            p.push();
            p.at(0.06f, -0.04f, 0, 1.58f, 1.58f);
            p.alpha = M.smooth(0, 0.6f, go);
            p.put(MobArt.F_LUNGE);
            p.pop();
        }
        p.alpha = 1;
        float cs = M.cos(tilt), sn = M.sin(tilt), ex = M.lerp(-0.20f, -0.34f, go), ey = M.lerp(0.20f, 0.16f, go);
        p.end();
        eyeX = sx + k * (cs * ex - sn * ey);
        eyeY = sy - k * (sn * ex + cs * ey);
        g.glow(eyeX, eyeY, 20, M.alpha(0xFFC8A0FF, 0.9f), true);
        if (go > 0.3f) g.glow(sx + 62, sy + 10, 46, M.alpha(0xFF8A4CFF, 0.5f * go), true);
        else for (int i = 0; i < 4; i++) { // 游动时甩下的几点紫水
            float life = (phase * (0.8f + 0.13f * i) + i * 0.27f) % 1;
            g.glow(sx + 52 + 76 * life, sy + 8 * M.sin(i * 2.4f + phase) + 34 * life * life, 7 * (1 - life), M.alpha(0xFFB080FF, 1 - life), true);
        }
    }

    // ---- 戟卫

    private static final float U = 41;
    /** 脚踝离地多高；腿和胳膊两节各多长 */
    private static final float ANKLE = 0.30f, THIGH = 1.41f, SHIN = 1.31f, UPPER = 0.86f, FORE = 1.52f;

    /** 背上的号旗：旗面一阵阵地鼓 */
    private final Puppet.Warp flag = q -> {
        float out = Math.max(0, q[0] - 0.12f), wave = M.sin(phase * 5 - out * 2.4f + q[1] * 0.8f);
        q[1] += 0.11f * out * wave;
        q[0] += 0.04f * out * M.sin(phase * 3 + q[1] * 1.5f);
        q[2] = out > 0 ? 0.86f + 0.14f * wave : 1;
    };

    private void knight(Gfx g, Puppet p, float sx, float sy, float c) {
        float squat = pose[SQUAT], breath = 0.05f * M.sin(phase * 2.2f), hip = 2.95f - squat + breath, lean = pose[LEAN], air = M.clamp(lift / 220, 0, 1);
        g.glow(sx - 10, sy - 170, 150 + 60 * c, M.alpha(0x50FF5A1C, 0.2f + 0.8f * c), false);
        p.begin(g, Puppet.KNIGHT, sx, sy, U);
        p.charge = c;
        p.flash = flash * 0.55f;
        p.at(0, hip, 0);
        // 戟在哪儿：两只手都握在杆上
        float gx = pose[GX], gy = pose[GY] - 0.2f, an = pose[ANG], kx = pose[KX], ca = M.cos(an) * kx, sa = M.sin(an) * kx, far = act == THRUST ? 0.95f : 1.15f;
        float nx = gx - 0.55f * ca, ny = gy - 0.55f * sa, fx = gx + far * ca, fy = gy + far * sa;
        p.push(); // 背后：号旗和两幅红帔
        p.at(0, 0, lean);
        p.push();
        p.at(0.50f, 0.95f, -0.12f - lean * 0.5f);
        p.grid(PuppetArt.K_BANNER, 8, 9, flag);
        p.pop();
        for (int i = 0; i < 2; i++) drape(p, PuppetArt.K_CLOTH, 0.25f + 0.35f * i, 1.55f - 0.12f * i, 0.55f + 0.20f * i - lean, 0.92f - 0.1f * i, 0.95f, 0.16f, phase + i * 1.9f, 0.75f + 0.25f * i);
        arm(p, -0.42f, 1.40f, fx, fy, 0.55f);
        p.pop();
        // 两条腿：脚钉在地上，一沉膝盖就往前顶；腾空收起来
        float wide = 0.30f * Math.min(1, squat), down = -hip + ANKLE + air * 0.9f;
        leg(p, 0.42f, 0.72f + wide - 0.3f * air, down, 0.60f);
        leg(p, -0.18f, -0.52f - wide + 0.25f * air, down, 1);
        p.push();
        p.at(0, 0, lean);
        p.put(PuppetArt.K_TORSO);
        p.pop();
        p.push();
        p.at(0.02f, 0.20f, lean * 0.5f + 0.02f * M.sin(phase * 2.4f));
        p.at(0, 0, 0, 0.86f, 0.84f - 0.10f * Math.min(1, squat));
        p.put(PuppetArt.K_SKIRT);
        p.pop();
        p.at(0, 0, lean);
        p.push();
        p.at(-0.06f, 1.62f, -lean * 0.7f + pose[NOD] + 0.03f * M.sin(phase * 2.2f + 1));
        p.put(PuppetArt.K_HEAD);
        eyeX = p.sx(-0.47f, 0.45f);
        eyeY = p.sy(-0.47f, 0.45f);
        p.pop();
        p.push();
        p.at(gx, gy, an, Math.abs(kx) < 0.08f ? 0.08f : kx, 1);
        p.put(PuppetArt.K_GLAIVE);
        tipX = p.sx(4.5f, 0);
        tipY = p.sy(4.5f, 0);
        p.pop();
        arm(p, 0.50f, 1.36f, nx, ny, 1);
        p.end();
        g.glow(eyeX, eyeY, 14 + 22 * c, 0xB0FF5A2A, false);
    }

    private void leg(Puppet p, float x, float fx, float fy, float shade) {
        p.reach(x, 0.05f, fx, fy, THIGH, SHIN, -1);
        float kx = p.ex, ky = p.ey, tx = p.hx, ty = p.hy;
        p.bone(PuppetArt.K_THIGH, x, 0.05f, kx, ky, shade, false);
        p.bone(PuppetArt.K_SHIN, kx, ky, tx, ty, shade, false);
    }

    private void arm(Puppet p, float x, float y, float hx, float hy, float shade) {
        p.reach(x, y, hx, hy, UPPER, FORE, -1);
        float ex = p.ex, ey = p.ey, tx = p.hx, ty = p.hy;
        p.bone(PuppetArt.K_UARM, x, y, ex, ey, shade, false);
        p.bone(PuppetArt.K_FARM, ex, ey, tx, ty, shade, false);
        p.push();
        p.at(x + 0.02f, y + 0.05f, 0, 0.92f, 0.92f);
        p.put(PuppetArt.K_PAUL, shade);
        p.pop();
    }

    private final float[] hang = new float[18];

    /** 一幅从 (x,y) 垂下来的布：dir 是垂的方向（0 朝下，正的往右飘），越往下摆得越开 */
    private void drape(Puppet p, int part, float x, float y, float dir, float long_, float wide, float wave, float time, float shade) {
        int n = 9;
        float step = p.height(part) * long_ / (n - 1), px = x, py = y;
        for (int i = 0; i < n; i++) {
            hang[i * 2] = px;
            hang[i * 2 + 1] = py;
            float w = i / (n - 1f), a = dir + wave * (0.2f + w) * M.sin(time * 3.2f - w * 4.2f);
            px += M.sin(a) * step;
            py -= M.cos(a) * step;
        }
        p.strip(part, hang, n, wide, false, shade);
    }

    // ---- 镰

    /** 袍摆：往后飘，越往下摆得越大 */
    private final Puppet.Warp robe = q -> {
        float deep = Math.max(0, -q[1]), wave = M.sin(phase * 3.1f - deep * 1.7f + q[0]);
        q[0] += 0.10f * deep + 0.07f * deep * wave;
        q[2] = 0.90f + 0.10f * wave;
    };

    private void shade(Gfx g, Puppet p, View v, Gear gear, float sx, float sy, float c) {
        float fade = 1 - gone, bob = 0.06f * M.sin(phase * 2.4f), lean = pose[LEAN];
        if (gone > 0.05f) g.glow(sx, sy - 110, 170, M.alpha(0xC0180E30, M.sin(M.PI * M.clamp(gone, 0, 1))), false);
        g.glow(sx, sy - 120, 150 + 60 * c, M.alpha(0x60FF5A1C, (0.15f + 0.85f * c) * fade), false);
        g.glow(sx + 20, sy - 110, 130, M.alpha(0x408A70D8, fade), false); // 垫一层冷光，黑袍在夜里也看得清
        p.begin(g, Puppet.REAPER, sx, sy, U);
        p.charge = c;
        p.flash = flash * 0.55f;
        p.alpha = fade;
        p.at(0, 1.75f + bob, 0);
        for (int i = 0; i < 4; i++) drape(p, i % 2 == 0 ? PuppetArt.R_CLOTH : PuppetArt.R_RIBBON, 0.45f - 0.18f * i, 1.55f - 0.30f * i, 0.95f + 0.16f * i, 0.66f + 0.10f * M.hash(i), 0.85f, 0.22f, phase + i * 1.7f, 0.60f + 0.10f * i);
        p.at(0, 0, lean);
        float gx = pose[GX], gy = pose[GY], an = pose[ANG], kx = pose[KX], ca = M.cos(an) * kx, sa = M.sin(an) * kx;
        boolean bare = thrown;
        float nx = gx - 0.35f * ca, ny = gy - 0.35f * sa, fx = gx + 1.0f * ca, fy = gy + 1.0f * sa;
        if (bare) { // 手空着，张开往前伸，等镰刀回来
            nx = -1.35f;
            ny = 1.7f + 0.1f * M.sin(phase * 5);
            fx = -1.6f;
            fy = 0.9f;
        }
        sleeve(p, -0.45f, 1.62f, fx, fy, bare, 0.62f);
        p.push();
        p.at(0.02f, 0.28f, -lean * 0.5f);
        p.at(0, 0, 0, 0.84f, 0.84f);
        p.grid(PuppetArt.R_SKIRT, 7, 8, robe);
        p.pop();
        p.put(PuppetArt.R_BODY);
        p.push();
        p.at(-0.04f, 2.02f, -lean * 0.6f + pose[NOD] + 0.04f * M.sin(phase * 1.9f));
        p.put(PuppetArt.R_HOOD);
        eyeX = p.sx(-0.48f, 0.68f);
        eyeY = p.sy(-0.48f, 0.68f);
        p.pop();
        if (!bare) {
            p.push();
            p.at(gx, gy, an, Math.abs(kx) < 0.08f ? 0.08f : kx, 1);
            p.put(PuppetArt.R_SCYTHE);
            tipX = p.sx(3.0f, 0.1f);
            tipY = p.sy(3.0f, 0.1f);
            p.pop();
        }
        sleeve(p, 0.50f, 1.62f, nx, ny, bare, 1);
        p.end();
        if (bare) {
            float bx = v.sx(x - off + bladeX, 0), by = v.sy(y - lift + bladeY, 0);
            g.glow(bx, by, 170, 0xA0FF5A20, false);
            for (int i = 0; i < 2; i++) gear.slash(g, bx, by, 128, 100, -spin + i * M.PI + 0.4f, -2.3f, 0xFFFF5A20, 0xFFFFF0D0, 0.7f, 1);
            p.begin(g, Puppet.REAPER, bx, by, U * 0.72f);
            p.charge = 1;
            for (int i = 3; i >= 0; i--) {
                p.push();
                p.at(0, 0, spin * 1.0f - i * 0.30f, 1, 0.80f);
                p.at(-0.4f, 0, 0);
                p.put(PuppetArt.R_SCYTHE, 1, 1 - 0.24f * i);
                p.pop();
            }
            p.end();
            tipX = bx;
            tipY = by;
        }
        g.glow(eyeX, eyeY, (12 + 20 * c) * fade, 0xC0FF6A2A, false);
    }

    private final float[] cuff = new float[14];

    private void sleeve(Puppet p, float x, float y, float hx, float hy, boolean bare, float shade) {
        float dx = hx - x, dy = hy - y, l = M.hypot(dx, dy) + 1e-4f;
        for (int i = 0; i < 7; i++) {
            float u = i / 6f;
            cuff[i * 2] = x + dx * u * 0.92f;
            cuff[i * 2 + 1] = y + dy * u * 0.92f - 0.34f * M.sin(M.PI * u) + 0.03f * M.sin(phase * 6 - i);
        }
        drape(p, PuppetArt.R_RIBBON, cuff[6], cuff[7], 0.55f, 0.42f, 0.9f, 0.25f, phase * 1.2f + x, shade * 0.9f); // 肘上垂下来的一截
        p.strip(PuppetArt.R_SLEEVE, cuff, 7, 0.62f, false, shade);
        if (bare) p.bone(PuppetArt.R_OPEN, hx, hy, hx + dx / l, hy + dy / l - 0.3f, shade, false);
        else {
            p.push();
            p.at(hx, hy, 0);
            p.put(PuppetArt.R_GRIP, shade);
            p.pop();
        }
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
