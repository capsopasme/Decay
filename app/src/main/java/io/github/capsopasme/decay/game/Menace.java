package io.github.capsopasme.decay.game;

/** 越往后才出来的那些东西怎么画：惊晶、浮隙、飞矢、星环、晶浪，还有地上的疾风带、惊桥上要塌的那几块。规矩见 {@link Peril}、{@link Trials} */
final class Menace {
    private final Skim game;
    private final Gear gear;
    private final float[] gap = new float[2];
    /** 每一道浮隙定下来多久了（按主角还有几秒跑到算），只用来闪一下 */
    private static final int RED = 0xFFFF3A4C, HOT = 0xFFFFD8CC;

    Menace(Skim game, Gear gear) {
        this.game = game;
        this.gear = gear;
    }

    private boolean out(float x, float left, float right, float room) {
        return x < left - room || x > right + room;
    }

    private static float h(int n) {
        return M.hash(n);
    }

    // ---------------------------------------------------------------- 长在地上的：根脚要让路面盖住，所以先画

    void rooted(Gfx g, View v, float left, float right) {
        Mesh m = game.mesh;
        float root = game.scape.deep() ? 5 : 14;
        for (Peril p : game.perils) {
            if (!p.live) continue;
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0);
            if (out(x, left, right, 220)) continue;
            int seed = (int) (p.seed * 997);
            if (p.kind == Peril.SNAP && p.last >= 0 && p.note != Peril.HUNG) {
                float t = p.last, up = pop(t), tall = Peril.THORN_H[p.note];
                g.glow(x, y - tall * 0.4f, Math.max(Peril.THORN_W[p.note] + 46, tall * 0.72f), M.alpha(Gem.RUBY[6], 0.85f), false);
                gear.pool(g, v, p.x, p.y + 8, Peril.THORN_W[p.note] * 0.7f + 62, M.alpha(RED, 0.55f));
                gear.cluster(p.note, seed, tall);
                gear.bunch(m.begin(g), x, y + root, p.note, seed, up);
                m.end();
                if (t < 0.25f) g.glow(x, y - 20, 190, M.alpha(0xFFFFB0A0, 0.8f * (1 - t / 0.25f)), true);
                if (game.scape.deep() && p.note != 3) game.scape.heap(g, x, y, Peril.THORN_W[p.note] * 2, seed);
            } else if (p.kind == Peril.SLUICE && p.note == 0) wall(g, v, p, x, y, root);
        }
    }

    /** 窜出来那一下：冲过头一点再弹回来 */
    private static float pop(float t) {
        return M.smooth(0, 0.08f, t) * (1 + 0.28f * (float) Math.exp(-t * 11) * M.cos(t * 34));
    }

    private void wall(Gfx g, View v, Peril p, float x, float y, float root) {
        Mesh m = game.mesh;
        float due = p.due(game.hero.x);
        boolean set = p.gap(due, gap);
        float low = gap[0], top = gap[1], fresh = set ? M.clamp(1 - (p.wind - due) / 0.3f, 0, 1) : 0, quiver = set ? 0 : 2.5f * M.sin(game.worldTime * 46);
        int seed = (int) (p.seed * 997);
        g.glow(x, y - (low + top) / 2, 190, M.alpha(Gem.RUBY[6], 0.55f), false);
        m.begin(g);
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 5; i++) {
            int k = i == 4 ? 0 : i < 2 ? i == 0 ? -2 : 2 : i == 2 ? -1 : 1;
            float px = x + k * 15 + quiver, w = k == 0 ? 19 : 12 - Math.abs(k), back = (k == 0 ? 0 : 16 + 18 * Math.abs(k) + 20 * h(seed + i)), ty = y - top - back, by = y - low + back;
            if (pass == 0) {
                Gem.edge(m, px, y - 1500, px, ty, w, false, seed + i, Gem.RUBY[0], 3.6f);
                if (low > 20) Gem.edge(m, px, y + root, px, Math.min(y + root - 20, by), w, false, seed + i + 9, Gem.RUBY[0], 3.6f);
            } else {
                Gem.crystal(m, px, y - 1500, px, ty, w, false, seed + i, Gem.RUBY);
                if (low > 20) Gem.crystal(m, px, y + root, px, Math.min(y + root - 20, by), w, false, seed + i + 9, Gem.RUBY);
            }
        }
        m.end();
        float cy = y - (Math.max(low, 0) + top) / 2, tall = top - Math.max(low, 0); // 口子里透着光：活路在这儿
        m.begin(g);
        m.additive(true);
        m.haze(x, cy, 46 + 40 * fresh, tall * 0.55f, M.alpha(0xFFFFF0D0, (set ? 0.42f : 0.18f) + 0.5f * fresh));
        m.haze(x, cy, 15, tall * 0.50f, M.alpha(0xFFFFFFFF, (set ? 0.45f : 0.15f) + 0.5f * fresh));
        int c = M.alpha(0xFFFFF4DC, (set ? 0.75f : 0.30f) + 0.25f * fresh);
        for (int s = -1; s <= 1; s += 2) {
            float e = s < 0 ? y - top : y - Math.max(low, 0);
            if (s > 0 && low < 20) continue;
            m.line(x - 46, e, x, e, 0.6f, 4, c & 0xFFFFFF, c);
            m.line(x, e, x + 46, e, 4, 0.6f, c, c & 0xFFFFFF);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 盖在路上的

    void over(Gfx g, View v, float left, float right) {
        for (Peril p : game.perils) {
            if (!p.live || !p.timed()) continue;
            switch (p.kind) {
                case Peril.SNAP:
                    omen(g, v, p, left, right);
                    break;
                case Peril.SHARD:
                    shard(g, v, p, left, right);
                    break;
                case Peril.ORB:
                    orb(g, v, p, left, right);
                    break;
                case Peril.SURGE:
                    surge(g, v, p, left, right);
                    break;
                default:
                    break;
            }
        }
        tremor(g, v, left, right);
    }

    /** 惊晶还没动静的时候：脚下一道缝、头顶几颗碎晶，都在发亮，分不清要出事的是哪一头 */
    private void omen(Gfx g, View v, Peril p, float left, float right) {
        float x = v.sx(p.x, 0), y = v.sy(p.y, 0);
        if (out(x, left, right, 200)) return;
        Mesh m = game.mesh;
        int seed = (int) (p.seed * 997);
        boolean hung = p.note == Peril.HUNG;
        float due = p.due(game.hero.x), t = p.last, near = M.smooth(1.9f, p.wind, due), beat = 0.55f + 0.45f * M.sin(game.worldTime * (9 + 14 * near));
        float seam = t < 0 ? 1 : hung ? M.smooth(0.12f, 0, t) : M.smooth(0.3f, 0, t), sky = t < 0 ? 1 : hung ? 0 : M.smooth(0.12f, 0, t), jit = near * 2.4f * M.sin(game.worldTime * 61 + seed);
        if (seam > 0.01f) { // 地缝
            g.glow(x, y, 92, M.alpha(RED, (0.22f + 0.30f * near) * beat * seam), true);
            m.begin(g);
            float half = 58, lx = x - half, ly = y + 3;
            for (int i = 1; i <= 8; i++) {
                float nx = x - half + half * 2 * i / 8f, ny = y + 3 + (i == 8 ? 0 : 7 * (h(seed + i) - 0.5f) * 2), w = 5.5f * M.sin(M.PI * (i - 0.5f) / 8);
                m.line(lx, ly, nx, ny, w + 4, M.alpha(0xFF1C0410, 0.9f * seam));
                m.line(lx, ly, nx, ny, w * (0.35f + 0.5f * near * beat), M.alpha(M.mix(RED, HOT, near * beat), seam));
                if (i % 3 == 1) m.line(nx, ny, nx + 16 * (h(seed + i * 3) - 0.5f), ny + 11, 3, 0.5f, M.alpha(0xFF1C0410, 0.9f * seam), M.alpha(0xFF1C0410, 0));
                lx = nx;
                ly = ny;
            }
            m.end();
        }
        if (sky > 0.01f) { // 头顶几颗悬着的碎晶
            float top = y - 452 + 5 * M.sin(game.worldTime * 2.1f + seed);
            g.glow(x, top, 92, M.alpha(RED, (0.20f + 0.30f * near) * beat * sky), true);
            m.begin(g);
            for (int pass = 0; pass < 2; pass++) for (int i = -1; i <= 1; i++) {
                float px = x + i * 30 + jit, len = i == 0 ? 52 : 34, w = i == 0 ? 11 : 8;
                if (pass == 0) Gem.edge(m, px, top - len * 0.4f, px, top + len * 0.6f, w, true, seed + i + 3, M.alpha(Gem.RUBY[0], sky), 3);
                else if (sky > 0.5f) Gem.crystal(m, px, top - len * 0.4f, px, top + len * 0.6f, w, true, seed + i + 3, Gem.RUBY);
            }
            m.end();
        }
        if (hung && t >= 0) { // 砸下来，停在齐头高
            float drop = pop(t), low = y - Peril.GATE_LOW - 6;
            g.glow(x, y - 190, 200, M.alpha(Gem.RUBY[6], 0.8f), false);
            m.begin(g);
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 5; i++) {
                int k = i == 4 ? 0 : i < 2 ? i == 0 ? -2 : 2 : i == 2 ? -1 : 1;
                float px = x + k * 27, end = low - (k == 0 ? 0 : 10 + 15 * Math.abs(k) + 22 * h(seed + i)), from = end - 430 * (1 - drop), len = k == 0 ? 270 : 190 - 30 * Math.abs(k), w = k == 0 ? 23 : 13 + 5 * h(seed + i);
                if (pass == 0) Gem.edge(m, px, from - len, px, from, w, true, seed + i, Gem.RUBY[0], 3.4f);
                else Gem.crystal(m, px, from - len, px, from, w, true, seed + i, Gem.RUBY);
            }
            if (t < 0.22f) for (int k = -2; k <= 2; k++) m.line(x + k * 27, low - 560, x + k * 27, low - 120, 1, 5, 0x00FFC0B0, M.alpha(0xFFFFC0B0, 0.6f * (1 - t / 0.22f)));
            m.end();
            if (t < 0.25f) g.glow(x, low - 20, 190, M.alpha(0xFFFFB0A0, 0.8f * (1 - t / 0.25f)), true);
        }
    }

    /** 画面右边（或左边）先亮一个箭头：有东西要从这一层过来 */
    private void herald(Gfx g, float x, float y, float due, float seen, float from, boolean leftward) {
        float u = M.smooth(from, from - 0.15f, due) * M.smooth(seen - 0.02f, seen + 0.10f, due);
        if (u < 0.02f) return;
        float blink = 0.6f + 0.4f * M.sin(game.worldTime * 26), s = leftward ? -1 : 1;
        g.glow(x, y, 74, M.alpha(RED, 0.5f * u * blink), true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 2; i++) {
            float ax = x - s * i * 20, c = (i == 0 ? 1 : 0.5f) * u * blink;
            for (int pass = 0; pass < 2; pass++) {
                int col = pass == 0 ? M.alpha(0xFF24040F, c) : M.alpha(HOT, c);
                float w = pass == 0 ? 11 : 5.5f;
                m.line(ax - s * 12, y - 17, ax + s * 6, y, w, col);
                m.line(ax + s * 6, y, ax - s * 12, y + 17, w, col);
            }
        }
        m.end();
    }

    private void shard(Gfx g, View v, Peril p, float left, float right) {
        float due = p.due(game.hero.x);
        if (due > p.wind) return;
        float x = v.sx(p.x, 0), y = v.sy(p.y, 0), seen = (right - v.sx(game.hero.x, 0)) / (1 + p.k) / Math.max(240, p.drift);
        herald(g, right - 74, v.sy(p.rise + Peril.FLY[p.note], 0), due, seen, p.wind, true);
        if (out(x, left, right, 260)) return;
        Mesh m = game.mesh;
        int seed = (int) (p.seed * 997);
        g.glow(x, y, 104, M.alpha(Gem.RUBY[6], 0.9f), false);
        m.begin(g);
        for (int i = -1; i <= 1; i++) m.line(x + 34, y + i * 9, x + 270 + 60 * h(seed + i), y + i * 14, 8.5f - 3 * Math.abs(i), 0.4f, M.alpha(RED, i == 0 ? 0.8f : 0.45f), RED & 0xFFFFFF);
        float fat = 15.5f + 1.4f * M.sin(game.worldTime * 20 + seed);
        for (int s = -1; s <= 1; s += 2) m.tri(x + 26, y, x + 72, y + s * 25, x + 52, y + s * 2, Gem.RUBY[0]);
        for (int s = -1; s <= 1; s += 2) m.tri(x + 29, y, x + 65, y + s * 19.5f, x + 50, y + s * 2, s < 0 ? Gem.RUBY[4] : Gem.RUBY[2]);
        Gem.edge(m, x + 54, y, x - 56, y, fat, true, seed, Gem.RUBY[0], 3.6f);
        Gem.crystal(m, x + 54, y, x - 56, y, fat, true, seed, Gem.RUBY);
        m.end();
        g.glow(x - 38, y, 34, M.alpha(0xFFFFC8B8, 0.65f), true);
    }

    private void orb(Gfx g, View v, Peril p, float left, float right) {
        float hx = v.sx(p.home, 0), hy = v.sy(p.rise, 0), x = v.sx(p.x, 0), y = v.sy(p.y, 0);
        if (out(hx, left, right, p.low + 120)) return;
        Mesh m = game.mesh;
        float a = p.spin(p.due(game.hero.x)), dir = p.high > 0 ? 1 : -1;
        g.glow(x, y, 84, Gem.RUBY[6], false);
        m.begin(g);
        m.arc(hx, hy, p.low, 1.6f, 0, M.TAU, false, M.alpha(0xFFFFC0B8, 0.20f)); // 它走的那一圈
        for (int i = 0; i < 9; i++) { // 身后拖着的一段
            float u = i / 9f, b = a + dir * 0.13f * i, c = a + dir * 0.13f * (i + 1);
            m.line(hx + p.low * M.cos(b), hy - p.low * M.sin(b), hx + p.low * M.cos(c), hy - p.low * M.sin(c), 15 * (1 - u), M.alpha(RED, 0.42f * (1 - u)));
        }
        m.line(hx, hy, x, y, 6, Gem.RUBY[0]);
        m.line(hx, hy, x, y, 2.2f, 0xFFFFD0C0);
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 8; i++) {
            float t = a * 1.6f + i * M.TAU / 8, c = M.cos(t), s = M.sin(t), r = Peril.ORB_R * (i % 2 == 0 ? 1.42f : 1.14f);
            if (pass == 0) Gem.edge(m, x + c * 12, y + s * 12, x + c * r, y + s * r, 7.5f, false, i, Gem.RUBY[0], 3);
            else Gem.crystal(m, x + c * 12, y + s * 12, x + c * r, y + s * r, 7.5f, false, i, Gem.RUBY);
        }
        Gem.ball(m, x, y, 21, -a * 1.6f, 0.4f, Gem.RUBY);
        Gem.ball(m, hx, hy, 17, a * 0.7f, 0.5f, Gem.VIOLET);
        m.end();
        g.glow(hx, hy, 44, M.alpha(0xFFA88CFF, 0.5f), true);
    }

    /** 晶浪：一排红晶依次拱起来、又缩回去，浪头一路往前走 */
    private void surge(Gfx g, View v, Peril p, float left, float right) {
        float due = p.due(game.hero.x);
        if (due > p.wind) return;
        boolean behind = p.k < 0;
        float x = v.sx(p.x, 0), hx = v.sx(game.hero.x, 0), pace = Math.max(240, p.drift);
        float seen = behind ? (hx - left) / (-1 - p.k) / pace : (right - hx) / (1 + p.k) / pace, edge = game.road.hill(game.hero.x);
        if (edge <= Road.NONE) edge = game.footing;
        herald(g, behind ? left + 120 : right - 74, v.sy(edge + 40, 0), due, seen, p.wind, !behind);
        if (out(x, left, right, 380) || game.road.hill(p.x) <= Road.NONE) return;
        Mesh m = game.mesh;
        g.glow(x, v.sy(p.y + 46, 0), 170, M.alpha(Gem.RUBY[6], 0.9f), false);
        m.begin(g);
        float lean = behind ? 0.24f : -0.24f;
        for (int pass = 0; pass < 2; pass++) for (int i = -6; i <= 6; i++) { // 晶长在地上固定的格子里，浪过来就拱起来
            long cell = (long) Math.floor((game.scape.origin + p.x) / 27) + i;
            float wx = (float) (cell * 27 - game.scape.origin), d = (wx - p.x) / 62, q = (float) Math.exp(-d * d), gy = game.road.hill(wx);
            if (q < 0.06f || gy <= Road.NONE) continue;
            int seed = (int) (cell % 9973);
            float tall = Peril.CREST * 1.10f * q * (0.78f + 0.30f * h(seed)), bx = v.sx(wx, 0), by = v.sy(gy, 0) + 7, w = 11 + 6 * h(seed + 2);
            if (pass == 0) Gem.edge(m, bx, by, bx + tall * lean, by - tall, w, false, seed, Gem.RUBY[0], 3.2f);
            else Gem.crystal(m, bx, by, bx + tall * lean, by - tall, w, false, seed, Gem.RUBY);
        }
        m.end();
        g.glow(x, v.sy(p.y + 10, 0), 110, M.alpha(0xFFFF7060, 0.45f), true);
    }

    /** 惊桥上注定要塌的：细看有几道裂纹，到跟前一抖，裂纹发红，掉下去 */
    private void tremor(Gfx g, View v, float left, float right) {
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < game.road.size; i++) {
            Road.Slab s = game.road.get(i);
            if (s.fuse <= 0) continue;
            float l = v.sx(s.x0, 0), r = v.sx(s.x1, 0), y = v.sy(s.y[0] + s.press - s.drop, 0);
            if (r < left || l > right) continue;
            boolean going = s.worn >= 0;
            int seed = (int) (s.seed * 997);
            float shake = going ? 3 * M.sin(game.worldTime * 90 + seed) : 0, blink = going ? 0.7f + 0.3f * M.sin(game.worldTime * 40) : 0.4f;
            for (int k = 0; k < 3; k++) {
                float px = M.lerp(l, r, 0.22f + 0.28f * k) + shake, py = y + 1;
                for (int j = 0; j < 3; j++) {
                    float nx = px + 20 * (h(seed + k * 5 + j) - 0.5f), ny = py + 10;
                    m.line(px, py, nx, ny, going ? 5 : 3, M.alpha(0xFF200408, 0.85f));
                    if (going) m.line(px, py, nx, ny, 2.4f, M.alpha(M.mix(RED, HOT, blink), blink));
                    px = nx;
                    py = ny;
                }
            }
            if (going) m.line(l, y - 2, r, y - 2, 4, M.alpha(RED, blink));
        }
        m.end();
    }

    // ---------------------------------------------------------------- 疾风带

    /** 贴着地一排往前跑的青色箭头，越往前越密；上头几缕风丝 */
    void streams(Gfx g, View v, float left, float right) {
        for (Road.Stream q : game.road.streams) {
            if (!q.live) continue;
            float l = Math.max(q.x0, v.camX + left - 60), r = Math.min(q.x1, v.camX + right + 60);
            if (r <= l) continue;
            Mesh m = game.mesh.begin(g);
            float gapX = 118, run = game.worldTime * 620 % gapX;
            for (int i = (int) Math.floor((l - q.x0) / gapX) - 1; q.x0 + i * gapX + run < r; i++) {
                float wx = q.x0 + i * gapX + run, a = M.smooth(q.x0, q.x0 + 120, wx) * M.smooth(q.x1, q.x1 - 90, wx), gy = game.road.hill(wx);
                if (a < 0.02f || gy <= Road.NONE) continue;
                float x = v.sx(wx, 0), y = v.sy(gy, 0) + 6, up = v.sy(game.road.hill(Math.min(q.x1 - 2, wx + 24)), 0) + 6;
                int ink = M.alpha(0xFF04283A, 0.75f * a), c = M.alpha(0xFF6CF4E4, a), hot = M.alpha(0xFFE8FFFA, a);
                for (int side = -1; side <= 1; side += 2) { // 一个大尖角分上下两笔
                    float e = y + side * 17;
                    m.quad(x - 36, e, x - 8, e, x + 44, up, x + 14, up, ink);
                    m.quad(x - 30, y + side * 13, x - 9, y + side * 13, x + 36, up, x + 14, up, c, c, hot, hot);
                }
            }
            m.end();
            m.begin(g);
            m.additive(true);
            for (int i = 0; i < 12; i++) {
                float span = q.x1 - q.x0, u = (game.worldTime * (1.1f + 0.7f * h(i * 3)) + h(i)) % 1, wx = q.x0 + span * u, gy = game.road.hill(wx);
                if (wx < l || wx > r || gy <= Road.NONE) continue;
                float y = v.sy(gy + 20 + 120 * h(i * 7 + 1), 0), x = v.sx(wx, 0), a = M.sin(M.PI * u);
                m.line(x - 150, y + 3, x, y, 0.4f, 3.2f, 0x0078F0E0, M.alpha(0xFF9CFFF0, 0.55f * a));
            }
            m.end();
        }
    }
}
