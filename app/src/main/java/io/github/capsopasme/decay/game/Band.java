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
    private final short[] front = new short[(N - 1) * (ROWS - 1) * 6], back = new short[(N - 1) * (ROWS - 1) * 6];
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
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                uv[k * 2] = i / (N - 1f) * (tex.w - 1);
                uv[k * 2 + 1] = r / (ROWS - 1f) * (tex.h - 1);
                if (i + 1 < N) v.link(k, k + ROWS, seg, 1, false);
                if (i + 2 < N) v.link(k, k + 2 * ROWS, seg * 2, 0.10f, false);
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
                float wx = airX + amp * 0.35f * w2, wy = airY + ty, drag = 4.6f, grav = -430;
                if (swirl > 0.01f) { // 翻身时气流绕身成环，把披风卷起来
                    float dx = v.p[k * 3] - cx, dy = v.p[k * 3 + 1] - cy;
                    float rad = M.hypot(dx, dy) + 1;
                    float ring = 46 + 108 * t + (r - 1) * 20 * t;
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
            float k = 0.045f + spread * 0.04f;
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

    void draw(Gfx g, View view, int tint) {
        float[] p = v.p;
        for (int k = 0; k < N * ROWS; k++) {
            float z = p[k * 3 + 2];
            xy[k * 2] = view.sx(p[k * 3], z);
            xy[k * 2 + 1] = view.sy(p[k * 3 + 1], z);
        }
        int nf = 0, nb = 0;
        for (int i = 0; i + 1 < N; i++) {
            for (int r = 0; r + 1 < ROWS; r++) {
                int a = i * ROWS + r, b = a + ROWS, c = a + 1, d = b + 1;
                // 沿长度方向与横向的叉积符号 = 正反面
                float ux = xy[b * 2] - xy[a * 2], uy = xy[b * 2 + 1] - xy[a * 2 + 1];
                float wx = xy[c * 2] - xy[a * 2], wy = xy[c * 2 + 1] - xy[a * 2 + 1];
                boolean face = ux * wy - uy * wx <= 0;
                short[] idx = face ? front : back;
                int o = face ? nf : nb;
                idx[o] = (short) a;
                idx[o + 1] = (short) b;
                idx[o + 2] = (short) c;
                idx[o + 3] = (short) c;
                idx[o + 4] = (short) b;
                idx[o + 5] = (short) d;
                if (face) nf += 6;
                else nb += 6;
            }
        }
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                // 褶皱明暗：随长度和时间缓慢起伏
                float fold = 0.86f + 0.14f * M.sin(i * 0.8f - k * 0.02f - view.time * 5 + phase + r * 2.1f);
                colors[k] = M.mix(0xFF000000, tint, shade * fold);
            }
        }
        if (nf > 0) g.tris(tex, xy, uv, colors, N * ROWS, front, nf, 0, false);
        if (nb > 0) g.tris(tex, xy, uv, colors, N * ROWS, back, nb, 0xFF1C0A34, false);
    }
}
