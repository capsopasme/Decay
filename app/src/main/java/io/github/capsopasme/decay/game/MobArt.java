package io.github.capsopasme.decay.game;

// 由 tools/art/make_mobs.py 生成，别手改

/** 三只小怪的部件表，格式同 {@link PuppetArt} */
final class MobArt {
    static final String[] SHEETS = {"p_wraith", "p_pig", "p_fish"};

    static final int W_FLOAT = 0, W_CAST = 1, W_ORB = 2, W_SPIKES = 3;

    static final float[][] WRAITH = {
            {3, 3, 102, 205, 49.9f, 101.2f, 49.9f, 102.2f, 172.00f},
            {268, 3, 418, 125, 363.1f, 66.6f, 363.1f, 67.6f, 172.00f},
            {422, 3, 596, 61, 445.2f, 37.5f, 445.2f, 38.5f, 172.00f},
            {106, 3, 264, 178, 185.9f, 167.7f, 185.9f, 168.7f, 172.00f},
    };

    static final int P_HEAD = 0, P_TORSO = 1, P_LEGS = 2, P_WING_L = 3, P_WING_R = 4, P_ARM = 5, P_ARM_FAR = 6, P_CAPE = 7;

    static final float[][] PIG = {
            {175, 150, 274, 231, 242.4f, 206.4f, 242.4f, 207.4f, 170.00f},
            {3, 3, 203, 146, 94.8f, 77.6f, 94.8f, 78.6f, 170.00f},
            {751, 3, 936, 121, 842.8f, 14.9f, 842.8f, 15.9f, 170.00f},
            {485, 3, 658, 124, 648.1f, 45.5f, 491.8f, 82.9f, 170.00f},
            {207, 3, 387, 143, 216.2f, 45.4f, 379.2f, 111.5f, 170.00f},
            {662, 3, 747, 123, 718.8f, 25.5f, 686.5f, 105.6f, 170.00f},
            {391, 3, 481, 132, 415.1f, 26.8f, 454.2f, 111.6f, 170.00f},
            {3, 150, 171, 250, 86.7f, 158.2f, 86.7f, 159.2f, 170.00f},
    };

    static final int F_SWIM = 0, F_CURL = 1, F_LUNGE = 2, F_SPLASH = 3;

    static final float[][] FISH = {
            {3, 3, 228, 196, 74.4f, 90.6f, 74.4f, 91.6f, 140.00f},
            {507, 3, 610, 114, 545.0f, 56.2f, 545.0f, 57.2f, 140.00f},
            {232, 3, 385, 117, 276.5f, 41.0f, 276.5f, 42.0f, 140.00f},
            {389, 3, 503, 117, 444.6f, 95.3f, 444.6f, 96.3f, 140.00f},
    };
}
