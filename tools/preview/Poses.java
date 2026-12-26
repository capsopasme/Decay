package io.github.capsopasme.decay.game;

/** 姿势放大表：把一组姿势并排画在一张图上，专门用来看轮廓好不好看 */
public final class Poses {
    /** @param what run / flip / vault / cut / cast / air / 逗号连接多个 */
    public static void sheet(Gfx g, Assets as, String what, boolean cape) {
        float[][][] all = {pick(what)};
        float[][] list = all[0];
        View v = new View();
        v.base = 0;
        g.rect(0, 0, 1600, 720, 0xFFECE9E4);
        int cols = list.length <= 4 ? list.length : (list.length + 1) / 2, rows = list.length <= 4 ? 1 : 2;
        float cellW = 1600f / cols, cellH = 720f / rows, k = Math.min(cellH / 215, cellW / 215);
        for (int i = 0; i < list.length; i++) {
            Rig rig = new Rig();
            rig.solve(list[i], 0, 0);
            HeroBody body = new HeroBody(as);
            boolean run = what.startsWith("run");
            body.stir = Float.parseFloat(System.getProperty("stir", "0.1"));
            body.groundInk = run ? 1 : 0;
            for (int s = 0; s < 150; s++) body.step(rig, 720, run ? 0 : -100, 0.3f, s / 120f, true);
            g.save();
            g.translate(cellW * (i % cols + 0.52f), cellH * (i / cols + 0.92f));
            g.affine(k, 0, 0, k, 0, 0);
            g.line(-90, 0, 90, 0, 1, 0x60000000);
            v.time = v.clock = 1.25f;
            if (cape) body.draw(g, v, rig);
            else body.bare(g, v, rig);
            g.restore();
            g.text(String.valueOf(i), cellW * (i % cols) + 8, cellH * (i / cols) + 26, 22, 0xFFC02020, Gfx.LEFT);
        }
    }

    private static float[][] pick(String what) {
        if (what.startsWith("run")) {
            float[][] r = new float[8][];
            for (int i = 0; i < 8; i++) {
                r[i] = new float[Pose.COUNT];
                Pose.run(i / 8f * M.TAU, 76, 0, 0, r[i]);
            }
            return r;
        }
        switch (what) {
            case "walk": {
                float[][] r = new float[8][Pose.COUNT];
                for (int i = 0; i < 8; i++) Pose.walk(i / 8f * M.TAU, 60, 0, 0, r[i]);
                return r;
            }
            case "flip":
                return clip(Hero.FLIP_CLIP, 0, Hero.FLIP_TIME, 10);
            case "vault":
                return clip(Hero.VAULT_CLIP, 0, 1, 10);
            case "air":
                float[] m = Pose.LEAP.clone();
                Pose.swapLegs(m);
                return new float[][]{Pose.LEAP_PUSH, Pose.LEAP, m, Pose.LEAP_FALL, Pose.DESCEND, Pose.REACH, Pose.GLIDE,
                        Pose.WINDUP, Pose.DIVE, Pose.CLING};
            case "ground":
                return new float[][]{Pose.IDLE, Pose.STOP, Pose.SKID, Pose.SLAM, Pose.SLAM_HOLD, Pose.DASH_IN, Pose.DASH, Pose.SLIDE};
            case "cut":
                return new float[][]{Pose.FLICK_WIND, Pose.FLICK, Pose.FLICK_END, Pose.SWEEP_WIND, Pose.SWEEP,
                        Pose.SWEEP_END, Pose.SEAL, Pose.POINT, Pose.CLOSE, Pose.CATCH};
            case "cast":
                return new float[][]{Pose.HAT_WIND, Pose.HAT_THROW, Pose.HAT_END, Pose.CALL_WIND, Pose.CALL, Pose.CALL_END,
                        Pose.LOTUS_GATHER, Pose.LOTUS_BURST, Pose.LOTUS_END};
            case "ult":
                return new float[][]{Pose.RITE_OPEN, Pose.RITE_A, Pose.RITE_B, Pose.RITE_TURN, Pose.RITE_SWAP, Pose.RITE_C, Pose.ULT_HALT, Pose.ULT_STILL,
                        Pose.ULT_AIM, Pose.ULT_CUT, Pose.ULT_HOLD, Pose.ULT_SHUT};
            default:
                throw new IllegalArgumentException(what);
        }
    }

    /** 只画地形：以 (x,y) 为画面中心、按 zoom 缩放 */
    public static void chart(Gfx g, Assets as, float x, float y, float zoom) {
        World world = new World();
        Scene scene = new Scene(as);
        View v = new View();
        float w = 1600, h = 720;
        v.time = v.clock = 3.7f;
        v.camX = x - w / 2;
        v.camY = y;
        v.base = h / 2;
        scene.sunX = 1120;
        scene.sunY = 200;
        for (int i = 0; i < 60; i++) scene.mood(world.regionAt(x, y), 0.1f);
        scene.sky(g, v, w, h, 0);
        g.save();
        g.translate(w / 2 * (1 - zoom), h / 2 * (1 - zoom));
        g.affine(zoom, 0, 0, zoom, 0, 0);
        scene.look(v, w, h, zoom, w / 2, h / 2);
        scene.ground(g, v, world, 1e7f, 0, 0, false);
        scene.front(g, v, world, 1e7f, 0, 0);
        for (World.Nest n : world.nests) g.circle(v.sx(n.x, 0), v.sy(n.y + 30, 0), 16, n.kind == 0 ? 0xFFB04090 : n.kind == 1 ? 0xFF40A0D0 : 0xFF40B060);
        g.restore();
    }

    private static float[][] clip(Clip c, float a, float b, int n) {
        float[][] r = new float[n][Pose.COUNT];
        for (int i = 0; i < n; i++) c.sample(M.lerp(a, b, i / (n - 1f)), r[i]);
        return r;
    }

    private Poses() {
    }
}
