package io.github.capsopasme.decay.game;

import io.github.capsopasme.decay.game.World.*;

/**
 * 地图本身：从左到右九处地界，横跨三万七千，上下五千。改地形只改这里。
 *
 *   枯苇原 -> 断桥涧 -> 墨池 -> 千仞壁 -> 倒悬楼 -> 竹坞 -> 碑海 -> 蚀顶
 *                 \-> 骨龛洞（在墨池底下，从天坑出来）
 */
final class Realm {
    private final World w;
    private final Rng rng = new Rng(77);

    private Realm(World w) {
        this.w = w;
    }

    static void build(World w) {
        new Realm(w).lay();
    }

    // ---------------------------------------------------------------- 工具

    /** 控制点 (x,y)... 之间用保单调的曲线连起来，每隔 STEP 取一个高度，再添一点石头的毛糙 */
    private float[] profile(float x0, float x1, float rough, float... pts) {
        int n = (int) Math.ceil((x1 - x0) / World.STEP) + 1, m = pts.length / 2;
        float[] out = new float[Math.max(2, n)];
        float seed = rng.range(0, 900);
        for (int i = 0; i < out.length; i++) {
            float x = Math.min(x1, x0 + i * World.STEP);
            int k = 0;
            while (k + 2 < m && x > pts[(k + 1) * 2]) k++;
            if (m == 1) {
                out[i] = pts[1];
            } else {
                float xa = pts[k * 2], xb = pts[k * 2 + 2], ya = pts[k * 2 + 1], yb = pts[k * 2 + 3], h = xb - xa, f = M.clamp((x - xa) / h, 0, 1);
                float f2 = f * f, f3 = f2 * f;
                out[i] = ya * (2 * f3 - 3 * f2 + 1) + yb * (3 * f2 - 2 * f3) + h * (tangent(pts, k, m) * (f3 - 2 * f2 + f) + tangent(pts, k + 1, m) * (f3 - f2));
            }
            if (i > 0 && i < out.length - 1) out[i] += rough * (M.noise(x / 90 + seed) - 0.5f);
        }
        return out;
    }

    private static float tangent(float[] p, int k, int m) {
        if (k == 0 || k == m - 1) return 0;
        float a = (p[k * 2 + 1] - p[k * 2 - 1]) / (p[k * 2] - p[k * 2 - 2]), b = (p[k * 2 + 3] - p[k * 2 + 1]) / (p[k * 2 + 2] - p[k * 2]);
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    private Mass mass(int kind, float x0, float x1, float rough, float... pts) {
        Mass m = new Mass();
        m.kind = kind;
        m.x0 = x0;
        m.x1 = x1;
        m.seed = rng.below(100000);
        m.top = profile(x0, x1, rough, pts);
        w.list.add(m);
        return m;
    }

    private Mass rock(float x0, float x1, float... pts) {
        return mass(World.ROCK, x0, x1, 7, pts);
    }

    private void ledge(float x0, float x1, float y) {
        mass(World.LEDGE, x0, x1, 5, x0, y);
    }

    /** 踩久了会塌的石头 */
    private void rot(float x0, float x1, float y) {
        Mass m = mass(World.ROT, x0, x1, 3, x0, y);
        m.worn = 0;
    }

    /** 索桥：两端高 a、b，中间垂下 sag */
    private void bridge(float x0, float x1, float a, float b, float sag) {
        Mass m = mass(World.BRIDGE, x0, x1, 0, x0, a);
        for (int i = 0; i < m.top.length; i++) {
            float u = M.clamp(i * World.STEP / (x1 - x0), 0, 1);
            m.top[i] = M.lerp(a, b, u) - sag * 4 * u * (1 - u);
        }
        m.bob = new float[m.top.length];
        m.bobV = new float[m.top.length];
    }

    private void water(float x0, float x1, float y) {
        mass(World.WATER, x0, x1, 0, x0, y);
    }

    /** 飞檐：中间平、两端翘 */
    private void eave(float x0, float x1, float y, float curl) {
        Mass m = mass(World.FLOOR, x0, x1, 0, x0, y);
        for (int i = 0; i < m.top.length; i++) {
            float d = Math.min(i * World.STEP, x1 - x0 - i * World.STEP), k = M.clamp(1 - d / 190, 0, 1);
            m.top[i] = y + curl * k * k;
        }
    }

    private void wind(float x0, float x1, float y0, float y1) {
        Wind v = new Wind();
        v.x0 = x0;
        v.x1 = x1;
        v.y0 = y0;
        v.y1 = y1;
        w.winds.add(v);
    }

    private void nest(int kind, float... at) {
        for (int i = 0; i < at.length; i += 2) {
            Nest n = new Nest();
            n.kind = kind;
            n.x = at[i];
            n.y = w.groundBelow(at[i], at[i + 1] + 60);
            w.nests.add(n);
        }
    }

    private Region region(String name, String line, float x0, float x1, float y0, float y1, float r, float g, float b, float reed) {
        Region q = new Region();
        q.name = name;
        q.line = line;
        q.x0 = x0;
        q.x1 = x1;
        q.y0 = y0;
        q.y1 = y1;
        q.r = r;
        q.g = g;
        q.b = b;
        q.reed = reed;
        w.regions.add(q);
        return q;
    }

    /** 摆在 yMax 以下最近的地面上 */
    private Relic put(int kind, float x, float yMax, float size, float turn) {
        Relic r = new Relic();
        r.kind = kind;
        r.x = x;
        r.y = w.groundBelow(x, yMax);
        r.size = size;
        r.turn = turn;
        r.seed = rng.below(100000);
        w.relics.add(r);
        return r;
    }

    private void hang(int kind, float x, float y, float size, float turn) {
        Relic r = put(kind, x, y, size, turn);
        r.y = y;
    }

    private static final float SKY = 1e6f;

    // ---------------------------------------------------------------- 地形

    private void lay() {
        w.left = -3420;
        w.right = 34240;
        w.bottom = -2000;

        // 枯苇原
        rock(-3700, -2200, -3700, 980, -2200, 880);
        rock(-2200, 4200, -2200, 30, -1600, 0, -900, 60, -200, 0, 400, 0, 900, 110, 1400, 210, 1900, 90, 2400, -30, 2900, 40, 3500, 190, 4200, 170);
        ledge(-1340, -1060, 330);
        ledge(640, 930, 430);
        ledge(1130, 1390, 660);
        ledge(2520, 2800, 300);

        // 断桥涧：桥断在当中，底下是深谷，谷里有风把人托回来
        bridge(4200, 5010, 170, 96, 52);
        bridge(5290, 6200, 110, 170, 58);
        rock(4200, 12100, 4200, -1080, 4700, -1190, 5200, -1230, 5700, -1180, 6200, -1150, 6800, -1190, 7400, -1120, 8000, -1200, 8700, -1240,
                9400, -1120, 10000, -1040, 10600, -1100, 11300, -1160, 12100, -1160).mist = 0.35f;
        ledge(4390, 4650, -860);
        ledge(4740, 4980, -560);
        ledge(4420, 4640, -270);
        rot(5460, 5630, -760);
        ledge(5800, 6050, -470);
        rot(5500, 5680, -180);
        wind(5020, 5280, -1300, 190);

        // 墨池，和它底下的骨龛洞
        Mass bed = rock(6200, 11700, 6200, 170, 6600, 150, 7000, 40, 7300, -120, 7600, -260, 8400, -330, 9400, -340, 10200, -280, 10600, -120, 10900, 20, 11300, 60, 11700, 50);
        bed.under = profile(6200, 11700, 46, 6200, -560, 6700, -640, 7300, -600, 7900, -760, 8500, -700, 9100, -620, 9700, -640, 10300, -560, 10900, -620, 11700, -580);
        bed.mist = 0.25f;
        water(shore(bed, 7000, 1), shore(bed, 10900, -1), -60);
        ledge(8040, 8330, 70);
        ledge(8480, 8760, 470);
        ledge(8900, 9250, 200);
        ledge(9640, 9890, 60);
        ledge(7560, 7850, -930);
        rock(8560, 8960, 8560, -960, 8960, -940).mist = 0.2f;
        ledge(9180, 9400, -760);
        rock(9560, 9960, 9560, -830, 9960, -850).mist = 0.2f;
        ledge(10500, 10780, -850);
        // 天坑：洞的尽头，一束天光落下来
        wind(11760, 12040, -1200, 170);

        // 千仞壁
        rock(12100, 13000, 12100, 40, 12500, 90, 13000, 60);
        rock(13000, 13600, 13000, 560, 13600, 590);
        rock(13600, 14300, 13600, 1120, 14300, 1150);
        rock(14300, 14650, 14300, 760, 14650, 760);
        ledge(12560, 12800, 420);
        rot(13240, 13400, 900);
        rot(13880, 14040, 1480);
        rot(14120, 14290, 1720);
        ledge(13700, 13860, 1800);

        // 倒悬楼所在的高台，往右一路滑下去就是竹坞
        rock(14650, 24000, 14650, 2000, 15400, 2012, 16000, 1990, 18400, 1990, 19000, 1965, 19500, 1880, 20000, 1620, 20600, 1260, 21200, 970,
                21800, 830, 22400, 790, 22900, 840, 23500, 760, 24000, 740);
        eave(16270, 18130, 2262, 46);
        eave(16430, 17970, 2532, 44);
        eave(16600, 17800, 2800, 42);
        eave(16820, 17580, 3060, 60);
        ledge(18560, 18820, 2300);

        // 竹坞
        ledge(21480, 21760, 1180);
        ledge(22100, 22370, 1360);
        ledge(22700, 22980, 1140);

        // 碑海：雾里立着一片巨碑，在碑顶之间纵跃；掉下去有风送回来
        rock(24000, 27500, 24000, 60, 24900, 20, 25800, 70, 26600, 30, 27500, 60);
        rock(24330, 24640, 24330, 850, 24640, 850);
        rock(24990, 25260, 24990, 1010, 25260, 1010);
        rock(25610, 25910, 25610, 900, 25910, 900);
        rock(26230, 26490, 26230, 1130, 26490, 1130);
        rock(26830, 27110, 26830, 1010, 27110, 1010);
        rot(24760, 24890, 1090);
        rot(26020, 26140, 1280);
        ledge(25960, 26180, 540);
        wind(25310, 25560, 0, 1080);
        wind(26530, 26790, 0, 1190);
        wind(24040, 24290, 0, 960);

        // 蚀顶：最高处一片平地，立着断掉的巨晷
        rock(27500, 28100, 27500, 1190, 28100, 1240);
        rock(28100, 28640, 28100, 1640, 28640, 1660);
        rock(28640, 33200, 28640, 2060, 29200, 2045, 29700, 2000, 32500, 2000, 33200, 2050);
        rock(33200, 34500, 33200, 2900, 34500, 2960);
        ledge(29900, 30160, 2330);
        ledge(32040, 32300, 2330);

        w.startX = 0;
        w.startY = w.groundBelow(0, 500);

        regions();
        relics();
        foes();
        abyss();
    }

    /** 浮在空中的一块地：底下是一把倒锥似的石根 */
    private Mass island(float x0, float x1, float deep, float... pts) {
        for (int i = 0; i < pts.length; i += 2) pts[i] += World.ABYSS;
        x0 += World.ABYSS;
        x1 += World.ABYSS;
        Mass m = mass(World.ROCK, x0, x1, 7, pts);
        m.under = new float[m.top.length];
        float seed = rng.range(0, 900);
        for (int i = 0; i < m.under.length; i++) {
            float u = i / (m.under.length - 1f), k = 4 * u * (1 - u);
            m.under[i] = m.top[i] - 92 - deep * (float) Math.pow(k, 0.7) * (0.62f + 0.62f * M.noise(i * 0.42f + seed));
        }
        m.mist = 0.42f;
        return m;
    }

    /**
     * 无昼：被它吞下去的土地的碎片，悬在它眼睛里。有断崖、水潭、索桥、残檐、朽石、风口，两头是攀得上去的绝壁；
     * 上下是相通的，坠下去会从天上落回来。
     */
    private void abyss() {
        float c = World.ABYSS;
        island(-1790, -1560, 0, -1790, 1180, -1560, 1170).under = profile(c - 1790, c - 1560, 20, c - 1790, -420, c - 1560, -330);
        island(1560, 1790, 0, 1560, 1170, 1790, 1180).under = profile(c + 1560, c + 1790, 20, c + 1560, -330, c + 1790, -420);
        island(-1510, -650, 330, -1510, 70, -1250, 20, -900, -10, -650, 34);
        Mass bowl = island(-425, 425, 260, -425, 26, -352, 4, -262, -120, 262, -120, 352, 4, 425, 26);
        for (int i = 0; i < bowl.under.length; i++) bowl.under[i] = Math.min(bowl.under[i], bowl.top[i] - 90);
        water(c - 340, c + 340, -44);
        island(650, 1510, 350, 650, 30, 900, 14, 1200, 120, 1510, 176);
        // 两头夹出来的石缝：踏壁上去
        island(-1300, -1205, 0, -1300, 960, -1205, 975).under = profile(c - 1300, c - 1205, 20, c - 1300, 340, c - 1205, 330);
        island(1205, 1300, 0, 1205, 975, 1300, 960).under = profile(c + 1205, c + 1300, 20, c + 1205, 470, c + 1300, 480);
        rot(c - 620, c - 455, 262);
        rot(c + 455, c + 620, 262);
        ledge(c - 1060, c - 800, 330);
        ledge(c + 830, c + 1070, 420);
        ledge(c - 1010, c - 770, 610);
        bridge(c - 770, c - 190, 610, 650, 56);
        eave(c - 190, c + 190, 650, 34);
        ledge(c + 470, c + 760, 640);
        rot(c + 250, c + 400, 720);
        ledge(c - 640, c - 390, 960);
        ledge(c + 400, c + 650, 980);
        rot(c - 120, c + 120, 1040);
        ledge(c - 150, c + 150, 1330);
        wind(c - 650, c - 425, -900, 610);
        region("无昼", "日头在这里，从没有升起过", c - 4000, c + 4000, -9000, 9000, 0.92f, 0.50f, 0.56f, 0.22f);
        put(Relics.STELE, c - 1380, 400, 1.0f, -0.20f);
        put(Relics.STELE, c - 1110, 300, 0.7f, 0.24f);
        put(Relics.TREE, c - 800, 300, 0.95f, 1);
        put(Relics.LANTERN, c - 505 - 420, 700, 0.7f, 0.10f);
        put(Relics.LANTERN, c + 150, 700, 0.62f, -0.08f);
        put(Relics.BONE, c + 1010, 300, 0.75f, -1);
        put(Relics.STELE, c + 1400, 400, 1.05f, 0.16f);
        for (int i = 0; i < 4; i++) put(Relics.BAMBOO, c + 700 + i * 62, 300, rng.range(0.62f, 0.9f), i % 2 == 0 ? 1 : -1);
        hang(Relics.LOTUS, c - 160, -44, 0.9f, 1);
        hang(Relics.LOTUS, c + 90, -44, 1.1f, -1);
        hang(Relics.LOTUS, c + 230, -44, 0.8f, 1);
        put(Relics.TREE, c + 560, 1100, 0.6f, -1);
    }

    /** 池岸：从 x 往池心走，地面刚好没到水面的地方 */
    private static float shore(Mass bed, float x, int dir) {
        while (bed.topAt(x) > -58) x += dir * 2;
        return x - dir * 26;
    }

    private void regions() {
        region("枯苇原", "风过处，苇花皆白", -4000, 4150, -900, 5000, 1, 1, 1, 1.25f);
        region("断桥涧", "桥断了很久，没有人来接", 4150, 6250, -2200, 5000, 0.97f, 0.98f, 1.0f, 0.35f);
        region("墨池", "落笔的人早已不在", 6250, 11720, -500, 5000, 0.945f, 0.965f, 1.0f, 0.9f);
        region("骨龛洞", "骨头比石头记得久", 6250, 11720, -2200, -500, 0.94f, 0.94f, 1.0f, 0.1f).gloom = 0.42f;
        region("天坑", "只有这一束天光", 11720, 12120, -2200, 0, 0.96f, 0.97f, 1.0f, 0.1f).gloom = 0.22f;
        region("千仞壁", "上去的路，每走一回都少几块", 11720, 14650, 0, 5000, 1.0f, 0.99f, 0.975f, 0.3f);
        region("倒悬楼", "檐角还翘着，等一个归客", 14650, 19400, 0, 5000, 1.0f, 0.968f, 0.93f, 0.5f);
        region("竹坞", "竹死而不倒", 19400, 24020, 0, 5000, 0.95f, 0.975f, 0.945f, 0.7f);
        region("碑海", "字都磨平了，只剩下站着", 24020, 27500, -500, 5000, 0.95f, 0.94f, 0.975f, 0.2f);
        region("蚀顶", "晷断之后，日头再没有走过", 27500, 35000, -500, 6000, 1.0f, 0.92f, 0.885f, 0.4f);
    }

    private void relics() {
        // 枯苇原
        put(Relics.STELE, -2700, SKY, 1.1f, -0.06f);
        put(Relics.TREE, -1750, SKY, 1.25f, 1);
        put(Relics.STELE, -1180, SKY, 0.8f, 0.10f);
        put(Relics.STELE, -560, 300, 1.0f, -0.12f);
        put(Relics.TREE, 330, 300, 1.35f, -1);
        put(Relics.STELE, 760, SKY, 0.62f, 0.06f);
        put(Relics.LANTERN, 1410, 400, 0.9f, 0.05f);
        put(Relics.TREE, 1830, 400, 1.0f, 1);
        put(Relics.STELE, 2270, 400, 1.15f, 0.16f);
        put(Relics.STELE, 2380, 400, 0.72f, -0.22f);
        put(Relics.TREE, 3120, 400, 1.5f, -1);
        put(Relics.LANTERN, 3960, 400, 1.0f, 0);
        // 断桥涧
        put(Relics.LANTERN, 6400, 400, 1.0f, 0);
        put(Relics.TREE, 6700, 400, 1.1f, 1);
        put(Relics.BONE, 4850, -900, 0.8f, 1);
        put(Relics.BONE, 5900, -900, 0.65f, -1);
        // 墨池
        for (int i = 0; i < 15; i++) hang(Relics.LOTUS, 7420 + i * 218 + rng.range(-60, 60), -60, rng.range(0.7f, 1.25f), rng.next() < 0.5f ? 1 : -1);
        hang(Relics.BELL, 8640, -74, 1.0f, 0.36f);
        hang(Relics.BOAT, 9470, -66, 1.0f, -0.10f);
        put(Relics.LANTERN, 9120, 400, 0.8f, 0.04f);
        put(Relics.TREE, 11150, 400, 1.3f, -1);
        // 骨龛洞
        put(Relics.BONE, 6750, -800, 1.25f, 1);
        put(Relics.BONE, 7950, -900, 1.7f, 1);
        put(Relics.BONE, 10150, -900, 1.5f, -1);
        for (float x : new float[]{6550, 7180, 7700, 8380, 8700, 9080, 9720, 10320, 10640, 11020, 11350}) put(Relics.FUNGUS, x, -700, rng.range(0.8f, 1.4f), 1);
        hang(Relics.SHAFT, 7420, -600, 1.0f, 0.22f);
        hang(Relics.SHAFT, 9330, -620, 1.2f, -0.16f);
        hang(Relics.SHAFT, 11900, 40, 2.2f, 0.04f);
        // 千仞壁
        put(Relics.STELE, 12330, 400, 0.9f, 0.08f);
        put(Relics.TREE, 12880, 400, 0.9f, -1);
        put(Relics.TREE, 13140, 700, 0.85f, 1);
        put(Relics.TREE, 14180, 1300, 0.95f, 1);
        // 倒悬楼
        put(Relics.TREE, 14960, SKY, 1.2f, 1);
        put(Relics.GATE, 15480, SKY, 1.0f, 0);
        put(Relics.LANTERN, 15820, SKY, 1.1f, 0.03f);
        put(Relics.LANTERN, 16060, SKY, 1.1f, -0.05f);
        put(Relics.PAGODA, 17200, 2100, 1, 0);
        put(Relics.LANTERN, 18300, 2100, 1.1f, 0.06f);
        put(Relics.STELE, 18690, SKY, 0.6f, -0.05f);
        put(Relics.TREE, 19050, SKY, 1.35f, -1);
        // 竹坞
        for (int i = 0; i < 26; i++) put(Relics.BAMBOO, 20650 + i * 128 + rng.range(-40, 40), i < 6 ? 1400 : 1000, rng.range(0.8f, 1.35f), rng.next() < 0.5f ? 1 : -1);
        put(Relics.LANTERN, 22230, SKY, 0.8f, 0);
        put(Relics.STELE, 23750, SKY, 1.0f, 0.1f);
        // 碑海
        put(Relics.INSCRIPTION, 24485, SKY, 1, 0);
        put(Relics.INSCRIPTION, 25125, SKY, 1, 0);
        put(Relics.INSCRIPTION, 25760, SKY, 1, 0);
        put(Relics.INSCRIPTION, 26360, SKY, 1, 0);
        put(Relics.INSCRIPTION, 26970, SKY, 1, 0);
        put(Relics.BONE, 25850, 400, 1.6f, 1);
        // 蚀顶
        put(Relics.TREE, 27830, SKY, 1.0f, -1);
        put(Relics.STELE, 28900, SKY, 1.2f, 0.12f);
        put(Relics.DIAL, 31100, 2200, 1, 0);
        for (int i = 0; i < 4; i++) {
            put(Relics.STELE, 29700 + i * 210, 2200, 1.35f - 0.18f * i, -0.05f + 0.06f * i);
            put(Relics.STELE, 32520 - i * 210, 2200, 1.35f - 0.18f * i, 0.05f - 0.06f * i);
        }
        put(Relics.LANTERN, 33560, SKY, 1.2f, 0);
    }

    private void foes() {
        nest(Foe.SHROOM, 1080, 300, 2100, 300, 2980, 300, -1400, 200, 6560, 300, 6900, -1000, 7300, -900, 8250, -1000, 9200, -1000, 10350, -900, 11200, -1000,
                12420, 300, 13450, 700, 15100, 2100, 18620, 2100, 21900, 950, 23200, 900, 23650, 900);
        nest(Foe.FROST, 1560, 400, 3520, 300, 5650, -1000, 8780, -850, 11050, 200, 13900, 1200, 15900, 2100, 17150, 2100, 17300, 2600, 22500, 900, 24480, 900, 25760, 1000, 27850, 1300);
        nest(Foe.DRAKE, 2620, 200, 4100, 300, 7900, 200, 9050, 300, 10700, 100, 12750, 200, 16700, 2300, 19300, 2000, 21300, 1000, 23000, 950, 25130, 1100, 27000, 1100, 28400, 1700);
    }
}
