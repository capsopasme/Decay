package io.github.capsopasme.decay.game;

/**
 * 大氅：一整幅凝成实体的死气。质点网格给出走势，着色器给出褶皱、光泽和梢头的化气。
 *
 * 动静全看 {@link #stir}：平息时只有一道道缓慢的长波，收得窄、边缘干净；出手的一瞬猛然铺开、
 * 边缘化气，随后自己慢慢敛回去。所有波动用累加的时钟推进，快慢切换时不会跳。
 */
final class Mantle {
    static final int N = 22, ROWS = 5;
    private static final int MID = ROWS / 2;

    final Verlet v = new Verlet(N * ROWS);
    private final float[] width = new float[N];
    private final float seg, phase, turb, tongues;
    private final float[] xy = new float[N * ROWS * 2], uv = new float[N * ROWS * 2];
    private final int[] colors = new int[N * ROWS];
    private final short[] idx = new short[(N - 1) * (ROWS - 1) * 6];

    /** 0 平息，1 激荡 */
    float stir;
    /** 横向张开的程度，1 为版型本来的宽度 */
    float open = 0.8f;
    private float slow, quick, flow;

    Mantle(float length, float w0, float w1, float w2, float phase, float turb, float tongues) {
        this.phase = phase;
        this.turb = turb;
        this.tongues = tongues;
        seg = length / (N - 1);
        for (int i = 0; i < N; i++) {
            float t = i / (N - 1f);
            width[i] = t < 0.6f ? M.lerp(w0, w1, M.smooth(0, 0.6f, t)) : M.lerp(w1, w2, M.smooth(0.6f, 1, t));
        }
        for (int i = 0, n = 0; i + 1 < N; i++) {
            for (int r = 0; r + 1 < ROWS; r++) {
                int a = i * ROWS + r, c = a + ROWS;
                short[] q = {(short) a, (short) c, (short) (a + 1), (short) (a + 1), (short) c, (short) (c + 1)};
                System.arraycopy(q, 0, idx, n, 6);
                n += 6;
            }
        }
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                uv[k * 2] = i / (N - 1f) * Soul.CLOTH_W;
                uv[k * 2 + 1] = r / (ROWS - 1f) * Soul.CLOTH_H;
                if (i + 1 < N) v.link(k, k + ROWS, seg, 1, false);
                if (i + 2 < N) v.link(k, k + 2 * ROWS, seg * 2, 0.34f, false); // 抗弯：急转时也是一道弧
                if (i + 4 < N) v.link(k, k + 4 * ROWS, seg * 4, 0.05f, false);
                if (r + 1 < ROWS) {
                    v.link(k, k + 1, width[i] * 1.3f / (ROWS - 1), 0.25f, true);
                    if (i + 1 < N) {
                        float diag = M.hypot(seg, width[i] * 1.3f / (ROWS - 1));
                        v.link(k, k + ROWS + 1, diag, 0.12f, true);
                        v.link(k + 1, k + ROWS, diag, 0.12f, true);
                    }
                }
            }
        }
    }

    void reset(float x, float y, float dx) {
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                v.place(i * ROWS + r, x + dx * seg * i, y + (0.5f - r / (ROWS - 1f)) * width[i] - i * 2, 0);
            }
        }
    }

    /**
     * @param a 上、中、下三个固定点 (x,y,z)
     * @param dirX 根部出风方向
     */
    void step(float[] a, float dirX, float dirY, float airX, float airY, float swirl, float cx, float cy) {
        float dt = Verlet.H;
        slow += dt * M.lerp(1.5f, 4.6f, stir);
        quick += dt * M.lerp(2.6f, 9.5f, stir);
        flow += dt * M.lerp(0.55f, 3.4f, stir);
        for (int r = 0; r < ROWS; r++) {
            float k = r / (ROWS - 1f) * 2;
            int o = k < 1 ? 0 : 3;
            float f = k < 1 ? k : k - 1;
            v.pin(r, M.lerp(a[o], a[o + 3], f), M.lerp(a[o + 1], a[o + 4], f), M.lerp(a[o + 2], a[o + 5], f));
        }
        float calm = 1 - stir;
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f), amp = turb * (0.12f + 0.88f * t) * M.lerp(0.30f, 1, stir);
            float w1 = M.sin(i * 0.24f - slow + phase), w2 = M.sin(i * M.lerp(0.36f, 0.62f, stir) - quick + phase * 2.3f);
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                float ty = amp * (w1 + (0.25f + 0.55f * stir) * w2);
                float tz = amp * 0.5f * M.sin(i * 0.3f - slow * 0.8f + phase + r * 0.8f);
                float wx = airX + amp * 0.25f * stir * w2, wy = airY + ty, drag = 3.9f + 1.6f * calm, grav = -200;
                if (swirl > 0.01f) { // 翻身时气流绕身成环，把大氅裹起来
                    float dx = v.p[k * 3] - cx, dy = v.p[k * 3 + 1] - cy;
                    float rad = M.hypot(dx, dy) + 1;
                    float ring = 30 + 62 * t + (r - MID) * 9 * t;
                    float spin = 10.5f * rad, pullIn = (ring - rad) * 9;
                    wx = M.lerp(wx, dy / rad * spin + dx / rad * pullIn, swirl);
                    wy = M.lerp(wy, -dx / rad * spin + dy / rad * pullIn, swirl);
                    drag = M.lerp(drag, 17, swirl);
                    grav *= 1 - swirl;
                }
                v.integrate(k, wx, wy, tz, drag, grav);
            }
        }
        shape(a, dirX, dirY, swirl);
        v.solve(3);
    }

    /** 版型记忆：把每一段横向撑到该有的宽度，根部顺着身体引出去 */
    private void shape(float[] a, float dirX, float dirY, float swirl) {
        float[] p = v.p;
        for (int i = 1; i < N; i++) {
            int mid = (i * ROWS + MID) * 3, prev = ((i - 1) * ROWS + MID) * 3;
            float tx = p[mid] - p[prev], ty = p[mid + 1] - p[prev + 1], d = M.hypot(tx, ty) + 1e-4f;
            float nx = ty / d, ny = -tx / d;
            if (i < 3 && nx * -dirY + ny * dirX < 0) { // 根部不许翻面
                nx = -nx;
                ny = -ny;
            }
            float twist = 0.90f + 0.20f * M.cos(i * 0.26f - slow * 0.7f + phase) * (0.5f + stir);
            float full = width[i] * M.clamp(twist * open, 0.25f, 1.4f), k = 0.055f;
            for (int r = 0; r < ROWS; r++) {
                if (r == MID) continue;
                int o = (i * ROWS + r) * 3;
                float side = 0.5f - r / (ROWS - 1f);
                p[o] += (p[mid] + nx * full * side - p[o]) * k;
                p[o + 1] += (p[mid + 1] + ny * full * side - p[o + 1]) * k;
            }
            if (i < 6) {
                float g = 0.12f * (6 - i) / 5 * (1 - 0.8f * swirl);
                for (int r = 0; r < ROWS; r++) {
                    int o = (i * ROWS + r) * 3, b = r * 3;
                    p[o] += (p[b] + dirX * seg * i - p[o]) * g;
                    p[o + 1] += (p[b + 1] + dirY * seg * i - p[o + 1]) * g;
                }
            }
        }
    }

    /** 落到地上的部分铺在地面，不穿下去 */
    void rest(float floor) {
        for (int i = 1; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int o = (i * ROWS + r) * 3 + 1;
                float low = floor + 7 + 4 * (ROWS - 1 - r);
                if (v.p[o] < low) v.p[o] += (low - v.p[o]) * 0.5f;
            }
        }
    }

    /** 把整幅往某个方向猛推一把：出招、起跳时的那一下抖开 */
    void gust(float x, float y) {
        float[] q = v.q;
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f), k = Verlet.H * (float) Math.sin(Math.PI * Math.min(1, t * 1.15f));
            for (int r = 0; r < ROWS; r++) {
                int o = (i * ROWS + r) * 3;
                q[o] -= x * k;
                q[o + 1] -= y * k;
            }
        }
    }

    private final float[] midX = new float[N], midY = new float[N], soft = new float[N];

    private static void relax(float[] a, float[] tmp) {
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 1; i + 1 < N; i++) tmp[i] = (a[i - 1] + 2 * a[i] + a[i + 1]) * 0.25f;
            System.arraycopy(tmp, 1, a, 1, N - 2);
        }
    }

    void draw(Gfx g, View view, Tex noise, Soul soul, int tint) {
        mesh(g, view, noise, soul, v.p, tint, stir);
    }

    /** 用给定的质点坐标画（残影复用同一套网格） */
    void mesh(Gfx g, View view, Tex noise, Soul soul, float[] p, int tint, float loose) {
        for (int i = 0; i < N; i++) {
            midX[i] = p[(i * ROWS + MID) * 3];
            midY[i] = p[(i * ROWS + MID) * 3 + 1];
        }
        relax(midX, soft); // 中线抹平，急转弯处才不起棱角
        relax(midY, soft);
        for (int i = 0; i < N; i++) {
            int a = Math.max(0, i - 2), b = Math.min(N - 1, i + 2);
            float tx = midX[b] - midX[a], ty = midY[b] - midY[a], d = M.hypot(tx, ty) + 1e-4f;
            float nx = ty / d, ny = -tx / d;
            // 弯得越急，那一段收得越窄，内侧的网格不会交叠
            float squeeze = M.clamp(d / (seg * (b - a)) * 1.25f - 0.15f, 0.35f, 1);
            // 这一段布面朝哪：由上下两缘的前后错位看出来，迎光亮、背光沉
            int top = i * ROWS * 3, low = (i * ROWS + ROWS - 1) * 3;
            float az = (p[top + 2] - p[low + 2]) / (width[i] + 1), face = M.clamp(0.80f + 0.42f * (nx * 0.55f + ny * 0.62f) + az * 0.8f, 0.5f, 1.12f);
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r, o = k * 3;
                float side = 0.5f - r / (ROWS - 1f), full = width[i] * 1.28f * squeeze;
                float across = (p[o] - midX[i]) * nx + (p[o + 1] - midY[i]) * ny;
                across = side == 0 ? 0 : side > 0 ? M.clamp(across * 1.28f, full * side * 0.5f, full * side * 1.35f)
                        : M.clamp(across * 1.28f, full * side * 1.35f, full * side * 0.5f);
                float z = p[o + 2];
                xy[k * 2] = view.sx(midX[i] + nx * across, z);
                xy[k * 2 + 1] = view.sy(midY[i] + ny * across, z);
                colors[k] = M.mix(0xFF000000, tint, Math.min(1, face)) & 0xFFFFFF | tint & 0xFF000000;
            }
        }
        int q = (N * 2 / 3 * ROWS + MID) * 2, w = MID * 2, t0 = N / 2 * ROWS * 2, t1 = (N / 2 * ROWS + ROWS - 1) * 2;
        soul.drape(g, noise, flow, phase, loose, tongues, xy[q] - xy[w], xy[q + 1] - xy[w + 1],
                xy[t1] - xy[t0], xy[t1 + 1] - xy[t0 + 1], xy, uv, colors, N * ROWS, idx, idx.length);
    }
}
