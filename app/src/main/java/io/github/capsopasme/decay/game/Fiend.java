package io.github.capsopasme.decay.game;

/**
 * 剑魔：独翼、双刃，守着残阳剑冢。招招都是剑，没有一招要追着人跑——
 * 残痕：在你身前连划几剑，剑痕悬着不散，再照着划的次序一道道炸开，记得住次序才躲得干净；
 * 拔刀：天地一黑，静一拍，刀光一闪只有一下；绞剑：双刃上下一合，跳得低了不行，翻得高了也不行；
 * 翎雨：三根一组绞着飞的翎；半血以后万剑：剑尖一排排破土而出，末了三口剑齐胸平刺过来。
 */
final class Fiend extends Titan {
    static final int SCAR = 0, DRAW = 1, SHEAR = 2, PLUME = 3, GRAVE = 4;
    private static final float U = 37;
    private static final int HOT = 0xFFFFC27A, VIOLET = 0xFFB072FF, PINK = 0xFFFF8AC8;

    private int count, said, flung, drawn;
    private final int[] lanes = new int[6];
    private float beat;

    /** 两只手在哪儿、刃朝哪边（弧度，朝左是 π）、身子歪多少、翅膀张多少 */
    private static final int FX = 0, FY = 1, FA = 2, NX = 3, NY = 4, NA = 5, LEAN = 6, WING = 7, N = 8;
    private static final float[] IDLE = pose(-2.55f, -1.15f, 204, 0.85f, -1.75f, 207, 0, 0),
        RAISED = pose(-1.5f, 4.6f, 74, 2.4f, 2.2f, 58, 0.10f, 0.35f), CUT_LOW = pose(-3.7f, -1.9f, 196, -0.6f, -2.0f, 214, -0.20f, -0.30f), CUT_HIGH = pose(-4.0f, 1.3f, 172, -1.6f, 0.9f, 186, -0.14f, -0.25f),
        SHEATH = pose(-0.4f, -1.9f, 330, 0.3f, -1.5f, 338, -0.26f, -0.75f), WIDE = pose(-2.9f, 4.0f, 118, -1.0f, -3.0f, 236, 0.04f, 0.45f), SHUT = pose(-4.1f, 1.1f, 186, -3.0f, -0.4f, 172, -0.18f, -0.2f),
        CAST = pose(-1.9f, 3.2f, 100, 1.9f, 1.9f, 60, 0.14f, 0.85f), FLING = pose(-3.5f, 0.6f, 190, 0.4f, -1.4f, 214, -0.12f, -0.65f), PLANT = pose(-1.1f, 3.9f, 270, 0.5f, 3.5f, 270, 0.05f, 0.7f), PLANTED = pose(-1.5f, -1.5f, 270, 0.1f, -1.7f, 270, -0.12f, 0.2f),
        BROKEN = pose(-2.6f, 0.4f, 240, 2.6f, 0.6f, 300, 0.35f, 0.5f);

    private static float[] pose(float fx, float fy, float fa, float nx, float ny, float na, float lean, float wing) {
        return new float[]{fx, fy, fa * M.PI / 180, nx, ny, na * M.PI / 180, lean, wing};
    }

    private final float[] now = new float[N];
    private float spread, glint, spent, cape, flare;
    /** 剑锋走过的地方，拖出刀光：手在哪儿（相对身子）、刃朝哪边、什么时候 */
    private static final int TRACE = 24;
    private static final float KEEP = 0.15f;
    private final float[][] trace = new float[2][TRACE * 4];
    private final float[] inner = new float[Gear.CUTS * 2], outer = new float[Gear.CUTS * 2];
    private int traceAt, traced;

    /** 悬在路上的剑痕：什么时候划下、什么时候炸、在哪一层 */
    private final float[] made = new float[6], due = new float[6];
    private int scars;
    private final float[] slashAt = new float[4];
    private final int[] slashTo = new int[4];
    private int slashes;

    Fiend(Skim game) {
        super(game, DEMON);
    }

    @Override
    void enter() {
        System.arraycopy(SHEATH, 0, now, 0, N);
        spread = -1.1f;
        glint = spent = cape = flare = 0;
        scars = traced = slashes = drawn = 0;
        for (int i = 0; i < 4; i++) slashAt[i] = 9;
        off = homeX() + 220;
        lift = 900;
    }

    @Override
    float homeX() {
        return 610 + 24 * M.sin(age * 0.55f);
    }

    @Override
    float homeY() {
        return 318 + 16 * M.sin(age * 1.3f);
    }

    @Override
    float muzzleX() {
        return -3.4f * U;
    }

    @Override
    float muzzleY() {
        return 0.6f * U;
    }

    @Override
    float girth() {
        return 150;
    }

    @Override
    float soft() {
        return spent > 0.35f ? 1.5f : 1;
    }

    @Override
    float plan() {
        int m = angry ? roll(SCAR, DRAW, SHEAR, PLUME, GRAVE) : roll(SCAR, DRAW, SHEAR, PLUME);
        queue(m, flip(), 0);
        return m == GRAVE ? 1.1f : 0.85f;
    }

    @Override
    void begin() {
        beat = gap();
        said = flung = 0;
        switch (act) {
            case SCAR: { // 先划完，再炸：划的时候隔零点三秒一道，炸的时候照拍子来
                count = angry ? 4 : 3;
                wind = tell(1.55f) + 0.14f * count;
                scars = count;
                for (int i = 0; i < count; i++) {
                    lanes[i] = i == 0 ? aim : i == count - 1 && lanes[0] == lanes[i - 1] ? 1 - lanes[i - 1] : flip();
                    made[i] = 0.34f + 0.30f * i;
                    due[i] = wind + i * beat;
                    swing(due[i], lanes[i]);
                }
                tail = (count - 1) * beat + 0.7f;
                break;
            }
            case DRAW:
                wind = tell(1.65f);
                count = angry ? 2 : 1;
                lanes[0] = game.rng.next() < 0.3f ? TALL : aim;
                lanes[1] = lanes[0] == HIGH ? LOW : lanes[0] == LOW ? HIGH : LOW;
                aim = lanes[0];
                for (int i = 0; i < count; i++) swing(wind + i * (beat + 0.12f), lanes[i]);
                tail = (count - 1) * (beat + 0.12f) + 1.15f;
                break;
            case SHEAR:
                wind = tell(1.50f);
                count = angry ? 2 : 1;
                for (int i = 0; i < count; i++) shear(wind + i * (beat + 0.25f));
                aim = LOW;
                tail = (count - 1) * (beat + 0.25f) + 0.9f;
                break;
            case PLUME:
                wind = tell(1.25f);
                count = angry ? 4 : 3;
                for (int i = 0; i < count; i++) lanes[i] = i == 0 ? aim : flip();
                tail = (count - 1) * beat + 0.8f;
                break;
            default:
                wind = tell(1.55f);
                count = 3;
                rows(wind, count, beat + 0.18f, 3, Peril.BLADES);
                aim = LOW;
                tail = count * (beat + 0.18f) + 1.2f;
                break;
        }
        warn(aim);
    }

    /** 上下一合：低的跳得过，高的只拦翻第二跳的 */
    private void shear(float after) {
        for (int i = 0; i < 2; i++) {
            Peril p = game.peril(Peril.BEAM, x, base);
            if (p == null) return;
            p.foe = true;
            p.note = 1;
            p.wind = after;
            p.last = 0.13f;
            p.low = i == 0 ? -40 : 410;
            p.high = i == 0 ? 88 : 760;
        }
    }

    private void slash(int to) {
        int i = slashes++ % 4;
        slashAt[i] = 0;
        slashTo[i] = to;
        game.jolt(0.5f, 3);
        game.tune.play(Cue.SLASH, 1);
    }

    private void feather() {
        if (flung >= count) return;
        Peril p = shoot(Peril.PLUME, lanes[flung], 1.35f);
        if (p != null) game.motes.burst(Motes.GLOW, p.x, p.y, 12, 420, game.hero.vx - 120, 8, 0.5f, VIOLET, HOT);
        flung++;
        flare = 1;
    }

    /** 平着刺过来的一口剑 */
    private void thrust() {
        Peril p = shoot(Peril.EDGE, HIGH, 1.5f);
        if (p != null) {
            p.high = 126;
            game.motes.burst(Motes.SPARK, p.x, p.y, 10, 520, game.hero.vx, 5, 0.4f, HOT, VIOLET);
        }
    }

    @Override
    void release() {
        switch (act) {
            case SCAR:
                blast(lanes[0]);
                break;
            case DRAW:
                slash(lanes[0]);
                flare = 1;
                game.stop(0.05f);
                game.lens.split(6);
                game.scape.flashColor = 0xFFF0D8FF;
                game.scape.flash = 0.55f;
                break;
            case SHEAR:
                clap();
                break;
            case PLUME:
                feather();
                break;
            default:
                flare = 1;
                game.jolt(0.7f, 3);
                game.lens.wave(x, base + 20, 260, 20);
                game.tune.play(Cue.SHOCK, 0);
                break;
        }
    }

    private void clap() {
        slash(3);
        game.motes.burst(Motes.SPARK, x + muzzleX(), y + muzzleY(), 26, 900, game.hero.vx, 6, 0.5f, 0xFFFFFFFF, HOT);
    }

    /** 一道剑痕炸开 */
    private void blast(int to) {
        float cy = base + (to == LOW ? 24 : 136);
        game.jolt(0.45f, 2);
        game.tune.play(Cue.SMASH, 0);
        for (int i = 0; i < 26; i++) game.motes.emit(i % 3 == 0 ? Motes.SPARK : Motes.GLOW, game.hero.x + game.rng.range(-120, 760), cy + game.rng.range(-12, 12), game.hero.vx + game.rng.range(-260, 160), game.rng.range(-160, 240), game.rng.range(4, 9), 0.5f, i % 2 == 0 ? VIOLET : HOT);
    }

    @Override
    void perform(float dt) {
        float hx = homeX(), hy = homeY();
        switch (act) {
            case SCAR:
                off = M.approach(off, hx - 60, 3, dt);
                for (int i = 0; i < count; i++) {
                    if (at >= made[i] && at - dt < made[i]) {
                        game.tune.play(Cue.SLASH, 0);
                        warn(lanes[i]);
                    }
                    if (i > 0 && at >= due[i] && at - dt < due[i]) blast(lanes[i]);
                }
                break;
            case DRAW:
                off = M.approach(off, at < wind ? hx + 90 : hx - 90, at < wind ? 3 : 14, dt);
                lift = M.approach(lift, hy - 40, 3, dt);
                shade = M.approach(shade, at < wind - 0.05f ? 0.80f : 0, at < wind - 0.05f ? 4 : 9, dt);
                if (at >= wind - 0.62f && at - dt < wind - 0.62f) {
                    glint = 1;
                    game.tune.play(Cue.GLINT, 0);
                }
                if (count > 1) {
                    float next = wind + beat + 0.12f;
                    if (said == 0 && at >= wind + 0.16f) {
                        said = 1;
                        warn(lanes[1]);
                        glint = 1;
                    }
                    if (at >= next && at - dt < next) {
                        slash(lanes[1]);
                        flare = 1;
                    }
                }
                if (at > wind + (count - 1) * (beat + 0.12f) + 0.15f) spent = 1;
                break;
            case SHEAR: {
                off = M.approach(off, hx - 40, 3, dt);
                float next = wind + beat + 0.25f;
                if (count > 1 && said == 0 && at >= wind + 0.25f) {
                    said = 1;
                    warn(LOW);
                }
                if (count > 1 && at >= next && at - dt < next) clap();
                break;
            }
            case PLUME:
                off = M.approach(off, hx + 20, 3, dt);
                lift = M.approach(lift, hy + 36, 3, dt);
                if (flung > 0 && at >= wind + flung * beat) feather();
                if (said + 1 < count && at >= wind + said * beat + 0.3f) warn(lanes[++said]);
                break;
            default: {
                off = M.approach(off, hx + 20, 3, dt);
                lift = M.approach(lift, at < wind ? hy + 50 : hy - 60, at < wind ? 3 : 12, dt);
                float row = beat + 0.18f, fly = wind + count * row; // 最后一排跳过去，剑正好刺到
                for (int i = 1; i < count; i++) if (at >= wind + i * row - 0.30f && at - dt < wind + i * row - 0.30f) warn(LOW);
                if (said == 0 && at >= fly - 0.55f) {
                    said = 1;
                    warn(HIGH);
                }
                if (at >= fly && at - dt < fly) thrust();
            }
        }
    }

    /** 眼下该摆什么架势 */
    private float[] stance() {
        if (state == FALL) return BROKEN;
        if (state == COME) return t < 1.5f ? SHEATH : t < 1.95f ? RAISED : CUT_LOW;
        if (act < 0) return IDLE;
        switch (act) {
            case SCAR: {
                int i = 0;
                while (i < count && at > made[i] + 0.10f) i++;
                if (i < count) return at > made[i] - 0.09f ? lanes[i] == LOW ? CUT_LOW : CUT_HIGH : RAISED;
                return at < wind - 0.35f ? CAST : SHUT;
            }
            case DRAW:
                if (at < wind) return SHEATH;
                if (count > 1 && at < wind + beat + 0.12f && at > wind + 0.30f) return RAISED;
                return lanes[at < wind + 0.35f || count == 1 ? 0 : 1] == HIGH ? CUT_HIGH : CUT_LOW;
            case SHEAR: {
                float s = at - wind, turn = beat + 0.25f;
                if (count > 1 && s > 0.3f && s < turn) s -= turn;
                return s < -0.02f ? WIDE : SHUT;
            }
            case PLUME: {
                float s = (at - wind) / beat;
                return s < 0 ? CAST : s - (float) Math.floor(s) < 0.38f || flung >= count ? FLING : CAST;
            }
            default:
                return at < wind - 0.05f ? PLANT : PLANTED;
        }
    }

    @Override
    void follow(float dt) {
        float[] to = stance();
        boolean snap = state == FIGHT && (act == DRAW && at >= wind || act == SHEAR && to == SHUT || act == SCAR && at < wind && to != RAISED || act == PLUME && to == FLING || act == GRAVE && at >= wind - 0.05f);
        float rate = snap ? 34 : to == RAISED ? 13 : 7;
        for (int i = 0; i < N; i++) now[i] = M.approach(now[i], to[i], i == LEAN || i == WING ? Math.min(rate, 12) : rate, dt);
        spread = M.approach(spread, state == COME && t < 1.35f ? -1.1f : 0, 5, dt);
        glint = M.approach(glint, 0, 3.2f, dt);
        spent = M.approach(spent, act == DRAW ? spent : 0, 3, dt);
        flare = M.approach(flare, 0, 3, dt);
        cape = M.approach(cape, M.clamp((off - homeX()) / 200, -0.6f, 0.6f), 4, dt);
        if (act != DRAW && state == FIGHT) shade = M.approach(shade, 0, 5, dt);
        for (int i = 0; i < 4; i++) slashAt[i] += dt;
        if (act != SCAR) scars = 0;
        if (state == COME && t > 1.35f && t - dt <= 1.35f) { // 翅膀一振，张开
            game.jolt(0.6f, 3);
            game.tune.play(Cue.GUST, 0);
            for (int i = 0; i < 30; i++) game.motes.emit(Motes.GLOW, x + game.rng.range(0, 260), y + game.rng.range(-40, 260), game.hero.vx + game.rng.range(-300, 420), game.rng.range(-120, 260), game.rng.range(5, 12), 1, i % 2 == 0 ? VIOLET : HOT);
        }
        if (state == FIGHT && game.rng.next() < 0.22f) game.motes.emit(Motes.GLOW, x + game.rng.range(-60, 90), y - game.rng.range(60, 230), game.hero.vx + game.rng.range(20, 160), game.rng.range(20, 110), 6, 0.9f, 0x90A070FF);
    }

    // ---------------------------------------------------------------- 本人

    /** 一条胳膊：画里是直的，照着肩、肘、手三点弯过去 */
    private void arm(Puppet d, int part, float sx, float sy, float hx, float hy, float side, float shade) {
        float[] p = LordArt.DEMON[part];
        final float nx = (p[6] - p[4]) / p[8], ny = (p[5] - p[7]) / p[8], len = M.hypot(nx, ny), l0 = len * 0.47f, l1 = len - l0, ux = nx / len, uy = ny / len;
        d.reach(sx, sy, hx, hy, l0, l1, side);
        final float ex = d.ex, ey = d.ey, gx = d.hx, gy = d.hy, x0 = sx, y0 = sy, shine = shade;
        d.grid(part, 6, 14, q -> {
            float s = q[0] * ux + q[1] * uy, n = -q[0] * uy + q[1] * ux, k = M.smooth(l0 - 0.42f, l0 + 0.42f, s);
            float ax = (ex - x0) / l0, ay = (ey - y0) / l0, bx = (gx - ex) / l1, by = (gy - ey) / l1; // 两节各自的朝向
            float px = M.lerp(x0 + ax * s, ex + bx * (s - l0), k), py = M.lerp(y0 + ay * s, ey + by * (s - l0), k), dx = M.lerp(ax, bx, k), dy = M.lerp(ay, by, k), l = M.hypot(dx, dy) + 1e-4f;
            q[0] = px - dy / l * n;
            q[1] = py + dx / l * n;
            q[2] = shine;
        });
    }

    private void ribbon(Puppet d, int part, float x, float y, float rot, float phase, float shade) {
        final float w = d.width(part), ph = age, wind = 0.25f + 0.5f * cape;
        d.push();
        d.at(x, y, rot);
        d.grid(part, 12, 4, q -> {
            float u = M.clamp(q[0] / w, 0, 1);
            q[1] += u * (0.42f * M.sin(ph * 4.2f - u * 5.5f + phase) + 0.18f * M.sin(ph * 7.1f - u * 9 + phase)) + wind * u * u;
            q[2] = shade * (0.92f + 0.12f * M.sin(ph * 4.2f - u * 5.5f + phase + 1));
        });
        d.pop();
    }

    /** 独翼：大臂在前，次级飞羽和初级飞羽在后，扇起来一节比一节慢 */
    private void wing(Puppet d, float open, float a) {
        float beat = M.sin(age * 2.0f), late = M.sin(age * 2.0f - 0.7f), later = M.sin(age * 2.0f - 1.3f);
        d.push();
        d.at(0.85f, 1.45f, 0.08f * beat + 0.36f * open - 0.05f);
        d.push();
        d.at(1.35f, 0.75f, -0.30f + 0.06f * late + 0.30f * open - 0.20f * Math.max(0, -open));
        d.put(LordArt.M_SECOND, 0.78f, a);
        d.pop();
        d.push();
        d.at(3.05f, 2.15f, 0.02f + 0.10f * later + 0.34f * open - 0.55f * Math.max(0, -open));
        d.put(LordArt.M_PRIMARY, 0.90f, a);
        d.pop();
        d.put(LordArt.M_WING, 1, a);
        d.pop();
    }

    @Override
    void draw(Gfx g, View v) {
        float sx = v.sx(x, 0), sy = v.sy(y, 0), come = state == COME ? M.smooth(0, 0.8f, t) : 1, hot = act >= 0 && at < wind ? charge : 0;
        g.glow(sx + 20, sy - 60, 430, M.alpha(M.mix(0xFF1A0C28, 0xFF2C0818, fury), 0.42f * come), false);
        g.glow(sx + 130, sy - 130, 300, M.alpha(M.mix(0xFF7A48D8, 0xFFE0508A, fury * 0.6f), (0.22f + 0.18f * hot + 0.25f * flare) * come), true);
        Puppet d = game.puppet.begin(g, Puppet.DEMON, sx, sy, U);
        d.flash = flash * 0.34f;
        d.rage = fury * 0.35f;
        d.charge = hot * 0.45f;
        d.alpha = come;
        figure(g, d, come, hot);
        if (act == GRAVE && at < wind) omen(g, sx, sy, M.smooth(0.1f, 0.6f, at) * M.smooth(wind, wind - 0.1f, at));
    }

    /** 挑对手那一页上的立绘：就是他站着不动的样子 */
    void portrait(Gfx g, float x, float y, float k, float a, float t) {
        float wasAge = age, wasCape = cape, wasSpread = spread, wasGlint = glint, wasFlare = flare;
        float[] was = now.clone();
        System.arraycopy(IDLE, 0, now, 0, N);
        age = t;
        cape = spread = glint = flare = 0;
        posing = true;
        Puppet d = game.puppet.begin(g, Puppet.DEMON, x, y, k);
        d.alpha = a;
        figure(g, d, a * 0.7f, 0);
        posing = false;
        System.arraycopy(was, 0, now, 0, N);
        age = wasAge;
        cape = wasCape;
        spread = wasSpread;
        glint = wasGlint;
        flare = wasFlare;
    }

    private boolean posing;

    private void figure(Gfx g, Puppet d, float come, float hot) {
        d.at(0, 0, now[LEAN] + 0.015f * M.sin(age * 1.3f));
        wing(d, now[WING] + spread, 1);
        final float ph = age, sway = cape;
        // 身下的黑烟，越往后越散
        for (int i = 0; i < 2; i++) {
            final float w = d.width(LordArt.M_SMOKE), o = i * 2.1f;
            d.push();
            d.at(0.1f + 0.5f * i, -3.0f - 0.7f * i, -0.35f - 0.22f * i, 1.05f - 0.2f * i, 1.1f - 0.2f * i);
            d.grid(LordArt.M_SMOKE, 12, 4, q -> {
                float u = M.clamp(q[0] / w, 0, 1);
                q[1] += u * 0.55f * M.sin(ph * 3.1f - u * 6 + o);
            });
            d.pop();
        }
        // 白发往后飘
        final float hw = d.width(LordArt.M_HAIR);
        d.push();
        d.at(0.42f, 3.05f, 0.05f - 0.15f * sway - now[LEAN] * 0.6f, 1.02f, 1.02f);
        d.grid(LordArt.M_HAIR, 11, 7, q -> {
            float u = M.clamp(q[0] / hw, 0, 1);
            q[1] += u * u * (0.40f * M.sin(ph * 3.4f - u * 5) + 0.22f * M.sin(ph * 5.9f - u * 9 + q[1]));
            q[0] += 0.10f * u * M.sin(ph * 2.7f + q[1] * 2);
        });
        d.pop();
        ribbon(d, LordArt.M_RIB0, 1.5f, 1.15f, 0.10f, 0.5f, 0.92f);
        ribbon(d, LordArt.M_RIB2, 0.9f, -1.25f, 0.18f, 2.2f, 0.95f);
        ribbon(d, LordArt.M_RIB1, 0.7f, -1.05f, -0.10f, 3.7f, 0.8f);
        // 腿：远的压在裙摆后头，近的从开衩里伸出来
        d.push();
        d.at(-0.85f, -4.35f, -0.10f + 0.05f * M.sin(age * 1.7f + 1) + 0.25f * sway);
        d.put(LordArt.M_LEG_FAR, 0.86f);
        d.pop();
        final float len = d.height(LordArt.M_SKIRT);
        d.push();
        d.at(0, -1.10f, 0, 0.90f, 0.90f);
        d.grid(LordArt.M_SKIRT, 12, 9, q -> {
            float low = M.clamp((-q[1] - 1.3f) / (len - 1.3f), 0, 1), out = M.clamp((q[0] + 1) / 5, 0, 1);
            q[0] += low * (0.26f * M.sin(ph * 3.0f - q[1] * 0.9f + q[0] * 0.8f) + 0.9f * sway);
            q[1] += low * (0.10f + 0.34f * out) * M.sin(ph * 3.6f - q[0] * 1.3f);
            q[2] = 1 - 0.06f * low;
        });
        d.pop();
        d.push();
        d.at(0.75f, -3.15f, -0.06f + 0.05f * M.sin(age * 1.7f) + 0.20f * sway);
        d.put(LordArt.M_LEG);
        d.pop();
        d.push();
        d.at(-0.02f, -1.28f, 0);
        d.put(LordArt.M_WAIST);
        d.pop();
        // 远手和大剑
        float ax = -1.02f, ay = 1.62f;
        d.reach(ax, ay, now[FX], now[FY], 1.7f, 1.85f, 1);
        blade(d, 0, LordArt.M_SWORD, d.hx, d.hy, now[FA] + M.PI / 2, 7.3f, now[FA], 1);
        arm(d, LordArt.M_ARM_FAR, ax, ay, now[FX], now[FY], 1, 0.94f);
        d.push();
        d.at(0, 0, 0.015f * M.sin(age * 1.9f), 1, 1 + 0.012f * M.sin(age * 1.9f));
        d.put(LordArt.M_TORSO);
        d.pop();
        d.push();
        d.at(-0.98f, 1.72f, 0.10f * M.sin(age * 1.4f));
        d.put(LordArt.M_PAUL_FAR);
        d.pop();
        // 头
        float nod = -now[LEAN] * 0.7f + 0.03f * M.sin(age * 1.4f) - 0.05f;
        d.push();
        d.at(0.02f, 2.30f, nod);
        d.put(LordArt.M_MASK);
        float eyeX = d.sx(-0.06f, 0.68f), eyeY = d.sy(-0.06f, 0.68f);
        d.push();
        d.at(0.34f, 1.30f, 0.04f * M.sin(age * 3.1f), 0.86f, 0.86f);
        d.put(LordArt.M_FRINGE);
        d.pop();
        d.pop();
        // 近手和弯刀
        float bx = 1.02f, by = 1.55f;
        d.reach(bx, by, now[NX], now[NY], 1.7f, 1.85f, 1);
        blade(d, 1, LordArt.M_SABER, d.hx, d.hy, now[NA] - 207.7f * M.PI / 180, 5.2f, now[NA], 1);
        arm(d, LordArt.M_ARM, bx, by, now[NX], now[NY], 1, 1);
        d.push();
        d.at(1.12f, 1.75f, 0.06f * M.sin(age * 1.4f + 1));
        d.put(LordArt.M_PAUL);
        d.pop();
        float coreX = d.sx(-0.35f, 1.1f), coreY = d.sy(-0.35f, 1.1f), sax = d.sx(now[NX] - 2.2f, now[NY] + 0.3f), say = d.sy(now[NX] - 2.2f, now[NY] + 0.3f);
        d.end();
        float size = posing ? 0.42f : 1;
        g.glow(eyeX, eyeY, (17 + 16 * hot) * size, M.alpha(0xFFFFA040, (0.65f + 0.35f * hot) * come), true);
        g.glow(coreX, coreY, (34 + 40 * hot + 60 * flare) * size, M.alpha(0xFFFFB45A, (0.38f + 0.35f * hot) * come), true);
        if (glint > 0.03f) { // 刀在鞘口一亮
            float r = 210 * glint;
            g.glow(sax, say, 90 * glint, 0xC0FFE8FF, true);
            Mesh m = game.mesh.begin(g);
            m.additive(true);
            m.line(sax - r, say + 0.18f * r, sax, say, 0.4f, 5 * glint, 0x00FFFFFF, 0xFFFFFFFF);
            m.line(sax, say, sax + r, say - 0.18f * r, 5 * glint, 0.4f, 0xFFFFFFFF, 0x00FFFFFF);
            m.line(sax - 0.05f * r, say - 0.34f * r, sax, say, 0.4f, 3.4f * glint, 0x00FFFFFF, 0xFFFFFFFF);
            m.line(sax, say, sax + 0.05f * r, say + 0.34f * r, 3.4f * glint, 0.4f, 0xFFFFFFFF, 0x00FFFFFF);
            m.end();
        }
    }

    /** 一口剑，顺手把它走到哪儿记下来 */
    private void blade(Puppet d, int which, int part, float x, float y, float rot, float len, float dir, float shade) {
        d.push();
        d.at(x, y, rot);
        d.put(part, shade);
        d.pop();
        if (posing) return;
        float[] q = trace[which];
        int i = traceAt * 4;
        q[i] = d.sx(x, y) - d.sx(0, 0);
        q[i + 1] = d.sy(x, y) - d.sy(0, 0);
        q[i + 2] = dir + now[LEAN];
        q[i + 3] = age;
        if (which == 1) {
            traceAt = (traceAt + 1) % TRACE;
            traced = Math.min(TRACE, traced + 1);
        }
    }

    /** 刀光：把最近零点一五秒里的几个架势补密了，铺成一弯 */
    private void trails(Gfx g, View v) {
        if (traced < 3) return;
        float cx = v.sx(x, 0), cy = v.sy(y, 0);
        for (int w = 0; w < 2; w++) {
            float[] q = trace[w];
            float len = (w == 0 ? 7.2f : 5.1f) * U, turned = 0;
            for (int i = 0; i < Gear.CUTS; i++) {
                float when = age - KEEP * (1 - i / (Gear.CUTS - 1f));
                int a = (traceAt - 1 + TRACE) % TRACE, b = a;
                for (int k = 1; k < traced; k++) {
                    a = (traceAt - 1 - k + 2 * TRACE) % TRACE;
                    if (q[a * 4 + 3] <= when) break;
                    b = a;
                }
                float t0 = q[a * 4 + 3], t1 = q[b * 4 + 3], u = t1 > t0 ? M.clamp((when - t0) / (t1 - t0), 0, 1) : 1;
                float hx = cx + M.lerp(q[a * 4], q[b * 4], u), hy = cy + M.lerp(q[a * 4 + 1], q[b * 4 + 1], u), an = M.lerp(q[a * 4 + 2], q[b * 4 + 2], u), c = M.cos(an), s = -M.sin(an);
                inner[i * 2] = hx + c * len * 0.22f;
                inner[i * 2 + 1] = hy + s * len * 0.22f;
                outer[i * 2] = hx + c * len;
                outer[i * 2 + 1] = hy + s * len;
                if (i > 0) turned += M.hypot(outer[i * 2] - outer[i * 2 - 2], outer[i * 2 + 1] - outer[i * 2 - 1]);
            }
            game.gear.sweep(g, inner, outer, w == 0 ? 0xFFB45CFF : 0xFFFF5AA8, w == 0 ? 0xFFFFE8C0 : 0xFFFFE0F4, 0.92f, M.smooth(60, 260, turned));
        }
    }

    /** 万剑将起：脚下一圈剑影绕着他升上来 */
    private void omen(Gfx g, float sx, float sy, float a) {
        Puppet d = game.puppet.begin(g, Puppet.DEMON, sx, sy + 120, U * 0.62f);
        d.alpha = a;
        for (int i = 0; i < 9; i++) {
            float an = age * 1.5f + i * M.TAU / 9, z = M.sin(an);
            d.push();
            d.at(8.2f * M.cos(an), 2.0f * z - 1 + 4 * a, 0.12f * M.cos(an), 0.8f - 0.18f * z, 0.8f - 0.18f * z);
            d.put(LordArt.M_SWORD, 0.72f - 0.28f * z, 0.72f - 0.28f * z);
            d.pop();
        }
        d.end();
    }

    // ---------------------------------------------------------------- 路上头的刀光

    @Override
    void drawNear(Gfx g, View v) {
        trails(g, v);
        float gy = game.road.ground(game.hero.x, game.hero.y + 300);
        if (gy <= Road.NONE) gy = game.footing;
        if (act == SCAR && state == FIGHT) for (int i = scars - 1; i >= 0; i--) scar(g, v, gy, i);
        for (int i = 0; i < 4; i++) if (slashAt[i] < 0.42f) {
            if (slashTo[i] == 3) {
                arc(g, v, gy + 30, gy - 10, slashAt[i], 62);
                arc(g, v, gy + 470, gy + 540, slashAt[i], 74);
            } else arc(g, v, gy + (slashTo[i] == LOW ? 18 : slashTo[i] == HIGH ? 140 : 96), gy + (slashTo[i] == TALL ? 230 : slashTo[i] == LOW ? 40 : 128), slashAt[i], slashTo[i] == TALL ? 110 : 54);
        }
    }

    /** 横贯整个画面的一刀：一弯极扁的刀光，从右边一路劈到左边 */
    private void arc(Gfx g, View v, float y0, float y1, float t, float thick) {
        float l = v.sx(game.hero.x - 560, 0), r = v.sx(game.hero.x + 1560, 0), yl = v.sy(y0, 0), yr = v.sy(y1, 0);
        game.gear.blade(g, (l + r) / 2, (yl + yr) / 2, (float) Math.atan2(yr - yl, r - l), M.hypot(r - l, yr - yl) / 2, thick, t, VIOLET, 0xFFFFF4FF);
    }

    /** 悬着的剑痕：下一道要炸的最亮，后头的暗着排队；炸的那一下整条撑开 */
    private void scar(Gfx g, View v, float gy, int i) {
        float s = at - made[i], left = due[i] - at;
        if (s < 0 || left < -0.26f) return;
        boolean next = i == 0 || at > due[i - 1];
        float show = M.smooth(0, 0.10f, s), near = M.smooth(Skim.READY + 0.45f, 0, left), boom = left < 0 ? 1 - M.smooth(0, 0.26f, -left) : 0, a = left < 0 ? boom : show * (next ? 0.80f + 0.20f * near : 0.55f);
        boolean low = lanes[i] == LOW;
        float cy = gy + (low ? 26 : 138) + (low ? 7 : 16) * (i - 1), l = v.sx(game.hero.x - 230, 0), r = v.sx(game.hero.x + 980, 0), sweep = M.lerp(r, l, show), y0 = v.sy(cy + (i % 2 == 0 ? 9 : -9), 0), y1 = v.sy(cy + (i % 2 == 0 ? -9 : 9), 0), w = (next ? 13 + 11 * near : 9) + (low ? 46 : 74) * (left < 0 ? 1 - boom * 0.6f : 0);
        int c = low ? 0xFFFF9A3C : 0xFFFF4A86;
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int pass = 0; pass < 2; pass++) { // 先垫一道深的，亮底子上也看得清
            m.additive(pass == 1);
            float px = 0, py = 0, pw = 0;
            for (int k = 0; k <= 18; k++) {
                float u = k / 18f, x = M.lerp(r, l, u), y = M.lerp(y1, y0, u) + (left > 0 && left < Skim.READY ? 2.5f * M.sin(age * 70 + k * 2.1f) : 0), q = w * (float) Math.pow(M.sin(M.PI * M.clamp(u, 0.001f, 0.999f)), 0.55f) * (1 + 0.25f * M.sin(k * 2.4f + i * 3));
                if (x < sweep) break;
                if (k > 0) {
                    if (pass == 0) m.line(px, py, x, y, pw * 1.7f, q * 1.7f, M.alpha(0xFF200618, 0.55f * a), M.alpha(0xFF200618, 0.55f * a));
                    else {
                        m.line(px, py, x, y, pw, q, M.alpha(c, 0.85f * a), M.alpha(c, 0.85f * a));
                        m.line(px, py, x, y, pw * 0.36f, q * 0.36f, M.alpha(0xFFFFF4E0, a), M.alpha(0xFFFFF4E0, a));
                    }
                }
                px = x;
                py = y;
                pw = q;
            }
        }
        m.end();
        g.lumen(false);
    }
}
