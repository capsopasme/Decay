package io.github.capsopasme.decay.game;

/**
 * 跑以外的几页：标题（跑酷 / 首领两个门）、挑对手、登场题字、结算。
 * 一律是墨色切角牌子加细线，字少；对手的立绘就用游戏里那几套拆件现拼。
 */
final class Menu {
    static final int NONE = -1, RUN_MODE = 0, BOSS_MODE = 1, BACK = 2, AGAIN = 3, CARD = 10;
    /** 每位对手的颜色：月蛾青、骸赤、天环金、三连战紫 */
    static final int[] ACCENT = {0xFF7AE8D4, 0xFFFF8A4A, 0xFFFFD27A, 0xFFC8A0FF};
    private static final String[] NAME = {"月 蛾", "骸", "天 环", "三连战"}, LINE = {"蚀日之翼", "熔骨之龙", "戴冠石面", "一口气，三位"};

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

    private float cardW() {
        return Math.min(286, (game.width - game.safeLeft - game.safeRight - 80 - 3 * 24) / 4);
    }

    private float cardX(int i) {
        float cw = cardW(), all = 4 * cw + 3 * 24, l = game.safeLeft + (game.width - game.safeLeft - game.safeRight - all) / 2;
        return l + i * (cw + 24) + cw / 2;
    }

    private static final float CARD_TOP = 150, CARD_H = 470;

    private float backX() {
        return game.safeLeft + 112;
    }

    int buttonAt(float x, float y) {
        float w = game.width;
        switch (game.phase) {
            case Skim.TITLE:
                if (Math.abs(y - 478) < 62) {
                    if (Math.abs(x - (titleX() + 120)) < 134) return RUN_MODE;
                    if (Math.abs(x - (titleX() + 402)) < 134) return BOSS_MODE;
                }
                return NONE;
            case Skim.SELECT:
                if (Math.hypot((x - backX()) * 0.6f, y - 70) < 60) return BACK;
                for (int i = 0; i < 4; i++) if (Math.abs(x - cardX(i)) < cardW() / 2 + 6 && y > CARD_TOP - 10 && y < CARD_TOP + CARD_H + 10) return CARD + i;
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
    private static void plaque(Mesh m, float x, float y, float hw, float hh, int accent, float a, float lift) {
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
    private static void rule(Mesh m, float x, float y, float half, int c, float a) {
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
        for (int i = 0; i < 3; i++) if (game.bestTime(i) > 0) beaten++;
        m.begin(g);
        for (int i = 0; i < 3; i++) diamond(m, x + 372 + i * 30, 566, 11, M.alpha(game.bestTime(i) > 0 ? ACCENT[i] : 0xFF6A5A80, a));
        m.end();
        if (beaten == 3 && game.bestTime(Skim.RUSH) > 0) Hud.text(g, time(game.bestTime(Skim.RUSH)), x + 480, 574, 24, M.alpha(ACCENT[3], a), Gfx.LEFT);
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
        float cw = cardW();
        for (int i = 0; i < 4; i++) {
            float k = M.smooth(0.04f * i, 0.36f + 0.06f * i, game.phaseAge), cx = cardX(i), top = CARD_TOP + 50 * (1 - k);
            if (k <= 0.01f) continue;
            int c = ACCENT[i];
            m.begin(g);
            plaque(m, cx, top + CARD_H / 2, cw / 2, CARD_H / 2, M.alpha(c, 0.85f), k, 0);
            m.end();
            g.glow(cx, top + 165, cw * 0.62f, M.alpha(c, 0.30f * k), true);
            portrait(g, i, cx, top + 170, cw, k);
            m.begin(g);
            rule(m, cx, top + 322, cw * 0.36f, c, k);
            m.end();
            Hud.text(g, NAME[i], cx, top + 376, 44, M.alpha(0xFFFFFFFF, k), Gfx.CENTER);
            Hud.text(g, LINE[i], cx, top + 408, 20, M.alpha(M.mix(c, 0xFFFFFFFF, 0.4f), k), Gfx.CENTER);
            int best = game.bestTime(i);
            Hud.text(g, best > 0 ? "最快 " + time(best) : "尚未交手", cx, top + 448, 23, M.alpha(best > 0 ? 0xFFFFE6A8 : 0x90FFFFFF, k), Gfx.CENTER);
        }
    }

    /** 立绘：游戏里同一套拆件，摆个静的架势，轻轻浮着 */
    private void portrait(Gfx g, int which, float x, float y, float cw, float a) {
        Puppet p = game.puppet;
        float bob = 4 * M.sin(clock * 1.6f + which * 1.7f);
        if (which == 0) moth(g, p, x, y + 6 + bob, cw / 15.0f, a);
        else if (which == 1) wyrm(g, p, x - cw * 0.06f, y + 4 + bob, cw / 9.6f, a);
        else if (which == 2) ring(g, p, x, y - 6 + bob, cw / 14.5f, a);
        else {
            g.glow(x, y, cw * 0.36f, M.alpha(0x50C8A0FF, a), true);
            moth(g, p, x, y - 86 + bob, cw / 30f, a);
            wyrm(g, p, x - cw * 0.04f, y + 14 - bob, cw / 17f, a);
            ring(g, p, x, y + 100 + bob, cw / 33f, a);
        }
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
        if (game.pick == Skim.RUSH) Hud.text(g, (game.round + 1) + " / 3", cx, y + 70, 24, M.alpha(0xC0FFFFFF, a), Gfx.CENTER);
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
