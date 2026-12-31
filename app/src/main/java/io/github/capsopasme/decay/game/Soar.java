package io.github.capsopasme.decay.game;

/**
 * 自己操控的五样飞行道具，手感各不相同（坐骑是它带着你飞，这五样是你自己飞）：
 * 鹤翼，半空里想扇几下扇几下；御剑，墨气聚成一口剑，上划下划换三层高低，换一层剑就散了重聚；
 * 墨龙，手指拖到多高龙头就游到多高，吃光屑身子越来越长，扫着什么碎什么；
 * 踏雁，从一只雁背跃到下一只，踩着拍子点就跃得更远，连着踩准越跳越快；云鲲，按住潜进云海蓄势，松手一跃而起，潜得越久跃得越高。
 * 起飞以后前头的天上摆一路光屑，照着各自的飞法去吃。画在 {@link Beasts} 里（鹤翼在这儿）。
 */
final class Soar {
    private static final float[] SPAN = {9.0f, 8.5f, 10.0f, 10.5f, 10.5f};
    /** 御剑的三层，比脚下的路高出多少 */
    private static final float[] LANE = {86, 250, 420};
    /** 鹤翼最高飞到路面以上多少 */
    private static final float CEIL = 500;

    final Skim game;
    private final Beasts beasts;
    /** Loot.CRANE / SWORD / DRAGON / GOOSE / KUN；没有是 -1 */
    int kind = -1;
    float t, span;
    float base;
    private float beat = 9, nextLight;
    int lane;
    private int lit, flapSeen;

    static final int PAST = 260;
    private final float[] px = new float[PAST], py = new float[PAST];
    private int head;
    /** 散下来的羽毛和墨点 */
    private static final int BITS = 90;
    private final float[] bx = new float[BITS], by = new float[BITS], bu = new float[BITS], bv = new float[BITS], bt = new float[BITS], bl = new float[BITS], bs = new float[BITS];
    private int nextBit;
    final Rng rng = new Rng(2024);
    private final float[] p = new float[2];

    // ---- 御剑
    /** 剑聚起来多久了；散在原处的几口 */
    float formed;
    static final int GHOSTS = 5;
    final float[] ghostX = new float[GHOSTS], ghostY = new float[GHOSTS], ghostT = new float[GHOSTS];
    private int nextGhost;

    // ---- 墨龙
    /** 手指要龙头游到多高（离路面）；身子多长；刚吃着一粒 */
    float aim, length, gulp;
    private float bite;

    // ---- 踏雁
    /** 正在跃（0）还是踩在雁背上（1）；这一段演了多久、要演多久；踩准了几回 */
    int perch;
    float leapT, leapSpan, fromX, fromY, toX, toY, arch;
    int combo;
    private float tapped = 9;
    /** 上一下踩得怎样：1 准 -1 没踩；过了多久 */
    int judged;
    float judgedAge = 9;
    /** 刚蹬开的那只，往后落下去 */
    float leftX, leftY, leftT = 9;

    // ---- 云鲲
    /** 云海的面（世界高度）；鲲背；蓄了几成；按着没有 */
    float sea, vy, charge;
    boolean diving, under;
    float breach = 9;

    Soar(Skim game, Assets.Loader loader) {
        this.game = game;
        beasts = new Beasts(this, loader);
        java.util.Arrays.fill(ghostT, 9);
    }

    boolean on() {
        return kind >= 0;
    }

    /** 位置归它管的几样（鹤翼不算，那是给跑动加一双翅膀） */
    boolean driven() {
        return kind >= Loot.SWORD;
    }

    void clear() {
        if (kind >= 0 && game.hero != null) game.hero.aero = 0;
        kind = -1;
        for (int i = 0; i < BITS; i++) bt[i] = bl[i] = 0;
        java.util.Arrays.fill(ghostT, 9);
        leftT = 9;
        breach = 9;
    }

    void begin(int k) {
        Runner h = game.hero;
        if (kind == k) { // 同一样又捡着一个：接着飞
            span += SPAN[k - Loot.CRANE] * 0.6f;
            return;
        }
        boolean aloft = driven();
        if (kind >= 0) drop(false);
        kind = k;
        t = 0;
        span = SPAN[k - Loot.CRANE];
        beat = 9;
        float g = game.road.hill(h.x);
        base = g > Road.NONE ? g : game.footing;
        nextLight = h.x + 1500;
        lit = 0;
        for (int i = 0; i < PAST; i++) {
            px[i] = h.x - 9 * i;
            py[i] = h.y;
        }
        head = 0;
        h.crouching = false;
        flapSeen = h.flaps;
        swift = 1;
        if (k == Loot.CRANE) {
            h.aero = Runner.CRANE;
            h.aeroTop = base + CEIL;
            h.fling(1100, false);
        } else h.board(k == Loot.GOOSE ? Runner.OPEN : Runner.SURF);
        if (k == Loot.SWORD) {
            lane = 1;
            formed = 0;
        } else if (k == Loot.DRAGON) {
            aim = 260;
            length = 620;
            gulp = 0;
        } else if (k == Loot.GOOSE) {
            combo = 0;
            perch = 0;
            tapped = 9;
            judgedAge = 9;
            plan(0.62f, 190);
        } else if (k == Loot.KUN) {
            sea = base + 150;
            vy = aloft ? 200 : 760;
            charge = 0;
            diving = under = false;
            breach = 9;
        }
        game.slow(0.3f, 0.3f);
        game.lens.rush(0.07f);
        game.lens.split(5);
        game.scape.flashColor = M.mix(Gear.HUE[k], 0xFFFFFFFF, 0.6f);
        game.scape.flash = 0.3f;
        game.jolt(0.35f, 2);
        game.surge(1, -80, -420);
        for (int i = 0; i < 22; i++) {
            if (k == Loot.CRANE || k == Loot.GOOSE) feather(h.x + rng.range(-60, 60), h.y + rng.range(20, 150), rng.range(-420, 420), rng.range(-200, 520));
            else spark(h.x + rng.range(-160, 160), h.y + rng.range(-30, 90), rng.range(-420, 420), rng.range(-200, 420), rng.range(3, 6), rng.range(0.4f, 0.8f));
        }
    }

    // ---------------------------------------------------------------- 手

    /** 上划（1）、下划（-1） */
    void steer(int d) {
        if (kind == Loot.SWORD) {
            int to = Math.max(0, Math.min(2, lane + d));
            if (to == lane) return;
            lane = to;
            ghostX[nextGhost] = game.hero.x + 30; // 脚下这口散在原处，到了那一层再聚一口
            ghostY[nextGhost] = game.hero.y - 8;
            ghostT[nextGhost] = 0;
            nextGhost = (nextGhost + 1) % GHOSTS;
            formed = 0;
            game.tune.play(Cue.WHOOSH, 0);
            game.lens.rush(0.025f);
            for (int i = 0; i < 9; i++) spark(game.hero.x + rng.range(-180, 160), game.hero.y + rng.range(-16, 12), rng.range(-420, -80), -d * rng.range(60, 320), rng.range(3, 6), 0.5f);
        } else if (kind == Loot.DRAGON) aim = M.clamp(aim + 150 * d, 60, 540);
        else if (kind == Loot.GOOSE) tap();
    }

    /** 手指竖着拖了多少（墨龙） */
    void drag(float dy) {
        aim = M.clamp(aim - dy * 1.9f, 60, 540);
    }

    /** 点了一下（踏雁） */
    void tap() {
        tapped = 0;
    }

    /** 吃着一粒光屑 */
    void ate() {
        if (kind != Loot.DRAGON) return;
        length = Math.min(1700, length + 30);
        gulp = 1;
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

    // ---------------------------------------------------------------- 带着人走

    /** 此刻比跑步快几倍 */
    private float swift = 1;

    /** 位置归它管的几样带着人走（代替跑动） */
    void move(float dt) {
        if (!driven()) return;
        Runner h = game.hero;
        // 人在哪儿只有 h.x 说了算：这里再另存一份横坐标，天地归零的那一下就会对不上，人被一帧弹出去上万像素
        float oy = h.y, high = Road.NONE;
        for (float a = 40; a <= 460; a += 70) high = Math.max(high, game.road.hill(h.x + a)); // 看着前头：坡起来了先抬头
        if (high > Road.NONE) base = M.approach(base, high, high > base ? 7 : 1.5f, dt);
        float ease = M.smooth(0.05f, 0.7f, t) * M.smooth(0, 0.7f, span - t), fast = kind == Loot.SWORD ? 0.32f : kind == Loot.DRAGON ? 0.24f : kind == Loot.KUN ? 0.20f + (under ? 0.10f : 0) : 0.10f + 0.10f * Math.min(6, combo);
        swift = M.approach(swift, 1 + fast * ease, 6, dt); // 起步、收势都匀着来
        float x = h.x + h.pace * swift * dt, y;
        if (kind == Loot.SWORD) {
            formed += dt;
            y = M.approach(oy, roofs(x, base + LANE[lane] + 7 * M.sin(t * 4.2f), lane == 2), 11, dt);
        } else if (kind == Loot.DRAGON) {
            if (game.auto) seek();
            y = M.approach(oy, roofs(x, base + aim + 12 * M.sin(t * 2.6f), aim > 300), 6.5f, dt);
            gulp = Math.max(0, gulp - dt * 3);
            sweep(dt);
        } else if (kind == Loot.GOOSE) y = geese(dt, x);
        else y = whale(dt, x, oy);
        h.vx = (x - h.x) / dt;
        h.vy = (y - oy) / dt;
        h.x = x;
        h.y = y;
        h.guard = Math.max(h.guard, 0.6f);
        boolean carve = kind == Loot.SWORD ? Math.abs(base + LANE[lane] - y) > 24 : kind == Loot.DRAGON ? Math.abs(h.vy) > 260 : kind == Loot.KUN && diving;
        h.stance = kind == Loot.GOOSE ? perch == 1 ? Runner.CARVE : Runner.OPEN : kind == Loot.KUN && !under && h.vy > 260 ? Runner.OPEN : carve ? Runner.CARVE : Runner.SURF;
        h.pitch = kind == Loot.GOOSE ? perch == 0 ? 6 - 16 * leapT / leapSpan : 4 : -M.clamp((float) Math.toDegrees(Math.atan2(h.vy, h.vx)), -30, 30) * 0.8f;
        h.stiff = 14;
    }

    /** 甬道顶上那块石头：矮的从底下钻，高的从上头过 */
    private float roofs(float x, float want, boolean over) {
        for (Road.Roof q : game.road.roofs) {
            if (!q.live || x + 420 < q.x0 || x - 80 > q.x1) continue;
            if (want + Runner.TALL > q.under && want < q.top + 20) want = over ? q.top + 40 : q.under - Runner.TALL - 14;
        }
        return want;
    }

    /** 机器人：龙头往前头最近的光屑去 */
    private void seek() {
        float best = 900, hx = game.hero.x;
        for (Loot o : game.loots) if (o.live && o.kind == Loot.GLINT && o.x > hx + 90 && o.x - hx < best) {
            best = o.x - hx;
            aim = M.clamp(o.y - base - 40, 60, 540);
        }
    }

    /** 龙身上离头 d 远的那一点（世界坐标，放在 p 里） */
    void spine(float d) {
        float hx = game.hero.x + 60, want = hx - d;
        int k = 0;
        float x1 = hx, y1 = game.hero.y;
        for (; k < PAST; k++) {
            int i = ((head - 1 - k) % PAST + PAST) % PAST;
            float x0 = px[i], y0 = py[i];
            if (x0 <= want) {
                float u = (x1 - want) / (x1 - x0 + 1e-3f);
                p[0] = want;
                p[1] = M.lerp(y1, y0, M.clamp(u, 0, 1));
                break;
            }
            x1 = x0;
            y1 = y0;
        }
        if (k == PAST) {
            p[0] = want;
            p[1] = y1;
        }
        p[1] += -44 + 30 * M.smooth(60, 340, d) * M.sin(d * 0.0135f - t * 6.2f);
    }

    float spineX() {
        return p[0];
    }

    float spineY() {
        return p[1];
    }

    /** 身子扫着的都碎 */
    private void sweep(float dt) {
        float hx = game.hero.x;
        for (Peril q : game.perils) {
            if (!q.live || q.x > hx + 230 || q.x < hx - length) continue;
            spine(hx + 60 - q.x);
            if (Math.abs(q.y - p[1]) < 84) game.shatter(q, true);
        }
        bite -= dt;
        if (bite > 0) return;
        for (Mob m : game.mobs) {
            if (!m.live || m.x > hx + 260 || m.x < hx - length) continue;
            spine(hx + 60 - m.x);
            if (Math.abs(m.y - p[1]) > 130) continue;
            game.strike(m, 14, true);
            bite = 0.22f;
        }
        if (game.titan.live && game.titan.x - game.titan.girth() < hx + 250 && bite <= 0) {
            game.titan.hit(9, hx + 200, game.hero.y);
            bite = 0.22f;
        }
    }

    // ---- 踏雁

    /** 往下一只雁背跃：多久到、拱多高 */
    private void plan(float seconds, float lift) {
        Runner h = game.hero;
        perch = 0;
        leapT = 0;
        leapSpan = seconds;
        fromX = h.x;
        fromY = h.y;
        toX = h.x + h.pace * swift * seconds;
        toY = base + 190 + 150 * rng.next();
        arch = lift;
        for (int i = 1; i <= 5; i++) { // 这一跃的弧上摆几粒
            float u = i / 6f;
            if (t < span - 1.2f) game.loot(Loot.GLINT, M.lerp(fromX, toX, u), M.lerp(fromY, toY, u) + arch * 4 * u * (1 - u) + 50);
        }
    }

    static final float EARLY = 0.08f, LATE = 0.30f, HOP = 0.46f;

    private float geese(float dt, float x) {
        tapped += dt;
        judgedAge += dt;
        leapT += dt;
        leftT += dt;
        toX = Math.max(toX, x); // 跑得比算的快也不倒着落
        if (perch == 0) {
            float u = Math.min(1, leapT / leapSpan), y = M.lerp(fromY, toY, u) + arch * 4 * u * (1 - u);
            if (u >= 1) {
                perch = 1;
                leapT = 0;
                game.tune.play(Cue.TICK, 1);
                game.jolt(0.12f, 1);
                for (int i = 0; i < 5; i++) feather(x + rng.range(-50, 50), toY + rng.range(-20, 20), rng.range(-260, 60), rng.range(-220, 60));
                if (tapped < EARLY) return leap(x, true); // 落下来的那一瞬点的，也算准
            }
            return y;
        }
        float dip = 30 * M.sin(Math.min(1, leapT / 0.30f) * M.PI);
        if (game.auto && leapT > 0.16f + 0.05f * M.hash((int) (t * 7))) tapped = 0;
        if (tapped < dt * 1.5f && leapT > 0.02f) return leap(x, leapT < LATE);
        if (leapT > HOP) return leap(x, false);
        return toY - dip;
    }

    private float leap(float x, boolean sharp) {
        Runner h = game.hero;
        leftX = x;
        leftY = toY - 40;
        leftT = 0;
        combo = sharp ? combo + 1 : 0;
        judged = sharp ? 1 : -1;
        judgedAge = 0;
        tapped = 9;
        if (sharp) {
            game.tune.play(Cue.GLINT, 4 + Math.min(10, combo * 2));
            game.bonus += 2 * combo;
            game.motes.ring(x, toY + 6, 150 + 14 * combo, 0.4f, 6, h.vx * 0.4f, 0xD0FFF0C8);
            if (combo >= 4) game.lens.rush(0.03f);
        } else game.tune.play(Cue.JUMP, 0);
        h.x = x;
        float y = h.y;
        plan(sharp ? 0.78f : 0.60f, sharp ? 250 : 150);
        fromY = y;
        return y;
    }

    // ---- 云鲲

    static final float DEEP = 128;

    private float whale(float dt, float x, float oy) {
        sea = M.approach(sea, base + 150, 4, dt);
        breach += dt;
        diving = game.auto ? (t % 2.6f) < 1.15f && t > 0.8f : game.touching() || game.hero.holding;
        float y = oy, a;
        if (y < sea) {
            a = (sea - y) * 26 - vy * 3.2f;
            if (diving) {
                a -= 4200;
                charge = Math.min(1, charge + dt / 0.75f);
            } else if (charge > 0) {
                vy = Math.max(vy, 0) + 1560 * charge * M.smooth(0, 1, 0.35f + 0.65f * charge);
                game.tune.play(Cue.TIDE, 0);
                game.lens.rush(0.05f * charge);
                game.jolt(0.3f * charge, charge > 0.6f ? 2 : 1);
                charge = 0;
            }
        } else a = diving ? -4600 : vy > 0 ? -1700 : -1250;
        vy += a * dt;
        y += vy * dt;
        if (y < sea - DEEP) {
            y = sea - DEEP;
            vy = Math.max(vy, 0);
        }
        boolean was = under;
        under = y < sea - 8;
        if (was != under && Math.abs(vy) > 240) { // 出水、入水：浪掀起来，近处的都打散
            breach = 0;
            game.tune.play(under ? Cue.SLAM : Cue.SHOCK, 0);
            game.jolt(0.45f, 2);
            for (int i = 0; i < 26; i++) spark(x + rng.range(-260, 420), sea + rng.range(-20, 20), rng.range(-260, 420), rng.range(200, 900), rng.range(4, 9), rng.range(0.5f, 1.0f));
            for (Peril q : game.perils) if (q.live && q.x > x - 300 && q.x < x + 640) game.shatter(q, true);
        }
        if (!under) charge = 0;
        return y;
    }

    // ---------------------------------------------------------------- 每一步

    /** 整个天地往回挪了 dx */
    void shift(float dx) {
        for (int i = 0; i < PAST; i++) px[i] += dx;
        for (int i = 0; i < BITS; i++) bx[i] += dx;
        for (int i = 0; i < GHOSTS; i++) ghostX[i] += dx;
        fromX += dx;
        toX += dx;
        leftX += dx;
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
        if (was >= Loot.SWORD) h.alight(900);
        else if (soft && !h.grounded) h.fling(720, true);
        h.guard = Math.max(h.guard, 1.6f);
        if (was == Loot.SWORD) {
            ghostX[nextGhost] = h.x + 30;
            ghostY[nextGhost] = h.y - 8;
            ghostT[nextGhost] = 0;
            nextGhost = (nextGhost + 1) % GHOSTS;
        }
        for (int i = 0; i < 26; i++) {
            if (was == Loot.CRANE || was == Loot.GOOSE) feather(h.x + rng.range(-90, 40), h.y + rng.range(20, 170), rng.range(-260, 260), rng.range(-120, 420));
            else spark(h.x + rng.range(-240, 190), h.y - 6, rng.range(-300, 420), rng.range(-380, 320), rng.range(3, 7), 0.7f);
        }
        game.tune.play(Cue.ALIGHT, 0);
    }

    void step(float dt) {
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i]) continue;
            bt[i] += dt;
            bx[i] += bu[i] * dt;
            by[i] += bv[i] * dt;
            if (bs[i] > 10) { // 羽毛飘得慢
                bu[i] *= 1 - 2.4f * dt;
                bv[i] = M.approach(bv[i], -90, 3, dt);
                bx[i] += 40 * M.sin(bt[i] * 7 + i) * dt;
            } else bv[i] -= 900 * dt;
        }
        for (int i = 0; i < GHOSTS; i++) ghostT[i] += dt;
        beasts.step(dt);
        if (kind < 0) return;
        Runner h = game.hero;
        if (h.state == Runner.DEAD || game.ride.kind >= 0 || driven() && h.state != Runner.RIDE) {
            stop();
            return;
        }
        if (h.state == Runner.RISEN) return; // 被影子从底下扔回来的工夫不算在里头
        h.aero = kind == Loot.CRANE ? Runner.CRANE : 0;
        if (game.knack.rite < 0) t += dt;
        beat += dt;
        if (h.flaps != flapSeen) {
            flapSeen = h.flaps;
            flapped();
        }
        px[head] = h.x + 60;
        py[head] = h.y;
        head = (head + 1) % PAST;
        if (kind == Loot.CRANE) {
            float g = game.road.hill(h.x + 200);
            if (g > Road.NONE) base = M.approach(base, g, 2.4f, dt);
            h.aeroTop = base + CEIL;
        } else if (kind == Loot.SWORD && rng.next() < 0.6f) spark(h.x - 150 + rng.range(-60, 60), h.y - 6 + rng.range(-12, 10), rng.range(-420, -160), rng.range(-60, 90), rng.range(2, 5), 0.5f);
        lights();
        boolean over = t > span && !(kind == Loot.KUN && under);
        if (over && (roadAhead() || h.grounded && !driven())) drop(true);
        else if (t > span + 4) {
            boolean low = !driven() && h.y < base + 40;
            drop(true);
            if (low) h.fling(1400, true); // 底下正好是断口：最后托一把
        }
    }

    /** 前头的天上摆光屑：鹤翼是一个接一个的弧，御剑是三层里换着走，墨龙是一道蜿蜒的长线，云鲲是海面上一起一落 */
    private void lights() {
        if (kind == Loot.GOOSE) return; // 踏雁的摆在每一跃的弧上
        Runner h = game.hero;
        float end = h.x + h.pace * Math.max(0, span - t - 0.8f) * 1.2f;
        while (nextLight < Math.min(h.x + 1900, end + 300)) {
            float at = nextLight;
            nextLight += 74;
            if (++lit % 11 > 8) continue; // 一串八九粒，空两粒
            float g = game.road.hill(at), floor = g > Road.NONE ? g : base;
            if (Math.abs(floor - base) > 300) floor = base;
            float y;
            if (kind == Loot.CRANE) {
                float u = at / 560, k = (float) Math.floor(u);
                y = floor + 130 + 110 * M.hash((int) k * 7 + 3) + 220 * M.sin(M.PI * (u - k));
            } else if (kind == Loot.DRAGON) y = floor + 290 + 170 * M.sin(at * M.TAU / 1700) + 50 * M.sin(at * M.TAU / 610);
            else if (kind == Loot.KUN) y = floor + 190 + 300 * Math.max(0, M.sin(at * M.TAU / 2200));
            else y = floor + LANE[(int) (M.hash((int) Math.floor(at / 814) * 13 + 5) * 3) % 3] + 46;
            game.loot(Loot.GLINT, at, y);
        }
    }

    private void feather(float x, float y, float u, float v) {
        bit(x, y, u, v, rng.range(12, 24), rng.range(0.7f, 1.5f));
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
    float fade() {
        float left = span - t, a = M.smooth(0, 0.35f, t);
        if (left < 1.6f && left > 0) a *= 0.62f + 0.38f * M.cos(left * 18);
        return a;
    }

    /** 过去第 ago 步人在哪儿（世界高度） */
    float pastY(int ago) {
        return py[((head - 1 - Math.min(PAST - 1, Math.max(0, ago))) % PAST + PAST) % PAST];
    }

    /** 人身后的那一层 */
    void behind(Gfx g, View v) {
        beasts.remains(g, v);
        if (kind < 0) return;
        if (kind == Loot.CRANE) {
            game.decor.light();
            wings(g, v.sx(game.hero.x, 0), v.sy(game.hero.y, 0), fade());
        } else beasts.behind(g, v, fade());
    }

    /** 盖在人身上的那一层：近的那只翅膀、云海的前浪、飘着的羽毛和墨点 */
    void front(Gfx g, View v) {
        Runner h = game.hero;
        Decor d = game.decor;
        if (kind == Loot.CRANE) { // 近的那只翅膀压在大氅上头，不然全给挡住了
            d.light();
            wing(g, v.sx(h.x, 0) - 16, v.sy(h.y, 0) - 84, strokeNow, openNow, 1, fade(), false);
        } else if (kind >= 0) beasts.front(g, v, fade());
        beasts.bits(g, v, bx, by, bu, bv, bt, bl, bs, kind);
    }

    /** 路上等着人捡的那一件 */
    void token(Gfx g, int kind, float x, float y, float k, float time) {
        g.glow(x, y, 104, 0x7A0A0820, false);
        if (kind != Loot.CRANE) {
            beasts.token(g, kind, x, y, k, time);
            return;
        }
        Decor d = game.decor;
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
    }

    // ---------------------------------------------------------------- 鹤翼

    /** 一对鹤翼：白羽黑梢，扇一下猛地压下去，再慢慢抬起来 */
    private void wings(Gfx g, float sx, float sy, float a) {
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
}
