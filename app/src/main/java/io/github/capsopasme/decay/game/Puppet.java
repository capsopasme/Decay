package io.github.capsopasme.decay.game;

/**
 * 精英和头目：画好的拆件按骨架拼起来（图集见 {@link PuppetArt}）。坐标是单位，y 向上，原点由 {@link #begin} 定在画面上；
 * {@link #at} 逆时针为正。一只怪一张图集，一次画完，后画的盖在上头。整个轮廓先垫一圈偏移的亮边，深色的甲在夜色里也认得出。
 */
final class Puppet {
    static final int KNIGHT = 0, REAPER = 1, MOTH = 2, WYRM = 3, RING = 4, WRAITH = 5, PIG = 6, FISH = 7, SCARAB = 8, BELL = 9, PUPPETEER = 10, FLATS = 11, SHIP = 12, SCRIBE = 13, WORM = 14, DEMON = 15, LION = 16, STELE = 17;
    private static final int VERTS = 2400, IDX = 7200;
    /** 亮边往左上错开多少（逻辑像素） */
    private static final float RIM_X = -1.8f, RIM_Y = -2.4f;

    private final float[] xy = new float[VERTS * 2], uv = new float[VERTS * 2], back = new float[VERTS * 2];
    private final int[] col = new int[VERTS], rimCol = new int[VERTS];
    private final short[] idx = new short[IDX];
    private int nv, ni;
    private final Tex[] sheets;
    /** 甲皇推的小太阳、熔钟的链子：不走骨架，单独两张 */
    final Tex sun, chain;
    private final float[][][] tables;
    private static final float[][][] ALL = {PuppetArt.KNIGHT, PuppetArt.REAPER, PuppetArt.MOTH, PuppetArt.WYRM, PuppetArt.RING, MobArt.WRAITH, MobArt.PIG, MobArt.FISH, TitanArt.SCARAB, TitanArt.BELL,
        ChiefArt.PUPPETEER, ChiefArt.FLATS, ChiefArt.SHIP, ChiefArt.SCRIBE, LordArt.WORM, LordArt.DEMON, LordArt.LION, LordArt.STELE};
    private float[][] table;
    private Tex tex;
    private Gfx g;
    private float ox, oy;

    /** x' = a x + c y + e，y' = b x + d y + f */
    private float a = 1, b, c, d = 1, e, f;
    private final float[] stack = new float[6 * 16];
    private int top;

    /** 整体：闪白、化掉几成、发怒几成、蓄力几成、不透明度 */
    float flash, melt, rage, charge, alpha = 1;
    /** 整个身子浸进墨里几成（摹影书吏散场用） */
    float soak;
    /** 轮廓外描一圈多宽的亮边：小怪身子深，夜景里靠它认出来 */
    float outline;
    /** 蓄力只让描边变色，身子不泛红：冰、石头这些要留住本色 */
    boolean pure;

    /** 不为空：这一回画的不上屏，原样交给它（首领倒下时拓样子用） */
    Wreck capture;

    /** 自带图集的一套（芥子、小院、飞行道具）：表是 tools/art/sheets.py 写的那种七格的 */
    Puppet(Assets.Loader l, String[] names, float[][][] art) {
        sheets = new Tex[names.length];
        tables = new float[names.length][][];
        for (int i = 0; i < names.length; i++) {
            sheets[i] = l.load(names[i]);
            tables[i] = new float[art[i].length][];
            for (int j = 0; j < art[i].length; j++) {
                float[] a = art[i][j];
                tables[i][j] = new float[]{a[0], a[1], a[2], a[3], a[4], a[5], a[4], a[5], 1 / a[6]};
            }
        }
        sun = chain = null;
    }

    /** 亮边的颜色和浓淡；墨色的东西不要那圈冷白 */
    int rimColor = 0xFFC8BCFF;
    float rimGain = 1, rimK = 1;
    /** 整套素材染一层色：黄昏里压暖，影子里压黑 */
    int wash = 0xFFFFFFFF;

    Tex sheet(int i) {
        return sheets[i];
    }

    Puppet(Assets.Loader l) {
        tables = ALL;
        sheets = new Tex[PuppetArt.SHEETS.length + MobArt.SHEETS.length + TitanArt.SHEETS.length + ChiefArt.SHEETS.length + LordArt.SHEETS.length];
        int a = PuppetArt.SHEETS.length, b = a + MobArt.SHEETS.length, c = b + TitanArt.SHEETS.length, d = c + ChiefArt.SHEETS.length;
        for (int i = 0; i < sheets.length; i++) sheets[i] = l.load(i < a ? PuppetArt.SHEETS[i] : i < b ? MobArt.SHEETS[i - a] : i < c ? TitanArt.SHEETS[i - b] : i < d ? ChiefArt.SHEETS[i - c] : LordArt.SHEETS[i - d]);
        sun = l.load("p_sun");
        chain = l.load("p_chain_t");
    }

    /** (x,y) 是画面上的位置，k 是一个单位多少像素 */
    Puppet begin(Gfx g, int sheet, float x, float y, float k) {
        this.g = g;
        table = tables[sheet];
        tex = sheets[sheet];
        nv = ni = top = 0;
        ox = x;
        oy = y;
        a = d = k;
        b = c = e = f = 0;
        flash = melt = rage = charge = outline = soak = 0;
        pure = false;
        alpha = 1;
        return this;
    }

    /** 只换一张部件表，好问它尺寸 */
    Puppet table(int sheet) {
        table = tables[sheet];
        return this;
    }

    void end() {
        if (capture != null) {
            if (ni > 0) capture.take(tex, xy, uv, col, idx, ni);
            nv = ni = 0;
            return;
        }
        if (ni > 0) {
            if (outline > 0) for (int s = 0; s < 4; s++) {
                float ox = s == 0 ? -outline : s == 1 ? outline : 0, oy = s == 2 ? -outline : s == 3 ? outline : 0;
                for (int i = 0; i < nv; i++) {
                    back[i * 2] = xy[i * 2] + ox;
                    back[i * 2 + 1] = xy[i * 2 + 1] + oy;
                    rimCol[i] = M.alpha(0xFF000000, 0.42f * alpha * (col[i] >>> 24) / 255f);
                }
                g.tris(tex, back, uv, rimCol, nv, idx, ni, M.mix(0xFFB4A0FF, 0xFFFF9A4A, charge) & 0xFFFFFF, false);
            }
            float rim = 0.62f * alpha * (1 - melt) * rimGain;
            if (rim > 0.02f) {
                for (int i = 0; i < nv; i++) {
                    back[i * 2] = xy[i * 2] + RIM_X * rimK;
                    back[i * 2 + 1] = xy[i * 2 + 1] + RIM_Y * rimK;
                    rimCol[i] = M.alpha(0xFF000000, rim * (col[i] >>> 24) / 255f);
                }
                g.tris(tex, back, uv, rimCol, nv, idx, ni, M.mix(rimColor, 0xFFFFA24A, charge) & 0xFFFFFF, false);
            }
            float white = flash * 105, heat = pure ? 0 : charge, hot = melt * 200 + heat * 24 + rage * 26;
            int lift = (int) Math.min(255, white + hot) << 16 | (int) Math.min(255, white + melt * 90 + heat * 8) << 8 | (int) Math.min(255, white + melt * 20);
            g.tris(tex, xy, uv, col, nv, idx, ni, lift, false);
        }
        nv = ni = 0;
    }

    void push() {
        int o = top++ * 6;
        stack[o] = a;
        stack[o + 1] = b;
        stack[o + 2] = c;
        stack[o + 3] = d;
        stack[o + 4] = e;
        stack[o + 5] = f;
    }

    void pop() {
        int o = --top * 6;
        a = stack[o];
        b = stack[o + 1];
        c = stack[o + 2];
        d = stack[o + 3];
        e = stack[o + 4];
        f = stack[o + 5];
    }

    /** 回到 {@link #begin} 时的坐标系 */
    void pop0() {
        a = d = 1;
        b = c = e = f = 0;
        top = 0;
    }

    void at(float x, float y, float rot, float kx, float ky) {
        float s = M.sin(rot), k = M.cos(rot);
        e += a * x + c * y;
        f += b * x + d * y;
        float a0 = (a * k + c * s) * kx, b0 = (b * k + d * s) * kx, c0 = (c * k - a * s) * ky, d0 = (d * k - b * s) * ky;
        a = a0;
        b = b0;
        c = c0;
        d = d0;
    }

    void at(float x, float y, float rot) {
        at(x, y, rot, 1, 1);
    }

    float sx(float x, float y) {
        return ox + a * x + c * y + e;
    }

    float sy(float x, float y) {
        return oy - (b * x + d * y + f);
    }

    /** 部件上的一点（相对转轴，单位）：x 朝右、y 朝上 */
    float partX(int part, float u) {
        return (u - table[part][4]) / table[part][8];
    }

    /** 这个部件从上到下多长（单位） */
    float height(int part) {
        return (table[part][3] - table[part][1]) / table[part][8];
    }

    float width(int part) {
        return (table[part][2] - table[part][0]) / table[part][8];
    }

    private int tint(float shade, float a) {
        float k = M.clamp(shade, 0, 1) * 255;
        int c = M.alpha(0xFF000000, M.clamp(a * alpha, 0, 1)) | (int) (k * (1 - 0.93f * soak)) << 16 | (int) (k * (1 - 0.16f * rage) * (1 - 0.80f * soak)) << 8 | (int) (k * (1 - 0.20f * rage) * (1 - 0.77f * soak));
        return wash == -1 ? c : c & 0xFF000000 | (c >> 16 & 255) * (wash >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (wash >> 8 & 255) / 255 << 8 | (c & 255) * (wash & 255) / 255;
    }

    private int v(float x, float y, float s, float t, int k) {
        xy[nv * 2] = ox + a * x + c * y + e;
        xy[nv * 2 + 1] = oy - (b * x + d * y + f);
        uv[nv * 2] = s;
        uv[nv * 2 + 1] = t;
        col[nv] = k;
        return nv++;
    }

    private void t(int i, int j, int k) {
        idx[ni++] = (short) i;
        idx[ni++] = (short) j;
        idx[ni++] = (short) k;
    }

    private void room(int v, int i) {
        if (nv + v > VERTS || ni + i > IDX) end();
    }

    void put(int part) {
        put(part, 1, 1);
    }

    void put(int part, float shade) {
        put(part, shade, 1);
    }

    void put(int part, float shade, float opacity) {
        room(4, 6);
        if (capture != null) capture.mark(ni / 3, part);
        float[] p = table[part];
        float k = 1 / p[8], l = (p[0] - p[4]) * k, r = (p[2] - p[4]) * k, t = (p[5] - p[1]) * k, w = (p[5] - p[3]) * k;
        int q = tint(shade, opacity), i = v(l, t, p[0], p[1], q), j = v(r, t, p[2], p[1], q), m = v(l, w, p[0], p[3], q), n = v(r, w, p[2], p[3], q);
        t(i, j, m);
        t(m, j, n);
    }

    private final float[] cut = new float[2];

    /** 从部件上掰下来的一块四边形：q 是四个角（左上、右上、左下、右下，各占整件的几成），照着它自己的重心摆 */
    void shard(int part, float[] q, float shade, float opacity) {
        room(4, 6);
        float[] p = table[part];
        float w = p[2] - p[0], h = p[3] - p[1], k = 1 / p[8];
        middle(part, q, cut);
        int c = tint(shade, opacity), first = nv;
        for (int i = 0; i < 4; i++) {
            float u = p[0] + w * q[i * 2], t = p[1] + h * q[i * 2 + 1];
            v((u - p[4]) * k - cut[0], (p[5] - t) * k - cut[1], u, t, c);
        }
        t(first, first + 1, first + 2);
        t(first + 2, first + 1, first + 3);
    }

    /** 那一块的重心离部件的转轴多远（单位） */
    void middle(int part, float[] q, float[] out) {
        float[] p = table[part];
        float u = p[0] + (p[2] - p[0]) * (q[0] + q[2] + q[4] + q[6]) / 4, t = p[1] + (p[3] - p[1]) * (q[1] + q[3] + q[5] + q[7]) / 4;
        out[0] = (u - p[4]) / p[8];
        out[1] = (p[5] - t) / p[8];
    }

    /** 把部件“转轴到末端”那一段摆到 (x0,y0)→(x1,y1) 上，长短稍微迁就；mirror 左右翻着用 */
    void bone(int part, float x0, float y0, float x1, float y1, float shade, boolean mirror) {
        float[] p = table[part];
        float nx = (p[6] - p[4]) / p[8] * (mirror ? -1 : 1), ny = (p[5] - p[7]) / p[8], dx = x1 - x0, dy = y1 - y0;
        float k = M.clamp(M.hypot(dx, dy) / (M.hypot(nx, ny) + 1e-4f), 0.86f, 1.18f);
        push();
        at(x0, y0, (float) (Math.atan2(dy, dx) - Math.atan2(ny, nx)), k, k);
        if (mirror) at(0, 0, 0, -1, 1);
        put(part, shade);
        pop();
    }

    // ---------------------------------------------------------------- 软的：布、尾、脊

    /**
     * 部件顺着一条折线铺过去。lying 为假：画里竖着的东西（从上往下长），线的起点对画的上沿；
     * lying 为真：横着的（从左往右长），线的起点对画的左沿。wide 是粗细，给负数就翻个面
     */
    void strip(int part, float[] line, int n, float wide, boolean lying, float shade) {
        room(n * 2, (n - 1) * 6);
        if (capture != null) capture.mark(ni / 3, part);
        float[] p = table[part];
        float k = 1 / p[8];
        int first = nv, q = tint(shade, 1);
        for (int i = 0; i < n; i++) {
            int i0 = Math.max(0, i - 1) * 2, i1 = Math.min(n - 1, i + 1) * 2;
            float tx = line[i1] - line[i0], ty = line[i1 + 1] - line[i0 + 1], l = M.hypot(tx, ty) + 1e-5f, w = i / (n - 1f);
            float nx = -ty / l, ny = tx / l, x = line[i * 2], y = line[i * 2 + 1]; // 左手边
            if (lying) {
                float u = M.lerp(p[0], p[2], w), along = M.clamp((u - p[4]) / (p[6] - p[4] + 1e-3f), 0, 1), axis = M.lerp(p[5], p[7], along);
                float up = (axis - p[1]) * k * wide, down = (p[3] - axis) * k * wide;
                v(x + nx * up, y + ny * up, u, p[1], q);
                v(x - nx * down, y - ny * down, u, p[3], q);
            } else {
                float t = M.lerp(p[1], p[3], w), along = M.clamp((t - p[5]) / (p[7] - p[5] + 1e-3f), 0, 1), axis = M.lerp(p[4], p[6], along);
                float l0 = (p[0] - axis) * k * wide, r0 = (p[2] - axis) * k * wide;
                v(x + nx * l0, y + ny * l0, p[0], t, q);
                v(x + nx * r0, y + ny * r0, p[2], t, q);
            }
        }
        for (int i = 0; i + 1 < n; i++) {
            int o = first + i * 2;
            t(o, o + 1, o + 2);
            t(o + 2, o + 1, o + 3);
        }
    }

    // ---------------------------------------------------------------- 翅膀、旗

    interface Warp {
        /** p：x、y 改成弯过以后的位置，第三格给明暗，第四格给不透明度 */
        void bend(float[] p);
    }

    private final float[] spot = new float[4];

    void grid(int part, int nx, int ny, Warp w) {
        room(nx * ny, (nx - 1) * (ny - 1) * 6);
        if (capture != null) capture.mark(ni / 3, part);
        float[] p = table[part];
        float k = 1 / p[8];
        int first = nv;
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            float u = M.lerp(p[0], p[2], i / (nx - 1f)), t = M.lerp(p[1], p[3], j / (ny - 1f));
            spot[0] = (u - p[4]) * k;
            spot[1] = (p[5] - t) * k;
            spot[2] = spot[3] = 1;
            w.bend(spot);
            v(spot[0], spot[1], u, t, tint(spot[2], spot[3]));
        }
        for (int j = 0; j + 1 < ny; j++) for (int i = 0; i + 1 < nx; i++) {
            int q = first + j * nx + i;
            t(q, q + 1, q + nx);
            t(q + nx, q + 1, q + nx + 1);
        }
    }

    // ---------------------------------------------------------------- 两节肢体

    float ex, ey, hx, hy;

    /** 根在 (x0,y0)，梢要够到 (x1,y1)，两节长 l0、l1；side 是关节往哪边拐。结果在 ex、ey（关节）和 hx、hy（梢） */
    void reach(float x0, float y0, float x1, float y1, float l0, float l1, float side) {
        float dx = x1 - x0, dy = y1 - y0, r = M.clamp(M.hypot(dx, dy), Math.abs(l0 - l1) + 0.02f, l0 + l1 - 0.01f), q = M.hypot(dx, dy) + 1e-5f;
        dx /= q;
        dy /= q;
        float m = (r * r + l0 * l0 - l1 * l1) / (2 * r), n = (float) Math.sqrt(Math.max(0, l0 * l0 - m * m)) * side;
        ex = x0 + dx * m - dy * n;
        ey = y0 + dy * m + dx * n;
        hx = x0 + dx * r;
        hy = y0 + dy * r;
    }
}
