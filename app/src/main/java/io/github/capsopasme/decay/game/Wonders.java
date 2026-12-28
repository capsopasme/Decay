package io.github.capsopasme.decay.game;

/**
 * 后添的几样本事：归墟（一颗黑星把眼前的东西撕碎吞下去，再一口吐出来）、落月弓（拉开一弯月，一箭穿过整个画面）、
 * 繁花（一阵子里近身的刀枪都开成晶花）、流萤（一群萤火绕着人飞，隔老远就把光屑拢过来，还算双份）。
 * 坐标记世界坐标。
 */
final class Wonders {
    private final Skim game;

    Wonders(Skim game) {
        this.game = game;
        clear();
    }

    void clear() {
        voidAge = bowAge = -1;
        arrowLive = false;
        trail = 9;
        bloomLeft = flyLeft = 0;
        for (int i = 0; i < BITS; i++) bit[i] = 9;
        for (int i = 0; i < BLOOMS; i++) bage[i] = 9;
    }

    void shift(float dx) {
        coreX += dx;
        nockX += dx;
        headX += dx;
        fromX += dx;
        lastBud += dx;
        for (int i = 0; i < BLOOMS; i++) bx[i] += dx;
        for (int i = 0; i < FLIES; i++) {
            flyX[i] += dx;
            for (int k = 0; k < TAIL; k++) tailX[i][k] += dx;
        }
    }

    void step(float dt) {
        if (voidAge >= 0) vortex(dt);
        if (bowAge >= 0) bow(dt);
        trail += dt;
        blooming(dt);
        flies(dt);
    }

    /** 归墟和落月弓出来的时候天色往下沉，它们自己的光才看得见 */
    float gloom() {
        float a = 0;
        if (voidAge >= 0) a = 0.62f * M.smooth(0, 0.3f, voidAge) * (1 - M.smooth(BURST, GONE, voidAge));
        if (bowAge >= 0) a = Math.max(a, 0.70f * M.smooth(0, 0.14f, bowAge) * (1 - M.smooth(DRAW + 0.25f, DRAW + 0.8f, bowAge)));
        if (flyLeft > 0) a = Math.max(a, 0.46f * M.smooth(0, 0.8f, flyAge) * M.smooth(0, 1.2f, flyLeft)); // 流萤一出来天就擦黑了
        if (bloomLeft > 0) a = Math.max(a, 0.20f * M.smooth(0, 0.5f, bloomAge) * M.smooth(0, 1f, bloomLeft));
        return a;
    }

    private static float center(Peril p) {
        return Knack.center(p);
    }

    private static boolean soft(Peril p) {
        return p.live && !p.back && p.brittle();
    }

    // ---------------------------------------------------------------- 归墟

    private static final float BURST = 2.1f, GONE = 2.7f;
    private float voidAge = -1, coreX, coreY, coreOff, coreAim, voidTick;
    private static final int BITS = 96;
    private final float[] bit = new float[BITS], bitR = new float[BITS], bitA = new float[BITS], bitSize = new float[BITS];
    private final int[] bitC = new int[BITS];
    private int nextBit;

    boolean devouring() {
        return voidAge >= 0 && voidAge < BURST;
    }

    void abyss() {
        Runner h = game.hero;
        voidAge = 0;
        voidTick = 0;
        coreOff = 210;
        coreAim = game.boss() ? M.clamp(game.titan.x - h.x - 70, 320, 900) : 520;
        coreX = h.x + coreOff;
        coreY = Math.max(h.y + 190, game.footing + 210);
        h.toss();
        h.guard = Math.max(h.guard, BURST + 0.4f);
        game.slow(0.32f, 0.28f);
        game.lens.wave(coreX, coreY, 340, 44);
        game.lens.split(8);
        game.tune.play(Cue.VOID, 0);
    }

    /** 一点碎屑从 (x,y) 被扯进黑星 */
    private void swallow(float x, float y, int n, int color) {
        Rng r = game.rng;
        for (int i = 0; i < n; i++) {
            int k = nextBit = (nextBit + 1) % BITS;
            float px = x + r.range(-34, 34) - coreX, py = y + r.range(-40, 40) - coreY;
            bit[k] = -r.range(0, 0.14f);
            bitR[k] = M.hypot(px, py) + 1;
            bitA[k] = (float) Math.atan2(py, px);
            bitSize[k] = r.range(7, 17);
            bitC[k] = color;
        }
    }

    private void vortex(float dt) {
        float was = voidAge;
        voidAge += dt;
        Runner h = game.hero;
        coreOff = M.approach(coreOff, coreAim, 5, dt);
        coreX = h.x + coreOff;
        coreY = M.approach(coreY, Math.max(game.footing + 200, game.boss() ? game.titan.y : h.y * 0.3f + (game.footing + 200) * 0.7f), 3, dt);
        for (int i = 0; i < BITS; i++) bit[i] += dt;
        if (voidAge < BURST) {
            float reach = 130 + 620 * M.smooth(0.15f, 1.1f, voidAge);
            game.jolt(0.10f + 0.10f * voidAge / BURST, 0);
            game.lens.rush(-0.012f);
            for (Peril p : game.perils) {
                if (!soft(p) || p.x < h.x - 80 || M.hypot(p.x - coreX, center(p) - coreY) > reach) continue;
                p.live = false;
                swallow(p.x, center(p), p.kind == Peril.FIRE ? 7 : 14, p.kind == Peril.FIRE ? 0xFFFFB070 : 0xFFFF4A62);
                game.tune.play(Cue.HIT, 1);
            }
            if ((voidTick -= dt) < 0 && voidAge > 0.3f) {
                voidTick = 0.22f;
                for (Mob m : game.mobs) if (m.live && m.x > h.x - 80 && M.hypot(m.x - coreX, m.midY() - coreY) < reach + 60) {
                    swallow(m.x, m.midY(), 4, 0xFFB48CFF);
                    game.strike(m, 12);
                }
                if (game.boss() && M.hypot(game.titan.x - coreX, game.titan.y - coreY) < 460) {
                    swallow(game.titan.x + game.rng.range(-60, 60), game.titan.y + game.rng.range(-60, 60), 4, 0xFFFFC890);
                    game.titan.hit(7, game.titan.x - 40, game.titan.y + game.rng.range(-50, 50));
                }
            }
            if (game.rng.next() < 0.7f) { // 四下里的尘屑也往里旋
                float a = game.rng.range(0, M.TAU), d = game.rng.range(220, 460);
                swallow(coreX + M.cos(a) * d, coreY + M.sin(a) * d * 0.7f, 1, game.rng.next() < 0.5f ? 0xFFE8D0FF : 0xFFFFD0A0);
            }
        } else if (was < BURST) burst();
        if (voidAge > GONE) voidAge = -1;
    }

    private void burst() {
        Runner h = game.hero;
        for (Peril p : game.perils) if (soft(p) && p.x > h.x - 100 && p.x < h.x + 1500) game.shatter(p, false);
        for (Mob m : game.mobs) if (m.live && m.x > h.x - 100 && m.x < h.x + 1400) game.strike(m, 60);
        if (game.boss()) game.titan.hit(Math.round(game.titan.most * 0.10f), game.titan.x - 40, game.titan.y);
        game.lens.wave(coreX, coreY, 520, 66);
        game.lens.split(14);
        game.lens.rush(0.12f);
        game.scape.flashColor = 0xFFF4D8FF;
        game.scape.flash = 0.45f;
        game.jolt(0.8f, 3);
        game.motes.ring(coreX, coreY, 520, 0.6f, 24, h.vx, 0xFFFFD0A8);
        game.motes.ring(coreX, coreY, 300, 0.45f, 16, h.vx, 0xFFD8B0FF);
        game.motes.burst(Motes.SPARK, coreX, coreY, 40, 1300, h.vx * 0.8f, 5, 0.7f, 0xFFFFC890, 0xFFFFFFFF);
        for (int i = 0; i < 8; i++) { // 吐出来的光屑
            float a = i * M.TAU / 8;
            Loot o = game.loot(Loot.GLINT, coreX + M.cos(a) * 90, coreY + M.sin(a) * 90);
            if (o != null) o.pulled = true;
        }
        game.tune.play(Cue.SHOCK, 0);
    }

    private void drawVortex(Gfx g, View v) {
        float t = voidAge, time = game.time;
        float x = v.sx(coreX, 0), y = v.sy(coreY, 0);
        if (t >= BURST) { // 塌缩之后：几圈散开的光
            float u = (t - BURST) / (GONE - BURST), k = 1 - u;
            Mesh m = game.mesh.begin(g);
            m.additive(true);
            m.arc(x, y, 60 + 620 * M.smooth(0, 1, u), 30 * k + 1, 0, M.TAU, false, M.alpha(0xFFFFD8B0, k));
            m.arc(x, y, 30 + 380 * M.smooth(0, 1, u), 12 * k + 1, 0, M.TAU, false, M.alpha(0xFFE0C0FF, k * 0.8f));
            for (int i = 0; i < 12; i++) {
                float a = i * M.TAU / 12 + 0.3f, r0 = 50 + 300 * u, r1 = r0 + 230 * k;
                m.line(x + M.cos(a) * r0, y + M.sin(a) * r0, x + M.cos(a) * r1, y + M.sin(a) * r1, 6 * k, 0.3f, M.alpha(0xFFFFFFFF, k), 0x00FFFFFF);
            }
            Gem.twinkle(m, x, y, 260 * k, u * 0.8f, M.alpha(0xFFFFFFFF, k));
            m.end();
            g.glow(x, y, 300 * k + 40, M.alpha(0xD0FFF0E0, k), true);
            return;
        }
        float open = M.smooth(0, 0.28f, t) * (1 + 0.18f * M.sin(M.PI * M.clamp(t / 0.45f, 0, 1))), shut = 1 - M.smooth(BURST - 0.22f, BURST, t), k = open * (0.15f + 0.85f * shut);
        float swell = 1 + 0.22f * M.smooth(0.3f, BURST, t) + 0.03f * M.sin(time * 17);
        float r = 68 * k * swell, tilt = -0.20f;
        g.glow(x, y, 430 * k, 0xA0140628, false); // 周围的天色被它吸暗
        g.glow(x, y, 230 * k, M.alpha(0x80FF8A50, k), true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 5; i++) { // 几条往里卷的旋臂
            float a = -time * 3.4f + i * M.TAU / 5;
            m.bend(x + M.cos(a) * r * 4.6f, y + M.sin(a) * r * 3.1f, x + M.cos(a + 0.9f) * r * 3.0f, y + M.sin(a + 0.9f) * r * 2.1f,
                    x + M.cos(a + 1.9f) * r * 1.1f, y + M.sin(a + 1.9f) * r * 1.05f, 0.5f, 9 * k, M.alpha(0xFFB070E0, 0.55f * k));
        }
        disk(m, x, y, r, tilt, time, k, false);
        m.additive(true);
        m.arc(x, y, r * 1.34f, 13 * k, M.PI * 1.04f, M.PI * 1.96f, true, M.alpha(0xFFFFD0A0, 0.9f * k)); // 盘子后半圈的光被弯到了头顶上
        m.arc(x, y, r * 1.22f, 7 * k, M.PI * 0.14f, M.PI * 0.86f, true, M.alpha(0xFFFF9A70, 0.55f * k));
        m.additive(false);
        m.disc(x, y, r, 0xFF05020A);
        m.additive(true);
        m.arc(x, y, r * 1.04f, 3.6f, 0, M.TAU, false, M.alpha(0xFFFFF4E8, 0.95f * k));
        m.additive(false);
        disk(m, x, y, r, tilt, time, k, true);
        for (int i = 0; i < BITS; i++) { // 被扯进来的碎屑：越近转得越快
            float u = bit[i] / 0.62f;
            if (u < 0 || u >= 1) continue;
            float q = u * u, d = M.lerp(bitR[i], r * 0.7f, q), a = bitA[i] - 3.6f * q, d0 = M.lerp(bitR[i], r * 0.7f, Math.max(0, q - 0.12f)), a0 = bitA[i] - 3.6f * Math.max(0, q - 0.12f);
            float px = x + M.cos(a) * d, py = y - M.sin(a) * d, qx = x + M.cos(a0) * d0, qy = y - M.sin(a0) * d0, s = bitSize[i] * (1 - 0.7f * q);
            m.line(qx, qy, px, py, 0.3f, s * 0.8f, bitC[i] & 0xFFFFFF, M.alpha(bitC[i], 0.95f));
            m.tri(px + s * 0.6f, py, px - s * 0.3f, py - s * 0.5f, px - s * 0.3f, py + s * 0.5f, M.alpha(M.mix(bitC[i], 0xFFFFFFFF, 0.4f), 1));
        }
        m.end();
        g.glow(x, y, r * 1.6f, M.alpha(0x70FFC8A0, k), true);
    }

    /** 斜着的吸积盘：内圈白热、往外橙、再往外紫；front 是挡在黑星前头的那一半 */
    private void disk(Mesh m, float x, float y, float r, float tilt, float time, float k, boolean front) {
        m.push();
        m.at(x, y, tilt, 1, 0.30f);
        m.additive(true);
        float from = front ? 0 : M.PI, to = from + M.PI;
        m.arc(0, 0, r * 1.62f, r * 0.34f, from, to, false, M.alpha(0xFFFFE8C8, 0.85f * k));
        m.arc(0, 0, r * 2.05f, r * 0.52f, from, to, false, M.alpha(0xFFFF8A48, 0.60f * k));
        m.arc(0, 0, r * 2.65f, r * 0.62f, from, to, false, M.alpha(0xFF9A48E8, 0.42f * k));
        for (int i = 0; i < 9; i++) { // 盘上流动的亮纹
            float a = (time * (4.2f - i * 0.22f) + i * 2.4f) % M.TAU, len = 0.5f + 0.5f * M.hash(i * 7);
            if ((a < M.PI) != front) continue;
            m.arc(0, 0, r * (1.45f + 0.16f * i), 5, a, a + len, true, M.alpha(i < 4 ? 0xFFFFFFFF : 0xFFFFC0A0, 0.8f * k));
        }
        m.additive(false);
        m.pop();
    }

    // ---------------------------------------------------------------- 落月弓

    private static final float DRAW = 0.46f, SPEED = 4600;
    private float bowAge = -1, aim, nockX, nockY, headX, headY, fromX, fromY, trail = 9;
    private boolean arrowLive, struck;

    void moonbow() {
        Runner h = game.hero;
        bowAge = 0;
        arrowLive = false;
        struck = false;
        float tx = h.x + 900, ty = h.y + 84;
        float best = 1500;
        for (Mob m : game.mobs) if (m.live && m.x > h.x + 80 && m.x - h.x < best) {
            best = m.x - h.x;
            tx = m.x;
            ty = m.midY();
        }
        if (game.boss()) {
            tx = game.titan.x;
            ty = game.titan.y;
        }
        aim = M.clamp((float) Math.atan2(ty - (h.y + 84), Math.max(200, tx - h.x)), -0.35f, 0.62f);
        h.toss();
        h.guard = Math.max(h.guard, 1.1f);
        game.cine.play(Cine.BOW, h.x + 120, h.y + 90);
        game.tune.play(Cue.BOW, 0);
    }

    private void bow(float dt) {
        float was = bowAge;
        bowAge += dt / Math.max(0.3f, game.cine.rate()); // 拉弓按镜头外头的钟走，慢镜里也不拖沓
        Runner h = game.hero;
        if (game.cine.kind == Cine.BOW) { // 镜头跟着人走
            game.cine.x = h.x + 150;
            game.cine.y = h.y + 90;
        }
        nockX = h.x + 58;
        nockY = h.y + 86;
        if (was < DRAW && bowAge >= DRAW) {
            arrowLive = true;
            fromX = headX = nockX + M.cos(aim) * 80;
            fromY = headY = nockY + M.sin(aim) * 80;
            trail = 0;
            game.lens.split(11);
            game.lens.rush(0.10f);
            game.lens.wave(nockX, nockY, 260, 34);
            game.scape.flashColor = 0xFFE8F4FF;
            game.scape.flash = 0.30f;
            game.jolt(0.6f, 3);
            game.surge(1, -500, 80);
            game.motes.burst(Motes.SPARK, nockX, nockY, 22, 900, h.vx, 4, 0.45f, 0xFFD8E8FF, 0xFFFFFFFF);
        }
        if (arrowLive) {
            float ox = headX, oy = headY, speed = (SPEED + h.pace) * dt;
            headX += M.cos(aim) * speed;
            headY += M.sin(aim) * speed;
            for (Peril p : game.perils) if (soft(p) && near(p.x, center(p), ox, oy, 150)) game.shatter(p, true);
            for (Mob m : game.mobs) if (m.live && m.hurtAge > 0.35f && near(m.x, m.midY(), ox, oy, m.elite() ? 190 : 140)) game.strike(m, m.elite() ? 60 : 9999);
            if (!struck && game.boss() && near(game.titan.x, game.titan.y, ox, oy, 220)) {
                struck = true;
                game.titan.hit(Math.round(game.titan.most * 0.20f), game.titan.x - 40, game.titan.y);
                game.lens.wave(game.titan.x, game.titan.y, 420, 54);
                game.motes.ring(game.titan.x, game.titan.y, 420, 0.5f, 20, h.vx, 0xFFE8F4FF);
                game.stop(0.09f);
                game.jolt(0.9f, 3);
            }
            if (headX > h.x + 2600 || bowAge > DRAW + 0.8f) arrowLive = false;
        }
        if (bowAge > DRAW + 0.8f) bowAge = -1;
    }

    /** 这一点离箭这一帧扫过的那一段有多近 */
    private boolean near(float px, float py, float ox, float oy, float r) {
        float dx = headX - ox, dy = headY - oy, l2 = dx * dx + dy * dy + 1e-3f, u = M.clamp(((px - ox) * dx + (py - oy) * dy) / l2, 0, 1);
        return M.hypot(px - ox - dx * u, py - oy - dy * u) < r;
    }

    private void drawBow(Gfx g, View v) {
        float ux = M.cos(aim), uy = -M.sin(aim);
        if (trail < 0.9f) { // 箭走过的那一道光，慢慢散
            float u = trail / 0.9f, k = 1 - u, x0 = v.sx(fromX, 0), y0 = v.sy(fromY, 0), x1 = v.sx(headX, 0), y1 = v.sy(headY, 0);
            Mesh m = game.mesh.begin(g);
            m.line(x0, y0, x1, y1, 8 * k, 150 * k * k, 0x001C2870, M.alpha(0xFF24348C, 0.45f * k)); // 垫一道夜色，光才显得亮
            m.additive(true);
            m.line(x0, y0, x1, y1, 4 * k, 120 * k * k, 0x008AB8FF, M.alpha(0xFF6A9CFF, 0.55f * k));
            m.line(x0, y0, x1, y1, 3 * k, 46 * k, M.alpha(0xFFB0D0FF, 0.25f * k), M.alpha(0xFFD0E4FF, 0.85f * k));
            m.line(x0, y0, x1, y1, 1.5f * k, 13 * k, M.alpha(0xFFFFFFFF, 0.5f * k), M.alpha(0xFFFFFFFF, k));
            float len = M.hypot(x1 - x0, y1 - y0), lx = (x1 - x0) / (len + 1e-3f), ly = (y1 - y0) / (len + 1e-3f);
            for (float d = 130; d < len; d += 250) { // 一圈圈竖着的气环
                float grow = M.smooth(0, 0.5f, trail - d / 6000);
                if (grow <= 0) continue;
                m.push();
                m.at(x0 + lx * d, y0 + ly * d, (float) Math.atan2(ly, lx), 0.30f, 1);
                m.arc(0, 0, 26 + 90 * grow, 8 * k + 1, 0, M.TAU, false, M.alpha(0xFFDCEBFF, 0.8f * k * k));
                m.pop();
            }
            for (int i = 0; i < 26; i++) {
                float d = M.hash(i * 13) * len, side = (M.hash(i * 7 + 1) - 0.5f) * (30 + 150 * u);
                Gem.twinkle(m, x0 + lx * d - ly * side, y0 + ly * d + lx * side - 30 * u, (5 + 9 * M.hash(i)) * k, i, M.alpha(0xFFE8F4FF, k));
            }
            m.end();
        }
        if (bowAge < 0) return;
        float t = bowAge, x = v.sx(nockX, 0), y = v.sy(nockY, 0);
        float come = M.smooth(0, 0.2f, t), pull = M.smooth(0.08f, DRAW - 0.06f, t), after = M.smooth(DRAW, DRAW + 0.35f, t), k = come * (1 - after);
        if (arrowLive) {
            float hx = v.sx(headX, 0), hy = v.sy(headY, 0);
            Mesh m = game.mesh.begin(g);
            m.additive(true);
            m.line(hx - ux * 420, hy - uy * 420, hx, hy, 0.5f, 20, 0x009CC8FF, 0xD0C8E0FF);
            m.tri(hx + ux * 62, hy + uy * 62, hx - ux * 6 - uy * 21, hy - uy * 6 + ux * 21, hx - ux * 6 + uy * 21, hy - uy * 6 - ux * 21, 0xFFFFFFFF);
            Gem.twinkle(m, hx + ux * 20, hy + uy * 20, 96, game.time * 3, 0xFFE8F4FF);
            m.end();
            g.glow(hx, hy, 150, 0xA08CB8FF, true);
            g.glow(hx, hy, 52, 0xF0FFFFFF, true);
        }
        if (k < 0.02f) return;
        float scale = 0.72f + 0.56f * come + 0.3f * after, R = 100 * scale, back = 74 * pull * (1 - after) + 6 * M.sin(t * 90) * after * (1 - after) * 4;
        g.glow(x + ux * 40, y + uy * 40, 190 * scale, M.alpha(0x708CB8FF, k), true);
        Mesh m = game.mesh.begin(g);
        m.push();
        m.at(x, y, (float) Math.atan2(uy, ux), 1, 1);
        float open = 1.36f - 0.14f * pull, tipX = M.cos(open) * R - 36, tipY = M.sin(open) * R;
        m.arc(-36, 0, R + 4, 26 * scale, -open, open, true, M.alpha(0xFF2A3C78, 0.85f * k)); // 弓身的暗边
        m.arc(-36, 0, R, 19 * scale, -open, open, true, M.alpha(0xFFDCE8FF, k));
        m.arc(-36, 0, R + 6, 6 * scale, -open * 0.86f, open * 0.86f, true, M.alpha(0xFFFFFFFF, k));
        m.additive(true);
        m.arc(-36, 0, R + 19, 3, -open * 0.7f, open * 0.7f, true, M.alpha(0xFF9CC0FF, 0.8f * k));
        for (int s = -1; s <= 1; s += 2) {
            Gem.twinkle(m, tipX, tipY * s, 19 * k, 0, M.alpha(0xFFFFFFFF, k));
            m.line(tipX, tipY * s, -back, 0, 2.2f, 2.2f, M.alpha(0xFFE8F4FF, k), M.alpha(0xFFE8F4FF, k)); // 弦
        }
        if (t < DRAW) { // 搭着的那支箭
            m.line(-back, 0, -back + 150, 0, 4.4f, 4.4f, M.alpha(0xFFC8DCFF, k), M.alpha(0xFFFFFFFF, k));
            m.tri(-back + 184, 0, -back + 142, -13, -back + 142, 13, M.alpha(0xFFFFFFFF, k));
            m.tri(-back + 4, 0, -back - 20, -15, -back + 30, 0, M.alpha(0xFFA8C8FF, k));
            m.tri(-back + 4, 0, -back - 20, 15, -back + 30, 0, M.alpha(0xFFA8C8FF, k));
            Gem.twinkle(m, -back + 182, 0, 16 + 48 * pull * pull, game.time * 4, M.alpha(0xFFFFFFFF, k));
            for (int i = 0; i < 16; i++) { // 四下的光点往箭尖上聚
                float u = (t * 2.6f + M.hash(i * 5)) % 1, a = i * 2.4f, d = 200 * (1 - u);
                Gem.twinkle(m, -back + 182 + M.cos(a) * d, M.sin(a) * d, 9 * u * k, a, M.alpha(0xFFD0E4FF, u * k));
            }
        }
        m.additive(false);
        m.pop();
        m.end();
    }

    // ---------------------------------------------------------------- 繁花

    private static final float BLOOM_TIME = 6.5f;
    private float bloomLeft, bloomAge, bloomTick, lastBud;
    private static final int BLOOMS = 72;
    private final float[] bx = new float[BLOOMS], by = new float[BLOOMS], bage = new float[BLOOMS], bsize = new float[BLOOMS], bspin = new float[BLOOMS], blife = new float[BLOOMS];
    private int nextBloom;

    boolean blooming() {
        return bloomLeft > 0;
    }

    void spring() {
        Runner h = game.hero;
        bloomLeft = BLOOM_TIME;
        bloomAge = bloomTick = 0;
        lastBud = h.x - 60;
        game.lens.wave(h.x, h.y + 60, 420, 36);
        game.scape.flashColor = 0xFFFFD8EC;
        game.scape.flash = 0.28f;
        for (int i = 0; i < 10; i++) {
            float a = i * M.TAU / 10;
            flower(h.x + M.cos(a) * 150, h.y + 66 + M.sin(a) * 110, 17 + 9 * (i % 2), 0.9f);
        }
        game.tune.play(Cue.BLOOM, 0);
    }

    private void flower(float x, float y, float size, float life) {
        int i = nextBloom = (nextBloom + 1) % BLOOMS;
        bx[i] = x;
        by[i] = y;
        bsize[i] = size;
        blife[i] = life;
        bage[i] = 0;
        bspin[i] = game.rng.range(0, M.TAU);
    }

    private void blooming(float dt) {
        for (int i = 0; i < BLOOMS; i++) bage[i] += dt;
        if (bloomLeft <= 0) return;
        bloomLeft -= dt;
        bloomAge += dt;
        Runner h = game.hero;
        float cx = h.x, cy = h.y + 62;
        for (Peril p : game.perils) {
            if (!soft(p)) continue;
            float dx = p.x - cx, dy = center(p) - cy;
            if (dx < -140 || dx > 470 || Math.abs(dy) > (p.kind == Peril.GATE ? 320 : 270)) continue;
            p.live = false;
            float y = center(p);
            if (p.kind == Peril.GATE) for (int k = 0; k < 6; k++) flower(p.x + game.rng.range(-80, 80), p.y + 80 + k * 44, game.rng.range(22, 40), 1.3f);
            else if (p.kind == Peril.FIRE) flower(p.x, y, 34, 1.1f);
            else for (int k = 0; k < 5; k++) flower(p.x + (k - 2) * 30 + game.rng.range(-12, 12), y + (k == 2 ? 46 : game.rng.range(-20, 36)), k == 2 ? 48 : game.rng.range(20, 32), 1.3f);
            game.motes.ring(p.x, y, 150, 0.4f, 8, h.vx * 0.9f, 0xFFFFC0DC);
            game.motes.burst(Motes.GLOW, p.x, y, 10, 420, h.vx * 0.8f, 7, 0.7f, 0xFFFFB0D4, 0xFFFFF0F8);
            game.tune.play(Cue.BLOOM, 1);
        }
        if ((bloomTick -= dt) < 0) {
            bloomTick = 0.34f;
            for (Mob m : game.mobs) if (m.live && m.x - cx > -160 && m.x - cx < 330 && Math.abs(m.midY() - cy) < 230) {
                flower(m.x - 20 + game.rng.range(-30, 30), m.midY() + game.rng.range(-40, 40), 34, 0.9f);
                game.strike(m, 14);
            }
        }
        if (bloomLeft > 0.3f) h.guard = Math.max(h.guard, 0.12f);
        while (lastBud < h.x - 10) { // 走过的地上开一路小花
            lastBud += 58;
            float ground = game.road.hill(lastBud);
            if (ground > Road.NONE && h.y - ground < 260) flower(lastBud + game.rng.range(-20, 20), ground + game.rng.range(4, 20), game.rng.range(10, 20), 2.2f);
        }
    }

    private void drawBloom(Gfx g, View v) {
        boolean any = bloomLeft > 0;
        for (int i = 0; i < BLOOMS && !any; i++) any = bage[i] < blife[i];
        if (!any) return;
        float time = game.time;
        for (int i = 0; i < BLOOMS; i++) if (bage[i] < blife[i] && bsize[i] > 24) g.glow(v.sx(bx[i], 0), v.sy(by[i], 0), bsize[i] * 2.6f, M.alpha(0x80FF7AB8, 1 - bage[i] / blife[i]), true);
        if (bloomLeft > 0) g.glow(v.sx(game.hero.x, 0), v.sy(game.hero.y + 62, 0), 190, M.alpha(0x60FF80B8, M.smooth(0, 0.4f, bloomAge) * M.smooth(0, 0.6f, bloomLeft)), true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < BLOOMS; i++) {
            float u = bage[i] / blife[i];
            if (u >= 1) continue;
            float open = M.smooth(0, 0.18f, u) * (1 + 0.30f * M.sin(M.PI * M.clamp(u / 0.34f, 0, 1))), fade = 1 - M.smooth(0.62f, 1, u), drift = M.smooth(0.55f, 1, u);
            float x = v.sx(bx[i], 0), y = v.sy(by[i], 0), s = bsize[i] * open, spin = bspin[i] + u * 1.1f;
            for (int k = 0; k < 5; k++) {
                float a = spin + k * M.TAU / 5, out = drift * s * (1.2f + 0.8f * M.hash(i * 7 + k)), ox = x + M.cos(a) * out, oy = y + M.sin(a) * out + drift * drift * s * 1.6f;
                petal(m, ox, oy, a + drift * (k % 2 == 0 ? 2.4f : -2.4f), s, fade, bsize[i] > 30);
            }
            if (drift < 0.4f) { // 花蕊
                float show = fade * (1 - drift * 2.5f);
                m.disc(x, y, s * 0.19f, M.alpha(0xFFFF5A9C, show));
                for (int k = 0; k < 5; k++) {
                    float a = spin + (k + 0.5f) * M.TAU / 5, ex = x + M.cos(a) * s * 0.46f, ey = y + M.sin(a) * s * 0.46f;
                    m.line(x, y, ex, ey, Math.max(0.8f, s * 0.045f), M.alpha(0xFFFFE8A0, show));
                    m.disc(ex, ey, s * 0.075f, M.alpha(0xFFFFD050, show));
                }
                Gem.twinkle(m, x, y, s * 0.5f, -spin, M.alpha(0xFFFFFFFF, show * 0.8f));
            }
        }
        if (bloomLeft > 0) { // 绕着人打转的花瓣
            Runner h = game.hero;
            float k = M.smooth(0, 0.4f, bloomAge) * M.smooth(0, 0.6f, bloomLeft), x = v.sx(h.x, 0), y = v.sy(h.y + 62, 0);
            for (int i = 0; i < 16; i++) {
                float a = time * (1.9f + 0.5f * M.hash(i)) + i * M.TAU / 16, rx = 100 + 76 * M.hash(i * 3), ry = 50 + 70 * M.hash(i * 5);
                float s = 15 + 9 * M.hash(i * 9), near = 0.6f + 0.4f * (0.5f + 0.5f * M.sin(a));
                for (int j = 3; j >= 1; j--) m.disc(x + M.cos(a - j * 0.13f) * rx, y + M.sin(a - j * 0.13f) * ry, s * 0.16f * (1 - j * 0.22f), M.alpha(0xFFFFC0DC, k * near * (0.6f - j * 0.15f))); // 花瓣后头拖几点碎光
                petal(m, x + M.cos(a) * rx, y + M.sin(a) * ry, a + 2.2f + time * 2.4f * (i % 2 == 0 ? 1 : -1), s * 0.95f, k * near, i % 3 == 0);
            }
        }
        m.end();
    }

    /** 一片樱瓣：从花心往 a 的方向长出去，尖上带一个小缺口 */
    private void petal(Mesh m, float x, float y, float a, float s, float fade, boolean deep) {
        float c = M.cos(a), n = M.sin(a), len = s * 1.3f, w = s * 1.05f;
        for (int i = 0; i < 7; i++) {
            float u = PETAL[i * 2] * len, q = PETAL[i * 2 + 1] * w;
            px[i] = x + c * u - n * q;
            py[i] = y + n * u + c * q;
        }
        int base = M.alpha(0xFFFFFAFC, fade), mid = M.alpha(deep ? 0xFFFF90C4 : 0xFFFFBEDA, fade), edge = M.alpha(deep ? 0xFFF04C9C : 0xFFFF80B8, fade), shade = M.alpha(deep ? 0xFFD8388A : 0xFFF26AAC, fade);
        m.quad(x, y, px[0], py[0], px[1], py[1], px[2], py[2], base, mid, edge, edge);
        m.quad(x, y, px[2], py[2], px[3], py[3], px[4], py[4], base, edge, mid, edge);
        m.quad(x, y, px[4], py[4], px[5], py[5], px[6], py[6], base, edge, shade, mid);
    }

    private static final float[] PETAL = {0.42f, -0.46f, 0.82f, -0.42f, 1.0f, -0.17f, 0.84f, 0, 1.0f, 0.17f, 0.82f, 0.42f, 0.42f, 0.46f};
    private final float[] px = new float[7], py = new float[7];

    // ---------------------------------------------------------------- 流萤

    private static final float FLY_TIME = 11;
    private static final int FLIES = 18, TAIL = 9;
    private float flyLeft, flyAge, tailRest;
    private final float[] flyX = new float[FLIES], flyY = new float[FLIES];
    private final float[][] tailX = new float[FLIES][TAIL], tailY = new float[FLIES][TAIL];

    boolean fireflies() {
        return flyLeft > 0;
    }

    float fireflyLeft() {
        return flyLeft / FLY_TIME;
    }

    void release(float x, float y) {
        if (flyLeft <= 0) {
            flyAge = 0;
            for (int i = 0; i < FLIES; i++) {
                flyX[i] = x + game.rng.range(-20, 20);
                flyY[i] = y + game.rng.range(-20, 20);
                for (int k = 0; k < TAIL; k++) {
                    tailX[i][k] = flyX[i];
                    tailY[i][k] = flyY[i];
                }
            }
        }
        flyLeft = FLY_TIME;
        game.tune.play(Cue.FIREFLY, 0);
    }

    private void flies(float dt) {
        if (flyLeft <= 0) return;
        flyLeft -= dt;
        flyAge += dt;
        Runner h = game.hero;
        boolean record = (tailRest -= dt) < 0;
        if (record) tailRest = 0.022f;
        float leave = M.smooth(1.0f, 0, flyLeft), time = game.time;
        for (int i = 0; i < FLIES; i++) {
            float q = M.hash(i * 11 + 3), w = 1.4f + 1.9f * M.hash(i * 7), a = time * w * (i % 2 == 0 ? 1 : -1) + i * 2.4f;
            float rx = 100 + 190 * q, ry = 56 + 120 * M.hash(i * 5 + 1);
            float tx = h.x - 24 + M.cos(a) * rx + 18 * M.sin(time * 3.1f + i), ty = h.y + 70 + M.sin(a * 1.3f + i) * ry;
            ty += leave * (260 + 200 * q); // 走的时候往天上散
            tx -= leave * 500 * q;
            flyX[i] += h.vx * dt;
            float k = 1 - (float) Math.exp(-(5 + 5 * q) * dt);
            flyX[i] += (tx - flyX[i]) * k;
            flyY[i] += (ty - flyY[i]) * k;
            for (int j = 0; j < TAIL; j++) tailX[i][j] += h.vx * dt * 0.85f; // 尾迹跟着人走，免得拖成一长条
            if (record) {
                System.arraycopy(tailX[i], 0, tailX[i], 1, TAIL - 1);
                System.arraycopy(tailY[i], 0, tailY[i], 1, TAIL - 1);
                tailX[i][0] = flyX[i];
                tailY[i][0] = flyY[i];
            }
        }
    }

    /** front：飞在身前的那一半 */
    private void drawFlies(Gfx g, View v, boolean front) {
        if (flyLeft <= 0) return;
        float k = M.smooth(0, 0.35f, flyAge) * M.smooth(0, 0.5f, flyLeft), time = game.time;
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < FLIES; i++) {
            if ((i % 3 != 0) != front) continue;
            for (int j = 0; j + 1 < TAIL; j++) {
                float a = 1 - j / (TAIL - 1f);
                m.line(v.sx(tailX[i][j], 0), v.sy(tailY[i][j], 0), v.sx(tailX[i][j + 1], 0), v.sy(tailY[i][j + 1], 0), 4.6f * a, 3.6f * a, M.alpha(0xFFB8E840, 0.55f * a * k), M.alpha(0xFFB8E840, 0.55f * (a - 0.12f) * k));
            }
        }
        if (front) for (Loot o : game.loots) { // 拢光屑的细丝
            if (!o.live || !o.pulled || o.kind != Loot.GLINT) continue;
            int best = 0;
            float bd = 1e9f;
            for (int i = 0; i < FLIES; i++) {
                float d = M.hypot(flyX[i] - o.x, flyY[i] - o.y);
                if (d < bd) {
                    bd = d;
                    best = i;
                }
            }
            if (bd < 460) m.line(v.sx(flyX[best], 0), v.sy(flyY[best], 0), v.sx(o.x, 0), v.sy(o.y, 0), 2.6f, 0.6f, M.alpha(0xFFE8FF90, 0.75f * k), M.alpha(0xFFFFE080, 0.15f * k));
        }
        m.end();
        for (int i = 0; i < FLIES; i++) {
            if ((i % 3 != 0) != front) continue;
            float blink = 0.6f + 0.4f * M.sin(time * (4 + 3 * M.hash(i)) + i * 1.7f), x = v.sx(flyX[i], 0), y = v.sy(flyY[i], 0), far = front ? 1 : 0.7f;
            g.glow(x, y, (30 + 16 * blink) * far, M.alpha(0xC0C0F048, k * blink), true);
            g.glow(x, y, 8 * far, M.alpha(0xFFFCFFD0, k * (0.6f + 0.4f * blink)), true);
            g.glow(x, y, 3.4f * far, M.alpha(0xFFFFFFFF, k), true);
        }
    }

    // ---------------------------------------------------------------- 画

    /** 画在人身后 */
    void behind(Gfx g, View v) {
        drawFlies(g, v, false);
    }

    /** 画在人身前 */
    void front(Gfx g, View v) {
        drawBloom(g, v);
        if (voidAge >= 0) drawVortex(g, v);
        drawBow(g, v);
        drawFlies(g, v, true);
    }
}
