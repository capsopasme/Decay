package io.github.capsopasme.decay.game;

/**
 * 一路上的十三处地方：白天的风原、正午的水车镇、落日里的赤砂遗都、风暴里的坠云港、黄昏的镜海、掌灯时分的灯城、月下的禁页书库、深夜的荧林、地底的熔炉深渊、拂晓的霜境、雪后初晴的霁雪朱阙、残阳里的残阳剑冢、没有时辰的鬼域（{@link Nether}）。
 * 赤砂往后的几处是整张画好的（见 {@link Land}），其余是雕出来的浮雕；每处只用一组颜色：石头和草木各有背光、受光两色，剩下的都是天光和雾。远处的东西不另调色，只是隔着更多的雾。
 */
final class Biome {
    static final int MOOR = 0, MIRROR = 1, GLOW = 2, FROST = 3, CITY = 4, DUNES = 5, FORGE = 6, DOCK = 7, LIBRARY = 8, VILLAGE = 9, PALACE = 10, TOMB = 11, GHOST = 12, COUNT = 13;
    /** 水车镇入了黄昏的样子：不是单独的一处天地，只是偶师在场时往这组颜色上靠 */
    static final int EVENING = COUNT;
    /** 前面这几处是雕出来的，往后的是画好的 */
    static final int RELIEF = 5;
    static final String[] NAMES = {"风原", "镜海", "荧林", "霜境", "灯城", "赤砂遗都", "熔炉深渊", "坠云港", "禁页书库", "水车镇", "霁雪朱阙", "残阳剑冢", "鬼域"};
    /** 一路上换景的次序：照着时辰走 */
    private static final int[] ROUTE = {MOOR, VILLAGE, DUNES, DOCK, TOMB, MIRROR, CITY, LIBRARY, GHOST, GLOW, FORGE, FROST, PALACE};

    static boolean painted(int where) {
        return where >= RELIEF;
    }

    static int after(int where) {
        for (int i = 0; i < ROUTE.length; i++) if (ROUTE[i] == where) return ROUTE[(i + 1) % ROUTE.length];
        return MOOR;
    }

    static final int TOP = 0, MID = 1, LOW = 2, SUN = 3, ROCK_S = 4, ROCK_L = 5, LEAF_S = 6, LEAF_L = 7, FOG = 8, DEEP = 9, CLOUD_S = 10, CLOUD_L = 11, MIST = 12, NEAR = 13, INK = 14, SPARK = 15, COLORS = 16;
    private static final int[][] PAL = {
            // 天顶    天中      天边      日头      石暗      石亮      草暗      草亮      雾        地底      云暗      云亮      近雾      前景      字        飞絮
            {0x4E8CC4, 0x9CC8DE, 0xF4E2C0, 0xFFEBC0, 0x46506E, 0xDDB78E, 0x2A565C, 0xBCCB72, 0xAECFDE, 0x2A3A56, 0x93AACA, 0xE6DED8, 0xE4E4D8, 0x1E3444, 0x1C2A44, 0xFFF6DC},
            {0x5A5C9E, 0xC78CB4, 0xFFC9A4, 0xFFE0B8, 0x574A7E, 0xF6B49C, 0x6A5C96, 0xFFD6C0, 0xE6AEBC, 0x3A3468, 0x947EB4, 0xEEBEA8, 0xF2BCB6, 0x3A2A58, 0x2A1C44, 0xFFE8D8},
            {0x0A1630, 0x123A52, 0x2A7A7C, 0xD6F4EC, 0x142A44, 0x5E9AA8, 0x0E3C46, 0x5EE0B4, 0x1C5260, 0x081626, 0x1A3A54, 0x6AAAB6, 0x2A7078, 0x04101C, 0xE6FFF6, 0x9CFFD8},
            {0x34508E, 0x86A2D4, 0xF8CFC4, 0xFFE6D2, 0x42598A, 0xB9C6E0, 0x5E7CB4, 0xD9CFD2, 0xAEC2E4, 0x223C6A, 0x7E98C8, 0xE4CDCB, 0xCBD4EC, 0x24365E, 0x1C2A50, 0xFFFFFF},
            {0x0C1033, 0x262A62, 0x94527A, 0xFFEFCB, 0x171B40, 0x7478B8, 0x961C18, 0xFF9040, 0x433868, 0x0B0C20, 0x241F4A, 0x8A6490, 0x6C4670, 0x0A0A1C, 0xFFF0DC, 0xFFC068},
            {0x5A5A8E, 0xD08A78, 0xFFC98C, 0xFFE2A8, 0x4A3448, 0xE0A070, 0x5A4030, 0xE8B868, 0xC89078, 0x241420, 0x9A6A80, 0xFFC8A0, 0xC89478, 0x3A2030, 0x2C1A28, 0xFFE0B0},
            {0x0E1016, 0x241C22, 0x5A2A1C, 0xFF9A48, 0x1C1A22, 0x9A7060, 0x3A1810, 0xFF7A30, 0x2A2228, 0x0C0A0E, 0x1A1418, 0x5A3428, 0x3A221E, 0x0A0808, 0xFFF0DC, 0xFFB060},
            {0x141A30, 0x2C3A5E, 0x5A6C98, 0xC8DCFF, 0x1C2236, 0x7886AA, 0x1A3040, 0x6AA0C8, 0x3E4A6A, 0x0A0E1C, 0x202A46, 0x7A8AB8, 0x46567C, 0x0C101E, 0xE8F0FF, 0xA8D0FF},
            {0x0E1030, 0x26285C, 0x545A9C, 0xE8ECFF, 0x1E1A30, 0x8A7AA8, 0x2A1C30, 0xC89060, 0x36386C, 0x0C0A18, 0x1E2048, 0x7078B8, 0x3C3E78, 0x100C1C, 0xF0EAFF, 0xFFE2A8},
            {0x3F86D0, 0x8CC4EA, 0xEAF2EC, 0xFFF0C8, 0x4A5460, 0xD8D0B8, 0x34603A, 0xB8D060, 0xB4D0DC, 0x1C3040, 0x9CB4D0, 0xF4F4F0, 0xDCE6DC, 0x1E3438, 0x182A40, 0xFFF8E4},
            {0x3E86D0, 0x8CBCE4, 0xF4EAD6, 0xFFF4D8, 0x4A5874, 0xD4D2CC, 0x2E5A50, 0xE8F0F8, 0xC4D4E8, 0x1E2C44, 0xA8BCD8, 0xFFFFFF, 0xDCE6F2, 0x24344C, 0x182A48, 0xFFFFFF},
            {0x4A4A70, 0xB07A70, 0xFFC070, 0xFFE0A0, 0x3A2C38, 0xC49468, 0x5A4428, 0xE0A850, 0xB08878, 0x1C1218, 0x8A6878, 0xFFC890, 0xC49A88, 0x2A1A20, 0x2A1620, 0xFFC078},
            {0x161A30, 0x343A5C, 0x6C6A90, 0xD8DCF4, 0x171824, 0x9A9CB4, 0x1C2036, 0xC8C4D0, 0x585A80, 0x0A0C18, 0x20243E, 0x6E7098, 0x7A7AA0, 0x06070E, 0xF0ECF6, 0xE8E0F0},
            {0x2A2458, 0x7A4A80, 0xF09070, 0xFFC890, 0x3A2C4C, 0xB07878, 0x2A2C40, 0xC08058, 0x6A4A74, 0x140C20, 0x5A4070, 0xE8A090, 0x8A5C80, 0x140E24, 0xFFF0E4, 0xFFD890}};
    /** 星、极光、月 */
    private static final float[][] MOOD = {{0, 0, 0}, {0.10f, 0, 0}, {1, 0.10f, 1}, {0.16f, 0.75f, 0}, {0.55f, 0, 1}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0.6f, 0, 0}};
    /** 日头在画面上的位置（宽的几成、多高）和大小 */
    private static final float[][] ORB = {{0.74f, 150, 34}, {0.66f, 452, 62}, {0.70f, 168, 46}, {0.80f, 430, 40}, {0.76f, 196, 74}, {0.70f, 340, 44}, {0.50f, 560, 60}, {0.60f, 300, 40}, {0.66f, 236, 70}, {0.74f, 150, 34}, {0.86f, 140, 34}, {0.73f, 372, 60}, {0.60f, 190, 84}, {0.30f, 430, 56}};

    final float[][] c = new float[COLORS][3];
    float star, aurora, moon, sunX, sunY, sunR;

    /** 从 a 到 b 走了 t */
    void mix(int a, int b, float t) {
        for (int i = 0; i < COLORS; i++) for (int k = 0; k < 3; k++) {
            int s = 16 - k * 8;
            c[i][k] = M.lerp(PAL[a][i] >> s & 255, PAL[b][i] >> s & 255, t) / 255f;
        }
        star = M.lerp(MOOD[a][0], MOOD[b][0], t);
        aurora = M.lerp(MOOD[a][1], MOOD[b][1], t);
        moon = M.lerp(MOOD[a][2], MOOD[b][2], t);
        sunX = M.lerp(ORB[a][0], ORB[b][0], t);
        sunY = M.lerp(ORB[a][1], ORB[b][1], t);
        sunR = M.lerp(ORB[a][2], ORB[b][2], t);
    }

    /** 当前这组颜色再往 row 那一组靠 t */
    void tint(int row, float t) {
        for (int i = 0; i < COLORS; i++) for (int k = 0; k < 3; k++) c[i][k] = M.lerp(c[i][k], (PAL[row][i] >> 16 - k * 8 & 255) / 255f, t);
        star = M.lerp(star, MOOD[row][0], t);
        sunX = M.lerp(sunX, ORB[row][0], t);
        sunY = M.lerp(sunY, ORB[row][1], t);
        sunR = M.lerp(sunR, ORB[row][2], t);
    }

    int rgb(int i) {
        float[] v = c[i];
        return 0xFF000000 | (int) (v[0] * 255) << 16 | (int) (v[1] * 255) << 8 | (int) (v[2] * 255);
    }

    int rgb(int i, float alpha) {
        return M.alpha(rgb(i), alpha);
    }
}
