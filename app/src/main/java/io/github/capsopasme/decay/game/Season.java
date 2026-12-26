package io.github.capsopasme.decay.game;

/**
 * 四时的颜色。整幅画只分四档明暗，眯起眼也认得出谁是谁：
 * 天和远山是淡彩，亮而灰；脚下能踩的一律沉下去，只留一道亮边；近景的花木夹在中间，更灰；
 * 正红、明黄、孔雀蓝只给碰得着的东西用（见 {@link ThingPaint}）。最深的永远是他。
 */
final class Season {
    static final int SKY0 = 0, SKY1 = 1, SKY2 = 2, SUN = 3, HALO = 4, CLOUD0 = 5, CLOUD1 = 6, FAR0 = 7, FAR1 = 8,
            MID0 = 9, MID1 = 10, NEAR0 = 11, NEAR1 = 12, EDGE = 13, GRASS = 14, SOIL0 = 15, SOIL1 = 16, SOIL2 = 17,
            LEAF0 = 18, LEAF1 = 19, PINE = 20, TRUNK = 21, BLOOM = 22, WALL = 23, TILE = 24, STONE = 25,
            SEA0 = 26, SEA1 = 27, INK = 28, MOTE = 29, FORE = 30, COUNT = 31;

    static final String[] NAMES = {"春", "夏", "秋", "冬"};

    private static final int[][] YEAR = {
            // 天三色       日        晕        云                  远山                中山                近丘
            {0xB9D5E2, 0xDAE8E6, 0xF7F1E3, 0xFFFBEC, 0xFBEFC8, 0xFCFDFC, 0xDDE9EC, 0xC0D3DB, 0xDCE7E5, 0xA6C0C8, 0xCBDBD8, 0xAFC6B8, 0xD5E1CF,
                    // 亮边  草        土三层
                    0xF3F6DC, 0x8AA886, 0x64837E, 0x48676D, 0x314C58,
                    // 花木              松        干        花        墙        瓦        石
                    0xEAD3D4, 0xD2AEB4, 0x8DA79C, 0x8F8480, 0xF7ECEC, 0xDCDCD2, 0x5B7480, 0x8FA3A2, 0xF6FAFA, 0xD3E3E8, 0x2B2338, 0xE6C6CB, 0x2B404A},
            {0xA3CCE2, 0xD0E6EA, 0xF6F4E4, 0xFFFDEE, 0xFBF3CC, 0xFDFEFD, 0xD3E6EE, 0xB2CEDB, 0xD4E5E6, 0x94B8C4, 0xC0D8D6, 0x9DBFAE, 0xCBDFC9,
                    0xF0F6D2, 0x7BA27F, 0x54807A, 0x3B6268, 0x284653,
                    0xC5D7B2, 0x94B395, 0x7D9F92, 0x86796F, 0xF3E3E4, 0xDCDFD6, 0x4F7180, 0x86A09F, 0xF6FBFB, 0xC8E0E8, 0x26263C, 0xFFFFFF, 0x223C46},
            {0xC3D2D8, 0xE8E3D6, 0xF9EDD6, 0xFFF9E6, 0xFBE6B8, 0xFDFAF4, 0xE9E0D4, 0xCBC9C5, 0xE4DDD0, 0xC2AE9F, 0xE0D0BC, 0xCDB995, 0xE8DABB,
                    0xFBF1CE, 0xB99F70, 0x8A6E5A, 0x6B5150, 0x4B3A42,
                    0xE6C596, 0xC99B70, 0xA3A58A, 0x867068, 0xF7E9C8, 0xE2DACB, 0x6A6E78, 0xA99C8C, 0xFBF6EC, 0xE6DACA, 0x32222E, 0xD9A878, 0x3E3038},
            {0xC4D2E1, 0xE1E6EC, 0xF5F0EE, 0xFFFBF6, 0xF8E8DC, 0xFEFEFE, 0xE0E6EE, 0xCFD9E4, 0xE6EBF0, 0xB7C6D6, 0xDAE2EA, 0xD0DAE4, 0xEBEFF4,
                    0xFFFFFF, 0xDDE6EF, 0x8DA4BB, 0x67809B, 0x475F7C,
                    0xDDB0B2, 0xBB8287, 0x93A8B0, 0x80777C, 0xF6DDE0, 0xE6E6E8, 0x5E7086, 0xA2B0C0, 0xEAF0F6, 0xBDCEDF, 0x262A40, 0xFFFFFF, 0x3A4E68}};
    private static final int[] NIGHT = {0x1B1A3E, 0x37325F, 0x7F6A8E, 0xFBF3DF, 0xA898D8, 0x5C5486, 0x3A3560, 0x3F3B66, 0x5E5580, 0x312E58, 0x57507C, 0x292850, 0x4A4570,
            0xBFD2EE, 0x4E5C8A, 0x34355E, 0x272749, 0x1A1A36,
            0x8E82B8, 0x5E5588, 0x3E4872, 0x211D3C, 0xE6D8A8, 0x5A5480, 0x2C2A50, 0x565A84, 0x585284, 0x2E2B56, 0xFBF1E0, 0xFFE6A0, 0x12122A};

    /** 此刻的颜色 */
    final int[] c = new int[COUNT];

    /** at 是四时走到哪儿（0 春 1 夏 2 秋 3 冬，过 4 又是春），night 0..1 */
    void mix(float at, float night) {
        at -= 4 * (float) Math.floor(at / 4);
        int a = (int) at % 4, b = (a + 1) % 4;
        float t = M.smooth(0.86f, 1, at - (int) at); // 一季将尽才换颜色
        for (int i = 0; i < COUNT; i++) c[i] = M.mix(M.mix(0xFF000000 | YEAR[a][i], 0xFF000000 | YEAR[b][i], t), 0xFF000000 | NIGHT[i], night);
    }
}
