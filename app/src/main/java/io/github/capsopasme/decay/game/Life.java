package io.github.capsopasme.decay.game;

/**
 * 《百岁》：死神投胎到人间，也想长命百岁。人一直往右跑，日子一天天过；斩东西能夺来阳寿，连着斩夺得越多。
 * 满街都是人拿来辟邪的玩意儿，撞上三回就得回去。
 */
public final class Life implements Runner.Events, Things.Host, Loong.Host, Troupe.Host {
    public interface Platform {
        /** 1 轻 2 中 3 重 */
        void haptic(int strength);

        /** 存下来的数；没有就是 0 */
        int load(String key);

        void save(String key, int value);
    }

    private static final float STEP = Verlet.H;
    static final int TITLE = 0, PLAY = 1, DYING = 2, OVER = 3;

    private final Platform platform;
    final Rng rng;
    final Road road = new Road();
    final Things things;
    final Runner hero;
    final Fate fate;
    final Loong loong;
    final Troupe troupe;
    final Gift gift = new Gift();
    private final Assets as;
    private final HeroBody body;
    private final Fx fx;
    private final Blades blades;
    private final Confetti bits = new Confetti();
    private final Mesh mesh = new Mesh();
    private final Vista vista;
    private final ThingPaint paint = new ThingPaint();
    private final PuppetPaint shades = new PuppetPaint();
    private final Panel panel;
    private final Lens lens = new Lens();
    private final View view = new View();
    public final Tune tune = new Tune();
    private final Bot bot;

    int phase = TITLE;
    float phaseAge;
    boolean paused;

    /** 活了几个月 */
    float months;
    int best, last;
    static final int SOULS = 3;
    int souls = SOULS, soulsMost = SOULS;
    /** 连斩：几下了、还能续多久、这一世最长的一回、一共斩了多少 */
    int chain, longest, reaped;
    float chainLeft;
    static final float CHAIN_TIME = 2.6f;
    /** 日头被吃掉多少；满了就能入夜。夜还剩多久 */
    float bite, nightLeft, nightSpan = 1;
    int nights, slain;
    private float night;
    /** 这一世过了多久、跑了多远 */
    float lived, run;
    float heat;
    private int decade;
    private float yearAge = 9;
    String cause = "";
    boolean record;
    /** 这一世已经越过从前最长的那一世了 */
    private boolean past;
    int opened = -1;
    /** 只算逻辑，不管披风和烟（测试用，快上百倍） */
    boolean bare;
    /** 自己跑（标题画面、测试） */
    public boolean auto = true;

    private float maskClock, shellClock;
    boolean shell;
    /** 鬼面飞出去咬：从哪儿到哪儿 */
    private float maskAge = 9, maskX, maskY;
    private Thing prey;
    private float rideAge, rideX, rideY;
    private float lotusAge = 9, lotusX, lotusY, lotusR;
    /** 准星：正瞄着谁、多亮；够近了没有 */
    Thing target;
    private float mark;
    private int nextLoong;
    private float restLoong;
    private int askTomb = -1;
    private int stoneA, stoneB;
    /** 头一世的教学：第几样，时间慢到几成 */
    int coach = -1;
    private float hold = 1;
    boolean learned;

    // 镜头
    private float width = 1600, safeLeft, safeRight;
    private float camHX, camY, zoom = 0.8f, footing, shake, punch, roll;
    private float acc, time, worldTime, hitStop, slow, slowLeft, flow = 1;
    private float spread, spear, lamp;
    private float phaseInk;

    /** 手指：左半边跳、右半边斩，任何一边往下划是滑铲 */
    private static final class Finger {
        int id = -1;
        float x0, y0, x, y, age;
        boolean left, fired, swiped, down;
    }

    private final Finger[] fingers = {new Finger(), new Finger(), new Finger(), new Finger()};
    private static final float TAP = 0.040f;

    public Life(Platform platform, long seed, Assets assets) {
        this.platform = platform;
        as = assets;
        rng = new Rng(seed);
        things = new Things(seed + 1, road, this);
        hero = new Runner(road, this);
        fate = new Fate(seed + 2, road, things);
        loong = new Loong(this);
        troupe = new Troupe(seed + 3, road, things, this);
        body = new HeroBody(assets);
        fx = new Fx(assets);
        blades = new Blades(assets);
        vista = new Vista(mesh);
        panel = new Panel(this);
        bot = new Bot(this);
        best = platform.load("best");
        last = platform.load("last");
        learned = platform.load("learned") > 0;
        fought = platform.load("fought") > 0;
        tune.mute(platform.load("mute") > 0);
        deal(false);
    }

    public void resize(float w, float left, float right) {
        width = w;
        safeLeft = left;
        safeRight = right;
    }

    // ---------------------------------------------------------------- 一世

    /** 重新投胎。real 为假是标题画面后头自己跑着的那个 */
    private void deal(boolean real) {
        road.clear();
        things.clear();
        loong.clear();
        troupe.clear();
        drill = fought || !real ? -1 : 0;
        sinceStrike = 9;
        encore = 0;
        turn = scenes = 0;
        place = -1;
        gift.clear();
        bits.clear();
        fx.clear();
        blades.clear();
        vista.clear();
        lens.clear();
        months = 0;
        souls = soulsMost = SOULS;
        chain = longest = reaped = nights = 0;
        chainLeft = bite = nightLeft = night = 0;
        lived = run = heat = 0;
        decade = -1;
        yearAge = 9;
        cause = "";
        record = past = false;
        opened = -1;
        shell = false;
        maskClock = 4;
        shellClock = 0;
        maskAge = lotusAge = 9;
        prey = target = null;
        nextLoong = 16;
        restLoong = 0;
        askTomb = -1;
        stoneA = real && last >= 5 ? last : -1;
        stoneB = real && best >= 5 && best != last ? best : -1;
        hero.pace = 690;
        fate.v = 690;
        fate.heat = 0;
        fate.begin(0);
        fate.lesson = real && !learned ? 0 : -1;
        coach = real && !learned ? 0 : -1;
        hold = 1;
        if (fate.lesson < 0) fate.extend(500);
        hero.begin(-200, 0);
        fate.extend(3200);
        vista.origin = 0;
        if (!bare) body.reset(hero.rig);
        body.gone = 0;
        body.soul.melt = 0;
        camHX = hero.x;
        camY = footing = sole = hero.y;
        zoom = 0.86f;
        flow = 1;
        slowLeft = hitStop = shake = punch = 0;
        auto = !real;
        bot.reset();
    }

    public void start() {
        deal(true);
        go(PLAY);
        tune.play(Tune.BORN, 0);
        tune.mood(0);
        platform.haptic(2);
    }

    private void go(int p) {
        phase = p;
        phaseAge = 0;
    }

    int age() {
        return (int) (months / 12);
    }

    private void die(String why) {
        if (phase != PLAY) return;
        cause = why;
        hero.die();
        go(DYING);
        loong.leaving = true;
        slow(0.22f, 0.9f);
        shake = 1;
        lens.split(10);
        platform.haptic(3);
        tune.play(Tune.DEATH, 0);
        tune.mood(-1);
        last = age();
        record = last > best;
        if (auto) return;
        platform.save("last", last);
        if (record) {
            for (int i = 0; i < Gift.COUNT; i++) if (Gift.OPENS[i] > best && Gift.OPENS[i] <= last) opened = i;
            best = last;
            platform.save("best", best);
        }
    }

    // ---------------------------------------------------------------- 输入（逻辑坐标，高 720）

    float pauseX() {
        return width - safeRight - 56;
    }

    public void down(int id, float x, float y) {
        if (paused) {
            if (panel.muteHit(x, y, width)) {
                boolean on = !tune.muted();
                tune.mute(on);
                platform.save("mute", on ? 1 : 0);
            } else paused = false;
            return;
        }
        if (phase == TITLE || phase == OVER) {
            if (phaseAge > (phase == TITLE ? 0.3f : 0.55f)) start();
            return;
        }
        if (phase == DYING) return;
        if (y < 110 && Math.abs(x - pauseX()) < 60) {
            paused = true;
            cancel();
            return;
        }
        for (Finger f : fingers) {
            if (f.id >= 0) continue;
            f.id = id;
            f.x0 = f.x = x;
            f.y0 = f.y = y;
            f.age = 0;
            f.left = x < width * 0.5f;
            f.fired = f.swiped = f.down = false;
            return;
        }
    }

    public void move(int id, float x, float y) {
        for (Finger f : fingers) {
            if (f.id != id) continue;
            f.x = x;
            f.y = y;
            float dx = x - f.x0, dy = y - f.y0;
            if (dy > 30 && dy > Math.abs(dx) * 0.8f) {
                f.x0 = x; // 同一根手指抬回去还能再划
                f.y0 = y;
                if (!f.down) pressDown();
                f.swiped = f.down = true;
                hero.crouching = true;
            } else if (dy < -64 && -dy > Math.abs(dx)) {
                f.x0 = x;
                f.y0 = y;
                boolean was = f.swiped;
                f.swiped = true;
                f.down = false;
                if (ready()) nightfall();
                else if (!was && !f.fired) pressJump();
            } else if (dx > 70 && dx > Math.abs(dy) * 1.2f) {
                f.x0 = x;
                f.y0 = y;
                if (!f.swiped && !(f.fired && !f.left)) pressStrike();
                f.swiped = true;
            }
            return;
        }
    }

    public void up(int id) {
        for (Finger f : fingers) {
            if (f.id != id) continue;
            if (!f.fired && !f.swiped) fire(f);
            f.id = -1;
        }
        hero.crouching = false;
        for (Finger f : fingers) if (f.id >= 0 && f.down) hero.crouching = true;
    }

    public void cancel() {
        for (Finger f : fingers) f.id = -1;
        hero.holding = hero.crouching = false;
    }

    /** 切到后台：停在原处 */
    public void sleep() {
        cancel();
        if (phase == PLAY) paused = true;
    }

    /** 返回键；真的该退出时返回 false */
    public boolean back() {
        if (phase == PLAY) {
            if (paused) {
                paused = false;
                home();
            } else {
                paused = true;
                cancel();
            }
            return true;
        }
        if (phase == OVER || phase == DYING) {
            home();
            return true;
        }
        return false;
    }

    private void home() {
        deal(false);
        go(TITLE);
        tune.mood(0);
    }

    private void fire(Finger f) {
        f.fired = true;
        if (f.left) pressJump();
        else pressStrike();
    }

    void pressJump() {
        if (coach == 0 || coach >= 3) pass();
        hero.jump();
    }

    void pressDown() {
        if (coach == 2) pass();
        if (drill == 1 && drilling()) {
            drill = -1;
            fought = true;
            platform.save("fought", 1);
        }
        boolean air = !hero.grounded && hero.state != Runner.LUNGE;
        hero.down();
        if (air && (hero.state == Runner.DIVE || hero.state == Runner.WINDUP) && troupe.here) troupe.seize(hero);
    }

    /** 离上一回出刀多久；连着点的那一刀弹不开人家的兵器 */
    float sinceStrike = 9;
    /** 贴身缠斗时点得太快，这一刀先记着 */
    private float encore;
    private boolean crisp;

    void pressStrike() {
        if (coach == 1) pass();
        boolean taught = drill == 0 && drilling();
        if (taught) drill = 1;
        if (hero.state == Runner.BRAWL && hero.t < Runner.AGAIN) {
            encore = 0.2f;
            return;
        }
        encore = 0;
        crisp = taught || sinceStrike > 0.24f;
        sinceStrike = 0;
        Thing o = things.aim(hero, reach()), r = hero.rival;
        if (hero.state == Runner.BRAWL && r != null && r.live && r.aimed() && Math.abs(r.x - hero.x) < 220 && (o == null || o.kind != Thing.ARROW)) o = r;
        Puppet p = troupe.here ? troupe.closing(hero) : null;
        if (p != null) o = p.body; // 兵器都到眼前了，这一刀当然是冲着它去
        boolean go = hero.strike(o);
        if (go && o != null) sweet = near(o);
    }

    private boolean sweet;

    /** 够近了：贴着脸斩，夺得更多 */
    boolean near(Thing o) {
        float most = 130 + 0.12f * hero.pace; // 跑得快，够近的那一刻也放宽些
        return o.x - hero.x < most && M.hypot(o.x - hero.x, o.y - hero.y - 60) < most + 45;
    }

    float reach() {
        return (330 + 0.1f * hero.pace + 95 * gift.has[Gift.REACH]) * (nightLeft > 0 ? 1.25f : 1);
    }

    boolean ready() {
        return bite >= 1 && nightLeft <= 0 && phase == PLAY;
    }

    // ---------------------------------------------------------------- 更新

    public void update(float dt) {
        dt = Math.min(dt, 1 / 30f);
        panel.step(dt);
        tune.duck(paused);
        if (paused) return;
        phaseAge += dt;
        boolean hold = false;
        for (Finger f : fingers) {
            if (f.id < 0) continue;
            f.age += dt;
            if (!f.fired && !f.swiped && f.age >= TAP && Math.abs(f.y - f.y0) < 12) fire(f);
            hold |= f.left && f.fired && !f.down;
        }
        if (!auto) hero.holding = hold;
        float scale = 1;
        if (slowLeft > 0) {
            slowLeft -= dt;
            scale = slow;
        }
        if (phase == PLAY && choosing()) scale = Math.min(scale, 0.55f); // 寿礼摆在眼前，容他挑一挑
        flow = M.approach(flow, Math.min(scale, tutor()), scale < flow ? 40 : 9, dt);
        scale = flow;
        if (hitStop > 0) {
            hitStop -= dt;
            scale *= 0.08f;
        }
        acc += dt * scale;
        int most = 6;
        while (acc >= STEP && most-- > 0) {
            acc -= STEP;
            tick(STEP);
        }
        if (acc > STEP) acc = 0;
        if (phase == DYING && phaseAge > 1.5f) go(OVER);
        if (phase == TITLE && hero.state == Runner.DEAD) deal(false);
        lens.update(dt);
        shake = M.approach(shake, 0, 6.5f, dt);
        punch = M.approach(punch, 0, 9, dt);
        lamp = M.approach(lamp, 0, 5, dt);
        night = M.approach(night, nightLeft > 0 ? 1 : 0, nightLeft > 0 ? 9 : 5, dt);
        vista.night = night;
        vista.bite = nightLeft > 0 ? 1 : bite;
        tune.pump(dt, chain, heat, nightLeft > 0, troupe.here || loong.here);
    }

    private boolean choosing() {
        for (Thing o : things.all) if (o.live && o.kind == Thing.GIFT && o.x > hero.x && o.x < hero.x + 640) return true;
        return false;
    }

    private void slow(float rate, float seconds) {
        slow = rate;
        slowLeft = Math.max(slowLeft, seconds);
    }

    /** 头一回跟人交手：0 等他弹开一刀，1 等他把挑上天的砸下来，-1 学会了 */
    int drill = -1;
    boolean fought;

    boolean drilling() {
        if (drill < 0 || phase != PLAY || !troupe.here) return false;
        if (drill == 0) {
            Puppet p = troupe.threat(hero);
            return p != null && p.move != Puppet.SLAM && Math.abs(p.y - hero.y) < 130 && hero.state != Runner.LUNGE && hero.state != Runner.REEL;
        }
        Puppet p = troupe.aloft(hero);
        return p != null && !hero.grounded && p.hp <= 3 && hero.state != Runner.LUNGE;
    }

    /** 教学：走到跟前了，时间几乎停住，等他把动作做出来 */
    private float tutor() {
        if (drilling()) return 0.02f;
        if (coach < 0 || phase != PLAY) return 1;
        float at = fate.lessonAt[Math.min(coach, 3)] - hero.x;
        if (fate.lesson >= 0 && fate.lesson <= Math.min(coach, 3)) return 1;
        if (coach == 4) return !hero.grounded && hero.vy < 60 && hero.state != Runner.RISEN ? 0.03f : 1; // 跳到最高处，再教他翻
        if (at < -120) { // 错过了就算了
            coach++;
            return 1;
        }
        float near = coach == 0 ? 250 : coach == 1 ? 260 : coach == 2 ? 290 : 60;
        return at < near && (hero.grounded || coach == 1) ? 0.03f : 1;
    }

    boolean teaching() {
        return phase == PLAY && (coach >= 0 || drill >= 0) && tutor() < 0.5f;
    }

    private void pass() {
        if (coach < 0 || tutor() > 0.5f) return;
        coach++;
        if (coach > 4) finishLesson();
    }

    private void finishLesson() {
        coach = -1;
        learned = true;
        platform.save("learned", 1);
    }

    private void tick(float dt) {
        time += dt;
        worldTime += dt;
        if (phase == PLAY || phase == TITLE) {
            lived += dt;
            float was = hero.x;
            heat();
            fate.v = 690 + 330 * (float) Math.pow(Math.min(1, heat), 0.8f) + 230 * M.clamp(heat - 1, 0, 2.6f);
            hero.pace = fate.v * (nightLeft > 0 ? 1.28f : 1);
            fate.heat = heat;
            fate.age = age();
            if (auto) bot.think(dt);
            if (hero.state == Runner.RIDE) ride(dt);
            hero.step(dt, time);
            run += Math.max(0, hero.x - was);
            grow(dt * 1.25f); // 日子自己也在过：八秒一岁
            powers(dt);
            if (coach == 4 && hero.grounded && hero.x > fate.lessonAt[3] + 200) finishLesson();
            sinceStrike += dt;
            if (encore > 0 && (encore -= dt) > 0 && hero.state == Runner.BRAWL && hero.t >= Runner.AGAIN) pressStrike();
            troupe.step(dt, hero, heat, nightLeft > 0);
        } else {
            hero.step(dt, time);
        }
        things.night = nightLeft > 0;
        things.step(dt, hero, hero.y - 1600);
        cue();
        road.step(dt);
        road.trim(hero.x - 1500);
        if (phase == PLAY || phase == TITLE) {
            fate.arena = loong.here;
            fate.stage = troupe.here;
            fate.extend(hero.x + 3000);
            schedule();
        }
        float ref = road.ground(hero.x + 300, hero.y + 500);
        vista.ahead = fate.regionAt(hero.x + 1500);
        int where = fate.regionAt(hero.x);
        if (where != place) {
            if (place >= 0 && phase == PLAY) panel.enter(Vista.PLACES[where]);
            place = where;
        }
        loong.step(dt, camHX, ref > Road.NONE ? M.clamp(ref, footing - 120, footing + 200) : footing, 1 + 0.5f * heat);
        if (!bare) dress(dt);
        fx.step(dt);
        blades.step(dt);
        bits.step(dt);
        vista.step(dt, hero.x);
        if (hero.grounded && hero.feet != null && hero.feet.kind == Road.HILL && phase != OVER) vista.tread(hero.x, 0.8f);
        level();
        camera(dt);
        target = phase == PLAY || phase == TITLE ? things.aim(hero, reach()) : null;
        mark = M.approach(mark, target != null ? 1 : 0, 18, dt);
        yearAge += dt;
        lotusAge += dt;
        if (hero.y < Math.min(footing, sole) - 820 && hero.state != Runner.RISEN) plunge();
        if (hero.x > 24576) rebase(-16384);
    }

    private void heat() {
        float t = Math.max(0, lived - (learned ? 0 : 14));
        float old = months / 1200;
        heat = 0.5f * M.clamp(t / 240, 0, 1) + 0.5f * M.clamp(old, 0, 1) + Math.max(0, t - 240) / 260 + 1.3f * Math.max(0, old - 1);
        if (heat > 4) heat = 4;
    }

    /** 走得太远了，把整个天地往回挪一截，免得小数不够用 */
    private void rebase(float dx) {
        vista.origin -= dx;
        road.shift(dx);
        things.shift(dx);
        fate.shift(dx);
        loong.shift(dx);
        troupe.shift(dx);
        hero.shift(dx);
        body.shift(dx, 0);
        body.smoke.left += dx;
        fx.shift(dx);
        blades.shift(dx);
        bits.shift(dx);
        camHX += dx;
        rideX += dx;
        maskX += dx;
        lotusX += dx;
    }

    /** 长岁数 */
    private void grow(float m) {
        int was = age();
        months += m;
        int now = age();
        if (now == was) return;
        yearAge = 0;
        if (phase == PLAY && best > 0 && now > best && !past) {
            past = true;
            panel.shout("比哪一世都长", "");
            tune.play(Tune.FULL, 0);
        }
        int d = now >= 100 ? 10 + (now - 100) / 50 : now >= 10 ? now / 10 : now >= 1 ? 0 : -1; // 过了百岁，五十年才做一回寿
        if (d > decade) {
            decade = d;
            birthday(now);
        }
    }

    /** 抓周、弱冠、而立……逢十都有寿礼 */
    private void birthday(int now) {
        panel.herald(now);
        tune.play(Tune.BIRTHDAY, decade);
        if (phase != PLAY) return;
        gift.deal(rng, Math.max(best, now), fate.gifts);
        if (now >= 10 && now / 10 % 2 == 0 && now <= 100 && souls < soulsMost) souls++; // 逢二十添一朵魂火；过了百岁，老天也不再添寿
        platform.haptic(2);
        tune.mood((now / 25) % 4);
        if (decade == 10) jubilee();
    }

    /** 真活到了一百岁：满天的花 */
    private void jubilee() {
        souls = soulsMost;
        hero.guard = Math.max(hero.guard, 2.5f);
        slow(0.4f, 1.1f);
        tune.play(Tune.SLAY, 0);
        platform.haptic(3);
        for (int i = 0; i < 13; i++) {
            float x = hero.x - 260 + i * 150, y = hero.y + 330 + 170 * M.sin(i * 2.4f);
            int c = i % 4 == 0 ? 0xFFFF5A7A : i % 4 == 1 ? 0xFFFFD84A : i % 4 == 2 ? 0xFF5AC8FF : 0xFFB87CFF;
            bits.burst(Confetti.SPARK, x, y, 20, 760, 260, 8, c, 0xFFFFF8E0);
            bits.burst(Confetti.PETAL, x, y, 8, 420, 260, 10, c, 0xFFFFFFFF);
            bits.ring(x, y, 170, 0.8f, c);
        }
    }

    private void schedule() {
        int a = age();
        if (stoneA > 0 && a >= stoneA - 1) {
            askTomb = stoneA;
            stoneA = -1;
        } else if (stoneB > 0 && a >= stoneB - 1) {
            askTomb = stoneB;
            stoneB = -1;
        }
        if (askTomb >= 0 && fate.tomb < 0) {
            fate.tomb = askTomb;
            askTomb = -1;
        }
        if (a >= nextLoong && !loong.here && !troupe.here && !fate.general && nightLeft <= 0 && fate.gifts[0] < 0 && lived > restLoong) {
            nextLoong += 18;
            if (a >= nextLoong) nextLoong = a + 15;
            restLoong = lived + 45; // 两回之间总得隔一阵
            if (turn++ % 2 == 1) { // 舞龙和大将轮着来
                fate.general = true;
                return;
            }
            loong.arrive(things, camHX);
            panel.shout("舞龙来了", "从尾巴斩到头");
            tune.play(Tune.GONG, 0);
        }
    }

    private int turn;

    /** 跑到戏台跟前，戏班登场 */
    private void cue() {
        for (Thing o : things.all) {
            if (!o.live || o.kind != Thing.CUE || o.x > hero.x) continue;
            o.live = false;
            if (phase != PLAY && phase != TITLE || loong.here || troupe.here) return;
            troupe.arrive(o.note, hero);
            tune.play(Tune.TROUPE, troupe.big ? 1 : 0);
            if (troupe.big) {
                panel.shout("大将叫阵", "拔光他背上四面旗");
                shake = Math.max(shake, 0.6f);
                platform.haptic(3);
            } else if (++scenes == 1) panel.shout("戏班拿人", "刀光一闪就斩，正好弹开");
            return;
        }
    }

    private int scenes;
    /** 眼下在哪处地界 */
    private int place = -1;

    /** 每一世带着的本事 */
    private void powers(float dt) {
        if (chainLeft > 0 && (chainLeft -= dt * (loong.here || troupe.here ? 0.5f : hero.grounded ? 1 : 0.7f)) <= 0) chain = 0; // 不落地，连斩就断得慢
        if (nightLeft > 0) {
            nightLeft -= dt;
            if (nightLeft <= 0) daybreak();
            else if ((parade -= dt) < 0) {
                parade = 0.05f;
                fx.puff(hero.x - 30, hero.y + 30, -200, 60, 13, 1.7f, 0.5f, 0.35f, Fx.VIOLET);
            }
        }
        if (gift.has[Gift.MASK] > 0) {
            maskClock -= dt;
            if (maskClock <= 0 && nightLeft <= 0) {
                Thing o = quarry();
                if (o != null) {
                    prey = o;
                    maskAge = 0;
                    maskX = hero.x;
                    maskY = hero.y + 80;
                    maskClock = 8.5f - 1.8f * gift.has[Gift.MASK];
                    tune.play(Tune.MASK, 0);
                } else maskClock = 0.3f;
            }
        }
        if (maskAge < 0.34f) {
            maskAge += dt;
            if (maskAge >= 0.34f && prey != null) {
                if (prey.live && !prey.done) smashed(prey);
                prey = null;
            }
        }
        if (gift.has[Gift.SHELL] > 0 && !shell) {
            shellClock += dt;
            if (shellClock > 19 - 5 * gift.has[Gift.SHELL]) {
                shell = true;
                shellClock = 0;
                tune.play(Tune.SHELL, 0);
            }
        }
    }

    private float parade;

    /** 鬼面挑谁咬：前头最近的障碍 */
    private Thing quarry() {
        Thing b = null;
        for (Thing o : things.all) {
            if (!o.hurts() || o.kind == Thing.CROW || o.kind == Thing.ARROW) continue;
            float dx = o.x - hero.x;
            if (dx < 260 || dx > 900) continue;
            if (b == null || o.x < b.x) b = o;
        }
        return b;
    }

    // ---------------------------------------------------------------- 入夜

    /** 日头吃干净了，把天放黑：夜里是他的地界，辟邪的东西全哑了火，碰着就碎 */
    void nightfall() {
        if (!ready()) return;
        nightSpan = nightLeft = 7.5f + 2.2f * gift.has[Gift.NIGHT];
        nights++;
        bite = 0;
        hero.guard = Math.max(hero.guard, 0.6f);
        fx.burst(hero.x, hero.y + 70, 18, 700, 30, 0.7f);
        bits.ring(hero.x, hero.y + 70, 900, 0.8f, 0xFFB890FF);
        lens.rush(0.10f);
        lens.split(9);
        lens.wave(hero.x, hero.y + 70, 260, 40);
        shake = Math.max(shake, 0.8f);
        slow(0.25f, 0.28f);
        platform.haptic(3);
        panel.shout("入 夜", "百无禁忌");
        tune.play(Tune.NIGHT, 0);
    }

    private void daybreak() {
        nightLeft = 0;
        hero.guard = Math.max(hero.guard, 1.6f);
        things.blast(hero.x + 500, hero.y + 80, 900, false);
        fx.flash = 1;
        tune.play(Tune.DAWN, 0);
    }

    // ---------------------------------------------------------------- 斩

    private static final String[] MONTH = new String[600];

    static {
        for (int i = 0; i < MONTH.length; i++) MONTH[i] = i >= 24 || i == 12 ? "+" + Math.round(i / 12f) + "岁" : "+" + i + "月";
    }

    /** 连得越长，一刀夺得越多：十二连起双倍，二十四连起三倍 */
    int tier() {
        return 1 + Math.min(2, chain / 12);
    }

    /** 斩掉一个：连斩加一，夺来阳寿，日头被啃掉一口 */
    private void reap(Thing o, boolean close, boolean own) {
        chain++;
        reaped++;
        longest = Math.max(longest, chain);
        chainLeft = CHAIN_TIME;
        int tier = tier();
        float gain = Thing.MONTHS[o.kind] * tier * (1 + 0.35f * gift.has[Gift.GREED]);
        if (close) gain += 1;
        if (o.kind == Thing.PEACH) gain = 12;
        int n = Math.round(gain);
        if (n > 0) {
            grow(n);
            bits.say(MONTH[Math.min(MONTH.length - 1, n)], o.x, o.y + 44, close ? 38 : 28 + 3 * tier, night > 0.5f ? 0xFFFFE9B0 : close ? 0xFFE03A5A : 0xFF3A2058);
        }
        if (nightLeft <= 0 && own) {
            float was = bite;
            bite = Math.min(1, bite + (close ? 0.055f : 0.04f) * (1 + 0.25f * gift.has[Gift.NIGHT]) / (1 + 0.7f * Math.max(0, heat - 0.5f)));
            if (bite >= 1 && was < 1) {
                panel.ready();
                tune.play(Tune.FULL, 0);
            }
        }
        if (chain % 40 == 0) {
            if (souls < soulsMost && (age() < 100 || chain % 120 == 0)) { // 过了百岁，老天就不这么好说话了
                souls++;
                panel.shout(chain + " 连", "续上一朵魂火");
            } else panel.shout(chain + " 连", "");
            tune.play(Tune.BIRTHDAY, 1);
        }
    }

    @Override
    public void struck(Thing o) {
        float along = 300;
        boolean close = sweet;
        sweet = false;
        blades.cut(hero.combo, hero.x, hero.y, hero.vx * 0.3f);
        surge(0.9f, -260, 120);
        shine(0.45f, 0.7f, -0.2f);
        if (o.kind == Thing.FOE) {
            clash(o);
            return;
        }
        if (!o.live || o.done) return; // 半路上被别的东西先撞碎了
        fx.pop(o.x, o.y, close ? 150 : 100);
        hitStop = close ? 0.060f : 0.034f;
        punch = close ? 1 : 0.55f;
        shake = Math.max(shake, close ? 0.34f : 0.2f);
        platform.haptic(close ? 2 : 1);
        boolean low = o.y - road.ground(o.x, o.y) < 90;
        hero.vy = low ? 600 : hero.recoil;
        switch (o.kind) {
            case Thing.GIFT:
                take(o);
                return;
            case Thing.TOMB:
                souls = Math.min(soulsMost, souls + 1);
                panel.shout("刨了自己的坟", "多一条命");
                tune.play(Tune.BIRTHDAY, 2);
                shatter(o, along);
                o.live = false;
                return;
            case Thing.ROCKET:
                o.live = false;
                rideAge = rideLean = 0;
                rideX = hero.x;
                rideY = o.y + 30;
                hero.mount();
                tune.play(Tune.ROCKET, 0);
                platform.haptic(3);
                return;
            case Thing.ARROW: // 斩回去，谁放的还给谁
                reap(o, close, true);
                troupe.bounce(o, hero);
                tune.play(Tune.PARRY, 0);
                bits.burst(Confetti.SPARK, o.x, o.y, 9, 520, 200, 5, 0xFFFFFFFF, 0xFFFFE27A);
                return;
            case Thing.BALL:
                o.step = 1;
                o.age = 0;
                o.vx = hero.pace + 780;
                o.vy = 620;
                reap(o, close, true);
                tune.play(Tune.KICK, chain);
                bits.burst(Confetti.SPARK, o.x, o.y, 16, 520, 300, 5, 0xFFFFE27A, 0xFFFF7A5A);
                return;
            case Thing.CRACKER:
                reap(o, close, true);
                detonate(o);
                hero.vy = 1330;
                hero.guard = Math.max(hero.guard, 0.5f);
                return;
            case Thing.PEARL:
                reap(o, close, true);
                peel(o);
                shatter(o, along);
                tune.play(Tune.SLASH, chain);
                return;
            case Thing.HEAD:
                slay(o);
                return;
            case Thing.BELL:
                o.done = true;
                o.swayV = 9;
                reap(o, close, true);
                tune.play(Tune.BELL, chain);
                bits.ring(o.x, o.y, 90, 0.5f, 0xFFFFE7A0);
                if (o.note == 2) peal(o);
                return;
            default:
                reap(o, close, true);
                tune.play(close ? Tune.CLOSE : Tune.SLASH, chain);
                shatter(o, along);
                o.live = false;
        }
        if (gift.has[Gift.MIRROR] > 0) { // 镜中的另一个他，同一刀再带走一个
            Thing p = things.aim(hero, reach() * 1.1f);
            if (p != null && p.kind < Thing.ROCKET && p.kind != Thing.BALL && p.kind != Thing.BELL) {
                fx.blinkFrom(o.x, o.y);
                fx.blinkTo(p.x, p.y);
                fx.pop(p.x, p.y, 90);
                smashed(p);
            }
        }
    }

    /** 敲到最后一口钟：前头一口没漏，就多给一岁 */
    private void peal(Thing end) {
        for (Thing p : things.all) if (p.live && p.kind == Thing.BELL && !p.done && p.x < end.x && p.x > hero.x - 900) return;
        grow(12);
        panel.shout("一口不落", "+1岁");
        tune.play(Tune.BIRTHDAY, 2);
        for (Thing p : things.all) if (p.live && p.kind == Thing.BELL && p.x <= end.x) bits.burst(Confetti.SPARK, p.x, p.y, 10, 480, 200, 6, 0xFFFFE27A, 0xFFFFF8E0);
    }

    // ---------------------------------------------------------------- 交手

    @Override
    public void clashed(Thing o) {
        blades.cut(hero.combo, hero.x, hero.y, hero.vx * 0.3f);
        surge(0.8f, -200, 80);
        shine(0.45f, 0.7f, -0.2f);
        tune.play(Tune.DASH, 0);
        clash(o);
    }

    private void clash(Thing o) {
        Puppet p = troupe.of(o);
        if (p != null) troupe.struck(p, hero, crisp, nightLeft > 0);
    }

    /** 两样兵器碰上的那一点 */
    private float edgeX(Puppet p) {
        return p.x - 40;
    }

    private float edgeY(Puppet p) {
        return M.lerp(p.y, hero.y, 0.5f) + 86;
    }

    /** 交手夺来的阳寿 */
    private void spoil(float n, float x, float y, float big) {
        int gain = Math.round(n * tier() * (1 + 0.35f * gift.has[Gift.GREED]));
        grow(gain);
        bits.say(MONTH[Math.min(MONTH.length - 1, gain)], x, y, big, night > 0.5f ? 0xFFFFE9B0 : 0xFF3A2058, hero.pace * 0.9f);
    }

    private void link(float bitten) {
        chain++;
        longest = Math.max(longest, chain);
        chainLeft = CHAIN_TIME;
        if (nightLeft > 0) return;
        float was = bite;
        bite = Math.min(1, bite + bitten * (1 + 0.25f * gift.has[Gift.NIGHT]) / (1 + 0.7f * Math.max(0, heat - 0.5f)));
        if (bite >= 1 && was < 1) {
            panel.ready();
            tune.play(Tune.FULL, 0);
        }
    }

    @Override
    public void glinted(Puppet p) {
        if (p.kind != Puppet.GONG) tune.play(Tune.GLINT, p.move == Puppet.SLAM ? 1 : 0);
    }

    @Override
    public void blocked(Puppet p) {
        bits.burst(Confetti.SPARK, edgeX(p), edgeY(p), 7, 460, hero.vx, 4, 0xFFFFFFFF, 0xFFFFD070);
        hitStop = Math.max(hitStop, 0.022f);
        shake = Math.max(shake, 0.12f);
        chainLeft = chain > 0 ? Math.max(chainLeft, 1.6f) : 0;
        platform.haptic(1);
        tune.play(Tune.CLANG, hero.combo);
    }

    @Override
    public void parried(Puppet p) {
        float x = edgeX(p), y = edgeY(p);
        hero.guard = Math.max(hero.guard, 0.45f);
        bits.burst(Confetti.SPARK, x, y, 26, 900, hero.vx, 6, 0xFFFFFFFF, 0xFFFFE27A);
        bits.ring(x, y, 190, 0.34f, 0xFFFFFFFF, hero.pace);
        bits.say("弹", x, y + 90, 60, 0xFFE8385A, hero.pace * 0.94f);
        fx.pop(x, y, 170);
        hitStop = 0.11f;
        slow(0.35f, 0.24f);
        punch = 1;
        shake = Math.max(shake, 0.4f);
        lens.split(5);
        link(0.06f);
        platform.haptic(2);
        tune.play(Tune.PARRY, 1);
    }

    @Override
    public void cracked(Puppet p) {
        float x = p.x, y = p.y + 90 * p.size();
        bits.burst(Confetti.SPARK, x, y, 18, 700, hero.vx, 6, 0xFFFFD24A, 0xFFFFFFFF);
        bits.ring(x, y, 150, 0.4f, 0xFFFFD24A, hero.pace);
        bits.say("破", x + 30, y + 130 * p.size(), 54, 0xFFD88A10, hero.pace);
        hitStop = Math.max(hitStop, 0.08f);
        shake = Math.max(shake, 0.35f);
        platform.haptic(2);
        tune.play(Tune.BREAK, 0);
    }

    @Override
    public void wounded(Puppet p, float hurt) {
        float x = p.x - 14, y = p.y + 84 * p.size();
        fx.pop(x, y, 96);
        fx.splash(x, y, 5, 420, 0.8f, 0.45f);
        bits.burst(Confetti.PAPER, x, y, 5, 460, hero.vx * 0.9f + 120, 8, PuppetPaint.tone(p.kind), 0xFFFFF0D0);
        hitStop = Math.max(hitStop, 0.045f);
        punch = Math.max(punch, 0.5f);
        shake = Math.max(shake, 0.22f);
        link(0.018f);
        grow(tier() * 0.5f);
        platform.haptic(1);
        tune.play(Tune.HIT, chain);
    }

    @Override
    public void plucked(Puppet p) {
        float x = p.x, y = p.y + 210;
        hero.guard = Math.max(hero.guard, 0.7f);
        bits.burst(Confetti.PAPER, x, y, 22, 700, hero.vx, 13, 0xFFE5302E, 0xFFFFCB45);
        bits.ring(x, y, 220, 0.45f, 0xFFFFE27A, hero.pace);
        bits.say(p.flags == 1 ? "最后一面" : "拔旗", x, y + 60, 50, 0xFFD8284A, hero.pace);
        spoil(4, x, y - 60, 34);
        hitStop = 0.13f;
        slow(0.35f, 0.3f);
        shake = 0.8f;
        platform.haptic(3);
        tune.play(Tune.BREAK, 1);
        tune.play(Tune.GONG, 0);
    }

    private static final float[] WORTH = {0, 4, 4, 3, 8, 30};

    @Override
    public void felled(Puppet p) {
        float x = p.x, y = p.y + 80 * p.size();
        int tone = PuppetPaint.tone(p.kind);
        reaped++;
        boolean air = p.y > road.ground(p.x, p.y + 40) + 60;
        bits.burst(Confetti.PAPER, x, y, p.big() ? 46 : 20, p.big() ? 900 : 620, hero.vx, 12, tone, 0xFFFFF0D0);
        bits.burst(Confetti.SPARK, x, y, p.big() ? 40 : 14, 760, hero.vx, 6, 0xFFFFE27A, 0xFFFFFFFF);
        bits.ring(x, y, p.big() ? 420 : 190, 0.45f, 0xFFFFF0C0, hero.pace);
        spoil(WORTH[p.kind] * (air ? 1.5f : 1), x, y + 70, p.big() ? 48 : 34);
        hitStop = p.big() ? 0.18f : 0.09f;
        slow(p.big() ? 0.22f : 0.4f, p.big() ? 0.9f : 0.16f);
        shake = Math.max(shake, p.big() ? 1 : 0.45f);
        platform.haptic(p.big() ? 3 : 2);
        if (p.big()) {
            slain++;
            fx.flash = 0.8f;
            lens.split(9);
            if (souls < soulsMost) souls++;
            panel.shout("斩将", souls > 0 ? "续上一朵魂火" : "");
            tune.play(Tune.SLAY, 0);
        } else tune.play(Tune.FELL, 0);
    }

    @Override
    public void quaked(float x, float y) {
        fx.ring(x, y + 2, 420);
        fx.dust(x, y, 1, 0);
        shake = Math.max(shake, 0.7f);
        platform.haptic(2);
        tune.play(Tune.SLAM, 0);
    }

    @Override
    public void loosed(Puppet p) {
        tune.play(Tune.SHOT, 0);
    }

    @Override
    public void slipped(Puppet p) {
        if (phase != PLAY || Math.abs(p.x - hero.x) > 300) return;
        grow(1);
        bite = Math.min(1, bite + 0.02f);
        chainLeft = chain > 0 ? CHAIN_TIME : 0;
        bits.say("闪", hero.x + 20, hero.y + 150, 34, 0xFF7A4AD0, hero.pace * 0.9f);
        tune.play(Tune.GRAZE, 0);
    }

    @Override
    public void hitBy(Puppet p) {
        if (phase != PLAY && phase != TITLE) return;
        if (auto && phase == TITLE) {
            hero.guard = 0.8f;
            return;
        }
        if (drill == 0) { // 还没教过，不作数
            hero.guard = 0.5f;
            return;
        }
        if (shell) {
            shell = false;
            shellClock = 0;
            hero.guard = 0.9f;
            fx.burst(hero.x, hero.y + 60, 14, 460, 20, 0.8f);
            bits.ring(hero.x, hero.y + 60, 150, 0.4f, 0xFFB890FF);
            tune.play(Tune.SHELL, 1);
            platform.haptic(2);
            return;
        }
        troupe.scarred = true;
        wounded(Puppet.CAUSE[p.kind]);
    }

    @Override
    public void ended(boolean won, boolean big) {
        fate.stage = false;
        if (phase != PLAY && phase != TITLE) return;
        fate.curtain(hero.x);
        if (!won) return;
        if (!troupe.scarred && !big) { // 一下没挨着：满堂彩
            grow(12);
            panel.shout("满堂彩", "+1岁");
            tune.play(Tune.BIRTHDAY, 2);
            for (int i = 0; i < 5; i++) bits.burst(Confetti.PETAL, hero.x + 120 + i * 130, hero.y + 330, 7, 380, hero.vx, 10, 0xFFFF8AA0, 0xFFFFE6A0);
        }
    }

    private void take(Thing o) {
        int k = o.note;
        gift.has[k]++;
        for (Thing p : things.all) {
            if (p.live && p.kind == Thing.GIFT) {
                p.live = false;
                bits.burst(Confetti.SPARK, p.x, p.y, p == o ? 26 : 8, p == o ? 620 : 260, 200, 5, 0xFFFFE27A, 0xFFFFB040);
            }
        }
        bits.ring(o.x, o.y, 170, 0.5f, 0xFFFFD86A);
        if (k == Gift.FLIP) hero.flipsMost = 1 + gift.has[k];
        else if (k == Gift.WIND) hero.windMost = Runner.GLIDE_TIME + 0.6f * gift.has[k];
        else if (k == Gift.LIFE) {
            soulsMost = SOULS + gift.has[k];
            souls = Math.min(soulsMost, souls + 2);
        } else if (k == Gift.SHELL) shell = true;
        else if (k == Gift.MASK) maskClock = 1;
        hero.fresh();
        panel.shout(Gift.SIGN[k], Gift.WHAT[k]);
        tune.play(Tune.GIFT, 0);
        platform.haptic(2);
    }

    /** 碎成一地：各有各的碎法 */
    private void shatter(Thing o, float along) {
        fx.splash(o.x, o.y, 7, 420, 0.8f, 0.5f);
        switch (o.kind) {
            case Thing.LANTERN:
            case Thing.BULB:
                bits.burst(Confetti.PAPER, o.x, o.y, 12, 420, along, 8, 0xFFFF7A3A, 0xFFFFD35A);
                bits.burst(Confetti.SPARK, o.x, o.y, 9, 460, along, 5, 0xFFFFF0B0, 0xFFFFA040);
                break;
            case Thing.KITE:
                bits.burst(Confetti.PAPER, o.x, o.y, 16, 440, along, 9, 0xFF2F8FE8, 0xFFFFF4DC);
                bits.burst(Confetti.PAPER, o.x, o.y, 6, 380, along, 8, 0xFFE8434A, 0xFFFFCF4A);
                break;
            case Thing.TALISMAN:
                bits.burst(Confetti.PAPER, o.x, o.y, 18, 480, along, 7, 0xFFFFE468, 0xFFE8483A);
                break;
            case Thing.ROOSTER:
                bits.burst(Confetti.FEATHER, o.x, o.y, 20, 470, along, 9, 0xFFFFFFFF, 0xFFFFC04A);
                bits.burst(Confetti.FEATHER, o.x, o.y, 6, 420, along, 9, 0xFF1FA88C, 0xFF1F7FD8);
                break;
            case Thing.TIGER:
                bits.burst(Confetti.PETAL, o.x, o.y, 18, 460, along, 10, 0xFFFFFFFF, 0xFFFFF0E0); // 棉花
                bits.burst(Confetti.PAPER, o.x, o.y, 12, 460, along, 10, 0xFFFFB52E, 0xFFF0861E);
                break;
            case Thing.DOOR:
                for (int i = -1; i <= 1; i++) bits.burst(Confetti.CHIP, o.x, o.y + i * 90, 10, 640, along + 260, 17, 0xFFE23E34, 0xFFB4202C);
                bits.burst(Confetti.SPARK, o.x, o.y, 12, 560, along, 6, 0xFFFFD860, 0xFFFFF4C0);
                shake = Math.max(shake, 0.4f);
                break;
            case Thing.STAKES:
                bits.burst(Confetti.CHIP, o.x, o.y, 14, 560, along, 13, 0xFFC4713C, 0xFFF0C080);
                bits.burst(Confetti.PETAL, o.x, o.y + 20, 9, 380, along, 7, 0xFFFFA6C4, 0xFFFFE0EA);
                break;
            case Thing.BEAM:
                for (int i = -1; i <= 1; i++) bits.burst(Confetti.CHIP, o.x, o.y + i * 80, 9, 620, along, 16, 0xFFE4483A, 0xFF1F78C8);
                break;
            case Thing.PEARL:
                bits.burst(Confetti.PETAL, o.x, o.y, 18, 520, along, 11, 0xFFFF5A4A, 0xFFFFD04A);
                bits.burst(Confetti.SPARK, o.x, o.y, 10, 560, along, 6, 0xFFFFF0B0, 0xFF5AB0F0);
                break;
            case Thing.TOMB:
                bits.burst(Confetti.CHIP, o.x, o.y, 16, 520, along, 13, 0xFFE4E8EE, 0xFFA2AEC2);
                break;
            default:
                bits.burst(Confetti.SPARK, o.x, o.y, 12, 480, along, 5, 0xFFFFE27A, 0xFFFF8A4A);
        }
    }

    /** 一挂鞭炮炸开，波及左近，旁边的也跟着响 */
    private void detonate(Thing o) {
        o.done = true;
        tune.play(Tune.CRACK, 0);
        shake = Math.max(shake, 0.55f);
        for (int i = 0; i < 6; i++) {
            bits.burst(Confetti.PAPER, o.x, o.y + 60 - i * 24, 7, 620, 120, 6, 0xFFF04A38, 0xFFFF8A6A);
            bits.burst(Confetti.SPARK, o.x, o.y + 60 - i * 24, 5, 760, 120, 6, 0xFFFFF4C0, 0xFFFFC040);
        }
        bits.ring(o.x, o.y, 260, 0.4f, 0xFFFFE9A0);
        things.blast(o.x, o.y, 270, true);
        troupe.blast(o.x, o.y, 330, 3);
    }

    @Override
    public void smashed(Thing o) {
        if (o.kind == Thing.FOE) {
            troupe.smash(troupe.of(o), 3);
            return;
        }
        if (o.kind == Thing.CUE) return;
        if (o.kind == Thing.ARROW) {
            o.live = false;
            return;
        }
        if (o.done || !o.live || o.kind == Thing.CROW) {
            if (o.kind == Thing.CROW) o.live = false;
            return;
        }
        if (o.kind == Thing.CRACKER) {
            reap(o, false, false);
            detonate(o);
            return;
        }
        if (o.kind == Thing.PEARL) {
            reap(o, false, false);
            peel(o);
            shatter(o, 200);
            return;
        }
        if (o.kind == Thing.HEAD) {
            slay(o);
            return;
        }
        if (o.kind == Thing.BELL) {
            o.done = true;
            o.swayV = 9;
            tune.play(Tune.BELL, chain);
            reap(o, false, false);
            return;
        }
        reap(o, false, false);
        shatter(o, 420);
        tune.play(Tune.SMASH, chain);
        o.live = false;
    }

    /** 龙身上的绣球少了一只；斩光了，龙头就低下来 */
    private void peel(Thing o) {
        loong.hit(o);
        if (!loong.bare) return;
        panel.shout("最后一刀", "");
        slow(0.5f, 0.4f);
    }

    /** 最后一刀落在龙头上 */
    private void slay(Thing o) {
        slain++;
        chain += 4;
        reap(o, true, true);
        grow(12);
        for (int i = 0; i < Loong.BONES; i++) {
            float x = loong.x[i], y = loong.y[i];
            bits.burst(i % 2 == 0 ? Confetti.PAPER : Confetti.PETAL, x, y, 9, 620, 200, 11, 0xFFF2482E, 0xFFFFCF4A);
            if (i % 3 == 0) {
                bits.burst(Confetti.SPARK, x, y, 10, 900, 100, 7, 0xFFFFF4C0, i % 2 == 0 ? 0xFF6AD0FF : 0xFFFF7AB0);
                bits.ring(x, y, 200, 0.6f, 0xFFFFE9A0);
            }
        }
        loong.clear();
        shake = 1;
        hitStop = 0.12f;
        slow(0.3f, 0.7f);
        lens.split(8);
        fx.flash = 0.8f;
        if (hero.state == Runner.LUNGE || hero.state == Runner.SLASH) hero.vy = 900;
        else hero.toss(900);
        platform.haptic(3);
        panel.shout("斩龙", "");
        tune.play(Tune.SLAY, 0);
        fate.arena = false;
    }

    @Override
    public void spat(float x, float y) {
        Thing b = things.add(Thing.BALL, x, y);
        b.vx = -120;
        b.vy = 160;
        tune.play(Tune.KICK, -1);
    }

    @Override
    public void left() {
        fate.arena = false;
    }

    // ---------------------------------------------------------------- 挨着、躲着

    @Override
    public void touched(Thing o) {
        if (phase != PLAY && phase != TITLE) return;
        if (o.kind == Thing.PEACH) {
            reap(o, false, true);
            bits.burst(Confetti.PETAL, o.x, o.y, 14, 420, 200, 8, 0xFFFFB0C4, 0xFFFFE6A0);
            bits.ring(o.x, o.y, 110, 0.4f, 0xFFFFE0A0);
            o.live = false;
            tune.play(Tune.PEACH, 0);
            platform.haptic(1);
            return;
        }
        if (o.kind == Thing.GIFT) {
            take(o);
            return;
        }
        if (nightLeft > 0 || hero.state == Runner.RIDE) { // 夜里碰着就碎
            smashed(o);
            hitStop = Math.max(hitStop, 0.02f);
            platform.haptic(1);
            return;
        }
        if (hero.state == Runner.DIVE && (o.kind <= Thing.CRACKER || o.kind == Thing.ARROW)) { // 从天上砸下来，砸着谁算谁
            smashed(o);
            hero.toss(820);
            return;
        }
        if (hero.immune()) {
            if (!o.passed) {
                o.passed = true;
                if (hero.state == Runner.DASH) grazed(o);
            }
            return;
        }
        if (auto && phase == TITLE) {
            hero.guard = 0.8f;
            smashed(o);
            return;
        }
        if (shell) {
            shell = false;
            shellClock = 0;
            hero.guard = 0.9f;
            fx.burst(hero.x, hero.y + 60, 14, 460, 20, 0.8f);
            bits.ring(hero.x, hero.y + 60, 150, 0.4f, 0xFFB890FF);
            tune.play(Tune.SHELL, 1);
            platform.haptic(2);
            smashed(o);
            return;
        }
        wounded(Thing.CAUSE[o.kind]);
        if (o.kind != Thing.CROW) {
            shatter(o, 100);
            if (o.kind == Thing.CRACKER) o.done = true;
        }
        if (o.kind != Thing.CRACKER) o.live = false;
    }

    /** 上一回是被什么伤的 */
    String lastWound = "";

    private void wounded(String why) {
        lastWound = why;
        chain = 0;
        chainLeft = 0;
        if (coach < 0) souls--; // 学着的时候不算
        hitStop = 0.10f;
        shake = 1;
        lens.split(9);
        platform.haptic(3);
        body.stir = 1;
        body.burst(hero.x, hero.y + 60, 20, 50, 60, 0.8f);
        fx.burst(hero.x, hero.y + 60, 12, 420, 18, 0.5f);
        panel.hurt();
        if (souls <= 0) {
            die(why);
            return;
        }
        hero.hurt();
        slow(0.4f, 0.22f);
        tune.play(Tune.HURT, 0);
    }

    /** 贴着边躲过去的，白捡一个月 */
    @Override
    public void grazed(Thing o) {
        if (phase != PLAY || hero.state == Runner.DEAD || nightLeft > 0) return;
        grow(1);
        chainLeft = chain > 0 ? Math.max(chainLeft, 1.4f) : 0;
        bite = Math.min(1, bite + 0.012f);
        bits.say("险", hero.x + 20, hero.y + 150, 26, 0xFF7A4AD0);
        tune.play(Tune.GRAZE, 0);
    }

    @Override
    public void cried(Thing o) {
        if (o.kind == Thing.ROOSTER) tune.play(Tune.CROW, 0);
        else if (o.kind == Thing.TIGER) tune.play(Tune.POUNCE, 0);
        else if (o.kind == Thing.TALISMAN) tune.play(Tune.DART, 0);
        else if (o.kind == Thing.SPOUT) tune.play(Tune.FIZZ, 0);
    }

    /** 掉进云海 */
    private void plunge() {
        if (phase == DYING || phase == OVER) return;
        if (phase == TITLE) {
            lift();
            return;
        }
        chain = 0;
        chainLeft = 0;
        lastWound = "一脚踏空";
        if (nightLeft <= 0 && coach < 0) souls--; // 夜里是自己家，掉下去不算
        panel.hurt();
        platform.haptic(3);
        if (souls <= 0) {
            die("一脚踏空");
            hero.vy = 0;
            return;
        }
        tune.play(Tune.HURT, 1);
        panel.shout("地府不收", "退回");
        lift();
    }

    private void lift() {
        Road.Slab s = road.next(hero.x + 240, 260);
        float hx = Math.max(hero.x + 340, s == null ? hero.x + 340 : s.x0 + 130), hy = s == null ? footing : s.at(hx);
        hero.rise(hx, hy);
        for (Thing o : things.all) if (o.hurts() && o.x > hx - 420 && o.x < hx + 420) o.live = false;
        shake = 0.7f;
    }

    // ---------------------------------------------------------------- 骑窜天猴

    private static final float RIDE_TIME = 1.55f;

    private float ride(float dt) {
        rideAge += dt;
        float u = rideAge / RIDE_TIME, v = 620 + 900 * M.smooth(0, 0.4f, u), a = M.lerp(1.35f, 0.35f, M.smooth(0.05f, 0.75f, u)) - 0.75f * M.smooth(0.75f, 1, u);
        rideX += M.cos(a) * v * dt * 1.15f;
        rideY += M.sin(a) * v * dt * 0.62f;
        hero.vx = M.cos(a) * v * 1.15f;
        hero.vy = M.sin(a) * v * 0.62f;
        hero.x = rideX;
        hero.y = rideY;
        rideLean = M.PI / 2 - a;
        for (int i = 0; i < 2; i++) bits.emit(Confetti.SPARK, rideX - M.cos(a) * 80 + rng.range(-8, 8), rideY - 60 - M.sin(a) * 60, -M.cos(a) * 500 + rng.range(-160, 160), -M.sin(a) * 500 + rng.range(-160, 160), rng.range(4, 8), rng.range(0.4f, 0.9f), rng.next() < 0.5f ? 0xFFFFF0B0 : 0xFFFF8A3A);
        things.blast(rideX, rideY, 190, true);
        troupe.blast(rideX, rideY, 210, 3);
        shake = Math.max(shake, 0.16f);
        if (u >= 1) {
            for (int i = 0; i < 5; i++) {
                float t = i * M.TAU / 5, px = rideX + 150 * M.cos(t), py = rideY + 110 * M.sin(t);
                int c = i % 3 == 0 ? 0xFFFF6A8A : i % 3 == 1 ? 0xFF6AD0FF : 0xFFFFE06A;
                bits.burst(Confetti.SPARK, px, py, 18, 820, 200, 7, c, 0xFFFFF8E0);
                bits.ring(px, py, 190, 0.6f, c);
            }
            hero.dismount(820);
            shake = 0.9f;
            hitStop = 0.05f;
            slow(0.45f, 0.35f);
            tune.play(Tune.BURST, 0);
            platform.haptic(3);
            // 炸开的花里头掉下一串灯，正好一路斩下去
            for (int i = 0; i < 5; i++) things.add(i == 2 ? Thing.PEACH : Thing.LANTERN, rideX + 330 + i * 0.36f * hero.pace, rideY + 130 - i * i * 17);
        }
        return u;
    }

    private float rideLean;

    // ---------------------------------------------------------------- 主角的动静

    @Override
    public void jumped() {
        fx.dust(hero.x - 10, hero.y, 0.25f, -0.3f);
        surge(0.35f, -60, -260);
        tune.play(Tune.JUMP, 0);
    }

    @Override
    public void flipped() {
        fx.kickOff(hero.x, hero.y + 20);
        surge(0.75f, -80, -420);
        tune.play(Tune.FLIP, 0);
    }

    @Override
    public void landed(float power) {
        fx.dust(hero.x, hero.y, 0.18f + 0.4f * power, -0.3f);
        shake = Math.max(shake, 0.12f * power);
        if (power > 0.4f) tune.play(Tune.LAND, 0);
    }

    @Override
    public void slammed() {
        int lv = gift.has[Gift.LOTUS];
        float r = 170;
        if (lv > 0) {
            r = 330 + 110 * lv;
            lotusAge = 0;
            lotusX = hero.x + 60;
            lotusY = hero.y;
            lotusR = r;
            tune.play(Tune.LOTUS, 0);
        } else tune.play(Tune.SLAM, 0);
        fx.ring(hero.x, hero.y + 2, r);
        fx.dust(hero.x, hero.y, 1, 0);
        shake = Math.max(shake, 0.5f);
        things.blast(hero.x + 60, hero.y + 30, r, lv > 0);
        troupe.slammed(hero.x + 30, hero.y, r, lv > 0);
        platform.haptic(2);
        for (int i = -3; i <= 3; i++) vista.tread(hero.x + i * 26, 1);
    }

    @Override
    public void dashed() {
        fx.shed(body, hero.rig, 0xFFB79AF0, 0.26f);
        fx.blinkFrom(hero.x, hero.y + 66);
        surge(1, -300, 0);
        tune.play(Tune.DASH, 0);
    }

    @Override
    public void arrived() {
        fx.gather(hero.x, hero.y + 60);
    }

    @Override
    public void dived() {
        fx.streakFrom(hero.x, hero.y + 90, 40);
        surge(0.6f, 0, 300);
        tune.play(Tune.DIVE, 0);
    }

    @Override
    public void slid() {
        fx.dust(hero.x, hero.y, 0.35f, -0.6f);
        surge(0.4f, -160, 0);
        tune.play(Tune.SLIDE, 0);
    }

    @Override
    public void stepped() {
        if (hero.feet != null && hero.feet.kind == Road.HILL) vista.tread(hero.x + 18, 1);
        fx.puff(hero.x + 10, hero.y + 5, -120, 26, 7, 1.6f, 0.30f, 0.38f, Fx.DUST);
    }

    @Override
    public void vaulted() {
        tune.play(Tune.LAND, 0);
    }

    @Override
    public void drummed(Road.Slab drum) {
        bits.ring((drum.x0 + drum.x1) / 2, drum.y[0] + 4, 210, 0.45f, 0xFFFFE9B0);
        fx.dust(hero.x, hero.y, 0.7f, 0);
        shake = Math.max(shake, 0.4f);
        chainLeft = chain > 0 ? CHAIN_TIME : 0;
        platform.haptic(2);
        tune.play(Tune.DRUM, 0);
    }

    @Override
    public void sprung(Road.Slab bamboo) {
        float x = (bamboo.x0 + bamboo.x1) / 2, y = bamboo.y[0];
        bits.burst(Confetti.PETAL, x, y, 9, 420, 160, 8, vista.season.c[Season.PINE], vista.season.c[Season.EDGE]);
        chainLeft = chain > 0 ? CHAIN_TIME : 0;
        shake = Math.max(shake, 0.25f);
        platform.haptic(2);
        tune.play(Tune.SPRING, 0);
    }

    @Override
    public void lifted() {
        surge(1, -40, 500);
        chainLeft = chain > 0 ? Math.max(chainLeft, 1.6f) : 0;
        tune.play(Tune.GUST, 0);
    }

    @Override
    public void returned() {
        fx.burst(hero.x, hero.y + 50, 10, 300, 16, 0.6f);
    }

    private void surge(float amount, float gustX, float gustY) {
        body.stir = Math.max(body.stir, amount);
        body.robe.gust(gustX, gustY);
        body.lining.gust(gustX * 0.8f, gustY * 0.8f);
    }

    private void shine(float amount, float x, float y) {
        lamp = Math.max(lamp, amount);
        body.soul.lampX = x;
        body.soul.lampY = y;
        body.soul.lampZ = 0.6f;
    }

    private static final float[] CALM = {0.05f, 0.12f, 0.42f, 0.14f, 0.22f, 0.2f, 0.7f, 0.3f, 0.12f, 0.95f, 1, 0.7f, 0.4f, 0.55f, 0.6f, 0.9f, 0.7f, 0.55f};
    private float ghostClock;

    /** 大氅、死气、残影跟着动作走 */
    private void dress(float dt) {
        int s = hero.state;
        boolean flip = s == Runner.FLIP || s == Runner.RISEN, glide = s == Runner.GLIDE, lunge = s == Runner.LUNGE;
        spread = M.approach(spread, flip || glide ? 1 : 0, 7, dt);
        spear = M.approach(spear, s == Runner.DIVE ? 1 : 0, s == Runner.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, glide || s == Runner.RIDE ? 1 : 0, 6, dt);
        float u = s == Runner.FLIP ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() ? 1 : 0, 9, dt);
        float want = Math.max(CALM[s], 0.5f * night);
        body.stir = M.approach(body.stir, want, want > body.stir ? 14 : 2.6f, dt);
        body.floor = road.ground(hero.x, hero.y + 6);
        boolean dash = s == Runner.DASH && hero.t < Runner.DASH_OUT;
        if (lunge || dash) {
            fx.blinkTo(hero.x, hero.y + 66);
            body.shift(hero.vx * dt * 0.62f, hero.vy * dt * 0.62f);
        }
        body.step(hero.rig, Math.min(hero.vx, 1300), hero.grounded ? 0 : M.clamp(hero.vy, -1600, 1400), spread, time, true);
        fx.track(hero.rig, s == Runner.FLIP && hero.t > 0.06f && hero.t < 0.40f ? 0.7f : 0, dt);
        phaseInk = lunge ? 1 : s == Runner.DASH ? hero.t < Runner.DASH_OUT ? 1 : M.smooth(Runner.DASH_OUT + 0.08f, Runner.DASH_OUT, hero.t) : M.approach(phaseInk, 0, 22, dt);
        float faint = hero.guard > 0 && hero.state != Runner.LUNGE && hero.guard < 1.4f && s != Runner.SLASH && s != Runner.DASH && s != Runner.BRAWL ? 0.16f + 0.16f * M.sin(time * 38) : 0;
        float melting = s == Runner.DEAD ? M.smooth(0.5f, 1.9f, hero.t + phaseAge * 0.5f) : 0;
        body.soul.melt = Math.max(Math.max(faint, phaseInk), melting);
        body.gone = Math.max(M.smooth(0.62f, 1, phaseInk), melting);
        if (s == Runner.DIVE) {
            fx.streakTo(hero.x, hero.y + 90);
            fx.rushing(0.8f, hero.vx, hero.vy);
        } else if (s == Runner.SLIDE) {
            if ((ghostClock -= dt) < 0) {
                ghostClock = 0.024f;
                fx.puff(hero.x + 40, hero.y + 6, -260, 90, 10, 1.9f, 0.38f, 0.5f, Fx.DUST);
                bits.emit(Confetti.PETAL, hero.x + 30, hero.y + 6, rng.range(-300, 60), rng.range(120, 380), rng.range(4, 7), 0.6f, rng.next() < 0.5f ? vista.season.c[Season.GRASS] : vista.season.c[Season.EDGE]);
                vista.tread(hero.x, 1);
            }
        } else if (nightLeft > 0) {
            fx.rushing(0.5f, hero.vx, 0);
            if ((ghostClock -= dt) < 0) {
                ghostClock = 0.07f;
                fx.ghost(body, hero.rig, 0xFFB088FF, 0.26f, 0.45f);
            }
        } else if (hero.boost > 130) fx.rushing(M.clamp((hero.boost - 130) / 240, 0, 0.7f), hero.vx, 0);
    }

    // ---------------------------------------------------------------- 镜头

    private float anchor() {
        return Math.max(360, width * 0.27f);
    }

    /** 他底下那片山地有多高；过断口时记着上一片的 */
    private float sole;
    /** 脚下是断口时前景的草丛沉下去，免得悬空长着 */
    private float chasm;

    private void level() {
        boolean solid = false;
        for (int i = 0; i < road.size && !solid; i++) {
            Road.Slab s = road.get(i);
            solid = s.kind == Road.HILL && s.x0 < hero.x + 100 && s.x1 > hero.x + 700;
        }
        chasm = M.approach(chasm, solid ? 0 : 260, 4, 1 / 120f);
        for (int i = 0; i < road.size; i++) {
            Road.Slab s = road.get(i);
            if (s.x0 > hero.x) break;
            if (s.kind == Road.HILL && s.x1 >= hero.x) {
                sole = s.at(hero.x);
                return;
            }
        }
    }

    private void camera(float dt) {
        // 瞬影一窜，人先过去，镜头随后跟上
        camHX += Math.min(hero.vx, hero.pace * 1.02f) * dt;
        camHX = M.approach(camHX, hero.x, hero.state == Runner.LUNGE ? 3 : 6.5f, dt);
        camHX = M.clamp(camHX, hero.x - 330, hero.x + 120);
        if (hero.grounded) footing = hero.y;
        else {
            float g = road.ground(hero.x + 120, hero.y + 20);
            if (g > Road.NONE) footing = M.approach(footing, Math.max(g, footing - 700), 3, dt);
        }
        float low = Math.min(footing, sole), high = footing - low;
        float ahead = road.ground(hero.x + 420, hero.y + 260), ref = ahead > Road.NONE ? M.lerp(footing, M.clamp(ahead, footing - 260, footing + 200), 0.35f) : footing;
        ref -= Math.min(250, high * 0.62f); // 站在高处，底下那层路也得看得见
        float want = Math.max(ref, hero.y - 235 / zoom);
        if (hero.state == Runner.RISEN) want = M.lerp(footing, want, 0.6f);
        if (hero.y < low - 60) want = Math.max(low - 240, hero.y + 40);
        camY = M.approach(camY, want, want < camY ? 5.5f : 4.6f, dt);
        float up = hero.y - low;
        float z = 0.80f - 0.05f * Math.min(1, heat) - 0.10f * M.smooth(120, 520, up) - 0.09f * M.smooth(520, 1100, up) - (loong.here ? 0.05f : troupe.here ? troupe.big ? 0 : -0.09f : 0) - (nightLeft > 0 ? 0.03f : 0);
        if (phase == DYING || phase == OVER) z = 0.98f;
        zoom = M.approach(zoom, z, phase == DYING ? 2.4f : 2.8f, dt);
        roll = M.approach(roll, hero.state == Runner.LUNGE ? -0.010f : hero.state == Runner.DIVE ? 0.012f : 0, 8, dt);
    }

    // ---------------------------------------------------------------- 绘制

    public void render(Gfx g) {
        float w = width, h = 720;
        float ox = anchor() + (hero.x - camHX) * zoom, z = zoom * (1 + 0.035f * punch);
        view.base = 566;
        view.obl = hero.rig.oblX;
        view.camX = hero.x - ox;
        view.camY = camY;
        view.time = worldTime;
        view.clock = time;
        float s = shake * shake * 15;
        view.shakeX = s * M.sin(time * 71) / z;
        view.shakeY = s * M.sin(time * 83 + 1) / z;
        double scroll = vista.origin + camHX;
        float at = months / 300; // 二十五年一季
        vista.look(at);
        int[] c = vista.season.c;
        body.soul.side = 1;
        body.soul.warm = 1 - 0.6f * night;
        body.soul.lamp = Math.max(lamp, 0.34f * night);
        boolean bent = lens.active();
        if (bent) g.openLayer();
        g.save();
        if (Math.abs(roll) > 0.0005f) {
            float cs = M.cos(roll), sn = M.sin(roll), mx = w / 2, my = h * 0.62f;
            g.affine(cs, sn, -sn, cs, mx - cs * mx + sn * my, my - sn * mx - cs * my);
        }
        Mesh m = mesh.begin(g);
        vista.sky(w, h, scroll, camY);
        m.end();
        // 世界层以人脚下为中心缩放
        float oy = view.base, left = ox - ox / z - 30, right = ox + (w - ox) / z + 30, bottom = oy + (h - oy) / z + 10;
        g.save();
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        m.begin(g);
        float floor = Math.min(sole, 40);
        vista.abyss(view, left, right, bottom, floor - 40);
        vista.groves(view, road, left, right);
        vista.ground(view, road, left, right, bottom, false);
        vista.deck(view, left, right, bottom, camY, false);
        vista.ground(view, road, left, right, bottom, true);
        if (loong.here) {
            m.flat = ThingPaint.RIM;
            m.grow = 4;
            loong.draw(m, view, time, night);
            m.flat = 0;
            loong.draw(m, view, time, night);
        }
        paint.draw(m, view, things, left, right, time, night, (int) (at % 4) == 2);
        shades.draw(m, view, troupe, hero, time, night);
        reticle(m);
        m.end();
        labels(g);
        lotus(m.begin(g));
        parade(m);
        shadow(m);
        if (hero.state == Runner.RIDE) ThingPaint.rocket(m, view.sx(hero.x, 0) - 6, view.sy(hero.y, 0) + 22 + 72 * Math.max(0, M.cos(rideLean)), rideLean, time, true);
        m.end();
        fx.behind(g, view, body);
        blades.draw(g, view, false);
        fx.spear(g, view, hero.rig, hero.vx, hero.vy, spear);
        body.groundWisp(g, view, hero.x, hero.y);
        if (night > 0.02f) { // 夜里他身后有一团光，衬出轮廓
            float gx = view.sx(hero.x, 0) - 26, gy = view.sy(hero.y + 72, 0);
            g.glow(gx, gy, 250, M.alpha(0x90B48CFF, night), false);
            g.glow(gx, gy, 130, M.alpha(0xC8F0E0FF, night), false);
        }
        body.draw(g, view, hero.rig);
        if (shell) cocoon(g);
        blades.draw(g, view, true);
        mask(g);
        fx.front(g, view);
        m.begin(g);
        bits.draw(m, view);
        vista.deck(view, left, right, bottom, camY, true);
        vista.sea(view, left, right, bottom, floor - 250);
        m.end();
        bits.words(g, view);
        g.restore();
        m.begin(g);
        vista.motes(w, h, scroll, at, camY);
        vista.fore(w, h, scroll, (camY - sole) * 0.9f + chasm);
        m.end();
        fx.screen(g, view, w, h);
        g.restore();
        if (bent) {
            float fx0 = ox, fy0 = oy + (view.sy(hero.y + 70, 0) - oy) * z;
            g.closeLayer(0, Shaders.LENS, lens.params(1, fx0, fy0, ox + (view.sx(lens.waveX(), 0) - ox) * z, oy + (view.sy(lens.waveY(), 0) - oy) * z, z), null);
        }
        panel.draw(g, mesh, w, h, safeLeft, safeRight, c, night, time);
    }

    /** 准星：四个角往里收，够近了合成一圈——这时候斩最划算 */
    private void reticle(Mesh m) {
        if (target == null || target.kind == Thing.FOE || mark < 0.05f || phase != PLAY || hero.state == Runner.LUNGE) return;
        float x = view.sx(target.x, 0), y = view.sy(target.y, 0), d = target.x - hero.x;
        boolean hot = near(target);
        float r = hot ? 56 : 60 + 60 * M.smooth(205, reach(), d);
        int c = M.alpha(0xFF5A22D0, mark), white = M.alpha(0xF0FFFFFF, mark);
        for (int i = 0; i < 4; i++) {
            float a = i * M.PI / 2 + M.PI / 4 + (hot ? 0 : time * 0.9f), half = hot ? 0.74f : 0.42f;
            m.arc(x, y, r, hot ? 15 : 13, a - half - 0.05f, a + half + 0.05f, true, white);
            m.arc(x, y, r, hot ? 9 : 7, a - half, a + half, true, c);
        }
    }

    /** 寿礼和墓碑上的字 */
    private void labels(Gfx g) {
        for (Thing o : things.all) {
            if (!o.live) continue;
            if (o.kind == Thing.GIFT) {
                float x = view.sx(o.x, 0), y = view.sy(o.y, 0);
                g.text(Gift.SIGN[o.note], x, y + 17, 48, 0xFFFFE9A8, Gfx.CENTER);
                int plate = night > 0.5f ? 0xC0201048 : 0xD0FFFDF4;
                float half = Gift.WHAT[o.note].length() * 13 + 14;
                g.rect(x + 66, y - 20, x + 66 + half * 2, y + 20, plate);
                g.text(Gift.WHAT[o.note], x + 66 + half, y + 9, 25, night > 0.5f ? 0xFFFFE9C0 : 0xFF3A1C44, Gfx.CENTER);
            } else if (o.kind == Thing.TOMB) {
                float x = view.sx(o.x, 0), y = view.sy(o.y, 0);
                g.text("享年", x, y - 12, 17, 0xFF4A5268, Gfx.CENTER);
                panel.number(g, o.note, x, y + 17, 28, 0xFF2E3448, Gfx.CENTER);
            }
        }
    }

    private void shadow(Mesh m) {
        float ground = road.ground(hero.x, hero.y + 4);
        if (ground <= Road.NONE || hero.y - ground > 800) return;
        float k = 1 - M.clamp((hero.y - ground) / 420, 0, 0.75f);
        m.haze(view.sx(hero.x, 0) - 6, view.sy(ground, 0) + 3, 66 * k, 10 * k, M.alpha(0x90100A28, k));
    }

    /** 墨莲：八瓣一层层翻开 */
    private void lotus(Mesh m) {
        if (lotusAge > 0.62f) return;
        float u = lotusAge / 0.62f, e = 1 - (1 - u) * (1 - u) * (1 - u), x = view.sx(lotusX, 0), y = view.sy(lotusY, 0) - 10;
        for (int ring = 0; ring < 3; ring++) {
            int n = 9 - ring * 2;
            float r = lotusR * e * (1 - ring * 0.27f), wide = 0.30f + 0.06f * ring;
            for (int i = 0; i < n; i++) {
                float a = M.PI + (i + 0.5f) / n * M.PI, cs = M.cos(a), sn = M.sin(a) * 0.8f;
                float px = x + cs * r, py = y + sn * r, side = r * wide;
                int root = M.alpha(0xFF1A0E30, 1 - u * u), tip = M.alpha(ring == 1 ? 0xFFB07CFF : 0xFF6A32D8, (1 - u) * 0.9f);
                float nx = -sn, ny = cs;
                m.quad(x, y, x + cs * r * 0.55f + nx * side, y + sn * r * 0.55f + ny * side, px, py, x + cs * r * 0.55f - nx * side, y + sn * r * 0.55f - ny * side, root, tip, tip, tip);
            }
        }
    }

    /** 百鬼夜行：一串提着灯的小鬼跟在后头 */
    private void parade(Mesh m) {
        if (night < 0.05f) return;
        for (int i = 0; i < 7; i++) {
            float back = 105 + i * 74 + 900 * (1 - night), wx = hero.x - back, g = road.top(wx);
            float hop = Math.abs(M.sin(time * 7 - i * 0.9f)), wy = (g > Road.NONE ? g : footing) + 30 * hop + 10 + (hero.y - footing) * M.smooth(500, 60, back) * 0.6f;
            float x = view.sx(wx, 0), y = view.sy(wy, 0), k = 0.8f + 0.25f * M.hash(i * 3 + 1);
            int hue = i % 4 == 0 ? 0xFFE8DCFF : i % 4 == 1 ? 0xFFB8F0E0 : i % 4 == 2 ? 0xFFFFD0DC : 0xFFC8DCFF;
            m.push();
            m.at(x, y, 0.10f * M.sin(time * 7 - i), k, k * (0.92f + 0.12f * hop));
            m.fade = night;
            m.haze(0, -24, 52, 52, 0x50C8A0FF);
            m.strip();
            for (int j = 0; j <= 8; j++) { // 一块布罩着，底边飘
                float q = j / 4f - 1;
                m.pair(q * 17, -26 - 17 * (float) Math.sqrt(Math.max(0, 1 - q * q)), hue, q * 23 - 5, -2 + 5 * M.sin(time * 12 + j * 1.6f + i), M.mix(hue, 0xFF8A6AD8, 0.5f));
            }
            m.oval(-1, -27, 3.4f, 5, 0xFF2A1850, 0xFF2A1850);
            m.oval(9, -27, 3.4f, 5, 0xFF2A1850, 0xFF2A1850);
            m.oval(4, -17, 3, 2 + 2 * hop, 0xFF6A3A90, 0xFF6A3A90);
            m.line(17, -20, 34, -34, 2.6f, 0xFFC8A070);
            m.haze(35, -20, 30, 30, 0x90FFB84A);
            m.oval(35, -21, 9, 11, 0xFFFFE48A, 0xFFFF9A3A);
            m.fade = 1;
            m.pop();
        }
    }

    /** 厚茧：一层薄薄的壳 */
    private void cocoon(Gfx g) {
        float x = view.sx(hero.x, 0), y = view.sy(hero.y + 62, 0), k = 0.75f + 0.25f * M.sin(time * 3);
        Mesh m = mesh.begin(g);
        m.push();
        m.at(x - 6, y, 0, 0.86f, 1.12f);
        m.arc(0, 0, 82, 5, 0, M.TAU, false, M.alpha(0xC0B890FF, k));
        for (int i = 0; i < 3; i++) m.arc(0, 0, 82, 8, time * 1.6f + i * 2.1f, time * 1.6f + i * 2.1f + 0.9f, true, 0xE0FFFFFF);
        m.pop();
        m.end();
    }

    private final float[] mxy = new float[8], muv = new float[8];
    private final int[] mcol = {-1, -1, -1, -1};
    private static final short[] QUAD = {0, 1, 2, 2, 1, 3};

    /** 鬼面从披风里扑出去 */
    private void mask(Gfx g) {
        if (maskAge >= 0.44f || maskAge < 0) return;
        float u = M.clamp(maskAge / 0.34f, 0, 1), e = u * u * (3 - 2 * u);
        float tx = prey != null ? prey.x : maskX, ty = prey != null ? prey.y : maskY;
        float x = view.sx(M.lerp(maskX, tx, e), 0), y = view.sy(M.lerp(maskY, ty, e) + 90 * M.sin(M.PI * u), 0), r = 34 + 60 * u;
        Tex t = as.face;
        for (int i = 0; i < 4; i++) {
            float a = (i & 1) == 0 ? -1 : 1, b = i < 2 ? -1 : 1;
            mxy[i * 2] = x + a * r;
            mxy[i * 2 + 1] = y + b * r * t.h / t.w;
            muv[i * 2] = a < 0 ? 0 : t.w;
            muv[i * 2 + 1] = b < 0 ? 0 : t.h;
        }
        g.glow(x, y, r * 1.7f, 0x808A40F0, false);
        g.tris(t, mxy, muv, mcol, 4, QUAD, 6, 0, false);
    }

    // ---------------------------------------------------------------- 给外头看的

    public int state() {
        return phase;
    }

    /** 测试用：直接从几岁开始 */
    public void begin(int years, int only, boolean bot) {
        learned = true;
        start();
        months = years * 12;
        decade = years >= 100 ? 10 + (years - 100) / 50 : years >= 10 ? years / 10 : years >= 1 ? 0 : -1;
        nextLoong = Math.max(16, years + 12);
        lived = years * 2.4f;
        fate.only = only;
        auto = bot;
    }

    /** 一直待在哪一处地界（看画面用） */
    public void dwell(int region) {
        fate.onlyRegion = region;
    }

    public void autopilot(boolean on) {
        auto = on;
        hero.holding = hero.crouching = false;
    }

    public void summon() {
        loong.arrive(things, camHX);
    }

    /** 立刻请戏班上场（看画面、测试用）；cast 见 {@link Troupe#cast} */
    public void challenge(int cast) {
        troupe.arrive(cast, hero);
        drill = -1;
    }

    /** 天地一共往回挪了多远（测试用） */
    double vista0() {
        return vista.origin;
    }

    /** 不来舞龙和大将（测试用） */
    void nextLoongOff() {
        nextLoong = 1 << 20;
    }

    public void doom() {
        souls = 1;
        wounded("公鸡打鸣");
    }

    public void darken() {
        bite = 1;
        nightfall();
    }

    public void grant(int k) {
        for (int i = 0; i < 3; i++) fate.gifts[i] = (k + i) % Gift.COUNT;
    }
}
