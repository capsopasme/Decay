package io.github.capsopasme.decay.game;

/** 数学小工具 */
public final class M {
    public static final float PI = (float) Math.PI, TAU = PI * 2, DEG = PI / 180;

    private static final float[] SIN = new float[4097];

    static {
        for (int i = 0; i <= 4096; i++) SIN[i] = (float) Math.sin(i * (Math.PI * 2 / 4096));
    }

    /** 查表正弦，布料和烟场里每帧要用上万次 */
    public static float sin(float r) {
        return SIN[(int) (r * (4096 / TAU)) & 4095];
    }

    public static float cos(float r) {
        return SIN[((int) (r * (4096 / TAU)) + 1024) & 4095];
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float smooth(float a, float b, float x) {
        float t = clamp((x - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** 与帧率无关的指数趋近（小步长走 Padé [2/2] 有理近似，误差 < 2e-5，免去逐帧数百次 Math.exp） */
    public static float approach(float v, float target, float rate, float dt) {
        float x = rate * dt;
        if (x <= 0f) return v;
        float k;
        if (x <= 0.5f) {
            float x2 = x * x;
            k = (12f - 6f * x + x2) / (12f + 6f * x + x2);
        } else {
            k = (float) Math.exp(-x);
        }
        return target + (v - target) * k;
    }

    public static float sign(float v) {
        return v < 0 ? -1 : 1;
    }

    public static float hypot(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    public static int alpha(int color, float a) {
        int v = (int) (clamp(a, 0, 1) * (color >>> 24) + 0.5f);
        return (color & 0xFFFFFF) | v << 24;
    }

    public static int gray(float k, float a) {
        int v = (int) (clamp(k, 0, 1) * 255);
        return (int) (clamp(a, 0, 1) * 255) << 24 | v << 16 | v << 8 | v;
    }

    public static int mix(int c0, int c1, float t) {
        t = clamp(t, 0, 1);
        int a = (int) lerp(c0 >>> 24, c1 >>> 24, t), r = (int) lerp(c0 >> 16 & 255, c1 >> 16 & 255, t);
        int g = (int) lerp(c0 >> 8 & 255, c1 >> 8 & 255, t), b = (int) lerp(c0 & 255, c1 & 255, t);
        return a << 24 | r << 16 | g << 8 | b;
    }

    /** 整数哈希到 [0,1) */
    public static float hash(int n) {
        n = (n << 13) ^ n;
        n = n * (n * n * 15731 + 789221) + 1376312589;
        return (n & 0x7fffffff) / 2147483648f;
    }

    /** 一维平滑噪声 [0,1) */
    public static float noise(float x) {
        int i = (int) Math.floor(x);
        float f = x - i;
        f = f * f * (3 - 2 * f);
        return lerp(hash(i), hash(i + 1), f);
    }

    private M() {
    }
}
