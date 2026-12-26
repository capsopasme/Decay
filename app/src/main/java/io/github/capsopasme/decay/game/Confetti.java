package io.github.capsopasme.decay.game;

/** 斩碎的东西：红纸屑、羽毛、花瓣、木片、火星，还有飘起来的“+3月” */
final class Confetti {
    static final int PAPER = 0, PETAL = 1, SPARK = 2, FEATHER = 3, CHIP = 4, RING = 5, INK = 6;
    private static final int MOST = 520, WORDS = 14;

    private final float[] x = new float[MOST], y = new float[MOST], vx = new float[MOST], vy = new float[MOST], rot = new float[MOST], spin = new float[MOST],
            size = new float[MOST], age = new float[MOST], life = new float[MOST];
    private final int[] col = new int[MOST], shape = new int[MOST];
    private int next;
    private final Rng rng = new Rng(77);

    private final float[] wv = new float[WORDS], wx = new float[WORDS], wy = new float[WORDS], wage = new float[WORDS], wsize = new float[WORDS];
    private final String[] word = new String[WORDS];
    private final int[] wcol = new int[WORDS];
    private int nextWord;

    Confetti() {
        clear();
    }

    void clear() {
        java.util.Arrays.fill(age, 9);
        java.util.Arrays.fill(life, 1);
        java.util.Arrays.fill(wage, 9);
    }

    int emit(int kind, float px, float py, float ux, float uy, float s, float t, int color) {
        int k = next;
        next = (next + 1) % MOST;
        x[k] = px;
        y[k] = py;
        vx[k] = ux;
        vy[k] = uy;
        rot[k] = rng.range(0, M.TAU);
        spin[k] = rng.range(-13, 13);
        size[k] = s;
        age[k] = 0;
        life[k] = t;
        col[k] = color;
        shape[k] = kind;
        return k;
    }

    /** 从 (px,py) 炸开 n 片；along 是顺着刀势带过去的速度 */
    void burst(int kind, float px, float py, int n, float speed, float along, float s, int c0, int c1) {
        for (int i = 0; i < n; i++) {
            float a = rng.range(0, M.TAU), v = speed * (0.25f + 0.85f * rng.next());
            emit(kind, px + rng.range(-16, 16), py + rng.range(-16, 16), M.cos(a) * v + along, M.sin(a) * v + speed * 0.25f, s * rng.range(0.6f, 1.35f), rng.range(0.55f, 1.25f), rng.next() < 0.5f ? c0 : c1);
        }
    }

    void ring(float px, float py, float r, float t, int color) {
        emit(RING, px, py, 0, 0, r, t, color);
    }

    /** 跟着人一起往右走的一圈 */
    void ring(float px, float py, float r, float t, int color, float along) {
        emit(RING, px, py, along, 0, r, t, color);
    }

    void say(String s, float px, float py, float big, int color) {
        say(s, px, py, big, color, 0);
    }

    void say(String s, float px, float py, float big, int color, float along) {
        wv[nextWord] = along;
        wx[nextWord] = px;
        wy[nextWord] = py;
        wage[nextWord] = 0;
        wsize[nextWord] = big;
        word[nextWord] = s;
        wcol[nextWord] = color;
        nextWord = (nextWord + 1) % WORDS;
    }

    void step(float dt) {
        for (int k = 0; k < MOST; k++) {
            if (age[k] >= life[k]) continue;
            age[k] += dt;
            int s = shape[k];
            if (s == RING) {
                x[k] += vx[k] * dt;
                continue;
            }
            float drag = s == PAPER || s == PETAL || s == FEATHER ? 2.6f : s == SPARK ? 2.2f : 0.5f;
            vx[k] -= vx[k] * drag * dt;
            vy[k] -= vy[k] * drag * dt;
            vy[k] -= (s == FEATHER || s == PETAL ? 260 : s == PAPER ? 420 : s == SPARK ? 520 : s == INK ? 700 : 1500) * dt;
            x[k] += vx[k] * dt + (s <= PETAL || s == FEATHER ? 40 * M.sin(age[k] * 7 + k) * dt : 0);
            y[k] += vy[k] * dt;
            rot[k] += spin[k] * dt;
        }
        for (int i = 0; i < WORDS; i++) {
            wage[i] += dt;
            wx[i] += wv[i] * dt;
        }
    }

    void shift(float dx) {
        for (int k = 0; k < MOST; k++) x[k] += dx;
        for (int k = 0; k < WORDS; k++) wx[k] += dx;
    }

    void draw(Mesh m, View v) {
        for (int k = 0; k < MOST; k++) {
            float u = age[k] / life[k];
            if (u >= 1) continue;
            float px = v.sx(x[k], 0), py = v.sy(y[k], 0), s = size[k], fade = M.smooth(1, 0.6f, u);
            int c = M.alpha(col[k], fade);
            switch (shape[k]) {
                case RING: {
                    float e = 1 - (1 - u) * (1 - u) * (1 - u);
                    m.arc(px, py, s * (0.2f + 0.8f * e), s * 0.16f * (1 - u) + 1, 0, M.TAU, false, M.alpha(col[k], 1 - u));
                    break;
                }
                case SPARK:
                    m.line(px, py, px - vx[k] * 0.035f, py + vy[k] * 0.035f, s * (1 - u), 0.4f, c, c & 0xFFFFFF);
                    break;
                case INK:
                    m.line(px, py, px - vx[k] * 0.028f, py + vy[k] * 0.028f, s * 1.5f * (1 - 0.6f * u), 0.6f, c, c);
                    break;
                default: {
                    float flap = shape[k] == CHIP ? 1 : 0.25f + 0.75f * Math.abs(M.sin(age[k] * 9 + k));
                    m.push();
                    m.at(px, py, rot[k], 1, flap);
                    if (shape[k] == PAPER) m.rect(-s, -s * 0.62f, s, s * 0.62f, c);
                    else if (shape[k] == CHIP) m.quad(-s, -s * 0.5f, s * 0.8f, -s * 0.7f, s, s * 0.6f, -s * 0.7f, s * 0.5f, c);
                    else if (shape[k] == FEATHER) {
                        m.oval(0, 0, s * 1.7f, s * 0.6f, c, c);
                        m.line(-s * 2, 0, s * 1.6f, 0, 1.4f, M.alpha(0xFFFFFFFF, fade * 0.8f));
                    } else m.oval(0, 0, s * 1.15f, s * 0.8f, c, M.mix(c, M.alpha(0xFFFFFFFF, fade), 0.35f));
                    m.pop();
                }
            }
        }
    }

    void words(Gfx g, View v) {
        for (int i = 0; i < WORDS; i++) {
            float u = wage[i] / 0.95f;
            if (u >= 1) continue;
            float pop = 1 + 0.5f * M.smooth(0.12f, 0, u), up = 70 * (1 - (1 - u) * (1 - u));
            int c = M.alpha(wcol[i], M.smooth(1, 0.65f, u));
            g.text(word[i], v.sx(wx[i], 0), v.sy(wy[i], 0) - up, Math.round(wsize[i] * (pop > 1.2f ? 1.25f : 1)), c, Gfx.CENTER);
        }
    }
}
