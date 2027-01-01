package io.github.capsopasme.decay.game;

/**
 * 镜片：景深、动态模糊、色散、冲击波折射、黑白定格。全部按真实时间推进，不受慢动作和顿帧影响。
 * 平时一概为零，不占一点性能；只在关键瞬间打开。
 */
final class Lens {
    /** 远景、角色各自的失焦程度（模糊半径） */
    float back, body;
    private float wantBack, wantBody, rack = 9;

    /** 从焦点向外的拉伸模糊，和整体的方向模糊（逻辑像素） */
    private float radial, smearX, smearY, split;
    /** 黑白定格：先正后反，各占一小段 */
    private float still, stillTime;
    private float waveX, waveY, waveR, wavePush;
    private float grey, wantGrey;

    private final float[] u = new float[17];

    // ---------------------------------------------------------------- 调度

    /** 把焦点交给谁：rate 越大切得越快 */
    void focus(float backBlur, float bodyBlur, float rate) {
        wantBack = backBlur;
        wantBody = bodyBlur;
        rack = rate;
    }

    /** 切镜时直接到位 */
    void cut(float backBlur, float bodyBlur) {
        focus(backBlur, bodyBlur, 9);
        back = backBlur;
        body = bodyBlur;
    }

    /** 眨一下眼：整个画面虚一瞬又立刻合焦 */
    void blink(float amount) {
        body = Math.max(body, amount);
    }

    /** 推拉感：四周向焦点拉伸 */
    void rush(float amount) {
        radial = Math.max(radial, amount);
    }

    void smear(float x, float y) {
        if (M.hypot(x, y) > M.hypot(smearX, smearY)) {
            smearX = x;
            smearY = y;
        }
    }

    /** 到了就停：拖影赶紧收掉，落点要看得清 */
    void settle(float dt) {
        smearX = M.approach(smearX, 0, 26, dt);
        smearY = M.approach(smearY, 0, 26, dt);
    }

    void split(float px) {
        split = Math.max(split, px);
    }

    /** 黑白定格 seconds 秒（真实时间） */
    void still(float seconds) {
        still = stillTime = seconds;
    }

    /** 冲击波把背后的画面推弯；世界半径和力度每步给一次。x 是真实坐标，中途转身也不会跟着跑 */
    void wave(float x, float y, float r, float push) {
        waveX = x;
        waveY = y;
        waveR = r;
        wavePush = M.clamp(push, -54, 54); // 再大，圈上的画面就叠到一块儿去了
    }

    void fade(float amount) {
        wantGrey = amount;
    }

    void clear() {
        cut(0, 0);
        radial = smearX = smearY = split = still = wavePush = grey = wantGrey = 0;
    }

    void update(float dt) {
        back = M.approach(back, wantBack, rack, dt);
        body = M.approach(body, wantBody, rack, dt);
        radial = M.approach(radial, 0, 9, dt);
        smearX = M.approach(smearX, 0, 12, dt);
        smearY = M.approach(smearY, 0, 12, dt);
        split = M.approach(split, 0, 10, dt);
        grey = M.approach(grey, wantGrey, 14, dt);
        still = Math.max(0, still - dt);
        wavePush = M.approach(wavePush, 0, 5, dt);
    }

    static boolean soft(float blur) {
        return blur > 0.4f;
    }

    boolean active() {
        return radial > 0.004f || M.hypot(smearX, smearY) > 1.2f || split > 0.5f || still > 0 || wavePush > 0.8f || grey > 0.02f;
    }

    /** 参数前三格（像素比例和原点）由后端填 */
    float[] params(int side, float focusX, float focusY, float worldX, float worldY, float zoom) {
        u[4] = focusX;
        u[5] = focusY;
        u[6] = radial;
        u[7] = split;
        u[8] = side * smearX;
        u[9] = smearY;
        u[10] = still <= 0 ? 0 : still > stillTime * 0.45f ? 1 : -1;
        u[11] = grey;
        u[12] = worldX;
        u[13] = worldY;
        u[14] = waveR * zoom;
        u[15] = wavePush * zoom;
        return u;
    }

    /** 填进 {@link Paints#GRADE} 的参数表里（前四格由后端填） */
    void into(float[] o, float focusX, float focusY, float worldX, float worldY, float zoom) {
        o[4] = focusX;
        o[5] = focusY;
        o[6] = radial;
        o[7] = split;
        o[8] = smearX;
        o[9] = smearY;
        o[10] = worldX;
        o[11] = worldY;
        o[12] = waveR * zoom;
        o[13] = wavePush * zoom;
    }

    float waveX() {
        return waveX;
    }

    float waveY() {
        return waveY;
    }
}
