package io.github.capsopasme.decay.game;

/** 动作特效：残影、弧光、流星尾、速度线、冲击波、墨点 */
final class Fx {
    private static final int GHOSTS = 8, TRAIL = 24, DROPS = 140, RINGS = 4;

    private final HeroBody.Ghost[] ghosts = new HeroBody.Ghost[GHOSTS];
    private int nextGhost;

    /** 两只脚各一条弧光 */
    private final float[][] arc = new float[2][TRAIL * 2];
    private final float[] arcAge = new float[TRAIL];
    private final float[] strip = new float[TRAIL * 4];
    private final int[] stripC = new int[TRAIL * 4];
    private final short[] stripIdx = new short[(TRAIL - 1) * 6];

    private final float[] dx = new float[DROPS], dy = new float[DROPS], dvx = new float[DROPS], dvy = new float[DROPS],
            life = new float[DROPS], max = new float[DROPS], size = new float[DROPS];
    private final int[] dcol = new int[DROPS];
    private int nextDrop;

    private final float[] rx = new float[RINGS], ry = new float[RINGS], rage = new float[RINGS], rsize = new float[RINGS];
    private int nextRing;

    private final float[] shape = new float[64];
    private final Rng rng = new Rng(9);
    float shake, flash, speedLines;

    Fx() {
        for (int i = 0; i < GHOSTS; i++) ghosts[i] = new HeroBody.Ghost();
        for (int i = 0; i + 1 < TRAIL; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, stripIdx, i * 6, 6);
        }
        java.util.Arrays.fill(arcAge, 9);
        java.util.Arrays.fill(rage, 9);
    }

    void ghost(HeroBody body, Rig rig, int tint) {
        body.capture(ghosts[nextGhost], rig, tint);
        nextGhost = (nextGhost + 1) % GHOSTS;
    }

    /** 每个固定步长记录一次弧光轨迹；active 为假时只老化 */
    void track(Rig rig, boolean active, int foot0, int foot1) {
        System.arraycopy(arc[0], 0, arc[0], 2, (TRAIL - 1) * 2);
        System.arraycopy(arc[1], 0, arc[1], 2, (TRAIL - 1) * 2);
        System.arraycopy(arcAge, 0, arcAge, 1, TRAIL - 1);
        arc[0][0] = rig.x(foot0) - Rig.OBL_X * rig.z(foot0);
        arc[0][1] = rig.y(foot0);
        arc[1][0] = rig.x(foot1) - Rig.OBL_X * rig.z(foot1);
        arc[1][1] = rig.y(foot1);
        arcAge[0] = active ? 0 : 9;
    }

    void ring(float x, float y, float size) {
        rx[nextRing] = x;
        ry[nextRing] = y;
        rage[nextRing] = 0;
        rsize[nextRing] = size;
        nextRing = (nextRing + 1) % RINGS;
    }

    /** 墨点飞溅 */
    void splash(float x, float y, int count, float speed, float up, float violetShare) {
        for (int i = 0; i < count; i++) {
            int k = nextDrop;
            nextDrop = (nextDrop + 1) % DROPS;
            float a = rng.range(0, M.TAU), s = speed * rng.range(0.25f, 1);
            dx[k] = x + rng.range(-16, 16);
            dy[k] = y + rng.range(0, 8);
            dvx[k] = M.cos(a) * s;
            dvy[k] = Math.abs(M.sin(a)) * s * up;
            life[k] = max[k] = rng.range(0.3f, 0.8f);
            size[k] = rng.range(1.5f, 5.5f);
            dcol[k] = rng.next() < violetShare ? 0xFF8A45E6 : 0xFF16111F;
        }
    }

    void step(float dt) {
        for (HeroBody.Ghost gh : ghosts) gh.age += dt;
        for (int i = 0; i < TRAIL; i++) arcAge[i] += dt;
        for (int i = 0; i < RINGS; i++) rage[i] += dt;
        for (int k = 0; k < DROPS; k++) {
            if (life[k] <= 0) continue;
            life[k] -= dt;
            dvy[k] -= 900 * dt;
            dvx[k] *= 1 - 1.5f * dt;
            dx[k] += dvx[k] * dt;
            dy[k] += dvy[k] * dt;
        }
        shake = M.approach(shake, 0, 9, dt);
        flash = M.approach(flash, 0, 12, dt);
        speedLines = M.approach(speedLines, 0, 8, dt);
    }

    void shift(float x, float y) {
        for (HeroBody.Ghost gh : ghosts) gh.age = 1e9f;
        java.util.Arrays.fill(arcAge, 9);
        for (int k = 0; k < DROPS; k++) {
            dx[k] += x;
            dy[k] += y;
        }
        for (int i = 0; i < RINGS; i++) {
            rx[i] += x;
            ry[i] += y;
        }
    }

    void behind(Gfx g, View v, HeroBody body) {
        for (int i = 0; i < GHOSTS; i++) {
            HeroBody.Ghost gh = ghosts[(nextGhost + i) % GHOSTS];
            if (gh.age < 0.3f) body.drawGhost(g, v, gh, 0.55f * (1 - gh.age / 0.3f));
        }
        for (int i = 0; i < RINGS; i++) {
            if (rage[i] < 0.55f) drawRing(g, v, i);
        }
    }

    private static final float[] ARC_OUT = {1f, 0.55f, 0.12f}, ARC_IN = {0.30f, 0.12f, -0.02f};

    private void arcs(Gfx g, View v) {
        for (int foot = 0; foot < 2; foot++) {
            float[] a = arc[foot];
            for (int layer = 0; layer < 3; layer++) {
                boolean any = false;
                for (int i = 0; i < TRAIL; i++) {
                    int p = Math.max(0, i - 1) * 2, n = Math.min(TRAIL - 1, i + 1) * 2;
                    float x = v.sx(a[i * 2], 0), y = v.sy(a[i * 2 + 1], 0);
                    float tx = a[n] - a[p], ty = -(a[n + 1] - a[p + 1]);
                    float d = M.hypot(tx, ty) + 1e-3f;
                    float live = M.clamp(1 - arcAge[i] / 0.2f, 0, 1);
                    any |= live > 0;
                    float w = 30 * live * M.sin(M.PI * M.clamp(0.12f + i / (TRAIL - 1f) * 0.88f, 0, 1));
                    float out = w * ARC_OUT[layer], in = w * ARC_IN[layer];
                    strip[i * 4] = x - ty / d * out;
                    strip[i * 4 + 1] = y + tx / d * out;
                    strip[i * 4 + 2] = x - ty / d * in;
                    strip[i * 4 + 3] = y + tx / d * in;
                    float fade = live * (1 - i / (float) TRAIL);
                    int col = layer == 0 ? (foot == 0 ? 0xB0160C28 : 0x90241238)
                            : layer == 1 ? (foot == 0 ? 0xE08838F0 : 0xC06424C8) : 0xF8F0E4FF;
                    stripC[i * 2] = M.alpha(col, fade);
                    stripC[i * 2 + 1] = M.alpha(col, fade * 0.25f);
                }
                if (any) g.tris(null, strip, null, stripC, TRAIL * 2, stripIdx, stripIdx.length, 0, false);
            }
        }
    }

    /** 落地墨环：一圈粗细不匀的笔触向外扩 */
    private void drawRing(Gfx g, View v, int i) {
        float u = rage[i] / 0.55f;
        float e = 1 - (1 - u) * (1 - u) * (1 - u);
        float cx = v.sx(rx[i], 0), cy = v.sy(ry[i], 0);
        float r = 28 + rsize[i] * e;
        int n = 56;
        float px = 0, py = 0;
        for (int k = 0; k <= n; k++) {
            float a = k * M.TAU / n;
            float wob = 1 + (M.noise(k % n * 0.3f + i * 19) - 0.5f) * 0.2f;
            float x = cx + M.cos(a) * r * wob, y = cy + M.sin(a) * r * 0.24f * wob;
            if (k > 0) {
                float w = (1 - u) * (5 + 10 * M.hash(i * 31 + k));
                g.line(px, py, x, y, w, M.alpha(0xD0140E20, 1 - u));
                g.line(px, py - 3, x, y - 3, w * 0.35f, M.alpha(0xD09A55F0, 1 - u));
            }
            px = x;
            py = y;
        }
        // 冲起的墨锋：一笔笔向外甩的弯笔触，起笔重、收笔尖
        for (int k = 0; k < 11; k++) {
            float a = M.PI * (k + 0.5f) / 11 + (M.hash(i * 13 + k) - 0.5f) * 0.3f;
            float grow = M.smooth(0, 0.22f, u);
            float len = (30 + 84 * M.hash(i * 7 + k)) * grow;
            float x0 = cx + M.cos(a) * r * 0.55f, y0 = cy;
            float x1 = x0 + M.cos(a) * len * 0.55f, y1 = y0 - M.sin(a) * len * 0.95f;
            float x2 = x0 + M.cos(a) * len * 1.25f, y2 = y0 - M.sin(a) * len * 0.8f - 6;
            brush(g, x0, y0, x1, y1, x2, y2, (3 + 6 * M.hash(i * 3 + k)) * (1 - u),
                    M.alpha(k % 3 == 0 ? 0xC87B34DA : 0xC8161020, 1 - u), M.smooth(0.35f, 1, u));
        }
    }

    private static final int BN = 8;
    private final float[] bxy = new float[BN * 4];
    private final int[] bc = new int[BN * 4];
    private static final short[] BIDX = new short[(BN - 1) * 6];

    static {
        for (int i = 0; i + 1 < BN; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, BIDX, i * 6, 6);
        }
    }

    /** 二次曲线上的一笔；from 之前的部分已经“干掉”了 */
    private void brush(Gfx g, float x0, float y0, float x1, float y1, float x2, float y2, float width, int color, float from) {
        for (int i = 0; i < BN; i++) {
            float s = i / (BN - 1f), t = M.lerp(from, 1, s), n = 1 - t;
            float x = n * n * x0 + 2 * n * t * x1 + t * t * x2, y = n * n * y0 + 2 * n * t * y1 + t * t * y2;
            float tx = 2 * n * (x1 - x0) + 2 * t * (x2 - x1), ty = 2 * n * (y1 - y0) + 2 * t * (y2 - y1);
            float d = M.hypot(tx, ty) + 1e-3f;
            float w = width * M.sin(M.PI * M.clamp(0.22f + s * 0.78f, 0, 1));
            bxy[i * 4] = x - ty / d * w;
            bxy[i * 4 + 1] = y + tx / d * w;
            bxy[i * 4 + 2] = x + ty / d * w;
            bxy[i * 4 + 3] = y - tx / d * w;
            bc[i * 2] = bc[i * 2 + 1] = color;
        }
        g.tris(null, bxy, null, bc, BN * 2, BIDX, BIDX.length, 0, false);
    }

    /** 世界里的墨点 */
    void drops(Gfx g, View v) {
        arcs(g, v); // 弧光压在身前才够亮
        for (int k = 0; k < DROPS; k++) {
            if (life[k] <= 0) continue;
            float u = life[k] / max[k];
            float x = v.sx(dx[k], 0), y = v.sy(dy[k], 0);
            g.line(x, y, x - dvx[k] * 0.018f, y + dvy[k] * 0.018f, size[k] * (0.4f + 0.6f * u), M.alpha(dcol[k], u));
        }
    }

    /** 盖在整屏上的：速度线、闪光 */
    void screen(Gfx g, View v, float w, float h) {
        if (speedLines > 0.03f) {
            for (int i = 0; i < 22; i++) {
                float y = M.hash(i * 3 + 7) * h;
                float len = 90 + M.hash(i) * 260;
                float x = ((M.hash(i * 11) * (w + 600) - v.time * (1900 + 900 * M.hash(i * 5))) % (w + 600) + w + 600) % (w + 600) - 300;
                g.line(x, y, x + len, y, 1 + 2.4f * M.hash(i * 2), M.alpha(0x9016101F, speedLines));
            }
        }
        if (flash > 0.02f) g.rect(0, 0, w, h, M.alpha(0x66E9DCFF, flash));
    }

    /** 下冲时裹住前脚的流星头与尾焰 */
    void comet(Gfx g, View v, Rig rig, float vx, float vy, float amount) {
        if (amount <= 0.02f) return;
        float x = v.sx(rig.x(Rig.TOE_N), rig.z(Rig.TOE_N)), y = v.sy(rig.y(Rig.TOE_N), rig.z(Rig.TOE_N));
        float d = M.hypot(vx, vy) + 1;
        float ux = -vx / d, uy = vy / d; // 屏幕坐标里指向来路
        for (int i = 0; i < 3; i++) {
            float side = (i - 1) * 22;
            float len = (i == 1 ? 300 : 170) * amount * (0.85f + 0.15f * M.sin(v.time * 40 + i));
            shape[0] = x - uy * side * 0.4f - ux * 16;
            shape[1] = y + ux * side * 0.4f - uy * 16;
            shape[2] = x + ux * 60 - uy * (side + 13);
            shape[3] = y + uy * 60 + ux * (side + 13);
            shape[4] = x + ux * len - uy * side;
            shape[5] = y + uy * len + ux * side;
            shape[6] = x + ux * 60 - uy * (side - 13);
            shape[7] = y + uy * 60 + ux * (side - 13);
            g.poly(shape, 4, M.alpha(i == 1 ? 0xB0642AD0 : 0x90241638, amount));
        }
        g.glow(x, y, 62 * amount, 0xAA8A35FF, true);
        g.glow(x, y, 20 * amount, 0xFFEBD8FF, true);
    }
}
