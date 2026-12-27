package io.github.capsopasme.decay.game;

/** 怪物的零件在图集里的位置，由 tools/sculpt/mpack.py 写出来，别手改。{@link #AT} 每行：图集、x、y、宽、高、转轴 x、y、每个单位几个图素 */
final class Limb {
    static final int RAG = 0;
    static final int W_HELM = 1;
    static final int W_CHEST = 2;
    static final int W_PAUL = 3;
    static final int W_ARM = 4;
    static final int W_FORE = 5;
    static final int W_GLAIVE = 6;
    static final int R_HOOD = 7;
    static final int R_RIBS = 8;
    static final int R_CLAW = 9;
    static final int R_SCYTHE = 10;
    static final int L_LAMP = 11;
    static final int B_PLATE = 12;
    static final int B_HEAD = 13;
    static final int K_BODY = 14;
    static final int K_WING = 15;
    static final int K_TAIL = 16;
    static final int M_BODY = 17;
    static final int M_ABDO = 18;
    static final int M_ANT = 19;
    static final int M_ARM = 20;
    static final int M_CLAW = 21;
    static final int M_FORE = 22;
    static final int M_HIND = 23;
    static final int S_SKULL = 24;
    static final int S_JAW = 25;
    static final int S_VERT = 26;
    static final int S_TAIL = 27;
    static final int C_MASK = 28;
    static final int C_PALM = 29;
    static final int C_FIST = 30;
    static final int C_FLICK = 31;
    static final int C_GRASP = 32;
    static final int C_BLADE = 33;
    static final int C_SEG = 34;
    static final String[] SHEETS = {"m_foe", "m_moth", "m_wyrm", "m_ring"};
    static final float[][] AT = {
            {0, 276, 4, 139, 328, 69.7f, 7.4f, 70.20f},
            {0, 737, 4, 115, 210, 44.8f, 173.0f, 70.20f},
            {0, 423, 4, 115, 236, 59.8f, 173.0f, 70.20f},
            {0, 751, 441, 115, 166, 52.2f, 99.8f, 70.20f},
            {0, 1027, 441, 49, 127, 24.6f, 17.6f, 70.20f},
            {0, 930, 441, 89, 137, 27.6f, 37.5f, 70.20f},
            {0, 145, 441, 598, 172, 231.7f, 70.7f, 70.20f},
            {0, 1346, 4, 154, 194, 64.8f, 137.4f, 70.20f},
            {0, 4, 441, 133, 192, 60.8f, 164.0f, 70.20f},
            {0, 874, 441, 48, 151, 19.6f, 44.5f, 70.20f},
            {0, 860, 4, 478, 199, 210.1f, 94.8f, 70.20f},
            {0, 546, 4, 183, 233, 91.8f, 131.9f, 70.20f},
            {0, 276, 340, 74, 92, 37.1f, 61.2f, 70.20f},
            {0, 4, 641, 107, 101, 71.8f, 72.7f, 70.20f},
            {0, 1278, 441, 241, 121, 109.9f, 51.7f, 70.20f},
            {0, 4, 4, 264, 429, 12.6f, 351.1f, 70.20f},
            {0, 1084, 441, 186, 126, 3.0f, 55.8f, 70.20f},
            {1, 4, 670, 155, 261, 66.8f, 179.0f, 70.20f},
            {1, 763, 4, 101, 325, 50.7f, 0.5f, 70.20f},
            {1, 348, 546, 240, 94, 0.5f, 82.2f, 70.20f},
            {1, 763, 337, 47, 152, 17.1f, 30.6f, 70.20f},
            {1, 818, 337, 48, 151, 19.6f, 44.5f, 70.20f},
            {1, 348, 4, 407, 534, -0.3f, 397.8f, 64.58f},
            {1, 4, 4, 336, 658, 21.4f, 47.8f, 64.58f},
            {2, 499, 4, 435, 162, 242.3f, 112.4f, 70.20f},
            {2, 107, 191, 220, 95, 188.1f, 35.7f, 70.20f},
            {2, 4, 4, 95, 284, 37.7f, 115.8f, 70.20f},
            {2, 107, 4, 384, 179, 15.6f, 56.7f, 70.20f},
            {3, 375, 4, 226, 428, 135.0f, 236.2f, 70.20f},
            {3, 4, 4, 193, 453, 68.9f, 284.4f, 70.20f},
            {3, 803, 4, 169, 312, 52.8f, 143.6f, 70.20f},
            {3, 205, 4, 162, 434, 53.4f, 264.8f, 70.20f},
            {3, 609, 4, 186, 408, 126.5f, 238.8f, 70.20f},
            {3, 980, 4, 66, 240, 33.1f, 218.1f, 70.20f},
            {3, 980, 252, 249, 59, 134.9f, 18.6f, 70.20f}};

    private Limb() {
    }
}
