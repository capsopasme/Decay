package io.github.capsopasme.decay.game;

/**
 * 镜头导演：只在贴身躲过大招、打倒精英和头目、返照出手这种时候上场。慢一拍、往那边推近一点、远景虚下去，
 * 上下两道窄黑边，随即放开。克制着用：闪避有冷却，不会一招一个。它按真实时间走，不跟着慢动作一起慢。
 */
final class Cine {
    static final int NONE = 0, DODGE = 1, ELITE = 2, BOSS = 3, INTRO = 4, COUNTER = 5, BOW = 6;

    /** 每一种：慢到几成、进多快、停多久、出多慢、推多近、歪多少、黑边多高、虚多少、褪色几成 */
    private static final float[][] SHOT = {
            {1, 0.1f, 0, 0.1f, 1, 0, 0, 0, 0},
            {0.24f, 0.05f, 0.30f, 0.42f, 1.11f, 0.015f, 30, 2.4f, 0.16f},
            {0.22f, 0.03f, 0.52f, 0.50f, 1.15f, 0.012f, 42, 3.0f, 0.22f},
            {0.13f, 0.02f, 1.20f, 0.95f, 1.24f, 0.018f, 60, 3.6f, 0.30f},
            {1.0f, 0.55f, 1.70f, 0.65f, 1.09f, 0, 58, 1.6f, 0},
            {0.17f, 0.02f, 0.34f, 0.34f, 1.17f, -0.022f, 38, 3.2f, 0.34f},
            {0.34f, 0.08f, 0.26f, 0.26f, 1.11f, -0.012f, 26, 1.8f, 0.14f}};

    /** 闪避镜头两回之间至少隔这么久 */
    private static final float REST = 6f;

    int kind;
    float age = 9;
    /** 闪避镜头还要歇多久 */
    float cooldown;
    /** 盯着世界里的哪一点 */
    float x, y;
    /** 往哪边歪 */
    private float lean = 1;

    void clear() {
        kind = NONE;
        age = 9;
        cooldown = 0;
    }

    /** 开一场；头目的击杀和登场盖过别的 */
    void play(int shot, float wx, float wy) {
        if (active() && (kind == BOSS && shot != BOSS)) return;
        kind = shot;
        age = 0;
        x = wx;
        y = wy;
        lean = -lean;
        if (shot == DODGE) cooldown = REST;
    }

    boolean active() {
        return kind != NONE && age < end();
    }

    private float end() {
        float[] s = SHOT[kind];
        return s[1] + s[2] + s[3];
    }

    void step(float real) {
        age += real;
        cooldown -= real;
        if (kind != NONE && age >= end()) kind = NONE;
    }

    /** 天地间时间打几折 */
    float rate() {
        if (kind == NONE) return 1;
        float[] s = SHOT[kind];
        float a = age;
        if (a < s[1]) return M.lerp(1, s[0], a / s[1]);
        a -= s[1];
        if (a < s[2]) return s[0];
        return M.lerp(s[0], 1, M.smooth(0, s[3], a - s[2]));
    }

    /** 镜头到位几成：进得利落，退得舒缓 */
    float amount() {
        if (kind == NONE) return 0;
        float[] s = SHOT[kind];
        float in = kind == INTRO ? s[1] : 0.20f, out = s[3] + 0.12f, total = end();
        float u = M.smooth(0, in, age);
        return u * M.smooth(total, total - out, age);
    }

    float zoom() {
        return kind == NONE ? 1 : M.lerp(1, SHOT[kind][4], amount()) + 0.02f * amount() * M.smooth(0, 1.2f, age); // 停住的时候还在一点点往里推
    }

    float roll() {
        return kind == NONE ? 0 : SHOT[kind][5] * lean * amount();
    }

    float bars() {
        return kind == NONE ? 0 : SHOT[kind][6] * M.smooth(0, 1, amount());
    }

    float blur() {
        return kind == NONE ? 0 : SHOT[kind][7] * amount();
    }

    float grey() {
        return kind == NONE ? 0 : SHOT[kind][8] * amount();
    }

    void shift(float dx) {
        x += dx;
    }
}
