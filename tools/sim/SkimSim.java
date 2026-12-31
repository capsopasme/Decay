package io.github.capsopasme.decay.game;

import java.util.Map;
import java.util.TreeMap;

/**
 * 《掠影》自检：不画画面，让机器人跑。
 * java ... SkimSim [局数] [每局秒数]：每种路、每样敌人各出了几回岔子；数值跑飞、卡死、哪段路根本过不去都会以非零退出。
 */
public final class SkimSim {
    private static final Skim.Platform NONE = new Skim.Platform() {
        public void haptic(int strength) {
        }

        public int load(String key) {
            return 0;
        }

        public void save(String key, int value) {
        }
    };

    private static Assets assets;

    private static Skim fresh(long seed) {
        Assets.Loader l = n -> new Tex(n, 256, 256);
        if (assets == null) assets = new Assets(l, true);
        Skim s = new Skim(NONE, seed, assets, l);
        s.bare = true;
        return s;
    }

    private static void check(Skim s, String where) {
        if (!Float.isFinite(s.hero.x + s.hero.y + s.hero.vx + s.hero.vy + s.camY + s.zoom)) throw new IllegalStateException("数值跑飞了：" + where);
    }

    private static String road(int k) {
        return k == -1 ? "场子" : k == -2 ? "小怪" : "路" + k;
    }

    /** 精英和头目：从抬手到打着人至少该有多久；两下之间至少隔多久 */
    private static final float TELL = 1.0f, APART = 0.95f;

    private static int tells() {
        int bad = 0;
        String[] who = {"戟卫", "镰", "石狮", "碑傀", "月蛾", "骸", "天环", "甲皇", "熔钟", "偶师", "渡雷", "书吏", "霜蠕", "剑魔"};
        int elites = Mob.KINDS - Mob.WARDEN;
        for (int k = 0; k < who.length; k++) {
            float least = 9, apart = 9;
            Map<String, Integer> why = new TreeMap<>();
            int hits = 0, wounds = 0, dodges = 0;
            String quick = "", close = "", before = "";
            for (float lived : new float[]{5, 60, 240, 420}) for (int seed = 1; seed <= 3; seed++) {
                Skim s = fresh(seed * 17 + k);
                s.begin(lived, 0, 0, true);
                s.course.stage = s.course.noFoes = true;
                java.util.Set<String> seen = new java.util.HashSet<>();
                float last = -9, from = -9;
                float[] b = new float[4];
                int act = -1;
                for (float t = 0; t < 75; t += 1 / 60f) {
                    s.hearts = Skim.START;
                    boolean there = k >= elites ? s.titan.live : s.elite();
                    if (t > 5.5f && !there) {
                        s.summon(k < elites ? "mob" + (Mob.WARDEN + k) : "boss" + (k - elites));
                        if (k >= elites) s.titan.angry = seed == 3;
                    }
                    if (s.boss()) s.titan.hp = Math.max(s.titan.hp, seed == 3 ? 40 : s.titan.most * 3 / 4); // 别打死了，让它多使几招
                    for (Mob m : s.mobs) if (m.live) m.hp = 999;
                    int w0 = s.wounds;
                    s.update(1 / 60f);
                    if (s.wounds > w0) {
                        int a = s.titan.live ? s.titan.act : -9;
                        for (Mob m : s.mobs) if (m.live) a = m.act;
                        why.merge("招" + a + " " + s.cause, 1, Integer::sum);
                    }
                    if (s.boss() && s.titan.act >= 0 && s.titan.at < 0.02f) from = s.time - s.titan.at;
                    for (Mob m : s.mobs) if (m.live && m.kind >= Mob.WARDEN) act = m.act;
                    for (Peril p : s.perils) {
                        if (!p.live || p.back || p.kind < Peril.FIRE || !p.box(0, s.hero.x, s.road, b) || b[0] > s.hero.x + 20 || b[2] < s.hero.x - 20) continue;
                        if (!seen.add(System.identityHashCode(p) + "@" + p.born)) continue;
                        float lead = s.time - p.born + (p.kind == Peril.FIRE ? k >= elites ? 0.62f : 1.0f : p.kind == Peril.MOON ? 1.0f : p.kind == Peril.SNOW ? 1.0f : 0);
                        String what = "招" + (s.titan.live ? s.titan.act : act) + " peril" + p.kind;
                        if (lead < least) {
                            least = lead;
                            quick = what;
                        }
                        boolean row = p.kind == Peril.PILLAR && p.note >= Peril.BLADES && s.time - last < 0.3f; // 地里长出来的一排挨着几根，跳一下就过，算一下
                        if (s.time - last > 0.05f && !row && s.time - last < apart) {
                            apart = s.time - last;
                            close = before + "→" + what;
                        }
                        last = s.time;
                        before = what;
                        hits++;
                    }
                    if (s.boss() && s.titan.dashing() && s.titan.box(0, s.hero, b) && b[0] < s.hero.x + 20 && b[2] > s.hero.x - 20 && seen.add("dash" + from)) {
                        least = Math.min(least, s.time - from);
                        apart = Math.min(apart, s.time - last);
                        last = s.time;
                        hits++;
                    }
                }
                wounds += s.wounds;
                dodges += s.dodges;
            }
            boolean ok = least >= TELL && apart >= APART && hits > 20;
            System.out.printf("%s：出手 %d 回，抬手到打着人最短 %.2f 秒（%s），两下最近隔 %.2f 秒（%s），机器人挨了 %d 下，闪避镜头 %d 回 %s%s%n", who[k], hits, least, quick, apart, close, wounds, dodges, why, ok ? "" : "  ← 太急");
            if (!ok) bad++;
        }
        return bad;
    }

    /** 首领模式：单挑十位和十连战，每一样都得打得完 */
    private static int modes() {
        int bad = 0;
        String[] name = {"单挑月蛾", "单挑骸", "单挑天环", "单挑甲皇", "单挑熔钟", "单挑偶师", "单挑渡雷", "单挑书吏", "单挑霜蠕", "单挑剑魔", "十连战"};
        for (int k = 0; k < name.length; k++) {
            Skim s = fresh(500 + k * 13L);
            s.begin(0, -1, -1, true);
            s.summon("mode" + k);
            float t = 0;
            int casts = 0;
            for (; t < 1500 && s.phase != Skim.WON; t += 1 / 60f) {
                s.hearts = Skim.START;
                s.update(1 / 60f);
                check(s, name[k]);
                if (s.knack.ready() && t % 4 < 0.02f) s.knack.use();
                if (s.knack.canEclipse() && s.boss()) {
                    s.knack.eclipse();
                    casts++;
                }
            }
            boolean ok = s.phase == Skim.WON;
            System.out.printf("%s：%s，用时 %.0f 秒，大招 %d 回，闪避镜头 %d 回，掉下去 %d 回%n", name[k], ok ? "打赢了" : "没打完  ← 过不去", t, casts, s.dodges, s.falls);
            if (!ok) bad++;
        }
        return bad;
    }

    /** 六样坐骑和十样技能、四种飞行道具、护体死气轮着来：不许跑飞、不许卡住 */
    private static void extras() {
        for (int k = 0; k < Loot.RIDES; k++) {
            Skim s = fresh(900 + k * 7L);
            s.begin(90, -1, -1, true);
            int rides = 0, casts = 0, arms = 0, wards = 0;
            float still = 0, next = 2;
            for (float t = 0; t < 120; t += 1 / 60f) {
                s.hearts = Skim.START;
                if (s.ride.kind < 0 && t % 13 < 1 / 60f && t > 1) {
                    s.summon("ride" + k);
                    rides++;
                }
                if (t > next) {
                    s.summon("skill" + casts % Loot.SKILLS);
                    casts++;
                    if (casts % 5 == 0) s.summon("fly");
                    next += 3.3f;
                }
                if (s.ride.kind < 0 && t % 9 < 1 / 60f) s.summon("dart" + arms++ % Loot.DARTS);
                if (t % 2.6f < 1 / 60f && s.ward.raise()) wards++;
                s.update(1 / 60f);
                check(s, "坐骑" + k);
                still = s.hero.vx < 20 && s.hero.state != Runner.RISEN && s.knack.rite < 0 ? still + 1 / 60f : 0;
                if (still > 3) throw new IllegalStateException("卡住不动了：坐骑" + k + " 在 " + t + " 秒");
            }
            System.out.printf("坐骑%d：骑了 %d 回，放技能 %d 回，飞行道具扔出 %d 发（打中 %d），护体 %d 回，弹回火弹 %d，挨 %d 下，掉 %d 回%n", k, rides, casts, s.darts.thrown, s.darts.struck, wards, s.arcana.reflected, s.wounds, s.falls);
        }
    }

    /** 跑远了坐标要往回挪一大截（{@link Skim} 里的 rebase）：飞着跨过那道线，一步都不许忽然窜出去 */
    private static int crossing() {
        int bad = 0;
        String[] name = {"鹤翼", "御剑", "墨龙", "踏雁", "云鲲"};
        for (int k = 0; k < Loot.FLIGHTS; k++) {
            Skim s = fresh(5 + k);
            s.begin(60, 0, 0, true);
            s.course.noFoes = true;
            boolean on = false;
            float worst = 0;
            double from = 0;
            for (float t = 0; t < 60; t += 1 / 60f) {
                s.hearts = Skim.START;
                if (!on && s.hero.x > 21500 && s.hero.grounded) {
                    on = true;
                    from = s.run;
                    s.summon("soar" + k);
                }
                double r = s.run;
                s.update(1 / 60f);
                check(s, "飞过那道线");
                if (on) worst = Math.max(worst, (float) (s.run - r));
                if (on && !s.soar.on() && s.run > from + 200) break;
            }
            boolean ok = on && worst < 60;
            System.out.printf("%s飞过归零线：一步最远 %.1f%s%n", name[k], worst, ok ? "" : "  ← 窜出去了");
            if (!ok) bad++;
        }
        return bad;
    }

    /** 自己飞的几样：机器人开着和人乱划着各飞几回，换层、扇翅、按住、半道换坐骑；不许跑飞、卡住、飞没了影 */
    private static void flights() {
        String[] name = {"鹤翼", "御剑", "墨龙", "踏雁", "云鲲"};
        for (int k = 0; k < Loot.FLIGHTS; k++) for (int hand = 0; hand < 2; hand++) {
            Skim s = fresh(1300 + k * 11L + hand);
            s.begin(hand == 0 ? 60 : 300, -1, -1, true);
            s.auto = hand == 0;
            java.util.Random r = new java.util.Random(77 + k);
            int flown = 0, flaps = 0;
            float still = 0, top = 0, aloft = 0;
            for (float t = 0; t < 150; t += 1 / 60f) {
                s.hearts = Skim.START;
                if (t % 12 < 1 / 60f && t > 1) {
                    s.summon("soar" + k);
                    flown++;
                }
                if (t % 37 < 1 / 60f && t > 20) s.summon("ride" + (flaps % Loot.RIDES)); // 飞着的时候换坐骑
                if (r.nextInt(30) == 0) {
                    s.summon(r.nextInt(3) == 0 ? "dn" : r.nextBoolean() ? "up" : "hold");
                    flaps++;
                }
                if (t % 29 < 1 / 60f && t > 9) s.summon("soar" + (k + 1) % Loot.FLIGHTS); // 换另一样
                s.update(1 / 60f);
                check(s, name[k]);
                if (s.soar.on()) {
                    aloft += 1 / 60f;
                    float g = s.road.hill(s.hero.x);
                    if (g > Road.NONE) top = Math.max(top, s.hero.y - g);
                }
                if (!s.soar.on() && s.hero.aero != 0 && s.hero.state != Runner.DEAD) throw new IllegalStateException(name[k] + "收了劲还在 " + t);
                still = s.hero.vx < 20 && s.hero.state != Runner.RISEN && s.knack.rite < 0 ? still + 1 / 60f : 0;
                if (still > 3) throw new IllegalStateException("卡住不动了：" + name[k] + " 在 " + t + " 秒");
            }
            if (top > 1600) throw new IllegalStateException(name[k] + "飞没了影：离地 " + top);
            System.out.printf("%s（%s）：起飞 %d 回，在天上 %.0f 秒，最高离地 %.0f，挨 %d 下，掉 %d 回%n", name[k], hand == 0 ? "机器人" : "乱划", flown, aloft, top, s.wounds, s.falls);
        }
    }

    public static void main(String[] a) {
        int games = a.length > 0 ? Integer.parseInt(a[0]) : 20, bad = 0;
        float seconds = a.length > 1 ? Float.parseFloat(a[1]) : 180;
        // 一、每一种路单拎出来，三档难度各跑一分钟
        for (int k = 0; k < Course.ALL; k++) {
            StringBuilder line = new StringBuilder(String.format("路%-3d", k));
            for (float lived : new float[]{5, 90, 240, 420}) { // 420 秒时已经是顶速
                int hurt = 0, fell = 0;
                float minutes = 0;
                for (int seed = 1; seed <= 3; seed++) {
                    Skim s = fresh(seed * 31 + k);
                    s.begin(lived, 0, k, true);
                    s.course.noFoes = true;
                    float x = s.hero.x, still = 0;
                    for (float t = 0; t < 60; t += 1 / 60f) {
                        s.hearts = Skim.START;
                        s.update(1 / 60f);
                        check(s, "路" + k);
                        still = s.hero.vx < 20 && s.hero.state != Runner.RISEN ? still + 1 / 60f : 0;
                        if (still > 3) throw new IllegalStateException("卡住不动了：路" + k + " 种子 " + seed);
                    }
                    hurt += s.wounds;
                    fell += s.falls;
                    minutes++;
                }
                line.append(String.format("  | 难度%3.0f秒：每分钟伤 %.1f 掉 %.1f", lived, hurt / minutes, fell / minutes));
                if ((hurt + fell) / minutes > 9) bad++;
            }
            System.out.println(line);
        }
        // 荡环不用按任何键也得一环接一环过去
        for (float lived : new float[]{5, 90, 240, 420}) {
            int hurt = 0, fell = 0;
            for (int seed = 1; seed <= 3; seed++) {
                Skim s = fresh(seed * 53);
                s.begin(lived, 0, 25, true);
                s.course.noFoes = true;
                s.auto = false;
                for (float t = 0; t < 30; t += 1 / 60f) {
                    s.hearts = Skim.START;
                    s.update(1 / 60f);
                    check(s, "荡环不按键");
                }
                hurt += s.wounds;
                fell += s.falls;
            }
            System.out.printf("荡环不按键 难度%3.0f秒：伤 %d 掉 %d%n", lived, hurt, fell);
            if (hurt + fell > 0) bad++;
        }
        // 二、完整地跑
        Map<String, Integer> why = new TreeMap<>();
        double metres = 0, spent = 0;
        int wounds = 0, falls = 0, slain = 0, felled = 0;
        for (int i = 0; i < games; i++) {
            Skim s = fresh(1000 + i * 77L);
            s.begin(0, -1, -1, true);
            int w = 0, f = 0;
            for (float t = 0; t < seconds; t += 1 / 60f) {
                s.hearts = Math.max(1, s.hearts);
                s.update(1 / 60f);
                check(s, "整局 " + i);
                if (s.wounds != w || s.falls != f) {
                    w = s.wounds;
                    f = s.falls;
                    why.merge(road(s.course.kindAt(s.hero.x)) + " " + s.cause + (s.titan.live ? " 头目" + s.titan.kind : ""), 1, Integer::sum);
                }
                if (s.knack.ready() && s.time % 5 < 0.02f) s.knack.use();
            }
            metres += s.metres();
            spent += seconds;
            wounds += s.wounds;
            falls += s.falls;
            slain += s.slain;
            felled += s.felled;
        }
        System.out.printf("整局 %d x %.0f 秒：每分钟伤 %.2f 掉 %.2f，每局 %.0f 米、击破 %.1f、头目 %.1f%n", games, seconds, wounds * 60 / spent, falls * 60 / spent, metres / games, felled / (double) games, slain / (double) games);
        why.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(24).forEach(e -> System.out.println("  " + e.getKey() + "  " + e.getValue()));
        bad += tells();
        bad += modes();
        extras();
        flights();
        bad += crossing();
        if (slain == 0) {
            System.out.println("一个头目都没打下来");
            bad++;
        }
        if (bad > 0) {
            System.out.println("有 " + bad + " 处过不去");
            System.exit(1);
        }
        System.out.println("通过");
    }
}
