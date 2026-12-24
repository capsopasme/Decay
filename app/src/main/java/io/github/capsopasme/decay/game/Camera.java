package io.github.capsopasme.decay.game;

/**
 * 运镜。横移、升降、推拉、倾斜各是一根临界阻尼弹簧，目标由角色的动作给出，所以怎么切都不会跳；
 * 震动按“创伤值”的平方衰减，用平滑噪声驱动；打击时再给一记带方向的顿挫。
 */
final class Camera {
    private static final float Z0 = 1.0f;

    /** 世界层放大倍数、倾斜（弧度） */
    float zoom = Z0, roll;
    private float off, y, zoomV, rollV, offV, yV, ref;
    private float trauma, kx, ky, kvx, kvy;
    private float punch;

    /** 猛震一下，0..1，多次不叠加只取大 */
    void shake(float amount) {
        trauma = Math.max(trauma, amount);
    }

    /** 持续的隆隆震动：每步都要续上 */
    void rumble(float amount) {
        trauma = Math.max(trauma, amount);
    }

    /** 顺着打击方向顶一下 */
    void kick(float dx, float dy) {
        kvx += dx * 34;
        kvy += dy * 34;
    }

    /** 瞬间推近，随后自己松回去 */
    void punch(float amount) {
        punch = Math.max(punch, amount);
    }

    /** 人瞬间挪了地方：镜头先留在原处，再急甩过去 */
    void carry(float dx) {
        off += dx;
        whip = 0.35f;
    }

    /** 主角转身：人在画面上的位置不动，镜头随后慢慢移过去，把前方让出来 */
    void flip(float width, float anchor) {
        off = width - 2 * anchor - off;
        offV = -offV;
        roll = -roll;
        rollV = -rollV;
        kx = -kx;
        kvx = -kvx;
    }

    private float whip;

    /** 让世界高度 worldY 落在画面高度 screenY 处，镜头该升到多高 */
    private static float frame(float worldY, float screenY, float z) {
        return worldY - (570 - screenY) / z;
    }

    /** 人和天地一起被抬高了这么多 */
    void lift(float up) {
        y += up;
        ref += up;
    }

    void snap(float height) {
        ref = height;
        y = height;
        yV = offV = zoomV = rollV = 0;
    }

    private static float accel(float v, float vel, float target, float omega) {
        return omega * omega * (target - v) - 2 * omega * vel;
    }

    /**
     * @param ground 脚下的地面高度；悬空而且离地很远时，取人下方一段距离
     * @param wave   墨莲放出后的时间，没在放给一个大数
     */
    void step(float dt, Hero h, float ground, float wave, float ultAge, float width, float anchor, int side, Boss boss, Shade shade) {
        ref = M.approach(ref, ground, h.grounded ? 7 : 4.5f, dt);
        float rise = Math.max(0, h.y - ref), pace = M.smooth(120, 600, Math.abs(h.vx));
        float wantZoom = M.lerp(Z0, 0.80f, M.smooth(130, 500, rise));
        float wantY = ref + Math.max(0, rise - 80) * 0.72f;
        // 跑起来把前方让出来，站住了人就往中间靠一靠
        // 朝左时右下角是一片按键，人再往中间收一点
        float wantOff = (1 - pace) * width * 0.09f + (side < 0 ? width * 0.05f : 0), wantRoll = 0, zw = 4.6f, yw = 7.5f, ow = 2.6f, rw = 6;
        switch (h.state) {
            case Hero.RUN:
                wantZoom -= 0.02f;
                break;
            case Hero.DASH: // 人先冲出去，镜头慢半拍再追
                wantOff = 170;
                ow = 8;
                wantZoom += 0.05f;
                wantRoll = 0.6f;
                break;
            case Hero.FLIP:
                wantOff = 40;
                wantRoll = -1.8f * M.smooth(0, 0.3f, h.t);
                break;
            case Hero.CUT:
                if (h.combo < 2) break;
                if (h.t < Hero.LOOSE_AT) { // 众刃悬着：推近、屏息
                    wantZoom = 1.20f;
                    wantOff = 30;
                    zw = ow = 11;
                } else { // 齐发：镜头急甩向目标那一侧
                    wantZoom = 0.98f;
                    wantOff = -170;
                    zw = ow = 12;
                }
                break;
            case Hero.GLIDE:
                wantZoom -= 0.05f;
                wantRoll = 1.0f;
                wantOff = -30;
                break;
            case Hero.WINDUP:
                wantZoom += 0.10f;
                wantRoll = -1.5f;
                zw = 9;
                break;
            case Hero.DIVE: // 镜头抢在前面往下甩
                wantY = ref + rise * 0.30f;
                wantRoll = 2.4f;
                rw = 10;
                yw = 10;
                break;
            case Hero.LAND:
                wantZoom = 1.08f;
                break;
            case Hero.WALL:
                wantZoom = 1.10f;
                wantOff = 60;
                break;
            case Hero.VAULT:
                wantZoom = 1.10f;
                wantOff = 50;
                wantRoll = -2.6f;
                zw = 7;
                break;
            default:
                break;
        }
        if (h.y < ref) wantY = h.y; // 坠下去时镜头跟着
        if (h.grounded) wantY += M.clamp(h.slope * h.vx * 0.46f, -460, 260); // 顺着坡跑得快时抢在前面，不然人会滑出画面
        if (h.state == Hero.LOTUS && h.t < 0.13f) { // 莲：先收后放
            wantZoom = 1.34f;
            zw = 16;
        } else if (wave < 0.8f) {
            wantZoom = Math.min(wantZoom, 0.84f);
            zw = 7;
        }
        if (whip > 0) {
            whip -= dt;
            ow = 11;
        }
        if (boss.framed()) { // 和「晦」对峙：两个都要在画里，离得越远退得越开
            float apart = Math.abs(boss.x - h.x * side), z = M.clamp(width * 0.93f / (apart + 760), 0.66f, 0.80f), push = 0.3f * (wantZoom - Z0);
            boolean stare = boss.state != Boss.FIGHT;
            if (stare) z = M.clamp(width * 0.48f / (apart + 1), 0.62f, boss.state == Boss.WAKE && boss.age < 3.3f ? 0.94f : 0.84f);
            wantZoom = Math.min(z + Math.max(-0.05f, push), z + 0.06f);
            float gap = (boss.x - h.x * side) * wantZoom, at = stare ? width * (gap > 0 ? 0.60f : 0.40f) - gap : width / 2 - gap * 0.5f; // 人在画面上的真实横坐标
            at = M.clamp(at, width * (stare ? 0.09f : 0.19f), width * (stare ? 0.88f : 0.66f)); // 靠右时别被按键挡住
            wantOff = (side > 0 ? at : width - at) - anchor;
            wantY = ref + Math.max(0, rise - 200) * 0.5f;
            wantRoll *= 0.4f;
            zw = Math.max(zw, 3.4f);
            ow = Math.max(3.2f, Math.min(ow, 7));
        }
        if (shade.present()) { // 领域里：两个人都快，镜头得兼顾左右和上下；无昼里只跟着亮处
            boolean night = shade.act == Shade.NIGHT && shade.dark > 0.3f, stare = shade.state != Shade.FIGHT;
            float tx = night ? shade.poolX : shade.x, ty = night ? shade.poolY : shade.y - 20;
            float dx = M.clamp(tx - h.x * side, -1000, 1000), dy = M.clamp(ty - h.y - 70, -520, 760);
            float z = M.clamp(Math.min(width * 0.80f / (Math.abs(dx) + 560), 600 / (Math.abs(dy) + 330)), 0.60f, night ? 0.88f : 0.94f);
            if (stare) z = Math.min(z, 0.86f);
            wantZoom = z + M.clamp(0.25f * (wantZoom - Z0), -0.03f, 0.06f);
            float at = M.clamp(width / 2 - dx * wantZoom * (stare ? 0.55f : 0.46f), width * 0.18f, width * 0.66f);
            wantOff = (side > 0 ? at : width - at) - anchor;
            float focus = h.y + 70 + dy * (stare ? 0.55f : 0.42f);
            wantY = M.clamp(frame(focus, 352, wantZoom), h.y - 400 / wantZoom, h.y + 56 / wantZoom);
            wantRoll *= 0.5f;
            zw = 4.2f;
            ow = 4.6f;
            float drop = M.smooth(500, 1500, -h.vy); // 往下坠的时候镜头抢到前面去
            wantY -= 210 * drop / wantZoom;
            yw = 7 + 9 * drop;
        }
        if (Eclipse.showing(ultAge)) { // 蚀日：一镜到底，沿着关键点平滑推拉
            int k = 0;
            while (k + 2 < PATH.length && ultAge > PATH[k + 1][0]) k++;
            float[] a = PATH[k], b = PATH[k + 1];
            float u = M.smooth(a[0], b[0], ultAge);
            wantZoom = M.lerp(a[1], b[1], u);
            if (boss.framed() || shade.present()) wantZoom *= 1 - 0.20f * M.smooth(1.9f, 2.5f, ultAge); // 退到把「晦」也看全：它的眼睛正慢慢转过来
            wantOff = width * M.lerp(a[2], b[2], u) - anchor;
            wantY = frame(h.y + M.lerp(a[3], b[3], u), M.lerp(a[4], b[4], u), wantZoom);
            wantRoll = M.lerp(a[5], b[5], u);
            zw = ow = yw = 9;
            rw = 6;
        }
        offV += accel(off, offV, wantOff, ow) * dt;
        off += offV * dt;
        yV += accel(y, yV, wantY, yw) * dt;
        y += yV * dt;
        zoomV += accel(zoom, zoomV, wantZoom, zw) * dt;
        zoom += zoomV * dt;
        rollV += accel(roll, rollV, wantRoll * M.DEG, rw) * dt;
        roll += rollV * dt;
        kvx += (-520 * kx - 26 * kvx) * dt;
        kvy += (-520 * ky - 26 * kvy) * dt;
        kx += kvx * dt;
        ky += kvy * dt;
        trauma = Math.max(0, trauma - 1.9f * dt);
        punch = M.approach(punch, 0, 7, dt);
    }

    /** 蚀日的镜头路线：{时刻, 倍数, 人在画面横向几分之几, 对准人身上多高, 那一点落在画面多高, 倾斜} */
    private static final float[][] PATH = {
            {0, 1.0f, 0.33f, 74, 380, 0}, {0.55f, 1.46f, 0.42f, 92, 360, -1.0f}, {1.45f, 2.05f, 0.45f, 104, 356, -2.6f}, // 随着三印越推越近
            {1.78f, 2.20f, 0.40f, 106, 356, -2.0f}, // 停在指尖
            {2.62f, 0.86f, 0.36f, 84, 384, 1.2f}, // 涟漪越荡越快，镜头跟着退出去，露出整片冻住的天地
            {3.00f, 0.96f, 0.35f, 84, 380, 0.6f}, {3.16f, 1.14f, 0.38f, 84, 376, -2.6f}, // 崩开的一瞬猛地一顶
            {4.12f, 0.92f, 0.35f, 84, 384, -0.5f}, {4.50f, 1.22f, 0.40f, 88, 372, 1.0f}, {4.72f, 0.94f, 0.35f, 80, 384, -0.4f}, {5.5f, 1.0f, 0.33f, 70, 400, 0}};

    /** 把镜头写进 view，返回本帧的倾斜角 */
    float place(View view, float heroX, float anchor, float time) {
        float s = trauma * trauma, n = time * 23;
        // 手持感：极轻的呼吸
        float drift = M.noise(time * 0.55f) - 0.5f, sway = M.noise(time * 0.43f + 50) - 0.5f;
        view.camX = heroX - anchor - off;
        view.camY = y;
        view.shakeX = 34 * s * (M.noise(n) - 0.5f) + 3 * drift + kx;
        view.shakeY = 30 * s * (M.noise(n + 91) - 0.5f) + 3 * sway + ky;
        return roll + (2.4f * s * (M.noise(n + 37) - 0.5f) + 0.2f * drift) * M.DEG;
    }

    float scale() {
        return zoom + punch;
    }
}
