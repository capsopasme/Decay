package io.github.capsopasme.decay.game;

/** 新世界用的着色器：编号接在 {@link Shaders} 后头，源码在 GlPaint。只有 OpenGL 后端认得 */
public final class Paints {
    /**
     * RELIEF 离线雕好的浮雕（R 主光 G 天光 B 材质 A 覆盖）按场景上色；顶点色的 rgb 不是颜色：r 隔着多少雾、g 压暗、b 随风摆，a 是不透明度。
     * HEAVEN 天；MIRROR 地平线到近岸的那片远水；VEIL 一层会流动的薄雾；SILK 光带；WING 带花纹的蛾翼；FORM 实时算的立体（顶点色的 rgb 是法线，a 是烧红了几成）；
     * GRADE 整屏收尾（近水的倒影、柔光、拉伸、冲击波、时停、暗角）；BEAM 光柱和激光；GLASS 半透明的东西（鳐、光茧）；LIMB 雕好的怪物零件（贴图是法线，体积图是料子；顶点色 rg 是转了多少、b 是明暗和左右翻）；SLASH 刀光（v 从里缘到外缘）；
     * ORB 把整层画面装进一颗玻璃珠：边上弯进去，沿着球面一圈反光（珠子外头是透明的）；
     * ASH 首领的死相：顺着一个方向烧化、结冰、烧成铁水（顶点色 rg 是在整个身子里的位置、b 是明暗）
     */
    public static final int RELIEF = Shaders.COUNT, HEAVEN = RELIEF + 1, MIRROR = RELIEF + 2, VEIL = RELIEF + 3, SILK = RELIEF + 4, WING = RELIEF + 5,
            FORM = RELIEF + 6, GRADE = RELIEF + 7, BEAM = RELIEF + 8, GLASS = RELIEF + 9, LIMB = RELIEF + 10, SLASH = RELIEF + 11, ASH = RELIEF + 12, ORB = RELIEF + 13, ALL = RELIEF + 14;

    static final String[][] FLOATS = {
            {"s0:3", "l0:3", "s1:3", "l1:3", "fog:3", "time:1", "glow:1"},
            {"res:2", "time:1", "top:3", "mid:3", "low:3", "sunc:3", "sun:3", "star:1", "aurora:1", "moon:1", "scroll:1", "lift:1"},
            {"y0:1", "time:1", "scroll:1", "low:3", "mid:3", "sunc:3", "sun:1"},
            {"c:3", "time:1", "scroll:1", "k:1", "y:2"},
            {"time:1", "a:3", "b:3", "len:1", "soft:1"},
            {"time:1", "a:3", "b:3", "c:3", "lit:1", "charge:1", "melt:1"},
            {"time:1", "s:3", "l:3", "r:3", "e:3", "p:4", "flash:1"},
            {"frame:4", "focus:2", "radial:1", "split:1", "smear:2", "wave:4", "line:1", "sea:3", "sunc:3", "sun:1", "time:1", "scroll:1", "bloom:1", "dark:1", "grey:1", "cold:3", "flash:4"},
            {"time:1", "a:3", "b:3", "len:1", "grow:1"},
            {"time:1", "a:3", "b:3", "l:3", "stars:1"},
            {"time:1", "s0:3", "l0:3", "s1:3", "l1:3", "s2:3", "l2:3", "rim:3", "hot:3", "p:4"},
            {"time:1", "a:3", "b:3", "grow:1", "fade:1"},
            {"time:1", "box:2", "org:2", "dir:4", "k:1", "hot:3", "rim:3", "p:4"},
            {"frame:4", "orb:4", "k:1", "time:1", "rim:3"}};

    static String[] floats(int shader) {
        return shader < Shaders.COUNT ? Shaders.FLOATS[shader] : FLOATS[shader - Shaders.COUNT];
    }

    /** 给渲染后端用 */
    public static String[] uniforms(int shader) {
        return floats(shader);
    }

    private Paints() {
    }
}
