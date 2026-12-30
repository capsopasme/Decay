package io.github.capsopasme.decay.game;

/**
 * 捡来的飞行道具：揣着的时候，普攻键远处扔的不再是飞镖，扔的是它，用完为止。
 * 跳星——落地一弹一弹地往前砸；焚符——贴上去，过一息炸开，贴得越多炸得越狠；
 * 裂棱——半路碎成五色的一把棱片；引雷——打中一个，电光接着往旁边蹿。
 * 坐标记世界坐标；vx 是比主角快多少。
 */
final class Darts {
    /** 一回给几发、最多揣几发 */
    static final int LOAD = 10, FULL = 20;
    private static final int SHARD = -1, MOST = 56, ZAPS = 24, SPLASHES = 16, TRAIL = 9, SEEN = 8;
    private static final float FUSE_TIME = 0.45f, STAR_G = 2500;
    /** 裂开的五片各是什么颜色 */
    private static final int[] PRISM = {0xFFFF9AC8, 0xFFFFD77A, 0xFFF2FBFF, 0xFF8CF4C8, 0xFFB79CFF};

    private final Skim game;
    /** 眼下揣着哪一样（{@link Loot} 的编号），-1 没有；还剩几发 */
    int kind = -1, ammo;
    /** 刚捡到 */
    float fresh = 9;
    /** 扔出去几发、打中几回（自检用） */
    int thrown, struck;

    private static final class Dart {
        boolean live, stuck;
        int kind, bounces, tint;
        float x, y, vx, vy, age, spin, fuse, offX, offY;
        Object on;
        final Object[] seen = new Object[SEEN];
        int hits, past;
        final float[] tx = new float[TRAIL], ty = new float[TRAIL];
        float since;
    }

    private final Dart[] darts = new Dart[MOST];
    private final float[] zx0 = new float[ZAPS], zy0 = new float[ZAPS], zx1 = new float[ZAPS], zy1 = new float[ZAPS], zage = new float[ZAPS];
    private final float[] sx = new float[SPLASHES], sy = new float[SPLASHES], sage = new float[SPLASHES], ssize = new float[SPLASHES];
    private final int[] skind = new int[SPLASHES];
    private int nextZap, nextSplash;

    Darts(Skim game) {
        this.game = game;
        for (int i = 0; i < MOST; i++) darts[i] = new Dart();
        clear();
    }

    void clear() {
        kind = -1;
        ammo = 0;
        fresh = 9;
        for (Dart d : darts) d.live = false;
        for (int i = 0; i < ZAPS; i++) zage[i] = 9;
        for (int i = 0; i < SPLASHES; i++) sage[i] = 9;
    }

    boolean armed() {
        return kind >= 0 && ammo > 0;
    }

    void take(int k) {
        ammo = k == kind ? Math.min(FULL, ammo + LOAD) : LOAD;
        kind = k;
        fresh = 0;
    }

    private Dart spare() {
        for (Dart d : darts) if (!d.live) {
            d.live = true;
            d.stuck = false;
            d.on = null;
            d.age = d.spin = d.since = 0;
            d.bounces = d.hits = d.past = 0;
            java.util.Arrays.fill(d.seen, null);
            return d;
        }
        return null;
    }

    /** 从手里扔出去一发 */
    void launch(Runner h) {
        if (!armed()) return;
        Dart d = spare();
        if (d != null) {
            d.kind = kind;
            d.x = h.x + 56;
            d.y = h.y + 96;
            d.vy = 0;
            if (kind == Loot.STAR) {
                d.vx = 760;
                d.vy = 340;
            } else if (kind == Loot.FUSE) d.vx = 1300;
            else if (kind == Loot.PRISM) {
                d.vx = 1150;
                d.vy = 30;
            } else d.vx = 2000;
            if (game.boss() && kind != Loot.STAR) { // 头目常在高处：出手就朝着它
                Titan b = game.titan;
                float a = M.clamp((float) Math.atan2(b.y - d.y, Math.max(160, b.x - d.x)), -0.5f, 0.75f);
                d.vy = d.vx * (float) Math.tan(a);
            }
            thrown++;
        }
        game.tune.play(Cue.DART, kind - Loot.STAR);
        if (--ammo <= 0) kind = -1;
    }

    // ---------------------------------------------------------------- 碰上什么

    private static boolean seen(Dart d, Object o) {
        for (int i = 0; i < SEEN; i++) if (d.seen[i] == o) return true;
        return false;
    }

    private static void mark(Dart d, Object o) {
        d.seen[d.hits++ % SEEN] = o;
    }

    private static boolean soft(Peril p) {
        return p.live && !p.back && p.brittle();
    }

    /** 离 (x,y) 不到 r 的头一样能打的：小怪、头目、打得碎的东西 */
    private Object touching(Dart d, float x, float y, float r) {
        for (Mob m : game.mobs) if (m.live && !seen(d, m) && Math.abs(m.x - x) < m.reach() + r && Math.abs(m.midY() - y) < (m.elite() ? 120 : 46) + r) return m;
        if (game.boss() && !seen(d, game.titan) && (game.titan.touch(x, y) || game.titan.touch(x + r, y))) return game.titan;
        for (Peril p : game.perils) if (soft(p) && !seen(d, p) && Math.abs(p.x - x) < 36 + r && Math.abs(Knack.center(p) - y) < 56 + r) return p;
        return null;
    }

    private float atX(Object o) {
        return o instanceof Mob ? ((Mob) o).x : o instanceof Peril ? ((Peril) o).x : game.titan.x;
    }

    private float atY(Object o) {
        return o instanceof Mob ? ((Mob) o).midY() : o instanceof Peril ? Knack.center((Peril) o) : game.titan.y;
    }

    private void damage(Object o, int mob, int boss, float x, float y) {
        struck++;
        if (o instanceof Mob) game.strike((Mob) o, mob);
        else if (o instanceof Peril) game.shatter((Peril) o, true);
        else game.titan.hit(boss, x, y);
    }

    /** 一圈里的全挨一下 */
    private void blast(float x, float y, float r, int mob, int boss) {
        for (Mob m : game.mobs) if (m.live && M.hypot(m.x - x, m.midY() - y) < r + m.reach()) {
            struck++;
            game.strike(m, mob);
        }
        for (Peril p : game.perils) if (soft(p) && M.hypot(p.x - x, Knack.center(p) - y) < r + 20) {
            struck++;
            game.shatter(p, true);
        }
        Titan b = game.titan;
        if (game.boss() && M.hypot(b.x - x, b.y - y) < r + b.girth() * 0.8f) {
            struck++;
            b.hit(boss, M.clamp(x, b.x - b.girth() * 0.5f, b.x + b.girth() * 0.5f), y);
        }
    }

    private void splash(int k, float x, float y, float size) {
        int i = nextSplash = (nextSplash + 1) % SPLASHES;
        skind[i] = k;
        sx[i] = x;
        sy[i] = y;
        ssize[i] = size;
        sage[i] = 0;
    }

    private void zap(float x0, float y0, float x1, float y1) {
        int i = nextZap = (nextZap + 1) % ZAPS;
        zx0[i] = x0;
        zy0[i] = y0;
        zx1[i] = x1;
        zy1[i] = y1;
        zage[i] = 0;
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt) {
        fresh += dt;
        for (int i = 0; i < ZAPS; i++) zage[i] += dt;
        for (int i = 0; i < SPLASHES; i++) sage[i] += dt;
        Runner h = game.hero;
        for (Dart d : darts) {
            if (!d.live) continue;
            d.age += dt;
            d.spin += dt;
            if (d.stuck) {
                stuck(d, dt);
                continue;
            }
            if ((d.since += dt) > 0.012f) {
                d.since = 0;
                System.arraycopy(d.tx, 0, d.tx, 1, TRAIL - 1);
                System.arraycopy(d.ty, 0, d.ty, 1, TRAIL - 1);
                d.tx[0] = d.x;
                d.ty[0] = d.y;
                if (d.past < TRAIL) d.past++;
            }
            if ((d.kind == Loot.FUSE || d.kind == Loot.BOLT) && d.age > 0.06f) seek(d, dt);
            float py = d.y;
            if (d.kind == Loot.STAR) d.vy -= STAR_G * dt;
            d.x += (d.vx + h.pace) * dt;
            d.y += d.vy * dt;
            if (d.x > h.x + 1900 || d.x < h.x - 500 || d.y < game.footing - 700) {
                d.live = false;
                continue;
            }
            switch (d.kind) {
                case Loot.STAR:
                    star(d, py);
                    break;
                case Loot.FUSE:
                    fuse(d);
                    break;
                case Loot.PRISM:
                    prism(d);
                    break;
                case Loot.BOLT:
                    bolt(d);
                    break;
                default:
                    shard(d);
                    break;
            }
        }
    }

    /** 往前头最近的那个身上拐 */
    private void seek(Dart d, float dt) {
        float bx = 0, by = 0, best = 720;
        if (game.boss()) {
            bx = game.titan.x;
            by = game.titan.y;
            best = 0;
        }
        for (Mob m : game.mobs) if (m.live && m.x > d.x - 20 && m.x - d.x < best && Math.abs(m.midY() - d.y) < 320) {
            best = m.x - d.x;
            bx = m.x;
            by = m.midY();
        }
        if (best >= 720) return;
        float t = Math.max(0.05f, (bx - d.x) / Math.max(400, d.vx)), want = M.clamp((by - d.y) / t, -1300, 1300);
        d.vy = M.approach(d.vy, want, d.kind == Loot.BOLT ? 22 : 12, dt);
    }

    private void star(Dart d, float py) {
        Object o = touching(d, d.x, d.y, 26);
        if (o != null) {
            damage(o, 22, 13, d.x, d.y);
            mark(d, o);
            splash(Loot.STAR, d.x, d.y, 0.8f);
            if (o == game.titan) { // 撞在头目身上弹回来一点
                d.vx = -260;
                d.vy = 640;
            }
        }
        float g = game.road.ground(d.x, py + 6);
        if (g > Road.NONE && d.vy < 0 && d.y - 20 <= g) {
            d.y = g + 20;
            d.vy = Math.max(-d.vy * 0.80f, 700);
            d.bounces++;
            java.util.Arrays.fill(d.seen, null); // 弹起来以后同一个还能再砸一回
            splash(Loot.STAR, d.x, g, 1);
            blast(d.x, g + 40, 120, 14, 6);
            game.motes.burst(Motes.CHIP, d.x, g + 8, 7, 420, h().pace, 9, 0.45f, 0xFF9CF8E0, 0xFF2AC8A8);
            game.jolt(0.14f, 0);
            game.tune.play(Cue.BURST, 2);
            if (d.bounces >= 4) d.live = false;
        }
        if (d.age > 2.6f) d.live = false;
    }

    private Runner h() {
        return game.hero;
    }

    private void fuse(Dart d) {
        Object o = touching(d, d.x, d.y, 18);
        if (o != null) {
            d.stuck = true;
            d.on = o;
            d.fuse = FUSE_TIME;
            d.offX = M.clamp(d.x - atX(o), -60, 60) + game.rng.range(-14, 14);
            d.offY = M.clamp(d.y - atY(o), -70, 70) + game.rng.range(-18, 18);
            game.motes.ring(d.x, d.y, 60, 0.2f, 5, h().pace, 0xFFFFD070);
            game.tune.play(Cue.TICK, 1);
        } else if (d.age > 0.75f) explode(d, 1);
    }

    private void stuck(Dart d, float dt) {
        Object o = d.on;
        boolean there = o instanceof Mob ? ((Mob) o).live : o instanceof Peril ? ((Peril) o).live : game.boss();
        if (there) {
            d.x = atX(o) + d.offX;
            d.y = atY(o) + d.offY;
        }
        if ((d.fuse -= dt) <= 0) {
            int n = 1;
            for (Dart q : darts) if (q != d && q.live && q.stuck && q.on == o) { // 同一个身上的符一起炸
                q.live = false;
                n++;
            }
            explode(d, n);
        }
    }

    private void explode(Dart d, int n) {
        d.live = false;
        float more = 1 + 0.18f * (n - 1);
        splash(Loot.FUSE, d.x, d.y, Math.min(1.7f, more));
        blast(d.x, d.y, 150 * Math.min(1.6f, more), 26 * n, 14 * n + 4 * (n - 1));
        game.motes.burst(Motes.SPARK, d.x, d.y, 14 + 4 * n, 760, h().pace, 4.5f, 0.45f, 0xFFFFF0C0, 0xFFFF8A30);
        game.jolt(0.22f + 0.1f * n, 2);
        game.lens.split(3 + n);
        game.tune.play(Cue.BURST, 0);
    }

    private void prism(Dart d) {
        Object o = touching(d, d.x, d.y, 22);
        if (o == null && d.age < 0.24f) return;
        if (o != null) {
            damage(o, 10, 6, d.x, d.y);
            mark(d, o);
        }
        d.live = false;
        float aim = (float) Math.atan2(d.vy, d.vx);
        for (int i = 0; i < 5; i++) {
            Dart s = spare();
            if (s == null) break;
            s.kind = SHARD;
            s.tint = PRISM[i];
            s.x = d.x;
            s.y = d.y;
            float a = aim + (i - 2) * 0.20f;
            s.vx = M.cos(a) * 1500;
            s.vy = M.sin(a) * 1500;
            if (o != null) mark(s, o);
        }
        splash(Loot.PRISM, d.x, d.y, 1);
        game.motes.ring(d.x, d.y, 130, 0.25f, 7, h().pace, 0xFFDDF4FF);
        game.tune.play(Cue.BURST, 1);
    }

    private void shard(Dart d) {
        Object o = touching(d, d.x, d.y, 16);
        if (o != null) { // 穿过去，同一个只碰一回
            mark(d, o);
            damage(o, 8, 3, d.x, d.y);
            game.motes.burst(Motes.SPARK, d.x, d.y, 5, 420, h().pace, 3, 0.25f, 0xFFFFFFFF, d.tint);
        }
        if (d.age > 0.6f) d.live = false;
    }

    private void bolt(Dart d) {
        Object o = touching(d, d.x, d.y, 24);
        if (o == null && d.age < 0.5f) return;
        d.live = false;
        float x = d.x, y = d.y;
        if (o != null) {
            mark(d, o);
            damage(o, 24, 15, x, y);
        }
        for (int jump = 0; jump < 4; jump++) { // 电接着往没挨过的那个身上蹿
            Object next = null;
            float best = o == null && jump == 0 ? 420 : 520, dist;
            for (Mob m : game.mobs) if (m.live && !seen(d, m) && (dist = M.hypot(m.x - x, m.midY() - y)) < best) {
                best = dist;
                next = m;
            }
            for (Peril p : game.perils) if (soft(p) && !seen(d, p) && p.x > h().x - 60 && (dist = M.hypot(p.x - x, Knack.center(p) - y)) < best) {
                best = dist;
                next = p;
            }
            if (game.boss() && !seen(d, game.titan) && M.hypot(game.titan.x - x, game.titan.y - y) - game.titan.girth() < best) next = game.titan;
            if (next == null) break;
            float nx = atX(next), ny = atY(next);
            zap(x, y, nx, ny);
            x = nx;
            y = ny;
            mark(d, next);
            damage(next, 14, 7, x, y);
            game.motes.burst(Motes.SPARK, x, y, 7, 520, h().pace, 3.4f, 0.3f, 0xFFFFFFFF, 0xFF6AB8FF);
        }
        splash(Loot.BOLT, d.x, d.y, 1);
        game.jolt(0.22f, 1);
        game.lens.split(4);
        game.tune.play(Cue.ZAP, 0);
    }

    // ---------------------------------------------------------------- 画

    void draw(Gfx g, View v) {
        float t = game.time;
        for (Dart d : darts) { // 先铺光
            if (!d.live) continue;
            float x = v.sx(d.x, 0), y = v.sy(d.y, 0);
            int c = d.kind == SHARD ? d.tint : d.kind == Loot.FUSE ? 0xFFFFB040 : Gear.HUE[d.kind];
            g.glow(x, y, d.kind == SHARD ? 34 : 74, M.alpha(c, d.kind == SHARD ? 0.45f : 0.55f), true);
        }
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (Dart d : darts) {
            if (!d.live) continue;
            float x = v.sx(d.x, 0), y = v.sy(d.y, 0);
            if (!d.stuck) tail(m, v, d, x, y);
            if (d.kind == Loot.STAR) starShape(m, x, y, d.spin * 14, 31);
            else if (d.kind == Loot.FUSE) paper(m, x, y, d.stuck ? d.offX * 0.008f : -(float) Math.atan2(d.vy, d.vx + h().pace) + 0.12f * M.sin(d.spin * 30), d.stuck ? 1 - d.fuse / FUSE_TIME : -1, d.spin);
            else if (d.kind == Loot.PRISM) prismShape(m, x, y, d.spin * 11, 29);
            else if (d.kind == Loot.BOLT) boltShape(m, x, y, (float) -Math.atan2(d.vy, d.vx + h().pace), t);
            else { // 棱片
                float a = (float) -Math.atan2(d.vy, d.vx + h().pace), cs = M.cos(a), sn = M.sin(a), len = 26 * M.smooth(0.6f, 0.35f, d.age) + 4;
                m.quad(x + cs * len, y + sn * len, x - sn * 6, y + cs * 6, x - cs * len * 0.7f, y - sn * len * 0.7f, x + sn * 6, y - cs * 6, 0xFFFFFFFF, d.tint, M.alpha(d.tint, 0.6f), d.tint);
            }
        }
        for (int i = 0; i < ZAPS; i++) if (zage[i] < 0.22f) lightning(m, v.sx(zx0[i], 0), v.sy(zy0[i], 0), v.sx(zx1[i], 0), v.sy(zy1[i], 0), 1 - zage[i] / 0.22f, i);
        for (int i = 0; i < SPLASHES; i++) if (sage[i] < 0.45f) burst(m, v.sx(sx[i], 0), v.sy(sy[i], 0), sage[i] / 0.45f, ssize[i], skind[i]);
        m.end();
        g.lumen(false);
        for (int i = 0; i < SPLASHES; i++) if (sage[i] < 0.3f && skind[i] == Loot.FUSE) {
            float k = 1 - sage[i] / 0.3f;
            g.glow(v.sx(sx[i], 0), v.sy(sy[i], 0), 260 * ssize[i] * (1.2f - 0.4f * k), M.alpha(0xC0FF9028, k), true);
        }
    }

    private void tail(Mesh m, View v, Dart d, float x, float y) {
        int c = d.kind == SHARD ? d.tint : d.kind == Loot.FUSE ? 0xFFFF9A30 : Gear.HUE[d.kind];
        float px = x, py = y;
        int n = d.kind == SHARD ? Math.min(d.past, 4) : d.past;
        for (int i = 0; i < n; i++) {
            float qx = v.sx(d.tx[i], 0), qy = v.sy(d.ty[i], 0), k = 1 - i / (float) TRAIL, k1 = 1 - (i + 1) / (float) TRAIL;
            float w = d.kind == SHARD ? 7 : d.kind == Loot.STAR ? 22 : d.kind == Loot.BOLT ? 12 : 13;
            m.line(px, py, qx, qy, w * k, w * k1, M.alpha(c, 0.75f * k), M.alpha(c, 0.75f * k1));
            px = qx;
            py = qy;
        }
    }

    /** 八角的星：长短相间 */
    static void starShape(Mesh m, float x, float y, float a, float r) {
        for (int pass = 0; pass < 2; pass++) {
            float grow = pass == 0 ? 1.3f : 1;
            for (int i = 0; i < 8; i++) {
                float t = a + i * M.TAU / 8, len = r * grow * (i % 2 == 0 ? 1.25f : 0.72f), c = M.cos(t), s = M.sin(t), c0 = M.cos(t - 0.42f), s0 = M.sin(t - 0.42f), c1 = M.cos(t + 0.42f), s1 = M.sin(t + 0.42f), in = r * 0.42f * grow;
                if (pass == 0) m.quad(x, y, x + c0 * in, y + s0 * in, x + c * len, y + s * len, x + c1 * in, y + s1 * in, 0xFF062A26);
                else m.quad(x, y, x + c0 * in, y + s0 * in, x + c * len, y + s * len, x + c1 * in, y + s1 * in, 0xFFD8FFF4, 0xFF3CE8C0, i % 2 == 0 ? 0xFF0FB894 : 0xFF08806C, 0xFF2AD8B0);
            }
        }
        m.disc(x, y, r * 0.24f, 0xFFFFFFFF);
    }

    /** 一道黄纸朱砂符；burning 大于 0 是贴上了、在烧引子 */
    private void paper(Mesh m, float x, float y, float rot, float burning, float spin) {
        float pop = burning > 0 ? 1 + 0.18f * burning * M.sin(spin * (20 + 40 * burning)) : 1;
        m.push();
        m.at(x, y, rot + (burning > 0 ? 0 : 1.45f), pop, pop);
        m.rect(-15, -30, 15, 30, 0xFF3A1404);
        m.rect(-12, -27, 12, 27, 0xFFFFF2C0, 0xFFFFC850);
        m.line(0, -20, 0, 20, 3.4f, 0xFFD02818);
        m.line(-8, -17, 8, -17, 3, 0xFFD02818);
        m.bend(-7, -8, 8, -3, -6, 3, 2.8f, 2.2f, 0xFFD02818);
        m.bend(7, 5, -8, 10, 6, 17, 2.8f, 1.6f, 0xFFD02818);
        m.pop();
        if (burning > 0) m.arc(x, y, 40, 3.6f, -M.PI / 2, -M.PI / 2 + M.TAU * burning, false, 0xFFFFE8A0);
    }

    /** 一枚三棱：三个面明暗不同，转起来就闪 */
    static void prismShape(Mesh m, float x, float y, float a, float r) {
        float[] px = new float[3], py = new float[3];
        for (int i = 0; i < 3; i++) {
            px[i] = x + M.cos(a + i * M.TAU / 3) * r;
            py[i] = y + M.sin(a + i * M.TAU / 3) * r;
        }
        for (int i = 0; i < 3; i++) {
            int j = (i + 1) % 3;
            m.line(px[i], py[i], px[j], py[j], 8, 0xFF0C2440);
        }
        m.tri(x, y, px[0], py[0], px[1], py[1], 0xFFF4FDFF);
        m.tri(x, y, px[1], py[1], px[2], py[2], 0xFF8CDCFF);
        m.tri(x, y, px[2], py[2], px[0], py[0], 0xFF4A9CE8);
        for (int i = 0; i < 3; i++) m.line(x, y, px[i], py[i], 2.4f, 0.6f, 0xFFFFFFFF, 0x80FFFFFF);
    }

    /** 雷镖：一支亮白的梭，尾巴上劈着细电 */
    private void boltShape(Mesh m, float x, float y, float a, float t) {
        float c = M.cos(a), s = M.sin(a);
        lightning(m, x - c * 96, y - s * 96, x - c * 16, y - s * 16, 0.8f, (int) (t * 30));
        m.quad(x + c * 40, y + s * 40, x - s * 12, y + c * 12, x - c * 26, y - s * 26, x + s * 12, y - c * 12, 0xFF10204A);
        m.quad(x + c * 33, y + s * 33, x - s * 8, y + c * 8, x - c * 20, y - s * 20, x + s * 8, y - c * 8, 0xFFFFFFFF, 0xFF9AD0FF, 0xFF4A80FF, 0xFFCDE8FF);
    }

    private void lightning(Mesh m, float x0, float y0, float x1, float y1, float k, int seed) {
        float dx = x1 - x0, dy = y1 - y0, l = M.hypot(dx, dy) + 1e-3f, nx = -dy / l, ny = dx / l;
        int n = Math.max(3, Math.min(9, (int) (l / 46))), tick = (int) (game.time * 34);
        for (int pass = 0; pass < 2; pass++) {
            float px = x0, py = y0;
            for (int i = 1; i <= n; i++) {
                float u = i / (float) n, j = i == n ? 0 : (M.hash(seed * 31 + i * 7 + tick) - 0.5f) * 56, qx = x0 + dx * u + nx * j, qy = y0 + dy * u + ny * j;
                if (pass == 0) m.line(px, py, qx, qy, 12 * k + 2, M.alpha(0xFF3A74FF, 0.55f * k));
                else m.line(px, py, qx, qy, 3.6f * k + 1, M.alpha(0xFFF4FAFF, k));
                px = qx;
                py = qy;
            }
        }
    }

    private void burst(Mesh m, float x, float y, float u, float size, int k) {
        float fade = 1 - u, out = 1 - fade * fade;
        if (k == Loot.STAR) { // 地上顶起一丛青晶
            float up = M.smooth(0, 0.25f, u) * M.smooth(1, 0.6f, u);
            for (int i = -2; i <= 2; i++) {
                float bx = x + i * 24 * size, h = (70 - 16 * Math.abs(i)) * up * size;
                if (h < 6) continue;
                Gem.edge(m, bx, y + 6, bx + i * 16 * size, y - h, 11 * size, false, i + 7, Gem.TEAL[0], 3);
                Gem.crystal(m, bx, y + 6, bx + i * 16 * size, y - h, 11 * size, false, i + 7, Gem.TEAL);
            }
            m.push();
            m.at(x, y, 0, 1, 0.3f);
            m.arc(0, 0, (40 + 130 * out) * size, 12 * fade + 1, 0, M.TAU, false, M.alpha(0xFF9CF8E0, fade));
            m.pop();
        } else if (k == Loot.FUSE) { // 一朵炸开的火莲
            float r = (40 + 160 * out) * size;
            m.arc(x, y, r, 18 * fade + 1, 0, M.TAU, false, M.alpha(0xFFFF9030, fade));
            m.arc(x, y, r * 0.66f, 9 * fade + 0.5f, 0, M.TAU, false, M.alpha(0xFFFFF0B0, fade));
            for (int i = 0; i < 9; i++) {
                float a = i * M.TAU / 9 + size, c = M.cos(a), s = M.sin(a), c0 = M.cos(a - 0.25f), s0 = M.sin(a - 0.25f), c1 = M.cos(a + 0.25f), s1 = M.sin(a + 0.25f);
                m.quad(x + c0 * r * 0.35f, y + s0 * r * 0.35f, x + c * r * 1.12f, y + s * r * 1.12f, x + c1 * r * 0.35f, y + s1 * r * 0.35f, x + c * r * 0.2f, y + s * r * 0.2f, M.alpha(0xFFFF7020, fade), M.alpha(0xFFFFE070, fade), M.alpha(0xFFFF7020, fade), M.alpha(0xFFFFFFFF, fade));
            }
            if (u < 0.3f) m.disc(x, y, 60 * size * (1 - u / 0.3f), 0xF0FFF8E0);
        } else if (k == Loot.PRISM) {
            for (int i = 0; i < 5; i++) {
                float a = i * M.TAU / 5 - 1.2f;
                Gem.twinkle(m, x + M.cos(a) * 60 * out, y + M.sin(a) * 60 * out, 20 * fade, a, PRISM[i]);
            }
        } else {
            m.arc(x, y, 30 + 80 * out, 7 * fade + 0.5f, 0, M.TAU, false, M.alpha(0xFF9AD0FF, fade));
            Gem.twinkle(m, x, y, 70 * fade, 0.4f, M.alpha(0xFFFFFFFF, fade));
        }
    }

    void shift(float dx) {
        for (Dart d : darts) {
            d.x += dx;
            for (int i = 0; i < TRAIL; i++) d.tx[i] += dx;
        }
        for (int i = 0; i < ZAPS; i++) {
            zx0[i] += dx;
            zx1[i] += dx;
        }
        for (int i = 0; i < SPLASHES; i++) sx[i] += dx;
    }
}
