package io.github.capsopasme.decay.game;

/** 招式的画法：影刃、飞笠、鬼面、墨莲、碎屑、技能键上的图案 */
final class Arts {
    private final Assets as;
    private final Brush brush = new Brush();
    private final float[] quadXy = new float[8], quadUv = new float[8];
    private final int[] quadC = new int[8];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};
    private final float[] poly = new float[80];
    private final Batch batch = new Batch();

    Arts(Assets as) {
        this.as = as;
    }

    private static float smooth(float a, float b, float x) {
        return M.smooth(a, b, x);
    }

    // ---------------------------------------------------------------- 影刃

    /** 苦无与千本：两面受光的刃身，随自转明暗交替；飞行时身后拖一道绷直的气线 */
    void blades(Gfx g, View v, Combat c) {
        batch.begin(g, as.soft, false);
        for (Combat.Blade b : c.blades) { // 气线先画，压在刃的下面
            if (b.phase != Combat.Blade.FLY) continue;
            float x = v.sx(b.x, 0), y = v.sy(b.y, 0), len = Math.min(Math.abs(b.x - b.fromX), b.needle ? 230 : 420) * Math.signum(b.vx);
            float w = b.needle ? 2.2f : 6.5f;
            batch.line(x, y, x - len, y, w * 1.9f, 0.4f, 0x8C2A1850, 0x002A1850);
            batch.line(x, y, x - len * 0.82f, y, w * 0.8f, 0.3f, 0xE08A4CF4, 0x008A4CF4);
            batch.line(x, y, x - len * 0.55f, y, w * 0.28f, 0.2f, 0xFFFBF6FF, 0x00FBF6FF);
        }
        batch.end();
        for (Combat.Blade b : c.blades) {
            if (b.phase == Combat.Blade.NONE || b.phase == Combat.Blade.HOVER && b.needle || b.age < 0) continue;
            float x = v.sx(b.x, 0), y = v.sy(b.y, 0), form = 1;
            if (b.phase == Combat.Blade.HOVER) { // 从一点光里凝出来
                form = M.smooth(0, 0.10f, b.age);
                g.glow(x, y, 26 * (1.6f - form), M.alpha(0xB09A5CFF, 0.35f + 0.65f * (1 - form)), true);
            } else if (b.phase == Combat.Blade.STUCK) {
                float hot = 1 - M.clamp(b.fuse / 0.25f, 0, 1);
                if (hot > 0) g.glow(x, y, 16 + 22 * hot, M.alpha(0xF0C8A0FF, hot), true);
            }
            float turn = b.vx < 0 ? M.PI + b.tilt : b.tilt;
            if (b.needle) needle(g, x, y, turn);
            else kunai(g, x, y, turn, b.spin, form);
        }
    }

    private void needle(Gfx g, float x, float y, float tilt) {
        float ct = M.cos(tilt), st = M.sin(tilt);
        batch.begin(g, as.soft, false);
        batch.line(x + 17 * ct, y + 17 * st, x - 17 * ct, y - 17 * st, 0.5f, 2.3f, 0xFF1C1230, 0xFF120B20);
        batch.line(x + 17 * ct, y + 17 * st - 0.6f, x - 12 * ct, y - 12 * st - 0.6f, 0.4f, 0.9f, 0xFFF4ECFF, 0xC0A880F0);
        batch.end();
    }

    private void kunai(Gfx g, float x, float y, float tilt, float roll, float size) {
        size *= 1.2f;
        float ct = M.cos(tilt) * size, st = M.sin(tilt) * size;
        // 刃尖、最宽处、刃根沿自身轴线排开；脊线随自转上下摆，两面的明暗就跟着换
        float ridge = 0.62f * M.sin(roll), wide = 7.4f * (0.72f + 0.28f * Math.abs(M.cos(roll)));
        float up = 0.5f + 0.5f * M.cos(roll);
        int hi = M.mix(0xFF6A4CB4, 0xFFEDE4FF, up), lo = M.mix(0xFF8468C8, 0xFF1A1030, up);
        facet(g, x, y, ct, st, 30, 0, 2, -wide, -14, -2.2f, -14, 0, 2, wide * ridge * 0.5f, hi);
        facet(g, x, y, ct, st, 30, 0, 2, wide, -14, 2.2f, -14, 0, 2, wide * ridge * 0.5f, lo);
        batch.begin(g, as.soft, false);
        batch.line(x - 13 * ct, y - 13 * st, x - 29 * ct, y - 29 * st, 3.2f * size, 3.0f * size, 0xFF1A1128, 0xFF2A1D42);
        batch.line(x - 14 * ct, y - 14 * st - 1, x - 28 * ct, y - 28 * st - 1, 0.9f, 0.9f, 0xB08C70CC, 0x808C70CC);
        batch.end();
        brush.begin();
        for (int i = 0; i <= 12; i++) {
            float a = i / 12f * M.TAU, rx = 5 * M.cos(a) - 34, ry = 5 * M.sin(a) * (0.45f + 0.55f * Math.abs(M.cos(roll)));
            brush.add(x + rx * ct - ry * st, y + rx * st + ry * ct, 1.5f * size, 0xFF2C2046);
        }
        brush.draw(g, as.soft, false);
    }

    /** 自身坐标里的一个四边形面 */
    private void facet(Gfx g, float x, float y, float ct, float st, float x0, float y0, float x1, float y1, float x2,
                       float y2, float x3, float y3, float x4, float y4, int color) {
        float[] p = {x0, y0, x1, y1, x2, y2, x3, y3, x4, y4};
        for (int i = 0; i < 5; i++) {
            poly[i * 2] = x + p[i * 2] * ct - p[i * 2 + 1] * st;
            poly[i * 2 + 1] = y + p[i * 2] * st + p[i * 2 + 1] * ct;
        }
        g.poly(poly, 5, color);
    }

    // ---------------------------------------------------------------- 飞笠

    void hat(Gfx g, View v, Combat c, HeroBody body, float time) {
        if (!c.hatOut()) return;
        float x = v.sx(c.hatX, 0), y = v.sy(c.hatY, 0), open = c.hatOpen;
        if (c.hatPhase != Combat.DWELL) { // 飞过的路上留一道细长的墨
            for (int layer = 0; layer < 2; layer++) {
                brush.begin();
                brush.add(x, y, layer == 0 ? 17 : 5, layer == 0 ? 0xB0180C2A : 0xD09A5CF4);
                for (int i = 0; i < 8; i++) {
                    float k = 1 - (i + 1) / 8.5f;
                    brush.add(v.sx(c.hatPast[i * 2], 0), v.sy(c.hatPast[i * 2 + 1], 0), (layer == 0 ? 17 : 5) * k,
                            M.alpha(layer == 0 ? 0xB0180C2A : 0xD09A5CF4, k));
                }
                brush.draw(g, as.soft, false);
            }
        }
        if (open > 0.02f) {
            g.glow(x, y, 240 * open, M.alpha(0x8A12081F, open), false);
            pull(g, x, y, open, time);
        }
        for (int i = 0; i < 3; i++) ring(g, x, y, i, open, time, false);
        // 斗笠绕竖轴疾旋：几个相位叠在一起就是转糊了的锥影
        float spin = time * 30;
        for (int i = 2; i >= 0; i--) {
            float w = M.cos(spin - i * 0.5f);
            body.flyingHat(g, x, y, M.sign(w) * Math.max(0.25f, Math.abs(w)) * 1.5f, 1.5f,
                    i == 0 ? 0xFFFFFFFF : M.alpha(0xFF9A84C8, 0.42f - i * 0.12f));
        }
        for (int i = 0; i < 3; i++) ring(g, x, y, i, open, time, true);
        if (open > 0.02f) g.glow(x, y, 46 * open, M.alpha(0x90B080FF, open), true);
    }

    /** 三重轮刃像浑天仪一样各绕各的轴；分前后两半画，斗笠就套在正中 */
    private void ring(Gfx g, float x, float y, int i, float open, float time, boolean front) {
        float r = 62 + (24 + 44 * i) * open;
        // 环面的法向缓缓进动，投影后就是一只会呼吸的椭圆
        float lean = (i - 1) * 0.62f * open + 0.12f * M.sin(time * 1.7f + i * 2), flat = 0.30f + 0.12f * i * open + 0.06f * M.sin(time * 2.3f + i);
        float ct = M.cos(lean), st = M.sin(lean), dir = i % 2 == 0 ? 1 : -1, turn = time * (15 - 3 * i) * dir;
        float dim = front ? 1 : 0.55f;
        for (int layer = 0; layer < 3; layer++) { // 转成一片的盘面、盘缘的浓墨、缘上一线冷光
            brush.begin();
            float k = layer == 0 ? 0.80f : 1, w = layer == 0 ? r * 0.17f : layer == 1 ? 1.6f + 2.6f * open : 0.9f;
            int col = layer == 0 ? 0x5C4A2A90 : layer == 1 ? 0xD8140A24 : 0x90C8A4FF;
            for (int p = 0; p <= 30; p++) {
                float a = p / 30f * M.PI + (front ? 0 : M.PI);
                brush.add(x + M.cos(a) * r * k * ct - M.sin(a) * r * k * flat * st,
                        y + M.cos(a) * r * k * st + M.sin(a) * r * k * flat * ct, w, M.alpha(col, dim * (0.4f + 0.6f * open)));
            }
            brush.draw(g, as.soft, false);
        }
        batch.begin(g, as.soft, false);
        int n = 4 + i;
        for (int k = 0; k < n; k++) { // 环上的刃：顺着转向拖出长长的弧光
            float a = turn + k * M.TAU / n;
            for (int q = 0; q < 8; q++) {
                float a0 = a - dir * q * 0.10f, a1 = a - dir * (q + 1) * 0.10f;
                if (M.sin(a0) > 0 != front) continue;
                float r0 = r * (1.06f - 0.012f * q), r1 = r * (1.06f - 0.012f * (q + 1)), fade = 1 - q / 8f;
                float x0 = x + M.cos(a0) * r0 * ct - M.sin(a0) * r0 * flat * st, y0 = y + M.cos(a0) * r0 * st + M.sin(a0) * r0 * flat * ct;
                float x1 = x + M.cos(a1) * r1 * ct - M.sin(a1) * r1 * flat * st, y1 = y + M.cos(a1) * r1 * st + M.sin(a1) * r1 * flat * ct;
                float w = (0.6f + 5.4f * fade) * (0.6f + 0.6f * open);
                batch.line(x0, y0, x1, y1, w, w * 0.9f, M.alpha(q < 2 ? 0xFFFBF5FF : 0xE8A468FF, dim * fade), M.alpha(q < 1 ? 0xFFFBF5FF : 0xE8904CF4, dim * fade));
            }
        }
        batch.end();
    }

    /** 向心吸进去的气 */
    private void pull(Gfx g, float x, float y, float open, float time) {
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 26; i++) {
            float life = (M.hash(i * 7) + time * 1.6f) % 1, r = 330 * (1 - life) + 30, a = M.hash(i * 3) * M.TAU + life * 2.6f;
            float r1 = r + 34, a1 = a - 0.16f;
            int c = M.alpha(i % 3 == 0 ? 0xC09A5CF4 : 0xB01A1030, open * M.sin(M.PI * life));
            batch.line(x + M.cos(a) * r, y + M.sin(a) * r * 0.5f, x + M.cos(a1) * r1, y + M.sin(a1) * r1 * 0.5f, 2.6f, 0.5f, c, c & 0xFFFFFF);
        }
        batch.end();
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

    // ---------------------------------------------------------------- 碎屑

    void shreds(Gfx g, View v, Combat c) {
        for (int i = 0; i < Combat.SHREDS; i++) {
            if (c.slife[i] <= 0) continue;
            float x = v.sx(c.sx[i], 0), y = v.sy(c.sy[i], 0), r = c.ssize[i], a = c.srot[i];
            if (r < 0) { // 圆的：孢子、鳞屑
                g.circle(x, y, -r * 0.55f * (0.4f + 0.6f * Math.min(1, c.slife[i] * 2)), M.alpha(c.scol[i], c.slife[i] * 3));
                continue;
            }
            float flat = 0.35f + 0.65f * Math.abs(M.sin(a * 1.7f)); // 薄片翻面
            for (int k = 0; k < 3; k++) {
                float t = a + k * M.TAU / 3;
                poly[k * 2] = x + M.cos(t) * r;
                poly[k * 2 + 1] = y + M.sin(t) * r * flat;
            }
            g.poly(poly, 3, M.alpha(c.scol[i], c.slife[i] * 3));
        }
    }

    /** 结印时从身后涌出来的鬼面，时间一停就冻在半路 */
    void spirits(Gfx g, float t, float w, float h) {
        if (t < 0) return;
        float then = Math.min(t, Eclipse.STOP + 0.05f) + Math.max(0, t - Eclipse.FLOW) * 1.6f; // 冻住的那段不算
        for (int i = 0; i < 9; i++) {
            float p = (then - 0.30f - i * 0.07f) / 1.55f;
            if (p <= 0 || p >= 1) continue;
            float x = -260 + p * (w + 620), y = 70 + M.hash(i * 5 + 2) * h * 0.56f + M.sin(p * 7 + i) * 34;
            float k = 0.36f + 0.55f * M.hash(i * 3 + 1), alpha = M.sin(M.PI * p) * 0.8f;
            trails(g, x, y, k * 0.8f, then + i, alpha);
            face(g, x, y, k, 1 + 0.1f * M.sin(then * 24 + i), M.sin(p * 5 + i) * 0.12f, M.alpha(0xFFFFFFFF, alpha), false);
        }
    }

    // ---------------------------------------------------------------- 技能键

    static final int KUNAI = 0, HAT = 1, GHOST = 2, LOTUS = 3, SUN = 4, SWAP = 5, AUTO = 6, SAND = 7, LEAP = 8, DASH = 9, MAP = 10, WARD = 11, LEAVE = 12;

    /**
     * @param left 冷却剩余比例 0..1
     * @param seconds 冷却剩余秒数
     */
    void button(Gfx g, float x, float y, float r, int icon, float left, float seconds, float time, boolean down) {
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
        icon(g, icon, x, y, r, ready ? 1 : 0.45f, time);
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

    private static final int PALE = 0xFFF6F0FC, LILAC = 0xFFB694F4, DEEP = 0xFF6A48B8, NIGHT = 0xFF140C22;

    /** 键上的图案。都画在半径约 0.62 r 的圆里 */
    void icon(Gfx g, int kind, float x, float y, float r, float a, float time) {
        int pale = M.alpha(PALE, a), lilac = M.alpha(LILAC, a), deep = M.alpha(DEEP, a);
        switch (kind) {
            case KUNAI: {
                float k = r / 46, ct = 0.7071f * k, st = -0.7071f * k; // 刃尖指向右上
                batch.begin(g, as.soft, false);
                for (int i = -1; i <= 1; i += 2) { // 两道风痕
                    float ox = -st * 13 * i, oy = ct * 13 * i;
                    batch.line(x + ox - 24 * ct, y + oy - 24 * st, x + ox + 6 * ct, y + oy + 6 * st, 0.5f, 1.6f, lilac & 0xFFFFFF, lilac);
                }
                batch.line(x - 7 * ct, y - 7 * st, x - 21 * ct, y - 21 * st, 2.6f * k, 2.4f * k, pale, lilac);
                batch.end();
                facet(g, x, y, ct, st, 33, 0, 4, -8.6f, -8, -2.4f, -8, 0, 4, 0, pale);
                facet(g, x, y, ct, st, 33, 0, 4, 8.6f, -8, 2.4f, -8, 0, 4, 0, lilac);
                loop(g, x - 26.5f * ct, y - 26.5f * st, 5.2f * k, 1.5f * k, pale);
                break;
            }
            case SWAP: // 斗笠外面绕一对首尾相逐的弧
                for (int i = 0; i < 2; i++) sweep(g, x, y, r * 0.66f, i * M.PI + time * 1.4f, 2.2f, r * 0.055f, i == 0 ? pale : lilac);
                hatIcon(g, x, y - r * 0.02f, r * 0.62f, pale, lilac, deep);
                break;
            case WARD: { // 一弯护在身前的气罩，罩里一点魂火
                for (int i = 0; i < 3; i++) {
                    float q = r * (0.72f - 0.20f * i);
                    brush.begin();
                    for (int k = 0; k <= 18; k++) {
                        float u = k / 18f, an = -1.30f + 2.60f * u;
                        brush.add(x - r * 0.18f + M.cos(an) * q, y + M.sin(an) * q * 1.12f, r * (0.085f - 0.018f * i) * M.sin(M.PI * (0.08f + 0.84f * u)) + 0.4f, i == 0 ? pale : i == 1 ? lilac : deep);
                    }
                    brush.draw(g, as.soft, false);
                }
                g.glow(x - r * 0.26f, y, r * 0.34f, M.alpha(0xF0C8A4FF, a), true);
                g.circle(x - r * 0.26f, y, r * 0.12f, pale);
                break;
            }
            case LEAVE: // 一道门，一支往外走的箭
                g.line(x - 11, y - 13, x - 11, y + 13, 3, pale);
                g.line(x - 11, y - 13, x + 1, y - 13, 3, pale);
                g.line(x - 11, y + 13, x + 1, y + 13, 3, pale);
                g.line(x - 4, y, x + 13, y, 3, lilac);
                g.line(x + 7, y - 6, x + 13, y, 3, lilac);
                g.line(x + 7, y + 6, x + 13, y, 3, lilac);
                break;
            case HAT:
                hatIcon(g, x, y - r * 0.08f, r * 0.92f, pale, lilac, deep);
                brush.begin(); // 笠下一圈旋着的刃光
                for (int i = 0; i <= 20; i++) {
                    float t = i / 20f, an = 0.15f + t * 2.85f;
                    brush.add(x + M.cos(an) * r * 0.60f, y + r * 0.20f + M.sin(an) * r * 0.20f, r * 0.05f * M.sin(M.PI * t) + 0.3f, lilac);
                }
                brush.draw(g, as.soft, false);
                break;
            case GHOST:
                ghostIcon(g, x, y, r, a);
                break;
            case LOTUS:
                for (int i = 0; i < 5; i++) { // 先画两边，正中那瓣压在最上面
                    int q = i == 4 ? 0 : i < 2 ? (i == 0 ? -2 : 2) : (i == 2 ? -1 : 1);
                    petal(g, x, y + r * 0.40f, q * 0.62f, r * (0.94f - 0.10f * Math.abs(q)), r * 0.20f, q == 0 ? pale : Math.abs(q) == 1 ? lilac : deep);
                }
                batch.begin(g, as.soft, false);
                batch.line(x - r * 0.46f, y + r * 0.50f, x + r * 0.46f, y + r * 0.50f, 0.4f, 0.4f, lilac, lilac);
                batch.line(x - r * 0.26f, y + r * 0.50f, x + r * 0.26f, y + r * 0.50f, r * 0.035f, r * 0.035f, pale, pale);
                batch.end();
                break;
            case SUN: {
                float d = r * 0.40f;
                batch.begin(g, as.soft, false);
                for (int i = 0; i < 16; i++) { // 冕：长短不一的火舌
                    float an = i * M.TAU / 16 + time * 0.12f, len = d * (1.34f + 0.26f * M.hash(i * 7) + 0.10f * M.sin(time * 3 + i * 2));
                    batch.line(x + M.cos(an) * d, y + M.sin(an) * d, x + M.cos(an + 0.10f) * len, y + M.sin(an + 0.10f) * len, r * 0.06f, 0.4f, lilac, deep & 0xFFFFFF);
                }
                batch.end();
                g.circle(x, y, d * 1.05f, pale);
                g.circle(x - d * 0.10f, y + d * 0.09f, d * 0.94f, M.alpha(NIGHT, Math.min(1, a + 0.3f)));
                g.glow(x + d * 0.72f, y - d * 0.66f, d * 0.62f, M.alpha(0xFFF6ECFF, a), true);
                break;
            }
            case LEAP: // 一片羽，两道往上的风
                for (int side = -1; side <= 1; side += 2) {
                    brush.begin();
                    for (int i = 0; i <= 10; i++) {
                        float t = i / 10f;
                        brush.add(x + side * r * (0.46f - 0.10f * t * t), y + r * (0.46f - 0.70f * t), r * 0.05f * (1 - t * 0.7f), M.mix(deep, lilac, t));
                    }
                    brush.draw(g, as.soft, false);
                }
                for (int side = -1; side <= 1; side += 2) { // 羽片两半，一明一暗
                    poly[0] = x + r * 0.06f;
                    poly[1] = y - r * 0.62f;
                    poly[2] = x + side * r * 0.23f;
                    poly[3] = y - r * 0.16f;
                    poly[4] = x + side * r * 0.19f;
                    poly[5] = y + r * 0.16f;
                    poly[6] = x + side * r * 0.03f;
                    poly[7] = y + r * 0.36f;
                    poly[8] = x;
                    poly[9] = y + r * 0.10f;
                    g.poly(poly, 5, side > 0 ? pale : lilac);
                }
                batch.begin(g, as.soft, false);
                batch.line(x + r * 0.05f, y - r * 0.50f, x - r * 0.05f, y + r * 0.62f, r * 0.018f, r * 0.045f, M.alpha(NIGHT, a), pale);
                batch.end();
                break;
            case DASH: // 一道侧身的残影：三笔快墨，笔锋朝前
                for (int i = 0; i < 3; i++) {
                    float ly = y + (i - 1) * r * 0.30f, from = x - r * (0.60f - 0.14f * Math.abs(i - 1)), to = x + r * (0.62f - 0.24f * Math.abs(i - 1));
                    brush.begin();
                    for (int q = 0; q <= 10; q++) {
                        float t = q / 10f;
                        brush.add(M.lerp(from, to, t), ly + r * 0.05f * M.sin(t * M.PI) * (1 - i), r * (i == 1 ? 0.13f : 0.075f) * (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 1.9)), 0.9) + 0.4f,
                                M.mix(i == 1 ? lilac : deep, i == 1 ? pale : lilac, t));
                    }
                    brush.draw(g, as.soft, false);
                }
                break;
            case MAP: { // 半展的卷轴，上面一条山线
                float w = r * 0.50f, h = r * 0.34f;
                quad(x - w, y - h, x + w, y - h, x + w, y + h, x - w, y + h);
                g.poly(poly, 4, M.alpha(PALE, a * 0.30f));
                batch.begin(g, as.soft, false);
                for (int side = -1; side <= 1; side += 2) batch.line(x + side * w, y - h * 1.5f, x + side * w, y + h * 1.5f, r * 0.075f, r * 0.075f, pale, pale);
                float[] line = {-0.42f, 0.18f, -0.20f, -0.14f, -0.02f, 0.10f, 0.16f, -0.20f, 0.42f, 0.16f};
                for (int i = 0; i < 4; i++) batch.line(x + line[i * 2] * r, y + line[i * 2 + 1] * r, x + line[i * 2 + 2] * r, y + line[i * 2 + 3] * r, r * 0.045f, r * 0.045f, pale, pale);
                batch.end();
                break;
            }
            case AUTO: // 自己会转的圈，中间一枚三角
                sweep(g, x, y, r * 0.62f, -1.2f, 5.0f, r * 0.075f, pale);
                poly[0] = x - r * 0.16f;
                poly[1] = y - r * 0.27f;
                poly[2] = x + r * 0.32f;
                poly[3] = y;
                poly[4] = x - r * 0.16f;
                poly[5] = y + r * 0.27f;
                g.poly(poly, 3, pale);
                break;
            case SAND: { // 沙漏
                float w = r * 0.36f, h = r * 0.50f;
                for (int i = -1; i <= 1; i += 2) {
                    quad(x - w, y + i * h, x + w, y + i * h, x + r * 0.05f, y, x - r * 0.05f, y);
                    g.poly(poly, 4, i < 0 ? M.alpha(PALE, a * 0.35f) : M.alpha(PALE, a * 0.9f));
                }
                batch.begin(g, as.soft, false);
                for (int i = -1; i <= 1; i += 2) batch.line(x - w * 1.25f, y + i * h, x + w * 1.25f, y + i * h, r * 0.07f, r * 0.07f, pale, pale);
                for (int i = -1; i <= 1; i += 2) {
                    batch.line(x - w, y + i * h, x, y, r * 0.05f, r * 0.05f, pale, pale);
                    batch.line(x + w, y + i * h, x, y, r * 0.05f, r * 0.05f, pale, pale);
                }
                batch.end();
                break;
            }
            default:
                break;
        }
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

    private void loop(Gfx g, float x, float y, float r, float w, int color) {
        brush.begin();
        for (int i = 0; i <= 16; i++) brush.add(x + r * M.cos(i / 16f * M.TAU), y + r * M.sin(i / 16f * M.TAU), w, color);
        brush.draw(g, as.soft, false);
    }

    /** 带箭头的弧：起笔细、收笔处一枚小三角 */
    private void sweep(Gfx g, float x, float y, float r, float from, float span, float w, int color) {
        brush.begin();
        for (int i = 0; i <= 24; i++) {
            float t = i / 24f, a = from + span * t;
            brush.add(x + M.cos(a) * r, y + M.sin(a) * r, w * (0.25f + 0.75f * t), color);
        }
        brush.draw(g, as.soft, false);
        float a = from + span, c = M.cos(a), s = M.sin(a), k = w * 3.1f;
        poly[0] = x + c * (r + k);
        poly[1] = y + s * (r + k);
        poly[2] = x + c * (r - k);
        poly[3] = y + s * (r - k);
        poly[4] = x + c * r - s * k * 1.9f;
        poly[5] = y + s * r + c * k * 1.9f;
        g.poly(poly, 3, color);
    }

    /** 尖顶阔檐的斗笠：亮面、暗面、檐下的一道影 */
    private void hatIcon(Gfx g, float x, float y, float r, int pale, int lilac, int deep) {
        float top = y - r * 0.46f, brim = y + r * 0.20f;
        quad(x - r * 0.76f, brim + r * 0.03f, x, brim + r * 0.19f, x + r * 0.76f, brim + r * 0.03f, x, brim - r * 0.12f);
        g.poly(poly, 4, deep);
        poly[0] = x + r * 0.03f;
        poly[1] = top;
        poly[2] = x + r * 0.30f;
        poly[3] = y - r * 0.10f;
        poly[4] = x + r * 0.76f;
        poly[5] = brim + r * 0.03f;
        poly[6] = x + r * 0.36f;
        poly[7] = brim + r * 0.08f;
        poly[8] = x - r * 0.06f;
        poly[9] = brim + r * 0.09f;
        g.poly(poly, 5, pale);
        poly[2] = x - r * 0.26f;
        poly[3] = y - r * 0.10f;
        poly[4] = x - r * 0.76f;
        poly[5] = brim + r * 0.03f;
        poly[6] = x - r * 0.38f;
        poly[7] = brim + r * 0.08f;
        g.poly(poly, 5, lilac);
    }

    private void petal(Gfx g, float x, float y, float lean, float len, float wide, int color) {
        float ux = M.sin(lean), uy = -M.cos(lean);
        int n = 0;
        for (int side = 1; side >= -1; side -= 2) {
            for (int i = 0; i <= 8; i++) {
                float t = side > 0 ? i / 8f : 1 - i / 8f, w = wide * (float) Math.pow(Math.sin(Math.PI * Math.pow(t, 0.78)), 0.85) * side;
                poly[n * 2] = x + ux * len * t - uy * w;
                poly[n * 2 + 1] = y + uy * len * t + ux * w;
                n++;
            }
        }
        g.poly(poly, n, M.mix(color, NIGHT | 0xFF000000, 0.18f) & 0xFFFFFF | color & 0xFF000000);
        batch.begin(g, as.soft, false); // 瓣脊一线亮
        batch.line(x + ux * len * 0.25f, y + uy * len * 0.25f, x + ux * len * 0.92f, y + uy * len * 0.92f, wide * 0.16f, 0.4f, color, color);
        batch.end();
    }

    /** 鬼面：尖角、吊眼、一口獠牙 */
    private void ghostIcon(Gfx g, float x, float y, float r, float a) {
        float k = r * 0.0105f;
        float[] skull = {-34, -48, -20, -34, 0, -38, 20, -34, 34, -48, 38, -18, 34, 4, 22, 18, 18, 40, 9, 30, 0, 44, -9, 30, -18, 40, -22, 18, -34, 4, -38, -18};
        for (int i = 0; i < skull.length; i += 2) {
            poly[i] = x + skull[i] * k * 1.18f;
            poly[i + 1] = y + skull[i + 1] * k * 1.18f + r * 0.02f;
        }
        g.poly(poly, skull.length / 2, M.alpha(PALE, a));
        int hole = M.alpha(0xFF1A0F2C, Math.min(1, a + 0.3f));
        for (int side = -1; side <= 1; side += 2) {
            quad(x + side * 7 * k, y - 2 * k, x + side * 30 * k, y - 20 * k, x + side * 33 * k, y - 3 * k, x + side * 17 * k, y + 8 * k);
            g.poly(poly, 4, hole);
            g.glow(x + side * 21 * k, y - 5 * k, 11 * k, M.alpha(0xFFC48CFF, a), true);
        }
        poly[0] = x;
        poly[1] = y + 8 * k;
        poly[2] = x - 5 * k;
        poly[3] = y + 19 * k;
        poly[4] = x + 5 * k;
        poly[5] = y + 19 * k;
        g.poly(poly, 3, hole);
    }

    /** 左手的摇杆：一圈枯墨，当中一粒墨珠 */
    void stick(Gfx g, float x, float y, float tx, float ty, float full, float a) {
        g.circle(x, y, full, M.alpha(0x38171024, a));
        brush.begin();
        for (int p = 0; p < 40; p++) {
            float s = p / 39f, an = 2.6f + s * 6.1f;
            brush.add(x + M.cos(an) * full, y + M.sin(an) * full, 7 * (1 - s * 0.6f), M.alpha(0xB0F4EEF8, a));
        }
        brush.draw(g, as.dry, false);
        float dx = tx - x, dy = ty - y, d = M.hypot(dx, dy), k = d > full ? full / d : 1;
        g.glow(x + dx * k, y + dy * k, 52, M.alpha(0x707A3CE0, a), true);
        g.circle(x + dx * k, y + dy * k, 27, M.alpha(0xC8241636, a));
        g.circle(x + dx * k - 6, y + dy * k - 7, 9, M.alpha(0x60F4EEF8, a));
        for (int side = -1; side <= 1; side += 2) { // 左右两枚小箭头，推过去的那边亮
            float on = dx * side > 14 ? 1 : 0.35f, px = x + side * (full - 17);
            poly[0] = px + side * 8;
            poly[1] = y;
            poly[2] = px - side * 4;
            poly[3] = y - 9;
            poly[4] = px - side * 4;
            poly[5] = y + 9;
            g.poly(poly, 3, M.alpha(0xF0F4EEF8, a * on));
        }
    }

    private final float[] wardU = new float[7], domeXy = new float[8], domeUv = {-88, -110, 88, -110, -88, 110, 88, 110};
    private final int[] domeCol = {-1, -1, -1, -1};

    /** 护身的气罩。(hx,hy) 是挡住的地方（以罩心为原点、罩缘为 1），age 是挡住到现在多久 */
    void ward(Gfx g, float x, float y, float time, float power, float nick, float hx, float hy, float age, float show) {
        wardU[0] = time % 64;
        wardU[1] = power;
        wardU[2] = nick;
        wardU[3] = hx;
        wardU[4] = hy;
        wardU[5] = age;
        wardU[6] = show;
        float k = 0.86f + 0.14f * show + 0.10f * nick;
        for (int i = 0; i < 4; i++) {
            domeXy[i * 2] = x + domeUv[i * 2] * k;
            domeXy[i * 2 + 1] = y + domeUv[i * 2 + 1] * k;
        }
        g.glow(x, y, 130, M.alpha(0x40703CD8, show * (0.6f + nick)), true);
        g.shaded(Shaders.WARD, wardU, as.noise, null, null, domeXy, domeUv, domeCol, 4, QUAD, 6, false);
    }

    /** 人头顶的守势条：快见底时发红，碎了以后一格一格长回来 */
    void wardBar(Gfx g, float x, float y, float amount, boolean shattered, float time, float a) {
        float half = 62, blink = amount < 0.3f || shattered ? 0.65f + 0.35f * M.sin(time * 18) : 1;
        batch.begin(g, as.soft, false);
        batch.line(x - half - 5.6f, y, x + half + 5.6f, y, 11.4f, 11.4f, M.alpha(0x80D8C8F4, a), M.alpha(0x80D8C8F4, a));
        batch.line(x - half - 4, y, x + half + 4, y, 8.6f, 8.6f, M.alpha(0xFF120A1E, a), M.alpha(0xFF120A1E, a));
        int c0 = shattered ? 0xFF8C5A74 : amount < 0.3f ? 0xFFFF6A80 : 0xFFB48CFF, c1 = shattered ? 0xFFC08AA0 : amount < 0.3f ? 0xFFFFB0B8 : 0xFFF4ECFF;
        if (amount > 0.01f) batch.line(x - half, y, x - half + 2 * half * amount, y, 5.4f, 5.4f, M.alpha(c0, a * blink), M.alpha(c1, a * blink));
        for (int i = 1; i < 4; i++) batch.line(x - half + half * 0.5f * i, y - 5, x - half + half * 0.5f * i, y + 5, 1.2f, 1.2f, M.alpha(0xC0120A1E, a), M.alpha(0xC0120A1E, a));
        batch.end();
    }

    /** 主角的魂火：剩几朵就亮几朵 */
    void soulFire(Gfx g, float x, float y, float amount, int most, float time) {
        for (int i = 0; i < most; i++) {
            float on = M.clamp(amount - i, 0, 1), cx = x + i * 27, sway = 1.6f * M.sin(time * 3.1f + i * 1.3f);
            int n = 0;
            for (int side = 1; side >= -1; side -= 2) {
                for (int q = 0; q <= 7; q++) { // 下圆上尖的一滴火
                    float t = side > 0 ? q / 7f : 1 - q / 7f, w = 8.2f * (float) Math.sin(Math.PI * Math.pow(t, 0.62)) * side;
                    poly[n * 2] = cx + w * 1.0f + sway * t * t;
                    poly[n * 2 + 1] = y + 9 - 25 * t;
                    n++;
                }
            }
            g.poly(poly, n, on > 0.5f ? 0xF0241636 : 0x50241636);
            if (on > 0.02f) {
                g.glow(cx, y, 17 * (0.6f + 0.4f * on), M.alpha(0xD0904CFF, on), true);
                g.glow(cx, y + 2, 7 * on, M.alpha(0xFFF2E4FF, on), true);
            }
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
