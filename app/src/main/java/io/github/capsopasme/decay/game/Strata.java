package io.github.capsopasme.decay.game;

/**
 * 地貌：每隔几秒，脚下换一种模样、路边换一种景物——石砌遗迹、木栈道、盘根古藤、晶矿、花甸、飞檐瓦顶，还有钻进去的幽洞。
 * 模样都是烘好的（见 {@link Decor}），这里只管摆：远一层隔着雾，近一层立在路边，脚下铺一条跟着坡走的面子。
 * 霁雪朱阙和残阳剑冢自己有整套景，换地貌由 {@link Land} 排，这里只管它们的幽洞。只管画，不碰脚下的判定。
 */
final class Strata {
    static final int PLAIN = 0, RUINS = 1, PLANKS = 2, ROOTS = 3, CRYSTAL = 4, MEADOW = 5, TILES = 6, CAVE = 7, STYLES = 8;

    private final Skim game;
    private final Decor d;
    private float time;
    private View v;
    private float left, right;

    Strata(Skim game, Decor decor) {
        this.game = game;
        d = decor;
    }

    private static float h(Road.Patch p, int n) {
        return M.hash(n * 31 + (int) (p.seed * 9973));
    }

    /** 路边那些件依次轮着来：件、隔多远、放大几倍、往后退几像素 */
    private static final int[][] CAST = {null,
            {DecorCut.RUIN_COL0, DecorCut.RUIN_ARCH, DecorCut.RUIN_PILE, DecorCut.RUIN_COL1, DecorCut.RUIN_PILE},
            {DecorCut.DOCK_LAMP, DecorCut.DOCK_RAIL, DecorCut.DOCK_RAIL},
            {DecorCut.ROOT_ARCH, DecorCut.ROOT_LOG, DecorCut.ROOT_TWIST, DecorCut.ROOT_LOG},
            {DecorCut.CRY_0, DecorCut.CRY_2, DecorCut.CRY_1, DecorCut.CRY_2},
            {DecorCut.FLO_0, DecorCut.FLO_2, DecorCut.FLO_1, DecorCut.FLO_2},
            {DecorCut.PAV_0, DecorCut.PAV_1}, null};
    private static final float[] GAP = {0, 520, 236, 560, 330, 210, 640, 0};
    /** 再往后一层，隔着雾、走得慢一点：遗迹的拱、林子里的老根、远处的楼 */
    private static final int[][] DISTANT = {null, {DecorCut.RUIN_COL1, DecorCut.RUIN_COL0, DecorCut.RUIN_ARCH}, null, {DecorCut.ROOT_TWIST, DecorCut.ROOT_ARCH}, {DecorCut.CRY_0, DecorCut.CRY_1}, null, {DecorCut.PAV_1, DecorCut.PAV_0}, null};

    private static boolean sways(int cut) {
        return cut == DecorCut.FLO_0 || cut == DecorCut.FLO_1 || cut == DecorCut.FLO_2;
    }

    /** 自己带着整套景的那两处 */
    private boolean homely() {
        int b = game.scape.next != game.scape.here && game.scape.turn > 0.48f ? game.scape.next : game.scape.here;
        return b == Biome.PALACE || b == Biome.TOMB || b == Biome.GHOST;
    }

    /** 垫在路后头的 */
    void back(Gfx g, View view, float l, float r) {
        v = view;
        left = l;
        right = r;
        time = v.time;
        d.light();
        boolean own = homely();
        for (Road.Patch p : game.road.patches) {
            if (!p.live || p.style == PLAIN) continue;
            float a = v.sx(p.x0, 0), b = v.sx(p.x1, 0);
            if (b < left - 500 || a > right + 500) continue;
            if (p.style == CAVE) cavern(g, p);
            else if (!own) roadside(g, p);
        }
    }

    /** 站得下吗：两只脚都得踩在路上 */
    private float foot(float wx, float half) {
        float a = game.road.hill(wx - half), b = game.road.hill(wx + half), c = game.road.hill(wx);
        if (a <= Road.NONE || b <= Road.NONE || c <= Road.NONE) return Road.NONE;
        return Math.min(c, Math.min(a, b));
    }

    private void roadside(Gfx g, Road.Patch p) {
        int[] far = DISTANT[p.style], set = CAST[p.style];
        if (far != null) {
            d.begin(g, M.mix(0xFF000000, game.scape.look.rgb(Biome.FOG), 0.40f * (1 - 0.8f * game.scape.gloom)) & 0xFFFFFF, false);
            float gap = 470;
            for (int i = -1; i * gap < p.x1 - p.x0 + gap; i++) {
                float wx = p.x0 + i * gap + 200 * h(p, i + 300), x = v.sx(wx, 0) - (wx - v.camX - 800) * 0.24f;
                int cut = far[Math.floorMod(i, far.length)];
                float seen = M.smooth(0, 260, wx - p.x0) * M.smooth(0, 260, p.x1 - wx), k = 0.62f + 0.16f * h(p, i + 310);
                if (seen <= 0.02f || h(p, i + 320) < 0.2f || x < left - 400 || x > right + 400) continue;
                d.stand(cut, x, v.sy(game.sole, 0) - 4, k, h(p, i + 330) < 0.5f, 0, d.tone(0.56f, seen), d.tone(0.40f, seen));
            }
            d.end();
        }
        float gap = GAP[p.style];
        d.begin(g, d.fog, false);
        for (int i = 0; i * gap < p.x1 - p.x0 - 60; i++) {
            int cut = set[Math.floorMod(i + (int) (p.seed * 7), set.length)];
            float jitter = p.style == PLANKS ? 0 : 0.34f * gap * h(p, i), wx = p.x0 + 90 + i * gap + jitter, half = Decor.wide(cut) / 2, x = v.sx(wx, 0);
            if (x < left - half - 60 || x > right + half + 60 || wx + half * 0.6f > p.x1 + 40) continue;
            float ground = foot(wx, half * 0.62f);
            if (ground <= Road.NONE) continue;
            boolean flip = p.style != PLANKS && h(p, i + 40) < 0.5f;
            float k = p.style == PLANKS ? 1 : 0.88f + 0.24f * h(p, i + 20), lean = sways(cut) ? 9 * M.sin(time * 1.7f + i * 1.3f) + 4 * M.sin(time * 4.1f + i * 2.2f) : 0;
            d.stand(cut, x, v.sy(ground, 0) + 15, k, flip, lean, d.tone(0.90f, 1), d.tone(0.74f, 1));
        }
        d.end();
        lights(g, p, set, gap);
    }

    /** 灯笼、窗子、晶簇自己亮着的那一点 */
    private void lights(Gfx g, Road.Patch p, int[] set, float gap) {
        if (p.style != PLANKS && p.style != CRYSTAL && p.style != TILES) return;
        float dim = 1 - 0.6f * game.scape.gloom, night = 0.45f + 0.55f * (game.scape.here == Biome.MOOR || game.scape.here == Biome.VILLAGE || game.scape.here == Biome.FROST ? 0 : 1);
        for (int i = 0; i * gap < p.x1 - p.x0 - 60; i++) {
            int cut = set[Math.floorMod(i + (int) (p.seed * 7), set.length)];
            float jitter = p.style == PLANKS ? 0 : 0.34f * gap * h(p, i), wx = p.x0 + 90 + i * gap + jitter, half = Decor.wide(cut) / 2, x = v.sx(wx, 0);
            if (x < left - half - 60 || x > right + half + 60 || wx + half * 0.6f > p.x1 + 40) continue;
            float ground = foot(wx, half * 0.62f);
            if (ground <= Road.NONE) continue;
            float base = v.sy(ground, 0) + 15, k = p.style == PLANKS ? 1 : 0.88f + 0.24f * h(p, i + 20), tall = Decor.tall(cut) * k, flick = (0.88f + 0.12f * M.sin(time * 7 + i * 2.3f)) * dim * night;
            float side = p.style != PLANKS && h(p, i + 40) < 0.5f ? -1 : 1;
            if (cut == DecorCut.DOCK_LAMP) {
                g.glow(x + half * 0.50f, base - tall * 0.69f, 118, M.alpha(0xFFFF9A40, 0.30f * flick), true);
                g.glow(x + half * 0.50f, base - tall * 0.69f, 30, M.alpha(0xFFFFE0A0, 0.50f * flick), true);
            } else if (p.style == TILES) {
                for (int s = -1; s <= 1; s += 2) g.glow(x + s * half * 0.82f, base - tall * (cut == DecorCut.PAV_0 ? 0.265f : 0.155f), 62, M.alpha(0xFFFF9A40, 0.34f * flick), true);
                g.glow(x, base - tall * (cut == DecorCut.PAV_0 ? 0.22f : 0.18f), half * 0.95f, M.alpha(0xFFFF9030, 0.17f * flick), true);
            } else if (p.style == CRYSTAL) {
                int c = cut == DecorCut.CRY_0 ? 0xFF9A6AFF : cut == DecorCut.CRY_1 ? 0xFF4AC0FF : 0xFFFF7AB8;
                g.glow(x, base - tall * 0.30f, half * 1.25f, M.alpha(c, (0.26f + 0.08f * M.sin(time * 1.6f + i)) * dim * (0.6f + 0.4f * night)), true);
                float u = (time * 0.35f + h(p, i + 60)) % 1; // 棱上偶尔走过一点光
                g.glow(x + side * half * (0.5f * h(p, i + 61) - 0.25f), base - tall * (0.25f + 0.6f * u), 15, M.alpha(0xFFFFFFFF, 0.75f * M.sin(M.PI * u) * dim), true);
            }
        }
    }

    private static final int[] FACE = {-1, DecorCut.S_RUINS, DecorCut.S_PLANKS, DecorCut.S_ROOTS, DecorCut.S_CRYSTAL, DecorCut.S_BLOOM, DecorCut.S_TILES, DecorCut.S_CRYSTAL};

    /** 盖在路面和崖壁上的 */
    void face(Gfx g, View view, float l, float r) {
        v = view;
        left = l;
        right = r;
        d.light();
        boolean own = homely();
        Road road = game.road;
        for (Road.Patch p : road.patches) {
            if (!p.live || p.style == PLAIN || own) continue;
            if (v.sx(p.x1, 0) < left - 60 || v.sx(p.x0, 0) > right + 60) continue;
            for (int i = 0; i < road.size; i++) {
                Road.Slab s = road.get(i);
                if (s.kind != Road.HILL || s.seed < 0) continue;
                float l0 = Math.max(s.x0 + (s.joined ? 0 : 4), p.x0), r0 = Math.min(s.x1 - (s.joins ? 0 : 4), p.x1);
                float a = Math.max(l0, v.camX + left - 160), b = Math.min(r0, v.camX + right + 160);
                if (b - a < 24) continue;
                boolean cutL = !s.joined && a <= s.x0 + 5, cutR = !s.joins && b >= s.x1 - 5;
                d.road(g, v, FACE[p.style], s, a, b, cutL ? p.x0 - 200 : p.x0, cutR ? p.x1 + 200 : p.x1, cutL, cutR, game.scape.origin, p.style == PLANKS ? 0.42f : p.style == TILES ? 0.40f : 0.26f);
            }
        }
    }

    /** 压在最前头的：幽洞的洞顶 */
    void front(Gfx g, View view, float l, float r) {
        v = view;
        left = l;
        right = r;
        for (Road.Patch p : game.road.patches) if (p.live && p.style == CAVE) ceiling(g, p);
    }

    // ---------------------------------------------------------------- 幽洞

    /** 洞口两头渐渐暗下去、亮起来 */
    private static float mouth(Road.Patch p, float x) {
        return M.smooth(0, 420, x - p.x0) * M.smooth(0, 420, p.x1 - x);
    }

    /** 洞里自己的光：不跟外头的天色走 */
    private int rock(float k, float a) {
        float q = 1 - 0.6f * game.scape.gloom;
        return (int) (M.clamp(a, 0, 1) * 255) << 24 | (int) (M.clamp(k * q, 0, 1) * 255) << 16 | (int) (M.clamp(k * q, 0, 1) * 255) << 8 | (int) (M.clamp(k * q * 1.05f, 0, 1) * 255);
    }

    /** 洞里：最里头是岩壁，中间一层石柱慢半拍地移，跟前是石笋和发光的蘑菇 */
    private void cavern(Gfx g, Road.Patch p) {
        float from = Math.max(p.x0, v.camX + left - 100), to = Math.min(p.x1, v.camX + right + 100);
        if (to <= from) return;
        float x0 = v.sx(from, 0), x1 = v.sx(to, 0), low = v.sy(game.sole, 0) + 80;
        final float camX = v.camX;
        // 后壁：走得比路慢一截，越往上越黑
        double slide = (game.scape.origin + v.camX + left) * 0.62 / 1.25 + (x0 - left) / 1.25;
        Decor.Hem wall = (x, o) -> {
            o[0] = low - 940;
            o[1] = low;
            o[2] = mouth(p, x + camX);
        };
        d.band(g, DecorCut.S_WALL, x0, x1, slide, 1.25f, 0, 1, wall, rock(0.30f, 1), rock(0.92f, 1), false);
        Mesh m = game.mesh.begin(g); // 深处透出来的冷光，好把前头的剪影衬出来
        for (int i = (int) Math.floor((from - p.x0) / 520); p.x0 + i * 520 < to; i++) {
            float wx = p.x0 + i * 520 + 260, a = mouth(p, wx);
            if (a < 0.05f) continue;
            m.haze(v.sx(wx, 0) - (wx - camX - 800) * 0.3f, low - 300 + 60 * h(p, i), 430, 280, M.alpha(0xFF3A9CC0, (0.24f + 0.04f * M.sin(time * 0.8f + i)) * a));
        }
        m.end();
        // 中层石柱
        d.begin(g, 0, false);
        float gap = 430;
        for (int i = (int) Math.floor((from - p.x0 - 700) / gap); p.x0 + i * gap < to + 700; i++) {
            float wx = p.x0 + i * gap + 190 * h(p, i + 60), a = M.smooth(0.5f, 0.95f, mouth(p, wx)), x = v.sx(wx, 0) - (wx - camX - 800) * 0.26f;
            if (a < 0.02f || x < left - 300 || x > right + 300) continue;
            d.stand(i % 2 == 0 ? DecorCut.CAVE_PIL0 : DecorCut.CAVE_PIL1, x, low - 40, 1.05f + 0.16f * h(p, i + 61), h(p, i + 62) < 0.5f, 0, rock(0.62f, a), rock(0.98f, a));
        }
        d.end();
        // 洞口：进出各立一根合抱的石柱
        d.begin(g, 0, false);
        for (int s = 0; s < 2; s++) {
            float x = v.sx(s == 0 ? p.x0 + 230 : p.x1 - 230, 0);
            if (x > left - 400 && x < right + 400) d.stand(DecorCut.CAVE_PIL0, x, low - 10, 1.42f, s == 0, 0, rock(0.55f, 1), rock(1, 1));
        }
        d.end();
        // 跟前的石笋、蘑菇
        gap = 300;
        d.begin(g, 0, false);
        for (int i = (int) Math.floor((from - p.x0) / gap); p.x0 + i * gap < to; i++) {
            float wx = p.x0 + i * gap + 150 * h(p, i + 4), a = M.smooth(0.2f, 0.7f, mouth(p, wx)), x = v.sx(wx, 0);
            float ground = foot(wx, 90);
            if (a < 0.02f || ground <= Road.NONE) continue;
            d.stand(h(p, i + 5) < 0.55f ? DecorCut.CAVE_MITE0 : DecorCut.CAVE_MITE1, x, v.sy(ground, 0) + 14, 0.8f + 0.4f * h(p, i + 6), h(p, i + 7) < 0.5f, 0, rock(1, a), rock(0.9f, a));
            if (h(p, i + 9) < 0.7f) d.stand(DecorCut.CAVE_SHROOM, x + 150, v.sy(ground, 0) + 14, 0.72f + 0.4f * h(p, i + 10), h(p, i + 11) < 0.5f, 0, rock(1, a), rock(1, a));
        }
        d.end();
        for (int i = (int) Math.floor((from - p.x0) / gap); p.x0 + i * gap < to; i++) {
            float wx = p.x0 + i * gap + 150 * h(p, i + 4), a = M.smooth(0.2f, 0.7f, mouth(p, wx)) * (1 - 0.6f * game.scape.gloom), x = v.sx(wx, 0), ground = foot(wx, 90);
            if (a < 0.02f || ground <= Road.NONE) continue;
            if (h(p, i + 9) < 0.7f) g.glow(x + 150, v.sy(ground, 0) - 46, 150, M.alpha(0xFF30D8E8, (0.34f + 0.08f * M.sin(time * 1.4f + i * 2)) * a), true);
            for (int k = 0; k < 2; k++) { // 飘着的孢子
                float u = (time * (0.10f + 0.05f * h(p, i * 3 + k)) + h(p, i * 5 + k)) % 1;
                g.glow(x + 150 + 60 * M.sin(u * 7 + k * 3 + i), v.sy(ground, 0) - 30 - 330 * u, 5, M.alpha(0xFF9CFFF4, 0.9f * M.sin(M.PI * u) * a), true);
            }
        }
        float ha = mouth(p, game.hero.x); // 主角身上笼着一点光，别淹在黑里
        if (ha > 0.05f) g.glow(v.sx(game.hero.x, 0), v.sy(game.hero.y + 60, 0), 250, M.alpha(0xFFA898FF, 0.26f * ha), true);
    }

    /** 洞顶：前后两层倒挂的钟乳，后一层慢、暗，偶尔滴一滴水 */
    private void ceiling(Gfx g, Road.Patch p) {
        float from = Math.max(p.x0 + 60, v.camX + left - 120), to = Math.min(p.x1 - 60, v.camX + right + 120);
        if (to <= from) return;
        float x0 = v.sx(from, 0), x1 = v.sx(to, 0), base = v.sy(game.sole, 0);
        final float camX = v.camX;
        int[] q = DecorCut.STRIP[DecorCut.S_CEIL];
        for (int layer = 0; layer < 2; layer++) {
            final float k = layer == 0 ? 1.0f : 1.35f, tall = (q[1] - q[0]) * k, hang = base - (layer == 0 ? 330 : 415), par = layer == 0 ? 0.80f : 1.0f;
            Decor.Hem hem = (x, o) -> {
                float wx = x + camX, in = M.smooth(0, 420, wx - p.x0 - 60) * M.smooth(0, 420, p.x1 - 60 - wx), y = hang - 620 * (1 - in);
                o[0] = y - tall;
                o[1] = y;
                o[2] = 1;
            };
            double u = (game.scape.origin + camX + left) * par / k + (x0 - left) / k + layer * 377;
            int c = rock(layer == 0 ? 0.62f : 0.95f, 1);
            Mesh m = game.mesh.begin(g); // 图的上沿再往上一片黑
            for (float x = x0; x < x1; x += 60) {
                float e = Math.min(x1, x + 60), in0 = edgeY(p, x + camX, hang, tall), in1 = edgeY(p, e + camX, hang, tall);
                int ink = 0xFF07081A;
                m.quad(x, in0 - 900, e, in1 - 900, e, in1 + 40, x, in0 + 40, ink, ink, ink, ink);
            }
            m.end();
            d.band(g, DecorCut.S_CEIL, x0, x1, u, k, 0, 1, hem, layer == 0 ? rock(0.10f, 1) : rock(0.16f, 1), c, false);
        }
        for (int i = (int) Math.floor((from - p.x0) / 330); p.x0 + i * 330 < to; i++) {
            float wx = p.x0 + i * 330 + 200 * h(p, i + 6), t = (time * 0.6f + h(p, i + 7) * 5) % 2.6f, a = mouth(p, wx);
            if (a < 0.8f || t > 1.05f) continue;
            g.glow(v.sx(wx, 0), base - 400 + 380 * t * t, 5, M.alpha(0xFFC8F0FF, 0.9f * (1 - t * 0.6f)), true);
        }
    }

    private static float edgeY(Road.Patch p, float wx, float hang, float tall) {
        float in = M.smooth(0, 420, wx - p.x0 - 60) * M.smooth(0, 420, p.x1 - 60 - wx);
        return hang - 620 * (1 - in) - tall;
    }
}
