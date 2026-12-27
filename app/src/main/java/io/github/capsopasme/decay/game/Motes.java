package io.github.capsopasme.decay.game;

/** 火星、光点、碎块、羽毛：又小又多，攒成一批画。环是一圈往外荡开的光 */
final class Motes {
    /** 拖着尾巴的火星；软软的光点；打着转的碎块；羽毛 */
    static final int SPARK = 0, GLOW = 1, CHIP = 2, PLUME = 3;
    private static final int MOST = 420, RINGS = 14;

    private final float[] x = new float[MOST], y = new float[MOST], vx = new float[MOST], vy = new float[MOST], age = new float[MOST], life = new float[MOST],
            size = new float[MOST], rot = new float[MOST], spin = new float[MOST];
    private final int[] kind = new int[MOST], col = new int[MOST];
    private int next;

    private final float[] rx = new float[RINGS], ry = new float[RINGS], rr = new float[RINGS], ra = new float[RINGS], rl = new float[RINGS], rv = new float[RINGS], rw = new float[RINGS];
    private final int[] rc = new int[RINGS];
    private int nextRing;
    private final Rng rng = new Rng(77);
    private final Batch batch = new Batch();

    void clear() {
        java.util.Arrays.fill(life, 0);
        java.util.Arrays.fill(rl, 0);
    }

    void emit(int k, float px, float py, float ux, float uy, float s, float t, int c) {
        int i = next;
        next = (next + 1) % MOST;
        kind[i] = k;
        x[i] = px;
        y[i] = py;
        vx[i] = ux;
        vy[i] = uy;
        size[i] = s;
        age[i] = 0;
        life[i] = t;
        col[i] = c;
        rot[i] = rng.range(0, M.TAU);
        spin[i] = rng.range(-9, 9);
    }

    /** 炸开一把；along 是整体往右带多快 */
    void burst(int k, float px, float py, int n, float speed, float along, float s, float t, int c0, int c1) {
        for (int i = 0; i < n; i++) {
            float a = rng.range(0, M.TAU), v = speed * (0.25f + 0.75f * rng.next());
            emit(k, px + M.cos(a) * 8, py + M.sin(a) * 8, M.cos(a) * v + along, M.sin(a) * v + speed * 0.12f, s * rng.range(0.5f, 1.3f), t * rng.range(0.6f, 1.2f), rng.next() < 0.5f ? c0 : c1);
        }
    }

    void ring(float px, float py, float r, float t, float wide, float along, int c) {
        int i = nextRing;
        nextRing = (nextRing + 1) % RINGS;
        rx[i] = px;
        ry[i] = py;
        rr[i] = r;
        ra[i] = 0;
        rl[i] = t;
        rv[i] = along;
        rw[i] = wide;
        rc[i] = c;
    }

    void step(float dt) {
        for (int i = 0; i < MOST; i++) {
            if (age[i] >= life[i]) continue;
            age[i] += dt;
            int k = kind[i];
            float drag = k == PLUME ? 2.6f : k == GLOW ? 1.8f : 1.1f, fall = k == PLUME ? 90 : k == GLOW ? -20 : k == CHIP ? 1300 : 520;
            vx[i] -= vx[i] * drag * dt;
            vy[i] -= (vy[i] * drag + fall) * dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            rot[i] += spin[i] * dt;
        }
        for (int i = 0; i < RINGS; i++) if (ra[i] < rl[i]) {
            ra[i] += dt;
            rx[i] += rv[i] * dt;
        }
    }

    void shift(float d) {
        for (int i = 0; i < MOST; i++) x[i] += d;
        for (int i = 0; i < RINGS; i++) rx[i] += d;
    }

    void draw(Gfx g, Assets as, View v, Mesh m) {
        batch.begin(g, as.soft, false);
        for (int i = 0; i < MOST; i++) {
            if (age[i] >= life[i] || kind[i] != SPARK) continue;
            float u = 1 - age[i] / life[i], px = v.sx(x[i], 0), py = v.sy(y[i], 0), w = size[i] * (0.35f + 0.65f * u);
            int c = M.alpha(col[i], Math.min(1, u * 2.2f));
            batch.line(px, py, px - vx[i] * 0.030f, py + vy[i] * 0.030f, w, 0.3f, c, c & 0xFFFFFF);
        }
        batch.end();
        for (int i = 0; i < MOST; i++) {
            if (age[i] >= life[i] || kind[i] != GLOW) continue;
            float u = 1 - age[i] / life[i], px = v.sx(x[i], 0), py = v.sy(y[i], 0);
            g.glow(px, py, size[i] * 3.4f, M.alpha(col[i], 0.42f * u), false);
            g.glow(px, py, size[i] * 1.2f, M.alpha(0xFFFFFFFF, 0.9f * u), false);
        }
        m.begin(g);
        for (int i = 0; i < MOST; i++) {
            if (age[i] >= life[i] || kind[i] < CHIP) continue;
            float u = 1 - age[i] / life[i], px = v.sx(x[i], 0), py = v.sy(y[i], 0), s = size[i], c = M.cos(rot[i]), n = M.sin(rot[i]);
            int k = M.alpha(col[i], Math.min(1, u * 3));
            if (kind[i] == CHIP) {
                int d = M.mix(k, k & 0xFF000000, 0.45f);
                float w = 0.30f + 0.35f * M.hash(i), t = 0.9f * M.sin(rot[i] * 1.7f); // 细长的碎片，翻着面
                m.tri(px + c * s * 1.25f, py + n * s * 1.25f, px - n * s * w, py + c * s * w, px - c * s * 0.8f, py - n * s * 0.8f, k);
                m.tri(px + c * s * 1.25f, py + n * s * 1.25f, px - c * s * 0.8f, py - n * s * 0.8f, px + n * s * w * t, py - c * s * w * t, d);
            } else {
                float a = 0.5f * M.sin(age[i] * 7 + i), bx = M.cos(a) * s, by = M.sin(a) * s;
                m.bend(px - bx, py - by, px + by * 0.4f, py - bx * 0.4f, px + bx, py + by, s * 0.16f, s * 0.42f, k);
            }
        }
        for (int i = 0; i < RINGS; i++) {
            if (ra[i] >= rl[i]) continue;
            float u = ra[i] / rl[i], e = 1 - (1 - u) * (1 - u) * (1 - u), px = v.sx(rx[i], 0), py = v.sy(ry[i], 0);
            m.arc(px, py, 6 + rr[i] * e, rw[i] * 0.55f * (1 - u) * (1 - u) + 0.6f, 0, M.TAU, false, M.alpha(rc[i], (1 - u) * 0.9f));
        }
        m.end();
    }
}
