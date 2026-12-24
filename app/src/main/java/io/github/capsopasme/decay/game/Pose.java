package io.github.capsopasme.decay.game;

/**
 * 姿态 = 一组关节角度（度）。动作之间用临界阻尼弹簧过渡，每个关节都有自己的惯性和余势，
 * 这是“优雅”的主要来源：没有任何一处是瞬间跳变的。
 *
 * 角度约定：SH/HIP 从竖直向下起算，正值向前摆；SA/HA 向体侧张开；EL 前臂向前弯；KNEE 小腿向后折。
 */
public final class Pose {
    public static final int LEAN = 0, TWIST = 1, HEAD = 2, PY = 3,
            N_SH = 4, N_SA = 5, N_EL = 6, F_SH = 7, F_SA = 8, F_EL = 9,
            N_HIP = 10, N_HA = 11, N_KNEE = 12, N_FOOT = 13,
            F_HIP = 14, F_HA = 15, F_KNEE = 16, F_FOOT = 17,
            COUNT = 18;

    public final float[] v = new float[COUNT];
    private final float[] vel = new float[COUNT];

    static float[] of(float lean, float twist, float head, float py,
                      float nsh, float nsa, float nel, float fsh, float fsa, float fel,
                      float nhip, float nha, float nknee, float nfoot,
                      float fhip, float fha, float fknee, float ffoot) {
        return new float[]{lean, twist, head, py, nsh, nsa, nel, fsh, fsa, fel,
                nhip, nha, nknee, nfoot, fhip, fha, fknee, ffoot};
    }

    /** 立姿：和原画一样，重心靠后、前手微张 */
    static final float[] IDLE = of(3, 14, 6, 0, 22, 16, 20, -10, 12, 10, 16, 7, 7, 0, -15, 7, 9, 0);
    static final float[] JUMP = of(-5, 20, 6, 0, 74, 34, 34, -72, 46, 12, 66, 8, 108, 24, -20, 8, 32, 40);
    static final float[] FALL = of(7, 14, -2, 0, 34, 68, 22, -34, 72, 16, 34, 9, 56, 10, -18, 10, 34, 34);
    static final float[] FLIP = of(10, 12, -8, 0, 36, 84, 18, -24, 42, 98, 78, 18, 108, 34, -26, 32, 20, 48);
    static final float[] GLIDE = of(46, 16, -32, 0, -14, 82, 6, -30, 84, 4, -22, 8, 22, 42, -40, 8, 32, 46);
    static final float[] WINDUP = of(30, 6, 4, 0, 52, 26, 96, 30, 30, 90, 92, 8, 130, 10, 76, 8, 138, 20);
    static final float[] DIVE = of(-20, 18, 20, 0, -128, 34, 14, -104, 42, 10, 50, 6, 0, 26, 36, 10, 118, 40);
    static final float[] LAND = of(34, 18, -22, -44, 26, 30, 12, -76, 56, 14, 92, 12, 112, 0, -24, 10, 104, 44);
    static final float[] SOFT = of(20, 16, -12, -20, 2, 34, 22, -44, 36, 16, 36, 8, 58, 0, -14, 8, 52, 10);
    static final float[] DASH = of(52, 6, -38, -14, -98, 20, 6, -78, 24, 8, 62, 6, 86, 10, -54, 8, 14, 44);
    static final float[] SLIDE = of(-34, 26, 34, -58, -58, 44, 16, 52, 34, 40, 84, 10, 4, 6, 44, 14, 118, 30);

    // ---- 招式：先蓄后发，靠弹簧的余势带出拂袖
    static final float[] CUT1_WIND = of(12, 46, -6, -12, -46, 72, 62, 44, 30, 62, 28, 8, 62, 6, -26, 8, 40, 30);
    static final float[] CUT1 = of(30, -36, -14, -16, 96, 16, 2, -76, 42, 8, 44, 8, 58, 0, -30, 9, 24, 40);
    static final float[] CUT2_WIND = of(38, -36, -20, -22, -6, 8, 50, -46, 40, 30, 46, 8, 80, 6, -20, 8, 56, 24);
    static final float[] CUT2 = of(-8, 40, 4, -6, 156, 40, 4, -58, 56, 14, 30, 8, 38, 10, -28, 9, 20, 40);
    static final float[] SPIN_WIND = of(26, 44, -12, -18, 58, 88, 56, -54, 86, 44, 34, 10, 72, 6, -20, 10, 60, 24);
    static final float[] SPIN = of(8, 0, -4, -6, 88, 88, 0, -88, 88, 0, 34, 12, 66, 30, -12, 8, 14, 46);
    static final float[] HAT_WIND = of(-6, 44, 8, -8, 136, 46, 112, -28, 36, 40, 22, 8, 44, 4, -24, 8, 30, 30);
    static final float[] HAT_THROW = of(26, -30, -14, -16, 94, 26, 2, -84, 40, 6, 42, 8, 56, 0, -30, 9, 24, 40);
    static final float[] CALL_WIND = of(-8, 8, 0, -12, -24, 34, 96, -34, 36, 92, 26, 12, 56, 4, -24, 12, 44, 28);
    static final float[] CALL = of(24, 4, -10, -20, 94, 10, 2, 76, 22, 12, 46, 14, 68, 0, -34, 14, 26, 40);
    static final float[] LOTUS_RAISE = of(-12, 14, 14, 2, 172, 20, 26, 150, 34, 30, 34, 8, 90, 30, -8, 8, 46, 44);
    static final float[] LOTUS_PLANT = of(42, 14, -26, -48, 34, 24, 4, -96, 62, 10, 94, 14, 112, 0, -26, 12, 106, 44);
    static final float[] ULT_RISE = of(-6, 16, 16, 4, 44, 72, 22, -42, 74, 16, 16, 8, 34, 42, -10, 8, 44, 48);
    static final float[] ULT_SPREAD = of(-14, 10, 22, 4, 152, 64, 8, -142, 66, 8, 20, 10, 44, 46, -14, 10, 30, 52);
    static final float[] ULT_CUT = of(32, -38, -10, 0, 104, 18, 0, -108, 44, 6, 52, 10, 74, 30, -38, 10, 34, 50);

    /** 碎疾步：身子前倾、重心压低，步子小而密；上身几乎不晃，两袖拖在身后 */
    static void run(float phase, float[] out) {
        float s = M.sin(phase), c = M.cos(phase);
        float nKnee = 32 + 62 * M.smooth(-0.15f, 1, c), fKnee = 32 + 62 * M.smooth(-0.15f, 1, -c);
        float[] p = of(37 + 1.2f * M.sin(phase * 2), 12 + 4 * s, -24, -15 + 1.6f * Math.abs(s),
                -56 + 5 * s, 26, 18 + 4 * c, -68 - 5 * s, 34, 8,
                22 + 32 * s, 5, nKnee, 14 + 16 * Math.max(0, -s),
                22 - 32 * s, 5, fKnee, 14 + 16 * Math.max(0, s));
        System.arraycopy(p, 0, out, 0, COUNT);
    }

    void snap(float[] target) {
        System.arraycopy(target, 0, v, 0, COUNT);
        java.util.Arrays.fill(vel, 0);
    }

    /** omega 越大过渡越快；腿单独给，碎步频率高，慢了就跟不上 */
    void follow(float[] target, float omega, float legOmega, float dt) {
        for (int i = 0; i < COUNT; i++) {
            // 手比躯干慢半拍，做出拂袖的余势
            float w = i >= N_HIP ? legOmega : i >= N_SH ? omega * 0.82f : omega;
            vel[i] += (w * w * (target[i] - v[i]) - 2 * w * vel[i]) * dt;
            v[i] += vel[i] * dt;
        }
    }
}
