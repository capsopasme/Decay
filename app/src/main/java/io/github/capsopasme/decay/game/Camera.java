package io.github.capsopasme.decay.game;

/**
 * 运镜。横移、升降、推拉、倾斜各是一根临界阻尼弹簧，目标由角色的动作给出，所以怎么切都不会跳；
 * 震动按“创伤值”的平方衰减，用平滑噪声驱动；打击时再给一记带方向的顿挫。
 */
final class Camera {
    private static final float Z0 = 1.04f;

    /** 世界层放大倍数、倾斜（弧度） */
    float zoom = Z0, roll;
    private float off, y, zoomV, rollV, offV, yV, ref;
    private float trauma, kx, ky, kvx, kvy;
    private float punch;

    /** 猛震一下，0..1，多次不叠加只取大 */
    void shake(float amount) {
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

    private float whip;
    private int shot;

    /** 让世界高度 worldY 落在画面高度 screenY 处，镜头该升到多高 */
    private static float frame(float worldY, float screenY, float z) {
        return worldY - (570 - screenY) / z;
    }

    void snap(float height) {
        ref = height;
        y = height * 0.8f;
        yV = offV = zoomV = rollV = 0;
    }

    private static float accel(float v, float vel, float target, float omega) {
        return omega * omega * (target - v) - 2 * omega * vel;
    }

    /**
     * @param ground 脚下（悬空时取最近踩过的）地面高度
     * @param pit    脚下是空的
     * @param wave   墨莲放出后的时间，没在放给一个大数
     */
    void step(float dt, Hero h, float ground, boolean pit, float wave, float ultAge, float width, float anchor) {
        ref = M.approach(ref, ground, 5, dt);
        float rise = Math.max(0, h.y - ref);
        float wantZoom = M.lerp(Z0, 0.78f, M.smooth(130, 500, rise));
        float wantY = ref * 0.8f + Math.max(0, rise - 80) * 0.72f;
        float wantOff = 0, wantRoll = 0, zw = 4.6f, yw = 7.5f, ow = 4.2f, rw = 6;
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
                wantY = ref * 0.8f + rise * 0.30f;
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
        if (pit && h.y < ref) wantY = Math.max(ref * 0.8f - 380, h.y + 40);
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
        int now = shotOf(ultAge);
        if (now > 0) {
            float u = ultAge - SHOTS[now - 1], at = 0.5f;
            zw = ow = yw = 3;
            if (now == 1) { // 特写：笠檐下的眼
                wantZoom = 5.4f + 1.2f * u;
                wantY = frame(h.y + 158, 350, wantZoom);
                wantRoll = -3;
                at = 0.40f;
            } else if (now == 2) { // 全景：人悬在日轮前
                wantZoom = 0.94f + 0.16f * M.smooth(0, 0.8f, u);
                wantY = frame(h.y + 92, 322, wantZoom);
                wantRoll = 2.2f - 5 * M.smooth(0, 0.8f, u);
            } else if (now == 3) { // 特写：抬起的那一指
                wantZoom = 2.7f + 0.6f * u;
                wantY = frame(h.y + 196, 300, wantZoom);
                wantRoll = 4;
            } else { // 大全景：一笔落下
                wantZoom = 0.84f + 0.05f * u;
                wantY = frame(h.y + 80, 300, wantZoom);
                wantRoll = -1.6f + 2 * u;
                at = 0.36f;
            }
            wantOff = width * at - anchor;
            if (now != shot) { // 硬切
                roll = wantRoll * M.DEG;
                rollV = kx = ky = kvx = kvy = 0;
            }
            // 分镜里构图锁死在人身上，不受弹簧迟滞
            zoom = wantZoom;
            y = wantY;
            off = wantOff;
            zoomV = yV = offV = 0;
        }
        shot = now;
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

    /** 蚀日的四个镜头从何时切起 */
    static final float[] SHOTS = {0.14f, 0.64f, 1.40f, 1.665f, 2.55f};

    /** 0 表示不在分镜里 */
    static int shotOf(float ultAge) {
        for (int i = SHOTS.length - 1; i >= 0; i--) {
            if (ultAge >= SHOTS[i]) return i == SHOTS.length - 1 ? 0 : i + 1;
        }
        return 0;
    }

    /** 正在给特写：第一、第三个镜头 */
    static boolean close(float ultAge) {
        int shot = shotOf(ultAge);
        return shot == 1 || shot == 3;
    }

    /** 把镜头写进 view，返回本帧的倾斜角 */
    float place(View view, float heroX, float anchor, float time) {
        float s = trauma * trauma, n = time * 23;
        // 手持感：极轻的呼吸
        float drift = M.noise(time * 0.55f) - 0.5f, sway = M.noise(time * 0.43f + 50) - 0.5f;
        view.camX = heroX - anchor - off;
        view.camY = y;
        view.shakeX = 30 * s * (M.noise(n) - 0.5f) + 3 * drift + kx;
        view.shakeY = 26 * s * (M.noise(n + 91) - 0.5f) + 3 * sway + ky;
        return roll + (2.4f * s * (M.noise(n + 37) - 0.5f) + 0.2f * drift) * M.DEG;
    }

    float scale() {
        return zoom + punch;
    }
}
