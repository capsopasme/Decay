package io.github.capsopasme.decay.game;

/**
 * 大氅：立绘上那件破边披风。质点网格给出走势，每个格点直接到画上对应的位置取色（{@link CloakArt}），
 * 所以怎么飘都还是画里的褶子和破口。
 *
 * 动静全看 {@link #stir}：平息时只有一道道缓慢的长波，收得窄；出手的一瞬猛然铺开、破边烧起紫焰，
 * 随后自己慢慢敛回去。所有波动用累加的时钟推进，快慢切换时不会跳。
 */
final class Mantle {
    static final int N = CloakArt.N, ROWS = CloakArt.ROWS;
    private static final int MID = ROWS / 2;

    final Verlet v = new Verlet(N * ROWS);
    private final float[] width = new float[N];
    private final float seg, phase, turb;
    private final float[] xy = new float[N * ROWS * 2];
    private final int[] colors = new int[N * ROWS];
    private final short[] idx = new short[(N - 1) * (ROWS - 1) * 6];

    /** 0 平息，1 激荡 */
    float stir;
    /** 横向张开的程度，1 为画上的宽度 */
    float open = 0.8f;
    private float slow, quick, flow;

    /** 裹紧：0 照常飘着，1 整幅披风收拢在身前，裹成一枚茧。茧沿着颈、腰、踝这条中线竖着立 */
    float wrap;
    private final float[] axis = new float[6];
    private static final float[] GIRTH = {12, 25, 33, 35, 32, 27, 22, 15};

    /** 茧的中线：颈、胯、两踝之间（世界坐标） */
    void hug(float nx, float ny, float px, float py, float fx, float fy) {
        axis[0] = nx;
        axis[1] = ny;
        axis[2] = px;
        axis[3] = py;
        axis[4] = fx;
        axis[5] = fy;
    }

    /** 茧上的一点：along 从领口到下摆，across 从背后到身前 */
    private void cocoon(float along, float across, float fat, float[] out) {
        float s = M.clamp(along + (across - 0.5f) * 0.10f, 0, 1), k = s * 2, y = s < 0.5f ? M.lerp(axis[1], axis[3], k) : M.lerp(axis[3], axis[5], k - 1);
        float x = s < 0.5f ? M.lerp(axis[0], axis[2], k) : M.lerp(axis[2], axis[4], k - 1), g = s * (GIRTH.length - 1);
        int i = Math.min(GIRTH.length - 2, (int) g);
        float w = M.lerp(GIRTH[i], GIRTH[i + 1], g - i) * fat * (1 + 0.035f * M.sin(quick * 1.7f + s * 9));
        // 布不是平贴上去的：从背后绕到身前，靠边的地方折叠得密
        float a = (across - 0.5f) * 2, bend = M.sin(a * 1.32f) / M.sin(1.32f);
        out[0] = x + bend * w + 3.5f * M.sin(s * 5.2f + 1 + across * 2.2f);
        out[1] = y - (across - 0.5f) * 9 * s;
    }

    private final float[] point = new float[2];

    /** 每一段布面朝哪：1 正面朝外；转身的一瞬是 -1，随后从领口到梢依次翻回来 */
    private final float[] face = new float[N];
    private float turned = 9;

    /** 主角转身：坐标镜像，布面留在原来的朝向，等着被带过去 */
    void flip() {
        v.flip();
        for (int i = 0; i < N; i++) face[i] = -face[i];
        turned = 0;
    }

    /** length 是从领口到梢的长度，宽度按画上的比例跟着走，再乘 spread */
    Mantle(float length, float spread, float phase, float turb) {
        this.phase = phase;
        this.turb = turb;
        seg = length / (N - 1);
        java.util.Arrays.fill(face, 1);
        for (int i = 0; i < N; i++) width[i] = CloakArt.WIDTH[i] * length / CloakArt.LENGTH * spread;
        for (int i = 0, n = 0; i + 1 < N; i++) {
            for (int r = 0; r + 1 < ROWS; r++) {
                int a = i * ROWS + r, c = a + ROWS;
                short[] q = {(short) a, (short) c, (short) (a + 1), (short) (a + 1), (short) c, (short) (c + 1)};
                System.arraycopy(q, 0, idx, n, 6);
                n += 6;
            }
        }
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                if (i + 1 < N) v.link(k, k + ROWS, seg, 1, false);
                if (i + 2 < N) v.link(k, k + 2 * ROWS, seg * 2, 0.34f, false); // 抗弯：急转时也是一道弧
                if (i + 5 < N) v.link(k, k + 5 * ROWS, seg * 5, 0.07f, false);
                if (r + 1 < ROWS) {
                    v.link(k, k + 1, width[i] * 1.3f / (ROWS - 1), 0.25f, true);
                    if (i + 1 < N) {
                        float diag = M.hypot(seg, width[i] * 1.3f / (ROWS - 1));
                        v.link(k, k + ROWS + 1, diag, 0.12f, true);
                        v.link(k + 1, k + ROWS, diag, 0.12f, true);
                    }
                }
            }
        }
    }

    /** 重力朝哪边：镜天里倒着跑的时候是 -1 */
    float pull = 1;

    void reset(float x, float y, float dx) {
        for (int i = 0; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                v.place(i * ROWS + r, x + dx * seg * i, y + (0.5f - r / (ROWS - 1f)) * width[i] - i * 2, 0);
            }
        }
    }

    /**
     * @param a 上、中、下三个固定点 (x,y,z)
     * @param dirX 根部出风方向
     */
    void step(float[] a, float dirX, float dirY, float airX, float airY, float swirl, float cx, float cy) {
        float dt = Verlet.H;
        slow += dt * M.lerp(1.5f, 4.6f, stir);
        quick += dt * M.lerp(2.6f, 9.5f, stir);
        flow += dt * M.lerp(0.55f, 3.4f, stir);
        turned += dt;
        for (int i = 0; i < N; i++) {
            if (turned > 0.05f + 0.22f * i / (N - 1f)) face[i] = M.approach(face[i], 1, 13, dt);
        }
        for (int r = 0; r < ROWS; r++) {
            float k = r / (ROWS - 1f) * 2;
            int o = k < 1 ? 0 : 3;
            float f = k < 1 ? k : k - 1;
            v.pin(r, M.lerp(a[o], a[o + 3], f), M.lerp(a[o + 1], a[o + 4], f), M.lerp(a[o + 2], a[o + 5], f));
        }
        float calm = 1 - stir;
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f), amp = turb * (0.12f + 0.88f * t) * M.lerp(0.30f, 1, stir);
            float w1 = M.sin(i * 0.24f - slow + phase), w2 = M.sin(i * M.lerp(0.36f, 0.62f, stir) - quick + phase * 2.3f);
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r;
                float ty = amp * (w1 + (0.25f + 0.55f * stir) * w2);
                float tz = amp * 0.5f * M.sin(i * 0.3f - slow * 0.8f + phase + r * 0.8f);
                float wx = airX + amp * 0.25f * stir * w2, wy = airY + ty, drag = 3.9f + 1.6f * calm, grav = -200 * pull;
                if (swirl > 0.01f) { // 翻身时气流绕身成环，把大氅裹起来
                    float dx = v.p[k * 3] - cx, dy = v.p[k * 3 + 1] - cy;
                    float rad = M.hypot(dx, dy) + 1;
                    float ring = 30 + 62 * t + (r - MID) * 9 * t;
                    float spin = 10.5f * rad, pullIn = (ring - rad) * 9;
                    wx = M.lerp(wx, dy / rad * spin + dx / rad * pullIn, swirl);
                    wy = M.lerp(wy, -dx / rad * spin + dy / rad * pullIn, swirl);
                    drag = M.lerp(drag, 17, swirl);
                    grav *= 1 - swirl;
                }
                v.integrate(k, wx, wy, tz, drag, grav);
            }
        }
        shape(a, dirX, dirY, swirl);
        v.solve(3);
    }

    /** 版型记忆：把每一段横向撑到该有的宽度，根部顺着身体引出去 */
    private void shape(float[] a, float dirX, float dirY, float swirl) {
        float[] p = v.p;
        for (int i = 1; i < N; i++) {
            int mid = (i * ROWS + MID) * 3, prev = ((i - 1) * ROWS + MID) * 3;
            float tx = p[mid] - p[prev], ty = p[mid + 1] - p[prev + 1], d = M.hypot(tx, ty) + 1e-4f;
            float nx = ty / d, ny = -tx / d;
            if (turned > 0.4f && i < 3 && nx * -dirY + ny * dirX < 0) { // 根部不许翻面
                nx = -nx;
                ny = -ny;
            }
            float twist = 0.90f + 0.20f * M.cos(i * 0.26f - slow * 0.7f + phase) * (0.5f + stir);
            float full = width[i] * M.clamp(twist * open, 0.25f, 1.4f), k = 0.055f;
            for (int r = 0; r < ROWS; r++) {
                if (r == MID) continue;
                int o = (i * ROWS + r) * 3;
                float side = (0.5f - r / (ROWS - 1f)) * face[i];
                p[o] += (p[mid] + nx * full * side - p[o]) * k;
                p[o + 1] += (p[mid + 1] + ny * full * side - p[o + 1]) * k;
            }
            if (i < 7) {
                float g = 0.12f * (7 - i) / 6 * (1 - 0.8f * swirl);
                for (int r = 0; r < ROWS; r++) {
                    int o = (i * ROWS + r) * 3, b = r * 3;
                    p[o] += (p[b] + dirX * seg * i - p[o]) * g;
                    p[o + 1] += (p[b + 1] + dirY * seg * i - p[o + 1]) * g;
                }
            }
        }
    }

    /** 落到地上的部分铺在地面，不穿下去 */
    void rest(float floor) {
        for (int i = 1; i < N; i++) {
            for (int r = 0; r < ROWS; r++) {
                int o = (i * ROWS + r) * 3 + 1;
                float low = floor + 7 + 4 * (ROWS - 1 - r);
                if (v.p[o] < low) v.p[o] += (low - v.p[o]) * 0.5f;
            }
        }
    }

    /** 把整幅往某个方向猛推一把：出招、起跳时的那一下抖开 */
    void gust(float x, float y) {
        float[] q = v.q;
        for (int i = 1; i < N; i++) {
            float t = i / (N - 1f), k = Verlet.H * (float) Math.sin(Math.PI * Math.min(1, t * 1.15f));
            for (int r = 0; r < ROWS; r++) {
                int o = (i * ROWS + r) * 3;
                q[o] -= x * k;
                q[o + 1] -= y * k;
            }
        }
    }

    private final float[] midX = new float[N], midY = new float[N], soft = new float[N];

    private static void relax(float[] a, float[] tmp) {
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 1; i + 1 < N; i++) tmp[i] = (a[i - 1] + 2 * a[i] + a[i + 1]) * 0.25f;
            System.arraycopy(tmp, 1, a, 1, N - 2);
        }
    }

    void draw(Gfx g, View view, Assets as, Soul soul, int tint) {
        mesh(g, view, as, soul, v.p, face, tint, stir);
    }

    void copyFace(float[] out) {
        System.arraycopy(face, 0, out, 0, N);
    }

    /** 用给定的质点坐标画（残影复用同一套网格） */
    void mesh(Gfx g, View view, Assets as, Soul soul, float[] p, float[] face, int tint, float loose) {
        for (int i = 0; i < N; i++) {
            midX[i] = p[(i * ROWS + MID) * 3];
            midY[i] = p[(i * ROWS + MID) * 3 + 1];
        }
        relax(midX, soft); // 中线抹平，急转弯处才不起棱角
        relax(midY, soft);
        for (int i = 0; i < N; i++) {
            int a = Math.max(0, i - 2), b = Math.min(N - 1, i + 2);
            float tx = midX[b] - midX[a], ty = midY[b] - midY[a], d = M.hypot(tx, ty) + 1e-4f;
            float nx = ty / d, ny = -tx / d;
            // 弯得越急，那一段收得越窄，内侧的网格不会交叠
            float squeeze = M.clamp(d / (seg * (b - a)) * 1.25f - 0.15f, 0.35f, 1);
            // 这一段布面朝哪：由上下两缘的前后错位看出来，迎光亮、背光沉
            int top = i * ROWS * 3, low = (i * ROWS + ROWS - 1) * 3;
            float az = (p[top + 2] - p[low + 2]) / (width[i] + 1), lit = M.clamp(0.84f + 0.34f * (nx * 0.55f + ny * 0.62f) * face[i] + az * 0.7f, 0.58f, 1);
            for (int r = 0; r < ROWS; r++) {
                int k = i * ROWS + r, o = k * 3;
                float side = (0.5f - r / (ROWS - 1f)) * face[i], full = width[i] * 1.12f * squeeze;
                float across = (p[o] - midX[i]) * nx + (p[o + 1] - midY[i]) * ny;
                across = side == 0 ? 0 : side > 0 ? M.clamp(across * 1.12f, full * side * 0.5f, full * side * 1.35f)
                        : M.clamp(across * 1.12f, full * side * 1.35f, full * side * 0.5f);
                float z = p[o + 2];
                xy[k * 2] = view.sx(midX[i] + nx * across, z);
                xy[k * 2 + 1] = view.sy(midY[i] + ny * across, z);
                colors[k] = M.mix(0xFF000000, tint, lit) & 0xFFFFFF | tint & 0xFF000000;
            }
        }
        if (wrap > 0.01f && p == v.p) {
            float k = wrap * wrap * (3 - 2 * wrap);
            for (int i = 0; i < N; i++) {
                for (int r = 0; r < ROWS; r++) {
                    int o = i * ROWS + r;
                    float across = r / (ROWS - 1f);
                    // 下摆先甩过来，领口后收紧；一边收一边旋
                    float late = M.clamp(k * 1.35f - 0.35f * (1 - i / (N - 1f)), 0, 1);
                    cocoon(i / (N - 1f), across, 1 + 0.9f * (1 - late), point);
                    xy[o * 2] = M.lerp(xy[o * 2], view.sx(point[0], 0), late);
                    xy[o * 2 + 1] = M.lerp(xy[o * 2 + 1], view.sy(point[1], 0), late);
                    float lit = 0.56f + 0.44f * M.smooth(0.15f, 0.78f, across) - 0.18f * M.smooth(0.86f, 1, across);
                    colors[o] = M.mix(colors[o], M.mix(0xFF000000, tint, lit), late) & 0xFFFFFF | tint & 0xFF000000;
                }
            }
        }
        int q = (N * 2 / 3 * ROWS + MID) * 2, w = MID * 2, t0 = N / 2 * ROWS * 2, t1 = (N / 2 * ROWS + ROWS - 1) * 2;
        soul.axes(xy[w] - xy[q], xy[w + 1] - xy[q + 1], xy[t1] - xy[t0], xy[t1 + 1] - xy[t0 + 1]); // 画上往右是领口，往下是下缘
        soul.paint(g, as.noise, as.cape, flow, loose, xy, CloakArt.UV, colors, N * ROWS, idx, idx.length);
    }

    /** 从披风上借一块料子（下摆、广袖用）：along 0 领口 1 梢，across 0 上缘 1 下缘，写出画上的像素位置 */
    static void swatch(float along, float across, float[] out, int o) {
        float x = M.clamp(along, 0, 1) * (N - 1), y = M.clamp(across, 0, 1) * (ROWS - 1);
        int i = Math.min(N - 2, (int) x), r = Math.min(ROWS - 2, (int) y), a = (i * ROWS + r) * 2, b = a + ROWS * 2;
        float[] t = CloakArt.UV;
        for (int k = 0; k < 2; k++) {
            out[o + k] = M.lerp(M.lerp(t[a + k], t[b + k], x - i), M.lerp(t[a + 2 + k], t[b + 2 + k], x - i), y - r);
        }
    }
}
