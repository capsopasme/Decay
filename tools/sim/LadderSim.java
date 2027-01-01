package io.github.capsopasme.decay.game;

import java.util.*;
import java.util.concurrent.*;

/**
 * 一重一重往上的难度自检：{@link Trials} 里每样路、每一重各跑几分钟，两种机器人——一种什么都提前知道（过不去就是这条路本身是死的），
 * 一种要露底以后过 0.24 秒才反应得过来（像个手快的人）。再按整局的铺法，一重一重量每分钟要挨几下。
 * java ... LadderSim [每样几分钟] [只看哪一样]
 */
public final class LadderSim {
    private static final Skim.Platform NONE = new Skim.Platform() {
        public void haptic(int strength) {
        }

        public int load(String key) {
            return 0;
        }

        public void save(String key, int value) {
        }
    };
    private static final Assets.Loader BLANK = n -> new Tex(n, 256, 256);
    private static final Assets ASSETS = new Assets(BLANK, true);
    static final float SQUINT = 0.24f;

    /** {伤, 掉}，每分钟 */
    private static float[] run(int only, int tier, float squint, int minutes, Map<String, Integer> why) {
        float hurt = 0, fell = 0, chain = 0, met = 0;
        for (int seed = 1; seed <= minutes; seed++) {
            Skim s = new Skim(NONE, seed * 97L + only * 7 + tier, ASSETS, BLANK);
            s.bare = true;
            float lived = Ordeal.since(tier) + 2;
            s.begin(lived, 0, only, true);
            s.course.noFoes = true;
            s.pilot.squint = squint;
            float still = 0;
            int w = 0, f = 0;
            for (float t = 0; t < 60; t += 1 / 60f) {
                s.hearts = Skim.START;
                s.lived = lived; // 钉在这一重上
                s.update(1 / 60f);
                if (!Float.isFinite(s.hero.x + s.hero.y + s.hero.vx + s.hero.vy + s.camY + s.zoom)) throw new IllegalStateException("数值跑飞了：路" + only + " 重" + tier);
                still = s.hero.vx < 20 && s.hero.state != Runner.RISEN ? still + 1 / 60f : 0;
                if (still > 3) throw new IllegalStateException("卡住不动了：路" + only + " 重" + tier + " 种子" + seed);
                if (why != null && (s.wounds != w || s.falls != f)) {
                    w = s.wounds;
                    f = s.falls;
                    synchronized (why) {
                        why.merge("路" + s.course.kindAt(s.hero.x) + " " + s.cause, 1, Integer::sum);
                    }
                }
            }
            hurt += s.wounds;
            fell += s.falls;
            chain = Math.max(chain, s.longest);
            met += s.cleared;
        }
        return new float[]{hurt / minutes, fell / minutes, chain, met / minutes};
    }

    public static void main(String[] a) throws Exception {
        int minutes = a.length > 0 ? Integer.parseInt(a[0]) : 4, one = a.length > 1 ? Integer.parseInt(a[1]) : -1, bad = 0;
        String[] name = {"飞矢", "梅花桩", "惊晶", "疾风带", "岔路", "浮隙", "星环", "惊桥", "晶浪", "急板", "混编"};
        int[] tiers = {2, 4, 6, 8, 11};
        ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Future<String>> lines = new ArrayList<>();
        int[] fail = new int[1];
        for (int k = 0; k < Trials.KINDS; k++) {
            if (one >= 0 && one != k) continue;
            final int kind = k;
            lines.add(pool.submit(() -> {
                StringBuilder b = new StringBuilder(name[kind]);
                Map<String, Integer> why = new TreeMap<>();
                for (int tier : tiers) {
                    float[] p = run(Trials.FIRST + kind, tier, 0, minutes, why), q = run(Trials.FIRST + kind, tier, SQUINT, minutes, null);
                    b.append(String.format("  | 重%-2d 全知 伤%.1f掉%.1f 人 伤%.1f掉%.1f", tier, p[0], p[1], q[0], q[1]));
                    if (p[0] + p[1] > 4.5f || q[0] + q[1] > 9) synchronized (fail) {
                        fail[0]++;
                        b.append(" ←");
                    }
                }
                return b + "  " + why;
            }));
        }
        for (Future<String> f : lines) System.out.println(f.get());
        bad += fail[0];
        if (one < 0) { // 大地势上添了料以后也得过得去
            String[] form = {"深谷", "登高", "飞峡", "连环浪坡", "幽洞"};
            List<Future<String>> more = new ArrayList<>();
            for (int k = Course.PLUNGE; k < Course.ALL; k++) {
                final int kind = k;
                more.add(pool.submit(() -> {
                    StringBuilder b = new StringBuilder(form[kind - Course.PLUNGE]);
                    for (int tier : new int[]{4, 8, 11}) {
                        float[] q = run(kind, tier, SQUINT, minutes, null);
                        b.append(String.format("  | 重%-2d 人 伤%.1f掉%.1f", tier, q[0], q[1]));
                        if (q[0] + q[1] > 9) synchronized (fail) {
                            fail[0]++;
                            b.append(" ←");
                        }
                    }
                    return b.toString();
                }));
            }
            for (Future<String> f : more) System.out.println(f.get());
            bad = fail[0];
        }
        if (one < 0) {
            Map<String, Integer> why = new TreeMap<>();
            List<Future<float[]>> whole = new ArrayList<>();
            for (int tier = 0; tier <= 12; tier++) {
                final int n = tier;
                whole.add(pool.submit(() -> run(-1, n, SQUINT, minutes * 2, why)));
            }
            for (int tier = 0; tier <= 12; tier++) {
                float[] q = whole.get(tier).get();
                System.out.printf("整局第 %d 重（%s）：每分钟伤 %.2f 掉 %.2f，最多连过 %.0f 道，每分钟 %.0f 道坎%n", tier, Ordeal.name(tier), q[0], q[1], q[2], q[3]);
            }
            why.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(24).forEach(e -> System.out.println("  " + e.getKey() + "  " + e.getValue()));
        }
        pool.shutdown();
        if (bad > 0) {
            System.out.println("有 " + bad + " 处太狠了");
            System.exit(1);
        }
        System.out.println("通过");
    }
}
