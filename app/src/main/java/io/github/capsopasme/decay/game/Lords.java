package io.github.capsopasme.decay.game;

/** 新来的几位（霜蠕、剑魔、石狮、碑傀）放出来的东西长什么样。凡是碰着疼的，都描一圈暖红的边，和身上的冷色分得开 */
final class Lords {
    private final Skim game;

    Lords(Skim game) {
        this.game = game;
    }

    private Puppet one(Gfx g, int sheet, float x, float y, float k, boolean friend) {
        Puppet d = game.puppet.begin(g, sheet, x, y, k);
        d.outline = friend ? 0 : 3f;
        d.charge = friend ? 0 : 0.85f;
        d.pure = true;
        return d;
    }

    private void halo(Gfx g, float x, float y, float r, boolean friend) {
        g.glow(x, y, r * 1.25f, 0x780A0618, false);
        g.glow(x, y, r, friend ? 0x808A5CFF : 0x90FF4A24, false);
    }

    private static final int[] ICE = {LordArt.W_ICE0, LordArt.W_ICE1, LordArt.W_ICE3};

    void shot(Gfx g, View v, Peril p, float x, float y) {
        float dir = p.vx > game.hero.pace ? 1 : -1; // 从身后追上来的，还是迎面来的
        boolean mine = p.back;
        if (p.last == Peril.ICE) { // 被一口气吸过去的冰：打着滚，后头带着雪尘
            halo(g, x, y, 92, mine);
            Mesh m = game.mesh.begin(g);
            for (int i = 0; i < 5; i++) m.line(x - dir * (40 + 34 * i), y + 15 * M.sin(p.age * 21 + i * 1.7f), x - dir * (100 + 40 * i), y + 20 * M.sin(p.age * 21 + i * 1.7f - 0.6f), 5 - 0.7f * i, 0.5f, 0xB0E8F6FF, 0x00E8F6FF);
            m.end();
            Puppet d = one(g, Puppet.WORM, x, y, 52, mine);
            d.at(0, 0, -dir * p.age * 9 + p.seed * 6);
            d.put(ICE[(int) (p.seed * 2.99f)]);
            d.end();
            g.glow(x, y, 26, 0x90E8F8FF, true);
        } else if (p.last == Peril.PLUME) { // 三根翎一组，尖朝着人，一上一下地绞着飞
            halo(g, x, y, 84, mine);
            for (int i = 0; i < 3; i++) {
                float s = p.age * 7 + i * M.TAU / 3, ox = -dir * 26 * (i - 1), oy = 13 * M.sin(s);
                Puppet d = one(g, Puppet.DEMON, x + ox, y + oy, 40, mine);
                d.at(0, 0, 0, dir, 1);
                d.at(0, 0, 0.12f * M.cos(s), 1, 0.65f + 0.35f * Math.abs(M.cos(s)));
                d.put(LordArt.M_PLUME1);
                d.end();
            }
            g.glow(x + dir * 40, y, 24, 0xB0FFB0E8, true);
            if (game.rng.next() < 0.5f) game.motes.emit(Motes.GLOW, p.x - dir * 40, p.y, p.vx * 0.7f, game.rng.range(-60, 60), 5, 0.5f, 0xFFB47CFF);
        } else if (p.last == Peril.EDGE) { // 一口剑平着刺过来，剑脊拖着紫焰
            halo(g, x, y, 120, mine);
            g.lumen(true);
            Mesh m = game.mesh.begin(g);
            m.additive(true);
            for (int i = 0; i < 3; i++) m.line(x - dir * 90, y + (i - 1) * 7, x - dir * (300 + 60 * M.hash(i)), y + (i - 1) * 16 + 7 * M.sin(p.age * 30 + i * 2), 9 - 2 * i, 0.5f, mine ? 0xB08A5CFF : 0xB0B072FF, 0x00B072FF);
            m.end();
            g.lumen(false);
            Puppet d = one(g, Puppet.DEMON, x - dir * 74, y, 27, mine);
            d.at(0, 0, dir > 0 ? M.PI / 2 : -M.PI / 2);
            d.at(0, 0, 0, 0.72f + 0.28f * M.cos(p.age * 9), 1);
            d.put(LordArt.M_SWORD);
            d.end();
            g.glow(x + dir * 118, y, 34, 0xC0FFE0B0, true);
        } else if (p.last == Peril.WISP) {
            halo(g, x, y, 96, mine);
            flame(g, x, y + 4, 25, p.age * 1.4f + p.seed * 9, mine ? 0xFF8A5CFF : 0xFFFF6A24, 1, dir * 1.6f);
        }
        else { // 石绣球：滚着来，蹦着来
            float r = 17 * p.k;
            halo(g, x, y, r * 2.2f, mine);
            Puppet d = one(g, Puppet.LION, x, y, r * 2 / 0.98f, mine);
            d.at(0, 0, dir * -(p.x / r), 1, 1);
            d.put(LordArt.L_BALL);
            d.end();
        }
    }

    /** 一朵鬼火：外焰、内焰、白芯三层，底下圆、上头收成一条扭着的尖，旁边再窜两条小舌头 */
    void flame(Gfx g, float x, float y, float r, float t, int hue, float a, float dir) {
        g.glow(x, y - r * 0.4f, r * 3.2f, M.alpha(hue, 0.36f * a), true);
        g.lumen(true);
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i < 2; i++) { // 小舌头：一左一右，轮流窜起来
            float u = (t * 1.3f + i * 0.5f) % 1, h = r * (1.0f + 1.1f * u);
            tongue(m, x + (i == 0 ? -0.55f : 0.50f) * r, y + r * 0.45f - r * 0.8f * u, r * 0.42f * (1 - u), h, t + i * 3, -dir * r * 0.5f, M.alpha(hue, 0.75f * a * (1 - u)));
        }
        tongue(m, x, y + r * 0.95f, r, r * (3.1f + 0.35f * M.sin(t * 11)), t, -dir * r * 1.1f, M.alpha(hue, 0.82f * a));
        tongue(m, x, y + r * 0.86f, r * 0.68f, r * (2.1f + 0.3f * M.sin(t * 13 + 1)), t + 0.13f, -dir * r * 0.7f, M.alpha(M.mix(hue, 0xFFFFF6D0, 0.6f), 0.92f * a));
        tongue(m, x, y + r * 0.72f, r * 0.36f, r * 1.25f, t + 0.27f, -dir * r * 0.3f, M.alpha(0xFFFFFFFF, a));
        m.end();
        g.lumen(false);
    }

    /** 一条火舌：底在 (x,y)，r 最宽处的半径，h 多高，lean 尖往哪边飘多少 */
    private static void tongue(Mesh m, float x, float y, float r, float h, float t, float lean, int c) {
        float px0 = 0, px1 = 0, py = 0;
        int pc = c;
        for (int i = 0; i <= 14; i++) {
            float u = i / 14f, w = r * (u < 0.26f ? (float) Math.sqrt(1 - (1 - u / 0.26f) * (1 - u / 0.26f)) : (float) Math.pow(1 - (u - 0.26f) / 0.74f, 1.35f)), sway = r * 0.42f * u * M.sin(t * 9.5f - u * 6.5f), cx = x + lean * u * u + sway, cy = y - h * u;
            int q = u > 0.6f ? M.alpha(c | 0xFF000000, (c >>> 24) / 255f * (1 - 0.65f * (u - 0.6f) / 0.4f)) : c;
            if (i > 0) m.quad(px0, py, cx - w, cy, cx + w, cy, px1, py, pc, q, q, pc);
            px0 = cx - w;
            px1 = cx + w;
            py = cy;
            pc = q;
        }
    }

    /** 雪团：越滚越大，贴地的地方扬着雪 */
    void snow(Gfx g, View v, Peril p) {
        float r = p.round(0), x = v.sx(p.x, 0), y = v.sy(p.y, 0) + 4;
        halo(g, x, y, r * 1.9f, false);
        Puppet d = one(g, Puppet.WORM, x, y, 1, false);
        float k = r * 2.30f / d.width(LordArt.W_BALL);
        d.at(0, 0, p.x / r, k, k);
        d.put(LordArt.W_BALL);
        d.end();
        for (int i = 0; i < 4; i++) g.glow(x + r * (0.5f + 0.45f * i) + 8 * M.sin(p.age * 17 + i), y + r - 8 - 10 * i, 26 + 0.22f * r, M.alpha(0xFFF0F8FF, 0.42f - 0.08f * i), false);
    }

    /** 冰帘：一整片冻住的水帘从天上往下长，长到齐胸高，得贴着地一直滑过去 */
    void veil(Gfx g, View v, Peril p) {
        float gy = foot(p.x), u = p.age / Math.max(0.01f, p.wind), grow = M.smooth(0.08f, 0.93f, u), low = v.sy(gy + Peril.GATE_LOW + 8, 0), x = v.sx(p.x, 0), half = p.k + 14;
        if (x + half < -300) return;
        float shiver = p.age < p.wind ? 2.4f * M.sin(p.age * 62) * grow : 0, tip = low - 640 * (1 - grow * (0.72f + 0.28f * grow));
        g.glow(x, low - 40, half * 1.5f, M.alpha(0xFF0C1C34, 0.34f * grow), false); // 垫一层暗，亮底子上也压得住
        Puppet d = one(g, Puppet.WORM, x + shiver, tip, 1, false);
        d.outline = 3;
        d.charge = 0.35f + 0.5f * grow;
        d.alpha = M.smooth(0.05f, 0.25f, u);
        float w = half * 2 / d.width(LordArt.W_FALL), h = 112f; // 画里一百一十二像素一格
        d.at(0, 0, 0, p.seed < 0.5f ? w : -w, h);
        d.put(LordArt.W_FALL, 0.92f);
        float[] art = LordArt.WORM[LordArt.W_FALL];
        d.at(0, 2 * (art[5] - art[1]) / art[8] - 0.07f, 0, 1, -1); // 上头再倒着接一幅：跳得高、镜头抬起来也看不见它的上沿
        d.put(LordArt.W_FALL, 0.92f);
        d.end();
        for (int i = 0; i < 5; i++) { // 冰面上慢慢淌过去的几道反光
            float q = M.hash(i * 7 + (int) (p.seed * 90)), sx = x + shiver + half * (1.7f * q - 0.85f), at = (p.age * (0.5f + 0.4f * q) + q) % 1;
            g.glow(sx, tip - 60 - 420 * at, 16 + 12 * q, M.alpha(0xFFF4FCFF, 0.50f * M.sin(M.PI * at) * grow), true);
        }
        if (p.age < p.wind && game.rng.next() < 0.7f) game.motes.emit(Motes.GLOW, p.x + game.rng.range(-p.k, p.k), gy + (low - tip) + 90, game.rng.range(-40, 40), -280, 4, 0.7f, 0xFFF0F8FF);
        Mesh m = game.mesh.begin(g); // 底下那条线：从它下头滑过去
        for (int i = -1; i <= 1; i += 2) {
            m.line(x, low + 2, x + i * (half + 26), low + 2, 4.5f, 0.6f, M.alpha(0xFFFF6A4A, 0.85f * grow), 0x00FF6A4A);
            m.quad(x, low + 2, x + i * half, low + 2, x + i * half * 0.8f, low + 40, x, low + 46, M.alpha(0xFFFF5A3A, 0.22f * grow), 0x00FF5A3A, 0x00FF5A3A, 0x00FF5A3A);
        }
        m.end();
    }

    /** 贴着地涌过来的一排：蠕虫砸出来的是冰棱，石头砸出来的是掀起来的石板 */
    void surge(Gfx g, View v, Peril p, float t) {
        boolean ice = p.low == Peril.FROST, tall = p.k > 2;
        float x = v.sx(p.x, 0), y = v.sy(foot(p.x), 0) + 9, up = t < 0.10f ? M.smooth(0, 0.07f, t) * 1.16f : M.lerp(1.16f, 1, M.smooth(0.10f, 0.24f, t)), sink = tall ? M.smooth(1.8f, 1.5f, t) : 1;
        g.glow(x + 24, y - 24 * p.k, 62 + 30 * p.k, 0x80FF4A24, false);
        Puppet d = one(g, ice ? Puppet.WORM : Puppet.STELE, x, y, 100, false);
        d.outline = 2.8f;
        final float rise = up * sink, wx = p.x, slope = (foot(p.x + 120) - foot(p.x - 40)) / 160;
        final boolean low = !tall;
        d.grid(ice ? tall ? LordArt.W_SPIRE : LordArt.W_SURGE : tall ? LordArt.S_SPIRE : LordArt.S_SURGE, 12, 2, q -> {
            q[1] *= rise * (low ? 1 + 0.10f * M.sin(wx * 0.045f + q[0] * 5) : 1);
            q[1] += slope * q[0]; // 贴着坡
        });
        d.end();
        if (t < 0.12f) for (int i = 0; i < (tall ? 5 : 3); i++) game.motes.emit(Motes.CHIP, p.x + game.rng.range(-20, 110), foot(p.x) + 10, game.hero.vx * 0.5f + game.rng.range(-200, 300), game.rng.range(200, 760), game.rng.range(5, 10), 0.8f, ice ? 0xFFB8DCF8 : 0xFF5A5660);
        if (low && game.rng.next() < 0.6f) game.motes.emit(ice ? Motes.GLOW : Motes.CHIP, p.x - 10, foot(p.x) + 12, game.rng.range(-60, 260), game.rng.range(80, 300), ice ? 5 : 6, 0.45f, ice ? 0xFFCFE6FF : 0xFF5A5660);
    }

    private float foot(float x) {
        float g = game.road.hill(x);
        return g > Road.NONE ? g : game.footing;
    }

    /** 从地里长出来的：剑尖，或者墓碑。先裂开一道光，到点往上一蹿，过后再沉回去 */
    void sprout(Gfx g, View v, Peril p) {
        float gy = foot(p.x), x = v.sx(p.x, 0), y = v.sy(gy, 0) + 5, u = p.age / p.wind, t = p.age - p.wind;
        boolean sword = p.note == Peril.BLADES;
        int hue = sword ? 0xFFC07AFF : 0xFF7AF0C8;
        float a = M.smooth(0, 0.25f, u) * (t < 0 ? 0.5f + 0.5f * u : M.smooth(p.last + 0.2f, p.last - 0.1f, t));
        g.glow(x, y - 16, 70 + 50 * M.clamp(u, 0, 1), M.alpha(0xFFFF4A24, 0.42f * a), false);
        Mesh m = game.mesh.begin(g); // 地上那道裂缝
        float w = 26 + 46 * M.clamp(u, 0, 1);
        for (int i = 0; i < 5; i++) {
            float l = x + w * (i / 2.5f - 1), r = x + w * ((i + 1) / 2.5f - 1), d0 = i == 0 ? 0 : 5 * (M.hash(i + (int) (p.seed * 90)) - 0.5f), d1 = i == 4 ? 0 : 5 * (M.hash(i + 1 + (int) (p.seed * 90)) - 0.5f);
            m.line(l, y - 3 + d0, r, y - 3 + d1, (i == 0 ? 0.5f : 5) * a, (i == 4 ? 0.5f : 5) * a, M.alpha(0xFF1A0A20, 0.8f * a), M.alpha(0xFF1A0A20, 0.8f * a));
            m.line(l, y - 3 + d0, r, y - 3 + d1, (i == 0 ? 0.3f : 2.6f) * a, (i == 4 ? 0.3f : 2.6f) * a, M.alpha(0xFFFFE8D0, a), M.alpha(0xFFFFE8D0, a));
        }
for (int i = -1; i <= 1; i += 2) { // 缝里透上来的光：中间亮，往两边、往上化开
            m.quad(x, y - 3, x + i * w * 0.62f, y - 3, x + i * w * 0.34f, y - 3 - 170 * a, x, y - 3 - 170 * a, M.alpha(hue, 0.34f * a), hue & 0xFFFFFF, hue & 0xFFFFFF, hue & 0xFFFFFF);
            m.quad(x, y - 3, x + i * w * 0.26f, y - 3, x + i * w * 0.10f, y - 3 - 120 * a, x, y - 3 - 120 * a, M.alpha(0xFFFFE8D0, 0.30f * a), 0x00FFE8D0, 0x00FFE8D0, 0x00FFE8D0);
        }
        m.end();
        float poke = t < 0 ? 0.10f * M.smooth(0.45f, 1, u) * (1 + 0.3f * M.sin(p.age * 60)) : (t < 0.12f ? M.smooth(0, 0.06f, t) * 1.28f : M.lerp(1.28f, 1, M.smooth(0.12f, 0.3f, t))) * M.smooth(p.last + 0.18f, p.last - 0.04f, t);
        if (poke < 0.02f) return;
        for (int i = 0; i < (sword ? 3 : 1); i++) {
            Puppet d = one(g, sword ? Puppet.DEMON : Puppet.STELE, x + (i == 1 ? -27 : i == 2 ? 29 : 0), y, sword ? 29 : 47, false);
            d.outline = 2.6f;
            final float up = (sword ? i == 0 ? 2.75f : 1.75f : 2.05f) * poke;
            if (sword) {
                d.at(0, 0, M.PI + (i == 0 ? 0.04f : i == 1 ? -0.26f : 0.30f) * (M.hash((int) (p.seed * 50)) < 0.5f ? -1 : 1));
                d.grid(LordArt.M_SWORD, 2, 26, q -> q[1] = -Math.max(0, up - (7.3f + q[1]))); // 剑尖朝上，地面以下的收在土里
            } else d.grid(LordArt.S_STONE, 2, 14, q -> q[1] = Math.max(0, q[1] - 2.42f + up));
            d.end();
        }
        if (t >= 0 && t < 0.05f) for (int i = 0; i < 6; i++) game.motes.emit(i % 2 == 0 ? Motes.CHIP : Motes.GLOW, p.x + game.rng.range(-24, 24), gy + 8, game.rng.range(-160, 220), game.rng.range(180, 520), 6, 0.6f, i % 2 == 0 ? 0xFF4A3A44 : hue);
    }

    // ---------------------------------------------------------------- 石头碎一地

    private static final int BITS = 48;
    private final float[][] bit = new float[BITS][];
    private final float[][] quad = new float[BITS][];
    private final int[] sheetOf = new int[BITS], partOf = new int[BITS];
    private int bits;

    /** 把一件拆成 nx×ny 块歪歪扭扭的碎片，照它眼下的样子散开。(x,y) 是转轴在世上的位置，k 一单位多少像素 */
    void smash(int sheet, int part, float x, float y, float k, float rot, int nx, int ny, float burst, float drift) {
        float[] c = new float[2];
        int seed = (int) (game.time * 60);
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) {
            float[] q = new float[8];
            for (int n = 0; n < 4; n++) {
                int gx = i + (n & 1), gy = j + (n >> 1), h = gx * 31 + gy * 57 + part * 7 + seed;
                q[n * 2] = (gx + (gx == 0 || gx == nx ? 0 : 0.62f * (M.hash(h) - 0.5f))) / nx;
                q[n * 2 + 1] = (gy + (gy == 0 || gy == ny ? 0 : 0.62f * (M.hash(h + 5) - 0.5f))) / ny;
            }
            game.puppet.table(sheet).middle(part, q, c);
            int at = bits++ % BITS;
            quad[at] = q;
            sheetOf[at] = sheet;
            partOf[at] = part;
            float cs = M.cos(rot), sn = M.sin(rot), px = (cs * c[0] - sn * c[1]) * k, py = (sn * c[0] + cs * c[1]) * k, l = M.hypot(px, py) + 20;
            bit[at] = new float[]{x + px, y + py, drift + burst * px / l * game.rng.range(0.5f, 1.2f), burst * (0.55f + 0.7f * py / l) * game.rng.range(0.5f, 1.1f), rot, game.rng.range(-7, 7), k, 0};
        }
    }

    /** 石头做的精英倒下：碎成一块块画好的石头，弹两下，躺在路上 */
    void crumble(Mob m) {
        if (m.kind == Mob.LION) smash(Puppet.LION, LordArt.L_BODY, m.x, m.y, 100, 0, 4, 5, 520, game.hero.vx * 0.55f);
        else {
            smash(Puppet.STELE, LordArt.S_STONE, m.x, m.y + 92, 86, 0, 3, 4, 480, game.hero.vx * 0.55f);
            smash(Puppet.STELE, LordArt.S_LAMP, m.x, m.y + 296, 60, 0, 2, 2, 420, game.hero.vx * 0.6f);
            smash(Puppet.STELE, LordArt.S_STUMP, m.x, m.y + 118, 54, 0, 3, 2, 260, game.hero.vx * 0.5f);
            smash(Puppet.STELE, LordArt.S_BLADE, m.x - 150, m.y + 150, 67, 0, 1, 1, 300, game.hero.vx * 0.6f);
            smash(Puppet.STELE, LordArt.S_BLADE2, m.x + 140, m.y + 130, 74, 0, 1, 1, 300, game.hero.vx * 0.6f);
        }
    }

    void step(float dt) {
        for (int i = 0; i < BITS; i++) {
            float[] b = bit[i];
            if (b == null) continue;
            b[7] += dt;
            b[3] -= 2300 * dt;
            b[0] += b[2] * dt;
            b[1] += b[3] * dt;
            b[4] += b[5] * dt;
            float g = game.road.hill(b[0]);
            if (g > Road.NONE && b[1] < g + 14 && b[1] > g - 90 && b[3] < 0) { // 弹一下，磨着地停下来
                b[1] = g + 14;
                b[3] *= -0.36f;
                b[2] *= 0.55f;
                b[5] *= 0.5f;
                if (Math.abs(b[3]) < 60) b[3] = b[5] = 0;
            }
            if (b[7] > 2.6f || b[0] < game.hero.x - 900) bit[i] = null;
        }
    }

    void shift(float dx) {
        for (float[] b : bit) if (b != null) b[0] += dx;
    }

    void clear() {
        java.util.Arrays.fill(bit, null);
    }

    void rubble(Gfx g, View v) {
        int left = 0;
        for (float[] b : bit) if (b != null) left++;
        for (int sheet = Puppet.WORM; left > 0 && sheet <= Puppet.STELE; sheet++) { // 同一张图集的一次画完
            Puppet d = null;
            for (int i = 0; i < BITS; i++) {
                float[] b = bit[i];
                if (b == null || sheetOf[i] != sheet) continue;
                if (d == null) {
                    d = game.puppet.begin(g, sheet, 0, 0, 1);
                    d.outline = 1.6f;
                }
                left--;
                d.push();
                d.at(v.sx(b[0], 0), -v.sy(b[1], 0), b[4], b[6], b[6]);
                d.shard(partOf[i], quad[i], 1, M.smooth(2.6f, 2.1f, b[7]));
                d.pop();
            }
            if (d != null) d.end();
        }
    }
}
