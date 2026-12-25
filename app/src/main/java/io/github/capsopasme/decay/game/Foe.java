package io.github.capsopasme.decay.game;

/**
 * 三种小怪的脾气。都只在出手的那一下伤人，出手前必有一段看得清的蓄势。
 *
 * 怒菇：气冲冲地走过来，蹲一下，整只砸过来，落地喷一团孢子；伞面可以踩，踩上去会把人弹高。
 * 霜魄：浮着，皮厚；一只拳头往后一收，贴着人的高度直轰出来，再飞回去。
 * 三目龙：在前面倒着飞、盯着人笑，忽然收翅俯冲，擦过去再拔高。
 */
final class Foe {
    static final int SHROOM = 0, FROST = 1, DRAKE = 2;
    /** 不是小怪，是「晦」身上打得着的一处；位置由 {@link Combat} 每步摆好 */
    static final int CORE = 3;
    static final float[] HP = {72, 125, 62};
    /** 死后演多久才腾出位置 */
    static final float[] FADE = {1.05f, 1.0f, 1.0f};
    /** 身子中心离脚底多高 */
    private static final float[] MID = {52, 68, 56};

    static final int ROAM = 0, WIND = 1, STRIKE = 2, REST = 3;

    /** 三种小怪各自的一记 */
    private static final Strike[] BLOWS = {Strike.of("怒菇砸", 16, Strike.KNOCK), Strike.of("霜魄拳", 20, Strike.KNOCK), Strike.of("龙俯冲", 14, Strike.FLINCH)};

    /** 硬直：挨了打，招演到一半也得停住 */
    float daze;

    /** 挨了一下。重的能把起手打断；霜魄皮厚，轻的拦不住它 */
    void reel(int weight) {
        daze = Math.max(daze, weight >= 3 ? 0.5f : weight == 2 ? 0.3f : 0.12f);
        if (act == WIND && weight > (kind == FROST ? 1 : 0)) {
            go(REST);
            cool = Math.max(cool, 0.7f);
        }
    }

    int kind, act;
    float x, y, vx, vy, base, hover, hurt, age, phase, tilt;
    /** 血量与血条正在追的旧值 */
    float hp, shown, max;
    boolean alive, thrown, slain;
    /** 从哪个窝里出来的 */
    World.Nest nest;
    /** 正下方的地面，落影子用；悬在沟上时是一个很低的数 */
    float floor;
    /** 当前这一段演了多久、离下次出手还有多久、死了多久 */
    float t, cool, gone = 9;
    /** 朝向 -1 左 1 右（转身时在中间过渡） */
    float face = -1;
    /** 果冻似的压扁拉长：1 是原样 */
    float squash = 1;
    private float squashV;
    /** 走了多少步 */
    float walk;
    /** 霜魄的拳头：0 收在身侧，往外打出去多远；出拳的高度（相对脚底） */
    float punch, punchY;
    /** 刚被撞过、踩过，暂时不再结算 */
    private float bumped;
    private boolean landed, tired;
    private float fromX, fromY, aimX, aimY, aimV;
    /** 身子的半宽、半高（只有 CORE 用得着），和身子中心离脚底多高 */
    float rx = 16, ry = 70, core;
    boolean head;

    float mid() {
        return kind == CORE ? core : MID[kind];
    }

    /** 离 (px,py) 多远：小怪按身子中心算，大家伙按它的边算 */
    float gap(float px, float py) {
        float dx = Math.abs(x - px), dy = Math.abs(y + mid() - py);
        return kind == CORE ? M.hypot(Math.max(0, dx - rx), Math.max(0, dy - ry)) : M.hypot(dx, dy);
    }

    void spawn(int kind, float x, float ground, float age, float phase) {
        this.kind = kind;
        this.x = x;
        this.age = age;
        this.phase = phase;
        base = floor = ground;
        hover = kind == SHROOM ? 0 : kind == FROST ? 26 : 176;
        y = ground + hover;
        vx = vy = hurt = tilt = t = bumped = punch = squashV = walk = 0;
        squash = 1;
        face = -1;
        cool = 0.5f;
        daze = 0;
        act = ROAM;
        hp = shown = max = HP[kind];
        alive = true;
        thrown = landed = tired = slain = false;
        gone = 9;
        nest = null;
    }

    private void go(int a) {
        act = a;
        t = 0;
        landed = false;
    }

    /** 压一下：负值压扁，正值拉长 */
    void squish(float v) {
        squashV += v;
    }

    /** @return 位置可以腾出来了 */
    boolean spare() {
        return kind != CORE && !alive && gone >= FADE[kind];
    }

    void step(float dt, World world, Hero h, Combat c) {
        if (kind == CORE) return;
        if (!alive) {
            gone += dt;
            return;
        }
        age += dt;
        if (daze > 0) daze -= dt;
        else t += dt;
        hurt -= dt;
        cool -= dt;
        bumped -= dt;
        if (hurt < 0.05f) shown = M.approach(shown, hp, 9, dt);
        tilt = M.approach(tilt, 0, 6, dt);
        squashV += ((1 - squash) * 420 - squashV * 13) * dt;
        squash = M.clamp(squash + squashV * dt, 0.45f, 1.5f);
        float want = h.x < x ? -1 : 1;
        if (act != STRIKE) face = M.approach(face, want, 11, dt);
        float px = x;
        if (kind == SHROOM) shroom(dt, world, h, c);
        else if (kind == FROST) frost(dt, h, c);
        else drake(dt, world, h, c);
        if (kind != DRAKE && world.solid(x, y + 40) != null && world.solid(px, y + 40) == null) { // 撞在石壁上
            x = px;
            vx *= -0.35f;
        }
        floor = world.groundBelow(x, y + 30);
        if (kind != SHROOM && act != STRIKE && floor > -9999) base = M.approach(base, M.clamp(floor, base - 300, base + 300), 3, dt); // 顺着地势浮
        if (Math.abs(x - h.x) > 1950 || Math.abs(y - h.y) > 1300 || y < world.bottom) { // 离得远了，回窝里去
            alive = false;
            gone = 9;
        }
    }

    // ---------------------------------------------------------------- 怒菇

    private void shroom(float dt, World world, Hero h, Combat c) {
        float dx = x - h.x, gap = Math.abs(dx);
        if (thrown) {
            vy -= 1500 * dt;
            y += vy * dt;
            x += vx * dt;
            if (act != STRIKE) vx = M.approach(vx, 0, 1.5f, dt);
            float g = world.groundBelow(x, y - vy * dt + 4 + Math.abs(vx) * dt);
            if (act == STRIKE) lash(h, c, x, y + 52, 50, 92);
            if (vy < 0 && y <= g) {
                y = base = g;
                thrown = false;
                squish(-7);
                vx = 0;
                if (act == STRIKE) {
                    c.spore(x, y);
                    go(REST);
                }
            }
            return;
        }
        x += vx * dt;
        vx = M.approach(vx, 0, 5, dt);
        float g = world.groundBelow(x, y + 14);
        if (g < y - 16) { // 被打下了崖
            thrown = true;
            return;
        }
        y = base = g;
        if (act == ROAM) {
            float dir = dx > 0 ? -1 : 1;
            boolean room = world.groundBelow(x + dir * 46, y + 50) > y - 50 && world.solid(x + dir * 46, y + 70) == null;
            float speed = room && gap > 60 && gap < 1100 && Math.abs(h.y - y) < 420 ? 74 : 0;
            x += dir * speed * dt;
            walk += dt * (speed > 0 ? 9.5f : 7); // 到了崖边就原地跺脚
            float land = Math.abs(h.x + h.vx * 1.1f - x); // 它跳得过去的距离里，才值得蹲下去
            if (cool <= 0 && gap > 90 && gap < 800 && land < 330 && Math.abs(h.y - y) < 280 && c.turn()) go(WIND);
        } else if (act == WIND) {
            squash = M.approach(squash, 0.66f, 16, dt);
            squashV = 0;
            if (t > 0.36f) {
                go(STRIKE);
                squash = 1.25f;
                vy = 640;
                vx = M.clamp((h.x + h.vx * 0.74f - x) / 0.74f, -430, 430); // 算好人跑到哪儿，下落时正好砸到
                thrown = true;
            }
        } else if (t > 0.55f) {
            go(ROAM);
            cool = 1.5f;
        }
        touch(h, c);
    }

    /** 主角撞上来、踩上来 */
    private void touch(Hero h, Combat c) {
        if (bumped > 0) return;
        float dx = x - h.x, dy = h.y - y;
        if (Math.abs(dx) < 58 && dy > 62 && dy < 128 && h.vy < -60 && !h.grounded && h.state != Hero.DIVE && !h.acting()) {
            bumped = 0.5f;
            squish(-11);
            c.bounce(this, h);
        } else if (Math.abs(dx) < 40 && Math.abs(dy) < 60) { // 强者走路不让道：小东西自己被撞飞
            bumped = h.state == Hero.DASH ? 0.25f : 0.8f;
            c.bump(this, h);
        }
    }

    // ---------------------------------------------------------------- 霜魄

    private void frost(float dt, Hero h, Combat c) {
        float gap = x - h.x, off = Math.abs(gap), way = gap > 0 ? 1 : -1;
        x += vx * dt;
        vx = M.approach(vx, 0, 5, dt);
        if (thrown) { // 被掀起来也只是一沉一浮
            vy = M.approach(vy, 0, 3, dt);
            y += vy * dt;
            if (Math.abs(vy) < 40) thrown = false;
        } else {
            y = M.approach(y, base + hover + 8 * M.sin(age * 1.9f + phase), 4, dt);
        }
        if (act == ROAM) {
            punch = M.approach(punch, 0, 9, dt);
            if (off > 420 && off < 1100) x -= way * 34 * dt; // 隔着一拳的距离最自在：远了凑上来，近了往后让
            else if (off < 260) x += way * 46 * dt;
            float meet = off - way * h.vx * 0.66f; // 拳头打出去时人在多远
            if (cool <= 0 && meet > 130 && meet < 540 && off > 170 && Math.abs(h.y - y) < 330 && c.turn()) go(WIND);
        } else if (act == WIND) { // 拳头往后收，越收越亮
            punch = M.approach(punch, -46, 10, dt);
            if (t < 0.30f) punchY = M.approach(punchY, M.clamp(h.y + 74 - y, -10, 210), 12, dt); // 最亮的那一刻就认准了高度，这时起跳躲得开
            if (t > 0.44f) {
                go(STRIKE);
                squish(3);
            }
        } else if (act == STRIKE) {
            float reach = 520, out = 0.42f;
            punch = t < out ? reach * M.smooth(0, out, t) : reach * M.smooth(out + 0.5f, out + 0.06f, t);
            if (t < out + 0.12f) lash(h, c, x + face * (58 + punch), y + punchY, 46, 74);
            if (t > out + 0.5f) {
                go(REST);
                punch = 0;
            }
        } else if (t > 0.3f) {
            go(ROAM);
            cool = 1.3f;
        }
        if (act != WIND && act != STRIKE) punchY = M.approach(punchY, 0, 6, dt);
        if (bumped <= 0 && Math.abs(gap) < 50 && Math.abs(h.y + 60 - y - 60) < 90) {
            bumped = 0.8f;
            c.bump(this, h);
        }
    }

    // ---------------------------------------------------------------- 三目龙

    private void drake(float dt, World world, Hero h, Combat c) {
        float gap = x - h.x, off = Math.abs(gap), way = gap > 0 ? 1 : -1, sky = Math.max(base, Math.min(h.y, base + 420)) + hover + 22 * M.sin(age * 1.7f + phase);
        if (thrown) {
            x += vx * dt;
            y += vy * dt;
            vx = M.approach(vx, 0, 4, dt);
            vy = M.approach(vy, 0, 4, dt);
            if (M.hypot(vx, vy) < 90) {
                thrown = false;
                if (act == STRIKE) go(REST);
            }
            return;
        }
        if (act == ROAM) {
            boolean near = off < 620 && !tired && Math.abs(h.y - y) < 700;
            // 人近了就隔着一段绕着看：他进它退，他退它跟；看够了才扑
            float pace = near ? h.vx * 0.90f + way * M.clamp((430 - off) * 1.6f, -240, 240) : tired ? way * 90 : -way * (off < 1100 ? 60 : 0);
            vx = M.approach(vx, pace, 5, dt);
            x += vx * dt;
            float over = world.clear(x + vx * 0.25f, sky - 60); // 前面是山就飞过去，不往石头里钻
            y = M.approach(y, Math.max(sky, over + 120), over > sky - 60 ? 6 : 3, dt);
            tilt = near ? -0.10f : 0.04f;
            if (tired) {
                if (t > 3.2f) { // 歇够了再来
                    tired = false;
                    t = 0;
                }
            } else if (!near) t = 0;
            else if (t > 6f) { // 轮不到它出手，跟久了也就算了
                tired = true;
                t = 0;
            } else if (t > 1.0f && cool <= 0 && off > 120 && c.turn()) go(WIND);
        } else if (act == WIND) {
            vx = M.approach(vx, h.vx + way * M.clamp((460 - off) * 3, -200, 420), 8, dt);
            x += vx * dt;
            y = M.approach(y, sky + 46, 7, dt);
            tilt = M.approach(tilt, -0.34f, 9, dt);
            if (t > 0.42f) {
                go(STRIKE);
                fromX = gap;
                fromY = y;
            }
        } else if (act == STRIKE) { // 一道弧线俯冲过人，再拔起来
            float u = M.clamp(t / 0.95f, 0, 1), px = x, py = y;
            if (u < 0.34f) { // 前三分之一还盯着人，之后就认准了，变向、起跳、瞬步都能躲开
                aimX = h.x;
                aimY = Math.max(h.y, world.groundBelow(h.x + h.vx * 0.33f, h.y + 130)); // 坡上要算到交会处的地面
                aimV = h.vx;
            } else {
                aimX += aimV * dt;
            }
            x = aimX + M.lerp(fromX, -330 * Math.signum(fromX), u * (0.45f + 0.55f * u));
            y = M.lerp(fromY, aimY + 36, (float) Math.sin(Math.PI * Math.pow(u, 1.8))); // 最低点正好在和人交会的那一刻
            vx = (x - px) / Math.max(dt, 1e-4f);
            vy = (y - py) / Math.max(dt, 1e-4f);
            tilt = M.clamp(-vy * 0.0009f, -0.7f, 0.7f);
            lash(h, c, x, y + 56, 56, 66);
            if (u >= 1) {
                go(REST);
                tired = true; // 扑完就飘开，歇一阵
            }
        } else {
            vx = M.approach(vx, h.vx * 0.4f, 2, dt);
            x += vx * dt;
            y = M.approach(y, sky, 2.5f, dt);
            if (t > 0.9f) {
                go(ROAM);
                cool = 1.2f;
            }
        }
    }

    /** 出手的判定：碰到人就算一次，这一招里不再重复 */
    private void lash(Hero h, Combat c, float ax, float ay, float rx, float ry) {
        float k = M.clamp((h.tall() - Hero.LOW) / (138 - Hero.LOW), 0, 1); // 滑铲时身子贴着地，拳头和俯冲都从头顶过去
        if (landed || Math.abs(h.x - ax) > rx || Math.abs(h.y + h.mid() - ay) > ry * M.lerp(0.42f, 1, k)) return;
        landed = c.wound(ax, ay, BLOWS[kind]);
        if (landed && c.touched == Combat.PARRIED) {
            c.rebuff(this, h.x);
            if (alive) go(REST);
        }
    }

    /** 主角转身：跟着镜像 */
    void flip() {
        x = -x;
        vx = -vx;
        face = -face;
        if (kind == FROST) tilt = -tilt; // 另外两只的倾斜是相对自己朝向说的
        aimX = -aimX;
        aimV = -aimV;
        fromX = -fromX;
    }
}
