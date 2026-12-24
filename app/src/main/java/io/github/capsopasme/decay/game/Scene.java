package io.github.capsopasme.decay.game;

/** 水墨远景与断崖 */
final class Scene {
    private static final int RIDGE = 110;
    private final Assets as;
    private final float[] skyU = new float[9];
    /** 镜头会倾斜，四边都要多画一圈 */
    private static final float PAD = 90;
    private final float[] ridge = new float[(RIDGE + 3) * 2];
    private final Batch batch = new Batch();

    Scene(Assets as) {
        this.as = as;
    }

    /** 残日（蚀日时是黑轮）在画面上的位置和大小 */
    float sunX, sunY, sunSize = 1;
    /** 蚀日的黑轮翻成惨白的程度 */
    float sunLit;

    void sky(Gfx g, View v, float w, float h, float eclipse) {
        skyU[0] = w;
        skyU[1] = h;
        skyU[2] = v.time % 256;
        skyU[3] = v.camX % 40000;
        skyU[4] = sunX;
        skyU[5] = sunY;
        skyU[6] = eclipse;
        skyU[7] = sunSize;
        skyU[8] = sunLit;
        g.effect(Shaders.SKY, -PAD, -PAD, w + PAD, h + PAD, skyU, as.noise, null);
        night = eclipse;
        mountains(g, v, w, h, 0.08f, 356, 190, 300, dusk(0xFFB9B4C4, 0xFF2A2338), dusk(0x00C9C6D0, 0x00342C44), 3);
        mountains(g, v, w, h, 0.17f, 436, 150, 230, dusk(0xFF8A839C, 0xFF1E182A), dusk(0x00B4B0BE, 0x002C2438), 11);
        mist(g, v, w, 468, 0.22f, dusk(0x99EDEAE4, 0x50443660));
        mountains(g, v, w, h, 0.34f, 540, 130, 170, dusk(0xFF5B5470, 0xFF130F1C), dusk(0x00A6A2B2, 0x00221C2E), 29);
        mist(g, v, w, 586, 0.5f, dusk(0xAAE6E3E0, 0x5A3C3056));
    }

    /** 天黑下来的程度；远山、雾、石头都跟着沉下去，日轮不受影响 */
    private float night;

    private int dusk(int day, int dark) {
        return M.mix(day, dark, night);
    }

    private void mountains(Gfx g, View v, float w, float h, float par, float base, float amp, float period,
                           int top, int bottom, int seed) {
        float off = v.camX * par;
        float step = (w + PAD * 2 + 20) / RIDGE;
        float first = (float) Math.floor(off / step) * step;
        float lift = v.camY * par * 0.6f + 380 * par * sunLit; // 日轮点燃时群山沉下去，把整轮月让给人
        float min = h;
        for (int i = 0; i <= RIDGE; i++) {
            float wx = first + i * step;
            float n = M.noise(wx / period + seed), n2 = M.noise(wx / (period * 0.31f) + seed * 3);
            float peak = n * n * 1.25f + n2 * 0.28f;
            float y = base - peak * amp + lift + M.noise(wx / 23f + seed) * 9;
            ridge[i * 2] = wx - off - PAD;
            ridge[i * 2 + 1] = y;
            min = Math.min(min, y);
        }
        int k = (RIDGE + 1) * 2;
        ridge[k] = w + PAD;
        ridge[k + 1] = h + PAD;
        ridge[k + 2] = -PAD;
        ridge[k + 3] = h + PAD;
        g.polyGrad(ridge, RIDGE + 3, min, top, base + 62 + lift, bottom);
    }

    private void mist(Gfx g, View v, float w, float y, float par, int color) {
        float span = w + 700;
        for (int i = 0; i < 5; i++) {
            float x = ((i * 397 - v.camX * par - v.time * (8 + i * 3)) % span + span) % span - 350;
            float yy = y + 18 * M.sin(i * 2.1f + v.time * 0.3f) + v.camY * par * 0.5f;
            g.save();
            g.translate(x, yy);
            g.affine(1, 0, 0, 0.17f, 0, 0);
            g.glow(0, 0, 290, color, false);
            g.restore();
        }
    }

    void platforms(Gfx g, View v, World world, float w, float h, Hero hero) {
        for (World.Platform p : world.list) {
            float l = v.sx(p.x0, 0), r = v.sx(p.x1, 0);
            if (r < -360 || l > w + 460) continue;
            float t = v.sy(p.top, 0);
            rock(g, p, l, r, t, p.ledge ? 74 : Math.max(120, h - t + 230));
            grass(g, v, p, l, r, t, hero);
        }
    }

    private final float[] rockU = new float[4], rockXy = new float[8], rockUv = new float[8];
    private final int[] rockC = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    /** 一块墨石：石质由着色器给，顶沿再压一笔浓墨 */
    private void rock(Gfx g, World.Platform p, float l, float r, float t, float depth) {
        float w = r - l;
        for (int i = 0; i < 4; i++) {
            boolean left = i < 2, top = i % 2 == 0;
            rockXy[i * 2] = left ? l : r;
            rockXy[i * 2 + 1] = top ? t : t + depth;
            rockUv[i * 2] = left ? 0 : w;
            rockUv[i * 2 + 1] = top ? 0 : depth;
        }
        rockU[0] = w;
        rockU[1] = depth;
        rockU[2] = p.seed % 97;
        rockU[3] = p.ledge ? 1 : 0;
        java.util.Arrays.fill(rockC, M.gray(1 - 0.62f * night, 1));
        g.shaded(Shaders.ROCK, rockU, as.noise, null, null, rockXy, rockUv, rockC, 4, QUAD, 6, false);
        batch.begin(g, as.soft, false);
        int n = Math.min(60, (int) (w / 46) + 1);
        float x0 = l - 2, y0 = t + 2;
        for (int i = 1; i <= n; i++) {
            float x1 = M.lerp(l - 2, r + 2, i / (float) n), y1 = t + 1 + 2.4f * M.hash(p.seed + i * 7);
            float a = 3.0f + 3.4f * M.hash(p.seed + i * 13), b = 3.0f + 3.4f * M.hash(p.seed + i * 13 + 13);
            batch.line(x0 - 1, y0, x1 + 1, y1, a, b, 0xFF0C0912, 0xFF0C0912);
            x0 = x1;
            y0 = y1;
        }
        batch.end();
    }

    /** 草叶随风，人掠过时被带得伏倒 */
    private void grass(Gfx g, View v, World.Platform p, float l, float r, float t, Hero hero) {
        batch.begin(g, as.soft, false);
        int tufts = (int) ((r - l) / 64);
        float hx = v.sx(hero.x, 0), near = 1 - M.clamp((hero.y - p.top) / 120, 0, 1);
        float gust = M.clamp(hero.vx / 900, 0, 2) * near;
        for (int i = 0; i < tufts; i++) {
            float seed = M.hash(p.seed + i * 17);
            if (seed < 0.42f) continue;
            float x = l + 24 + i * 64 + M.hash(p.seed + i * 5) * 50;
            if (x > r - 14 || x < -340 || x > 2700) continue;
            float d = (x - hx) / 95, push = gust * (float) Math.exp(-(d + 0.5f) * (d + 0.5f));
            int blades = 3 + (int) (seed * 5);
            for (int k = 0; k < blades; k++) {
                float f = M.hash(p.seed + i * 23 + k * 3), len = 9 + f * 21 * seed;
                float bend = -5 - 5 * M.sin(v.time * 2.1f + x * 0.013f + k) + (k - blades / 2f) * 3.2f - push * 26;
                float bx = x + (k - blades / 2f) * 3.4f, mx = bx + bend * 0.32f, my = t - len * 0.58f * (1 - 0.25f * push);
                float ex = bx + bend * 1.15f, ey = t - len * (1 - 0.5f * push);
                int c = k % 3 == 2 ? 0xE0382E48 : 0xFF100C18;
                batch.line(bx, t + 3, mx, my, 2.0f, 1.6f, 0xFF0C0912, c);
                batch.line(mx, my, ex, ey, 1.6f, 0.4f, c, c);
            }
        }
        batch.end();
    }

    /** 飘过的墨屑与紫烬：远近大小不一，近的失焦 */
    void motes(Gfx g, View v, float w, float h) {
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 30; i++) {
            float depth = 0.35f + M.hash(i * 7) * 1.1f;
            float span = w + 160;
            float x = ((M.hash(i) * span * 4 - v.camX * depth - v.time * 46 * depth) % span + span) % span - 80;
            float y = (M.hash(i * 3 + 1) * h + v.time * 14 * depth + 26 * M.sin(v.time * 1.1f + i) + h) % h;
            float a = v.time * 1.7f + i, len = (2.0f + 3.4f * M.hash(i * 13)) * (depth > 1.2f ? 2.2f : 1);
            int color = M.alpha(i % 4 == 0 ? 0xAA7B3FD6 : 0x7A201A2C, depth > 1.2f ? 0.55f : 1);
            float cx = M.cos(a) * len, cy = M.sin(a) * len * 0.6f;
            batch.line(x - cx, y - cy, x + cx, y + cy, 1.7f * depth, 1.0f * depth, color, color);
        }
        batch.end();
    }

    private final float[] filmU = new float[4];

    /** 整个画面最后罩一层：压暗四角、一点颗粒 */
    void film(Gfx g, View v, float w, float h, float dark) {
        filmU[0] = w;
        filmU[1] = h;
        filmU[2] = v.time % 64;
        filmU[3] = dark;
        g.effect(Shaders.FILM, 0, 0, w, h, filmU, as.noise, null);
    }
}
