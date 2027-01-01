package io.github.capsopasme.decay.game;

/**
 * 血魔老祖的身形：每个姿势一整幅，用网格让头发、袍摆自己飘，出手时压扁拉长，快的时候拖出残影。
 * 画都是朝左的，单位是世界单位，脚底中间是原点。一阶段、二阶段各一张图集。
 */
final class AncestorBody {
    /** 姿势：两个阶段各对哪一幅 */
    static final int STAND = 0, DASH = 1, BACK = 2, AIR = 3, BLOCK = 4, HIT = 5, PALM = 6, SIDE = 7, KICK = 8, RIP = 9, TREAD = 10, SWEEP = 11, CHARGE = 12, THRUST = 13, STOMP = 14,
            GRASP = 15, SEAL = 16, CRUSH = 17, FLY = 18, LIE = 19, KNEEL = 20, LOOK = 21, LEFT = 22, TURN = 23, ROAR = 24, ASH = 25;
    private static final int[][] ART = {
            {GoreArt.E_STAND, GoreArt.E_DASH, GoreArt.E_BACK, GoreArt.E_AIR, GoreArt.E_BLOCK, GoreArt.E_HIT, GoreArt.E_PALM, GoreArt.E_ELBOW, GoreArt.E_KICK, GoreArt.E_CLAW, GoreArt.E_TREAD, GoreArt.E_SWEEP, GoreArt.E_CHARGE, GoreArt.E_THRUST, GoreArt.E_STOMP,
                    GoreArt.E_GRASP, GoreArt.E_SEAL, GoreArt.E_CRUSH, GoreArt.E_FLY, GoreArt.E_LIE, GoreArt.E_KNEEL, GoreArt.E_LOOK, GoreArt.E_LEFT, GoreArt.E_TURN, GoreArt.E_TURN, GoreArt.E_KNEEL},
            {GoreArt.P_STAND, GoreArt.P_DASH, GoreArt.P_BRAKE, GoreArt.P_HAMMER, GoreArt.P_BLOCK, GoreArt.P_HIT, GoreArt.P_PALM, GoreArt.P_CLAW, GoreArt.P_KICK, GoreArt.P_LIFT, GoreArt.P_HAMMER, GoreArt.P_LOW, GoreArt.P_BRAKE, GoreArt.P_PUSH, GoreArt.P_KICK,
                    GoreArt.P_CLAW, GoreArt.P_CHANT, GoreArt.P_OPEN, GoreArt.P_FLY, GoreArt.P_BRAKE, GoreArt.P_LOW, GoreArt.P_STAND, GoreArt.P_HOLD, GoreArt.P_OPEN, GoreArt.P_ROAR, GoreArt.P_ASH}};
    /** 二阶段睁着的那只眼：{第几幅, 横, 竖}，没有的就是闭着、挡着 */
    private static final float[][] EYE = {{GoreArt.P_STAND, -7.7f, 154}, {GoreArt.P_DASH, -73, 78}, {GoreArt.P_BRAKE, -60, 83}, {GoreArt.P_BLOCK, -15, 144}, {GoreArt.P_PALM, -33, 114}, {GoreArt.P_CLAW, -43.5f, 102}, {GoreArt.P_KICK, -3, 155},
            {GoreArt.P_LIFT, 12, 143}, {GoreArt.P_HAMMER, -4, 135}, {GoreArt.P_LOW, -45, 71}, {GoreArt.P_PUSH, -23, 132}, {GoreArt.P_HOLD, -46, 116}};

    final Puppet p;
    /** 哪个阶段、哪个姿势 */
    int stage, pose = STAND;
    /** 朝哪边：1 右 -1 左；转多少；闪白；化开几成；不透明度；往上提多少 */
    float dir = -1, spin, flash, gone, alpha = 1, lift, size = 1;
    /** 身上腾着的气：0..1；抖（挨打、蓄力）；成灰几成 */
    float aura, shake, ash;
    private float squash = 1, squashV, turn = -1, swap = 1, clock;
    private int was = STAND, wasStage;
    private float drag, dragV, rise, riseV, flutter;

    private static final int GHOSTS = 10;
    private final float[][] ghost = new float[GHOSTS][8];
    private int nextGhost;
    private float ghostWait;

    AncestorBody(Assets.Loader l) {
        p = new Puppet(l, new String[]{"g_elder", "g_prime", "g_gale", "g_casket", "g_altar"}, new float[][][]{GoreArt.ELDER, GoreArt.PRIME, GoreArt.GALE, GoreArt.CASKET, GoreArt.ALTAR});
        clear();
    }

    void clear() {
        for (float[] q : ghost) q[6] = 9;
        gone = ash = shake = spin = flash = lift = 0;
        alpha = size = squash = 1;
    }

    /** 换姿势 */
    void pose(int k) {
        if (k == pose) return;
        was = pose;
        wasStage = stage;
        pose = k;
        swap = 0;
        squashV += 2.2f;
    }

    void squash(float v) {
        squashV += v;
    }

    void step(float dt, float vx, float vy) {
        clock += dt;
        turn = M.approach(turn, dir, 34, dt);
        float ahead = vx * dir;
        dragV += ((M.clamp(ahead / 900, -1, 1.1f) - drag) * 130 - dragV * 13) * dt;
        drag += dragV * dt;
        riseV += ((M.clamp(-vy / 1000, -0.8f, 1) + 0.6f * aura - rise) * 120 - riseV * 12) * dt;
        rise = M.clamp(rise + riseV * dt, -1, 1.5f);
        flutter = M.approach(flutter, 0.55f + Math.min(1, M.hypot(vx, vy) / 700) + 0.8f * aura, 7, dt);
        squashV += ((1 - squash) * 460 - squashV * 20) * dt;
        squash = M.clamp(squash + squashV * dt, 0.62f, 1.4f);
        swap = Math.min(1, swap + dt / 0.055f);
        for (float[] q : ghost) q[6] += dt;
        ghostWait -= dt;
    }

    /** 在这儿留一道残影 */
    void trail(float x, float y, float every, float life) {
        if (ghostWait > 0) return;
        ghostWait = every;
        float[] q = ghost[nextGhost];
        nextGhost = (nextGhost + 1) % GHOSTS;
        q[0] = stage;
        q[1] = pose;
        q[2] = x;
        q[3] = y + lift;
        q[4] = dir;
        q[5] = spin;
        q[6] = 0;
        q[7] = life;
    }

    /** 头发、袍子：越往身后越跟着飘，脚不动 */
    private final class Robe implements Puppet.Warp {
        float k = 1;

        @Override
        public void bend(float[] q) {
            float back = M.clamp((q[0] + 4) / 100, 0, 1.35f), hem = M.clamp((74 - q[1]) / 74, 0, 1) * M.clamp((Math.abs(q[0]) - 14) / 60, 0, 1), loose = M.smooth(8, 34, q[1]);
            float w = Math.max(back * back, 0.5f * hem) * loose * k, a = clock * 6.6f - q[0] * 0.046f, b = q[1] * 0.024f;
            q[0] += w * (drag * 15 + flutter * 4.2f * M.sin(a + b));
            q[1] += w * (rise * 15 + flutter * 6.2f * M.sin(a * 0.93f - b + 1.3f));
            q[1] *= 1 + 0.007f * M.sin(clock * 2.1f);
            q[2] = 1 - 0.07f * w * M.sin(a - b);
            if (ash > 0) { // 从衣角、发梢往上往前，一片片散掉
                float n = M.noise(q[0] * 0.07f + 40) * 0.5f + M.noise(q[1] * 0.08f + q[0] * 0.03f) * 0.5f, at = 0.62f * M.clamp(q[1] / 170, 0, 1) + 0.22f * M.clamp(0.5f - q[0] / 200, 0, 1) + 0.26f * n, e = ash * 1.25f - 0.12f;
                q[3] = M.smooth(e - 0.02f, e + 0.08f, at);
                float off = M.smooth(e + 0.22f, e, at);
                q[0] += off * (26 + 30 * n);
                q[1] += off * 22 * n;
            }
        }
    }

    private final Robe robe = new Robe();

    private static float flip(float turn) {
        return Math.abs(turn) < 0.22f ? 0.22f * (turn < 0 ? -1 : 1) : turn;
    }

    /** 脚底在画面上的 (x,y) */
    void draw(Gfx g, View v, float wx, float wy) {
        for (int i = 0; i < GHOSTS; i++) { // 残影：一团团往后淡下去的血色
            float[] q = ghost[(nextGhost + i) % GHOSTS];
            if (q[6] >= q[7]) continue;
            float u = q[6] / q[7];
            p.begin(g, (int) q[0], v.sx(q[2], 0), v.sy(q[3], 0), size);
            p.rimGain = 0;
            p.alpha = 0.42f * (1 - u) * (1 - u) * alpha;
            p.soak = 0.55f;
            p.wash = 0xFFFF5060;
            p.at(0, 0, q[5] * -q[4], -q[4], 1);
            p.put(ART[(int) q[0]][(int) q[1]]);
            p.end();
        }
        p.wash = -1;
        p.rimGain = 1;
        float a = alpha * (1 - gone);
        if (a <= 0.01f) return;
        float jx = shake * 5 * M.sin(clock * 90), x = v.sx(wx, 0) + jx, y = v.sy(wy + lift, 0);
        if (swap < 1) one(g, x - 7 * dir * swap, y, wasStage, was, a * (1 - swap) * 0.8f);
        one(g, x, y, stage, pose, a);
        if (stage == 1 && a > 0.5f) eye(g, v, wx, wy);
    }

    private void one(Gfx g, float x, float y, int s, int k, float a) {
        p.begin(g, s, x, y, size);
        p.alpha = a;
        p.flash = flash;
        p.pure = true;
        p.rimColor = s == 0 ? 0xFFF2F0F6 : 0xFFFF8A80;
        p.rimGain = s == 0 ? 0.55f : 1.0f + 0.4f * aura;
        p.rimK = s == 0 ? 0.55f : 0.8f;
        float q = squash;
        p.at(0, 0, spin * -dir, -flip(turn) / q * (1 + 0.9f * gone), q * (1 - 0.35f * gone));
        int n = ash > 0 ? 26 : 12;
        p.grid(ART[s][k], n, n - 1, robe);
        p.end();
        p.rimK = p.rimGain = 1;
        p.rimColor = 0xFFC8BCFF;
    }

    private final float[] look = new float[2];

    /** 眼睛在哪儿：离脚底中间往前多远、多高 */
    float[] gaze() {
        look[0] = 26;
        look[1] = 138;
        if (stage == 1) for (float[] e : EYE) if ((int) e[0] == ART[1][pose]) {
            look[0] = -e[1];
            look[1] = e[2];
        }
        return look;
    }

    /** 眼里的红光；动得快就拉出一道 */
    private void eye(Gfx g, View v, float wx, float wy) {
        int part = ART[1][pose];
        for (float[] e : EYE) {
            if ((int) e[0] != part) continue;
            float ex = v.sx(wx + e[1] * -dir, 0), ey = v.sy(wy + lift + e[2] * squash, 0), f = 0.8f + 0.2f * M.sin(clock * 9);
            if (spin != 0) return;
            g.glow(ex, ey, 20, M.alpha(0xFFFF2030, 0.55f * f * alpha), true);
            g.glow(ex, ey, 5, M.alpha(0xFFFFE0D8, 0.9f * f * alpha), true);
        }
    }

    /** 影子 */
    void shade(Gfx g, Mesh m, View v, float wx, float floor, float high) {
        float k = 1 - M.clamp(high / 420, 0, 0.75f);
        m.begin(g).haze(v.sx(wx, 0), v.sy(floor, 0) + 3, 84 * k, 11 * k, M.alpha(0xA0080408, k * alpha * (1 - gone)));
        m.end();
    }

    /** 整幅的大立绘（选敌页、题名用） */
    static final int WHOLE_E = GoreArt.E_WHOLE, WHOLE_P = GoreArt.P_WHOLE;
}
