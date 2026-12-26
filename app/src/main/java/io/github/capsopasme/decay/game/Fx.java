package io.github.capsopasme.decay.game;

/** 动作特效：残影、手足划出的墨弧、瞬步与坠星的一笔、墨烟、墨点、地面的冲击圈 */
final class Fx {
    private static final int GHOSTS = 8, TRAIL = 44, DROPS = 150, RINGS = 4, PUFFS = 110, STREAKS = 4;

    private final HeroBody.Ghost[] ghosts = new HeroBody.Ghost[GHOSTS];
    private int nextGhost;

    /** 只跟两只脚：手也拖线的话满屏都是细丝 */
    private static final int[] JOINTS = {Rig.TOE_N, Rig.TOE_F};
    private final float[][] trail = new float[JOINTS.length][TRAIL * 2];
    private final float[] trailLive = new float[TRAIL];
    private float trailGain;

    private final float[] dx = new float[DROPS], dy = new float[DROPS], dvx = new float[DROPS], dvy = new float[DROPS],
            life = new float[DROPS], max = new float[DROPS], size = new float[DROPS];
    private final int[] dcol = new int[DROPS];
    private int nextDrop;

    private final float[] qx = new float[PUFFS], qy = new float[PUFFS], qvx = new float[PUFFS], qvy = new float[PUFFS],
            qage = new float[PUFFS], qlife = new float[PUFFS], qsize = new float[PUFFS], qgrow = new float[PUFFS],
            qrot = new float[PUFFS], qspin = new float[PUFFS], qflat = new float[PUFFS];
    private final int[] qcol = new int[PUFFS];
    private int nextPuff;

    private final float[] rx = new float[RINGS], ry = new float[RINGS], rage = new float[RINGS], rsize = new float[RINGS];
    private int nextRing;

    /** 一笔长墨：瞬步、坠星经过的路 */
    private final float[] kx0 = new float[STREAKS], ky0 = new float[STREAKS], kx1 = new float[STREAKS],
            ky1 = new float[STREAKS], kage = new float[STREAKS], kw = new float[STREAKS];
    private int streak;

    /** 影刃炸开的那一下：一簇尖刺和一点白光 */
    private static final int POPS = 16;
    private final float[] px = new float[POPS], py = new float[POPS], page = new float[POPS], psize = new float[POPS];
    private int nextPop;

    private final Brush brush = new Brush();
    private final Batch batch = new Batch();
    private final Rng rng = new Rng(9);
    float flash, rush;
    /** 速度线的方向（屏幕） */
    private float rushX = -1, rushY;

    /** 为真时，之后发出的一切都染成赤色（那是「晦」弄出来的动静） */
    boolean ember;
    private final boolean[] phot = new boolean[POPS], rhot = new boolean[RINGS];

    private final Assets as;

    Fx(Assets as) {
        this.as = as;
        for (int i = 0; i < GHOSTS; i++) ghosts[i] = new HeroBody.Ghost();
        java.util.Arrays.fill(rage, 9);
        java.util.Arrays.fill(wage, 9);
        java.util.Arrays.fill(kage, 9);
        java.util.Arrays.fill(qage, 9);
        java.util.Arrays.fill(page, 9);
    }

    // ---------------------------------------------------------------- 发出

    void ghost(HeroBody body, Rig rig, int tint, float life, float strength) {
        ghosts[nextGhost].life = life;
        ghosts[nextGhost].strength = strength;
        body.capture(ghosts[nextGhost], rig, tint);
        nextGhost = (nextGhost + 1) % GHOSTS;
    }

    /** 瞬影起手留在原地的那道影子 */
    void shed(HeroBody body, Rig rig, int tint) {
        shed(body, rig, tint, 0.46f);
    }

    void shed(HeroBody body, Rig rig, int tint, float life) {
        HeroBody.Ghost gh = ghosts[nextGhost];
        ghost(body, rig, tint, life, 1);
        gh.whole = true;
    }

    private static final int BLINKS = 5;
    static final float BLINK_TIME = 0.42f;
    private final float[] bx0 = new float[BLINKS], bx1 = new float[BLINKS], by0 = new float[BLINKS], by1 = new float[BLINKS], bage = {9, 9, 9, 9, 9};
    private int blink;

    /** 瞬影的那一笔：起手定下起点，之后落点跟着人走，直到凝回来 */
    void blinkFrom(float x, float y) {
        blink = (blink + 1) % BLINKS;
        bx0[blink] = bx1[blink] = x;
        by0[blink] = by1[blink] = y;
        bage[blink] = 0;
    }

    void blinkTo(float x, float y) {
        bx1[blink] = x;
        by1[blink] = y;
        bage[blink] = 0;
    }

    private final float[] bu = new float[4], bxy = new float[8], buv = new float[8];
    private final int[] bcol = {-1, -1, -1, -1};
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    private void blinks(Gfx g, View v) {
        for (int i = 0; i < BLINKS; i++) {
            float u = bage[i] / BLINK_TIME;
            if (u >= 1) continue;
            float x0 = v.sx(bx0[i], 0), y0 = v.sy(by0[i], 0), dx = v.sx(bx1[i], 0) - x0, dy = v.sy(by1[i], 0) - y0, len = M.hypot(dx, dy);
            if (len < 24) continue;
            dx /= len;
            dy /= len;
            bu[0] = len + 34;
            bu[1] = u;
            bu[2] = i * 0.31f + 0.1f;
            for (int k = 0; k < 4; k++) {
                float a = (k & 1) == 0 ? 0 : len + 34, b = k < 2 ? -72 : 72;
                buv[k * 2] = a;
                buv[k * 2 + 1] = b;
                bxy[k * 2] = x0 + dx * a - dy * b;
                bxy[k * 2 + 1] = y0 + dy * a + dx * b;
            }
            g.shaded(Shaders.TRAIL, bu, as.noise, null, null, bxy, buv, bcol, 4, QUAD, 6, false);
        }
    }

    /** 散开的墨从四周收拢回来 */
    void gather(float x, float y) {
        for (int i = 0; i < 14; i++) {
            float a = (i + rng.next()) * M.TAU / 14, r = rng.range(60, 118), s = r * 7.5f;
            puff(x + M.cos(a) * r, y + M.sin(a) * r * 0.9f, -M.cos(a) * s, -M.sin(a) * s * 0.9f, 9, 0.5f, 0.20f, 0.55f, i % 3 == 0 ? VIOLET : DUST);
        }
    }

    /** 每步记一次手足的位置；gain 为当前动作该留多浓的墨弧 */
    void track(Rig rig, float gain, float dt) {
        trailGain = M.approach(trailGain, gain, gain > trailGain ? 30 : 9, dt);
        for (float[] a : trail) System.arraycopy(a, 0, a, 2, (TRAIL - 1) * 2);
        System.arraycopy(trailLive, 0, trailLive, 1, TRAIL - 1);
        for (int i = 0; i < JOINTS.length; i++) {
            trail[i][0] = rig.x(JOINTS[i]) - Rig.OBL_X * rig.z(JOINTS[i]);
            trail[i][1] = rig.y(JOINTS[i]) - Rig.OBL_Y * rig.z(JOINTS[i]);
        }
        trailLive[0] = trailGain;
    }

    void ring(float x, float y, float size) {
        rx[nextRing] = x;
        ry[nextRing] = y;
        rage[nextRing] = 0;
        rsize[nextRing] = size;
        rhot[nextRing] = ember;
        nextRing = (nextRing + 1) % RINGS;
    }

    /** 水面荡开的一圈细纹 */
    void ripple(float x, float y, float size) {
        wx[nextRipple] = x;
        wy[nextRipple] = y;
        wage[nextRipple] = 0;
        wsize[nextRipple] = size;
        nextRipple = (nextRipple + 1) % RIPPLES;
    }

    private static final int RIPPLES = 14;
    private final float[] wx = new float[RIPPLES], wy = new float[RIPPLES], wage = new float[RIPPLES], wsize = new float[RIPPLES];
    private int nextRipple;

    private void ripples(Gfx g, View v) {
        for (int i = 0; i < RIPPLES; i++) {
            float u = wage[i] / 1.15f;
            if (u >= 1) continue;
            float e = 1 - (1 - u) * (1 - u), cx = v.sx(wx[i], 0), cy = v.sy(wy[i], 0) + 2;
            for (int k = 0; k < 2; k++) { // 里外两圈
                float r = 10 + wsize[i] * e * (1 - 0.42f * k);
                brush.begin();
                for (int p = 0; p <= 32; p++) {
                    float a = p / 32f * M.TAU, near = 0.6f + 0.4f * M.sin(a);
                    brush.add(cx + M.cos(a) * r, cy + M.sin(a) * r * 0.115f, 1.0f + 1.3f * near * (1 - u), M.alpha(M.sin(a) > 0 ? 0xD8F4EEF8 : 0xB0201830, (1 - u) * (1 - u) * (0.5f + 0.5f * near)));
                }
                brush.draw(g, as.soft, false);
            }
        }
    }

    /** 横着划过倒影的几道水光，把倒影切碎 */
    void cuts(Gfx g, View v, float x, float line, float k) {
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 17; i++) {
            float y = line + 5 + i * 8.5f + 2 * M.sin(v.time * 2.1f + i), s = M.noise(i * 1.7f + v.time * 0.9f), cx = v.sx(x, 0) + 90 * (M.noise(i * 2.3f - v.time * 0.7f) - 0.5f), len = (24 + 60 * s) * (1 + i * 0.03f);
            int c = M.alpha(i % 3 == 0 ? 0xC0E8E2EE : 0xC01B1528, k * 1.7f * s);
            batch.line(cx - len, y, cx + len * 0.2f, y, 0.3f, 1.7f, c & 0xFFFFFF, c);
            batch.line(cx + len * 0.2f, y, cx + len, y, 1.7f, 0.3f, c, c & 0xFFFFFF);
        }
        batch.end();
    }

    /** 起一笔长墨，之后用 {@link #streakTo} 拉长 */
    void streakFrom(float x, float y, float width) {
        streak = (streak + 1) % STREAKS;
        kx0[streak] = kx1[streak] = x;
        ky0[streak] = ky1[streak] = y;
        kage[streak] = 0;
        kw[streak] = width;
    }

    void streakTo(float x, float y) {
        kx1[streak] = x;
        ky1[streak] = y;
        kage[streak] = 0;
    }

    void pop(float x, float y, float size) {
        px[nextPop] = x;
        py[nextPop] = y;
        page[nextPop] = 0;
        psize[nextPop] = size;
        phot[nextPop] = ember;
        nextPop = (nextPop + 1) % POPS;
    }

    /** 墨点飞溅 */
    void splash(float x, float y, int count, float speed, float up, float violetShare) {
        for (int i = 0; i < count; i++) {
            int k = nextDrop;
            nextDrop = (nextDrop + 1) % DROPS;
            float a = rng.range(0, M.TAU), s = speed * rng.range(0.25f, 1);
            dx[k] = x + rng.range(-12, 12);
            dy[k] = y + rng.range(0, 8);
            dvx[k] = M.cos(a) * s;
            dvy[k] = Math.abs(M.sin(a)) * s * up;
            life[k] = max[k] = rng.range(0.3f, 0.8f);
            size[k] = rng.range(1.0f, 3.6f);
            dcol[k] = rng.next() < violetShare ? ember ? 0xFFF03A50 : 0xFF8A45E6 : ember ? 0xFF2A0A14 : 0xFF16111F;
        }
    }

    static final int DUST = 0, VIOLET = 1;

    /** 一团墨烟。speed 是初速，会很快被空气拖慢，体积继续洇开 */
    void puff(float x, float y, float vx, float vy, float size, float grow, float life, float alpha, int kind) {
        int k = nextPuff;
        nextPuff = (nextPuff + 1) % PUFFS;
        qx[k] = x;
        qy[k] = y;
        qvx[k] = vx;
        qvy[k] = vy;
        qage[k] = 0;
        qlife[k] = life * rng.range(0.8f, 1.25f);
        qsize[k] = size * rng.range(0.6f, 1.45f);
        qflat[k] = rng.range(0.5f, 0.95f);
        qgrow[k] = grow;
        qrot[k] = rng.range(0, M.TAU);
        qspin[k] = rng.range(-1.1f, 1.1f);
        int base = kind == VIOLET ? ember ? 0xFFB01A34 : 0xFF6A34C4 : rng.next() < 0.4f ? ember ? 0xFF6A2A38 : 0xFF4A3E60 : ember ? 0xFF280C16 : 0xFF1E1628;
        qcol[k] = M.alpha(base, alpha);
    }

    /** 贴着地向两边滚开的烟尘；power 0..1，lean 为负时多往后飞 */
    void dust(float x, float y, float power, float lean) {
        int n = 4 + (int) (12 * power);
        for (int i = 0; i < n; i++) {
            float s = (i % 2 == 0 ? 1 : -1) * rng.range(0.15f, 1) + lean;
            puff(x + s * 26, y + rng.range(3, 10), s * (320 + 520 * power), rng.range(6, 50 + 90 * power),
                    8 + 13 * power, 1.8f, 0.42f + 0.3f * power, 0.62f, i % 5 == 0 ? VIOLET : DUST);
        }
    }

    /** 凌空一蹬：墨向两侧和下方飞溅开，扁扁的一片 */
    void kickOff(float x, float y) {
        for (int i = 0; i < 12; i++) {
            float s = (i % 2 == 0 ? 1 : -1) * rng.range(0.2f, 1);
            puff(x + s * 20, y, s * 620, -rng.range(40, 330) * (1.1f - Math.abs(s)), 8, 1.7f, 0.42f, 0.6f, i % 3 == 0 ? VIOLET : DUST);
        }
        splash(x, y, 12, 460, -0.5f, 0.6f);
    }

    /** 朝四周炸开的一圈墨烟 */
    void burst(float x, float y, int count, float speed, float size, float violetShare) {
        for (int i = 0; i < count; i++) {
            float a = (i + rng.next()) * M.TAU / count, s = speed * rng.range(0.6f, 1.5f), r = size * rng.range(0.8f, 2.2f);
            puff(x + M.cos(a) * r, y + M.sin(a) * r, M.cos(a) * s, M.sin(a) * s, size * 0.72f, 1.6f, 0.42f, 0.5f, rng.next() < violetShare ? VIOLET : DUST);
        }
    }

    void rushing(float amount, float vx, float vy) {
        rush = Math.max(rush, amount);
        float d = M.hypot(vx, vy) + 1;
        rushX = -vx / d;
        rushY = vy / d;
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt) {
        for (HeroBody.Ghost gh : ghosts) gh.age += dt;
        for (int i = 0; i < TRAIL; i++) trailLive[i] = Math.max(0, trailLive[i] - dt * 5.4f);
        for (int i = 0; i < RINGS; i++) rage[i] += dt;
        for (int i = 0; i < RIPPLES; i++) wage[i] += dt;
        for (int i = 0; i < STREAKS; i++) kage[i] += dt;
        for (int i = 0; i < BLINKS; i++) bage[i] += dt;
        for (int i = 0; i < POPS; i++) page[i] += dt;
        for (int k = 0; k < DROPS; k++) {
            if (life[k] <= 0) continue;
            life[k] -= dt;
            dvy[k] -= 900 * dt;
            dvx[k] *= 1 - 1.5f * dt;
            dx[k] += dvx[k] * dt;
            dy[k] += dvy[k] * dt;
        }
        for (int k = 0; k < PUFFS; k++) {
            if (qage[k] >= qlife[k]) continue;
            qage[k] += dt;
            float drag = 1 - 4.0f * dt;
            qvx[k] *= drag;
            qvy[k] = qvy[k] * drag + 26 * dt;
            qx[k] += qvx[k] * dt;
            qy[k] += qvy[k] * dt;
            qrot[k] += qspin[k] * dt;
        }
        flash = M.approach(flash, 0, 13, dt);
        rush = M.approach(rush, 0, 9, dt);
    }

    /** 主角转身：所有留在场上的痕迹跟着镜像 */
    void flip() {
        for (HeroBody.Ghost gh : ghosts) {
            for (int i = 0; i < Rig.COUNT; i++) gh.rig.p[i * 3] = -gh.rig.p[i * 3];
            for (int i = 0; i < Rig.AXES; i++) gh.rig.ax[i * 3] = -gh.rig.ax[i * 3];
            for (int i = 0; i < gh.cape.length; i += 3) gh.cape[i] = -gh.cape[i];
            for (int i = 0; i < gh.face.length; i++) gh.face[i] = -gh.face[i];
        }
        for (float[] a : trail) for (int i = 0; i < TRAIL; i++) a[i * 2] = -a[i * 2];
        negate(dx, dvx, qx, qvx, qrot, qspin, rx, wx, kx0, kx1, px, bx0, bx1);
        rushX = -rushX;
    }

    /** 整个天地往回挪一截 */
    void shift(float d) {
        for (HeroBody.Ghost gh : ghosts) {
            for (int i = 0; i < Rig.COUNT; i++) gh.rig.p[i * 3] += d;
            for (int i = 0; i < gh.cape.length; i += 3) gh.cape[i] += d;
        }
        for (float[] a : trail) for (int i = 0; i < TRAIL; i++) a[i * 2] += d;
        slide(d, dx, qx, rx, wx, kx0, kx1, px, bx0, bx1);
    }

    private static void slide(float d, float[]... all) {
        for (float[] a : all) for (int i = 0; i < a.length; i++) a[i] += d;
    }

    static void negate(float[]... all) {
        for (float[] a : all) for (int i = 0; i < a.length; i++) a[i] = -a[i];
    }

    void clear() {
        for (HeroBody.Ghost gh : ghosts) gh.age = 1e9f;
        java.util.Arrays.fill(trailLive, 0);
    }

    // ---------------------------------------------------------------- 绘制

    void behind(Gfx g, View v, HeroBody body) {
        rings(g, v);
        ripples(g, v);
        batch.begin(g, as.puff, false);
        for (int k = 0; k < PUFFS; k++) {
            float u = qage[k] / qlife[k];
            if (u >= 1) continue;
            float open = 1 - (1 - u) * (1 - u) * (1 - u), r = qsize[k] * (1 + qgrow[k] * open);
            batch.sprite(v.sx(qx[k], 0), v.sy(qy[k], 0), r, r * qflat[k], qrot[k], M.alpha(qcol[k], (1 - u) * (1 - u * 0.4f)));
        }
        batch.end();
        blinks(g, v);
        for (int i = 0; i < STREAKS; i++) streak(g, v, i);
        for (int i = 0; i < GHOSTS; i++) {
            HeroBody.Ghost gh = ghosts[(nextGhost + i) % GHOSTS];
            if (gh.age < gh.life) body.drawGhost(g, v, gh, gh.strength * (1 - gh.age / gh.life));
        }
        sweep(g, v, trail[1], 0.6f);
    }

    /** 压在身前的：近侧手足的墨弧、墨点 */
    void front(Gfx g, View v) {
        sweep(g, v, trail[0], 1);
        batch.begin(g, as.soft, false);
        for (int k = 0; k < DROPS; k++) {
            if (life[k] <= 0) continue;
            float u = life[k] / max[k];
            float x = v.sx(dx[k], 0), y = v.sy(dy[k], 0), w = size[k] * (0.4f + 0.6f * u);
            int c = M.alpha(dcol[k], u);
            batch.line(x + dvx[k] * 0.004f + w, y - dvy[k] * 0.004f, x - dvx[k] * 0.022f, y + dvy[k] * 0.022f, w * 1.3f, w * 0.3f, c, c);
        }
        for (int i = 0; i < POPS; i++) {
            float u = page[i] / 0.26f;
            if (u >= 1) continue;
            float x = v.sx(px[i], 0), y = v.sy(py[i], 0), e = 1 - (1 - u) * (1 - u) * (1 - u);
            for (int k = 0; k < 11; k++) {
                float a = k * M.TAU / 11 + M.hash(i * 13 + k) * 0.5f, far = psize[i] * (0.55f + 0.75f * M.hash(i * 7 + k * 3));
                float r0 = far * e * 0.45f, r1 = far * e, w = (k % 3 == 0 ? 3.4f : 7) * psize[i] / 90 * (1 - u);
                int c = M.alpha(k % 3 == 0 ? 0xFFF6EEFF : k % 3 == 1 ? phot[i] ? 0xE0F03048 : 0xE0823CF0 : 0xF0160C28, 1 - u * u);
                batch.line(x + M.cos(a) * r0, y + M.sin(a) * r0, x + M.cos(a) * r1, y + M.sin(a) * r1, w, 0.3f, c, c);
            }
        }
        batch.end();
        for (int i = 0; i < POPS; i++) {
            if (page[i] < 0.10f) g.glow(v.sx(px[i], 0), v.sy(py[i], 0), psize[i] * 0.42f, M.alpha(phot[i] ? 0x9CFF8088 : 0x9CC8A0FF, 1 - page[i] / 0.10f), true);
        }
    }

    /** 手脚划出的弧：外面一层洇开的淡墨，中间一道实墨，再压一丝紫光 */
    private void sweep(Gfx g, View v, float[] a, float gain) {
        int n = 0;
        while (n < TRAIL && trailLive[n] > 0.02f) n++;
        if (n < 4) return;
        for (int layer = 0; layer < 3; layer++) {
            brush.begin();
            for (int p = 0; p < n; p++) {
                float s = p / (n - 1f), live = Math.min(1, trailLive[p] * 1.6f);
                float body = M.smooth(0, 0.12f, s) * (1 - s);
                float w = (layer == 0 ? 24 : layer == 1 ? 10 : 1.6f) * body * live * gain;
                int c = layer == 0 ? 0x50483670 : layer == 1 ? 0x9C1A1030 : 0xC8C8A0FF;
                brush.add(v.sx(a[p * 2], 0), v.sy(a[p * 2 + 1], 0), w + 0.2f, M.alpha(c, live * gain));
            }
            brush.draw(g, layer == 1 ? as.dry : as.soft, false);
        }
    }

    private void streak(Gfx g, View v, int i) {
        float u = kage[i] / 0.34f;
        if (u >= 1) return;
        float x0 = v.sx(kx0[i], 0), y0 = v.sy(ky0[i], 0), x1 = v.sx(kx1[i], 0), y1 = v.sy(ky1[i], 0);
        float len = M.hypot(x1 - x0, y1 - y0);
        if (len < 30) return;
        float nx = -(y1 - y0) / len, ny = (x1 - x0) / len;
        for (int layer = 0; layer < 5; layer++) {
            float side = (layer - 2) * 0.42f, w = kw[i] * (layer == 2 ? 0.5f : layer % 2 == 1 ? 0.26f : 0.13f);
            brush.begin();
            for (int p = 0; p < 16; p++) {
                float s = p / 15f, from = M.lerp(0.10f * Math.abs(layer - 2) + 0.72f * u * u, 1, 1 - s); // 起笔在人这头，尾巴先干
                float o = side * kw[i] * (0.5f + 0.5f * from) + 5 * (M.noise(p * 0.5f + layer * 9 + i * 3) - 0.5f);
                int c = layer == 2 ? 0xC0140A24 : layer % 2 == 1 ? 0xA01E1230 : 0xC08A4CF0;
                brush.add(M.lerp(x0, x1, from) + nx * o, M.lerp(y0, y1, from) + ny * o,
                        w * (0.25f + 0.75f * from) * M.smooth(1.0f, 0.80f, from) * (1 - 0.5f * u) + 0.1f, M.alpha(c, 1 - u));
            }
            brush.draw(g, layer == 0 || layer == 4 ? as.soft : as.dry, false);
        }
    }

    /** 贴地的冲击圈：两道细弧向外滑开，前缘亮、后面拖着淡墨 */
    private void rings(Gfx g, View v) {
        for (int i = 0; i < RINGS; i++) {
            float u = rage[i] / 0.5f;
            if (u >= 1) continue;
            float e = 1 - (1 - u) * (1 - u) * (1 - u), r = 16 + rsize[i] * e;
            float cx = v.sx(rx[i], 0), cy = v.sy(ry[i], 0);
            for (int layer = 0; layer < 3; layer++) {
                brush.begin();
                float k = layer == 0 ? 0.90f : 1;
                for (int p = 0; p < 46; p++) {
                    float a = p / 45f * M.TAU + i;
                    float wob = 0.75f + 0.5f * M.noise(p % 45 * 0.5f + i * 19);
                    brush.add(cx + M.cos(a) * r * k, cy + M.sin(a) * r * 0.17f * k,
                            (layer == 0 ? 11 : layer == 1 ? 4.2f : 1.3f) * wob * (1 - u) + 0.2f,
                            M.alpha(layer == 0 ? 0x60301E48 : layer == 1 ? 0xD0140C20 : rhot[i] ? 0xE8FF6070 : 0xD8B488FF, 1 - u));
                }
                brush.draw(g, as.soft, false);
            }
        }
    }

    /** 盖在整屏上的：速度线、闪光 */
    void screen(Gfx g, View v, float w, float h) {
        if (rush > 0.03f) {
            batch.begin(g, as.soft, false);
            float span = w + 900;
            for (int i = 0; i < 26; i++) {
                float lane = M.hash(i * 3 + 7) - 0.5f, len = 160 + M.hash(i) * 420;
                float run = (M.hash(i * 11) * span + v.time * (2600 + 1500 * M.hash(i * 5))) % span - span / 2;
                // 离画面中央越远越明显，别糊住人
                float off = Math.abs(lane) * 2, k = M.smooth(0.18f, 0.7f, off);
                float cx = w / 2 + rushX * run - rushY * lane * (w + h), cy = h / 2 + rushY * run + rushX * lane * (Math.abs(rushY) > 0.5f ? w : h) * 1.1f;
                int c = M.alpha(i % 5 == 0 ? 0xA07A45D8 : 0x8C1A1226, rush * k);
                batch.line(cx, cy, cx + rushX * len, cy + rushY * len, 1.2f + 3.4f * M.hash(i * 2), 0.4f, c, c & 0xFFFFFF);
            }
            batch.end();
        }
        if (flash > 0.02f) g.rect(-90, -90, w + 90, h + 90, M.alpha(0x70EADFFF, flash));
    }

    /** 下冲时裹住前脚的锋芒 */
    void spear(Gfx g, View v, Rig rig, float vx, float vy, float amount) {
        if (amount <= 0.02f) return;
        float x = v.sx(rig.x(Rig.TOE_N), rig.z(Rig.TOE_N)), y = v.sy(rig.y(Rig.TOE_N), rig.z(Rig.TOE_N));
        float d = M.hypot(vx, vy) + 1, ux = -vx / d, uy = vy / d; // 屏幕坐标里指向来路
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 7; i++) {
            float side = (i - 3) * 7.5f, len = (210 - 34 * Math.abs(i - 3)) * amount * (0.8f + 0.4f * M.noise(v.time * 30 + i * 7));
            float sx = x - ux * (12 - Math.abs(i - 3) * 7) - uy * side, sy = y - uy * (12 - Math.abs(i - 3) * 7) + ux * side;
            int c = M.alpha(i == 3 ? 0xF0EBDCFF : i % 2 == 0 ? 0xC87C3CE8 : 0xD01A0E2C, amount);
            batch.line(sx, sy, x + ux * len - uy * side * 1.9f, y + uy * len + ux * side * 1.9f, i == 3 ? 4 : 7, 0.5f, c, c & 0xFFFFFF);
        }
        batch.end();
        g.glow(x, y, 44 * amount, 0x908A35FF, true);
    }
}
