package io.github.capsopasme.decay.game;

/** 路上的机关：吊索和配重、摆渡的缆车、转轮、秋千架、索桥、荡环、石甬道。台子本身还是浮岛那张画，这儿画它是靠什么动的 */
final class Works {
    private final Skim game;
    private int iron, lite, wood, pale, lip, spark, stone, stoneHi, ink;

    Works(Skim game) {
        this.game = game;
    }

    private void colours() {
        spark = game.scape.look.rgb(Biome.SPARK);
        int dark = game.scape.look.rgb(Biome.ROCK_S), light = game.scape.look.rgb(Biome.ROCK_L);
        ink = M.mix(game.scape.look.rgb(Biome.NEAR), 0xFF000000, 0.25f);
        iron = M.mix(dark, 0xFF120E18, 0.45f);
        lite = M.mix(light, 0xFFFFE6B8, 0.45f);
        wood = M.mix(dark, 0xFF6A4228, 0.62f);
        pale = M.mix(light, 0xFFC89A68, 0.55f);
        stone = M.mix(dark, 0xFF2A2634, 0.30f);
        stoneHi = M.mix(dark, light, 0.42f);
        lip = M.mix(spark, 0xFFFFFFFF, 0.6f);
    }

    /** 垫在路后头的：机关的架子、绳索、甬道里的暗 */
    void back(Gfx g, View v, float left, float right) {
        colours();
        Road road = game.road;
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            float reach = s.amp + s.half + 200;
            if (s.move == Road.STILL && s.kind != Road.BRIDGE) continue;
            if (v.sx(s.x1, 0) < left - reach || v.sx(s.x0, 0) > right + reach) continue;
            if (s.kind == Road.BRIDGE) farRail(g, v, s, left, right);
            else if (s.move == Road.LIFT) lift(g, v, s);
            else if (s.move == Road.FERRY) ferry(g, v, s);
            else if (s.move == Road.SWAY) sway(g, v, s);
            else if (s.seed == 0 || s.seed == 0.5f) wheel(g, v, s);
        }
        for (Road.Loop q : road.loops) {
            float x = v.sx(q.x, 0);
            if (q.live && x > left - 500 && x < right + 500) loop(g, v, q);
        }
        for (Road.Roof q : road.roofs) if (q.live && v.sx(q.x1, 0) > left - 100 && v.sx(q.x0, 0) < right + 100) hollow(g, v, q, left, right);
    }

    /** 画在路之上的：索桥的桥面、甬道顶上那块石头 */
    void front(Gfx g, View v, float left, float right) {
        Road road = game.road;
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            if (s.kind == Road.BRIDGE && v.sx(s.x1, 0) > left - 100 && v.sx(s.x0, 0) < right + 100) bridge(g, v, s, left, right);
        }
        for (Road.Roof q : road.roofs) if (q.live && v.sx(q.x1, 0) > left - 100 && v.sx(q.x0, 0) < right + 100) rock(g, v, q, left, right);
    }

    // ---------------------------------------------------------------- 零件

    /** 一根链子：一节扣一节 */
    private void chain(Mesh m, float x0, float y0, float x1, float y1, float w) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        int n = Math.max(1, (int) (len / (w * 2.6f)));
        m.line(x0, y0, x1, y1, w * 0.45f, ink);
        for (int i = 0; i < n; i++) {
            float a = (i + 0.08f) / n, b = (i + 0.72f) / n;
            float ax = x0 + dx * a, ay = y0 + dy * a, bx = x0 + dx * b, by = y0 + dy * b;
            m.line(ax, ay, bx, by, w + 2.4f, ink);
            m.line(ax, ay, bx, by, w - 0.6f, iron);
            m.line(ax - 0.8f, ay, bx - 0.8f, by, w * 0.30f, M.alpha(lite, 0.85f));
        }
    }

    /** 一根横梁 */
    private void beam(Mesh m, float x0, float x1, float y, float h) {
        m.rect(x0 - 3, y - h / 2 - 3, x1 + 3, y + h / 2 + 3, ink);
        m.rect(x0, y - h / 2, x1, y + h / 2, pale, wood);
        m.rect(x0, y - h / 2, x1, y - h / 2 + 3, M.alpha(lite, 0.75f));
        for (int k = 0; k < 2; k++) { // 两头的铁箍
            float x = k == 0 ? x0 + 16 : x1 - 28;
            m.rect(x, y - h / 2 - 2, x + 12, y + h / 2 + 2, iron);
            m.rect(x + 2, y - h / 2 - 2, x + 5, y + h / 2 + 2, M.alpha(lite, 0.5f));
        }
    }

    private void pulley(Mesh m, float x, float y, float r, float turn) {
        m.disc(x, y, r + 3, ink);
        m.disc(x, y, r, iron);
        m.arc(x, y, r - 4, 3, 0, M.TAU, false, M.alpha(lite, 0.85f));
        for (int k = 0; k < 3; k++) {
            float a = turn + k * M.PI / 3;
            m.line(x - M.cos(a) * (r - 6), y - M.sin(a) * (r - 6), x + M.cos(a) * (r - 6), y + M.sin(a) * (r - 6), 3.4f, lite);
        }
        m.disc(x, y, 4.5f, ink);
    }

    // ---------------------------------------------------------------- 升降台：滑轮、链子、对面吊着一块配重

    private void lift(Gfx g, View v, Road.Slab s) {
        float cx = v.sx(s.bx, 0), y = v.sy(s.y[0], 0), top = v.sy(s.by + s.amp + 330, 0), turn = (s.y[0] - s.by) / 22;
        float side = cx + s.half + 40, weight = v.sy(s.by + 120 - (s.y[0] - s.by), 0);
        g.glow(cx, y + 30, s.half * 1.25f, M.alpha(spark, 0.16f), true);
        Mesh m = game.mesh.begin(g);
        float yoke = y - 120;
        chain(m, cx, top + 16, cx, yoke, 6);
        chain(m, cx, yoke, cx - s.half * 0.72f, y + 4, 5);
        chain(m, cx, yoke, cx + s.half * 0.72f, y + 4, 5);
        m.disc(cx, yoke, 8, iron);
        m.disc(cx, yoke, 3.5f, lite);
        chain(m, side, top + 16, side, weight - 40, 5);
        m.quad(side - 22, weight - 40, side + 22, weight - 40, side + 30, weight + 44, side - 30, weight + 44, ink);
        m.quad(side - 18, weight - 36, side + 18, weight - 36, side + 25, weight + 40, side - 25, weight + 40, stoneHi, stone, stone, stoneHi);
        m.rect(side - 23, weight - 14, side + 23, weight - 7, iron);
        m.rect(side - 26, weight + 20, side + 26, weight + 27, iron);
        beam(m, cx - 46, side + 40, top, 20);
        pulley(m, cx, top + 16, 20, turn);
        pulley(m, side, top + 16, 16, -turn);
        float dir = s.dy > 0.05f ? 1 : s.dy < -0.05f ? -1 : 0;
        if (dir != 0) for (int k = 0; k < 3; k++) { // 往哪儿走，链子边上亮几个箭头
            float u = (game.worldTime * 1.6f + k / 3f) % 1, ay = dir > 0 ? y - 140 - 130 * u : y - 270 + 130 * u;
            int c = M.alpha(lip, 0.75f * M.sin(M.PI * u));
            m.line(cx - 20, ay + 9 * dir, cx, ay - 4 * dir, 4, c);
            m.line(cx, ay - 4 * dir, cx + 20, ay + 9 * dir, 4, c);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 渡台：一根缆，两只轮子吊着走

    private void ferry(Gfx g, View v, Road.Slab s) {
        float mid = (s.x0 + s.x1) / 2, cx = v.sx(mid, 0), y = v.sy(s.y[0], 0), cable = v.sy(s.by + 300, 0);
        float l = v.sx(s.bx - s.amp - s.half * 0.5f, 0), r = v.sx(s.bx + s.amp + s.half * 0.5f, 0), turn = mid / 16;
        g.glow(cx, y + 30, s.half * 1.25f, M.alpha(spark, 0.16f), true);
        Mesh m = game.mesh.begin(g);
        m.line(l, cable, r, cable, 7, ink);
        m.line(l, cable - 1, r, cable - 1, 3, M.alpha(lite, 0.9f));
        for (int k = 0; k < 2; k++) { // 缆两头的桩头
            float x = k == 0 ? l : r;
            m.quad(x - 13, cable - 16, x + 13, cable - 16, x + 8, cable + 16, x - 8, cable + 16, iron);
            m.disc(x, cable - 16, 10, iron);
            m.disc(x, cable - 16, 4, lite);
        }
        chain(m, cx - 22, cable + 14, cx - s.half * 0.78f, y + 4, 5);
        chain(m, cx + 22, cable + 14, cx + s.half * 0.78f, y + 4, 5);
        m.quad(cx - 40, cable + 8, cx + 40, cable + 8, cx + 26, cable + 24, cx - 26, cable + 24, iron);
        pulley(m, cx - 22, cable - 4, 13, turn);
        pulley(m, cx + 22, cable - 4, 13, turn);
        m.end();
    }

    // ---------------------------------------------------------------- 秋千台：高处一根梁，两条链子

    private void sway(Gfx g, View v, Road.Slab s) {
        float mid = (s.x0 + s.x1) / 2, cx = v.sx(mid, 0), y = v.sy(s.y[0], 0), px = v.sx(s.bx, 0), top = v.sy(s.by + s.arm, 0), wide = s.half * 0.80f;
        g.glow(cx, y + 30, s.half * 1.25f, M.alpha(spark, 0.16f), true);
        Mesh m = game.mesh.begin(g);
        for (int k = 0; k < 2; k++) {
            float side = k == 0 ? -1 : 1;
            chain(m, px + side * wide, top + 8, cx + side * wide, y + 4, 6.5f);
        }
        beam(m, px - s.half - 34, px + s.half + 34, top, 24);
        for (int k = 0; k < 2; k++) {
            float x = px + (k == 0 ? -wide : wide);
            m.disc(x, top + 8, 10, ink);
            m.arc(x, top + 8, 7, 3, 0, M.TAU, false, lite);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 转轮：一座塔顶着一只齿轮圈

    private void wheel(Gfx g, View v, Road.Slab s) {
        float cx = v.sx(s.bx, 0), cy = v.sy(s.by, 0), rad = s.amp, a = s.phase + s.rate * s.clock;
        g.glow(cx, cy, rad * 1.1f, M.alpha(spark, 0.10f), true);
        Mesh m = game.mesh.begin(g);
        for (int side = -1; side <= 1; side += 2) m.line(cx + side * 14, cy, cx + side * 96, cy + 900, 16, 34, ink, M.alpha(ink, 0.5f)); // 塔
        for (int k = 0; k < 7; k++) {
            float y0 = cy + 40 + k * 120, w0 = 20 + 82 * (y0 - cy) / 900, y1 = y0 + 120, w1 = 20 + 82 * (y1 - cy) / 900;
            m.line(cx - w0, y0, cx + w1, y1, 7, M.alpha(ink, 0.85f));
            m.line(cx + w0, y0, cx - w1, y1, 7, M.alpha(ink, 0.85f));
            m.line(cx - w0, y0, cx + w0, y0, 8, M.alpha(iron, 0.9f));
        }
        for (int k = 0; k < 8; k++) {
            float t = a + k * M.PI / 4, ex = cx + M.cos(t) * rad, ey = cy - M.sin(t) * rad, w = k % 2 == 0 ? 15 : 8;
            m.line(cx, cy, ex, ey, w + 4, ink);
            m.line(cx, cy, ex, ey, w, iron);
            m.line(cx, cy, ex, ey, 2.4f, M.alpha(lite, k % 2 == 0 ? 0.8f : 0.45f));
        }
        m.arc(cx, cy, rad * 0.62f, 16, 0, M.TAU, false, ink);
        m.arc(cx, cy, rad * 0.62f, 10, 0, M.TAU, false, iron);
        m.arc(cx, cy, rad * 0.62f + 4, 2.4f, 0, M.TAU, false, M.alpha(lite, 0.7f));
        for (int k = 0; k < 24; k++) { // 圈上的齿
            float t = a + k * M.TAU / 24, c = M.cos(t), sn = -M.sin(t), r0 = rad * 0.62f + 6, r1 = r0 + 16;
            m.quad(cx + c * r0 - sn * 9, cy + sn * r0 + c * 9, cx + c * r0 + sn * 9, cy + sn * r0 - c * 9, cx + c * r1 + sn * 5, cy + sn * r1 - c * 5, cx + c * r1 - sn * 5, cy + sn * r1 + c * 5, iron);
        }
        m.disc(cx, cy, 44, ink);
        m.disc(cx, cy, 39, iron);
        m.arc(cx, cy, 31, 4, 0, M.TAU, false, lite);
        for (int k = 0; k < 6; k++) {
            float t = -a * 1.7f + k * M.TAU / 6;
            m.disc(cx + M.cos(t) * 22, cy - M.sin(t) * 22, 4, lite);
        }
        m.disc(cx, cy, 11, M.mix(spark, 0xFFFFFFFF, 0.3f));
        m.end();
        g.glow(cx, cy, 46, M.alpha(spark, 0.6f), true);
    }

    // ---------------------------------------------------------------- 荡环

    private void loop(Gfx g, View v, Road.Loop q) {
        Runner h = game.hero;
        boolean held = h.state == Runner.SWING && h.loop == q;
        float x = v.sx(q.x, 0), y = v.sy(q.y, 0), ex, ey;
        if (held) {
            float z = h.rig.z(Rig.HAND_N);
            ex = v.sx(h.rig.x(Rig.HAND_N), z);
            ey = v.sy(h.rig.y(Rig.HAND_N), z);
        } else {
            float th;
            if (q.used) { // 刚撒手的那只还在来回荡
                if (q.swing == 0) q.swing = game.worldTime;
                float age = game.worldTime - q.swing;
                th = 0.82f * (float) Math.exp(-age * 0.8f) * M.cos(age * 3.3f);
            } else th = 0.05f * M.sin(game.worldTime * 1.7f + q.seed * 6);
            ex = x + q.len * M.sin(th);
            ey = y + q.len * M.cos(th);
        }
        float dx = ex - x, dy = ey - y, d = Math.max(1, (float) Math.sqrt(dx * dx + dy * dy)), ux = dx / d, uy = dy / d;
        if (!q.used && !held) g.glow(ex, ey, 92, M.alpha(spark, 0.55f), true);
        Mesh m = game.mesh.begin(g);
        chain(m, x, y, ex - ux * 20, ey - uy * 20, 5.5f);
        beam(m, x - 58, x + 58, y - 6, 18);
        m.disc(x, y, 11, ink);
        m.arc(x, y, 8, 3, 0, M.TAU, false, lite);
        m.arc(ex, ey, 21, 12, 0, M.TAU, false, ink);
        m.arc(ex, ey, 21, 8, 0, M.TAU, false, M.mix(iron, 0xFFC89A50, 0.75f));
        m.arc(ex, ey, 23, 2.6f, M.PI * 0.9f, M.PI * 1.75f, true, 0xFFFFF0C8);
        if (!q.used && !held) {
            float u = (game.worldTime * 0.9f + q.seed) % 1;
            m.arc(ex, ey, 26 + 30 * u, 3.4f, 0, M.TAU, false, M.alpha(lip, 0.8f * (1 - u)));
        }
        m.end();
    }

    // ---------------------------------------------------------------- 索桥

    private static final float PLANK = 34;

    private void farRail(Gfx g, View v, Road.Slab s, float left, float right) {
        Mesh m = game.mesh.begin(g);
        float l = Math.max(s.x0, v.camX + left - 60), r = Math.min(s.x1, v.camX + right + 60);
        for (int k = 0; k < 2; k++) { // 远处那一对桩子
            float px = k == 0 ? s.x0 + 8 : s.x1 - 8, x = v.sx(px, 0) + 24, y = v.sy(s.y[0], 0) - 12;
            m.rect(x - 8, y - 82, x + 8, y + 26, ink);
            m.disc(x, y - 82, 10, ink);
        }
        float px = l, last = 0, ly = 0;
        boolean first = true;
        while (r > l) {
            float u = (px - s.x0) / (s.x1 - s.x0), x = v.sx(px, 0) + 24, y = v.sy(s.at(px), 0) - 76 + 18 * 4 * u * (1 - u);
            if (!first) m.line(last, ly, x, y, 5.5f, M.alpha(ink, 0.95f));
            last = x;
            ly = y;
            first = false;
            if (px >= r) break;
            px = Math.min(r, px + PLANK * 2);
        }
        m.end();
    }

    private void bridge(Gfx g, View v, Road.Slab s, float left, float right) {
        Mesh m = game.mesh.begin(g);
        int n = Math.max(1, Math.round((s.x1 - s.x0) / PLANK));
        float step = (s.x1 - s.x0) / n, base = v.sy(s.y[0], 0);
        for (int k = 0; k < 2; k++) { // 两头往深处扯住的地锚绳
            float px = v.sx(k == 0 ? s.x0 + 10 : s.x1 - 10, 0), in = k == 0 ? 1 : -1;
            m.line(px, base, px + in * 120, base + 420, 6, 3, ink, M.alpha(ink, 0));
        }
        for (int i = 0; i < n; i++) {
            float a = s.x0 + i * step, b = a + step, x0 = v.sx(a, 0), x1 = v.sx(b, 0);
            if (x1 < left - 40 || x0 > right + 40) continue;
            float y0 = v.sy(s.at(a), 0), y1 = v.sy(s.at(b), 0), h = M.hash((int) (s.seed * 997) + i), gap = 4;
            m.quad(x0 + 1, y0 - 2, x1 - 1, y1 - 2, x1 - 1, y1 + 19, x0 + 1, y0 + 19, ink);
            int top = M.mix(pale, wood, 0.6f * h), low = M.mix(wood, ink, 0.3f + 0.3f * h);
            m.quad(x0 + gap, y0, x1 - gap, y1, x1 - gap, y1 + 16, x0 + gap, y0 + 16, top, top, low, low);
            m.line(x0 + 8, y0 + 8, x1 - 10, y1 + 8 + 3 * (h - 0.5f), 1.6f, M.alpha(ink, 0.6f)); // 木纹
            m.line(x0, y0 + 22, x1, y1 + 22, 6, ink); // 底下那根承重的缆
            m.line(x0, y0 + 21, x1, y1 + 21, 2.2f, M.alpha(lite, 0.55f));
            m.line(x0 + 1, y0 - 1, x1 - 1, y1 - 1, 3.4f, M.alpha(lip, 0.85f)); // 脚踩的那道沿
        }
        float last = 0, ly = 0;
        for (int i = 0; i <= n; i++) { // 扶手和吊索
            float px = s.x0 + i * step, u = i / (float) n, x = v.sx(px, 0), y = v.sy(s.at(px), 0), rail = y - 66 + 16 * 4 * u * (1 - u);
            if (i > 0) {
                m.line(last, ly, x, rail, 6, ink);
                m.line(last, ly - 1, x, rail - 1, 2.6f, M.mix(pale, lite, 0.5f));
            }
            if (i % 3 == 1) {
                m.line(x, rail, x, y + 2, 3.6f, ink);
                m.line(x - 0.8f, rail, x - 0.8f, y, 1.3f, M.alpha(lite, 0.6f));
                m.disc(x, rail, 4, iron);
            }
            last = x;
            ly = rail;
        }
        for (int k = 0; k < 2; k++) { // 近处那一对桩子，头上系着红布条
            float px = k == 0 ? s.x0 + 8 : s.x1 - 8, x = v.sx(px, 0), in = k == 0 ? -1 : 1;
            m.rect(x - 12, base - 90, x + 12, base + 44, ink);
            m.rect(x - 8, base - 86, x + 8, base + 40, pale, wood);
            m.rect(x - 8, base - 86, x - 4, base + 40, M.alpha(lite, 0.45f));
            m.rect(x - 13, base - 70, x + 13, base - 60, iron);
            m.disc(x, base - 92, 12, ink);
            m.disc(x, base - 92, 9, M.mix(spark, 0xFFFFFFFF, 0.25f));
            float flap = M.sin(game.worldTime * 4 + px * 0.01f) * 8;
            m.bend(x, base - 66, x + in * 26, base - 62 - flap, x + in * 40, base - 40 + flap, 9, 2, 0xFFC8283C);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 甬道

    private void hollow(Gfx g, View v, Road.Roof q, float left, float right) {
        float x0 = v.sx(q.x0, 0), x1 = v.sx(q.x1, 0), under = v.sy(q.under, 0), floor = v.sy(q.under - 84, 0), top = v.sy(q.top, 0);
        Mesh m = game.mesh.begin(g);
        m.rect(x0 + 10, under - 2, x1 - 10, floor + 2, M.alpha(ink, 0.82f), M.alpha(ink, 0.36f));
        int n = Math.max(1, (int) ((q.x1 - q.x0) / 250));
        float step = (x1 - x0) / n;
        for (int i = 1; i < n; i++) { // 靠里的一排石柱，柱头上两只斗拱
            float x = x0 + i * step;
            if (x < left - 90 || x > right + 90) continue;
            m.rect(x - 15, under, x + 15, floor, M.alpha(stoneHi, 0.85f), M.alpha(stone, 0.7f));
            m.rect(x - 15, under, x - 10, floor, M.alpha(lite, 0.35f));
            m.rect(x + 8, under, x + 15, floor, M.alpha(ink, 0.45f));
            m.rect(x - 20, floor - 10, x + 20, floor + 2, stone);
            for (int side = -1; side <= 1; side += 2) {
                m.tri(x + side * 15, under, x + side * 62, under, x + side * 15, under + 34, stone);
                m.line(x + side * 62, under + 1, x + side * 16, under + 33, 3, M.alpha(lite, 0.45f));
            }
        }
        for (int k = 0; k < 2; k++) { // 两头的门柱：从地面一直顶到檐口后头
            float x = k == 0 ? x0 + 34 : x1 - 34;
            if (x < left - 90 || x > right + 90) continue;
            m.rect(x - 27, top + 6, x + 27, floor + 2, ink);
            m.rect(x - 23, top + 6, x + 23, floor, stoneHi, stone);
            m.rect(x - 23, top + 6, x - 15, floor, M.alpha(lite, 0.40f));
            for (int j = 1; j < 4; j++) m.line(x - 23, M.lerp(under, floor, j / 4f), x + 23, M.lerp(under, floor, j / 4f), 2.4f, M.alpha(ink, 0.7f));
            m.rect(x - 34, floor - 14, x + 34, floor + 2, ink);
            m.rect(x - 30, floor - 11, x + 30, floor, stoneHi, stone);
        }
        m.end();
        for (int i = 0; i < n; i++) { // 顶上挂的小灯
            float x = x0 + (i + 0.5f) * step;
            if (x < left - 60 || x > right + 60) continue;
            float swing = M.sin(game.worldTime * 2 + i * 1.7f + q.seed * 6) * 4;
            g.glow(x + swing, under + 30, 76, 0x80FFB45A, true);
            Mesh e = game.mesh.begin(g);
            e.line(x, under, x + swing, under + 18, 2.4f, ink);
            e.quad(x + swing - 9, under + 18, x + swing + 9, under + 18, x + swing + 6, under + 36, x + swing - 6, under + 36, 0xFFFFD890, 0xFFFFD890, 0xFFFF9838, 0xFFFF9838);
            e.rect(x + swing - 10, under + 15, x + swing + 10, under + 19, iron);
            e.rect(x + swing - 7, under + 35, x + swing + 7, under + 39, iron);
            e.end();
        }
    }

    private void rock(Gfx g, View v, Road.Roof q, float left, float right) {
        float x0 = v.sx(q.x0, 0), x1 = v.sx(q.x1, 0), under = v.sy(q.under, 0), top = v.sy(q.top, 0);
        float l = Math.max(x0, left - 60), r = Math.min(x1, right + 60);
        if (r <= l) return;
        int seed = (int) (q.seed * 997);
        Mesh m = game.mesh.begin(g);
        int face = M.mix(stoneHi, stone, 0.35f), deep = M.mix(stone, ink, 0.50f), crown = M.mix(stoneHi, lite, 0.35f);
        // 身子
        m.rect(l, top, r, under + 3, ink);
        m.rect(l, top + 3, r, under, face, deep);
        // 中间一条凹进去的饰带
        float fa = top + 27, fb = under - 29;
        m.rect(l, fa - 3, r, fb + 3, M.alpha(ink, 0.85f));
        m.rect(l, fa, r, fb, M.mix(stone, ink, 0.35f), stone);
        m.rect(l, fb - 3, r, fb, M.alpha(lite, 0.30f));
        for (int i = 0; ; i++) { // 一方方的浮雕：回纹夹着一只圆徽
            float x = x0 + 72 + i * 168;
            if (x > x1 - 60) break;
            if (x < left - 90 || x > right + 90) continue;
            float cy = (fa + fb) / 2, k = (fb - fa) * 0.40f;
            m.arc(x, cy, k, 3.4f, 0, M.TAU, false, crown);
            m.quad(x, cy - k * 0.55f, x + k * 0.55f, cy, x, cy + k * 0.55f, x - k * 0.55f, cy, M.alpha(spark, 0.85f));
            for (int side = -1; side <= 1; side += 2) {
                float a = x + side * (k + 12), b = x + side * (k + 48);
                m.line(a, cy - k * 0.6f, b, cy - k * 0.6f, 3, M.alpha(crown, 0.75f));
                m.line(b, cy - k * 0.6f, b, cy + k * 0.6f, 3, M.alpha(crown, 0.75f));
                m.line(b, cy + k * 0.6f, a + side * 14, cy + k * 0.6f, 3, M.alpha(crown, 0.75f));
                m.line(a + side * 14, cy + k * 0.6f, a + side * 14, cy, 3, M.alpha(crown, 0.75f));
            }
        }
        // 檐口：往外挑出一截，底下一排齿
        float cl = Math.max(x0 - 14, left - 60), cr = Math.min(x1 + 14, right + 60);
        for (int i = 0; ; i++) {
            float x = x0 + 8 + i * 36;
            if (x > x1 - 22) break;
            if (x < left - 40 || x > right + 40) continue;
            m.rect(x, top + 16, x + 16, top + 26, stoneHi, stone);
            m.rect(x, top + 24, x + 16, top + 27, ink);
        }
        m.rect(cl, top - 1, cr, top + 19, ink);
        m.rect(cl, top + 1, cr, top + 16, crown, face);
        m.line(cl, top + 2, cr, top + 2, 4.4f, M.alpha(lip, 0.95f)); // 顶上站得住
        // 底梁
        m.rect(l, under - 22, r, under - 1, crown, face);
        m.rect(l, under - 23, r, under - 20, ink);
        m.line(l, under - 1, r, under - 1, 3.4f, M.alpha(spark, 0.85f)); // 底沿一道亮边：看清能钻到哪儿
        for (float x = x0 + 60; x < x1 - 20; x += 112) { // 砌缝
            if (x < left - 40 || x > right + 40) continue;
            m.line(x, under - 19, x, under - 4, 2.6f, M.alpha(ink, 0.75f));
            m.line(x + 3, under - 18, x + 3, under - 6, 1.4f, M.alpha(lite, 0.40f));
            m.line(x + 56, top + 4, x + 56, top + 15, 2.4f, M.alpha(ink, 0.6f));
        }
        for (float x = x0 + 90; x < x1 - 40; x += 262) { // 檐口垂下来的几缕草
            if (x < left - 40 || x > right + 40) continue;
            for (int k = 0; k < 5; k++) {
                float h = M.hash(seed + k + (int) (x - x0)), sway = M.sin(game.worldTime * 2.2f + k + x * 0.01f) * 4;
                m.bend(x + k * 9, top + 8, x + k * 9 - 6, top + 26, x + k * 9 - 10 + sway, top + 34 + 34 * h, 4.4f, 0.8f, M.mix(game.scape.look.rgb(Biome.LEAF_L), stone, 0.40f));
            }
        }
        if (x0 > left - 90 && x0 < right + 90) { // 迎面一排红晶：撞上去要疼的
            m.quad(x0 - 22, top + 20, x0 + 14, top + 16, x0 + 14, under + 3, x0 - 16, under - 2, ink);
            m.quad(x0 - 18, top + 22, x0 + 10, top + 19, x0 + 10, under, x0 - 13, under - 5, stoneHi, stone, deep, face);
            for (int pass = 0; pass < 2; pass++) for (int k = 0; k < 4; k++) {
                float y = M.lerp(top + 30, under - 12, k / 3f), len = 30 + 14 * M.hash(seed + k);
                if (pass == 0) Gem.edge(m, x0 - 10, y, x0 - 14 - len, y + 6, 11, false, seed + k, Gem.RUBY[0], 3.2f);
                else Gem.crystal(m, x0 - 10, y, x0 - 14 - len, y + 6, 11, false, seed + k, Gem.RUBY);
            }
        }
        if (x1 > left - 90 && x1 < right + 90) m.quad(x1 - 12, top + 16, x1 + 14, top + 22, x1 + 8, under - 4, x1 - 12, under + 3, deep);
        m.end();
        if (x0 > left - 90 && x0 < right + 90) g.glow(x0 - 28, (top + under) / 2, 74, Gem.RUBY[6], false);
    }
}
