package io.github.capsopasme.decay.game;

/**
 * 3D 骨架。局部坐标：x 向前，y 向上，z 朝观众。先在身体系里做前向运动学（长度单位是“骨架单位”），
 * 再绕重心做翻滚 (roll, 绕前向轴)、俯仰 (pitch)、转身 (yaw)，按 {@link #S} 缩放后放进世界，最后斜投影到屏幕。
 */
public final class Rig {
    public static final int PELVIS = 0, WAIST = 1, CHEST = 2, NECK = 3, HEAD = 4,
            SH_N = 5, EL_N = 6, WR_N = 7, HAND_N = 8,
            SH_F = 9, EL_F = 10, WR_F = 11, HAND_F = 12,
            HIP_N = 13, KN_N = 14, AN_N = 15, TOE_N = 16,
            HIP_FAR = 17, KN_F = 18, AN_F = 19, TOE_F = 20,
            COUNT = 21;
    /** 方向向量（单位长度，跟着身体一起转） */
    public static final int TORSO_F = 0, TORSO_U = 1, HEAD_F = 2, HEAD_U = 3, TORSO_R = 4, HIP_F = 5, HIP_U = 6, AXES = 7;

    public static final float PELVIS_H = 112, UPPER_ARM = 36, FOREARM = 34, HAND = 17, THIGH = 56, SHIN = 58, FOOT = 17;
    /** 角色体型：骨架单位到世界单位 */
    public static final float S = 0.76f;
    /** 斜投影系数：近侧的点在屏幕上偏左、偏下 */
    public static final float OBL_X = 0.34f, OBL_Y = 0.13f;

    public final float[] p = new float[COUNT * 3];
    public final float[] ax = new float[AXES * 3];

    /** 此刻的斜投影系数：转身途中从 -OBL_X 过渡到 OBL_X，身子才不会跳一下 */
    public float oblX = OBL_X;
    /** 整个人绕竖轴转了多少（度）：转身时从 180 回到 0。和姿势自己的转向分开，绕的是脚下这一点 */
    public float turn;

    private float cr, sr, cp, sp, cw, sw;

    public void solve(float[] a, float rootX, float rootY) {
        float d = M.DEG;
        float lean = a[Pose.LEAN] * d, bend = a[Pose.BEND] * d, twist = a[Pose.TWIST] * d, head = a[Pose.HEAD] * d;
        // 脊柱分三节：腰胯、胸、颈，弯曲逐节递增
        float hipX = M.sin(lean), hipY = M.cos(lean);
        float midX = M.sin(lean + bend * 0.55f), midY = M.cos(lean + bend * 0.55f);
        float ux = M.sin(lean + bend), uy = M.cos(lean + bend);
        float fx = uy, fy = -ux;
        // 躯干扭转：前向和右向绕脊柱转
        float tc = M.cos(twist), ts = M.sin(twist);
        float tfx = fx * tc, tfy = fy * tc, tfz = ts;
        float rx = -fx * ts, ry = -fy * ts, rz = tc;

        float py = PELVIS_H + a[Pose.PY];
        set(PELVIS, 0, py, 0);
        set(WAIST, hipX * 15, py + hipY * 15, 0);
        set(CHEST, x(WAIST) + midX * 27, y(WAIST) + midY * 27, 0);
        float nx = x(CHEST) + ux * 20, ny = y(CHEST) + uy * 20;
        set(NECK, nx, ny, 0);
        float ha = lean + bend + head;
        float hux = M.sin(ha), huy = M.cos(ha);
        set(HEAD, nx + hux * 16, ny + huy * 16, 0);

        arm(SH_N, nx - ux * 11 + rx * 15 - tfx * 3, ny - uy * 11 + ry * 15 - tfy * 3, rz * 15 - tfz * 3,
                a[Pose.N_SH] * d, a[Pose.N_SA] * d, a[Pose.N_EL] * d, 1);
        arm(SH_F, nx - ux * 11 - rx * 15 - tfx * 3, ny - uy * 11 - ry * 15 - tfy * 3, -rz * 15 - tfz * 3,
                a[Pose.F_SH] * d, a[Pose.F_SA] * d, a[Pose.F_EL] * d, -1);
        leg(HIP_N, 0, py, 8, a[Pose.N_HIP] * d, a[Pose.N_HA] * d, a[Pose.N_KNEE] * d, a[Pose.N_FOOT] * d, 1);
        leg(HIP_FAR, 0, py, -8, a[Pose.F_HIP] * d, a[Pose.F_HA] * d, a[Pose.F_KNEE] * d, a[Pose.F_FOOT] * d, -1);

        axis(TORSO_F, tfx, tfy, tfz);
        axis(TORSO_U, ux, uy, 0);
        axis(HEAD_F, huy * M.cos(twist * 0.4f), -hux * M.cos(twist * 0.4f), M.sin(twist * 0.4f));
        axis(HEAD_U, hux, huy, 0);
        axis(TORSO_R, rx, ry, rz);
        axis(HIP_F, hipY, -hipX, 0);
        axis(HIP_U, hipX, hipY, 0);

        // 整体旋转并放到世界坐标
        float pivX = hipX * 20, pivY = py + hipY * 20;
        cr = M.cos(a[Pose.ROLL] * d);
        sr = M.sin(a[Pose.ROLL] * d);
        cp = M.cos(a[Pose.PITCH] * d);
        sp = M.sin(a[Pose.PITCH] * d);
        cw = M.cos(a[Pose.YAW] * d);
        sw = M.sin(a[Pose.YAW] * d);
        float ct = M.cos(turn * d), st = M.sin(turn * d);
        for (int i = 0; i < COUNT; i++) {
            rotate(p, i * 3, pivX, pivY);
            float x = p[i * 3] + pivX, z = p[i * 3 + 2];
            p[i * 3] = (x * ct - z * st) * S + rootX;
            p[i * 3 + 1] = (p[i * 3 + 1] + pivY) * S + rootY;
            p[i * 3 + 2] = (x * st + z * ct) * S;
        }
        for (int i = 0; i < AXES; i++) {
            rotate(ax, i * 3, 0, 0);
            float x = ax[i * 3], z = ax[i * 3 + 2];
            ax[i * 3] = x * ct - z * st;
            ax[i * 3 + 2] = x * st + z * ct;
        }
    }

    /** 把 (x,y,z) 减去支点后依次做 roll、pitch、yaw，结果相对支点 */
    private void rotate(float[] v, int o, float ox, float oy) {
        float x = v[o] - ox, y = v[o + 1] - oy, z = v[o + 2];
        float y1 = y * cr + z * sr, z1 = -y * sr + z * cr; // roll：头先倒向远侧
        float x2 = x * cp + y1 * sp, y2 = -x * sp + y1 * cp; // pitch：正值顺时针
        v[o] = x2 * cw - z1 * sw;
        v[o + 1] = y2;
        v[o + 2] = x2 * sw + z1 * cw;
    }

    private void set(int j, float x, float y, float z) {
        p[j * 3] = x;
        p[j * 3 + 1] = y;
        p[j * 3 + 2] = z;
    }

    private void axis(int k, float x, float y, float z) {
        ax[k * 3] = x;
        ax[k * 3 + 1] = y;
        ax[k * 3 + 2] = z;
    }

    private void limb(int from, int to, float swing, float abd, float len, int side) {
        float c = M.cos(abd);
        set(to, p[from * 3] + M.sin(swing) * c * len, p[from * 3 + 1] - M.cos(swing) * c * len,
                p[from * 3 + 2] + side * M.sin(abd) * len);
    }

    private void arm(int sh, float x, float y, float z, float swing, float abd, float elbow, int side) {
        set(sh, x, y, z);
        limb(sh, sh + 1, swing, abd, UPPER_ARM, side);
        limb(sh + 1, sh + 2, swing + elbow, abd * 0.75f, FOREARM, side);
        limb(sh + 2, sh + 3, swing + elbow * 1.2f, abd * 0.6f, HAND, side);
    }

    private void leg(int hip, float x, float y, float z, float swing, float abd, float knee, float foot, int side) {
        set(hip, x, y, z);
        limb(hip, hip + 1, swing, abd, THIGH, side);
        limb(hip + 1, hip + 2, swing - knee, abd, SHIN, side);
        limb(hip + 2, hip + 3, swing - knee + 90 * M.DEG - foot, abd * 0.3f, FOOT, side);
    }

    public float x(int j) {
        return p[j * 3];
    }

    public float y(int j) {
        return p[j * 3 + 1];
    }

    public float z(int j) {
        return p[j * 3 + 2];
    }

    public void copyFrom(Rig o) {
        System.arraycopy(o.p, 0, p, 0, p.length);
        System.arraycopy(o.ax, 0, ax, 0, ax.length);
        oblX = o.oblX;
    }
}
