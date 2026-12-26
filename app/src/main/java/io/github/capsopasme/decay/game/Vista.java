package io.github.capsopasme.decay.game;

import static io.github.capsopasme.decay.game.Season.*;

/** 人间：青绿山水的天、远山、云海，脚下层层叠叠的土坡，四时的花木 */
final class Vista {
    final Season season = new Season();
    private final Mesh m;
    private int[] c;
    /** 夜有多深；日头被吃掉多少（1 就是全食） */
    float night, bite;
    /** 天地的钟 */
    float time;
    /** 从开头算起一共走了多远（世界坐标会定期往回挪，远景按这个走） */
    double origin;

    /** 踩过的草先枯、再开出花来：每格宽 {@link #CELL} */
    private static final int CELLS = 256;
    private static final float CELL = 26;
    private final float[] wither = new float[CELLS], bloom = new float[CELLS];

    Vista(Mesh m) {
        this.m = m;
        season.mix(0, 0);
        c = season.c;
    }

    private int cell(float x) {
        return (int) Math.floor((origin + x) / CELL) & CELLS - 1;
    }

    /** 脚踩过 x 处 */
    void tread(float x, float k) {
        for (int i = -1; i <= 1; i++) {
            int o = cell(x + i * CELL);
            wither[o] = Math.max(wither[o], i == 0 ? k : 0.7f * k);
            bloom[o] = 0;
        }
    }

    void clear() {
        java.util.Arrays.fill(wither, 0);
        java.util.Arrays.fill(bloom, 0);
    }

    void step(float dt, float heroX) {
        time += dt;
        int here = cell(heroX);
        for (int i = 0; i < CELLS; i++) {
            if (wither[i] <= 0) continue;
            wither[i] = Math.max(0, wither[i] - dt * 0.95f);
            if (wither[i] < 0.55f) bloom[i] = Math.min(1, bloom[i] + dt * 3.4f);
        }
        for (int i = 24; i < 120; i++) { // 前面的格子是新的
            wither[here + i & CELLS - 1] = 0;
            bloom[here + i & CELLS - 1] = 0;
        }
    }

    void look(float at) {
        season.mix(at, night);
        c = season.c;
    }

    private static int a(int color, float k) {
        return M.alpha(color, k);
    }

    private static float h(int n) {
        return M.hash(n);
    }

    // ---------------------------------------------------------------- 天

    void sky(float w, float ht, double scroll, float lift) {
        float L = -20, R = w + 20, y0 = -20, y1 = 250, y2 = 560;
        m.rect(L, y0, R, y1, c[SKY0], c[SKY1]);
        m.rect(L, y1, R, y2, c[SKY1], c[SKY2]);
        m.rect(L, y2, R, ht + 20, c[SKY2]);
        if (night > 0.02f) stars(w);
        clouds(w, scroll, 0.03f, 118 + lift * 0.05f, 520, 0.80f, 11, 0.70f);
        range(w, scroll, 0.055f, 500 + lift * 0.07f, 330, 250, 330, 31, FAR0, 0.5f);
        mist(w, 500 + lift * 0.07f, 120, 0.75f);
        clouds(w, scroll, 0.10f, 214 + lift * 0.10f, 900, 1.0f, 47, 0.95f);
        sun(w * 0.75f, 142 + lift * 0.03f, 58 + 26 * night);
        range(w, scroll, 0.13f, 610 + lift * 0.13f, 400, 330, 420, 77, MID0, 0.85f);
        mist(w, 600 + lift * 0.13f, 150, 0.9f);
        hills(w, ht, scroll, 0.26f, 590 + lift * 0.24f);
    }

    private void stars(float w) {
        m.haze(w * 0.36f, 120, 760, 150, a(0x38C8A0FF, night)); // 天河
        for (int i = 0; i < 70; i++) {
            float x = h(i * 3 + 5) * w, y = h(i * 7 + 2) * 420, k = 0.45f + 0.55f * M.sin(time * (1.5f + h(i)) + i * 2.3f);
            float r = 1 + 1.6f * h(i * 11);
            m.disc(x, y, r, a(0xFFFFF6E0, night * (0.35f + 0.65f * k)));
        }
    }

    /** 日头；被他一口口吃掉，吃满就只剩一圈日冕。夜里是一轮大月亮 */
    private void sun(float x, float y, float r) {
        float full = M.smooth(0.985f, 1, bite) * (1 - night);
        m.haze(x, y, r * 4.6f, r * 4.6f, a(c[HALO], 0.42f - 0.15f * full));
        m.haze(x, y, r * 2.3f, r * 2.3f, a(c[HALO], 0.55f));
        if (night < 0.5f) {
            for (int i = 0; i < 16; i++) { // 一圈光芒，慢慢转
                float t = i * M.TAU / 16 + time * 0.05f, far = r * (i % 2 == 0 ? 1.72f : 1.42f) * (1 + 0.04f * M.sin(time * 2 + i)) + 40 * full * h(i + (int) (time * 9));
                float cs = M.cos(t), sn = M.sin(t);
                m.line(x + cs * r * 1.16f, y + sn * r * 1.16f, x + cs * far, y + sn * far, 7, 1, a(c[SUN], 0.85f * (1 - night * 2)), a(c[SUN], 0));
            }
        }
        m.disc(x, y, r, c[SUN]);
        if (night > 0.3f) {
            int crater = a(0xFFE0C8E8, 0.5f * night);
            m.disc(x - r * 0.3f, y - r * 0.2f, r * 0.2f, crater);
            m.disc(x + r * 0.35f, y + r * 0.1f, r * 0.13f, crater);
            m.disc(x - r * 0.05f, y + r * 0.45f, r * 0.16f, crater);
        }
        float e = bite * (1 - night);
        if (e > 0.02f) { // 黑日从右下一点点盖上来
            float off = (1 - e) * r * 2.05f, k = M.smooth(0, 0.12f, e);
            int dark = M.mix(0xFF3A2A6A, 0xFF160B2C, e);
            // 只画落在日头里的那一块：左边界是黑日的圆，右边界是日头的圆
            bite(x, y, r, x + off * 0.86f, y + off * 0.5f, r * 1.015f, a(dark, k));
            if (full > 0) {
                m.arc(x, y, r * 1.05f, 9 * full, 0, M.TAU, false, a(0xFFFFF3C8, full));
                m.arc(x, y, r * 1.14f, 5 * full, 0, M.TAU, false, a(0x88B070FF, full));
            }
        }
    }

    /** 两圆相交的那一块（透镜形） */
    private void bite(float x0, float y0, float r0, float x1, float y1, float r1, int color) {
        float dx = x1 - x0, dy = y1 - y0, d = M.hypot(dx, dy);
        if (d < 1) {
            m.disc(x0, y0, r0, color);
            return;
        }
        if (d >= r0 + r1) return;
        float base = (float) Math.atan2(dy, dx);
        float h0 = (float) Math.acos(M.clamp((d * d + r0 * r0 - r1 * r1) / (2 * d * r0), -1, 1));
        float h1 = (float) Math.acos(M.clamp((d * d + r1 * r1 - r0 * r0) / (2 * d * r1), -1, 1));
        m.strip();
        for (int i = 0; i <= 20; i++) {
            float u = i / 20f * 2 - 1, p = base + h0 * u, q = base + M.PI - h1 * u;
            m.pair(x0 + M.cos(p) * r0, y0 + M.sin(p) * r0, color, x1 + (float) Math.cos(q) * r1, y1 + (float) Math.sin(q) * r1, color);
        }
    }

    // ---------------------------------------------------------------- 云

    private void clouds(float w, double scroll, float par, float y, float gap, float k, int seed, float show) {
        double px = scroll * par + time * 5 * k;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int n = (int) (i * 13 + seed);
            float x = (float) (i * gap - px) + h(n) * gap * 0.5f, s = k * (0.7f + 0.6f * h(n + 1));
            cloud(x, y + (h(n + 2) - 0.5f) * 90, s, n, show);
        }
    }

    /** 一朵云：平底，上头几个圆头挤在一起，描一两道卷 */
    void cloud(float x, float y, float s, int n, float show) {
        float wide = 118 * s, tall = 62 * s;
        int lit = M.mix(c[SKY1], c[CLOUD0], show), low = M.mix(c[SKY1], c[CLOUD1], show); // 不用透明度，圆头叠着才不露重影
        for (int i = 0; i < 6; i++) {
            float u = i / 5f * 2 - 1, r = tall * (0.42f + 0.40f * (1 - u * u) + 0.16f * h(n + i * 5)), cy = y - r * 0.55f - tall * 0.12f * (1 - u * u);
            m.oval(x + u * wide * 0.80f, cy, r * 1.12f, r, lit, M.mix(lit, low, 0.75f));
        }
        m.oval(x, y - 6 * s, wide * 1.30f, 17 * s, M.mix(lit, low, 0.35f), low);
        int curl = M.mix(low, c[SKY0], 0.36f);
        float cx = x - wide * 0.26f, cy = y - tall * 0.50f;
        m.arc(cx, cy, 15 * s, 2.4f * s, -2.6f, 2.0f, true, curl);
        m.arc(cx + wide * 0.62f, cy + 12 * s, 11 * s, 2.0f * s, -2.8f, 1.8f, true, curl);
        m.line(x - wide * 0.85f, y - 4 * s, x + wide * 0.35f, y - 4 * s, 0.6f, 2 * s, curl & 0xFFFFFF, curl);
    }

    private void mist(float w, float y, float tall, float k) {
        int on = a(c[SKY2], k), off = on & 0xFFFFFF;
        m.rect(-20, y - tall, w + 20, y, off, on);
        m.rect(-20, y, w + 20, y + 260, on, on);
    }

    // ---------------------------------------------------------------- 山

    /** 一排山：每座单独成形，石青的顶、石绿的腰、化进雾里的脚，右边背阴，山脊勾一道金 */
    private void range(float w, double scroll, float par, float base, float gap, float low, float high, int seed, int pal, float gold) {
        double px = scroll * par;
        long i0 = (long) Math.floor(px / gap) - 2;
        for (int pass = 0; pass < 2; pass++) { // 先画奇数的，偶数的压在前头
            for (long i = i0; i < i0 + (int) (w / gap) + 5; i++) {
                if ((i & 1) == pass) continue;
                int n = (int) (i * 7 + seed);
                float tall = M.lerp(low, high, h(n)) * (pass == 0 ? 1.06f : 0.80f), half = gap * (0.62f + 0.34f * h(n + 1));
                peak((float) (i * gap - px) + (h(n + 2) - 0.5f) * gap * 0.4f, base, half, tall, n, pal, gold);
            }
        }
    }

    private static final int COLS = 22;
    private final float[] ridge = new float[COLS + 1];

    private void peak(float x, float base, float half, float tall, int n, int pal, float gold) {
        if (x + half < -20 || x - half > 2600) return;
        float skew = (h(n + 3) - 0.5f) * 0.5f;
        for (int i = 0; i <= COLS; i++) {
            float u = i / (float) COLS * 2 - 1, q = u < skew ? (u - skew) / (1 + skew) : (u - skew) / (1 - skew);
            float k = 1 - Math.abs(q), s = k * k * (3 - 2 * k), body = 0.55f * s + 0.45f * (float) Math.sqrt(k); // 顶上圆、脚下敞
            float bump = 0.085f * M.sin(q * 9 + h(n + 4) * 6) * k + 0.045f * M.sin(q * 21 + h(n + 5) * 6) * k;
            ridge[i] = tall * Math.max(0, body + bump);
        }
        int c0 = c[pal], c1 = c[pal + 1], c2 = c[pal + 2], none = c2 & 0xFFFFFF;
        m.strip();
        for (int i = 0; i <= COLS; i++) {
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], k = t / tall;
            m.pair(px, base - t, M.mix(c1, c0, k), px, base - t * 0.52f, M.mix(c2, c1, 0.35f + 0.5f * k));
        }
        m.strip();
        for (int i = 0; i <= COLS; i++) {
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], k = t / tall;
            m.pair(px, base - t * 0.52f, M.mix(c2, c1, 0.35f + 0.5f * k), px, base, none);
        }
        // 皴：从山脊往下几道背阴的褶子
        for (int j = 0; j < 4; j++) {
            float at = 0.22f + 0.19f * j + 0.06f * h(n + 20 + j);
            int i = (int) (at * COLS);
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], lean = half * (0.16f + 0.14f * h(n + 30 + j));
            int dark = a(M.mix(c0, 0xFF0A2A60, 0.35f), 0.34f);
            m.quad(px, base - t + 2, px + lean * 0.62f, base - ridge[Math.min(COLS, i + 2)] + 4, px + lean * 1.35f, base - t * 0.42f, px + lean * 0.45f, base - t * 0.36f, dark, dark, dark & 0xFFFFFF, dark & 0xFFFFFF);
        }
        if (gold <= 0) return;
        m.strip();
        for (int i = 1; i < COLS; i++) {
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], k = t / tall;
            int g = a(c[GOLD], gold * M.smooth(0.12f, 0.6f, k));
            m.pair(px, base - t - 1.2f, g, px, base - t + 1.6f, g);
        }
    }

    /** 近处的丘陵：上头有塔、有树、有人家 */
    private void hills(float w, float ht, double scroll, float par, float base) {
        double px = scroll * par;
        int n = (int) (w / 28) + 2;
        m.strip();
        for (int i = -1; i <= n; i++) {
            float x = i * 28, y = base - rise(px + x);
            m.pair(x, y, c[NEAR0], x, y + 150, c[NEAR1]);
        }
        m.strip();
        for (int i = -1; i <= n; i++) {
            float x = i * 28, y = base - rise(px + x);
            m.pair(x, y + 150, c[NEAR1], x, ht + 40, c[NEAR1]);
        }
        m.strip();
        for (int i = -1; i <= n; i++) {
            float x = i * 28, y = base - rise(px + x);
            m.pair(x, y - 1.2f, a(c[GOLD], 0.8f), x, y + 1.4f, a(c[GOLD], 0.8f));
        }
        float gap = 210;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 3; i++) {
            int k = (int) (i * 17 + 5);
            double wx = i * gap + h(k) * 120;
            float x = (float) (wx - px), y = base - rise(wx) + 3;
            float kind = h(k + 1);
            m.push();
            m.at(x, y, 0, 0.62f, 0.62f);
            m.tintTo = c[NEAR1];
            m.tint = 0.22f;
            if (kind < 0.12f) pagoda(5);
            else if (kind < 0.30f) house(k);
            else tree(k, 1);
            m.tint = 0;
            m.pop();
        }
    }

    private static float rise(double x) {
        double k = x * 0.0021;
        return (float) (70 + 46 * Math.sin(k) + 26 * Math.sin(k * 2.3 + 1) + 10 * Math.sin(k * 5.1));
    }

    // ---------------------------------------------------------------- 花木屋宇（局部坐标：脚下是原点，y 向上为负）

    private void pagoda(int floors) {
        float wide = 74, y = 0;
        int wall = M.mix(0xFFFFF6E6, 0xFFFFC870, night), roof = M.mix(0xFFD8503C, 0xFF402A80, night * 0.8f), dark = M.mix(0xFFA8342E, 0xFF2A1A60, night * 0.8f);
        for (int i = 0; i < floors; i++) {
            m.rect(-wide * 0.36f, y - 40, wide * 0.36f, y, wall, M.mix(wall, c[NEAR1], 0.25f));
            m.rect(-wide * 0.09f, y - 30, wide * 0.09f, y, night > 0.4f ? 0xFFFFB040 : 0xFF8A5A4A);
            eave(0, y - 36, wide * 0.62f, 18, roof, dark);
            y -= 50;
            wide *= 0.86f;
        }
        m.line(0, y + 14, 0, y - 34, 5, 1.5f, c[GOLD], c[GOLD]);
        m.disc(0, y - 8, 5, c[GOLD]);
    }

    /** 飞檐：两角翘起来的一层瓦 */
    void eave(float x, float y, float half, float tall, int above, int below) {
        m.strip();
        for (int i = 0; i <= 12; i++) {
            float u = i / 6f - 1, q = Math.abs(u), top = y - tall * (1 - q * 0.95f) + tall * 0.10f * M.sin(q * M.PI) - 0 * q, low = y + tall * 0.20f - tall * 0.95f * q * q * q * q;
            m.pair(x + u * half, Math.min(top, low - 1), above, x + u * half * 1.02f, low, below);
        }
    }

    private void house(int n) {
        int wall = M.mix(0xFFFDFBF4, 0xFF5A4498, night * 0.8f), roof = M.mix(0xFF3F5F78, 0xFF241A58, night * 0.8f);
        float wide = 70 + 30 * h(n + 3);
        m.rect(-wide * 0.5f, -54, wide * 0.5f, 0, wall, M.mix(wall, c[NEAR1], 0.3f));
        int win = night > 0.4f ? 0xFFFFB84A : 0xFF7A8FA0;
        m.rect(-wide * 0.28f, -36, -wide * 0.10f, -18, win);
        m.rect(wide * 0.10f, -36, wide * 0.28f, -18, win);
        eave(0, -48, wide * 0.68f, 28, roof, M.mix(roof, 0xFF101828, 0.35f));
    }

    /** kind：-1 随缘；树冠跟着季节换颜色 */
    void tree(int n, float k) {
        float r = h(n + 7), sway = 3 * M.sin(time * 1.1f + n);
        if (r < 0.26f) pine(n, sway);
        else if (r < 0.42f) bamboo(n);
        else blossom(n, sway);
    }

    private void blossom(int n, float sway) {
        float tall = 120 + 60 * h(n + 1), lean = (h(n + 2) - 0.5f) * 50;
        int bark = c[TRUNK], lit = c[LEAF0], deep = c[LEAF1];
        m.bend(0, 4, lean * 0.1f, -tall * 0.5f, lean + sway * 0.4f, -tall * 0.86f, 15, 6, bark);
        m.bend(lean * 0.2f, -tall * 0.42f, lean * 0.2f + 26, -tall * 0.6f, lean + 48 + sway * 0.6f, -tall * 0.80f, 7, 3, bark);
        m.bend(lean * 0.15f, -tall * 0.50f, lean * 0.2f - 22, -tall * 0.62f, lean - 44 + sway * 0.6f, -tall * 0.86f, 7, 3, bark);
        float cx = lean + sway, cy = -tall;
        for (int i = 0; i < 7; i++) { // 先铺一圈深的
            float t = i * M.TAU / 7 + h(n + 9) * 3, rr = 30 + 14 * h(n + 11 + i);
            m.oval(cx + M.cos(t) * 46, cy + M.sin(t) * 26 + 8, rr, rr * 0.86f, M.mix(deep, lit, 0.35f), deep);
        }
        m.oval(cx, cy - 4, 50, 38, lit, M.mix(lit, deep, 0.6f));
        for (int i = 0; i < 6; i++) { // 再点一层亮的
            float t = i * M.TAU / 6 + h(n + 19) * 3, rr = 13 + 11 * h(n + 21 + i);
            m.oval(cx - 7 + M.cos(t) * 35, cy - 9 + M.sin(t) * 20, rr, rr * 0.85f, M.mix(lit, 0xFFFFFFFF, 0.35f), lit);
        }
    }

    /** 松：一层层平展的针叶，像画里那样 */
    private void pine(int n, float sway) {
        float tall = 170 + 50 * h(n + 1), lean = (h(n + 2) - 0.5f) * 70;
        m.bend(0, 4, -lean * 0.5f, -tall * 0.45f, lean, -tall, 15, 5, c[TRUNK]);
        int deep = M.mix(M.mix(0xFF1F8A72, c[BAND1], 0.35f), 0xFF2A2272, night * 0.8f), lit = M.mix(deep, c[GRASS0], 0.45f);
        for (int i = 0; i < 5; i++) {
            float u = i / 4f, side = i % 2 == 0 ? 1 : -1, y = -tall * (0.48f + 0.54f * u), x = M.lerp(-lean * 0.2f, lean, u) + side * (26 - 18 * u) + sway * u;
            float rx = 56 - 26 * u;
            m.oval(x, y, rx, 13, lit, deep);
            m.oval(x - side * 14, y - 9, rx * 0.62f, 10, lit, M.mix(lit, deep, 0.6f));
        }
    }

    private void bamboo(int n) {
        int stem = M.mix(M.mix(0xFF5FBF6A, c[GRASS1], 0.5f), 0xFF3A4AA0, night * 0.8f), leaf = M.mix(M.mix(0xFF2FA066, c[BAND1], 0.4f), 0xFF2A2A80, night * 0.8f);
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * 17, tall = 150 + 80 * h(n + i * 3), top = x + (h(n + i) - 0.5f) * 40 + 7 * M.sin(time * 1.3f + i + n);
            m.bend(x, 4, x, -tall * 0.6f, top, -tall, 7, 3, stem);
            for (int j = 1; j < 5; j++) {
                float u = j / 5f, jx = M.lerp(x, top, u * u), jy = -tall * u;
                m.line(jx - 5, jy, jx + 5, jy, 2, M.mix(stem, 0xFFFFFFFF, 0.4f));
            }
            for (int j = 0; j < 5; j++) {
                float t = -0.4f + j * 0.65f + 0.1f * M.sin(time * 2 + j + i), l = 32 + 10 * h(n + j);
                m.bend(top, -tall + j * 11, top + M.cos(t) * l * 0.5f, -tall + j * 11 + M.sin(t) * l * 0.3f, top + M.cos(t) * l * (j % 2 == 0 ? 1 : -1), -tall + j * 11 + 16, 6, 0.5f, leaf);
            }
        }
    }

    // ---------------------------------------------------------------- 脚下

    /** 世界层：v 是镜头，画面上看得见的横坐标从 left 到 right（已经除过缩放） */
    void ground(View v, Road road, float left, float right, float bottom) {
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0);
            if (x1 < left - 60 || x0 > right + 60) continue;
            if (s.kind == Road.HILL) hill(v, s, left, right, bottom);
            else if (s.kind == Road.ROOF) roof(v, s, bottom);
            else if (s.kind == Road.CLOUD) cloudlet(v, s);
            else if (s.kind == Road.POLE) pole(v, s, bottom);
            else drum(v, s, bottom);
        }
    }

    /** 坡上的花木，画在坡的后头 */
    void groves(View v, Road road, float left, float right) {
        float gap = 330;
        double first = origin + v.camX + left - 200;
        long i0 = (long) Math.floor(first / gap);
        for (long i = i0; (float) (i * gap - origin) < v.camX + right + 200; i++) {
            int n = (int) (i * 23 + 9);
            if (h(n) < 0.24f) continue;
            float x = (float) (i * gap - origin) + h(n + 1) * 190;
            Road.Slab s = null;
            for (int k = 0; k < road.size; k++) {
                Road.Slab q = road.get(k);
                if (q.kind == Road.HILL && q.x0 + (q.joined ? 0 : 90) < x && q.x1 - (q.joins ? 0 : 90) > x) s = q;
            }
            if (s == null) continue;
            m.push();
            m.at(v.sx(x, 0), v.sy(s.at(x), 0) + 8);
            m.tintTo = c[SKY2];
            m.tint = 0.34f * (1 - night); // 往天色里退一退，别和灯、鸡抢眼
            float kind = h(n + 2);
            float k = 1.0f + 0.35f * h(n + 3);
            m.at(0, 0, 0, k, k);
            if (kind < 0.10f) banner(n);
            else tree(n, 1);
            m.tint = 0;
            m.pop();
        }
    }

    /** 酒旗 */
    private void banner(int n) {
        m.rod(0, 4, 0, -190, 7, 5, c[TRUNK]);
        int red = M.mix(0xFFF0523C, 0xFF8A3A90, night * 0.6f);
        m.strip();
        for (int i = 0; i <= 8; i++) {
            float u = i / 8f, wave = 8 * u * M.sin(time * 5 - u * 4 + n);
            m.pair(4 + u * 62, -184 + wave, red, 4 + u * 62, -132 + wave + (i % 2 == 0 ? 0 : 6) * u, M.mix(red, 0xFF5A1020, 0.25f));
        }
        m.disc(0, -194, 6, c[GOLD]);
    }

    private static float edge(float depth, float seed) {
        return 8 + 20 * M.noise(depth * 0.018f + seed * 40) + depth * 0.10f - 14 * M.smooth(24, 0, depth);
    }

    private static final float[] DEPTH = {0, 9, 34, 0, 0, 0};

    private void hill(View v, Road.Slab s, float left, float right, float bottom) {
        float from = Math.max(s.x0, v.camX + left - 40), to = Math.min(s.x1, v.camX + right + 40), step = 24;
        int n = Math.max(1, (int) Math.ceil((to - from) / step));
        // 一层草、三层土石，每层自己有起伏，层与层之间勾金
        band(v, s, from, to, n, bottom, 0);
        band(v, s, from, to, n, bottom, 1);
        band(v, s, from, to, n, bottom, 2);
        band(v, s, from, to, n, bottom, 3);
        tufts(v, s, from, to);
    }

    /** 第 k 层的上沿离地面多深 */
    private float depth(int k, float wx) {
        if (k == 0) return 0;
        float x = (float) ((origin + wx) % 100000.0);
        if (k == 1) return 40 + 12 * M.sin(x * 0.011f) + 8 * M.sin(x * 0.027f + 1);
        if (k == 2) return 118 + 26 * M.sin(x * 0.0073f + 2) + 12 * M.sin(x * 0.019f);
        return 240 + 40 * M.sin(x * 0.0051f + 4) + 16 * M.sin(x * 0.013f + 2);
    }

    private void band(View v, Road.Slab s, float from, float to, int n, float bottom, int k) {
        int hi = k == 0 ? c[GRASS0] : k == 1 ? M.mix(c[BAND1], c[GRASS1], 0.35f) : k == 2 ? M.mix(c[BAND2], c[BAND1], 0.25f) : M.mix(c[BAND3], c[BAND2], 0.25f);
        int lo = k == 0 ? c[GRASS1] : k == 1 ? c[BAND1] : k == 2 ? c[BAND2] : c[DEEP];
        float thick = k == 0 ? 66 : k == 1 ? 150 : k == 2 ? 230 : 420; // 比下一层的上沿再深些，免得露缝
        boolean cutL = !s.joined && from <= s.x0 + 0.5f, cutR = !s.joins && to >= s.x1 - 0.5f;
        m.strip();
        for (int i = 0; i <= n; i++) {
            float x = M.lerp(from, to, i / (float) n), g = s.at(x), d = depth(k, x), a0 = x, a1 = x;
            if (cutL && i == 0) {
                a0 = x + edge(d, s.seed);
                a1 = x + edge(d + thick, s.seed);
            } else if (cutR && i == n) {
                a0 = x - edge(d, s.seed + 1);
                a1 = x - edge(d + thick, s.seed + 1);
            }
            int c0 = hi, c1 = lo;
            if (k < 2) {
                float w = wither[cell(x)];
                if (w > 0) {
                    c0 = M.mix(c0, 0xFF6A5894, w * (k == 0 ? 0.92f : 0.42f));
                    c1 = M.mix(c1, 0xFF4E3E78, w * (k == 0 ? 0.70f : 0));
                }
            }
            m.pair(v.sx(a0, 0), v.sy(g - d, 0), c0, v.sx(a1, 0), v.sy(g - d - thick, 0), c1);
        }
        if (k == 3) {
            m.strip();
            for (int i = 0; i <= n; i++) {
                float x = M.lerp(from, to, i / (float) n), y = v.sy(s.at(x) - depth(3, x) - thick, 0);
                float in = cutL && i == 0 ? edge(660, s.seed) : cutR && i == n ? -edge(660, s.seed + 1) : 0;
                m.pair(v.sx(x + in, 0), y - 1, lo, v.sx(x + in, 0), Math.max(y, bottom + 40), lo);
            }
            return;
        }
        // 金线
        float d1 = k == 0 ? 0 : 0;
        m.strip();
        for (int i = 0; i <= n; i++) {
            float x = M.lerp(from, to, i / (float) n), g = s.at(x), d = depth(k + 1, x), in = cutL && i == 0 ? edge(d, s.seed) : cutR && i == n ? -edge(d, s.seed + 1) : 0;
            int line = a(c[GOLD], k == 0 ? 0.85f : k == 1 ? 0.7f : 0.45f);
            // 这条线会被下一层盖住下半边，所以往上抬一点
            m.pair(v.sx(x + in, 0), v.sy(g - d, 0) - 2.6f, line, v.sx(x + in, 0), v.sy(g - d, 0) + 1.2f, line);
        }
    }

    /** 草叶和花 */
    private void tufts(View v, Road.Slab s, float from, float to) {
        double base = origin;
        long i0 = (long) Math.floor((base + from) / CELL), i1 = (long) Math.floor((base + to) / CELL);
        for (long i = i0; i <= i1; i++) {
            int n = (int) (i * 31 + 3);
            float x = (float) (i * CELL - base) + h(n) * CELL, edge = s.joined ? 0 : 14;
            if (x < s.x0 + edge || x > s.x1 - (s.joins ? 0 : 14)) continue;
            int o = (int) (i & CELLS - 1);
            float w = wither[o], b = bloom[o], sx = v.sx(x, 0), sy = v.sy(s.at(x), 0) + 3;
            float tall = (9 + 12 * h(n + 1)) * (1 - 0.55f * w), lean = 3.5f * M.sin(time * 2.2f + i * 0.7f) - 11 * w;
            int root = M.mix(c[GRASS1], 0xFF4A3A70, w * 0.8f), tip = M.mix(c[GRASS0], 0xFF7A68A4, w * 0.9f);
            if (h(n + 2) < 0.8f) {
                m.line(sx, sy, sx + lean, sy - tall, 5, 0.6f, root, tip);
                m.line(sx + 5, sy, sx + 8 + lean * 0.8f, sy - tall * 0.72f, 4.4f, 0.6f, root, tip);
                m.line(sx - 5, sy, sx - 8 + lean * 0.8f, sy - tall * 0.64f, 4.4f, 0.6f, root, tip);
            }
            float wild = h(n + 4) < 0.16f ? 1 - w : 0, grown = Math.max(h(n + 5) < 0.62f ? b : 0, wild); // 他走过的地方，枯了又开
            if (grown > 0.02f) {
                float stem = 13 + 11 * h(n + 6), k = grown * (1 + 0.5f * M.sin(M.PI * Math.min(1, grown)));
                float fx = sx + lean * 1.2f + 2, fy = sy - stem * Math.min(1, grown * 1.2f), r = (3.6f + 2.2f * h(n + 8)) * k;
                m.line(sx, sy, fx, fy, 2.4f, 1.6f, c[GRASS1], c[GRASS1]);
                int petal = h(n + 9) < 0.5f ? c[LEAF0] : h(n + 9) < 0.8f ? c[BLOOM] : c[GOLD];
                for (int p = 0; p < 5; p++) {
                    float t = p * M.TAU / 5 + n;
                    m.disc(fx + M.cos(t) * r, fy + M.sin(t) * r, r * 0.82f, petal);
                }
                m.disc(fx, fy, r * 0.62f, h(n + 9) < 0.8f ? c[GOLD] : c[LEAF1]);
            }
        }
    }

    // ---------------------------------------------------------------- 半空的落脚处

    private void roof(View v, Road.Slab s, float bottom) {
        float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0), y = v.sy(s.y[0] + s.press, 0), cx = (x0 + x1) / 2, half = (x1 - x0) / 2;
        int wall = M.mix(0xFFFFFBF2, 0xFF54409A, night * 0.85f), wall2 = M.mix(0xFFDCE8EE, 0xFF2E2270, night * 0.85f);
        int tile = M.mix(s.seed < 0.5f ? 0xFF2F7F9A : 0xFF2E8F7E, 0xFF2E2478, night * 0.8f), dark = M.mix(tile, 0xFF0E2C48, 0.45f), red = M.mix(0xFFE4553E, 0xFF7A3890, night * 0.6f);
        float in = 46;
        m.rect(x0 + in, y + 40, x1 - in, bottom + 40, wall, wall2);
        // 柱子和窗
        int posts = Math.max(2, Math.round((half * 2 - in * 2) / 110));
        for (int i = 0; i <= posts; i++) {
            float px = M.lerp(x0 + in + 5, x1 - in - 5, i / (float) posts);
            m.rect(px - 6, y + 40, px + 6, bottom + 40, red, M.mix(red, 0xFF5A1828, 0.3f));
            if (i < posts) {
                float qx = M.lerp(x0 + in + 5, x1 - in - 5, (i + 0.5f) / posts), ww = 30;
                int glass = night > 0.35f ? 0xFFFFBE55 : 0xFF9CC4CE, bar = M.mix(red, wall, 0.2f);
                m.rect(qx - ww, y + 92, qx + ww, y + 158, glass);
                for (int j = -1; j <= 1; j++) m.rect(qx + j * ww - 2, y + 92, qx + j * ww + 2, y + 158, bar);
                m.rect(qx - ww, y + 90, qx + ww, y + 94, bar);
                m.rect(qx - ww, y + 122, qx + ww, y + 126, bar);
                m.rect(qx - ww, y + 156, qx + ww, y + 160, bar);
            }
        }
        // 瓦面：上沿是走的屋脊，两角翘起
        m.strip();
        for (int i = 0; i <= 16; i++) {
            float u = i / 8f - 1, q = Math.abs(u), up = 26 * q * q * q * q * q * q;
            m.pair(cx + u * half, y + 6 - up, tile, cx + u * (half + 14), y + 62 - 44 * q * q * q * q, dark);
        }
        int rib = a(M.mix(tile, 0xFFFFFFFF, 0.35f), 0.7f);
        for (int i = -9; i <= 9; i++) {
            float u = i / 10f, q = Math.abs(u);
            m.line(cx + u * half * 0.98f, y + 10 - 26 * q * q * q * q * q * q, cx + u * (half + 10), y + 58 - 44 * q * q * q * q, 2.4f, 3, rib, rib);
        }
        m.strip(); // 屋脊
        for (int i = 0; i <= 16; i++) {
            float u = i / 8f - 1, q = Math.abs(u), up = 26 * q * q * q * q * q * q;
            m.pair(cx + u * half, y - 2 - up, M.mix(tile, 0xFFFFFFFF, 0.5f), cx + u * half, y + 11 - up, tile);
        }
        m.disc(x0 + 2, y - 24, 7, c[GOLD]);
        m.disc(x1 - 2, y - 24, 7, c[GOLD]);
    }

    private void cloudlet(View v, Road.Slab s) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press, 0), half = (s.x1 - s.x0) / 2;
        int lit = M.mix(0xFFFFFFFF, 0xFFB89CFF, night), low = M.mix(0xFFFFC4D4, 0xFF5E44B8, night), curl = M.mix(0xFFF08CA8, 0xFFE8D4FF, night);
        for (int i = 0; i < 7; i++) {
            float u = i / 3f - 1, r = 30 + 12 * (1 - u * u) + 5 * h((int) (s.seed * 999) + i);
            m.oval(cx + u * half * 0.86f, y + r * 0.62f + 2, r * 1.3f, r * 0.72f, lit, low);
        }
        m.oval(cx, y + 11, half, 13, lit, M.mix(lit, low, 0.25f));
        m.arc(cx - half * 0.5f, y + 28, 13, 3, -2.7f, 2.1f, true, curl);
        m.arc(cx + half * 0.05f, y + 33, 16, 3.4f, -2.7f, 2.3f, true, curl);
        m.arc(cx + half * 0.55f, y + 27, 12, 3, -2.7f, 2.0f, true, curl);
    }

    private void pole(View v, Road.Slab s, float bottom) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press, 0);
        int red = M.mix(0xFFE9573F, 0xFF7C3A98, night * 0.7f), dark = M.mix(red, 0xFF6A1428, 0.45f);
        m.quad(cx - 15, y + 14, cx + 15, y + 14, cx + 20, bottom + 40, cx - 20, bottom + 40, red, dark, dark, red);
        for (float k = y + 70; k < bottom; k += 120) m.rect(cx - 17, k, cx + 18, k + 12, c[GOLD]);
        // 顶上一朵木雕的梅花托
        for (int i = 0; i < 7; i++) {
            float u = i / 3f - 1;
            m.oval(cx + u * 58, y + 17, 19, 15, M.mix(0xFFFF8FA8, 0xFFB080E8, night * 0.7f), M.mix(0xFFE0486C, 0xFF6A40B0, night * 0.7f));
        }
        m.rect(cx - 75, y - 1, cx + 75, y + 13, M.mix(0xFFFFE6B8, 0xFFC8A8F0, night * 0.7f), c[GOLD]);
    }

    private void drum(View v, Road.Slab s, float bottom) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0], 0), half = (s.x1 - s.x0) / 2, dip = -s.press;
        int red = M.mix(0xFFEE4B3A, 0xFF8A3A9A, night * 0.6f), dark = M.mix(red, 0xFF6A1024, 0.5f);
        int wood = c[TRUNK];
        m.rod(cx - half * 0.55f, y + 80, cx - half * 0.75f, bottom + 40, 15, 18, wood);
        m.rod(cx + half * 0.55f, y + 80, cx + half * 0.75f, bottom + 40, 15, 18, wood);
        m.strip();
        for (int i = 0; i <= 14; i++) { // 鼓身，中间鼓出来
            float u = i / 7f - 1, e = (float) Math.sqrt(Math.max(0, 1 - u * u));
            m.pair(cx + u * half * 1.04f, y + 8 + 12 * e, M.mix(red, dark, Math.abs(u + 0.3f) * 0.6f), cx + u * half * (0.98f), y + 96 + 14 * e, M.mix(dark, red, 0.2f));
        }
        for (int i = -5; i <= 5; i++) {
            float u = i / 5.6f, e = (float) Math.sqrt(1 - u * u);
            m.disc(cx + u * half * 1.03f, y + 20 + 12 * e, 4.6f, c[GOLD]);
            m.disc(cx + u * half * 1.0f, y + 92 + 13 * e, 4.6f, c[GOLD]);
        }
        m.oval(cx, y + 8, half * 1.04f, 17, M.mix(0xFFFFF4DA, 0xFFE8D0FF, night * 0.5f), M.mix(0xFFF3D9A4, 0xFFB898E0, night * 0.5f));
        if (dip != 0) m.oval(cx, y + 8 + dip * 0.4f, half * 0.6f, 9, a(0xFFC89A5A, 0.5f), a(0xFFFFF4DA, 0.6f));
        m.arc(cx, y + 58, 23, 5, 0, M.TAU, false, c[GOLD]);
        m.disc(cx, y + 58, 8, c[GOLD]);
    }

    // ---------------------------------------------------------------- 最前头

    /** 坡后头的云海：断口里看见的全是云，一眼就知道底下是空的 */
    void abyss(View v, float left, float right, float bottom, float level) {
        float y = v.sy(level, 0);
        if (y > bottom + 80) return;
        int c0 = M.mix(c[SEA0], c[SEA1], 0.25f), c1 = M.mix(c[SEA1], c[SKY1], 0.30f);
        billow((origin + v.camX) * 0.55 + time * 9, y, 230, 0.80f, left, right, 3, M.mix(c0, c1, 0.55f), c1);
        billow((origin + v.camX) * 0.72 + time * 14, y + 52, 190, 0.9f, left, right, 5, c0, c1);
        m.rect(left - 40, y + 70, right + 40, y + 170, c1 & 0xFFFFFF, c1);
        m.rect(left - 40, y + 170, right + 40, Math.max(y + 171, bottom + 60), c1, M.mix(c1, c[SKY0], 0.30f));
    }

    private void billow(double px, float y, float gap, float k, float left, float right, int seed, int above, int below) {
        long i0 = (long) Math.floor((px + left) / gap) - 1;
        for (long i = i0; (float) (i * gap - px) < right + 200; i++) {
            int n = (int) (i * 5 + seed * 77);
            float x = (float) (i * gap - px), r = (96 + 40 * h(n)) * k;
            m.oval(x, y + 50 + 9 * M.sin(time * 0.8f + n), r * 1.45f, r * 0.72f, above, below);
        }
    }

    /** 最前头的云海：掉下去的人先没进云里 */
    void sea(View v, float left, float right, float bottom, float level) {
        float y = v.sy(level, 0);
        if (y > bottom + 60) return;
        int c0 = c[SEA0], c1 = c[SEA1];
        billow((origin + v.camX) * 1.10 + time * 30, y, 190, 1.05f, left, right, 9, c0, c1);
        m.rect(left - 40, y + 40, right + 40, y + 110, c1 & 0xFFFFFF, c1);
        m.rect(left - 40, y + 110, right + 40, Math.max(y + 111, bottom + 60), c1, c1);
    }

    /** 花瓣、蒲公英、落叶、雪；夜里是萤火 */
    void motes(float w, float ht, double scroll, float at) {
        int s = (int) (at - 4 * (float) Math.floor(at / 4)) % 4, n = s == 3 ? 60 : 34;
        for (int i = 0; i < n; i++) {
            float par = 0.35f + 0.9f * h(i * 5 + 1), fall = s == 1 ? 14 : s == 3 ? 62 : 48;
            double span = w + 160;
            double x = h(i * 3) * span * 7 - scroll * par * 0.62 - time * 34 * par + 26 * Math.sin(time * 1.2 + i);
            x -= span * Math.floor(x / span);
            double y = h(i * 7 + 3) * (ht + 80) * 5 + time * fall * (0.6 + par);
            y -= (ht + 80) * Math.floor(y / (ht + 80));
            float px = (float) x - 80, py = (float) y - 40, r = (2.2f + 3.6f * h(i + 40)) * par;
            int col = a(c[MOTE], 0.88f);
            if (night > 0.5f) {
                float k = 0.5f + 0.5f * M.sin(time * 3 + i * 1.9f);
                m.haze(px, py, r * 5, r * 5, a(0x90FFD870, k * night));
                m.disc(px, py, r * 0.7f, a(0xFFFFF4C0, k));
            } else if (s == 3 || s == 1) {
                m.disc(px, py, r * (s == 1 ? 0.7f : 0.9f), col);
            } else {
                m.push();
                m.at(px, py, time * (1 + h(i)) + i, 1, 0.35f + 0.65f * Math.abs(M.sin(time * 2 + i)));
                if (s == 0) m.oval(0, 0, r * 1.5f, r, col, M.mix(col, 0xFFFFFFFF, 0.4f));
                else m.quad(-r * 1.7f, 0, 0, -r * 1.1f, r * 1.9f, 0, 0, r * 1.1f, col);
                m.pop();
            }
        }
    }

    /** 贴着镜头掠过去的草，快得看不清，只剩颜色 */
    void fore(float w, float ht, double scroll) {
        double px = scroll * 1.55;
        float gap = 1500;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 3; i++) {
            int n = (int) (i * 19 + 2);
            if (h(n) < 0.3f) continue;
            float x = (float) (i * gap - px) + h(n + 1) * 700;
            for (int j = 0; j < 11; j++) {
                float u = (j - 5) * 30 + 12 * h(n + j), tall = (46 + 44 * h(n + j + 20)) * (1 - 0.10f * Math.abs(j - 5)), sway = 7 * M.sin(time * 1.7f + j + n);
                m.bend(x + u, ht + 14, x + u * 1.1f + sway * 0.4f, ht - tall * 0.6f, x + u * 1.35f + sway, ht - tall, 26, 2, a(M.mix(c[BAND1], c[GRASS1], h(n + j)), 0.94f));
            }
        }
    }
}
