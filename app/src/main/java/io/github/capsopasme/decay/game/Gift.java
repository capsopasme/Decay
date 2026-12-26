package io.github.capsopasme.decay.game;

/** 寿礼：逢十的生辰摆出三样，斩哪样得哪样，这一世都带着，同一样可以叠 */
final class Gift {
    static final int FLIP = 0, REACH = 1, LOTUS = 2, LIFE = 3, WIND = 4, GREED = 5, MASK = 6, SHELL = 7, MIRROR = 8, NIGHT = 9, COUNT = 10;
    static final String[] SIGN = {"翻", "影", "莲", "命", "风", "寿", "鬼", "茧", "镜", "夜"};
    static final String[] WHAT = {"空中多翻一次", "斩得更远", "坠星开墨莲", "多一朵魂火", "御风更久", "夺寿更多", "鬼面自己去咬", "隔阵挡一下", "一刀斩两个", "夜来得更快更长"};
    /** 最多叠几层；最高活到多少岁之后才会出现 */
    static final int[] MOST = {2, 2, 3, 2, 2, 3, 3, 2, 1, 2};
    static final int[] OPENS = {0, 0, 0, 0, 0, 0, 10, 18, 26, 34};

    final int[] has = new int[COUNT];

    void clear() {
        java.util.Arrays.fill(has, 0);
    }

    /** 挑三样不同的、还没叠满的 */
    void deal(Rng rng, int best, int[] out) {
        for (int i = 0; i < out.length; i++) {
            out[i] = -1;
            for (int tries = 0; tries < 60; tries++) {
                int k = rng.below(COUNT);
                if (OPENS[k] > best || has[k] >= MOST[k]) continue;
                boolean dup = false;
                for (int j = 0; j < i; j++) dup |= out[j] == k;
                if (dup) continue;
                out[i] = k;
                break;
            }
        }
    }
}
