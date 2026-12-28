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
     * 套着色器的三角形网格：子贴图依次对应 {@link Shaders#CHILDREN} 里的名字（用不到的给 null），
     * uv 是贴图的像素坐标，colors 与着色结果相乘。
     */
    void shaded(int shader, float[] u, Tex noise, Tex tex, Tex map, float[] xy, float[] uv, int[] colors, int verts,
                short[] idx, int count, boolean add);

    /** 用 {@link Shaders} 里的着色器填一个矩形 */
    void effect(int shader, float l, float t, float r, float b, float[] u, Tex t0, Tex t1);

    /** 层向四周多录这么宽（逻辑像素），倾斜和模糊时边上才有东西 */
    float LAYER_PAD = 90;

    /** 接下来画的先收进一张离屏的层里（可以嵌套）。打开和关闭时画布上只能有整屏的平移旋转 */
    void openLayer();

    /** 可选优化：指定层边缘留白，并可只追踪/模糊紧致包围盒。非 GL 后端直接退回 {@link #openLayer()} */
    default void openLayer(float pad, boolean tightBounds) {
        openLayer();
    }

    /** 后端是否支持 Early-Z 深度预通道（仅 OpenGL ES 后端为真） */
    default boolean supportsDepthPrepass() {
        return false;
    }

    default void beginDepthPrepass() {
    }

    default void beginDepthTest() {
    }

    default void endDepthTest() {
    }

    /** 收尾用的整屏层：后端记下里面哪儿在发光，收层时给它做泛光。不支持的后端就是普通的整屏层 */
    default void openLitLayer() {
        openLayer(0, false);
    }

    /** 在收尾层里：打开以后画的半透明东西也算发光，会跟着泛光（火焰、刀光这种不是加色画的） */
    default void lumen(boolean on) {
    }

    /**
     * 收尾并落到画面上。
     *
     * @param blur 高斯模糊半径，0 为不模糊
     * @param lens  整层过一遍的着色器：{@link Shaders#LENS} 或 {@link Shaders#HALT}
     * @param u     它的参数，null 为不用；前三格由后端填像素比例和原点
     * @param noise 着色器要噪声时给，否则 null
     */
    void closeLayer(float blur, int lens, float[] u, Tex noise);

    void text(String s, float x, float y, float size, int color, int align);
}
