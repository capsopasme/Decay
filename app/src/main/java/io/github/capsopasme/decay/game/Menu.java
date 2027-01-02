package io.github.capsopasme.decay.game;

/**
 * 跑以外的几页：标题（跑酷 / 首领两个门）、挑对手、登场题字、结算。
 * 一律是墨色切角牌子加细线，字少；对手的立绘就用游戏里那几套拆件现拼。
 */
final class Menu {
    static final int NONE = -1, RUN_MODE = 0, BOSS_MODE = 1, BACK = 2, AGAIN = 3, SETTINGS = 4, EXIT = 5, CARD = 10;
    static final int DIFF_KID = 100, DIFF_GORE = 110;
    static final String[] DIFF_NAME = {"简单", "普通", "困难"};
    static final int[] DIFF_COLOR = {0xFF7AE8D4, 0xFFFFD884, 0xFFFF6874};
    /** 每位对手的颜色：月蛾青、骸赤、天环金、甲皇青金石蓝、熔钟绯红、偶师玫红、渡雷电青、书吏玉绿、霜蠕冰白、剑魔堇紫、连战白 */
    static final int[] ACCENT = {0xFF7AE8D4, 0xFFFF8A4A, 0xFFFFD27A, 0xFF6AB4FF, 0xFFFF5A62, 0xFFFF86C0, 0xFF9AF4FF, 0xFFA8E890, 0xFFC4E8FF, 0xFFAE94FF, 0xFFF0E4FF};
    private static final String[] NAME = {"月 蛾", "骸", "天 环", "甲 皇", "熔 钟", "偶 师", "渡 雷", "书 吏", "霜 蠕", "剑 魔", "十连战"},
            LINE = {"蚀日之翼", "熔骨之龙", "戴冠石面", "负日而行", "裂响之炉", "线在他手里", "驮雷的空船", "抄你的影子", "吞风吐雪", "独翼双刃", "一口气，十位"};
    private static final int CARDS = Titan.KINDS + 1;
    /** 两场终极一战各一张大牌，排在最右 */
    static final int CHILD = CARDS, ELDER = CARDS + 1;
    /** 挑对手：十位排成两排五列，最右两张从上通到下的大牌是终极一战，右上角的小牌是连战 */
    private static final float CARD_GAP = 14, CARD_TOP = 146, ROW = 262;
    private final float[] links = new float[24];

    private final Skim game;
    private float clock, introAge = 9;
    private int intro = -1;
    private final float[] line = new float[24];

    Menu(Skim game) {
        this.game = game;
    }

    void step(float dt) {
        clock += dt;
        introAge += dt;
    }

    void intro(int foe) {
        intro = foe;
        introAge = 0;
    }

    void clear() {
        introAge = 9;
    }

    // ---------------------------------------------------------------- 版面

    private float titleX() {
        return game.safeLeft + 96;
    }

    /** 大牌比小牌宽几成 */
    private static final float WIDER = 1.3f;

    private float cardW() {
        return Math.min(206, (game.width - game.safeLeft - game.safeRight - 44 - 6 * CARD_GAP) / (5 + 2 * WIDER));
    }

    private float wideW() {
        return cardW() * WIDER;
    }

    private float rowLeft() {
        float all = cardW() * (5 + 2 * WIDER) + 6 * CARD_GAP;
        return game.safeLeft + (game.width - game.safeLeft - game.safeRight - all) / 2;
    }

    private float cardX(int i) {
        float cw = cardW(), l = rowLeft();
        if (i == Skim.RUSH) return cardX(ELDER) + wideW() / 2 - RUSH_W / 2;
        if (i >= CHILD) return l + 5 * (cw + CARD_GAP) + (i - CHILD) * (wideW() + CARD_GAP) + wideW() / 2;
        return l + i % 5 * (cw + CARD_GAP) + cw / 2;
    }

    private static final float RUSH_W = 340, RUSH_H = 72;

    private static float cardTop(int i) {
        return i == Skim.RUSH ? 34 : i >= CHILD ? CARD_TOP : CARD_TOP + i / 5 * (ROW + CARD_GAP);
    }

    private static float cardH(int i) {
        return i == Skim.RUSH ? RUSH_H : i >= CHILD ? 2 * ROW + CARD_GAP : ROW;
    }

    private float widthOf(int i) {
        return i == Skim.RUSH ? RUSH_W : i >= CHILD ? wideW() : cardW();
    }

    private float backX() {
        return game.safeLeft + 112;
    }

    private float settingsX() {
        return game.width - game.safeRight - 102;
    }

    private float exitX() {
        return game.width - game.safeRight - 266;
    }

    private int diffPillAt(int cardIdx, float x, float y) {
        float ww = wideW(), cx = cardX(cardIdx), hw = ww / 2 - 4, pillY = cardTop(cardIdx) + 34;
        if (Math.abs(y - pillY) > 22) return -1;
        float span = hw * 2 - 20, gap = 5, pw = (span - gap * 2) / 3f, startX = cx - hw + 10;
        for (int d = 0; d < 3; d++) {
            float pcx = startX + d * (pw + gap) + pw / 2f;
            if (Math.abs(x - pcx) <= pw / 2f + 2) return d;
        }
        return -1;
    }

    int buttonAt(float x, float y) {
        float w = game.width;
        switch (game.phase) {
            case Skim.TITLE:
                if (Math.abs(y - 70) < 38) {
                    if (Math.abs(x - settingsX()) < 84) return SETTINGS;
                    if (Math.abs(x - exitX()) < 80) return EXIT;
                }
                if (Math.abs(y - 478) < 62) {
                    if (Math.abs(x - (titleX() + 120)) < 134) return RUN_MODE;
                    if (Math.abs(x - (titleX() + 402)) < 134) return BOSS_MODE;
                }
                return NONE;
            case Skim.SELECT:
                if (Math.hypot((x - backX()) * 0.6f, y - 70) < 60) return BACK;
                int dk = diffPillAt(CHILD, x, y);
                if (dk >= 0) return DIFF_KID + dk;
                int dg = diffPillAt(ELDER, x, y);
                if (dg >= 0) return DIFF_GORE + dg;
                for (int i = 0; i <= ELDER; i++) if (Math.abs(x - cardX(i)) < widthOf(i) / 2 + CARD_GAP / 2 && y > cardTop(i) - CARD_GAP / 2 && y < cardTop(i) + cardH(i) + CARD_GAP / 2) return CARD + i;
                return NONE;
            case Skim.WON:
            case Skim.OVER:
                if (Math.abs(y - 622) < 52) {
                    if (game.bossMode && Math.abs(x - (w / 2 - 150)) < 130) return AGAIN;
                    if (game.bossMode && Math.abs(x - (w / 2 + 150)) < 130) return BACK;
                }
                if (!game.bossMode && Math.hypot((x - backX()) * 0.6f, y - 640) < 70) return BACK;
                return NONE;
            default:
                return NONE;
        }
    }

    // ---------------------------------------------------------------- 牌子

    /** 一块切角的墨牌：细边、两头各嵌一颗小菱晶 */
    static void plaque(Mesh m, float x, float y, float hw, float hh, int accent, float a, float lift) {
        float c = Math.min(22, hh * 0.55f);
        int edge = M.alpha(accent, a), ink = M.alpha(0xFF140C24, 0.66f * a), ink2 = M.alpha(0xFF2A1C48, 0.72f * a);
        m.quad(x - hw + c, y - hh, x + hw - c, y - hh, x + hw, y - hh + c, x - hw, y - hh + c, ink2, ink2, ink2, ink2);
        m.quad(x - hw, y - hh + c, x + hw, y - hh + c, x + hw, y + hh - c, x - hw, y + hh - c, ink2, ink2, ink, ink);
        m.quad(x - hw, y + hh - c, x + hw, y + hh - c, x + hw - c, y + hh, x - hw + c, y + hh, ink, ink, ink, ink);
        float w = 2.2f + lift;
        m.line(x - hw + c, y - hh, x + hw - c, y - hh, w, edge);
        m.line(x + hw - c, y - hh, x + hw, y - hh + c, w, edge);
        m.line(x + hw, y - hh + c, x + hw, y + hh - c, w, edge);
        m.line(x + hw, y + hh - c, x + hw - c, y + hh, w, edge);
        m.line(x + hw - c, y + hh, x - hw + c, y + hh, w, edge);
        m.line(x - hw + c, y + hh, x - hw, y + hh - c, w, edge);
        m.line(x - hw, y + hh - c, x - hw, y - hh + c, w, edge);
        m.line(x - hw, y - hh + c, x - hw + c, y - hh, w, edge);
        m.line(x - hw + c + 6, y - hh + 7, x + hw - c - 6, y - hh + 7, 1.2f, M.alpha(accent, 0.35f * a));
    }

    private static void diamond(Mesh m, float x, float y, float r, int c) {
        m.tri(x - r * 0.7f, y, x, y - r, x + r * 0.7f, y, c);
        m.tri(x - r * 0.7f, y, x, y + r, x + r * 0.7f, y, M.mix(c, 0xFF201438, 0.35f));
    }

    /** 从 (x,y) 往两边拉开的细线，中间嵌一颗菱晶 */
    static void rule(Mesh m, float x, float y, float half, int c, float a) {
        m.line(x - 12, y, x - half, y, 2.2f, 0.3f, M.alpha(c, a), c & 0xFFFFFF);
        m.line(x + 12, y, x + half, y, 2.2f, 0.3f, M.alpha(c, a), c & 0xFFFFFF);
        diamond(m, x, y, 9, M.alpha(c, a));
    }

    static String time(int tenths) {
        int s = tenths / 10;
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60) + "." + (tenths % 10);
    }

    // ---------------------------------------------------------------- 标题

    void title(Gfx g, Mesh m, float w, float h) {
        float a = M.smooth(0, 0.8f, game.phaseAge), x = titleX();
        m.begin(g);
        m.quad(0, 0, w * 0.64f, 0, w * 0.40f, h, 0, h, 0xA0140A24, 0x00140A24, 0x00140A24, 0xA0140A24);
        m.end();
        Hud.text(g, "掠影", x - 6, 300, 172, M.alpha(0xFFFFFFFF, a), Gfx.LEFT);
        m.begin(g);
        m.line(x, 342, x + 460 * M.smooth(0.2f, 1.1f, game.phaseAge), 342, 3, 0.6f, M.alpha(0xFFFFFFFF, a), 0x00FFFFFF);
        float pulse = 0.5f + 0.5f * M.sin(clock * 2.4f);
        for (int i = 0; i < 2; i++) {
            float cx = x + 120 + i * 282, k = M.smooth(0.25f + 0.12f * i, 0.75f + 0.12f * i, game.phaseAge), cy = 478 + 24 * (1 - k);
            int c = i == 0 ? 0xFFE8DCFF : 0xFFFFC68A;
            plaque(m, cx, cy, 126, 52, c, k, pulse * 0.8f);
            diamond(m, cx - 126, cy, 13, M.alpha(c, k));
            diamond(m, cx + 126, cy, 13, M.alpha(c, k));
        }
        m.end();
        g.glow(x + 120, 478, 150, M.alpha(0x408A60E0, a * (0.6f + 0.4f * pulse)), true);
        g.glow(x + 402, 478, 150, M.alpha(0x30E08040, a * (0.6f + 0.4f * pulse)), true);
        for (int i = 0; i < 2; i++) {
            float cx = x + 120 + i * 282, k = M.smooth(0.25f + 0.12f * i, 0.75f + 0.12f * i, game.phaseAge), cy = 478 + 24 * (1 - k);
            Hud.text(g, i == 0 ? "跑 酷" : "首 领", cx, cy + 6, 46, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
            Hud.text(g, i == 0 ? "一路向前" : "直面强敌", cx, cy + 34, 19, M.alpha(0xC8FFFFFF, k), Gfx.CENTER);
        }
        if (game.best > 0) Hud.text(g, "最远 " + game.best, x + 120, 572, 24, M.alpha(0xC8FFFFFF, a), Gfx.CENTER);
        int beaten = 0;
        for (int i = 0; i < Titan.KINDS; i++) if (game.bestTime(i) > 0) beaten++;
        m.begin(g);
        for (int i = 0; i < Titan.KINDS; i++) diamond(m, x + 402 + (i - (Titan.KINDS - 1) / 2f) * 20, 566, 9, M.alpha(game.bestTime(i) > 0 ? ACCENT[i] : 0xFF6A5A80, a));
        m.end();
        if (beaten == Titan.KINDS && game.bestTime(Skim.RUSH) > 0) Hud.text(g, time(game.bestTime(Skim.RUSH)), x + 402 + Titan.KINDS * 10 + 14, 574, 24, M.alpha(ACCENT[Skim.RUSH], a), Gfx.LEFT);
        m.begin(g);
        plaque(m, exitX(), 70, 70, 30, 0xFFFF9AA4, a, 0);
        plaque(m, settingsX(), 70, 74, 30, 0xFFE8DCFF, a, 0);
        m.end();
        Hud.text(g, "退 出", exitX(), 80, 28, M.alpha(0xFFFFD8DC, a), Gfx.CENTER);
        Hud.text(g, "设 置", settingsX(), 80, 28, M.alpha(0xF4FFFFFF, a), Gfx.CENTER);
    }

    // ---------------------------------------------------------------- 挑对手

    void select(Gfx g, Mesh m, float w, float h) {
        float a = M.smooth(0, 0.35f, game.phaseAge);
        g.rect(0, 0, w, h, M.alpha(0xB00C0618, a));
        m.begin(g);
        rule(m, w / 2, 122, 260 * M.smooth(0.05f, 0.6f, game.phaseAge), 0xFFFFFFFF, a);
        plaque(m, backX(), 70, 78, 30, 0xFFE8DCFF, a, 0);
        m.end();
        Hud.text(g, "择 敌", w / 2, 100, 58, M.alpha(0xFFFFFFFF, a), Gfx.CENTER);
        Hud.text(g, "‹ 返回", backX(), 80, 30, M.alpha(0xF0FFFFFF, a), Gfx.CENTER);
        float cw = cardW(), pw = Math.min(cw, 210) * 0.84f;
        for (int i = 0; i < Titan.KINDS; i++) {
            float k = M.smooth(0.03f * i, 0.34f + 0.045f * i, game.phaseAge), cx = cardX(i), top = cardTop(i) + 44 * (1 - k), h2 = cardH(i);
            if (k <= 0.01f) continue;
            int c = ACCENT[i];
            m.begin(g);
            plaque(m, cx, top + h2 / 2, cw / 2, h2 / 2, M.alpha(c, 0.85f), k, 0);
            m.end();
            g.glow(cx, top + 92, cw * 0.56f, M.alpha(c, 0.30f * k), true);
            portrait(g, i, cx, top + 96, pw, k);
            float base = top + h2;
            m.begin(g);
            rule(m, cx, base - 92, cw * 0.36f, c, k);
            m.end();
            Hud.text(g, NAME[i], cx, base - 54, 34, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
            Hud.text(g, LINE[i], cx, base - 32, 17, M.alpha(M.mix(c, 0xFFFFFFFF, 0.4f), k), Gfx.CENTER);
            int best = game.bestTime(i);
            Hud.text(g, best > 0 ? "最快 " + time(best) : "尚未交手", cx, base - 9, 18, M.alpha(best > 0 ? 0xFFFFE6A8 : 0x90FFFFFF, k), Gfx.CENTER);
        }
        rush(g, m);
        poster(g, m, CHILD, game.kidShot, 735, 452, 880, 0xFFA8C0FF, 0xFF5A5480, "芥 子", "十二颗珠，十二重天", Skim.KID);
        poster(g, m, ELDER, game.goreShot, 826, 470, 930, 0xFFFF5A68, 0xFF7A4A54, "血魔老祖", "让你一只手", Skim.GORE);
    }

    /** 连战：右上角一块扁牌，十颗小菱晶是打过的 */
    private void rush(Gfx g, Mesh m) {
        int i = Skim.RUSH, c = ACCENT[i], best = game.bestTime(i);
        float k = M.smooth(0.30f, 0.7f, game.phaseAge), cx = cardX(i), cy = cardTop(i) + RUSH_H / 2, l = cx - RUSH_W / 2;
        m.begin(g);
        plaque(m, cx, cy, RUSH_W / 2, RUSH_H / 2, M.alpha(c, 0.85f), k, 0);
        for (int j = 0; j < Titan.KINDS; j++) diamond(m, l + 152 + j * 17.5f, cy + 15, 7, M.alpha(game.bestTime(j) > 0 ? ACCENT[j] : 0xFF6A5A80, k));
        m.end();
        Hud.text(g, NAME[i], l + 76, cy + 12, 36, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
        Hud.text(g, best > 0 ? "最快 " + time(best) : LINE[i], l + 145, cy - 4, 19, M.alpha(best > 0 ? 0xFFFFE6A8 : M.mix(c, 0xFFFFFFFF, 0.4f), k), Gfx.LEFT);
    }

    private final float[] pane = new float[16], patch = new float[16];
    private final int[] shade = new int[8];
    /** 八个角：左右、上下，和它是不是横边上的那一个 */
    private static final float[] OCT = {-1, 0, 1, 0, 1, 0, 1, 1, 1, 1, -1, 1, -1, 1, -1, 0}, OCT_X = {1, 1, 0, 0, 1, 1, 0, 0};
    private static final short[] FAN = {0, 1, 2, 0, 2, 3, 0, 3, 4, 0, 4, 5, 0, 5, 6, 0, 6, 7};

    /** 终极一战的大牌：整张牌就是那人的脸。(sx, sy) 是特写图上取的那块的中心，tallOf 取多高 */
    private void poster(Gfx g, Mesh m, int i, Tex t, float sx, float sy, float tallOf, int c, int deep, String name, String line, int save) {
        float from = i == CHILD ? 0.36f : 0.46f, k = M.smooth(from, from + 0.44f, game.phaseAge), ww = wideW(), h = cardH(i), cx = cardX(i), top = cardTop(i) + 44 * (1 - k), base = top + h, hw = ww / 2 - 4;
        if (k <= 0.01f) return;
        g.glow(cx, top + h / 2, ww * 1.15f, M.alpha(c, (0.24f + 0.08f * M.sin(clock * 1.7f + i)) * k), true);
        m.begin(g);
        plaque(m, cx, top + h / 2, ww / 2, h / 2, M.alpha(c, 0.95f), k, 0.8f);
        m.end();
        float tall = h - 8, zoom = 1 + 0.02f * M.sin(clock * 0.4f + i), px = tallOf / tall / zoom, u = sx + 10 * M.sin(clock * 0.5f + i), chop = 20; // 照着牌子的八个角裁
        for (int q = 0; q < 8; q++) {
            float ex = OCT[q * 2] * hw - Math.signum(OCT[q * 2]) * OCT_X[q] * chop, ey = tall * OCT[q * 2 + 1] + (OCT[q * 2 + 1] < 0.5f ? 1 : -1) * (1 - OCT_X[q]) * chop;
            pane[q * 2] = cx + ex;
            pane[q * 2 + 1] = top + 4 + ey;
            patch[q * 2] = u + ex * px;
            patch[q * 2 + 1] = sy + (ey - tall / 2) * px;
            shade[q] = M.alpha(M.mix(0xFFFFFFFF, deep, ey / tall), k);
        }
        g.tris(t, pane, patch, shade, 8, FAN, FAN.length, 0, false);
        m.begin(g);
        int dark = M.alpha(0xE60C0618, k), mid = M.alpha(0xD00C0618, k);
        m.quad(cx - hw, base - 190, cx + hw, base - 190, cx + hw, base - 4 - chop, cx - hw, base - 4 - chop, 0x000C0618, 0x000C0618, mid, mid);
        m.quad(cx - hw, base - 4 - chop, cx + hw, base - 4 - chop, cx + hw - chop, base - 4, cx - hw + chop, base - 4, mid, mid, dark, dark);
        rule(m, cx, base - 116, ww * 0.38f, c, k);
        m.end();
        int diff = game.bossDiff(save);
        float pillY = top + 34, span = hw * 2 - 20, gap = 5, pw = (span - gap * 2) / 3f, startX = cx - hw + 10;
        m.begin(g);
        int bgTop = M.alpha(0x980C0618, k);
        m.quad(cx - hw + chop, top + 4, cx + hw - chop, top + 4, cx + hw, top + 4 + chop, cx - hw, top + 4 + chop, bgTop, bgTop, bgTop, bgTop);
        m.quad(cx - hw, top + 4 + chop, cx + hw, top + 4 + chop, cx + hw, top + 62, cx - hw, top + 62, bgTop, bgTop, 0x000C0618, 0x000C0618);
        for (int d = 0; d < 3; d++) {
            float pcx = startX + d * (pw + gap) + pw / 2f;
            boolean active = d == diff;
            Hud.pill(m, pcx, pillY, pw / 2f, 16, DIFF_COLOR[d], active, k);
        }
        m.end();
        for (int d = 0; d < 3; d++) {
            float pcx = startX + d * (pw + gap) + pw / 2f;
            boolean active = d == diff;
            Hud.text(g, DIFF_NAME[d], pcx, pillY + 7, 18, M.alpha(active ? 0xFFFFFFFF : 0xB8FFFFFF, k), Gfx.CENTER);
        }
        Hud.text(g, "终 极 一 战", cx, base - 128, 19, M.alpha(M.mix(c, 0xFFFFFFFF, 0.35f), k), Gfx.CENTER);
        Hud.text(g, name, cx, base - 66, 44, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
        Hud.text(g, line, cx, base - 38, 19, M.alpha(M.mix(c, 0xFFFFFFFF, 0.55f), k), Gfx.CENTER);
        int best = game.bestTime(save, diff);
        Hud.text(g, best > 0 ? "最快 " + time(best) : "尚未交手", cx, base - 13, 19, M.alpha(best > 0 ? 0xFFFFE6A8 : 0xA0FFFFFF, k), Gfx.CENTER);
    }

    /** 立绘：游戏里同一套拆件，摆个静的架势，轻轻浮着 */
    private void portrait(Gfx g, int which, float x, float y, float cw, float a) {
        Puppet p = game.puppet;
        float bob = 3 * M.sin(clock * 1.6f + which * 1.7f);
        if (which == Titan.MOTH) moth(g, p, x, y + 4 + bob, cw / 15.0f, a);
        else if (which == Titan.WYRM) wyrm(g, p, x - cw * 0.06f, y + 4 + bob, cw / 9.6f, a);
        else if (which == Titan.RING) ring(g, p, x, y - 6 + bob, cw / 14.5f, a);
        else if (which == Titan.SCARAB) scarab(g, p, x + cw * 0.04f, y + 4 + bob, cw / 22f, a);
        else if (which == Titan.BELL) bell(g, p, x + cw * 0.05f, y + 12 + bob, cw / 14.6f, a);
        else if (which == Titan.PUPPETEER) puppeteer(g, p, x, y - 4 + bob, cw / 11.6f, a);
        else if (which == Titan.SHIP) airship(g, p, x + cw * 0.03f, y + 22 + bob, cw / 12.6f, a);
        else if (which == Titan.WORM) worm(g, p, x + cw * 0.04f, y + cw * 0.43f + bob * 0.4f, cw / 13.4f, a);
        else if (which == Titan.DEMON) demon(g, x - cw * 0.05f, y + 4 + bob, cw / 17.4f, a);
        else scribe(g, p, x, y + 6 + bob, cw / 9.6f, a);
    }

    private void puppeteer(Gfx g, Puppet p, float x, float y, float k, float a) {
        g.glow(x, y, k * 5, M.alpha(0x60702050, a), false);
        p.begin(g, Puppet.PUPPETEER, x, y, k);
        p.alpha = a;
        p.reach(0.82f, 1.05f, 2.3f, 2.3f, 1.84f, 1.70f, -1);
        float ex = p.ex, ey = p.ey, hx = p.hx, hy = p.hy;
        p.bone(ChiefArt.P_UPPER_R, 0.82f, 1.05f, ex, ey, 0.72f, false);
        p.bone(ChiefArt.P_FORE_R, ex, ey, hx, hy, 0.72f, false);
        float tilt = -0.2f + 0.1f * M.sin(clock * 1.1f);
        p.push();
        p.at(hx - 1.15f * M.sin(tilt), hy + 1.15f * M.cos(tilt), tilt);
        p.put(ChiefArt.P_CROSS, 0.9f);
        p.pop();
        p.push();
        p.at(hx, hy, -0.5f);
        p.put(ChiefArt.P_FIST, 0.8f);
        p.pop();
        p.push();
        p.at(-0.09f, -1.24f, 0, 0.92f, 0.92f);
        p.put(ChiefArt.P_SKIRT);
        p.pop();
        p.push();
        p.at(0, 1.40f, 0);
        p.put(ChiefArt.P_TORSO);
        p.pop();
        p.push();
        p.at(0.02f, 1.33f, 0.07f * M.sin(clock * 1.6f));
        p.put(ChiefArt.P_SMILE);
        float mx = p.sx(0, 0.75f), my = p.sy(0, 0.75f);
        p.pop();
        p.reach(-0.80f, 1.02f, -2.5f, 0.35f, 1.84f, 1.70f, 1);
        float ax = p.ex, ay = p.ey, bx = p.hx, by = p.hy;
        p.bone(ChiefArt.P_UPPER_L, -0.80f, 1.02f, ax, ay, 1, false);
        p.bone(ChiefArt.P_FORE_L, ax, ay, bx, by, 1, false);
        p.push();
        p.at(bx, by, -0.28f);
        p.put(ChiefArt.P_CLAW);
        float tx = p.sx(-0.32f, -1.5f), ty = p.sy(-0.32f, -1.5f);
        p.pop();
        p.end();
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 3; i++) m.line(tx + i * k * 0.35f, ty, tx + i * k * 0.35f - 6, ty + k * (2.2f + 0.4f * i), 1.2f, M.alpha(0xB0E6DAFF, a));
        m.end();
        g.glow(mx, my, k * 0.8f, M.alpha(0x90C8A8FF, a), true);
    }

    private void airship(Gfx g, Puppet p, float x, float y, float k, float a) {
        g.glow(x, y - k, k * 5.5f, M.alpha(0x50204870, a), false);
        p.begin(g, Puppet.SHIP, x, y, k);
        p.alpha = a;
        p.push();
        p.at(-0.35f, 0.62f, 0);
        p.put(ChiefArt.A_SAIL);
        p.pop();
        p.push();
        p.at(2.75f, 0.70f, 0);
        p.put(ChiefArt.A_SAIL2);
        p.pop();
        p.push();
        p.at(4.35f, -0.06f, -clock * 1.4f);
        p.at(0, 0, 0, 0.8f, 0.8f);
        p.put(ChiefArt.A_WHEEL, 0.9f);
        p.pop();
        p.push();
        p.at(-2.55f, 0.80f, 0);
        p.at(0, 0, 0, 0.74f, 0.74f);
        p.put(ChiefArt.A_CORE);
        p.pop();
        p.put(ChiefArt.A_HULL);
        float cx = p.sx(-2.55f, 1.72f), cy = p.sy(-2.55f, 1.72f);
        for (int i = 0; i < 3; i++) {
            p.push();
            p.at(-1.55f + 1.9f * i, -0.16f, 0);
            p.at(0, 0, 0, 0.56f, 0.56f);
            p.put(ChiefArt.A_GUN);
            p.pop();
        }
        p.push();
        p.at(-4.22f, 0.52f, 0);
        p.at(0, 0, 0, 1.12f, 1.12f);
        p.put(ChiefArt.A_HEAD);
        float ex = p.sx(-0.66f, 0.20f), ey = p.sy(-0.66f, 0.20f);
        p.pop();
        p.push();
        p.at(-3.05f, -0.86f, 0.1f * M.sin(clock * 1.9f));
        p.at(0, 0, 0, 0.55f, 0.55f);
        p.put(ChiefArt.A_ANCHOR, 0.94f);
        p.pop();
        p.end();
        g.glow(cx, cy, k * 1.3f, M.alpha(0x905AE4FF, a), true);
        g.glow(ex, ey, k * 0.45f, M.alpha(0xD08AF4FF, a), true);
    }

    private void scribe(Gfx g, Puppet p, float x, float y, float k, float a) {
        g.glow(x, y - k, k * 4, M.alpha(0x50106050, a), false);
        p.begin(g, Puppet.SCRIBE, x, y, k);
        p.alpha = a;
        p.push();
        p.at(0.85f, 1.15f, 0.72f);
        p.at(0, 0, 0, 0.56f, 0.56f);
        p.put(ChiefArt.S_SLEEVE, 0.7f);
        p.pop();
        p.push();
        p.at(1.62f, 0.04f, 0.55f);
        p.put(ChiefArt.S_PALM, 0.8f);
        p.pop();
        p.push();
        p.at(-0.02f, -0.72f, 0);
        p.put(ChiefArt.S_SKIRT);
        p.pop();
        p.push();
        p.at(0, 1.78f, 0);
        p.put(ChiefArt.S_ROBE);
        p.pop();
        p.push();
        p.at(0.02f, 1.46f, 0.05f * M.sin(clock * 1.4f));
        p.put(ChiefArt.S_HOOD);
        float fx = p.sx(-0.16f, 0.92f), fy = p.sy(-0.16f, 0.92f);
        p.pop();
        p.push();
        p.at(2.24f, 0.06f, 0.1f);
        p.at(0, 0, 0, 0.6f, 0.6f);
        p.put(ChiefArt.S_BOOK);
        p.pop();
        p.push();
        p.at(-2.05f, 0.42f, 0.08f * M.sin(clock * 1.6f));
        p.put(ChiefArt.S_QHAND);
        p.pop();
        p.end();
        g.glow(fx, fy, k * 0.7f, M.alpha(0xB0B8FFE8, a), true);
    }

    private final float[] eye = new float[3];

    private void worm(Gfx g, Puppet p, float x, float y, float k, float a) {
        float open = 0.35f + 0.2f * M.sin(clock * 1.1f), nod = 0.05f * M.sin(clock * 0.9f), arms = 0.2f * M.sin(clock * 2.1f);
        g.glow(x, y - 6 * k, k * 8, M.alpha(0x60284868, a), false);
        p.begin(g, Puppet.WORM, x, y, k);
        p.alpha = a;
        p.grid(LordArt.W_BODY, 18, 18, q -> Grub.warp(q, open, nod, 0, 0, arms, 0, clock));
        eye[0] = -1.65f;
        eye[1] = 9.2f;
        Grub.warp(eye, open, nod, 0, 0, arms, 0, clock);
        float ex = p.sx(eye[0], eye[1]), ey = p.sy(eye[0], eye[1]);
        p.end();
        g.glow(ex, ey, k * 1.0f, M.alpha(0xD04AE0FF, a), true);
    }

    private void demon(Gfx g, float x, float y, float k, float a) {
        g.glow(x + k * 2, y - k * 2, k * 8, M.alpha(0x50583898, a), false);
        ((Fiend) game.foe(Titan.DEMON)).portrait(g, x, y, k, a, clock);
    }

    private void scarab(Gfx g, Puppet p, float x, float y, float k, float a) {
        p.begin(g, Puppet.SCARAB, x, y, k);
        p.alpha = a;
        p.bone(TitanArt.B_LEG_MID_FAR, 2.6f, -1.2f, 4.6f, -5.5f, 0.62f, false);
        p.bone(TitanArt.B_LEG_HIND_FAR, 5.2f, -0.9f, 8.4f, -5.5f, 0.62f, false);
        p.push();
        p.at(-2.0f, 3.3f, -0.98f);
        p.put(TitanArt.B_SHELL_FAR, 0.68f);
        p.pop();
        p.push();
        p.at(2.9f, 0.1f, 0);
        p.put(TitanArt.B_BELLY);
        p.pop();
        p.bone(TitanArt.B_LEG_MID, 1.7f, -1.4f, 1.2f, -5.5f, 1, false);
        p.bone(TitanArt.B_LEG_HIND, 4.7f, -1.6f, 6.9f, -5.5f, 1, false);
        p.push();
        p.at(-0.2f, 3.4f, -0.76f);
        p.put(TitanArt.B_SHELL);
        p.pop();
        p.push();
        p.at(-1.7f, 0.7f, 0);
        p.put(TitanArt.B_COLLAR);
        p.pop();
        p.push();
        p.at(-3.0f, 2.6f, 0);
        p.put(TitanArt.B_PRONOTUM);
        p.pop();
        p.push();
        p.at(-4.9f, -0.7f, 0);
        p.put(TitanArt.B_MOUTH);
        p.pop();
        p.push();
        p.at(-3.7f, 0.8f, 0);
        p.put(TitanArt.B_HEAD);
        p.pop();
        p.end();
        game.gear.sun(g, x - 7.4f * k, y + 3.4f * k, 2.3f * k, -clock * 0.5f, a, 0xFFFFFFFF);
        p.begin(g, Puppet.SCARAB, x, y, k);
        p.alpha = a;
        p.reach(-1.3f, -1.0f, -6.4f, -3.6f, 2.4f, 5.6f, 1);
        float ex = p.ex, ey = p.ey;
        p.bone(TitanArt.B_ARM, -1.3f, -1.0f, ex, ey, 1, false);
        p.bone(TitanArt.B_CLAW, ex, ey, p.hx, p.hy, 1, false);
        p.end();
    }

    private void bell(Gfx g, Puppet p, float x, float y, float k, float a) {
        p.begin(g, Puppet.BELL, x, y, k);
        p.alpha = a;
        p.push();
        p.at(1.3f, -2.9f, -0.24f + 0.12f * M.sin(clock * 2.3f));
        p.put(TitanArt.Z_CLAPPER, 0.62f);
        p.pop();
        p.reach(-2.7f, 1.2f, -5.0f, -0.6f, 2.84f, 5.0f, 1);
        float le0 = p.ex, le1 = p.ey, lw0 = p.hx, lw1 = p.hy, lsx = p.sx(lw0, lw1), lsy = p.sy(lw0, lw1);
        p.bone(TitanArt.Z_UPPER_L, -2.7f, 1.2f, le0, le1, 0.86f, false);
        p.reach(3.3f, 1.4f, 5.4f, 4.4f, 2.84f, 2.9f, -1);
        float re0 = p.ex, re1 = p.ey, rw0 = p.hx, rw1 = p.hy, rsx = p.sx(rw0, rw1), rsy = p.sy(rw0, rw1);
        p.bone(TitanArt.Z_UPPER_R, 3.3f, 1.4f, re0, re1, 0.86f, false);
        float csx = p.sx(1.0f, 6.0f), csy = p.sy(1.0f, 6.0f);
        p.end();

        float mx = x - 4.6f * k, my = y + 3.6f * k + 3 * M.sin(clock * 1.9f);
        float dx = mx - lsx, dy = my - lsy, d = M.hypot(dx, dy) + 1e-3f, ringX = mx - dx / d * 2.37f * k, ringY = my - dy / d * 2.37f * k;
        chain(g, lsx, lsy, ringX, ringY, 8, 0.66f * k, a);

        p.begin(g, Puppet.BELL, x, y, k);
        p.alpha = a;
        p.put(TitanArt.Z_BODY);
        p.push();
        p.at(0.8f, 4.55f, 0);
        p.put(TitanArt.Z_CROWN);
        p.pop();
        float eax = p.sx(-1.43f, 2.39f), eay = p.sy(-1.43f, 2.39f), ebx = p.sx(-0.21f, 2.40f), eby = p.sy(-0.21f, 2.40f);
        p.end();
        chain(g, csx, csy, rsx, rsy, 1.4f * k, 0.66f * k, a);

        p.begin(g, Puppet.BELL, x, y, k);
        p.alpha = a;
        p.push();
        p.at(-2.75f, 1.9f, 0);
        p.put(TitanArt.Z_PAD_L);
        p.pop();
        p.push();
        p.at(3.4f, 2.1f, 0);
        p.put(TitanArt.Z_PAD_R);
        p.pop();
        p.bone(TitanArt.Z_FORE_L, le0, le1, lw0, lw1, 1, false);
        p.bone(TitanArt.Z_FORE_R, re0, re1, rw0, rw1, 1, false);
        float ux = rw0 - re0, uy = rw1 - re1, ul = M.hypot(ux, uy) + 1e-4f;
        p.bone(TitanArt.Z_FIST, rw0, rw1, rw0 + ux / ul * 1.28f, rw1 + uy / ul * 1.28f, 1, false);
        p.end();

        p.begin(g, Puppet.BELL, ringX, ringY, k);
        p.alpha = a;
        p.at(0, 0, (float) (Math.atan2(-dy, dx) - Math.atan2(-1.65f, -1.70f)));
        p.put(TitanArt.Z_MACE);
        p.end();
        g.glow(eax, eay, k * 0.7f, M.alpha(0xB0FF9A20, a), true);
        g.glow(ebx, eby, k * 0.7f, M.alpha(0xB0FF9A20, a), true);
    }

    private void chain(Gfx g, float x0, float y0, float x1, float y1, float sag, float wide, float a) {
        int n = links.length / 2;
        float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2 + sag;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1f), q = 1 - u;
            links[i * 2] = q * q * x0 + 2 * q * u * cx + u * u * x1;
            links[i * 2 + 1] = q * q * y0 + 2 * q * u * cy + u * u * y1;
        }
        game.gear.chain(g, links, n, wide, M.alpha(0xFFFFFFFF, a));
    }

    private void moth(Gfx g, Puppet p, float x, float y, float k, float a) {
        p.begin(g, Puppet.MOTH, x, y, k);
        p.alpha = a;
        float flap = 0.08f * M.sin(clock * 2.2f);
        for (int s = -1; s <= 1; s += 2) {
            p.push();
            p.at(0.2f * s, 0.2f, (-0.30f + flap) * s);
            if (s < 0) p.at(0, 0, 0, -1, 1);
            p.put(PuppetArt.M_HIND, 0.86f);
            p.pop();
        }
        for (int s = -1; s <= 1; s += 2) {
            p.push();
            p.at(0.3f * s, 0.9f, (0.18f + flap) * s);
            if (s < 0) p.at(0, 0, 0, -1, 1);
            p.put(PuppetArt.M_FORE);
            p.pop();
        }
        p.push();
        p.at(0, -0.45f, 0, 0.8f, 0.7f);
        p.put(PuppetArt.M_TAIL, 0.9f);
        p.pop();
        p.put(PuppetArt.M_BODY);
        p.push();
        p.at(0, 1.95f, 0);
        p.put(PuppetArt.M_HEAD);
        float ex = p.sx(-0.17f, 0.55f), ey = p.sy(-0.17f, 0.55f), fx = p.sx(0.17f, 0.55f);
        p.pop();
        p.end();
        g.glow(ex, ey, k * 0.5f, M.alpha(0xD0FF6A2A, a), false);
        g.glow(fx, ey, k * 0.5f, M.alpha(0xD0FF6A2A, a), false);
    }

    private void wyrm(Gfx g, Puppet p, float x, float y, float k, float a) {
        p.begin(g, Puppet.WYRM, x, y, k);
        p.alpha = a;
        for (int i = 0; i < 10; i++) {
            float u = i / 9f;
            line[i * 2] = 0.3f + u * 4.4f;
            line[i * 2 + 1] = -0.2f + 2.4f * M.sin(u * 2.6f) - 2.6f * u * u + 0.14f * M.sin(clock * 2 - i * 0.6f);
        }
        p.strip(PuppetArt.S_SPINE2, line, 10, 0.72f, true, 0.9f);
        p.push();
        p.at(0.1f, 0.1f, 0.05f * M.sin(clock * 1.3f));
        p.push();
        p.at(0.70f, -0.09f, 0.12f + 0.08f * M.sin(clock * 1.7f));
        p.put(PuppetArt.S_JAW, 0.92f);
        p.pop();
        p.put(PuppetArt.S_SKULL);
        float ex = p.sx(-1.14f, 0.49f), ey = p.sy(-1.14f, 0.49f);
        p.pop();
        p.end();
        g.glow(ex, ey, k * 0.8f, M.alpha(0xE0FF7A2A, a), false);
    }

    private void ring(Gfx g, Puppet p, float x, float y, float k, float a) {
        p.begin(g, Puppet.RING, x, y, k);
        p.alpha = a;
        p.push();
        p.at(0, 0, clock * 0.12f);
        p.put(PuppetArt.C_RING, 0.95f);
        p.pop();
        for (int s = -1; s <= 1; s += 2) {
            p.push();
            p.at(5.0f * s, -2.6f + 0.25f * M.sin(clock * 1.8f + s), -0.24f * s, -s, 1);
            p.at(0, -1.6f, 0);
            p.put(PuppetArt.C_PALM, 0.95f);
            p.pop();
        }
        p.put(PuppetArt.C_MASK);
        p.put(PuppetArt.C_EYES, 1, 0.5f + 0.5f * M.sin(clock * 1.4f));
        float lx = p.sx(-0.68f, -0.47f), ly = p.sy(-0.68f, -0.47f), rx = p.sx(0.68f, -0.47f);
        p.end();
        g.glow(lx, ly, k * 0.9f, M.alpha(0xA0FFAA2A, a), false);
        g.glow(rx, ly, k * 0.9f, M.alpha(0xA0FFAA2A, a), false);
    }

    // ---------------------------------------------------------------- 登场题字

    void introCard(Gfx g, Mesh m, float w, float h) {
        if (intro < 0 || introAge > 3.4f) return;
        float t = introAge - 0.55f;
        if (t <= 0) return;
        float a = M.smooth(0, 0.35f, t) * M.smooth(2.75f, 2.25f, t), spread = M.smooth(0, 0.9f, t), cx = w / 2, y = 548;
        if (a <= 0.01f) return;
        int c = ACCENT[intro];
        g.glow(cx, y - 24, 260, M.alpha(0x90100820, a), false);
        m.begin(g);
        rule(m, cx, y + 30, 330 * spread, c, a);
        m.end();
        Hud.text(g, LINE[intro], cx, y - 82 + 8 * (1 - spread), 26, M.alpha(M.mix(c, 0xFFFFFFFF, 0.5f), a), Gfx.CENTER);
        String name = NAME[intro];
        Hud.text(g, name, cx, y + 2, 92 + 8 * (1 - M.smooth(0, 1.4f, t)), M.alpha(0xFFFFFFFF, a), Gfx.CENTER);
        if (game.pick == Skim.RUSH) Hud.text(g, (game.round + 1) + " / " + Titan.KINDS, cx, y + 70, 24, M.alpha(0xC0FFFFFF, a), Gfx.CENTER);
    }

    // ---------------------------------------------------------------- 结算

    void result(Gfx g, Mesh m, float w, float h) {
        boolean won = game.phase == Skim.WON;
        float t = game.phaseAge, a = M.smooth(won ? 0.5f : 0.0f, won ? 1.1f : 0.35f, t), cx = w / 2;
        if (a <= 0.005f) return;
        g.rect(0, 0, w, h, M.alpha(won ? 0x8C0C0618 : 0xB00C0618, a));
        int pick = game.pick, c = ACCENT[pick];
        if (won) g.glow(cx, 300, 520, M.alpha(c, 0.22f * a), true);
        m.begin(g);
        rule(m, cx, 190, 300 * M.smooth(0.5f, 1.3f, t), won ? c : 0xFFFF6A7A, a);
        rule(m, cx, 470, 360 * M.smooth(0.7f, 1.5f, t), 0xFFFFFFFF, a * 0.6f);
        for (int i = 0; i < 2; i++) {
            float bx = cx + (i == 0 ? -150 : 150), k = M.smooth(0.9f, 1.3f, t + (won ? 0 : 0.6f));
            plaque(m, bx, 622, 122, 40, i == 0 ? 0xFFE8DCFF : 0xFFA898C0, k, i == 0 ? 0.6f + 0.6f * M.sin(clock * 2.6f) : 0);
        }
        m.end();
        float k = M.smooth(0.9f, 1.3f, t + (won ? 0 : 0.6f));
        Hud.text(g, won ? "再 战" : "再 来", cx - 150, 634, 34, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
        Hud.text(g, "返 回", cx + 150, 634, 34, M.alpha(0xE0FFFFFF, k), Gfx.CENTER);
        String who = pick == Skim.RUSH && !won ? NAME[game.foe()] : NAME[pick];
        Hud.text(g, who, cx, 150, 64, M.alpha(0xFFFFFFFF, a), Gfx.CENTER);
        if (won) {
            int ticks = Math.round(game.fought * 10);
            float pop = 1 + 0.25f * (1 - M.smooth(0.7f, 1.1f, t));
            Hud.text(g, "击 破", cx, 244, 30, M.alpha(M.mix(c, 0xFFFFFFFF, 0.4f), a), Gfx.CENTER);
            Hud.text(g, time(ticks), cx, 382, 132 * pop, M.alpha(0xFFFFFFFF, M.smooth(0.7f, 1.0f, t)), Gfx.CENTER);
            if (game.record) Hud.text(g, "新纪录", cx, 438, 34, M.alpha(0xFFFFD884, M.smooth(1.2f, 1.5f, t)), Gfx.CENTER);
            else Hud.text(g, "最快 " + time(game.bestTime(pick)), cx, 436, 26, M.alpha(0xB0FFFFFF, a), Gfx.CENTER);
            String rank = game.lost == 0 ? "无瑕" : game.lost <= 2 ? "从容" : "险胜";
            Hud.text(g, rank, cx, 540, 56, M.alpha(game.lost == 0 ? 0xFFFFE6A8 : 0xFFF0E8FF, M.smooth(1.4f, 1.8f, t)), Gfx.CENTER);
        } else {
            Titan b = game.titan;
            int left = b.live ? Math.max(1, Math.round(100f * b.hp / b.most)) : 100;
            Hud.text(g, "败", cx, 360, 150, M.alpha(0xFFFF8A9A, a), Gfx.CENTER);
            Hud.text(g, "对手还剩 " + left + "%", cx, 438, 28, M.alpha(0xD0FFFFFF, a), Gfx.CENTER);
        }
    }

    /** 跑酷结算上多一个回首页的小牌子 */
    void homeButton(Gfx g, Mesh m, float a) {
        m.begin(g);
        plaque(m, backX(), 640, 82, 30, 0xFFE8DCFF, a, 0);
        m.end();
        Hud.text(g, "首 页", backX(), 651, 30, M.alpha(0xF0FFFFFF, a), Gfx.CENTER);
    }
}
