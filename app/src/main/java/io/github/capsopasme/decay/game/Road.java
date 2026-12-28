package io.github.capsopasme.decay.game;

/**
 * 脚下的路：一块接一块往右铺，走过的收掉。山地一直实到底；其余的只有顶上一层，可以从底下穿上来，
 * 所以同一处能叠好几层路。
 */
final class Road {
    /** 山地；浮岛；弹人的花；悬在空中的光带（踩上去就滑）；一踩就塌的；甲皇从地里刨出来的石柱 */
    static final int HILL = 0, ISLE = 1, SPRING = 2, RAIL = 3, CRUMB = 4, STELE = 5;
    private static final int MOST = 150, NODES = 20, GUSTS = 14;

    static final class Slab {
        int kind, n;
        float x0, x1, seed;
        /** 紧接着上一块（没有断口），左右不画崖边 */
        boolean joined, joins;
        final float[] x = new float[NODES], y = new float[NODES], m = new float[NODES];
        /** 踩上去往下一沉，再弹回来 */
        float press, pressV;
        /** 塌的那种：挨了踩多久、往下掉了多少 */
        float worn = -1, drop, dropV;

        private int seg(float px) {
            int k = 0;
            while (k < n - 2 && px > x[k + 1]) k++;
            return k;
        }

        float at(float px) {
            if (n < 2 || px <= x[0]) return y[0] - drop;
            if (px >= x[n - 1]) return y[n - 1] - drop;
            int k = seg(px);
            float h = x[k + 1] - x[k], u = (px - x[k]) / h, u2 = u * u, u3 = u2 * u;
            return y[k] * (2 * u3 - 3 * u2 + 1) + y[k + 1] * (3 * u2 - 2 * u3) + h * (m[k] * (u3 - 2 * u2 + u) + m[k + 1] * (u3 - u2)) - drop;
        }

        float slope(float px) {
            if (n < 2) return 0;
            px = M.clamp(px, x[0], x[n - 1]);
            int k = seg(px);
            float h = x[k + 1] - x[k], u = (px - x[k]) / h, u2 = u * u;
            return (y[k + 1] - y[k]) / h * (6 * u - 6 * u2) + m[k] * (3 * u2 - 4 * u + 1) + m[k + 1] * (3 * u2 - 2 * u);
        }

        boolean solid() {
            return kind == HILL;
        }
    }

    /** 风口：从 low 吹到 top 的一股上升的风，进去就被托起来 */
    static final class Gust {
        float x0, x1, low, top, seed;
        boolean live;
    }

    private final Slab[] ring = new Slab[MOST];
    private int first;
    int size;
    /** 正在往右铺的那块山地 */
    private Slab trail;
    final Gust[] gusts = new Gust[GUSTS];
    private int nextGust;

    Road() {
        for (int i = 0; i < MOST; i++) ring[i] = new Slab();
        for (int i = 0; i < GUSTS; i++) gusts[i] = new Gust();
    }

    Slab get(int i) {
        return ring[(first + i) % MOST];
    }

    void clear() {
        size = 0;
        trail = null;
        for (Gust g : gusts) g.live = false;
    }

    void gust(float x0, float x1, float low, float top) {
        Gust g = gusts[nextGust];
        nextGust = (nextGust + 1) % GUSTS;
        g.x0 = x0;
        g.x1 = x1;
        g.low = low;
        g.top = top;
        g.seed = M.hash(nextGust * 7 + 3);
        g.live = true;
    }

    /** 此处的风口；没有则 null */
    Gust windy(float x, float y) {
        for (Gust g : gusts) if (g.live && x > g.x0 && x < g.x1 && y > g.low - 40 && y < g.top) return g;
        return null;
    }

    private Slab fresh(int kind, float x, float y, float slope, float seed) {
        if (size == MOST) {
            first = (first + 1) % MOST;
            size--;
        }
        size++;
        Slab s = get(size - 1);
        s.kind = kind;
        s.n = 0;
        s.seed = seed;
        s.press = s.pressV = s.drop = s.dropV = 0;
        s.worn = -1;
        s.joined = s.joins = false;
        put(s, x, y, slope);
        s.x0 = x;
        return s;
    }

    /** 起一块新的山地，从 (x,y) 开始；接着用 {@link #node} 往右铺 */
    Slab open(float x, float y, float slope, float seed) {
        trail = fresh(HILL, x, y, slope, seed);
        return settle();
    }

    /** 半空里搭一块平的 */
    Slab ledge(int kind, float x0, float x1, float y, float seed) {
        Slab s = fresh(kind, x0, y, 0, seed);
        put(s, x1, y, 0);
        return settle();
    }

    /** 一条光带，依次过这些点（x、y、坡度） */
    Slab rail(float seed, float... p) {
        Slab s = fresh(RAIL, p[0], p[1], p[2], seed);
        for (int i = 3; i < p.length; i += 3) put(s, p[i], p[i + 1], p[i + 2]);
        return settle();
    }

    /** 刚添的这块按左缘插到该在的位置上 */
    private Slab settle() {
        Slab s = get(size - 1);
        for (int k = size - 1; k > 0 && get(k - 1).x0 > get(k).x0; k--) {
            int p = (first + k) % MOST, q = (first + k - 1) % MOST;
            Slab t = ring[p];
            ring[p] = ring[q];
            ring[q] = t;
        }
        return s;
    }

    private static void put(Slab s, float x, float y, float slope) {
        s.x[s.n] = x;
        s.y[s.n] = y;
        s.m[s.n] = slope;
        s.n++;
        s.x1 = x;
    }

    /** 接着往右铺到 (x,y)，到那里时坡度是 slope */
    void node(float x, float y, float slope) {
        Slab s = trail;
        if (s.n == NODES) {
            float lx = s.x[s.n - 1], ly = s.y[s.n - 1], lm = s.m[s.n - 1];
            s.joins = true;
            s = open(lx, ly, lm, s.seed);
            s.joined = true;
        }
        put(s, x, y, slope);
    }

    /** 左边已经过去的收掉 */
    void trim(float left) {
        while (size > 1 && get(0).x1 < left) {
            first = (first + 1) % MOST;
            size--;
        }
        for (Gust g : gusts) if (g.x1 < left) g.live = false;
    }

    void shift(float dx) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            s.x0 += dx;
            s.x1 += dx;
            for (int k = 0; k < s.n; k++) s.x[k] += dx;
        }
        for (Gust g : gusts) {
            g.x0 += dx;
            g.x1 += dx;
        }
    }

    static final float HOLD = 0.34f;

    void step(float dt) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.kind == STELE && s.drop > 0) s.drop = Math.max(0, s.drop - 420 * dt); // 从地里顶出来
            if (s.worn >= 0) {
                s.worn += dt;
                if (s.worn > HOLD) {
                    s.dropV += 1900 * dt;
                    s.drop += s.dropV * dt;
                }
            }
            if (s.press == 0 && s.pressV == 0) continue;
            s.pressV += (-420 * s.press - 13 * s.pressV) * dt;
            s.press += s.pressV * dt;
            if (Math.abs(s.press) < 0.05f && Math.abs(s.pressV) < 1) s.press = s.pressV = 0;
        }
    }

    /** x 处、不高于 y 的最高一块地；没有则 null */
    Slab under(float x, float y) {
        Slab best = null;
        float top = -1e9f;
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.x0 > x) break;
            if (s.x1 < x || s.drop > 60) continue;
            float g = s.at(x);
            if (g <= y && g > top) {
                top = g;
                best = s;
            }
        }
        return best;
    }

    static final float NONE = -1e9f;

    float ground(float x, float y) {
        Slab s = under(x, y);
        return s == null ? NONE : s.at(x);
    }

    /** x 处的山地有多高；是断口就给 NONE */
    float hill(float x) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.x0 > x) break;
            if (s.kind == HILL && s.x1 >= x) return s.at(x);
        }
        return NONE;
    }

    /** 从 x 往右第一块站得住人的山地；离断口至少 room */
    Slab next(float x, float room) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.kind == HILL && s.x1 - room > x) return s;
        }
        return null;
    }
}
