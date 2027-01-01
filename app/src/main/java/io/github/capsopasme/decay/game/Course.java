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

        /** x 左右 room 以内已经有伤人的东西了 */
        boolean near(float x, float room);

        /** 该给哪一样了；不到时候给 -1 */
        int due(float x);
    }

    /** 小怪、精英、头目：登场的记号 */
    static final int MOB = 0, ELITE = 1, BOSS = 2;

    final Road road;
    final Host host;
    Rng rng;

    /** 铺到哪儿了 */
    float x, y;
    private float seed;
    /** 眼下的速度和火候；跑到第几重了（见 {@link Ordeal}） */
    float v = 640, heat;
    int tier;
    private final Trials trials = new Trials(this);
    /** 刚上一重：下一段先铺一截喘气的 */
    private boolean breath;
    /** 正在给精英或头目留场子 */
    boolean stage;
    /** 只排这一种（看画面、测试用） */
    int only = -1;
    private int last = -1, before = -1, count, lastForm = -1, prevForm = -1, lastStyle = -1, prevStyle = -1;
    private final Deck segDeck = new Deck(KINDS, null), hardDeck = new Deck(Trials.KINDS, null);
    private final Deck formDeck = new Deck(ALL - PLUNGE, null);
    private final Deck styleDeck = new Deck(Strata.CAVE, null);
    private float sinceMob, sinceElite, sinceBoss, sinceForm, laid;
    /** 路的高低基准（见 {@link #band}）；地貌换到哪儿了 */
    float level;
    private float dressed;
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
        level = 0;
        last = before = -1;
        lastForm = prevForm = lastStyle = prevStyle = lastHard = -1;
        segDeck.reset();
        hardDeck.reset();
        breath = false;
        formDeck.reset();
        styleDeck.reset();
        count = 0;
        sinceMob = sinceElite = sinceBoss = laid = sinceForm = 0;
        dressed = x0 + 1100;
        stage = false;
        seed = rng.next();
        road.open(x, y, 0, seed);
    }

    void shift(float dx) {
        x += dx;
        dressed += dx;
        for (int i = 0; i < 24; i++) logX[i] += dx;
    }

    /** 上了一重：接下来先喘口气 */
    void breathe() {
        breath = true;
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

    float s(float seconds) {
        return seconds * v;
    }

    float r(float a, float b) {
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
            dress();
            segment();
            float sec = (x - from) / v;
            laid += sec;
            if (!stage) {
                sinceForm += sec;
                sinceMob += sec;
                sinceElite += sec;
                sinceBoss += sec;
            }
        }
    }

    // ---------------------------------------------------------------- 砖瓦

    void to(float sec, float dy) {
        x += s(sec);
        y = band(y + dy);
        road.node(x, y, 0);
    }

    /** 路在一条三百来高的带子里起伏，这条带子本身可以整个往上爬、往下沉 */
    float band(float h) {
        return M.clamp(h, level + 14, level + 330);
    }

    void flat(float sec) {
        x += s(sec);
        road.node(x, y, 0);
    }

    /** 平缓地起伏着往前 */
    void roll(float sec, float amp) {
        int n = Math.max(1, Math.round(sec / 0.75f));
        for (int i = 0; i < n; i++) {
            float want = y > level + 170 ? -1 : y < level + 45 ? 1 : rng.next() < 0.5f ? -1 : 1;
            to(sec / n, want * r(0.35f, 1) * amp);
        }
    }

    /** 断崖，对面高 dy */
    void gap(float sec, float dy) {
        gapTo(x + s(sec), dy);
    }

    void gapTo(float nx, float dy) {
        x = nx;
        y = band(y + dy);
        seed = rng.next();
        road.open(x, y, 0, seed);
    }

    Peril thorn(int size, float px) {
        Peril p = host.peril(Peril.THORN, px, 0);
        if (p != null) {
            p.note = size;
            p.y = road.hill(px);
        }
        return p;
    }

    void gate(float px) {
        Peril p = host.peril(Peril.GATE, px, 0);
        if (p != null) p.y = road.hill(px);
    }

    void glints(float x0, float y0, float x1, float y1, float bow, int n) {
        for (int i = 0; i < n; i++) {
            float u = n == 1 ? 0.5f : i / (n - 1f);
            host.loot(Loot.GLINT, M.lerp(x0, x1, u), M.lerp(y0, y1, u) + bow * 4 * u * (1 - u));
        }
    }

    /** 顺着一跳的弧线撒一把光屑，跳点在 px 前头一点 */
    void hop(float px, float gy, int n) {
        float half = s(0.33f);
        glints(px - half, gy + 130, px + half, gy + 130, 165, n);
    }

    /** 该给东西了就放在这儿 */
    boolean treat(float px, float py) {
        int k = host.due(px);
        if (k < 0) return false;
        host.loot(k, px, py);
        return true;
    }

    // ---------------------------------------------------------------- 一段一段

    static final int KINDS = 27;
    /** 大地势：深谷俯冲、登高、飞峡、连环浪坡、幽洞。隔一阵必来一回，不靠抽签 */
    static final int PLUNGE = 27, CLIMB = 28, LEAP = 29, DUNES = 30, CAVE = 31, ALL = 32;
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
        if (breath && only < 0) { // 一道长坡、一路光屑，没有一样伤人的
            breath = false;
            log(-3);
            roll(0.3f, 10);
            float x0 = x;
            roll(2.4f, 46);
            for (float a = x0 + s(0.1f); a < x - s(0.1f); a += s(0.07f)) host.loot(Loot.GLINT, a, road.hill(a) + 60 + 130 * Math.max(0, M.sin((a - x0) / s(0.62f) * M.PI)));
            return;
        }
        if (!noFoes) {
            if (sinceBoss > bossIn) {
                sinceBoss = 0;
                bossIn = 62 + 5 * Math.min(6, tier);
                stage = true;
                road.patch(x, x, Strata.PLAIN, 0); // 前头铺到一半的地貌到场子门口为止
                roll(1.2f, 20);
                host.cue(BOSS, x - s(0.6f));
                return;
            }
            if (sinceElite > eliteIn) {
                sinceElite = 0;
                eliteIn = 44 + 3 * Math.min(5, tier); // 越往后地形自己就够忙的，精英来得疏一点
                stage = true;
                roll(1.2f, 24);
                host.cue(ELITE, x - s(0.6f));
                return;
            }
            if (sinceMob > (laid < 30 ? 9 : 11 - 5 * Math.min(1, heat) + 2.2f * Math.min(6, tier))) {
                sinceMob = 0;
                pack();
                return;
            }
        }
        if (only >= 0) {
            count++;
            roll(0.6f, 20);
            if (only >= Trials.FIRST) hard(only - Trials.FIRST);
            else lay(only);
            return;
        }
        if (sinceForm > (laid < 40 ? 9 : 17 + 1.5f * Math.min(6, tier))) {
            sinceForm = 0;
            form(nextForm());
            return;
        }
        if (tier > 0 && rng.next() < Trials.share(tier)) {
            int k = hardDeck.drawWeighted(rng, Trials.WEIGHT, Trials.open(tier, lastHard));
            lastHard = k;
            hard(k);
            return;
        }
        int openMask = 0;
        for (int i = 0; i < KINDS; i++) if (open(i) && !(tier >= 4 && Trials.stale(i))) openMask |= 1 << i;
        int k = segDeck.drawWeighted(rng, WEIGHT, openMask);
        before = last;
        last = k;
        float from = x;
        lay(k);
        trials.spice(k, from);
        rest();
    }

    private int lastHard = -1;

    /** 两段之间歇多久：越往后越短 */
    private void rest() {
        roll(M.lerp(0.55f, 0.30f, Math.min(1, heat)) - 0.12f * Ordeal.over(tier, 3, 8), 30);
    }

    private void hard(int k) {
        log(Trials.FIRST + k);
        trials.lay(k);
        rest();
    }

    /** 下一个大地势：太高了就往下走，太低了就往上爬，局内洗牌袋保证五种大地势轮流出现 */
    private int nextForm() {
        if (level > 900) return lastForm == PLUNGE ? LEAP : PLUNGE;
        if (level < -700) return CLIMB;
        int forbid = 0;
        if (lastForm >= PLUNGE) forbid |= 1 << (lastForm - PLUNGE);
        if (prevForm >= PLUNGE) forbid |= 1 << (prevForm - PLUNGE);
        if (level > 700) forbid |= 1 << (CLIMB - PLUNGE);
        if (level < -500) forbid |= (1 << (PLUNGE - PLUNGE)) | (1 << (LEAP - PLUNGE));
        return PLUNGE + formDeck.draw(rng, null, false, -1, 0f, forbid);
    }

    private void form(int k) {
        prevForm = lastForm;
        lastForm = k;
        float from = x;
        lay(k);
        trials.spice(k, from);
        roll(0.6f - 0.2f * Ordeal.over(tier, 3, 8), 30);
    }

    /** 到了该换地貌的地方：往前铺一段新的（洗牌袋伪随机轮换地貌纹理） */
    private void dress() {
        if (x < dressed || count < 1 || stage || arena) return; // 打首领的场子保持清爽
        float len = s(r(4.5f, 8));
        int forbid = 0;
        if (lastStyle >= 0) forbid |= 1 << lastStyle;
        if (prevStyle >= 0) forbid |= 1 << prevStyle;
        int style = styleDeck.draw(rng, null, false, -1, 0f, forbid);
        prevStyle = lastStyle;
        lastStyle = style;
        road.patch(x, x + len, style, rng.next());
        dressed = x + len + s(r(0.2f, 0.9f));
    }

    private boolean open(int i) {
        return heat >= FROM[i] && i != last && i != before;
    }

    /** 小怪：给一段干净的缓坡 */
    private void pack() {
        int n = heat > 0.55f && rng.next() < 0.6f ? 2 : 1;
        log(-2);
        if (tier >= 4) n = 1;
        roll(0.5f, 20);
        for (int i = 0; i < n; i++) {
            host.cue(MOB, x);
            roll(2.9f - 0.5f * Ordeal.over(tier, 3, 7), 26);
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
                    h = M.clamp(h + up, level + 40, level + 470);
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
                    h = M.clamp(h - r(20, 60), level - 20, level + 200);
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
                if (y < level + 260) to(1.0f, level + 330 - y);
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
                if (y > level + 60) to(0.8f, level + 20 - y);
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
                if (y > level + 90) to(0.8f, level + 40 - y);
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
                    h = M.clamp(h + r(-26, 30), level + 30, level + 300);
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
                    to(0.90f, level + r(252, 330) - y);
                    flat(0.24f);
                    float crest = x;
                    if (rng.next() < 0.45f) { // 梁到头是一道崖：跳下去
                        float top = y;
                        gapTo(x + s(0.34f), -r(160, 230));
                        glints(crest + s(0.02f), top + 90, x + s(0.16f), y + 120, 120, 6);
                        flat(0.5f);
                    } else {
                        to(0.95f, level + r(16, 70) - y);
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
                if (y > level + 200) to(0.8f, level + 150 - y);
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
                if (y > level + 220) to(0.8f, level + 160 - y);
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
                if (y > level + 210) to(0.8f, level + 180 - y);
                if (y < level + 140) to(0.6f, level + 180 - y);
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
                if (y > level + 210) to(0.8f, level + 160 - y);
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
                if (y < level + 110) to(0.7f, level + 150 - y);
                if (y > level + 260) to(0.7f, level + 220 - y);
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
                if (y > level + 200) to(0.8f, level + 140 - y);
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
            case PLUNGE: { // 深谷：一条长坡直冲下去，越滑越快，底下是另一重天地
                roll(0.4f, 14);
                float drop = r(520, 680), x0 = x, y0 = y;
                slope(1.0f, -drop * 0.36f, 1);
                slope(1.0f, -drop * 0.22f, 2);
                slope(1.0f, -drop * 0.42f, 3);
                level = y - r(20, 90);
                for (float a = x0 + s(0.3f); a < x - s(0.1f); a += s(0.075f)) host.loot(Loot.GLINT, a, road.hill(a) + 46);
                treat(x0 + s(1.9f), road.hill(x0 + s(1.9f)) + 150);
                flat(0.5f);
                float px = x + s(0.2f);
                flat(0.5f);
                thorn(rng.below(2), px);
                hop(px, y, 5);
                flat(0.6f);
                break;
            }
            case CLIMB: { // 登高：缓坡接崖阶，一级级上到云上的台地
                roll(0.4f, 14);
                float rise = r(520, 660);
                level += rise;
                for (int i = 0; i < 3; i++) {
                    slope(0.85f, rise * 0.17f, 0);
                    flat(0.28f);
                    float wall = x, foot = y;
                    x += 2;
                    y += rise * 0.163f; // 一阶九十到一百一，蹬一步就上去
                    seed = rng.next();
                    road.open(x, y, 0, seed);
                    glints(wall - s(0.12f), foot + 190, wall + s(0.14f), y + 120, 60, 5);
                    flat(0.42f);
                    if (i == 1) treat(x, y + 150);
                }
                level = y - r(120, 220);
                glints(x + s(0.1f), y + 60, x + s(0.8f), y + 60, 0, 8);
                flat(0.9f);
                break;
            }
            case LEAP: { // 飞峡：下坡蓄势，翘头一跃，乘着谷里的风飞过去
                roll(0.4f, 14);
                slope(1.1f, -r(200, 270), 0);
                x += s(0.30f);
                y += 112;
                road.node(x, y, 0.84f);
                float lx = x, ly = y, w = s(r(2.2f, 2.6f)), fall = r(330, 450);
                road.gust(lx + s(0.34f), lx + s(0.34f) + 250, ly - 900, ly + 430);
                road.gust(lx + w * 0.64f, lx + w * 0.64f + 230, ly - 900, ly + 330);
                glints(lx + s(0.10f), ly + 140, lx + s(0.62f), ly + 500, 60, 7);
                treat(lx + w * 0.48f, ly + 520);
                glints(lx + s(0.78f), ly + 500, lx + w * 0.64f, ly + 130, 40, 7);
                glints(lx + w * 0.70f, ly + 200, lx + w * 0.96f, ly - fall + 130, 200, 8);
                x = lx + w;
                y = ly - fall;
                level = y - r(60, 200);
                seed = rng.next();
                road.open(x, y, 0, seed);
                flat(0.8f);
                break;
            }
            case DUNES: { // 连环浪坡：一道道大浪起伏着扑过来，浪头上脚会离地
                roll(0.4f, 14);
                int n = 4 + rng.below(2);
                if (y > level + 90) to(1.0f, level + 60 - y);
                float amp = r(100, 140), wave = s(r(1.15f, 1.35f)), x0 = x, y0 = y;
                for (int i = 1; i <= n * 4; i++) {
                    float u = i / 4f;
                    x = x0 + wave * u;
                    y = y0 + amp * (0.5f - 0.5f * M.cos(M.TAU * u)) * 2;
                    road.node(x, y, amp * M.TAU / wave * M.sin(M.TAU * u));
                }
                for (int i = 0; i < n; i++) {
                    float crest = x0 + wave * (i + 0.5f);
                    glints(crest - wave * 0.24f, y0 + amp * 2 + 30, crest + wave * 0.24f, y0 + amp * 2 + 30, 150, 6);
                    if (i == n / 2) treat(crest, y0 + amp * 2 + 250);
                    else if (i > 0 && rng.next() < 0.35f + 0.3f * tight) thorn(0, x0 + wave * i);
                }
                flat(0.5f);
                break;
            }
            case CAVE: { // 幽洞：钻进山肚子里，倒挂的晶帘一道接一道
                roll(0.4f, 14);
                float x0 = x;
                road.patch(x0, x0 + s(6.6f), Strata.CAVE, rng.next());
                prevStyle = lastStyle;
                lastStyle = Strata.CAVE;
                dressed = x0 + s(6.8f);
                flat(0.9f);
                for (int i = 0; i < 3; i++) {
                    if (i == 1) {
                        float px = x + s(0.4f);
                        flat(0.8f);
                        thorn(1, px);
                        hop(px, y, 5);
                    } else {
                        float px = x + s(0.3f);
                        flat(0.6f);
                        gate(px);
                        glints(px - s(0.14f), y + 24, px + s(0.14f), y + 24, 0, 5);
                    }
                    to(1.0f, r(-60, 60));
                    float a = x - s(0.55f);
                    if (!treat(a, road.hill(a) + 130) || i < 2) glints(x - s(0.8f), y + 130, x - s(0.3f), y + 130, 60, 6);
                }
                flat(0.8f);
                break;
            }
            default:
                break;
        }
    }

    /** 一截长坡：from 0 平起平收，1 起头平、尾上带着坡，2 两头都带坡，3 带着坡进来、收平 */
    void slope(float sec, float dy, int how) {
        float dx = s(sec), m = dy / dx;
        x += dx;
        y += dy;
        road.node(x, y, how == 1 || how == 2 ? m : 0);
    }

    /** 高晶一根：一跳的高度够不着顶 */
    void tall(float px) {
        thorn(4, px);
        float gy = road.hill(px);
        glints(px - s(0.36f), gy + 230, px + s(0.36f), gy + 230, 330, 9);
    }
}
