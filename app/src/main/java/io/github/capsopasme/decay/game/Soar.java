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
    private float base, beat = 9, nextLight;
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
            swift = 1;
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
        // 人在哪儿只有 h.x 说了算：这里再另存一份横坐标，天地归零的那一下就会对不上，人被一帧弹出去上万像素
        float oy = h.y, high = Road.NONE;
        for (float a = 40; a <= 460; a += 70) high = Math.max(high, game.road.hill(h.x + a)); // 看着前头：坡起来了先抬头
        if (high > Road.NONE) base = M.approach(base, high, high > base ? 7 : 1.5f, dt);
        swift = M.approach(swift, 1 + 0.32f * M.smooth(0.05f, 0.7f, t) * M.smooth(0, 0.7f, span - t), 6, dt); // 起步、收势都匀着来
        float x = h.x + h.pace * swift * dt;
        float want = base + LANE[lane] + 7 * M.sin(t * 4.2f);
        for (Road.Roof q : game.road.roofs) { // 甬道顶上那块石头：矮的那层从底下钻，高的从上头过
            if (!q.live || x + 420 < q.x0 || x - 80 > q.x1) continue;
            if (want + Runner.TALL > q.under && want < q.top + 20) want = lane == 2 ? q.top + 40 : q.under - Runner.TALL - 14;
        }
        float y = M.approach(oy, want, 11, dt);
        h.vx = (x - h.x) / dt;
        h.vy = (y - oy) / dt;
        h.x = x;
        h.y = y;
        h.guard = Math.max(h.guard, 0.6f);
        h.stance = Math.abs(want - y) > 24 ? Runner.CARVE : Runner.SURF;
        h.pitch = -M.clamp((float) Math.toDegrees(Math.atan2(h.vy, h.vx)), -30, 30) * 0.8f;
        h.stiff = 14;
    }

    /** 飞剑此刻比跑步快几倍 */
    private float swift = 1;

    /** 整个天地往回挪了 dx */
    void shift(float dx) {
        for (int i = 0; i < PAST; i++) px[i] += dx;
        for (int i = 0; i < BITS; i++) bx[i] += dx;
        kx += dx;
        nextLight += dx;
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
            float tx = h.x - 96, ty = h.y + 300 + 14 * M.sin(t * 3.1f);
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
        game.decor.light();
        float a = fade(), sx = v.sx(h.x, 0), sy = v.sy(h.y, 0);
        if (kind == Loot.KITE) kite(g, v, a);
        else if (kind == Loot.CRANE) wings(g, sx, sy, a);
        else swords(g, v, sx, sy, a);
    }

    /** 盖在人身上的那一层：风鸢的两根线、飘着的羽毛和火星 */
    void front(Gfx g, View v) {
        Runner h = game.hero;
        Decor d = game.decor;
        if (kind == Loot.CRANE) { // 近的那只翅膀压在大氅上头，不然全给挡住了
            d.light();
            wing(g, v.sx(h.x, 0) - 16, v.sy(h.y, 0) - 84, strokeNow, openNow, 1, fade(), false);
        }
        if (kind == Loot.KITE) {
            float a = fade(), hx = v.sx(h.x + 14, 0), hy = v.sy(h.y + 118, 0);
            Mesh m = game.mesh.begin(g);
            for (int s = -1; s <= 1; s += 2) { // 两根线拴在竹骨上，微微垂着
                spar(s * 0.30f, 0.10f);
                float tx = v.sx(kx, 0) + p[0], ty = v.sy(ky, 0) + p[1];
                m.bend(hx, hy, M.lerp(hx, tx, 0.45f) + 14 - 9 * s, M.lerp(hy, ty, 0.45f) + 26, tx, ty, 1.5f, 1.1f, M.alpha(0xFFFFF0D0, 0.80f * a));
            }
            m.end();
        }
        d.light();
        d.begin(g, 0x101018, false);
        for (int i = 0; i < BITS; i++) { // 掉下来的羽毛翻着往下飘
            if (bt[i] >= bl[i] || bs[i] <= 7) continue;
            float u = bt[i] / bl[i], a = M.smooth(0, 0.08f, u) * (1 - u * u), turn = bt[i] * 2.2f * (i % 2 == 0 ? 1 : -1) + i, flat = M.sin(bt[i] * 4.4f + i * 1.7f), k = bs[i] / 20;
            boolean ink = shedInk;
            d.spin(DecorCut.CRANE_COV, v.sx(bx[i], 0), v.sy(by[i], 0), 0.5f, 0.5f, turn, k, k * (0.3f + 0.7f * Math.abs(flat)), ink ? d.tone(0.20f, 0.18f, 0.34f, a) : d.tone(0.80f + 0.20f * flat, a));
        }
        d.end();
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i] || bs[i] > 7) continue;
            float u = bt[i] / bl[i], a = 1 - u * u, x = v.sx(bx[i], 0), y = v.sy(by[i], 0);
            int hue = shedInk ? 0xFFFFC070 : 0xFF9CE8FF;
            m.line(x, y, x + bu[i] * 0.035f, y - bv[i] * 0.035f, bs[i] * a, 0.4f, M.alpha(hue, a), hue & 0xFFFFFF);
        }
        m.end();
        g.lumen(false);
    }

    /** 掉的是玄鸢的墨羽还是鹤的白羽 */
    private boolean shedInk;

    // ---------------------------------------------------------------- 风鸢

    private static final float KITE_K = 1.06f;
    private float heading, reach, rise;

    /**
     * 风筝身上一点此刻在画面哪儿（相对它的中心）：w 是往翅尖去几成（-1..1），u 是往尾巴去几成（-0.5..0.5）。
     * 翅膀跟着风往后压、梢上打着颤，尾巴左右摆
     */
    private void spar(float w, float u) {
        float out = Math.abs(w), beat = M.sin(t * 5.2f), lag = M.sin(t * 5.2f - out * 1.9f);
        float x = w * reach * (1 - 0.10f * out * out - 0.05f * lag * out), y = u * rise + out * out * (15 + 13 * lag) * KITE_K + 2.2f * M.sin(t * 23 + w * 9) * out * out;
        if (u > 0) x += 16 * u * M.sin(t * 4.1f - u * 3);
        y -= 5 * beat * (1 - out);
        float cs = M.cos(heading), sn = M.sin(heading);
        p[0] = cs * x - sn * y;
        p[1] = sn * x + cs * y;
    }

    /** 一只玄鸢：绢面顺着风弯，两条朱红的长尾拖在后头 */
    private void kite(Gfx g, View v, float a) {
        shedInk = true;
        final float x = v.sx(kx, 0), y = v.sy(ky, 0);
        heading = 0.40f - tiltK * 0.8f; // 头朝右上
        reach = Decor.wide(DecorCut.FLY_KITE) / 2 * KITE_K;
        rise = Decor.tall(DecorCut.FLY_KITE) * KITE_K;
        g.glow(x, y, 210, M.alpha(0xFFFFB070, 0.20f * a), true);
        Mesh m = game.mesh.begin(g);
        for (int s = -1; s <= 1; s += 2) { // 尾带：从尾羽梢上出来，顺着走过的路拖
            spar(s * 0.13f, 0.47f);
            float ox = x + p[0], oy = y + p[1];
            for (int k = 0; k <= TAIL; k++) {
                float q = k / (float) TAIL;
                past(k * 2);
                rx[k] = ox - k * 17 + 6 * M.sin(t * 5 - k * 0.5f + s);
                ry[k] = oy + 60 * q * (1 - 0.4f * q) + 20 * s * q - (p[1] - game.hero.y) * 0.5f * q + 30 * q * M.sin(t * 6.4f - k * 0.42f + s * 0.9f);
            }
            ribbon(m, TAIL + 1, 13, 3, M.alpha(0xFFB02420, a), M.alpha(0xFF701428, 0), 0.5f);
            ribbon(m, TAIL + 1, 2.4f, 0.6f, M.alpha(0xFFFFC878, 0.85f * a), M.alpha(0xFFFFC878, 0), 0);
        }
        m.end();
        Decor d = game.decor;
        final float ink = 1.18f;
        for (int pass = 0; pass < 2; pass++) { // 先垫一圈暖边：深色的鸢在夜里、树前头也认得出
            final float dx = pass == 0 ? 2.2f : 0, dy = pass == 0 ? -2.6f : 0;
            d.sheet(g, DecorCut.FLY_KITE, q -> {
                float w = q[0] * 2 - 1, u = q[1] - 0.5f, out = Math.abs(w);
                spar(w, u);
                q[0] = x + p[0] + dx;
                q[1] = y + p[1] + dy;
                q[2] = ink * (0.88f + 0.16f * M.sin(t * 5.2f - out * 1.9f + 1.4f) * out + 0.10f * (1 - out));
            }, pass == 0 ? 0xFFA860 : 0x1A1620, pass == 0 ? 0.55f * a : a);
        }
    }

    private static final int TAIL = 22;
    private final float[] rx = new float[40], ry = new float[40];

    /** 顺着 rx、ry 铺一条带子，宽从 w0 收到 w1，颜色从 c0 到 c1。fold 大于 0 时像绸子那样一折一折地侧过去 */
    private void ribbon(Mesh m, int n, float w0, float w1, int c0, int c1, float fold) {
        float lx0 = 0, ly0 = 0, lx1 = 0, ly1 = 0;
        int last = 0;
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            float tx = rx[b] - rx[a], ty = ry[b] - ry[a], l = M.hypot(tx, ty) + 1e-4f, q = i / (n - 1f), turn = fold > 0 ? M.sin(i * 0.55f - t * 6) : 0;
            float w = M.lerp(w0, w1, q) * (1 - fold * 0.75f * Math.abs(turn)) / 2, nx = -ty / l * w, ny = tx / l * w;
            int c = M.mix(c0, c1, q);
            c = M.alpha(M.mix(0xFF000000 | c, 0xFFFFFFFF, 0.14f * turn * fold * 2 + 0.14f * fold), (c >>> 24) / 255f);
            float x0 = rx[i] + nx, y0 = ry[i] + ny, x1 = rx[i] - nx, y1 = ry[i] - ny;
            if (i > 0) m.quad(lx0, ly0, x0, y0, x1, y1, lx1, ly1, last, c, c, last);
            lx0 = x0;
            ly0 = y0;
            lx1 = x1;
            ly1 = y1;
            last = c;
        }
    }

    // ---------------------------------------------------------------- 鹤翼

    /** 一对鹤翼：白羽黑梢，扇一下猛地压下去，再慢慢抬起来 */
    private void wings(Gfx g, float sx, float sy, float a) {
        shedInk = false;
        float stroke, open; // 翅根到翅尖的抬角（弧度）；飞羽张开几成
        if (beat < 0.13f) {
            stroke = M.lerp(1.30f, -0.52f, M.smooth(0, 0.13f, beat));
            open = 1;
        } else if (beat < 0.58f) {
            float u = M.smooth(0.13f, 0.58f, beat);
            stroke = M.lerp(-0.52f, 0.92f, u);
            open = 1 - 0.45f * M.sin(M.PI * u); // 收上去的时候合拢一些，像真鸟
        } else {
            stroke = 0.88f + 0.13f * M.sin(t * 3.2f);
            open = 1;
        }
        if (game.hero.grounded) {
            stroke = 0.22f + 0.06f * M.sin(t * 3);
            open = 0.55f;
        }
        float cx = sx - 12, cy = sy - 82;
        g.glow(cx - 100, cy - 60, 250, M.alpha(0xFFDCD4FF, 0.16f * a), true);
        wing(g, cx + 24, cy - 8, stroke * 0.82f + 0.40f, open, 0.86f, a, true);
        strokeNow = stroke;
        openNow = open;
    }

    /** 路上等着人捡的那一件：鸢自己兜着风，翅膀一张一合，剑斜悬着慢慢地转 */
    void token(Gfx g, int kind, float x, float y, float k, float time) {
        Decor d = game.decor;
        Mesh m = game.mesh;
        g.glow(x, y, 104, 0x7A0A0820, false);
        if (kind == Loot.KITE) {
            float sway = 0.14f * M.sin(time * 1.9f), size = 150 * k / Decor.wide(DecorCut.FLY_KITE);
            m.begin(g);
            for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 12; i++) { // 两条尾带
                float u = i / 12f, w = (i + 1) / 12f, x0 = x + s * 9 - 12 * sway + s * 14 * u + 9 * M.sin(time * 5 - u * 6 + s), x1 = x + s * 9 - 12 * sway + s * 14 * w + 9 * M.sin(time * 5 - w * 6 + s);
                int c = M.alpha(0xFFC83028, 0.95f * (1 - u * 0.5f)), c1 = M.alpha(0xFFC83028, 0.95f * (1 - w * 0.5f));
                m.line(x0, y + 26 + 62 * u, x1, y + 26 + 62 * w, 7 - 4 * u, 7 - 4 * w, c, c1);
            }
            m.end();
            for (int pass = 0; pass < 2; pass++) {
                d.begin(g, pass == 0 ? 0xFFA860 : 0x1A1620, false);
                d.spin(DecorCut.FLY_KITE, x + (pass == 0 ? 1.8f : 0), y - (pass == 0 ? 2.2f : 0), 0.5f, 0.42f, sway, size, size, pass == 0 ? 0x90FFFFFF : 0xFFFFFFFF);
                d.end();
            }
        } else if (kind == Loot.CRANE) {
            float flap = 0.24f * M.sin(time * 3.2f);
            for (int pass = 0; pass < 2; pass++) {
                d.begin(g, pass == 0 ? 0x8C78FF : 0x0C0A14, false);
                for (int s = -1; s <= 1; s += 2) {
                    float ox = pass == 0 ? 2 : 0, oy = pass == 0 ? -2.4f : 0;
                    int c = pass == 0 ? 0x70FFFFFF : 0xFFFFFFFF;
                    for (int i = 0; i < 8; i++) { // 从下往上一根压一根
                        float u = i / 7f, a = M.lerp(1.05f, -0.92f, u) - flap * u, size = k * (0.40f + 0.24f * M.sin(M.PI * (0.25f + 0.62f * u)));
                        d.spin(u < 0.45f ? DecorCut.CRANE_SEC : DecorCut.CRANE_PRIM, x + ox + s * (8 + 9 * u), y + oy + 14 - 22 * u, 0.02f, 0.5f, s > 0 ? a : M.PI - a, size, s * size, c);
                    }
                    for (int i = 0; i < 6; i++) {
                        float u = i / 5f, a = M.lerp(1.0f, -0.70f, u) - flap * u, size = k * 0.62f;
                        d.spin(DecorCut.CRANE_COV, x + ox + s * (6 + 10 * u), y + oy + 13 - 22 * u, 0.05f, 0.5f, s > 0 ? a : M.PI - a, size, s * size, c);
                    }
                }
                d.end();
            }
        } else {
            float turn = -0.72f + 0.10f * M.sin(time * 1.6f), size = 168 * k / Decor.wide(DecorCut.FLY_SWORD), cs = M.cos(turn), sn = M.sin(turn);
            g.glow(x, y, 74, 0x603A9CFF, true);
            for (int pass = 0; pass < 2; pass++) {
                d.begin(g, pass == 0 ? 0x7AC8FF : 0x0A1424, false);
                d.spin(DecorCut.FLY_SWORD, x + (pass == 0 ? 1.6f : 0), y - (pass == 0 ? 2.4f : 0), 0.5f, 0.5f, turn, size, size * (0.75f + 0.25f * M.cos(time * 2.1f)), pass == 0 ? 0x90FFFFFF : 0xFFFFFFFF);
                d.end();
            }
            float run = time * 0.7f % 1.6f;
            if (run < 1) { // 一点寒光顺着剑脊跑到尖上
                float along = M.lerp(-40, 80, run) * k;
                m.begin(g);
                Gem.twinkle(m, x + cs * along, y + sn * along, 24 * M.sin(M.PI * run), 0.2f, 0xFFFFFFFF);
                m.end();
            }
        }
    }

    private float strokeNow, openNow;

    private final float[] bone = new float[4];

    /** 翅臂上 u 处（0 肩、1 翅尖）在哪儿、那一截朝哪边 */
    private void arm(float x, float y, float lift, float k, float u) {
        float a0 = M.PI + lift * 0.86f, a1 = M.PI + lift * 1.22f - 0.12f, a2 = M.PI + lift * 1.45f - 0.34f, l0 = 58 * k, l1 = 78 * k, l2 = 66 * k, s = u * 3;
        float ex = x + M.cos(a0) * l0, ey = y + M.sin(a0) * l0, wx = ex + M.cos(a1) * l1, wy = ey + M.sin(a1) * l1;
        if (s < 1) {
            bone[0] = M.lerp(x, ex, s);
            bone[1] = M.lerp(y, ey, s);
        } else if (s < 2) {
            bone[0] = M.lerp(ex, wx, s - 1);
            bone[1] = M.lerp(ey, wy, s - 1);
        } else {
            bone[0] = wx + M.cos(a2) * l2 * (s - 2);
            bone[1] = wy + M.sin(a2) * l2 * (s - 2);
        }
        bone[2] = s < 1.5f ? M.lerp(a0, a1, M.smooth(0.5f, 1.5f, s)) : M.lerp(a1, a2, M.smooth(1.5f, 2.5f, s));
    }

    private void wing(Gfx g, float x, float y, float lift, float open, float k, float a, boolean far) {
        Decor d = game.decor;
        float dim = far ? 0.70f : 1;
        int white = d.tone(dim, dim, dim * 1.02f, a), shade = d.tone(dim * 0.88f, dim * 0.87f, dim * 0.96f, a), ink = d.tone(0.16f, 0.12f, 0.26f, 0.42f * a);
        d.begin(g, far ? 0 : 0x0C0A14, false);
        // 次级飞羽在底下，初级飞羽一根压一根甩出去；每根先垫一道影
        for (int i = 0; i < 11; i++) {
            float u = i / 10f, s = 0.06f + 0.56f * u;
            arm(x, y, lift, k, s);
            float dir = bone[2] - (1.52f - 0.42f * u) * (0.55f + 0.45f * open) + 0.05f * M.sin(t * 7 + i * 0.7f), size = k * (0.70f + 0.28f * u);
            d.spin(DecorCut.CRANE_SEC, bone[0] + 3, bone[1] + 4, 0.03f, 0.5f, dir, size, size, ink);
            d.spin(DecorCut.CRANE_SEC, bone[0], bone[1], 0.03f, 0.5f, dir, size, size, shade);
        }
        for (int i = 0; i < 10; i++) {
            float u = i / 9f, s = 0.60f + 0.40f * u;
            arm(x, y, lift, k, s);
            float dir = bone[2] - M.lerp(1.08f, 0.04f, u) * (0.45f + 0.55f * open) + (0.05f + 0.05f * u) * M.sin(t * 9 + i * 0.6f), size = k * (0.86f + 0.20f * M.sin(M.PI * (0.15f + 0.65f * u)));
            d.spin(DecorCut.CRANE_PRIM, bone[0] + 3, bone[1] + 4, 0.02f, 0.5f, dir, size, size, ink);
            d.spin(DecorCut.CRANE_PRIM, bone[0], bone[1], 0.02f, 0.5f, dir, size, size, white);
        }
        // 覆羽三排，越靠前越短，盖住羽根
        for (int row = 0; row < 3; row++) for (int i = 0; i < 15; i++) {
            float u = i / 14f;
            arm(x, y, lift, k, 0.02f + 0.90f * u);
            float dir = bone[2] - (1.28f - 0.50f * u - 0.16f * row) * (0.6f + 0.4f * open), size = k * (1.02f - 0.24f * row) * (1 - 0.30f * M.smooth(0.7f, 1, u));
            if (row == 0) d.spin(DecorCut.CRANE_COV, bone[0] + 2, bone[1] + 3, 0.05f, 0.5f, dir, size, size * 1.15f, ink);
            d.spin(DecorCut.CRANE_COV, bone[0], bone[1], 0.05f, 0.5f, dir, size, size * 1.15f, row == 1 ? shade : white);
        }
        for (int i = 0; i < 12; i++) { // 翅前缘一排贴着骨头的细羽
            arm(x, y, lift, k, 0.02f + 0.94f * i / 11f);
            d.spin(DecorCut.CRANE_COV, bone[0], bone[1], 0.18f, 0.5f, bone[2] - 0.10f, k * 0.52f, k * 0.62f, white);
        }
        d.end();
    }

    // ---------------------------------------------------------------- 御剑

    /** 脚下一口长剑，身后三口影剑跟着，一路拖光 */
    private void swords(Gfx g, View v, float sx, float sy, float a) {
        shedInk = false;
        float pitch = -M.clamp((float) Math.atan2(game.hero.vy, Math.max(200, game.hero.vx)), -0.45f, 0.45f) * 0.75f, wide = Decor.wide(DecorCut.FLY_SWORD), bx0 = sx + 22, by0 = sy + 9;
        g.lumen(true); // 剑走过的光：里头一线白，外头青，再外头一层淡紫
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 26; i++) {
            past(i);
            rx[i] = sx - 130 - i * 21;
            ry[i] = M.lerp(by0, v.sy(p[1], 0) + 9, M.smooth(0, 5, i));
        }
        ribbon(m, 26, 54, 8, M.alpha(0xFF5A3AE0, 0.20f * a), 0x005A3AE0, 0);
        ribbon(m, 26, 24, 3, M.alpha(0xFF3AA8FF, 0.34f * a), 0x003AA8FF, 0);
        ribbon(m, 26, 7, 1, M.alpha(0xFFE4F8FF, 0.95f * a), 0x00E4F8FF, 0);
        for (int i = 0; i < 9; i++) { // 贴着剑身掠过去的风线
            float u = (t * (1.6f + 0.5f * M.hash(i)) + M.hash(i * 7)) % 1, yy = by0 + (M.hash(i * 5 + 1) - 0.5f) * 120, xx = M.lerp(sx + 330, sx - 420, u), len = 70 + 90 * M.hash(i + 3);
            m.line(xx, yy, xx + len, yy - pitch * len, 0.4f, 2.2f, 0x00A8E4FF, M.alpha(0xFFA8E4FF, 0.40f * a * M.sin(M.PI * u)));
        }
        m.end();
        g.lumen(false);
        g.glow(sx + 20, by0 + 6, 230, M.alpha(0xFF3A9CFF, 0.13f * a), true);
        Decor d = game.decor;
        for (int pass = 0; pass < 2; pass++) { // 三口影剑：换层的时候慢半拍跟过来
            d.begin(g, 0x3A6CC0, pass == 1);
            for (int i = 0; i < 3; i++) {
                past(7 + 6 * i);
                float ex = sx - 205 - 80 * i, ey = v.sy(p[1], 0) + (i == 0 ? -96 : i == 1 ? 40 : -40) + 9 * M.sin(t * 4 + i * 2.1f), k = i == 0 ? 0.50f : 0.42f;
                int c = (int) (255 * a * (pass == 0 ? 0.62f - 0.12f * i : 0.16f)) << 24 | 0xA8D0FF;
                d.spin(DecorCut.FLY_SWORD, ex, ey, 0.5f, 0.5f, pitch * 0.8f + 0.05f * M.sin(t * 3 + i), k, k, c);
            }
            d.end();
        }
        d.begin(g, 0x0A1424, false);
        d.spin(DecorCut.FLY_SWORD, bx0, by0, 0.46f, 0.5f, pitch, 1.10f, 1.10f, (int) (255 * a) << 24 | 0xFFFFFF);
        d.end();
        float cs = M.cos(pitch), sn = M.sin(pitch), tip = wide * 1.10f * 0.54f, run = (t * 1.3f) % 1, along = M.lerp(-wide * 0.18f, tip, run);
        g.glow(bx0 + cs * tip, by0 + sn * tip, 20, M.alpha(0xFFDFF6FF, 0.7f * a), true);
        g.glow(bx0 + cs * along, by0 + sn * along, 16, M.alpha(0xFFFFFFFF, M.sin(M.PI * run) * a), true);
        m = game.mesh.begin(g); // 剑首的穗子
        for (int s = 0; s < 3; s++) {
            for (int i = 0; i < 9; i++) {
                float q = i / 8f;
                rx[i] = bx0 - cs * wide * 0.50f - 13 * i;
                ry[i] = by0 - sn * wide * 0.50f + 34 * q * q + (s - 1) * 8 * q + 10 * q * M.sin(t * 11 - i * 0.7f + s);
            }
            ribbon(m, 9, 4.6f, 1, M.alpha(s == 1 ? 0xFFE0485A : 0xFFB02840, a), M.alpha(0xFFB02840, 0.2f * a), 0);
        }
        m.end();
    }
}
