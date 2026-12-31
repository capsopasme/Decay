package io.github.capsopasme.decay.game;

/**
 * 首领的死相。倒下的那一瞬，把它身上画出来的每一片三角原样拓下来，再按各自的死法处置：
 * 月蛾从翅尖烧起来，烧到哪儿哪儿飞出一群小蛾子；骸一节节散架，骨头还是整根的骨头；天环挨了三刀，顺着刀口错开；甲皇被自己推的日头整个拧进去；
 * 熔钟从里红到外，瘫成一摊铁水；偶师的提线一根根崩断；渡雷号断成四截坠下来；书吏从面上往外洇开，化成书页飞走；
 * 霜蠕从脚底冻到头顶，冻透了，碎成一地冰；剑魔从脚下烧成紫焰，两口剑落下来插在路上，翎毛慢慢地飘。
 * 只有三种办法：逐像素地烧化或者结冰（{@link Paints#ASH}）、顺着一条连着的曲线拧、整块地断开——断口都是直的，看不见三角。
 * 坐标是拓下来那一刻画面上的逻辑坐标；镜头上下挪了跟着挪。
 */
final class Wreck {
    static final float LIFE = 3.0f;
    private static final int RAW = 5000, TRIS = 14000, PIECES = 400, BITS = 420, BATCH = 400;
    private static final int LANDED = 1, MASK = 2, STUCK = 4;
    /** 每一位：僵住多久才散开 */
    private static final float[] BREAK = {0.16f, 0.24f, 0.30f, 0.26f, 0.22f, 0.20f, 0.24f, 0.16f, 1.02f, 0.18f};

    private final Skim game;
    int kind = -1;
    float age;
    /** 等画面那边把样子拓下来 */
    boolean want;
    private boolean cooked, burst;

    // 拓下来的原样
    private final float[] rxy = new float[RAW * 6], ruv = new float[RAW * 6];
    private final int[] rcol = new int[RAW * 3], rgroup = new int[RAW], rtag = new int[RAW];
    private final Tex[] rtex = new Tex[RAW];
    private final int[] markAt = new int[256], markTag = new int[256];
    private int raw, marks, group, tag;

    // 切开之后
    private final float[] xy = new float[TRIS * 6], uv = new float[TRIS * 6];
    private final int[] col = new int[TRIS * 3], of = new int[TRIS];
    private final Tex[] tex = new Tex[TRIS];
    private int n;

    // 碎块
    private final float[] cx = new float[PIECES], cy = new float[PIECES], dx = new float[PIECES], dy = new float[PIECES], vx = new float[PIECES], vy = new float[PIECES],
            ang = new float[PIECES], va = new float[PIECES], fade = new float[PIECES], half = new float[PIECES], rel = new float[PIECES], ph = new float[PIECES], down = new float[PIECES], mass = new float[PIECES];
    private final int[] flags = new int[PIECES], key = new int[PIECES];
    private int pieces;

    /** 断口：冰裂开的那些线 */
    private static final int LINES = 1400;
    private final float[] lx = new float[LINES * 4];
    private int lines;

    // 碎屑
    private static final int SPARK = 0, DUST = 1, EMBER = 2, SHARD = 3, SMOKE = 4, DROP = 5;
    private final float[] bx = new float[BITS], by = new float[BITS], bu = new float[BITS], bv = new float[BITS], bs = new float[BITS], bt = new float[BITS], bl = new float[BITS];
    private final int[] bk = new int[BITS], bc = new int[BITS];
    private int nextBit;

    // 飞出去的一群：小蛾、书页、翎毛
    private static final int FLOCK = 56;
    private final float[] fx = new float[FLOCK], fy = new float[FLOCK], fu = new float[FLOCK], fv = new float[FLOCK], fp = new float[FLOCK], fk = new float[FLOCK], ft = new float[FLOCK];
    private int flown;

    /** 拓的那一刻：镜头高度、脚下地面、整个身子的框和中心；日头、面具的位置 */
    private float camY0, ground, minX, maxX, minY, maxY, midX, midY, sunX, sunY, sunR, faceX, faceY;
    private final float[] cutX = new float[3], cutY = new float[3], nx = new float[3], ny = new float[3];
    private final Rng rng = new Rng(77);

    // 批量画
    private final float[] oxy = new float[BATCH * 6], ouv = new float[BATCH * 6];
    private final int[] ocol = new int[BATCH * 3];
    private final short[] oidx = new short[BATCH * 3];
    private final float[] ash = new float[20];

    Wreck(Skim game) {
        this.game = game;
        for (int i = 0; i < oidx.length; i++) oidx[i] = (short) i;
    }

    void clear() {
        kind = -1;
        want = cooked = burst = false;
        raw = n = pieces = marks = lines = flown = 0;
        for (int i = 0; i < BITS; i++) bt[i] = bl[i] = 0;
    }

    /** 倒下了：下一帧画面上把它拓下来 */
    void arm(int who) {
        clear();
        kind = who;
        age = 0;
        want = true;
    }

    /** 这会儿首领的身子归这里画 */
    boolean holds() {
        return kind >= 0;
    }

    // ---------------------------------------------------------------- 拓

    /** 骨架画到第几个三角开始换了一个部件 */
    void mark(int triangle, int part) {
        if (marks < markAt.length) {
            markAt[marks] = triangle;
            markTag[marks++] = part;
        }
    }

    void take(Tex t, float[] p, float[] q, int[] c, short[] idx, int count) {
        int m = 0;
        for (int k = 0; k * 3 + 2 < count && raw < RAW; k++) {
            while (m < marks && markAt[m] <= k) {
                group++;
                tag = markTag[m++];
            }
            for (int j = 0; j < 3; j++) {
                int i = idx[k * 3 + j];
                rxy[raw * 6 + j * 2] = p[i * 2];
                rxy[raw * 6 + j * 2 + 1] = p[i * 2 + 1];
                ruv[raw * 6 + j * 2] = q[i * 2];
                ruv[raw * 6 + j * 2 + 1] = q[i * 2 + 1];
                rcol[raw * 3 + j] = c[i];
            }
            rtex[raw] = t;
            rgroup[raw] = group;
            rtag[raw] = tag;
            raw++;
        }
        marks = 0;
    }

    // ---------------------------------------------------------------- 切

    /** 拓完了：该断的断开，各给各的去处 */
    void prepare(View v, Titan who, float floor) {
        want = false;
        if (raw == 0) {
            kind = -1;
            return;
        }
        camY0 = v.camY;
        ground = v.sy(floor, 0) + 8;
        minX = minY = 1e9f;
        maxX = maxY = -1e9f;
        for (int i = 0; i < raw; i++) {
            if ((rcol[i * 3] >>> 24) < 40) continue;
            for (int j = 0; j < 3; j++) {
                minX = Math.min(minX, rxy[i * 6 + j * 2]);
                maxX = Math.max(maxX, rxy[i * 6 + j * 2]);
                minY = Math.min(minY, rxy[i * 6 + j * 2 + 1]);
                maxY = Math.max(maxY, rxy[i * 6 + j * 2 + 1]);
            }
        }
        midX = (minX + maxX) / 2;
        midY = (minY + maxY) / 2;
        ground = Math.max(ground, midY + 90);
        sunX = midX - (maxX - minX) * 0.36f;
        sunY = midY;
        sunR = (maxY - minY) * 0.2f;
        faceX = midX;
        faceY = minY + (maxY - minY) * 0.22f;
        if (who instanceof Scarab) {
            Scarab s = (Scarab) who;
            sunX = s.sunSX(v);
            sunY = s.sunSY(v);
            sunR = s.sunSize();
        }
        switch (kind) {
            case Titan.RING: {
                float[] turn = {-0.42f, 0.70f, 1.72f}, ox = {-30, 26, 8}, oy = {44, -34, 6};
                for (int i = 0; i < 3; i++) {
                    cutX[i] = midX + ox[i];
                    cutY[i] = midY + oy[i];
                    nx[i] = -M.sin(turn[i]);
                    ny[i] = M.cos(turn[i]);
                }
                for (int i = 0; i < raw; i++) sever(i);
                break;
            }
            case Titan.SHIP:
                for (int i = 0; i < 3; i++) {
                    cutX[i] = M.lerp(minX, maxX, i == 0 ? 0.27f : i == 1 ? 0.52f : 0.76f);
                    nx[i] = i == 0 ? 0.24f : i == 1 ? -0.20f : 0.16f; // 往下走一格往旁边斜多少
                }
                for (int i = 0; i < raw; i++) splinter(i);
                break;
            case Titan.WYRM:
            case Titan.PUPPETEER:
            case Titan.WORM:
            case Titan.DEMON:
                shatter();
                break;
            default: // 拧进去、瘫下去的：剖细一点，曲线才圆
                for (int i = 0; i < raw; i++) {
                    load(i, 0);
                    split(i, kind == Titan.SCARAB ? 26 : kind == Titan.BELL ? 22 : 400, 0);
                }
        }
        measure();
        launch();
        cooked = true;
    }

    private final float[] tri = new float[12 * 64];
    private static final int[] cs = new int[3 * 64];

    private void load(int i, int o) {
        for (int j = 0; j < 3; j++) {
            tri[o + j * 4] = rxy[i * 6 + j * 2];
            tri[o + j * 4 + 1] = rxy[i * 6 + j * 2 + 1];
            tri[o + j * 4 + 2] = ruv[i * 6 + j * 2];
            tri[o + j * 4 + 3] = ruv[i * 6 + j * 2 + 1];
            cs[o / 4 + j] = rcol[i * 3 + j];
        }
    }

    /** 把 tri[o..] 里的三角最长那条边对半劈，直到够碎 */
    private void split(int src, float edge, int depth) {
        int o = depth * 12, best = 0;
        float longest = 0;
        for (int j = 0; j < 3; j++) {
            int a = o + j * 4, b = o + (j + 1) % 3 * 4;
            float l = M.hypot(tri[b] - tri[a], tri[b + 1] - tri[a + 1]);
            if (l > longest) {
                longest = l;
                best = j;
            }
        }
        if (longest <= edge || depth >= 40 || n + depth + 2 >= TRIS) {
            for (int j = 0; j < 3; j++) corner(j, tri[o + j * 4], tri[o + j * 4 + 1], tri[o + j * 4 + 2], tri[o + j * 4 + 3], cs[o / 4 + j]);
            emit(src, 0);
            return;
        }
        int a = best, b = (best + 1) % 3, c = (best + 2) % 3, next = o + 12;
        for (int half = 0; half < 2; half++) {
            int keep = half == 0 ? a : b;
            System.arraycopy(tri, o + keep * 4, tri, next, 4);
            cs[next / 4] = cs[o / 4 + keep];
            for (int q = 0; q < 4; q++) tri[next + 4 + q] = (tri[o + a * 4 + q] + tri[o + b * 4 + q]) / 2;
            cs[next / 4 + 1] = M.mix(cs[o / 4 + a], cs[o / 4 + b], 0.5f);
            System.arraycopy(tri, o + c * 4, tri, next + 8, 4);
            cs[next / 4 + 2] = cs[o / 4 + c];
            split(src, edge, depth + 1);
        }
    }

    private void corner(int j, float x, float y, float u, float t, int c) {
        if (n >= TRIS) return;
        xy[n * 6 + j * 2] = x;
        xy[n * 6 + j * 2 + 1] = y;
        uv[n * 6 + j * 2] = u;
        uv[n * 6 + j * 2 + 1] = t;
        col[n * 3 + j] = c;
    }

    private void emit(int src, int piece) {
        if (n >= TRIS) return;
        tex[n] = rtex[src];
        of[n] = piece;
        n++;
    }

    // 剪多边形：每个角四个数（x、y、u、v），颜色另放
    private static final int MOST = 14;
    private final float[][] pool = new float[8][MOST * 4];
    private final int[][] ink = new int[8][MOST];

    private int polygon(int i, float[] p, int[] c) {
        load(i, 0);
        System.arraycopy(tri, 0, p, 0, 12);
        System.arraycopy(cs, 0, c, 0, 3);
        return 3;
    }

    /** 留下 a·x + b·y ≤ d 的那一半 */
    private static int trim(float[] p, int[] c, int len, float a, float b, float d, float[] out, int[] oc) {
        int m = 0;
        for (int j = 0; j < len; j++) {
            int k = (j + 1) % len;
            float da = a * p[j * 4] + b * p[j * 4 + 1] - d, db = a * p[k * 4] + b * p[k * 4 + 1] - d;
            if (da <= 0 && m < MOST) {
                System.arraycopy(p, j * 4, out, m * 4, 4);
                oc[m++] = c[j];
            }
            if (da * db < 0 && m < MOST) {
                float u = da / (da - db);
                for (int q = 0; q < 4; q++) out[m * 4 + q] = M.lerp(p[j * 4 + q], p[k * 4 + q], u);
                oc[m++] = M.mix(c[j], c[k], u);
            }
        }
        return m;
    }

    private void fan(int src, float[] p, int[] c, int len, int piece) {
        for (int j = 1; j + 1 < len; j++) {
            corner(0, p[0], p[1], p[2], p[3], c[0]);
            corner(1, p[j * 4], p[j * 4 + 1], p[j * 4 + 2], p[j * 4 + 3], c[j]);
            corner(2, p[j * 4 + 4], p[j * 4 + 5], p[j * 4 + 6], p[j * 4 + 7], c[j + 1]);
            emit(src, piece);
        }
    }

    /** 天环：三刀，每一小块记着自己在哪几刀的哪一边 */
    private void sever(int i) {
        for (int side = 0; side < 8; side++) {
            int len = polygon(i, pool[0], ink[0]), at = 0;
            for (int k = 0; k < 3 && len > 2; k++) {
                float s = (side & 1 << k) != 0 ? -1 : 1, d = cutX[k] * nx[k] + cutY[k] * ny[k];
                len = trim(pool[at], ink[at], len, s * nx[k], s * ny[k], s * d, pool[1 - at], ink[1 - at]);
                at = 1 - at;
            }
            if (len > 2) fan(i, pool[at], ink[at], len, piece(side, 0));
        }
    }

    private static final float BAND = 26;

    /** 船断开的茬口：一格一格地犬牙交错，y 处的第 k 道茬在哪儿 */
    private float seam(int k, float y) {
        float q = (y - minY) / BAND;
        int i = (int) Math.floor(q);
        return cutX[k] + nx[k] * (y - midY) + M.lerp(tooth(k, i), tooth(k, i + 1), q - i);
    }

    private static float tooth(int k, int i) {
        return (i % 2 == 0 ? -1 : 1) * (9 + 25 * M.hash(i * 7 + k * 31)) + 40 * (M.noise(i * 0.4f + k * 17.3f) - 0.5f);
    }

    private void splinter(int i) {
        float top = Math.min(rxy[i * 6 + 1], Math.min(rxy[i * 6 + 3], rxy[i * 6 + 5])), low = Math.max(rxy[i * 6 + 1], Math.max(rxy[i * 6 + 3], rxy[i * 6 + 5]));
        float left = Math.min(rxy[i * 6], Math.min(rxy[i * 6 + 2], rxy[i * 6 + 4])), right = Math.max(rxy[i * 6], Math.max(rxy[i * 6 + 2], rxy[i * 6 + 4]));
        int whole = -1;
        for (int s = 0; s < 4; s++) if ((s == 0 || left > cutX[s - 1] + 150) && (s == 3 || right < cutX[s] - 150)) whole = s;
        if (whole >= 0) { // 离哪道茬都远，不用剪
            int len = polygon(i, pool[0], ink[0]);
            fan(i, pool[0], ink[0], len, piece(whole, 0));
            return;
        }
        for (int band = (int) Math.floor((top - minY) / BAND); band <= (low - minY) / BAND; band++) {
            float y0 = minY + band * BAND, y1 = y0 + BAND;
            int len = polygon(i, pool[0], ink[0]);
            len = trim(pool[0], ink[0], len, 0, -1, -y0, pool[1], ink[1]);
            if (len > 2) len = trim(pool[1], ink[1], len, 0, 1, y1, pool[2], ink[2]);
            if (len < 3) continue;
            for (int s = 0; s < 4; s++) {
                int m = len, at = 2;
                if (s > 0) {
                    float x0 = seam(s - 1, y0 + 0.01f), x1 = seam(s - 1, y1 - 0.01f), b = (x0 - x1) / BAND; // x + b·y = d 过这两点
                    m = trim(pool[at], ink[at], m, -1, -b, -(x0 + b * y0), pool[3], ink[3]);
                    at = 3;
                }
                if (s < 3 && m > 2) {
                    float x0 = seam(s, y0 + 0.01f), x1 = seam(s, y1 - 0.01f), b = (x0 - x1) / BAND;
                    m = trim(pool[at], ink[at], m, 1, b, x0 + b * y0, pool[4], ink[4]);
                    at = 4;
                }
                if (m > 2) fan(i, pool[at], ink[at], m, piece(s, 0));
            }
        }
    }

    /**
     * 按部件散架：小件整件留着，大件（一整条脊骨、整只虫子）顺着几道直茬再分几块。
     * 茬口是撒下的点两两中垂线围出来的，一块块都是直边的多边形。
     */
    private void shatter() {
        int groups = 0;
        for (int i = 0; i < raw; i++) groups = Math.max(groups, rgroup[i] + 1);
        float[] l = new float[groups], t = new float[groups], r = new float[groups], b = new float[groups];
        java.util.Arrays.fill(l, 1e9f);
        java.util.Arrays.fill(t, 1e9f);
        java.util.Arrays.fill(r, -1e9f);
        java.util.Arrays.fill(b, -1e9f);
        for (int i = 0; i < raw; i++) for (int j = 0; j < 3; j++) {
            int q = rgroup[i];
            l[q] = Math.min(l[q], rxy[i * 6 + j * 2]);
            r[q] = Math.max(r[q], rxy[i * 6 + j * 2]);
            t[q] = Math.min(t[q], rxy[i * 6 + j * 2 + 1]);
            b[q] = Math.max(b[q], rxy[i * 6 + j * 2 + 1]);
        }
        float size = kind == Titan.WORM ? 84 : kind == Titan.WYRM ? 118 : 1e6f;
        float[] sx = new float[64], sy = new float[64];
        for (int q = 0; q < groups; q++) {
            if (r[q] < l[q]) continue;
            float w = r[q] - l[q], h = b[q] - t[q];
            int nx = Math.max(1, Math.min(8, Math.round(w / size))), ny = Math.max(1, Math.min(8, Math.round(h / size))), seeds = 0;
            for (int j = 0; j < ny; j++) for (int i = 0; i < nx && seeds < 64; i++) {
                sx[seeds] = l[q] + w * (i + 0.5f + 0.72f * (M.hash(q * 91 + i * 7 + j * 13) - 0.5f)) / nx;
                sy[seeds++] = t[q] + h * (j + 0.5f + 0.72f * (M.hash(q * 57 + i * 11 + j * 5 + 3) - 0.5f)) / ny;
            }
            for (int i = 0; i < raw; i++) if (rgroup[i] == q) {
                int part = rtag[i], mark = kind == Titan.PUPPETEER && (part == ChiefArt.P_CRY || part == ChiefArt.P_SMILE) || kind == Titan.DEMON && part == LordArt.M_MASK ? MASK : 0;
                if (seeds == 1) {
                    int len = polygon(i, pool[0], ink[0]);
                    fan(i, pool[0], ink[0], len, piece(q * 64 + (kind == Titan.DEMON ? 0 : 0), mark));
                } else facet(i, q, sx, sy, seeds, mark);
            }
        }
    }

    private void facet(int i, int q, float[] sx, float[] sy, int seeds, int mark) {
        float mx = (rxy[i * 6] + rxy[i * 6 + 2] + rxy[i * 6 + 4]) / 3, my = (rxy[i * 6 + 1] + rxy[i * 6 + 3] + rxy[i * 6 + 5]) / 3, far = 0, near = 1e9f;
        for (int j = 0; j < 3; j++) far = Math.max(far, M.hypot(rxy[i * 6 + j * 2] - mx, rxy[i * 6 + j * 2 + 1] - my));
        for (int s = 0; s < seeds; s++) near = Math.min(near, M.hypot(sx[s] - mx, sy[s] - my));
        for (int s = 0; s < seeds; s++) {
            if (M.hypot(sx[s] - mx, sy[s] - my) > near + 2 * far + 1) continue;
            int len = polygon(i, pool[0], ink[0]), at = 0;
            for (int o = 0; o < seeds && len > 2; o++) {
                if (o == s || M.hypot(sx[o] - mx, sy[o] - my) > near + 2 * far + 1) continue;
                float a = sx[o] - sx[s], b = sy[o] - sy[s], d = a * (sx[o] + sx[s]) / 2 + b * (sy[o] + sy[s]) / 2;
                len = trim(pool[at], ink[at], len, a, b, d, pool[1 - at], ink[1 - at]);
                at = 1 - at;
                if (o > s && kind == Titan.WORM) for (int j = 0; j < len && lines < LINES; j++) { // 落在这道茬上的边，记下来当裂纹
                    int k = (j + 1) % len;
                    float[] p = pool[at];
                    float big = 0.02f * (Math.abs(a) + Math.abs(b)) + 0.5f;
                    if (Math.abs(a * p[j * 4] + b * p[j * 4 + 1] - d) > big || Math.abs(a * p[k * 4] + b * p[k * 4 + 1] - d) > big || M.hypot(p[j * 4] - p[k * 4], p[j * 4 + 1] - p[k * 4 + 1]) < 1) continue;
                    lx[lines * 4] = p[j * 4];
                    lx[lines * 4 + 1] = p[j * 4 + 1];
                    lx[lines * 4 + 2] = p[k * 4];
                    lx[lines++ * 4 + 3] = p[k * 4 + 1];
                }
            }
            if (len > 2) fan(i, pool[at], ink[at], len, piece(q * 64 + s, mark));
        }
    }

    private int piece(int id, int mark) {
        for (int i = pieces - 1; i >= 0; i--) if (key[i] == id) return i;
        if (pieces >= PIECES) return pieces - 1;
        key[pieces] = id;
        flags[pieces] = mark;
        return pieces++;
    }

    /** 每块的中心和大小 */
    private void measure() {
        if (pieces == 0) pieces = 1;
        for (int i = 0; i < pieces; i++) cx[i] = cy[i] = mass[i] = half[i] = 0;
        for (int t = 0; t < n; t++) {
            float ax = xy[t * 6], ay = xy[t * 6 + 1];
            float area = Math.abs((xy[t * 6 + 2] - ax) * (xy[t * 6 + 5] - ay) - (xy[t * 6 + 4] - ax) * (xy[t * 6 + 3] - ay)) + 0.01f;
            int p = of[t];
            cx[p] += (ax + xy[t * 6 + 2] + xy[t * 6 + 4]) / 3 * area;
            cy[p] += (ay + xy[t * 6 + 3] + xy[t * 6 + 5]) / 3 * area;
            mass[p] += area;
        }
        for (int i = 0; i < pieces; i++) {
            cx[i] /= Math.max(0.01f, mass[i]);
            cy[i] /= Math.max(0.01f, mass[i]);
        }
        for (int t = 0; t < n; t++) for (int j = 0; j < 3; j++) {
            if ((col[t * 3 + j] >>> 24) < 40) continue;
            int p = of[t];
            half[p] = Math.max(half[p], Math.min(120, M.hypot(xy[t * 6 + j * 2] - cx[p], xy[t * 6 + j * 2 + 1] - cy[p])));
        }
    }

    /** 剑魔手里那两口剑、脸上那张面具：不烧，落下来 */
    private boolean relic(int i) {
        return kind == Titan.DEMON && (part(i) == LordArt.M_SWORD || part(i) == LordArt.M_SABER || part(i) == LordArt.M_MASK);
    }

    private int part(int piece) {
        for (int i = 0; i < raw; i++) if (rgroup[i] == key[piece] / 64) return rtag[i];
        return -1;
    }

    private final boolean[] kept = new boolean[PIECES];

    /** 各块怎么走、什么时候走 */
    private void launch() {
        float brk = BREAK[kind], w = Math.max(1, maxX - minX), h = Math.max(1, maxY - minY);
        for (int i = 0; i < pieces; i++) {
            float a = M.hash(i * 7 + 3), b = M.hash(i * 13 + 5), c = M.hash(i * 17 + 11);
            dx[i] = dy[i] = vx[i] = vy[i] = ang[i] = va[i] = down[i] = 0;
            fade[i] = 1;
            ph[i] = a * M.TAU;
            rel[i] = brk;
            kept[i] = relic(i);
            switch (kind) {
                case Titan.WYRM: // 从尾巴散到头
                    rel[i] = brk + (maxX - cx[i]) / w * 0.62f + 0.08f * b;
                    vx[i] = (a - 0.5f) * 260 + 40;
                    vy[i] = -(60 + 260 * c);
                    va[i] = (b - 0.5f) * 7;
                    break;
                case Titan.RING: {
                    float sx = 0, sy = 0;
                    for (int k = 0; k < 3; k++) {
                        float s = (key[i] & 1 << k) != 0 ? 1 : -1;
                        sx += nx[k] * s;
                        sy += ny[k] * s;
                    }
                    float l = M.hypot(sx, sy) + 0.01f;
                    vx[i] = sx / l * (120 + 60 * a);
                    vy[i] = sy / l * (120 + 60 * a) - 60;
                    va[i] = (b - 0.5f) * 2.6f;
                    break;
                }
                case Titan.PUPPETEER:
                    if ((flags[i] & MASK) != 0) {
                        rel[i] = brk + 0.95f;
                        vy[i] = -40;
                    } else {
                        rel[i] = brk + 0.75f * M.hash(key[i] / 64 * 31 + 7);
                        vx[i] = (a - 0.5f) * 160;
                        vy[i] = -(30 + 90 * c);
                        va[i] = (b - 0.5f) * 5;
                    }
                    break;
                case Titan.SHIP: {
                    int sec = key[i] & 3;
                    rel[i] = brk + (sec == 0 ? 0.12f : sec == 1 ? 0 : sec == 2 ? 0.24f : 0.06f);
                    va[i] = sec == 0 ? -0.34f : sec == 1 ? 0.20f : sec == 2 ? -0.14f : 0.40f;
                    vx[i] = sec == 0 ? -90 : sec == 1 ? -24 : sec == 2 ? 34 : 100;
                    vy[i] = sec == 0 ? -60 : sec == 1 ? 20 : sec == 2 ? -110 : -30;
                    half[i] = Math.min(half[i], h * 0.36f);
                    break;
                }
                case Titan.WORM: { // 冻透了，从肚子当中炸开
                    float ox = cx[i] - midX, oy = cy[i] - M.lerp(midY, maxY, 0.35f), l = M.hypot(ox, oy) + 30;
                    rel[i] = brk + 0.10f * M.hypot(ox, oy) / h;
                    vx[i] = ox / l * (240 + 360 * a);
                    vy[i] = Math.min(-90, oy / l * (300 + 320 * c) - 260 * c - 120);
                    va[i] = (b - 0.5f) * 9;
                    break;
                }
                case Titan.DEMON:
                    if (!kept[i]) break;
                    rel[i] = (flags[i] & MASK) != 0 ? brk + 1.0f : brk + 0.10f;
                    vx[i] = (flags[i] & MASK) != 0 ? -30 : cx[i] < midX - w * 0.12f ? -150 : 40;
                    vy[i] = (flags[i] & MASK) != 0 ? -60 : -430;
                    va[i] = (flags[i] & MASK) != 0 ? -1.2f : cx[i] < midX - w * 0.12f ? -9.5f : 8;
                    break;
                default:
                    break;
            }
        }
    }

    // ---------------------------------------------------------------- 走

    /** 烧到哪儿了：0 还没着，1 烧完了 */
    private float burned() {
        return kind == Titan.MOTH ? M.smooth(BREAK[kind], 1.95f, age) : kind == Titan.SCRIBE ? M.smooth(BREAK[kind], 1.55f, age) : M.smooth(BREAK[kind], 2.0f, age);
    }

    /** 着色器里那个次序在这一点上是多少（没算噪声） */
    private float order(float x, float y) {
        float w = maxX - minX, h = maxY - minY, qx = (x - minX) / w, qy = (y - minY) / h;
        if (kind == Titan.MOTH) return 1 - 1.6f * M.hypot(qx - 0.5f, qy - 0.5f);
        if (kind == Titan.SCRIBE) return 1.6f * M.hypot(qx - (faceX - minX) / w, qy - (faceY - minY) / h);
        return 1 - qy;
    }

    private float front() {
        return -0.16f + 1.42f * burned();
    }

    void step(float dt) {
        if (kind < 0) return;
        age += dt;
        if (age > LIFE) {
            clear();
            return;
        }
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i]) continue;
            bt[i] += dt;
            bx[i] += bu[i] * dt;
            by[i] += bv[i] * dt;
            int k = bk[i];
            if (k == SPARK || k == SHARD || k == DROP) bv[i] += (k == DROP ? 1500 : 1300) * dt;
            else if (k == EMBER) {
                bv[i] -= 90 * dt;
                bx[i] += 40 * M.sin(bt[i] * 9 + i) * dt;
            } else {
                bu[i] *= 1 - 2.2f * dt;
                bv[i] *= 1 - 2.2f * dt;
                if (k == SMOKE) bv[i] -= 220 * dt;
            }
            if ((k == SHARD || k == DROP) && by[i] > ground) {
                by[i] = ground;
                bv[i] = -bv[i] * (k == DROP ? 0 : 0.35f);
                bu[i] = bu[i] * 0.5f - (k == DROP ? game.hero.vx * 0.8f : 200);
            }
        }
        if (!cooked) return;
        float speed = game.hero.vx;
        if (kind == Titan.MOTH || kind == Titan.SCRIBE || kind == Titan.DEMON) blaze(dt);
        switch (kind) {
            case Titan.WYRM:
            case Titan.RING:
            case Titan.PUPPETEER:
            case Titan.SHIP:
                for (int i = 0; i < pieces; i++) fall(i, dt, speed);
                break;
            case Titan.WORM:
                if (!burst && age >= BREAK[kind]) {
                    burst = true;
                    game.jolt(1, 3);
                    game.lens.split(9);
                    game.tune.play(Cue.SMASH, 0);
                    for (int k = 0; k < 90; k++) {
                        float x = rng.range(minX, maxX), y = rng.range(minY, maxY);
                        bit(k % 3 == 0 ? SMOKE : SHARD, x, y, (x - midX) * rng.range(1, 4), (y - midY) * rng.range(0.6f, 2.6f) - rng.range(60, 420), k % 3 == 0 ? rng.range(26, 60) : rng.range(4, 12), rng.range(0.6f, 1.3f), k % 3 == 0 ? 0xFFEAF4FF : k % 2 == 0 ? 0xFFD8F0FF : 0xFF7AB8E8);
                    }
                }
                for (int i = 0; i < pieces; i++) fall(i, dt, speed);
                break;
            case Titan.DEMON:
                for (int i = 0; i < pieces; i++) if (kept[i]) {
                    if ((flags[i] & MASK) != 0) fall(i, dt, speed);
                    else plant(i, dt, speed);
                }
                break;
            case Titan.SCARAB:
                if (age > 0.3f && age < 1.4f) for (int k = 0; k < 2; k++) { // 一路往里吸的火星
                    float a = rng.range(0, M.TAU), r = rng.range(120, 330);
                    bit(EMBER, sunX + M.cos(a) * r, sunY + M.sin(a) * r, -M.cos(a) * r * 2.2f - M.sin(a) * 160, -M.sin(a) * r * 2.2f + M.cos(a) * 160, rng.range(2, 5), 0.42f, 0xFFFFC860);
                }
                if (age > 1.55f && age - dt <= 1.55f) {
                    game.jolt(0.7f, 3);
                    for (int k = 0; k < 60; k++) bit(k % 3 == 0 ? SPARK : EMBER, sunX + rng.range(-24, 24), sunY + rng.range(-60, 40), rng.range(-260, 260), rng.range(-900, -150), rng.range(3, 8), rng.range(0.6f, 1.3f), k % 2 == 0 ? 0xFFFFF2C0 : 0xFFFF9A30);
                }
                break;
            case Titan.BELL:
                if (age > 0.45f && age < 2.0f) for (int k = 0; k < 2; k++) if (rng.next() < 0.6f) {
                    float m = molten(), px = midX + rng.range(-0.5f, 0.5f) * (maxX - minX) * (1 + 0.4f * m), py = M.lerp(midY + rng.range(-20, 140), ground - 10, m);
                    bit(DROP, px, py, rng.range(-40, 40), rng.range(0, 180), rng.range(3, 7), 0.8f, rng.next() < 0.5f ? 0xFFFFB040 : 0xFFFF6A18);
                }
                if (age > 0.9f && age < 2.5f && rng.next() < 0.35f) bit(SMOKE, midX + rng.range(-200, 200), ground - 30, rng.range(-90, 20), rng.range(-200, -80), rng.range(26, 54), 1.1f, 0xFF4A3C3A);
                if (age > 0.3f && age < 1.8f && rng.next() < 0.6f) bit(EMBER, midX + rng.range(-180, 180), ground - rng.range(0, 160), rng.range(-60, 60), rng.range(-240, -60), rng.range(2, 4), 0.8f, 0xFFFFC860);
                break;
            default:
                break;
        }
        if (kind == Titan.SHIP && age >= BREAK[kind] && age - dt < BREAK[kind]) for (int k = 0; k < 3; k++) for (int j = 0; j < 14; j++) { // 断开的那一下，碎木头往外崩
            float py = M.lerp(minY, maxY, (j + rng.next()) / 14);
            bit(SHARD, seam(k, py), py, rng.range(-420, 320), rng.range(-560, 40), rng.range(5, 13), rng.range(0.7f, 1.2f), j % 2 == 0 ? 0xFF5A4030 : 0xFF241A18);
        }
        if (kind == Titan.SHIP && age > 0.2f && age < 2.0f) for (int i = 0; i < pieces; i++) if (rng.next() < 0.35f) { // 断口冒火冒烟
            float px = cx[i] + dx[i] + rng.range(-40, 40), py = cy[i] + dy[i] + rng.range(-30, 40);
            if (rng.next() < 0.6f) bit(EMBER, px, py, rng.range(-120, 40), rng.range(-200, -40), rng.range(3, 6), 0.7f, rng.next() < 0.5f ? 0xFFFFB040 : 0xFFFF5A20);
            else bit(SMOKE, px, py, rng.range(-160, 0), rng.range(-140, -40), rng.range(18, 40), 1.0f, 0xFF2A2A36);
        }
        if (kind == Titan.WYRM && age > 0.2f && age < 1.6f && rng.next() < 0.5f) bit(EMBER, M.lerp(maxX, minX, M.clamp(age, 0, 1)) + rng.range(-60, 60), midY + rng.range(-60, 60), rng.range(-60, 60), rng.range(-260, -90), rng.range(3, 6), 1.0f, 0xFF7AF0D8);
    }

    /** 烧着的那条线上：火星往外溅，隔一阵飞出去一只（一页、一根） */
    private void blaze(float dt) {
        float at = front(), k = burned();
        boolean moth = kind == Titan.MOTH, page = kind == Titan.SCRIBE;
        if (k > 0 && k < 1) for (int q = 0; q < 10; q++) {
            int i = rng.below(raw);
            if ((rcol[i * 3] >>> 24) < 120) continue;
            float u = rng.next(), w = rng.next() * (1 - u), x = rxy[i * 6] * (1 - u - w) + rxy[i * 6 + 2] * u + rxy[i * 6 + 4] * w, y = rxy[i * 6 + 1] * (1 - u - w) + rxy[i * 6 + 3] * u + rxy[i * 6 + 5] * w;
            if (Math.abs(order(x, y) - at) > 0.07f) continue;
            if (rng.next() < (moth || page ? 0.45f : 0.10f) && flown < (moth || page ? FLOCK : 20)) {
                fx[flown] = x;
                fy[flown] = y;
                fu[flown] = moth ? (x - midX) * 0.35f + rng.range(-70, 70) : page ? rng.range(-260, 60) + (x - midX) * 0.7f : rng.range(-90, 60);
                fv[flown] = moth ? rng.range(-190, -60) : page ? rng.range(-260, -30) : rng.range(-160, -20);
                fp[flown] = rng.range(0, M.TAU);
                fk[flown] = rng.range(0.75f, 1.3f);
                ft[flown++] = age;
            } else bit(EMBER, x, y, rng.range(-90, 90), rng.range(-240, -50), rng.range(2, 5), rng.range(0.5f, 1.1f), moth ? rng.next() < 0.5f ? 0xFFFFE8A8 : 0xFF8CF4DC : page ? rng.next() < 0.5f ? 0xFF5AF0C8 : 0xFF1C3A36 : rng.next() < 0.5f ? 0xFFFFC27A : 0xFFB072FF);
        }
        for (int i = 0; i < flown; i++) {
            float t = age - ft[i];
            if (moth) { // 一圈圈地绕着往上飞
                fu[i] += (90 * M.cos(t * 3.1f + fp[i]) - 30) * dt;
                fv[i] += (-120 + 200 * M.sin(t * 4.3f + fp[i])) * dt;
            } else if (page) {
                fu[i] -= 380 * dt;
                fv[i] += (90 + 420 * M.sin(t * 5 + fp[i])) * dt;
            } else { // 翎毛：左一晃右一晃地往下飘
                fu[i] = M.approach(fu[i], 95 * M.cos(t * 2.6f + fp[i]) - 60, 3, dt);
                fv[i] = M.approach(fv[i], 82 + 46 * Math.abs(M.sin(t * 2.6f + fp[i])), 2.2f, dt);
                if (fy[i] > ground - 6) fu[i] = fv[i] = 0;
            }
            fx[i] += fu[i] * dt;
            fy[i] += fv[i] * dt;
        }
    }

    /** 剑魔脱了手的剑：在半空打着转，剑尖朝下落，插进地里颤两下 */
    private void plant(int i, float dt, float speed) {
        if (age < rel[i]) return;
        if ((flags[i] & STUCK) != 0) {
            float u = age - down[i];
            ang[i] = down2[i] + 0.09f * M.sin(u * 34) * Math.max(0, 1 - u * 2.2f);
            dx[i] -= speed * M.smooth(0.35f, 1.1f, u) * dt;
            fade[i] = 1 - M.smooth(LIFE - 0.45f, LIFE - 0.05f, age);
            return;
        }
        vy[i] += 1500 * dt;
        dx[i] += vx[i] * dt;
        dy[i] += vy[i] * dt;
        // 剑尖原先朝哪边，转过去正好朝下（略斜一点）
        float to = tip(i), want = M.PI / 2 + (vx[i] < 0 ? 0.16f : -0.20f) - to, spin = va[i] > 0 ? 1 : -1;
        while (want * spin < 0) want += spin * M.TAU;
        float land = (float) (Math.sqrt(vy0 * vy0 + 2 * 1500 * Math.max(1, ground - 62 - cy[i])) + vy0) / 1500, u = M.clamp((age - rel[i]) / land, 0, 1);
        ang[i] = want * u;
        float reach = half[i] * 0.78f;
        if (vy[i] > 0 && cy[i] + dy[i] + reach > ground) {
            dy[i] = ground - reach - cy[i];
            flags[i] |= STUCK | LANDED;
            down[i] = age;
            down2[i] = ang[i] = want;
            game.jolt(0.45f, 2);
            game.tune.play(Cue.GLINT, 0);
            for (int k = 0; k < 12; k++) bit(k % 3 == 0 ? SPARK : DUST, cx[i] + dx[i], ground - 4, rng.range(-260, 220), rng.range(-420, -60), k % 3 == 0 ? 4 : rng.range(10, 24), 0.6f, k % 3 == 0 ? 0xFFFFE0B0 : 0xFF9A8878);
        }
    }

    private static final float vy0 = 430;
    private final float[] down2 = new float[PIECES];

    /** 这口剑的剑尖在画面上朝哪边：离整个身子的中心更远的那一头 */
    private float tip(int i) {
        float best = 0, a = 0;
        for (int t = 0; t < n; t++) if (of[t] == i) for (int j = 0; j < 3; j++) {
            float x = xy[t * 6 + j * 2] - cx[i], y = xy[t * 6 + j * 2 + 1] - cy[i], d = M.hypot(xy[t * 6 + j * 2] - midX, xy[t * 6 + j * 2 + 1] - midY) + 0.5f * M.hypot(x, y);
            if (d > best) {
                best = d;
                a = (float) Math.atan2(y, x);
            }
        }
        return a;
    }

    /** 重的东西：往下掉，砸在地上弹一下，停住了就被甩在身后 */
    private void fall(int i, float dt, float speed) {
        if (age < rel[i]) {
            if (kind == Titan.PUPPETEER) { // 还吊着：轻轻晃
                dx[i] = 5 * M.sin(age * 9 + ph[i]);
                dy[i] = 3 * M.sin(age * 13 + ph[i] * 2);
            }
            return;
        }
        float g = kind == Titan.SHIP ? 520 : kind == Titan.RING ? 1900 * M.smooth(0.12f, 0.45f, age - rel[i]) : 2100;
        vy[i] += g * dt;
        dx[i] += vx[i] * dt;
        dy[i] += vy[i] * dt;
        ang[i] += va[i] * dt;
        if (kind == Titan.RING) {
            vx[i] *= 1 - 1.6f * dt;
            va[i] *= 1 - 0.5f * dt;
        }
        float rest = half[i] * (kind == Titan.SHIP ? 0.8f : 0.45f), bottom = cy[i] + dy[i] + rest;
        if (bottom > ground && cy[i] + rest <= ground + 40) {
            dy[i] = ground - rest - cy[i];
            if (vy[i] > 260) {
                boolean first = (flags[i] & LANDED) == 0;
                if (kind == Titan.SHIP) {
                    if (first) {
                        game.jolt(0.55f, 2);
                        for (int k = 0; k < 16; k++) bit(SHARD, cx[i] + dx[i] + rng.range(-80, 80), ground - 6, rng.range(-500, 380), rng.range(-620, -120), rng.range(5, 13), 0.9f, k % 2 == 0 ? 0xFF4A3424 : 0xFF241A18);
                        for (int k = 0; k < 6; k++) bit(SMOKE, cx[i] + dx[i] + rng.range(-90, 90), ground - 14, rng.range(-260, 120), rng.range(-160, -30), rng.range(30, 56), 0.9f, 0xFF585260);
                    }
                    vy[i] = -vy[i] * 0.12f;
                } else {
                    if (first && (flags[i] & MASK) != 0) {
                        if (kind == Titan.PUPPETEER) for (int k = 0; k < 9; k++) bit(SHARD, cx[i] + dx[i], ground - 4, rng.range(-380, 320), rng.range(-520, -140), rng.range(3, 7), 0.8f, 0xFFF4ECE4); // 瓷面具着地，崩下几片瓷
                        va[i] = rng.range(-7, 7);
                        game.jolt(0.18f, 1);
                    } else if (first && i % 2 == 0) {
                        for (int k = 0; k < 3; k++) bit(DUST, cx[i] + dx[i] + rng.range(-20, 20), ground - 4, rng.range(-240, 160), rng.range(-130, -10), rng.range(12, 30), 0.6f, kind == Titan.WYRM ? 0xFFB8A890 : kind == Titan.WORM ? 0xFFE8F4FF : 0xFF9A8AAC);
                        if (kind == Titan.WYRM || kind == Titan.WORM) bit(SHARD, cx[i] + dx[i], ground - 4, rng.range(-300, 260), rng.range(-400, -120), rng.range(3, 6), 0.7f, kind == Titan.WORM ? 0xFFC8E8FF : 0xFFE8DCC0);
                        game.jolt(0.12f, 0);
                    }
                    vy[i] = -vy[i] * 0.34f;
                }
                vx[i] *= 0.6f;
                va[i] *= 0.5f;
            } else {
                vy[i] = 0;
                va[i] *= 1 - 9 * dt;
                vx[i] *= 1 - 6 * dt;
            }
            if ((flags[i] & LANDED) == 0) {
                flags[i] |= LANDED;
                down[i] = age;
            }
        }
        if ((flags[i] & LANDED) != 0) dx[i] -= speed * M.smooth(0.05f, 0.55f, age - down[i]) * dt; // 落了地的，就留在原地被甩开
        fade[i] = 1 - M.smooth(LIFE - 0.7f, LIFE - 0.1f, age);
    }

    private float molten() {
        return M.smooth(0.30f, 1.60f, age);
    }

    private void bit(int k, float x, float y, float u, float v, float size, float life, int c) {
        int i = nextBit;
        nextBit = (nextBit + 1) % BITS;
        bk[i] = k;
        bx[i] = x;
        by[i] = y;
        bu[i] = u;
        bv[i] = v;
        bs[i] = size;
        bt[i] = 0;
        bl[i] = life;
        bc[i] = c;
    }

    // ---------------------------------------------------------------- 画

    void draw(Gfx g, View v) {
        if (kind < 0 || !cooked) return;
        float lift = v.camY - camY0;
        g.save();
        // 死了的东西跟不上奔跑的人：整摊往后落，正好落到画面里看得全的地方
        g.translate(-260 * M.smooth(Math.min(0.3f, BREAK[kind]), BREAK[kind] + 1.6f, age), 0);
        under(g, lift);
        rim(g, lift);
        body(g, lift);
        over(g, v, lift);
        g.restore();
    }

    private final float[] at = new float[2];

    /** 第 t 个三角的第 j 个角眼下在哪儿 */
    private void where(int t, int j, float lift) {
        float x = xy[t * 6 + j * 2], y = xy[t * 6 + j * 2 + 1];
        if (kind == Titan.BELL) { // 瘫下去：每一竖条快慢不一样，淌得快的先坠到地上，边上摊开
            float m = molten(), high = Math.max(0, ground - y), run = 0.80f + 0.34f * M.noise(x * 0.016f + 3.7f) + 0.05f * M.noise(x * 0.055f + 9);
            float k = M.clamp(m * run, 0, 0.94f), sag = high / (ground - minY + 1);
            k *= 0.55f + 0.45f * M.smooth(0, 0.6f, sag + m * 0.7f);
            float side = (x - midX) / (0.5f * (maxX - minX) + 1);
            at[0] = midX + (x - midX) * (1 + 0.50f * m * (1 - 0.65f * sag)) + 14 * m * side * M.sin(age * 3 + y * 0.02f);
            at[1] = ground - high * (1 - k) + lift;
            return;
        }
        if (kind == Titan.SCARAB) { // 拧进去：离日头越近转得越快、收得越紧，整个身子拉成一条旋着的带子
            float r0 = M.hypot(x - sunX, y - sunY), far = M.clamp(r0 / (maxX - minX + 1), 0, 1), u = M.clamp((age - BREAK[kind] - 0.42f * far) / 0.86f, 0, 1), e = u * u * (3 - 2 * u);
            float r = r0 * (1 - e) * (1 - 0.35f * e), a = (float) Math.atan2(y - sunY, x - sunX) + 3.6f * e * e * (1.25f - 0.6f * far), shake = age < BREAK[kind] ? 3 * M.sin(age * 131 + y * 0.1f) : 0;
            at[0] = sunX + M.cos(a) * r + shake;
            at[1] = sunY + M.sin(a) * r * (1 - 0.12f * e) + lift;
            return;
        }
        int i = of[t];
        float px = x - cx[i], py = y - cy[i], a = ang[i];
        if (a != 0) {
            float c = M.cos(a), s = M.sin(a), qx = px * c - py * s;
            py = px * s + py * c;
            px = qx;
        }
        float shake = age < rel[i] && age < BREAK[kind] ? (kind == Titan.WORM ? 2.2f * M.smooth(0.7f, 1, age) : 3.4f * M.smooth(0, BREAK[kind], age)) : 0;
        at[0] = cx[i] + dx[i] + px + shake * M.sin(age * 131 + i * 5);
        at[1] = cy[i] + dy[i] + py + lift + shake * M.sin(age * 113 + i * 7);
    }

    /** 左上错开一点的亮边，和活着的时候一样 */
    private void rim(Gfx g, float lift) {
        boolean soft = kind == Titan.MOTH || kind == Titan.SCRIBE || kind == Titan.SCARAB;
        float k = 0.62f * (soft ? 1 - M.smooth(0, BREAK[kind], age) : 1) * (1 - M.smooth(LIFE - 0.55f, LIFE - 0.05f, age));
        if (k <= 0.02f) return;
        pour(g, lift, k, false);
    }

    private void body(Gfx g, float lift) {
        float w = Math.max(1, maxX - minX), h = Math.max(1, maxY - minY);
        ash[0] = game.time % 64;
        ash[1] = w;
        ash[2] = h;
        ash[3] = kind == Titan.SCRIBE ? faceX - minX : w / 2;
        ash[4] = kind == Titan.SCRIBE ? faceY - minY : h / 2;
        ash[5] = ash[6] = ash[7] = ash[8] = 0;
        ash[9] = -9;
        int hot = 0xFFFFF4D0, edge = 0xFFFF7A20;
        float coal = 0.12f, ember = 0.07f, lava = 0, frost = 0;
        switch (kind) {
            case Titan.MOTH:
                ash[7] = -1;
                ash[8] = 0.62f;
                ash[9] = front();
                hot = 0xFFFFF6D8;
                edge = 0xFF4AE0C4;
                break;
            case Titan.SCRIBE:
                ash[7] = 1;
                ash[8] = 0.70f;
                ash[9] = front();
                hot = 0xFF9CFFE4;
                edge = 0xFF0C2A28;
                coal = 0.26f;
                break;
            case Titan.DEMON:
                ash[6] = -1;
                ash[8] = 0.55f;
                ash[9] = front();
                hot = 0xFFFFF0FF;
                edge = 0xFFB458FF;
                break;
            case Titan.SCARAB:
                lava = 0.92f * M.smooth(0.25f, 1.25f, age);
                break;
            case Titan.BELL:
                lava = M.smooth(0.02f, 0.9f, age) * 1.0f;
                ash[5] = M.smooth(1.5f, 2.5f, age); // 凉下来，结一层黑皮
                break;
            case Titan.WORM:
                frost = M.smooth(0.02f, 0.92f, age);
                break;
            default:
                break;
        }
        set(10, hot);
        set(13, edge);
        ash[16] = coal;
        ash[17] = ember;
        ash[18] = lava;
        ash[19] = frost;
        pour(g, lift, 1 - (kind == Titan.SCARAB ? M.smooth(1.42f, 1.54f, age) : M.smooth(LIFE - 0.55f, LIFE - 0.05f, age)), true);
        if (kind == Titan.DEMON) { // 剑和面具不烧，盖在上头再画一遍
            ash[9] = -9;
            relics = true;
            pour(g, lift, 1, true);
            relics = false;
        }
    }

    private boolean relics;

    private void set(int at, int c) {
        ash[at] = (c >> 16 & 255) / 255f;
        ash[at + 1] = (c >> 8 & 255) / 255f;
        ash[at + 2] = (c & 255) / 255f;
    }

    private void pour(Gfx g, float lift, float k, boolean lit) {
        float w = Math.max(1, maxX - minX), h = Math.max(1, maxY - minY);
        int fill = 0;
        Tex now = null;
        boolean demon = kind == Titan.DEMON;
        for (int t = 0; t < n; t++) {
            int i = of[t];
            if (demon && kept[i] != relics && lit) continue;
            if (demon && !lit && (kept[i] ? age > rel[i] : age > 0.2f)) continue;
            float show = fade[i] * k;
            if (show <= 0.02f) continue;
            if (tex[t] != now || fill == BATCH) {
                flush(g, now, fill, lit);
                fill = 0;
                now = tex[t];
            }
            for (int j = 0; j < 3; j++) {
                where(t, j, lift);
                int o = fill * 6 + j * 2, c = col[t * 3 + j], a = (int) ((c >>> 24) * show);
                oxy[o] = at[0] - (lit ? 0 : 1.8f);
                oxy[o + 1] = at[1] - (lit ? 0 : 2.4f);
                ouv[o] = uv[t * 6 + j * 2];
                ouv[o + 1] = uv[t * 6 + j * 2 + 1];
                if (lit) {
                    int qx = (int) (255 * M.clamp((xy[t * 6 + j * 2] - minX) / w, 0, 1)), qy = (int) (255 * M.clamp((xy[t * 6 + j * 2 + 1] - minY) / h, 0, 1));
                    ocol[fill * 3 + j] = a << 24 | qx << 16 | qy << 8 | c >> 8 & 255;
                } else ocol[fill * 3 + j] = a << 24;
            }
            fill++;
        }
        flush(g, now, fill, lit);
    }

    private void flush(Gfx g, Tex t, int fill, boolean lit) {
        if (fill == 0 || t == null) return;
        if (lit) g.shaded(Paints.ASH, ash, game.as.noise, t, null, oxy, ouv, ocol, fill * 3, oidx, fill * 3, false);
        else g.tris(t, oxy, ouv, ocol, fill * 3, oidx, fill * 3, kind == Titan.BELL ? 0xFFA24A : kind == Titan.WORM ? 0xD8F0FF : 0xC8BCFF, false);
    }

    // ---------------------------------------------------------------- 身后

    private void under(Gfx g, float lift) {
        if (kind == Titan.SCARAB) {
            float eaten = M.smooth(0.5f, 1.35f, age), r = sunR * (1 + 0.75f * eaten) * (1 - M.smooth(1.42f, 1.56f, age));
            g.glow(sunX, sunY + lift, r * 3.4f, M.alpha(0xFFFF9A30, 0.35f * eaten), true);
            game.gear.sun(g, sunX, sunY + lift, r, -age * 7, 1, 0xFFFFFFFF);
        } else if (kind == Titan.BELL) { // 铁水摊开：一滩边缘化开的，当中亮、外头暗，凉了结黑皮
            float m = molten(), cool = M.smooth(1.5f, 2.6f, age), a = M.smooth(0.3f, 0.8f, age) * (1 - M.smooth(LIFE - 0.5f, LIFE, age));
            if (a <= 0.02f) return;
            float wide = (maxX - minX) * (0.34f + 0.42f * m), gy = ground + lift - 2;
            g.glow(midX, gy - 30, wide * 1.3f, M.alpha(0xFFFF6A14, 0.45f * a * (1 - cool)), true);
            Mesh mesh = game.mesh.begin(g);
            for (int ring = 2; ring >= 0; ring--) {
                float k = ring == 2 ? 1.12f : ring == 1 ? 0.96f : 0.66f;
                int c0 = M.alpha(M.mix(ring == 0 ? 0xFFFFD070 : 0xFFFF7A1C, ring == 0 ? 0xFF5A2A18 : 0xFF1C1214, cool), a), c1 = ring == 2 ? c0 & 0xFFFFFF : M.alpha(M.mix(ring == 0 ? 0xFFFF7A1C : 0xFFB03408, 0xFF160E10, cool), a);
                float px = 0, py = 0;
                for (int i = 0; i <= 48; i++) {
                    float an = i * M.TAU / 48, lump = (0.86f + 0.26f * M.noise(3 + 2.2f * M.cos(an)) * 1 + 0.10f * M.sin(an * 5 + 1)) * k, x = midX + M.cos(an) * wide * lump, y = gy + M.sin(an) * 22 * lump;
                    if (i > 0) mesh.quad(midX, gy, midX, gy, x, y, px, py, c0, c0, c1, c1);
                    px = x;
                    py = y;
                }
            }
            mesh.end();
        } else if (kind == Titan.DEMON || kind == Titan.MOTH) { // 烧的时候身后映着一团光
            float k = burned(), a = M.sin(M.PI * M.clamp(k, 0, 1));
            g.glow(midX, midY + lift, (maxY - minY) * 0.8f, M.alpha(kind == Titan.MOTH ? 0xFF5AE0C4 : 0xFFA050FF, 0.30f * a), true);
        }
    }

    // ---------------------------------------------------------------- 身前

    private void over(Gfx g, View v, float lift) {
        Gear gear = game.gear;
        if (kind == Titan.RING) for (int i = 0; i < 3; i++) {
            if (age > 0.05f * i) gear.blade(g, cutX[i], cutY[i] + lift, (float) Math.atan2(-nx[i], ny[i]), 620, 30, (age - 0.05f * i) * 2.4f, 0xFF9A78FF, 0xFFF4ECFF);
        } else gear.blade(g, midX, midY + lift, -0.38f, 700, 34, age * 2.6f, kind == Titan.WORM ? 0xFF6AB8FF : 0xFF9A5CFF, 0xFFFFF4E8);
        if (kind == Titan.PUPPETEER) strings(g, lift);
        if (kind == Titan.SHIP && age < 0.85f) arcs(g, lift);
        if (kind == Titan.SHIP) for (int k = 0; k < 3; k++) for (int j = 0; j < 4; j++) { // 火顺着断口往上舔，跟着那一截船身走
            int sec = k + j % 2, i = 0;
            while (i < pieces && (key[i] & 3) != sec) i++;
            if (i >= pieces) continue;
            float a = M.smooth(rel[i], rel[i] + 0.25f, age) * (1 - M.smooth(1.7f, 2.4f, age)), wy = M.lerp(minY + 0.35f * (maxY - minY), maxY - 0.12f * (maxY - minY), (j + 0.5f * M.hash(k * 5 + j)) / 3.5f), px = seam(k, wy) - cx[i], py = wy - cy[i], c = M.cos(ang[i]), s = M.sin(ang[i]);
            float fy = cy[i] + dy[i] + px * s + py * c;
            a *= M.smooth(ground + 14, ground - 26, fy); // 沉到路面底下的那几朵就灭了
            if (a > 0.03f) game.lords.flame(g, cx[i] + dx[i] + px * c - py * s, fy + lift, 15 + 13 * M.hash(k * 7 + j * 3), age * (1 + 0.3f * M.hash(j)) + k * 3 + j * 2, j % 2 == 0 ? 0xFFFF6A1C : 0xFFFF9434, a, -1);
        }
        if (kind == Titan.WYRM) { // 骨头散了，魂火从头骨里脱出来，往上飘
            float u = M.smooth(0.75f, 2.4f, age), a = M.smooth(0.55f, 0.85f, age) * (1 - M.smooth(1.9f, 2.5f, age));
            if (a > 0.02f) game.lords.flame(g, minX + 110 + 40 * M.sin(age * 3.2f), midY - 20 - 250 * u + lift, 34 * (1 - 0.35f * u), age, 0xFF5AF0D0, a, 0.3f);
        }
        if (kind == Titan.WORM) crack(g, lift);
        if (kind == Titan.SCARAB && age > 1.45f) pillar(g, lift);
        if (kind == Titan.SCRIBE) mirror(g, faceX, faceY + lift);
        flock(g, lift);
        if (kind == Titan.SCRIBE) seal(g, lift);
        bits(g, lift);
    }

    /** 冻透了以后从肚子当中往外裂 */
    private void crack(Gfx g, float lift) {
        float grow = M.smooth(0.70f, 1.0f, age), a = 1 - M.smooth(BREAK[kind], BREAK[kind] + 0.07f, age);
        if (grow <= 0.01f || a <= 0.02f) return;
        float ox = midX, oy = M.lerp(midY, maxY, 0.2f), reach = grow * (maxY - minY);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < lines; i++) {
            float d = M.hypot(lx[i * 4] - ox, lx[i * 4 + 1] - oy);
            if (d > reach) continue;
            float w = 0.8f + 1.5f * M.smooth(reach, reach - 90, d);
            m.line(lx[i * 4], lx[i * 4 + 1] + lift, lx[i * 4 + 2], lx[i * 4 + 3] + lift, w, M.alpha(0xFFE8FAFF, 0.85f * a));
        }
        m.end();
        g.lumen(false);
        g.glow(ox, oy + lift, 240 * grow, M.alpha(0xFFBCE8FF, 0.20f * a * grow), true);
    }

    /** 飞出去的那一群，用的是它自己身上的画 */
    private void flock(Gfx g, float lift) {
        if (flown == 0) return;
        boolean moth = kind == Titan.MOTH, page = kind == Titan.SCRIBE;
        Puppet d = game.puppet.begin(g, moth ? Puppet.MOTH : page ? Puppet.SCRIBE : Puppet.DEMON, 0, 0, 1);
        d.outline = moth ? 1.2f : 0;
        for (int i = 0; i < flown; i++) {
            float t = age - ft[i], a = M.smooth(0, 0.10f, t) * (1 - M.smooth(moth ? 0.95f : 1.3f, moth ? 1.5f : 2.0f, t)) * (1 - M.smooth(LIFE - 0.4f, LIFE - 0.02f, age));
            if (a <= 0.02f) continue;
            d.push();
            if (moth) {
                float flap = Math.abs(M.cos(t * 17 + fp[i])), k = 8.5f * fk[i] * (0.4f + 0.6f * M.smooth(0, 0.3f, t));
                d.at(fx[i], -(fy[i] + lift), 0.35f * M.sin(t * 4 + fp[i]) + 0.2f, k, k);
                for (int s = -1; s <= 1; s += 2) {
                    d.push();
                    d.at(0, 0, 0, s * (0.22f + 0.78f * flap), 1);
                    d.put(PuppetArt.M_HIND, 1, a);
                    d.put(PuppetArt.M_FORE, 1, a);
                    d.pop();
                }
            } else if (page) {
                float flip = M.cos(t * (6 + 3 * M.hash(i)) + fp[i]), k = 25 * fk[i];
                d.at(fx[i], -(fy[i] + lift), 0.6f * M.sin(t * 3 + fp[i]) + t * (M.hash(i * 3) - 0.5f) * 5, k * (Math.abs(flip) < 0.1f ? 0.1f : flip), k);
                d.at(0, -0.6f, 0);
                d.put(ChiefArt.S_PAGE, flip > 0 ? 1 : 0.72f, a);
            } else {
                float sway = M.cos(t * 2.6f + fp[i]);
                d.at(fx[i], -(fy[i] + lift), 0.75f * sway + (M.hash(i) - 0.5f), 38 * fk[i], 38 * fk[i] * (0.55f + 0.45f * Math.abs(M.sin(t * 1.7f + fp[i]))));
                d.put(i % 2 == 0 ? LordArt.M_PLUME1 : LordArt.M_PLUME0, 1, a);
            }
            d.pop();
        }
        d.end();
    }

    /** 偶师身上的提线：一根根崩断，断头往上弹回去 */
    private void strings(Gfx g, float lift) {
        Mesh m = game.mesh.begin(g);
        int tied = 0;
        for (int i = 0; i < pieces; i++) {
            if (half[i] < 22 || tied >= 14) continue;
            tied++;
            float u = age - rel[i], top = -60, px = cx[i] + (u < 0 ? dx[i] : 0), py = cy[i] - half[i] * 0.4f + lift + (u < 0 ? dy[i] : 0);
            float x1 = cx[i] + (px - cx[i]) * 0.2f + (M.hash(i * 3) - 0.5f) * 90;
            if (u < 0) {
                m.line(px, py, x1, top, 1.8f, M.alpha(0xFFF0E4FF, 0.75f * M.smooth(0, 0.12f, age)));
                continue;
            }
            if (u > 0.4f) continue;
            float back = 1 - (1 - u / 0.4f) * (1 - u / 0.4f), ey = M.lerp(py, top, back), ex = M.lerp(px, x1, back);
            float curl = 34 * (1 - back) * M.sin(u * 40 + i);
            m.bend(x1, top, (x1 + ex) / 2 + curl, (top + ey) / 2, ex, ey, 1.6f, 1.0f, M.alpha(0xFFF0E4FF, 0.8f * (1 - back)));
        }
        m.end();
        for (int i = 0, k = 0; i < pieces; i++) { // 崩断的那一下，线头上一点亮
            if (half[i] < 22 || k++ >= 14) continue;
            float u = age - rel[i];
            if (u > 0 && u < 0.14f) g.glow(cx[i], cy[i] - half[i] * 0.4f + lift, 30, M.alpha(0xFFFFFFFF, 1 - u / 0.14f), true);
        }
    }

    /** 渡雷号断开的头一会儿，几截之间还连着电 */
    private void arcs(Gfx g, float lift) {
        float a = 1 - M.smooth(0.5f, 0.85f, age);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < pieces; i++) for (int j = i + 1; j < pieces; j++) {
            if (Math.abs(key[i] - key[j]) != 1) continue;
            float x0 = cx[i] + dx[i], y0 = cy[i] + dy[i] + lift, x1 = cx[j] + dx[j], y1 = cy[j] + dy[j] + lift, px = x0, py = y0;
            int beat = (int) (age * 30);
            for (int k = 1; k <= 8; k++) {
                float u = k / 8f, qx = M.lerp(x0, x1, u) + (k < 8 ? 44 * (M.hash(beat * 17 + k * 5 + i) - 0.5f) : 0), qy = M.lerp(y0, y1, u) + (k < 8 ? 70 * (M.hash(beat * 23 + k * 7 + j) - 0.5f) : 0);
                m.line(px, py, qx, qy, 9, M.alpha(0xFF4AD8FF, 0.45f * a));
                m.line(px, py, qx, qy, 2.4f, M.alpha(0xFFFFFFFF, a));
                px = qx;
                py = qy;
            }
        }
        m.end();
        g.lumen(false);
    }

    /** 日头吞完了甲皇，拔成一道冲天的光柱再收细 */
    private void pillar(Gfx g, float lift) {
        float u = age - 1.45f, a = M.smooth(0, 0.1f, u) * (1 - M.smooth(0.3f, 0.95f, u)), wide = 120 * M.smooth(0, 0.1f, u) * (1 - 0.92f * M.smooth(0.12f, 0.9f, u));
        if (a <= 0.02f) return;
        float x = sunX, y = sunY + lift;
        g.glow(x, y, 300 * a, M.alpha(0xFFFFB040, 0.8f * a), true);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 3; i++) {
            float w = wide * (i == 0 ? 1.5f : i == 1 ? 0.7f : 0.22f);
            int c = M.alpha(i == 0 ? 0xFFFF8A20 : i == 1 ? 0xFFFFD070 : 0xFFFFFFFF, a * (i == 0 ? 0.55f : 0.9f)), z = c & 0xFFFFFF;
            for (int s = -1; s <= 1; s += 2) { // 中间亮，往两边化开
                m.quad(x, y, x + s * w, y, x + s * w * 0.4f, y - 900, x, y - 900, c, z, z, z);
                m.quad(x, y, x + s * w, y, x + s * w * 0.2f, y + 240, x, y + 240, c, z, z, z);
            }
        }
        m.line(x - 460 * a, y, x, y, 0.4f, 3 + 7 * a, 0x00FFF0C0, M.alpha(0xFFFFF0C0, a));
        m.line(x, y, x + 460 * a, y, 3 + 7 * a, 0.4f, M.alpha(0xFFFFF0C0, a), 0x00FFF0C0);
        m.end();
        g.lumen(false);
    }

    /** 书吏先碎的是面上那面镜子：青光从裂缝里透出来，镜片往外崩 */
    private void mirror(Gfx g, float fx, float fy) {
        float a = M.smooth(0, 0.12f, age) * (1 - M.smooth(0.55f, 1.0f, age));
        if (a <= 0.02f) return;
        g.glow(fx, fy, 26, M.alpha(0xFFE8FFF6, a), true);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 9; i++) { // 透出来的几道光
            float an = M.hash(i * 3 + 1) * M.TAU + 0.22f * age, len = (90 + 190 * M.hash(i + 21)) * M.smooth(0.02f * i, 0.5f + 0.02f * i, age), wide = 0.02f + 0.035f * M.hash(i * 7);
            m.tri(fx, fy, fx + M.cos(an - wide) * len, fy + M.sin(an - wide) * len, fx + M.cos(an + wide) * len, fy + M.sin(an + wide) * len, M.alpha(0xFFB8FFE8, 0.5f * a));
        }
        for (int i = 0; i < 16; i++) { // 镜片
            float an = M.hash(i * 5 + 2) * M.TAU, out = (60 + 240 * M.hash(i * 9)) * age, px = fx + M.cos(an) * out, py = fy + M.sin(an) * out * 0.8f + 260 * age * age;
            float turn = age * (5 + 6 * M.hash(i)) + i, k = 5 + 10 * M.hash(i * 11), flip = M.cos(turn * 1.6f);
            m.tri(px + M.cos(turn) * k, py + M.sin(turn) * k, px + M.cos(turn + 2.3f) * k * flip, py + M.sin(turn + 2.3f) * k * flip, px + M.cos(turn - 2.1f) * k * 0.7f, py + M.sin(turn - 2.1f) * k * 0.7f, M.alpha(flip > 0.4f ? 0xFFE8FFF6 : 0xFF8ADCC4, a));
        }
        m.end();
        g.lumen(false);
    }

    /** 落款：书页散尽，一方朱印按下来 */
    private void seal(Gfx g, float lift) {
        float press = M.smooth(1.45f, 1.58f, age);
        if (press <= 0) return;
        float k = 2.3f - 1.0f * press, a = press * (1 - M.smooth(LIFE - 0.5f, LIFE - 0.05f, age)), px = midX, py = midY + lift;
        Mesh m = game.mesh.begin(g);
        m.push();
        m.at(px, py, -0.06f, k, k);
        int red = M.alpha(0xFFC8301E, a), pale = M.alpha(0xFFFFE8D8, a);
        m.quad(-31, -32, 32, -31, 31, 32, -32, 31, red);
        for (int s = -1; s <= 1; s += 2) m.line(-23, s * 23, 23, s * 23, 2.6f, pale);
        for (int s = -1; s <= 1; s += 2) m.line(s * 23, -23, s * 23, 23, 2.6f, pale);
        m.pop();
        m.end();
        g.text("影", px, py + 15 * k, 40 * k, pale, Gfx.CENTER);
    }

    private void bits(Gfx g, float lift) {
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i]) continue;
            int k = bk[i];
            float u = bt[i] / bl[i], a = 1 - u * u, x = bx[i], y = by[i] + lift, s = bs[i];
            if (k == DUST || k == SMOKE) m.haze(x, y, s * (0.6f + 1.2f * u), s * (0.45f + 0.8f * u), M.alpha(bc[i], 0.6f * a * M.smooth(0, 0.15f, u)));
            else if (k == SHARD) {
                float turn = bt[i] * 11 + i;
                m.tri(x + M.cos(turn) * s, y + M.sin(turn) * s, x + M.cos(turn + 2.3f) * s * 0.8f, y + M.sin(turn + 2.3f) * s * 0.8f, x + M.cos(turn - 2.0f) * s * 0.6f, y + M.sin(turn - 2.0f) * s * 0.6f, M.alpha(bc[i], a));
            }
        }
        m.end();
        g.lumen(true);
        m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < BITS; i++) {
            if (bt[i] >= bl[i]) continue;
            int k = bk[i];
            float u = bt[i] / bl[i], a = 1 - u * u, x = bx[i], y = by[i] + lift, s = bs[i];
            if (k == SPARK || k == DROP) m.line(x - bu[i] * 0.03f, y - bv[i] * 0.03f, x, y, 0.6f, s * a, bc[i] & 0xFFFFFF, M.alpha(bc[i], a));
            else if (k == EMBER) { // 菱形的火星
                m.quad(x, y - s * 1.6f, x + s * 0.7f, y, x, y + s * 1.6f, x - s * 0.7f, y, M.alpha(bc[i], a));
                m.haze(x, y, s * 3, s * 3, M.alpha(bc[i], 0.3f * a));
            }
        }
        m.end();
        g.lumen(false);
    }
}
