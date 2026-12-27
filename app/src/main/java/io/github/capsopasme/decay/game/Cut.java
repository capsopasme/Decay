package io.github.capsopasme.decay.game;

/** 图集里每个零件的位置，由 tools/sculpt/build.py 写出来，别手改。{@link #AT} 每行：图集、x、y、宽、高、落脚点 x、y */
final class Cut {
    static final int MOOR_RING = 0;
    static final int MOOR_MONO = 1;
    static final int MOOR_TREE = 2;
    static final int MOOR_ARCH = 3;
    static final int MOOR_ISLE2 = 4;
    static final int MOOR_ISLE1 = 5;
    static final int MOOR_ISLE0 = 6;
    static final int SEA_HAND = 7;
    static final int SEA_SPIRE = 8;
    static final int SEA_AQUA = 9;
    static final int SEA_ISLE2 = 10;
    static final int SEA_ISLE1 = 11;
    static final int SEA_ISLE0 = 12;
    static final int GLOW_SHROOM = 13;
    static final int GLOW_ISLE2 = 14;
    static final int GLOW_FERN = 15;
    static final int GLOW_ISLE1 = 16;
    static final int GLOW_ISLE0 = 17;
    static final int GLOW_TUFT = 18;
    static final int FROST_PINE = 19;
    static final int FROST_WAVE = 20;
    static final int FROST_CRYSTAL = 21;
    static final int FROST_ISLE2 = 22;
    static final int FROST_ISLE1 = 23;
    static final int FROST_ISLE0 = 24;
    static final int FROST_SHARD = 25;
    static final int CLOUD3 = 26;
    static final int CLOUD0 = 27;
    static final int CLOUD2 = 28;
    static final int CLOUD1 = 29;
    static final String[] SHEETS = {"s_moor", "s_sea", "s_glow", "s_frost", "s_cloud"};
    static final float[][] AT = {
            {0, 4.0f, 4.0f, 745.0f, 609.0f, 371.0f, 564.0f},
            {0, 757.0f, 4.0f, 155.0f, 461.0f, 76.0f, 418.7f},
            {0, 920.0f, 4.0f, 543.0f, 461.0f, 274.0f, 441.2f},
            {0, 4.0f, 621.0f, 959.0f, 395.0f, 499.0f, 320.0f},
            {0, 971.0f, 621.0f, 875.0f, 291.0f, 435.0f, 17.0f},
            {0, 4.0f, 1024.0f, 550.0f, 207.0f, 279.0f, 17.0f},
            {0, 562.0f, 1024.0f, 308.0f, 157.0f, 154.0f, 15.0f},
            {1, 4.0f, 4.0f, 362.0f, 711.0f, 199.0f, 621.0f},
            {1, 374.0f, 4.0f, 221.0f, 637.0f, 106.0f, 618.1f},
            {1, 603.0f, 4.0f, 985.0f, 448.0f, 462.5f, 410.0f},
            {1, 4.0f, 723.0f, 805.0f, 191.0f, 402.0f, 11.0f},
            {1, 817.0f, 723.0f, 492.0f, 180.0f, 246.0f, 11.0f},
            {1, 1317.0f, 723.0f, 257.0f, 160.0f, 129.0f, 10.0f},
            {2, 4.0f, 4.0f, 478.0f, 528.0f, 237.0f, 494.0f},
            {2, 490.0f, 4.0f, 832.0f, 203.0f, 420.0f, 15.0f},
            {2, 1330.0f, 4.0f, 286.0f, 186.0f, 143.0f, 178.8f},
            {2, 4.0f, 540.0f, 517.0f, 142.0f, 260.0f, 16.0f},
            {2, 529.0f, 540.0f, 283.0f, 135.0f, 140.0f, 13.0f},
            {2, 820.0f, 540.0f, 287.0f, 128.0f, 144.0f, 120.8f},
            {3, 4.0f, 4.0f, 339.0f, 553.0f, 170.0f, 537.0f},
            {3, 351.0f, 4.0f, 706.0f, 438.0f, 397.0f, 398.0f},
            {3, 1065.0f, 4.0f, 520.0f, 320.0f, 260.0f, 290.0f},
            {3, 4.0f, 565.0f, 829.0f, 284.0f, 415.0f, 18.0f},
            {3, 841.0f, 565.0f, 519.0f, 254.0f, 262.0f, 16.0f},
            {3, 1368.0f, 565.0f, 307.0f, 215.0f, 160.0f, 16.0f},
            {3, 1683.0f, 565.0f, 288.0f, 168.0f, 144.0f, 150.0f},
            {4, 4.0f, 4.0f, 555.0f, 275.0f, 273.0f, 264.0f},
            {4, 567.0f, 4.0f, 556.0f, 265.0f, 268.0f, 256.0f},
            {4, 1131.0f, 4.0f, 573.0f, 251.0f, 279.0f, 241.0f},
            {4, 4.0f, 287.0f, 532.0f, 235.0f, 265.0f, 225.0f}};
}
