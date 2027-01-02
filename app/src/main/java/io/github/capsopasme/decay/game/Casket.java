package io.github.capsopasme.decay.game;

/**
 * 黑棺：从脚底下合拢的一具。先是几条墨带从地里爬出来，背板立起来，两侧的板往中间收，最后盖子当头扣下。
 * 扣下之前走得出去；被关在里头就只能连着劈，劈开了反噬他，劈不开就被攥一下。
 */
final class Casket {
    private static final int SHEET = 3;
    /** 盖子扣下的那一刻；关在里头最多多久；棺材半宽、多高 */
    static final float SHUT = 1.0f, HOLD = 2.7f, HALF = 78, TALL = 386;
    private static final float K = 0.84f, UP = K / 0.68f;

    float x, y, t = -1;
    /** 关着人；裂了几成；是不是被劈开的 */
    boolean caught, split;
    float crack;
    private float grip, jolt;
    private int nails;

    private static final int CHIPS = 26;
    private final float[] cx = new float[CHIPS], cy = new float[CHIPS], vx = new float[CHIPS], vy = new float[CHIPS], rot = new float[CHIPS], spin = new float[CHIPS], size = new float[CHIPS], life = new float[CHIPS];
    private final int[] kind = new int[CHIPS];
    private int next;

    private final Feud feud;
    private final Puppet p;
    private final Rng rng = new Rng(33);

    Casket(Feud feud, Puppet p) {
        this.feud = feud;
        this.p = p;
    }

    void clear() {
        t = -1;
        caught = false;
        java.util.Arrays.fill(life, 0);
    }

    boolean on() {
        return t >= 0;
    }

    void call(float at, float floor) {
        x = at;
        y = floor;
        t = 0;
        crack = grip = jolt = 0;
        nails = 0;
        caught = split = false;
        feud.cue(Cue.SEAL, 0);
    }

    /** 在这儿炸成一堆碎板 */
    void burstAt(float bx, float by) {
        for (int i = 0; i < 16; i++) {
            int k = next;
            next = (next + 1) % CHIPS;
            kind[k] = GoreArt.C_CHIP0 + i % 8;
            cx[k] = bx + rng.range(-50, 50);
            cy[k] = by + rng.range(-120, 130);
            float a = (float) Math.atan2(cy[k] - by + 40, cx[k] - bx);
            float v = rng.range(260, 900);
            vx[k] = M.cos(a) * v;
            vy[k] = M.sin(a) * v + 260;
            rot[k] = rng.range(0, M.TAU);
            spin[k] = rng.range(-9, 9);
            size[k] = rng.range(0.25f, 0.62f);
            life[k] = rng.range(0.8f, 1.5f);
        }
        feud.motes.burst(Motes.CHIP, bx, by, 18, 620, 0, 6, 0.8f, 0xFF2A2036, 0xFF6A5884);
    }

    /** 里头的人劈了一下 */
    void tap() {
        if (!caught || t < SHUT) return;
        crack += 0.125f * (feud.diff == 0 ? 1.25f : feud.diff == 2 ? 0.85f : 1.0f);
        jolt = 1;
        feud.cue(Cue.SLASH, Math.min(3, (int) (crack * 4)));
        feud.shake(0.3f + 0.4f * crack);
        feud.hitStop(0.02f);
        feud.skim.haptic(2);
        feud.motes.burst(Motes.SPARK, x + rng.range(-40, 40), y + rng.range(60, 240), 5, 420, 0, 4, 0.3f, 0xFFF4ECFF, 0xFFB08CFF);
    }

    void step(float dt) {
        for (int i = 0; i < CHIPS; i++) {
            if (life[i] <= 0) continue;
            life[i] -= dt;
            vy[i] -= 1700 * dt;
            cx[i] += vx[i] * dt;
            cy[i] += vy[i] * dt;
            rot[i] += spin[i] * dt;
        }
        if (t < 0) return;
        float was = t;
        t += dt;
        jolt = M.approach(jolt, 0, 9, dt);
        float hx = feud.hero.x * feud.world.side;
        if (t < 0.30f) { // 头一下跟着人，随后就定死在那儿
            x = M.approach(x, M.clamp(hx, 90, feud.wide() - 90), 7, dt);
            y = feud.altar.floor(x, feud.hero.y + 20);
        }
        if (t < SHUT) feud.warn(x - HALF - 26, x + HALF + 26, y - 30, y + TALL, SHUT - t);
        if (was < 0.42f && t >= 0.42f) feud.cue(Cue.GATE, 1);
        if (was < SHUT && t >= SHUT) shutNow(hx);
        if (t < SHUT) return;
        if (!caught) {
            if (t > SHUT + 0.42f) { // 扑了个空：自己散了
                burstAt(x, y + 150);
                feud.cue(Cue.CRACK, 0);
                t = -1;
            }
            return;
        }
        grip += dt;
        feud.hero.x = x * feud.world.side;
        feud.hero.y = y;
        feud.hero.vx = feud.hero.vy = 0;
        int want = Math.min(6, (int) (grip / 0.26f));
        if (want > nails) { // 一拍一枚
            nails = want;
            jolt = Math.max(jolt, 0.7f);
            feud.cue(Cue.NAIL, want);
            feud.shake(0.3f);
        }
        if (crack >= 1) {
            split = true;
            caught = false;
            t = -1;
            burstAt(x, y + 150);
            feud.freed(x, y);
        } else if (grip > HOLD) {
            caught = false;
            t = -1;
            burstAt(x, y + 120);
            feud.crushed(x, y);
        }
    }

    private void shutNow(float hx) {
        feud.cue(Cue.SEAL, 1);
        feud.cue(Cue.SLAM, 0);
        feud.shake(0.8f);
        feud.gale.air(x, y + 130, 60, 1100, 60);
        feud.gale.dust(x, y, 12, 0, 360);
        Hero h = feud.hero;
        caught = Math.abs(hx - x) < HALF + 6 && h.y < y + 320 && h.y > y - 60 && !h.immune() && feud.grab();
    }

    // ---------------------------------------------------------------- 画

    private void part(Gfx g, View v, int part, float px, float py, float r, float kx, float ky, float a, float flash) {
        if (a <= 0.01f) return;
        p.begin(g, SHEET, v.sx(px, 0), v.sy(py, 0), 1);
        p.alpha = a;
        p.flash = flash;
        p.pure = true;
        p.rimColor = 0xFF9A84D0;
        p.rimGain = 0.55f;
        p.rimK = 0.6f;
        p.at(0, 0, r, kx, ky);
        p.put(part);
        p.end();
        p.rimK = p.rimGain = 1;
        p.rimColor = 0xFFC8BCFF;
    }

    private static float in(float a, float b, float t) {
        float u = M.clamp((t - a) / (b - a), 0, 1);
        return u * u * u;
    }

    /** 阵里往上冒的光和墨：一道道竖着的，越到合盖越急 */
    private void pillar(Gfx g, Mesh m, float sx, float sy, float e) {
        m.begin(g);
        for (int i = 0; i < 16; i++) {
            float q = (t * (1.1f + 0.9f * M.hash(i * 7)) + M.hash(i * 3)) % 1, ox = (M.hash(i * 11 + 1) - 0.5f) * 2 * (HALF + 70 * (1 - e)), h = 90 + 210 * M.hash(i * 5), y0 = sy - q * (260 + 260 * e), a = M.sin(q * M.PI) * M.smooth(0, 0.2f, t) * (t > SHUT ? M.smooth(SHUT + 0.3f, SHUT, t) : 1);
            boolean ink = i % 3 == 0;
            int c = ink ? 0xFF08040F : 0xFFA684FF;
            m.line(sx + ox, y0, sx + ox, y0 - h, ink ? 9 : 2.6f, 0.4f, M.alpha(c, (ink ? 0.9f : 0.75f) * a), c & 0xFFFFFF);
        }
        m.end();
    }

    /** 在人身后的：地上的阵、背板、墨带 */
    void behind(Gfx g, Mesh m, View v) {
        if (t < 0) return;
        float sx = v.sx(x, 0), sy = v.sy(y, 0), e = M.clamp(t / SHUT, 0, 1), grow = M.smooth(0, 0.35f, t);
        m.begin(g);
        m.haze(sx, sy + 4, 230 * grow, 26 * grow, 0xE0060310);
        m.haze(sx, sy - 150, 220 * grow, 290 * grow, M.alpha(0xFF0A0616, 0.55f * grow));
        int c = M.mix(0xFF8A6CFF, 0xFFFF4A58, M.smooth(0.5f, 1, e));
        float beat = t < SHUT ? 0.55f + 0.45f * M.sin(t * (14 + 26 * e)) : 0.3f;
        for (int i = 0; i < 40; i++) { // 脚下那一圈：再不走就扣下来了
            float a0 = i * M.TAU / 40, a1 = (i + 1) * M.TAU / 40, r = HALF + 12 + 70 * (1 - M.smooth(0, 0.8f, e));
            m.line(sx + M.cos(a0) * r, sy + 3 + M.sin(a0) * r * 0.2f, sx + M.cos(a1) * r, sy + 3 + M.sin(a1) * r * 0.2f, 3.4f, M.alpha(c, beat * grow));
        }
        m.end();
        g.glow(sx, sy - 20, 320, M.alpha(0xFF7A48FF, 0.34f * grow), true);
        pillar(g, m, sx, sy, e);
        float up = 1 - (1 - M.smooth(0.16f, 0.52f, t)) * 1;
        part(g, v, GoreArt.C_FACE, x + jolt * 4 * M.sin(t * 80), y - 270 * (1 - up), 0, K, K, up, 0);
        for (int i = 0; i < 4; i++) { // 地里爬出来的墨带
            float q = M.smooth(0.02f + 0.06f * i, 0.34f + 0.06f * i, t) * M.smooth(SHUT + 0.16f, SHUT - 0.06f, t), ox = UP * new float[]{-104, -44, 50, 108}[i] * (1 - 0.35f * M.smooth(0.4f, 0.95f, t));
            if (q > 0.01f) part(g, v, GoreArt.C_RIBBON0 + i, x + ox, y - 10, 0.12f * M.sin(t * 5 + i * 1.7f), (i < 2 ? 1 : -1) * (0.7f + 0.3f * q), 1.15f * q, q, 0);
        }
    }

    /** 盖在人前头的：两侧的板、盖子、钉子、裂缝 */
    void front(Gfx g, Mesh m, View v) {
        for (int i = 0; i < CHIPS; i++) if (life[i] > 0) part(g, v, kind[i], cx[i], cy[i], rot[i], size[i], size[i], Math.min(1, life[i] * 3), 0);
        if (t < 0) return;
        float side = in(0.30f, 0.94f, t), lid = in(0.72f, SHUT, t), j = jolt * 5 * M.sin(t * 95), squeeze = caught ? 1 - 0.10f * M.smooth(HOLD - 0.5f, HOLD, grip) : 1;
        for (int s = -1; s <= 1; s += 2) {
            float ox = M.lerp(360, 94, side) * squeeze, a = M.smooth(0.28f, 0.42f, t) * (t > SHUT ? 0.0f : 1);
            part(g, v, GoreArt.C_SIDE, x + s * ox + j, y, 0, (s < 0 ? 1 : -1) * K * 0.9f, K, a, 0);
        }
        if (t < 0.72f) return;
        float ly = y + 700 * (1 - lid);
        part(g, v, GoreArt.C_LID, x + j, ly, 0, K * 1.06f * squeeze, K * 1.01f, M.smooth(0.72f, 0.78f, t), t >= SHUT && t < SHUT + 0.07f ? 0.8f : 0);
        if (t < SHUT) return;
        if (crack > 0) {
            g.glow(v.sx(x, 0), v.sy(y + 190, 0), 330 * (0.6f + 0.4f * crack), M.alpha(0xFFB49CFF, 0.5f * crack), true);
            part(g, v, GoreArt.C_CRACKED, x + j, y, 0, K * 1.10f * squeeze, K * 1.04f, M.smooth(0, 0.35f, crack), 0);
            g.lumen(true);
            m.begin(g);
            m.additive(true);
            for (int i = 0; i < (int) (crack * 9); i++) { // 光从缝里往外漏
                float a = -M.PI * (0.08f + 0.84f * M.hash(i * 7 + 3)), r = 130 + 220 * M.hash(i * 5), px = v.sx(x + 60 * (M.hash(i * 3) - 0.5f), 0), py = v.sy(y + 60 + 260 * M.hash(i * 11), 0);
                m.line(px, py, px + M.cos(a) * r, py + M.sin(a) * r, 3, 26, M.alpha(0xFFE8DCFF, 0.5f * crack), 0x00B49CFF);
            }
            m.end();
            g.lumen(false);
        }
        for (int i = 0; i < nails; i++) { // 棺钉：上下左右轮着钉
            float u = M.clamp((grip - 0.26f * (i + 1)) / 0.07f, 0, 1), k = M.lerp(1.9f, 0.52f, u), nx = (i % 2 == 0 ? -1 : 1) * 57, ny = 332 - 114 * (i / 2);
            part(g, v, GoreArt.C_NAIL0 + i % 3, x + nx + j, y + ny - 70 * k * 0.9f, 0, k * 0.8f, k * 0.62f, 0.4f + 0.6f * u, u < 1 ? 0.5f : 0);
        }
    }

    /** 整幅的板（全咏合盖时铺满画面） */
    void slab(Gfx g, int part, float sx, float sy, float kx, float ky, float a) {
        p.begin(g, SHEET, sx, sy, 1);
        p.alpha = a;
        p.pure = true;
        p.rimGain = 0;
        p.at(0, 0, 0, kx, ky);
        p.put(part);
        p.end();
        p.rimGain = 1;
    }

    /** 单独一枚棺钉（天上往下钉的） */
    void nail(Gfx g, View v, int kindOf, float nx, float ny, float k, float a) {
        part(g, v, GoreArt.C_NAIL0 + kindOf, nx, ny, 0, k, k, a, 0);
    }
}
