package io.github.capsopasme.decay.game;

/**
 * 脚下的路：一块接一块往右铺，走过的收掉。山地一直实到底；其余的只有顶上一层，可以从底下穿上来，
 * 所以同一处能叠好几层路。
 */
final class Road {
    /** 山地；浮岛；弹人的花；悬在空中的光带（踩上去就滑）；一踩就塌的；甲皇从地里刨出来的石柱；踩上去会往下坠一坠的索桥 */
    static final int HILL = 0, ISLE = 1, SPRING = 2, RAIL = 3, CRUMB = 4, STELE = 5, BRIDGE = 6;
    /** 会动的台子怎么个动法：不动；上下；来回；绕着转；吊着荡 */
    static final int STILL = 0, LIFT = 1, FERRY = 2, WHEEL = 3, SWAY = 4;
    private static final int MOST = 150, NODES = 20, GUSTS = 14, RINGS = 16, ROOFS = 6, PATCHES = 16;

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
        /** 惊桥上注定要塌的那几块：主角还差几秒跑到就往下掉；大于零的从来站不住人，只是看着还在 */
        float fuse;
        /** 会动的台子：动法、轴心、半宽、幅度、角速度、相位、吊绳多长、走了多久、这一步挪了多少 */
        int move;
        float bx, by, half, amp, rate, phase, arm, clock, dx, dy;
        /** 索桥：脚踩在哪儿、压下去几成 */
        float loadX, load;
        boolean loaded;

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
            return y[k] * (2 * u3 - 3 * u2 + 1) + y[k + 1] * (3 * u2 - 2 * u3) + h * (m[k] * (u3 - 2 * u2 + u) + m[k + 1] * (u3 - u2)) - drop - sag(px);
        }

        /** 索桥被踩得陷下去多少：脚底下最深，两头钉死不动 */
        float sag(float px) {
            if (load <= 0) return 0;
            float d = (px - loadX) / 230;
            if (d <= -1 || d >= 1) return 0;
            float w = 1 - d * d;
            return 38 * load * w * w * M.smooth(x0, x0 + 150, px) * M.smooth(x1, x1 - 150, px);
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

    /** 荡环：挂点 (x,y)，绳长 len；荡过一回就不再勾人 */
    static final class Loop {
        float x, y, len, seed, swing;
        boolean live, used;
    }

    final Loop[] loops = new Loop[RINGS];
    private int nextLoop;

    /** 甬道顶上压着的那块大石头：底面在 under，顶面在 top */
    static final class Roof {
        float x0, x1, under, top, seed;
        boolean live;
    }

    final Roof[] roofs = new Roof[ROOFS];
    private int nextRoof;

    /** 一段地貌（见 {@link Strata}）：从 x0 到 x1 换一种模样。只管看，不管踩 */
    static final class Patch {
        float x0, x1, seed;
        int style;
        boolean live;
    }

    final Patch[] patches = new Patch[PATCHES];
    private int nextPatch;

    void patch(float x0, float x1, int style, float seed) {
        for (Patch q : patches) if (q.live && q.x1 > x0) q.x1 = Math.max(q.x0, x0); // 同一处只穿一身
        Patch q = patches[nextPatch];
        nextPatch = (nextPatch + 1) % PATCHES;
        q.x0 = x0;
        q.x1 = x1;
        q.style = style;
        q.seed = seed;
        q.live = true;
    }

    Road() {
        for (int i = 0; i < MOST; i++) ring[i] = new Slab();
        for (int i = 0; i < GUSTS; i++) gusts[i] = new Gust();
        for (int i = 0; i < RINGS; i++) loops[i] = new Loop();
        for (int i = 0; i < ROOFS; i++) roofs[i] = new Roof();
        for (int i = 0; i < PATCHES; i++) patches[i] = new Patch();
        for (int i = 0; i < streams.length; i++) streams[i] = new Stream();
    }

    Loop loop(float px, float py, float len) {
        Loop q = loops[nextLoop];
        nextLoop = (nextLoop + 1) % RINGS;
        q.x = px;
        q.y = py;
        q.len = len;
        q.seed = M.hash(nextLoop * 11 + 5);
        q.swing = 0;
        q.used = false;
        q.live = true;
        return q;
    }

    Roof roof(float x0, float x1, float under, float top) {
        Roof q = roofs[nextRoof];
        nextRoof = (nextRoof + 1) % ROOFS;
        q.x0 = x0;
        q.x1 = x1;
        q.under = under;
        q.top = top;
        q.seed = M.hash(nextRoof * 13 + 1);
        q.live = true;
        return q;
    }

    /** x 处、脚在 y 的人头顶上有没有压着的石头；有就给它的底面高度，没有给一个够不着的数 */
    float ceiling(float x, float y) {
        Roof q = roofAt(x, y);
        return q != null && y < q.under ? q.under : 1e9f;
    }

    /** x 处、脚在 y 的人是不是跟那块石头一样高：在它顶上的不算 */
    Roof roofAt(float x, float y) {
        for (Roof q : roofs) if (q.live && x > q.x0 && x < q.x1 && y < q.top - 4) return q;
        return null;
    }

    Slab get(int i) {
        return ring[(first + i) % MOST];
    }

    void clear() {
        size = 0;
        trail = null;
        for (Gust g : gusts) g.live = false;
        for (Loop q : loops) q.live = false;
        for (Roof q : roofs) q.live = false;
        for (Patch q : patches) q.live = false;
        for (Stream q : streams) q.live = false;
    }

    /** x 处路面上的草皮该清掉几成：铺了瓦、架了板的地方不长草，两头渐变 */
    /** x 这一处穿的是哪一身地貌 */
    int styleAt(float x) {
        for (Patch q : patches) if (q.live && x >= q.x0 && x <= q.x1) return q.style;
        return 0;
    }

    float bare(float x) {
        float k = 0;
        for (Patch q : patches) {
            if (!q.live || x < q.x0 || x > q.x1) continue;
            float most = q.style == Strata.TILES || q.style == Strata.PLANKS ? 1 : q.style == Strata.RUINS ? 0.7f : q.style == Strata.CAVE ? 0.82f : 0;
            k = Math.max(k, most * M.clamp(Math.min(x - q.x0, q.x1 - x) / 70, 0, 1));
        }
        return k;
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
        s.press = s.pressV = s.drop = s.dropV = s.fuse = 0;
        s.worn = -1;
        s.joined = s.joins = false;
        s.move = STILL;
        s.clock = s.dx = s.dy = s.load = 0;
        s.loaded = false;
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

    /** 一块会动的台子。(cx,cy) 是它动起来绕着的那个位置；arm 只有吊着荡的用得上 */
    Slab mover(int move, float cx, float cy, float half, float amp, float rate, float phase, float arm, float seed) {
        Slab s = fresh(ISLE, cx - half, cy, 0, seed);
        put(s, cx + half, cy, 0);
        s.move = move;
        s.bx = cx;
        s.by = cy;
        s.half = half;
        s.amp = amp;
        s.rate = rate;
        s.phase = phase;
        s.arm = arm;
        place(s);
        s.dx = s.dy = 0;
        return settle();
    }

    /** 按它走了多久摆到该在的地方 */
    private static void place(Slab s) {
        float a = s.phase + s.rate * s.clock, cx = s.bx, cy = s.by;
        switch (s.move) {
            case LIFT:
                cy += s.amp * M.sin(a);
                break;
            case FERRY:
                cx += s.amp * M.sin(a);
                break;
            case WHEEL:
                cx += s.amp * M.cos(a);
                cy += s.amp * M.sin(a);
                break;
            case SWAY: {
                float th = s.amp * M.sin(a);
                cx += s.arm * M.sin(th);
                cy += s.arm * (1 - M.cos(th));
                break;
            }
            default:
                break;
        }
        s.dx = cx - (s.x[0] + s.x[1]) / 2;
        s.dy = cy - s.y[0];
        s.x[0] = s.x0 = cx - s.half;
        s.x[1] = s.x1 = cx + s.half;
        s.y[0] = s.y[1] = cy;
    }

    /** 索桥的一段：两头一样高，中间自己垂下去 deep */
    Slab bridge(float x0, float x1, float y, float deep, float seed) {
        float w = x1 - x0;
        Slab s = fresh(BRIDGE, x0, y, -4 * deep / w, seed);
        put(s, x0 + w * 0.25f, y - deep * 0.75f, -2 * deep / w);
        put(s, x0 + w * 0.5f, y - deep, 0);
        put(s, x0 + w * 0.75f, y - deep * 0.75f, 2 * deep / w);
        put(s, x1, y, 4 * deep / w);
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
        for (Loop q : loops) if (q.x < left) q.live = false;
        for (Roof q : roofs) if (q.x1 < left) q.live = false;
        for (Stream q : streams) if (q.x1 < left) q.live = false;
        for (Patch q : patches) if (q.x1 < left - 600) q.live = false; // 背后的大件比这一段本身宽，晚点收
    }

    void shift(float dx) {
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            s.x0 += dx;
            s.x1 += dx;
            for (int k = 0; k < s.n; k++) s.x[k] += dx;
            s.bx += dx;
            s.loadX += dx;
        }
        for (Gust g : gusts) {
            g.x0 += dx;
            g.x1 += dx;
        }
        for (Loop q : loops) q.x += dx;
        for (Stream q : streams) {
            q.x0 += dx;
            q.x1 += dx;
        }
        for (Roof q : roofs) {
            q.x0 += dx;
            q.x1 += dx;
        }
        for (Patch q : patches) {
            q.x0 += dx;
            q.x1 += dx;
        }
    }

    static final float HOLD = 0.34f;

    /** 疾风带：脚踩在里头就被风推着越跑越快 */
    static final class Stream {
        float x0, x1;
        boolean live;
    }

    final Stream[] streams = new Stream[6];
    private int nextStream;

    void stream(float x0, float x1) {
        Stream q = streams[nextStream];
        nextStream = (nextStream + 1) % streams.length;
        q.x0 = x0;
        q.x1 = x1;
        q.live = true;
    }

    boolean rushing(float x) {
        for (Stream q : streams) if (q.live && x > q.x0 && x < q.x1) return true;
        return false;
    }

    /** 主角跑到 hx：惊桥上该塌的塌。@return 这一步又塌了几块 */
    int quake(float hx, float pace) {
        int n = 0;
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.fuse <= 0 || s.worn >= 0 || s.x0 - hx > s.fuse * pace) continue;
            s.worn = HOLD - 0.16f; // 抖一下就往下掉
            n++;
        }
        return n;
    }

    void step(float dt) {
        boolean moved = false;
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.move != STILL) {
                s.clock += dt;
                place(s);
                moved = true;
            }
            if (s.kind == BRIDGE) {
                s.load = M.approach(s.load, s.loaded ? 1 : 0, s.loaded ? 9 : 5, dt);
                if (s.load < 0.01f && !s.loaded) s.load = 0;
                s.loaded = false;
            }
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
        if (moved) for (int i = 1; i < size; i++) { // 动过了，按左缘重新排好
            for (int k = i; k > 0 && get(k - 1).x0 > get(k).x0; k--) {
                int p = (first + k) % MOST, q = (first + k - 1) % MOST;
                Slab t = ring[p];
                ring[p] = ring[q];
                ring[q] = t;
            }
        }
    }

    /** x 处、不高于 y 的最高一块地；没有则 null */
    Slab under(float x, float y) {
        Slab best = null;
        float top = -1e9f;
        for (int i = 0; i < size; i++) {
            Slab s = get(i);
            if (s.x0 > x) break;
            if (s.x1 < x || s.drop > 60 || s.fuse > 0) continue;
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
