package io.github.capsopasme.decay.game;

/**
 * 渡雷号：驮着雷心的龙首空船。右舷三门炮挨个开炮（炮弹能斩回去）；雷心一亮，落雷一道道劈在前头；
 * 抛下铁锚把自己定住——跳过锚，踩着锚链一路跑上去，一刀劈在雷心上；半血以后连舵轮都卸下来滚你。
 */
final class Airship extends Titan {
    private static final int GUNS = 0, BOLT = 1, ANCHOR = 2, WHEEL = 3;
    private static final float U = 60;
    /** 三个炮位（单位，相对船身正中），离他最近的排在前头 */
    private static final float[] GUN = {-1.55f, 0.35f, 2.25f};
    private static final float GUN_Y = -0.16f, GUN_K = 0.56f;
    /** 雷心在甲板上的位置和大小；中心离船身正中多远（像素） */
    private static final float CORE_X = -2.55f, CORE_Y = 0.80f, CORE_K = 0.74f, CORE_DX = CORE_X * U, CORE_DY = (CORE_Y + 0.92f) * U;
    /** 锚链能踩的那一段：从多高起、多长、多陡；它的那一头正好是雷心 */
    private static final float FOOT = 80, LINK = 600, SLOPE = 0.38f, ASIDE = 90;
    /** 砸进地里的锚画多高、锚环多高：链子从环上垂下来，到链头再顺坡往上 */
    private static final float TALL_ANCHOR = 156, EYE = 134;
    /** 抛锚定住以后，船身正中比锚靠右多少、离地多高 */
    private static final float MOOR = ASIDE + LINK - CORE_DX, RIDE = FOOT + LINK * SLOPE - CORE_DY;

    private int count, gun, said, current;
    private float beat;
    private final int[] lanes = new int[3];
    private final float[] recoil = new float[3], ajar = new float[3];

    private float roar, billow, spin, crackle, gust, lean, leanV, rolled;

    // ---- 抛锚
    private Peril anchor;
    private Road.Slab rail;
    /** 锚落点、地面、定住以后船身该在哪、眼下在哪 */
    private float ax, foot, shipX, atX, lead;
    /** 0 还没落地；1 绷着链；2 链断了 */
    private int tether;
    private boolean riding;
    /** 劈中那一下的刀光、链子断开以后消散、被劈得发懵 */
    private float struck, broke, stun;

    Airship(Skim game) {
        super(game, SHIP);
    }

    @Override
    void enter() {
        roar = billow = spin = crackle = gust = lean = leanV = rolled = struck = broke = stun = 0;
        for (int i = 0; i < 3; i++) recoil[i] = ajar[i] = 0;
        anchor = null;
        rail = null;
        tether = 0;
        count = gun = said = current = 0;
    }

    @Override
    float homeX() {
        return 696 + 28 * M.sin(age * 0.45f);
    }

    @Override
    float homeY() {
        return 396 + 22 * M.sin(age * 0.9f);
    }

    @Override
    float muzzleX() {
        return (GUN[current] - 1.79f * GUN_K) * U;
    }

    @Override
    float muzzleY() {
        return GUN_Y * U;
    }

    @Override
    float girth() {
        return 216;
    }

    @Override
    float soft() {
        return tether == 1 || stun > 0 ? 2.0f : 1;
    }

    @Override
    boolean open() {
        return state == FIGHT && off > 120;
    }

    @Override
    float plan() {
        int m = angry ? roll(GUNS, BOLT, ANCHOR, WHEEL, ANCHOR) : roll(GUNS, BOLT, ANCHOR);
        queue(m, flip(), 0);
        return m == ANCHOR ? 0.7f : 0.9f;
    }

    @Override
    void begin() {
        beat = gap();
        said = gun = 0;
        switch (act) {
            case GUNS:
                wind = tell(1.25f);
                count = angry ? 3 : 2;
                for (int i = 0; i < count; i++) lanes[i] = i == 0 ? aim : i == 1 ? 1 - aim : flip();
                tail = (count - 1) * beat + 0.9f;
                current = 0;
                game.tune.play(Cue.WIND, 0);
                warn(aim);
                break;
            case BOLT:
                wind = tell(1.20f);
                count = angry ? 4 : 3;
                rain(wind, count, beat, 3);
                tail = (count - 1) * beat + 0.6f;
                game.tune.play(Cue.WIND, 0);
                warn(LOW);
                break;
            case ANCHOR:
                wind = tell(1.35f);
                tail = 6;
                tether = 0;
                riding = false;
                broke = 0;
                lead = M.clamp(game.hero.pace * 0.56f, 430, 580);
                anchor = game.peril(Peril.ANCHOR, game.hero.x + lead, base);
                if (anchor != null) {
                    anchor.foe = true;
                    anchor.wind = wind;
                    anchor.last = 7;
                    anchor.drift = game.hero.pace;
                }
                game.tune.play(Cue.ROAR, 1);
                warn(LOW);
                break;
            default:
                wind = tell(1.30f);
                count = 2;
                tail = beat + 1.0f;
                game.tune.play(Cue.WIND, 0);
                warn(LOW);
                break;
        }
    }

    @Override
    void release() {
        switch (act) {
            case GUNS:
                fire();
                break;
            case BOLT:
                game.jolt(0.4f, 1);
                gust = 1;
                break;
            case ANCHOR:
                moor();
                break;
            default:
                roll();
                break;
        }
    }

    private void fire() {
        current = gun;
        Peril p = shoot(Peril.CANNON, lanes[gun], 1.35f);
        recoil[gun] = 1;
        leanV += 0.25f;
        float mx = x + muzzleX(), my = y + muzzleY();
        game.motes.burst(Motes.GLOW, mx, my, 14, 420, game.hero.vx - 200, 11, 0.55f, 0xFF39485C, 0xFF9AF4FF);
        game.motes.ring(mx, my, 110, 0.25f, 7, game.hero.vx, 0xFFD8FBFF);
        if (p != null) game.jolt(0.35f, 1);
        gun++;
    }

    private void roll() {
        Peril p = game.peril(Peril.BOULDER, x + 3.4f * U, y - 0.2f * U);
        if (p != null) {
            p.foe = true;
            p.note = 1;
            p.vx = game.hero.pace - 0.85f * Math.min(game.hero.pace, 900);
            game.motes.burst(Motes.SPARK, p.x, p.y, 20, 700, game.hero.vx, 5, 0.5f, 0xFFE8FFFF, 0xFF6AE8FF);
        }
        rolled = 1;
        game.jolt(0.5f, 2);
        game.tune.play(Cue.SHOCK, 0);
        gun++;
    }

    /** 锚砸进地里：船从此钉在原地，链子绷成一道能踩的坡 */
    private void moor() {
        if (anchor == null || !anchor.live) return;
        ax = anchor.x;
        float g = game.road.hill(ax);
        foot = g > Road.NONE ? g : game.footing;
        anchor.y = foot;
        anchor.drift = 0;
        shipX = ax + MOOR;
        atX = game.hero.x + off;
        rail = game.road.rail(-0.5f, ax + ASIDE, foot + FOOT, SLOPE, ax + ASIDE + LINK, foot + FOOT + LINK * SLOPE, SLOPE);
        tether = 1;
        leanV -= 0.8f;
    }

    private void snap(boolean cut) {
        if (tether != 1) return;
        tether = 2;
        broke = 0.6f;
        if (rail != null && rail.kind == Road.RAIL && rail.seed < 0) rail.drop = 999;
        rail = null;
        if (!cut && anchor != null && anchor.live && anchor.x < game.hero.x - 100) anchor.live = false;
        game.tune.play(Cue.WHOOSH, 0);
    }

    /** 踩着链子跑到了头：一刀劈在雷心上，人借势弹起来 */
    private void strike() {
        Runner h = game.hero;
        float cx = x + CORE_DX, cy = y + CORE_DY;
        struck = 0.34f;
        stun = 1.1f;
        hit(70, cx, cy);
        h.fling(1150, true);
        game.stop(0.14f);
        game.jolt(1, 3);
        game.lens.split(9);
        game.lens.wave(cx, cy, 300, 40);
        game.scape.flashColor = 0xFFD8FFFF;
        game.scape.flash = 0.6f;
        game.motes.ring(cx, cy, 380, 0.5f, 16, h.vx, 0xFF9AF4FF);
        game.motes.burst(Motes.SPARK, cx, cy, 46, 1100, h.vx * 0.6f, 6, 0.8f, 0xFFF4FFFF, 0xFF4AD8FF);
        game.tune.play(Cue.SLASH, 3);
        game.tune.play(Cue.BEAM, 0);
        snap(true);
    }

    @Override
    void shift(float dx) {
        super.shift(dx);
        ax += dx;
        shipX += dx;
        atX += dx;
    }

    @Override
    void perform(float dt) {
        Runner h = game.hero;
        switch (act) {
            case GUNS:
                if (gun < count && at >= wind + gun * beat) fire();
                if (said + 1 < count && at >= wind + said * beat + 0.25f) warn(lanes[++said]);
                break;
            case WHEEL:
                if (gun < count && at >= wind + gun * beat) roll();
                break;
            case ANCHOR:
                mooring(dt);
                return;
            default:
                break;
        }
        off = M.approach(off, homeX() - (act == GUNS ? 40 : 0), 2.4f, dt);
        lift = M.approach(lift, homeY() + (act == BOLT ? 60 : act == GUNS ? -50 : 0), 2.4f, dt);
    }

    private void mooring(float dt) {
        Runner h = game.hero;
        if (at < wind) {
            off = M.approach(off, lead + MOOR, 3.6f, dt);
            float g = game.road.hill(h.x + lead);
            lift = M.approach(lift, (g > Road.NONE ? g - base : 0) + RIDE, 3.6f, dt);
            if (anchor != null && anchor.live) {
                anchor.x = h.x + lead;
                anchor.drift = h.pace;
                float ag = game.road.hill(anchor.x);
                if (ag > Road.NONE) anchor.y = ag;
            }
            return;
        }
        if (tether == 1) { // 钉在原地，等他踩上来
            atX = M.approach(atX, shipX, 9, dt);
            off = atX - h.x;
            lift = M.approach(lift, foot - base + RIDE, 9, dt);
            boolean on = rail != null && h.grounded && h.feet == rail;
            riding |= on;
            if (rail == null || anchor == null) snap(false);
            else if (on && h.x >= rail.x1 - 76 && h.state != Runner.DEAD) strike();
            else if (!on && h.x > (riding ? rail.x1 + 20 : ax + 420)) snap(false);
            return;
        }
        // 链子断了或被劈开：踉跄一下，再绕回前头
        boolean behind = off < 260;
        off = M.approach(off, homeX(), stun > 0 ? 0.8f : behind ? 2.8f : 2.2f, dt);
        lift = M.approach(lift, behind ? 620 : homeY(), behind ? 4 : 2.2f, dt);
        if (at - wind + 1.0f < tail && broke <= 0 && stun <= 0 && Math.abs(off - homeX()) < 90) tail = at - wind + 0.1f;
    }

    @Override
    void follow(float dt) {
        if (tether == 1 && (state != FIGHT || act != ANCHOR)) snap(false); // 大招打断、或者船沉了
        if (anchor != null && anchor.live && anchor.age < anchor.wind && (state != FIGHT || act != ANCHOR)) anchor.live = false;
        boolean busy = state == FIGHT && act >= 0;
        for (int i = 0; i < 3; i++) {
            recoil[i] = M.approach(recoil[i], 0, 7, dt);
            ajar[i] = M.approach(ajar[i], busy && act == GUNS && i < count && at > i * 0.22f ? 1 : 0, 9, dt);
        }
        roar = M.approach(roar, state == COME && t > 1.2f || busy && (act == ANCHOR && at < wind || act == GUNS && recoil[current] > 0.3f) || stun > 0.4f ? 1 : 0, 10, dt);
        crackle = M.approach(crackle, busy && act == BOLT && at < wind + (count - 1) * beat ? 1 : 0, 5, dt);
        gust = M.approach(gust, 0, 1.6f, dt);
        billow += dt * (2.6f + 3 * crackle + 2 * gust);
        spin += dt * (2.2f + (busy && act == WHEEL && at < wind ? 14 * M.clamp(at / wind, 0, 1) : 0));
        rolled = M.approach(rolled, busy && act == WHEEL && at >= wind ? 1 : 0, busy ? 20 : 2, dt);
        leanV += (-20 * lean - 3.0f * leanV) * dt;
        lean += leanV * dt;
        struck = Math.max(0, struck - dt);
        broke = Math.max(0, broke - dt);
        stun = Math.max(0, stun - dt);
        if (stun > 0 && game.rng.next() < 0.6f) game.motes.emit(Motes.SPARK, x + CORE_DX, y + CORE_DY, game.hero.vx + game.rng.range(-260, 260), game.rng.range(-100, 420), 4, 0.45f, 0xFF9AF4FF);
        if (state == FALL && game.rng.next() < 0.5f) game.motes.burst(Motes.SPARK, x + game.rng.range(-220, 220), y + game.rng.range(-60, 90), 6, 600, game.hero.vx, 4.5f, 0.45f, 0xFFF4FFFF, 0xFF4AD8FF);
    }

    // ---------------------------------------------------------------- 模样

    private float time;

    private void sail(Puppet d, int part, float x, float y, float fill) {
        d.push();
        d.at(x, y, 0.02f * M.sin(billow * 0.7f + x));
        final float ph = billow + x, h = d.height(part), puff = fill;
        d.grid(part, 10, 8, p -> {
            float u = M.clamp(p[1] / h, 0, 1), slack = M.sin(M.PI * M.clamp(u * 1.15f - 0.08f, 0, 1));
            float wave = M.sin(ph * 1.7f - p[0] * 1.1f + p[1] * 0.9f);
            p[0] += slack * (0.16f * wave + puff * 0.34f);
            p[1] += slack * 0.07f * M.sin(ph * 2.3f + p[0] * 1.7f);
            p[2] = 0.86f + 0.14f * slack * (0.5f + 0.5f * wave);
        });
        d.pop();
    }

    @Override
    void draw(Gfx g, View v) {
        float melt = melt(), sx = v.sx(x, 0), sy = v.sy(y, 0), fade = 1 - M.smooth(0.55f, 1, melt), m2 = melt * melt;
        float sink = state == FALL ? M.clamp((t - 0.25f) / 1.95f, 0, 1) : 0, drop = 6.8f * sink * sink; // 整条船往下栽
        float tilt = 0.022f * M.sin(age * 0.8f) + lean * 0.12f + (stun > 0 ? 0.07f * M.sin(age * 30) * stun : 0) - 0.16f * melt;
        time = age;
        // 船后头垫一片雷云的冷光，暗天前头也看得出船形
        g.glow(sx, sy, 720, M.alpha(M.mix(0x60101C30, 0x70241440, fury), fade), false);
        g.glow(sx - 20, sy - 46, 430, M.alpha(M.mix(0xFF4C7CB8, 0xFF7456B8, fury), fade * (0.46f + 0.14f * crackle)), false);
        g.glow(sx - 70, sy - 140, 440, M.alpha(M.mix(0x3450B8E0, 0x448060E0, fury), fade * (0.6f + 0.4f * crackle)), true);
        for (int i = 0; i < 9; i++) { // 托着船的乌云
            float q = (i / 9f + age * 0.07f) % 1, cx = sx + M.lerp(-330, 360, q), cy = sy + 84 + 18 * M.sin(age * 1.3f + i * 2.1f), soft = fade * M.sin(M.PI * q);
            g.glow(cx, cy, 104 + 50 * M.hash(i), M.alpha(0xFF131C2E, 0.72f * soft), false);
            g.glow(cx + 20, cy - 14, 70 + 30 * M.hash(i + 5), M.alpha(0xFF33476A, 0.45f * soft), false);
            if (i % 2 == 0) g.glow(cx, cy + 12, 56, M.alpha(M.mix(0xFF4A9CD0, 0xFF8A6AE0, fury), 0.28f * soft), true);
        }

        Puppet d = game.puppet.begin(g, Puppet.SHIP, sx, sy, U);
        d.flash = flash * 0.4f;
        d.melt = melt * 0.55f; // 不是化掉，是炸散了掉下去
        d.charge = act >= 0 && at < wind ? charge * 0.5f : 0;
        d.alpha = fade = 1 - M.smooth(0.86f, 1, melt);
        d.at(0, -drop, tilt - 0.4f * sink);
        // 帆
        d.push();
        d.at(-1.2f * m2, 3.4f * m2, 0.7f * m2);
        sail(d, ChiefArt.A_SAIL, -0.35f, 0.62f, 0.3f + gust);
        d.pop();
        d.push();
        d.at(2.0f * m2, 2.6f * m2, -0.9f * m2);
        sail(d, ChiefArt.A_SAIL2, 2.75f, 0.70f, 0.2f + gust);
        d.pop();
        // 尾舵轮
        if (rolled < 0.95f) {
            d.push();
            d.at(4.35f + 2.2f * m2, -0.06f - 1.4f * m2, -spin);
            d.at(0, 0, 0, 0.80f, 0.80f);
            d.put(ChiefArt.A_WHEEL, 0.9f, 1 - rolled);
            d.pop();
        }
        // 雷心
        d.push();
        d.at(CORE_X - 0.6f * m2, CORE_Y + 2.0f * m2, 0.5f * m2 + 0.03f * M.sin(age * 2));
        d.at(0, 0, 0, CORE_K, CORE_K);
        d.put(ChiefArt.A_CORE);
        d.pop();
        d.put(ChiefArt.A_HULL);
        float coreX = d.sx(CORE_X, CORE_Y + 0.92f), coreY = d.sy(CORE_X, CORE_Y + 0.92f);
        // 炮口
        for (int i = 0; i < 3; i++) {
            d.push();
            d.at(GUN[i] + 0.34f * recoil[i] + (i - 1) * 1.6f * m2, GUN_Y - (1 + i % 2) * 1.2f * m2, m2 * (i - 1) * 1.3f);
            d.at(0, 0, 0, GUN_K, GUN_K);
            d.put(ajar[i] > 0.5f ? ChiefArt.A_GUN : ChiefArt.A_PORT, 1);
            d.pop();
        }
        // 龙首
        d.push();
        d.at(-4.22f - 1.6f * m2, 0.52f - 1.2f * m2 + 0.05f * M.sin(age * 1.7f), 0.04f * M.sin(age * 1.2f) - 0.10f * roar + 0.8f * m2);
        d.at(0, 0, 0, 1.12f, 1.12f);
        d.put(roar > 0.5f ? ChiefArt.A_ROAR : ChiefArt.A_HEAD);
        float eyeX = d.sx(-0.66f, 0.20f), eyeY = d.sy(-0.66f, 0.20f), jawX = d.sx(-1.25f, -0.30f), jawY = d.sy(-1.25f, -0.30f);
        d.pop();
        // 没抛出去的锚挂在船腹下
        if (!(state == FIGHT && act == ANCHOR && (at > wind - 0.34f || tether != 0))) {
            d.push();
            d.at(-3.05f, -0.86f - 2.4f * m2, 0.10f * M.sin(age * 1.9f) + lean);
            d.at(0, 0, 0, 0.55f, 0.55f);
            d.put(ChiefArt.A_ANCHOR, 0.94f);
            d.pop();
        }
        d.end();

        // 雷心、眼睛、帆上的电
        float pulse = 0.75f + 0.25f * M.sin(age * 5.3f), hot = Math.max(crackle, Math.max(stun, tether == 1 ? 0.6f : 0));
        int core = M.mix(0xFF5AE4FF, 0xFFB090FF, fury);
        g.glow(coreX, coreY, 62 + 70 * hot, M.alpha(core, (0.40f + 0.35f * hot) * pulse * fade), true);
        g.glow(coreX, coreY, 18 + 12 * hot, M.alpha(0xFFF4FFFF, 0.85f * fade), true);
        g.glow(eyeX, eyeY, 13, M.alpha(angry ? 0xFFFF5AA0 : 0xFF8AF4FF, 0.95f * fade), true);
        if (roar > 0.3f) g.glow(jawX, jawY, 60 * roar, M.alpha(core, 0.55f * roar * fade), true);
        if (melt < 0.2f) arcs(g, sx, sy, coreX, coreY, hot);
        if (state == FALL) wreck(g, sx, sy + drop * U, coreX, coreY);
        if (state == COME && t < 2.4f && M.hash((int) (t * 11)) > 0.55f) { // 从雷云里钻出来
            g.lumen(true);
            Mesh m = game.mesh.begin(g);
            game.gear.bolt(m, sx + 120 * M.hash((int) (t * 11) + 1), -40, coreX, coreY, (int) (t * 11) * 3, 60, 7, 0xC09AF4FF);
            m.end();
            g.lumen(false);
        }
    }

    @Override
    void crumble(float px, float py) {
        game.motes.burst(Motes.CHIP, px, py, 9, 620, game.hero.vx, 12, 1.0f, 0xFF5A3A28, 0xFF1A1216);
        game.motes.burst(Motes.SPARK, px, py, 8, 760, game.hero.vx, 5, 0.6f, 0xFFFFE0A0, 0xFFFF6A20);
    }

    /** 第几处、什么时候炸 */
    private static final float[] BOOM = {0.05f, -190, 10, 0.28f, 130, -40, 0.52f, -40, 36, 0.76f, 230, 6, 0.98f, -240, -20, 1.20f, 40, -130, 1.42f, 170, 40, 1.62f, -130, -60, 1.82f, 0, -10};

    /** 坠毁：船身上一处接一处地炸，火舌、黑烟；最后雷心崩开 */
    private void wreck(Gfx g, float sx, float sy, float cx, float cy) {
        for (int i = 0; i < BOOM.length; i += 3) {
            float a = t - BOOM[i];
            if (a < 0 || a > 1.1f) continue;
            float px = sx + BOOM[i + 1], py = sy + BOOM[i + 2] + 120 * a * a, fire = M.smooth(0.75f, 0.1f, a), big = i == BOOM.length - 3 ? 1.6f : 1;
            float r = (50 + 100 * M.smooth(0, 0.2f, a) + 40 * a) * big;
            for (int k = 0; k < 4; k++) // 黑烟往上翻
                g.glow(px + (k - 1.5f) * 44 * (0.5f + a) + 14 * M.sin(i + k * 2 + a * 5), py - 170 * a - 20 * (k % 2), (44 + 80 * a) * big, M.alpha(0xFF07080D, 0.9f * M.smooth(1.1f, 0.35f, a) * M.smooth(0, 0.2f, a)), false);
            for (int k = 0; k < 6; k++) { // 火团挤在一块儿翻滚，不是一个圆
                float an = M.hash(i + k * 5) * M.TAU + a * (k % 2 == 0 ? 1.4f : -1.1f), off = r * (0.25f + 0.45f * M.hash(i * 3 + k));
                g.glow(px + M.cos(an) * off, py + M.sin(an) * off * 0.8f - 40 * a, r * (0.55f + 0.3f * M.hash(k * 7 + i)), M.alpha(k % 3 == 0 ? 0xFFB81E10 : 0xFFFF6410, fire), false);
            }
            g.glow(px, py - 30 * a, r * 1.7f, M.alpha(0xFFFF5A20, 0.55f * fire), true);
            g.glow(px, py - 30 * a, r * 0.9f, M.alpha(0xFFFFC040, fire), true);
            g.glow(px, py - 30 * a, r * 0.6f, M.alpha(0xFFFFF4D0, M.smooth(0.35f, 0, a)), true);
            g.lumen(true);
            Mesh m = game.mesh.begin(g);
            for (int k = 0; k < 11; k++) { // 火舌
                float an = M.hash(i * 7 + k) * M.TAU, far = (90 + 210 * M.hash(i + k * 13)) * big, r0 = far * M.smooth(0.05f, 0.5f, a) * 0.7f, r1 = far * M.smooth(0, 0.3f, a);
                float nx = -M.sin(an) * 13 * fire * big, ny = M.cos(an) * 13 * fire * big;
                m.tri(px + M.cos(an) * r0 + nx, py + M.sin(an) * r0 + ny, px + M.cos(an) * r0 - nx, py + M.sin(an) * r0 - ny, px + M.cos(an) * r1, py + M.sin(an) * r1, M.alpha(k % 3 == 0 ? 0xFFFF7A18 : 0xFFFFC850, fire * 0.9f));
            }
            m.end();
            g.lumen(false);
            m = game.mesh.begin(g);
            float loose = M.smooth(0.12f, 0.28f, a);
            for (int k = 0; loose > 0 && k < 7; k++) { // 炸飞的船板：断口参差，带着火星翻着跟头往下掉
                float an = M.hash(i * 11 + k * 3) * M.TAU, far = (110 + 230 * M.hash(i * 5 + k)) * big, out = 0.3f + a * 1.25f;
                float wx = px + M.cos(an) * far * out, wy = py + M.sin(an) * far * out * 0.75f + 360 * a * a, turn = a * (5 + 3 * M.hash(k + i)) + k * 1.7f;
                float len = (20 + 30 * M.hash(k * 5 + i)) * big, wide = len * 0.22f, ux = M.cos(turn), uy = M.sin(turn);
                int wood = M.alpha(0xFF2E2226, loose * M.smooth(1.1f, 0.7f, a)), lit = M.alpha(0xFF8A4A28, loose * M.smooth(1.1f, 0.7f, a));
                m.quad(wx - ux * len - uy * wide, wy - uy * len + ux * wide, wx + ux * len * 0.7f - uy * wide, wy + uy * len * 0.7f + ux * wide,
                        wx + ux * len * 0.9f + uy * wide, wy + uy * len * 0.9f - ux * wide, wx - ux * len * 0.8f + uy * wide, wy - uy * len * 0.8f - ux * wide, wood);
                m.tri(wx + ux * len * 0.7f - uy * wide, wy + uy * len * 0.7f + ux * wide, wx + ux * len * 1.35f, wy + uy * len * 1.35f, wx + ux * len * 0.9f + uy * wide * 0.2f, wy + uy * len * 0.9f - ux * wide * 0.2f, wood);
                m.line(wx - ux * len * 0.8f - uy * wide * 0.7f, wy - uy * len * 0.8f + ux * wide * 0.7f, wx + ux * len * 0.7f - uy * wide * 0.7f, wy + uy * len * 0.7f + ux * wide * 0.7f, 3, 3, lit, lit);
                m.tri(wx - ux * len * 0.8f - uy * wide, wy - uy * len * 0.8f + ux * wide, wx - ux * len * 0.8f + uy * wide, wy - uy * len * 0.8f - ux * wide, wx - ux * len * 1.3f, wy - uy * len * 1.3f - 14 * fire, M.alpha(0xFFFF8A20, loose * fire));
            }
            m.end();
            g.lumen(false);
        }
        float burst = M.smooth(1.2f, 2.2f, t);
        if (burst <= 0) return;
        g.glow(cx, cy, 90 + 260 * burst, M.alpha(0xFF5AE4FF, 0.75f * burst), true); // 雷心要崩了
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        int tick = (int) (age * 20);
        for (int i = 0; i < 7; i++) {
            float an = M.hash(tick * 3 + i) * M.TAU, r = (90 + 320 * M.hash(tick * 7 + i)) * burst;
            game.gear.bolt(m, cx, cy, cx + M.cos(an) * r, cy + M.sin(an) * r * 0.8f, tick * 5 + i, 24, 5 * burst, M.alpha(0xFFC8FBFF, burst));
        }
        m.end();
        g.lumen(false);
    }

    /** 雷心往外蹿的细电 */
    private void arcs(Gfx g, float sx, float sy, float cx, float cy, float hot) {
        int tick = (int) (age * 14);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        int n = 2 + (int) (hot * 6);
        for (int i = 0; i < n; i++) {
            float ang = M.hash(tick * 3 + i) * M.TAU, r = 40 + (60 + 150 * hot) * M.hash(tick * 7 + i);
            game.gear.bolt(m, cx, cy, cx + M.cos(ang) * r, cy + M.sin(ang) * r * 0.8f, tick * 5 + i, 8 + 14 * hot, 2.2f + 1.4f * hot, M.alpha(0xFF9AF4FF, 0.55f + 0.4f * hot));
        }
        if (crackle > 0.2f) for (int i = 0; i < 3; i++) { // 蓄雷：电往帆顶和天上爬
            float tx = sx + (i - 1) * 196 + 30 * M.sin(age * 7 + i), ty = sy - 248 - 40 * M.hash(tick + i);
            game.gear.bolt(m, cx, cy, tx, ty, tick * 11 + i, 30, 3.4f, M.alpha(0xFFC8FBFF, 0.8f * crackle));
            game.gear.bolt(m, tx, ty, tx + 80 * (M.hash(tick + i * 9) - 0.5f), -40, tick * 13 + i, 34, 2.4f, M.alpha(0xFF9AF4FF, 0.6f * crackle));
        }
        m.end();
        g.lumen(false);
    }

    // ---------------------------------------------------------------- 锚、链、刀光

    private final float[] links = new float[Gear.LINKS * 2];

    @Override
    void drawNear(Gfx g, View v) {
        if (struck > 0) slash(g, v);
        if (state != FIGHT || act != ANCHOR) return;
        float hawseX = v.sx(x - 3.05f * U, 0), hawseY = v.sy(y - 0.9f * U, 0);
        if (at < wind) {
            throwing(g, v, hawseX, hawseY);
            return;
        }
        if (anchor == null) return;
        float a = tether == 1 ? 1 : broke / 0.6f;
        if (a <= 0.01f) return;
        float axs = v.sx(ax, 0), ays = v.sy(foot, 0);
        // 砸进地里的锚
        g.glow(axs, ays - 50, 150, M.alpha(0xFF12233A, 0.65f * a), false);
        g.glow(axs, ays - 40, 120, M.alpha(0xFF2AA8D0, 0.55f * a), false);
        sprite(g, axs, v.sy(foot + EYE + 10, 0), 0.06f, a);
        // 链子：从锚环到链头，再顺着坡一直到雷心
        float cx = v.sx(x + CORE_DX, 0), cy = v.sy(y + CORE_DY, 0), sag = tether == 1 ? 0 : (1 - a) * 260;
        links[0] = axs;
        links[1] = v.sy(foot + EYE, 0) + sag * 0.3f;
        for (int i = 1; i < Gear.LINKS; i++) {
            float q = (i - 1) / (Gear.LINKS - 2f), wx = ax + ASIDE + LINK * q;
            links[i * 2] = M.lerp(v.sx(wx, 0), cx, tether == 1 ? M.smooth(0.9f, 1, q) : 0);
            links[i * 2 + 1] = M.lerp(v.sy(foot + FOOT + LINK * SLOPE * q, 0), cy, tether == 1 ? M.smooth(0.9f, 1, q) : 0) + 4 + sag * q * (1 - q) * 3 + sag * 0.5f * q;
        }
        game.gear.chain(g, links, Gear.LINKS, 52, M.alpha(0xFF0A1220, 0.85f * a)); // 先垫一道深的，链环才跳得出来
        game.gear.chain(g, links, Gear.LINKS, 36, M.alpha(0xFFE4F0FF, a));
        if (tether != 1) return;
        // 能踩：一道亮沿着链子往上爬，链头一圈招呼人跳上来
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 3; i++) {
            float q = (game.worldTime * 1.3f + i / 3f) % 1, u = Math.min(1, q + 0.16f), x0 = ax + ASIDE + LINK * q, x1 = ax + ASIDE + LINK * u;
            int c = M.alpha(0xFF9AF4FF, 0.9f * M.sin(M.PI * q));
            m.line(v.sx(x0, 0), v.sy(foot + FOOT + LINK * SLOPE * q + 8, 0), v.sx(x1, 0), v.sy(foot + FOOT + LINK * SLOPE * u + 8, 0), 1, 6, c & 0xFFFFFF, c);
        }
        m.line(v.sx(ax + ASIDE, 0), v.sy(foot + FOOT + 7, 0), v.sx(ax + ASIDE + LINK, 0), v.sy(foot + FOOT + LINK * SLOPE + 7, 0), 2.4f, 2.4f, 0x8C6AE8FF, 0x8C6AE8FF);
        m.end();
        g.lumen(false);
        if (!riding) {
            float px = v.sx(ax + ASIDE + 24, 0), py = v.sy(foot + FOOT + 36, 0), beat2 = (game.worldTime * 2.2f) % 1;
            m.begin(g);
            m.arc(px, py, 20 + 30 * beat2, 4, 0, M.TAU, false, M.alpha(0xFF9AF4FF, 1 - beat2));
            for (int i = 0; i < 2; i++) { // 两个朝右上的尖角
                float ox = px - 6 + i * 20, oy = py - 40 - i * 8;
                m.line(ox - 14, oy - 2, ox, oy, 5, 0xFFE8FFFF);
                m.line(ox - 2, oy + 14, ox, oy, 5, 0xFFE8FFFF);
            }
            m.end();
        }
    }

    private void sprite(Gfx g, float x, float y, float turn, float a) {
        Puppet d = game.puppet.begin(g, Puppet.SHIP, x, y, U);
        d.outline = 2.2f;
        d.alpha = a;
        float k = TALL_ANCHOR / (d.height(ChiefArt.A_ANCHOR) * U);
        d.at(0, 0, turn, k, k);
        d.put(ChiefArt.A_ANCHOR, 1);
        d.end();
    }

    /** 抬手：地上先画出落点，锚在船腹下越荡越急，最后一瞬甩出去 */
    private void throwing(Gfx g, View v, float hawseX, float hawseY) {
        float u = M.clamp(at / wind, 0, 1), tx = game.hero.x + lead, ty = game.road.hill(tx);
        if (ty <= Road.NONE) ty = game.footing;
        float px = v.sx(tx, 0), py = v.sy(ty, 0), a = M.smooth(0, 0.2f, u) * (0.5f + 0.5f * u), sharp = M.smooth(wind - Skim.READY, wind, at);
        g.glow(px, py - 8, 70 + 50 * u, M.alpha(0xFF2AA8D0, 0.5f * a), false);
        Mesh m = game.mesh.begin(g);
        m.push();
        m.at(px, py, 0, 1, 0.24f);
        m.arc(0, 0, 150 - 90 * u, 8, 0, M.TAU, false, M.alpha(0xFF6AE8FF, a));
        m.arc(0, 0, 52, 5 + 5 * sharp, 0, M.TAU, false, M.alpha(0xFFE8FFFF, a));
        m.pop();
        for (int i = 0; i < 6; i++) { // 往下指的虚线：有多高，跳多高
            float y0 = py - 12 - i * 30;
            m.line(px, y0, px, y0 - 16, 3, M.alpha(0xFFE8FFFF, a * (1 - i / 7f)));
        }
        m.end();
        float q = M.smooth(wind - 0.34f, wind, at), swing = (1 - q) * 0.5f * M.sin(at * (6 + 8 * u)) * u;
        float x1 = M.lerp(hawseX + M.sin(swing) * 90, px, q), y1 = M.lerp(hawseY + M.cos(swing) * 90, v.sy(ty + EYE + 10, 0), q) - 190 * M.sin(M.PI * q);
        links[0] = hawseX;
        links[1] = hawseY;
        for (int i = 1; i < 12; i++) {
            float s = i / 11f;
            links[i * 2] = M.lerp(hawseX, x1, s);
            links[i * 2 + 1] = M.lerp(hawseY, y1, s) + 40 * (1 - q) * s * (1 - s);
        }
        game.gear.chain(g, links, 12, 14, 0xFFB8C8DC);
        sprite(g, x1, y1, -swing + 1.6f * q * (1 - q), 1);
    }

    private void slash(Gfx g, View v) {
        float u = 1 - struck / 0.34f, cx = v.sx(x + CORE_DX, 0), cy = v.sy(y + CORE_DY, 0), fade = M.smooth(1, 0.5f, u);
        g.glow(cx, cy, 150 * fade + 30, M.alpha(0xFF6AE8FF, 0.7f * fade), true);
        game.gear.slash(g, cx, cy, 190, 120, 2.4f, -4.2f, 0xFF2AB8E8, 0xFFF4FFFF, M.smooth(0, 0.35f, u), fade);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        float len = 420 * M.smooth(0, 0.3f, u);
        m.line(cx - len, cy + len * 0.45f, cx + len, cy - len * 0.45f, 1, 12 * fade, 0x00FFFFFF, M.alpha(0xFFFFFFFF, fade));
        for (int i = 0; i < 5; i++) game.gear.bolt(m, cx, cy, cx + M.cos(i * 1.3f + 0.4f) * len * 0.6f, cy + M.sin(i * 1.3f + 0.4f) * len * 0.45f, (int) (age * 20) + i, 24, 4 * fade, M.alpha(0xFF9AF4FF, fade));
        m.end();
        g.lumen(false);
    }
}
