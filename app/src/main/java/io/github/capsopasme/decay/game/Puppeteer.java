package io.github.capsopasme.decay.game;

/**
 * 提线偶师：高瘦的长袍偶师，一手提着十字提架，一手垂着丝线。
 * 整面布景板从天上吊下来压过来——窗洞高就跳，门洞矮就滑；放下来的傀儡一刀斩断提线就散架；
 * 幕布一卷他就到了身后，把十字架甩过来；半血以后换上哭脸，丝线绷成刀丝一层层扫过来。
 */
final class Puppeteer extends Titan {
    private static final int FLATS = 0, PUPPETS = 1, CURTAIN = 2, WIRES = 3;
    private static final float U = 52, DOLL = 46;
    /** 布景板出手以后多久到人跟前、吊下来花多久；幕布卷几秒；身后离他多远 */
    private static final float SWEEP = 0.82f, DROP = 0.72f, VEIL = 0.46f, BEHIND = -350;

    private int count, said;
    private final int[] lanes = new int[4];
    private float beat;
    /** 在他身后；被幕布裹着几成 */
    private boolean behind;
    private float veil;
    /** 两只手（单位，相对胸口） */
    private float nx, ny, fx, fy;
    private float sway, swayV, mask;

    Puppeteer(Skim game) {
        super(game, PUPPETEER);
    }

    @Override
    void enter() {
        behind = false;
        veil = sway = swayV = mask = 0;
        nx = -2.6f;
        ny = 0.3f;
        fx = 2.4f;
        fy = 2.3f;
        count = said = 0;
    }

    @Override
    float homeX() {
        return 560 + 26 * M.sin(age * 0.6f);
    }

    @Override
    float homeY() {
        return 344 + 16 * M.sin(age * 1.2f);
    }

    @Override
    float muzzleX() {
        return (behind ? 2.6f : -2.6f) * U;
    }

    @Override
    float muzzleY() {
        return 0.3f * U;
    }

    @Override
    float girth() {
        return 112;
    }

    @Override
    boolean open() {
        return state == FIGHT && !behind && veil < 0.3f;
    }

    @Override
    float plan() {
        float g = gap();
        int m = angry ? roll(FLATS, PUPPETS, CURTAIN, WIRES) : roll(FLATS, PUPPETS, CURTAIN);
        queue(m, flip(), 0);
        return m == WIRES ? 0.9f : 0.8f + 0.1f * g;
    }

    @Override
    void begin() {
        beat = gap();
        said = 0;
        switch (act) {
            case FLATS:
                wind = tell(1.20f);
                count = angry ? 2 : 1;
                for (int i = 0; i < count; i++) {
                    lanes[i] = i == 0 ? aim : 1 - aim;
                    flat(wind + i * beat, lanes[i]);
                }
                tail = (count - 1) * beat + SWEEP + 0.15f;
                break;
            case PUPPETS:
                wind = tell(1.20f);
                count = angry ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    lanes[i] = i == 0 ? aim : flip();
                    doll(wind + i * beat, lanes[i]);
                }
                tail = (count - 1) * beat + 0.9f;
                break;
            case CURTAIN:
                wind = tell(1.60f);
                count = angry ? 2 : 1;
                lanes[0] = aim;
                lanes[1] = 1 - aim;
                tail = (count - 1) * beat + 0.55f + VEIL * 2;
                game.tune.play(Cue.WHOOSH, 0);
                return; // 等到了身后再喊
            default:
                wind = tell(1.25f);
                count = 3;
                for (int i = 0; i < count; i++) {
                    lanes[i] = i % 2 == 0 ? aim : 1 - aim;
                    swing(wind + i * beat, lanes[i]);
                }
                tail = (count - 1) * beat + 0.5f;
                break;
        }
        warn(aim);
    }

    /** 一面布景板：先吊在前头跟着他走，after 秒后扫过来。to 是 HIGH 走窗、LOW 走门 */
    private void flat(float after, int to) {
        float rel = Math.min(game.hero.pace, 940) * 0.92f;
        for (int part = 0; part < (to == HIGH ? 2 : 1); part++) {
            Peril p = game.peril(Peril.FLAT, game.hero.x + rel * SWEEP, base);
            if (p == null) return;
            p.foe = true;
            p.wind = after;
            p.seed = rel * SWEEP;
            p.vx = game.hero.pace - rel;
            p.drift = game.hero.pace;
            p.note = to == LOW ? 2 : part;
            p.low = to == LOW ? Peril.DOOR : part == 0 ? -60 : Peril.LINTEL;
            p.high = to == HIGH && part == 0 ? Peril.SILL : Peril.FLAT_TOP;
        }
    }

    /** 一具傀儡：to 是 LOW 走地（跳），HIGH 悬空荡过来（滑） */
    private void doll(float after, int to) {
        float rel = Math.min(game.hero.pace, 940) * 0.88f;
        Peril p = game.peril(Peril.PUPPET, game.hero.x + rel * 0.78f, base);
        if (p == null) return;
        p.foe = true;
        p.wind = after;
        p.seed = rel * 0.78f;
        p.vx = game.hero.pace - rel;
        p.drift = game.hero.pace;
        p.note = to == LOW ? 0 : 1;
        p.low = to == LOW ? -40 : 66;
        p.high = to == LOW ? 118 : 240;
    }

    /** 身后甩过来的十字架 */
    private void cross(int to) {
        float x0 = game.hero.x + BEHIND + 10;
        Peril p = game.peril(Peril.FIRE, x0, base + 120);
        if (p == null) return;
        p.foe = true;
        p.note = 1;
        p.k = 2.1f;
        p.last = Peril.CROSS;
        p.low = to == LOW ? 32 : 104;
        p.high = Math.max(p.low, y - base);
        p.vx = game.hero.pace + 650;
        game.jolt(0.3f, 1);
        game.tune.play(Cue.SLASH, 3);
    }

    @Override
    void release() {
        if (act == CURTAIN) cross(lanes[0]);
        else if (act == WIRES) {
            game.tune.play(Cue.BEAM, 0);
            game.jolt(0.3f, 1);
        } else {
            game.tune.play(act == FLATS ? Cue.WHOOSH : Cue.WIND, 0);
            swayV += 1.5f;
        }
    }

    @Override
    void perform(float dt) {
        if (act == CURTAIN) {
            float back = wind + tail - VEIL;
            veil = at < back ? M.smooth(0, VEIL * 0.8f, at) * M.smooth(VEIL * 2.1f, VEIL * 1.2f, at) : M.smooth(back - 0.05f, back + VEIL * 0.45f, at);
            if (!behind && at >= VEIL && at < back) { // 幕布一遮，人就到了身后
                behind = true;
                off = BEHIND;
                lift = 300;
                puff();
                warn(lanes[0]);
            }
            if (behind && at >= back + VEIL * 0.5f) { // 再一卷，回到前头
                behind = false;
                off = homeX();
                lift = homeY();
                puff();
            }
            if (behind) {
                off = BEHIND + 14 * M.sin(age * 2);
                lift = M.approach(lift, 300, 4, dt);
            }
            if (count > 1 && said == 0 && at >= wind + 0.15f) {
                said = 1;
                warn(lanes[1]);
            }
            if (count > 1 && said == 1 && at >= wind + beat) {
                said = 2;
                cross(lanes[1]);
            }
            return;
        }
        veil = 0;
        behind = false;
        off = M.approach(off, homeX() + (act == FLATS ? 70 : 0), 2.4f, dt);
        lift = M.approach(lift, homeY() + (act == PUPPETS ? 40 : 0), 3.0f, dt);
        if ((act == FLATS || act == PUPPETS) && said + 1 < count && at >= (said + 1) * beat) warn(lanes[++said]);
    }

    private void puff() {
        game.motes.burst(Motes.GLOW, x, y, 18, 520, game.hero.vx, 10, 0.8f, 0xFF6A1848, 0xFFE0A8D0);
        game.motes.ring(x, y, 230, 0.4f, 9, game.hero.vx, 0xFFE8C8F0);
        game.tune.play(Cue.WHOOSH, 0);
    }

    @Override
    void follow(float dt) {
        if (state != FIGHT || act != CURTAIN) {
            if (behind) { // 半路被打断了：回到前头来
                behind = false;
                off = homeX();
            }
            veil = M.approach(veil, 0, 8, dt);
        }
        swayV += (-24 * sway - 2.4f * swayV) * dt;
        sway += swayV * dt;
        mask = M.approach(mask, angry ? 1 : 0, 3, dt);
        float wantNx = -2.5f + 0.2f * M.sin(age * 1.7f), wantNy = 0.35f + 0.3f * M.sin(age * 2.1f), wantFx = 2.3f + 0.12f * M.sin(age * 1.3f), wantFy = 2.3f + 0.2f * M.sin(age * 1.9f);
        if (act == FLATS) { // 两手往上一提，再往前一送
            float u = M.clamp((at - (wind - DROP)) / DROP, 0, 1);
            wantNx = -2.2f - 1.1f * u;
            wantNy = 2.4f - 2.2f * u;
            wantFy = 3.4f - 1.0f * u;
        } else if (act == PUPPETS) { // 手指一拨一拨
            wantNx = -3.0f + 0.15f * M.sin(age * 11);
            wantNy = -0.2f + 0.45f * M.sin(age * 7.5f);
            wantFy = 2.9f + 0.3f * M.sin(age * 6);
        } else if (act == CURTAIN) {
            float u = M.clamp((at - wind + 0.32f) / 0.32f, 0, 1), s = M.smooth(wind, wind + 0.2f, at);
            wantNx = M.lerp(-1.0f, -3.3f, s);
            wantNy = M.lerp(1.6f + 0.6f * u, 0.3f, s);
        } else if (act == WIRES) { // 提架横过来，一根根绷紧
            wantNx = -3.2f;
            wantNy = 1.0f + 0.9f * M.sin(M.PI * Math.max(0, at - wind + 0.2f) / beat);
            wantFx = 1.6f;
            wantFy = 3.0f;
        }
        if (state == FALL) {
            wantNx = -1.4f;
            wantNy = -1.6f;
            wantFx = 1.6f;
            wantFy = -1.2f;
        }
        nx = M.approach(nx, wantNx, 9, dt);
        ny = M.approach(ny, wantNy, 9, dt);
        fx = M.approach(fx, wantFx, 7, dt);
        fy = M.approach(fy, wantFy, 7, dt);
        if (state == FIGHT && game.rng.next() < 0.12f) game.motes.emit(Motes.GLOW, x + game.rng.range(-90, 90), y - game.rng.range(80, 250), game.hero.vx + game.rng.range(-80, 80), game.rng.range(-40, 90), 4, 1.0f, 0x88C8A0F0);
    }

    // ---------------------------------------------------------------- 模样

    private Puppet puppet(Gfx g, int sheet, float sx, float sy, float k, float melt) {
        Puppet d = game.puppet.begin(g, sheet, sx, sy, k);
        d.flash = flash * 0.4f;
        // 偶师不是烧掉的：丝一断就瘫下去，最后才淡
        boolean fallen = state == FALL;
        d.melt = fallen ? melt * 0.1f : melt;
        d.alpha = 1 - M.smooth(fallen ? 0.74f : 0.55f, 1, melt);
        return d;
    }

    private static final int LINE = 0x00E6DAFF;

    /** 一根丝：细，中间一点亮沿着它走 */
    private void thread(Mesh m, float x0, float y0, float x1, float y1, float a, float seed) {
        if (a <= 0.02f) return;
        int c = M.alpha(LINE | 0xFF000000, 0.42f * a), h = M.alpha(0xFFFFF8FF, 0.9f * a);
        m.line(x0, y0, x1, y1, 1.6f, 1.6f, c, c);
        float u = (game.worldTime * 0.7f + seed) % 1, v = Math.min(1, u + 0.12f);
        m.line(M.lerp(x0, x1, u), M.lerp(y0, y1, u), M.lerp(x0, x1, v), M.lerp(y0, y1, v), 0.6f, 2.6f, h & 0xFFFFFF, h);
    }

    private final float[] tip = new float[8];
    /** 提架在画面上的两端，傀儡的线都吊在这儿 */
    private float crossLX, crossLY, crossRX, crossRY;

    @Override
    void draw(Gfx g, View v) {
        float melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0), fade = (1 - M.smooth(0.55f, 1, melt)) * (1 - M.smooth(0.6f, 1, veil));
        float face = behind ? -1 : 1, shade = 1 - 0.2f * M.smooth(0, 1, melt);
        g.glow(sx, sy, 420, M.alpha(M.mix(0x662A1850, 0x80501040, fury), 1 - melt), false);
        g.glow(sx, sy - 40, 250, M.alpha(M.mix(0x387060C0, 0x40C03070, fury), fade), true);

        // 垂下来没入地面的几根闲丝
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 4; i++) {
            float hx = sx + face * (-150 + i * 96) + 10 * M.sin(age * 1.4f + i), top = sy - 140 + 40 * (i % 2);
            thread(m, hx, top, hx - 30, sy + 330, 0.28f * fade, i * 0.31f);
        }
        m.end();

        // 后手和十字提架
        Puppet d = puppet(g, Puppet.PUPPETEER, sx, sy, U, melt);
        d.at(0, 0, 0, face, 1);
        float slump = state == FALL ? M.clamp((t - 0.55f) / 1.35f, 0, 1) : 0;
        d.at(0, -3.2f * slump * slump, 0.42f * M.smooth(0, 1, slump)); // 整个人往前栽、往下塌
        d.at(0, 0, 0.04f * M.sin(age * 0.9f) - 0.05f - 0.5f * melt);
        d.reach(0.82f, 1.05f, fx, fy, 1.84f, 1.70f, -1);
        float ex = d.ex, ey = d.ey, hx = d.hx, hy = d.hy;
        d.bone(ChiefArt.P_UPPER_R, 0.82f, 1.05f, ex, ey, 0.72f * shade, false);
        d.bone(ChiefArt.P_FORE_R, ex, ey, hx, hy, 0.72f * shade, false);
        float tilt = -0.20f + 0.10f * M.sin(age * 1.1f) + sway * 0.3f + (act == WIRES ? 0.9f * M.smooth(0.1f, wind - 0.2f, at) : 0) - 2.4f * melt;
        d.push();
        d.at(hx - 1.15f * M.sin(tilt), hy + 1.15f * M.cos(tilt) - 3.5f * melt * melt, tilt);
        d.put(ChiefArt.P_CROSS, 0.9f * shade);
        crossLX = d.sx(-1.82f, 0);
        crossLY = d.sy(-1.82f, 0);
        crossRX = d.sx(1.82f, 0);
        crossRY = d.sy(1.82f, 0);
        d.pop();
        d.push();
        d.at(hx, hy, -0.5f);
        d.put(ChiefArt.P_FIST, 0.8f * shade);
        d.pop();

        // 长袍下摆：越往下飘得越开
        final float t = age, lean = sway * 0.3f, m2 = melt;
        d.push();
        d.at(-0.09f, -1.24f, 0);
        d.grid(ChiefArt.P_SKIRT, 9, 9, p -> {
            float low = Math.max(0, -p[1]) / 4.8f;
            p[0] += low * low * (0.55f * M.sin(t * 2.3f + p[1] * 1.3f + p[0] * 0.8f) - 0.45f + lean * 4) + m2 * p[0] * low;
            p[1] += low * 0.18f * M.sin(t * 2.9f + p[0] * 2.1f) + m2 * low * 1.4f;
            p[2] = 1 - 0.1f * low;
        });
        d.pop();
        d.push();
        d.at(0, 1.40f, 0);
        d.put(ChiefArt.P_TORSO, shade);
        d.pop();
        d.push();
        d.at(0.02f, 1.33f - 0.6f * melt, 0.07f * M.sin(age * 1.6f) - sway * 0.5f - 1.4f * melt + (act == CURTAIN && !behind ? 0.2f * veil : 0));
        d.put(mask > 0.5f ? ChiefArt.P_CRY : ChiefArt.P_SMILE, 1);
        float maskX = d.sx(0, 0.75f), maskY = d.sy(0, 0.75f);
        d.pop();

        // 前手：爪子朝下张着
        d.reach(-0.80f, 1.02f, nx, ny, 1.84f, 1.70f, 1);
        float ax = d.ex, ay = d.ey, bx = d.hx, by = d.hy;
        d.bone(ChiefArt.P_UPPER_L, -0.80f, 1.02f, ax, ay, shade, false);
        d.bone(ChiefArt.P_FORE_L, ax, ay, bx, by, shade, false);
        d.push();
        float aim2 = -0.28f + 0.12f * M.sin(age * 3.1f) - (act == CURTAIN ? 1.1f * M.smooth(wind - 0.2f, wind + 0.1f, at) : 0);
        d.at(bx, by, aim2);
        d.put(ChiefArt.P_CLAW, shade);
        float[] fingers = {-0.70f, -1.14f, -0.32f, -1.52f, 0.10f, -1.55f, 0.58f, -1.08f};
        for (int i = 0; i < 4; i++) {
            tip[i * 2] = d.sx(fingers[i * 2], fingers[i * 2 + 1]);
            tip[i * 2 + 1] = d.sy(fingers[i * 2], fingers[i * 2 + 1]);
        }
        d.pop();
        d.end();

        if (state == FALL) {
            unstrung(g, maskX, maskY);
            return;
        }
        if (melt > 0.15f) return;
        // 指尖垂下的丝
        m.begin(g);
        for (int i = 0; i < 4; i++) {
            float swing = 16 * M.sin(age * 2.2f + i * 1.3f);
            thread(m, tip[i * 2], tip[i * 2 + 1], tip[i * 2] + swing - 26, tip[i * 2 + 1] + 240 + 26 * i, 0.75f * fade, i * 0.23f);
        }
        thread(m, crossLX, crossLY, tip[0], tip[1], 0.35f * fade, 0.6f);
        m.end();
        dolls(g, fade);
        // 面具后的眼
        float hot = (act >= 0 && at < wind ? charge : 0.25f) * fade;
        g.glow(maskX, maskY, 18 + 34 * hot, M.alpha(angry ? 0xFFFF4A80 : 0xFFC8A8FF, 0.35f + 0.5f * hot), true);
    }

    @Override
    void crumble(float px, float py) {
        game.motes.burst(Motes.SPARK, px, py, 9, 520, game.hero.vx, 4.4f, 0.7f, 0xFFFFF0FF, 0xFFC890FF);
        game.motes.burst(Motes.CHIP, px, py, 5, 360, game.hero.vx, 9, 1.0f, 0xFF3A2C4A, 0xFF150E20);
    }

    @Override
    void shatter() {
        game.motes.burst(Motes.CHIP, x, y - 90, 34, 760, game.hero.vx, 14, 1.2f, 0xFF4A3A5C, 0xFF150E20);
        game.motes.burst(Motes.SPARK, x, y - 40, 40, 1000, game.hero.vx, 5, 0.9f, 0xFFF4ECFF, 0xFFB070FF);
    }

    /** 散架：提架上的丝一根根崩断、甩开，两个小偶摔下去，瓷面具碎成片 */
    private void unstrung(Gfx g, float maskX, float maskY) {
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 12; i++) {
            float a = t - i * 0.11f;
            if (a <= 0 || a > 0.9f) continue;
            boolean left = i % 2 == 0;
            float ax = M.lerp(crossLX, crossRX, M.hash(i * 3 + 1)), ay = M.lerp(crossLY, crossRY, M.hash(i * 3 + 1));
            float len = 200 + 240 * M.hash(i), side = left ? -1 : 1, fade = M.smooth(0.9f, 0.35f, a), px = ax, py = ay;
            for (int k = 1; k <= 10; k++) { // 崩断的丝像鞭子一样抽一下再垂下来
                float q = k / 10f, whip = M.sin(q * 7 - a * 22) * 90 * q * M.smooth(0.7f, 0, a);
                float qx = ax + side * len * q * M.smooth(0, 0.3f, a) * 0.7f + whip, qy = ay + len * q * (0.2f + 0.8f * M.smooth(0.1f, 0.8f, a)) - 150 * q * M.smooth(0.3f, 0, a);
                m.line(px, py, qx, qy, 3.0f * (1 - q) + 1, 3.0f * (1 - q) + 0.8f, M.alpha(0xFFF4ECFF, 0.95f * fade), M.alpha(0xFFF4ECFF, 0.95f * fade));
                px = qx;
                py = qy;
            }
            if (a < 0.16f) m.disc(ax, ay, 16 * (1 - a / 0.16f), M.alpha(0xFFFFFFFF, 1));
        }
        float shatter = t - 0.9f;
        if (shatter > 0) for (int i = 0; i < 22; i++) { // 面具的碎片
            float an = M.hash(i * 5) * M.TAU, far = 90 + 260 * M.hash(i * 7 + 2), px = maskX + M.cos(an) * far * shatter, py = maskY + M.sin(an) * far * shatter * 0.7f + 330 * shatter * shatter;
            float turn = shatter * (5 + 8 * M.hash(i)) + i, r = 7 + 13 * M.hash(i * 11), fade = M.smooth(1.4f, 0.7f, shatter);
            m.tri(px + r * M.cos(turn), py + r * M.sin(turn), px + r * M.cos(turn + 2.3f), py + r * M.sin(turn + 2.3f), px + r * 0.6f * M.cos(turn + 4.2f), py + r * 0.6f * M.sin(turn + 4.2f), M.alpha(i % 4 == 0 ? 0xFFB89CC8 : 0xFFF8F0FF, fade));
        }
        m.end();
        if (shatter > 0) g.glow(maskX, maskY, 60 + 300 * shatter, M.alpha(0xFFD8B0FF, 0.8f * M.smooth(0.5f, 0, shatter)), true);
        for (int i = 0; i < 2; i++) { // 两个小偶没了线，打着转摔下去
            float a = Math.max(0, t - 0.25f - 0.3f * i);
            if (a > 1.4f) continue;
            float px = (i == 0 ? crossLX : crossRX) + (i == 0 ? -110 : 120) * a, py = (i == 0 ? crossLY : crossRY) + 150 + 50 * i - 90 * a + 460 * a * a;
            Puppet d = puppet(g, Puppet.PUPPETEER, px, py, 34, 0);
            d.at(0, 0, (i == 0 ? 4.5f : -5.5f) * a);
            figure(d, t * 2.4f + i * 3, 1.1f, 0.8f);
            d.end();
        }
    }

    /** 提架两端吊着的两个小偶，一荡一荡 */
    private void dolls(Gfx g, float fade) {
        if (act == PUPPETS || fade < 0.3f) return;
        Mesh m = game.mesh.begin(g);
        float[] at2 = {crossLX, crossLY, crossRX, crossRY};
        float[] px = new float[2], py = new float[2];
        for (int i = 0; i < 2; i++) {
            float swing = 0.30f * M.sin(age * 1.9f + i * 2.6f) + sway, len = 150 + 50 * i;
            px[i] = at2[i * 2] + M.sin(swing) * len;
            py[i] = at2[i * 2 + 1] + M.cos(swing) * len;
            thread(m, at2[i * 2], at2[i * 2 + 1], px[i], py[i] - 6, 0.7f * fade, i * 0.4f);
        }
        m.end();
        for (int i = 0; i < 2; i++) {
            Puppet d = puppet(g, Puppet.PUPPETEER, px[i], py[i], 30, 0);
            d.alpha = fade;
            figure(d, age * 1.6f + i * 3, 0.35f, 0.72f);
            d.end();
        }
    }

    /** 一个小偶：原点在脖子；swing 是手脚甩多开。一节一节地动，像被线扯着 */
    private void figure(Puppet d, float time, float swing, float shade) {
        float step = (float) Math.floor(time * 11) / 11 * 9, a = M.sin(step) * swing, b = M.sin(step + 2.2f) * swing;
        d.push();
        d.at(0.20f, -1.02f, b * 1.4f);
        d.put(ChiefArt.D_LEG, shade * 0.7f);
        d.pop();
        d.push();
        d.at(-0.16f, -1.02f, a * 1.4f);
        d.put(ChiefArt.D_LEG, shade);
        d.pop();
        d.push();
        d.at(0.28f, -0.14f, -0.7f + b);
        d.put(ChiefArt.D_ARM, shade * 0.7f);
        d.pop();
        d.put(ChiefArt.D_TORSO, shade);
        d.push();
        d.at(0.02f, 0.02f, 0.18f * M.sin(step * 0.7f));
        d.put(ChiefArt.D_HEAD, Math.min(1, shade * 1.15f));
        d.pop();
        d.push();
        d.at(-0.28f, -0.16f, 0.0f);
        d.at(0, 0, a * 0.8f - 0.9f, -1, 1);
        d.put(ChiefArt.D_ARM, shade);
        d.push();
        d.at(0.52f, -0.80f, 1.0f);
        d.put(ChiefArt.D_SWORD, shade);
        d.pop();
        d.pop();
    }

    // ---------------------------------------------------------------- 路前头的：布景板、傀儡、幕布、刀丝

    @Override
    void drawNear(Gfx g, View v) {
        for (Peril p : game.perils) {
            if (!p.live || p.kind != Peril.FLAT || p.note == 1) continue;
            panel(g, v, p);
        }
        for (Peril p : game.perils) if (p.live && p.kind == Peril.PUPPET) walker(g, v, p);
        if (act == WIRES) wires(g, v);
        if (veil > 0.01f) curtain(g, v);
        if (act == CURTAIN && behind && at < wind) game.gear.lane(g, v, game.hero.x + 420, lanes[0], M.smooth(VEIL, wind, at));
    }

    /** 一面布景板。斜着看过去压窄了些，后头衬一层暗的当厚度 */
    private void panel(Gfx g, View v, Peril p) {
        float shown = p.age - (p.wind - DROP);
        if (shown < 0) return;
        boolean door = p.note == 2;
        float u = M.clamp(shown / DROP, 0, 1), fall = 1 - u * u, bounce = u >= 1 ? 0 : -22 * M.sin(M.PI * M.smooth(0.78f, 1, u));
        float gy = game.road.hill(p.x);
        if (gy <= Road.NONE) gy = game.footing;
        float px = v.sx(p.x, 0), foot = v.sy(gy, 0) + 8, px0 = px, py = foot - 760 * fall + bounce;
        int part = door ? ChiefArt.F_DOOR : ChiefArt.F_WINDOW;
        float k = door ? 100 : 110, top = py - (door ? 723 : 659);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 2; i++) { // 吊着它的两根绳
            float rx = px0 + (i == 0 ? -150 : 150);
            m.line(rx, -80, rx, top + 60, 4, 4, 0xC0403038, 0xFF7A6458);
        }
        m.end();
        if (u < 1) game.gear.pool(g, v, p.x, gy + 6, 220 * u + 60, M.alpha(0xFF000000, 0.6f * u));
        for (int pass = 0; pass < 2; pass++) {
            Puppet d = puppet(g, Puppet.FLATS, px + (pass == 0 ? 20 : 0), py - (pass == 0 ? 4 : 0), k, 0);
            d.at(0, 0, 0, 0.62f, 1);
            d.put(part, pass == 0 ? 0.34f : 0.96f);
            d.end();
        }
        // 开口镶一圈亮：往哪儿钻一眼就知道
        float near = M.clamp(1 - (p.x - game.hero.x - 60) / 700, 0, 1), a = (0.45f + 0.45f * near) * u;
        float halfW = door ? 76 : 89, lo = foot - 8 - (door ? 0 : Peril.SILL), hi = foot - 8 - (door ? Peril.DOOR - 4 : Peril.LINTEL);
        int c = M.alpha(door ? 0xFFFF9A50 : 0xFFFF5A9A, a);
        g.lumen(true);
        m.begin(g);
        m.line(px - halfW, hi, px + halfW, hi, 4.5f, c);
        m.line(px - halfW, hi, px - halfW, door ? foot - 6 : lo, 3, c);
        m.line(px + halfW, hi, px + halfW, door ? foot - 6 : lo, 3, c);
        if (!door) m.line(px - halfW, lo, px + halfW, lo, 4.5f, c);
        m.end();
        g.lumen(false);
        g.glow(px, (lo + hi) / 2, door ? 80 : 150, M.alpha(c, a * 0.35f), true);
        if (shown >= DROP && shown < DROP + 1 / 30f) {
            game.fx.dust(p.x, gy, 0.8f, 0);
            game.jolt(0.35f, 1);
        }
    }

    /** 走过来的傀儡：线吊在偶师的提架上 */
    private void walker(Gfx g, View v, Peril p) {
        float lower = M.clamp((p.age - (p.wind - 0.75f)) / 0.62f, 0, 1);
        if (p.age < p.wind - 0.75f) return;
        float gy = game.road.hill(p.x);
        if (gy <= Road.NONE) gy = game.footing;
        boolean high = p.note == 1;
        float px = v.sx(p.x, 0), bob = high ? 14 * M.sin(p.age * 6) : 6 * Math.abs(M.sin(p.age * 14)), neck = v.sy(gy, 0) - (high ? 74 : 0) - 2.70f * DOLL - bob - (1 - lower * lower) * 420;
        Mesh m = game.mesh.begin(g);
        float tx = v.sx(x, 0) - 90, ty = v.sy(y, 0) - 150;
        thread(m, px, neck - 26, tx, ty, 0.85f, p.seed * 0.01f);
        thread(m, px - 30, neck + 46, tx - 40, ty, 0.5f, 0.3f);
        thread(m, px + 26, neck + 46, tx + 30, ty, 0.5f, 0.7f);
        m.end();
        g.glow(px, neck + 46, 118, M.alpha(0xFF12061E, 0.62f), false); // 先压一层暗，亮背景前头也看得清
        g.glow(px, neck + 40, 104, M.alpha(0xFFB02868, 0.50f), false);
        g.glow(px, neck + 40, 78, M.alpha(0xFFE878B0, 0.42f), true);
        Puppet d = puppet(g, Puppet.PUPPETEER, px, neck, DOLL, 0);
        d.outline = 3f;
        d.charge = 0.9f; // 描边换成暖色，跟偶师自己的冷色分开
        d.at(0, 0, high ? 0.45f + 0.15f * M.sin(p.age * 5) : 0.16f);
        figure(d, p.age * (high ? 0.6f : 1.4f), high ? 0.35f : 0.75f, 1);
        d.end();
        g.glow(px - 10, neck - 22, 20, M.alpha(0xFFFF5A8A, 0.95f), true);
    }

    /** 半血后的刀丝：抬手时一根根从提架绷到路面那一层，扫过去那一下雪亮 */
    private void wires(Gfx g, View v) {
        float gy = game.road.hill(game.hero.x);
        if (gy <= Road.NONE) gy = game.footing;
        float right = v.sx(game.hero.x + 620, 0), left = v.sx(game.hero.x - 560, 0);
        for (int i = 0; i < count; i++) {
            float due = wind + i * beat, s = at - due;
            if (s < -0.6f || s > 0.34f) continue;
            boolean high = lanes[i] == HIGH;
            float grow = M.smooth(-0.6f, -0.18f, s), snap = s >= 0 ? M.smooth(0.34f, 0.02f, s) : 0, live = s < 0 ? 1 : snap;
            float low = v.sy(gy + (high ? 60 : -2), 0), top = v.sy(gy + (high ? 206 : 58), 0), x1 = M.lerp(right, left, grow);
            int tone = high ? 0xFFFF4A94 : 0xFFFF9A48;
            Mesh m = game.mesh.begin(g);
            // 这一层的范围：抬手时淡淡一层，扫过去那一下亮透
            float band = s < 0 ? 0.16f * grow : 0.55f * snap;
            m.quad(x1, low, right, low, right, (low + top) / 2, x1, (low + top) / 2, M.alpha(tone, 0), M.alpha(tone, 0), M.alpha(tone, band), M.alpha(tone, band));
            m.quad(x1, (low + top) / 2, right, (low + top) / 2, right, top, x1, top, M.alpha(tone, band), M.alpha(tone, band), M.alpha(tone, 0), M.alpha(tone, 0));
            final int wires = 4;
            for (int k = 0; k < wires; k++) {
                float q = (k + 0.5f) / wires, wy = M.lerp(low, top, q), tilt = (k % 2 == 0 ? 1 : -1) * 7;
                float amp = s < 0 ? 4.5f * grow * M.sin(age * 55 + k * 2.3f) : 13 * snap * M.sin(s * 90 + k);
                thread(m, crossLX, crossLY, right, wy - tilt, 0.85f * grow * live, k * 0.21f + i * 0.4f);
                m.additive(true);
                float px = right, py = wy - tilt;
                for (int n = 1; n <= 14; n++) {
                    float t = n / 14f, nx = M.lerp(right, x1, t), ny = wy + tilt * (2 * t - 1) * grow - tilt * (1 - grow) + amp * M.sin(M.PI * t * 2);
                    int halo = M.alpha(tone, (s < 0 ? 0.20f * grow : 0.55f * snap)), core = M.alpha(M.mix(tone, 0xFFFFFFFF, s < 0 ? 0.55f : 0.85f), (s < 0 ? 0.55f + 0.4f * grow : snap));
                    m.line(px, py, nx, ny, 11 + 9 * snap, 11 + 9 * snap, halo, halo);
                    m.line(px, py, nx, ny, 1.8f + 3 * snap, 1.8f + 3 * snap, core, core);
                    px = nx;
                    py = ny;
                }
                m.additive(false);
            }
            if (snap > 0) { // 刀光：几道斜着的亮痕
                m.additive(true);
                for (int n = 0; n < 9; n++) {
                    float cx = M.lerp(left, right, M.hash(n * 5 + i * 31 + 1)), cy = M.lerp(low, top, M.hash(n * 11 + i * 17 + 2)), len = (30 + 46 * M.hash(n + 7)) * snap;
                    m.line(cx, cy, cx + len, cy - len * 0.42f, 3.5f * snap, 0.2f, M.alpha(0xFFFFFFFF, snap), M.alpha(tone, 0));
                    m.line(cx, cy, cx - len, cy + len * 0.42f, 3.5f * snap, 0.2f, M.alpha(0xFFFFFFFF, snap), M.alpha(tone, 0));
                }
                m.additive(false);
            }
            m.end();
            for (int k = 0; k < wires; k++) { // 丝头上一星寒光
                float wy = M.lerp(low, top, (k + 0.5f) / wires), tw = 0.6f + 0.4f * M.sin(age * 23 + k * 2);
                g.glow(x1, wy, 16 * tw * live, M.alpha(0xFFFFF4FF, 0.9f * live), true);
            }
        }
    }

    /** 一幅丝绒幕：从天上直落下来把他裹住 */
    /** 戏台上的大幕：从天上落下来把他一裹。一道道褶子有明有暗，下摆是弧的、滚金边、坠流苏，顶上一排帷头 */
    private void curtain(Gfx g, View v) {
        final int folds = 7, per = 6, cols = folds * per, rows = 8;
        float cx = v.sx(x, 0), drop = M.smooth(0, 0.75f, veil), a = M.smooth(0, 0.22f, veil);
        float top = -70, bottom = M.lerp(-30, v.sy(base, 0) + 16, drop), wide = 400 * (0.62f + 0.38f * M.smooth(0.2f, 1, veil));
        g.glow(cx, (bottom + top) / 2 + 120, wide, M.alpha(0xFF3A0420, 0.55f * a), false);
        Mesh m = game.mesh.begin(g);
        float[] px = new float[(cols + 1) * (rows + 1)], py = new float[px.length];
        int[] c = new int[px.length];
        for (int i = 0; i <= cols; i++) {
            float u = i / (float) cols, in = (i % per) / (float) per; // in：在这一道褶里走到哪儿
            float lit = 0.5f + 0.5f * M.cos(in * M.PI * 2 - 1.2f), spark = lit * lit * lit * lit;
            float scallop = 20 * M.sin(M.PI * in) + 5 * M.sin(age * 4 + u * 17);
            for (int j = 0; j <= rows; j++) {
                float t = j / (float) rows, sway = (11 * M.sin(age * 4.4f + t * 4.2f + u * 7) + 7 * M.sin(age * 2.1f - u * 13)) * t * t;
                int n = i * (rows + 1) + j;
                px[n] = cx + (u - 0.5f) * wide * (0.82f + 0.26f * t * (float) Math.sqrt(t)) + sway;
                py[n] = M.lerp(top, bottom, t) + scallop * t * t * t * t;
                int col = M.mix(M.mix(0xFF2A0316, 0xFF8E1440, lit), 0xFFE05A80, spark * 0.7f * (1 - 0.5f * t));
                col = M.mix(col, 0xFF12020C, 0.42f * t * t + 0.5f * M.smooth(0.3f, 0.0f, t) + 0.45f * Math.abs(u - 0.5f) * Math.abs(u - 0.5f) * 2);
                c[n] = M.alpha(col, a);
            }
        }
        for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++) {
            int p0 = i * (rows + 1) + j, p1 = (i + 1) * (rows + 1) + j;
            m.quad(px[p0], py[p0], px[p1], py[p1], px[p1 + 1], py[p1 + 1], px[p0 + 1], py[p0 + 1], c[p0], c[p1], c[p1 + 1], c[p0 + 1]);
        }
        int gold = M.alpha(0xFFE8BC68, a), pale = M.alpha(0xFFFFEFC0, a), dim = M.alpha(0xFF8A5A24, a);
        for (int i = 0; i < cols; i++) { // 两道金边贴着下摆走
            int p0 = i * (rows + 1) + rows, p1 = (i + 1) * (rows + 1) + rows;
            m.line(px[p0], py[p0], px[p1], py[p1], 6, 6, gold, gold);
            m.line(px[p0], py[p0] - 14, px[p1], py[p1] - 14, 2, 2, dim, dim);
        }
        for (int i = 0; i <= folds; i++) { // 每两道褶之间坠一穗
            int n = i * per * (rows + 1) + rows;
            float tx = px[n], ty = py[n], sw = 5 * M.sin(age * 5 + i * 1.9f);
            m.line(tx, ty, tx + sw * 0.4f, ty + 12, 2.5f, 2, gold, gold);
            m.disc(tx + sw * 0.4f, ty + 14, 5.5f, pale);
            for (int k = -2; k <= 2; k++) m.line(tx + sw * 0.4f, ty + 16, tx + sw + k * 3.5f, ty + 36, 2.4f, 0.6f, gold, M.alpha(0xFFE8BC68, 0.2f * a));
        }
        // 帷头：一排垂下来的弧，压着幕的上沿
        float hang = v.sy(base, 0) - 470 + (1 - drop) * -90, half = wide * 0.45f;
        for (int k = 0; k < 4; k++) {
            float l = cx - half + k * half / 2, r = l + half / 2;
            for (int i = 0; i < 10; i++) {
                float q0 = i / 10f, q1 = (i + 1) / 10f, x0 = M.lerp(l, r, q0), x1 = M.lerp(l, r, q1);
                float y0 = hang + 46 * M.sin(M.PI * q0), y1 = hang + 46 * M.sin(M.PI * q1);
                int up = M.alpha(0xFF3A0620, a), low0 = M.alpha(M.mix(0xFF5A0A2C, 0xFFC03464, M.sin(M.PI * q0)), a), low1 = M.alpha(M.mix(0xFF5A0A2C, 0xFFC03464, M.sin(M.PI * q1)), a);
                m.quad(x0, top, x1, top, x1, y1, x0, y0, up, up, low1, low0);
                m.line(x0, y0, x1, y1, 4, 4, gold, gold);
                m.line(x0, y0 - 13, x1, y1 - 13, 1.6f, 1.6f, dim, dim);
            }
            m.disc(l, hang, 8, gold);
            m.disc(l, hang, 4, pale);
        }
        m.disc(cx + half, hang, 8, gold);
        m.disc(cx + half, hang, 4, pale);
        m.end();
        for (int i = 0; i < 9; i++) { // 金线上的一点点反光
            float q = (age * 0.6f + i * 0.37f) % 1, tw = M.sin(M.PI * q);
            int n = (int) (M.hash(i * 7 + 3) * cols) * (rows + 1) + rows;
            g.glow(px[n], py[n], 9 * tw, M.alpha(0xFFFFE9A8, a * tw), true);
        }
    }
}
