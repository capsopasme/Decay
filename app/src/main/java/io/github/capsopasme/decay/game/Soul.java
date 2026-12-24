package io.github.capsopasme.decay.game;

/** 魂体材质：光照环境与各部件共用的着色参数。每画一个部件，先告诉它贴图在屏幕上的朝向，法线才转得对 */
final class Soul {
    private final float[] u = new float[14];
    /** 近处 0，远侧 1：越远越沉、越淡 */
    static final float NEAR = 0, MID = 0.35f, FAR = 1;

    /** 招式打来的光：方向（屏幕，y 向下，z 朝观众）与强度 */
    float lampX, lampY = -0.5f, lampZ = 0.6f, lamp;
    /** 残日的暖光，入夜归零 */
    float warm = 1;
    /** 0 凝实，1 化开 */
    float melt;
    float time, layer;

    /** 贴图 +x、+y 在屏幕上的方向（不必归一） */
    void axes(float xx, float xy, float yx, float yy) {
        light(u, 4, xx, xy, yx, yy);
    }

    /** 往参数表里写 朝向(4)、招式光(4)、暖光(1) */
    void light(float[] out, int o, float xx, float xy, float yx, float yy) {
        float a = M.hypot(xx, xy) + 1e-4f, b = M.hypot(yx, yy) + 1e-4f;
        out[o] = xx / a;
        out[o + 1] = xy / a;
        out[o + 2] = yx / b;
        out[o + 3] = yy / b;
        float d = (float) Math.sqrt(lampX * lampX + lampY * lampY + lampZ * lampZ) + 1e-4f;
        out[o + 4] = lampX / d;
        out[o + 5] = lampY / d;
        out[o + 6] = lampZ / d;
        out[o + 7] = lamp;
        out[o + 8] = warm;
    }

    /** 大氅着色器里的虚拟贴图尺寸；织物的 uv 都按它给 */
    static final float CLOTH_W = 512, CLOTH_H = 128;
    private final float[] cloth = new float[15];

    /** 和大氅同一种材质的布：x 顺着垂下去的方向，y 横过去 */
    void drape(Gfx g, Tex noise, float flow, float seed, float loose, float tongues, float alongX, float alongY,
               float acrossX, float acrossY, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count) {
        light(cloth, 6, alongX, alongY, acrossX, acrossY);
        cloth[0] = CLOTH_W;
        cloth[1] = CLOTH_H;
        cloth[2] = flow % 256;
        cloth[3] = seed;
        cloth[4] = loose;
        cloth[5] = tongues;
        g.shaded(Shaders.MANTLE, cloth, noise, null, null, xy, uv, colors, verts, idx, count, false);
    }

    void draw(Gfx g, Tex noise, Tex tex, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count) {
        u[0] = tex.w;
        u[1] = tex.h;
        u[2] = time;
        u[3] = layer;
        u[13] = melt;
        g.shaded(Shaders.SOUL, u, noise, tex, tex.vol, xy, uv, colors, verts, idx, count, false);
    }
}
