package io.github.capsopasme.decay.game;

/** 路上能捡的 */
final class Loot {
    /** 光屑；六样坐骑：化鸦、踏光、夜鳐、影巨人、镜天、流星；腾空羽、护身茧、心、流萤；七样技能：刃扇、凝时、影分身、裂地、归墟、落月弓、繁花；大招（蚀日的势） */
    static final int GLINT = 0, FLOCK = 1, RIBBON = 2, MANTA = 3, GIANT = 4, GLASS = 5, COMET = 6, FEATHER = 7, SHELL = 8, HEART = 9, FIREFLY = 10,
            FAN = 11, STILL = 12, TWIN = 13, RIFT = 14, VOID = 15, BOW = 16, BLOOM = 17, NIGHT = 18, COUNT = 19;
    static final String[] NAME = {"", "化鸦", "踏光", "夜鳐", "影巨人", "镜天", "流星", "腾空羽", "护身茧", "心", "流萤", "刃扇", "凝时", "影分身", "裂地", "归墟", "落月弓", "繁花", "蚀日"};
    /** 坐骑、技能各有几样 */
    static final int RIDES = COMET - FLOCK + 1, SKILLS = BLOOM - FAN + 1;

    int kind;
    float x, y, age, seed;
    boolean live, pulled;

    static boolean skill(int k) {
        return k >= FAN && k <= BLOOM;
    }

    static boolean ride(int k) {
        return k >= FLOCK && k <= COMET;
    }
}
