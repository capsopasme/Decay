package io.github.capsopasme.decay.game;

/**
 * 自己操控的三样飞行道具，手感各不相同（坐骑是它带着你飞，这三样是你自己飞）：
 * 风鸢，按住往上、松手往下，像放风筝反过来；鹤翼，半空里想扇几下扇几下；
 * 御剑，踩一口长剑平着飞，上划下划换高低三层，剑锋过处什么都斩开。
 * 起飞以后前头的天上摆一路光屑，照着各自的飞法去吃。
 */
final class Soar {
    private static final float[] SPAN = {9.0f, 9.0f, 8.0f};
    /** 御剑的三层，比脚下的路高出多少 */
    private static final float[] LANE = {86, 250, 420};
    /** 风鸢和鹤翼最高飞到路面以上多少 */
    private static final float CEIL = 500;

    private final Skim game;
    /** Loot.KITE / CRANE / SWORD；没有是 -1 */
    int kind = -1;
    float t, span;
    private float base, x, beat = 9, nextLight;
    int lane;
    private int lit;
    private int flapSeen;

    private static final int PAST = 90;
    private final float[] px = new float[PAST], py = new float[PAST];
    private int head;
    /** 风鸢自己的位置：跟着人，慢半拍 */
    private float kx, ky, tiltK;
    /** 散下来的羽毛和剑光 */
    private static final int BITS = 70;
    private final float[] bx = new float[BITS], by = new float[BITS], bu = new float[BITS], bv = new float[BITS], bt = new float[BITS], bl = new float[BITS], bs = new float[BITS];
    private int nextBit;
    private final Rng rng = new Rng(2024);
    private final float[] p = new float[2];

    Soar(Skim game) {
        this.game = game;
    }

    boolean on() {
        return kind >= 0;
    }

    boolean sword() {
        return kind == Loot.SWORD;
    }

    void clear() {
        if (kind >= 0 && game.hero != null) game.hero.aero = 0;
        kind = -1;
        for (int i = 0; i < BITS; i++) bt[i] = bl[i] = 0;
    }

    void begin(int k) {
        Runner h = game.hero;
        if (kind == k) { // 同一样又捡着一个：接着飞
            span += SPAN[k - Loot.KITE] * 0.6f;
            return;
        }
        if (kind >= 0) drop(false);
        kind = k;
        t = 0;
        span = SPAN[k - Loot.KITE];
        beat = 9;
        float g = game.road.hill(h.x);
        base = g > Road.NONE ? g : game.footing;
        nextLight = h.x + 1500;
        lit = 0;
        for (int i = 0; i < PAST; i++) {
            px[i] = h.x;
            py[i] = h.y;
        }
        head = 0;
        h.crouching = false;
        flapSeen = h.flaps;
        if (k == Loot.SWORD) {
            lane = 1;
            x = h.x;
            h.board(Runner.SURF);
        } else {
            h.aero = k == Loot.KITE ? Runner.KITE : Runner.CRANE;
            h.aeroTop = base + CEIL;
            h.fling(k == Loot.KITE ? 900 : 1100, false);
            kx = h.x - 70;
            ky = h.y + 286;
        }
        game.slow(0.3f, 0.3f);
        game.lens.rush(0.07f);
        game.lens.split(5);
        game.scape.flashColor = M.mix(Gear.HUE[k], 0xFFFFFFFF, 0.6f);
        game.scape.flash = 0.3f;
        game.jolt(0.35f, 2);
        game.surge(1, -80, -420);
        for (int i = 0; i < 22; i++) feather(h.x + rng.range(-60, 60), h.y + rng.range(20, 150), rng.range(-420, 420), rng.range(-200, 520));
    }

    /** 御剑的时候上划下划走这儿：换一层 */
    void steer(int d) {
        if (kind != Loot.SWORD) return;
        int to = Math.max(0, Math.min(2, lane + d));
        if (to == lane) return;
        lane = to;
        game.tune.play(Cue.WHOOSH, 0);
        game.lens.rush(0.025f);
        for (int i = 0; i < 6; i++) spark(game.hero.x + rng.range(-140, 100), game.hero.y + rng.range(-14, 10), rng.range(-500, -150), -d * rng.range(120, 420), 4, 0.35f);
    }

    /** 坐骑接手了：收起来，别的不管 */
    void stop() {
        if (kind < 0) return;
        kind = -1;
        game.hero.aero = 0;
    }

    /** 鹤翼扇了一下 */
    private void flapped() {
        beat = 0;
        Runner h = game.hero;
        for (int i = 0; i < 4; i++) feather(h.x - 40 + rng.range(-70, 30), h.y + rng.range(40, 120), rng.range(-380, -60), rng.range(-260, 80));
        game.tune.play(Cue.FLIP, 0);
    }

    /** 御剑带着人走（代替跑动） */
    void move(float dt) {
        if (kind != Loot.SWORD) return;
        Runner h = game.hero;
        float ox = x, oy = h.y, high = Road.NONE;
        for (float a = 40; a <= 460; a += 70) high = Math.max(high, game.road.hill(x + a)); // 看着前头：坡起来了先抬头
        if (high > Road.NONE) base = M.approach(base, high, high > base ? 7 : 1.5f, dt);
        x += h.pace * 1.36f * M.smooth(-0.3f, 0.5f, t) * dt;
        float want = base + LANE[lane] + 7 * M.sin(t * 4.2f);
        for (Road.Roof q : game.road.roofs) { // 甬道顶上那块石头：矮的那层从底下钻，高的从上头过
            if (!q.live || x + 420 < q.x0 || x - 80 > q.x1) continue;
            if (want + Runner.TALL > q.under && want < q.top + 20) want = lane == 2 ? q.top + 40 : q.under - Runner.TALL - 14;
        }
        float y = M.approach(oy, want, 11, dt);
        h.vx = (x - ox) / dt;
        h.vy = (y - oy) / dt;
        h.x = x;
        h.y = y;
        h.guard = Math.max(h.guard, 0.6f);
        h.stance = Math.abs(want - y) > 24 ? Runner.CARVE : Runner.SURF;
        h.pitch = -M.clamp((float) Math.toDegrees(Math.atan2(h.vy, h.vx)), -30, 30) * 0.8f;
        h.stiff = 14;
    }

    private boolean roadAhead() {
        Runner h = game.hero;
        for (float a = 0.1f; a < 0.9f; a += 0.1f) if (game.road.hill(h.x + h.pace * a) <= Road.NONE) return false;
        return true;
    }

    /** 收起来。soft 为真时给一点向上的劲，好落回路上 */
    private void drop(boolean soft) {
        Runner h = game.hero;
        int was = kind;
        kind = -1;
        h.aero = 0;
        if (was == Loot.SWORD) h.alight(900);
        else if (soft && !h.grounded) h.fling(720, true);
        h.guard = Math.max(h.guard, 1.6f);
        for (int i = 0; i < 26; i++) {
            if (was == Loot.SWORD) spark(h.x + rng.range(-140, 190), h.y - 6, rng.range(-300, 420), rng.range(-380, 320), 5, 0.6f);
            else feather(h.x + rng.range(-90, 40), h.y + rng.range(20, 170), rng.range(-260, 260), rng.range(-120, 420));
        }
        game.tune.play(Cue.ALIGHT, 0);
    }

    void step(float dt) {
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i]) continue;
            bt[i] += dt;
            bx[i] += bu[i] * dt;
            by[i] += bv[i] * dt;
            if (bs[i] > 7) { // 羽毛飘得慢
                bu[i] *= 1 - 2.4f * dt;
                bv[i] = M.approach(bv[i], -90, 3, dt);
                bx[i] += 40 * M.sin(bt[i] * 7 + i) * dt;
            } else bv[i] -= 900 * dt;
        }
        if (kind < 0) return;
        Runner h = game.hero;
        if (h.state == Runner.DEAD || game.ride.kind >= 0 || kind == Loot.SWORD && h.state != Runner.RIDE) {
            stop();
            return;
        }
        if (h.state == Runner.RISEN) return; // 被影子从底下扔回来的工夫不算在里头
        h.aero = kind == Loot.KITE ? Runner.KITE : kind == Loot.CRANE ? Runner.CRANE : 0;
        if (game.knack.rite < 0) t += dt;
        beat += dt;
        if (h.flaps != flapSeen) {
            flapSeen = h.flaps;
            flapped();
        }
        px[head] = h.x;
        py[head] = h.y;
        head = (head + 1) % PAST;
        if (kind != Loot.SWORD) {
            float g = game.road.hill(h.x + 200);
            if (g > Road.NONE) base = M.approach(base, g, 2.4f, dt);
            h.aeroTop = base + CEIL;
        }
        if (kind == Loot.KITE) {
            float tx = h.x - 128, ty = h.y + 286 + 14 * M.sin(t * 3.1f);
            kx = M.approach(kx, tx, 8, dt);
            ky = M.approach(ky, ty, 6, dt);
            tiltK = M.approach(tiltK, M.clamp(h.vy / 1600, -0.34f, 0.44f) + 0.05f * M.sin(t * 2.3f), 7, dt);
            if (Math.abs(h.vy) > 150 && rng.next() < 0.25f) spark(kx + rng.range(-90, 40), ky + rng.range(-30, 30), rng.range(-300, -120), rng.range(-40, 60), 3, 0.5f);
        } else if (kind == Loot.SWORD && rng.next() < 0.7f) spark(h.x - 150 + rng.range(-30, 30), h.y - 6 + rng.range(-10, 10), rng.range(-420, -160), rng.range(-60, 90), 3.2f, 0.4f);
        lights();
        boolean over = t > span;
        if (over && (roadAhead() || h.grounded && kind != Loot.SWORD)) drop(true);
        else if (t > span + 4) {
            boolean low = kind != Loot.SWORD && h.y < base + 40;
            drop(true);
            if (low) h.fling(1400, true); // 底下正好是断口：最后托一把
        }
    }

    /** 前头的天上摆光屑：风鸢是一道起伏的长浪，鹤翼是一个接一个的弧，御剑是三层里换着走 */
    private void lights() {
        Runner h = game.hero;
        float end = h.x + h.pace * Math.max(0, span - t - 0.8f) * 1.2f;
        while (nextLight < Math.min(h.x + 1900, end + 300)) {
            float at = nextLight;
            nextLight += 74;
            if (++lit % 11 > 8) continue; // 一串八九粒，空两粒
            float g = game.road.hill(at), floor = g > Road.NONE ? g : base;
            if (Math.abs(floor - base) > 300) floor = base;
            float y;
            if (kind == Loot.KITE) y = floor + 290 + 180 * M.sin(at * M.TAU / 1500);
            else if (kind == Loot.CRANE) {
                float u = at / 560, k = (float) Math.floor(u);
                y = floor + 130 + 110 * M.hash((int) k * 7 + 3) + 220 * M.sin(M.PI * (u - k));
            } else y = floor + LANE[(int) (M.hash((int) Math.floor(at / 814) * 13 + 5) * 3) % 3] + 46;
            game.loot(Loot.GLINT, at, y);
        }
    }

    private void feather(float x, float y, float u, float v) {
        bit(x, y, u, v, rng.range(9, 22), rng.range(0.7f, 1.5f));
    }

    private void spark(float x, float y, float u, float v, float s, float life) {
        bit(x, y, u, v, s, life);
    }

    private void bit(float x, float y, float u, float v, float s, float life) {
        int i = nextBit;
        nextBit = (nextBit + 1) % BITS;
        bx[i] = x;
        by[i] = y;
        bu[i] = u;
        bv[i] = v;
        bs[i] = s;
        bt[i] = 0;
        bl[i] = life;
    }

    // ---------------------------------------------------------------- 画

    /** 快到时候了：一闪一闪 */
    private float fade() {
        float left = span - t;
        float a = M.smooth(0, 0.35f, t);
        if (left < 1.6f && left > 0) a *= 0.55f + 0.45f * M.cos(left * 18);
        return a;
    }

    /** 过去第 ago 帧人在哪儿 */
    private void past(int ago) {
        int i = ((head - 1 - Math.min(PAST - 1, Math.max(0, ago))) % PAST + PAST) % PAST;
        p[0] = px[i];
        p[1] = py[i];
    }

    /** 人身后的那一层 */
    void behind(Gfx g, View v) {
        if (kind < 0) return;
        Runner h = game.hero;
        float a = fade(), sx = v.sx(h.x, 0), sy = v.sy(h.y, 0);
        if (kind == Loot.KITE) kite(g, v, a);
        else if (kind == Loot.CRANE) wings(g, sx, sy, a);
        else swords(g, v, sx, sy, a);
    }

    /** 盖在人身上的那一层：风鸢的两根线、飘着的羽毛和火星 */
    void front(Gfx g, View v) {
        Runner h = game.hero;
        Mesh m = game.mesh.begin(g);
        if (kind == Loot.KITE) {
            float a = fade(), hx = v.sx(h.x + 14, 0), hy = v.sy(h.y + 118, 0), x0 = v.sx(kx, 0), y0 = v.sy(ky, 0);
            int line = M.alpha(0xFFFFF2D8, 0.85f * a);
            float z = 1.08f, ux = M.sin(0.42f - tiltK), uy = -M.cos(0.42f - tiltK); // 风筝的“上”
            m.bend(hx, hy, M.lerp(hx, x0, 0.5f) + 20, M.lerp(hy, y0, 0.5f) + 24, x0 + ux * 34 * z, y0 + uy * 34 * z, 1.5f, 1.3f, line);
            m.bend(hx, hy, M.lerp(hx, x0, 0.5f) - 4, M.lerp(hy, y0, 0.5f) + 26, x0 - ux * 30 * z, y0 - uy * 30 * z, 1.5f, 1.3f, line);
        }
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i] || bs[i] <= 7) continue;
            float u = bt[i] / bl[i], a = 1 - u * u, x = v.sx(bx[i], 0), y = v.sy(by[i], 0), turn = bt[i] * 5 + i, s = bs[i], c = M.cos(turn), sn = M.sin(turn);
            int white = M.alpha(i % 3 == 0 ? 0xFF2A2238 : 0xFFF6F2FF, a * 0.95f);
            m.quad(x - c * s, y - sn * s, x - sn * s * 0.28f, y + c * s * 0.28f, x + c * s, y + sn * s, x + sn * s * 0.28f, y - c * s * 0.28f, white);
            m.line(x - c * s, y - sn * s, x + c * s * 0.8f, y + sn * s * 0.8f, 1.2f, M.alpha(0xFF8A7AA8, a));
        }
        m.end();
        g.lumen(true);
        m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i] || bs[i] > 7) continue;
            float u = bt[i] / bl[i], a = 1 - u * u, x = v.sx(bx[i], 0), y = v.sy(by[i], 0);
            int hue = kind == Loot.KITE ? 0xFFFFD08A : 0xFF9CE8FF;
            m.line(x, y, x + bu[i] * 0.035f, y - bv[i] * 0.035f, bs[i] * a, 0.4f, M.alpha(hue, a), hue & 0xFFFFFF);
        }
        m.end();
        g.lumen(false);
    }

    /** 燕子风筝：墨紫的身子，米白的翅面上画着朱红的花，两条长尾飘在后头 */
    private void kite(Gfx g, View v, float a) {
        float x = v.sx(kx, 0), y = v.sy(ky, 0), up = 0.42f - tiltK, z = 1.08f;
        g.glow(x, y, 170 * z, M.alpha(0x60FFB870, a), false);
        // 两条长尾：顺着走过的路拖，一路摆
        Mesh m = game.mesh.begin(g);
        for (int s = -1; s <= 1; s += 2) {
            // 尾从剪刀尾的两个尖上出来
            float cu = M.sin(up), su = M.cos(up), ox = x - cu * 80 * z + su * s * 32 * z, oy = y + su * 80 * z + cu * s * 32 * z, lx = ox, ly = oy;
            for (int k = 1; k <= 18; k++) {
                float q = k / 18f;
                past(k * 2);
                float nx = ox - k * 15 * z, ny = oy + (22 * s * q + 40 * q * (1 - q) - (p[1] - game.hero.y) * 0.55f * q + 24 * q * M.sin(t * 9 - k * 0.55f + s)) * z;
                int hue = s < 0 ? 0xFFE0485A : 0xFF8A62F0;
                m.line(lx, ly, nx, ny, 9 * (1 - q) + 2.4f, 9 * (1 - q - 1 / 18f) + 2.4f, M.alpha(hue, a * (1 - q * 0.5f)), M.alpha(hue, a * (1 - (q + 1 / 18f) * 0.5f)));
                if (k % 5 == 0) { // 尾上系的小纸结
                    int bow = M.alpha(0xFFF6E8C8, a);
                    m.tri(nx, ny, nx - 8, ny - 8, nx - 8, ny + 8, bow);
                    m.tri(nx, ny, nx + 8, ny - 8, nx + 8, ny + 8, bow);
                }
                lx = nx;
                ly = ny;
            }
        }
        m.push();
        m.at(x, y, up - M.PI / 2, z, z);
        int ink = M.alpha(0xFF1C1234, a), deep = M.alpha(0xFF4A2C8A, a), paper = M.alpha(0xFFF8ECD0, a), shade = M.alpha(0xFFD9C398, a), red = M.alpha(0xFFD83A48, a), gold = M.alpha(0xFFFFC55A, a);
        for (int s = -1; s <= 1; s += 2) { // 两只翅：上大下小
            float flex = 4 * M.sin(t * 7) * s;
            float tipx = -34, tipy = s * 108 + flex;
            m.quad(34, s * 6, 20, s * 66, tipx + 4, tipy, -30, s * 8, ink);
            m.quad(27, s * 12, 15, s * 62, tipx + 6, tipy - s * 11, -23, s * 14, paper, paper, shade, shade);
            m.quad(tipx + 4, tipy, -62, s * 72, -40, s * 40, -10, s * 58, ink);
            m.quad(tipx - 1, tipy - s * 6, -54, s * 71, -40, s * 46, -16, s * 60, deep);
            // 翅上的花
            for (int k = 0; k < 5; k++) {
                float an = k * M.TAU / 5 + 0.3f * s;
                m.tri(-2, s * 44, -2 + 13 * M.cos(an - 0.5f), s * 44 + 13 * M.sin(an - 0.5f), -2 + 13 * M.cos(an + 0.5f), s * 44 + 13 * M.sin(an + 0.5f), red);
            }
            m.disc(-2, s * 44, 3.6f, gold);
            m.line(27, s * 12, tipx + 6, tipy - s * 11, 2.2f, deep);
            m.line(20, s * 36, -26, s * 62, 2, M.alpha(0xFF8A62F0, a));
        }
        // 身子、头、剪刀尾
        m.quad(56, 0, 22, -13, -40, 0, 22, 13, ink);
        m.quad(44, 0, 20, -7, -26, 0, 20, 7, deep);
        m.tri(-30, -6, -86, -34, -52, -2, ink);
        m.tri(-30, 6, -86, 34, -52, 2, ink);
        m.tri(-38, -5, -70, -24, -50, -3, red);
        m.tri(-38, 5, -70, 24, -50, 3, red);
        m.disc(50, 0, 15, ink);
        m.disc(56, -6, 4.6f, paper);
        m.disc(56, 6, 4.6f, paper);
        m.disc(57, -6, 2.2f, ink);
        m.disc(57, 6, 2.2f, ink);
        m.tri(62, -3, 74, 0, 62, 3, gold);
        m.pop();
        m.end();
    }

    /** 一对鹤翼：白羽黑梢，扇一下猛地压下去，再慢慢抬起来 */
    private void wings(Gfx g, float sx, float sy, float a) {
        float stroke; // 翅根到翅尖的抬角，弧度
        if (beat < 0.13f) stroke = M.lerp(1.25f, -0.55f, M.smooth(0, 0.13f, beat));
        else if (beat < 0.55f) stroke = M.lerp(-0.55f, 0.85f, M.smooth(0.13f, 0.55f, beat));
        else stroke = 0.85f + 0.16f * M.sin(t * 4.4f);
        if (game.hero.grounded) stroke = 0.16f + 0.06f * M.sin(t * 3);
        float cx = sx - 10, cy = sy - 80;
        g.glow(cx - 90, cy - 70, 230, M.alpha(0x48E8E0FF, a), true);
        Mesh m = game.mesh.begin(g);
        wing(m, cx + 22, cy - 10, stroke * 0.84f + 0.34f, 0.84f, a, true);
        wing(m, cx, cy, stroke, 1, a, false);
        m.end();
    }

    private void wing(Mesh m, float rx, float ry, float lift, float k, float a, boolean far) {
        // 翅臂：从肩往后上方弯出去；画面上 y 向下
        float a0 = M.PI + lift * 0.92f, a1 = M.PI + lift * 1.3f - 0.1f;
        float ex = rx + M.cos(a0) * 78 * k, ey = ry + M.sin(a0) * 78 * k;
        float tx = ex + M.cos(a1) * 112 * k, ty = ey + M.sin(a1) * 112 * k;
        int white = M.alpha(far ? 0xFFC4BCDE : 0xFFFCFAFF, a), shade = M.alpha(far ? 0xFF8E86B0 : 0xFFD6CCF0, a), black = M.alpha(far ? 0xFF1A1428 : 0xFF221A38, a), rim = M.alpha(0xFF3C2E64, a);
        // 一排大羽：靠梢的长、尖上发黑；每一根先垫一圈深边，雪地和白云前头也认得出
        for (int pass = 0; pass < 2; pass++) for (int i = 15; i >= 0; i--) {
            if (pass == 0 && i != 15) continue; // 深边整排先铺好
            for (int j = pass == 0 ? 15 : i; j >= (pass == 0 ? 0 : i); j--) {
                float u = j / 15f, v = u < 0.42f ? u / 0.42f : (u - 0.42f) / 0.58f;
                float bx0 = u < 0.42f ? M.lerp(rx, ex, v) : M.lerp(ex, tx, v), by0 = u < 0.42f ? M.lerp(ry, ey, v) : M.lerp(ey, ty, v);
                // 根上的羽毛朝后下方垂，越靠梢越顺着翅臂甩出去
                float dir = M.lerp(a0 - 1.35f, a1 + 0.14f * M.sin(t * 9 + j) * u, M.smooth(0, 1.05f, u));
                float len = (52 + 82 * u * u + 22 * M.sin(M.PI * u)) * k, wide = (13.5f - 4.5f * u) * k + (pass == 0 ? 2.8f : 0);
                if (pass == 0) len += 3;
                float ux = M.cos(dir), uy = M.sin(dir), nx = -uy, ny = ux;
                float mx = bx0 + ux * len * 0.64f, my = by0 + uy * len * 0.64f, qx = bx0 + ux * len, qy = by0 + uy * len;
                int tip = pass == 0 ? rim : u > 0.55f || j < 3 ? black : shade, c0 = pass == 0 ? rim : white, c1 = pass == 0 ? rim : shade;
                m.quad(bx0 + nx * wide, by0 + ny * wide, mx + nx * wide * 1.08f, my + ny * wide * 1.08f, mx - nx * wide * 1.08f, my - ny * wide * 1.08f, bx0 - nx * wide, by0 - ny * wide, c0, c1, c1, c0);
                m.quad(mx + nx * wide * 1.08f, my + ny * wide * 1.08f, qx + nx * wide * 0.3f, qy + ny * wide * 0.3f, qx - nx * wide * 0.3f, qy - ny * wide * 0.3f, mx - nx * wide * 1.08f, my - ny * wide * 1.08f, c1, tip, tip, c1);
                m.disc(qx, qy, wide * 0.36f, tip);
                if (pass == 1) m.line(bx0, by0, qx, qy, 1.4f, M.alpha(0xFF6A5C92, 0.75f * a));
            }
        }
        // 覆羽：短短一层盖住根
        for (int i = 0; i <= 10; i++) {
            float u = i / 10f, v = u < 0.42f ? u / 0.42f : (u - 0.42f) / 0.58f;
            float bx0 = u < 0.42f ? M.lerp(rx, ex, v) : M.lerp(ex, tx, v), by0 = u < 0.42f ? M.lerp(ry, ey, v) : M.lerp(ey, ty, v);
            float dir = M.lerp(a0 - 1.2f, a1, u * 0.85f), len = (34 + 22 * u) * k * (1 - 0.3f * M.smooth(0.8f, 1, u)), wide = (11.5f - 4.5f * u) * k;
            float ux = M.cos(dir), uy = M.sin(dir), nx = -uy, ny = ux, qx = bx0 + ux * len, qy = by0 + uy * len;
            m.quad(bx0 + nx * wide, by0 + ny * wide, qx + nx * wide * 0.5f, qy + ny * wide * 0.5f, qx - nx * wide * 0.5f, qy - ny * wide * 0.5f, bx0 - nx * wide, by0 - ny * wide, white);
            m.disc(qx, qy, wide * 0.52f, white);
        }
        m.line(rx, ry, ex, ey, 13 * k, 9 * k, white, white);
        m.line(ex, ey, tx, ty, 9 * k, 2.4f * k, white, white);
        if (!far) m.disc(rx - 3, ry, 6.5f * k, M.alpha(0xFFE0405A, a)); // 肩头一点丹红
    }

    /** 脚下一口长剑，身后三口小剑跟着，一路拖光 */
    private void swords(Gfx g, View v, float sx, float sy, float a) {
        // 剑走过的光
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        float lx = sx - 120, ly = sy + 8;
        for (int k = 1; k <= 20; k++) {
            float q = k / 20f;
            past(k);
            float nx = sx - 120 - k * 24, ny = v.sy(p[1], 0) + 8;
            m.line(lx, ly, nx, ny, 22 * (1 - q) + 1, 22 * (1 - q - 0.05f) + 1, M.alpha(0xFF3AA8FF, 0.55f * a * (1 - q)), M.alpha(0xFF3AA8FF, 0.55f * a * (1 - q - 0.05f)));
            m.line(lx, ly, nx, ny, 5 * (1 - q), 5 * (1 - q), M.alpha(0xFFE8FAFF, 0.9f * a * (1 - q)), M.alpha(0xFFE8FAFF, 0.9f * a * (1 - q)));
            lx = nx;
            ly = ny;
        }
        m.end();
        g.lumen(false);
        g.glow(sx + 20, sy + 8, 210, M.alpha(0x5A5AC8FF, a), true);
        m = game.mesh.begin(g);
        for (int i = 0; i < 3; i++) { // 三口影剑：换层的时候慢半拍跟过来
            past(7 + 6 * i);
            float ex = sx - 190 - 74 * i, ey = v.sy(p[1], 0) + (i == 0 ? -92 : i == 1 ? 34 : -34) + 9 * M.sin(t * 5 + i * 2.1f);
            blade(m, ex, ey, (i == 0 ? 0.42f : 0.34f), a * (0.62f - 0.12f * i), false);
        }
        blade(m, sx + 18, sy + 8, 1, a, true);
        m.end();
        g.glow(sx + 214, sy + 8, 26, M.alpha(0xFFDFF6FF, 0.8f * a), true);
        float run = (t * 1.7f) % 1;
        g.glow(M.lerp(sx - 60, sx + 200, run), sy + 6, 13, M.alpha(0xFFFFFFFF, M.sin(M.PI * run) * a), true);
    }

    /** 剑尖朝右，(x,y) 是剑身中段 */
    private void blade(Mesh m, float x, float y, float k, float a, boolean tassel) {
        m.push();
        m.at(x, y, 0, k, k);
        int dark = M.alpha(0xFF18223E, a), steel = M.alpha(0xFF9CC4E8, a), light = M.alpha(0xFFF2FBFF, a), blue = M.alpha(0xFF4C7CC0, a), gold = M.alpha(0xFFF2C45E, a), deep = M.alpha(0xFF9A6A26, a);
        // 剑身：先垫一圈深色的边
        m.quad(-92, -15, 170, -13, 214, 0, -92, 0, dark);
        m.quad(-92, 15, 170, 13, 214, 0, -92, 0, dark);
        m.quad(-90, -12, 168, -10, 206, 0, -90, 0, light, light, steel, steel);
        m.quad(-90, 12, 168, 10, 206, 0, -90, 0, blue, blue, steel, steel);
        m.line(-86, 0, 184, 0, 2.6f, M.alpha(0xFF2A4478, a));
        for (int i = 0; i < 5; i++) { // 剑脊上几个亮着的符点
            float q = -56 + i * 40, on = 0.4f + 0.6f * M.smooth(0.5f, 1, M.sin(t * 6 - i));
            m.tri(q - 7, 0, q, -5, q + 7, 0, M.alpha(0xFF8CF0FF, a * on));
            m.tri(q - 7, 0, q, 5, q + 7, 0, M.alpha(0xFF8CF0FF, a * on));
        }
        // 护手、握柄、剑首
        m.quad(-104, -30, -90, -20, -84, 0, -106, 0, gold);
        m.quad(-104, 30, -90, 20, -84, 0, -106, 0, deep);
        m.tri(-104, -30, -118, -34, -100, -20, gold);
        m.tri(-104, 30, -118, 34, -100, 20, deep);
        m.quad(-148, -7, -104, -8, -104, 8, -148, 7, dark);
        for (int i = 0; i < 4; i++) m.line(-144 + i * 11, -7, -136 + i * 11, 7, 2.4f, deep);
        m.disc(-156, 0, 11, gold);
        m.disc(-156, 0, 4.6f, M.alpha(0xFF7CE8FF, a));
        if (tassel) for (int s = 0; s < 3; s++) { // 剑穗
            float lx = -164, ly = 0;
            for (int i = 1; i <= 7; i++) {
                float q = i / 7f, nx = -164 - 13 * i, ny = 30 * q * q + (s - 1) * 7 * q + 9 * q * M.sin(t * 13 - i * 0.8f + s);
                m.line(lx, ly, nx, ny, 3.4f * (1 - q) + 1, M.alpha(0xFFE0405A, a));
                lx = nx;
                ly = ny;
            }
        }
        m.pop();
    }
}
