package io.github.capsopasme.decay.game;

/** 这一场里头的特效和演出画面：弹珠门、玩具、影子、指头、倒出来的天地、玻璃上的裂纹、登场的特写、最后的结算 */
final class KidStage {
    private final Duel d;
    private final Kid kid;
    private final Yard yard;
    private final KidBody body;
    private final Marbles marbles;
    private final Tex shot;
    /** 倒珠要用的几处天地的远景、中景 */
    private final Tex[] far = new Tex[Biome.COUNT], mid = new Tex[Biome.COUNT];

    KidStage(Duel d) {
        this.d = d;
        kid = d.kid;
        yard = d.yard;
        body = kid.body;
        marbles = d.marbles;
        shot = d.shot;
        yard.looming = this::loom;
        for (int b : Kid.POURS) {
            far[b] = d.skim.scape.far(b);
            mid[b] = d.skim.scape.mid(b);
        }
    }

    // ---------------------------------------------------------------- 倒珠：半边院子换了天地

    private static final int RIM = 48;
    private final float[] xy = new float[(RIM * 2 + 1) * 2], uv = new float[(RIM * 2 + 1) * 2];
    private final int[] col = new int[RIM * 2 + 1];
    private final short[] fan = new short[RIM * 9];
    private boolean fanned;

    /** 一个圆窗，里头是那处天地：边上化开，像水面 */
    private void window(Gfx g, Tex t, float cx, float cy, float r, float s, float ax, float ay, float a, int tone) {
        if (!fanned) {
            fanned = true;
            int n = 0;
            for (int i = 0; i < RIM; i++) {
                int j = (i + 1) % RIM;
                fan[n++] = 0;
                fan[n++] = (short) (1 + i);
                fan[n++] = (short) (1 + j);
                fan[n++] = (short) (1 + i);
                fan[n++] = (short) (1 + RIM + i);
                fan[n++] = (short) (1 + j);
                fan[n++] = (short) (1 + j);
                fan[n++] = (short) (1 + RIM + i);
                fan[n++] = (short) (1 + RIM + j);
            }
        }
        int solid = M.alpha(tone, a);
        for (int i = 0; i <= RIM * 2; i++) {
            float w = i == 0 ? 0 : i <= RIM ? 0.93f : 1, ang = ((i - 1) % RIM) * M.TAU / RIM, wob = 1 + 0.018f * M.sin(ang * 5 + d.worldTime * 2.4f) + 0.012f * M.sin(ang * 9 - d.worldTime * 3.1f);
            float px = i == 0 ? 0 : M.cos(ang) * r * w * wob, py = i == 0 ? 0 : M.sin(ang) * r * w * wob;
            xy[i * 2] = cx + px;
            xy[i * 2 + 1] = cy + py;
            uv[i * 2] = M.clamp(ax + px / s, 1, t.w - 1);
            uv[i * 2 + 1] = M.clamp(ay + py / s, 1, t.h - 1);
            col[i] = i <= RIM ? solid : solid & 0xFFFFFF;
        }
        g.tris(t, xy, uv, col, RIM * 2 + 1, fan, RIM * 9, 0, false);
    }

    void pour(Gfx g, Mesh m, float w, float h) {
        if (kid.poured < 0.01f) return;
        int b = Marbles.OF[kid.pourCell], light = Marbles.LIGHT[kid.pourCell];
        float z = d.zoom(), cx = d.px(kid.pourX()), cy = d.py(330), r = 830 * z * kid.poured * (0.5f + 0.5f * kid.poured), slide = (d.px(0) - 0) * 0.10f;
        g.glow(cx, cy, r * 1.25f, M.alpha(light, 0.40f), true);
        Tex f = far[b], q = mid[b];
        float s = r * 2.05f / Math.min(f.w, f.h);
        s = Math.max(s, 760 * z * 2 / f.h * 0.95f);
        window(g, f, cx, cy, r, s, f.w * 0.5f - slide / s, f.h * 0.52f, 1, 0xFFFFFFFF);
        float k = 1.05f * z; // 中景贴着地，跟着一起漫开
        window(g, q, cx, cy, r * 0.985f, k, q.w * 0.5f - slide * 1.5f / k, q.h - (d.py(10) - cy) / k, 0.96f, 0xFFFFFFFF);
        m.begin(g);
        for (int i = 0; i < 40; i++) {
            float a = i * M.TAU / 40, a1 = (i + 1) * M.TAU / 40, w0 = 1 + 0.018f * M.sin(a * 5 + d.worldTime * 2.4f), w1 = 1 + 0.018f * M.sin(a1 * 5 + d.worldTime * 2.4f);
            m.line(cx + M.cos(a) * r * w0, cy + M.sin(a) * r * w0, cx + M.cos(a1) * r * w1, cy + M.sin(a1) * r * w1, 7 * z, M.alpha(light, 0.55f));
            m.line(cx + M.cos(a) * r * w0, cy + M.sin(a) * r * w0, cx + M.cos(a1) * r * w1, cy + M.sin(a1) * r * w1, 2.4f * z, 0xE0FFFFFF);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 地上的影子、光圈

    /** 院子后头半空里浮着的几块小地 */
    void clouds(Gfx g, View v, Mesh m, float left, float right) {
        Puppet p = yard.p;
        for (int i = 0; i < 4; i++) {
            float x = new float[]{-420, 4040, 1240, 3600}[i], y = new float[]{-90, -150, -330, 250}[i] + 14 * M.sin(d.worldTime * 0.6f + i * 2);
            p.begin(g, 0, v.sx(x, 0), v.sy(y, 0), 1);
            p.rimGain = 0;
            p.wash = yard.wash;
            p.put(YardArt.LUMP0 + (i + 1) % 3);
            p.end();
        }
        p.wash = -1;
        p.rimGain = 1;
    }

    void decor(Gfx g, View v, Mesh m) {
        if (yard.folding >= 0 || kid.crease > 0.01f) { // 折线
            float k = yard.folding >= 0 ? 1 : kid.crease, x = v.sx(Yard.FOLD, 0), a = k * (0.8f + 0.2f * M.sin(d.time * 30));
            g.glow(x, v.sy(200, 0), 420, M.alpha(0xFF8AA0FF, 0.35f * a), true);
            m.begin(g);
            m.quad(x - 90 * k, v.sy(1100, 0), x, v.sy(1100, 0), x, v.sy(-160, 0), x - 90 * k, v.sy(-160, 0), 0x008AA0FF, M.alpha(0xFF8AA0FF, 0.5f * a), M.alpha(0xFF8AA0FF, 0.5f * a), 0x008AA0FF);
            m.quad(x, v.sy(1100, 0), x + 90 * k, v.sy(1100, 0), x + 90 * k, v.sy(-160, 0), x, v.sy(-160, 0), M.alpha(0xFF8AA0FF, 0.5f * a), 0x008AA0FF, 0x008AA0FF, M.alpha(0xFF8AA0FF, 0.5f * a));
            m.line(x, v.sy(1100, 0), x, v.sy(-160, 0), 5 * k, M.alpha(-1, a));
            m.end();
        }
    }

    /** 捉迷藏：灯把每样东西的影子投在后头，放得老大，只有一个是小孩 */
    private void loom(Gfx g, View v, int half) {
        if (kid.act != Kid.HIDE || !kid.hidden) return;
        float a = M.smooth(1.3f, 1.9f, kid.t) * 0.58f;
        if (a < 0.01f) return;
        for (int i = 0; i < Yard.PROPS; i++) {
            if (yard.propGone[i] > 0 || (Yard.PROP_X[i] < Yard.FOLD ? 0 : 1) != half) continue;
            float sway = 0.05f * M.sin(d.worldTime * 1.1f + i * 1.7f), k = 1.62f + 0.05f * M.sin(d.worldTime * 2.3f + i);
            g.save();
            g.translate(v.sx(Yard.PROP_X[i], 0), v.sy(-6, 0));
            g.affine(k, 0, -0.30f + sway, k, 0, 0);
            if (i == kid.den) {
                int whole = body.whole;
                float al = body.alpha, dir = body.dir;
                body.whole = kid.t % 4 < 2.6f ? KidArt.S_COAT : KidArt.S_STOMP;
                body.alpha = a;
                body.shade(g, 0, 0, 1);
                body.whole = whole;
                body.alpha = al;
                body.dir = dir;
            } else yard.shade(g, i, a);
            g.restore();
        }
    }

    void shadows(Gfx g, View v, Mesh m) {
        for (Kid.Toy o : kid.toys) { // 还没落下来的积木：影子先到，越来越实
            if (!o.live || o.kind != Kid.BLOCK || o.fall <= 0) continue;
            float k = 1 - o.fall / 0.86f, gy = Math.max(yard.floor(o.x, 420), 0), x = v.sx(o.x, 0), y = v.sy(gy, 0);
            m.begin(g);
            m.haze(x, y - 2, o.w * (0.85f - 0.30f * k), 26 - 8 * k, M.alpha(0xFF120A1C, 0.35f + 0.5f * k));
            m.arc(x, y, o.w * 0.56f, 4, 0, M.TAU, false, 0);
            m.end();
            ellipse(g, m, x, y, o.w * 0.56f, 15, M.alpha(0xFFFF9A6A, 0.35f + 0.6f * k), 3.5f);
        }
        if (kid.finger >= 0 && kid.fingerBeat < 2) { // 天上那根指头的影子
            float lock = kid.fingerBeat == 1 ? 1 : 0, k = M.clamp(kid.fingerT / (Kid.TRACK + Kid.LOCK), 0, 1), x = v.sx(kid.fingerX, 0), gy = Math.max(yard.floor(kid.fingerX, 60), 0), y = v.sy(gy, 0);
            m.begin(g).haze(x, y - 2, 210 - 60 * k, 34 - 6 * k, M.alpha(0xFF0E0820, 0.45f + 0.45f * k));
            m.end();
            ellipse(g, m, x, y, 118, 24, M.alpha(lock > 0 ? 0xFFFF7A6A : 0xFFFFE0A0, 0.5f + 0.5f * lock), lock > 0 ? 6 : 3.5f);
            if (lock > 0) ellipse(g, m, x, y, 118 * (1.7f - 0.7f * M.smooth(Kid.TRACK, Kid.TRACK + Kid.LOCK, kid.fingerT)), 34, M.alpha(0xFFFF9A7A, 0.8f), 3);
        }
        Yard.Block b = kid.ring;
        if (b != null && b.state == Yard.WHOLE) { // 收珠的光圈
            float k = M.clamp(kid.ringAge, 0, 1), x = v.sx(b.mid(), 0), y = v.sy(0, 0), blink = 0.7f + 0.3f * M.sin(d.time * (10 + 22 * k));
            m.begin(g);
            float l = v.sx(b.x(), 0), r = v.sx(b.x() + Yard.BLOCK, 0), top = v.sy(60 + 230 * k, 0);
            int c = M.mix(0xFF9AC8FF, 0xFFFFF0C8, k);
            m.quad(l, top, r, top, r, y + 30, l, y + 30, 0, 0, M.alpha(c, 0.36f * blink), M.alpha(c, 0.36f * blink));
            m.line(l, v.sy(330, 0), l, y + 40, 0.5f, 5, 0x00FFFFFF, M.alpha(c, 0.9f * blink));
            m.line(r, v.sy(330, 0), r, y + 40, 0.5f, 5, 0x00FFFFFF, M.alpha(c, 0.9f * blink));
            m.end();
            for (int i = 0; i < 3; i++) ellipse(g, m, x, y + 4, 198 * (1 - 0.30f * i * k), 30 * (1 - 0.30f * i * k), M.alpha(c, (0.9f - 0.25f * i) * blink), 5 - i);
            g.glow(x, y, 300, M.alpha(c, 0.45f * k), true);
        }
    }

    private void ellipse(Gfx g, Mesh m, float x, float y, float rx, float ry, int c, float wide) {
        m.begin(g);
        float px = x + rx, py = y;
        for (int i = 1; i <= 36; i++) {
            float a = i * M.TAU / 36, nx = x + M.cos(a) * rx, ny = y + M.sin(a) * ry;
            m.line(px, py, nx, ny, wide * (0.6f + 0.4f * M.sin(a)), c);
            px = nx;
            py = ny;
        }
        m.end();
    }

    // ---------------------------------------------------------------- 小孩身后、身前

    /** 弹珠门、玩具、倒出来的一下一下 */
    void under(Gfx g, View v, Mesh m) {
        hole(g, v, m, kid.holeA);
        hole(g, v, m, kid.holeB);
        for (Kid.Toy o : kid.toys) if (o.live) toy(g, v, m, o);
        for (Kid.Spill s : kid.spills) if (s.live) spill(g, v, m, s);
        for (int i = 0; i < Yard.PROPS; i++) if (yard.propGone[i] > 0.4f) yard.wreckage(g, v, i, M.smooth(0.4f, 1.2f, yard.propGone[i]));
    }

    private void hole(Gfx g, View v, Mesh m, Kid.Hole h) {
        if (h.open < 0.02f) return;
        float x = v.sx(h.x, 0), y = v.sy(h.y, 0), k = h.open, rx = 62 * k, ry = 92 * k;
        int c = Marbles.LIGHT[Math.floorMod(h.cell, 12)];
        g.glow(x, y, 190 * k, M.alpha(c, 0.55f), true);
        marbles.stamp(g, h.cell, x, y, rx, ry, 0, 1, 0);
        m.begin(g);
        for (int i = 0; i < 34; i++) { // 转着的一圈边
            float a = i * M.TAU / 34 + h.spin, a1 = a + M.TAU / 34, wob = 1.02f + 0.05f * M.sin(a * 3 + h.spin * 4), hot = 0.55f + 0.45f * M.sin(a * 2 - h.spin * 5);
            m.line(x + M.cos(a) * rx * wob, y + M.sin(a) * ry * wob, x + M.cos(a1) * rx * wob, y + M.sin(a1) * ry * wob, 9 * k, M.alpha(c, 0.45f + 0.4f * hot));
            m.line(x + M.cos(a) * rx * wob, y + M.sin(a) * ry * wob, x + M.cos(a1) * rx * wob, y + M.sin(a1) * ry * wob, 3 * k, M.alpha(-1, 0.5f + 0.5f * hot));
        }
        for (int i = 0; i < 10; i++) { // 吸进去的碎光
            float u = (d.worldTime * 0.9f + i * 0.1f) % 1, a = i * 2.4f + u * 2.2f, q = 1 + 0.9f * (1 - u);
            m.haze(x + M.cos(a) * rx * q, y + M.sin(a) * ry * q, 7, 7, M.alpha(c, 0.8f * M.sin(u * M.PI) * k));
        }
        m.end();
    }

    private void toy(Gfx g, View v, Mesh m, Kid.Toy o) {
        Puppet p = yard.p;
        float x = v.sx(o.x, 0), y = v.sy(o.y, 0), a = M.smooth(0, 0.35f, o.life);
        switch (o.kind) {
            case Kid.BLOCK: {
                float sq = o.fall > 0 ? 1.08f : 1 - 0.16f * M.smooth(0.5f, 0, o.t - 0.86f) * M.sin((o.t - 0.86f) * 26 + 1.4f), pop = M.smooth(0, 0.4f, o.life);
                if (o.fall > 0.32f) return;
                on(g, 1, x, y);
                p.at(0, 0, 0, pop * (2 - sq), pop * sq);
                p.at(0, o.h, 0);
                p.put(o.art == 0 ? YardArt.T_CUBE : o.art == 1 ? YardArt.T_BRICK : o.art == 2 ? YardArt.T_DRUM : YardArt.T_ARCH);
                p.end();
                break;
            }
            case Kid.TOP: {
                m.begin(g).haze(x, v.sy(Math.max(yard.floor(o.x, o.y + 20), -200), 0) + 2, 70, 12, 0x90100A28);
                m.end();
                float lean = 0.10f * M.sin(o.t * 7) - o.vx * 0.00022f, spin = M.cos(o.rot);
                on(g, 1, x, y);
                p.at(0, 0, lean, 0.94f, 0.94f);
                p.put(YardArt.T_TOP);
                p.end();
                m.begin(g); // 转得快：几道横着的白光从左扫到右
                for (int i = 0; i < 4; i++) {
                    float u = ((o.rot * 0.16f + i * 0.25f) % 1 + 1) % 1, yy = y - 60 - 26 * i, half = 78 - 12 * Math.abs(i - 1.6f);
                    m.line(x - half + 2 * half * u - 22, yy, x - half + 2 * half * u + 22, yy - 3, 7, M.alpha(-1, 0.34f * M.sin(u * M.PI)));
                }
                if (o.mine) m.arc(x, y - 90, 110, 6, o.rot, o.rot + 4, true, 0xC0FFE0A0);
                m.end();
                break;
            }
            case Kid.LOCO:
            case Kid.CAR: {
                float jig = 2.4f * Math.abs(M.sin(o.t * 21 + o.art)), dir = Math.signum(o.vx);
                m.begin(g).haze(x, v.sy(0, 0) + 3, o.w * 0.62f, 12, 0x90100A28);
                m.end();
                on(g, 1, x, y - jig);
                p.alpha = a;
                p.at(0, 0, 0.012f * M.sin(o.t * 17 + o.art), -dir * 0.62f, 0.62f);
                if (o.kind == Kid.LOCO) {
                    p.push();
                    p.at(152, 150, 0, 1, M.cos(o.t * 6));
                    p.put(YardArt.T_KEY);
                    p.pop();
                    p.put(YardArt.T_LOCO);
                } else p.put(o.art == 1 ? YardArt.T_CAR0 : YardArt.T_CAR1);
                p.end();
                if (o.kind == Kid.LOCO) g.glow(x + dir * 104, y - 88, 130, 0x60FFE0A0, true);
                break;
            }
            case Kid.TUB:
                on(g, 1, x, y - 46);
                p.at(0, 0, o.rot, 0.46f, 0.46f);
                p.at(0, -96, 0);
                p.put(YardArt.T_TUB);
                p.end();
                break;
            default: { // 弹簧拳套
                float u = o.t < 0.3f ? 0.12f * M.smooth(0, 0.3f, o.t) : o.t < 0.38f ? M.lerp(0.12f, 1, (o.t - 0.3f) / 0.08f) : 0.8f + 0.2f * M.cos((o.t - 0.38f) * 26) * (1 - M.smooth(0.38f, 0.9f, o.t)), len = 220 * u, q = M.smooth(1.3f, 1.05f, o.t);
                on(g, 1, x, v.sy(74, 0));
                p.alpha = q;
                p.at(0, 0, 0, o.vx, 1);
                p.push();
                p.at(0, 0, -M.PI / 2, 0.55f, len / 150 + 0.05f);
                p.put(YardArt.T_SPRING);
                p.pop();
                p.at(len, 0, -M.PI / 2, -0.62f, 0.62f);
                p.put(YardArt.T_GLOVE);
                p.end();
            }
        }
        p.wash = -1;
        p.rimGain = 1;
    }

    private void on(Gfx g, int sheet, float x, float y) {
        Puppet p = yard.p;
        p.begin(g, sheet, x, y, 1);
        p.rimGain = 0;
        p.wash = yard.wash;
    }

    /** 倒出来的那一下：先是地上一圈，再从那处天地里冒出来 */
    private void spill(Gfx g, View v, Mesh m, Kid.Spill s) {
        float x = v.sx(s.x, 0), y = v.sy(0, 0), k = M.clamp(s.t / Kid.BREW, 0, 1), u = (s.t - Kid.BREW) / 0.8f;
        int c = Marbles.LIGHT[Marbles.cell(s.kind)];
        if (s.t < Kid.BREW) {
            ellipse(g, m, x, y, 52, 13, M.alpha(c, 0.4f + 0.6f * k), 2.5f + 2 * k);
            ellipse(g, m, x, y, 52 * (1.8f - 0.8f * k), 13 * (1.8f - 0.8f * k), M.alpha(c, 0.5f * k), 2);
            m.begin(g);
            m.quad(x - 50, v.sy(420, 0), x + 50, v.sy(420, 0), x + 50, y, x - 50, y, 0, 0, M.alpha(c, 0.24f * k), M.alpha(c, 0.24f * k));
            m.end();
            if (s.kind == Biome.PALACE) icicle(m, g, x, v.sy(560 - 20 * M.sin(d.time * 40) * k, 0), 0.5f + 0.5f * k, s.seed);
            return;
        }
        float a = M.smooth(1, 0.35f, u), up = M.smooth(0, 0.10f, u);
        switch (s.kind) {
            case Biome.FORGE: // 地底下喷上来的火
                m.begin(g);
                m.additive(true);
                for (int i = 0; i < 15; i++) {
                    float q = (i / 15f + d.time * 1.7f) % 1, w = 58 * (1 - 0.55f * q), yy = y - 390 * up * q;
                    m.haze(x + 14 * M.sin(q * 9 + d.time * 11 + i), yy, w, 62, M.alpha(q < 0.25f ? 0xFFFFE8B0 : q < 0.6f ? 0xFFFF9A3A : 0xFFE0401A, 0.30f * a * (1 - 0.6f * q)));
                }
                m.end();
                g.glow(x, y - 120, 300, M.alpha(0xFFFF6A1A, 0.34f * a), true);
                break;
            case Biome.DOCK: // 雷
                m.begin(g);
                float px = x + 40 * (M.hash((int) (s.seed * 900)) - 0.5f), py = v.sy(1100, 0);
                for (int i = 1; i <= 11; i++) {
                    float q = i / 11f, nx = x + 120 * (1 - q) * (M.hash((int) (s.seed * 1000) + i * 7 + (int) (d.time * 24)) - 0.5f), ny = M.lerp(v.sy(1100, 0), y, q);
                    m.line(px, py, nx, ny, 22 * a, M.alpha(0xFF6AB4FF, 0.35f * a));
                    m.line(px, py, nx, ny, 6 * a, M.alpha(-1, a));
                    px = nx;
                    py = ny;
                }
                m.end();
                g.glow(x, y, 340, M.alpha(0xFF9ACBFF, 0.8f * a), true);
                break;
            case Biome.PALACE:
                m.begin(g);
                float fall = Math.min(1, u * 9);
                m.end();
                if (fall < 1) icicle(m, g, x, M.lerp(v.sy(560, 0), y - 60, fall * fall), 1, s.seed);
                else {
                    m.begin(g);
                    for (int i = 0; i < 7; i++) { // 砸碎了，溅成一蓬冰晶
                        float ang = -M.PI * (0.16f + 0.68f * i / 6f), r = (60 + 70 * M.hash(i + (int) (s.seed * 99))) * a;
                        m.tri(x + M.cos(ang) * r - 7, y, x + M.cos(ang) * r * 1.5f, y + M.sin(ang) * r * 1.6f, x + M.cos(ang) * r + 9, y, M.alpha(0xFFD8F0FF, 0.9f * a));
                    }
                    m.end();
                    g.glow(x, y - 40, 200, M.alpha(0xFFBCE4FF, 0.7f * a), true);
                }
                break;
            case Biome.TOMB: // 地里长出来的剑
                m.begin(g);
                for (int i = 0; i < 5; i++) {
                    float ox = (i - 2) * 21, len = (i == 2 ? 330 : 210 + 50 * M.hash(i + (int) (s.seed * 77))) * up * (0.4f + 0.6f * a), lean = (i - 2) * 0.10f, tx = x + ox + lean * len, ty = y + 8 - len;
                    m.tri(x + ox - 12, y + 8, tx, ty, x + ox, y + 8, M.alpha(0xFF6A5A6A, a));
                    m.tri(x + ox, y + 8, tx, ty, x + ox + 12, y + 8, M.alpha(0xFFE8D4C4, a));
                    m.line(x + ox, y + 6, tx, ty, 2, 0.5f, M.alpha(0xFFFFF0E0, a), M.alpha(0xFFFFB07A, a));
                }
                m.end();
                g.glow(x, y - 90, 220, M.alpha(0xFFFF9A5A, 0.55f * a), true);
                break;
            default: // 书库：一管墨竖着冲上来，里头是散开的字
                m.begin(g);
                for (int i = 0; i < 12; i++) {
                    float q = i / 12f, yy = y - 380 * up * q;
                    m.haze(x + 16 * M.sin(q * 7 + d.time * 9), yy, 60 - 26 * q, 48, M.alpha(0xFF0C1A14, 0.75f * a));
                }
                m.end();
                for (int i = 0; i < 6; i++) g.text("天地玄黄宇宙".substring(i, i + 1), x + 46 * M.sin(i * 2.1f + d.time * 5), y - 40 - 60 * i * up, 34, M.alpha(0xFFB8F0A8, a), Gfx.CENTER);
                g.glow(x, y - 140, 240, M.alpha(0xFF7AE88A, 0.4f * a), true);
                break;
        }
    }

    private void icicle(Mesh m, Gfx g, float x, float y, float a, float seed) {
        m.begin(g);
        for (int i = 0; i < 3; i++) {
            float ox = (i - 1) * 24, len = i == 1 ? 150 : 96;
            m.tri(x + ox - 15, y - len, x + ox, y - len, x + ox, y + (i == 1 ? 40 : 0), M.alpha(0xFF9ACBEA, a));
            m.tri(x + ox, y - len, x + ox + 15, y - len, x + ox, y + (i == 1 ? 40 : 0), M.alpha(0xFFF0FAFF, a));
        }
        m.end();
        g.glow(x, y - 60, 120, M.alpha(0xFFBCE4FF, 0.4f * a), true);
    }

    void kid(Gfx g, View v, Mesh m) {
        if (kid.state == Kid.GONE || kid.hidden) return;
        float x = v.sx(kid.x, 0), y = v.sy(kid.y, 0), gy = yard.floor(kid.x, kid.y + 8);
        if (gy > -400) {
            float k = 1 - M.clamp((kid.y - gy) / 460, 0, 0.7f);
            m.begin(g).haze(x, v.sy(gy, 0) + 3, 58 * k, 10 * k, M.alpha(0x90100A28, k * (1 - body.gone)));
            m.end();
        }
        if (body.bloom > 0.02f) g.glow(x, y - 80, 220, M.alpha(0xFF5A6AF0, 0.32f * body.bloom * (1 - body.gone)), true);
        if (kid.act == Kid.WINK || kid.act == Kid.HIDE && kid.t < 0.6f) { // 缩进一颗珠子
            float k = body.gone;
            if (k > 0.05f) marbles.lit(g, m, 7, x, y - 62, 46 * M.sin(M.clamp(k, 0, 1) * M.PI * 0.5f + 0.02f), d.time * 5, M.clamp(k * 1.6f, 0, 1), 1);
        }
        body.size = 1 - 0.5f * body.gone;
        body.draw(g, m, marbles, x, y, 1);
        body.size = 1;
        if (kid.act == Kid.BARE) { // 眼冒金星
            m.begin(g);
            for (int i = 0; i < 5; i++) {
                float a = d.time * 4 + i * M.TAU / 5, sx = body.headX + 46 * M.cos(a), sy = body.headY - 52 + 13 * M.sin(a), r = 7 + 2 * M.sin(a);
                for (int j = 0; j < 5; j++) {
                    float b = j * M.TAU / 5 - M.PI / 2 + a, b1 = b + M.TAU / 10;
                    m.tri(sx + M.cos(b) * r, sy + M.sin(b) * r, sx + M.cos(b1) * r * 0.45f, sy + M.sin(b1) * r * 0.45f, sx + M.cos(b - M.TAU / 10) * r * 0.45f, sy + M.sin(b - M.TAU / 10) * r * 0.45f, 0xFFFFE08A);
                }
                m.disc(sx, sy, r * 0.4f, 0xFFFFE08A);
            }
            m.end();
        }
        if (kid.gripping != null && kid.gripping.state == Yard.AWAY) { // 手里攥着的那块地
            float gx = body.handX + 4 * body.dir, gyy = body.handY - 22;
            g.glow(gx, gyy, 96, 0x90BFE0FF, true);
            on(g, 0, gx, gyy + 2);
            yard.p.at(-200 * 0.13f, 4, 0, 0.13f, 0.13f);
            yard.p.put(YardArt.SOIL0 + kid.gripping.i % 3);
            yard.p.end();
            bubble(g, m, gx, gyy, 30, 0xFFBFE0FF, 1);
            ellipse(g, m, gx, gyy, 40 + 4 * M.sin(d.time * 8), 40 + 4 * M.sin(d.time * 8), 0x90FFF0C0, 2);
        }
        if (kid.act == Kid.FLICK && kid.aim > 0.01f) aim(g, v, m);
        if (d.act == Duel.END) gift(g, v, m);
    }

    /** 一个空心的玻璃珠 */
    void bubble(Gfx g, Mesh m, float x, float y, float r, int c, float a) {
        m.begin(g);
        m.haze(x, y, r, r, M.alpha(c, 0.16f * a));
        m.arc(x, y, r, r * 0.10f, 0, M.TAU, false, M.alpha(M.mix(c, -1, 0.5f), 0.85f * a));
        m.arc(x, y, r * 0.76f, r * 0.15f, 3.5f, 4.7f, true, M.alpha(-1, 0.9f * a));
        m.disc(x - r * 0.30f, y - r * 0.60f, r * 0.07f, M.alpha(-1, a));
        m.arc(x, y, r * 0.80f, r * 0.08f, 0.5f, 1.3f, true, M.alpha(c, a));
        m.end();
    }

    /** 瞄着的虚线：下一颗是滚的还是跳的，看线就知道 */
    private void aim(Gfx g, View v, Mesh m) {
        boolean hop = kid.beat % 2 == 1;
        float x = kid.x + 66 * body.dir, y = kid.y + 34, vx = (kid.stage == 0 ? 690 : 800) * body.dir, vy = hop ? 760 : 60;
        if (kid.linked && kid.t > 0.15f) { // 往门里弹：线从那一头画起
            x = kid.holeB.x;
            y = kid.holeB.y;
            vx = Math.abs(vx) * (d.hero.x * d.world.side > x ? 1 : -1);
            vy = hop ? 620 : 40;
        }
        m.begin(g);
        for (int i = 0; i < 26; i++) {
            for (int k = 0; k < 4; k++) {
                vy -= 1900 * 0.0125f;
                x += vx * 0.0125f;
                y += vy * 0.0125f;
                float f = yard.floor(x, y + 14);
                if (y < f + 34 && vy < 0) {
                    y = f + 34;
                    vy = hop ? 780 : 0;
                }
            }
            float a = kid.aim * (1 - i / 26f) * (0.6f + 0.4f * M.sin(d.time * 14 - i * 0.7f));
            m.disc(v.sx(x, 0), v.sy(y, 0), 5.5f - 0.12f * i, M.alpha(0xFFFFE8B0, a));
        }
        m.end();
    }

    /** 收场：递过来的那颗珠子，绕着人转两圈，落进掌心 */
    private void gift(Gfx g, View v, Mesh m) {
        float t = d.cut;
        if (t < 5.7f) return;
        float hx = d.hero.x * d.world.side, u = M.smooth(6.5f, 7.6f, t), a = M.smooth(5.7f, 6.1f, t), sx = kid.x + 58 * body.dir, sy = kid.y + 84;
        float x = M.lerp(sx, hx + 30 * M.cos(t * 2.2f), u), y = M.lerp(sy, d.hero.y + 128 + 7 * M.sin(t * 2.6f), u) + 60 * M.sin(u * M.PI);
        marbles.lit(g, m, 0, v.sx(x, 0), v.sy(y, 0), 17, t * 0.8f, a, 1);
        if (t > 8 || d.act == Duel.RESULT) for (int i = 0; i < 3; i++) { // 呼噜
            float q = (t * 0.45f + i / 3f) % 1;
            g.text("z", body.headX + 40 + 44 * q, body.headY - 20 - 90 * q, 20 + 14 * q, M.alpha(0xFFF0ECFF, 0.9f * M.sin(q * M.PI)), Gfx.CENTER);
        }
    }

    // ---------------------------------------------------------------- 盖在人前头的

    void over(Gfx g, View v, Mesh m) {
        for (Kid.Orb o : kid.orbs) {
            if (!o.live) continue;
            float x = v.sx(o.x, 0), y = v.sy(o.y, 0), sp = M.hypot(o.vx, o.vy);
            m.begin(g);
            float gy = yard.floor(o.x, o.y);
            if (gy > -200) m.haze(x, v.sy(gy, 0) + 2, o.r * 0.9f, 8, 0x80100A28);
            int c = o.mine ? 0xFFFFE0A0 : Marbles.LIGHT[Math.floorMod(o.cell, 12)];
            if (sp > 60) m.line(x, y, x - o.vx / sp * (o.mine ? 190 : 96), y + o.vy / sp * (o.mine ? 190 : 96), o.r * 1.5f, 0, M.alpha(c, o.mine ? 0.7f : 0.38f), 0);
            m.end();
            marbles.lit(g, m, o.cell, x, y, o.r, o.spin, M.smooth(0, 0.12f, o.t), o.mine ? 1.2f : 0.7f);
        }
        arm(g, v, m);
        for (Kid.Wave w : kid.waves) { // 贴地卷过来的震波
            if (!w.live) continue;
            float gy = yard.floor(w.x, 30);
            if (gy < -20) continue;
            float x = v.sx(w.x, 0), y = v.sy(gy, 0), h = 74 * (1 - 0.5f * w.t), s = Math.signum(w.v);
            m.begin(g);
            for (int i = 0; i < 3; i++) { // 尾巴拖得又长又细，浪头往前卷
                float q = 1 - 0.24f * i, bx = x - s * 8 * i;
                int c = M.alpha(i == 0 ? 0xFF6A7AD0 : i == 1 ? 0xFFB8C4FF : -1, 0.62f + 0.12f * i);
                m.bend(bx - s * (190 - 40 * i), y + 5, bx - s * 70, y + 4, bx - s * 12, y - h * 0.42f * q, 1, 34 * q, c);
                m.bend(bx - s * 12, y - h * 0.42f * q, bx + s * 14 * q, y - h * 0.95f * q, bx + s * 48 * q, y - h * 0.72f * q, 34 * q, 1, c);
            }
            m.end();
            g.glow(x, y - 30, 130, 0x708A9AFF, true);
        }
        if (kid.dropped >= 0) { // 脱手的那坨地，正往他头上落
            float u = 1 - kid.dropped / 0.42f;
            yard.chunk(g, v, yard.blocks[0], kid.droppedX, M.lerp(kid.droppedY + 640, kid.droppedY + 150, u * u), 0.52f, 0.2f * M.sin(u * 9), 1);
        }
        finger(g, v);
        for (int i = 0; i < 4; i++) if (d.gigT[i] < 1.3f) {
            float t = d.gigT[i], a = M.smooth(1.3f, 0.8f, t) * M.smooth(0, 0.12f, t);
            g.text("嘻嘻", v.sx(d.gigX[i], 0) + 8 * M.sin(t * 9), v.sy(d.gigY[i] + 46 * t, 0), 34, M.alpha(0xFFFFF0D8, a), Gfx.CENTER);
        }
    }

    /** 从另一头伸出来的那只手：大袖子裹着拳头 */
    private void arm(Gfx g, View v, Mesh m) {
        if (kid.act != Kid.PAIR || kid.holeB.open < 0.3f) return;
        Kid.Hole h = kid.holeB;
        float x = v.sx(h.x, 0), y = v.sy(h.y, 0), k = kid.reaching, s = kid.reachDir;
        Puppet p = body.p;
        if (k <= 0.01f) { // 要从哪边出来，先亮一道
            float u = M.smooth(0.5f, 1, h.open);
            m.begin(g);
            for (int i = 0; i < 3; i++) {
                float q = (d.time * 2.4f + i / 3f) % 1, ax = x + s * (30 + 150 * q);
                m.line(ax - s * 16, y - 20, ax, y, 5, M.alpha(0xFFFFB08A, 0.8f * u * M.sin(q * M.PI)));
                m.line(ax - s * 16, y + 20, ax, y, 5, M.alpha(0xFFFFB08A, 0.8f * u * M.sin(q * M.PI)));
            }
            m.end();
            return;
        }
        p.begin(g, KidBody.BODY, x, y, 1);
        p.rimColor = 0xFFFFE2B8;
        p.at(0, 0, 0, s, 1);
        float len = Kid.REACH * k, q = 0.96f * M.clamp(0.35f + 0.65f * k, 0.35f, 1);
        p.push();
        p.at(len - 44, 0, -M.PI / 2 + 0.05f, 1.45f, 1.45f);
        p.put(KidArt.P_FIST);
        p.pop();
        p.at(Math.max(0, len - 34 - 186 * q), 0, 1.934f, 1.12f * q, q);
        p.put(KidArt.SLEEVE);
        p.end();
        m.begin(g);
        for (int i = 0; i < 3; i++) m.line(x + s * (len - 200 - 40 * i), y - 34 + 30 * i, x + s * (len - 40), y - 30 + 28 * i, 0, 4 * k, 0, M.alpha(-1, 0.4f * k));
        m.end();
    }

    /** 从天上伸下来的手 */
    private void finger(Gfx g, View v) {
        float night = d.night;
        if (kid.finger >= 0) {
            float t = kid.fingerT, in = M.smooth(0, 0.4f, t), out = M.smooth(Kid.TRACK + Kid.LOCK + 0.55f, Kid.TRACK + Kid.LOCK + 0.25f, t), hit = M.smooth(Kid.TRACK + Kid.LOCK - 0.05f, Kid.TRACK + Kid.LOCK + 0.02f, t);
            float y = M.lerp(M.lerp(1150, 640, in), 330, hit) + 14 * M.sin(t * 5) * (1 - hit) + (kid.fingerBeat == 1 ? 40 * M.smooth(Kid.TRACK, Kid.TRACK + Kid.LOCK, t) : 0) + 700 * (1 - out);
            int part = kid.fingerBeat == 0 ? KidArt.G_PRESS : kid.fingerBeat == 1 ? KidArt.G_READY : KidArt.G_SNAP;
            float rot = part == KidArt.G_PRESS ? M.PI / 2 : part == KidArt.G_READY ? M.PI * 0.94f : M.PI / 2 - 0.12f;
            d.giant.hand(g, v, part, kid.fingerX + (part == KidArt.G_READY ? 60 : 30), y, 0.92f, rot, false, 1, night);
        }
        if (Math.abs(yard.tilt) > 0.01f || kid.act == Kid.TILT) { // 捏着院子一头，慢慢往上抬
            float dir = kid.tiltDir, in = kid.act == Kid.TILT ? M.smooth(0, 0.7f, kid.t) * M.smooth(5.9f, 5.4f, kid.t) : 0;
            if (in > 0.01f) {
                float x = dir > 0 ? Math.max(-210, d.seenL + 40) - 420 * (1 - in) : Math.min(Yard.WIDE + 210, d.seenR - 40) + 420 * (1 - in);
                d.giant.hand(g, v, KidArt.G_HOLD, x, -40, 1.25f, dir > 0 ? -0.15f : 0.15f, dir > 0, 1, night);
            }
        }
    }

    // ---------------------------------------------------------------- 玻璃：须弥以后，人就在珠子里头

    private float white;

    float white() {
        return white;
    }

    private final float[] shardX = new float[42], shardY = new float[42];

    void glass(Gfx g, Mesh m, float w, float h) {
        float n = d.night * (d.act == Duel.BROKEN || d.act == Duel.END ? 0 : 1);
        if (n > 0.02f && d.orb > 2) {
            m.begin(g);
            m.arc(w / 2, h / 2, w * 0.545f, 26, 3.55f, 4.25f, true, M.alpha(0xFFD8E0FF, 0.16f * n)); // 屏边两道大反光
            m.arc(w / 2, h / 2, w * 0.565f, 12, 0.35f, 0.95f, true, M.alpha(0xFFD8E0FF, 0.14f * n));
            m.end();
        }
        for (int i = 0; i < d.crackAge.length; i++) { // 指头弹过的地方，玻璃上裂一片
            float age = d.crackAge[i];
            if (age > 60 || n < 0.02f) continue;
            float x = d.px(d.crackX[i]), y = d.py(600), hot = M.smooth(0.8f, 0, age), a = n * M.lerp(0.34f, 1, hot), r0 = (70 + 60 * d.crackN[i]) * (0.4f + 0.6f * M.smooth(0, 0.12f, age));
            m.begin(g);
            int rays = 9 + 3 * d.crackN[i];
            for (int k = 0; k < rays; k++) {
                float ang = k * M.TAU / rays + 0.5f * M.hash(i * 40 + k), r = r0 * (0.6f + 0.8f * M.hash(i * 40 + k * 3 + 1)), px = x, py = y;
                for (int q = 1; q <= 3; q++) {
                    float na = ang + 0.24f * (M.hash(i * 40 + k * 7 + q) - 0.5f), nx = x + M.cos(na) * r * q / 3, ny = y + M.sin(na) * r * q / 3;
                    m.line(px, py, nx, ny, 2.6f - 0.6f * q, 2.0f - 0.6f * q, M.alpha(-1, a), M.alpha(0xFFC8D4FF, a * 0.8f));
                    px = nx;
                    py = ny;
                }
                float a1 = (k + 1) * M.TAU / rays, rr = r0 * (0.34f + 0.2f * (k % 3));
                m.line(x + M.cos(ang) * rr, y + M.sin(ang) * rr, x + M.cos(a1) * rr, y + M.sin(a1) * rr, 1.2f, M.alpha(-1, a * 0.7f));
            }
            m.end();
            if (hot > 0.01f) g.glow(x, y, 240, M.alpha(0xFFD8E4FF, 0.8f * hot), true);
        }
        if ((d.act == Duel.BROKEN || d.act == Duel.END) && d.glass < 3.2f) { // 珠子破了：满屏的玻璃往下落
            float t = d.glass;
            Puppet p = body.p;
            for (int i = 0; i < 42; i++) {
                float vx = (M.hash(i * 3) - 0.5f) * 900, vy = -560 * M.hash(i * 5 + 1) - 60, x = w * M.hash(i * 7 + 2) + vx * t, y = h * (0.1f + 0.7f * M.hash(i * 11 + 3)) + vy * t + 620 * t * t, k = 0.5f + 1.5f * M.hash(i * 13);
                if (y > h + 200) continue;
                p.begin(g, KidBody.BODY, x, y, k);
                p.rimGain = 0;
                p.alpha = M.smooth(3.2f, 2.4f, t);
                p.at(0, 0, t * 5 * (M.hash(i * 17) - 0.5f) + i, 1, 0.25f + 0.75f * Math.abs(M.cos(t * 4 * M.hash(i * 19) + i)));
                p.put(KidArt.SHARD0 + i % 6);
                p.end();
            }
            p.rimGain = 1;
        }
        white = d.act == Duel.BROKEN ? 0.9f * M.smooth(0.22f, 0, d.cut) : d.act == Duel.END ? M.smooth(0.10f, 0.9f, d.cut) * M.smooth(1.9f, 0.95f, d.cut) : d.act == Duel.SHIFT ? 0.8f * M.smooth(8.45f, 8.65f, d.cut) * M.smooth(9.0f, 8.65f, d.cut) : 0;
    }

    // ---------------------------------------------------------------- 登场特写、题名

    void film(Gfx g, Mesh m, float w, float h) {
        if (d.act == Duel.ENTER) {
            float t = d.cut, a = M.smooth(1.65f, 1.85f, t) * M.smooth(Duel.INTRO - 1.1f, Duel.INTRO - 1.45f, t);
            if (a > 0.005f) {
                float u = M.smooth(1.6f, Duel.INTRO - 0.9f, t), k = Math.max(w / 1672, h / 941) * M.lerp(1.24f, 1.04f, u), pw = 1672 * k, ph = 941 * k, x = w / 2 - pw / 2 + 26 * (1 - u), y = h / 2 - ph / 2;
                yard.image(g, shot, 0, 0, 1672, 941, x, y, x + pw, y + ph, M.alpha(-1, a), M.alpha(-1, a));
                m.begin(g);
                m.quad(-4, h - 330, w + 4, h - 330, w + 4, h + 4, -4, h + 4, 0x000A0616, 0x000A0616, M.alpha(0xE00A0616, a), M.alpha(0xE00A0616, a));
                m.end();
                name(g, m, w * 0.865f, "芥", "子", "罐子里十二处天地，还差你一颗", t - 2.35f, a);
                bars(g, w, h, 64 * a);
            }
            float in = M.smooth(0.55f, 0, t);
            if (in > 0) g.rect(-4, -4, w + 4, h + 4, M.alpha(0xFF0A0616, in));
        } else if (d.act == Duel.SHIFT) {
            float t = d.cut, a = M.smooth(4.9f, 5.2f, t) * M.smooth(7.2f, 6.8f, t);
            if (a > 0.005f) name(g, m, w * 0.17f, "须", "弥", "你在珠子里，珠子在他手里", t - 5.0f, a);
            bars(g, w, h, 64 * M.smooth(0, 0.5f, t) * M.smooth(Duel.TURNED, Duel.TURNED - 0.5f, t));
        } else if (d.act == Duel.END) {
            float t = d.cut, a = M.smooth(8.4f, 9.2f, t) * M.smooth(Duel.ENDING, Duel.ENDING - 0.5f, t);
            bars(g, w, h, 64 * M.smooth(0.8f, 1.6f, t));
            if (a > 0.005f) {
                g.text("他睡着了", w / 2, 150, 46, M.alpha(0xFFFFF6E8, a), Gfx.CENTER);
                g.text("第十三颗，他给了你", w / 2, 194, 26, M.alpha(0xD0FFF0DC, a * M.smooth(9.4f, 10.2f, t)), Gfx.CENTER);
            }
        }
    }

    private void bars(Gfx g, float w, float h, float b) {
        if (b < 0.5f) return;
        g.rect(-4, -4, w + 4, b, 0xFA060410);
        g.rect(-4, h - b, w + 4, h + 4, 0xFA060410);
    }

    private void name(Gfx g, Mesh m, float x, String a0, String b0, String line, float t, float a) {
        float in = M.smooth(0, 0.30f, t), in2 = M.smooth(0.16f, 0.46f, t);
        g.glow(x, 400, 330, M.alpha(0xFF060414, 0.62f * a * in), false);
        g.text(a0, x + 5, 330 + 24 * (1 - in), 190, M.alpha(0xB0060414, in * a), Gfx.CENTER);
        g.text(a0, x, 324 + 24 * (1 - in), 190, M.alpha(0xFFFFF4DC, in * a), Gfx.CENTER);
        g.text(b0, x + 5, 530 + 24 * (1 - in2), 190, M.alpha(0xB0060414, in2 * a), Gfx.CENTER);
        g.text(b0, x, 524 + 24 * (1 - in2), 190, M.alpha(0xFFFFF4DC, in2 * a), Gfx.CENTER);
        float half = 170 * M.smooth(0.3f, 0.9f, t);
        m.begin(g);
        m.line(x - half, 566, x + half, 566, 2, M.alpha(0xFFBFD0FF, a));
        m.end();
        g.text(line, x, 602, 25, M.alpha(0xFFE8E4FF, a * M.smooth(0.5f, 1, t)), Gfx.CENTER);
    }

    // ---------------------------------------------------------------- 结算

    private int ticks;

    void settle() {
        ticks = Math.max(1, Math.round(d.fought * 10));
        d.record = d.skim.boutTime(Skim.KID, ticks);
    }

    void choose(float x, float y) {
        float w = d.width;
        if (Math.abs(y - 622) > 52) return;
        if (Math.abs(x - (w / 2 - 150)) < 130) d.skim.startBout(Skim.KID);
        else if (Math.abs(x - (w / 2 + 150)) < 130) d.skim.leaveBout();
    }

    void result(Gfx g, Mesh m, float w, float h) {
        float t = d.cut, a = M.smooth(0, 0.5f, t), cx = w / 2;
        g.rect(-4, -4, w + 4, h + 4, M.alpha(0x780C0618, a));
        g.glow(cx, 300, 520, M.alpha(0xFF9AB0FF, 0.20f * a), true);
        m.begin(g);
        Menu.rule(m, cx, 190, 300 * M.smooth(0, 0.8f, t), 0xFFBFD0FF, a);
        Menu.rule(m, cx, 470, 360 * M.smooth(0.2f, 1, t), 0xFFFFFFFF, a * 0.6f);
        float k = M.smooth(0.4f, 0.8f, t);
        for (int i = 0; i < 2; i++) Menu.plaque(m, cx + (i == 0 ? -150 : 150), 622, 122, 40, i == 0 ? 0xFFE8DCFF : 0xFFA898C0, k, i == 0 ? 0.6f + 0.6f * M.sin(d.time * 2.6f) : 0);
        m.end();
        Hud.text(g, "芥 子", cx, 150, 64, M.alpha(0xFFFFFFFF, a), Gfx.CENTER);
        Hud.text(g, "睡 着 了", cx, 244, 30, M.alpha(0xFFD8E0FF, a), Gfx.CENTER);
        Hud.text(g, Menu.time(ticks), cx, 382, 132 * (1 + 0.25f * (1 - M.smooth(0.2f, 0.6f, t))), M.alpha(0xFFFFFFFF, M.smooth(0.2f, 0.5f, t)), Gfx.CENTER);
        if (d.record) Hud.text(g, "新纪录", cx, 438, 34, M.alpha(0xFFFFD884, M.smooth(0.7f, 1, t)), Gfx.CENTER);
        else Hud.text(g, "最快 " + Menu.time(d.skim.bestTime(Skim.KID)), cx, 436, 26, M.alpha(0xB0FFFFFF, a), Gfx.CENTER);
        String rank = d.lost == 0 ? "无瑕" : d.fell == 0 ? "从容" : d.fell < 3 ? "险胜" : "缠了他很久";
        Hud.text(g, rank, cx, 540, 56, M.alpha(d.lost == 0 ? 0xFFFFE6A8 : 0xFFF0E8FF, M.smooth(0.9f, 1.3f, t)), Gfx.CENTER);
        Hud.text(g, "再 战", cx - 150, 634, 34, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
        Hud.text(g, "返 回", cx + 150, 634, 34, M.alpha(0xE0FFFFFF, k), Gfx.CENTER);
    }
}
