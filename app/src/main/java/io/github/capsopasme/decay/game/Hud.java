package io.github.capsopasme.decay.game;

/** 界面：字越少越好。左上三枚心火和分数；右下和 Decay 一个摆法——大的普攻键，捡到的技能绕着它排，最高处是蚀日；头目来了顶上一线血 */
final class Hud {
    private final Skim game;

    /** 键位：普攻、四个技能格、大招。横坐标从右边往里数 */
    static final int NONE = -1, ATTACK = 0, ULT = 5;
    final Menu menu;
    private static final float[] KX = {116, 296, 306, 202, 66, 70}, KY = {588, 634, 498, 408, 394, 262}, KR = {74, 54, 46, 46, 46, 54};
    /** 第几个技能格摆在哪个键位上：先斗笠那一格，往上绕，最后是下头那格 */
    private static final int[] SLOT_KEY = {2, 3, 4, 1};
    private float hurt = 9, heal = 9, nameAge = 9, warnAge = 9, clock;
    private String name = "";
    private int nameHue = -1;
    private boolean teach;
    /** 0 滑，1 跳，2 得翻一下 */
    private int warnKind;
    private float shownScore;
    private final char[] digits = new char[12];
    private final String[] cache = new String[4];
    private final int[] cached = {-1, -1, -1, -1};

    Hud(Skim game) {
        this.game = game;
        menu = new Menu(game);
    }

    /** 护体死气使出来过没有：后添的手势，老玩家也得提一次 */
    boolean knowsWard = true;

    void begin(boolean learned) {
        teach = !learned;
        hurt = heal = nameAge = warnAge = flyAge = subAge = chainAge = chaseAge = 9;
        shownScore = 0;
        menu.clear();
    }

    private float keyX(int i) {
        return game.width - game.safeRight - 26 - KX[i];
    }

    static int slotOf(int key) {
        for (int i = 0; i < SLOT_KEY.length; i++) if (SLOT_KEY[i] == key) return i;
        return -1;
    }

    /** 点在哪个键上；空着的技能格不算键，照样能在那儿划 */
    int keyAt(float x, float y) {
        for (int i = 0; i < KX.length; i++) {
            if (M.hypot(x - keyX(i), y - KY[i]) >= KR[i] * 1.2f) continue;
            int slot = slotOf(i);
            if (slot < 0 || game.knack.slot[slot] >= 0) return i;
        }
        return NONE;
    }

    private void keys(Gfx g, Mesh m) {
        Arms arms = game.arms;
        Knack k = game.knack;
        Arts arts = game.arts;
        arts.keysTick(game.time);
        boolean riding = game.hero.state == Runner.RIDE;
        float open = M.smooth(0, 0.12f, arms.window); // 返照的空当：普攻键外头收着一圈光
        if (open > 0) g.glow(keyX(ATTACK), KY[ATTACK], KR[ATTACK] * (1.7f + 0.12f * M.sin(clock * 16)), M.alpha(0xC0E8D8FF, open), true);
        if (game.darts.armed() && !arms.near && open <= 0 && !riding) toss(g, m, arms.held); // 揣着飞行道具：键上换成它和还剩几发
        else arts.button(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], arms.near || open > 0 ? Arts.EDGE : Arts.KUNAI, riding ? 1 : 0, 0, game.time, arms.held && !riding);
        if (open > 0) {
            float x = keyX(ATTACK), y = KY[ATTACK], left = M.clamp(arms.window / 1.0f, 0, 1);
            m.begin(g);
            m.arc(x, y, KR[ATTACK] + 12, 4.5f, -M.PI / 2, -M.PI / 2 + M.TAU * left, false, M.alpha(0xFFFFF4FF, open));
            m.end();
            text(g, "返照", x, y - KR[ATTACK] - 24, 30, M.alpha(0xFFFFFFFF, open), Gfx.CENTER);
        }
        arts.button(g, keyX(ULT), KY[ULT], KR[ULT], Arts.SUN, 1 - k.energy, 0, game.time, false);
        arts.charge(g, keyX(ULT), KY[ULT], KR[ULT], k.energy);
        for (int i = 0; i < Knack.SLOTS; i++) {
            int kind = k.slot[i];
            if (kind < 0) continue;
            int key = SLOT_KEY[i], hue = Gear.HUE[kind];
            float x = keyX(key), y = KY[key], r = KR[key], pop = Math.max(1 - M.smooth(0, 0.35f, k.gotAge[i]), 0);
            if (k.gotAge[i] < 0) continue; // 珠子还在路上
            arts.dish(g, x, y, r, hue, pop, k.usedAge[i] < 0.12f);
            m.begin(g);
            Gear.icon(m, kind, x, y, r * 0.52f, M.mix(hue, 0xFFFFFFFF, 0.6f));
            for (int n = 0; n < k.count[i]; n++) m.disc(x + (n - (k.count[i] - 1) / 2f) * 15, y + r * 0.80f, 4.5f, 0xFFFFFFFF);
            m.end();
        }
    }

    private void toss(Gfx g, Mesh m, boolean down) {
        Darts d = game.darts;
        int hue = Gear.HUE[d.kind];
        float x = keyX(ATTACK), y = KY[ATTACK], r = KR[ATTACK], pop = 1 - M.smooth(0, 0.4f, d.fresh);
        game.arts.dish(g, x, y, r, hue, pop, down);
        m.begin(g);
        Gear.icon(m, d.kind, x + 2, y - r * 0.08f + 3, r * 0.52f, 0x90100820);
        Gear.icon(m, d.kind, x, y - r * 0.08f, r * 0.52f, M.mix(hue, 0xFFFFFFFF, 0.6f));
        float left = M.clamp(d.ammo / (float) Darts.LOAD, 0, 1); // 外圈一段一段的是弹数
        for (int i = 0; i < Darts.LOAD; i++) {
            float a = -M.PI / 2 + i * M.TAU / Darts.LOAD, b = a + M.TAU / Darts.LOAD - 0.14f;
            m.arc(x, y, r + 9, 5, a, b, false, i < left * Darts.LOAD - 0.01f ? M.mix(hue, 0xFFFFFFFF, 0.35f) : 0x50201838);
        }
        m.end();
        text(g, COUNTS[Math.min(d.ammo, Darts.FULL)], x, y + r * 0.78f, 30, 0xFFFFFFFF, Gfx.CENTER);
    }

    private static final String[] COUNTS = new String[Darts.FULL + 1];

    static {
        for (int i = 0; i < COUNTS.length; i++) COUNTS[i] = String.valueOf(i);
    }

    /** 出的是哪一招：左上角淡淡地报一下 */
    private void move(Gfx g, Mesh m, float l) {
        Arms a = game.arms;
        if (a.nameAge >= 1.2f) return;
        float k = M.smooth(1.2f, 0.8f, a.nameAge) * M.smooth(0, 0.08f, a.nameAge), x = l - 20 - 30 * (1 - M.smooth(0, 0.18f, a.nameAge));
        float y = game.bossMode ? 204 : 182;
        text(g, a.name, x, y, 34, M.alpha(0xFFF4ECFF, k), Gfx.LEFT);
        m.begin(g);
        m.line(x, y + 14, x + 96 * M.smooth(0, 0.35f, a.nameAge), y + 12, 3, M.alpha(0xCC8E4BE8, k));
        m.end();
    }

    void step(float dt) {
        clock += dt;
        hurt += dt;
        heal += dt;
        nameAge += dt;
        subAge += dt;
        chainAge += dt;
        chaseAge += dt;
        warnAge += dt;
        flyAge += dt;
        menu.step(dt);
        shownScore = game.phase == Skim.PLAY ? M.approach(shownScore, game.score(), 9, dt) : game.score();
    }

    void hurt() {
        hurt = 0;
    }

    void heal() {
        heal = 0;
    }

    private float flyAge = 9, flyX, flyY;
    private int flyKey, flyKind;

    /** 捡到的技能：珠子拖着光飞到它的键位上 */
    void fly(float x, float y, int slot, int kind) {
        flyAge = 0;
        flyX = x;
        flyY = y;
        flyKey = SLOT_KEY[slot];
        flyKind = kind;
    }

    private void flight(Gfx g, Mesh m) {
        if (flyAge > Knack.FLIGHT + 0.35f) return;
        float tx = keyX(flyKey), ty = KY[flyKey], bx = M.lerp(flyX, tx, 0.35f), by = Math.min(flyY, ty) - 230;
        int hue = Gear.HUE[flyKind];
        float u = M.clamp(flyAge / Knack.FLIGHT, 0, 1);
        if (u < 1) {
            float e = u * u * (3 - 2 * u), px = 0, py = 0;
            m.begin(g);
            m.additive(true);
            for (int i = 0; i <= 14; i++) { // 身后一道弯弯的彩尾
                float q = Math.max(0, e - i * 0.028f), x = bezier(flyX, bx, tx, q), y = bezier(flyY, by, ty, q), a = 1 - i / 14f;
                if (i > 0) m.line(px, py, x, y, 24 * a + 1, 24 * a, M.alpha(hue, 0.85f * a), M.alpha(hue, 0.75f * a));
                if (i > 0 && i < 9) m.line(px, py, x, y, 7 * a, 6.4f * a, M.alpha(0xFFFFFFFF, a), M.alpha(0xFFFFFFFF, a * 0.9f));
                px = x;
                py = y;
            }
            for (int i = 0; i < 6; i++) {
                float q = Math.max(0, e - 0.04f - i * 0.05f);
                Gem.twinkle(m, bezier(flyX, bx, tx, q) + 26 * M.sin(i * 2.4f + flyAge * 20), bezier(flyY, by, ty, q) + 26 * M.cos(i * 1.7f + flyAge * 17), 14 - i * 1.6f, 0, 0xFFFFFFFF);
            }
            m.end();
            float x = bezier(flyX, bx, tx, e), y = bezier(flyY, by, ty, e), r = M.lerp(36, 30, u) * (1 + 0.25f * M.sin(M.PI * u));
            g.glow(x, y, r * 2.6f, M.alpha(hue, 0.7f), true);
            game.gear.orb(g, x, y, r, hue, 1, 0.3f);
            m.begin(g);
            Gear.icon(m, flyKind, x, y, r * 0.58f, 0xFFFFFFFF);
            m.end();
        } else { // 落进键里：一圈光荡开
            float q = (flyAge - Knack.FLIGHT) / 0.35f, k = 1 - q, r = KR[flyKey];
            g.glow(tx, ty, r * (1.6f + q), M.alpha(M.mix(hue, 0xFFFFFFFF, 0.5f), k * k), true);
            m.begin(g);
            m.additive(true);
            m.arc(tx, ty, r * (1 + 0.9f * M.smooth(0, 1, q)), 7 * k, 0, M.TAU, false, M.alpha(0xFFFFFFFF, k));
            for (int i = 0; i < 6; i++) {
                float a = i * M.TAU / 6 + 0.5f;
                Gem.twinkle(m, tx + M.cos(a) * r * (1 + 1.1f * q), ty + M.sin(a) * r * (1 + 1.1f * q), 18 * k, 0, M.alpha(0xFFFFFFFF, k));
            }
            m.end();
        }
    }

    private static float bezier(float a, float b, float c, float u) {
        float v = 1 - u;
        return v * v * a + 2 * v * u * b + u * u * c;
    }

    void name(int kind) {
        name = Loot.NAME[kind];
        nameHue = Gear.HUE[kind];
        nameAge = 0;
    }

    /** 又上了一重：报名字，底下一行小字说这一重多了什么 */
    void tier(String s, String hint) {
        name = s;
        nameHue = 0xFF7FD8FF;
        nameAge = 0;
        sub = hint;
        subAge = 0;
    }

    private String sub = "";
    private float subAge = 9;
    /** 连过又满十道、身后追来了晶浪：各过了多久 */
    private float chainAge = 9, chaseAge = 9;

    void chained() {
        chainAge = 0;
    }

    void chase() {
        chaseAge = 0;
    }

    void place(String s) {
        name = s;
        nameHue = 0xFFFFFFFF;
        nameAge = -0.6f;
    }

    void warn(int kind) {
        warnKind = kind;
        warnAge = 0;
    }

    /** 数字转成字，同一个数不重复造 */
    private String num(int slot, int n) {
        if (cached[slot] != n) {
            cached[slot] = n;
            cache[slot] = Integer.toString(n);
        }
        return cache[slot];
    }

    static void text(Gfx g, String s, float x, float y, float size, int c, int align) {
        int ink = M.alpha(0x60100818, (c >>> 24) / 255f); // 四面都垫一点暗，白云底下也认得出
        for (int i = 0; i < (size > 60 ? 1 : 4); i++) g.text(s, x + size * (i < 2 ? 0.05f : -0.03f), y + size * (i % 2 == 0 ? 0.06f : -0.03f), size, ink, align);
        g.text(s, x, y, size, c, align);
    }

    /** 字底下垫一片四边都化开的暗：雪地、亮天上的小字也看得清 */
    private static void veil(Gfx g, Mesh m, float x, float y, float half, float tall, float a) {
        if (a < 0.02f) return;
        int c = M.alpha(0xFF100818, a), o = 0x00100818;
        float in = half * 0.30f;
        m.begin(g);
        for (int s = -1; s <= 1; s += 2) {
            m.quad(x - in, y, x + in, y, x + in, y + tall * s, x - in, y + tall * s, c, c, o, o);
            for (int d = -1; d <= 1; d += 2) m.quad(x + in * d, y, x + half * d, y, x + half * d, y + tall * s, x + in * d, y + tall * s, c, o, o, o);
        }
        m.end();
    }

    // ---------------------------------------------------------------- 绘制

    void draw(Gfx g, Mesh m, float w, float h) {
        if (game.phase == Skim.TITLE) {
            menu.title(g, m, w, h);
            return;
        }
        if (game.phase == Skim.SELECT) {
            menu.select(g, m, w, h);
            return;
        }
        if (game.phase == Skim.PLAY || game.phase == Skim.DYING) play(g, m, w, h);
        if (game.phase == Skim.WON || game.phase == Skim.OVER && game.bossMode) menu.result(g, m, w, h);
        else if (game.phase == Skim.OVER) over(g, m, w, h);
        if (game.paused) pause(g, m, w, h);
    }

    private void play(Gfx g, Mesh m, float w, float h) {
        float quiet = game.knack.rite >= 0 ? 0 : 1; // 放大招的时候界面全让开
        if (hurt < 0.5f) { // 挨打：四边一红
            int c = M.alpha(0x90E0203A, 1 - hurt / 0.5f);
            m.begin(g);
            m.rect(0, 0, w, 90, c, c & 0xFFFFFF);
            m.rect(0, h - 90, w, h, c & 0xFFFFFF, c);
            m.end();
        }
        if (quiet == 0) return;
        float l = game.safeLeft + 46;
        if (!knowsWard && game.ward.raised > 0 && !game.auto) { // 自己使出来过一回，这条提示就不再出了
            knowsWard = true;
            game.learnedWard();
        }
        int slots = Skim.HEARTS; // 上限几条就摆几个位置，空着的是还能补回来的
        m.begin(g);
        for (int i = 0; i < slots; i++) heart(m, l + i * HEART_GAP, 54, i < game.hearts, i == game.hearts && hurt < 0.6f ? hurt / 0.6f : 1, i == game.hearts - 1 && heal < 0.5f ? heal / 0.5f : 1);
        breath(m, l - 14);
        m.end();
        if (game.bossMode) timer(g, m, l);
        else {
            float sx = l + slots * HEART_GAP + 8;
            text(g, num(0, (int) shownScore), sx, 68, 40, 0xF2FFFFFF, Gfx.LEFT);
            if (game.tier > 0) text(g, Ordeal.name(game.tier), sx, 100, 22, 0xC0A8E4FF, Gfx.LEFT); // 第几重
            if (game.chain > 4) { // 一下没挨，连着过了几道
                float k = chainAge < 0.5f ? 1 + 0.35f * (1 - chainAge / 0.5f) : 1;
                text(g, num(1, game.chain), sx + 92 + (game.tier > 8 ? 44 : 0), 101, 25 * k, M.mix(0xFFFFE6A0, 0xFFFFFFFF, chainAge < 0.5f ? 1 - chainAge / 0.5f : 0), Gfx.LEFT);
                text(g, "连过", sx + 52 + (game.tier > 8 ? 44 : 0), 100, 18, 0xB0FFE6A0, Gfx.LEFT);
            }
        }
        // 暂停
        float px = game.pauseX();
        m.begin(g);
        m.rect(px - 10, 42, px - 4, 66, 0xC0FFFFFF);
        m.rect(px + 4, 42, px + 10, 66, 0xC0FFFFFF);
        m.end();
        ride(g, m, l);
        move(g, m, l);
        keys(g, m);
        flight(g, m);
        titan(g, m, w);
        if (nameAge < 1.7f && nameAge >= 0) {
            float a = M.smooth(0, 0.16f, nameAge) * M.smooth(1.7f, 1.2f, nameAge), y = 214 - 14 * M.smooth(0, 0.3f, nameAge);
            text(g, name, w / 2, y, 58, M.alpha(M.mix(nameHue, 0xFFFFFFFF, 0.55f), a), Gfx.CENTER);
            m.begin(g);
            float half = (60 + name.length() * 24) * M.smooth(0, 0.35f, nameAge);
            m.line(w / 2, y + 24, w / 2 - half, y + 24, 2.4f, 0.4f, M.alpha(nameHue, a), nameHue & 0xFFFFFF);
            m.line(w / 2, y + 24, w / 2 + half, y + 24, 2.4f, 0.4f, M.alpha(nameHue, a), nameHue & 0xFFFFFF);
            m.end();
        }
        if (subAge < 3.4f && !game.titan.live) { // 这一重多了什么，一句话
            float a = M.smooth(0.25f, 0.55f, subAge) * M.smooth(3.4f, 2.8f, subAge);
            if (sub.length() > 0) {
                veil(g, m, w / 2, 256, 60 + sub.length() * 15, 26, 0.5f * a);
                text(g, sub, w / 2, 266, 27, M.alpha(0xFFDDF4FF, a), Gfx.CENTER);
            }
        }
        if (chaseAge < 1.1f) { // 身后有东西追上来了：左边一沿发红
            float a = (0.35f + 0.25f * M.sin(chaseAge * 24)) * M.smooth(1.1f, 0.7f, chaseAge);
            m.begin(g);
            m.quad(0, 0, 130, 0, 130, h, 0, h, M.alpha(0xFFE0203A, a), 0x00E0203A, 0x00E0203A, M.alpha(0xFFE0203A, a));
            m.end();
        }
        warnings(g, m);
        menu.introCard(g, m, w, h);
        if (teach && !game.bossMode) lesson(g, m, w, h, game.lived - 0.6f);
        else if (!knowsWard && !game.bossMode && game.lived < 7.2f) lesson(g, m, w, h, 16 + game.lived - 2.6f);
    }

    /** 首领模式不计分，只记打了多久；连战再点八颗晶看打到第几位 */
    private void timer(Gfx g, Mesh m, float l) {
        int tenths = Math.round(game.fought * 10);
        if (tenths != shownTenths) {
            shownTenths = tenths;
            clockText = Menu.time(tenths);
        }
        text(g, clockText, l + Skim.HEARTS * HEART_GAP + 8, 68, 36, 0xF2FFFFFF, Gfx.LEFT);
        if (game.pick != Skim.RUSH) return;
        m.begin(g);
        for (int i = 0; i < Titan.KINDS; i++) {
            float x = l + i * 30, y = 132;
            int c = i < game.round ? Menu.ACCENT[i] : i == game.round ? M.alpha(Menu.ACCENT[i], 0.6f + 0.4f * M.sin(clock * 5)) : 0x60FFFFFF;
            m.tri(x - 8, y, x, y - 11, x + 8, y, c);
            m.tri(x - 8, y, x, y + 11, x + 8, y, M.mix(c, 0xFF201438, 0.3f));
        }
        m.end();
    }

    private int shownTenths = -1;
    private String clockText = "";

    private static final int HEART_GAP = 40;

    /** 心火底下两条：上头是气（护体死气，三格）；下头细的一线是离下一条命还差多少光屑 */
    private void breath(Mesh m, float x) {
        Ward w = game.ward;
        float flash = w.empty < 0.6f ? 0.5f + 0.5f * M.sin(w.empty * 34) : 0, up = w.left > 0 ? 1 : 0;
        for (int i = 0; i < 3; i++) {
            float a = x + i * 62, b = a + 57, u = M.clamp(w.qi * 3 - i, 0, 1);
            m.quad(a + 5, 80, b + 5, 80, b, 91, a, 91, 0xA0100A1C);
            if (flash > 0) m.quad(a + 5, 80, b + 5, 80, b, 91, a, 91, M.alpha(0xFFFF4A5A, flash));
            if (u <= 0) continue;
            float e = a + (b - a) * u;
            int c = u >= 1 ? Ward.PALE : 0xFF4A8A76;
            m.quad(a + 5, 81.5f, e + 5, 81.5f, e, 89.5f, a, 89.5f, M.mix(c, 0xFFFFFFFF, 0.35f), M.mix(c, 0xFFFFFFFF, 0.35f), M.mix(c, 0xFF0A2A20, 0.4f), M.mix(c, 0xFF0A2A20, 0.4f));
        }
        if (up > 0) m.rect(x - 2, 93, x + 190, 95, M.alpha(Ward.PALE, 0.5f + 0.5f * M.sin(w.age * 24)));
        float u = M.clamp(game.glinted / (float) Skim.GLINTS_A_HEART, 0, 1);
        m.rect(x, 100, x + 186, 103, 0x70140A20);
        m.rect(x, 100, x + 186 * u, 103, 0xFFFFD070);
        float tx = x + 196;
        m.tri(tx - 6, 100, tx + 6, 100, tx, 108, 0xC0FF7A9A);
        m.disc(tx - 3, 99, 3.6f, 0xC0FF7A9A);
        m.disc(tx + 3, 99, 3.6f, 0xC0FF7A9A);
    }

    private static final float[] HEART_POLY = {0, -19, 14, -3, 0, 19, -14, -3};

    /** 心火：满的是一枚亮晶，空的只剩个框 */
    private void heart(Mesh m, float x, float y, boolean on, float going, float coming) {
        float s = on ? 1 + 0.5f * (1 - coming) : 1;
        m.push();
        m.at(x, y, 0, s, s);
        m.shape(HEART_POLY, 1, 0x80140A20, 0x80140A20);
        if (on || going < 1) {
            float a = on ? 1 : 1 - going;
            m.tri(0, -15, -10.5f, -2.5f, 0, 15, M.alpha(0xFFFF8AA8, a));
            m.tri(0, -15, 10.5f, -2.5f, 0, 15, M.alpha(0xFFE8386A, a));
            m.tri(0, -15, -10.5f, -2.5f, 0, -1, M.alpha(0xFFFFD8E0, a));
            if (!on) {
                m.at(0, 0, going, 1 + going, 1 + going);
                m.arc(0, 0, 20, 3 * a, 0, M.TAU, false, M.alpha(0xFFFF8AA8, a));
            }
        }
        m.pop();
    }

    private void ride(Gfx g, Mesh m, float l) {
        Ride r = game.ride;
        Soar s = game.soar;
        if (r.kind < 0 && s.kind < 0) return;
        int kind = r.kind >= 0 ? r.kind : s.kind;
        float u = M.clamp(r.kind >= 0 ? 1 - r.t / r.span : 1 - s.t / s.span, 0, 1);
        int c = Gear.HUE[kind];
        m.begin(g);
        float y = game.bossMode ? 160 : 132;
        Gear.icon(m, kind, l, y, 15, 0xFFFFFFFF);
        m.rect(l + 26, y - 3, l + 206, y + 3, 0x60140A20);
        m.rect(l + 26, y - 3, l + 26 + 180 * u, y + 3, c);
        m.end();
        if (r.kind < 0 && s.t < 3.2f) { // 刚拿到手：一句话说清楚怎么飞
            float a = M.smooth(0.15f, 0.5f, s.t) * M.smooth(3.2f, 2.6f, s.t);
            veil(g, m, game.width / 2, 666, 460, 36, 0.60f * a);
            text(g, HOW[kind - Loot.CRANE], game.width / 2, 676, 30, M.alpha(M.mix(c, 0xFFFFFFFF, 0.7f), a), Gfx.CENTER);
        }
    }

    private static final String[] HOW = {"半空里上划就扇一下 · 按住平滑", "上划下划换高低 · 剑散了再聚", "拖动手指，龙头跟着走 · 吃光屑身子变长", "手指按在多高，墨就画到多高 · 松手飞出去，再按再起一笔", "按住潜下去蓄势 · 松手一跃而起"};

    /** 一个尖角，朝 deg 度（0 右、90 上） */
    private static void chevron(Mesh m, float x, float y, float deg, float s, float w, int c) {
        m.push();
        m.at(x, y, -deg * M.DEG, 1, 1);
        m.rod(-s * 0.5f, -s, s * 0.5f, 0, w, w, c);
        m.rod(s * 0.5f, 0, -s * 0.5f, s, w, w, c);
        m.pop();
    }

    private void titan(Gfx g, Mesh m, float w) {
        Titan b = game.titan;
        if (!b.live) return;
        float half = Math.min(300, w * 0.2f), y = 50, u = b.hp / (float) b.most, q = b.shown / b.most;
        m.begin(g);
        m.quad(w / 2 - half - 8, y, w / 2 - half, y - 6, w / 2 - half, y + 6, w / 2 - half, y + 6, 0x90140A20);
        m.rect(w / 2 - half, y - 6, w / 2 + half, y + 6, 0x90140A20);
        m.quad(w / 2 + half + 8, y, w / 2 + half, y + 6, w / 2 + half, y - 6, w / 2 + half, y - 6, 0x90140A20);
        m.rect(w / 2 - half, y - 3.5f, w / 2 - half + 2 * half * q, y + 3.5f, 0xFFFFE0B0);
        m.rect(w / 2 - half, y - 3.5f, w / 2 - half + 2 * half * Math.min(u, q), y + 3.5f, 0xFFFF8A4A, 0xFFE8381E);
        m.rect(w / 2 - 1, y - 6, w / 2 + 1, y + 6, 0xC0FFFFFF);
        m.end();
        veil(g, m, w / 2, y + 31, 170, 27, 0.34f);
        text(g, Titan.NAME[b.kind], w / 2, y + 40, 26, 0xE8FFFFFF, Gfx.CENTER);
    }

    /** 抬手的时候在身边给个记号：朝下是滑，朝上是跳，两个朝上的是要翻一下 */
    private void warnings(Gfx g, Mesh m) {
        if (warnAge > 0.85f) return;
        float a = M.smooth(0, 0.06f, warnAge) * M.smooth(0.85f, 0.65f, warnAge), z = game.zoom, x = game.ox + 112 * z, y = game.oy + (game.view.sy(game.hero.y + 74, 0) - game.oy) * z, d = warnKind == 0 ? -1 : 1, hop = -d * 8 * Math.abs(M.sin(warnAge * 9));
        int n = warnKind == 2 ? 2 : 1, hot = warnKind == 0 ? 0xFFFF5A8C : 0xFFFF9A3C;
        m.begin(g);
        for (int pass = 0; pass < 2; pass++) for (int k = 0; k < n; k++) chevron(m, x, y + hop - d * (k - (n - 1) / 2f) * 25, 90 * d, 21, pass == 0 ? 16 : 8, M.alpha(pass == 0 ? 0xC0180820 : k == 0 ? 0xFFFFFFFF : hot, a));
        m.end();
    }

    /** 0 上划；1 上划不抬手；2 下划；3 点普攻键；4 上划紧接下划 */
    private static final String[][] LESSON = {{"往上划 跳", "半空再划一次 翻得更高"}, {"划上去别抬手 滑翔", ""}, {"往下划 滑铲", "半空往下划 坠地"}, {"点右下角 出手", "远是暗器，贴身换袖刃；按住连打"}, {"上划紧接下划 护体死气", "挡一次伤，耗左上角的气"}};

    private void lesson(Gfx g, Mesh m, float w, float h, float t) {
        int k = (int) (t / 4f);
        if (t < 0 || k >= LESSON.length || !teach && k != 4) return;
        float u = t % 4f, a = M.smooth(0, 0.3f, u) * M.smooth(4f, 3.6f, u), x = w / 2 - 210, y = 606;
        veil(g, m, w / 2 + 40, 618, 560, 74, 0.52f * a);
        finger(m.begin(g), x, y, k, u, a);
        m.end();
        text(g, LESSON[k][0], w / 2 - 110, LESSON[k][1].isEmpty() ? 620 : 604, 42, M.alpha(0xFFFFFFFF, a), Gfx.LEFT);
        text(g, LESSON[k][1], w / 2 - 110, 648, 27, M.alpha(0xD8FFFFFF, a), Gfx.LEFT);
    }

    /** 一枚指尖，照着手势比划 */
    private static void finger(Mesh m, float x, float y, int kind, float t, float a) {
        float u = t % 1.3f / 1.3f, go = M.smooth(0.18f, 0.55f, u), show = a * M.smooth(0, 0.12f, u) * M.smooth(1, 0.8f, u);
        if (kind == 4) { // 一上一下，连成一笔
            float up = M.smooth(0.14f, 0.36f, u), back = M.smooth(0.40f, 0.62f, u), at = 34 - 74 * up + 74 * back;
            m.line(x - 9, y + 34, x - 9, y + 34 - 74 * up, 2, 18, 0x00FFFFFF, M.alpha(0xA0FFFFFF, show));
            if (back > 0) m.line(x + 9, y - 40, x + 9, y - 40 + 74 * back, 2, 18, 0x009CF4CE, M.alpha(0xD09CF4CE, show));
            float px = x - 9 + 18 * M.smooth(0.34f, 0.44f, u);
            m.disc(px, y + at, 22, M.alpha(0x90180C28, show));
            m.disc(px, y + at, 17, M.alpha(0xFFFFFFFF, show));
            return;
        }
        if (kind == 3) { // 点一下
            float press = M.smooth(0.15f, 0.25f, u) * M.smooth(0.45f, 0.35f, u), ring = M.clamp((u - 0.25f) / 0.4f, 0, 1);
            m.disc(x, y, 27 - 5 * press, M.alpha(0x90180C28, show));
            m.disc(x, y, 22 - 5 * press, M.alpha(0xFFFFFFFF, show));
            if (ring > 0) m.arc(x, y, 22 + 30 * ring, 5 * (1 - ring) + 0.5f, 0, M.TAU, false, M.alpha(0xFFFFFFFF, show * (1 - ring)));
            return;
        }
        float dir = kind == 2 ? 1 : -1, from = -44 * dir, at = M.lerp(from, 44 * dir, go);
        m.line(x, y + from, x, y + at, 2, 30, 0x00FFFFFF, M.alpha(0xA0FFFFFF, show));
        m.disc(x, y + at, 24, M.alpha(0x90180C28, show));
        m.disc(x, y + at, 19, M.alpha(0xFFFFFFFF, show));
        if (kind == 1) { // 停住不抬：绕一圈
            float held = M.clamp((u - 0.55f) / 0.4f, 0, 1);
            if (held > 0) m.arc(x, y + at, 36, 5, -M.PI / 2, -M.PI / 2 + 0.05f + M.TAU * held, false, M.alpha(0xFFFFFFFF, show));
        }
    }

    // ---------------------------------------------------------------- 标题、结算、暂停

    private void over(Gfx g, Mesh m, float w, float h) {
        float a = M.smooth(0, 0.35f, game.phaseAge);
        g.rect(0, 0, w, h, M.alpha(0x9C0C0618, a));
        float y = 330;
        text(g, num(2, game.score()), w / 2, y, 170, M.alpha(0xFFFFFFFF, a), Gfx.CENTER);
        m.begin(g);
        m.line(w / 2, y + 34, w / 2 - 260 * a, y + 34, 3, 0.5f, M.alpha(0xFFFFFFFF, a), 0x00FFFFFF);
        m.line(w / 2, y + 34, w / 2 + 260 * a, y + 34, 3, 0.5f, M.alpha(0xFFFFFFFF, a), 0x00FFFFFF);
        m.end();
        if (game.record) text(g, "新纪录", w / 2, y - 168, 40, M.alpha(0xFFFFD884, a), Gfx.CENTER);
        else text(g, "最好 " + game.best, w / 2, y - 168, 28, M.alpha(0xB0FFFFFF, a), Gfx.CENTER);
        text(g, game.metres() + " 米　　击破 " + game.felled + "　　头目 " + game.slain, w / 2, y + 86, 30, M.alpha(0xDCFFFFFF, a), Gfx.CENTER);
        float pulse = 0.80f + 0.20f * M.sin(clock * 2.6f);
        if (game.phaseAge > 0.55f) {
            text(g, "再跑一回", w / 2, y + 190, 36, M.alpha(0xFFFFFFFF, a * pulse), Gfx.CENTER);
            menu.homeButton(g, m, a);
        }
    }

    int buttonAt(float x, float y) {
        return menu.buttonAt(x, y);
    }

    void pause(Gfx g, Mesh m, float w, float h) {
        g.rect(0, 0, w, h, 0xA00C0618);
        text(g, "停一停", w / 2, 320, 84, 0xFFFFFFFF, Gfx.CENTER);
        text(g, game.bossMode || game.phase == Skim.DUEL ? "点一下接着打　　返回键回去选对手" : "点一下接着跑　　返回键回到标题", w / 2, 384, 27, 0xC0FFFFFF, Gfx.CENTER);
        text(g, game.tune.muted() ? "声音 关" : "声音 开", w / 2, 520, 34, 0xFFFFFFFF, Gfx.CENTER);
        m.begin(g);
        m.line(w / 2 - 80, 538, w / 2 + 80, 538, 2, 0x90FFFFFF);
        m.end();
    }

    boolean muteHit(float x, float y) {
        return Math.abs(x - game.width / 2) < 130 && Math.abs(y - 508) < 46;
    }
}
