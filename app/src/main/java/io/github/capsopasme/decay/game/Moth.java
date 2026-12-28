package io.github.capsopasme.decay.game;

/**
 * 月蛾：瓷面、毛领、四片画着眼睛的翅。翅上的眼烧起来就是要扫光；合拢爪子是要放余烬蛾；举过头顶是在唤一轮滚地的月亮；
 * 哪边翅抬起来，风刃就从哪一层来。半血以后翅膀烧成赤金，能把天色吃掉。
 */
final class Moth extends Titan {
    private static final int GAZE = 0, SWARM = 1, MOON = 2, DIVE = 3, GALE = 4, ECLIPSE = 5;
    private static final float U = 52;
    private float beat, spread, tilt, lean, hands, dusk;

    Moth(Skim game) {
        super(game, MOTH);
    }

    @Override
    void enter() {
        spread = 0.5f;
        tilt = lean = hands = dusk = 0;
    }

    @Override
    float homeX() {
        return 700 + 40 * M.sin(age * 0.8f);
    }

    @Override
    float homeY() {
        return 345 + 24 * M.sin(age * 1.5f);
    }

    @Override
    float muzzleX() {
        return -70;
    }

    @Override
    float muzzleY() {
        return 20;
    }

    @Override
    float girth() {
        return 118;
    }

    @Override
    boolean dashing() {
        return act == DIVE;
    }

    @Override
    boolean open() {
        return super.open() && !(act == DIVE && at > wind && off < 200);
    }

    @Override
    float plan() {
        float g = gap();
        int m = angry ? roll(GAZE, SWARM, MOON, DIVE, GALE, ECLIPSE, ECLIPSE) : roll(GAZE, SWARM, MOON, DIVE, GALE);
        switch (m) {
            case GAZE:
                queue(GAZE, flip(), 0);
                if (angry) queue(GAZE, flip(), 0);
                break;
            case SWARM:
            case GALE: {
                int n = angry ? 4 : 3;
                for (int i = 0; i < n; i++) queue(m, flip(), i * g);
                break;
            }
            case MOON:
                queue(MOON, TALL, 0);
                break;
            case ECLIPSE:
                queue(ECLIPSE, LOW, 0);
                queue(GAZE, flip(), 0);
                break;
            default:
                queue(DIVE, flip(), 0);
        }
        return 0.9f;
    }

    @Override
    void begin() {
        switch (act) {
            case GAZE:
                wind = tell(1.40f);
                ray(wind, aim, 0.30f);
                tail = 0.55f;
                break;
            case SWARM:
            case GALE:
                wind = 0.62f;
                tail = 0.12f;
                break;
            case MOON:
                wind = tell(1.45f);
                tail = 1.1f;
                break;
            case ECLIPSE: {
                wind = tell(1.35f);
                int n = 4;
                rain(wind, n, gap(), 0);
                tail = n * gap() - 0.3f;
                break;
            }
            default:
                wind = tell(1.25f);
                tail = 1.45f;
        }
        warn(aim);
    }

    @Override
    void release() {
        if (act == SWARM) shoot(Peril.EMBERMOTH, aim, 1.35f);
        else if (act == GALE) {
            shoot(Peril.CRESCENT, aim, 1.7f);
            game.tune.play(Cue.WHOOSH, 0);
        } else if (act == MOON) {
            Peril p = game.peril(Peril.MOON, x - 80, base + Peril.MOON_R);
            if (p != null) {
                p.vx = -40;
                p.foe = true;
            }
            game.jolt(0.8f, 3);
            game.tune.play(Cue.SHOCK, 0);
        } else if (act == DIVE) game.tune.play(Cue.WHOOSH, 1);
    }

    @Override
    void perform(float dt) {
        if (act == DIVE) {
            dash();
            if (at > wind && aim == LOW) lift += 40 * M.smooth(0.2f, 0.45f, at - wind);
            if (at > wind + 1.40f || off < -900) {
                off = 1500;
                lift = 640;
                act = -1;
            }
            return;
        }
        float dip = act == GAZE ? aim == LOW ? -70 : -20 : act == MOON ? 50 : act == GALE ? aim == LOW ? -50 : 25 : act == ECLIPSE ? 60 : aim == LOW ? -60 : -10;
        off = M.approach(off, homeX() + (act == GAZE ? 40 : 0), 2.4f, dt);
        lift = M.approach(lift, homeY() + dip * (at < wind + 0.3f ? 1 : 0), 4, dt);
    }

    @Override
    void follow(float dt) {
        boolean go = at >= wind;
        float want, lay = 0, hold = 0;
        beat += dt * (act == DIVE ? 7 : act == GALE ? 0 : 3.1f + 1.4f * fury);
        float wave = M.sin(beat);
        if (act == GAZE) want = go ? 0.98f : M.lerp(0.18f, 1.0f, M.smooth(0.18f, 0.55f, at / wind)); // 先一合，再豁然张开
        else if (act == DIVE) {
            want = go ? 0.42f + 0.06f * wave : M.lerp(0.95f, 0.35f, M.smooth(0.5f, 1, at / wind));
            lay = go ? 1 : M.smooth(0.55f, 1, at / wind);
        } else if (act == GALE) want = go ? 0.30f : 0.98f;
        else if (act == MOON || act == ECLIPSE) {
            want = 0.86f + 0.06f * wave;
            hold = M.smooth(0, 0.4f, at / wind);
        } else if (act == SWARM) {
            want = 0.62f + 0.16f * wave;
            hold = -M.smooth(0, 0.5f, at / wind);
        } else want = 0.66f + 0.30f * wave;
        spread = M.approach(spread, want, act == GALE && go ? 26 : 11, dt);
        tilt = M.approach(tilt, act == GALE ? aim == HIGH ? 0.42f : -0.42f : 0, 9, dt);
        lean = M.approach(lean, lay, 9, dt);
        hands = M.approach(hands, hold, 7, dt);
        shade = M.approach(shade, state == FIGHT && (act == ECLIPSE || dusk > 0 && act == GAZE) ? 1 : 0, 3, dt);
        dusk = act == ECLIPSE ? 1 : act < 0 ? 0 : dusk;
        if (game.rng.next() < 0.45f) game.motes.emit(Motes.GLOW, x + game.rng.range(-230, 230), y + game.rng.range(-160, 160), game.hero.vx * 0.86f, game.rng.range(-90, 10), game.rng.range(3, 6), 1.1f, angry ? game.rng.next() < 0.5f ? 0xFFFF9A40 : 0xFFFFE0A0 : game.rng.next() < 0.5f ? 0xFF9CF0D8 : 0xFFFFD890);
    }

    // ---------------------------------------------------------------- 模样

    /** 翅膀弯成什么样：side 1 是画面右边那扇 */
    private float side, open, droop, ripple;
    private final Puppet.Warp warp = p -> {
        float px = p[0], py = p[1], r = M.hypot(px, py), u = r / 6, f = open + 0.55f * u * open * open - 0.12f * M.sin(age * 3 - u * 4), cf = M.cos(f), sf = M.sin(f);
        p[0] = side * (px * cf + 0.10f);
        p[1] = py * (1 - 0.10f * sf) + px * sf * 0.30f + droop * px + ripple * u * M.sin(age * 5.2f - u * 5 + py * 0.3f);
        p[2] = 0.70f + 0.34f * cf - (side < 0 ? 0.04f : 0);
    };

    /** 翅上两只眼在画面哪儿 */
    private final float[] lookX = new float[2], lookY = new float[2], spot = new float[3];

    private void wings(Puppet d, boolean fore) {
        for (int s = -1; s <= 1; s += 2) {
            side = s * (s < 0 ? 0.90f : 1);
            open = M.lerp(1.28f, 0.06f, M.clamp(spread, 0, 1)) * (fore ? 1 : 0.86f);
            droop = tilt * s * -0.5f - 0.35f * lean;
            ripple = 0.13f;
            d.push();
            if (fore) d.at(0.30f * s, 0.90f, 0.05f * s + tilt * 0.35f);
            else d.at(0.22f * s, 0.10f, (-0.34f - 0.55f * lean) * s, 0.90f, 0.86f);
            d.grid(fore ? PuppetArt.M_FORE : PuppetArt.M_HIND, 9, 9, warp);
            if (fore) { // 翅上那只眼跟着翅膀弯到了哪儿
                spot[0] = 3.0f;
                spot[1] = 0.64f;
                warp.bend(spot);
                lookX[(s + 1) / 2] = d.sx(spot[0], spot[1]);
                lookY[(s + 1) / 2] = d.sy(spot[0], spot[1]);
            }
            d.pop();
        }
    }

    private final float[] line = new float[24];

    @Override
    void draw(Gfx g, View v) {
        float c = act >= 0 && at < wind ? charge : charge * 0.6f, melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0);
        g.glow(sx, sy, 520, M.alpha(M.mix(0x8060C8D8, 0x80E05020, fury), 1 - melt), false); // 翅膀是深色的，背后垫一层月光
        Puppet d = game.puppet.begin(g, Puppet.MOTH, sx, sy, U);
        d.charge = act == GAZE ? c : 0.35f * c;
        d.flash = flash * 0.45f;
        d.rage = fury;
        d.melt = melt;
        d.alpha = 1 - M.smooth(0.55f, 1, melt);
        d.at(0, 0, 0.95f * lean + 0.04f * M.sin(age * 1.7f) - 0.05f * c);
        wings(d, false);
        belly(d); // 腹拖在身后，跟着身子摆
        wings(d, true);
        d.put(PuppetArt.M_BODY);
        for (int s = -1; s <= 1; s += 2) claw(d, s);
        d.push();
        d.at(0, 1.95f, 0.06f * tilt + 0.04f * M.sin(age * 2.3f));
        d.put(PuppetArt.M_HEAD);
        float ex = d.sx(-0.17f, 0.55f), ey = d.sy(-0.17f, 0.55f), fx = d.sx(0.17f, 0.55f), fy = d.sy(0.17f, 0.55f);
        d.pop();
        d.end();
        if (melt > 0) return;
        g.glow(ex, ey, 14 + 18 * c, 0xB0FF6A2A, false);
        g.glow(fx, fy, 14 + 18 * c, 0xB0FF6A2A, false);
        if (act == GAZE) for (int i = 0; i < 2; i++) {
            g.glow(lookX[i], lookY[i], 110 * c + 10, M.alpha(0xC0FF7A2A, c), false);
            g.glow(lookX[i], lookY[i], 40 * c, M.alpha(0xFFFFF4D8, c), false);
        }
        if (act == MOON && at < wind) moon(g, sx - 60, sy - 3.9f * U, Peril.MOON_R * M.smooth(0.12f, 0.8f, at / wind), at * 0.8f);
        if (act == DIVE && at < wind) game.gear.lane(g, v, x, aim, at / wind);
    }

    private void moon(Gfx g, float mx, float my, float r, float turn) {
        float fall = M.smooth(0.86f, 1, at / wind);
        game.gear.moon(g, mx - 20 * fall, M.lerp(my, my + 3.9f * U + lift - Peril.MOON_R, fall * fall), r, turn);
    }

    private void belly(Puppet d) {
        float px = 0, py = -0.45f, a = 0.02f - 0.9f * lean, step = d.height(PuppetArt.M_TAIL) / 10;
        for (int i = 0; i < 11; i++) {
            line[i * 2] = px;
            line[i * 2 + 1] = py;
            float u = i / 10f;
            a += (0.08f * M.sin(age * 2.1f - u * 3.4f) + 0.03f) * (0.4f + u);
            px += M.sin(a) * step;
            py -= M.cos(a) * step;
        }
        d.strip(PuppetArt.M_TAIL, line, 11, 0.82f, false, 0.90f);
    }

    /** 一对细长的胳膊：平时垂着，唤月时高举，放蛾时合在胸前 */
    private void claw(Puppet d, int s) {
        float up = Math.max(0, hands), in = Math.max(0, -hands), sx = 0.80f * s, sy = 0.95f;
        float hx = s * M.lerp(1.75f, 0.90f, up) - 0.9f * in - 0.1f + 0.08f * M.sin(age * 2 + s), hy = M.lerp(-1.25f, 3.3f, up) + in * 0.9f + 0.10f * M.sin(age * 2.6f + s * 2);
        d.reach(sx, sy, hx, hy, 1.48f, 1.30f, s);
        float ex = d.ex, ey = d.ey, tx = d.hx, ty = d.hy, shade = s < 0 ? 0.74f : 1;
        d.bone(PuppetArt.M_UARM, sx, sy, ex, ey, shade, s < 0);
        d.bone(PuppetArt.M_FARM, ex, ey, tx, ty, shade, s < 0);
    }
}
