package io.github.capsopasme.decay.game;

/** 路上能捡的 */
final class Loot {
    /** 光屑；六样坐骑：化鸦、踏光、夜鳐、影巨人、镜天、流星；腾空羽、护身茧、心、流萤；十样技能：刃扇、凝时、影分身、裂地、归墟、落月弓、繁花、怒潮、镇岳印、悬镜；大招（蚀日的势）；四样飞行道具：跳星、焚符、裂棱、引雷；五样自己操控着飞的：鹤翼、御剑、墨龙、走笔、云鲲 */
    static final int GLINT = 0, FLOCK = 1, RIBBON = 2, MANTA = 3, GIANT = 4, GLASS = 5, COMET = 6, FEATHER = 7, SHELL = 8, HEART = 9, FIREFLY = 10,
            FAN = 11, STILL = 12, TWIN = 13, RIFT = 14, VOID = 15, BOW = 16, BLOOM = 17, TIDE = 18, SEAL = 19, DISC = 20, NIGHT = 21,
            STAR = 22, FUSE = 23, PRISM = 24, BOLT = 25, CRANE = 26, SWORD = 27, DRAGON = 28, BRUSH = 29, KUN = 30, COUNT = 31;
    static final String[] NAME = {"", "化鸦", "踏光", "夜鳐", "影巨人", "镜天", "流星", "腾空羽", "护身茧", "心", "流萤", "刃扇", "凝时", "影分身", "裂地", "归墟", "落月弓", "繁花", "怒潮", "镇岳印", "悬镜", "蚀日",
            "跳星", "焚符", "裂棱", "引雷", "鹤翼", "御剑", "墨龙", "走笔", "云鲲"};
    /** 坐骑、技能、飞行道具各有几样 */
    static final int RIDES = COMET - FLOCK + 1, SKILLS = DISC - FAN + 1, DARTS = BOLT - STAR + 1, FLIGHTS = KUN - CRANE + 1;

    int kind;
    float x, y, age, seed;
    boolean live, pulled;

    static boolean skill(int k) {
        return k >= FAN && k <= DISC;
    }

    static boolean ride(int k) {
        return k >= FLOCK && k <= COMET;
    }

    static boolean dart(int k) {
        return k >= STAR && k <= BOLT;
    }

    static boolean flight(int k) {
        return k >= CRANE && k <= KUN;
    }
}
