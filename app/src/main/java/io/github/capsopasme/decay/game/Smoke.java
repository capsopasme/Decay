package io.github.capsopasme.decay.game;

/**
 * 护身死气的烟场：一张跟着角色走的小网格。各关节不断往里“呼”出死气，
 * 烟按上升气流、涡旋噪声和角色速度平流，翻腾、拖尾、消散。
 * 画的时候由 AGSL 着色器放大并做水墨化处理。R 通道是墨烟，G 通道是紫焰。
 */
final class Smoke {
    static final int W = 128, H = 96;
    static final float CELL = 4.4f;
    private static final float[] EDGE = new float[W * H];

    static {
        for (int j = 0; j < H; j++) {
            int dy = Math.min(j, H - 1 - j);
            for (int i = 0; i < W; i++) {
                EDGE[j * W + i] = M.smooth(0, 6, Math.min(Math.min(i, W - 1 - i), dy));
            }
        }
    }

    final Tex tex = new Tex("smoke", W, H, new int[W * H], false);
    private final byte[] rg = new byte[W * H * 2];
    private final float[] cosI = new float[W], sinI1 = new float[W], cosI1 = new float[W], sinI2 = new float[W], cosI2 = new float[W];
    {
        for (int i = 0; i < W; i++) {
            float a1 = i * 0.135f, a2 = i * 0.115f;
            sinI1[i] = M.sin(a1);
            cosI1[i] = M.cos(a1);
            sinI2[i] = M.sin(a2);
            cosI2[i] = M.cos(a2);
        }
    }
    private float[] d = new float[W * H], e = new float[W * H], d2 = new float[W * H], e2 = new float[W * H];
    /** 网格左上角的世界坐标（y 向上） */
    float left, top;
    /** 上次上传后有像素变化的活跃网格范围（闭区间）；maxX < minX 表示全空 */
    int minX = 0, maxX = -1, minY = 0, maxY = -1;
    private boolean dirty = true;
    private float lastHx, lastHy;
    private boolean init;

    Smoke() {
        tex.rg = rg;
    }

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
        dirty = true;
    }

    void clear() {
        java.util.Arrays.fill(d, 0);
        java.util.Arrays.fill(e, 0);
        init = false;
        dirty = true;
        minX = 0;
        maxX = -1;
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
        dirty = true;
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
        float[] d = this.d, e = this.e, d2 = this.d2, e2 = this.e2, cosI = this.cosI;
        float[] s1 = this.sinI1, c1 = this.cosI1, s2 = this.sinI2, c2 = this.cosI2;
        for (int i = 0; i < W; i++) cosI[i] = M.cos(i * 0.17f + time * 1.4f);
        // 网格跟着角色走，但角色的实际位移已经用 hvx 抵消在平流里
        for (int j = 0; j < H; j++) {
            float a = M.sin(j * 0.21f + time * 1.7f);
            float tj1 = j * 0.135f - time * 2.3f;
            float tj2 = -j * 0.115f + time * 2.0f;
            float sinTj1 = M.sin(tj1), cosTj1 = M.cos(tj1);
            float sinTj2 = M.sin(tj2), cosTj2 = M.cos(tj2);
            int row = j * W;
            for (int i = 0; i < W; i++) {
                float vx = bx + swirl * (a + 0.7f * (s1[i] * cosTj1 + c1[i] * sinTj1));
                float vy = by + swirl * (cosI[i] + 0.7f * (c2[i] * cosTj2 - s2[i] * sinTj2));
                float sx = i - vx, sy = j - vy;
                int k = row + i;
                if (sx < 0 || sy < 0 || sx >= W - 1 || sy >= H - 1) {
                    d2[k] = e2[k] = 0;
                    continue;
                }
                int x = (int) sx, y = (int) sy, s = y * W + x;
                float fx = sx - x, fy = sy - y;
                float ifx = 1 - fx, ify = 1 - fy;
                float w00 = ifx * ify, w10 = fx * ify, w01 = ifx * fy, w11 = fx * fy;
                d2[k] = (d[s] * w00 + d[s + 1] * w10 + d[s + W] * w01 + d[s + W + 1] * w11) * keep;
                e2[k] = (e[s] * w00 + e[s + 1] * w10 + e[s + W] * w01 + e[s + W + 1] * w11) * keepE;
            }
        }
        this.d = d2;
        this.d2 = d;
        this.e = e2;
        this.e2 = e;
        dirty = true;
    }

    void upload() {
        if (!dirty) return;
        dirty = false;
        byte[] rg = this.rg;
        int[] px = rg != null ? null : tex.px;
        float[] d = this.d, e = this.e, edgeArr = EDGE;
        int lx = W, rx = -1, ty = H, by = -1;
        for (int j = 0; j < H; j++) {
            int row = j * W;
            for (int i = 0; i < W; i++) {
                int k = row + i;
                float dk = d[k], ek = e[k];
                if (dk <= 0.008f && ek <= 0.008f) {
                    if (rg != null) {
                        rg[k * 2] = 0;
                        rg[k * 2 + 1] = 0;
                    } else {
                        px[k] = 0xFF000000;
                    }
                    continue;
                }
                float edge = edgeArr[k];
                int r = (int) ((dk > 1 ? 1 : dk) * edge * 255);
                int g = (int) ((ek > 1 ? 1 : ek) * edge * 255);
                if (rg != null) {
                    rg[k * 2] = (byte) r;
                    rg[k * 2 + 1] = (byte) g;
                } else {
                    px[k] = 0xFF000000 | r << 16 | g << 8;
                }
                if (r > 2 || g > 2) {
                    if (i < lx) lx = i;
                    if (i > rx) rx = i;
                    if (j < ty) ty = j;
                    if (j > by) by = j;
                }
            }
        }
        minX = lx;
        maxX = rx;
        minY = ty;
        maxY = by;
        tex.version++;
    }
}
