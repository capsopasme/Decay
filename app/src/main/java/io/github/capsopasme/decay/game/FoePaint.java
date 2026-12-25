package io.github.capsopasme.decay.game;

/**
 * 小怪的画法：原画拆成的部件绕各自的关节转动，一只怪的所有部件攒成一次绘制。
 * 坐标用原画像素（y 向下），再按 {@link #SIZE} 缩到世界里。
 */
final class FoePaint {
    /** 每个原画像素合多少世界单位；脚底中心在原画上的位置 */
    private static final float[] SIZE = {0.078f, 0.088f, 0.088f}, OX = {1170, 1150, 1230}, OY = {1612, 1612, 1420};
    private static final int MAX = 90;

    private final Assets as;
    private final float[] xy = new float[MAX * 8], uv = new float[MAX * 8];
    private final int[] col = new int[MAX * 4];
    private final short[] idx = new short[MAX * 6];
    private int n;
    private final Batch batch = new Batch();
    private final float[] lid = new float[40];

    // 当前这只怪的整体摆放
    private float rx, ry, kx, ky, ct, st, ox, oy, pivot;

    FoePaint(Assets as) {
        this.as = as;
        for (int i = 0; i < MAX; i++) {
            int a = i * 4;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, idx, i * 6, 6);
        }
    }

    /** @param flip 1 按原画朝向，-1 左右翻过来，中间值是转身的过程 */
    private void place(int kind, float x, float y, float flip, float sx, float sy, float tilt, float mid) {
        n = 0;
        ox = OX[kind];
        oy = OY[kind];
        float f = Math.abs(flip) < 0.2f ? 0.2f * M.sign(flip) : flip;
        kx = SIZE[kind] * f * sx;
        ky = SIZE[kind] * sy;
        rx = x;
        ry = y;
        ct = M.cos(tilt);
        st = M.sin(tilt);
        pivot = -mid;
    }

    private float outX, outY;

    /** 原画上的点落在屏幕哪里 */
    private void at(float ax, float ay) {
        float x = (ax - ox) * kx, y = (ay - oy) * ky - pivot;
        outX = rx + x * ct - y * st;
        outY = ry + pivot + x * st + y * ct;
    }

    /** 放一个部件：绕自己的关节转 rot，再在原画坐标里挪 (dx,dy)、缩放 (sx,sy) */
    private void part(int[] p, float rot, float dx, float dy, float sx, float sy, int color) {
        if (n >= MAX) return;
        float c = M.cos(rot), s = M.sin(rot);
        for (int i = 0; i < 4; i++) {
            float x = (p[(i & 1) == 0 ? 0 : 2] - p[8]) * sx, y = (p[i < 2 ? 1 : 3] - p[9]) * sy;
            at(p[8] + x * c - y * s + dx, p[9] + x * s + y * c + dy);
            int k = n * 4 + i;
            xy[k * 2] = outX;
            xy[k * 2 + 1] = outY;
            uv[k * 2] = p[(i & 1) == 0 ? 4 : 6];
            uv[k * 2 + 1] = p[i < 2 ? 5 : 7];
            col[k] = color;
        }
        n++;
    }

    private void part(int[] p, float rot, int color) {
        part(p, rot, 0, 0, 1, 1, color);
    }

    private void flush(Gfx g, Tex t, int lift) {
        if (n > 0) g.tris(t, xy, uv, col, n * 4, idx, n * 6, lift, false);
        n = 0;
    }

    // ---------------------------------------------------------------- 一只一只画

    void draw(Gfx g, View v, Combat c, Hero h, float screenW, float dark) {
        int day = M.mix(0xFFFFFFFF, 0xFFB8AED8, dark);
        spores(g, v, c);
        for (Foe d : c.foes) {
            if (d.spare() || d.kind == Foe.CORE) continue;
            float x = v.sx(d.x, 0), y = v.sy(d.y, 0);
            if (x < -420 || x > screenW + 520) continue;
            if (d.alive && d.floor > -9999) shadow(g, v, d);
            int lift = !d.alive ? 0 : d.hurt <= 0.05f ? 0x1E1C24 : d.hurt > 0.15f ? 0x908AA0 : 0x383048;
            if (d.kind == Foe.SHROOM) shroom(g, d, x, y, day, lift);
            else if (d.kind == Foe.FROST) frost(g, d, x, y, day, lift, v.time);
            else drake(g, d, h, x, y, day, lift);
            if (d.alive && d.hp < d.max) health(g, d, x, y);
        }
    }

    private void shadow(Gfx g, View v, Foe d) {
        float k = 1 - M.clamp((d.y - d.floor) / 420, 0, 0.75f);
        g.save();
        g.translate(v.sx(d.x, 0), v.sy(d.floor, 0) + 1);
        g.affine(1, 0, 0, 0.15f, 0, 0);
        g.glow(0, 0, (d.kind == Foe.SHROOM ? 56 : 50) * (0.5f + 0.5f * k), M.alpha(0xA0100A18, k), false);
        g.restore();
    }

    private void health(Gfx g, Foe d, float x, float y) {
        float len = 54, left = x - len / 2, top = y - (d.kind == Foe.SHROOM ? 126 : d.kind == Foe.FROST ? 150 : 128);
        batch.begin(g, as.soft, false);
        batch.line(left - 3, top, left + len + 3, top, 4.0f, 4.0f, 0xB0140E1C, 0xB0140E1C);
        batch.line(left, top, left + len * M.clamp(d.shown / d.max, 0, 1) + 1, top, 2.4f, 2.4f, 0xF0C8483A, 0xF0C8483A);
        batch.line(left, top, left + len * M.clamp(d.hp / d.max, 0, 1) + 1, top, 2.4f, 2.4f, 0xFFB98CFF, 0xFFE8D8FF);
        batch.end();
    }

    /** 0 远臂 1 远腿 2 近腿 3 身 4 闭眼 5 近臂 6 伞。原画朝右 */
    private void shroom(Gfx g, Foe d, float x, float y, int day, int lift) {
        int[][] p = FoeArt.SHROOM;
        float u = d.alive ? 0 : d.gone / Foe.FADE[Foe.SHROOM];
        float stride = d.act == Foe.ROAM && !d.thrown ? 1 : 0, w = d.walk;
        float sq = d.squash, wide = 1 + (1 - sq) * 0.75f, shake = d.act == Foe.WIND ? 2.2f * M.sin(d.t * 70) : 0;
        int body = day, cap = day;
        if (!d.alive) { // 泄了气似的瘪下去，伞自己飞走
            sq = M.lerp(sq, 0.12f, M.smooth(0, 0.3f, u));
            wide = 1 + 0.7f * M.smooth(0, 0.3f, u);
            body = M.alpha(day, 1 - M.smooth(0.2f, 0.45f, u));
            cap = M.alpha(day, 1 - M.smooth(0.7f, 1, u));
        }
        float bob = stride * 26 * Math.abs(M.sin(w)), roll = stride * 0.07f * M.sin(w) + d.tilt * d.face * -1;
        place(Foe.SHROOM, x + shake, y - bob * SIZE[0], d.face, wide, sq, d.thrown ? roll + 0.5f * M.clamp(-d.vx / 430, -1, 1) * (d.act == Foe.STRIKE ? 1 : 0.4f) : roll, d.mid());
        boolean air = d.thrown && d.alive;
        float swing = 0.62f * stride * M.sin(w);
        part(p[0], air ? -1.5f : 0.5f * swing + (d.act == Foe.WIND ? 0.9f : 0), body);
        part(p[1], air ? -0.75f : swing, 0, bob * (M.sin(w) > 0 ? 0.2f : 0.9f), 1, 1, body);
        part(p[2], air ? 0.55f : -swing, 0, bob * (M.sin(w) > 0 ? 0.9f : 0.2f), 1, 1, body);
        part(p[3], 0, body);
        boolean shut = d.hurt > 0 || !d.alive || (d.age * 0.37f + d.phase) % 1 < 0.035f;
        if (shut) part(p[4], 0, body);
        part(p[5], air ? 1.7f : 0.5f * swing + (d.act == Foe.WIND ? 0.9f : 0), body);
        // 伞比身子慢半拍：压下去时往下陷，弹起来时往上颠
        float lag = (1 - sq) * -120 + (stride > 0 ? 14 * M.sin(w * 2 - 0.9f) : 0) + (air ? -46 * M.clamp(-d.vy / 500, -1, 1) : 0);
        if (d.alive) {
            part(p[6], -roll * 0.8f + 0.03f * M.sin(d.age * 2.3f), 0, lag, 1 + (1 - sq) * 0.18f, 1 - (1 - sq) * 0.1f, cap);
        } else {
            float s = u * Foe.FADE[Foe.SHROOM];
            place(Foe.SHROOM, x + 90 * s, y - 330 * s + 420 * s * s, d.face, 1, 1, s * 7.5f, 80);
            part(p[6], 0, cap);
        }
        flush(g, as.shroom, lift);
    }

    /** 0 躯 1 左拳 2 右拳 3 4 碎冰。左拳在前（朝着主角那一侧） */
    private void frost(Gfx g, Foe d, float x, float y, int day, int lift, float time) {
        int[][] p = FoeArt.FROST;
        float a = d.age, k = SIZE[Foe.FROST];
        if (!d.alive) {
            shatter(g, d, x, y, day);
            return;
        }
        place(Foe.FROST, x, y, 1, 1 + (1 - d.squash) * 0.5f, 0.5f + 0.5f * d.squash, d.tilt * 0.6f, d.mid());
        float side = d.face < 0 ? 1 : -1; // 哪只拳在前
        int lead = d.face < 0 ? 1 : 2, rear = 3 - lead;
        float wind = M.clamp(-d.punch / 46, 0, 1), out = Math.max(0, d.punch);
        part(p[3], a * 0.8f, 40 * M.sin(a * 0.9f), 50 * M.sin(a * 1.3f), 1.3f, 1.3f, day);
        part(p[4], -a * 0.7f, 36 * M.sin(a * 0.8f + 2), 56 * M.sin(a * 1.1f + 1), 1.3f, 1.3f, day);
        part(p[rear], 0.06f * M.sin(a * 1.7f + 1), side * -20 * wind, 26 * M.sin(a * 1.9f + 1.4f), 1, 1, day);
        part(p[0], 0.02f * M.sin(a * 1.3f), 0, 10 * M.sin(a * 1.9f), 1, 1, day);
        // 出拳时整只手横过来，指节朝前
        float fly = M.smooth(0, 60, Math.abs(d.punch)), hx = -side * d.punch / k, hy = -(d.punchY - 26) / k * fly;
        part(p[lead], (0.05f * M.sin(a * 1.6f)) * (1 - fly) + side * 1.35f * fly, hx, 22 * M.sin(a * 1.9f + 0.6f) * (1 - fly) + hy, 1 + 0.12f * fly, 1 + 0.12f * fly, day);
        if (out > 20) { // 一道寒气跟着拳头
            at(p[lead][8] + hx, p[lead][9] + hy);
            float fx = outX, fy = outY;
            batch.begin(g, as.soft, false);
            for (int i = -1; i <= 1; i++) batch.line(fx + side * 14, fy + i * 11, fx + side * Math.min(out, 190 - 40 * Math.abs(i)), fy + i * 7, i == 0 ? 13 : 5, 0.5f, i == 0 ? 0x90A8E8F8 : 0xC0F0FDFF, 0x00A8E8F8);
            batch.end();
        }
        flush(g, as.frost, lift);
        float angry = Math.max(wind, d.act == Foe.STRIKE ? 1 : 0), glow = 0.45f + 0.2f * M.sin(a * 2.7f) + 0.9f * angry;
        for (int i = 0; i < 2; i++) {
            at(i == 0 ? 945 : 1182, i == 0 ? 716 : 706);
            g.glow(outX, outY, (13 + 9 * angry), M.alpha(0xC060D8FF, glow), true);
        }
        if (wind > 0.05f) {
            at(p[lead][8] + hx, p[lead][9] + hy);
            g.glow(outX, outY, 40 * wind, M.alpha(0xB080E8FF, wind), true);
        }
    }

    private static final int CX = 6, CY = 8;

    /** 碎：把躯干切成一格格三角片，从裂口往外崩开、翻转、坠落 */
    private void shatter(Gfx g, Foe d, float x, float y, int day) {
        float s = d.gone, u = s / Foe.FADE[Foe.FROST], e = 1 - (1 - M.clamp(u * 1.5f, 0, 1)) * (1 - M.clamp(u * 1.5f, 0, 1));
        place(Foe.FROST, x, y, 1, 1, 1, d.tilt * 0.6f, d.mid());
        int[] p = FoeArt.FROST[0];
        int color = M.alpha(day, 1 - M.smooth(0.55f, 1, u));
        for (int q = 0; q < CX * CY; q++) {
            int cx = q % CX, cy = q / CX;
            float mx = 0, my = 0, r = M.hash(q * 13 + 5);
            for (int i = 0; i < 4; i++) { // 四角各自歪一点，相邻的片共用同一个歪法，拼起来严丝合缝
                int gx = cx + (i & 1), gy = cy + (i >> 1), key = gx * 31 + gy * 17;
                float jx = gx == 0 || gx == CX ? 0 : (M.hash(key) - 0.5f) * 0.8f, jy = gy == 0 || gy == CY ? 0 : (M.hash(key + 7) - 0.5f) * 0.8f;
                float fx = (gx + jx) / CX, fy = (gy + jy) / CY;
                uv[(q * 4 + i) * 2] = M.lerp(p[4], p[6], fx);
                uv[(q * 4 + i) * 2 + 1] = M.lerp(p[5], p[7], fy);
                xy[(q * 4 + i) * 2] = M.lerp(p[0], p[2], fx);
                xy[(q * 4 + i) * 2 + 1] = M.lerp(p[1], p[3], fy);
                mx += xy[(q * 4 + i) * 2] * 0.25f;
                my += xy[(q * 4 + i) * 2 + 1] * 0.25f;
            }
            float away = (0.5f + 1.1f * r) * e, spin = (r - 0.5f) * 9 * u, c = M.cos(spin), t = M.sin(spin), size = 1 - 0.45f * u;
            float dx = (mx - 1150) * away + 260 * away * (r - 0.3f), dy = (my - 760) * away + 1500 * s * s;
            for (int i = 0; i < 4; i++) {
                int o = (q * 4 + i) * 2;
                float ax = (xy[o] - mx) * size, ay = (xy[o + 1] - my) * size;
                at(mx + ax * c - ay * t + dx, my + ax * t + ay * c + dy);
                xy[o] = outX;
                xy[o + 1] = outY;
                col[q * 4 + i] = color;
            }
        }
        n = CX * CY;
        for (int i = 1; i <= 2; i++) part(FoeArt.FROST[i], (i == 1 ? -3 : 4) * u, (i == 1 ? -300 : 340) * e, 1500 * s * s - 200 * e, 1, 1, color);
        flush(g, as.frost, 0);
        if (u < 0.2f) g.glow(x, y - d.mid(), 120 * (0.4f + 3 * u), M.alpha(0xD0C8F6FF, 1 - u * 5), true);
    }

    /** 三只眼球的圆心和半径 */
    private static final float[] EYE_R = {80, 88, 90}, BALL_X = {934, 1112, 1305}, BALL_Y = {628, 490, 595};

    /** 0 远翅 1 近翅 2 3 触角 4 远臂 5 近臂 6 远腿 7 近腿 8 尾 9 身 10 瞳。原画朝左 */
    private void drake(Gfx g, Foe d, Hero h, float x, float y, int day, int lift) {
        int[][] p = FoeArt.DRAKE;
        float a = d.age, u = d.alive ? 0 : d.gone / Foe.FADE[Foe.DRAKE], s = d.gone;
        boolean dive = d.act == Foe.STRIKE && d.alive;
        float beat = a * (d.act == Foe.WIND ? 17 : d.act == Foe.ROAM && d.t > 0.01f ? 12 : 9) + d.phase, flap = M.sin(beat + 0.5f * M.sin(beat));
        float wing = dive ? 0.75f + 0.08f * M.sin(a * 40) : 0.62f * flap + 0.12f;
        float lagged = M.sin(beat - 0.8f), size = 1, spin = d.tilt * (d.face < 0 ? 1 : -1);
        int color = day;
        float px = x, py = y + 5 * flap;
        if (!d.alive) { // 翻着跟头栽下去，越缩越小
            spin += 11 * u;
            size = 1 - 0.75f * M.smooth(0.15f, 1, u);
            wing = -0.9f;
            px += 120 * s;
            py += -170 * s + 520 * s * s;
            color = M.alpha(day, 1 - M.smooth(0.75f, 1, u));
        }
        place(Foe.DRAKE, px, py, -d.face, size * (1 + (1 - d.squash) * 0.6f), size * (0.4f + 0.6f * d.squash), spin, d.mid());
        float fold = dive ? 0.72f : 1;
        part(p[0], wing, 0, 0, fold, 1, color);
        part(p[2], 0.10f * lagged + (dive ? 0.5f : 0), color);
        part(p[4], 0.22f * M.sin(a * 3) + (dive ? 0.6f : 0), color);
        part(p[6], 0.16f * lagged + (dive ? 0.5f : 0), color);
        part(p[8], 0.10f * M.sin(a * 4.2f), color);
        part(p[9], 0, color);
        // 三只眼各看各的，但都盯着主角；吃痛时缩成一点乱转
        float lookX = (h.x - d.x) * (d.face < 0 ? 1 : -1), lookY = -(h.y + 80 - d.y - 70), far = M.hypot(lookX, lookY) + 1;
        for (int i = 0; i < 3; i++) {
            float ex = lookX / far * 34, ey = lookY / far * 34, tiny = 1;
            if (d.hurt > 0 || !d.alive) {
                ex = 40 * M.cos(a * 26 + i * 2 + s * 30);
                ey = 40 * M.sin(a * 26 + i * 2 + s * 30);
                tiny = 0.6f;
            } else if (d.act == Foe.WIND) {
                tiny = 0.72f; // 盯死了
            }
            part(p[10], 0, BALL_X[i] + ex - p[10][8], BALL_Y[i] + ey - p[10][9], tiny, tiny, color);
        }
        part(p[3], 0.10f * M.sin(beat - 1.1f) + (dive ? 0.5f : 0), color);
        part(p[1], -wing, 0, 0, fold, 1, color);
        part(p[7], -0.12f * lagged + (dive ? 0.4f : 0), color);
        part(p[5], -0.18f * M.sin(a * 3 + 0.7f) + (dive ? 0.7f : 0), color);
        flush(g, as.drake, lift);
        if (!d.alive || lift != 0) return;
        for (int i = 0; i < 3; i++) { // 眼皮：各眨各的，蓄势时一齐压下来
            float blink = M.smooth(0.05f, 0.02f, Math.abs((a * 0.31f + d.phase + i * 0.17f) % 1 - 0.5f));
            float shut = Math.max(blink, d.act == Foe.WIND ? 0.42f : dive ? 0.30f : 0);
            if (shut > 0.04f) eyelid(g, i, shut, day);
        }
    }

    /** 从上往下盖住眼球 shut 这么多的一片绿 */
    private void eyelid(Gfx g, int i, float shut, int day) {
        float cut = -1 + 2 * shut, half = (float) Math.sqrt(Math.max(0, 1 - cut * cut));
        // 从左边的交点沿上缘走到右边的交点（y 向下，上缘是 3/2 π）
        float from = (float) Math.atan2(cut, -half), to = (float) Math.atan2(cut, half);
        if (from < 0) from += M.TAU;
        if (to < from) to += M.TAU;
        int m = 16;
        for (int k = 0; k < m; k++) {
            float a = M.lerp(from, to, k / (m - 1f));
            at(BALL_X[i] + M.cos(a) * EYE_R[i], BALL_Y[i] + M.sin(a) * EYE_R[i]);
            lid[k * 2] = outX;
            lid[k * 2 + 1] = outY;
        }
        g.poly(lid, m, tint(0xFF7CBE86, day));
        batch.begin(g, as.soft, false);
        batch.line(lid[0], lid[1], lid[m * 2 - 2], lid[m * 2 - 1], 1.5f, 1.5f, 0xFF1E2A20, 0xFF1E2A20);
        batch.end();
    }

    private static int tint(int c, int by) {
        int r = (c >> 16 & 255) * (by >> 16 & 255) / 255, gg = (c >> 8 & 255) * (by >> 8 & 255) / 255, b = (c & 255) * (by & 255) / 255;
        return c & 0xFF000000 | r << 16 | gg << 8 | b;
    }

    /** 孢子团：几朵紫褐的淡墨胀开，里面浮着亮点 */
    private void spores(Gfx g, View v, Combat c) {
        for (int i = 0; i < Combat.SPORES; i++) {
            float a = c.sporeAge[i];
            if (a >= Combat.SPORE_TIME) continue;
            float u = a / Combat.SPORE_TIME, e = 1 - (1 - u) * (1 - u) * (1 - u), fade = M.smooth(1, 0.45f, u);
            float x = v.sx(c.sporeX[i], 0), y = v.sy(c.sporeY[i], 0);
            batch.begin(g, as.puff, false);
            for (int k = 0; k < 9; k++) {
                float r = 20 + 34 * e * (0.6f + 0.6f * M.hash(k * 7 + i)), px = (k - 4) * 20 * e, py = -12 - 26 * M.hash(k * 3 + i) * e;
                batch.sprite(x + px, y + py, r, r * 0.8f, k * 1.7f + u, M.alpha(k % 3 == 0 ? 0xC0B890A8 : 0xB06E4A86, fade));
            }
            batch.end();
            batch.begin(g, as.soft, false);
            for (int k = 0; k < 14; k++) {
                float px = (M.hash(k * 5 + i) - 0.5f) * 170 * e, py = -8 - 74 * M.hash(k * 11 + i) * e - 6 * M.sin(a * 5 + k);
                batch.line(x + px - 1.6f, y + py, x + px + 1.6f, y + py, 1.7f, 1.7f, M.alpha(0xE0F4E4C8, fade), M.alpha(0xE0F4E4C8, fade));
            }
            batch.end();
        }
    }
}
