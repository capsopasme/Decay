package io.github.capsopasme.decay.game;

/**
 * 主角的普攻，和 Decay（perf 分支）同一套：远了是「掷影」三段——一线、千本、悬刃；敌人贴身了换「袖刃」四段——掠喉、回风、穿心、葬月。
 * 按一下出一段，按住一段段接下去。时长、出手点、影刃和刀光的画法都照原样，只是打的换成路上的敌人和头目。
 * 手上的活叠在跑、跳、滑的上头，不耽误脚下。
 *
 * 另有一招「返照」：贴身躲过精英、头目的招之后那一小会儿按普攻，人化作一道光掠过去，留下两道交叉的斩痕。
 */
final class Arms implements Combat.Hooks {
    static final int NONE = -1, MELEE = 0, CUT = 1;
    /** 和 {@link Hero} 一致：出刃之后再过这么久，下一刀就能接上 */
    private static final float CHAIN = 0.07f;
    /** 按住不放：头一下等这么久，往后这么密地催下一段 */
    private static final float HOLD_FIRST = 0.26f, HOLD_AGAIN = 0.10f;
    /** 影刃飞多远就散了；比这远的敌人也不去瞄 */
    private static final float RANGE = 950;
    /** 出手点按体型缩放，同 {@link Combat} */
    private static final float U = Rig.S / 0.84f;

    /** 袖刃四段：往前、往后够多远，上下多高，多疼 */
    private static final float[] FRONT = {240, 245, 345, 285}, BACK = {40, 45, 20, 215}, TALLNESS = {170, 185, 150, 240};
    private static final int[] EDGE_HURT = {9, 9, 14, 22};
    /** 影刃：扎进去、炸开各多疼；千本只算扎的那一下 */
    private static final int KUNAI_HURT = 3, KUNAI_BURST = 2, NEEDLE_HURT = 1;

    private final Skim game;
    /** 只借它凝刃、摆刃的那几个阵式和影刃本身；怎么飞、打着谁由这里管 */
    final Combat kit;
    private final float[] vy = new float[Combat.BLADES];
    private final boolean[] aimed = new boolean[Combat.BLADES];
    private final Object[] stuck = new Object[Combat.BLADES];

    /** 眼下哪一套、第几段、起手多久了 */
    int kind = NONE, combo;
    private float t, keep, repeat;
    private boolean fired, queued;
    private int beat, lastKind;
    /** 键还按着 */
    boolean held;
    /** 够得着：普攻换成袖刃 */
    boolean near;

    /** 最近一招的名字、报出来多久了 */
    String name = "";
    private static final String[] TOSS_NAMES = {"掷影·跳星", "掷影·焚符", "掷影·裂棱", "掷影·引雷"};
    float nameAge = 9;

    Arms(Skim game, long seed) {
        this.game = game;
        kit = new Combat(seed, this);
    }

    void clear() {
        kind = NONE;
        combo = 0;
        t = keep = 0;
        fired = queued = held = near = false;
        nameAge = 9;
        window = 0;
        cutAge = 9;
        kit.clear();
        java.util.Arrays.fill(stuck, null);
    }

    /** 收招：挨打、上坐骑、放大招 */
    void cancel() {
        kind = NONE;
        queued = false;
        keep = 0;
        game.hero.settleArms();
    }

    // ---------------------------------------------------------------- 按键

    /** 按下 */
    void hold() {
        held = true;
        repeat = HOLD_FIRST;
        attack();
    }

    void release() {
        held = false;
    }

    private boolean able() {
        int s = game.hero.state;
        return (game.phase == Skim.PLAY || game.phase == Skim.TITLE) && s != Runner.RIDE && s != Runner.DEAD && s != Runner.RISEN && s != Runner.REEL && game.knack.rite < 0;
    }

    void attack() {
        if (!able()) return;
        if (window > 0) {
            counter();
            return;
        }
        if (kind != NONE) {
            queued = true;
            return;
        }
        near = near(205);
        int k = near ? MELEE : CUT;
        combo = keep > 0 && k == lastKind ? (combo + 1) % chain(k) : 0;
        if (k == CUT && game.darts.armed()) combo %= 2; // 扔飞行道具只有左右手两段
        start(k);
    }

    private static int chain(int kind) {
        return kind == MELEE ? 4 : 3;
    }

    private void start(int k) {
        kind = lastKind = k;
        t = 0;
        fired = queued = false;
        beat = 0;
        game.hero.art(k, combo);
        name = k == MELEE ? Hero.MELEE_NAMES[combo] : game.darts.armed() ? TOSS_NAMES[game.darts.kind - Loot.STAR] : Hero.CUT_NAMES[combo];
        nameAge = 0;
    }

    /** 接下一段：离得近了就换成袖刃，远了就换成暗器，段数接着数 */
    private void follow() {
        near = near(205);
        int k = near ? MELEE : CUT;
        combo = k == CUT && game.darts.armed() ? (combo + 1) % 2 : Math.min(combo + 1, chain(k) - 1);
        start(k);
    }

    private void finish() {
        boolean again = queued;
        keep = kind == MELEE && combo == 3 ? 0 : 0.42f;
        kind = NONE;
        game.hero.settleArms();
        if (again) attack();
    }

    /** reach 这么近的前头有没有东西可劈 */
    private boolean near(float reach) {
        Runner h = game.hero;
        for (Mob m : game.mobs) if (m.live && m.x - h.x > -60 && m.x - m.reach() - h.x < reach && Math.abs(m.midY() - h.y - 74) < 170) return true;
        for (Peril p : game.perils) if (p.live && p.kind == Peril.FIRE && !p.back && p.x > h.x && p.x < h.x + reach && Math.abs(p.y - h.y - 70) < 110) return true;
        for (Peril p : game.perils) if (p.live && p.kind == Peril.PUPPET && p.age >= p.wind && p.x > h.x && p.x < h.x + reach) return true;
        Titan b = game.titan;
        return game.boss() && b.open() && b.x - b.girth() - h.x < reach && Math.abs(b.y - h.y - 80) < b.girth() + 80;
    }

    // ---------------------------------------------------------------- 更新

    // ---------------------------------------------------------------- 返照

    /** 还能返照多久 */
    float window;
    private static final float CUT_HIT = 0.20f, CUT_LIFE = 0.95f, CUT_REACH = 1300;
    float cutAge = 9;
    /** 从哪儿掠出去、斩在哪儿（世界坐标） */
    private float fromX, fromY, cutX, cutY;
    private boolean cutDone;
    private final float[] lean = new float[2];

    void opening(float seconds) {
        window = seconds;
    }

    private void counter() {
        window = 0;
        cancel();
        Runner h = game.hero;
        float tx = 0, ty = 0, best = CUT_REACH;
        Titan b = game.titan;
        if (game.boss() && b.open() && b.x > h.x && b.x - h.x < CUT_REACH) {
            tx = b.x - b.girth() * 0.25f;
            ty = b.y;
            best = 0;
        }
        for (Mob m : game.mobs) if (m.live && m.x > h.x - 40 && m.x - h.x < best) {
            best = m.x - h.x;
            tx = m.x;
            ty = m.midY();
        }
        if (best >= CUT_REACH) { // 前头没有人：朝前劈一道大的
            tx = h.x + 420;
            ty = h.y + 80;
        }
        fromX = h.x;
        fromY = h.y + 70;
        cutX = tx;
        cutY = ty;
        cutAge = 0;
        cutDone = false;
        lean[0] = game.rng.range(0.50f, 0.66f);
        lean[1] = -game.rng.range(0.50f, 0.66f);
        game.cine.play(Cine.COUNTER, M.lerp(h.x, tx, 0.62f), M.lerp(h.y + 70, ty, 0.62f));
        h.art(MELEE, 2);
        h.guard = Math.max(h.guard, 1.0f);
        h.boost = Math.max(h.boost, 220);
        game.fx.ghost(game.body, h.rig, 0xFFB08CFF, 0.7f, 0.9f);
        game.surge(1, -900, 160);
        game.shine(1.6f, 0.8f, -0.2f);
        game.tune.play(Cue.COUNTER, 0);
        name = "返照";
        nameAge = 0;
    }

    /** 走真实时间：慢动作里这两刀照样利落 */
    void counterStep(float real) {
        window -= real;
        if (cutAge >= CUT_LIFE) return;
        cutAge += real;
        if (cutDone || cutAge < CUT_HIT) return;
        cutDone = true;
        Runner h = game.hero;
        for (Mob m : game.mobs) if (m.live && Math.abs(m.x - cutX) < 260 && Math.abs(m.midY() - cutY) < 260) game.strike(m, 64);
        for (Peril p : game.perils) if (p.live && (p.kind == Peril.FIRE || p.brittle()) && p.x > fromX - 40 && p.x < cutX + 260 && Math.abs(p.y - cutY) < 260) game.shatter(p, true);
        Titan b = game.titan;
        if (game.boss() && Math.abs(b.x - cutX) < 320) b.hit(90, cutX, cutY);
        game.knack.gain(0.08f);
        game.stop(0.05f);
        game.jolt(0.7f, 3);
        game.lens.split(10);
        game.lens.wave(cutX, cutY, 240, 30);
        game.scape.flashColor = 0xFFC8B0FF;
        game.scape.flash = 0.18f;
        for (int i = 0; i < 2; i++) {
            float dx = M.cos(lean[i]) * 220, dy = M.sin(lean[i]) * 220;
            for (int j = 0; j < 9; j++) {
                float u = game.rng.range(-1, 1);
                game.motes.emit(Motes.SPARK, cutX + dx * u, cutY + dy * u, game.rng.range(-200, 500) + h.vx * 0.5f, game.rng.range(-250, 350), 3.4f, 0.45f, i == 0 ? 0xFFFFF4FF : 0xFFC0A0FF);
            }
        }
    }

    /** 掠过去的光痕和交叉的两道斩痕 */
    void drawCounter(Gfx g, View v) {
        if (cutAge >= CUT_LIFE) return;
        float a = cutAge, fade = M.smooth(CUT_LIFE, 0.45f, a);
        float x0 = v.sx(fromX, 0), y0 = v.sy(fromY, 0), x1 = v.sx(cutX, 0), y1 = v.sy(cutY, 0);
        float go = M.smooth(0, 0.09f, a), tail = M.smooth(0.08f, 0.40f, a);
        g.glow(x1, y1, 240 * (1 - M.smooth(0.2f, 0.7f, a)) + 30, M.alpha(0xA08A4CFF, fade), true);
        Mesh m = game.mesh.begin(g);
        m.additive(true);
        if (tail < 1) { // 掠过去的那一线：头快尾慢
            float hx = M.lerp(x0, x1, go), hy = M.lerp(y0, y1, go), tx = M.lerp(x0, x1, tail * go), ty = M.lerp(y0, y1, tail * go);
            m.line(tx, ty, hx, hy, 0.5f, 34 * (1 - tail), 0x008A4CFF, M.alpha(0x908A4CFF, fade));
            m.line(tx, ty, hx, hy, 0.5f, 9 * (1 - tail) + 1, 0x00FFFFFF, M.alpha(0xF0FFFFFF, fade));
        }
        for (int i = 0; i < 2; i++) { // 两道斩痕：一先一后从一头扫到另一头
            float born = 0.07f + i * 0.07f, k = M.smooth(born, born + 0.07f, a);
            if (k <= 0) continue;
            float len = 250 + 30 * i, c = M.cos(lean[i]), s = -M.sin(lean[i]);
            float ax = x1 - c * len, ay = y1 - s * len, bx = x1 - c * len + 2 * c * len * k, by = y1 - s * len + 2 * s * len * k, mx = (ax + bx) / 2, my = (ay + by) / 2;
            float thin = M.smooth(born + 0.10f, CUT_LIFE, a), w = 26 * (1 - thin) + 1.2f;
            float apart = 10 * M.smooth(CUT_HIT, CUT_LIFE, a); // 斩开之后两半错开一点
            for (int half = -1; half <= 1; half += 2) {
                float ox = -s * apart * half * 0.5f, oy = c * apart * half * 0.5f;
                if (half > 0 && apart < 0.4f) break;
                m.line(ax + ox, ay + oy, mx + ox, my + oy, 0, w * 1.9f, 0x007A40FF, M.alpha(0x807A40FF, fade));
                m.line(mx + ox, my + oy, bx + ox, by + oy, w * 1.9f, 0, M.alpha(0x807A40FF, fade), 0x007A40FF);
                m.line(ax + ox, ay + oy, mx + ox, my + oy, 0, w * 0.6f, 0x00FFFFFF, M.alpha(0xFFFFFFFF, fade));
                m.line(mx + ox, my + oy, bx + ox, by + oy, w * 0.6f, 0, M.alpha(0xFFFFFFFF, fade), 0x00FFFFFF);
            }
            if (k < 1) Gem.twinkle(m, bx, by, 30, lean[i], 0xFFFFFFFF);
        }
        m.end();
    }

    void step(float dt) {
        Runner h = game.hero;
        nameAge += dt;
        keep -= dt;
        near = near(kind == MELEE ? 270 : 205);
        if (held && (repeat -= dt) < 0) {
            repeat = HOLD_AGAIN;
            attack();
        }
        if (kind != NONE && !able()) cancel();
        if (kind == CUT) {
            t += dt;
            if (!fired && t >= Hero.CUT_HIT[combo]) {
                fired = true;
                struck(combo);
            }
            if (combo == 2 && (beat == 0 && t >= Hero.LOOSE_AT || beat == 1 && t >= Hero.CLOSE_AT)) followed(beat++);
            if (queued && combo < 2 && t > Hero.CUT_HIT[combo] + CHAIN) follow();
            else if (t > Hero.CUT_TIME[combo]) finish();
        } else if (kind == MELEE) {
            t += dt;
            float hit = Hero.MELEE_HIT[combo];
            if (!fired && t >= hit) {
                fired = true;
                slashed(combo);
            }
            if (queued && fired && combo < 3 && t > hit + Hero.MELEE_NEXT[combo]) follow();
            else if (t > Hero.MELEE_TIME[combo]) finish();
        }
        for (int i = 0; i < Combat.BLADES; i++) blade(i, dt, h);
    }

    private void struck(int n) {
        Runner h = game.hero;
        if (game.darts.armed() && n < 2) { // 揣着飞行道具：扔出去的是它
            game.darts.launch(h);
            game.fx.pop(h.x + 74 * U, h.y + 100 * U, 58);
            game.surge(0.5f, -300, 90);
            return;
        }
        if (n == 0) {
            kit.single(h.x, h.y);
            game.fx.pop(h.x + 78 * U, h.y + 104 * U, 46);
            game.surge(0.42f, -260, 60);
        } else if (n == 1) {
            kit.volley(h.x, h.y);
            game.fx.pop(h.x + 72 * U, h.y + 94 * U, 54);
            game.surge(0.55f, -320, 160);
        } else {
            kit.gather(h.x, h.y, Hero.LOOSE_AT - 0.01f);
            game.surge(0.25f, 0, -260);
        }
        for (int i = 0; i < Combat.BLADES; i++) if (kit.blades[i].phase != Combat.Blade.NONE && kit.blades[i].age <= 0) { // 刚凝出来的：飞之前得瞄一下
            aimed[i] = false;
            vy[i] = 0;
            stuck[i] = null;
        }
        game.tune.play(Cue.THROW, n == 2 ? 1 : 0);
    }

    private void followed(int n) {
        Runner h = game.hero;
        if (n == 0) {
            game.fx.pop(h.x + 40 * U, h.y + 130 * U, 80);
            game.surge(1, -620, 200);
            game.shine(1.1f, 0.6f, -0.6f);
            game.jolt(0.3f, 0);
            game.lens.smear(-46, 0);
            game.lens.split(5);
        } else {
            kit.detonate();
            game.surge(0.5f, 0, -200);
        }
    }

    // ---------------------------------------------------------------- 影刃

    private void blade(int i, float dt, Runner h) {
        Combat.Blade b = kit.blades[i];
        if (b.phase == Combat.Blade.NONE) return;
        b.age += dt;
        b.spin += dt * (b.phase == Combat.Blade.FLY ? 26 : 3);
        if (b.phase == Combat.Blade.HOVER) {
            if (!b.needle) { // 跟着人走，微微浮沉
                b.x = h.x + b.ox;
                b.y = h.y + b.oy + 3 * M.sin(b.age * 7 + b.ox);
            } else b.x += h.vx * dt;
            b.wait -= dt;
            if (b.wait <= 0) {
                b.phase = Combat.Blade.FLY;
                b.age = 0;
                b.fromX = b.x;
            }
        } else if (b.phase == Combat.Blade.FLY) {
            if (!aimed[i]) aim(i, b, h);
            float px = b.x + h.vx * dt;
            b.x += (b.vx + h.vx) * dt;
            b.y += vy[i] * dt;
            b.fromX += h.vx * dt;
            Object hit = touched(Math.min(px, b.x), Math.max(px, b.x), b.x, b.y);
            if (hit != null) stick(i, b, hit);
            else if (b.x - b.fromX > RANGE) b.phase = Combat.Blade.NONE;
            else if (b.y < game.road.hill(b.x) - 6) { // 钉进地里，溅一点火星
                b.phase = Combat.Blade.NONE;
                burst(b.x, b.y + 10, false);
            }
        } else {
            boolean gone = !there(stuck[i], b.age);
            if (!gone) {
                b.x = x(stuck[i]) + b.ox;
                b.y = y(stuck[i]) + b.oy;
            } else b.x += h.vx * dt;
            b.fuse -= dt;
            if (b.fuse <= 0 || gone) {
                b.phase = Combat.Blade.NONE;
                burst(b.x, b.y, !b.needle);
                if (!gone && !b.needle) damage(stuck[i], KUNAI_BURST, false, b.x, b.y);
                stuck[i] = null;
            }
        }
    }

    /** 出手的那一刻瞄一眼：头目优先，不然瞄前头最近的那只；什么都没有就平射 */
    private void aim(int i, Combat.Blade b, Runner h) {
        aimed[i] = true;
        float speed = Math.abs(b.vx), tx = 0, ty = 0, best = RANGE;
        Titan t = game.titan;
        float cy = b.needle ? h.y + 100 * U : b.y; // 千本整排一个方向，上下的间距不收拢
        if (game.boss() && t.open() && t.x > b.x) {
            tx = t.x;
            ty = t.y;
            best = 0;
        }
        for (Mob m : game.mobs) if (m.live && m.x > b.x && m.x - h.x < best && Math.abs(m.midY() - cy) < 420) {
            best = m.x - h.x;
            tx = m.x;
            ty = m.midY();
        }
        if (best >= RANGE) return;
        float a = M.clamp((float) Math.atan2(ty - cy, Math.max(120, tx - b.x)), -0.75f, 0.75f);
        b.vx = M.cos(a) * speed;
        vy[i] = M.sin(a) * speed;
        b.tilt = -a; // 屏幕上 y 朝下
    }

    private Object touched(float lo, float hi, float x, float y) {
        for (Mob m : game.mobs) {
            if (!m.live) continue;
            float rx = m.reach(), ry = m.elite() ? 130 : 55;
            if (Math.abs(m.midY() - y) < ry && m.x + rx > lo && m.x - rx < hi) return m;
        }
        return game.boss() && game.titan.touch(x, y) ? game.titan : null;
    }

    private void stick(int i, Combat.Blade b, Object hit) {
        b.phase = Combat.Blade.STUCK;
        b.age = 0;
        b.fuse = 1.1f;
        stuck[i] = hit;
        boolean big = hit instanceof Titan;
        b.ox = big ? M.clamp(b.x - x(hit), -90, 40) : game.rng.range(-9, 5);
        b.oy = big ? M.clamp(b.y - y(hit), -110, 110) : M.clamp(b.y - y(hit), -90, 90);
        b.tilt += game.rng.range(-0.2f, 0.2f);
        pierced(b.x, b.y);
        damage(hit, b.needle ? NEEDLE_HURT : KUNAI_HURT, b.needle, b.x, b.y);
    }

    private static boolean there(Object o, float since) {
        if (o instanceof Mob) {
            Mob m = (Mob) o;
            return m.live && m.age >= since; // 同一个位子换了一只新的就不算
        }
        return o != null && ((Titan) o).live && ((Titan) o).fighting();
    }

    private static float x(Object o) {
        return o instanceof Mob ? ((Mob) o).x : ((Titan) o).x;
    }

    private static float y(Object o) {
        return o instanceof Mob ? ((Mob) o).midY() : ((Titan) o).y;
    }

    private void damage(Object o, int hurt, boolean light, float x, float y) {
        if (o instanceof Mob) game.strike((Mob) o, hurt, light);
        else ((Titan) o).hit(hurt, x, y);
        game.knack.gain(light ? 0.004f : 0.016f);
    }

    // ---------------------------------------------------------------- 袖刃

    private void slashed(int n) {
        Runner h = game.hero;
        game.blades.cut(n, h.x, h.y, h.vx);
        float front = FRONT[n], back = BACK[n];
        boolean any = false;
        for (Mob m : game.mobs) {
            if (!m.live) continue;
            float dx = m.x - h.x;
            if (dx - m.reach() > front || dx + m.reach() < -back || Math.abs(m.midY() - h.y - 74) > TALLNESS[n]) continue;
            game.strike(m, EDGE_HURT[n], false);
            game.knack.gain(0.035f);
            any = true;
        }
        for (Peril p : game.perils) { // 傀儡一刀断线，墨字墨影一刀斩散
            if (!p.live || p.still || p.kind != Peril.PUPPET && p.kind != Peril.ECHO && p.kind != Peril.INK && p.kind != Peril.SNOW) continue;
            if (p.age < p.wind || p.x < h.x - 40 || p.x - (p.kind == Peril.INK ? p.k : 0) > h.x + front) continue;
            float mid = p.kind == Peril.ECHO ? p.y + p.trail.height(p.trail.now - p.delay) + 55 : p.y + (p.low + Math.min(p.high, p.low + 140)) / 2;
            if (Math.abs(mid - h.y - 60) > 170) continue;
            game.cut(p);
            any = true;
        }
        for (Peril p : game.perils) { // 火弹能一刀斩回去
            if (!p.live || p.kind != Peril.FIRE || p.back || p.x < h.x - 40 || p.x > h.x + front || Math.abs(p.y - h.y - 60) > 140) continue;
            game.reflect(p);
            any = true;
        }
        Titan b = game.titan;
        if (game.boss() && b.open() && b.x - b.girth() - h.x < front && b.x > h.x - back && Math.abs(b.y - h.y - 80) < b.girth() + (n == 3 ? 140 : 80)) {
            b.hit(EDGE_HURT[n], b.x - b.girth() * 0.5f, M.clamp(h.y + 90, b.y - 80, b.y + 80));
            game.knack.gain(0.04f);
            any = true;
        }
        if (any) {
            game.stop(0.045f);
            game.punch();
            game.jolt(0.3f, n == 3 ? 3 : 1);
        }
        float k = n == 3 ? 1 : 0.5f + 0.1f * n;
        game.surge(k, n == 3 ? 0 : -520 - 200 * n, n == 1 ? 500 : 80);
        game.shine(0.5f, 0.7f, -0.2f);
        if (n == 3) {
            game.fx.ring(h.x, h.y, 250);
            if (h.grounded) game.fx.dust(h.x, h.y, 0.7f, 0);
            game.lens.split(8);
            game.lens.rush(0.05f);
        } else if (n == 2) game.lens.smear(-40, 0);
        game.tune.play(Cue.SLASH, n);
    }

    /** 世界整个往回挪一截 */
    void shift(float dx) {
        fromX += dx;
        cutX += dx;
        for (Combat.Blade b : kit.blades) {
            b.x += dx;
            b.fromX += dx;
        }
    }

    // ---------------------------------------------------------------- 影刃扎中、炸开

    @Override
    public void pierced(float x, float y) {
        game.fx.splash(x, y, 3, 380, 1, 0.5f);
        game.fx.pop(x, y, 26);
    }

    @Override
    public void burst(float x, float y, boolean hot) {
        game.fx.pop(x, y, hot ? 118 : 46);
        if (!hot) return;
        game.fx.burst(x, y, 6, 320, 13, 0.5f);
        game.fx.splash(x, y, 6, 520, 1, 0.5f);
        game.lens.split(4);
        game.jolt(0.22f, 0);
    }

    // 下面这些是那边原版才有的场面，跑酷里用不着

    @Override
    public void hit(float x, float y, boolean kill, int weight) {
    }

    @Override
    public void hatOpened(float x, float y) {
    }

    @Override
    public void hatCaught() {
    }

    @Override
    public void cleaved() {
    }

    @Override
    public int wounded(float x, float y, Strike s) {
        return Combat.MISS;
    }

    @Override
    public void bounced(float x, float y) {
    }

    @Override
    public void spored(float x, float y) {
    }

    @Override
    public void riposted(float x, float y) {
    }

    @Override
    public float carved(float amount, boolean head, float x, float y, float away, int weight) {
        return 0;
    }
}
