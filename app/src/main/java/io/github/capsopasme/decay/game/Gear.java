package io.github.capsopasme.decay.game;

/** 路上的物件怎么画：挡路的、伤人的、能捡的、风口、光带 */
final class Gear {
    final Skim game;
    private final float[] glass = new float[11], beam = new float[9], silk = new float[9];
    private final float[] xy = new float[8], uv = new float[8];
    private final int[] col = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    static final int[] HUE = {0xFFFFE6A0, 0xFF8A6CFF, 0xFF4CEBC4, 0xFF5AA0FF, 0xFFB45CFF, 0xFF8CE8FF, 0xFFFF9A48, 0xFFF4EEFF, 0xFFCDB2FF, 0xFFFF6E8E, 0xFFC8F060,
            0xFFA486FF, 0xFFA6D8FF, 0xFFDB88FF, 0xFF74F2C6, 0xFFFF9A6A, 0xFFD8E8FF, 0xFFFF8CC0,
            0xFF4AC8FF, 0xFF8CE6B8, 0xFFB8A0FF, // 怒潮、镇岳印、悬镜
            0xFFFFCB66, // 蚀日
            0xFF4CF0C8, 0xFFFFA83C, 0xFF9CD8FF, 0xFF8CA8FF, // 四种飞行道具
            0xFFFFC2DA, 0xFFC8D4F0, 0xFF6AE8D0, 0xFFF0785A, 0xFF74D4E8}; // 鹤翼、御剑、墨龙、走笔、云鲲

    private final Menace menace;

    Gear(Skim game) {
        this.game = game;
        menace = new Menace(game, this);
    }

    static float r(int c) {
        return (c >> 16 & 255) / 255f;
    }

    static float g(int c) {
        return (c >> 8 & 255) / 255f;
    }

    static float b(int c) {
        return (c & 255) / 255f;
    }

    // ---------------------------------------------------------------- 挡路的

    /** 一丛晶簇里每一根：离中心多远、多高、往外歪多少、半宽 */
    private final float[] cx = new float[9], ch = new float[9], cl = new float[9], cw = new float[9];
    private static final int[] COUNT = {3, 5, 7, 5, 7};
    private static final float[] FAT = {12, 14, 15, 18, 15};

    /** 长在地上的一丛：外头的矮、往外歪，中间的高 */
    int cluster(int note, int seed, float high) {
        int n = COUNT[note];
        for (int k = 0; k < n; k++) { // 从外往里排，中间那根最后画
            int side = k % 2 == 0 ? 1 : -1, ring = (n - k) / 2;
            float u = k == n - 1 ? 0 : side * ring / (float) (n / 2), h = M.hash(seed + k * 13);
            cx[k] = u * Peril.THORN_W[note] * 0.80f;
            if (note == 4) { // 一根高晶，底下簇着几根矮的
                ch[k] = k == n - 1 ? high * 1.03f : ring == 1 ? high * (0.50f + 0.16f * h) : high * (0.18f + 0.10f * h);
                cw[k] = k == n - 1 ? 27 : ring == 1 ? 18 : 12;
                cl[k] = u * ch[k] * 0.16f;
                cx[k] *= 0.9f;
            } else {
                ch[k] = high * (k == n - 1 ? 1.03f : (1 - 0.46f * u * u) * (0.74f + 0.24f * h));
                cw[k] = FAT[note] * (0.72f + 0.34f * h) * (1 - 0.2f * Math.abs(u));
                cl[k] = u * ch[k] * 0.42f + (h - 0.5f) * 10;
            }
        }
        return n;
    }

    /** 地上的一丛红晶；up 是从地里长出来几成 */
    private void grow(Gfx g, Mesh m, float x, float y, int note, int seed, float up) {
        int n = cluster(note, seed, Peril.THORN_H[note]);
        float root = y + (game.scape.deep() ? 5 : 14); // 草皮盖得深，碎石盖得浅
        m.begin(g);
        for (int pass = 0; pass < 2; pass++) for (int k = 0; k < n; k++) {
            float bx = x + cx[k], tx = bx + cl[k] * up, ty = y - ch[k] * up;
            if (pass == 0) Gem.edge(m, bx, root, tx, ty, cw[k], false, seed + k, Gem.RUBY[0], 3.4f);
            else Gem.crystal(m, bx, root, tx, ty, cw[k], false, seed + k, Gem.RUBY);
        }
        m.end();
    }

    /** {@link #cluster} 排好的那一丛，从 root 往上长出 up 成 */
    void bunch(Mesh m, float x, float root, int note, int seed, float up) {
        int n = COUNT[note];
        for (int pass = 0; pass < 2; pass++) for (int k = 0; k < n; k++) {
            float bx = x + cx[k], tx = bx + cl[k] * up, ty = root - 14 - ch[k] * up;
            if (pass == 0) Gem.edge(m, bx, root, tx, ty, cw[k], false, seed + k, Gem.RUBY[0], 3.4f);
            else Gem.crystal(m, bx, root, tx, ty, cw[k], false, seed + k, Gem.RUBY);
        }
    }

    /** 扎在路上的先画，根脚让草皮盖住（分批合批：光池 -> 底晕 -> 晶簇网格 -> 亮芯） */
    void gates(Gfx g, View v, float left, float right) {
        menace.rooted(g, v, left, right);
        Mesh m = game.mesh;
        float beat = 0.82f + 0.18f * M.sin(game.worldTime * 4.2f);
        boolean any = false;
        for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.THORN && p.kind != Peril.GATE || p.kind == Peril.GATE && p.note == 1) continue;
            float x = v.sx(p.x, 0);
            if (x < left - 220 || x > right + 220) continue;
            any = true;
            if (p.kind == Peril.THORN) pool(g, v, p.x, p.y + 8, Peril.THORN_W[p.note] * 0.7f + 62, M.alpha(0xFFFF2A40, 0.55f * beat));
        }
        if (!any) return;
        for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.THORN && p.kind != Peril.GATE || p.kind == Peril.GATE && p.note == 1) continue;
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0);
            if (x < left - 220 || x > right + 220) continue;
            if (p.kind == Peril.THORN) {
                float h = Peril.THORN_H[p.note];
                g.glow(x, y - h * 0.4f, Math.max(Peril.THORN_W[p.note] + 46, h * 0.72f), M.alpha(Gem.RUBY[6], 0.85f * beat), false);
            } else {
                g.glow(x, y - 210, 210, M.alpha(Gem.RUBY[6], 0.8f * beat), false);
            }
        }
        m.begin(g);
        float rootOff = game.scape.deep() ? 5 : 14;
        for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.THORN && p.kind != Peril.GATE || p.kind == Peril.GATE && p.note == 1) continue;
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0);
            if (x < left - 220 || x > right + 220) continue;
            int seed = (int) (p.seed * 997);
            if (p.kind == Peril.THORN) {
                int n = cluster(p.note, seed, Peril.THORN_H[p.note]);
                float root = y + rootOff;
                for (int pass = 0; pass < 2; pass++) for (int k = 0; k < n; k++) {
                    float bx = x + cx[k], tx = bx + cl[k], ty = y - ch[k];
                    if (pass == 0) Gem.edge(m, bx, root, tx, ty, cw[k], false, seed + k, Gem.RUBY[0], 3.4f);
                    else Gem.crystal(m, bx, root, tx, ty, cw[k], false, seed + k, Gem.RUBY);
                }
            } else {
                for (int pass = 0; pass < 3; pass++) for (int k = 0; k < 5; k++) {
                    int i = k == 4 ? 0 : k < 2 ? (k == 0 ? -2 : 2) : k == 2 ? -1 : 1;
                    float h = M.hash(seed + k * 7), px = x + i * 37 + 6 * (h - 0.5f), bob = 4 * M.sin(game.worldTime * 1.7f + k * 1.9f), low = y - Peril.GATE_LOW - 7 - (i == 0 ? 0 : 8 + 16 * Math.abs(i) + 26 * h) + bob, top = y - Peril.GATE_TOP + (i == 0 ? 6 : 20 + 26 * Math.abs(i) + 60 * M.hash(seed + k)) + bob, w = i == 0 ? 24 : 13 + 7 * h;
                    if (pass == 0) m.line(px, top, px, top - 420, 2.4f, 0.6f, 0xD0FFD0C8, 0x00FFD0C8);
                    else if (pass == 1) Gem.edge(m, px, top, px, low, w, true, seed + k, Gem.RUBY[0], 3.4f);
                    else Gem.crystal(m, px, top, px, low, w, true, seed + k, Gem.RUBY);
                }
            }
        }
        m.end();
        for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.THORN) continue;
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0);
            if (x < left - 220 || x > right + 220) continue;
            float h = Peril.THORN_H[p.note];
            g.glow(x, y - h * 0.28f, h * 0.34f, M.alpha(0xFFFF5060, 0.34f * beat), true);
        }
        if (game.scape.deep()) for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.THORN) continue;
            float x = v.sx(p.x, 0);
            if (x > left - 220 && x < right + 220) game.scape.heap(g, x, v.sy(p.y, 0), Peril.THORN_W[p.note] * 2, (int) (p.seed * 997));
        }
    }

    void behind(Gfx g, View v, float left, float right) {
        Mesh m = game.mesh;
        for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.BALL) continue;
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0), a = p.angle(0);
            if (x < left - 500 || x > right + 500) continue;
            float bx = x + Peril.CHAIN * M.sin(a), by = y + Peril.CHAIN * M.cos(a);
            g.glow(bx, by, 120, Gem.RUBY[6], false);
            m.begin(g);
            m.line(x, y - 40, bx, by, 6, 6, Gem.RUBY[0], Gem.RUBY[0]);
            m.line(x, y - 40, bx, by, 2.4f, 2.4f, 0xFFFFD0C0, 0xFFFFD0C0);
            for (int i = 1; i < 7; i++) { // 串在丝上的几颗小晶
                float u = i / 7f, px = M.lerp(x, bx, u), py = M.lerp(y, by, u);
                m.quad(px, py - 9, px + 6, py, px, py + 9, px - 6, py, Gem.RUBY[0]);
                m.quad(px, py - 6, px + 3.6f, py, px, py + 6, px - 3.6f, py, Gem.RUBY[4], Gem.RUBY[3], Gem.RUBY[2], Gem.RUBY[4]);
            }
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 10; i++) { // 一颗满身晶刺的球
                float t = a * 1.4f + i * M.TAU / 10, c = M.cos(t), s = M.sin(t), r = Peril.BALL_R * (i % 2 == 0 ? 1.22f : 0.98f);
                if (pass == 0) Gem.edge(m, bx + c * 20, by + s * 20, bx + c * r, by + s * r, 10, false, i, Gem.RUBY[0], 3.2f);
                else Gem.crystal(m, bx + c * 20, by + s * 20, bx + c * r, by + s * r, 10, false, i, Gem.RUBY);
            }
            Gem.ball(m, bx, by, 31, -a * 1.4f, 0.4f, Gem.RUBY);
            m.end();
        }
        menace.streams(g, v, left, right);
        rails(g, v, left, right);
        ledges(g, v, left, right);
    }

    /** 站得住人的边沿都描一道亮线；会弹的是青晶，会塌的是琥珀 */
    private void ledges(Gfx g, View v, float left, float right) {
        Mesh m = game.mesh;
        int lip = M.mix(game.scape.look.rgb(Biome.SPARK), 0xFFFFFFFF, 0.6f);
        for (int i = 0; i < game.road.size; i++) {
            Road.Slab s = game.road.get(i);
            float l = v.sx(s.x0, 0), r = v.sx(s.x1, 0);
            if (r < left - 200 || l > right + 200 || s.kind == Road.HILL || s.kind == Road.RAIL || s.kind == Road.BRIDGE || s.seed < 0) continue; // 首领搭的台子、索桥自己画
            float y = v.sy(s.y[0] + s.press - s.drop, 0);
            if (s.kind == Road.SPRING) spring(g, m, (l + r) / 2, y, s);
            else if (s.kind == Road.CRUMB) crumb(g, m, l, r, y, s);
            else {
                if (s.kind == Road.STELE) stele(g, v, s, y);
                m.begin(g);
                float mid = (l + r) / 2;
                m.line(mid, y - 1, l + 4, y - 1, 8, 3, 0x70102038, 0x00102038);
                m.line(mid, y - 1, r - 4, y - 1, 8, 3, 0x70102038, 0x00102038);
                m.line(mid, y - 2, l + 2, y - 2, 4.2f, 2, M.alpha(lip, 0.95f), M.alpha(lip, 0.35f));
                m.line(mid, y - 2, r - 2, y - 2, 4.2f, 2, M.alpha(lip, 0.95f), M.alpha(lip, 0.35f));
                m.end();
            }
        }
    }

    /** 石柱：身上刻一轮日纹，刚顶出来的时候脚下扬灰、缝里透金 */
    private void stele(Gfx g, View v, Road.Slab s, float y) {
        float mid = (s.x0 + s.x1) / 2, gy = game.road.hill(mid), x = v.sx(mid, 0);
        if (gy <= Road.NONE) gy = game.footing;
        float up = M.clamp(s.drop / 150, 0, 1), foot = v.sy(gy, 0), cy = (y + foot) / 2 + 12;
        game.scape.stele(g, v, s, gy);
        if (up > 0) {
            g.glow(x, foot, (s.x1 - s.x0) * 0.8f, M.alpha(0xFFFFB050, 0.5f * up), true);
            if (game.rng.next() < 0.7f) game.motes.emit(Motes.SPARK, game.rng.range(s.x0, s.x1), gy + 6, game.rng.range(-200, 200), game.rng.range(200, 620), 5, 0.4f, 0xFFFFD080);
        }
        float l = v.sx(s.x0, 0), r = v.sx(s.x1, 0);
        Mesh e = game.mesh.begin(g);
        e.line(l + 36, y + 30, l + 36, foot, 5, 3, M.alpha(0xFFFFC478, 0.75f), M.alpha(0xFFFFC478, 0.08f)); // 迎光的那条棱和檐下的金线
        e.line(r - 36, y + 30, r - 36, foot, 3, 2, M.alpha(0xFF100808, 0.7f), M.alpha(0xFF100808, 0.2f));
        e.line(l - 4, y + 3, r + 4, y + 3, 7, M.alpha(0xFFFFD890, 0.92f));
        e.line(l + 6, y + 27, r - 6, y + 27, 3, M.alpha(0xFFE0A050, 0.55f));
        e.end();
        g.glow(x, y, (r - l) * 0.55f, M.alpha(0xFFFF9A38, 0.20f), true);
        if (foot - y < 80) return;
        float glow = 0.6f + 0.4f * M.sin(game.worldTime * 3 + s.seed * 9);
        g.glow(x, cy, 52, M.alpha(0xFFFFB040, 0.30f * glow), true);
        Mesh m = game.mesh.begin(g);
        int gold = M.alpha(0xFFFFCE6A, 0.55f + 0.35f * glow);
        m.arc(x, cy, 17, 3, 0, M.TAU, false, gold);
        m.disc(x, cy, 5, gold);
        for (int i = 0; i < 8; i++) {
            float a = i * M.TAU / 8 + 0.39f;
            m.line(x + M.cos(a) * 22, cy + M.sin(a) * 22, x + M.cos(a) * 31, cy + M.sin(a) * 31, 3, 0.5f, gold, gold);
        }
        m.end();
    }

    /** 弹晶：一朵青色的晶莲，踩下去一沉，弹得老高 */
    private void spring(Gfx g, Mesh m, float x, float y, Road.Slab s) {
        float q = M.clamp(1 + s.press / 110, 0.5f, 1.4f);
        int seed = (int) (s.seed * 997);
        int[] c = Gem.TEAL;
        g.glow(x, y, 190, M.alpha(c[6], 0.9f), false);
        m.begin(g);
        for (int i = 0; i < 3; i++) { // 一圈圈往上飘的光环：告诉人这儿能弹
            float u = (game.worldTime * 0.7f + i / 3f) % 1;
            m.push();
            m.at(x, y - 20 - 150 * u, 0, 1, 0.22f);
            m.arc(0, 0, 74 - 26 * u, 6, 0, M.TAU, false, M.alpha(c[4], 0.75f * M.sin(M.PI * u)));
            m.pop();
        }
        for (int pass = 0; pass < 2; pass++) {
            for (int i = -1; i <= 1; i++) { // 底下的根
                float len = (i == 0 ? 104 : 66) * (0.9f + 0.2f * M.hash(seed + i));
                if (pass == 0) Gem.edge(m, x + i * 40, y, x + i * 28, y + len, i == 0 ? 24 : 19, false, seed + i, c[0], 3.4f);
                else Gem.crystal(m, x + i * 40, y, x + i * 28, y + len, i == 0 ? 24 : 19, false, seed + i, c);
            }
            for (int i = 0; i < 6; i++) { // 往外张开的花瓣
                int side = i % 2 == 0 ? 1 : -1, k = i / 2;
                float bx = x + side * (84 - k * 26), tx = bx + side * (34 - 9 * k) * (2 - q), ty = y - (30 + 5 * k) * q * (k == 2 ? 0.55f : 1), w = 13 - k;
                if (pass == 0) Gem.edge(m, bx, y + 8, tx, ty, w, false, seed + i * 3, c[0], 3.2f);
                else Gem.crystal(m, bx, y + 8, tx, ty, w, false, seed + i * 3, c);
            }
            float h = 13;
            if (pass == 0) plate(m, x, y, 97, h + 3, c[0], c[0], c[0]);
            else {
                plate(m, x, y, 92, h, c[5], c[4], c[3]);
                plate(m, x, y - 1, 52, h * 0.55f, c[5], c[5], c[4]);
            }
        }
        m.end();
    }

    private static final int ARC = 28;
    private final float[] ax = new float[(ARC + 1) * 4], au = new float[(ARC + 1) * 4], slash = new float[9];
    private final int[] ac = new int[(ARC + 1) * 2];
    private final short[] ai = new short[ARC * 6];

    {
        for (int i = 0; i < ARC; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, ai, i * 6, 6);
        }
        java.util.Arrays.fill(ac, 0xFFFFFFFF);
    }

    private void tint(int a, int b, float grow, float fade) {
        slash[0] = game.time % 64;
        set3(slash, 1, r(a), g(a), b(a));
        set3(slash, 4, r(b), g(b), b(b));
        slash[7] = grow;
        slash[8] = fade;
    }

    static final int CUTS = ARC + 1;

    /** 照着里外两条边铺一道刀光（各 {@link #CUTS} 个点，先旧后新，x、y 挨着放） */
    void sweep(Gfx g, float[] in, float[] out, int a, int b, float grow, float fade) {
        if (fade <= 0.01f) return;
        for (int i = 0; i <= ARC; i++) {
            ax[i * 4] = in[i * 2];
            ax[i * 4 + 1] = in[i * 2 + 1];
            ax[i * 4 + 2] = out[i * 2];
            ax[i * 4 + 3] = out[i * 2 + 1];
            au[i * 4] = au[i * 4 + 2] = i / (float) ARC;
            au[i * 4 + 1] = 0;
            au[i * 4 + 3] = 1;
        }
        tint(a, b, grow, fade);
        g.shaded(Paints.SLASH, slash, game.as.noise, null, null, ax, au, ac, (ARC + 1) * 2, ai, ARC * 6, false);
    }

    private final float[] bladeIn = new float[CUTS * 2], bladeOut = new float[CUTS * 2];

    /** 贯过去的一刀：正中在 (x,y)，朝着 an，两头各伸 len，最宽处 thick；t 是出手多久了 */
    void blade(Gfx g, float x, float y, float an, float len, float thick, float t, int a, int b) {
        float grow = M.smooth(0, 0.075f, t), fade = M.smooth(0.46f, 0.10f, t), ux = M.cos(an), uy = M.sin(an), line = M.smooth(0.30f, 0.02f, t);
        if (fade <= 0.01f) return;
        for (int i = 0; i < CUTS; i++) {
            float u = i / (CUTS - 1f) * grow, along = M.lerp(len, -len, u), bow = M.sin(M.PI * u), down = thick * 0.40f * bow;
            bladeOut[i * 2] = x + ux * along - uy * down;
            bladeOut[i * 2 + 1] = y + uy * along + ux * down;
            bladeIn[i * 2] = bladeOut[i * 2] + uy * thick * (0.2f + 1.9f * bow);
            bladeIn[i * 2 + 1] = bladeOut[i * 2 + 1] - ux * thick * (0.2f + 1.9f * bow);
        }
        sweep(g, bladeIn, bladeOut, a, b, 0.95f, fade);
        if (line < 0.02f) return;
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i + 1 < CUTS; i++) m.line(bladeOut[i * 2], bladeOut[i * 2 + 1], bladeOut[i * 2 + 2], bladeOut[i * 2 + 3], 5 * line * M.sin(M.PI * i / (CUTS - 1f)) + 0.3f, 5 * line * M.sin(M.PI * (i + 1) / (CUTS - 1f)) + 0.3f, M.alpha(0xFFFFFFFF, line), M.alpha(0xFFFFFFFF, line));
        m.end();
        g.lumen(false);
    }

    /** 一道刀光：绕 (x,y) 的椭圆从 from 扫过 sweep（画面里顺时针为正），越靠头越亮 */
    void slash(Gfx g, float x, float y, float rx, float ry, float from, float sweep, int a, int b, float grow, float fade) {
        if (fade <= 0.01f || Math.abs(sweep) < 0.05f) return;
        for (int i = 0; i <= ARC; i++) {
            float u = i / (float) ARC, t = from + sweep * u, cs = M.cos(t), sn = M.sin(t), in = 0.28f;
            ax[i * 4] = x + cs * rx * in;
            ax[i * 4 + 1] = y + sn * ry * in;
            ax[i * 4 + 2] = x + cs * rx;
            ax[i * 4 + 3] = y + sn * ry;
            au[i * 4] = au[i * 4 + 2] = u;
            au[i * 4 + 1] = 0;
            au[i * 4 + 3] = 1;
        }
        tint(a, b, grow, fade);
        g.shaded(Paints.SLASH, slash, game.as.noise, null, null, ax, au, ac, (ARC + 1) * 2, ai, ARC * 6, false);
    }

    /** 直着的一道：从 (x0,y0) 刺到 (x1,y1) */
    void streak(Gfx g, float x0, float y0, float x1, float y1, float wide, int a, int b, float fade) {
        batch.begin(g, game.as.soft, false);
        batch.line(x0, y0, x1, y1, 1, wide, a & 0xFFFFFF, M.alpha(a, fade));
        batch.line(x0, y0, x1, y1, 0.5f, wide * 0.4f, b & 0xFFFFFF, M.alpha(b, fade));
        batch.end();
        g.glow(x1, y1, wide * 3, M.alpha(a, 0.8f * fade), false);
    }

    /** 斜着看下去的一片六角 */
    private static void plate(Mesh m, float x, float y, float w, float h, int back, int left, int right) {
        m.tri(x, y, x - w * 0.6f, y - h, x + w * 0.6f, y - h, back);
        m.tri(x, y, x + w * 0.6f, y - h, x + w, y, M.mix(back, right, 0.5f));
        m.tri(x, y, x + w, y, x + w * 0.6f, y + h, right);
        m.tri(x, y, x + w * 0.6f, y + h, x - w * 0.6f, y + h, M.mix(left, right, 0.6f));
        m.tri(x, y, x - w * 0.6f, y + h, x - w, y, left);
        m.tri(x, y, x - w, y, x - w * 0.6f, y - h, M.mix(back, left, 0.5f));
    }

    /** 塌晶：一块琥珀薄板，满是裂纹；踩上去就抖，抖几下就掉 */
    private void crumb(Gfx g, Mesh m, float l, float r, float y, Road.Slab s) {
        int[] c = Gem.AMBER;
        int seed = (int) (s.seed * 997), n = 4;
        float w = (r - l) / n, shake = s.worn >= 0 ? 3.2f * M.sin(s.worn * 95) : 0, heat = s.worn >= 0 ? M.clamp(s.worn / Road.HOLD, 0, 1) : 0;
        l += shake;
        m.begin(g);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                float bx = l + (i + 0.5f) * w, len = 34 + 26 * M.hash(seed + i * 5);
                if (pass == 0) Gem.edge(m, bx, y + 8, bx + 8 * (M.hash(seed + i) - 0.5f), y + len, w * 0.36f, false, seed + i, c[0], 3.2f);
                else Gem.crystal(m, bx, y + 8, bx + 8 * (M.hash(seed + i) - 0.5f), y + len, w * 0.36f, false, seed + i, c);
            }
            if (pass == 0) m.rect(l - 5, y - 4, l + n * w + 5, y + 21, c[0]);
            else for (int i = 0; i < n; i++) {
                float a = l + i * w + 1, b = l + (i + 1) * w - 1, ka = i == 0 ? 0 : 8 * (M.hash(seed + i * 9) - 0.5f), kb = i == n - 1 ? 0 : 8 * (M.hash(seed + i * 9 + 9) - 0.5f);
                int face = M.mix(M.hash(seed + i * 3) < 0.5f ? c[2] : c[3], 0xFFFF6A30, heat * 0.7f);
                m.quad(a, y - 1, b, y - 1, b, y + 5, a, y + 5, c[5], c[5], c[4], c[4]);
                m.quad(a, y + 5, b, y + 5, b + kb, y + 18, a + ka, y + 18, M.mix(face, c[4], 0.35f), face, M.mix(face, c[1], 0.6f), face);
                m.line(a + w * 0.3f, y + 5, a + w * 0.5f, y + 17, 1.6f, 1, c[0], c[0]);
            }
        }
        m.end();
    }

    // ---------------------------------------------------------------- 伤人的

    private final Batch batch = new Batch();

    void perils(Gfx g, View v, float left, float right) {
        Mesh m = game.mesh;
        menace.over(g, v, left, right);
        for (Peril p : game.perils) if (p.live && p.kind == Peril.BOULDER) {
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0);
            if (x < left - 200 || x > right + 200) continue;
            if (p.note == 1) {
                wheel(g, v, p, x, y);
                continue;
            }
            g.glow(x, y, 118, Gem.RUBY[6], false);
            m.begin(g);
            Gem.ball(m, x, y, Peril.ROCK_R + 4, -p.x / Peril.ROCK_R, 0.5f, Gem.RUBY);
            m.end();
        }
        for (Peril p : game.perils) {
            if (!p.live) continue;
            switch (p.kind) {
                case Peril.FIRE:
                    fire(g, v, p);
                    break;
                case Peril.BEAM:
                    if (p.note == 0) ray(g, v, p, left, right);
                    else sight(g, v, p, left);
                    break;
                case Peril.SHOCK:
                    shock(g, v, m, p);
                    break;
                case Peril.PILLAR:
                    pillar(g, v, m, p);
                    break;
                case Peril.SNOW:
                    game.lords.snow(g, v, p);
                    break;
                case Peril.VEIL:
                    game.lords.veil(g, v, p);
                    break;
                case Peril.WAVE:
                    wave(g, v, p, left);
                    break;
                case Peril.MOON:
                    moon(g, v.sx(p.x, 0), v.sy(p.y, 0), Peril.MOON_R, -p.x / Peril.MOON_R);
                    break;
                default:
                    break;
            }
        }
    }

    /** 渡雷号卸下来的舵轮：带刺的铁轮贴地滚过来，刮出一路电火花 */
    private void wheel(Gfx g, View v, Peril p, float x, float y) {
        float r = Peril.ROCK_R, turn = -p.x / r;
        pool(g, v, p.x, p.y, 190, 0xC060E0FF);
        g.glow(x, y, r * 2.8f, 0x8C0A2440, false);
        g.glow(x, y, r * 2.3f, 0x902AA8E0, false);
        g.glow(x, y, r * 1.8f, 0x806AE8FF, true);
        for (int i = 2; i >= 0; i--) { // 后头拖两道残影
            Puppet d = game.puppet.begin(g, Puppet.SHIP, x + 46 * i, y, 1);
            d.outline = i == 0 ? 3 : 0;
            d.alpha = i == 0 ? 1 : 0.40f - 0.12f * i;
            float k = (r + 22) * 2 / d.width(ChiefArt.A_WHEEL);
            d.at(0, 0, turn + 0.5f * i, k, k);
            d.put(ChiefArt.A_WHEEL, 1);
            d.end();
        }
        float gy = game.road.hill(p.x);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        int tick = (int) (p.age * 20);
        for (int i = 0; i < 3; i++) { // 轮缘上的电弧跟着转
            float a0 = -turn * 0.6f + i * M.TAU / 3, a1 = a0 + 1.3f, rr = r + 24;
            m.arc(x, y, rr, 5, a0, a1, true, 0xE0E8FFFF);
            bolt(m, x + M.cos(a1) * rr, y + M.sin(a1) * rr, x + M.cos(a1 + 0.5f) * (rr + 44), y + M.sin(a1 + 0.5f) * (rr + 44), tick * 7 + i, 14, 2.6f, 0xD09AF4FF);
        }
        if (gy > Road.NONE && y + r >= v.sy(gy, 0) - 16) {
            float fy = v.sy(gy, 0);
            for (int i = 0; i < 5; i++) bolt(m, x, fy - 3, x + 50 + 40 * i, fy - 6 - 46 * M.hash(tick + i * 3), tick * 3 + i, 12, 3.4f - 0.45f * i, M.alpha(0xFF9AF4FF, 0.95f - 0.15f * i));
        }
        m.end();
        g.lumen(false);
    }

    /** 光落到地上：一摊压扁的光，离地越高越淡越散。光源跟地面有了关系，画面才分得出前后 */
    void pool(Gfx g, View v, float wx, float wy, float r, int color) {
        float gy = game.road.ground(wx, wy + 60);
        if (gy <= Road.NONE) return;
        float h = Math.max(0, wy - gy), reach = 340;
        if (h >= reach) return;
        float a = 1 - h / reach, wide = r * (0.75f + 0.8f * h / reach);
        g.save();
        g.affine(1, 0, 0, 0.17f, v.sx(wx, 0), v.sy(gy, 0) + 5);
        g.glow(0, 0, wide, M.alpha(color, a * (color >>> 24) / 255f), true);
        g.glow(0, 0, wide * 0.42f, M.alpha(M.mix(color, 0xFFFFFFFF, 0.35f), a * 0.55f * (color >>> 24) / 255f), true);
        g.restore();
    }

    /** 飞着的：火球、余烬蛾、刃波、骨矛、轮刃，都是红的；被斩回去就变成紫的 */
    /** 熔钟震出来的声环：一层套一层的弧，朝着人撞过来。还没出手的时候先把要占的那一层亮出来 */
    private void wave(Gfx g, View v, Peril p, float left) {
        if (p.age < p.wind) {
            for (Peril q : game.perils) if (q != p && q.live && q.kind == Peril.WAVE && q.age < q.wind && q.wind - q.age < p.wind - p.age) return; // 只亮最先到的那一道
            sight(g, v, p, left);
            return;
        }
        float gy = game.road.hill(p.x);
        if (gy <= Road.NONE) gy = game.footing;
        float t = p.age - p.wind, grow = M.smooth(0, 0.16f, t), fade = M.smooth(p.last * 1.5f, p.last * 1.15f, t), x = v.sx(p.x, 0), y = v.sy(gy + (p.low + p.high) / 2, 0), ry = ((p.high - p.low) / 2 + 30) * (0.4f + 0.6f * grow);
        boolean low = p.low < 30;
        int hot = low ? 0xFFFF7A28 : 0xFFFFB038, pale = 0xFFFFF0CC;
        g.glow(x + 14, y, ry * 1.9f, M.alpha(0xFFB02008, 0.58f * fade), false);
        g.glow(x, y, ry * 1.3f, M.alpha(hot, 0.46f * fade), true);
        g.glow(x + 30, v.sy(gy, 0), 110, M.alpha(0xFFFF9030, 0.40f * fade), true); // 扫过的地皮
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int e = 3; e >= 0; e--) {
            float ex = x + e * (34 + 16 * grow), k = (1 - e * 0.20f) * fade, wob = 1 + 0.05f * M.sin(p.age * 34 + e * 2);
            m.push();
            m.at(ex, y, 0, 0.46f, wob * (1 + 0.10f * e));
            m.arc(0, 0, ry, (e == 0 ? 50 : 26 - 5 * e), M.PI * 0.54f, M.PI * 1.46f, true, M.alpha(e == 0 ? hot : 0xFFE0521C, k));
            if (e == 0) m.arc(-8, 0, ry, 20, M.PI * 0.62f, M.PI * 1.38f, true, M.alpha(pale, k));
            m.pop();
        }
        m.end();
        g.lumen(false);
        if (game.rng.next() < 0.5f) game.motes.emit(Motes.SPARK, p.x, gy + game.rng.range(Math.max(4, p.low), p.high), game.rng.range(100, 500), game.rng.range(-60, 160), 4, 0.35f, 0xFFFFB050);
    }

    /** 小太阳：图本身滚着转，外头裹两层光 */
    void sun(Gfx g, float x, float y, float r, float turn, float a, int tint) {
        if (r < 3 || a < 0.02f) return;
        float half = r / TitanArt.SUN_R, cs = M.cos(turn), sn = M.sin(turn);
        g.glow(x, y, r * 2.6f, M.alpha(0xFFFF7A18, 0.34f * a), true);
        g.glow(x, y, r * 1.5f, M.alpha(0xFFFFB038, 0.42f * a), true);
        Tex t = game.puppet.sun;
        for (int i = 0; i < 4; i++) {
            float dx = (i & 1) == 0 ? -half : half, dy = i < 2 ? -half : half;
            xy[i * 2] = x + dx * cs - dy * sn;
            xy[i * 2 + 1] = y + dx * sn + dy * cs;
            uv[i * 2] = (i & 1) == 0 ? 0 : t.w;
            uv[i * 2 + 1] = i < 2 ? 0 : t.h;
            col[i] = M.alpha(tint, a);
        }
        g.tris(t, xy, uv, col, 4, QUAD, 6, 0, false);
        g.glow(x - r * 0.18f, y - r * 0.2f, r * 0.62f, M.alpha(0xFFFFF4CC, 0.55f * a), true);
    }

    /** 一条链子顺着折线铺过去，链环按走过的长度重复 */
    void chain(Gfx g, float[] p, int n, float wide, int c) {
        Tex t = game.puppet.chain;
        float u = 0, k = t.h / wide;
        for (int i = 0; i < n; i++) {
            int i0 = Math.max(0, i - 1) * 2, i1 = Math.min(n - 1, i + 1) * 2;
            float tx = p[i1] - p[i0], ty = p[i1 + 1] - p[i0 + 1], l = M.hypot(tx, ty) + 1e-4f, nx = -ty / l * wide / 2, ny = tx / l * wide / 2;
            if (i > 0) u += M.hypot(p[i * 2] - p[i * 2 - 2], p[i * 2 + 1] - p[i * 2 - 1]) * k;
            lx[i * 4] = p[i * 2] + nx;
            lx[i * 4 + 1] = p[i * 2 + 1] + ny;
            lx[i * 4 + 2] = p[i * 2] - nx;
            lx[i * 4 + 3] = p[i * 2 + 1] - ny;
            lu[i * 4] = lu[i * 4 + 2] = u;
            lu[i * 4 + 1] = 0;
            lu[i * 4 + 3] = t.h;
            lc[i * 2] = lc[i * 2 + 1] = c;
        }
        for (int i = 0; i + 1 < n; i++) {
            int o = i * 2, m = i * 6;
            li[m] = (short) o;
            li[m + 1] = (short) (o + 1);
            li[m + 2] = (short) (o + 2);
            li[m + 3] = (short) (o + 2);
            li[m + 4] = (short) (o + 1);
            li[m + 5] = (short) (o + 3);
        }
        g.tris(t, lx, lu, lc, n * 2, li, (n - 1) * 6, 0, false);
    }

    static final int LINKS = 24;
    private final float[] lx = new float[LINKS * 4], lu = new float[LINKS * 4];
    private final int[] lc = new int[LINKS * 2];
    private final short[] li = new short[LINKS * 6];

    private void fire(Gfx g, View v, Peril p) {
        float x = v.sx(p.x, 0), y = v.sy(p.y, 0), k = p.k;
        int[] c = p.back ? Gem.VIOLET : Gem.RUBY;
        int hot = p.back ? 0xFF8A5CFF : 0xFFFF5A20, pale = p.back ? 0xFFF0E8FF : 0xFFFFF0D0;
        float dir = p.back ? -1 : 1;
        Mesh m = game.mesh;
        if (p.last >= Peril.ICE) {
            game.lords.shot(g, v, p, x, y);
            return;
        }
        if (p.last == Peril.SHADE) {
            shade(g, v, p, x, y, k);
            return;
        }
        if (p.last == Peril.SUNBALL) {
            pool(g, v, p.x, p.y, 120 * k, p.back ? 0x88A070FF : 0x90FFA030);
            float r = 17 * k, age = p.age;
            sun(g, x, y, r, -age * 11 * dir, 1, p.back ? 0xFFD8C8FF : 0xFFFFFFFF);
            embers(g, x + 24 * dir, y, r, dir, k * 0.55f, p.age, p.seed, p.back ? 0xFFF0E8FF : 0xFFFFF0B0, p.back ? 0xFF8A5CFF : 0xFFFF8A20);
            return;
        }
        if (p.last == Peril.MAGMA) {
            magma(g, v, p, x, y, k);
            return;
        }
        if (p.last == Peril.CANNON) {
            cannon(g, v, p, x, y, k);
            return;
        }
        if (p.last == Peril.CROSS) {
            cross(g, v, p, x, y, k);
            return;
        }
        if (p.last == Peril.LEAF) {
            leaf(g, v, p, x, y, k);
            return;
        }
        int deep = p.back ? 0xFF3A148C : 0xFFB0181C;
        pool(g, v, p.x, p.y, 110 * k, M.alpha(hot, 0.55f));
        if (p.last == Peril.CRESCENT) {
            boolean low = p.low < 60;
            float ry = low ? 40 * k : 52 * k;
            g.glow(x + 30 * dir * k, y, 126 * k, M.alpha(deep, 0.55f), false);
            g.glow(x, y, 80 * k, M.alpha(hot, 0.24f), true);
            g.lumen(true);
            for (int e = 2; e >= 1; e--) { // 拖在后头的两道残刃，越远越暗越红
                float ex = x + dir * e * (38 + 5 * M.sin(p.age * 17 + e * 2)) * k, sw = 1 + 0.02f * e * M.sin(p.age * 26 + e);
                crescent(g, ex, y, 78 * k * sw, ry * (1 - 0.13f * e), dir, k, deep, hot, 0.8f, e == 1 ? 0.46f : 0.22f);
            }
            crescent(g, x - 5 * k * dir, y, 84 * k, ry * 1.12f, dir, k, deep, hot, 0.9f, 0.55f);
            crescent(g, x, y, 78 * k, ry, dir, k, hot, p.back ? pale : 0xFFFFD890, 1, 1);
            crescent(g, x + 3 * k * dir, y, 68 * k, ry * 0.76f, dir, k, p.back ? pale : 0xFFFFC060, 0xFFFFF4DC, 0.22f, 0.45f);
            g.lumen(false);
            embers(g, x + 20 * k * dir, y, ry * 0.9f, dir, k, p.age, p.seed, pale, hot);
            g.glow(x - 30 * k * dir, y, 26 * k, M.alpha(pale, 0.55f), true);
            return;
        }
        if (p.last == Peril.SPEAR) {
            streak(g, x + 210 * dir, y, x + 40 * dir, y, 13 * k, hot, pale, 0.8f);
            spear(g, x + 20 * dir, y, 60 * k * dir, 0, 1);
            return;
        }
        if (p.last == Peril.CHAKRAM) {
            g.glow(x, y, 116 * k, M.alpha(deep, 0.5f), false);
            streak(g, x + 170 * dir, y, x, y, 20 * k, hot, hot, 0.55f);
            g.glow(x, y, 74 * k, M.alpha(hot, 0.6f), false);
            g.glow(x, y, 44 * k, M.alpha(hot, 0.5f), true);
            g.lumen(true);
            m.begin(g);
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 6; i++) {
                float a = p.age * -13 * dir + i * M.TAU / 6, r = 38 * k, b = a + 0.5f;
                if (pass == 0) Gem.edge(m, x + M.cos(b) * 9 * k, y + M.sin(b) * 9 * k, x + M.cos(a) * r, y + M.sin(a) * r, 8 * k, false, i, c[0], 3);
                else Gem.crystal(m, x + M.cos(b) * 9 * k, y + M.sin(b) * 9 * k, x + M.cos(a) * r, y + M.sin(a) * r, 8 * k, false, i, c);
            }
            Gem.ball(m, x, y, 12 * k, p.age * -13 * dir, 0.4f, c);
            m.end();
            g.lumen(false);
            g.glow(x, y, 16 * k, M.alpha(pale, 0.85f), true);
            return;
        }
        if (p.last == Peril.EMBERMOTH) { // 一大两小，扇着翅
            g.glow(x, y, 108 * k, M.alpha(deep, 0.5f), false);
            g.glow(x, y, 70 * k, M.alpha(hot, 0.55f), false);
            g.lumen(true);
            m.begin(g);
            for (int i = 2; i >= 0; i--) {
                float q = i == 0 ? k : k * 0.52f, px = x + dir * i * 52 * k * 0.8f, py = y + (i == 0 ? 0 : (i == 1 ? -15 : 13) * k) + 5 * M.sin(p.age * 9 + i * 2), f = M.sin(p.age * 24 + i * 2) * 0.5f + 0.5f;
                for (int pass = 0; pass < 2; pass++) for (int s = -1; s <= 1; s += 2) {
                    float o = pass == 0 ? 3 : 0, up = s * (0.35f + 0.75f * f);
                    int in = pass == 0 ? c[0] : pale, out = pass == 0 ? c[0] : s < 0 ? c[4] : c[3], low = pass == 0 ? c[0] : c[2];
                    m.quad(px - 12 * q * dir - o * dir, py, px - 2 * q * dir, py + (up * 27 * q + s * o), px + 25 * q * dir + o * dir, py + up * 34 * q + s * o, px + 11 * q * dir, py, in, out, out, in);
                    m.quad(px + 3 * q * dir, py, px + 14 * q * dir, py + up * 21 * q + s * o, px + 33 * q * dir + o * dir, py + up * 15 * q + s * o, px + 15 * q * dir, py, in, low, low, in);
                }
                m.line(px - 15 * q * dir, py, px + 17 * q * dir, py, 5 * q, 2 * q, pale, c[4]);
            }
            m.end();
            g.lumen(false);
            embers(g, x + 40 * dir * k, y, 20 * k, dir, k, p.age, p.seed, pale, hot);
            g.glow(x - 6 * dir * k, y, 20 * k, M.alpha(pale, 0.7f), true);
            return;
        }
        k *= 0.92f + 0.08f * M.sin(p.age * 40);
        g.glow(x + 26 * dir * k, y, 104 * k, M.alpha(deep, 0.60f), false);
        g.lumen(true);
        batch.begin(g, game.as.soft, false);
        float len = 120 * k;
        for (int i = 0; i < 5; i++) {
            float s = (i - 2) * 6.5f * k, w = 2.5f * M.sin(p.age * 30 + i * 2);
            int a = i == 2 ? M.alpha(pale, 0.94f) : M.alpha(hot, 0.82f);
            batch.line(x, y + s, x + dir * len * (1 - 0.2f * Math.abs(i - 2)), y + s * 0.3f + w, 8 * k, 0.4f, a, a & 0xFFFFFF);
        }
        batch.end();
        g.glow(x, y, 62 * k, M.alpha(hot, 0.56f), false);
        g.glow(x, y, 46 * k, M.alpha(hot, 0.42f), true);
        m.begin(g);
        Gem.ball(m, x, y, 19 * k, p.age * -8 * dir, p.age * 5, c);
        m.end();
        g.lumen(false);
        embers(g, x, y, 24 * k, dir, k, p.age, p.seed, pale, hot);
        g.glow(x - 4, y - 4, 17 * k, M.alpha(pale, 0.9f), true);
    }

    /** 熔钟吐出的熔团：黑壳裂着缝，里头是白热的铁水，一路往下滴；斩回去就冷成紫的 */
    private void magma(Gfx g, View v, Peril p, float x, float y, float k) {
        float dir = p.back ? -1 : 1, age = p.age;
        int crust = p.back ? 0xFF1C0C40 : 0xFF3A0802, melt = p.back ? 0xFF9A68FF : 0xFFF2480A;
        int core = p.back ? 0xFFF0E8FF : 0xFFFFC840, glow = p.back ? 0xFF7A48FF : 0xFFFF7A18;
        pool(g, v, p.x, p.y, 130 * k, M.alpha(glow, 0.62f));
        g.glow(x + 30 * dir * k, y, 112 * k, p.back ? 0x9A2A0C70 : 0x9A8A1804, false);
        g.glow(x, y, 58 * k, M.alpha(glow, 0.34f), true);
        g.lumen(true);
        batch.begin(g, game.as.soft, false); // 尾焰
        for (int i = 0; i < 5; i++) {
            float s = (i - 2) * 8f * k, w = 5 * M.sin(age * 21 + i * 2.4f) * k, len = (128 - 24 * Math.abs(i - 2)) * k;
            int a = M.alpha(i == 2 ? core : melt, 0.85f);
            batch.line(x, y + s, x + dir * len, y + s * 0.4f + w - 6 * k, 11 * k, 0.4f, a, a & 0xFFFFFF);
        }
        batch.end();
        Mesh m = game.mesh;
        g.lumen(false);
        m.begin(g);
        for (int i = 0; i < 3; i++) { // 甩在后头的铁水珠，越落越低
            float q = (age * 2.6f + i / 3f) % 1, dx = x + dir * (24 + 108 * q) * k, dy = y + (8 + 44 * q * q) * k, r = 6.5f * (1 - q) * k + 1.5f;
            m.disc(dx, dy, r, melt);
            m.disc(dx - dir, dy - 1, r * 0.5f, core);
        }
        float turn = -age * 5 * dir, rx = 0, ry = 0, cx = 0, cy = 0; // 头圆尾长的一坨，外头结着黑壳
        for (int i = 0; i <= 20; i++) {
            float a = (i % 20) * M.TAU / 20, back = Math.max(0, M.cos(a) * dir);
            float r = 21 * k * (1 + 0.12f * M.sin((i % 20) * 2.2f + age * 19) + 0.07f * M.sin((i % 20) * 4.4f - age * 27) + 0.75f * back * back * back * back);
            float px = x + M.cos(a) * r, py = y + M.sin(a) * r, qx = x + M.cos(a) * r * 0.62f, qy = y + M.sin(a) * r * 0.62f;
            if (i > 0) {
                m.quad(rx, ry, px, py, qx, qy, cx, cy, crust, crust, melt, melt);
                m.quad(x, y, cx, cy, qx, qy, x, y, melt, crust, crust, melt);
                m.line(rx, ry, px, py, 1.8f * k, 1.8f * k, melt, melt); // 烧红的外沿
            }
            rx = px;
            ry = py;
            cx = qx;
            cy = qy;
        }
        m.end();
        g.lumen(true); // 只有裂缝和芯子发光
        m.begin(g);
        float ox = x - 4 * dir * k, oy = y + 2 * k;
        for (int i = 0; i < 4; i++) { // 裂缝里透出铁水：长短不一，从偏心处裂开
            float a = turn + i * M.TAU / 4 + 0.7f * M.sin(i * 2.6f), b = a + (i % 2 == 0 ? 0.55f : -0.48f), far = 14 + 7 * M.sin(i * 1.9f + 1);
            float mx = ox + M.cos(a) * far * 0.55f * k, my = oy + M.sin(a) * far * 0.55f * k;
            m.line(ox, oy, mx, my, 4.4f * k, 2.6f * k, core, core);
            m.line(mx, my, ox + M.cos(b) * far * k, oy + M.sin(b) * far * k, 2.6f * k, 0.8f, core, melt);
        }
        m.disc(ox, oy, 5.5f * k, core);
        m.end();
        g.lumen(false);
        embers(g, x + 20 * dir * k, y, 24 * k, dir, k, age, p.seed, core, glow);
        g.glow(x - 2 * dir * k, y - 1, 11 * k, M.alpha(core, 0.45f), true);
    }

    /** 幽影掷出来的蚀球：黑芯紫焰，拖一条长尾；斩回去就掉个头 */
    private void shade(Gfx g, View v, Peril p, float x, float y, float k) {
        float dir = p.back ? -1 : 1, beat = 1 + 0.07f * M.sin(p.age * 23);
        pool(g, v, p.x, p.y, 110 * k, 0x8A8A4CFF);
        g.glow(x + 22 * dir, y, 92 * k, M.alpha(0xFF2A0860, 0.62f), false);
        g.glow(x, y, 64 * k * beat, M.alpha(p.back ? 0xFFC8B0FF : 0xFF8A3CFF, 0.55f), true);
        g.lumen(true);
        Puppet d = game.puppet.begin(g, Puppet.WRAITH, x, y, 196 * k);
        d.at(0, 0, 0, dir, 1);
        float age = p.age;
        d.grid(MobArt.W_ORB, 12, 4, q -> q[1] += 0.10f * Math.max(0, q[0]) * M.sin(age * 19 - q[0] * 9));
        d.end();
        g.lumen(false);
        g.glow(x - 6 * dir, y - 7, 11 * k, M.alpha(0xFFF0E4FF, 0.9f), true);
        embers(g, x + 10 * dir, y, 22 * k, dir, k, p.age, p.seed, 0xFFE8D8FF, 0xFF8A3CFF);
    }

    /** 渡雷号的炮弹：一颗铸铁弹裹着青白的电，拖着硝烟；斩回去就烧成紫的 */
    private void cannon(Gfx g, View v, Peril p, float x, float y, float k) {
        float dir = p.back ? -1 : 1, age = p.age;
        int arc = p.back ? 0xFFB48CFF : 0xFF6AE8FF, pale = p.back ? 0xFFF4ECFF : 0xFFE8FFFF;
        pool(g, v, p.x, p.y, 115 * k, M.alpha(arc, 0.55f));
        for (int i = 4; i >= 1; i--) g.glow(x + dir * (20 + 30 * i) * k + 5 * M.sin(age * 13 + i), y + 6 * M.sin(age * 9 + i * 2) * k, (30 - 3 * i) * k, M.alpha(p.back ? 0xFF2A1458 : 0xFF232838, 0.62f - 0.11f * i), false);
        g.glow(x, y, 88 * k, M.alpha(arc, 0.34f), true);
        g.glow(x, y, 46 * k, M.alpha(arc, 0.45f), true);
        float r = 24 * k, turn = -age * 6 * dir;
        Mesh m = game.mesh.begin(g);
        m.disc(x, y, r + 4.5f, M.alpha(arc, 0.85f));
        m.disc(x, y, r + 2.5f, 0xFF10131C);
        m.disc(x, y, r, 0xFF3A4152);
        m.disc(x - 4 * k, y - 5 * k, r * 0.55f, 0xFF66708A);
        m.disc(x - 6 * k, y - 7 * k, r * 0.2f, pale);
        for (int i = 0; i < 3; i++) m.arc(x, y, r * 0.95f, 3.4f, turn + i * M.TAU / 3, turn + i * M.TAU / 3 + 0.7f, true, M.alpha(arc, 0.9f));
        m.end();
        g.lumen(true);
        m.begin(g);
        for (int i = 0; i < 3; i++) bolt(m, x + M.cos(turn + i * 2.1f) * r, y + M.sin(turn + i * 2.1f) * r, x + dir * (40 + 26 * i) * k, y + (i - 1) * 24 * k, (int) (age * 22) * 5 + i + (int) (p.seed * 50), 9 * k, 2.4f * k, M.alpha(arc, 0.85f));
        m.end();
        g.lumen(false);
        embers(g, x + 16 * dir * k, y, 18 * k, dir, k * 0.8f, age, p.seed, pale, arc);
    }

    /** 偶师甩过来的十字提架：转着飞，身后拖着两道红丝 */
    private void cross(Gfx g, View v, Peril p, float x, float y, float k) {
        float dir = p.back ? -1 : 1, age = p.age, turn = age * 17 * dir;
        int silk = p.back ? 0xFF9A6CFF : 0xFFFF4A80, pale = 0xFFF8E8FF;
        pool(g, v, p.x, p.y, 120 * k, M.alpha(silk, 0.55f));
        g.glow(x, y, 56 * k, M.alpha(p.back ? 0xFF2A0C70 : 0xFF5A0A2C, 0.7f), false);
        g.glow(x, y, 46 * k, M.alpha(silk, 0.30f), true);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int s = -1; s <= 1; s += 2) { // 两根拖在后头的丝，随着转劲打旋
            float px = x, py = y;
            for (int i = 1; i <= 10; i++) {
                float q = i / 10f, nx = x + dir * 190 * q * k, ny = y + s * M.sin(age * 17 - q * 6) * 24 * k * (1 - 0.5f * q);
                int c = M.alpha(silk, 0.8f * (1 - q)), d = M.alpha(silk, 0.8f * Math.max(0, 0.9f - q));
                m.line(px, py, nx, ny, 3.4f * (1 - q) + 0.6f, 3.4f * (1 - q) + 0.4f, c, d);
                px = nx;
                py = ny;
            }
        }
        for (int i = 0; i < 2; i++) m.arc(x, y, 40 * k, 6 * k, turn + i * M.PI, turn + i * M.PI + 1.9f, true, M.alpha(pale, 0.55f));
        m.end();
        g.lumen(false);
        for (int i = 3; i >= 0; i--) { // 转得快，后头拖三道残影
            Puppet d = game.puppet.begin(g, Puppet.PUPPETEER, x + dir * 34 * i * k, y, 25 * k * (1 - 0.07f * i));
            d.outline = i == 0 ? 2 : 0;
            d.alpha = i == 0 ? 1 : 0.42f - 0.1f * i;
            d.at(0, 0, turn - 0.75f * i * dir);
            d.at(0, -d.height(ChiefArt.P_CROSS) * 0.21f, 0);
            d.put(ChiefArt.P_CROSS, 1);
            d.end();
        }
        g.glow(x, y, 15 * k, M.alpha(pale, 0.9f), true);
    }

    /** 抄经者弹出来的书页：一张折过的羊皮纸，边上是刃，带着墨尾；斩回去墨色发紫 */
    private void leaf(Gfx g, View v, Peril p, float x, float y, float k) {
        float dir = p.back ? -1 : 1, age = p.age, turn = 0.35f * M.sin(age * 11) - 0.12f * dir;
        int ink = p.back ? 0xFF4A1C8C : 0xFF0C2420, glow = p.back ? 0xFFB48CFF : 0xFF5AF0C8;
        k *= 1.5f; // 画得比碰得着的大一圈
        pool(g, v, p.x, p.y, 105 * k, M.alpha(glow, 0.5f));
        g.glow(x + 70 * dir * k, y, 96 * k, M.alpha(ink, 0.6f), false);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 5; i++) { // 墨尾：几道甩开的笔锋，越往后越散
            float off = (i - 2) * 9 * k, px = x + dir * 8 * k, py = y + off * 0.5f;
            for (int seg = 1; seg <= 7; seg++) {
                float q = seg / 7f, ax = x + dir * (8 + (130 + 24 * (i % 2)) * q) * k, ay = y + off * (0.5f + 0.7f * q) + M.sin(age * 15 - q * 7 + i) * 10 * q * k;
                float w0 = 9 * (1 - (seg - 1) / 7f) * k, w1 = 9 * (1 - q) * k + 0.4f;
                m.line(px, py, ax, ay, w0, w1, M.alpha(ink, 0.95f * (1 - 0.6f * q)), M.alpha(ink, 0.95f * (1 - q)));
                if (i % 2 == 0) m.line(px, py - w0 * 0.4f, ax, ay - w1 * 0.4f, 1.8f, 1.8f, M.alpha(glow, 0.8f * (1 - q)), M.alpha(glow, 0.8f * (1 - q)));
                px = ax;
                py = ay;
            }
            m.disc(px + dir * 14 * k, py + off * 0.4f, (3.6f - Math.abs(i - 2)) * k, M.alpha(ink, 0.8f));
        }
        m.end();
        g.glow(x, y, 62 * k, M.alpha(glow, 0.55f), true);
        m.begin(g);
        for (int i = 0; i < 2; i++) { // 两张小页绕着大页打转
            float q = age * 9 + i * M.PI;
            sheet(m, x + 30 * k * M.cos(q) * dir, y + 34 * k * M.sin(q), q * 1.3f, dir, 0.3f + 0.7f * Math.abs(M.cos(age * 17 + i * 2)), 0.42f * k, ink, glow);
        }
        sheet(m, x, y, turn, dir, 0.55f + 0.45f * Math.abs(M.cos(age * 13)), k, ink, glow);
        m.end();
        g.glow(x - 33 * dir * k, y, 13 * k, M.alpha(0xFFF4FFF8, 0.95f), true);
    }

    /** 一张折成刀形的书页 */
    private void sheet(Mesh m, float x, float y, float turn, float dir, float flip, float k, int ink, int glow) {
        m.push();
        m.at(x, y, turn, dir, flip);
        m.tri(-42 * k, 0, -2 * k, -27 * k, 36 * k, -20 * k, ink);
        m.tri(-42 * k, 0, 36 * k, -20 * k, 32 * k, 22 * k, ink);
        m.quad(-33 * k, 0, -2 * k, -21 * k, 28 * k, -15 * k, -2 * k, -3 * k, 0xFFF4FFF8, 0xFFE8E0C8, 0xFFBEB49A, 0xFFDCD3BC);
        m.quad(-33 * k, 0, -2 * k, -3 * k, 28 * k, -15 * k, 25 * k, 16 * k, 0xFFF4FFF8, 0xFFC8BEA4, 0xFF9C927C, 0xFFB4AA90);
        m.line(-42 * k, 0, -2 * k, -27 * k, 2.6f, 2.6f, 0xFFFFFFFF, glow);
        m.line(-42 * k, 0, 32 * k, 22 * k, 2.6f, 2.6f, 0xFFFFFFFF, glow);
        for (int i = 0; i < 3; i++) m.line((-12 + i * 4) * k, (-12 + i * 9) * k, (17 + i * 2) * k, (-11 + i * 9) * k, 2.4f * k, ink);
        m.pop();
    }

    /** 一道曲里拐弯的电：从头到尾分五段，中间抖开 */
    void bolt(Mesh m, float x0, float y0, float x1, float y1, int seed, float jag, float wide, int color) {
        float dx = x1 - x0, dy = y1 - y0, d = M.hypot(dx, dy) + 1e-3f, nx = -dy / d, ny = dx / d, px = x0, py = y0;
        for (int i = 1; i <= 5; i++) {
            float q = i / 5f, s = i == 5 ? 0 : (M.hash(seed * 7 + i) * 2 - 1) * jag, qx = x0 + dx * q + nx * s, qy = y0 + dy * q + ny * s;
            m.line(px, py, qx, qy, wide * (1 - 0.6f * q + 0.2f), wide * (1 - 0.6f * q), color, color);
            px = qx;
            py = qy;
        }
    }

    private void crescent(Gfx g, float x, float y, float rx, float ry, float dir, float k, int a, int b, float grow, float fade) {
        slash(g, x + 46 * k * dir, y, rx, ry, dir > 0 ? M.PI * 0.52f : -M.PI * 0.48f, M.PI * 0.62f, a, b, grow, fade);
        slash(g, x + 46 * k * dir, y, rx, ry, dir > 0 ? M.PI * 1.48f : M.PI * 0.48f, -M.PI * 0.62f, a, b, grow, fade);
    }

    /** 火焰后头甩出来的火星：按飞了多久推算位置，不占粒子槽 */
    private void embers(Gfx g, float x, float y, float spread, float dir, float k, float age, float seed, int pale, int hot) {
        for (int i = 0; i < 9; i++) {
            float life = (age * (1.7f + 0.9f * M.hash(i * 7 + 3)) + M.hash(i * 13 + (int) (seed * 97))) % 1, lane = M.hash(i * 31 + 5) * 2 - 1;
            float ex = x + dir * (18 + life * (150 + 90 * M.hash(i))) * k, ey = y + lane * spread * (0.6f + 0.7f * life) - 16 * life * life * k;
            g.glow(ex, ey, (3 + 7 * (1 - life) * M.hash(i * 5 + 1)) * k, M.alpha(M.mix(pale, hot, Math.min(1, life * 1.6f)), 1 - life), true);
        }
    }

    /** 一根两头尖的长晶，尖朝左；l 是半长，负的朝右 */
    void spear(Gfx g, float x, float y, float l, float lean, float show) {
        Mesh m = game.mesh;
        float dy = M.sin(lean) * l;
        int[] c = l < 0 ? Gem.VIOLET : Gem.RUBY;
        g.glow(x, y, Math.abs(l) * 1.1f, M.alpha(c[6], 0.9f * show), false);
        m.begin(g);
        m.fade = show;
        Gem.edge(m, x + l, y + dy, x - l, y - dy, 11, true, 3, c[0], 3);
        Gem.crystal(m, x + l, y + dy, x - l, y - dy, 11, true, 3, c);
        m.end();
    }

    /** 滚过来的血月 */
    void moon(Gfx g, float x, float y, float r, float turn) {
        if (r < 3) return;
        g.glow(x, y, r * 2.3f, 0x709A0E22, false);
        g.glow(x, y, r * 1.6f, Gem.RUBY[6], true);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        Gem.moon(m, x, y, r, turn, Gem.RUBY);
        m.end();
        g.lumen(false);
    }

    /** 整个身子扑过来之前，先把要走的那条道亮出来 */
    void lane(Gfx g, View v, float from, int to, float u) {
        float gy = game.road.ground(game.hero.x, game.hero.y + 300), mid = Titan.level(to), half = to == Mob.LOW ? 34 : 50;
        if (gy <= Road.NONE) gy = game.footing;
        band(g, v, gy + Math.max(0, mid - half), gy + mid + half, game.hero.x - 170, from - 40, to, u, 0);
    }

    private static final int LOW_HUE = 0xFFFF9A3C, HIGH_HUE = 0xFFFF4A86;

    /** 要出事的那一层：越近越亮，最后关头闪起来。sharp 是只剩那一声预备的工夫走了几成 */
    private void band(Gfx g, View v, float y0, float y1, float x0, float x1, int to, float u, float sharp) {
        float a = M.smooth(0, 0.18f, u) * (0.35f + 0.45f * u) + (sharp > 0 ? 0.28f * (0.5f + 0.5f * M.sin(game.time * 46)) : 0), l = v.sx(x0, 0), r = v.sx(x1, 0), t = v.sy(y1, 0), b = v.sy(y0, 0), mid = M.lerp(l, r, 0.42f);
        int c = to == Mob.HIGH ? HIGH_HUE : LOW_HUE, f = M.alpha(c, 0.58f * a), n = c & 0xFFFFFF;
        Mesh m = game.mesh.begin(g);
        m.quad(l, t, mid, t, mid, b, l, b, n, f, f, n);
        m.quad(mid, t, r, t, r, b, mid, b, f, n, n, f);
        for (int k = 0; k < 2; k++) { // 两条边：靠安全那边的一条亮
            float y = k == 0 ? t : b;
            boolean safe = to == Mob.HIGH ? k == 1 : k == 0;
            if (!safe && to != Mob.HIGH) continue;
            float w = safe ? 5.5f + 4 * sharp : 2;
            int e = M.alpha(M.mix(c, 0xFFFFFFFF, 0.45f + 0.5f * sharp), Math.min(1, a * (safe ? 1.8f : 0.8f)));
            m.line(mid, y, l, y, w, 0.5f, e, e & 0xFFFFFF);
            m.line(mid, y, r, y, w, 0.5f, e, e & 0xFFFFFF);
        }
        for (int i = 0; i < 5; i++) { // 往左流的箭头：东西从右边来
            float q = (i / 5f + 1 - game.worldTime * 1.3f % 1) % 1, px = M.lerp(l, r, q), py = (t + b) / 2, h = Math.min(20, (b - t) * 0.3f), k = 0.95f * a * M.sin(M.PI * q);
            int e = M.alpha(0xFFFFE8D0, k);
            m.line(px, py, px + h, py - h, 6, 2, e, e);
            m.line(px, py, px + h, py + h, 6, 2, e, e);
        }
        m.end();
    }

    private static final float SHOWN = 1.25f;

    /** 兵器、手、尾巴要扫过哪一层，先把那一层亮出来 */
    private void sight(Gfx g, View v, Peril p, float left) {
        float u = 1 - (p.wind - p.age) / Math.min(SHOWN, p.wind);
        if (p.age > p.wind || u <= 0) return;
        float gy = game.road.ground(game.hero.x, game.hero.y + 300);
        if (gy <= Road.NONE) gy = game.footing;
        band(g, v, gy + Math.max(0, p.low), gy + p.high, game.hero.x - 170, game.hero.x + 520, p.low > 0 ? Mob.HIGH : p.high > 100 ? Mob.TALL : Mob.LOW, u, M.smooth(p.wind - Skim.READY, p.wind, p.age));
    }

    /** 横着扫过整条路的光 */
    private void ray(Gfx g, View v, Peril p, float left, float right) {
        float gy = game.road.ground(game.hero.x, game.hero.y + 300);
        if (gy <= Road.NONE) gy = game.footing;
        float u = p.age / p.wind, mid = p.low < 20 ? 24 : 128, src = game.titan.live ? v.sx(game.titan.x + game.titan.muzzleX(), 0) : right, sy = v.sy(game.titan.y + game.titan.muzzleY(), 0), y = v.sy(gy + mid, 0);
        if (u < 1) {
            batch.begin(g, game.as.soft, false);
            float a = M.smooth(0, 0.15f, u) * (0.4f + 0.6f * u) * (0.8f + 0.2f * M.sin(p.age * 50)), end = Math.min(right, src - 60);
            int c = M.alpha(0xFFFF4424, a), w = M.alpha(0xFFFFF2E0, a);
            batch.line(left, y, end, y, 2 + 5 * u, 2 + 5 * u, M.alpha(c, 0.5f), c);
            batch.line(left, y, end, y, 1, 1 + u, M.alpha(w, 0.6f), w);
            batch.line(end, y, src, sy, 2 + 5 * u, 5, c, c);
            batch.end();
            sight(g, v, p, left);
            g.glow(src, sy, 50 + 90 * u, M.alpha(0xD0FF6A24, u), false);
            g.glow(src, sy, 14 + 26 * u, M.alpha(0xFFFFF6E0, u), false);
            return;
        }
        float t = p.age - p.wind, grow = M.smooth(0, 0.05f, t) * M.smooth(p.last + 0.22f, p.last - 0.02f, t), half = 62;
        float len = src - left + 20;
        beam[0] = game.time;
        set3(beam, 1, 1.0f, 0.30f, 0.10f);
        set3(beam, 4, 1.0f, 0.93f, 0.78f);
        beam[7] = len;
        beam[8] = grow;
        quad(left, y - half, src + 20, y + half, 0, -1, len, 1, 0xFFFFFFFF);
        g.glow(src, sy, 150 * grow + 20, 0xD0FF7A2A, false);
        g.shaded(Paints.BEAM, beam, game.as.noise, null, null, xy, uv, col, 4, QUAD, 6, false);
        g.glow(src, sy, 60 * grow, 0xFFFFF8E8, false);
        if (t < p.last) for (int i = 0; i < 2; i++) game.motes.emit(Motes.SPARK, game.hero.x + game.width * (game.rng.next() - 0.3f), gy + mid + game.rng.range(-30, 30), game.rng.range(-900, -300), game.rng.range(-200, 300), 3, 0.35f, 0xFFFFC070);
    }

    static void set3(float[] u, int o, float a, float b, float c) {
        u[o] = a;
        u[o + 1] = b;
        u[o + 2] = c;
    }

    private void quad(float l, float t, float r, float b, float u0, float v0, float u1, float v1, int c) {
        for (int i = 0; i < 4; i++) {
            xy[i * 2] = (i & 1) == 0 ? l : r;
            xy[i * 2 + 1] = i < 2 ? t : b;
            uv[i * 2] = (i & 1) == 0 ? u0 : u1;
            uv[i * 2 + 1] = i < 2 ? v0 : v1;
            col[i] = c;
        }
    }

    /** 贴地滚过来的震波：一排石牙接连顶破地皮 */
    private void shock(Gfx g, View v, Mesh m, Peril p) {
        if (p.age < p.wind) { // 落点：地皮拱起来，冒着红光；要是得翻过去的，把有多高也亮出来
            float u = p.age / p.wind, px = v.sx(p.x, 0), py = v.sy(ground(p.x), 0), a = M.smooth(0, 0.2f, u) * (0.5f + 0.5f * u), sharp = M.smooth(p.wind - Skim.READY, p.wind, p.age);
            g.glow(px + 20, py - 10, 60 + 60 * u, M.alpha(Gem.RUBY[6], a), false);
            m.begin(g);
            m.push();
            m.at(px + 20, py, 0, 1, 0.24f);
            m.arc(0, 0, 130 - 60 * u, 7, 0, M.TAU, false, M.alpha(0xFFFF5A3A, a));
            m.arc(0, 0, 58, 5 + 4 * sharp, 0, M.TAU, false, M.alpha(0xFFFFE0B0, a));
            m.pop();
            if (p.k > 2) {
                float top = py - 62 * p.k * M.smooth(0.05f, 0.5f, u);
                int c = M.alpha(LOW_HUE, 0.30f * a), n = c & 0xFFFFFF, e = M.alpha(0xFFFFE0B0, a);
                m.quad(px - 34, top, px + 90, top, px + 90, py, px - 34, py, n, n, c, c);
                m.line(px - 34, py, px - 34, top, 2, 3, n, e);
                m.line(px + 90, py, px + 90, top, 2, 3, n, e);
                m.line(px - 44, top, px + 100, top, 4 + 3 * sharp, 4 + 3 * sharp, e, e);
            }
            m.end();
            return;
        }
        float x = v.sx(p.x, 0), t = p.age - p.wind;
        if (p.low > 0) {
            game.lords.surge(g, v, p, t);
            return;
        }
        g.glow(x + 10, v.sy(ground(p.x), 0) - 20, 90, 0x80FF5A1C, false);
        m.begin(g);
        boolean tall = p.k > 2;
        for (int pass = 0; pass < 2; pass++) for (int i = tall ? 6 : 8; i >= 0; i--) {
            float step = tall ? 38 : 27, wx = p.x + i * step, u = M.clamp(1 - i / (tall ? 6.5f : 8.5f), 0, 1), rise = i == 0 && !tall ? 0.8f : u, gy = game.road.hill(wx);
            if (gy <= Road.NONE || i * step > t * 900) continue;
            int seed = (int) (wx / step);
            float h = (62 + 14 * M.hash(seed * 3)) * p.k * rise * M.smooth(0, 0.08f, t - i * step / 900 + 0.02f), sx = v.sx(wx, 0), sy = v.sy(gy, 0) + 10, tip = sx - h * (tall ? 0.12f : 0.32f) - 8 * M.hash(seed), w = (tall ? 20 : 11) * (0.6f + 0.4f * u);
            if (h < 8) continue;
            if (pass == 0) Gem.edge(m, sx, sy, tip, sy - h, w, false, seed, Gem.RUBY[0], 3.2f);
            else Gem.crystal(m, sx, sy, tip, sy - h, w, false, seed, Gem.RUBY);
        }
        m.end();
        if (game.rng.next() < 0.7f) game.motes.emit(Motes.CHIP, p.x, ground(p.x) + 20, game.rng.range(-100, 300), game.rng.range(200, 620), 7, 0.6f, 0xFF3A2C38);
    }

    private float ground(float x) {
        float g = game.road.hill(x);
        return g > Road.NONE ? g : game.footing;
    }

    private void pillar(Gfx g, View v, Mesh m, Peril p) {
        if (p.note == 3) {
            thunder(g, v, m, p);
            return;
        }
        if (p.note >= 4) {
            game.lords.sprout(g, v, p);
            return;
        }
        float gy = ground(p.x), x = v.sx(p.x, 0), y = v.sy(gy, 0), u = p.age / p.wind;
        if (u < 1) {
            float a = M.smooth(0, 0.2f, u) * (0.5f + 0.5f * u);
            m.begin(g);
            m.push();
            m.at(x, y, 0, 1, 0.22f);
            m.arc(0, 0, 120 - 74 * u, 7, 0, M.TAU, false, M.alpha(0xFFFF5A2A, a));
            m.arc(0, 0, 46, 5, 0, M.TAU, false, M.alpha(0xFFFFD8A0, a));
            m.pop();
            if (p.note != 2) m.quad(x - 3 - 10 * u, y - 900, x + 3 + 10 * u, y - 900, x + 2, y, x - 2, y, 0x00FF6A2A, 0x00FF6A2A, M.alpha(0xC0FF7A3A, a), M.alpha(0xC0FF7A3A, a));
            if (p.note == 1) { // 一片刃悬在老高的地方，最后一瞬砸下来
                float left = p.wind - p.age, fall = M.smooth(0.16f, 0, left), top = M.lerp(y - 760, y - 250, fall * fall), show = M.smooth(1.0f, 0.75f, left);
                m.fade = show;
                Gem.edge(m, x, top - 250, x, top + 60, 26, true, 5, Gem.RUBY[0], 3.4f);
                Gem.crystal(m, x, top - 250, x, top + 60, 26, true, 5, Gem.RUBY);
                m.fade = 1;
            }
            m.end();
            return;
        }
        float t = p.age - p.wind, k = M.smooth(0, 0.03f, t) * M.smooth(0.34f, 0.12f, t);
        if (p.note == 1 && t < 0.5f) {
            float sink = 230 * M.smooth(0.12f, 0.5f, t);
            m.begin(g);
            Gem.edge(m, x, y - 300 + sink, x, y + 30 + sink, 26, true, 5, Gem.RUBY[0], 3.4f);
            Gem.crystal(m, x, y - 300 + sink, x, y + 30 + sink, 26, true, 5, Gem.RUBY);
            m.end();
        }
        if (k > 0.01f && p.note == 0) {
            float len = 1300;
            beam[0] = game.time;
            set3(beam, 1, 1.0f, 0.34f, 0.12f);
            set3(beam, 4, 1.0f, 0.94f, 0.80f);
            beam[7] = len;
            beam[8] = k;
            for (int i = 0; i < 4; i++) { // 竖着放
                xy[i * 2] = x + ((i & 1) == 0 ? -66 : 66);
                xy[i * 2 + 1] = i < 2 ? y - len + 60 : y + 40;
                uv[i * 2] = i < 2 ? 0 : len;
                uv[i * 2 + 1] = (i & 1) == 0 ? -1 : 1;
                col[i] = 0xFFFFFFFF;
            }
            g.shaded(Paints.BEAM, beam, game.as.noise, null, null, xy, uv, col, 4, QUAD, 6, false);
        }
        float burn = M.smooth(0, 0.1f, t) * M.smooth(p.last + 0.3f, p.last, t); // 地上留下一丛红晶
        g.glow(x, y - 30, 110 * burn, Gem.RUBY[6], false);
        if (burn > 0.05f) grow(g, m, x, y, 0, (int) (p.seed * 997), burn);
    }

    /** 落雷：先是地上一圈青光、天上漏下几丝细电，劈下来是一根白芯的粗雷，再留一地电火花 */
    private void thunder(Gfx g, View v, Mesh m, Peril p) {
        float gy = ground(p.x), x = v.sx(p.x, 0), y = v.sy(gy, 0), u = p.age / p.wind, top = -40;
        int seed = (int) (p.seed * 977);
        if (u < 1) {
            float a = M.smooth(0, 0.2f, u) * (0.5f + 0.5f * u), sharp = M.smooth(p.wind - Skim.READY, p.wind, p.age);
            g.glow(x, y - 6, 56 + 40 * u, M.alpha(0xFF2AA8D0, 0.55f * a), false);
            m.begin(g);
            m.push();
            m.at(x, y, 0, 1, 0.22f);
            m.arc(0, 0, 130 - 82 * u, 7, 0, M.TAU, false, M.alpha(0xFF6AE8FF, a));
            m.arc(0, 0, 46, 5 + 4 * sharp, 0, M.TAU, false, M.alpha(0xFFE8FFFF, a));
            m.pop();
            m.end();
            g.lumen(true);
            m.begin(g);
            float flick = M.hash((int) (p.age * 16) + seed);
            if (flick > 0.35f - 0.3f * sharp) bolt(m, x + (flick - 0.5f) * 40, top, x, y, seed + (int) (p.age * 16), 26, 1.4f + 2 * sharp, M.alpha(0xFF9AF4FF, 0.35f * a + 0.45f * sharp));
            for (int i = 0; i < 3; i++) { // 地上往外蹿的小电弧
                float ang = i * 2.1f + (int) (p.age * 14) * 1.7f, r = 34 + 26 * u;
                bolt(m, x, y - 4, x + M.cos(ang) * r, y - 4 - Math.abs(M.sin(ang)) * r * 0.55f, seed + i + (int) (p.age * 14), 8, 2.2f, M.alpha(0xFF9AF4FF, a));
            }
            m.end();
            g.lumen(false);
            return;
        }
        float t = p.age - p.wind, k = M.smooth(0, 0.02f, t) * M.smooth(0.30f, 0.10f, t);
        if (k > 0.01f) {
            g.glow(x, y - 260, 120, M.alpha(0xFF3AB8E8, 0.45f * k), true);
            g.glow(x, y - 30, 150 * k + 40, M.alpha(0xFF8AE8FF, 0.75f * k), true);
            g.lumen(true);
            m.begin(g);
            int at = seed + (int) (t * 30);
            bolt(m, x + 30, top, x, y, at, 46, 22 * k, M.alpha(0xFF2AA8E0, 0.85f * k));
            bolt(m, x + 30, top, x, y, at, 46, 8 * k, M.alpha(0xFFF4FFFF, k));
            bolt(m, x - 50, top, x + 6, y - 160, at + 3, 30, 5 * k, M.alpha(0xFF9AF4FF, 0.7f * k));
            m.end();
            g.lumen(false);
        }
        float burn = M.smooth(0, 0.05f, t) * M.smooth(p.last + 0.3f, p.last, t);
        if (burn > 0.05f) {
            g.glow(x, y - 14, 80 * burn, M.alpha(0xFF2AA8D0, 0.5f), false);
            g.lumen(true);
            m.begin(g);
            for (int i = 0; i < 4; i++) {
                float ang = 0.3f + i * 0.85f + 0.4f * M.sin((int) (game.time * 18) * 1.3f + i), r = (34 + 22 * M.hash(seed + i + (int) (game.time * 18))) * burn;
                bolt(m, x, y - 4, x + M.cos(ang) * r, y - 4 - M.sin(ang) * r, seed + i * 5 + (int) (game.time * 18), 9, 2.4f, M.alpha(0xFF9AF4FF, burn));
            }
            m.end();
            g.lumen(false);
        }
    }

    // ---------------------------------------------------------------- 光带

    private static final int RIB = 60;
    private final float[] rx = new float[RIB * 4], ru = new float[RIB * 4];
    private final int[] rc = new int[RIB * 2];
    private final short[] ri = new short[(RIB - 1) * 6];

    {
        for (int i = 0; i + 1 < RIB; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, ri, i * 6, 6);
        }
    }

    /** 沿着一串点铺一条发光的绸子；p 是 x、y（画面坐标）、半宽、不透明度 */
    void silk(Gfx g, float[] p, int n, int a, int b) {
        if (n < 2) return;
        float run = 0;
        for (int i = 0; i < n; i++) {
            int i0 = Math.max(0, i - 1) * 4, i1 = Math.min(n - 1, i + 1) * 4, o = i * 4;
            float tx = p[i1] - p[i0], ty = p[i1 + 1] - p[i0 + 1], d = M.hypot(tx, ty) + 1e-3f, nx = -ty / d * p[o + 2], ny = tx / d * p[o + 2];
            if (i > 0) run += M.hypot(p[o] - p[o - 4], p[o + 1] - p[o - 3]);
            rx[o] = p[o] + nx;
            rx[o + 1] = p[o + 1] + ny;
            rx[o + 2] = p[o] - nx;
            rx[o + 3] = p[o + 1] - ny;
            ru[o] = ru[o + 2] = run;
            ru[o + 1] = 1;
            ru[o + 3] = -1;
            rc[i * 2] = rc[i * 2 + 1] = M.alpha(0xFFFFFFFF, p[o + 3]);
        }
        silk[0] = game.worldTime % 64;
        set3(silk, 1, r(a), g(a), b(a));
        set3(silk, 4, r(b), g(b), b(b));
        silk[7] = run + 1;
        silk[8] = 0.7f;
        g.shaded(Paints.SILK, silk, game.as.noise, null, null, rx, ru, rc, n * 2, ri, (n - 1) * 6, false);
    }

    private final float[] pts = new float[RIB * 4];

    private void rails(Gfx g, View v, float left, float right) {
        for (int i = 0; i < game.road.size; i++) {
            Road.Slab s = game.road.get(i);
            if (s.kind != Road.RAIL || s.seed < 0) continue; // 锚链由渡雷号自己画
            float l = Math.max(s.x0 - 40, v.camX + left - 40), r = Math.min(s.x1 + 40, v.camX + right + 40);
            if (r <= l) continue;
            for (int k = 0; k < RIB; k++) {
                float x = M.lerp(l, r, k / (RIB - 1f)), end = M.smooth(s.x0 - 40, s.x0 + 80, x) * M.smooth(s.x1 + 40, s.x1 - 80, x);
                pts[k * 4] = v.sx(x, 0);
                pts[k * 4 + 1] = v.sy(s.at(x) - 9 + 2 * M.sin(x * 0.02f + game.worldTime * 4), 0);
                pts[k * 4 + 2] = 10 + 12 * end;
                pts[k * 4 + 3] = end;
            }
            silk(g, pts, RIB, 0xFF1CC8D2, 0xFF8A4CFF);
            Mesh m = game.mesh.begin(g); // 上缘一线亮的，脚就踩在这儿
            for (int k = 0; k + 1 < RIB; k++) {
                float x0 = M.lerp(l, r, k / (RIB - 1f)), x1 = M.lerp(l, r, (k + 1) / (RIB - 1f));
                m.line(v.sx(x0, 0), v.sy(s.at(x0), 0), v.sx(x1, 0), v.sy(s.at(x1), 0), 3.2f, M.alpha(0xF0FFFFFF, pts[k * 4 + 3]));
            }
            m.end();
        }
    }

    // ---------------------------------------------------------------- 风口

    void gusts(Gfx g, View v, float left, float right) {
        int hue = M.mix(game.scape.look.rgb(Biome.SPARK), 0xFFFFFFFF, 0.55f);
        Mesh m = game.mesh;
        for (Road.Gust q : game.road.gusts) {
            if (!q.live) continue;
            float l = v.sx(q.x0, 0), r = v.sx(q.x1, 0), t = v.sy(q.top, 0), b = v.sy(q.low, 0), c = (l + r) / 2;
            if (r < left - 100 || l > right + 100) continue;
            m.begin(g);
            m.quad(l - 30, t, c, t - 40, c, b, l - 10, b, hue & 0xFFFFFF, M.alpha(hue, 0), M.alpha(hue, 0.42f), hue & 0xFFFFFF);
            m.quad(c, t - 40, r + 30, t, r + 10, b, c, b, M.alpha(hue, 0), hue & 0xFFFFFF, hue & 0xFFFFFF, M.alpha(hue, 0.5f));
            m.end();
            batch.begin(g, game.as.soft, false);
            for (int i = 0; i < 34; i++) {
                float u = M.hash(i * 7 + 3) + game.worldTime * (0.55f + 0.5f * M.hash(i)), y;
                u -= (float) Math.floor(u);
                y = M.lerp(b, t, u);
                float x = M.lerp(l, r, 0.06f + 0.88f * M.hash(i * 3 + 1)) + 12 * M.sin(u * 9 + i), a = M.smooth(0, 0.15f, u) * M.smooth(1, 0.7f, u);
                int k = M.alpha(M.mix(hue, 0xFFFFFFFF, 0.5f), a * 0.9f);
                batch.line(x, y, x + 5 * M.sin(u * 9 + i), y + 90 + 80 * M.hash(i * 5), 3.4f, 0.5f, k, k & 0xFFFFFF);
            }
            batch.end();
        }
    }

    // ---------------------------------------------------------------- 能捡的

    void orb(Gfx g, float x, float y, float r, int hue, float alpha, float stars) {
        int dark = M.mix(hue, 0xFF0C0818, 0.72f);
        glass[0] = game.time % 200;
        set3(glass, 1, r(dark), g(dark), b(dark));
        set3(glass, 4, r(hue), g(hue), b(hue));
        int l = M.mix(hue, 0xFFFFFFFF, 0.6f);
        set3(glass, 7, r(l), g(l), b(l));
        glass[10] = stars;
        quad(x - r, y - r, x + r, y + r, -1, -1, 1, 1, M.alpha(0xFFFFFFFF, alpha));
        g.shaded(Paints.GLASS, glass, game.as.noise, null, null, xy, uv, col, 4, QUAD, 6, false);
    }

    void loots(Gfx g, View v, float left, float right) {
        Mesh m = game.mesh;
        boolean anyGlint = false;
        for (Loot o : game.loots) {
            if (!o.live || o.kind != Loot.GLINT) continue;
            float x = v.sx(o.x, 0);
            if (x < left - 40 || x > right + 40) continue;
            anyGlint = true;
            pool(g, v, o.x, o.y, 58, 0x60FFB030);
        }
        if (anyGlint) {
            int gCol = M.alpha(Gem.GOLD[6], 0.8f);
            for (Loot o : game.loots) {
                if (!o.live || o.kind != Loot.GLINT) continue;
                float x = v.sx(o.x, 0);
                if (x < left - 40 || x > right + 40) continue;
                g.glow(x, v.sy(o.y, 0) + 4 * M.sin(game.time * 3 + o.x * 0.01f), 56, gCol, false);
            }
            for (Loot o : game.loots) {
                if (!o.live || o.kind != Loot.GLINT) continue;
                float x = v.sx(o.x, 0);
                if (x < left - 40 || x > right + 40) continue;
                g.glow(x, v.sy(o.y, 0) + 4 * M.sin(game.time * 3 + o.x * 0.01f), 30, 0x70FFB428, true);
            }
            m.begin(g);
            for (Loot o : game.loots) {
                if (!o.live || o.kind != Loot.GLINT) continue;
                float x = v.sx(o.x, 0), y = v.sy(o.y, 0) + 4 * M.sin(game.time * 3 + o.x * 0.01f), a = game.time * 2.2f + o.x * 0.011f;
                if (x < left - 40 || x > right + 40) continue;
                Gem.coin(m, x, y, 22, a, Gem.GOLD);
                float tw = (game.time * 0.8f + o.seed * 3) % 2.2f; // 隔一阵闪一下
                if (tw < 0.4f) Gem.twinkle(m, x - 5, y - 9, 19 * M.sin(M.PI * tw / 0.4f), 0.3f, 0xFFFFFFFF);
            }
            m.end();
            for (Loot o : game.loots) { // 晶面上最亮的那一点
                if (!o.live || o.kind != Loot.GLINT) continue;
                float x = v.sx(o.x, 0), y = v.sy(o.y, 0) + 4 * M.sin(game.time * 3 + o.x * 0.01f);
                if (x < left - 40 || x > right + 40) continue;
                g.glow(x - 3, y - 5, 9, M.alpha(0xFFFFF4C8, 0.55f + 0.3f * M.sin(game.time * 4 + o.seed * 7)), true);
            }
        }
        for (Loot o : game.loots) {
            if (!o.live || o.kind == Loot.GLINT) continue;
            float x = v.sx(o.x, 0), y = v.sy(o.y, 0) + 7 * M.sin(game.time * 2.4f + o.seed * 9), pop = 1 + 0.05f * M.sin(game.time * 5);
            if (x < left - 120 || x > right + 120) continue;
            int hue = HUE[o.kind];
            boolean flight = Loot.flight(o.kind), skill = o.kind >= Loot.FAN && !Loot.dart(o.kind);
            pool(g, v, o.x, o.y, 120, M.alpha(hue, 0.50f));
            g.glow(x, y, 134 * pop, M.alpha(hue, 0.48f), false);
            g.glow(x, y, 86 * pop, M.alpha(hue, 0.34f), true);
            for (int i = 0; i < 6; i++) { // 绕着它走的几粒光，前后两层
                float a = game.time * (i < 3 ? 1.3f : -0.8f) + i * M.TAU / 3, rr = (i < 3 ? 70 : 90) * pop, far = M.sin(a + i);
                g.glow(x + M.cos(a) * rr, y + M.sin(a) * rr * 0.55f, 6 + 3 * far, M.alpha(M.mix(hue, 0xFFFFFFFF, 0.55f), 0.55f + 0.35f * far), true);
            }
            if (flight) { // 能飞的：就是那样东西本身，小小的一件浮在半空
                game.soar.token(g, o.kind, x, y, pop, game.time + o.seed * 9);
                continue;
            }
            g.lumen(true);
            m.begin(g);
            m.push();
            m.at(x, y, 0, pop, pop);
            int ink = M.mix(hue, 0xFF0A0618, 0.84f);
            if (!skill) m.disc(0, 0, 53, ink);
            if (Loot.dart(o.kind)) { // 飞行道具套一圈六角框，六个角上各亮一点
                for (int i = 0; i < 6; i++) {
                    float a = -game.time * 0.9f + i * M.TAU / 6, b = a + M.TAU / 6;
                    m.line(M.cos(a) * 62, M.sin(a) * 62, M.cos(b) * 62, M.sin(b) * 62, 11, ink);
                    m.line(M.cos(a) * 62, M.sin(a) * 62, M.cos(b) * 62, M.sin(b) * 62, 5, M.mix(hue, 0xFFFFFFFF, i % 2 == 0 ? 0.65f : 0.15f));
                    m.disc(M.cos(a) * 62, M.sin(a) * 62, 6, M.mix(hue, 0xFFFFFFFF, 0.8f));
                }
            } else if (skill) { // 技能外头套一只转着的菱框，坐骑是一圈细环
                for (int k = 0; k < 2; k++) {
                    float a = game.time * 0.7f + k * M.PI / 4, r = 61, in = 43;
                    for (int i = 0; i < 4; i++) { // 两层切角的菱片叠成一颗八角星，每条边都有亮有暗
                        float a0 = a + i * M.PI / 2, a1 = a0 + M.PI / 2, am = a0 + M.PI / 4, lit = 0.5f - 0.5f * M.sin(am + 0.8f), x0 = M.cos(a0), y0 = M.sin(a0), x1 = M.cos(a1), y1 = M.sin(a1);
                        m.quad(x0 * (r + 5), y0 * (r + 5), x1 * (r + 5), y1 * (r + 5), x1 * in, y1 * in, x0 * in, y0 * in, ink);
                        m.quad(x0 * r, y0 * r, x1 * r, y1 * r, x1 * in, y1 * in, x0 * in, y0 * in, M.mix(M.mix(hue, 0xFF100820, 0.45f), M.mix(hue, 0xFFFFFFFF, 0.7f), lit));
                    }
                }
            } else for (int i = 0; i < 3; i++) {
                float a = game.time * 1.7f + i * M.TAU / 3;
                m.arc(0, 0, 46, 7, a, a + 1.7f, true, M.mix(hue, 0xFFFFFFFF, 0.7f));
            }
            m.pop();
            m.end();
            orb(g, x, y, 37 * pop, hue, 1, o.kind == Loot.NIGHT || o.kind == Loot.MANTA ? 1 : 0.25f);
            m.begin(g);
            icon(m, o.kind, x + 1, y + 2, 21 * pop, 0x80100820);
            icon(m, o.kind, x, y, 21 * pop, 0xFFFFFFFF);
            m.end();
            g.lumen(false);
        }
    }

    /** 小图标，都是几笔就认得出的剪影；r 是半径 */
    static void icon(Mesh m, int kind, float x, float y, float r, int c) {
        m.push();
        m.at(x, y, 0, r / 20, r / 20);
        switch (kind) {
            case Loot.DRAGON: // 一条弯过来的龙
                m.bend(-20, 13, -12, -10, -1, 3, 2, 7, c);
                m.bend(-1, 3, 8, 15, 12, -4, 7, 6, c);
                m.tri(8, -8, 22, -5, 11, 3, c);
                m.line(11, -7, 4, -18, 2.8f, 1, c, c);
                m.line(14, -7, 10, -19, 2.4f, 1, c, c);
                for (int i = 0; i < 3; i++) m.tri(-14 + i * 7, 1 - i * 1.5f, -10 + i * 7, -8 - i, -8 + i * 7, 1 - i, c);
                break;
            case Loot.BRUSH: // 一管笔，笔尖拖出一道弯
                m.line(19, -19, 3, -3, 5, 5, c, c);
                m.quad(6, -8, 8, -1, -7, 9, 0, -3, c);
                m.tri(3, -3, 1, 1, -9, 11, c);
                m.bend(-9, 11, 2, 21, 20, 8, 5, 1.5f, c);
                break;
            case Loot.KUN: // 一头鲸跃在浪上
                m.bend(-15, -3, 2, -17, 20, 2, 5, 11, c);
                m.tri(-13, -3, -23, -13, -17, 0, c);
                m.tri(-13, -2, -24, 4, -15, 3, c);
                m.tri(6, 2, 13, 2, 3, 13, c);
                for (int i = 0; i < 3; i++) m.arc(-14 + i * 14, 17, 7, 3, 3.4f, 6.0f, false, c);
                break;
            case Loot.CRANE: // 一对张开的翅膀
                for (int s = -1; s <= 1; s += 2) {
                    m.bend(s * 2, 8, s * 8, -10, s * 21, -15, 5, 2, c);
                    for (int i = 0; i < 4; i++) m.tri(s * (4 + i * 4.4f), -3.4f - i * 3.1f, s * (9 + i * 4.4f), -7 - i * 2.8f, s * (8 + i * 4.6f), 13 - i * 4.6f, c);
                }
                m.disc(0, 8, 4, c);
                break;
            case Loot.SWORD: // 斜着的一口剑
                m.push();
                m.at(0, 0, -0.78f, 1, 1);
                m.quad(-6, -4.4f, 15, -3.6f, 23, 0, -6, 0, c);
                m.quad(-6, 4.4f, 15, 3.6f, 23, 0, -6, 0, c);
                m.quad(-10, -10, -6, -8, -6, 8, -10, 10, c);
                m.line(-19, 0, -10, 0, 4.4f, c);
                m.disc(-21, 0, 3.6f, c);
                m.pop();
                for (int i = 0; i < 3; i++) m.line(-20 + i * 3, 6 + i * 6, -7 + i * 3, -7 + i * 6, 1.8f, c & 0x00FFFFFF | (c >>> 1 & 0x7F000000));
                break;
            case Loot.FLOCK: // 三只鸟
                bird(m, -2, -2, 1.25f, c);
                bird(m, 11, -11, 0.62f, c);
                bird(m, -12, 11, 0.62f, c);
                break;
            case Loot.RIBBON: // 一道卷着的绸带
                m.bend(-19, 9, -6, -20, 3, 0, 2, 7, c);
                m.bend(3, 0, 10, 14, 19, -10, 7, 1.5f, c);
                m.disc(1, -13, 4, c);
                break;
            case Loot.MANTA:
                m.tri(-20, -1, 0, -10, 2, 5, c);
                m.tri(20, -1, 0, -10, -2, 5, c);
                m.tri(-7, 0, 7, 0, 0, 10, c);
                m.line(0, 8, 0, 19, 2.6f, 0.8f, c, c);
                m.line(-4, -9, -6, -15, 2.4f, 1, c, c);
                m.line(4, -9, 6, -15, 2.4f, 1, c, c);
                break;
            case Loot.GIANT:
                m.tri(-16, 18, 0, -8, 16, 18, c);
                m.oval(0, -11, 13, 3.2f, c, c);
                m.tri(-6, -11, 6, -11, 0, -19, c);
                break;
            case Loot.FEATHER:
                m.bend(-12, 15, -8, -10, 12, -16, 2, 11, c);
                m.line(-15, 19, 2, -5, 2, 1, c, c);
                break;
            case Loot.SHELL:
                m.shape(SHELL_POLY, 1, c, c);
                break;
            case Loot.HEART:
                m.disc(-6.4f, -5, 8.4f, c);
                m.disc(6.4f, -5, 8.4f, c);
                m.tri(-14, -1, 14, -1, 0, 16, c);
                break;
            case Loot.FAN:
                for (int i = -2; i <= 2; i++) {
                    m.push();
                    m.at(0, 15, i * 0.42f, 1, 1);
                    m.tri(-3, -12, 3, -12, 0, -33, c);
                    m.tri(-3, -12, 3, -12, 0, -7, c);
                    m.pop();
                }
                break;
            case Loot.STILL: // 沙漏
                m.tri(-11, -16, 11, -16, 0, 1, c);
                m.tri(-11, 16, 11, 16, 0, -1, c);
                m.rect(-14, -19, 14, -16, c);
                m.rect(-14, 16, 14, 19, c);
                break;
            case Loot.TWIN:
                for (int i = 0; i < 3; i++) {
                    float dx = (i - 1) * 11, k = i == 1 ? 1 : 0.72f;
                    int q = i == 1 ? c : M.alpha(c, 0.62f);
                    m.tri(dx - 8 * k, 16, dx, -8 * k, dx + 8 * k, 16, q);
                    m.oval(dx, -9 * k, 8 * k, 2.2f * k, q, q);
                    m.tri(dx - 4 * k, -9 * k, dx + 4 * k, -9 * k, dx, -16 * k, q);
                }
                break;
            case Loot.RIFT:
                m.tri(-18, 16, -10, 16, -13, 0, c);
                m.tri(-11, 16, 1, 16, -4, -12, c);
                m.tri(0, 16, 16, 16, 11, -19, c);
                break;
            case Loot.GLASS: // 一道镜线，上下两个对着的尖
                m.tri(-9, -3, 9, -3, 0, -18, c);
                m.tri(-9, 3, 9, 3, 0, 18, M.alpha(c, 0.55f));
                m.line(-19, 0, 19, 0, 2.6f, c);
                break;
            case Loot.COMET: // 一颗拖尾的星
                Gem.twinkle(m, 7, -7, 14, 0.2f, c);
                m.disc(7, -7, 5.4f, c);
                m.line(3, -4, -18, 9, 5, 0.4f, c, c & 0xFFFFFF);
                m.line(6, -1, -9, 17, 4, 0.4f, c, c & 0xFFFFFF);
                m.line(0, -9, -17, -3, 3, 0.4f, c, c & 0xFFFFFF);
                break;
            case Loot.FIREFLY: // 三点萤火
                for (int i = 0; i < 3; i++) {
                    float fx = i == 0 ? -10 : i == 1 ? 9 : -1, fy = i == 0 ? 6 : i == 1 ? -1 : -12, fr = i == 1 ? 5.6f : 4.2f;
                    m.disc(fx, fy, fr, c);
                    m.disc(fx, fy, fr * 2.1f, M.alpha(c, 0.3f));
                    m.bend(fx - 1, fy + 1, fx - 7, fy + 9, fx - 2, fy + 13, 2.2f, 0.3f, M.alpha(c, 0.65f));
                }
                break;
            case Loot.VOID: // 黑星和一圈斜环
                m.arc(0, 0, 10, 4.4f, 0, M.TAU, false, c);
                m.push();
                m.at(0, 0, -0.35f, 1, 0.34f);
                m.arc(0, 0, 19, 5.6f, 0, M.TAU, false, c);
                m.pop();
                break;
            case Loot.BOW: // 一张月弓搭着箭
                m.arc(-5, 0, 17, 6.4f, -1.45f, 1.45f, true, c);
                m.line(-3, -17, -12, 0, 1.6f, c);
                m.line(-12, 0, -3, 17, 1.6f, c);
                m.line(-13, 0, 15, 0, 2.2f, c);
                m.tri(12, -5, 12, 5, 21, 0, c);
                break;
            case Loot.BLOOM: // 五瓣花
                for (int i = 0; i < 5; i++) {
                    m.push();
                    m.at(0, 0, i * M.TAU / 5, 1, 1);
                    m.oval(0, -12.5f, 6.4f, 8.6f, c, c);
                    m.pop();
                }
                m.disc(0, 0, 4.6f, c & 0xFF000000 | 0x20102C);
                break;
            case Loot.TIDE: // 一道卷过来的浪
                m.bend(-18, 10, -6, -22, 12, -10, 3, 8, c);
                m.bend(12, -10, 22, -1, 9, 3, 8, 1.5f, c);
                m.bend(-18, 14, -8, 6, 0, 13, 3, 3, c);
                m.bend(0, 13, 9, 20, 18, 11, 3, 3, c);
                m.disc(17, -13, 2.6f, c);
                break;
            case Loot.SEAL: // 一方印
                m.rect(-15, 3, 15, 13, c);
                m.rect(-17, 15.5f, 17, 19, c);
                m.quad(-8, -7, 8, -7, 11, 3, -11, 3, c);
                m.disc(0, -13, 7.5f, c);
                break;
            case Loot.DISC: // 一面镜子带着穗
                m.arc(0, -3, 14, 5, 0, M.TAU, false, c);
                m.arc(0, -3, 7, 2.4f, -2.7f, -1.0f, true, c);
                m.line(0, 12, -3, 20, 3.4f, 1, c, c);
                m.line(0, 12, 4, 19, 3, 1, c, c);
                break;
            case Loot.STAR: // 八角星
                for (int i = 0; i < 8; i++) {
                    float a = i * M.TAU / 8, len = i % 2 == 0 ? 20 : 11.5f;
                    m.tri(M.cos(a) * len, M.sin(a) * len, M.cos(a - 1.25f) * 6, M.sin(a - 1.25f) * 6, M.cos(a + 1.25f) * 6, M.sin(a + 1.25f) * 6, c);
                }
                m.disc(0, 0, 6, c);
                break;
            case Loot.FUSE: // 一张符
                m.quad(-9, -18, 10, -16, 8, 18, -11, 16, c);
                m.line(-4, -11, 5, -10, 2.6f, c & 0xFF000000 | 0xC02818);
                m.line(0, -13, -1, 10, 2.6f, c & 0xFF000000 | 0xC02818);
                m.line(-5, -3, 4, 1, 2.6f, c & 0xFF000000 | 0xC02818);
                m.line(4, 1, -5, 9, 2.6f, c & 0xFF000000 | 0xC02818);
                break;
            case Loot.PRISM: // 一枚棱晶分出三道
                for (int i = 0; i < 3; i++) {
                    float a = -M.PI / 2 + i * M.TAU / 3, b = a + M.TAU / 3;
                    m.line(M.cos(a) * 16 - 3, M.sin(a) * 16, M.cos(b) * 16 - 3, M.sin(b) * 16, 3.6f, c);
                    m.line(-3, 0, M.cos(a) * 16 - 3, M.sin(a) * 16, 1.8f, c);
                }
                for (int i = -1; i <= 1; i++) m.line(11, i * 3.5f, 21, i * 10, 2.8f, 1, c, c);
                break;
            case Loot.BOLT: // 一道电
                m.tri(4, -20, -12, 4, 1, 2, c);
                m.tri(-4, 20, 12, -4, -1, -2, c);
                m.quad(-12, 4, 1, 2, 12, -4, -1, -2, c);
                break;
            case Loot.NIGHT: // 月牙和一把剑
                m.arc(0, 0, 12, 9, 0.6f, 5.0f, true, c);
                m.tri(3, -19, 6, 10, 0, 10, c);
                m.rect(-4, 9, 10, 11.5f, c);
                m.rect(1.8f, 11, 4.2f, 18, c);
                break;
            default:
                break;
        }
        m.pop();
    }

    private static final float[] SHELL_POLY = {0, -17, 14, -11, 13, 5, 0, 18, -13, 5, -14, -11};

    private static void bird(Mesh m, float x, float y, float k, int c) {
        m.bend(x, y + 3 * k, x - 7 * k, y - 9 * k, x - 15 * k, y - 3 * k, 5 * k, 0.6f, c);
        m.bend(x, y + 3 * k, x + 7 * k, y - 9 * k, x + 15 * k, y - 3 * k, 5 * k, 0.6f, c);
        m.tri(x - 3 * k, y + 1 * k, x + 3 * k, y + 1 * k, x, y + 10 * k, c);
    }
}
