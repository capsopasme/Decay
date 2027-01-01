package io.github.capsopasme.decay.game;

/**
 * 越往后才放出来的路。和 {@link Course} 里那些不一样：那些考的是会不会做，这些考的是看不看得清、来不来得及。
 * 凡是会变的东西都照着“主角还有几秒跑到”来动（见 {@link Peril#timed}），所以难归难，每一道都留了一条过得去的缝。
 */
final class Trials {
    /** 自检、看画面时 only 从这个数往上就是这里的 */
    static final int FIRST = 32;
    /** 飞矢、梅花桩、惊晶、疾风带、岔路、浮隙、星环、惊桥、晶浪、急板、混编 */
    static final int VOLLEY = 0, STAKES = 1, SNAPS = 2, STREAM = 3, FORK = 4, SLUICES = 5, ORBITS = 6, TREMOR = 7, SURGES = 8, PRESTO = 9, TANGLE = 10, KINDS = 11;
    private static final int[] FROM = {1, 1, 2, 2, 2, 3, 3, 3, 4, 2, 5};
    static final float[] WEIGHT = {1.0f, 0.9f, 1.1f, 0.8f, 1.0f, 1.1f, 0.9f, 1.0f, 1.0f, 1.5f, 1.6f};

    private final Course c;

    Trials(Course c) {
        this.c = c;
    }

    /** 这一重里有几成的路是这里的 */
    static float share(int tier) {
        return tier < 1 ? 0 : Math.min(0.84f, 0.36f + 0.09f * (tier - 1));
    }

    static int open(int tier, int last) {
        int m = 0;
        for (int i = 0; i < KINDS; i++) if (FROM[i] <= tier && i != last) m |= 1 << i;
        return m;
    }

    /** 老花样里太松的几样，第四重往后不再出 */
    static boolean stale(int kind) {
        return kind == 0 || kind == 2 || kind == 10;
    }

    // ---------------------------------------------------------------- 零件

    private float hill(float px) {
        float g = c.road.hill(px);
        return g > Road.NONE ? g : c.y;
    }

    /** 惊晶：note 见 {@link Peril#SNAP}。底下站的不是山地就自己给 y */
    private void snap(float px, float py, int note, float lead) {
        Peril p = c.host.peril(Peril.SNAP, px, py);
        if (p == null) return;
        p.note = note;
        p.wind = note == 4 ? Math.max(0.98f, lead + 0.3f) : lead; // 得翻的那种多留一截
    }

    private void snap(float px, int note) {
        snap(px, hill(px), note, Ordeal.lead(c.tier));
    }

    private void sluice(float px, int lane) {
        float seed = c.rng.next();
        for (int part = 0; part < 2; part++) {
            Peril p = c.host.peril(Peril.SLUICE, px, hill(px));
            if (p == null) return;
            p.note = part;
            p.seed = seed;
            p.low = lane;
            p.high = M.lerp(0.46f, 0.32f, Ordeal.over(c.tier, 3, 9));
            p.wind = Ordeal.lead(c.tier) + (lane == 2 ? 0.34f : 0.10f); // 顶上那道口子得跳了再翻，早一点告诉他
        }
    }

    private void shard(float px, int lane) {
        Peril p = c.host.peril(Peril.SHARD, px, hill(px));
        if (p == null) return;
        p.note = lane;
        p.k = M.lerp(0.55f, 0.95f, Ordeal.over(c.tier, 1, 8));
        p.wind = 1.5f;
    }

    private void orb(float px, float py, float r, float phase, float rate) {
        Peril p = c.host.peril(Peril.ORB, px, py);
        if (p == null) return;
        p.low = r;
        p.high = rate;
        p.seed = phase;
    }

    private void surge(float px, boolean behind) {
        Peril p = c.host.peril(Peril.SURGE, px, hill(px));
        if (p == null) return;
        p.k = behind ? -1.42f : M.lerp(0.45f, 0.75f, Ordeal.over(c.tier, 4, 9));
        p.wind = behind ? 1.25f : 1.45f;
    }

    /** 段头、段尾留的空当：越往后越短，一样接着一样来 */
    private float in(float sec) {
        return sec * M.lerp(1, 0.42f, Ordeal.over(c.tier, 3, 9));
    }

    // ---------------------------------------------------------------- 一段一段

    void lay(int k) {
        int tier = c.tier;
        switch (k) {
            case VOLLEY: { // 飞矢：一支接一支迎面飞来，跳、滑、还有一种站着不动就过去了
                c.flat(in(0.9f));
                int n = 4 + Math.min(5, tier / 2 + c.rng.below(2));
                int[] set = tier < 2 ? LOW_HEAD : ALL_LANES;
                float at = c.x + c.s(0.5f);
                int was = -1;
                for (int i = 0; i < n; i++) {
                    int lane = set[c.rng.below(set.length)];
                    if (lane == was && c.rng.next() < 0.6f) lane = set[c.rng.below(set.length)];
                    int type = lane == 0 ? LOW : lane == 1 ? HEAD : AIR;
                    at += c.s(was < 0 ? 0 : Math.max(Ordeal.beat(tier) * 0.92f, NEED[CLASS[was == 0 ? LOW : was == 1 ? HEAD : AIR]][CLASS[type]]));
                    reach(at);
                    shard(at, lane);
                    was = lane;
                }
                c.flat(in(0.5f));
                break;
            }
            case STAKES: { // 梅花桩：一根根窄柱，落脚只有一眨眼
                c.roll(in(0.4f), 20);
                if (c.y > c.level + 200) c.to(0.8f, c.level + 120 - c.y);
                int n = 5 + Math.min(4, tier / 2);
                float h = c.y, px = c.x, half = Math.max(72, c.s(M.lerp(0.13f, 0.085f, Ordeal.over(tier, 1, 8))));
                for (int i = 0; i < n; i++) {
                    boolean leap = tier >= 3 && c.rng.next() < 0.28f;
                    float up = leap ? c.r(190, 250) : h > c.y + 180 ? c.r(-190, -70) : c.r(-70, 120);
                    px += c.s(leap ? c.r(0.46f, 0.54f) : c.r(0.34f, 0.46f));
                    h = M.clamp(h + up, c.level + 30, c.level + 560);
                    c.road.ledge(Road.ISLE, px, px + 2 * half, h, c.rng.next());
                    if (!(i == n / 2 && c.treat(px + half, h + 120))) c.host.loot(Loot.GLINT, px + half, h + 56);
                    c.glints(px - c.s(0.2f), h + 150, px - c.s(0.04f), h + 120, 30, 2);
                    px += 2 * half;
                }
                c.gapTo(px + c.s(0.40f), M.clamp(h - c.y - c.r(20, 120), -200, 200));
                c.flat(in(0.35f));
                break;
            }
            case SNAPS: { // 惊晶：地缝和头顶都在发亮，到跟前才知道是哪一头
                c.flat(in(0.5f));
                int n = 2 + Math.min(3, tier / 3) + c.rng.below(2);
                int was = -1;
                for (int i = 0; i < n; i++) {
                    float roll = c.rng.next();
                    int note = tier >= 4 && roll < 0.20f && was != 4 ? 4 : roll < 0.60f ? c.rng.below(2) : Peril.HUNG;
                    float gap = Math.max(Ordeal.beat(tier), note == 4 || was == 4 ? 1.1f : 0.62f);
                    c.flat(gap);
                    float px = c.x - c.s(0.12f);
                    snap(px, note);
                    was = note;
                }
                c.flat(in(0.45f));
                break;
            }
            case STREAM: { // 疾风带：地上的风推着越跑越快，冲到头是一道平常跳不过去的天堑
                c.roll(in(0.4f), 14);
                c.flat(0.2f);
                float x0 = c.x, len = 1.5f;
                c.flat(len);
                c.road.stream(x0, c.x - 6);
                c.glints(x0 + c.s(0.1f), c.y + 36, x0 + c.s(0.7f), c.y + 36, 0, 7);
                if (tier >= 3) { // 风里还夹着东西
                    float px = x0 + c.s(0.95f);
                    if (tier >= 5) snap(px, c.rng.next() < 0.5f ? 0 : Peril.HUNG);
                    else if (c.rng.next() < 0.5f) c.thorn(0, px);
                    else c.gate(px);
                }
                float w = M.lerp(1.02f, 1.16f, Ordeal.over(tier, 2, 8)), lx = c.x, ly = c.y;
                c.gap(w, c.r(-60, 0));
                c.glints(lx + c.s(0.08f), ly + 170, c.x - c.s(0.08f), c.y + 130, 190, 10);
                c.treat((lx + c.x) / 2, ly + 440);
                c.flat(in(0.6f));
                break;
            }
            case FORK: { // 岔路：一上一下两条道，总有一条是死的
                c.flat(in(0.5f));
                int n = 3 + Math.min(3, tier / 3);
                float cell = Math.max(0.98f, 1.34f - 0.05f * tier), y0 = c.y;
                int was = -1, same = 0;
                boolean late = tier >= 5;
                for (int i = 0; i < n; i++) {
                    int up = c.rng.next() < 0.5f ? 1 : 0; // 堵的是上头还是底下
                    if (up == was && ++same > 1) up = 1 - up;
                    if (up != was) same = 0;
                    was = up;
                    float x0 = c.x;
                    c.flat(cell);
                    c.road.ledge(Road.ISLE, x0 + c.s(0.10f), c.x - c.s(0.10f), y0 + 176, c.rng.next());
                    float px = x0 + c.s(cell * 0.66f);
                    if (up == 1) {
                        if (late) snap(px, y0 + 176, 4, Ordeal.lead(tier));
                        else block(px, y0 + 176, 4);
                        c.glints(x0 + c.s(0.2f), y0 + 36, px + c.s(0.1f), y0 + 36, 0, 5);
                    } else {
                        if (late) snap(px, y0, 3, Ordeal.lead(tier) + 0.25f);
                        else block(px, y0, 3);
                        c.glints(x0 + c.s(0.2f), y0 + 220, px + c.s(0.1f), y0 + 220, 0, 5);
                    }
                }
                c.flat(in(0.5f));
                break;
            }
            case SLUICES: { // 浮隙：晶墙上只有一道口子，在三层里乱窜，到跟前才定
                c.flat(in(1.1f));
                int n = 1 + Math.min(3, (tier - 1) / 2);
                int was = -1;
                for (int i = 0; i < n; i++) {
                    int lane = c.rng.below(3);
                    if (lane == was) lane = (lane + 1 + c.rng.below(2)) % 3;
                    c.flat(i == 0 ? 0.5f : Math.max(1.18f, 1.6f - 0.05f * tier) + (was == 2 ? 0.12f : 0));
                    sluice(c.x - c.s(0.1f), lane);
                    was = lane;
                }
                c.flat(in(0.6f));
                break;
            }
            case ORBITS: { // 星环：几颗晶球绕着转，从缝里穿过去
                c.flat(in(0.9f));
                int n = 1 + Math.min(2, tier / 3);
                for (int i = 0; i < n; i++) {
                    c.flat(i == 0 ? 0.6f : M.lerp(1.5f, 1.15f, Ordeal.over(tier, 3, 9)));
                    wheel(c.x - c.s(0.1f), c.y + c.r(140, 190), c.r(140, 180), tier >= 5 && c.rng.next() < 0.5f ? 3 : 2);
                }
                c.flat(in(0.6f));
                break;
            }
            case TREMOR: { // 惊桥：踩过的塌，前头的有几块自己先塌
                c.roll(in(0.4f), 10);
                if (c.y > c.level + 220) c.to(0.8f, c.level + 160 - c.y);
                bridge(9 + Math.min(6, tier), false);
                c.roll(in(0.4f), 10);
                break;
            }
            case SURGES: { // 晶浪：一道道迎面涌过来
                c.flat(in(1.0f));
                int n = 2 + Math.min(3, tier / 3);
                for (int i = 0; i < n; i++) {
                    c.flat(i == 0 ? 0.5f : Math.max(0.72f, Ordeal.beat(tier) + 0.12f * c.rng.below(3)));
                    surge(c.x - c.s(0.1f), tier >= 6 && i > 0 && c.rng.next() < 0.4f);
                }
                c.flat(in(0.5f));
                break;
            }
            case PRESTO:
                presto(5 + Math.min(7, tier));
                break;
            default:
                tangle(c.rng.below(6));
                break;
        }
    }

    private static final int[] LOW_HEAD = {0, 1}, ALL_LANES = {0, 1, 2, 0, 1};

    /** 一丛立在那儿的红晶，脚下是什么都行 */
    private void block(float px, float py, int note) {
        Peril p = c.host.peril(Peril.THORN, px, py);
        if (p != null) p.note = note;
    }

    /** 一圈晶球：跑到跟前的时候，总有一颗正在最上头附近——不会齐刷刷挡在一条线上 */
    private void wheel(float px, float py, float r, int balls) {
        float rate = (c.rng.next() < 0.5f ? 1 : -1) * M.lerp(1.9f, 3.1f, Ordeal.over(c.tier, 3, 9)), phase = c.rng.next();
        for (int i = 0; i < balls; i++) orb(px, py, r, phase + i / (float) balls, rate);
    }

    private void bridge(int n, boolean arrows) {
        float w = c.s(0.30f), h = c.y, fuse = M.lerp(1.12f, 0.80f, Ordeal.over(c.tier, 3, 9));
        int row = 0;
        float x0 = c.x;
        for (int i = 0; i < n; i++) {
            float l = c.x + i * w;
            boolean doom = i > 1 && i < n - 1 && row < (c.tier >= 6 ? 2 : 1) && c.rng.next() < 0.42f;
            row = doom ? row + 1 : 0;
            Road.Slab s = c.road.ledge(Road.CRUMB, l + 3, l + w - 3, h, c.rng.next());
            if (doom) s.fuse = fuse;
            else c.host.loot(Loot.GLINT, l + w / 2, h + 44);
        }
        if (arrows) for (float u = 0.9f; u < n * 0.30f - 0.3f; u += Math.max(0.9f, Ordeal.beat(c.tier) + 0.25f)) {
            Peril p = c.host.peril(Peril.SHARD, x0 + c.s(u), h);
            if (p == null) break;
            p.note = c.rng.next() < 0.6f ? 2 : 1;
            p.k = 0.7f;
            p.wind = 1.5f;
        }
        c.gapTo(x0 + n * w + c.s(0.04f), 0);
    }

    // ---------------------------------------------------------------- 急板

    /** 一个动作：矮晶、悬晶、高晶、断口、贴地的矢、齐头的矢、半空的矢、惊晶（地上、头顶） */
    private static final int THORN = 0, GATE = 1, TALL = 2, GAP = 3, LOW = 4, HEAD = 5, AIR = 6, POP = 7, DROP = 8;
    /** 各算哪一类手上的活：跳、滑、翻、别动 */
    private static final int[] CLASS = {0, 1, 2, 0, 0, 1, 3, 0, 1};
    /** 上一样和下一样之间，手脚再快也得这么多秒 */
    private static final float[][] NEED = {{0.52f, 0.48f, 0.80f, 0.54f}, {0.42f, 0.40f, 0.74f, 0.40f}, {0.70f, 0.66f, 1.10f, 0.80f}, {0.50f, 0.40f, 0.76f, 0.36f}};
    private static final int[][] POOL = {
            {THORN, GATE, THORN, GATE, GAP}, // 二、三重
            {THORN, GATE, LOW, HEAD, GAP, TALL, THORN, GATE},
            {LOW, HEAD, AIR, POP, DROP, GAP, TALL, THORN, GATE},
            {LOW, HEAD, AIR, POP, DROP, POP, DROP, GAP, TALL}};

    /** 一口气连着好几样，踩着拍子来 */
    private void presto(int n) {
        int[] pool = POOL[c.tier < 4 ? 0 : c.tier < 5 ? 1 : c.tier < 7 ? 2 : 3];
        c.flat(in(0.5f));
        float at = c.x + c.s(0.3f), beat = Ordeal.beat(c.tier);
        int was = -1, run = 0;
        for (int i = 0; i < n; i++) {
            int what = pool[c.rng.below(pool.length)];
            if (was >= 0 && CLASS[what] == CLASS[was] && (++run > 1 || c.rng.next() < 0.5f)) {
                for (int q = 0; q < 6 && CLASS[what] == CLASS[was]; q++) what = pool[c.rng.below(pool.length)];
            }
            if (was < 0 || CLASS[what] != CLASS[was]) run = 0;
            if (was >= 0) at += c.s(Math.max(beat, NEED[CLASS[was]][CLASS[what]] + (what == GAP || was == GAP ? 0.16f : 0)));
            act(what, at);
            was = what;
        }
        c.flat(in(0.55f));
    }

    /** 路铺到能立东西的地方 */
    private void reach(float at) {
        float need = (at - c.x) / c.v + 0.12f;
        if (need > 0.02f) c.flat(need);
    }

    private void act(int what, float at) {
        if (what == GAP) {
            float half = c.s(0.22f);
            if (at - half > c.x + 4) c.flat((at - half - c.x) / c.v);
            float x0 = c.x;
            c.gapTo(Math.max(at, x0) + half, 0);
            c.glints(x0 + c.s(0.04f), c.y + 150, c.x - c.s(0.04f), c.y + 150, 100, 4);
            return;
        }
        reach(at);
        switch (what) {
            case THORN:
                c.thorn(c.rng.below(2), at);
                break;
            case GATE:
                c.gate(at);
                break;
            case TALL:
                c.tall(at);
                break;
            case LOW:
                shard(at, 0);
                break;
            case HEAD:
                shard(at, 1);
                break;
            case AIR:
                shard(at, 2);
                break;
            case POP:
                snap(at, c.rng.below(2));
                break;
            default:
                snap(at, Peril.HUNG);
        }
    }

    // ---------------------------------------------------------------- 混编

    private void tangle(int k) {
        int tier = c.tier;
        switch (k) {
            case 0: { // 天堑当中挂着一圈星环
                c.roll(in(0.5f), 14);
                float x0 = c.x, y0 = c.y;
                c.gap(0.92f, c.r(-60, 20));
                float mid = (x0 + c.x) / 2;
                wheel(mid, y0 + 210, 150, 2);
                c.glints(x0 + c.s(0.06f), y0 + 150, mid - 40, y0 + 250, 30, 4);
                c.flat(in(0.6f));
                break;
            }
            case 1: // 惊桥上还有飞矢
                c.roll(0.4f, 10);
                if (c.y > c.level + 220) c.to(0.8f, c.level + 160 - c.y);
                bridge(12, true);
                c.flat(in(0.5f));
                break;
            case 2: { // 顺着风冲过天堑，落地就是一道浮隙
                c.roll(in(0.4f), 14);
                float x0 = c.x;
                c.flat(1.3f);
                c.road.stream(x0, c.x - 6);
                float lx = c.x, ly = c.y;
                c.gap(1.04f, 0);
                c.glints(lx + c.s(0.08f), ly + 170, c.x - c.s(0.08f), c.y + 130, 190, 9);
                c.flat(1.25f);
                sluice(c.x - c.s(0.1f), c.rng.below(2));
                c.flat(in(0.5f));
                break;
            }
            case 3: { // 晶浪一道接一道，缝里还有头顶砸下来的
                c.flat(in(1.0f));
                int n = 3 + Math.min(2, tier / 4);
                for (int i = 0; i < n; i++) {
                    c.flat(Math.max(0.66f, Ordeal.beat(tier)));
                    if (i % 2 == 0) surge(c.x - c.s(0.1f), tier >= 6 && c.rng.next() < 0.3f);
                    else snap(c.x - c.s(0.1f), Peril.HUNG);
                }
                c.flat(in(0.5f));
                break;
            }
            case 4: { // 浮岛上迎着飞矢跳
                c.roll(in(0.4f), 20);
                if (c.y > c.level + 220) c.to(0.8f, c.level + 140 - c.y);
                float h = c.y, px = c.x;
                int n = 3 + Math.min(2, tier / 4);
                for (int i = 0; i < n; i++) {
                    px += c.s(c.r(0.36f, 0.44f));
                    float w = c.s(c.r(0.62f, 0.74f));
                    h = M.clamp(h + (i % 2 == 0 ? c.r(50, 120) : c.r(-120, -40)), c.level + 40, c.level + 420);
                    c.road.ledge(Road.ISLE, px, px + w, h, c.rng.next());
                    Peril p = c.host.peril(Peril.SHARD, px + w * 0.62f, h);
                    if (p != null) {
                        p.note = c.rng.next() < 0.5f ? 0 : 1;
                        p.k = 0.6f;
                        p.wind = 1.4f;
                    }
                    px += w;
                }
                c.gapTo(px + c.s(0.40f), M.clamp(h - c.y - c.r(20, 90), -160, 160));
                c.flat(in(0.4f));
                break;
            }
            default: { // 岔路口后头直接接急板
                c.flat(0.4f);
                float x0 = c.x, y0 = c.y;
                c.flat(1.1f);
                c.road.ledge(Road.ISLE, x0 + c.s(0.1f), c.x - c.s(0.1f), y0 + 176, c.rng.next());
                snap(x0 + c.s(0.74f), y0, 3, Ordeal.lead(tier) + 0.3f);
                c.glints(x0 + c.s(0.2f), y0 + 220, c.x - c.s(0.2f), y0 + 220, 0, 6);
                presto(4);
            }
        }
    }

    // ---------------------------------------------------------------- 给老花样添料

    /** 第三重往后，原来那些路上也不让人闲着。k 是哪种路，from 是它从哪儿起 */
    void spice(int k, float from) {
        int tier = c.tier;
        if (tier < 3) return;
        boolean form = k >= Course.PLUNGE;
        if (!form && c.rng.next() > Math.min(0.78f, 0.30f + 0.09f * (tier - 3))) return;
        float beat = Math.max(0.70f, Ordeal.beat(tier));
        switch (k) {
            case Course.PLUNGE: // 长坡上冲下去的时候迎面有飞矢
                lace(from + c.s(1.3f), from + c.s(3.1f), beat, false);
                return;
            case Course.CLIMB: // 一边往上爬，一边有东西往下来
                lace(from + c.s(0.9f), c.x - c.s(1.0f), beat * 1.25f, false);
                return;
            case Course.DUNES:
                lace(from + c.s(1.0f), c.x - c.s(0.6f), beat * 1.3f, false);
                return;
            case Course.CAVE: // 洞里头顶、脚下都藏着东西
                lace(from + c.s(1.9f), c.x - c.s(0.5f), 1.7f, true);
                return;
            case Course.LEAP: // 飞过去还没站稳
                snap(c.x - c.s(0.2f), c.rng.next() < 0.5f ? 0 : Peril.HUNG);
                c.flat(0.35f);
                return;
            case 1:
            case 18: // 断崖对面一落地就得再动一下
            case 9:
            case 19:
            case 24:
            default:
                c.flat(Math.max(0.62f, Ordeal.beat(tier) * 0.9f));
                if (tier >= 5 || c.rng.next() < 0.5f) snap(c.x - c.s(0.08f), c.rng.next() < 0.5f ? c.rng.below(2) : Peril.HUNG);
                else shard(c.x - c.s(0.08f), c.rng.below(2));
                c.flat(0.35f);
        }
    }

    /** 从 a 到 b，隔 step 秒放一样；脚下得有整块的地，旁边也得空着 */
    private void lace(float a, float b, float step, boolean hidden) {
        for (float px = a; px < b; px += c.s(step)) {
            if (c.road.hill(px) <= Road.NONE || c.road.hill(px - c.s(0.22f)) <= Road.NONE || c.road.hill(px + c.s(0.16f)) <= Road.NONE || c.host.near(px, c.s(0.5f))) continue;
            if (hidden) snap(px, c.rng.next() < 0.5f ? c.rng.below(2) : Peril.HUNG);
            else shard(px, c.rng.below(2));
        }
    }
}
