package io.github.capsopasme.decay.game;

/** 素材贴图 + 启动时生成的噪声纹理 */
public final class Assets {
    public interface Loader {
        Tex load(String name);

        /** 这张不用了，后端可以收回去 */
        default void free(Tex t) {
        }
    }

    public final Tex hat, head, torso, forearm, hand, limb;
    /** 立绘上的披风、领巾、靴筒、靴面 */
    public final Tex cape, shawl, shaft, foot;
    /** 三种小怪的图集，部件见 {@link FoeArt} */
    public final Tex shroom, frost, drake;
    /** 「晦」的图集，部件见 {@link BossArt} */
    public final Tex boss;
    /** 「朔」的图集，部件见 {@link ShadeArt} */
    public final Tex shade;
    public final Tex face, ink, brush, noise;
    /** 技能键：一张底盘加八枚浮雕，3 x 3，每格 {@link Arts#KEY} */
    public final Tex keys;
    /** 运行时生成：soft 是两侧柔边的条带（一切细线、光带），dry 是低分辨率的枯笔（细笔触用，大图缩太小会起锯齿），puff 是一团洇开的淡墨 */
    public final Tex soft, dry, puff;

    public Assets(Loader l) {
        this(l, false);
    }

    /** heroOnly：只要主角身上的，敌人和技能键的图一概不读（跑酷用） */
    public Assets(Loader l, boolean heroOnly) {
        hat = solid(l, "hat");
        head = solid(l, "head");
        torso = solid(l, "torso");
        forearm = solid(l, "forearm");
        hand = solid(l, "hand");
        limb = solid(l, "limb");
        cape = solid(l, "cape");
        shawl = solid(l, "shawl");
        shaft = solid(l, "shaft");
        foot = solid(l, "foot");
        shroom = heroOnly ? null : l.load("shroom");
        frost = heroOnly ? null : l.load("frost");
        drake = heroOnly ? null : l.load("drake");
        boss = heroOnly ? null : l.load("boss");
        shade = heroOnly ? null : l.load("shade");
        face = l.load("face");
        ink = l.load("ink");
        brush = heroOnly ? null : l.load("brush");
        keys = l.load("keys"); // 跑酷里的普攻和大招键用的也是它
        noise = makeNoise(256);
        soft = makeSoft();
        dry = makeDry(noise);
        puff = makePuff(128, noise);
    }

    /** 带体积图的部件 */
    private static Tex solid(Loader l, String name) {
        Tex t = l.load(name);
        t.vol = l.load(name + "_v");
        return t;
    }

    private static Tex makeSoft() {
        int w = 64, h = 32;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            float v = Math.abs((y + 0.5f) / h * 2 - 1);
            int a = (int) (255 * M.smooth(1, 0.25f, v));
            for (int x = 0; x < w; x++) px[y * w + x] = a << 24 | 0xFFFFFF;
        }
        return new Tex("soft", w, h, px, false);
    }

    /** 枯笔：起笔饱满，越往收笔越分岔飞白，两缘带毛 */
    private static Tex makeDry(Tex noise) {
        int w = 160, h = 20;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            float v = Math.abs((y + 0.5f) / h * 2 - 1);
            for (int x = 0; x < w; x++) {
                float u = (x + 0.5f) / w;
                int s = noise.px[(y * 23 + 11) % noise.h * noise.w + x * 5 / 4 % noise.w];
                float hair = (s >> 16 & 255) / 255f, edge = (s >> 8 & 255) / 255f;
                float a = M.smooth(1.0f, 0.55f, v + 0.42f * (edge - 0.35f));
                a *= M.smooth(u * u * 0.95f - 0.30f, u * u * 0.95f + 0.12f, hair);
                px[y * w + x] = (int) (255 * M.clamp(a, 0, 1)) << 24 | 0xFFFFFF;
            }
        }
        return new Tex("dry", w, h, px, false);
    }

    /** 一团淡墨：中间薄、边上积着一圈水痕，轮廓被噪声咬得参差 */
    private static Tex makePuff(int n, Tex noise) {
        int[] px = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f) / n * 2 - 1, dy = (y + 0.5f) / n * 2 - 1;
                int s = noise.px[(y * 2 + 31) % noise.h * noise.w + (x * 2 + 77) % noise.w];
                float a = (s >> 16 & 255) / 255f, b = (s >> 8 & 255) / 255f;
                float d = 1 - M.hypot(dx, dy) - 0.62f * a;
                float body = M.smooth(0, 0.34f, d), edge = M.smooth(0.01f, 0.09f, d) * M.smooth(0.26f, 0.09f, d);
                float alpha = M.clamp(body * (0.34f + 0.46f * b) + edge * 0.34f, 0, 1);
                px[y * n + x] = (int) (alpha * 255) << 24 | 0xFFFFFF;
            }
        }
        return new Tex("puff", n, n, px, false);
    }

    /** 可平铺的值噪声，RGB 三个通道互相独立 */
    private static Tex makeNoise(int n) {
        int[] px = new int[n * n];
        float[][] ch = new float[3][n * n];
        Rng rng = new Rng(5);
        for (int c = 0; c < 3; c++) {
            float amp = 0.5f;
            for (int cells = 8; cells <= 64; cells *= 2) {
                float[] g = new float[cells * cells];
                for (int i = 0; i < g.length; i++) g[i] = rng.next();
                for (int y = 0; y < n; y++) {
                    float fy = (float) y * cells / n;
                    int y0 = (int) fy, y1 = (y0 + 1) % cells;
                    float ty = M.smooth(0, 1, fy - y0);
                    for (int x = 0; x < n; x++) {
                        float fx = (float) x * cells / n;
                        int x0 = (int) fx, x1 = (x0 + 1) % cells;
                        float tx = M.smooth(0, 1, fx - x0);
                        ch[c][y * n + x] += amp * M.lerp(M.lerp(g[y0 * cells + x0], g[y0 * cells + x1], tx),
                                M.lerp(g[y1 * cells + x0], g[y1 * cells + x1], tx), ty);
                    }
                }
                amp *= 0.55f;
            }
            // 拉开对比到 0..1
            float lo = 9, hi = -9;
            for (float v : ch[c]) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            for (int i = 0; i < n * n; i++) ch[c][i] = (ch[c][i] - lo) / (hi - lo);
        }
        for (int i = 0; i < n * n; i++) {
            px[i] = 0xFF000000 | (int) (ch[0][i] * 255) << 16 | (int) (ch[1][i] * 255) << 8 | (int) (ch[2][i] * 255);
        }
        return new Tex("noise", n, n, px, true);
    }
}
