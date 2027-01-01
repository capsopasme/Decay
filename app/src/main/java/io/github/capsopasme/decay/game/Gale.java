package io.github.capsopasme.decay.game;

/**
 * 气浪：手绘的几套形状按帧翻着放，落在世界里的哪儿、朝哪边、多大、带不带速度，都由叫它的人给。
 * 翻页照着手绘动画的拍子来（一张停几帧），大小和位置是连着变的，所以又利落又不跳。
 * 跟着气浪走的空气扭曲、贴地的尘、崩起来的碎屑也从这儿一起放。坐标是真实坐标。
 */
final class Gale {
    static final int SHEET = 2;
    static final int[] BEAM = {GoreArt.BEAM0, GoreArt.BEAM1, GoreArt.BEAM2, GoreArt.BEAM3, GoreArt.BEAM3, GoreArt.BEAM4, GoreArt.BEAM5},
            VIOLET = {GoreArt.VIOLET0, GoreArt.VIOLET1, GoreArt.VIOLET1, GoreArt.VIOLET0},
            BLAST = {GoreArt.BLAST0, GoreArt.BLAST1, GoreArt.BLAST2, GoreArt.BLAST3, GoreArt.BLAST4, GoreArt.BLAST5},
            LOW = {GoreArt.BLAST0, GoreArt.BLAST1, GoreArt.BLAST1, GoreArt.BLAST5},
            FLAME = {GoreArt.FLAME0, GoreArt.FLAME2, GoreArt.FLAME1, GoreArt.FLAME3},
            RAKE = {GoreArt.RAKE}, RIP = {GoreArt.RIP}, ARC0 = {GoreArt.ARC0}, ARC1 = {GoreArt.ARC1}, ARC2 = {GoreArt.ARC2}, SPIKE = {GoreArt.SPIKE}, COIL = {GoreArt.COIL}, CROSS = {GoreArt.CROSS},
            NOVA = {GoreArt.NOVA}, WISP = {GoreArt.WISP}, STREAK = {GoreArt.STREAK}, GUARD = {GoreArt.GUARD}, SHATTER = {GoreArt.SHATTER};
    private static final int[][] HIT = {{GoreArt.HIT0, GoreArt.HIT3}, {GoreArt.HIT1, GoreArt.HIT4}, {GoreArt.HIT2, GoreArt.HIT5}};

    static final class Puff {
        boolean live, back, glow;
        int[] book;
        /** 朝哪边（1 右 -1 左，图都是朝左画的）、转多少、横竖多大、每秒再长几成、淡出从几成开始 */
        float x, y, dir, rot, kx, ky, t, life, vx, vy, growX, growY, fade, alpha, wait, spin;
        int wash;
    }

    private final Puff[] puffs = new Puff[72];
    private int next;
    private final Puppet p;
    private final Bout bout;
    private final Rng rng = new Rng(91);

    /** 贴地的尘：一团一团，越滚越大越淡 */
    private static final int DUST = 90;
    private final float[] dx = new float[DUST], dy = new float[DUST], du = new float[DUST], dv = new float[DUST], ds = new float[DUST], da = new float[DUST], dl = new float[DUST];
    private int nextDust;
    /** 扬起来的是灰还是血雾 */
    float bloody;

    /** 一圈推开的空气 */
    private float airX, airY, airR, airV, airPush;

    Gale(Bout bout, Puppet p) {
        this.bout = bout;
        this.p = p;
        for (int i = 0; i < puffs.length; i++) puffs[i] = new Puff();
    }

    void clear() {
        for (Puff f : puffs) f.live = false;
        airPush = 0;
        java.util.Arrays.fill(dl, 0);
        java.util.Arrays.fill(da, 1);
    }

    Puff puff(int[] book, float x, float y, float dir, float rot, float k, float life) {
        Puff f = puffs[next];
        next = (next + 1) % puffs.length;
        f.live = true;
        f.back = false;
        f.glow = true;
        f.book = book;
        f.x = x;
        f.y = y;
        f.dir = dir;
        f.rot = rot;
        f.kx = f.ky = k;
        f.t = 0;
        f.life = life;
        f.vx = f.vy = f.growX = f.growY = f.wait = f.spin = 0;
        f.fade = book.length > 2 ? 0.86f : 0.35f;
        f.alpha = 1;
        f.wash = -1;
        return f;
    }

    /** 横着喷出去的一道：从 (x,y) 往 dir 方向，够到多远、多粗 */
    Puff beam(float x, float y, float dir, float reach, float thick, float life, boolean mine) {
        Puff f = puff(mine ? VIOLET : BEAM, x, y, dir, 0, 1, life);
        f.kx = reach / 407;
        f.ky = thick / 190;
        f.growX = 0.5f;
        f.growY = 0.35f;
        return f;
    }

    /** 贴着地往两边炸开 */
    Puff blast(float x, float y, float k, float life) {
        Puff f = puff(BLAST, x, y, 1, 0, k, life);
        f.growX = 0.55f;
        f.growY = 0.15f;
        return f;
    }

    /** 打实了：顺着 (ux,uy) 迸出去，weight 0..2 */
    void hit(float x, float y, float ux, float uy, int weight, float k) {
        int w = Math.max(0, Math.min(2, weight));
        Puff f = puff(HIT[w], x, y, rng.next() < 0.5f ? 1 : -1, (float) Math.atan2(uy, ux) - M.PI / 2, k * (0.52f + 0.20f * w), 0.13f + 0.045f * w);
        f.fade = 0.55f;
        f.growX = f.growY = 2.2f;
    }

    /** 挡下来的那一下：冷的，往上下劈开 */
    void clank(float x, float y, float away, float k) {
        for (int i = 0; i < 2; i++) {
            Puff f = puff(GUARD, x, y, 1, i == 0 ? -0.35f * away : M.PI + 0.35f * away, k * (i == 0 ? 0.62f : 0.46f), 0.16f);
            f.fade = 0.4f;
            f.growY = 1.6f;
        }
    }

    /** 推开一圈空气：从多大、每秒涨多少、多用力 */
    void air(float x, float y, float r, float speed, float push) {
        airX = x;
        airY = y;
        airR = r;
        airV = speed;
        airPush = push;
    }

    /** 贴地的尘往 dir 那边卷 */
    void dust(float x, float y, int n, float dir, float speed) {
        for (int i = 0; i < n; i++) {
            float u = rng.next();
            int k = nextDust;
            nextDust = (nextDust + 1) % DUST;
            dx[k] = x + rng.range(-26, 26);
            dy[k] = y + 4 + 10 * u;
            du[k] = (dir == 0 ? (i % 2 == 0 ? -1 : 1) : dir) * speed * (0.25f + 0.75f * u) + rng.range(-50, 50);
            dv[k] = 30 + 120 * rng.next();
            ds[k] = 12 + 18 * rng.next();
            da[k] = 0;
            dl[k] = 0.45f + 0.5f * rng.next();
        }
    }

    /** 崩起来的石渣 */
    void grit(float x, float y, int n, float speed, float along) {
        bout.motes.burst(Motes.CHIP, x, y, n, speed, along, 5, 0.7f, 0xFF4A444E, 0xFF8C838E);
    }

    /** 溅出去的血气：一缕缕红的火星 */
    void sparks(float x, float y, int n, float speed, float along) {
        bout.motes.burst(Motes.SPARK, x, y, n, speed, along, 4.2f, 0.36f, 0xFFFF5A5E, 0xFFFFD8D0);
    }

    void step(float dt) {
        for (Puff f : puffs) {
            if (!f.live) continue;
            if (f.wait > 0) {
                f.wait -= dt;
                continue;
            }
            f.t += dt;
            f.x += f.vx * dt;
            f.y += f.vy * dt;
            f.rot += f.spin * dt;
            f.kx += f.kx * f.growX * dt;
            f.ky += f.ky * f.growY * dt;
            if (f.t >= f.life) f.live = false;
        }
        for (int i = 0; i < DUST; i++) {
            if (da[i] >= dl[i]) continue;
            da[i] += dt;
            du[i] -= du[i] * 4.2f * dt;
            dv[i] -= dv[i] * 2.4f * dt;
            dx[i] += du[i] * dt;
            dy[i] += dv[i] * dt;
        }
        if (airPush > 0.5f) {
            airR += airV * dt;
            airPush = M.approach(airPush, 0, 4.2f, dt);
            bout.lens.wave(airX, airY, airR, airPush);
        }
    }

    private void smoke(Gfx g, View v) {
        p.wash = M.mix(0xFFB4ACB4, 0xFF9A4650, bloody);
        for (int i = 0; i < DUST; i++) {
            if (da[i] >= dl[i]) continue;
            float u = da[i] / dl[i], k = ds[i] / 34 * (0.7f + 0.9f * (1 - (1 - u) * (1 - u)));
            p.begin(g, SHEET, v.sx(dx[i], 0), v.sy(dy[i], 0), 1);
            p.rimGain = 0;
            p.alpha = 0.92f * M.smooth(1, 0.55f, u);
            p.at(0, 0, 0, (i % 3 == 0 ? -k : k) * 1.1f, k);
            p.put(GoreArt.SMOKE0 + (i % 2) * 4 + Math.min(3, (int) (u * 4)));
            p.end();
        }
        p.wash = -1;
        p.rimGain = 1;
    }

    /** back 为真画垫在人身后的那些 */
    void draw(Gfx g, View v, boolean back) {
        if (!back) smoke(g, v);
        boolean any = false;
        for (Puff f : puffs) any |= f.live && f.back == back && f.wait <= 0;
        if (!any) return;
        g.lumen(true);
        for (Puff f : puffs) {
            if (!f.live || f.back != back || f.wait > 0) continue;
            float u = f.t / f.life;
            int i = Math.min(f.book.length - 1, (int) (u * f.book.length));
            p.begin(g, SHEET, v.sx(f.x, 0), v.sy(f.y, 0), 1);
            p.rimGain = 0;
            p.wash = f.wash;
            p.alpha = f.alpha * M.smooth(1, f.fade, u);
            p.at(0, 0, f.rot, -f.dir * f.kx, f.ky);
            p.put(f.book[i]);
            p.end();
        }
        p.wash = -1;
        p.rimGain = 1;
        g.lumen(false);
        for (Puff f : puffs) { // 出手那一下周围一亮
            if (!f.live || f.back != back || f.wait > 0 || !f.glow || f.t > 0.12f) continue;
            g.glow(v.sx(f.x, 0), v.sy(f.y, 0), 150 * Math.min(2, Math.max(f.kx, f.ky)), M.alpha(f.book == VIOLET ? 0xFF8A6CFF : f.book == GUARD ? 0xFFB8A8FF : 0xFFFF3040, 0.34f * f.alpha * (1 - f.t / 0.12f)), true);
        }
    }

    /** 单独摆一件（蓄力的火、掌心的气）：不占格子，每帧自己叫 */
    void put(Gfx g, View v, int part, float x, float y, float dir, float rot, float kx, float ky, float alpha) {
        if (alpha <= 0.01f) return;
        g.lumen(part != GoreArt.WAVE); // 浪是实物，不发光
        p.begin(g, SHEET, v.sx(x, 0), v.sy(y, 0), 1);
        p.rimGain = 0;
        p.alpha = Math.min(1, alpha);
        p.at(0, 0, rot, -dir * kx, ky);
        p.put(part);
        p.end();
        p.rimGain = 1;
        g.lumen(false);
    }
}
