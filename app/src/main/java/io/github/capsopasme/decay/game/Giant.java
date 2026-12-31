package io.github.capsopasme.decay.game;

/**
 * 珠子外头的他：一张从天上望进来的脸，两只能把整座院子攥在手里的手。
 * 眼珠一直盯着人，会眨眼；登场时从珠子外头看，之后就挂在院子的天上。
 */
final class Giant {
    private final Puppet p;
    private float clock, blink = 3, lookX, lookY, wantX, wantY;
    /** 嘴：0 抿着 1 咧着笑 2 张圆了 */
    int mouth;
    /** 眼皮：0 睁着 2 闭着 */
    int lid;
    private final float[] u = new float[13];

    /** 眼睛、嘴在脸上的位置（离转轴，像素，上为正） */
    private static final float EL_X = -174, EL_Y = -51, ER_X = 181, ER_Y = 24, M_X = 36, M_Y = -203, SLANT = 0.206f;

    Giant(Puppet p) {
        this.p = p;
    }

    void step(float dt) {
        clock += dt;
        blink -= dt;
        if (blink < -0.16f) blink = 2.4f + 3 * M.hash((int) (clock * 30));
        lookX = M.approach(lookX, wantX, 6, dt);
        lookY = M.approach(lookY, wantY, 6, dt);
    }

    /** 眼睛往画面上哪儿看：给方向，-1..1 */
    void look(float x, float y) {
        wantX = M.clamp(x, -1, 1);
        wantY = M.clamp(y, -1, 1);
    }

    private void face(Gfx g, float x, float y, float k, int wash, float a) {
        p.begin(g, KidBody.GIANT, x, y, k);
        p.rimGain = 0;
        p.wash = wash;
        p.alpha = a;
        p.at(0, 0, 0.012f * M.sin(clock * 0.7f), 1, 1 + 0.006f * M.sin(clock * 1.3f));
        p.put(KidArt.G_FACE);
        boolean shut = blink < 0 && blink > -0.12f || lid == 2;
        eye(EL_X, EL_Y, 0.80f, shut, KidArt.G_SHUT_L);
        eye(ER_X, ER_Y, 0.86f, shut, KidArt.G_SHUT_R);
        p.push();
        p.at(M_X, M_Y, SLANT, 1.1f, 1.1f);
        p.put(mouth == 0 ? KidArt.G_M_SHY : mouth == 1 ? KidArt.G_M_GRIN : KidArt.G_M_OH);
        p.pop();
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    private void eye(float x, float y, float k, boolean shut, int closed) {
        p.push();
        p.at(x, y, 0);
        if (!shut) {
            p.push();
            p.at(17 * lookX, 6 - 14 * lookY, 0, k, k);
            p.put(KidArt.G_IRIS);
            p.pop();
        }
        if (shut) {
            p.at(0, 0, SLANT);
            p.put(KidArt.G_SKIN);
            p.at(0, -34, 0, 0.94f, 0.94f);
            p.put(closed);
        }
        p.pop();
    }

    /** 挂在院子天上的那张脸：隔着玻璃和夜气，蓝蓝的一大片 */
    void sky(Gfx g, Mesh m, float w, float h, float camX, float camY, float night) {
        if (night < 0.01f) return;
        float x = w * 0.5f - (camX - 1800) * 0.085f, y = 236 + camY * 0.10f + 5 * M.sin(clock * 0.8f);
        g.glow(x, y, 720, M.alpha(0xFF3A48A8, 0.55f * night), false);
        face(g, x, y, 0.80f, 0xFF7F8AD2, 0.90f * night);
        m.begin(g);
        m.quad(-90, 250, w + 90, 250, w + 90, 520, -90, 520, 0x00242A66, 0x00242A66, M.alpha(0xFF242A66, 0.72f * night), M.alpha(0xFF242A66, 0.72f * night));
        for (int i = 0; i < 7; i++) { // 飘在他脸前头的几缕云
            float s = clock * (6 + 3 * i) + 340 * i, cx = (s % (w + 700)) - 350, cy = 330 + 46 * M.sin(i * 2.1f);
            m.haze(cx, cy, 330, 40, M.alpha(0xFF8C96DC, 0.13f * night));
        }
        m.end();
        if (blink > 0) for (int i = 0; i < 2; i++) { // 眼里的光
            float ex = x + 0.80f * (i == 0 ? EL_X : ER_X), ey = y - 0.80f * (i == 0 ? EL_Y : ER_Y);
            g.glow(ex, ey, 150, M.alpha(0xFF6A8CFF, 0.13f * night), true);
        }
    }

    /** 从珠子外头看：黑着灯的屋子，他趴得很近，一只手托着 */
    void outside(Gfx g, Mesh m, float w, float h, float orb, float t) {
        m.begin(g);
        m.quad(-90, -90, w + 90, -90, w + 90, h + 90, -90, h + 90, 0xFF131432, 0xFF131432, 0xFF070812, 0xFF070812);
        for (int i = 0; i < 60; i++) {
            float a = 0.3f + 0.7f * M.noise(clock * (0.7f + M.hash(i)) + i * 7);
            m.haze(w * M.hash(i * 5 + 2), h * M.hash(i * 5 + 3), 5, 5, M.alpha(0xFFB8C4FF, 0.6f * a));
        }
        m.end();
        float near = M.smooth(1.2f, 0.36f, orb);
        face(g, w * 0.5f - 30, M.lerp(-40, 196, near), M.lerp(1.5f, 1.02f, near), 0xFFB9BCEB, 1);
        g.glow(w / 2, Duel.ORB_Y, 620 * Math.min(1.4f, orb + 0.6f), 0x386A7CF0, true);
        palm(g, w, orb, false);
    }

    private void palm(Gfx g, float w, float orb, boolean front) {
        float r = orb * 360;
        p.begin(g, KidBody.GIANT, w / 2 + 70 + r * 0.35f, Duel.ORB_Y + r + 74 + 4 * M.sin(clock * 1.1f), 1.05f + 0.4f * Math.max(0, orb - 0.36f));
        p.wash = 0xFFB4B4DC;
        p.rimGain = 0;
        p.at(0, 0, 0.10f);
        p.put(KidArt.G_CUP);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    /** 收进珠子那一层的参数 */
    float[] orb(float w, float orb) {
        u[4] = w / 2;
        u[5] = Duel.ORB_Y;
        u[6] = orb * 360;
        u[7] = Math.min(1, orb * 1.07f);
        u[8] = M.smooth(2.6f, 1.4f, orb);
        u[9] = clock;
        u[10] = 0.72f;
        u[11] = 0.80f;
        u[12] = 1;
        return u;
    }

    /** 院子里看见的那只手（世界坐标，已经套好缩放）：part 是手势，rot 逆时针 */
    void hand(Gfx g, View v, int part, float x, float y, float k, float rot, boolean flip, float a, float night) {
        p.begin(g, KidBody.GIANT, v.sx(x, 0), v.sy(y, 0), 1);
        p.wash = M.mix(0xFFFFFFFF, 0xFFA8AEE8, night);
        p.rimGain = 0;
        p.alpha = a;
        p.at(0, 0, rot, flip ? -k : k, k);
        p.put(part);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }
}
