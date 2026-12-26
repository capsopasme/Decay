package io.github.capsopasme.decay.game;

/** 皮影戏班里的一个角儿：驴皮刻的，关节用铆钉连着，几根签子提着。边跟着他往右跑，边脸冲着他打 */
final class Puppet {
    /** 武生使长枪，刀马旦使双刀，弓手踩着云远远地射，花脸抡一对大锤，大将背上插四面靠旗 */
    static final int WU = 1, DAO = 2, GONG = 3, HUA = 4, JIANG = 5;
    static final int ENTER = 0, STALK = 1, WIND = 2, SWING = 3, REST = 4, HURT = 5, STUN = 6, AIR = 7, SPIKED = 8, DOWN = 9, FLEE = 10, DEAD = 11;
    /** 招式：直刺、高扫（滑铲躲）、低扫（跳起来躲）、跳劈、砸地（弹不开，只能跳）、放箭 */
    static final int THRUST = 0, HIGH = 1, LOW = 2, CHOP = 3, SLAM = 4, SHOT = 5;

    static final String[] CAUSE = {"", "武生一枪", "刀马旦的双刀", "一支冷箭", "花脸一锤", "大将阵前"};
    static final float[] SIZE = {1, 0.98f, 0.94f, 0.88f, 1.16f, 1.36f};
    static final int[] HEALTH = {1, 6, 6, 2, 10, 6};
    static final float[] POISE = {1, 3, 2, 1, 5, 5};

    int kind, state, move, combo, flags;
    float x, y, vy, rel, t;
    float hp, poise;
    /** 这一招的前摇有多长；歇多久、晕多久 */
    float wind, rest;
    float seed, flash, hold, spin, immune;
    /** 这一招打过了没有、碰着他没有 */
    boolean landed, touched, glinted;
    /** 这一招的运气，机器人拿它决定失不失手 */
    float luck;
    boolean live;
    /** 腿迈到哪儿了 */
    float phase;
    /** 给准星瞄的替身 */
    Thing body;

    /** 关节：腰、头、前臂两节、后臂两节、兵器、前腿两节、后腿两节、蹲多低、整个人转多少（度）。0 朝下，正的朝他那边 */
    static final int LEAN = 0, HEAD = 1, FA = 2, FB = 3, BA = 4, BB = 5, ARM = 6, FL = 7, FK = 8, BL = 9, BK = 10, SINK = 11, TURN = 12, JOINTS = 13;
    final float[] q = new float[JOINTS];
    private final float[] aim = new float[JOINTS];

    float size() {
        return SIZE[kind];
    }

    boolean big() {
        return kind == JIANG;
    }

    void set(int s) {
        state = s;
        t = 0;
    }

    /** 架着、挡得住 */
    boolean guarded() {
        return state == STALK && poise > 0 && kind != GONG;
    }

    boolean fighting() {
        return live && state != DEAD && state != FLEE;
    }

    /** 离打到人还有多久；没在出招就是 9 */
    float due() {
        return state == WIND ? wind - t : 9;
    }

    private static final float[] GUARD = {6, 0, 46, 96, 24, 84, 104, 0, 0, 0, 0, 6, 0};
    private static final float[][] PULL = {
            {-14, 4, 2, 62, -34, 40, 92, 0, 0, 0, 0, 10, 0}, {-18, 2, 150, 200, 120, 190, 232, 0, 0, 0, 0, 4, 0}, {-8, 8, -30, 10, -44, 10, -82, 0, 0, 0, 0, 30, 0},
            {-20, 6, 168, 196, 150, 190, 214, 40, -30, -20, -70, 0, 0}, {-22, 6, 172, 188, 160, 186, 196, 0, 0, 0, 0, -6, 0}, {-4, 0, 92, 92, 100, -70, 92, 8, 0, -14, -6, 2, 0}};
    private static final float[][] BLOW = {
            {26, -6, 92, 92, 30, 70, 91, 0, 0, 0, 0, 14, 0}, {14, -2, 96, 92, 60, 80, 90, 0, 0, 0, 0, 6, 0}, {26, -10, 52, 62, 20, 50, 78, 0, 0, 0, 0, 34, 0},
            {34, -8, 62, 66, 50, 60, 66, 10, -40, -40, -60, 16, 0}, {42, -14, 56, 52, 50, 50, 56, 0, 0, 0, 0, 24, 0}, {4, 0, 92, 92, 60, 40, 92, 8, 0, -14, -6, 2, 0}};
    private static final float[] FLINCH = {-26, -18, 110, 60, -50, 10, 150, 0, 0, 0, 0, 4, 0};
    private static final float[] DAZED = {22, 34, 8, 14, 2, 8, 24, 0, 0, 0, 0, 16, 0};
    private static final float[] FLUNG = {-34, -26, 140, 120, -120, -60, 170, 50, 10, -30, -60, 0, -58};
    private static final float[] FLAT = {0, 10, 150, 160, -20, 0, 160, 10, -10, -10, -30, 0, -88};
    private static final float[] SOAR = {14, -4, 60, 100, -50, -10, 120, 50, -40, -30, -80, 0, 0};

    /** 摆姿势：每种状态一副架子，关节跟着赶过去 */
    void pose(float dt, float speed, boolean leaping) {
        float rate = 14;
        float[] to = GUARD;
        boolean step = true;
        switch (state) {
            case ENTER:
            case FLEE:
                to = SOAR;
                step = false;
                break;
            case WIND:
                to = PULL[move];
                rate = 13;
                step = move != CHOP && move != SHOT;
                break;
            case SWING:
                to = BLOW[move];
                rate = 46;
                step = move != CHOP && move != SHOT;
                break;
            case REST:
                to = BLOW[move];
                rate = 9;
                break;
            case HURT:
                to = FLINCH;
                rate = 30;
                break;
            case STUN:
                to = DAZED;
                break;
            case AIR:
            case DEAD:
                to = FLUNG;
                step = false;
                rate = 16;
                break;
            case SPIKED:
            case DOWN:
                to = FLAT;
                step = false;
                rate = 24;
                break;
            default:
                if (kind == GONG) to = PULL[SHOT];
                if (leaping) {
                    to = SOAR;
                    step = false;
                }
        }
        System.arraycopy(to, 0, aim, 0, JOINTS);
        if (kind == GONG && step) {
            aim[FL] = 6;
            aim[BL] = -12;
        } else if (step) { // 圆场步：碎而快，上身不动
            phase += dt * (15 + speed * 0.006f);
            float s = M.sin(phase), c = M.cos(phase);
            aim[FL] = 6 + 30 * s;
            aim[FK] = aim[FL] - 14 - 34 * Math.max(0, c);
            aim[BL] = -2 - 30 * s;
            aim[BK] = aim[BL] - 14 - 34 * Math.max(0, -c);
            aim[SINK] += 3 * Math.abs(c);
        }
        if (state == STUN) {
            aim[LEAN] += 9 * M.sin(t * 7);
            aim[HEAD] += 14 * M.sin(t * 7 + 1);
        }
        for (int i = 0; i < JOINTS; i++) q[i] = M.approach(q[i], aim[i], i >= FL && i <= BK && step ? 40 : i == BB && move == SHOT && state == SWING ? 60 : rate, dt);
    }
}
