package io.github.capsopasme.decay.game;

/** 招式的判定与在场物：练招纸偶、掷出去的影刃、斗笠、鬼面、墨莲、蚀日、纸屑 */
final class Combat {
    interface Hooks {
        /** 打中一下；kill 为真表示打散了；weight 1..3 越大越重 */
        void hit(float x, float y, boolean kill, int weight);

        /** 影刃扎进目标 */
        void pierced(float x, float y);

        /** 一枚影刃炸开 */
        void burst(float x, float y, boolean hot);

        /** 斗笠到位张开 / 飞回被接住 */
        void hatOpened(float x, float y);

        void hatCaught();

        /** 蚀日那一笔落下 */
        void cleaved();
    }

    /** 纸偶：只挨打、不还手的练招靶子 */
    static final class Dummy {
        float x, y, vx, vy, base, hover, hurt, age, phase, tilt;
        /** 血量与血条正在追的旧值，满血 {@link #HP} */
        float hp, shown;
        boolean alive, thrown;
    }

    static final int DUMMIES = 14, BLADES = 30, SHREDS = 160;
    static final float HP = 100;
    static final float[] COOLDOWN = {4f, 5f, 7f};
    static final float DEVOUR_TIME = 0.85f, LOTUS_TIME = 0.86f, CLEAVE_AT = 1.72f;
    /** 墨莲：正中心和最外缘的伤害、波前走完全程的时间 */
    private static final float LOTUS_CORE = 165, LOTUS_RIM = 24, LOTUS_SPREAD = 0.52f;
    private static final int PAPER = 0xFFF1EBDF, RED = 0xFFB8352C, INK = 0xFF1A1424, VIOLET = 0xFF9A55EE;

    final Dummy[] dummies = new Dummy[DUMMIES];
    final float[] cool = new float[3];
    float energy = 1;

    /** 一枚影刃：苦无或千本。悬停 -> 平射 -> 扎住 -> 炸开 */
    static final class Blade {
        static final int NONE = 0, HOVER = 1, FLY = 2, STUCK = 3;
        int phase;
        boolean needle;
        /** wait 是还要悬多久才发出去；fuse 是扎住后还有多久自己炸 */
        float x, y, vx, age, wait, fuse, fromX, ox, oy, tilt, spin;
        Dummy target;
    }

    final Blade[] blades = new Blade[BLADES];
    private int nextBlade;

    static final int HOME = 0, OUT = 1, DWELL = 2, BACK = 3;
    /** 斗笠：在头上 / 飞出去 / 停在远处张开绞杀 / 飞回来 */
    int hatPhase = HOME;
    float hatAge, hatX, hatY, hatOpen;
    final float[] hatPast = new float[16];
    private float hatFromX, hatFromY, hatToX, hatToY, hatTick;
    private int hatMask;
    static final float HAT_OUT = 0.26f, HAT_DWELL = 0.80f, HAT_REACH = 200;

    float devourAge = 9, devourX, devourY;
    private int devourMask;

    /** 墨莲：中心、脚下地面高度、最终半径 */
    float lotusAge = 9, lotusX, lotusY, lotusGround, lotusR = 800;
    private int lotusMask;

    /** 蚀日开始后的时间；负数表示没在放 */
    float ultAge = -1;
    private boolean cleft;

    final float[] sx = new float[SHREDS], sy = new float[SHREDS], svx = new float[SHREDS], svy = new float[SHREDS],
            srot = new float[SHREDS], slife = new float[SHREDS], ssize = new float[SHREDS];
    final int[] scol = new int[SHREDS];
    private int nextShred;

    private final Rng rng;
    private final Hooks hooks;
    private float nextSpawn;

    Combat(long seed, Hooks hooks) {
        this.hooks = hooks;
        rng = new Rng(seed * 7 + 3);
        for (int i = 0; i < DUMMIES; i++) dummies[i] = new Dummy();
        for (int i = 0; i < BLADES; i++) blades[i] = new Blade();
        nextSpawn = 950;
    }

    // ---------------------------------------------------------------- 起手

    boolean ready(int skill) {
        return cool[skill] <= 0 && !(skill == 0 && hatOut());
    }

    boolean hatOut() {
        return hatPhase != HOME;
    }

    /** 前方上下错开不多的目标，发射高度就迁就一下，仍然是平射 */
    private float level(float hx, float y, float give) {
        float best = 900, pick = y;
        for (Dummy d : dummies) {
            float dx = d.x - hx, dy = d.y + 52 - y;
            if (d.alive && dx > 20 && dx < best && Math.abs(dy) < 190) {
                best = dx;
                pick = y + M.clamp(dy, -give, give);
            }
        }
        return pick;
    }

    private Blade blade(float x, float y, boolean needle, float wait) {
        Blade b = blades[nextBlade];
        nextBlade = (nextBlade + 1) % BLADES;
        b.phase = wait > 0 ? Blade.HOVER : Blade.FLY;
        b.needle = needle;
        b.x = b.fromX = x;
        b.y = y;
        b.vx = needle ? 3000 : 2500;
        b.age = 0;
        b.wait = wait;
        b.tilt = 0;
        b.spin = rng.range(0, M.TAU);
        b.target = null;
        return b;
    }

    /** 第一段：一枚苦无，一条线 */
    void single(float hx, float hy) {
        blade(hx + 66, level(hx, hy + 104, 60), false, 0);
    }

    /** 第二段：一把千本，上下错开、前后参差地平铺出去 */
    void volley(float hx, float hy) {
        float mid = level(hx, hy + 92, 50);
        for (int i = 0; i < 9; i++) {
            blade(hx + 60 - Math.abs(i - 4) * 9, mid + (i - 4) * 15 + rng.range(-4, 4), true, 0.001f + 0.010f * ((i * 5) % 9));
        }
    }

    /** 第三段起手：苦无一枚枚在身后凝出来，悬着不动 */
    void gather(float hx, float hy, float hold) {
        for (int i = 0; i < 6; i++) {
            float a = (18 + i * 26) * M.DEG;
            Blade b = blade(0, 0, false, hold + 0.022f * ((i * 5) % 6));
            b.ox = 22 - 88 * M.sin(a);
            b.oy = 96 + 92 * M.cos(a);
            b.age = -0.030f * i;
            b.x = b.fromX = hx + b.ox;
            b.y = hy + b.oy;
        }
    }

    /** 五指一收：扎着的影刃一枚接一枚炸开 */
    void detonate() {
        int n = 0;
        for (Blade b : blades) {
            if (b.phase == Blade.STUCK) b.fuse = Math.min(b.fuse, 0.028f * n++);
        }
    }

    private void stepBlades(float dt, float hx, float hy) {
        for (Blade b : blades) {
            if (b.phase == Blade.NONE) continue;
            b.age += dt;
            b.spin += dt * (b.phase == Blade.FLY ? 26 : 3);
            if (b.phase == Blade.HOVER) {
                if (!b.needle) { // 跟着人走，微微浮沉
                    b.x = hx + b.ox;
                    b.y = hy + b.oy + 3 * M.sin(b.age * 7 + b.ox);
                }
                b.wait -= dt;
                if (b.wait <= 0) {
                    b.phase = Blade.FLY;
                    b.age = 0;
                    b.fromX = b.x;
                }
            } else if (b.phase == Blade.FLY) {
                float px = b.x;
                b.x += b.vx * dt;
                Dummy hit = null;
                for (Dummy d : dummies) {
                    if (!d.alive || Math.abs(d.y + 50 - b.y) > 66) continue;
                    if (d.x + 16 > px && d.x - 16 < b.x && (hit == null || d.x < hit.x)) hit = d;
                }
                if (hit != null) {
                    b.phase = Blade.STUCK;
                    b.target = hit;
                    b.age = 0;
                    b.fuse = 1.1f;
                    b.ox = rng.range(-9, 5);
                    b.oy = M.clamp(b.y - hit.y, 14, 92);
                    b.tilt = rng.range(-0.22f, 0.22f);
                    hooks.pierced(hit.x + b.ox, hit.y + b.oy);
                    damage(hit, b.needle ? 5 : 20, b.needle ? 0 : 1, b.needle ? 26 : 120, 0);
                } else if (b.x - b.fromX > 1500) {
                    b.phase = Blade.NONE;
                }
            } else {
                b.x = b.target.x + b.ox;
                b.y = b.target.y + b.oy;
                b.fuse -= dt;
                if (b.fuse <= 0 || !b.target.alive) {
                    b.phase = Blade.NONE;
                    hooks.burst(b.x, b.y, !b.needle);
                    float r = b.needle ? 40 : 95;
                    for (Dummy d : dummies) {
                        if (d.alive && M.hypot(d.x - b.x, d.y + 50 - b.y) < r) {
                            damage(d, b.needle ? 6 : 22, b.needle ? 0 : 2, (d.x - b.x) * 1.5f + 40, b.needle ? 0 : 150);
                        }
                    }
                }
            }
        }
    }

    /** 坠星砸地：两侧一小片都震起来 */
    void slam(float hx, float hy) {
        for (Dummy d : dummies) {
            float dx = d.x - hx;
            if (d.alive && Math.abs(dx) < 230 && Math.abs(d.y - hy) < 150) {
                damage(d, 70 - 40 * Math.abs(dx) / 230, 2, Math.signum(dx) * 260, 460);
            }
        }
    }

    void throwHat(float hx, float hy, World world) {
        hatPhase = OUT;
        hatAge = 0;
        hatMask = 0;
        hatOpen = 0;
        hatX = hatFromX = hx + 20;
        hatY = hatFromY = hy + 142;
        hatToX = hx + 640; // 人正往前跑，停稳时大约在身前四百
        float ground = world.groundBelow(hatToX, hy + 260);
        hatToY = (ground > -9999 ? ground : hy) + 96;
        for (int i = 0; i < 8; i++) {
            hatPast[i * 2] = hatX;
            hatPast[i * 2 + 1] = hatY;
        }
    }

    /** 换位：人闪到斗笠那里，原地绞杀的力道一次放尽 */
    void burstHat() {
        for (Dummy d : dummies) {
            float dx = d.x - hatX, dy = d.y + 50 - hatY, r = M.hypot(dx, dy);
            if (d.alive && r < 270) damage(d, 70 - 30 * r / 270, 3, dx * 1.6f, 380);
        }
        hatPhase = HOME;
        hatOpen = 0;
    }

    void devour(float hx, float hy) {
        devourAge = 0;
        devourMask = 0;
        devourX = hx + 40;
        devourY = hy + 104;
    }

    /** @param radius 半个屏幕宽：以人为心，前后上下都波及 */
    void lotus(float hx, float hy, float ground, float radius) {
        lotusAge = 0;
        lotusMask = 0;
        lotusX = hx;
        lotusY = hy;
        lotusGround = ground;
        lotusR = radius;
    }

    /** 冲击波此刻推到多远 */
    float lotusFront() {
        float u = M.clamp(lotusAge / LOTUS_SPREAD, 0, 1);
        return lotusR * (1 - (float) Math.pow(1 - u, 2.3));
    }

    /** 离中心 d 处吃到的伤害：中心最重，向外递减，半径之外没有 */
    float lotusDamage(float d) {
        float k = 1 - M.clamp(d / lotusR, 0, 1);
        return LOTUS_RIM + (LOTUS_CORE - LOTUS_RIM) * (float) Math.pow(k, 1.25);
    }

    void eclipse() {
        ultAge = 0;
        cleft = false;
        hatPhase = HOME; // 斗笠先回到头上，特写里不能光着
        energy = 0;
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, World world, float hx, float hy, float viewRight) {
        for (int i = 0; i < 3; i++) cool[i] -= dt;
        if (ultAge < 0) energy = Math.min(1, energy + dt * 0.05f);
        populate(world, viewRight);
        for (Dummy d : dummies) {
            if (!d.alive) continue;
            d.age += dt;
            d.hurt -= dt;
            if (d.hurt < 0.05f) d.shown = M.approach(d.shown, d.hp, 9, dt);
            d.x += d.vx * dt;
            d.vx = M.approach(d.vx, 0, 5, dt);
            d.tilt = M.approach(d.tilt, 0, 6, dt);
            float rest = d.base + d.hover + (d.hover > 0 ? 9 * M.sin(d.age * 2.2f + d.phase) : 0);
            if (d.thrown) {
                d.vy -= 1100 * dt;
                d.y += d.vy * dt;
                if (d.vy < 0 && d.y <= rest) {
                    d.thrown = false;
                    d.vy = 0;
                }
            } else {
                d.y = M.approach(d.y, rest, 8, dt);
            }
            if (d.x < hx - 950) d.alive = false;
        }
        stepBlades(dt, hx, hy);
        stepHat(dt, hx, hy);
        stepDevour(dt, hx);
        stepLotus(dt);
        if (ultAge >= 0) {
            ultAge += dt;
            if (!cleft && ultAge >= CLEAVE_AT) {
                cleft = true;
                for (Dummy d : dummies) {
                    if (d.alive && d.x > hx - 500 && d.x < hx + 1300) damage(d, 999, 3, 240, 420);
                }
                hooks.cleaved();
            }
            if (ultAge > Hero.ULT_TIME + 0.3f) ultAge = -1;
        }
        for (int i = 0; i < SHREDS; i++) {
            if (slife[i] <= 0) continue;
            slife[i] -= dt;
            svy[i] -= 420 * dt;
            svx[i] *= 1 - 1.8f * dt;
            svy[i] *= 1 - 1.2f * dt;
            sx[i] += svx[i] * dt;
            sy[i] += svy[i] * dt;
            srot[i] += dt * (6 + (i % 5) * 2);
        }
    }

    private void stepHat(float dt, float hx, float hy) {
        if (hatPhase == HOME) return;
        hatAge += dt;
        System.arraycopy(hatPast, 0, hatPast, 2, 14);
        hatPast[0] = hatX;
        hatPast[1] = hatY;
        if (hatPhase == OUT) {
            float u = Math.min(1, hatAge / HAT_OUT), e = 1 - (1 - u) * (1 - u) * (1 - u);
            hatX = M.lerp(hatFromX, hatToX, e);
            hatY = M.lerp(hatFromY, hatToY, M.smooth(0, 0.7f, u));
            slice(150);
            if (u >= 1) {
                hatPhase = DWELL;
                hatAge = hatTick = 0;
                hooks.hatOpened(hatX, hatY);
            }
        } else if (hatPhase == DWELL) {
            // 停在半空张开三重轮刃：四周的东西被吸过来，一圈圈绞
            hatOpen = M.approach(hatOpen, 1, 14, dt);
            for (Dummy d : dummies) {
                float dx = hatX - d.x;
                if (d.alive && Math.abs(dx) < 420 && Math.abs(d.y + 50 - hatY) < 220) d.vx += M.clamp(dx, -140, 140) * 26 * dt;
            }
            hatTick -= dt;
            if (hatTick <= 0) {
                hatTick = 0.10f;
                for (Dummy d : dummies) {
                    if (d.alive && M.hypot(d.x - hatX, (d.y + 50 - hatY) * 1.2f) < HAT_REACH) damage(d, 11, 1, 0, 0);
                }
            }
            if (hatAge > HAT_DWELL) {
                hatPhase = BACK;
                hatAge = 0;
                hatMask = 0;
            }
        } else {
            hatOpen = M.approach(hatOpen, 0, 9, dt);
            float tx = hx + 6, ty = hy + 142, dx = tx - hatX, dy = ty - hatY, r = M.hypot(dx, dy) + 1;
            float go = Math.min(r, (700 + 5200 * hatAge) * dt);
            hatX += dx / r * go;
            hatY += dy / r * go;
            slice(-130);
            if (r < 34) {
                hatPhase = HOME;
                hooks.hatCaught();
            }
        }
    }

    /** 飞行途中擦过的都割一次 */
    private void slice(float knock) {
        for (int i = 0; i < DUMMIES; i++) {
            Dummy d = dummies[i];
            if (d.alive && (hatMask & 1 << i) == 0 && Math.abs(d.x - hatX) < 74 && Math.abs(d.y + 48 - hatY) < 100) {
                hatMask |= 1 << i;
                damage(d, 40, 2, knock, 0);
            }
        }
    }

    private void stepDevour(float dt, float hx) {
        if (devourAge >= DEVOUR_TIME) return;
        devourAge += dt;
        float u = M.clamp(devourAge / DEVOUR_TIME, 0, 1);
        devourX = hx + 40 + 940 * (1 - (1 - u) * (1 - u));
        devourY += M.sin(devourAge * 16) * 46 * dt;
        float reach = 70 + 70 * M.smooth(0, 0.35f, u);
        for (int i = 0; i < DUMMIES; i++) {
            Dummy d = dummies[i];
            if (d.alive && (devourMask & 1 << i) == 0 && Math.abs(d.x - devourX) < reach && Math.abs(d.y + 48 - devourY) < reach + 40) {
                devourMask |= 1 << i;
                damage(d, 95, 3, 520, 260);
            }
        }
    }

    private void stepLotus(float dt) {
        if (lotusAge >= LOTUS_TIME) return;
        lotusAge += dt;
        if (lotusAge > LOTUS_SPREAD + 0.05f) return;
        float front = lotusFront();
        for (int i = 0; i < DUMMIES; i++) {
            Dummy d = dummies[i];
            if (!d.alive || (lotusMask & 1 << i) != 0) continue;
            float dx = d.x - lotusX, dy = d.y + 48 - lotusY, dist = M.hypot(dx, dy);
            if (dist > front) continue; // 波前还没到
            lotusMask |= 1 << i;
            float amount = lotusDamage(dist), k = amount / LOTUS_CORE, away = dx / (dist + 1);
            damage(d, amount, k > 0.6f ? 3 : k > 0.35f ? 2 : 1, away * (160 + 620 * k), 240 + 420 * k);
        }
    }

    private void damage(Dummy d, float amount, int weight, float knock, float lift) {
        d.hp -= amount;
        d.hurt = 0.2f;
        d.vx += knock;
        d.tilt = knock > 0 ? 0.45f : -0.45f;
        if (lift > 0) {
            d.thrown = true;
            d.vy = lift;
        }
        energy = Math.min(1, energy + (ultAge < 0 ? 0.0011f * Math.min(60, amount) : 0));
        boolean dead = d.hp <= 0;
        if (dead) {
            d.alive = false;
            burst(d.x, d.y + 50, 30);
        } else {
            burst(d.x, d.y + 56, 5);
        }
        hooks.hit(d.x, d.y + 56, dead, weight);
    }

    private void burst(float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            int k = nextShred;
            nextShred = (nextShred + 1) % SHREDS;
            float a = rng.range(0, M.TAU), s = rng.range(80, 460);
            sx[k] = x + rng.range(-12, 12);
            sy[k] = y + rng.range(-24, 24);
            svx[k] = M.cos(a) * s + 160;
            svy[k] = M.sin(a) * s + 120;
            srot[k] = rng.range(0, M.TAU);
            slife[k] = rng.range(0.45f, 1.1f);
            ssize[k] = rng.range(4, 11);
            float c = rng.next();
            scol[k] = c < 0.55f ? PAPER : c < 0.68f ? RED : c < 0.86f ? INK : VIOLET;
        }
    }

    private void populate(World world, float viewRight) {
        while (nextSpawn < viewRight + 420) {
            float ground = world.groundBelow(nextSpawn, 400);
            if (ground > -9999) {
                spawn(nextSpawn, ground, rng.next() < 0.3f ? rng.range(55, 110) : 0);
                if (rng.next() < 0.4f && world.groundBelow(nextSpawn + 105, 400) > -9999) {
                    spawn(nextSpawn + 105, world.groundBelow(nextSpawn + 105, 400), rng.next() < 0.5f ? rng.range(70, 140) : 0);
                }
            }
            nextSpawn += rng.range(380, 720);
        }
    }

    private void spawn(float x, float ground, float hover) {
        for (Dummy d : dummies) {
            if (d.alive) continue;
            d.alive = true;
            d.x = x;
            d.base = ground;
            d.hover = hover;
            d.y = ground + hover;
            d.vx = d.vy = d.hurt = d.tilt = 0;
            d.thrown = false;
            d.age = rng.range(0, 5);
            d.phase = rng.range(0, M.TAU);
            d.hp = d.shown = HP;
            return;
        }
    }

    /** 前方最近的纸偶有多远；没有返回一个很大的数 */
    float nearest(float hx, float hy) {
        float best = 100000;
        for (Dummy d : dummies) {
            if (d.alive && d.x > hx - 20 && Math.abs(d.y - hy) < 170) best = Math.min(best, d.x - hx);
        }
        return best;
    }

    /** 角色换了地方（复活）：在场的招式物全收掉 */
    void clear(float hx) {
        hatPhase = HOME;
        for (Blade b : blades) b.phase = Blade.NONE;
        devourAge = lotusAge = 9;
        ultAge = -1;
        nextSpawn = Math.max(nextSpawn, hx + 700);
    }

    void shift(float dx) {
        for (Dummy d : dummies) d.x += dx;
        for (int i = 0; i < SHREDS; i++) sx[i] += dx;
        hatX += dx;
        hatFromX += dx;
        hatToX += dx;
        for (int i = 0; i < 8; i++) hatPast[i * 2] += dx;
        for (Blade b : blades) {
            b.x += dx;
            b.fromX += dx;
        }
        devourX += dx;
        lotusX += dx;
        nextSpawn += dx;
    }
}
