package io.github.capsopasme.decay.game;

/** 贴图句柄。素材图按文件名加载；运行时生成的（噪声、烟场）带像素数组。 */
public final class Tex {
    public final String name;
    public final int w, h;
    /** 运行时贴图的像素 (0xAARRGGBB)；素材贴图为 null */
    public final int[] px;
    /** 可选双通道紧凑像素（Smoke 用，GL 后端直接上传 GL_RG8，零转换） */
    public byte[] rg;
    public final boolean repeat;
    /** 像素改过一次就加一，后端据此重新上传 */
    public int version = 1;
    /** 同尺寸的体积图（法线与厚度），见 tools/art/make_volume.py；没有则 null */
    public Tex vol;
    /** 后端自己的缓存 */
    public Object cache;

    public Tex(String name, int w, int h) {
        this.name = name;
        this.w = w;
        this.h = h;
        this.px = null;
        this.repeat = false;
    }

    public Tex(String name, int w, int h, int[] px, boolean repeat) {
        this.name = name;
        this.w = w;
        this.h = h;
        this.px = px;
        this.repeat = repeat;
    }
}
