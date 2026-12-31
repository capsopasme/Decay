package io.github.capsopasme.decay.game;

/** 十二颗弹珠：每颗里头是一处跑过的天地，次序和 {@link Biome} 对得上（见 {@link #OF}） */
final class Marbles {
    /** 贴图上第几格画的是哪处天地 */
    static final int[] OF = {Biome.MOOR, Biome.VILLAGE, Biome.DUNES, Biome.DOCK, Biome.MIRROR, Biome.CITY, Biome.LIBRARY, Biome.GLOW, Biome.FORGE, Biome.FROST, Biome.PALACE, Biome.TOMB};
    /** 每一颗透出来的光 */
    static final int[] LIGHT = {0xFF7EE0B4, 0xFFFFC27A, 0xFFFFA868, 0xFF8ACBFF, 0xFFB0A4FF, 0xFFFF9AD0, 0xFFA8F0A0, 0xFF74F0E0, 0xFFFF6A3A, 0xFFBCE4FF, 0xFFFF8E86, 0xFFFFB07A};
    final Tex tex;
    private final float[] xy = new float[8], uv = new float[8];
    private final int[] col = new int[4];
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    Marbles(Assets.Loader l) {
        tex = l.load("k_marbles");
    }

    static int cell(int biome) {
        for (int i = 0; i < OF.length; i++) if (OF[i] == biome) return i;
        return 0;
    }

    /** 只是那颗珠子；r 是画面上的半径 */
    void stamp(Gfx g, int i, float x, float y, float r, float rot, float a) {
        stamp(g, i, x, y, r, r, rot, a, 0);
    }

    void stamp(Gfx g, int i, float x, float y, float rx, float ry, float rot, float a, int lift) {
        if (a < 0.01f || rx < 0.4f) return;
        i = Math.floorMod(i, 12);
        float c = M.cos(rot), s = M.sin(rot), u = i % 4 * 256 + 4, v = i / 4 * 256 + 4;
        for (int k = 0; k < 4; k++) {
            float px = k % 2 == 0 ? -1 : 1, py = k < 2 ? -1 : 1;
            xy[k * 2] = x + (px * c - py * s) * rx;
            xy[k * 2 + 1] = y + (px * s + py * c) * ry;
            uv[k * 2] = u + (px + 1) * 124;
            uv[k * 2 + 1] = v + (py + 1) * 124;
            col[k] = M.alpha(-1, a);
        }
        g.tris(tex, xy, uv, col, 4, QUAD, 6, lift, false);
    }

    /** 亮着的一颗：外头一圈光，珠面上一道不跟着转的高光 */
    void lit(Gfx g, Mesh m, int i, float x, float y, float r, float rot, float a, float glow) {
        i = Math.floorMod(i, 12);
        int c = LIGHT[i];
        if (glow > 0.01f) {
            g.glow(x, y, r * 2.5f, M.alpha(c, 0.42f * glow * a), true);
            g.glow(x, y, r * 1.5f, M.alpha(c, 0.45f * glow * a), true);
        }
        stamp(g, i, x, y, r, rot, a);
        m.begin(g);
        m.arc(x, y, r * 0.97f, r * 0.09f, 0, M.TAU, false, M.alpha(M.mix(c, -1, 0.55f), 0.55f * a));
        m.arc(x, y, r * 0.76f, r * 0.15f, 3.5f, 4.7f, true, M.alpha(-1, 0.85f * a));
        m.disc(x - r * 0.30f, y - r * 0.62f, r * 0.07f, M.alpha(-1, 0.9f * a));
        m.arc(x, y, r * 0.80f, r * 0.08f, 0.5f, 1.3f, true, M.alpha(c, 0.8f * a));
        m.end();
    }
}
