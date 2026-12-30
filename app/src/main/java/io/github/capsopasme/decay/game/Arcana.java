package io.github.capsopasme.decay.game;

/**
 * 三样新本事：怒潮（一道浪从身后翻上来，把眼前一路冲干净）、镇岳印（一方玉印从天上盖下来，盖到哪儿哪儿平）、
 * 悬镜（身前悬一面古镜，打来的东西照原路还回去）。坐标记世界坐标。
 */
final class Arcana {
    private final Skim game;

    Arcana(Skim game) {
        this.game = game;
        clear();
    }

    void clear() {
        tideAge = sealAge = -1;
        discLeft = 0;
        discAge = flash = 9;
    }

    void shift(float dx) {
        front += dx;
        sealX += dx;
        discX += dx;
    }

    /** 盖印、涨潮的时候天色压一压 */
    float gloom() {
        float a = 0;
        if (tideAge >= 0) a = 0.30f * M.smooth(0, 0.2f, tideAge) * M.smooth(TIDE_TIME, TIDE_TIME - 0.4f, tideAge);
        if (sealAge >= 0) a = Math.max(a, 0.55f * M.smooth(0, 0.2f, sealAge) * M.smooth(SEAL_TIME, SEAL_HIT + 0.15f, sealAge));
        return a;
    }

    void step(float dt) {
        flash += dt;
        if (tideAge >= 0) tide(dt);
        if (sealAge >= 0) seal(dt);
        if (discLeft > 0) disc(dt);
    }

    private static boolean soft(Peril p) {
        return p.live && !p.back && p.brittle();
    }

    // ---------------------------------------------------------------- 怒潮

    private static final float TIDE_TIME = 1.7f;
    private float tideAge = -1, front, base;
    private boolean drenched;

    void tide() {
        Runner h = game.hero;
        tideAge = 0;
        front = h.x - 560;
        base = game.footing;
        drenched = false;
        h.toss();
        h.guard = Math.max(h.guard, 1.3f);
        game.slow(0.45f, 0.2f);
        game.tune.play(Cue.TIDE, 0);
    }

    private void tide(float dt) {
        Runner h = game.hero;
        tideAge += dt;
        front += (h.vx + 1350) * dt;
        base = M.approach(base, game.footing, 5, dt);
        for (Peril p : game.perils) if (soft(p) && p.x < front && p.x > h.x - 260) game.shatter(p, true);
        for (Mob m : game.mobs) if (m.live && m.x < front && m.x > h.x - 260 && m.hurtAge > 0.5f) game.strike(m, 70);
        Titan b = game.titan;
        if (!drenched && game.boss() && b.x - b.girth() * 0.6f < front) {
            drenched = true;
            b.hit(95, b.x - b.girth() * 0.4f, b.y - 30);
            game.jolt(0.8f, 3);
            game.lens.wave(b.x, b.y, 320, 40);
        }
        if (tideAge < 0.9f) game.jolt(0.22f, 0);
        if (game.rng.next() < 0.9f) for (int i = 0; i < 2; i++) game.motes.emit(Motes.GLOW, front - game.rng.range(0, 90), base + game.rng.range(150, 330), h.vx + game.rng.range(300, 1000), game.rng.range(60, 520), game.rng.range(4, 9), 0.4f, game.rng.next() < 0.5f ? 0xFFEFFFFF : 0xFF7AE0FF);
        if (tideAge > TIDE_TIME) tideAge = -1;
    }

    /** 浪在浪头后头 d 远处有多高：浪头最高，往后慢慢塌平 */
    private float swell(float d, float rise, float t, float phase) {
        float h = 340 * M.smooth(-30, 150, d) * (1 - 0.72f * M.smooth(190, 900, d)) * M.smooth(TAIL, 700, d);
        return (h + (17 * M.sin(d * 0.028f - t * 15 + phase) + 9 * M.sin(d * 0.071f + t * 11 + phase * 2)) * M.smooth(0, 120, d) * M.smooth(TAIL, 900, d)) * rise;
    }

    private static final float TAIL = 1600;

    private static int dim(int c, float k) {
        return M.alpha(c, (c >>> 24) / 255f * k);
    }

    /** 一层水：顶上一道亮边，越往下越深；尾巴渐渐淡掉，底下一直铺出屏幕 */
    private void water(Mesh m, float fx, float by, float tall, float lag, float phase, float t, int deep, int mid, int crest) {
        float floor = Math.max(by + 200, 780);
        for (int pass = 0; pass < 4; pass++) {
            m.strip();
            for (int i = 0; i <= 56; i++) {
                float d = i * TAIL / 56, x = fx - d - lag, top = by - swell(d, tall, t, phase), k = M.smooth(TAIL, 760, d) * M.smooth(-20, 170, d); // 前脚和尾巴都化开，不留直边
                if (pass == 0) m.pair(x, top + 150, dim(mid, k), x - 110 * M.smooth(400, 0, d), floor, dim(deep, k * 0.85f));
                else if (pass == 1) m.pair(x, top + 26, dim(mid, k), x, top + 150, dim(mid, k));
                else if (pass == 2) m.pair(x, top + 2, dim(crest, k), x, top + 28, dim(mid, k));
                else m.pair(x, top - 4, M.alpha(0xFFFFFFFF, (crest >>> 24) / 255f * k), x, top + 5, crest & 0xFFFFFF);
            }
        }
    }

    /** 浪头往前卷下来的那一舌：一道越收越尖的弯，外沿挂着白沫 */
    private void curl(Mesh m, float cx, float cy, float r, float wide, float rise, int body, int light) {
        for (int pass = 0; pass < 2; pass++) {
            m.strip();
            for (int i = 0; i <= 30; i++) {
                float u = i / 30f, a = M.lerp(-2.75f, 1.45f, u), rr = r * (1 - 0.30f * u * u), w = wide * (float) Math.pow(1 - u, 0.6) * M.smooth(0, 0.18f, u);
                float c = M.cos(a), sn = M.sin(a);
                if (pass == 0) m.pair(cx + c * rr, cy + sn * rr, M.alpha(light, 0.95f * rise), cx + c * (rr - w), cy + sn * (rr - w), M.alpha(body, 0.85f * rise * M.smooth(0, 0.3f, u)));
                else m.pair(cx + c * (rr + 5), cy + sn * (rr + 5), M.alpha(0xFFFFFFFF, rise * M.smooth(0, 0.25f, u)), cx + c * (rr - 3 - w * 0.12f), cy + sn * (rr - 3 - w * 0.12f), M.alpha(0xFFFFFFFF, 0));
            }
        }
    }

    private void tideBack(Gfx g, View v) {
        float t = game.time, rise = M.smooth(0, 0.22f, tideAge) * M.smooth(TIDE_TIME, TIDE_TIME - 0.45f, tideAge);
        float fx = v.sx(front, 0), by = v.sy(base, 0);
        g.glow(fx - 200, by - 180, 430, M.alpha(0x7830B0FF, rise), true);
        Mesh m = game.mesh.begin(g);
        water(m, fx, by, rise * 1.18f, 90, 2.4f, t, 0xF0031428, 0xE6094270, 0xD848C0E8);
        float top = by - swell(190, rise * 1.18f, t, 2.4f), cx = fx - 190, cy = top + 112 * rise;
        curl(m, cx, cy, 122 * rise + 1, 84 * rise, rise, 0xFF106CA8, 0xFF8CE4FF);
        curl(m, cx + 8, cy + 6, 74 * rise + 1, 30 * rise, rise * 0.8f, 0xFF0C5890, 0xFF5AC8F0);
        for (int i = 0; i < 22; i++) { // 从浪舌上甩出去的水珠
            float u = (t * 1.9f + i * 0.273f) % 1, a = M.lerp(-1.1f, 0.5f, M.hash(i * 7)), far = 122 + 130 * u;
            m.disc(cx + M.cos(a) * far * rise + 40 * u, cy + M.sin(a) * far * rise + 190 * u * u, (7.5f - 5 * u) * rise, M.alpha(0xFFEAFCFF, rise * (1 - u)));
        }
        m.end();
    }

    private void tideFront(Gfx g, View v) {
        float t = game.time, rise = M.smooth(0, 0.22f, tideAge) * M.smooth(TIDE_TIME, TIDE_TIME - 0.45f, tideAge);
        float fx = v.sx(front, 0), by = v.sy(base, 0);
        Mesh m = game.mesh.begin(g);
        water(m, fx, by, rise * 0.60f, 0, 0, t, 0xDC062440, 0xA40E6C9C, 0xEAA0F4FF);
        curl(m, fx - 150, by - swell(170, rise * 0.60f, t, 0) + 56 * rise, 62 * rise + 1, 40 * rise, rise * 0.9f, 0xFF1A8CC4, 0xFFC0F4FF);
        for (int i = 0; i < 16; i++) { // 水里往后扯的几道流纹
            float d = (i * 97 + t * 520) % 1100 + 120, x = fx - d, y = by - swell(d, rise * 0.60f, t, 0) + 30 + 130 * M.hash(i * 13);
            m.line(x, y, x - 60 - 70 * M.hash(i), y + 6, 4, 0.6f, M.alpha(0xFFB8F0FF, 0.45f * rise * M.smooth(1200, 700, d)), 0x00B8F0FF);
        }
        for (int i = 0; i < 26; i++) { // 浪沫
            float seed = M.hash(i * 23 + 5), d = (i * 37 + t * 340) % 520, x = fx - d, y = by - swell(d, rise * 0.60f, t, 0) - 6 - 22 * seed * M.sin(t * 9 + i);
            m.disc(x, y, (4 + 7 * seed) * rise, M.alpha(0xFFF4FFFF, 0.82f * rise * (1 - d / 560)));
        }
        m.end();
    }

    // ---------------------------------------------------------------- 镇岳印

    private static final float SEAL_HIT = 0.44f, SEAL_TIME = 1.7f;
    private float sealAge = -1, sealX, sealY;

    void seal() {
        Runner h = game.hero;
        sealAge = 0;
        sealX = h.x + h.pace * SEAL_HIT + 420;
        if (game.boss()) sealX = M.clamp(game.titan.x, h.x + 340, h.x + 1000);
        float gy = game.road.hill(sealX);
        sealY = gy > Road.NONE ? gy : game.footing;
        h.toss();
        h.guard = Math.max(h.guard, SEAL_HIT + 0.5f);
        game.slow(0.4f, 0.3f);
        game.tune.play(Cue.SEAL, 0);
    }

    private void seal(float dt) {
        float was = sealAge;
        sealAge += dt;
        if (game.boss()) { // 首领一直跟着他跑：落下来的路上盯着它，盖实了也钉在它身上
            Runner h = game.hero;
            if (was < SEAL_HIT) sealX = M.clamp(game.titan.x, h.x + 340, h.x + 1000);
            else sealX += h.vx * dt;
        }
        if (was < SEAL_HIT && sealAge >= SEAL_HIT) stamp();
        if (sealAge > SEAL_TIME) sealAge = -1;
    }

    private void stamp() {
        for (Peril p : game.perils) if (soft(p) && Math.abs(p.x - sealX) < 430) game.shatter(p, true);
        for (Mob m : game.mobs) if (m.live && Math.abs(m.x - sealX) < 430) game.strike(m, 140);
        Titan b = game.titan;
        if (game.boss() && Math.abs(b.x - sealX) < 420 + b.girth()) b.hit(150, b.x, Math.min(b.y, sealY + 200));
        Rng r = game.rng;
        for (int i = 0; i < 26; i++) game.motes.emit(Motes.CHIP, sealX + r.range(-170, 170), sealY + 6, r.range(-620, 620) + game.hero.pace, r.range(260, 1100), r.range(8, 20), 0.75f, i % 3 == 0 ? 0xFFFFD890 : 0xFFD8F4E4);
        game.motes.ring(sealX, sealY + 20, 640, 0.55f, 20, 0, 0xFFFFE0A8);
        game.lens.wave(sealX, sealY, 420, 50);
        game.lens.split(12);
        game.scape.flashColor = 0xFFFFE8C0;
        game.scape.flash = 0.2f;
        game.jolt(1, 3);
        game.stop(0.09f);
        game.punch();
        game.tune.play(Cue.SEAL, 1);
    }

    private void imprint(Gfx g, View v) {
        float a = sealAge - SEAL_HIT;
        if (a < 0) { // 还没落下来：地上先投一块方影
            float k = M.smooth(0, SEAL_HIT, sealAge);
            Mesh m = game.mesh.begin(g);
            m.haze(v.sx(sealX, 0), v.sy(sealY, 0) + 6, 70 + 170 * k, 16 + 20 * k, M.alpha(0xD0100808, k));
            m.end();
            return;
        }
        float fade = M.smooth(SEAL_TIME - SEAL_HIT, 0.6f, a), x = v.sx(sealX, 0), y = v.sy(sealY, 0) + 8, out = M.smooth(0, 0.35f, a);
        mountains(g, x, y, a);
        g.glow(x, y, 330, M.alpha(0x80FF8040, fade), true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        for (int i = 0; i < 2; i++) { // 印痕和往外推的方框
            float w = i == 0 ? 180 : 180 + 320 * out, k = i == 0 ? fade : (1 - out) * fade, d = w * 0.22f;
            if (k <= 0.01f) continue;
            m.line(x - w, y - d * 0.3f, x - w * 0.8f, y + d, 9, M.alpha(0xFFFF6038, k));
            m.line(x - w * 0.8f, y + d, x + w * 0.8f, y + d, 11, M.alpha(0xFFFF7A40, k));
            m.line(x + w * 0.8f, y + d, x + w, y - d * 0.3f, 9, M.alpha(0xFFFF6038, k));
        }
        for (int i = -1; i <= 1; i += 2) { // 两角冲起来的光
            float tall = 420 * M.smooth(0, 0.12f, a) * fade;
            m.line(x + i * 196, y, x + i * 196, y - tall, 40 * fade + 2, 2, M.alpha(0x90FFD080, fade), 0x00FFD080);
        }
        m.end();
        g.save(); // 地上印出来的朱文，跟着路面压扁
        g.translate(x, y + 10);
        g.affine(1.5f, 0, 0, 0.46f, 0, 0);
        g.text("鎮嶽", 2, 34, 96, M.alpha(0xFF4A0804, fade), Gfx.CENTER);
        g.text("鎮嶽", 0, 30, 96, M.alpha(0xFFFF4A24, fade), Gfx.CENTER);
        g.restore();
    }

    /** 落印的一瞬，背后拔起三座山的虚影（镇的就是它），一会儿就散 */
    private void mountains(Gfx g, float x, float y, float a) {
        float rise = M.smooth(0, 0.16f, a), fade = M.smooth(0.95f, 0.3f, a);
        if (fade <= 0.01f) return;
        g.glow(x, y - 230 * rise, 460, M.alpha(0x70FFB450, fade), true);
        Mesh m = game.mesh.begin(g);
        for (int peak = 0; peak < 3; peak++) {
            float at = peak == 0 ? -330 : peak == 1 ? 340 : 10, tall = (peak == 2 ? 560 : peak == 0 ? 380 : 430) * rise, wide = peak == 2 ? 330 : 250;
            float[] ux = {-1, -0.74f, -0.52f, -0.30f, -0.14f, 0, 0.12f, 0.33f, 0.50f, 0.72f, 1};
            float[] uy = {0, 0.30f, 0.38f, 0.72f, 0.70f, 1, 0.78f, 0.64f, 0.34f, 0.25f, 0};
            int top = M.alpha(0xC8101C20, fade), foot = 0x00101C20, rim = M.alpha(0xFFFFDC90, fade * 0.9f);
            for (int i = 0; i + 1 < ux.length; i++) {
                float x0 = x + at + ux[i] * wide, x1 = x + at + ux[i + 1] * wide, y0 = y - uy[i] * tall, y1 = y - uy[i + 1] * tall;
                m.quad(x0, y0, x1, y1, x1, y, x0, y, top, top, foot, foot);
                m.line(x0, y0, x1, y1, 3.5f, 3.5f, M.alpha(rim, uy[i] * fade), M.alpha(rim, uy[i + 1] * fade));
                if (uy[i] > 0.5f) m.line(x0, y0, x0 + (i < 5 ? 26 : -26), y0 + 0.34f * tall, 2.4f, 0.4f, M.alpha(rim, 0.6f * fade), 0x00FFDC90); // 皴
            }
        }
        m.end();
    }

    /** 印身：一方厚青玉玺，面上浅刻云雷纹，顶上两层玉台趴着一头蟠龙钮，垂一束黄绶 */
    private void block(Gfx g, View v) {
        float a = sealAge, down = M.clamp(a / SEAL_HIT, 0, 1);
        float lift = a < SEAL_HIT ? 760 * (1 - down * down * down) : 620 * M.smooth(SEAL_HIT + 0.20f, SEAL_HIT + 0.62f, a);
        float fade = M.smooth(0, 0.08f, a) * M.smooth(SEAL_HIT + 0.62f, SEAL_HIT + 0.34f, a);
        if (fade <= 0.01f) return;
        float squash = a >= SEAL_HIT ? 1 - 0.12f * M.smooth(0.12f, 0, a - SEAL_HIT) : 1;
        float x = v.sx(sealX, 0) - 26, y = v.sy(sealY, 0) + 4 - lift;
        float w = 150, h = 112 * squash, dx = 58, dy = -46;
        float t = y - h, fall = a < SEAL_HIT ? down : 0;
        final float big = 1.22f; // 整方印以脚下为心放大
        g.glow(x, y - 90, 290, M.alpha(0x6040E0B0, fade), true);
        g.glow(x, y, 220, M.alpha(0xA0FF5828, fade), true);
        Mesh m = game.mesh.begin(g);
        m.at(x * (1 - big), y * (1 - big), 0, big, big);
        if (fall > 0) for (int i = 0; i < 9; i++) { // 往下砸的风线
            float px = x - w + i * (2 * w + dx) / 8, len = 130 + 270 * M.hash(i * 11);
            m.line(px, t + dy - 6 - len * fall, px, t + dy - 6, 1, 9, 0x00E8FFF4, M.alpha(0xA0E8FFF4, fade * fall));
        }
        int ink = M.alpha(0xFF05140F, fade), gold = M.alpha(0xFFE8B850, fade), pale = M.alpha(0xFFFFEFB4, fade);
        slab(m, x, y, w, h, dx, dy, fade);
        // 玉里的絮：几团深浅不匀的色
        for (int i = 0; i < 9; i++) {
            float px = x - w + 30 + M.hash(i * 7 + 1) * (2 * w - 60), py = t + 18 + M.hash(i * 13 + 5) * (h - 40);
            m.haze(px, py, 26 + 30 * M.hash(i * 3), 9 + 9 * M.hash(i * 5 + 2), M.alpha(i % 3 == 0 ? 0x70E8FFF2 : 0x660A3A2C, fade));
        }
        // 正面：框线、两边回纹、当中一枚璧，都是阴刻（一道暗、一道亮）
        for (int pass = 0; pass < 2; pass++) {
            float o = pass == 0 ? 0 : 2.6f;
            int c = M.alpha(pass == 0 ? 0xD0083024 : 0xB0E4FFF0, fade);
            float l = x - w + 14 + o, r = x + w - 14 + o, top = t + 13 + o, bot = y - 26 * squash + o;
            m.line(l, top, r, top, 3, c);
            m.line(r, top, r, bot, 3, c);
            m.line(r, bot, l, bot, 3, c);
            m.line(l, bot, l, top, 3, c);
            float mid = (top + bot) / 2, sz = (bot - top) - 18;
            for (int side = -1; side <= 1; side += 2) for (int n = 0; n < 2; n++)
                spiral(m, x + o + side * (38 + n * (sz * 0.82f)), mid - sz / 2, side * sz * 0.62f, sz, c);
            m.arc(x + o, mid, sz * 0.46f, 4.2f, 0, M.TAU, false, c);
            m.arc(x + o, mid, sz * 0.2f, 3.4f, 0, M.TAU, false, c);
        }
        // 印底一道金口，蘸着朱泥
        float base = 17 * squash;
        m.rect(x - w - 4, y - base, x + w, y + 3, M.alpha(0xFFF0502E, fade), M.alpha(0xFF80120A, fade));
        m.quad(x + w, y - base, x + w + dx, y + dy - base, x + w + dx, y + dy + 3, x + w, y + 3, M.alpha(0xFF8C1A10, fade));
        m.line(x - w - 4, y - base, x + w, y - base, 3.5f, gold);
        m.line(x + w, y - base, x + w + dx, y + dy - base, 3, gold);
        // 两层玉台
        float cx = x + dx / 2, cy = t + dy / 2;
        slab(m, cx - dx * 0.39f, cy - dy * 0.39f, w * 0.76f, 17 * squash, dx * 0.78f, dy * 0.78f, fade);
        float c2 = cy - 17 * squash;
        slab(m, cx - dx * 0.29f, c2 - dy * 0.29f, w * 0.60f, 13 * squash, dx * 0.58f, dy * 0.58f, fade);
        dragon(m, cx + 2, c2 - 14 * squash, fade);
        // 黄绶：从龙腹底下穿过来，垂在正面；往下砸时甩在后头往上飘
        float settle = M.smooth(SEAL_HIT, SEAL_HIT + 0.3f, a), wave = 9 * M.sin(game.time * 13);
        float kx = cx - 26, ky = c2 - 16, ex = M.lerp(x - w - 40, x - w * 0.52f, settle) + wave, ey = M.lerp(t - 190, t + h * 0.56f, settle) + wave * 0.5f;
        float qx = M.lerp(x - w * 0.7f, x - w * 0.34f, settle), qy = M.lerp(t - 90, t - 30, settle);
        m.bend(kx, ky, qx, qy, ex, ey, 9, 7, M.alpha(0xFF8C5A10, fade));
        m.bend(kx, ky - 1.5f, qx, qy - 1.5f, ex, ey - 1.5f, 4.5f, 3.5f, M.alpha(0xFFFFD860, fade));
        float hang = M.lerp(-1, 1, settle);
        for (int k = -3; k <= 3; k++) m.line(ex + k * 1.6f, ey + 8 * hang, ex + k * 5.5f + wave * 0.5f, ey + (50 - Math.abs(k) * 3) * hang, 3.2f, 1, M.alpha(0xFFFFC23C, fade), M.alpha(0x70FF9A20, fade));
        m.disc(ex, ey + 3 * hang, 11, ink);
        m.disc(ex, ey + 3 * hang, 8.5f, M.alpha(0xFFE8442A, fade));
        m.disc(ex - 2.5f, ey + 3 * hang - 2.5f, 3, pale);
        m.end();
        m = game.mesh.begin(g);
        m.at(x * (1 - big), y * (1 - big), 0, big, big);
        m.additive(true);
        // 斜过正面的一道宝光
        float sweep = x - w + (2 * w) * ((a * 1.3f + 0.15f) % 1.2f);
        float s0 = M.clamp(sweep, x - w, x + w - 40);
        m.quad(s0 + 34, t + 2, s0 + 66, t + 2, s0 + 32, y - base - 2, s0, y - base - 2, M.alpha(0x50FFFFFF, fade), M.alpha(0x50FFFFFF, fade), M.alpha(0x08FFFFFF, fade), M.alpha(0x08FFFFFF, fade));
        m.line(x - w, t, x + w, t, 2, M.alpha(0x90FFFFFF, fade));
        m.end();
        g.glow(x + (cx + 2 + 82 - x) * big, y + (c2 - 14 - 92 - y) * big, 24, M.alpha(0xD0FF5030, fade), true); // 龙睛
    }

    /** 一块斜看过去的玉版：(x,y) 是正面下沿中点，half 半宽，thick 厚，(dx,dy) 往后退多少 */
    private static void slab(Mesh m, float x, float y, float half, float thick, float dx, float dy, float fade) {
        float t = y - thick;
        int ink = M.alpha(0xFF05140F, fade);
        m.quad(x - half - 5, t - 4, x + half + 3, t - 4, x + half + 3, y + 6, x - half - 5, y + 6, ink);
        m.quad(x - half - 5, t - 3, x - half + dx - 3, t + dy - 5, x + half + dx + 4, t + dy - 5, x + half + 4, t - 3, ink);
        m.quad(x + half, t - 5, x + half + dx + 5, t + dy - 3, x + half + dx + 5, y + dy + 4, x + half, y + 6, ink);
        // 正面上浅下深，侧面背光，顶面受光
        m.quad(x - half, t, x + half, t, x + half, y, x - half, y, M.alpha(0xFF8CD2B4, fade), M.alpha(0xFF66B494, fade), M.alpha(0xFF12443A, fade), M.alpha(0xFF246650, fade));
        m.quad(x + half, t, x + half + dx, t + dy, x + half + dx, y + dy, x + half, y, M.alpha(0xFF2E745E, fade), M.alpha(0xFF205842, fade), M.alpha(0xFF061E18, fade), M.alpha(0xFF0C3226, fade));
        m.quad(x - half, t, x - half + dx, t + dy, x + half + dx, t + dy, x + half, t, M.alpha(0xFFCFF8E4, fade), M.alpha(0xFF9CD8C0, fade), M.alpha(0xFF62AC90, fade), M.alpha(0xFFE8FFF4, fade));
        m.line(x - half, t, x + half, t, 3, M.alpha(0xFFF4FFF8, fade));
        m.line(x + half, t, x + half, y, 2.5f, M.alpha(0x90D8FFF0, fade));
    }

    /** 方回纹：从外往里拐，w 带正负号决定朝哪边卷 */
    private static void spiral(Mesh m, float x, float y, float w, float h, int c) {
        float[] p = {0, 0, 1, 0, 1, 1, 0.22f, 1, 0.22f, 0.34f, 0.66f, 0.34f, 0.66f, 0.66f};
        for (int i = 0; i + 3 < p.length; i += 2) m.line(x + p[i] * w, y + p[i + 1] * h, x + p[i + 2] * w, y + p[i + 3] * h, 3, c);
    }

    /** 蟠龙钮：伏在台上昂首朝前，尾巴在后头卷起。(x,y) 是它踩着的地方 */
    private static void dragon(Mesh m, float x, float y, float fade) {
        int ink = M.alpha(0xFF05140F, fade), jade = M.alpha(0xFF74C2A0, fade), dark = M.alpha(0xFF33806A, fade), lit = M.alpha(0xFFD6FFEA, fade), gold = M.alpha(0xFFE8B850, fade);
        // 里侧的两条腿
        limb(m, x - 40, y - 30, x - 24, y - 16, x - 34, y + 2, 17, 10, ink, dark);
        limb(m, x + 50, y - 38, x + 76, y - 24, x + 70, y, 17, 10, ink, dark);
        // 尾：甩出去再往回卷
        limb(m, x - 62, y - 18, x - 122, y - 2, x - 112, y - 48, 24, 13, ink, jade);
        limb(m, x - 112, y - 48, x - 104, y - 88, x - 76, y - 70, 13, 4, ink, jade);
        // 身子拱起来
        limb(m, x - 66, y - 18, x - 46, y - 82, x - 2, y - 66, 30, 36, ink, jade);
        limb(m, x - 2, y - 66, x + 32, y - 50, x + 44, y - 38, 36, 32, ink, jade);
        // 颈
        limb(m, x + 40, y - 38, x + 70, y - 50, x + 62, y - 82, 30, 24, ink, jade);
        // 脊上的鳍
        for (int i = 0; i < 6; i++) {
            float u = i / 5f, px = M.lerp(x - 56, x + 26, u), py = y - 56 - 30 * M.sin(M.PI * (0.12f + u * 0.72f));
            m.tri(px - 11, py + 7, px - 9, py - 17, px + 9, py + 3, ink);
            m.tri(px - 7, py + 5, px - 7, py - 10, px + 5, py + 3, gold);
        }
        // 头：额、上颚、下颚
        m.disc(x + 68, y - 90, 23, ink);
        m.quad(x + 66, y - 112, x + 120, y - 96, x + 122, y - 80, x + 66, y - 76, ink);
        m.tri(x + 58, y - 78, x + 112, y - 66, x + 66, y - 60, ink);
        m.disc(x + 68, y - 90, 19, jade);
        m.quad(x + 68, y - 107, x + 116, y - 93, x + 117, y - 84, x + 68, y - 80, lit, jade, dark, jade);
        m.tri(x + 66, y - 74, x + 105, y - 67, x + 68, y - 64, dark);
        m.tri(x + 104, y - 82, x + 110, y - 72, x + 114, y - 83, lit); // 獠牙
        m.disc(x + 116, y - 94, 6, jade);
        m.disc(x + 82, y - 94, 6.5f, ink);
        m.disc(x + 82, y - 94, 4, M.alpha(0xFFFF5030, fade));
        // 角和须
        limb(m, x + 62, y - 106, x + 40, y - 130, x + 12, y - 122, 10, 2, ink, gold);
        limb(m, x + 72, y - 108, x + 58, y - 140, x + 30, y - 144, 9, 2, ink, gold);
        limb(m, x + 112, y - 90, x + 142, y - 92, x + 136, y - 118, 4.5f, 1, ink, lit);
        // 外侧的两条腿和爪
        limb(m, x - 52, y - 34, x - 82, y - 22, x - 66, y + 4, 22, 13, ink, jade);
        limb(m, x + 36, y - 38, x + 28, y - 10, x + 48, y + 5, 22, 13, ink, jade);
        for (int k = 0; k < 3; k++) {
            m.tri(x - 70 + k * 9, y + 2, x - 57 + k * 9, y + 13, x - 62 + k * 9, y - 1, gold);
            m.tri(x + 44 + k * 9, y + 3, x + 60 + k * 9, y + 13, x + 53 + k * 9, y, gold);
        }
        // 背上、腿上的受光
        m.bend(x - 58, y - 38, x - 44, y - 87, x - 4, y - 77, 2, 4, lit);
        m.bend(x - 4, y - 77, x + 18, y - 70, x + 36, y - 54, 4, 1.5f, lit);
        for (int i = 0; i < 3; i++) m.arc(x - 30 + i * 24, y - 48 + i * 3, 11, 2.6f, 0.35f, M.PI - 0.35f, true, dark); // 鳞
    }

    /** 描过墨边的一段肢体 */
    private static void limb(Mesh m, float x0, float y0, float cx, float cy, float x1, float y1, float w0, float w1, int ink, int fill) {
        m.bend(x0, y0, cx, cy, x1, y1, w0 + 7, w1 + 5, ink);
        m.bend(x0, y0, cx, cy, x1, y1, w0, w1, fill);
        // 下沿压暗、上沿提亮，扁的色块就有了圆滚滚的玉的分量
        int a = fill & 0xFF000000, shade = M.mix(fill, 0xFF06241C, 0.5f) & 0xFFFFFF | a, glint = M.mix(fill, 0xFFF4FFFA, 0.65f) & 0xFFFFFF | a;
        m.bend(x0, y0 + w0 * 0.24f, cx, cy + (w0 + w1) * 0.12f, x1, y1 + w1 * 0.24f, w0 * 0.42f, w1 * 0.42f, shade);
        m.bend(x0, y0 - w0 * 0.26f, cx, cy - (w0 + w1) * 0.13f, x1, y1 - w1 * 0.26f, w0 * 0.16f, w1 * 0.16f, glint);
    }

    // ---------------------------------------------------------------- 悬镜

    private static final float DISC_TIME = 6, DISC_R = 94, DISC_AHEAD = 270;
    private float discLeft, discAge = 9, flash = 9, discX, discY, beamAge = 9;
    /** 照回去几样（自检用） */
    int reflected;

    void mirror() {
        Runner h = game.hero;
        discLeft = DISC_TIME;
        discAge = 0;
        flash = 9;
        beamAge = 0.6f;
        discX = h.x + 150;
        discY = h.y + 92;
        h.toss();
        game.motes.ring(h.x + DISC_AHEAD, h.y + 92, 180, 0.4f, 10, h.vx, 0xFFE0D0FF);
        game.tune.play(Cue.DISC, 0);
    }

    boolean mirroring() {
        return discLeft > 0;
    }

    private void disc(float dt) {
        Runner h = game.hero;
        discLeft -= dt;
        discAge += dt;
        discX = h.x + M.approach(discX - h.x, DISC_AHEAD, 8, dt);
        discY = M.approach(discY, h.y + 92, 14, dt);
        for (Peril p : game.perils) {
            if (!p.live || p.back) continue;
            if (p.kind == Peril.FIRE) {
                if (Math.abs(p.x - discX) < 64 && Math.abs(p.y - discY) < DISC_R + 26) {
                    game.reflect(p);
                    glint();
                }
            } else if (p.brittle() && p.x > discX - DISC_R && p.x < discX + 60 && Math.abs(Knack.center(p) - discY) < DISC_R + 70) {
                game.shatter(p, true);
                glint();
            }
        }
        for (Mob m : game.mobs) if (m.live && m.hurtAge > 0.4f && Math.abs(m.x - discX) < 50 + m.reach() && Math.abs(m.midY() - discY) < DISC_R + 60) {
            game.strike(m, 40);
            glint();
        }
        beamAge += dt;
        Titan b = game.titan;
        if (game.boss() && discLeft > 0.3f && beamAge > 1.3f) { // 头目在场：镜子攒一口光，照过去
            beamAge = 0;
            flash = 0;
            float bx = b.x - b.girth() * 0.3f, by = b.y - 20;
            b.hit(60, bx, by);
            game.jolt(0.3f, 1);
            game.motes.burst(Motes.SPARK, bx, by, 16, 700, game.hero.vx, 4, 0.35f, 0xFFFFFFFF, 0xFFFFE6A8);
            game.tune.play(Cue.DISC, 1);
        }
    }

    /** 照向头目的那道光 */
    private void beam(Gfx g, View v) {
        Titan b = game.titan;
        float u = beamAge / 0.34f;
        if (u >= 1 || !game.boss()) return;
        float a = 1 - u * u, x0 = v.sx(discX, 0), y0 = v.sy(discY, 0), x1 = v.sx(b.x - b.girth() * 0.3f, 0), y1 = v.sy(b.y - 20, 0);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        m.line(x0, y0, x1, y1, 34 * a, 70 * a, M.alpha(0xFFB890FF, 0.34f * a), M.alpha(0xFFFFD884, 0.34f * a));
        m.line(x0, y0, x1, y1, 14 * a, 30 * a, M.alpha(0xFFFFE6B0, 0.75f * a), M.alpha(0xFFFFE6B0, 0.75f * a));
        m.line(x0, y0, x1, y1, 4.5f, 8, M.alpha(0xFFFFFFFF, a), M.alpha(0xFFFFFFFF, a));
        m.additive(false);
        m.end();
        g.glow(x1, y1, 150 * a + 40, M.alpha(0xFFFFE0A0, 0.8f * a), true);
    }

    private void glint() {
        flash = 0;
        reflected++;
        game.jolt(0.2f, 1);
        game.motes.burst(Motes.SPARK, discX + 30, discY, 9, 560, game.hero.vx, 3.6f, 0.3f, 0xFFFFFFFF, 0xFFC8A8FF);
        game.tune.play(Cue.DISC, 1);
    }

    private void discFront(Gfx g, View v) {
        float pop = M.smooth(0, 0.22f, discAge), out = M.smooth(0, 0.45f, discLeft), a = pop * out;
        if (discLeft < 1.1f) a *= 0.72f + 0.28f * M.sin(discAge * 26);
        float k = (1.5f - 0.5f * pop) * (0.7f + 0.3f * out), t = game.time, x = v.sx(discX, 0), y = v.sy(discY, 0) + 5 * M.sin(t * 2.4f);
        float ring = 1 + 0.10f * M.smooth(0.22f, 0, flash);
        g.glow(x, y, 180 * k, M.alpha(0x609060FF, a), true);
        Mesh m = game.mesh.begin(g);
        m.push();
        m.at(x, y, 0, 0.58f * k * ring, k * ring); // 侧着一点的圆
        for (int i = -1; i <= 1; i += 2) { // 镜下垂的两根穗子
            float sway = 10 * M.sin(t * 3 + i) - 20;
            m.bend(i * 14, DISC_R - 6, i * 16 + sway * 0.3f, DISC_R + 40, i * 20 + sway, DISC_R + 84, 7, 1, M.alpha(0xFFB45CFF, a));
            m.disc(i * 15, DISC_R + 12, 8, M.alpha(0xFFFFD884, a));
        }
        m.oval(0, 0, DISC_R - 12, DISC_R - 12, M.alpha(0x70E8E0FF, a), M.alpha(0x58503090, a)); // 镜面：半透着
        m.arc(0, 0, DISC_R - 3, 24, 0, M.TAU, false, M.alpha(0xFF2A1808, a));
        m.arc(0, 0, DISC_R - 3, 17, 0, M.TAU, false, M.alpha(0xFFB8842C, a));
        m.arc(0, 0, DISC_R + 3, 4, 0, M.TAU, false, M.alpha(0xFFFFE6A8, a));
        m.arc(0, 0, DISC_R - 12, 3, 0, M.TAU, false, M.alpha(0xFFFFE6A8, a));
        for (int i = 0; i < 8; i++) { // 八个乳钉，绕着慢慢转
            float an = t * 0.8f + i * M.TAU / 8, px = M.cos(an) * (DISC_R - 3), py = M.sin(an) * (DISC_R - 3);
            m.disc(px, py, 7.5f, M.alpha(0xFF2A1808, a));
            m.disc(px, py, 5, M.alpha(i % 2 == 0 ? 0xFF8CF4E0 : 0xFFFFF0C0, a));
        }
        m.additive(true);
        float sweep = (t * 0.55f) % 1.6f - 0.8f, cx = sweep * DISC_R, half = (float) Math.sqrt(Math.max(0, 1 - sweep * sweep)) * (DISC_R - 16); // 镜面上扫过一道亮
        m.line(cx + half * 0.3f, -half, cx - half * 0.3f, half, 26, 26, M.alpha(0x48FFFFFF, a), M.alpha(0x10FFFFFF, a));
        m.arc(0, 0, DISC_R - 26, 7, -2.6f, -1.3f, true, M.alpha(0xD0FFFFFF, a));
        if (flash < 0.25f) m.disc(0, 0, DISC_R - 12, M.alpha(0xFFE8DCFF, (1 - flash / 0.25f) * a * 0.45f));
        m.pop();
        m.end();
    }

    // ---------------------------------------------------------------- 画

    /** 在他身后的 */
    void behind(Gfx g, View v) {
        if (sealAge >= 0) imprint(g, v);
        if (tideAge >= 0) tideBack(g, v);
    }

    /** 盖在他身前的 */
    void front(Gfx g, View v) {
        if (sealAge >= 0) block(g, v);
        if (tideAge >= 0) tideFront(g, v);
        if (discLeft > 0) {
            beam(g, v);
            discFront(g, v);
        }
    }
}
