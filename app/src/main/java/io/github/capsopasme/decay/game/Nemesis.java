package io.github.capsopasme.decay.game;

/**
 * BOSS 的骨架：血、分段、架势，以及和主角交手的全部判定。「晦」和「朔」都长在它上面，新的 BOSS 也一样。
 *
 * 一个新 BOSS 要写的：名号与招式表（{@link #title}、{@link #moves}…）、受击的框（{@link #bodies}）、
 * 每步的行为（自己的 step），出招时用 {@link #strike} / {@link #sweep} 判定、把 {@link Strike} 递过去。
 * 血条、架势条、报招、破绽提示、借势、虚蹈、镜像换算都不用再管。
 */
abstract class Nemesis {
    float hp, shown;
    int stage;
    /** 当前状态、当前招式演了多久；它自己的钟 */
    float age, t, clock;
    /** 报招的题字 */
    int move;
    float moveAge = 9;
    boolean met;

    /**
     * 架势：挨打、被借势、被虚蹈都会积起来，满了就失势，露出一段长长的破绽。
     * 停手一会儿自己会退下去；近身打、趁它起手的时候打，积得快。
     */
    float poise;
    private float poiseRest;
    /** 失势那一下的白闪 */
    float broken;

    abstract String title();

    abstract String line();

    abstract String[] moves();

    abstract String[] hints();

    /** 每一段的血量上限，从满血往下，末尾是 0 */
    abstract float[] gates();

    /** 站在场上，看得见 */
    abstract boolean present();

    /** 正在交手（含登场和换段） */
    abstract boolean fighting();

    /** 打得动它的时候 */
    abstract boolean open();

    /** 正露着破绽 */
    abstract boolean bare();

    /** 正在起手：这时打中它，架势掉得更快 */
    boolean winding() {
        return false;
    }

    /** 此刻正面打它几乎不疼：打上去只溅几点火星 */
    boolean tough() {
        return false;
    }

    /** 它的眼睛在哪儿：镜头、转身都朝着它 */
    abstract float faceX();

    /** 把打得着的地方摆进两格受击框里；坐标要乘 side 换成主角眼里的 */
    abstract void bodies(Foe chest, Foe head, int side);

    /** @return 实际掉了多少血；0 表示打不动 */
    abstract float hurt(float amount, boolean head, float away);

    /** 被借势弹开 */
    abstract void parried();

    /** 架势满了 */
    abstract void collapse();

    /** 主角重聚：从当前这一段重来 */
    abstract void retry();

    // ---------------------------------------------------------------- 架势

    /** 积一点架势；积满就失势 */
    void unsettle(float amount) {
        if (!open()) return;
        poise = Math.min(1, poise + amount * (winding() ? 1.6f : 1));
        poiseRest = 1.4f;
        if (poise >= 1 && !bare()) {
            poise = 0;
            broken = 1;
            collapse();
        }
    }

    /** 每步都要调一下 */
    void settle(float dt) {
        poiseRest -= dt;
        broken = M.approach(broken, 0, 3, dt);
        if (poiseRest <= 0) poise = Math.max(0, poise - 0.10f * dt);
    }

    // ---------------------------------------------------------------- 判定（全部用真实坐标）

    /** 一只方框碰到人没有 */
    static boolean strike(Hero h, Combat c, World world, float x0, float x1, float y0, float y1, Strike s) {
        float hx = h.x * world.side, hy = h.y;
        if (hx + 20 < x0 || hx - 20 > x1 || hy + h.tall() < y0 || hy + 8 > y1) return false;
        return c.wound(M.clamp(hx, x0, x1) * world.side, M.clamp(hy + h.tall() * 0.6f, y0, y1), s);
    }

    /** 从 (ax,ay) 到 (bx,by) 一线扫过去，碰到人没有；wide 是刃的半宽 */
    static boolean sweep(Hero h, Combat c, World world, float ax, float ay, float bx, float by, float wide, Strike s) {
        float px = h.x * world.side, cy = h.y + h.mid(), dx = bx - ax, dy = by - ay, d2 = dx * dx + dy * dy + 1e-3f;
        float u = M.clamp(((px - ax) * dx + (cy - ay) * dy) / d2, 0, 1), qx = ax + dx * u - px, qy = ay + dy * u - cy;
        if (M.hypot(qx / wide, qy / (h.tall() * 0.26f + wide * 0.62f)) > 1) return false;
        return c.wound(world.side * (px + M.clamp(qx - dx * 0.02f, -60, 60)), cy + M.clamp(qy, -50, 50), s);
    }

    /** 以 (x,y) 为心、半径 r 的一圈正扫过人 */
    static boolean ring(Hero h, Combat c, World world, float x, float y, float r, float thick, Strike s) {
        float px = h.x * world.side, cy = h.y + h.mid(), dx = x - px;
        if (r <= 0 || Math.abs(M.hypot(dx, y - cy) - r) > thick) return false;
        return c.wound(h.x + 40 * M.sign(dx * world.side), cy, s);
    }
}
