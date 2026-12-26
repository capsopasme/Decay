package io.github.capsopasme.decay.game;

/**
 * 舞龙：年关上门来的一条布龙，尾巴在他跟前、头在天边，一边游一边吐绣球。
 * 从尾到头缀着六只大绣球，顺着龙身一只只斩上去，最后一刀落在龙头。绣球踢回去也算数。
 */
final class Loong {
    static final int BONES = 27, PEARLS = 6;
    private static final float GAP = 50, STAY = 19;

    interface Host {
        void spat(float x, float y);

        void left();
    }

    final float[] x = new float[BONES], y = new float[BONES];
    /** 挨过刀的地方瘪下去 */
    final float[] hurt = new float[BONES];
    boolean here, bare, leaving;
    float age, spit, open;
    private float headX, baseX, bow;
    final Thing[] pearls = new Thing[PEARLS];
    Thing head;
    private final Host host;

    Loong(Host host) {
        this.host = host;
    }

    static int bone(int pearl) {
        return BONES - 4 - pearl * 4; // 0 号最靠尾巴
    }

    void arrive(Things things, float heroX) {
        here = true;
        bare = leaving = false;
        age = open = bow = 0;
        spit = 3.4f;
        java.util.Arrays.fill(hurt, 0);
        baseX = heroX;
        headX = 2600;
        for (int i = 0; i < PEARLS; i++) {
            pearls[i] = things.add(Thing.PEARL, heroX + 4000, 400);
            pearls[i].note = i;
        }
        head = things.add(Thing.HEAD, heroX + 4000, 400);
        head.done = true;
    }

    void clear() {
        here = false;
        for (Thing p : pearls) if (p != null) p.live = false;
        if (head != null) head.live = false;
    }

    int leftOver() {
        int n = 0;
        for (Thing p : pearls) if (p.live && !p.done) n++;
        return n;
    }

    /** 剩下的绣球里最靠尾巴的那只，缀在第几节 */
    private int near() {
        int b = 0;
        for (Thing p : pearls) if (p.live && !p.done) b = Math.max(b, bone(p.note));
        return b;
    }

    /** 斩中（或被踢回去的绣球砸中）一只 */
    void hit(Thing p) {
        p.done = true;
        int b = bone(p.note);
        for (int i = 0; i < BONES; i++) hurt[i] = Math.max(hurt[i], M.smooth(4, 0, Math.abs(i - b)));
        if (leftOver() == 0) {
            bare = true;
            head.done = false;
            age = Math.min(age, STAY - 6);
        }
    }

    void shift(float dx) {
        baseX += dx;
        for (int i = 0; i < BONES; i++) x[i] += dx;
    }

    /** heroX 是跑动的基准（不跟着瞬影一窜一窜） */
    void step(float dt, float heroX, float ground, float tempo) {
        if (!here) return;
        age += dt;
        baseX = heroX;
        // 斩到哪一节，哪一节就凑到跟前来：他是顺着龙身从尾巴一路追到头的
        float want = leaving ? 3600 : bare ? 235 + 60 * M.sin(age * 1.3f) : 290 + 60 * M.sin(age * 0.8f) + near() * GAP * 0.86f;
        headX = M.approach(headX, want, leaving ? 1.1f : 1.9f, dt);
        bow = M.approach(bow, bare ? 1 : 0, 2, dt);
        float amp = 118 * (1 - 0.45f * bow), mid = ground + 285 - 70 * bow;
        for (int i = 0; i < BONES; i++) {
            float p = age * 2.5f - i * 0.36f;
            x[i] = baseX + headX - i * GAP * (0.86f + 0.10f * M.cos(p));
            y[i] = mid + amp * M.sin(p) + 34 * M.sin(age * 0.9f - i * 0.12f) + (i == 0 ? 26 : 0);
            hurt[i] = Math.max(0, hurt[i] - dt * 0.35f);
        }
        for (int i = 0; i < PEARLS; i++) {
            Thing p = pearls[i];
            int b = bone(i);
            p.x = x[b];
            p.y = y[b] + 6;
            p.live = p.kind == Thing.PEARL;
        }
        head.x = x[0] + 12;
        head.y = y[0];
        open = M.approach(open, spit < 0.45f && !leaving ? 1 : 0, 12, dt);
        if (!leaving && !bare && age > 2 && (spit -= dt) < 0) {
            spit = 2.7f / tempo;
            host.spat(x[0] - 20, y[0] - 10);
        }
        if (!leaving && age > STAY) leaving = true;
        if (leaving && headX > 2900) {
            clear();
            host.left();
        }
    }

    // ---------------------------------------------------------------- 画

    void draw(Mesh m, View v, float time, float night) {
        if (!here) return;
        int red = M.mix(0xFFF2482E, 0xFFB03AA0, night * 0.6f), gold = 0xFFFFCF4A, deep = M.mix(0xFFB9222A, 0xFF5A1E78, night * 0.6f), teal = M.mix(0xFF1FA89A, 0xFF4A6AF0, night * 0.5f);
        // 身子：从尾到头叠上去，一截红一截金，背上一排鳍
        for (int i = BONES - 1; i > 0; i--) {
            float px = v.sx(x[i], 0), py = v.sy(y[i], 0), qx = v.sx(x[i - 1], 0), qy = v.sy(y[i - 1], 0);
            float t = i / (BONES - 1f), w = 44 * (1 - 0.72f * t * t) * (1 - 0.25f * hurt[i]);
            float a = (float) Math.atan2(qy - py, qx - px);
            m.push();
            m.at(px, py, a, 1, 1);
            float len = M.hypot(qx - px, qy - py) * 0.62f + 8;
            int fin = i % 2 == 0 ? teal : gold;
            m.tri(-14, -w * 0.8f, 6, -w * 1.55f - 5 * M.sin(time * 9 + i), 16, -w * 0.8f, fin);
            m.oval(0, 0, len, w, i % 2 == 0 ? red : M.mix(red, gold, 0.30f), i % 2 == 0 ? deep : M.mix(deep, gold, 0.25f));
            m.oval(0, w * 0.52f, len * 0.92f, w * 0.40f, 0xFFFFF1C8, gold); // 肚皮
            for (int k = -1; k <= 1; k++) m.arc(k * 15, -w * 0.18f, w * 0.34f, 3.4f, 0.4f, M.PI - 0.4f, true, gold);
            if (i % 5 == 2) { // 举龙的竿子上飘着的穗
                m.bend(0, w * 0.8f, -14, w + 26, -34 + 8 * M.sin(time * 6 + i), w + 48, 9, 2, gold);
            }
            m.pop();
        }
        float tx = v.sx(x[BONES - 1], 0), ty = v.sy(y[BONES - 1], 0);
        for (int k = -1; k <= 1; k++) m.bend(tx, ty, tx - 40, ty + k * 16, tx - 78, ty + k * 34 + 10 * M.sin(time * 8 + k), 15, 1, k == 0 ? gold : teal);
        for (int i = 0; i < PEARLS; i++) {
            Thing p = pearls[i];
            if (p.done) continue;
            ThingPaint.pearl(m, v.sx(p.x, 0), v.sy(p.y, 0), 32, time + i);
        }
        head(m, v.sx(x[0], 0), v.sy(y[0], 0), time, red, deep, gold, teal);
    }

    private void head(Mesh m, float px, float py, float time, int red, int deep, int gold, int teal) {
        float a = (float) Math.atan2(-(y[0] - y[1]), x[0] - x[1]) * 0.4f;
        m.push();
        m.at(px, py, a, 1.25f, 1.25f);
        m.at(-10, 0);
        // 鬃毛
        for (int i = 0; i < 9; i++) {
            float t = 2.1f + i * 0.27f, l = 74 + 16 * M.sin(i * 2.3f), s = 9 * M.sin(time * 7 + i);
            m.bend(M.cos(t) * 24, M.sin(t) * 22 - 4, M.cos(t) * l * 0.7f, M.sin(t) * l * 0.6f + s * 0.4f, M.cos(t) * l - 12, M.sin(t) * l * 0.8f + s, 20, 2, i % 2 == 0 ? teal : gold);
        }
        // 角
        m.bend(-2, -30, -14, -62, -44, -74, 11, 3, 0xFFFFF1D0);
        m.bend(14, -32, 10, -66, -14, -88, 11, 3, 0xFFFFF1D0);
        // 下颌先画，张嘴时往下落
        float jaw = 8 + 20 * open;
        m.oval(30, 18 + jaw, 40, 14, red, deep);
        m.oval(34, 13 + jaw, 33, 7, 0xFFFF8A8A, 0xFFE0506A);
        for (int i = 0; i < 4; i++) m.tri(14 + i * 14, 11 + jaw, 24 + i * 14, 11 + jaw, 19 + i * 14, 1 + jaw, 0xFFFFFFFF);
        m.bend(20, 28 + jaw, 24, 52 + jaw, 6 + 6 * M.sin(time * 5), 66 + jaw, 13, 2, 0xFFFFF6E6);
        // 头
        m.oval(0, -4, 40, 36, red, deep);
        m.oval(40, 2, 36, 20, M.mix(red, 0xFFFFFFFF, 0.12f), red);
        m.oval(66, -8, 15, 12, gold, 0xFFF0A030);
        m.disc(68, -9, 4, deep);
        for (int i = 0; i < 5; i++) m.tri(20 + i * 12, 15, 30 + i * 12, 15, 25 + i * 12, 25, 0xFFFFFFFF);
        // 眉眼
        m.oval(12, -20, 19, 18, 0xFFFFFFFF, 0xFFF4F4FF);
        m.disc(17 + 2 * M.sin(time * 3), -19, bare ? 5 : 9, 0xFF20142E);
        m.disc(20, -23, 3, 0xFFFFFFFF);
        m.bend(-8, -36, 10, -50, 36, -34, 11, 4, gold);
        // 须
        m.bend(62, 4, 92, 8, 104 + 6 * M.sin(time * 4), 40 + 10 * M.sin(time * 5), 5, 1, gold);
        m.bend(56, 8, 74, 26, 78 + 8 * M.sin(time * 4 + 1), 58 + 8 * M.sin(time * 5 + 1), 5, 1, gold);
        m.pop();
    }
}
