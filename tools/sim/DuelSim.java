package io.github.capsopasme.decay.game;

import java.util.*;

/**
 * 芥子这一场的自检：机器人从头打到他睡着，看有没有卡住、掉出去、数字坏掉，每一招伤人多少。
 * 用法：java -cp out io.github.capsopasme.decay.game.DuelSim [打几场] [打不死=1]
 */
public final class DuelSim {
    static int bad;

    static void fail(String s) {
        bad++;
        System.out.println("不对：" + s);
    }

    static Duel fresh(long seed) {
        Skim s = new Skim(new Skim.Platform() {
            public void haptic(int k) {
            }

            public int load(String k) {
                return k.equals("learned") || k.equals("kidseen") ? 9 : 0;
            }

            public void save(String k, int v) {
            }
        }, seed, new Assets(n -> new Tex(n, 8, 8), true), n -> new Tex(n, 2048, 1024));
        s.resize(1600, 60, 0);
        s.startBout(Skim.KID);
        return (Duel) s.duel;
    }

    /** @return 打赢了没有 */
    static boolean fight(long seed, boolean god, boolean bot, float limit, Map<String, Integer> hurt, float[] out) {
        Duel d = fresh(seed);
        d.auto = bot;
        d.god = god;
        float t = 0, still = 0, lx = 0, half = 0;
        int lost = 0, fell = 0, act = -1;
        while (t < limit) {
            float wasV = d.hero.vx * d.world.side, wasX = d.hero.x * d.world.side;
            int wasS = d.hero.state;
            d.skim.update(1 / 60f);
            t += 1 / 60f;
            Hero h = d.hero;
            float x = h.x * d.world.side;
            if (x != x || h.y != h.y || d.kid.x != d.kid.x || d.kid.y != d.kid.y) {
                fail("坐标坏了 seed=" + seed + " t=" + t + " act=" + d.kid.act);
                return false;
            }
            if (d.act == Duel.FIGHT && (x < -80 || x > Yard.WIDE + 80 || h.y > 2600 || h.y < -900)) {
                fail("人跑出院子了 seed=" + seed + " t=" + t + " x=" + x + " y=" + h.y + " 招=" + d.kid.act);
                return false;
            }
            if (d.kid.state == Kid.FIGHT && (d.kid.x < -200 || d.kid.x > Yard.WIDE + 200 || d.kid.y > 2600 || d.kid.y < -900)) {
                fail("他跑出院子了 seed=" + seed + " t=" + t + " x=" + d.kid.x + " y=" + d.kid.y + " 招=" + d.kid.act);
                return false;
            }
            if (d.lost != lost) {
                hurt.merge(d.lastHurt, d.lost - lost, Integer::sum);
                lost = d.lost;
                if (System.getenv("TRACE") != null) System.out.printf("%.1f %s 招%d 人(%.0f,%.0f) v%.0f 态%d 指(%.0f %.2f) 往%.1f 逃%.2f%n", t, d.lastHurt, d.kid.act, x, h.y, wasV, wasS, d.kid.fingerX, d.kid.fingerT, d.steer, wasX - d.kid.fingerX);
            }
            if (d.kid.stage == 1 && half == 0) half = d.fought;
            if (d.kid.act == act && d.act == Duel.FIGHT) still += 1 / 60f;
            else still = 0;
            act = d.kid.act;
            if (still > (act == Kid.PANIC ? 150 : 16)) {
                fail("卡在一招里 seed=" + seed + " 招=" + act + " t=" + t + " 招内 " + d.kid.t);
                return false;
            }
            if (d.act == Duel.END && d.cut > 3 && (h.y > 30 || Math.abs(x - d.kid.x) > 300)) { // 收场时两个人得在一块儿
                fail("收场的时候人不在他跟前 seed=" + seed + " x=" + x + " y=" + h.y + " 他 x=" + d.kid.x);
                return false;
            }
            if (d.act == Duel.RESULT) break;
        }
        out[0] += d.fought;
        out[1] += d.lost;
        out[2] += d.fell;
        out[3] += half;
        return d.act == Duel.RESULT;
    }

    /** 真往屏幕上乱点乱划：会挨打会散，也会点到暂停、退出去再进来 */
    static void mash(long seed, float seconds) {
        Duel d = fresh(seed);
        Skim s = d.skim;
        Random r = new Random(seed);
        float[] fx = new float[4], fy = new float[4], vx = new float[4], vy = new float[4], left = new float[4];
        int fell = 0, out = 0, paused = 0, most = 0, stage = 0;
        for (float t = 0; t < seconds; t += 1 / 60f) {
            for (int i = 0; i < 4; i++) {
                if (left[i] > 0) {
                    left[i] -= 1 / 60f;
                    if (left[i] <= 0) s.up(i);
                    else s.move(i, fx[i] += vx[i] / 60, fy[i] += vy[i] / 60);
                } else if (r.nextFloat() < 0.05f) {
                    boolean stick = r.nextFloat() < 0.45f, key = r.nextFloat() < 0.6f;
                    int b = r.nextInt(6);
                    fx[i] = stick ? 100 + 500 * r.nextFloat() : key ? 1600 - Duel.BUTTON_X[b] : 700 + 900 * r.nextFloat();
                    fy[i] = stick ? 300 + 400 * r.nextFloat() : key ? Duel.BUTTON_Y[b] : 720 * r.nextFloat();
                    vx[i] = r.nextFloat() < 0.5f ? 0 : 1600 * (r.nextFloat() - 0.5f);
                    vy[i] = r.nextFloat() < 0.6f ? 0 : 1600 * (r.nextFloat() - 0.5f);
                    left[i] = 0.03f + 0.6f * r.nextFloat();
                    s.down(i, fx[i], fy[i]);
                }
            }
            s.update(1 / 60f);
            if (s.paused) {
                paused++;
                if (r.nextFloat() < 0.02f) s.back();
            }
            if (s.phase != Skim.DUEL) { // 点到退出了：跑酷那边走两步，再回来
                out++;
                for (int i = 0; i < 4; i++) left[i] = 0;
                s.begin(20, r.nextInt(12), -1, true);
                for (int k = 0; k < 600; k++) s.update(1 / 60f);
                if (s.hero.x != s.hero.x || s.hero.y != s.hero.y) fail("从小院出来以后跑酷坏了 seed=" + seed);
                s.startBout(Skim.KID);
                d = (Duel) s.duel;
            }
            Hero h = d.hero;
            float x = h.x * d.world.side;
            if (x != x || h.y != h.y || d.kid.x != d.kid.x || d.kid.y != d.kid.y) {
                fail("乱划：坐标坏了 seed=" + seed + " t=" + t);
                return;
            }
            if (d.act == Duel.FIGHT && (x < -120 || x > Yard.WIDE + 120 || h.y > 2600 || h.y < -900)) {
                fail("乱划：人跑出院子了 seed=" + seed + " t=" + t + " x=" + x + " y=" + h.y);
                return;
            }
            if (d.fell > most) most = d.fell;
            if (d.kid.stage > stage) stage = d.kid.stage;
        }
        System.out.println("乱划 " + (int) seconds + " 秒：散了 " + most + " 回，点到暂停 " + paused / 60 + " 秒，退出去 " + out + " 回，打到第 " + (stage + 1) + " 段");
    }

    public static void main(String[] a) {
        int n = a.length > 0 ? Integer.parseInt(a[0]) : 6, won = 0;
        boolean god = a.length < 2 || a[1].equals("1");
        Map<String, Integer> hurt = new TreeMap<>();
        float[] sum = new float[4];
        for (int i = 0; i < n; i++) {
            float[] one = new float[4];
            boolean w = fight(100 + i * 7, god, true, 900, hurt, one);
            if (w) won++;
            for (int k = 0; k < 4; k++) sum[k] += one[k];
            System.out.printf("第 %d 场：%s，%.0f 秒（前半 %.0f），挨了 %.0f 下，散了 %.0f 回%n", i + 1, w ? "打赢" : "没打完", one[0], one[3], one[1], one[2]);
        }
        System.out.println("各招伤人：" + hurt);
        System.out.printf("平均 %.0f 秒，挨 %.1f 下%n", sum[0] / n, sum[1] / n);
        if (god && won < n) fail("有打不完的");
        fight(5, true, false, 120, new TreeMap<>(), new float[4]); // 站着不动两分钟，也不能坏
        for (int i = 0; i < 6; i++) { // 不躲也不还手，散了又聚
            Map<String, Integer> m = new TreeMap<>();
            float[] o = new float[4];
            fight(31 + i, false, false, 90, m, o);
            System.out.printf("站着不动 90 秒：挨 %.0f 下，散 %.0f 回 %s%n", o[1], o[2], m);
        }
        for (int i = 0; i < 6; i++) mash(400 + i, 240);
        System.out.println(bad == 0 ? "通过" : "没通过：" + bad);
        if (bad > 0) System.exit(1);
    }
}
