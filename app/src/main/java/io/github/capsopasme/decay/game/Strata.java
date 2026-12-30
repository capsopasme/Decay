package io.github.capsopasme.decay.game;

/**
 * 地貌：每隔几秒，脚下换一种模样、路边换一种景物——石砌遗迹、木栈道、盘根古藤、晶矿、花甸、飞檐瓦顶，还有钻进去的幽洞。
 * 颜色都从眼下这张地图的调子里调，换了地图也是一家人。只管画，不碰脚下的判定。
 */
final class Strata {
    static final int PLAIN = 0, RUINS = 1, PLANKS = 2, ROOTS = 3, CRYSTAL = 4, MEADOW = 5, TILES = 6, CAVE = 7, STYLES = 8;

    private final Skim game;
    private float time;
    private int rockS, rockL, leafS, leafL, spark, fog;
    private View v;
    private float left, right;

    Strata(Skim game) {
        this.game = game;
    }

    private void colours() {
        Biome c = game.scape.look;
        rockS = c.rgb(Biome.ROCK_S);
        rockL = c.rgb(Biome.ROCK_L);
        leafS = c.rgb(Biome.LEAF_S);
        leafL = c.rgb(Biome.LEAF_L);
        spark = c.rgb(Biome.SPARK);
        fog = c.rgb(Biome.FOG);
    }

    /** 掺上雾色往后退 */
    private int far(int c, float k) {
        return M.mix(c, fog, k) & 0xFFFFFF | c & 0xFF000000;
    }

    private static float h(Road.Patch p, int n) {
        return M.hash(n * 31 + (int) (p.seed * 9973));
    }

    /** 垫在路后头的 */
    void back(Gfx g, View view, float l, float r) {
        v = view;
        left = l;
        right = r;
        time = v.time;
        colours();
        for (Road.Patch p : game.road.patches) {
            if (!p.live || p.style == PLAIN) continue;
            float a = v.sx(p.x0, 0), b = v.sx(p.x1, 0);
            if (b < left - 500 || a > right + 500) continue;
            switch (p.style) {
                case RUINS:
                    colonnade(g, p);
                    break;
                case PLANKS:
                    lanterns(g, p);
                    break;
                case ROOTS:
                    greatRoots(g, p);
                    break;
                case CRYSTAL:
                    spires(g, p);
                    break;
                case MEADOW:
                    reeds(g, p);
                    break;
                case TILES:
                    pavilions(g, p);
                    break;
                case CAVE:
                    cavern(g, p);
                    break;
                default:
                    break;
            }
        }
    }

    /** 盖在路面和崖壁上的 */
    void face(Gfx g, View view, float l, float r) {
        v = view;
        left = l;
        right = r;
        Road road = game.road;
        for (Road.Patch p : road.patches) {
            if (!p.live || p.style == PLAIN) continue;
            if (v.sx(p.x1, 0) < left - 60 || v.sx(p.x0, 0) > right + 60) continue;
            for (int i = 0; i < road.size; i++) {
                Road.Slab s = road.get(i);
                if (s.kind != Road.HILL || s.seed < 0) continue;
                float a = Math.max(Math.max(s.x0 + (s.joined ? 0 : 14), p.x0), v.camX + left - 160);
                float b = Math.min(Math.min(s.x1 - (s.joins ? 0 : 14), p.x1), v.camX + right + 160);
                if (b - a < 30) continue;
                switch (p.style) {
                    case RUINS:
                        flags(g, p, s, a, b);
                        break;
                    case PLANKS:
                        boards(g, p, s, a, b);
                        break;
                    case ROOTS:
                        vines(g, p, s, a, b);
                        break;
                    case CRYSTAL:
                    case CAVE:
                        veins(g, p, s, a, b);
                        break;
                    case MEADOW:
                        blooms(g, p, s, a, b);
                        break;
                    case TILES:
                        roof(g, p, s, a, b);
                        break;
                    default:
                        break;
                }
            }
        }
    }

    /** 压在最前头的：幽洞的洞顶 */
    void front(Gfx g, View view, float l, float r) {
        v = view;
        left = l;
        right = r;
        for (Road.Patch p : game.road.patches) if (p.live && p.style == CAVE) ceiling(g, p);
    }

    // ---------------------------------------------------------------- 遗迹

    /** 路后头一排残柱，有的还连着半道拱 */
    private void colonnade(Gfx g, Road.Patch p) {
        float gap = 330;
        int body = far(M.mix(rockL, 0xFFD8CCB4, 0.55f), 0.34f), lit = far(M.mix(rockL, 0xFFFFF4DC, 0.7f), 0.30f), dark = far(M.mix(rockS, 0xFF6A5C70, 0.4f), 0.34f), moss = far(leafS, 0.30f);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i * gap < p.x1 - p.x0 - 80; i++) {
            float wx = p.x0 + 90 + i * gap + 70 * h(p, i);
            float x = v.sx(wx, 0);
            if (x < left - 400 || x > right + 200) continue;
            float ground = game.road.hill(wx);
            if (ground <= Road.NONE) continue;
            float base = v.sy(ground, 0) + 16, tall = 190 + 210 * h(p, i + 50), w = 46 + 18 * h(p, i + 9), top = base - tall;
            boolean broken = h(p, i + 70) < 0.42f;
            // 柱身：左亮右暗，三道凹槽
            m.quad(x - w / 2, base, x - w * 0.44f, top, x, top, x, base, lit, lit, body, body);
            m.quad(x, base, x, top, x + w * 0.44f, top, x + w / 2, base, body, body, dark, dark);
            for (int k = -1; k <= 1; k++) m.line(x + k * w * 0.24f, base - 4, x + k * w * 0.21f, top + 6, 3.4f, M.alpha(dark, 0.55f));
            for (int k = 1; k < 4; k++) { // 一节节石鼓的接缝
                float y = base - tall * k / 4f + 8 * h(p, i * 5 + k);
                m.line(x - w * 0.47f, y, x + w * 0.47f, y + 3, 3, M.alpha(dark, 0.8f));
            }
            m.rect(x - w * 0.68f, base - 18, x + w * 0.68f, base + 4, lit, dark);
            if (broken) { // 断口
                m.tri(x - w * 0.44f, top, x - w * 0.18f, top - 34 - 20 * h(p, i + 3), x + w * 0.02f, top, lit);
                m.tri(x - w * 0.04f, top, x + w * 0.22f, top - 16, x + w * 0.44f, top + 2, body);
                m.disc(x - w * 0.1f, top + 4, 9, moss);
            } else { // 柱头和上头那截横梁
                m.quad(x - w * 0.46f, top + 4, x - w * 0.80f, top - 16, x + w * 0.80f, top - 16, x + w * 0.46f, top + 4, body, lit, lit, dark);
                m.rect(x - w * 0.90f, top - 34, x + w * 0.90f, top - 16, lit, body);
                if (h(p, i + 90) < 0.55f) { // 连向下一根的半道拱
                    float x2 = x + gap * 0.62f, y2 = top - 34;
                    m.bend(x + w * 0.5f, top - 34, x + gap * 0.36f, top - 140, x2, y2 - 66, 30, 17, body);
                    m.bend(x + w * 0.5f, top - 46, x + gap * 0.36f, top - 150, x2 - 4, y2 - 76, 8, 5, lit);
                    m.tri(x2 - 12, y2 - 74, x2 + 20, y2 - 62, x2 + 2, y2 - 46, dark);
                }
                for (int k = 0; k < 3; k++) { // 垂下来的藤
                    float vx = x - w * 0.7f + k * w * 0.62f, len = 40 + 70 * h(p, i * 7 + k), sway = 7 * M.sin(time * 1.3f + i + k);
                    m.bend(vx, top - 18, vx + sway * 0.4f, top - 18 + len * 0.6f, vx + sway, top - 18 + len, 3.6f, 1, moss);
                    m.disc(vx + sway, top - 18 + len, 4.4f, far(leafL, 0.3f));
                }
            }
        }
        m.end();
    }

    /** 路面：一块块凿出来的石板，带棱、带缝、生着苔 */
    private void flags(Gfx g, Road.Patch p, Road.Slab s, float a, float b) {
        int top = M.mix(M.mix(rockL, 0xFFEADFC4, 0.6f), spark, 0.08f), face = M.mix(rockL, 0xFF9A8C86, 0.5f), shade = M.mix(rockS, 0xFF2C2434, 0.45f), moss = leafL;
        Mesh m = game.mesh.begin(g);
        for (int row = 0; row < 3; row++) {
            float gap = row == 0 ? 86 : row == 1 ? 120 : 154, off = row * 47, y0 = row == 0 ? -4 : row == 1 ? 27 : 63, y1 = row == 0 ? 27 : row == 1 ? 63 : 104;
            int from = (int) Math.floor((a - p.x0 - off) / gap), to = (int) Math.ceil((b - p.x0 - off) / gap);
            for (int i = from; i < to; i++) {
                float u0 = Math.max(a, p.x0 + off + i * gap + 3), u1 = Math.min(b, p.x0 + off + (i + 1) * gap - 3);
                if (u1 - u0 < 8 || row == 2 && h(p, i * 3 + 2) < 0.45f) continue;
                float ya = s.at(u0), yb = s.at(u1), x0 = v.sx(u0, 0), x1 = v.sx(u1, 0), sag = 4 * h(p, i + row * 100);
                float t0 = v.sy(ya, 0) + y0, t1 = v.sy(yb, 0) + y0, d0 = v.sy(ya, 0) + y1 - 3 + sag, d1 = v.sy(yb, 0) + y1 - 3 + sag;
                float dim = 1 - row * 0.2f - 0.12f * h(p, i * 7 + row);
                int c = M.mix(0xFF000000, face, Math.max(0.3f, dim)), e = M.mix(0xFF000000, shade, Math.max(0.4f, dim));
                m.quad(x0, t0, x1, t1, x1, d1, x0, d0, c, c, e, e);
                m.quad(x0, t0, x1, t1, x1 - 5, t1 + 7, x0 + 5, t0 + 7, row == 0 ? top : M.mix(c, top, 0.4f)); // 上棱受光
                m.line(x0 + 1, t0 + 4, x0 + 1, d0, 3, M.alpha(top, 0.35f));
                if (row == 0 && h(p, i + 40) < 0.4f) { // 裂纹
                    float cx = x0 + (x1 - x0) * (0.3f + 0.4f * h(p, i + 41)), cy = t0 + 6;
                    m.line(cx, cy, cx + 6, cy + 11, 2.2f, shade);
                    m.line(cx + 6, cy + 11, cx - 1, cy + 22, 1.6f, shade);
                }
                if (row == 1 && h(p, i + 60) < 0.3f) { // 刻的纹
                    float cx = (x0 + x1) / 2, cy = (t0 + d0) / 2 + 2;
                    m.quad(cx, cy - 11, cx + 14, cy, cx, cy + 11, cx - 14, cy, M.alpha(shade, 0.9f));
                    m.quad(cx, cy - 6, cx + 8, cy, cx, cy + 6, cx - 8, cy, M.alpha(spark, 0.55f + 0.25f * M.sin(time * 2 + i)));
                }
                if (row == 0 && h(p, i + 20) < 0.5f) for (int k = 0; k < 4; k++) { // 苔
                    float q = x0 + 8 + 11 * k + 20 * h(p, i + 21);
                    if (q < x1) m.disc(q, t0 + 2 + (t1 - t0) * (q - x0) / (x1 - x0), 6.5f - k, moss);
                }
            }
        }
        m.end();
    }

    // ---------------------------------------------------------------- 木栈道

    /** 路后头：一根根桩子拉着绳，隔一根挂一盏灯 */
    private void lanterns(Gfx g, Road.Patch p) {
        float gap = 210;
        int wood = far(M.mix(rockS, 0xFF6A4228, 0.65f), 0.18f), lite = far(M.mix(rockL, 0xFFD09A60, 0.6f), 0.18f), rope = far(M.mix(rockL, 0xFFC8A878, 0.6f), 0.2f);
        float px = 0, py = 0;
        boolean had = false;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i * gap <= p.x1 - p.x0; i++) {
            float wx = p.x0 + i * gap, x = v.sx(wx, 0);
            float ground = game.road.hill(wx);
            if (ground <= Road.NONE || x < left - 300 || x > right + 300) {
                had = false;
                continue;
            }
            float base = v.sy(ground, 0) + 10, tall = i % 3 == 0 ? 190 : 104, top = base - tall;
            m.line(x, base, x, top, 13, 11, wood, wood);
            m.line(x - 4, base, x - 4, top, 3, 3, lite, lite);
            m.disc(x, top, 8, lite);
            float ry = base - 92;
            if (had) m.bend(px, py, (px + x) / 2, (py + ry) / 2 + 46, x, ry, 4, 4, rope);
            px = x;
            py = ry;
            had = true;
            if (i % 3 == 0) { // 挑出去一根杆，挂着灯笼
                float sway = 5 * M.sin(time * 1.7f + i), lx = x + 42 + sway, ly = top + 46;
                m.line(x, top + 8, x + 44, top + 8, 7, wood);
                m.line(x + 42, top + 8, lx, ly - 18, 2.4f, rope);
                m.haze(lx, ly, 78, 78, M.alpha(0xFFFFA040, 0.30f));
                m.oval(lx, ly, 20, 24, 0xFFFF9A50, 0xFFE0482E);
                m.oval(lx - 2, ly - 2, 9, 15, 0xFFFFE0A0, 0xFFFFB060);
                m.rect(lx - 10, ly - 28, lx + 10, ly - 21, wood);
                m.rect(lx - 10, ly + 21, lx + 10, ly + 27, wood);
                m.line(lx, ly + 27, lx - sway * 0.6f, ly + 48, 2.6f, 0xFFFFC24A);
            }
        }
        m.end();
    }

    /** 桥面：一块块木板铺过去，底下是梁和斜撑的桩 */
    private void boards(Gfx g, Road.Patch p, Road.Slab s, float a, float b) {
        int top = M.mix(rockL, 0xFFE2B070, 0.68f), face = M.mix(rockS, 0xFF9A6434, 0.66f), dark = M.mix(rockS, 0xFF2E1A14, 0.6f), nail = 0xFF2A2028;
        Mesh m = game.mesh.begin(g);
        float gap = 168;
        for (int i = (int) Math.floor((a - p.x0) / gap); p.x0 + i * gap < b; i++) { // 桩和斜撑
            float wx = p.x0 + i * gap + 40;
            if (wx < a + 20 || wx > b - 20) continue;
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0), deep = 150 + 70 * h(p, i);
            m.line(x, y + 24, x, y + deep, 20, 14, face, M.alpha(dark, 0.0f));
            m.line(x, y + 40, x + 66, y + 112, 9, dark);
            m.line(x, y + 40, x - 66, y + 112, 9, dark);
            m.rect(x - 14, y + 30, x + 14, y + 42, dark);
            m.disc(x, y + 36, 3, top);
        }
        float step = 40;
        for (float wx = a; wx < b - 1; wx += step) { // 底梁
            float u1 = Math.min(b, wx + step), y0 = v.sy(s.at(wx), 0), y1 = v.sy(s.at(u1), 0);
            m.quad(v.sx(wx, 0), y0 + 17, v.sx(u1, 0), y1 + 17, v.sx(u1, 0), y1 + 36, v.sx(wx, 0), y0 + 36, face, face, dark, dark);
        }
        float pw = 38;
        for (int i = (int) Math.floor((a - p.x0) / pw); p.x0 + i * pw < b; i++) {
            float u0 = Math.max(a, p.x0 + i * pw + 2), u1 = Math.min(b, p.x0 + (i + 1) * pw - 2);
            if (u1 - u0 < 6) continue;
            float jut = 3.5f * (h(p, i + 5) - 0.5f), y0 = v.sy(s.at(u0), 0) + jut, y1 = v.sy(s.at(u1), 0) + jut, x0 = v.sx(u0, 0), x1 = v.sx(u1, 0);
            int c = M.mix(face, top, 0.35f + 0.65f * h(p, i));
            m.quad(x0, y0 - 5, x1, y1 - 5, x1, y1 + 5, x0, y0 + 5, M.mix(c, 0xFFFFF0D0, 0.35f), M.mix(c, 0xFFFFF0D0, 0.35f), c, c);
            m.quad(x0, y0 + 5, x1, y1 + 5, x1, y1 + 19, x0, y0 + 19, c, c, dark, dark);
            m.line(x0 + 7, y0 + 11, x0 + 7 + 8 * h(p, i + 8), y0 + 12, 1.6f, dark); // 木纹
            m.disc(x0 + 8, y0, 2.4f, nail);
            m.disc(x1 - 8, y1, 2.4f, nail);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 盘根

    /** 路后头几条合抱粗的老根拱过去：根身分明暗三层、带树皮纹，顶上是一团团叶子，藤一绺绺垂着 */
    private void greatRoots(Gfx g, Road.Patch p) {
        float gap = 560;
        int shade = far(M.mix(rockS, 0xFF2E1C18, 0.78f), 0.16f), bark = far(M.mix(rockL, 0xFF7E5232, 0.78f), 0.16f), lit = far(M.mix(rockL, 0xFFD2A674, 0.78f), 0.14f), moss = far(leafL, 0.14f);
        int ld = far(M.mix(leafS, 0xFF0E2416, 0.4f), 0.14f), lm = far(leafS, 0.10f), ll = far(M.mix(leafL, 0xFFD8F080, 0.3f), 0.08f);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i * gap < p.x1 - p.x0 - 200; i++) {
            float wx = p.x0 + 60 + i * gap + 120 * h(p, i);
            float x = v.sx(wx, 0);
            if (x < left - 700 || x > right + 200) continue;
            float g0 = game.road.hill(wx), g1 = game.road.hill(wx + 400);
            if (g0 <= Road.NONE || h(p, i + 20) < 0.24f) continue; // 隔三差五空一档，别像一排栅栏
            float y0 = v.sy(g0, 0) + 34, x1 = x + 320 + 220 * h(p, i + 1), y1 = g1 <= Road.NONE ? y0 : v.sy(g1, 0) + 34, peak = Math.min(y0, y1) - 400 - 290 * h(p, i + 2);
            float cx = (x + x1) / 2, ty = peak + 130;
            for (int k = 0; k < 4; k++) { // 根脚叉开扒着地
                float dir = k < 2 ? -1 : 1, out = 46 + 44 * (k & 1);
                m.bend(x + 6, y0 - 120, x + dir * out * 0.5f, y0 - 34, x + dir * out, y0 + 8, 34, 5, k < 2 ? bark : shade);
                m.bend(x1 - 6, y1 - 120, x1 + dir * out * 0.5f, y1 - 34, x1 + dir * out, y1 + 8, 30, 5, k < 2 ? bark : shade);
            }
            limb(m, x, y0, x + 30, peak + 90, cx, ty, 92, 56, shade, bark, lit);
            limb(m, cx, ty, x1 - 24, peak + 180, x1, y1, 56, 80, shade, bark, lit);
            limb(m, x + 36, y0, x + 150, peak + 260, x1 - 40, peak + 230, 30, 12, shade, bark, lit); // 缠着的细根
            for (int k = 0; k < 5; k++) { // 疙瘩和苔
                float t = 0.14f + 0.17f * k, ax = (1 - t) * (1 - t) * x + 2 * t * (1 - t) * (x + 30) + t * t * cx, ay = (1 - t) * (1 - t) * y0 + 2 * t * (1 - t) * (peak + 90) + t * t * ty;
                if (h(p, i * 5 + k) < 0.5f) {
                    m.oval(ax + 14, ay, 12, 17, shade, shade);
                    m.oval(ax + 12, ay - 2, 6, 9, bark, shade);
                } else for (int j = 0; j < 5; j++) m.disc(ax - 30 + 8 * j + 6 * h(p, k * 3 + j), ay - 14 - 5 * j * (k & 1), 9 - j, moss);
            }
            for (int k = 0; k < 10; k++) { // 垂藤
                float t = (k + 0.5f) / 10, ax, ay;
                if (k < 5) {
                    float q = t * 2;
                    ax = (1 - q) * (1 - q) * x + 2 * q * (1 - q) * (x + 30) + q * q * cx;
                    ay = (1 - q) * (1 - q) * y0 + 2 * q * (1 - q) * (peak + 90) + q * q * ty;
                } else {
                    float q = t * 2 - 1;
                    ax = (1 - q) * (1 - q) * cx + 2 * q * (1 - q) * (x1 - 24) + q * q * x1;
                    ay = (1 - q) * (1 - q) * ty + 2 * q * (1 - q) * (peak + 180) + q * q * y1;
                }
                if (h(p, i * 11 + k) < 0.3f || ay > Math.min(y0, y1) - 220) continue;
                float len = 60 + 150 * h(p, i * 13 + k), sway = 12 * M.sin(time * 1.1f + i * 2 + k);
                m.bend(ax, ay + 20, ax - sway * 0.3f, ay + len * 0.55f, ax + sway, ay + len, 4, 1.4f, ld);
                for (int j = 1; j <= 7; j++) {
                    float u = j / 7.4f, lx = ax + sway * u * u, ly = ay + 20 + (len - 20) * u, d = j % 2 == 0 ? 1 : -1;
                    m.quad(lx, ly, lx + d * 9, ly - 5, lx + d * 18, ly + 4, lx + d * 8, ly + 7, j % 2 == 0 ? ll : lm);
                }
            }
            for (int k = 0; k < 6; k++) { // 顶上的叶团
                float ax = cx - 200 + 80 * k + 30 * h(p, i + k), ay = ty - 40 + 40 * h(p, i * 3 + k) + 0.0016f * (ax - cx) * (ax - cx);
                foliage(m, ax, ay, 62 + 26 * h(p, k + 2), 40 + 12 * h(p, k + 4), ld, lm, ll, i * 17 + k);
            }
            foliage(m, x + 70, peak + 270, 46, 30, ld, lm, ll, i * 17 + 9);
        }
        m.end();
    }

    /** 一根老根：暗面打底，中间是皮色，迎光的一侧提一道亮，再刻两道纹 */
    private static void limb(Mesh m, float x0, float y0, float cx, float cy, float x1, float y1, float w0, float w1, int dark, int mid, int lit) {
        m.bend(x0, y0, cx, cy, x1, y1, w0, w1, dark);
        m.bend(x0 - w0 * 0.10f, y0, cx - 4, cy - w0 * 0.10f, x1 - w1 * 0.06f, y1 - w1 * 0.10f, w0 * 0.72f, w1 * 0.72f, mid);
        m.bend(x0 - w0 * 0.27f, y0, cx - 10, cy - w0 * 0.23f, x1 - w1 * 0.18f, y1 - w1 * 0.24f, w0 * 0.17f, w1 * 0.17f, lit);
        m.bend(x0 + w0 * 0.02f, y0, cx + 2, cy + w0 * 0.04f, x1, y1 + w1 * 0.02f, w0 * 0.05f, w1 * 0.05f, dark);
        m.bend(x0 + w0 * 0.20f, y0 - 8, cx + 9, cy + w0 * 0.20f, x1 + w1 * 0.1f, y1 + w1 * 0.18f, w0 * 0.04f, w1 * 0.04f, mid);
    }

    /** 一团叶子：底下衬一团暗，上头一片片尖叶分三层提亮 */
    private void foliage(Mesh m, float x, float y, float rx, float ry, int dark, int mid, int light, int seed) {
        m.oval(x, y, rx * 0.72f, ry * 0.72f, dark, dark);
        for (int k = 0; k < 44; k++) {
            float an = M.hash(seed * 53 + k) * M.TAU, rr = (float) Math.sqrt(M.hash(seed * 97 + k * 3));
            float lx = x + M.cos(an) * rx * rr, ly = y + M.sin(an) * ry * rr;
            float up = (ly - y) / ry + 0.3f * (lx - x) / rx;
            int c = up < -0.25f ? light : up < 0.35f ? mid : dark;
            float dir = an + 0.9f * (M.hash(seed + k * 11) - 0.5f) + 0.10f * M.sin(time * 1.7f + k), len = 17 + 11 * M.hash(seed * 7 + k);
            float ex = lx + M.cos(dir) * len, ey = ly + M.sin(dir) * len, nx = -M.sin(dir) * len * 0.3f, ny = M.cos(dir) * len * 0.3f;
            m.quad(lx, ly, (lx + ex) / 2 + nx, (ly + ey) / 2 + ny, ex, ey, (lx + ex) / 2 - nx, (ly + ey) / 2 - ny, c);
        }
    }

    /** 路面：粗根贴着地爬，须子顺着崖壁扎下去 */
    private void vines(Gfx g, Road.Patch p, Road.Slab s, float a, float b) {
        int bark = M.mix(rockS, 0xFF66422C, 0.62f), lit = M.mix(rockL, 0xFFC89A6A, 0.6f), leaf = leafS, bright = leafL;
        Mesh m = game.mesh.begin(g);
        float step = 30;
        for (int layer = 0; layer < 2; layer++) { // 两股拧着走
            float px = 0, py = 0, pw = 0;
            boolean had = false;
            for (float wx = a; wx <= b + step - 1; wx += step) {
                float u = Math.min(wx, b), q = (u - p.x0) * (layer == 0 ? 0.021f : 0.033f) + layer * 2.4f;
                float x = v.sx(u, 0), y = v.sy(s.at(u), 0) + 20 + (layer == 0 ? 15 : -15) * M.sin((u - p.x0) * 0.017f), w = 25 - layer * 10 + 7 * M.sin(q * 0.6f);
                if (had) {
                    m.line(px, py, x, y, pw, w, bark, bark);
                    m.line(px, py - pw * 0.28f, x, y - w * 0.28f, pw * 0.28f, w * 0.28f, lit, lit);
                }
                px = x;
                py = y;
                pw = w;
                had = true;
            }
        }
        float gap = 74;
        for (int i = (int) Math.floor((a - p.x0) / gap); p.x0 + i * gap < b; i++) {
            float wx = p.x0 + i * gap + 36 * h(p, i);
            if (wx < a || wx > b) continue;
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0);
            if (h(p, i + 3) < 0.7f) { // 须
                float len = 46 + 110 * h(p, i + 4), bendx = 34 * (h(p, i + 5) - 0.5f);
                m.bend(x, y + 16, x + bendx, y + len * 0.6f, x - bendx * 0.6f, y + len, 8, 1.2f, bark);
                m.bend(x + bendx * 0.5f, y + len * 0.45f, x + bendx * 1.6f, y + len * 0.6f, x + bendx * 1.9f, y + len * 0.85f, 3.6f, 1, bark);
            }
            if (h(p, i + 7) < 0.6f) for (int k = 0; k < 5; k++) { // 叶丛
                float an = -M.PI * (0.12f + 0.19f * k) + 0.1f * M.sin(time * 2.2f + i + k), len = 18 + 12 * h(p, i + 10 + k);
                float tx = x + M.cos(an) * len, ty = y + 6 + M.sin(an) * len;
                m.tri(x, y + 6, tx, ty, x + M.cos(an + 0.5f) * len * 0.55f, y + 6 + M.sin(an + 0.5f) * len * 0.55f, k % 2 == 0 ? bright : leaf);
                m.tri(x, y + 6, tx, ty, x + M.cos(an - 0.5f) * len * 0.55f, y + 6 + M.sin(an - 0.5f) * len * 0.55f, leaf);
            }
        }
        m.end();
    }

    // ---------------------------------------------------------------- 晶矿

    /** 一根晶柱：两面一亮一暗，尖上一点光 */
    private void shard(Mesh m, float x, float y, float len, float w, float lean, int lit, int dim) {
        float tx = x + lean * len, ty = y - len, nx = w / 2;
        m.quad(x - nx, y, x - nx * 0.9f + lean * len * 0.74f, y - len * 0.74f, tx, ty, x, y, dim, lit, lit, dim);
        m.quad(x, y, tx, ty, x + nx * 0.9f + lean * len * 0.74f, y - len * 0.74f, x + nx, y, dim, lit, dim, M.mix(dim, 0xFF000000, 0.4f));
        m.line(x, y - 2, tx, ty, 1.6f, M.alpha(0xFFFFFFFF, 0.55f * (lit >>> 24) / 255f));
    }

    private int gem(int i) {
        return i % 3 == 0 ? M.mix(spark, 0xFF62D8FF, 0.6f) : i % 3 == 1 ? M.mix(spark, 0xFFB070FF, 0.6f) : M.mix(spark, 0xFF70FFD0, 0.55f);
    }

    /** 路后头一簇簇高大的晶 */
    private void spires(Gfx g, Road.Patch p) {
        float gap = 300;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i * gap < p.x1 - p.x0 - 60; i++) {
            float wx = p.x0 + 80 + i * gap + 90 * h(p, i), x = v.sx(wx, 0);
            if (x < left - 300 || x > right + 300) continue;
            float ground = game.road.hill(wx);
            if (ground <= Road.NONE) continue;
            float base = v.sy(ground, 0) + 22;
            int c = far(gem(i + (int) (p.seed * 7)), 0.14f), lit = M.mix(c, 0xFFFFFFFF, 0.38f), dim = M.mix(c, 0xFF1A1030, 0.45f);
            m.haze(x, base - 90, 170, 180, M.alpha(c, 0.24f + 0.06f * M.sin(time * 1.6f + i)));
            for (int k = 0; k < 5; k++) {
                float off = (k - 2) * 30 + 14 * h(p, i * 5 + k), len = (110 + 210 * h(p, i * 7 + k)) * (1 - 0.18f * Math.abs(k - 2));
                shard(m, x + off, base, len, 30 + 22 * h(p, i + k), (k - 2) * 0.16f, lit, dim);
            }
        }
        m.end();
    }

    /** 路面：崖壁里嵌着晶，岩缝里透着光 */
    private void veins(Gfx g, Road.Patch p, Road.Slab s, float a, float b) {
        Mesh m = game.mesh.begin(g);
        float step = 34, px = 0, py = 0;
        boolean had = false;
        int groove = M.mix(rockS, 0xFF0C0818, 0.7f), ore = M.mix(gem((int) (p.seed * 5)), 0xFF4A38B0, 0.42f);
        for (float wx = a; wx <= b; wx += step) { // 一道裂开的矿脉
            int i = (int) Math.floor((wx - p.x0) / step);
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0) + 30 + 34 * h(p, i + 33);
            if (had) {
                m.line(px, py, x, y, 9, M.alpha(groove, 0.85f));
                m.line(px, py, x, y, 4, M.alpha(ore, 0.95f));
                if (h(p, i + 34) < 0.3f) m.line(x, y, x + 14, y + 20 + 18 * h(p, i + 35), 4, 1, M.alpha(ore, 0.9f), M.alpha(ore, 0));
            }
            px = x;
            py = y;
            had = true;
        }
        float gap = 190;
        for (int i = (int) Math.floor((a - p.x0) / gap); p.x0 + i * gap < b; i++) {
            float wx = p.x0 + i * gap + 90 * h(p, i);
            if (wx < a + 24 || wx > b - 24) continue;
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0), deep = 50 + 62 * h(p, i + 1);
            int c = gem(i), lit = M.mix(c, 0xFFFFFFFF, 0.45f), dim = M.mix(c, 0xFF140A28, 0.5f);
            m.haze(x, y + deep - 16, 74, 60, M.alpha(c, 0.42f + 0.12f * M.sin(time * 2 + i * 1.7f)));
            for (int k = 0; k < 4; k++) shard(m, x + (k - 1.5f) * 13, y + deep, 26 + 30 * h(p, i * 3 + k) + (k == 1 ? 18 : 0), 19, (k - 1.5f) * 0.45f, lit, dim);
            m.quad(x - 40, y + deep + 2, x - 14, y + deep - 9, x + 8, y + deep - 2, x - 6, y + deep + 11, groove);
            m.quad(x - 8, y + deep - 3, x + 22, y + deep - 10, x + 38, y + deep + 4, x + 4, y + deep + 13, groove);
            if (h(p, i + 9) < 0.5f) shard(m, x + 34, y + 6, 20 + 20 * h(p, i + 10), 12, 0.3f, lit, dim); // 冒出地面的小芽
        }
        m.end();
        g.lumen(true);
        m = game.mesh.begin(g);
        m.additive(true);
        for (int i = (int) Math.floor((a - p.x0) / 90); p.x0 + i * 90 < b; i++) { // 光在脉里一截截流过去
            float wx = p.x0 + i * 90;
            if (wx < a + 8 || wx > b - 8) continue;
            float glow = Math.max(0, M.sin(time * 3 - i * 0.8f));
            if (glow > 0.05f) m.haze(v.sx(wx, 0), v.sy(s.at(wx), 0) + 48, 34, 26, M.alpha(ore, 0.6f * glow));
        }
        m.end();
        g.lumen(false);
    }

    // ---------------------------------------------------------------- 花甸

    /** 路后头齐腰高的长草和花穗，流萤绕着飞 */
    private void reeds(Gfx g, Road.Patch p) {
        float gap = 58;
        int stalk = far(leafS, 0.2f), head = far(M.mix(spark, 0xFFFFF0C8, 0.5f), 0.12f), pink = far(M.mix(spark, 0xFFFF9AC0, 0.65f), 0.12f);
        Mesh m = game.mesh.begin(g);
        float from = Math.max(p.x0, v.camX + left - 100), to = Math.min(p.x1, v.camX + right + 100);
        for (int i = (int) Math.floor((from - p.x0) / gap); p.x0 + i * gap < to; i++) {
            float wx = p.x0 + i * gap + 30 * h(p, i), ground = game.road.hill(wx);
            if (ground <= Road.NONE || wx > p.x1) continue;
            float x = v.sx(wx, 0), base = v.sy(ground, 0) + 14, tall = (64 + 118 * h(p, i + 1)) * M.smooth(0, 200, wx - p.x0) * M.smooth(0, 200, p.x1 - wx);
            if (tall < 20) continue;
            float sway = 16 * M.sin(time * 1.6f + wx * 0.008f) + 7 * (h(p, i + 2) - 0.5f) * 3;
            for (int k = -1; k <= 1; k++) m.bend(x + k * 9, base, x + k * 16, base - tall * 0.6f, x + k * 30 + sway, base - tall * (k == 0 ? 1 : 0.7f), 7, 1, stalk);
            if (h(p, i + 3) < 0.55f) {
                float hx = x + sway, hy = base - tall;
                int c = h(p, i + 4) < 0.5f ? head : pink;
                for (int k = 0; k < 6; k++) {
                    float an = k * M.TAU / 6 + time * 0.3f + i;
                    m.disc(hx + 9 * M.cos(an), hy + 9 * M.sin(an), 6.4f, c);
                }
                m.disc(hx, hy, 5, 0xFFFFD050);
            }
        }
        m.end();
        g.lumen(true);
        m = game.mesh.begin(g);
        m.additive(true);
        for (int i = (int) Math.floor((from - p.x0) / 190); p.x0 + i * 190 < to; i++) {
            float wx = p.x0 + i * 190 + 100 * h(p, i + 8), ground = game.road.hill(wx);
            if (ground <= Road.NONE || wx > p.x1) continue;
            float x = v.sx(wx + 40 * M.sin(time * 0.7f + i), 0), y = v.sy(ground + 130 + 90 * h(p, i) + 34 * M.sin(time * 1.3f + i * 2), 0), blink = 0.5f + 0.5f * M.sin(time * 4 + i * 3);
            m.haze(x, y, 24, 24, M.alpha(0xFFE8FF80, 0.5f * blink));
            m.disc(x, y, 3.6f, M.alpha(0xFFFFFFE0, 0.6f + 0.4f * blink));
        }
        m.end();
        g.lumen(false);
    }

    /** 路面：密密的草尖和小花 */
    private void blooms(Gfx g, Road.Patch p, Road.Slab s, float a, float b) {
        int leaf = leafS, bright = leafL;
        int[] petals = {M.mix(spark, 0xFFFF7AA8, 0.7f), 0xFFFFF6E8, M.mix(spark, 0xFFFFC840, 0.7f), M.mix(spark, 0xFFB090FF, 0.65f)};
        Mesh m = game.mesh.begin(g);
        float gap = 15;
        for (int i = (int) Math.floor((a - p.x0) / gap); p.x0 + i * gap < b; i++) {
            float wx = p.x0 + i * gap;
            if (wx < a || wx > b) continue;
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0) + 7, tall = 16 + 24 * h(p, i), sway = 5 * M.sin(time * 2.4f + wx * 0.02f) + 9 * (h(p, i + 1) - 0.5f);
            m.tri(x - 5, y + 4, x + sway, y - tall, x + 5, y + 4, i % 2 == 0 ? bright : leaf);
            if (h(p, i + 2) < 0.30f) {
                float fy = y - tall - 3, fx = x + sway;
                int c = petals[(int) (h(p, i + 3) * 3.999f)];
                for (int k = 0; k < 5; k++) m.disc(fx + 5.4f * M.cos(k * M.TAU / 5 + i), fy + 5.4f * M.sin(k * M.TAU / 5 + i), 4.2f, c);
                m.disc(fx, fy, 3, 0xFFFFB830);
            }
        }
        for (int i = (int) Math.floor((a - p.x0) / 36); p.x0 + i * 36 < b; i++) { // 崖壁上垂下来的
            float wx = p.x0 + i * 36 + 18 * h(p, i + 30);
            if (wx < a || wx > b || h(p, i + 31) < 0.35f) continue;
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0) + 8, len = 22 + 56 * h(p, i + 32);
            m.bend(x, y, x + 7, y + len * 0.5f, x + 3 * M.sin(time + i), y + len, 6, 1, leaf);
            if (h(p, i + 33) < 0.35f) m.disc(x + 3 * M.sin(time + i), y + len, 4.6f, petals[(i & 3)]);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 飞檐

    /** 路后头：飞檐的小楼，檐下拉着一串串灯 */
    private void pavilions(Gfx g, Road.Patch p) {
        float gap = 620;
        int wall = far(M.mix(rockS, 0xFF5A2A38, 0.6f), 0.36f), tile = far(M.mix(rockS, 0xFF27405A, 0.62f), 0.30f), edge = far(M.mix(rockL, 0xFF9CC8D8, 0.55f), 0.30f), gold = far(0xFFFFC860, 0.22f);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i * gap < p.x1 - p.x0 - 200; i++) {
            float wx = p.x0 + 140 + i * gap + 120 * h(p, i), x = v.sx(wx, 0);
            if (x < left - 500 || x > right + 300) continue;
            float ground = game.road.hill(wx);
            if (ground <= Road.NONE) continue;
            float base = v.sy(ground, 0) + 20, y = base, w = 190 + 50 * h(p, i + 1);
            int floors = 2 + (h(p, i + 2) < 0.45f ? 1 : 0);
            for (int f = 0; f < floors; f++) {
                float fh = 96 - f * 8, fw = w * (1 - f * 0.18f);
                m.rect(x - fw * 0.34f, y - fh, x + fw * 0.34f, y, wall, wall);
                for (int k = -1; k <= 1; k++) { // 亮着的格窗
                    float cx = x + k * fw * 0.2f, lit = 0.65f + 0.35f * M.sin(time * 0.9f + i * 3 + f * 2 + k);
                    m.rect(cx - 13, y - fh * 0.74f, cx + 13, y - fh * 0.22f, M.alpha(gold, 0.55f + 0.4f * lit), M.alpha(0xFFE07830, 0.5f + 0.3f * lit));
                    m.line(cx, y - fh * 0.74f, cx, y - fh * 0.22f, 2.4f, wall);
                    m.line(cx - 13, y - fh * 0.48f, cx + 13, y - fh * 0.48f, 2.4f, wall);
                }
                float ry = y - fh;
                for (int side = -1; side <= 1; side += 2) { // 翘起来的檐角
                    m.quad(x, ry - 34, x + side * fw * 0.36f, ry - 28, x + side * fw * 0.54f, ry + 6, x, ry + 4, tile);
                    m.tri(x + side * fw * 0.54f, ry + 6, x + side * fw * 0.66f, ry - 22, x + side * fw * 0.36f, ry - 8, tile);
                    m.bend(x, ry + 4, x + side * fw * 0.42f, ry + 12, x + side * fw * 0.66f, ry - 22, 7, 3, edge);
                    m.disc(x + side * fw * 0.66f, ry - 22, 5, gold);
                }
                y = ry - 30;
            }
            m.line(x, y, x, y - 30, 5, edge);
            m.disc(x, y - 34, 9, gold);
            float x2 = x + gap * 0.82f, ly = base - 150; // 拉到下一座的灯串
            float cxm = (x + x2) / 2, cym = ly + 90;
            m.bend(x + w * 0.4f, ly, cxm, cym, x2 - w * 0.4f, ly, 2.6f, 2.6f, wall);
            for (int k = 1; k < 7; k++) {
                float t = k / 7f, lx = (1 - t) * (1 - t) * (x + w * 0.4f) + 2 * t * (1 - t) * cxm + t * t * (x2 - w * 0.4f), yy = (1 - t) * (1 - t) * ly + 2 * t * (1 - t) * cym + t * t * ly + 14;
                float sway = 3 * M.sin(time * 2 + k + i);
                m.haze(lx + sway, yy, 26, 26, M.alpha(0xFFFF9040, 0.34f));
                m.oval(lx + sway, yy, 9, 12, 0xFFFFB060, 0xFFE04830);
            }
        }
        m.end();
    }

    /** 路面：一垄垄筒瓦，檐下是斗拱和朱漆柱 */
    private void roof(Gfx g, Road.Patch p, Road.Slab s, float a, float b) {
        int tile = M.mix(rockS, 0xFF2E4A66, 0.66f), lit = M.mix(rockL, 0xFF8EC0D4, 0.6f), dark = M.mix(rockS, 0xFF0E1626, 0.6f),
                red = M.mix(rockL, 0xFFB03A34, 0.75f), deep = M.mix(rockS, 0xFF501A20, 0.7f), gold = 0xFFF0C468;
        Mesh m = game.mesh.begin(g);
        float step = 40;
        for (float wx = a; wx < b - 1; wx += step) { // 檐下的暗、阑额
            float u1 = Math.min(b, wx + step), y0 = v.sy(s.at(wx), 0), y1 = v.sy(s.at(u1), 0), x0 = v.sx(wx, 0), x1 = v.sx(u1, 0);
            m.quad(x0, y0 + 34, x1, y1 + 34, x1, y1 + 140, x0, y0 + 140, M.alpha(dark, 0.95f), M.alpha(dark, 0.95f), M.alpha(dark, 0), M.alpha(dark, 0));
            m.quad(x0, y0 + 52, x1, y1 + 52, x1, y1 + 66, x0, y0 + 66, red, red, deep, deep);
            m.line(x0, y0 + 53, x1, y1 + 53, 2.4f, gold);
        }
        float bay = 176;
        for (int i = (int) Math.floor((a - p.x0) / bay); p.x0 + i * bay < b; i++) { // 柱和斗拱，两柱之间一扇窗
            float wx = p.x0 + i * bay + 30;
            if (wx > a + 16 && wx < b - 16) {
                float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0);
                m.line(x, y + 62, x, y + 190, 22, 18, red, M.alpha(deep, 0.1f));
                for (int k = 0; k < 2; k++) m.rect(x - 24 + k * 7, y + 34 + k * 10, x + 24 - k * 7, y + 43 + k * 10, k == 0 ? red : deep);
            }
            float mid = wx + bay / 2;
            if (mid > a + 40 && mid < b - 40) {
                float x = v.sx(mid, 0), y = v.sy(s.at(mid), 0) + 76, lit2 = 0.7f + 0.3f * M.sin(time * 0.8f + i * 2.1f);
                m.rect(x - 34, y, x + 34, y + 54, M.alpha(0xFFFFC060, 0.75f * lit2), M.alpha(0xFFE06828, 0.5f * lit2));
                for (int k = -2; k <= 2; k++) m.line(x + k * 14, y, x + k * 14, y + 54, 2.6f, deep);
                m.line(x - 34, y + 27, x + 34, y + 27, 2.6f, deep);
            }
        }
        float tw = 24;
        for (int i = (int) Math.floor((a - p.x0) / tw); p.x0 + i * tw < b; i++) { // 筒瓦
            float wx = p.x0 + i * tw + tw / 2;
            if (wx < a + 8 || wx > b - 8) continue;
            float x = v.sx(wx, 0), y = v.sy(s.at(wx), 0), slope = s.slope(wx) * 12;
            m.quad(x - 12, y - 4 + slope, x + 12, y - 4 - slope, x + 12, y + 34 - slope, x - 12, y + 34 + slope, dark);
            m.quad(x - 7, y - 4 + slope * 0.6f, x + 7, y - 4 - slope * 0.6f, x + 8.5f, y + 32 - slope * 0.6f, x - 8.5f, y + 32 + slope * 0.6f, tile, tile, tile, tile);
            m.line(x - 3.4f, y, x - 4, y + 30, 3.4f, M.alpha(lit, 0.85f));
            m.disc(x, y + 34, 8.6f, tile);
            m.disc(x, y + 34, 4.4f, lit);
        }
        for (float wx = a; wx < b - 1; wx += step) { // 正脊：脚踩的就是它
            float u1 = Math.min(b, wx + step), y0 = v.sy(s.at(wx), 0), y1 = v.sy(s.at(u1), 0), x0 = v.sx(wx, 0), x1 = v.sx(u1, 0);
            m.quad(x0, y0 - 9, x1, y1 - 9, x1, y1 + 6, x0, y0 + 6, lit, lit, dark, dark);
            m.line(x0, y0 - 9, x1, y1 - 9, 3, M.alpha(0xFFE8F8FF, 0.8f));
        }
        for (int i = 0; i < 2; i++) { // 两头翘起的鸱尾
            float wx = i == 0 ? p.x0 + 20 : p.x1 - 20;
            if (wx < a - 30 || wx > b + 30) continue;
            float x = v.sx(M.clamp(wx, a, b), 0), y = v.sy(s.at(M.clamp(wx, a, b)), 0), d = i == 0 ? -1 : 1;
            m.bend(x - d * 30, y - 4, x + d * 26, y - 8, x + d * 26, y - 62, 18, 4, tile);
            m.bend(x + d * 26, y - 62, x + d * 24, y - 84, x + d * 6, y - 80, 7, 2, lit);
            m.disc(x + d * 14, y - 30, 4, gold);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 幽洞

    /** 洞里：后壁越往里越黑，中间一层石柱慢半拍地移，跟前是石笋、晶簇和发光的蘑菇 */
    private void cavern(Gfx g, Road.Patch p) {
        float from = Math.max(p.x0, v.camX + left - 100), to = Math.min(p.x1, v.camX + right + 100);
        if (to <= from) return;
        int dark = M.mix(rockS, 0xFF0A0716, 0.80f), mid = M.mix(rockS, 0xFF28244E, 0.66f), teal = M.mix(spark, 0xFF48B8D0, 0.75f);
        Mesh m = game.mesh.begin(g);
        float step = 90;
        for (float wx = from; wx < to; wx += step) {
            float u1 = Math.min(to, wx + step), x0 = v.sx(wx, 0), x1 = v.sx(u1, 0);
            float a0 = mouth(p, wx), a1 = mouth(p, u1);
            float g0 = game.road.hill(wx), g1 = game.road.hill(u1);
            float y0 = Math.max(g0 <= Road.NONE ? 900 : v.sy(g0, 0) + 60, 780), y1 = Math.max(g1 <= Road.NONE ? 900 : v.sy(g1, 0) + 60, 780);
            m.quad(x0, -700, x1, -700, x1, 340, x0, 340, M.alpha(dark, 0.96f * a0), M.alpha(dark, 0.96f * a1), M.alpha(mid, 0.90f * a1), M.alpha(mid, 0.90f * a0));
            m.quad(x0, 340, x1, 340, x1, y1, x0, y0, M.alpha(mid, 0.90f * a0), M.alpha(mid, 0.90f * a1), M.alpha(dark, 0.94f * a1), M.alpha(dark, 0.94f * a0));
        }
        // 深处透出来的一片冷光，好把前头的剪影衬出来
        for (int i = (int) Math.floor((from - p.x0) / 520); p.x0 + i * 520 < to; i++) {
            float wx = p.x0 + i * 520 + 260, a = mouth(p, wx);
            if (a < 0.05f) continue;
            m.haze(v.sx(wx, 0), 500 + 60 * h(p, i), 420, 290, M.alpha(teal, 0.20f * a));
        }
        // 中层石柱：顶天立地，两头粗中间细，走得比跟前慢
        int pillar = M.mix(mid, 0xFF5A4C8A, 0.34f), side = M.mix(pillar, 0xFF0C0818, 0.45f);
        float gap = 410;
        for (int i = (int) Math.floor((from - p.x0 - 700) / gap); p.x0 + i * gap < to + 700; i++) {
            float wx = p.x0 + i * gap + 190 * h(p, i + 60), x = v.sx(wx, 0) - (wx - v.camX - 800) * 0.28f, a = mouth(p, wx);
            if (a < 0.92f || x < left - 300 || x > right + 300) continue;
            a = 1;
            float w = 34 + 50 * h(p, i + 61), lean = 90 * (h(p, i + 62) - 0.5f), px = 0, pl = 0, pr = 0;
            for (int j = 0; j <= 11; j++) {
                float t = j / 11f, y = M.lerp(-140, 880, t), waist = 0.55f + 1.5f * (2 * t - 1.05f) * (2 * t - 1.05f);
                float cx = x + lean * (t - 0.5f) + 14 * (h(p, i * 13 + j) - 0.5f), wl = w * waist * (0.8f + 0.5f * h(p, i * 17 + j)), wr = w * waist * (0.8f + 0.5f * h(p, i * 19 + j));
                if (j > 0) {
                    float py = M.lerp(-140, 880, (j - 1) / 11f);
                    m.quad(px - pl, py, px, py, cx, y, cx - wl, y, M.alpha(pillar, a));
                    m.quad(px, py, px + pr, py, cx + wr, y, cx, y, M.alpha(side, a));
                    m.line(px - pl, py, cx - wl, y, 3, M.alpha(0xFF8C7CC0, 0.35f * a));
                    if (j % 2 == 0) m.line(cx - wl * 0.8f, y, cx + wr * 0.5f, y + 9, 3, M.alpha(side, a * 0.9f)); // 一层层的岩纹
                }
                px = cx;
                pl = wl;
                pr = wr;
            }
            for (int k = 0; k < 2; k++) { // 柱身上斜着长出几簇晶
                if (h(p, i * 7 + k + 70) > 0.6f) continue;
                float t = 0.25f + 0.22f * k + 0.16f * h(p, i + k + 72), y = M.lerp(-140, 880, t), side2 = h(p, i + k + 74) < 0.5f ? -1 : 1;
                float edgeAt = x + lean * (t - 0.5f) + side2 * w * (0.55f + 1.5f * (2 * t - 1.05f) * (2 * t - 1.05f)) * 0.9f;
                int c = gem(i + k);
                m.haze(edgeAt + side2 * 20, y - 14, 90, 80, M.alpha(c, a * (0.30f + 0.10f * M.sin(time * 1.4f + i + k))));
                int lit = M.alpha(M.mix(c, 0xFFFFFFFF, 0.3f), a * 0.9f), dim = M.alpha(M.mix(c, 0xFF141030, 0.5f), a * 0.9f);
                for (int q = 0; q < 4; q++) shard(m, edgeAt - side2 * 8, y + 10 * q - 12, 44 + 40 * h(p, i + k * 5 + q) - 5 * q, 22, side2 * (0.28f + 0.3f * q), lit, dim);
                m.quad(edgeAt - side2 * 30, y - 14, edgeAt + side2 * 14, y + 2, edgeAt + side2 * 6, y + 30, edgeAt - side2 * 32, y + 40, M.alpha(side, a));
            }
        }
        // 洞口：进出各立一道顶天立地的岩壁
        for (int side2 = 0; side2 < 2; side2++) {
            float wx = side2 == 0 ? p.x0 + 300 : p.x1 - 300, x = v.sx(wx, 0);
            if (x < left - 300 || x > right + 300) continue;
            float px = 0, pl = 0, pr = 0;
            for (int j = 0; j <= 13; j++) {
                float t = j / 13f, y = M.lerp(-260, 900, t), waist = 0.6f + 2.2f * (t - 0.56f) * (t - 0.56f) * 2.4f;
                float cx = x + 30 * (h(p, side2 * 41 + j + 80) - 0.5f), wl = 70 * waist * (0.75f + 0.6f * h(p, side2 * 43 + j + 90)), wr = 70 * waist * (0.75f + 0.6f * h(p, side2 * 47 + j + 95));
                if (j > 0) {
                    float py = M.lerp(-260, 900, (j - 1) / 13f);
                    m.quad(px - pl, py, px, py, cx, y, cx - wl, y, side2 == 0 ? pillar : side);
                    m.quad(px, py, px + pr, py, cx + wr, y, cx, y, side2 == 0 ? side : pillar);
                    m.line(px - pl, py, cx - wl, y, 4, M.alpha(0xFFB0A0E0, 0.45f));
                    m.line(px + pr, py, cx + wr, y, 4, M.alpha(0xFFB0A0E0, 0.3f));
                    if (j % 2 == 0) m.line(cx - wl * 0.85f, y, cx + wr * 0.6f, y + 12, 4, M.alpha(dark, 0.7f));
                }
                px = cx;
                pl = wl;
                pr = wr;
            }
        }
        // 跟前的一组组景物
        gap = 250;
        int rock = M.mix(mid, 0xFF554276, 0.6f), rockD = M.mix(rock, 0xFF0C0818, 0.5f), rockL1 = M.mix(rock, 0xFFA890D0, 0.35f);
        for (int i = (int) Math.floor((from - p.x0) / gap); p.x0 + i * gap < to; i++) {
            float wx = p.x0 + i * gap + 130 * h(p, i + 4), a = mouth(p, wx);
            if (a < 0.3f) continue;
            float ground = game.road.hill(wx), x = v.sx(wx, 0), base = ground <= Road.NONE ? 900 : v.sy(ground, 0) + 14;
            // 石笋：一节节收上去，左亮右暗
            float w = 38 + 40 * h(p, i + 5), t = 80 + 180 * h(p, i + 6);
            dripstone(m, x, base + 14, w, -t, a, rockL1, rock, rockD, i * 7);
            dripstone(m, x + w * 1.05f, base + 16, w * 0.62f, -t * 0.52f, a, rockL1, rock, rockD, i * 7 + 3);
            // 几朵发光的蘑菇
            if (ground > Road.NONE && h(p, i + 9) < 0.7f) for (int k = 0; k < 3; k++) {
                float mx = x - 70 + k * 26 + 10 * h(p, i + k + 11), tall = 16 + 30 * h(p, i + k + 14), rr = 9 + 11 * h(p, i + k + 17);
                int cc = gem(i + 1);
                m.haze(mx, base - tall, rr * 3.2f, rr * 2.6f, M.alpha(cc, 0.36f * a));
                m.line(mx, base + 6, mx + 3, base - tall, 5, 3, M.alpha(rockL1, a), M.alpha(rockL1, a));
                m.quad(mx + 3 - rr, base - tall + 2, mx + 3 - rr * 0.6f, base - tall - rr * 0.7f, mx + 3 + rr * 0.6f, base - tall - rr * 0.7f, mx + 3 + rr, base - tall + 2,
                        M.alpha(cc, a), M.alpha(M.mix(cc, 0xFFFFFFFF, 0.5f), a), M.alpha(M.mix(cc, 0xFFFFFFFF, 0.5f), a), M.alpha(cc, a));
            }
        }
        // 主角身上笼着一点光，别淹在黑里
        float ha = mouth(p, game.hero.x);
        if (ha > 0.05f) m.haze(v.sx(game.hero.x, 0), v.sy(game.hero.y + 60, 0), 230, 190, M.alpha(0xFFB8A8FF, 0.30f * ha));
        m.end();
    }

    /** 石笋或钟乳：从 base 往上（len 为负）或往下长，一节节收细 */
    private void dripstone(Mesh m, float x, float base, float w, float len, float a, int lit, int mid, int dark, int seed) {
        int n = 6;
        float px = x, py = base, pw = w;
        for (int j = 1; j <= n; j++) {
            float t = j / (float) n, nw = w * (float) Math.pow(1 - t, 0.75) * (0.82f + 0.36f * M.hash(seed * 31 + j)) + 2.5f;
            float nx = x + w * 0.24f * (M.hash(seed * 41 + j) - 0.5f) * (1 + t), ny = base + len * t;
            m.quad(px - pw, py, px - pw * 0.1f, py, nx - nw * 0.1f, ny, nx - nw, ny, M.alpha(mid, a), M.alpha(lit, a), M.alpha(lit, a), M.alpha(mid, a));
            m.quad(px - pw * 0.1f, py, px + pw, py, nx + nw, ny, nx - nw * 0.1f, ny, M.alpha(mid, a), M.alpha(dark, a), M.alpha(dark, a), M.alpha(mid, a));
            px = nx;
            py = ny;
            pw = nw;
        }
        m.disc(px, py, 3.4f, M.alpha(mid, a));
    }

    /** 洞口两头渐渐暗下去、亮起来 */
    private static float mouth(Road.Patch p, float x) {
        return M.smooth(0, 420, x - p.x0) * M.smooth(0, 420, p.x1 - x);
    }

    /** 洞顶某一处垂到多低（屏幕坐标） */
    private static float hang(Road.Patch p, float wx, float base, float deep, float scale) {
        float a = M.smooth(0, 340, wx - p.x0 - 120) * M.smooth(0, 340, p.x1 - 120 - wx);
        return -220 + (base + 220 + deep * M.noise(wx / scale + p.seed * 50) + 26 * M.noise(wx / 37 + p.seed * 9)) * a;
    }

    /** 洞顶：两层起伏的岩盖，倒挂的钟乳石，偶尔滴一滴水 */
    private void ceiling(Gfx g, Road.Patch p) {
        colours();
        float from = Math.max(p.x0 + 120, v.camX + left - 120), to = Math.min(p.x1 - 120, v.camX + right + 120);
        if (to <= from) return;
        int back = M.mix(rockS, 0xFF3A2E62, 0.64f), rock = M.mix(rockS, 0xFF0C0818, 0.80f), rim = M.mix(rockL, 0xFF8C78C8, 0.6f), tip = M.mix(rock, rim, 0.35f);
        Mesh m = game.mesh.begin(g);
        float step = 44;
        float start = p.x0 + 120 + (float) Math.floor((from - p.x0 - 120) / step) * step;
        for (int layer = 0; layer < 2; layer++) {
            float base = layer == 0 ? 20 : -40, deep = layer == 0 ? 150 : 110, scale = layer == 0 ? 190 : 260;
            int c = layer == 0 ? back : rock;
            if (layer == 1) { // 钟乳石垫在前层岩盖底下，根就藏住了
                for (int i = (int) Math.floor((from - p.x0) / 92); p.x0 + i * 92 < to; i++) {
                    float wx = p.x0 + i * 92 + 40 * h(p, i + 2);
                    if (h(p, i + 3) > 0.62f || wx < p.x0 + 200 || wx > p.x1 - 200) continue;
                    float x = v.sx(wx, 0), top = hang(p, wx, -40, 110, 260) - 26, a = M.smooth(0, 300, wx - p.x0 - 200) * M.smooth(0, 300, p.x1 - 200 - wx);
                    float len = (46 + 120 * h(p, i + 4)) * a + 20, w = 14 + 20 * h(p, i + 5);
                    dripstone(m, x, top, w, len, 1, tip, rock, rock, i * 5 + 1);
                    float drip = (time * 0.7f + h(p, i + 6) * 5) % 2.4f;
                    if (h(p, i + 7) < 0.3f) m.oval(x, top + len + 5 + 380 * drip * drip, 2.6f, 6, M.alpha(0xFFCFEFFF, 0.85f * (1 - drip / 2.4f)), 0xFF8CC8FF);
                }
            }
            for (float wx = start; wx < to; wx += step) {
                float x0 = v.sx(wx, 0), x1 = v.sx(wx + step, 0), low0 = hang(p, wx, base, deep, scale), low1 = hang(p, wx + step, base, deep, scale);
                m.quad(x0, -700, x1 + 1, -700, x1 + 1, low1, x0, low0, c);
                m.line(x0, low0, x1, low1, layer == 0 ? 4 : 5, M.alpha(rim, layer == 0 ? 0.28f : 0.55f));
                if (layer == 1 && M.hash(Math.round(wx / step)) < 0.5f) m.line(x0 + 8, low0 - 46, x1 - 4, low1 - 30, 3, M.alpha(rim, 0.14f)); // 岩纹
            }
        }
        m.end();
    }
}
