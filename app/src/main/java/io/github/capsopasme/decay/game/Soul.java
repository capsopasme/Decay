package io.github.capsopasme.decay.game;

/** 魂体材质：光照环境与各部件共用的着色参数。每画一个部件，先告诉它贴图在屏幕上的朝向，法线才转得对 */
final class Soul {
    private final float[] u = new float[15];
    /** 近处 0，远侧 1：越远越沉、越淡 */
    static final float NEAR = 0, MID = 0.35f, FAR = 1;

    /** 招式打来的光：方向（屏幕，y 向下，z 朝观众）与强度 */
    float lampX, lampY = -0.5f, lampZ = 0.6f, lamp;
    /** 残日的暖光，入夜归零 */
    float warm = 1;
    /** 0 凝实，1 化开 */
    float melt;
    /** 0 照常上色，1 画成墨影：墨黑的身子，边上一圈青光（书吏描出来的那个他）；2 整个涂成青光，垫在墨影后头当描边 */
    float ink;
    float time, layer;
    /** 画面此刻是不是左右翻着画的（主角朝左）：光永远从真实的那一侧来 */
    float side = 1;

    /** 贴图 +x、+y 在屏幕上的方向（不必归一） */
    void axes(float xx, float xy, float yx, float yy) {
        light(u, 4, xx, xy, yx, yy);
    }

    /** 往参数表里写 朝向(4)、招式光(4)、暖光(1) */
    void light(float[] out, int o, float xx, float xy, float yx, float yy) {
        float a = M.hypot(xx, xy) + 1e-4f, b = M.hypot(yx, yy) + 1e-4f;
        out[o] = side * xx / a;
        out[o + 1] = xy / a;
        out[o + 2] = side * yx / b;
        out[o + 3] = yy / b;
        float d = (float) Math.sqrt(lampX * lampX + lampY * lampY + lampZ * lampZ) + 1e-4f;
        out[o + 4] = side * lampX / d;
        out[o + 5] = lampY / d;
        out[o + 6] = lampZ / d;
        out[o + 7] = lamp;
        out[o + 8] = warm;
    }

    private final float[] cloth = new float[15];

    /** 立绘上的布和皮子：保留原画的颜色和笔触，再打光。朝向先用 {@link #axes} 给好 */
    void paint(Gfx g, Tex noise, Tex tex, float flow, float stir, float[] xy, float[] uv, int[] colors, int verts,
               short[] idx, int count) {
        cloth[0] = tex.w;
        cloth[1] = tex.h;
        cloth[2] = flow % 256;
        cloth[3] = stir;
        System.arraycopy(u, 4, cloth, 4, 9);
        cloth[13] = melt;
        cloth[14] = ink;
        g.shaded(Shaders.CLOTH, cloth, noise, tex, tex.vol, xy, uv, colors, verts, idx, count, false);
    }

    void draw(Gfx g, Tex noise, Tex tex, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count) {
        u[0] = tex.w;
        u[1] = tex.h;
        u[2] = time;
        u[3] = layer;
        u[13] = melt;
        u[14] = ink;
        g.shaded(Shaders.SOUL, u, noise, tex, tex.vol, xy, uv, colors, verts, idx, count, false);
    }
}
