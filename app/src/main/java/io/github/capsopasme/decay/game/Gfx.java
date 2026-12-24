package io.github.capsopasme.decay.game;

/**
 * 游戏只通过这个接口画图：手机上是硬件加速 Canvas + AGSL，电脑预览用 Skia 重放同一套指令和着色器。
 * 坐标单位是逻辑像素（画面高 720），颜色 0xAARRGGBB。
 */
public interface Gfx {
    int LEFT = 0, CENTER = 1, RIGHT = 2;

    void save();

    void restore();

    void translate(float x, float y);

    /** 叠加仿射变换：x' = a x + c y + e，y' = b x + d y + f */
    void affine(float a, float b, float c, float d, float e, float f);

    void rect(float l, float t, float r, float b, int color);

    void circle(float x, float y, float r, int color);

    /** 中心到边缘淡出的圆；add 为真时加色叠加（发光） */
    void glow(float x, float y, float r, int color, boolean add);

    void line(float x1, float y1, float x2, float y2, float width, int color);

    /** 填充多边形，xy 为 x0,y0,x1,y1…，n 为点数 */
    void poly(float[] xy, int n, int color);

    /** 竖直渐变填充的多边形 */
    void polyGrad(float[] xy, int n, float y0, int c0, float y1, int c1);

    /**
     * 三角形网格。tex 为 null 时只用顶点色；uv 为贴图像素坐标；colors 与贴图相乘。
     * lift 是在结果上加的颜色（做里衬提亮、残影用），0 表示不加。
     */
    void tris(Tex t, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, int lift, boolean add);

    /**
     * 套着色器的三角形网格（{@link Shaders#GAS}、{@link Shaders#INK}）：着色器的子贴图固定叫 noise 和 tex，
     * uv 是 tex 的像素坐标，colors 与着色结果相乘。
     */
    void shaded(int shader, float[] u, Tex noise, Tex tex, float[] xy, float[] uv, int[] colors, int verts,
                short[] idx, int count, boolean add);

    /** 用 {@link Shaders} 里的着色器填一个矩形 */
    void effect(int shader, float l, float t, float r, float b, float[] u, Tex t0, Tex t1);

    void text(String s, float x, float y, float size, int color, int align);
}
