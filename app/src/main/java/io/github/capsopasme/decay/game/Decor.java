package io.github.capsopasme.decay.game;

/**
 * 烘好的摆件和长条（素材表 {@link DecorCut}，怎么烘的见 tools/art/bake）：地貌、幽洞、甬道的石梁、风鸢、鹤羽、飞剑都从这儿画。
 * 同一批素材要在十来张图里都像长在那儿的，所以每张图有自己的一束光：乘上去的颜色，加上隔着的那点雾。
 */
final class Decor {
    private final Tex props, strips;
    private final Skim game;
    /** 每处天地打在摆件上的光（百分数 r g b）；最后一行是入了黄昏的水车镇 */
    private static final int[][] CAST = {{100, 100, 96}, {100, 80, 88}, {44, 66, 74}, {82, 90, 104}, {62, 54, 76}, {100, 78, 60}, {66, 50, 46}, {56, 64, 84}, {54, 53, 82}, {100, 100, 93}, {94, 98, 106}, {98, 80, 66}, {66, 54, 64}};
    private float r = 1, g = 1, b = 1;
    /** 隔着的雾：加在颜色上的那一点 */
    int fog;

    Decor(Skim game, Assets.Loader l) {
        this.game = game;
        props = l.load("d_props");
        strips = l.load("d_strips_t");
    }

    /** 每帧先照着眼下的天色调好光。换景的那场雾里从这边慢慢过到那边 */
    void light() {
        Scape s = game.scape;
        float u = s.next != s.here ? M.smooth(0.12f, 0.88f, s.turn) : 0, d = s.here == Biome.VILLAGE ? M.smooth(0, 1, s.eve) * (1 - u) : 0;
        int[] a = CAST[s.here], c = CAST[s.next], e = CAST[Biome.COUNT];
        float k = 1 - 0.62f * s.gloom, n = 1 - 0.30f * s.gloom;
        r = M.lerp(M.lerp(a[0], c[0], u), e[0], d) / 100f * k * n;
        g = M.lerp(M.lerp(a[1], c[1], u), e[1], d) / 100f * k * n;
        b = M.lerp(M.lerp(a[2], c[2], u), e[2], d) / 100f * k;
        fog = M.mix(0xFF000000, s.look.rgb(Biome.FOG), 0.25f * (1 - 0.8f * s.gloom)) & 0xFFFFFF;
    }

    int tone(float k, float a) {
        return tone(k, k, k, a);
    }

    int tone(float kr, float kg, float kb, float a) {
        return (int) (M.clamp(a, 0, 1) * 255) << 24 | (int) (M.clamp(r * kr, 0, 1) * 255) << 16 | (int) (M.clamp(g * kg, 0, 1) * 255) << 8 | (int) (M.clamp(b * kb, 0, 1) * 255);
    }

    // ---------------------------------------------------------------- 单件

    private static final int MAX = 260;
    private final float[] xy = new float[MAX * 8], uv = new float[MAX * 8];
    private final int[] col = new int[MAX * 4];
    private final short[] idx = new short[MAX * 6];
    private int n;
    private Gfx gfx;
    private int lift;
    private boolean add;

    /** 攒一批，一次画掉。lift 是加上去的颜色 */
    Decor begin(Gfx gfx, int lift, boolean add) {
        this.gfx = gfx;
        this.lift = lift;
        this.add = add;
        n = 0;
        return this;
    }

    void end() {
        if (n > 0) gfx.tris(props, xy, uv, col, n * 4, idx, n * 6, lift, add);
        n = 0;
    }

    /** 世界里多高、多宽 */
    static float tall(int cut) {
        return (DecorCut.AT[cut][3] - DecorCut.AT[cut][1]) * DecorCut.AT[cut][4];
    }

    static float wide(int cut) {
        return (DecorCut.AT[cut][2] - DecorCut.AT[cut][0]) * DecorCut.AT[cut][4];
    }

    private void vert(int i, float x, float y, float u, float v, int c) {
        xy[i * 2] = x;
        xy[i * 2 + 1] = y;
        uv[i * 2] = u;
        uv[i * 2 + 1] = v;
        col[i] = c;
    }

    private void quad() {
        if (n >= MAX - 1) end();
        int a = n * 4, m = n * 6;
        idx[m] = (short) a;
        idx[m + 1] = (short) (a + 1);
        idx[m + 2] = (short) (a + 2);
        idx[m + 3] = (short) (a + 2);
        idx[m + 4] = (short) (a + 1);
        idx[m + 5] = (short) (a + 3);
    }

    /** 脚踩在 (x,y) 立一件；lean 是顶上往右偏多少像素；top、low 是上下两头的颜色 */
    void stand(int cut, float x, float y, float k, boolean flip, float lean, int top, int low) {
        float[] q = DecorCut.AT[cut];
        float w = wide(cut) * k / 2, h = tall(cut) * k, u0 = flip ? q[2] : q[0], u1 = flip ? q[0] : q[2];
        quad();
        int a = n * 4;
        vert(a, x - w + lean, y - h, u0, q[1], top);
        vert(a + 1, x + w + lean, y - h, u1, q[1], top);
        vert(a + 2, x - w, y, u0, q[3], low);
        vert(a + 3, x + w, y, u1, q[3], low);
        n++;
    }

    /** 绕自己身上一点转着画：(px,py) 是转轴在图里横竖各几成，(x,y) 是它落在画面哪儿；kx 给负数就左右翻 */
    void spin(int cut, float x, float y, float px, float py, float turn, float kx, float ky, int c) {
        float[] q = DecorCut.AT[cut];
        float w = wide(cut), h = tall(cut), cs = M.cos(turn), sn = M.sin(turn);
        quad();
        int a = n * 4;
        for (int i = 0; i < 4; i++) {
            float fx = i & 1, fy = i >> 1, dx = (fx - px) * w * kx, dy = (fy - py) * h * ky;
            vert(a + i, x + cs * dx - sn * dy, y + sn * dx + cs * dy, M.lerp(q[0], q[2], fx), M.lerp(q[1], q[3], fy), c);
        }
        n++;
    }

    interface Bend {
        /** p：图里横竖各几成；改成画面上的位置，第三格是明暗 */
        void at(float[] p);
    }

    private static final int GX = 15, GY = 11;
    private final float[] gxy = new float[GX * GY * 2], guv = new float[GX * GY * 2], spot = new float[3];
    private final int[] gc = new int[GX * GY];
    private final short[] gi = new short[(GX - 1) * (GY - 1) * 6];

    /** 整件当一块布来弯（风鸢） */
    void sheet(Gfx gfx, int cut, Bend f, int lift, float a) {
        float[] q = DecorCut.AT[cut];
        for (int j = 0; j < GY; j++) for (int i = 0; i < GX; i++) {
            int o = j * GX + i;
            spot[0] = i / (GX - 1f);
            spot[1] = j / (GY - 1f);
            spot[2] = 1;
            guv[o * 2] = M.lerp(q[0], q[2], spot[0]);
            guv[o * 2 + 1] = M.lerp(q[1], q[3], spot[1]);
            f.at(spot);
            gxy[o * 2] = spot[0];
            gxy[o * 2 + 1] = spot[1];
            gc[o] = tone(spot[2], a);
        }
        int m = 0;
        for (int j = 0; j + 1 < GY; j++) for (int i = 0; i + 1 < GX; i++) {
            int o = j * GX + i;
            gi[m++] = (short) o;
            gi[m++] = (short) (o + 1);
            gi[m++] = (short) (o + GX);
            gi[m++] = (short) (o + GX);
            gi[m++] = (short) (o + 1);
            gi[m++] = (short) (o + GX + 1);
        }
        gfx.tris(props, gxy, guv, gc, GX * GY, gi, m, lift, false);
    }

    // ---------------------------------------------------------------- 长条

    private static final int COLS = 90, ROWS = 6;
    private final float[] sxy = new float[COLS * ROWS * 2], suv = new float[COLS * ROWS * 2], edge = new float[COLS], floor = new float[COLS];
    private final int[] sc = new int[COLS * ROWS];
    private final short[] si = new short[(COLS - 1) * (ROWS - 1) * 6];
    private final float[] down = new float[ROWS], shade = new float[ROWS];

    /**
     * 顺着路面铺一条：a..b 是世界坐标，from、to 是这身地貌的两头（往里渐渐显出来），cutL、cutR 是不是断崖边（越往下越往里收）
     */
    void road(Gfx gfx, View v, int strip, Road.Slab s, float a, float b, float from, float to, boolean cutL, boolean cutR, double origin, float fade) {
        int[] q = DecorCut.STRIP[strip];
        int m = Math.min(COLS - 1, Math.max(1, (int) Math.ceil((b - a) / 32)));
        float under = q[1] - q[0] - q[2];
        down[0] = -q[2];
        down[1] = 0;
        down[2] = under * 0.34f;
        down[3] = under * 0.62f;
        down[4] = under * (1 - fade);
        down[5] = under - 1;
        shade[0] = shade[1] = shade[2] = 1;
        shade[3] = 0.90f;
        shade[4] = 0.76f;
        shade[5] = 0.62f;
        for (int i = 0; i <= m; i++) {
            edge[i] = M.lerp(a, b, i / (float) m);
            floor[i] = s.at(edge[i]);
        }
        double base = origin % 1024;
        int cols = m + 1;
        for (int k = 0; k < ROWS; k++) for (int i = 0; i < cols; i++) {
            float x = edge[i], at = x, d = Math.max(0, down[k]), in = 14 * M.noise(d * 0.05f + 3) + d * 0.22f;
            if (cutL && x < a + 150) at += in * (1 - (x - a) / 150);
            if (cutR && x > b - 150) at -= in * (1 - (b - x) / 150);
            float alpha = M.smooth(0, 90, x - from) * M.smooth(0, 90, to - x) * (k == ROWS - 1 ? 0 : 1);
            int o = k * cols + i;
            sxy[o * 2] = v.sx(at, 0);
            sxy[o * 2 + 1] = v.sy(floor[i] - down[k], 0);
            suv[o * 2] = (float) (base + at);
            suv[o * 2 + 1] = q[0] + q[2] + down[k];
            sc[o] = tone(shade[k], alpha);
        }
        gfx.tris(strips, sxy, suv, sc, cols * ROWS, si, fill(cols, ROWS), 0, false);
    }

    private int fill(int cols, int rows) {
        int m = 0;
        for (int k = 0; k + 1 < rows; k++) for (int i = 0; i + 1 < cols; i++) {
            int o = k * cols + i;
            si[m++] = (short) o;
            si[m++] = (short) (o + 1);
            si[m++] = (short) (o + cols);
            si[m++] = (short) (o + cols);
            si[m++] = (short) (o + 1);
            si[m++] = (short) (o + cols + 1);
        }
        return m;
    }

    interface Hem {
        /** 横坐标 x（画面）处的 {上沿, 下沿, 不透明度} */
        void at(float x, float[] o);
    }

    private final float[] hem = new float[3];

    /** 横着铺一整片：图里 v0..v1（几成）铺在上下沿之间；u 是起点在图里第几列，k 是横向放大几倍 */
    void band(Gfx gfx, int strip, float x0, float x1, double u, float k, float v0, float v1, Hem h, int top, int low, boolean add) {
        if (x1 <= x0) return;
        int[] q = DecorCut.STRIP[strip];
        int m = Math.min(COLS - 1, Math.max(1, (int) Math.ceil((x1 - x0) / 28)));
        float base = (float) (u - Math.floor(u / 1024) * 1024), tall = q[1] - q[0];
        for (int i = 0; i <= m; i++) {
            float x = M.lerp(x0, x1, i / (float) m);
            h.at(x, hem);
            for (int j = 0; j < 2; j++) {
                int o = j * (m + 1) + i;
                sxy[o * 2] = x;
                sxy[o * 2 + 1] = hem[j];
                suv[o * 2] = base + (x - x0) / k;
                suv[o * 2 + 1] = M.clamp(q[0] + tall * (j == 0 ? v0 : v1), q[0] + 0.5f, q[1] - 0.5f);
                int c = j == 0 ? top : low;
                sc[o] = M.alpha(c, hem[2]);
            }
        }
        gfx.tris(strips, sxy, suv, sc, (m + 1) * 2, si, fill(m + 1, 2), 0, add);
    }
}
