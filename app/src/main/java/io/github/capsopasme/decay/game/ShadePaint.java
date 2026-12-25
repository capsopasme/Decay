package io.github.capsopasme.decay.game;

/**
 * 「朔」的画法。整件袍子是一张网格：离腰越远的地方，取的是它越早以前待过的位置和倾角，
 * 所以怎么急停急转，破碎的袍摆都沿着走过的路拖在后面。全部按真实坐标画。
 */
final class ShadePaint {
    /** 原画像素 -> 世界单位；腰、肩、颈在原画上的位置 */
    private static final float K = 0.212f, WAIST_X = 640, WAIST_Y = 430, SHOULDER_X = 594, SHOULDER_Y = 394, NECK_X = 660, NECK_Y = 270;
    private static final int MAX_V = 420, MAX_I = 2200, GHOSTS = 7;

    private final Assets as;
    private final Batch batch = new Batch();
    private final Brush brush = new Brush();
    private final float[] xy = new float[MAX_V * 2], uv = new float[MAX_V * 2], shifted = new float[MAX_V * 2];
    private final int[] col = new int[MAX_V], tint = new int[MAX_V];
    private final short[] idx = new short[MAX_I];
    private int nv, ni;
    private final float[] husk = new float[5], star = new float[6], quadXy = new float[8], quadUv = new float[8];
    private final int[] quadCol = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    /** 残影：存下那一刻的网格（世界坐标） */
    private final float[][] ghostXy = new float[GHOSTS][MAX_V * 2];
    private final float[] ghostAge = new float[GHOSTS];
    private int nextGhost;
    private float ghostClock;

    private Shade s;
    private View v;
    private float ox, oy, outX, outY, mirror, squash, tall, cr, sr;

    ShadePaint(Assets as) {
        this.as = as;
        java.util.Arrays.fill(ghostAge, 9);
    }

    // ---------------------------------------------------------------- 身子

    /** 原画上的点 -> 相对腰间的本地坐标（y 向下），已经按朝向翻好、按收拢的程度压窄 */
    private void local(float ax, float ay) {
        outX = (ax - WAIST_X) * K * mirror * squash;
        outY = (ay - WAIST_Y) * K * tall;
    }

    private void robe(float ax, float ay, boolean still) {
        float dx = ax - WAIST_X, dy = ay - WAIST_Y, far = M.hypot(dx, dy), k = M.clamp((far - 110) / 640, 0, 1);
        if (ay < WAIST_Y - 40) k *= M.smooth(120, 330, Math.abs(dx)); // 肩背不拖
        local(ax, ay);
        if (still) return;
        float lx = outX, ly = outY, t = s.clock, w = k * k;
        float back = 26 * (float) Math.pow(k, 1.15), f = back - (int) back;
        int i = Math.min(Shade.PAST - 2, (int) back);
        float hx = M.lerp(s.hx[i], s.hx[i + 1], f) - s.x, hy = -(M.lerp(s.hy[i], s.hy[i + 1], f) - s.y), hr = M.lerp(s.hr[i], s.hr[i + 1], f);
        float d = M.hypot(hx, hy), most = 20 + 150 * k;
        if (d > most) {
            hx *= most / d;
            hy *= most / d;
        }
        float c = M.cos(hr), n = M.sin(hr);
        // 走得快时袍摆往去势的反方向收拢成一束
        float tight = 1 - 0.45f * w * M.smooth(40, 150, d);
        outX = (lx * c - ly * n) * tight + hx + w * (6.5f * M.sin(t * 2.0f - k * 5 + ax * 0.006f) + 3 * M.sin(t * 4.4f - k * 9 + ay * 0.012f));
        outY = (lx * n + ly * c) * tight + hy + w * 5 * M.sin(t * 1.7f + ax * 0.009f - k * 4);
    }

    private void spin(float px, float py, float a) {
        float c = M.cos(a), n = M.sin(a), dx = outX - px, dy = outY - py;
        outX = px + dx * c - dy * n;
        outY = py + dx * n + dy * c;
    }

    private void whole() {
        float x = outX, y = outY;
        outX = x * cr - y * sr;
        outY = x * sr + y * cr;
    }

    private void limb(float ax, float ay) {
        local(SHOULDER_X, SHOULDER_Y);
        float sx = outX, sy = outY, far = M.hypot(ax - SHOULDER_X, ay - SHOULDER_Y), low = M.smooth(60, 300, ay - SHOULDER_Y + 0.3f * far);
        local(ax, ay);
        spin(sx, sy, (s.arm * -mirror) * -1 * (1 - 0.65f * low)); // 抬手时飘带慢半拍
        whole();
        int i = (int) (17 * low);
        float hx = s.hx[i] - s.x, hy = -(s.hy[i] - s.y), d = M.hypot(hx, hy), most = 90 * low + 1;
        if (d > most) {
            hx *= most / d;
            hy *= most / d;
        }
        outX += hx + low * low * 6 * M.sin(s.clock * 2.6f + ax * 0.02f);
        outY += hy + low * low * 4 * M.sin(s.clock * 2.1f + ax * 0.015f);
    }

    private void head(float ax, float ay) {
        local(NECK_X, NECK_Y);
        float nx = outX, ny = outY;
        local(ax, ay);
        spin(nx, ny, s.nod - 0.5f * s.rot);
        whole();
    }

    private static final int ROBE = 0, ARM = 1, HEAD = 2;

    private void grid(int part, int[] p, int nx, int ny, float shade) {
        int base = nv, c = M.gray(shade, 1);
        for (int j = 0; j <= ny; j++) {
            for (int i = 0; i <= nx; i++) {
                float fx = (float) i / nx, fy = (float) j / ny, ax = M.lerp(p[4], p[6], fx), ay = M.lerp(p[5], p[7], fy);
                if (part == ROBE) robe(ax, ay, false);
                else if (part == ARM) limb(ax, ay);
                else head(ax, ay);
                put(ox + outX, oy + outY, M.lerp(p[0], p[2], fx), M.lerp(p[1], p[3], fy), c);
            }
        }
        int w = nx + 1;
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) cell(base + j * w + i, base + j * w + i + 1, base + (j + 1) * w + i, base + (j + 1) * w + i + 1);
    }

    private void put(float x, float y, float u, float w, int c) {
        xy[nv * 2] = x;
        xy[nv * 2 + 1] = y;
        uv[nv * 2] = u;
        uv[nv * 2 + 1] = w;
        col[nv++] = c;
    }

    private void cell(int a, int b, int c, int d) {
        idx[ni++] = (short) a;
        idx[ni++] = (short) b;
        idx[ni++] = (short) c;
        idx[ni++] = (short) c;
        idx[ni++] = (short) b;
        idx[ni++] = (short) d;
    }

    private void halo() {
        int[] p = ShadeArt.HALO;
        float a = s.haloShow;
        if (a <= 0.02f) return;
        float cx = v.sx(s.haloX, 0), cy = v.sy(s.haloY, 0) - 8, size = K * s.haloSize, tip = s.rot * 0.8f + 0.05f * M.sin(s.clock * 1.1f), c = M.cos(tip), n = M.sin(tip);
        int base = nv, tone = M.alpha(0xFFFFFFFF, a * (1 - s.thin));
        for (int i = 0; i < 4; i++) {
            float dx = ((i & 1) == 0 ? p[4] - 656 : p[6] - 656) * size * squash, dy = (i < 2 ? p[5] - 112 : p[7] - 112) * size;
            put(cx + dx * c - dy * n, cy + dx * n + dy * c, (i & 1) == 0 ? p[0] : p[2], i < 2 ? p[1] : p[3], tone);
        }
        cell(base, base + 1, base + 2, base + 3);
    }

    private void build(float x, float y, float face, float rot, boolean crowned) {
        ox = v.sx(x, 0);
        oy = v.sy(y, 0);
        mirror = -(Math.abs(face) < 0.18f ? 0.18f * M.sign(face) : face);
        squash = 1 - 0.94f * s.thin;
        tall = 1 + 0.45f * s.thin;
        cr = M.cos(rot);
        sr = M.sin(rot);
        nv = ni = 0;
        if (crowned) halo();
        grid(ROBE, ShadeArt.ROBE, 13, 12, 1);
        grid(HEAD, ShadeArt.HEAD, 2, 2, 1);
        grid(ARM, ShadeArt.ARM, 6, 6, 1);
    }

    private void paint(Gfx g, float alpha, float crack, float melt) {
        for (int i = 0; i < nv; i++) tint[i] = M.alpha(col[i], alpha);
        husk[0] = s.clock % 256;
        husk[1] = crack;
        husk[2] = s.flash * 0.9f;
        husk[3] = M.clamp(melt, 0, 1);
        husk[4] = 0.16f + s.heat + 0.10f * s.rage;
        g.shaded(Shaders.HUSK, husk, as.noise, as.shade, null, xy, uv, tint, nv, idx, ni, false);
    }

    /** 四周勾一圈赤光：身子是黑的，天也是黑的，得有这一圈才看得清 */
    private void rim(Gfx g, float alpha, int light) {
        for (int k = 0; k < 4; k++) {
            float dx = k == 0 ? 1.7f : k == 1 ? -1.7f : 0, dy = k == 2 ? 1.7f : k == 3 ? -1.7f : 0;
            for (int i = 0; i < nv; i++) {
                shifted[i * 2] = xy[i * 2] + dx;
                shifted[i * 2 + 1] = xy[i * 2 + 1] + dy;
                tint[i] = M.alpha(col[i], alpha);
            }
            g.tris(as.shade, shifted, uv, tint, nv, idx, ni, light, false);
        }
    }

    // ---------------------------------------------------------------- 一整套

    void step(float dt, Shade s) {
        for (int i = 0; i < GHOSTS; i++) ghostAge[i] += dt;
        ghostClock -= dt;
        this.s = s;
    }

    void draw(Gfx g, View view, Shade shade) {
        if (!shade.present()) return;
        s = shade;
        v = view;
        traces(g);
        ghosts(g);
        float x = v.sx(s.x, 0), y = v.sy(s.y, 0), live = s.show * (1 - 0.7f * s.melt);
        // 时时有一团暗红从背后托着它；露出破绽时那团光散了
        g.glow(x, y - 20, 210, M.alpha(0x68B01830, live * (s.act == Shade.OPEN ? 0.45f : 1)), true);
        g.glow(x, y - 10, 110, M.alpha(0x58FF4058, live * (0.5f + 0.5f * s.rage)), true);
        if (s.images > 0) images(g);
        build(s.x, s.y, s.face, s.rot, true);
        float speed = M.hypot(s.vx, s.vy);
        if (ghostClock <= 0 && speed > 700 && s.thin < 0.1f && s.state == Shade.FIGHT) {
            ghostClock = 0.022f;
            for (int i = 0; i < nv * 2; i += 2) { // 换回世界坐标存着，镜头动了也还在原处
                ghostXy[nextGhost][i] = xy[i] - v.sx(0, 0);
                ghostXy[nextGhost][i + 1] = xy[i + 1] - v.sy(0, 0);
            }
            ghostAge[nextGhost] = 0;
            nextGhost = (nextGhost + 1) % GHOSTS;
        }
        if (s.melt < 0.3f) rim(g, 0.5f * s.show * (1 - s.thin), s.act == Shade.OPEN ? 0xFFC8B0 : 0xFF5A66);
        paint(g, s.show, s.crack, s.melt);
        if (s.bladeShow > 0.02f) blade(g, s.x, s.y, s.face, s.bladeRot, s.bladeShow);
        eye(g, s.eye);
        orb(g);
        if (s.thin > 0.02f) { // 收成的那一线
            float h = 150 + 260 * s.thin;
            batch.begin(g, as.soft, true);
            batch.line(x, y - h, x, y, 0.5f, 7 * s.thin, 0x00FF3048, M.alpha(0xD0FF3048, s.thin));
            batch.line(x, y, x, y + h, 7 * s.thin, 0.5f, M.alpha(0xD0FF3048, s.thin), 0x00FF3048);
            batch.line(x, y - h * 0.8f, x, y, 0.4f, 2.2f * s.thin, 0x00FFF0E8, M.alpha(0xFFFFF0E8, s.thin));
            batch.line(x, y, x, y + h * 0.8f, 2.2f * s.thin, 0.4f, M.alpha(0xFFFFF0E8, s.thin), 0x00FFF0E8);
            batch.end();
        }
        if (s.act == Shade.OPEN && s.state == Shade.FIGHT) embers(g, x, y);
    }

    private void ghosts(Gfx g) {
        if (nv == 0) return;
        for (int k = 0; k < GHOSTS; k++) {
            float u = ghostAge[k] / 0.30f;
            if (u >= 1) continue;
            for (int i = 0; i < nv * 2; i += 2) {
                shifted[i] = ghostXy[k][i] + v.sx(0, 0);
                shifted[i + 1] = ghostXy[k][i + 1] + v.sy(0, 0);
            }
            for (int i = 0; i < nv; i++) tint[i] = M.alpha(0xFFFFFFFF, 0.42f * (1 - u) * (1 - u));
            g.tris(as.shade, shifted, uv, tint, nv, idx, ni, 0x8C1428, false);
        }
    }

    /** 闪过去的路：一线极细的白，两边洇着红 */
    private void traces(Gfx g) {
        batch.begin(g, as.soft, true);
        for (int i = 0; i < Shade.TRACES; i++) {
            float u = s.sAge[i] / 0.32f;
            if (u >= 1) continue;
            float x0 = v.sx(s.sx0[i], 0), y0 = v.sy(s.sy0[i], 0), x1 = v.sx(s.sx1[i], 0), y1 = v.sy(s.sy1[i], 0), a = 1 - u, mx = M.lerp(x0, x1, 0.7f), my = M.lerp(y0, y1, 0.7f);
            batch.line(x0, y0, mx, my, 1, 13 * a, 0x00D01830, M.alpha(0x90D01830, a));
            batch.line(mx, my, x1, y1, 13 * a, 2, M.alpha(0x90D01830, a), M.alpha(0x60D01830, a));
            batch.line(M.lerp(x0, x1, u), M.lerp(y0, y1, u), x1, y1, 0.4f, 2.2f * a, 0x00FFE8E0, M.alpha(0xF0FFE8E0, a));
        }
        batch.end();
    }

    /** 手里那把刀：原来那具大壳上的长刃，收成了一把 */
    private void blade(Gfx g, float wx, float wy, float face, float rot, float a) {
        local(452, 365);
        float hx, hy;
        { // 手在哪儿：和手臂的网格算法一致
            local(SHOULDER_X, SHOULDER_Y);
            float sx = outX, sy = outY;
            local(452, 372);
            spin(sx, sy, s.arm * mirror);
            whole();
            hx = v.sx(wx, 0) + outX;
            hy = v.sy(wy, 0) + outY;
        }
        sword(g, hx, hy, rot, 0.235f * a, a, face);
        g.glow(hx, hy, 34 * a, M.alpha(0x90FF3850, a), true);
    }

    /** 刀柄在 (x,y)，刀尖指向 rot */
    private void sword(Gfx g, float x, float y, float rot, float size, float a, float flip) {
        int[] p = BossArt.BLADE_A;
        // 原画上刀柄 (1009,592)、刀尖 (13,812)
        float d = 1020, axisX = -996 / d, axisY = 220 / d, c = M.cos(rot), n = M.sin(rot), f = flip >= 0 ? 1 : -1;
        for (int i = 0; i < 4; i++) {
            float ax = ((i & 1) == 0 ? p[4] : p[6]) - 985, ay = (i < 2 ? p[5] : p[7]) - 598;
            float along = (ax * axisX + ay * axisY) * size, across = (-ax * axisY + ay * axisX) * size * f;
            quadXy[i * 2] = x + along * c - across * n;
            quadXy[i * 2 + 1] = y + along * n + across * c;
            quadUv[i * 2] = (i & 1) == 0 ? p[0] : p[2];
            quadUv[i * 2 + 1] = i < 2 ? p[1] : p[3];
            quadCol[i] = M.alpha(0xFFFFFFFF, a);
        }
        husk[0] = s.clock % 256;
        husk[1] = 0.25f;
        husk[2] = 0;
        husk[3] = 0;
        husk[4] = 0.35f;
        g.shaded(Shaders.HUSK, husk, as.noise, as.boss, null, quadXy, quadUv, quadCol, 4, QUAD, 6, false);
    }

    private void eye(Gfx g, float open) {
        local(NECK_X, NECK_Y);
        float nx = outX, ny = outY;
        local(660, 240);
        spin(nx, ny, s.nod - 0.5f * s.rot);
        whole();
        glint(g, ox + outX, oy + outY, 0.20f + 0.05f * s.rage, open, s.show * (1 - s.thin) * (1 - s.melt));
    }

    /** 星瞳；size 是把半径四十的那只缩成多大 */
    private void glint(Gfx g, float x, float y, float size, float open, float a) {
        if (a < 0.02f) return;
        star[0] = s.clock % 128;
        star[1] = star[2] = 0;
        star[3] = Math.max(0, open);
        star[4] = 0.5f + s.rage;
        star[5] = 1;
        for (int i = 0; i < 4; i++) {
            float ux = (i & 1) == 0 ? -198 : 198, uy = i < 2 ? -198 : 198;
            quadXy[i * 2] = x + ux * size;
            quadXy[i * 2 + 1] = y + uy * size;
            quadUv[i * 2] = ux;
            quadUv[i * 2 + 1] = uy;
            quadCol[i] = M.alpha(0xFFFFFFFF, a);
        }
        // 只要十字和中心的光，不要日冕那一圈
        g.shaded(Shaders.STAR, star, as.noise, null, null, quadXy, quadUv, quadCol, 4, QUAD, 6, true);
    }

    /** 半径 r 的一轮黑日 */
    private void sun(Gfx g, float x, float y, float r, float spin, float a, float rage) {
        star[0] = s.clock % 128;
        star[1] = star[2] = star[3] = 0;
        star[4] = rage;
        star[5] = 0;
        float c = M.cos(spin), n = M.sin(spin), k = r / 40;
        for (int i = 0; i < 4; i++) {
            float ux = (i & 1) == 0 ? -44 : 44, uy = i < 2 ? -44 : 44;
            quadXy[i * 2] = x + ux * k;
            quadXy[i * 2 + 1] = y + uy * k;
            quadUv[i * 2] = ux * c - uy * n;
            quadUv[i * 2 + 1] = ux * n + uy * c;
            quadCol[i] = M.alpha(0xFFFFFFFF, a);
        }
        g.shaded(Shaders.STAR, star, as.noise, null, null, quadXy, quadUv, quadCol, 4, QUAD, 6, false);
    }

    private void orb(Gfx g) {
        float a = s.orbShow * s.show * (1 - s.thin) * (s.mawAge < Shade.MAW_END ? 0 : 1) * (1 - s.bladeShow);
        if (a < 0.02f) return;
        float x = v.sx(s.orbX, 0), y = v.sy(s.orbY, 0);
        g.glow(x, y, 26, M.alpha(0xA0E02840, a), true);
        sun(g, x, y, 8.5f, s.clock, a, 0.9f);
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 7; i++) { // 绕着它的碎片
            float t = s.clock * (0.9f + 0.2f * (i % 3)) + i * 0.9f, r = 13 + 3 * (i % 3), px = x + M.cos(t) * r, py = y + M.sin(t) * r * 0.8f;
            batch.line(px - 1.5f, py + 2, px + 1.5f, py - 2, 1.4f, 0.4f, M.alpha(0xFF3A1424, a), M.alpha(0xFFB02A44, a));
        }
        batch.end();
    }

    /** 破绽：碎光从裂口里往外掉 */
    private void embers(Gfx g, float x, float y) {
        batch.begin(g, as.soft, true);
        for (int i = 0; i < 18; i++) {
            float u = (s.clock * (0.8f + 0.5f * M.hash(i)) + M.hash(i * 7)) % 1, px = x + (M.hash(i * 3) - 0.5f) * 90, py = y - 40 + 110 * M.hash(i * 5) + 60 * u * u, r = 1.8f * (1 - u) + 0.4f;
            batch.line(px, py - 3 * r, px, py + 3 * r, r, r * 0.4f, M.alpha(0xF0FFD0B8, 1 - u), M.alpha(0xF0FF5060, 1 - u));
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 招式

    private void images(Gfx g) {
        for (int i = 0; i < s.images; i++) {
            if (i == s.real) continue;
            build(s.ix[i], s.iy[i], s.ix[i] < s.splitX ? 1 : -1, 0, false);
            for (int k = 0; k < nv; k++) tint[k] = M.alpha(0xFFFFFFFF, 0.80f * s.splitOn);
            g.tris(as.shade, xy, uv, tint, nv, idx, ni, 0x240814, false);
            blade(g, s.ix[i], s.iy[i], s.ix[i] < s.splitX ? 1 : -1, s.ix[i] < s.splitX ? 0.5f : 2.6f, 0.85f * s.splitOn);
        }
    }

    /** 预兆：画在人身后 */
    void omens(Gfx g, View view, Shade shade) {
        if (shade.state != Shade.FIGHT) return;
        s = shade;
        v = view;
        batch.begin(g, as.soft, false);
        for (Shade.Line l : s.lines) {
            if (l.mode != 1) continue;
            float k = M.smooth(0, 0.10f, l.t), hot = M.smooth(l.wind - 0.16f, l.wind, l.t), x0 = v.sx(l.x0, 0), y0 = v.sy(l.y0, 0), x1 = v.sx(l.x1, 0), y1 = v.sy(l.y1, 0);
            float ex = M.lerp(x0, x1, M.smooth(0, 0.14f, l.t)), ey = M.lerp(y0, y1, M.smooth(0, 0.14f, l.t));
            batch.line(x0, y0, ex, ey, 10, 10, M.alpha(0x40FF2840, k), M.alpha(0x40FF2840, k));
            batch.line(x0, y0, ex, ey, 1.4f + 2.2f * hot, 1.0f + 2.2f * hot, M.mix(0xF0FF4058, 0xFFFFF0E8, hot), M.mix(0xF0FF4058, 0xFFFFF0E8, hot));
        }
        if (s.act == Shade.PLUNGE && s.fallStep == 0) {
            float x = v.sx(s.dropX, 0), lock = M.smooth(s.follow(), s.follow() + 0.05f, s.t);
            batch.line(x, v.sy(s.y - 100, 0), x, v.sy(s.dropTop - 700, 0), 0.6f + 1.8f * lock, 1.2f + 3 * lock, 0x60FF3048, M.mix(0x90FF3048, 0xF0FFB0A8, lock));
            batch.line(x, v.sy(s.y - 100, 0), x, v.sy(s.dropTop - 700, 0), 30, 30, M.alpha(0x40FF2840, 0.4f + 0.6f * lock), 0x00FF2840);
        }
        if (s.ringAge < 90 && s.ringAge > Shade.STILL) { // 缺口那边透着一线光
            float a = s.gap * M.TAU / Shade.BLADES, cx = v.sx(s.ringX, 0), cy = v.sy(s.ringY, 0), k = M.smooth(Shade.STILL, Shade.STILL + 0.08f, s.ringAge) * M.smooth(Shade.STILL + Shade.HOLD + Shade.FLY, Shade.STILL + Shade.HOLD, s.ringAge);
            for (int i = 0; i < 9; i++) { // 一把散开的光
                float b = a + (i - 4) * 0.085f, far = 470 - 14 * Math.abs(i - 4) + 26 * M.sin(s.clock * 13 + i * 2), w = k * (1 - 0.18f * Math.abs(i - 4));
                batch.line(cx + M.cos(b) * 90, cy - M.sin(b) * 90, cx + M.cos(b) * 260, cy - M.sin(b) * 260, 1, 9, 0x00FFE8D8, M.alpha(0x70FFE8D8, w));
                batch.line(cx + M.cos(b) * 260, cy - M.sin(b) * 260, cx + M.cos(b) * far, cy - M.sin(b) * far, 9, 2, M.alpha(0x70FFE8D8, w), 0x00FFE8D8);
            }
        }
        batch.end();
        for (int i = 0; i < Shade.WAVES; i++) wave(g, i);
    }

    private void wave(Gfx g, int i) {
        if (s.wt[i] >= Shade.WAVE_TIME) return;
        float x = v.sx(s.wx[i], 0), y = v.sy(s.wy[i], 0), k = M.smooth(Shade.WAVE_TIME, 0.3f, s.wt[i]), d = s.wd[i];
        batch.begin(g, as.soft, false);
        for (int j = 0; j < 7; j++) { // 一丛往前倒的晶刺
            float back = j * 15, h = (66 - j * 7) * k * (0.75f + 0.5f * M.hash(j * 7 + (int) (s.wx[i] / 40)));
            batch.line(x - d * back, y + 4, x - d * back + d * h * 0.55f, y - h, 9 * k, 0.6f, M.alpha(0xF0400A18, k), M.alpha(0xF0C02038, k));
            batch.line(x - d * back + 1, y + 4, x - d * back + d * h * 0.55f, y - h, 3 * k, 0.4f, M.alpha(0xF0FF5060, k), M.alpha(0xF0FFD8CC, k));
        }
        batch.end();
        g.glow(x, y - 14, 60, M.alpha(0x90FF3048, k), true);
    }

    /** 斩出来的那一下，和它留在空中的疤；压在人身前 */
    void strikes(Gfx g, View view, Shade shade) {
        if (!shade.present()) return;
        s = shade;
        v = view;
        for (Shade.Line l : s.lines) {
            if (l.mode < 2) continue;
            float x0 = v.sx(l.x0, 0), y0 = v.sy(l.y0, 0), x1 = v.sx(l.x1, 0), y1 = v.sy(l.y1, 0);
            float b = l.mode == 2 ? M.clamp(l.t / Shade.CUT_TIME, 0, 1) : 1, u = l.mode == 3 ? l.t / Shade.SCAR : 0, a = u == 0 ? 0 : M.smooth(0, 1, u) * 0.6f, fade = 1 - u;
            float sx = M.lerp(x0, x1, a), sy = M.lerp(y0, y1, a), ex = M.lerp(x0, x1, b), ey = M.lerp(y0, y1, b), mx = M.lerp(sx, ex, 0.62f), my = M.lerp(sy, ey, 0.62f), wide = (l.strike.cost > 15 ? 17 : 10) * fade * fade;
            for (int k = 0; k < 3; k++) { // 一枚两头尖的柳叶：外红、中黑、芯白
                float w = wide * (k == 0 ? 1.9f : k == 1 ? 1.05f : 0.32f);
                int c = M.alpha(k == 0 ? 0xB0E01C34 : k == 1 ? 0xF0100308 : 0xFFFFF0E8, fade);
                batch.begin(g, as.soft, k == 0);
                batch.line(sx, sy, mx, my, 0.3f, w, c, c);
                batch.line(mx, my, ex, ey, w, 0.3f, c, c);
                batch.end();
            }
        }
        if (s.mawAge < Shade.MAW_END + 0.4f) maw(g);
        if (s.ringAge < 90) ring(g);
    }

    private void maw(Gfx g) {
        float x = v.sx(s.mawX, 0), y = v.sy(s.mawY, 0), t = s.mawAge, form = M.smooth(0, Shade.MAW_FORM, t), shut = M.smooth(Shade.MAW_PULL, Shade.MAW_BURST, t), r = 50 * form * (1 - shut) * (1 + 0.05f * M.sin(t * 19));
        if (t < Shade.MAW_BURST) {
            g.glow(x, y, 330 * form, M.alpha(0x60A01028, 1 - shut), true);
            batch.begin(g, as.soft, false);
            for (int i = 0; i < 64; i++) { // 往里旋的墨与光
                float q = M.hash(i * 7), u = (M.hash(i * 3) + t * (0.55f + 0.6f * q)) % 1, d = r + (1 - u) * (1 - u) * 460, an = M.hash(i * 11) * M.TAU + 5.0f * u * u, an2 = an - 0.30f, d2 = d + 16 + 70 * u;
                int c = i % 3 == 0 ? 0xE0FF6470 : i % 3 == 1 ? 0xE0100408 : 0xB0FFC8B8;
                float k = form * M.smooth(0, 0.25f, u);
                batch.line(x + M.cos(an) * d, y + M.sin(an) * d * 0.72f, x + M.cos(an2) * d2, y + M.sin(an2) * d2 * 0.72f, 1.2f + 2.4f * q * u, 0.3f, M.alpha(c, k), c & 0xFFFFFF);
            }
            batch.end();
            g.glow(x, y, r * 2.1f + 12, M.alpha(0xC0FF3048, form), true);
            sun(g, x, y, r, t * 0.8f, 1, 1.2f);
        }
        float b = s.burstR(), u = (t - Shade.MAW_BURST) / 0.45f;
        if (u > 0 && u < 1) {
            float e = b > 0 ? b : 340;
            g.glow(x, y, e * 1.3f, M.alpha(0x90FF5060, 1 - u), true);
            batch.begin(g, as.soft, false);
            for (int i = 0; i < 48; i++) {
                float a0 = i * M.TAU / 48, a1 = (i + 1) * M.TAU / 48, w = 11 * (1 - u) * (0.5f + M.noise(i * 0.7f));
                batch.line(x + M.cos(a0) * e, y + M.sin(a0) * e, x + M.cos(a1) * e, y + M.sin(a1) * e, w, w, M.alpha(0xE0D01830, 1 - u), M.alpha(0xE0D01830, 1 - u));
                batch.line(x + M.cos(a0) * e, y + M.sin(a0) * e, x + M.cos(a1) * e, y + M.sin(a1) * e, w * 0.3f, w * 0.3f, M.alpha(0xFFFFE8E0, 1 - u), M.alpha(0xFFFFE8E0, 1 - u));
            }
            batch.end();
        }
    }

    /** 四面插着的刀 */
    private void ring(Gfx g) {
        float cx = v.sx(s.ringX, 0), cy = v.sy(s.ringY, 0), t = s.ringAge, u = M.clamp((t - Shade.STILL - Shade.HOLD) / Shade.FLY, 0, 1.3f), k = M.smooth(1.3f, 1.0f, u);
        float shake = t > Shade.STILL && u <= 0 ? 2.4f : 0;
        for (int n = 0; n < Shade.BLADES; n++) {
            int i = (n * 5) % Shade.BLADES; // 不挨着顺序冒出来，东一把西一把
            if (s.missing(i)) continue;
            float born = 0.10f + n * (Shade.STILL - 0.35f) / Shade.BLADES, in = M.smooth(born, born + 0.10f, t);
            if (in <= 0) continue;
            float a = i * M.TAU / Shade.BLADES, r = M.lerp(Shade.RING + 90 * (1 - in), -60, u * u) + shake * M.sin(t * 90 + i * 2);
            float x = cx + M.cos(a) * (r + 60), y = cy - M.sin(a) * (r + 60), rot = (float) Math.atan2(M.sin(a), -M.cos(a));
            leaf(g, x, y, rot, 178, in * k);
            float tx = x + M.cos(rot) * 150, ty = y + M.sin(rot) * 150, spark = M.smooth(born + 0.28f, born + 0.08f, t);
            if (spark > 0 && in > 0.5f) g.glow(tx, ty, 34 * spark, M.alpha(0xE0FFC8C0, spark), true);
        }
    }

    /** 凭空插着的一把刀：柳叶身、短格、刃口一线亮；(x,y) 是刀格，刀尖指向 rot */
    private void leaf(Gfx g, float x, float y, float rot, float size, float a) {
        float c = M.cos(rot), n = M.sin(rot), tip = size, belly = size * 0.34f, w = size * 0.062f;
        for (int i = 0; i < 4; i++) g.glow(x + c * tip * (0.08f + 0.26f * i), y + n * tip * (0.08f + 0.26f * i), 46 - 7 * i, M.alpha(0x58E01C34, a), true);
        batch.begin(g, as.soft, false);
        batch.line(x, y, x + c * belly, y + n * belly, w * 0.8f, w * 1.25f, M.alpha(0xFFD02038, a), M.alpha(0xFFE8304A, a));
        batch.line(x + c * belly, y + n * belly, x + c * tip, y + n * tip, w * 1.25f, 0.6f, M.alpha(0xFFE8304A, a), M.alpha(0xFFFF8088, a));
        batch.line(x + c * 3, y + n * 3, x + c * belly, y + n * belly, w * 0.4f, w * 0.78f, M.alpha(0xFF14040A, a), M.alpha(0xFF1C050C, a));
        batch.line(x + c * belly, y + n * belly, x + c * tip * 0.94f, y + n * tip * 0.94f, w * 0.78f, 0.3f, M.alpha(0xFF1C050C, a), M.alpha(0xFF30080F, a));
        batch.line(x + c * 6 - n * w * 0.7f, y + n * 6 + c * w * 0.7f, x + c * tip, y + n * tip, 0.9f, 1.3f, M.alpha(0x90FFD8D0, a), M.alpha(0xFFFFF4EE, a));
        batch.line(x - n * w * 2.3f, y + c * w * 2.3f, x + n * w * 2.3f, y - c * w * 2.3f, 2.2f, 2.2f, M.alpha(0xFFFF6470, a), M.alpha(0xFFFF6470, a)); // 刀格
        batch.line(x, y, x - c * size * 0.22f, y - n * size * 0.22f, 3.4f, 2.2f, M.alpha(0xFF2A0810, a), M.alpha(0xFFB02034, a));
        batch.end();
    }

    /** 无昼里它藏在暗处，只看得见一点星瞳 */
    void lurk(Gfx g, View view, Shade shade, World world) {
        if (shade.dark < 0.05f || !shade.present()) return;
        s = shade;
        v = view;
        glint(g, v.sx(s.eyeX(), 0), v.sy(s.eyeY(), 0), 0.24f, s.eye, s.dark * (1 - s.thin));
        batch.begin(g, as.soft, true);
        for (World.Mass m : world.list) { // 黑里还剩崖沿上一线余烬，看得见往哪儿落脚
            if (m.x1 < World.ABYSS - 2000 || m.x0 > World.ABYSS + 2000 || !m.here()) continue;
            for (float a = m.x0; a < m.x1 - 1; a += 46) {
                float b = Math.min(m.x1, a + 46), near = 0.13f + 0.5f * M.smooth(s.poolR + 420, s.poolR, M.hypot((a + b) / 2 - s.poolX, m.topAt((a + b) / 2) - s.poolY));
                int c = M.alpha(0xD0FF5A50, near * s.dark);
                batch.line(v.sx(a, 0), v.sy(m.topAt(a), 0), v.sx(b, 0), v.sy(m.topAt(b), 0), 1.5f, 1.5f, c, c);
            }
        }
        for (Shade.Line l : s.lines) { // 刀线在黑里也亮着
            if (l.mode != 1) continue;
            float hot = M.smooth(l.wind - 0.16f, l.wind, l.t);
            batch.line(v.sx(l.x0, 0), v.sy(l.y0, 0), v.sx(l.x1, 0), v.sy(l.y1, 0), 1.6f + 2 * hot, 1.6f + 2 * hot, M.alpha(0xE0FF3850, s.dark), M.alpha(0xE0FF3850, s.dark));
        }
        batch.end();
    }
}
