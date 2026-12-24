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

    /** 踏云步：长步幅、慢节奏，大部分时间足尖离地，双手后拂 */
    static void run(float phase, float[] out) {
        float s = M.sin(phase), c = M.cos(phase);
        float nKnee = 16 + 74 * M.smooth(0, 1, c), fKnee = 16 + 74 * M.smooth(0, 1, -c);
        float hover = M.sin(phase * 2 - 0.5f);
        float[] p = of(19 + 2 * M.sin(phase * 2), 14 + 6 * s, -13, 3 * hover,
                -4 + 11 * s, 24, 30 + 7 * c, -62 - 9 * s, 34, 10,
                8 + 44 * s, 5, nKnee, 8 + 20 * Math.max(0, -s),
                8 - 44 * s, 5, fKnee, 8 + 20 * Math.max(0, s));
        System.arraycopy(p, 0, out, 0, COUNT);
    }

    void snap(float[] target) {
        System.arraycopy(target, 0, v, 0, COUNT);
        java.util.Arrays.fill(vel, 0);
    }

    /** omega 越大过渡越快 */
    void follow(float[] target, float omega, float dt) {
        for (int i = 0; i < COUNT; i++) {
            // 手比躯干慢半拍，做出拂袖的余势
            float w = i >= N_SH && i <= F_EL ? omega * 0.82f : omega;
            vel[i] += (w * w * (target[i] - v[i]) - 2 * w * vel[i]) * dt;
            v[i] += vel[i] * dt;
        }
    }
}
