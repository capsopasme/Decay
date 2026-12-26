package io.github.capsopasme.decay.game;

/** 脚下的路：一块接一块往右铺，走过的收掉。山地一直实到云海底下；屋脊、祥云、桩头、鼓面只有顶上一层，可以从底下穿上来 */
final class Road {
    static final int HILL = 0, ROOF = 1, CLOUD = 2, POLE = 3, DRUM = 4;
    private static final int MOST = 72, NODES = 20;

    static final class Slab {
        int kind, n;
        float x0, x1, seed;
        /** 紧接着上一块（没有断口），左右不画崖边 */
        boolean joined, joins;
        final float[] x = new float[NODES], y = new float[NODES], m = new float[NODES];
        /** 踩上去往下一沉，再弹回来 */
        float press, pressV;

        private int seg(float px) {
            int k = 0;
            while (k < n - 2 && px > x[k + 1]) k++;
            return k;
        }

        float at(float px) {
            if (n < 2 || px <= x[0]) return y[0];
            if (px >= x[n - 1]) return y[n - 1];
            int k = seg(px);
            float h = x[k + 1] - x[k], u = (px - x[k]) / h, u2 = u * u, u3 = u2 * u;
            return y[k] * (2 * u3 - 3 * u2 + 1) + y[k + 1] * (3 * u2 - 2 * u3) + h * (m[k] * (u3 - 2 * u2 + u) + m[k + 1] * (u3 - u2));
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

    private final Slab[] ring = new Slab[MOST];
    private int first;
    int size;

    Road() {
        for (int i = 0; i < MOST; i++) ring[i] = new Slab();
    }

    Slab get(int i) {
        return ring[(first + i) % MOST];
    }

    void clear() {
        size = 0;
    }

    private Slab last() {
        return get(size - 1);
    }

    /** 起一块新地，从 (x,y) 开始 */
    Slab open(int kind, float x, float y, float slope, float seed) {
        if (size == MOST) {
            first = (first + 1) % MOST;
            size--;
        }
        size++;
        Slab s = last();
        s.kind = kind;
        s.n = 0;
        s.seed = seed;
        s.press = s.pressV = 0;
        s.joined = s.joins = false;
        put(s, x, y, slope);
        s.x0 = x;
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
        Slab s = last();
        if (s.n == NODES) {
            float lx = s.x[s.n - 1], ly = s.y[s.n - 1], lm = s.m[s.n - 1];
            s.joins = true;
            s = open(s.kind, lx, ly, lm, s.seed);
            s.joined = true;
        }
        put(s, x, y, slope);
    }

    /** 按左缘重新排好（云搭在地的上头，是后来插进来的） */
    void sort() {
        for (int i = 1; i < size; i++) {
            for (int k = i; k > 0 && get(k - 1).x0 > get(k).x0; k--) {
                int p = (first + k) % MOST, q = (first + k - 1) % MOST;
                Slab t = ring[p];
                ring[p] = ring[q];
                ring[q] = t;
            }
        }
    }

    /** 在 x 处收尾的那块山地，和刚起的这块是连着的 */
    void join(float x) {
        for (int i = 0; i < size - 1; i++) if (get(i).kind == HILL && Math.abs(get(i).x1 - x) < 1) get(i).joins = true;
    }

    /** 左边已经过去的收掉 */
    void trim(float left) {
        while (size > 1 && get(0).x1 < left && get(0).x1 < get(1).x1 + 4000) {
            first = (first + 1) % MOST;
            size--;
        }
    }

    void shift(float dx) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            s.x0 += dx;
            s.x1 += dx;
            for (int k = 0; k < s.n; k++) s.x[k] += dx;
        }
    }

    void step(float dt) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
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
            if (s.x1 < x) continue;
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

    /** x 处最高的地面 */
    float top(float x) {
        return ground(x, 1e8f);
    }

    /** 从 x 往右第一块站得住人的地；离断口至少 room */
    Slab next(float x, float room) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.kind != POLE && s.kind != DRUM && s.x1 - room > x) return s;
        }
        return null;
    }
}
