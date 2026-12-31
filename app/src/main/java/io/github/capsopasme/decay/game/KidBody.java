package io.github.capsopasme.decay.game;

/**
 * 芥子 / 须弥的身子：拆件按骨架拼起来，衣裳、头发、绳结都有自己的惯性。单位是原图的像素，脸朝左画，朝右就翻过来。
 * 蹲着弹珠子、坐在珠子上、摔晕、跺脚、张开外套、睡着这几样有整幅的画，用网格让它呼吸、飘动。
 */
final class KidBody {
    static final int BODY = 0, POSE = 1, GIANT = 2, TOYS = 3;
    static final String[] SHEETS = {"k_body", "k_pose", "k_giant", "y_toys"};
    static final float[][][] TABLES = {KidArt.BODY, KidArt.POSE, KidArt.GIANT, YardArt.TOYS};
    /** 一个原图像素多少世界单位：站直了连头发一百三十来高 */
    static final float UNIT = 0.186f;

    /** 脸 */
    static final int SIDE = 0, CALM = 1, GRIN = 2, POUT = 3, GASP = 4, YAWN = 5, SHUT = 6;
    private static final int[] FACE = {KidArt.H_SIDE, KidArt.H_CALM, KidArt.H_GRIN, KidArt.H_POUT, KidArt.H_GASP, KidArt.H_YAWN, KidArt.H_SHUT};
    /** 每张脸上两只眼睛离脖子多远：近的横、竖，远的横、竖 */
    private static final float[][] EYES = {{-86, 118, 0, 0}, {-47, 113, -121, 112}, {-41, 105, -121, 97}, {-36, 99, -118, 92}, {-52, 111, -124, 111}, {0, 0, 0, 0}, {0, 0, 0, 0}};
    /** 手势 */
    static final int PINCH = KidArt.P_PINCH, FLICK = KidArt.P_FLICK, FLUNG = KidArt.P_FLUNG, OPEN = KidArt.P_OPEN, FIST = KidArt.P_FIST, POINT = KidArt.P_POINT, REST = KidArt.P_REST;

    // ---- 要它摆成什么样（每步由 Kid 给出，自己慢慢跟过去）
    /** 整幅的姿势（KidArt.S_*），负数就是用骨架 */
    int whole = -1;
    int face = CALM, handN = REST, handF = REST;
    /** 两只手想够到哪儿：离肩多远（像素，前为正、上为正） */
    float nx = 30, ny = -190, fx = 10, fy = -190;
    /** 身子前倾、头低仰、腿怎么摆（0 站 1 跑 2 腾空 3 盘着飘） */
    float lean, nod;
    int legs;
    /** 走路的相位；二阶段张开几成（须弥） */
    float stride, bloom;
    /** 压扁、拉长：1 是原样 */
    float squash = 1, squashV;
    /** 朝哪边：1 右 -1 左；闪白、化开、不透明度、整个的大小、转多少 */
    float dir = -1, flash, gone, alpha = 1, size = 1, spin, dark;
    boolean jar = true;

    // ---- 跟着走的
    private float nx0 = 30, ny0 = -190, fx0 = 10, fy0 = -190, lean0, nod0, clock, blink = 2, turn = -1;
    private final float[] sway = new float[5], swayV = new float[5];
    private float lift, liftV, hop, hopV;
    private int drawn = -1;
    private float swap = 1;
    final float[] orbX = new float[9], orbY = new float[9], orbV = new float[9], orbW = new float[9];

    final Puppet p;

    KidBody(Assets.Loader l) {
        p = new Puppet(l, SHEETS, TABLES);
        for (int i = 0; i < orbX.length; i++) {
            orbX[i] = M.lerp(-60, 60, M.hash(i * 7 + 1));
            orbY[i] = M.lerp(-70, 60, M.hash(i * 7 + 2));
        }
    }

    void squash(float v) {
        squashV += v;
    }

    /** vx、vy 是它在世界里的速度（真实坐标） */
    void step(float dt, float vx, float vy, float ax, float ay) {
        clock += dt;
        float ahead = vx * dir;
        nx0 = M.approach(nx0, nx, 20, dt);
        ny0 = M.approach(ny0, ny, 20, dt);
        fx0 = M.approach(fx0, fx, 18, dt);
        fy0 = M.approach(fy0, fy, 18, dt);
        lean0 = M.approach(lean0, lean, 12, dt);
        nod0 = M.approach(nod0, nod, 10, dt);
        turn = M.approach(turn, dir, 30, dt);
        for (int i = 0; i < sway.length; i++) { // 越靠外的一层越懒
            float k = 150 - 22 * i, c = 13 - 1.7f * i, want = M.clamp(-ahead / 900, -0.62f, 0.62f) + 0.05f * M.sin(clock * (1.7f + 0.3f * i) + i * 1.3f);
            swayV[i] += ((want - sway[i]) * k - swayV[i] * c - ax * dir * 0.0016f) * dt;
            sway[i] = M.clamp(sway[i] + swayV[i] * dt, -1.1f, 1.1f);
        }
        liftV += ((M.clamp(-vy / 1100, -0.35f, 0.9f) + 0.55f * bloom + 0.05f * M.sin(clock * 2.3f) - lift) * 120 - liftV * 12) * dt;
        lift = M.clamp(lift + liftV * dt, -0.5f, 1.4f);
        hopV += (-hop * 260 - hopV * 15 + ay * 0.02f) * dt;
        hop = M.clamp(hop + hopV * dt, -14, 14);
        squashV += ((1 - squash) * 420 - squashV * 17) * dt;
        squash = M.clamp(squash + squashV * dt, 0.55f, 1.5f);
        blink -= dt;
        if (blink < -0.13f) blink = 1.2f + 3.2f * M.hash((int) (clock * 50));
        if (whole != drawn) {
            drawn = whole;
            swap = 0;
            squashV += whole >= 0 ? -5 : 4;
        }
        swap = Math.min(1, swap + dt / 0.10f);
        for (int i = 0; i < orbX.length; i++) { // 罐子里的弹珠：跟着他一颠一颠
            orbV[i] += (-ax * dir * 0.05f - orbV[i] * 3) * dt;
            orbW[i] += (-820 - ay * 0.25f) * dt;
            orbX[i] += orbV[i] * dt;
            orbY[i] += orbW[i] * dt;
        }
        for (int n = 0; n < 3; n++) for (int i = 0; i < orbX.length; i++) {
            for (int j = 0; j < i; j++) {
                float dx = orbX[i] - orbX[j], dy = orbY[i] - orbY[j], d = M.hypot(dx, dy) + 1e-3f, over = 66 - d;
                if (over <= 0) continue;
                dx *= over / d * 0.5f;
                dy *= over / d * 0.5f;
                orbX[i] += dx;
                orbY[i] += dy;
                orbX[j] -= dx;
                orbY[j] -= dy;
            }
            float r = M.hypot(orbX[i] / 1.0f, orbY[i] / 1.08f), most = 92;
            if (r > most) {
                orbX[i] *= most / r;
                orbY[i] *= most / r;
                orbV[i] *= 0.7f;
                orbW[i] *= 0.5f;
            }
        }
    }

    // ---------------------------------------------------------------- 布和头发

    /** 往下垂的一片：越往下越跟着飘；wide 是下摆张开多少 */
    private final class Hang implements Puppet.Warp {
        float len, s, up, wave, open, phase, from;

        Hang of(float from, float len, int layer, float up, float wave, float open) {
            this.from = from;
            this.len = len;
            s = sway[layer];
            this.up = up;
            this.wave = wave;
            this.open = open;
            phase = layer * 1.1f;
            return this;
        }

        @Override
        public void bend(float[] q) {
            float w = M.clamp((-q[1] - from) / len, 0, 1.3f), k = (float) Math.pow(w, 1.5);
            float rip = wave * k * M.sin(clock * 3.1f - w * 4.2f + phase + q[0] * 0.006f);
            q[0] += -s * len * k * 0.85f + rip + q[0] * open * k;
            q[1] += Math.abs(s) * len * k * 0.30f + up * len * k * 0.55f + 0.4f * rip;
            q[2] = 1 - 0.10f * k * M.clamp(s * 1.4f + M.sin(clock * 3.1f - w * 4.2f + phase), -1, 1);
        }
    }

    private final Hang hang = new Hang();

    /** 往四周支棱的头发：离发根越远晃得越厉害 */
    private final class Hair implements Puppet.Warp {
        float cy, len, s, wave;

        Hair of(float cy, float len, int layer, float wave) {
            this.cy = cy;
            this.len = len;
            s = sway[layer];
            this.wave = wave;
            return this;
        }

        @Override
        public void bend(float[] q) {
            float w = M.clamp(M.hypot(q[0], q[1] - cy) / len, 0, 1.3f), k = w * w;
            float rip = wave * k * M.sin(clock * 3.4f + q[0] * 0.018f + q[1] * 0.012f);
            q[0] += -s * len * k * 0.42f + rip;
            q[1] += lift * len * k * 0.26f + rip * 0.5f + hop * k;
        }
    }

    private final Hair hair = new Hair();

    /** 整幅的姿势：脚底下不动，越往上越跟着呼吸和惯性走，头发梢、衣角自己再晃 */
    private final class Breath implements Puppet.Warp {
        float tall, amp, wag;

        @Override
        public void bend(float[] q) {
            float w = M.clamp(q[1] / tall, 0, 1.1f), b = M.sin(clock * 2.2f), edge = M.clamp((Math.abs(q[0]) - 120) / 220, 0, 1);
            q[1] += amp * b * w * 7;
            q[0] += -sway[1] * w * w * 60 * wag + edge * edge * 9 * M.sin(clock * 3 + q[1] * 0.012f) * wag;
            q[1] += edge * edge * 5 * M.sin(clock * 2.6f + q[0] * 0.01f) * wag;
        }
    }

    private final Breath breath = new Breath();

    // ---------------------------------------------------------------- 画

    private float hx, hy;
    /** 最近一回画的时候，近手、头、罐子落在画面上哪里 */
    float handX, handY, headX, headY, jarX, jarY;

    /** (x,y) 脚底在画面上的位置；k 是一个世界单位多少像素 */
    void draw(Gfx g, Mesh m, Marbles marbles, float x, float y, float k) {
        if (gone > 0.985f) return;
        k *= UNIT * size * (1 - 0.0f * gone);
        float a = alpha * (1 - gone);
        if (whole >= 0 && swap > 0.5f || whole < 0 && swap < 0.5f && last >= 0) {
            whole(g, x, y, k, a, whole >= 0 ? whole : last);
            last = whole >= 0 ? whole : last;
            return;
        }
        if (whole < 0 && swap >= 1) last = -1;
        rig(g, m, marbles, x, y, k, a);
    }

    private int last = -1;

    private void whole(Gfx g, float x, float y, float k, float a, int pose) {
        p.begin(g, POSE, x, y, k);
        dress(a);
        float s = squash;
        p.at(0, 0, spin, -turnOf() / s, s);
        breath.tall = p.height(pose);
        breath.amp = pose == KidArt.S_SLEEP ? 1.5f : pose == KidArt.S_CROUCH ? 0.7f : 1;
        breath.wag = pose == KidArt.S_SLEEP ? 0.4f : 1;
        p.grid(pose, 9, 11, breath);
        headX = p.sx(-20, breath.tall * 0.72f);
        headY = p.sy(-20, breath.tall * 0.72f);
        handX = p.sx(-150, pose == KidArt.S_LIFT ? breath.tall * 0.95f : 90);
        handY = p.sy(-150, pose == KidArt.S_LIFT ? breath.tall * 0.95f : 90);
        p.end();
    }

    /** 只要那一幅的黑影（影子用），翻转斜切由外头的变换给 */
    void shade(Gfx g, float x, float y, float k) {
        p.begin(g, POSE, x, y, k * UNIT);
        p.rimGain = 0;
        p.wash = 0xFF0C0818;
        p.alpha = alpha;
        p.at(0, 0, 0, -turnOf(), 1);
        breath.tall = p.height(whole);
        breath.amp = breath.wag = 1;
        p.grid(whole, 9, 11, breath);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
    }

    private float turnOf() { // 转身那一瞬压扁一下，不会一帧翻过来
        return Math.abs(turn) < 0.25f ? 0.25f * (turn < 0 ? -1 : 1) : turn;
    }

    private void dress(float a) {
        p.alpha = a;
        p.flash = flash;
        p.soak = dark;
        p.pure = true;
        p.rimColor = bloom > 0.3f ? 0xFF9AA8FF : 0xFFFFE2B8;
        p.rimGain = 0.62f;
        p.rimK = 0.62f;
    }

    private void rig(Gfx g, Mesh m, Marbles marbles, float x, float y, float k, float a) {
        p.begin(g, BODY, x, y, k);
        dress(a);
        float s = squash, run = M.sin(stride), bob = legs == 1 ? 10 * Math.abs(M.cos(stride)) : legs == 3 ? 12 * M.sin(clock * 1.9f) : 2.5f * M.sin(clock * 2.1f);
        p.at(0, 0, spin * -turnOf(), -turnOf() / s, s);
        float hip = legs == 3 ? 150 : 172;
        // 身后：散开的长发、罐子
        p.push();
        p.at(0, hip + bob, -lean0 * 0.6f);
        if (bloom > 0.02f) flare(true);
        if (jar) {
            p.push();
            p.at(158, 196 + hop, 0.10f + sway[0] * 0.25f + 0.02f * M.sin(clock * 2.4f), 0.92f, 0.92f);
            jarX = p.sx(0, 0);
            jarY = p.sy(0, 0);
            p.put(KidArt.JARBACK);
            p.end();
            for (int i = 0; i < orbX.length; i++) marbles.stamp(g, i, p.sx(orbX[i], orbY[i]), p.sy(orbX[i], orbY[i]), 34 * 0.92f * k, orbX[i] * 0.02f, a);
            p.put(KidArt.JAR);
            p.push();
            p.at(0, 196, 0, 0.92f, 0.92f);
            p.put(KidArt.CORK);
            p.pop();
            p.pop();
        }
        p.at(8, 240, 0.03f * M.sin(clock * 1.6f) + sway[2] * 0.12f);
        p.grid(KidArt.BACK, 9, 11, hang.of(70, 330, 2, lift, 7, 0.10f + 0.5f * bloom));
        for (int i = 0; i < 4; i++) {
            p.push();
            p.at(20 + 34 * i, -300 + 16 * i, -1.25f + 0.18f * i + sway[4] * 0.5f + 0.10f * M.sin(clock * 2.2f + i));
            p.grid(KidArt.STRIP0 + i, 6, 3, strip);
            p.pop();
        }
        p.pop();
        // 腿
        float swing = legs == 1 ? 0.62f * run : legs == 2 ? 0.34f : legs == 3 ? 0.9f : 0, bend = legs == 1 ? 0.75f * Math.max(0, M.cos(stride)) : legs == 2 ? 0.6f : legs == 3 ? 1.7f : 0;
        float swing2 = legs == 1 ? -0.62f * run : legs == 2 ? -0.42f : legs == 3 ? 1.15f : 0, bend2 = legs == 1 ? 0.75f * Math.max(0, -M.cos(stride)) : legs == 2 ? 0.95f : legs == 3 ? 1.9f : 0;
        leg(34, hip + bob, swing2, bend2, 0.80f);
        leg(-34, hip + bob, swing, bend, 1);
        // 身子
        p.push();
        p.at(0, hip + bob - 38, -lean0);
        arm(38, 212, fx0, fy0, handF, 0.82f);
        p.push();
        p.at(26, 236, 0);
        p.grid(KidArt.LINING, 3, 9, hang.of(60, 380, 1, lift * 0.8f, 6, 0));
        p.pop();
        p.put(KidArt.TORSO);
        p.push();
        p.at(-52, 232, -0.05f);
        p.grid(KidArt.FAR, 5, 10, hang.of(70, 380, 1, lift * 0.8f, 7, 0.06f + 0.7f * bloom));
        p.pop();
        p.push();
        p.at(34, 236, 0.05f);
        p.grid(KidArt.NEAR, 7, 11, hang.of(70, 380, 3, lift * 0.9f, 8, 0.10f + 0.6f * bloom));
        p.pop();
        p.push(); // 领巾
        p.at(-12, 236, 0.04f * M.sin(clock * 2) + sway[1] * 0.10f, 0.62f, 0.62f);
        p.grid(KidArt.SCARF, 7, 9, hang.of(60, 300, 4, lift, 10, 0));
        p.pop();
        // 头
        p.push();
        p.at(8, 266, -nod0 - 0.02f * M.sin(clock * 2.1f + 0.6f));
        hx = p.sx(0, 130);
        hy = p.sy(0, 130);
        headX = hx;
        headY = hy;
        p.push();
        p.at(-5, 202, sway[0] * 0.10f);
        p.grid(KidArt.BACKHAIR, 9, 9, hair.of(20, 230, 2, 6 + 6 * bloom));
        p.pop();
        p.push();
        p.at(95, 285 + hop, sway[4] * 0.8f + 0.08f * M.sin(clock * 2.7f));
        if (bloom < 0.6f) p.grid(KidArt.TUFT, 5, 5, hair.of(0, 190, 3, 5));
        p.pop();
        boolean shut = blink < 0 && (face == CALM || face == GASP);
        p.put(shut ? KidArt.H_SHUT : FACE[face]);
        if (bloom > 0.5f && !shut && face < YAWN) starEyes();
        p.push();
        p.at(-15, 251, sway[0] * 0.06f);
        p.grid(KidArt.BANGS, 9, 8, hair.of(20, 210, 1, 4 + 3 * bloom));
        if (bloom > 0.4f) { // 须弥：发梢散成夜色，往后飘起来
            p.at(26, 6, -0.10f, 1.18f, 1.18f);
            p.grid(KidArt.FLARE, 10, 9, hair.of(10, 220, 1, 9));
        }
        p.pop();
        p.pop();
        arm(-22, 214, nx0, ny0, handN, 1);
        handX = p.sx(-22 - nx0, 214 + ny0);
        handY = p.sy(-22 - nx0, 214 + ny0);
        p.pop();
        p.end();
        p.rimK = 1;
        if (bloom > 0.5f && !shut && face < YAWN) glare(g, k, a);
    }

    private final Puppet.Warp strip = q -> {
        float w = M.clamp(q[0] / 300, 0, 1);
        q[1] += w * 16 * M.sin(clock * 3.6f - w * 4) - sway[4] * w * 60;
    };

    /** 腿：大腿往前抬 swing，小腿往后折 bend */
    private void leg(float x, float y, float swing, float bend, float shade) {
        p.push();
        p.at(x, y, -swing, 0.80f, 0.74f);
        p.push();
        p.at(0, -128, bend);
        p.put(KidArt.SHIN, shade);
        p.pop();
        p.put(KidArt.THIGH, shade);
        p.pop();
    }

    /** 袖子的轴从肩到袖口正中 */
    private static final float SLEEVE_X = -74, SLEEVE_Y = -196, SLEEVE = M.hypot(74, 196);

    /** 手：肩在 (x,y)，要够到肩前 (tx,ty)。袖口宽，跟着手慢半拍晃 */
    private void arm(float x, float y, float tx, float ty, int hand, float shade) {
        float dx = -tx, dy = ty, r = M.hypot(dx, dy) + 1e-3f, k = M.clamp(r / (SLEEVE + 20), 0.74f, 1.2f);
        float rot = (float) (Math.atan2(dy, dx) - Math.atan2(SLEEVE_Y, SLEEVE_X));
        p.push();
        p.at(x, y, rot, 1, 1);
        p.push();
        p.at(SLEEVE_X * k * 1.10f, SLEEVE_Y * k * 1.10f, 0);
        // 手掌的朝向：指着胳膊伸出去的方向
        float base = hand == REST ? 0.05f : hand == POINT || hand == FLUNG ? 1.21f : hand == OPEN ? 2.26f : 2.60f;
        p.at(0, 0, base, 1.08f, 1.08f);
        p.put(hand, shade);
        p.pop();
        p.at(0, 0, 0, 0.86f, 0.92f * k);
        p.grid(KidArt.SLEEVE, 5, 6, cuff);
        p.pop();
    }

    private final Puppet.Warp cuff = q -> {
        float w = M.clamp(-q[1] / 260, 0, 1);
        q[0] += w * w * (-sway[3] * 46 + 5 * M.sin(clock * 3.3f + 1));
        q[2] = 1 - 0.06f * w * M.sin(clock * 3.3f);
    };

    /** 二阶段：身后炸开的长发、衣摆和星云 */
    private void flare(boolean behind) {
        float b = bloom;
        p.push();
        p.at(20, 250, 0);
        for (int i = 0; i < 3; i++) {
            float t = clock * (0.5f + 0.13f * i) + i * 2.1f;
            p.push();
            p.at(60 + 20 * i, -120 + 90 * i, 0.5f - 0.65f * i + 0.12f * M.sin(t), 0.55f + 0.5f * b, 0.55f + 0.5f * b);
            p.put(KidArt.NEB0 + i, 1, 0.62f * b * (0.8f + 0.2f * M.sin(t * 2)));
            p.pop();
        }
        for (int i = 0; i < 4; i++) {
            p.push();
            p.at(40 + 30 * i, 110 - 44 * i, 1.0f - 0.42f * i + sway[4] * 0.6f + 0.10f * M.sin(clock * 2 + i * 1.7f), 0.7f + 0.8f * b, 0.7f + 0.8f * b);
            p.put(KidArt.PLUME0 + i % 4, 1, b);
            p.pop();
        }
        p.push();
        p.at(-10, -60, -0.10f + 0.10f * M.sin(clock * 1.7f) + sway[3] * 0.3f, 0.75f + 0.45f * b, 0.75f + 0.45f * b);
        p.grid(KidArt.WINGL, 6, 6, hang.of(20, 260, 3, lift * 0.6f, 10, 0));
        p.pop();
        p.push();
        p.at(30, -60, 0.14f + 0.10f * M.sin(clock * 1.5f + 1) + sway[4] * 0.3f, 0.75f + 0.45f * b, 0.75f + 0.45f * b);
        p.grid(KidArt.WINGR, 7, 6, hang.of(20, 280, 4, lift * 0.6f, 12, 0));
        p.pop();
        p.pop();
    }

    private final float[] star = new float[4];

    private void starEyes() {
        float[] e = EYES[face];
        for (int i = 0; i < 2; i++) {
            star[i * 2] = p.sx(e[i * 2], e[i * 2 + 1]);
            star[i * 2 + 1] = p.sy(e[i * 2], e[i * 2 + 1]);
        }
    }

    /** 眼里的星光 */
    private void glare(Gfx g, float k, float a) {
        float f = (0.75f + 0.25f * M.sin(clock * 5)) * a * bloom;
        for (int i = 0; i < 2; i++) {
            if (i == 1 && face == SIDE) break;
            g.glow(star[i * 2], star[i * 2 + 1], 60 * k, M.alpha(0xFF5A7CFF, 0.30f * f), true);
            g.glow(star[i * 2], star[i * 2 + 1], 16 * k, M.alpha(0xFFFFF0C0, 0.45f * f), true);
        }
    }
}
