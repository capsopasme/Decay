package io.github.capsopasme.decay.game;

/**
 * 一幅长披风：上、中、下三条质点链。链长固定、链间松弛连接，再给一个很弱的“版型记忆”，
 * 让它像原画那样舒展成宽幅；扭转波沿着长度传下去，翻面时露出偏亮的里衬。
 */
final class Band {
    static final int N = 18, ROWS = 3;

    final Verlet v = new Verlet(N * ROWS);
    private final float[] width = new float[N];
    private final float seg, phase, turb;
    final Tex tex;
    private final float[] xy = new float[N * ROWS * 2], uv = new float[N * ROWS * 2];
    private final int[] colors = new int[N * ROWS * 2];
    private final short[] idx = new short[(N - 1) * (ROWS - 1) * 6];
    private final float shade;

    Band(Tex tex, float length, float w0, float w1, float w2, float phase, float turb, float shade) {
        this.tex = tex;
        this.phase = phase;
        this.turb = turb;
        this.shade = shade;
        seg = length / (N - 1);
        for (int i = 0; i < N; i++) {
            float t = i / (N - 1f);
            width[i] = t < 0.55f ? M.lerp(w0, w1, M.smooth(0, 0.55f, t)) : M.lerp(w1, w2, M.smooth(0.55f, 1, t));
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
                uv[k * 2] = i / (N - 1f) * (tex.w - 1);
                uv[k * 2 + 1] = r / (ROWS - 1f) * (tex.h - 1);
                if (i + 1 < N) v.link(k, k + ROWS, seg, 1, false);
                if (i + 2 < N) v.link(k, k + 2 * ROWS, seg * 2, 0.26f, false); // 抗弯：急转时也是一道弧，不会折成碎片
                if (r + 1 < ROWS) {
                    v.link(k, k + 1, width[i] / 2, 0.22f, true);
                    if (i + 1 < N) {
                        float diag = M.hypot(seg, (width[i] + width[i + 1]) / 4);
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
                v.place(i * ROWS + r, x + dx * seg * i, y + (1 - r) * width[i] / 2 - i * 2, 0);
            }
        }
    }

    /**
     * @param ax anchors：上、中、下三个固定点 (x,y,z)
     * @param dirX 根部出风方向
     */
    void step(float[] anchors, float dirX, float dirY, float airX, float airY, float time, float spread,
              float swirl, float cx, float cy) {
        for (int r = 0; r < ROWS; r++) v.pin(r, anchors[r * 3], anchors[r * 3 + 1], anchors[r * 3 + 2]);
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f);
            float amp = turb * (0.25f + t);
            float w1 = M.sin(i * 0.52f - time * 8.2f + phase), w2 = M.sin(i * 0.23f - time * 4.9f + phase * 2.3f);
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                float ty = amp * (w1 + 0.7f * w2 + 0.25f * M.sin(i * 0.9f - time * 13 + r * 1.7f + phase));
                float tz = amp * 0.45f * M.sin(i * 0.4f - time * 3.7f + phase + r);
                float billow = turb * 0.9f * t * M.sin(i * 0.17f - time * 2.1f + phase * 1.7f);
                float wx = airX + amp * 0.35f * w2, wy = airY + ty + billow, drag = 3.9f, grav = -200;
                if (swirl > 0.01f) { // 翻身时气流绕身成环，把披风卷起来
                    float dx = v.p[k * 3] - cx, dy = v.p[k * 3 + 1] - cy;
                    float rad = M.hypot(dx, dy) + 1;
                    float ring = 44 + 88 * t + (r - 1) * 18 * t;
                    float spin = 10.5f * rad, pullIn = (ring - rad) * 9;
                    wx = M.lerp(wx, dy / rad * spin + dx / rad * pullIn, swirl);
                    wy = M.lerp(wy, -dx / rad * spin + dy / rad * pullIn, swirl);
                    drag = M.lerp(drag, 17, swirl);
                    grav *= 1 - swirl;
                }
                v.integrate(k, wx, wy, tz, drag, grav);
            }
        }
        // 版型记忆
        float[] p = v.p;
        for (int i = 1; i < N; i++) {
            int mid = (i * ROWS + 1) * 3, prev = ((i - 1) * ROWS + 1) * 3;
            float tx = p[mid] - p[prev], ty = p[mid + 1] - p[prev + 1];
            float d = M.hypot(tx, ty) + 1e-4f;
            float nx = ty / d, ny = -tx / d;
            if (i < 3 && nx * -dirY + ny * dirX < 0) { // 根部不许翻面
                nx = -nx;
                ny = -ny;
            }
            float twist = 0.66f + 0.5f * M.cos(i * 0.36f - time * 2.4f + phase);
            float half = width[i] * 0.5f * M.clamp(twist + spread * 0.4f, -0.3f, 1.1f);
            float k = 0.032f + spread * 0.045f;
            for (int r = 0; r < ROWS; r += 2) {
                int o = (i * ROWS + r) * 3;
                float side = r == 0 ? 1 : -1;
                p[o] += (p[mid] + nx * half * side - p[o]) * k;
                p[o + 1] += (p[mid + 1] + ny * half * side - p[o + 1]) * k;
            }
            // 根部顺着身体向后引出，免得糊在身上
            if (i < 5) {
                float g = 0.11f * (5 - i) / 4 * (1 - 0.8f * swirl);
                for (int r = 0; r < ROWS; r++) {
                    int o = (i * ROWS + r) * 3, a = r * 3;
                    p[o] += (anchors[a] + dirX * seg * i - p[o]) * g;
                    p[o + 1] += (anchors[a + 1] + dirY * seg * i - p[o + 1]) * g;
                }
            }
        }
        v.solve(3);
    }

    /** 落到地上的部分铺在地面，不穿下去 */
    void rest(float floor) {
        for (int i = 1; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int o = (i * ROWS + r) * 3 + 1;
                float low = floor + 9 + 7 * (ROWS - 1 - r);
                if (v.p[o] < low) v.p[o] += (low - v.p[o]) * 0.5f;
            }
        }
    }

    private final float[] gas = new float[7];
    private final float[] puffed = new float[N * ROWS * 2];

    private final float[] midX = new float[N], midY = new float[N], soft = new float[N];

    private static void relax(float[] a, float[] tmp) {
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 1; i + 1 < N; i++) tmp[i] = (a[i - 1] + 2 * a[i] + a[i + 1]) * 0.25f;
            System.arraycopy(tmp, 1, a, 1, N - 2);
        }
    }

    /** 气团要有翻涌的余地：网格比质点链宽一圈，扭转时也不让它收成一条线。中线先抹平，急转弯处才不起棱角 */
    private void swell(float[] p) {
        for (int i = 0; i < N; i++) {
            midX[i] = p[(i * ROWS + 1) * 3];
            midY[i] = p[(i * ROWS + 1) * 3 + 1];
        }
        relax(midX, soft);
        relax(midY, soft);
        for (int i = 0; i < N; i++) {
            int a = Math.max(0, i - 2), b = Math.min(N - 1, i + 2);
            float tx = midX[b] - midX[a], ty = midY[b] - midY[a];
            float d = M.hypot(tx, ty) + 1e-4f;
            tx /= d;
            ty /= d;
            float nx = ty, ny = -tx;
            // 弯得越急，那一段就收得越窄，内侧的网格不会交叠
            float squeeze = M.clamp(d / (seg * (b - a)) * 1.25f - 0.15f, 0.35f, 1);
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r, o = k * 3;
                float side = 1 - r; // 上排 1，下排 -1
                float across = ((p[o] - midX[i]) * nx + (p[o + 1] - midY[i]) * ny) * side;
                across = side == 0 ? 0 : M.clamp(across, width[i] * 0.34f, width[i] * 0.62f) * 1.24f * squeeze;
                puffed[k * 2] = midX[i] + nx * across * side;
                puffed[k * 2 + 1] = midY[i] + ny * across * side;
            }
        }
    }

    void draw(Gfx g, View view, Tex noise, int tint, float density, float erode) {
        mesh(g, view, noise, v.p, tint, phase, density, erode, view.time);
    }

    /** 用给定的质点坐标画（残影复用同一套网格） */
    void mesh(Gfx g, View view, Tex noise, float[] p, int tint, float seed, float density, float erode, float time) {
        swell(p);
        for (int k = 0; k < N * ROWS; k++) {
            float z = p[k * 3 + 2];
            xy[k * 2] = view.sx(puffed[k * 2], z);
            xy[k * 2 + 1] = view.sy(puffed[k * 2 + 1], z);
        }
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                // 气团明暗：随长度和时间缓慢起伏
                float fold = 0.86f + 0.14f * M.sin(i * 0.8f - k * 0.02f - time * 5 + phase + r * 2.1f);
                colors[k] = M.mix(0xFF000000, tint, shade * fold) & 0xFFFFFF | tint & 0xFF000000;
            }
        }
        gas[0] = tex.w;
        gas[1] = tex.h;
        gas[2] = time % 64;
        gas[3] = seed;
        gas[4] = density;
        gas[5] = erode;
        gas[6] = 1;
        g.shaded(Shaders.GAS, gas, noise, tex, xy, uv, colors, N * ROWS, idx, idx.length, false);
    }
}
