package io.github.capsopasme.decay.game;

import static io.github.capsopasme.decay.game.Season.*;

/**
 * 人间：淡彩的天和远山，剪影一样的近丘，脚下沉沉的土坡和半空的浮岛，云上还有一层天。
 * 规矩只有一条——越远越淡越灰，能踩的一律是深底加一道亮边，鲜亮的颜色一点也不许用，全留给碰得着的东西。
 */
final class Vista {
    /** 四处地界：田野、水乡、竹海、石林 */
    static final int FIELD = 0, TOWN = 1, GROVE = 2, KARST = 3;
    static final String[] PLACES = {"田野", "水乡", "竹海", "石林"};
    /** 云层压在这么高的地方，钻上去就是另一层天 */
    static final float DECK = 860;

    final Season season = new Season();
    private final Mesh m;
    private int[] c;
    /** 夜有多深；日头被吃掉多少（1 就是全食） */
    float night, bite;
    /** 天地的钟 */
    float time;
    /** 从开头算起一共走了多远（世界坐标会定期往回挪，远景按这个走） */
    double origin;
    /** 画面右边外头是哪处地界：新长出来的景物按它来 */
    int ahead;

    /** 踩过的草先枯、再开出花来：每格宽 {@link #CELL} */
    private static final int CELLS = 256;
    private static final float CELL = 26;
    private final float[] wither = new float[CELLS], bloom = new float[CELLS];

    /** 每一层景物各自记着自己是在哪处地界长出来的，换地界时从右边慢慢换过去，不会一下全变 */
    private final long[][] grownAt = new long[6][64];
    private final int[][] grown = new int[6][64];

    Vista(Mesh m) {
        this.m = m;
        season.mix(0, 0);
        c = season.c;
        clear();
    }

    private int place(int layer, long i) {
        int k = (int) (i & 63);
        if (grownAt[layer][k] != i) {
            grownAt[layer][k] = i;
            grown[layer][k] = ahead;
        }
        return grown[layer][k];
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
        for (long[] a : grownAt) java.util.Arrays.fill(a, Long.MIN_VALUE);
    }

    void step(float dt, float heroX) {
        time += dt;
        int here = cell(heroX);
        for (int i = 0; i < CELLS; i++) {
            if (wither[i] <= 0) continue;
            wither[i] = Math.max(0, wither[i] - dt * 0.95f);
            if (wither[i] < 0.55f) bloom[i] = Math.min(1, bloom[i] + dt * 3.4f);
        }
        for (int i = 24; i < 130; i++) { // 前面的格子是新的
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
        float L = -20, R = w + 20, high = M.smooth(300, 1200, lift), y1 = 260 + 60 * high, y2 = 540 + 90 * high;
        int top = M.mix(c[SKY0], c[SKY1], 0.35f * high);
        m.rect(L, -20, R, y1, top, c[SKY1]);
        m.rect(L, y1, R, y2, c[SKY1], c[SKY2]);
        m.rect(L, y2, R, ht + 20, c[SKY2]);
        if (night > 0.02f) stars(w);
        clouds(w, scroll, 0.02f, 150 + lift * 0.04f, 760, 0.9f, 11, 0.45f);
        sun(w * 0.76f, 138 + lift * 0.02f, 52 + 30 * night);
        range(w, scroll, 0.045f, 520 + lift * 0.07f, 360, 190, 300, 31, FAR0, 0);
        mist(w, 520 + lift * 0.07f, 150, 0.85f);
        clouds(w, scroll, 0.08f, 262 + lift * 0.10f, 1250, 0.92f, 47, 0.75f);
        range(w, scroll, 0.11f, 620 + lift * 0.13f, 520, 230, 330, 77, MID0, 1);
        mist(w, 610 + lift * 0.13f, 170, 0.95f);
        birds(w, scroll, lift);
        hills(w, ht, scroll, 0.24f, 600 + lift * 0.24f);
        stand(w, ht, scroll, 0.50f, 690 + lift * 0.48f);
        if (high > 0.01f) palaces(w, scroll, lift, high);
    }

    private void stars(float w) {
        m.haze(w * 0.36f, 120, 760, 150, a(0x24C8B8F0, night)); // 天河
        for (int i = 0; i < 60; i++) {
            float x = h(i * 3 + 5) * w, y = h(i * 7 + 2) * 420, k = 0.45f + 0.55f * M.sin(time * (1.1f + h(i)) + i * 2.3f);
            m.disc(x, y, 1 + 1.4f * h(i * 11), a(0xFFFFF6E0, night * (0.25f + 0.5f * k)));
        }
    }

    /** 日头；被他一口口吃掉，吃满就只剩一圈日冕。夜里是一轮大月亮 */
    private void sun(float x, float y, float r) {
        float full = M.smooth(0.985f, 1, bite) * (1 - night);
        m.haze(x, y, r * 4.4f, r * 4.4f, a(c[HALO], 0.36f));
        m.haze(x, y, r * 2.1f, r * 2.1f, a(c[HALO], 0.55f));
        if (night < 0.5f && full > 0) {
            for (int i = 0; i < 18; i++) { // 吃满了，日冕才一缕缕地往外飘
                float t = i * M.TAU / 18 + time * 0.12f, far = r * 1.35f + 46 * h(i + (int) (time * 7)), cs = M.cos(t), sn = M.sin(t);
                m.line(x + cs * r * 1.06f, y + sn * r * 1.06f, x + cs * far, y + sn * far, 7, 1, a(0xFFFFFFFF, 0.9f * full), 0x00FFFFFF);
            }
        }
        m.disc(x, y, r, c[SUN]);
        m.arc(x, y, r * 1.10f, 1.6f, 0, M.TAU, false, a(c[SUN], 0.7f));
        if (night > 0.3f) {
            int crater = a(0xFFDCCBD8, 0.45f * night);
            m.disc(x - r * 0.3f, y - r * 0.2f, r * 0.2f, crater);
            m.disc(x + r * 0.35f, y + r * 0.1f, r * 0.13f, crater);
            m.disc(x - r * 0.05f, y + r * 0.45f, r * 0.16f, crater);
        }
        float e = bite * (1 - night);
        if (e > 0.02f) { // 黑日从右下一点点盖上来
            float off = (1 - e) * r * 2.05f, k = M.smooth(0, 0.12f, e);
            bite(x, y, r, x + off * 0.86f, y + off * 0.5f, r * 1.015f, a(M.mix(0xFF4A4460, 0xFF1C1430, e), k));
            if (full > 0) m.arc(x, y, r * 1.05f, 6 * full, 0, M.TAU, false, a(0xFFFFFFFF, full));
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

    private void clouds(float w, double scroll, float par, float y, float gap, float k, int seed, float show) {
        double px = scroll * par + time * 4 * k;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int n = (int) (i * 13 + seed);
            float x = (float) (i * gap - px) + h(n) * gap * 0.5f, s = k * (0.7f + 0.6f * h(n + 1));
            cloud(x, y + (h(n + 2) - 0.5f) * 110, s, n, show);
        }
    }

    /** 一朵云：平底，上头几个圆头；和天只差一点点 */
    private void cloud(float x, float y, float s, int n, float show) {
        float wide = 128 * s, tall = 50 * s;
        int lit = M.mix(c[SKY1], c[CLOUD0], show), low = M.mix(c[SKY1], c[CLOUD1], show * 0.5f);
        for (int i = 0; i < 6; i++) {
            float u = i / 5f * 2 - 1, r = tall * (0.42f + 0.40f * (1 - u * u) + 0.16f * h(n + i * 5)), cy = y - r * 0.55f - tall * 0.12f * (1 - u * u);
            m.oval(x + u * wide * 0.80f, cy, r * 1.2f, r, lit, M.mix(lit, low, 0.7f));
        }
        m.oval(x, y - 6 * s, wide * 1.34f, 14 * s, M.mix(lit, low, 0.35f), low);
    }

    private void mist(float w, float y, float tall, float k) {
        int on = a(c[SKY2], k), off = on & 0xFFFFFF;
        m.rect(-20, y - tall, w + 20, y, off, on);
        m.rect(-20, y, w + 20, y + 260, on, on);
    }

    /** 远远的一行鸟 */
    private void birds(float w, double scroll, float lift) {
        double span = w + 1900, x = 900 + time * 26 - scroll * 0.16;
        x -= span * Math.floor(x / span);
        int ink = a(c[TILE], 0.34f);
        for (int i = 0; i < 7; i++) {
            float bx = (float) x - 300 - Math.abs(i - 2) * 26 - i * 5, by = 210 + lift * 0.12f + (i - 2) * 13 + 5 * M.sin(time * 0.7f + i), f = 5 * M.sin(time * 6 + i * 0.8f);
            m.bend(bx - 11, by - f, bx - 5, by - 3, bx, by, 1, 2.2f, ink);
            m.bend(bx, by, bx + 5, by - 3, bx + 11, by - f, 2.2f, 1, ink);
        }
    }

    // ---------------------------------------------------------------- 远山

    private void range(float w, double scroll, float par, float base, float gap, float low, float high, int seed, int pal, float fold) {
        double px = scroll * par;
        long i0 = (long) Math.floor(px / gap) - 2;
        for (int pass = 0; pass < 2; pass++) { // 先画奇数的，偶数的压在前头
            for (long i = i0; i < i0 + (int) (w / gap) + 5; i++) {
                if ((i & 1) == pass) continue;
                int n = (int) (i * 7 + seed), where = place(fold > 0 ? 1 : 0, i);
                boolean karst = where == KARST;
                float tall = M.lerp(low, high, h(n)) * (pass == 0 ? 1.05f : 0.78f) * (where == TOWN ? 0.72f : where == GROVE ? 0.85f : 1);
                float half = gap * (karst ? 0.30f + 0.16f * h(n + 1) : 0.66f + 0.34f * h(n + 1));
                float x = (float) (i * gap - px) + (h(n + 2) - 0.5f) * gap * 0.4f;
                if (karst) { // 石林：细而陡，三两根一簇
                    peak(x - half * 1.1f, base, half * 0.8f, tall * 0.74f, n + 3, pal, fold, 1);
                    peak(x + half * 1.2f, base, half * 0.7f, tall * 0.58f, n + 5, pal, fold, 1);
                    peak(x, base, half, tall * 1.12f, n, pal, fold, 1);
                } else peak(x, base, half, tall, n, pal, fold, 0);
            }
        }
    }

    private static final int COLS = 20;
    private final float[] ridge = new float[COLS + 1];

    private void peak(float x, float base, float half, float tall, int n, int pal, float fold, float steep) {
        if (x + half < -20 || x - half > 2600) return;
        float skew = (h(n + 3) - 0.5f) * 0.5f;
        for (int i = 0; i <= COLS; i++) {
            float u = i / (float) COLS * 2 - 1, q = u < skew ? (u - skew) / (1 + skew) : (u - skew) / (1 - skew), k = 1 - Math.abs(q);
            float body = steep > 0 ? (float) Math.sqrt(M.smooth(0, 0.62f, k)) * (0.90f + 0.10f * k) : 0.62f * k * k * (3 - 2 * k) + 0.38f * k;
            float bump = 0.05f * M.sin(q * 8 + h(n + 4) * 6) * k + 0.028f * M.sin(q * 19 + h(n + 5) * 6) * k;
            ridge[i] = tall * Math.max(0, body + bump);
        }
        int c0 = c[pal], c1 = c[pal + 1], none = c1 & 0xFFFFFF;
        m.strip();
        for (int i = 0; i <= COLS; i++) {
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], k = t / tall;
            m.pair(px, base - t, M.mix(c1, c0, 0.35f + 0.65f * k), px, base - t * 0.42f, M.mix(c1, c0, 0.25f * k));
        }
        m.strip();
        for (int i = 0; i <= COLS; i++) {
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], k = t / tall;
            m.pair(px, base - t * 0.42f, M.mix(c1, c0, 0.25f * k), px, base, none);
        }
        if (fold <= 0) return;
        for (int j = 0; j < 3; j++) { // 几道极淡的褶子，看得出是山就够了
            int i = (int) ((0.26f + 0.24f * j + 0.06f * h(n + 20 + j)) * COLS);
            float px = x + half * (i / (float) COLS * 2 - 1), t = ridge[i], lean = half * (0.16f + 0.14f * h(n + 30 + j));
            int dark = a(M.mix(c0, c[TILE], 0.4f), 0.16f);
            m.quad(px, base - t + 3, px + lean * 0.6f, base - ridge[Math.min(COLS, i + 2)] + 5, px + lean * 1.2f, base - t * 0.50f, px + lean * 0.5f, base - t * 0.44f, dark, dark, dark & 0xFFFFFF, dark & 0xFFFFFF);
        }
    }

    /** 近丘和上头的人家：只有剪影 */
    private void hills(float w, float ht, double scroll, float par, float base) {
        if (base - 200 > ht) return;
        double px = scroll * par;
        int n = (int) (w / 30) + 2;
        int c0 = c[NEAR0], c1 = c[NEAR1];
        float gap = 260;
        long i0 = (long) Math.floor(px / gap) - 1;
        m.tintTo = M.mix(c0, c1, 0.25f);
        for (long i = i0; i < i0 + (int) (w / gap) + 3; i++) {
            int k = (int) (i * 17 + 5), where = place(2, i);
            double wx = i * gap + h(k) * 150;
            float x = (float) (wx - px), y = base - rise(wx) + 4, kind = h(k + 1);
            m.push();
            m.at(x, y, 0, 0.60f, 0.60f);
            m.tint = 0.66f;
            if (where == TOWN) {
                if (kind < 0.16f) pagoda(6);
                else if (kind < 0.8f) hamlet(k);
                else tree(k, where);
            } else if (where == FIELD) {
                if (kind < 0.10f) pagoda(5);
                else if (kind < 0.30f) hamlet(k);
                else tree(k, where);
            } else tree(k, where);
            m.tint = 0;
            m.pop();
        }
        m.strip();
        for (int i = -1; i <= n; i++) {
            float x = i * 30, y = base - rise(px + x);
            m.pair(x, y, c0, x, y + 170, c1);
        }
        m.strip();
        for (int i = -1; i <= n; i++) {
            float x = i * 30, y = base - rise(px + x);
            m.pair(x, y + 170, c1, x, Math.max(y + 171, ht + 40), c1);
        }
        // 梯田：一道道细细的田埂
        int line = a(c1, 0.75f);
        for (int j = 1; j < 5; j++) {
            m.strip();
            for (int i = -1; i <= n; i++) {
                float x = i * 30, y = base - rise(px + x) + 22 * j + 6 * M.sin((float) ((px + x) * 0.004 % M.TAU) + j * 1.3f);
                m.pair(x, y, line, x, y + 1.8f, line);
            }
        }
    }

    private static float rise(double x) {
        double k = x * 0.0021;
        return (float) (70 + 46 * Math.sin(k) + 26 * Math.sin(k * 2.3 + 1) + 10 * Math.sin(k * 5.1));
    }

    /** 半近不远的一层：竹海是一竿竿通天的竹，石林是挂着瀑布的石柱，水乡是一排山墙，田野是疏疏的树 */
    private void stand(float w, float ht, double scroll, float par, float base) {
        double px = scroll * par;
        float gap = 300;
        long i0 = (long) Math.floor(px / gap) - 2;
        for (long i = i0; i < i0 + (int) (w / gap) + 5; i++) {
            int k = (int) (i * 29 + 11), where = place(3, i);
            float x = (float) (i * gap - px) + h(k) * 170;
            int fog = M.mix(c[NEAR0], c[SOIL0], 0.12f), pale = M.mix(c[NEAR1], c[NEAR0], 0.35f);
            if (where == GROVE) {
                for (int j = 0; j < 4; j++) {
                    float sx = x + j * 78 + 30 * h(k + j), wide = 7 + 5 * h(k + j + 9), lean = (h(k + j + 3) - 0.5f) * 60 + 6 * M.sin(time * 0.7f + j + k), y0 = Math.min(ht + 30, base + 120);
                    int stem = M.mix(fog, pale, 0.35f + h(k + j + 5) * 0.6f);
                    if (y0 < -40) continue;
                    m.bend(sx, y0, sx + lean * 0.2f, 330, sx + lean, -40, wide, wide * 0.7f, stem);
                    for (float y = y0 - 60 * h(k + j); y > 0; y -= 92) {
                        float u = M.clamp((y0 - y) / (y0 + 40), 0, 1), jx = sx + lean * u * u;
                        m.line(jx - wide * 0.7f, y, jx + wide * 0.7f, y, 1.8f, pale);
                    }
                    if (j % 2 == 0) for (int q = 0; q < 4; q++) leaf(sx + lean * 0.6f, 120 + q * 74 + 40 * h(k + q), 40, 0.5f + q * 0.7f, stem, k + q);
                }
            } else if (where == KARST) {
                if (h(k + 1) < 0.3f) continue;
                float top = base - 330 - 190 * h(k + 2), half = 74 + 50 * h(k + 3);
                pillar(x, top, half, Math.max(top + 100, ht + 60), fog, pale, k);
                if (h(k + 4) < 0.55f) fall(x + half * 0.42f, top + 46, 26 + 16 * h(k + 5), Math.min(ht + 40, base + 60), 0.55f);
            } else if (where == TOWN) {
                m.push();
                m.at(x, Math.min(base + 40, ht + 200), 0, 1.25f, 1.25f);
                m.tintTo = pale;
                m.tint = 0.58f;
                gable(k);
                m.tint = 0;
                m.pop();
            } else if (h(k + 1) < 0.45f) {
                m.push();
                m.at(x, base + 30, 0, 1.15f, 1.15f);
                m.tintTo = fog;
                m.tint = 0.68f;
                tree(k, FIELD);
                m.tint = 0;
                m.pop();
            }
        }
    }

    private void leaf(float x, float y, float l, float t, int color, int n) {
        float s = 0.08f * M.sin(time * 1.4f + n);
        for (int i = -1; i <= 1; i++) {
            float b = t + i * 0.42f + s;
            m.bend(x, y, x + M.cos(b) * l * 0.5f, y + M.sin(b) * l * 0.35f, x + M.cos(b) * l, y + M.sin(b) * l * 0.7f + 6, 6, 0.6f, color);
        }
    }

    /** 石柱：上宽下窄，一层层横着的石纹，顶上几棵小松 */
    private void pillar(float x, float top, float half, float foot, int c0, int c1, int n) {
        for (int side = 0; side < 2; side++) { // 向光、背光两面
            m.strip();
            for (int i = 0; i <= 22; i++) {
                float u = i / 22f, y = M.lerp(top, foot, u), w = half * waist(u, n) * (i == 0 ? 0.62f : i == 1 ? 0.90f : 1), split = x + half * (0.24f + 0.10f * M.sin(u * 13 + n));
                int k = M.mix(c0, c1, u * u);
                if (side == 0) m.pair(x - w, y + (i == 0 ? 4 : 0), M.mix(k, c1, 0.35f), split, y, k);
                else m.pair(split, y, M.mix(k, c[SOIL0], 0.14f * (1 - u)), x + w * 0.94f, y + (i == 0 ? 7 : 0), M.mix(k, c[SOIL0], 0.05f));
            }
        }
        for (int i = 0; i < 7; i++) {
            float u = 0.05f + 0.11f * i + 0.03f * h(n + i), y = M.lerp(top, foot, u), w = half * waist(u, n), from = -0.96f + 0.5f * h(n + i * 3), to = from + 0.5f + 0.5f * h(n + i * 5);
            m.bend(x + w * from, y, x + w * (from + to) / 2, y + 5, x + w * Math.min(0.9f, to), y + 1, 2.4f, 0.8f, a(c1, 0.75f * (1 - u)));
        }
        m.push();
        m.at(x - half * 0.2f, top + 5, 0, 0.52f, 0.52f);
        m.tintTo = c0;
        m.tint = 0.5f;
        pine(n, 0);
        m.at(half * 0.9f, 2, 0, 0.6f, 0.6f);
        pine(n + 7, 0);
        m.tint = 0;
        m.pop();
    }

    private static float waist(float u, int n) {
        return (0.86f + 0.10f * M.sin(u * 8 + n) + 0.05f * M.sin(u * 23 + n * 2)) * (1 - 0.24f * u);
    }

    /** 一匹瀑布：从 (x,y) 挂到 foot，两边化开，水纹往下走 */
    private void fall(float x, float y, float wide, float foot, float k) {
        if (foot <= y) return;
        int on = a(c[CLOUD0], 0.85f * k), off = on & 0xFFFFFF, low = a(c[CLOUD0], 0.30f * k);
        m.quad(x - wide * 0.5f, y, x - wide * 0.18f, y - 3, x - wide * 0.24f, foot, x - wide * 0.8f, foot, off, on, low, off);
        m.quad(x - wide * 0.18f, y - 3, x + wide * 0.18f, y - 3, x + wide * 0.24f, foot, x - wide * 0.24f, foot, on, on, low, low);
        m.quad(x + wide * 0.18f, y - 3, x + wide * 0.5f, y, x + wide * 0.8f, foot, x + wide * 0.24f, foot, on, off, off, low);
        for (int i = 0; i < 7; i++) {
            float px = x + (h(i * 3 + 1) - 0.5f) * wide * 0.7f, u = (time * (0.7f + 0.3f * h(i)) + h(i * 7)) % 1, py = M.lerp(y, foot, u * u);
            m.line(px, py, px, Math.min(foot, py + 50 + 70 * u), 2.4f, 1, a(c[FAR0], 0.55f * k), a(c[FAR0], 0));
        }
        m.haze(x, foot - 10, wide * 1.9f, 40, a(c[CLOUD0], 0.8f * k));
    }

    /** 云上的宫阙，隔着雾只见轮廓 */
    private void palaces(float w, double scroll, float lift, float high) {
        double px = scroll * 0.16;
        float gap = 760, base = 452 + (DECK - lift) * 0.12f;
        long i0 = (long) Math.floor(px / gap) - 1;
        m.fade = high * 0.9f;
        m.tintTo = M.mix(c[MID1], c[SKY2], 0.25f);
        for (long i = i0; i < i0 + (int) (w / gap) + 3; i++) {
            int k = (int) (i * 41 + 7);
            float x = (float) (i * gap - px) + h(k) * 260;
            m.push();
            m.at(x, base + 50 * h(k + 1), 0, 1.35f, 1.35f);
            m.tint = 0.72f;
            if (h(k + 2) < 0.4f) pagoda(4);
            else {
                m.rect(-96, -54, 96, 40, c[WALL], c[WALL]);
                eave(0, -46, 128, 40, c[TILE], c[TILE]);
                m.rect(-56, -112, 56, -74, c[WALL], c[WALL]);
                eave(0, -106, 80, 34, c[TILE], c[TILE]);
            }
            m.tint = 0;
            m.pop();
            cloud(x - 60, base + 60, 1.6f, k, 1);
            cloud(x + 120, base + 74, 1.3f, k + 3, 1);
        }
        m.fade = 1;
    }

    // ---------------------------------------------------------------- 花木屋宇（局部坐标：脚下是原点，y 向上为负）

    private void pagoda(int floors) {
        float wide = 74, y = 0;
        int wall = c[WALL], roof = c[TILE], dark = M.mix(roof, c[SOIL2], 0.4f);
        for (int i = 0; i < floors; i++) {
            m.rect(-wide * 0.36f, y - 40, wide * 0.36f, y, wall, M.mix(wall, c[STONE], 0.35f));
            m.rect(-wide * 0.09f, y - 30, wide * 0.09f, y, night > 0.4f ? 0xFFE8B868 : dark);
            eave(0, y - 36, wide * 0.62f, 18, roof, dark);
            y -= 50;
            wide *= 0.86f;
        }
        m.line(0, y + 14, 0, y - 34, 5, 1.5f, roof, roof);
    }

    /** 飞檐：两角翘起来的一层瓦 */
    void eave(float x, float y, float half, float tall, int above, int below) {
        m.strip();
        for (int i = 0; i <= 12; i++) {
            float u = i / 6f - 1, q = Math.abs(u), top = y - tall * (1 - q * 0.95f) + tall * 0.10f * M.sin(q * M.PI), low = y + tall * 0.20f - tall * 0.95f * q * q * q * q;
            m.pair(x + u * half, Math.min(top, low - 1), above, x + u * half * 1.02f, low, below);
        }
    }

    /** 三两间屋，挨着一棵树 */
    private void hamlet(int n) {
        for (int i = 0; i < 2 + (int) (2 * h(n + 8)); i++) {
            float x = i * 78 - 60, wide = 62 + 26 * h(n + i), tall = 42 + 22 * h(n + i + 3);
            m.rect(x - wide * 0.5f, -tall, x + wide * 0.5f, 6, c[WALL], M.mix(c[WALL], c[STONE], 0.3f));
            m.rect(x - wide * 0.22f, -tall * 0.66f, x - wide * 0.06f, -tall * 0.34f, night > 0.4f ? 0xFFE8B868 : c[TILE]);
            eave(x, -tall + 6, wide * 0.66f, 24, c[TILE], M.mix(c[TILE], c[SOIL2], 0.35f));
        }
        if (h(n + 5) < 0.5f && night < 0.5f) smoke(n);
    }

    private void smoke(int n) {
        for (int i = 0; i < 5; i++) {
            float u = (time * 0.09f + i / 5f + h(n)) % 1;
            m.haze(-44 + 26 * u + 8 * M.sin(u * 7 + n), -66 - 130 * u, 9 + 20 * u, 9 + 16 * u, a(c[CLOUD0], 0.6f * (1 - u)));
        }
    }

    /** 马头墙：水乡一排排高低错落的山墙 */
    private void gable(int n) {
        for (int i = 0; i < 3; i++) {
            float x = i * 96 - 100, wide = 88, tall = 150 + 70 * h(n + i);
            m.rect(x - wide / 2, -tall, x + wide / 2, 260, c[WALL], M.mix(c[WALL], c[STONE], 0.4f));
            for (int j = 0; j < 3; j++) { // 阶梯样的墙头
                float q = wide * (0.5f - 0.16f * j), y = -tall - j * 20;
                m.rect(x - q, y - 20, x + q, y, c[WALL], c[WALL]);
                m.rect(x - q - 6, y - 25, x + q + 6, y - 18, c[TILE], c[TILE]);
            }
            if (h(n + i + 6) < 0.7f) m.rect(x - 9, -tall + 40, x + 9, -tall + 66, night > 0.4f ? 0xFFE8B868 : M.mix(c[TILE], c[WALL], 0.3f));
        }
    }

    void tree(int n, int where) {
        float r = h(n + 7), sway = 3 * M.sin(time * 1.1f + n);
        if (where == GROVE) {
            if (r < 0.82f) bamboo(n);
            else pine(n, sway);
        } else if (where == KARST) {
            if (r < 0.80f) pine(n, sway);
            else crown(n, sway);
        } else if (where == TOWN) {
            if (r < 0.55f) willow(n, sway);
            else crown(n, sway);
        } else if (r < 0.22f) pine(n, sway);
        else if (r < 0.32f) bamboo(n);
        else crown(n, sway);
    }

    /** 圆冠的树，颜色跟着季节 */
    private void crown(int n, float sway) {
        float tall = 120 + 60 * h(n + 1), lean = (h(n + 2) - 0.5f) * 50;
        int bark = c[TRUNK], lit = c[LEAF0], deep = c[LEAF1];
        m.bend(0, 4, lean * 0.1f, -tall * 0.5f, lean + sway * 0.4f, -tall * 0.86f, 13, 5, bark);
        m.bend(lean * 0.2f, -tall * 0.42f, lean * 0.2f + 26, -tall * 0.6f, lean + 48 + sway * 0.6f, -tall * 0.80f, 6, 2.6f, bark);
        m.bend(lean * 0.15f, -tall * 0.50f, lean * 0.2f - 22, -tall * 0.62f, lean - 44 + sway * 0.6f, -tall * 0.86f, 6, 2.6f, bark);
        float cx = lean + sway, cy = -tall;
        for (int i = 0; i < 7; i++) {
            float t = i * M.TAU / 7 + h(n + 9) * 3, rr = 28 + 14 * h(n + 11 + i);
            m.oval(cx + M.cos(t) * 48, cy + M.sin(t) * 25 + 8, rr, rr * 0.84f, M.mix(deep, lit, 0.30f), deep);
        }
        m.oval(cx - 4, cy - 6, 48, 34, lit, M.mix(lit, deep, 0.7f));
        for (int i = 0; i < 5; i++) {
            float t = i * M.TAU / 5 + h(n + 19) * 3, rr = 11 + 9 * h(n + 21 + i);
            m.oval(cx - 9 + M.cos(t) * 32, cy - 11 + M.sin(t) * 17, rr, rr * 0.8f, M.mix(lit, c[CLOUD0], 0.22f), lit);
        }
    }

    /** 垂柳：几根枝子先往上挑，再一缕缕垂到地 */
    private void willow(int n, float sway) {
        float tall = 170 + 50 * h(n + 1), lean = (h(n + 2) - 0.5f) * 60;
        int deep = M.mix(c[PINE], c[LEAF1], 0.35f), lit = M.mix(c[LEAF0], c[PINE], 0.35f), bark = c[TRUNK];
        m.bend(0, 4, -lean * 0.4f, -tall * 0.4f, lean * 0.3f, -tall * 0.72f, 17, 9, bark);
        for (int i = 0; i < 5; i++) {
            float u = i / 4f * 2 - 1, bx = lean * 0.3f + u * 66, by = -tall * (1.02f - 0.16f * u * u);
            m.bend(lean * 0.3f, -tall * 0.68f, lean * 0.3f + u * 24, by - 8, bx, by, 7, 2.4f, bark);
        }
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 13; i++) {
            float u = i / 12f * 2 - 1, x = lean * 0.3f + u * 74, top = -tall * (1.05f - 0.20f * u * u) + 9 * h(n + i + pass * 20), l = tall * (0.52f + 0.38f * h(n + i * 3 + pass)) * (1 - 0.18f * u * u), s = (7 + 5 * h(n + i)) * M.sin(time * 1.2f + i * 0.5f + n);
            if (pass == 0) m.oval(x * 0.86f, top + 8, 17, 12, lit, deep);
            m.bend(x * 0.86f, top, x + u * 20, top + l * 0.25f, x + u * 16 + s, top + l, pass == 0 ? 11 : 6, 1.6f, pass == 0 ? deep : i % 2 == 0 ? lit : M.mix(lit, deep, 0.5f));
        }
    }

    /** 松：一层层平展的针叶，像画里那样 */
    private void pine(int n, float sway) {
        float tall = 170 + 50 * h(n + 1), lean = (h(n + 2) - 0.5f) * 80;
        m.bend(0, 4, -lean * 0.5f, -tall * 0.45f, lean, -tall, 13, 4, c[TRUNK]);
        int deep = c[PINE], lit = M.mix(deep, c[EDGE], 0.22f);
        for (int i = 0; i < 5; i++) {
            float u = i / 4f, side = i % 2 == 0 ? 1 : -1, y = -tall * (0.48f + 0.54f * u), x = M.lerp(-lean * 0.2f, lean, u) + side * (28 - 18 * u) + sway * u, rx = 58 - 26 * u;
            m.oval(x, y, rx, 12, lit, deep);
            m.oval(x - side * 14, y - 8, rx * 0.62f, 9, M.mix(lit, c[EDGE], 0.12f), lit);
        }
    }

    private void bamboo(int n) {
        int stem = M.mix(c[PINE], c[EDGE], 0.18f), dark = c[PINE];
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * 18, tall = 170 + 90 * h(n + i * 3), top = x + (h(n + i) - 0.5f) * 50 + 7 * M.sin(time * 1.3f + i + n);
            m.bend(x, 4, x, -tall * 0.6f, top, -tall, 7, 2.6f, stem);
            for (int j = 1; j < 6; j++) {
                float u = j / 6f, jx = M.lerp(x, top, u * u), jy = -tall * u;
                m.line(jx - 5, jy, jx + 5, jy, 1.8f, M.mix(stem, c[EDGE], 0.35f));
            }
            for (int j = 0; j < 4; j++) leaf(top, -tall + j * 16, 34 + 8 * h(n + j), j % 2 == 0 ? 0.3f : 2.7f, dark, n + i + j);
        }
    }

    // ---------------------------------------------------------------- 脚下

    /** 坡上的花木摆设，画在坡的后头 */
    void groves(View v, Road road, float left, float right) {
        float gap = 300;
        double from = origin + v.camX + left - 260;
        long i0 = (long) Math.floor(from / gap);
        for (long i = i0; (float) (i * gap - origin) < v.camX + right + 260; i++) {
            int n = (int) (i * 23 + 9), where = place(4, i);
            if (h(n) < 0.30f) continue;
            float x = (float) (i * gap - origin) + h(n + 1) * 190;
            Road.Slab s = null;
            for (int k = 0; k < road.size; k++) {
                Road.Slab q = road.get(k);
                if (q.kind == Road.HILL && q.x0 + (q.joined ? 0 : 100) < x && q.x1 - (q.joins ? 0 : 100) > x) s = q;
            }
            if (s == null) continue;
            float k = 0.95f + 0.35f * h(n + 3), kind = h(n + 2);
            m.push();
            m.at(v.sx(x, 0), v.sy(s.at(x), 0) + 8, 0, k, k);
            m.tintTo = c[NEAR1];
            m.tint = 0.30f;
            if (where == TOWN && kind < 0.26f) moonGate(n);
            else if (where == TOWN && kind < 0.42f) lampPost();
            else if (where == KARST && kind < 0.30f) rocks(n, 1.3f);
            else if (where == GROVE && kind < 0.16f) rocks(n, 0.9f);
            else if (where == FIELD && kind < 0.10f) banner(n);
            else if (where == FIELD && kind < 0.24f) haystack(n);
            else tree(n, where);
            m.tint = 0;
            m.pop();
        }
    }

    private void rocks(int n, float k) {
        for (int i = 0; i < 3; i++) {
            float x = (i - 1) * 40 * k, w = (30 + 18 * h(n + i)) * k, t = (44 + 50 * h(n + i + 4)) * k;
            m.quad(x - w, 6, x - w * 0.55f, -t * 0.8f, x + w * 0.2f, -t, x + w * 0.1f, 6, M.mix(c[STONE], c[EDGE], 0.2f));
            m.quad(x + w * 0.1f, 6, x + w * 0.2f, -t, x + w * 0.8f, -t * 0.55f, x + w, 6, c[STONE]);
        }
    }

    private void haystack(int n) {
        int lit = M.mix(c[GRASS], c[EDGE], 0.45f), low = M.mix(c[GRASS], c[STONE], 0.4f);
        for (int i = 0; i < 2; i++) {
            float x = i * 84 - 30, r = 40 + 10 * h(n + i);
            m.strip();
            for (int j = 0; j <= 8; j++) {
                float u = j / 4f - 1;
                m.pair(x + u * r * 0.86f, -r * 1.5f * (1 - Math.abs(u) * 0.9f), lit, x + u * r, 6, low);
            }
        }
    }

    /** 园林的月洞门 */
    private void moonGate(int n) {
        int wall = c[WALL], shade = M.mix(wall, c[STONE], 0.35f);
        m.rect(-150, -124, -52, 6, wall, shade);
        m.rect(52, -124, 150, 6, wall, shade);
        m.rect(-52, -124, 52, -112, wall, wall);
        m.strip();
        for (int i = 0; i <= 14; i++) { // 圆洞上头那一块
            float u = i / 7f - 1;
            m.pair(u * 52, -114, wall, u * 52, -58 - 52 * (float) Math.sqrt(Math.max(0, 1 - u * u)), wall);
        }
        m.arc(0, -56, 53, 6, M.PI * 0.86f, M.PI * 2.14f, false, c[STONE]);
        eave(0, -120, 172, 20, c[TILE], M.mix(c[TILE], c[SOIL2], 0.3f));
        for (int i = 0; i < 2; i++) m.rect(-118 + i * 206, -84, -92 + i * 206, -58, M.mix(c[TILE], wall, 0.4f));
    }

    private void lampPost() {
        m.rod(0, 6, 0, -76, 9, 7, c[STONE]);
        m.rect(-15, -104, 15, -76, night > 0.4f ? 0xFFF0C878 : c[WALL], c[STONE]);
        eave(0, -100, 28, 16, c[STONE], c[STONE]);
        m.rect(-16, -2, 16, 6, c[STONE], c[STONE]);
        if (night > 0.4f) m.haze(0, -90, 60, 60, a(0x60FFD890, night));
    }

    /** 酒旗 */
    private void banner(int n) {
        m.rod(0, 4, 0, -190, 6, 4, c[TRUNK]);
        int cloth = M.mix(c[LEAF1], c[WALL], 0.25f);
        m.strip();
        for (int i = 0; i <= 8; i++) {
            float u = i / 8f, wave = 8 * u * M.sin(time * 4 - u * 4 + n);
            m.pair(4 + u * 62, -184 + wave, cloth, 4 + u * 62, -132 + wave + (i % 2 == 0 ? 0 : 6) * u, M.mix(cloth, c[STONE], 0.3f));
        }
    }

    /** 世界层：upper 是云层以上的那些。v 是镜头，画面上看得见的横坐标从 left 到 right（已经除过缩放） */
    void ground(View v, Road road, float left, float right, float bottom, boolean upper) {
        if (!upper) for (Road.Gust g : road.gusts) if (g.live) gust(v, g, left, right);
        for (int pass = 0; pass < 2; pass++) { // 半空的先画，地面压在前头
            for (int i = 0; i < road.size; i++) {
                Road.Slab s = road.get(i);
                float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0);
                if (x1 < left - 120 || x0 > right + 120 || (s.kind == Road.HILL) != (pass == 1) || (s.y[0] > DECK - 60) != upper) continue;
                switch (s.kind) {
                    case Road.HILL:
                        hill(v, s, left, right, bottom);
                        break;
                    case Road.ROOF:
                        roof(v, s, bottom);
                        break;
                    case Road.CLOUD:
                        cloudlet(v, s);
                        break;
                    case Road.POLE:
                        pole(v, s, bottom);
                        break;
                    case Road.DRUM:
                        drum(v, s, bottom);
                        break;
                    case Road.ISLE:
                        isle(v, s, bottom);
                        break;
                    case Road.BRIDGE:
                        bridge(v, s, bottom);
                        break;
                    default:
                        spring(v, s, bottom);
                }
            }
        }
    }

    private static float edge(float depth, float seed) {
        return 6 + 18 * M.noise(depth * 0.020f + seed * 40) + 9 * M.noise(depth * 0.07f + seed * 9) + depth * 0.10f - 14 * M.smooth(24, 0, depth);
    }

    private static final float[] DEPTH = {0, 20, 120, 330, 900};

    private void hill(View v, Road.Slab s, float left, float right, float bottom) {
        float from = Math.max(s.x0, v.camX + left - 40), to = Math.min(s.x1, v.camX + right + 40);
        if (to <= from) return;
        int n = Math.max(1, (int) Math.ceil((to - from) / 26));
        boolean cutL = !s.joined && from <= s.x0 + 0.5f, cutR = !s.joins && to >= s.x1 - 0.5f;
        for (int k = 0; k < DEPTH.length - 1; k++) {
            m.strip();
            int hi = k == 0 ? c[GRASS] : k == 1 ? c[SOIL0] : k == 2 ? c[SOIL1] : c[SOIL2], lo = k == 0 ? M.mix(c[GRASS], c[SOIL0], 0.6f) : k == 1 ? c[SOIL1] : c[SOIL2];
            for (int i = 0; i <= n; i++) {
                float x = M.lerp(from, to, i / (float) n), g = s.at(x), a0 = x, a1 = x;
                if (cutL && i == 0) {
                    a0 += edge(DEPTH[k], s.seed);
                    a1 += edge(DEPTH[k + 1], s.seed);
                } else if (cutR && i == n) {
                    a0 -= edge(DEPTH[k], s.seed + 1);
                    a1 -= edge(DEPTH[k + 1], s.seed + 1);
                }
                int c0 = hi;
                if (k == 0) {
                    float w = wither[cell(x)];
                    if (w > 0) c0 = M.mix(c0, 0xFF4A4060, w * 0.9f);
                }
                m.pair(v.sx(a0, 0), v.sy(g - DEPTH[k], 0), c0, v.sx(a1, 0), v.sy(g - DEPTH[k + 1], 0), lo);
            }
        }
        strata(v, s, from, to, n, cutL, cutR);
        tufts(v, s, from, to);
        // 能踩的地方，都有这一道亮边
        m.strip();
        for (int i = 0; i <= n; i++) {
            float x = M.lerp(from, to, i / (float) n), y = v.sy(s.at(x), 0), in = cutL && i == 0 ? edge(0, s.seed) : cutR && i == n ? -edge(0, s.seed + 1) : 0;
            float w = wither[cell(x)];
            int line = M.mix(c[EDGE], 0xFF8878A8, w * 0.8f);
            m.pair(v.sx(x + in, 0), y - 3, line, v.sx(x + in, 0), y + 2.4f, line);
        }
        if (cutL) vines(v, s, s.x0 + 14, 1);
        if (cutR) vines(v, s, s.x1 - 14, -1);
    }

    /** 土里的层理和嵌着的石头，只比土色亮一点点 */
    private void strata(View v, Road.Slab s, float from, float to, int n, boolean cutL, boolean cutR) {
        int line = a(M.mix(c[SOIL0], c[EDGE], 0.35f), 0.30f);
        for (int k = 0; k < 3; k++) {
            m.strip();
            for (int i = 0; i <= n; i++) {
                float x = M.lerp(from, to, i / (float) n), wx = (float) ((origin + x) % 100000.0), d = 58 + k * 84 + 16 * M.sin(wx * (0.007f - 0.0013f * k) + k * 2) + 6 * M.sin(wx * 0.021f + k);
                float in = cutL && i == 0 ? edge(d, s.seed) : cutR && i == n ? -edge(d, s.seed + 1) : 0, y = v.sy(s.at(x) - d, 0), t = 1.2f + 1.6f * M.noise(wx * 0.013f + k * 7);
                m.pair(v.sx(x + in, 0), y, line, v.sx(x + in, 0), y + t, line);
            }
        }
        double base = origin;
        float gap = 118;
        for (long i = (long) Math.floor((base + from) / gap); i * gap - base < to; i++) {
            int q = (int) (i * 37 + 17), where = place(5, Math.floorDiv(i, 3L));
            float x = (float) (i * gap - base) + h(q) * 60;
            if (x < s.x0 + (s.joined ? 0 : 60) || x > s.x1 - (s.joins ? 0 : 60)) continue;
            float sx = v.sx(x, 0), top = v.sy(s.at(x), 0);
            int lit = M.mix(c[SOIL0], c[EDGE], 0.16f), dim = M.mix(c[SOIL1], c[SOIL0], 0.5f);
            if (where == TOWN) { // 石板驳岸：一块块砌起来的
                for (int r = 0; r < 3; r++) {
                    float y = top + 26 + r * 25, o = (r & 1) * 30;
                    m.rect(sx - 56 + o, y, sx - 3 + o, y + 21, a(lit, 0.50f), a(dim, 0.55f));
                    m.rect(sx + 3 + o, y, sx + 54 + o, y + 21, a(dim, 0.55f), a(dim, 0.4f));
                }
            } else if (h(q + 1) < 0.62f) { // 半埋的石头
                float d = 44 + 150 * h(q + 2), r = 10 + 17 * h(q + 3);
                m.oval(sx, top + d, r * 1.4f, r, lit, dim);
                m.oval(sx - r * 0.3f, top + d - r * 0.3f, r * 0.7f, r * 0.4f, a(c[EDGE], 0.14f), 0);
                if (h(q + 4) < 0.5f) m.oval(sx + r * 1.7f, top + d + r * 0.5f, r * 0.7f, r * 0.5f, dim, dim);
            }
            if (where == GROVE && h(q + 5) < 0.5f) m.bend(sx + 40, top + 16, sx + 46, top + 50, sx + 34, top + 92, 3, 0.8f, a(lit, 0.7f)); // 须根
            if (where == KARST) m.line(sx + 30, top + 22, sx + 44 + 10 * h(q), top + 110, 2.4f, 0.6f, a(lit, 0.6f), a(lit, 0));
        }
    }

    /** 崖沿垂下来的藤 */
    private void vines(View v, Road.Slab s, float x, float dir) {
        float y = v.sy(s.at(x), 0);
        for (int i = 0; i < 3; i++) {
            float l = 46 + 60 * h((int) (s.seed * 900) + i), px = v.sx(x, 0) + dir * i * 11, sway = 5 * M.sin(time * 1.3f + i + s.seed * 9);
            m.bend(px, y + 2, px - dir * 5, y + l * 0.5f, px + sway, y + l, 3, 1.2f, c[PINE]);
            for (int j = 1; j < 4; j++) m.oval(px + sway * j / 4f - dir * 3, y + l * j / 4f, 5, 3.4f, M.mix(c[PINE], c[GRASS], 0.4f), c[PINE]);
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
            int o = (int) (i & CELLS - 1), where = place(5, Math.floorDiv(i, 14L) + 1000000);
            float w = wither[o], b = bloom[o], sx = v.sx(x, 0), sy = v.sy(s.at(x), 0) + 3;
            float tall = (8 + 13 * h(n + 1)) * (1 - 0.55f * w) * (where == TOWN ? 0.5f : 1), lean = 3.2f * M.sin(time * 2.0f + i * 0.7f) - 11 * w;
            int root = M.mix(c[GRASS], 0xFF453C5C, w * 0.8f), tip = M.mix(M.mix(c[GRASS], c[EDGE], 0.5f), 0xFF7A6C98, w * 0.9f);
            if (h(n + 2) < (where == TOWN ? 0.3f : 0.72f)) {
                m.line(sx, sy, sx + lean, sy - tall, 4.6f, 0.6f, root, tip);
                m.line(sx + 5, sy, sx + 8 + lean * 0.8f, sy - tall * 0.72f, 4, 0.6f, root, tip);
                m.line(sx - 5, sy, sx - 8 + lean * 0.8f, sy - tall * 0.64f, 4, 0.6f, root, tip);
            }
            float wild = h(n + 4) < 0.07f ? 1 - w : 0, grown = Math.max(h(n + 5) < 0.5f ? b : 0, wild); // 他走过的地方，枯了又开
            if (grown > 0.02f) {
                float stem = 12 + 10 * h(n + 6), k = grown * (1 + 0.5f * M.sin(M.PI * Math.min(1, grown)));
                float fx = sx + lean * 1.2f + 2, fy = sy - stem * Math.min(1, grown * 1.2f), r = (3.0f + 1.8f * h(n + 8)) * k;
                m.line(sx, sy, fx, fy, 2, 1.4f, c[GRASS], c[GRASS]);
                int petal = h(n + 9) < 0.55f ? c[BLOOM] : c[LEAF0];
                for (int p = 0; p < 5; p++) {
                    float t = p * M.TAU / 5 + n;
                    m.disc(fx + M.cos(t) * r, fy + M.sin(t) * r, r * 0.8f, petal);
                }
                m.disc(fx, fy, r * 0.6f, M.mix(c[GRASS], c[EDGE], 0.3f));
            }
        }
    }

    // ---------------------------------------------------------------- 半空的落脚处

    private void rim(float x0, float x1, float y, float up) {
        m.strip();
        for (int i = 0; i <= 16; i++) {
            float u = i / 8f - 1, q = Math.abs(u), lift = up * q * q * q * q * q * q, x = M.lerp(x0, x1, i / 16f);
            m.pair(x, y - 3 - lift, c[EDGE], x, y + 2.6f - lift, c[EDGE]);
        }
    }

    /** 浮岛：上头是草，底下是倒挂的石头，一面向光一面背光，拖着须根；大的还流着一线水 */
    private void isle(View v, Road.Slab s, float bottom) {
        float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0), half = (x1 - x0) / 2, cx = (x0 + x1) / 2, sink = s.press;
        int n = (int) (s.seed * 9999), cols = Math.max(4, (int) (half / 40));
        float deep = Math.min(200, 58 + half * 0.55f), yc = v.sy(s.y[0] + sink, 0);
        int lit = M.mix(c[SOIL0], c[EDGE], 0.13f), dim = M.mix(c[SOIL0], c[SOIL1], 0.75f), haze = M.mix(c[SOIL0], c[NEAR0], 0.42f);
        if (half > 150 && s.seed < 0.45f) fall(x0 + half * 0.35f, yc + 26, 22, yc + 330, 0.8f);
        // 底下一块块倒锥形的石头，前后错开
        for (int i = 0; i <= cols; i++) {
            int k = i * 2 <= cols ? i * 2 : (i * 2 - cols - 1) | 1; // 先画隔着的，再填当中的，石头才有前有后
            float u = (k + 0.5f) / (cols + 1) * 2 - 1, px = cx + u * half * 0.93f, e = (float) Math.sqrt(Math.max(0, 1 - u * u)), w = half / cols * (1.30f + 0.5f * h(n + k));
            float wx = M.lerp(s.x0, s.x1, (u * 0.93f + 1) / 2), y = v.sy(s.at(wx) + sink, 0) + 8, d = deep * (0.26f + 0.74f * e * e) * (0.72f + 0.45f * h(n + k * 3)), tip = px - u * w * 0.5f + (h(n + k * 5) - 0.5f) * w * 0.4f, ridge = px - w * 0.12f, blunt = w * (0.16f + 0.12f * h(n + k * 7));
            int bot = M.mix(dim, haze, 0.55f);
            m.quad(px - w, y, ridge, y, tip, y + d, tip - blunt, y + d * 0.94f, lit, lit, bot, M.mix(bot, haze, 0.4f));
            m.tri(px - w, y, tip - blunt, y + d * 0.94f, px - w * 0.94f, y + d * 0.42f, M.mix(lit, haze, 0.25f));
            m.quad(ridge, y, px + w, y, tip + blunt * 1.3f, y + d * 0.90f, tip, y + d, dim, dim, M.mix(bot, dim, 0.4f), bot);
            m.tri(px + w, y, px + w * 0.90f, y + d * 0.46f, tip + blunt * 1.3f, y + d * 0.90f, M.mix(dim, haze, 0.18f));
        }
        for (int i = 0; i < 4; i++) {
            float u = (i + 0.5f) / 4 * 1.5f - 0.75f, px = cx + u * half, l = 22 + 34 * h(n + i + 9), ry = yc + deep * (0.30f + 0.5f * (1 - Math.abs(u)));
            m.bend(px, ry, px + 3, ry + l * 0.5f, px + 6 * M.sin(time * 1.2f + i + n), ry + l, 2.4f, 0.8f, c[PINE]);
        }
        cols = Math.max(8, (int) (half / 12));
        m.strip();
        for (int i = 0; i <= cols; i++) { // 草皮，边上垂下来
            float wx = M.lerp(s.x0, s.x1, i / (float) cols), y = v.sy(s.at(wx) + sink, 0);
            m.pair(v.sx(wx, 0), y, c[GRASS], v.sx(wx, 0), y + 12 + 9 * h(n + i * 3), M.mix(c[GRASS], c[SOIL0], 0.55f));
        }
        for (int i = 0; i < half / 26; i++) {
            float wx = M.lerp(s.x0 + 8, s.x1 - 8, h(n + i * 11)), x = v.sx(wx, 0), y = v.sy(s.at(wx) + sink, 0), l = 6 + 9 * h(n + i * 13), w = 3 * M.sin(time * 2 + i);
            m.line(x, y + 1, x + w, y - l, 4, 0.6f, c[GRASS], M.mix(c[GRASS], c[EDGE], 0.5f));
            m.line(x + 5, y + 1, x + 8 + w, y - l * 0.7f, 3.4f, 0.6f, c[GRASS], M.mix(c[GRASS], c[EDGE], 0.5f));
        }
        if (half > 110) { // 岛上长点什么
            float wx = M.lerp(s.x0, s.x1, 0.22f + 0.5f * h(n + 3)), kind = h(n + 4);
            m.push();
            m.at(v.sx(wx, 0), v.sy(s.at(wx) + sink, 0) + 4, 0, 0.62f, 0.62f);
            m.tintTo = c[NEAR1];
            m.tint = 0.26f;
            if (kind < 0.18f) lampPost();
            else if (kind < 0.34f) rocks(n, 0.8f);
            else tree(n, kind < 0.6f ? KARST : FIELD);
            m.tint = 0;
            m.pop();
        }
        m.strip();
        for (int i = 0; i <= cols; i++) {
            float wx = M.lerp(s.x0, s.x1, i / (float) cols), y = v.sy(s.at(wx) + sink, 0);
            m.pair(v.sx(wx, 0), y - 3, c[EDGE], v.sx(wx, 0), y + 2.4f, c[EDGE]);
        }
    }

    /** 石拱桥：桥面拱起，桥洞底下另有一条路 */
    private void bridge(View v, Road.Slab s, float bottom) {
        int cols = Math.max(16, (int) ((s.x1 - s.x0) / 40));
        float low = v.sy(Math.min(s.y[0], s.y[s.n - 1]), 0), span = v.sx(s.x1, 0) - v.sx(s.x0, 0);
        int arches = Math.max(1, Math.round(span / 430));
        m.strip();
        for (int i = 0; i <= cols * 2; i++) {
            float u = i / (cols * 2f), wx = M.lerp(s.x0, s.x1, u), y = v.sy(s.at(wx), 0), q = (u * arches) % 1, hole = Math.abs(q * 2 - 1);
            float under = hole < 0.86f ? y + 34 + 150 * (1 - (float) Math.sqrt(1 - hole * hole / 0.74f)) : bottom + 40;
            m.pair(v.sx(wx, 0), y, M.mix(c[STONE], c[SOIL0], 0.35f), v.sx(wx, 0), Math.min(bottom + 40, under), M.mix(c[SOIL0], c[SOIL1], 0.4f));
        }
        for (int i = 0; i < cols; i++) { // 栏杆、桥面的石缝
            float wx = M.lerp(s.x0, s.x1, (i + 0.5f) / cols), x = v.sx(wx, 0), y = v.sy(s.at(wx), 0);
            m.line(x, y + 4, x, y + 26, 1.4f, a(c[EDGE], 0.22f));
            m.rod(x, y, x, y - 30, 6, 5, M.mix(c[STONE], c[NEAR0], 0.35f));
        }
        m.strip();
        for (int i = 0; i <= cols; i++) {
            float wx = M.lerp(s.x0, s.x1, i / (float) cols), y = v.sy(s.at(wx), 0);
            m.pair(v.sx(wx, 0), y - 26, M.mix(c[STONE], c[NEAR0], 0.35f), v.sx(wx, 0), y - 20, M.mix(c[STONE], c[NEAR0], 0.35f));
        }
        m.strip();
        for (int i = 0; i <= cols; i++) {
            float wx = M.lerp(s.x0, s.x1, i / (float) cols), y = v.sy(s.at(wx), 0);
            m.pair(v.sx(wx, 0), y - 3, c[EDGE], v.sx(wx, 0), y + 2.6f, c[EDGE]);
        }
    }

    /** 韧竹：三竿并着弯过来，梢头扎成一个筏子，系着红绸；踩弯了把人弹出去 */
    private void spring(View v, Road.Slab s, float bottom) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press, 0), foot = bottom + 60, bow = -s.press;
        int stem = M.mix(c[PINE], c[SOIL0], 0.5f), lit = M.mix(stem, c[EDGE], 0.35f);
        for (int i = -1; i <= 1; i++) {
            float bx = cx - 168 + i * 20, tall = foot - y;
            m.bend(bx, foot, bx - 8 - bow * 0.4f, y + tall * 0.12f - 60, cx + 40 + i * 26, y + 9, 17, 9, i == 0 ? lit : stem);
            for (int j = 1; j < 9; j++) { // 竹节
                float u = j / 9f, w = 1 - u, jx = w * w * bx + 2 * w * u * (bx - 8 - bow * 0.4f) + u * u * (cx + 40 + i * 26), jy = w * w * foot + 2 * w * u * (y + tall * 0.12f - 60) + u * u * (y + 9);
                if (jy < bottom + 20) m.disc(jx, jy, 8.6f - 4 * u, i == 0 ? M.mix(lit, c[EDGE], 0.4f) : M.mix(stem, c[EDGE], 0.35f));
            }
        }
        for (int i = 0; i < 7; i++) leaf(cx + 60 + (i % 3) * 16, y + 14 + i * 3, 52, -0.2f + 0.24f * i, M.mix(c[PINE], c[GRASS], 0.3f), i);
        m.rod(cx - 80, y + 9, cx + 84, y + 9, 15, 15, M.mix(stem, c[SOIL1], 0.3f));
        m.rod(cx - 78, y + 5, cx + 82, y + 5, 11, 11, lit);
        for (int i = -2; i <= 2; i++) m.rect(cx + i * 34 - 5, y - 1, cx + i * 34 + 5, y + 17, 0xFFE8483C, 0xFFB82838);
        rim(cx - 80, cx + 84, y, 0);
        float f = 6 * M.sin(time * 5 + s.seed * 9);
        for (int i = 0; i < 2; i++) m.bend(cx + 68, y + 10, cx + 60 - i * 12, y + 40, cx + 52 - i * 18 + f, y + 74 - i * 14, 11, 3, i == 0 ? 0xFFF0503C : 0xFFC8303A);
        m.disc(cx + 68, y + 10, 9, 0xFFF0604C);
    }

    /** 风口：一缕缕往上走的气，卷着叶子；底下插着几面被吹直了的小旗 */
    private void gust(View v, Road.Gust g, float left, float right) {
        float x0 = v.sx(g.x0, 0), x1 = v.sx(g.x1, 0), y0 = v.sy(g.low, 0), y1 = v.sy(g.top, 0), wide = x1 - x0;
        if (x1 < left - 40 || x0 > right + 40) return;
        int air = c[CLOUD0], ink = M.mix(c[TILE], c[NEAR0], 0.4f);
        float side = wide * 0.24f; // 两边化开
        m.quad(x0 - side, y1, x0 + side, y1, x0 + side, y0, x0 - side, y0, a(air, 0), a(air, 0), a(air, 0.6f), a(air, 0));
        m.quad(x0 + side, y1, x1 - side, y1, x1 - side, y0, x0 + side, y0, a(air, 0), a(air, 0), a(air, 0.6f), a(air, 0.6f));
        m.quad(x1 - side, y1, x1 + side, y1, x1 + side, y0, x1 - side, y0, a(air, 0), a(air, 0), a(air, 0), a(air, 0.6f));
        for (int i = 0; i < 16; i++) {
            float u = (time * (0.42f + 0.25f * h(i * 3)) + h(i * 7 + 1)) % 1, y = M.lerp(y0, y1, u), x = x0 + wide * (0.08f + 0.84f * h(i * 5 + 2)) + 16 * M.sin(u * 9 + i), k = M.smooth(0, 0.12f, u) * M.smooth(1, 0.7f, u), l = 90 + 80 * h(i);
            m.bend(x, y + l, x + 10 * M.sin(u * 9 + i + 1), y + l * 0.5f, x, y, 0.8f, i % 3 == 0 ? 4.4f : 2.6f, a(i % 2 == 0 ? air : ink, k * (i % 2 == 0 ? 0.9f : 0.34f)));
            if (i % 3 == 0) {
                m.push();
                m.at(x + 12, y + 20, time * 5 + i, 1, 0.5f);
                m.oval(0, 0, 8, 4, a(c[LEAF1], k), a(c[LEAF1], k));
                m.pop();
            }
        }
        for (int s = 0; s < 2; s++) {
            float x = s == 0 ? x0 : x1, wave = 5 * M.sin(time * 11 + s * 2);
            m.rod(x, y0 + 30, x, y0 - 46, 5, 4, c[TRUNK]);
            m.tri(x, y0 - 44, x + 14, y0 - 40, x + 6 + wave, y0 - 104, 0xFFE8483C);
        }
    }

    private void roof(View v, Road.Slab s, float bottom) {
        float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0), y = v.sy(s.y[0] + s.press, 0), cx = (x0 + x1) / 2, half = (x1 - x0) / 2;
        int wall = M.mix(c[WALL], c[STONE], 0.30f), wall2 = M.mix(c[STONE], c[SOIL0], 0.5f), tile = M.mix(c[TILE], c[SOIL1], 0.35f), dark = M.mix(tile, c[SOIL2], 0.5f), beam = M.mix(c[TRUNK], c[SOIL1], 0.45f);
        float in = 46;
        m.rect(x0 + in, y + 40, x1 - in, Math.max(y + 41, bottom + 40), wall, wall2);
        m.rect(x0 + in, y + 40, x1 - in, y + 74, a(dark, 0.55f), a(dark, 0)); // 檐下的阴影
        int posts = Math.max(2, Math.round((half * 2 - in * 2) / 112));
        for (int i = 0; i <= posts; i++) {
            float px = M.lerp(x0 + in + 5, x1 - in - 5, i / (float) posts);
            m.rect(px - 5, y + 40, px + 5, bottom + 40, beam, dark);
            if (i == posts) break;
            float qx = M.lerp(x0 + in + 5, x1 - in - 5, (i + 0.5f) / posts), ww = 29;
            int glass = night > 0.35f ? 0xFFF0C070 : M.mix(tile, wall, 0.35f);
            for (float fy = y + 92; fy < bottom; fy += 150) { // 一层层窗，冰裂纹的棂子
                m.rect(qx - ww, fy, qx + ww, fy + 62, glass, glass);
                for (int j = -1; j <= 1; j++) m.rect(qx + j * ww - 1.8f, fy, qx + j * ww + 1.8f, fy + 62, beam);
                for (int j = 0; j < 3; j++) m.rect(qx - ww, fy + j * 30 - 1.4f, qx + ww, fy + j * 30 + 1.4f, beam);
                m.line(qx - ww, fy + 30, qx, fy, 1.6f, beam);
                m.line(qx, fy + 60, qx + ww, fy + 30, 1.6f, beam);
                m.rect(x0 + in, fy + 92, x1 - in, fy + 99, a(dark, 0.35f), a(dark, 0.35f));
            }
        }
        m.strip();
        for (int i = 0; i <= 16; i++) {
            float u = i / 8f - 1, q = Math.abs(u), up = 26 * q * q * q * q * q * q;
            m.pair(cx + u * half, y + 4 - up, tile, cx + u * (half + 14), y + 62 - 44 * q * q * q * q, dark);
        }
        int rib = a(M.mix(tile, c[EDGE], 0.30f), 0.55f);
        for (int i = -11; i <= 11; i++) {
            float u = i / 12f, q = Math.abs(u);
            m.line(cx + u * half * 0.98f, y + 8 - 26 * q * q * q * q * q * q, cx + u * (half + 10), y + 58 - 44 * q * q * q * q, 2, 2.6f, rib, rib);
            m.disc(cx + u * (half + 10), y + 59 - 44 * q * q * q * q, 3.2f, rib);
        }
        rim(x0, x1, y, 26);
        m.oval(x0 + 2, y - 26, 6, 9, dark, dark); // 脊兽
        m.oval(x1 - 2, y - 26, 6, 9, dark, dark);
    }

    private void cloudlet(View v, Road.Slab s) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press, 0), half = (s.x1 - s.x0) / 2;
        int lit = M.mix(c[CLOUD0], c[FAR0], 0.15f), low = M.mix(c[MID0], c[CLOUD1], 0.35f);
        int n = Math.max(5, (int) (half / 34));
        for (int i = 0; i <= n; i++) {
            float u = i * 2f / n - 1, r = 28 + 14 * (1 - u * u) + 7 * h((int) (s.seed * 999) + i);
            m.oval(cx + u * half * 0.90f, y + r * 0.66f + 2, r * 1.4f, r * 0.74f, lit, low);
        }
        m.oval(cx, y + 10, half, 11, c[CLOUD0], lit);
        for (int i = 0; i < n - 1; i += 2) m.arc(cx + ((i + 1) * 2f / n - 1) * half * 0.86f, y + 30, 13, 2.6f, -2.7f, 2.1f, true, a(low, 0.9f));
        rim(cx - half * 0.96f, cx + half * 0.96f, y, 0);
    }

    private void pole(View v, Road.Slab s, float bottom) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press, 0);
        int wood = M.mix(c[TRUNK], c[SOIL1], 0.5f), dark = M.mix(wood, c[SOIL2], 0.6f);
        m.quad(cx - 15, y + 14, cx + 15, y + 14, cx + 20, bottom + 40, cx - 20, bottom + 40, wood, dark, dark, wood);
        for (float k = y + 70; k < bottom; k += 120) m.rect(cx - 18, k, cx + 19, k + 10, a(c[EDGE], 0.35f), a(c[EDGE], 0.2f));
        for (int i = 0; i < 7; i++) { // 顶上一朵木雕的梅花托
            float u = i / 3f - 1;
            m.oval(cx + u * 58, y + 15, 19, 14, wood, dark);
        }
        m.rect(cx - 75, y - 1, cx + 75, y + 10, M.mix(wood, c[EDGE], 0.35f), wood);
        rim(cx - 75, cx + 75, y, 0);
    }

    /** 鼓能把人弹上天，是碰得着的东西，用正红 */
    private void drum(View v, Road.Slab s, float bottom) {
        float cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0], 0), half = (s.x1 - s.x0) / 2, dip = -s.press;
        int red = M.mix(0xFFE24838, 0xFF8A3A78, night * 0.5f), dark = M.mix(red, 0xFF5A1024, 0.5f), gold = 0xFFF2C75A;
        int wood = M.mix(c[TRUNK], c[SOIL1], 0.4f);
        m.rod(cx - half * 0.55f, y + 80, cx - half * 0.75f, bottom + 40, 15, 18, wood);
        m.rod(cx + half * 0.55f, y + 80, cx + half * 0.75f, bottom + 40, 15, 18, wood);
        m.strip();
        for (int i = 0; i <= 14; i++) {
            float u = i / 7f - 1, e = (float) Math.sqrt(Math.max(0, 1 - u * u));
            m.pair(cx + u * half * 1.04f, y + 8 + 12 * e, M.mix(red, dark, Math.abs(u + 0.3f) * 0.6f), cx + u * half * 0.98f, y + 96 + 14 * e, M.mix(dark, red, 0.2f));
        }
        for (int i = -5; i <= 5; i++) {
            float u = i / 5.6f, e = (float) Math.sqrt(1 - u * u);
            m.disc(cx + u * half * 1.03f, y + 20 + 12 * e, 4.6f, gold);
            m.disc(cx + u * half * 1.0f, y + 92 + 13 * e, 4.6f, gold);
        }
        m.oval(cx, y + 8, half * 1.04f, 17, 0xFFFFF6E2, 0xFFEED9AC);
        if (dip != 0) m.oval(cx, y + 8 + dip * 0.4f, half * 0.6f, 9, a(0xFFC89A5A, 0.5f), a(0xFFFFF4DA, 0.6f));
        m.arc(cx, y + 58, 23, 5, 0, M.TAU, false, gold);
        m.disc(cx, y + 58, 8, gold);
        rim(cx - half, cx + half, y, 0);
    }

    // ---------------------------------------------------------------- 云

    /** 坡后头的云海：断口里看见的全是云，一眼就知道底下是空的 */
    void abyss(View v, float left, float right, float bottom, float level) {
        float y = v.sy(level, 0);
        if (y > bottom + 80) return;
        int c0 = M.mix(c[SEA0], c[SEA1], 0.25f), c1 = M.mix(c[SEA1], c[SKY1], 0.30f);
        billow((origin + v.camX) * 0.62 + time * 9, y, 260, 0.80f, left, right, 3, M.mix(c0, c1, 0.55f), c1);
        billow((origin + v.camX) * 0.78 + time * 14, y + 52, 220, 0.9f, left, right, 5, c0, c1);
        m.rect(left - 40, y + 70, right + 40, y + 170, c1 & 0xFFFFFF, c1);
        m.rect(left - 40, y + 170, right + 40, Math.max(y + 171, bottom + 60), c1, M.mix(c1, c[FAR0], 0.4f));
    }

    private void billow(double px, float y, float gap, float k, float left, float right, int seed, int above, int below) {
        long i0 = (long) Math.floor((px + left) / gap) - 1;
        for (long i = i0; (float) (i * gap - px) < right + 240; i++) {
            int n = (int) (i * 5 + seed * 77);
            float x = (float) (i * gap - px), r = (104 + 44 * h(n)) * k;
            m.oval(x, y + 50 + 9 * M.sin(time * 0.8f + n), r * 1.55f, r * 0.70f, above, below);
        }
    }

    /** 最前头的云海：掉下去的人先没进云里 */
    void sea(View v, float left, float right, float bottom, float level) {
        float y = v.sy(level, 0);
        if (y > bottom + 60) return;
        int c0 = c[SEA0], c1 = c[SEA1];
        billow((origin + v.camX) * 1.10 + time * 30, y, 220, 1.05f, left, right, 9, c0, c1);
        m.rect(left - 40, y + 40, right + 40, y + 110, c1 & 0xFFFFFF, c1);
        m.rect(left - 40, y + 110, right + 40, Math.max(y + 111, bottom + 60), c1, c1);
    }

    /** 半天里那层云：在底下时只是头顶几抹薄云，钻上去之后就是一片云海，把地面全盖住 */
    void deck(View v, float left, float right, float bottom, float camY, boolean front) {
        float y = v.sy(DECK, 0), above = M.smooth(130, 640, camY);
        if (above <= 0 || y > bottom + 300) return;
        int lit = c[SEA0], low = M.mix(c[SEA1], c[MID1], 0.35f);
        if (front) { // 从他身前飘过去的几缕，边上全是化开的
            double px = (origin + v.camX) * 1.10 + time * 30;
            long i0 = (long) Math.floor((px + left) / 460) - 1;
            for (long i = i0; (float) (i * 460 - px) < right + 400; i++) {
                int n = (int) (i * 5 + 1001);
                m.haze((float) (i * 460 - px) + 160 * h(n), y + 70 + 50 * h(n + 1), 330, 62, a(lit, 0.75f * above));
            }
            return;
        }
        m.fade = above;
        billow((origin + v.camX) * 0.86 + time * 10, y - 20, 300, 1.0f, left, right, 7, M.mix(lit, low, 0.35f), low);
        billow((origin + v.camX) * 0.95 + time * 18, y + 34, 250, 1.1f, left, right, 11, lit, low);
        m.fade = above;
        if (above > 0) {
            m.rect(left - 40, y + 60, right + 40, y + 160, low & 0xFFFFFF, low);
            m.rect(left - 40, y + 160, right + 40, Math.max(y + 161, bottom + 60), low, M.mix(low, c[MID0], 0.3f));
        }
        m.fade = 1;
    }

    // ---------------------------------------------------------------- 最前头

    /** 花瓣、蒲公英、落叶、雪；夜里是萤火 */
    void motes(float w, float ht, double scroll, float at, float lift) {
        int s = (int) (at - 4 * (float) Math.floor(at / 4)) % 4, n = s == 3 ? 40 : 18;
        for (int i = 0; i < n; i++) {
            float par = 0.35f + 0.9f * h(i * 5 + 1), fall = s == 1 ? 12 : s == 3 ? 56 : 40;
            double span = w + 160;
            double x = h(i * 3) * span * 7 - scroll * par * 0.62 - time * 30 * par + 26 * Math.sin(time * 1.2 + i);
            x -= span * Math.floor(x / span);
            double y = h(i * 7 + 3) * (ht + 80) * 5 + time * fall * (0.6 + par) + lift * par;
            y -= (ht + 80) * Math.floor(y / (ht + 80));
            float px = (float) x - 80, py = (float) y - 40, r = (1.8f + 3.0f * h(i + 40)) * par;
            int col = a(c[MOTE], 0.75f);
            if (night > 0.5f) {
                float k = 0.5f + 0.5f * M.sin(time * 3 + i * 1.9f);
                m.haze(px, py, r * 5, r * 5, a(0x70FFE0A0, k * night));
                m.disc(px, py, r * 0.7f, a(0xFFFFF4D0, k));
            } else if (s == 3 || s == 1) {
                m.disc(px, py, r * (s == 1 ? 0.7f : 0.9f), col);
            } else {
                m.push();
                m.at(px, py, time * (1 + h(i)) + i, 1, 0.35f + 0.65f * Math.abs(M.sin(time * 2 + i)));
                if (s == 0) m.oval(0, 0, r * 1.5f, r, col, col);
                else m.quad(-r * 1.7f, 0, 0, -r * 1.1f, r * 1.9f, 0, 0, r * 1.1f, col);
                m.pop();
            }
        }
    }

    /** 贴着镜头掠过去的剪影：近得只剩深浅，隔好一阵才来一丛 */
    void fore(float w, float ht, double scroll, float drop) {
        if (drop > 200) return;
        double px = scroll * 1.5;
        float gap = 3300;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 3; i++) {
            int n = (int) (i * 19 + 2);
            if (h(n) < 0.35f) continue;
            float x = (float) (i * gap - px) + h(n + 1) * 900;
            for (int j = 0; j < 11; j++) {
                float u = (j - 5) * 30 + 12 * h(n + j), tall = (50 + 40 * h(n + j + 20)) * (1 - 0.10f * Math.abs(j - 5)) - drop, sway = 7 * M.sin(time * 1.7f + j + n);
                if (tall < 4) continue;
                m.bend(x + u, ht + 14, x + u * 1.1f + sway * 0.4f, ht - tall * 0.6f, x + u * 1.35f + sway, ht - tall, 26, 2, a(c[FORE], 0.62f));
            }
        }
    }
}
