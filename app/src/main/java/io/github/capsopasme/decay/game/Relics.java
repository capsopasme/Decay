package io.github.capsopasme.decay.game;

/** 地图上的摆设：枯树、残碑、石灯、死竹、牌坊、巨骨、断晷、沉钟、枯荷、荧菇、倒悬楼……全是现画的水墨，不用贴图 */
final class Relics {
    static final int TREE = 0, STELE = 1, LANTERN = 2, BAMBOO = 3, GATE = 4, BONE = 5, DIAL = 6, BELL = 7, LOTUS = 8, FUNGUS = 9,
            PAGODA = 10, SHAFT = 11, BOAT = 12, INSCRIPTION = 13;
    /** 向两边、向上最远伸到哪里（剔除看不见的用） */
    static final float[] REACH = {330, 130, 60, 170, 520, 520, 900, 260, 90, 70, 1000, 700, 460, 220};
    static final float[] TALL = {520, 300, 190, 900, 560, 420, 1250, 330, 170, 60, 1350, 40, 380, 60};

    private final Assets as;
    private final Batch batch = new Batch();
    private final Brush brush = new Brush();
    private final float[] poly = new float[60];

    private View v;
    private float night, r = 1, g1 = 1, b = 1;

    Relics(Assets as) {
        this.as = as;
    }

    /** 按天色染一遍并柔和提亮，久看不累 */
    private int ink(int c) {
        c = M.mix(c, c & 0xFF000000 | 0x2A233A, 0.45f * night);
        int x = Math.min(255, (int) ((c >> 16 & 255) * (0.65f + 0.35f * r)));
        int y = Math.min(255, (int) ((c >> 8 & 255) * (0.65f + 0.35f * g1)));
        int z = Math.min(255, (int) ((c & 255) * (0.65f + 0.35f * b)));
        x += (255 - x) * 62 >> 8;
        y += (255 - y) * 62 >> 8;
        z += (255 - z) * 62 >> 8;
        return c & 0xFF000000 | x << 16 | y << 8 | z;
    }

    private void tone(View v, float night, float r, float g1, float b) {
        this.v = v;
        this.night = night;
        this.r = r;
        this.g1 = g1;
        this.b = b;
    }

    void draw(Gfx g, View v, World.Relic q, float night, float r, float g1, float b) {
        tone(v, night, r, g1, b);
        float x = v.sx(q.x, 0), y = v.sy(q.y, 0), k = q.size;
        switch (q.kind) {
            case TREE:
                tree(g, q, x, y, k);
                break;
            case STELE:
                stele(g, q, x, y, k);
                break;
            case LANTERN:
                lantern(g, q, x, y, k);
                break;
            case BAMBOO:
                bamboo(g, q, x, y, k);
                break;
            case GATE:
                gate(g, x, y, k);
                break;
            case BONE:
                bone(g, q, x, y, k);
                break;
            case DIAL:
                dial(g, x, y);
                break;
            case BELL:
                bell(g, q, x, y, k);
                break;
            case LOTUS:
                lotus(g, q, x, y, k);
                break;
            case FUNGUS:
                fungus(g, q, x, y, k);
                break;
            case PAGODA:
                pagoda(g, x, y);
                break;
            case SHAFT:
                shaft(g, v, q, 1);
                break;
            case BOAT:
                boat(g, q, x, y, k);
                break;
            case INSCRIPTION:
                inscription(g, q, x, y);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 枯树

    /** 树枝只在第一次画时长出来，之后每帧只摆位置。每段 6 个数：起点、终点（y 向上）、两端半宽；叶子另存 */
    private static final class Tree {
        float[] seg = new float[6 * 150], leaf = new float[3 * 40];
        int n, leaves;
    }

    private void grow(Tree t, Rng rng, float x, float y, float a, float len, float w, int level) {
        int parts = level == 0 ? 5 : 3;
        for (int i = 0; i < parts && t.n < 150; i++) {
            float nx = x + len / parts * M.sin(a), ny = y + len / parts * M.cos(a), nw = w * (1 - 0.42f / parts);
            int o = t.n++ * 6;
            t.seg[o] = x;
            t.seg[o + 1] = y;
            t.seg[o + 2] = nx;
            t.seg[o + 3] = ny;
            t.seg[o + 4] = w;
            t.seg[o + 5] = nw;
            x = nx;
            y = ny;
            w = nw;
            a += rng.range(-0.30f, 0.30f) + (level == 0 ? 0 : 0.05f * M.sign(a)); // 细枝往外垂
            if (level > 0 && level < 3 && i > 0 && rng.next() < 0.5f) grow(t, rng, x, y, a + rng.range(0.5f, 1.0f) * (rng.next() < 0.5f ? 1 : -1), len * 0.45f, w * 0.55f, level + 1);
        }
        if (level >= 3 || w < 0.9f) {
            if (t.leaves < 40 && rng.next() < 0.45f) {
                t.leaf[t.leaves * 3] = x;
                t.leaf[t.leaves * 3 + 1] = y;
                t.leaf[t.leaves++ * 3 + 2] = rng.range(0, 6);
            }
            return;
        }
        int forks = level == 0 ? 3 : 2;
        for (int i = 0; i < forks; i++) {
            float side = (i - (forks - 1) / 2f) * (level == 0 ? 0.72f : 0.95f);
            grow(t, rng, x, y, a + side + rng.range(-0.16f, 0.16f), len * rng.range(0.56f, 0.80f), w * rng.range(0.56f, 0.72f), level + 1);
        }
    }

    private void tree(Gfx g, World.Relic q, float x, float y, float k) {
        if (q.cache == null) {
            Tree t = new Tree();
            grow(t, new Rng(q.seed), 0, -8, 0.22f * q.turn, 150, 15, 0);
            q.cache = t;
        }
        Tree t = (Tree) q.cache;
        int dark = ink(0xFF17121F), rim = ink(0x5C5A5070);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 4; i++) { // 盘根
            float s = (i - 1.5f) * 16 * k;
            batch.line(x + s * 0.3f, y - 14 * k, x + s * 1.9f, y + 5, 7 * k, 1.5f * k, dark, dark);
        }
        for (int i = 0; i < t.n; i++) {
            int o = i * 6;
            float w0 = t.seg[o + 4] * k, w1 = t.seg[o + 5] * k, lean0 = sway(t.seg[o + 1]), lean1 = sway(t.seg[o + 3]);
            float x0 = x + t.seg[o] * k + lean0, y0 = y - t.seg[o + 1] * k, x1 = x + t.seg[o + 2] * k + lean1, y1 = y - t.seg[o + 3] * k;
            batch.line(x0, y0, x1, y1, w0 + 0.6f, w1 + 0.5f, dark, dark);
            if (w0 > 4) batch.line(x0 + w0 * 0.55f, y0, x1 + w1 * 0.55f, y1, w0 * 0.16f, w1 * 0.16f, rim, rim);
        }
        for (int i = 0; i < t.leaves; i++) { // 最后几片没落的红叶
            float a = t.leaf[i * 3 + 2] + 0.5f * M.sin(v.time * 2.3f + i), lx = x + t.leaf[i * 3] * k + sway(t.leaf[i * 3 + 1]), ly = y - t.leaf[i * 3 + 1] * k;
            int c = ink(i % 3 == 0 ? 0xF0C8503A : 0xF0A83A30);
            batch.line(lx, ly, lx + 9 * k * M.cos(a), ly + 4 + 9 * k * Math.abs(M.sin(a)), 3.0f * k, 0.5f, c, c);
        }
        batch.end();
    }

    private float sway(float height) {
        return 2.6f * M.sin(v.time * 0.9f + height * 0.004f) * height * height / 90000f;
    }

    // ---------------------------------------------------------------- 残碑

    /** 自身坐标（y 向上，绕脚底倾斜）里的点放进 poly 的第 i 个 */
    private void at(int i, float x, float y, float px, float py, float ct, float st) {
        poly[i * 2] = x + px * ct + py * st;
        poly[i * 2 + 1] = y - py * ct + px * st;
    }

    private static final float[] STELE_RIM_BUF = new float[10];
    private static final float[] STELE_FACE_BUF = new float[14];
    private static final float[] LANTERN_CAP = {-34, -10, -22, -20, -9, -34, 0, -46, 9, -34, 22, -20, 34, -10, 20, -13, -20, -13};
    private static final float[] BELL_SIDE = {118, -60, 112, 0, 100, 60, 92, 130, 84, 180, 62, 214, 26, 232};
    private static final float[] BELL_BANDS = {40, 58, 150, 164};
    private static final float[] BOAT_HULL = {-330, 96, -290, 26, -180, -26, 60, -36, 240, -10, 330, 62, 372, 150, 300, 96, 180, 62, 20, 52, -120, 58, -240, 78};

    private void stele(Gfx g, World.Relic q, float x, float y, float k) {
        float ct = M.cos(q.turn), st = M.sin(q.turn), w = 44 * k, h = 226 * k, d = 13 * k, cut = (0.10f + 0.22f * M.hash(q.seed)) * h;
        y += 10;
        // 碑座
        quad(x - w * 1.35f, y - 4, x + w * 1.35f, y - 4, x + w * 1.2f, y - 30 * k, x - w * 1.2f, y - 30 * k);
        g.poly(poly, 4, ink(0xFF241E2C));
        quad(x - w * 1.2f, y - 30 * k, x + w * 1.2f, y - 30 * k, x + w * 1.12f, y - 34 * k, x - w * 1.12f, y - 34 * k);
        g.poly(poly, 4, ink(0xFF5E546C));
        // 厚度那一面（向光）
        float[] rim = STELE_RIM_BUF;
        rim[0] = w; rim[1] = 0; rim[2] = w; rim[3] = h - cut; rim[4] = w * 0.45f; rim[5] = h - cut * 0.55f;
        rim[6] = w * 0.1f; rim[7] = h - cut * 0.2f; rim[8] = -w * 0.4f; rim[9] = h;
        for (int i = 0; i < 5; i++) at(i, x, y, rim[i * 2], rim[i * 2 + 1] + 20 * k, ct, st);
        for (int i = 4; i >= 0; i--) at(9 - i, x, y, rim[i * 2] + d, rim[i * 2 + 1] + 20 * k + d * 0.5f, ct, st);
        g.poly(poly, 10, ink(0xFF8D8398));
        // 碑面：断掉一角
        float[] face = STELE_FACE_BUF;
        face[0] = -w; face[1] = 0; face[2] = w; face[3] = 0; face[4] = w; face[5] = h - cut;
        face[6] = w * 0.45f; face[7] = h - cut * 0.55f; face[8] = w * 0.1f; face[9] = h - cut * 0.2f;
        face[10] = -w * 0.4f; face[11] = h; face[12] = -w; face[13] = h * 0.985f;
        for (int i = 0; i < 7; i++) at(i, x, y, face[i * 2], face[i * 2 + 1] + 20 * k, ct, st);
        g.polyGrad(poly, 7, y - h, ink(0xFF4A4158), y, ink(0xFF201A29));
        batch.begin(g, as.soft, false);
        int faint = ink(0x786F6482);
        for (int c = 0; c < 4; c++) { // 磨得差不多了的几行字
            float cx = (-0.62f + c * 0.41f) * w;
            for (int i = 0; i < 11; i++) {
                float s = M.hash(q.seed + c * 31 + i * 7);
                if (s < 0.24f || c > 1 && i < 2) continue;
                float cy = h * (0.80f - i * 0.066f) + 20 * k, l = 5.5f * k * (0.6f + s);
                for (int j = 0; j < 4; j++) { // 一个字三四笔，横竖撇各随缘，远看像字、近看不可读
                    float a = M.hash(q.seed + c * 131 + i * 17 + j * 5), e = M.hash(q.seed + c * 71 + i * 29 + j * 3);
                    if (j == 3 && a < 0.5f) break;
                    boolean flat = j == 0 || a < 0.45f;
                    float x0 = cx + (flat ? -l : (a - 0.72f) * 9 * k), y0 = cy + (flat ? (e - 0.5f) * 10 * k : 5.5f * k), x1 = flat ? cx + l * (0.5f + 0.5f * e) : x0 + (e - 0.6f) * 7 * k, y1 = flat ? y0 + 0.8f * k : cy - 5.5f * k * (0.4f + 0.6f * e);
                    at(0, x, y, x0, y0, ct, st);
                    at(1, x, y, x1, y1, ct, st);
                    batch.line(poly[0], poly[1], poly[2], poly[3], 1.0f, 0.6f, faint, faint);
                }
            }
        }
        int crack = ink(0xE0100C16);
        float cx = -w * 0.2f, cy = h * 0.95f;
        for (int i = 0; i < 6; i++) { // 一道裂纹从断口走下来
            float nx = cx + (M.hash(q.seed + i * 3) - 0.42f) * 22 * k, ny = cy - h * 0.10f;
            at(0, x, y, cx, cy + 20 * k, ct, st);
            at(1, x, y, nx, ny + 20 * k, ct, st);
            batch.line(poly[0], poly[1], poly[2], poly[3], 1.8f - 0.2f * i, 1.6f - 0.2f * i, crack, crack);
            cx = nx;
            cy = ny;
        }
        batch.end();
    }

    private void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        poly[0] = x0;
        poly[1] = y0;
        poly[2] = x1;
        poly[3] = y1;
        poly[4] = x2;
        poly[5] = y2;
        poly[6] = x3;
        poly[7] = y3;
    }

    // ---------------------------------------------------------------- 石灯

    private void lantern(Gfx g, World.Relic q, float x, float y, float k) {
        float t = q.turn, ox = 0;
        int stone = ink(0xFF2A2433), lit = ink(0xFF766B86), dark = ink(0xFF16111D);
        y += 6;
        float flick = 0.86f + 0.10f * M.sin(v.time * 9 + q.seed) + 0.06f * M.sin(v.time * 23 + q.seed);
        quad(x - 25 * k, y, x + 25 * k, y, x + 17 * k, y - 16 * k, x - 17 * k, y - 16 * k);
        g.poly(poly, 4, stone);
        ox += t * 60 * k;
        quad(x - 8 * k, y - 16 * k, x + 8 * k, y - 16 * k, x + ox + 7 * k, y - 82 * k, x + ox - 7 * k, y - 82 * k);
        g.poly(poly, 4, stone);
        float cx = x + ox * 1.2f, cy = y - 104 * k;
        quad(cx - 22 * k, cy + 20 * k, cx + 22 * k, cy + 20 * k, cx + 18 * k, cy + 28 * k, cx - 18 * k, cy + 28 * k);
        g.poly(poly, 4, stone);
        g.glow(cx, cy + 4 * k, 120 * k * flick, 0x46E0703A, true);
        quad(cx - 15 * k, cy + 20 * k, cx + 15 * k, cy + 20 * k, cx + 15 * k, cy - 13 * k, cx - 15 * k, cy - 13 * k);
        g.poly(poly, 4, 0xFFE58B4C);
        g.glow(cx, cy + 5 * k, 19 * k * flick, 0xF0FFE6B0, true);
        batch.begin(g, as.soft, false);
        for (int i = -1; i <= 1; i++) batch.line(cx + i * 14 * k, cy + 21 * k, cx + i * 14 * k, cy - 14 * k, i == 0 ? 1.7f * k : 3.4f * k, i == 0 ? 1.7f * k : 3.4f * k, dark, dark);
        batch.line(cx - 14 * k, cy + 3 * k, cx + 14 * k, cy + 3 * k, 1.3f * k, 1.3f * k, dark, dark);
        batch.end();
        float[] cap = LANTERN_CAP;
        for (int i = 0; i < cap.length; i += 2) {
            poly[i] = cx + cap[i] * k;
            poly[i + 1] = cy + cap[i + 1] * k;
        }
        g.poly(poly, 9, dark);
        batch.begin(g, as.soft, false);
        batch.line(cx + 2 * k, cy - 44 * k, cx + 33 * k, cy - 12 * k, 1.5f * k, 1.0f * k, lit, lit);
        batch.end();
    }

    // ---------------------------------------------------------------- 竹

    private void bamboo(Gfx g, World.Relic q, float x, float y, float k) {
        boolean back = q.turn < 0;
        int stem = ink(back ? 0xFF77787F : 0xFF252C2B), edge = ink(back ? 0xFF94959C : 0xFF66786C), leaf = ink(back ? 0xD07A7C82 : 0xF01D2522);
        float seg = 58 * k, wide = (back ? 4.4f : 6.6f) * k, lean = (M.hash(q.seed) - 0.5f) * 0.12f;
        int n = 8 + (int) (5 * M.hash(q.seed + 1)), snap = M.hash(q.seed + 5) < 0.24f ? n / 2 + 1 : 99;
        batch.begin(g, as.soft, false);
        float px = x, py = y + 8;
        for (int i = 0; i < n; i++) {
            float h = i / (float) n, a = lean + 0.05f * h * M.sin(v.time * 0.8f + q.seed) + 0.16f * h * h * M.sign(lean + 1e-3f);
            if (i >= snap) a += 1.9f * M.sign(lean + 1e-3f); // 折断的那一截耷拉着
            float w = wide * (1 - 0.55f * h), nx = px + seg * M.sin(a), ny = py - seg * M.cos(a);
            batch.line(px, py, nx, ny, w, w * 0.94f, stem, stem);
            batch.line(px + w * 0.45f, py, nx + w * 0.42f, ny, w * 0.16f, w * 0.16f, edge, edge);
            batch.line(nx - w * 1.35f, ny, nx + w * 1.35f, ny, 1.8f * k, 1.8f * k, stem, stem); // 节
            if (i > n / 3 && M.hash(q.seed + i * 3) > 0.2f) {
                float side = M.hash(q.seed + i * 7) < 0.5f ? 1 : -1, ex = nx + side * 42 * k, ey = ny - 22 * k;
                batch.line(nx, ny, ex, ey, 1.5f * k, 0.8f * k, stem, stem);
                for (int j = 0; j < 5; j++) {
                    float la = side * (0.5f + j * 0.34f) + 0.14f * M.sin(v.time * 1.7f + i + j), ln = (26 + 16 * M.hash(q.seed + i * 11 + j)) * k;
                    float bx = M.lerp(nx, ex, 0.45f + 0.13f * j), by = M.lerp(ny, ey, 0.45f + 0.13f * j), mx = bx + ln * 0.4f * M.sin(la), my = by + ln * 0.4f * Math.abs(M.cos(la)) + 2;
                    batch.line(bx, by, mx, my, 0.6f, 3.1f * k, leaf, leaf);
                    batch.line(mx, my, bx + ln * M.sin(la), by + ln * Math.abs(M.cos(la)) + 9 * k, 3.1f * k, 0.3f, leaf, leaf);
                }
            }
            px = nx;
            py = ny;
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 牌坊

    /** 一道带飞檐的梁：两端翘起，压着一排瓦 */
    private void beam(Gfx g, float x0, float x1, float y, float h, float curl, int dark, int lit) {
        int n = 8;
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n * 2 - 1, c = curl * u * u * Math.abs(u);
            poly[i * 2] = M.lerp(x0, x1, i / (float) n);
            poly[i * 2 + 1] = y - h - c;
            poly[(2 * n + 1 - i) * 2] = M.lerp(x0 + h * 0.8f, x1 - h * 0.8f, i / (float) n);
            poly[(2 * n + 1 - i) * 2 + 1] = y - c * 0.72f;
        }
        g.poly(poly, 2 * n + 2, dark);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < n; i++) batch.line(poly[i * 2], poly[i * 2 + 1], poly[i * 2 + 2], poly[i * 2 + 3], h * 0.10f + 1, h * 0.10f + 1, lit, lit);
        int tiles = (int) ((x1 - x0) / 15);
        for (int i = 1; i < tiles; i++) {
            float t = i / (float) tiles, u = t * 2 - 1, c = curl * u * u * Math.abs(u), x = M.lerp(x0, x1, t);
            batch.line(x, y - h - c + 3, M.lerp(x0 + h * 0.8f, x1 - h * 0.8f, t), y - c * 0.72f - 1, 0.9f, 1.3f, M.alpha(lit, 0.55f), M.alpha(lit, 0.3f));
        }
        batch.end();
    }

    private void post(float x, float y, float h, float w, float lean, int dark, int lit) {
        batch.line(x, y + 8, x + lean, y - h, w, w * 0.92f, dark, dark);
        batch.line(x + w * 0.45f, y, x + lean + w * 0.42f, y - h, w * 0.15f, w * 0.15f, lit, lit);
    }

    private void gate(Gfx g, float x, float y, float k) {
        int dark = ink(0xFF1C1624), lit = ink(0xFF7B6F8A), red = ink(0xFF4A2228);
        batch.begin(g, as.soft, false);
        post(x - 330 * k, y, 300 * k, 13 * k, 0, red, lit);
        post(x - 130 * k, y, 420 * k, 16 * k, 0, red, lit);
        post(x + 130 * k, y, 420 * k, 16 * k, 4, red, lit);
        post(x + 330 * k, y, 168 * k, 13 * k, 16, red, lit); // 右边这根断了
        for (int i = 0; i < 4; i++) {
            float px = x + (i < 2 ? i == 0 ? -330 : -130 : i == 2 ? 130 : 330) * k;
            batch.line(px, y + 8, px, y - 34 * k, 23 * k, 20 * k, dark, dark);
        }
        batch.end();
        beam(g, x - 420 * k, x - 100 * k, y - 296 * k, 26 * k, 34 * k, dark, lit);
        beam(g, x - 210 * k, x + 210 * k, y - 416 * k, 34 * k, 46 * k, dark, lit);
        beam(g, x - 150 * k, x + 150 * k, y - 326 * k, 15 * k, 0, dark, lit);
        quad(x - 74 * k, y - 408 * k, x + 74 * k, y - 408 * k, x + 70 * k, y - 344 * k, x - 70 * k, y - 344 * k); // 匾
        g.poly(poly, 4, ink(0xFF2B2230));
        g.text("倒悬楼", x, y - 362 * k, 40 * k, ink(0xC0C9A878), Gfx.CENTER);
        batch.begin(g, as.soft, false); // 斜挂着的断梁
        batch.line(x + 140 * k, y - 318 * k, x + 318 * k, y - 150 * k, 11 * k, 9 * k, dark, dark);
        batch.line(x + 142 * k, y - 325 * k, x + 318 * k, y - 158 * k, 1.5f, 1.5f, lit, lit);
        batch.end();
    }

    // ---------------------------------------------------------------- 巨骨

    /** 半埋的肋骨：一根脊梁伏在地上，肋条向一侧弯起来 */
    private void bone(Gfx g, World.Relic q, float x, float y, float k) {
        int pale = ink(0xFFC9BFBE), mid = ink(0xFF8E8390), deep = ink(0xFF453C50);
        float dir = q.turn;
        for (int far = 1; far >= 0; far--) {
            for (int i = 0; i < 8; i++) {
                float t = i / 7f, bx = x + dir * (-250 + 74 * i + far * 26) * k, tall = (150 + 170 * M.sin(M.PI * (0.18f + 0.66f * t))) * k * (far == 1 ? 0.86f : 1), cut = M.hash(q.seed + i * 7 + far) < 0.28f ? 0.62f : 1;
                for (int layer = 0; layer < 3; layer++) {
                    brush.begin();
                    for (int p = 0; p <= 12; p++) {
                        float s = p / 12f * cut, a = s * 2.35f, w = (layer == 0 ? 11.5f : layer == 1 ? 8.5f : 2.4f) * k * (1.05f - 0.75f * s) * (far == 1 ? 0.8f : 1);
                        float off = layer == 2 ? 3.4f * k * (1 - 0.6f * s) : 0;
                        brush.add(bx + dir * (92 * (1 - M.cos(a)) * k) + off, y + 12 * k - tall * (float) Math.pow(M.sin(a), 0.86f), w,
                                layer == 0 ? deep : far == 1 ? M.mix(mid, deep, 0.4f) : layer == 1 ? mid : pale);
                    }
                    if (far == 0 || layer < 2) brush.draw(g, as.soft, false);
                }
            }
        }
        batch.begin(g, as.soft, false); // 脊椎：一节一节
        for (int i = 0; i < 15; i++) {
            float bx = x + dir * (-300 + 42 * i) * k, by = y + 9 * k - 5 * k * M.sin(i * 0.5f), w = (14 - 0.4f * i) * k;
            batch.line(bx - 15 * k, by, bx + 15 * k, by, w, w * 0.9f, deep, deep);
            batch.line(bx - 12 * k, by - 3 * k, bx + 12 * k, by - 3 * k, w * 0.62f, w * 0.55f, mid, mid);
            batch.line(bx, by - w * 0.6f, bx - dir * 7 * k, by - w * 1.9f, 4.5f * k, 1.2f * k, mid, pale);
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 断晷

    /** 蚀顶的巨晷：一道立着的石环，断了一截，晷针斜指着天 */
    private void dial(Gfx g, float x, float y) {
        float rx = 560, ry = 590, cx = x, cy = y - 470;
        int dark = ink(0xFF6C5F72), face = ink(0xFF93848E), pale = ink(0xFFB8A7A6), line = ink(0xFF453A4C);
        for (int part = 0; part < 6; part++) {
            for (int layer = 0; layer < 3; layer++) {
                brush.begin();
                for (int i = 0; i <= 16; i++) {
                    float a = -2.02f + (part + i / 16f) / 6 * (M.TAU - 0.60f), wob = 1 + 0.010f * (M.noise(part * 5 + i * 0.6f) - 0.5f);
                    float d = layer == 2 ? -21 : 0;
                    brush.add(cx + M.cos(a) * (rx + d) * wob, cy + M.sin(a) * (ry + d) * wob, layer == 0 ? 38 : layer == 1 ? 29 : 3.2f, layer == 0 ? dark : layer == 1 ? face : pale);
                }
                brush.draw(g, as.soft, false);
            }
        }
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 60; i++) {
            float a = i / 60f * M.TAU;
            if (a > 3.95f && a < 4.36f) continue; // 断口
            boolean big = i % 5 == 0;
            float r0 = big ? 0.945f : 0.965f, r1 = big ? 1.055f : 1.02f, c = M.cos(a), s = M.sin(a);
            batch.line(cx + c * rx * r0, cy + s * ry * r0, cx + c * rx * r1, cy + s * ry * r1, big ? 4.2f : 1.9f, big ? 3.4f : 1.4f, line, line);
        }
        // 晷针
        batch.line(cx - 120, y + 20, cx + 205, cy - 215, 30, 7, dark, dark);
        batch.line(cx - 108, y + 16, cx + 206, cy - 214, 21, 4.5f, face, face);
        batch.line(cx - 92, y + 10, cx + 208, cy - 212, 2.6f, 1.6f, pale, pale);
        batch.end();
        g.glow(cx + 205, cy - 216, 60 + 8 * M.sin(v.time * 1.7f), 0x60A070F0, true);
        for (int i = 0; i < 6; i++) { // 断下来的石块
            float px = x + 430 + i * 62 + 20 * M.hash(i), s = 16 + 26 * M.hash(i * 7);
            for (int q = 0; q < 6; q++) {
                float a = q * M.TAU / 6 + i;
                poly[q * 2] = px + M.cos(a) * s * (0.8f + 0.4f * M.hash(i * 5 + q));
                poly[q * 2 + 1] = y - s * 0.45f + M.sin(a) * s * 0.7f * (0.8f + 0.4f * M.hash(i * 3 + q));
            }
            g.polyGrad(poly, 6, y - s, face, y + s * 0.4f, line);
        }
    }

    // ---------------------------------------------------------------- 水里的

    private void bell(Gfx g, World.Relic q, float x, float y, float k) {
        float ct = M.cos(q.turn), st = M.sin(q.turn);
        float[] side = BELL_SIDE;
        int n = side.length / 2;
        for (int i = 0; i < n; i++) {
            at(i, x, y, side[i * 2] * k, side[i * 2 + 1] * k, ct, st);
            at(2 * n - 1 - i, x, y, -side[i * 2] * k, side[i * 2 + 1] * k, ct, st);
        }
        g.polyGrad(poly, 2 * n, y - 230 * k, ink(0xFF4F5560), y + 30 * k, ink(0xFF17161F));
        batch.begin(g, as.soft, false);
        int band = ink(0xFF7C8088), dark = ink(0xFF14121B);
        for (float h : BELL_BANDS) {
            float w = h < 100 ? 103 : 88;
            at(0, x, y, -w * k, h * k, ct, st);
            at(1, x, y, w * k, h * k, ct, st);
            batch.line(poly[0], poly[1], poly[2], poly[3], 1.8f, 1.8f, band, dark);
        }
        for (int i = 0; i < 12; i++) { // 钟乳
            float px = (i % 6 - 2.5f) * 29 * k, py = (i < 6 ? 84 : 118) * k;
            at(0, x, y, px, py, ct, st);
            batch.line(poly[0] - 3, poly[1], poly[0] + 3, poly[1], 4.6f * k, 4.6f * k, dark, dark);
            batch.line(poly[0] - 2, poly[1] - 2, poly[0] + 1, poly[1] - 2, 2.0f * k, 2.0f * k, band, band);
        }
        at(0, x, y, -20 * k, 232 * k, ct, st);
        at(1, x, y, 0, 268 * k, ct, st);
        at(2, x, y, 20 * k, 232 * k, ct, st);
        batch.line(poly[0], poly[1], poly[2], poly[3], 7 * k, 6 * k, dark, dark);
        batch.line(poly[2], poly[3], poly[4], poly[5], 6 * k, 7 * k, dark, dark);
        at(0, x, y, 74 * k, 176 * k, ct, st);
        at(1, x, y, 96 * k, 50 * k, ct, st);
        batch.line(poly[0], poly[1], poly[2], poly[3], 3.4f * k, 2.4f * k, ink(0xC0A8ACB4), ink(0x40A8ACB4));
        batch.end();
        ripples(g, x, y, 190 * k, q.seed);
    }

    /** 水里的东西四周一圈圈荡开的细纹 */
    private void ripples(Gfx g, float x, float y, float r, int seed) {
        for (int i = 0; i < 2; i++) {
            float u = (v.time * 0.22f + i * 0.5f + M.hash(seed)) % 1, rr = r * (0.8f + 0.7f * u);
            brush.begin();
            for (int p = 0; p <= 30; p++) {
                float a = p / 30f * M.TAU;
                brush.add(x + M.cos(a) * rr, y + 3 + M.sin(a) * rr * 0.07f, 1.6f, M.alpha(ink(0x70EAE4F0), M.sin(M.PI * u)));
            }
            brush.draw(g, as.soft, false);
        }
    }

    private void boat(Gfx g, World.Relic q, float x, float y, float k) {
        float ct = M.cos(q.turn), st = M.sin(q.turn);
        float[] hull = BOAT_HULL;
        int n = hull.length / 2;
        for (int i = 0; i < n; i++) at(i, x, y, hull[i * 2] * k, hull[i * 2 + 1] * k, ct, st);
        g.polyGrad(poly, n, y - 130 * k, ink(0xFF423744), y + 30 * k, ink(0xFF17121D));
        batch.begin(g, as.soft, false);
        int dark = ink(0xFF120E18), lit = ink(0xB07A6E80);
        for (int i = 0; i < 4; i++) { // 船板的缝
            for (int p = 0; p < 9; p++) {
                float u0 = -300 + p * 74, u1 = u0 + 74, d0 = 74 - i * 23 + 0.0009f * u0 * u0, d1 = 74 - i * 23 + 0.0009f * u1 * u1;
                if (d0 < -20 && d1 < -20) continue;
                at(0, x, y, u0 * k * (1 - i * 0.04f), d0 * 0.72f * k, ct, st);
                at(1, x, y, u1 * k * (1 - i * 0.04f), d1 * 0.72f * k, ct, st);
                batch.line(poly[0], poly[1], poly[2], poly[3], 1.2f, 1.2f, i == 0 ? lit : dark, i == 0 ? lit : dark);
            }
        }
        for (int i = 0; i < 6; i++) { // 露出来的肋木
            float px = (-190 + i * 72) * k, h = (110 + 40 * M.hash(q.seed + i)) * k;
            at(0, x, y, px, 40 * k, ct, st);
            at(1, x, y, px + 9 * k, h, ct, st);
            batch.line(poly[0], poly[1], poly[2], poly[3], 6 * k, 3.6f * k, dark, dark);
        }
        at(0, x, y, 30 * k, 40 * k, ct, st);
        at(1, x, y, -34 * k, 330 * k, ct, st);
        batch.line(poly[0], poly[1], poly[2], poly[3], 9 * k, 6 * k, dark, dark); // 桅
        float mx = poly[2], my = poly[3];
        for (int i = 0; i < 5; i++) { // 剩下几缕帆
            float sway = 9 * M.sin(v.time * 1.1f + i), len = (70 + 60 * M.hash(q.seed + i * 5)) * k, px = mx + (8 + i * 24) * k, py = my + (10 + i * 7) * k;
            batch.line(px, py, px + 12 * k + sway, py + len, 10 * k, 3 * k, ink(0xE07F7484), ink(0x50584E62));
        }
        batch.line(mx - 30 * k, my + 2, mx + 128 * k, my + 40 * k, 4 * k, 3 * k, dark, dark);
        batch.end();
        ripples(g, x, y, 400 * k, q.seed);
    }

    private void lotus(Gfx g, World.Relic q, float x, float y, float k) {
        int stem = ink(0xFF2B2530), leaf = ink(0xFF3E3640), lit = ink(0xFF786C78);
        batch.begin(g, as.soft, false);
        for (int s = 0; s < 3; s++) {
            float f = M.hash(q.seed + s * 7), h = (56 + 84 * f) * k, dir = (s == 1 ? -1 : 1) * q.turn, sway = 3 * M.sin(v.time * 0.9f + q.seed + s);
            float x0 = x + (s - 1) * 26 * k, x1 = x0 + dir * 10 * k + sway * 0.5f, x2 = x0 + dir * 30 * k + sway;
            batch.line(x0, y + 3, x1, y - h * 0.62f, 2.0f * k, 1.7f * k, stem, stem);
            batch.line(x1, y - h * 0.62f, x2, y - h, 1.7f * k, 1.4f * k, stem, stem);
            if (s == 2) { // 莲蓬
                batch.line(x2, y - h, x2 + dir * 12 * k, y - h + 13 * k, 3 * k, 8.5f * k, stem, leaf);
                continue;
            }
            for (int i = 0; i < 6; i++) { // 枯叶：几片皱褶耷拉下来
                float a = (i - 2.5f) * 0.42f + 0.05f * M.sin(v.time * 1.3f + i), len = (26 + 13 * M.hash(q.seed + i * 3 + s)) * k;
                float ex = x2 + M.sin(a) * len, ey = y - h + 6 * k + Math.abs(M.cos(a)) * len * 0.8f;
                batch.line(x2, y - h, ex, ey, 1.6f * k, 6.6f * k, leaf, i % 2 == 0 ? leaf : stem);
                if (i % 2 == 0) batch.line(x2, y - h, ex, ey, 0.7f, 0.9f, lit, lit & 0xFFFFFF);
            }
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 洞里的

    private void fungus(Gfx g, World.Relic q, float x, float y, float k) {
        float pulse = 0.75f + 0.25f * M.sin(v.time * 1.1f + q.seed);
        g.glow(x, y - 16 * k, 130 * k, M.alpha(0x3C5CC8E0, pulse), true);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 6; i++) {
            float f = M.hash(q.seed + i * 5), px = x + (i - 2.5f) * 15 * k, h = (13 + 26 * f) * k, w = (5 + 6 * f) * k, lean = 5 * (f - 0.5f) * k;
            batch.line(px, y + 3, px + lean, y - h, 1.9f * k, 1.4f * k, 0xFF4C6680, 0xFF9CD8E8);
            batch.line(px + lean - w, y - h + 2, px + lean + w, y - h + 2, 3.2f * k, 3.2f * k, 0xFF2E5470, 0xFF2E5470);
            batch.line(px + lean - w * 0.7f, y - h - 1, px + lean + w * 0.7f, y - h - 1, 2.6f * k, 2.6f * k, M.alpha(0xFF8CF0FF, pulse), M.alpha(0xFF8CF0FF, pulse));
        }
        for (int i = 0; i < 5; i++) { // 浮起来的光点
            float u = (v.time * 0.16f + M.hash(q.seed + i * 9)) % 1, px = x + 46 * k * (M.hash(q.seed + i) - 0.5f) + 9 * M.sin(u * 8 + i);
            int c = M.alpha(0xD0A0F0FF, M.sin(M.PI * u));
            batch.line(px - 1.3f, y - 20 - 120 * u, px + 1.3f, y - 20 - 120 * u, 1.4f, 1.4f, c, c);
        }
        batch.end();
    }

    /** 从裂缝里漏下来的天光；amount 供身前身后分两层画 */
    void shaft(Gfx g, View v, World.Relic q, float amount) {
        float x = v.sx(q.x, 0), y = v.sy(q.y, 0), k = q.size, len = 1250, bend = q.turn * len;
        for (int i = 0; i < 4; i++) {
            float s = M.hash(q.seed + i * 3), at = (i - 1.5f) * 34 * k, w = (15 + 26 * s) * k, wide = w * 1.8f + 26 * k, a = amount * (0.55f + 0.45f * M.sin(v.time * (0.35f + 0.2f * s) + i * 2));
            batch.begin(g, as.soft, false);
            for (int p = 0; p < 6; p++) { // 越往下越宽、越淡
                float u = p / 6f, n = (p + 1) / 6f;
                batch.line(x + M.lerp(at, at * 1.7f + bend, u), y - 40 + (len + 40) * u, x + M.lerp(at, at * 1.7f + bend, n), y - 40 + (len + 40) * n, M.lerp(w, wide, u), M.lerp(w, wide, n),
                        M.alpha(0x50D8D4F0, a * (1 - u) * (p == 0 ? 0.9f : 1)), M.alpha(0x50D8D4F0, a * (1 - n)));
            }
            batch.end();
        }
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 16; i++) { // 光里的尘
            float u = (v.time * 0.05f + M.hash(q.seed + i * 5)) % 1, px = x + bend * u + (M.hash(q.seed + i) - 0.5f) * 150 * k + 12 * M.sin(v.time * 0.6f + i), py = y + len * u;
            int c = M.alpha(0xB0F0ECFF, amount * M.sin(M.PI * u));
            batch.line(px - 1.2f, py, px + 1.2f, py, 1.3f, 1.3f, c, c);
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 倒悬楼

    /** 四层飞檐的左右和高度，和 {@link Realm} 里的一致 */
    private static final float[][] STOREY = {{1990, 2262, 740}, {2262, 2532, 620}, {2532, 2800, 480}, {2800, 3060, 300}};

    private final float[] door = new float[32];

    /** 楼身：每层的柱、板壁、直棂窗、栏杆。檐本身是踩得上去的，另外画 */
    private void pagoda(Gfx g, float x, float y) {
        int dark = ink(0xFF201926), red = ink(0xFF4A2228), lit = ink(0xFF8A6E74), paper = ink(0xFFBDB0AE), shade = ink(0xFF74697A);
        for (float[] s : STOREY) {
            float y0 = v.sy(s[0], 0), y1 = v.sy(s[1], 0) + 14, half = s[2];
            quad(x - half, y0 + 4, x + half, y0 + 4, x + half, y1, x - half, y1);
            g.polyGrad(poly, 4, y1, shade, y0, paper);
            batch.begin(g, as.soft, false);
            int bays = Math.round(half / 60), doors = 0;
            for (int i = 0; i <= bays * 2; i++) {
                float px = x - half + i * half / bays;
                boolean pillar = i % 2 == 0;
                if (pillar) {
                    batch.line(px, y0 + 6, px, y1, 9, 8, red, dark);
                    batch.line(px + 4, y0, px + 4, y1 + 20, 1.2f, 1.2f, lit, lit);
                } else if (M.hash(i * 7 + (int) half) > 0.25f) { // 窗棂；有几扇早就没了
                    float w = half / bays * 0.62f, top = M.lerp(y1, y0, 0.22f), low = M.lerp(y1, y0, 0.74f);
                    for (int q = -3; q <= 3; q++) batch.line(px + q * w / 3, top, px + q * w / 3, low, 1.5f, 1.5f, dark, dark);
                    for (int q = 0; q <= 3; q++) batch.line(px - w, M.lerp(top, low, q / 3f), px + w, M.lerp(top, low, q / 3f), q % 3 == 0 ? 2.6f : 1.2f, q % 3 == 0 ? 2.6f : 1.2f, dark, dark);
                } else {
                    float w = half / bays * 0.66f;
                    door[doors++] = px - w;
                    door[doors++] = px + w;
                }
            }
            batch.line(x - half, y1 + 12, x + half, y1 + 12, 8, 8, dark, dark); // 额枋
            batch.line(x - half - 30, y0 - 34, x + half + 30, y0 - 34, 2.4f, 2.4f, dark, dark); // 栏杆
            batch.line(x - half - 30, y0 - 14, x + half + 30, y0 - 14, 1.6f, 1.6f, dark, dark);
            for (float px = x - half - 30; px <= x + half + 30; px += 34) batch.line(px, y0 + 2, px, y0 - 38, 2.0f, 2.0f, dark, dark);
            batch.end();
            for (int i = 0; i < doors; i += 2) { // 门板没了，里头黑着
                quad(door[i], M.lerp(y1, y0, 0.2f), door[i + 1], M.lerp(y1, y0, 0.2f), door[i + 1], y0, door[i], y0);
                g.polyGrad(poly, 4, M.lerp(y1, y0, 0.2f), dark, y0, ink(0xFF3A3040));
            }
            for (int side = -1; side <= 1; side += 2) lamp(g, x + side * (half + 70), y1 + 26, s[1] > 2600 ? 0.8f : 1, side);
        }
        float top = v.sy(3060, 0); // 塔刹
        batch.begin(g, as.soft, false);
        batch.line(x, top + 6, x + 9, top - 230, 9, 1.5f, dark, dark);
        for (int i = 0; i < 6; i++) batch.line(x - 26 + i * 3, top - 40 - i * 24, x + 26 - i * 3 + 3, top - 41 - i * 24, 5, 5, dark, dark);
        batch.end();
        g.glow(x + 9, top - 232, 34, 0x90C08CFF, true);
    }

    /** 檐角挂的灯笼，风里轻轻晃 */
    private void lamp(Gfx g, float x, float y, float k, int side) {
        float a = 0.16f * M.sin(v.time * 1.4f + x * 0.01f), cx = x + 46 * k * M.sin(a), cy = y + 46 * k;
        batch.begin(g, as.soft, false);
        batch.line(x, y - 20, cx, cy - 18 * k, 0.9f, 0.9f, 0xFF16111D, 0xFF16111D);
        batch.end();
        g.glow(cx, cy, 96 * k, 0x40E8542C, true);
        batch.begin(g, as.soft, false);
        for (int i = -2; i <= 2; i++) batch.line(cx + i * 6 * k, cy - (19 - 2 * i * i) * k, cx + i * 6 * k, cy + (19 - 2 * i * i) * k, 5.4f * k, 5.4f * k, i == 0 ? 0xFFF08A50 : 0xFFC84830, i == 0 ? 0xFFE06A3C : 0xFFA03428);
        batch.line(cx - 9 * k, cy - 19 * k, cx + 9 * k, cy - 19 * k, 2.4f, 2.4f, 0xFF16111D, 0xFF16111D);
        batch.line(cx - 9 * k, cy + 19 * k, cx + 9 * k, cy + 19 * k, 2.4f, 2.4f, 0xFF16111D, 0xFF16111D);
        for (int i = -1; i <= 1; i++) batch.line(cx + i * 4 * k, cy + 20 * k, cx + i * 5 * k - 10 * a * k, cy + 40 * k, 0.9f, 0.6f, 0xFFA03428, 0x60A03428);
        batch.end();
    }

    /** 能踩的飞檐：瓦垄、檐口、两端翘起的角 */
    void eave(Gfx g, View v, World.Mass m, float night, float r, float g1, float b) {
        tone(v, night, r, g1, b);
        int dark = ink(0xFF1D1722), lit = ink(0xFF7E7286), mid = ink(0xFF352C3D);
        int n = 14;
        for (int i = 0; i <= n; i++) {
            float x = M.lerp(m.x0, m.x1, i / (float) n), y = v.sy(m.topAt(x), 0);
            poly[i * 2] = v.sx(x, 0);
            poly[i * 2 + 1] = y;
            float in = M.lerp(m.x0 + 66, m.x1 - 66, i / (float) n);
            poly[(2 * n + 1 - i) * 2] = v.sx(in, 0);
            poly[(2 * n + 1 - i) * 2 + 1] = v.sy(m.topAt(in), 0) + 38;
        }
        g.polyGrad(poly, 2 * n + 2, v.sy(m.top[0], 0) - 6, mid, v.sy(m.top[m.top.length / 2], 0) + 38, dark);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < n; i++) batch.line(poly[i * 2], poly[i * 2 + 1] + 1, poly[i * 2 + 2], poly[i * 2 + 3] + 1, 3.0f, 3.0f, dark, dark);
        for (int i = 0; i < n; i++) batch.line(poly[i * 2], poly[i * 2 + 1] - 1.4f, poly[i * 2 + 2], poly[i * 2 + 3] - 1.4f, 0.9f, 0.9f, lit, lit);
        for (float x = m.x0 + 14; x < m.x1 - 8; x += 19) { // 瓦垄
            float in = M.lerp(m.x0 + 66, m.x1 - 66, (x - m.x0) / (m.x1 - m.x0)), y = v.sy(m.topAt(x), 0), y2 = v.sy(m.topAt(in), 0) + 36;
            batch.line(v.sx(x, 0), y + 4, v.sx(in, 0), y2, 1.5f, 2.2f, M.alpha(lit, 0.62f), M.alpha(lit, 0.34f));
            batch.line(v.sx(in, 0) - 4, y2 + 1, v.sx(in, 0) + 4, y2 + 1, 3.4f, 3.4f, dark, dark);
        }
        for (int side = 0; side < 2; side++) { // 檐角一只小小的脊兽
            float x = v.sx(side == 0 ? m.x0 + 8 : m.x1 - 8, 0), y = v.sy(side == 0 ? m.topAt(m.x0 + 8) : m.topAt(m.x1 - 8), 0), d = side == 0 ? -1 : 1;
            batch.line(x, y + 2, x + d * 15, y - 17, 5, 1.2f, dark, dark);
            batch.line(x - d * 12, y, x - d * 10, y - 13, 4.4f, 2.6f, dark, dark);
            batch.line(x - d * 10, y - 12, x - d * 4, y - 15, 2.8f, 1.0f, dark, dark);
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 碑海

    /** 《招魂》里的几句，刻在巨碑上，已经磨得很淡 */
    private static final String[] CARVED = {"魂兮归来", "去君恒干", "何为四方", "舍君乐处", "反故居些"};
    private static final String[][] CARVED_CHARS = new String[CARVED.length][4];

    static {
        for (int s = 0; s < CARVED.length; s++) {
            for (int i = 0; i < 4; i++) CARVED_CHARS[s][i] = CARVED[s].substring(i, i + 1);
        }
    }

    private void inscription(Gfx g, World.Relic q, float x, float y) {
        String[] s = CARVED_CHARS[Math.floorMod((int) (q.x / 300), CARVED.length)];
        for (int i = 0; i < 4; i++) {
            float cy = y + 170 + i * 142;
            String c = s[i];
            g.text(c, x + 3, cy + 3, 128, ink(0x50F0E8F0), Gfx.CENTER);
            g.text(c, x, cy, 128, ink(0x9C1B1524), Gfx.CENTER);
        }
    }
}
