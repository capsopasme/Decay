package io.github.capsopasme.decay.game;

/**
 * 敌人打过来的一记：挡它要花多少体力、挨上了人会怎样、架不架得住。
 *
 * 每个敌人把自己的招写成一张表（静态常量），判定时只管“碰没碰到”，碰到之后的一切——
 * 无敌帧、虚蹈、格挡、借势、硬直、击飞——都由 {@link Game#wounded} 按这张表统一结算。
 * 加新的 BOSS 时只要写表，不必再碰主角的代码。
 */
final class Strike {
    /** 挨上之后：身子一晃；被震退；整个掀飞，摔在地上 */
    static final int FLINCH = 0, KNOCK = 1, LAUNCH = 2;
    /** 对应的硬直（掀飞的从落地起算）、挨过之后的无敌 */
    static final float[] STUN = {0.20f, 0.36f, 0.62f}, GRACE = {0.85f, 1.05f, 1.55f};
    /** 对应的后退初速 */
    private static final float[] PUSH = {190, 560, 620};

    final String name;
    /** 挡住它要花的体力 */
    final float cost;
    final int stun;
    final float push;
    /** 架得住；躲得过（瞬移的无敌帧对它有效） */
    final boolean block, dodge;

    private Strike(String name, float cost, int stun, boolean block, boolean dodge) {
        this.name = name;
        this.cost = cost;
        this.stun = stun;
        this.push = PUSH[stun];
        this.block = block;
        this.dodge = dodge;
    }

    /** 寻常的招：架得住，也躲得过 */
    static Strike of(String name, float cost, int stun) {
        return new Strike(name, cost, stun, true, true);
    }

    /** 架不住的：只能躲 */
    static Strike dread(String name, int stun) {
        return new Strike(name, 0, stun, false, true);
    }

    /** 躲不过也架不住的（弥漫在四周的）：只能离开 */
    static Strike blight(String name, int stun) {
        return new Strike(name, 0, stun, false, false);
    }

    /** 0..1，这一记有多沉：震动、火星都按它来 */
    float heft() {
        return M.clamp(cost / 36, block ? 0.3f : 0.8f, 1);
    }
}
