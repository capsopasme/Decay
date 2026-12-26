package io.github.capsopasme.decay.game;

/** 路上所有东西的生灭和举动 */
final class Things {
    static final int MOST = 170;

    interface Host {
        /** 主角被它碰着了 */
        void touched(Thing o);

        /** 贴着边躲过去了 */
        void grazed(Thing o);

        /** 被绣球、鞭炮、墨莲之类波及 */
        void smashed(Thing o);

        /** 公鸡叫、老虎扑、符纸飞、喷花点着 */
        void cried(Thing o);
    }

    final Thing[] all = new Thing[MOST];
    private int next;
    private final Rng rng;
    private final Host host;
    private final Road road;
    /** 夜里它们都没了火气，一碰就散 */
    boolean night;

    Things(long seed, Road road, Host host) {
        for (int i = 0; i < MOST; i++) all[i] = new Thing();
        rng = new Rng(seed);
        this.road = road;
        this.host = host;
    }

    void clear() {
        for (Thing o : all) o.live = false;
    }

    private static final float[] W = {34, 48, 30, 26, 17, 32, 44, 38, 17, 20, 18, 26, 34, 34, 20, 22, 18, 24, 34, 54, 40, 10, 40};
    private static final float[] H = {40, 26, 32, 34, 30, 36, 34, 38, 78, 165, 60, 26, 34, 44, 39, 134, 40, 105, 34, 50, 70, 10, 13};

    /** (x,y) 是中心 */
    Thing add(int kind, float x, float y) {
        Thing o = all[next];
        for (int i = 0; i < MOST && o.live; i++) o = all[next = (next + 1) % MOST];
        next = (next + 1) % MOST;
        o.kind = kind;
        o.x = x;
        o.y = y;
        o.root = y;
        o.vx = o.vy = o.age = o.clock = o.sway = o.swayV = 0;
        o.step = o.note = 0;
        o.w = W[kind];
        o.h = H[kind];
        o.seed = rng.next();
        o.live = true;
        o.done = o.passed = false;
        return o;
    }

    /** 摆在地上：y 是地面 */
    Thing stand(int kind, float x, float ground) {
        Thing o = add(kind, x, ground + H[kind]);
        o.root = ground;
        return o;
    }

    void shift(float dx) {
        for (Thing o : all) o.x += dx;
    }

    /** 眼下最该斩的那个：前方够得着的里头最近的 */
    Thing aim(Runner h, float reach) {
        Thing best = null;
        float least = 1e9f;
        for (Thing o : all) {
            if (!o.aimed() || o.kind == Thing.BALL && o.vx > 0) continue;
            float dx = o.x - h.x, dy = o.y - (h.y + 60);
            if (dx < -30 || dx > reach || dy > reach * 0.86f || dy < -reach * 0.86f) continue;
            float cost = dx + Math.abs(dy) * (o.kind == Thing.GIFT ? 3 : 0.7f);
            if (cost < least) {
                least = cost;
                best = o;
            }
        }
        return best;
    }

    void step(float dt, Runner h, float bottom) {
        float hl = h.x - 15, hr = h.x + 15, hb = h.y + 8, ht = h.y + h.tall() - 6;
        for (Thing o : all) {
            if (!o.live) continue;
            o.age += dt;
            if (o.x < h.x - 900 || o.y < bottom - 200) {
                o.live = false;
                continue;
            }
            float ahead = o.x - h.x;
            o.swayV += (-46 * o.sway - 1.6f * o.swayV) * dt;
            o.sway += o.swayV * dt;
            act(o, dt, h, ahead);
            if (o.done || !o.live) continue;
            boolean gift = o.kind == Thing.GIFT || o.kind == Thing.PEACH;
            if (!gift && !Thing.HURTS[o.kind]) continue;
            float pad = gift ? 26 : 0;
            boolean over = o.x + o.w + pad > hl && o.x - o.w - pad < hr, level = o.y + o.h + pad > hb && o.y - o.h - pad < ht;
            if (over && level && (gift || o.hurts())) {
                host.touched(o);
            } else if (!o.passed && ahead < 0 && o.hurts()) {
                o.passed = true;
                float gap = Math.max(o.y - o.h - ht, hb - (o.y + o.h));
                if (gap < 34) host.grazed(o);
            }
        }
    }

    private void act(Thing o, float dt, Runner h, float ahead) {
        switch (o.kind) {
            case Thing.LANTERN:
                o.y = o.root + 14 * M.sin(o.age * 1.7f + o.seed * 9);
                break;
            case Thing.KITE:
                o.x += o.vx * dt;
                o.y = o.root + 26 * M.sin(o.age * 2.1f + o.seed * 9);
                break;
            case Thing.PEACH:
            case Thing.GIFT:
                o.y = o.root + 9 * M.sin(o.age * 2.6f + o.seed * 9);
                break;
            case Thing.TALISMAN:
                if (night) break;
                if (o.step == 0) {
                    o.y = o.root + 10 * M.sin(o.age * 2.4f + o.seed * 9);
                    if (ahead < 860 - 130 * o.note) {
                        o.step = 1;
                        o.clock = 0;
                    }
                } else if (o.step == 1) { // 立定、转正，盯住他胸口那一线
                    o.clock += dt;
                    if (o.clock < 0.42f) o.vy = h.y + 58;
                    if (o.clock > 0.62f) {
                        o.step = 2;
                        float dx = h.x + h.vx * 0.42f - o.x, dy = o.vy - o.y, d = M.hypot(dx, dy) + 1;
                        o.vx = Math.min(-300, dx / d * 640);
                        o.vy = dy / d * 640;
                        host.cried(o);
                    }
                } else {
                    o.x += o.vx * dt;
                    o.y += o.vy * dt;
                    float g = road.ground(o.x, o.y + 40);
                    if (o.y < g + 40) {
                        o.y = g + 40;
                        o.vy = 0;
                    }
                }
                break;
            case Thing.ROOSTER:
                o.clock += dt;
                if (night) break;
                if (o.step == 0 && ahead < 900) {
                    o.step = 1;
                    o.clock = 0;
                } else if (o.step == 1 && o.clock > 0.55f) { // 一口气吸足了，叫
                    o.step = 2;
                    o.clock = 0;
                    host.cried(o);
                    Thing c = add(Thing.CROW, o.x - 30, o.root + 94);
                    c.vx = -330;
                } else if (o.step == 2 && o.clock > 0.8f) {
                    o.step = ahead > 420 ? 1 : 3;
                    o.clock = 0;
                }
                break;
            case Thing.CROW:
                o.x += o.vx * dt;
                if (o.age > 2.4f || night) o.live = false;
                break;
            case Thing.TIGER: {
                if (night) break;
                o.clock += dt;
                float g = road.ground(o.x, o.y + 30);
                if (o.step == 0) {
                    if (ahead < 760) {
                        o.step = 1;
                        o.clock = 0;
                    }
                } else if (o.step == 1) {
                    if (o.clock > 0.42f) {
                        o.step = 2;
                        o.vx = -250;
                        o.vy = 930;
                        host.cried(o);
                    }
                } else {
                    o.vy -= 2500 * dt;
                    o.x += o.vx * dt;
                    o.y += o.vy * dt;
                    if (o.vy < 0 && g > Road.NONE && o.y - o.h < g) {
                        o.y = g + o.h;
                        o.vx = o.vy = 0;
                        o.step = 1;
                        o.clock = 0.12f;
                    }
                }
                break;
            }
            case Thing.BALL:
                roll(o, dt, h);
                break;
            case Thing.SPOUT:
                if (ahead > 780 || night) o.age = 0; // 到跟前才点着
                else if (o.step == 0) {
                    o.step = 1;
                    host.cried(o);
                }
                break;
            default:
                break;
        }
    }

    /** 绣球：自己往坡下滚；被踢出去就一路蹦着往前撞，撞着什么碎什么 */
    private void roll(Thing o, float dt, Runner h) {
        float g = road.top(o.x);
        if (o.step == 0) {
            if (o.x - h.x < 1500) o.vx = M.approach(o.vx, -210, 2, dt);
            o.x += o.vx * dt;
            o.sway = 0;
            o.clock += o.vx * dt / o.h;
            if (g > Road.NONE && o.y - o.h <= g + 2) {
                o.y = g + o.h;
                o.vy = 0;
            } else {
                o.vy -= 2400 * dt;
                o.y += o.vy * dt;
            }
            return;
        }
        o.vy -= 2300 * dt;
        o.x += o.vx * dt;
        o.y += o.vy * dt;
        o.clock += o.vx * dt / o.h;
        o.sway = 0;
        if (o.vy < 0 && g > Road.NONE && o.y - o.h < g) {
            o.y = g + o.h;
            o.vy = 560;
        }
        for (Thing p : all) {
            if (p == o || !p.live || p.done || p.kind == Thing.GIFT || p.kind == Thing.TOMB || p.kind == Thing.PEACH || p.kind == Thing.BELL || p.kind == Thing.ROCKET) continue;
            if (Math.abs(p.x - o.x) < p.w + o.w + 14 && Math.abs(p.y - o.y) < p.h + o.h + 30) host.smashed(p);
        }
        if (o.x > h.x + 1900 || o.age > 60) o.live = false;
    }

    /** 以 (x,y) 为心、r 之内的障碍全都波及 */
    int blast(float x, float y, float r, boolean all) {
        int n = 0;
        for (Thing o : this.all) {
            if (!o.live || o.done || !all && !Thing.HURTS[o.kind]) continue;
            if (o.kind == Thing.GIFT || o.kind == Thing.TOMB || o.kind == Thing.PEACH || o.kind == Thing.ROCKET || o.kind == Thing.PEARL || o.kind == Thing.HEAD) continue;
            float dx = Math.max(0, Math.abs(o.x - x) - o.w), dy = Math.max(0, Math.abs(o.y - y) - o.h);
            if (dx * dx + dy * dy < r * r) {
                host.smashed(o);
                n++;
            }
        }
        return n;
    }
}
