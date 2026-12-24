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
    /** 掠地：沉身一弓步，袖子拖在后面 */
    static final float[] SLIDE = of(40, 16, 14, -32, -52, -74, 14, 6, -44, 8, 54, 88, 7, 70, 4, -34, 8, 62, 46);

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

    /** 莲：竖指凝神，继而一掌按下。人几乎不动，动的是天地 */
    static final float[] LOTUS_GATHER = of(6, 4, 8, 14, 2, 40, 10, 106, -44, 8, 54, 22, 6, 46, 40, -4, 6, 24, 56);
    static final float[] LOTUS_BURST = of(-3, -10, 8, 18, 10, 12, 16, 18, -44, 8, 54, 14, 6, 34, 54, -8, 5, 14, 60);
    static final float[] LOTUS_END = of(0, -6, 10, 12, 4, -20, 12, 34, -44, 8, 54, 16, 6, 30, 40, -10, 6, 18, 48);

    /** 蚀日。凌空负手升起，双手当胸连结三印，单掌前推，一指划过，握拳，最后仍是负手 */
    static final float[] ULT_RISE = of(0, -4, 10, 0, 6, -42, 8, 52, -44, 8, 54, 20, 6, 42, 50, -5, 5, 16, 58);
    static final float[] RITE_A = of(0, 4, 4, 15, 6, 40, 1, 92, 34, 1, 96, 20, 6, 42, 50, -5, 5, 16, 58);
    static final float[] RITE_B = of(-2, 2, 6, 10, 6, 62, 2, 102, 50, 1, 116, 20, 6, 42, 50, -5, 5, 16, 58);
    static final float[] RITE_C = of(0, 6, 8, 18, 6, 50, 1, 122, 24, 4, 82, 20, 6, 42, 50, -5, 5, 16, 58);
    static final float[] ULT_HALT = of(5, -4, -12, -6, 8, 86, 6, 4, -44, 8, 54, 26, 6, 48, 48, -12, 5, 18, 58);
    static final float[] ULT_AIM = of(-2, -8, 14, 4, 8, 118, 8, 34, -44, 8, 54, 20, 6, 42, 52, -9, 5, 16, 60);
    static final float[] ULT_CUT = of(8, -4, -16, -4, 4, 58, 10, 0, -46, 8, 52, 30, 6, 52, 44, -18, 6, 18, 58);
    static final float[] ULT_SHUT = of(0, 5, 12, 22, 4, 34, 6, 96, -44, 8, 54, 20, 6, 42, 50, -6, 5, 16, 58);
    static final float[] ULT_REST = of(0, 4, 14, 24, 2, -42, 8, 52, -44, 8, 54, 14, 6, 26, 52, -8, 5, 14, 58);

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
    static void run(float phase, float travel, float dip, float[] out) {
        float s2 = M.sin(phase * 2 - 0.9f);
        float[] p = of(43, 9, 7, -38, HIP_H - Rig.PELVIS_H - 1.6f * s2 - dip,
                -92, 9, 4, -104, 12, 6, 0, 4, 0, 0, 0, 4, 0, 0);
        System.arraycopy(p, 0, out, 0, COUNT);
        float hip = Rig.PELVIS_H + out[PY];
        stride(phase / M.TAU, travel, hip, out, N_HIP);
        stride(phase / M.TAU + 0.5f, travel, hip, out, F_HIP);
    }

    private static void stride(float u, float travel, float hip, float[] out, int leg) {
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
        reach(out, leg, x, y - hip, toe);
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
