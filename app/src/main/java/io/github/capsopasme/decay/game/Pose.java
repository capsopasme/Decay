package io.github.capsopasme.decay.game;

/**
 * 姿态 = 一组关节角度（度）加整个人的翻转。动作由 {@link Clip} 里的关键帧给出，
 * 再经临界阻尼弹簧跟随：躯干先动、手慢半拍，任何时候被打断都从当前姿势顺势接过去。
 *
 * 角度约定：SH/HIP 从竖直向下起算，正值向前摆；SA/HA 向体侧张开；EL 前臂向前弯；KNEE 小腿向后折；
 * LEAN 是腰胯的前倾，BEND 是脊柱在此之上再弯多少（正值含胸、负值挺胸反弓）；
 * PITCH 正值在画面里向前翻。
 */
public final class Pose {
    public static final int LEAN = 0, BEND = 1, TWIST = 2, HEAD = 3, PY = 4,
            N_SH = 5, N_SA = 6, N_EL = 7, F_SH = 8, F_SA = 9, F_EL = 10,
            N_HIP = 11, N_HA = 12, N_KNEE = 13, N_FOOT = 14,
            F_HIP = 15, F_HA = 16, F_KNEE = 17, F_FOOT = 18,
            ROLL = 19, PITCH = 20, YAW = 21,
            COUNT = 22;

    public final float[] v = new float[COUNT];
    private final float[] vel = new float[COUNT];

    static float[] of(float lean, float bend, float twist, float head, float py,
                      float nsh, float nsa, float nel, float fsh, float fsa, float fel,
                      float nhip, float nha, float nknee, float nfoot,
                      float fhip, float fha, float fknee, float ffoot) {
        return new float[]{lean, bend, twist, head, py, nsh, nsa, nel, fsh, fsa, fel,
                nhip, nha, nknee, nfoot, fhip, fha, fknee, ffoot, 0, 0, 0};
    }

    /** 同一个姿势，加上整个人的翻转 */
    static float[] turn(float[] p, float roll, float pitch, float yaw) {
        float[] q = p.clone();
        q[ROLL] = roll;
        q[PITCH] = pitch;
        q[YAW] = yaw;
        return q;
    }

    /** 两条腿对调：起跳时哪只脚在后面蹬，就由哪只脚伸直 */
    static void swapLegs(float[] p) {
        for (int i = 0; i < 4; i++) {
            float t = p[N_HIP + i];
            p[N_HIP + i] = p[F_HIP + i];
            p[F_HIP + i] = t;
        }
    }

    // 强者不必张牙舞爪：双手多半负在身后，出手只动一只手，身子几乎不晃；快起、长停、慢收。
    // 下面凡是 (-42, 8, 52) 的手臂都是“负手”。

    // ---------------------------------------------------------------- 站立与腾空

    /** 急停：身子后沉，前脚蹬住往前滑，手仍负着 */
    static final float[] STOP = of(-13, 6, 14, 12, -13, -42, 8, 52, -44, 8, 54, 44, 6, 22, -4, 2, 7, 62, 22);
    /** 转身：已经朝向新的一边，身子还在往后滑，弓步沉住 */
    static final float[] SKID = of(20, 4, 6, -12, -20, -58, 12, 18, -66, 12, 22, 56, 7, 76, 2, -40, 7, 34, 40);
    static final float[] IDLE = of(0, 2, 12, 8, 0, -42, 8, 52, -44, 8, 54, 9, 6, 4, 0, -11, 7, 5, 0);

    /** 跃空：像被风托起来，身形不散，只提一膝 */
    static final float[] LEAP_PUSH = of(24, -2, 8, -20, -4, -62, 12, 16, -70, 14, 18, 42, 5, 58, 26, -30, 5, 4, 56);
    static final float[] LEAP = of(16, -8, 10, -10, 4, -48, 10, 40, -52, 12, 44, 48, 5, 88, 38, -20, 5, 24, 56);
    static final float[] LEAP_FALL = of(14, -4, 10, -8, 0, -46, 16, 34, -52, 18, 38, 30, 6, 36, 18, -20, 6, 44, 44);

    /** 从高处落下：负手，微微俯视，一膝略屈，足尖朝下 */
    static final float[] DESCEND = of(0, -8, 12, 14, 4, -42, 8, 52, -46, 8, 54, 26, 6, 50, 46, -7, 5, 9, 60);
    static final float[] REACH = of(8, -2, 12, 4, 0, -42, 10, 48, -46, 10, 50, 22, 6, 26, 14, -10, 6, 34, 40);

    /** 御风：立在风里，双袖低垂微张 */
    static final float[] GLIDE = of(20, -12, 14, -6, 0, -34, 40, 6, -58, 44, 6, -8, 5, 16, 58, -20, 5, 26, 60);

    // ---------------------------------------------------------------- 下冲、落地、冲刺

    static final float[] WINDUP = of(-2, 8, 8, 18, 6, -42, 8, 52, -44, 8, 54, 46, 5, 84, 44, 14, 5, 40, 54);
    /** 坠星：钉子一样笔直落下，手仍负着 */
    static final float[] DIVE = of(-10, -4, 10, 20, 0, -44, 7, 54, -46, 7, 56, 8, 4, 2, 62, 42, 5, 102, 50);
    static final float[] SLAM = of(12, 8, 12, 4, -20, -42, 9, 50, -46, 9, 52, 34, 8, 48, 2, -20, 8, 40, 18);
    static final float[] SLAM_HOLD = of(5, 4, 12, 12, -7, -42, 8, 52, -46, 8, 54, 18, 7, 22, 2, -14, 7, 20, 6);
    /** 瞬步：人还站着，地方已经换了 */
    static final float[] DASH_IN = of(18, -2, 10, -10, -4, -44, 8, 50, -48, 8, 52, 26, 5, 40, 26, -18, 5, 16, 44);
    static final float[] DASH = of(24, -6, 10, -14, -4, -46, 8, 46, -50, 8, 48, 18, 5, 26, 34, -24, 5, 18, 50);
    /** 瞬影到头：身子往后一沉，前脚把去势刹住 */
    static final float[] ARRIVE = of(-12, 4, 16, 14, -18, -44, 8, 50, -46, 8, 52, 46, 7, 18, -6, -4, 8, 70, 24);
    /** 往后撤：眼睛不离敌人，前手虚按在身前，两脚贴着地滑 */
    static final float[] RETREAT = of(18, 6, -12, -14, -20, 40, 10, 58, -44, 8, 54, 52, 7, 52, 2, -38, 8, 24, 34);
    /** 伏掠：整个人躺低，前腿笔直铲出去，后腿折在身下，一只手拖过地面 */
    static final float[] DUCK = of(24, 26, 10, -24, -58, 18, 12, 40, -62, 14, 18, 82, 7, 96, 2, -10, 8, 104, 40);
    static final float[] SLIDE = of(-74, 16, 22, 32, -88, 42, 12, 34, -58, 20, 8, 85, 5, 3, 12, 100, 10, 150, 16);

    // ---------------------------------------------------------------- 袖刃：近身四段。还是只用一只手，另一只负着

    static final float[] CLAW_WIND = of(6, 4, 36, 2, -6, 60, -14, 100, -44, 8, 54, 26, 6, 46, 8, -20, 6, 34, 30);
    static final float[] CLAW = of(18, -4, -32, -14, -8, 86, 34, 4, -44, 8, 54, 46, 6, 46, 4, -36, 6, 18, 38);
    static final float[] CLAW_END = of(16, -2, -40, -10, -8, 48, 58, 14, -44, 8, 54, 44, 6, 48, 4, -34, 6, 22, 36);
    static final float[] RISE_WIND = of(26, 12, 30, -14, -26, 6, -8, 62, -44, 8, 54, 52, 7, 78, 6, -22, 7, 60, 34);
    static final float[] RISE = of(-6, -14, -24, -10, 6, 152, 18, 4, -46, 8, 52, 28, 6, 26, 26, -30, 6, 8, 54);
    static final float[] RISE_END = of(-3, -10, -16, -4, 2, 128, 30, 22, -45, 8, 53, 26, 6, 30, 22, -26, 6, 14, 48);
    static final float[] LUNGE_WIND = of(10, 6, 46, -2, -16, -56, 10, 104, -44, 8, 54, 34, 6, 66, 8, -14, 6, 48, 34);
    static final float[] LUNGE = of(32, -2, -46, -28, -34, 92, 2, 0, -58, 10, 30, 74, 6, 62, 2, -54, 7, 8, 44);
    static final float[] LUNGE_END = of(24, 0, -30, -20, -26, 82, 6, 18, -50, 9, 42, 64, 6, 62, 2, -46, 7, 16, 40);
    /** 葬月：蓄势时整个人拧紧，出刃时转足一圈，收在一个极低的背身势子里 */
    static final float[] MOON_WIND = of(20, 16, 52, -8, -30, 34, -18, 112, -52, 12, 40, 50, 8, 84, 6, -20, 8, 66, 36);
    static final float[] MOON = of(8, -8, 0, -4, -14, 86, 62, 2, -60, 44, 10, 44, 9, 52, 6, -34, 9, 34, 40);
    static final float[] MOON_END = of(26, 10, -44, -18, -38, -40, 46, 6, -48, 10, 48, 72, 8, 88, 0, -40, 9, 46, 44);

    // ---------------------------------------------------------------- 挨打

    /** 胸口挨了一下，往后仰；背后挨了一下，往前栽 */
    static final float[] FLINCH = of(-24, -12, 18, 26, -8, 40, 34, 34, 22, 38, 30, 34, 7, 16, 0, -10, 8, 44, 26);
    static final float[] STUMBLE = of(36, 18, -12, -20, -16, 34, 26, 40, 48, 26, 30, 52, 7, 60, 4, -30, 8, 22, 40);
    /** 掀飞：四肢都甩在后面 */
    static final float[] FLUNG = of(4, -20, 8, 20, 0, 96, 34, 24, 118, 30, 18, 44, 10, 30, 30, 22, 12, 52, 40);
    static final float[] LYING = of(2, 2, 8, 6, 0, 30, 46, 20, -24, 40, 16, 14, 10, 22, 30, -4, 12, 10, 40);

    // ---------------------------------------------------------------- 崖壁

    /** 单手抠住崖沿，另一只手还负在身后 */
    static final float[] CLING = of(2, -6, 10, 14, 0, 158, 12, 10, -44, 8, 54, 40, 7, 66, -10, 4, 7, 26, 6);

    // ---------------------------------------------------------------- 出手

    /** 一指弹出：只有近侧那只手动 */
    static final float[] FLICK_WIND = of(20, 2, 26, -14, -4, 18, 12, 96, -44, 8, 54, 30, 6, 50, 8, -26, 6, 36, 30);
    static final float[] FLICK = of(22, -2, -14, -16, -4, 90, 6, 2, -44, 8, 54, 34, 6, 46, 6, -30, 6, 22, 38);
    static final float[] FLICK_END = of(20, 0, -8, -14, -4, 78, 8, 14, -44, 8, 54, 32, 6, 48, 6, -28, 6, 26, 36);
    /** 拂袖：远侧那只手平平一拂 */
    static final float[] SWEEP_WIND = of(20, 4, -26, -14, -4, -42, 8, 52, 40, 16, 84, 30, 6, 52, 8, -26, 6, 40, 30);
    static final float[] SWEEP = of(18, -6, 30, -12, -3, -44, 8, 52, 94, 12, 2, 32, 6, 44, 6, -30, 6, 22, 38);
    static final float[] SWEEP_END = of(18, -4, 24, -12, -3, -42, 8, 52, 82, 14, 12, 32, 6, 46, 6, -28, 6, 26, 36);
    /** 竖二指于胸前，众刃悬而不发 */
    static final float[] SEAL = of(8, -4, 10, 6, 0, 36, 10, 104, -44, 8, 54, 30, 6, 52, 14, -20, 6, 30, 36);
    /** 二指向前一点 */
    static final float[] POINT = of(16, -4, -6, -8, -2, 88, 5, 0, -44, 8, 54, 34, 6, 48, 8, -28, 6, 24, 38);
    /** 五指一收，扎在身上的刃尽数炸开 */
    static final float[] CLOSE = of(6, -6, 12, 8, 0, 64, 10, 62, -44, 8, 54, 26, 6, 44, 12, -20, 6, 26, 36);

    static final float[] HAT_WIND = of(8, 2, 20, 14, -2, 118, 20, 74, -44, 8, 54, 28, 6, 46, 8, -24, 6, 32, 32);
    static final float[] HAT_THROW = of(20, -2, -22, -14, -4, 82, 12, 0, -44, 8, 54, 34, 6, 50, 6, -30, 6, 22, 38);
    static final float[] HAT_END = of(14, 0, -14, -8, -2, 62, 14, 16, -44, 8, 54, 30, 6, 46, 6, -26, 6, 26, 36);
    static final float[] CATCH = of(8, 0, 14, 8, -2, 120, 18, 72, -44, 8, 54, 28, 6, 44, 6, -22, 6, 28, 34);

    static final float[] CALL_WIND = of(4, -4, 16, 8, -2, 20, 10, 100, -44, 8, 54, 28, 6, 48, 8, -22, 6, 34, 32);
    static final float[] CALL = of(20, 0, -10, -14, -6, 88, 8, 2, -44, 8, 54, 40, 7, 58, 4, -32, 7, 22, 42);
    static final float[] CALL_END = of(16, 0, -6, -10, -5, 84, 8, 6, -44, 8, 54, 38, 7, 56, 4, -30, 7, 26, 40);

    /** 护身：双臂交在胸前，含胸低头，整个人收成一枚茧，斗篷和死气都裹上来 */
    static final float[] WARD = of(14, 20, 4, 4, -20, 26, -10, 128, 22, -12, 126, 38, 5, 58, 2, 10, 5, 42, 14);
    /** 破势：掌被震开，身子后仰；随后一膝点地 */
    static final float[] SHATTER = of(-24, -14, 20, 26, -4, -30, 52, 30, -60, 46, 24, 38, 8, 40, 10, -14, 8, 40, 20);
    static final float[] KNEEL = of(26, 16, 10, 24, -36, 22, 12, 40, -34, 14, 40, 78, 8, 96, 4, -12, 8, 88, 46);

    /** 莲：竖指凝神，继而一掌按下。人几乎不动，动的是天地 */
    static final float[] LOTUS_GATHER = of(6, 4, 8, 14, 2, 40, 10, 106, -44, 8, 54, 22, 6, 46, 40, -4, 6, 24, 56);
    static final float[] LOTUS_BURST = of(-3, -10, 8, 18, 10, 12, 16, 18, -44, 8, 54, 14, 6, 34, 54, -8, 5, 14, 60);
    static final float[] LOTUS_END = of(0, -6, 10, 12, 4, -20, 12, 34, -44, 8, 54, 16, 6, 30, 40, -10, 6, 18, 48);

    /**
     * 蚀日。双手从身后滑到身侧，合于胸前；一手指天、一手承地；两手各走半圆、上下相易；收成单手剑指立在眉心，
     * 另一只手已经回到身后。然后只伸一指，点出去。之后的拂袖、合指都只用这一只手，人几乎不动。
     */
    static final float[] ULT_RISE = turn(of(0, -4, 10, 4, 6, -30, 16, 34, -32, 16, 36, 20, 6, 42, 50, -5, 5, 16, 58), 0, 0, 6);
    static final float[] RITE_OPEN = turn(of(-2, -8, 2, 8, 8, 24, 46, 30, 20, 46, 32, 20, 6, 42, 50, -5, 5, 16, 58), 0, 0, 14);
    static final float[] RITE_A = turn(of(0, 3, 4, 14, 7, 42, 2, 88, 38, 2, 92, 20, 6, 42, 50, -5, 5, 16, 58), 0, 0, 10);
    static final float[] RITE_B = turn(of(-3, -6, 14, -4, 9, 142, 6, 44, 18, 5, 74, 22, 6, 44, 50, -6, 5, 16, 58), 0, 0, 4);
    static final float[] RITE_TURN = turn(of(-1, -4, -4, 4, 9, 92, 14, 18, 84, 22, 22, 22, 6, 44, 50, -6, 5, 16, 58), 0, 0, 10);
    static final float[] RITE_SWAP = turn(of(-2, -5, -12, 2, 8, 26, 10, 66, 134, 8, 48, 21, 6, 43, 50, -6, 5, 16, 58), 0, 0, 12);
    static final float[] RITE_C = turn(of(0, 3, 8, 16, 7, 52, 2, 122, -44, 8, 54, 20, 6, 42, 50, -5, 5, 16, 58), 0, 0, 4);
    static final float[] ULT_REACH = turn(of(3, -2, -4, 2, 7, 74, 4, 46, -44, 8, 54, 23, 6, 45, 50, -8, 5, 17, 58), 0, 0, 2);
    static final float[] ULT_HALT = turn(of(4, -3, -14, -5, 7, 87, 5, 5, -44, 8, 54, 25, 6, 47, 49, -11, 5, 18, 58), 0, 0, 0);
    static final float[] ULT_STILL = turn(of(-2, -4, 10, 18, 5, 10, 12, 16, -44, 8, 54, 16, 6, 34, 52, -7, 5, 14, 60), 0, 0, 16);
    static final float[] ULT_AIM = turn(of(3, 5, 24, 12, 4, -8, 10, 74, -44, 8, 54, 20, 6, 42, 52, -9, 5, 16, 60), 0, 0, 18);
    static final float[] ULT_CUT = turn(of(-3, -12, -18, -6, 7, 116, 14, 2, -46, 8, 52, 30, 6, 52, 44, -18, 6, 18, 58), 0, 0, -8);
    static final float[] ULT_HOLD = turn(of(-2, -8, -8, 2, 6, 96, 12, 16, -45, 8, 53, 24, 6, 46, 48, -12, 6, 18, 58), 0, 0, -2);
    static final float[] ULT_SHUT = turn(of(0, 3, 12, 20, 5, 48, 4, 98, -44, 8, 54, 20, 6, 42, 50, -6, 5, 16, 58), 0, 0, 6);
    static final float[] ULT_REST = turn(of(0, 2, 14, 24, 2, -42, 8, 52, -44, 8, 54, 14, 6, 26, 52, -8, 5, 14, 58), 0, 0, 12);

    // ---------------------------------------------------------------- 疾走

    /** 一步里脚着地占的比例；其余时间双脚离地或在空中前送 */
    static final float DUTY = 0.18f;
    private static final float HIP_H = 99, PLANT = 32;
    /** 摆动相脚踝的轨迹：{进度, x, 离地高}，首尾由着地相接上 */
    private static final float[][] SWING = {{0, 0, 27}, {0.15f, -72, 38}, {0.36f, -62, 50}, {0.52f, -10, 56},
            {0.66f, 42, 46}, {0.82f, 60, 31}, {1, PLANT, 14}};

    /**
     * 疾走：仍是忍者那样前倾、双臂拖在身后，但上身纹丝不动，步子疏而长，一点地便滑出去老远；
     * 换腿快，腾空时前后腿定住不动，像贴着地飘。脚的落点用 IK 解出来，着地时钉在地上不打滑。
     *
     * @param travel 一次着地期间身体前进的距离（骨架单位）
     * @param dip    重心额外压低多少（落地卸力）
     */
    private static void setPose(float[] out, float lean, float bend, float twist, float head, float py,
                                float nsh, float nsa, float nel, float fsh, float fsa, float fel,
                                float nhip, float nha, float nknee, float nfoot,
                                float fhip, float fha, float fknee, float ffoot) {
        out[0] = lean; out[1] = bend; out[2] = twist; out[3] = head; out[4] = py;
        out[5] = nsh; out[6] = nsa; out[7] = nel; out[8] = fsh; out[9] = fsa; out[10] = fel;
        out[11] = nhip; out[12] = nha; out[13] = nknee; out[14] = nfoot;
        out[15] = fhip; out[16] = fha; out[17] = fknee; out[18] = ffoot;
        out[19] = 0; out[20] = 0; out[21] = 0;
    }

    static void run(float phase, float travel, float dip, float slope, float[] out) {
        float s2 = M.sin(phase * 2 - 0.9f);
        setPose(out, 43, 9, 7, -38, HIP_H - Rig.PELVIS_H - 1.6f * s2 - dip,
                -92, 9, 4, -104, 12, 6, 0, 4, 0, 0, 0, 4, 0, 0);
        float hip = Rig.PELVIS_H + out[PY];
        out[LEAN] += 9 * slope;
        out[HEAD] -= 9 * slope;
        stride(phase / M.TAU, travel, hip, slope, out, N_HIP);
        stride(phase / M.TAU + 0.5f, travel, hip, slope, out, F_HIP);
    }

    static final float WALK_DUTY = 0.60f;

    /** 踱步：负手而行，步子不大，身子不起伏，像在自家院子里走 */
    static void walk(float phase, float travel, float dip, float slope, float[] out) {
        float s = M.sin(phase), s2 = M.sin(phase * 2 + 0.6f);
        setPose(out, 1, 1, 12 + 4 * s, 6, -2.4f - 1.1f * s2 - dip, -42, 8, 52, -44, 8, 54, 0, 5, 0, 0, 0, 5, 0, 0);
        float hip = Rig.PELVIS_H + out[PY];
        for (int leg = N_HIP, k = 0; k < 2; k++, leg = F_HIP) {
            float u = phase / M.TAU + 0.5f * k, x, y, toe;
            u -= (float) Math.floor(u);
            if (u < WALK_DUTY) { // 足跟先着，滚到足尖离地
                float q = u / WALK_DUTY;
                x = travel * (0.54f - q);
                y = 14 + 9 * M.smooth(0.70f, 1, q);
                toe = 90 + 12 * M.smooth(0.16f, 0, q) - 34 * M.smooth(0.66f, 1, q);
            } else {
                float q = (u - WALK_DUTY) / (1 - WALK_DUTY);
                x = travel * (-0.46f + M.smooth(-0.12f, 1.10f, q) * 1.02f);
                y = 14 + 9 * (1 - q) + 13 * M.sin(M.PI * q);
                toe = M.lerp(52, 102, M.smooth(0.1f, 0.95f, q));
            }
            reach(out, leg, x, y - hip + slope * x, toe + (float) Math.atan(slope) / M.DEG);
        }
    }

    private static void stride(float u, float travel, float hip, float slope, float[] out, int leg) {
        u -= (float) Math.floor(u);
        float x, y, toe;
        if (u < DUTY) {
            float s = u / DUTY;
            x = PLANT - travel * s;
            y = 14 + 13 * M.smooth(0.45f, 1, s);
            toe = 90 - 48 * M.smooth(0.42f, 1, s);
        } else {
            float w = (u - DUTY) / (1 - DUTY);
            int k = 0;
            while (k < SWING.length - 2 && w > SWING[k + 1][0]) k++;
            float h = SWING[k + 1][0] - SWING[k][0], f = (w - SWING[k][0]) / h;
            x = hermite(k, 1, f, h, travel);
            y = hermite(k, 2, f, h, travel);
            toe = w < 0.4f ? M.lerp(42, 12, M.smooth(0, 0.35f, w)) : M.lerp(12, 98, M.smooth(0.4f, 0.92f, w));
        }
        reach(out, leg, x, y - hip + slope * x, toe + (float) Math.atan(slope) / M.DEG);
    }

    private static float key(int k, int axis, float travel) {
        return k == 0 && axis == 1 ? PLANT - travel : SWING[k][axis];
    }

    private static float hermite(int k, int axis, float f, float h, float travel) {
        float a = key(k, axis, travel), b = key(k + 1, axis, travel);
        float ma = slope(k, axis, travel) * h, mb = slope(k + 1, axis, travel) * h;
        float f2 = f * f, f3 = f2 * f;
        return a * (2 * f3 - 3 * f2 + 1) + ma * (f3 - 2 * f2 + f) + b * (3 * f2 - 2 * f3) + mb * (f3 - f2);
    }

    private static float slope(int k, int axis, float travel) {
        // 首尾两端的速度和着地相一致，脚离地、落地都没有顿挫
        if (k == 0 || k == SWING.length - 1) return axis == 1 ? -travel * (1 - DUTY) / DUTY * 0.55f : k == 0 ? 60 : -60;
        return (key(k + 1, axis, travel) - key(k - 1, axis, travel)) / (SWING[k + 1][0] - SWING[k - 1][0]);
    }

    /** 两节腿的 IK：让脚踝落在髋关节的 (dx, dy) 处，脚尖朝向 toe（从竖直向下起算，90 为水平向前） */
    static void reach(float[] out, int leg, float dx, float dy, float toe) {
        float t = Rig.THIGH, s = Rig.SHIN;
        float d = M.clamp(M.hypot(dx, dy), 34, t + s - 0.6f);
        float line = (float) Math.atan2(dx, -dy);
        float a = (float) Math.acos(M.clamp((t * t + d * d - s * s) / (2 * t * d), -1, 1));
        float b = (float) Math.acos(M.clamp((s * s + d * d - t * t) / (2 * s * d), -1, 1));
        float swing = (line + a) / M.DEG, knee = (a + b) / M.DEG;
        out[leg] = swing;
        out[leg + 2] = knee;
        out[leg + 3] = swing - knee + 90 - toe;
    }

    // ---------------------------------------------------------------- 跟随

    /** 把姿势前后（近侧、远侧）对调：转过 180 度的那一瞬，看上去和没转时一模一样 */
    void reflect() {
        for (float[] a : new float[][]{v, vel}) {
            for (int i = 0; i < 3; i++) swap(a, N_SH + i, F_SH + i);
            for (int i = 0; i < 4; i++) swap(a, N_HIP + i, F_HIP + i);
            a[TWIST] = -a[TWIST];
            a[ROLL] = -a[ROLL];
            a[YAW] = -a[YAW];
        }
    }

    private static void swap(float[] a, int i, int j) {
        float t = a[i];
        a[i] = a[j];
        a[j] = t;
    }

    void snap(float[] target) {
        System.arraycopy(target, 0, v, 0, COUNT);
        java.util.Arrays.fill(vel, 0);
    }

    /** 换动作时把已经翻过的整圈抹掉：翻过一小半就顺势翻完，刚起翻就收回来 */
    void unwind() {
        for (int i = ROLL; i <= YAW; i++) {
            while (v[i] > 110) v[i] -= 360;
            while (v[i] < -250) v[i] += 360;
        }
    }

    /**
     * @param omega 越大跟得越紧
     * @param spin  翻转通道单独给：空翻要严格照着关键帧转
     */
    void follow(float[] target, float omega, float spin, float dt) {
        for (int i = 0; i < COUNT; i++) {
            // 手比躯干慢半拍，做出拂袖的余势
            float w = i >= ROLL ? spin : i >= N_HIP ? omega * 1.1f : i >= N_SH ? omega * 0.8f : omega;
            vel[i] += (w * w * (target[i] - v[i]) - 2 * w * vel[i]) * dt;
            v[i] += vel[i] * dt;
        }
    }

    /** 把腿直接钉到目标上（跑动时弹簧的滞后会让脚打滑） */
    void lockLegs(float[] target, float k) {
        if (k <= 0) return;
        v[PY] = M.lerp(v[PY], target[PY], k);
        for (int i = N_HIP; i < ROLL; i++) v[i] = M.lerp(v[i], target[i], k);
    }
}
