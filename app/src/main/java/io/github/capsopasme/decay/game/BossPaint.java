package io.github.capsopasme.decay.game;

/**
 * 「晦」的画法。身子的每个部件是一张小网格，按骨架弯曲；所有部件攒成一次绘制，套同一层碎晶着色器。
 * 黑日、星瞳、目光、弧光另画。全部按真实坐标，画在天地那一层里（不跟主角镜像）。
 *
 * 身子的本地坐标：原点在脚下正中，x 向右，y 向下，单位是世界单位。
 */
final class BossPaint {
    // 原画像素 -> 世界单位
    private static final float K_ROBE = 0.385f, K_HEAD = 0.432f, K_ARM = 0.76f, K_BLADE = 0.585f, K_RING = 0.70f;
    /** 肩、颈根的位置 */
    private static final float SHOULDER_X = 60, SHOULDER_Y = -392, NECK = -330;
    private static final int RINGS = 40, MAX_V = 900, MAX_I = 6000;

    private final Assets as;
    private final Batch batch = new Batch();
    private final Brush brush = new Brush();
    private final float[] xy = new float[MAX_V * 2], uv = new float[MAX_V * 2];
    private final int[] col = new int[MAX_V];
    private final short[] idx = new short[MAX_I];
    private int nv, ni;
    private final float[] husk = new float[5], star = new float[6], glare = new float[21];
    private final float[] ballXy = new float[9 * 8], ballUv = new float[9 * 8], poly = new float[24];
    private final int[] ballCol = new int[9 * 4];
    private final short[] ballIdx = new short[9 * 6];

    private Boss b;
    private View v;
    private float ox, oy, outX, outY, cl, sl, cn, sn, fade;

    BossPaint(Assets as) {
        this.as = as;
        for (int i = 0; i < 9; i++) {
            int a = i * 4;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, ballIdx, i * 6, 6);
        }
    }

    // ---------------------------------------------------------------- 骨架

    /** 跟着身子倾斜；h 处的倾斜比例由 k 给出 */
    private void lean(float x, float y, float k) {
        float bob = b.pose[Boss.BOB] * k;
        outX = x + (x * (cl - 1) - y * sl) * k;
        outY = y + (x * sl + y * (cl - 1)) * k - bob;
    }

    private void robe(float ax, float ay) {
        float u = (ax - 652) / 640, w = M.clamp((ay - 55) / 1145, 0, 1), t = b.clock, s = b.stir;
        float x = (ax - 652) * K_ROBE * (1 + (0.10f * b.pose[Boss.WIDE] + 0.10f * s) * w), y = -455 + (ay - 55) * K_ROBE;
        float at = w * (b.lag.length - 1);
        int i = Math.min(b.lag.length - 2, (int) at);
        x += M.lerp(b.lag[i], b.lag[i + 1], at - i);
        float loose = w * w;
        x += loose * ((9 + 26 * s) * M.sin(t * (1.25f + 1.5f * s) - w * 3.2f + u * 1.6f) + (4 + 12 * s) * M.sin(t * 2.7f - w * 6 + u * 5.1f));
        y += loose * ((6 + 14 * s) * M.sin(t * 1.55f + u * 4.2f - w * 2) - Math.abs(u) * 26 * s);
        lean(x, y, 1 - w * w);
    }

    private void head(float ax, float ay) {
        float x = (ax - 441) * K_HEAD, y = -Boss.EYE + (ay - 347) * K_HEAD;
        float k = M.smooth(NECK + 60, NECK - 70, y), rx = x, ry = y - NECK;
        float tx = rx * cn - ry * sn, ty = rx * sn + ry * cn;
        lean(M.lerp(x, tx, k) + b.lag[1] * 0.4f, M.lerp(y, NECK + ty, k), 1);
    }

    /** 两节的手臂：肩转 a1，肘以下再转 a2。(sx,sy) 肩、(ex,ey) 肘，都是原画坐标 */
    private void arm(float ax, float ay, float sx, float sy, float ex, float ey, float a1, float a2, float side, boolean fore) {
        float r = M.hypot(ax - sx, ay - sy) / M.hypot(ex - sx, ey - sy), k = fore ? 1 : M.smooth(0.74f, 1.04f, r);
        float a = a2 * k, c = M.cos(a), s = M.sin(a), dx = ax - ex, dy = ay - ey;
        float px = ex + dx * c - dy * s - sx, py = ey + dx * s + dy * c - sy;
        c = M.cos(a1);
        s = M.sin(a1);
        float grow = K_ARM * (1 + 0.10f * b.pose[Boss.WIDE]);
        lean(side * SHOULDER_X + (px * c - py * s) * grow + b.lag[2] * 0.5f, SHOULDER_Y + (px * s + py * c) * grow, 1);
    }

    private Boss.Edge edge;
    private float axisX, axisY, midX, midY, flip, bend;

    private void blade(float ax, float ay) {
        float dx = ax - midX, dy = ay - midY, along = (dx * axisX + dy * axisY) * K_BLADE, across = (-dx * axisY + dy * axisX) * K_BLADE * flip;
        across += bend * along * along * 0.0006f;
        float c = M.cos(edge.rot), s = M.sin(edge.rot);
        outX = v.sx(edge.x, 0) - ox + along * c - across * s;
        outY = v.sy(edge.y, 0) - oy + along * s + across * c;
    }

    private static final int ROBE = 0, ARM_L = 1, ARM_R = 2, HORN = 3, HEAD = 4, BLADE = 5;

    private void place(int part, float ax, float ay) {
        float[] q = b.pose;
        switch (part) {
            case ROBE:
                robe(ax, ay);
                break;
            case ARM_L:
                arm(ax, ay, 576, 108, 226, 268, q[Boss.A_L1], q[Boss.A_L2], -1, false);
                break;
            case ARM_R:
            case HORN:
                arm(ax, ay, 965, 118, 1316, 274, q[Boss.A_R1], q[Boss.A_R2], 1, part == HORN);
                break;
            case HEAD:
                head(ax, ay);
                break;
            default:
                blade(ax, ay);
                break;
        }
    }

    /** 从眼睛往外显形：离眼睛越远出现得越晚 */
    private int tone(int part, float ax, float ay) {
        float k = 1, a = fade;
        if (part == ROBE) { // 袍子压暗，只有破碎的摆梢还透着红，眼睛才有地方歇
            float u = Math.abs(ax - 652) / 640, w = M.clamp((ay - 55) / 1145, 0, 1);
            k = 0.56f + 0.34f * M.smooth(0.18f, 0.75f, u) + 0.16f * M.smooth(0.62f, 1, w);
            a *= 1 - 0.22f * M.smooth(0.9f, 1, w);
        } else if (part == ARM_L || part == ARM_R) {
            k = 0.88f;
        } else if (part == BLADE) {
            a = edge.fade * (fade < 1 ? fade : 1);
        }
        if (part != BLADE && b.reveal < 1) {
            float d = M.hypot(outX, outY + Boss.EYE), front = b.reveal * 860;
            a *= M.smooth(front, front - 120, d);
        }
        return M.gray(k, 1) & 0xFFFFFF | (int) (255 * M.clamp(a, 0, 1)) << 24;
    }

    private void grid(int part, int[] p, int nx, int ny) {
        int base = nv;
        for (int j = 0; j <= ny; j++) {
            for (int i = 0; i <= nx; i++) {
                float fx = (float) i / nx, fy = (float) j / ny, ax = M.lerp(p[4], p[6], fx), ay = M.lerp(p[5], p[7], fy);
                place(part, ax, ay);
                put(ox + outX, oy + outY, M.lerp(p[0], p[2], fx), M.lerp(p[1], p[3], fy), tone(part, ax, ay));
            }
        }
        int w = nx + 1;
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) quad(base + j * w + i, base + j * w + i + 1, base + (j + 1) * w + i, base + (j + 1) * w + i + 1);
    }

    private void put(float x, float y, float u, float w, int c) {
        xy[nv * 2] = x;
        xy[nv * 2 + 1] = y;
        uv[nv * 2] = u;
        uv[nv * 2 + 1] = w;
        col[nv++] = c;
    }

    private void quad(int a, int c, int d, int e) {
        idx[ni++] = (short) a;
        idx[ni++] = (short) c;
        idx[ni++] = (short) d;
        idx[ni++] = (short) d;
        idx[ni++] = (short) c;
        idx[ni++] = (short) e;
    }

    /** 光环：画上是个椭圆，先当成正圆，再在空间里斜过来转。back 为真只画绕到脑后的那半圈 */
    private void halo(boolean back) {
        int[] p = BossArt.RING;
        float ku = (float) (p[2] - p[0]) / (p[6] - p[4]), size = b.pose[Boss.HALO_SIZE], squash = b.pose[Boss.HALO], roll = b.pose[Boss.ROLL] + b.pose[Boss.LEAN];
        float rx = 340, ry = 283, c = M.cos(roll), s = M.sin(roll);
        head(441, 347);
        float cx = outX, cy = outY - 6, turn = b.spin * 0.55f;
        // 环的半径按原画横向的尺子
        int base = nv;
        for (int i = 0; i <= RINGS; i++) {
            float a = i * M.TAU / RINGS;
            for (int j = 0; j < 2; j++) {
                float f = j == 0 ? 0.80f : 1.25f;
                float px = M.cos(a + turn) * rx * f * K_RING * size, py = M.sin(a + turn) * rx * f * K_RING * size * squash;
                float u = p[0] + (1333 + M.cos(a) * rx * f - p[4]) * ku, w = p[1] + (422 + M.sin(a) * ry * f - p[5]) * ku;
                outX = cx + px * c - py * s;
                outY = cy + px * s + py * c;
                float near = 0.5f + 0.5f * M.sin(a + turn), al = fade * M.smooth(0.15f, 0.5f, b.reveal);
                if (b.reveal < 1 && b.state == Boss.WAKE) al *= M.smooth(b.reveal * 860, b.reveal * 860 - 120, M.hypot(px, py));
                put(ox + outX, oy + outY, M.clamp(u, p[0], p[2]), M.clamp(w, p[1], p[3]), M.gray(0.58f + 0.42f * near, 1) & 0xFFFFFF | (int) (255 * M.clamp(al, 0, 1)) << 24);
            }
        }
        for (int i = 0; i < RINGS; i++) {
            boolean far = M.sin((i + 0.5f) * M.TAU / RINGS + turn) < 0;
            if (far == back) quad(base + i * 2, base + i * 2 + 1, base + i * 2 + 2, base + i * 2 + 3);
        }
    }

    private void edge(int i) {
        edge = b.edges[i];
        if (edge.fade <= 0.01f) return;
        boolean first = i == 0;
        // 刀柄到刀尖的方向
        float tx = first ? 13 : 501, ty = first ? 812 : 990, hx = first ? 1009 : 1519, hy = first ? 592 : 770, d = M.hypot(tx - hx, ty - hy);
        axisX = (tx - hx) / d;
        axisY = (ty - hy) / d;
        midX = (tx + hx) / 2;
        midY = (ty + hy) / 2;
        flip = first ? 1 : -1;
        bend = edge.mode == Boss.Edge.REST ? flip * 0.10f * M.sin(b.clock * 1.2f + i) : 0;
        grid(BLADE, first ? BossArt.BLADE_A : BossArt.BLADE_B, 9, 3);
    }

    // ---------------------------------------------------------------- 主体

    private void begin(Boss boss, View view) {
        b = boss;
        v = view;
        ox = v.sx(b.x, 0);
        oy = v.sy(b.y, 0);
        float a = b.pose[Boss.LEAN], n = b.pose[Boss.NOD];
        cl = M.cos(a);
        sl = M.sin(a);
        cn = M.cos(n);
        sn = M.sin(n);
        fade = 1;
    }

    /** @param held 时停里仍在动：身后拖一道错开的残影 */
    void draw(Gfx g, View view, Boss boss, boolean held) {
        if (!boss.present()) return;
        begin(boss, view);
        shadow(g);
        aura(g);
        orbs(g, false);
        if (held) {
            float keep = ox;
            for (int k = 2; k >= 1; k--) { // 一格一格挣着动，上一格还没散
                ox = keep + 9 * k * M.sin(b.clock * 57 + k);
                fade = 0.16f;
                body(g);
            }
            ox = keep;
            fade = 1;
        }
        trails(g);
        body(g);
        eye(g);
        orbs(g, true);
        glints(g);
    }

    private void body(Gfx g) {
        nv = ni = 0;
        halo(true);
        for (int i = 0; i < 2; i++) if (b.edges[i].mode == Boss.Edge.REST) edge(i);
        boolean front = b.pose[Boss.A_L1] < 0.1f; // 双臂张开时在袍后，垂拢时在袍前
        if (!front) limbs();
        grid(ROBE, BossArt.ROBE, 12, 15);
        if (front) limbs();
        grid(HEAD, BossArt.HEAD, 7, 9);
        halo(false);
        for (int i = 0; i < 2; i++) if (b.edges[i].mode != Boss.Edge.REST) edge(i);
        husk[0] = b.clock % 256;
        husk[1] = M.clamp(b.crack, 0, 1.4f);
        husk[2] = b.flash * 0.75f;
        husk[3] = M.clamp(b.melt, 0, 1);
        husk[4] = b.heat;
        g.shaded(Shaders.HUSK, husk, as.noise, as.boss, null, xy, uv, col, nv, idx, ni, false);
    }

    private void limbs() {
        grid(ARM_L, BossArt.ARM_L, 9, 10);
        grid(HORN, BossArt.HORN, 4, 6);
        grid(ARM_R, BossArt.ARM_R, 9, 11);
    }

    private void shadow(Gfx g) {
        float k = M.smooth(0.2f, 0.9f, b.reveal) * (1 - b.melt * 0.8f);
        g.save();
        g.translate(ox, v.sy(b.floor, 0) + 4);
        g.affine(1, 0, 0, 0.10f, 0, 0);
        g.glow(0, 0, 330, M.alpha(0xC0100410, k), false);
        g.glow(0, 0, 190, M.alpha(0xB0100410, k), false);
        g.restore();
    }

    /** 身后一片暗红的光，把它从天色里托出来 */
    private void aura(Gfx g) {
        float k = b.reveal * (1 - 0.8f * b.melt) + 0.6f * b.heat;
        if (k <= 0.02f) return;
        k = Math.min(1, k);
        g.glow(ox, oy - 330, 560, M.alpha(0x4A5A0818, k), false);
        g.glow(ox, oy - Boss.EYE, 250 + 60 * b.rage, M.alpha(0x70C01830, k * (0.55f + 0.45f * b.rage)), true);
        batch.begin(g, as.puff, false);
        for (int i = 0; i < 9; i++) { // 袍底翻着的墨气
            float s = b.clock * (0.16f + 0.05f * (i % 3)) + i * 0.37f, u = s - (float) Math.floor(s), px = (M.hash(i * 7 + (int) Math.floor(s)) - 0.5f) * 470;
            batch.sprite(ox + px * (1 + 0.3f * u), oy + 6 - 60 * u, 70 + 80 * u, 34 + 40 * u, i + s, M.alpha(0x78220A18, k * M.smooth(0, 0.25f, u) * M.smooth(1, 0.5f, u)));
        }
        batch.end();
        batch.begin(g, as.soft, true);
        for (int i = 0; i < 26; i++) { // 从碎晶上飘起来的火星
            float s = b.clock * (0.22f + 0.2f * M.hash(i * 3)) + M.hash(i * 11), n = (float) Math.floor(s), u = s - n;
            float px = (M.hash(i * 17 + (int) n * 5) - 0.5f) * 620, py = -40 - 520 * M.hash(i * 23 + (int) n * 3) - 120 * u, r = 1.2f + 1.8f * M.hash(i);
            float x = ox + px + 16 * M.sin(u * 7 + i), y = oy + py;
            batch.line(x - r, y, x + r, y - r, r, r, M.alpha(0xE0FF4A58, k * M.sin(u * M.PI)), M.alpha(0xE0FF4A58, k * M.sin(u * M.PI)));
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 黑日与星瞳

    private void ball(int n, float x, float y, float size, float spin, float a) {
        float r = 44 * size, c = M.cos(spin), s = M.sin(spin);
        for (int i = 0; i < 4; i++) {
            float ux = (i & 1) == 0 ? -44 : 44, uy = i < 2 ? -44 : 44;
            int o = n * 4 + i;
            ballXy[o * 2] = x + ux * r / 44;
            ballXy[o * 2 + 1] = y + uy * r / 44;
            ballUv[o * 2] = ux * c - uy * s;
            ballUv[o * 2 + 1] = ux * s + uy * c;
            ballCol[o] = M.alpha(0xFFFFFFFF, a);
        }
    }

    private void eye(Gfx g) {
        head(441, 347);
        float x = ox + outX, y = oy + outY, show = b.state == Boss.WAKE ? 1 : M.smooth(0, 0.2f, b.reveal);
        if (b.state == Boss.WAKE) show = M.smooth(0.90f, 1, b.sun); // 日头到了正中才黑下去
        star[0] = b.clock % 128;
        star[1] = b.lookX;
        star[2] = b.lookY;
        star[3] = Math.max(0, b.open);
        star[4] = b.rage + 0.6f * b.heat;
        star[5] = 0;
        ball(0, x, y, 1, 0, show);
        g.shaded(Shaders.STAR, star, as.noise, null, null, ballXy, ballUv, ballCol, 4, ballIdx, 6, false);
        star[5] = 1;
        float grow = 1 + 0.10f * b.rage;
        for (int i = 0; i < 4; i++) {
            float ux = (i & 1) == 0 ? -198 : 198, uy = i < 2 ? -198 : 198;
            ballXy[i * 2] = x + ux * grow;
            ballXy[i * 2 + 1] = y + uy * grow;
            ballUv[i * 2] = ux;
            ballUv[i * 2 + 1] = uy;
            ballCol[i] = M.alpha(0xFFFFFFFF, show);
        }
        g.shaded(Shaders.STAR, star, as.noise, null, null, ballXy, ballUv, ballCol, 4, ballIdx, 6, true);
    }

    private void orbs(Gfx g, boolean front) {
        int n = 0;
        for (Boss.Orb o : b.orbs) {
            if (o.show <= 0.02f || o.mode == Boss.Orb.BOOM) continue;
            boolean near = o.mode == Boss.Orb.CHARGE || o.mode == Boss.Orb.FLY || o.depth > 0;
            if (near != front) continue;
            float x = v.sx(o.x, 0), y = v.sy(o.y, 0), far = o.mode == Boss.Orb.ORBIT ? 1 + 0.16f * o.depth : 1.15f, hot = o.mode == Boss.Orb.CHARGE ? M.smooth(0, Boss.CHARGE, o.t) : o.mode == Boss.Orb.FLY ? 1 : 0;
            g.glow(x, y, 40 * o.size * far * (2.0f + hot), M.alpha(0x70D01C34, o.show * (0.45f + 0.55f * hot)), true);
            if (o.mode == Boss.Orb.FLY) streak(g, o, x, y);
            ball(n++, x, y, o.size * far, b.clock * o.speed * 2 + o.a, o.show);
        }
        if (n == 0) return;
        star[0] = b.clock % 128;
        star[1] = star[2] = star[3] = 0;
        star[4] = 0.4f + b.rage;
        star[5] = 0;
        g.shaded(Shaders.STAR, star, as.noise, null, null, ballXy, ballUv, ballCol, n * 4, ballIdx, n * 6, false);
        batch.begin(g, as.soft, false);
        for (Boss.Orb o : b.orbs) { // 每颗都带一道斜斜的光环
            boolean near = o.mode == Boss.Orb.CHARGE || o.mode == Boss.Orb.FLY || o.depth > 0;
            if (o.show <= 0.02f || near != front || o.mode == Boss.Orb.BOOM) continue;
            float r = 62 * o.size, a = -0.32f + 0.4f * M.sin(o.a * 0.7f), x = v.sx(o.x, 0), y = v.sy(o.y, 0), c = M.cos(a), s = M.sin(a);
            batch.line(x - r * c, y - r * s, x - r * 0.4f * c, y - r * 0.4f * s, 0.3f, 1.6f, M.alpha(0x00E04058, o.show), M.alpha(0xD0E04058, o.show));
            batch.line(x + r * 0.4f * c, y + r * 0.4f * s, x + r * c, y + r * s, 1.6f, 0.3f, M.alpha(0xD0E04058, o.show), M.alpha(0x00E04058, o.show));
            if (o.mode == Boss.Orb.CHARGE) { // 收紧的一圈
                float q = 40 * o.size * (3.4f - 2.2f * M.smooth(0, Boss.CHARGE, o.t));
                for (int i = 0; i < 24; i++) {
                    float a0 = i * M.TAU / 24, a1 = (i + 0.62f) * M.TAU / 24;
                    batch.line(x + q * M.cos(a0), y + q * M.sin(a0), x + q * M.cos(a1), y + q * M.sin(a1), 1.5f, 1.5f, 0xE0FF5A68, 0xE0FF5A68);
                }
            }
        }
        batch.end();
    }

    private void streak(Gfx g, Boss.Orb o, float x, float y) {
        float u = o.t / Boss.FLIGHT, bx = v.sx(M.lerp(o.x, o.fromX, 0.26f * M.smooth(0, 0.4f, u)), 0), by = v.sy(M.lerp(o.y, o.fromY + 60, 0.26f * M.smooth(0, 0.4f, u)), 0);
        batch.begin(g, as.soft, false);
        batch.line(x, y, bx, by, 32 * o.size, 2, 0xB0400A18, 0x00400A18);
        batch.line(x, y, bx, by, 14 * o.size, 1, 0xC0FF4458, 0x00FF4458);
        batch.end();
    }

    // ---------------------------------------------------------------- 刀光、预兆、喷发

    /** 刀走过的路：一片由宽到窄的红 */
    private void trails(Gfx g) {
        for (Boss.Edge e : b.edges) {
            if (e.marks < 2 || e.mode != Boss.Edge.FLY && e.mode != Boss.Edge.FALL) continue;
            float x = v.sx(e.x, 0), y = v.sy(e.y, 0), bx = v.sx(e.past[(e.marks - 1) * 3], 0), by = v.sy(e.past[(e.marks - 1) * 3 + 1], 0);
            float c = M.cos(e.rot) * Boss.HALF, s = M.sin(e.rot) * Boss.HALF, k = M.smooth(0.66f, 0.3f, e.t);
            brush.begin();
            brush.add(x + c, y + s, 3, M.alpha(0xF0FFD0D0, k));
            brush.add(x + c * 0.3f, y + s * 0.3f, 30, M.alpha(0xB0F03048, k));
            brush.add(x - c, y - s, 26, M.alpha(0x90A01028, k));
            brush.add(bx - c * 1.7f, by - s * 1.7f, 9, M.alpha(0x00600818, k));
            brush.draw(g, as.brush, false);
        }
    }

    /** 出手前刃口上走过的一道亮光 */
    private void glints(Gfx g) {
        for (Boss.Edge e : b.edges) {
            if (e.glint < 0.05f || e.fade < 0.5f) continue;
            float x = v.sx(e.x, 0), y = v.sy(e.y, 0), c = M.cos(e.rot), s = M.sin(e.rot), k = e.glint;
            batch.begin(g, as.soft, true);
            batch.line(x - c * 210, y - s * 210, x + c * 318, y + s * 318, 1, 2.6f, M.alpha(0x00FF6070, k), M.alpha(0xF0FFE0DC, k));
            float tx = x + c * 312, ty = y + s * 312;
            batch.line(tx - 46 * k, ty, tx + 46 * k, ty, 1.6f, 1.6f, M.alpha(0xF0FFD8D8, k), M.alpha(0xF0FFD8D8, k));
            batch.line(tx, ty - 60 * k, tx, ty + 60 * k, 1.6f, 1.6f, M.alpha(0xF0FFD8D8, k), M.alpha(0xF0FFD8D8, k));
            batch.end();
            g.glow(tx, ty, 50 * k, M.alpha(0x90FF3850, k), true);
        }
    }

    /** 落点的预兆，画在它身前、人身后 */
    void omens(Gfx g, View view, Boss boss) {
        if (boss.state != Boss.FIGHT) return;
        b = boss;
        v = view;
        float ground = v.sy(b.floor, 0), blink = 0.72f + 0.28f * M.sin(b.clock * 26);
        batch.begin(g, as.soft, false);
        for (Boss.Edge e : b.edges) {
            if (e.mode == Boss.Edge.AIM) { // 一条贯穿全场的细线：低的贴着脚踝，高的齐胸
                float k = M.smooth(0.08f, 0.4f, e.t) * blink, y = v.sy(b.floor + (e.high ? Boss.HIGH : Boss.LOW), 0), x = v.sx(b.x, 0);
                batch.line(x, y, x + e.dir * 1750, y, 1.6f + 1.8f * e.glint, 0.8f, M.alpha(0xF0F0304A, k), M.alpha(0x20F0304A, k));
                batch.line(x, y, x + e.dir * 1750, y, 16, 5, M.alpha(0x48E02040, k), 0x00E02040);
            } else if (e.mode == Boss.Edge.HANG) {
                float lock = e.t > Boss.HANG * (b.stage == 0 ? 1 : b.stage == 1 ? 0.88f : 0.78f) ? 1 : 0, x = v.sx(e.dir, 0), k = M.smooth(0, 0.2f, e.t) * (lock > 0 ? 1 : 0.55f);
                batch.line(x, v.sy(e.y - Boss.HALF, 0), x, ground, 0.8f + 1.4f * lock, 1.4f + 2.4f * lock, M.alpha(0x50F0304A, k), M.alpha(0xF0F0304A, k));
                mark(x, ground, 60 - 18 * lock, k, lock > 0 ? 0xFFFF5060 : 0xFFD02840);
            }
        }
        for (Boss.Orb o : b.orbs) {
            if (o.mode != Boss.Orb.CHARGE && o.mode != Boss.Orb.FLY) continue;
            float k = o.mode == Boss.Orb.CHARGE ? 0.6f * M.smooth(0, Boss.CHARGE, o.t) : 0.6f + 0.4f * o.t / Boss.FLIGHT;
            mark(v.sx(o.toX, 0), ground, Boss.BLAST_R * (o.mode == Boss.Orb.CHARGE ? 1 : 1 - 0.55f * o.t / Boss.FLIGHT), k, 0xFFF0304A);
        }
        if (b.act == Boss.EMBRACE && b.clasp < 0) { // 两侧地上各一道弧，中间是空的
            float k = M.smooth(0.15f, 0.6f, b.t) * blink;
            for (int s = -1; s <= 1; s += 2) {
                float x0 = v.sx(b.x + s * Boss.SAFE, 0), x1 = v.sx(b.x + s * Boss.REACH, 0);
                batch.line(x0, ground, x1, ground, 3.2f, 1.2f, M.alpha(0xF0F0304A, k), M.alpha(0x60F0304A, k));
                batch.line(x0, ground - 8, x1, ground - 8, 20, 6, M.alpha(0x40E02040, k), 0x00E02040);
                batch.line(x0, ground + 4, x0, ground - 46, 2.2f, 0.5f, M.alpha(0xF0FF6070, k), M.alpha(0x00FF6070, k));
            }
        }
        if (b.act == Boss.LANCE && b.beamOn <= 0) {
            float k = M.smooth(0.05f, 0.5f, b.t) * blink, x = v.sx(b.beamFrom, 0);
            batch.line(x, ground, x + b.beamDir * 1240, ground, 2.6f, 1.0f, M.alpha(0xF0F0304A, k), M.alpha(0x30F0304A, k));
            batch.line(v.sx(b.eyeX(), 0), v.sy(b.eyeY(), 0), x, ground, 0.6f, 1.8f, M.alpha(0x40FF5060, k), M.alpha(0xE0FF5060, k));
        }
        batch.end();
    }

    private void mark(float x, float y, float r, float k, int c) {
        for (int i = 0; i < 20; i++) {
            float a0 = i * M.TAU / 20, a1 = (i + 0.66f) * M.TAU / 20;
            batch.line(x + r * M.cos(a0), y + r * 0.17f * M.sin(a0), x + r * M.cos(a1), y + r * 0.17f * M.sin(a1), 1.9f, 1.9f, M.alpha(c, k), M.alpha(c, k));
        }
    }

    /** 压在人身前的：目光、弧光、炸开的黑日、地缝里的火 */
    void strikes(Gfx g, View view, Boss boss) {
        if (!boss.present()) return;
        b = boss;
        v = view;
        float ground = v.sy(b.floor, 0);
        vents(g, ground);
        if (b.beamOn > 0.02f) beam(g, ground);
        if (b.clasp > 0) clasp(g, ground);
        for (Boss.Orb o : b.orbs) if (o.mode == Boss.Orb.BOOM) boom(g, o, ground);
    }

    private void beam(Gfx g, float ground) {
        float k = b.beamOn, ex = v.sx(b.eyeX(), 0), ey = v.sy(b.eyeY(), 0), x = v.sx(b.beamX, 0), w = 1 + 0.25f * M.sin(b.clock * 90);
        batch.begin(g, as.soft, false);
        batch.line(ex, ey, x, ground, 5, 30 * w, M.alpha(0x80C01028, k), M.alpha(0x90C01028, k));
        batch.end();
        batch.begin(g, as.soft, true);
        batch.line(ex, ey, x, ground, 3, 17 * w, M.alpha(0xF0FF3048, k), M.alpha(0xF0FF3048, k));
        batch.line(ex, ey, x, ground, 1.5f, 6.5f * w, M.alpha(0xFFFFE8E0, k), M.alpha(0xFFFFE8E0, k));
        batch.line(x - 120, ground - 2, x + 120, ground - 2, 4, 4, M.alpha(0xD0FF8078, k), M.alpha(0xD0FF8078, k));
        batch.end();
        g.glow(x, ground, 150 * w, M.alpha(0xB0FF3850, k), true);
        g.glow(x, ground, 46, M.alpha(0xF0FFE8E0, k), true);
    }

    /** 犁过的地方：先是一道发亮的裂缝，随后喷出一柱碎晶 */
    private void vents(Gfx g, float ground) {
        boolean any = false;
        for (int i = 0; i < Boss.VENTS; i++) if (b.ventT[i] < Boss.VENT_WAIT + Boss.VENT_TIME) any = true;
        if (!any) return;
        batch.begin(g, as.soft, false);
        for (int i = 0; i < Boss.VENTS; i++) {
            float a = b.ventT[i];
            if (a >= Boss.VENT_WAIT + Boss.VENT_TIME) continue;
            float x = v.sx(b.ventX[i], 0), warm = M.smooth(0, 0.08f, a) * M.smooth(Boss.VENT_WAIT + Boss.VENT_TIME, Boss.VENT_WAIT + 0.1f, a);
            batch.line(x - 50, ground - 1, x + 50, ground + 1, 3.5f, 3.5f, M.alpha(0xF0FF5058, warm), M.alpha(0xF0FF5058, warm));
            batch.line(x - 46, ground - 1, x + 46, ground, 1.3f, 1.3f, M.alpha(0xFFFFE0D0, warm), M.alpha(0xFFFFE0D0, warm));
            float u = (a - Boss.VENT_WAIT) / Boss.VENT_TIME;
            if (u <= 0) continue;
            float e = 1 - (1 - u) * (1 - u) * (1 - u), k = M.smooth(1, 0.45f, u);
            for (int j = 0; j < 5; j++) { // 五根高低不齐的晶刺
                float s = (j - 2) * 15 + 6 * (M.hash(i * 7 + j) - 0.5f), h = (130 + 90 * M.hash(i * 13 + j * 3) - Math.abs(j - 2) * 34) * e, tip = x + s * 1.7f;
                batch.line(x + s, ground + 4, tip, ground - h, 12 * k, 0.6f, M.alpha(0xF05A0A1C, k), M.alpha(0xF0C02038, k));
                batch.line(x + s + 2, ground + 4, tip, ground - h, 4.5f * k, 0.4f, M.alpha(0xF0FF4858, k), M.alpha(0xF0FFD0C8, k));
            }
        }
        batch.end();
    }

    private void clasp(Gfx g, float ground) {
        for (int s = -1; s <= 1; s += 2) {
            float x = v.sx(b.x + s * b.clasp, 0), k = M.smooth(60, 180, b.clasp) * 0.5f + 0.5f;
            for (int layer = 0; layer < 2; layer++) {
                brush.begin();
                for (int i = 0; i <= 12; i++) { // 一弯竖着的月牙，凸面朝里
                    float u = i / 12f, a = -1.25f + 2.35f * u, wide = M.sin(u * M.PI);
                    brush.add(x + s * (150 - 170 * M.cos(a)) , ground - 78 - 190 * M.sin(a) * 0.72f, (layer == 0 ? 44 : 13) * wide, M.alpha(layer == 0 ? 0xD0901028 : 0xF0FFC8C4, k * (0.35f + 0.65f * u)));
                }
                brush.draw(g, layer == 0 ? as.brush : as.soft, layer == 1);
            }
            batch.begin(g, as.soft, true);
            batch.line(x + s * 260, ground - 3, x - s * 6, ground - 3, 1, 6, 0x00FF5060, 0xD0FF7078);
            batch.end();
        }
    }

    private void boom(Gfx g, Boss.Orb o, float ground) {
        float u = o.t / Boss.BOOM, e = 1 - (1 - u) * (1 - u) * (1 - u), k = M.smooth(1, 0.35f, u), x = v.sx(o.toX, 0), r = Boss.BLAST_R * (0.35f + 0.75f * e);
        g.glow(x, ground - 20, r * 2.0f, M.alpha(0x90E02840, k), true);
        g.save();
        g.translate(x, ground - 14);
        g.circle(0, 0, r * 0.62f * (1 - 0.6f * u), M.alpha(0xF0100208, k));
        g.restore();
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 22; i++) {
            float a = -M.PI * (0.04f + 0.92f * M.hash(i * 7 + (int) o.toX)), r0 = r * (0.35f + 0.35f * e), r1 = r * (0.8f + 0.8f * M.hash(i * 5 + 1)) * e + 12;
            batch.line(x + M.cos(a) * r0, ground - 8 + M.sin(a) * r0, x + M.cos(a) * r1, ground - 8 + M.sin(a) * r1, 6 * k, 0.4f, M.alpha(0xF0B01830, k), M.alpha(0xF0FF9890, k));
        }
        batch.line(x - r * 1.5f, ground, x + r * 1.5f, ground, 3 * k, 3 * k, M.alpha(0xE0FF6068, k), M.alpha(0xE0FF6068, k));
        batch.end();
    }

    /** 曝：盖住整个天地的光，和碑后面那几条影子 */
    void blaze(Gfx g, View view, Boss boss, float w, float h) {
        if (boss.glare <= 0.01f || !boss.fighting()) return;
        b = boss;
        v = view;
        float ex = v.sx(b.eyeX(), 0), ey = v.sy(b.eyeY(), 0);
        glare[0] = ex;
        glare[1] = ey;
        glare[2] = b.clock % 64;
        glare[3] = b.glare;
        glare[20] = v.sy(b.floor, 0);
        for (int i = 0; i < 8; i++) {
            boolean on = i < b.stones;
            glare[4 + i * 2] = on ? v.sx(b.stoneX[i], 0) : ex;
            glare[5 + i * 2] = on ? v.sy(b.floor + b.stoneTop[i], 0) : ey;
        }
        g.effect(Shaders.GLARE, -w * 0.5f, -h * 0.6f, w * 1.5f, h * 1.6f, glare, as.noise, null);
        float r = b.glare;
        g.glow(ex, ey, 300 + 260 * r, M.alpha(0xB0FF4058, r), true);
        g.glow(ex, ey, 120 + 60 * r, M.alpha(0xF0FFE8E4, r * r), true);
        for (int i = 0; i < b.stones; i++) { // 碑顶勾一道亮边，告诉人哪儿能躲
            float x = v.sx(b.stoneX[i], 0), y = v.sy(b.floor + b.stoneTop[i], 0);
            g.glow(x, y + 60, 90, M.alpha(0x60FF8078, Math.min(1, r * 2)), true);
        }
    }
}
