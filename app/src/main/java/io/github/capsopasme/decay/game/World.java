package io.github.capsopasme.decay.game;

import java.util.ArrayList;

/**
 * 一整张固定的大地图。地形由一块块“山体”拼成，每块有一条起伏的顶面，实心的还有底面（洞顶）。
 *
 * 坐标有两套：地图里存的是真实坐标；主角永远以为自己朝着 +x，他朝左时整个世界对他来说是镜像的
 * （{@link #side} 为 -1，推演用的 x = side * 真实 x）。所有查询都收、都给推演坐标，转身时只要翻一下 side。
 */
final class World {
    /** 实心山体；悬台（可从下面穿上去）；水面；索桥；踩久了会塌的朽石；木楼板 */
    static final int ROCK = 0, LEDGE = 1, WATER = 2, BRIDGE = 3, ROT = 4, FLOOR = 5;
    static final float NONE = -100000, STEP = 24;

    static final class Mass {
        int kind, seed;
        /** 真实坐标里的左右缘 */
        float x0, x1;
        /** 顶面、底面每隔 {@link #STEP} 取一个高度；底面为 null 表示一直伸到地底 */
        float[] top, under;
        /** 内部化进雾里的程度：露天的崖 1，洞里的石头 0.15 */
        float mist = 1;
        /** 左右有别的山体紧挨着，那一侧不露石壁 */
        boolean joinL, joinR;
        /** 顶面最高处、底面最低处，剔除看不见的用 */
        float hi, low;

        // 索桥：每个节点往下弹多少、多快
        float[] bob, bobV;
        // 朽石：被踩了多久、塌了多久（负数表示好好的）
        float worn, gone = -1;

        /** 真实坐标 x 处的顶面 */
        float topAt(float x) {
            float h = at(top, x);
            return bob == null ? h : h + at(bob, x);
        }

        float underAt(float x) {
            return under == null ? NONE : at(under, x);
        }

        private float at(float[] a, float x) {
            float k = M.clamp((x - x0) / STEP, 0, a.length - 1.001f);
            int i = (int) k;
            return M.lerp(a[i], a[i + 1], k - i);
        }

        boolean solid() {
            return kind == ROCK;
        }

        boolean here() {
            return gone < 0;
        }
    }

    /** 上升的风：在里面御风会被托起来 */
    static final class Wind {
        float x0, x1, y0, y1;
    }

    /** 小怪的窝：走远了再回来，过一阵子会重新长出来 */
    static final class Nest {
        int kind;
        float x, y, rest;
        Foe tenant;
    }

    /** 一处地界：名字、范围、天色 */
    static final class Region {
        String name, line;
        String[] chars;
        float x0, x1, y0, y1;
        /** 天色：红绿蓝的倍数，和雾的浓淡 */
        float r = 1, g = 1, b = 1;
        /** 洞里有多暗；草苇长得多高 */
        float gloom, reed = 0.5f;
    }

    /** 摆设，画法见 {@link Relics} */
    static final class Relic {
        int kind, seed;
        float x, y, size, turn;
        Object cache;
    }

    final ArrayList<Mass> list = new ArrayList<>();
    /** 画的次序：立在别的山体上的先画，再由低到高，脚下才不露缝 */
    final ArrayList<Mass> order = new ArrayList<>();
    /** 分区预排序数组：按 x0 升序，查询时早停并跳过不可见区域 */
    Mass[] waters, outerAll, outerSolid, abyssAll, abyssSolid;
    final ArrayList<Wind> winds = new ArrayList<>();
    final ArrayList<Nest> nests = new ArrayList<>();
    final ArrayList<Region> regions = new ArrayList<>();
    final ArrayList<Relic> relics = new ArrayList<>();
    /** 地图的左右界、底，和出生点 */
    float left, right, bottom, startX, startY;

    /** 主角朝右为 1，朝左为 -1 */
    int side = 1;

    /** 「无昼」那片领域铺在地图右边很远的地方，平时走不到；它的中心、上下相通的高度 */
    static final float ABYSS = 46000, FOLD = 3500, DEEP = -1300;
    private float outL, outR, outB;
    boolean inside;

    /** 进出领域：换一套边界 */
    void enter(boolean in) {
        inside = in;
        left = in ? ABYSS - 1755 : outL;
        right = in ? ABYSS + 1755 : outR;
        bottom = in ? NONE : outB;
    }

    World() {
        Realm.build(this);
        outL = left;
        outR = right;
        outB = bottom;
        join();
        for (Mass m : list) {
            m.hi = -1e9f;
            m.low = 1e9f;
            for (float t : m.top) m.hi = Math.max(m.hi, t);
            if (m.under != null) for (float t : m.under) m.low = Math.min(m.low, t);
        }
        order.addAll(list);
        order.sort((a, b) -> Float.compare(rank(a), rank(b)));
        buildPartitions();
    }

    /** 自己搭的一小块场地（芥子园）：地形由外头 {@link #slab} 一块块加进来，会动的都是悬台 */
    World(float left, float right, float bottom) {
        this.left = outL = left;
        this.right = outR = right;
        this.bottom = outB = bottom;
        abyssAll = abyssSolid = waters = new Mass[0];
        restack();
    }

    /** 加一块：顶面平的，thick 大于 0 是实心的、有这么厚 */
    Mass slab(int kind, float x0, float x1, float y, float thick) {
        Mass m = new Mass();
        m.kind = kind;
        m.x0 = x0;
        m.x1 = x1;
        m.top = new float[Math.max(2, (int) Math.ceil((x1 - x0) / STEP) + 1)];
        java.util.Arrays.fill(m.top, y);
        if (thick > 0) {
            m.under = new float[m.top.length];
            java.util.Arrays.fill(m.under, y - thick);
        }
        list.add(m);
        return m;
    }

    /** 自己搭的场地里，实心的那几块搬动、拿走以后重新排一遍 */
    void restack() {
        ArrayList<Mass> os = new ArrayList<>();
        for (Mass m : list) if (m.solid() && m.here()) os.add(m);
        os.sort((a, b) -> Float.compare(a.x0, b.x0));
        outerSolid = os.toArray(new Mass[0]);
    }

    private void buildPartitions() {
        ArrayList<Mass> wa = new ArrayList<>(), oa = new ArrayList<>(), os = new ArrayList<>(), aa = new ArrayList<>(), as = new ArrayList<>();
        for (Mass m : list) {
            if (m.kind == WATER) wa.add(m);
            if (m.x0 >= ABYSS - 4000) {
                aa.add(m);
                if (m.solid()) as.add(m);
            } else {
                oa.add(m);
                if (m.solid()) os.add(m);
            }
        }
        java.util.Comparator<Mass> byX0 = (a, b) -> Float.compare(a.x0, b.x0);
        oa.sort(byX0);
        os.sort(byX0);
        aa.sort(byX0);
        as.sort(byX0);
        waters = wa.toArray(new Mass[0]);
        outerAll = oa.toArray(new Mass[0]);
        outerSolid = os.toArray(new Mass[0]);
        abyssAll = aa.toArray(new Mass[0]);
        abyssSolid = as.toArray(new Mass[0]);
    }

    private Mass[] all() {
        return inside ? abyssAll : outerAll;
    }

    private Mass[] solids() {
        return inside ? abyssSolid : outerSolid;
    }

    private float rank(Mass m) {
        for (Mass o : list) if (m.solid() && o != m && o.solid() && o.x0 <= m.x0 && o.x1 >= m.x1 && o.topAt(m.x0) < m.topAt(m.x0) && o.topAt(m.x0) > m.underAt(m.x0)) return -1e6f;
        return m.hi;
    }

    /** 挨在一起的山体互相搭上，接缝处不露缝 */
    private void join() {
        for (Mass a : list) {
            if (!a.solid()) continue;
            for (Mass b : list) {
                if (b == a || !b.solid()) continue;
                if (Math.abs(b.x0 - a.x1) < 2 && b.topAt(b.x0) > a.topAt(a.x1) - 4 && b.underAt(b.x0) < a.topAt(a.x1) - 60) a.joinR = true;
                if (Math.abs(b.x1 - a.x0) < 2 && b.topAt(b.x1) > a.topAt(a.x0) - 4 && b.underAt(b.x1) < a.topAt(a.x0) - 60) a.joinL = true;
            }
        }
    }

    // ---------------------------------------------------------------- 推演坐标下的山体

    /** 迎面那一侧的边缘 */
    float near(Mass m) {
        return side > 0 ? m.x0 : -m.x1;
    }

    /** 背后那一侧的边缘 */
    float far(Mass m) {
        return side > 0 ? m.x1 : -m.x0;
    }

    /** 迎面那道崖沿的高度 */
    float brow(Mass m) {
        return side > 0 ? m.topAt(m.x0) : m.topAt(m.x1);
    }

    /** 背后那道崖沿的高度 */
    float back(Mass m) {
        return side > 0 ? m.topAt(m.x1) : m.topAt(m.x0);
    }

    private float foot(Mass m, boolean near) {
        return m.underAt(near == side > 0 ? m.x0 : m.x1);
    }

    // ---------------------------------------------------------------- 查询

    /** 别走出地图 */
    float inside(float x) {
        return side > 0 ? M.clamp(x, left, right) : M.clamp(x, -right, -left);
    }

    /** x 处、不高于 yMax 的最高落脚面；没有则返回一个很低的数 */
    float groundBelow(float x, float yMax) {
        Mass m = under(x, yMax);
        return m == null ? NONE : m.topAt(x * side);
    }

    /** 同上，返回那块地本身 */
    Mass under(float x, float yMax) {
        x *= side;
        float best = NONE;
        Mass pick = null;
        Mass[] arr = outerAll == null ? null : (x >= ABYSS - 4000 ? abyssAll : outerAll);
        if (arr == null) {
            for (int i = 0; i < list.size(); i++) {
                Mass m = list.get(i);
                if (x < m.x0 || x > m.x1 || !m.here()) continue;
                float t = m.topAt(x);
                if (t <= yMax && t > best) {
                    best = t;
                    pick = m;
                }
            }
            return pick;
        }
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            if (m.x0 > x) break;
            if (x > m.x1 || !m.here()) continue;
            float t = m.topAt(x);
            if (t <= yMax && t > best) {
                best = t;
                pick = m;
            }
        }
        return pick;
    }

    /** 这一点埋在哪块山体里；不在石头里则 null */
    Mass solid(float x, float y) {
        x *= side;
        Mass[] arr = outerSolid == null ? null : (x >= ABYSS - 4000 ? abyssSolid : outerSolid);
        if (arr == null) {
            for (int i = 0; i < list.size(); i++) {
                Mass m = list.get(i);
                if (m.solid() && x >= m.x0 && x <= m.x1 && y < m.topAt(x) - 1 && y > m.underAt(x) + 1) return m;
            }
            return null;
        }
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            if (m.x0 > x) break;
            if (x <= m.x1 && y < m.topAt(x) - 1 && y > m.underAt(x) + 1) return m;
        }
        return null;
    }

    /** 若 (x,y) 埋在石头里，就升到那块石头的顶上；否则原样 */
    float clear(float x, float y) {
        for (int k = 0; k < 4; k++) {
            Mass m = solid(x, y);
            if (m == null) return y;
            y = m.topAt(x * side);
        }
        return y;
    }

    /** 头顶最近的石头底面；没有则返回一个很高的数 */
    float ceiling(float x, float y) {
        x *= side;
        float best = -NONE;
        Mass[] arr = outerSolid == null ? null : (x >= ABYSS - 4000 ? abyssSolid : outerSolid);
        if (arr == null) {
            for (int i = 0; i < list.size(); i++) {
                Mass m = list.get(i);
                if (!m.solid() || m.under == null || x < m.x0 || x > m.x1) continue;
                float u = m.underAt(x);
                if (u > y - 1 && u < best) best = u;
            }
            return best;
        }
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            if (m.x0 > x) break;
            if (m.under == null || x > m.x1) continue;
            float u = m.underAt(x);
            if (u > y - 1 && u < best) best = u;
        }
        return best;
    }

    /** 从 a 往前走到 b 时撞上的石壁（身子从 y 到 y+tall）；没有则 null */
    Mass wallAt(float a, float b, float y, float tall) {
        Mass pick = null;
        Mass[] arr = solids();
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            float n = near(m);
            if (n > a && n <= b && brow(m) > y + 8 && foot(m, true) < y + tall && (pick == null || brow(m) > brow(pick))) pick = m;
        }
        return pick;
    }

    /** 倒退时撞上的石壁 */
    Mass wallBehind(float a, float b, float y, float tall) {
        Mass[] arr = solids();
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            float f = far(m);
            if (f < a && f >= b && back(m) > y + 8 && foot(m, false) < y + tall) return m;
        }
        return null;
    }

    static final float REACH = 640;

    /** 掉在崖沿下面时，前方够得着的那道崖沿 */
    Mass lip(float x, float y) {
        Mass pick = null;
        Mass[] arr = solids();
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            float n = near(m), t = brow(m);
            if (n > x - 20 && n - x < 270 && y < t - 8 && y > t - REACH && foot(m, true) < y + 60 && open(m) && (pick == null || t < brow(pick))) pick = m;
        }
        return pick;
    }

    /** 这道崖沿上面站得住人（没有被更高的山体压着） */
    boolean open(Mass m) {
        float x = near(m) + 70, t = m.topAt(x * side);
        return solid(x, t + 40) == null && ceiling(x, t + 20) > t + 130;
    }

    /** 身后不远是不是刚掉下来的那道崖边 */
    boolean edgeBehind(float x, float y) {
        Mass[] arr = solids();
        for (int i = 0; i < arr.length; i++) {
            Mass m = arr[i];
            if (x >= far(m) && x - far(m) < 190 && y < back(m) + 10 && y > foot(m, false)) return true;
        }
        return false;
    }

    /** 脚下的坡度：往前走一步升高多少 */
    float slope(float x, float y) {
        Mass m = under(x, y + 6);
        if (m == null) return 0;
        float a = Math.max(near(m), x - 14), b = Math.min(far(m), x + 14);
        return b - a < 4 ? 0 : (m.topAt(b * side) - m.topAt(a * side)) / (b - a);
    }

    /** 脚下这条路在前方还能平平地跑多远（最多看 1600） */
    float room(float x, float y) {
        for (float d = 0; d < 1600; d += 32) {
            float g = groundBelow(x + d, y + 40);
            if (g < y - 46 || wallAt(x + d, x + d + 32, g, 100) != null && brow(wallAt(x + d, x + d + 32, g, 100)) > g + 60) return d;
            y = g;
        }
        return 1600;
    }

    boolean windy(float x, float y) {
        x *= side;
        for (Wind w : winds) if (x > w.x0 && x < w.x1 && y > w.y0 && y < w.y1) return true;
        return false;
    }

    Region regionAt(float x, float y) {
        x *= side;
        Region pick = null;
        for (Region r : regions) if (x >= r.x0 && x < r.x1 && y >= r.y0 && y < r.y1) pick = r;
        return pick;
    }

    // ---------------------------------------------------------------- 会动的地形

    /** @param feet 主角站着的那块地；没站着给 null */
    void step(float dt, Mass feet, float x, float weight) {
        if (dt < 1e-5f) return; // 时停
        for (int i = 0; i < list.size(); i++) {
            Mass m = list.get(i);
            if (m.kind == BRIDGE) sway(m, dt, m == feet ? x * side : Float.NaN, weight);
            else if (m.kind == ROT) rot(m, dt, m == feet);
        }
        for (Nest n : nests) n.rest -= dt;
    }

    /** 索桥是一根绷着的弦：踩上去往下沉，走过去之后还要荡几下 */
    private void sway(Mass m, float dt, float x, float weight) {
        int n = m.bob.length;
        float c = 900 * 900 / (STEP * STEP) * dt * dt;
        c = Math.min(c, 0.45f);
        for (int i = 1; i < n - 1; i++) {
            float push = 0;
            if (x == x) {
                float d = (m.x0 + i * STEP - x) / 60;
                push = -weight * (float) Math.exp(-d * d);
            }
            m.bobV[i] += (c * (m.bob[i - 1] + m.bob[i + 1] - 2 * m.bob[i]) / dt) + (push - 26 * m.bob[i]) * dt;
            m.bobV[i] *= 1 - 1.5f * dt;
        }
        for (int i = 1; i < n - 1; i++) m.bob[i] = M.clamp(m.bob[i] + m.bobV[i] * dt, -90, 40);
    }

    static final float ROT_TIME = 0.75f, ROT_BACK = 3.6f;

    private void rot(Mass m, float dt, boolean stood) {
        if (m.gone >= 0) {
            m.gone += dt;
            if (m.gone > ROT_BACK) {
                m.gone = -1;
                m.worn = 0;
            }
        } else if (stood || m.worn > 0.25f) { // 裂开了就停不住
            m.worn += dt;
            if (m.worn > ROT_TIME) m.gone = 0;
        } else {
            m.worn = Math.max(0, m.worn - dt);
        }
    }
}
