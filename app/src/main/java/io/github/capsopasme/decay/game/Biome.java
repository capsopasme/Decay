package io.github.capsopasme.decay.game;

/**
 * 一天里的五处地方：白天的风原、黄昏的镜海、掌灯时分的灯城、深夜的荧林、拂晓的霜境。
 * 每处只用一组颜色：石头和草木各有背光、受光两色，剩下的都是天光和雾。远处的东西不另调色，只是隔着更多的雾。
 */
final class Biome {
    static final int MOOR = 0, MIRROR = 1, GLOW = 2, FROST = 3, CITY = 4, COUNT = 5;
    static final String[] NAMES = {"风原", "镜海", "荧林", "霜境", "灯城"};
    /** 一路上换景的次序：照着时辰走 */
    private static final int[] ROUTE = {MOOR, MIRROR, CITY, GLOW, FROST};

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
            {0x0C1033, 0x262A62, 0x94527A, 0xFFEFCB, 0x171B40, 0x7478B8, 0x961C18, 0xFF9040, 0x433868, 0x0B0C20, 0x241F4A, 0x8A6490, 0x6C4670, 0x0A0A1C, 0xFFF0DC, 0xFFC068}};
    /** 星、极光、月 */
    private static final float[][] MOOD = {{0, 0, 0}, {0.10f, 0, 0}, {1, 0.10f, 1}, {0.16f, 0.75f, 0}, {0.55f, 0, 1}};
    /** 日头在画面上的位置（宽的几成、多高）和大小 */
    private static final float[][] ORB = {{0.74f, 150, 34}, {0.66f, 452, 62}, {0.70f, 168, 46}, {0.80f, 430, 40}, {0.76f, 196, 74}};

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

    int rgb(int i) {
        float[] v = c[i];
        return 0xFF000000 | (int) (v[0] * 255) << 16 | (int) (v[1] * 255) << 8 | (int) (v[2] * 255);
    }

    int rgb(int i, float alpha) {
        return M.alpha(rgb(i), alpha);
    }
}
