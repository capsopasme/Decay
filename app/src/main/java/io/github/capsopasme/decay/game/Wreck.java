package io.github.capsopasme.decay.game;

/**
 * 首领的死相。倒下的那一瞬，把它身上画出来的每一片三角原样拓下来，再按各自的死法处置：
 * 月蛾从翅尖起化作一群飞蛾；骸一节节散架；天环挨了三刀错开；甲皇被自己推的日头吞进去；
 * 熔钟烧红了瘫成一摊铁水；偶师的提线一根根崩断；渡雷号断成几截坠下来；书吏整个化成书页飞走。
 * 坐标是拓下来那一刻画面上的逻辑坐标；镜头上下挪了跟着挪。一个圆环都不用。
 */
final class Wreck {
    static final float LIFE = 3.0f;
    private static final int RAW = 5000, TRIS = 16000, PIECES = 1600, BITS = 420, BATCH = 400;
    private static final int LANDED = 1, MASK = 2, GONE = 4;
    /** 每一位：僵住多久才散开、三角最长多长 */
    private static final float[] BREAK = {0.16f, 0.22f, 0.30f, 0.26f, 0.22f, 0.20f, 0.24f, 0.20f},
            EDGE = {26, 64, 64, 36, 40, 34, 24, 30};

    private final Skim game;
    int kind = -1;
    float age;
    /** 等画面那边把样子拓下来 */
    boolean want;
    private boolean cooked;

    // 拓下来的原样
    private final float[] rxy = new float[RAW * 6], ruv = new float[RAW * 6];
    private final int[] rcol = new int[RAW * 3], rgroup = new int[RAW], rtag = new int[RAW];
    private final Tex[] rtex = new Tex[RAW];
    private final int[] markAt = new int[256], markTag = new int[256];
    private int raw, marks, group, tag;

    // 切碎之后
    private final float[] xy = new float[TRIS * 6], uv = new float[TRIS * 6];
    private final int[] col = new int[TRIS * 3], of = new int[TRIS];
    private final Tex[] tex = new Tex[TRIS];
    private int n;

    // 碎块
    private final float[] cx = new float[PIECES], cy = new float[PIECES], dx = new float[PIECES], dy = new float[PIECES], vx = new float[PIECES], vy = new float[PIECES],
            ang = new float[PIECES], va = new float[PIECES], kx = new float[PIECES], ky = new float[PIECES], fade = new float[PIECES], heat = new float[PIECES],
            half = new float[PIECES], rel = new float[PIECES], ph = new float[PIECES], down = new float[PIECES], mass = new float[PIECES];
    private final int[] flags = new int[PIECES], key = new int[PIECES];
    private int pieces;

    // 碎屑
    private static final int SPARK = 0, DUST = 1, EMBER = 2, SHARD = 3, SMOKE = 4, DROP = 5;
    private final float[] bx = new float[BITS], by = new float[BITS], bu = new float[BITS], bv = new float[BITS], bs = new float[BITS], bt = new float[BITS], bl = new float[BITS];
    private final int[] bk = new int[BITS], bc = new int[BITS];
    private int nextBit;

    /** 拓的那一刻：镜头高度、脚下地面、整个身子的框和中心；日头、面具的位置 */
    private float camY0, ground, minX, maxX, minY, maxY, midX, midY, sunX, sunY, sunR, faceX, faceY;
    private final float[] cutX = new float[3], cutY = new float[3], nx = new float[3], ny = new float[3];
    private final Rng rng = new Rng(77);

    // 批量画
    private final float[] oxy = new float[BATCH * 6], ouv = new float[BATCH * 6];
    private final int[] ocol = new int[BATCH * 3];
    private final short[] oidx = new short[BATCH * 3];

    Wreck(Skim game) {
        this.game = game;
        for (int i = 0; i < oidx.length; i++) oidx[i] = (short) i;
    }

    void clear() {
        kind = -1;
        want = cooked = false;
        raw = n = pieces = marks = 0;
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

    private final float[] tri = new float[12 * 64], poly = new float[4 * 16], keep = new float[4 * 16];

    /** 拓完了：切碎、分块、各给各的去处 */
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
        // 切线
        if (kind == Titan.RING) {
            float[] turn = {-0.42f, 0.70f, 1.72f};
            float[] ox = {-30, 26, 8}, oy = {44, -34, 6};
            for (int i = 0; i < 3; i++) {
                cutX[i] = midX + ox[i];
                cutY[i] = midY + oy[i];
                nx[i] = -M.sin(turn[i]);
                ny[i] = M.cos(turn[i]);
            }
        } else if (kind == Titan.SHIP) {
            float[] at = {0.27f, 0.52f, 0.76f}, lean = {0.24f, -0.20f, 0.16f};
            for (int i = 0; i < 3; i++) {
                cutX[i] = M.lerp(minX, maxX, at[i]);
                cutY[i] = midY;
                nx[i] = M.cos(lean[i]);
                ny[i] = M.sin(lean[i]);
            }
        }
        boolean cut = kind == Titan.RING; // 只有天环是刀切的，断口要齐
        float edge = EDGE[kind];
        for (int i = 0; i < raw; i++) {
            if (cut) slice(i, edge);
            else {
                for (int j = 0; j < 3; j++) put6(tri, 0, j, rxy[i * 6 + j * 2], rxy[i * 6 + j * 2 + 1], ruv[i * 6 + j * 2], ruv[i * 6 + j * 2 + 1], rcol[i * 3 + j]);
                split(i, edge, 0);
            }
        }
        assign();
        launch();
        cooked = true;
    }

    private static void put6(float[] s, int o, int j, float x, float y, float u, float v, int c) {
        s[o + j * 4] = x;
        s[o + j * 4 + 1] = y;
        s[o + j * 4 + 2] = u;
        s[o + j * 4 + 3] = v;
        cs[o / 4 + j] = c;
    }

    private static final int[] cs = new int[3 * 64];

    /** 把 tri[o..] 里的三角最长那条边对半劈，直到够碎 */
    private void split(int src, float edge, int depth) {
        int o = depth * 12;
        int best = 0;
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
            emit(src, o);
            return;
        }
        int a = best, b = (best + 1) % 3, c = (best + 2) % 3;
        float mx = (tri[o + a * 4] + tri[o + b * 4]) / 2, my = (tri[o + a * 4 + 1] + tri[o + b * 4 + 1]) / 2, mu = (tri[o + a * 4 + 2] + tri[o + b * 4 + 2]) / 2, mv = (tri[o + a * 4 + 3] + tri[o + b * 4 + 3]) / 2;
        int mc = M.mix(cs[depth * 3 + a], cs[depth * 3 + b], 0.5f);
        int next = o + 12;
        for (int half = 0; half < 2; half++) {
            copy(o, next, half == 0 ? a : b, 0);
            put6(tri, next, 1, mx, my, mu, mv, mc);
            copy(o, next, c, 2);
            split(src, edge, depth + 1);
        }
    }

    private void copy(int from, int to, int a, int b) {
        System.arraycopy(tri, from + a * 4, tri, to + b * 4, 4);
        cs[to / 4 + b] = cs[from / 4 + a];
    }

    private void emit(int src, int o) {
        if (n >= TRIS) return;
        for (int j = 0; j < 3; j++) {
            xy[n * 6 + j * 2] = tri[o + j * 4];
            xy[n * 6 + j * 2 + 1] = tri[o + j * 4 + 1];
            uv[n * 6 + j * 2] = tri[o + j * 4 + 2];
            uv[n * 6 + j * 2 + 1] = tri[o + j * 4 + 3];
            col[n * 3 + j] = cs[o / 4 + j];
        }
        tex[n] = rtex[src];
        of[n] = src;
        n++;
    }

    private final float[][] cutPoly = new float[16][4 * 12];
    private final int[][] cutCol = new int[16][12];
    private final int[] cutLen = new int[16], cutSide = new int[16];

    /** 沿三条切线把第 i 个三角剪开，每一小块记着自己在哪几条线的哪一边 */
    private void slice(int i, float edge) {
        int count = 1;
        cutLen[0] = 3;
        cutSide[0] = 0;
        for (int j = 0; j < 3; j++) {
            cutPoly[0][j * 4] = rxy[i * 6 + j * 2];
            cutPoly[0][j * 4 + 1] = rxy[i * 6 + j * 2 + 1];
            cutPoly[0][j * 4 + 2] = ruv[i * 6 + j * 2];
            cutPoly[0][j * 4 + 3] = ruv[i * 6 + j * 2 + 1];
            cutCol[0][j] = rcol[i * 3 + j];
        }
        for (int line = 0; line < 3; line++) {
            int now = count;
            for (int k = 0; k < now && count < 16; k++) {
                int len = cutLen[k];
                float[] p = cutPoly[k];
                boolean plus = false, minus = false;
                for (int j = 0; j < len; j++) {
                    float d = (p[j * 4] - cutX[line]) * nx[line] + (p[j * 4 + 1] - cutY[line]) * ny[line];
                    if (d > 0.01f) plus = true;
                    else if (d < -0.01f) minus = true;
                }
                if (!(plus && minus)) {
                    if (plus) cutSide[k] |= 1 << line;
                    continue;
                }
                int other = count++;
                int a = clip(p, cutCol[k], len, line, 1, cutPoly[other], cutCol[other]);
                int b = clip(p, cutCol[k], len, line, -1, keep, keepCol);
                System.arraycopy(keep, 0, p, 0, b * 4);
                System.arraycopy(keepCol, 0, cutCol[k], 0, b);
                cutLen[k] = b;
                cutLen[other] = a;
                cutSide[other] = cutSide[k] | 1 << line;
            }
        }
        for (int k = 0; k < count; k++) for (int j = 1; j + 1 < cutLen[k]; j++) {
            float[] p = cutPoly[k];
            put6(tri, 0, 0, p[0], p[1], p[2], p[3], cutCol[k][0]);
            put6(tri, 0, 1, p[j * 4], p[j * 4 + 1], p[j * 4 + 2], p[j * 4 + 3], cutCol[k][j]);
            put6(tri, 0, 2, p[j * 4 + 4], p[j * 4 + 5], p[j * 4 + 6], p[j * 4 + 7], cutCol[k][j + 1]);
            int before = n;
            split(i, edge, 0);
            for (int t = before; t < n; t++) of[t] = -1 - cutSide[k]; // 先记下在哪一块
        }
    }

    private final int[] keepCol = new int[12];

    private int clip(float[] p, int[] c, int len, int line, int sign, float[] out, int[] outCol) {
        int m = 0;
        for (int j = 0; j < len; j++) {
            int k = (j + 1) % len;
            float da = sign * ((p[j * 4] - cutX[line]) * nx[line] + (p[j * 4 + 1] - cutY[line]) * ny[line]), db = sign * ((p[k * 4] - cutX[line]) * nx[line] + (p[k * 4 + 1] - cutY[line]) * ny[line]);
            if (da >= 0 && m < 12) {
                System.arraycopy(p, j * 4, out, m * 4, 4);
                outCol[m++] = c[j];
            }
            if (da * db < 0 && m < 12) {
                float u = da / (da - db);
                for (int q = 0; q < 4; q++) out[m * 4 + q] = M.lerp(p[j * 4 + q], p[k * 4 + q], u);
                outCol[m++] = M.mix(c[j], c[k], u);
            }
        }
        return m;
    }

    /** 分块：谁和谁算一块 */
    private void assign() {
        pieces = 0;
        int seeds = 34;
        float[] px = new float[seeds], py = new float[seeds];
        for (int i = 0; i < seeds; i++) { // 甲皇的裂片：在身子里均匀撒点
            float a = i * 2.399963f, r = (float) Math.sqrt((i + 0.5f) / seeds);
            px[i] = midX + M.cos(a) * r * (maxX - minX) * 0.52f;
            py[i] = midY + M.sin(a) * r * (maxY - minY) * 0.52f;
        }
        for (int t = 0; t < n; t++) {
            float x = (xy[t * 6] + xy[t * 6 + 2] + xy[t * 6 + 4]) / 3, y = (xy[t * 6 + 1] + xy[t * 6 + 3] + xy[t * 6 + 5]) / 3;
            int id, mark = 0;
            switch (kind) {
                case Titan.MOTH:
                    id = cell(x, y, 24);
                    break;
                case Titan.WYRM:
                    id = rgroup[of[t]] * 4096 + cell(x, y, 92) % 4096;
                    break;
                case Titan.RING:
                    id = -1 - of[t];
                    break;
                case Titan.SHIP: { // 船是断开的：茬口参差，越往下越往一边斜
                    id = 0;
                    for (int k = 0; k < 3; k++) if (x > cutX[k] - ny[k] / nx[k] * (y - midY) + jag(y, k)) id++;
                    break;
                }
                case Titan.SCARAB: {
                    float best = 1e18f;
                    id = 0;
                    for (int i = 0; i < seeds; i++) {
                        float d = (x - px[i]) * (x - px[i]) + (y - py[i]) * (y - py[i]);
                        if (d < best) {
                            best = d;
                            id = i;
                        }
                    }
                    break;
                }
                case Titan.PUPPETEER: {
                    int part = rtag[of[t]];
                    if (part == ChiefArt.P_CRY || part == ChiefArt.P_SMILE) {
                        id = 1 << 24 | cell(x, y, 30);
                        mark = MASK;
                    } else id = rgroup[of[t]] * 4096 + cell(x, y, 110) % 4096;
                    break;
                }
                case Titan.SCRIBE:
                    id = cell(x, y, 46);
                    break;
                default:
                    id = 0; // 熔钟：整个一摊，不分块
            }
            of[t] = piece(id, mark);
        }
        // 每块的中心和大小
        for (int i = 0; i < pieces; i++) cx[i] = cy[i] = mass[i] = half[i] = 0;
        for (int t = 0; t < n; t++) {
            float ax = xy[t * 6], ay = xy[t * 6 + 1];
            float area = Math.abs((xy[t * 6 + 2] - ax) * (xy[t * 6 + 5] - ay) - (xy[t * 6 + 4] - ax) * (xy[t * 6 + 3] - ay)) + 1;
            int p = of[t];
            cx[p] += (ax + xy[t * 6 + 2] + xy[t * 6 + 4]) / 3 * area;
            cy[p] += (ay + xy[t * 6 + 3] + xy[t * 6 + 5]) / 3 * area;
            mass[p] += area;
        }
        for (int i = 0; i < pieces; i++) {
            cx[i] /= mass[i];
            cy[i] /= mass[i];
        }
        for (int t = 0; t < n; t++) for (int j = 0; j < 3; j++) {
            if ((col[t * 3 + j] >>> 24) < 40) continue;
            int p = of[t];
            half[p] = Math.max(half[p], Math.min(120, M.hypot(xy[t * 6 + j * 2] - cx[p], xy[t * 6 + j * 2 + 1] - cy[p])));
        }
    }

    private static float jag(float y, int k) {
        return 62 * (M.noise(y * 0.035f + k * 17.3f) - 0.5f) + 30 * (M.noise(y * 0.13f + k * 5.1f) - 0.5f);
    }

    private static int cell(float x, float y, float size) {
        return ((int) Math.floor(x / size) + 512) * 1024 + ((int) Math.floor(y / size) + 512);
    }

    private int piece(int id, int mark) {
        for (int i = pieces - 1; i >= 0; i--) if (key[i] == id) return i;
        if (pieces >= PIECES) return pieces - 1;
        key[pieces] = id;
        flags[pieces] = mark;
        return pieces++;
    }

    /** 各块怎么走、什么时候走 */
    private void launch() {
        float brk = BREAK[kind], w = Math.max(1, maxX - minX), h = Math.max(1, maxY - minY), far = M.hypot(w, h) / 2;
        for (int i = 0; i < pieces; i++) {
            float a = M.hash(i * 7 + 3), b = M.hash(i * 13 + 5), c = M.hash(i * 17 + 11);
            dx[i] = dy[i] = vx[i] = vy[i] = ang[i] = va[i] = heat[i] = down[i] = 0;
            kx[i] = ky[i] = fade[i] = 1;
            ph[i] = a * M.TAU;
            float out = M.hypot(cx[i] - midX, cy[i] - midY) / far;
            switch (kind) {
                case Titan.MOTH: // 翅尖先碎
                    rel[i] = brk + M.clamp(1 - out * 1.15f, 0, 1) * 1.05f + 0.22f * b;
                    vx[i] = (a - 0.5f) * 150 + (cx[i] - midX) * 0.25f;
                    vy[i] = -(60 + 210 * c);
                    break;
                case Titan.WYRM: // 从尾巴散到头
                    rel[i] = brk + (maxX - cx[i]) / w * 0.62f + 0.08f * b;
                    vx[i] = (a - 0.5f) * 240 + 40;
                    vy[i] = -(40 + 220 * c);
                    va[i] = (b - 0.5f) * 7;
                    break;
                case Titan.RING: {
                    int side = key[i];
                    float sx = 0, sy = 0;
                    for (int k = 0; k < 3; k++) {
                        float s = (side & 1 << k) != 0 ? 1 : -1;
                        sx += nx[k] * s;
                        sy += ny[k] * s;
                    }
                    float l = M.hypot(sx, sy) + 0.01f;
                    rel[i] = brk;
                    vx[i] = sx / l * (110 + 60 * a);
                    vy[i] = sy / l * (110 + 60 * a) - 60;
                    va[i] = (b - 0.5f) * 2.6f;
                    break;
                }
                case Titan.SCARAB: // 离日头近的先进去
                    rel[i] = brk + M.clamp(M.hypot(cx[i] - sunX, cy[i] - sunY) / (w + 1), 0, 1) * 0.72f + 0.06f * b;
                    va[i] = (a - 0.5f) * 6 + 3;
                    break;
                case Titan.PUPPETEER:
                    if ((flags[i] & MASK) != 0) {
                        rel[i] = brk + 0.95f;
                        vy[i] = -40;
                    } else {
                        rel[i] = brk + 0.75f * M.hash(key[i] / 4096 * 31 + 7);
                        vx[i] = (a - 0.5f) * 160;
                        vy[i] = -(30 + 90 * c);
                        va[i] = (b - 0.5f) * 5;
                    }
                    break;
                case Titan.SHIP: {
                    int sec = key[i];
                    float[] when = {0.12f, 0, 0.24f, 0.06f}, spin = {-0.34f, 0.20f, -0.14f, 0.40f}, push = {-90, -24, 34, 100}, kick = {-60, 20, -110, -30};
                    rel[i] = brk + when[sec & 3];
                    va[i] = spin[sec & 3];
                    vx[i] = push[sec & 3];
                    vy[i] = kick[sec & 3];
                    half[i] = Math.min(half[i], h * 0.36f);
                    break;
                }
                case Titan.SCRIBE: // 从面上那面镜子往外翻成书页
                    rel[i] = brk + M.clamp(M.hypot(cx[i] - faceX, cy[i] - faceY) / (far * 1.5f), 0, 1) * 0.80f + 0.14f * b;
                    vx[i] = -(40 + 380 * a) + (cx[i] - midX) * 0.6f;
                    vy[i] = -(70 + 300 * c) + (cy[i] - midY) * 0.3f;
                    va[i] = (b - 0.5f) * 9;
                    break;
                default:
                    rel[i] = brk;
            }
        }
    }

    // ---------------------------------------------------------------- 走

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
        switch (kind) {
            case Titan.MOTH:
                for (int i = 0; i < pieces; i++) {
                    float u = age - rel[i];
                    if (u <= 0) continue;
                    dx[i] = vx[i] * u + M.sin(u * 7 + ph[i]) * 24 * M.clamp(u * 2, 0, 1) - 60 * u * u;
                    dy[i] = vy[i] * u - 110 * u * u;
                    kx[i] = 0.25f + 0.75f * Math.abs(M.cos(u * 17 + ph[i])); // 扑翅
                    ky[i] = 1 - 0.55f * M.smooth(0.1f, 1.1f, u);
                    ang[i] = 0.7f * M.sin(u * 5 + ph[i]);
                    fade[i] = 1 - M.smooth(0.55f, 1.15f, u);
                    heat[i] = M.smooth(0, 0.3f, u);
                    if (u < dt * 1.5f && i % 5 == 0) bit(EMBER, cx[i], cy[i], vx[i] * 0.6f, vy[i] * 0.8f, 3 + 3 * M.hash(i), 0.9f, i % 2 == 0 ? 0xFFFFD890 : 0xFF9CF4E0);
                }
                break;
            case Titan.WYRM:
            case Titan.RING:
            case Titan.PUPPETEER:
            case Titan.SHIP:
                for (int i = 0; i < pieces; i++) fall(i, dt, speed);
                break;
            case Titan.SCARAB:
                for (int i = 0; i < pieces; i++) {
                    float u = M.clamp((age - rel[i]) / 0.78f, 0, 1);
                    if (u <= 0) continue;
                    float e = u * u * (3 - 2 * u), a0 = (float) Math.atan2(cy[i] - sunY, cx[i] - sunX), r0 = M.hypot(cx[i] - sunX, cy[i] - sunY);
                    float r = r0 * (1 - e * e) + 26 * M.sin(M.PI * u), a = a0 + 2.7f * e * e;
                    dx[i] = sunX + M.cos(a) * r - cx[i];
                    dy[i] = sunY + M.sin(a) * r - cy[i];
                    kx[i] = ky[i] = 1 - 0.9f * e;
                    ang[i] = va[i] * e;
                    heat[i] = M.smooth(0.05f, 0.75f, u);
                    fade[i] = u > 0.93f ? 0 : 1;
                    if (u >= 1 && (flags[i] & GONE) == 0) {
                        flags[i] |= GONE;
                        for (int k = 0; k < 3; k++) bit(SPARK, sunX, sunY, rng.range(-500, 500), rng.range(-760, 120), 4, 0.45f, 0xFFFFE8A0);
                    }
                }
                if (age > 1.55f && age - dt <= 1.55f) {
                    game.jolt(0.7f, 3);
                    for (int k = 0; k < 60; k++) bit(k % 3 == 0 ? SHARD : EMBER, sunX + rng.range(-24, 24), sunY + rng.range(-60, 40), rng.range(-200, 200), rng.range(-900, -150), rng.range(3, 8), rng.range(0.6f, 1.3f), k % 2 == 0 ? 0xFFFFF2C0 : 0xFFFF9A30);
                }
                break;
            case Titan.BELL:
                if (age > 0.35f && age < 2.0f) for (int k = 0; k < 2; k++) if (rng.next() < 0.7f) {
                    float m = molten(), px = midX + rng.range(-0.55f, 0.55f) * (maxX - minX) * (1 + 0.4f * m), py = M.lerp(midY + rng.range(-60, 120), ground - 10, m);
                    bit(DROP, px, py, rng.range(-40, 40), rng.range(0, 180), rng.range(3, 7), 0.8f, rng.next() < 0.5f ? 0xFFFFB040 : 0xFFFF6A18);
                }
                if (age > 0.9f && age < 2.5f && rng.next() < 0.35f) bit(SMOKE, midX + rng.range(-200, 200), ground - 30, rng.range(-90, 20), rng.range(-200, -80), rng.range(26, 54), 1.1f, 0xFF4A3C3A);
                if (age > 0.3f && age < 1.8f && rng.next() < 0.6f) bit(EMBER, midX + rng.range(-180, 180), ground - rng.range(0, 160), rng.range(-60, 60), rng.range(-240, -60), rng.range(2, 4), 0.8f, 0xFFFFC860);
                break;
            case Titan.SCRIBE:
                for (int i = 0; i < pieces; i++) {
                    float u = age - rel[i];
                    if (u <= 0) continue;
                    dx[i] = vx[i] * u - 190 * u * u + M.sin(u * 6 + ph[i]) * 22;
                    dy[i] = vy[i] * u + 120 * u * u + M.sin(u * 8 + ph[i] * 2) * 26;
                    ang[i] = va[i] * u * 0.5f + 0.5f * M.sin(u * 4 + ph[i]);
                    fade[i] = 1 - M.smooth(0, 0.13f, u); // 身上这一块让位给书页
                    if (u < dt * 1.5f && i % 4 == 0) bit(SHARD, cx[i], cy[i], rng.range(-200, 80), rng.range(-200, 100), rng.range(4, 9), 0.9f, 0xFF0C1A18);
                }
                break;
            default:
                break;
        }
        if (kind == Titan.SHIP && age >= BREAK[kind] && age - dt < BREAK[kind]) for (int k = 0; k < 3; k++) for (int j = 0; j < 14; j++) { // 断开的那一下，碎木头往外崩
            float py = M.lerp(minY, maxY, (j + rng.next()) / 14), px = cutX[k] - ny[k] / nx[k] * (py - midY) + jag(py, k);
            bit(SHARD, px, py, rng.range(-420, 320), rng.range(-560, 40), rng.range(5, 15), rng.range(0.7f, 1.2f), j % 2 == 0 ? 0xFF5A4030 : 0xFF241A18);
        }
        if (kind == Titan.SHIP && age > 0.2f && age < 2.0f) for (int i = 0; i < pieces; i++) if (rng.next() < 0.35f) { // 断口冒火冒烟
            float px = cx[i] + dx[i] + rng.range(-40, 40), py = cy[i] + dy[i] + rng.range(-30, 40);
            if (rng.next() < 0.6f) bit(EMBER, px, py, rng.range(-120, 40), rng.range(-200, -40), rng.range(3, 6), 0.7f, rng.next() < 0.5f ? 0xFFFFB040 : 0xFFFF5A20);
            else bit(SMOKE, px, py, rng.range(-160, 0), rng.range(-140, -40), rng.range(18, 40), 1.0f, 0xFF2A2A36);
        }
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
                    if (first && (flags[i] & MASK) != 0) { // 瓷面具着地即碎
                        vx[i] += rng.range(-340, 300);
                        va[i] = rng.range(-12, 12);
                        vy[i] *= 1.15f;
                        for (int k = 0; k < 3; k++) bit(SHARD, cx[i] + dx[i], ground - 4, rng.range(-380, 320), rng.range(-520, -140), rng.range(3, 7), 0.8f, 0xFFF4ECE4);
                        game.jolt(0.18f, 1);
                    } else if (first && i % 2 == 0) {
                        for (int k = 0; k < 3; k++) bit(DUST, cx[i] + dx[i] + rng.range(-20, 20), ground - 4, rng.range(-240, 160), rng.range(-130, -10), rng.range(12, 30), 0.6f, kind == Titan.WYRM ? 0xFFB8A890 : 0xFF9A8AAC);
                        if (kind == Titan.WYRM) bit(SHARD, cx[i] + dx[i], ground - 4, rng.range(-300, 260), rng.range(-400, -120), rng.range(3, 6), 0.7f, 0xFFE8DCC0);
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
        return M.smooth(BREAK[Titan.BELL], 1.55f, age);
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
        g.translate(-260 * M.smooth(BREAK[kind], BREAK[kind] + 1.6f, age), 0);
        under(g, lift);
        pass(g, lift, 0); // 亮边
        pass(g, lift, 1); // 本体
        if (kind == Titan.MOTH || kind == Titan.SCARAB || kind == Titan.BELL) pass(g, lift, 2); // 烧起来的那层
        over(g, v, lift);
        g.restore();
    }

    private final float[] at = new float[2];

    /** 第 t 个三角的第 j 个角眼下在哪儿 */
    private void corner(int t, int j, float lift) {
        float x = xy[t * 6 + j * 2], y = xy[t * 6 + j * 2 + 1];
        if (kind == Titan.BELL) { // 瘫下去：离地越高塌得越狠，边上摊开
            float m = molten(), high = ground - y, lumpy = 0.86f + 0.20f * M.sin(x * 0.043f + 1.3f) + 0.13f * M.sin(x * 0.015f);
            float k = M.clamp(m * lumpy, 0, 0.90f);
            at[0] = midX + (x - midX) * (1 + 0.46f * m) + 9 * m * M.sin(y * 0.05f + age * 7);
            at[1] = ground - high * (1 - k) + 5 * m * M.sin(x * 0.06f + age * 5) + lift;
            return;
        }
        int i = of[t];
        float px = (x - cx[i]) * kx[i], py = (y - cy[i]) * ky[i], a = ang[i];
        if (a != 0) {
            float c = M.cos(a), s = M.sin(a), qx = px * c - py * s;
            py = px * s + py * c;
            px = qx;
        }
        float shake = age < rel[i] && age < BREAK[kind] ? 3.4f * M.smooth(0, BREAK[kind], age) : 0;
        at[0] = cx[i] + dx[i] + px + shake * M.sin(age * 131 + i * 5);
        at[1] = cy[i] + dy[i] + py + lift + shake * M.sin(age * 113 + i * 7);
    }

    private void pass(Gfx g, float lift, int mode) {
        float cool = kind == Titan.BELL ? M.smooth(1.55f, 2.6f, age) : 0, away = 1 - M.smooth(LIFE - 0.55f, LIFE - 0.05f, age);
        int rimHue = kind == Titan.BELL ? 0xFFA24A : 0xC8BCFF, glow = kind == Titan.MOTH ? 0x7AD8C0 : kind == Titan.SCARAB ? 0xFFC860 : 0xE84404;
        int fill = 0;
        Tex now = null;
        for (int t = 0; t < n; t++) {
            int i = of[t];
            float k = fade[i] * away;
            if (mode == 2) k *= kind == Titan.BELL ? M.smooth(0, 0.45f, age) * (1 - cool) * 0.24f : heat[i] * (kind == Titan.SCARAB ? 0.9f : 0.5f);
            else if (mode == 0) k *= kind == Titan.MOTH || kind == Titan.SCARAB ? 1 - heat[i] : 1;
            if (k <= 0.02f) continue;
            if (tex[t] != now || fill == BATCH) {
                flush(g, now, fill, mode == 0 ? rimHue : mode == 2 ? glow : 0, mode == 2);
                fill = 0;
                now = tex[t];
            }
            for (int j = 0; j < 3; j++) {
                corner(t, j, lift);
                oxy[fill * 6 + j * 2] = at[0] + (mode == 0 ? -1.8f : 0);
                oxy[fill * 6 + j * 2 + 1] = at[1] + (mode == 0 ? -2.4f : 0);
                ouv[fill * 6 + j * 2] = uv[t * 6 + j * 2];
                ouv[fill * 6 + j * 2 + 1] = uv[t * 6 + j * 2 + 1];
                int c = col[t * 3 + j];
                float a = (c >>> 24) / 255f * k;
                if (mode == 1) {
                    int rgb = c & 0xFFFFFF;
                    if (cool > 0) rgb = M.mix(0xFF000000 | rgb, 0xFF140E10, 0.82f * cool) & 0xFFFFFF;
                    ocol[fill * 3 + j] = rgb | (int) (a * 255) << 24;
                } else ocol[fill * 3 + j] = (int) (a * (mode == 0 ? 0.62f : 1) * 255) << 24;
            }
            fill++;
        }
        flush(g, now, fill, mode == 0 ? rimHue : mode == 2 ? glow : 0, mode == 2);
    }

    private void flush(Gfx g, Tex t, int fill, int lift, boolean add) {
        if (fill > 0 && t != null) g.tris(t, oxy, ouv, ocol, fill * 3, oidx, fill * 3, lift, add);
    }

    // ---------------------------------------------------------------- 身后

    private void under(Gfx g, float lift) {
        if (kind == Titan.SCARAB) {
            float eaten = 0;
            for (int i = 0; i < pieces; i++) if ((flags[i] & GONE) != 0) eaten++;
            eaten /= Math.max(1, pieces);
            float r = sunR * (1 + 0.75f * eaten) * (1 - M.smooth(1.42f, 1.56f, age));
            game.gear.sun(g, sunX, sunY + lift, r, -age * 7, 1, 0xFFFFFFFF);
        } else if (kind == Titan.BELL) { // 铁水摊开：一滩不规则的形状
            float m = molten(), cool = M.smooth(1.55f, 2.6f, age), a = M.smooth(0.3f, 0.8f, age) * (1 - M.smooth(LIFE - 0.5f, LIFE, age));
            if (a <= 0.02f) return;
            float wide = (maxX - minX) * (0.34f + 0.42f * m), gy = ground + lift - 4;
            g.glow(midX, gy - 30, wide * 1.3f, M.alpha(0xFFFF6A14, 0.45f * a * (1 - cool)), true);
            Mesh mesh = game.mesh.begin(g);
            int hot = M.alpha(M.mix(0xFFFF8A20, 0xFF2A1A18, cool), a), rim = M.alpha(M.mix(0xFFFFE090, 0xFF4A3028, cool), a);
            float px = 0, py = 0;
            for (int i = 0; i <= 36; i++) {
                float an = i * M.TAU / 36, lump = 0.82f + 0.30f * M.hash(i % 36 * 5 + 1), x = midX + M.cos(an) * wide * lump, y = gy + M.sin(an) * 20 * lump;
                if (i > 0) {
                    mesh.tri(midX, gy, px, py, x, y, hot);
                    mesh.line(px, py, x, y, 4, rim);
                }
                px = x;
                py = y;
            }
            mesh.end();
        }
    }

    // ---------------------------------------------------------------- 身前

    private void over(Gfx g, View v, float lift) {
        float brk = BREAK[kind];
        if (kind == Titan.RING) slashes(g, lift);
        else strike(g, lift);
        if (kind == Titan.SCARAB || kind == Titan.BELL) cracks(g, lift, kind == Titan.SCARAB ? 0xFFFFAC20 : 0xFFFF7A14);
        if (kind == Titan.PUPPETEER) strings(g, lift);
        if (kind == Titan.SHIP && age < 0.85f) arcs(g, lift);
        if (kind == Titan.SCARAB && age > 1.45f) pillar(g, lift);
        if (kind == Titan.SCRIBE) {
            mirror(g, faceX, faceY + lift);
            pages(g, lift);
            seal(g, lift);
        }
        bits(g, lift);
    }

    /** 了结的那一道刀光：斜着贯过整个身子 */
    private void strike(Gfx g, float lift) {
        if (age > 0.34f) return;
        float grow = M.smooth(0, 0.05f, age), a = 1 - M.smooth(0.08f, 0.34f, age), thin = 1 - M.smooth(0.02f, 0.34f, age);
        float ux = 0.93f, uy = -0.37f, len = 760 * grow, y = midY + lift;
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        m.line(midX - ux * len, y - uy * len, midX, y, 1, 30 * thin + 2, 0x00FFF4E0, M.alpha(0xFFFFF4E0, a));
        m.line(midX, y, midX + ux * len, y + uy * len, 30 * thin + 2, 1, M.alpha(0xFFFFF4E0, a), 0x00FFF4E0);
        m.line(midX - ux * len * 0.8f, y - uy * len * 0.8f, midX + ux * len * 0.8f, y + uy * len * 0.8f, 3, M.alpha(0xFFFFFFFF, a));
        m.line(midX + uy * len * 0.34f, y - ux * len * 0.34f, midX - uy * len * 0.34f, y + ux * len * 0.34f, 1.6f, M.alpha(0xFFE0D0FF, 0.8f * a));
        m.end();
        g.lumen(false);
    }

    /** 天环的三刀 */
    private void slashes(Gfx g, float lift) {
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 3; i++) {
            float u = age - 0.055f * i;
            if (u < 0 || u > 0.6f) continue;
            float grow = M.smooth(0, 0.05f, u), a = 1 - M.smooth(0.16f, 0.6f, u), wide = 22 * (1 - M.smooth(0.02f, 0.45f, u)) + 2;
            float ux = ny[i], uy = -nx[i], x = cutX[i], y = cutY[i] + lift, len = 640;
            float x0 = x - ux * len, y0 = y - uy * len, x1 = x0 + ux * len * 2 * grow, y1 = y0 + uy * len * 2 * grow, mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
            m.line(x0, y0, mx, my, 0.5f, wide, 0x00D8C8FF, M.alpha(0xFFD8C8FF, a));
            m.line(mx, my, x1, y1, wide, 0.5f, M.alpha(0xFFD8C8FF, a), 0x00D8C8FF);
            m.line(x0, y0, x1, y1, 2.4f, M.alpha(0xFFFFFFFF, a));
        }
        m.end();
        g.lumen(false);
    }

    /** 散开之前先从里头裂出光来 */
    private void cracks(Gfx g, float lift, int hue) {
        float brk = BREAK[kind], grow = M.smooth(0, brk, age), a = 1 - M.smooth(brk + 0.05f, brk + 0.45f, age);
        if (a <= 0.02f) return;
        float ox = kind == Titan.SCARAB ? M.lerp(midX, sunX, 0.35f) : midX, oy = midY + lift, reach = (maxY - minY) * 0.5f;
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 9; i++) {
            float an = i * 0.7f + M.hash(i * 3) * 0.6f, x = ox, y = oy, len = reach * (0.6f + 0.7f * M.hash(i + 30)) * grow;
            for (int k = 0; k < 4; k++) {
                float turn = an + (M.hash(i * 11 + k) - 0.5f) * 1.3f, qx = x + M.cos(turn) * len / 4, qy = y + M.sin(turn) * len / 4;
                m.line(x, y, qx, qy, 9 - 2 * k, 7 - 1.7f * k, M.alpha(hue, 0.75f * a), M.alpha(hue, 0.6f * a));
                m.line(x, y, qx, qy, 1.5f, M.alpha(0xFFFFE8A0, a));
                x = qx;
                y = qy;
            }
        }
        m.end();
        g.lumen(false);
        g.glow(ox, oy, reach * 0.8f * grow, M.alpha(hue, (kind == Titan.BELL ? 0.22f : 0.55f) * a), true);
    }

    /** 偶师身上的提线：一根根崩断，断头往上弹回去 */
    private void strings(Gfx g, float lift) {
        Mesh m = game.mesh.begin(g);
        int tied = 0;
        for (int i = 0; i < pieces; i++) {
            if (half[i] < 22 || tied >= 14) continue;
            boolean again = false;
            for (int j = 0; j < i; j++) if (key[j] / 4096 == key[i] / 4096 && half[j] >= 22) again = true;
            if (again) continue;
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
            if (u < 0.09f) m.disc(px, py, 6 * (1 - u / 0.09f), 0xFFFFFFFF);
        }
        m.end();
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
        float u = age - 1.45f, a = M.smooth(0, 0.1f, u) * (1 - M.smooth(0.3f, 0.95f, u)), wide = 110 * M.smooth(0, 0.1f, u) * (1 - 0.92f * M.smooth(0.12f, 0.9f, u));
        if (a <= 0.02f) return;
        float x = sunX, y = sunY + lift;
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 3; i++) {
            float w = wide * (i == 0 ? 1 : i == 1 ? 0.5f : 0.18f);
            int c = M.alpha(i == 0 ? 0xFFFF9A20 : i == 1 ? 0xFFFFD870 : 0xFFFFFFFF, a * (i == 0 ? 0.55f : 0.9f));
            m.quad(x - w, y, x + w, y, x + w * 0.25f, y - 900, x - w * 0.25f, y - 900, c, c, c & 0xFFFFFF, c & 0xFFFFFF);
            m.quad(x - w, y, x + w, y, x + w * 0.1f, y + 260, x - w * 0.1f, y + 260, c, c, c & 0xFFFFFF, c & 0xFFFFFF);
        }
        m.line(x - 420 * a, y, x + 420 * a, y, 3 + 8 * a, M.alpha(0xFFFFF0C0, a));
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

    /** 书页：一张张翻着飞走 */
    private void pages(Gfx g, float lift) {
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < pieces; i++) {
            float u = age - rel[i];
            if (u <= 0 || i % 2 == 1 && half[i] < 22) continue;
            float a = M.smooth(0, 0.08f, u) * (1 - M.smooth(1.0f, 1.55f, u)) * (1 - M.smooth(LIFE - 0.4f, LIFE, age));
            if (a <= 0.02f) continue;
            float flip = M.cos(u * (7 + 4 * M.hash(i)) + ph[i]), size = (0.75f + 0.5f * M.hash(i * 5)) * (1 + 0.25f * u);
            float x = cx[i] + dx[i], y = cy[i] + dy[i] + lift, c = M.cos(ang[i]), s = M.sin(ang[i]);
            float w = 17 * size * Math.max(0.08f, Math.abs(flip)), h = 23 * size;
            float ax = c * w, ay = s * w, bx0 = -s * h, by0 = c * h, curl = 5 * size * M.sin(u * 11 + ph[i]);
            int face = M.alpha(flip > 0 ? 0xFFF6EDD8 : 0xFFB8AC94, a), shade = M.alpha(flip > 0 ? 0xFFCFC0A0 : 0xFF86795F, a);
            m.quad(x - ax - bx0 - 1.5f, y - ay - by0 - 1.5f, x + ax - bx0 + 1.5f, y + ay - by0 - 1.5f, x + ax + bx0 + 1.5f, y + ay + by0 + 1.5f + curl, x - ax + bx0 - 1.5f, y - ay + by0 + 1.5f - curl, M.alpha(0xFF10201C, a * 0.7f));
            m.quad(x - ax - bx0, y - ay - by0, x + ax - bx0, y + ay - by0, x + ax + bx0, y + ay + by0 + curl, x - ax + bx0, y - ay + by0 - curl, face, face, shade, shade);
            if (flip > 0.35f) for (int k = -2; k <= 2; k++) { // 墨字
                float along = 0.55f * k * 0.5f, lx = x + bx0 * along, ly = y + by0 * along, len = 0.62f + 0.2f * M.hash(i * 7 + k);
                m.line(lx - ax * len, ly - ay * len, lx + ax * (len - 0.2f), ly + ay * (len - 0.2f), 1.6f * size, M.alpha(0xFF23302C, a * 0.75f));
            }
        }
        m.end();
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
