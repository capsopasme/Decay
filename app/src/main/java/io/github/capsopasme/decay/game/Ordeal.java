package io.github.capsopasme.decay.game;

/**
 * 一重一重往上加的难。每过一道坎换一重：新花样放出来，原来那些挨得更近，留给人看清再动手的工夫更短。
 * 速度七分钟到顶，重数没有顶：过了第八重还在往上数，只是各样数值有个人还反应得过来的底。
 */
final class Ordeal {
    /** 到第几秒算第几重；最后一道往后每隔 {@link #STEP} 秒再加一重 */
    private static final float[] AT = {0, 32, 70, 112, 160, 212, 268, 328, 392};
    private static final float STEP = 70;
    private static final String[] NAME = {"", "风起", "疾风", "追风", "逐日", "破阵", "踏虚", "忘形", "无间"};
    private static final String[] HINT = {"", "红晶会自己飞过来了：贴地的跳，齐头的滑", "地缝一亮就要出事 · 顺风的地方越跑越快", "晶墙上的口子会乱窜 · 抖的石板别踩", "晶浪迎面涌过来 · 一口气连过好几道",
            "几样掺着来", "身后也会追来晶浪", "看清就得动手", "没有歇的地方了"};
    private static final String[] MORE = {"", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};

    private Ordeal() {
    }

    static int tier(float lived) {
        int n = 0;
        while (n + 1 < AT.length && lived >= AT[n + 1]) n++;
        return n < AT.length - 1 ? n : n + (int) ((lived - AT[AT.length - 1]) / STEP);
    }

    /** 第几重从第几秒起（自检用） */
    static float since(int tier) {
        return tier < AT.length ? AT[tier] : AT[AT.length - 1] + STEP * (tier - AT.length + 1);
    }

    private static final String[] FULL = new String[NAME.length + MORE.length - 2];

    static {
        for (int i = 0, top = NAME.length - 1; i < FULL.length; i++) FULL[i] = i <= top ? NAME[i] : NAME[top] + " · " + MORE[i - top + 1];
    }

    static String name(int tier) {
        return FULL[Math.min(FULL.length - 1, tier)];
    }

    static String hint(int tier) {
        return tier < HINT.length ? HINT[tier] : "";
    }

    /** 0..1：从第 from 重起到第 to 重拉满 */
    static float over(int tier, int from, int to) {
        return M.clamp((tier - from) / (float) (to - from), 0, 1);
    }

    /** 惊晶、浮隙到跟前多少秒才露底：越往后越短，但总留着看清再划一下的工夫 */
    static float lead(int tier) {
        return M.lerp(1.02f, 0.62f, over(tier, 2, 9));
    }

    /** 连着的两样之间隔几秒 */
    static float beat(int tier) {
        return M.lerp(1.02f, 0.58f, over(tier, 1, 10));
    }
}
