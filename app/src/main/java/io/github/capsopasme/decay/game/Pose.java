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

    // ---------------------------------------------------------------- 站立与腾空

    static final float[] IDLE = of(2, 2, 14, 4, 0, 18, 16, 18, -14, 14, 12, 15, 7, 7, 0, -15, 7, 9, 0);

    /** 跃空：忍者式大跨步。前膝提到胸口，后腿蹬成一条直线，双臂仍甩在身后 */
    static final float[] LEAP_PUSH = of(34, -6, 6, -28, -6, -104, 18, 6, -92, 22, 8, 92, 5, 112, 26, -46, 5, 6, 58);
    static final float[] LEAP = of(40, -10, 8, -30, 4, -112, 26, 4, -98, 32, 6, 84, 6, 122, 34, -62, 6, 26, 62);
    static final float[] LEAP_FALL = of(26, -4, 8, -20, 0, -76, 46, 10, -66, 52, 12, 54, 6, 44, 6, -34, 7, 74, 48);

    /** 从高处落下：身子舒展，前膝微提，后腿垂直，双袖向上张开 */
    static final float[] DESCEND = of(6, -16, 14, 2, 4, -128, 40, 8, -150, 46, 8, 62, 9, 96, 34, -12, 7, 14, 56);
    /** 高处落地前收势 */
    static final float[] REACH = of(18, 2, 12, -12, 0, -92, 56, 10, -100, 58, 10, 46, 8, 38, 2, -16, 8, 48, 36);

    static final float[] GLIDE = of(60, -14, 16, -36, 0, -104, 44, 2, -124, 48, 4, -44, 7, 26, 58, -58, 7, 14, 62);

    // ---------------------------------------------------------------- 下冲、落地、冲刺

    static final float[] WINDUP = of(18, 34, 6, -6, 8, 66, 24, 88, 44, 28, 92, 104, 8, 134, 24, 88, 8, 140, 28);
    static final float[] DIVE = of(-26, -8, 12, 22, 0, -150, 26, 6, -128, 34, 8, 44, 5, 0, 34, 66, 8, 134, 40);
    static final float[] SLAM = of(38, 22, 20, -34, -54, 40, 26, 6, -120, 48, 8, 98, 14, 116, 0, -34, 12, 98, 50);
    static final float[] SLAM_HOLD = of(34, 20, 18, -38, -50, 32, 28, 10, -112, 50, 10, 95, 14, 114, 0, -32, 12, 98, 50);
    /** 瞬步：整个人压成一支箭 */
    static final float[] DASH_IN = of(58, 6, 6, -40, -20, -106, 14, 4, -98, 16, 4, 92, 5, 116, 18, -40, 5, 20, 58);
    static final float[] DASH = of(70, 2, 8, -48, -26, -92, 10, 0, -86, 14, 0, 70, 6, 84, 20, -72, 6, 4, 62);
    static final float[] SLIDE = of(-30, 14, 22, 18, -62, -74, 40, 12, 46, 40, 34, 86, 9, 8, 4, 52, 13, 126, 30);

    // ---------------------------------------------------------------- 崖壁

    /** 贴壁下滑：一手一脚抠住崖面 */
    static final float[] CLING = of(8, -10, 10, 14, 0, 150, 18, 14, 96, 22, 60, 74, 12, 118, -8, 8, 10, 52, -14);

    // ---------------------------------------------------------------- 招式的关键姿势

    static final float[] CUT1_WIND = of(20, 8, 50, -16, -14, -64, 64, 54, 40, 34, 70, 36, 8, 66, 6, -30, 8, 44, 30);
    static final float[] CUT1_HIT = of(38, 4, -42, -24, -20, 98, 12, 0, -92, 36, 6, 56, 9, 64, 0, -44, 9, 18, 44);
    static final float[] CUT1_END = of(34, 8, -54, -22, -18, 128, 26, 26, -98, 40, 10, 50, 9, 60, 0, -40, 9, 22, 42);
    static final float[] CUT2_WIND = of(46, 12, -44, -30, -26, -20, 10, 44, -60, 44, 30, 52, 8, 88, 6, -24, 8, 60, 24);
    static final float[] CUT2_HIT = of(6, -20, 34, 2, -4, 138, 26, 0, -74, 52, 8, 36, 8, 40, 10, -40, 9, 10, 46);
    static final float[] CUT2_END = of(-2, -26, 48, 10, -2, 176, 44, 12, -66, 60, 12, 32, 8, 42, 12, -36, 9, 14, 48);
    static final float[] SPIN_WIND = of(36, 18, 48, -26, -26, 70, 30, 70, -40, 34, 70, 44, 11, 84, 6, -28, 11, 68, 26);
    static final float[] SPIN_HIT = of(18, -10, 0, -10, -2, 98, 26, 0, -102, 26, 0, 62, 10, 92, 34, -40, 9, 10, 54);
    static final float[] SPIN_END = of(28, 2, -20, -20, -14, 74, 24, 6, -118, 28, 6, 52, 10, 66, 8, -42, 9, 20, 46);

    static final float[] HAT_WIND = of(4, -18, 52, 0, -10, 152, 48, 104, -36, 40, 44, 30, 9, 54, 6, -34, 9, 28, 38);
    static final float[] HAT_THROW = of(42, 6, -38, -28, -22, 88, 18, 0, -108, 36, 4, 62, 9, 72, 0, -48, 9, 14, 48);
    static final float[] HAT_END = of(34, 8, -48, -22, -18, 60, 30, 20, -102, 40, 6, 54, 9, 64, 0, -42, 9, 20, 44);
    static final float[] CATCH = of(18, -6, 20, -14, -8, 142, 34, 62, -84, 34, 10, 40, 8, 58, 6, -34, 8, 28, 38);

    static final float[] CALL_WIND = of(-4, -14, 6, 8, -14, -52, 36, 98, -62, 38, 92, 34, 12, 70, 4, -30, 12, 52, 30);
    static final float[] CALL = of(40, 8, 2, -30, -26, 96, 8, 0, 82, 16, 4, 62, 14, 78, 0, -48, 13, 18, 48);
    static final float[] CALL_END = of(34, 10, 2, -26, -24, 90, 14, 10, 74, 22, 14, 58, 14, 76, 0, -44, 13, 24, 46);

    /** 莲：合掌收气，再向八方震开 */
    static final float[] LOTUS_GATHER = of(20, 30, 0, -22, -34, 58, 16, 96, 52, 18, 100, 76, 16, 118, 6, 34, 16, 122, 20);
    static final float[] LOTUS_BURST = of(-8, -28, 6, 20, 8, -112, 26, 2, 116, 26, 2, 58, 12, 96, 40, -30, 12, 30, 56);
    static final float[] LOTUS_END = of(8, -12, 8, 0, -4, -82, 32, 8, 76, 34, 12, 38, 12, 54, 16, -24, 12, 26, 44);

    static final float[] ULT_GATHER = of(16, 34, 0, -14, 6, 40, 22, 104, 34, 24, 108, 78, 10, 124, 34, 52, 10, 118, 40);
    static final float[] ULT_SPREAD = of(-8, -28, 6, 26, 4, -134, 28, 4, 136, 28, 4, 34, 9, 62, 46, -14, 9, 22, 58);
    static final float[] ULT_RAISE = of(-16, -22, 40, 18, 4, 188, 26, 18, -60, 50, 20, 44, 9, 80, 44, -26, 9, 30, 58);
    static final float[] ULT_CUT = of(46, 10, -46, -22, 0, 74, 14, 0, -128, 40, 4, 66, 10, 92, 34, -54, 10, 22, 58);

    // ---------------------------------------------------------------- 疾走

    /** 一步里脚着地占的比例；其余时间双脚离地或在空中前送 */
    static final float DUTY = 0.27f;
    private static final float HIP_H = 95, PLANT = 30;
    /** 摆动相脚踝的轨迹：{进度, x, 离地高}，首尾由着地相接上 */
    private static final float[][] SWING = {{0, 0, 27}, {0.14f, -68, 50}, {0.36f, -48, 78}, {0.56f, 6, 74},
            {0.74f, 56, 60}, {0.90f, 60, 36}, {1, PLANT, 14}};

    /**
     * 忍者疾走：上身压到近乎水平、抬头直视前方，双臂绷直甩在身后，两腿大步交替。
     * 脚的落点用 IK 解出来，着地时钉在地上不打滑。
     *
     * @param travel 一次着地期间身体前进的距离（骨架单位）
     * @param dip    重心额外压低多少（落地卸力）
     */
    static void run(float phase, float travel, float dip, float[] out) {
        float s = M.sin(phase), s2 = M.sin(phase * 2 - 0.9f);
        float[] p = of(54 + 1.5f * s2, 13, 7 * s, -52 - 1.2f * s2, HIP_H - Rig.PELVIS_H - 4 * s2 - dip,
                -117 + 3.5f * s, 11, 2 + 2 * s2, -128 - 3.5f * s, 15, 2 - 2 * s2,
                0, 5, 0, 0, 0, 5, 0, 0);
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
