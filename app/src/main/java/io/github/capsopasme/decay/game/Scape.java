package io.github.capsopasme.decay.game;

/**
 * 天地：从后往前一层层铺。大多数地方的每层都是离线雕好、打过光的浮雕，这里只管摆放、上色和隔着多少雾；
 * 整张画好的那两处交给 {@link Land}。
 * 换地方时先起一场大雾，把旧景吞掉，再从雾里露出新的来。
 */
final class Scape {
    private final Assets as;
    private final Relief rel;
    final Biome look = new Biome();
    private final Tex[] sheets;
    private final Tex[][] tiles = new Tex[Biome.RELIEF][5];
    private final Land land;
    private static final int FAR = 0, MIDS = 1, HILL = 2, ROCK = 3, EDGE = 4;
    private static final String[] SET = {"moor", "sea", "glow", "frost", "city"}, PART = {"_far_t", "_mid_t", "_hill_t", "_rock_t", "_edge_t"};

    /** 眼下在哪儿、要去哪儿；turn 从 0 走到 1，走完就到了 */
    int here, next;
    float turn;
    /** 换景时那场雾有多浓 */
    private float veiled;
    double origin;
    float time;
    /** 孔明灯 */
    private final Tex lamp;
    /** 近水的水面（世界高度）；没有水的地方是负得很多 */
    static final float WATER = -46;
    /** 荆棘尖上的火一明一暗 */
    private float ember;

    Scape(Assets as, Assets.Loader l) {
        this.as = as;
        rel = new Relief(as.noise);
        sheets = new Tex[Cut.SHEETS.length + CityCut.SHEETS.length];
        for (int i = 0; i < sheets.length; i++) sheets[i] = l.load(i < Cut.SHEETS.length ? Cut.SHEETS[i] : CityCut.SHEETS[i - Cut.SHEETS.length]);
        lamp = l.load("p_skylamp");
        land = new Land(l);
        for (int b = 0; b < Biome.RELIEF; b++) for (int i = 0; i < 5; i++) {
            if (i == HILL && b != Biome.MOOR && b != Biome.CITY) continue;
            tiles[b][i] = b == Biome.MIRROR && i == ROCK ? tiles[Biome.MOOR][ROCK] : l.load(SET[b] + PART[i]);
        }
        settle(Biome.MOOR);
    }

    /** 人走到哪儿了（鸽子看见他就飞） */
    float heroX;
    /** 水车镇此刻有几分黄昏；eveWant 是要往哪儿去（偶师在场就是 1） */
    float eve, eveWant;

    /** 直接到某处 */
    void settle(int where) {
        here = next = where;
        turn = 0;
        veiled = 0;
        eve = eveWant = 0;
        look.mix(where, where, 0);
        if (where == Biome.GHOST) land.nether.arrive();
    }

    void stare() {
        land.nether.turn();
    }

    /** 往下一处走 */
    void depart(int where) {
        if (where == here) return;
        next = where;
        turn = 0;
    }

    private static final float TURN = 3.4f;

    void step(float dt) {
        time += dt;
        ember = 0.72f + 0.28f * M.sin(time * 4.2f);
        // 天色是一点点暗下去的：约三秒走完
        eve = eve < eveWant ? Math.min(eveWant, eve + dt / 3.0f) : Math.max(eveWant, eve - dt / 4.0f);
        float s = 0;
        if (next != here) {
            turn += dt / TURN;
            veiled = M.smooth(0, 0.42f, turn) * M.smooth(1, 0.55f, turn);
            s = M.smooth(0.12f, 0.88f, turn);
            if (turn >= 1) {
                here = next;
                turn = veiled = s = 0;
            }
        }
        look.mix(here, next, s);
        land.nether.step(dt, time, heroX, shown() == Biome.GHOST);
        float village = (here == Biome.VILLAGE ? 1 - s : 0) + (next == Biome.VILLAGE ? s : 0);
        if (village > 0 && eve > 0) look.tint(Biome.EVENING, village * M.smooth(0, 1, eve));
    }

    /** 鬼域：这一步起「回头」了没有；此刻回头有几分 */
    boolean struck() {
        return land.nether.struck();
    }

    float hush() {
        return land.nether.hush;
    }

    /** 此刻画的是哪一处的景：雾最浓的时候换 */
    private int shown() {
        return next != here && turn > 0.48f ? next : here;
    }

    private static float h(int n) {
        return M.hash(n);
    }

    /** 画好的几处里的第几处 */
    private int painted() {
        return shown() - Biome.RELIEF;
    }

    private final float[] sky = new float[23], veil = new float[8], sea = new float[13];
    /** 画好的几处脚下那层雾：从多高起、多浓 */
    private static final float[] MIST_TOP = {560, 600, 590, 596, 650, 590, 560, 560}, MIST_THICK = {0.34f, 0.42f, 0.40f, 0.34f, 0.14f, 0.16f, 0.26f, 0.20f};

    // ---------------------------------------------------------------- 天和远景

    void back(Gfx g, float w, float ht, double scroll, float lift) {
        float[][] c = look.c;
        int k = 0;
        sky[k++] = w;
        sky[k++] = ht;
        sky[k++] = time;
        for (int i = Biome.TOP; i <= Biome.SUN; i++) for (int j = 0; j < 3; j++) sky[k++] = c[i][j];
        sky[k++] = w * look.sunX;
        sky[k++] = look.sunY + lift * 0.03f;
        sky[k++] = look.sunR;
        sky[k++] = look.star;
        sky[k++] = look.aurora;
        sky[k++] = look.moon;
        sky[k++] = (float) (scroll % 200000);
        sky[k] = lift;
        if (!Biome.painted(shown())) g.effect(Paints.HEAVEN, 0, 0, w, ht, sky, as.noise, null); // 画好的远景把天整个盖住了
        switch (shown()) {
            case Biome.DUNES:
            case Biome.FORGE:
            case Biome.DOCK:
            case Biome.LIBRARY:
            case Biome.VILLAGE:
            case Biome.PALACE:
            case Biome.TOMB:
            case Biome.GHOST:
                land.dusk = shown() == Biome.VILLAGE ? M.smooth(0, 1, eve) : 0;
                land.back(g, painted(), w, ht, scroll, lift, time, gloom);
                mist(g, w, ht, scroll * 0.7, MIST_TOP[painted()] + lift * 0.3f, 790, MIST_THICK[painted()]);
                break;
            case Biome.MIRROR:
                mirror(g, w, ht, scroll, lift);
                break;
            case Biome.GLOW:
                glow(g, w, ht, scroll, lift);
                break;
            case Biome.FROST:
                frost(g, w, ht, scroll, lift);
                break;
            case Biome.CITY:
                city(g, w, ht, scroll, lift);
                break;
            default:
                moor(g, w, ht, scroll, lift);
        }
        if (veiled > 0.01f) {
            float[] m = c[Biome.MIST];
            int col = 0xFF000000 | (int) (m[0] * 255) << 16 | (int) (m[1] * 255) << 8 | (int) (m[2] * 255);
            g.rect(0, 0, w, ht, M.alpha(col, veiled * 0.94f));
        }
    }

    /** 大招那一刻天黑下来，脚下的地也得跟着暗 */
    float gloom;
    private final float[][] dusk = new float[4][3];
    private static final float[] INDIGO = {0.62f, 0.66f, 1.0f};

    private float[] dim(int slot, float[] c, float keep) {
        if (gloom < 0.01f) return c;
        for (int j = 0; j < 3; j++) dusk[slot][j] = c[j] * M.lerp(1, keep * INDIGO[j], gloom);
        return dusk[slot];
    }

    private void lit(Gfx g, float[] fog, float glow) {
        float[][] c = look.c;
        rel.look(g, dim(0, c[Biome.ROCK_S], 0.42f), dim(1, c[Biome.ROCK_L], 0.30f), dim(2, c[Biome.LEAF_S], 0.42f), dim(3, c[Biome.LEAF_L], 0.30f), fog, time, glow);
    }

    private void stone(Gfx g, float glow) {
        if (gloom > 0.01f) {
            float[] f = look.c[Biome.FOG];
            for (int j = 0; j < 3; j++) murk[j] = f[j] * M.lerp(1, 0.16f * INDIGO[j], gloom);
            lit(g, murk, glow);
            return;
        }
        float[][] c = look.c;
        rel.look(g, c[Biome.ROCK_S], c[Biome.ROCK_L], c[Biome.LEAF_S], c[Biome.LEAF_L], c[Biome.FOG], time, glow);
    }

    private void clouds(Gfx g, float w, double scroll, float par, float y, float gap, float k, int seed, float fog, float thin) {
        float[][] c = look.c;
        rel.look(g, c[Biome.CLOUD_S], c[Biome.CLOUD_L], c[Biome.CLOUD_S], c[Biome.CLOUD_L], c[Biome.LOW], time, 0);
        double px = scroll * par + time * 5 * k;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int n = (int) (i * 13 + seed);
            float x = (float) (i * gap - px) + h(n) * gap * 0.6f, s = k * (0.7f + 0.6f * h(n + 1));
            int top = Relief.code(fog, 1, 0, thin), low = Relief.code(Math.min(1, fog + 0.62f), 1, 0, thin);
            rel.put(sheets, Cut.CLOUD3 + (int) (h(n + 3) * 3.99f), x, y + (h(n + 2) - 0.5f) * 130, s, h(n + 5) < 0.5f, top, low);
        }
        rel.end();
    }

    /** 一条接一条的长卷。y 是底边，k 是放大几倍；雾从上到下 fog0 到 fog1 */
    private void range(Tex t, double scroll, float par, float y, float k, float w, float shift, float fog0, float fog1, float light) {
        rel.use(t);
        double px = scroll * par / k + shift;
        px -= Math.floor(px / t.w) * t.w;
        rel.quad(0, y - t.h * k, w, y, (float) px, 0.5f, (float) (px + w / k), t.h - 0.5f, Relief.code(fog0, light, 0, 1), Relief.code(fog1, light, 0, 1));
        if (y < 730) rel.quad(0, y - 1, w, 740, (float) px, t.h - 1.5f, (float) (px + w / k), t.h - 1, Relief.code(fog1, light, 0, 1), Relief.code(1, light, 0, 1)); // 底下接着往雾里化
    }

    /** 远处的大家伙，隔一段一个；flat 为真时下头还有一份倒影 */
    private void marks(int[] cuts, float[] sizes, double scroll, float par, float y, float gap, float w, float fog0, float fog1, int seed, float odds, boolean flat) {
        double px = scroll * par;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int n = (int) (i * 17 + seed);
            if (h(n + 9) > odds) continue;
            int q = (int) Math.floorMod(i, (long) cuts.length);
            float x = (float) (i * gap - px) + h(n) * gap * 0.45f, k = sizes[q] * (0.9f + 0.2f * h(n + 4));
            boolean flip = h(n + 2) < 0.4f;
            if (flat) rel.put(sheets, cuts[q], x, y, k, -k * 0.8f, flip, 0, Relief.code(Math.min(1, fog1 + 0.35f), 1, 0, 0), Relief.code(fog0, 0.9f, 0, 0.42f));
            rel.put(sheets, cuts[q], x, y, k, flip, Relief.code(fog0, 1, 0, 1), Relief.code(fog1, 1, 0, 1));
        }
    }

    /** 镜天：远山照在头顶的镜面里，倒挂下来。line 是镜面在画面上的高度 */
    void overhead(Gfx g, float w, double scroll, float line, float k, float lift) {
        if (k < 0.02f) return;
        Tex[] t = tiles[Biome.painted(shown()) ? Biome.MIRROR : shown()];
        g.save();
        g.translate(0, line);
        g.affine(1, 0, 0, -1, 0, 0);
        g.translate(0, -line);
        stone(g, 0);
        upended(t[FAR], scroll, 0.05f, 556 + lift * 0.08f, 1.0f, w, 640, 0.56f, 0.90f, 0.80f * k);
        upended(t[MIDS], scroll, 0.11f, 644 + lift * 0.14f, 0.92f, w, 1500, 0.26f, 0.80f, 0.92f * k);
        rel.end();
        g.restore();
    }

    private void upended(Tex t, double scroll, float par, float y, float k, float w, float shift, float fog0, float fog1, float alpha) {
        rel.use(t);
        double px = scroll * par / k + shift;
        px -= Math.floor(px / t.w) * t.w;
        rel.quad(0, y - t.h * k, w, y, (float) px, 0.5f, (float) (px + w / k), t.h - 0.5f, Relief.code(fog0, 1, 0, alpha), Relief.code(fog1, 1, 0, alpha * 0.7f));
    }

    private static final int[] MOOR_BIG = {Cut.MOOR_ARCH, Cut.MOOR_RING}, SEA_BIG = {Cut.SEA_AQUA, Cut.SEA_HAND, Cut.SEA_SPIRE, Cut.MOOR_RING}, GLOW_BIG = {Cut.GLOW_SHROOM}, FROST_BIG = {Cut.FROST_WAVE, Cut.FROST_CRYSTAL};
    private static final float[] MOOR_K = {0.80f, 0.72f}, SEA_K = {0.62f, 0.62f, 0.60f, 0.66f}, GLOW_K = {0.78f}, FROST_K = {0.86f, 0.95f};
    private static final int[] TREES = {Cut.MOOR_TREE}, PINES = {Cut.FROST_PINE, Cut.FROST_PINE, Cut.FROST_SHARD}, FERNS = {Cut.GLOW_FERN, Cut.GLOW_TUFT};
    private static final float[] TREE_K = {0.44f}, PINE_K = {0.44f, 0.34f, 0.5f}, FERN_K = {0.62f, 0.7f};

    private void moor(Gfx g, float w, float ht, double scroll, float lift) {
        Tex[] t = tiles[Biome.MOOR];
        clouds(g, w, scroll, 0.018f, 300 + lift * 0.05f, 980, 0.80f, 5, 0.42f, 1);
        clouds(g, w, scroll, 0.040f, 404 + lift * 0.08f, 1240, 1.35f, 41, 0.10f, 1);
        stone(g, 0);
        range(t[FAR], scroll, 0.05f, 556 + lift * 0.08f, 1.0f, w, 300, 0.64f, 0.98f, 1);
        range(t[MIDS], scroll, 0.11f, 640 + lift * 0.14f, 0.95f, w, 900, 0.36f, 0.97f, 1);
        marks(MOOR_BIG, MOOR_K, scroll, 0.20f, 640 + lift * 0.22f, 1500, w, 0.22f, 0.84f, 3, 0.9f, false);
        range(t[HILL], scroll, 0.30f, 742 + lift * 0.30f, 1.05f, w, 0, 0.24f, 0.60f, 1);
        marks(TREES, TREE_K, scroll, 0.42f, 676 + lift * 0.42f, 430, w, 0.16f, 0.52f, 7, 0.6f, false);
        rel.end();
        mist(g, w, ht, scroll, 520 + lift * 0.3f, 770, 0.46f);
    }

    /** 远水的地平线在画面上的高度 */
    private static final float HORIZON = 500;

    private void mirror(Gfx g, float w, float ht, double scroll, float lift) {
        float[][] c = look.c;
        Tex[] t = tiles[Biome.MIRROR];
        float y0 = HORIZON + lift * 0.05f;
        clouds(g, w, scroll, 0.012f, y0 - 40, 760, 1.25f, 5, 0.46f, 1);
        clouds(g, w, scroll, 0.030f, y0 + 6, 1150, 1.9f, 71, 0.16f, 1);
        stone(g, 0);
        range(t[FAR], scroll, 0.045f, y0 + 26, 0.62f, w, 200, 0.62f, 0.86f, 1);
        rel.end();
        sea[0] = y0;
        sea[1] = time;
        sea[2] = (float) (scroll * 0.12 % 100000);
        for (int j = 0; j < 3; j++) {
            sea[3 + j] = c[Biome.LOW][j];
            sea[6 + j] = c[Biome.MID][j];
            sea[9 + j] = c[Biome.SUN][j];
        }
        sea[12] = w * look.sunX;
        g.effect(Paints.MIRROR, 0, y0, w, ht + 10, sea, as.noise, null);
        stone(g, 0);
        range(t[MIDS], scroll, 0.10f, y0 + 70 + lift * 0.03f, 0.66f, w, 1200, 0.34f, 0.62f, 1);
        marks(SEA_BIG, SEA_K, scroll, 0.20f, y0 + 62 + lift * 0.08f, 860, w, 0.18f, 0.44f, 3, 0.95f, true);
        rel.end();
    }

    private void glow(Gfx g, float w, float ht, double scroll, float lift) {
        float[][] c = look.c;
        Tex[] t = tiles[Biome.GLOW];
        stone(g, 0);
        range(t[FAR], scroll, 0.07f, 610 + lift * 0.10f, 1.02f, w, 0, 0.72f, 0.94f, 1);
        rel.end();
        shafts(g, w, scroll, 0.09f, 0.16f, 5);
        stone(g, 0.30f);
        range(t[MIDS], scroll, 0.18f, 668 + lift * 0.20f, 0.98f, w, 500, 0.42f, 0.74f, 1);
        rel.end();
        mist(g, w, ht, scroll * 0.6, 430 + lift * 0.2f, 700, 0.55f);
        stone(g, 0.85f);
        marks(GLOW_BIG, GLOW_K, scroll, 0.34f, 668 + lift * 0.36f, 740, w, 0.10f, 0.50f, 3, 0.72f, false);
        marks(FERNS, FERN_K, scroll, 0.46f, 684 + lift * 0.44f, 330, w, 0.16f, 0.46f, 17, 0.7f, false);
        rel.end();
        shafts(g, w, scroll, 0.30f, 0.12f, 31);
        mist(g, w, ht, scroll, 560 + lift * 0.3f, 780, 0.40f);
        // 头顶垂下来的苔藓
        rel.look(g, c[Biome.NEAR], c[Biome.DEEP], c[Biome.NEAR], c[Biome.DEEP], c[Biome.FOG], time, 0);
        Tex e = t[EDGE];
        rel.use(e);
        for (int i = 0; i < 2; i++) {
            float k = 2.0f + i * 1.0f, par = 0.30f + 0.28f * i, y = -34 + lift * (0.24f + 0.2f * i) - i * 26;
            double px = scroll * par / k + i * 340;
            px -= Math.floor(px / e.w) * e.w;
            rel.quad(0, y, w, y + 72 * k, (float) px, 128, (float) (px + w / k), 199, Relief.code(0.36f - 0.30f * i, 1, 0.4f, 1), Relief.code(0.44f - 0.34f * i, 1, 1, 1));
            if (y > 0) rel.quad(0, -10, w, y + 2, (float) px, 134, (float) (px + w / k), 135, Relief.code(0.36f - 0.30f * i, 0.5f, 0, 1), Relief.code(0.36f - 0.30f * i, 0.5f, 0, 1));
        }
        rel.end();
    }

    private void frost(Gfx g, float w, float ht, double scroll, float lift) {
        Tex[] t = tiles[Biome.FROST];
        clouds(g, w, scroll, 0.015f, 470 + lift * 0.05f, 900, 1.1f, 5, 0.44f, 0.9f);
        stone(g, 0);
        range(t[FAR], scroll, 0.05f, 590 + lift * 0.08f, 1.08f, w, 300, 0.46f, 0.95f, 1);
        range(t[MIDS], scroll, 0.12f, 668 + lift * 0.15f, 0.98f, w, 1300, 0.24f, 0.90f, 1);
        marks(FROST_BIG, FROST_K, scroll, 0.22f, 672 + lift * 0.24f, 1250, w, 0.14f, 0.62f, 3, 0.9f, false);
        rel.end();
        mist(g, w, ht, scroll * 0.6, 540 + lift * 0.2f, 760, 0.42f);
        stone(g, 0);
        marks(PINES, PINE_K, scroll, 0.40f, 690 + lift * 0.42f, 210, w, 0.20f, 0.60f, 7, 0.75f, false);
        rel.end();
        mist(g, w, ht, scroll, 600 + lift * 0.3f, 800, 0.40f);
    }

    // ---------------------------------------------------------------- 灯城

    private static final int[] CITY_BIG = {CityCut.PAIFANG, CityCut.BRIDGE, CityCut.PAGODA, CityCut.BRIDGE};
    private static final float[] CITY_K = {0.62f, 0.72f, 0.66f, 0.66f};

    /** 掌灯时分的古城：大月亮底下塔影、远山、一层层亮着窗的屋顶，满天孔明灯 */
    private void city(Gfx g, float w, float ht, double scroll, float lift) {
        Tex[] t = tiles[Biome.CITY];
        clouds(g, w, scroll, 0.012f, 244 + lift * 0.05f, 1500, 0.85f, 91, 0.58f, 0.36f); // 薄云从月亮跟前过
        stone(g, 0.20f);
        range(t[FAR], scroll, 0.045f, 584 + lift * 0.08f, 1.0f, w, 300, 0.42f, 0.86f, 1);
        rel.end();
        skyLamps(g, w, scroll, lift, 0);
        stone(g, 0.52f);
        range(t[MIDS], scroll, 0.11f, 668 + lift * 0.15f, 0.96f, w, 800, 0.16f, 0.62f, 1);
        rel.end();
        mist(g, w, ht, scroll * 0.6, 500 + lift * 0.2f, 720, 0.46f);
        skyLamps(g, w, scroll, lift, 1);
        stone(g, 0.40f);
        marks(CITY_BIG, CITY_K, scroll, 0.21f, 662 + lift * 0.24f, 1500, w, 0.34f, 0.68f, 3, 0.8f, false);
        range(t[HILL], scroll, 0.30f, 732 + lift * 0.30f, 1.0f, w, 0, 0.20f, 0.56f, 1);
        rel.end();
        skyLamps(g, w, scroll, lift, 2);
        mist(g, w, ht, scroll, 590 + lift * 0.3f, 800, 0.34f);
    }

    private final float[] lxy = new float[8], luv = new float[8];
    private final int[] lc = new int[4];
    private static final int[] LAMPS = {24, 11, 5};
    private final float[] lampBuf = new float[24 * 6]; // cx, y, s, a, flick, tilt
    private final float[] eaveBuf = new float[24 * 4]; // sx, sy, flick, ang
    private final float[] moteBuf = new float[64 * 4]; // x, y, r, a
    private final float[] sandBuf = new float[12 * 3]; // sx, y, par

    /** 孔明灯分三层：先合批所有外晕，再合批灯身，最后合批灯芯（每层从 3×N 次 DrawCall 降至 3 次） */
    private void skyLamps(Gfx g, float w, double scroll, float lift, int layer) {
        float par = layer == 0 ? 0.030f : layer == 1 ? 0.085f : 0.19f, rise = layer == 0 ? 5 : layer == 1 ? 9 : 15;
        float size = layer == 0 ? 14 : layer == 1 ? 29 : 52, fade = layer == 0 ? 0.80f : layer == 1 ? 0.92f : 1;
        double span = w + 240;
        int cnt = 0;
        for (int i = 0; i < LAMPS[layer]; i++) {
            int n = layer * 997 + i * 13;
            double x = h(n) * span * 5 - scroll * par - time * (2 + 3 * h(n + 1)) * (layer + 1);
            x -= span * Math.floor(x / span);
            float tall = 700, up = (float) ((h(n + 2) * tall + time * rise * (0.7f + 0.6f * h(n + 3))) % tall);
            float y = 560 - up + lift * (0.05f + 0.1f * layer) + 6 * M.sin(time * 0.7f + n);
            float s = size * (0.65f + 0.7f * h(n + 4)), a = fade * M.smooth(0, 90, up);
            if (y < -s || a < 0.02f) continue;
            int o = cnt++ * 6;
            lampBuf[o] = (float) x - 120 + 5 * M.sin(time * 0.5f + i * 2.1f);
            lampBuf[o + 1] = y;
            lampBuf[o + 2] = s;
            lampBuf[o + 3] = a;
            lampBuf[o + 4] = 0.86f + 0.14f * M.sin(time * (5 + 3 * h(n + 5)) + n);
            lampBuf[o + 5] = 0.10f * M.sin(time * 0.8f + n);
        }
        if (cnt == 0) return;
        for (int i = 0; i < cnt; i++) {
            int o = i * 6;
            g.glow(lampBuf[o], lampBuf[o + 1], lampBuf[o + 2] * 1.7f, M.alpha(0xFFFF9A48, 0.15f * lampBuf[o + 3] * lampBuf[o + 4]), true);
        }
        luv[0] = 0; luv[1] = 0; luv[2] = lamp.w; luv[3] = 0;
        luv[4] = 0; luv[5] = lamp.h; luv[6] = lamp.w; luv[7] = lamp.h;
        g.lumen(layer > 0);
        for (int i = 0; i < cnt; i++) {
            int o = i * 6;
            float cx = lampBuf[o], y = lampBuf[o + 1], s = lampBuf[o + 2], a = lampBuf[o + 3];
            float hw = s * 0.375f, hh = s * 0.5f, sx = lampBuf[o + 5] * hh;
            lxy[0] = cx - hw + sx; lxy[1] = y - hh;
            lxy[2] = cx + hw + sx; lxy[3] = y - hh;
            lxy[4] = cx - hw - sx; lxy[5] = y + hh;
            lxy[6] = cx + hw - sx; lxy[7] = y + hh;
            int col = M.alpha(0xFFFFFFFF, a);
            lc[0] = lc[1] = lc[2] = lc[3] = col;
            g.tris(lamp, lxy, luv, lc, 4, QUAD, 6, 0, false);
        }
        g.lumen(false);
        for (int i = 0; i < cnt; i++) {
            int o = i * 6;
            g.glow(lampBuf[o], lampBuf[o + 1] + lampBuf[o + 2] * 0.31f, lampBuf[o + 2] * 0.40f, M.alpha(0xFFFFD890, 0.50f * lampBuf[o + 3] * lampBuf[o + 4]), true);
        }
    }

    private final float[] qx = new float[8];
    private final int[] qc = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    /** 从枝叶缝里漏下来的光柱 */
    private void shafts(Gfx g, float w, double scroll, float par, float k, int seed) {
        double px = scroll * par;
        float gap = 330;
        long i0 = (long) Math.floor(px / gap) - 1;
        int col = look.rgb(Biome.LEAF_L);
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int n = (int) (i * 11 + seed);
            float x = (float) (i * gap - px) + h(n) * 200, wide = 40 + 90 * h(n + 1), a = k * (0.5f + 0.5f * M.sin(time * (0.4f + 0.4f * h(n + 2)) + n)) * (0.4f + 0.6f * h(n + 3));
            for (int s = -1; s <= 1; s += 2) { // 中间亮、两边化开
                qx[0] = x;
                qx[1] = -20;
                qx[2] = x + s * wide * 0.4f;
                qx[3] = -20;
                qx[4] = x - 230;
                qx[5] = 660;
                qx[6] = x - 230 + s * wide * 1.5f;
                qx[7] = 660;
                qc[0] = M.alpha(col, a);
                qc[1] = col & 0xFFFFFF;
                qc[2] = col & 0xFFFFFF;
                qc[3] = col & 0xFFFFFF;
                g.tris(null, qx, null, qc, 4, QUAD, 6, 0, true);
            }
        }
    }

    void mist(Gfx g, float w, float ht, double scroll, float y0, float y1, float k) {
        if (y0 > ht) return;
        System.arraycopy(look.c[Biome.MIST], 0, veil, 0, 3);
        veil[3] = time;
        veil[4] = (float) (scroll * 0.35 % 100000);
        veil[5] = k;
        veil[6] = y0;
        veil[7] = y1;
        g.effect(Paints.VEIL, 0, Math.max(0, y0 - 120), w, ht + 20, veil, as.noise, null);
    }

    // ---------------------------------------------------------------- 脚下

    private final float[] murk = new float[3];

    private void near(Gfx g, float glow) {
        lit(g, look.c[Biome.DEEP], glow);
    }

    private static float edge(float depth, float seed) {
        return 10 + 58 * M.noise(depth * 0.013f + seed * 40) + 22 * M.noise(depth * 0.05f + seed * 9) + depth * 0.22f - 22 * M.smooth(30, 0, depth);
    }

    private static final float[] DEPTH = {-4, 24, 60, 104, 160, 230, 320, 440, 600, 900};
    private static final float[] DARK = {1, 0.95f, 0.90f, 0.83f, 0.75f, 0.66f, 0.56f, 0.46f, 0.36f, 0.30f}, FOG = {0, 0.02f, 0.06f, 0.12f, 0.20f, 0.32f, 0.48f, 0.66f, 0.84f, 1};

    /** 路边立着的树、石头：在路的后头。画面上看得见的横坐标从 left 到 right */
    void props(Gfx g, View v, Road road, float left, float right) {
        stone(g, shown() == Biome.GLOW ? 0.7f : shown() == Biome.CITY ? 0.40f : 0);
        aside = 0.44f; // 路边的景隔着雾往后退，别和路上的东西抢
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0);
            if (x1 < left - 120 || x0 > right + 120 || s.kind != Road.HILL) continue;
            if (Biome.painted(shown())) land.props(g, v, painted(), s, left, right, origin, time, gloom);
            else props(v, s, left, right);
        }
        rel.end();
    }

    void stele(Gfx g, View v, Road.Slab s, float ground) {
        land.stele(g, v, s, ground, gloom);
    }

    /** 这处的路画得有进深（霁雪朱阙、残阳剑冢）：扎在路上的东西得画在路面之后，不然全让路面和栏杆挡住 */
    boolean deep() {
        return shown() == Biome.PALACE || shown() == Biome.TOMB || shown() == Biome.GHOST;
    }

    /** 顶破路面的红晶脚下堆一圈碎石、积雪 */
    void heap(Gfx g, float x, float y, float wide, int seed) {
        land.heap(g, painted(), x, y, wide, seed, gloom);
    }

    void ground(Gfx g, View v, Road road, float left, float right) {
        if (Biome.painted(shown())) {
            land.paths = road;
            for (int i = 0; i < road.size; i++) { // 天堑：从崖口往下越来越深，画在路的后头
                Road.Slab s = road.get(i), t = null;
                if (s.kind != Road.HILL || s.joins) continue;
                for (int j = 0; j < road.size; j++) {
                    Road.Slab q = road.get(j);
                    if (q.kind == Road.HILL && q.x0 >= s.x1 - 1 && (t == null || q.x0 < t.x0)) t = q;
                }
                float x0 = v.sx(s.x1, 0), x1 = t == null ? x0 + 900 : v.sx(t.x0, 0);
                if (x1 < left - 300 || x0 > right + 300) continue;
                float y0 = v.sy(s.at(s.x1), 0), y1 = t == null ? y0 : v.sy(t.at(t.x0), 0);
                land.pit(g, painted(), x0 - 150, y0, x1 + 150, y1, gloom);
            }
            for (int kind = Road.ISLE; kind >= Road.HILL; kind--) for (int i = 0; i < road.size; i++) { // 先浮台后山地
                Road.Slab s = road.get(i);
                float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0);
                if (x1 < left - 300 || x0 > right + 300 || s.kind != kind || s.seed < 0) continue;
                if (kind == Road.ISLE) land.isle(g, v, painted(), s, gloom);
                else land.hill(g, v, painted(), s, left, right, origin, gloom);
            }
            if (shown() == Biome.GHOST) for (int i = 0; i < road.size; i++) {
                Road.Slab s = road.get(i);
                if (s.kind == Road.HILL && s.seed >= 0 && v.sx(s.x1, 0) > left - 400 && v.sx(s.x0, 0) < right + 400) land.nether.props(g, v, road, s, left, right, origin, gloom, true);
            }
            if (shown() == Biome.VILLAGE || shown() == Biome.TOMB) for (int i = 0; i < road.size; i++) { // 鸽子（剑冢里是寒鸦）站在路面上，要画在路之后
                Road.Slab s = road.get(i);
                if (s.kind == Road.HILL && s.seed >= 0) land.pigeons(g, v, s, left, right, origin, heroX, time, gloom);
            }
            return;
        }
        near(g, shown() == Biome.GLOW || shown() == Biome.CITY ? 0.4f : 0.10f);
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0);
            if (x1 < left - 300 || x0 > right + 300 || s.kind != Road.ISLE || s.seed < 0) continue;
            isle(v, s);
        }
        near(g, 0);
        paths = road;
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            float x0 = v.sx(s.x0, 0), x1 = v.sx(s.x1, 0);
            if (x1 < left - 120 || x0 > right + 120 || s.kind != Road.HILL) continue;
            hill(v, s, left, right);
        }
        rel.end();
        if (shown() == Biome.CITY) eaveLamps(g, v, road, left, right);
    }

    /** 灯城的路是城墙：檐下每隔一段挂一盏灯（三遍合批，从 3×N 次 DrawCall 降至 3 次） */
    private void eaveLamps(Gfx g, View v, Road road, float left, float right) {
        float gap = 430, dim = 1 - 0.6f * gloom;
        int cnt = 0;
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            if (s.kind != Road.HILL) continue;
            long k0 = (long) Math.floor((origin + Math.max(s.x0, v.camX + left - 100)) / gap);
            for (long k = k0; (float) (k * gap - origin) < Math.min(s.x1, v.camX + right + 100); k++) {
                float x = (float) (k * gap - origin) + h((int) k * 7 + 3) * 120;
                if (x < s.x0 + (s.joined ? 0 : 150) || x > s.x1 - (s.joins ? 0 : 150)) continue;
                if (cnt * 4 >= eaveBuf.length) break;
                int o = cnt++ * 4;
                eaveBuf[o] = v.sx(x, 0);
                eaveBuf[o + 1] = v.sy(s.at(x) - 32, 0);
                eaveBuf[o + 2] = 0.90f + 0.10f * M.sin(time * 6 + k * 1.7f);
                eaveBuf[o + 3] = 0.07f * M.sin(time * 1.9f + k * 2.3f);
            }
        }
        if (cnt == 0) return;
        for (int i = 0; i < cnt; i++) {
            int o = i * 4;
            g.glow(eaveBuf[o], eaveBuf[o + 1] + 42, 96, M.alpha(0xFFFF8A3C, 0.20f * eaveBuf[o + 2] * dim), true);
        }
        stone(g, 0.55f);
        int code = Relief.code(0.04f, 1, 0, 1);
        for (int i = 0; i < cnt; i++) {
            int o = i * 4;
            rel.spin(sheets, CityCut.DROP, eaveBuf[o], eaveBuf[o + 1], 1, 1, eaveBuf[o + 3], code);
        }
        rel.end();
        for (int i = 0; i < cnt; i++) {
            int o = i * 4;
            g.glow(eaveBuf[o], eaveBuf[o + 1] + 36, 26, M.alpha(0xFFFFC070, 0.42f * eaveBuf[o + 2] * dim), true);
        }
    }

    private static final int[][] PROPS = {{Cut.MOOR_TREE, Cut.MOOR_MONO, Cut.MOOR_TREE}, {Cut.SEA_SPIRE, Cut.MOOR_MONO, Cut.SEA_SPIRE}, {Cut.GLOW_SHROOM, Cut.GLOW_TUFT, Cut.GLOW_FERN, Cut.GLOW_SHROOM}, {Cut.FROST_PINE, Cut.FROST_CRYSTAL, Cut.FROST_PINE, Cut.FROST_SHARD}, {CityCut.STONE, CityCut.PLUM, CityCut.POLE, CityCut.PLUM}};
    private static final float[][] PROP_K = {{0.86f, 0.80f, 0.62f}, {0.46f, 0.62f, 0.34f}, {0.92f, 0.72f, 0.80f, 0.58f}, {0.86f, 0.72f, 0.62f, 0.7f}, {0.70f, 0.66f, 0.74f, 0.54f}};

    private void props(View v, Road.Slab s, float left, float right) {
        float gap = 520;
        int b = shown();
        long i0 = (long) Math.floor((origin + v.camX + left - 400) / gap);
        for (long i = i0; (float) (i * gap - origin) < v.camX + right + 400; i++) {
            int n = (int) (i * 23 + 9);
            float x = (float) (i * gap - origin) + h(n + 1) * 260;
            if (h(n) < 0.42f || x < s.x0 + (s.joined ? 0 : 90) || x > s.x1 - (s.joins ? 0 : 90)) continue;
            int q = (int) (h(n + 2) * PROPS[b].length * 0.999f);
            rel.put(sheets, PROPS[b][q], v.sx(x, 0), v.sy(s.at(x), 0) + 7, PROP_K[b][q] * (0.85f + 0.3f * h(n + 3)), h(n + 5) < 0.35f, Relief.code(aside, 0.95f, 0, 1), Relief.code(aside + 0.08f, 0.85f, 0, 1));
        }
    }

    private float aside;
    private Road paths;

    private void hill(View v, Road.Slab s, float left, float right) {
        int b = shown();
        Tex rock = tiles[b][ROCK], fringe = tiles[b][EDGE];
        float from = Math.max(s.x0, v.camX + left - 40), to = Math.min(s.x1, v.camX + right + 40);
        if (to <= from) return;
        int n = Math.max(1, (int) Math.ceil((to - from) / 32));
        boolean cutL = !s.joined && from <= s.x0 + 0.5f, cutR = !s.joins && to >= s.x1 - 0.5f;
        double base = origin % rock.w;
        rel.use(rock);
        for (int k = 0; k < DEPTH.length - 1; k++) {
            int hi = Relief.code(FOG[k], DARK[k], 0, 1), lo = Relief.code(FOG[k + 1], DARK[k + 1], 0, 1);
            rel.strip();
            for (int i = 0; i <= n; i++) {
                float x = M.lerp(from, to, i / (float) n), y = s.at(x), a0 = x, a1 = x;
                if (!s.joined && x < s.x0 + 260) { // 崖壁往里收，越深收得越多，不是一刀切下去的
                    float q = 1 - (x - s.x0) / 260;
                    a0 += edge(DEPTH[k], s.seed) * q;
                    a1 += edge(DEPTH[k + 1], s.seed) * q;
                }
                if (!s.joins && x > s.x1 - 260) {
                    float q = 1 - (s.x1 - x) / 260;
                    a0 -= edge(DEPTH[k], s.seed + 1) * q;
                    a1 -= edge(DEPTH[k + 1], s.seed + 1) * q;
                }
                rel.pair(v.sx(a0, 0), v.sy(y - DEPTH[k], 0), (float) (base + a0), DEPTH[k] + 6, hi, v.sx(a1, 0), v.sy(y - DEPTH[k + 1], 0), (float) (base + a1), DEPTH[k + 1] + 6, lo);
            }
        }
        rel.use(fringe);
        base = origin % fringe.w;
        float sway = b == Biome.FROST || b == Biome.CITY ? 0 : 1;
        for (int k = 0; k < 2; k++) { // 地面以上的草会摆，以下的不动；到了崖边顺势弯下去
            float up = k == 0 ? 126 : 0, down = k == 0 ? 0 : -72;
            int hi = Relief.code(0, 1, k == 0 ? sway : 0, 1), lo = Relief.code(0, 1, 0, 1);
            rel.strip();
            if (cutL) for (int i = 4; i > 0; i--) corner(v, s.x0, s.at(s.x0), -1, i / 4f, up, down, (float) (base + s.x0 - i * 14), hi, lo);
            for (int i = 0; i <= n; i++) {
                float x = M.lerp(from, to, i / (float) n), y = s.at(x), tall = up <= 0 ? up : up * (1 - paths.bare(x));
                rel.pair(v.sx(x, 0), v.sy(y + tall, 0), (float) (base + x), 126 - tall, hi, v.sx(x, 0), v.sy(y + down, 0), (float) (base + x), 126 - down, lo);
            }
            if (cutR) for (int i = 1; i <= 4; i++) corner(v, s.x1, s.at(s.x1), 1, i / 4f, up, down, (float) (base + s.x1 + i * 14), hi, lo);
        }
    }

    /** 崖角：草皮绕过棱往下贴。u 从 0 到 1 转过一个直角 */
    private void corner(View v, float x, float y, int side, float u, float up, float down, float s, int hi, int lo) {
        float a = u * 1.45f, sn = M.sin(a) * side, cs = M.cos(a), r = 26, cx = x - side * r * 0.4f + sn * r, cy = y - r + cs * r, k = 1 - 0.5f * u;
        rel.pair(v.sx(cx + sn * up * k, 0), v.sy(cy + cs * up * k, 0), s, 126 - up, hi, v.sx(cx + sn * down * k, 0), v.sy(cy + cs * down * k, 0), s, 126 - down, lo);
    }

    private static final int[][] ISLES = {{Cut.MOOR_ISLE0, Cut.MOOR_ISLE1, Cut.MOOR_ISLE2}, {Cut.SEA_ISLE0, Cut.SEA_ISLE1, Cut.SEA_ISLE2}, {Cut.GLOW_ISLE0, Cut.GLOW_ISLE1, Cut.GLOW_ISLE2}, {Cut.FROST_ISLE0, Cut.FROST_ISLE1, Cut.FROST_ISLE2}, {CityCut.ISLE0, CityCut.ISLE1, CityCut.ISLE2}};

    private void isle(View v, Road.Slab s) {
        float wide = s.x1 - s.x0, cx = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press - s.drop, 0);
        int cut = ISLES[shown()][wide < 380 ? 0 : wide < 700 ? 1 : 2];
        float k = (wide + 26) / Relief.AT[cut][3];
        rel.put(sheets, cut, cx, y, k, M.clamp(k, 0.75f, 1.1f), s.seed < 0.5f, 0, Relief.code(0, 1, 0, 1), Relief.code(0.10f, 0.95f, 0, 1));
    }

    /** 路边的石头那组颜色 */
    Relief rock(Gfx g) {
        near(g, 0);
        return rel;
    }

    Tex[] sheets() {
        return sheets;
    }

    // ---------------------------------------------------------------- 最前头

    /** 风里飘着的：飞絮、芦花、孢子、雪 */
    void motes(Gfx g, float w, float ht, double scroll, float lift) {
        int b = shown(), n = b == Biome.FROST ? 54 : b == Biome.GLOW ? 40 : b == Biome.CITY ? 30 : b == Biome.FORGE ? 46 : 22;
        if (b == Biome.DUNES) {
            sand(g, w, ht, scroll, lift);
            return;
        }
        if (b == Biome.DOCK) {
            rain(g, w, ht, scroll, lift);
            return;
        }
        if (b == Biome.LIBRARY) {
            pages(g, w, ht, scroll, lift);
            return;
        }
        if (b == Biome.VILLAGE) {
            village(g, w, ht, scroll, lift);
            return;
        }
        if (b == Biome.PALACE || b == Biome.TOMB || b == Biome.GHOST) {
            land.flurry(g, painted(), w, ht, scroll, lift, time, gloom);
            return;
        }
        boolean sparks = b == Biome.GLOW || b == Biome.CITY || b == Biome.FORGE;
        int col = look.rgb(Biome.SPARK);
        int cnt = 0;
        for (int i = 0; i < n; i++) {
            float par = 0.35f + 0.95f * h(i * 5 + 1), fall = b == Biome.FROST ? 64 : b == Biome.GLOW ? -16 : b == Biome.CITY ? -30 : b == Biome.FORGE ? -70 : 14;
            double span = w + 160, x = h(i * 3) * span * 7 - scroll * par * 0.62 - time * (b == Biome.GLOW ? 6 : 34) * par + 26 * Math.sin(time * 1.2 + i);
            x -= span * Math.floor(x / span);
            double y = h(i * 7 + 3) * (ht + 80) * 5 + time * fall * (0.6 + par) + lift * par;
            y -= (ht + 80) * Math.floor(y / (ht + 80));
            float r = (2.2f + 3.2f * h(i + 40)) * par * (b == Biome.CITY ? 0.7f : b == Biome.FORGE ? 0.55f : 1), a = sparks ? 0.45f + 0.55f * M.sin(time * (1 + 2 * h(i)) + i * 1.9f) : 0.8f;
            if (a <= 0.02f) continue;
            int o = cnt++ * 4;
            moteBuf[o] = (float) x - 80;
            moteBuf[o + 1] = (float) y - 40;
            moteBuf[o + 2] = r;
            moteBuf[o + 3] = a;
        }
        if (sparks) {
            for (int i = 0; i < cnt; i++) {
                int o = i * 4;
                g.glow(moteBuf[o], moteBuf[o + 1], moteBuf[o + 2] * 6, M.alpha(col, 0.5f * moteBuf[o + 3]), true);
            }
        }
        for (int i = 0; i < cnt; i++) {
            int o = i * 4;
            g.glow(moteBuf[o], moteBuf[o + 1], moteBuf[o + 2] * 1.9f, M.alpha(col, moteBuf[o + 3]), false);
        }
    }

    /** 水车镇：白天几片打着旋的叶子，黄昏换成一闪一闪的萤火 */
    private void village(Gfx g, float w, float ht, double scroll, float lift) {
        float d = M.smooth(0, 1, eve);
        for (int i = 0; i < 16; i++) {
            float par = 0.45f + 0.9f * h(i * 5 + 1);
            double span = w + 200, x = h(i * 3) * span * 7 - scroll * par * 0.6 - time * 70 * par;
            x -= span * Math.floor(x / span);
            double y = h(i * 7 + 3) * (ht + 80) * 5 + time * 46 * (0.6 + par) + lift * par;
            y -= (ht + 80) * Math.floor(y / (ht + 80));
            float sx = (float) x - 100 + 22 * M.sin(time * 1.7f + i), sy = (float) y - 40;
            float turn = time * (1.4f + h(i + 2)) * (h(i + 3) < 0.5f ? -1 : 1) + i, flat = M.sin(time * 3.1f + i * 1.3f);
            float ax = M.cos(turn) * 9 * par, ay = M.sin(turn) * 9 * par, bx = -M.sin(turn) * 4.5f * par * flat, by = M.cos(turn) * 4.5f * par * flat;
            leaf[0] = sx - ax;
            leaf[1] = sy - ay;
            leaf[2] = sx + bx;
            leaf[3] = sy + by;
            leaf[4] = sx + ax;
            leaf[5] = sy + ay;
            leaf[6] = sx - bx;
            leaf[7] = sy - by;
            int c = M.mix(h(i + 8) < 0.7f ? 0xFF8CBC4C : 0xFFD8B44C, 0xFF2C2038, 0.55f * d + 0.5f * gloom);
            leafC[0] = leafC[1] = leafC[2] = leafC[3] = M.alpha(c, 0.92f);
            g.tris(null, leaf, null, leafC, 4, SHEET, 6, 0, false);
        }
        if (d <= 0.3f) return;
        float on = M.smooth(0.3f, 1, d) * (1 - gloom);
        for (int i = 0; i < 26; i++) {
            float par = 0.4f + 0.8f * h(i * 9 + 4);
            double span = w + 120, x = h(i * 11) * span * 5 - scroll * par * 0.5 - time * 8 * par;
            x -= span * Math.floor(x / span);
            float sx = (float) x - 60 + 30 * M.sin(time * 0.7f + i * 2.1f), sy = 330 + 350 * h(i * 13 + 1) + 22 * M.sin(time * 1.1f + i) + lift * par * 0.5f;
            float a = Math.max(0, M.sin(time * (1.1f + h(i + 70)) + i * 1.9f)) * on;
            if (a <= 0.02f) continue;
            g.glow(sx, sy, 16 * par, M.alpha(0xFFD8FF70, 0.34f * a), true);
            g.glow(sx, sy, 4 * par, M.alpha(0xFFF8FFD0, 0.95f * a), true);
        }
    }

    private final float[] streaks = new float[6];
    private final int[] streakC = new int[3];
    private static final short[] TRI = {0, 1, 2};

    /** 赤砂的风：一道道细长的沙线贴着画面刮过去（分批绘制） */
    private void sand(Gfx g, float w, float ht, double scroll, float lift) {
        int col = look.rgb(Biome.SPARK);
        int dots = 0;
        for (int i = 0; i < 34; i++) {
            float par = 0.4f + 1.0f * h(i * 5 + 1), long_ = 26 + 90 * h(i * 3 + 2) * par;
            double span = w + 260, x = h(i * 3) * span * 7 - scroll * par * 0.7 - time * 240 * par;
            x -= span * Math.floor(x / span);
            float y = 230 + 500 * h(i * 7 + 3) + 14 * M.sin(time * 1.4f + i) + lift * par * 0.6f, sx = (float) x - 130;
            streaks[0] = sx;
            streaks[1] = y;
            streaks[2] = sx + long_;
            streaks[3] = y - 1.6f * par - long_ * 0.035f;
            streaks[4] = sx + long_;
            streaks[5] = y + 1.6f * par - long_ * 0.035f;
            streakC[0] = M.alpha(col, (0.20f + 0.25f * h(i + 9)) * (1 - 0.6f * gloom));
            streakC[1] = streakC[2] = col & 0xFFFFFF;
            g.tris(null, streaks, null, streakC, 3, TRI, 3, 0, true);
            if (i % 4 == 0 && dots * 3 < sandBuf.length) {
                int o = dots++ * 3;
                sandBuf[o] = sx;
                sandBuf[o + 1] = y;
                sandBuf[o + 2] = par;
            }
        }
        int dotCol = M.alpha(col, 0.45f * (1 - 0.6f * gloom));
        for (int i = 0; i < dots; i++) {
            int o = i * 3;
            g.glow(sandBuf[o], sandBuf[o + 1], 3.4f * sandBuf[o + 2], dotCol, false);
        }
    }

    /** 坠云港的雨：斜着刮过去的细丝，远近两层 */
    private void rain(Gfx g, float w, float ht, double scroll, float lift) {
        float dim = 1 - 0.6f * gloom;
        for (int i = 0; i < 70; i++) {
            float par = i < 48 ? 0.45f + 0.35f * h(i * 5 + 1) : 1.1f + 0.5f * h(i * 5 + 1), len = 34 + 52 * par;
            double span = w + 420, x = h(i * 3) * span * 7 - scroll * par * 0.55 - time * 420 * par;
            x -= span * Math.floor(x / span);
            double fall = h(i * 7 + 3) * (ht + 160) * 5 + time * 1500 * par + lift * par * 0.4;
            fall -= (ht + 160) * Math.floor(fall / (ht + 160));
            float sx = (float) x - 180, sy = (float) fall - 120;
            streaks[0] = sx;
            streaks[1] = sy + len;
            streaks[2] = sx + len * 0.34f - 1.1f * par;
            streaks[3] = sy;
            streaks[4] = sx + len * 0.34f + 1.1f * par;
            streaks[5] = sy;
            streakC[0] = M.alpha(0xFFC8DCFF, (i < 48 ? 0.24f : 0.34f) * dim);
            streakC[1] = streakC[2] = 0x00C8DCFF;
            g.tris(null, streaks, null, streakC, 3, TRI, 3, 0, true);
        }
    }

    private final float[] leaf = new float[8];
    private final int[] leafC = new int[4];
    private static final short[] SHEET = {0, 1, 2, 0, 2, 3};

    /** 书库里飘着的散页和烛光里的浮尘：纸一边往下落一边翻面 */
    private void pages(Gfx g, float w, float ht, double scroll, float lift) {
        float dim = 1 - 0.6f * gloom;
        for (int i = 0; i < 26; i++) { // 浮尘
            float par = 0.3f + 0.7f * h(i * 5 + 2);
            double span = w + 160, x = h(i * 3 + 1) * span * 7 - scroll * par * 0.5 - time * 14 * par + 20 * Math.sin(time * 0.7 + i);
            x -= span * Math.floor(x / span);
            double y = h(i * 7 + 5) * (ht + 80) * 5 - time * 16 * par + lift * par;
            y -= (ht + 80) * Math.floor(y / (ht + 80));
            float a = 0.35f + 0.4f * M.sin(time * (0.8f + h(i)) + i * 2.3f);
            if (a > 0.02f) g.glow((float) x - 80, (float) y - 40, 4.5f * par + 1.5f, M.alpha(0xFFFFE2A8, a * dim), true);
        }
        for (int i = 0; i < 9; i++) { // 散页：中间鼓一道弯，上头几行墨迹；翻到背面就暗下去
            float par = 0.45f + 0.75f * h(i * 11 + 3), r = (11 + 9 * h(i * 13)) * (0.6f + 0.5f * par);
            double span = w + 300, x = h(i * 3 + 7) * span * 7 - scroll * par * 0.6 - time * 46 * par + 34 * Math.sin(time * 0.9 + i * 1.7);
            x -= span * Math.floor(x / span);
            double y = h(i * 7 + 1) * (ht + 120) * 5 + time * (26 + 30 * h(i + 2)) + lift * par;
            y -= (ht + 120) * Math.floor(y / (ht + 120));
            float cx = (float) x - 140, cy = (float) y - 60, spin = 0.9f * M.sin(time * (0.7f + 0.5f * h(i + 9)) + i), face = M.sin(time * (1.2f + h(i + 4)) + i * 2.1f);
            float ux = M.cos(spin), uy = M.sin(spin), wide = r * (0.22f + 0.60f * Math.abs(face)), tall = r, bow = r * 0.20f * M.sin(time * 2.6f + i);
            boolean front = face > 0;
            int paper = M.alpha(front ? 0xFFE6D6B4 : 0xFF8E84A4, 0.80f * dim), edge = M.alpha(front ? 0xFFBFAA86 : 0xFF6A6088, 0.80f * dim);
            for (int half = 0; half < 2; half++) { // 左右两半，在中缝折一下
                float u0 = half - 1, u1 = half, b0 = half == 0 ? 0 : bow, b1 = half == 0 ? bow : 0;
                sheet(g, cx, cy, ux, uy, u0 * wide, -tall + b0, u1 * wide, -tall + b1, u1 * wide, tall + b1, u0 * wide, tall + b0, half == 0 ? paper : edge);
            }
            if (!front || Math.abs(face) < 0.35f) continue;
            for (int line = 0; line < 4; line++) {
                float v = -tall * 0.55f + line * tall * 0.36f, to = wide * (line == 3 ? 0.20f : 0.74f);
                sheet(g, cx, cy, ux, uy, -wide * 0.74f, v + bow * 0.3f, to, v + bow * 0.5f, to, v + bow * 0.5f + 1.5f, -wide * 0.74f, v + bow * 0.3f + 1.5f, M.alpha(0xFF3A2C40, 0.55f * dim));
            }
        }
    }

    /** 以 (cx,cy) 为心、(ux,uy) 为横轴的一块四边形，四个角按局部坐标给 */
    private void sheet(Gfx g, float cx, float cy, float ux, float uy, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int c) {
        leaf[0] = cx + ux * x0 - uy * y0;
        leaf[1] = cy + uy * x0 + ux * y0;
        leaf[2] = cx + ux * x1 - uy * y1;
        leaf[3] = cy + uy * x1 + ux * y1;
        leaf[4] = cx + ux * x2 - uy * y2;
        leaf[5] = cy + uy * x2 + ux * y2;
        leaf[6] = cx + ux * x3 - uy * y3;
        leaf[7] = cy + uy * x3 + ux * y3;
        leafC[0] = leafC[1] = leafC[2] = leafC[3] = c;
        g.tris(null, leaf, null, leafC, 4, SHEET, 6, 0, false);
    }

    /** 贴着镜头掠过去的草：没对上焦，只剩一团暗影 */
    void front(Gfx g, float w, float ht, double scroll, float drop) {
        int b = shown();
        if (b == Biome.GHOST) {
            land.nether.front(g, w, ht, scroll, drop, gloom);
            return;
        }
        if (drop > 250 || b == Biome.MIRROR || b == Biome.FROST || b == Biome.VILLAGE) return;
        if (b == Biome.PALACE || b == Biome.TOMB) { // 朱阙一层薄云，剑冢几蓬贴着镜头掠过去的芦苇
            land.gloomy(gloom);
            if (b == Biome.TOMB) land.thicket(g, w, ht, scroll, drop, time);
            else mist(g, w, ht, scroll * 1.7, 690 + drop, 820 + drop, 0.34f);
            return;
        }
        if (b == Biome.DUNES) { // 脚前扬起的沙尘
            mist(g, w, ht, scroll * 2.4, 672 + drop, 800 + drop, 0.26f);
            return;
        }
        if (b == Biome.DOCK) { // 栈桥底下翻上来的云气
            mist(g, w, ht, scroll * 1.9, 700 + drop, 830 + drop, 0.30f);
            return;
        }
        if (b == Biome.LIBRARY) { // 书架脚下的一层薄雾
            mist(g, w, ht, scroll * 1.6, 716 + drop, 830 + drop, 0.24f);
            return;
        }
        if (b == Biome.FORGE) { // 画面下沿一层热气的红
            for (int i = 0; i < 3; i++) g.glow(w * (0.18f + 0.32f * i), 790 + drop, 240, M.alpha(0xFFFF4A18, (0.10f + 0.03f * M.sin(time * 1.7f + i * 2.1f)) * (1 - gloom)), true);
            return;
        }
        if (b == Biome.CITY) {
            hanging(g, w, scroll, drop);
            return;
        }
        float[] c = look.c[Biome.NEAR], none = {0, 0, 0};
        rel.look(g, c, none, c, none, c, time, 0);
        Tex t = tiles[b][EDGE];
        rel.use(t);
        float k = 2.7f;
        double px = scroll * 1.55 / k;
        px -= Math.floor(px / t.w) * t.w;
        float y = ht + 46 + drop;
        rel.quad(0, y - 126 * 1.7f, w, y, (float) px, 0, (float) (px + w / k), 126, Relief.code(1, 1, 1, 0.66f), Relief.code(1, 1, 0, 0.92f));
        rel.end();
    }

    /** 灯城的前景是从画面顶上掠过去的几串红灯笼，不挡脚下 */
    private void hanging(Gfx g, float w, double scroll, float drop) {
        stone(g, 0.45f);
        double px = scroll * 1.35;
        float gap = 1900;
        long i0 = (long) Math.floor(px / gap) - 1;
        for (long i = i0; i < i0 + (int) (w / gap) + 3; i++) {
            int n = (int) (i * 29 + 5);
            if (h(n) > 0.6f) continue;
            float x = (float) (i * gap - px) + h(n + 1) * 700, k = 0.62f + 0.24f * h(n + 2);
            float clear = M.smooth(300, 560, x) * M.smooth(w - 90, w - 300, x); // 让开两角的生命、里程和暂停键
            if (clear < 0.02f) continue;
            rel.spin(sheets, CityCut.HANG, x, -22 - drop, h(n + 3) < 0.5f ? -k : k, k, 0.035f * M.sin(time * 1.6f + n), Relief.code(0, 0.9f, 0, 0.94f * clear));
        }
        rel.end();
    }

    // ---------------------------------------------------------------- 收尾

    private final float[] post = new float[41];
    /** 时停的灰、柔光、闪白由外头给 */
    float grey, flash;
    int flashColor = 0xFFFFFFFF, coldColor = 0xFFB9C4FF;

    /** 近水的水面在画面上的高度（逻辑坐标）；没有水就给很大的数 */
    boolean wet() {
        return shown() == Biome.MIRROR;
    }

    /** 眼下这片天中间那一段的颜色 */
    float[] tone() {
        return look.c[Biome.MID];
    }

    Tex far(int biome) {
        return land.far(biome);
    }

    Tex mid(int biome) {
        return land.mid(biome);
    }

    float[] grade(Lens lens, float focusX, float focusY, float waveX, float waveY, float zoom, float line, float w, double scroll) {
        float[] u = post, c = look.c[Biome.MID], s = look.c[Biome.SUN];
        lens.into(u, focusX, focusY, waveX, waveY, zoom);
        u[14] = line;
        for (int j = 0; j < 3; j++) {
            u[15 + j] = c[j] * 0.80f;
            u[18 + j] = s[j];
            u[29 + j] = (coldColor >> 16 - j * 8 & 255) / 255f;
            u[32 + j] = (flashColor >> 16 - j * 8 & 255) / 255f;
        }
        u[21] = w * look.sunX;
        u[22] = time;
        u[23] = (float) (scroll % 100000);
        u[24] = shown() == Biome.GLOW ? 0.6f : shown() == Biome.CITY || shown() == Biome.FORGE || shown() == Biome.LIBRARY || shown() == Biome.GHOST ? 0.40f : shown() == Biome.VILLAGE ? 0.24f + 0.20f * eve : 0.30f; // 整屏那层粗柔光收着点，层次交给只照发光物的那套
        u[25] = 0.34f + 0.20f * grey;
        u[26] = grey;
        System.arraycopy(u, 29, tmp, 0, 7);
        System.arraycopy(tmp, 0, u, 27, 7);
        u[33] = flash;
        return u;
    }

    private final float[] tmp = new float[7];
}
