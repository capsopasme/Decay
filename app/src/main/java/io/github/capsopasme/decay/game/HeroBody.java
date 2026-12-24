package io.github.capsopasme.decay.game;

/**
 * 角色的“皮相”：本体（斗笠头、躯干、四肢）、长披风、护身死气三者分开模拟、分层绘制，
 * 全部挂在同一副骨架上，所以姿态一变，它们跟着实时变。
 */
final class HeroBody {
    private final Assets as;
    final Band capeA, capeB, capeC;
    private final Streamer[] streamers = new Streamer[7];
    final Skirt skirt;
    private final Sleeve sleeveN, sleeveF;
    final Smoke smoke = new Smoke();
    final Wisps wisps = new Wisps();

    private final float[] anchors = new float[9];
    /** 0..1，翻身时的绕身气旋强度 */
    float swirl;
    /** 0..1，滑翔时的张翼程度 */
    float wings;
    /** 0..1，本体的水墨化程度（腾空时拉满） */
    float ink;
    /** 0..1，着地疾步时脚下的墨烟 */
    float groundInk;
    /** 斗笠掷出去了 */
    boolean hatAway;
    private float smokeClock;
    private int smokeSteps;
    private final Rng rng = new Rng(31);

    private static final int EYE_N = 18;
    private final float[] eye = new float[EYE_N * 2];
    private float eyeClock;

    private final float[] strip = new float[EYE_N * 4];
    private final int[] stripC = new int[EYE_N * 4];
    private final short[] stripIdx = new short[(EYE_N - 1) * 6];

    HeroBody(Assets as) {
        this.as = as;
        // 贴图上下各留了一圈气晕，所以网格比看上去的披风宽
        capeA = new Band(as.capeA, 340, 34, 100, 92, 0.4f, 330, 0.9f);
        capeC = new Band(as.capeC, 280, 46, 108, 128, 4.1f, 400, 0.86f);
        capeB = new Band(as.capeB, 400, 56, 146, 128, 2.2f, 360, 1f);
        streamers[0] = new Streamer(as.ribbon, 150, 5.5f, 0.3f, 0xFFB09AD8); // 笠后缎带
        streamers[1] = new Streamer(as.ribbon, 108, 4.2f, 2.9f, 0xFF8C74B8);
        streamers[2] = new Streamer(as.ribbon, 74, 5.0f, 1.4f, 0xFF4A3A66); // 鬓发
        streamers[3] = new Streamer(as.ribbon, 92, 4.0f, 5.0f, 0xFF342850);
        streamers[4] = new Streamer(as.ribbon, 190, 6.0f, 3.7f, 0xD0C4A8F0); // 领后长绦
        streamers[5] = new Streamer(as.ribbon, 92, 4.6f, 1.9f, 0xFF9C80D0); // 腰绦（身前）
        streamers[6] = new Streamer(as.ribbon, 118, 4.0f, 4.4f, 0xFF7A60A8); // 腰绦（身后）
        skirt = new Skirt(as.skirt);
        sleeveN = new Sleeve(as.sleeve, Rig.SH_N);
        sleeveF = new Sleeve(as.sleeve, Rig.SH_F);
        for (int i = 0; i + 1 < EYE_N; i++) {
            int a = i * 2;
            short[] q = {(short) a, (short) (a + 2), (short) (a + 1), (short) (a + 1), (short) (a + 2), (short) (a + 3)};
            System.arraycopy(q, 0, stripIdx, i * 6, 6);
        }
    }

    // ---------------------------------------------------------------- 挂点

    /** 身体系里的一个点：关节 + 前向 f + 上向 u + 右向 r */
    private static void at(Rig rig, int joint, int fAxis, float f, float u, float r, float[] out, int o) {
        float[] ax = rig.ax;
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

    private void streamer(int i, Rig rig, int joint, int fAxis, float f, float u, float r, float airX, float airY, float time) {
        at(rig, joint, fAxis, f, u, r, tmp, 0);
        streamers[i].step(tmp[0], tmp[1], tmp[2], airX, airY, time);
    }

    void reset(Rig rig) {
        float x = rig.x(Rig.NECK), y = rig.y(Rig.NECK);
        capeA.reset(x - 6, y + 2, -1);
        capeB.reset(x - 8, y - 14, -1);
        capeC.reset(x - 10, y - 40, -1);
        for (Streamer s : streamers) s.reset(x, y);
        skirt.reset(rig);
        sleeveN.reset(rig);
        sleeveF.reset(rig);
        smoke.clear();
        wisps.reset(rig.x(Rig.CHEST), rig.y(Rig.WAIST));
        float[] e = eyePos(rig);
        for (int i = 0; i < EYE_N; i++) {
            eye[i * 2] = e[0];
            eye[i * 2 + 1] = e[1];
        }
        for (int i = 0; i < 90; i++) step(rig, 0, 0, 0, i * Verlet.H, false);
    }

    void shift(float dx, float dy) {
        capeA.v.shift(dx, dy);
        capeB.v.shift(dx, dy);
        capeC.v.shift(dx, dy);
        for (Streamer s : streamers) s.v.shift(dx, dy);
        skirt.v.shift(dx, dy);
        for (int i = 0; i < EYE_N; i++) {
            eye[i * 2] += dx;
            eye[i * 2 + 1] += dy;
        }
    }

    private float[] eyePos(Rig rig) {
        float[] ax = rig.ax;
        float f = 5f, u = 19.5f;
        tmp2[0] = rig.x(Rig.NECK) + ax[Rig.HEAD_F * 3] * f + ax[Rig.HEAD_U * 3] * u
                - Rig.OBL_X * (rig.z(Rig.NECK) + ax[Rig.HEAD_F * 3 + 2] * f);
        tmp2[1] = rig.y(Rig.NECK) + ax[Rig.HEAD_F * 3 + 1] * f + ax[Rig.HEAD_U * 3 + 1] * u;
        return tmp2;
    }

    private final float[] tmp2 = new float[2];

    // ---------------------------------------------------------------- 模拟（固定步长 1/120）

    void step(Rig rig, float vx, float vy, float spread, float time, boolean aura) {
        float airX = -165 + 22 * M.sin(time * 1.3f), airY = 26 + 30 * M.sin(time * 0.9f + 1);
        float[] ax = rig.ax;
        float bx = -ax[Rig.TORSO_F * 3] * 0.6f - 0.55f, by = -ax[Rig.TORSO_F * 3 + 1] * 0.55f + 0.05f;
        float bd = M.hypot(bx, by) + 1e-4f;
        bx /= bd;
        by /= bd;
        float lift = spread * 170, wing = wings * 260; // 御风时三幅披风扇形张开

        capeAnchors(rig, Rig.NECK, -6, 5, Rig.NECK, -13, -8, Rig.CHEST, -14, 2, -7);
        float cx = rig.x(Rig.CHEST), cy = rig.y(Rig.WAIST) + 6;
        capeA.step(anchors, bx, by + 0.18f, airX, airY + 34 + lift + wing, time, spread, swirl, cx, cy);
        capeAnchors(rig, Rig.NECK, -10, -5, Rig.CHEST, -14, -2, Rig.WAIST, -12, 8, 5);
        capeB.step(anchors, bx, by, airX, airY + lift * 0.45f + wing * 0.12f, time, spread, swirl * 0.82f, cx, cy);
        capeAnchors(rig, Rig.CHEST, -12, -10, Rig.WAIST, -12, 0, Rig.PELVIS, -11, -5, -4);
        capeC.step(anchors, bx, by - 0.22f, airX * 0.9f, airY - 24 - lift * 0.25f - wing * 0.95f, time, spread * 0.5f, swirl * 0.5f, cx, cy);

        streamer(0, rig, Rig.NECK, Rig.HEAD_F, -36, 36, 0, airX, airY + 80, time);
        streamer(1, rig, Rig.NECK, Rig.HEAD_F, -26, 40, -8, airX, airY + 130, time);
        streamer(2, rig, Rig.NECK, Rig.HEAD_F, -8, 24, 6, airX, airY + 20, time);
        streamer(3, rig, Rig.NECK, Rig.HEAD_F, -9, 17, -8, airX, airY, time);
        streamer(4, rig, Rig.NECK, Rig.TORSO_F, -9, -2, -6, airX, airY + 46, time);
        streamer(5, rig, Rig.WAIST, Rig.TORSO_F, 12, 1, 7, airX * 0.55f, airY - 30, time);
        streamer(6, rig, Rig.WAIST, Rig.TORSO_F, -9, -3, -6, airX, airY - 10, time);

        skirt.step(rig, airX, airY, time, 1 - spread * 0.3f, M.clamp(vx / Hero.SPEED, 0, 1));
        sleeveN.step(rig, airX, airY, time);
        sleeveF.step(rig, airX, airY, time);

        if (!aura) return;
        wisps.step(Verlet.H, rig.x(Rig.CHEST), rig.y(Rig.WAIST), vx, vy, time);
        smoke.follow(rig.x(Rig.PELVIS), rig.y(Rig.PELVIS));
        smokeClock += Verlet.H;
        if (++smokeSteps >= 2) { // 烟场 60Hz 就够了
            breathe(rig, smokeClock, time);
            smoke.step(smokeClock, vx, vy, airX, time);
            smokeClock = 0;
            smokeSteps = 0;
        }

        eyeClock += Verlet.H;
        float[] e = eyePos(rig);
        if (eyeClock >= 1f / 90) {
            eyeClock = 0;
            System.arraycopy(eye, 0, eye, 2, (EYE_N - 1) * 2);
            for (int i = 1; i < EYE_N; i++) {
                eye[i * 2] += (airX - 40) / 90f * 0.8f;
                eye[i * 2 + 1] += (16 + 30 * M.sin(i * 1.7f - time * 17)) / 90f;
            }
        }
        eye[0] = e[0];
        eye[1] = e[1];
    }

    private static final int[] EMIT = {Rig.HEAD, Rig.CHEST, Rig.PELVIS, Rig.KN_N, Rig.KN_F, Rig.AN_N, Rig.AN_F,
            Rig.WR_N, Rig.WR_F};
    private static final float[] EMIT_R = {19, 37, 39, 25, 25, 23, 23, 15, 15};
    private static final float[] EMIT_DARK = {1.6f, 3.6f, 3.8f, 3.6f, 3.6f, 5.0f, 5.0f, 1.8f, 1.8f};
    private static final float[] EMIT_VIOLET = {0, 0.4f, 0, 0, 0, 2.0f, 2.0f, 3.0f, 3.0f};

    /** 各关节往烟场里吐气，强弱像呼吸一样起伏 */
    private void breathe(Rig rig, float dt, float time) {
        float breath = 0.72f + 0.42f * M.sin(time * 2.3f);
        for (int i = 0; i < EMIT.length; i++) {
            int j = EMIT[i];
            float puff = breath * (0.4f + 1.2f * M.noise(time * 5 + i * 17.3f));
            float ox = rng.range(-9, 9), oy = rng.range(-7, 7);
            float x = rig.x(j) - Rig.OBL_X * rig.z(j) + ox - 6, y = rig.y(j) + oy;
            smoke.emit(x, y, EMIT_R[i], EMIT_DARK[i] * puff * dt * 1.7f, EMIT_VIOLET[i] * puff * dt * 1.5f);
        }
        // 三团绕身旋转的气旋：护身的那一圈
        for (int i = 0; i < 3; i++) {
            float a = time * 2.6f + i * M.TAU / 3;
            float x = rig.x(Rig.WAIST) - 8 + M.cos(a) * (60 + 9 * M.sin(time * 1.7f + i));
            float y = rig.y(Rig.WAIST) + 6 + M.sin(a) * 92;
            smoke.emit(x, y, 15, 7.5f * dt * breath, i == 0 ? 4.2f * dt : 0);
        }
        // 披风梢头不断脱出气团
        Band[] bands = {capeA, capeB, capeC};
        for (int b = 0; b < bands.length; b++) {
            float[] p = bands[b].v.p;
            int i = Band.N - 2 - (int) (M.noise(time * 3.1f + b * 11) * 7);
            int k = (i * Band.ROWS + 1 + (b == 1 ? (int) (time * 9) % 3 - 1 : 0)) * 3;
            smoke.emit(p[k] - Rig.OBL_X * p[k + 2], p[k + 1], 17, 3.6f * dt, b == 1 ? 1.8f * dt : 0.5f * dt);
        }
        for (int i = 0; i < wisps.count(); i += 2) {
            wisps.headWorld(i, tmp2);
            smoke.emit(tmp2[0], tmp2[1], 11, 4.5f * dt, i % 6 == 0 ? 3.4f * dt : 0);
        }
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
        float x = rig.ax[axis * 3] - Rig.OBL_X * rig.ax[axis * 3 + 2];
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

    private final float[] fw = new float[2], up = new float[2];

    // 墨分三层：近处焦墨、躯干重墨、远侧淡墨
    private static final float NEAR = 0, MID = 0.5f, FAR = 1;

    private final float[] inkU = new float[6];
    private float inkNow, inkTime;
    /** 画残影时整体压成淡墨 */
    private boolean washOnly;

    private float[] inkFor(float layer, float w, float h, float bleed) {
        inkU[0] = w;
        inkU[1] = h;
        inkU[2] = inkTime;
        inkU[3] = washOnly ? 1 : inkNow;
        inkU[4] = washOnly ? FAR : layer;
        inkU[5] = bleed;
        return inkU;
    }

    private final float[] quadXy = new float[8], quadUv = new float[8];
    private final int[] quadC = new int[8];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    /**
     * 把贴图部件钉到骨架上。meta = 挂点(x,y) + 贴图里的“上”(x,y)；
     * (fx,fy)/(ux,uy) 是屏幕上的前和上，kw、kl 是横向、纵向的缩放。
     */
    private void sprite(Gfx g, Tex t, float[] meta, float sx, float sy, float fx, float fy, float ux, float uy,
                        float kw, float kl, int color, float layer) {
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
        g.shaded(Shaders.INK, inkFor(layer, t.w, t.h, 2.6f), as.noise, t, quadXy, quadUv, quadC, 4, QUAD, 6, false);
    }

    private static final int TN = 5;
    private final float[] tubeXy = new float[TN * 4], tubeUv = new float[TN * 4];
    private final int[] tubeC = new int[TN * 4];
    private static final short[] TUBE_IDX = {0, 2, 1, 1, 2, 3, 2, 4, 3, 3, 4, 5, 4, 6, 5, 5, 6, 7, 6, 8, 7, 7, 8, 9};

    /** 三点两节、粗细起伏的衣袖/裤管：一笔毛边的墨 */
    private void tube(Gfx g, float ax, float ay, float bx, float by, float cx, float cy,
                      float w0, float w1, float w2, float w3, float w4, int color, float layer) {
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
            float d = M.hypot(tx, ty) + 1e-3f;
            float nx = -ty / d * w * 1.3f, ny = tx / d * w * 1.3f;
            tubeXy[i * 4] = x + nx;
            tubeXy[i * 4 + 1] = y + ny;
            tubeXy[i * 4 + 2] = x - nx;
            tubeXy[i * 4 + 3] = y - ny;
            tubeUv[i * 4] = 1;
            tubeUv[i * 4 + 2] = as.limb.w - 1;
            tubeUv[i * 4 + 1] = tubeUv[i * 4 + 3] = 4 + i * (as.limb.h - 8) / (TN - 1f);
            tubeC[i * 2] = tubeC[i * 2 + 1] = color;
        }
        g.shaded(Shaders.INK, inkFor(layer, as.limb.w, as.limb.h, 3), as.noise, as.limb, tubeXy, tubeUv, tubeC,
                TN * 2, TUBE_IDX, TUBE_IDX.length, false);
    }

    private void arm(Gfx g, View v, Rig rig, int sh, Sleeve sleeve, int color, float layer, int alpha) {
        float ex = px(v, rig, sh + 1), ey = py(v, rig, sh + 1), wx = px(v, rig, sh + 2), wy = py(v, rig, sh + 2);
        float sx = px(v, rig, sh), sy = py(v, rig, sh);
        tube(g, sx, sy, M.lerp(sx, ex, 0.55f), M.lerp(sy, ey, 0.55f), ex, ey, 8.4f, 8.6f, 6.6f, 6.4f, 5f, color, layer);
        // 缠带前臂：贴图顶端在肘、末端在腕
        float dx = ex - wx, dy = ey - wy, len = M.hypot(dx, dy) + 1e-3f;
        float ux = dx / len, uy = dy / len;
        sprite(g, as.forearm, ArtMeta.FOREARM, ex + ux * 3, ey + uy * 3, -uy, ux, ux, uy, 0.56f,
                Math.max(0.3f, len / 52), color, layer);
        // 手
        float hx = wx - px(v, rig, sh + 3), hy = wy - py(v, rig, sh + 3);
        float d = M.hypot(hx, hy) + 1e-3f;
        hx /= d;
        hy /= d;
        sprite(g, as.hand, ArtMeta.HAND, wx, wy, -hy, hx, hx, hy, 0.4f, 0.4f, color, layer);
        if (sleeve != null) sleeve.draw(g, v, as.noise, inkFor(layer, 1, 1, 3), alpha);
    }

    private void leg(Gfx g, View v, Rig rig, int hip, int color, float layer) {
        float hx = px(v, rig, hip), hy = py(v, rig, hip);
        float kx = px(v, rig, hip + 1), ky = py(v, rig, hip + 1), ax = px(v, rig, hip + 2), ay = py(v, rig, hip + 2);
        // 大腿宽、膝上鼓起灯笼裤、到踝收紧
        tube(g, hx, hy, kx, ky, ax, ay, 13.5f, 16f, 10f, 12.2f, 5.6f, color, layer);
        float sx = ax - kx, sy = ay - ky, sd = M.hypot(sx, sy) + 1e-3f;
        sx /= sd;
        sy /= sd;
        float fx = px(v, rig, hip + 3) - ax, fy = py(v, rig, hip + 3) - ay;
        float d = M.hypot(fx, fy) + 1e-3f;
        fx /= d;
        fy /= d;
        sprite(g, as.boot, ArtMeta.BOOT, ax, ay, fx, fy, -sx, -sy, 0.4f, 0.4f, color, layer);
    }

    private void torso(Gfx g, View v, Rig rig, int color) {
        project(rig, Rig.TORSO_F, 0.66f, fw);
        project(rig, Rig.TORSO_U, 0.5f, up);
        float nx = px(v, rig, Rig.NECK), ny = py(v, rig, Rig.NECK);
        sprite(g, as.torso, ArtMeta.TORSO, nx + up[0] * 2, ny + up[1] * 2, fw[0], fw[1], up[0], up[1], 0.45f, 0.45f,
                color, MID);
    }

    private void head(Gfx g, View v, Rig rig, int color) {
        project(rig, Rig.HEAD_F, 0.9f, fw);
        project(rig, Rig.HEAD_U, 0.62f, up);
        float nx = px(v, rig, Rig.NECK) + up[0] * 4, ny = py(v, rig, Rig.NECK) + up[1] * 4;
        sprite(g, as.head, ArtMeta.HEAD, nx, ny, fw[0], fw[1], up[0], up[1], 0.4f, 0.4f, color, NEAR + 0.2f);
        if (!hatAway) sprite(g, as.hat, ArtMeta.HAT, nx, ny, fw[0], fw[1], up[0], up[1], 0.4f, 0.4f, color, NEAR);
    }

    /** 斗笠脱手时的位置和缩放，供笠刃飞行用 */
    void hatHome(View v, Rig rig, float[] out) {
        project(rig, Rig.HEAD_U, 0.62f, up);
        out[0] = px(v, rig, Rig.NECK) + up[0] * 22;
        out[1] = py(v, rig, Rig.NECK) + up[1] * 22;
    }

    /** 飞行中的斗笠：以笠心为轴旋转 */
    void flyingHat(Gfx g, float x, float y, float angle, float scale, int color) {
        float ux = M.sin(angle), uy = -M.cos(angle);
        float[] meta = hatCentre;
        meta[0] = as.hat.w * 0.52f;
        meta[1] = as.hat.h * 0.56f;
        boolean wash = washOnly;
        washOnly = false;
        inkNow = 0;
        sprite(g, as.hat, meta, x, y, -uy, ux, ux, uy, 0.4f * scale, 0.4f * scale, color, NEAR);
        washOnly = wash;
    }

    private final float[] hatCentre = {0, 0, 0, -1};

    private final Brush spine = new Brush();

    /** 腾空时沿脊背落一笔焦墨，把头、身、腿连成一个整体 */
    private void spineStroke(Gfx g, View v, Rig rig, int alphaBits) {
        float amount = inkNow * ((alphaBits >>> 24) / 255f);
        if (amount < 0.05f) return;
        float nx = px(v, rig, Rig.NECK), ny = py(v, rig, Rig.NECK);
        float cx = px(v, rig, Rig.CHEST), cy = py(v, rig, Rig.CHEST);
        float wx = px(v, rig, Rig.WAIST), wy = py(v, rig, Rig.WAIST);
        float hx = px(v, rig, Rig.PELVIS), hy = py(v, rig, Rig.PELVIS);
        float[] x = {M.lerp(nx, cx, 0.2f), cx, wx, hx, hx + (hx - wx) * 1.1f};
        float[] y = {M.lerp(ny, cy, 0.2f), cy, wy, hy, hy + (hy - wy) * 1.1f};
        float[] w = {9, 19, 15, 17, 3};
        spine.begin();
        for (int i = 0; i < x.length; i++) spine.add(x[i], y[i], w[i], M.alpha(0xF0120A22, amount));
        spine.draw(g, as.brush, false);
    }

    /** 不含披风和死气的本体；tint、alpha 供残影染色 */
    private void body(Gfx g, View v, Rig rig, boolean full, int tint, float alpha) {
        int a = (int) (M.clamp(alpha, 0, 1) * 255) << 24;
        int near = tint & 0xFFFFFF | a, far = M.mix(0xFF000000, tint, 0.68f) & 0xFFFFFF | a;
        float torsoZ = rig.z(Rig.CHEST);
        boolean nFront = rig.z(Rig.EL_N) >= torsoZ - 2, fFront = rig.z(Rig.EL_F) > torsoZ + 4;
        Sleeve sn = full ? sleeveN : null, sf = full ? sleeveF : null;
        if (!fFront) arm(g, v, rig, Rig.SH_F, sf, far, FAR, far);
        if (!nFront) arm(g, v, rig, Rig.SH_N, sn, far, FAR, far);
        leg(g, v, rig, Rig.HIP_F, far, FAR);
        leg(g, v, rig, Rig.HIP_N, near, NEAR);
        if (full) spineStroke(g, v, rig, a);
        if (full) {
            skirt.draw(g, v, as.noise, inkFor(MID, 1, 1, 3.5f), near);
            streamers[6].draw(g, v, as.noise);
        }
        torso(g, v, rig, near);
        if (full) streamers[5].draw(g, v, as.noise);
        head(g, v, rig, near);
        if (fFront) arm(g, v, rig, Rig.SH_F, sf, near, MID, near);
        if (nFront) arm(g, v, rig, Rig.SH_N, sn, near, NEAR, near);
    }

    void draw(Gfx g, View v, Rig rig) {
        inkNow = ink;
        inkTime = v.time % 64;
        smoke.upload();
        drawSmoke(g, v, 0.8f - 0.3f * ink);
        wisps.draw(g, v, false);
        capeC.draw(g, v, as.noise, 0xFFDCD0F0, 0.9f, 1.08f);
        capeA.draw(g, v, as.noise, 0xFFF0E8FF, 0.92f, 1f);
        streamers[1].draw(g, v, as.noise);
        streamers[3].draw(g, v, as.noise);
        streamers[4].draw(g, v, as.noise);
        capeB.draw(g, v, as.noise, 0xFFFFFFFF, 0.96f, 0.92f);
        streamers[0].draw(g, v, as.noise);
        streamers[2].draw(g, v, as.noise);
        if (ink > 0.05f) { // 淡墨底稿：错开一点先晕一层，浓淡就分出了前后
            washOnly = true;
            g.save();
            g.translate(-17, 9);
            body(g, v, rig, false, 0xFFC4B8DC, 0.62f * ink);
            g.restore();
            washOnly = false;
        }
        for (Streamer s : streamers) s.thin = ink;
        body(g, v, rig, true, 0xFFFFFFFF, 1);
        if (ink < 0.95f) drawSmoke(g, v, 0.3f * (1 - ink)); // 薄薄一层罩在身前，烟和人就不分层了
        eyeGlow(g, v);
        wisps.draw(g, v, true);
        // 脚下的紫焰
        for (int an : new int[]{Rig.AN_N, Rig.AN_F}) {
            float f = 0.7f + 0.3f * M.noise(v.time * 9 + an);
            g.glow(px(v, rig, an) + 3, py(v, rig, an) + 7, 15 * f, 0x387A2CE0, true);
        }
    }

    /** 疾步时脚下拖出的一股墨烟（原画里那团），起伏着向后甩 */
    void groundWisp(Gfx g, View v, float x, float y) {
        if (groundInk < 0.02f) return;
        Tex t = as.ink;
        float sx = v.sx(x, 0) + 34, sy = v.sy(y, 0) + 10;
        float w = t.w * 0.86f, h = t.h * 0.56f * (1 + 0.1f * M.sin(v.time * 9));
        for (int i = 0; i < 4; i++) {
            boolean left = (i & 1) == 0, top = i < 2;
            quadXy[i * 2] = sx - (left ? w * (1.02f + 0.08f * M.sin(v.time * 7)) : 0);
            quadXy[i * 2 + 1] = sy - (top ? h : 0) + (left ? 7 * M.sin(v.time * 11) : 0);
            quadUv[i * 2] = left ? 0 : t.w;
            quadUv[i * 2 + 1] = top ? 0 : t.h;
            quadC[i] = M.alpha(0xFFFFFFFF, groundInk * (left ? 0.55f : 0.9f));
        }
        g.tris(t, quadXy, quadUv, quadC, 4, QUAD, 6, 0, false);
    }

    private final float[] smokeU = new float[7];

    private void drawSmoke(Gfx g, View v, float gain) {
        float l = v.sx(smoke.left, 0), t = v.sy(smoke.top, 0);
        smokeU[0] = l;
        smokeU[1] = t;
        smokeU[2] = Smoke.CELL;
        smokeU[3] = v.time % 64;
        smokeU[4] = Smoke.W;
        smokeU[5] = Smoke.H;
        smokeU[6] = gain;
        g.effect(Shaders.SMOKE, l, t, l + Smoke.W * Smoke.CELL, t + Smoke.H * Smoke.CELL, smokeU, as.noise, smoke.tex);
    }

    /** 紫瞳 + 眼尾电光：拖尾跟着头走，动作越快拉得越长 */
    private void eyeGlow(Gfx g, View v) {
        float ex = v.sx(eye[0], 0), ey = v.sy(eye[1], 0);
        for (int pass = 0; pass < 2; pass++) {
            float width = pass == 0 ? 4.2f : 1.3f;
            int color = pass == 0 ? 0xB07A2CFF : 0xF0E0B8FF;
            for (int i = 0; i < EYE_N; i++) {
                int a = Math.max(0, i - 1) * 2, b = Math.min(EYE_N - 1, i + 1) * 2;
                float x = v.sx(eye[i * 2], 0), y = v.sy(eye[i * 2 + 1], 0);
                float dx = eye[b] - eye[a], dy = -(eye[b + 1] - eye[a + 1]);
                float d = M.hypot(dx, dy) + 1e-3f;
                float u = i / (EYE_N - 1f);
                float jag = i == 0 ? 0 : (M.noise(v.time * 22 + i * 3.1f) - 0.5f) * 5 * Math.min(1, u * 3);
                float nx = -dy / d, ny = dx / d;
                float half = width * (1 - u) * (i == 0 ? 0.5f : 1);
                strip[i * 4] = x + nx * (jag + half);
                strip[i * 4 + 1] = y + ny * (jag + half);
                strip[i * 4 + 2] = x + nx * (jag - half);
                strip[i * 4 + 3] = y + ny * (jag - half);
                stripC[i * 2] = stripC[i * 2 + 1] = M.alpha(color, 1 - u * u);
            }
            g.tris(null, strip, null, stripC, EYE_N * 2, stripIdx, stripIdx.length, 0, false);
        }
        float pulse = 0.85f + 0.15f * M.sin(v.time * 7);
        g.glow(ex, ey, 15 * pulse, 0xAA8A30FF, true);
        g.glow(ex, ey, 4.5f, 0xFFF4DCFF, true);
    }

    // ---------------------------------------------------------------- 残影

    /** 某一刻的淡墨身影：本体 + 主披风的走向 */
    static final class Ghost {
        final Rig rig = new Rig();
        final float[] cape = new float[Band.N * Band.ROWS * 3];
        float age = 1e9f, life = 0.3f, strength = 0.5f;
        int tint;
    }

    void capture(Ghost ghost, Rig rig, int tint) {
        ghost.rig.copyFrom(rig);
        System.arraycopy(capeB.v.p, 0, ghost.cape, 0, ghost.cape.length);
        ghost.age = 0;
        ghost.tint = tint;
    }

    void drawGhost(Gfx g, View v, Ghost ghost, float alpha) {
        inkTime = ghost.age;
        capeB.mesh(g, v, as.noise, ghost.cape, M.alpha(ghost.tint, alpha), 2.2f, 0.9f, 1.15f, v.time);
        washOnly = true;
        body(g, v, ghost.rig, false, ghost.tint, alpha);
        washOnly = false;
    }
}
