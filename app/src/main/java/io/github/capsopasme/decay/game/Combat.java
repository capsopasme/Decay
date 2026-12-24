package io.github.capsopasme.decay.game;

/** 招式的判定与在场物：练招纸偶、飞出去的斗笠、鬼面、墨莲、蚀日、纸屑 */
final class Combat {
    interface Hooks {
        /** 打中一下；kill 为真表示打散了；weight 1..3 越大越重 */
        void hit(float x, float y, boolean kill, int weight);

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

    static final int DUMMIES = 14, SLASHES = 6, SHREDS = 160;
    static final float HP = 100;
    static final float[] COOLDOWN = {3.5f, 5f, 7f};
    static final float HAT_TIME = 0.95f, DEVOUR_TIME = 0.85f, LOTUS_TIME = 0.86f, CLEAVE_AT = 1.72f;
    /** 墨莲：正中心和最外缘的伤害、波前走完全程的时间 */
    private static final float LOTUS_CORE = 165, LOTUS_RIM = 24, LOTUS_SPREAD = 0.52f;
    private static final int PAPER = 0xFFF1EBDF, RED = 0xFFB8352C, INK = 0xFF1A1424, VIOLET = 0xFF9A55EE;

    final Dummy[] dummies = new Dummy[DUMMIES];
    final float[] cool = new float[3];
    float energy = 1;

    final float[] slashAge = new float[SLASHES];
    final int[] slashKind = new int[SLASHES];
    private int nextSlash;

    boolean hatOut;
    float hatAge, hatX, hatY;
    final float[] hatPast = new float[8];
    private int hatMask;
    private boolean hatBack;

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
        java.util.Arrays.fill(slashAge, 9);
        nextSpawn = 950;
    }

    // ---------------------------------------------------------------- 起手

    boolean ready(int skill) {
        return cool[skill] <= 0 && !(skill == 0 && hatOut);
    }

    void slash(int kind) {
        slashKind[nextSlash] = kind;
        slashAge[nextSlash] = 0;
        nextSlash = (nextSlash + 1) % SLASHES;
    }

    /** 普攻出刃：判定一次 */
    void cut(int combo, float hx, float hy) {
        slash(combo);
        for (Dummy d : dummies) {
            if (!d.alive) continue;
            float dx = d.x - hx, dy = d.y + 48 - (hy + 84);
            boolean in = combo == 2 ? M.hypot(dx - 20, dy) < 225 : dx > -70 && dx < 240 && dy > -130 && dy < 140;
            if (in) damage(d, combo == 2 ? 55 : 32, combo == 2 ? 2 : 1, combo == 2 ? 420 : 190, combo == 1 ? 330 : 0);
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

    void throwHat(float hx, float hy) {
        hatOut = true;
        hatAge = 0;
        hatMask = 0;
        hatBack = false;
        hatX = hx;
        hatY = hy + 142;
        for (int i = 0; i < 4; i++) {
            hatPast[i * 2] = hatX;
            hatPast[i * 2 + 1] = hatY;
        }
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
        energy = 0;
    }

    // ---------------------------------------------------------------- 更新

    void step(float dt, World world, float hx, float hy, float viewRight) {
        for (int i = 0; i < 3; i++) cool[i] -= dt;
        if (ultAge < 0) energy = Math.min(1, energy + dt * 0.05f);
        for (int i = 0; i < SLASHES; i++) slashAge[i] += dt;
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
        if (!hatOut) return;
        hatAge += dt;
        float u = hatAge / HAT_TIME;
        if (u >= 1) {
            hatOut = false;
            return;
        }
        System.arraycopy(hatPast, 0, hatPast, 2, 6);
        hatPast[0] = hatX;
        hatPast[1] = hatY;
        // 相对角色飞出去再兜回来：跑得再快也接得住
        float out = (float) Math.pow(Math.max(0, M.sin(M.PI * u)), 0.62);
        hatX = hx + 14 + 520 * out;
        // 出手后立刻压到胸口高度，近处的也削得到；收手时再抬回头顶
        float drop = M.smooth(0, 0.16f, u) - M.smooth(0.84f, 1, u);
        hatY = hy + 142 - 74 * drop + 26 * M.sin(M.TAU * u);
        if (!hatBack && u > 0.5f) {
            hatBack = true;
            hatMask = 0; // 回程可以再割一次
        }
        for (int i = 0; i < DUMMIES; i++) {
            Dummy d = dummies[i];
            if (d.alive && (hatMask & 1 << i) == 0 && Math.abs(d.x - hatX) < 62 && Math.abs(d.y + 48 - hatY) < 95) {
                hatMask |= 1 << i;
                damage(d, 45, 1, hatBack ? -120 : 160, 0);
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
        energy = Math.min(1, energy + (ultAge < 0 ? 0.06f : 0));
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
        hatOut = false;
        devourAge = lotusAge = 9;
        ultAge = -1;
        java.util.Arrays.fill(slashAge, 9);
        nextSpawn = Math.max(nextSpawn, hx + 700);
    }

    void shift(float dx) {
        for (Dummy d : dummies) d.x += dx;
        for (int i = 0; i < SHREDS; i++) sx[i] += dx;
        hatX += dx;
        for (int i = 0; i < 4; i++) hatPast[i * 2] += dx;
        devourX += dx;
        lotusX += dx;
        nextSpawn += dx;
    }
}
