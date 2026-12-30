package io.github.capsopasme.decay.game;

/**
 * 铺路的。每一段地形都是冲着他会的某一手来的：断崖让人跳，刺门让人滑，风口让人滑翔，光带让人踩，花让人翻，
 * 长坡让人飞出去。长度一律按“他几秒能跑到”来量，跑得再快节奏也不变。
 */
final class Course {
    interface Host {
        Peril peril(int kind, float x, float y);

        Loot loot(int kind, float x, float y);

        /** 跑到 x 的时候登场 */
        void cue(int what, float x);

        /** 该给哪一样了；不到时候给 -1 */
        int due(float x);
    }

    /** 小怪、精英、头目：登场的记号 */
    static final int MOB = 0, ELITE = 1, BOSS = 2;

    private final Road road;
    private final Host host;
    private Rng rng;

    /** 铺到哪儿了 */
    float x, y;
    private float seed;
    /** 眼下的速度和火候 */
    float v = 640, heat;
    /** 正在给精英或头目留场子 */
    boolean stage;
    /** 只排这一种（看画面、测试用） */
    int only = -1;
    private int last = -1, before = -1, count;
    private float sinceMob, sinceElite, sinceBoss, laid;
    /** 还要隔多久才放精英、头目 */
    float eliteIn = 34, bossIn = 62;
    boolean noFoes;
    /** 首领模式：只铺一条缓坡长路当场子 */
    boolean arena;

    Course(Road road, Host host, long seed) {
        this.road = road;
        this.host = host;
        rng = new Rng(seed);
    }

    void begin(float x0) {
        x = x0;
        y = 60;
        last = before = -1;
        count = 0;
        sinceMob = sinceElite = sinceBoss = laid = 0;
        stage = false;
        seed = rng.next();
        road.open(x, y, 0, seed);
    }

    void shift(float dx) {
        x += dx;
        for (int i = 0; i < 24; i++) logX[i] += dx;
    }

    /** 头目或精英收场了，接着往下排 */
    void release(boolean boss) {
        stage = false;
        if (boss) {
            sinceBoss = 0;
            sinceElite *= 0.4f;
        } else sinceElite = 0;
        sinceMob = 0;
    }

    private float s(float seconds) {
        return seconds * v;
    }

    private float r(float a, float b) {
        return rng.range(a, b);
    }

    /** 哪一段是哪种路（自检用） */
    private final float[] logX = new float[24];
    private final int[] logKind = new int[24];
    private int logged;

    int kindAt(float px) {
        int best = -9;
        float at = -1e9f;
        for (int i = 0; i < Math.min(24, logged); i++) if (logX[i] <= px && logX[i] > at) {
            at = logX[i];
            best = logKind[i];
        }
        return best;
    }

    private void log(int kind) {
        logX[logged % 24] = x;
        logKind[logged % 24] = kind;
        logged++;
    }

    void extend(float until) {
        while (x < until) {
            float from = x;
            segment();
            float sec = (x - from) / v;
            laid += sec;
            if (!stage) {
                sinceMob += sec;
                sinceElite += sec;
                sinceBoss += sec;
            }
        }
    }

    // ---------------------------------------------------------------- 砖瓦

    private void to(float sec, float dy) {
        x += s(sec);
        y = M.clamp(y + dy, 14, 330);
        road.node(x, y, 0);
    }

    private void flat(float sec) {
        x += s(sec);
        road.node(x, y, 0);
    }

    /** 平缓地起伏着往前 */
    private void roll(float sec, float amp) {
        int n = Math.max(1, Math.round(sec / 0.75f));
        for (int i = 0; i < n; i++) {
            float want = y > 170 ? -1 : y < 45 ? 1 : rng.next() < 0.5f ? -1 : 1;
            to(sec / n, want * r(0.35f, 1) * amp);
        }
    }

    /** 断崖，对面高 dy */
    private void gap(float sec, float dy) {
        gapTo(x + s(sec), dy);
    }

    private void gapTo(float nx, float dy) {
        x = nx;
        y = M.clamp(y + dy, 14, 330);
        seed = rng.next();
        road.open(x, y, 0, seed);
    }

    private Peril thorn(int size, float px) {
        Peril p = host.peril(Peril.THORN, px, 0);
        if (p != null) {
            p.note = size;
            p.y = road.hill(px);
        }
        return p;
    }

    private void gate(float px) {
        Peril p = host.peril(Peril.GATE, px, 0);
        if (p != null) p.y = road.hill(px);
    }

    private void glints(float x0, float y0, float x1, float y1, float bow, int n) {
        for (int i = 0; i < n; i++) {
            float u = n == 1 ? 0.5f : i / (n - 1f);
            host.loot(Loot.GLINT, M.lerp(x0, x1, u), M.lerp(y0, y1, u) + bow * 4 * u * (1 - u));
        }
    }

    /** 顺着一跳的弧线撒一把光屑，跳点在 px 前头一点 */
    private void hop(float px, float gy, int n) {
        float half = s(0.33f);
        glints(px - half, gy + 130, px + half, gy + 130, 165, n);
    }

    /** 该给东西了就放在这儿 */
    private boolean treat(float px, float py) {
        int k = host.due(px);
        if (k < 0) return false;
        host.loot(k, px, py);
        return true;
    }

    // ---------------------------------------------------------------- 一段一段

    static final int KINDS = 27;
    /** 每种路多难才放出来、多常见。后八种：山岭、升降台、渡台、转轮、秋千台、索桥、荡环、甬道 */
    private static final float[] FROM = {0, 0, 0, 0, 0.06f, 0, 0, 0.04f, 0.06f, 0.03f, 0, 0, 0.08f, 0.10f, 0.05f, 0.12f, 0.07f, 0, 0.05f,
            0, 0.03f, 0.06f, 0.10f, 0.08f, 0, 0.03f, 0.05f},
            WEIGHT = {1.1f, 1, 1, 1.0f, 1, 1.1f, 1.2f, 1.1f, 1, 1.2f, 0.8f, 1, 0.8f, 0.8f, 1, 1, 1.1f, 1, 0.9f,
                    1.1f, 0.9f, 0.8f, 0.8f, 0.8f, 1.0f, 1.0f, 0.9f};

    private void segment() {
        if (arena) {
            log(-1);
            roll(1.5f, 26);
            return;
        }
        if (stage) {
            log(-1);
            roll(1.5f, 34);
            if (rng.next() < 0.4f) glints(x - s(1.1f), y + 40, x - s(0.6f), y + 40, 0, 4);
            return;
        }
        if (count++ < 1) {
            flat(1.6f);
            return;
        }
        if (!noFoes) {
            if (sinceBoss > bossIn) {
                sinceBoss = 0;
                stage = true;
                roll(1.2f, 20);
                host.cue(BOSS, x - s(0.6f));
                return;
            }
            if (sinceElite > eliteIn) {
                sinceElite = 0;
                eliteIn = 44;
                stage = true;
                roll(1.2f, 24);
                host.cue(ELITE, x - s(0.6f));
                return;
            }
            if (sinceMob > (laid < 30 ? 9 : 11 - 5 * Math.min(1, heat))) {
                sinceMob = 0;
                pack();
                return;
            }
        }
        if (only >= 0) {
            count++;
            roll(0.6f, 20);
            lay(only);
            return;
        }
        float sum = 0;
        for (int i = 0; i < KINDS; i++) if (open(i)) sum += WEIGHT[i];
        float pick = rng.next() * sum;
        int k = 0;
        for (int i = 0; i < KINDS; i++) {
            if (!open(i)) continue;
            pick -= WEIGHT[i];
            k = i;
            if (pick <= 0) break;
        }
        before = last;
        last = k;
        lay(k);
        roll(M.lerp(0.55f, 0.30f, Math.min(1, heat)), 30);
    }

    private boolean open(int i) {
        return heat >= FROM[i] && i != last && i != before;
    }

    /** 小怪：给一段干净的缓坡 */
    private void pack() {
        int n = heat > 0.55f && rng.next() < 0.6f ? 2 : 1;
        log(-2);
        roll(0.5f, 20);
        for (int i = 0; i < n; i++) {
            host.cue(MOB, x);
            roll(2.9f, 26);
        }
        flat(0.4f);
    }

    private void lay(int k) {
        log(k);
        float tight = Math.min(1, heat);
        switch (k) {
            case 0: { // 草坡：几丛红晶
                roll(0.5f, 40);
                int n = 1 + rng.below(2 + Math.round(tight * 2));
                for (int i = 0; i < n; i++) {
                    float px = x + s(0.2f);
                    int size = rng.next() < 0.35f + 0.4f * tight ? 1 : 0;
                    flat(0.4f);
                    thorn(size, px);
                    if (rng.next() < 0.7f) hop(px, road.hill(px), 5);
                    roll(M.lerp(1.15f, 0.80f, tight), 34);
                }
                break;
            }
            case 1: { // 断崖
                roll(0.5f, 30);
                float w = r(0.48f, 0.66f), x0 = x, y0 = y;
                gap(w, r(-90, 90));
                glints(x0 + s(0.02f), y0 + 150, x - s(0.02f), y + 150, 130, 7);
                roll(0.5f, 20);
                break;
            }
            case 2: { // 悬晶：一帘倒挂的，滑过去
                int n = 1 + rng.below(2 + Math.round(tight));
                flat(0.35f);
                for (int i = 0; i < n; i++) {
                    float px = x + s(0.22f);
                    flat(0.44f);
                    gate(px);
                    glints(px - s(0.12f), y + 24, px + s(0.12f), y + 24, 0, 4);
                    flat(M.lerp(0.85f, 0.5f, tight));
                }
                break;
            }
            case 3: { // 跳、滑、翻：认得清就不难
                flat(0.3f);
                int n = 2 + rng.below(2 + Math.round(tight)), was = -1;
                for (int i = 0; i < n; i++) {
                    float px = x + s(0.22f), roll = rng.next();
                    int what = heat > 0.2f && roll < 0.24f && was != 2 ? 2 : roll < 0.62f ? 0 : 1;
                    if (what == was && rng.next() < 0.6f) what = 1 - Math.min(1, what);
                    if (what == 2) {
                        px += s(0.40f);
                        flat(0.40f);
                    }
                    flat(0.44f);
                    if (what == 0) {
                        thorn(rng.below(2), px);
                        hop(px, y, 4);
                    } else if (what == 1) gate(px);
                    else tall(px);
                    flat(what == 2 ? 1.05f : M.lerp(0.95f, 0.68f, tight));
                    was = what;
                }
                break;
            }
            case 4: { // 晶墙：非得在空中再翻一下
                roll(0.6f, 30);
                float px = x + s(0.70f);
                flat(1.4f);
                for (int i = -1; i <= 1; i++) thorn(i == 0 ? 3 : 2, px + i * (138 + 0.02f * v));
                glints(px - s(0.46f), y + 190, px + s(0.46f), y + 190, 330, 11);
                roll(0.7f, 20);
                break;
            }
            case 5: { // 断崖上几块浮岛，一高一低
                roll(0.4f, 30);
                int n = 2 + rng.below(3);
                float h = y, px = x;
                for (int i = 0; i < n; i++) {
                    float up = i % 2 == 0 ? r(70, 160) : r(-130, -40);
                    px += s(r(0.38f, 0.50f));
                    float w = s(r(0.40f, 0.62f));
                    h = M.clamp(h + up, 40, 470);
                    road.ledge(Road.ISLE, px, px + w, h, rng.next());
                    if (i == n / 2) {
                        if (!treat(px + w / 2, h + 170)) glints(px + 20, h + 50, px + w - 20, h + 50, 0, 4);
                    } else glints(px + 30, h + 46, px + w - 30, h + 46, 0, 3);
                    px += w;
                }
                gapTo(px + s(0.44f), h - y - r(20, 90));
                roll(0.4f, 10);
                break;
            }
            case 6: { // 风口：张开大氅让它托着走
                roll(0.4f, 30);
                float x0 = x, y0 = y, w = s(r(1.9f, 2.5f));
                road.gust(x0 + s(0.16f), x0 + s(0.16f) + 230, y0 - 520, y0 + 470);
                if (w > s(2.15f)) road.gust(x0 + w * 0.62f, x0 + w * 0.62f + 200, y0 - 520, y0 + 400);
                glints(x0 + s(0.24f), y0 + 90, x0 + s(0.32f), y0 + 560, 0, 7);
                treat(x0 + s(0.76f), y0 + 600);
                glints(x0 + s(0.92f), y0 + 540, x0 + w * 0.94f, y0 + 260, 40, 8);
                gapTo(x0 + w, r(-30, 40));
                roll(0.5f, 10);
                break;
            }
            case 7: { // 光带：一起一伏荡过去
                roll(0.4f, 20);
                float x0 = x, y0 = y, w = s(r(2.6f, 3.6f)), up = r(150, 300);
                float a = x0 - s(0.02f), b = x0 + w;
                float y1 = y0 + 26, y2 = y0 + up, y3 = y0 - 20 + r(0, 60), y4 = y0 + 120;
                road.rail(rng.next(), a + 40, y1, 0, a + w * 0.28f, y2, 0, a + w * 0.58f, y3, 0, a + w * 0.84f, y4, 0.42f);
                Road.Slab q = road.under(a + w * 0.4f, 2000);
                for (int i = 0; i < 12; i++) {
                    float px = a + w * (0.10f + 0.70f * i / 11f);
                    if (i == 6 && treat(px, q.at(px) + 210)) continue;
                    host.loot(Loot.GLINT, px, q.at(px) + 42);
                }
                if (heat > 0.25f && rng.next() < 0.6f) {
                    Peril p = host.peril(Peril.THORN, a + w * 0.58f, y3 - 6);
                    if (p != null) p.note = 0;
                }
                gapTo(b + s(0.14f), r(-20, 30));
                roll(0.5f, 10);
                break;
            }
            case 8: { // 弹晶：一弹一弹地过去
                roll(0.4f, 20);
                int n = 1 + rng.below(3);
                float px = x + s(0.44f), h = y;
                for (int i = 0; i < n; i++) {
                    h = M.clamp(h - r(20, 60), -20, 200);
                    road.ledge(Road.SPRING, px - 95, px + 95, h, rng.next());
                    glints(px + s(0.14f), h + 300, px + s(1.12f), h + 300, 330, 9);
                    if (i == 0) treat(px + s(0.64f), h + 770);
                    px += s(1.34f);
                }
                gapTo(px - s(0.14f), h + 60 - y);
                roll(0.6f, 10);
                break;
            }
            case 9: { // 长坡，坡底翘起来：飞出去
                roll(0.3f, 10);
                if (y < 260) to(1.0f, 330 - y);
                to(1.05f, -r(210, 290));
                float x0 = x;
                x += s(0.30f);
                y += 112;
                road.node(x, y, 0.84f);
                float w = s(r(0.95f, 1.25f));
                glints(x + s(0.08f), y + 130, x + w * 0.94f, y + 60, 230, 11);
                treat(x + w * 0.5f, y + 470);
                gapTo(x + w, -r(40, 90));
                glints(x0 - s(0.7f), road.hill(x0 - s(0.7f)) + 40, x0 - s(0.5f), road.hill(x0 - s(0.5f)) + 40, 0, 3);
                roll(0.6f, 20);
                break;
            }
            case 10: { // 一级级崖阶，一阶一跳
                int n = 2 + rng.below(2);
                roll(0.3f, 10);
                if (y > 60) to(0.8f, 20 - y);
                for (int i = 0; i < n; i++) {
                    gapTo(x + 2, r(104, 150));
                    glints(x + 10, y + 60, x + 150, y + 60, 0, 3);
                    flat(r(0.62f, 0.85f));
                }
                to(1.0f, -130);
                break;
            }
            case 11: { // 三层路：地上有刺；跳一下够得着二层；再翻一下才上得去顶层，好东西在顶上
                roll(0.4f, 10);
                float x0 = x, y0 = y;
                int n = 2 + rng.below(2);
                float px = x0 + s(0.25f), h = y0 + r(158, 182);
                for (int i = 0; i < n; i++) {
                    float w = s(r(0.62f, 0.85f));
                    road.ledge(Road.ISLE, px, px + w, h, rng.next());
                    glints(px + 30, h + 44, px + w - 30, h + 44, 0, 4);
                    if (i > 0) {
                        float top = h + r(238, 268), tx = px - s(0.10f), tw = s(0.62f);
                        road.ledge(Road.ISLE, tx, tx + tw, top, rng.next());
                        if (!treat(tx + tw / 2, top + 84)) glints(tx + 24, top + 46, tx + tw - 24, top + 46, 0, 6);
                    }
                    px += w + s(0.32f);
                    h = M.clamp(h + r(-20, 30), y0 + 150, y0 + 200);
                }
                while (x < px) {
                    float a = x + s(0.35f);
                    flat(0.7f);
                    if (rng.next() < 0.75f) thorn(rng.below(2), a);
                    flat(M.lerp(0.5f, 0.34f, tight));
                }
                break;
            }
            case 12: { // 摆锤：挂在浮岛底下
                flat(0.6f);
                int n = 1 + rng.below(2);
                for (int i = 0; i < n; i++) {
                    float px = x + s(0.2f);
                    road.ledge(Road.ISLE, px - 130, px + 130, y + Peril.CHAIN + 66 + 40, rng.next());
                    Peril p = host.peril(Peril.BALL, px, y + Peril.CHAIN + 66);
                    if (p != null) p.seed = rng.next();
                    flat(1.15f);
                }
                break;
            }
            case 13: { // 滚石迎面滚下来
                roll(0.3f, 10);
                if (y > 90) to(0.8f, 40 - y);
                to(1.2f, 150);
                int n = 1 + rng.below(1 + Math.round(tight * 2));
                for (int i = 0; i < n; i++) {
                    Peril p = host.peril(Peril.BOULDER, x + s(0.2f), y + Peril.ROCK_R);
                    if (p != null) p.vx = -190;
                    to(0.74f, 26);
                }
                flat(0.4f);
                break;
            }
            case 14: { // 一踩就塌
                roll(0.4f, 10);
                int n = 4 + rng.below(4);
                float px = x + s(0.05f), h = y;
                for (int i = 0; i < n; i++) {
                    float w = s(0.26f);
                    h = M.clamp(h + r(-26, 30), 30, 300);
                    road.ledge(Road.CRUMB, px, px + w, h, rng.next());
                    if (i % 2 == 1) host.loot(Loot.GLINT, px + w / 2, h + 44);
                    px += w + s(0.07f);
                }
                gapTo(px + s(0.05f), h - y - 6);
                roll(0.4f, 10);
                break;
            }
            case 15: { // 跳过断崖，落地就得滑
                roll(0.4f, 20);
                float x0 = x, y0 = y;
                gap(r(0.50f, 0.64f), r(-40, 20));
                glints(x0 + s(0.04f), y0 + 150, x - s(0.04f), y + 150, 120, 6);
                float px = x + s(0.86f);
                flat(1.14f);
                gate(px);
                if (tight > 0.5f) {
                    float q = x + s(0.46f);
                    flat(0.8f);
                    thorn(1, q);
                }
                flat(0.4f);
                break;
            }
            case 16: { // 高晶：一跳过不去，得翻上去
                int n = 1 + rng.below(1 + Math.round(tight));
                roll(0.5f, 14);
                for (int i = 0; i < n; i++) {
                    float px = x + s(0.70f);
                    flat(1.40f);
                    tall(px);
                    if (i + 1 < n && rng.next() < 0.6f) {
                        float q = x + s(0.40f);
                        flat(0.8f);
                        gate(q);
                    }
                }
                flat(0.4f);
                break;
            }
            case 17: { // 天阶：一级级踏到云边上，再一路滑翔下来；底下照样有路
                roll(0.4f, 10);
                int n = 3 + rng.below(3);
                float px = x + s(0.20f), h = y;
                for (int i = 0; i < n; i++) {
                    h += r(150, 178);
                    float w = s(i == n - 1 ? 0.60f : 0.46f);
                    road.ledge(Road.ISLE, px, px + w, h, rng.next());
                    glints(px + 24, h + 46, px + w - 24, h + 46, 0, 3);
                    if (i == n - 1 && !treat(px + w * 0.6f, h + 90)) glints(px + 20, h + 96, px + w - 20, h + 96, 0, 5);
                    px += w + s(i == n - 1 ? 0 : 0.24f);
                }
                float down = Math.min(1.5f, (h - y) / 480);
                glints(px + s(0.10f), h + 60, px + s(down + 0.1f), y + 130, 60, 12);
                float end = px + s(down * 0.8f);
                while (x < end) {
                    float a = x + s(0.45f);
                    flat(0.9f);
                    if (rng.next() < 0.6f) thorn(rng.below(2), a);
                    flat(0.5f);
                }
                break;
            }
            case 18: { // 天堑：宽得要翻一次，或者张开大氅飘过去
                roll(0.5f, 14);
                float w = r(1.00f, 1.18f), x0 = x, y0 = y;
                gap(w, r(-90, 10));
                glints(x0 + s(0.06f), y0 + 170, x - s(0.06f), y + 150, 340, 11);
                roll(0.6f, 14);
                break;
            }
            case 19: { // 山岭：翻一道梁、下一道谷，崖上崖下接着走
                roll(0.3f, 10);
                int n = 2 + rng.below(2);
                for (int i = 0; i < n; i++) {
                    to(0.90f, r(252, 330) - y);
                    flat(0.24f);
                    float crest = x;
                    if (rng.next() < 0.45f) { // 梁到头是一道崖：跳下去
                        float top = y;
                        gapTo(x + s(0.34f), -r(160, 230));
                        glints(crest + s(0.02f), top + 90, x + s(0.16f), y + 120, 120, 6);
                        flat(0.5f);
                    } else {
                        to(0.95f, r(16, 70) - y);
                        glints(crest + s(0.10f), road.hill(crest + s(0.10f)) + 44, crest + s(0.60f), road.hill(crest + s(0.60f)) + 44, 30, 4);
                        float px = x + s(0.34f);
                        flat(0.62f);
                        if (rng.next() < 0.5f + 0.4f * tight) {
                            thorn(rng.below(2), px);
                            hop(px, road.hill(px), 4);
                        }
                    }
                    if (i == n / 2 && !treat(x, y + 150)) glints(x - s(0.1f), y + 120, x + s(0.1f), y + 120, 30, 3);
                }
                gapTo(x + 2, r(96, 140)); // 最后一步蹬上崖去
                flat(0.6f);
                break;
            }
            case 20: { // 升降台：断崖上几块上上下下的，看准了再跳
                roll(0.5f, 14);
                if (y > 200) to(0.8f, 150 - y);
                flat(0.2f);
                int n = 3 + rng.below(2);
                float y0 = y, px = x + s(0.20f), w = s(0.66f), amp = r(66, 94), rate = r(1.6f, 2.2f), phase = r(0, M.TAU);
                for (int i = 0; i < n; i++) {
                    road.mover(Road.LIFT, px + w / 2, y0, w / 2, amp, rate, phase + i * 2.4f, 0, rng.next());
                    if (i != n / 2 || !treat(px + w / 2, y0 + amp + 130)) glints(px + w * 0.25f, y0 + 140, px + w * 0.75f, y0 + 140, 40, 3);
                    px += w + s(0.20f);
                }
                gapTo(px, r(-30, 30));
                roll(0.5f, 10);
                break;
            }
            case 21: { // 渡台：几块来回摆渡的
                roll(0.5f, 14);
                if (y > 220) to(0.8f, 160 - y);
                flat(0.2f);
                float y0 = y, w = s(0.60f), amp = s(0.13f), px = x + s(0.34f), rate = r(1.3f, 1.7f), phase = r(0, M.TAU);
                for (int i = 0; i < 3; i++) {
                    float h = y0 + (i == 1 ? r(40, 90) : r(-20, 20));
                    road.mover(Road.FERRY, px + w / 2, h, w / 2, amp, rate, phase + i * M.PI, 0, rng.next());
                    if (i != 1 || !treat(px + w / 2, h + 170)) glints(px + w * 0.2f, h + 50, px + w * 0.8f, h + 50, 0, 4);
                    if (i < 2) glints(px + w + s(0.06f), h + 160, px + w + s(0.28f), h + 160, 60, 3);
                    px += w + s(0.32f);
                }
                gapTo(px, r(-30, 20));
                roll(0.5f, 10);
                break;
            }
            case 22: { // 转轮：一圈台子绕着轴转，两只轮子反着来
                roll(0.5f, 14);
                if (y > 210) to(0.8f, 180 - y);
                if (y < 140) to(0.6f, 180 - y);
                flat(0.2f);
                float y0 = y, radius = M.clamp(s(0.26f), 170, 230), half = 112, hub = x + s(0.12f) + radius + half, edge = hub;
                int wheels = heat > 0.2f || rng.next() < 0.4f ? 2 : 1;
                for (int i = 0; i < wheels; i++) {
                    float rate = (i % 2 == 0 ? 1 : -1) * r(0.85f, 1.15f), phase = r(0, M.TAU);
                    for (int j = 0; j < 4; j++) road.mover(Road.WHEEL, hub, y0 - 30, half, radius, rate, phase + j * M.PI / 2, 0, i * 0.5f + j * 0.1f);
                    if (i > 0 || !treat(hub, y0 + 20)) glints(hub - 50, y0 + 20, hub + 50, y0 + 20, 0, 3);
                    glints(hub - radius * 0.75f, y0 + radius + 20, hub + radius * 0.75f, y0 + radius + 20, 90, 6);
                    edge = hub + radius + half;
                    hub += 2 * radius + half + s(0.22f);
                }
                gapTo(edge + s(0.14f), r(-20, 20));
                roll(0.5f, 10);
                break;
            }
            case 23: { // 秋千台：吊在高处荡来荡去
                roll(0.5f, 14);
                if (y > 210) to(0.8f, 160 - y);
                flat(0.2f);
                int n = 3 + rng.below(2);
                float y0 = y, half = Math.max(125, s(0.20f)), arm = 520, amp = 0.24f, rate = r(1.5f, 1.9f), phase = r(0, M.TAU);
                float px = x + s(0.18f) + half + 60, step = 2 * half + s(0.22f);
                for (int i = 0; i < n; i++) {
                    road.mover(Road.SWAY, px, y0 + 14, half, amp, rate, phase + i * M.PI, arm, rng.next());
                    if (i != n - 1 || !treat(px, y0 + 210)) glints(px - half * 0.6f, y0 + 74, px + half * 0.6f, y0 + 74, 0, 3);
                    if (i + 1 < n) glints(px + half * 0.8f, y0 + 190, px + step - half * 0.8f, y0 + 190, 60, 3);
                    px += step;
                }
                gapTo(px - step + half + s(0.24f), r(-30, 20));
                roll(0.5f, 10);
                break;
            }
            case 24: { // 索桥：踩上去往下一坠，一截接一截
                roll(0.4f, 14);
                if (y < 110) to(0.7f, 150 - y);
                if (y > 260) to(0.7f, 220 - y);
                flat(0.2f);
                int n = 2 + rng.below(2);
                float y0 = y;
                for (int i = 0; i < n; i++) {
                    float x0 = x, w = s(r(1.25f, 1.75f)), deep = r(46, 70);
                    Road.Slab q = road.bridge(x0, x0 + w, y0, deep, rng.next());
                    float mid = x0 + w / 2;
                    boolean prize = i == n - 1 && treat(mid, y0 + 190);
                    for (int j = 0; j < 9; j++) {
                        float u = (j + 0.5f) / 9, gx = x0 + w * u;
                        if (!prize || Math.abs(u - 0.5f) > 0.12f) host.loot(Loot.GLINT, gx, q.at(gx) + 30);
                    }
                    x = x0 + w;
                    if (i + 1 < n) {
                        float from = x;
                        gapTo(from + s(0.30f), 0); // 桥墩之间断一截
                        glints(from + s(0.04f), y0 + 150, x - s(0.04f), y0 + 150, 70, 4);
                        flat(0.30f);
                    } else {
                        seed = rng.next();
                        road.open(x, y, 0, seed);
                    }
                }
                roll(0.5f, 10);
                break;
            }
            case 25: { // 荡环：深涧上头挂着一串环，抓住了荡过去
                roll(0.5f, 10);
                if (y > 200) to(0.8f, 140 - y);
                flat(0.3f);
                float y0 = y, len = 260, px = x + 210, step = len * 0.73f + 150 + v * 0.38f;
                int n = 3 + rng.below(2);
                float x0 = x;
                for (int i = 0; i < n; i++) {
                    road.loop(px, y0 + Runner.HANDS + len, len);
                    glints(px + len * 0.2f, y0 + 60, px + len * 0.75f, y0 + 110, -60, 4);
                    if (i + 1 < n) glints(px + len * 0.8f, y0 + 200, px + step - 120, y0 + 190, 70, 3);
                    else treat(px + len * 0.8f + v * 0.25f, y0 + 250);
                    px += step;
                }
                float land = px - step + len * 0.73f + v * 0.36f;
                gapTo(Math.max(x0 + s(1.3f), land), r(-40, 0));
                flat(0.5f);
                roll(0.4f, 10);
                break;
            }
            case 26: { // 甬道：头顶压着整块石头，矮身滑过去；胆大的从上头走
                roll(0.4f, 10);
                flat(0.7f);
                float x0 = x, y0 = y, w = s(r(1.6f, 2.2f)), under = y0 + 84, top = y0 + 196;
                road.roof(x0, x0 + w, under, top);
                road.ledge(Road.ISLE, x0, x0 + w, top, -1);
                Peril p = host.peril(Peril.GATE, x0, y0);
                if (p != null) p.note = 1;
                flat(w / v);
                glints(x0 + w * 0.12f, y0 + 30, x0 + w * 0.88f, y0 + 30, 0, 9);
                if (!treat(x0 + w * 0.55f, top + 90)) glints(x0 + w * 0.30f, top + 44, x0 + w * 0.70f, top + 44, 0, 5);
                if (heat > 0.2f && rng.next() < 0.6f) {
                    Peril q = host.peril(Peril.THORN, x0 + w * r(0.55f, 0.75f), top);
                    if (q != null) q.note = 0;
                }
                flat(0.7f);
                break;
            }
            default:
                break;
        }
    }

    /** 高晶一根：一跳的高度够不着顶 */
    private void tall(float px) {
        thorn(4, px);
        float gy = road.hill(px);
        glints(px - s(0.36f), gy + 230, px + s(0.36f), gy + 230, 330, 9);
    }
}
