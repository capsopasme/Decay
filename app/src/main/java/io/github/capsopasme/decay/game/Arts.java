package io.github.capsopasme.decay.game;

/** 招式和纸偶的画法：刀光、飞笠、鬼面、墨莲、蚀日、技能键 */
final class Arts {
    private final Assets as;
    private final Brush brush = new Brush();
    private final float[] quadXy = new float[8], quadUv = new float[8];
    private final int[] quadC = new int[8];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};
    private final float[] poly = new float[72];
    private final Batch batch = new Batch();

    Arts(Assets as) {
        this.as = as;
    }

    private static float smooth(float a, float b, float x) {
        return M.smooth(a, b, x);
    }

    // ---------------------------------------------------------------- 刀光

    private static final float[] RX = {172, 150, 214}, RY = {54, 160, 74}, TILT = {0.13f, 0, -0.09f},
            FROM = {165, -64, 74}, TO = {395, 116, 440}, CX = {20, 12, 4}, CY = {84, 82, 82};
    /** 由外到内：洇开的淡墨、实墨、枯笔、紫晕、白刃 */
    private static final float[] LAYER_R = {0.93f, 0.99f, 1.05f, 1.075f, 1.09f}, LAYER_W = {40, 21, 13, 13, 2.6f};
    private static final int[] LAYER_C = {0x6E2C2048, 0xF2110A1E, 0xC0301C54, 0x9C8A3CF0, 0xFFFFF8FF};

    void slashes(Gfx g, View v, Combat c, float hx, float hy) {
        for (int i = 0; i < Combat.SLASHES; i++) {
            float age = c.slashAge[i];
            if (age >= 0.34f) continue;
            int k = c.slashKind[i];
            float sweep = smooth(-0.012f, k == 2 ? 0.15f : 0.07f, age), tail = smooth(0.06f, 0.34f, age);
            float alpha = 1 - smooth(0.16f, 0.34f, age);
            float head = M.lerp(FROM[k], TO[k], sweep) * M.DEG, end = M.lerp(FROM[k], TO[k], tail * 0.94f) * M.DEG;
            if (Math.abs(head - end) < 0.05f) continue;
            float ct = M.cos(TILT[k]), st = M.sin(TILT[k]);
            float cx = hx + CX[k], cy = hy + CY[k], open = 1 + 0.10f * age / 0.34f; // 刀气离手后继续外扩
            float size = k == 2 ? 1.2f : 1;
            for (int layer = 0; layer < 5; layer++) {
                brush.begin();
                int n = 44;
                for (int p = 0; p < n; p++) {
                    float s = p / (n - 1f), a = M.lerp(head, end, s);
                    float ex = M.cos(a) * RX[k] * LAYER_R[layer] * open, ey = M.sin(a) * RY[k] * LAYER_R[layer] * open;
                    // 月牙：刃口先锐后丰，尾巴细下去
                    float belly = M.smooth(0, 0.16f, s) * (float) Math.pow(1 - s, 0.75);
                    float w = LAYER_W[layer] * size * belly * (layer >= 3 ? 1 - 0.5f * tail : 1) + 0.15f;
                    brush.add(v.sx(cx + ex * ct - ey * st, 0), v.sy(cy + ex * st + ey * ct, 0), w,
                            M.alpha(LAYER_C[layer], alpha * (layer == 3 ? 0.8f : 1)));
                }
                brush.draw(g, layer == 1 ? as.brush : layer == 2 ? as.dry : as.soft, false);
            }
            float ex = M.cos(head) * RX[k] * open, ey = M.sin(head) * RY[k] * open;
            g.glow(v.sx(cx + ex * ct - ey * st, 0), v.sy(cy + ex * st + ey * ct, 0), 15 * size,
                    M.alpha(0x909040FF, alpha), true);
        }
    }

    // ---------------------------------------------------------------- 飞笠

    void hat(Gfx g, View v, Combat c, HeroBody body) {
        if (!c.hatOut) return;
        float spin = c.hatAge * 34;
        float x = v.sx(c.hatX, 0), y = v.sy(c.hatY, 0);
        // 飞过的路上留一道细长的墨
        brush.begin();
        brush.add(x, y, 15, 0xA0180C2A);
        for (int i = 0; i < 4; i++) {
            float k = 1 - (i + 1) / 4.4f;
            brush.add(v.sx(c.hatPast[i * 2], 0), v.sy(c.hatPast[i * 2 + 1], 0), 15 * k, M.alpha(0xA0180C2A, k));
        }
        brush.draw(g, as.soft, false);
        for (int i = 1; i >= 0; i--) { // 旋转的虚影
            body.flyingHat(g, x, y, spin - (i + 1) * 0.55f, 1.42f, M.alpha(0xFF6A48B0, 0.30f - i * 0.12f));
        }
        for (int layer = 0; layer < 3; layer++) { // 割开空气的圆刃
            float r = layer == 0 ? 60 : layer == 1 ? 70 : 73;
            brush.begin();
            for (int p = 0; p < 44; p++) {
                float s = p / 43f, a = spin * 0.8f - s * 5.0f + layer * 0.25f;
                brush.add(x + M.cos(a) * r, y + M.sin(a) * r * 0.40f,
                        (layer == 0 ? 11 : layer == 1 ? 6 : 1.7f) * M.smooth(0, 0.08f, s) * (1 - s) + 0.15f,
                        layer == 0 ? 0xC0140A24 : layer == 1 ? 0xB0843CE8 : 0xFFF8F0FF);
            }
            brush.draw(g, layer == 0 ? as.dry : as.soft, false);
        }
        body.flyingHat(g, x, y, spin, 1.46f, 0xFFFFFFFF);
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
        for (int j = 0; j < 9; j++) {
            float lane = j - 4;
            boolean ink = j % 3 != 1;
            brush.begin();
            for (int p = 0; p < 26; p++) {
                float s = p / 25f;
                float wave = M.sin(s * 5.5f - time * 15 + j * 1.3f) * 26 * s * k + M.sin(s * 11 - time * 24 + j * 2.7f) * 7 * s * k;
                brush.add(x - (16 + s * (230 + 46 * M.hash(j * 7))) * k, y + (lane * 12 + lane * 13 * s) * k + wave,
                        (ink ? 15 : 5) * k * M.smooth(-0.05f, 0.15f, s) * (1 - s) + 0.2f,
                        M.alpha(ink ? 0xD4170C28 : 0xD09050E8, alpha * (1 - 0.5f * s)));
            }
            brush.draw(g, as.soft, false);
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

    private final float[] waveU = new float[5];

    /** 墨莲绽开：人在花心，三重墨瓣向四面八方推出去，最外一重就是冲击波 */
    void lotus(Gfx g, View v, Combat c, float w, float h) {
        if (c.lotusAge >= Combat.LOTUS_TIME) return;
        float x = v.sx(c.lotusX, 0), y = v.sy(c.lotusY, 0), r = c.lotusFront();
        waveU[0] = x;
        waveU[1] = y;
        waveU[2] = r;
        waveU[3] = c.lotusAge / Combat.LOTUS_TIME;
        waveU[4] = v.time % 64;
        float box = r * 1.05f + 20; // 只铺画面里看得到的那块
        g.effect(Shaders.WAVE, Math.max(x - box, -w * 0.4f), Math.max(y - box, -h * 0.5f), Math.min(x + box, w * 1.4f),
                Math.min(y + box, h * 1.5f), waveU, as.noise, null);
        float k = 1 - smooth(0, 0.30f, c.lotusAge);
        g.glow(x, y, 150 * (0.5f + 0.5f * (1 - k)), M.alpha(0xD8B080FF, k), true);
    }

    // ---------------------------------------------------------------- 纸偶与纸屑

    /** 纸傀：白纸折的人形，枯笔勾边，脸被一道长符盖住 */
    void dummies(Gfx g, View v, Combat c, float screenW) {
        for (Combat.Dummy d : c.dummies) {
            if (!d.alive) continue;
            float x = v.sx(d.x, 0), feet = v.sy(d.y, 0);
            if (x < -330 || x > screenW + 430) continue;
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
            brush.draw(g, as.dry, false);
            // 盖脸的长符
            float flap = sway * 1.6f;
            quad(-7.5f, -55, 7.5f, -56, 7 + flap, -14, -6 + flap, -13);
            g.poly(poly, 4, flash ? 0xFFFFF4C0 : 0xF5D8B458);
            g.line(-7.5f, -55, -6 + flap, -13, 1.2f, 0xA0402818);
            g.line(7.5f, -56, 7 + flap, -14, 1.2f, 0xA0402818);
            g.text("敕", flap * 0.45f, -31, 13, 0xF0A02418, Gfx.CENTER);
            stroke3(g, -1, -27, 3 + flap * 0.6f, -23, -1 + flap, -17, 1.6f, 0xF0A02418);
            g.restore();
            if (d.hp < Combat.HP) { // 血条：一笔墨，掉的那截先泛红再消
                float len = 58, left = x - len / 2, top = feet - 124;
                batch.begin(g, as.soft, false);
                batch.line(left - 3, top, left + len + 3, top, 4.2f, 4.2f, 0xB0140E1C, 0xB0140E1C);
                batch.line(left, top, left + len * d.shown / Combat.HP + 1, top, 2.6f, 2.6f, 0xF0C8483A, 0xF0C8483A);
                batch.line(left, top, left + len * Math.max(0, d.hp) / Combat.HP + 1, top, 2.6f, 2.6f, 0xFFB98CFF, 0xFFE8D8FF);
                batch.end();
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
        brush.draw(g, as.dry, false);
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

    /** 角色之下：百鬼从人身后涌过 */
    void ultBack(Gfx g, Combat c, float w, float h) {
        if (c.ultAge < 0) return;
        for (int i = 0; i < 8; i++) spirit(g, c.ultAge, i, w, h);
    }

    private void spirit(Gfx g, float t, int i, float w, float h) {
        float p = (t - 0.45f - i * 0.11f) / 0.95f;
        if (p <= 0 || p >= 1) return;
        boolean near = i >= 8;
        float x = -260 + p * (w + 620), y = 80 + M.hash(i * 5 + 2) * h * 0.56f + M.sin(p * 7 + i) * 34;
        float k = near ? 1.7f : 0.40f + 0.65f * M.hash(i * 3 + 1);
        float alpha = M.sin(M.PI * p) * (near ? 0.5f : 0.8f);
        trails(g, x, y, k * 0.8f, t + i, alpha);
        face(g, x, y, k, 1 + 0.1f * M.sin(t * 24 + i), M.sin(p * 5 + i) * 0.12f, M.alpha(0xFFFFFFFF, alpha), false);
    }

    /** 画面最前：两只贴着镜头掠过的，和横贯天地的一笔 */
    void ultFront(Gfx g, View v, Combat c, float w, float h) {
        float t = c.ultAge;
        if (t < 0) return;
        spirit(g, t, 10, w, h);
        float cut = t - Combat.CLEAVE_AT + 0.05f;
        if (cut <= 0 || cut >= 0.9f) return;
        cleaveU[0] = w;
        cleaveU[1] = h;
        cleaveU[2] = 1.12f * smooth(0, 0.11f, cut);
        cleaveU[3] = smooth(0.30f, 0.9f, cut);
        g.effect(Shaders.CLEAVE, -90, -90, w + 90, h + 90, cleaveU, as.noise, null);
        batch.begin(g, as.soft, false); // 顺着笔势甩出去的墨点
        for (int i = 0; i < 40; i++) {
            float s = M.hash(i * 7), side = (M.hash(i * 3) - 0.5f) * 2, fly = cut * (0.6f + M.hash(i * 5));
            if (s > cleaveU[2]) continue;
            float x = -0.04f * w + s * 1.08f * w + side * 60 + fly * 260, y = h * (0.10f + 0.76f * s) + h * 0.24f * (s - s * s) + side * (110 + 300 * fly);
            float r = (1.5f + 6 * M.hash(i)) * (1 - cut / 0.9f);
            int color = i % 4 == 0 ? 0xF09A5CF0 : 0xF00E0716;
            batch.line(x, y, x - 26 - 40 * M.hash(i * 9), y - 14 - side * 18, r, r * 0.2f, color, color);
        }
        batch.end();
    }

    private final float[] cleaveU = new float[4];

    /** 题字和电影黑边，不跟着镜头晃 */
    void title(Gfx g, Combat c, float w, float h, float left) {
        float t = c.ultAge;
        if (t < 0) return;
        float bar = 58 * smooth(0, 0.35f, t) * smooth(Hero.ULT_TIME + 0.2f, Hero.ULT_TIME - 0.4f, t);
        g.rect(0, 0, w, bar, 0xFF08050C);
        g.rect(0, h - bar, w, h, 0xFF08050C);
        float title = smooth(0.12f, 0.35f, t) * smooth(1.75f, 1.45f, t);
        if (title > 0.01f) {
            float x = left + 150 - (1 - title) * 40;
            for (int i = 0; i < 2; i++) {
                String glyph = i == 0 ? "蚀" : "日";
                g.text(glyph, x + 5, 263 + i * 118, 108, M.alpha(0xD08A38E8, title), Gfx.CENTER);
                g.text(glyph, x, 258 + i * 118, 108, M.alpha(0xFFF6F0FA, title), Gfx.CENTER);
            }
            g.rect(x - 17, 412, x + 17, 446, M.alpha(0xF0B8352C, title));
            g.text("朽", x, 439, 26, M.alpha(0xFFF6E8DC, title), Gfx.CENTER);
        }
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
        brush.draw(g, as.dry, false);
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
