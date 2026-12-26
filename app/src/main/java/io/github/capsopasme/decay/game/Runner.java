package io.github.capsopasme.decay.game;

/**
 * 跑酷里的主角：一直往右，脚下的事交给 {@link Road}。骨架、姿势、关键帧都是原来那一套，只重写了运动。
 *
 * 四个动作：跳（按住是御风）、翻云、滑铲 / 坠星、斩。斩是人化成一道墨窜到靶子跟前，斩完被弹起来，
 * 空中的翻云全部还给他——只要前面还有东西可斩，就可以一直不落地。
 */
final class Runner {
    static final int RUN = 0, JUMP = 1, FLIP = 2, GLIDE = 3, SLIDE = 4, WINDUP = 5, DIVE = 6, LAND = 7, SOFT = 8, DASH = 9,
            LUNGE = 10, SLASH = 11, VAULT = 12, RIDE = 13, REEL = 14, RISEN = 15, DEAD = 16, BRAWL = 17;

    static final float GRAVITY = 2700, JUMP_V = 985, FLIP_V = 1010, DIVE_V = -2300;
    private static final float CADENCE = 2.05f, COYOTE = 0.10f, BUFFER = 0.14f;
    /** 御风一口气能撑多久 */
    static final float GLIDE_TIME = 1.05f;
    /** 没有靶子时，斩就是往前的一段瞬影 */
    static final float DASH_IN = 0.02f, DASH_OUT = 0.095f, DASH_TIME = 0.22f, FAR = 330;
    static final float SLIDE_MIN = 0.42f, SLIDE_MOST = 0.95f;

    interface Events {
        void jumped();

        void flipped();

        void landed(float power);

        void slammed();

        void dashed();

        void arrived();

        /** 窜到了靶子跟前 */
        void struck(Thing goal);

        /** 贴着身又是一刀 */
        void clashed(Thing goal);

        void dived();

        void slid();

        void stepped();

        void vaulted();

        /** 蹦在鼓上 */
        void drummed(Road.Slab drum);

        /** 被竹梢弹起来 */
        void sprung(Road.Slab bamboo);

        /** 乘上了风 */
        void lifted();

        /** 从地底下被扔回来，站稳了 */
        void returned();
    }

    float x, y, vx, vy;
    int state = RUN;
    float t, phase;
    boolean grounded = true;
    Road.Slab feet;
    float slope;
    /** 眼下该跑多快；由 {@link Life} 每步给出 */
    float pace = 640;
    /** 一时的冲劲：下冲落地、滑坡攒出来的，慢慢泄掉 */
    float boost;
    /** 还能在空中翻几次、一共能翻几次；还能滑翔多久、一共多久 */
    int flips = 1, flipsMost = 1;
    float wind = GLIDE_TIME, windMost = GLIDE_TIME;
    /** 手指还按着：跳起来之后就是御风；下滑的那根还按着 */
    boolean holding, crouching;
    private float coyote, buffer, dashCd, jumpAge = 9;
    private boolean airDashed, high, mirror, cut;
    /** 无敌还剩多久 */
    float guard;
    /** 一刀接一刀：第几刀、用哪一招的架势 */
    int combo;

    private Thing goal;
    private float fromX, fromY, lungeTime;
    /** 斩完被弹起来多高 */
    float recoil = 640;
    private float lipX, lipY, vaultTime;
    private float homeX, homeY, riseTime;

    private float shift, lock, dip, dipV;
    final Pose pose = new Pose();
    final Rig rig = new Rig();
    private final float[] aim = new float[Pose.COUNT], slowly = new float[Pose.COUNT];

    private final Road road;
    private final Events events;

    Runner(Road road, Events events) {
        this.road = road;
        this.events = events;
    }

    void begin(float nx, float ny) {
        x = nx;
        y = ny;
        vx = pace;
        vy = 0;
        grounded = true;
        feet = road.under(x, y + 40);
        if (feet != null) y = feet.at(x);
        flipsMost = 1;
        windMost = GLIDE_TIME;
        boost = guard = shift = dip = dipV = slope = 0;
        coyote = buffer = dashCd = 0;
        holding = crouching = false;
        goal = null;
        fresh();
        set(RUN);
        Pose.run(0, 76, 0, 0, aim);
        pose.snap(aim);
        rig.solve(pose.v, x, y);
    }

    void set(int s) {
        state = s;
        t = 0;
        pose.unwind();
    }

    /** 空中的本钱还满 */
    void fresh() {
        flips = flipsMost;
        wind = windMost;
        airDashed = false;
    }

    private int rest() {
        return grounded ? RUN : JUMP;
    }

    // ---------------------------------------------------------------- 操作

    private boolean locked() {
        return state == LUNGE || state == VAULT && t < vaultTime * 0.6f || state == REEL && t < 0.12f || state == RISEN || state == RIDE || state == DEAD;
    }

    void jump() {
        if (locked()) {
            buffer = BUFFER + 0.06f;
            return;
        }
        jumpAge = 0;
        if (grounded || coyote > 0) {
            leap(JUMP_V + (state == SLIDE ? 60 : 0));
            float u = phase / M.TAU - (float) Math.floor(phase / M.TAU);
            mirror = u < 0.5f;
            set(JUMP);
            events.jumped();
        } else if (flips > 0) {
            flips--;
            high = true;
            mirror = false;
            cut = true;
            vy = FLIP_V;
            set(FLIP);
            events.flipped();
        } else {
            buffer = BUFFER;
        }
    }

    private void leap(float v) {
        // 上坡时借一点坡势；下坡不扣
        vy = v + Math.max(0, slope * vx * 0.35f);
        grounded = false;
        feet = null;
        coyote = 0;
        buffer = 0;
        high = false;
        cut = false;
        fresh();
    }

    /** 往下：地上是滑铲，空中是坠星 */
    void down() {
        if (locked()) return;
        // 刚跳起来就往下划：手指本来就是要滑铲，那一跳不算数
        if (grounded) {
            if (state != SLIDE) {
                set(SLIDE);
                events.slid();
            }
        } else if (state != DIVE && state != WINDUP) {
            set(jumpAge < 0.12f ? DIVE : WINDUP);
            if (state == DIVE) vy = DIVE_V;
            high = true;
            events.dived();
        }
    }

    /** 斩：有靶子就窜过去，没有就往前一段瞬影 */
    boolean strike(Thing target) {
        if (state == LUNGE || state == RISEN || state == RIDE || state == DEAD) return false;
        if (target != null && target.kind == Thing.FOE && target.x - x < 165 && Math.abs(target.root - y) < 120) { // 已经贴身了，不用再窜
            goal = target;
            combo = (combo + 1) % 4;
            tangle(target);
            events.clashed(target);
            return true;
        }
        if (target != null) {
            goal = target;
            fromX = x;
            fromY = y;
            float d = M.hypot(target.x - x, target.y - 60 - y);
            lungeTime = M.clamp(d / 5200, 0.045f, 0.10f);
            grounded = false;
            feet = null;
            set(LUNGE);
            guard = Math.max(guard, target.kind == Thing.FOE ? lungeTime : lungeTime + 0.12f);
            events.dashed();
            return true;
        }
        if (dashCd > 0 || !grounded && airDashed || state == VAULT) return false;
        if (!grounded) airDashed = true;
        dashCd = 0.8f; // 空斩不能当饭吃
        set(DASH);
        guard = Math.max(guard, 0.20f);
        events.dashed();
        return true;
    }

    /** 正跟人缠着，或是正朝人窜过去 */
    boolean grappling() {
        return state == BRAWL || state == LUNGE && goal != null && goal.kind == Thing.FOE;
    }

    /** 缠斗的对手；贴着他，跟他一起往右 */
    Thing rival;
    /** 一刀的架子摆多久；多快能接下一刀 */
    static final float BRAWL_TIME = 0.36f, AGAIN = 0.12f, ARM_LENGTH = 88;

    private void tangle(Thing foe) {
        rival = foe;
        Road.Slab s = foe.step == 1 ? null : road.under(x, y + 60);
        grounded = s != null && y - s.at(x) < 80;
        feet = grounded ? s : null;
        if (grounded) y = s.at(x);
        else fresh();
        vy = 0;
        high = true;
        mirror = false;
        cut = true;
        aloft = false;
        set(BRAWL);
    }

    // ---------------------------------------------------------------- 遭遇

    void hurt() {
        set(REEL);
        guard = 1.35f;
        vx = Math.min(vx, pace) * 0.62f;
        boost = 0;
        if (grounded) vy = 0;
        else vy = Math.max(vy, 260);
        combo = 0;
    }

    void die() {
        set(DEAD);
        vx = Math.min(vx, 520) * 0.8f;
        vy = 620;
        grounded = false;
        feet = null;
    }

    /** 弹起来（鼓面、炸开的鞭炮） */
    void toss(float v) {
        grounded = false;
        feet = null;
        vy = v;
        fresh();
        high = true;
        mirror = false;
        cut = true;
        set(JUMP);
        pose.snap(Pose.LEAP);
    }

    /** 掉进云海里，被从底下扔回到 (hx,hy) */
    void rise(float hx, float hy) {
        fromX = x;
        fromY = y;
        homeX = hx;
        homeY = hy;
        riseTime = M.clamp((hx - x) / (pace * 1.5f), 0.85f, 1.7f);
        guard = riseTime + 1.2f;
        boost = 0;
        fresh();
        set(RISEN);
    }

    /** 抱着手站在窜天猴上；位置由 {@link Life} 给 */
    void mount() {
        grounded = false;
        feet = null;
        guard = 9;
        set(RIDE);
    }

    void dismount(float v) {
        guard = 0.9f;
        vx = pace * 1.15f;
        toss(v);
        set(SLASH);
        combo = 3;
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, float time) {
        t += dt;
        dashCd -= dt;
        buffer -= dt;
        coyote -= dt;
        jumpAge += dt;
        guard -= dt;
        boost = M.approach(boost, 0, grounded ? 1.1f : 0.5f, dt);
        if (state == LUNGE) lunge(dt);
        else if (state == RISEN) risen(dt);
        else if (state == VAULT) climb(dt);
        else if (state == BRAWL) brawl(dt);
        else if (state != RIDE) move(dt);
        slope = M.approach(slope, grounded && feet != null ? feet.slope(x) : 0, 20, dt);
        if (stride() || state == BRAWL && grounded) {
            int beat = (int) (phase / M.PI);
            phase += dt * M.TAU * cadence();
            if ((int) (phase / M.PI) != beat) events.stepped();
            if (phase > M.TAU * 64) phase -= M.TAU * 64;
        }
        animate(dt, time);
    }

    private void lunge(float dt) {
        float u = M.clamp(t / lungeTime, 0, 1), e = u * (2 - u), px = x, py = y;
        boolean foe = goal.kind == Thing.FOE;
        float gx = foe ? goal.x - ARM_LENGTH : goal.x - 26, gy = foe ? goal.root : goal.y - 62;
        x = M.lerp(fromX, gx, e);
        y = M.lerp(fromY, gy, e);
        float g = road.ground(x, y + 90);
        if (g > y) y = g;
        vx = (x - px) / dt;
        vy = (y - py) / dt;
        if (u < 1) return;
        if (foe) {
            Thing o = goal;
            combo = (combo + 1) % 4;
            vx = pace;
            tangle(o);
            events.struck(o);
            return;
        }
        vx = pace * 1.06f + boost;
        vy = recoil;
        fresh();
        high = true;
        mirror = false;
        cut = true;
        Thing done = goal;
        goal = null;
        combo = (combo + 1) % 4;
        set(SLASH);
        events.struck(done);
        if (buffer > 0 && state == SLASH) {
            buffer = 0;
            jump();
        }
    }

    /** 缠斗：地上是边跑边斩，天上是跟他一起悬着 */
    private void brawl(float dt) {
        float px = x;
        Thing r = rival;
        boolean near = r != null && r.live && !r.done && Math.abs(r.x - ARM_LENGTH - x) < 260, up = near && r.step == 1;
        x += pace * dt;
        if (near) x = M.approach(x, r.x - ARM_LENGTH, 22, dt);
        x = Math.max(x, px);
        vx = (x - px) / dt;
        if (up && grounded) {
            grounded = false;
            feet = null;
            fresh();
        }
        if (grounded) {
            float v = vx;
            roll(px);
            vx = Math.max(v, 1);
            if (state != BRAWL) {
                vx = pace;
                return;
            }
        } else {
            if (up) {
                float to = M.approach(y, r.root, 20, dt);
                vy = (to - y) / dt;
                y = to;
            } else {
                vy = Math.max(-500, vy - GRAVITY * 0.4f * dt);
                y += vy * dt;
            }
            Road.Slab s = road.under(x, y + 40);
            if (s == null || s.at(x) < y) for (int i = 0; i < road.size; i++) { // 山地是实心的，窜得再急也不能陷进去
                Road.Slab q = road.get(i);
                if (q.solid() && q.x0 + 70 < x && q.x1 > x && q.at(x) > y) s = q;
            }
            if (s != null && y <= s.at(x)) {
                y = s.at(x);
                grounded = true;
                feet = s;
                vy = 0;
            }
        }
        if (t < BRAWL_TIME) return;
        vx = pace;
        if (!grounded) {
            vy = up ? 420 : 160;
            high = cut = true;
            fresh();
        }
        set(rest());
    }

    private void risen(float dt) {
        float u = M.clamp(t / riseTime, 0, 1), top = Math.max(homeY, fromY) + 430;
        float px = x, py = y;
        x = M.lerp(fromX, homeX, u);
        // 从底下直窜上去，到顶上一翻，再落回地上
        float peak = 0.60f;
        y = u < peak ? M.lerp(fromY, top, 1 - (1 - u / peak) * (1 - u / peak)) : M.lerp(top, homeY, (u - peak) * (u - peak) / ((1 - peak) * (1 - peak)));
        vx = (x - px) / dt;
        vy = (y - py) / dt;
        if (u >= 1) {
            vx = pace;
            vy = 0;
            y = homeY + 1;
            grounded = false;
            set(JUMP);
            events.returned();
        }
    }

    private void climb(float dt) {
        float u = M.clamp(t / vaultTime, 0, 1);
        float reach = M.smooth(0, 0.42f, u), over = M.smooth(0.36f, 1, u);
        x = M.lerp(fromX, lipX - 8, 1 - (1 - reach) * (1 - reach)) + 110 * over;
        y = M.lerp(fromY, lipY - 6, reach) + 34 * M.sin(M.PI * M.clamp((u - 0.42f) / 0.58f, 0, 1)) + 6 * over;
        if (u >= 1) {
            Road.Slab s = road.under(x, lipY + 80);
            y = s != null ? s.at(x) : lipY;
            feet = s;
            grounded = s != null;
            vx = pace;
            vy = 0;
            phase = 0;
            dipV = 260;
            fresh();
            set(rest());
            events.vaulted();
        }
    }

    private void move(float dt) {
        float down = M.clamp(-slope, -0.5f, 0.7f);
        float go = pace * (1 + (down > 0 ? 0.42f : 0.26f) * down) + boost, ease = grounded ? 4 : 1.6f;
        switch (state) {
            case DASH:
                if (t < DASH_IN) go = vx * 0.4f;
                else if (t < DASH_OUT) go = Math.max(FAR / (DASH_OUT - DASH_IN), vx);
                else if (t - dt < DASH_OUT) {
                    vx = pace * 1.25f;
                    events.arrived();
                }
                ease = t < DASH_OUT ? 90 : 5;
                if (t < DASH_OUT + 0.05f && !grounded) vy = 0;
                if (t > DASH_TIME) set(rest());
                break;
            case SLIDE:
                go *= 1.16f + 0.5f * M.clamp(-slope * 1.6f, 0, 0.6f);
                ease = 6;
                if (slope < -0.10f) boost = Math.min(320, boost + 420 * dt);
                if (t > SLIDE_MIN && !(crouching && t < SLIDE_MOST) && slope > -0.16f) set(rest());
                break;
            case LAND:
                if (t > 0.10f) {
                    set(grounded ? SLIDE : JUMP); // 砸到地上顺势就滑出去
                    if (grounded) events.slid();
                }
                break;
            case SOFT:
                if (t > 0.16f) set(rest());
                break;
            case WINDUP:
                vy = M.approach(vy, 60, 30, dt);
                if (t > 0.06f) {
                    set(DIVE);
                    vy = DIVE_V;
                }
                break;
            case FLIP:
                if (t > Hero.FLIP_TIME) set(JUMP);
                break;
            case JUMP:
                if (holding && t > 0.12f && vy < 30 && wind > 0.05f) set(GLIDE);
                break;
            case GLIDE:
                if (aloft && road.windy(x, y) != null) break;
                wind -= dt;
                if (vy < 200) aloft = false;
                if (!aloft && !holding || wind <= 0) set(JUMP);
                break;
            case SLASH:
                if (t > 0.30f) set(rest());
                else if (holding && t > 0.2f && vy < 0) set(JUMP);
                break;
            case REEL:
                go *= 0.72f;
                if (t > 0.34f) set(rest());
                break;
            case DEAD:
                go = grounded ? 0 : vx;
                ease = 3;
                break;
            default:
                break;
        }
        vx = M.approach(vx, go, ease, dt);
        // 跳得早松手，就跳得矮
        if (!cut && !holding && state == JUMP && vy > 420 && t > 0.06f) {
            vy *= 0.78f;
            cut = true;
        }
        float px = x, py = y;
        x += vx * dt;
        if (grounded) roll(px);
        else fly(px, py, dt);
        if (buffer > 0 && grounded && !locked()) {
            buffer = 0;
            jump();
        }
    }

    /** 脚踩着地：顺着地形走；坡顶突然往下拐、或者到了断口，就飞出去 */
    private void roll(float px) {
        float was = feet.slope(px) * vx;
        if (x > feet.x1) {
            Road.Slab n = road.under(x, y + 46);
            if (n == null || n.at(x) < y - 40) {
                y = feet.at(feet.x1);
                takeoff(was);
                return;
            }
            feet = n;
        }
        float g = feet.at(x), now = feet.slope(x) * vx;
        if (!crouching && state != REEL && state != DEAD && state != SLIDE && road.windy(x, g + 20) != null) { // 跑进风口，脚就离了地
            y = g + 4;
            takeoff(420);
            return;
        }
        if (was > 170 && was - now > 5200 * (x - px) / vx) { // 冲上坡顶
            y = g + 2;
            takeoff(was);
            return;
        }
        y = g;
        vy = 0;
    }

    private void takeoff(float v) {
        grounded = false;
        feet = null;
        vy = M.clamp(v, -400, 1100);
        coyote = COYOTE;
        cut = true;
        high = v > 300;
        fresh();
        if (state != DASH && state != REEL && state != DEAD) set(JUMP);
    }

    private void fly(float px, float py, float dt) {
        boolean still = state == DASH && t < DASH_OUT + 0.05f || state == WINDUP;
        if (!still) {
            float k = state == SLASH && t < 0.20f ? 0.55f : Math.abs(vy) < 150 && state != DIVE ? 0.62f : vy < 0 ? 1.12f : 1; // 顶点稍作滞空，落得比升得利落
            if (state == DIVE && vy > -600) set(JUMP); // 半路上被什么弹了起来，坠星就算断了
            if (state != DIVE) vy -= GRAVITY * k * dt;
            if (state == GLIDE && vy < -120) vy = M.approach(vy, -120, 14, dt);
            vy = Math.max(vy, -2300);
        }
        y += vy * dt;
        if (gusty(dt)) return;
        // 落地
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            if (s.x0 > x) break;
            if (s.x1 < x) continue;
            float g = s.at(x), before = s.at(Math.max(px, s.x0));
            if (y > g) continue;
            if (px >= s.x0 && py >= before - 8 && vy <= s.slope(x) * vx + 40 || s.solid() && g - y < 46) {
                land(s, g);
                return;
            }
            if (s.solid() && px > s.x0 + 70) { // 已经在这片山地上头了却陷了下去（窜得太急），托回地面
                land(s, g);
                return;
            }
            if (s.solid()) { // 一头撞在崖壁上：够得着崖沿就翻上去，够不着就贴着往下掉
                if (g - y < 215 && state != DEAD) {
                    vault(s);
                } else {
                    x = s.x0 - 14;
                    vx = 0;
                }
                return;
            }
        }
    }

    /** 在风口里：被一路托上去，按住就张开大氅乘得更猛 */
    private boolean gusty(float dt) {
        if (state == DIVE || state == WINDUP || state == DASH || state == DEAD || crouching) return false;
        Road.Gust g = road.windy(x, y);
        if (g == null) {
            if (vy < 200) aloft = false;
            return false;
        }
        if (!aloft) events.lifted();
        aloft = true;
        fresh();
        high = cut = true;
        vy = M.approach(vy, holding ? 1260 : 1020, 9, dt);
        if (state != GLIDE && (state != SLASH || t > 0.2f) && (state != FLIP || t > Hero.FLIP_TIME * 0.8f) && state != REEL) set(GLIDE);
        return vy > 0;
    }

    /** 正乘着风 */
    boolean aloft;

    private void vault(Road.Slab s) {
        lipX = s.x0;
        lipY = s.at(s.x0);
        fromX = Math.min(x, s.x0 - 20);
        fromY = y;
        vaultTime = 0.34f;
        guard = Math.max(guard, vaultTime + 0.1f);
        set(VAULT);
    }

    private void land(Road.Slab s, float g) {
        float hit = -vy;
        y = g;
        if (s.kind == Road.DRUM && state != DEAD) { // 鼓面：弹得老高
            s.pressV = -340;
            boolean dive = state == DIVE;
            toss(dive ? 1620 : 1380);
            events.drummed(s);
            return;
        }
        if (s.kind == Road.BAMBOO && state != DEAD) { // 韧竹：压弯了，再弹出去
            s.pressV = -900;
            toss(state == DIVE ? 1560 : 1290);
            events.sprung(s);
            return;
        }
        if (s.kind != Road.HILL && s.kind != Road.BRIDGE) s.pressV = -M.clamp(hit * 0.12f, 20, 160);
        grounded = true;
        feet = s;
        float fall = s.slope(x);
        if (hit > 300 && fall < -0.10f) boost = Math.min(320, boost + hit * 0.16f); // 落在下坡上，把下落的劲换成往前的劲
        vy = 0;
        aloft = false;
        fresh();
        phase = mirror ? M.PI : 0;
        if (state == DIVE) {
            set(LAND);
            boost = Math.max(boost, 150);
            events.slammed();
        } else if (state == DEAD) {
            t = Math.max(t, 0.01f);
        } else if (state != DASH && state != REEL) {
            set(SOFT);
            dipV = 620 * M.clamp(hit / 1100, 0.25f, 1.4f);
            events.landed(M.clamp(hit / 1300, 0.1f, 1));
        }
        mirror = false;
        high = false;
    }

    // ---------------------------------------------------------------- 身子占多大地方

    float tall() {
        return state == SLIDE || state == LAND ? M.lerp(112, 46, M.smooth(0, 0.05f, state == LAND ? 1 : t)) : 112;
    }

    boolean immune() {
        return guard > 0 || state == DASH && t < 0.19f || state == LUNGE || state == VAULT || state == RISEN || state == RIDE || state == DEAD;
    }

    // ---------------------------------------------------------------- 动作

    boolean stride() {
        return grounded && (state == RUN || state == SOFT);
    }

    private float cadence() {
        return CADENCE * M.clamp(vx / Hero.SPEED, 0.70f, 1.32f);
    }

    private void walk(float[] out) {
        float pace = vx / Rig.S / cadence();
        Pose.run(phase, Math.min(92, pace * Pose.DUTY), dip, slope, out);
    }

    private static void blend(float[] a, float[] b, float k, float[] out) {
        for (int i = 0; i < Pose.COUNT; i++) out[i] = M.lerp(a[i], b[i], k);
    }

    /** 抱着胳膊、负着风站定：骑在窜天猴上也不肯失了体面 */
    static final float[] FOLDED = Pose.of(-4, -5, 14, 8, -1, 34, -6, 112, 26, -8, 118, 13, 6, 12, 4, -14, 7, 12, 4);

    private void animate(float dt, float time) {
        float omega = 16, spin = 14;
        boolean stride = stride();
        dipV += (-1500 * dip - 62 * dipV) * dt;
        dip = Math.max(0, dip + dipV * dt);
        switch (state) {
            case RUN:
            case SOFT:
                walk(aim);
                if (state == SOFT) {
                    float k = 1 - M.smooth(0, 0.16f, t);
                    aim[Pose.N_SA] += 14 * k;
                    aim[Pose.F_SA] += 14 * k;
                }
                break;
            case JUMP:
                if (high) {
                    blend(Pose.DESCEND, Pose.REACH, M.smooth(-600, -1300, vy), aim);
                    omega = 13;
                } else {
                    blend(Pose.LEAP_PUSH, Pose.LEAP, M.smooth(0.03f, 0.16f, t), aim);
                    float k = M.smooth(120, -560, vy);
                    for (int i = 0; i < Pose.COUNT; i++) aim[i] = M.lerp(aim[i], Pose.LEAP_FALL[i], k);
                    omega = t < 0.12f ? 30 : 15;
                }
                if (mirror) Pose.swapLegs(aim);
                break;
            case FLIP:
                Hero.FLIP_CLIP.sample(t, aim);
                omega = 30;
                spin = 70;
                break;
            case GLIDE:
                System.arraycopy(Pose.GLIDE, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = 2 * M.sin(time * 1.4f);
                aim[Pose.YAW] = 8;
                omega = 11;
                break;
            case WINDUP:
                System.arraycopy(Pose.WINDUP, 0, aim, 0, Pose.COUNT);
                aim[Pose.PITCH] = -8;
                omega = 34;
                break;
            case DIVE:
                Hero.DIVE_CLIP.sample(t, aim);
                aim[Pose.PITCH] = 6;
                omega = 36;
                spin = 26;
                break;
            case LAND:
                Hero.SLAM_CLIP.sample(t, aim);
                omega = 42;
                break;
            case DASH:
                Hero.DASH_CLIP.sample(t, aim);
                omega = 52;
                break;
            case LUNGE:
                System.arraycopy(Pose.DASH, 0, aim, 0, Pose.COUNT);
                omega = 60;
                break;
            case SLASH:
                Hero.MELEE_CLIP[combo].sample(t + Hero.MELEE_HIT[combo] - 0.01f, aim);
                blend(aim, Pose.DESCEND, M.smooth(0.17f, 0.30f, t), aim);
                if (combo == 3) aim[Pose.YAW] = 360 * M.smooth(-0.02f, 0.20f, t);
                omega = 60;
                spin = 80;
                break;
            case BRAWL: {
                Hero.MELEE_CLIP[combo].sample(t + Hero.MELEE_HIT[combo] - 0.03f, aim);
                if (combo == 3) aim[Pose.YAW] = 360 * M.smooth(-0.02f, 0.22f, t);
                if (grounded) { // 上身出刀，脚下照跑
                    walk(slowly);
                    float k = 0.85f;
                    for (int i = Pose.N_HIP; i <= Pose.F_FOOT; i++) aim[i] = M.lerp(aim[i], slowly[i], k);
                    aim[Pose.PY] = M.lerp(aim[Pose.PY], slowly[Pose.PY], k);
                } else blend(aim, Pose.DESCEND, M.smooth(0.20f, 0.36f, t), aim);
                omega = 58;
                spin = 80;
                break;
            }
            case SLIDE:
                Hero.SLIDE_CLIP.sample(t, aim);
                aim[Pose.F_SH] += 5 * M.sin(t * 60);
                aim[Pose.PY] += 1.2f * M.sin(t * 74);
                omega = t < 0.14f ? 54 : 30;
                break;
            case VAULT:
                Hero.VAULT_CLIP.sample(M.clamp(t / vaultTime, 0, 1), aim);
                omega = 38;
                spin = 80;
                break;
            case RIDE:
                System.arraycopy(FOLDED, 0, aim, 0, Pose.COUNT);
                aim[Pose.PY] += 1.2f * M.sin(time * 31);
                omega = 22;
                break;
            case REEL:
                System.arraycopy(Pose.FLINCH, 0, aim, 0, Pose.COUNT);
                omega = t < 0.08f ? 60 : 22;
                break;
            case RISEN: {
                float u = t / riseTime;
                if (u < 0.5f) blend(Pose.ULT_RISE, Pose.DESCEND, u * 2, aim);
                else {
                    Hero.FLIP_CLIP.sample((u - 0.5f) * 1.5f, aim);
                    spin = 60;
                }
                omega = 20;
                break;
            }
            case DEAD:
                blend(Pose.FLUNG, Pose.LYING, grounded ? M.smooth(0, 0.2f, t) : 0, aim);
                aim[Pose.PITCH] = grounded ? -88 : -46 - 60 * M.smooth(0, 0.6f, t);
                omega = 26;
                spin = 16;
                break;
            default:
                break;
        }
        pose.follow(aim, omega, spin, dt);
        lock = stride ? Math.min(1, lock + dt / 0.11f) : 0;
        pose.lockLegs(aim, lock * lock);
        rig.solve(pose.v, x, y);
        settle(dt);
        if (state == VAULT) plant();
    }

    /** 着地时让最低的那只脚踩在地上 */
    private void settle(float dt) {
        float want = 0;
        if (grounded) {
            float s = Rig.S;
            float low = Math.min(Math.min(rig.y(Rig.AN_N), rig.y(Rig.AN_F)) - 14 * s, Math.min(rig.y(Rig.TOE_N), rig.y(Rig.TOE_F)) - 7 * s);
            if (state == DEAD || state == REEL) for (int i = 0; i < Rig.COUNT; i++) low = Math.min(low, rig.y(i) - 8 * s);
            if (state == SLIDE || state == LAND) low = Math.min(low, Math.min(Math.min(rig.y(Rig.KN_F), rig.y(Rig.KN_N)) - 9 * s, rig.y(Rig.PELVIS) - 16 * s));
            want = (y - low) * (1 - lock);
        }
        shift = M.approach(shift, want, grounded ? 38 : 10, dt);
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3 + 1] += shift;
    }

    private void plant() {
        float u = t / vaultTime, k = M.smooth(0.30f, 0.42f, u) * M.smooth(0.62f, 0.52f, u);
        if (k <= 0) return;
        float dx = (lipX + 12 - rig.x(Rig.HAND_N)) * k, dy = (lipY + 5 - rig.y(Rig.HAND_N)) * k;
        for (int i = 0; i < Rig.COUNT; i++) {
            rig.p[i * 3] += dx;
            rig.p[i * 3 + 1] += dy;
        }
    }

    void shift(float dx) {
        x += dx;
        fromX += dx;
        lipX += dx;
        homeX += dx;
        for (int i = 0; i < Rig.COUNT; i++) rig.p[i * 3] += dx;
    }
}
