package io.github.capsopasme.decay.game;

/**
 * 天环：一张戴冠的石面，一对断手，背后一圈立着的刃。看手就知道它要干什么——
 * 手掌平着收到右边是要横扫；攥成拳举高是要砸；两只手在左右张开是要合掌，得翻到上头去；屈指是要弹；刃一片片离了环，就往天上看。
 * 半血以后闭着的眼睛会睁开。
 */
final class Colossus extends Titan {
    private static final int PALM = 0, FIST = 1, CLAP = 2, FLICK = 3, RAIN = 4, GAZE = 5, TWIN = 6;
    private static final float U = 47, HU = 48;
    static final float[] CALM = Doll.skin(0x3A3244, 0xDCD0C4, 0x4E2C10, 0xFFCB66, 0x0E0C1A, 0x3C3654, 0xB4A2F0, 0xFF6E24),
            RAGE = Doll.skin(0x2A1C2C, 0xC89A8C, 0x5A2A0C, 0xFFD070, 0x160A14, 0x5A2A30, 0xFFA080, 0xFFA838);
    private final float[] skin = new float[24];
    private static final int BLADES = 12;
    private float turn, eyes, loose;

    /** 两只手：0 近的（画面右）、1 远的（画面左）；离主角多远、离地多高、转了多少、什么手势 */
    private final float[] px = new float[2], py = new float[2], pr = new float[2], glow = new float[2];
    private final int[] sign = new int[2];
    private final float[] swap = new float[2];
    private static final int OPEN = Limb.C_PALM, BALL = Limb.C_FIST, POINT = Limb.C_FLICK, HOLD = Limb.C_GRASP;

    Colossus(Skim game) {
        super(game, RING);
    }

    @Override
    void enter() {
        turn = eyes = loose = 0;
        for (int i = 0; i < 2; i++) {
            px[i] = 1500 + 200 * i;
            py[i] = 700;
            pr[i] = 0;
            sign[i] = HOLD;
            glow[i] = 0;
            swap[i] = 1;
        }
    }

    @Override
    float homeX() {
        return 730 + 26 * M.sin(age * 0.7f);
    }

    @Override
    float homeY() {
        return 345 + 20 * M.sin(age * 1.2f);
    }

    @Override
    float muzzleX() {
        return act == FLICK ? px[1] - off - 60 : -86;
    }

    @Override
    float muzzleY() {
        return act == FLICK ? py[1] - lift + 60 : 4;
    }

    @Override
    float girth() {
        return 138;
    }

    @Override
    float plan() {
        float g = gap();
        int m = angry ? roll(PALM, FIST, CLAP, FLICK, RAIN, GAZE, TWIN) : roll(PALM, FIST, CLAP, FLICK, RAIN);
        switch (m) {
            case PALM:
                queue(PALM, flip(), 0);
                queue(PALM, flip(), 0);
                break;
            case FLICK: {
                int n = angry ? 4 : 3;
                for (int i = 0; i < n; i++) queue(FLICK, flip(), i * g);
                break;
            }
            case GAZE:
                queue(GAZE, flip(), 0);
                queue(PALM, flip(), 0);
                break;
            default:
                queue(m, m == CLAP || m == TWIN ? TALL : LOW, 0);
        }
        return 0.9f;
    }

    /** 这一扫是哪只手 */
    private int hand;

    @Override
    void begin() {
        switch (act) {
            case PALM:
                hand ^= 1;
                wind = tell(1.25f);
                swing(wind, aim);
                tail = 0.45f;
                break;
            case FIST:
                wind = tell(1.30f);
                quake(wind, 300, false);
                tail = 0.55f;
                break;
            case TWIN:
                wind = tell(1.45f);
                quake(wind, 320, true);
                tail = 0.6f;
                break;
            case CLAP:
                wind = tell(1.45f);
                swing(wind, TALL);
                tail = 0.55f;
                break;
            case FLICK:
                wind = 0.62f;
                tail = 0.12f;
                break;
            case RAIN: {
                int n = angry ? 4 : 3;
                wind = tell(1.40f);
                rain(wind, n, gap(), 1);
                tail = n * gap() - 0.2f;
                break;
            }
            default:
                wind = tell(1.40f);
                ray(wind, aim, 0.32f);
                tail = 0.55f;
        }
        warn(aim);
    }

    @Override
    void release() {
        if (act == FLICK) shoot(Peril.CHAKRAM, aim, 1.5f);
        else if (act == PALM) {
            game.tune.play(Cue.SLASH, 3);
            game.jolt(0.5f, 2);
        } else if (act == CLAP) {
            game.tune.play(Cue.SHOCK, 0);
            game.jolt(0.9f, 3);
            game.lens.wave(game.hero.x, base + 150, 240, 26);
            game.motes.ring(game.hero.x, base + 150, 420, 0.4f, 20, game.hero.vx, 0xFFFFC890);
            game.motes.burst(Motes.SPARK, game.hero.x, base + 150, 26, 900, game.hero.vx, 5, 0.5f, 0xFFFFB060, 0xFFFFF0D0);
        }
    }

    @Override
    void perform(float dt) {
        off = M.approach(off, homeX() + (act == CLAP || act == TWIN ? 60 : 0), 2.4f, dt);
        lift = M.approach(lift, homeY() + (act == FIST || act == TWIN ? 30 * (at < wind ? 1 : -1) : act == GAZE && aim == LOW ? -60 : 0), 4, dt);
    }

    private void hand(int i, float x, float y, float r, int s, float hot, float rate, float dt) {
        px[i] = M.approach(px[i], x, rate, dt);
        py[i] = M.approach(py[i], y, rate, dt);
        pr[i] = M.approach(pr[i], r, rate, dt);
        glow[i] = M.approach(glow[i], hot, 9, dt);
        swap[i] = Math.min(1, swap[i] + dt * 7);
        if (sign[i] != s) {
            sign[i] = s;
            swap[i] = 0;
        }
    }

    @Override
    void follow(float dt) {
        turn += dt * (0.35f + 0.9f * charge + 0.4f * fury);
        eyes = M.approach(eyes, act == GAZE ? 1 : 0.55f * fury, 6, dt);
        loose = M.approach(loose, act == RAIN && at < wind + tail - 0.6f ? 1 : 0, 3, dt);
        float u = act >= 0 ? at / wind : 0, s = at - wind, bob = 14 * M.sin(age * 1.6f);
        boolean go = act >= 0 && s >= 0;
        for (int i = 0; i < 2; i++) { // 平时悬在脸两边
            float hx = off + (i == 0 ? 205 : -250), hy = lift - 130 + (i == 0 ? bob : -bob) - 10, hr = i == 0 ? -0.12f : 0.18f;
            int sg = HOLD;
            float hot = 0, rate = 4.5f;
            if (act == PALM && i == hand % 2) {
                sg = OPEN;
                float y = aim == LOW ? 58 : 152;
                hot = M.clamp(u, 0, 1);
                hr = M.PI / 2;
                if (s < -0.16f) {
                    hx = 800 + 70 * M.smooth(0.55f, 0.9f, u);
                    hy = y + 8 * M.sin(age * 11);
                    rate = 7;
                } else { // 一把抡过去
                    float q = M.clamp((s + 0.16f) / 0.34f, 0, 1);
                    px[i] = M.lerp(870, -520, q);
                    hx = px[i];
                    hy = y;
                    rate = 30;
                    if (s > 0.25f) hot = 0;
                }
            } else if (act == FIST && i == 0 || act == TWIN) {
                sg = BALL;
                hot = M.clamp(u, 0, 1);
                float land = (act == TWIN ? 330 : 310) + (act == TWIN ? i == 0 ? 70 : -60 : 0);
                hr = M.PI; // 拳面朝下
                if (!go) {
                    hx = land + 30;
                    hy = 520 + 40 * M.smooth(0.6f, 0.92f, u) + 5 * M.sin(age * 40) * M.smooth(0.7f, 1, u);
                    rate = 6;
                    if (s > -0.10f) {
                        float q = (s + 0.10f) / 0.10f;
                        py[i] = M.lerp(560, 96, q * q);
                        px[i] = land;
                        hy = py[i];
                        rate = 40;
                    }
                } else {
                    hx = land;
                    hy = 92;
                    rate = 26;
                }
            } else if (act == CLAP) {
                sg = OPEN;
                hot = M.clamp(u, 0, 1);
                hr = i == 0 ? 0.10f : -0.10f;
                float side = i == 0 ? 1 : -1;
                if (s < -0.12f) {
                    hx = i == 0 ? 520 + 60 * M.smooth(0.6f, 0.9f, u) : -330 - 50 * M.smooth(0.6f, 0.9f, u);
                    hy = 78 + 6 * M.sin(age * 9 + i * 2);
                    rate = 6;
                } else {
                    float q = M.clamp((s + 0.12f) / 0.12f, 0, 1);
                    px[i] = M.lerp(i == 0 ? 580 : -380, 62 * side, q * q);
                    hx = 62 * side + (go ? 40 * side * M.smooth(0.1f, 0.5f, s) : 0);
                    hy = 78;
                    rate = 26;
                }
            } else if (act == FLICK && i == 1) {
                sg = u < 0.82f ? POINT : OPEN;
                hx = 520 + 26 * M.smooth(0.3f, 0.8f, u) - (go ? 60 : 0);
                hy = aim == LOW ? 70 : 170;
                hr = 0.95f;
                hot = M.clamp(u, 0, 1);
                rate = 9;
            } else if (act == RAIN) {
                sg = OPEN;
                hy = lift + 90 + 10 * bob * 0.1f;
                hx = off + (i == 0 ? 260 : -290);
                hr = i == 0 ? -0.45f : 0.45f;
                hot = 0.6f;
            } else if (act == GAZE) {
                hx = off + (i == 0 ? 230 : -270);
                hy = lift - 60;
                hr = i == 0 ? -0.35f : 0.35f;
                sg = OPEN;
            }
            hand(i, hx, hy, hr, sg, hot, rate, dt);
        }
    }

    // ---------------------------------------------------------------- 模样

    private void paw(Gfx g, View v, int i, float melt) {
        float sx = v.sx(game.hero.x + px[i], 0), sy = v.sy(base + py[i], 0), c = glow[i], pop = 1 + 0.10f * M.sin(M.PI * swap[i]);
        g.glow(sx, sy, 150, M.alpha(0x90FF6A22, c), false);
        Doll d = game.doll.begin(g, sx, sy, HU, game.worldTime, skin);
        d.charge = c;
        d.flash = flash * 0.3f;
        d.melt = melt;
        d.at(0, 0, pr[i], (i == 0 ? 1 : -1) * pop, pop);
        d.at(0, -0.95f, 0); // 绕着掌心转
        d.put(sign[i], i == 0 ? 1 : 0.9f);
        d.end();
    }

    private void halo(Doll d, float c, boolean back) {
        for (int i = 0; i < 12; i++) { // 一段段拼起来的环
            float a = turn * 0.5f + i * M.TAU / 12;
            if (M.sin(a) < 0 == back) continue;
            d.push();
            d.at(0, 0, a - M.PI / 2, 0.72f, 0.72f);
            d.at(0, 6, 0);
            d.put(Limb.C_SEG, 0.72f);
            d.pop();
        }
    }

    @Override
    void draw(Gfx g, View v) {
        float c = act >= 0 && at < wind ? charge : charge * 0.6f, melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0);
        Doll.blend(CALM, RAGE, fury, skin);
        g.glow(sx + 20, sy, 470, M.alpha(M.mix(0x60906030, 0x80D04818, fury), 1 - melt), false);
        Doll d = game.doll.begin(g, sx, sy, U, game.worldTime, skin);
        d.charge = 0.20f + 0.8f * c;
        d.flash = flash * 0.4f;
        d.melt = melt;
        d.push();
        d.at(0.45f, 0.10f, 0);
        halo(d, c, true);
        halo(d, c, false);
        for (int i = 0; i < BLADES; i++) { // 立在环上的刃；要下刃雨的时候一片片升走
            float a = -turn * 0.8f + i * M.TAU / BLADES, away = M.smooth(i / (float) BLADES * 0.6f, i / (float) BLADES * 0.6f + 0.4f, loose);
            if (away > 0.98f) continue;
            d.push();
            d.at(M.cos(a) * 4.75f, M.sin(a) * 4.75f + 14 * away * away, (a - M.PI / 2) * (1 - away), 0.74f + 0.10f * c, 0.74f + 0.10f * c);
            d.put(Limb.C_BLADE, 0.86f);
            d.pop();
        }
        d.pop();
        d.end();
        paw(g, v, 1, melt);
        d.begin(g, sx, sy, U, game.worldTime, skin);
        d.charge = Math.max(c, 0.35f * fury);
        d.flash = flash * 0.4f;
        d.melt = melt;
        d.at(0, 0, 0.05f * M.sin(age * 0.9f) - 0.07f * c, 1.04f, 1.04f);
        d.put(Limb.C_MASK);
        float lx = d.sx(-1.30f, 0.12f), ly = d.sy(-1.30f, 0.12f), rx = d.sx(-0.46f, 0.12f), ry = d.sy(-0.46f, 0.12f), bx = d.sx(-1.62f, 1.60f), by = d.sy(-1.62f, 1.60f);
        d.end();
        if (melt > 0) return;
        g.glow(bx, by, 40 + 50 * c, 0xA0FF7A2A, false);
        if (eyes > 0.02f) { // 睁开眼：两道横着的光
            for (int i = 0; i < 2; i++) {
                float ex = i == 0 ? lx : rx, ey = i == 0 ? ly : ry, w = i == 0 ? 0.6f : 1;
                g.glow(ex, ey, (34 + 60 * c) * eyes * w, M.alpha(0xD0FF7A22, eyes), false);
                Mesh m = game.mesh.begin(g);
                m.oval(ex, ey, 25 * w * eyes, 8.5f * eyes, 0xFFFFF6E0, 0xFFFFC060);
                m.disc(ex - 3 * w, ey, 5.5f * eyes * w, 0xFFB02A08);
                m.end();
            }
        }
    }

    /** 近的那只手画在路前头 */
    @Override
    void drawNear(Gfx g, View v) {
        float melt = melt();
        if (act == PALM && at > wind - 0.16f && at < wind + 0.30f) {
            float s = M.clamp((at - wind + 0.16f) / 0.34f, 0, 1), y = v.sy(base + (aim == LOW ? 58 : 152), 0);
            game.gear.streak(g, v.sx(game.hero.x + 900, 0), y, v.sx(game.hero.x + px[hand % 2] - 60, 0), y, 70, 0xFFFF6A24, 0xFFFFE8C8, 0.75f * (1 - M.smooth(0.7f, 1, s)));
        }
        paw(g, v, 0, melt);
        if (act == CLAP || act == PALM && hand % 2 == 1) paw(g, v, 1, melt);
    }
}
