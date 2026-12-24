package io.github.capsopasme.decay.game;

/** 水墨远景与断崖 */
final class Scene {
    private static final int RIDGE = 110;
    private final Assets as;
    private final float[] skyU = new float[7];
    private final float[] ridge = new float[(RIDGE + 3) * 2];
    private final float[] rock = new float[128];

    Scene(Assets as) {
        this.as = as;
    }

    void sky(Gfx g, View v, float w, float h, float eclipse) {
        skyU[0] = w;
        skyU[1] = h;
        skyU[2] = v.time % 256;
        skyU[3] = v.camX % 40000;
        skyU[4] = w * 0.70f;
        skyU[5] = 196 + v.camY * 0.04f;
        skyU[6] = eclipse;
        g.effect(Shaders.SKY, 0, 0, w, h, skyU, as.noise, null);
        mountains(g, v, w, h, 0.08f, 356, 190, 300, 0xFFB9B4C4, 0x00C9C6D0, 3);
        mountains(g, v, w, h, 0.17f, 436, 150, 230, 0xFF8A839C, 0x00B4B0BE, 11);
        mist(g, v, w, 468, 0.22f, 0x99EDEAE4);
        mountains(g, v, w, h, 0.34f, 540, 130, 170, 0xFF5B5470, 0x00A6A2B2, 29);
        mist(g, v, w, 586, 0.5f, 0xAAE6E3E0);
    }

    private void mountains(Gfx g, View v, float w, float h, float par, float base, float amp, float period,
                           int top, int bottom, int seed) {
        float off = v.camX * par;
        float step = (w + 80) / RIDGE;
        float first = (float) Math.floor(off / step) * step;
        float lift = v.camY * par * 0.6f;
        float min = h;
        for (int i = 0; i <= RIDGE; i++) {
            float wx = first + i * step;
            float n = M.noise(wx / period + seed), n2 = M.noise(wx / (period * 0.31f) + seed * 3);
            float peak = n * n * 1.25f + n2 * 0.28f;
            float y = base - peak * amp + lift + M.noise(wx / 23f + seed) * 9;
            ridge[i * 2] = wx - off - 40;
            ridge[i * 2 + 1] = y;
            min = Math.min(min, y);
        }
        int k = (RIDGE + 1) * 2;
        ridge[k] = w + 60;
        ridge[k + 1] = h;
        ridge[k + 2] = -60;
        ridge[k + 3] = h;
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

    void platforms(Gfx g, View v, World world, float w, float h) {
        for (World.Platform p : world.list) {
            float l = v.sx(p.x0, 0), r = v.sx(p.x1, 0);
            if (r < -80 || l > w + 80) continue;
            float t = v.sy(p.top, 0);
            if (p.ledge) rock(g, p, l, r, t, 58);
            else rock(g, p, l, r, t, h - t + 40);
        }
    }

    /** 一块墨石：顶面平、两侧与底部像枯笔扫出来的 */
    private void rock(Gfx g, World.Platform p, float l, float r, float t, float depth) {
        int n = 0;
        int cols = 22;
        for (int i = 0; i <= cols; i++) {
            float u = i / (float) cols;
            rock[n++] = M.lerp(l, r, u) + (i == 0 || i == cols ? 0 : (M.hash(p.seed + i) - 0.5f) * 8);
            rock[n++] = t + (i == 0 || i == cols ? 3 : (M.hash(p.seed + i * 7) - 0.5f) * 4);
        }
        // 右壁
        for (int i = 1; i <= 4; i++) {
            rock[n++] = r - i * i * (p.ledge ? 4 : 2.2f) + (M.hash(p.seed + 200 + i) - 0.5f) * 18;
            rock[n++] = t + depth * i / 4f * (p.ledge ? 0.55f : 1);
        }
        if (p.ledge) {
            for (int i = 5; i >= 1; i--) {
                rock[n++] = M.lerp(l, r, i / 6f);
                rock[n++] = t + depth * (0.45f + 0.55f * M.hash(p.seed + 300 + i));
            }
        }
        for (int i = 4; i >= 1; i--) {
            rock[n++] = l + i * i * (p.ledge ? 4 : 2.2f) + (M.hash(p.seed + 400 + i) - 0.5f) * 18;
            rock[n++] = t + depth * i / 4f * (p.ledge ? 0.55f : 1);
        }
        g.polyGrad(rock, n / 2, t, 0xFF17131F, t + Math.min(depth, p.ledge ? depth : 190), p.ledge ? 0xCC3A334A : 0x664C465C);
        // 顶沿的浓墨和一丝紫
        for (int i = 0; i < cols; i++) {
            float thick = 3 + 5 * M.hash(p.seed + i * 13);
            g.line(rock[i * 2], rock[i * 2 + 1] + 1, rock[i * 2 + 2], rock[i * 2 + 3] + 1, thick, 0xFF0D0A13);
            if (M.hash(p.seed + i * 29) > 0.55f) {
                g.line(rock[i * 2] + 6, rock[i * 2 + 1] + 9, rock[i * 2 + 2] - 4, rock[i * 2 + 3] + 11, 1.3f, 0x885A4880);
            }
        }
        // 枯笔纵纹
        for (int i = 0; i < (r - l) / 70; i++) {
            float x = l + 30 + i * 70 + M.hash(p.seed + i * 5) * 40;
            if (x > r - 26) break;
            float len = 20 + M.hash(p.seed + i * 11) * Math.min(depth * 0.7f, 90);
            g.line(x, t + 12, x - 7, t + 12 + len, 2 + M.hash(p.seed + i) * 3, 0x33000000);
        }
        // 草叶
        for (int i = 0; i < (r - l) / 120; i++) {
            float x = l + 40 + i * 120 + M.hash(p.seed + i * 17) * 60;
            if (x > r - 20) break;
            for (int k = -2; k <= 2; k++) {
                float len = 9 + M.hash(p.seed + i * 23 + k) * 15;
                g.line(x + k * 3, t + 1, x + k * 6 - 6, t - len, 1.6f, 0xFF15111D);
            }
        }
    }

    /** 前景飘过的墨屑与紫烬 */
    void motes(Gfx g, View v, float w, float h) {
        for (int i = 0; i < 26; i++) {
            float depth = 0.35f + M.hash(i * 7) * 0.9f;
            float span = w + 120;
            float x = ((M.hash(i) * span * 4 - v.camX * depth - v.time * 46 * depth) % span + span) % span - 60;
            float y = (M.hash(i * 3 + 1) * h + v.time * 14 * depth + 26 * M.sin(v.time * 1.1f + i)) % h;
            float a = v.time * 1.7f + i;
            float len = 2.2f + 3.4f * M.hash(i * 13);
            int color = i % 4 == 0 ? 0x997B3FD6 : 0x66201A2C;
            g.line(x, y, x + M.cos(a) * len, y + M.sin(a) * len * 0.6f, 1.8f * depth, color);
        }
    }
}
