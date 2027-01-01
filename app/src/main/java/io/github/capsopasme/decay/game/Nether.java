package io.github.capsopasme.decay.game;

/**
 * 鬼域：一座纸扎的城，烧给死人住的那种。黑水对岸，蒙着盖头的新娘比山还高，掌心托着一座亮灯的小楼。
 * 诡异不靠血，靠“有一样东西不对”：迎亲的队伍逆着你走，轿子是空的，新娘跟在后头；纸人的脸总朝着你，却没有点睛；
 * 油纸伞底下只有一双绣鞋在走；纸钱是往上飘的；你走过去以后，白花在身后一朵朵变红；路底下埋着一扇扇门，门缝里有光。
 * 每隔十几秒有一次「回头」：乐声断掉，灯一齐暗，队伍站住，都转过脸来——一阵风掀开盖头，她在看你。
 * 摆放和别处一样归 {@link Land} 调度，这里只管鬼域自己这一份。
 */
final class Nether {
    private final Tex far, turn, mid, items, rail;
    private final Mesh mesh = new Mesh();
    private static final float[][] CUT = GhostCut.ITEMS;
    /** 远景那张图里：水天相接的那一行；她的眼睛、掌心那座楼 */
    private static final float SKYLINE = 655, EYE_X = 1531, EYE_Y = 167, TOWER_X = 1628, TOWER_Y = 434;
    /** 湖岸那座城缩成几成、底边落在哪；队伍走在多高的地方 */
    private static final float MID_K = 0.53f, MID_BASE = 512, WALKWAY = 490;

    /** 天地的钟（时停时不走）；人在哪儿；大招那一刻的暗 */
    private float time, heroX = -9999, gloom;
    /** 回头：离下一回还有多久、这一回演了多久（负的是没在演）；此刻有几分 */
    private float wait = 9, stare = -1;
    float hush;
    /** 掀盖头的那阵风 */
    private float gust;
    private boolean struck;
    private int turns;

    Nether(Assets.Loader l) {
        far = l.load("ghost_far");
        turn = l.load("ghost_turn");
        mid = l.load("ghost_mid");
        items = l.load("s_ghost");
        rail = l.load("ghost_rail");
    }

    Tex far() {
        return far;
    }

    Tex mid() {
        return mid;
    }

    /** 现在就回一次头（看画面用） */
    void turn() {
        wait = 0;
    }

    void arrive() {
        wait = 7;
        stare = -1;
        hush = 0;
    }

    private static final float STARE = 2.3f;

    /** 走一步。here 是不是正在鬼域里 */
    void step(float dt, float t, float hero, boolean here) {
        time = t;
        heroX = hero;
        if (!here) {
            hush = M.approach(hush, 0, 4, dt);
            stare = -1;
            wait = Math.max(wait, 5);
            return;
        }
        if (stare < 0) {
            wait -= dt;
            if (wait <= 0) {
                stare = 0;
                struck = true;
                turns++;
                wait = 13 + 7 * M.hash(turns * 17 + 5);
            }
        } else {
            stare += dt;
            if (stare > STARE) stare = -1;
        }
        float want = stare < 0 ? 0 : M.smooth(0, 0.16f, stare) * M.smooth(STARE, STARE - 0.55f, stare);
        hush = want;
        gust = M.approach(gust, stare >= 0 && stare < 0.5f ? 1 : 0, stare >= 0 && stare < 0.5f ? 9 : 1.6f, dt);
    }

    /** 回头开始的那一步（配乐在这儿断掉），问一次就清掉 */
    boolean struck() {
        boolean s = struck;
        struck = false;
        return s;
    }

    private static float h(int n) {
        return M.hash(n);
    }

    private static float wrap(double x, double span) {
        return (float) (x - span * Math.floor(x / span));
    }

    // ---------------------------------------------------------------- 一批四边形

    private static final int MAX = 200;
    private final float[] xy = new float[MAX * 8], uv = new float[MAX * 8];
    private final int[] col = new int[MAX * 4];
    private final short[] idx = new short[MAX * 6];
    private int n, lift;
    private Gfx gfx;
    private Tex sheet;

    private void begin(Gfx g, Tex t, int lift) {
        gfx = g;
        sheet = t;
        this.lift = lift;
        n = 0;
    }

    private void end() {
        if (n > 0) gfx.tris(sheet, xy, uv, col, n * 4, idx, n * 6, lift, false);
        n = 0;
    }

    private void quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float u0, float v0, float u1, float v1, int top, int low) {
        if (n == MAX) end();
        int a = n * 8, b = n * 4, c = n * 6;
        xy[a] = x0;
        xy[a + 1] = y0;
        xy[a + 2] = x1;
        xy[a + 3] = y1;
        xy[a + 4] = x2;
        xy[a + 5] = y2;
        xy[a + 6] = x3;
        xy[a + 7] = y3;
        uv[a] = uv[a + 4] = u0;
        uv[a + 2] = uv[a + 6] = u1;
        uv[a + 1] = uv[a + 3] = v0;
        uv[a + 5] = uv[a + 7] = v1;
        col[b] = col[b + 1] = top;
        col[b + 2] = col[b + 3] = low;
        idx[c] = (short) b;
        idx[c + 1] = (short) (b + 1);
        idx[c + 2] = (short) (b + 2);
        idx[c + 3] = (short) (b + 2);
        idx[c + 4] = (short) (b + 1);
        idx[c + 5] = (short) (b + 3);
        n++;
    }

    private void box(float l, float t, float r, float b, float u0, float v0, float u1, float v1, int top, int low) {
        quad(l, t, r, t, l, b, r, b, u0, v0, u1, v1, top, low);
    }

    /** 图集里的一件：脚踩的那一点在 (x,y)；rot 绕那一点转，lean 是顶上往旁边歪多少 */
    private void put(int cut, float x, float y, float kx, float ky, float rot, float lean, int c) {
        put(cut, x, y, kx, ky, rot, lean, c, c);
    }

    private void put(int cut, float x, float y, float kx, float ky, float rot, float lean, int top, int low) {
        float[] r = CUT[cut];
        float l = -r[4] * kx, rr = (r[2] - r[0] - r[4]) * kx, t = -r[5] * ky, b = (r[3] - r[1] - r[5]) * ky, s = M.sin(rot), k = M.cos(rot);
        float tx = lean * -t, bx = lean * -b;
        quad(x + (l + tx) * k - t * s, y + (l + tx) * s + t * k, x + (rr + tx) * k - t * s, y + (rr + tx) * s + t * k,
                x + (l + bx) * k - b * s, y + (l + bx) * s + b * k, x + (rr + bx) * k - b * s, y + (rr + bx) * s + b * k, r[0], r[1], r[2], r[3], top, low);
    }

    private int tone(float r, float g, float b, float a) {
        float d = M.lerp(1, 0.30f, gloom);
        return (int) (M.clamp(a, 0, 1) * 255) << 24 | (int) (M.clamp(r * d * M.lerp(1, 0.7f, gloom), 0, 1) * 255) << 16 | (int) (M.clamp(g * d * M.lerp(1, 0.75f, gloom), 0, 1) * 255) << 8 | (int) (M.clamp(b * d * M.lerp(1, 1.1f, gloom), 0, 1) * 255);
    }

    private int tone(float k, float a) {
        return tone(k, k, k, a);
    }

    private int dim(int c, float a) {
        float d = 1 - 0.78f * gloom;
        return (int) (M.clamp(a, 0, 1) * 255) << 24 | (int) ((c >> 16 & 255) * d) << 16 | (int) ((c >> 8 & 255) * d) << 8 | (int) ((c & 255) * d);
    }

    /** 灯此刻有多亮：平时轻轻地跳，回头时一齐暗下去 */
    private float flame(int seed) {
        return (0.86f + 0.14f * M.sin(time * 7.3f + seed) * M.sin(time * 4.1f + seed * 2)) * (1 - 0.92f * hush) * (1 - 0.55f * gloom);
    }

    // ---------------------------------------------------------------- 远处

    void back(Gfx g, float w, float ht, double scroll, float lift, float dark) {
        gloom = dark;
        float k = Math.max(0.615f, w * 1.03f / far.w), fw = far.w * k, pan = (fw - w) * (0.5f - 0.5f * (float) Math.cos(scroll / 26000.0)), top = Math.min(0, 402 - SKYLINE * k + lift * 0.03f), x0 = -pan, line = top + SKYLINE * k;
        int c = tone(1 - 0.10f * hush, 1);
        begin(g, far, 0);
        box(x0, top, x0 + fw, line, 0, 0, far.w, SKYLINE, c, c);
        float rows = far.h - SKYLINE;
        for (int j = 0; j < 14; j++) { // 湖面一条条错开，水才是活的；回头时忽然平得像镜子
            float v0 = SKYLINE + j * rows / 14, v1 = SKYLINE + (j + 1) * rows / 14, sway = (0.5f + 0.42f * j) * M.sin(time * 1.3f - j * 1.05f) * (1 - hush);
            box(x0 - 8 + sway, top + v0 * k, x0 + fw + 8 + sway, top + v1 * k, 0, v0, far.w, Math.min(v1, far.h - 0.5f), c, c);
        }
        end();
        float foot = top + far.h * k; // 画到头了：化进更深的水里
        if (foot < ht) {
            Mesh m = mesh.begin(g);
            m.rect(0, foot - 90, w, foot - 4, dim(0x171B32, 0), dim(0x171B32, 1));
            m.rect(0, foot - 4, w, Math.max(ht, foot), dim(0x171B32, 1), dim(0x0D1020, 1));
            m.end();
        }
        bride(g, x0, top, k);
        lake(g, w, line, scroll);
        town(g, w, scroll, lift);
        march(g, w, scroll, lift);
        boats(g, w, line, scroll);
        haze(g, w, line, scroll);
        hangings(g, w, scroll, lift);
    }

    private static final int COLS = 12, ROWS = 9;
    private final float[] vxy = new float[(COLS + 1) * (ROWS + 1) * 2], vuv = new float[(COLS + 1) * (ROWS + 1) * 2];
    private final int[] vc = new int[(COLS + 1) * (ROWS + 1)];
    private final short[] vi = new short[COLS * ROWS * 6];

    /** 她：平时背后一圈冷光一明一暗，掌心那座楼里有灯；回头时一阵风把盖头掀起来，底下那只眼睛睁着 */
    private void bride(Gfx g, float x0, float top, float k) {
        float p = 0.5f + 0.5f * M.sin(time * 0.5f), q = 1 - 0.6f * gloom;
        g.glow(x0 + 1560 * k, top + 250 * k, 420 * k, dim(0x8C94D0, (0.10f + 0.06f * p) * q), true);
        float f = flame(77);
        g.glow(x0 + TOWER_X * k, top + TOWER_Y * k, 90 * k, dim(0xFFB060, 0.34f * f), true);
        g.glow(x0 + TOWER_X * k, top + TOWER_Y * k, 26 * k, dim(0xFFE0A0, 0.50f * f), true);
        if (hush < 0.01f) return;
        float[] e = GhostCut.TURN;
        float a = M.smooth(0.05f, 0.75f, hush), blow = gust * 15 * k;
        int n = 0;
        for (int j = 0; j <= ROWS; j++) for (int i = 0; i <= COLS; i++) { // 风：从左往右一道道掠过那块布
            float u = i / (float) COLS, v = j / (float) ROWS, in = M.sin(u * M.PI) * M.sin(v * M.PI), cloth = M.smooth(0.75f, 0.1f, v);
            vxy[n * 2] = x0 + (e[0] + (e[2] - e[0]) * u) * k + blow * in * (0.3f + cloth) * M.sin(time * 9 - u * 7 + v * 3);
            vxy[n * 2 + 1] = top + (e[1] + (e[3] - e[1]) * v) * k + 0.6f * blow * in * (0.3f + cloth) * M.sin(time * 11 - u * 8 + 1);
            vuv[n * 2] = 0.5f + u * (turn.w - 1);
            vuv[n * 2 + 1] = 0.5f + v * (turn.h - 1);
            vc[n++] = tone(1 - 0.10f * hush, a);
        }
        int m = 0;
        for (int j = 0; j < ROWS; j++) for (int i = 0; i < COLS; i++) {
            int o = j * (COLS + 1) + i;
            vi[m++] = (short) o;
            vi[m++] = (short) (o + 1);
            vi[m++] = (short) (o + COLS + 1);
            vi[m++] = (short) (o + COLS + 1);
            vi[m++] = (short) (o + 1);
            vi[m++] = (short) (o + COLS + 2);
        }
        g.tris(turn, vxy, vuv, vc, n, vi, m, 0, false);
        float look = M.smooth(0.6f, 1, hush);
        if (look > 0) {
            g.glow(x0 + (EYE_X + 2) * k, top + (EYE_Y + 22) * k, 74 * k, dim(0xC8CCF0, 0.20f * look), true); // 一点光落在脸上
            g.glow(x0 + EYE_X * k, top + EYE_Y * k, 46 * k, dim(0xE8ECFF, 0.20f * look), true);
            g.glow(x0 + (EYE_X + 1.5f) * k, top + (EYE_Y - 2) * k, 4.2f * k, dim(0xFFFFFF, 0.95f * look), true);
        }
    }

    /** 湖上的细纹：远处密，近处疏 */
    private void lake(Gfx g, float w, float y, double scroll) {
        Mesh m = mesh.begin(g);
        m.additive(true);
        float dull = (1 - 0.85f * hush) * (1 - 0.6f * gloom);
        for (int i = 0; i < 26; i++) {
            float u = h(i * 5 + 1), yy = y + 5 + 120 * u * u, x = wrap(h(i * 3 + 2) * (w + 400) * 5 - scroll * (0.05 + 0.06 * u) + time * 7, w + 400) - 200, l = 30 + 110 * h(i + 9), a = (0.5f + 0.5f * M.sin(time * (0.7f + h(i)) + i * 2)) * 0.15f * dull;
            m.line(x - l, yy, x, yy, 0.3f, 0.6f + 1.3f * u, 0x00B0B4E8, M.alpha(0xFFB0B4E8, a));
            m.line(x, yy, x + l, yy, 0.6f + 1.3f * u, 0.3f, M.alpha(0xFFB0B4E8, a), 0x00B0B4E8);
        }
        m.end();
    }

    /** 纸糊的城：一段正着、一段反着，中间隔着水，看得见她。窗子里的光是冷的；{横, 竖, 大小} */
    private static final float[][] PANES = {{305, 174, 34}, {1192, 196, 30}, {1420, 300, 22}, {776, 300, 22}};
    private static final float LEAP = 2680;

    private void town(Gfx g, float w, double scroll, float lift) {
        float tw = mid.w * MID_K, th = mid.h * MID_K, base = MID_BASE + lift * 0.12f;
        double px = scroll * 0.10;
        long i0 = (long) Math.floor(px / LEAP) - 1;
        int c = tone(0.92f - 0.34f * hush, 1);
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) begin(g, mid, 0);
            for (long i = i0; (float) (i * (double) LEAP - px) < w; i++) for (int q = 0; q < 2; q++) {
                float x = (float) (i * (double) LEAP - px) + (q == 0 ? 120 : 1340);
                if (x > w || x + tw < 0) continue;
                boolean flip = q == 1;
                if (pass == 0) {
                    box(x, base - th, x + tw, base, flip ? mid.w : 0, 0.5f, flip ? 0 : mid.w, mid.h - 0.5f, c, c);
                    continue;
                }
                for (int j = 0; j < PANES.length; j++) {
                    float[] r = PANES[j];
                    float gx = x + (flip ? mid.w - r[0] : r[0]) * MID_K, gy = base - th + r[1] * MID_K, f = flame((int) i * 7 + q * 3 + j * 5);
                    float walk = M.sin(time * 0.37f + j * 2.1f + i + q); // 窗里有人走过，光暗一下
                    f *= 1 - 0.7f * M.smooth(0.93f, 0.99f, walk);
                    g.glow(gx, gy, r[2] * 2.6f * MID_K * 1.6f, dim(0xA8C0FF, 0.24f * f), true);
                    g.glow(gx, gy, r[2] * MID_K, dim(0xF0F4FF, 0.30f * f), true);
                }
            }
            if (pass == 0) end();
        }
    }

    // ---------------------------------------------------------------- 迎亲的队伍

    private static final int WALKERS = 9;
    private static final int[] BODY = {GhostCut.W_LAMP, GhostCut.W_LAMP, GhostCut.W_HORN, GhostCut.W_HORN, GhostCut.W_SEDAN, GhostCut.W_MATCH, GhostCut.W_BRIDE, GhostCut.W_LAMP, GhostCut.W_LAMP};
    private static final float[] PLACE = {0, 86, 176, 256, 384, 506, 590, 690, 776};
    /** 各人的头离脚底那一点多远（图集像素）；抬轿的有两个头 */
    private static final float[][] FACES = {{-3, -155}, {-3, -155}, {6.4f, -154}, {6.4f, -154}, {-97.5f, -151, 93, -149}, {0.5f, -148}, {}, {-3, -155}, {-3, -155}};
    /** 队伍自己走了多远（回头时站住） */
    private double marched;
    private float stepAt;

    /** 湖边迎亲的队伍：逆着你走，没有声音。轿子是空的；轿子后头跟着她 */
    private void march(Gfx g, float w, double scroll, float lift) {
        float dt = M.clamp(time - stepAt, 0, 0.1f), y = WALKWAY + lift * 0.14f, k = 0.50f;
        stepAt = time;
        marched += dt * 34 * (1 - hush);
        float x0 = wrap(1000 - scroll * 0.13 - marched, 3900) - 900, stroll = (float) (marched * 0.14 % (Math.PI * 200));
        if (x0 > w + 60) return;
        begin(g, items, M.mix(0xFF000000, dim(0x585A80, 1), 0.10f) & 0xFFFFFF);
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < WALKERS; i++) { // 先倒影再真身
            float x = x0 + PLACE[i], beat = stroll + i * 1.9f, still = 1 - hush, bob = 3.0f * Math.abs(M.sin(beat)) * still, up = pass == 0 ? -1 : 1, tilt = 0.035f * M.sin(beat) * still; // 纸人走路：腿不打弯，一颠一颠
            if (x < -120 || x > w + 120) continue;
            int c = tone(0.84f - 0.26f * hush, pass == 0 ? 0.20f : 1);
            put(BODY[i], x, y - up * bob + (pass == 0 ? 3 : 0), k, k * up, tilt * up, 0, c, pass == 0 ? c : tone(0.62f - 0.2f * hush, 1));
        }
        end();
        float face = M.smooth(0.35f, 0.7f, hush);
        for (int i = 0; i < WALKERS; i++) {
            float x = x0 + PLACE[i];
            if (x < -120 || x > w + 120) continue;
            if (BODY[i] == GhostCut.W_LAMP) {
                float f = flame(i * 5);
                g.glow(x - 53, y - 104, 40, dim(0xC8D4FF, 0.26f * f), true);
                g.glow(x - 53, y - 104, 17, dim(0xFFFFFF, 0.34f * f), true);
            }
            if (face > 0) for (int j = 0; j < FACES[i].length; j += 2) // 都转过脸来了
                head(g, GhostCut.BOY_C, x + FACES[i][j] * k, y + (FACES[i][j + 1] + 20) * k, k * 0.50f, 1, 0, 0.86f, face);
        }
    }

    /** 每张脸上两只眼睛离脖子多远（图集像素）；侧脸只有一只 */
    private static final float[][] EYES = {{-26.5f, -31.5f}, {-30.7f, -30.7f, -11.3f, -31.5f}, {-12.6f, -31.5f, 14.7f, -31.5f}, {-19.3f, -30.7f}, {-29.4f, -30.7f, -10, -31.5f}, {-13, -30.2f, 11.8f, -30.2f}};

    /** 一颗纸头。平时不点睛；回头的那一下，眼睛自己点上了 */
    private void head(Gfx g, int which, float x, float y, float k, float way, float rot, float shade, float a) {
        begin(g, items, 0);
        put(which, x, y, k * way, k, rot, 0, tone(shade, shade, shade * 1.02f, a));
        end();
        float ink = M.smooth(0.55f, 0.8f, hush) * a;
        if (ink <= 0) return;
        float[] e = EYES[which - GhostCut.BOY_A];
        float s = M.sin(rot), c = M.cos(rot), r = (2.6f + 1.4f * M.smooth(0.55f, 1, hush)) * k;
        Mesh m = mesh.begin(g);
        for (int i = 0; i < e.length; i += 2) {
            float ex = e[i] * k * way, ey = e[i + 1] * k;
            m.oval(x + ex * c - ey * s, y + ex * s + ey * c, r, r * 1.12f, dim(0x06060A, ink), dim(0x06060A, ink));
        }
        m.end();
    }

    /** 湖上漂着的纸船、河灯 */
    private void boats(Gfx g, float w, float y0, double scroll) {
        Mesh m = mesh.begin(g);
        for (int i = 0; i < 9; i++) {
            float u = h(i * 7 + 1), y = y0 + 12 + 62 * u, k = 0.55f + 0.6f * u, x = wrap(h(i * 11 + 3) * (w + 300) * 6 - scroll * (0.05 + 0.07 * u) - time * (3 + 5 * u), w + 300) - 150, b = 1.1f * M.sin(time * 1.4f + i * 2), r = 11 * k, tip = 0.10f * M.sin(time * 1.1f + i);
            m.push();
            m.at(x, y + b, tip, 1, 1);
            int paper = dim(0xD8D4E0, 1), low = dim(0x8C8CA8, 1), dark = dim(0x5A5C7C, 1);
            m.tri(-r * 0.15f, -r * 1.25f, r * 0.62f, 0, -r * 0.7f, 0, paper); // 中间折起来的那个尖
            m.tri(-r * 0.15f, -r * 1.25f, r * 0.62f, 0, r * 0.05f, 0, low);
            m.quad(-r * 1.7f, -r * 0.55f, r * 1.7f, -r * 0.55f, r * 0.95f, r * 0.42f, -r * 0.95f, r * 0.42f, paper, low, dark, low);
            m.pop();
        }
        m.end();
        for (int i = 0; i < 9; i++) {
            if (i % 2 == 0) continue;
            float u = h(i * 7 + 1), y = y0 + 12 + 62 * u, k = 0.55f + 0.6f * u, x = wrap(h(i * 11 + 3) * (w + 300) * 6 - scroll * (0.05 + 0.07 * u) - time * (3 + 5 * u), w + 300) - 150, f = flame(i * 3);
            g.glow(x, y - 6 * k, 30 * k, dim(0xFFC890, 0.34f * f), true);
            g.glow(x, y - 7 * k, 8 * k, dim(0xFFF0D0, 0.7f * f), true);
            g.glow(x, y + 12 * k, 20 * k, dim(0xFFB878, 0.14f * f), true);
        }
    }

    /** 贴着水面走的雾，一条一条 */
    private void haze(Gfx g, float w, float y0, double scroll) {
        for (int i = 0; i < 9; i++) {
            float u = h(i * 13 + 4), x = wrap(h(i * 5 + 8) * (w + 900) * 3 - scroll * (0.07 + 0.10 * u) - time * (9 + 9 * u), w + 900) - 450;
            g.save();
            g.translate(x, y0 + 6 + 92 * u);
            g.affine(1, 0, 0, 0.13f, 0, 0);
            g.glow(0, 0, 330 + 160 * h(i + 31), dim(0x8C8CB4, 0.26f + 0.10f * M.sin(time * 0.4f + i)), false);
            g.restore();
        }
    }

    private static final int[] DANGLE = {GhostCut.WILLOW0, GhostCut.BELLS, GhostCut.STRIPS, GhostCut.WILLOW1, GhostCut.VEIL, GhostCut.WILLOW2, GhostCut.STRIPS, GhostCut.BELLS};

    /** 从画面顶上垂下来的：铜铃和小纸人、破纱、白纸条、枯柳。各有各的晃法 */
    private void hangings(Gfx g, float w, double scroll, float lift) {
        double px = scroll * 0.34;
        float gap = 880;
        long i0 = (long) Math.floor(px / gap) - 1;
        begin(g, items, 0);
        for (long i = i0; i < i0 + (int) (w / gap) + 4; i++) {
            int seed = (int) (i * 29 + 5);
            if (h(seed) < 0.30f) continue;
            int cut = DANGLE[(int) Math.floorMod(i * 3 + (i >> 2), (long) DANGLE.length)];
            float x = (float) (i * (double) gap - px) + h(seed + 2) * 380, clear = M.smooth(300, 520, x); // 别压着左上角的血和分数
            if (clear <= 0.01f) continue;
            float top = -30 - 26 * h(seed + 4) + M.clamp(lift * 0.10f, -24, 20);
            int c = tone(0.66f, clear);
            if (cut == GhostCut.WILLOW0 || cut == GhostCut.WILLOW1 || cut == GhostCut.WILLOW2) for (int j = 0; j < 3; j++) cloth(GhostCut.WILLOW0 + j, x + (j - 1) * 58, top - 14 * j, 0.62f + 0.12f * h(seed + j), 7, seed + j * 3, c);
            else cloth(cut, x, top, 0.62f, cut == GhostCut.BELLS ? 3.5f : 6, seed, c);
        }
        end();
    }

    /** 挂着的一片：上头不动，越往下晃得越开；竖着也分几列，各晃各的 */
    private void cloth(int cut, float x, float y, float k, float amp, int seed, int c) {
        float[] r = CUT[cut];
        float wide = r[2] - r[0], tall = r[3] - r[1], still = 1 - 0.95f * hush;
        int cols = wide > 200 ? 9 : 2;
        for (int j = 0; j < cols; j++) for (int q = 0; q < 4; q++) {
            float u0 = j / (float) cols, u1 = (j + 1) / (float) cols, v0 = q / 4f, v1 = (q + 1) / 4f;
            quad(x + (wide * u0 - r[4]) * k + swing(u0, v0, amp, seed) * still, y + tall * v0 * k, x + (wide * u1 - r[4]) * k + swing(u1, v0, amp, seed) * still, y + tall * v0 * k,
                    x + (wide * u0 - r[4]) * k + swing(u0, v1, amp, seed) * still, y + tall * v1 * k, x + (wide * u1 - r[4]) * k + swing(u1, v1, amp, seed) * still, y + tall * v1 * k,
                    r[0] + wide * u0, r[1] + tall * v0, r[0] + wide * u1, r[1] + tall * v1, c, c);
        }
    }

    private float swing(float u, float v, float amp, int seed) {
        return v * v * amp * (1.6f * M.sin(time * 1.1f + seed + u * 2.2f) + M.sin(time * 2.3f + u * 6 - v * 2.4f + seed * 2));
    }

    // ---------------------------------------------------------------- 路边

    private static final int DOLLS = 100, UMBRELLA = 101, FIELD = 102;
    /** 脚下换一种地貌就换一组景；上百的是几件凑成的一景 */
    private static final int[][] SCENE = {
            {GhostCut.LAMP_POLE, FIELD, GhostCut.DOOR, FIELD, DOLLS, GhostCut.BANNER, UMBRELLA, FIELD, GhostCut.SEDAN, GhostCut.LAMP_POLE, GhostCut.CHAIR, FIELD, GhostCut.HEAP, GhostCut.DRESSER, GhostCut.HORSE},
            {GhostCut.DOOR, FIELD, GhostCut.DRESSER, GhostCut.LAMP_POLE, DOLLS, GhostCut.CHAIR, FIELD}, {GhostCut.LAMP_POLE, GhostCut.BANNER, FIELD, GhostCut.HORSE, GhostCut.LAMP_POLE, GhostCut.SEDAN, FIELD}, {FIELD, GhostCut.BANNER, FIELD, UMBRELLA, GhostCut.LAMP_POLE},
            {GhostCut.LAMP_POLE, FIELD, GhostCut.DOOR, FIELD, UMBRELLA, GhostCut.CHAIR, DOLLS}, {FIELD, FIELD, GhostCut.HEAP, FIELD, UMBRELLA, FIELD}, {GhostCut.DOOR, GhostCut.LAMP_POLE, GhostCut.SEDAN, GhostCut.HEAP, GhostCut.DRESSER}, {GhostCut.LAMP_POLE, FIELD, GhostCut.HORSE, FIELD, GhostCut.BANNER}};
    private static final float[] SPACE = {470, 450, 440, 400, 430, 330, 470, 470};
    /** 路后沿那一排离脚下这条线多远 */
    private static final float BACK = 92;

    /** 路后头的一排；upon 为真时只画站在石板上的（纸人、伞），得等路面画好再画 */
    void props(Gfx g, View v, Road paths, Road.Slab s, float left, float right, double origin, float dark, boolean upon) {
        gloom = dark;
        if (!upon) rails(g, v, s, left, right, origin);
        float step = 50;
        long i0 = (long) Math.floor((origin + v.camX + left - 460) / step);
        for (long i = i0; (float) (i * (double) step - origin) < v.camX + right + 460; i++) {
            float x = (float) (i * (double) step - origin);
            if (x < s.x0 + (s.joined ? 0 : 170) || x > s.x1 - (s.joins ? 0 : 170)) continue;
            int style = paths == null ? 0 : paths.styleAt(x);
            double at = i * (double) step / SPACE[style], next = (i + 1) * (double) step / SPACE[style];
            if (Math.floor(at) == Math.floor(next)) continue;
            int seed = (int) (i * 23 + 7);
            int[] set = SCENE[style];
            int what = set[(int) Math.floorMod((long) Math.floor(next), (long) set.length)];
            if (upon != (what == DOLLS || what == UMBRELLA)) continue;
            stand(g, what, x, v.sx(x, 0), v.sy(s.at(x), 0) - (upon ? 62 : BACK - 8) + 12 * h(seed + 1), seed);
        }
        if (upon) slits(g, v, s, left, right, origin);
    }

    /** 路后沿的矮竹栏：一段有、一段没有，两头淡出去 */
    private void rails(Gfx g, View v, Road.Slab s, float left, float right, double origin) {
        float k = 1 / GhostCut.RAIL, wide = rail.w * k, tall = rail.h * k, cell = 64;
        long i0 = (long) Math.floor((origin + v.camX + left - 80) / cell);
        begin(g, rail, 0);
        for (long i = i0; (float) (i * (double) cell - origin) < v.camX + right + 80; i++) {
            float a = (float) (i * (double) cell - origin), b = a + cell;
            if (a < s.x0 + (s.joined ? 0 : 60) || b > s.x1 - (s.joins ? 0 : 60)) continue;
            float a0 = fenced(i), a1 = fenced(i + 1);
            if (a0 <= 0 && a1 <= 0) continue;
            double at = i * (double) cell;
            float u0 = (float) (at - wide * Math.floor(at / wide)) / k, u1 = u0 + cell / k, x0 = v.sx(a, 0), x1 = v.sx(b, 0), y0 = v.sy(s.at(a), 0) - GhostCut.WALK, y1 = v.sy(s.at(b), 0) - GhostCut.WALK;
            if (u1 > rail.w) { // 接头处不画，省得扯出一道
                u1 = rail.w;
            }
            int c0 = tone(0.80f, a0), c1 = tone(0.80f, a1);
            quad(x0, y0, x1, y1, x0, y0 + tall, x1, y1 + tall, u0, 0.5f, u1, rail.h - 0.5f, c0, c0);
            int o = (n - 1) * 4;
            col[o + 1] = col[o + 3] = c1;
        }
        end();
    }

    private static float fenced(long i) {
        float n = M.noise(i * 0.085f + 31.7f);
        return M.smooth(0.50f, 0.58f, n);
    }

    /** 路底下那些门：门缝里的光一明一暗，偶尔有影子从后头走过；回头时一齐变红，又一齐灭掉 */
    private void slits(Gfx g, View v, Road.Slab s, float left, float right, double origin) {
        double base = origin % 2800;
        for (float[] d : GhostCut.SLITS) for (int j = -1; j <= 2; j++) {
            float x = (float) (d[0] + j * 2800.0 - base);
            if (x < v.camX + left - 60 || x > v.camX + right + 60 || x < s.x0 + (s.joined ? 0 : 230) || x > s.x1 - (s.joins ? 0 : 230)) continue;
            int seed = (int) (d[0] * 3) + (int) Math.floor((origin + x) / 2800) * 7;
            float y = v.sy(s.at(x), 0), sx = v.sx(x, 0), y0 = y + d[1], y1 = y + d[2], live = 0.62f + 0.38f * M.sin(time * 1.3f + seed), pass = wrap(time * 0.23 + h(seed), 1);
            live *= 1 - 0.85f * M.smooth(0.05f, 0, Math.abs(pass - 0.5f));
            int c = M.mix(0xFF9CC4FF, 0xFFFF3A30, M.smooth(0.1f, 0.5f, hush));
            float a = live * (1 - 0.5f * gloom) * (1 + 0.8f * hush), ym = (y0 + y1) / 2, half = (y1 - y0) / 2;
            g.save();
            g.translate(sx, ym);
            g.affine(0.34f, 0, 0, 1, 0, 0);
            g.glow(0, 0, half * 1.25f, dim(c & 0xFFFFFF, 0.30f * a), true);
            g.restore();
            Mesh m = mesh.begin(g);
            m.additive(true);
            m.line(sx - 2.6f, y0, sx + 2.4f, y1, 2.0f, 2.6f, M.alpha(c, 0.55f * a), M.alpha(c, 0.55f * a));
            m.end();
        }
    }

    private void stand(Gfx g, int what, float wx, float x, float y, int seed) {
        float rel = wx - heroX, k = 0.96f + 0.12f * h(seed + 3);
        boolean flip = h(seed + 5) < 0.4f;
        float side = flip ? -1 : 1, still = 1 - hush;
        int c = tone(0.80f, 0.82f, 0.90f, 1), low = tone(0.62f, 0.65f, 0.78f, 1);
        switch (what) {
            case DOLLS: {
                float turn = M.clamp(-rel / 260, -1, 1) * still, kk = 0.56f * k; // 脸总朝着你；回头时正对着镜头外头
                g.glow(x, y, 120 * k, dim(0x06070E, 0.30f), false);
                for (int i = 0; i < 2; i++) {
                    float dx = (i == 0 ? -56 : 56) * k, sway = 0.018f * M.sin(time * 1.3f + seed + i * 2) * still;
                    begin(g, items, 0);
                    put(i == 0 ? GhostCut.GIRL : GhostCut.BOY, x + dx, y, kk, kk, sway, 0, tone(0.92f, 1), tone(0.74f, 1));
                    end();
                    float q = Math.abs(turn), tall = 224 * kk;
                    int face = (i == 0 ? GhostCut.GIRL_A : GhostCut.BOY_A) + (q < 0.25f ? 2 : q < 0.72f ? 1 : 0);
                    head(g, face, x + dx + sway * tall, y - tall, kk, turn > 0 ? -1 : 1, sway + 0.06f * M.sin(time * 0.9f + seed + i) * still, 0.95f, 1); // 图上是朝左看的
                }
                break;
            }
            case UMBRELLA: { // 伞底下没有人，只有一双鞋：你走近了，它就跟着你走一段
                float go = M.clamp((heroX - wx + 1100) / 1500, 0, 1), walked = 560 * go * go * (1.4f - 0.4f * go), ux = x + walked - 140, pace = walked * 0.055f;
                g.glow(ux, y + 8, 74, dim(0x04050B, 0.42f), false);
                begin(g, items, 0);
                for (int i = 0; i < 2; i++) {
                    float ph = pace + i * M.PI, up = Math.max(0, M.sin(ph)) * 13 * (go < 1 ? 1 : 0), fx = 20 * M.cos(ph) * (go < 1 && go > 0 ? 1 : 0.3f);
                    put(GhostCut.SHOE1, ux + fx, y + 10 - up + 7 * i, 0.60f * k, 0.60f * k, 0.012f * up, 0, tone(0.96f, 1));
                }
                put(GhostCut.PARASOL, ux + 4, y - 138 * k + 5 * M.sin(pace * 2) - 4 * M.sin(time * 1.1f), 0.66f * k, 0.66f * k, 0.52f + 0.07f * M.sin(time * 0.8f + seed) * still, 0, tone(0.92f, 1));
                end();
                break;
            }
            case FIELD: { // 走过去以后，白花在身后一朵朵变红
                begin(g, items, 0);
                int count = 3 + (int) (3 * h(seed + 9));
                for (int i = 0; i < count; i++) {
                    float dx = (i - (count - 1) / 2f) * 78 + 34 * (h(seed + i * 3) - 0.5f), q = M.smooth(-60, 260, heroX - wx - dx - 120 * h(seed + i)), sway = (0.030f * M.sin(time * 1.6f + seed + i * 1.3f) + 0.06f * (1 - M.smooth(0, 190, Math.abs(rel + dx)))) * (1 - 0.8f * hush), kk = (0.46f + 0.24f * h(seed + i * 7)) * k;
                    int t = tone(M.lerp(0.96f, 0.96f, q), M.lerp(0.95f, 0.13f, q), M.lerp(1, 0.16f, q), 1);
                    put(GhostCut.LILY0 + (int) (2.99f * h(seed + i * 5)), x + dx, y + 10 * h(seed + i * 11), kk * (i % 2 == 0 ? 1 : -1), kk, 0, sway, t, tone(0.62f, 0.62f - 0.25f * q, 0.66f - 0.25f * q, 1));
                }
                end();
                float q = M.smooth(0, 200, heroX - wx) * M.smooth(900, 300, heroX - wx);
                if (q > 0.02f) g.glow(x, y - 90, 170, dim(0xC81820, 0.15f * q), true);
                break;
            }
            case GhostCut.LAMP_POLE: {
                float near = M.smooth(60, 300, Math.abs(rel - 20)), kk = 0.86f * k, sway = (0.10f * M.sin(time * 1.3f + seed) + 0.04f * M.sin(time * 2.9f + seed)) * still; // 人到跟前灯就暗，过去了又亮
                float[] r = CUT[what];
                begin(g, items, 0);
                float l = x - side * r[4] * kk, t = y - r[5] * kk;
                quad(l, t, l + side * 163 * kk, t, l, t + 34 * kk, l + side * 163 * kk, t + 34 * kk, r[0], r[1], r[0] + 163, r[1] + 34, c, c);
                quad(l, t + 34 * kk, l + side * 77 * kk, t + 34 * kk, l, y + 6 * kk, l + side * 77 * kk, y + 6 * kk, r[0], r[1] + 34, r[0] + 77, r[1] + r[5] + 6, c, low);
                float hx = l + side * 120 * kk, hy = t + 34 * kk, cs = M.cos(sway), sn = M.sin(sway), x0 = -42 * kk, x1 = 43 * kk, tall = 206 * kk; // 灯笼绕着钩子荡
                quad(hx + side * x0 * cs, hy + x0 * sn * side, hx + side * x1 * cs, hy + x1 * sn * side, hx + side * x0 * cs - tall * sn, hy + x0 * sn * side + tall * cs, hx + side * x1 * cs - tall * sn, hy + x1 * sn * side + tall * cs, r[0] + 78, r[1] + 34, r[0] + 163, r[1] + 240, tone(1, 1), tone(0.95f, 1));
                end();
                float lx = hx - 92 * kk * sn, ly = hy + 92 * kk * cs, f = flame(seed) * (0.14f + 0.86f * near);
                g.glow(lx, ly, 62 * k, dim(0x0A0C18, 0.55f * (1 - f)), false);
                g.glow(lx, ly, 210 * k, dim(0x98A8F0, 0.17f * f), true);
                g.glow(lx, ly, 70 * k, dim(0xF0F0FF, 0.26f * f), true);
                break;
            }
            case GhostCut.BANNER: {
                float[] r = CUT[what];
                float kk = 0.80f * k, tall = r[3] - r[1], wide = r[2] - r[0];
                begin(g, items, 0);
                for (int q = 0; q < 8; q++) { // 一截一截地晃，竿脚不动
                    float v0 = q / 8f, v1 = (q + 1) / 8f, a0 = 10 * M.sin(v0 * M.PI) * M.sin(time * 1.9f - v0 * 3.4f + seed) * still, a1 = 10 * M.sin(v1 * M.PI) * M.sin(time * 1.9f - v1 * 3.4f + seed) * still, l = x - side * r[4] * kk, rr = l + side * wide * kk, t = y - r[5] * kk;
                    quad(l + a0, t + tall * v0 * kk, rr + a0, t + tall * v0 * kk, l + a1, t + tall * v1 * kk, rr + a1, t + tall * v1 * kk, r[0], r[1] + tall * v0, r[2], r[1] + tall * v1, c, low);
                }
                end();
                break;
            }
            case GhostCut.DOOR: { // 门里全黑；你过去的时候，里头有一双眼睛跟着你；回头时，门后头的脸露出来
                float kk = 0.94f * k, look = M.smooth(460, 140, Math.abs(rel)) * (1 - 0.6f * gloom) * still, hx = x + side * (151 - CUT[what][4]) * kk, hy = y - 128 * kk;
                begin(g, items, 0);
                put(what, x, y + 6, kk * side, kk, 0, 0, c, low);
                end();
                if (look > 0.02f) {
                    float blink = M.sin(time * 0.9f + seed) > 0.95f ? 0.1f : 1, to = 5 * M.clamp(-rel / 220, -1, 1);
                    Mesh m = mesh.begin(g);
                    for (int i = -1; i <= 1; i += 2) {
                        m.oval(hx + i * 9 + to, hy, 4.2f, 2.9f * blink, dim(0xE8ECFF, look), dim(0xA8B0E0, look));
                        m.oval(hx + i * 9 + to * 1.3f, hy, 1.5f, 2.4f * blink, dim(0x04040A, look), dim(0x04040A, look));
                    }
                    m.end();
                    g.glow(hx + to, hy, 34, dim(0xB0BCFF, 0.14f * look), true);
                }
                if (hush > 0.2f) head(g, (seed & 1) == 0 ? GhostCut.GIRL_C : GhostCut.BOY_C, hx, hy + 30 * kk, 0.60f * kk, 1, 0, 0.62f, M.smooth(0.2f, 0.7f, hush));
                break;
            }
            case GhostCut.SEDAN: { // 帘子垂着，轿子自己在轻轻地颠
                float kk = 0.80f * k, rock = 0.012f * M.sin(time * 2.6f + seed) * still, hop = 2.4f * Math.abs(M.sin(time * 2.6f + seed)) * still;
                begin(g, items, 0);
                put(what, x, y + 6 - hop, kk, kk, rock, 0, c, low);
                end();
                g.glow(x + 3, y - 112 * kk, 60 * kk, dim(0xFF7048, (0.16f + 0.05f * M.sin(time * 1.7f + seed)) * still * (1 - 0.5f * gloom)), true);
                break;
            }
            case GhostCut.DRESSER: { // 镜子里有张脸，比你先看过来
                float kk = 0.72f * k, mx = x + side * (99 - CUT[what][4]) * kk, my = y + 4 - (CUT[what][5] - 68) * kk, a = Math.max(M.smooth(300, 90, Math.abs(rel)) * 0.55f, M.smooth(0.3f, 0.7f, hush));
                begin(g, items, 0);
                put(what, x, y + 4, kk * side, kk, 0, 0, c, low);
                end();
                if (a > 0.02f) head(g, GhostCut.GIRL_C, mx, my + 33 * kk, 0.74f * kk, 1, 0, 0.58f, a);
                g.glow(mx, my, 52 * kk, dim(0xB8C4F8, 0.16f * (1 - 0.5f * gloom)), true);
                break;
            }
            case GhostCut.HEAP: { // 烧了一半的纸钱：火是冷的
                float kk = 0.62f * k;
                begin(g, items, 0);
                put(what, x, y + 12, kk * side, kk, 0, 0, c, low);
                end();
                for (int i = 0; i < 3; i++) fire(g, x + (i - 1) * 26 * k, y - (i == 1 ? 74 : 50) * kk, (i == 1 ? 17 : 11) * k, seed + i * 3, still * (1 - 0.4f * gloom));
                break;
            }
            default: {
                float kk = 0.72f * k;
                begin(g, items, 0);
                float rock = what == GhostCut.CHAIR ? 0.016f * M.sin(time * 1.9f + seed) * still : 0; // 椅子自己在摇
                put(what, x, y + 4, kk * side, kk, rock, 0, c, low);
                end();
                if (what == GhostCut.HORSE && hush > 0.2f) g.glow(x + side * 109 * kk, y + 4 - 196 * kk, 12, dim(0xFF3020, 0.9f * hush), true);
            }
        }
    }

    // ---------------------------------------------------------------- 浮台、断口

    void isle(Gfx g, View v, Road.Slab s, float dark) {
        gloom = dark;
        float wide = s.x1 - s.x0, x = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press - s.drop, 0);
        int cut = wide < 380 ? GhostCut.ISLE_SMALL : wide < 620 ? GhostCut.ISLE_MID : GhostCut.ISLE_BIG;
        float[] r = CUT[cut];
        float kx = (wide + 18) / (r[2] - r[0]), ky = M.clamp(kx, 0.80f, 1.12f);
        begin(g, items, 0);
        put(cut, x, y, s.seed < 0.5f && cut != GhostCut.ISLE_MID ? -kx : kx, ky, 0, 0, tone(1, 1), tone(0.80f, 0.82f, 0.92f, 1));
        end();
        if (cut == GhostCut.ISLE_BIG) g.glow(x + (s.seed < 0.5f ? -4 : 4) * kx, y + 128 * ky, 60, dim(0x9CC4FF, 0.22f * (0.7f + 0.3f * M.sin(time * 1.4f + s.seed * 9)) * (1 - hush)), true); // 门缝里漏一点光
    }

    /** 断口：底下是黑水，水里立着半截纸人，仰着脸看你过去 */
    void pit(Gfx g, float x0, float y0, float x1, float y1, float dark) {
        gloom = dark;
        float top = Math.max(y0, y1), wide = x1 - x0 - 300, mx = (x0 + x1) / 2;
        Mesh m = mesh.begin(g);
        m.quad(x0, y0 + 70, x1, y1 + 70, x1, top + 300, x0, top + 300, dim(0x10132A, 0), dim(0x10132A, 0), dim(0x10132A, 0.90f), dim(0x10132A, 0.90f));
        m.quad(x0, top + 300, x1, top + 300, x1, top + 1000, x0, top + 1000, dim(0x10132A, 0.90f), dim(0x10132A, 0.90f), dim(0x05060E, 1), dim(0x05060E, 1));
        m.end();
        if (wide < 90) return;
        int seed = (int) (wide * 3);
        float k = 0.62f, sink = 16 * M.sin(time * 0.6f + seed) + 50 * hush, y = top + 300 + sink;
        boolean girl = (seed & 1) == 0;
        begin(g, items, 0);
        float[] r = CUT[girl ? GhostCut.GIRL : GhostCut.BOY];
        float l = mx - r[4] * k, rr = l + (r[2] - r[0]) * k, t = y - r[5] * k, cutoff = 0.62f, tall = r[3] - r[1]; // 下半身没在水里
        quad(l, t, rr, t, l, t + tall * cutoff * k, rr, t + tall * cutoff * k, r[0], r[1], r[2], r[1] + tall * cutoff, tone(0.66f, 0.70f, 0.86f, 1), tone(0.24f, 0.28f, 0.46f, 0));
        end();
        head(g, girl ? GhostCut.GIRL_C : GhostCut.BOY_C, mx, y - 224 * k, k, 1, 0.05f * M.sin(time * 0.5f), 0.70f, 1);
        for (int i = 0; i < 4; i++) g.glow(M.lerp(x0, x1, (i + 0.5f) / 4) + 20 * M.sin(time * 0.5f + i), top + 300 + 30 * h(i), 150, dim(0x6A6CA0, 0.20f), false);
    }

    // ---------------------------------------------------------------- 近处

    private static final int MONEY = 13, ASHES = 10, FIRES = 3, MOTHS = 6;

    /** 空里飘着的：纸钱是往上走的，灰也是；几只纸蝴蝶；两三团鬼火不远不近地跟着 */
    void motes(Gfx g, float w, float ht, double scroll, float lift, float dark) {
        gloom = dark;
        begin(g, items, 0);
        for (int i = 0; i < MONEY + ASHES; i++) {
            boolean ash = i >= MONEY;
            float par = 0.45f + 0.9f * h(i * 9 + 4), x = wrap(h(i * 11 + 2) * (w + 220) * 5 - scroll * par * 0.55 - time * 26 * par, w + 220) - 110 + 30 * M.sin(time * 0.8f + i * 1.9f);
            float y = wrap(h(i * 13 + 5) * (ht + 120) * 5 - time * (ash ? 30 : 46) * (0.5 + 0.7 * par) * (1 - 0.9 * hush) + lift * par, ht + 120) - 60;
            float flat = M.sin(time * (1.5f + h(i + 23)) + i * 1.3f), turn = time * (0.5f + 0.9f * h(i + 21)) * (h(i + 22) < 0.5f ? -1 : 1) + i, kk = (ash ? 0.34f : 0.44f) * par, open = Math.abs(flat);
            int cut = ash ? GhostCut.ASH0 + (i & 1) : open > 0.7f ? GhostCut.COIN0 : open > 0.35f ? GhostCut.COIN1 : GhostCut.COIN2; // 翻着面：正着、斜着、侧着三张
            put(cut, x, y, kk * (flat < 0 ? -1 : 1), kk, turn, 0, tone(ash ? 0.72f : 0.80f + 0.20f * flat, ash ? 0.85f : 0.96f));
        }
        for (int i = 0; i < MOTHS; i++) { // 纸蝴蝶：扑几下，滑一段
            float par = 0.6f + 0.5f * h(i * 7 + 3), x = wrap(h(i * 17 + 6) * (w + 300) * 4 - scroll * par * 0.45 + 90 * Math.sin(time * 0.37 + i * 2), w + 300) - 150, y = 190 + 200 * h(i * 5 + 8) + lift * par * 0.4f + 40 * M.sin(time * 0.71f + i * 1.7f);
            float beat = wrap(time * (3.2 + h(i)) + h(i + 50), 1), flap = M.sin(time * 0.5f + i) > 0.3f ? 0.1f : Math.abs(beat * 2 - 1);
            int cut = GhostCut.MOTH0 + (flap < 0.36f ? 0 : flap < 0.72f ? 1 : 2);
            put(cut, x, y - 5 * flap, 0.46f * par, 0.46f * par, 0.22f * M.sin(time * 0.9f + i), 0, tone(0.96f, 0.95f, 1, 1));
        }
        end();
        for (int i = 0; i < FIRES; i++) {
            float par = 0.34f + 0.5f * h(i * 7 + 1), x = wrap((i + 0.6 * h(i * 17 + 3)) * (w + 500) / FIRES - scroll * par * 0.5 + 70 * Math.sin(time * 0.43 + i * 2), w + 500) - 250, y = 290 + 150 * h(i * 5 + 2) + lift * par * 0.4f + 26 * M.sin(time * 0.9f + i * 1.7f);
            fire(g, x, y, 14 + 12 * par, i, (1 - 0.85f * hush) * (1 - 0.4f * gloom));
        }
    }

    private void fire(Gfx g, float x, float y, float r, int seed, float a) {
        g.glow(x, y, r * 3.6f, M.alpha(0xFF5A78F0, 0.22f * a), true);
        Mesh m = mesh.begin(g);
        m.additive(true);
        for (int p = 0; p < 2; p++) {
            float k = p == 0 ? 1 : 0.55f, px = x, py = y + r * 0.5f, pw = r * 0.44f * k;
            int c = p == 0 ? 0xFF5C7CF0 : 0xFFE4ECFF;
            m.disc(x, y + r * 0.25f, r * 0.40f * k, M.alpha(c, 0.45f * a));
            for (int j = 1; j <= 7; j++) { // 一条往上舔的尾巴
                float u = j / 7f, nx = x + (3 + 9 * u) * M.sin(time * 6.5f - u * 4 + seed * 2) * u * r / 18, ny = y + r * 0.4f - r * 2.9f * k * u, nw = r * 0.44f * k * (1 - u) * (1 + 0.9f * u);
                m.line(px, py, nx, ny, pw * 2, nw * 2, M.alpha(c, 0.50f * a * (1 - u * 0.6f)), M.alpha(c, 0.50f * a * (1 - u)));
                px = nx;
                py = ny;
                pw = nw;
            }
        }
        m.end();
        g.glow(x, y + r * 0.2f, r * 0.8f, M.alpha(0xFFF0F4FF, 0.65f * a), true);
    }

    /** 贴着镜头掠过去的：彼岸花的黑影 */
    void front(Gfx g, float w, float ht, double scroll, float drop, float dark) {
        gloom = dark;
        double px = scroll * 1.5;
        float gap = 620;
        long i0 = (long) Math.floor(px / gap) - 1;
        begin(g, items, 0x07080F);
        for (long i = i0; (float) (i * (double) gap - px) < w + 400; i++) {
            int seed = (int) (i * 37 + 11);
            if (h(seed) < 0.56f) continue;
            float x = (float) (i * (double) gap - px) + h(seed + 2) * 300, k = 0.95f + 0.3f * h(seed + 3);
            put(GhostCut.LILY0 + (int) (1.99f * h(seed + 1)), x, ht + 190 + 50 * h(seed + 4) + Math.max(drop, -10), h(seed + 5) < 0.5f ? k : -k, k, 0, 0.03f * M.sin(time * 1.4f + seed), tone(0.05f, 0.05f, 0.09f, 0.97f));
        }
        end();
        if (hush > 0.01f) { // 回头：四边压下来
            Mesh m = mesh.begin(g);
            int k0 = M.alpha(0xFF030309, 0.66f * hush), k1 = 0x00030309;
            m.quad(0, 0, w, 0, w, 150, 0, 150, M.alpha(k0, 0.4f * hush), M.alpha(k0, 0.4f * hush), k1, k1);
            m.quad(0, ht - 190, w, ht - 190, w, ht, 0, ht, k1, k1, k0, k0);
            m.quad(0, 0, 260, 0, 260, ht, 0, ht, k0, k1, k1, k0);
            m.quad(w - 260, 0, w, 0, w, ht, w - 260, ht, k1, k0, k0, k1);
            m.end();
        }
    }
}
