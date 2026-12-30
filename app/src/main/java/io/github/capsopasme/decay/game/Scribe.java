package io.github.capsopasme.decay.game;

/**
 * 摹影书吏：兜帽底下只有一面镜子，一手羽笔一手书。
 * 把你一两秒前的动作照着墨描出来，反着朝你跑；凌空写下“一、二、丨”三种笔画推过来；
 * 翻一页书，前头洇出一片墨湖，只能踩着浮起的书页过去；再有就是弹出带刃的书页（能斩回去）。
 */
final class Scribe extends Titan {
    private static final int ECHO = 0, STROKE = 1, PAGE = 2, LEAF = 3;
    private static final float U = 48;
    /** 执笔那条胳膊的肘，和笔尖相对肘的位置（单位） */
    private static final float ELBOW_X = -2.05f, ELBOW_Y = 0.42f, NIB_X = -1.20f, NIB_Y = -0.62f;
    /** 墨影重演的是几秒前的他 */
    private static final float BEHIND = 1.8f;
    private static final int PAPER = 0xFFEDE6CF, INK = 0xFF0B1517, JADE = 0xFF5AF0C8, PALE = 0xFFF4FFF8;

    private final Trail trail = new Trail();
    private float lastX;

    private int count, said, flung;
    private float beat;
    private final int[] lanes = new int[4];

    private float quill, quillV, reachX, reachY, open, crack, flare;
    /** 笔尖走过的地方（相对身子），拖出一道墨 */
    private static final int NIB = 22;
    private final float[] nibX = new float[NIB], nibY = new float[NIB];
    private int nibAt;

    /** 墨湖上浮起的那张书页 */
    private Road.Slab page;
    private float pageAge;

    Scribe(Skim game) {
        super(game, SCRIBE);
    }

    @Override
    void enter() {
        trail.clear();
        lastX = game.hero.x;
        quill = quillV = reachX = reachY = open = crack = flare = 0;
        page = null;
        count = said = flung = 0;
        for (int i = 0; i < NIB; i++) nibX[i] = nibY[i] = 0;
    }

    @Override
    float homeX() {
        return 590 + 34 * M.sin(age * 0.5f);
    }

    @Override
    float homeY() {
        return 330 + 24 * M.sin(age * 1.05f);
    }

    @Override
    float muzzleX() {
        return (ELBOW_X + NIB_X) * U;
    }

    @Override
    float muzzleY() {
        return (ELBOW_Y + NIB_Y) * U;
    }

    @Override
    float girth() {
        return 108;
    }

    @Override
    void shift(float dx) {
        super.shift(dx);
        trail.shift(dx);
        lastX += dx;
    }

    @Override
    float plan() {
        int m = roll(ECHO, STROKE, PAGE, LEAF);
        queue(m, flip(), 0);
        if (angry && m == ECHO && want < 0) queue(STROKE, flip(), gap());
        return m == PAGE ? 1.5f : 0.9f;
    }

    @Override
    void begin() {
        beat = gap();
        said = flung = 0;
        switch (act) {
            case ECHO: {
                wind = tell(1.50f);
                count = angry ? 2 : 1;
                float rel = Math.min(game.hero.pace, 900) * 0.84f;
                for (int i = 0; i < count; i++) {
                    Peril p = game.peril(Peril.ECHO, game.hero.x + rel * 0.9f, base);
                    if (p == null) break;
                    p.foe = true;
                    p.wind = wind + i * beat;
                    p.seed = rel * 0.9f;
                    p.vx = game.hero.pace - rel;
                    p.drift = game.hero.pace;
                    p.trail = trail;
                    p.delay = BEHIND;
                }
                tail = (count - 1) * beat + 1.0f;
                game.tune.play(Cue.MIRROR, 0);
                break;
            }
            case STROKE: {
                wind = tell(1.47f);
                count = angry ? 3 : 2;
                float rel = Math.min(game.hero.pace, 900) * 0.85f;
                for (int i = 0; i < count; i++) {
                    lanes[i] = i == 0 ? aim : i == 1 ? 1 - aim : angry ? TALL : flip();
                    Peril p = game.peril(Peril.INK, game.hero.x + rel * 0.85f, base);
                    if (p == null) break;
                    p.foe = true;
                    p.wind = wind + i * beat;
                    p.seed = rel * 0.85f;
                    p.vx = game.hero.pace - rel;
                    p.drift = game.hero.pace;
                    boolean low = lanes[i] == LOW, tall = lanes[i] == TALL;
                    p.note = low ? 0 : tall ? 3 : 2;
                    p.low = low || tall ? -40 : 70;
                    p.high = low ? 68 : tall ? 172 : 238;
                    p.k = tall ? 26 : 100; // 笔画要长过粗，才像写出来的字
                }
                tail = (count - 1) * beat + 0.9f;
                game.tune.play(Cue.BOW, 0);
                warn(lanes[0]);
                break;
            }
            case PAGE:
                wind = tell(1.50f);
                lake();
                tail = 1.6f;
                game.tune.play(Cue.MIRROR, 1);
                warn(LOW);
                break;
            default:
                wind = tell(1.25f);
                count = angry ? 4 : 3;
                for (int i = 0; i < count; i++) lanes[i] = i == 0 ? aim : flip();
                tail = (count - 1) * beat + 0.8f;
                game.tune.play(Cue.WIND, 0);
                warn(aim);
                break;
        }
    }

    /** 前头洇出一片墨湖，湖上浮起一张能踩的书页 */
    private void lake() {
        float pace = game.hero.pace, k = M.clamp(pace * 0.36f, 225, 335), cx = game.hero.x + pace * (wind + 0.42f) + k;
        float g = game.road.hill(cx);
        if (g <= Road.NONE) g = game.footing;
        Peril p = game.peril(Peril.POOL, cx, g);
        if (p == null) return;
        p.foe = true;
        p.wind = wind;
        p.k = k;
        p.last = 3.2f;
        float left = game.road.hill(cx - 60), right = game.road.hill(cx + 260), top = Math.max(g, Math.max(left, right)) + 146;
        page = game.road.ledge(Road.ISLE, cx - 60, cx + 260, top, -1);
        pageAge = 0;
        for (int i = 0; i < 4; i++) game.loot(Loot.GLINT, cx - 10 + i * 66, top + 62 + 26 * M.sin(M.PI * i / 3f));
    }

    private void throwPage() {
        if (flung >= count) return;
        Peril p = shoot(Peril.LEAF, lanes[flung], 1.25f);
        if (p != null) p.vx = game.hero.pace - 0.83f * Math.min(game.hero.pace, 940); // 纸刃离得近，飞得稍慢一点，让人看得清
        if (p != null) game.motes.burst(Motes.GLOW, p.x, p.y, 10, 360, game.hero.vx - 160, 8, 0.4f, 0xFF12302C, JADE);
        quillV -= 16;
        flung++;
    }

    @Override
    void release() {
        switch (act) {
            case ECHO:
                game.tune.play(Cue.VOID, 0);
                flare = 1;
                break;
            case STROKE:
                game.tune.play(Cue.WHOOSH, 0);
                quillV += 12;
                break;
            case PAGE:
                quillV -= 20;
                flare = 1;
                game.jolt(0.45f, 2);
                game.tune.play(Cue.BLOOM, 0);
                break;
            default:
                throwPage();
                break;
        }
    }

    @Override
    void perform(float dt) {
        off = M.approach(off, homeX() + (act == PAGE ? 60 : 0), 2.4f, dt);
        lift = M.approach(lift, homeY() + (act == ECHO ? 40 : act == PAGE ? 80 : 0), 2.6f, dt);
        if (act == LEAF) {
            if (at >= wind + flung * beat) throwPage();
            if (said + 1 < count && at >= wind + said * beat + 0.3f) warn(lanes[++said]);
        }
        if (act == STROKE && said + 1 < count && at >= wind + said * beat + 0.2f) warn(lanes[++said]);
    }

    @Override
    void follow(float dt) {
        Runner h = game.hero;
        if (h.x > lastX + 0.01f) { // 时停的时候不记
            float g = game.road.hill(h.x);
            trail.record(dt, h, g > Road.NONE ? g : game.footing, game.body);
        }
        lastX = h.x;
        boolean busy = state == FIGHT && act >= 0;
        crack = M.approach(crack, angry ? 1 : 0, 3, dt);
        flare = M.approach(flare, 0, 2, dt);
        open = M.approach(open, busy && act == PAGE ? 1 : 0, 5, dt);
        // 执笔的手：写字时绕圈，翻页时高高举起再劈下
        float to = 0.08f * M.sin(age * 1.6f), wx = 0, wy = 0.06f * M.sin(age * 2.2f);
        if (busy && act == STROKE && at < wind + (count - 1) * beat) {
            to = 0.42f * M.sin(age * 8.5f) - 0.12f;
            wx = -0.30f + 0.30f * M.cos(age * 6.2f);
            wy = 0.34f * M.sin(age * 9.4f);
        } else if (busy && act == PAGE) {
            to = at < wind ? -0.9f * M.smooth(0, 0.6f, at) : 0.55f;
            wy = at < wind ? 0.6f * M.smooth(0, 0.6f, at) : -0.3f;
        } else if (busy && act == LEAF) {
            to = -0.55f;
        } else if (busy && act == ECHO) {
            to = -0.35f;
            wx = 0.2f;
            wy = 0.4f;
        }
        if (state == FALL) to = 1.2f;
        quillV += (90 * (to - quill) - 13 * quillV) * dt;
        quill += quillV * dt;
        reachX = M.approach(reachX, wx, 9, dt);
        reachY = M.approach(reachY, wy, 9, dt);
        if (page != null) {
            pageAge += dt;
            boolean gone = state != FIGHT || page.seed >= 0 || page.kind != Road.ISLE || page.x1 < h.x - 500;
            if (gone) {
                if (page.seed < 0 && page.kind == Road.ISLE) page.drop = 999;
                page = null;
            }
        }
        if (state == FIGHT && game.rng.next() < 0.16f) game.motes.emit(Motes.GLOW, x + game.rng.range(-110, 110), y - game.rng.range(40, 210), h.vx + game.rng.range(-90, 90), game.rng.range(-120, 20), 6, 1.0f, 0xAA12383A);
        if (state == FALL && t < 1.3f && game.rng.next() < 0.2f) game.motes.burst(Motes.CHIP, x + game.rng.range(-90, 90), y + game.rng.range(-150, 90), 4, 340, h.vx, 9, 0.7f, 0xFF16302C, 0xFF050B0C);
    }

    // ---------------------------------------------------------------- 本人

    @Override
    void draw(Gfx g, View v) {
        float melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0), fade = 1 - M.smooth(0.55f, 1, melt), m2 = melt * melt;
        float come = state == COME ? M.smooth(0.3f, 2.0f, t) : 1, hot = act >= 0 && at < wind ? charge : 0;
        int glow = M.mix(0xFF2AB894, 0xFF7AE8C8, hot);
        g.glow(sx, sy - 20, 420, M.alpha(M.mix(0x70061014, 0x90020608, fury), fade), false);
        g.glow(sx, sy - 40, 260, M.alpha(glow, (0.20f + 0.20f * hot + 0.14f * flare) * fade * come), true);
        script(g, sx, sy - 1.9f * U, fade * come, hot);

        Puppet d = game.puppet.begin(g, Puppet.SCRIBE, sx, sy, U);
        d.flash = flash * 0.4f;
        d.melt = melt * 0.1f; // 他不是烧掉的：先整个洇成墨，再碎成书页
        d.soak = state == FALL ? M.smooth(0.35f, 1.15f, t) : 0;
        d.charge = hot * 0.4f;
        d.alpha = state == FALL ? 1 - M.smooth(0.3f, 0.74f, melt) : come;
        d.at(0, 0, 0.02f * M.sin(age * 0.9f) - 0.2f * melt);

        // 两条长飘带
        final float ph = age;
        for (int i = 0; i < 2; i++) {
            int part = i == 0 ? ChiefArt.S_RIB1 : ChiefArt.S_RIB2;
            final float len = d.height(part), off2 = i * 2.4f;
            d.push();
            d.at(0.5f + i * 0.5f + 1.4f * m2 * (i == 0 ? -1 : 1), 1.05f, 0.34f + 0.3f * i);
            d.grid(part, 4, 10, p -> {
                float low = M.clamp(-p[1] / len, 0, 1);
                p[0] += low * (0.55f * M.sin(ph * 2.4f + off2 - low * 4) + 1.3f * low);
                p[2] = 0.72f;
            });
            d.pop();
        }
        // 托书的手（在后）
        d.push();
        d.at(0.85f, 1.15f, 0.72f + 0.04f * M.sin(age * 1.3f));
        d.at(0, 0, 0, 0.56f, 0.56f);
        d.put(ChiefArt.S_SLEEVE, 0.7f);
        d.pop();
        float bx = 1.62f + 0.5f * m2 * 4, by = 0.04f + 0.55f * open - 2.6f * m2;
        d.push();
        d.at(bx, by, 0.55f + 0.2f * open);
        d.put(ChiefArt.S_PALM, 0.8f);
        d.pop();

        // 下摆
        final float m3 = melt;
        d.push();
        d.at(-0.02f, -0.72f, 0);
        d.grid(ChiefArt.S_SKIRT, 9, 9, p -> {
            float low = Math.max(0, -p[1]) / 3.7f;
            p[0] += low * low * (0.42f * M.sin(ph * 2.0f + p[1] * 1.4f + p[0] * 0.9f) + 0.55f) + m3 * p[0] * low;
            p[1] += low * 0.16f * M.sin(ph * 2.7f + p[0] * 2.3f) + m3 * low * 1.6f;
            p[2] = 1 - 0.08f * low;
        });
        d.pop();
        d.push();
        d.at(0, 1.78f, 0);
        d.put(ChiefArt.S_ROBE);
        d.pop();
        // 兜帽和镜面
        d.push();
        d.at(0.02f - 0.9f * m2, 1.46f - 1.6f * m2, 0.05f * M.sin(age * 1.4f) + 0.12f * hot + 0.9f * m2);
        d.put(crack > 0.5f ? ChiefArt.S_CRACK : ChiefArt.S_HOOD);
        float faceX = d.sx(-0.16f, 0.92f), faceY = d.sy(-0.16f, 0.92f);
        d.pop();

        // 书
        d.push();
        d.at(bx + 0.62f, by + 0.02f, 0.10f - 0.12f * open + 1.4f * m2);
        float k = 0.60f + 0.14f * open;
        d.at(0, 0, 0, k, k);
        d.put(ChiefArt.S_BOOK);
        float bookX = d.sx(0, 1.1f), bookY = d.sy(0, 1.1f);
        for (int i = 0; i < 3; i++) { // 书页自己翻
            float q = (age * (0.7f + 1.8f * open) + i / 3f) % 1;
            d.push();
            d.at(0.1f, 0.55f + 0.7f * M.sin(M.PI * q) * (0.5f + open), 0.9f - 1.8f * q, M.cos(M.PI * q), 1);
            d.put(ChiefArt.S_PAGE, 0.95f, 0.85f * M.sin(M.PI * q));
            d.pop();
        }
        d.pop();

        // 执笔的手（在前）
        float ex = ELBOW_X + reachX, ey = ELBOW_Y + reachY;
        d.push();
        d.at(-0.95f, 1.30f, (float) Math.atan2(ey - 1.30f, ex + 0.95f) + M.PI / 2);
        float armLen = M.hypot(ex + 0.95f, ey - 1.30f) / 4.3f * 1.5f;
        d.at(0, 0, 0, 0.55f, M.clamp(armLen, 0.3f, 0.75f));
        d.put(ChiefArt.S_SLEEVE, 0.95f);
        d.pop();
        d.push();
        d.at(ex - 1.3f * m2, ey - 2.4f * m2, quill + 2.2f * m2);
        d.put(ChiefArt.S_QHAND);
        float nx = d.sx(NIB_X, NIB_Y), ny = d.sy(NIB_X, NIB_Y);
        d.pop();
        d.end();

        // 镜子里的光：抬手的时候亮起来，一道高光扫过去
        float shine = (age * 0.6f) % 1.6f;
        g.glow(faceX, faceY, 22 + 30 * hot, M.alpha(angry ? 0xFFFF7A9A : 0xFFB8FFE8, (0.30f + 0.55f * hot) * fade * come), true);
        if (shine < 1) g.glow(faceX - 16 + 32 * shine, faceY - 10 + 14 * shine, 7, M.alpha(PALE, M.sin(M.PI * shine) * fade * come), true);
        g.glow(bookX, bookY, 40 + 70 * open, M.alpha(glow, (0.24f + 0.4f * open) * fade * come), true);
        nib(g, sx, sy, nx, ny, fade * come, hot);
        flock(g, sx, sy, fade, come);
        if (state == FALL) {
            shatterFace(g, faceX, faceY);
            farewell(g, sx, sy);
        }
    }

    @Override
    void crumble(float px, float py) {
        game.motes.burst(Motes.CHIP, px, py, 10, 520, game.hero.vx, 10, 0.9f, 0xFF16302C, 0xFF050B0C);
        game.motes.burst(Motes.SPARK, px, py, 7, 640, game.hero.vx, 4.4f, 0.7f, PALE, JADE);
    }

    @Override
    void shatter() {
        game.motes.burst(Motes.CHIP, x, y - 40, 30, 940, game.hero.vx, 15, 1.2f, 0xFFE8E0C8, 0xFF9C927C);
        game.motes.burst(Motes.CHIP, x, y - 40, 34, 800, game.hero.vx, 17, 1.2f, 0xFF16302C, 0xFF050B0C);
        game.motes.burst(Motes.SPARK, x, y - 40, 36, 1000, game.hero.vx, 5, 0.9f, PALE, JADE);
    }

    /** 先碎的是那面镜子：青光从裂缝里透出来，镜片往外崩 */
    private void shatterFace(Gfx g, float fx, float fy) {
        float a = M.smooth(0, 0.12f, t) * (1 - M.smooth(0.55f, 1.0f, t));
        if (a <= 0.02f) return;
        g.glow(fx, fy, 40 + 130 * M.smooth(0, 0.6f, t), M.alpha(0xFF8AFFD8, 0.8f * a), true);
        g.glow(fx, fy, 26, M.alpha(PALE, a), true);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 9; i++) { // 透出来的几道光
            float an = M.hash(i * 3 + 1) * M.TAU + 0.22f * t, len = (90 + 190 * M.hash(i + 21)) * M.smooth(0.02f * i, 0.5f + 0.02f * i, t), wide = 0.02f + 0.035f * M.hash(i * 7);
            m.tri(fx, fy, fx + M.cos(an - wide) * len, fy + M.sin(an - wide) * len, fx + M.cos(an + wide) * len, fy + M.sin(an + wide) * len, M.alpha(0xFFB8FFE8, 0.5f * a));
        }
        for (int i = 0; i < 16; i++) { // 镜片
            float an = M.hash(i * 5 + 2) * M.TAU, out = (60 + 240 * M.hash(i * 9)) * t, px = fx + M.cos(an) * out, py = fy + M.sin(an) * out * 0.8f + 260 * t * t;
            float turn = t * (5 + 6 * M.hash(i)) + i, k = 5 + 10 * M.hash(i * 11), flip = M.cos(turn * 1.6f);
            m.tri(px + M.cos(turn) * k, py + M.sin(turn) * k, px + M.cos(turn + 2.3f) * k * flip, py + M.sin(turn + 2.3f) * k * flip, px + M.cos(turn - 2.1f) * k * 0.7f, py + M.sin(turn - 2.1f) * k * 0.7f, M.alpha(flip > 0.4f ? PALE : 0xFF8ADCC4, a));
        }
        m.end();
        g.lumen(false);
    }

    /** 落幕的那个圆：笔按得多重，随着走到哪儿变 */
    private static final float[] ROUND = {0, 0.42f, 0.05f, 1.22f, 0.13f, 1.12f, 0.30f, 0.78f, 0.50f, 0.62f, 0.70f, 0.86f, 0.84f, 0.70f, 0.94f, 0.34f, 1, 0.06f};

    private static float press(float s) {
        for (int i = 2; i < ROUND.length; i += 2)
            if (s <= ROUND[i]) return M.lerp(ROUND[i - 1], ROUND[i + 1], (s - ROUND[i - 2]) / (ROUND[i] - ROUND[i - 2]));
        return ROUND[ROUND.length - 1];
    }

    private final float[] ring = new float[6];

    /** 圆上第 s 处：中心线的点和朝外的方向 */
    private void round(float cx, float cy, float r, float s) {
        float an = 2.05f + s * 5.92f, rr = r * (1 + 0.028f * M.sin(s * 9.4f + 1) + 0.075f * s);
        ring[0] = M.cos(an);
        ring[1] = M.sin(an);
        ring[2] = cx + ring[0] * rr;
        ring[3] = cy + ring[1] * rr * 0.94f;
    }

    private void band(Mesh m, float cx, float cy, float r, float u, float wide, float grow, int color) {
        float px0 = 0, py0 = 0, px1 = 0, py1 = 0;
        for (int i = 0; i <= 80; i++) {
            float s = Math.min(u, i / 80f);
            round(cx, cy, r, s);
            float half = (wide * press(s) + grow) * 0.5f, ax = ring[2] - ring[0] * half, ay = ring[3] - ring[1] * half, bx = ring[2] + ring[0] * half, by = ring[3] + ring[1] * half;
            if (i > 0) m.quad(px0, py0, px1, py1, bx, by, ax, ay, color);
            px0 = ax;
            py0 = ay;
            px1 = bx;
            py1 = by;
            if (s >= u) break;
        }
    }

    /** 散场：墨从身上往外泼，书页打着旋儿往上卷，最后在他站过的地方画一个圆、落一方印 */
    private void farewell(Gfx g, float sx, float sy) {
        float cx = sx, cy = sy - 46, r = 180, wide = 50;
        float u = M.smooth(0.85f, 1.7f, t), gone = 1 - M.smooth(2.02f, 2.29f, t);
        if (u > 0.005f) {
            g.glow(cx, cy, r * 1.75f, M.alpha(0xFF2FB890, 0.34f * u * gone), true);
            g.glow(cx, cy, r * 0.8f, M.alpha(0xFFCFFFF0, 0.16f * u * gone), true);
            Mesh m = game.mesh.begin(g);
            band(m, cx, cy, r, u, wide, 34, M.alpha(JADE, 0.22f * gone));
            band(m, cx, cy, r, u, wide, 11, M.alpha(0xFFD8FFF0, 0.95f * gone));
            band(m, cx, cy, r, u, wide, 0, M.alpha(INK, gone));
            for (int k = 0; k < 6; k++) { // 收笔的飞白：笔毛分了岔
                float off = (k - 2.5f) * 7.4f, from = 0.56f + 0.13f * M.hash(k + 3);
                for (float s = from; s < u - 0.012f; s += 0.022f) {
                    if (M.hash(k * 31 + (int) (s * 100)) < 0.24f) continue;
                    round(cx, cy, r, s);
                    float x0 = ring[2] + ring[0] * off, y0 = ring[3] + ring[1] * off;
                    round(cx, cy, r, s + 0.024f);
                    int c = k % 3 == 1 ? M.alpha(JADE, 0.8f * gone) : M.alpha(INK, 0.95f * gone);
                    m.line(x0, y0, ring[2] + ring[0] * off, ring[3] + ring[1] * off, 3.4f, 3.0f, c, c);
                }
            }
            round(cx, cy, r, 0.035f); // 起笔按下去的墨点
            m.disc(ring[2], ring[3], wide * 0.62f, M.alpha(INK, gone));
            for (int i = 0; i < 12; i++) {
                float s = M.hash(i * 9 + 2) * u, out = (M.hash(i * 5) - 0.35f) * 66;
                round(cx, cy, r, s);
                m.disc(ring[2] + ring[0] * out, ring[3] + ring[1] * out, 1.8f + 4.2f * M.hash(i + 40), M.alpha(i % 4 == 0 ? JADE : INK, gone));
            }
            m.end();
            if (u < 0.99f) {
                round(cx, cy, r, u);
                g.glow(ring[2], ring[3], 40, M.alpha(PALE, 0.9f), true);
            }
        }
        float press = M.smooth(1.74f, 1.86f, t);
        if (press > 0) { // 落款的朱印
            float k = 1.9f - 0.9f * press, a = press * gone, px = cx + r * 0.78f, py = cy + r * 0.80f;
            g.glow(px, py, 70, M.alpha(0xFFFF4030, 0.42f * a), true);
            Mesh m = game.mesh.begin(g);
            m.push();
            m.at(px, py, -0.06f, k, k);
            int red = M.alpha(0xFFC8301E, a), pale = M.alpha(0xFFFFE8D8, a);
            m.quad(-30, -31, 31, -30, 30, 31, -31, 30, red);
            for (int s = -1; s <= 1; s += 2) m.line(-23, s * 23, 23, s * 23, 2.6f, pale);
            for (int s = -1; s <= 1; s += 2) m.line(s * 23, -23, s * 23, 23, 2.6f, pale);
            m.pop();
            m.end();
            g.text("影", px, py + 15 * k, 40 * k, pale, Gfx.CENTER); // 印文
        }

        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 24; i++) { // 墨点四下泼出去，拖着尾巴往下坠
            float a0 = t - 0.45f - 0.55f * M.hash(i * 3);
            if (a0 < 0 || a0 > 1.0f) continue;
            float an = M.hash(i * 7 + 1) * M.TAU, sp = 260 + 420 * M.hash(i * 5 + 2);
            float px = sx + M.cos(an) * sp * a0, py = sy - 40 + M.sin(an) * sp * a0 * 0.8f + 460 * a0 * a0;
            float vx = M.cos(an) * sp, vy = M.sin(an) * sp * 0.8f + 920 * a0, v1 = M.hypot(vx, vy) + 1e-3f;
            float size = (5 + 9 * M.hash(i * 11)) * (1 - M.smooth(0.5f, 1.0f, a0));
            float ux = vx / v1, uy = vy / v1, long_ = size * (3.5f + 3 * M.hash(i + 61));
            m.line(px - ux * long_, py - uy * long_, px, py, 0.6f, size * 1.7f, M.alpha(INK, 0), INK); // 甩出去的墨：拖长的一滴
            m.disc(px, py, size * 0.85f, INK);
            m.disc(px + ux * size * 0.75f - uy * size * 0.3f, py + uy * size * 0.75f + ux * size * 0.3f, size * 0.42f, INK);
            m.line(px - ux * long_ * 0.55f + uy * size * 0.55f, py - uy * long_ * 0.55f - ux * size * 0.55f, px + uy * size * 0.8f, py - ux * size * 0.8f, 0.6f, 2.4f, M.alpha(JADE, 0), M.alpha(JADE, 0.9f));
        }
        for (int i = 0; i < 44; i++) { // 书页：从身上撕下来，打着旋儿往上、往外飘
            float a0 = t - 0.12f - 1.05f * M.hash(i * 13 + 3);
            if (a0 < 0 || a0 > 1.15f) continue;
            float r0 = 30 + 70 * M.hash(i) + 190 * a0 + 70 * a0 * a0, an = M.hash(i * 17) * M.TAU + a0 * (3.6f - 1.4f * M.hash(i * 3));
            float px = sx + M.cos(an) * r0 * 1.2f, py = sy - 30 + 150 * (M.hash(i * 29) - 0.5f) - 90 * a0 - 150 * a0 * a0 + M.sin(an) * r0 * 0.34f;
            float flip = M.cos(a0 * (7 + 4 * M.hash(i * 5)) + i), turn = 0.6f * M.sin(a0 * 4 + i) + an * 0.3f;
            float half = (12 + 10 * M.hash(i * 7)) * (0.7f + 0.3f * M.sin(an)), tall = half * 1.36f, alpha = M.smooth(0, 0.1f, a0) * (1 - M.smooth(0.72f, 1.15f, a0));
            float cs = M.cos(turn), sn = M.sin(turn), wx = cs * half * flip, wy = sn * half * flip, hx = -sn * tall, hy = cs * tall;
            m.quad(px - wx - hx, py - wy - hy, px + wx - hx, py + wy - hy, px + wx + hx, py + wy + hy, px - wx + hx, py - wy + hy, M.alpha(flip > 0 ? 0xFFEDE6CF : 0xFFA8BCAC, alpha));
            for (int k = -1; k <= 1; k++) { // 竖着写的几行字
                float ox = wx * 0.52f * k, oy = wy * 0.52f * k, end = 0.25f + 0.5f * M.hash(i + k + 9);
                m.line(px + ox - hx * 0.68f, py + oy - hy * 0.68f, px + ox + hx * end, py + oy + hy * end, 2.4f, M.alpha(INK, alpha * Math.abs(flip)));
            }
            m.line(px - wx - hx, py - wy - hy, px - wx + hx, py - wy + hy, 1.6f, M.alpha(JADE, alpha * 0.85f));
        }
        m.end();
    }

    /** 脑后一圈慢慢转的经文 */
    private void script(Gfx g, float cx, float cy, float a, float hot) {
        if (a <= 0.02f) return;
        Mesh m = game.mesh.begin(g);
        float turn = age * (0.25f + 1.2f * hot), r = 118 + 14 * hot;
        m.arc(cx, cy, r + 20, 1.6f, 0, M.TAU, false, M.alpha(JADE, 0.30f * a));
        m.arc(cx, cy, r - 22, 1.6f, 0, M.TAU, false, M.alpha(JADE, 0.22f * a));
        for (int i = 0; i < 22; i++) {
            float an = turn + i * M.TAU / 22, c = M.cos(an), s = M.sin(an), lit = 0.35f + 0.65f * M.smooth(0.55f, 1, M.sin(an * 2 - age * 2.2f));
            int col = M.alpha(M.mix(JADE, PALE, lit - 0.35f), a * lit * (0.6f + 0.4f * hot));
            for (int k = 0; k < 3; k++) { // 一个字三笔：横、竖、撇，按序号变
                float h = M.hash(i * 7 + k), o = (k - 1) * 8, len = 5 + 7 * h;
                float px = cx + c * (r + o), py = cy + s * (r + o);
                if ((i + k) % 3 == 0) m.line(px - c * len * 0.6f, py - s * len * 0.6f, px + c * len * 0.6f, py + s * len * 0.6f, 2.2f, col);
                else m.line(px + s * len, py - c * len, px - s * len * h, py + c * len * h, 2.0f, col);
            }
        }
        m.end();
    }

    /** 笔尖拖着的墨 */
    private void nib(Gfx g, float sx, float sy, float nx, float ny, float a, float hot) {
        nibAt = (nibAt + 1) % NIB;
        nibX[nibAt] = nx - sx;
        nibY[nibAt] = ny - sy;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < NIB - 1; i++) {
            int p = (nibAt - i + NIB) % NIB, q = (nibAt - i - 1 + NIB) % NIB;
            if (nibX[q] == 0 && nibY[q] == 0) continue;
            float w = 1 - i / (float) NIB, far = M.hypot(nibX[p] - nibX[q], nibY[p] - nibY[q]);
            if (far < 0.4f || far > 120) continue;
            m.line(sx + nibX[p], sy + nibY[p], sx + nibX[q], sy + nibY[q], 11 * w * a, 11 * (w - 1f / NIB) * a, M.alpha(INK, a), M.alpha(INK, a * w));
            m.line(sx + nibX[p], sy + nibY[p] - 4 * w, sx + nibX[q], sy + nibY[q] - 4 * w, 1.6f, 1.4f, M.alpha(JADE, 0.9f * a * w), M.alpha(JADE, 0.9f * a * w));
        }
        float drip = (age * 1.3f) % 1; // 笔尖滴墨
        m.disc(nx, ny + 70 * drip * drip, 4.5f * (1 - drip), M.alpha(INK, a));
        m.end();
        g.glow(nx, ny, 14 + 26 * hot, M.alpha(JADE, (0.55f + 0.4f * hot) * a), true);
    }

    /** 绕着他飘的散页；出场时从四面聚拢，散场时炸开 */
    private void flock(Gfx g, float sx, float sy, float fade, float come) {
        Puppet d = game.puppet.begin(g, Puppet.SCRIBE, sx, sy, U);
        float melt = melt();
        for (int i = 0; i < 9; i++) {
            float an = age * (0.34f + 0.05f * (i % 3)) + i * M.TAU / 9, spread = 1 + 2.6f * (1 - come) + 2.2f * melt;
            float px = M.cos(an) * (3.4f + 0.7f * M.hash(i)) * spread, py = M.sin(an) * 1.3f * spread - 1.0f + 0.9f * M.sin(age * 1.1f + i * 2);
            float back = M.sin(an), flip = 0.3f + 0.7f * Math.abs(M.cos(age * 2.1f + i * 1.7f));
            d.push();
            d.at(px, py, 0.6f * M.sin(age * 1.3f + i), flip, 1);
            float k = 0.30f + 0.12f * M.hash(i * 3) - 0.07f * back;
            d.at(0, -0.6f, 0, k, k);
            d.put(ChiefArt.S_PAGE, 0.75f - 0.2f * back, (0.75f - 0.3f * back) * fade);
            d.pop();
        }
        d.end();
    }

    // ---------------------------------------------------------------- 路前头的：墨湖、书页台、笔画、墨影

    @Override
    void drawNear(Gfx g, View v) {
        if (angry && state == FIGHT) gloom(g, v);
        for (Peril p : game.perils) if (p.live && p.kind == Peril.POOL) pool(g, v, p);
        if (page != null) platform(g, v);
        for (Peril p : game.perils) {
            if (!p.live) continue;
            if (p.kind == Peril.INK) stroke(g, v, p);
            else if (p.kind == Peril.ECHO) echo(g, v, p);
        }
        if (act == LEAF && at < wind) game.gear.lane(g, v, x - 130, aim, M.smooth(0, wind, at));
    }

    /** 半血以后：天角上洇开两团墨 */
    private void gloom(Gfx g, View v) {
        float a = M.smooth(0.2f, 0.9f, fury);
        for (int i = 0; i < 4; i++) {
            float wx = game.hero.x + (i % 2 == 0 ? -520 : 1540) + 60 * M.sin(age * 0.7f + i), wy = base + (i < 2 ? 800 : 640) + 40 * M.sin(age * 0.9f + i * 2);
            g.glow(v.sx(wx, 0), v.sy(wy, 0), i < 2 ? 560 : 360, M.alpha(0xD0020608, a), false);
        }
    }

    private float ground(float wx) {
        float g = game.road.hill(wx);
        return g > Road.NONE ? g : game.footing;
    }

    private void pool(Gfx g, View v, Peril p) {
        float u = M.clamp(p.age / p.wind, 0, 1), rise = M.smooth(p.wind - 0.16f, p.wind + 0.04f, p.age), sink = p.last > 0 ? M.smooth(p.wind + p.last, p.wind + p.last - 0.4f, p.age) : 1;
        float half = p.k * M.smooth(0, 0.7f, u), lx = p.x - half, rx = p.x + half;
        if (half < 8 || sink <= 0) return;
        final int n = 44;
        float time = game.worldTime;
        g.glow(v.sx(p.x, 0), v.sy(ground(p.x) + 30, 0), half * 0.8f, M.alpha(0xFF12705E, 0.30f * sink), true);
        Mesh m = game.mesh.begin(g);
        float px = 0, pt = 0, pm = 0, pb = 0, pl = 0;
        int black = M.alpha(0xFF020608, sink), deep = M.alpha(0xFF0A1C20, 0.92f * sink), none = 0x00060E12;
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n, wx = M.lerp(lx, rx, q), edge = M.smooth(0, 0.10f, q) * M.smooth(1, 0.90f, q);
            float wave = (9 * M.sin(wx * 0.029f + time * 4.4f) + 6 * M.sin(wx * 0.071f - time * 6.6f) + 3 * M.sin(wx * 0.163f + time * 9)) * rise;
            float x = v.sx(wx, 0), gy = v.sy(ground(wx), 0);
            float top = gy - (4 + (30 + wave) * rise) * edge * sink, mid = gy + 8 * edge * sink, bot = gy + (38 + 34 * M.hash((int) (wx / 23))) * edge * sink, line = top + 13 * edge + 0.35f * wave;
            if (i > 0) { // 上半截漫在路面上头，下半截顺着墙往下淌
                m.quad(px, pt, x, top, x, mid, px, pm, deep, deep, black, black);
                m.quad(px, pm, x, mid, x, bot, px, pb, black, black, none, none);
                int rim = M.alpha(JADE, (0.55f + 0.45f * rise) * sink);
                m.line(px, pt, x, top, 6.5f * edge + 1, 6.5f * edge + 1, rim, rim);
                if (i % 6 != 0) m.line(px, pl, x, line, 2.4f, 2.4f, M.alpha(0xFF2A9A80, 0.8f * sink), M.alpha(0xFF2A9A80, 0.8f * sink));
                if ((i + (int) (time * 7)) % 9 < 3) m.line(px, pt - 1.5f, x, top - 1.5f, 2.6f, 2.6f, M.alpha(PALE, rise * sink), M.alpha(PALE, rise * sink));
            }
            px = x;
            pt = top;
            pm = mid;
            pb = bot;
            pl = line;
        }
        for (int i = 0; i < 14; i++) { // 墙上挂下来的墨滴
            float wx = p.x + (M.hash(i * 7 + 1) - 0.5f) * 1.8f * half, x = v.sx(wx, 0), gy = v.sy(ground(wx), 0);
            float q = (time * 0.55f + M.hash(i * 3)) % 1, len = 26 + 66 * M.hash(i * 5) * q;
            m.line(x, gy + 14, x, gy + 14 + len * sink, 7, 2, black, M.alpha(0xFF020608, 0.75f * sink));
            m.disc(x, gy + 14 + len * sink, 3.6f, black);
        }
        for (int i = 0; i < 9; i++) { // 水面上晃的几道反光
            float q = (M.hash(i * 9) + time * 0.11f) % 1, wx = M.lerp(lx, rx, q), edge = M.smooth(0, 0.12f, q) * M.smooth(1, 0.88f, q);
            float x = v.sx(wx, 0), y = v.sy(ground(wx), 0) - (5 + 14 * M.hash(i * 4)) * rise, w = 10 + 22 * M.hash(i * 2 + 1);
            m.line(x - w, y, x + w, y, 0.3f, 2.6f, 0x005AF0C8, M.alpha(0xFF8AF0D4, 0.7f * edge * rise * sink));
        }
        if (rise < 1) { // 还没漫上来：天上往下滴墨，告诉他这一片是哪儿
            for (int i = 0; i < 26; i++) {
                float q = (time * 1.5f + M.hash(i)) % 1, wx = p.x + (M.hash(i * 5 + 2) - 0.5f) * 2 * p.k, gy = v.sy(ground(wx), 0), x = v.sx(wx, 0), y = gy - 340 * (1 - q * q);
                m.line(x, y - 16, x, y + 22, 1, 9, 0x000B1517, M.alpha(0xFF020608, u));
                m.line(x + 3, y + 2, x + 3, y + 21, 0.5f, 2.5f, 0x005AF0C8, M.alpha(JADE, 0.8f * u));
                if (q > 0.9f) m.arc(x, gy - 8, (q - 0.9f) * 260, 3, -M.PI, 0, false, M.alpha(JADE, (1 - q) * 9 * u));
            }
        } else {
            for (int i = 0; i < 16; i++) { // 溅起来又落回去的墨珠
                float q = (time * 1.25f + M.hash(i * 11)) % 1, from = p.x + (M.hash(i * 13 + 3) - 0.5f) * 1.7f * half;
                float drift = (M.hash(i * 17) - 0.5f) * 90, high = 40 + 90 * M.hash(i * 19), y = v.sy(ground(from), 0) - 24 - high * 4 * q * (1 - q), x = v.sx(from + drift * q, 0), r = (2.5f + 4.5f * M.hash(i * 23)) * (1 - 0.4f * q) * sink;
                float back = Math.max(0, q - 0.09f), tx0 = v.sx(from + drift * back, 0), ty0 = v.sy(ground(from), 0) - 24 - high * 4 * back * (1 - back); // 水滴是拖着尾巴的
                m.line(tx0, ty0, x, y, 0.5f, r * 2, 0x000B1517, black);
                m.disc(x, y, r, black);
                m.disc(x - r * 0.3f, y - r * 0.3f, r * 0.34f, M.alpha(JADE, 0.95f * sink));
            }
            for (int i = 0; i < 6; i++) { // 墨里伸出来抓人的手
                float wx = p.x + (i - 2.5f) / 3.0f * half + 16 * M.sin(i * 2.3f), x0 = v.sx(wx, 0), y0 = v.sy(ground(wx), 0) - 12;
                float tall = (64 + 62 * M.hash(i * 3)) * (0.66f + 0.34f * M.sin(time * 3.1f + i * 1.9f)) * sink, cx = x0, cy = y0;
                for (int k = 1; k <= 8; k++) {
                    float t = k / 8f, nx = x0 + 22 * M.sin(time * 2.8f + i + t * 3.2f) * t, ny = y0 - tall * t;
                    float w0 = 17 * (1 - (k - 1) / 8f) + 3, w1 = 17 * (1 - t) + 3;
                    m.line(cx, cy, nx, ny, w0 + 4, w1 + 4, M.alpha(JADE, 0.9f * sink), M.alpha(JADE, 0.9f * sink));
                    m.line(cx, cy, nx, ny, w0, w1, black, black);
                    cx = nx;
                    cy = ny;
                }
                for (int f = -1; f <= 1; f++) m.line(cx, cy, cx + f * 11 + 5 * M.sin(time * 5 + i + f), cy - 14 + 4 * f * f, 4, 0.5f, black, M.alpha(JADE, sink));
                m.disc(cx, cy, 3.4f, M.alpha(PALE, sink));
            }
        }
        m.end();
    }

    /** 浮着的一张大书页，能踩 */
    private void platform(Gfx g, View v) {
        Road.Slab s = page;
        float up = M.smooth(0.1f, 0.6f, pageAge), x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0), y = v.sy(s.y[0] + s.press - s.drop, 0) + 60 * (1 - up), w = x1 - x0;
        float time = game.worldTime;
        g.glow((x0 + x1) / 2, y + 20, w * 0.55f, M.alpha(JADE, 0.26f * up), true);
        Mesh m = game.mesh.begin(g);
        final int n = 16;
        final float deep = 24, lean = 20; // 页面朝里斜着露出一条，看得见上头的字
        float px = x0, py = y + 7 * M.sin(time * 3);
        int face = M.alpha(PAPER, up), far = M.alpha(0xFFC9BD98, up), side = M.alpha(0xFF9C8F70, up), under = M.alpha(0xFF5F5644, up), ink = M.alpha(INK, 0.85f * up), gold = M.alpha(0xFFE0B66A, up);
        for (int i = 1; i <= n; i++) {
            float q = i / (float) n, x = x0 + w * q, ny = y + 7 * M.sin(time * 3 - q * 4) * (0.35f + M.sin(M.PI * q));
            m.quad(px + lean, py - deep, x + lean, ny - deep, x, ny, px, py, far, far, face, face); // 页面
            m.quad(px, py, x, ny, x, ny + 17, px, py + 17, side, side, under, under); // 一摞页边
            for (int k = 1; k <= 2; k++) m.line(px, py + k * 5.5f, x, ny + k * 5.5f, 1.4f, 1.4f, M.alpha(PAPER, 0.75f * up), M.alpha(PAPER, 0.75f * up));
            m.line(px + lean, py - deep, x + lean, ny - deep, 2.6f, 2.6f, gold, gold);
            m.line(px, py, x, ny, 3.6f, 3.6f, M.alpha(PALE, up), M.alpha(PALE, up));
            for (int row = 1; row <= 3; row++) { // 一行行的字
                if (i == 1 || i == n || M.hash(i * 7 + row * 31) < 0.22f) continue;
                float f = row / 4f, ax = px + lean * f, ay = py - deep * f, bx2 = x + lean * f, by2 = ny - deep * f, long2 = 0.45f + 0.45f * M.hash(i * 3 + row);
                m.line(ax + 3, ay, M.lerp(ax, bx2, long2) + 3, M.lerp(ay, by2, long2), 2.6f, 2.0f, ink, ink);
            }
            px = x;
            py = ny;
        }
        float lift = 10 + 5 * M.sin(time * 4.2f); // 右下角卷起来
        m.tri(px - 46, py, px + lean, py - deep, px + lean + 16, py - deep - lift, far);
        m.tri(px - 46, py, px + 10, py - 5 - lift * 0.5f, px + lean + 16, py - deep - lift, M.alpha(PALE, up));
        for (int i = 0; i < 9; i++) { // 页底垂着的墨穗
            float q = (i + 0.5f) / 9, x = x0 + w * q, drop = 16 + 40 * M.hash(i * 7) * (0.6f + 0.4f * M.sin(time * 2.3f + i)), sway = 6 * M.sin(time * 1.9f + i * 1.3f);
            m.line(x, y + 16, x + sway, y + 16 + drop, 6, 1, M.alpha(INK, 0.9f * up), M.alpha(INK, 0.4f * up));
            m.disc(x + sway, y + 18 + drop, 2.8f, M.alpha(JADE, up));
        }
        for (int i = 0; i < 10; i++) { // 四下飘着的光点
            float q = (time * 0.35f + M.hash(i * 5)) % 1, x = x0 + w * M.hash(i * 9 + 4), gy = y + 40 - 90 * q;
            m.disc(x + 10 * M.sin(q * 6 + i), gy, 2.4f * (1 - q), M.alpha(JADE, (1 - q) * up));
        }
        m.end();
    }

    private static final int SEG = 36;
    /** 沿笔的中线和两边 */
    private final float[] bx = new float[SEG + 1], by = new float[SEG + 1], ux = new float[SEG + 1], uy = new float[SEG + 1], lx = new float[SEG + 1], ly = new float[SEG + 1], bw = new float[SEG + 1];
    /** 横（蚕头雁尾）和竖（悬针）的粗细：走到几成处、上（左）边多宽、下（右）边多宽 */
    private static final float[] HENG = {0, 0.30f, 0.42f, 0.05f, 0.82f, 0.86f, 0.11f, 0.98f, 0.90f, 0.22f, 0.74f, 0.74f, 0.45f, 0.56f, 0.66f, 0.66f, 0.62f, 0.76f, 0.80f, 0.74f, 1.18f, 0.89f, 0.82f, 1.50f, 0.96f, 0.36f, 0.66f, 1, 0.02f, 0.02f};
    private static final float[] SHU = {0, 0.75f, 0.60f, 0.06f, 1.35f, 1.05f, 0.17f, 0.96f, 0.86f, 0.42f, 0.82f, 0.76f, 0.72f, 0.64f, 0.58f, 0.90f, 0.30f, 0.28f, 1, 0.02f, 0.02f};

    private static float along(float[] t, float s, int side) {
        int i = 3;
        while (i < t.length - 3 && t[i] < s) i += 3;
        return M.lerp(t[i - 3 + side], t[i + side], M.clamp((s - t[i - 3]) / (t[i] - t[i - 3]), 0, 1));
    }

    /** 一笔：从 (ax,ay) 到 (cx,cy)，写到 u 处为止。毛笔的样子：斜着顿下去起笔、行笔细、收笔重按再挑锋，边上毛糙，里头飞白，四下溅墨 */
    private void brush(Gfx g, float ax, float ay, float cx, float cy, float wide, float u, float a, int seed, boolean upright) {
        if (u <= 0.02f) return;
        float dx = cx - ax, dy = cy - ay, d = M.hypot(dx, dy) + 1e-3f, tx = dx / d, ty = dy / d, nx = -ty, ny = tx;
        float[] shape = upright ? SHU : HENG;
        int top = Math.max(1, (int) (SEG * u + 0.999f));
        for (int i = 0; i <= top; i++) {
            float s = Math.min(u, i / (float) SEG), bow = M.sin(M.PI * s) * wide * (upright ? 0.16f : 0.42f), flick = upright ? 0 : M.smooth(0.84f, 1, s) * wide * 1.25f;
            bx[i] = ax + dx * s - nx * (bow + flick);
            by[i] = ay + dy * s - ny * (bow + flick);
            float up = along(shape, s, 1) * wide * (1 + 0.16f * (M.hash(seed + i * 3) - 0.5f)), dn = along(shape, s, 2) * wide * (1 + 0.22f * (M.hash(seed + i * 5 + 1) - 0.5f));
            float cut = M.smooth(0.16f, 0, s) * wide * 0.55f; // 起笔那一刀是斜的
            ux[i] = bx[i] - nx * up + tx * cut;
            uy[i] = by[i] - ny * up + ty * cut;
            lx[i] = bx[i] + nx * dn - tx * cut * 0.5f;
            ly[i] = by[i] + ny * dn - ty * cut * 0.5f;
            bw[i] = (up + dn) * 0.5f;
        }
        for (int i = 0; i <= 3; i++) { // 整笔后头一层淡淡的光，黑墨在暗处才立得住
            float q = u * i / 3f;
            g.glow(ax + dx * q, ay + dy * q, wide * 3.4f, M.alpha(0xFF2AC8A0, 0.22f * a), true);
        }
        Mesh m = game.mesh.begin(g);
        float halo = wide * 0.72f;
        int lit = M.alpha(0xFFB8FFE4, 0.82f * a), none = 0x005AF0C8, ink = M.alpha(INK, a);
        for (int i = 0; i < top; i++) { // 先是洇开的一圈亮边
            float o0 = halo * (0.5f + 0.5f * Math.min(1, bw[i] / wide)), o1 = halo * (0.5f + 0.5f * Math.min(1, bw[i + 1] / wide));
            m.quad(ux[i], uy[i], ux[i + 1], uy[i + 1], ux[i + 1] - nx * o1, uy[i + 1] - ny * o1, ux[i] - nx * o0, uy[i] - ny * o0, lit, lit, none, none);
            m.quad(lx[i], ly[i], lx[i + 1], ly[i + 1], lx[i + 1] + nx * o1, ly[i + 1] + ny * o1, lx[i] + nx * o0, ly[i] + ny * o0, lit, lit, none, none);
        }
        for (int i = 0; i < top; i++) m.quad(ux[i], uy[i], ux[i + 1], uy[i + 1], lx[i + 1], ly[i + 1], lx[i], ly[i], ink);
        m.tri(ux[0], uy[0], lx[0], ly[0], ax - tx * wide * 0.5f - nx * wide * 0.45f, ay - ty * wide * 0.5f - ny * wide * 0.45f, ink); // 藏不住的笔尖
        for (int i = 1; i < top - 1; i++) { // 毛边上支出来的几根
            if (M.hash(seed + i * 29) < 0.6f) continue;
            boolean over = M.hash(seed + i * 31) < 0.5f;
            float ex = over ? ux[i] : lx[i], ey = over ? uy[i] : ly[i], side = over ? -1 : 1, far = wide * (0.2f + 0.45f * M.hash(seed + i * 37));
            m.tri(ex - tx * 5, ey - ty * 5, ex + tx * 5, ey + ty * 5, ex + nx * side * far * 0.45f + tx * far, ey + ny * side * far * 0.45f + ty * far, ink);
        }
        for (int k = 0; k < 6; k++) { // 飞白：笔里头漏出来的丝
            float off = -0.72f + k * 0.29f, from = 0.30f + 0.34f * M.hash(seed + k * 7), to = 0.62f + 0.36f * M.hash(seed + k * 9 + 2);
            for (int i = (int) (SEG * from); i < Math.min(top, (int) (SEG * to)); i++) {
                float w0 = 2.4f * M.sin(M.PI * M.clamp((i / (float) SEG - from) / Math.max(0.05f, to - from), 0, 1)) + 0.4f;
                m.line(bx[i] + nx * bw[i] * off, by[i] + ny * bw[i] * off, bx[i + 1] + nx * bw[i + 1] * off, by[i + 1] + ny * bw[i + 1] * off, w0, w0, M.alpha(0xFF7ADCC0, 0.55f * a), M.alpha(0xFF7ADCC0, 0.55f * a));
            }
        }
        if (u >= 1) for (int k = 0; k < 5; k++) { // 收笔甩出去的散锋
            float off = (k - 2) * 0.30f * wide, long_ = wide * (0.7f + 1.5f * M.hash(seed + k * 41)), from = SEG * 0.93f;
            int j = (int) from;
            float x0 = bx[j] + nx * off, y0 = by[j] + ny * off, x1 = bx[top] + tx * long_ + nx * off * 1.5f, y1 = by[top] + ty * long_ + ny * off * 1.5f - (upright ? 0 : wide * 0.5f);
            m.line(x0, y0, x1, y1, 6 - Math.abs(k - 2), 0.4f, ink, M.alpha(INK, 0.5f * a));
        }
        for (int i = 0; i < 14; i++) { // 溅出来的墨点，拖着小尾巴
            int j = (int) (M.hash(seed + i * 11) * top);
            float side = i % 2 == 0 ? 1 : -1, far = wide * (1.5f + 1.5f * M.hash(seed + i * 13)), r = 1.4f + 3.6f * M.hash(seed + i * 17) * M.hash(seed + i * 19);
            float px = bx[j] + nx * far * side + tx * far * 0.5f, py = by[j] + ny * far * side + ty * far * 0.5f;
            m.disc(px, py, r, ink);
            m.line(px, py, px - (tx * 1.6f + nx * side * 0.6f) * r * 2.4f, py - (ty * 1.6f + ny * side * 0.6f) * r * 2.4f, r * 1.7f, 0.2f, ink, M.alpha(INK, 0.2f * a)); // 顺着笔势甩出去
        }
        if (u < 1) m.disc(bx[top], by[top], 6, M.alpha(PALE, a));
        m.end();
        if (u < 1) g.glow(bx[top], by[top], wide * 2.6f, M.alpha(JADE, 0.8f * a), true);
    }

    private void stroke(Gfx g, View v, Peril p) {
        float shown = p.age - (p.wind - 0.80f);
        if (shown < 0) return;
        float u = M.clamp(shown / 0.55f, 0, 1), gy = ground(p.x), near = M.clamp(1 - (p.x - game.hero.x - 80) / 700, 0, 1);
        int seed = (int) (p.seed * 3) + p.note * 101;
        float k = p.k + 14; // 笔锋比碰得着的那段略长一点
        if (p.note == 0) { // 一：贴地的一横，跳
            brush(g, v.sx(p.x - k, 0), v.sy(gy + 26, 0), v.sx(p.x + k, 0), v.sy(gy + 40, 0), 21, u, 1, seed, false);
        } else if (p.note == 2) { // 二：高处两横，滑
            brush(g, v.sx(p.x - k * 0.82f, 0), v.sy(gy + 192, 0), v.sx(p.x + k * 0.74f, 0), v.sy(gy + 210, 0), 17, M.clamp(u * 2, 0, 1), 1, seed, false);
            brush(g, v.sx(p.x - k, 0), v.sy(gy + 104, 0), v.sx(p.x + k, 0), v.sy(gy + 119, 0), 22, M.clamp(u * 2 - 1, 0, 1), 1, seed + 40, false);
        } else { // 丨：从上劈到地的一竖，早点跳
            brush(g, v.sx(p.x + 7, 0), v.sy(gy + 182, 0), v.sx(p.x - 4, 0), v.sy(gy - 16, 0), 22, u, 1, seed, true);
        }
        if (u >= 1 && near > 0) { // 快到跟前了，笔画亮一下
            g.glow(v.sx(p.x, 0), v.sy(gy + (p.low + p.high) / 2, 0), 70 + p.k, M.alpha(p.note == 2 ? 0xFFFF5A9A : 0xFFFF9A50, 0.34f * near), true);
        }
    }

    /** 把描下来的那个身形翻过来画一遍 */
    private void echoed(Gfx g, View v, HeroBody.Ghost gh, float age, int tint, float dx, float dy) {
        gh.age = age;
        gh.tint = tint;
        g.save();
        g.affine(-1, 0, 0, 1, dx, dy);
        game.body.drawGhost(g, v, gh, 1);
        g.restore();
    }

    /** 墨影：照着 1.8 秒前的他描的，左右翻过来朝他跑 */
    private void echo(Gfx g, View v, Peril p) {
        float then = trail.now - p.delay, a = M.smooth(p.wind - 1.25f, p.wind - 0.6f, p.age);
        int i = trail.frame(then);
        if (a <= 0 || i < 0) return;
        float gy = ground(p.x), h = trail.height(then), tall = trail.tall(then);
        float ox = v.sx(trail.frameX(i), 0), oy = v.sy(trail.frameGround(i), 0), ex = v.sx(p.x, 0), ey = v.sy(gy, 0), cy = v.sy(gy + h + tall / 2, 0);
        g.glow(ex, cy, 120, M.alpha(0xFF2AD8A8, 0.42f * a), true);
        g.glow(ex, cy, 92, M.alpha(0xFFE8F4D8, 0.20f * a), true);
        HeroBody.Ghost gh = trail.look[i];
        gh.life = 1;
        gh.ink = 1; // 墨黑的身子，边上一圈青光
        for (int k = 2; k >= 1; k--) echoed(g, v, gh, 0.02f + 0.26f * k, M.alpha(0xFFFFFFFF, a * 0.40f / k), ex + ox + 40 * k, ey - oy); // 身后两道淡墨
        gh.ink = 2; // 先朝四面错开画几遍纯青的，再把墨身压上去：黑影子在夜里也有一圈描边
        for (int k = 0; k < 4; k++) echoed(g, v, gh, 0.02f, M.alpha(angry ? 0xFFFF9CC0 : 0xFFFFFFFF, a * a * a * 0.9f), ex + ox + (k == 0 ? -4 : k == 1 ? 4 : 0), ey - oy + (k == 2 ? -4 : k == 3 ? 4 : 0));
        gh.ink = 1;
        echoed(g, v, gh, 0.02f, M.alpha(0xFFFFFFFF, a), ex + ox, ey - oy);
        gh.ink = 0;
        Mesh m = game.mesh.begin(g);
        for (int k = 0; k < 8; k++) { // 身后甩着墨点
            float q = (game.worldTime * 2.2f + k / 8f) % 1;
            m.disc(ex + 22 + 100 * q, cy + (M.hash(k * 3) - 0.5f) * tall * 0.9f + 20 * q * q, 6 * (1 - q) * a + 1, M.alpha(INK, a * (1 - q)));
        }
        m.line(ex - 24, ey + 4, ex + 70, ey + 4, 5, 1, M.alpha(JADE, 0.55f * a), 0x005AF0C8); // 脚下一道墨痕
        m.end();
        g.glow(ex - 8, v.sy(gy + h + tall - 16, 0), 12, M.alpha(angry ? 0xFFFF7A9A : PALE, a), true);
    }
}
