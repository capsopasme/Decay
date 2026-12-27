package io.github.capsopasme.decay.game;

/** 路上能捡的 */
final class Loot {
    /** 光屑；四样坐骑：化鸦、踏光、夜鳐、影巨人；腾空羽、护身茧、心；四样技能：刃扇、凝时、影分身、裂地；大招（蚀日的势） */
    static final int GLINT = 0, FLOCK = 1, RIBBON = 2, MANTA = 3, GIANT = 4, FEATHER = 5, SHELL = 6, HEART = 7, FAN = 8, STILL = 9, TWIN = 10, RIFT = 11, NIGHT = 12, COUNT = 13;
    static final String[] NAME = {"", "化鸦", "踏光", "夜鳐", "影巨人", "腾空羽", "护身茧", "心", "刃扇", "凝时", "影分身", "裂地", "蚀日"};

    int kind;
    float x, y, age, seed;
    boolean live, pulled;

    static boolean skill(int k) {
        return k >= FAN && k <= RIFT;
    }

    static boolean ride(int k) {
        return k >= FLOCK && k <= GIANT;
    }
}
