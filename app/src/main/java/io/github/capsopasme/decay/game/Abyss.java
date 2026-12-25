package io.github.capsopasme.decay.game;

/**
 * 「无昼」：晦的壳碎了之后，眼里那轮黑日把人和天地一口吞进去，里头是它的领域。
 * 这里只管进出的过场（吞没、睁眼、碎裂）和上下翻折；地形在 {@link Realm}，天在 {@link Scene#abyss}。
 */
final class Abyss {
    static final int OUT = 0, SINK = 1, OPEN = 2, IN = 3, BREAK = 4;
    static final float SINK_TIME = 1.55f, OPEN_TIME = 2.5f, BREAK_TIME = 1.5f;

    int phase = OUT;
    float age;
    /** 上下翻折攒下来的偏移，慢慢抹平 */
    float fold;
    private final Assets as;
    private final Batch batch = new Batch();
    private final float[] lid = new float[2 * 45], tri = new float[6];

    Abyss(Assets as) {
        this.as = as;
    }

    /** 人在领域里（画面上已经换了天地） */
    boolean inside() {
        return phase == OPEN || phase == IN || phase == BREAK;
    }

    /** 过场里人动不了 */
    boolean bound() {
        return phase == SINK && age > 0.45f || phase == OPEN && age < 0.8f || phase == BREAK && age > 0.7f;
    }

    void go(int p) {
        phase = p;
        age = 0;
    }

    void step(float dt) {
        age += dt;
        fold = M.approach(fold, 0, 0.7f, dt);
        if (phase == OPEN && age > OPEN_TIME) go(IN);
    }

    /** 吞没到了几分：0 还没开始，1 全黑 */
    float swallowed() {
        return phase == SINK ? M.clamp(age / SINK_TIME, 0, 1) : 0;
    }

    /** 盖在整个画面最上面的一层 */
    void draw(Gfx g, float w, float h, float eyeX, float eyeY, float z) {
        if (phase == SINK) sink(g, w, h, eyeX, eyeY, z);
        else if (phase == OPEN && age < 2.1f) open(g, w, h);
        else if (phase == BREAK) shatter(g, w, h);
    }

    /** 黑日胀开，四面八方的光都往里流 */
    private void sink(Gfx g, float w, float h, float x, float y, float z) {
        float k = swallowed(), e = k * k * k * (0.25f + 0.75f * k), r = 40 * z + e * 1500, far = M.hypot(Math.max(x, w - x), Math.max(y, h - y));
        for (int i = 0; i < 3; i++) g.glow(x, y, r * (1.5f + 0.35f * i) + 60, M.alpha(0x90D01830, M.smooth(0, 0.25f, k)), true);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 90; i++) { // 流进去的光与墨
            float s = M.hash(i * 7), u = (M.hash(i * 3) + age * (0.9f + s)) % 1, a = M.hash(i * 11) * M.TAU + 0.9f * u, d = r + (1 - u) * (1 - u) * 900, len = 40 + 220 * u * u;
            float c = M.cos(a), n = M.sin(a), c2 = M.cos(a - 0.16f), n2 = M.sin(a - 0.16f), show = M.smooth(0, 0.2f, k) * M.smooth(0, 0.3f, u);
            int col = i % 3 == 0 ? 0xD0FF6068 : i % 3 == 1 ? 0xD0180610 : 0xB0FFC0B0;
            batch.line(x + c * d, y + n * d, x + c2 * (d + len), y + n2 * (d + len), 1.2f + 3.4f * s * u, 0.3f, M.alpha(col, show), col & 0xFFFFFF);
        }
        batch.end();
        g.circle(x, y, r, 0xFF050206);
        for (int i = 0; i < 2; i++) {
            float t = i * 2.4f + age * 2;
            batch.begin(g, as.soft, true);
            for (int j = 0; j < 40; j++) {
                float a0 = j * M.TAU / 40, a1 = (j + 1) * M.TAU / 40, m = 0.4f + 0.6f * M.noise(j * 0.4f + t);
                batch.line(x + M.cos(a0) * r, y + M.sin(a0) * r, x + M.cos(a1) * r, y + M.sin(a1) * r, (i == 0 ? 9 : 2.6f) * m, (i == 0 ? 9 : 2.6f) * m, i == 0 ? 0x90E02038 : 0xF0FFD8CC, i == 0 ? 0x90E02038 : 0xF0FFD8CC);
            }
            batch.end();
        }
        if (r > far * 0.92f || k > 0.96f) g.rect(-90, -90, w + 90, h + 90, 0xFF050206);
    }

    /** 你在它眼里，它睁开了眼：先是一道缝，再向上下张开 */
    private void open(Gfx g, float w, float h) {
        float cy = h * 0.47f, slit = M.smooth(0.30f, 0.72f, age), u = M.clamp((age - 0.80f) / 1.15f, 0, 1), gap = 760 * u * u * (3 - 2 * u);
        for (int side = -1; side <= 1; side += 2) { // 上下两片眼睑，边沿是一道弧
            int n = 0;
            for (int i = 0; i <= 40; i++) {
                float t = i / 40f, d = t * 2 - 1, x = -90 + t * (w + 180), y = cy + side * gap * (1 - 0.55f * d * d) * (float) Math.sqrt(Math.max(0, 1 - 0.9f * d * d * (1 - u)));
                lid[n++] = x;
                lid[n++] = y;
            }
            lid[n++] = w + 90;
            lid[n++] = side < 0 ? -90 : h + 90;
            lid[n++] = -90;
            lid[n++] = side < 0 ? -90 : h + 90;
            g.poly(lid, n / 2, 0xFF050206);
            if (slit > 0 && u < 0.98f) {
                batch.begin(g, as.soft, true);
                for (int i = 0; i < 40; i++) {
                    float t = Math.abs((i + 0.5f) / 20f - 1), a = M.smooth(slit, slit - 0.25f, t) * M.smooth(1, 0.7f, u);
                    if (a < 0.01f) continue;
                    float wide = (1 - t * t) * 4 + 0.6f;
                    batch.line(lid[i * 2], lid[i * 2 + 1], lid[i * 2 + 2], lid[i * 2 + 3], wide * 4.5f, wide * 4.5f, M.alpha(0x80E02038, a), M.alpha(0x80E02038, a));
                    batch.line(lid[i * 2], lid[i * 2 + 1], lid[i * 2 + 2], lid[i * 2 + 3], wide, wide, M.alpha(0xFFFFE0D8, a), M.alpha(0xFFFFE0D8, a));
                }
                batch.end();
            }
        }
    }

    /** 领域碎了：满屏裂纹先爬开，再一齐往下掉，露出后面的白 */
    private void shatter(Gfx g, float w, float h) {
        float crack = M.smooth(0, 0.55f, age), fall = Math.max(0, age - 0.62f), white = M.smooth(0.60f, 1.02f, age) * M.smooth(BREAK_TIME, 1.10f, age);
        g.rect(-90, -90, w + 90, h + 90, M.alpha(0xFFFFF4EC, white));
        int cols = 11, rows = 5;
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < cols; i++) {
                for (int t = 0; t < 2; t++) {
                    int id = (j * cols + i) * 2 + t;
                    float cx = 0, cy = 0;
                    for (int k = 0; k < 3; k++) {
                        int gx = i + (t == 0 ? k == 1 ? 1 : 0 : k == 0 ? 1 : k == 1 ? 1 : 0), gy = j + (t == 0 ? k == 2 ? 1 : 0 : k == 0 ? 0 : 1);
                        tri[k * 2] = (gx + (M.hash(gx * 31 + gy * 17) - 0.5f) * 0.85f) * w / cols;
                        tri[k * 2 + 1] = (gy + (M.hash(gx * 13 + gy * 41) - 0.5f) * 0.85f) * h / rows;
                        cx += tri[k * 2] / 3;
                        cy += tri[k * 2 + 1] / 3;
                    }
                    float late = M.hash(id * 7) * 0.22f, f = Math.max(0, fall - late), s = 1 - 0.5f * M.clamp(f * 1.6f, 0, 1), turn = (M.hash(id * 3) - 0.5f) * 7 * f, c = M.cos(turn), n = M.sin(turn);
                    float far = M.hypot(cx - w / 2, cy - h / 2) / (w * 0.6f), on = M.smooth(far * 0.8f, far * 0.8f + 0.2f, crack);
                    for (int k = 0; k < 3; k++) {
                        float dx = (tri[k * 2] - cx) * s, dy = (tri[k * 2 + 1] - cy) * s;
                        tri[k * 2] = cx + dx * c - dy * n + (cx - w / 2) * 0.5f * f;
                        tri[k * 2 + 1] = cy + dx * n + dy * c + 1700 * f * f - 60 * f;
                    }
                    if (white > 0 && f < 0.9f) g.poly(tri, 3, M.alpha(M.mix(0xFF1C0812, 0xFF7A2030, M.hash(id * 11)), white * M.smooth(0.9f, 0.5f, f)));
                    if (on <= 0.01f || f > 0.6f) continue;
                    batch.begin(g, as.soft, true);
                    for (int k = 0; k < 3; k++) {
                        int q = (k + 1) % 3;
                        int col = M.alpha(0xF0FFE8E0, on * M.smooth(0.6f, 0.2f, f));
                        batch.line(tri[k * 2], tri[k * 2 + 1], tri[q * 2], tri[q * 2 + 1], 1.6f, 0.8f, col, col);
                    }
                    batch.end();
                }
            }
        }
    }
}
