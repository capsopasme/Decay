package io.github.capsopasme.decay.game;

import java.util.ArrayList;

/** 不断向右生成的关卡：墨色断崖与悬浮石台。高度 y 向上。 */
final class World {
    static final class Platform {
        float x0, x1, top;
        boolean ledge; // 悬浮石台：只能从上面落上去
        int seed;
    }

    final ArrayList<Platform> list = new ArrayList<>();
    private final Rng rng;
    private float end, lastTop;
    private int made;

    World(long seed) {
        rng = new Rng(seed);
        add(-1400, 1500, 0, false);
        end = 1500;
    }

    private void add(float x0, float x1, float top, boolean ledge) {
        Platform p = new Platform();
        p.x0 = x0;
        p.x1 = x1;
        p.top = top;
        p.ledge = ledge;
        p.seed = rng.below(100000);
        list.add(p);
    }

    void update(float camX, float viewW) {
        while (end < camX + viewW + 1300) {
            made++;
            float gap = rng.range(150, 310);
            float delta = rng.range(-85, 70);
            float top = M.clamp(lastTop + delta, -110, 130);
            float len = rng.range(820, 1600);
            float x0 = end + gap;
            add(x0, x0 + len, top, false);
            if (made % 3 == 2) {
                float lx = x0 + rng.range(220, len * 0.5f);
                add(lx, lx + rng.range(260, 400), top + rng.range(150, 175), true);
            }
            end = x0 + len;
            lastTop = top;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).x1 < camX - 500) list.remove(i);
        }
    }

    /** x 处、不高于 yMax 的最高落脚面；没有则返回一个很低的数 */
    float groundBelow(float x, float yMax) {
        float best = -100000;
        for (int i = 0; i < list.size(); i++) {
            Platform p = list.get(i);
            if (x >= p.x0 && x <= p.x1 && p.top <= yMax && p.top > best) best = p.top;
        }
        return best;
    }

    /** x 处山体的顶面（悬台不算）；低于它就是在石头里。没有山体则返回一个很低的数 */
    float rock(float x) {
        float best = -100000;
        for (int i = 0; i < list.size(); i++) {
            Platform p = list.get(i);
            if (!p.ledge && x >= p.x0 && x <= p.x1 && p.top > best) best = p.top;
        }
        return best;
    }

    /** 从 a 走到 b 时撞上的崖壁；没有则 null */
    Platform wallAt(float a, float b) {
        for (int i = 0; i < list.size(); i++) {
            Platform p = list.get(i);
            if (!p.ledge && p.x0 > a && p.x0 <= b) return p;
        }
        return null;
    }

    /** 掉在崖沿下面时，前方够得着的那道崖沿 */
    Platform lip(float x, float y) {
        for (int i = 0; i < list.size(); i++) {
            Platform p = list.get(i);
            if (!p.ledge && p.x0 > x - 20 && p.x0 - x < 270 && y < p.top - 8 && y > p.top - 640) return p;
        }
        return null;
    }

    /** 身后不远是不是刚掉下来的那道崖边 */
    boolean edgeBehind(float x, float y) {
        for (int i = 0; i < list.size(); i++) {
            Platform p = list.get(i);
            if (!p.ledge && x >= p.x1 && x - p.x1 < 190 && y < p.top + 10) return true;
        }
        return false;
    }

    /** x 之后第一座断崖 */
    Platform next(float x) {
        Platform best = null;
        for (Platform p : list) {
            if (!p.ledge && p.x0 > x && (best == null || p.x0 < best.x0)) best = p;
        }
        return best;
    }

    /** 脚下这块地在前方还剩多长 */
    float room(float x, float y) {
        for (Platform p : list) {
            if (x >= p.x0 && x <= p.x1 && Math.abs(p.top - y) < 4) return p.x1 - x;
        }
        return 0;
    }

    void shift(float dx) {
        for (Platform p : list) {
            p.x0 += dx;
            p.x1 += dx;
        }
        end += dx;
    }
}
