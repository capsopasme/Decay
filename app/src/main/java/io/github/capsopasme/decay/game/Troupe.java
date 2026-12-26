package io.github.capsopasme.decay.game;

/**
 * 戏班：人间请来捉他的皮影。边跑边打，他们跟着他同一个速度往右，哪一层都追得上来。
 *
 * 规矩：架着的时候斩过去只磨架势，磨穿了就晕，可架上几刀他就要还手；出手前刀光会闪一下，这时候斩正好弹开，一下抵五下；
 * 出招落了空就露破绽。晕着再挨一刀就挑上天，天上只管连斩，往下一划连人带自己砸回地上。
 * 同一时刻只有一个人出手。
 */
final class Troupe {
    static final int MOST = 4, GENERAL_CAST = Puppet.JIANG;

    interface Host {
        /** 刀光一闪：还有 {@link #WINDOW} 秒就到 */
        void glinted(Puppet p);

        void blocked(Puppet p);

        void parried(Puppet p);

        /** 架势破了 */
        void cracked(Puppet p);

        void wounded(Puppet p, float hurt);

        /** 大将背上掉了一面旗 */
        void plucked(Puppet p);

        void felled(Puppet p);

        /** 花脸砸地 */
        void quaked(float x, float y);

        /** 打着他了 */
        void hitBy(Puppet p);

        /** 他躲过去了 */
        void slipped(Puppet p);

        void loosed(Puppet p);

        void ended(boolean won, boolean big);
    }

    static final float WINDOW = 0.27f;

    final Puppet[] all = new Puppet[MOST];
    boolean here, big;
    float age;
    /** 戏台跟着他往右走；脚下是哪一层；stage 是缓一缓的那一层 */
    private float base, deck, stage, lull, entry, limit;
    private int cast, turns;
    /** 这一场挨过打没有 */
    boolean scarred;
    private final Road road;
    private final Things things;
    private final Host host;
    private final Rng rng;

    Troupe(long seed, Road road, Things things, Host host) {
        for (int i = 0; i < MOST; i++) all[i] = new Puppet();
        rng = new Rng(seed);
        this.road = road;
        this.things = things;
        this.host = host;
    }

    /** 今天来哪几位：十进制一位一个，个位的先上 */
    static int cast(float heat, Rng rng) {
        float r = rng.next();
        if (heat < 0.07f) return Puppet.WU;
        if (heat < 0.18f) return r < 0.4f ? 12 : r < 0.7f ? 31 : 2;
        if (heat < 0.36f) return r < 0.3f ? 21 : r < 0.55f ? 32 : r < 0.8f ? 4 : 311;
        if (heat < 0.65f) return r < 0.3f ? 34 : r < 0.6f ? 214 : r < 0.8f ? 2132 : 41;
        if (heat < 1.1f) return r < 0.3f ? 4213 : r < 0.6f ? 3241 : r < 0.8f ? 443 : 21213;
        return r < 0.4f ? 42314 : r < 0.7f ? 34241 : 443213;
    }

    void clear() {
        here = big = false;
        for (Puppet p : all) {
            p.live = false;
            if (p.body != null) p.body.live = false;
            p.body = null;
        }
    }

    void shift(float dx) {
        base += dx;
        for (Puppet p : all) p.x += dx;
    }

    void arrive(int who, Runner h) {
        clear();
        here = true;
        cast = who;
        big = who == GENERAL_CAST;
        age = entry = 0;
        turns = 0;
        lull = 1.1f;
        limit = big ? 42 : 20;
        base = h.x;
        deck = stage = h.y;
        scarred = false;
    }

    /** 还在场上打的有几个 */
    int standing() {
        int n = 0;
        for (Puppet p : all) if (p.fighting()) n++;
        return n;
    }

    private void enter(int kind) {
        for (Puppet p : all) {
            if (p.live) continue;
            p.kind = kind;
            p.live = true;
            p.set(Puppet.ENTER);
            p.flags = kind == Puppet.JIANG ? 4 : 0;
            p.hp = Puppet.HEALTH[kind];
            p.poise = Puppet.POISE[kind];
            p.rel = 1250;
            p.y = deck + 620;
            p.x = base + p.rel;
            p.vy = p.flash = p.hold = p.spin = p.immune = 0;
            p.seed = rng.next();
            p.combo = 0;
            p.body = things.add(Thing.FOE, p.x, p.y);
            p.pose(1, 0, true);
            return;
        }
    }

    // ---------------------------------------------------------------- 每一步

    void step(float dt, Runner h, float heat, boolean night) {
        if (!here) return;
        age += dt;
        base += h.pace * dt;
        if (!h.grappling()) base = M.approach(base, h.x, Math.abs(base - h.x) > 500 ? 8 : 3.4f, dt); // 缠斗的时候是他贴着皮影走，戏台不能反过来追他
        if (h.grounded) deck = h.y;
        else if (h.y < deck - 150) {
            float g = road.ground(h.x, h.y + 20);
            deck = Math.max(g, h.y - 420);
        }
        stage = M.approach(stage, deck, 6, dt);
        lull -= dt;
        entry -= dt;
        if (cast > 0 && entry < 0 && age < limit && standing() < (heat > 0.9f ? 3 : 2)) {
            enter(cast % 10);
            cast /= 10;
            entry = 0.7f;
        }
        boolean over = age > limit;
        if (!over && lull < 0 && !night && h.state != Runner.RISEN && h.state != Runner.RIDE && h.state != Runner.DEAD) call(h, heat);
        int slot = 0, left = 0;
        for (Puppet p : all) {
            if (!p.live) continue;
            left++;
            if (over && p.state != Puppet.DEAD && p.state != Puppet.FLEE && p.state != Puppet.AIR && p.state != Puppet.SPIKED) p.set(Puppet.FLEE);
            act(p, dt, h, heat, night, p.kind == Puppet.GONG ? 0 : slot++);
        }
        arrows(h);
        if (left == 0 && (cast == 0 || over)) {
            here = false;
            host.ended(!over, big);
        }
    }

    private boolean busy() {
        for (Puppet p : all) if (p.live && (p.state == Puppet.WIND || p.state == Puppet.SWING) && p.kind != Puppet.GONG) return true;
        return false;
    }

    /** 轮到谁出手 */
    private void call(Runner h, float heat) {
        if (busy()) return;
        Puppet pick = null;
        float best = 0;
        for (Puppet p : all) {
            if (!p.live || p.state != Puppet.STALK || p.t < 0.32f || p.kind == Puppet.GONG) continue;
            if (Math.abs(h.y - p.y) > 420) continue;
            float s = rng.next() + 0.3f;
            if (s > best) {
                best = s;
                pick = p;
            }
        }
        if (pick == null) return;
        turns++;
        int c;
        float r = rng.next();
        switch (pick.kind) {
            case Puppet.WU:
                c = r < 0.45f ? 1 : r < 0.75f ? 3 : 2;
                if (heat > 0.25f && rng.next() < 0.5f) c = c * 10 + 1;
                break;
            case Puppet.DAO:
                c = r < 0.45f ? 4 : r < 0.75f ? 23 : 32;
                break;
            case Puppet.HUA:
                c = turns % 2 == 0 || r < 0.35f ? 5 : 2;
                if (heat > 0.6f && r > 0.5f) c = c * 10 + 5;
                break;
            default:
                int lost = 4 - pick.flags;
                c = lost == 0 ? r < 0.5f ? 1 : 32 : lost == 1 ? r < 0.5f ? 51 : 23 : lost == 2 ? r < 0.5f ? 532 : 41 : r < 0.5f ? 5123 : 4321;
        }
        pick.combo = c;
        next(pick, heat, 1);
    }

    private static final float[] WINDS = {0.56f, 0.62f, 0.62f, 0.66f, 0.80f, 0.62f}, RANGE = {170, 138, 138, 112, 185, 0}, REACH = {262, 225, 225, 210, 480, 0},
            BAND0 = {48, 62, -40, -20, -40, 0}, BAND1 = {128, 210, 44, 215, 42, 0};

    /** 下一招；招式存成十进制，一位一招（1 起） */
    private void next(Puppet p, float heat, float quick) {
        p.move = p.combo % 10 - 1;
        p.combo /= 10;
        p.wind = WINDS[p.move] * (1 - 0.20f * Math.min(1, heat) - 0.08f * M.clamp(heat - 1, 0, 2.5f)) * quick;
        p.landed = p.touched = p.glinted = false;
        p.luck = rng.next();
        p.set(Puppet.WIND);
    }

    private void act(Puppet p, float dt, Runner h, float heat, boolean night, int slot) {
        p.t += dt;
        p.flash = M.approach(p.flash, 0, 11, dt);
        p.immune -= dt;
        float g = road.ground(p.x, deck + 120);
        if (g <= Road.NONE || g < deck - 280) g = deck;
        float gap = h.x - base; // 他此刻离基准有多远
        float want = 178 + slot * 170 + 14 * M.sin(age * 1.3f + p.seed * 9), rate = 5;
        boolean leaping = false, afoot = true;
        switch (p.state) {
            case Puppet.ENTER: {
                float u = Math.min(1, p.t / 0.85f), e = 1 - (1 - u) * (1 - u);
                p.rel = M.lerp(1250, p.kind == Puppet.GONG ? 420 : want, e);
                p.y = M.approach(p.y, M.lerp(stage + 620, p.kind == Puppet.GONG ? stage + 250 : g, e * e), 26, dt);
                afoot = false;
                if (u >= 1) p.set(Puppet.STALK);
                break;
            }
            case Puppet.STALK:
                if (p.kind == Puppet.GONG) {
                    afoot = false;
                    p.rel = M.approach(p.rel, 400 + 50 * M.sin(age * 0.7f + p.seed * 9), 3, dt);
                    p.y = M.approach(p.y, stage + 250 + 40 * M.sin(age * 1.1f + p.seed * 9), 4, dt);
                    if (p.t > M.lerp(1.7f, 0.9f, Math.min(1, heat)) + p.seed * 0.5f && !night && (heat > 0.5f || !busy())) {
                        p.combo = 6;
                        next(p, heat, 1);
                    }
                    break;
                }
                p.poise = Math.min(Puppet.POISE[p.kind], p.poise + dt * 0.35f);
                p.rel = track(p.rel, gap + want, rate, dt);
                break;
            case Puppet.WIND: {
                float left = p.wind - p.t;
                if (p.kind == Puppet.GONG) {
                    afoot = false;
                    p.y = M.approach(p.y, stage + 250, 2, dt);
                } else {
                    p.rel = track(p.rel, gap + RANGE[p.move], 9, dt);
                    if (p.move == Puppet.CHOP) { // 腾起来，再劈下去
                        afoot = false;
                        p.y = M.approach(p.y, g + 150 * M.smooth(0, 0.7f, p.t / p.wind), 20, dt);
                    }
                }
                if (!p.glinted && left < WINDOW) {
                    p.glinted = true;
                    host.glinted(p);
                }
                if (night) p.set(Puppet.STALK);
                else if (left <= 0) {
                    p.set(Puppet.SWING);
                    if (p.kind == Puppet.GONG) loose(p, h);
                }
                break;
            }
            case Puppet.SWING:
                if (p.kind == Puppet.GONG) {
                    afoot = false;
                    if (p.t > 0.3f) p.set(Puppet.STALK);
                    break;
                }
                p.rel = track(p.rel, gap + RANGE[p.move] - 26, 12, dt);
                if (p.move == Puppet.CHOP) {
                    afoot = false;
                    p.y = M.approach(p.y, g, 34, dt);
                }
                if (p.t > 0.03f && !p.landed) reach(p, h);
                if (p.move == Puppet.SLAM && p.t - dt <= 0.05f && p.t > 0.05f) host.quaked(p.x - 60, p.y);
                if (p.t > 0.15f) {
                    if (!p.touched && !p.landed) host.slipped(p);
                    if (p.combo > 0) next(p, heat, 0.70f);
                    else {
                        p.set(Puppet.REST);
                        p.rest = M.lerp(1.05f, 0.62f, Math.min(1, heat)) - 0.08f * M.clamp(heat - 1, 0, 2.5f);
                        lull = p.rest + M.lerp(0.55f, 0.12f, Math.min(1, heat));
                    }
                }
                break;
            case Puppet.REST:
                p.rel = track(p.rel, h.state == Runner.SLIDE ? gap - 40 : gap + want, h.state == Runner.SLIDE ? 9 : 2, dt);
                if (h.state == Runner.SLIDE && Math.abs(p.x - h.x) < 70 && Math.abs(p.y - h.y) < 80) { // 从他裆下铲过去，绊他一跟头
                    p.poise = 0;
                    host.cracked(p);
                    launch(p, 820);
                    break;
                }
                if (p.t > p.rest) p.set(Puppet.STALK);
                break;
            case Puppet.HURT:
                p.rel = track(p.rel, gap + 150, 4, dt);
                if (p.t > 0.30f) p.set(Puppet.STALK);
                break;
            case Puppet.STUN:
                p.rel = track(p.rel, gap + 130, 6, dt);
                if (p.t > (p.big() ? 2.6f : 1.9f)) {
                    p.poise = Puppet.POISE[p.kind];
                    p.set(Puppet.STALK);
                }
                break;
            case Puppet.AIR:
                afoot = false;
                p.hold -= dt;
                p.vy = p.hold > 0 ? M.approach(p.vy, 40, 14, dt) : p.vy - 2500 * dt;
                p.y += p.vy * dt;
                p.rel = track(p.rel, gap + 84, 3, dt);
                if (p.y <= g && p.vy < 0) {
                    p.y = g;
                    p.set(Puppet.DOWN);
                }
                break;
            case Puppet.SPIKED:
                afoot = false;
                p.rel = M.approach(p.rel, gap + 30, 24, dt);
                p.y = M.approach(p.y, h.y - 12, 34, dt);
                if (h.state != Runner.DIVE && h.state != Runner.WINDUP && h.state != Runner.LAND || h.state == Runner.LAND && h.t > 0.02f || p.t > 1.2f) {
                    p.y = Math.max(g, p.y);
                    p.set(Puppet.DOWN);
                }
                break;
            case Puppet.DOWN:
                p.rel = track(p.rel, gap + 190, 3, dt);
                if (p.t > 0.62f) {
                    p.poise = Puppet.POISE[p.kind];
                    p.set(Puppet.STALK);
                }
                break;
            case Puppet.FLEE:
                afoot = false;
                p.rel += 700 * dt * (1 + p.t * 2);
                p.y += 900 * dt * p.t;
                if (p.t > 1.1f) p.live = false;
                break;
            default: // 散了架，各零件飞各的
                afoot = false;
                p.vy -= 1500 * dt;
                p.y += p.vy * dt;
                p.rel += 160 * dt;
                if (p.t > 0.75f) p.live = false;
        }
        if (afoot) {
            float far = Math.abs(g - p.y);
            leaping = far > 46;
            p.y = M.approach(p.y, g, leaping ? 7.5f : 20, dt);
        }
        p.x = base + p.rel;
        p.pose(dt, h.vx, leaping);
        Thing o = p.body;
        o.live = p.live && p.state != Puppet.DEAD && p.state != Puppet.FLEE;
        o.done = p.state == Puppet.ENTER && p.t < 0.6f || p.state == Puppet.SPIKED;
        o.x = p.x;
        o.y = p.y + 72 * p.size();
        o.root = p.y;
        o.step = p.state == Puppet.AIR || p.kind == Puppet.GONG ? 1 : 0;
        o.w = 34;
        o.h = 74 * p.size();
        // 坠星踩在头上
        if (h.state == Runner.DIVE && o.live && !o.done && p.immune <= 0 && Math.abs(p.x - h.x) < 78 && h.y < p.y + 150 * p.size() && h.y > p.y - 40) stomp(p, h);
    }

    /** 往 want 挪，挪得再急也有个限度 */
    private static float track(float at, float want, float rate, float dt) {
        return at + M.clamp(M.approach(at, want, rate, dt) - at, -1100 * dt, 1100 * dt);
    }

    private void reach(Puppet p, Runner h) {
        float dx = p.x - h.x, low = h.y + 6, top = h.y + h.tall() - 4;
        if (dx > REACH[p.move] * (0.8f + 0.2f * p.size()) || dx < (p.move == Puppet.SLAM ? -300 : -50)) return;
        if (top < p.y + BAND0[p.move] || low > p.y + BAND1[p.move] * p.size()) return;
        p.landed = true;
        if (h.immune()) return;
        p.touched = true;
        host.hitBy(p);
    }

    // ---------------------------------------------------------------- 挨他的刀

    Puppet of(Thing o) {
        for (Puppet p : all) if (p.live && p.body == o) return p;
        return null;
    }

    /** 他一刀斩过来。fresh 是隔了一阵才出的一刀——乱点弹不开 */
    void struck(Puppet p, Runner h, boolean fresh, boolean night) {
        float hurt = night ? 2 : 1;
        if (p.kind == Puppet.GONG || night) {
            wound(p, hurt);
            if (p.state != Puppet.DEAD && p.kind != Puppet.GONG) launch(p, 700);
            return;
        }
        boolean about = p.state == Puppet.WIND && p.wind - p.t < WINDOW || p.state == Puppet.SWING && p.t < 0.05f;
        if (about && fresh && p.move != Puppet.SLAM) {
            p.combo = 0;
            p.poise -= 3;
            lull = 0.7f;
            host.parried(p);
            if (p.poise <= 0) crack(p);
            else p.set(Puppet.HURT);
            return;
        }
        switch (p.state) {
            case Puppet.STALK:
                if (p.poise > 0) {
                    p.poise -= 0.6f;
                    p.flash = 0.35f;
                    lull -= 0.30f; // 架上几刀，他就要还手了
                    if (p.poise <= 0) crack(p);
                    else host.blocked(p);
                    return;
                }
                wound(p, hurt);
                break;
            case Puppet.WIND:
            case Puppet.SWING:
                if (p.move == Puppet.SLAM && p.state == Puppet.WIND) { // 抡圆了的时候门户大开，敢贪这几刀就得来得及跳
                    wound(p, hurt);
                    break;
                }
                p.flash = 0.35f;
                host.blocked(p);
                break;
            case Puppet.STUN:
                wound(p, hurt);
                if (p.state == Puppet.STUN && (!p.big() || p.flags <= 1)) launch(p, 1120);
                break;
            case Puppet.AIR:
                wound(p, hurt);
                p.hold = 0.30f;
                p.vy = Math.max(p.vy, 130);
                break;
            case Puppet.REST:
                wound(p, hurt);
                if (p.state == Puppet.REST) {
                    p.t = Math.min(p.t, p.rest - 0.34f); // 趁空连着打，他缓不过来
                    p.poise -= 1;
                    if (p.poise <= 0) crack(p);
                }
                break;
            default:
                wound(p, hurt);
        }
    }

    private void crack(Puppet p) {
        p.poise = 0;
        p.combo = 0;
        p.set(Puppet.STUN);
        lull = Math.max(lull, 0.9f);
        host.cracked(p);
    }

    private void launch(Puppet p, float v) {
        if (p.big() && p.flags > 1) return;
        p.combo = 0;
        p.set(Puppet.AIR);
        p.vy = v / (float) Math.sqrt(p.size());
        p.hold = 0;
        p.y += 6;
    }

    private void wound(Puppet p, float hurt) {
        p.hp -= hurt;
        p.flash = 1;
        host.wounded(p, hurt);
        if (p.hp > 0) return;
        if (p.flags > 1) { // 大将：拔掉一面旗，抖擞精神再来
            p.flags--;
            p.hp = Puppet.HEALTH[p.kind];
            p.poise = Puppet.POISE[p.kind];
            p.combo = 0;
            p.immune = 0.6f;
            p.set(Puppet.HURT);
            lull = 0.8f;
            host.plucked(p);
            return;
        }
        p.flags = 0;
        p.set(Puppet.DEAD);
        p.vy = 520;
        lull = Math.max(lull, 0.8f);
        host.felled(p);
    }

    private void stomp(Puppet p, Runner h) {
        p.immune = 0.5f;
        p.poise = Math.max(0, p.poise - 3);
        wound(p, 2);
        if (p.state == Puppet.DEAD || p.state == Puppet.HURT && p.big()) {
            h.toss(860);
            return;
        }
        if (p.poise <= 0 && p.state != Puppet.AIR) crack(p);
        h.toss(860);
    }

    /** 被挑在天上、够得着他的那个 */
    Puppet aloft(Runner h) {
        for (Puppet p : all) if (p.live && p.state == Puppet.AIR && Math.abs(p.x - h.x) < 190 && Math.abs(p.y - h.y) < 220) return p;
        return null;
    }

    /** 揪住天上那个一起往下砸 */
    boolean seize(Runner h) {
        Puppet p = aloft(h);
        if (p == null) return false;
        p.set(Puppet.SPIKED);
        return true;
    }

    /** 他砸到地上了：手里揪着的那个挨得最重，左近的也震翻 */
    void slammed(float x, float y, float r, boolean lotus) {
        if (!here) return;
        for (Puppet p : all) {
            if (!p.fighting()) continue;
            if (p.state == Puppet.SPIKED) {
                p.set(Puppet.DOWN);
                wound(p, 4);
            } else if (p.state != Puppet.ENTER && M.hypot(p.x - x, p.y - y) < r + 60 && p.immune <= 0) {
                p.immune = 0.4f;
                p.poise -= lotus ? 4 : 2;
                wound(p, lotus ? 3 : 1);
                if (p.state != Puppet.DEAD && p.poise <= 0) {
                    crack(p);
                    launch(p, 700);
                }
            }
        }
    }

    /** 鞭炮、绣球、窜天猴波及 */
    void smash(Puppet p, float hurt) {
        if (p == null || p.immune > 0 || !p.fighting()) return;
        p.immune = 0.4f;
        p.poise -= 3;
        wound(p, hurt);
        if (p.state != Puppet.DEAD && p.poise <= 0) {
            crack(p);
            launch(p, 800);
        }
    }

    void blast(float x, float y, float r, float hurt) {
        if (!here) return;
        for (Puppet p : all) if (p.fighting() && p.state != Puppet.ENTER && M.hypot(p.x - x, p.y + 70 - y) < r) smash(p, hurt);
    }

    // ---------------------------------------------------------------- 箭

    private void loose(Puppet p, Runner h) {
        float px = p.x - 40, py = p.y + 86 * p.size(), fly = 0.60f;
        Thing o = things.add(Thing.ARROW, px, py);
        o.vx = h.pace - (px - h.x) / fly; // 跟着他一起往右，看着就是直奔他来
        o.vy = (h.y + 62 - py) / fly;
        host.loosed(p);
    }

    /** 被斩回去的箭，直奔放箭的人 */
    void bounce(Thing o, Runner h) {
        o.step = 1;
        Puppet to = null;
        for (Puppet p : all) if (p.fighting() && (to == null || p.kind == Puppet.GONG)) to = p;
        float fly = 0.20f;
        if (to == null) {
            o.vx = h.pace + 1500;
            o.vy = 500;
            return;
        }
        o.vx = h.pace + (to.x - o.x) / fly;
        o.vy = (to.y + 70 - o.y) / fly;
        o.note = 1;
    }

    private void arrows(Runner h) {
        for (Thing o : things.all) {
            if (!o.live || o.kind != Thing.ARROW || o.step == 0) continue;
            for (Puppet p : all) {
                if (!p.fighting() || p.immune > 0 || Math.abs(p.x - o.x) > 60 || Math.abs(p.y + 70 - o.y) > 90) continue;
                o.live = false;
                p.immune = 0.2f;
                p.poise -= 2;
                wound(p, 2);
                if (p.state != Puppet.DEAD && p.poise <= 0 && p.kind != Puppet.GONG) crack(p);
                break;
            }
        }
    }

    /** 刀光已经闪了、够得着他的那个 */
    Puppet closing(Runner h) {
        for (Puppet p : all) {
            if (!p.live || p.kind == Puppet.GONG || p.move == Puppet.SLAM || p.body.done) continue;
            boolean now = p.state == Puppet.WIND && p.wind - p.t < WINDOW || p.state == Puppet.SWING && p.t < 0.05f;
            if (now && Math.abs(p.x - h.x) < 300 && Math.abs(p.y - h.y) < 230) return p;
        }
        return null;
    }

    /** 正要落到他身上、能弹的那一招 */
    Puppet threat(Runner h) {
        for (Puppet p : all) if (p.live && p.state == Puppet.WIND && p.kind != Puppet.GONG && p.wind - p.t < WINDOW * 0.75f) return p;
        return null;
    }
}
