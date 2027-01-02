package io.github.capsopasme.decay.game;

/**
 * 终极一战之一：芥子园里左右随便走，井、院门、跷跷板、秋千、大树、床单都用得上。
 * 打的规矩在 {@link Bout}，场地是 {@link Yard}，对面是 {@link Kid}。
 */
final class Duel extends Bout {
    final Yard yard;
    final Kid kid;
    final Giant giant;
    final Marbles marbles;
    final KidStage stage;
    final Tex shot;

    Duel(Skim skim, Assets.Loader l, long seed) {
        this(skim, l, seed, new Yard(l));
    }

    private Duel(Skim skim, Assets.Loader l, long seed, Yard yard) {
        super(skim, yard.world, seed);
        this.yard = yard;
        combat.glass = new int[]{0xFFEAF3FF, 0xFFBFD0FF, 0xFFE4D8FF, 0xFFFFF0C8};
        marbles = new Marbles(l);
        kid = new Kid(this, yard, l, seed + 3);
        giant = new Giant(kid.body.p);
        shot = skim.kidShot;
        stage = new KidStage(this);
    }

    @Override
    Nemesis foe() {
        return kid;
    }

    @Override
    float foeX() {
        return kid.x;
    }

    @Override
    float foeY() {
        return kid.y;
    }

    @Override
    float wide() {
        return Yard.WIDE;
    }

    @Override
    float intro() {
        return INTRO;
    }

    @Override
    void begin() {
        diff = skim.bossDiff(Skim.KID);
        yard.clear();
        java.util.Arrays.fill(yard.lost, false);
        yard.lay();
        reset(150, 40);
        night = 0;
        orb = 9;
        glass = 0;
        java.util.Arrays.fill(crackAge, 99);
        kid.setDifficulty(diff);
        kid.arrive();
        hints = skim.hintsOn && skim.visits("kidseen") < 3;
    }

    @Override
    void finish() {
        if (act == END) return;
        kid.state = Kid.FALL;
        kid.t = 0;
        super.finish();
    }

    @Override
    boolean frozen() {
        return yard.folding >= 0;
    }

    @Override
    boolean riding() {
        return hero.grounded && hero.feet == yard.seat;
    }

    @Override
    void before(float dt) {
        folding(dt);
    }

    @Override
    void field(float dt, float drift) {
        boolean onSaw = kid.grounded && kid.state == Kid.FIGHT && Math.abs(kid.x - Yard.SAW_X - yard.ox[0]) < Yard.SAW_R && kid.y > 6 && kid.y < 185 || kid.state == Kid.ENTER;
        yard.gust = M.approach(yard.gust, Math.abs(hero.vx) > 500 ? hero.vx * world.side / 700 : 0, 4, dt);
        if (drift <= 1e-5f) return;
        yard.step(drift, hero.feet, hero.x * world.side, hero.feet == yard.seat ? steer : 0, onSaw ? kid.x : Float.NaN);
        if (yard.carry != 0) carry(yard.carry);
        warned = 0; // 机器人看的是上一步留下的
        kid.step(drift * combat.tempo * kid.paceScale());
    }

    @Override
    void after(float dt) {
        for (int i = 0; i < 4; i++) gigT[i] += dt;
        for (int i = 0; i < crackAge.length; i++) crackAge[i] += dt;
        gaze(dt);
        giant.step(dt);
    }

    @Override
    void music() {
        skim.tune.pump(1, act >= END ? Biome.MOOR : kid.stage == 1 ? Biome.LIBRARY : Biome.VILLAGE, 0.9f, act == FIGHT || act == BROKEN ? 2 : 0, false, combat.ultAge >= 0 && Eclipse.halted(combat.ultAge));
    }

    @Override
    void result(Gfx g, float w, float h) {
        stage.result(g, mesh, w, h);
    }

    @Override
    void choose(float x, float y) {
        stage.choose(x, y);
    }

    @Override
    boolean swept(float x0, float x1, float y0, float y1, boolean hard) {
        return kid.swept(x0, x1, y0, y1, hard);
    }

    @Override
    String tag(Strike s) {
        return s == Kid.WAVE ? "·震波" : s == Kid.BRICK ? "·积木" : s == Kid.SPIN ? "·陀螺" : s == Kid.TRAIN ? "·火车" : "";
    }

    @Override
    int lifeColor() {
        return kid.stage == 0 ? 0xFFE8A24A : 0xFF7A8CFF;
    }

    @Override
    String opening() {
        return kid.act == Kid.HELPLESS ? "最后一下" : "破绽";
    }

    @Override
    float hintStay() {
        return kid.act == Kid.PANIC ? 5 : 2.8f;
    }

    @Override
    String howto() {
        return "左手拖动走动，往下拖下蹲、跳井";
    }

    @Override
    void tint(float[] u) {
        rgb(u, 15, M.mix(0xFF5A4A78, 0xFF2E3478, night));
        rgb(u, 18, M.mix(0xFFFFC890, 0xFFB8C0FF, night));
        u[24] = 0.30f + 0.12f * night; // 柔光
        u[25] = 0.30f + 0.10f * night; // 暗角
        u[33] = stage.white();
    }

    @Override
    void chip(float rx, float y, int weight, boolean tough, float away) {
        if (tough) { // 护着他的是一层珠子壳：叮的一声，荡开一圈，掉几粒玻璃屑
            motes.ring(rx, y, 40 + 12 * weight, 0.24f, 3.5f, 0, 0xB0D2E2FF);
            motes.burst(Motes.CHIP, rx, y, 2 + weight, 260, 60, 3, 0.40f, 0xFFEAF3FF, 0xFFB4C8FF);
            g0(rx, y, 0x70BFD4FF);
        } else { // 打实了：迸一把星子
            motes.ring(rx, y, 64 + 18 * weight, 0.28f, 5, 0, 0xD0FFF0C0);
            motes.burst(Motes.SPARK, rx, y, 5 + 3 * weight, 480, 0, 4, 0.32f, 0xFFFFF6D8, 0xFFFFC27A);
            motes.burst(Motes.GLOW, rx, y, weight, 200, 120, 4, 0.5f, 0xC0FFE6A0, 0xC0FFB8D0);
            g0(rx, y, 0xA0FFE6B0);
        }
    }

    @Override
    void bend(Combat.Blade b, float x, float step) {
        Kid.Hole p = kid.holeA, q = kid.holeB; // 暗器穿过弹珠门，从那一头出来
        if (p.open < 0.85f || q.open < 0.85f || b.wait < -5) return;
        for (int i = 0; i < 2; i++) {
            Kid.Hole in = i == 0 ? p : q, out = i == 0 ? q : p;
            if (Math.abs(x - in.x) > 26 + Math.abs(step) || Math.abs(b.y - in.y) > 74) continue;
            b.x = out.x * world.side + Math.signum(b.vx) * 40;
            b.y = out.y + (b.y - in.y);
            b.fromX = b.x;
            b.wait = -9;
            break;
        }
    }

    @Override
    boolean also(float maxDx, float maxDy, float maxDist) {
        int s = world.side;
        float hx = hero.x, hy = hero.y + 96 * U, best = 1e9f;
        boolean found = false;
        // 2. 连珠伸手：锁定从门洞伸出的手
        if (kid.act == Kid.PAIR && kid.holeB.open > 0.5f) {
            float tx = kid.holeB.x * s, ty = kid.holeB.y;
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx >= -40f && dx <= maxDx && Math.abs(dy) <= maxDy && dist <= maxDist) {
                lockSimX = tx;
                lockSimY = ty;
                return true;
            }
        }

        // 3. 敌方飞行弹珠与旋转陀螺（可借 1/2 技能回击打飞）
        for (Kid.Orb o : kid.orbs) {
            if (!o.live || o.mine) continue;
            float tx = o.x * s, ty = o.y;
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx < -20f || dx > maxDx || Math.abs(dy) > maxDy || dist > maxDist) continue;
            if (dist < best) {
                best = dist;
                lockSimX = tx;
                lockSimY = ty;
                found = true;
            }
        }
        for (Kid.Toy o : kid.toys) {
            if (!o.live || o.kind != Kid.TOP || o.mine) continue;
            float tx = o.x * s, ty = o.y + 42f;
            float dx = tx - hx, dy = ty - hy, dist = M.hypot(dx, dy);
            if (dx < -20f || dx > maxDx || Math.abs(dy) > maxDy || dist > maxDist) continue;
            if (dist < best) {
                best = dist;
                lockSimX = tx;
                lockSimY = ty;
                found = true;
            }
        }
        return found;
    }

    @Override
    boolean rift() {
        if (kid.act == Kid.PAIR && kid.holeB.open > 0.5f) {
            riftRealX = kid.holeB.x;
            riftRealY = kid.holeB.y;
            riftLocked = true;
            return true;
        }
        return false;
    }

    @Override
    void pips(Gfx g) {
        if (kid.act == Kid.PANIC) { // 裂到第几回了，点在那块地上头
            for (Yard.Block b : yard.blocks) {
                if (b.crack <= 0 || b.state != Yard.WHOLE || yard.lost[b.i]) continue;
                for (int i = 0; i < 3; i++) g.circle(px(b.mid()) + (i - 1) * 26, py(-70), 8, i < b.crack ? 0xFFFFE0A0 : 0x70FFFFFF);
            }
        }
    }

    @Override
    void frame(float dt) {
        float hx = hero.x * world.side, hy = hero.y, kx0 = kid.x, ky0 = kid.y;
        boolean alone = kid.hidden || kid.state == Kid.GONE || kid.act == Kid.WINK;
        if (act == ENTER) {
            wantX = cut < 1.6f ? 900 : 1120;
            wantZ = cut < 1.6f ? 0.82f : 0.95f;
            wantY = 0;
            rate = 1.6f;
        } else if (act == SHIFT) {
            wantX = 1800;
            wantZ = cut < 1.7f ? 1.0f : cut < 2.4f ? 1.35f : 0.62f;
            wantY = 0;
            rate = 3.2f;
        } else if (act == END || act == RESULT) {
            float u = M.smooth(1.2f, 3.4f, act == RESULT ? 9 : cut);
            wantX = M.lerp((hx + kx0) / 2, (hx + kid.x) / 2, u);
            wantZ = act == RESULT || cut > 7.6f ? 1.42f : cut > 3 ? 1.28f : cut < 0.9f ? 1.25f : 0.95f;
            wantY = cut < 1.2f && act == END ? Math.max(0, kid.y - 220) : 0;
            rate = 2.2f;
        } else {
            if (alone) {
                kx0 = hx + 300 * world.side;
                ky0 = 0;
            }
            both(kx0, ky0, 600, 0.60f, 0.92f);
            if (kid.act == Kid.HIDE && kid.hidden) wantZ = 0.57f;
            if (kid.act == Kid.TILT || kid.act == Kid.SNAP || kid.act == Kid.PANIC || kid.act == Kid.SWAP) wantZ = Math.min(wantZ, 0.70f);
            if (act == BROKEN) wantZ = Math.min(wantZ, 0.74f);
            if (yard.folding >= 0) wantZ = 0.56f;
            if (kid.act == Kid.HIDE && kid.hidden) wantX = M.lerp(hx, 1680, 0.72f);
            if (yard.folding >= 0) wantX = 1800;
            keep(kx0, Math.max(hy, alone ? 0 : ky0) + 210);
            rate = yard.folding >= 0 ? 5 : warped > 0 ? 9 : 4.4f;
        }
        roll = yard.tilt;
    }


    final float[] gigX = new float[4], gigY = new float[4], gigT = {9, 9, 9, 9};
    private int nextGig;

    void giggle(float x, float y) {
        gigX[nextGig] = x;
        gigY[nextGig] = y;
        gigT[nextGig] = 0;
        nextGig = (nextGig + 1) % 4;
        cueAt(Cue.FIREFLY, 1, x);
    }

    /** 他落了地：落在跷跷板上，就把另一头的人掀起来 */
    void kidLanded(float hard) {
        float d = kid.x - Yard.SAW_X - yard.ox[0];
        if (Math.abs(d) > Yard.SAW_R + 10 || kid.y > 190 || kid.y < 20) {
            if (hard > 900) shake(0.25f);
            return;
        }
        yard.slamSaw(kid.x);
        cue(Cue.SPRING, 0);
        float hd = hero.x * world.side - Yard.SAW_X - yard.ox[0];
        if (hero.grounded && hero.feet == yard.plank && hd * d < 0) fling(1260);
    }

    // ---------------------------------------------------------------- 演

    /** 须弥的天亮起来几成；玻璃上的裂纹 */
    float night;
    final float[] crackX = new float[12], crackAge = new float[12];
    final int[] crackN = new int[12];
    private int nextCrack;

    void glassCrack(float x, int n) {
        crackX[nextCrack] = x;
        crackN[nextCrack] = n;
        crackAge[nextCrack] = 0;
        nextCrack = (nextCrack + 1) % 12;
    }

    /** 同一处弹了三回：珠子破了，人被气浪掀上去 */
    void breakOut(float x) {
        act = BROKEN;
        cut = 0;
        glass = 0;
        kid.settleAll();
        kid.begin(Kid.HELPLESS);
        kid.hp = 1;
        for (Yard.Block b : yard.blocks) if (Math.abs(b.mid() - x) < 220) {
            b.state = Yard.AWAY;
            b.t = 0;
        }
        yard.lay();
        slow(0.22f, 1.1f);
        lens.still(0.08f);
        shake(1);
        cue(Cue.VOID, 0);
        cue(Cue.BURST, 1);
        fling(1500);
        guard = 3;
        say("珠子破了");
    }

    /** 珠子破开到现在（画碎片用） */
    float glass;

    /** 院子对折、对调 */
    private int foldHalf;

    void fold() {
        yard.folding = 0;
        foldHalf = yard.halfAt(M.clamp(hero.x * world.side, Yard.L + 1, Yard.R - 1));
        foldKid = yard.halfAt(M.clamp(kid.x, Yard.L + 1, Yard.R - 1));
        combat.clear();
        body.hatAway = false;
        shake(0.6f);
    }

    private int foldKid;

    private void folding(float dt) {
        if (yard.folding < 0) return;
        float a0 = yard.ox[foldHalf], b0 = yard.oy[foldHalf], c0 = yard.ox[foldKid];
        yard.folding += dt / 0.85f;
        float u = M.clamp(yard.folding, 0, 1), e = u * u * (3 - 2 * u), from = yard.swapped ? 1 : 0, k = M.lerp(from, 1 - from, e), hop = M.sin(u * M.PI);
        yard.ox[0] = 1600 * k;
        yard.ox[1] = -1600 * k;
        yard.oy[0] = 330 * hop; // 一半从上头过，一半从底下钻
        yard.oy[1] = -250 * hop;
        float dx = yard.ox[foldHalf] - a0, dy = yard.oy[foldHalf] - b0;
        float hx = hero.x * world.side;
        if (hx > Yard.L && hx < Yard.R || yard.folding > dt * 2) {
            hero.x += dx * world.side;
            hero.y += dy;
            for (int i = 0; i < Rig.COUNT; i++) { // 这会儿不演动作，骨架得自己搬
                hero.rig.p[i * 3] += dx * world.side;
                hero.rig.p[i * 3 + 1] += dy;
            }
            body.shift(dx * world.side, dy);
        }
        if (kid.stage == 1 && kid.act != Kid.BARE) kid.x += yard.ox[foldKid] - c0;
        if (yard.folding >= 1) {
            yard.folding = -1;
            yard.swapped = !yard.swapped;
            yard.ox[0] = yard.swapped ? 1600 : 0;
            yard.ox[1] = yard.swapped ? -1600 : 0;
            yard.oy[0] = yard.oy[1] = 0;
            yard.lay();
            shake(0.7f);
            cue(Cue.SLAM, 0);
        }
    }
    static final float INTRO = 6.2f, TURNED = 9.4f, ENDING = 12.5f;

    private float glee, wince;
    private int seenLost;

    /** 天上那张脸：眼珠跟着人走；得手了咧嘴笑，挨疼了张圆嘴，最后困得睁不开 */
    private void gaze(float dt) {
        glee -= dt;
        wince -= dt;
        if (lost != seenLost) {
            seenLost = lost;
            if (lost > 0) glee = 1.6f;
        }
        if (act == SHIFT) giant.look(0.1f * M.sin(cut * 1.3f), orb < 1.4f ? 0.75f : 0.2f);
        else {
            float to = kid.act == Kid.SNAP && kid.finger >= 0 ? kid.fingerX : hero.x * world.side;
            giant.look((to - camX) / 620, 0.62f - (hero.y - camY) / 900);
        }
        giant.mouth = act == SHIFT ? cut > 5.0f ? 1 : 0 : act == BROKEN || wince > 0 || kid.act == Kid.PANIC || kid.act == Kid.HELPLESS ? 2 : glee > 0 || kid.act == Kid.TILT || kid.act == Kid.SWAP ? 1 : 0;
        giant.lid = act == END && cut > 1.2f ? 2 : 0;
    }

    /** 他挨了一下重的 */
    void ouch() {
        wince = 0.7f;
    }

    /** 离他以外够得着的东西（珠子、陀螺、伸出来的手、家什）还有多远：贴着这些也出近身刀 */
    @Override
    float spare() {
        float best = 1e6f, hx = hero.x * world.side, mid = hero.y + 74;
        for (Kid.Orb o : kid.orbs) if (o.live && !o.mine && (o.x - hx) * world.side > -40 && Math.abs(o.y - mid) < 130) best = Math.min(best, Math.abs(o.x - hx) - o.r - 40);
        for (Kid.Toy o : kid.toys) if (o.live && o.kind == Kid.TOP && !o.mine && (o.x - hx) * world.side > -40 && Math.abs(o.y - hero.y) < 160) best = Math.min(best, Math.abs(o.x - hx) - 90);
        if (kid.act == Kid.PAIR && kid.holeB.open > 0.5f && Math.abs(kid.holeB.y - mid) < 130) best = Math.min(best, Math.abs(kid.holeB.x - hx) - 90);
        if (kid.act == Kid.HIDE && kid.hidden) for (int i = 0; i < Yard.PROPS; i++)
            if (yard.propGone[i] <= 0 && (yard.propX(i) - hx) * world.side > -30 && hero.y < 150) best = Math.min(best, Math.abs(yard.propX(i) - hx) - Yard.PROP_W[i]);
        return best;
    }

    /** 门、井、歪着的院子、空了的地：都会把人带走 */
    @Override
    void wander(float dt, boolean riding) {
        offSeat = riding ? 0 : offSeat + dt;
        if (!hero.grounded && hero.vy > 100 && offSeat < 0.1f) {
            offSeat = 1;
            swung();
        }
        float x = hero.x * world.side;
        if (act != ENTER) {
            if (x < 26 && (steer < 0 || hero.vx * world.side < 0)) through(Yard.WIDE - 60);
            else if (x > Yard.WIDE - 26 && (steer > 0 || hero.vx * world.side > 0)) through(60);
        }
        x = hero.x * world.side;
        float wx = Yard.WELL_X + yard.ox[1];
        if (Math.abs(x - wx) < 52 && hero.y < Yard.WELL_Y - 26 && hero.y > 6 && hero.vy < 0 && !hero.grounded) { // 跳进井里，从天上掉下来
            boolean diving = hero.state == Hero.DIVE;
            yard.wellGlow = 1;
            cue(Cue.GUST, 0);
            float to = M.clamp(kid.hidden || kid.act == Kid.HELPLESS ? x - 600 : kid.x + kid.vx * 0.3f, 240, 3360);
            leap(to, 1240);
            hero.vy = diving ? -700 : -260;
            if (!diving) hero.set(Hero.JUMP);
            hero.high = true;
            hero.airDashed = hero.flipUsed = false;
            stood = 0;
        }
        holes(x);
        if (Math.abs(yard.tilt) > 0.06f && hero.grounded && hero.state != Hero.DASH) { // 歪着：站不住就往低处滑
            World.Mass f = hero.feet;
            boolean firm = f == yard.seat || f != null && !f.solid() && hero.y > 200;
            if (!firm) {
                carry(430 * M.sin(yard.tilt) / 0.21f * dt);
                if (((int) (time * 30) & 1) == 0) fx.puff(hero.x, hero.y + 5, -120 * world.side * Math.signum(yard.tilt), 30, 7, 1.8f, 0.3f, 0.4f, Fx.DUST);
            }
        }
        if (hero.y < -520) { // 从空的那一块掉下去：绕一圈从天上落回来
            leap(M.clamp(x, 260, 3340), 1180);
            hero.vy = -300;
            hero.flipUsed = hero.airDashed = false;
            stood = 0;
            guard = Math.max(guard, 0.6f);
        }
    }

    private float offSeat = 1;

    /** 从秋千上跳出去：荡得多快就带走多少 */
    private void swung() {
        float vx = yard.seatVX();
        if (Math.abs(vx) < 160) return;
        if (vx * world.side < 0) about();
        hero.vx = Math.max(hero.vx, Math.abs(vx) * 1.25f + 120);
        hero.vy += Math.max(0, yard.seatVY()) * 0.9f + 0.45f * Math.abs(vx);
        cue(Cue.WHOOSH, 0);
        lens.rush(0.05f);
        fx.puff(hero.x, hero.y + 10, -260, 40, 14, 1.8f, 0.4f, 0.5f, Fx.DUST);
        shownName = "荡出去";
        moveName = Hero.JUMP;
        moveAge = 0;
    }

    private float holeWait;

    /** 弹珠张成的门：人也走得过去 */
    private void holes(float x) {
        holeWait -= STEP;
        Kid.Hole a = kid.holeA, b = kid.holeB;
        if (holeWait > 0 || a.open < 0.85f || b.open < 0.85f || kid.reaching > 0.02f) return;
        for (int i = 0; i < 2; i++) {
            Kid.Hole p = i == 0 ? a : b, q = i == 0 ? b : a;
            if (Math.abs(x - p.x) > 42 || Math.abs(hero.y + 70 - p.y) > 84) continue;
            if (kid.act == Kid.PAIR && p == b) continue; // 他正要从这头伸手
            float vy = hero.vy;
            leap(q.x + 50 * world.side, Math.max(q.y - 66, 0));
            hero.vy = Math.max(vy, 120);
            hero.grounded = false;
            holeWait = 0.9f;
            cue(Cue.RIFT, 0);
            shownName = "穿珠";
            moveAge = 0;
            return;
        }
    }

    private void through(float to) {
        yard.gateGlow = 1;
        cue(Cue.WHOOSH, 0);
        leap(to, hero.y);
        moveAge = 0;
        shownName = "过门";
        moveName = Hero.JUMP;
    }

    /** 重重落下：跷跷板那头的他会飞起来；砸在家什上也算打着 */
    @Override
    void pound(boolean hard) {
        float x = hero.x * world.side, r = hard ? 150 : 60;
        if (hero.feet == yard.plank || world.under(hero.x, hero.y + 8) == yard.plank) {
            float d = x - Yard.SAW_X - yard.ox[0], k = kid.x - Yard.SAW_X - yard.ox[0];
            yard.slamSaw(x);
            if (kid.grounded && Math.abs(k) < Yard.SAW_R + 20 && kid.y < 200 && k * d < 0 && kid.open()) {
                kid.toss(1280, 120 * Math.signum(k));
                kid.harm(hard ? 380 : 200);
                say("起飞");
                hitStop(0.06f);
            }
        }
        if (hard) kid.swept(x - r, x + r, hero.y - 20, hero.y + 170, true);
    }

    @Override
    void play(float dt) {
        cut += dt;
        dark = M.approach(dark, 0, 2.2f, dt);
        KidBody b = kid.body;
        switch (act) {
            case ENTER:
                b.dir = -1;
                b.whole = cut < INTRO - 0.5f ? KidArt.S_RIDE : -1;
                kid.x = Yard.SAW_X + 176;
                kid.y = Math.max(0, yard.floor(kid.x, 200));
                kid.grounded = true;
                if (at(0.3f, dt)) giggle(kid.x, 190);
                if (at(1.7f, dt)) cue(Cue.BOSS, 0);
                if (at(INTRO - 0.5f, dt)) {
                    b.squash(6);
                    cue(Cue.START, 0);
                }
                if (cut > INTRO) {
                    act = FIGHT;
                    kid.state = Kid.FIGHT;
                    kid.met = true;
                    kid.begin(Kid.IDLE);
                    kid.rest(1.1f);
                }
                break;
            case SHIFT:
                turning(dt, b);
                break;
            case BROKEN:
                glass += dt;
                night = M.approach(night, 0.25f, 0.8f, dt);
                kid.x = M.approach(kid.x, 1800, 3, dt);
                kid.y = M.approach(kid.y, 430, 2.2f, dt);
                kid.vx = kid.vy = 0;
                break;
            case END:
                glass += dt;
                ending(dt, b);
                break;
            default:
                if (act == FIGHT && kid.stage == 1) night = M.approach(night, 1, 1.6f, dt);
                break;
        }
    }

    /** 小院从外头看有多大（画面上的半径，屏高的几成）；大于 1.3 就是还在里头 */
    float orb = 9;

    /** 他一生气，把外套一掀：镜头一直往后退，退到珠子外头，天上那张脸就是他 */
    private void turning(float dt, KidBody b) {
        kid.vx = kid.vy = 0;
        kid.grounded = true;
        if (at(0.02f, dt)) sx0 = kid.x;
        float u = M.smooth(0.2f, 0.75f, cut);
        kid.x = M.lerp(sx0, 1800 + 0 * u, u);
        kid.y = 230 * M.sin(u * M.PI);
        b.gone = 0;
        b.dark = 0;
        b.spin = 0;
        b.dir = hero.x * world.side > kid.x ? 1 : -1;
        b.whole = cut < 0.2f ? KidArt.S_DIZZY : cut < 0.75f ? -1 : cut < 1.75f ? KidArt.S_STOMP : cut < 6.8f ? KidArt.S_COAT : -1;
        b.face = KidBody.POUT;
        b.legs = 2;
        if (at(0.95f, dt) || at(1.35f, dt)) {
            b.squash(-5);
            shake(0.5f);
            cue(Cue.LAND, 0);
        }
        if (at(1.75f, dt)) {
            b.squash(6);
            cue(Cue.RIFT, 0);
            kid.sparkle(40);
            lens.wave(kid.x, 90, 60, 40);
        }
        orb = cut < 2.3f ? 2.6f : cut < 7.2f ? M.lerp(2.6f, 0.36f, M.smooth(2.3f, 4.6f, cut)) : M.lerp(0.36f, 2.8f, (float) Math.pow(M.smooth(7.0f, 8.6f, cut), 1.6));
        if (cut > 8.6f) orb = 9;
        if (at(2.3f, dt)) cue(Cue.TIDE, 0);
        if (at(4.9f, dt)) cue(Cue.BOSS, 1);
        if (at(7.0f, dt)) cue(Cue.VOID, 0);
        night = M.smooth(4.6f, 6.0f, cut);
        b.bloom = M.smooth(6.6f, 7.6f, cut);
        if (cut > TURNED) {
            act = FIGHT;
            orb = 9;
            kid.risen();
        }
    }

    private float sx0, sy0;

    /** 收场：他还是个小孩。揉揉眼，打个哈欠，把一颗珠子递给你，睡着了 */
    private void ending(float dt, KidBody b) {
        kid.vx = kid.vy = 0;
        kid.grounded = true;
        kid.act = Kid.IDLE;
        float hx = hero.x * world.side;
        if (at(0.05f, dt)) {
            sx0 = kid.x;
            sy0 = kid.y;
        }
        if (at(0.9f, dt)) { // 天亮，院子一块块长回来
            java.util.Arrays.fill(yard.lost, false);
            for (Yard.Block q : yard.blocks) {
                q.crack = 0;
                if (q.state != Yard.WHOLE) {
                    boolean here = Math.abs(q.mid() - yard.now(2330)) < 420; // 脚底下的先放好
                    q.state = here ? Yard.WHOLE : Yard.FALLING;
                    q.t = here ? 0 : -0.25f * q.i;
                }
            }
            yard.lay();
            combat.clear();
            body.hatAway = false;
            leap(yard.now(2430), 170); // 白茫茫那一瞬挪到树底下：灯在边上，树屋在头顶
            hero.rebirth(hero.x, hero.y); // 身上那股劲也卸了，不然会接着飞到树上去
            sx0 = yard.now(2430) - 380;
            sy0 = 520;
        }
        float home = yard.now(2430) - 196, u = M.smooth(0.9f, 2.8f, cut);
        kid.x = M.lerp(sx0, home, u);
        kid.y = M.lerp(sy0, 0, u * u);
        b.bloom = M.approach(b.bloom, 0, 1.6f, dt);
        b.dir = hx > kid.x ? 1 : -1;
        b.gone = 0;
        b.whole = -1;
        b.legs = cut < 2.7f ? 2 : 0;
        b.nx = 60;
        b.ny = -170;
        b.fx = 0;
        b.fy = -180;
        b.handN = b.handF = KidBody.REST;
        b.spin = cut < 2.7f ? 0.3f * M.sin(cut * 1.6f) * (1 - u) : 0;
        b.lean = 0;
        b.nod = 0;
        b.face = cut < 2.9f ? KidBody.SHUT : cut < 4.0f ? KidBody.CALM : cut < 5.6f ? KidBody.YAWN : cut < 7.7f ? KidBody.CALM : KidBody.SHUT;
        night = M.approach(night, 0, 1.0f, dt);
        if (at(2.75f, dt)) {
            b.squash(-4);
            cue(Cue.ALIGHT, 0);
        }
        if (at(4.0f, dt)) b.squash(3);
        if (cut > 5.7f && cut < 7.6f) { // 递珠子
            b.handN = cut < 6.6f ? KidBody.PINCH : KidBody.OPEN;
            b.nx = 178;
            b.ny = -30;
            b.lean = 0.06f;
        }
        if (at(6.5f, dt)) {
            cue(Cue.HEART, 0);
            motes.ring(kid.x + 60 * b.dir, 80, 140, 0.8f, 6, 0, 0xC0FFF0C0);
        }
        if (cut > 7.8f) b.whole = KidArt.S_SLEEP;
        if (at(7.8f, dt)) b.squash(-3);
        if (at(8.6f, dt)) cue(Cue.WIN, 0);
        if (cut > ENDING) {
            act = RESULT;
            cut = 0;
            stage.settle();
        }
    }

    @Override
    void render(Gfx g) {
        float w = width, h = 720, ult = combat.ultAge;
        int side = world.side;
        place();
        warm(g);
        float dusk = Eclipse.dusk(ult), chest = hero.y + 88 * U, X = mid, Y = py(chest);
        boolean halted = Eclipse.halted(ult), outside = orb < 2.4f;
        body.soul.side = side;
        body.soul.warm = 1 - 0.6f * night;
        g.openLitLayer();
        g.save();
        if (outside) { // 从珠子外头看：整座院子缩在里头
            giant.outside(g, mesh, w, h, orb, kid.t);
            g.openLayer(0, false);
            g.save();
        }
        float tilt = roll + (2.4f * trauma * trauma * (M.noise(time * 23 + 37) - 0.5f)) * M.DEG, c = M.cos(tilt), s = M.sin(tilt), k0 = 1 + 0.30f * Math.abs(s), mx = w / 2, my = h * 0.62f;
        if (halted) g.openLayer(24, false);
        boolean soft = Lens.soft(lens.back);
        if (soft) g.openLayer(Gfx.LAYER_PAD, false);
        yard.sky(g, mesh, w, h, camX, camY, z, night); // 天不跟着歪：歪的是他手里的院子
        if (night > 0.01f && !outside) giant.sky(g, mesh, w, h, camX, camY, night * M.smooth(1.4f, 0.2f, act == BROKEN || act == END ? glass : 0));
        yard.planes(g, w, camX);
        g.save();
        g.affine(c * k0, s * k0, -s * k0, c * k0, mx - k0 * (c * mx - s * my), my - k0 * (s * mx + c * my));
        yard.street(g, w, camX, py(0), z, night);
        g.restore();
        if (soft) g.closeLayer(lens.back, 0, null, null);
        g.save();
        g.affine(c * k0, s * k0, -s * k0, c * k0, mx - k0 * (c * mx - s * my), my - k0 * (s * mx + c * my));
        stage.pour(g, mesh, w, h);
        if (dusk > 0.01f) g.rect(-80, -80, w + 80, h + 80, M.alpha(0xFF0A0614, 0.72f * dusk));
        if (ult >= 0) {
            eclipse.orb(g, ult, X + 16 * z * side, Y, 1.55f * z);
            g.save();
            mirror(g);
            arts.spirits(g, ult, w, h);
            g.restore();
        }
        float left = land.camX + mid - mid / z - 40, right = land.camX + mid + (w - mid) / z + 40;
        seenL = left + 40;
        seenR = right - 40;
        yard.wash = M.mix(M.mix(0xFFFFFFFF, 0xFFA8AEE8, night), 0xFF4A4468, 0.6f * dusk);
        g.save();
        zoomTo(g);
        stage.clouds(g, land, mesh, left, right);
        yard.back(g, land, mesh, left, right, 0);
        stage.decor(g, land, mesh);
        yard.ground(g, land, mesh, left, right);
        stage.shadows(g, land, mesh);
        stage.under(g, land, mesh);
        yard.boards(g, land, mesh);
        stage.kid(g, land, mesh);
        if (!halted) actor(g);
        yard.front(g, land, mesh, left, right);
        stage.over(g, land, mesh);
        motes.draw(g, as, land, mesh);
        g.restore();
        g.restore();
        if (halted) {
            float palmX = px(tapX * side), palmY = py(tapY);
            float rx = M.clamp(px(riftRealX), -w * 0.05f, w * 1.05f);
            float ry = M.clamp(py(riftRealY), h * 0.10f, h * 0.90f);
            float dx = rx - X, dy = ry - Y;
            if (!riftLocked || M.hypot(dx, dy) < 48) {
                dx = side;
                dy = -0.22f;
            } else if (Math.abs(dy) < Math.abs(dx) * 0.14f) {
                dy = -Math.abs(dx) * 0.18f;
            }
            g.closeLayer(0, Shaders.HALT, eclipse.lens(ult, palmX, palmY, rx, ry, dx, dy, z, time), as.noise);
            eclipse.shards(g, ult, false);
            g.save();
            zoomTo(g);
            actor(g);
            g.restore();
        }
        if (ult >= 0) {
            eclipse.seals(g, ult, view, hero.rig, side, w, z, view.sx(hero.x, 0), oy);
            if (halted) eclipse.shards(g, ult, true);
        }
        g.save();
        mirror(g);
        fx.screen(g, view, w, h);
        g.restore();
        yard.drift(g, w, h, camX);
        yard.near(g, land, w, h);
        g.restore();
        if (outside) {
            g.restore();
            g.closeLayer(0, Paints.ORB, giant.orb(w, orb), null);
        }
        stage.glass(g, mesh, w, h);
        g.closeLayer(0, Paints.GRADE, grade(w, X, Y), as.noise);
        if (ult >= 0) eclipse.title(g, ult, w, h, safeLeft);
        stage.film(g, mesh, w, h);
        if (dark > 0.01f) g.rect(-4, -4, w + 4, h + 4, M.alpha(0xFF0A0612, dark));
        hud(g, w, h);
    }

    static final float ORB_Y = 372;

    /** 贴图头一回用要现传，趁登场一帧传一张，免得打到一半卡一下 */
    private void warm(Gfx g) {
        if (warms >= 11) return;
        Tex t = warms < 3 ? yard.tex(warms) : warms < 5 ? yard.p.sheet(warms - 3) : warms < 9 ? kid.body.p.sheet(warms - 5) : warms == 9 ? marbles.tex : shot;
        yard.image(g, t, 0, 0, 1, 1, -9, -9, -8, -8, 0x01FFFFFF, 0x01FFFFFF);
        warms++;
    }
    private int aimBlock = -1, flee;
    private float fled;

    @Override
    void drive(float dt) {
        float hx = hero.x * world.side, hy = hero.y, kx = kid.x, ky = kid.y, dx = kx - hx, dist = Math.abs(dx);
        think -= dt;
        strikeWait -= dt;
        warding = false;
        // 最急的一处危险
        int worst = -1;
        float soon = 0.62f;
        for (int i = 0; i < warned; i++) {
            int o = i * 5;
            if (hx + 46 < warns[o] || hx - 46 > warns[o + 1] || hy + 130 < warns[o + 2] || hy > warns[o + 3]) continue;
            if (warns[o + 4] > -0.15f && warns[o + 4] < soon) {
                soon = warns[o + 4];
                worst = o;
            }
        }
        for (Kid.Orb o : kid.orbs) { // 弹珠：到跟前砍回去
            if (!o.live || o.mine) continue;
            float d = o.x - hx, eta = Math.abs(d) / (Math.abs(o.vx) + 60);
            if (d * o.vx < 0 && Math.abs(o.y - hy - 60) < 150 && eta < 0.42f) {
                if (d * world.side < 0 && hero.turnable()) about();
                if (Math.abs(d) < 190 + Math.abs(o.vx) * 0.09f && strikeWait <= 0) {
                    act(5);
                    strikeWait = 0.10f;
                }
                if (eta < 0.10f && hero.grounded) hero.jump();
                steer = 0;
                return;
            }
        }
        if (worst >= 0) {
            float x0 = warns[worst], x1 = warns[worst + 1], top = warns[worst + 3];
            if (top <= 150) { // 贴地的：跳过去
                if (soon < 0.30f && hero.grounded) hero.jump();
                else if (soon < 0.25f && hero.vy < 60 && hy < 90) hero.jump();
                steer = Math.abs(dx) > 90 ? Math.signum(dx) * 0.4f : 0;
                return;
            }
            float l = hx - x0 + 60, r = x1 - hx + 60;
            if (think > 0.4f || flee == 0 || time - fled > 0.25f) flee = l < r && x0 > 90 || x1 > Yard.WIDE - 90 ? -1 : 1; // 认准一头跑，别来回掉头
            fled = time;
            boolean goL = flee < 0;
            steer = flee;
            float need = (goL ? l : r) / 640;
            if (need > soon - 0.05f && hero.nimble() && think <= 0) {
                dodge(goL ? -1 : 1);
                think = 0.22f;
            }
            return;
        }
        if (kid.act == Kid.PANIC && kid.finger >= 0 && kid.fingerBeat == 0) { // 引他往同一处弹
            if (aimBlock < 0 || yard.lost[aimBlock]) aimBlock = 3;
            float t = yard.blocks[aimBlock].mid() - hx;
            steer = Math.abs(t) > 40 ? Math.signum(t) : 0;
            return;
        }
        boolean chance = kid.bare() || kid.act == Kid.HOLD || kid.act == Kid.TILT;
        if (kid.act == Kid.HIDE && kid.hidden) {
            float t = yard.propX(kid.den) - hx;
            if (kid.t < 2.6f) {
                steer = 0;
                return;
            }
            steer = Math.abs(t) > 120 ? Math.signum(t) : 0;
            if (Math.abs(t) < 170 && strikeWait <= 0) {
                if (t * world.side < 0 && hero.turnable()) about();
                act(5);
                strikeWait = 0.3f;
            }
            return;
        }
        float want = chance ? 80 : kid.grounded && ky < 60 ? 150 : 420;
        if (kid.act == Kid.HELPLESS) want = 40;
        steer = dist > want + 40 ? Math.signum(dx) : dist < want - 130 ? -Math.signum(dx) : 0;
        if (kid.act == Kid.TILT && Math.abs(yard.tilt) > 0.08f) steer = -Math.signum(yard.tilt);
        if (steer != 0) { // 前头是空的就跳
            float a = hx + steer * 90;
            if (yard.floor(a, hy + 20) < -100 && hero.grounded) hero.jump();
            else if (!hero.grounded && hy < 40 && hero.vy < 0 && yard.floor(hx, hy + 10) < -100) hero.jump();
        }
        if (ky > hy + 150 && dist < 460 && think <= 0) {
            hero.jump();
            think = 0.34f;
        }
        if (strikeWait <= 0 && kid.open()) {
            if (dx * world.side < 0 && hero.turnable()) about();
            float level = Math.abs(ky + 60 - hy - 100);
            if (combat.energy >= 1 && kid.stage == 1 && dist < 900 && hero.grounded && kid.act != Kid.PANIC) act(9);
            else if (chance && dist < 520 && combat.ready(1) && level < 160) act(7);
            else if (dist < 480 && combat.ready(0) && level < 220) act(6);
            else if (dist < 520 && combat.ready(2) && chance) act(8);
            else if (level < 230 && dist < 1200) act(5);
            strikeWait = hero.near ? 0.09f : 0.20f + 0.25f * lazy;
        }
    }

    // ---------------------------------------------------------------- 看画面、自检用

    /** 跳过登场，机器人接手：1 一段 2 二段 3 转场 4 收场（冒烟测试用） */
    @Override
    void jumpTo(int n) {
        act = FIGHT;
        cut = INTRO;
        kid.state = Kid.FIGHT;
        kid.met = true;
        kid.body.whole = -1;
        kid.begin(Kid.IDLE);
        kid.rest(0.6f);
        auto = god = true;
        if (n == 2 || n == 4) summon("two");
        if (n == 3) summon("shift");
        if (n == 4) finish();
    }

    @Override
    void summon(String what) {
        if (what.startsWith("k")) { // k1..k10 这就出哪一招；k 后头两位是大类加小类
            kid.want = -1;
            int a = Integer.parseInt(what.substring(1));
            if (a >= 6 && kid.stage == 0) {
                kid.risen();
                night = 1;
                kid.body.bloom = 1;
            }
            kid.begin(a);
        } else if (what.startsWith("grow")) {
            kid.grown = what.charAt(4) - '0';
            kid.begin(Kid.GROW);
        } else if (what.equals("skip")) cut = INTRO;
        else if (what.equals("two")) {
            kid.stage = 1;
            kid.hp = kid.shown = kid.gates()[1];
            kid.risen();
            night = 1;
            kid.body.bloom = 1;
        } else if (what.startsWith("pour")) {
            kid.pourN = what.charAt(4) - '0';
        } else if (what.startsWith("hp")) kid.hp = Float.parseFloat(what.substring(2));
        else if (what.equals("half")) kid.hurtTo(kid.gates()[1] + 1);
        else if (what.equals("shift")) {
            kid.begin(Kid.IDLE);
            kid.shiftNow();
        } else if (what.equals("break")) breakOut(hero.x * world.side);
        else if (what.equals("end")) finish();
        else if (what.equals("idle")) {
            kid.begin(Kid.IDLE);
            kid.rest(99);
        } else if (what.startsWith("at")) leap(Float.parseFloat(what.substring(2)), 60);
        else if (what.startsWith("x")) kid.x = Float.parseFloat(what.substring(1));
        else if (what.equals("ult")) {
            combat.energy = 1;
            act(9);
        } else if (what.equals("down")) hero.down();
        else if (what.startsWith("do")) act(Integer.parseInt(what.substring(2)));
        else if (what.equals("bot")) auto = true;
        else if (what.equals("nobot")) auto = false;
        else if (what.startsWith("go")) {
            auto = false;
            steer = Float.parseFloat(what.substring(2));
        } else if (what.equals("jump")) hero.jump();
    }
}
