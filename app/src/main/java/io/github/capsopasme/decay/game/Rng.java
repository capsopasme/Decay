package io.github.capsopasme.decay.game;

/** 小巧的 xorshift 随机数，给定种子可复现 */
public final class Rng {
    private long s;

    public Rng(long seed) {
        s = seed * 0x9E3779B97F4A7C15L + 1;
    }

    public float next() {
        s ^= s << 13;
        s ^= s >>> 7;
        s ^= s << 17;
        return (s >>> 40) / (float) (1 << 24);
    }

    public float range(float a, float b) {
        return a + (b - a) * next();
    }

    public int below(int n) {
        return (int) (next() * n);
    }
}
