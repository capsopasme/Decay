package io.github.capsopasme.decay.game;

/**
 * 蚀日的时间轴与画面。一镜到底，不切：
 *
 * 结印（三印，每一印身后的日晷走三分之一）-> 掌心一推，球面扩散，天地反相后冻住 -> 静
 * -> 一指划过，先是一线裂纹，再缓缓撕开 -> 握拳，裂隙从两端合拢 -> 颜色回来，时间流动，断了的东西这才断开。
 *
 * 人始终画在时停之外：天地都停了，只有他和他的披风还在动。
 */
final class Eclipse {
    static final float[] SEALS = {0.36f, 0.62f, 0.88f};
    static final float STOP = 1.20f, DRAW = 2.30f, TEAR = 2.70f, SHUT = 3.42f, FLOW = 3.84f;
    /** 裂隙的走向：往右上斜，屏幕坐标 */
    private static final float DIR = -11 * M.DEG, EX = M.cos(DIR), EY = M.sin(DIR);

    private final Assets as;
    private final Batch batch = new Batch();
    private final Brush brush = new Brush();
    private final float[] u = new float[22], tri = new float[6];

    /** 裂隙穿过的那一点（屏幕）、镜头倍数，每帧由 {@link #lens} 记下 */
    private float px, py, zoom = 1;

    Eclipse(Assets as) {
        this.as = as;
    }

    private static float smooth(float a, float b, float x) {
        return M.smooth(a, b, x);
    }

    private static float out(float k) {
        k = 1 - M.clamp(k, 0, 1);
        return 1 - k * k * k;
    }

    // ---------------------------------------------------------------- 时间

    /** 天地间时间的流速 */
    static float flow(float t) {
        if (t < STOP) return 1;
        return t < FLOW ? M.clamp(1 - (t - STOP) / 0.10f, 0, 1) : smooth(FLOW, FLOW + 0.5f, t);
    }

    /** 时停那层滤镜是否要开 */
    static boolean halted(float t) {
        return t >= STOP && t < FLOW + 0.80f;
    }

    /** 天色沉下去的程度 */
    static float dusk(float t) {
        if (t < 0) return 0;
        return 0.66f * smooth(0.05f, 1.05f, t) * smooth(FLOW + 0.75f, FLOW + 0.05f, t);
    }

    /** 残日挪到人身后、变成黑轮的程度 */
    static float behind(float t) {
        if (t < 0) return 0;
        return smooth(0.08f, 1.05f, t) * smooth(Hero.ULT_TIME + 0.25f, FLOW + 0.25f, t);
    }

    static boolean showing(float t) {
        return t >= 0 && t < Hero.ULT_TIME - 0.1f;
    }

    /** 裂隙开到多宽（逻辑像素，半宽） */
    private static float width(float t) {
        if (t < DRAW) return 0;
        float open = t < TEAR ? 0.9f : 0.9f + 44 * out((t - TEAR) / 0.42f) + 7 * (t - TEAR);
        return open * (1 - smooth(SHUT, SHUT + 0.20f, t));
    }

    /** 从指尖往两头撕开、再从两头合拢 */
    private static float reach(float t, float full) {
        if (t < DRAW) return 0;
        float go = out((t - DRAW) / 0.24f), back = M.clamp((t - SHUT - 0.05f) / 0.24f, 0, 1);
        return full * go * (1 - back * back);
    }

    /** 两半天地错开多少：先是一丝，撕开时滑出去，合拢时带着余颤弹回来 */
    private static float slip(float t) {
        if (t < DRAW) return 0;
        float s = 2.5f * out((t - DRAW) / 0.1f) + 19 * smooth(TEAR - 0.04f, TEAR + 0.5f, t);
        float k = t - SHUT;
        return k < 0 ? s : s * (float) Math.exp(-k * 9) * M.cos(k * 34);
    }

    // ---------------------------------------------------------------- 滤镜参数

    /**
     * @param hx,hy 施术的手在屏幕上的位置
     * @param cx,cy 裂隙穿过的那一点在屏幕上的位置
     */
    float[] lens(float t, float hx, float hy, float cx, float cy, float z, float clock) {
        px = cx;
        py = cy;
        zoom = z;
        float r1 = 2500 * ease((t - STOP) / 0.66f), r2 = 2500 * ease((t - STOP - 0.20f) / 0.70f), r3 = 2500 * ease((t - FLOW) / 0.78f);
        u[3] = clock % 64;
        u[4] = hx;
        u[5] = hy;
        u[6] = t > STOP + 0.66f ? 0 : r1;
        u[7] = t < STOP + 0.20f ? 0 : r2 + (t > STOP + 0.9f ? 4000 : 0);
        u[8] = t < FLOW ? 0 : r3;
        u[9] = 0.96f;
        u[10] = cx;
        u[11] = cy;
        u[12] = EX;
        u[13] = EY;
        u[14] = reach(t, 900);
        u[15] = reach(t, 1500);
        u[16] = width(t) * z;
        u[17] = slip(t) * z;
        u[18] = (0.30f * smooth(DRAW + 0.05f, DRAW + 0.25f, t) + 0.70f * smooth(TEAR - 0.05f, TEAR + 0.12f, t)) * smooth(SHUT + 0.30f, SHUT + 0.05f, t);
        u[19] = M.lerp(46, 158, out((t - TEAR + 0.05f) / 0.5f)) * z;
        float strike = Math.max(1 - (t - DRAW) / 0.35f, 0) * (t >= DRAW ? 1 : 0), shut = t >= SHUT ? Math.max(1 - (t - SHUT) / 0.3f, 0) : 0;
        u[20] = t < DRAW ? 0 : 0.80f + 0.9f * strike + 1.2f * shut;
        u[21] = 0;
        return u;
    }

    /** 起得快、到边缘还带着速度 */
    private static float ease(float k) {
        k = M.clamp(k, 0, 1);
        return k * (0.45f + 0.55f * k) + 0.18f * k * (1 - k);
    }

    // ---------------------------------------------------------------- 日晷（画在世界层里，跟着一起冻住、一起被撕开）

    void dial(Gfx g, float t, float sx, float sy, float size) {
        if (t < 0 || t > Hero.ULT_TIME + 0.2f) return;
        float show = smooth(0.15f, 0.45f, t) * smooth(Hero.ULT_TIME, FLOW + 0.3f, t), r = 132 * size;
        if (show <= 0.01f) return;
        // 每结一印走三分之一圈，咔地停住，微微回弹
        float turn = 0, lit = 0;
        for (float s : SEALS) {
            float k = t - s;
            if (k <= 0) continue;
            float e = out(k / 0.22f) + 0.10f * (float) Math.exp(-k * 11) * M.sin(k * 40);
            turn += e / 3;
            lit += out(k / 0.18f) / 3;
        }
        if (t > FLOW) turn += (t - FLOW) * (t - FLOW) * 1.4f;
        float spin = turn * M.TAU;
        for (int ringNo = 0; ringNo < 2; ringNo++) {
            float rr = r * (ringNo == 0 ? 1 : 1.24f);
            arc(g, sx, sy, rr, -M.PI / 2, M.TAU * Math.min(1, lit), ringNo == 0 ? 2.6f : 1.4f, M.alpha(ringNo == 0 ? 0xF0D8C4FF : 0xB09468E0, show));
        }
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 60; i++) { // 刻度：十二辰长，余者短；还没走到的暗着
            float a = -M.PI / 2 + i / 60f * M.TAU, on = i / 60f <= lit + 0.001f ? 1 : 0.22f;
            boolean big = i % 5 == 0;
            float r0 = r * (big ? 1.045f : 1.09f), r1 = r * (big ? 1.20f : 1.15f), c = M.cos(a), s = M.sin(a);
            batch.line(sx + c * r0, sy + s * r0, sx + c * r1, sy + s * r1, big ? 3.4f : 1.5f, big ? 1.6f : 1.0f, M.alpha(0xF0F2E8FF, on * show), M.alpha(0xF09A6CF0, on * show));
        }
        // 晷影：一道细长的针，随印转动
        float a = -M.PI / 2 + spin, c = M.cos(a), s = M.sin(a);
        batch.line(sx + c * r * 0.10f, sy + s * r * 0.10f, sx + c * r * 1.16f, sy + s * r * 1.16f, 7, 0.8f, M.alpha(0xD0120820, show), M.alpha(0xF0F4ECFF, show));
        batch.line(sx + c * r * 0.30f, sy + s * r * 0.30f, sx + c * r * 1.16f, sy + s * r * 1.16f, 1.8f, 0.6f, M.alpha(0xF0C8A4FF, show), M.alpha(0xFFFFFFFF, show));
        batch.end();
    }

    private void arc(Gfx g, float x, float y, float r, float from, float sweep, float w, int color) {
        if (sweep < 0.02f) return;
        for (int part = 0; part < 2; part++) { // 一笔最多 48 点，分两段画
            brush.begin();
            for (int i = 0; i <= 40; i++) {
                float a = from + sweep * (part + i / 40f) / 2;
                brush.add(x + M.cos(a) * r, y + M.sin(a) * r, w, color);
            }
            brush.draw(g, as.soft, false);
        }
    }

    // ---------------------------------------------------------------- 手上的印

    /** 每结一印，掌间亮一枚小小的印记 */
    void seals(Gfx g, float t, float x, float y) {
        for (int i = 0; i < SEALS.length; i++) {
            float k = (t - SEALS[i]) / 0.30f;
            if (k < 0 || k >= 1) continue;
            float e = out(k), fade = 1 - k * k, r = 9 + 25 * e;
            g.glow(x, y, 30 * (1 - 0.5f * k), M.alpha(0xD0B48CFF, fade), true);
            arc(g, x, y, r, i * 2.1f + k, M.TAU * 0.999f, 1.1f, M.alpha(0xF0EADCFF, fade));
            int n = 3 + i; // 三角、四方、五芒
            batch.begin(g, as.soft, false);
            for (int q = 0; q < n; q++) {
                float a = q * M.TAU / n - M.PI / 2 + k * 0.5f, b = (q + (i == 2 ? 2 : 1)) * M.TAU / n - M.PI / 2 + k * 0.5f;
                batch.line(x + M.cos(a) * r, y + M.sin(a) * r, x + M.cos(b) * r, y + M.sin(b) * r, 1.3f, 1.3f, M.alpha(0xE0A070FF, fade), M.alpha(0xE0A070FF, fade));
            }
            batch.end();
        }
        float charge = smooth(SEALS[2] + 0.05f, STOP, t) * smooth(STOP + 0.25f, STOP, t);
        if (charge > 0.01f) {
            g.glow(x, y, 46 * charge, M.alpha(0xE0C8A0FF, charge), true);
            batch.begin(g, as.soft, false);
            for (int i = 0; i < 16; i++) { // 气往掌心收
                float life = (M.hash(i * 7) + t * 3.2f) % 1, r = 120 * (1 - life), a = M.hash(i * 3) * M.TAU + life;
                batch.line(x + M.cos(a) * r, y + M.sin(a) * r, x + M.cos(a) * (r + 24), y + M.sin(a) * (r + 24), 1.6f, 0.4f, M.alpha(0xE0D8C0FF, charge * life), 0x00D8C0FF);
            }
            batch.end();
        }
    }

    // ---------------------------------------------------------------- 碎片、余痕

    /** 从裂口崩出来的空间碎片：极慢地翻着，合拢时全被吸回去；time 流动后只剩光屑往下落 */
    void shards(Gfx g, float t, boolean front) {
        if (t < DRAW) return;
        float life = t - TEAR;
        if (life > 0 && t < SHUT + 0.26f) {
            float pull = smooth(SHUT - 0.04f, SHUT + 0.24f, t), spread = (1 - (float) Math.exp(-2.4f * life)) * (1 - pull);
            for (int i = front ? 0 : 1; i < 44; i += front ? 5 : 1) {
                if (!front && i % 5 == 0) continue;
                float s = (M.hash(i * 7 + 1) * 1.55f - 0.50f) * 1050, side = i % 2 == 0 ? 1 : -1, h1 = M.hash(i * 13), h2 = M.hash(i * 5 + 3);
                float off = side * (8 + (26 + 150 * h1 * h1) * spread) * zoom, slide = (h2 - 0.4f) * 70 * spread;
                float x = px + EX * (s + slide) - EY * off, y = py + EY * (s + slide) + EX * off;
                float r = (front ? 13 : 5) + (front ? 16 : 14) * h2, a = h1 * M.TAU + (h2 - 0.5f) * 1.9f * life + 5 * pull * (h1 - 0.5f), tilt = M.sin(h2 * 9 + life * (0.7f + h1));
                r *= (1 - 0.8f * pull) * smooth(0, 0.14f, life);
                if (r < 1) continue;
                for (int k = 0; k < 3; k++) {
                    float b = a + k * M.TAU / 3 + (M.hash(i * 3 + k) - 0.5f) * 1.1f, rr = r * (0.65f + 0.7f * M.hash(i * 11 + k));
                    tri[k * 2] = x + M.cos(b) * rr;
                    tri[k * 2 + 1] = y + M.sin(b) * rr * (0.35f + 0.65f * Math.abs(tilt));
                }
                float gleam = (float) Math.pow(Math.max(0, tilt), 6);
                g.poly(tri, 3, M.mix(0x80584A90, 0xF0F4ECFF, 0.25f * (0.5f + 0.5f * tilt) + 0.75f * gleam));
                batch.begin(g, as.soft, false);
                for (int k = 0; k < 3; k++) {
                    int q = (k + 1) % 3;
                    batch.line(tri[k * 2], tri[k * 2 + 1], tri[q * 2], tri[q * 2 + 1], 1.0f, 0.7f, k == 0 ? 0xF0FFFFFF : 0xA0C4A8FF, k == 0 ? 0xC0D8C4FF : 0x60A080F0);
                }
                batch.end();
            }
        }
        if (!front) scar(g, t);
    }

    /** 裂隙中线在走向 s 处偏离多少：和着色器查的是同一张噪声，光痕才和裂隙严丝合缝 */
    private float bent(float s) {
        return (sample(s * 0.115f + 31, 17, 16) - 0.5f) * 46 + (sample(s * 0.62f + 7, 93, 8) - 0.5f) * 17;
    }

    private float sample(float x, float y, int shift) {
        Tex n = as.noise;
        x -= 0.5f;
        y -= 0.5f;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0, sum = 0;
        for (int i = 0; i < 4; i++) {
            int px = Math.floorMod(x0 + (i & 1), n.w), py = Math.floorMod(y0 + (i >> 1), n.h);
            sum += ((i & 1) == 0 ? 1 - fx : fx) * (i < 2 ? 1 - fy : fy) * (n.px[py * n.w + px] >> shift & 255) / 255f;
        }
        return sum;
    }

    /** 合拢后空气里还留着一道将熄的光痕，时间一流动就碎成屑落下来 */
    private void scar(Gfx g, float t) {
        float k = t - SHUT - 0.10f;
        if (k < 0 || t > FLOW + 0.95f) return;
        batch.begin(g, as.soft, false);
        float glow = smooth(FLOW + 0.22f, SHUT + 0.2f, t) * smooth(0, 0.12f, k);
        for (int i = 0; i < 90 && glow > 0.01f; i++) {
            float a = i / 90f, b = (i + 1) / 90f, s0 = M.lerp(-520, 1000, a), s1 = M.lerp(-520, 1000, b);
            float keep = smooth(0.2f, 0.5f, M.noise(i * 0.36f) + glow * 0.75f - 0.35f) * glow;
            float w0 = bent(s0), w1 = bent(s1);
            float x0 = px + EX * s0 - EY * w0, y0 = py + EY * s0 + EX * w0, x1 = px + EX * s1 - EY * w1, y1 = py + EY * s1 + EX * w1;
            batch.line(x0, y0, x1, y1, 6, 6, M.alpha(0x907A44F0, keep), M.alpha(0x907A44F0, keep));
            batch.line(x0, y0, x1, y1, 1.3f, 1.3f, M.alpha(0xFFFAF4FF, keep), M.alpha(0xFFFAF4FF, keep));
        }
        float fall = t - FLOW;
        if (fall > 0) {
            for (int i = 0; i < 70; i++) {
                float s = (M.hash(i * 7) * 1.5f - 0.5f) * 1000, late = M.hash(i * 3) * 0.18f, q = fall - late;
                if (q <= 0) continue;
                float x = px + EX * s + (M.hash(i * 5) - 0.5f) * 160 * q, y = py + EY * s + 60 * q + 420 * q * q * (0.4f + 0.6f * M.hash(i * 11));
                float fade = 1 - M.clamp(q / 0.75f, 0, 1), len = 2 + 5 * M.hash(i * 13);
                int c = M.alpha(i % 3 == 0 ? 0xFFFFFFFF : i % 3 == 1 ? 0xF0C09CFF : 0xE08050E0, fade * (0.6f + 0.4f * M.sin(t * 40 + i)));
                batch.line(x, y - len, x, y + len, 1.7f, 0.5f, c, c);
            }
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 题字与黑边

    void title(Gfx g, float t, float w, float h, float left) {
        if (t < 0) return;
        float bar = 46 * smooth(0, 0.7f, t) * smooth(Hero.ULT_TIME, FLOW + 0.2f, t);
        if (bar > 0.5f) {
            g.rect(0, 0, w, bar, 0xFF08050C);
            g.rect(0, h - bar, w, h, 0xFF08050C);
        }
        float title = smooth(STOP + 0.42f, STOP + 0.62f, t) * smooth(DRAW + 0.06f, DRAW - 0.12f, t);
        if (title > 0.01f) {
            float x = left + 130;
            for (int i = 0; i < 2; i++) {
                String glyph = i == 0 ? "蚀" : "日";
                float y = 236 + i * 104 - (1 - title) * 10;
                g.text(glyph, x + 4, y + 4, 94, M.alpha(0xD08A38E8, title), Gfx.CENTER);
                g.text(glyph, x, y, 94, M.alpha(0xFFF6F0FA, title), Gfx.CENTER);
            }
            g.rect(x - 15, 372, x + 15, 402, M.alpha(0xF0B8352C, title));
            g.text("朽", x, 396, 23, M.alpha(0xFFF6E8DC, title), Gfx.CENTER);
        }
    }
}
