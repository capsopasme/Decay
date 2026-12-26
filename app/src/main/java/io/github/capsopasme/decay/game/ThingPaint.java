package io.github.capsopasme.decay.game;

/**
 * 路上那些东西的画法。满幅画里只有它们用正红、明黄、孔雀蓝，还都描了一圈边，边的颜色就是意思：
 * 奶白的能斩，深红的只能躲，金的拿了有好处。
 */
final class ThingPaint {
    private static final int GOLD = 0xFFFFCF4A, RED = 0xFFF04A38, DEEP = 0xFFB4202C, CREAM = 0xFFFFF4DC, INK = 0xFF2B1A34;

    private float night, time;
    /** 秋天满山都是橙的，灯换成正红的 */
    private boolean fall;

    void draw(Mesh m, View v, Things things, float left, float right, float time, float night, boolean fall) {
        this.fall = fall && night < 0.5f;
        this.night = night;
        this.time = time;
        for (Thing o : things.all) {
            if (!o.live || o.kind == Thing.PEARL || o.kind == Thing.HEAD) continue;
            float x = v.sx(o.x, 0), y = v.sy(o.y, 0);
            if (o.kind == Thing.FOE || o.kind == Thing.CUE || x < left - 260 || x > right + 260) continue;
            if (!o.done && o.kind != Thing.CROW) {
                m.flat = o.stern() ? RIM_BAD : o.boon() ? RIM_GOOD : RIM;
                m.grow = o.stern() ? 5 : 4;
                m.push();
                m.at(x, y);
                one(m, v, o);
                m.pop();
                m.flat = 0;
            }
            m.push();
            m.at(x, y);
            one(m, v, o);
            m.pop();
        }
    }

    static final int RIM = 0xFFFFFAEC, RIM_BAD = 0xFFA80F2E, RIM_GOOD = 0xFFFFD23C;

    private int dim(int c, int dark) {
        return M.mix(c, dark, night * 0.45f);
    }

    private void one(Mesh m, View v, Thing o) {
        switch (o.kind) {
            case Thing.LANTERN:
                lantern(m, o);
                break;
            case Thing.KITE:
                kite(m, o);
                break;
            case Thing.BULB:
                bulb(m, o, v.sy(o.root, 0) - v.sy(o.y, 0));
                break;
            case Thing.BELL:
                bell(m, o, v.sy(o.root, 0) - v.sy(o.y, 0));
                break;
            case Thing.TALISMAN:
                talisman(m, v, o);
                break;
            case Thing.ROOSTER:
                rooster(m, o);
                break;
            case Thing.TIGER:
                tiger(m, o);
                break;
            case Thing.BALL:
                m.haze(0, o.h - 2, 40, 7, 0x40200A30);
                ribbons(m, o);
                pearl(m, 0, 0, 38, o.clock);
                break;
            case Thing.CRACKER:
                cracker(m, o, v.sy(o.root, 0) - v.sy(o.y, 0));
                break;
            case Thing.DOOR:
                door(m, o);
                break;
            case Thing.ROCKET:
                rocket(m, 0, 0, 0, time, false);
                break;
            case Thing.PEACH:
                peach(m, o);
                break;
            case Thing.GIFT:
                gift(m, o);
                break;
            case Thing.TOMB:
                tomb(m, o);
                break;
            case Thing.STAKES:
                stakes(m, o);
                break;
            case Thing.BEAM:
                beam(m, o);
                break;
            case Thing.CROW:
                crow(m, o);
                break;
            case Thing.SPOUT:
                spout(m, o);
                break;
            case Thing.ARROW:
                arrow(m, o);
                break;
            default:
                break;
        }
    }

    /** 孔明灯：里头一团火，从下往上透亮 */
    private static final float[] LAMP = {-20, 38, -33, 6, -31, -22, -14, -41, 14, -41, 31, -22, 33, 6, 20, 38};

    private void lantern(Mesh m, Thing o) {
        float lean = 0.10f * M.sin(o.age * 1.3f + o.seed * 6), beat = 0.85f + 0.15f * M.sin(time * 9 + o.seed * 30);
        m.haze(0, 8, 92, 92, M.alpha(0x66FFC44A, (0.5f + 0.5f * night) * beat));
        m.push();
        m.at(0, 0, lean, 1, 1);
        m.shape(LAMP, fall ? 0xFFE8264A : o.seed < 0.5f ? 0xFFFF7A3A : 0xFFFF5F55, fall ? 0xFFFFC27A : 0xFFFFE07A);
        m.bend(-14, -38, -20, 0, -12, 37, 2, 2, 0x70C8451E);
        m.bend(14, -38, 20, 0, 12, 37, 2, 2, 0x70C8451E);
        m.oval(0, 24, 13 * beat, 15 * beat, 0xFFFFFBE0, 0xFFFFE890);
        m.oval(0, 38, 20, 5, 0xFFD8602A, 0xFFB04420);
        m.oval(0, 37, 12, 3, 0xFFFFF0A0, 0xFFFFF0A0);
        m.rect(-7, -20, 7, 4, 0xFFFFF2C8, 0xFFFFE6A0);
        m.line(-3.5f, -14, 3.5f, -14, 2, 0xFFD8402A);
        m.line(0, -17, 0, 0, 2, 0xFFD8402A);
        m.line(-4, -6, 4, -6, 2, 0xFFD8402A);
        m.pop();
    }

    /** 沙燕：剪刀尾、宽翅膀，肚子上画着花 */
    private static final float[] WING = {0, -13, 26, -27, 52, -28, 66, -17, 56, -2, 34, 3, 12, 9, 0, 9};
    private static final float[] SWALLOW = {0, -27, 11, -19, 13, 0, 9, 19, 0, 25, -9, 19, -13, 0, -11, -19};

    private void kite(Mesh m, Thing o) {
        int which = (int) (o.root * 0.37f + o.seed * 40) % 3, body = which == 0 ? 0xFF1F6FD0 : which == 1 ? 0xFFE8434A : 0xFF17967E, pale = M.mix(body, 0xFFFFFFFF, 0.45f);
        float tilt = -0.20f + 0.16f * M.sin(o.age * 2.4f + o.seed * 7);
        m.bend(-4, 22, -70, 150, -190, 210, 1.4f, 0.6f, 0x90FFFFFF); // 线
        m.push();
        m.at(0, 0, tilt, 1, 1);
        for (int s = -1; s <= 1; s += 2) { // 尾
            float w = 6 * M.sin(o.age * 6 + s);
            m.bend(s * 4, 18, s * 13, 38, s * 25 + w, 62, 14, 4, body);
            m.bend(s * 25 + w, 62, s * 24 + w * 2, 82, s * 30 + w * 3, 104, 4, 1, GOLD);
        }
        for (int s = -1; s <= 1; s += 2) {
            m.push();
            m.at(0, 0, 0, s, 1 + 0.06f * M.sin(o.age * 8));
            m.shape(WING, body, M.mix(body, 0xFF101038, 0.25f));
            m.oval(43, -15, 13, 8, pale, pale);
            m.disc(43, -15, 5, GOLD);
            m.oval(23, -10, 7, 5, CREAM, CREAM);
            m.pop();
        }
        m.shape(SWALLOW, M.mix(body, 0xFF101038, 0.35f), body);
        m.oval(0, 6, 8, 12, CREAM, pale);
        m.disc(0, 5, 4.5f, RED);
        m.disc(-5, -17, 4.2f, 0xFFFFFFFF);
        m.disc(5, -17, 4.2f, 0xFFFFFFFF);
        m.disc(-4.5f, -17, 2, INK);
        m.disc(5.5f, -17, 2, INK);
        m.tri(-3, -25, 3, -25, 0, -33, GOLD);
        m.pop();
    }

    private void bulb(Mesh m, Thing o, float up) {
        m.push();
        m.at(0, up, o.sway + 0.08f * M.sin(time * 1.8f + o.seed * 9), 1, 1);
        m.line(0, 0, 0, -up - 24, 2.4f, 0xFF8A5A30);
        m.at(0, -up);
        m.haze(0, 0, 74, 74, M.alpha(0x60FF9A4A, 0.4f + 0.6f * night));
        m.oval(0, 0, 33, 27, 0xFFFF6A4A, 0xFFD8262E);
        m.arc(0, 0, 23, 2.4f, 0, M.TAU, false, 0x60FFD070);
        m.oval(0, 0, 11, 26, 0xFFFF9A6A, 0xFFF0503C);
        m.rect(-13, -31, 13, -23, GOLD, 0xFFE8A030);
        m.rect(-13, 23, 13, 31, GOLD, 0xFFE8A030);
        for (int i = -1; i <= 1; i++) m.line(i * 5, 31, i * 6 + 4 * M.sin(time * 4 + o.seed * 9), 52, 3.4f, 1.6f, RED, DEEP);
        m.pop();
    }

    private static final float[] CHIME = {-17, -32, 17, -32, 23, 10, 26, 33, 13, 27, 0, 24, -13, 27, -26, 33, -23, 10};

    private void bell(Mesh m, Thing o, float up) {
        int wood = dim(0xFFD8442E, 0xFF5A2A80);
        m.rect(-190, up - 13, 190, up + 9, M.mix(wood, 0xFFFFFFFF, 0.18f), wood);
        m.rect(-190, up - 5, 190, up - 1, GOLD);
        if (o.note > 0) { // 架子的两头
            float s = o.note == 1 ? -1 : 1;
            m.rect(s * 190 - 13, up - 34, s * 190 + 13, up + 900, wood, M.mix(wood, 0xFF401028, 0.4f));
            m.bend(s * 190, up - 24, s * 232, up - 34, s * 240, up - 66, 20, 5, GOLD);
        }
        m.push();
        m.at(0, up, o.sway, 1, 1);
        m.line(0, 0, 0, -up - 30, 5, 0xFF8A5030);
        m.at(0, -up);
        if (!o.done) m.haze(0, 0, 62, 62, 0x70FFE890);
        int hi = o.done ? 0xFFFFF6D8 : 0xFFFFDF7A, lo = o.done ? 0xFFF0C878 : 0xFFE08A2A;
        m.shape(CHIME, 1, hi, lo);
        int cut = 0xFFB0561E;
        m.line(-19, -14, 19, -14, 3, cut);
        m.line(-22, 6, 22, 6, 3, cut);
        for (int i = -1; i <= 1; i++) {
            m.disc(i * 11, -5, 3.4f, cut);
            m.disc(i * 12, 15, 3.4f, cut);
        }
        m.pop();
    }

    private void talisman(Mesh m, View v, Thing o) {
        float a = 0.12f * M.sin(o.age * 2 + o.seed * 9), hot = 0;
        if (o.step == 1) {
            hot = M.clamp(o.clock / 0.62f, 0, 1);
            a = M.lerp(a, M.PI / 2, M.smooth(0, 0.4f, hot));
            float ty = v.sy(o.vy, 0) - v.sy(o.y, 0), far = 640; // 盯住的那条线
            float blink = o.clock > 0.42f ? (int) (o.clock * 40) % 2 : 0.45f;
            m.line(-30, 0, -far, ty, 2 + 4 * hot, 1, M.alpha(0xD0FF4A30, blink), 0x00FF4A30);
        } else if (o.step == 2) {
            a = (float) Math.atan2(-o.vy, o.vx) + M.PI * 1.5f;
            for (int i = 1; i < 6; i++) m.oval(-o.vx * 0.024f * i, o.vy * 0.024f * i, 22 - i * 3, 13 - i * 1.6f, M.alpha(0xB0FFD24A, 1 - i / 6f), M.alpha(0xB0FF6A30, 1 - i / 6f));
        }
        m.haze(0, 0, 62 + 20 * hot, 62 + 20 * hot, M.alpha(0x80FFE060, 0.45f + 0.55f * hot));
        m.push();
        m.at(0, 0, a, 1.12f, 1.12f);
        float w = 2.5f * M.sin(time * 6 + o.seed * 9);
        m.quad(-15, -31, 15, -31, 15 + w, 31, -15 + w, 31, 0xFFFFE468, 0xFFFFD640, 0xFFFFBE30, 0xFFFFD040);
        m.rect(-15, -31, 15, -25, RED);
        m.line(0, -21, 0, 20, 3, 0xFFD8262E);
        m.line(-8, -15, 8, -15, 3, 0xFFD8262E);
        m.line(-9, -5, 9, -5, 3, 0xFFD8262E);
        m.arc(0, 7, 7, 3, 0, M.TAU, false, 0xFFD8262E);
        m.bend(0, 19, 11, 23, 1 + w, 28, 3, 1.5f, 0xFFD8262E);
        m.pop();
    }

    private static final float[] HEN = {-25, -18, -10, -8, 12, -9, 25, 3, 22, 21, 6, 31, -14, 28, -27, 10};

    /** 公鸡面朝左边（冲着他），吸气时胸脯鼓起来，叫的时候脖子一伸 */
    private void rooster(Mesh m, Thing o) {
        float puff = o.step == 1 ? M.smooth(0, 0.5f, o.clock) : 0, cry = o.step == 2 ? M.smooth(0.7f, 0.05f, o.clock) : 0, bob = 1.5f * M.sin(o.age * 5);
        float quake = puff > 0.5f ? 1.6f * M.sin(time * 60) : 0;
        m.haze(0, 36, 40, 7, 0x40200A30);
        m.push();
        m.at(quake, 0);
        int leg = 0xFFF2A030;
        m.line(-3, 22, -5, 36, 4, leg);
        m.line(8, 22, 9, 36, 4, leg);
        m.line(-12, 36, 0, 36, 3, leg);
        m.line(2, 36, 14, 36, 3, leg);
        int[] plume = PLUME;
        for (int i = 0; i < 6; i++) { // 尾羽
            float t = i / 5f, s = 4 * M.sin(o.age * 4 + i);
            m.bend(17, 6, 42 - 6 * t + s, -46 + 34 * t, 60 - 4 * t + s, -18 + 42 * t, 13, 3, plume[i]);
        }
        float k = 1 + 0.20f * puff;
        m.push();
        m.at(0, 8, 0, k, k);
        m.at(0, -8);
        m.shape(HEN, 0xFFFFFFFF, 0xFFFFDFA8);
        m.bend(0, 4, 14, 14, 24, 2, 17, 3, 0xFFF0824A);
        m.bend(2, 10, 12, 19, 20, 9, 9, 2, 0xFFB8403A);
        m.pop();
        // 脖子和头
        float hx = -24 - 13 * cry - 3 * puff, hy = -34 + bob + 7 * cry - 7 * puff;
        m.bend(-12, 6, -26 * k, -10, hx + 4, hy + 6, 27 * k, 17, 0xFFFFC04A);
        m.bend(-15, 10, -23 * k, -5, hx + 3, hy + 10, 13 * k, 8, 0xFFF08A3A);
        m.disc(hx, hy, 12.5f, 0xFFFFF6E6);
        for (int i = 0; i < 3; i++) m.disc(hx - 5 + i * 7, hy - 14 - (i == 1 ? 4 : 0), 6, RED);
        m.oval(hx - 6, hy + 14, 4.5f, 8, RED, DEEP);
        float gape = 9 * cry;
        m.tri(hx - 9, hy - 4 - gape * 0.4f, hx - 9, hy + 3, hx - 26, hy - 1 - gape, leg);
        m.tri(hx - 9, hy + 1, hx - 9, hy + 7 + gape * 0.4f, hx - 22, hy + 4 + gape, 0xFFD88020);
        m.disc(hx - 3, hy - 3, 3.2f, INK);
        m.line(hx - 9, hy - 9, hx + 2, hy - 6, 2.6f, INK); // 瞪着眼
        m.pop();
        if (puff > 0) m.arc(hx - 18, hy, 26 + 16 * (1 - puff), 3, 0, M.TAU, false, M.alpha(0xFFFF6A30, puff * 0.8f));
    }

    private static final int[] PLUME = {0xFF1FA88C, 0xFF1F7FD8, 0xFF5A4AC8, 0xFF1FA88C, 0xFF1F7FD8, 0xFFE8584A};
    private static final float[] TIGER = {-40, -4, -30, -24, 0, -29, 28, -22, 40, 0, 34, 20, 0, 27, -32, 22};

    private void tiger(Mesh m, Thing o) {
        float air = o.step == 2 ? 1 : 0, crouch = o.step == 1 ? M.smooth(0, 0.35f, o.clock) : 0;
        float kx = 1 + 0.14f * crouch + 0.10f * air, ky = 1 - 0.24f * crouch;
        if (air < 0.5f) m.haze(0, 34, 50, 8, 0x40200A30);
        m.push();
        m.at(0, 34 * (1 - ky), air * M.clamp(-o.vy / 1900, -0.5f, 0.5f), kx, ky);
        int fur = 0xFFFFB52E, dark = 0xFFF0861E, blue = 0xFF2A6FD8;
        // 尾巴、四条短腿
        m.bend(34, 2, 62, -10, 54, -40 + 6 * M.sin(o.age * 6), 13, 9, dark);
        m.disc(54, -40 + 6 * M.sin(o.age * 6), 7, INK);
        for (int i = 0; i < 4; i++) {
            float lx = -27 + i * 18, kick = air * (i < 2 ? -13 : 13);
            m.rod(lx, 14, lx + kick, 29, 15, 14, i % 2 == 0 ? fur : dark);
            m.disc(lx + kick - 2, 31, 7, CREAM);
        }
        m.shape(TIGER, fur, dark);
        for (int i = 0; i < 3; i++) m.bend(8 + i * 11, -25 + i * 3, 13 + i * 10, -12, 8 + i * 11, -2, 5, 1, INK);
        m.disc(22, 9, 9, RED); // 屁股上绣朵花
        for (int i = 0; i < 5; i++) m.disc(22 + M.cos(i * 1.257f) * 9, 9 + M.sin(i * 1.257f) * 9, 5, 0xFFFF8AA0);
        m.disc(22, 9, 4, GOLD);
        // 大脑袋
        m.push();
        m.at(-28, -10, 0.06f * M.sin(o.age * 3), 1, 1);
        m.disc(-19, -27, 11, fur);
        m.disc(19, -27, 11, fur);
        m.disc(-19, -27, 6, 0xFFFF8AA0);
        m.disc(19, -27, 6, 0xFFFF8AA0);
        m.oval(0, 0, 34, 31, 0xFFFFC94E, fur);
        m.line(-8, -23, 8, -23, 3.4f, INK); // 王
        m.line(-6, -17, 6, -17, 3.4f, INK);
        m.line(-8, -11, 8, -11, 3.4f, INK);
        m.line(0, -23, 0, -11, 3.4f, INK);
        for (int s = -1; s <= 1; s += 2) {
            m.oval(s * 15, -2, 11, 11, 0xFFFFFFFF, 0xFFF0F4FF);
            m.disc(s * 15 - 3, -1, 5.5f + 1.5f * crouch, INK);
            m.disc(s * 15 - 5, -4, 2, 0xFFFFFFFF);
            m.bend(s * 27, -15, s * 15, -21, s * 5, -11, 4.5f, 2, blue);
            m.line(s * 14, 13, s * 38, 9, 2, INK);
            m.line(s * 14, 17, s * 37, 19, 2, INK);
        }
        m.oval(0, 14, 15, 11, CREAM, 0xFFFFE6C0);
        m.oval(0, 8, 6, 4.4f, RED, DEEP);
        if (air > 0) {
            m.oval(0, 20, 10, 8, 0xFFB01C2C, 0xFF7A1020);
            m.tri(-8, 14, -3, 14, -5.5f, 20, 0xFFFFFFFF);
            m.tri(8, 14, 3, 14, 5.5f, 20, 0xFFFFFFFF);
        } else m.arc(0, 13, 8, 2.6f, 0.3f, M.PI - 0.3f, true, INK);
        m.pop();
        m.pop();
    }

    /** 绣球：一瓣红一瓣金一瓣蓝，滚起来看得见花 */
    static void pearl(Mesh m, float x, float y, float r, float spin) {
        m.push();
        m.at(x, y, spin, 1, 1);
        m.disc(0, 0, r, 0xFFE8383A);
        for (int i = 0; i < 6; i++) {
            float t = i * M.TAU / 6, c = M.cos(t), s = M.sin(t);
            int q = i % 3 == 0 ? 0xFFFFD04A : i % 3 == 1 ? 0xFF2F8FE8 : 0xFFFF86A4;
            m.oval(c * r * 0.62f, s * r * 0.62f, r * 0.33f, r * 0.33f, q, q);
            m.disc(c * r * 0.62f, s * r * 0.62f, r * 0.15f, 0xFFFFFFFF);
        }
        m.disc(0, 0, r * 0.32f, 0xFFFFD04A);
        m.disc(0, 0, r * 0.17f, 0xFFE8383A);
        m.arc(0, 0, r * 0.97f, r * 0.10f, 0, M.TAU, false, 0xFFFFD86A);
        m.pop();
        m.oval(x - r * 0.3f, y - r * 0.42f, r * 0.34f, r * 0.2f, 0x70FFFFFF, 0x10FFFFFF);
    }

    private void ribbons(Mesh m, Thing o) {
        float back = o.vx > 0 ? -1 : 1;
        for (int i = 0; i < 3; i++) m.bend(0, 0, back * 42, -24 + i * 22, back * 76, -14 + i * 18 + 9 * M.sin(time * 9 + i * 2), 9, 2, i == 1 ? GOLD : RED);
    }

    private void cracker(Mesh m, Thing o, float up) {
        int bamboo = dim(0xFF4FAF62, 0xFF2A3A80);
        m.bend(34, 170, 44, -10, 0, up - 6, 11, 6, bamboo);
        for (int i = 0; i < 4; i++) m.line(33 + i * 2.2f, 120 - i * 62, 45 + i * 2.2f, 120 - i * 62, 2.6f, M.mix(bamboo, 0xFFFFFFFF, 0.4f));
        if (o.done) return;
        m.push();
        m.at(0, up, o.sway + 0.05f * M.sin(time * 2.2f + o.seed * 9), 1, 1);
        m.line(0, 0, 0, 170, 3, 0xFF8A5030);
        for (int i = 0; i < 9; i++) {
            float y = 20 + i * 17;
            m.push();
            m.at(0, y, 0.62f, 1, 1);
            m.rect(-4, 0, 5, 21, 0xFFFF5A44, DEEP);
            m.rect(-4, 0, 5, 4, GOLD);
            m.pop();
            m.push();
            m.at(0, y, -0.62f, 1, 1);
            m.rect(-5, 0, 4, 21, 0xFFF0483A, DEEP);
            m.rect(-5, 0, 4, 4, GOLD);
            m.pop();
        }
        float f = 0.7f + 0.3f * M.sin(time * 40);
        m.haze(0, 178, 26 * f, 26 * f, 0xB0FFD24A);
        m.disc(0, 176, 4.5f * f, 0xFFFFF8D0);
        m.pop();
    }

    /** 门：两扇朱漆，门钉当眼、铺首当鼻，一脸不高兴 */
    private void door(Mesh m, Thing o) {
        float h = o.h, w = 58;
        m.haze(0, h, 92, 12, 0x48200A30);
        int red = dim(0xFFE23E34, 0xFF6A2A88), deep = M.mix(red, 0xFF5A0F20, 0.45f);
        m.rect(-w - 12, -h + 34, w + 12, h, M.mix(deep, 0xFF300818, 0.25f), M.mix(deep, 0xFF300818, 0.4f));
        for (int s = -1; s <= 1; s += 2) {
            m.rect(s > 0 ? 2 : -w, -h + 46, s > 0 ? w : -2, h, red, M.mix(red, deep, 0.6f));
            for (int i = 0; i < 6; i++) for (int j = 0; j < 3; j++) if (i != 2 && i != 3) m.disc(s * (13 + j * 17), -h + 70 + i * 45, 4.6f, GOLD);
            // 一对瞪着的眼
            m.disc(s * 29, -28, 19, CREAM);
            m.disc(s * 29 - 6, -26, 8.5f, INK);
            m.disc(s * 29 - 9, -30, 3, 0xFFFFFFFF);
            m.quad(s * 6, -40, s * 52, -58, s * 54, -47, s * 8, -28, INK);
            m.arc(s * 13, 22, 13, 4, 0, M.TAU, false, GOLD);
        }
        m.disc(0, 6, 14, GOLD);
        m.disc(-5, 4, 2.6f, DEEP);
        m.disc(5, 4, 2.6f, DEEP);
        m.quad(-26, 60, 26, 60, 32, 70, -32, 70, INK);
        for (int i = 0; i < 5; i++) m.rect(-22 + i * 10, 60, -15 + i * 10, 67, 0xFFFFFFFF);
        // 门楣和小檐
        m.rect(-w - 20, -h + 26, w + 20, -h + 46, GOLD, 0xFFE8A030);
        m.push();
        m.at(0, -h + 28);
        roof(m, 92, 34, dim(0xFF2F7F9A, 0xFF2A2478));
        m.pop();
    }

    private static void roof(Mesh m, float half, float tall, int tile) {
        int dark = M.mix(tile, 0xFF0E2C48, 0.5f);
        m.strip();
        for (int i = 0; i <= 12; i++) {
            float u = i / 6f - 1, q = Math.abs(u), low = 4 - tall * 0.85f * q * q * q * q, top = -tall * (1 - 0.9f * q);
            m.pair(u * half * 0.96f, Math.min(top, low - 3), M.mix(tile, 0xFFFFFFFF, 0.2f), u * half, low, dark);
        }
    }

    /** 窜天猴。rot 是朝向（0 朝上），fire 是喷着火 */
    static void rocket(Mesh m, float x, float y, float rot, float time, boolean fire) {
        m.push();
        m.at(x, y, rot, fire ? 1.5f : 1, fire ? 1.5f : 1);
        if (fire) {
            for (int i = 0; i < 5; i++) {
                float f = 0.7f + 0.3f * M.sin(time * 70 + i * 2);
                m.oval(0, 62 + i * 15, 17 - i * 2.6f, 22 * f, M.alpha(0xFFFFF6C0, 1 - i * 0.16f), M.alpha(0xFFFF8A30, 0.8f - i * 0.14f));
            }
        } else {
            m.quad(-30, 60, 30, 60, 22, 46, -22, 46, 0xFF8A5A40);
        }
        m.line(13, -26, 13, 60, 5, 0xFFD8A860);
        m.rect(-15, -34, 15, 46, 0xFFFF6048, 0xFFD02432);
        m.rect(-15, -34, -7, 46, 0x40FFFFFF, 0x20FFFFFF);
        m.rect(-15, -26, 15, -17, GOLD);
        m.rect(-15, 28, 15, 37, GOLD);
        m.disc(0, 4, 11, GOLD);
        m.disc(0, 4, 5.5f, RED);
        m.tri(-20, -33, 20, -33, 0, -66, 0xFF2A6FD8);
        m.tri(-20, -33, -4, -33, 0, -66, 0xFF5A9AF0);
        if (!fire) {
            float f = 0.6f + 0.4f * M.sin(time * 33);
            m.bend(0, 46, -20, 50, -27, 34, 2.6f, 2, 0xFF6A4030);
            m.haze(-27, 32, 24 * f, 24 * f, 0xC0FFD24A);
            m.disc(-27, 32, 4 * f, 0xFFFFFCE0);
        }
        m.pop();
    }

    private static final float[] PEACH = {0, 27, -19, 14, -26, -6, -14, -20, 0, -16, 14, -20, 26, -6, 19, 14};

    private void peach(Mesh m, Thing o) {
        float k = 1 + 0.05f * M.sin(o.age * 4);
        m.haze(0, 0, 72, 72, 0x70FFE0A0);
        for (int i = 0; i < 6; i++) {
            float t = i * M.TAU / 6 + time * 0.8f, r = 41 + 3 * M.sin(time * 5 + i);
            m.line(M.cos(t) * r, M.sin(t) * r, M.cos(t) * (r + 11), M.sin(t) * (r + 11), 3.4f, 0.8f, 0xFFFFF0B0, 0xFFFFD860);
        }
        m.push();
        m.at(0, 0, 0.06f * M.sin(o.age * 2), k, k);
        m.oval(-19, -20, 17, 7, 0xFF6FD06A, 0xFF2F9F58);
        m.oval(18, -23, 15, 6, 0xFF8FE07A, 0xFF2F9F58);
        m.shape(PEACH, 5, 0xFFFFC9B8, 0xFFFF6F8C);
        m.bend(0, -16, 7, 4, 0, 26, 2, 1, 0x90D83A5A);
        m.oval(-10, -7, 6, 8, 0x90FFFFFF, 0x20FFFFFF);
        m.pop();
    }

    private void gift(Mesh m, Thing o) {
        float k = 1 + 0.04f * M.sin(o.age * 4 + o.step * 2);
        m.haze(0, 0, 96, 96, 0x80FFD860);
        for (int i = 0; i < 12; i++) {
            float t = i * M.TAU / 12 + time * 0.5f;
            m.line(M.cos(t) * 52, M.sin(t) * 52, M.cos(t) * (64 + 5 * M.sin(time * 6 + i)), M.sin(t) * (64 + 5 * M.sin(time * 6 + i)), 4, 1, 0xFFFFE48A, 0x00FFE48A);
        }
        m.push();
        m.at(0, 0, 0, k, k);
        m.disc(0, 0, 47, 0xFFFFDF80);
        m.disc(0, 0, 42, 0xFFD8283A);
        m.arc(0, 0, 36, 2, 0, M.TAU, false, 0xFFFFC850);
        for (int s = -1; s <= 1; s += 2) m.bend(0, -45, s * 26, -72, s * 31, -47, 9, 4, GOLD);
        m.disc(0, -47, 7, 0xFFFFE9A0);
        m.pop();
    }

    private static final float[] STELE = {-28, 44, -28, -26, -18, -41, 0, -46, 18, -41, 28, -26, 28, 44};

    private void tomb(Mesh m, Thing o) {
        m.haze(0, 44, 60, 9, 0x50200A30);
        m.oval(0, 48, 50, 15, 0xFF9ADB6A, 0xFF4FA850);
        m.shape(STELE, 1, 0xFFE4E8EE, 0xFFA2AEC2);
        m.rect(-34, 34, 34, 46, 0xFFC4CCDA, 0xFF8A96AE);
        for (int s = -1; s <= 1; s += 2) { // 坟前两枝花
            m.line(s * 40, 46, s * 42, 24, 2.4f, 0xFF3F9F50);
            for (int p = 0; p < 5; p++) m.disc(s * 42 + M.cos(p * 1.257f) * 5, 22 + M.sin(p * 1.257f) * 5, 4.2f, s < 0 ? 0xFFFFF0F5 : 0xFFFFD04A);
            m.disc(s * 42, 22, 3, 0xFFF08A3A);
        }
    }

    private void stakes(Mesh m, Thing o) {
        int n = Math.max(1, o.note);
        float w = o.w - 5, h = o.h;
        m.haze(0, h, o.w + 18, 8, 0x48200A30);
        int wood = dim(0xFFD8553A, 0xFF7A3088), dark = M.mix(wood, 0xFF6A1024, 0.55f), lit = dim(0xFFFFE9C4, 0xFFFFB0C0);
        int total = n * 2 + 1;
        for (int i = 0; i < total; i++) {
            float x = M.lerp(-w, w, i / (total - 1f)), tall = h * 2 * (i % 2 == 0 ? 0.86f : 1.0f) - 7 * M.hash(i + (int) (o.seed * 99)), lean = 5 * (M.hash(i * 3 + (int) (o.seed * 77)) - 0.5f);
            m.quad(x - 8 + lean, h - tall + 19, x + 8 + lean, h - tall + 19, x + 10, h + 4, x - 10, h + 4, wood, dark, dark, wood);
            m.tri(x - 8 + lean, h - tall + 19, x + 8 + lean, h - tall + 19, x + lean, h - tall - 3, lit);
        }
        m.line(-w - 8, h - 38, w + 8, h - 44, 6, GOLD); // 金绳
        for (int i = 0; i < n; i++) { // 桃花
            float x = M.lerp(-w, w, (i + 0.5f) / n), y = h - 48 - 12 * M.hash(i + 5);
            for (int p = 0; p < 5; p++) m.disc(x + M.cos(p * 1.257f) * 6, y + M.sin(p * 1.257f) * 6, 5, 0xFFFFA6C4);
            m.disc(x, y, 3.4f, GOLD);
        }
    }

    /** 牌坊：横梁压得很低，底下垂着一排铜钱流苏 */
    private void beam(Mesh m, Thing o) {
        float h = o.h, foot = h + 64;
        int red = dim(0xFFE4483A, 0xFF6A2A88), deep = M.mix(red, 0xFF5A0F20, 0.45f), blue = dim(0xFF1F78C8, 0xFF2A2A90);
        m.haze(0, foot, 80, 10, 0x40200A30);
        for (int s = -1; s <= 1; s += 2) { // 柱子退在后头，颜色淡些
            m.rect(s * 74 - 11, -h + 20, s * 74 + 11, foot + 6, M.mix(red, 0xFFFFE8D8, 0.12f), deep);
            m.rect(s * 74 - 16, foot - 16, s * 74 + 16, foot + 6, 0xFFE4E8EE, 0xFFA2AEC2);
        }
        m.rect(-100, h - 66, 100, h - 14, red, deep);
        m.rect(-100, h - 66, 100, h - 60, GOLD);
        m.rect(-100, h - 20, 100, h - 14, GOLD);
        m.rect(-82, -h + 92, 82, h - 66, blue, M.mix(blue, 0xFF0A1A48, 0.35f));
        for (int i = 0; i < 4; i++) m.arc(-54 + i * 36, h - 120, 13, 4, 0, M.TAU, false, 0xFF6FD0C0);
        m.disc(0, -4, 27, GOLD); // 八卦镜
        m.disc(0, -4, 21, 0xFFE8FBFF);
        m.arc(0, -4, 23, 3, 0, M.TAU, false, DEEP);
        m.oval(-6, -11, 9, 5, 0xC0FFFFFF, 0x40FFFFFF);
        m.rect(-100, -h + 72, 100, -h + 92, GOLD, 0xFFE8A030);
        m.push();
        m.at(0, -h + 74);
        roof(m, 134, 52, dim(0xFF2E8F7E, 0xFF2A2478));
        m.pop();
        for (int i = 0; i < 9; i++) {
            float x = -88 + i * 22, s = 4 * M.sin(time * 3 + i * 0.8f);
            m.line(x, h - 14, x + s, h, 3, 0xFFD8262E);
            m.disc(x + s, h - 3, 5, GOLD);
        }
    }

    /** 令箭：杆子朱红，尾上两片翎；被斩回去之后裹着一团紫火 */
    private void arrow(Mesh m, Thing o) {
        m.push();
        m.at(0, 0, (float) Math.atan2(-o.vy, o.vx), 1, 1);
        if (o.step != 0) m.oval(-20, 0, 74, 12, 0xC0B07CFF, 0xC06A32D8);
        else for (int i = 1; i < 4; i++) m.line(-40 - i * 26, (i - 2) * 5, -84 - i * 30, (i - 2) * 5, 2.4f, 0.5f, 0xB0FFFFFF, 0x00FFFFFF);
        m.line(-44, 0, 34, 0, 6, RED);
        m.tri(30, -11, 30, 11, 58, 0, GOLD);
        m.quad(-50, -13, -30, -1, -22, -1, -38, -13, 0xFF2F8FE8);
        m.quad(-50, 13, -30, 1, -22, 1, -38, 13, 0xFF2F8FE8);
        m.pop();
    }

    private void crow(Mesh m, Thing o) {
        float k = M.smooth(0, 0.12f, o.age) * M.smooth(2.4f, 2.0f, o.age);
        for (int i = 0; i < 3; i++) {
            float r = 40 + i * 5, x = 34 + i * 15 + 4 * M.sin(time * 26 + i);
            m.arc(x, 0, r, 13 - i * 2, M.PI - 0.95f, M.PI + 0.95f, true, M.alpha(i == 0 ? 0xFFFF5A30 : i == 1 ? 0xFFFF9A3A : 0xFFFFD060, k * (1 - i * 0.18f)));
            m.arc(x, 0, r, 5 - i, M.PI - 0.8f, M.PI + 0.8f, true, M.alpha(0xFFFFFFFF, k));
        }
    }

    private void spout(Mesh m, Thing o) {
        float h = o.h, up = M.smooth(0, 0.22f, o.age) * (o.step > 0 ? 1 : 0);
        m.haze(0, h, 40, 8, 0x48200A30);
        if (up > 0) {
            m.haze(0, h - 100 * up, 84, 160 * up, 0xA0FFC040);
            for (int k = 0; k < 3; k++) m.bend((k - 1) * 7, h - 44, (k - 1) * 12, h - 120 * up, (k - 1) * 26 + 6 * M.sin(time * 31 + k), h - 208 * up, 22, 4, k == 1 ? 0xE0FFFBE0 : 0xB0FFB040);
            for (int i = 0; i < 46; i++) {
                float t = (time * (1.5f + 0.7f * M.hash(i)) + M.hash(i * 7)) % 1, side = (M.hash(i * 3) - 0.5f) * 2;
                float y = h - 44 - (h * 2 - 40) * up * (1 - (1 - t) * (1 - t)) * (1 - 0.25f * Math.abs(side)), x = side * (8 + 42 * t * t);
                int c = i % 3 == 0 ? 0xFFFFFFF0 : i % 3 == 1 ? 0xFFFFD040 : 0xFFFF7A3A;
                m.line(x, y, x - side * 4, y + 24 * (1 - t) + 7, 8f * (1 - t * 0.6f), 1.4f, c, c & 0xFFFFFF);
            }
        }
        m.quad(-17, h - 46, 17, h - 46, 24, h + 3, -24, h + 3, 0xFFFF6048, 0xFFE03A38, DEEP, 0xFFD02432);
        m.rect(-18, h - 47, 18, h - 38, GOLD);
        m.line(-21, h - 14, 21, h - 14, 6, GOLD);
    }
}
