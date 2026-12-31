package io.github.capsopasme.decay.game;

/**
 * 冰霜蠕虫：从雪底下拱出来的庞然大物，整张画当一块软皮来揉——喘气、扭头、张嘴、砸肚皮都是揉出来的。
 * 吞风：仰头一吸，身后的冰一块块贴着人飞进它嘴里，嘴张着的时候最疼；雪团：吐出来的雪球越滚越大；
 * 冰帘：半空结一片冰棱，得一直贴地滑过去；砸肚：蹦起来连着砸；半血以后起白毛风，天地全白，只剩一双眼睛，看它高低。
 */
final class Grub extends Titan {
    static final int SUCK = 0, BALL = 1, HANG = 2, FLOP = 3, WHITE = 4;
    private static final float U = 36, MID = 196;
    private int count, said;
    private final int[] lanes = new int[5];
    private float beat;
    /** 嘴张多大、头扭多少（正的仰起来）、压扁了几成、身子歪多少、胳膊抬多少、白毛风多浓 */
    private float open, nod, squash, squashV, lean, arms, white;
    private float hop, gulp;
    private boolean up;

    Grub(Skim game) {
        super(game, WORM);
    }

    @Override
    void enter() {
        open = nod = squash = squashV = lean = arms = white = hop = gulp = 0;
        off = homeX() + 40;
        lift = -430;
        up = false;
    }

    @Override
    float homeX() {
        return 565 + 16 * M.sin(age * 0.5f);
    }

    @Override
    float homeY() {
        return MID;
    }

    @Override
    float muzzleX() {
        return -3.6f * U;
    }

    @Override
    float muzzleY() {
        return 7.6f * U - MID;
    }

    @Override
    float girth() {
        return 178;
    }

    @Override
    boolean buried() {
        return lift < 60;
    }

    @Override
    boolean open() {
        return state == FIGHT && act != WHITE;
    }

    @Override
    float soft() {
        return act == SUCK && at >= wind - 0.1f ? 1.6f : act == FLOP && at > wind + (count - 1) * beat + 0.1f ? 1.3f : 1;
    }

    @Override
    float plan() {
        float g = gap();
        int m = angry ? roll(SUCK, BALL, HANG, FLOP, WHITE) : roll(SUCK, BALL, HANG, FLOP);
        queue(m, m == WHITE ? game.rng.below(2) : flip(), 0);
        return m == SUCK ? 0.7f : 0.8f + 0.1f * g;
    }

    @Override
    void begin() {
        beat = gap();
        said = 0;
        switch (act) {
            case SUCK:
                wind = tell(1.35f);
                count = angry ? 4 : 3;
                for (int i = 0; i < count; i++) lanes[i] = i == 0 ? aim : game.rng.next() < 0.7f ? 1 - lanes[i - 1] : lanes[i - 1];
                tail = (count - 1) * beat + 1.0f;
                game.tune.play(Cue.GUST, 0);
                break;
            case BALL:
                wind = tell(1.20f);
                count = angry ? 2 : 1;
                for (int i = 0; i < count; i++) lanes[i] = game.rng.next() < 0.55f ? TALL : LOW;
                aim = lanes[0];
                tail = (count - 1) * (beat + 0.35f) + 1.1f;
                break;
            case HANG: {
                wind = tell(1.45f);
                count = angry ? 2 : 1;
                float half = 0.23f * Math.max(720, game.hero.pace), step = beat + 0.55f;
                for (int i = 0; i < count; i++) {
                    float when = wind + i * step;
                    Peril p = game.peril(Peril.VEIL, game.hero.x + game.hero.pace * when + half, base);
                    if (p == null) break;
                    p.foe = true;
                    p.wind = when - 0.06f;
                    p.k = half;
                    p.last = 1;
                }
                aim = HIGH;
                tail = (count - 1) * step + 0.9f;
                break;
            }
            case FLOP:
                wind = tell(1.30f);
                count = angry ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    lanes[i] = angry && i == count - 1 ? TALL : LOW;
                    Peril p = quake(wind + i * beat, 265, lanes[i] == TALL);
                    if (p != null) p.low = Peril.FROST;
                }
                aim = lanes[0];
                tail = (count - 1) * beat + 1.0f;
                break;
            default:
                wind = tell(1.95f);
                tail = 2.1f;
                up = false;
                game.tune.play(Cue.GUST, 0);
                break;
        }
        warn(aim);
    }

    /** 从身后吸过来的一块冰 */
    private void chunk(int to) {
        Peril p = game.peril(Peril.FIRE, game.hero.x - 500, base + 150);
        if (p == null) return;
        p.foe = true;
        p.note = 1;
        p.k = 1.9f;
        p.last = Peril.ICE;
        p.low = to == LOW ? 32 : 104;
        p.high = Math.max(p.low, 150);
        p.vx = game.hero.pace + 780;
        game.tune.play(Cue.WHOOSH, 0);
    }

    private void spit(int to) {
        Peril p = game.peril(Peril.SNOW, x + muzzleX() - 10, base + 80);
        if (p == null) return;
        p.foe = true;
        p.k = to == TALL ? 112 : 60;
        p.vx = game.hero.pace - 0.62f * Math.min(game.hero.pace, 940);
        p.last = Math.max(0.35f, (p.x - game.hero.x) / Math.max(200, game.hero.pace - p.vx) * 0.85f);
        game.jolt(0.4f, 2);
        game.tune.play(Cue.FIRE, 1);
        for (int i = 0; i < 12; i++) game.motes.emit(Motes.GLOW, p.x, p.y + 40, p.vx + game.rng.range(-420, 80), game.rng.range(-120, 320), game.rng.range(6, 13), 0.7f, 0xFFEAF6FF);
        gulp = 1;
    }

    @Override
    void release() {
        if (act == SUCK) chunk(lanes[0]);
        else if (act == BALL) spit(lanes[0]);
        else if (act == FLOP) land(lanes[0]);
        else if (act == WHITE) game.tune.play(Cue.ROAR, 1 + kind);
    }

    private void land(int to) {
        squashV = to == TALL ? 9.5f : 7;
        hop = 0;
        game.jolt(to == TALL ? 1 : 0.7f, 3);
        game.lens.wave(x - 60, base + 30, 220, to == TALL ? 26 : 16);
        for (int i = 0; i < 18; i++) game.motes.emit(Motes.GLOW, x + game.rng.range(-190, 190), base + 14, game.hero.vx + game.rng.range(-420, 420), game.rng.range(60, 420), game.rng.range(8, 18), 0.8f, 0xFFF0F8FF);
    }

    @Override
    void perform(float dt) {
        float home = homeX();
        switch (act) {
            case SUCK:
                off = M.approach(off, home + 20, 3, dt);
                if (said + 1 < count && at >= (said + 1) * beat) warn(lanes[++said]);
                for (int i = 1; i < count; i++) if (at >= wind + i * beat && at - dt < wind + i * beat) chunk(lanes[i]);
                for (Peril p : game.perils) if (p.live && p.kind == Peril.FIRE && p.last == Peril.ICE && !p.back && p.x > x + muzzleX() - 60) { // 吞下去了
                    p.live = false;
                    gulp = 1;
                    game.tune.play(Cue.HIT, 1);
                    game.motes.burst(Motes.GLOW, p.x, p.y, 10, 420, game.hero.vx, 8, 0.6f, 0xFFFFFFFF, 0xFFA8D8FF);
                }
                break;
            case BALL:
                off = M.approach(off, home + (at < wind ? 30 : -10), 4, dt);
                if (count > 1 && said == 0 && at >= beat + 0.35f) {
                    said = 1;
                    warn(lanes[1]);
                }
                if (count > 1 && at >= wind + beat + 0.35f && at - dt < wind + beat + 0.35f) spit(lanes[1]);
                break;
            case FLOP: { // 一蹦一砸，落地正好在点上
                float last = wind + (count - 1) * beat, due = at < wind ? wind : wind + (float) Math.ceil((at - wind) / beat) * beat, span = at < wind ? 0.62f : 0.70f, u = due <= last + 0.01f ? M.clamp((at - (due - span)) / span, 0, 1) : 0;
                hop = due > last + 0.01f ? 0 : (at < wind ? 250 : 190) * 4 * u * (1 - u);
                off = M.approach(off, home - 60, 2.5f, dt);
                for (int i = 1; i < count; i++) if (at >= wind + i * beat && at - dt < wind + i * beat) land(lanes[i]);
                if (said + 1 < count && at >= (said + 1) * beat) warn(lanes[++said]);
                break;
            }
            case WHITE: { // 躲进白毛风里扑过去；擦身过了，再从前头的雪底下钻出来
                float s = at - wind;
                white = M.approach(white, s < 1.05f ? 1 : 0, s < 0 ? 3.2f : 4, dt);
                if (s < 1.25f) dash();
                else {
                    off = home;
                    lift = -430 + (MID + 430) * M.smooth(1.25f, 2.0f, s);
                    if (!up && lift > -210) burst();
                }
                return;
            }
            default:
                off = M.approach(off, home, 3, dt);
        }
        lift = MID + hop;
    }

    /** 破雪而出 */
    private void burst() {
        up = true;
        game.jolt(1, 3);
        game.lens.wave(x, base + 40, 300, 34);
        game.tune.play(Cue.SHOCK, 0);
        for (int i = 0; i < 46; i++) game.motes.emit(i % 3 == 0 ? Motes.CHIP : Motes.GLOW, x + game.rng.range(-210, 210), base + 10, game.hero.vx + game.rng.range(-380, 380), game.rng.range(260, 1050), game.rng.range(8, 20), 1.1f, i % 3 == 0 ? 0xFFB8DCF8 : 0xFFF4FAFF);
    }

    @Override
    boolean dashing() {
        return act == WHITE;
    }

    @Override
    void follow(float dt) {
        if (state == COME) {
            if (!up && lift > -210) burst();
            open = M.approach(open, t > 1.7f ? 1 : 0.1f, 5, dt);
            nod = M.approach(nod, t > 1.7f ? 0.24f : -0.08f, 4, dt);
        }
        if (act != WHITE) white = M.approach(white, 0, 4, dt);
        if (act != FLOP) hop = M.approach(hop, 0, 10, dt);
        float wantOpen = 0.12f + 0.08f * M.sin(age * 1.7f), wantNod = 0.03f * M.sin(age * 1.1f), wantLean = 0, wantArms = 0.12f * M.sin(age * 2.2f);
        if (act == SUCK) {
            float u = M.smooth(0.15f, wind * 0.8f, at);
            wantOpen = 0.15f + 0.95f * u;
            wantNod = 0.20f * u;
            wantLean = 0.05f * u;
            wantArms = 0.75f * u + 0.12f * M.sin(age * 17) * u;
        } else if (act == BALL) { // 先一鼓腮帮子往后仰，再往前一呕
            float u = M.smooth(0, wind * 0.75f, at), s = at > wind ? M.smooth(wind, wind + 0.10f, at) * M.smooth(wind + 0.55f, wind + 0.18f, at) : 0;
            wantOpen = at < wind - 0.12f ? 0.02f : 1.1f * (at < wind ? 0.7f : s);
            wantNod = at < wind ? 0.24f * u : -0.22f * s;
            wantLean = at < wind ? 0.09f * u : -0.10f * s;
            wantArms = at < wind ? -0.4f * u : 0.7f * s;
        } else if (act == HANG) { // 冲着天上呵一口寒气
            float u = M.smooth(0, 0.35f, at) * M.smooth(wind + 0.2f, wind - 0.2f, at);
            wantOpen = 0.8f * u;
            wantNod = 0.40f * u;
            wantLean = 0.10f * u;
            wantArms = 0.9f * u;
            if (u > 0.5f && game.rng.next() < 0.7f) game.motes.emit(Motes.GLOW, x + muzzleX(), y + muzzleY() + 20, game.hero.vx - 260 + game.rng.range(-120, 120), game.rng.range(420, 760), game.rng.range(8, 18), 0.8f, 0xB0DCF0FF);
        } else if (act == FLOP) {
            wantArms = 0.9f * M.clamp(hop / 120, 0, 1);
            wantOpen = 0.5f;
            wantNod = 0.10f;
        } else if (state == FALL) {
            wantOpen = 0.9f;
            wantNod = 0.30f;
            wantArms = 0.8f;
        }
        open = M.approach(open, wantOpen, act == BALL && at >= wind ? 24 : 7, dt);
        nod = M.approach(nod, wantNod, act == BALL && at >= wind ? 20 : 6, dt);
        lean = M.approach(lean, wantLean, act == BALL && at >= wind ? 18 : 5, dt);
        arms = M.approach(arms, wantArms, 9, dt);
        gulp = M.approach(gulp, 0, 5, dt);
        float want = act == FLOP && at < wind && at < wind - 0.62f ? 0.16f * M.smooth(0.1f, wind - 0.7f, at) : hop > 5 ? -0.07f : 0; // 起跳前往下一蹲，腾空拉长，落地压扁再弹回来
        squashV += (-210 * (squash - want) - 13 * squashV) * dt;
        squash = M.clamp(squash + squashV * dt, -0.22f, 0.34f);
        if (state == FIGHT && white < 0.3f && game.rng.next() < 0.10f + 0.3f * open) game.motes.emit(Motes.GLOW, x + muzzleX(), y + muzzleY(), game.hero.vx - game.rng.range(60, 260), game.rng.range(-30, 60), game.rng.range(6, 14), 0.9f, 0x70DCF0FF);
    }

    // ---------------------------------------------------------------- 模样

    private static float bump(float x, float y, float cx, float cy, float rx, float ry) {
        float dx = (x - cx) / rx, dy = (y - cy) / ry, d = dx * dx + dy * dy;
        return d >= 1 ? 0 : (1 - d) * (1 - d) * (1 + 0.6f * d);
    }

    private static void turn(float[] p, float ox, float oy, float a, float k) {
        if (k <= 0 || Math.abs(a) < 1e-4f) return;
        float c = M.cos(a * k), s = M.sin(a * k), dx = p[0] - ox, dy = p[1] - oy;
        p[0] = ox + c * dx - s * dy;
        p[1] = oy + s * dx + c * dy;
    }

    /** 这张皮上的一点此刻在哪儿。单位是画里的一百个像素，原点在它脚下正中 */
    private final Puppet.Warp skin = q -> warp(q, open, nod, squash, lean, arms, gulp, age);

    static void warp(float[] q, float open, float nod, float squash, float lean, float arms, float gulp, float age) {
        float x = q[0], y = q[1];
        // 四只小手各绕各的肩窝
        turn(q, 0.9f, 5.55f, -0.55f * arms + 0.05f * M.sin(age * 2.6f), bump(x, y, -0.35f, 4.80f, 1.5f, 1.35f));
        turn(q, 1.1f, 3.35f, -0.50f * arms + 0.05f * M.sin(age * 2.6f + 1), bump(x, y, 0.05f, 2.80f, 1.6f, 1.25f));
        turn(q, -3.3f, 5.35f, -0.50f * arms + 0.06f * M.sin(age * 2.6f + 2), bump(x, y, -4.1f, 4.55f, 1.0f, 1.2f));
        turn(q, -3.3f, 3.15f, -0.45f * arms + 0.06f * M.sin(age * 2.6f + 3), bump(x, y, -4.2f, 2.70f, 1.0f, 1.1f));
        // 下巴往下掉、上颚往上掀，嘴里那团黑跟着撑开
        float jaw = bump(x, y, -3.1f, 6.05f, 3.0f, 2.1f), brow = bump(x, y, -2.9f, 9.3f, 3.6f, 2.4f);
        q[1] += -0.95f * open * jaw + 0.42f * open * brow;
        q[0] += -0.30f * open * jaw;
        // 整颗头绕着后颈
        turn(q, 0.6f, 6.6f, -nod, M.smooth(4.6f, 7.2f, y) * M.smooth(5.2f, 1.5f, x));
        // 喘气和咽东西：一圈鼓胀从嘴顺着肚子走下去
        float breath = 0.055f * M.sin(age * 1.9f) * bump(q[0], q[1], -1.4f, 3.0f, 4.4f, 3.6f), down = 7.5f - 6.5f * (1 - gulp), swell = gulp > 0.02f ? 0.16f * gulp * (float) Math.exp(-(y - down) * (y - down) * 0.9f) : 0;
        q[0] += (q[0] + 0.2f) * (breath + swell);
        // 尾巴一拱一拱
        float back = M.smooth(2.0f, 5.2f, x) * M.smooth(4.8f, 2.0f, y);
        q[1] += 0.22f * back * M.sin(age * 2.1f - x * 1.1f) * (y / 3);
        q[0] += 0.16f * back * M.sin(age * 2.1f + 0.8f);
        // 压扁、歪身子
        float k = 1 - squash, wide = 1 + squash * 0.75f;
        q[1] *= k;
        q[0] = q[0] * wide + lean * q[1] * q[1] * 0.105f;
        q[2] = 1 - 0.10f * M.smooth(2.5f, 0, y);
    }

    private final float[] eye = new float[3];
    private static final float[][] EYES = {{-1.65f, 9.20f, 1}, {-1.25f, 8.80f, 0.8f}, {-1.07f, 8.23f, 0.9f}, {-4.40f, 9.15f, 0.8f}};

    @Override
    void draw(Gfx g, View v) {
        float clear = state == FALL ? 1 : act == WHITE && at > wind - 0.3f && at < wind + 1.25f ? 0 : 1 - M.smooth(0.35f, 0.9f, white);
        if (clear <= 0.01f) return;
        float gy = game.road.hill(x), foot = (gy > Road.NONE && state == FIGHT ? M.lerp(base, gy, 0.7f) : base) + lift - MID, sx = v.sx(x, 0), sy = v.sy(foot, 0) + 12;
        g.glow(sx - 30, sy - 210, 330, M.alpha(0xFF1C3458, 0.30f * clear), false);
        if (hop < 120) game.gear.pool(g, v, x - 10, foot - hop + 6, 250, M.alpha(0xFF0A1428, 0.55f * clear));
        Puppet d = game.puppet.begin(g, Puppet.WORM, sx, sy, U);
        d.flash = flash * 0.30f;
        d.rage = fury * 0.25f;
        d.charge = act >= 0 && at < wind ? charge * 0.5f : 0;
        d.alpha = clear;
        d.grid(LordArt.W_BODY, 30, 30, skin);
        float[] ex = new float[4], ey = new float[4];
        for (int i = 0; i < 4; i++) {
            eye[0] = EYES[i][0];
            eye[1] = EYES[i][1];
            skin.bend(eye);
            ex[i] = d.sx(eye[0], eye[1]);
            ey[i] = d.sy(eye[0], eye[1]);
        }
        eye[0] = -3.3f;
        eye[1] = 7.4f;
        skin.bend(eye);
        float mx = d.sx(eye[0], eye[1]), my = d.sy(eye[0], eye[1]);
        d.end();
        float hot = act >= 0 && at < wind ? charge : 0.2f;
        for (int i = 0; i < 4; i++) g.glow(ex[i], ey[i], (13 + 12 * hot) * EYES[i][2], M.alpha(M.mix(0xFF4AE0FF, 0xFFFF5A6A, fury), (0.55f + 0.35f * hot) * clear), true);
        if (act == SUCK && at > 0.2f && at < wind + tail - 0.3f) gale(g, v, mx, my, M.smooth(0.2f, wind * 0.7f, at) * M.smooth(wind + tail - 0.3f, wind + tail - 0.8f, at));
    }

    /** 头后头拖着的身子：一节咬着一节，扭着跟上来，越往后越陷进雪幕里 */
    private void train(Gfx g, float sx, float sy, float k, int pass, float a, float s) {
        final int n = 4;
        float pace = s < 0 ? 2.6f : 9.5f, sway = s < 0 ? 0.28f : 0.62f;
        for (int i = n - 1; i >= 0; i--) {
            float u = i + 1, x = 1.35f + 2.25f * u - 0.16f * u * u, y = 0.15f + sway * Math.min(1, u * 0.6f) * M.sin(age * pace - u * 1.05f), slope = sway * M.cos(age * pace - u * 1.05f) * -0.42f, size = 1.06f - 0.13f * u;
            Puppet d = game.puppet.begin(g, Puppet.WORM, sx, sy, k);
            d.alpha = a;
            float deep = u / n;
            d.flash = pass == 0 ? 1.62f + 0.36f * deep : 0.10f + 1.25f * deep * deep;
            d.charge = pass == 0 ? 0 : 0.5f * a * (1 - deep);
            d.push();
            boolean tip = i == n - 1;
            d.at(x + (tip ? 0.1f : 0), y + (tip ? 0.1f : 0), slope + (tip ? 0.25f : 0), tip ? 1.25f : size, tip ? 1.25f : size);
            d.put(tip ? LordArt.W_TIP : LordArt.W_TAIL, pass == 0 ? 0.16f : 1 - 0.12f * u);
            d.pop();
            d.end();
        }
    }

    /** 一口气把风吸进嘴里：从画面左边一道道收拢过来 */
    private void gale(Gfx g, View v, float mx, float my, float a) {
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 26; i++) {
            float h = M.hash(i * 7 + 1), u = (age * (0.8f + 0.7f * h) + M.hash(i * 3)) % 1, spread = (M.hash(i * 11 + 2) - 0.5f) * 520, px = 0, py = 0;
            for (int k = 0; k <= 5; k++) {
                float w = M.clamp(u + k * 0.035f, 0, 1), e = w * w, x = M.lerp(mx - 900 - 240 * h, mx, w), y = my + spread * (1 - e) + 30 * M.sin(w * 9 + i) * (1 - w);
                if (k > 0) m.line(px, py, x, y, 0.6f + 0.45f * k, 1 + 0.45f * k, M.alpha(0xFFD8F0FF, 0.10f * k * a * M.sin(M.PI * u)), M.alpha(0xFFD8F0FF, 0.12f * k * a * M.sin(M.PI * u)));
                px = x;
                py = y;
            }
        }
        m.end();
        g.lumen(false);
        g.glow(mx, my, 84, M.alpha(0xFF9ADCFF, 0.30f * a * (0.8f + 0.2f * M.sin(age * 23))), true);
    }

    @Override
    void drawNear(Gfx g, View v) {
        if (white < 0.02f) return;
        // 白毛风：越靠右越厚，主角身边留得出人影
        float hx = v.sx(game.hero.x, 0), hy = v.sy(game.hero.y + 60, 0), l = hx - 900, r = hx + 1900;
        Mesh m = game.mesh.begin(g);
        float px = l;
        int pc = 0;
        for (int i = 0; i <= 14; i++) { // 一层比一层厚，边上看不出是从哪儿开始的
            float u = i / 14f, x1 = i == 0 ? l : M.lerp(hx - 260, hx + 620, u), k = M.smooth(0, 1, u);
            int c = i == 0 ? 0x00D4E2F2 : M.alpha(M.mix(0xFFD4E2F2, 0xFFE8F0FA, k), 0.96f * (0.10f * u + 0.90f * k) * white);
            if (i > 0) m.quad(px, -700, x1, -700, x1, 1100, px, 1100, pc, c, c, pc);
            px = x1;
            pc = c;
        }
        m.quad(px, -700, r, -700, r, 1100, px, 1100, pc, pc, pc, pc);
        for (int i = 0; i < 46; i++) { // 横着刮的雪
            float h = M.hash(i * 5 + 1), u = (age * (0.9f + 1.1f * h) + M.hash(i * 3)) % 1, x = M.lerp(r - 300, l, u), y = hy - 560 + 860 * M.hash(i * 9 + 4) + 60 * u, len = 60 + 170 * h;
            m.line(x, y, x + len, y - len * 0.10f, 0.6f, 2.4f + 3 * h, 0x00FFFFFF, M.alpha(0xFFFFFFFF, 0.65f * white));
        }
        m.end();
        // 雪幕后头：先只见一个黑影和几点眼光，高低就是它要扑来的那一层；最后一刻整颗头撞出来
        float gy = game.road.hill(game.hero.x);
        if (gy <= Road.NONE) gy = game.footing;
        float s = at - wind, wx = game.hero.x + (s < 0 ? M.lerp(600, DASH_FROM, M.smooth(-0.45f, 0, s)) + 10 * M.sin(age * 3) : off), wy = gy + (aim == LOW ? 48 : 142) + (s < 0 ? 7 * M.sin(age * 2.3f) : 0), show = M.smooth(0.10f, 0.45f, white) * M.smooth(-560, -260, off), solid = M.smooth(-0.40f, 0.10f, s);
        if (show < 0.02f || act != WHITE) return;
        float sx = v.sx(wx, 0), sy = v.sy(wy, 0), gape = s < 0 ? 0.15f + 0.10f * M.sin(age * 5) : 0.42f + 0.16f * M.sin(age * 15);
        if (solid > 0.02f && off > 0) game.gear.lane(g, v, wx - 80, aim, solid);
        for (int pass = solid < 0.98f ? 0 : 1; pass < (solid > 0.02f ? 2 : 1); pass++) { // 0 雪里的黑影，1 冲出来的真身
            float U1 = aim == LOW ? 34 : 38, seen = show * M.smooth(0.04f, 0.16f, at / wind);
            train(g, sx + 52, sy + 8, U1, pass, pass == 0 ? seen : solid * show, s);
            Puppet d = game.puppet.begin(g, Puppet.WORM, sx + 52, sy + 8, U1);
            d.alpha = solid * show;
            d.outline = pass == 1 && solid > 0.9f ? 3 : 0;
            d.charge = pass == 1 ? 0.9f * solid : 0;
            float dark = 1;
            if (pass == 0) { // 影子是实的，颜色贴着雪：半透明的话，几块拼件叠着的地方会露馅
                dark = 0.16f;
                d.alpha = seen;
                d.flash = 1.62f + 0.6f * M.smooth(0.55f, 0.10f, at / wind);
            }
            d.push();
            d.at(0.35f, -0.75f, 0.10f + gape * 0.3f);
            d.put(LordArt.W_NECK, 0.8f * dark);
            d.pop();
            d.push();
            d.at(-0.95f, -0.35f - gape, 0.05f + 0.2f * gape);
            d.put(LordArt.W_JAW, 0.95f * dark);
            d.pop();
            d.push();
            d.at(0, 0.55f + gape * 0.6f, -0.10f - gape * 0.3f);
            d.put(LordArt.W_HEAD, dark);
            d.pop();
            d.end();
        }
        float stare = show * (0.8f + 0.2f * M.sin(age * 9)) * M.smooth(0.15f, 0.5f, at / wind) * (1 - solid);
        if (stare > 0.02f) for (int i = 0; i < 3; i++) { // 眼睛：一点青白，外头一圈红
            float ex = sx + 52 + (i == 0 ? 2 : i == 1 ? 17 : 24), ey = sy - (i == 0 ? 34 : i == 1 ? 18 : -4);
            g.glow(ex, ey, 34, M.alpha(0xFFFF2A20, 0.60f * stare), false);
            g.glow(ex, ey, i == 0 ? 15 : 12, M.alpha(0xFF3AE4FF, stare), false);
            g.glow(ex, ey, 7, M.alpha(0xFFFFFFFF, stare), false);
        }
        if (s > 0 && off > -200) for (int i = 0; i < 2; i++) game.motes.emit(Motes.GLOW, wx + game.rng.range(0, 120), wy + game.rng.range(-50, 60), game.hero.vx + game.rng.range(-200, 500), game.rng.range(-60, 160), game.rng.range(8, 20), 0.6f, 0xFFF4FAFF);
    }
}
