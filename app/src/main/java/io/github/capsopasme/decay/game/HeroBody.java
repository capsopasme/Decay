package io.github.capsopasme.decay.game;

/**
 * 角色的“皮相”：本体（斗笠头、躯干、四肢）、长披风、护身死气三者分开模拟、分层绘制，
 * 全部挂在同一副骨架上，所以姿态一变，它们跟着实时变。
 */
final class HeroBody {
    private final Assets as;
    /** 外层大氅与内衬 */
    final Mantle robe, lining;
    private final Streamer[] streamers = new Streamer[2];
    final Skirt skirt;
    private final Sleeve sleeveN, sleeveF;
    final Smoke smoke = new Smoke();

    private final float[] anchors = new float[9];
    /** 0..1，翻身时的绕身气旋强度 */
    float swirl;
    /** 0..1，滑翔时的张翼程度 */
    float wings;
    /** 0..1，着地疾步时脚下的墨烟 */
    float groundInk;
    /** 激荡：0 如止水，1 全力出手。大氅、绦带、死气都看它 */
    float stir;
    /** 脚下地面的高度，披风不会垂进地里 */
    float floor = -1e9f;
    /** 裹紧斗篷护身：0 照常，1 裹成一枚茧；{@link Game} 每步给出要不要裹 */
    boolean hugging;
    /** 斗笠掷出去了 */
    boolean hatAway;
    private float smokeClock;
    private int smokeSteps;
    private final Rng rng = new Rng(31);

    private static final float S = Rig.S;

    HeroBody(Assets as) {
        this.as = as;
        robe = new Mantle(256, 1, 0.4f, 320);
        lining = new Mantle(212, 0.88f, 3.9f, 350);
        streamers[0] = new Streamer(88, 3.4f, 3.7f, 0xFF5E4890); // 领后长绦
        streamers[1] = new Streamer(96, 3.0f, 4.4f, 0xFF5E4890); // 腰后绦带
        skirt = new Skirt();
        sleeveN = new Sleeve(Rig.SH_N);
        sleeveF = new Sleeve(Rig.SH_F);
    }

    // ---------------------------------------------------------------- 挂点

    /** 身体系里的一个点：关节 + 前向 f + 上向 u + 右向 r */
    private static void at(Rig rig, int joint, int fAxis, float f, float u, float r, float[] out, int o) {
        float[] ax = rig.ax;
        f *= S;
        u *= S;
        r *= S;
        int uAxis = fAxis == Rig.HEAD_F ? Rig.HEAD_U : Rig.TORSO_U;
        out[o] = rig.x(joint) + ax[fAxis * 3] * f + ax[uAxis * 3] * u + ax[Rig.TORSO_R * 3] * r;
        out[o + 1] = rig.y(joint) + ax[fAxis * 3 + 1] * f + ax[uAxis * 3 + 1] * u + ax[Rig.TORSO_R * 3 + 1] * r;
        out[o + 2] = rig.z(joint) + ax[fAxis * 3 + 2] * f + ax[uAxis * 3 + 2] * u + ax[Rig.TORSO_R * 3 + 2] * r;
    }

    private void capeAnchors(Rig rig, int j0, float f0, float u0, int j1, float f1, float u1, int j2, float f2, float u2, float z) {
        at(rig, j0, Rig.TORSO_F, f0, u0, z, anchors, 0);
        at(rig, j1, Rig.TORSO_F, f1, u1, z, anchors, 3);
        at(rig, j2, Rig.TORSO_F, f2, u2, z, anchors, 6);
    }

    private final float[] tmp = new float[3];

    private void streamer(int i, Rig rig, int joint, int fAxis, float f, float u, float r, float airX, float airY) {
        at(rig, joint, fAxis, f, u, r, tmp, 0);
        streamers[i].step(tmp[0], tmp[1], tmp[2], airX, airY, stir);
    }

    void reset(Rig rig) {
        float x = rig.x(Rig.NECK), y = rig.y(Rig.NECK);
        robe.reset(x - 6, y, -1);
        lining.reset(x - 8, y - 20, -1);
        for (Streamer s : streamers) s.reset(x, y);
        skirt.reset(rig);
        sleeveN.reset(rig);
        sleeveF.reset(rig);
        smoke.clear();
        for (int i = 0; i < 90; i++) step(rig, 0, 0, 0, i * Verlet.H, false);
    }

    void shift(float dx, float dy) {
        robe.v.shift(dx, dy);
        lining.v.shift(dx, dy);
        for (Streamer s : streamers) s.v.shift(dx, dy);
        skirt.v.shift(dx, dy);
        sleeveN.v.shift(dx, dy);
        sleeveF.v.shift(dx, dy);
    }

    /** 主角转身：身上挂着的一切跟着镜像 */
    void flip(Rig rig) {
        robe.flip();
        lining.flip();
        for (Streamer s : streamers) s.v.flip();
        skirt.v.flip();
        Sleeve.flip(sleeveN, sleeveF);
        smoke.flip(rig.x(Rig.PELVIS));
        soul.lampX = -soul.lampX;
    }

    float[] eyePos(Rig rig) {
        float[] ax = rig.ax;
        float f = 5f * S, u = 19.5f * S;
        tmp2[0] = rig.x(Rig.NECK) + ax[Rig.HEAD_F * 3] * f + ax[Rig.HEAD_U * 3] * u
                - rig.oblX * (rig.z(Rig.NECK) + ax[Rig.HEAD_F * 3 + 2] * f);
        tmp2[1] = rig.y(Rig.NECK) + ax[Rig.HEAD_F * 3 + 1] * f + ax[Rig.HEAD_U * 3 + 1] * u;
        return tmp2;
    }

    private final float[] tmp2 = new float[2];

    // ---------------------------------------------------------------- 模拟（固定步长 1/120）

    void step(Rig rig, float vx, float vy, float spread, float time, boolean aura) {
        float airX = M.lerp(-96, -165, M.clamp((Math.abs(vx) + Math.abs(vy)) / 420, 0, 1)) + 16 * M.sin(time * 0.7f), airY = 26 + 18 * M.sin(time * 0.5f + 1);
        float[] ax = rig.ax;
        float bx = -ax[Rig.TORSO_F * 3] * 0.6f - 0.55f, by = -ax[Rig.TORSO_F * 3 + 1] * 0.55f + 0.05f;
        float bd = M.hypot(bx, by) + 1e-4f;
        bx /= bd;
        by /= bd;
        float lift = spread * 120, wing = wings * 170;
        float low = groundInk * 105; // 疾走时大氅压低，让出甩在身后的双臂

        robe.stir = lining.stir = stir;
        robe.wrap = M.clamp(robe.wrap + (hugging ? Verlet.H / 0.055f : -Verlet.H / 0.16f), 0, 1); // 收是一瞬，放是一抖
        lining.wrap = robe.wrap;
        float footX = (rig.x(Rig.AN_N) + rig.x(Rig.AN_F)) / 2, footY = Math.min(rig.y(Rig.AN_N), rig.y(Rig.AN_F)) - 4;
        robe.hug(rig.x(Rig.NECK) + 1, rig.y(Rig.NECK) + 7, rig.x(Rig.PELVIS) + 4, rig.y(Rig.PELVIS), footX + 2, footY);
        lining.hug(rig.x(Rig.NECK) + 5, rig.y(Rig.NECK) - 2, rig.x(Rig.PELVIS) + 11, rig.y(Rig.PELVIS), footX + 8, footY - 3); // 内衬垫在身前，前襟不透光
        // 平时收着，激荡时猛然铺开；开得快、合得慢
        float want = 0.70f - 0.10f * groundInk + 0.56f * stir + 0.42f * wings + 0.10f * spread;
        robe.open = M.approach(robe.open, want, want > robe.open ? 16 : 2.6f, Verlet.H);
        lining.open = robe.open * 0.94f;
        float cx = rig.x(Rig.CHEST), cy = rig.y(Rig.WAIST) + 6;
        capeAnchors(rig, Rig.CHEST, -12, -4, Rig.WAIST, -12, 4, Rig.PELVIS, -11, 0, -4);
        lining.step(anchors, bx, by - 0.26f, airX * 0.95f, airY - 26 - wing * 0.8f - low * 0.4f, swirl * 0.8f, cx, cy);
        capeAnchors(rig, Rig.NECK, -7, 5, Rig.CHEST, -14, 6, Rig.WAIST, -13, 8, 3);
        robe.step(anchors, bx, by - 0.22f * groundInk, airX, airY + 10 + lift + wing * 0.6f - low, swirl, cx, cy);
        robe.rest(floor);
        lining.rest(floor);

        streamer(0, rig, Rig.NECK, Rig.TORSO_F, -9, -2, -6, airX, airY + 6);
        streamer(1, rig, Rig.WAIST, Rig.TORSO_F, -9, -3, -6, airX, airY - 10);

        skirt.step(rig, airX, airY, time, 1 - spread * 0.3f, M.clamp(vx / Hero.SPEED, 0, 1));
        sleeveN.step(rig, airX, airY, time);
        sleeveF.step(rig, airX, airY, time);

        if (!aura || gone > 0.985f) return;
        smoke.follow(rig.x(Rig.PELVIS), rig.y(Rig.PELVIS));
        smokeClock += Verlet.H;
        if (++smokeSteps >= 3) { // 烟场 40Hz 足够柔顺，CPU 直降 33%
            breathe(rig, smokeClock, time);
            smoke.step(smokeClock, vx, vy, airX, time);
            smokeClock = 0;
            smokeSteps = 0;
        }
    }

    private static final int[] EMIT = {Rig.HEAD, Rig.CHEST, Rig.PELVIS, Rig.KN_N, Rig.KN_F, Rig.AN_N, Rig.AN_F,
            Rig.WR_N, Rig.WR_F};
    private static final float[] EMIT_R = {15, 30, 32, 20, 20, 18, 18, 12, 12};
    private static final float[] EMIT_DARK = {0.9f, 2.4f, 2.4f, 1.7f, 1.7f, 2.6f, 2.6f, 0.9f, 0.9f};
    private static final float[] EMIT_VIOLET = {0, 0.4f, 0, 0, 0, 1.8f, 1.8f, 0.8f, 0.8f};

    /** 各关节往烟场里吐气，强弱像呼吸一样起伏 */
    private void breathe(Rig rig, float dt, float time) {
        // 平时只是极淡的一层呼吸，出手时才翻涌
        float breath = (0.72f + 0.30f * M.sin(time * 1.5f)) * (0.26f + 1.0f * stir);
        for (int i = 0; i < EMIT.length; i++) {
            int j = EMIT[i];
            float puff = breath * (0.4f + 1.2f * M.noise(time * 2.4f + i * 17.3f));
            float ox = rng.range(-9, 9), oy = rng.range(-7, 7);
            float x = rig.x(j) - rig.oblX * rig.z(j) + ox - 6, y = rig.y(j) + oy;
            smoke.emit(x, y, EMIT_R[i], EMIT_DARK[i] * puff * dt * 1.7f, EMIT_VIOLET[i] * puff * dt * 1.5f);
        }
        // 三团绕身旋转的气旋：护身的那一圈
        for (int i = 0; i < 3; i++) {
            float a = time * 1.5f + i * M.TAU / 3;
            float x = rig.x(Rig.WAIST) - 8 + M.cos(a) * (52 + 8 * M.sin(time * 1.7f + i));
            float y = rig.y(Rig.WAIST) + 6 + M.sin(a) * 78;
            smoke.emit(x, y, 13, 4.6f * dt * breath * (1 - 0.8f * groundInk), i == 0 ? 3.2f * dt * (1 - groundInk) : 0);
        }
        // 大氅梢头化出的气，激荡时才成团脱落
        float[] p = robe.v.p;
        int k = ((Mantle.N - 2 - (int) (M.noise(time * 2.1f) * 5)) * Mantle.ROWS + 1 + (int) (M.noise(time * 3.3f + 9) * 3)) * 3;
        smoke.emit(p[k] - Rig.OBL_X * p[k + 2], p[k + 1], 16, 4.4f * dt * stir, 2.6f * dt * stir);
    }

    /** 爆发时（起跳、落地、瞬步）喷一圈 */
    void burst(float x, float y, int count, float spreadX, float spreadY, float violet) {
        for (int i = 0; i < count; i++) {
            float a = rng.range(0, M.TAU), r = rng.next();
            smoke.emit(x + M.cos(a) * spreadX * r, y + M.sin(a) * spreadY * r, rng.range(7, 16), 0.6f, i % 2 == 0 ? violet * 0.45f : 0);
        }
    }

    // ---------------------------------------------------------------- 绘制

    private static float px(View v, Rig rig, int j) {
        return v.sx(rig.x(j), rig.z(j));
    }

    private static float py(View v, Rig rig, int j) {
        return v.sy(rig.y(j), rig.z(j));
    }

    /** 3D 单位向量投到屏幕（y 向下） */
    private static void project(Rig rig, int axis, float minLen, float[] out) {
        float x = rig.ax[axis * 3] - rig.oblX * rig.ax[axis * 3 + 2];
        float y = -rig.ax[axis * 3 + 1] + Rig.OBL_Y * rig.ax[axis * 3 + 2];
        float d = M.hypot(x, y);
        if (d < minLen) {
            if (d < 1e-3f) {
                x = 1;
                y = 0;
                d = 1;
            }
            x *= minLen / d;
            y *= minLen / d;
        }
        out[0] = x;
        out[1] = y;
    }

    private boolean limbs;
    private final float[] fw = new float[2], up = new float[2];

    final Soul soul = new Soul();
    private static final float NEAR = Soul.NEAR, MID = Soul.MID, FAR = Soul.FAR;

    private final float[] quadXy = new float[8], quadUv = new float[8];
    private final int[] quadC = new int[8];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    /**
     * 把贴图部件钉到骨架上。meta = 挂点(x,y) + 贴图里的“上”(x,y)；
     * (fx,fy)/(ux,uy) 是屏幕上的前和上，kw、kl 是横向、纵向的缩放。
     */
    private void sprite(Gfx g, Tex t, float[] meta, float sx, float sy, float fx, float fy, float ux, float uy,
                        float kw, float kl, int color, float layer) {
        kw *= S;
        kl *= S;
        float tux = meta[2], tuy = meta[3];
        for (int i = 0; i < 4; i++) {
            float cx = (i & 1) == 0 ? 0 : t.w, cy = i < 2 ? 0 : t.h;
            float dx = cx - meta[0], dy = cy - meta[1];
            float df = (dx * -tuy + dy * tux) * kw, du = (dx * tux + dy * tuy) * kl;
            quadXy[i * 2] = sx + fx * df + ux * du;
            quadXy[i * 2 + 1] = sy + fy * df + uy * du;
            quadUv[i * 2] = cx;
            quadUv[i * 2 + 1] = cy;
            quadC[i] = color;
        }
        soul.layer = layer;
        soul.axes((-tuy * fx * kw + tux * ux * kl), (-tuy * fy * kw + tux * uy * kl),
                (tux * fx * kw + tuy * ux * kl), (tux * fy * kw + tuy * uy * kl));
        soul.draw(g, as.noise, t, quadXy, quadUv, quadC, 4, QUAD, 6);
    }

    /** 立绘上的挂点：靴筒和靴面都在踝，领巾在颈根；和骨架的比例尺 */
    private static final float[] SHAFT = {25.2f, 111.3f, 0, -1}, FOOT = {25.9f, 14, 0, -1}, SHAWL = {52, 33, 0, -1};
    private static final float BOOT = 0.349f, CLOTH = 0.472f;

    /** 和 {@link #sprite} 一样钉在骨架上，但保留原画的颜色 */
    private void painted(Gfx g, Tex t, float[] meta, float sx, float sy, float fx, float fy, float ux, float uy, float kw, float kl, int color) {
        kw *= S;
        kl *= S;
        for (int i = 0; i < 4; i++) {
            float cx = (i & 1) == 0 ? 0 : t.w, cy = i < 2 ? 0 : t.h, df = (cx - meta[0]) * kw, du = (meta[1] - cy) * kl;
            quadXy[i * 2] = sx + fx * df + ux * du;
            quadXy[i * 2 + 1] = sy + fy * df + uy * du;
            quadUv[i * 2] = cx;
            quadUv[i * 2 + 1] = cy;
            quadC[i] = color;
        }
        soul.axes(fx, fy, -ux, -uy);
        soul.paint(g, as.noise, t, soul.time, 0, quadXy, quadUv, quadC, 4, QUAD, 6);
    }

    /** 搭在肩上的领巾 */
    private void shawl(Gfx g, View v, Rig rig, int color) {
        project(rig, Rig.TORSO_F, 0.72f, fw);
        project(rig, Rig.TORSO_U, 0.6f, up);
        painted(g, as.shawl, SHAWL, px(v, rig, Rig.NECK), py(v, rig, Rig.NECK), fw[0], fw[1], up[0], up[1], CLOTH, CLOTH, color);
    }

    private static final int TN = 5;
    private final float[] tubeXy = new float[TN * 4], tubeUv = new float[TN * 4];
    private final int[] tubeC = new int[TN * 4];
    private static final short[] TUBE_IDX = {0, 2, 1, 1, 2, 3, 2, 4, 3, 3, 4, 5, 4, 6, 5, 5, 6, 7, 6, 8, 7, 7, 8, 9};

    /** 三点两节、粗细起伏的衣袖/裤管：一笔毛边的墨 */
    private void tube(Gfx g, float ax, float ay, float bx, float by, float cx, float cy,
                      float w0, float w1, float w2, float w3, float w4, int color, int tail, float layer) {
        for (int i = 0; i < TN; i++) {
            float x, y, tx, ty, w;
            if (i <= 2) {
                float t = i / 2f;
                x = M.lerp(ax, bx, t);
                y = M.lerp(ay, by, t);
                tx = i == 2 ? cx - ax : bx - ax;
                ty = i == 2 ? cy - ay : by - ay;
                w = i == 0 ? w0 : i == 1 ? w1 : w2;
            } else {
                float t = (i - 2) / 2f;
                x = M.lerp(bx, cx, t);
                y = M.lerp(by, cy, t);
                tx = cx - bx;
                ty = cy - by;
                w = i == 3 ? w3 : w4;
            }
            w *= S;
            float d = M.hypot(tx, ty) + 1e-3f;
            float nx = -ty / d * w * 1.3f, ny = tx / d * w * 1.3f;
            tubeXy[i * 4] = x + nx;
            tubeXy[i * 4 + 1] = y + ny;
            tubeXy[i * 4 + 2] = x - nx;
            tubeXy[i * 4 + 3] = y - ny;
            tubeUv[i * 4] = 1;
            tubeUv[i * 4 + 2] = as.limb.w - 1;
            tubeUv[i * 4 + 1] = tubeUv[i * 4 + 3] = 4 + i * (as.limb.h - 8) / (TN - 1f);
            tubeC[i * 2] = tubeC[i * 2 + 1] = i == TN - 1 ? tail : color;
        }
        float dx = cx - ax, dy = cy - ay;
        soul.layer = layer;
        soul.axes(dy, -dx, dx, dy); // u 从左缘走到右缘，也就是沿 -法线
        soul.draw(g, as.noise, as.limb, tubeXy, tubeUv, tubeC, TN * 2, TUBE_IDX, TUBE_IDX.length);
    }

    private void arm(Gfx g, View v, Rig rig, int sh, Sleeve sleeve, int color, float layer, int alpha) {
        float ex = px(v, rig, sh + 1), ey = py(v, rig, sh + 1), wx = px(v, rig, sh + 2), wy = py(v, rig, sh + 2);
        float sx = px(v, rig, sh), sy = py(v, rig, sh);
        tube(g, sx, sy, M.lerp(sx, ex, 0.55f), M.lerp(sy, ey, 0.55f), ex, ey, 8.4f, 8.6f, 6.6f, 6.4f, 5f, color, color, layer);
        // 缠带前臂：贴图顶端在肘、末端在腕
        float dx = ex - wx, dy = ey - wy, len = M.hypot(dx, dy) + 1e-3f;
        float ux = dx / len, uy = dy / len;
        sprite(g, as.forearm, ArtMeta.FOREARM, ex + ux * 3 * S, ey + uy * 3 * S, -uy, ux, ux, uy, 0.56f,
                Math.max(0.3f, len / S / 52), color, layer);
        // 手
        float hx = wx - px(v, rig, sh + 3), hy = wy - py(v, rig, sh + 3);
        float d = M.hypot(hx, hy) + 1e-3f;
        hx /= d;
        hy /= d;
        sprite(g, as.hand, ArtMeta.HAND, wx, wy, -hy, hx, hx, hy, 0.4f, 0.4f, color, layer);
        if (sleeve != null) {
            sleeve.draw(g, v, as, soul, stir, alpha);
        }
    }

    private void leg(Gfx g, View v, Rig rig, int hip, int color, float layer) {
        float hx = px(v, rig, hip), hy = py(v, rig, hip);
        float kx = px(v, rig, hip + 1), ky = py(v, rig, hip + 1), ax = px(v, rig, hip + 2), ay = py(v, rig, hip + 2);
        // 大腿宽、膝上鼓起灯笼裤、到踝收紧
        tube(g, hx, hy, kx, ky, ax, ay, 13.5f, 16f, 10f, 12.2f, 5.6f, color, M.alpha(color, 0.72f), layer);
        float sx = ax - kx, sy = ay - ky, sd = M.hypot(sx, sy) + 1e-3f;
        sx /= sd;
        sy /= sd;
        float fx = px(v, rig, hip + 3) - ax, fy = py(v, rig, hip + 3) - ay;
        float d = M.hypot(fx, fy) + 1e-3f;
        fx /= d;
        fy /= d;
        // 靴子以脚尖方向为准，靴筒只微微迁就小腿：绷脚尖时才不会被拉成一根刺
        float bx = fy, by = -fx;
        if (bx * sx + by * sy > 0.15f) {
            bx = -bx;
            by = -by;
        }
        bx = bx * 0.72f - sx * 0.40f;
        by = by * 0.72f - sy * 0.40f;
        d = M.hypot(bx, by) + 1e-3f;
        bx /= d;
        by /= d;
        // 靴筒顺着小腿，长度随透视伸缩；靴面压在上面盖住接口
        float len = M.clamp(sd / S / Rig.SHIN, 0.45f, 1.05f);
        painted(g, as.shaft, SHAFT, ax, ay, -sy, sx, -sx, -sy, BOOT, BOOT * len, color);
        painted(g, as.foot, FOOT, ax, ay, fx, fy, bx, by, BOOT, BOOT, color);
    }

    private static final int TR = 6;
    private final float[] torsoXy = new float[TR * 4], torsoUv = new float[TR * 4];
    private final int[] torsoC = new int[TR * 4];
    private static final short[] TORSO_IDX = new short[(TR - 1) * 6];

    static {
        for (int i = 0; i + 1 < TR; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 1), (short) (a + 2), (short) (a + 2), (short) (a + 1), (short) (a + 3)};
            System.arraycopy(q, 0, TORSO_IDX, i * 6, 6);
        }
    }

    private final float[] hipFw = new float[2], hipUp = new float[2];

    /** 躯干不是一块硬板：贴图沿着脊柱弯，挺胸和含胸都看得出来 */
    private void torso(Gfx g, View v, Rig rig, int color) {
        project(rig, Rig.TORSO_F, 0.66f, fw);
        project(rig, Rig.TORSO_U, 0.5f, up);
        project(rig, Rig.HIP_F, 0.72f, hipFw);
        project(rig, Rig.HIP_U, 0.5f, hipUp);
        float nx = px(v, rig, Rig.NECK), ny = py(v, rig, Rig.NECK);
        float qx = px(v, rig, Rig.PELVIS), qy = py(v, rig, Rig.PELVIS);
        float[] meta = ArtMeta.TORSO;
        float tux = meta[2], tuy = meta[3], k = 0.45f * S;
        Tex t = as.torso;
        float top = -24, bottom = 146, span = 62 / 0.45f; // 贴图里从领口沿脊柱往下的距离；span 处正好是胯
        float cl = M.hypot(qx - nx, qy - ny);
        for (int i = 0; i < TR; i++) {
            float d = M.lerp(top, bottom, i / (TR - 1f)), q = d / span, cx, cy;
            // 三次曲线：上端顺着胸的方向出来，下端顺着胯的方向接进去
            float c = M.clamp(q, 0, 1), c2 = c * c, c3 = c2 * c;
            float h0 = 2 * c3 - 3 * c2 + 1, h1 = c3 - 2 * c2 + c, h2 = 3 * c2 - 2 * c3, h3 = c3 - c2;
            cx = h0 * nx + h2 * qx - (h1 * up[0] + h3 * hipUp[0]) * cl;
            cy = h0 * ny + h2 * qy - (h1 * up[1] + h3 * hipUp[1]) * cl;
            if (q < 0) {
                cx += up[0] * -d * k;
                cy += up[1] * -d * k;
            } else if (q > 1) {
                cx -= hipUp[0] * (d - span) * k;
                cy -= hipUp[1] * (d - span) * k;
            }
            float s = M.smooth(0.1f, 0.95f, q), fx = M.lerp(fw[0], hipFw[0], s), fy = M.lerp(fw[1], hipFw[1], s);
            for (int side = 0; side < 2; side++) {
                float w = side == 0 ? -62 : 72; // 贴图里往后、往前各取这么宽
                int o = i * 2 + side;
                torsoXy[o * 2] = cx + fx * w * k;
                torsoXy[o * 2 + 1] = cy + fy * w * k;
                torsoUv[o * 2] = meta[0] - tux * d - tuy * w;
                torsoUv[o * 2 + 1] = meta[1] - tuy * d + tux * w;
                torsoC[o] = i == TR - 1 ? color & 0xFFFFFF : color; // 下缘化进腰间，不露出一刀切的边
            }
        }
        soul.layer = MID;
        soul.axes(-tuy * fw[0] + tux * up[0], -tuy * fw[1] + tux * up[1], tux * fw[0] + tuy * up[0], tux * fw[1] + tuy * up[1]);
        soul.draw(g, as.noise, t, torsoXy, torsoUv, torsoC, TR * 2, TORSO_IDX, TORSO_IDX.length);
    }

    private void head(Gfx g, View v, Rig rig, int color) {
        project(rig, Rig.HEAD_F, 0.9f, fw);
        if (Math.abs(fw[0]) < 0.8f && up(rig) > 0.6f) { // 转身转到正对着人的那一瞬：斗笠是圆的，不会变窄
            fw[0] = 0.86f * M.sign(fw[0]);
            fw[1] *= 0.25f;
        }
        project(rig, Rig.HEAD_U, 0.62f, up);
        float nx = px(v, rig, Rig.NECK) + up[0] * 4 * S, ny = py(v, rig, Rig.NECK) + up[1] * 4 * S;
        sprite(g, as.head, ArtMeta.HEAD, nx, ny, fw[0], fw[1], up[0], up[1], 0.4f, 0.4f, color, NEAR);
        if (!hatAway) sprite(g, as.hat, ArtMeta.HAT, nx, ny, fw[0], fw[1], up[0], up[1], 0.4f, 0.4f, color, NEAR);
    }

    private static float up(Rig rig) {
        return rig.ax[Rig.HEAD_U * 3 + 1];
    }

    /** 斗笠脱手时的位置和缩放，供笠刃飞行用 */
    void hatHome(View v, Rig rig, float[] out) {
        project(rig, Rig.HEAD_U, 0.62f, up);
        out[0] = px(v, rig, Rig.NECK) + up[0] * 22 * S;
        out[1] = py(v, rig, Rig.NECK) + up[1] * 22 * S;
    }

    /** 飞行中的斗笠：正立着，横向的缩放（可为负）就是绕竖轴转到了哪一面 */
    void flyingHat(Gfx g, float x, float y, float across, float scale, int color) {
        float[] meta = hatCentre;
        meta[0] = as.hat.w * 0.52f;
        meta[1] = as.hat.h * 0.56f;
        sprite(g, as.hat, meta, x, y, 1, 0, 0, -1, 0.4f * across, 0.4f * scale, color, NEAR);
    }

    private final float[] hatCentre = {0, 0, 0, -1};

    /** 不含披风和死气的本体；tint、alpha 供残影染色 */
    private void body(Gfx g, View v, Rig rig, boolean full, int tint, float alpha) {
        int a = (int) (M.clamp(alpha, 0, 1) * 255) << 24;
        int near = tint & 0xFFFFFF | a, far = M.mix(0xFF000000, tint, 0.78f) & 0xFFFFFF | a;
        float torsoZ = rig.z(Rig.CHEST);
        boolean nFront = rig.z(Rig.EL_N) >= torsoZ - 2, fFront = rig.z(Rig.EL_F) > torsoZ + 4;
        Sleeve sn = full ? sleeveN : null, sf = full ? sleeveF : null;
        if (full || limbs) { // 成排的残影不带手脚：叠起来只会显乱
            if (!fFront) arm(g, v, rig, Rig.SH_F, sf, far, FAR, far);
            if (!nFront) arm(g, v, rig, Rig.SH_N, sn, far, FAR, far);
            leg(g, v, rig, Rig.HIP_FAR, far, FAR);
            leg(g, v, rig, Rig.HIP_N, near, NEAR);
        }
        if (full) {
            skirt.draw(g, v, as, soul, stir, near);
            if (robe.wrap < 0.30f && gone < 0.3f) streamers[1].draw(g, v, as.soft);
        }
        torso(g, v, rig, near);
        // 手垂着时领巾盖在肩上，抬起来的手则在脸前面
        boolean raised = rig.y(Rig.HAND_N) > rig.y(Rig.NECK) - 6 * S;
        if ((full || limbs) && nFront && !raised) arm(g, v, rig, Rig.SH_N, sn, near, NEAR, near);
        shawl(g, v, rig, near);
        head(g, v, rig, near);
        if ((full || limbs) && fFront) arm(g, v, rig, Rig.SH_F, sf, near, MID, near);
        if ((full || limbs) && nFront && raised) arm(g, v, rig, Rig.SH_N, sn, near, NEAR, near);
    }

    /** 身周一圈极淡的魂光，缓缓起伏 */
    private void halo(Gfx g, View v, Rig rig) {
        float k = (0.85f + 0.15f * M.sin(v.clock * 1.3f)) * (1 - soul.melt * 0.8f);
        g.glow(px(v, rig, Rig.CHEST), py(v, rig, Rig.CHEST), 104 * k, M.alpha(0x2E6A3CD8, 0.7f + 0.3f * stir), false);
        g.glow(px(v, rig, Rig.PELVIS), py(v, rig, Rig.PELVIS), 86 * k, 0x204A2CA0, false);
    }

    /** 只画本体（姿势放大表用） */
    void bare(Gfx g, View v, Rig rig) {
        soul.time = v.clock % 64;
        halo(g, v, rig);
        body(g, v, rig, true, 0xFFFFFFFF, 1);
        eye(g, v, rig);
    }

    /** 0 人在这儿；1 整个人化进墨里，什么也不剩（瞬影的路上） */
    float gone;

    void draw(Gfx g, View v, Rig rig) {
        soul.time = v.clock % 64;
        smoke.upload();
        drawSmoke(g, v, 0.72f);
        if (gone > 0.985f) return;
        float here = 1 - gone;
        int ink = M.alpha(0xFFFFFFFF, here);
        halo(g, v, rig);
        lining.draw(g, v, as, soul, M.alpha(0xFF8C80AC, here));
        boolean over = robe.wrap > 0.30f; // 裹起来的时候斗篷在身前，绦带也一并收在里头
        if (!over && gone < 0.3f) streamers[0].draw(g, v, as.soft); // 压在大氅底下，只在侧身时露一线
        if (!over) robe.draw(g, v, as, soul, ink);
        body(g, v, rig, true, 0xFFFFFFFF, here);
        if (over) {
            robe.draw(g, v, as, soul, ink);
            shawl(g, v, rig, ink);
            head(g, v, rig, ink);
        }
        eye(g, v, rig);
    }

    /** 水里的倒影：只要披风和身子，不带气和光 */
    void mirage(Gfx g, View v, Rig rig, float alpha) {
        mirage(g, v, rig, alpha, 0xFF8880AC, 0xFF9A90BC);
    }

    void mirage(Gfx g, View v, Rig rig, float alpha, int cloth, int flesh) {
        robe.draw(g, v, as, soul, M.alpha(cloth, alpha));
        body(g, v, rig, true, flesh, alpha);
    }

    /** 疾步时脚下拖出的一股墨烟（原画里那团），起伏着向后甩 */
    void groundWisp(Gfx g, View v, float x, float y) {
        if (groundInk < 0.02f) return;
        Tex t = as.ink;
        float sx = v.sx(x, 0) + 22, sy = v.sy(y, 0) + 8;
        float w = t.w * 0.74f, h = t.h * 0.42f * (1 + 0.1f * M.sin(v.clock * 9));
        for (int i = 0; i < 4; i++) {
            boolean left = (i & 1) == 0, top = i < 2;
            quadXy[i * 2] = sx - (left ? w * (1.02f + 0.08f * M.sin(v.clock * 7)) : 0);
            quadXy[i * 2 + 1] = sy - (top ? h : 0) + (left ? 7 * M.sin(v.clock * 11) : 0);
            quadUv[i * 2] = left ? 0 : t.w;
            quadUv[i * 2 + 1] = top ? 0 : t.h;
            quadC[i] = M.alpha(0xFFFFFFFF, groundInk * (left ? 0.55f : 0.9f));
        }
        g.tris(t, quadXy, quadUv, quadC, 4, QUAD, 6, 0, false);
    }

    private final float[] smokeU = new float[7];

    private void drawSmoke(Gfx g, View v, float gain) {
        if (smoke.maxX < smoke.minX) return;
        float l = v.sx(smoke.left, 0), t = v.sy(smoke.top, 0);
        // 留出 shader 中 noise 扰动 (约 ±9 格) 的安全边
        int x0 = Math.max(0, smoke.minX - 10), x1 = Math.min(Smoke.W, smoke.maxX + 11);
        int y0 = Math.max(0, smoke.minY - 10), y1 = Math.min(Smoke.H, smoke.maxY + 11);
        smokeU[0] = l;
        smokeU[1] = t;
        smokeU[2] = Smoke.CELL;
        smokeU[3] = v.clock % 64;
        smokeU[4] = Smoke.W;
        smokeU[5] = Smoke.H;
        smokeU[6] = gain;
        g.effect(Shaders.SMOKE, l + x0 * Smoke.CELL, t + y0 * Smoke.CELL, l + x1 * Smoke.CELL, t + y1 * Smoke.CELL, smokeU, as.noise, smoke.tex);
    }

    /** 影巨人只有眼睛是亮的 */
    void ember(Gfx g, View v, Rig rig, float k) {
        float[] e = eyePos(rig);
        float x = v.sx(e[0], 0), y = v.sy(e[1], 0);
        g.glow(x, y, 13, M.alpha(0xB08A30FF, k), true);
        g.glow(x, y, 4, M.alpha(0xFFFFE8FF, k), true);
    }

    /** 笠檐下的一点紫瞳，只有光，不拖尾 */
    private void eye(Gfx g, View v, Rig rig) {
        if (soul.melt > 0.9f) return;
        float[] e = eyePos(rig);
        float x = v.sx(e[0], 0), y = v.sy(e[1], 0), pulse = 0.88f + 0.12f * M.sin(v.clock * 5);
        g.glow(x, y, 9 * pulse, 0x9A8A30FF, true);
        g.glow(x, y, 3.2f, 0xFFF0DCFF, true);
    }

    // ---------------------------------------------------------------- 残影

    /** 某一刻的淡墨身影：本体 + 主披风的走向 */
    static final class Ghost {
        final Rig rig = new Rig();
        final float[] cape = new float[Mantle.N * Mantle.ROWS * 3], face = new float[Mantle.N];
        float age = 1e9f, life = 0.3f, strength = 0.5f;
        /** 瞬影留下的那一道：手脚俱全、原样立着，然后碎成墨 */
        boolean whole;
        int tint;
        /** 见 {@link Soul#ink} */
        float ink;
    }

    void capture(Ghost ghost, Rig rig, int tint) {
        ghost.rig.copyFrom(rig);
        System.arraycopy(robe.v.p, 0, ghost.cape, 0, ghost.cape.length);
        robe.copyFace(ghost.face);
        ghost.age = 0;
        ghost.tint = tint;
        ghost.whole = false;
    }

    void drawGhost(Gfx g, View v, Ghost ghost, float alpha) {
        if (ghost.whole) {
            float melt = soul.melt, u = ghost.age / ghost.life;
            soul.melt = 0.10f + 0.86f * u;
            int c = M.alpha(ghost.tint, 1 - 0.35f * u);
            soul.ink = ghost.ink;
            robe.mesh(g, v, as, soul, ghost.cape, ghost.face, c, 1);
            limbs = true;
            body(g, v, ghost.rig, false, c, 1 - 0.35f * u);
            limbs = false;
            soul.melt = melt;
            soul.ink = 0;
            return;
        }
        robe.mesh(g, v, as, soul, ghost.cape, ghost.face, M.alpha(ghost.tint, alpha), 1);
        float melt = soul.melt;
        soul.melt = 0.55f;
        body(g, v, ghost.rig, false, ghost.tint, alpha);
        soul.melt = melt;
    }
}
