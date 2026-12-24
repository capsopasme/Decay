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
    void step(float dt, float time, Hero h, float ground, boolean pit, float wave, float ultAge) {
        ref = M.approach(ref, ground, 5, dt);
        float rise = Math.max(0, h.y - ref);
        float wantZoom = M.lerp(Z0, 0.80f, M.smooth(130, 520, rise));
        float wantY = ref * 0.8f + Math.max(0, rise - 80) * 0.56f;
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
                wantRoll = -2.2f * M.smooth(0, 0.3f, h.t);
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
                wantRoll = 3.0f;
                rw = 10;
                yw = 10;
                break;
            case Hero.LAND:
                wantZoom = 1.12f;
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
            wantZoom = 1.16f;
            zw = 12;
        } else if (wave < 0.8f) {
            wantZoom = Math.min(wantZoom, 0.84f);
            zw = 7;
        }
        if (ultAge >= 0) {
            float cut = Combat.CLEAVE_AT;
            zw = ultAge < cut ? 3.2f : 11;
            if (ultAge < cut) {
                wantZoom = 1.0f + 0.30f * M.smooth(0.1f, cut, ultAge);
                wantOff = 190 * M.smooth(0, 0.8f, ultAge);
                wantRoll = -4.2f * M.smooth(0.5f, cut, ultAge);
                wantY = h.y - 128;
            } else if (ultAge < Hero.ULT_TIME) {
                wantZoom = 0.90f;
                wantRoll = 1.4f * M.smooth(Hero.ULT_TIME, cut, ultAge);
                wantY = h.y - 170;
                rw = 14;
                yw = 5;
            }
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

    /** 把镜头写进 view，返回本帧的倾斜角 */
    float place(View view, float heroX, float anchor, float time) {
        float s = trauma * trauma, n = time * 23;
        // 手持感：极轻的呼吸
        float drift = M.noise(time * 0.55f) - 0.5f, sway = M.noise(time * 0.43f + 50) - 0.5f;
        view.camX = heroX - anchor - off;
        view.camY = y;
        view.shakeX = 30 * s * (M.noise(n) - 0.5f) + 5 * drift + kx;
        view.shakeY = 26 * s * (M.noise(n + 91) - 0.5f) + 5 * sway + ky;
        return roll + (2.4f * s * (M.noise(n + 37) - 0.5f) + 0.35f * drift) * M.DEG;
    }

    float scale() {
        return zoom + punch;
    }
}
