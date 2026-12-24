package io.github.capsopasme.decay.game;

/** 素材贴图 + 启动时生成的噪声纹理 */
public final class Assets {
    public interface Loader {
        Tex load(String name);
    }

    public final Tex hat, head, torso, forearm, hand, boot, sleeve, skirt, cloth, limb;
    public final Tex capeA, capeB, capeC, ribbon, face, ink, brush, noise;

    public Assets(Loader l) {
        hat = l.load("hat");
        head = l.load("head");
        torso = l.load("torso");
        forearm = l.load("forearm");
        hand = l.load("hand");
        boot = l.load("boot");
        sleeve = l.load("sleeve");
        skirt = l.load("skirt");
        cloth = l.load("cloth");
        limb = l.load("limb");
        capeA = l.load("cape_a");
        capeB = l.load("cape_b");
        capeC = l.load("cape_c");
        ribbon = l.load("ribbon");
        face = l.load("face");
        ink = l.load("ink");
        brush = l.load("brush");
        noise = makeNoise(256);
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
