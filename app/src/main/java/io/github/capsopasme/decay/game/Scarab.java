package io.github.capsopasme.decay.game;

/**
 * 负日甲皇：一只推着小太阳的金甲虫。太阳往怀里一收是要推过来——低的跳、高的滑，一刀斩回去能把它的鞘翅砸开；
 * 两爪高举插进沙里是要刨地——石柱从地里顶出来，能踩上去，震波从底下过；鞘翅一张，露出背上的日心，
 * 这时候打它最疼。半血以后还会把太阳抛上天，下一阵火雨。
 */
final class Scarab extends Titan {
    private static final int ROLL = 0, DIG = 1, BARE = 2, SHOWER = 3, DAZED = 4;
    private static final float U = 31;
    /** 身子中心离地多高 */
    private static final float STAND = 174;
    /** 推过来的那颗太阳的半径 */
    private static final float BALL = 56;

    /** 鞘翅张开几成、怀里那颗太阳长到几成、步子、前身抬起几成、爪子插进地里几成 */
    private float open, sun, step, rear, dug;
    /** 怀里那颗在哪儿（单位） */
    private float sunX, sunY;
    private float stand, dazeRest;

    Scarab(Skim game) {
        super(game, SCARAB);
    }

    @Override
    void enter() {
        open = rear = dug = step = dazeRest = 0;
        sun = 1;
        sunX = -8.3f;
        sunY = -3.3f;
        stand = Road.NONE;
    }

    @Override
    float homeX() {
        return 660 + 28 * M.sin(age * 0.9f);
    }

    @Override
    float homeY() {
        return STAND + 4 * M.sin(age * 2.4f);
    }

    /** 光从背上的日心射出来，球从怀里推出去 */
    @Override
    float muzzleX() {
        return act == BARE ? -0.3f * U : -8.3f * U;
    }

    @Override
    float muzzleY() {
        return act == BARE ? 5.2f * U : -3.3f * U;
    }

    @Override
    float girth() {
        return 146;
    }

    @Override
    float soft() {
        return open > 0.6f ? 1.6f : 1;
    }

    @Override
    void caught(Peril p) {
        if (p.last != Peril.SUNBALL) {
            super.caught(p);
            return;
        }
        hit(42, p.x, p.y);
        game.motes.ring(p.x, p.y, 280, 0.42f, 18, game.hero.vx, 0xFFFFE0A0);
        game.motes.burst(Motes.SPARK, p.x, p.y, 26, 980, game.hero.vx, 6, 0.6f, 0xFFFFC850, 0xFFFFF4D0);
        game.jolt(0.8f, 3);
        game.lens.wave(p.x, p.y, 220, 30);
        if (state == FIGHT && act != DAZED && dazeRest <= 0) { // 自家的太阳砸回来，壳震开了
            daze(DAZED, 2.3f);
            dazeRest = 6.5f;
            game.stop(0.09f);
        }
    }

    @Override
    float plan() {
        float g = gap();
        int m = angry ? roll(ROLL, ROLL, DIG, BARE, SHOWER) : roll(ROLL, ROLL, DIG, BARE);
        if (m == ROLL) {
            int n = angry ? 3 : 2;
            for (int i = 0; i < n; i++) queue(ROLL, flip(), i * g * 1.1f);
        } else queue(m, m == BARE ? flip() : LOW, 0);
        return 0.9f;
    }

    @Override
    void begin() {
        switch (act) {
            case ROLL:
                wind = tell(1.22f);
                tail = 0.3f;
                break;
            case DIG: {
                wind = tell(1.20f);
                int n = angry ? 3 : 2;
                for (int i = 0; i < n; i++) quake(wind + 0.55f + i * gap(), 300, false);
                tail = 0.5f + n * gap();
                break;
            }
            case BARE:
                wind = tell(1.38f);
                ray(wind, aim, 0.30f);
                if (angry) ray(wind + gap(), 1 - aim, 0.30f);
                tail = angry ? gap() + 1.5f : 1.9f;
                break;
            case SHOWER: {
                wind = tell(1.40f);
                rain(wind, 4, gap(), 0);
                tail = 4 * gap() - 0.3f;
                break;
            }
            default:
                wind = 0.01f;
        }
        warn(aim);
    }

    @Override
    void release() {
        if (act == ROLL) {
            Peril p = shoot(Peril.SUNBALL, aim, BALL / 17);
            if (p != null) {
                p.low = aim == LOW ? BALL - 4 : 142;
                p.y = base + p.low;
                p.vx = game.hero.pace - 0.74f * Math.min(game.hero.pace, 940); // 这么大一颗，滚得比寻常弹幕沉些，给人留出挥刀的工夫
                room(p);
            }
            sun = 0;
            game.tune.play(Cue.WHOOSH, 1);
            game.jolt(0.45f, 2);
        } else if (act == DIG) {
            pillars();
            game.jolt(0.9f, 3);
            game.tune.play(Cue.SHOCK, 0);
            game.lens.wave(x - 200, base, 240, 30);
            game.motes.burst(Motes.CHIP, x - 210, base + 20, 30, 760, game.hero.vx, 13, 0.9f, 0xFFB08858, 0xFF4A3428);
            game.motes.ring(x - 210, base + 10, 340, 0.45f, 16, game.hero.vx, 0xFFFFC880);
        } else if (act == SHOWER) {
            game.tune.play(Cue.BEAM, 0);
            game.lens.wave(x, y + 260, 240, 26);
        }
    }

    /** 石柱一根根顶出来，正好等在每一道震波打过来的地方；顶上撒几颗碎光 */
    private void pillars() {
        Runner h = game.hero;
        float g = gap(), ground = game.road.hill(h.x + 300);
        int n = angry ? 3 : 2;
        for (int i = 0; i < n; i++) {
            float pace = Math.max(300, h.pace), when = 0.55f + i * g + 300 * Math.max(1, pace / 940) / (0.8f * pace), mid = h.x + pace * when;
            float gy = game.road.hill(mid);
            if (gy > Road.NONE) ground = gy;
            else if (ground <= Road.NONE) ground = game.footing;
            Road.Slab s = game.road.ledge(Road.STELE, mid - 165, mid + 165, ground + 138, game.rng.next());
            s.drop = 168 + 30 * i;
            for (int k = 0; k < 3; k++) game.loot(Loot.GLINT, mid - 90 + 90 * k, ground + 196 + (k == 1 ? 14 : 0));
        }
    }

    @Override
    void perform(float dt) {
        float wantX = homeX(), wantY = homeY(), rate = 2.6f;
        if (act == ROLL) wantX += at < wind ? 46 * M.smooth(0.2f, 0.8f, at / wind) : -70;
        else if (act == DIG) wantY += at < wind ? 18 * M.smooth(0, 0.6f, at / wind) : -20;
        else if (act == BARE) {
            float last = wind + (angry ? gap() : 0) + 0.34f; // 光放完了往前凑，露着心让人打
            if (at > last && at < wind + tail - 0.45f) {
                wantX = 318;
                rate = 4.2f;
            }
            wantY += 22;
        } else if (act == DAZED) {
            if (at < tail - 0.5f) {
                wantX = 318;
                wantY = STAND - 22;
                rate = 3.4f;
            }
        }
        off = M.approach(off, wantX, rate, dt);
        lift = M.approach(lift, wantY, 4, dt);
    }

    @Override
    void follow(float dt) {
        float g = game.road.hill(x);
        if (g > Road.NONE) stand = stand <= Road.NONE ? g : M.approach(stand, g, 5, dt);
        else if (stand <= Road.NONE) stand = base;
        y = stand + lift;
        dazeRest -= dt;
        step += dt * (act == DAZED || act == DIG ? 0.5f : game.hero.pace / 340);
        float u = act >= 0 ? at / wind : 0, wantOpen = 0, wantRear = 0, wantDug = 0, sx = -8.3f, sy = -3.3f + 0.14f * M.sin(age * 3);
        if (act == ROLL) { // 往怀里一收，再一把推出去
            sx += at < wind ? 1.3f * M.smooth(0.15f, 0.75f, u) - 0.9f * M.smooth(0.86f, 1, u) : 0;
            wantRear = at < wind ? 0.35f * M.smooth(0.2f, 0.7f, u) : -0.3f;
        } else if (act == DIG) {
            wantRear = at < wind ? M.smooth(0.05f, 0.6f, u) : -0.35f;
            wantDug = at < wind ? 0 : at < wind + 0.55f ? 1 : 0;
            sx = -5.5f;
            sy = 5.8f * M.smooth(0, 0.5f, u) + 0.2f;
            if (at > wind + 0.5f) {
                sx = -8.3f;
                sy = -3.3f;
            }
        } else if (act == BARE) {
            boolean shut = at > wind + tail - 0.4f;
            wantOpen = shut ? 0 : M.smooth(0.12f, 0.8f, u);
            wantRear = shut ? 0 : 0.30f;
            sx = -1.0f;
            sy = shut ? -3.3f : 10.2f + 0.3f * M.sin(age * 3);
            if (shut) sx = -8.3f;
        } else if (act == SHOWER) {
            wantOpen = at < wind + tail - 0.5f ? 0.55f : 0;
            wantRear = 0.6f * M.smooth(0, 0.5f, u);
            sx = -3.0f;
            sy = at < wind + tail - 0.5f ? 9.6f : -3.3f;
        } else if (act == DAZED) {
            boolean shut = at > tail - 0.45f;
            wantOpen = shut ? 0 : 1;
            wantRear = shut ? 0 : 0.18f + 0.10f * M.sin(age * 13);
            sx = -8.9f;
            sy = shut ? -3.3f : -3.9f;
        }
        open = M.approach(open, wantOpen, 9, dt);
        rear = M.approach(rear, wantRear, act == DIG && at > wind - 0.1f ? 24 : 7, dt);
        dug = M.approach(dug, wantDug, 20, dt);
        sunX = M.approach(sunX, sx, act == BARE || act == SHOWER ? 3.4f : 9, dt);
        sunY = M.approach(sunY, sy, act == BARE || act == SHOWER ? 3.4f : 9, dt);
        if (!(act == ROLL && at >= wind)) sun = Math.min(1, sun + dt * 1.5f);
        shade = M.approach(shade, state == FIGHT && act == SHOWER ? 0.8f : 0, 3, dt);
        if (open > 0.5f && game.rng.next() < 0.6f) game.motes.emit(Motes.GLOW, x + game.rng.range(-50, 40), y + 5 * U + game.rng.range(-40, 40), game.hero.vx + game.rng.range(-90, 90), game.rng.range(60, 260), 5, 0.6f, 0xFFFFC860);
    }

    // ---------------------------------------------------------------- 模样

    private float turn, bob;

    private float bx(float px, float py) {
        return 3 + M.cos(turn) * (px - 3) - M.sin(turn) * (py + 2);
    }

    private float by(float px, float py) {
        return -2 + M.sin(turn) * (px - 3) + M.cos(turn) * (py + 2) + bob;
    }

    /** 一条腿：胯在身上，脚踩着地往后蹬 */
    private void leg(Puppet d, int part, float hx, float hy, float fx, float phase, float shade) {
        float u = (step + phase) % 1, stride = u < 0.6f ? 0.75f - 1.5f * (u / 0.6f) : -0.75f + 1.5f * ((u - 0.6f) / 0.4f), up = u < 0.6f ? 0 : 0.8f * M.sin(M.PI * (u - 0.6f) / 0.4f);
        d.bone(part, bx(hx, hy), by(hx, hy), fx + stride, -5.55f + up, shade, false);
    }

    /** 前爪：两节，够到 (tx,ty) */
    private void arm(Puppet d, float hx, float hy, float tx, float ty, float shade) {
        float ax = bx(hx, hy), ay = by(hx, hy);
        d.reach(ax, ay, tx, ty, 2.4f, 5.6f, 1);
        float ex = d.ex, ey = d.ey;
        d.bone(TitanArt.B_ARM, ax, ay, ex, ey, shade, false);
        d.bone(TitanArt.B_CLAW, ex, ey, d.hx, d.hy, shade, false);
    }

    private Puppet puppet(Gfx g, float sx, float sy, float melt, float c) {
        Puppet d = game.puppet.begin(g, Puppet.SCARAB, sx, sy, U);
        d.charge = c;
        d.flash = flash * 0.4f;
        d.rage = fury;
        d.melt = melt;
        d.alpha = 1 - M.smooth(0.55f, 1, melt);
        return d;
    }

    /** 嗡嗡扇着的膜翅：画里没有，现勾两片半透明的 */
    private void wings(Gfx g, float sx, float sy, float amount, float alpha) {
        if (amount < 0.05f) return;
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 1; i >= 0; i--) {
            float beat = M.sin(age * 57 + i * 1.7f), len = (8.6f - i * 1.4f) * U * (0.5f + 0.5f * amount), a = alpha * amount * (i == 0 ? 1 : 0.6f);
            m.push();
            m.at(sx + (0.2f - 1.2f * i) * U, sy - (3.4f + 0.3f * i) * U, -0.62f - 0.34f * i + 0.17f * beat, 1, 1);
            m.oval(len * 0.52f, 0, len * 0.52f, len * 0.17f, M.alpha(0xFFFFD890, 0.26f * a), M.alpha(0xFFC86A20, 0.16f * a));
            m.line(0, 0, len * 0.96f, -len * 0.04f, 3.4f, 0.6f, M.alpha(0xFFFFE8B0, 0.62f * a), M.alpha(0xFFFFC060, 0.10f * a));
            for (int k = 1; k <= 3; k++) m.line(len * 0.18f * k, 0, len * (0.40f + 0.17f * k), len * (k % 2 == 0 ? 0.11f : -0.11f), 1.8f, 0.4f, M.alpha(0xFFFFE8B0, 0.36f * a), M.alpha(0xFFFFC060, 0.04f * a));
            m.pop();
        }
        m.end();
    }

    /** 倒下那一刻日头在画面上哪儿、多大 */
    float sunSX(View v) {
        return v.sx(x, 0) + sunX * U;
    }

    float sunSY(View v) {
        return v.sy(y, 0) - sunY * U;
    }

    float sunSize() {
        return 2.3f * U * Math.max(0.6f, sun);
    }

    @Override
    void draw(Gfx g, View v) {
        float c = act >= 0 && at < wind ? charge : charge * 0.5f, melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0), fade = 1 - M.smooth(0.55f, 1, melt);
        float floor = v.sy(stand > Road.NONE ? stand : base, 0), high = Math.max(0, y - stand - STAND);
        turn = -0.25f * rear + 0.04f * M.sin(age * 1.7f) * (act == DAZED ? 3 : 1);
        bob = 0.14f * M.sin(step * M.TAU * 2);
        float fly = M.smooth(40, 200, high), wing = Math.max(fly, open);
        if (melt <= 0) { // 脚下的影子
            Mesh m = game.mesh.begin(g);
            m.haze(sx - 0.6f * U, floor, 7.6f * U * (1 - 0.4f * fly), 22 * (1 - 0.5f * fly), M.alpha(0xFF000000, 0.46f * (1 - 0.6f * fly)));
            m.end();
        }
        g.glow(sx, sy - 40, 430, M.alpha(M.mix(0x52E8A848, 0x6AF0601C, fury), 1 - melt), false);
        float armX = sunX, armY = sunY;
        boolean digging = act == DIG && at < wind + 0.55f;

        Puppet d = puppet(g, sx, sy, melt, 0.4f * c);
        leg(d, TitanArt.B_LEG_MID_FAR, 2.6f, -1.2f, 4.6f, 0.5f, 0.62f);
        leg(d, TitanArt.B_LEG_HIND_FAR, 5.2f, -0.9f, 8.4f, 0.0f, 0.62f);
        float ax = bx(-4.0f, -0.6f), ay = by(-4.0f, -0.6f); // 远的那条前臂是一整件
        if (digging) d.bone(TitanArt.B_ARM_FAR, ax, ay, ax - 3.4f, dug > 0.5f ? -6.4f : ay + 2.6f, 0.62f, false);
        else d.bone(TitanArt.B_ARM_FAR, ax, ay, armX + 1.9f, Math.min(ay + 3, armY + 0.6f), 0.62f, false);
        d.end();
        wings(g, sx, sy, wing, fade * 0.9f);
        d = puppet(g, sx, sy, melt, 0.4f * c);
        d.push(); // 远的鞘翅
        d.at(bx(-2.0f, 3.3f), by(-2.0f, 3.3f), turn + M.lerp(-0.98f, 0.22f, open) + 0.02f * open * M.sin(age * 31));
        d.put(TitanArt.B_SHELL_FAR, 0.68f);
        d.pop();
        d.push();
        d.at(bx(2.9f, 0.1f), by(2.9f, 0.1f), turn);
        d.put(TitanArt.B_BELLY);
        d.pop();
        float gx = M.lerp(0.4f, -0.3f, open), gy = M.lerp(2.6f, 5.2f, open);
        float gemX = d.sx(bx(gx, gy), by(gx, gy)), gemY = d.sy(bx(gx, gy), by(gx, gy));
        if (open > 0.04f) {
            d.push();
            d.at(bx(gx, gy), by(gx, gy), turn, 0.55f + 0.55f * open, 0.55f + 0.55f * open);
            d.put(TitanArt.B_GEM);
            d.pop();
        }
        leg(d, TitanArt.B_LEG_MID, 1.7f, -1.4f, 1.2f, 0.0f, 1);
        leg(d, TitanArt.B_LEG_HIND, 4.7f, -1.6f, 6.9f, 0.5f, 1);
        d.push(); // 近的鞘翅
        d.at(bx(-0.2f, 3.4f), by(-0.2f, 3.4f), turn + M.lerp(-0.76f, 0.20f, open) - 0.025f * open * M.sin(age * 31));
        d.put(TitanArt.B_SHELL);
        d.pop();
        d.push();
        d.at(bx(-1.7f, 0.7f), by(-1.7f, 0.7f), turn);
        d.put(TitanArt.B_COLLAR);
        d.pop();
        d.push();
        d.at(bx(-3.0f, 2.6f), by(-3.0f, 2.6f), turn);
        d.put(TitanArt.B_PRONOTUM);
        d.pop();
        float nod = act == DAZED ? 0.16f * M.sin(age * 9) : 0.04f * M.sin(age * 2.1f) - 0.10f * c;
        d.push();
        d.at(bx(-4.9f, -0.7f), by(-4.9f, -0.7f), turn - 0.3f * nod);
        d.put(TitanArt.B_MOUTH);
        d.pop();
        d.push();
        d.at(bx(-3.7f, 0.8f), by(-3.7f, 0.8f), turn + nod);
        d.put(TitanArt.B_HEAD);
        d.pop();
        float hornX = d.sx(bx(-9.0f, 4.6f), by(-9.0f, 4.6f)), hornY = d.sy(bx(-9.0f, 4.6f), by(-9.0f, 4.6f));
        d.end();

        float r = 2.3f * U * sun * (1 + 0.10f * c) * fade, ux = sx + sunX * U, uy = sy - sunY * U;
        boolean held = !(act == ROLL && at >= wind) || sun > 0.05f;
        if (held) game.gear.sun(g, ux, uy, r, -age * 1.4f - step * 2.2f, fade, 0xFFFFFFFF);

        d = puppet(g, sx, sy, melt, 0.4f * c);
        if (digging) arm(d, -1.3f, -1.0f, -6.4f, dug > 0.5f ? -6.6f : 1.6f + 1.2f * M.smooth(0, 0.6f, at / wind), 1);
        else arm(d, -1.3f, -1.0f, Math.max(-7.6f, armX + 1.9f), Math.min(0.6f, armY - 1.2f), 1);
        d.end();

        if (melt > 0) return;
        if (open > 0.04f) {
            float beat = 0.82f + 0.18f * M.sin(age * 9);
            g.glow(gemX, gemY, 170 * open * beat, M.alpha(0xFFFF8A1E, 0.42f * open), true);
            g.glow(gemX, gemY, 44 * open, M.alpha(0xFFFFD070, 0.48f * open * beat), true);
            if (open > 0.6f) { // 要害：一圈圈收拢的光标
                Mesh m = game.mesh.begin(g);
                float q = 1 - age * 1.3f % 1;
                m.arc(gemX, gemY, 50 + 46 * q, 4, 0, M.TAU, false, M.alpha(0xFFFFF0C0, (1 - q) * 0.9f));
                m.end();
            }
        }
        g.glow(hornX, hornY, 26 + 40 * c, M.alpha(0xFFFFB040, 0.5f * c + 0.18f), true);
        if (act == ROLL && at < wind) game.gear.lane(g, v, x - 200, aim, at / wind);
    }
}
