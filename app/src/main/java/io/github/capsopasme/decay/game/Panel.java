package io.github.capsopasme.decay.game;

/** 界面：左上魂火，正中岁数，连斩数，生辰的题字，标题和墓志铭。能不写字就不写字 */
final class Panel {
    private final Life life;
    private Mesh m;

    private String head = "", line = "";
    private float shoutAge = 9;
    private int year;
    private float heraldAge = 9, readyAge = 9, hurtAge = 9;
    private float shownAge, chainPop, show;
    private int shownChain;

    Panel(Life life) {
        this.life = life;
    }

    private static final String[] DECADE = {"抓周", "幼学", "弱冠", "而立", "不惑", "知天命", "花甲", "古稀", "耄耋", "鲐背", "期颐"};
    private static final String[] MOTTO = {"抓一样，带一世", "", "", "", "", "", "", "", "", "", "长命百岁"};

    void herald(int years) {
        year = years;
        heraldAge = 0;
        shoutAge = 9;
    }

    void shout(String a, String b) {
        head = a;
        line = b;
        shoutAge = 0;
    }

    private String place = "";
    private float placeAge = 9;

    /** 到了一处新地界：右边题两个字 */
    void enter(String name) {
        place = name;
        placeAge = 0;
    }

    private final String[] glyphs = new String[2];
    private String cut = "";

    private String glyph(String s, int i) {
        if (cut != s) for (int k = 0; k < 2; k++) glyphs[k] = s.substring(k, k + 1);
        cut = s;
        return glyphs[i];
    }

    void ready() {
        readyAge = 0;
    }

    void hurt() {
        hurtAge = 0;
    }

    void step(float dt) {
        shoutAge += dt;
        placeAge += dt;
        heraldAge += dt;
        readyAge += dt;
        hurtAge += dt;
        if (life.chain != shownChain) {
            if (life.chain > shownChain) chainPop = 1;
            shownChain = life.chain;
        }
        chainPop = M.approach(chainPop, 0, 9, dt);
        shownAge = life.months;
        show = M.approach(show, life.phase == Life.PLAY ? 1 : 0, 7, dt);
    }

    private static final String[] DIGIT = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"};

    /** 数字一位一位写：字形都是现成的，天天在变也不用重新做字 */
    float number(Gfx g, int n, float x, float y, float size, int color, int align) {
        int len = 1;
        for (int k = n; k >= 10; k /= 10) len++;
        float step = size * 0.56f, wide = step * len, left = align == Gfx.CENTER ? x - wide / 2 : align == Gfx.RIGHT ? x - wide : x;
        for (int i = len - 1, k = n; i >= 0; i--, k /= 10) g.text(DIGIT[k % 10], left + step * (i + 0.5f), y, size, color, Gfx.CENTER);
        return wide;
    }

    boolean muteHit(float x, float y, float w) {
        return Math.abs(x - w / 2) < 150 && Math.abs(y - 500) < 44;
    }

    void draw(Gfx g, Mesh mesh, float w, float h, float left, float right, int[] c, float night, float time) {
        m = mesh;
        int ink = c[Season.INK];
        if (hurtAge < 0.5f) edge(g, w, h, M.alpha(0xB0E02848, 1 - hurtAge / 0.5f));
        if (life.nightLeft > 0) {
            float k = life.nightLeft < 1.6f ? 0.4f + 0.6f * M.sin(time * 14) : 1;
            edge(g, w, h, M.alpha(0x70200A60, k));
        }
        if (show > 0.02f) {
            status(g, w, left, ink, night, time);
            banners(g, w, ink, night);
        }
        if (life.teaching()) lesson(g, w, h, time);
        if (life.phase == Life.TITLE) title(g, w, h, ink, time);
        if (life.phase == Life.OVER) epitaph(g, w, h, time);
        if (life.paused) pause(g, w, h);
    }

    /** 四边晕上一圈颜色 */
    private void edge(Gfx g, float w, float h, int color) {
        int none = color & 0xFFFFFF;
        m.begin(g);
        m.quad(0, 0, w, 0, w - 150, 120, 150, 120, color, color, none, none);
        m.quad(0, h, w, h, w - 150, h - 120, 150, h - 120, color, color, none, none);
        m.quad(0, 0, 150, 120, 150, h - 120, 0, h, color, none, none, color);
        m.quad(w, 0, w - 150, 120, w - 150, h - 120, w, h, color, none, none, color);
        m.end();
    }

    // ---------------------------------------------------------------- 跑着的时候

    private void status(Gfx g, float w, float left, int ink, float night, float time) {
        float a = show;
        m.begin(g);
        for (int i = 0; i < life.soulsMost; i++) flame(left + 52 + i * 40, 50, i < life.souls, a, time + i * 1.7f);
        // 一年十二个月，走成一圈
        float cx = w / 2, part = shownAge / 12 - (float) Math.floor(shownAge / 12);
        m.arc(cx, 58, 47, 5, 0, M.TAU, false, M.alpha(night > 0.5f ? 0x50FFFFFF : 0x60FFFFFF, a));
        m.arc(cx, 58, 47, 6, -M.PI / 2, -M.PI / 2 + M.TAU * part + 0.01f, false, M.alpha(night > 0.5f ? 0xFFFFD070 : 0xFF7A3AE0, a));
        m.disc(cx, 58, 42, M.alpha(night > 0.5f ? 0x90281660 : 0xB0FFFFFF, a));
        // 暂停
        float px = life.pauseX();
        m.disc(px, 50, 26, M.alpha(night > 0.5f ? 0x60281660 : 0x80FFFFFF, a));
        m.rect(px - 9, 39, px - 3, 61, M.alpha(ink, a));
        m.rect(px + 3, 39, px + 9, 61, M.alpha(ink, a));
        if (life.chain >= 2) { // 连斩还能续多久
            float k = M.clamp(life.chainLeft / Life.CHAIN_TIME, 0, 1);
            m.rect(cx + 86, 82, cx + 86 + 92 * k, 87, M.alpha(0xFFE8385A, a));
        }
        int slot = 0;
        for (int i = 0; i < Gift.COUNT; i++) { // 这一世带着的寿礼
            if (life.gift.has[i] == 0) continue;
            float gx = left + 50 + slot++ * 42;
            m.disc(gx, 104, 17, M.alpha(0xE0D8283A, a));
            for (int j = 1; j < life.gift.has[i]; j++) m.disc(gx - 6 + j * 8, 126, 3, M.alpha(0xFFFFCF4A, a));
        }
        m.end();
        slot = 0;
        for (int i = 0; i < Gift.COUNT; i++) if (life.gift.has[i] > 0) g.text(Gift.SIGN[i], left + 50 + slot++ * 42, 111, 20, M.alpha(0xFFFFE9A8, a), Gfx.CENTER);
        int years = life.age();
        number(g, years, cx, years < 100 ? 75 : 71, years < 100 ? 48 : 38, M.alpha(ink, a), Gfx.CENTER);
        if (life.chain >= 2) {
            float size = 44 + 14 * (chainPop > 0.5f ? 1 : 0);
            float wide = number(g, life.chain, cx + 86, 72, size, M.alpha(night > 0.5f ? 0xFFFFE9B0 : 0xFFE8385A, a), Gfx.LEFT);
            g.text("连", cx + 92 + wide, 72, 26, M.alpha(ink, a), Gfx.LEFT);
        }
        if (placeAge < 3) {
            float k = a * M.smooth(0, 0.4f, placeAge) * M.smooth(3, 2.3f, placeAge), x = life.pauseX();
            for (int i = 0; i < place.length(); i++) g.text(glyph(place, i), x, 146 + i * 50, 42, M.alpha(ink, k), Gfx.CENTER);
        }
        if (life.ready()) {
            float k = 0.6f + 0.4f * M.sin(time * 6);
            g.text("上滑 · 入夜", cx, 146, readyAge < 0.3f ? 40 : 32, M.alpha(0xFF5A22C0, a * k), Gfx.CENTER);
        }
    }

    private static final float[] DROP = {0, -21, 8, -7, 14, 5, 9, 16, 0, 19, -9, 16, -14, 5, -8, -7};

    private void flame(float x, float y, boolean lit, float a, float t) {
        m.push();
        m.at(x, y, 0.06f * M.sin(t * 3), 1, 1 + (lit ? 0.06f * M.sin(t * 7) : 0));
        if (lit) {
            m.haze(0, 2, 30, 34, M.alpha(0x808A4CF0, a));
            m.shape(DROP, M.alpha(0xFF6A2AD8, a), M.alpha(0xFFB07CFF, a));
            m.at(0, 5, 0, 0.52f, 0.52f);
            m.shape(DROP, M.alpha(0xFFFFFFFF, a), M.alpha(0xFFF0E0FF, a));
        } else {
            m.shape(DROP, M.alpha(0x50483670, a), M.alpha(0x50483670, a));
        }
        m.pop();
    }

    private void banners(Gfx g, float w, int ink, float night) {
        float cx = w / 2;
        if (heraldAge < 2.6f) {
            float t = heraldAge, a = M.smooth(0, 0.16f, t) * M.smooth(2.6f, 2.1f, t) * show, open = M.smooth(0, 0.4f, t);
            int d = Math.min(10, year / 10);
            String name = year > 109 ? "老不死" : DECADE[d], motto = year > 109 ? "" : MOTTO[d];
            m.begin(g);
            ribbon(cx, 206, (150 + name.length() * 34) * open, 44, M.alpha(0xF0E23440, a), M.alpha(0xF0B81C38, a));
            m.end();
            if (year >= 10) {
                g.text(name, cx, 224, 52, M.alpha(0xFFFFF0C8, a), Gfx.CENTER);
            } else g.text(name, cx, 224, 52, M.alpha(0xFFFFF0C8, a), Gfx.CENTER);
            if (!motto.isEmpty()) g.text(motto, cx, 286, 27, M.alpha(ink, a), Gfx.CENTER);
        } else if (shoutAge < 1.5f) {
            float t = shoutAge, a = M.smooth(0, 0.08f, t) * M.smooth(1.5f, 1.1f, t) * show;
            float big = t < 0.10f ? 64 : 54;
            for (int i = -1; i <= 1; i += 2) g.text(head, cx + i * 2.5f, 226, big, M.alpha(night > 0.5f ? 0xC0301060 : 0xD0FFFFFF, a), Gfx.CENTER);
            g.text(head, cx, 226, big, M.alpha(night > 0.5f ? 0xFFFFE9B0 : 0xFFD8284A, a), Gfx.CENTER);
            if (!line.isEmpty()) g.text(line, cx, 270, 28, M.alpha(ink, a), Gfx.CENTER);
        }
    }

    /** 两头剪成燕尾的红绸 */
    private void ribbon(float cx, float cy, float half, float tall, int above, int below) {
        m.quad(cx - half - 40, cy - tall * 0.72f + 12, cx - half + 20, cy - tall * 0.72f + 12, cx - half + 20, cy + tall * 0.72f + 12, cx - half - 40, cy + tall * 0.72f + 12, below);
        m.quad(cx + half + 40, cy - tall * 0.72f + 12, cx + half - 20, cy - tall * 0.72f + 12, cx + half - 20, cy + tall * 0.72f + 12, cx + half + 40, cy + tall * 0.72f + 12, below);
        m.rect(cx - half, cy - tall, cx + half, cy + tall, above, below);
        int gold = above & 0xFF000000 | 0xFFD86A;
        m.rect(cx - half + 8, cy - tall + 7, cx + half - 8, cy - tall + 10, gold);
        m.rect(cx - half + 8, cy + tall - 10, cx + half - 8, cy + tall - 7, gold);
    }

    /** 头一世手把手：该点哪半边，哪半边亮起来 */
    private void lesson(Gfx g, float w, float h, float time) {
        int k = life.drilling() ? 5 + life.drill : life.coach;
        boolean leftSide = k != 1 && k != 5;
        float cx = leftSide ? w * 0.25f : w * 0.75f, cy = 430, pulse = (life.phaseAge * 1.3f) % 1;
        m.begin(g);
        m.rect(leftSide ? 0 : w * 0.5f, 0, leftSide ? w * 0.5f : w, h, 0x38FFFFFF, 0x60FFFFFF);
        if (k == 2 || k == 6) {
            float y = cy - 60 + 120 * pulse;
            m.rod(cx, cy - 70, cx, y, 6, 26, M.alpha(0xD06A32D8, 1 - pulse * 0.4f));
            m.tri(cx - 34, y, cx + 34, y, cx, y + 44, 0xF06A32D8);
        } else {
            m.arc(cx, cy, 34 + 60 * pulse, 7 * (1 - pulse) + 1, 0, M.TAU, false, M.alpha(0xFF6A32D8, 1 - pulse));
            m.disc(cx, cy, 30, 0xF06A32D8);
            m.disc(cx, cy, 20, 0xFFF4ECFF);
        }
        m.rect(cx - 250, 540, cx + 250, k == 0 || k == 3 ? 618 : 658, 0xE8FFFDF6, 0xD8FFF6E8);
        m.end();
        String a = k == 0 ? "点这边  跳" : k == 1 ? "点这边  斩" : k == 2 ? "往下划  滑铲" : k == 3 ? "跳过去" : k == 4 ? "空中再点一下  翻云" : k == 5 ? "刀光一闪  斩" : "往下划  砸回地上";
        String b = k == 0 || k == 3 ? "" : k == 1 ? "越近越值  斩完接着斩" : k == 2 ? "在空中往下划是坠星" : k == 4 ? "按住不放  御风" : k == 5 ? "正好弹开他的兵器" : "挑上天的都能这么收尾";
        g.text(a, cx, 592, 40, 0xFF2A1248, Gfx.CENTER);
        if (!b.isEmpty()) g.text(b, cx, 636, 26, 0xFF5A3A80, Gfx.CENTER);
    }

    // ---------------------------------------------------------------- 标题、墓志铭、暂停

    private void title(Gfx g, float w, float h, int ink, float time) {
        float a = M.smooth(0, 0.6f, life.phaseAge), cx = w / 2;
        m.begin(g);
        m.haze(cx, 240, 560, 250, M.alpha(0xC8FFFFFF, a));
        // 一方红印
        m.push();
        m.at(cx + 208, 292, 0.05f, 1, 1);
        m.rect(-27, -27, 27, 27, M.alpha(0xFFE0303E, a));
        m.rect(-23, -23, 23, -21, M.alpha(0xFFFFE9D0, a));
        m.rect(-23, 21, 23, 23, M.alpha(0xFFFFE9D0, a));
        m.rect(-23, -23, -21, 23, M.alpha(0xFFFFE9D0, a));
        m.rect(21, -23, 23, 23, M.alpha(0xFFFFE9D0, a));
        m.pop();
        m.end();
        g.text("百", cx - 92, 292, 176, M.alpha(0xFF22123C, a), Gfx.CENTER);
        g.text("岁", cx + 92, 292, 176, M.alpha(0xFF22123C, a), Gfx.CENTER);
        g.text("死", cx + 208, 304, 34, M.alpha(0xFFFFF4E4, a), Gfx.CENTER);
        g.text("死神投胎到人间，也想长命百岁", cx, 362, 30, M.alpha(0xFF3A2458, a), Gfx.CENTER);
        for (int i = 0; i < 4; i++) g.text("轻触投胎", cx + (i % 2 == 0 ? -2.5f : 2.5f), 640 + (i < 2 ? -2 : 3), 42, M.alpha(0xFF123A66, a), Gfx.CENTER);
        g.text("轻触投胎", cx, 640, 42, M.alpha(M.mix(0xFFFFFFFF, 0xFFFFE9A0, 0.5f + 0.5f * M.sin(time * 3.4f)), a), Gfx.CENTER);
        if (life.best > 0) {
            float x = cx - 86;
            g.text("最高寿", x, 420, 26, M.alpha(0xFFB02A48, a), Gfx.CENTER);
            float wide = number(g, life.best, x + 62, 421, 34, M.alpha(0xFFB02A48, a), Gfx.LEFT);
            g.text("岁", x + 82 + wide, 420, 26, M.alpha(0xFFB02A48, a), Gfx.CENTER);
        }
    }

    private static String verdict(int years) {
        return years < 10 ? "夭 折" : years < 30 ? "英年早逝" : years < 60 ? "正当壮年" : years < 80 ? "也算够本" : years < 100 ? "寿 终" : "喜 丧";
    }

    private String statA = "";
    private int statKey = -1;

    private void epitaph(Gfx g, float w, float h, float time) {
        float t = life.phaseAge, a = M.smooth(0, 0.28f, t), cx = w / 2, drop = 40 * (1 - M.smooth(0, 0.34f, t));
        int years = life.age();
        m.begin(g);
        m.rect(0, 0, w, h, M.alpha(0x70FFF6E6, a), M.alpha(0xB0FFF6E6, a));
        // 一块碑
        float top = 74 + drop, foot = 590 + drop, half = 292;
        m.quad(cx - half, top + 70, cx - half + 70, top, cx + half - 70, top, cx + half, top + 70, M.alpha(0xF4FFFFFF, a), M.alpha(0xF4FFFFFF, a), M.alpha(0xF4FFFFFF, a), M.alpha(0xF4FFFFFF, a));
        m.rect(cx - half, top + 70, cx + half, foot, M.alpha(0xF4FFFFFF, a), M.alpha(0xF4F4EEFA, a));
        m.rect(cx - half - 26, foot, cx + half + 26, foot + 22, M.alpha(0xF4DAD2E8, a), M.alpha(0xF4BDB2D2, a));
        m.rect(cx - 150, top + 348, cx + 150, top + 350, M.alpha(0x60402060, a));
        // 判词盖成印
        float s = M.smooth(0.30f, 0.46f, t), big = 1 + 1.2f * (1 - s);
        String v = verdict(years);
        float seal = v.length() * 15 + 16;
        if (s > 0) {
            m.push();
            m.at(cx + 176, top + 104, -0.13f, big, big);
            m.rect(-seal, -25, seal, 25, M.alpha(0xFFE0303E, a * s));
            m.rect(-seal + 4, -21, seal - 4, 21, M.alpha(0xFFFFF6F0, a * s));
            m.pop();
        }
        m.end();
        g.text("享 年", cx, top + 76, 32, M.alpha(0xFF5A4A74, a), Gfx.CENTER);
        float wide = number(g, years, cx - 18, top + 222, 160, M.alpha(0xFF22123C, a), Gfx.CENTER);
        g.text("岁", cx - 18 + wide / 2 + 34, top + 218, 46, M.alpha(0xFF22123C, a), Gfx.CENTER);
        if (s > 0.5f) {
            g.save();
            float cs = M.cos(-0.13f), sn = M.sin(-0.13f);
            g.translate(cx + 176, top + 104);
            g.affine(cs, sn, -sn, cs, 0, 0);
            g.text(v, 0, 11, 30, M.alpha(0xFFE0303E, a), Gfx.CENTER);
            g.restore();
        }
        g.text("死于" + life.cause, cx, top + 306, 36, M.alpha(0xFF3A2458, a), Gfx.CENTER);
        int key = life.reaped * 1000 + life.longest;
        if (key != statKey) {
            statKey = key;
            statA = "斩落 " + life.reaped + "    最长连斩 " + life.longest;
        }
        g.text(statA, cx, top + 398, 28, M.alpha(0xFF5A4A74, a), Gfx.CENTER);
        g.text(life.record ? "比哪一世都长" : "最高寿 " + life.best + " 岁", cx, top + 442, 28, M.alpha(life.record ? 0xFFE0303E : 0xFF5A4A74, a), Gfx.CENTER);
        if (life.opened >= 0) g.text("寿礼里多了一样  「" + Gift.SIGN[life.opened] + "」 " + Gift.WHAT[life.opened], cx, top + 486, 26, M.alpha(0xFF6A32D8, a), Gfx.CENTER);
        float k = (0.62f + 0.38f * M.sin(time * 3.4f)) * M.smooth(0.55f, 0.8f, t);
        g.text("轻触再投一次胎", cx, 668, 38, M.alpha(0xFF2A1248, k), Gfx.CENTER);
    }

    private void pause(Gfx g, float w, float h) {
        float cx = w / 2;
        m.begin(g);
        m.rect(0, 0, w, h, 0xB0FFF9EE);
        m.rect(cx - 150, 462, cx + 150, 538, 0xE0FFFFFF);
        m.arc(cx - 90, 500, 20, 3, 0, M.TAU, false, 0xFF6A32D8);
        if (life.tune.muted()) m.line(cx - 104, 514, cx - 76, 486, 4, 0xFFE0303E);
        else m.disc(cx - 90, 500, 11, 0xFF6A32D8);
        m.end();
        g.text("歇口气", cx, 270, 84, 0xFF22123C, Gfx.CENTER);
        g.text("轻触接着跑", cx, 356, 32, 0xFF5A3A80, Gfx.CENTER);
        g.text(life.tune.muted() ? "声音  关" : "声音  开", cx + 26, 511, 32, 0xFF2A1248, Gfx.CENTER);
        g.text("左边点 跳    按住 御风        右边点 斩        往下划 滑铲 / 坠星", cx, 622, 27, 0xFF5A3A80, Gfx.CENTER);
    }
}
