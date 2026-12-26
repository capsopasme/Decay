package io.github.capsopasme.decay.game;

/** 自己跑的那个：标题画面的背景、逻辑测试和调难度都用它。反应快慢、手稳不稳都能调 */
final class Bot {
    private final Life g;
    private final Rng rng = new Rng(5);
    /** 看见之后隔多久才动手；漏看的可能 */
    float lag = 0.05f, slip = 0;
    /** 交手时只会乱点 */
    boolean mash;
    private float wait, press;

    Bot(Life g) {
        this.g = g;
    }

    void reset() {
        wait = press = 0;
    }

    /** 没看见、没反应过来：每样东西撞没撞上这个运气，一开始就定了 */
    private boolean fumble(Thing o) {
        return o.seed < slip;
    }

    void think(float dt) {
        Runner h = g.hero;
        wait -= dt;
        press -= dt;
        h.holding = press > 0;
        h.crouching = false;
        if (g.teaching()) {
            if (g.drilling()) {
                if (g.drill == 0) g.pressStrike();
                else g.pressDown();
                return;
            }
            int c = g.coach;
            if (c == 0 || c >= 3) jump(0.3f);
            else if (c == 1) g.pressStrike();
            else g.pressDown();
            return;
        }
        if (g.ready() && rng.next() < dt * 1.2f) {
            g.nightfall();
            return;
        }
        if (wait > 0) return;
        float v = Math.max(300, h.vx);
        // 前头最近的麻烦
        Thing bad = null;
        for (Thing o : g.things.all) {
            if (!o.hurts() || g.nightLeft > 0) continue;
            float near = o.x - o.w - h.x;
            if (near < -40 || near > v * 0.75f) continue;
            float foot = o.y - o.h, top = o.y + o.h;
            if (!h.grounded && (foot > h.y + 330 || top < h.y - 260)) continue;
            if (bad == null || o.x < bad.x) bad = o;
        }
        Thing goal = g.target;
        if (goal != null && fumble(goal)) goal = null;
        float rel = h.vx - (bad == null ? 0 : bad.vx), eta = bad == null ? 9 : (bad.x - bad.w - h.x) / Math.max(200, rel);
        boolean lost = h.grounded ? false : !footing(h, 0.55f);
        if (bad != null && !fumble(bad)) {
            switch (bad.kind) {
                case Thing.BEAM:
                case Thing.CROW:
                    if (h.grounded) {
                        if (eta < 0.24f) {
                            h.crouching = true;
                            if (h.state != Runner.SLIDE) act(1);
                            return;
                        }
                    } else if (eta < 0.42f && h.y < bad.y + bad.h && !lost) {
                        act(1);
                        return;
                    }
                    break;
                case Thing.STAKES:
                    if (h.grounded && eta < 0.20f) {
                        jump(0.22f);
                        return;
                    }
                    if (!h.grounded && eta < 0.16f && h.y + h.vy * eta - 1300 * eta * eta < bad.y + bad.h + 16) {
                        if (goal != null && goal.x < bad.x + 60) act(2);
                        else if (h.flips > 0 && h.state != Runner.FLIP) jump(0.2f);
                        else act(2);
                        return;
                    }
                    break;
                case Thing.SPOUT:
                    if (eta < 0.10f) {
                        act(2);
                        return;
                    }
                    break;
                default:
                    if (goal == bad && eta < 0.26f || eta < 0.12f) {
                        act(2);
                        return;
                    }
            }
        }
        if (g.troupe.here && !lost && spar(h)) return;
        if (h.grounded) {
            // 断口：到边上再跳
            float edge = h.feet == null ? 9e9f : h.feet.x1 - h.x;
            if (edge < v * 0.09f && gapAhead(h)) {
                jump(0.45f);
                return;
            }
            if (goal != null && goal.kind != Thing.TOMB && (goal.kind == Thing.GIFT || goal.kind == Thing.ROCKET) && goal.x - h.x < 170) {
                act(2);
                return;
            }
            if (goal != null && goal.x - h.x < 230 && bad == null && rng.next() < 0.9f && footingAt(goal.x + v * 0.35f)) act(2);
            return;
        }
        if (h.state == Runner.LUNGE || h.state == Runner.RISEN || h.state == Runner.RIDE) return;
        if (goal != null && goal.kind < Thing.TOMB && (goal.x - h.x < 215 || lost && h.vy < 100)) {
            act(2);
            return;
        }
        if (lost && h.vy < -120) {
            if (h.flips > 0) jump(0.7f);
            else if (h.wind > 0.05f) press = Math.max(press, 0.08f);
            else if (rng.next() < 0.3f) act(2);
        }
    }

    /** 跟戏班交手：看准了弹，红光就跳，其余时候只管斩；挑上天了就砸下来 */
    private boolean spar(Runner h) {
        if (mash) { // 只会乱点的
            act(2);
            wait = 0.13f;
            return true;
        }
        Puppet soon = null;
        for (Puppet p : g.troupe.all) if (p.live && p.state == Puppet.WIND && p.kind != Puppet.GONG && (soon == null || p.due() < soon.due())) soon = p;
        for (Puppet p : g.troupe.all) if (p.live && p.state == Puppet.SWING && p.luck < slip * 1.6f) return true; // 看走了眼，愣在那儿
        if (soon != null) {
            float eta = soon.due();
            boolean miss = soon.luck < slip * 1.6f;
            if (soon.move == Puppet.SLAM) {
                if (eta < 0.15f && h.grounded && !miss) {
                    jump(0.35f);
                    return true;
                }
                if (eta < 0.4f) return true;
            } else {
                if (eta < 0.16f && !miss && g.sinceStrike > 0.25f && Math.abs(soon.y - h.y) < 230) {
                    act(2);
                    return true;
                }
                if (eta < 0.5f) return true;
            }
        }
        Puppet up = g.troupe.aloft(h);
        if (up != null && !h.grounded && up.hp <= 3 && h.state == Runner.BRAWL && h.t > 0.1f) {
            act(1);
            return true;
        }
        Thing goal = g.target;
        if (goal == null || goal.kind != Thing.FOE || h.state == Runner.LUNGE) return false;
        act(2);
        wait = Math.max(wait, 0.15f);
        return true;
    }

    /** 照现在这样落下去，脚底下有没有地 */
    private boolean footing(Runner h, float s) {
        return footingAt(h.x + h.vx * 0.12f) && footingAt(h.x + h.vx * s * 0.6f);
    }

    private boolean footingAt(float x) {
        return g.road.ground(x, g.hero.y + 60) > Math.max(Road.NONE, g.hero.y - 900);
    }

    private boolean gapAhead(Runner h) {
        float t = g.road.ground(h.feet.x1 + 24, h.y + 60);
        return t < h.y - 60;
    }

    private void jump(float hold) {
        press = hold;
        g.hero.holding = true;
        g.pressJump();
        wait = lag;
    }

    private void act(int what) {
        if (what == 1) g.pressDown();
        else g.pressStrike();
        wait = lag;
    }
}
