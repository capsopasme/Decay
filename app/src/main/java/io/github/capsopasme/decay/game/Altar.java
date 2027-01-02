package io.github.capsopasme.decay.game;

/**
 * 血海祖庭：一片干透的海床上，魔门废墟中间的黑石坪；天边立着一道凝住的血浪。地面是平的，好打架；
 * 两头各一座矮石台，正中一只断落的石掌，站得上去。石柱、屏风挨了重的就碎，碎了就一直碎着。
 * 二阶段血浪活过来：天黑下去，浪在翻，地上漫着一层红光。坐标是真实坐标（x 0..{@link #WIDE}，石坪是 0）。
 */
final class Altar {
    static final float WIDE = 3000;
    private static final int SHEET = 4;
    final World world = new World(24, WIDE - 24, -900);

    /** 矮台、石掌的正中 */
    static final float DAIS_L = 560, DAIS_R = 2440, HAND = 1500;
    private static final float DAIS_K = 0.74f, HAND_K = 0.80f;
    /** 石柱、两头的屏风：{横, 宽的一半, 高, 放大几倍} */
    static final int POLES = 2, WALLS = 2, STANDS = POLES + WALLS;
    private static final float[][] STAND = {{1010, 50, 430, 0.80f}, {1990, 50, 430, 0.80f}, {70, 210, 268, 0.72f}, {2930, 210, 268, 0.72f}};
    /** 碎了多久（负数是好好的）；往哪边倒 */
    final float[] broke = new float[STANDS];
    private final float[] fell = new float[STANDS];

    /** 碎石：落下来就停在地上 */
    private static final int BITS = 46;
    private final float[] bx = new float[BITS], by = new float[BITS], bvx = new float[BITS], bvy = new float[BITS], br = new float[BITS], bs = new float[BITS], bk = new float[BITS], ba = new float[BITS];
    private final int[] bp = new int[BITS];
    private int nextBit;

    float clock;
    final Puppet p;
    private final Tex still, surge, ruin, floor;
    private final Rng rng = new Rng(5);

    Altar(Assets.Loader l, Puppet p) {
        this.p = p;
        still = l.load("gore_far");
        surge = l.load("gore_surge");
        ruin = l.load("gore_mid");
        floor = l.load("gore_floor_t");
        world.slab(World.ROCK, -600, WIDE + 600, 0, 300);
        for (int s = -1; s <= 1; s += 2) {
            float c = s < 0 ? DAIS_L : DAIS_R;
            float a0 = c + s * 210, a1 = c - s * 224, b0 = c + s * 150, b1 = c - s * 166; // 两座是对着镜的
            world.slab(World.LEDGE, Math.min(a0, a1), Math.max(a0, a1), 58, 0);
            world.slab(World.LEDGE, Math.min(b0, b1), Math.max(b0, b1), 98, 0);
        }
        World.Mass hand = world.slab(World.LEDGE, HAND - 206, HAND + 142, 140, 0);
        float[] y = {176, 180, 158, 142, 136, 126, 116};
        for (int i = 0; i < hand.top.length; i++) {
            float u = i / (hand.top.length - 1f) * (y.length - 1);
            int k = Math.min(y.length - 2, (int) u);
            hand.top[i] = M.lerp(y[k], y[k + 1], u - k);
        }
        world.restack();
        int q = 0;
        for (int j = 0; j < ROWS; j++) for (int i = 0; i < COLS; i++) {
            int o = j * (COLS + 1) + i;
            gi[q++] = (short) o;
            gi[q++] = (short) (o + 1);
            gi[q++] = (short) (o + COLS + 1);
            gi[q++] = (short) (o + COLS + 1);
            gi[q++] = (short) (o + 1);
            gi[q++] = (short) (o + COLS + 2);
        }
        clear();
    }

    void clear() {
        java.util.Arrays.fill(broke, -1);
        java.util.Arrays.fill(ba, 0);
    }

    Tex tex(int i) {
        return i == 0 ? still : i == 1 ? surge : i == 2 ? ruin : floor;
    }

    /** x 处不高于 most 的最高落脚面 */
    float floor(float x, float most) {
        float best = 0;
        for (int i = 0; i < world.list.size(); i++) {
            World.Mass m = world.list.get(i);
            if (x < m.x0 || x > m.x1) continue;
            float t = m.topAt(x);
            if (t <= most && t > best) best = t;
        }
        return best;
    }

    private void bit(int part, float x, float y, float vx, float vy, float k) {
        int i = nextBit;
        nextBit = (nextBit + 1) % BITS;
        bp[i] = part;
        bx[i] = x;
        by[i] = y;
        bvx[i] = vx;
        bvy[i] = vy;
        bk[i] = k;
        br[i] = rng.range(0, M.TAU);
        bs[i] = rng.range(-7, 7);
        ba[i] = 1;
    }

    /** 崩起来几块石头 */
    void rubble(float x, float y, int n, float speed, float along, float k) {
        for (int i = 0; i < n; i++) bit(GoreArt.A_ROCK0 + rng.below(6), x + rng.range(-40, 40), y + 8, along + rng.range(-speed, speed), speed * rng.range(0.5f, 1.3f), k * rng.range(0.28f, 0.62f));
    }

    /** x0..x1 这一段挨了重的：里头的柱子、屏风碎掉。@return 碎了没有 */
    boolean smash(float x0, float x1, float way) {
        boolean any = false;
        for (int i = 0; i < STANDS; i++) {
            float[] s = STAND[i];
            if (broke[i] >= 0 || s[0] + s[1] * 0.6f < x0 || s[0] - s[1] * 0.6f > x1) continue;
            broke[i] = 0;
            fell[i] = way >= 0 ? 1 : -1;
            any = true;
            if (i < POLES) for (int k = 0; k < 7; k++) bit(GoreArt.A_ROCK0 + k % 6, s[0] + rng.range(-40, 40), rng.range(60, 400), way * rng.range(80, 420), rng.range(60, 420), rng.range(0.5f, 1.0f));
            else for (int k = 0; k < 12; k++) bit(GoreArt.A_ROCK0 + k % 6, s[0] + rng.range(-70, 70), rng.range(40, 210), way * rng.range(60, 560), rng.range(80, 460), rng.range(0.4f, 1.0f));
        }
        return any;
    }

    void step(float dt) {
        clock += dt;
        for (int i = 0; i < STANDS; i++) if (broke[i] >= 0) broke[i] += dt;
        for (int i = 0; i < BITS; i++) {
            if (ba[i] <= 0) continue;
            if (bvy[i] != 0 || by[i] > 6) {
                bvy[i] -= 1900 * dt;
                bx[i] += bvx[i] * dt;
                by[i] += bvy[i] * dt;
                br[i] += bs[i] * dt;
                if (by[i] < 7 && bvy[i] < 0) {
                    by[i] = 7;
                    bvx[i] *= 0.45f;
                    bs[i] *= 0.3f;
                    bvy[i] = bvy[i] < -260 ? -0.28f * bvy[i] : 0;
                }
            } else ba[i] = Math.max(0, ba[i] - dt * 0.16f);
        }
    }

    // ================================================================ 画

    private final float[] xy = new float[8], uv = new float[8];
    private final int[] col = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    void image(Gfx g, Tex t, float u0, float v0, float u1, float v1, float l, float top, float r, float b, int above, int below) {
        xy[0] = xy[4] = l;
        xy[2] = xy[6] = r;
        xy[1] = xy[3] = top;
        xy[5] = xy[7] = b;
        uv[0] = uv[4] = u0;
        uv[2] = uv[6] = u1;
        uv[1] = uv[3] = v0;
        uv[5] = uv[7] = v1;
        col[0] = col[1] = above;
        col[2] = col[3] = below;
        g.tris(t, xy, uv, col, 4, QUAD, 6, 0, false);
    }

    private static final int COLS = 30, ROWS = 14;
    private final float[] gx = new float[(COLS + 1) * (ROWS + 1) * 2], gu = new float[(COLS + 1) * (ROWS + 1) * 2];
    private final int[] gc = new int[(COLS + 1) * (ROWS + 1)];
    private final short[] gi = new short[COLS * ROWS * 6];

    /** 浪在图上的位置：浪尖、浪窝、浪脚（接长以后的像素） */
    private static final float EDGE = 1100;
    /** 眼下天上那张图摆在哪儿：浪窝的红光、溅沫都照着它 */
    private float fl, ft, fk;

    /**
     * 天、远处的海床、血浪。alive 是浪活过来几成：不止换一张天，还顺着浪的弧一道道地涌。
     * open 是收场时天开几成
     */
    void sky(Gfx g, Mesh m, float w, float h, float cx, float lift, float zoom, float alive, float swell) {
        float k = Math.max(w * 1.10f / still.w, 0.84f) * (0.95f + 0.06f * zoom), pw = still.w * k, ph = still.h * k;
        float l = M.clamp(w / 2 - pw / 2 - (cx - WIDE / 2) * 0.075f, w - pw, 0), t = Math.min(0, 516 - 760 * k + lift * 0.07f);
        fl = l;
        ft = t;
        fk = k;
        for (int pass = 0; pass < 2; pass++) {
            float a = pass == 0 ? 1 : alive;
            if (a <= 0.005f || pass == 0 && alive >= 0.995f) continue;
            int n = 0, c = M.alpha(0xFFFFFFFF, a);
            for (int j = 0; j <= ROWS; j++) for (int i = 0; i <= COLS; i++) {
                float u = i / (float) COLS * still.w, v = j / (float) ROWS * still.h, in = M.smooth(EDGE - 60, EDGE + 260, u) * M.smooth(780, 560, v) * alive;
                float ph0 = (u - EDGE) * 0.0105f + v * 0.008f - clock * 1.9f, amp = (7 + 10 * swell) * in;
                gx[n * 2] = l + (u - amp * 1.5f * M.sin(ph0) - swell * in * 30) * k;
                gx[n * 2 + 1] = t + (v + amp * M.sin(ph0 * 1.13f + 1.7f) + swell * in * 26) * k;
                gu[n * 2] = Math.min(u, still.w - 0.5f);
                gu[n * 2 + 1] = Math.min(v, still.h - 0.5f);
                gc[n++] = c;
            }
            g.tris(pass == 0 ? still : surge, gx, gu, gc, n, gi, gi.length, 0, false);
        }
        if (t + ph < h) g.rect(0, t + ph - 1, w, h, M.mix(0xFF57545A, 0xFF1C0F14, alive));
        if (alive > 0.02f) { // 浪窝里的红光一涌一涌，浪尖上飞沫
            float pulse = 0.75f + 0.25f * M.sin(clock * 1.7f);
            g.glow(l + 1490 * k, t + 380 * k, 330 * k, M.alpha(0xFFFF2030, (0.20f + 0.25f * swell) * pulse * alive), true);
            g.glow(l + 1620 * k, t + 240 * k, 200 * k, M.alpha(0xFFFF4040, (0.13f + 0.2f * swell) * pulse * alive), true);
            m.begin(g);
            for (int i = 0; i < 44; i++) {
                float s = M.hash(i * 7 + 1), life = (clock * (0.20f + 0.16f * M.hash(i + 9)) + M.hash(i * 3)) % 1, x = l + (1120 + 760 * s - 260 * life) * k, y = t + (70 + 210 * (1 - s) * (1 - s) + 320 * life * life - 60 * life) * k, r = (1.2f + 2.6f * M.hash(i * 11)) * (1 - 0.5f * life);
                m.disc(x, y, r, M.alpha(M.hash(i * 5) < 0.35f ? 0xFFFF6A70 : 0xFFD8C8D0, 0.75f * alive * M.sin(life * M.PI)));
            }
            m.end();
        }
    }

    /** 废墟：隔着一层灰，慢半拍地跟着走。alive 越高越沉进暗里 */
    void ruins(Gfx g, float w, float cx, float back, float zoom, float alive) {
        float k = Math.max(w * 1.07f / ruin.w, 0.86f) * (0.92f + 0.10f * zoom), pw = ruin.w * k, ph = ruin.h * k, l = M.clamp(w / 2 - pw / 2 - (cx - WIDE / 2) * 0.10f, w - pw, 0);
        int c = M.mix(0xFFFFFFFF, 0xFF75606A, alive), c1 = M.mix(0xFFFFFFFF, 0xFF8A4A54, alive);
        image(g, ruin, 0.5f, 0.5f, ruin.w - 0.5f, ruin.h - 0.5f, l, back + 26 - ph, l + pw, back + 26, c, c1);
        if (alive > 0.01f) { // 血海涌上来以后，人后头浮着一层亮些的红雾：不然黑衣黑发就化进背景里了
            mist.begin(g);
            int q = 0xFFC86068;
            mist.rect(-90, back - 300 * zoom, w + 90, back - 90 * zoom, q & 0xFFFFFF, M.alpha(q, 0.30f * alive));
            mist.rect(-90, back - 90 * zoom, w + 90, back + 60, M.alpha(q, 0.30f * alive), M.alpha(q, 0.16f * alive));
            mist.end();
        }
    }

    private final Mesh mist = new Mesh();

    static final float FLOOR_K = 1f, WALK = 104;

    /** 石坪，连着底下的断面。view 里 y=0 就是脚踩的那条线 */
    void ground(Gfx g, Mesh m, View v, float left, float right, float alive, float glow) {
        float wide = floor.w * FLOOR_K, top = v.sy(0, 0) - WALK, tall = floor.h * FLOOR_K;
        int c = M.mix(0xFFFFFFFF, 0xFFB89098, alive);
        for (long i = (long) Math.floor(left / wide); i * wide < right; i++) {
            float x = v.sx(i * wide, 0);
            image(g, floor, 0, 0.5f, floor.w, floor.h - 0.5f, x, top, x + wide, top + tall, c, c);
        }
        float lx = v.sx(left, 0), rx = v.sx(right, 0), y = v.sy(0, 0);
        m.begin(g);
        m.rect(lx, top + tall - 2, rx, top + tall + 700, M.mix(0xFF2A2428, 0xFF1C0C10, alive));
        int haze = M.mix(0xFFCFCBD2, 0xFF5A1822, alive);
        m.rect(lx, top - 26, rx, top + 34, haze & 0xFFFFFF, M.alpha(haze, 0.34f)); // 地平处一层灰，把废墟和石坪缝起来
        m.rect(lx, top + 34, rx, top + 92, M.alpha(haze, 0.34f), haze & 0xFFFFFF);
        m.end();
        if (alive > 0.02f || glow > 0.02f) { // 砖缝里的红在呼吸
            float a = 0.10f * alive * (0.7f + 0.3f * M.sin(clock * 1.7f)) + 0.30f * glow;
            m.begin(g);
            m.additive(true);
            m.rect(lx, top, rx, y + 20, 0x00FF2030, M.alpha(0xFFFF2030, a));
            m.rect(lx, y + 20, rx, y + 80, M.alpha(0xFFFF2030, a), 0x00FF2030);
            m.end();
            m.begin(g);
            m.additive(true);
            for (int i = 0; i < 26; i++) { // 薄薄一层血水上的光纹
                float u = M.hash(i * 5 + 2), x = (M.hash(i * 3 + 7) * 3600 + clock * (14 + 20 * u)) % 3600 - 300, yy = y - 84 + 150 * u, l = 40 + 90 * M.hash(i + 31), q = alive * 0.30f * Math.max(0, M.sin(clock * (0.6f + u) + i * 2));
                if (x < left - 200 || x > right + 200) continue;
                m.line(v.sx(x - l, 0), yy, v.sx(x, 0), yy, 0.3f, 1.5f, 0x00FF7A80, M.alpha(0xFFFF7A80, q));
                m.line(v.sx(x, 0), yy, v.sx(x + l, 0), yy, 1.5f, 0.3f, M.alpha(0xFFFF7A80, q), 0x00FF7A80);
            }
            m.end();
        }
    }

    private void one(Gfx g, View v, int part, float x, float y, float rot, float kx, float ky, float a) {
        p.begin(g, SHEET, v.sx(x, 0), v.sy(y, 0), 1);
        p.rimGain = 0;
        p.wash = tone;
        p.alpha = a;
        p.at(0, 0, rot, kx, ky);
        p.put(part);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    private int tone = -1;

    /** 站得上去的、立着的：都在人身后（先合批全部地面阴影，再单次合批全部图集摆件） */
    void props(Gfx g, Mesh m, View v, float left, float right, float alive) {
        tone = M.mix(0xFFFFFFFF, 0xFFB0808A, alive);
        m.begin(g);
        for (int i = STANDS - 1; i >= 0; i--) {
            float[] s = STAND[i];
            if (s[0] < left - 420 || s[0] > right + 420) continue;
            m.haze(v.sx(s[0], 0), v.sy(52, 0) + 2, s[1] * 1.5f, 13, 0x80100A10);
        }
        m.haze(v.sx(DAIS_L, 0), v.sy(0, 0) + 4, 300, 16, 0x90100A10);
        m.haze(v.sx(DAIS_R, 0), v.sy(0, 0) + 4, 300, 16, 0x90100A10);
        m.haze(v.sx(HAND - 20, 0), v.sy(0, 0) + 4, 300, 18, 0x90100A10);
        m.end();
        p.begin(g, SHEET, 0, 0, 1);
        p.rimGain = 0;
        p.wash = tone;
        p.alpha = 1;
        for (int i = STANDS - 1; i >= 0; i--) {
            float[] s = STAND[i];
            if (s[0] < left - 420 || s[0] > right + 420) continue;
            float y = 52, t = broke[i];
            if (i < POLES) {
                if (t < 0) putProp(v, GoreArt.A_PILLAR, s[0], y, 0, s[3], s[3]);
                else {
                    putProp(v, GoreArt.A_DRUM2, s[0], y + 58, 0, s[3], s[3]);
                    putDrum(v, GoreArt.A_DRUM1, s[0], y + 190, i, t, 210, 0.9f);
                    putDrum(v, GoreArt.A_DRUM0, s[0], y + 330, i, t, 330, 1.5f);
                }
            } else {
                putProp(v, t < 0 ? GoreArt.A_SCREEN : GoreArt.A_BROKEN, s[0], y - 6, t >= 0 && t < 0.3f ? 0.02f * M.sin(t * 60) : 0, i == POLES ? s[3] : -s[3], s[3]);
            }
        }
        putProp(v, GoreArt.A_CENSER, 1750, 46, 0, 0.62f, 0.62f);
        putProp(v, GoreArt.A_DAIS, DAIS_L, 0, 0, DAIS_K, DAIS_K);
        putProp(v, GoreArt.A_DAIS, DAIS_R, 0, 0, -DAIS_K, DAIS_K);
        putProp(v, GoreArt.A_PALM, HAND, 0, 0, HAND_K, HAND_K);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    private void putProp(View v, int part, float x, float y, float rot, float kx, float ky) {
        p.push();
        p.at(v.sx(x, 0), -v.sy(y, 0), rot, kx, ky);
        p.put(part);
        p.pop();
    }

    private void putDrum(View v, int part, float x, float y, int i, float t, float far, float late) {
        float u = M.clamp(t / (0.5f + 0.1f * late), 0, 1), dx = fell[i] * far * (1 - (1 - u) * (1 - u)), dy = M.lerp(y, 60, u * u) + 60 * M.sin(u * M.PI) * 0.6f, rot = -fell[i] * u * (1.25f + 0.5f * late);
        putProp(v, part, x + dx, dy, rot, 0.80f, 0.80f);
    }

    /** 散在地上、飞在半空的碎石 */
    /** 碎石：落定了的垫在人脚后头，前前后后散着；还在飞的盖在人前头 */
    void bits(Gfx g, View v, float alive, boolean flying) {
        tone = M.mix(0xFFFFFFFF, 0xFFB0808A, alive);
        for (int i = 0; i < BITS; i++) if (ba[i] > 0 && flying == (bvy[i] != 0 || by[i] > 6)) one(g, v, bp[i], bx[i], by[i] + 46 * M.hash(i * 7) - 20, br[i], bk[i], bk[i], Math.min(1, ba[i] * 2));
    }

    /** 贴着镜头飘过去的灰（二阶段是血沫） */
    void drift(Gfx g, Mesh m, float w, float h, float cx, float alive) {
        int c = M.mix(0xFFE8E4EA, 0xFFFF4A54, alive);
        for (int i = 0; i < 26; i++) {
            float par = 0.5f + 0.9f * M.hash(i * 5 + 1), x = wrap(M.hash(i * 3) * (w + 160) * 6 - cx * par * 0.8f - clock * (30 + 40 * alive) * par + 24 * M.sin(clock * 0.9f + i), w + 160) - 80, y = wrap(M.hash(i * 7 + 3) * (h + 80) * 5 + clock * (alive > 0.5f ? -34 : 20) * (0.5f + par), h + 80) - 40, tw = 0.4f + 0.6f * M.sin(clock * (1.1f + M.hash(i)) + i * 2);
            if (tw > 0.03f) g.glow(x, y, (1.6f + 2.2f * M.hash(i + 40)) * par * 2, M.alpha(c, 0.6f * tw), alive > 0.5f);
        }
    }

    private static float wrap(float x, float span) {
        return x - span * (float) Math.floor(x / span);
    }
}
