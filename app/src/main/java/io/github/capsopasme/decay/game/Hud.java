package io.github.capsopasme.decay.game;

/** 界面：字越少越好。左上三枚心火和分数；右下和 Decay 一个摆法——大的普攻键，捡到的技能绕着它排，最高处是蚀日；头目来了顶上一线血 */
final class Hud {
    private final Skim game;

    /** 键位：普攻、四个技能格、大招。横坐标从右边往里数 */
    static final int NONE = -1, ATTACK = 0, ULT = 5;
    static final int PAUSE_NONE = -1, PAUSE_RESUME = 0, PAUSE_RESTART = 1, PAUSE_SETTINGS = 2, PAUSE_LEAVE = 3;
    static final int EXIT_NONE = -1, EXIT_CANCEL = 0, EXIT_CONFIRM = 1;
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

    void setHints(boolean on) {
        if (!on) teach = false;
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
        boolean useToss = game.darts.armed() && !arms.near && open <= 0 && !riding;
        int atkIcon = arms.near || open > 0 ? Arts.EDGE : Arts.KUNAI;
        float atkWait = riding ? 1 : 0, ultWait = 1 - k.energy;
        float atkPop = useToss ? 0 : arts.buttonTick(atkIcon, atkWait);
        float ultPop = arts.buttonTick(Arts.SUN, ultWait);
        if (open > 0) g.glow(keyX(ATTACK), KY[ATTACK], KR[ATTACK] * (1.7f + 0.12f * M.sin(clock * 16)), M.alpha(0xC0E8D8FF, open), true);
        if (useToss) arts.dishGlow(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], Gear.HUE[game.darts.kind], 1 - M.smooth(0, 0.4f, game.darts.fresh), arms.held);
        else {
            arts.buttonGlow(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], atkWait, atkPop, game.time, arms.held && !riding);
            arts.buttonPopGlow(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], atkPop, arms.held && !riding);
        }
        arts.buttonGlow(g, keyX(ULT), KY[ULT], KR[ULT], ultWait, ultPop, game.time, false);
        arts.buttonPopGlow(g, keyX(ULT), KY[ULT], KR[ULT], ultPop, false);
        for (int i = 0; i < Knack.SLOTS; i++) {
            int kind = k.slot[i];
            if (kind < 0 || k.gotAge[i] < 0) continue;
            int key = SLOT_KEY[i];
            arts.dishGlow(g, keyX(key), KY[key], KR[key], Gear.HUE[kind], Math.max(1 - M.smooth(0, 0.35f, k.gotAge[i]), 0), k.usedAge[i] < 0.12f);
        }
        if (useToss) arts.dishPlate(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], 1 - M.smooth(0, 0.4f, game.darts.fresh), arms.held);
        else arts.buttonPlate(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], atkIcon, atkWait, atkPop, arms.held && !riding);
        arts.buttonPlate(g, keyX(ULT), KY[ULT], KR[ULT], Arts.SUN, ultWait, ultPop, false);
        for (int i = 0; i < Knack.SLOTS; i++) {
            if (k.slot[i] < 0 || k.gotAge[i] < 0) continue;
            int key = SLOT_KEY[i];
            arts.dishPlate(g, keyX(key), KY[key], KR[key], Math.max(1 - M.smooth(0, 0.35f, k.gotAge[i]), 0), k.usedAge[i] < 0.12f);
        }
        if (!useToss) arts.buttonShade(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], atkWait, atkPop, arms.held && !riding);
        arts.buttonShade(g, keyX(ULT), KY[ULT], KR[ULT], ultWait, ultPop, false);
        if (!useToss) arts.buttonSweep(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], atkWait, atkPop, arms.held && !riding);
        else arts.dishPop(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], 1 - M.smooth(0, 0.4f, game.darts.fresh), arms.held);
        arts.buttonSweep(g, keyX(ULT), KY[ULT], KR[ULT], ultWait, ultPop, false);
        if (!useToss) arts.buttonPopLoop(g, keyX(ATTACK), KY[ATTACK], KR[ATTACK], atkPop, arms.held && !riding);
        arts.buttonPopLoop(g, keyX(ULT), KY[ULT], KR[ULT], ultPop, false);
        arts.charge(g, keyX(ULT), KY[ULT], KR[ULT], k.energy);
        for (int i = 0; i < Knack.SLOTS; i++) {
            if (k.slot[i] < 0 || k.gotAge[i] < 0) continue;
            int key = SLOT_KEY[i];
            arts.dishPop(g, keyX(key), KY[key], KR[key], Math.max(1 - M.smooth(0, 0.35f, k.gotAge[i]), 0), k.usedAge[i] < 0.12f);
        }
        // 合批所有按钮上层矢量图标、弹数弧、圆点
        m.begin(g);
        if (open > 0) {
            m.arc(keyX(ATTACK), KY[ATTACK], KR[ATTACK] + 12, 4.5f, -M.PI / 2, -M.PI / 2 + M.TAU * M.clamp(arms.window / 1.0f, 0, 1), false, M.alpha(0xFFFFF4FF, open));
        }
        if (useToss) {
            Darts d = game.darts;
            int hue = Gear.HUE[d.kind];
            float x = keyX(ATTACK), y = KY[ATTACK], r = KR[ATTACK];
            Gear.icon(m, d.kind, x + 2, y - r * 0.08f + 3, r * 0.52f, 0x90100820);
            Gear.icon(m, d.kind, x, y - r * 0.08f, r * 0.52f, M.mix(hue, 0xFFFFFFFF, 0.6f));
            float left = M.clamp(d.ammo / (float) Darts.LOAD, 0, 1);
            for (int i = 0; i < Darts.LOAD; i++) {
                float a = -M.PI / 2 + i * M.TAU / Darts.LOAD, b = a + M.TAU / Darts.LOAD - 0.14f;
                m.arc(x, y, r + 9, 5, a, b, false, i < left * Darts.LOAD - 0.01f ? M.mix(hue, 0xFFFFFFFF, 0.35f) : 0x50201838);
            }
        }
        for (int i = 0; i < Knack.SLOTS; i++) {
            int kind = k.slot[i];
            if (kind < 0 || k.gotAge[i] < 0) continue;
            int key = SLOT_KEY[i], hue = Gear.HUE[kind];
            float x = keyX(key), y = KY[key], r = KR[key];
            Gear.icon(m, kind, x, y, r * 0.52f, M.mix(hue, 0xFFFFFFFF, 0.6f));
            for (int n = 0; n < k.count[i]; n++) m.disc(x + (n - (k.count[i] - 1) / 2f) * 15, y + r * 0.80f, 4.5f, 0xFFFFFFFF);
        }
        m.end();
        if (open > 0) text(g, "返照", keyX(ATTACK), KY[ATTACK] - KR[ATTACK] - 24, 30, M.alpha(0xFFFFFFFF, open), Gfx.CENTER);
        if (useToss) text(g, COUNTS[Math.min(game.darts.ammo, Darts.FULL)], keyX(ATTACK), KY[ATTACK] + KR[ATTACK] * 0.78f, 30, 0xFFFFFFFF, Gfx.CENTER);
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
            if (game.settingsOpen) settings(g, m, w, h);
            else if (game.exitConfirm) exitDialog(g, m, w, h);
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
        if (game.settingsOpen) settings(g, m, w, h);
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
        if (game.hintsOn) {
            if (teach && !game.bossMode) lesson(g, m, w, h, game.lived - 0.6f);
            else if (!knowsWard && !game.bossMode && game.lived < 7.2f) lesson(g, m, w, h, 16 + game.lived - 2.6f);
        }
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

    /** 切角分段选项胶囊：选中高亮填充，未选暗底细边 */
    static void pill(Mesh m, float cx, float cy, float hw, float hh, int accent, boolean active, float a) {
        float c = Math.min(8, hh * 0.45f);
        int fill = active ? M.alpha(accent, 0.30f * a) : M.alpha(0xFF0E0818, 0.68f * a);
        int edge = active ? M.alpha(accent, 0.96f * a) : M.alpha(0xFF9A8EB4, 0.36f * a);
        m.quad(cx - hw + c, cy - hh, cx + hw - c, cy - hh, cx + hw, cy - hh + c, cx - hw, cy - hh + c, fill, fill, fill, fill);
        m.quad(cx - hw, cy - hh + c, cx + hw, cy - hh + c, cx + hw, cy + hh - c, cx - hw, cy + hh - c, fill, fill, fill, fill);
        m.quad(cx - hw, cy + hh - c, cx + hw, cy + hh - c, cx + hw - c, cy + hh, cx - hw + c, cy + hh, fill, fill, fill, fill);
        float w = active ? 2.4f : 1.2f;
        m.line(cx - hw + c, cy - hh, cx + hw - c, cy - hh, w, edge);
        m.line(cx + hw - c, cy - hh, cx + hw, cy - hh + c, w, edge);
        m.line(cx + hw, cy - hh + c, cx + hw, cy + hh - c, w, edge);
        m.line(cx + hw, cy + hh - c, cx + hw - c, cy + hh, w, edge);
        m.line(cx + hw - c, cy + hh, cx - hw + c, cy + hh, w, edge);
        m.line(cx - hw + c, cy + hh, cx - hw, cy + hh - c, w, edge);
        m.line(cx - hw, cy + hh - c, cx - hw, cy - hh + c, w, edge);
        m.line(cx - hw, cy - hh + c, cx - hw + c, cy - hh, w, edge);
    }

    private int lastFpsInt = -1;
    private String fpsLabel = "FPS --";

    void drawFpsBadge(Gfx g, Mesh m) {
        int f = Math.round(game.measuredFps);
        if (f != lastFpsInt) {
            lastFpsInt = f;
            fpsLabel = f > 0 ? "FPS " + f : "FPS --";
        }
        text(g, fpsLabel, game.safeLeft + 24, 704, 20, 0xD0B8F0D8, Gfx.LEFT);
    }

    // ---------------------------------------------------------------- 暂停、设置、退出确认

    private static void chamferRect(Mesh m, float cx, float cy, float hw, float hh, float c, int topCol, int botCol) {
        int midTop = M.mix(topCol, botCol, c / Math.max(1f, hh * 2f));
        int midBot = M.mix(topCol, botCol, 1f - c / Math.max(1f, hh * 2f));
        m.quad(cx - hw + c, cy - hh, cx + hw - c, cy - hh, cx + hw, cy - hh + c, cx - hw, cy - hh + c, topCol, topCol, midTop, midTop);
        m.quad(cx - hw, cy - hh + c, cx + hw, cy - hh + c, cx + hw, cy + hh - c, cx - hw, cy + hh - c, midTop, midTop, midBot, midBot);
        m.quad(cx - hw, cy + hh - c, cx + hw, cy + hh - c, cx + hw - c, cy + hh, cx - hw + c, cy + hh, midBot, midBot, botCol, botCol);
    }

    private static void chamferStroke(Mesh m, float cx, float cy, float hw, float hh, float c, float w, int edge) {
        m.line(cx - hw + c, cy - hh, cx + hw - c, cy - hh, w, edge);
        m.line(cx + hw - c, cy - hh, cx + hw, cy - hh + c, w, edge);
        m.line(cx + hw, cy - hh + c, cx + hw, cy + hh - c, w, edge);
        m.line(cx + hw, cy + hh - c, cx + hw - c, cy + hh, w, edge);
        m.line(cx + hw - c, cy + hh, cx - hw + c, cy + hh, w, edge);
        m.line(cx - hw + c, cy + hh, cx - hw, cy + hh - c, w, edge);
        m.line(cx - hw, cy + hh - c, cx - hw, cy - hh + c, w, edge);
        m.line(cx - hw, cy - hh + c, cx - hw + c, cy - hh, w, edge);
    }

    private static void miniDiamond(Mesh m, float x, float y, float r, int c) {
        m.tri(x - r * 0.72f, y, x, y - r, x + r * 0.72f, y, c);
        m.tri(x - r * 0.72f, y, x, y + r, x + r * 0.72f, y, M.mix(c, 0xFF140C24, 0.35f));
    }

    /** 东方黑曜玻璃双线切角边框（零透字底色 + 顶部高光 + 四角菱纹） */
    private static void modalFrame(Mesh m, float cx, float cy, float hw, float hh, int outerEdge, int innerEdge, float a) {
        float c = Math.min(22f, hh * 0.5f);
        chamferRect(m, cx, cy, hw, hh, c, M.alpha(0xFF140E24, 0.96f * a), M.alpha(0xFF0A0614, 0.98f * a));
        float sheenH = Math.min(54f, hh * 0.35f);
        m.quad(cx - hw + c, cy - hh + 2f, cx + hw - c, cy - hh + 2f, cx + hw - 2f, cy - hh + sheenH, cx - hw + 2f, cy - hh + sheenH,
                M.alpha(0xFFFFFFFF, 0.08f * a), M.alpha(0xFFFFFFFF, 0.08f * a), 0x00FFFFFF, 0x00FFFFFF);
        chamferStroke(m, cx, cy, hw, hh, c, 2.3f, M.alpha(outerEdge, 0.74f * a));
        chamferStroke(m, cx, cy, hw - 8f, hh - 8f, Math.max(8f, c - 5f), 1.15f, M.alpha(innerEdge, 0.40f * a));
        float sx = hw - 8f, sy = hh - 8f, off = c - 2f;
        for (int dx = -1; dx <= 1; dx += 2) {
            for (int dy = -1; dy <= 1; dy += 2) {
                float px = cx + dx * (sx - off * 0.5f), py = cy + dy * (sy - off * 0.5f);
                miniDiamond(m, px, py, 4.6f, M.alpha(innerEdge, 0.90f * a));
                m.line(cx + dx * (hw - c - 4f), cy + dy * (hh - 1.5f), cx + dx * (hw - c - 28f), cy + dy * (hh - 1.5f), 2.4f, M.alpha(innerEdge, 0.65f * a));
                m.line(cx + dx * (hw - 1.5f), cy + dy * (hh - c - 4f), cx + dx * (hw - 1.5f), cy + dy * (hh - c - 28f), 2.4f, M.alpha(innerEdge, 0.65f * a));
            }
        }
    }

    private static void recessedCard(Mesh m, float xL, float yT, float xR, float yB, int topTint, int botTint, int borderCol, int accentCol) {
        float cx = (xL + xR) * 0.5f, cy = (yT + yB) * 0.5f, hw = (xR - xL) * 0.5f, hh = (yB - yT) * 0.5f;
        chamferRect(m, cx, cy, hw, hh, 12f, topTint, botTint);
        chamferStroke(m, cx, cy, hw, hh, 12f, 1.2f, borderCol);
        m.line(xL + 22f, yT + 1f, xR - 22f, yT + 1f, 2.0f, M.alpha(accentCol, 0.72f));
        miniDiamond(m, cx, yT + 1f, 4.2f, M.alpha(accentCol, 0.92f));
    }

    private static void drawSettingIcon(Mesh m, int row, float ix, float iy, int accent, boolean muted) {
        int col = M.alpha(accent, 0.90f), dim = M.alpha(accent, 0.42f);
        switch (row) {
            case 0: // 声音：喇叭 + 声波弧（静音时画斜线）
                m.quad(ix - 8.5f, iy - 3.6f, ix - 4.2f, iy - 3.6f, ix - 4.2f, iy + 3.6f, ix - 8.5f, iy + 3.6f, col, col, col, col);
                m.quad(ix - 4.4f, iy - 3.6f, ix + 1.4f, iy - 8.2f, ix + 1.4f, iy + 8.2f, ix - 4.4f, iy + 3.6f, col, col, dim, dim);
                if (muted) {
                    m.line(ix + 4.5f, iy - 4.5f, ix + 10.5f, iy + 4.5f, 2.0f, 0xFFFF8A98);
                    m.line(ix + 10.5f, iy - 4.5f, ix + 4.5f, iy + 4.5f, 2.0f, 0xFFFF8A98);
                } else {
                    m.arc(ix + 1.5f, iy, 5.4f, 1.8f, -0.85f, 0.85f, false, col);
                    m.arc(ix + 1.5f, iy, 9.2f, 1.6f, -0.95f, 0.95f, false, dim);
                }
                break;
            case 1: // 震动：中心菱形 + 两侧脉冲弧
                miniDiamond(m, ix, iy, 6.2f, col);
                m.arc(ix, iy, 9.0f, 1.7f, -0.68f, 0.68f, false, dim);
                m.arc(ix, iy, 9.0f, 1.7f, M.PI - 0.68f, M.PI + 0.68f, false, dim);
                break;
            case 2: // 帧率：表盘弧 + 指针
                m.arc(ix, iy + 2.5f, 9.4f, 2.0f, M.PI + 0.28f, M.TAU - 0.28f, false, dim);
                m.arc(ix, iy + 2.5f, 9.4f, 2.2f, M.PI + 0.28f, M.PI + 2.15f, false, col);
                m.line(ix, iy + 2.5f, ix + 6.4f, iy - 4.2f, 2.0f, 0xFFFFFFFF);
                m.disc(ix, iy + 2.5f, 2.4f, col);
                break;
            case 3: // 跑酷提示：四角灯星
                m.tri(ix, iy - 9.5f, ix + 2.5f, iy - 2.5f, ix - 2.5f, iy - 2.5f, col);
                m.tri(ix, iy + 9.5f, ix - 2.5f, iy + 2.5f, ix + 2.5f, iy + 2.5f, col);
                m.tri(ix + 9.5f, iy, ix + 2.5f, iy + 2.5f, ix + 2.5f, iy - 2.5f, col);
                m.tri(ix - 9.5f, iy, ix - 2.5f, iy - 2.5f, ix - 2.5f, iy + 2.5f, col);
                m.disc(ix, iy, 2.4f, 0xFFFFFFFF);
                break;
            default: // 帧率显示：方框 + 心跳折线
                m.line(ix - 9f, iy - 6.5f, ix - 4f, iy - 6.5f, 1.8f, dim);
                m.line(ix - 9f, iy - 6.5f, ix - 9f, iy - 2.5f, 1.8f, dim);
                m.line(ix + 9f, iy - 6.5f, ix + 4f, iy - 6.5f, 1.8f, dim);
                m.line(ix + 9f, iy - 6.5f, ix + 9f, iy - 2.5f, 1.8f, dim);
                m.line(ix - 9f, iy + 6.5f, ix - 4f, iy + 6.5f, 1.8f, dim);
                m.line(ix - 9f, iy + 6.5f, ix - 9f, iy + 2.5f, 1.8f, dim);
                m.line(ix + 9f, iy + 6.5f, ix + 4f, iy + 6.5f, 1.8f, dim);
                m.line(ix + 9f, iy + 6.5f, ix + 9f, iy + 2.5f, 1.8f, dim);
                m.line(ix - 8f, iy + 0.5f, ix - 4f, iy + 0.5f, 1.8f, col);
                m.line(ix - 4f, iy + 0.5f, ix - 1.5f, iy - 5f, 2.0f, 0xFFFFFFFF);
                m.line(ix - 1.5f, iy - 5f, ix + 1.5f, iy + 4.8f, 2.0f, col);
                m.line(ix + 1.5f, iy + 4.8f, ix + 4.2f, iy + 0.5f, 1.8f, col);
                m.line(ix + 4.2f, iy + 0.5f, ix + 8f, iy + 0.5f, 1.8f, col);
                break;
        }
    }

    private static void segTrack(Mesh m, float tL, float tR, float cy, float tHh, int n, int cur, int[] accents) {
        float tCx = (tL + tR) * 0.5f, tHw = (tR - tL) * 0.5f;
        chamferRect(m, tCx, cy, tHw, tHh, 8f, 0xE6040208, 0xEC080510);
        chamferStroke(m, tCx, cy, tHw, tHh, 8f, 1.15f, 0x36C8B8EC);
        float gap = 4f, sw = (tR - tL - 6f - (n - 1) * gap) / n, shw = sw * 0.5f, shh = tHh - 3.5f;
        for (int c = 0; c < n; c++) {
            float scx = tL + 3f + shw + c * (sw + gap);
            if (c == cur) {
                int ac = accents[c];
                chamferRect(m, scx, cy, shw, shh, 6.5f, M.alpha(ac, 0.44f), M.alpha(ac, 0.20f));
                m.line(scx - shw + 7f, cy - shh + 1.5f, scx + shw - 7f, cy - shh + 1.5f, 1.5f, M.alpha(M.mix(ac, -1, 0.55f), 0.85f));
                chamferStroke(m, scx, cy, shw, shh, 6.5f, 2.0f, M.alpha(ac, 0.96f));
                miniDiamond(m, scx, cy + shh - 0.5f, 3.3f, M.alpha(ac, 0.95f));
            } else if (c > 0 && c - 1 != cur) {
                float sx = scx - shw - gap * 0.5f;
                m.line(sx, cy - 8f, sx, cy + 8f, 1.0f, 0x22D8CCF0);
            }
        }
    }

    private String pauseSubtitle() {
        if (game.phase == Skim.DUEL && game.duel != null) {
            boolean kid = game.duel instanceof Duel;
            return (kid ? "芥子 · " : "血魔老祖 · ") + Menu.DIFF_NAME[game.duel.diff];
        }
        if (game.bossMode) return game.pick == Skim.RUSH ? "首领十连战" : "首领挑战 · " + Titan.NAME[game.foe()];
        return "跑 酷";
    }

    private static final int[] PAUSE_COLORS = {0xFF9AE8D8, 0xFFFFD884, 0xFFE8DCFF, 0xFFFF8A9A};

    void pause(Gfx g, Mesh m, float w, float h) {
        float cx = w / 2f;
        g.rect(0, 0, w, h, 0xE005030C);
        g.glow(cx, 198, 260, 0x26C8B0FF, true);
        m.begin(g);
        modalFrame(m, cx, 360, 264, 236, 0xFFDCD0F8, 0xFFFFD884, 1f);
        Menu.rule(m, cx, 246, 186, 0xFFFFD884, 0.9f);
        for (int i = 0; i < 4; i++) {
            float by = 294 + i * 74;
            int ac = PAUSE_COLORS[i];
            chamferRect(m, cx, by, 192, 28, 12, M.alpha(ac, i == 0 ? 0.24f : 0.10f), M.alpha(0xFF0A0614, 0.88f));
            chamferStroke(m, cx, by, 192, 28, 12, i == 0 ? 2.2f : 1.5f, M.alpha(ac, i == 0 ? 0.95f : 0.65f));
            if (i == 0) {
                miniDiamond(m, cx - 192, by, 5.2f, ac);
                miniDiamond(m, cx + 192, by, 5.2f, ac);
            }
        }
        m.end();
        text(g, "暂 停", cx, 192, 50, 0xFFFFFFFF, Gfx.CENTER);
        text(g, pauseSubtitle(), cx, 228, 19, 0xD0DDD2F0, Gfx.CENTER);
        String leave = game.bossMode || game.phase == Skim.DUEL ? "返回择敌" : "返回标题";
        String[] labels = {"继 续", "重 来", "设 置", leave};
        for (int i = 0; i < 4; i++) {
            text(g, labels[i], cx, 304 + i * 74, 28, 0xFFFFFFFF, Gfx.CENTER);
        }
    }

    int pauseHit(float x, float y) {
        float cx = game.width / 2f;
        if (Math.abs(x - cx) > 200) return PAUSE_NONE;
        for (int i = 0; i < 4; i++) {
            if (Math.abs(y - (294 + i * 74)) <= 32) return i;
        }
        return PAUSE_NONE;
    }

    private static final float SET_ROW_Y0 = 232, SET_ROW_STEP = 60;
    private static final float SET_HW = 520, SET_HH = 294;
    private static final String[] SET_LABELS = {"声 音", "震 动", "帧 率", "跑酷提示", "帧率显示"};
    private static final String[][] SET_OPTS = {
            {"关", "轻", "开"},
            {"开", "关"},
            {"60Hz", "90Hz", "120Hz"},
            {"开", "关"},
            {"关", "开"},
    };
    private static final int[][] SET_ACCENTS = {
            {0xFFFF8A98, 0xFFFFD884, 0xFF9AE8D8},
            {0xFF9AE8D8, 0xFFB8ACC8},
            {0xFF9AE8D8, 0xFFFFD884, 0xFF9CB8FF},
            {0xFF9AE8D8, 0xFFB8ACC8},
            {0xFFB8ACC8, 0xFF9AE8D8},
    };
    private static final String[] DIFF_TAG = {"魂火 × 7 · 招缓易破", "魂火 × 5 · 原版手感", "魂火 × 4 · 疾影极境"};

    private int activeOpt(int row) {
        switch (row) {
            case 0: return game.volLevel;
            case 1: return game.hapticOn ? 0 : 1;
            case 2: return game.fpsTarget == 60 ? 0 : game.fpsTarget == 120 ? 2 : 1;
            case 3: return game.hintsOn ? 0 : 1;
            default: return game.showFps ? 1 : 0;
        }
    }

    void settings(Gfx g, Mesh m, float w, float h) {
        float cx = w / 2f;
        float lL = cx - 480f, lR = cx + 28f, tL = lL + 194f, tR = lR - 22f;
        float rL = cx + 48f, rR = cx + 480f, rCx = (rL + rR) * 0.5f;
        float bL = rL + 20f, bR = rR - 20f, dL = bL + 16f, dR = bR - 16f;
        float closeX = cx + 472f, closeY = 106f, footY = 594f;
        float kidY0 = 208f, kidY1 = 352f, goreY0 = 366f, goreY1 = 510f;

        // 1. 深墨遮罩 + 环境柔光（完全隔绝标题与背景透字）
        g.rect(0, 0, w, h, 0xE605030C);
        g.glow(cx - 320f, 180f, 420f, 0x2A7848E8, true);
        g.glow(cx + 340f, 520f, 400f, 0x24E89A58, true);
        g.glow(cx, 112f, 220f, 0x24D8C0FF, true);
        g.glow(bL + 46f, kidY0 + 44f, 68f, 0x4878C0FF, true);
        g.glow(bL + 46f, goreY0 + 44f, 68f, 0x48FF4058, true);
        g.glow(cx, footY, 175f, 0x289AE8D8, true);

        // 2. 全面板几何/双线描边/图标/分段轨道/Boss徽章单批提交
        m.begin(g);
        modalFrame(m, cx, 360f, SET_HW, SET_HH, 0xFFC8B4F0, 0xFFF4D89A, 1f);
        Menu.rule(m, cx, 138f, 390f, 0xFFFFD884, 0.90f);

        // 右上角切角关闭键 + 矢量叉
        chamferRect(m, closeX, closeY, 22f, 20f, 7f, 0xD822101A, 0xE6140810);
        chamferStroke(m, closeX, closeY, 22f, 20f, 7f, 1.4f, 0xB8FF8A9A);
        m.line(closeX - 6.5f, closeY - 6.5f, closeX + 6.5f, closeY + 6.5f, 2.2f, 0xFFFFD2D8);
        m.line(closeX + 6.5f, closeY - 6.5f, closeX - 6.5f, closeY + 6.5f, 2.2f, 0xFFFFD2D8);

        // 左卡：视听与性能
        recessedCard(m, lL, 158f, lR, 542f, 0xCC0C0918, 0xDA06040D, 0x36C8B8F0, 0xFF9AE8D8);
        m.line(lL + 24f, 196f, lR - 24f, 196f, 1.0f, 0x2C9AE8D8);
        for (int r = 0; r < SET_OPTS.length; r++) {
            float ry = SET_ROW_Y0 + r * SET_ROW_STEP;
            if (r > 0) m.line(lL + 24f, ry - SET_ROW_STEP * 0.5f, lR - 24f, ry - SET_ROW_STEP * 0.5f, 1.0f, 0x1CE8DCFF);
            int cur = activeOpt(r);
            int iconCol = SET_ACCENTS[r][cur];
            drawSettingIcon(m, r, lL + 38f, ry, iconCol, r == 0 && cur == 0);
            segTrack(m, tL, tR, ry, 21f, SET_OPTS[r].length, cur, SET_ACCENTS[r]);
        }

        // 右卡：终极试炼（两张 Boss 难度独立子卡）
        recessedCard(m, rL, 158f, rR, 542f, 0xCC120916, 0xDA07040C, 0x38F4C890, 0xFFFFB07A);
        m.line(rL + 24f, 196f, rR - 24f, 196f, 1.0f, 0x2CFFB07A);

        int kidCol = Menu.DIFF_COLOR[game.kidDiff];
        recessedCard(m, bL, kidY0, bR, kidY1, 0xDE13162B, 0xE6080914, M.alpha(kidCol, 0.36f), kidCol);
        m.line(bL + 2f, kidY0 + 18f, bL + 2f, kidY1 - 18f, 3.0f, M.alpha(kidCol, 0.72f));
        // 芥子星珠徽章
        float kx = bL + 46f, ky = kidY0 + 44f;
        m.disc(kx, ky, 22f, 0xFF1D2A54);
        m.arc(kx, ky, 22f, 2.0f, 0f, M.TAU, false, 0xC08CC8FF);
        m.arc(kx, ky, 16f, 3.4f, 3.4f, 4.7f, true, 0xE0E6F6FF);
        m.disc(kx - 6f, ky - 10f, 3.0f, 0xFFFFFFFF);
        m.disc(kx + 8f, ky + 7f, 2.2f, 0xFF7AE8D4);
        miniDiamond(m, kx + 14f, ky - 14f, 5.2f, 0xFFEAF6FF);
        segTrack(m, dL, dR, kidY0 + 110f, 21f, 3, game.kidDiff, Menu.DIFF_COLOR);

        int goreCol = Menu.DIFF_COLOR[game.goreDiff];
        recessedCard(m, bL, goreY0, bR, goreY1, 0xDE220E18, 0xE60B0509, M.alpha(goreCol, 0.36f), goreCol);
        m.line(bL + 2f, goreY0 + 18f, bL + 2f, goreY1 - 18f, 3.0f, M.alpha(goreCol, 0.72f));
        // 血魔绯月刃徽章
        float gx = bL + 46f, gy = goreY0 + 44f;
        m.disc(gx, gy, 22f, 0xFF280B14);
        m.arc(gx, gy, 19.5f, 4.2f, -0.55f, 2.65f, true, 0xFFFF4A60);
        m.arc(gx, gy, 17f, 1.8f, -0.25f, 2.35f, true, 0xFFFFD8DC);
        m.disc(gx - 2f, gy - 2f, 9.5f, 0xFF14050A);
        m.line(gx - 12f, gy + 12f, gx + 14f, gy - 14f, 2.4f, 0.8f, 0xFFFF5A6E, 0xFFFFF0F2);
        segTrack(m, dL, dR, goreY0 + 110f, 21f, 3, game.goreDiff, Menu.DIFF_COLOR);

        // 底部完成按钮
        chamferRect(m, cx, footY, 154f, 29f, 13f, 0xE81C3036, 0xF2101A22);
        chamferStroke(m, cx, footY, 154f, 29f, 13f, 2.2f, 0xFF9AE8D8);
        m.line(cx - 134f, footY - 27f, cx + 134f, footY - 27f, 1.2f, 0x68E4FFF8);
        miniDiamond(m, cx - 154f, footY, 6.4f, 0xFF9AE8D8);
        miniDiamond(m, cx + 154f, footY, 6.4f, 0xFF9AE8D8);
        m.end();

        // 3. 文字同图集合批绘制
        text(g, "设  置", cx, 118f, 42f, 0xFFFFFFFF, Gfx.CENTER);
        text(g, "视 听 与 性 能", lL + 28f, 186f, 17f, 0xD0B8E8E4, Gfx.LEFT);
        text(g, "终 极 试 炼", rL + 26f, 186f, 17f, 0xD8FFE0B8, Gfx.LEFT);

        for (int r = 0; r < SET_OPTS.length; r++) {
            float ry = SET_ROW_Y0 + r * SET_ROW_STEP;
            text(g, SET_LABELS[r], lL + 64f, ry + 8f, 23f, 0xF2F4ECFF, Gfx.LEFT);
            String[] opts = SET_OPTS[r];
            int cur = activeOpt(r), n = opts.length;
            float gap = 4f, sw = (tR - tL - 6f - (n - 1) * gap) / n, shw = sw * 0.5f;
            for (int c = 0; c < n; c++) {
                float scx = tL + 3f + shw + c * (sw + gap);
                text(g, opts[c], scx, ry + 7f, 20f, c == cur ? 0xFFFFFFFF : 0xA0D8CEE8, Gfx.CENTER);
            }
        }

        // Boss 卡文字与难度轨标签
        text(g, "芥 子", bL + 84f, kidY0 + 42f, 27f, 0xFFFFFFFF, Gfx.LEFT);
        text(g, DIFF_TAG[game.kidDiff], bL + 84f, kidY0 + 68f, 16f, kidCol, Gfx.LEFT);
        text(g, "血 魔 老 祖", bL + 84f, goreY0 + 42f, 27f, 0xFFFFFFFF, Gfx.LEFT);
        text(g, DIFF_TAG[game.goreDiff], bL + 84f, goreY0 + 68f, 16f, goreCol, Gfx.LEFT);
        float dsw = (dR - dL - 6f - 8f) / 3f, dhw = dsw * 0.5f;
        for (int c = 0; c < 3; c++) {
            float scx = dL + 3f + dhw + c * (dsw + 4f);
            text(g, Menu.DIFF_NAME[c], scx, kidY0 + 117f, 20f, c == game.kidDiff ? 0xFFFFFFFF : 0xA0D8CEE8, Gfx.CENTER);
            text(g, Menu.DIFF_NAME[c], scx, goreY0 + 117f, 20f, c == game.goreDiff ? 0xFFFFFFFF : 0xA0D8CEE8, Gfx.CENTER);
        }

        if (game.phase == Skim.DUEL && game.duel != null) {
            int which = game.duel instanceof Duel ? Skim.KID : Skim.GORE;
            if (game.bossDiff(which) != game.duel.diff) {
                text(g, "新难度将于重来或下次进入生效", rCx, 532f, 16f, 0xFFFFD884, Gfx.CENTER);
            }
        }
        text(g, "完  成", cx, footY + 9f, 27f, 0xFFFFFFFF, Gfx.CENTER);
    }

    boolean handleSettingsTap(float x, float y) {
        float cx = game.width / 2f;
        float lL = cx - 480f, lR = cx + 28f, tL = lL + 194f, tR = lR - 22f;
        float rL = cx + 48f, rR = cx + 480f, dL = rL + 36f, dR = rR - 36f;
        // 点击卡片外、右上角关闭按钮、或底部完成按钮 -> 关闭设置
        if (Math.abs(x - cx) > SET_HW || Math.abs(y - 360f) > SET_HH
                || (Math.abs(x - (cx + 472f)) <= 36f && Math.abs(y - 106f) <= 32f)
                || (Math.abs(x - cx) <= 164f && Math.abs(y - 594f) <= 35f)) {
            game.settingsOpen = false;
            game.tune.play(Cue.UI, 0);
            return true;
        }
        // 左卡 5 行分段开关
        if (x >= tL - 6f && x <= tR + 6f) {
            for (int r = 0; r < SET_OPTS.length; r++) {
                float ry = SET_ROW_Y0 + r * SET_ROW_STEP;
                if (Math.abs(y - ry) > 26f) continue;
                int n = SET_OPTS[r].length;
                float u = M.clamp((x - tL) / (tR - tL), 0f, 0.9999f);
                int c = (int) (u * n);
                switch (r) {
                    case 0: game.applyVol(c); break;
                    case 1: game.setHaptic(c == 0); break;
                    case 2: game.setFpsTarget(c == 0 ? 60 : c == 1 ? 90 : 120); break;
                    case 3: game.setHints(c == 0); break;
                    default: game.setShowFps(c == 1); break;
                }
                game.tune.play(Cue.UI, 0);
                game.haptic(1);
                return true;
            }
        }
        // 右卡两个终极 BOSS 难度选择轨
        if (x >= dL - 6f && x <= dR + 6f) {
            float u = M.clamp((x - dL) / (dR - dL), 0f, 0.9999f);
            int c = (int) (u * 3);
            if (Math.abs(y - 318f) <= 28f) {
                game.setBossDiff(Skim.KID, c);
                game.tune.play(Cue.UI, 0);
                game.haptic(1);
                return true;
            }
            if (Math.abs(y - 476f) <= 28f) {
                game.setBossDiff(Skim.GORE, c);
                game.tune.play(Cue.UI, 0);
                game.haptic(1);
                return true;
            }
        }
        return true;
    }

    void exitDialog(Gfx g, Mesh m, float w, float h) {
        float cx = w / 2f;
        g.rect(0, 0, w, h, 0xE205030C);
        g.glow(cx, 286, 240, 0x26FF5A6E, true);
        m.begin(g);
        modalFrame(m, cx, 360, 284, 146, 0xFFFF8A9A, 0xFFFFD884, 1f);
        Menu.rule(m, cx, 308, 196, 0xFFFF8A9A, 0.9f);
        chamferRect(m, cx - 122, 438, 102, 30, 12, 0xDA221B36, 0xE8100C1E);
        chamferStroke(m, cx - 122, 438, 102, 30, 12, 1.5f, 0xC0DCD0F8);
        chamferRect(m, cx + 122, 438, 102, 30, 12, 0xD8481420, 0xE81E0810);
        chamferStroke(m, cx + 122, 438, 102, 30, 12, 2.2f, 0xFFFF6874);
        m.end();
        text(g, "退 出 游 戏", cx, 284, 42, 0xFFFFFFFF, Gfx.CENTER);
        text(g, "确定要离开《掠影》吗？", cx, 362, 25, 0xE8F4ECFF, Gfx.CENTER);
        text(g, "取 消", cx - 122, 448, 27, 0xFFFFFFFF, Gfx.CENTER);
        text(g, "确认退出", cx + 122, 448, 27, 0xFFFFFFFF, Gfx.CENTER);
    }

    int exitHit(float x, float y) {
        float cx = game.width / 2f;
        if (Math.abs(x - cx) > 280 || Math.abs(y - 360) > 142) return EXIT_CANCEL;
        if (Math.abs(y - 438) <= 36) {
            if (Math.abs(x - (cx - 122)) <= 112) return EXIT_CANCEL;
            if (Math.abs(x - (cx + 122)) <= 112) return EXIT_CONFIRM;
        }
        return EXIT_NONE;
    }
}
