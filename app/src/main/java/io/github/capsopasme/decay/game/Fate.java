package io.github.capsopasme.decay.game;

/**
 * 命数：前面的路由它一段段编出来。每段都是写好的套路，长短按此刻的速度折算成秒，
 * 所以跑得再快，留给人反应的时间也差不多。难度 heat 从 0 涨到 1，过了 1 还会慢慢往上。
 */
final class Fate {
    private final Road road;
    private final Things things;
    private final Rng rng;

    /** 铺到哪儿了 */
    float x, y;
    /** 此刻的速度、难度、岁数 */
    float v = 640, heat, age;
    /** 山地的基准高度：起伏再大也会慢慢回来 */
    private static final float SEA = 0;
    private int last = -1, before = -1;
    /** 舞龙的时候只铺平缓的坡 */
    boolean arena;
    /** 等着摆上去的：寿礼（三样各是哪一样，-1 没有）、坟（写着几岁） */
    final int[] gifts = {-1, -1, -1};
    int tomb = -1;
    /** 头一世：先把四个动作一样样教过去 */
    int lesson = -1;
    /** 教学各处停在哪儿，{@link Life} 拿去放提示 */
    final float[] lessonAt = new float[5];
    /** 只排这一种套路，看画面和测试用 */
    int only = -1;
    final int[] laid = new int[KINDS];

    static final int STROLL = 0, STAKES = 1, ARCH = 2, KITES = 3, GULF = 4, ROOFS = 5, CRACKERS = 6, BOWL = 7, DOORS = 8, BELLS = 9,
            POLES = 10, TALISMANS = 11, LEAP = 12, DRUMS = 13, ROCKET = 14, ROOSTERS = 15, SPOUTS = 16, CLOUDS = 17, TIGERS = 18, MEDLEY = 19, KINDS = 20;
    static final String[] NAMES = {"stroll", "stakes", "arch", "kites", "gulf", "roofs", "crackers", "bowl", "doors", "bells", "poles",
            "talismans", "leap", "drums", "rocket", "roosters", "spouts", "clouds", "tigers", "medley"};
    /** 多难才轮得到它；排到的分量 */
    private static final float[] FROM = {0, 0, 0.02f, 0, 0.03f, 0.08f, 0.10f, 0.14f, 0.12f, 0.16f, 0.24f, 0.28f, 0.05f, 0.18f, 0.12f, 0.09f, 0.30f, 0.20f, 0.33f, 0.36f};
    private static final float[] WEIGHT = {0.5f, 1.0f, 1.0f, 1.0f, 1.1f, 1.2f, 1.1f, 0.9f, 0.9f, 0.8f, 0.8f, 1.0f, 1.0f, 0.8f, 0.7f, 1.0f, 0.8f, 0.9f, 1.0f, 2.2f};

    Fate(long seed, Road road, Things things) {
        rng = new Rng(seed);
        this.road = road;
        this.things = things;
    }

    void begin(float x0) {
        x = x0;
        y = SEA;
        last = before = -1;
        arena = false;
        gifts[0] = gifts[1] = gifts[2] = -1;
        tomb = -1;
        road.open(Road.HILL, x - 1400, y, 0, rng.next());
        road.node(x, y, 0);
        java.util.Arrays.fill(laid, 0);
    }

    void shift(float dx) {
        x += dx;
        for (int i = 0; i < lessonAt.length; i++) lessonAt[i] += dx;
    }

    // ---------------------------------------------------------------- 铺路的手

    /** 按此刻的速度，s 秒能跑多远 */
    private float sec(float s) {
        return s * v;
    }

    private float r(float a, float b) {
        return rng.range(a, b);
    }

    /** 往前铺 len，高低变 dy，到头时坡度是 slope */
    private void go(float len, float dy, float slope) {
        x += len;
        y += dy;
        road.node(x, y, slope);
    }

    /** 微微起伏的一段路，走 s 秒 */
    private void ease(float s) {
        float len = sec(s);
        int n = Math.max(1, Math.round(len / 520));
        for (int i = 0; i < n; i++) {
            float back = (SEA - y) * 0.22f;
            go(len / n, M.clamp(back + r(-80, 80), -120, 120), 0);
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
        road.open(Road.HILL, x, y, 0, rng.next());
        go(150, 0, 0); // 对岸先给一小截平地站稳
    }

    /** 半空的一块：屋顶、祥云、桩头、鼓。(cx) 是中心 */
    private Road.Slab ledge(int kind, float cx, float top, float wide) {
        Road.Slab s = road.open(kind, cx - wide / 2, top, 0, rng.next());
        road.node(cx + wide / 2, top, 0);
        return s;
    }

    private Thing put(int kind, float px, float up) {
        float g = road.top(px);
        if (g <= Road.NONE) g = y;
        return things.add(kind, px, g + up);
    }

    private Thing stand(int kind, float px) {
        float g = road.top(px);
        if (g <= Road.NONE) g = y;
        return things.stand(kind, px, g);
    }

    private void stakes(float px, int n) {
        Thing o = stand(Thing.STAKES, px);
        o.note = n;
        o.w = 15 + n * 13;
    }

    private void beam(float px) {
        float g = road.top(px);
        Thing o = things.add(Thing.BEAM, px, g + 64 + 134);
        o.root = g;
    }

    /** 一挂靶子排成一道弧：从 px 起，每隔 step 一个，中间拱起 arch */
    private void arc(int kind, float px, float step, int n, float base, float arch) {
        for (int i = 0; i < n; i++) {
            float u = n == 1 ? 0.5f : i / (n - 1f);
            Thing o = things.add(kind, px + i * step, base + arch * 4 * u * (1 - u));
            if (kind == Thing.KITE) o.vx = 0;
        }
    }

    private int floating() {
        return rng.next() < 0.5f ? Thing.LANTERN : Thing.KITE;
    }

    // ---------------------------------------------------------------- 编排

    void extend(float until) {
        while (x < until) {
            if (lesson >= 0) teach();
            else if (tomb >= 0) grave();
            else if (gifts[0] >= 0) offer();
            else if (arena) meadow();
            else pick();
        }
    }

    private void pick() {
        int k = only;
        if (k < 0) {
            float sum = 0;
            for (int i = 0; i < KINDS; i++) sum += weight(i);
            float at = rng.next() * sum;
            for (k = 0; k < KINDS - 1; k++) if ((at -= weight(k)) < 0) break;
        }
        lay(k);
        before = last;
        last = k;
        float rest = Math.max(0.16f, r(0.62f, 0.95f) - 0.45f * Math.min(1.4f, heat)); // 喘口气
        if (rng.next() < 0.75f * (heat - 0.45f)) { // 越往后，喘气的工夫里也不安生
            level(0.5f);
            float roll = rng.next();
            if (roll < 0.34f) stakes(x, 1 + rng.below(3));
            else if (roll < 0.62f) beam(x);
            else if (roll < 0.8f) stand(Thing.SPOUT, x);
            else put(Thing.TALISMAN, x, r(90, 200));
            level(0.35f);
        }
        ease(rest);
    }

    private float weight(int i) {
        if (heat < FROM[i] || i == last || i == before) return 0;
        if (i == STROLL) return Math.max(0, 0.6f - heat * 1.5f);
        return WEIGHT[i];
    }

    void lay(int k) {
        laid[k]++;
        tight = 1 - 0.12f * M.clamp(heat - 1, 0, 2.6f);
        float hot = Math.min(1, heat);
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
                    if (rng.next() < 0.6f) put(floating(), x + 40, r(200, 260));
                }
                level(0.35f);
                break;
            }
            case ARCH: { // 低头，起跳，再低头
                int n = 1 + (int) (hot * 2.4f + rng.next());
                for (int i = 0; i < n; i++) {
                    level(0.75f);
                    beam(x - 30);
                    level(M.lerp(0.90f, 0.62f, hot));
                    if (rng.next() < 0.5f + hot * 0.4f) stakes(x - 40, 1 + rng.below(2));
                    else put(Thing.LANTERN, x - 40, 170);
                }
                level(0.4f);
                break;
            }
            case KITES: { // 一串风筝架在桩子林上头：上了天就别下来
                level(0.4f);
                int n = 4 + (int) (hot * 5);
                float step = sec(0.36f), at = x + step;
                arc(Thing.KITE, at, step, n, y + 210, r(40, 150));
                for (int i = 1; i < n; i += heat > 0.15f ? 1 : 2) {
                    level(0.36f * (heat > 0.15f ? 1 : 2));
                    if (i > 1) stakes(x, 1 + rng.below(3));
                }
                level(0.8f);
                break;
            }
            case GULF: { // 云海上的灯：一盏一盏踏过去
                int n = 2 + (int) (hot * 4 + rng.next() * 2);
                float step = sec(M.lerp(0.44f, 0.38f, hot)), base = y + 120;
                level(0.3f);
                float from = x + sec(0.30f);
                for (int i = 0; i < n; i++) things.add(Thing.LANTERN, from + i * step, base + 70 * M.sin(i * 1.1f + rng.next()) + i * r(-6, 16));
                gap((0.30f * v + (n - 1) * step) / v + 0.34f, r(-60, 60));
                break;
            }
            case ROOFS: { // 屋脊上走：高低错落，檐下挂灯，脊上站着公鸡
                int n = 3 + (int) (hot * 2 + rng.next());
                float top = y + 40;
                for (int i = 0; i < n; i++) {
                    float wide = sec(r(0.62f, 0.86f)), open = sec(M.lerp(0.30f, 0.42f, hot));
                    x += open + wide / 2;
                    top = M.clamp(top + r(-90, 110), y - 60, y + 260);
                    ledge(Road.ROOF, x, top, wide);
                    float roll = rng.next();
                    if (i > 0 && roll < 0.35f + 0.2f * hot) things.stand(Thing.ROOSTER, x + wide * 0.28f, top);
                    else if (roll > 0.72f) things.stand(Thing.STAKES, x + wide * 0.2f, top).note = 1;
                    if (i > 0) bulb(x - wide / 2 - open * 0.5f, top + r(120, 190));
                    x += wide / 2;
                }
                x += sec(0.34f);
                y = M.clamp(top - 60, -60, 160);
                road.open(Road.HILL, x, y, 0, rng.next());
                go(170, 0, 0);
                break;
            }
            case CRACKERS: { // 一条街的鞭炮：斩响一挂，崩得老高，顺着往天上走
                level(0.5f);
                int n = 2 + (int) (hot * 2 + rng.next());
                for (int i = 0; i < n; i++) {
                    float g = road.top(x);
                    Thing o = things.add(Thing.CRACKER, x, g + 165);
                    o.root = g + 262;
                    things.add(Thing.LANTERN, x + sec(0.42f), g + 520);
                    if (rng.next() < 0.35f) things.add(Thing.PEACH, x + sec(0.62f), g + 640);
                    level(0.85f);
                }
                break;
            }
            case BOWL: { // 绣球滚下来：一脚踢回去，把前头一路的东西都撞碎
                level(0.3f);
                float climb = r(150, 220);
                float from = x;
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
                    if (i + 1 < n && rng.next() < 0.6f) put(floating(), x + sec(0.40f), r(130, 230));
                }
                level(0.45f);
                break;
            }
            case BELLS: { // 一架编钟横过深谷
                int n = 6 + (int) (hot * 5);
                float step = sec(0.33f);
                level(0.25f);
                float from = x + sec(0.34f), base = y + 200;
                for (int i = 0; i < n; i++) {
                    Thing o = things.add(Thing.BELL, from + i * step, base - 40 * M.sin(i * M.PI / (n - 1)));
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
                    top = M.clamp(top + r(-70, 90), y - 40, y + 220);
                    ledge(Road.POLE, x, top, 150);
                    if (i % 2 == 1) things.add(rng.next() < 0.5f + heat * 0.2f ? Thing.BULB : Thing.LANTERN, x + hop * 0.5f, top + 190).root = top + 240;
                    else if (heat > 0.5f && i > 0 && rng.next() < 0.4f) things.add(Thing.TALISMAN, x + hop * 0.6f, top + 170);
                }
                x += sec(0.42f);
                y = M.clamp(top - 60, -60, 160);
                road.open(Road.HILL, x, y, 0, rng.next());
                go(170, 0, 0);
                break;
            }
            case TALISMANS: { // 符阵：定住、转正、扑过来
                level(0.4f);
                int n = 3 + (int) (hot * 3);
                for (int i = 0; i < n; i++) {
                    level(M.lerp(0.62f, 0.44f, hot));
                    Thing o = put(Thing.TALISMAN, x, 110 + (i % 3) * 74);
                    o.note = i % 2;
                }
                level(0.8f);
                break;
            }
            case LEAP: { // 一路下冲，到底一扬，飞出去老远
                level(0.2f);
                float drop = r(230, 330);
                go(sec(1.25f), -drop, -0.12f);
                go(sec(0.34f), 70, 0.62f);
                float lx = x, ly = y, up = Math.min(1100, 0.62f * (v + 260));
                int n = 3 + (int) (hot * 3);
                for (int i = 0; i < n; i++) { // 靶子就排在抛物线上
                    float s = 0.26f + i * 0.25f;
                    things.add(i % 3 == 2 ? Thing.KITE : Thing.LANTERN, lx + sec(s) * 1.2f, Math.max(ly + 130, ly + 60 + up * s - 0.5f * 2300 * s * s + i * 46));
                }
                if (rng.next() < 0.4f) things.add(Thing.PEACH, lx + sec(0.5f) * 1.2f, ly + up * 0.5f + 90);
                float wide = 0.62f + 0.10f * n;
                x += sec(wide);
                y = ly + 20;
                road.open(Road.HILL, x, y, -0.22f, rng.next());
                go(sec(0.6f), -70, 0);
                break;
            }
            case DRUMS: { // 一面面大鼓：越蹦越高
                int n = 3 + (int) (hot * 2);
                float hop = sec(1.02f);
                level(0.2f);
                x -= sec(0.42f);
                for (int i = 0; i < n; i++) {
                    x += i == 0 ? sec(0.42f) + sec(0.36f) : hop;
                    ledge(Road.DRUM, x, y - 40 + r(-20, 20), 210);
                    int c = 1 + (int) (hot * 1.5f + rng.next());
                    for (int j = 0; j < c; j++) things.add(rng.next() < 0.7f ? Thing.LANTERN : Thing.KITE, x + hop * (0.34f + 0.3f * j), y + 330 + 60 * j);
                    if (i == n - 1 && rng.next() < 0.5f) things.add(Thing.PEACH, x + hop * 0.5f, y + 520);
                }
                x += sec(0.72f);
                road.open(Road.HILL, x, y, 0, rng.next());
                go(190, 0, 0);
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
                    if (rng.next() < 0.5f) put(Thing.LANTERN, x + sec(0.38f), 180);
                }
                level(0.4f);
                break;
            }
            case SPOUTS: { // 喷花：矮不过去，只能翻过去，或者化墨穿过去
                int n = 1 + (int) (hot * 2.4f);
                for (int i = 0; i < n; i++) {
                    level(1.0f);
                    stand(Thing.SPOUT, x);
                    if (rng.next() < 0.7f) put(floating(), x + sec(0.32f), 250);
                }
                level(0.6f);
                break;
            }
            case CLOUDS: { // 岔路：底下不好走，云上有桃
                level(0.2f);
                float g = y, step = sec(0.72f);
                int n = 3 + (int) (hot * 2);
                put(Thing.LANTERN, x + sec(0.10f), 210);
                float cx = x + sec(0.62f), top = g + 300;
                float x0 = x;
                // 先把地铺好，再搭云：地是按从左到右排的，云要插在正确的次序里
                float total = sec(0.62f) + n * step + sec(0.3f);
                for (int i = 0; i < n; i++) {
                    float at = cx + i * step;
                    things.add(i % 2 == 1 ? Thing.PEACH : Thing.LANTERN, at, top + 34 * i + 74);
                }
                go(total, 0, 0);
                for (int i = 0; i < n; i++) {
                    float at = cx + i * step;
                    if (i > 0) stakes(at - step * 0.3f, 2);
                    clouds[i][0] = at;
                    clouds[i][1] = top + 34 * i;
                }
                float ex = x, ey = y;
                for (int i = 0; i < n; i++) ledge(Road.CLOUD, clouds[i][0], clouds[i][1], step * 0.62f);
                road.sort();
                // 接着原来那块地往前
                x = ex;
                y = ey;
                road.open(Road.HILL, x, y, 0, rng.next()).joined = true;
                road.join(x);
                go(200, 0, 0);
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
                break;
            }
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
                    if (rng.next() < 0.45f) put(floating(), x + sec(beat * 0.5f), r(200, 300));
                }
                level(0.5f);
                break;
            }
        }
    }

    private final float[][] clouds = new float[8][2];

    private void door(float px) {
        stand(Thing.DOOR, px);
    }

    private void bulb(float px, float py) {
        things.add(Thing.BULB, px, py).root = py + 60;
    }

    /** 生辰：三样寿礼一字排开，高中低各一样，斩哪样得哪样 */
    private void offer() {
        ease(0.9f);
        level(0.5f);
        float at = x;
        level(1.2f);
        for (int i = 0; i < 3; i++) {
            if (gifts[i] < 0) continue;
            Thing o = things.add(Thing.GIFT, at, road.top(at) + 78 + i * 150);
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

    /** 舞龙时脚下的路：缓坡，隔一阵有一丛桩 */
    private void meadow() {
        ease(1.1f);
        if (rng.next() < 0.45f + 0.3f * heat) {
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
