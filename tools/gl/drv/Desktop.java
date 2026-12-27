package io.github.capsopasme.decay.app;
import android.content.res.AssetManager;
import io.github.capsopasme.decay.game.*;
import java.io.*;
public final class Desktop {
    static GlGfx g;
    public static int draws() { return g.statDraws; }
    public static void run(String[] a) throws Exception {
        int k = 1; for (String s : a) if (s.startsWith("sc=")) k = Integer.parseInt(s.substring(3));
        int W = 1600 * k, H = 720 * k; final int q = k; desk.Desk d = new desk.Desk(W, H, 4); AssetManager am = new AssetManager(new File(System.getProperty("art"))); g = new GlGfx(am); g.initGl();
        Host.frames(g, n -> GlGfx.loadCpu(am, n), () -> g.beginFrame(W, H, q), f -> { g.endFrame(); if (f == null) return; try (OutputStream o = new FileOutputStream(f, f.endsWith(".pipe"))) { o.write(("P6 " + W + " " + H + " 255\n").getBytes()); o.write(d.read()); } catch (IOException e) { throw new RuntimeException(e); } }, a);
    }
}
