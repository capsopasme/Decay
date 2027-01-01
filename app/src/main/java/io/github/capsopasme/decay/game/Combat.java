package io.github.capsopasme.decay.game;

/** 招式的判定与在场物：小怪、掷出去的影刃、斗笠、鬼面、墨莲、蚀日、碎屑。坐标都是推演坐标，转身时一起镜像 */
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

        /** 蚀日：时间重新流动，断了的东西这才断开 */
        void cleaved();

        /**
         * 有一记打到了主角身上，分量见 {@link Strike}。
         *
         * @return {@link #MISS} 不算数（无敌、闪避中），{@link #HURT} 伤到了，{@link #BLOCKED} 挡住，{@link #PARRIED} 借势弹开，{@link #SMASHED} 挡是挡了、体力被打空
         */
        int wounded(float x, float y, Strike s);

        /** 踩着怒菇的伞弹起来 */
        void bounced(float x, float y);

        /** 怒菇落地，孢子喷开 */
        void spored(float x, float y);

        /** 趁势反击的那一下打中了 */
        void riposted(float x, float y);

        /** 打在 BOSS 身上；away 是把它往哪边推（真实方向），返回实际掉了多少血 */
        float carved(float amount, boolean head, float x, float y, float away, int weight);
    }

    static final int MISS = 0, HURT = 1, BLOCKED = 2, PARRIED = 3, SMASHED = 4;
    /** 上一次碰到主角的结果 */
    int touched;

    static final int FOES = 14, BLADES = 30, SHREDS = 200, SPORES = 4;
    static final float[] COOLDOWN = {4f, 5f, 7f};
    static final float DEVOUR_TIME = 0.85f, LOTUS_TIME = 0.86f;
    /** 墨莲：正中心和最外缘的伤害、波前走完全程的时间 */
    private static final float LOTUS_CORE = 165, LOTUS_RIM = 24, LOTUS_SPREAD = 0.52f;
    /** 三种小怪崩出来的碎屑颜色 */
    /** 打在对面身上崩出来的屑换一套颜色（芥子掉的是玻璃珠子的屑，不是「晦」的暗红壳） */
    int[] glass;
    /** 这会儿影刃扎不扎得进他身上；扎不进就弹开 */
    boolean deflect = true;
    private static final int[][] CHIPS = {{0xFFF0E4CC, 0xFF7C4C9C, 0xFFC9A878, 0xFF50306E},
            {0xFFE8FBFF, 0xFF8ED4E4, 0xFF4A9CC0, 0xFFC4F0F4}, {0xFF9CD08C, 0xFF4E9A68, 0xFFDCE8B0, 0xFF2C5A40},
            {0xFFE83850, 0xFF6A1428, 0xFFFFB8B4, 0xFF2A0A14}};

    final Foe[] foes = new Foe[FOES];
    /** 怒菇留下的孢子团 */
    final float[] sporeX = new float[SPORES], sporeY = new float[SPORES], sporeAge = {9, 9, 9, 9};
    static final float SPORE_TIME = 1.5f;
    private int nextSpore;
    final float[] cool = new float[3];
    float energy = 1;

    /** 一枚影刃：苦无或千本。悬停 -> 平射 -> 扎住 -> 炸开；扎不进去的弹开 */
    static final class Blade {
        static final int NONE = 0, HOVER = 1, FLY = 2, STUCK = 3, BOUNCE = 4;
        int phase;
        boolean needle;
        /** wait 是还要悬多久才发出去；fuse 是扎住后还有多久自己炸 */
        float x, y, vx, age, wait, fuse, fromX, ox, oy, tilt, spin;
        Foe target;
    }

    final Blade[] blades = new Blade[BLADES];
    private int nextBlade;

    static final int HOME = 0, OUT = 1, DWELL = 2, BACK = 3;
    /** 斗笠：在头上 / 飞出去 / 停在远处张开绞杀 / 飞回来 */
    int hatPhase = HOME;
    float hatAge, hatX, hatY, hatOpen;
    final float[] hatPast = new float[16];
    private float hatFromX, hatFromY, hatToX, hatToY, hatTick;
    private Foe hatLock;
    private boolean hatLocked;
    private int hatMask;
    static final float HAT_OUT = 0.26f, HAT_DWELL = 0.80f, HAT_REACH = 200;

    float devourAge = 9, devourX, devourY, devourAng;
    /** 从哪儿扑出去、扑向哪儿（支持 2D 智能锁定与实时追踪） */
    private float devourFrom, devourFromY, devourToX, devourToY, devourFar;
    private Foe devourLock;
    private boolean devourLocked;
    private int devourMask;

    /** 墨莲：中心、脚下地面高度、最终半径 */
    float lotusAge = 9, lotusX, lotusY, lotusGround, lotusR = 800;
    private int lotusMask;

    /** 蚀日开始后的时间；负数表示没在放 */
    float ultAge = -1;
    private boolean cleft, severed;

    final float[] sx = new float[SHREDS], sy = new float[SHREDS], svx = new float[SHREDS], svy = new float[SHREDS],
            srot = new float[SHREDS], slife = new float[SHREDS], ssize = new float[SHREDS];
    final int[] scol = new int[SHREDS];
    private int nextShred;

    private final Rng rng;
    private final Hooks hooks;

    Combat(long seed, Hooks hooks) {
        this.hooks = hooks;
        rng = new Rng(seed * 7 + 3);
        for (int i = 0; i < FOES; i++) foes[i] = new Foe();
        for (int i = 0; i < 2; i++) { // 最后两格留给「晦」：胸口和头
            Foe d = foes[FOES - 2 + i];
            d.kind = Foe.CORE;
            d.head = i == 1;
            d.rx = d.head ? 44 : 78;
            d.ry = d.head ? 58 : 196;
            d.core = Boss.CHEST;
            d.max = 1;
        }
        for (int i = 0; i < BLADES; i++) blades[i] = new Blade();
    }

    /** 出手点按体型缩放 */
    private static final float U = Rig.S / 0.84f;

    /** BOSS 站到了哪儿、打不打得着 */
    void face(Nemesis n, int side) {
        n.bodies(foes[FOES - 2], foes[FOES - 1], side);
        quiet = n.present();
        if (!quiet) foes[FOES - 2].alive = foes[FOES - 1].alive = false;
    }

    /** 蚀顶的主人在场，别的小东西都不敢靠近 */
    private boolean quiet;

    void hush() {
        for (Foe d : foes) {
            if (d.kind == Foe.CORE || !d.alive) continue;
            d.alive = false;
            d.gone = 0;
        }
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
        for (Foe d : foes) {
            float dx = d.x - hx, dy = d.y + d.mid() - y;
            if (d.kind != Foe.CORE && d.alive && dx > 20 && dx < best && Math.abs(dy) < 190) {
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
        blade(hx + 66 * U, level(hx, hy + 104 * U, 60), false, 0);
    }

    /** 第二段：一把千本，上下错开、前后参差地平铺出去 */
    void volley(float hx, float hy) {
        float mid = level(hx, hy + 92 * U, 50);
        for (int i = 0; i < 9; i++) {
            blade(hx + 60 * U - Math.abs(i - 4) * 9, mid + (i - 4) * 15 + rng.range(-4, 4), true, 0.001f + 0.010f * ((i * 5) % 9));
        }
    }

    /** 第三段起手：苦无一枚枚在身后凝出来，悬着不动 */
    void gather(float hx, float hy, float hold) {
        for (int i = 0; i < 6; i++) {
            float a = (18 + i * 26) * M.DEG;
            Blade b = blade(0, 0, false, hold + 0.022f * ((i * 5) % 6));
            b.ox = (22 - 88 * M.sin(a)) * U;
            b.oy = (96 + 92 * M.cos(a)) * U;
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

    private void stepBlades(float dt, World world, float hx, float hy) {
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
                float lo = Math.min(px, b.x), hi = Math.max(px, b.x), way = Math.signum(b.vx);
                Foe hit = null;
                for (Foe d : foes) {
                    if (!d.alive || Math.abs(d.y + d.mid() - b.y) > d.ry) continue;
                    if (d.x + d.rx > lo && d.x - d.rx < hi && (hit == null || (d.x - hit.x) * way < 0)) hit = d;
                }
                if (hit != null && hit.kind == Foe.CORE && glass != null && deflect) { // 扎不进去：在珠子壳上磕一下，打着转弹开
                    b.phase = Blade.BOUNCE;
                    b.fuse = 0.42f;
                    b.x = hit.x + (rng.range(0, 16) - hit.rx * 0.8f) * way;
                    b.vx = -way * rng.range(140, 420);
                    b.oy = rng.range(180, 560);
                    b.ox = rng.range(14, 26) * (rng.next() < 0.5f ? 1 : -1);
                    damage(hit, b.needle ? 12 : 46, b.needle ? 0 : 1, (b.needle ? 26 : 120) * way, 0);
                } else if (hit != null) {
                    b.phase = Blade.STUCK;
                    b.target = hit;
                    b.age = 0;
                    b.fuse = 1.1f;
                    b.ox = hit.kind == Foe.CORE ? (rng.range(0, 40) - hit.rx) * way : rng.range(-9, 5) * way;
                    b.oy = hit.kind == Foe.CORE ? b.y - hit.y : M.clamp(b.y - hit.y, 14, 100);
                    b.tilt = rng.range(-0.22f, 0.22f);
                    hooks.pierced(hit.x + b.ox, hit.y + b.oy);
                    damage(hit, b.needle ? 6 : 26, b.needle ? 0 : 1, (b.needle ? 26 : 120) * way, 0);
                } else if (Math.abs(b.x - b.fromX) > 1500) {
                    b.phase = Blade.NONE;
                } else if (world.solid(b.x, b.y) != null) { // 钉在石壁上，溅一点火星
                    b.phase = Blade.NONE;
                    hooks.burst(b.x - way * 14, b.y, false);
                }
            } else if (b.phase == Blade.BOUNCE) {
                b.oy -= 1900 * dt;
                b.x += b.vx * dt;
                b.y += b.oy * dt;
                b.tilt += b.ox * dt;
                if ((b.fuse -= dt) <= 0) b.phase = Blade.NONE;
            } else {
                b.x = b.target.x + b.ox;
                b.y = b.target.y + b.oy;
                b.fuse -= dt;
                if (b.fuse <= 0 || !b.target.alive) {
                    b.phase = Blade.NONE;
                    hooks.burst(b.x, b.y, !b.needle);
                    float r = b.needle ? 40 : 95;
                    for (Foe d : foes) {
                        if (d.alive && (d.kind == Foe.CORE ? d == b.target : d.gap(b.x, b.y) < r)) {
                            damage(d, b.needle ? 6 : 20, b.needle ? 0 : 2, (d.x - b.x) * 1.5f + 40, b.needle ? 0 : 150);
                        }
                    }
                }
            }
        }
    }

    /** 坠星砸地：两侧一小片都震起来 */
    void slam(float hx, float hy) {
        for (Foe d : foes) {
            float dx = d.x - hx;
            if (d.alive && Math.abs(dx) < 230 && Math.abs(d.y - hy) < 150) {
                damage(d, 70 - 40 * Math.abs(dx) / 230, 2, Math.signum(dx) * 260, 460);
            }
        }
    }

    /** @param run 人此刻的速度：跑着掷就停得远些 */
    void throwHat(float hx, float hy, float run, World world) {
        throwHat(hx, hy, run, world, null, 0, 0, false);
    }

    /** 笠刃出手（支持芥子战智能锁定敌方，只要方向与距离合法即飞向目标并持续微调追踪） */
    void throwHat(float hx, float hy, float run, World world, Foe lock, float lockX, float lockY, boolean locked) {
        hatPhase = OUT;
        hatAge = 0;
        hatMask = 0;
        hatOpen = 0;
        hatLock = locked ? lock : null;
        hatLocked = locked;
        hatX = hatFromX = hx + 20;
        hatY = hatFromY = hy + 142 * U;
        if (locked) {
            float g = world.groundBelow(lockX, lockY + 90);
            hatToX = lockX;
            hatToY = g > -9000 ? Math.max(lockY, g + 44) : lockY;
        } else {
            // 贴着地形一路探过去：矮坎就越过去，够得着的崖就上到崖顶，再高就停在壁前
            float far = 420 + 0.3f * Math.max(0, run), ty = hy + 96;
            hatToX = hx + 60;
            hatToY = ty;
            for (float d = 60; d <= far; d += 20) {
                float g = world.groundBelow(hx + d, Math.max(ty, hy) + 60), y = g > ty - 460 ? g + 96 : ty;
                World.Mass m = world.solid(hx + d, y);
                if (m != null) {
                    float over = world.clear(hx + d, y) + 96;
                    if (over - hy > 560) break;
                    y = over;
                }
                ty = y;
                hatToX = hx + d;
                hatToY = y;
            }
        }
        for (int i = 0; i < 8; i++) {
            hatPast[i * 2] = hatX;
            hatPast[i * 2 + 1] = hatY;
        }
    }

    /** 换位：人闪到斗笠那里，原地绞杀的力道一次放尽 */
    void burstHat() {
        for (Foe d : foes) {
            float dx = d.x - hatX, r = d.gap(hatX, hatY);
            if (d.alive && r < 270) damage(d, 70 - 30 * r / 270, 3, dx * 1.6f, 380);
        }
        hatPhase = HOME;
        hatOpen = 0;
        hatLock = null;
        hatLocked = false;
    }

    void devour(float hx, float hy, float run) {
        devour(hx, hy, run, null, 0, 0, false);
    }

    /** 鬼面噬出手（支持芥子战 2D 智能锁定与飞行中动态追踪） */
    void devour(float hx, float hy, float run, Foe lock, float lockX, float lockY, boolean locked) {
        devourAge = 0;
        devourMask = 0;
        devourFrom = hx + 40;
        devourFromY = hy + 104 * U;
        devourFar = 940 + 0.8f * Math.max(0, run);
        devourX = devourFrom;
        devourY = devourFromY;
        devourLock = locked ? lock : null;
        devourLocked = locked;
        if (locked) {
            float dx = lockX - devourFrom, dy = lockY - devourFromY;
            float dist = M.hypot(dx, dy);
            float reach = M.clamp(dist + 210f, 420f, Math.max(devourFar, 1260f));
            if (dist > 10f) {
                devourToX = devourFrom + dx / dist * reach;
                devourToY = devourFromY + dy / dist * reach;
                devourAng = (float) Math.atan2(-dy, Math.max(24f, dx));
            } else {
                devourToX = devourFrom + reach;
                devourToY = devourFromY;
                devourAng = 0;
            }
        } else {
            devourToX = devourFrom + devourFar;
            devourToY = devourFromY;
            devourAng = 0;
        }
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
        cleft = severed = false;
        hatPhase = HOME; // 斗笠先回到头上
        energy = 0;
    }

    // ---------------------------------------------------------------- 更新

    /** @param flow 天地间时间的流速：时停时为 0，只有蚀日自己的钟照走 */
    void step(float real, float flow, World world, Hero hero) {
        float dt = real * flow, hx = hero.x, hy = hero.y;
        for (int i = 0; i < 3; i++) cool[i] -= dt;
        if (ultAge < 0) energy = Math.min(1, energy + dt * (world.inside ? 0.012f : 0.05f)); // 领域里没有日头可借，只能从它身上讨
        if (flow > 0) populate(world, hero);
        lull -= dt;
        riposte -= dt;
        for (Foe d : foes) d.step(dt * tempo, world, hero, this);
        for (int i = 0; i < SPORES; i++) {
            if (sporeAge[i] >= SPORE_TIME) continue;
            sporeAge[i] += dt;
            if (sporeAge[i] > 0.12f && sporeAge[i] < SPORE_TIME * 0.7f && Math.abs(hx - sporeX[i]) < 58 && hy < sporeY[i] + 46 && hy > sporeY[i] - 40) wound(sporeX[i], sporeY[i] + 30, SPORE);
        }
        if (flow > 0) {
            stepBlades(dt, world, hx, hy);
            stepHat(dt, hx, hy);
            stepDevour(dt, hx);
            stepLotus(dt);
        }
        if (ultAge >= 0) stepEclipse(real, hx, hy);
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

    /** 时间重新流动后，离得近的先断，像一声闷响往外传 */
    private void stepEclipse(float dt, float hx, float hy) {
        ultAge += dt;
        if (ultAge >= Eclipse.FLOW) {
            if (!cleft) {
                cleft = true;
                hooks.cleaved();
            }
            float front = (ultAge - Eclipse.FLOW) * 2600;
            for (Foe d : foes) {
                if (d.alive && Math.abs(d.x - hx) < 1500 && Math.abs(d.y - hy) < 900 && Math.abs(d.x - hx) < front) {
                    if (d.kind == Foe.CORE) { // 死不了的只断这一次
                        if (severed) continue;
                        severed = true;
                    }
                    damage(d, 999, 1, 160 * Math.signum(d.x - hx), 300);
                }
            }
        }
        if (ultAge > Hero.ULT_TIME + 0.3f) ultAge = -1;
    }

    // ---------------------------------------------------------------- 小怪找上门来

    /** 轮流出手：同一刻只许一只蓄势或出招，两次之间还要喘口气 */
    boolean turn() {
        if (lull > 0) return false;
        for (Foe d : foes) if (d.alive && (d.act == Foe.WIND || d.act == Foe.STRIKE)) return false;
        lull = 1.1f;
        return true;
    }

    float lull;

    boolean wound(float x, float y, Strike s) {
        touched = ultAge < 0 ? hooks.wounded(x, y, s) : MISS;
        return touched != MISS;
    }

    static final Strike SPORE = Strike.of("孢子", 9, Strike.FLINCH);

    // ---------------------------------------------------------------- 袖刃

    /** 四段各自够多远（前、后）、上下多高、多疼、多重、推多远、挑多高 */
    private static final float[][] EDGE = {{185, 24, -6, 160, 62, 1, 130, 0}, {190, 30, -10, 224, 66, 2, 110, 260}, {292, 0, 34, 140, 88, 2, 330, 40}, {226, 206, -20, 196, 190, 3, 520, 330}};

    /** 眼前有没有够得着的：普攻凭它换成袖刃。@return 离它的边还有多远；够不着时是一个很大的数 */
    float close(float hx, float hy) {
        float best = 1e6f;
        for (Foe d : foes) {
            if (!d.alive) continue;
            float gap = Math.abs(d.x - hx) - d.rx;
            if (Math.abs(d.y + d.mid() - hy - 74) < 90 + d.ry && gap < best) best = gap;
        }
        return best;
    }

    /** 出刃。@return 打中了几个 */
    int slash(int combo, float hx, float hy) {
        float[] e = EDGE[combo];
        int n = 0;
        for (Foe d : foes) {
            if (!d.alive) continue;
            float dx = d.x - hx;
            if (dx - d.rx > e[0] || dx + d.rx < -e[1] || d.y + d.mid() + d.ry < hy + e[2] || d.y + d.mid() - d.ry > hy + e[3]) continue;
            damage(d, e[4], (int) e[5], e[6] * (dx > -10 ? 1 : -1), e[7]);
            n++;
        }
        return n;
    }

    /** 借势、虚蹈之后的一小会儿：下一击格外重 */
    float riposte;
    /** 敌人那边时间的快慢；虚蹈之后慢下来 */
    float tempo = 1;

    /** 小怪的招被借势弹回去：自己先翻个跟头 */
    void rebuff(Foe d, float hx) {
        damage(d, 42, 2, 420 * Math.signum(d.x - hx), 330);
    }

    void spore(float x, float y) {
        sporeX[nextSpore] = x;
        sporeY[nextSpore] = y;
        sporeAge[nextSpore] = 0;
        nextSpore = (nextSpore + 1) % SPORES;
        hooks.spored(x, y);
    }

    void bounce(Foe d, Hero h) {
        h.bounce();
        hooks.bounced(d.x, d.y + 100);
        damage(d, 30, 1, 0, 0);
    }

    /** 被主角一路撞开：掀到身后去 */
    void bump(Foe d, Hero h) {
        if (h.state == Hero.DASH) return; // 瞬影里没有身子，穿过去就是
        boolean rush = h.state == Hero.SLIDE;
        damage(d, rush ? 45 : 14, rush ? 2 : 1, rush ? 420 : h.vx > 300 ? -60 : 260 * Math.signum(d.x - h.x), d.kind == Foe.FROST ? 60 : 360);
    }

    private void stepHat(float dt, float hx, float hy) {
        if (hatPhase == HOME) return;
        hatAge += dt;
        System.arraycopy(hatPast, 0, hatPast, 2, 14);
        hatPast[0] = hatX;
        hatPast[1] = hatY;
        if (hatPhase == OUT) {
            if (hatLocked && hatLock != null && hatLock.alive) {
                float tx = hatLock.x, ty = hatLock.y + hatLock.mid();
                if (M.hypot(tx - hatFromX, ty - hatFromY) < 980f) {
                    hatToX = M.approach(hatToX, tx, 16, dt);
                    hatToY = M.approach(hatToY, ty, 16, dt);
                }
            }
            float u = Math.min(1, hatAge / HAT_OUT), e = 1 - (1 - u) * (1 - u) * (1 - u);
            hatX = M.lerp(hatFromX, hatToX, e);
            hatY = M.lerp(hatFromY, hatToY, M.smooth(0, 0.7f, u));
            slice(150 * Math.signum(hatToX - hatFromX));
            if (u >= 1) {
                hatPhase = DWELL;
                hatAge = hatTick = 0;
                hooks.hatOpened(hatX, hatY);
            }
        } else if (hatPhase == DWELL) {
            // 停在半空张开三重轮刃：四周的东西被吸过来，一圈圈绞；若智能锁定敌方则小幅贴身吸附
            hatOpen = M.approach(hatOpen, 1, 14, dt);
            if (hatLocked && hatLock != null && hatLock.alive) {
                float dx = hatLock.x - hatX, dy = hatLock.y + hatLock.mid() - hatY, dist = M.hypot(dx, dy);
                if (dist > 14f && dist < 340f) {
                    float step = Math.min(dist, 240f * dt);
                    hatX += dx / dist * step;
                    hatY += dy / dist * step;
                }
            }
            for (Foe d : foes) {
                float dx = hatX - d.x;
                if (d.alive && Math.abs(dx) < 420 && Math.abs(d.y + d.mid() - hatY) < 220) d.vx += M.clamp(dx, -140, 140) * 26 * dt;
            }
            hatTick -= dt;
            if (hatTick <= 0) {
                hatTick = 0.10f;
                for (Foe d : foes) {
                    if (d.alive && (d.kind == Foe.CORE ? d.gap(hatX, hatY) : M.hypot(d.x - hatX, (d.y + d.mid() - hatY) * 1.2f)) < HAT_REACH) damage(d, 11, 1, 0, 0);
                }
            }
            if (hatAge > HAT_DWELL) {
                hatPhase = BACK;
                hatAge = 0;
                hatMask = 0;
                hatLock = null;
                hatLocked = false;
            }
        } else {
            hatOpen = M.approach(hatOpen, 0, 9, dt);
            float tx = hx + 6, ty = hy + 142 * U, dx = tx - hatX, dy = ty - hatY, r = M.hypot(dx, dy) + 1;
            float go = Math.min(r, (700 + 5200 * hatAge) * dt);
            hatX += dx / r * go;
            hatY += dy / r * go;
            slice(130 * Math.signum(dx));
            if (r < 34) {
                hatPhase = HOME;
                hooks.hatCaught();
            }
        }
    }

    /** 飞行途中擦过的都割一次 */
    private void slice(float knock) {
        for (int i = 0; i < FOES; i++) {
            Foe d = foes[i];
            if (d.alive && (hatMask & 1 << i) == 0 && Math.abs(d.x - hatX) < 58 + d.rx && Math.abs(d.y + d.mid() - hatY) < 30 + d.ry) {
                hatMask |= 1 << i;
                damage(d, 40, 2, knock, 0);
            }
        }
    }

    private void stepDevour(float dt, float hx) {
        if (devourAge >= DEVOUR_TIME) return;
        float prevX = devourX, prevY = devourY;
        devourAge += dt;
        float u = M.clamp(devourAge / DEVOUR_TIME, 0, 1), ease = 1 - (1 - u) * (1 - u);
        if (devourLocked) {
            if (devourLock != null && devourLock.alive && u < 0.72f) {
                float lx = devourLock.x, ly = devourLock.y + devourLock.mid();
                float ddx = lx - devourFrom, ddy = ly - devourFromY, dist = M.hypot(ddx, ddy);
                if (dist > 10f && dist < 1320f) {
                    float reach = M.clamp(dist + 210f, 420f, Math.max(Math.abs(devourFar), 1260f));
                    devourToX = M.approach(devourToX, devourFrom + ddx / dist * reach, 10, dt);
                    devourToY = M.approach(devourToY, devourFromY + ddy / dist * reach, 10, dt);
                }
            }
            float baseX = M.lerp(devourFrom, devourToX, ease), baseY = M.lerp(devourFromY, devourToY, ease);
            float wob = M.sin(devourAge * 16) * 14f * (1 - u);
            devourX = baseX;
            devourY = baseY + wob;
            float vx = devourX - prevX, vy = devourY - prevY;
            if (M.hypot(vx, vy) > 0.5f) {
                float wantAng = M.clamp((float) Math.atan2(-vy, Math.abs(vx) + 1f), -0.92f, 0.92f);
                devourAng = M.approach(devourAng, wantAng, 16, dt);
            }
        } else {
            devourX = devourFrom + devourFar * ease;
            devourY += M.sin(devourAge * 16) * 46 * dt;
            devourAng = M.approach(devourAng, 0, 12, dt);
        }
        float reach = 70 + 70 * M.smooth(0, 0.35f, u);
        float pushDir = devourToX >= devourFrom ? 1 : -1;
        for (int i = 0; i < FOES; i++) {
            Foe d = foes[i];
            if (d.alive && (devourMask & 1 << i) == 0 && Math.abs(d.x - devourX) < reach + d.rx - 14 && Math.abs(d.y + d.mid() - devourY) < reach + d.ry - 24) {
                devourMask |= 1 << i;
                damage(d, 95, 3, 520 * pushDir, 260);
            }
        }
    }

    private void stepLotus(float dt) {
        if (lotusAge >= LOTUS_TIME) return;
        lotusAge += dt;
        if (lotusAge > LOTUS_SPREAD + 0.05f) return;
        float front = lotusFront();
        for (int i = 0; i < FOES; i++) {
            Foe d = foes[i];
            if (!d.alive || (lotusMask & 1 << i) != 0) continue;
            float dx = d.x - lotusX, dist = d.gap(lotusX, lotusY);
            if (dist > front) continue; // 波前还没到
            lotusMask |= 1 << i;
            float amount = lotusDamage(dist), k = amount / LOTUS_CORE, away = dx / (dist + 1);
            damage(d, amount, k > 0.6f ? 3 : k > 0.35f ? 2 : 1, away * (160 + 620 * k), 240 + 420 * k);
        }
    }

    private void damage(Foe d, float amount, int weight, float knock, float lift) {
        if (riposte > 0 && amount > 20 && amount < 900) {
            riposte = 0;
            amount = amount * 1.6f + 20;
            weight = Math.max(weight, 2);
            hooks.riposted(d.x, d.y + d.mid());
        }
        if (d.kind == Foe.CORE) {
            float px = d.x + rng.range(-0.6f, 0.6f) * d.rx, py = d.y + d.mid() + rng.range(-0.6f, 0.6f) * d.ry;
            float took = hooks.carved(Math.min(amount, 900), d.head, px, py, Math.signum(knock), weight);
            if (took <= 0) return;
            energy = Math.min(1, energy + (ultAge < 0 ? 0.00042f * Math.min(60, amount) : 0));
            burst(Foe.CORE, px, py, glass != null ? weight : 2 + 3 * weight);
            hooks.hit(px, py, false, weight);
            return;
        }
        d.hp -= amount;
        d.hurt = 0.2f;
        d.vx += knock;
        d.tilt = knock > 0 ? 0.32f : -0.32f;
        d.squish(-1.2f - 1.6f * weight);
        d.reel(weight);
        if (lift > 0) {
            d.thrown = true;
            d.vy = d.kind == Foe.SHROOM ? lift : lift * 0.7f;
        }
        energy = Math.min(1, energy + (ultAge < 0 ? 0.0011f * Math.min(60, amount) : 0));
        boolean dead = d.hp <= 0;
        if (dead) {
            d.alive = false;
            d.slain = true;
            d.gone = 0;
            burst(d.kind, d.x, d.y + d.mid(), 26);
        } else {
            burst(d.kind, d.x, d.y + d.mid(), 5);
        }
        hooks.hit(d.x, d.y + d.mid(), dead, weight);
    }

    private void burst(int kind, float x, float y, int count) {
        for (int i = 0; i < count; i++) {
            int k = nextShred;
            nextShred = (nextShred + 1) % SHREDS;
            float a = rng.range(0, M.TAU), s = rng.range(80, 460);
            sx[k] = x + rng.range(-12, 12);
            sy[k] = y + rng.range(-24, 24);
            svx[k] = M.cos(a) * s;
            svy[k] = M.sin(a) * s + 120;
            srot[k] = rng.range(0, M.TAU);
            slife[k] = rng.range(0.45f, 1.1f);
            boolean sharp = kind == Foe.FROST || kind == Foe.CORE;
            ssize[k] = (sharp ? 1 : -1) * rng.range(3, sharp ? 12 : 7); // 负数画成圆点
            scol[k] = (kind == Foe.CORE && glass != null ? glass : CHIPS[kind])[rng.below(4)];
        }
    }

    /** 「晦」的外壳崩下来一大片 */
    void shed(float x, float y, int count) {
        for (int i = 0; i < count; i++) burst(Foe.CORE, x + rng.range(-120, 120), y + rng.range(-200, 200), 1);
        for (int i = 0; i < SHREDS; i++) if (slife[i] > 0 && ssize[i] > 0) {
            svx[i] *= 1.5f;
            svy[i] = svy[i] * 1.4f + 60;
        }
    }

    /** 人走近了，窝里的小怪才出来；走远了它们自己回去。被打散的要过好一阵才重新长出来 */
    private void populate(World world, Hero h) {
        if (quiet) return;
        for (World.Nest n : world.nests) {
            float x = n.x * world.side, dx = Math.abs(x - h.x);
            if (n.tenant != null) {
                if (n.tenant.nest == n) {
                    if (n.tenant.alive) continue;
                    if (n.tenant.slain) n.rest = 24;
                    n.tenant.nest = null;
                }
                n.tenant = null;
            }
            if (n.rest > 0 || dx > 1500 || Math.abs(n.y - h.y) > 1000 || awake > 0.5f && dx < 1050 && Math.abs(n.y - h.y) < 520) continue; // 别在眼皮底下冒出来
            for (Foe d : foes) {
                if (!d.spare() || d.nest != null) continue;
                d.spawn(n.kind, x, n.y, rng.range(0, 5), rng.range(0, M.TAU));
                d.face = h.x < x ? -1 : 1;
                d.nest = n;
                n.tenant = d;
                break;
            }
        }
        awake += Verlet.H;
    }

    /** 开局或重聚后过了多久：头半秒里近处的小怪可以直接就位 */
    private float awake;

    /** 前方最近的小怪有多远；没有返回一个很大的数 */
    float nearest(float hx, float hy) {
        float best = 100000;
        for (Foe d : foes) {
            if (d.alive && d.x > hx - 20 && Math.abs(d.y - hy) < 170) best = Math.min(best, d.x - hx);
        }
        return best;
    }

    /** 背后最近的小怪有多远 */
    float behind(float hx, float hy) {
        float best = 100000;
        for (Foe d : foes) {
            if (d.alive && d.x < hx && Math.abs(d.y - hy) < 170) best = Math.min(best, hx - d.x);
        }
        return best;
    }

    /** 角色换了地方（复活）：在场的招式物全收掉 */
    void clear() {
        hatPhase = HOME;
        hatLock = null;
        hatLocked = false;
        for (Blade b : blades) b.phase = Blade.NONE;
        devourAge = lotusAge = 9;
        devourLock = null;
        devourLocked = false;
        devourAng = 0;
        ultAge = -1;
        awake = 0;
        java.util.Arrays.fill(sporeAge, 9);
    }

    /** 主角转身：在场的一切跟着镜像 */
    void flip() {
        for (Foe d : foes) d.flip();
        Fx.negate(sporeX, sx, svx, srot);
        hatX = -hatX;
        hatFromX = -hatFromX;
        hatToX = -hatToX;
        for (int i = 0; i < 8; i++) hatPast[i * 2] = -hatPast[i * 2];
        for (Blade b : blades) {
            b.x = -b.x;
            b.fromX = -b.fromX;
            b.vx = -b.vx;
            b.tilt = -b.tilt;
            if (b.phase != Blade.HOVER) b.ox = -b.ox; // 悬在身后的那几枚跟着人转
            else if (b.vx < 0) b.vx = -b.vx;
        }
        devourX = -devourX;
        devourFrom = -devourFrom;
        devourToX = -devourToX;
        devourFar = -devourFar;
        lotusX = -lotusX;
    }
}
