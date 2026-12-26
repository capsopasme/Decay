package io.github.capsopasme.decay.game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 《百岁》的逻辑测试：不画画面，让机器人一世一世地跑。
 * 用法: java -cp out io.github.capsopasme.decay.game.LifeSim [跑几世]
 * 看三样：数值有没有跑飞；每种套路单独拿出来，好手过不过得去；从生手到好手，各能活几岁。
 */
public final class LifeSim {
    static final float DT = 1 / 120f;

    static final Assets ART = new Assets(n -> new Tex(n, 256, 256), true);

    static Life life(long seed) {
        Life g = new Life(new Life.Platform() {
            public void haptic(int strength) {
            }

            public int load(String key) {
                return key.equals("learned") ? 1 : key.equals("best") ? 60 : 0;
            }

            public void save(String key, int value) {
            }
        }, seed, ART);
        g.bare = true;
        return g;
    }

    static void sane(Life g) {
        Runner h = g.hero;
        float sum = h.x + h.y + h.vx + h.vy + g.months;
        for (float v : h.rig.p) sum += v;
        if (Float.isNaN(sum) || Float.isInfinite(sum)) throw new AssertionError("数值跑飞 state=" + h.state);
        if (Math.abs(h.y) > 6000) throw new AssertionError("飞出天外 y=" + h.y + " state=" + h.state);
    }

    /** 跑一世，返回活了几岁；hits 记死因 */
    static float[] one(long seed, float lag, float slip, float most, java.util.Map<String, Integer> why) {
        Life g = life(seed);
        g.start();
        g.auto = true;
        bot(g).lag = lag;
        bot(g).slip = slip;
        float t = 0;
        while (g.phase == Life.PLAY && t < most) {
            int was = g.age();
            g.update(DT);
            for (int k = 0; k < 4; k++) if (was < 25 + k * 25 && g.age() >= 25 + k * 25) {
                mark[k] += t;
                marks[k]++;
            }
            sane(g);
            t += DT;
        }
        if (g.phase != Life.PLAY) why.merge(g.cause, 1, Integer::sum);
        return new float[]{g.months / 12, t, g.longest, g.reaped, g.nights};
    }

    static float[] mark = new float[4];
    static int[] marks = new int[4];

    static Bot bot(Life g) {
        try {
            java.lang.reflect.Field f = Life.class.getDeclaredField("bot");
            f.setAccessible(true);
            return (Bot) f.get(g);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public static void main(String[] a) {
        int runs = a.length > 0 ? Integer.parseInt(a[0]) : 20;
        // 一、每种套路单独跑：好手每分钟挨几下
        System.out.println("套路            每分钟挨打（难度 0.1 / 0.7 / 1.3）");
        for (int k = 0; k < Fate.KINDS && a.length < 2; k++) {
            StringBuilder s = new StringBuilder(String.format("%-12s", Fate.NAMES[k]));
            for (float hot : new float[]{0.1f, 0.7f, 1.3f}) {
                float time = 0;
                int hits = 0;
                java.util.Map<String, Integer> why = new java.util.TreeMap<>();
                for (int r = 0; r < 4; r++) {
                    Life g = life(100 + r);
                    bot(g).lag = Float.parseFloat(System.getProperty("lag", "0.05"));
                    bot(g).slip = Float.parseFloat(System.getProperty("slip", "0"));
                    g.begin(0, k, true);
                    g.lived = hot <= 0.5f ? 480 * hot : 240 + 320 * (hot - 0.5f);
                    float lived = g.lived;
                    int was = g.souls;
                    for (float t = 0; t < 45; t += DT) {
                        g.months = Math.min(g.months, 5);
                        g.lived = lived;
                        g.bite = 0;
                        g.update(DT);
                        sane(g);
                        if (g.phase != Life.PLAY) throw new AssertionError("不该死");
                        if (g.souls < was) {
                            hits++;
                            why.merge(g.lastWound, 1, Integer::sum);
                        }
                        g.souls = was = 3;
                        time += DT;
                    }
                }
                s.append(String.format(Locale.ROOT, "  %5.1f %-34s", hits / (time / 60), why));
                if (System.getProperty("slip") == null && hits / (time / 60) > 7) throw new AssertionError("「" + Fate.NAMES[k] + "」这一段好手也过不去：" + s);
            }
            System.out.println(s);
        }
        // 二、各种手艺各跑若干世
        for (float[] who : new float[][]{{0.03f, 0.01f}, {0.08f, 0.05f}, {0.12f, 0.12f}, {0.18f, 0.25f}}) {
            List<Float> age = new ArrayList<>();
            float time = 0, chain = 0, nights = 0;
            java.util.Map<String, Integer> why = new java.util.TreeMap<>();
            for (int i = 0; i < runs; i++) {
                float[] r = one(i * 7 + 1, who[0], who[1], 900, why);
                age.add(r[0]);
                time += r[1];
                chain += r[2];
                nights += r[4];
            }
            StringBuilder when = new StringBuilder();
            for (int k = 0; k < 4; k++) when.append(String.format(Locale.ROOT, " %d岁@%.0fs(%d)", 25 + k * 25, mark[k] / Math.max(1, marks[k]), marks[k]));
            mark = new float[4];
            marks = new int[4];
            Float[] s = age.toArray(new Float[0]);
            Arrays.sort(s);
            System.out.printf(Locale.ROOT, "反应 %.2fs 失手 %.0f%%：岁数 中位 %.0f（%.0f~%.0f），平均每世 %.0f 秒，最长连斩 %.0f，入夜 %.1f 次，死因 %s%n      %s%n",
                    who[0], who[1] * 100, s[s.length / 2], s[0], s[s.length - 1], time / runs, chain / runs, nights / runs, why, when);
        }
    }
}
