package io.github.capsopasme.decay.game;

/** 招式和纸偶的画法：刀光、飞笠、鬼面、墨莲、蚀日、技能键 */
final class Arts {
    private final Assets as;
    private final Brush brush = new Brush();
    private final float[] quadXy = new float[8], quadUv = new float[8];
    private final int[] quadC = new int[8];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};
    private final float[] poly = new float[72];

    Arts(Assets as) {
        this.as = as;
    }

    private static float smooth(float a, float b, float x) {
        return M.smooth(a, b, x);
    }

    // ---------------------------------------------------------------- 刀光

    private static final float[] RX = {178, 152, 228}, RY = {58, 160, 80}, TILT = {0.13f, 0, -0.09f},
            FROM = {165, -64, 74}, TO = {395, 116, 440}, CX = {26, 16, 4}, CY = {100, 98, 98};
    private static final float[] LAYER_R = {0.90f, 1.0f, 1.10f, 1.15f}, LAYER_W = {40, 23, 10, 3.2f};
    private static final int[] LAYER_C = {0x802C2048, 0xF4120A20, 0xE89C4EF6, 0xFFFFF6FF};

    void slashes(Gfx g, View v, Combat c, float hx, float hy) {
        for (int i = 0; i < Combat.SLASHES; i++) {
            float age = c.slashAge[i];
            if (age >= 0.3f) continue;
            int k = c.slashKind[i];
            float sweep = smooth(-0.01f, k == 2 ? 0.14f : 0.06f, age), tail = smooth(0.07f, 0.3f, age);
            float alpha = 1 - smooth(0.17f, 0.3f, age);
            float head = M.lerp(FROM[k], TO[k], sweep) * M.DEG, end = M.lerp(FROM[k], TO[k], tail * 0.92f) * M.DEG;
            if (Math.abs(head - end) < 0.05f) continue;
            float ct = M.cos(TILT[k]), st = M.sin(TILT[k]);
            float cx = hx + CX[k], cy = hy + CY[k];
            float size = k == 2 ? 1.25f : 1;
            for (int layer = 0; layer < 4; layer++) {
                brush.begin();
                int n = 30;
                for (int p = 0; p < n; p++) {
                    float s = p / (n - 1f), a = M.lerp(head, end, s);
                    float ex = M.cos(a) * RX[k] * LAYER_R[layer], ey = M.sin(a) * RY[k] * LAYER_R[layer];
                    float w = LAYER_W[layer] * size * (s < 0.12f ? 0.35f + s / 0.12f * 0.65f : 1 - 0.7f * (s - 0.12f));
                    brush.add(v.sx(cx + ex * ct - ey * st, 0), v.sy(cy + ex * st + ey * ct, 0), w,
                            M.alpha(LAYER_C[layer], alpha));
                }
                brush.draw(g, as.brush, false);
            }
            float ex = M.cos(head) * RX[k], ey = M.sin(head) * RY[k];
            g.glow(v.sx(cx + ex * ct - ey * st, 0), v.sy(cy + ex * st + ey * ct, 0), 46 * size,
                    M.alpha(0xB09040FF, alpha), true);
        }
    }

    // ---------------------------------------------------------------- 飞笠

    void hat(Gfx g, View v, Combat c, HeroBody body) {
        if (!c.hatOut) return;
        float spin = c.hatAge * 31;
        for (int i = 2; i >= 0; i--) { // 旋转的虚影
            body.flyingHat(g, v.sx(c.hatPast[i * 2], 0), v.sy(c.hatPast[i * 2 + 1], 0), spin - (i + 1) * 1.1f, 1.65f,
                    M.alpha(0xFF9060E0, 0.34f - i * 0.09f));
        }
        float x = v.sx(c.hatX, 0), y = v.sy(c.hatY, 0);
        for (int layer = 0; layer < 3; layer++) { // 割开空气的圆刃
            float r = layer == 0 ? 70 : layer == 1 ? 86 : 93;
            brush.begin();
            for (int p = 0; p < 30; p++) {
                float s = p / 29f, a = spin * 0.7f - s * 5.2f + layer * 2.1f;
                brush.add(x + M.cos(a) * r, y + M.sin(a) * r * 0.42f, (layer == 0 ? 13 : layer == 1 ? 4.5f : 1.8f) * (1 - s * 0.8f),
                        layer == 0 ? 0xB0180C2A : layer == 1 ? 0xD0964AF0 : 0xF0F6ECFF);
            }
            brush.draw(g, as.brush, false);
        }
        body.flyingHat(g, x, y, spin, 1.7f, 0xFFFFFFFF);
        g.glow(x, y, 74, 0x708030E0, true);
    }

    // ---------------------------------------------------------------- 鬼面

    /** face 贴图里头骨中心 */
    private static final float FACE_X = 170, FACE_Y = 130;

    private void face(Gfx g, float x, float y, float k, float squash, float tilt, int color, boolean add) {
        Tex t = as.face;
        float kw = k * 260f / t.w, kh = k * 215f / t.h; // 按原尺寸摆放
        float ax = FACE_X / 260 * t.w, ay = FACE_Y / 215 * t.h;
        float ct = M.cos(tilt), st = M.sin(tilt);
        for (int i = 0; i < 4; i++) {
            float u = (i & 1) == 0 ? 0 : t.w, w = i < 2 ? 0 : t.h;
            float dx = (u - ax) * kw, dy = (w - ay) * kh * squash;
            quadXy[i * 2] = x + dx * ct - dy * st;
            quadXy[i * 2 + 1] = y + dx * st + dy * ct;
            quadUv[i * 2] = u;
            quadUv[i * 2 + 1] = w;
            quadC[i] = color;
        }
        g.tris(t, quadXy, quadUv, quadC, 4, QUAD, 6, 0, add);
    }

    /** 鬼面身后拖的几股气 */
    private void trails(Gfx g, float x, float y, float k, float time, float alpha) {
        for (int j = 0; j < 5; j++) {
            brush.begin();
            for (int p = 0; p < 20; p++) {
                float s = p / 19f;
                float wave = M.sin(s * 7 - time * 17 + j * 1.9f) * 24 * s * k;
                brush.add(x - (30 + s * (250 + 30 * j)) * k, y + ((j - 2) * 25 + wave + (j - 2) * 22 * s) * k,
                        (j % 2 == 0 ? 20 : 9) * k * (1 - s * 0.7f),
                        M.alpha(j % 2 == 0 ? 0xD81C1030 : 0xC09050E8, alpha));
            }
            brush.draw(g, as.brush, false);
        }
    }

    void devour(Gfx g, View v, Combat c) {
        if (c.devourAge >= Combat.DEVOUR_TIME) return;
        float u = c.devourAge / Combat.DEVOUR_TIME;
        float k = 0.55f + 0.85f * smooth(0, 0.35f, u) + 0.25f * smooth(0.8f, 1, u);
        float alpha = 1 - smooth(0.76f, 1, u);
        float x = v.sx(c.devourX, 0), y = v.sy(c.devourY, 0);
        float bite = 1 + 0.16f * M.sin(c.devourAge * 30); // 一张一合
        g.glow(x - 20 * k, y, 150 * k, M.alpha(0xD0100820, alpha), false);
        trails(g, x, y, k, c.devourAge, alpha);
        face(g, x - 26, y + 4, k * 1.22f, bite, 0.08f, M.alpha(0xFF3A1C68, alpha * 0.75f), false);
        face(g, x, y, k, bite, 0, M.alpha(0xFFC4ACE8, alpha), false);
        face(g, x, y, k, bite, 0, M.alpha(0xFF4A1C90, alpha * 0.28f), true);
        g.glow(x - 9 * k, y - 6 * k * bite, 17 * k, M.alpha(0xF0C070FF, alpha), true);
        g.glow(x + 20 * k, y - 5 * k * bite, 15 * k, M.alpha(0xF0C070FF, alpha), true);
    }

    // ---------------------------------------------------------------- 墨莲

    void lotus(Gfx g, View v, Combat c, boolean front) {
        float age = c.lotusAge;
        if (age >= Combat.LOTUS_TIME) return;
        float grow = 1 - (float) Math.pow(1 - M.clamp(age / 0.24f, 0, 1), 3);
        float fade = 1 - smooth(0.55f, Combat.LOTUS_TIME, age);
        int petals = front ? 6 : 7;
        for (int i = 0; i < petals; i++) {
            float spread = front ? -62 + i * 24.8f : -76 + i * 25.3f;
            float a = spread * M.DEG * (0.75f + 0.25f * grow) + 0.02f * M.sin(age * 9 + i);
            float len = (front ? 128 : 236) * grow * (0.86f + 0.28f * M.hash(i * 5 + (front ? 40 : 0)));
            float bx = c.lotusX + M.sin(a) * 40, by = c.lotusY + (front ? -4 : 6);
            float mx = c.lotusX + M.sin(a) * len * 1.12f, my = c.lotusY + M.cos(a) * len * 0.30f;
            float tx = c.lotusX + M.sin(a) * len * 0.86f, ty = c.lotusY + M.cos(a) * len * 1.06f + age * 30;
            float width = (front ? 24 : 36) * grow;
            curve(g, v, bx, by, mx, my, tx, ty, width, M.alpha(front ? 0xF2120A20 : 0xE6241440, fade), 0);
            curve(g, v, bx, by, mx, my, tx, ty, width * 0.34f, M.alpha(0xE09C50F4, fade), width * 0.62f * Math.signum(spread + 1));
            curve(g, v, bx, by, mx, my, tx, ty, width * 0.10f, M.alpha(0xFFFAF0FF, fade), width * 0.80f * Math.signum(spread + 1));
        }
        if (!front) {
            float x = v.sx(c.lotusX, 0), y = v.sy(c.lotusY, 0);
            float r = 40 + 300 * smooth(0, 0.4f, age);
            for (int layer = 0; layer < 2; layer++) {
                brush.begin();
                for (int p = 0; p < 40; p++) {
                    float a = p / 39f * M.TAU * 1.05f + layer;
                    brush.add(x + M.cos(a) * r, y + M.sin(a) * r * 0.2f, (layer == 0 ? 16 : 5) * fade,
                            M.alpha(layer == 0 ? 0xD0160C28 : 0xE0A058F0, fade));
                }
                brush.draw(g, as.brush, false);
            }
            g.glow(x, y - 30, 170 * grow, M.alpha(0x907A28E0, fade), true);
        }
    }

    /** 二次曲线上的一瓣，offset 为沿法线外移 */
    private void curve(Gfx g, View v, float x0, float y0, float x1, float y1, float x2, float y2, float width,
                       int color, float offset) {
        brush.begin();
        for (int p = 0; p < 20; p++) {
            float t = p / 19f, n = 1 - t;
            float x = n * n * x0 + 2 * n * t * x1 + t * t * x2, y = n * n * y0 + 2 * n * t * y1 + t * t * y2;
            float dx = n * (x1 - x0) + t * (x2 - x1), dy = n * (y1 - y0) + t * (y2 - y1);
            float d = M.hypot(dx, dy) + 1e-3f;
            float belly = M.sin(M.PI * (0.1f + 0.9f * t));
            x += dy / d * offset * belly;
            y -= dx / d * offset * belly;
            brush.add(v.sx(x, 0), v.sy(y, 0), width * belly + 0.5f, color);
        }
        brush.draw(g, as.brush, false);
    }

    // ---------------------------------------------------------------- 纸偶与纸屑

    /** 纸傀：白纸折的人形，枯笔勾边，脸被一道长符盖住 */
    void dummies(Gfx g, View v, Combat c, float screenW) {
        for (Combat.Dummy d : c.dummies) {
            if (!d.alive) continue;
            float x = v.sx(d.x, 0), feet = v.sy(d.y, 0);
            if (x < -80 || x > screenW + 80) continue;
            boolean flash = d.hurt > 0.09f;
            int paper = flash ? 0xFFFFFFFF : 0xF2E6E0D4, shade = flash ? 0xFFD8C0F8 : 0x8A8C8298;
            int ink = flash ? 0xFF8A4AE0 : 0xF01C1426;
            g.save();
            g.translate(x, v.sy(d.base, 0));
            g.affine(1, 0, 0, 0.16f, 0, 0);
            g.glow(0, 0, 44, 0x70100A18, false);
            g.restore();
            if (d.hover > 0) g.line(x, feet - 110, x + 8 * M.sin(d.age * 2), feet - 240, 1.2f, 0x99B03028);
            g.save();
            g.translate(x, feet - 54);
            float ct = M.cos(d.tilt), st = M.sin(d.tilt);
            g.affine(ct, st, -st, ct, 0, 0);
            float sway = 3 * M.sin(d.age * 3 + d.phase);
            // 两袖：平伸的纸条，末端垂下
            for (int side = -1; side <= 1; side += 2) {
                quad(side * 7, -20, side * 46, -10 - sway, side * 40, 8 - sway, side * 9, -6);
                g.poly(poly, 4, paper);
                stroke3(g, side * 6, -21, side * 27, -17, side * 49, -9 - sway, 3.4f, ink);
                stroke3(g, side * 45, -9 - sway, side * 42, 2 - sway, side * 37, 12 - sway, 2.2f, ink);
            }
            // 纸袍：上窄下宽，下摆剪成参差的穗
            int n = 0;
            float[] hem = {-10, -24, 10, -24, 17, 10, 24, 52, 15, 45, 9, 56, 2, 46, -6, 55, -13, 44, -23, 51, -16, 10};
            for (int i = 0; i < hem.length; i += 2) {
                poly[n * 2] = hem[i] + (hem[i + 1] > 30 ? sway : 0);
                poly[n * 2 + 1] = hem[i + 1];
                n++;
            }
            g.poly(poly, n, paper);
            quad(2, -22, 10, -23, 23 + sway, 50, 6 + sway, 44);
            g.poly(poly, 4, shade);
            stroke3(g, -9, -25, -15, 8, -24 + sway, 53, 3.6f, ink);
            stroke3(g, 9, -25, 16, 10, 25 + sway, 54, 3.0f, ink);
            stroke3(g, -8, -23, 2, 0, 5 + sway, 40, 1.3f, 0x90302838);
            stroke3(g, -19, 6, 0, 13, 22, 2, 4.6f, flash ? ink : 0xF0A82A22);
            // 头：一团白纸，外面一圈枯笔
            g.circle(0, -37, 15, paper);
            brush.begin();
            for (int p = 0; p < 26; p++) {
                float s = p / 25f, a = -2.0f + s * 6.0f;
                brush.add(M.cos(a) * 15.5f, -37 + M.sin(a) * 15.5f, 3.4f * (1 - s * 0.6f), ink);
            }
            brush.draw(g, as.brush, false);
            // 盖脸的长符
            float flap = sway * 1.6f;
            quad(-7.5f, -55, 7.5f, -56, 7 + flap, -14, -6 + flap, -13);
            g.poly(poly, 4, flash ? 0xFFFFF4C0 : 0xF5D8B458);
            g.line(-7.5f, -55, -6 + flap, -13, 1.2f, 0xA0402818);
            g.line(7.5f, -56, 7 + flap, -14, 1.2f, 0xA0402818);
            g.text("敕", flap * 0.45f, -31, 13, 0xF0A02418, Gfx.CENTER);
            stroke3(g, -1, -27, 3 + flap * 0.6f, -23, -1 + flap, -17, 1.6f, 0xF0A02418);
            g.restore();
            if (d.hp < 3) {
                for (int i = 0; i < 3; i++) g.circle(x - 14 + i * 14, feet - 126, 3.6f, i < d.hp ? 0xE0B8352C : 0x50201828);
            }
        }
    }

    /** 一小笔：起笔重、收笔飞白 */
    private void stroke3(Gfx g, float x0, float y0, float x1, float y1, float x2, float y2, float width, int color) {
        brush.begin();
        for (int p = 0; p < 10; p++) {
            float t = p / 9f, n = 1 - t;
            brush.add(n * n * x0 + 2 * n * t * x1 + t * t * x2, n * n * y0 + 2 * n * t * y1 + t * t * y2,
                    width * (1 - 0.6f * t * t), color);
        }
        brush.draw(g, as.brush, false);
    }

    private void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        poly[0] = x0;
        poly[1] = y0;
        poly[2] = x1;
        poly[3] = y1;
        poly[4] = x2;
        poly[5] = y2;
        poly[6] = x3;
        poly[7] = y3;
    }

    void shreds(Gfx g, View v, Combat c) {
        for (int i = 0; i < Combat.SHREDS; i++) {
            if (c.slife[i] <= 0) continue;
            float x = v.sx(c.sx[i], 0), y = v.sy(c.sy[i], 0), r = c.ssize[i], a = c.srot[i];
            float flat = 0.35f + 0.65f * Math.abs(M.sin(a * 1.7f)); // 纸片翻面
            for (int k = 0; k < 3; k++) {
                float t = a + k * M.TAU / 3;
                poly[k * 2] = x + M.cos(t) * r;
                poly[k * 2 + 1] = y + M.sin(t) * r * flat;
            }
            g.poly(poly, 3, M.alpha(c.scol[i], c.slife[i] * 3));
        }
    }

    // ---------------------------------------------------------------- 蚀日

    /** 天地入墨的程度 */
    static float eclipse(Combat c) {
        float t = c.ultAge;
        if (t < 0) return 0;
        return smooth(0, 0.45f, t) * smooth(Hero.ULT_TIME + 0.2f, Hero.ULT_TIME - 0.6f, t);
    }

    /** 盖在远景和石台上、角色之下 */
    void ultBack(Gfx g, Combat c, float w, float h) {
        float e = eclipse(c);
        if (e > 0.01f) g.rect(0, 0, w, h, M.alpha(0x8A0E0818, e));
    }

    /** 整屏的百鬼、巨笔和题字 */
    void ultFront(Gfx g, View v, Combat c, float w, float h, float left) {
        float t = c.ultAge;
        if (t < 0) return;
        for (int i = 0; i < 12; i++) {
            float p = (t - 0.5f - i * 0.085f) / 0.9f;
            if (p <= 0 || p >= 1) continue;
            float x = -220 + p * (w + 520), y = 90 + M.hash(i * 5 + 2) * h * 0.66f + M.sin(p * 7 + i) * 34;
            float k = 0.45f + 0.75f * M.hash(i * 3 + 1);
            float alpha = M.sin(M.PI * p) * 0.85f;
            trails(g, x, y, k * 0.8f, t + i, alpha);
            face(g, x, y, k, 1 + 0.1f * M.sin(t * 24 + i), M.sin(p * 5 + i) * 0.12f, M.alpha(0xFFFFFFFF, alpha), false);
        }
        float cut = t - Combat.CLEAVE_AT + 0.06f;
        if (cut > 0 && cut < 0.95f) {
            float grow = smooth(0, 0.13f, cut), fade = 1 - smooth(0.42f, 0.95f, cut);
            stroke(g, w, h, grow, 150 * fade, M.alpha(0xF4F4EEF8, fade), 0);
            stroke(g, w, h, grow, 108 * fade, M.alpha(0xF08A38E8, fade), 0);
            stroke(g, w, h, grow, 82 * fade, M.alpha(0xFF0C0614, fade), 0);
            stroke(g, w, h, grow, 5 * fade, M.alpha(0xFFFFFFFF, fade), 26);
            for (int i = 0; i < 46; i++) { // 甩出的墨点
                float s = M.hash(i * 7) * grow, n = 1 - s;
                float x = bezier(-80, w * 0.40f, w * 0.60f, w + 100, s), y = bezier(h * 0.05f, h * 0.22f, h * 0.80f, h * 0.90f, s);
                float side = (M.hash(i * 3) - 0.5f) * 2;
                float d = side * (90 + 190 * cut);
                g.circle(x + d * 0.55f, y - d * 0.82f, (2 + 9 * M.hash(i)) * fade * (0.5f + 0.5f * n), M.alpha(0xF0100818, fade));
            }
        }
        float title = smooth(0.12f, 0.35f, t) * smooth(1.75f, 1.45f, t);
        if (title > 0.01f) {
            float x = left + 150 - (1 - title) * 40;
            for (int i = 0; i < 2; i++) {
                String glyph = i == 0 ? "蚀" : "日";
                g.text(glyph, x + 5, 243 + i * 118, 108, M.alpha(0xD08A38E8, title), Gfx.CENTER);
                g.text(glyph, x, 238 + i * 118, 108, M.alpha(0xFFF6F0FA, title), Gfx.CENTER);
            }
            g.rect(x - 17, 392, x + 17, 426, M.alpha(0xF0B8352C, title));
            g.text("朽", x, 419, 26, M.alpha(0xFFF6E8DC, title), Gfx.CENTER);
        }
    }

    private static float bezier(float a, float b, float c, float d, float t) {
        float n = 1 - t;
        return n * n * n * a + 3 * n * n * t * b + 3 * n * t * t * c + t * t * t * d;
    }

    private void stroke(Gfx g, float w, float h, float grow, float half, int color, float lift) {
        brush.begin();
        for (int p = 0; p < 40; p++) {
            float s = p / 39f * grow;
            float belly = (float) Math.pow(Math.max(0, M.sin(M.PI * (0.06f + 0.9f * s))), 0.55);
            brush.add(bezier(-80, w * 0.40f, w * 0.60f, w + 100, s),
                    bezier(h * 0.05f, h * 0.22f, h * 0.80f, h * 0.90f, s) - lift, half * belly + 0.5f, color);
        }
        brush.draw(g, as.brush, false);
    }

    // ---------------------------------------------------------------- 技能键

    /**
     * @param left 冷却剩余比例 0..1
     * @param seconds 冷却剩余秒数
     */
    void button(Gfx g, float x, float y, float r, String glyph, float left, float seconds, float time, boolean down) {
        float k = down ? 0.9f : 1;
        r *= k;
        boolean ready = left <= 0;
        g.circle(x, y, r, ready ? 0xB0171024 : 0x80322C40);
        if (ready) g.glow(x, y, r * 1.5f, M.alpha(0x508038E0, 0.7f + 0.3f * M.sin(time * 4)), true);
        brush.begin();
        for (int p = 0; p < 36; p++) {
            float s = p / 35f, a = -2.2f + s * 6.1f;
            brush.add(x + M.cos(a) * r, y + M.sin(a) * r, r * 0.11f * (1 - s * 0.55f), ready ? 0xF0F4EEF8 : 0x90C8C0D4);
        }
        brush.draw(g, as.brush, false);
        g.text(glyph, x, y + r * 0.36f, r * 1.02f, ready ? 0xFFF6F0FA : 0x90F6F0FA, Gfx.CENTER);
        if (!ready) {
            int n = 2 + (int) (left * 30);
            poly[0] = x;
            poly[1] = y;
            for (int p = 0; p < n; p++) {
                float a = -M.PI / 2 - left * M.TAU * p / (n - 1f);
                poly[2 + p * 2] = x + M.cos(a) * (r - 3);
                poly[3 + p * 2] = y + M.sin(a) * (r - 3);
            }
            g.poly(poly, n + 1, 0x9A0A0612);
            if (seconds > 0) g.text(String.valueOf((int) Math.ceil(seconds)), x, y + 9, 26, 0xFFFFFFFF, Gfx.CENTER);
        }
    }

    /** 大招键外圈的蓄力弧 */
    void charge(Gfx g, float x, float y, float r, float energy) {
        int n = (int) (energy * 40);
        for (int i = 0; i < n; i++) {
            float a = -M.PI / 2 + i / 40f * M.TAU, b = -M.PI / 2 + (i + 1) / 40f * M.TAU;
            g.line(x + M.cos(a) * (r + 8), y + M.sin(a) * (r + 8), x + M.cos(b) * (r + 8), y + M.sin(b) * (r + 8), 4.5f,
                    energy >= 1 ? 0xFFC08CFF : 0xD08A50E0);
        }
    }
}
