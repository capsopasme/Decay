package io.github.capsopasme.decay.game;

/**
 * 《掠影》：一道影子贴着天地飞奔。跳过去、滑过去、看准抬手闪过去；路上捡到什么就用什么，碰上庞然大物就边跑边打。
 * 这里只管规矩和次序：地形在 {@link Course}，风景在 {@link Scape}，敌人在 {@link Mob} 和 {@link Titan}，坐骑在 {@link Ride}，技能在 {@link Knack}。
 */
public final class Skim implements Runner.Events, Course.Host, Mob.Host {
    public interface Platform {
        /** 1 轻 2 中 3 重 */
        void haptic(int strength);

        /** 存下来的数；没有就是 0 */
        int load(String key);

        void save(String key, int value);

        /** 确认退出游戏 */
        default void exit() {
        }

        /** 帧率设置变更 */
        default void onFpsChanged(int fps) {
        }
    }

    private static final float STEP = Verlet.H;
    static final int TITLE = 0, PLAY = 1, DYING = 2, OVER = 3, SELECT = 4, WON = 5, DUEL = 6;

    private final Platform platform;
    final Rng rng;
    final Road road = new Road();
    final Course course;
    final Runner hero;
    final Peril[] perils = new Peril[120];
    final Loot[] loots = new Loot[190];
    final Mob[] mobs = new Mob[4];
    /** 倒下的首领：它的样子归这里演完 */
    final Wreck wreck = new Wreck(this);
    private final Titan[] titans;
    /** 眼下（或者下一个）是哪个头目 */
    Titan titan;
    final Ride ride;
    final Soar soar;
    private final Strata strata;
    final Decor decor;
    final Lords lords;
    final Knack knack;
    final Wonders wonders;
    final Flair flair;
    final Arms arms;
    final Assets as;
    final Arts arts;
    private final Eclipse eclipse;
    final HeroBody body;
    final Fx fx;
    final Blades blades;
    final Motes motes = new Motes();
    final Mesh mesh = new Mesh();
    final Form form;
    /** 精英和头目的拆件 */
    final Puppet puppet;
    final Scape scape;
    final Lens lens = new Lens();
    final Cine cine = new Cine();
    final View view = new View();
    final Gear gear;
    private final Hud hud;
    final Pilot pilot;
    public final Tune tune = new Tune();

    int phase = TITLE;
    float phaseAge;
    boolean paused;
    boolean settingsOpen, exitConfirm;
    int volLevel = 2;
    boolean hapticOn = true;
    int fpsTarget = 90;
    boolean hintsOn = true;
    boolean showFps;
    int kidDiff = 1, goreDiff = 1;
    volatile float measuredFps;
    /** 开局几条命、最多攒到几条 */
    static final int START = 3, HEARTS = 5;
    /** 攒这么多光屑换一条命 */
    static final int GLINTS_A_HEART = 90;
    int hearts = START, glinted;
    final Ward ward;
    final Darts darts;
    final Arcana arcana;
    private final Works works;
    boolean shell;
    float shellAge;
    /** 跑了多远（像素）、一路攒的分、最好的一回 */
    double run;
    float bonus;
    int best, slain, felled;
    boolean record;
    float lived;
    /** 光屑连着捡：越捡音越高 */
    int streak;
    /** 跑到第几重了；一下没挨地连过了几道坎、最多连过几道 */
    int tier, chain, longest, cleared;
    private float streakLeft;
    private float heartGap, treatX, rideX0, skillX0, dartX, flightX;
    private int treats;
    private int openKind;
    /** 跨局/局内伪随机洗牌袋：确保每次游玩尽量体验不同的场景、BOSS、精英与各类道具 */
    private final Deck biomeDeck = new Deck(Biome.COUNT, "bag_biome");
    private final Deck titanDeck = new Deck(Titan.KINDS, "bag_titan");
    private final Deck eliteDeck = new Deck(Mob.KINDS - Mob.WARDEN, "bag_elite");
    private final Deck mobDeck = new Deck(3, null);
    private final Deck flightDeck = new Deck(Loot.FLIGHTS, "bag_flight");
    private final Deck rideDeck = new Deck(Loot.RIDES, "bag_ride");
    private final Deck skillDeck = new Deck(Loot.SKILLS, "bag_skill");
    private final Deck dartDeck = new Deck(Loot.DARTS, "bag_dart");
    private final Deck utilDeck = new Deck(3, "bag_util");
    private final Deck openDeck = new Deck(4, "bag_open");

    /** 只算逻辑，不管披风和烟（测试用） */
    boolean bare;
    /** 自己跑 */
    public boolean auto = true;
    private boolean learned;

    // 镜头
    float width = 1600, safeLeft, safeRight;
    float camHX, camY, zoom = 0.8f, footing, sole;
    /** 镜湖的水面（世界高度）：路沉下去，水也跟着退下去 */
    private float tide = Scape.WATER;
    private float shake, punch, roll, chasm;
    private float acc, hitStop, slow, slowLeft, flow = 1;
    float time, worldTime;
    private float spread, spear, lamp, ghostClock, grazeRest;
    private float dwell;
    int stayBiome = -1;

    /** 一根手指。键以外的地方都能划，不分左右 */
    private static final class Finger {
        int id = -1;
        /** 起划的地方：手指停着它会慢慢跟过来，所以慢慢挪不算划 */
        float x0, y0, x, y;
        /** 多久没挪了 */
        float idle;
        /** 是从普攻键上起的手；正往下按着（滑铲）；往上划过、还提着（滑翔）；这一下往上已经算过数了 */
        boolean attack, down, up, spent;
    }

    private final Finger[] fingers = {new Finger(), new Finger(), new Finger(), new Finger()};

    public Skim(Platform platform, long seed, Assets assets, Assets.Loader loader) {
        this.platform = platform;
        this.loader = loader;
        kidShot = loader.load("k_shot");
        goreShot = loader.load("g_shot0");
        as = assets;
        rng = new Rng(seed);
        course = new Course(road, this, seed + 2);
        hero = new Runner(road, this);
        for (int i = 0; i < perils.length; i++) perils[i] = new Peril();
        for (int i = 0; i < loots.length; i++) loots[i] = new Loot();
        for (int i = 0; i < mobs.length; i++) mobs[i] = new Mob(road, this, rng);
        body = new HeroBody(assets);
        fx = new Fx(assets);
        arts = new Arts(assets);
        eclipse = new Eclipse(assets);
        blades = new Blades(assets);
        form = new Form(assets.noise);
        puppet = new Puppet(loader);
        scape = new Scape(assets, loader);
        titans = new Titan[]{new Moth(this), new Wyrm(this), new Colossus(this), new Scarab(this), new Bell(this), new Puppeteer(this), new Airship(this), new Scribe(this), new Grub(this), new Fiend(this)};
        titan = titans[0];
        ride = new Ride(this);
        decor = new Decor(this, loader);
        lords = new Lords(this);
        soar = new Soar(this, loader);
        strata = new Strata(this, decor);
        knack = new Knack(this);
        ward = new Ward(this);
        darts = new Darts(this);
        arcana = new Arcana(this);
        works = new Works(this);
        wonders = new Wonders(this);
        flair = new Flair(this);
        arms = new Arms(this, seed + 5);
        gear = new Gear(this);
        ride.silk = gear;
        hud = new Hud(this);
        pilot = new Pilot(this);
        best = platform.load("best");
        learned = platform.load("learned") > 0;
        int rawVol = platform.load("vol_set");
        volLevel = rawVol == 0 ? (platform.load("mute") > 0 ? 0 : 2) : Math.max(0, Math.min(2, rawVol - 1));
        tune.setGain(volLevel == 0 ? 0f : volLevel == 1 ? 0.45f : 1f);
        hapticOn = platform.load("haptic_off") == 0;
        int rawFps = platform.load("fps_target");
        fpsTarget = (rawFps == 60 || rawFps == 90 || rawFps == 120) ? rawFps : 90;
        hintsOn = platform.load("hints_off") == 0;
        showFps = platform.load("show_fps") > 0;
        int rk = platform.load("diff_kid_v"), rg = platform.load("diff_gore_v");
        kidDiff = rk == 0 ? 1 : Math.max(0, Math.min(2, rk - 1));
        goreDiff = rg == 0 ? 1 : Math.max(0, Math.min(2, rg - 1));
        biomeDeck.load(platform);
        titanDeck.load(platform);
        eliteDeck.load(platform);
        flightDeck.load(platform);
        rideDeck.load(platform);
        skillDeck.load(platform);
        dartDeck.load(platform);
        utilDeck.load(platform);
        openDeck.load(platform);
        deal(false);
    }

    public boolean isPaused() {
        return paused;
    }

    public int savedFps() {
        return fpsTarget;
    }

    public void overrideFps(int fps) {
        if (fps == 60 || fps == 90 || fps == 120) fpsTarget = fps;
    }

    public void reportFps(float fps) {
        measuredFps = fps;
    }

    void applyVol(int lv) {
        volLevel = Math.max(0, Math.min(2, lv));
        platform.save("vol_set", volLevel + 1);
        platform.save("mute", volLevel == 0 ? 1 : 0);
        tune.setGain(volLevel == 0 ? 0f : volLevel == 1 ? 0.45f : 1f);
    }

    void setHaptic(boolean on) {
        hapticOn = on;
        platform.save("haptic_off", on ? 0 : 1);
    }

    void setFpsTarget(int fps) {
        if (fps != 60 && fps != 90 && fps != 120) return;
        fpsTarget = fps;
        platform.save("fps_target", fps);
        platform.onFpsChanged(fps);
    }

    void setHints(boolean on) {
        hintsOn = on;
        platform.save("hints_off", on ? 0 : 1);
        hud.setHints(on);
    }

    void setShowFps(boolean on) {
        showFps = on;
        platform.save("show_fps", on ? 1 : 0);
    }

    void setBossDiff(int which, int diff) {
        int d = Math.max(0, Math.min(2, diff));
        if (which == KID) {
            kidDiff = d;
            platform.save("diff_kid_v", d + 1);
        } else if (which == GORE) {
            goreDiff = d;
            platform.save("diff_gore_v", d + 1);
        }
    }

    int bossDiff(int which) {
        return which == KID ? kidDiff : goreDiff;
    }

    /** 建议刷新率：暂停时 0（静止休眠），弹窗/标题/选关/结算 60Hz，实战按设置帧率 */
    public int wantFps(int playFps) {
        if (paused) return 0;
        if (settingsOpen || exitConfirm || phase == TITLE || phase == SELECT || phase == OVER || phase == WON) return 60;
        if (phase == DUEL && duel != null && duel.act == Bout.RESULT) return 60;
        return fpsTarget;
    }

    public void resize(float w, float left, float right) {
        width = w;
        safeLeft = left;
        safeRight = right;
        if (duel != null) duel.resize(w, left, right);
    }

    // ---------------------------------------------------------------- 一局

    private void deal(boolean real) {
        road.clear();
        for (Peril p : perils) p.live = false;
        for (Loot o : loots) o.live = false;
        for (Mob m : mobs) m.live = false;
        for (int i = 0; i < cueWhat.length; i++) cueWhat[i] = -1;
        for (Titan b : titans) b.clear();
        ride.clear();
        soar.clear();
        knack.clear();
        wonders.clear();
        flair.clear();
        arms.clear();
        motes.clear();
        fx.clear();
        blades.clear();
        lens.clear();
        cine.clear();
        hearts = START;
        glinted = 0;
        ward.clear();
        darts.clear();
        arcana.clear();
        sinceUp = 9;
        shell = false;
        run = 0;
        bonus = lived = 0;
        slain = felled = streak = 0;
        chain = longest = cleared = 0;
        tier = course.tier = bossMode ? 0 : Ordeal.tier(head);
        wreck.clear();
        lords.clear();
        record = false;
        treats = elites = 0;
        treatX = rideX0 = skillX0 = heartGap = dartX = flightX = 0;
        hero.pace = course.v = speed(head, bossMode);
        gale = galeAt(course.v);
        course.heat = Math.min(1.4f, head / 170);
        head = 0;
        course.eliteIn = 34;
        course.bossIn = 62;
        course.noFoes = !real || bossMode;
        course.arena = bossMode;
        course.begin(-900);
        course.extend(3200);
        hero.begin(-300, 60);
        scape.origin = 40000 * rng.next();
        if (stayBiome >= 0) {
            scape.settle(stayBiome);
        } else if (real) {
            boolean saveBag = !bare && !bossMode;
            int startPlace = biomeDeck.draw(rng, platform, saveBag);
            scape.settle(startPlace);
            openKind = openDeck.draw(rng, platform, saveBag);
        } else {
            scape.settle(biomeDeck.peek(rng));
        }
        dwell = 0;
        if (!bare) body.reset(hero.rig);
        body.gone = 0;
        body.soul.melt = 0;
        camHX = hero.x;
        camY = footing = sole = hero.y;
        tide = Scape.WATER;
        zoom = 0.94f;
        flow = 1;
        slowLeft = hitStop = shake = punch = chasm = liftHold = 0;
        scape.grey = scape.flash = 0;
        auto = !real;
        hero.holding = hero.crouching = false;
        arriving = introIn = -1;
        wasThere = false;
    }

    /** 测试用：假装已经跑了这么久 */
    private float head;

    static final float TOP = 1380;
    private static final float[] GALE = {850, 1000, 1150, 1300};
    private int gale;

    /**
     * 越跑越快：开头一分多钟提得猛，往后也一直匀着往上加，七分钟上下到顶，是起步的两倍多。
     * 首领战练的是招，不是脚力，到老早那个速度就不再加了。
     */
    static float speed(float sec, boolean boss) {
        float v = 640 + 330 * (1 - (float) Math.exp(-sec / 80)) + 1.1f * sec;
        return Math.min(boss ? 980 : TOP, v);
    }

    private static int galeAt(float v) {
        int n = 0;
        while (n < GALE.length && v >= GALE[n]) n++;
        return n;
    }

    /** 跑得有多快：0 是还没起风，1 是到顶了 */
    float rush() {
        return M.smooth(850, TOP, course.v);
    }

    public void start() {
        bossMode = false;
        deal(true);
        go(PLAY);
        hud.knowsWard = platform.load("warded") > 0;
        hud.begin(learned);
        hud.place(Biome.NAMES[scape.here]);
        tune.play(Cue.START, 0);
        haptic(2);
    }

    private void go(int p) {
        phase = p;
        phaseAge = 0;
    }

    int metres() {
        return (int) (run / 52);
    }

    int score() {
        return metres() + (int) bonus;
    }

    boolean boss() {
        return titan.live && titan.fighting();
    }

    private void die() {
        if (phase != PLAY) return;
        if (auto && bare) {
            deaths++;
            hearts = START;
            return;
        }
        hero.die();
        go(DYING);
        slow(0.22f, 0.9f);
        shake = 1;
        lens.split(10);
        haptic(3);
        tune.play(Cue.DEATH, 0);
        int s = score();
        record = s > best;
        if (auto) return;
        if (record) {
            best = s;
            platform.save("best", best);
        }
        if (!learned) {
            learned = true;
            platform.save("learned", 1);
        }
    }

    void learnedWard() {
        platform.save("warded", 1);
    }

    // ---------------------------------------------------------------- 输入（逻辑坐标，高 720）

    float pauseX() {
        return width - safeRight - 54;
    }

    public void down(int id, float x, float y) {
        if (exitConfirm) {
            int hit = hud.exitHit(x, y);
            if (hit == Hud.EXIT_CONFIRM) {
                platform.exit();
            } else if (hit == Hud.EXIT_CANCEL) {
                exitConfirm = false;
                tune.play(Cue.UI, 0);
            }
            return;
        }
        if (settingsOpen) {
            hud.handleSettingsTap(x, y);
            return;
        }
        if (paused) {
            int hit = hud.pauseHit(x, y);
            if (hit == Hud.PAUSE_RESUME) {
                paused = false;
                tune.play(Cue.UI, 0);
            } else if (hit == Hud.PAUSE_RESTART) {
                paused = false;
                tune.play(Cue.UI, 1);
                if (phase == DUEL) startBout(duel instanceof Duel ? KID : GORE);
                else if (bossMode) startBoss(pick);
                else start();
            } else if (hit == Hud.PAUSE_SETTINGS) {
                settingsOpen = true;
                tune.play(Cue.UI, 0);
            } else if (hit == Hud.PAUSE_LEAVE) {
                paused = false;
                tune.play(Cue.UI, 0);
                if (phase == DUEL) leaveBout();
                else if (bossMode) select();
                else home();
            }
            return;
        }
        if (phase == DUEL) {
            duel.down(id, x, y);
            return;
        }
        if (menu() || phase == OVER || phase == WON) {
            choose(x, y);
            return;
        }
        if (phase == DYING) return;
        if (y < 110 && Math.abs(x - pauseX()) < 60) {
            paused = true;
            cancel();
            return;
        }
        int key = hud.keyAt(x, y);
        if (key == Hud.ULT) {
            knack.eclipse();
            return;
        }
        if (key > Hud.ATTACK) {
            knack.use(Hud.slotOf(key));
            return;
        }
        for (Finger f : fingers) {
            if (f.id >= 0) continue;
            f.id = id;
            f.x0 = f.x = x;
            f.y0 = f.y = y;
            f.idle = 0;
            f.down = f.up = f.spent = false;
            f.attack = key == Hud.ATTACK;
            if (f.attack) arms.hold();
            return;
        }
    }

    /** 往哪边划多远才算数：上下都要灵；从普攻键上起的手得划得实在些 */
    private static final float DOWN = 26, UP = 30, FIRM = 1.7f;
    /** 划上去之后这么久之内当作一直提着：快快一弹也能跳满 */
    private static final float HOP = 0.27f;
    private float liftHold;

    public void move(int id, float x, float y) {
        if (phase == DUEL) {
            duel.move(id, x, y);
            return;
        }
        for (Finger f : fingers) {
            if (f.id != id) continue;
            if (M.hypot(x - f.x, y - f.y) > 2.5f) f.idle = 0;
            if (soar.kind == Loot.DRAGON && !f.attack) { // 龙头跟着手指走
                soar.drag(y - f.y);
                f.x = f.x0 = x;
                f.y = f.y0 = y;
                return;
            }
            if (soar.kind == Loot.BRUSH && !f.attack) { // 走笔：手指在哪儿就是哪儿，不算划
                f.x = f.x0 = x;
                f.y = f.y0 = y;
                return;
            }
            f.x = x;
            f.y = y;
            float dx = x - f.x0, dy = y - f.y0, ax = Math.abs(dx), ay = Math.abs(dy), k = f.attack ? FIRM : 1;
            if (dy > DOWN * k && ay > ax * 0.8f) { // 往下：滑铲、坠地，按着不放一直滑
                if (!f.down) pressDown();
                f.down = true;
                f.up = f.spent = false;
                liftHold = 0;
                hero.crouching = true;
            } else if (dy < -UP * k && ay > ax * 0.8f) { // 往上：起跳；半空再划一次就翻
                if (!f.spent) pressJump(); // 一口气长长地划上去只算一次
                f.down = false;
                f.up = f.spent = true;
            } else {
                if (f.spent && dy < 0) { // 还在往上走：起点跟着，免得算成第二次
                    f.x0 = x;
                    f.y0 = y;
                }
                return;
            }
            f.x0 = x; // 同一根手指不用抬，接着还能划
            f.y0 = y;
            return;
        }
    }

    public void up(int id) {
        if (phase == DUEL) {
            duel.up(id);
            return;
        }
        for (Finger f : fingers) if (f.id == id) {
            if (f.attack) arms.release();
            f.id = -1;
        }
        fingersOut();
    }

    private void fingers(float dt) {
        for (Finger f : fingers) if (f.id >= 0) {
            f.idle += dt;
            f.x0 = M.approach(f.x0, f.x, 5, dt);
            f.y0 = M.approach(f.y0, f.y, 5, dt);
        }
        liftHold -= dt;
        sinceUp += dt;
        if (!auto) fingersOut();
    }

    private void fingersOut() {
        if (auto) return;
        hero.crouching = false;
        boolean hold = liftHold > 0;
        for (Finger f : fingers) {
            if (f.id < 0) continue;
            hero.crouching |= f.down;
            hold |= f.up;
        }
        hero.holding = hold;
    }

    /** 有手指按在空处（云鲲：按着就是往下潜） */
    boolean touching() {
        for (Finger f : fingers) if (f.id >= 0 && !f.attack) return true;
        return false;
    }

    /** 按在空处的那根手指指着天地间多高（走笔）；没按着是 Road.NONE */
    float fingerAt() {
        for (Finger f : fingers) if (f.id >= 0 && !f.attack) return camY - (f.y - 566) / zoom;
        return Road.NONE;
    }

    public void cancel() {
        if (phase == DUEL) duel.cancel();
        for (Finger f : fingers) f.id = -1;
        arms.release();
        liftHold = 0;
        hero.holding = hero.crouching = false;
    }

    /** 这根手指停够久了（或者往回走了），下一次往上划才算新的一次 */
    private static final float REARM = 0.10f;

    private void rearm() {
        for (Finger f : fingers) if (f.id >= 0 && f.spent && (f.idle > REARM || f.y - f.y0 > 12)) {
            f.spent = false; // 手指还按着，滑翔照旧
            f.x0 = f.x;
            f.y0 = f.y;
        }
    }

    /** 切到后台：停在原处 */
    public void sleep() {
        cancel();
        if (phase == PLAY && !auto || phase == DUEL && duel.act < Bout.END) paused = true;
    }

    /** 返回键；真的该退出时返回 false（标题页会先弹出二次确认） */
    public boolean back() {
        if (exitConfirm) {
            exitConfirm = false;
            tune.play(Cue.UI, 0);
            return true;
        }
        if (settingsOpen) {
            settingsOpen = false;
            tune.play(Cue.UI, 0);
            return true;
        }
        if (phase == DUEL) {
            if (duel.act == Bout.RESULT) {
                paused = false;
                leaveBout();
            } else if (paused) {
                paused = false;
                tune.play(Cue.UI, 0);
            } else {
                paused = true;
                duel.cancel();
                tune.play(Cue.UI, 0);
            }
            return true;
        }
        if (phase == PLAY) {
            if (paused) {
                paused = false;
                tune.play(Cue.UI, 0);
            } else {
                paused = true;
                cancel();
                tune.play(Cue.UI, 0);
            }
            return true;
        }
        if (phase == OVER || phase == DYING || phase == WON) {
            if (bossMode) select();
            else home();
            return true;
        }
        if (phase == SELECT) {
            go(TITLE);
            tune.play(Cue.UI, 0);
            return true;
        }
        if (phase == TITLE) {
            exitConfirm = true;
            tune.play(Cue.UI, 0);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- 终极一战

    static final int KID = 40, GORE = 41;
    /** 头一回进去才搭（图多）；两场只留眼下这一场的，省得占两份显存 */
    Bout duel;
    private Shelf shelf;
    private Assets.Loader loader;
    /** 登场的特写：选敌页上的小像也用它 */
    final Tex kidShot, goreShot;

    void startBout(int which) {
        boolean kid = which == KID;
        if (duel == null || kid != duel instanceof Duel) {
            if (shelf != null) shelf.clear();
            shelf = new Shelf(loader, kid ? Shelf.KID : Shelf.GORE);
            duel = kid ? new Duel(this, shelf, rng.below(1 << 20)) : new Feud(this, shelf, rng.below(1 << 20));
        }
        duel.resize(width, safeLeft, safeRight);
        duel.begin();
        paused = false;
        settingsOpen = false;
        exitConfirm = false;
        go(DUEL);
        tune.play(Cue.START, 0);
        haptic(2);
    }

    void leaveBout() {
        tune.play(Cue.UI, 0);
        if (duel != null && duel.world.side < 0) duel.about();
        body.soul.side = 1;
        select();
    }

    /** 记下这回的用时。@return 是不是新纪录 */
    boolean boutTime(int which, int ticks) {
        return boutTime(which, bossDiff(which), ticks);
    }

    boolean boutTime(int which, int diff, int ticks) {
        int was = bestTime(which, diff);
        if (was != 0 && ticks >= was) return false;
        platform.save(saveKey(which, diff), ticks);
        return true;
    }

    /** 来过几回（含这一回） */
    int visits(String key) {
        int n = platform.load(key) + 1;
        platform.save(key, n);
        return n;
    }

    Eclipse eclipse() {
        return eclipse;
    }

    void haptic(int strength) {
        if (hapticOn) platform.haptic(strength);
    }

    private void home() {
        bossMode = false;
        stayBiome = -1;
        deal(false);
        go(TITLE);
    }

    /** 标题、选头目的时候：背后是自己在跑的画面 */
    boolean menu() {
        return phase == TITLE || phase == SELECT;
    }

    /** 回到选头目那一页 */
    private void select() {
        bossMode = false;
        stayBiome = -1;
        deal(false);
        go(SELECT);
    }

    /** 标题、选头目、结算上点了一下 */
    private void choose(float x, float y) {
        if (phaseAge < (phase == OVER || phase == WON ? 0.7f : 0.25f)) return;
        int b = hud.buttonAt(x, y);
        if (phase == TITLE) {
            if (b == Menu.RUN_MODE) {
                tune.play(Cue.UI, 1);
                bossMode = false;
                stayBiome = -1;
                start();
            } else if (b == Menu.BOSS_MODE) {
                tune.play(Cue.UI, 1);
                go(SELECT);
            } else if (b == Menu.SETTINGS) {
                tune.play(Cue.UI, 0);
                settingsOpen = true;
            } else if (b == Menu.EXIT) {
                tune.play(Cue.UI, 0);
                exitConfirm = true;
            }
        } else if (phase == SELECT) {
            if (b >= Menu.DIFF_GORE && b < Menu.DIFF_GORE + 3) {
                setBossDiff(GORE, b - Menu.DIFF_GORE);
                tune.play(Cue.UI, 0);
                haptic(1);
            } else if (b >= Menu.DIFF_KID && b < Menu.DIFF_KID + 3) {
                setBossDiff(KID, b - Menu.DIFF_KID);
                tune.play(Cue.UI, 0);
                haptic(1);
            } else if (b == Menu.BACK) {
                tune.play(Cue.UI, 0);
                go(TITLE);
            } else if (b == Menu.CARD + Menu.CHILD) startBout(KID);
            else if (b == Menu.CARD + Menu.ELDER) startBout(GORE);
            else if (b >= Menu.CARD) startBoss(b - Menu.CARD);
        } else if (bossMode) { // 首领模式的结算
            if (b == Menu.AGAIN) startBoss(pick);
            else if (b == Menu.BACK) {
                tune.play(Cue.UI, 0);
                select();
            }
        } else if (b == Menu.BACK) {
            tune.play(Cue.UI, 0);
            home();
        } else start(); // 跑酷：点哪儿都再跑一回
    }

    // ---------------------------------------------------------------- 首领模式

    /** 单挑十位里的哪一位，或者 RUSH：十位连着打 */
    static final int RUSH = Titan.KINDS;
    /** 每位头目配的天地：月蛾在荧林的夜里，骸在霜境，天环在镜海的黄昏，甲皇在赤砂遗都，熔钟在熔炉深渊，偶师在黄昏的水车镇，渡雷在坠云港，书吏在禁页书库，霜蠕在霁雪朱阙，剑魔在残阳剑冢 */
    static final int[] ARENA = {Biome.GLOW, Biome.FROST, Biome.MIRROR, Biome.DUNES, Biome.FORGE, Biome.VILLAGE, Biome.DOCK, Biome.LIBRARY, Biome.PALACE, Biome.TOMB};

    boolean bossMode;
    int pick, round;
    /** 打了多久（只算对阵的时候）、挨了几下 */
    float fought;
    int lost;
    /** 下一位还有多久登场；负数就是没在等 */
    private float arriving = -1;
    private boolean wasThere;

    /** 这一位的最好用时（十分之一秒）；0 是还没打过 */
    int bestTime(int which) {
        if (which == KID || which == GORE) return bestTime(which, bossDiff(which));
        return platform.load(saveKey(which, 1));
    }

    int bestTime(int which, int diff) {
        return platform.load(saveKey(which, diff));
    }

    /** 存用时的键。"boss3" 是以前三连战的成绩，不能让新头目认走 */
    private static String saveKey(int which, int diff) {
        if (which == KID) return diff == 1 ? "kid" : "kid_d" + diff;
        if (which == GORE) return diff == 1 ? "gore" : "gore_d" + diff;
        return which == RUSH ? "rush10" : "boss" + (which < 3 ? which : which + 1); // 连战换了位数，成绩另记
    }

    void startBoss(int which) {
        pick = which;
        round = 0;
        bossMode = true;
        stayBiome = ARENA[which == RUSH ? 0 : which];
        deal(true);
        go(PLAY);
        fought = 0;
        lost = 0;
        record = false;
        wasThere = false;
        arriving = 1.3f;
        scape.settle(stayBiome);
        knack.take(pickSkill()); // 开场先揣一样（走洗牌袋，避免反复同一样）
        darts.take(pickDart());
        knack.energy = 0.4f; // 蚀日得边打边攒
        hud.begin(true);
        tune.play(Cue.START, 0);
        haptic(2);
    }

    /** 这一回该打哪一位 */
    int foe() {
        return pick == RUSH ? round : pick;
    }

    Titan foe(int k) {
        return titans[k];
    }

    private void challenge(float real) {
        if (phase != PLAY) return;
        if (arriving > 0 && (arriving -= real) <= 0) {
            titan = titans[foe()];
            titan.arrive();
            titan.want = -1;
            // 专程来打的，要经打些；五连战一位接一位，前头几位让一让，免得打太久
            titan.most = titan.hp = pick == RUSH ? 880 + 46 * round : titan.most * 8 / 5;
            wasThere = true;
            hud.menu.intro(foe());
            introIn = 0.7f;
        }
        if (introIn > 0 && (introIn -= real) <= 0 && titan.live) cine.play(Cine.INTRO, titan.x, titan.y);
        if (titan.live && titan.fighting()) fought += real;
        if (wasThere && !titan.live) { // 这一位散尽了
            wasThere = false;
            if (pick == RUSH && round < Titan.KINDS - 1) {
                round++;
                arriving = 3.2f;
                hearts = Math.min(HEARTS, hearts + 2);
                hud.heal();
                stayBiome = ARENA[round];
                scape.depart(stayBiome);
                tune.play(Cue.TRAVEL, stayBiome);
            } else win();
        }
    }

    private float introIn;

    private void win() {
        go(WON);
        int t = Math.max(1, Math.round(fought * 10)), was = bestTime(pick);
        record = was == 0 || t < was;
        if (record) platform.save(saveKey(pick, 1), t);
        tune.play(Cue.WIN, 0);
        haptic(2);
    }

    void pressJump() {
        if (soar.driven()) { // 御剑换层、墨龙提一把、走笔把笔提一提
            soar.steer(1);
            return;
        }
        sinceUp = 0;
        liftHold = HOP;
        hero.holding = true;
        hero.jump();
    }

    void pressDown() {
        if (soar.driven()) {
            soar.steer(-1);
            return;
        }
        if (sinceUp <= Ward.WINDOW && phase == PLAY && knack.rite < 0 && hero.state != Runner.RIDE && hero.state != Runner.RISEN && hero.state != Runner.DEAD && ward.raise()) { // 上划紧接下划：护体，不是要落下去
            sinceUp = 9;
            liftHold = 0;
            hero.holding = false;
            hero.retract();
            return;
        }
        hero.down();
    }

    /** 上一回往上划过了多久（按手上的钟，不随慢动作走） */
    private float sinceUp = 9;

    /** 够得着人（机器人用） */
    boolean inReach() {
        for (Mob m : mobs) if (m.live && m.off > 0 && m.off < 700) return true;
        for (Peril p : perils) if (p.live && p.kind == Peril.FIRE && !p.back && p.x > hero.x && p.x < hero.x + 170 && Math.abs(p.y - hero.y - 60) < 90) return true;
        return false;
    }

    /** 一刀把火弹斩回去 */
    void reflect(Peril p) {
        p.back = true;
        p.vx = hero.pace + 1100;
        p.note = 0;
        Mob m = nearest(p.x);
        p.vy = m == null ? 200 : (m.midY() - p.y) / Math.max(0.12f, (m.x - p.x) / 1100);
        motes.burst(Motes.SPARK, p.x, p.y, 12, 620, hero.vx, 4, 0.4f, 0xFFFFE0A0, 0xFFFF8A3A);
        motes.ring(p.x, p.y, 90, 0.3f, 7, hero.vx, 0xFFFFE9C0);
        bonus += 5;
    }

    private Mob nearest(float x) {
        Mob b = null;
        for (Mob m : mobs) if (m.live && m.x > x && (b == null || m.x < b.x)) b = m;
        return b;
    }

    // ---------------------------------------------------------------- 更新

    public void update(float dt) {
        dt = Math.min(dt, 1 / 30f);
        hud.step(dt);
        tune.duck(paused);
        if (paused) return;
        phaseAge += dt;
        if (phase == DUEL) {
            duel.update(dt);
            return;
        }
        rearm();
        fingers(dt);
        float scale = 1;
        if (slowLeft > 0) {
            slowLeft -= dt;
            scale = slow;
        }
        flow = M.approach(flow, scale, scale < flow ? 40 : 9, dt);
        cine.step(dt);
        arms.counterStep(dt);
        scale = flow * cine.rate();
        if (hitStop > 0) {
            hitStop -= dt;
            scale *= 0.06f;
        }
        acc += dt * scale;
        int most = 6;
        while (acc >= STEP && most-- > 0) {
            acc -= STEP;
            tick(STEP);
        }
        if (acc > STEP) acc = 0;
        if (phase == DYING && phaseAge > 1.5f) go(OVER);
        if (bossMode) challenge(dt);
        lens.update(dt);
        shake = M.approach(shake, 0, 6.5f, dt);
        punch = M.approach(punch, 0, 9, dt);
        lamp = M.approach(lamp, 0, 5, dt);
        scape.flash = M.approach(scape.flash, 0, 7, dt);
        scape.grey = M.approach(scape.grey, knack.still() ? 0.86f : phase == DYING || phase == OVER ? 0.55f : cine.grey(), 8, dt);
        tune.pump(menu() ? 0 : phase == PLAY || phase == WON ? 1 : -1, scape.here, course.heat, titan.live ? 2 : elite() ? 1 : 0, ride.kind >= 0 || soar.on(), knack.still());
    }

    boolean elite() {
        for (Mob m : mobs) if (m.live && m.elite()) return true;
        return false;
    }

    void slow(float rate, float seconds) {
        slow = rate;
        slowLeft = Math.max(slowLeft, seconds);
    }

    void stop(float seconds) {
        hitStop = Math.max(hitStop, seconds);
    }

    void jolt(float amount, int haptic) {
        shake = Math.max(shake, amount);
        if (haptic > 0 && !menu()) haptic(haptic);
    }

    void punch() {
        punch = 1;
    }

    private void tick(float dt) {
        time += dt;
        float flow = knack.flow(); // 蚀日里天地的钟
        boolean frozen = knack.still() || flow < 0.5f;
        float wdt = knack.still() ? dt * 0.06f : dt * flow;
        worldTime += wdt;
        grazeRest -= dt;
        boolean alive = phase == PLAY || menu() || phase == WON;
        if (cine.kind == Cine.INTRO || cine.kind == Cine.BOSS) if (titan.live) { // 推着镜头的时候一直盯着它
            cine.x = titan.x;
            cine.y = titan.y;
        }
        if (alive) {
            lived += dt;
            float was = hero.x;
            course.heat = Math.min(1.4f, lived / 170);
            course.v = speed(lived, bossMode);
            hero.pace = course.v;
            if (galeAt(course.v) > gale && phase == PLAY && !titan.live) { // 过了一道风速的坎，风声一紧
                gale = galeAt(course.v);
                tune.play(Cue.WHOOSH, 1);
                haptic(1);
            }
            if (!bossMode && Ordeal.tier(lived) > tier && !titan.live && !elite()) { // 又上一重：报个名，前头喘口气，再来新花样
                tier = course.tier = Ordeal.tier(lived);
                course.breathe();
                if (phase == PLAY) {
                    hud.tier(Ordeal.name(tier), Ordeal.hint(tier));
                    tune.play(Cue.TIER, tier);
                    haptic(2);
                }
            }
            if (auto || ride.kind == Loot.GIANT) pilot.think(dt);
            if (hero.state == Runner.RIDE && knack.rite < 0) {
                if (soar.driven()) soar.move(dt);
                else ride.move(dt);
            }
            if (road.quake(hero.x, hero.pace) > 0) tune.play(Cue.CRACK, 0);
            arms.step(dt);
            hero.step(dt, time);
            run += Math.max(0, hero.x - was);
            course.extend(hero.x + 3000);
            cues();
            travel(dt);
        } else hero.step(dt, time);
        knack.step(dt);
        ward.step(dt);
        darts.step(dt);
        arcana.step(dt);
        wonders.step(dt);
        flair.step(dt);
        ride.step(dt);
        soar.step(dt);
        for (Mob m : mobs) {
            m.frozen = frozen;
            m.step(dt, hero);
        }
        titan.step(frozen || knack.rite >= 0 ? 0 : dt, dt); // 大招一起，头目就停在前头挨着
        perils(dt, frozen);
        loots(dt);
        if (alive) collide();
        road.step(dt);
        road.trim(hero.x - 1500);
        if (!bare) dress(dt);
        if (knack.rite >= 0) eclipse.trace(hero.rig, hero.x, hero.y, knack.rite);
        fx.step(dt);
        blades.step(dt);
        motes.step(dt);
        wreck.step(dt);
        lords.step(dt);
        // 偶师在场，水车镇就入黄昏；首领模式里单挑赢了他，灯就一直亮到结算
        scape.eveWant = titan.live && titan == titans[Titan.PUPPETEER] || bossMode && pick == Titan.PUPPETEER && phase == WON ? 1 : 0;
        scape.heroX = hero.x;
        scape.step(wdt);
        if (scape.struck() && !menu()) tune.play(Cue.HUSH, 0);
        level();
        camera(dt);
        if (streakLeft > 0 && (streakLeft -= dt) <= 0) streak = 0;
        if (hero.y < Math.min(footing, sole) - 640 && hero.state != Runner.RISEN && hero.state != Runner.RIDE) plunge();
        if (hero.x > 24576) rebase(-16384);
    }

    private void rebase(float dx) {
        scape.origin -= dx;
        road.shift(dx);
        course.shift(dx);
        hero.shift(dx);
        body.shift(dx, 0);
        body.smoke.left += dx;
        fx.shift(dx);
        blades.shift(dx);
        motes.shift(dx);
        arms.shift(dx);
        for (Peril p : perils) {
            p.x += dx;
            p.home += dx;
        }
        for (Loot o : loots) o.x += dx;
        for (Mob m : mobs) m.shift(dx);
        lords.shift(dx);
        for (int i = 0; i < cueX.length; i++) cueX[i] += dx;
        titan.shift(dx);
        ride.shift(dx);
        soar.shift(dx);
        knack.shift(dx);
        darts.shift(dx);
        arcana.shift(dx);
        wonders.shift(dx);
        flair.shift(dx);
        lens.wave(lens.waveX() + dx, lens.waveY(), 0, 0);
        camHX += dx;
        treatX += dx;
        rideX0 += dx;
        flightX += dx;
        skillX0 += dx;
        heartGap += dx;
    }

    /** 走够了就换一处天地（洗牌袋伪随机，走遍十二景前不重复） */
    private void travel(float dt) {
        if (stayBiome >= 0) return;
        dwell += dt;
        if (dwell > (menu() ? 16 : 46) && !titan.live && scape.next == scape.here && ride.kind < 0 && !soar.on()) {
            dwell = 0;
            boolean saveBag = phase == PLAY && !auto && !bare && !bossMode;
            int nextPlace = biomeDeck.draw(rng, platform, saveBag, -1, 0f, 1 << scape.here);
            scape.depart(nextPlace);
            if (phase == PLAY) {
                hud.place(Biome.NAMES[scape.next]);
                tune.play(Cue.TRAVEL, scape.next);
            }
        }
    }

    // ---------------------------------------------------------------- 登场

    private final int[] cueWhat = new int[24];
    private final float[] cueX = new float[24];

    @Override
    public void cue(int what, float x) {
        for (int i = 0; i < cueWhat.length; i++) if (cueWhat[i] < 0) {
            cueWhat[i] = what;
            cueX[i] = x;
            return;
        }
    }

    private void cues() {
        for (int i = 0; i < cueWhat.length; i++) {
            if (cueWhat[i] < 0 || hero.x < cueX[i] - 260) continue;
            int what = cueWhat[i];
            cueWhat[i] = -1;
            if (what == Course.BOSS) {
                if (!titan.live) {
                    titan = titans[nextTitan()];
                    titan.arrive();
                }
            }
            else mob(what == Course.ELITE ? pickElite() : pickMob());
        }
    }

    int wantTitan = -1, wantMob = -1, wantElite = -1;
    private int elites;

    private boolean persistBag() {
        return !auto && !bare;
    }

    int pickFlight() {
        return Loot.CRANE + flightDeck.draw(rng, platform, persistBag());
    }

    int pickRide() {
        return Loot.FLOCK + rideDeck.draw(rng, platform, persistBag());
    }

    int pickSkill() {
        int held = 0;
        for (int i = 0; i < Knack.SLOTS; i++) {
            int s = knack.slot[i];
            if (s >= Loot.FAN && s < Loot.FAN + Loot.SKILLS) held |= 1 << (s - Loot.FAN);
        }
        return Loot.FAN + skillDeck.draw(rng, platform, persistBag(), -1, 0f, held);
    }

    int pickDart() {
        return Loot.STAR + dartDeck.draw(rng, platform, persistBag());
    }

    int pickUtil() {
        int u = utilDeck.draw(rng, platform, persistBag());
        return u == 0 ? Loot.FEATHER : u == 1 ? Loot.SHELL : Loot.FIREFLY;
    }

    /** 精英洗牌袋：朱阙偏石狮、剑冢偏碑傀（仅在本轮未见过时生效），四位轮番登场不重复 */
    private int pickElite() {
        if (wantElite >= 0) return Mob.WARDEN + wantElite;
        int host = scape.here == Biome.PALACE ? Mob.LION - Mob.WARDEN : scape.here == Biome.TOMB ? Mob.STELE - Mob.WARDEN : -1;
        elites++;
        return Mob.WARDEN + eliteDeck.draw(rng, platform, persistBag(), host, 0.72f, 0);
    }

    /** BOSS 洗牌袋：朱阙/剑冢主宰未打过时优先，十位 BOSS 轮换打满一轮才重置 */
    private int nextTitan() {
        if (wantTitan >= 0) return wantTitan;
        int host = scape.here == Biome.PALACE ? Titan.WORM : scape.here == Biome.TOMB ? Titan.DEMON : -1;
        return titanDeck.draw(rng, platform, persistBag(), host, 0.70f, 0);
    }

    private int pickMob() {
        if (wantMob >= 0) return wantMob;
        return mobDeck.draw(rng, platform, false);
    }

    Mob mob(int kind) {
        for (Mob m : mobs) if (!m.live) {
            m.begin(kind, course.heat, hero);
            if (m.elite()) tune.play(Cue.ROAR, 0);
            return m;
        }
        return null;
    }

    @Override
    public Peril peril(int kind, float x, float y) {
        for (Peril p : perils) if (!p.live) {
            p.kind = kind;
            p.x = x;
            p.y = y;
            p.vx = p.vy = p.age = p.wind = p.last = p.low = p.high = 0;
            p.k = 1;
            p.born = time;
            p.note = 0;
            p.seed = rng.next();
            p.live = true;
            p.passed = p.back = p.still = p.foe = false;
            p.trail = null;
            p.delay = p.drift = 0;
            p.home = x;
            p.rise = y;
            if (p.timed()) {
                p.drift = hero.pace;
                p.last = -1;
            }
            return p;
        }
        return null;
    }

    @Override
    public boolean near(float x, float room) {
        for (Peril p : perils) if (p.live && Math.abs((p.timed() ? p.home : p.x) - x) < room) return true;
        return false;
    }

    @Override
    public Loot loot(int kind, float x, float y) {
        for (Loot o : loots) if (!o.live) {
            o.kind = kind;
            o.x = x;
            o.y = y;
            o.age = 0;
            o.seed = rng.next();
            o.live = true;
            o.pulled = false;
            return o;
        }
        return null;
    }

    /** 该给哪样了：开局头两样也按跨局洗牌袋轮换（飞兽/坐骑/技能/飞镖），同类内部走独立洗牌袋，血少时照顾补血 */
    @Override
    public int due(float x) {
        if (menu() && !bare) return -1;
        float v = course.v, gap = (x - treatX) / v;
        if (gap < (treats == 0 ? 6 : 8.5f)) return -1;
        int k;
        if (hearts < HEARTS && (x - heartGap) / v > 20) {
            k = Loot.HEART;
            heartGap = x;
        } else if (treats == 0) {
            if (openKind == 0 && ride.kind < 0 && !soar.on()) {
                k = pickFlight();
                flightX = x;
            } else if (openKind == 1 && ride.kind < 0 && !soar.on()) {
                k = pickRide();
                rideX0 = x;
            } else if (openKind == 2) {
                k = pickSkill();
                skillX0 = x;
            } else {
                k = pickDart();
                dartX = x;
            }
        } else if (treats == 1) {
            if (openKind == 0) {
                k = pickSkill();
                skillX0 = x;
            } else if (openKind == 1) {
                k = pickDart();
                dartX = x;
            } else if (openKind == 2 && ride.kind < 0 && !soar.on()) {
                k = pickFlight();
                flightX = x;
            } else if (ride.kind < 0 && !soar.on()) {
                k = pickRide();
                rideX0 = x;
            } else {
                k = pickSkill();
                skillX0 = x;
            }
        } else if ((x - flightX) / v > 24 + 2 * Math.min(6, tier) && ride.kind < 0 && !soar.on()) {
            k = pickFlight();
            flightX = x;
        } else if ((x - rideX0) / v > 27 + 2 * Math.min(7, tier) && ride.kind < 0 && !soar.on()) {
            k = pickRide();
            rideX0 = x;
        } else if ((x - skillX0) / v > 14) {
            k = pickSkill();
            skillX0 = x;
        } else if (!darts.armed() && (x - dartX) / v > 18) { // 手里的飞行道具扔完了，再给一样
            k = pickDart();
            dartX = x;
        } else {
            k = pickUtil();
        }
        treats++;
        treatX = x;
        return k;
    }

    /** 光屑攒够了：添一条命；命是满的就换成分 */
    private void rekindle() {
        glinted -= GLINTS_A_HEART;
        if (hearts >= HEARTS) {
            bonus += 200;
            return;
        }
        hearts++;
        hud.heal();
        flair.heart();
        motes.ring(hero.x, hero.y + 60, 200, 0.5f, 10, hero.vx, 0xFFFF8CA0);
        tune.play(Cue.HEART, 0);
    }

    /** 预备的那一声比打到人早多久：永远一样，听熟了就能照着拍子跳 */
    static final float READY = 0.42f;

    // ---------------------------------------------------------------- 每一样东西怎么动

    private void perils(float dt, boolean frozen) {
        for (Peril p : perils) {
            if (!p.live) continue;
            p.still = frozen;
            if (frozen) {
                if (p.x < hero.x - 900 && p.kind != Peril.BEAM) p.live = false;
                continue;
            }
            float was = p.age;
            p.age += dt;
            if (p.timed()) {
                p.drift = hero.pace;
                p.follow(hero.x, road);
            }
            if (p.follows() && p.age < p.wind) { // 还没放出来：贴着人走
                p.drift = hero.pace;
                p.x = hero.x + p.seed;
                float g = road.hill(p.x);
                if (g > Road.NONE) p.y = g;
            } else {
                p.x += p.vx * dt;
                p.y += p.vy * dt;
            }
            switch (p.kind) {
                case Peril.FLAT:
                case Peril.PUPPET:
                case Peril.INK:
                case Peril.ECHO: {
                    float g = road.hill(p.x);
                    if (g > Road.NONE) p.y = g;
                    float rel = hero.pace - p.vx; // 离打到人还有多久：提醒的那一声照着这个响
                    float due = p.wind + (p.seed - 34) / Math.max(200, rel) - READY;
                    if (p.note != 1 && was < due && p.age >= due) tune.play(Cue.TICK, p.kind == Peril.PUPPET ? 1 : p.low > 40 ? 0 : 1);
                    if (p.age > 8 || p.x > hero.x + 2600) p.live = false;
                    break;
                }
                case Peril.ANCHOR:
                case Peril.POOL:
                    if (was < p.wind && p.age >= p.wind) {
                        jolt(p.kind == Peril.ANCHOR ? 0.8f : 0.3f, p.kind == Peril.ANCHOR ? 3 : 1);
                        tune.play(Cue.SHOCK, 0);
                        if (p.kind == Peril.ANCHOR) {
                            float g = road.hill(p.x);
                            fx.dust(p.x, g > Road.NONE ? g : p.y, 1, 0);
                            fx.ring(p.x, g > Road.NONE ? g : p.y, 260);
                        }
                    }
                    if (p.last > 0 && p.age > p.wind + p.last) p.live = false;
                    break;
                case Peril.BOULDER: {
                    float g = road.hill(p.x);
                    if (g > Road.NONE && p.y - Peril.ROCK_R < g + 30) p.y = g + Peril.ROCK_R;
                    else p.y -= 700 * dt;
                    if (p.x > hero.x + 1500) p.x -= p.vx * dt; // 还远着，先别动
                    break;
                }
                case Peril.FIRE:
                    if (p.note == 1) {
                        float g = road.hill(p.x);
                        if (g > Road.NONE) p.y = M.approach(p.y, g + M.lerp(Math.max(p.low, p.high), p.low, M.smooth(0, 0.42f, p.age)), 24, dt);
                    }
                    if (p.last == Peril.SUNBALL && !p.back && p.age % 0.03f < dt) motes.emit(Motes.SPARK, p.x + rng.range(-20, 30), p.y - 44, rng.range(100, 420) + p.vx, rng.range(60, 360), 4.5f, 0.4f, 0xFFFFC860);
                    if (p.last < 2 && p.age % 0.03f < dt) motes.emit(Motes.GLOW, p.x, p.y, p.vx * 0.7f, rng.range(-40, 60), 5, 0.35f, p.back ? 0xFFB88CFF : 0xFFFF7A2A);
                    if (p.back) returned(p);
                    if (p.age > 6 || p.x > hero.x + 1900) p.live = false;
                    break;
                case Peril.SHOCK:
                    p.drift = hero.pace;
                    if (p.age < p.wind) p.x = hero.x + p.seed; // 还没落地，跟着人走
                    if (was < p.wind && p.age >= p.wind) {
                        p.vx = p.k > 2 ? 0 : hero.pace * 0.20f;
                        p.last = 1.8f;
                        fx.ember = true;
                        fx.dust(p.x, road.hill(p.x) > Road.NONE ? road.hill(p.x) : p.y, 1, 0);
                        fx.ember = false;
                        jolt(0.6f, 2);
                        tune.play(Cue.SHOCK, 0);
                    }
                    if (p.age > p.wind + p.last) p.live = false;
                    break;
                case Peril.BEAM:
                    if (was < p.wind && p.age >= p.wind && p.note == 0) {
                        jolt(0.45f, 2);
                        lens.split(4);
                        tune.play(Cue.BEAM, 0);
                    }
                    if (p.age > p.wind + p.last + 0.25f) p.live = false;
                    break;
                case Peril.PILLAR:
                    if (was < p.wind && p.age >= p.wind) {
                        float g = road.hill(p.x);
                        if (g > Road.NONE) p.y = g;
                        jolt(0.35f, 1);
                        motes.burst(Motes.SPARK, p.x, p.y + 10, 14, 620, 0, 4, 0.5f, 0xFFFFD890, 0xFFFF6A24);
                        tune.play(Cue.SHOCK, 1);
                    }
                    if (p.age > p.wind + p.last + 0.3f) p.live = false;
                    break;
                case Peril.WAVE: {
                    p.x = hero.x + p.seed * (1 - Math.max(0, p.age - p.wind) / p.last);
                    float g = road.hill(p.x);
                    if (g > Road.NONE) p.y = g + (p.low + p.high) / 2;
                    float due = p.wind + p.last - READY;
                    if (was < due && p.age >= due) tune.play(Cue.TICK, p.low > 0 ? 0 : 1);
                    if (p.age > p.wind + p.last * 1.5f) p.live = false;
                    break;
                }
                case Peril.SNOW: {
                    float g = road.hill(p.x), r = p.round(0);
                    if (g > Road.NONE) p.y = g + r;
                    if (rng.next() < 0.7f) motes.emit(Motes.GLOW, p.x + rng.range(-0.4f, 0.8f) * r, p.y - r + 8, rng.range(-60, 320), rng.range(60, 300), 5, 0.5f, 0xFFE8F4FF);
                    if (p.age % 0.14f < dt) jolt(0.12f, 0);
                    break;
                }
                case Peril.SNAP:
                    if (p.last >= 0) p.last += dt;
                    else if (p.due(hero.x) <= p.wind) { // 到跟前了：窜出来
                        p.last = 0;
                        boolean hung = p.note == Peril.HUNG;
                        tune.play(Cue.SNAP, hung ? 1 : 0);
                        jolt(0.14f, 1);
                        motes.burst(Motes.CHIP, p.x, p.y + (hung ? 330 : 10), 8, 460, 0, 8, 0.6f, 0xFF7A1A30, 0xFF2A0A18);
                        motes.burst(Motes.SPARK, p.x, p.y + (hung ? 300 : 16), 8, 620, 0, 4, 0.4f, 0xFFFF8A7A, 0xFFFFE0D0);
                    }
                    break;
                case Peril.SLUICE:
                    if (p.note == 0) {
                        float over = p.due(hero.x) - p.wind;
                        int n = over <= 0 ? 0 : 1 + (int) (over / p.high);
                        if (n != (int) p.last) {
                            if (p.last >= 0 && over < 1.6f) tune.play(Cue.GATE, n == 0 ? 1 + (int) p.low : 0); // 每换一层咔哒一声，定下来那声重，高低听得出是哪层
                            if (n == 0) jolt(0.12f, 1);
                            p.last = n;
                        }
                    }
                    break;
                case Peril.SHARD:
                case Peril.SURGE: {
                    float due = p.due(hero.x), soon = p.due(hero.x - hero.vx * dt);
                    if (due <= READY && soon > READY) tune.play(Cue.TICK, p.kind == Peril.SHARD && p.note > 0 ? 0 : 1);
                    if (p.kind == Peril.SURGE) {
                        if (due < p.wind && p.age % 0.05f < dt && road.hill(p.x) > Road.NONE) motes.emit(Motes.SPARK, p.x + rng.range(-40, 40), p.y + 20, rng.range(-200, 200), rng.range(200, 620), 4, 0.4f, 0xFFFF7A6A);
                        if (due < p.wind && soon >= p.wind) {
                            tune.play(Cue.SURGE, p.k < 0 ? 1 : 0);
                            if (p.k < 0) hud.chase(); // 从身后来的，左边亮一下
                        }
                    }
                    if (due < -1.4f) p.live = false;
                    break;
                }
                case Peril.VEIL:
                    if (was < p.wind && p.age >= p.wind) {
                        jolt(0.3f, 1);
                        tune.play(Cue.SHOCK, 1);
                    }
                    break;
                case Peril.MOON: {
                    float g = road.hill(p.x);
                    if (g > Road.NONE) p.y = M.approach(p.y, g + Peril.MOON_R - 4, 20, dt);
                    if (rng.next() < 0.6f) motes.emit(Motes.SPARK, p.x + rng.range(-40, 40), p.y - Peril.MOON_R + 8, rng.range(-200, 300), rng.range(100, 420), 4, 0.45f, 0xFFFF8A5A);
                    if (p.age % 0.12f < dt) jolt(0.18f, 0);
                    break;
                }
                default:
                    break;
            }
            if (p.wind > 0.6f && p.kind != Peril.WAVE && !p.timed() && !p.follows() && was < p.wind - READY && p.age >= p.wind - READY) tune.play(Cue.TICK, p.kind == Peril.BEAM && p.low > 0 ? 0 : 1); // 就要到了：这一声到打着人，永远隔这么久
            if (p.kind != Peril.BEAM && p.x < hero.x - 1100) p.live = false;
        }
    }

    /** 斩回去的火弹：撞上谁算谁的 */
    private void returned(Peril p) {
        for (Mob m : mobs) if (m.live && Math.abs(m.x - p.x) < 60 && Math.abs(m.midY() - p.y) < 90) {
            p.live = false;
            strike(m, 16);
            return;
        }
        if (boss() && Math.abs(titan.x - p.x) < 140) {
            p.live = false;
            titan.caught(p);
        }
    }

    private void loots(float dt) {
        boolean eager = ride.kind >= 0 || soar.on();
        for (Loot o : loots) {
            if (!o.live) continue;
            o.age += dt;
            if (o.x < hero.x - 700) {
                o.live = false;
                continue;
            }
            float dx = hero.x - o.x, dy = hero.y + 58 - o.y, d = M.hypot(dx, dy);
            if (phase != PLAY && !menu() && phase != WON) continue;
            float pull = o.kind == Loot.GLINT ? wonders.fireflies() ? 600 : eager ? 520 : 118 : eager ? 260 : 130;
            if (d < pull) o.pulled = true;
            if (o.pulled) {
                float v = (hero.vx + 700) * dt / Math.max(1, d);
                o.x += dx * Math.min(1, v) + hero.vx * dt * 0.6f;
                o.y += dy * Math.min(1, v);
                if (d < 46) take(o);
            }
        }
    }

    private void take(Loot o) {
        o.live = false;
        if (o.kind == Loot.GLINT) {
            streak++;
            streakLeft = 1.3f;
            bonus += wonders.fireflies() ? 2 : 1; // 流萤在的时候光屑算双份
            if (phase == PLAY && (glinted += wonders.fireflies() ? 2 : 1) >= GLINTS_A_HEART) rekindle();
            motes.emit(Motes.GLOW, o.x, o.y, hero.vx * 0.8f, 90, 7, 0.35f, gearColor(0));
            if (phase == PLAY) tune.play(Cue.GLINT, streak);
            soar.ate();
            return;
        }
        int c = Gear.HUE[o.kind];
        motes.ring(o.x, o.y, 190, 0.5f, 12, hero.vx, c);
        motes.burst(Motes.GLOW, o.x, o.y, 14, 420, hero.vx, 8, 0.6f, c, 0xFFFFFFFF);
        jolt(0.2f, 2);
        bonus += 10;
        if (o.kind == Loot.HEART) {
            hearts = Math.min(HEARTS, hearts + 1);
            hud.heal();
            flair.heart();
            tune.play(Cue.HEART, 0);
        } else if (o.kind == Loot.SHELL) {
            shell = true;
            shellAge = 0;
            tune.play(Cue.SHELL, 0);
        } else if (o.kind == Loot.FEATHER) {
            hero.fling(2350, true);
            hero.guard = Math.max(hero.guard, 1.5f);
            hero.boost = 260;
            feather = 1.1f;
            flair.wings();
            surge(1, -60, -600);
            slow(0.4f, 0.22f);
            lens.rush(0.05f);
            for (int i = 0; i < 9; i++) motes.emit(Motes.PLUME, hero.x + rng.range(-50, 40), hero.y + rng.range(10, 100), hero.vx * 0.5f + rng.range(-160, 160), rng.range(200, 760), rng.range(16, 30), 1.6f, i % 2 == 0 ? 0xFFF4F0FF : 0xFFC8B4FF);
            tune.play(Cue.WHOOSH, 1);
        } else if ((Loot.ride(o.kind) || Loot.flight(o.kind)) && ride.kind >= 0) { // 正骑着：接着再飞一会儿
            ride.span += 2.5f;
            tune.play(Cue.SKILL, 0);
        } else if (Loot.ride(o.kind)) {
            hud.name(o.kind);
            tune.play(Cue.RIDE, o.kind);
            soar.stop();
            ride.begin(o.kind);
        } else if (Loot.flight(o.kind)) {
            hud.name(o.kind);
            tune.play(Cue.RIDE, o.kind == Loot.CRANE ? Loot.FLOCK : o.kind == Loot.KUN ? Loot.MANTA : o.kind == Loot.BRUSH ? Loot.RIBBON : Loot.COMET);
            soar.begin(o.kind);
        } else if (Loot.dart(o.kind)) { // 飞行道具：揣上就换了普攻扔的东西
            darts.take(o.kind);
            hud.name(o.kind);
            tune.play(Cue.SKILL, 0);
        } else if (o.kind == Loot.FIREFLY) {
            wonders.release(o.x, o.y);
            hud.name(o.kind);
        } else if (o.kind == Loot.NIGHT) { // 蚀日的势，一下子蓄满
            knack.gain(1);
            hud.name(o.kind);
            tune.play(Cue.SKILL, 0);
        }
        else {
            int at = knack.take(o.kind);
            hud.fly(ox + (view.sx(o.x, 0) - ox) * zoom, oy + (view.sy(o.y, 0) - oy) * zoom, at, o.kind);
            hud.name(o.kind);
            tune.play(Cue.SKILL, 0);
        }
    }

    float feather;

    static int gearColor(int kind) {
        return Gear.HUE[kind];
    }

    // ---------------------------------------------------------------- 撞上了

    private final float[] b = new float[4];

    private void collide() {
        float l = hero.x - 20, r = hero.x + 20, lo = hero.y + 6, hi = hero.y + hero.tall();
        boolean riding = hero.state == Runner.RIDE, giant = ride.kind == Loot.GIANT, sweep = riding || giant || feather > 0;
        if (riding) {
            l -= 90;
            r += 130;
            lo -= 90;
            hi += 90;
        }
        for (Peril p : perils) {
            if (!p.live || p.back) continue;
            boolean still = p.still;
            p.still = false;
            boolean on = p.box(0, hero.x, road, b);
            p.still = still;
            if (!on) continue;
            if (b[0] < r && b[2] > l && b[1] < hi && b[3] > lo) {
                if (sweep || still) {
                    if (p.brittle()) shatter(p, true);
                    continue;
                }
                if (hero.immune()) {
                    p.passed = true;
                    continue;
                }
                if (hero.state == Runner.DIVE && p.kind == Peril.BOULDER) {
                    shatter(p, true);
                    hero.fling(1100, true);
                    continue;
                }
                cause = "peril" + p.kind + (p.kind == Peril.BEAM ? p.low < 20 ? "low" : "high" : "");
                wounded();
                if (p.kind == Peril.FIRE || p.kind == Peril.BOULDER || p.kind == Peril.PUPPET || p.kind == Peril.INK || p.kind == Peril.ECHO || p.kind == Peril.SNOW || p.timed()) shatter(p, false);
                return;
            }
            // 贴着身子过去的。扫过来的那种要等它扫完了大半还没挨着，才算躲过
            if (p.kind == Peril.POOL && p.x > hero.x - p.k) continue;
            if (!p.passed && (p.kind == Peril.BEAM ? p.age >= p.wind + p.last * 0.6f : b[0] + b[2] < (hero.x - 20) * 2)) {
                p.passed = true;
                if (!p.foe) link(p);
                float near = Math.max(b[1] - hi, lo - b[3]);
                if (!hero.immune() && !still && near > -4) {
                    if (p.foe && near < 130) dodged((b[0] + b[2]) / 2, (b[1] + b[3]) / 2, p.kind == Peril.BEAM);
                    else if (near < 46) grazed(p);
                }
            }
        }
        for (Mob m : mobs) {
            if (!m.live) continue;
            float dx = m.x - hero.x, dy = m.midY() - hero.y;
            if (sweep && Math.abs(dx) < (giant ? 260 : 170) && Math.abs(dy) < 260 && m.hurtAge > 0.25f) {
                strike(m, 36);
                continue;
            }
            if (knack.still() && Math.abs(dx) < 56 && Math.abs(dy - 55) < 95) {
                strike(m, 36);
                continue;
            }
            // 从天上踩下来
            if (!m.elite() && !hero.grounded && hero.vy < -120 && hero.state != Runner.RISEN && Math.abs(dx) < 62 && dy < 26 && dy > -70) {
                strike(m, 2);
                hero.fling(hero.state == Runner.DIVE ? 1560 : 1280, true);
                bonus += 10;
                tune.play(Cue.SPRING, 1);
                continue;
            }
            if (hero.immune() || !m.box(0, hero, b)) continue;
            if (b[0] < r && b[2] > l && b[1] < hi && b[3] > lo) {
                cause = "mob" + m.kind;
                wounded();
                return;
            }
        }
        if (titan.live && titan.box(0, hero, b)) { // 整个身子扑过来的那一下
            float gap = Math.max(b[1] - hi, lo - b[3]);
            if (b[0] < r && b[2] > l) {
                if (b[1] < hi && b[3] > lo) {
                    if (!sweep && !hero.immune()) {
                        dashGap = -100;
                        cause = "dash";
                        wounded();
                    }
                } else dashGap = Math.min(dashGap, gap);
            }
            if (b[2] < hero.x - 30 && !dashSeen) {
                dashSeen = true;
                if (!sweep && !hero.immune() && dashGap > -4 && dashGap < 170) dodged(hero.x + 90, (b[1] + b[3]) / 2, false);
            }
        } else {
            dashSeen = false;
            dashGap = 999;
        }
    }

    private boolean dashSeen;
    private float dashGap = 999;

    private float linkX = -1e9f;

    /** 又过了一道坎。一下没挨地接着过，每十道给一笔，越往后的重数给得越多 */
    private void link(Peril p) {
        if (phase != PLAY || hero.immune() || hero.state == Runner.RIDE || p.kind == Peril.SLUICE && p.note == 1 || Math.abs(p.x - linkX) < 120) return;
        linkX = p.x;
        cleared++;
        longest = Math.max(longest, ++chain);
        bonus += 1 + tier / 3;
        if (chain % 10 != 0) return;
        bonus += 10 + 5 * tier;
        ward.reward();
        hud.chained();
        motes.ring(hero.x, hero.y + 60, 190, 0.5f, 6, hero.vx, 0xFFFFE6A0);
        tune.play(Cue.CHAIN, chain / 10);
    }

    /** 贴身躲过了精英、头目的一招：给一个镜头，开一个返照的空当 */
    private void dodged(float x, float y, boolean wide) {
        if (phase != PLAY || knack.rite >= 0 || ride.kind >= 0 || soar.driven() || cine.cooldown > 0 || cine.active()) return;
        float focus = wide ? hero.x + 50 : M.clamp(x, hero.x - 40, hero.x + 200);
        cine.play(Cine.DODGE, focus, M.lerp(hero.y + 70, y, 0.4f));
        bonus += 15;
        fx.ghost(body, hero.rig, 0xFFD8C0FF, 0.55f, 0.75f);
        motes.ring(hero.x, hero.y + 60, 170, 0.5f, 4, hero.vx, 0xFFF0E8FF);
        lens.split(4);
        tune.play(Cue.CINE, 0);
        arms.opening(1.0f);
        ward.reward();
        dodges++;
    }

    int dodges;

    /** 贴身闪过：时间慢一拍 */
    private void grazed(Peril p) {
        if (grazeRest > 0 || phase != PLAY || p.kind == Peril.THORN || p.kind == Peril.GATE) return;
        grazeRest = 0.8f;
        bonus += 8;
        ward.reward();
        motes.ring(hero.x, hero.y + 60, 150, 0.4f, 6, hero.vx, 0xFFE8DCFF);
        fx.ghost(body, hero.rig, 0xFFC8A8FF, 0.34f, 0.7f);
        slow(0.35f, 0.14f);
        lens.split(5);
        tune.play(Cue.GRAZE, 0);
    }

    int deaths, wounds, falls;
    /** 自检：上一回是被什么伤的 */
    String cause = "";

    private void wounded() {
        wounds++;
        chain = 0;
        if (menu() || phase == WON) {
            hero.guard = 1;
            return;
        }
        if (ward.absorb()) return;
        if (shell) {
            shell = false;
            hero.guard = 1.1f;
            motes.burst(Motes.CHIP, hero.x, hero.y + 60, 18, 560, hero.vx, 11, 0.7f, 0xFFD8C4FF, 0xFF9A7AF0);
            motes.ring(hero.x, hero.y + 60, 200, 0.45f, 12, hero.vx, 0xFFD0B8FF);
            jolt(0.5f, 2);
            slow(0.4f, 0.16f);
            tune.play(Cue.SHELL, 1);
            return;
        }
        if (knack.guarded()) {
            hero.guard = 1.0f;
            jolt(0.4f, 2);
            tune.play(Cue.SHELL, 1);
            return;
        }
        hearts--;
        if (bossMode) lost++;
        stop(0.09f);
        shake = 1;
        lens.split(9);
        jolt(1, 3);
        body.stir = 1;
        body.burst(hero.x, hero.y + 60, 20, 50, 60, 0.8f);
        motes.burst(Motes.SPARK, hero.x, hero.y + 60, 18, 640, hero.vx, 4, 0.5f, 0xFFFF6A5A, 0xFFFFD0B0);
        hud.hurt();
        if (hearts <= 0) {
            die();
            if (phase == DYING) return;
        }
        hero.hurt();
        slow(0.4f, 0.20f);
        tune.play(Cue.HURT, 0);
    }

    private void plunge() {
        if (phase == DYING || phase == OVER) return;
        if (phase == WON) { // 赢了以后掉下去，托回来就是
            lift();
            return;
        }
        falls++;
        chain = 0;
        cause = "fall";
        if (phase == PLAY && !ward.absorb()) { // 死气还裹着的时候掉下去，这一下它替他受了
            hearts--;
            hud.hurt();
            haptic(3);
            lens.split(8);
            if (hearts <= 0) {
                die();
                if (phase == DYING) {
                    hero.vy = 0;
                    return;
                }
            }
            tune.play(Cue.FALL, 0);
        }
        lift();
    }

    /** 从底下被影子托回来 */
    void lift() {
        Road.Slab s = road.next(hero.x + 200, 300);
        float hx = Math.max(hero.x + 300, s == null ? hero.x + 300 : s.x0 + 130), hy = s == null ? footing : s.at(hx);
        hero.rise(hx, hy);
        for (Peril p : perils) if (p.live && (p.kind <= Peril.FIRE || p.timed()) && p.home > hx - 420 && p.home < hx + 520) p.live = false;
        shake = 0.7f;
        surge(1, 0, -500);
    }

    /** 碎了 */
    /** 首领一倒，它放出来的东西就地熄掉：只剩几点火星 */
    void quench(Peril p) {
        p.live = false;
        motes.burst(Motes.SPARK, p.x, p.y, 7, 420, hero.vx * 0.9f, 3.6f, 0.4f, 0xFFFFE0A0, 0xFFFF7A34);
    }

    void shatter(Peril p, boolean cheer) {
        p.live = false;
        float x = p.x, y = p.y;
        if (p.kind == Peril.FLAT) {
            for (Peril q : perils) if (q.live && q.kind == Peril.FLAT && Math.abs(q.x - x) < 8) q.live = false;
            motes.burst(Motes.CHIP, x, y + 150, 30, 900, hero.vx * 0.9f, 22, 1.0f, 0xFF6A5A58, 0xFF2A2024);
            motes.burst(Motes.CHIP, x, y + 420, 24, 760, hero.vx * 0.9f, 18, 1.0f, 0xFF8A7E86, 0xFF3A3040);
            motes.burst(Motes.SPARK, x, y + 260, 18, 820, hero.vx * 0.9f, 4.5f, 0.55f, 0xFFD8C8F0, 0xFFFFF0E0);
            jolt(0.5f, 2);
            if (cheer) {
                bonus += 10;
                tune.play(Cue.SMASH, 0);
            }
            return;
        }
        if (p.kind == Peril.PUPPET) { // 线一断，散了架
            y += p.low + 60;
            motes.burst(Motes.CHIP, x, y, 16, 620, hero.vx * 0.9f, 13, 0.9f, 0xFF4A4458, 0xFF1C1828);
            motes.burst(Motes.SPARK, x, y + 40, 12, 700, hero.vx * 0.9f, 3.5f, 0.5f, 0xFFFFF4FF, 0xFFC8B0FF);
            motes.ring(x, y, 110, 0.3f, 7, hero.vx * 0.9f, 0xFFE0D0FF);
            jolt(0.25f, 1);
            if (cheer) {
                bonus += 8;
                tune.play(Cue.SMASH, 0);
            }
            return;
        }
        if (p.kind == Peril.SNOW || p.kind == Peril.VEIL) { // 雪炸开、冰帘碎成一地
            boolean veil = p.kind == Peril.VEIL;
            for (int i = 0; i < (veil ? 5 : 1); i++) {
                float cx = veil ? x + p.k * (i - 2) * 0.4f : x, cy = veil ? y + 190 : y;
                motes.burst(Motes.CHIP, cx, cy, veil ? 9 : 22, 820, hero.vx * 0.9f, 15, 0.9f, 0xFFE4F2FF, 0xFF7AA8D0);
                motes.burst(Motes.GLOW, cx, cy, veil ? 4 : 14, 560, hero.vx * 0.9f, 10, 0.7f, 0xFFFFFFFF, 0xFFB8DCFF);
            }
            jolt(0.35f, 2);
            if (cheer) {
                bonus += 10;
                tune.play(Cue.SMASH, 0);
            }
            return;
        }
        if (p.kind == Peril.INK || p.kind == Peril.ECHO) { // 墨溅开
            y += p.kind == Peril.INK ? (p.low + p.high) / 2 : p.trail.height(p.trail.now - p.delay) + 60;
            motes.burst(Motes.CHIP, x, y, 20, 700, hero.vx * 0.9f, 12, 0.8f, 0xFF241838, 0xFF0A0614);
            motes.burst(Motes.GLOW, x, y, 10, 500, hero.vx * 0.9f, 8, 0.6f, 0xFF8A6CFF, 0xFFC8B0FF);
            jolt(0.22f, 1);
            if (cheer) {
                bonus += 6;
                tune.play(Cue.SMASH, 0);
            }
            return;
        }
        if (p.kind == Peril.SLUICE) { // 上下两截是一堵，一碎都碎
            for (Peril q : perils) if (q.live && q.kind == Peril.SLUICE && Math.abs(q.x - x) < 8) q.live = false;
            for (int i = 0; i < 5; i++) motes.burst(Motes.CHIP, x, y + 60 + 120 * i, 8, 760, hero.vx * 0.9f, 16, 0.9f, 0xFFB01838, 0xFF3A0818);
            y += 200;
        }
        if (p.kind == Peril.THORN || p.kind == Peril.SNAP && p.note != Peril.HUNG) y += 34;
        else if (p.kind == Peril.GATE || p.kind == Peril.SNAP) y += 100;
        else if (p.kind == Peril.BALL) {
            x += Peril.CHAIN * M.sin(p.angle(0));
            y -= Peril.CHAIN * M.cos(p.angle(0));
        }
        int n = p.kind == Peril.GATE ? 20 : 11;
        motes.burst(Motes.CHIP, x, y, n, 700, hero.vx * 0.9f, 15, 0.8f, 0xFF4A3A48, 0xFF241C2C);
        motes.burst(Motes.SPARK, x, y, n, 820, hero.vx * 0.9f, 4.5f, 0.55f, 0xFFFF7A34, 0xFFFFE0A0);
        motes.ring(x, y, 130, 0.34f, 9, hero.vx * 0.9f, 0xFFFFB070);
        jolt(0.22f, 1);
        if (cheer) {
            bonus += 5;
            tune.play(Cue.SMASH, 0);
        }
    }

    void strike(Mob m, int hurt) {
        strike(m, hurt, false);
    }

    /** 一刀斩断傀儡、墨字墨影：线和墨都连着主人，断了他也疼 */
    void cut(Peril p) {
        shatter(p, true);
        if (boss()) titan.hit(p.kind == Peril.PUPPET ? 16 : 10, titan.x - titan.girth() * 0.5f, titan.y);
    }

    /** light：一根千本那样的小擦碰，只闪一下，不顿帧也不震 */
    void strike(Mob m, int hurt, boolean light) {
        if (!m.live) return;
        m.hp -= hurt;
        m.flash = light ? Math.max(m.flash, 0.6f) : 1;
        m.hurtAge = 0;
        float x = m.x - m.reach() * 0.4f, y = m.midY();
        if (!light || m.hp <= 0) {
            fx.pop(x, y, m.elite() ? 120 : 96);
            motes.burst(Motes.SPARK, x, y, 12, 760, hero.vx, 4, 0.45f, 0xFFFFE6B0, 0xFFFF7A34);
            stop(0.05f);
            punch = 1;
            jolt(0.32f, 1);
        } else motes.burst(Motes.SPARK, x, y, 2, 520, hero.vx, 3, 0.3f, 0xFFFFE6B0, 0xFFFF7A34);
        if (m.hp > 0) {
            if (!light) tune.play(Cue.HIT, 0);
            bonus += light ? 0 : 3;
            return;
        }
        m.live = false;
        felled++;
        boolean big = m.elite();
        if (m.kind >= Mob.LION) lords.crumble(m);
        if (big && phase == PLAY) cine.play(Cine.ELITE, m.x, y);
        motes.burst(Motes.CHIP, m.x, y, big ? 18 : 9, big ? 980 : 640, hero.vx, big ? 13 : 10, 0.8f, 0xFF4A2850, 0xFF1E0C28);
        flair.fell(m.x, y, big);
        if (!big) flair.leave(m.kind, m.x, y);
        motes.burst(Motes.GLOW, m.x, y, big ? 34 : 14, big ? 760 : 480, hero.vx, big ? 12 : 8, 0.9f, big ? 0xFFFF8A3A : 0xFF8A4CFF, big ? 0xFFFFD080 : 0xFFE0CCFF);
        motes.ring(m.x, y, big ? 420 : 170, 0.45f, big ? 20 : 10, hero.vx, big ? 0xFFFFC890 : 0xFFC8A8FF);
        bonus += big ? 80 : 15;
        tune.play(Cue.KILL, big ? 1 : 0);
        if (big) {
            stop(0.10f);
            lens.split(9);
            lens.wave(m.x, y, 220, 34);
            scape.flashColor = 0xFFFFE8C8;
            scape.flash = 0.5f;
            jolt(1, 3);
            for (int i = 0; i < 10; i++) loot(Loot.GLINT, m.x + 380 + i * 60, m.y + 60 + 60 * M.sin(i * 0.7f));
            loot(hearts < HEARTS ? Loot.HEART : rng.next() < 0.5f ? pickDart() : pickSkill(), m.x + 700, m.y + 112);
        }
        gone(m, true);
    }

    /** 抬手了：声音和身边的记号一起给；to 见 {@link Mob#HIGH} */
    void warn(int to) {
        tune.play(Cue.WIND, to);
        hud.warn(to);
    }

    @Override
    public void windup(Mob m, int lane) {
        warn(lane);
    }

    @Override
    public void struck(Mob m) {
        if (!m.elite()) {
            tune.play(m.kind == Mob.LAMP ? Cue.FIRE : Cue.WHOOSH, 0);
            return;
        }
        boolean heavy = m.act == Mob.SLAM || m.act == Mob.LEAP || m.act == Mob.BLINK || m.act == Mob.DROP || m.act == Mob.PLOW || m.act == Mob.GRAVES;
        tune.play(heavy ? Cue.SHOCK : m.act == Mob.BOOMER ? Cue.WHOOSH : Cue.SLASH, heavy ? 0 : 3);
        jolt(heavy ? 0.8f : 0.25f, 2);
        if (!heavy) return;
        fx.ember = true;
        fx.ring(m.x - 60, m.y + 2, m.act == Mob.LEAP || m.act == Mob.DROP ? 460 : 340);
        fx.dust(m.x - 60, m.y, 1, 0);
        fx.ember = false;
        lens.wave(m.x - 60, m.y + 40, 200, m.act == Mob.LEAP || m.act == Mob.DROP ? 26 : 14);
    }

    @Override
    public void gone(Mob m, boolean killed) {
        if (!m.elite()) return;
        course.release(false);
        for (Peril p : perils) if (p.live && p.note == 1 && (p.kind == Peril.BEAM || p.kind == Peril.SHOCK)) p.live = false;
    }

    // ---------------------------------------------------------------- 主角的动静

    @Override
    public void jumped() {
        fx.dust(hero.x - 10, hero.y, 0.25f, -0.3f);
        surge(0.35f, -60, -260);
        tune.play(Cue.JUMP, 0);
    }

    @Override
    public void flipped() {
        fx.kickOff(hero.x, hero.y + 20);
        surge(0.75f, -80, -420);
        tune.play(Cue.FLIP, 0);
    }

    @Override
    public void landed(float power) {
        fx.dust(hero.x, hero.y, 0.18f + 0.4f * power, -0.3f);
        shake = Math.max(shake, 0.12f * power);
        if (power > 0.3f) tune.play(Cue.LAND, 0);
    }

    @Override
    public void slammed() {
        fx.ring(hero.x, hero.y + 2, 190);
        fx.dust(hero.x, hero.y, 1, 0);
        shake = Math.max(shake, 0.5f);
        for (Mob m : mobs) if (m.live && Math.abs(m.x - hero.x - 50) < 190 && Math.abs(m.midY() - hero.y) < 150) strike(m, 10);
        haptic(2);
        tune.play(Cue.SLAM, 0);
    }

    @Override
    public void dived() {
        fx.streakFrom(hero.x, hero.y + 90, 40);
        surge(0.6f, 0, 300);
        tune.play(Cue.DIVE, 0);
    }

    @Override
    public void slid() {
        fx.dust(hero.x, hero.y, 0.35f, -0.6f);
        surge(0.4f, -160, 0);
        tune.play(Cue.SLIDE, 0);
    }

    @Override
    public void stepped() {
        fx.puff(hero.x + 10, hero.y + 5, -120, 26, 7, 1.6f, 0.30f, 0.30f, Fx.DUST);
    }

    @Override
    public void vaulted() {
        tune.play(Cue.LAND, 0);
    }

    @Override
    public void sprung(Road.Slab bloom) {
        float x = (bloom.x0 + bloom.x1) / 2, y = bloom.y[0];
        int c = scape.look.rgb(Biome.SPARK);
        motes.burst(Motes.GLOW, x, y, 12, 420, 160, 8, 0.7f, c, 0xFFFFFFFF);
        motes.ring(x, y + 6, 150, 0.4f, 8, 0, c);
        shake = Math.max(shake, 0.25f);
        if (phase == PLAY) haptic(2);
        tune.play(Cue.SPRING, 0);
    }

    @Override
    public void lifted() {
        surge(1, -40, 500);
        tune.play(Cue.GUST, 0);
    }

    @Override
    public void railed() {
        motes.burst(Motes.SPARK, hero.x, hero.y, 12, 500, hero.vx * 0.5f, 3.5f, 0.4f, scape.look.rgb(Biome.SPARK), 0xFFFFFFFF);
        surge(0.7f, -200, 60);
        tune.play(Cue.RAIL, 0);
    }

    @Override
    public void returned() {
        fx.burst(hero.x, hero.y + 50, 10, 300, 16, 0.6f);
    }

    @Override
    public void swung(Road.Loop q) {
        int c = scape.look.rgb(Biome.SPARK);
        motes.ring(q.x, q.y - q.len, 110, 0.35f, 8, hero.vx, M.mix(c, 0xFFFFFFFF, 0.5f));
        motes.burst(Motes.SPARK, q.x, q.y - q.len, 8, 420, hero.vx * 0.6f, 3.5f, 0.35f, c, 0xFFFFFFFF);
        surge(0.5f, -160, 80);
        tune.play(Cue.SWING, 0);
    }

    @Override
    public void flung() {
        surge(0.8f, -260, 60);
        lens.rush(0.03f);
        tune.play(Cue.WHOOSH, 1);
    }

    void surge(float amount, float gustX, float gustY) {
        body.stir = Math.max(body.stir, amount);
        body.robe.gust(gustX, gustY);
        body.lining.gust(gustX * 0.8f, gustY * 0.8f);
    }

    void shine(float amount, float x, float y) {
        lamp = Math.max(lamp, amount);
        body.soul.lampX = x;
        body.soul.lampY = y;
        body.soul.lampZ = 0.6f;
    }

    private static final float[] CALM = {0.05f, 0.12f, 0.42f, 0.14f, 0.22f, 0.2f, 0.7f, 0.3f, 0.12f, 0.45f, 0.5f, 0.4f, 0.32f, 0.9f, 0.7f, 0.55f, 0.6f};

    /** 大氅、死气、残影跟着动作走 */
    private void dress(float dt) {
        int s = hero.state;
        float t = knack.rite;
        boolean flip = s == Runner.FLIP || s == Runner.RISEN || s == Runner.TWIRL, glide = s == Runner.GLIDE, rite = t >= 0;
        spread = M.approach(spread, flip || glide || rite ? 1 : 0, rite ? 3 : 7, dt);
        spear = M.approach(spear, s == Runner.DIVE ? 1 : 0, s == Runner.DIVE ? 22 : 14, dt);
        body.wings = M.approach(body.wings, rite ? t > Eclipse.STOP + 0.3f && t < Eclipse.DRAW ? 1 : 0 : soar.kind == Loot.CRANE ? 0 : soar.driven() ? soar.kind == Loot.BRUSH ? 0.75f : 0.3f : glide || s == Runner.RIDE ? 1 : 0, rite ? 5 : 6, dt);
        float u = s == Runner.FLIP ? M.clamp(hero.t / Hero.FLIP_TIME, 0, 1) : 1;
        body.swirl = M.approach(body.swirl, 0.75f * M.smooth(0, 0.15f, u) * M.smooth(0.95f, 0.55f, u), 14, dt);
        body.groundInk = M.approach(body.groundInk, hero.stride() ? 1 : 0, 9, dt);
        body.stir = M.approach(body.stir, CALM[s], CALM[s] > body.stir ? 14 : 2.6f, dt);
        body.floor = road.ground(hero.x, hero.y + 6);
        body.step(hero.rig, Math.min(hero.vx, 1300), hero.grounded ? 0 : M.clamp(hero.vy, -1600, 1400), spread, time, true);
        fx.track(hero.rig, s == Runner.FLIP && hero.t > 0.06f && hero.t < 0.40f || s == Runner.TWIRL && hero.t < 0.5f ? 0.7f : 0, dt);
        float faint = hero.guard > 0 && hero.guard < 1.4f && s != Runner.RIDE && ride.kind < 0 ? 0.16f + 0.16f * M.sin(time * 38) : 0;
        float melting = s == Runner.DEAD ? M.smooth(0.5f, 1.9f, hero.t + phaseAge * 0.5f) : 0;
        body.soul.melt = Math.max(Math.max(faint, ride.melt()), melting);
        body.gone = Math.max(ride.gone(), melting);
        feather = Math.max(0, feather - dt);
        shellAge += dt;
        ghostClock -= dt;
        if (s == Runner.DIVE) {
            fx.streakTo(hero.x, hero.y + 90);
            fx.rushing(0.8f, hero.vx, hero.vy);
        } else if (s == Runner.SLIDE) {
            if (ghostClock < 0) {
                ghostClock = 0.024f;
                fx.puff(hero.x + 40, hero.y + 6, -260, 90, 10, 1.9f, 0.38f, 0.42f, Fx.DUST);
                motes.emit(Motes.SPARK, hero.x + 34, hero.y + 6, rng.range(-300, 60), rng.range(120, 380), 2.6f, 0.4f, scape.look.rgb(Biome.SPARK));
            }
        } else if (s == Runner.GRIND) {
            if (ghostClock < 0) {
                ghostClock = 0.012f;
                motes.emit(Motes.SPARK, hero.x + rng.range(-14, 14), hero.y + 4, rng.range(-260, 160), rng.range(60, 380), 3, 0.42f, rng.next() < 0.5f ? 0xFFFFFFFF : scape.look.rgb(Biome.SPARK));
            }
            fx.rushing(0.4f, hero.vx, hero.vy);
        } else if (feather > 0 || knack.still()) {
            if (ghostClock < 0) {
                ghostClock = 0.06f;
                fx.ghost(body, hero.rig, 0xFFC4A4FF, 0.30f, 0.5f);
            }
        } else if (hero.boost > 130) fx.rushing(M.clamp((hero.boost - 130) / 240, 0, 0.7f), hero.vx, 0);
    }

    // ---------------------------------------------------------------- 镜头

    private float anchor() {
        float k = menu() ? 0.62f : phase == WON ? 0.30f : knack.rite >= 0 ? 0.40f : titan.live ? 0.23f : 0.27f - leanBack(); // 标题上人在右边跑，不躲到字后面去；大招时挪到当中来
        lean = M.approach(lean, k, lean > 0.3f ? 3.2f : 1.6f, 1 / 120f);
        return Math.max(330, width * lean);
    }

    /** 快起来以后人往左靠一点，好多看见前头一截 */
    private float leanBack() {
        return phase == PLAY && !titan.live && knack.rite < 0 ? 0.045f * rush() : 0;
    }

    private float lean = 0.54f;

    private void level() {
        boolean solid = false;
        for (int i = 0; i < road.size && !solid; i++) {
            Road.Slab s = road.get(i);
            solid = s.kind == Road.HILL && s.x0 < hero.x + 100 && s.x1 > hero.x + 700;
        }
        chasm = M.approach(chasm, solid ? 0 : 260, 4, 1 / 120f);
        float g = road.hill(hero.x);
        if (g > Road.NONE) sole = g;
    }

    private void camera(float dt) {
        camHX += Math.min(hero.vx, hero.pace * 1.02f) * dt;
        camHX = M.approach(camHX, hero.x, 6.5f, dt);
        camHX = M.clamp(camHX, hero.x - 330, hero.x + 120);
        if (hero.grounded) footing = hero.y;
        else {
            float g = road.ground(hero.x + 120, hero.y + 20);
            if (g > Road.NONE) footing = M.approach(footing, Math.max(g, footing - 700), 3, dt);
        }
        float low = Math.min(footing, sole), high = footing - low;
        tide = Math.min(M.approach(tide, Math.min(Scape.WATER, low - 60), 2.5f, dt), low - 60);
        float ahead = road.ground(hero.x + 420, hero.y + 260), ref = ahead > Road.NONE ? M.lerp(footing, M.clamp(ahead, footing - 260, footing + 200), 0.35f) : footing;
        ref -= Math.min(250, high * 0.62f); // 站在高处，底下那层路也得看得见
        float want = Math.max(ref, hero.y - 350 / zoom);
        if (soar.on() && !soar.driven()) want = Math.max(want, hero.y - 190 / zoom); // 头顶还有翅膀
        if (soar.kind == Loot.BRUSH) want = soar.base + 128; // 走笔：镜头钉住，手指指着哪儿墨就在哪儿
        else if (soar.kind == Loot.KUN) want = Math.max(soar.base + 20, hero.y - 300 / zoom);
        if (hero.state == Runner.RISEN) want = M.lerp(footing, want, 0.6f);
        if (hero.y < low - 60) want = Math.max(low - 200, hero.y + 40);
        camY = M.approach(camY, want, want < camY ? 5.5f : 4.6f, dt);
        float up = hero.y - low;
        float z = 0.84f - 0.05f * Math.min(1, course.heat) - 0.10f * M.smooth(200, 620, up) - 0.08f * M.smooth(620, 1200, up) - (titan.live ? 0.08f : 0) - 0.07f * rush();
        if (ride.kind >= 0) z = ride.zoom(z);
        else if (soar.on()) z = Math.min(z, soar.kind == Loot.KUN ? 0.60f : soar.kind == Loot.DRAGON ? 0.64f : soar.kind == Loot.BRUSH ? 0.66f : 0.70f);
        if (knack.rite >= 0) z = knack.zoom(z);
        if (phase == DYING || phase == OVER) z = 0.98f;
        if (menu()) z += 0.08f;
        zoom = M.approach(zoom, z, phase == DYING ? 2.4f : ride.kind >= 0 && ride.t < 0.4f ? 9 : 2.8f, dt);
        if (phase != DYING && phase != OVER) camY = Math.max(camY, hero.y - 392 / zoom); // 飞得再高，人也留在画面里
        roll = M.approach(roll, hero.state == Runner.DIVE ? 0.012f : ride.tilt(), 6, dt);
    }

    // ---------------------------------------------------------------- 绘制

    float ox, oy;

    public void render(Gfx g) {
        float w = width, h = 720;
        if (phase == DUEL) {
            duel.render(g);
            if (paused) hud.pause(g, mesh, w, h);
            if (settingsOpen) hud.settings(g, mesh, w, h);
            if (showFps) hud.drawFpsBadge(g, mesh);
            return;
        }
        ox = anchor() + (hero.x - camHX) * zoom;
        float z = zoom * (1 + 0.035f * punch);
        oy = 566;
        View v = view;
        v.base = oy;
        v.obl = hero.rig.oblX;
        v.camX = hero.x - ox;
        v.camY = camY;
        v.time = worldTime;
        v.clock = time;
        float s = shake * shake * 15;
        v.shakeX = s * M.sin(time * 71) / z;
        v.shakeY = s * M.sin(time * 83 + 1) / z;
        double scroll = scape.origin + camHX;
        body.soul.side = 1;
        body.soul.warm = scape.here == Biome.GLOW ? 0.45f : scape.here == Biome.FROST ? 0.7f : 1;
        body.soul.lamp = Math.max(lamp, 0.18f);
        float ult = knack.rite, chest = oy + (v.sy(hero.y + 88, 0) - oy) * z;
        boolean halted = ult >= 0 && Eclipse.halted(ult);
        float soft = halted ? 0 : cine.blur();
        g.openLitLayer();
        g.save();
        push(g, v, w, h, z);
        if (Math.abs(roll) > 0.0005f) {
            float cs = M.cos(roll), sn = M.sin(roll), mx = w / 2, my = h * 0.62f, k = 1 + Math.abs(sn) * 1.8f; // 歪的时候放大一点，四个角才不露底
            g.affine(cs * k, sn * k, -sn * k, cs * k, mx - k * (cs * mx - sn * my), my - k * (sn * mx + cs * my));
        }
        if (halted) g.openLayer(24, false); // 时停：除了他，整个天地都收进一层里冻住
        if (soft > 0.05f) g.openLayer(); // 闪避镜头：远景虚下去
        // 路能爬高几百、沉下几百，远景只跟着挪一点，免得露底
        float lift = camY - 60;
        lift = lift < 0 ? Math.max(-110, lift * 0.3f) : lift < 240 ? lift : 240 + (lift - 240) * 0.22f;
        scape.back(g, w, h, scroll, Math.min(400, lift));
        if (ride.mirrored() > 0) scape.overhead(g, w, scroll, oy + (v.sy(ride.skyline(), 0) - oy) * z, ride.mirrored(), lift);
        if (soft > 0.05f) g.closeLayer(soft, 0, null, null);
        eclipse(g, w, h, z);
        knack.night(g, w, h);
        if (ult >= 0) { // 日晷、黑轮在他身后，鬼面从身后涌过去
            eclipse.orb(g, ult, ox + 16 * z, chest, 1.55f * z);
            arts.spirits(g, ult, w, h);
        }
        float left = ox - ox / z - 30, right = ox + (w - ox) / z + 30;
        g.save();
        zoomBy(g, z);
        if (titan.live && titan.buried() && titan.state != Titan.FALL) titan.draw(g, v);
        gear.gusts(g, v, left, right);
        scape.props(g, v, road, left, right);
        strata.back(g, v, left, right);
        works.back(g, v, left, right);
        if (!scape.deep()) gear.gates(g, v, left, right);
        scape.ground(g, v, road, left, right);
        strata.face(g, v, left, right);
        if (scape.deep()) gear.gates(g, v, left, right);
        works.front(g, v, left, right);
        gear.behind(g, v, left, right);
        if (wreck.want) { // 倒下后的头一帧：把它这会儿的样子原样拓下来
            puppet.capture = wreck;
            titan.draw(g, v);
            titan.drawNear(g, v);
            puppet.capture = null;
            float floor = road.hill(titan.x);
            wreck.prepare(v, titan, floor > Road.NONE ? floor : footing);
        }
        if (titan.live && titan.state != Titan.FALL && !titan.buried()) titan.draw(g, v);
        wreck.draw(g, v);
        lords.rubble(g, v);
        for (Mob m : mobs) if (m.live) m.draw(g, puppet, v, mesh, gear, worldTime);
        flair.remains(g, v, puppet);
        gear.perils(g, v, left, right);
        if (titan.live && titan.state != Titan.FALL) titan.drawNear(g, v);
        if (halted) gear.loots(g, v, left, right);
        else {
            ride.behind(g, v);
            soar.behind(g, v);
            actor(g, v, left, right);
        }
        g.restore();
        scape.motes(g, w, h, scroll, camY - 60);
        if (soft > 0.05f) g.openLayer();
        scape.front(g, w, h, scroll, (camY - sole) * 0.9f + chasm + (ride.kind >= 0 || soar.on() ? 200 : 0));
        if (soft > 0.05f) g.closeLayer(soft * 1.6f, 0, null, null); // 贴着镜头的草叶虚得更厉害
        if (halted) {
            float palmX = ox + (v.sx(knack.tapX, 0) - ox) * z, palmY = oy + (v.sy(knack.tapY, 0) - oy) * z;
            float rx = M.clamp(ox + (v.sx(knack.riftWX, 0) - ox) * z, -w * 0.05f, w * 1.05f);
            float ry = M.clamp(oy + (v.sy(knack.riftWY, 0) - oy) * z, h * 0.10f, h * 0.90f);
            float dx = rx - ox, dy = ry - chest;
            if (!knack.riftLocked || M.hypot(dx, dy) < 48) {
                dx = 1;
                dy = -0.22f;
            } else if (Math.abs(dy) < Math.abs(dx) * 0.14f) {
                dy = -Math.abs(dx) * 0.18f; // 敌我几乎同高时给一道利落斜斩
            }
            g.closeLayer(0, Shaders.HALT, eclipse.lens(ult, palmX, palmY, rx, ry, dx, dy, z, time), as.noise);
            eclipse.shards(g, ult, false);
            g.save();
            zoomBy(g, z);
            actor(g, v, left, right);
            g.restore();
        }
        if (ult >= 0) {
            eclipse.seals(g, ult, v, hero.rig, 1, w, z, ox, oy);
            if (halted) eclipse.shards(g, ult, true);
        }
        fx.screen(g, v, w, h);
        g.restore();
        if (phase == PLAY && !halted) flair.gale(g, w, h, hero.x, Math.max(rush(), ride.kind >= 0 || soar.driven() ? 0.55f : 0));
        float fy = oy + (v.sy(hero.y + 70, 0) - oy) * z, line = scape.wet() ? oy + (v.sy(tide, 0) - oy) * z : 1e6f;
        g.closeLayer(0, Paints.GRADE, scape.grade(lens, ox, fy, ox + (v.sx(lens.waveX(), 0) - ox) * z, oy + (v.sy(lens.waveY(), 0) - oy) * z, z, line, w, scroll), as.noise);
        if (ult >= 0) eclipse.title(g, ult, w, h, safeLeft);
        letterbox(g, w, h, cine.bars());
        hud.draw(g, mesh, w, h);
        if (showFps) hud.drawFpsBadge(g, mesh);
    }

    private final float[] edge = new float[8];

    /** 上下两道黑边，里沿化开一小截 */
    private void letterbox(Gfx g, float w, float h, float bar) {
        if (bar < 0.5f) return;
        for (int side = 0; side < 2; side++) {
            float a = side == 0 ? -4 : h + 4, b = side == 0 ? bar : h - bar, c = side == 0 ? bar + 16 : h - bar - 16;
            g.rect(-4, Math.min(a, b), w + 4, Math.max(a, b), 0xF6060410);
            edge[0] = -4;
            edge[1] = b;
            edge[2] = w + 4;
            edge[3] = b;
            edge[4] = w + 4;
            edge[5] = c;
            edge[6] = -4;
            edge[7] = c;
            g.polyGrad(edge, 4, b, 0x90060410, c, 0x00060410);
        }
    }

    /** 镜头导演要推近、要歪的时候，整幅画绕着它盯的那一点动 */
    private void push(Gfx g, View v, float w, float h, float z) {
        float k = cine.zoom(), turn = cine.roll();
        if (k <= 1.001f && Math.abs(turn) < 0.0005f) return;
        float sx = ox + (v.sx(cine.x, 0) - ox) * z, sy = oy + (v.sy(cine.y, 0) - oy) * z;
        float px = M.lerp(w / 2, M.clamp(sx, w * 0.12f, w * 0.88f), 0.8f), py = M.lerp(h / 2, M.clamp(sy, h * 0.2f, h * 0.8f), 0.8f);
        float cs = M.cos(turn) * k, sn = M.sin(turn) * k;
        g.affine(cs, sn, -sn, cs, px - (cs * px - sn * py), py - (sn * px + cs * py));
    }

    private void zoomBy(Gfx g, float z) {
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
    }

    /** 他自己和身边的东西：时停的时候这一层不冻 */
    private void actor(Gfx g, View v, float left, float right) {
        shadow(g);
        fx.behind(g, v, body);
        blades.draw(g, v, false);
        fx.spear(g, v, hero.rig, hero.vx, hero.vy, spear);
        body.groundWisp(g, v, hero.x, hero.y);
        knack.behind(g, v);
        flair.behind(g, v);
        wonders.behind(g, v);
        arcana.behind(g, v);
        ward.behind(g, v);
        body.draw(g, v, hero.rig);
        if (shell) flair.cocoon(g, v);
        blades.draw(g, v, true);
        arts.blades(g, v, arms.kit);
        arms.drawCounter(g, v);
        ride.front(g, v);
        soar.front(g, v);
        strata.front(g, v, left, right);
        if (knack.rite < 0 || !Eclipse.halted(knack.rite)) gear.loots(g, v, left, right);
        knack.front(g, v);
        darts.draw(g, v);
        wonders.front(g, v);
        arcana.front(g, v);
        ward.front(g, v);
        flair.front(g, v);
        fx.front(g, v);
        motes.draw(g, as, v, mesh);
    }

    /** 月蛾把天吃掉的那一阵：日头黑了，只剩一圈边；剑魔拔刀的那一阵：天光收成地平线上的一线，越收越细 */
    private void eclipse(Gfx g, float w, float h, float z) {
        float k = titan.live ? titan.shade : 0;
        if (k < 0.01f) return;
        g.rect(-60, -60, w + 60, h + 60, M.alpha(0xD00A0412, k));
        if (titan.kind == Titan.DEMON) {
            float cy = oy + (view.sy(footing + 190, 0) - oy) * z, slit = (3 + 70 * (1 - titan.charge) * (1 - titan.charge)) * k;
            mesh.begin(g);
            for (int i = 0; i < 2; i++) {
                float s = (i == 0 ? 1 : -1) * slit;
                mesh.quad(-60, cy, w / 2, cy, w / 2, cy - s, -60, cy - s, M.alpha(0xFFB0402A, 0.5f * k), M.alpha(0xFFFFC890, k), 0x00FF7A3A, 0x00B0402A);
                mesh.quad(w / 2, cy, w + 60, cy, w + 60, cy - s, w / 2, cy - s, M.alpha(0xFFFFC890, k), M.alpha(0xFFB0402A, 0.5f * k), 0x00B0402A, 0x00FF7A3A);
            }
            mesh.line(-60, cy, w / 2, cy, 0.4f, 2.2f, 0x00FFE8C0, M.alpha(0xFFFFF4E0, k));
            mesh.line(w / 2, cy, w + 60, cy, 2.2f, 0.4f, M.alpha(0xFFFFF4E0, k), 0x00FFE8C0);
            mesh.end();
            return;
        }
        float x = ox + (titan.x - hero.x) * z, y = oy + (view.sy(titan.y, 0) - oy) * z, q = 0.7f + 0.3f * k;
        g.glow(x, y, 460 * q, M.alpha(0xB0FF7A2A, k), false);
        g.glow(x, y, 290 * q, M.alpha(0xF0FFD890, k), false);
        g.circle(x, y, 196 * q, M.alpha(0xFF08030C, k));
    }

    private void shadow(Gfx g) {
        float ground = road.ground(hero.x, hero.y + 4);
        if (ground <= Road.NONE || hero.y - ground > 800 || body.gone > 0.9f) return;
        float k = 1 - M.clamp((hero.y - ground) / 420, 0, 0.75f);
        mesh.begin(g).haze(view.sx(hero.x, 0) - 6, view.sy(ground, 0) + 3, 66 * k, 10 * k, M.alpha(0x90100A28, k));
        mesh.end();
    }

    // ---------------------------------------------------------------- 给外头看的

    public int state() {
        return phase;
    }

    /** 测试用：从多难开始、待在哪处、只排哪种路、自己跑 */
    public void begin(float seconds, int biome, int only, boolean bot) {
        learned = true;
        stayBiome = biome;
        course.only = only;
        head = seconds;
        start();
        lived = seconds;
        auto = bot;
    }

    /** 死气挡下过几回（出画面排镜头用） */
    public int blocks() {
        return ward.blocked;
    }

    /** 测试用：叫一样东西出来 */
    public void summon(String what) {
        if (what == null) return;
        if (what.startsWith("kid")) { // kid 从登场看起；kid1、kid2 机器人直接打一、二段，kid3 看转场，kid4 看收场
            startBout(KID);
            if (what.length() > 3) duel.jumpTo(what.charAt(3) - '0');
            return;
        }
        if (what.startsWith("gore")) { // 血魔老祖：gore 从登场看起；gore1、gore2 打一、二段，gore3 看换阶段，gore4 看收场
            startBout(GORE);
            if (what.length() > 4) duel.jumpTo(what.charAt(4) - '0');
            return;
        }
        if (phase == DUEL) {
            duel.summon(what);
            return;
        }
        if (what.startsWith("mode")) { // mode0..9 单挑，mode10 十连战
            boolean bot = auto;
            startBoss(Integer.parseInt(what.substring(4)));
            auto = bot;
        } else if (what.startsWith("boss")) {
            wantTitan = what.length() > 4 ? what.charAt(4) - '0' : -1;
            if (wantTitan >= 0) titans[wantTitan].want = what.length() > 5 ? what.charAt(5) - '0' : -1;
            course.bossIn = 1;
            if (course.stage) {
                titan = titans[nextTitan()];
                titan.arrive();
                titan.want = what.length() > 5 ? what.charAt(5) - '0' : -1;
                titan.angry = what.length() > 6;
            }
        } else if (what.startsWith("mob")) {
            Mob.want = what.length() > 4 ? what.charAt(4) - '0' : -1;
            mob(wantMob = what.charAt(3) - '0');
        }
        else if (what.startsWith("elite")) {
            wantElite = what.length() > 5 ? what.charAt(5) - '0' : -1;
            Mob.want = what.length() > 6 ? what.charAt(6) - '0' : -1;
            course.eliteIn = 1;
        }
        else if (what.startsWith("skin")) { // 整条路先换成这一种地貌（看画面用）
            for (Road.Patch q : road.patches) q.live = false;
            road.patch(hero.x - 1500, hero.x + 40000, what.charAt(4) - '0', 0.37f);
        }
        else if (what.startsWith("ride")) ride.begin(Loot.FLOCK + what.charAt(4) - '0');
        else if (what.startsWith("soar")) soar.begin(Loot.CRANE + what.charAt(4) - '0');
        else if (what.equals("up")) pressJump(); // 当作上划了一下
        else if (what.equals("dn")) pressDown();
        else if (what.equals("hold")) { // 上划以后手指按着不放
            pressJump();
            liftHold = 1.4f;
        }
        else if (what.equals("shelf")) { // 把能捡的摆成两排看图标
            for (int k = 1; k < Loot.COUNT; k++) loot(k, hero.x - 260 + 140 * ((k - 1) % 10), hero.y + 320 - 160 * ((k - 1) / 10));
        } else if (what.startsWith("loot")) loot(Integer.parseInt(what.substring(4)), hero.x + 620, hero.y + 70);
        else if (what.startsWith("get")) loot(Integer.parseInt(what.substring(3)), hero.x + 30, hero.y + 58); // 直接送到手上
        else if (what.startsWith("skill")) {
            knack.use(knack.take(Loot.FAN + Integer.parseInt(what.substring(5)))); // 放的就是刚揣上的这一样
        } else if (what.startsWith("dart")) { // dart0..3 揣上一样
            darts.take(Loot.STAR + what.charAt(4) - '0');
        } else if (what.equals("swing")) { // 按一下普攻
            arms.attack();
        } else if (what.startsWith("bag")) { // 揣上四样（bag4 从第五样起）
            int first = Loot.FAN + (what.length() > 3 ? what.charAt(3) - '0' : 0);
            for (int k = first; k < first + Knack.SLOTS && k <= Loot.DISC; k++) knack.take(k);
        } else if (what.equals("fly")) {
            wonders.release(hero.x, hero.y + 60);
        } else if (what.equals("rite")) {
            knack.gain(1);
            knack.eclipse();
        }
        else if (what.equals("slay")) { // 当场打倒眼前这一位
            if (titan.live) titan.hit(titan.hp, titan.x, titan.y);
            else for (Mob m : mobs) if (m.live) strike(m, 9999);
        } else if (what.equals("stare")) { // 鬼域：现在就回一次头
            scape.stare();
        } else if (what.equals("ward")) { // 照着手势来一遍：上划紧接下划
            pressJump();
            pressDown();
        } else if (what.equals("die")) {
            hearts = 1;
            shell = false;
            hero.guard = 0;
            wounded();
        }
    }
}
