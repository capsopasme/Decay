package io.github.capsopasme.decay.game;

/** 界面：字越少越好。左上三枚心火和分数，右下一枚技能，头目来了顶上一线血 */
final class Hud {
    private final Skim game;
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
    }

    void begin(boolean learned) {
        teach = !learned;
        hurt = heal = nameAge = warnAge = 9;
        shownScore = 0;
    }

    void step(float dt) {
        clock += dt;
        hurt += dt;
        heal += dt;
        nameAge += dt;
        warnAge += dt;
        shownScore = game.phase == Skim.PLAY ? M.approach(shownScore, game.score(), 9, dt) : game.score();
    }

    void hurt() {
        hurt = 0;
    }

    void heal() {
        heal = 0;
    }

    void name(int kind) {
        name = Loot.NAME[kind];
        nameHue = Gear.HUE[kind];
        nameAge = 0;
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

    private static void text(Gfx g, String s, float x, float y, float size, int c, int align) {
        int ink = M.alpha(0x60100818, (c >>> 24) / 255f); // 四面都垫一点暗，白云底下也认得出
        for (int i = 0; i < (size > 60 ? 1 : 4); i++) g.text(s, x + size * (i < 2 ? 0.05f : -0.03f), y + size * (i % 2 == 0 ? 0.06f : -0.03f), size, ink, align);
        g.text(s, x, y, size, c, align);
    }

    // ---------------------------------------------------------------- 绘制

    void draw(Gfx g, Mesh m, float w, float h) {
        if (game.phase == Skim.TITLE) {
            title(g, m, w, h);
            return;
        }
        if (game.phase == Skim.PLAY || game.phase == Skim.DYING) play(g, m, w, h);
        if (game.phase == Skim.OVER) over(g, m, w, h);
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
        m.begin(g);
        for (int i = 0; i < Skim.HEARTS; i++) heart(m, l + i * 45, 54, i < game.hearts, i == game.hearts && hurt < 0.6f ? hurt / 0.6f : 1, i == game.hearts - 1 && heal < 0.5f ? heal / 0.5f : 1);
        m.end();
        text(g, num(0, (int) shownScore), l + Skim.HEARTS * 45 + 8, 68, 40, 0xF2FFFFFF, Gfx.LEFT);
        // 暂停
        float px = game.pauseX();
        m.begin(g);
        m.rect(px - 10, 42, px - 4, 66, 0xC0FFFFFF);
        m.rect(px + 4, 42, px + 10, 66, 0xC0FFFFFF);
        m.end();
        ride(g, m, l);
        skill(g, m);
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
        warnings(g, m);
        if (teach) lesson(g, m, w, h);
    }

    /** 心火：满的是一枚亮晶，空的只剩个框 */
    private void heart(Mesh m, float x, float y, boolean on, float going, float coming) {
        float s = on ? 1 + 0.5f * (1 - coming) : 1;
        m.push();
        m.at(x, y, 0, s, s);
        m.shape(new float[]{0, -19, 14, -3, 0, 19, -14, -3}, 1, 0x80140A20, 0x80140A20);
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
        if (r.kind < 0) return;
        float u = M.clamp(1 - r.t / r.span, 0, 1);
        int c = Gear.HUE[r.kind];
        m.begin(g);
        Gear.icon(m, r.kind, l, 112, 15, 0xFFFFFFFF);
        m.rect(l + 26, 109, l + 206, 115, 0x60140A20);
        m.rect(l + 26, 109, l + 26 + 180 * u, 115, c);
        m.end();
    }

    /** 手里的技能：左下角一枚，旁边一道往后划的箭头 */
    private void skill(Gfx g, Mesh m) {
        Knack k = game.knack;
        if (k.held < 0 || k.charges <= 0) {
            gotSkill = 0;
            return;
        }
        gotSkill += 1 / 60f;
        float x = game.safeLeft + 84, y = 632, pop = 1 + 0.45f * (1 - M.smooth(0, 0.35f, k.gotAge)) - 0.12f * (1 - M.smooth(0, 0.18f, k.usedAge));
        int c = Gear.HUE[k.held], ink = M.mix(c, 0xFF0A0618, 0.84f);
        g.glow(x, y, 92 * pop, M.alpha(c, 0.44f + 0.12f * M.sin(clock * 4)), false);
        m.begin(g);
        m.push();
        m.at(x, y, 0, pop, pop);
        m.shape(new float[]{0, -50, 36, -36, 50, 0, 36, 36, 0, 50, -36, 36, -50, 0, -36, -36}, 1, ink, ink);
        m.shape(new float[]{0, -44, 32, -32, 44, 0, 32, 32, 0, 44, -32, 32, -44, 0, -32, -32}, 1, M.mix(c, 0xFFFFFFFF, 0.55f), M.mix(c, 0xFF100820, 0.35f));
        m.shape(new float[]{0, -38, 27, -27, 38, 0, 27, 27, 0, 38, -27, 27, -38, 0, -27, -27}, 1, M.mix(c, 0xFF1A0E30, 0.62f), ink);
        Gear.icon(m, k.held, 0, 0, 23, 0xFFFFFFFF);
        m.pop();
        for (int i = 0; i < k.charges; i++) m.disc(x + (i - (k.charges - 1) / 2f) * 17, y - 63, 5, 0xFFFFFFFF);
        for (int i = 0; i < 3; i++) { // 往后划
            float u = clock * 1.3f % 1, a = M.sin(M.PI * M.clamp(u * 1.6f - (2 - i) * 0.2f, 0, 1)), ax = x + 78 + i * 20;
            chevron(m, ax, y, 180, 11, 4.5f, M.alpha(0xFFFFFFFF, 0.35f + 0.65f * a));
        }
        m.end();
        if (teach && gotSkill < 5) text(g, "往后划 放出去", x + 146, y + 10, 30, M.alpha(0xFFFFFFFF, M.smooth(0, 0.3f, gotSkill) * M.smooth(5, 4.5f, gotSkill)), Gfx.LEFT);
    }

    private float gotSkill;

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

    /** 0 点一下；1 按住；2 往下划；3 往前划 */
    private static final String[][] LESSON = {{"点一下 跳", "半空再点 翻得更高"}, {"按住不放 滑翔", ""}, {"往下划 滑铲", "半空往下划 坠地"}, {"往前划 出刀", "哪儿都能点，哪儿都能划"}};

    private void lesson(Gfx g, Mesh m, float w, float h) {
        float t = game.lived - 0.6f;
        int k = (int) (t / 4f);
        if (t < 0 || k >= LESSON.length) return;
        float u = t % 4f, a = M.smooth(0, 0.3f, u) * M.smooth(4f, 3.6f, u), x = w / 2 - 210, y = 606;
        finger(m.begin(g), x, y, k, u, a);
        m.end();
        text(g, LESSON[k][0], w / 2 - 110, LESSON[k][1].isEmpty() ? 620 : 604, 42, M.alpha(0xFFFFFFFF, a), Gfx.LEFT);
        text(g, LESSON[k][1], w / 2 - 110, 648, 27, M.alpha(0xD8FFFFFF, a), Gfx.LEFT);
    }

    /** 一枚指尖，照着手势比划 */
    private static void finger(Mesh m, float x, float y, int kind, float t, float a) {
        float u = t % 1.3f / 1.3f, go = M.smooth(0.18f, 0.55f, u), show = a * M.smooth(0, 0.12f, u) * M.smooth(1, 0.8f, u);
        if (kind < 2) {
            float press = kind == 1 ? M.smooth(0.1f, 0.2f, u) : M.smooth(0.15f, 0.25f, u) * M.smooth(0.45f, 0.35f, u), ring = kind == 1 ? M.clamp((u - 0.2f) / 0.7f, 0, 1) : M.clamp((u - 0.25f) / 0.4f, 0, 1);
            m.disc(x, y, 27 - 5 * press, M.alpha(0x90180C28, show));
            m.disc(x, y, 22 - 5 * press, M.alpha(0xFFFFFFFF, show));
            if (kind == 1) m.arc(x, y, 38, 5, -M.PI / 2, -M.PI / 2 + 0.05f + M.TAU * ring, false, M.alpha(0xFFFFFFFF, show));
            else if (ring > 0) m.arc(x, y, 22 + 30 * ring, 5 * (1 - ring) + 0.5f, 0, M.TAU, false, M.alpha(0xFFFFFFFF, show * (1 - ring)));
            return;
        }
        float dx = kind == 3 ? 1 : 0, dy = 1 - dx, from = -44, at = M.lerp(from, 44, go);
        m.line(x + dx * from, y + dy * from, x + dx * at, y + dy * at, 2, 30, 0x00FFFFFF, M.alpha(0xA0FFFFFF, show));
        m.disc(x + dx * at, y + dy * at, 24, M.alpha(0x90180C28, show));
        m.disc(x + dx * at, y + dy * at, 19, M.alpha(0xFFFFFFFF, show));
    }

    // ---------------------------------------------------------------- 标题、结算、暂停

    private void title(Gfx g, Mesh m, float w, float h) {
        float a = M.smooth(0, 0.8f, game.phaseAge);
        m.begin(g);
        m.quad(0, 0, w * 0.62f, 0, w * 0.40f, h, 0, h, 0x90140A24, 0x00140A24, 0x00140A24, 0x90140A24);
        m.end();
        float x = game.safeLeft + 96;
        text(g, "掠影", x - 6, 300, 172, M.alpha(0xFFFFFFFF, a), Gfx.LEFT);
        m.begin(g);
        m.line(x, 342, x + 420 * M.smooth(0.2f, 1.1f, game.phaseAge), 342, 3, 0.6f, M.alpha(0xFFFFFFFF, a), 0x00FFFFFF);
        m.end();
        float pulse = 0.80f + 0.20f * M.sin(clock * 2.6f);
        text(g, "点一下，跑起来", x, 402, 34, M.alpha(0xFFFFFFFF, a * pulse), Gfx.LEFT);
        if (game.best > 0) {
            text(g, "最好", x, 640, 24, M.alpha(0xB0FFFFFF, a), Gfx.LEFT);
            text(g, num(1, game.best), x + 62, 642, 34, M.alpha(0xFFFFFFFF, a), Gfx.LEFT);
        }
    }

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
        if (game.phaseAge > 0.55f) text(g, "再跑一回", w / 2, y + 190, 36, M.alpha(0xFFFFFFFF, a * pulse), Gfx.CENTER);
    }

    private void pause(Gfx g, Mesh m, float w, float h) {
        g.rect(0, 0, w, h, 0xA00C0618);
        text(g, "停一停", w / 2, 320, 84, 0xFFFFFFFF, Gfx.CENTER);
        text(g, "点一下接着跑　　返回键回到标题", w / 2, 384, 27, 0xC0FFFFFF, Gfx.CENTER);
        text(g, game.tune.muted() ? "声音 关" : "声音 开", w / 2, 520, 34, 0xFFFFFFFF, Gfx.CENTER);
        m.begin(g);
        m.line(w / 2 - 80, 538, w / 2 + 80, 538, 2, 0x90FFFFFF);
        m.end();
    }

    boolean muteHit(float x, float y) {
        return Math.abs(x - game.width / 2) < 130 && Math.abs(y - 508) < 46;
    }
}
