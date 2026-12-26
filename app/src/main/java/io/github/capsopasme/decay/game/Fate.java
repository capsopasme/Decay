package io.github.capsopasme.decay.game;

/**
 * 命数：前面的路由它一段段编出来。每段都是写好的套路，长短按此刻的速度折算成秒，
 * 所以跑得再快，留给人反应的时间也差不多。难度 heat 从 0 涨到 1，过了 1 还会慢慢往上。
 *
 * 地图有三层：地面、半空（浮岛、屋檐、竹梢）、云上。地面一直有路可走；上头两层险一些，也肥一些。
 * 每跑半分多钟换一处地界，地貌和常出的套路都跟着换。
 */
final class Fate {
    private final Road road;
    private final Things things;
    private final Rng rng;

    /** 地面铺到哪儿了 */
    float x, y;
    /** 此刻的速度、难度、岁数 */
    float v = 640, heat, age;
    /** 山地的基准高度：起伏再大也会慢慢回来 */
    private static final float SEA = 0;
    private int last = -1, before = -1;
    /** 舞龙的时候只铺平缓的坡 */
    boolean arena;
    /** 戏班正在台上：只铺戏台 */
    boolean stage;
    /** 等着摆上去的：寿礼（三样各是哪一样，-1 没有）、坟（写着几岁）、上门叫阵的大将 */
    final int[] gifts = {-1, -1, -1};
    int tomb = -1;
    boolean general;
    /** 离上一场打斗隔了几段路 */
    private int calm;
    /** 头一世：先把动作一样样教过去 */
    int lesson = -1;
    /** 教学各处停在哪儿，{@link Life} 拿去放提示 */
    final float[] lessonAt = new float[5];
    /** 只排这一种套路，看画面和测试用 */
    int only = -1;
    final int[] laid = new int[KINDS];

    /** 各处地界从哪儿开始 */
    private final float[] markX = new float[8];
    private final int[] mark = new int[8];
    private int marks;
    int region = Vista.FIELD;
    private float regionLeft;
    int onlyRegion = -1;

    static final int STROLL = 0, STAKES = 1, ARCH = 2, KITES = 3, GULF = 4, ROOFS = 5, CRACKERS = 6, BOWL = 7, DOORS = 8, BELLS = 9,
            POLES = 10, TALISMANS = 11, LEAP = 12, DRUMS = 13, ROCKET = 14, ROOSTERS = 15, SPOUTS = 16, BRIDGE = 17, TIGERS = 18, MEDLEY = 19,
            ISLES = 20, GORGE = 21, SPRINGS = 22, TOWERS = 23, SKYWAY = 24, DUEL = 25, KINDS = 26;
    static final String[] NAMES = {"stroll", "stakes", "arch", "kites", "gulf", "roofs", "crackers", "bowl", "doors", "bells", "poles",
            "talismans", "leap", "drums", "rocket", "roosters", "spouts", "bridge", "tigers", "medley", "isles", "gorge", "springs", "towers", "skyway", "duel"};
    /** 多难才轮得到它 */
    private static final float[] FROM = {0, 0, 0.02f, 0, 0.03f, 0.05f, 0.08f, 0.12f, 0.10f, 0.14f, 0.20f, 0.24f, 0.04f, 0.12f, 0.10f, 0.08f, 0.28f, 0.04f, 0.26f, 0.34f,
            0.05f, 0.12f, 0.03f, 0.10f, 0.05f, 9};
    /** 四处地界各自常出什么 */
    private static final float[][] WEIGHT = {
            {0.5f, 1, 0.7f, 1.3f, 0.7f, 0, 1.1f, 1.1f, 0.3f, 0, 0, 0.5f, 1.4f, 0.4f, 0.8f, 1.1f, 0.6f, 0.3f, 1, 1.4f, 0.8f, 0, 0, 0, 1.8f, 0},
            {0.3f, 0.4f, 1, 0.4f, 0.4f, 1.8f, 0.9f, 0.2f, 1.2f, 1, 0, 0.3f, 0, 1.1f, 0.5f, 0.6f, 0.3f, 1.9f, 0.2f, 1, 0, 0, 0, 1.6f, 1.3f, 0},
            {0.3f, 1, 0.4f, 0.7f, 0.7f, 0, 0.3f, 0.3f, 0.2f, 0.3f, 1.1f, 1.3f, 0.6f, 0.3f, 0.5f, 0.2f, 0.4f, 0.2f, 1.3f, 1, 0.7f, 0, 2.6f, 0, 1.6f, 0},
            {0.2f, 0.5f, 0.3f, 0.6f, 1, 0, 0.2f, 0.3f, 0.2f, 0.6f, 0.6f, 0.9f, 1, 0.3f, 0.7f, 0.2f, 0.7f, 0.5f, 0.4f, 1, 1.9f, 2.4f, 0.2f, 0, 2, 0}};

    Fate(long seed, Road road, Things things) {
        rng = new Rng(seed);
        this.road = road;
        this.things = things;
    }

    void begin(float x0) {
        x = x0;
        y = SEA;
        last = before = -1;
        arena = stage = general = false;
        calm = 1;
        gifts[0] = gifts[1] = gifts[2] = -1;
        tomb = -1;
        marks = 0;
        settle(onlyRegion >= 0 ? onlyRegion : Vista.FIELD);
        road.open(x - 1400, y, 0, rng.next());
        road.node(x, y, 0);
        java.util.Arrays.fill(laid, 0);
    }

    private void settle(int where) {
        region = where;
        regionLeft = 34 * 700;
        markX[marks & 7] = marks == 0 ? x - 1e6f : x;
        mark[marks & 7] = where;
        marks++;
    }

    /** 此处是哪处地界 */
    int regionAt(float px) {
        for (int i = marks - 1; i >= Math.max(0, marks - 8); i--) if (markX[i & 7] <= px) return mark[i & 7];
        return region;
    }

    void shift(float dx) {
        x += dx;
        for (int i = 0; i < lessonAt.length; i++) lessonAt[i] += dx;
        for (int i = 0; i < 8; i++) markX[i] += dx;
    }

    // ---------------------------------------------------------------- 铺路的手

    /** 按此刻的速度，s 秒能跑多远 */
    private float sec(float s) {
        return s * v;
    }

    private float r(float a, float b) {
        return rng.range(a, b);
    }

    private boolean toss(float p) {
        return rng.next() < p;
    }

    /** 往前铺 len，高低变 dy，到头时坡度是 slope */
    private void go(float len, float dy, float slope) {
        x += len;
        y += dy;
        road.node(x, y, slope);
    }

    /** 起伏的一段路，走 s 秒 */
    private void ease(float s) {
        float len = sec(s);
        int n = Math.max(1, Math.round(len / 560));
        for (int i = 0; i < n; i++) {
            float back = (SEA - y) * 0.24f, wild = region == Vista.KARST ? 130 : region == Vista.TOWN ? 40 : 95;
            go(len / n, M.clamp(back + r(-wild, wild), -170, 170), 0);
        }
    }

    private void level(float s) {
        go(sec(s) * tight, 0, 0);
    }

    /** 老不死之后，一样比一样挨得更紧 */
    private float tight = 1;

    /** 断开 s 秒宽的口子，对岸高 dy，接着是新的山地 */
    private void gap(float s, float dy) {
        x += sec(s);
        y += dy;
        road.open(x, y, 0, rng.next());
        go(150, 0, 0); // 对岸先给一小截平地站稳
    }

    /** 到了对岸：地面回到海平面附近，留一截平地 */
    private void shore(float s, float ny) {
        x += sec(s);
        y = M.clamp(ny, -60, 160);
        road.open(x, y, 0, rng.next());
        go(180, 0, 0);
    }

    /** 半空的一块：屋顶、祥云、桩头、鼓、浮岛、韧竹。cx 是中心 */
    private void ledge(int kind, float cx, float top, float wide) {
        road.ledge(kind, cx - wide / 2, cx + wide / 2, top, top, 0, rng.next());
    }

    private void isle(float cx, float top, float wide) {
        road.ledge(Road.ISLE, cx - wide / 2, cx + wide / 2, top + r(-12, 12), top + r(-12, 12), r(4, 20), rng.next());
    }

    /** px 处的山地有多高；那儿是桥、是断口的话，就是最上头那层 */
    private float floor(float px) {
        for (int i = road.size - 1; i >= 0; i--) {
            Road.Slab s = road.get(i);
            if (s.kind == Road.HILL && s.x0 <= px && s.x1 >= px) return s.at(px);
        }
        float g = road.top(px);
        return g <= Road.NONE ? y : g;
    }

    private Thing put(int kind, float px, float up) {
        return things.add(kind, px, floor(px) + up);
    }

    private Thing stand(int kind, float px) {
        return things.stand(kind, px, floor(px));
    }

    private void stakes(float px, int n) {
        Thing o = stand(Thing.STAKES, px);
        o.note = n;
        o.w = 15 + n * 13;
    }

    private void beam(float px) {
        float g = floor(px);
        Thing o = things.add(Thing.BEAM, px, g + 64 + 134);
        o.root = g;
    }

    /** 一挂靶子排成一道弧：从 px 起，每隔 step 一个，中间拱起 arch */
    private void arc(int kind, float px, float step, int n, float base, float arch) {
        for (int i = 0; i < n; i++) {
            float u = n == 1 ? 0.5f : i / (n - 1f);
            things.add(kind, px + i * step, base + arch * 4 * u * (1 - u));
        }
    }

    /** 高处也不清静：难度上来之后，空当里会飘着黄符 */
    private void pest(float px, float py) {
        if (toss(0.75f * M.clamp(heat - 0.35f, 0, 1))) things.add(Thing.TALISMAN, px, py + r(-30, 60)).note = rng.below(2);
    }

    private int floating() {
        return toss(0.5f) ? Thing.LANTERN : Thing.KITE;
    }

    /** 从 from 到 to 这一段地面的头顶，再搭一条半空里的路；肯往上走的人有得赚 */
    private void canopy(float from, float to) {
        float cx = from + sec(0.5f), top = y + r(330, 400);
        if (to - from < sec(2.4f)) return;
        if (toss(0.45f)) road.gust(from + sec(0.02f), from + sec(0.34f), y, top + 190);
        else put(Thing.LANTERN, from + sec(0.1f), 215);
        int i = 0;
        while (true) {
            float wide = sec(r(0.5f, 0.85f)), open = sec(r(0.34f, 0.46f));
            if (cx + wide > to - sec(0.2f)) break;
            isle(cx + wide / 2, top, wide);
            float roll = rng.next();
            if (roll < 0.18f) things.add(Thing.PEACH, cx + wide * 0.6f, top + 84);
            else if (roll < 0.30f + 0.2f * heat && i > 0) things.stand(Thing.ROOSTER, cx + wide * 0.7f, top);
            else if (roll < 0.42f + 0.2f * heat && i > 0) things.stand(Thing.STAKES, cx + wide * 0.6f, top).note = 1;
            things.add(floating(), cx + wide + open * 0.5f, top + r(110, 190));
            pest(cx + wide * 0.9f, top + 150);
            cx += wide + open;
            top = M.clamp(top + r(-90, 110), y + 290, y + 560);
            i++;
        }
    }

    // ---------------------------------------------------------------- 编排

    void extend(float until) {
        while (x < until) {
            if (lesson >= 0) teach();
            else if (stage) scene(1.5f);
            else if (tomb >= 0) grave();
            else if (gifts[0] >= 0) offer();
            else if (arena) meadow();
            else if (general) duel(true);
            else pick();
        }
    }

    private void pick() {
        float from = x;
        if (regionLeft <= 0 && only < 0 && onlyRegion < 0) {
            ease(0.8f);
            settle((region + 1 + rng.below(3)) % 4);
        }
        int k = only;
        if (k < 0) {
            if (calm >= 3 && heat > 0.015f && toss(calm >= 5 ? 1 : 0.55f)) k = DUEL;
            else {
                float sum = 0;
                for (int i = 0; i < KINDS; i++) sum += weight(i);
                float at = rng.next() * sum;
                for (k = 0; k < KINDS - 2; k++) if ((at -= weight(k)) < 0) break;
            }
        }
        lay(k);
        before = last;
        last = k;
        calm++;
        float rest = Math.max(0.16f, r(0.62f, 0.95f) - 0.45f * Math.min(1.4f, heat)); // 喘口气
        if (k != DUEL && toss(0.75f * (heat - 0.45f))) { // 越往后，喘气的工夫里也不安生
            level(0.5f);
            float roll = rng.next();
            if (roll < 0.34f) stakes(x, 1 + rng.below(3));
            else if (roll < 0.62f) beam(x);
            else if (roll < 0.8f) stand(Thing.SPOUT, x);
            else put(Thing.TALISMAN, x, r(90, 200));
            level(0.35f);
        }
        ease(rest);
        regionLeft -= x - from;
    }

    private float weight(int i) {
        if (heat < FROM[i] || i == last || i == before) return 0;
        if (i == STROLL) return Math.max(0, 0.6f - heat * 1.5f);
        return WEIGHT[region][i];
    }

    void lay(int k) {
        laid[k]++;
        tight = 1 - 0.12f * M.clamp(heat - 1, 0, 2.6f);
        float hot = Math.min(1, heat), from = x;
        switch (k) {
            case STROLL: {
                ease(0.5f);
                put(floating(), x, 190);
                ease(0.7f);
                put(floating(), x, 220);
                ease(0.5f);
                break;
            }
            case STAKES: { // 桃木桩：一丛接一丛，桩子上头常常飘着东西
                int n = 2 + (int) (hot * 3 + rng.next());
                for (int i = 0; i < n; i++) {
                    level(M.lerp(1.12f, 0.70f, hot));
                    stakes(x - 60, 1 + rng.below(2 + (int) (hot * 2)));
                    if (toss(0.5f)) put(floating(), x + 40, r(200, 260));
                }
                level(0.35f);
                if (toss(0.6f)) canopy(from, x);
                break;
            }
            case ARCH: { // 低头，起跳，再低头
                int n = 1 + (int) (hot * 2.4f + rng.next());
                for (int i = 0; i < n; i++) {
                    level(0.75f);
                    beam(x - 30);
                    level(M.lerp(0.90f, 0.62f, hot));
                    if (toss(0.5f + hot * 0.4f)) stakes(x - 40, 1 + rng.below(2));
                    else put(Thing.LANTERN, x - 40, 170);
                }
                level(0.4f);
                break;
            }
            case KITES: { // 一串风筝架在桩子林上头：上了天就别下来
                level(0.4f);
                int n = 4 + (int) (hot * 5);
                float step = sec(0.36f), at = x + step;
                arc(Thing.KITE, at, step, n, y + 210, r(60, 220));
                for (int i = 2; i < n; i += 2) pest(at + (i + 0.5f) * step, y + 300);
                for (int i = 1; i < n; i += heat > 0.15f ? 1 : 2) {
                    level(0.36f * (heat > 0.15f ? 1 : 2));
                    if (i > 1) stakes(x, 1 + rng.below(3));
                }
                level(0.8f);
                if (toss(0.6f)) { // 风筝的尽头，云上还飘着一只桃
                    float cx = at + n * step + sec(0.35f);
                    isle(cx, y + 430, sec(0.7f));
                    things.add(Thing.PEACH, cx, y + 520);
                }
                break;
            }
            case GULF: { // 云海上的灯：一盏一盏踏过去，当中有歇脚的浮岛
                int n = 2 + (int) (hot * 4 + rng.next() * 2);
                float step = sec(M.lerp(0.44f, 0.38f, hot)), base = y + 120;
                for (int i = 2; i < n; i += 2) pest(x + sec(0.60f) + (i + 0.5f) * step, base + 90);
                level(0.3f);
                float at = x + sec(0.30f);
                for (int i = 0; i < n; i++) things.add(Thing.LANTERN, at + i * step, base + 90 * M.sin(i * 1.1f + rng.next()) + i * r(-6, 22));
                if (n > 3) isle(at + step * (n / 2 + 0.5f), base - 90, sec(0.42f));
                gap((0.30f * v + (n - 1) * step) / v + 0.34f, r(-60, 60));
                break;
            }
            case ROOFS: { // 屋脊上走：高低错落，檐下挂灯，脊上站着公鸡
                int n = 3 + (int) (hot * 2 + rng.next());
                float top = y + 40;
                for (int i = 0; i < n; i++) {
                    float wide = sec(r(0.62f, 0.90f)), open = sec(M.lerp(0.30f, 0.42f, hot));
                    x += open + wide / 2;
                    top = M.clamp(top + r(-100, 130), y - 60, y + 330);
                    ledge(Road.ROOF, x, top, wide);
                    float roll = rng.next();
                    if (i > 0 && roll < 0.35f + 0.2f * hot) things.stand(Thing.ROOSTER, x + wide * 0.28f, top);
                    else if (roll > 0.72f) things.stand(Thing.STAKES, x + wide * 0.2f, top).note = 1;
                    if (i > 0) bulb(x - wide / 2 - open * 0.5f, top + r(120, 190));
                    if (toss(0.4f)) { // 屋顶上头再飘一座小岛
                        isle(x + wide * 0.2f, top + r(320, 380), sec(0.42f));
                        things.add(toss(0.4f) ? Thing.PEACH : Thing.LANTERN, x + wide * 0.2f, top + 460);
                    }
                    x += wide / 2;
                }
                shore(0.34f, top - 60);
                break;
            }
            case CRACKERS: { // 一条街的鞭炮：斩响一挂，崩得老高，顺着往天上走
                level(0.5f);
                int n = 2 + (int) (hot * 2 + rng.next());
                for (int i = 0; i < n; i++) {
                    float g = floor(x);
                    Thing o = things.add(Thing.CRACKER, x, g + 165);
                    o.root = g + 262;
                    things.add(Thing.LANTERN, x + sec(0.42f), g + 500);
                    if (toss(0.5f)) {
                        isle(x + sec(0.78f), g + 430, sec(0.42f));
                        if (toss(0.5f)) things.add(Thing.PEACH, x + sec(0.8f), g + 530);
                    }
                    level(0.95f);
                }
                break;
            }
            case BOWL: { // 绣球滚下来：一脚踢回去，把前头一路的东西都撞碎
                level(0.3f);
                float climb = r(170, 260);
                go(sec(0.9f), climb, 0);
                stand(Thing.BALL, x - 40);
                if (heat > 0.3f) stand(Thing.BALL, x + sec(0.7f));
                level(0.5f);
                int n = 3 + (int) (hot * 4);
                for (int i = 0; i < n; i++) {
                    level(0.62f);
                    float roll = rng.next();
                    if (roll < 0.45f) stakes(x, 1 + rng.below(3));
                    else if (roll < 0.7f) stand(Thing.ROOSTER, x);
                    else door(x);
                }
                go(sec(0.8f), -climb, 0);
                break;
            }
            case DOORS: { // 一重重贴着门神的门
                int n = 2 + (int) (hot * 2 + rng.next());
                for (int i = 0; i < n; i++) {
                    level(M.lerp(0.85f, 0.62f, hot));
                    door(x);
                    if (i + 1 < n && toss(0.6f)) put(floating(), x + sec(0.40f), r(130, 230));
                }
                level(0.45f);
                break;
            }
            case BELLS: { // 一架编钟横过深谷
                int n = 6 + (int) (hot * 5);
                float step = sec(0.33f);
                level(0.25f);
                float at = x + sec(0.34f), base = y + 200;
                for (int i = 0; i < n; i++) {
                    Thing o = things.add(Thing.BELL, at + i * step, base - 40 * M.sin(i * M.PI / (n - 1)));
                    o.root = base + 96;
                    o.note = i == 0 ? 1 : i == n - 1 ? 2 : 0;
                }
                gap((0.34f * v + (n - 1) * step) / v + 0.36f, r(-40, 60));
                break;
            }
            case POLES: { // 梅花桩：桩头窄，来不及就踩空
                int n = 4 + (int) (hot * 3);
                float top = y + 30;
                for (int i = 0; i < n; i++) {
                    float hop = sec(M.lerp(0.44f, 0.50f, hot));
                    x += hop;
                    top = M.clamp(top + r(-60, 110), y - 40, y + 320);
                    ledge(Road.POLE, x, top, 150);
                    if (i % 2 == 1) things.add(toss(0.5f) ? Thing.BULB : Thing.LANTERN, x + hop * 0.5f, top + 190).root = top + 240;
                    else if (heat > 0.5f && i > 0 && toss(0.4f)) things.add(Thing.TALISMAN, x + hop * 0.6f, top + 170);
                }
                shore(0.42f, top - 60);
                break;
            }
            case TALISMANS: { // 符阵：定住、转正、扑过来
                level(0.4f);
                int n = 3 + (int) (hot * 3);
                for (int i = 0; i < n; i++) {
                    level(M.lerp(0.62f, 0.44f, hot));
                    put(Thing.TALISMAN, x, 110 + (i % 3) * 74).note = i % 2;
                }
                level(0.8f);
                if (toss(0.6f)) canopy(from, x);
                break;
            }
            case LEAP: { // 一路下冲，到底一扬，飞出去老远
                level(0.2f);
                float drop = r(300, 460), climb = drop - 230;
                if (climb > 0) go(sec(0.8f), climb, 0); // 先爬上坡顶，冲得才远
                go(sec(1.35f), -drop, -0.12f);
                go(sec(0.36f), 84, 0.66f);
                float lx = x, ly = y, up = Math.min(1100, 0.66f * (v + 280));
                int n = 3 + (int) (hot * 3);
                for (int i = 0; i < n; i++) { // 靶子就排在抛物线上
                    float s = 0.26f + i * 0.25f;
                    things.add(i % 3 == 2 ? Thing.KITE : Thing.LANTERN, lx + sec(s) * 1.2f, Math.max(ly + 130, ly + 60 + up * s - 0.5f * 2300 * s * s + i * 52));
                }
                if (toss(0.6f)) {
                    float cx = lx + sec(0.75f);
                    isle(cx, ly + up * 0.42f + 90, sec(0.5f));
                    things.add(Thing.PEACH, cx, ly + up * 0.42f + 180);
                }
                x += sec(0.62f + 0.10f * n);
                y = ly + 20;
                road.open(x, y, -0.22f, rng.next());
                go(sec(0.6f), -70, 0);
                break;
            }
            case DRUMS: { // 一面面大鼓：越蹦越高
                int n = 3 + (int) (hot * 2);
                float hop = sec(1.02f);
                level(0.2f);
                for (int i = 0; i < n; i++) {
                    x += i == 0 ? sec(0.36f) : hop;
                    ledge(Road.DRUM, x, y - 40 + r(-20, 20) + i * 26, 210);
                    int c = 1 + (int) (hot * 1.5f + rng.next());
                    for (int j = 0; j < c; j++) things.add(toss(0.7f) ? Thing.LANTERN : Thing.KITE, x + hop * (0.34f + 0.3f * j), y + 330 + 60 * j + i * 26);
                    if (toss(0.5f)) things.add(Thing.PEACH, x + hop * 0.5f, y + 540 + i * 26);
                    pest(x + hop * 0.72f, y + 260 + i * 26);
                }
                shore(0.72f, y);
                break;
            }
            case ROCKET: {
                level(0.7f);
                stand(Thing.ROCKET, x);
                level(0.7f);
                break;
            }
            case ROOSTERS: {
                int n = 1 + (int) (hot * 2.2f + rng.next());
                level(0.5f);
                for (int i = 0; i < n; i++) {
                    level(M.lerp(1.0f, 0.75f, hot));
                    stand(Thing.ROOSTER, x);
                    if (toss(0.5f)) put(Thing.LANTERN, x + sec(0.38f), 180);
                }
                level(0.4f);
                if (toss(0.6f)) canopy(from, x);
                break;
            }
            case SPOUTS: { // 喷花：矮不过去，只能翻过去，或者化墨穿过去
                int n = 1 + (int) (hot * 2.4f);
                for (int i = 0; i < n; i++) {
                    level(1.15f);
                    stand(Thing.SPOUT, x);
                    if (toss(0.7f)) put(floating(), x + sec(0.32f), 250);
                }
                level(0.6f);
                break;
            }
            case BRIDGE: { // 石拱长桥：桥上热闹，桥头上空还悬着一串灯
                level(0.25f);
                float span = sec(r(2.6f, 3.4f)), x0 = x - 70, x1 = x + span, rise = r(130, 200);
                road.ledge(Road.BRIDGE, x0, x1 + 70, y, y, rise, rng.next());
                int n = 2 + (int) (hot * 3);
                for (int i = 0; i < n; i++) {
                    float px = x + span * (0.28f + 0.6f * i / n);
                    float roll = rng.next();
                    if (roll < 0.34f) stand(Thing.ROOSTER, px);
                    else if (roll < 0.62f) door(px);
                    else if (roll < 0.8f) stakes(px, 1);
                    else put(Thing.LANTERN, px, 180);
                }
                for (int i = 0; i < 4; i++) bulb(x + span * (0.22f + 0.17f * i), y + rise + 330 + 50 * M.sin(i * 1.4f));
                isle(x + span * 0.92f, y + rise + 260, sec(0.5f));
                if (toss(0.5f)) things.add(Thing.PEACH, x + span * 0.92f, y + rise + 350);
                x = x1;
                road.open(x, y, 0, rng.next());
                go(190, 0, 0);
                break;
            }
            case TIGERS: {
                int n = 1 + (int) (hot * 1.8f + rng.next());
                level(0.4f);
                for (int i = 0; i < n; i++) {
                    level(M.lerp(0.95f, 0.72f, hot));
                    stand(Thing.TIGER, x);
                }
                level(0.6f);
                if (toss(0.5f)) canopy(from, x);
                break;
            }
            case ISLES: { // 跳岛：地断了，一座座浮岛排过去，有高有低
                level(0.2f);
                int n = 4 + (int) (hot * 3);
                float top = y;
                for (int i = 0; i < n; i++) {
                    float wide = sec(r(0.42f, 0.72f)), open = sec(M.lerp(0.34f, 0.46f, hot));
                    top = M.clamp(top + r(-110, 150), y - 80, y + 420);
                    isle(x + open + wide / 2, top, wide);
                    if (toss(0.8f)) things.add(floating(), x + open * 0.5f, top + r(110, 180));
                    float roll = rng.next();
                    if (i > 0 && roll < 0.2f + 0.2f * hot) things.stand(Thing.ROOSTER, x + open + wide * 0.72f, top);
                    else if (i > 0 && roll < 0.35f + 0.2f * hot) things.stand(Thing.STAKES, x + open + wide * 0.62f, top).note = 1;
                    else if (roll > 0.85f) things.add(Thing.PEACH, x + open + wide * 0.5f, top + 300);
                    if (i > 0) pest(x + open * 0.8f, top + 90);
                    x += open + wide;
                }
                shore(0.36f, top - 80);
                break;
            }
            case GORGE: { // 悬瀑峡：几秒宽的深谷，风口一个接一个，上下都有落脚处
                level(0.25f);
                int n = 3 + (int) (hot * 2 + rng.next());
                float at = x + sec(0.40f);
                for (int i = 0; i < n; i++) {
                    float wide = sec(0.42f), low = y - 260, top = y + r(460, 620);
                    road.gust(at, at + wide, low, top);
                    arc(i % 2 == 0 ? Thing.LANTERN : Thing.KITE, at + wide + sec(0.10f), sec(0.28f), 3, top - 170, 60);
                    float ix = at + wide + sec(0.58f);
                    isle(ix, y + (i % 2 == 0 ? 60 : -20) + r(-30, 60), sec(0.46f));
                    if (toss(0.5f)) isle(ix + sec(0.1f), top - 130, sec(0.4f));
                    if (toss(0.4f)) things.add(Thing.PEACH, ix + sec(0.1f), top - 20);
                    pest(ix, y + 210);
                    pest(ix + sec(0.2f), top - 250);
                    at += wide + sec(0.95f);
                }
                x = at;
                shore(0.10f, y);
                break;
            }
            case SPRINGS: { // 韧竹：一竿弹到下一竿，全程不落地
                int n = 3 + (int) (hot * 3);
                float hop = sec(1.0f), px = x + sec(0.55f), top = y + 120;
                boolean empty = heat > 0.25f && toss(0.5f); // 底下是空的
                for (int i = 0; i < n; i++) {
                    ledge(Road.BAMBOO, px, top, 170);
                    int c = 1 + (int) (hot + rng.next());
                    for (int j = 0; j < c; j++) things.add(toss(0.6f) ? Thing.LANTERN : toss(0.7f) || heat < 0.3f ? Thing.KITE : Thing.TALISMAN, px + hop * (0.36f + 0.28f * j), top + 330 - 40 * j);
                    if (toss(0.25f)) things.add(Thing.PEACH, px + hop * 0.5f, top + 500);
                    pest(px + hop * 0.7f, top + 170);
                    px += hop;
                    top = M.clamp(top + r(-40, 120), y + 90, y + 460);
                }
                if (empty) {
                    level(0.2f);
                    x = px - sec(0.5f);
                    shore(0.05f, y);
                } else {
                    level(1.1f);
                    while (x < px - sec(0.4f)) {
                        Road.Slab s = road.under(x, 1e8f);
                        if (s != null && s.kind == Road.HILL && toss(0.7f)) stakes(x, 1 + rng.below(3));
                        level(0.72f);
                    }
                }
                break;
            }
            case TOWERS: { // 层楼：一重高过一重，直上到云边，再从楼顶跃下
                int n = 4 + (int) (hot * 2 + rng.next());
                float top = y + 20;
                for (int i = 0; i < n; i++) {
                    float wide = sec(r(0.52f, 0.68f)), open = sec(0.30f);
                    x += open + wide / 2;
                    ledge(Road.ROOF, x, top, wide);
                    things.add(i % 2 == 0 ? Thing.BULB : Thing.LANTERN, x + wide / 2 + open * 0.4f, top + 210).root = top + 270;
                    if (i > 1 && toss(0.3f + 0.3f * hot)) things.stand(Thing.ROOSTER, x + wide * 0.3f, top);
                    else if (i > 0) pest(x + wide * 0.4f, top + 130);
                    x += wide / 2;
                    top += r(130, 165);
                }
                things.add(Thing.PEACH, x + sec(0.25f), top + 60);
                float down = top - 150;
                for (int i = 0; i < 5; i++) things.add(Thing.LANTERN, x + sec(0.42f + 0.20f * i), down - (down - y - 170) * i / 4f);
                shore(1.05f, y);
                break;
            }
            case SKYWAY: { // 天梯：一股风直送上云端，云上走一程，再一头扎下来
                level(0.35f);
                float g = y, deck = Vista.DECK + 80;
                road.gust(x, x + sec(1.05f), g, deck + 60);
                float cx = x + sec(1.02f), top = deck;
                int n = 4 + (int) (hot * 2 + rng.next());
                for (int i = 0; i < n; i++) {
                    float wide = sec(r(0.75f, 1.05f)), open = sec(0.32f);
                    ledge(Road.CLOUD, cx + wide / 2, top, wide);
                    if (i % 2 == 0) things.add(Thing.PEACH, cx + wide * 0.55f, top + 90);
                    else arc(Thing.LANTERN, cx + wide * 0.3f, sec(0.24f), 3, top + 150, 70);
                    pest(cx + wide * 0.8f, top + 130);
                    if (i > 0 && toss(0.35f * hot)) things.stand(Thing.TIGER, cx + wide * 0.85f, top);
                    things.add(Thing.KITE, cx + wide + open * 0.5f, top + 170);
                    cx += wide + open;
                    top = deck + r(-50, 110);
                }
                float down = deck - 60;
                for (int i = 0; i < 7; i++) things.add(Thing.LANTERN, cx + sec(0.10f + 0.10f * i), down - (down - g - 160) * i / 6f); // 一串灯直垂到地面
                while (x < cx + sec(0.9f)) { // 底下的路照样有得走
                    ease(0.85f);
                    float roll = rng.next();
                    if (roll < 0.45f) stakes(x, 1 + rng.below(2));
                    else if (roll < 0.6f && heat > 0.08f) stand(Thing.ROOSTER, x);
                    else put(Thing.LANTERN, x, 180);
                }
                ease(0.5f);
                break;
            }
            case DUEL:
                duel(false);
                break;
            default: { // 大杂烩：什么都有，一样紧接一样
                int n = 5 + (int) (heat * 5);
                float beat = M.lerp(0.72f, 0.56f, hot);
                int was = -1;
                for (int i = 0; i < n; i++) {
                    level(beat);
                    int c = rng.below(8);
                    if (c == was) c = (c + 3) % 8;
                    was = c;
                    if (c == 0) stakes(x, 1 + rng.below(3));
                    else if (c == 1) beam(x);
                    else if (c == 2) stand(Thing.ROOSTER, x);
                    else if (c == 3) door(x);
                    else if (c == 4) stand(Thing.TIGER, x);
                    else if (c == 5) put(Thing.TALISMAN, x, r(100, 240));
                    else if (c == 6) {
                        things.add(Thing.LANTERN, x + sec(0.18f), y + 180);
                        gap(0.36f, r(-40, 50));
                    } else {
                        Thing o = things.add(Thing.CRACKER, x, y + 165);
                        o.root = y + 262;
                    }
                    if (toss(0.45f)) put(floating(), x + sec(beat * 0.5f), r(200, 300));
                }
                level(0.5f);
                break;
            }
        }
    }

    private void door(float px) {
        stand(Thing.DOOR, px);
    }

    private void bulb(float px, float py) {
        things.add(Thing.BULB, px, py).root = py + 60;
    }

    // ---------------------------------------------------------------- 戏台

    /**
     * 打斗的场子：一段开阔的缓坡，半空浮着几座岛，挂着几盏灯，好让人打着打着就上了天。
     * 起头立一块看不见的牌子，跑到跟前戏班就登场；o.root 记着场子到哪儿为止。
     */
    private void duel(boolean big) {
        calm = 0;
        general = false;
        ease(0.5f);
        Thing cue = things.add(Thing.CUE, x, y);
        cue.note = big ? Troupe.GENERAL_CAST : Troupe.cast(heat, rng);
        float far = x + 3400;
        ease(1);
        while (x < far) scene(1.5f);
    }

    /** 散了场，前头还剩着一截戏台：撒几盏灯，夹着些桩子，好让连斩接得下去 */
    void curtain(float from) {
        float at = from + sec(1.1f);
        for (int i = 0; at < x - 200; i++) {
            put(i % 4 == 3 ? Thing.KITE : Thing.LANTERN, at, 175 + 70 * M.sin(i * 1.1f) + r(-15, 15));
            float roll = rng.next();
            if (i % 2 == 1) {
                if (roll < 0.55f) stakes(at + sec(0.30f), 1 + rng.below(1 + (int) (2.5f * Math.min(1, heat))));
                else if (roll < 0.55f + 0.4f * Math.min(1, heat)) stand(roll < 0.75f ? Thing.ROOSTER : Thing.TIGER, at + sec(0.32f));
            }
            at += sec(0.58f);
        }
    }

    /** 戏台的一截 */
    private void scene(float s) {
        float at = x;
        ease(s);
        float roll = rng.next();
        if (roll < 0.55f) {
            float top = y + r(250, 330), wide = sec(r(0.6f, 1.0f)), cx = at + sec(0.75f);
            isle(cx, top, wide);
            if (toss(0.4f)) isle(cx + sec(0.8f), top + r(150, 220), sec(0.5f));
        } else if (roll < 0.66f) road.gust(at + sec(0.4f), at + sec(0.62f), y, y + 420);
        if (toss(0.35f)) things.add(Thing.LANTERN, at + sec(1.2f), y + r(260, 460));
    }

    /** 生辰：三样寿礼一字排开，高中低各一样，斩哪样得哪样 */
    private void offer() {
        ease(0.9f);
        level(0.5f);
        float at = x;
        level(1.2f);
        for (int i = 0; i < 3; i++) {
            if (gifts[i] < 0) continue;
            Thing o = things.add(Thing.GIFT, at, floor(at) + 78 + i * 150);
            o.note = gifts[i];
            o.step = i;
        }
        gifts[0] = gifts[1] = gifts[2] = -1;
    }

    /** 前世的坟 */
    private void grave() {
        ease(0.6f);
        level(0.4f);
        stand(Thing.TOMB, x).note = tomb;
        tomb = -1;
        level(0.6f);
    }

    /** 舞龙时脚下的路：缓坡，隔一阵有一丛桩，头顶几座岛 */
    private void meadow() {
        float from = x;
        ease(1.3f);
        if (toss(0.45f)) isle(from + sec(0.7f), y + r(240, 320), sec(0.6f));
        else if (toss(0.45f + 0.3f * heat)) {
            level(0.3f);
            stakes(x, 1 + rng.below(2));
            level(0.3f);
        }
    }

    /** 头一世的路：桩、灯、牌坊、宽口子，一样样来 */
    private void teach() {
        switch (lesson++) {
            case 0:
                level(1.5f);
                stakes(x, 1);
                lessonAt[0] = x;
                level(1.5f);
                break;
            case 1:
                things.add(Thing.LANTERN, x, y + 150);
                lessonAt[1] = x;
                things.add(Thing.LANTERN, x + sec(0.45f), y + 210);
                things.add(Thing.LANTERN, x + sec(0.90f), y + 240);
                level(2.2f);
                break;
            case 2:
                beam(x);
                lessonAt[2] = x;
                level(1.7f);
                break;
            case 3:
                lessonAt[3] = x;
                gap(0.92f, -20);
                level(1.2f);
                break;
            default:
                lesson = -1;
                ease(0.6f);
                break;
        }
    }
}
