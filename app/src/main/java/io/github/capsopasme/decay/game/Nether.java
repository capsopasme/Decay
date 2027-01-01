package io.github.capsopasme.decay.game;

/**
 * 鬼域：一场没有声音的冥婚。黑水边上，满岸白灯，远处的山是一个睡着的女人，月亮悬在她唇上。
 * 诡异不靠血，靠“有一样东西不对”：水里照得见岸上没有的人；迎亲的队伍逆着你走；纸人的脸总朝着你；
 * 油纸伞底下只有一双绣鞋在走；纸钱是往上飘的；你走过去以后，白花在身后一朵朵变红。
 * 每隔十几秒有一次「回头」：乐声断掉，灯一齐暗，队伍站住，都转过脸来，山睁开了眼。
 * 摆放和别处一样归 {@link Land} 调度，这里只管鬼域自己这一份。
 */
final class Nether {
    private final Tex far, eye, mid, items;
    private final Mesh mesh = new Mesh();
    private static final float[][] CUT = GhostCut.ITEMS;
    /** 远景里的月亮、两只眼睛、掌心那座塔（按 1792 宽） */
    private static final float MOON_X = 985, MOON_Y = 176, EYE0_X = 765, EYE0_Y = 332, EYE1_X = 766, EYE1_Y = 484;
    /** 水岸在画面上多高；中景缩成几成 */
    private static final float SHORE = 454, MID_K = 0.80f;

    /** 天地的钟（时停时不走）；人在哪儿；大招那一刻的暗 */
    private float time, heroX = -9999, gloom;
    /** 回头：离下一回还有多久、这一回演了多久（负的是没在演）；此刻有几分 */
    private float wait = 9, stare = -1;
    float hush;
    private boolean struck;
    private int turns;

    Nether(Assets.Loader l) {
        far = l.load("ghost_far");
        eye = l.load("ghost_eye");
        mid = l.load("ghost_mid");
        items = l.load("s_ghost");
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

    private static final float STARE = 2.0f;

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
        float l = -r[6] * kx, rr = (r[2] - r[0] - r[6]) * kx, t = -r[4] * ky, b = (r[3] - r[1] - r[4]) * ky, s = M.sin(rot), k = M.cos(rot);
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
        return (0.86f + 0.14f * M.sin(time * 7.3f + seed) * M.sin(time * 4.1f + seed * 2)) * (1 - 0.90f * hush) * (1 - 0.55f * gloom);
    }

    // ---------------------------------------------------------------- 远处

    void back(Gfx g, float w, float ht, double scroll, float lift, float dark) {
        gloom = dark;
        float k = w * 1.14f / far.w, fw = far.w * k, fh = far.h * k, pan = (fw - w) * (0.5f - 0.5f * (float) Math.cos(scroll / 26000.0)), top = -(fh - ht) * 0.33f + lift * 0.03f, x0 = -pan;
        float night = 1 - 0.26f * hush;
        begin(g, far, 0);
        box(x0, top, x0 + fw, top + fh, 0, 0, far.w, far.h, tone(night, 1), tone(night, 1));
        end();
        if (top + fh < ht) g.rect(0, top + fh - 1, w, ht, dim(0x0A161B, 1));
        moon(g, x0 + MOON_X * k, top + MOON_Y * k, k);
        wake(g, x0, top, k, w);
        water(g, w, ht, lift, x0 + MOON_X * k, scroll);
        shore(g, w, scroll, lift);
        march(g, w, scroll, lift);
        drift(g, w, scroll, lift);
        haze(g, w, lift, scroll);
    }

    private void moon(Gfx g, float x, float y, float k) {
        float p = 0.9f + 0.1f * M.sin(time * 0.6f);
        g.glow(x, y, 300 * k, dim(0xA8E0CC, 0.15f * p * (1 - 0.6f * hush)), true);
        g.glow(x, y, 120 * k, dim(0xE8FFF0, 0.06f * p * (1 - 0.6f * hush)), true);
        if (hush > 0.01f) g.glow(x, y, 120 * k, dim(0xB01810, 0.55f * hush), true); // 回头的那一下，月亮也红一红
    }

    /** 山睁眼：先半睁，再全睁，瞳仁跟着人 */
    private void wake(Gfx g, float x0, float top, float k, float w) {
        if (hush < 0.02f) return;
        float[] e = GhostCut.EYE;
        float l = x0 + e[0] * k, t = top + e[1] * k, r = x0 + e[2] * k, b = top + e[3] * k, half = eye.h / 2f, open = M.smooth(0.45f, 0.85f, hush);
        begin(g, eye, 0);
        box(l, t, r, b, 0, 0.5f, eye.w, half - 0.5f, tone(1, M.smooth(0.02f, 0.4f, hush)), tone(1, M.smooth(0.02f, 0.4f, hush)));
        if (open > 0) box(l, t, r, b, 0, half + 0.5f, eye.w, eye.h - 0.5f, tone(1, open), tone(1, open));
        end();
        if (open <= 0) return;
        float aim = M.clamp((w * 0.27f - (l + r) / 2) / 500, -1, 1);
        Mesh m = mesh.begin(g);
        for (int i = 0; i < 2; i++) {
            float ex = x0 + (i == 0 ? EYE0_X : EYE1_X) * k + 7 * aim * k, ey = top + (i == 0 ? EYE0_Y : EYE1_Y) * k + 8 * k, s = (i == 0 ? 1 : 0.9f) * k * open;
            m.oval(ex, ey, 11 * s, 15 * s, dim(0x0A1012, open), dim(0x1C0808, open));
            m.disc(ex - 3 * s, ey - 6 * s, 2.4f * s, dim(0xF4FFF4, 0.9f * open));
        }
        m.end();
    }

    /** 黑水：天光压在岸边，越近越黑；一道碎月亮 */
    private void water(Gfx g, float w, float ht, float lift, float mx, double scroll) {
        float y = SHORE + lift * 0.12f;
        Mesh m = mesh.begin(g);
        m.quad(0, y - 46, w, y - 46, w, y, 0, y, dim(0x4E7C74, 0), dim(0x4E7C74, 0), dim(0x4E7C74, 0.85f), dim(0x4E7C74, 0.85f));
        m.quad(0, y, w, y, w, y + 90, 0, y + 90, dim(0x3F6A66, 1), dim(0x3F6A66, 1), dim(0x1B3638, 1), dim(0x1B3638, 1));
        m.quad(0, y + 90, w, y + 90, w, Math.max(ht, y + 360), 0, Math.max(ht, y + 360), dim(0x1B3638, 1), dim(0x1B3638, 1), dim(0x060D10, 1), dim(0x060D10, 1));
        m.end();
        m = mesh.begin(g);
        m.additive(true);
        float dull = (1 - 0.7f * hush) * (1 - 0.6f * gloom);
        for (int i = 0; i < 26; i++) { // 月影
            float u = i / 26f, yy = y + 3 + 190 * u * (0.4f + 0.6f * u), wide = (26 + 90 * u) * (0.45f + 0.55f * h(i * 7 + (int) (time * 2.2f + i * 0.37f) * 13)), ox = 12 * M.sin(time * 1.9f + i * 1.7f) * (0.3f + u);
            m.line(mx + ox - wide, yy, mx + ox, yy, 0.4f, 2.4f + 2 * u, M.alpha(0xFFBFEBD8, 0), M.alpha(0xFFBFEBD8, 0.34f * (1 - 0.6f * u) * dull));
            m.line(mx + ox, yy, mx + ox + wide, yy, 2.4f + 2 * u, 0.4f, M.alpha(0xFFBFEBD8, 0.34f * (1 - 0.6f * u) * dull), M.alpha(0xFFBFEBD8, 0));
        }
        for (int i = 0; i < 20; i++) { // 远远近近的几道细纹
            float u = h(i * 5 + 1), yy = y + 8 + 180 * u * u, x = wrap(h(i * 3 + 2) * (w + 400) * 5 - scroll * (0.12 + 0.12 * u) + time * 6, w + 400) - 200, l = 40 + 90 * h(i + 9);
            m.line(x - l, yy, x + l, yy, 0.5f, 0.5f + 1.4f * u, M.alpha(0xFF8CC8B8, 0), M.alpha(0xFF8CC8B8, 0.16f * dull));
        }
        m.end();
    }

    private void shore(Gfx g, float w, double scroll, float lift) {
        float tw = mid.w * MID_K, y = SHORE + lift * 0.12f, top = y - GhostCut.WATER * MID_K, split = GhostCut.WATER;
        double px = scroll * 0.10;
        long i0 = (long) Math.floor(px / tw);
        begin(g, mid, 0);
        for (long i = i0; (float) (i * (double) tw - px) < w; i++) {
            float x = (float) (i * (double) tw - px);
            int c = tone(1 - 0.35f * hush, 1);
            box(x, top, x + tw, y, 0, 0, mid.w, split, c, c);
            for (int j = 0; j < 11; j++) { // 倒影：一条条错开，水才是活的；回头时水面忽然平得像镜子
                float v0 = split + j * (mid.h - split) / 11f, v1 = split + (j + 1) * (mid.h - split) / 11f, sway = (0.8f + 0.55f * j) * M.sin(time * 1.7f - j * 1.1f) * (1 - hush), a = 0.92f + 0.4f * hush;
                box(x + sway, top + v0 * MID_K, x + tw + sway, top + v1 * MID_K, 0, v0, mid.w, v1, tone(1 + 0.5f * hush, a), tone(1 + 0.5f * hush, a));
            }
        }
        end();
    }

    private static final int WALKERS = 11;
    private static final int[] BODY = {GhostCut.W_LAMP, GhostCut.W_LAMP, GhostCut.W_HORN, GhostCut.W_HORN, GhostCut.W_BEARER, GhostCut.W_SEDAN, GhostCut.W_BEARER, GhostCut.W_LAMP, GhostCut.W_LAMP, GhostCut.W_HORN, GhostCut.W_BEARER};
    private static final float[] PLACE = {0, 62, 132, 186, 246, 318, 392, 462, 520, 584, 640};
    /** 队伍自己走了多远（回头时站住） */
    private double marched;
    private float stepAt;

    /** 对岸迎亲的队伍：逆着你走。红轿子、白灯笼，没有声音 */
    private void march(Gfx g, float w, double scroll, float lift) {
        float dt = M.clamp(time - stepAt, 0, 0.1f), y = SHORE + lift * 0.12f - 5, k = 0.43f;
        stepAt = time;
        marched += dt * 30 * (1 - hush);
        double span = 3300;
        float x0 = wrap(900 - scroll * 0.10 - marched, span) - 800, stroll = (float) (marched * 0.16 % (Math.PI * 200));
        if (x0 > w + 60) return;
        for (int pass = 0; pass < 2; pass++) { // 先倒影再真身
            begin(g, items, pass == 0 ? 0 : M.mix(0xFF000000, dim(0x35595A, 1), 0.22f) & 0xFFFFFF);
            for (int i = 0; i < WALKERS; i++) {
                float x = x0 + PLACE[i], beat = stroll + i * 1.9f, bob = 2.2f * Math.abs(M.sin(beat)) * (1 - hush), a = pass == 0 ? 0.34f : 1, kk = BODY[i] == GhostCut.W_SEDAN ? k * 1.05f : k, up = pass == 0 ? -1 : 1;
                if (x < -90 || x > w + 90) continue;
                int c = tone(0.86f - 0.3f * hush, a);
                put(BODY[i], x + (pass == 0 ? 2.5f * M.sin(time * 2 + i) * (1 - hush) : 0), y - up * bob + (pass == 0 ? 10 : 0), kk, kk * up, 0, 0.02f * M.sin(beat) * (1 - hush), c);
                if (BODY[i] == GhostCut.W_SEDAN) continue;
                float tall = CUT[BODY[i]][4] * k * (BODY[i] == GhostCut.W_LAMP ? 0.66f : 1), hx = BODY[i] == GhostCut.W_LAMP ? 2 : BODY[i] == GhostCut.W_HORN ? 1 : 0;
                int face = (i & 1) == 0 ? GhostCut.HEAD_GIRL_A : GhostCut.HEAD_BOY_A;
                face += hush > 0.66f ? 2 : hush > 0.25f ? 1 : 0; // 走着的时候看前头，回头时转过脸来
                put(face, x + hx, y - up * (tall + bob + 6) + (pass == 0 ? 10 : 0), k * 0.50f, k * 0.50f * up, 0, 0, tone(1, a));
            }
            end();
        }
        for (int i = 0; i < WALKERS; i++) {
            float x = x0 + PLACE[i];
            if (x < -90 || x > w + 90) continue;
            if (BODY[i] == GhostCut.W_LAMP) {
                float f = flame(i * 5);
                g.glow(x - 31, y - 91, 34, dim(0xE8FFE8, 0.34f * f), true);
                g.glow(x - 31, y + 96, 26, dim(0xC8F0DC, 0.14f * f), true);
            } else if (BODY[i] == GhostCut.W_SEDAN) for (int s = -1; s <= 1; s += 2) g.glow(x + s * 30, y - 62, 20, dim(0xFF5038, 0.40f * flame(i)), true);
        }
    }

    /** 水上漂着的河灯 */
    private void drift(Gfx g, float w, double scroll, float lift) {
        float y0 = SHORE + lift * 0.14f;
        Mesh m = mesh.begin(g);
        for (int i = 0; i < 13; i++) {
            float u = h(i * 7 + 1), y = y0 + 16 + 150 * u * u, k = 0.5f + 0.8f * u, x = wrap(h(i * 11 + 3) * (w + 300) * 6 - scroll * (0.11 + 0.13 * u) - time * (4 + 6 * u), w + 300) - 150, r = 9 * k, b = 1.3f * M.sin(time * 1.4f + i * 2);
            int paper = (i % 4) == 0 ? dim(0xC83A2C, 1) : dim(0xE4EEDC, 1), low = (i % 4) == 0 ? dim(0x6A1814, 1) : dim(0x8FAA9C, 1);
            m.quad(x - r * 0.72f, y - r * 1.25f + b, x + r * 0.72f, y - r * 1.25f + b, x + r, y + b, x - r, y + b, paper, paper, low, low);
            m.tri(x - r * 1.6f, y + b - r * 0.5f, x - r * 0.6f, y + b + 2, x - r * 0.8f, y + b - 1, low);
            m.tri(x + r * 1.6f, y + b - r * 0.5f, x + r * 0.6f, y + b + 2, x + r * 0.8f, y + b - 1, low);
        }
        m.end();
        for (int i = 0; i < 13; i++) {
            float u = h(i * 7 + 1), y = y0 + 16 + 150 * u * u, k = 0.5f + 0.8f * u, x = wrap(h(i * 11 + 3) * (w + 300) * 6 - scroll * (0.11 + 0.13 * u) - time * (4 + 6 * u), w + 300) - 150, f = flame(i * 3);
            int c = (i % 4) == 0 ? 0xFF6A48 : 0xD8FFE4;
            g.glow(x, y - 7 * k, 30 * k, dim(c, 0.42f * f), true);
            g.glow(x, y + 16 * k, 22 * k, dim(c, 0.20f * f), true);
        }
    }

    /** 水面上贴着走的雾，一条一条 */
    private void haze(Gfx g, float w, float lift, double scroll) {
        float y = SHORE + lift * 0.16f;
        for (int i = 0; i < 9; i++) {
            float u = h(i * 13 + 4), x = wrap(h(i * 5 + 8) * (w + 900) * 3 - scroll * (0.12 + 0.14 * u) - time * (9 + 9 * u), w + 900) - 450;
            g.save();
            g.translate(x, y - 24 + 150 * u);
            g.affine(1, 0, 0, 0.16f, 0, 0);
            g.glow(0, 0, 330 + 160 * h(i + 31), dim(0x8FB8AC, 0.20f + 0.10f * M.sin(time * 0.4f + i)), false);
            g.restore();
        }
    }

    // ---------------------------------------------------------------- 路边

    private static final int PLAIN = 0, DOLLS = 100, UMBRELLA = 101, FIELD = 102;
    /** 脚下换一种地貌就换一组景；上百的是几件凑成的一景 */
    private static final int[][] SCENE = {
            {GhostCut.LAMP_POLE, FIELD, GhostCut.WILLOW, DOLLS, GhostCut.LAMP_POLE, GhostCut.BANNER, FIELD, UMBRELLA, GhostCut.LAMP_POLE, GhostCut.DOOR, FIELD, GhostCut.WILLOW, GhostCut.CHAIR, GhostCut.LAMP_POLE, GhostCut.DRESSER},
            {GhostCut.DOOR, FIELD, GhostCut.DRESSER, DOLLS, GhostCut.CHAIR, GhostCut.LAMP_POLE}, {GhostCut.LAMP_POLE, GhostCut.BANNER, GhostCut.LAMP_POLE, DOLLS}, {GhostCut.WILLOW, FIELD, GhostCut.WILLOW, UMBRELLA},
            {DOLLS, GhostCut.LAMP_POLE, FIELD, UMBRELLA}, {FIELD, FIELD, UMBRELLA, FIELD}, {GhostCut.DOOR, GhostCut.LAMP_POLE, GhostCut.DRESSER, GhostCut.LAMP_POLE, GhostCut.CHAIR}, {GhostCut.LAMP_POLE, GhostCut.ROCKS}};
    private static final float[] SPACE = {400, 380, 300, 330, 280, 250, 360, 420};
    /** 路后沿那一排离脚下这条线多远 */
    private static final float BACK = 96;

    /** 路后头的一排；upon 为真时只画站在石板上的（纸人、伞），得等路面画好再画 */
    void props(Gfx g, View v, Road paths, Road.Slab s, float left, float right, double origin, float dark, boolean upon) {
        gloom = dark;
        float step = 50;
        long i0 = (long) Math.floor((origin + v.camX + left - 460) / step);
        for (long i = i0; (float) (i * (double) step - origin) < v.camX + right + 460; i++) {
            float x = (float) (i * (double) step - origin);
            if (x < s.x0 + (s.joined ? 0 : 150) || x > s.x1 - (s.joins ? 0 : 150)) continue;
            int style = paths == null ? 0 : paths.styleAt(x);
            double at = i * (double) step / SPACE[style], next = (i + 1) * (double) step / SPACE[style];
            if (Math.floor(at) == Math.floor(next)) continue;
            int seed = (int) (i * 23 + 7);
            int[] set = SCENE[style];
            int what = set[(int) Math.floorMod((long) Math.floor(next), (long) set.length)];
            if (upon != (what == DOLLS || what == UMBRELLA)) continue;
            stand(g, what, x, v.sx(x, 0), v.sy(s.at(x), 0) - (upon ? 66 : BACK - 10) + 14 * h(seed + 1), seed);
        }
    }

    private void stand(Gfx g, int what, float wx, float x, float y, int seed) {
        float rel = wx - heroX, k = 1.0f + 0.16f * h(seed + 3);
        boolean flip = h(seed + 5) < 0.4f;
        float side = flip ? -1 : 1, gust = 0.5f + 0.5f * M.sin(time * 0.5f + seed);
        int c = tone(0.92f, 1);
        switch (what) {
            case DOLLS: {
                begin(g, items, 0);
                float turn = M.clamp(-rel / 260, -1, 1) * (1 - hush); // 脸总朝着你；回头时正对着镜头外头
                for (int i = 0; i < 2; i++) {
                    float dx = (i == 0 ? -62 : 62) * k, sway = 0.016f * M.sin(time * 1.3f + seed + i * 2) * (1 - hush), kk = 0.92f * k;
                    put(i == 0 ? GhostCut.DOLL_GIRL : GhostCut.DOLL_BOY, x + dx, y, kk, kk, sway, 0, c);
                    int base = i == 0 ? GhostCut.HEAD_GIRL_A : GhostCut.HEAD_BOY_A;
                    float q = Math.abs(turn), face = q < 0.25f ? 2 : q < 0.72f ? 1 : 0, tall = CUT[i == 0 ? GhostCut.DOLL_GIRL : GhostCut.DOLL_BOY][4] * kk + 26 * k;
                    put(base + (int) face, x + dx + sway * tall, y - tall, kk * (turn > 0 ? -1 : 1), kk, sway + 0.05f * M.sin(time * 0.9f + seed + i), 0, tone(1, 1)); // 图上是朝左看的
                }
                end();
                if (hush > 0.45f) { // 纸人扎好了不点睛；回头的那一下，眼睛自己点上了
                    Mesh m = mesh.begin(g);
                    float a = M.smooth(0.45f, 0.75f, hush);
                    for (int i = 0; i < 4; i++) {
                        float kk = 0.92f * k, hx = x + (i < 2 ? -62 : 62) * k + (i % 2 == 0 ? -12.5f : 12.5f) * kk, hy = y - CUT[i < 2 ? GhostCut.DOLL_GIRL : GhostCut.DOLL_BOY][4] * kk - 26 * k - 4 * kk, to = M.clamp(-rel / 220, -1, 1) * 2.4f;
                        m.oval(hx + to, hy, 3.7f * kk, 4.9f * kk, dim(0x06080A, a), dim(0x06080A, a));
                        m.disc(hx + to - 1.2f, hy - 1.8f, 1.1f, dim(0xFFFFFF, 0.9f * a));
                    }
                    m.end();
                }
                break;
            }
            case UMBRELLA: { // 伞底下没有人，只有一双鞋：你走近了，它就跟着你走一段
                float go = M.clamp((heroX - wx + 1100) / 1500, 0, 1), walked = 560 * go * go * (1.4f - 0.4f * go), ux = x + walked - 140, pace = walked * 0.055f, still = 1 - hush;
                begin(g, items, 0);
                for (int i = 0; i < 2; i++) {
                    float ph = pace + i * M.PI, up = Math.max(0, M.sin(ph)) * 13 * (go < 1 ? 1 : 0), fx = 22 * M.cos(ph) * (go < 1 && go > 0 ? 1 : 0.3f);
                    put(GhostCut.SLIPPER, ux + fx, y + 8 - up + 7 * i, -0.62f * k, 0.62f * k, -0.012f * up, 0, tone(1, 1));
                }
                put(GhostCut.PARASOL, ux + 4, y - 178 * k + 5 * M.sin(pace * 2) - 4 * M.sin(time * 1.1f), 1.05f * k, 1.05f * k, 0.10f * M.sin(time * 0.8f + seed) * still + 0.07f, 0, tone(0.95f, 1));
                end();
                g.glow(ux, y + 6, 70, dim(0x04090B, 0.34f), false);
                break;
            }
            case FIELD: { // 走过去以后，白花在身后一朵朵变红
                begin(g, items, 0);
                int count = 3 + (int) (3 * h(seed + 9));
                for (int i = 0; i < count; i++) {
                    float dx = (i - (count - 1) / 2f) * 74 + 30 * (h(seed + i * 3) - 0.5f), q = M.smooth(-60, 260, heroX - wx - dx - 120 * h(seed + i)), sway = (0.030f * M.sin(time * 1.6f + seed + i * 1.3f) + 0.06f * (1 - M.smooth(0, 190, Math.abs(rel + dx)))) * (1 - 0.8f * hush), kk = (0.78f + 0.4f * h(seed + i * 7)) * k;
                    int t = tone(M.lerp(0.98f, 0.92f, q), M.lerp(1, 0.10f, q), M.lerp(0.98f, 0.11f, q), 1);
                    put(h(seed + i * 5) < 0.5f ? GhostCut.LILY_A : GhostCut.LILY_B, x + dx, y + 8 * h(seed + i * 11), kk * (i % 2 == 0 ? 1 : -1), kk, 0, sway, t, tone(0.9f, 0.9f - 0.3f * q, 0.9f - 0.3f * q, 1));
                }
                end();
                float q = M.smooth(0, 200, heroX - wx) * M.smooth(900, 300, heroX - wx);
                if (q > 0.02f) g.glow(x, y - 110, 190, dim(0xC01810, 0.15f * q), true);
                break;
            }
            case GhostCut.LAMP_POLE: {
                float sway = 0.018f * M.sin(time * 0.9f + seed) * (1 - hush), near = M.smooth(60, 300, Math.abs(rel - 20)); // 人到跟前灯就暗，过去了又亮
                begin(g, items, 0);
                put(what, x, y, k * side, k, 0, sway, c);
                end();
                float[] r = CUT[what];
                float lx = x + side * k * (130 - r[6]) + sway * 290 * k, ly = y - k * (r[4] - 92), f = flame(seed) * (0.16f + 0.84f * near);
                g.glow(lx, ly, 46 * k, dim(0x060C0E, 0.62f * (1 - f)), false);
                g.glow(lx, ly, 200 * k, dim(0xA8E4CC, 0.17f * f), true);
                g.glow(lx, ly, 62 * k, dim(0xD8FFEC, 0.20f * f), true);
                g.glow(lx - 20 * side, y + 34, 120 * k, dim(0xA8DCC8, 0.10f * f), true);
                break;
            }
            case GhostCut.WILLOW: { // 头发一样的柳条：风停了它还在动
                begin(g, items, 0);
                float[] r = CUT[what];
                float wide = r[2] - r[0], tall = r[3] - r[1], big = 1.12f * k;
                int cols = 8;
                for (int j = 0; j < cols; j++) for (int q = 0; q < 2; q++) { // 一列一列各晃各的，梢头晃得多
                    float u0 = j / (float) cols, u1 = (j + 1) / (float) cols, m0 = q == 0 ? 0 : 0.40f, m1 = q == 0 ? 0.40f : 1;
                    float x0 = x + side * big * (wide * u0 - r[6]), x1 = x + side * big * (wide * u1 - r[6]), y0 = y - big * (r[4] - tall * m0), y1 = y - big * (r[4] - tall * m1);
                    float a0 = hair(u0, m0, seed), a1 = hair(u1, m0, seed), b0 = hair(u0, m1, seed), b1 = hair(u1, m1, seed);
                    quad(x0 + a0, y0, x1 + a1, y0, x0 + b0, y1, x1 + b1, y1, r[0] + wide * u0, r[1] + tall * m0, r[0] + wide * u1, r[1] + tall * m1, tone(0.9f, 1), tone(0.9f, 1));
                }
                end();
                break;
            }
            case GhostCut.BANNER: {
                begin(g, items, 0);
                float[] r = CUT[what];
                float wide = r[2] - r[0], tall = r[3] - r[1];
                put(what, x, y, k * side, k, 0, 0, tone(0.9f, 0)); // 占个位，旗分条画
                n = 0;
                int cols = 9;
                for (int j = 0; j < cols; j++) {
                    float u0 = j / (float) cols, u1 = (j + 1) / (float) cols, w0 = Math.max(0, u0 - 0.2f), w1 = Math.max(0, u1 - 0.2f), cut = 0.42f;
                    float a0 = 26 * w0 * M.sin(time * 4.4f - u0 * 6 + seed) * (0.5f + gust) * (1 - hush), a1 = 26 * w1 * M.sin(time * 4.4f - u1 * 6 + seed) * (0.5f + gust) * (1 - hush);
                    float x0 = x + side * k * (wide * u0 - r[6]), x1 = x + side * k * (wide * u1 - r[6]), y0 = y - k * r[4], ym = y0 + k * tall * cut;
                    quad(x0, y0 + a0, x1, y0 + a1, x0, ym + a0, x1, ym + a1, r[0] + wide * u0, r[1], r[0] + wide * u1, r[1] + tall * cut, c, c);
                    box(x0, ym, x1, y, r[0] + wide * u0, r[1] + tall * cut, r[0] + wide * u1, r[3], c, c);
                }
                end();
                break;
            }
            case GhostCut.DOOR: { // 门缝里有人；你过去的时候，缝里多出两点光
                begin(g, items, 0);
                put(what, x, y + 6, k * 1.04f * side, k * 1.04f, 0, 0, c);
                end();
                float gap = x + side * k * 1.04f * (164 - CUT[what][6]), look = M.smooth(420, 120, Math.abs(rel)) * (1 - 0.6f * gloom);
                g.glow(gap, y - 130 * k, 120, dim(0xBFF0E4, 0.16f * (0.7f + 0.3f * M.sin(time * 2.1f + seed)) * (1 - hush)), true);
                if (look > 0.02f || hush > 0.02f) {
                    float a = Math.max(look, hush), blink = M.sin(time * 0.9f + seed) > 0.96f ? 0 : 1;
                    Mesh m = mesh.begin(g);
                    m.quad(gap - 5 * k, y - 236 * k, gap + 5 * k, y - 236 * k, gap + 5 * k, y - 8 * k, gap - 5 * k, y - 8 * k, dim(0x04080A, 0.9f * a), dim(0x04080A, 0.9f * a), dim(0x04080A, 0.5f * a), dim(0x04080A, 0.5f * a));
                    if (blink > 0) m.disc(gap + 1.5f * M.clamp(-rel / 200, -1, 1), y - 176 * k, 3.4f * k, dim(0xF0FFF0, a));
                    m.end();
                    if (blink > 0) g.glow(gap, y - 176 * k, 22, dim(0xE8FFF0, 0.5f * a), true);
                }
                break;
            }
            case GhostCut.DRESSER: {
                begin(g, items, 0);
                put(what, x, y + 4, k * side, k, 0, 0, c);
                end();
                float[] r = CUT[what];
                float f = flame(seed) * M.smooth(40, 240, Math.abs(rel));
                for (int i = 0; i < 2; i++) { // 两支白烛
                    float lx = x + side * k * ((i == 0 ? 22 : 174) - r[6]), ly = y - k * (r[4] - (i == 0 ? 120 : 136));
                    g.glow(lx, ly, 44, dim(0xA8FFD0, 0.34f * f), true);
                    g.glow(lx, ly, 9, dim(0xF4FFF0, 0.95f * f), true);
                }
                break;
            }
            default: {
                begin(g, items, 0);
                float rock = what == GhostCut.CHAIR ? 0.012f * M.sin(time * 1.9f + seed) * (1 - hush) : 0; // 椅子自己在摇
                put(what, x, y + 4, k * side, k, rock, 0, c);
                end();
            }
        }
    }

    private float hair(float u, float v, int seed) {
        float edge = Math.abs(u - 0.42f);
        return (v * v * (3 + 26 * edge) * M.sin(time * 1.15f + u * 5 + seed) + v * 5 * M.sin(time * 2.7f + u * 11)) * (1 - 0.9f * hush);
    }

    // ---------------------------------------------------------------- 浮台、断口

    void isle(Gfx g, View v, Road.Slab s, float dark) {
        gloom = dark;
        float wide = s.x1 - s.x0, x = v.sx((s.x0 + s.x1) / 2, 0), y = v.sy(s.y[0] + s.press - s.drop, 0);
        int cut = wide < 380 ? GhostCut.ISLE_SMALL : wide < 620 ? GhostCut.ISLE_MID : GhostCut.ISLE_BIG;
        float span = cut == GhostCut.ISLE_SMALL ? 220 : cut == GhostCut.ISLE_MID ? 444 : 724, kx = (wide + 16) / span, ky = M.clamp(kx, 0.80f, 1.12f), sway = 3 * M.sin(time * 0.9f + s.seed * 9) * (1 - hush);
        begin(g, items, 0);
        put(cut, x + sway * 0.3f, y, s.seed < 0.5f ? -kx : kx, ky, 0, 0, tone(0.98f, 1));
        end();
    }

    /** 断口：底下是黑水，水里一只手慢慢往上够；你从上头过，它就攥一下 */
    void pit(Gfx g, float x0, float y0, float x1, float y1, float dark) {
        gloom = dark;
        float top = Math.max(y0, y1), wide = x1 - x0 - 300, mx = (x0 + x1) / 2;
        Mesh m = mesh.begin(g);
        m.quad(x0, y0 + 60, x1, y1 + 60, x1, top + 330, x0, top + 330, dim(0x0A181C, 0), dim(0x0A181C, 0), dim(0x0A181C, 0.86f), dim(0x0A181C, 0.86f));
        m.quad(x0, top + 330, x1, top + 330, x1, top + 1000, x0, top + 1000, dim(0x0A181C, 0.86f), dim(0x0A181C, 0.86f), dim(0x04090B, 1), dim(0x04090B, 1));
        m.end();
        if (wide < 90) return;
        float k = M.clamp(wide / 330, 0.72f, 1.25f), rise = 0.5f + 0.5f * M.sin(time * 0.7f + M.hash((int) ((x1 - x0) * 3)) * 6);
        begin(g, items, M.mix(0xFF000000, dim(0x35595A, 1), 0.10f) & 0xFFFFFF);
        int a = tone(0.84f, 1);
        put(GhostCut.REACH, mx + 8 * M.sin(time * 0.5f), top + 330 - 60 * rise - 90 * hush, k, k, 0.05f * M.sin(time * 0.43f), 0, a, tone(0.3f, 0));
        end();
        for (int i = 0; i < 4; i++) g.glow(M.lerp(x0, x1, (i + 0.5f) / 4) + 20 * M.sin(time * 0.5f + i), top + 330 + 30 * h(i), 150, dim(0x5E8E86, 0.20f), false);
    }

    // ---------------------------------------------------------------- 近处

    private static final int MONEY = 18, FIRES = 6;

    /** 空里飘着的：纸钱是往上走的，灰也是；几团鬼火不远不近地跟着 */
    void motes(Gfx g, float w, float ht, double scroll, float lift, float dark) {
        gloom = dark;
        begin(g, items, 0);
        for (int i = 0; i < MONEY + 16; i++) {
            boolean ash = i >= MONEY;
            float par = 0.45f + 0.9f * h(i * 9 + 4), x = wrap(h(i * 11 + 2) * (w + 220) * 5 - scroll * par * 0.55 - time * 26 * par, w + 220) - 110 + 30 * M.sin(time * 0.8f + i * 1.9f);
            float y = wrap(h(i * 13 + 5) * (ht + 120) * 5 - time * (ash ? 30 : 46) * (0.5 + 0.7 * par) * + lift * par, ht + 120) - 60;
            float[] r = CUT[ash ? GhostCut.ASH : GhostCut.BITS];
            float flat = M.sin(time * (1.5f + h(i + 23)) + i * 1.3f), turn = time * (0.5f + 0.9f * h(i + 21)) * (h(i + 22) < 0.5f ? -1 : 1) + i, kk = (ash ? 0.5f : 0.62f) * par, hw = (r[2] - r[0]) * kk / 2, hh = (r[3] - r[1]) * kk / 2 * (0.22f + 0.78f * Math.abs(flat)), s = M.sin(turn), c = M.cos(turn), sh = ash ? 0.7f : 0.66f + 0.34f * flat;
            int q = tone(sh, ash ? 0.8f : 0.94f);
            quad(x - hw * c + hh * s, y - hw * s - hh * c, x + hw * c + hh * s, y + hw * s - hh * c, x - hw * c - hh * s, y - hw * s + hh * c, x + hw * c - hh * s, y + hw * s + hh * c, r[0], r[1], r[2], r[3], q, q);
        }
        end();
        for (int i = 0; i < FIRES; i++) {
            float par = 0.34f + 0.5f * h(i * 7 + 1), x = wrap((i + 0.6 * h(i * 17 + 3)) * (w + 500) / FIRES - scroll * par * 0.5 + 70 * Math.sin(time * 0.43 + i * 2), w + 500) - 250, y = 300 + 170 * h(i * 5 + 2) + lift * par * 0.4f + 26 * M.sin(time * 0.9f + i * 1.7f);
            fire(g, x, y, 15 + 15 * par, i, (1 - 0.85f * hush) * (1 - 0.4f * gloom));
        }
    }

    private void fire(Gfx g, float x, float y, float r, int seed, float a) {
        g.glow(x, y, r * 3.6f, M.alpha(0xFF2CC8A0, 0.22f * a), true);
        Mesh m = mesh.begin(g);
        m.additive(true);
        for (int p = 0; p < 2; p++) {
            float k = p == 0 ? 1 : 0.55f, px = x, py = y + r * 0.5f, pw = r * 0.44f * k;
            int c = p == 0 ? 0xFF2FBF96 : 0xFFE0FFF0;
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
        g.glow(x, y + r * 0.2f, r * 0.8f, M.alpha(0xFFE8FFF4, 0.65f * a), true);
    }

    /** 贴着镜头掠过去的：彼岸花的黑影，底下一层雾 */
    void front(Gfx g, float w, float ht, double scroll, float drop, float dark) {
        gloom = dark;
        double px = scroll * 1.5;
        float gap = 560;
        long i0 = (long) Math.floor(px / gap) - 1;
        begin(g, items, 0x04090B);
        for (long i = i0; (float) (i * (double) gap - px) < w + 400; i++) {
            int seed = (int) (i * 37 + 11);
            if (h(seed) < 0.58f) continue;
            float x = (float) (i * (double) gap - px) + h(seed + 2) * 300, k = 1.7f + 0.7f * h(seed + 3);
            put(h(seed + 1) < 0.5f ? GhostCut.LILY_A : GhostCut.LILY_B, x, ht + 176 + 50 * h(seed + 4) + drop, h(seed + 5) < 0.5f ? k : -k, k, 0, 0.03f * M.sin(time * 1.4f + seed), tone(0.05f, 0.09f, 0.10f, 0.97f));
        }
        end();
        if (hush > 0.01f) { // 回头：四边压下来
            Mesh m = mesh.begin(g);
            int k0 = M.alpha(0xFF020506, 0.72f * hush), k1 = 0x00020506;
            m.quad(0, 0, w, 0, w, 210, 0, 210, k0, k0, k1, k1);
            m.quad(0, ht - 190, w, ht - 190, w, ht, 0, ht, k1, k1, k0, k0);
            m.quad(0, 0, 260, 0, 260, ht, 0, ht, k0, k1, k1, k0);
            m.quad(w - 260, 0, w, 0, w, ht, w - 260, ht, k1, k0, k0, k1);
            m.end();
        }
    }
}
