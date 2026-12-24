package io.github.capsopasme.decay.game;

/**
 * 护身死气的烟场：一张跟着角色走的小网格。各关节不断往里“呼”出死气，
 * 烟按上升气流、涡旋噪声和角色速度平流，翻腾、拖尾、消散。
 * 画的时候由 AGSL 着色器放大并做水墨化处理。R 通道是墨烟，G 通道是紫焰。
 */
final class Smoke {
    static final int W = 128, H = 96;
    static final float CELL = 4.4f;

    final Tex tex = new Tex("smoke", W, H, new int[W * H], false);
    private float[] d = new float[W * H], e = new float[W * H], d2 = new float[W * H], e2 = new float[W * H];
    /** 网格左上角的世界坐标（y 向上） */
    float left, top;
    private float lastHx, lastHy;
    private boolean init;

    void follow(float hx, float hy) {
        float nl = hx - W * CELL * 0.66f, nt = hy + H * CELL * 0.62f;
        left = nl;
        top = nt;
        if (!init) {
            init = true;
            lastHx = hx;
            lastHy = hy;
        }
    }

    /** 转身：烟场左右镜像。人不在网格正中，镜像之后还要错开几格 */
    void flip(float hx) {
        float next = hx - W * CELL * 0.66f, k = (-left - next) / CELL; // 新网格第 i 列对应旧网格的 k - i 列
        for (int j = 0; j < H; j++) {
            for (int i = 0; i < W; i++) {
                int o = Math.round(k - i), at = j * W + i;
                boolean in = o >= 0 && o < W;
                d2[at] = in ? d[j * W + o] : 0;
                e2[at] = in ? e[j * W + o] : 0;
            }
        }
        float[] t = d;
        d = d2;
        d2 = t;
        t = e;
        e = e2;
        e2 = t;
        left = next;
    }

    void clear() {
        java.util.Arrays.fill(d, 0);
        java.util.Arrays.fill(e, 0);
        init = false;
    }

    /** 在世界坐标处喷一团 */
    void emit(float wx, float wy, float radius, float dark, float violet) {
        float cx = (wx - left) / CELL, cy = (top - wy) / CELL, r = radius / CELL;
        int x0 = Math.max(1, (int) (cx - r)), x1 = Math.min(W - 2, (int) (cx + r) + 1);
        int y0 = Math.max(1, (int) (cy - r)), y1 = Math.min(H - 2, (int) (cy + r) + 1);
        float inv = 1 / (r * r);
        for (int j = y0; j <= y1; j++) {
            for (int i = x0; i <= x1; i++) {
                float f = 1 - ((i - cx) * (i - cx) + (j - cy) * (j - cy)) * inv;
                if (f <= 0) continue;
                int k = j * W + i;
                d[k] = Math.min(1.4f, d[k] + dark * f);
                e[k] = Math.min(1.2f, e[k] + violet * f);
            }
        }
    }

    /**
     * @param hvx hvy 网格自己（角色）的移动速度，烟相对它向后拖
     * @param wind 环境风（向左为负）
     */
    void step(float dt, float hvx, float hvy, float wind, float time) {
        float bx = (wind * 0.4f - hvx * 0.24f) / CELL * dt;
        float by = (-46 + hvy * 0.36f) / CELL * dt; // 网格 y 向下：死气往上冒
        float swirl = 46f / CELL * dt;
        float keep = (float) Math.exp(-dt * 1.9f), keepE = (float) Math.exp(-dt * 3.0f);
        // 网格跟着角色走，但角色的实际位移已经用 hvx 抵消在平流里
        for (int j = 0; j < H; j++) {
            float a = M.sin(j * 0.21f + time * 1.7f);
            for (int i = 0; i < W; i++) {
                float vx = bx + swirl * (a + 0.7f * M.sin((i + j) * 0.135f - time * 2.3f));
                float vy = by + swirl * (M.cos(i * 0.17f + time * 1.4f) + 0.7f * M.cos((i - j) * 0.115f + time * 2.0f));
                float sx = i - vx, sy = j - vy;
                int k = j * W + i;
                if (sx < 0 || sy < 0 || sx >= W - 1 || sy >= H - 1) {
                    d2[k] = e2[k] = 0;
                    continue;
                }
                int x = (int) sx, y = (int) sy, s = y * W + x;
                float fx = sx - x, fy = sy - y;
                float w00 = (1 - fx) * (1 - fy), w10 = fx * (1 - fy), w01 = (1 - fx) * fy, w11 = fx * fy;
                d2[k] = (d[s] * w00 + d[s + 1] * w10 + d[s + W] * w01 + d[s + W + 1] * w11) * keep;
                e2[k] = (e[s] * w00 + e[s + 1] * w10 + e[s + W] * w01 + e[s + W + 1] * w11) * keepE;
            }
        }
        float[] t = d;
        d = d2;
        d2 = t;
        t = e;
        e = e2;
        e2 = t;
    }

    void upload() {
        int[] px = tex.px;
        for (int k = 0; k < W * H; k++) {
            int i = k % W, j = k / W;
            float edge = M.smooth(0, 6, Math.min(Math.min(i, W - 1 - i), Math.min(j, H - 1 - j)));
            int r = (int) (Math.min(1, d[k]) * edge * 255), g = (int) (Math.min(1, e[k]) * edge * 255);
            px[k] = 0xFF000000 | r << 16 | g << 8;
        }
        tex.version++;
    }
}
