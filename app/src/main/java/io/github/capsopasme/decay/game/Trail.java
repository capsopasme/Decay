package io.github.capsopasme.decay.game;

/** 主角这两三秒的样子：离地多高、身子多高，隔几步连姿势一起留一张。摹影书吏的墨影照着它重演 */
final class Trail {
    private static final int N = 192, LOOKS = 96;
    private final float[] when = new float[N], high = new float[N], tall = new float[N];
    final HeroBody.Ghost[] look = new HeroBody.Ghost[LOOKS];
    private final float[] lookWhen = new float[LOOKS], lookX = new float[LOOKS], lookY = new float[LOOKS];
    private int head, size, lookHead, lookSize, skip;
    private float since;
    float now;

    Trail() {
        for (int i = 0; i < LOOKS; i++) look[i] = new HeroBody.Ghost();
    }

    void clear() {
        size = lookSize = 0;
        now = since = 0;
    }

    /** 每一步记一下；ground 是脚下的地面 */
    void record(float dt, Runner h, float ground, HeroBody body) {
        now += dt;
        since += dt;
        if (since < 1 / 70f) return; // 高刷屏上隔帧记一次，够往回翻三秒
        since = 0;
        head = (head + 1) % N;
        size = Math.min(N, size + 1);
        when[head] = now;
        high[head] = Math.max(0, h.y - ground);
        tall[head] = h.tall();
        if ((skip ^= 1) == 0) return;
        lookHead = (lookHead + 1) % LOOKS;
        lookSize = Math.min(LOOKS, lookSize + 1);
        lookWhen[lookHead] = now;
        lookX[lookHead] = h.x;
        lookY[lookHead] = ground;
        body.capture(look[lookHead], h.rig, 0xFFFFFFFF);
        look[lookHead].whole = true;
        look[lookHead].life = 1;
    }

    private int find(float t) {
        for (int k = 0; k < size; k++) {
            int i = (head - k + N) % N;
            if (when[i] <= t) return i;
        }
        return -1;
    }

    /** 时刻 t 离地多高；还没发生的、记不起来的都当他在地上跑 */
    float height(float t) {
        int i = t > now ? -1 : find(t);
        return i < 0 ? 0 : high[i];
    }

    float tall(float t) {
        int i = t > now ? -1 : find(t);
        return i < 0 ? Runner.TALL : tall[i];
    }

    /** 时刻 t 前后留下的那张姿势；没有则 -1 */
    int frame(float t) {
        for (int k = 0; k < lookSize; k++) {
            int i = (lookHead - k + LOOKS) % LOOKS;
            if (lookWhen[i] <= t) return i;
        }
        return lookSize > 0 ? (lookHead - lookSize + 1 + LOOKS) % LOOKS : -1;
    }

    float frameX(int i) {
        return lookX[i];
    }

    float frameGround(int i) {
        return lookY[i];
    }

    void shift(float dx) {
        for (int i = 0; i < LOOKS; i++) {
            lookX[i] += dx;
            for (int k = 0; k < Rig.COUNT; k++) look[i].rig.p[k * 3] += dx;
            for (int k = 0; k < look[i].cape.length; k += 3) look[i].cape[k] += dx;
        }
    }
}
