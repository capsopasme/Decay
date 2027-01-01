package io.github.capsopasme.decay.game;
import java.util.*;
/** 看画面：跑到某一刻，隔几帧存一张。参数 k=v */
public final class Host {
    static Map<String, String> o = new HashMap<>();
    static int seenDodges;
    static float f(String k, float d) { return o.containsKey(k) ? Float.parseFloat(o.get(k)) : d; }
    public static void main(String[] a) throws Exception { io.github.capsopasme.decay.app.Desktop.run(a); }
    public static void frames(Gfx g, Assets.Loader l, Runnable begin, java.util.function.Consumer<String> end, String[] a) {
        for (String s : a) { int i = s.indexOf('='); o.put(s.substring(0, i), s.substring(i + 1)); }
        if (o.containsKey("view")) { try { Class.forName("io.github.capsopasme.decay.game." + o.get("view")).getDeclaredMethod("run", Gfx.class, Assets.Loader.class, Runnable.class, java.util.function.Consumer.class, String.class).invoke(null, g, l, begin, end, o.get("out")); } catch (Exception e) { throw new RuntimeException(e); } return; }
        Skim.Platform p = new Skim.Platform() { public void haptic(int s) {} public int load(String k) { return k.equals("learned") ? (int) f("learned", 1) : k.equals("best") ? 1840 : (k.equals("kidseen") || k.equals("goreseen")) ? (f("hints", 0) > 0 ? 0 : 9) : 0; } public void save(String k, int v) {} };
        Skim s = new Skim(p, (long) f("seed", 7), new Assets(l, true), l);
        s.resize(1600, 60, 0);
        boolean title = f("title", 0) > 0;
        if (!title && f("learned", 1) == 0) { s.stayBiome = (int) f("biome", -1); s.start(); s.auto = true; }
        else if (!title) s.begin(f("lived", 20), (int) f("biome", -1), (int) f("only", -1), true);
        if (f("nobot", 0) == 1) s.auto = false;
        if (f("nofoes", 0) > 0) s.course.noFoes = true; if (f("flat", 0) > 0) { s.course.stage = true; s.course.noFoes = true; }
        String call = o.get("call"); float callAt = f("callat", 1.5f), from = f("from", 3), every = f("every", 0.5f), dt = 1 / 60f; int n = (int) f("n", 6);
        String out = o.getOrDefault("out", "/tmp/f"); boolean god = f("god", 0) > 0; int saved = 0; float t = 0, next = from; long upd = 0; int ups = 0, dr = 0, drMax = 0; boolean called = false, rited = false;
        float drawFrom = f("drawall", 0) > 0 ? f("drawfrom", 0) : 1e9f; if (o.containsKey("rec")) { rec(g, s, begin, end, call, callAt, from); return; }
        while (saved < n) {
            if (o.containsKey("rite") && !rited && t >= f("rite", 0)) { rited = true; s.summon("rite"); } if (!called && call != null && t >= callAt) { called = true; for (String c : call.split(",")) s.summon(c); }
            if (god) s.hearts = Skim.START;
            if (o.containsKey("then") && t >= f("thenat", 6) && t - 1 / 60f < f("thenat", 6)) for (String c : o.get("then").split(",")) s.summon(c);
            if (o.containsKey("pause") && t >= f("pause", 0) && !s.paused) { s.auto = false; s.sleep(); }
            long n0 = System.nanoTime(); s.update(dt); upd += System.nanoTime() - n0; ups++; t += dt;
            if (f("calm", 0) > 0) s.arms.clear(); // 不出手，好看清敌人
            tap(s, t); calls(s, t); watch(s, t);
            if (o.containsKey("slay") && t >= f("slay", 0) && t - 1 / 60f < f("slay", 0)) s.summon("slay");
            if (t >= next - 1e-4f) { begin.run(); s.render(g); end.accept(out + String.format("%03d", saved) + ".ppm"); int q = io.github.capsopasme.decay.app.Desktop.draws(); dr += q; drMax = Math.max(drMax, q); saved++; next += every; }
            else if (t >= drawFrom - 1e-4f) { begin.run(); s.render(g); }
        }
        if (o.containsKey("icon")) { icon(g, s, begin, end); return; }
        System.out.println("t=" + t + " x=" + s.hero.x + " wounds=" + s.wounds + " falls=" + s.falls + " biome=" + s.scape.here + " boss=" + s.titan.live + " hp=" + s.titan.hp + " update=" + upd / ups / 1000 + "us draws=" + dr / saved + "/" + drMax);
    }

    /** calls=名字@时刻;名字@时刻…，到点叫一次（时刻按秒） */
    static void calls(Skim s, float t) {
        String all = o.get("calls");
        if (all == null) return;
        for (String one : all.split(";")) {
            String[] p = one.split("@");
            float at = Float.parseFloat(p[1]);
            if (t >= at && t - 1 / 60f < at) s.summon(p[0]);
        }
    }

    /** trace=1：挨打、被死气挡下的时刻都报出来，好对着排镜头 */
    static int seenWounds, seenBlocks;
    static void watch(Skim s, float t) {
        if (f("trace", 0) <= 0) return;
        if (s.dodges != seenDodges) { seenDodges = s.dodges; System.out.println("dodge t=" + t); }
        if (s.wounds != seenWounds) { seenWounds = s.wounds; System.out.println("wound t=" + t); }
        if (s.blocks() != seenBlocks) { seenBlocks = s.blocks(); System.out.println("block t=" + t); }
    }

    /** tap=时刻:x:y;时刻:x:y…，到点在那儿点一下（时刻按秒） */
    static void tap(Skim s, float t) {
        String all = o.get("tap");
        if (all == null) return;
        for (String one : all.split(";")) {
            String[] p = one.split(":");
            float at = Float.parseFloat(p[0]);
            if (t >= at && t - 1 / 60f < at) {
                s.down(9, Float.parseFloat(p[1]), Float.parseFloat(p[2]));
                s.up(9);
            }
        }
    }

    /** 图标：月亮前头一道影子 */
    static void icon(Gfx g, Skim s, Runnable begin, java.util.function.Consumer<String> end) {
        begin.run(); g.openLayer(0, false);
        g.polyGrad(new float[]{0, 0, 1600, 0, 1600, 720, 0, 720}, 4, 0, 0xFF120A34, 720, 0xFF3A2478);
        float x = 800, y = 360; g.glow(x, y, 420, 0x907A5CE0, false);
        for (int i = 0; i < 26; i++) g.glow(480 + 640 * M.hash(i * 3), 720 * M.hash(i * 5 + 1), 2 + 3 * M.hash(i), 0xE0FFFFFF, false);
        float r = 200; g.circle(x, y, r, 0xFFD2C6F6); g.circle(x + 6, y - 5, r * 0.95f, 0xFFE0D6FB); g.circle(x + 13, y - 11, r * 0.87f, 0xFFECE5FD);
        for (int i = 0; i < 9; i++) { float a = i * 2.4f, d = r * 0.68f * (float) Math.sqrt((i + 0.6f) / 9); g.glow(x + M.cos(a) * d, y + M.sin(a) * d, r * (0.16f + 0.16f * M.hash(i * 3 + 1)), 0x4C9A8AD0, false); }
        View v = s.view; v.obl = s.hero.rig.oblX; v.camX = s.hero.x; v.camY = s.hero.y; v.base = 0; v.shakeX = v.shakeY = 0;
        g.save(); g.translate(x + 74, y + 178); g.affine(2.25f, 0, 0, 2.25f, 0, 0); s.body.soul.melt = 0; s.body.gone = 0; s.body.draw(g, v, s.hero.rig); g.restore();
        Lens l = new Lens(); s.scape.grey = s.scape.flash = 0; s.scape.settle(0); g.closeLayer(0, Paints.GRADE, s.scape.grade(l, 800, 360, 0, 0, 1, 1e6f, 1600, 0), s.as.noise);
        end.accept("/tmp/icon.ppm");
    }

    /** 录一段：每秒 fps 帧存成 ppm 流（交给 ffmpeg），声音另存 raw 浮点 */
    static void rec(Gfx g, Skim s, Runnable begin, java.util.function.Consumer<String> end, String call, float callAt, float from) {
        float len = f("rec", 10), t = 0; int fps = (int) f("fps", 30), sub = 60 / fps, frames = 0; boolean called = false, rited = false; String out = o.get("out");
        s.tune.build();
        float[] buf = new float[800 * 2]; java.nio.ByteBuffer bb = java.nio.ByteBuffer.allocate(buf.length * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        try (java.io.OutputStream au = new java.io.BufferedOutputStream(new java.io.FileOutputStream(out + ".f32"))) {
            for (int i = 0; t < from + len; i++) {
                if (!called && call != null && t >= callAt) { called = true; for (String c : call.split(",")) s.summon(c); }
                if (o.containsKey("rite") && !rited && t >= f("rite", 0)) { rited = true; s.summon("rite"); }
                if (f("god", 0) > 0) s.hearts = Skim.START;
                if (f("calm", 0) > 0) s.arms.clear();
                tap(s, t); calls(s, t);
                if (f("hands", 1) > 0 && s.knack.ready() && (s.boss() && i % 150 == 0 || i % 420 == 0)) s.knack.use();
                s.update(1 / 60f); t += 1 / 60f;
                if (o.containsKey("slay") && t >= f("slay", 0) && t - 1 / 60f < f("slay", 0)) s.summon("slay"); // 录像时也能打倒头目
                watch(s, t);
                s.tune.render(buf, 800);
                if (t <= from) continue;
                bb.clear(); for (float v : buf) bb.putFloat(v); au.write(bb.array());
                if (o.containsKey("mute") || i % sub != 0) continue;
                begin.run(); s.render(g); end.accept(out + ".pipe"); frames++;
            }
        } catch (java.io.IOException e) { throw new RuntimeException(e); }
        System.out.println("frames " + frames + " wounds=" + s.wounds + " falls=" + s.falls);
    }
}
