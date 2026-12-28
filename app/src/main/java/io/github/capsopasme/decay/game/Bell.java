package io.github.capsopasme.decay.game;

/**
 * 熔钟：一口活过来的裂钟。右拳抡起来是要敲钟——一记钟声一道声环，踩着拍子跳（半血以后高低交错）；
 * 链锤往后一扬是要横扫；嘴里冒火是要吐熔团，能斩回去。敲得太狠裂纹烧到顶，它会哑火坠下来，这时候打它最疼。
 */
final class Bell extends Titan {
    private static final int TOLL = 0, SWING = 1, SPIT = 2, STUN = 3;
    private static final float U = 34, TRAVEL = 0.74f;
    /** 链锤：环到锤心多远 */
    private static final float LEVER = 2.37f;

    /** 裂纹攒了多热、哑火几成、钟身晃的角度和角速度 */
    private float heat, dim, rock, rockV, shown;
    private int strikes, struck;
    private float beat;
    private final int[] lanes = new int[4];
    /** 右拳、左爪的腕子（单位，钟身上的坐标） */
    private float fx, fy, lx, ly;
    /** 链锤：离主角多远、离地多高（像素）；held 是链子攥在左爪里几成 */
    private float mx, my, held;
    private float ripple;

    Bell(Skim game) {
        super(game, BELL);
    }

    @Override
    void enter() {
        heat = dim = rock = rockV = held = shown = 0;
        struck = strikes = 0;
        ripple = 9;
        fx = 6.2f;
        fy = 3.2f;
        lx = -7.6f;
        ly = -1.6f;
        mx = 1340;
        my = 500;
    }

    @Override
    float homeX() {
        return 570 + 26 * M.sin(age * 0.7f);
    }

    @Override
    float homeY() {
        return 338 + 15 * M.sin(age * 1.3f);
    }

    @Override
    float muzzleX() {
        return -0.79f * U;
    }

    @Override
    float muzzleY() {
        return 0.94f * U;
    }

    @Override
    float girth() {
        return 138;
    }

    @Override
    float soft() {
        return dim > 0.5f ? 2.4f : 1;
    }

    @Override
    float plan() {
        float g = gap();
        if (want < 0 && heat >= (angry ? 1.9f : 2.3f)) { // 敲过头了，自己先哑
            heat = 0;
            queue(STUN, LOW, 0.2f);
            return 0.7f;
        }
        int m = roll(TOLL, SWING, SPIT);
        if (m == SPIT) {
            int n = angry ? 4 : 3;
            for (int i = 0; i < n; i++) queue(SPIT, flip(), i * g);
        } else if (m == SWING) {
            queue(SWING, flip(), 0);
            queue(SWING, flip(), 0);
        } else queue(m, LOW, 0);
        return 0.9f;
    }

    @Override
    void begin() {
        switch (act) {
            case TOLL: {
                wind = tell(1.20f);
                beat = gap();
                strikes = angry ? 4 : 3;
                struck = 0;
                int first = angry ? flip() : LOW;
                for (int i = 0; i < strikes; i++) {
                    lanes[i] = angry && i % 2 == 1 ? 1 - first : first;
                    wave(wind + i * beat, lanes[i], TRAVEL);
                }
                aim = lanes[0];
                tail = (strikes - 1) * beat + 0.55f;
                heat += 1;
                break;
            }
            case SWING:
                wind = tell(1.28f);
                swing(wind, aim);
                tail = 0.5f;
                heat += 0.4f;
                break;
            case SPIT:
                wind = 0.66f;
                tail = 0.12f;
                heat += 0.2f;
                break;
            default:
                wind = 0.01f;
                tail = 3.4f;
                return;
        }
        warn(aim);
    }

    @Override
    void release() {
        if (act == SPIT) shoot(Peril.MAGMA, aim, 1.7f);
        else if (act == SWING) {
            game.tune.play(Cue.SLASH, 3);
            game.jolt(0.5f, 2);
        } else if (act == STUN) {
            game.tune.play(Cue.TOLL, 1);
            game.jolt(0.8f, 3);
            game.lens.wave(x, y, 220, 24);
            game.motes.ring(x, y, 360, 0.5f, 18, game.hero.vx, 0xFFB8C8FF);
            game.motes.burst(Motes.CHIP, x, y - 60, 22, 620, game.hero.vx, 12, 0.9f, 0xFF5A3A28, 0xFF241814);
        }
    }

    /** 拳头砸在钟身上的那一下 */
    private void strike() {
        rockV -= 2.5f;
        ripple = 0;
        float px = x + 3.4f * U, py = y + 0.4f * U;
        game.motes.ring(px, py, 280, 0.4f, 14, game.hero.vx, 0xFFFFC070);
        game.motes.burst(Motes.SPARK, px, py, 20, 760, game.hero.vx, 5, 0.45f, 0xFFFFB040, 0xFFFFF0C8);
        game.lens.wave(x, y, 240, 28);
        game.jolt(0.55f, 2);
        game.tune.play(Cue.TOLL, 0);
    }

    @Override
    void perform(float dt) {
        float wantX = homeX(), wantY = homeY(), rate = 2.6f;
        if (act == SWING) {
            wantX = at < wind + 0.25f ? 420 : homeX();
            wantY -= at < wind + 0.25f ? 56 : 0;
            rate = 3.2f;
        } else if (act == SPIT) wantY += aim == LOW ? -46 : 6;
        else if (act == STUN && at < tail - 0.55f) { // 坠下来，凑到跟前
            wantX = 290;
            wantY = 168 + 5 * M.sin(age * 2.2f);
            rate = 3.0f;
        }
        off = M.approach(off, wantX, rate, dt);
        lift = M.approach(lift, wantY, act == STUN ? 3.2f : 4, dt);
    }

    @Override
    void follow(float dt) {
        rockV += (-58 * rock - 3.2f * rockV) * dt;
        rock += rockV * dt;
        ripple += dt;
        dim = M.approach(dim, act == STUN && at < tail - 0.45f ? 1 : 0, 6, dt);
        shown = M.approach(shown, M.clamp(heat / 2.4f, 0, 1) * (1 - dim), 4, dt);
        if (act == TOLL) while (struck < strikes && at >= wind + struck * beat) {
            strike();
            if (++struck < strikes) warn(lanes[struck]);
        }

        float tx = 6.2f + 0.2f * M.sin(age * 1.7f), ty = 3.0f + 0.3f * M.sin(age * 2.1f);
        boolean crisp = false;
        if (act == TOLL) { // 抡高、砸下、弹回去
            int i = (int) M.clamp((float) Math.floor((at - wind + beat * 0.55f) / beat), 0, strikes - 1);
            float s = at - (wind + i * beat);
            if (i == 0 && s < -0.5f) {
                float q = M.smooth(0.05f, 1, at / Math.max(0.1f, wind - 0.5f));
                tx = M.lerp(6.2f, 7.3f, q);
                ty = M.lerp(3.0f, 5.6f, q);
            } else if (s < -0.13f) {
                tx = 7.3f + 0.08f * M.sin(age * 46);
                ty = 5.6f;
            } else if (s < 0) {
                float q = (s + 0.13f) / 0.13f;
                tx = M.lerp(7.3f, 4.5f, q * q);
                ty = M.lerp(5.6f, 0.2f, q * q);
                crisp = true;
            } else {
                float q = M.smooth(0.07f, 0.55f, s);
                tx = M.lerp(4.5f, 7.1f, q);
                ty = M.lerp(0.2f, 5.3f, q);
                crisp = true;
            }
        }
        if (crisp) {
            fx = tx;
            fy = ty;
        } else {
            fx = M.approach(fx, tx, 9, dt);
            fy = M.approach(fy, ty - 2.6f * dim, 9, dt);
        }

        float hx = -7.6f + 0.25f * M.sin(age * 1.9f), hy = -1.6f + 0.35f * M.sin(age * 1.4f) - 2.2f * dim;
        float restX = off - 4.6f * U + 18 * M.sin(age * 1.6f) - rock * 260, restY = lift - 6.6f * U + 10 * M.sin(age * 2.3f) - 40 * dim, wantHeld = 0;
        if (act == SWING) {
            float u = at / wind, s = at - wind, level = aim == LOW ? 60 : 152;
            wantHeld = s < 0.34f ? 1 : 0;
            if (s < -0.16f) { // 往后上方扬起来
                hx = -5.2f + 1.6f * M.smooth(0, 0.8f, u);
                hy = 2.0f + 2.2f * M.smooth(0, 0.8f, u);
                float q = M.smooth(0, 0.75f, u);
                mx = M.approach(mx, M.lerp(restX, off + 190, q), 9, dt);
                my = M.approach(my, M.lerp(restY, level + 230, q), 9, dt);
            } else if (s < 0.22f) { // 一锤抡过去
                float q = M.clamp((s + 0.16f) / 0.34f, 0, 1);
                hx = -9.2f;
                hy = -0.8f;
                mx = M.lerp(off + 190, -560, q);
                float far = mx / 640;
                my = level + 200 * far * far;
            } else {
                mx = M.approach(mx, restX, 5, dt);
                my = M.approach(my, restY + Math.max(0, restX - mx) * 0.55f, 7, dt);
            }
        } else {
            mx = M.approach(mx, restX, 6, dt);
            my = M.approach(my, restY + Math.max(0, restX - mx) * 0.55f, 7, dt);
        }
        lx = M.approach(lx, hx, act == SWING ? 16 : 6, dt);
        ly = M.approach(ly, hy, act == SWING ? 16 : 6, dt);
        held = M.approach(held, wantHeld, 10, dt);
        if (state == FIGHT && game.rng.next() < 0.35f + 0.4f * shown) {
            if (dim > 0.5f) game.motes.emit(Motes.GLOW, x + game.rng.range(-110, 110), y + game.rng.range(-40, 150), game.hero.vx + game.rng.range(-50, 50), game.rng.range(90, 240), 11, 1.0f, 0x66C8C0B8);
            else game.motes.emit(Motes.SPARK, x + game.rng.range(-120, 120), y - game.rng.range(60, 160), game.hero.vx + game.rng.range(-60, 60), game.rng.range(-260, -60), 3.5f, 0.7f, 0xFFFF9030);
        }
    }

    // ---------------------------------------------------------------- 模样

    private final float[] links = new float[Gear.LINKS * 2];

    /** 两点之间垂下来的一段链子（画面坐标） */
    private void chain(Gfx g, float x0, float y0, float x1, float y1, float sag, float a) {
        int n = 16;
        float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2 + sag;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1f), q = 1 - u;
            links[i * 2] = q * q * x0 + 2 * q * u * cx + u * u * x1;
            links[i * 2 + 1] = q * q * y0 + 2 * q * u * cy + u * u * y1;
        }
        game.gear.chain(g, links, n, 23, M.alpha(M.mix(0xFFFFFFFF, 0xFF8A6A5A, dim * 0.6f), a));
    }

    private Puppet puppet(Gfx g, float sx, float sy, float melt, float c) {
        Puppet d = game.puppet.begin(g, Puppet.BELL, sx, sy, U);
        d.charge = c;
        d.flash = flash * 0.4f;
        d.rage = fury;
        d.melt = melt;
        d.alpha = 1 - M.smooth(0.55f, 1, melt);
        return d;
    }

    /** 整个身子吊在钟纽上晃 */
    private void sway(Puppet d) {
        d.at(0.8f, 6, rock + 0.03f * M.sin(age * 1.1f) + 0.10f * dim * M.sin(age * 3.1f));
        d.at(-0.8f, -6, 0);
    }

    private float shoulderX, shoulderY, elbowX, elbowY, wristX, wristY;

    private void solve(Puppet d, float sx, float sy, float tx, float ty, float upper, float fore, float side) {
        d.reach(sx, sy, tx, ty, upper, fore, side);
        shoulderX = sx;
        shoulderY = sy;
        elbowX = d.ex;
        elbowY = d.ey;
        wristX = d.hx;
        wristY = d.hy;
    }

    private float maceSX, maceSY;
    /** 钟身上几处裂得最亮的地方，和它们在画面上的位置 */
    private static final float[] CRACKS = {2.0f, 1.7f, 0.75f, -0.48f, 1.8f, -2.36f, -2.27f, -0.16f, 1.68f, 3.9f};
    private final float[] cr = new float[CRACKS.length];

    @Override
    void draw(Gfx g, View v) {
        float c = act >= 0 && at < wind ? charge : charge * 0.5f, melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0), fade = 1 - M.smooth(0.55f, 1, melt), shade = 1 - 0.34f * dim;
        float hot = M.clamp(Math.max(shown, c) + 0.5f * M.smooth(0.3f, 0, ripple), 0, 1) * (1 - dim);
        g.glow(sx, sy, 500, M.alpha(M.mix(M.mix(0x66D8601C, 0x80F03810, fury), 0x40506080, dim), 1 - melt), false);
        maceSX = v.sx(game.hero.x + mx, 0);
        maceSY = v.sy(base + my, 0);

        Puppet d = puppet(g, sx, sy, melt, 0.3f * hot);
        sway(d);
        d.push(); // 钟锤在钟口里荡
        d.at(1.3f, -2.9f, -0.24f + 0.16f * M.sin(age * 2.3f) * (1 - dim) - rock * 2.2f);
        d.put(TitanArt.Z_CLAPPER, 0.62f * shade);
        d.pop();
        solve(d, -2.7f, 1.2f, lx, ly, 2.84f, 5.0f, 1);
        d.bone(TitanArt.Z_UPPER_L, shoulderX, shoulderY, elbowX, elbowY, 0.86f * shade, false);
        float le0 = elbowX, le1 = elbowY, lw0 = wristX, lw1 = wristY, lsx = d.sx(wristX, wristY), lsy = d.sy(wristX, wristY);
        solve(d, 3.3f, 1.4f, fx, fy, 2.84f, 2.9f, -1);
        d.bone(TitanArt.Z_UPPER_R, shoulderX, shoulderY, elbowX, elbowY, 0.86f * shade, false);
        float re0 = elbowX, re1 = elbowY, rw0 = wristX, rw1 = wristY, rsx = d.sx(wristX, wristY), rsy = d.sy(wristX, wristY);
        float bsx = d.sx(-0.4f, -3.4f), bsy = d.sy(-0.4f, -3.4f), csx = d.sx(1.0f, 6.0f), csy = d.sy(1.0f, 6.0f);
        d.end();

        // 链锤的链子：平时拴在钟口底下，要抡的时候攥在左爪里
        float ax = M.lerp(bsx, lsx, held), ay = M.lerp(bsy, lsy, held), ex = maceSX - ax, ey = maceSY - ay, el = M.hypot(ex, ey) + 1e-3f;
        ex /= el;
        ey /= el;
        float ringX = maceSX - ex * LEVER * U, ringY = maceSY - ey * LEVER * U;
        chain(g, ax, ay, ringX, ringY, 56 * (1 - held) + 10, fade);

        d = puppet(g, sx, sy, melt, 0.3f * hot);
        sway(d);
        d.put(TitanArt.Z_BODY, shade);
        d.push();
        d.at(0.8f, 4.55f, 0);
        d.put(TitanArt.Z_CROWN, shade);
        d.pop();
        float eax = d.sx(-1.43f, 2.39f), eay = d.sy(-1.43f, 2.39f), ebx = d.sx(-0.21f, 2.40f), eby = d.sy(-0.21f, 2.40f), mox = d.sx(-0.74f, 0.94f), moy = d.sy(-0.74f, 0.94f);
        for (int i = 0; i < CRACKS.length; i += 2) {
            cr[i] = d.sx(CRACKS[i], CRACKS[i + 1]);
            cr[i + 1] = d.sy(CRACKS[i], CRACKS[i + 1]);
        }
        d.end();

        chain(g, csx, csy, rsx, rsy, 66, fade);

        d = puppet(g, sx, sy, melt, 0.2f * hot);
        sway(d);
        d.push();
        d.at(-2.75f, 1.9f, 0);
        d.put(TitanArt.Z_PAD_L, shade);
        d.pop();
        d.push();
        d.at(3.4f, 2.1f, 0);
        d.put(TitanArt.Z_PAD_R, shade);
        d.pop();
        d.bone(TitanArt.Z_FORE_L, le0, le1, lw0, lw1, shade, false);
        float dx = rw0 - re0, dy = rw1 - re1, dl = M.hypot(dx, dy) + 1e-4f;
        dx /= dl;
        dy /= dl;
        d.bone(TitanArt.Z_FORE_R, re0, re1, rw0, rw1, shade, false);
        float near = act == TOLL ? M.smooth(6.6f, 4.6f, fx) : 0; // 快砸到了，拳面转过去冲着钟
        float ux = M.lerp(dx, -0.94f, near), uy = M.lerp(dy, -0.34f, near), ul = M.hypot(ux, uy) + 1e-4f;
        d.bone(TitanArt.Z_FIST, rw0, rw1, rw0 + ux / ul * 1.28f, rw1 + uy / ul * 1.28f, shade, false);
        d.end();

        if (!(act == SWING && at > wind - 0.2f && at < wind + 0.3f)) mace(g, ex, ey, melt, shade, ringX, ringY);

        if (melt > 0) return;
        float flick = 0.86f + 0.14f * M.sin(age * 13);
        for (int i = 0; i < 5; i++) g.glow(cr[i * 2], cr[i * 2 + 1], 34 + 70 * hot, M.alpha(0xFFFF6A18, (0.14f + 0.34f * hot) * flick * (1 - dim)), true);
        g.glow(eax, eay, 16 + 26 * hot, M.alpha(0xFFFF9A20, (0.45f + 0.5f * hot) * (1 - dim)), true);
        g.glow(ebx, eby, 16 + 26 * hot, M.alpha(0xFFFF9A20, (0.45f + 0.5f * hot) * (1 - dim)), true);
        float spit = act == SPIT && at < wind ? at / wind : 0;
        g.glow(mox, moy, 40 + 34 * hot + 60 * spit, M.alpha(0xFFFF8A20, (0.22f + 0.3f * hot + 0.4f * spit) * (1 - dim)), true);
        if (dim > 0.05f) { // 哑了：眼睛熄掉，要害上一圈圈收拢的光标
            Mesh m = game.mesh.begin(g);
            m.oval(eax, eay, 10, 6, M.alpha(0xFF181010, dim), M.alpha(0xFF181010, dim));
            m.oval(ebx, eby, 9, 6, M.alpha(0xFF181010, dim), M.alpha(0xFF181010, dim));
            float q = 1 - age * 1.3f % 1;
            m.arc(sx, sy, 80 + 70 * q, 5, 0, M.TAU, false, M.alpha(0xFFFFF0C0, (1 - q) * 0.9f * dim));
            for (int i = 0; i < 3; i++) { // 头顶上转圈的火星
                float a = age * 4.4f + i * M.TAU / 3, px = sx + M.cos(a) * 92 + 20, py = sy - 7.6f * U + M.sin(a) * 22;
                m.disc(px, py, 6 + 2 * M.sin(a), M.alpha(0xFFFFE090, dim));
                m.disc(px, py, 2.4f, M.alpha(0xFFFFFFFF, dim));
            }
            m.end();
        }
        if (ripple < 0.5f) { // 钟身上荡开的两圈音纹
            float q = ripple / 0.5f;
            Mesh m = game.mesh.begin(g);
            for (int i = 0; i < 2; i++) {
                float k = M.clamp(q * 1.3f - 0.3f * i, 0, 1);
                if (k > 0) m.arc(sx, sy, 130 + 230 * k, 9 * (1 - k) + 1, M.PI * 0.62f, M.PI * 1.38f, true, M.alpha(0xFFFFD890, 0.8f * (1 - k)));
            }
            m.end();
        }
        if (act == SPIT && at < wind) game.gear.lane(g, v, x - 130, aim, at / wind);
    }

    /** 链锤本身；(ex,ey) 是链子拉过来的方向 */
    private void mace(Gfx g, float ex, float ey, float melt, float shade, float ringX, float ringY) {
        g.glow(maceSX, maceSY, 90, M.alpha(0x70FF7A20, 1 - melt), false);
        Puppet d = puppet(g, ringX, ringY, melt, act == SWING ? 0.5f * charge : 0);
        d.at(0, 0, (float) (Math.atan2(-ey, ex) - Math.atan2(-1.65f, -1.70f)));
        d.put(TitanArt.Z_MACE, shade);
        d.end();
    }

    /** 抡起来的那一锤画在路前头 */
    @Override
    void drawNear(Gfx g, View v) {
        if (!(act == SWING && at > wind - 0.2f && at < wind + 0.3f)) return;
        float s = M.clamp((at - wind + 0.16f) / 0.34f, 0, 1), hy = v.sy(base + (aim == LOW ? 60 : 152), 0), melt = melt();
        float nx = v.sx(game.hero.x + mx, 0), ny = v.sy(base + my, 0);
        if (at > wind - 0.14f) game.gear.streak(g, v.sx(game.hero.x + 900, 0), hy, nx + 70, ny, 74, 0xFFFF6A24, 0xFFFFE8C8, 0.75f * (1 - M.smooth(0.7f, 1, s)));
        float ax = v.sx(x - 6.0f * U, 0), ay = v.sy(y - 0.6f * U, 0), ex = nx - ax, ey = ny - ay, el = M.hypot(ex, ey) + 1e-3f;
        ex /= el;
        ey /= el;
        float ringX = nx - ex * LEVER * U, ringY = ny - ey * LEVER * U;
        chain(g, ax, ay, ringX, ringY, 10, 1);
        maceSX = nx;
        maceSY = ny;
        mace(g, ex, ey, melt, 1, ringX, ringY);
    }
}
