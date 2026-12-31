package io.github.capsopasme.decay.game;

/**
 * 芥子园：浮在星海上的一座小院，地形和机关都在这儿。坐标是真实坐标（x 0..3600，院子的地面是 0）。
 *
 * 左半场 [200,1800)：院墙、跷跷板、秋千；右半场 [1800,3400)：大树、树屋、晾衣绳、井。两头各一扇院门，出左进右。
 * 左右两半可以整个对调，所以每样东西都记着自己属于哪一半，画和判定都加上那一半眼下挪了多少（{@link #ox}）。
 */
final class Yard {
    static final float WIDE = 3600, FOLD = 1800, L = 200, R = 3400, BLOCK = 400;
    static final int BLOCKS = 8;
    static final float GATE_L = 95, GATE_R = 3505;

    final World world = new World(-60, WIDE + 60, -900);

    /** 两半场各自挪了多少（横、竖） */
    final float[] ox = new float[2], oy = new float[2];
    boolean swapped;
    /** 正在对调：过了几成；负数就是没有 */
    float folding = -1;

    /** 一块地：0 好好的，1 正被收走，2 没了，3 正落回来 */
    static final int WHOLE = 0, RISING = 1, AWAY = 2, FALLING = 3;

    final class Block {
        int i, state;
        float t, seed;
        /** 被指头弹裂了几道 */
        int crack;
        float crackAge = 9;
        /** 收进珠子里的时候往哪儿去（真实坐标） */
        float toX, toY;
        World.Mass mass;

        float x() {
            return L + BLOCK * i + ox[half()];
        }

        int half() {
            return i < BLOCKS / 2 ? 0 : 1;
        }

        float mid() {
            return x() + BLOCK / 2;
        }
    }

    final Block[] blocks = new Block[BLOCKS];

    // ---- 会动的几样
    /** 秋千 */
    static final float SWING_X = 1560, BEAM = 338, ROPE = 268;
    float swing, swingV;
    final World.Mass seat;
    /** 跷跷板：角度大于 0 是右头翘 */
    static final float SAW_X = 1130, SAW_Y = 88, SAW_R = 226, SAW_MOST = 0.36f;
    float saw = 0.2f, sawV;
    final World.Mass plank;
    /** 井 */
    static final float WELL_X = 3300, WELL_Y = 118;
    final World.Mass rim;
    float wellGlow;
    /** 床单 */
    static final float[] SHEET_X = {2966, 3056, 3146};
    static final float LINE_Y = 226;
    final World.Mass[] sheets = new World.Mass[3];
    private final float[] sheetV = new float[3], sheetD = new float[3];
    /** 门亮起来几成 */
    float gateGlow;

    /** 能藏人的几样家什 */
    static final int PROPS = 5;
    static final float[] PROP_X = {330, 860, 1440, 1980, 2600};
    private static final int[] PROP_ART = {YardArt.VAT0, YardArt.BASKET, -YardArt.T_TUB, YardArt.VAT1, -YardArt.T_BOX};
    static final float[] PROP_K = {0.70f, 0.96f, 0.72f, 0.70f, 0.66f}, PROP_H = {150, 156, 138, 150, 124}, PROP_W = {58, 62, 66, 58, 74};
    final float[] propShake = new float[PROPS], propGone = new float[PROPS], propHop = new float[PROPS];

    private final World.Mass[] all;
    private final float[] base0, base1;
    private final int[] halfOf;

    /** 院子歪了多少（弧度，正的是右边低） */
    float tilt;
    float clock;

    final Puppet p;
    private static final int YARD = 0, TOYS = 1;
    private final Tex far, far2, mid;

    Yard(Assets.Loader l) {
        p = new Puppet(l, new String[]{"y_yard", "y_toys"}, new float[][][]{YardArt.YARD, YardArt.TOYS});
        far = l.load("y_far");
        far2 = l.load("y_far2");
        mid = l.load("y_mid");
        world.slab(World.ROCK, -200, L, 0, 150);
        world.slab(World.ROCK, R, WIDE + 200, 0, 150);
        for (int i = 0; i < BLOCKS; i++) {
            Block b = blocks[i] = new Block();
            b.i = i;
            b.seed = M.hash(i * 31 + 5);
            b.mass = world.slab(World.ROCK, L + BLOCK * i, L + BLOCK * (i + 1), 0, 150);
        }
        world.slab(World.LEDGE, 228, 892, 198, 0); // 墙头
        plank = world.slab(World.LEDGE, SAW_X - SAW_R, SAW_X + SAW_R, SAW_Y, 0);
        seat = world.slab(World.LEDGE, SWING_X - 52, SWING_X + 52, BEAM - ROPE, 0);
        shape(world.slab(World.LEDGE, 1822, 2012, 392, 0), 384, 398, 400);
        world.slab(World.LEDGE, 2012, 2068, 242, 0); // 树干上两截断枝
        world.slab(World.LEDGE, 2234, 2292, 214, 0);
        shape(world.slab(World.LEDGE, 2222, 2420, 360, 0), 352, 372, 384);
        shape(world.slab(World.LEDGE, 1900, 2330, 790, 0), 742, 800, 812, 796, 740); // 树冠
        world.slab(World.LEDGE, HUT_X + 4, HUT_X + 560, HUT_Y, 0);
        shape(world.slab(World.LEDGE, HUT_X + 112, HUT_X + 504, 700, 0), 606, 672, 738, 690, 614); // 屋顶
        for (int i = 0; i < 3; i++) sheets[i] = world.slab(World.ROT, SHEET_X[i] - 45, SHEET_X[i] + 45, LINE_Y, 0);
        rim = world.slab(World.LEDGE, WELL_X - 92, WELL_X - 56, WELL_Y, 0);
        world.slab(World.LEDGE, WELL_X + 56, WELL_X + 92, WELL_Y, 0);
        world.restack();
        int n = world.list.size();
        all = world.list.toArray(new World.Mass[0]);
        base0 = new float[n];
        base1 = new float[n];
        halfOf = new int[n];
        for (int i = 0; i < n; i++) {
            base0[i] = all[i].x0;
            base1[i] = all[i].x1;
            halfOf[i] = i < 2 ? -1 : (all[i].x0 + all[i].x1) / 2 < FOLD ? 0 : 1;
        }
    }

    static final float HUT_X = 2300, HUT_Y = 470;

    private static void shape(World.Mass m, float... y) {
        for (int i = 0; i < m.top.length; i++) {
            float u = i / (m.top.length - 1f) * (y.length - 1);
            int k = Math.min(y.length - 2, (int) u);
            m.top[i] = M.lerp(y[k], y[k + 1], u - k);
        }
    }

    void clear() {
        swapped = false;
        folding = -1;
        ox[0] = ox[1] = oy[0] = oy[1] = 0;
        for (Block b : blocks) {
            b.state = WHOLE;
            b.t = 0;
            b.crack = 0;
            b.crackAge = 9;
        }
        swing = 0.12f;
        swingV = tilt = 0;
        saw = 0.2f;
        sawV = 0;
        java.util.Arrays.fill(propShake, 0);
        java.util.Arrays.fill(propGone, 0);
        java.util.Arrays.fill(propHop, 0);
        for (World.Mass m : sheets) {
            m.gone = -1;
            m.worn = 0;
        }
        lay();
    }

    /** 这个横坐标眼下归哪一半 */
    int halfAt(float x) {
        return x < FOLD == !swapped ? 0 : 1;
    }

    /** 原来在 x 的东西，现在在哪儿 */
    float now(float x) {
        return x < L || x > R ? x : x + ox[x < FOLD ? 0 : 1];
    }

    /** 眼下 x 处，原来是哪儿 */
    float was(float x) {
        return x < L || x > R ? x : x - ox[halfAt(x)];
    }

    /** 站着的地方在哪一块上；院门底下的石槛给 null */
    Block at(float x) {
        for (Block b : blocks) if (x >= b.x() && x < b.x() + BLOCK) return b;
        return null;
    }

    /** 实心的几块挪动、拿走以后，把判定重新摆好 */
    void lay() {
        for (int i = 0; i < all.length; i++) {
            float d = halfOf[i] < 0 ? 0 : ox[halfOf[i]];
            all[i].x0 = base0[i] + d;
            all[i].x1 = base1[i] + d;
        }
        for (Block b : blocks) b.mass.gone = b.state == WHOLE && !lost[b.i] ? -1 : 1;
        seats();
        world.restack();
    }

    /** 最后一段里，再也不回来的那几块 */
    final boolean[] lost = new boolean[BLOCKS];

    private void seats() {
        float d = ox[0], x = SWING_X + d + ROPE * M.sin(swing), y = BEAM - ROPE * M.cos(swing);
        seat.x0 = x - 52;
        seat.x1 = x + 52;
        java.util.Arrays.fill(seat.top, y);
        for (int i = 0; i < plank.top.length; i++) plank.top[i] = SAW_Y + (Math.min(plank.x0 + i * World.STEP, plank.x1) - SAW_X - d) * (float) Math.tan(saw);
    }

    /** 秋千板此刻走多快 */
    float seatVX() {
        return ROPE * M.cos(swing) * swingV;
    }

    float seatVY() {
        return ROPE * M.sin(swing) * swingV;
    }

    float seatX() {
        return SWING_X + ox[0] + ROPE * M.sin(swing);
    }

    float seatY() {
        return BEAM - ROPE * M.cos(swing);
    }

    /** 脚下的东西带着人走了多少（这一步） */
    float carry;

    /**
     * @param feet 主角脚下；px 他的真实横坐标；push 他在秋千上往哪边使劲
     * @param kidX 小孩踩在跷跷板上哪儿，没踩着给 NaN
     */
    void step(float dt, World.Mass feet, float px, float push, float kidX) {
        clock += dt;
        carry = 0;
        for (Block b : blocks) {
            b.t += dt;
            b.crackAge += dt;
            if (b.state == RISING && b.t > 0.55f) {
                b.state = AWAY;
                b.t = 0;
            } else if (b.state == FALLING && b.t > 0.34f) {
                b.state = WHOLE;
                b.t = 0;
                lay();
            }
        }
        float x0 = seatX();
        boolean on = feet == seat;
        // 站在秋千上顺着它的势蹬一脚，越荡越高
        float pump = on && push != 0 ? push * (swingV * push > -0.3f ? 3.2f : 1.2f) : 0;
        if (0.5f * swingV * swingV + 9.2f * (1 - M.cos(swing)) > 2.8f && pump * swingV > 0) pump = 0; // 再高就蹭到跷跷板了
        swingV += (-9.2f * M.sin(swing - tilt * 0.8f) + pump - swingV * (on ? 0.10f : 0.55f)) * dt;
        swing = M.clamp(swing + swingV * dt, -1.15f, 1.15f);
        if (Math.abs(swing) >= 1.15f) swingV *= -0.2f;
        if (on) carry = seatX() - x0;
        float load = -saw * 0.9f;
        if (feet == plank) load -= 7.5f * (px - SAW_X - ox[0]) / SAW_R;
        if (kidX == kidX) load -= 9.5f * (kidX - SAW_X - ox[0]) / SAW_R;
        if (feet != plank && kidX != kidX) load += saw > 0 ? 1.4f : -1.4f; // 没人的时候总有一头沉着
        sawV += (load - sawV * 2.2f) * dt * 3;
        saw += sawV * dt;
        if (Math.abs(saw) > SAW_MOST) {
            saw = SAW_MOST * Math.signum(saw);
            sawV *= -0.18f;
        }
        seats();
        for (int i = 0; i < 3; i++) {
            float want = feet == sheets[i] ? 26 + 16 * sheets[i].worn : 0;
            sheetV[i] += ((want - sheetD[i]) * 160 - sheetV[i] * 9) * dt;
            sheetD[i] += sheetV[i] * dt;
            if (sheets[i].here()) java.util.Arrays.fill(sheets[i].top, LINE_Y - sheetD[i]);
        }
        for (int i = 0; i < PROPS; i++) {
            propShake[i] = Math.max(0, propShake[i] - dt * 1.7f);
            propGone[i] = propGone[i] > 0 ? Math.max(0, propGone[i] - dt) : 0;
            propHop[i] = M.approach(propHop[i], 0, 9, dt);
        }
        wellGlow = M.approach(wellGlow, 0, 1.6f, dt);
        gateGlow = M.approach(gateGlow, 0, 1.6f, dt);
    }

    /** 跷跷板这一头被重重砸了一下：另一头弹起来 */
    void slamSaw(float x) {
        sawV = -Math.signum(x - SAW_X - ox[0]) * 11;
    }

    /** x 处不高于 most 的最高落脚面（真实坐标，悬台也算） */
    float floor(float x, float most) {
        float best = World.NONE;
        for (int i = 0; i < world.list.size(); i++) {
            World.Mass m = world.list.get(i);
            if (x < m.x0 || x > m.x1 || !m.here()) continue;
            float t = m.topAt(x);
            if (t <= most && t > best) best = t;
        }
        return best;
    }

    float propX(int i) {
        return now(PROP_X[i]);
    }

    // ================================================================ 画

    private final float[] xy = new float[8], uv = new float[8];
    private final int[] col = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    void image(Gfx g, Tex t, float u0, float v0, float u1, float v1, float l, float top, float r, float b, int above, int below) {
        xy[0] = xy[4] = l;
        xy[2] = xy[6] = r;
        xy[1] = xy[3] = top;
        xy[5] = xy[7] = b;
        uv[0] = uv[4] = u0;
        uv[2] = uv[6] = u1;
        uv[1] = uv[3] = v0;
        uv[5] = uv[7] = v1;
        col[0] = col[1] = above;
        col[2] = col[3] = below;
        g.tris(t, xy, uv, col, 4, QUAD, 6, 0, false);
    }

    /** 天和远处的岛。cx 是镜头正中对着的世界横坐标，lift 是镜头升了多高，night 是换成须弥那片天几成 */
    void sky(Gfx g, Mesh m, float w, float h, float cx, float lift, float zoom, float night) {
        float k = Math.max(w * 1.16f / 1672, h * 1.18f / 941) * (0.94f + 0.06f * zoom);
        float pw = 1672 * k, ph = 941 * k, sway = (cx - WIDE / 2) * 0.055f;
        float l = w / 2 - pw / 2 - M.clamp(sway, -(pw - w) / 2, (pw - w) / 2), t = h - ph + M.clamp(lift * 0.05f, 0, ph - h);
        if (night < 1) image(g, far, 0, 0, 1672, 941, l, t, l + pw, t + ph, -1, -1);
        if (night > 0.01f) image(g, far2, 0, 0, 1672, 941, l, t, l + pw, t + ph, M.alpha(-1, night), M.alpha(-1, night));
        m.begin(g);
        for (int i = 0; i < 46; i++) { // 星星眨眼
            float a = 0.35f + 0.65f * M.noise(clock * (0.6f + M.hash(i) * 1.4f) + i * 9), x = l + pw * M.hash(i * 7 + 1), y = t + ph * 0.62f * M.hash(i * 7 + 2), r = 0.8f + 1.7f * M.hash(i * 7 + 3);
            m.haze(x, y, r * 3.2f, r * 3.2f, M.alpha(0xFFFFF2DC, 0.42f * a));
            m.disc(x, y, r * 0.6f, M.alpha(-1, 0.8f * a));
        }
        m.end();
    }

    /** 院墙外头那条街。x 是它左缘落在画面哪里 */
    void street(Gfx g, float w, float cx, float ground, float zoom, float night) {
        float k = 1.34f * zoom, pw = 1672 * k, l = w / 2 - pw / 2 - (cx - WIDE / 2) * 0.32f * zoom, b = ground + 74 * zoom;
        int c = M.mix(0xFFC8B4C4, 0xFF6A6AA8, night), d = M.mix(0xFF8A7CA0, 0xFF3C3C70, night);
        slab(g, 0, 1672, l, l + pw, b, k, c, d);
        if (l > -220) slab(g, (l + 220) / k, 0, -220, l, b, k, c, d); // 不够宽就照着边翻过去接一段
        if (l + pw < w + 220) slab(g, 1672 - (w + 220 - l - pw) / k, 1672, w + 220, l + pw, b, k, c, d);
    }

    /** 街的一段：脚底下化进夜气里，地缺了一块也不露硬边 */
    private void slab(Gfx g, float u0, float u1, float l, float r, float b, float k, int c, int d) {
        int m = M.mix(c, d, 0.80f);
        image(g, mid, u0, 0, u1, 430, l, b - 537 * k, r, b - 107 * k, c, m);
        image(g, mid, u0, 430, u1, 537, l, b - 107 * k, r, b, m, d & 0xFFFFFF);
    }

    private void on(Gfx g, View v, int sheet, float x, float y) {
        p.begin(g, sheet, v.sx(x, 0), v.sy(y, 0), 1);
        p.rimGain = 0;
        p.wash = wash;
    }

    /** 整座院子染一层色 */
    int wash = -1;

    private void put(Gfx g, View v, int part, float x, float y, float k, float rot, float a) {
        boolean toy = part < 0;
        on(g, v, toy ? TOYS : YARD, x, y);
        p.alpha = a;
        p.at(0, 0, rot, k, k);
        p.put(toy ? -part : part);
        p.end();
    }

    private static final class Leaves implements Puppet.Warp {
        float t, amp, from, tall;

        @Override
        public void bend(float[] q) {
            float w = M.clamp((q[1] - from) / tall, 0, 1);
            q[0] += amp * w * w * (M.sin(t * 0.9f + q[1] * 0.004f) + 0.5f * M.sin(t * 2.1f + q[0] * 0.011f));
            q[1] += amp * 0.35f * w * M.sin(t * 1.7f + q[0] * 0.013f);
        }
    }

    private final Leaves leaves = new Leaves();

    interface Looming {
        void run(Gfx g, View v, int half);
    }

    /** 家什后头那一层（捉迷藏时投在墙上的影子） */
    Looming looming;

    /** 身后的东西：墙、树、树屋、秋千架、家什、门（同图集合批 + 视锥剔除，大幅降低 Draw Call） */
    void back(Gfx g, View v, Mesh m, float left, float right, float hidden) {
        for (int h = 0; h < 2; h++) {
            g.save();
            g.translate(ox[h], -oy[h]);
            float a = folding >= 0 ? 0.92f : 1;
            if (h == 0) {
                boolean wVis = seen(560, 420, h, left, right);
                boolean fVis = seen(SWING_X, 260, h, left, right);
                if (wVis || fVis) {
                    m.begin(g);
                    if (wVis) m.haze(v.sx(560, 0), v.sy(-6, 0), 380, 15, M.alpha(0xC0181024, 0.5f));
                    if (fVis) m.haze(v.sx(SWING_X, 0), v.sy(-6, 0), 190, 15, M.alpha(0xC0181024, 0.35f));
                    m.end();
                }
                if (wVis) put(g, v, YardArt.WALL, 560, 0, 1, 0, a);
                if (seen(640, 220, h, left, right)) put(g, v, YardArt.WOOD, 640, -4, 0.52f, 0, a);
                if (fVis) {
                    on(g, v, YARD, SWING_X, 0);
                    p.put(YardArt.FRAME);
                    p.end();
                }
            } else {
                boolean tVis = seen(2150, 520, h, left, right);
                boolean hutVis = seen(HUT_X + 260, 420, h, left, right);
                boolean lampVis = seen(2452, 220, h, left, right);
                if (tVis) shadow(m, g, v, 2150, 330, 0.6f);
                if (tVis) {
                    on(g, v, YARD, 2140, -8);
                    leaves.t = clock;
                    leaves.amp = 9;
                    leaves.from = 330;
                    leaves.tall = 560;
                    p.grid(YardArt.TREE, 13, 12, leaves);
                    p.end();
                }
                if (hutVis) {
                    on(g, v, YARD, HUT_X, HUT_Y);
                    p.put(YardArt.HUT);
                    p.end();
                    put(g, v, YardArt.LEAF0, HUT_X + 296, HUT_Y - 196, 0.72f, 0.03f * M.sin(clock * 0.9f), a);
                    put(g, v, YardArt.LEAF1, HUT_X + 120, HUT_Y - 118, 0.56f, 0.04f * M.sin(clock * 1.1f + 1), a);
                }
                if (seen(2790, 220, h, left, right)) put(g, v, YardArt.TRIKE, 2790, -6, 0.50f, 0, a);
                if (lampVis) put(g, v, YardArt.LAMP, 2452, 0, 1.35f, 0, a);
                if (seen(2912, 160, h, left, right)) put(g, v, YardArt.POLE_L, 2912, -4, 0.70f, 0.02f, a);
                if (seen(3200, 160, h, left, right)) put(g, v, YardArt.POLE_R, 3200, -4, 0.62f, -0.01f, a);
                if (seen(WELL_X, 240, h, left, right)) put(g, v, YardArt.WELL, WELL_X, -4, 1.12f, 0, a);
                if (hutVis) glow(g, v, HUT_X + 118, HUT_Y + 96, 110, 0xFFFF9A3A, 0.30f + 0.06f * M.noise(clock * 6));
                if (lampVis) {
                    glow(g, v, 2452 + 58, 62, 80, 0xFFFFA040, 0.42f + 0.08f * M.noise(clock * 7 + 2452));
                    glow(g, v, 2452 + 58, 62, 260, 0xFFFF9A4A, 0.16f);
                }
            }
            if (looming != null) looming.run(g, v, h);
            // 批量画本半场可见家什影子 -> YARD 家什 -> TOYS 家什，避免交错打断合批
            boolean anyProp = false;
            for (int i = 0; i < PROPS; i++) {
                if ((PROP_X[i] < FOLD ? 0 : 1) == h && propGone[i] <= 0 && seen(PROP_X[i], 150, h, left, right)) {
                    if (!anyProp) { m.begin(g); anyProp = true; }
                    m.haze(v.sx(PROP_X[i], 0), v.sy(-6, 0), PROP_W[i] * 1.5f, 15, M.alpha(0xC0181024, 0.6f));
                }
            }
            if (anyProp) {
                m.end();
                for (int pass = 0; pass < 2; pass++) {
                    for (int i = 0; i < PROPS; i++) {
                        if ((PROP_X[i] < FOLD ? 0 : 1) != h || propGone[i] > 0 || !seen(PROP_X[i], 150, h, left, right)) continue;
                        if ((PROP_ART[i] < 0) != (pass == 1)) continue;
                        float x = PROP_X[i], s = propShake[i], j = s * M.sin(clock * 46) * 0.055f;
                        put(g, v, PROP_ART[i], x + 60 * j, -4 + propHop[i] + 7 * Math.abs(M.sin(clock * 23)) * s, PROP_K[i], j, a);
                    }
                }
            }
            g.restore();
        }
        if (GATE_L + 220 > left && GATE_L - 220 < right) gate(g, v, m, GATE_L, YardArt.GATE_L);
        if (GATE_R + 220 > left && GATE_R - 220 < right) gate(g, v, m, GATE_R, YardArt.GATE_R);
    }

    private boolean seen(float x, float half, int h, float left, float right) {
        x += ox[h];
        return x + half > left && x - half < right;
    }

    private void shadow(Mesh m, Gfx g, View v, float x, float half, float a) {
        m.begin(g).haze(v.sx(x, 0), v.sy(-6, 0), half, 15, M.alpha(0xC0181024, a));
        m.end();
    }

    private void glow(Gfx g, View v, float x, float y, float r, int c, float a) {
        g.glow(v.sx(x, 0), v.sy(y, 0), r, M.alpha(c, a), true);
    }

    private void lamp(Gfx g, View v, float x, float y, float a) {
        put(g, v, YardArt.LAMP, x, y, 1.35f, 0, a);
        glow(g, v, x + 58, y + 62, 80, 0xFFFFA040, 0.42f + 0.08f * M.noise(clock * 7 + x));
        glow(g, v, x + 58, y + 62, 260, 0xFFFF9A4A, 0.16f);
    }

    /** 门洞里是一层水一样的星光：从这头出去就从那头进来 */
    private void gate(Gfx g, View v, Mesh m, float x, int part) {
        float l = v.sx(x - 74, 0), r = v.sx(x + 74, 0), t = v.sy(246, 0), b = v.sy(4, 0), k = 0.55f + 0.45f * gateGlow;
        m.begin(g);
        m.quad(l, t, r, t, r, b, l, b, M.alpha(0xFF2A2C6C, 0.72f), M.alpha(0xFF2A2C6C, 0.72f), M.alpha(0xFF6A5CC0, 0.55f), M.alpha(0xFF6A5CC0, 0.55f));
        for (int i = 0; i < 9; i++) {
            float u = M.hash(i * 3 + 1), w = (clock * (0.10f + 0.12f * M.hash(i * 5)) + M.hash(i * 7)) % 1, px = M.lerp(l + 6, r - 6, u), py = M.lerp(b, t, w), a = M.sin(w * M.PI);
            m.haze(px, py, 9, 9, M.alpha(0xFFBFD0FF, 0.7f * a * k));
        }
        for (int i = 0; i < 3; i++) {
            float w = (clock * 0.35f + i / 3f) % 1, y = (t + b) / 2;
            m.arc((l + r) / 2, y, 20 + 90 * w, 5 * (1 - w), 0, M.TAU, false, M.alpha(0xFFC8C4FF, 0.30f * (1 - w) * k));
        }
        m.end();
        if (gateGlow > 0.02f) g.glow((l + r) / 2, (t + b) / 2, 210, M.alpha(0xFF9AA4FF, 0.8f * gateGlow), true);
        put(g, v, part, x, -4, 1, 0, 1);
    }

    /** 一件家什。藏着人的时候偶尔一抖 */
    void prop(Gfx g, View v, Mesh m, int i, float a) {
        float x = PROP_X[i], s = propShake[i], j = s * M.sin(clock * 46) * 0.055f;
        shadow(m, g, v, x, PROP_W[i] * 1.5f, 0.6f);
        put(g, v, PROP_ART[i], x + 60 * j, -4 + propHop[i] + 7 * Math.abs(M.sin(clock * 23)) * s, PROP_K[i], j, a);
    }

    /** 家什的黑影 */
    void shade(Gfx g, int i, float a) {
        int part = PROP_ART[i];
        p.begin(g, part < 0 ? TOYS : YARD, 0, 0, 1);
        p.rimGain = 0;
        p.wash = 0xFF0C0818;
        p.alpha = a;
        p.at(0, 0, 0, PROP_K[i], PROP_K[i]);
        p.put(part < 0 ? -part : part);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    Tex tex(int i) {
        return i == 0 ? far : i == 1 ? far2 : mid;
    }

    /** 碎在地上的那堆 */
    void wreckage(Gfx g, View v, int i, float a) {
        put(g, v, i == 1 || i == 4 ? YardArt.WRECK1 : YardArt.WRECK0, propX(i), -6, 0.55f, 0, a);
    }

    /** 脚下的地，一块一块画：被收走的那块先浮起来、缩小，往他手里的珠子去 */
    void ground(Gfx g, View v, Mesh m, float left, float right) {
        for (int i = 0; i < 2; i++) { // 两头门槛，再往外就是断崖
            float x = i == 0 ? -200 : R;
            soil(g, v, i == 0 ? 2 : 1, x, 0, 1, 0, 1);
            on(g, v, YARD, i == 0 ? -200 : WIDE + 200, 0);
            p.put(i == 0 ? YardArt.LIP_L : YardArt.LIP_R);
            p.end();
        }
        if (folding >= 0) for (int h = 0; h < 2; h++) { // 对调的那一阵，两半的四个断头，还有门槛朝里的两个
            float x = (h == 0 ? L : FOLD) + ox[h];
            edge(g, v, x, oy[h], true);
            edge(g, v, x + 1600, oy[h], false);
            edge(g, v, h == 0 ? L : R, 0, h != 0);
        }
        for (Block b : blocks) {
            int h = b.half();
            if (lost[b.i] && b.state == WHOLE) {
                lips(g, v, b);
                continue;
            }
            float x = b.x(), y = oy[h], t = b.t;
            if (b.state == WHOLE) {
                if (x < right && x + BLOCK > left) soil(g, v, b.i % 3, x, y, 1, 0, 1);
                continue;
            }
            lips(g, v, b);
            if (b.state == RISING) {
                float u = M.smooth(0, 0.55f, t), q = 1 - 0.93f * u * u, mx = M.lerp(b.mid(), b.toX, u * u), my = M.lerp(-60, b.toY, u) + 160 * M.sin(u * M.PI);
                chunk(g, v, b, mx, my, q, 2.2f * u * (b.seed - 0.5f), 1);
            } else if (b.state == FALLING) {
                float u = t / 0.34f;
                chunk(g, v, b, b.mid(), M.lerp(900, -60, u * u), 1, 0.10f * (1 - u) * (b.seed - 0.5f), 1);
            }
        }
        // 地裂纹延后到所有土块之后画，避免打断土块图集合批
        for (Block b : blocks) {
            if (!lost[b.i] && b.state == WHOLE && b.crack > 0 && b.x() < right && b.x() + BLOCK > left) crack(g, v, m, b);
        }
    }

    /** 整块地连草带土，心在 (x,y)，放大 k 倍 */
    void chunk(Gfx g, View v, Block b, float x, float y, float k, float rot, float a) {
        on(g, v, YARD, x, y);
        p.alpha = a;
        p.at(0, 0, rot, k, k);
        p.push();
        p.at(-BLOCK / 2, 60, 0);
        p.put(YardArt.SOIL0 + b.i % 3);
        p.at(0, 0, 0);
        p.put(YardArt.LIP_L);
        p.at(BLOCK, 0, 0);
        p.put(YardArt.LIP_R);
        p.pop();
        p.end();
    }

    private void soil(Gfx g, View v, int i, float x, float y, float k, float rot, float a) {
        on(g, v, YARD, x, y);
        p.alpha = a;
        p.put(YardArt.SOIL0 + i);
        p.end();
    }

    /** 断头：left 是左边那个头 */
    private void edge(Gfx g, View v, float x, float y, boolean left) {
        on(g, v, YARD, x, y);
        p.put(left ? YardArt.LIP_L : YardArt.LIP_R);
        p.end();
    }

    /** 空了一块，两边露出断口 */
    private void lips(Gfx g, View v, Block b) {
        float x0 = b.x(), x1 = x0 + BLOCK;
        Block l = at(x0 - 10), r = at(x1 + 10);
        if (folding >= 0) return;
        if (x0 <= L + 1 || l != null && l.state == WHOLE && !lost[l.i]) {
            on(g, v, YARD, x0, oy[b.half()]);
            p.put(YardArt.LIP_R);
            p.end();
        }
        if (x1 >= R - 1 || r != null && r.state == WHOLE && !lost[r.i]) {
            on(g, v, YARD, x1, oy[b.half()]);
            p.put(YardArt.LIP_L);
            p.end();
        }
    }

    /** 地上被弹裂的纹，一次比一次多 */
    private void crack(Gfx g, View v, Mesh m, Block b) {
        float x = v.sx(b.mid(), 0), y = v.sy(-8, 0), hot = M.smooth(1.2f, 0, b.crackAge);
        int c = M.mix(0xFF1C1230, 0xFFD8E4FF, hot);
        m.begin(g);
        for (int i = 0; i < 5 + 4 * b.crack; i++) {
            float a = M.hash(b.i * 97 + i * 13) * M.TAU, r = 40 + 44 * b.crack * (0.6f + 0.4f * M.hash(i * 5 + b.i)), px = x, py = y;
            for (int k = 1; k <= 4; k++) {
                float u = k / 4f, na = a + 0.7f * (M.hash(i * 31 + k * 7 + b.i) - 0.5f), nx = x + M.cos(na) * r * u, ny = y + M.sin(na) * r * u * 0.24f + 6;
                m.line(px, py, nx, ny, 4.6f * (1.1f - u), 4.6f * (0.86f - 0.8f * u), M.alpha(c, 0.9f), M.alpha(c, 0.9f));
                px = nx;
                py = ny;
            }
        }
        m.end();
        if (hot > 0.02f) g.glow(x, y, 260, M.alpha(0xFF9AB4FF, 0.7f * hot), true);
    }

    /** 人身前头的一层：跷跷板、秋千的绳和板、床单、井口前沿、近处的草 */
    void front(Gfx g, View v, Mesh m, float left, float right) {
        for (int h = 0; h < 2; h++) {
            g.save();
            g.translate(ox[h], -oy[h]);
            if (h == 0) {
                if (seen(SAW_X, 260, h, left, right)) put(g, v, YardArt.STAND, SAW_X, -4, 0.75f, 0, 1);
            } else {
                if (seen(3056, 260, h, left, right)) line(g, v, m);
                if (seen(WELL_X, 220, h, left, right)) {
                    shardWell(g, v);
                    if (wellGlow > 0.02f) glow(g, v, WELL_X, WELL_Y, 220, 0xFF9AB8FF, 0.9f * wellGlow);
                }
            }
            g.restore();
        }
    }

    /** 跷跷板、秋千板：人站在上头，得画在人后头 */
    void boards(Gfx g, View v, Mesh m) {
        g.save();
        g.translate(ox[0], -oy[0]);
        shadow(m, g, v, SAW_X, 230, 0.45f);
        on(g, v, YARD, SAW_X, SAW_Y - 6);
        p.at(0, 0, saw, 0.985f, 0.9f);
        p.put(YardArt.PLANK);
        p.end();
        float s = M.sin(swing), c = M.cos(swing);
        on(g, v, YARD, SWING_X, BEAM);
        for (int i = -1; i <= 1; i += 2) {
            p.push();
            p.at(i * 40, 0, swing, 0.86f, ROPE / 276f);
            p.put(YardArt.ROPE);
            p.pop();
        }
        p.at(ROPE * s, -ROPE * c - 4, swing * 0.8f, 0.74f, 0.74f);
        p.put(YardArt.SEAT);
        p.end();
        g.restore();
    }

    private final float[] half = {0, 0.56f, 1, 0.56f, 0, 1, 1, 1};
    private final float[] wellAt = new float[2];

    /** 井口前沿再盖一遍，人落进去才像落进去 */
    private void shardWell(Gfx g, View v) {
        on(g, v, YARD, WELL_X, -4);
        p.at(0, 0, 0, 1.12f, 1.12f);
        p.middle(YardArt.WELL, half, wellAt);
        p.at(wellAt[0], wellAt[1], 0);
        p.shard(YardArt.WELL, half, 1, 1);
        p.end();
    }

    private final class Cloth implements Puppet.Warp {
        int i;
        float dip, wind;

        @Override
        public void bend(float[] q) {
            float w = M.clamp(-q[1] / 210, 0, 1.1f), u = q[0] / 50;
            q[1] -= dip * (1 - 0.5f * u * u) * (1 - 0.35f * w);
            q[0] += w * w * (13 * M.sin(clock * 1.3f + i * 1.4f) + wind) + 4 * w * M.sin(clock * 2.6f - w * 5 + i);
            q[1] += 7 * w * M.sin(clock * 2.0f + u * 2 + i * 2);
            q[2] = 1 - 0.13f * M.sin(clock * 2.6f - w * 5 + i + u * 1.6f) * w;
        }
    }

    private final Cloth cloth = new Cloth();
    /** 有人冲过去带起来的风 */
    float gust;

    private void line(Gfx g, View v, Mesh m) {
        m.begin(g);
        float px = v.sx(2916, 0), py = v.sy(LINE_Y + 26, 0);
        for (int i = 1; i <= 14; i++) {
            float u = i / 14f, x = M.lerp(2916, 3196, u), dip = 10 * M.sin(u * M.PI);
            for (int k = 0; k < 3; k++) dip += sheetD[k] * M.smooth(74, 10, Math.abs(x - SHEET_X[k]));
            float nx = v.sx(x, 0), ny = v.sy(LINE_Y + 26 - 20 * M.smooth(0, 0.18f, u) * M.smooth(1, 0.82f, u) - dip, 0);
            m.line(px, py, nx, ny, 3.4f, 0xFF4A3830);
            m.line(px, py - 1, nx, ny - 1, 1.4f, 0xFFB09070);
            px = nx;
            py = ny;
        }
        m.end();
        for (int i = 0; i < 3; i++) {
            World.Mass s = sheets[i];
            float fall = s.here() ? 0 : s.gone, a = s.here() ? 1 : M.smooth(0.9f, 0.4f, fall) + M.smooth(World.ROT_BACK - 0.4f, World.ROT_BACK, fall);
            if (a < 0.02f) continue;
            on(g, v, YARD, SHEET_X[i], LINE_Y + 6 - (fall < 1 ? 420 * fall * fall : 0));
            p.alpha = a;
            p.at(0, 0, fall < 1 ? 0.7f * fall : 0, 0.90f, 0.90f);
            cloth.i = i;
            cloth.dip = sheetD[i];
            cloth.wind = gust * 40;
            p.grid(YardArt.SHEET0 + i, 6, 8, cloth);
            p.end();
        }
    }

    /** 最靠近镜头的几簇叶子，虚着，框住画面 */
    void near(Gfx g, View v, float w, float h) {
        p.begin(g, YARD, w * 0.02f, 8, 1);
        p.rimGain = 0;
        p.wash = 0xFFB0A4C4;
        p.at(0, 0, 0.2f + 0.02f * M.sin(clock * 0.8f), 1.3f, 1.3f);
        p.put(YardArt.LEAF0);
        p.end();
        p.begin(g, YARD, w * 0.99f, -20, 1);
        p.wash = 0xFFA89CC0;
        p.at(0, 0, -0.3f + 0.02f * M.sin(clock * 0.9f + 2), -1.4f, 1.4f);
        p.put(YardArt.LEAF1);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    /** 飘着的叶子和纸飞机（画面坐标） */
    void drift(Gfx g, float w, float h, float cx) {
        p.begin(g, YARD, 0, 0, 1);
        p.rimGain = 0;
        for (int i = 0; i < 9; i++) {
            float s = 0.05f + 0.05f * M.hash(i * 3 + 2), u = (clock * s + M.hash(i * 7)) % 1, x = Math.floorMod((int) (w * 1.3f * M.hash(i * 11) + clock * 46 * (0.6f + M.hash(i)) - cx * (0.4f + 0.3f * M.hash(i * 2))), (int) (w * 1.2f)) - w * 0.1f;
            p.push();
            p.at(x, -(h * 1.15f * u - 40 + 26 * M.sin(clock * 1.3f + i)), clock * (0.6f + M.hash(i * 5)) + i, 1, 0.45f + 0.55f * Math.abs(M.sin(clock * 1.9f + i)));
            p.put(YardArt.FALL0 + i % 3, 1, 0.85f);
            p.pop();
        }
        p.end();
    }

    void planes(Gfx g, float w, float cx) {
        p.begin(g, YARD, 0, 0, 1);
        p.rimGain = 0;
        for (int i = 0; i < 3; i++) {
            float u = (clock * (0.018f + 0.006f * i) + 0.37f * i) % 1;
            p.push();
            p.at(-120 + (w + 240) * u - (cx - 1800) * 0.06f, -(150 + 70 * i + 30 * M.sin(clock * 0.7f + i * 2)), 0.10f * M.cos(clock * 0.7f + i * 2), 0.8f, 0.8f);
            p.put(YardArt.PLANE0 + i, 1, 0.9f);
            p.pop();
        }
        p.end();
    }
}
