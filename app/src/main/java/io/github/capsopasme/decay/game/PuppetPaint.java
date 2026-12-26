package io.github.capsopasme.decay.game;

/**
 * 皮影的画法：一片片刻花的驴皮，铆钉连着，几根签子从天上垂下来提着。
 * 出招之前，会打到的那一片先亮出来：在头上就滑过去，在脚下就跳过去；白的能弹开，红的弹不开。
 */
final class PuppetPaint {
    private static final int CREAM = 0xFFFFF6DE, GOLD = 0xFFFFCB45, INK = 0xFF2A1A30, SKIN = 0xFFFFE6CC, STEEL = 0xFFF2F8FF, WOOD = 0xFF9A3B2C;
    private static final int[] ROBE = {0, 0xFF2F86DC, 0xFFF0527A, 0xFF1FA57E, 0xFFE0392E, 0xFFF7A92A}, DEEP = {0, 0xFF1C4F9E, 0xFFB42858, 0xFF10705A, 0xFF93182A, 0xFFC4541E},
            TRIM = {0, 0xFFF2503C, 0xFF35C2B4, 0xFFFFD04A, 0xFF2A2140, 0xFFE5302E};

    static int tone(int kind) {
        return ROBE[kind];
    }

    private Mesh m;
    private Puppet p;
    private float time, ex, ey, tipX, tipY;
    private int robe, deep, trim;

    void draw(Mesh mesh, View v, Troupe t, Runner h, float time, float night) {
        m = mesh;
        this.time = time;
        for (Puppet q : t.all) if (q.live) warn(v, q);
        for (int i = Troupe.MOST - 1; i >= 0; i--) {
            p = t.all[i];
            if (!p.live) continue;
            robe = ROBE[p.kind];
            deep = DEEP[p.kind];
            trim = TRIM[p.kind];
            float x = v.sx(p.x, 0), y = v.sy(p.y, 0), k = p.size();
            float fade = p.state == Puppet.DEAD ? M.smooth(0.75f, 0.35f, p.t) : 1;
            if (p.state != Puppet.DEAD && p.state != Puppet.AIR && p.kind != Puppet.GONG) m.haze(x, y + 4, 62 * k, 9 * k, 0x50140A20);
            if (p.kind == Puppet.GONG && p.state != Puppet.DEAD) board(x, y);
            rods(x, y, k, fade);
            m.fade = fade;
            m.flat = p.big() ? 0xFFFFE27A : ThingPaint.RIM;
            m.grow = 4.2f / k;
            figure(x, y, k);
            m.flat = 0;
            if (p.flash > 0.02f) {
                m.tint = 0.85f * p.flash;
                m.tintTo = 0xFFFFFFFF;
            }
            figure(x, y, k);
            m.tint = 0;
            m.fade = 1;
            blow(v, p);
            meter(x, y, k, h);
        }
    }

    // ---------------------------------------------------------------- 预告和招式

    private static final float[] SPAN = {262, 225, 225, 210, 480, 0};

    /** 会打到哪一片，越临近越实 */
    private void warn(View v, Puppet p) {
        if (p.state != Puppet.WIND || p.kind == Puppet.GONG) {
            if (p.state == Puppet.WIND) { // 弓手瞄着他
                float u = p.t / p.wind, x = v.sx(p.x, 0) - 46, y = v.sy(p.y + 78, 0);
                m.line(x, y, x - 430, y + 185, 2 + 3 * u, 1, M.alpha(0xE0FF5A40, 0.3f + 0.7f * u), 0x00FF5A40);
            }
            return;
        }
        float u = M.smooth(0, 0.85f, p.t / p.wind), x = v.sx(p.x, 0), y = v.sy(p.y, 0), k = 0.8f + 0.2f * p.size(), r = SPAN[p.move] * k;
        boolean near = p.wind - p.t < Troupe.WINDOW;
        int on = p.move == Puppet.SLAM ? M.alpha(0xB0F02840, u) : M.alpha(near ? 0xD0FFFFFF : 0x90FFFDF0, u), off = on & 0xFFFFFF, edge = p.move == Puppet.SLAM ? M.alpha(0xFFE01E3C, u) : M.alpha(0xFFE86A4A, u * 0.85f);
        switch (p.move) {
            case Puppet.THRUST:
                m.quad(x - r, y - 90 * k - 3, x - 30, y - 90 * k - 22, x - 30, y - 90 * k + 22, x - r, y - 90 * k + 3, off, on, on, off);
                m.line(x - r, y - 90 * k, x - 30, y - 90 * k, 2, 5, off, edge);
                break;
            case Puppet.HIGH:
                fan(x - 10, y - 128 * k, r, 0.30f, on, off, edge);
                break;
            case Puppet.LOW:
                fan(x - 10, y - 10, r, 0.16f, on, off, edge);
                break;
            case Puppet.CHOP:
                m.push();
                m.at(x - 20, v.sy(p.y, 0) - 40 * k);
                m.arc(0, 0, r * 0.72f, 58 * u, M.PI * 0.78f, M.PI * 1.36f, true, M.alpha(on, 0.7f));
                m.arc(0, 0, r * 0.86f, 5, M.PI * 0.80f, M.PI * 1.34f, true, edge);
                m.pop();
                break;
            default: // 砸地：整片地都是
                m.haze(x - 60, y + 2, r, 30, on);
                for (int i = -3; i <= 3; i++) {
                    float px = x - 60 + i * r * 0.26f, tall = (26 + 14 * M.sin(time * 20 + i)) * u;
                    m.tri(px - 12, y + 2, px + 12, y + 2, px, y - tall, edge);
                }
        }
    }

    private void fan(float x, float y, float r, float flat, int on, int off, int edge) {
        m.push();
        m.at(x, y, 0, 1, flat);
        m.strip();
        for (int i = 0; i <= 14; i++) {
            float a = M.PI * (0.62f + 0.76f * i / 14f), c = M.cos(a), s = M.sin(a);
            m.pair(c * r * 0.25f, s * r * 0.25f, off, c * r, s * r, on);
        }
        m.arc(0, 0, r, 7, M.PI * 0.62f, M.PI * 1.38f, true, edge);
        m.pop();
    }

    /** 真打出来的那一下 */
    private void blow(View v, Puppet p) {
        if (p.state != Puppet.SWING || p.kind == Puppet.GONG) return;
        float u = M.clamp(p.t / 0.15f, 0, 1), k = 0.8f + 0.2f * p.size(), r = SPAN[p.move] * k, x = v.sx(p.x, 0), y = v.sy(p.y, 0), thin = 1 - u * u;
        int hot = trim, core = 0xFFFFFDF2;
        switch (p.move) {
            case Puppet.THRUST:
                float far = r * M.smooth(0, 0.3f, u), ty = y - 90 * k;
                m.quad(x - 30, ty - 20 * thin, x - far, ty - 1, x - far, ty + 1, x - 30, ty + 20 * thin, hot);
                m.quad(x - 50, ty - 9 * thin, x - far * 0.96f, ty - 1, x - far * 0.96f, ty + 1, x - 50, ty + 9 * thin, core);
                break;
            case Puppet.HIGH:
            case Puppet.LOW: {
                m.push();
                m.at(x - 10, p.move == Puppet.HIGH ? y - 128 * k : y - 12, 0, 1, p.move == Puppet.HIGH ? 0.30f : 0.16f);
                float to = M.PI * (1.6f - 1.05f * M.smooth(0, 0.6f, u)), from = Math.min(M.PI * 1.6f, to + M.PI * 0.75f);
                m.arc(0, 0, r * 0.86f, 84 * thin, to, from, true, hot);
                m.arc(0, 0, r * 0.92f, 40 * thin, to, from, true, core);
                m.pop();
                break;
            }
            case Puppet.CHOP: {
                float to = M.PI * (1.5f - 0.75f * M.smooth(0, 0.6f, u)), from = Math.min(M.PI * 1.5f, to + M.PI * 0.6f);
                m.arc(x - 20, y - 70 * k, r * 0.72f, 52 * thin, to, from, true, hot);
                m.arc(x - 20, y - 70 * k, r * 0.78f, 24 * thin, to, from, true, core);
                break;
            }
            default:
                for (int i = -5; i <= 5; i++) {
                    float d = Math.abs(i) / 5f, px = x - 60 + i * r * 0.18f, tall = 120 * (1 - 0.6f * d) * M.sin(M.PI * M.clamp(u * 1.5f - d * 0.5f, 0, 1));
                    m.tri(px - 17, y + 4, px + 17, y + 4, px + i * 5, y - tall, 0xFFE8303C);
                    m.tri(px - 8, y + 4, px + 8, y + 4, px + i * 4, y - tall * 0.66f, 0xFFFFE08A);
                }
        }
    }

    /** 头顶上：几条命、架势还剩多少 */
    private void meter(float x, float y, float k, Runner h) {
        if (p.state == Puppet.ENTER || p.state == Puppet.DEAD || p.state == Puppet.FLEE) return;
        int n = Puppet.HEALTH[p.kind];
        float cell = p.big() ? 17 : 13, half = n * cell / 2, top = y - (p.big() ? 236 : 204) * k;
        m.rect(x - half - 5, top - 9, x + half + 5, top + 13, 0xB0201428);
        for (int i = 0; i < n; i++) m.rect(x - half + i * cell + 1.5f, top - 5, x - half + (i + 1) * cell - 1.5f, top + 3, i < p.hp ? 0xFFF2483C : 0x50FFFFFF);
        if (p.kind == Puppet.GONG) return;
        float full = M.clamp(p.poise / Puppet.POISE[p.kind], 0, 1);
        m.rect(x - half, top + 6, x + half, top + 9.5f, 0x40FFFFFF);
        if (full > 0) m.rect(x - half * full, top + 6, x + half * full, top + 9.5f, 0xFFFFD24A);
        if (p.state == Puppet.STUN) for (int i = 0; i < 3; i++) { // 眼冒金星
            float a = time * 6 + i * M.TAU / 3;
            star(x + 34 * M.cos(a), y - 186 * k + 9 * M.sin(a), 9, 0xFFFFD24A);
        }
        if (p.state == Puppet.WIND && p.glinted && p.move != Puppet.SLAM) { // 刀光一闪：就是现在
            float u = M.clamp((p.wind - p.t) / Troupe.WINDOW, 0, 1), gx = x - 34, gy = y - 96 * k;
            star(x - tipX * k, y + tipY * k, 20 + 26 * u, 0xFFFFFFFF);
            m.arc(gx, gy, 22 + 66 * u, 5, 0, M.TAU, false, 0xFFFFFFFF);
            m.arc(gx, gy, 22 + 66 * u, 2.4f, 0, M.TAU, false, 0xFFE8385A);
        }
    }

    private void star(float x, float y, float r, int color) {
        for (int i = 0; i < 2; i++) {
            float dx = i == 0 ? r : 0, dy = i == 0 ? 0 : r, w = r * 0.18f;
            m.quad(x - dx, y - dy, x - (i == 0 ? 0 : w), y - (i == 0 ? w : 0), x + dx, y + dy, x + (i == 0 ? 0 : w), y + (i == 0 ? w : 0), color);
        }
    }

    /** 提着他的签子，往上隐没在天里 */
    private void rods(float x, float y, float k, float fade) {
        if (p.state == Puppet.DEAD) return;
        int on = M.alpha(0xA0FFF6DE, fade), off = on & 0xFFFFFF;
        float s = 8 * M.sin(time * 1.6f + p.seed * 9);
        m.line(x + 4 * k, y - 140 * k, x + 70 + s, y - 640, 2.4f, 1.4f, on, off);
        m.line(x - 44 * k, y - 100 * k, x - 6 + s, y - 640, 2, 1.2f, on, off);
        m.line(x + 26 * k, y - 96 * k, x + 130 + s, y - 640, 2, 1.2f, on, off);
    }

    /** 弓手脚下那块云板 */
    private void board(float x, float y) {
        for (int i = 0; i < 5; i++) m.oval(x + (i - 2) * 25, y + 13 - (i % 2) * 4, 24, 14, CREAM, 0xFFE3D3BC);
        m.oval(x, y + 5, 60, 8, 0xFFFFFFFF, CREAM);
        for (int i = -1; i <= 1; i++) m.arc(x + i * 34, y + 14, 8, 2.4f, -2.6f, 2, true, 0xFFE05A48);
    }

    // ---------------------------------------------------------------- 身子（局部坐标：脚下是原点，x 正向是他面朝的一边）

    private int part;

    private void open() {
        m.push();
        part++;
        if (p.state != Puppet.DEAD) return;
        float a = M.hash(part * 7 + (int) (p.seed * 99)) * M.TAU, far = 330 * p.t * (0.5f + M.hash(part * 3 + 5));
        m.at(M.cos(a) * far, -70 + M.sin(a) * far * 0.8f, (M.hash(part * 5 + 1) - 0.5f) * 16 * p.t, 1, 1);
        m.at(0, 70);
    }

    private void limb(float x, float y, float deg, float len, float w0, float w1, int color) {
        float a = deg * M.PI / 180;
        ex = x + M.sin(a) * len;
        ey = y + M.cos(a) * len;
        m.rod(x, y, ex, ey, w0, w1, color);
    }

    private void rivet(float x, float y) {
        if (m.flat != 0) return;
        m.disc(x, y, 3.8f, GOLD);
        m.disc(x, y, 1.6f, INK);
    }

    private void figure(float x, float y, float k) {
        float[] q = p.q;
        part = 0;
        m.push();
        m.at(x, y, 0, -k, k);
        float sink = M.clamp(q[Puppet.SINK], -10, 40), hy = -80 + sink, give = (float) Math.toDegrees(Math.acos(M.clamp((80 - Math.max(0, sink)) / 80, 0.2f, 1)));
        if (Math.abs(q[Puppet.TURN]) > 0.5f) {
            m.at(0, hy, q[Puppet.TURN] * M.PI / 180, 1, 1);
            m.at(0, -hy);
        }
        float lean = q[Puppet.LEAN] * M.PI / 180, nx = M.sin(lean) * 50, ny = hy - M.cos(lean) * 50;
        float fly = 7 * M.sin(time * 9 + p.seed * 9);
        // 后背的靠旗
        for (int i = 0; i < 4 && p.kind == Puppet.JIANG; i++) {
            if (i >= p.flags) continue;
            open();
            float a = (200 + i * 19) * M.PI / 180, fx = nx - 8 + M.sin(a) * 104, fy = ny + 14 + M.cos(a) * 104;
            m.line(nx - 6, ny + 16, fx, fy, 3.6f, 2.4f, WOOD, WOOD);
            float bx = nx - 6 + M.sin(a) * 42, by = ny + 16 + M.cos(a) * 42;
            m.quad(fx, fy, bx, by, bx - 36 + fly * 0.4f, by + 4, fx - 46 + fly, fy + 22 + fly * 0.4f, i % 2 == 0 ? trim : 0xFF1F9E8C, i % 2 == 0 ? trim : 0xFF1F9E8C, GOLD, GOLD);
            m.disc((fx + bx) / 2 - 15, (fy + by) / 2 + 6, 7, CREAM);
            m.pop();
        }
        // 后臂
        open();
        arm(nx - 9, ny + 12, q[Puppet.BA], q[Puppet.BB], M.mix(deep, INK, 0.18f), true);
        m.pop();
        // 后腿
        open();
        leg(-7, hy, q[Puppet.BL] + give, q[Puppet.BK] - give, M.mix(deep, INK, 0.25f));
        m.pop();
        // 后襟
        open();
        skirt(-8, hy - 6, -0.42f - fly * 0.012f, M.mix(deep, INK, 0.12f), deep);
        m.pop();
        open();
        leg(6, hy, q[Puppet.FL] + give, q[Puppet.FK] - give, deep);
        m.pop();
        // 身子
        open();
        m.push();
        m.at(0, hy, lean, 1, 1);
        float wide = p.kind == Puppet.HUA ? 1.34f : p.kind == Puppet.JIANG ? 1.2f : 1;
        m.quad(-19 * wide, -52, 17 * wide, -52, 15 * wide, 6, -16 * wide, 6, robe, robe, deep, deep);
        m.oval(-2, -48, 22 * wide, 11, robe, robe);
        m.oval(1, 2, 18 * wide, 9, deep, deep);
        m.rect(-17 * wide, -10, 17 * wide, -1, trim); // 腰带
        m.disc(11 * wide, -6, 6.5f, GOLD);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) { // 刻花
            float gx = (-10 + j * 10 + (i % 2) * 4) * wide, gy = -42 + i * 11;
            m.arc(gx, gy, 5, 2.2f, 0.2f, M.PI - 0.2f, true, i % 2 == 0 ? GOLD : CREAM);
        }
        if (p.kind == Puppet.JIANG || p.kind == Puppet.HUA) { // 护心镜
            m.disc(7, -30, 10, GOLD);
            m.disc(7, -30, 6.5f, CREAM);
        }
        m.pop();
        m.pop();
        // 前襟
        open();
        skirt(6, hy - 5, 0.20f - fly * 0.010f, robe, deep);
        m.pop();
        // 头
        open();
        m.push();
        m.at(nx, ny, lean + q[Puppet.HEAD] * M.PI / 180, 1, 1);
        head(fly);
        m.pop();
        m.pop();
        // 前臂和兵器
        open();
        arm(nx + 7, ny + 12, q[Puppet.FA], q[Puppet.FB], robe, false);
        m.pop();
        m.pop();
    }

    private void leg(float x, float y, float a, float b, int cloth) {
        limb(x, y, a, 40, 19, 14, cloth);
        float kx = ex, ky = ey;
        limb(kx, ky, b, 30, 13, 11, M.mix(cloth, CREAM, 0.12f));
        float fx = ex, fy = ey;
        m.rod(kx + (fx - kx) * 0.45f, ky + (fy - ky) * 0.45f, fx, fy, 14, 13, INK); // 厚底靴
        m.push();
        m.at(fx, fy, -(b * 0.4f) * M.PI / 180, 1, 1);
        m.quad(-8, -4, 8, -4, 19, 6, -8, 6, INK);
        m.quad(-9, 5, 19, 5, 18, 12, -8, 12, CREAM);
        m.pop();
        rivet(kx, ky);
    }

    /** 靠腿：一片刻了鱼鳞的下甲 */
    private void skirt(float x, float y, float a, int c0, int c1) {
        m.push();
        m.at(x, y, -a, 1, 1);
        float w = p.kind == Puppet.HUA || p.kind == Puppet.JIANG ? 1.3f : 1;
        m.quad(-12 * w, 0, 13 * w, 0, 20 * w, 48, -18 * w, 48, c0, c0, c1, c1);
        m.tri(-18 * w, 47, 20 * w, 47, 1, 58, c1);
        m.line(-17 * w, 46, 19 * w, 46, 4, trim);
        for (int i = 0; i < 2; i++) for (int j = 0; j < 3; j++) m.arc((-10 + j * 10) * w, 14 + i * 14, 5.4f, 2.2f, 0.2f, M.PI - 0.2f, true, GOLD);
        m.pop();
    }

    private void head(float fly) {
        // 翎子：两根长长的野鸡翎
        if (p.kind == Puppet.WU || p.kind == Puppet.DAO || p.kind == Puppet.JIANG) for (int i = 0; i < 2; i++) {
            float s = i * 16, far = p.kind == Puppet.WU ? 0.75f : 1;
            m.bend(-2, -34, -34 * far - s * 0.5f, -104 * far + s, -96 * far + fly, -78 * far + s * 2 + fly, 6, 2, i == 0 ? 0xFFC8643A : 0xFFE09A4A);
            if (m.flat == 0) for (int j = 1; j < 6; j++) {
                float u = j / 6f, w = 1 - u, bx = w * w * -2 + 2 * w * u * (-34 * far - s * 0.5f) + u * u * (-96 * far + fly), by = w * w * -34 + 2 * w * u * (-104 * far + s) + u * u * (-78 * far + s * 2 + fly);
                m.disc(bx, by, 2.4f, INK);
            }
        }
        int face = p.kind == Puppet.HUA ? 0xFFF7F2EA : p.kind == Puppet.JIANG ? 0xFFD8402E : SKIN;
        m.line(0, 4, 0, -8, 13, face);
        m.oval(1, -20, 17, 19, face, face);
        m.tri(15, -24, 24, -15, 14, -12, face); // 鼻子
        if (p.kind == Puppet.HUA) { // 脸谱：黑白分明
            m.quad(-4, -34, 17, -32, 18, -20, 2, -22, INK);
            m.bend(4, -14, 12, -8, 17, -12, 4, 2, INK);
            m.oval(9, -30, 4, 6, 0xFFE0392E, 0xFFE0392E);
        } else if (p.kind == Puppet.DAO || p.kind == Puppet.WU) m.oval(9, -19, 8, 7, 0x90F2708A, 0x40F2708A); // 腮红
        m.bend(3, -29, 10, -33, 18, -29, 3.4f, 1.6f, p.kind == Puppet.HUA ? CREAM : INK);
        m.quad(4, -23, 11, -26, 17, -22, 11, -20, CREAM);
        m.disc(12, -23, 2.6f, INK);
        m.line(12, -10, 18, -11, 2.6f, 0xFFC02838);
        if (p.kind == Puppet.HUA || p.kind == Puppet.JIANG) { // 髯口
            float l = p.kind == Puppet.JIANG ? 48 : 38;
            for (int i = 0; i < 5; i++) m.bend(-4 + i * 5, -10, 0 + i * 5, 8, -8 + i * 6 + fly * 0.5f, l - i * 2, 9, 2, i % 2 == 0 ? INK : 0xFF4A3558);
        }
        // 盔头
        if (p.kind == Puppet.JIANG) {
            m.shape(HELM, GOLD, 0xFFE8902A);
            m.line(-17, -34, 19, -33, 5, trim);
            m.disc(2, -58, 8, trim);
            for (int i = 0; i < 4; i++) m.disc(-12 + i * 9, -40, 3.2f, CREAM);
            m.bend(-14, -30, -24, -14, -20 + fly * 0.4f, 8, 9, 4, trim);
        } else if (p.kind == Puppet.HUA) {
            m.shape(HELM, INK, 0xFF4A3558);
            m.line(-17, -34, 19, -33, 5, GOLD);
            for (int i = 0; i < 3; i++) m.disc(-9 + i * 10, -50 + Math.abs(i - 1) * 4, 7.5f, trim == INK ? GOLD : i == 1 ? 0xFFE0392E : GOLD);
        } else if (p.kind == Puppet.GONG) {
            m.quad(-26, -34, 24, -34, 6, -56, -8, -56, deep, deep, robe, robe);
            m.disc(-1, -57, 5, trim);
            m.bend(-14, -30, -26, -16, -28 + fly, 4, 6, 2, trim);
        } else {
            m.oval(-2, -36, 19, 13, deep, deep);
            for (int i = 0; i < 5; i++) { // 绒球
                float a = M.PI * (1.12f + i * 0.19f);
                m.disc(-1 + M.cos(a) * 21, -35 + M.sin(a) * 18, 7.4f, i % 2 == 0 ? trim : CREAM);
            }
            m.disc(3, -37, 5.5f, GOLD);
            m.bend(-15, -28, -30, -12, -26 + fly, 12, 6, 2, trim);
        }
    }

    private static final float[] HELM = {-18, -30, -17, -46, -6, -58, 8, -58, 18, -46, 20, -31, 2, -34};

    private void arm(float x, float y, float a, float b, int cloth, boolean back) {
        limb(x, y, a, 28, 17, 13, cloth);
        float jx = ex, jy = ey;
        limb(jx, jy, b, 26, 12, 9, M.mix(cloth, CREAM, 0.15f));
        float hx = ex, hy = ey;
        m.line(hx - (hx - jx) * 0.3f, hy - (hy - jy) * 0.3f, hx, hy, 12, trim);
        rivet(x, y);
        rivet(jx, jy);
        float w = p.q[Puppet.ARM];
        if (!back) weapon(hx, hy, w, false);
        else if (p.kind == Puppet.DAO || p.kind == Puppet.HUA) weapon(hx, hy, w - 26, true);
        m.disc(hx, hy, 6.5f, SKIN);
    }

    private void weapon(float x, float y, float deg, boolean back) {
        float a = deg * M.PI / 180, s = M.sin(a), c = M.cos(a);
        m.push();
        m.at(x, y, M.PI / 2 - a, 1, 1); // 之后 x 正向就是兵器指的方向
        float reach;
        switch (p.kind) {
            case Puppet.WU:
                reach = 118;
                m.line(-62, 0, 96, 0, 6, WOOD);
                for (int i = 0; i < 4; i++) m.bend(90, 0, 84, 9, 70 - i * 3, 14 + i * 5 + 4 * M.sin(time * 11 + i), 7, 2, i % 2 == 0 ? trim : 0xFFC8283A);
                m.quad(92, 0, 104, -9, 128, 0, 104, 9, STEEL);
                m.line(94, 0, 124, 0, 2, 0xFF9AB4D0);
                break;
            case Puppet.DAO:
                reach = 74;
                m.line(-10, 0, 10, 0, 7, WOOD);
                m.disc(9, 0, 6, GOLD);
                m.quad(12, -5, 50, -12, 80, -4, 60, 6, back ? 0xFFD4E2F2 : STEEL);
                m.quad(12, -5, 60, 6, 40, 8, 12, 5, 0xFFB4C8E0);
                m.bend(-8, 0, -22, 8, -26, 24 + 5 * M.sin(time * 9), 5, 2, trim);
                break;
            case Puppet.HUA:
                reach = 62;
                m.line(-14, 0, 38, 0, 8, WOOD);
                m.disc(54, 0, 23, back ? 0xFFE09A2A : GOLD);
                for (int i = -1; i <= 1; i++) m.arc(54, 0, 9 + Math.abs(i) * 7, 3, 1.2f, M.PI * 2 - 1.2f, true, 0xFFB8641E);
                m.oval(48, -9, 8, 5, 0xC0FFFFFF, 0x40FFFFFF);
                break;
            case Puppet.GONG: {
                reach = 30;
                m.bend(-2, -48, 30, 0, -2, 48, 6, 6, WOOD);
                boolean drawn = p.state == Puppet.WIND;
                float pull = drawn ? -34 * M.smooth(0, 0.7f, p.t / p.wind) : 0;
                m.line(-2, -48, pull, 0, 1.8f, CREAM);
                m.line(pull, 0, -2, 48, 1.8f, CREAM);
                if (drawn) {
                    m.line(pull, 0, 36, 0, 4, trim);
                    m.tri(34, -6, 34, 6, 50, 0, STEEL);
                }
                break;
            }
            default:
                reach = 112;
                m.line(-66, 0, 76, 0, 8, 0xFF7A2A3A);
                m.disc(72, 0, 9, GOLD);
                m.shape(BLADE, STEEL, 0xFFB4C8E0);
                m.bend(70, 2, 60, 16, 44, 26 + 5 * M.sin(time * 8), 8, 2, trim);
                m.tri(-64, -7, -64, 7, -84, 0, STEEL);
        }
        m.pop();
        if (!back) {
            tipX = x + s * reach;
            tipY = y + c * reach;
        }
    }

    private static final float[] BLADE = {74, 6, 78, -8, 92, -16, 110, -30, 138, -34, 126, -12, 108, 4, 90, 10};
}
