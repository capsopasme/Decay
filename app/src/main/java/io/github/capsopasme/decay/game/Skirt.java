package io.github.capsopasme.decay.game;

/**
 * 长袍下摆：从腰一圈垂下的布。每个质点被轻轻拉向由双腿方向算出的目标位置
 * （前襟跟前腿、后摆跟后腿），重力、气流和惯性让它在目标附近自然翻飞。
 */
final class Skirt {
    static final int C = 9, R = 7;
    static final float LENGTH = 82 * Rig.S;

    final Verlet v = new Verlet(C * R);
    private final float[] target = new float[C * R * 3];
    private final float[] xy = new float[C * R * 2], uv = new float[C * R * 2];
    private final int[] colors = new int[C * R * 2];
    private final short[] idx = new short[(C - 1) * (R - 1) * 6];
    private final Tex tex;
    private final float seg = LENGTH / (R - 1);

    Skirt(Tex tex) {
        this.tex = tex;
        int n = 0;
        for (int c = 0; c < C; c++) {
            for (int r = 0; r < R; r++) {
                int k = c * R + r;
                uv[k * 2] = 1 + c / (C - 1f) * (tex.w - 3);
                uv[k * 2 + 1] = 1 + r / (R - 1f) * (tex.h - 3);
                if (r + 1 < R) v.link(k, k + 1, seg * 1.06f, 0.9f, true);
                if (r + 2 < R) v.link(k, k + 2, seg * 2, 0.08f, false);
                if (c + 1 < C && r + 1 < R) {
                    short a = (short) k, b = (short) (k + R);
                    idx[n++] = a;
                    idx[n++] = b;
                    idx[n++] = (short) (a + 1);
                    idx[n++] = (short) (a + 1);
                    idx[n++] = b;
                    idx[n++] = (short) (b + 1);
                }
            }
        }
    }

    private float[] dirBack = new float[3], dirFront = new float[3];

    private static void legDir(Rig rig, int hip, int ankle, float[] out) {
        float x = rig.x(ankle) - rig.x(hip), y = rig.y(ankle) - rig.y(hip), z = rig.z(ankle) - rig.z(hip);
        float d = (float) Math.sqrt(x * x + y * y + z * z) + 1e-4f;
        out[0] = x / d;
        out[1] = y / d;
        out[2] = z / d;
    }

    /** sweep：疾行的程度 0..1。前襟被风掀开，露出迈步的腿；后摆向后拖 */
    private void aim(Rig rig, float sweep) {
        float[] ax = rig.ax;
        float fx = ax[Rig.HIP_F * 3], fy = ax[Rig.HIP_F * 3 + 1], fz = ax[Rig.HIP_F * 3 + 2];
        float ux = ax[Rig.HIP_U * 3], uy = ax[Rig.HIP_U * 3 + 1], uz = ax[Rig.HIP_U * 3 + 2];
        legDir(rig, Rig.HIP_N, Rig.AN_N, dirFront);
        legDir(rig, Rig.HIP_FAR, Rig.AN_F, dirBack);
        if (dirFront[0] * fx + dirFront[1] * fy + dirFront[2] * fz < dirBack[0] * fx + dirBack[1] * fy + dirBack[2] * fz) {
            float[] t = dirFront;
            dirFront = dirBack;
            dirBack = t;
        }
        for (int c = 0; c < C; c++) {
            float u = c / (C - 1f);
            float off = (u - 0.52f) * 27 * Rig.S, ring = M.sin(u * M.PI) * 8 * Rig.S;
            float wx = rig.x(Rig.WAIST) + fx * off - ux * 3;
            float wy = rig.y(Rig.WAIST) + fy * off - uy * 3;
            float wz = rig.z(Rig.WAIST) + fz * off - uz * 3 + ring;
            float front = M.smooth(0.35f, 1, u);
            float blend = M.smooth(0.1f, 0.9f, u), flare = (u - 0.55f) * 0.62f - sweep * (0.26f + 0.24f * front);
            float follow = 0.8f - 0.36f * sweep * front;
            float dx = M.lerp(dirBack[0], dirFront[0], blend) * follow - ux * 0.55f + fx * flare;
            float dy = M.lerp(dirBack[1], dirFront[1], blend) * follow - uy * 0.55f + fy * flare;
            float dz = M.lerp(dirBack[2], dirFront[2], blend) * follow - uz * 0.55f + fz * flare;
            float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-4f;
            float len = LENGTH * (0.95f + 0.09f * M.sin(c * 2.4f) + 0.1f * (1 - u)) * (1 - 0.22f * sweep * front);
            for (int r = 0; r < R; r++) {
                float t = r / (R - 1f);
                int k = (c * R + r) * 3;
                target[k] = wx + dx / d * len * t;
                target[k + 1] = wy + dy / d * len * t;
                target[k + 2] = wz + dz / d * len * t;
            }
        }
    }

    void reset(Rig rig) {
        aim(rig, 0);
        for (int i = 0; i < C * R; i++) v.place(i, target[i * 3], target[i * 3 + 1], target[i * 3 + 2]);
    }

    void step(Rig rig, float airX, float airY, float time, float hold, float sweep) {
        aim(rig, sweep);
        for (int c = 0; c < C; c++) {
            int top = c * R;
            v.pin(top, target[top * 3], target[top * 3 + 1], target[top * 3 + 2]);
            for (int r = 1; r < R; r++) {
                int k = top + r, o = k * 3;
                float t = r / (R - 1f);
                float w = M.sin(r * 1.05f - time * 9 + c * 0.7f);
                // 迎风时下摆向后飘，但不至于掀起来露底
                v.integrate(k, airX * 0.55f, airY * 0.6f + 150 * w * t, 0, 3.4f, -380);
                float pull = (0.15f - 0.105f * t) * hold * (1 + 0.5f * (1 - c / (C - 1f)) * 0);
                if (c >= C - 3) pull *= 1.5f; // 前襟贴腿
                v.p[o] += (target[o] - v.p[o]) * pull;
                v.p[o + 1] += (target[o + 1] - v.p[o + 1]) * pull * 1.15f;
                v.p[o + 2] += (target[o + 2] - v.p[o + 2]) * pull;
                // 离目标太远就拽回来，翻滚时不会甩飞
                float ex = v.p[o] - target[o], ey = v.p[o + 1] - target[o + 1];
                float e = M.hypot(ex, ey), lim = 10 + 48 * t;
                if (e > lim) {
                    v.p[o] = target[o] + ex / e * lim;
                    v.p[o + 1] = target[o + 1] + ey / e * lim;
                }
            }
        }
        // 相邻两幅之间不许裂开
        for (int c = 0; c + 1 < C; c++) {
            for (int r = 1; r < R; r++) {
                int a = (c * R + r) * 3, b = a + R * 3;
                float dx = v.p[b] - v.p[a], dy = v.p[b + 1] - v.p[a + 1];
                float d = M.hypot(dx, dy);
                float tx = target[b] - target[a], ty = target[b + 1] - target[a + 1];
                float max = M.hypot(tx, ty) * 1.25f + 5;
                if (d > max) {
                    float k = (d - max) / d * 0.4f;
                    v.p[a] += dx * k;
                    v.p[a + 1] += dy * k;
                    v.p[b] -= dx * k;
                    v.p[b + 1] -= dy * k;
                }
            }
        }
        v.solve(2);
    }

    void draw(Gfx g, View view, Tex noise, float[] ink, int tint) {
        float[] p = v.p;
        for (int k = 0; k < C * R; k++) {
            float z = p[k * 3 + 2];
            xy[k * 2] = view.sx(p[k * 3], z);
            xy[k * 2 + 1] = view.sy(p[k * 3 + 1], z);
        }
        for (int c = 0; c < C; c++) {
            for (int r = 0; r < R; r++) {
                float fold = 0.86f + 0.14f * M.sin(c * 1.9f + r * 0.5f + view.time * 2);
                colors[c * R + r] = M.gray(fold, 1) & 0xFFFFFF & tint | tint & 0xFF000000;
            }
        }
        ink[0] = tex.w;
        ink[1] = tex.h;
        g.shaded(Shaders.INK, ink, noise, tex, xy, uv, colors, C * R, idx, idx.length, false);
    }
}
