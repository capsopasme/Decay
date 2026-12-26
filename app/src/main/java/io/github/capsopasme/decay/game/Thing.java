package io.github.capsopasme.decay.game;

/** 路上的一样东西。人间拿来辟邪的，在他看来不是路障就是靶子 */
final class Thing {
    /** 靶子：碰着没事，斩了弹起来。孔明灯、沙燕风筝、檐下红灯笼、编钟 */
    static final int LANTERN = 0, KITE = 1, BULB = 2, BELL = 3;
    /** 会伤人、也斩得掉的：黄符、公鸡、布老虎、绣球、鞭炮、贴着门神的门 */
    static final int TALISMAN = 4, ROOSTER = 5, TIGER = 6, BALL = 7, CRACKER = 8, DOOR = 9;
    /** 有好处的：窜天猴（骑上去）、寿桃、寿礼、自己前世的坟 */
    static final int ROCKET = 10, PEACH = 11, GIFT = 12, TOMB = 13;
    /** 斩不动、只能躲的：桃木桩、牌坊的横梁、鸡鸣、喷花 */
    static final int STAKES = 14, BEAM = 15, CROW = 16, SPOUT = 17;
    /** 舞龙身上的绣球、龙头 */
    static final int PEARL = 18, HEAD = 19;
    /** 戏班子：一个角儿身上的靶子、登场的记号（看不见）、射过来的箭 */
    static final int FOE = 20, CUE = 21, ARROW = 22, KINDS = 23;

    /** 碰着会疼 */
    static final boolean[] HURTS = {false, false, false, false, true, true, true, true, true, true, false, false, false, false, true, true, true, true, false, false, false, false, true};
    /** 斩得着 */
    static final boolean[] AIMED = {true, true, true, true, true, true, true, true, true, true, true, true, true, true, false, false, false, false, true, true, true, false, true};
    /** 斩一下夺几个月阳寿 */
    static final int[] MONTHS = {1, 1, 1, 1, 2, 2, 3, 1, 3, 2, 3, 12, 0, 0, 1, 1, 0, 1, 4, 12, 0, 0, 2};
    /** 死因 */
    static final String[] CAUSE = {"", "", "", "", "一张黄符", "公鸡打鸣", "一只布老虎", "接了绣球", "一挂鞭炮", "撞了门神", "", "", "", "", "桃木桩", "没低头", "公鸡打鸣", "一筒喷花", "", "舞龙", "", "", "一支冷箭"};

    int kind, step, note;
    float x, y, vx, vy;
    /** 半宽、半高 */
    float w, h;
    float age, clock, seed;
    /** 挂着它的绳子上端、它脚下的地面 */
    float root;
    /** 荡起来的角度 */
    float sway, swayV;
    boolean live;
    /** 已经斩过了（编钟、鞭炮还留在原地） */
    boolean done;
    /** 已经从身边过去了 */
    boolean passed;

    boolean aimed() {
        return live && !done && AIMED[kind] && !(kind == ARROW && step != 0);
    }

    /** 斩不动、只能躲 */
    boolean stern() {
        return kind == STAKES || kind == BEAM || kind == CROW || kind == SPOUT;
    }

    /** 拿了有好处 */
    boolean boon() {
        return kind == PEACH || kind == GIFT || kind == ROCKET || kind == TOMB;
    }

    boolean hurts() {
        return live && !done && HURTS[kind] && !(kind == BALL && vx > 0) && !(kind == SPOUT && age < 0.12f) && !(kind == ARROW && step != 0);
    }
}
