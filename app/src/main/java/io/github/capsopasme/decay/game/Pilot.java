package io.github.capsopasme.decay.game;

/**
 * 自己会跑的那个：标题画面、影巨人、自检都用它。做法很老实——派个探路的按真规矩先跑一秒多，
 * “什么都不做”要出事，才把“过多久、做哪一样”挨个试一遍，哪种活得久就照哪种来。
 */
final class Pilot {
    private static final int IDLE = 0, HOP = 1, LEAP = 2, SOAR = 3, SLIDE = 4, LONG = 5, FLIP = 6, GLIDE = 7, DIVE = 8;
    private static final float DT = 1 / 60f, SPAN = 2.0f;
    private static final float[] WAIT = {0, 0.09f, 0.20f, 0.32f, 0.46f, 0.62f, 0.80f, 1.0f};

    private final Skim game;
    private final Runner ghost;
    private int beat;
    /** 自检用：装作要过这么久才反应得过来——还没露底的惊晶、浮隙一概当没看见。0 是什么都提前知道 */
    float squint;
    private float strikeRest, crouch;
    private final float[] b = new float[4];

    Pilot(Skim game) {
        this.game = game;
        ghost = new Runner(game.road, Runner.QUIET, true);
    }

    void think(float dt) {
        Runner h = game.hero;
        strikeRest -= dt;
        crouch -= dt;
        if (game.auto) {
            if (strikeRest < 0 && (game.boss() || game.inReach())) {
                game.arms.attack();
                strikeRest = 0.12f;
            }
        }
        if (crouch <= 0) h.crouching = false;
        if (h.state == Runner.RIDE || h.state == Runner.RISEN || h.state == Runner.DEAD || h.state == Runner.SWING) return; // 荡环上什么都不用做
        if (--beat > 0) return;
        beat = 5;
        float top = trial(IDLE, 0);
        if (top >= SPAN) {
            if (!h.grounded && h.vy < 100) h.holding = false;
            return;
        }
        int best = IDLE, wait = 0;
        for (int k = h.grounded ? HOP : FLIP; k <= (h.grounded ? LONG : DIVE); k++) {
            if (k == FLIP && h.flips <= 0 || k == GLIDE && h.wind <= 0.05f) continue;
            for (int i = 0; i < WAIT.length; i++) {
                float v = trial(k, WAIT[i]) - 0.02f - 0.004f * i - (k == FLIP || k == SOAR ? 0.05f : 0);
                if (v > top) {
                    top = v;
                    best = k;
                    wait = i;
                }
            }
        }
        if (!h.grounded) for (int k = HOP; k <= LONG; k++) { // 还在半空：落了地接着做什么
            float v = trial(k, 0) - 0.03f;
            if (v > top) return; // 手上维持原样，落了地再说
        }
        if (wait > 0) return; // 还不到时候
        switch (best) {
            case HOP:
                h.holding = false;
                h.jump();
                break;
            case LEAP:
            case SOAR:
            case FLIP:
                h.holding = true;
                h.jump();
                break;
            case SLIDE:
            case LONG:
                h.holding = false;
                h.crouching = true;
                crouch = best == LONG ? 0.95f : 0.45f;
                h.down();
                break;
            case DIVE:
                h.holding = false;
                h.down();
                break;
            case GLIDE:
                h.holding = true;
                break;
            default:
                if (!h.grounded && h.vy < 100) h.holding = false;
        }
    }

    /** 过 wait 秒再做第 k 样，能活多久 */
    private float trial(int k, float wait) {
        Runner g = ghost, h = game.hero;
        g.copy(h);
        if (k == IDLE) g.holding = h.holding && !h.grounded && h.vy > 100;
        boolean acted = k == IDLE, again = false, ground = k >= HOP && k <= LONG;
        float low = Math.min(h.y, game.sole) - 520, s = 0, at = 0, left = crouch;
        while (s < SPAN) {
            if (!acted && s >= wait && (!ground || g.grounded)) {
                acted = true;
                at = s;
                if (k == SLIDE || k == LONG) {
                    g.crouching = true;
                    left = k == LONG ? 0.95f : 0.45f;
                    g.down();
                } else if (k == DIVE) g.down();
                else {
                    g.holding = true;
                    if (k != GLIDE) g.jump();
                }
            }
            s += DT;
            left -= DT;
            if (left <= 0) g.crouching = false;
            if (k == HOP && acted && s - at > 0.05f) g.holding = false;
            if (k == SOAR && acted && !again && g.vy < -80 && !g.grounded) {
                again = true;
                g.jump();
            }
            if (acted && s - at > 0.3f && g.grounded && g.state != Runner.SLIDE && game.road.under(g.x + g.vx * 0.05f, g.y + 40) == null) { // 落下来又到了边上：接着跳
                g.holding = true;
                g.jump();
            }
            g.step(DT, 0);
            if (g.y < low) return s - 0.15f;
            if (g.vx < 40 && !g.grounded) return s - 0.1f;
            if (g.state != Runner.VAULT && g.state != Runner.RISEN && struck(g, s)) return s;
        }
        if (g.grounded || g.state == Runner.SWING || game.road.under(g.x + 60, g.y + 40) != null) return SPAN;
        for (Road.Loop q : game.road.loops) // 前头有还没荡过的环，够得着
            if (q.live && !q.used && q.x > g.x && q.x < g.x + 520 && g.y + Runner.HANDS > q.y - q.len - 120) return SPAN - 0.04f;
        for (int i = 0; i < game.road.size; i++) { // 到时候还悬着：前头够得着的地方有没有落脚处
            Road.Slab q = game.road.get(i);
            if (q.x0 > g.x && q.x0 < g.x + 420 && q.y[0] < g.y + (g.vy > 0 ? 60 : -20)) return SPAN - 0.06f;
        }
        return SPAN - 0.55f;
    }

    private boolean struck(Runner g, float s) {
        if (g.guard > 0) return false;
        float l = g.x - 26, r = g.x + 26, lo = g.y + 2, hi = g.y + g.tall() + 6;
        for (Peril p : game.perils) if (p.live && !(squint > 0 && p.unseen(game.hero.x, squint)) && p.box(s, g.x, game.road, b) && b[0] < r && b[2] > l && b[1] < hi && b[3] > lo - (p.kind == Peril.SHOCK && !g.grounded ? 12 : 0)) return true; // 地上那道气浪多留一指宽，别擦着边掠过去
        for (Mob m : game.mobs) if (m.live && m.box(s, game.hero, b) && b[0] < r && b[2] > l && b[1] < hi && b[3] > lo) return true;
        return game.titan.live && game.titan.box(s, game.hero, b) && b[0] < r && b[2] > l && b[1] < hi && b[3] > lo;
    }
}
