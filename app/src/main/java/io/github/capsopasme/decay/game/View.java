package io.github.capsopasme.decay.game;

/** 世界坐标（y 向上）到屏幕逻辑坐标 */
final class View {
    /** 镜头左下角对应的世界坐标 */
    float camX, camY;
    /** 地面基准线在屏幕上的高度 */
    float base = 570;
    /** time 是天地的钟，时停时不走；clock 是主角自己的钟 */
    float time, clock, shakeX, shakeY;
    /** 斜投影的横向系数，跟着主角转身 */
    float obl = Rig.OBL_X;

    float sx(float x, float z) {
        return x - camX - obl * z + shakeX;
    }

    float sy(float y, float z) {
        return base - (y - camY) + Rig.OBL_Y * z + shakeY;
    }
}
