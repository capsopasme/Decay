package io.github.capsopasme.decay.game;

import java.util.Random;

/**
 * 无界面压力测试：乱按几百分钟，检查角色、布料和每一个画出来的坐标都是有限值，
 * 掉坑能复活，自动演示能把招式走全。用法: java -cp out io.github.capsopasme.decay.game.Sim [局数]
 */
public final class Sim {
    private static String where = "";

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what + "  @ " + where);
    }

    private static void finite(float... v) {
        for (float f : v) check(Float.isFinite(f), "坐标不是有限值");
    }

    /** 只校验、不画 */
    private static final class NullGfx implements Gfx {
        int depth;

        public void save() {
            depth++;
        }

        public void restore() {
            check(--depth >= 0, "restore 多于 save");
        }

        public void translate(float x, float y) {
            finite(x, y);
        }

        public void affine(float a, float b, float c, float d, float e, float f) {
            finite(a, b, c, d, e, f);
        }

        public void rect(float l, float t, float r, float b, int color) {
            finite(l, t, r, b);
        }

        public void circle(float x, float y, float r, int color) {
            finite(x, y, r);
        }

        public void glow(float x, float y, float r, int color, boolean add) {
            finite(x, y, r);
        }

        public void line(float x1, float y1, float x2, float y2, float width, int color) {
            finite(x1, y1, x2, y2, width);
        }

        public void poly(float[] xy, int n, int color) {
            for (int i = 0; i < n * 2; i++) finite(xy[i]);
        }

        public void polyGrad(float[] xy, int n, float y0, int c0, float y1, int c1) {
            finite(y0, y1);
            poly(xy, n, c0);
        }

        public void image(Tex t, float l, float top, float r, float b, int color) {
            finite(l, top, r, b);
        }

        public void tris(Tex t, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, int lift, boolean add) {
            check(xy.length >= verts * 2 && colors.length >= verts, "顶点数组太短");
            check(uv == null || uv.length >= verts * 2, "uv 数组太短");
            for (int i = 0; i < verts * 2; i++) finite(xy[i]);
            for (int i = 0; i < count; i++) check(idx[i] >= 0 && idx[i] < verts, "索引越界");
        }

        public void silhouette(int color) {
        }

        public void effect(int shader, float l, float t, float r, float b, float[] u, Tex t0, Tex t1) {
            finite(l, t, r, b);
            finite(u);
        }

        public void text(String s, float x, float y, float size, int color, int align) {
            finite(x, y, size);
        }
    }

    private static void run(Game game, float seconds) {
        for (int i = 0; i < seconds * 120; i++) game.update(1f / 120);
    }

    private static void swipe(Game game, float dx, float dy) {
        game.down(600, 400);
        game.update(1f / 120);
        game.move(600 + dx, 400 + dy);
        game.up();
        game.update(1f / 120);
    }

    private static void tap(Game game) {
        game.down(600, 400);
        game.update(1f / 120);
        game.up();
        game.update(1f / 120);
    }

    private static void expect(Game game, int state, String gesture) {
        check(game.heroState() == state, gesture + " 应出「" + Hero.NAMES[state] + "」，实际是状态 " + game.heroState());
    }

    /** 每个手势都要出对应的招式 */
    private static void gestures(Assets assets) {
        where = "手势";
        Game game = new Game(s -> {
        }, 4, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        run(game, 0.6f);
        expect(game, Hero.RUN, "开局");
        tap(game);
        expect(game, Hero.JUMP, "点一下");
        run(game, 0.15f);
        tap(game);
        expect(game, Hero.FLIP, "空中再点");
        swipe(game, 0, 90);
        expect(game, Hero.WINDUP, "空中下滑");
        run(game, 1.6f);
        swipe(game, 0, 90);
        expect(game, Hero.SLIDE, "地面下滑");
        run(game, 1.2f);
        swipe(game, 120, 0);
        expect(game, Hero.DASH, "右滑");
        run(game, 1.0f);
        game.down(600, 400);
        run(game, 0.75f);
        expect(game, Hero.GLIDE, "按住");
        game.up();
    }

    public static void main(String[] args) {
        int games = args.length > 0 ? Integer.parseInt(args[0]) : 12;
        Assets assets = new Assets(n -> new Tex(n, 512, 256));
        NullGfx g = new NullGfx();
        gestures(assets);
        int seen = 0;
        for (int seed = 0; seed < games; seed++) {
            boolean demo = seed % 4 == 0; // 每四局有一局看自动演示
            Game game = new Game(s -> {
            }, seed, assets);
            game.resize(1280 + seed % 5 * 120, seed % 3 * 30, 0);
            game.setAuto(demo);
            Random r = new Random(seed * 31L + 7);
            float far = 0;
            for (int f = 0; f < 60 * 90; f++) {
                where = "seed=" + seed + " frame=" + f;
                if (!demo && r.nextInt(14) == 0) game.press(r.nextInt(5));
                if (!demo && r.nextInt(400) == 0) { // 手势路径也走一走
                    game.down(400, 400);
                    game.move(400 + r.nextInt(200) - 100, 400 + r.nextInt(200) - 100);
                    game.up();
                }
                game.update(r.nextInt(200) == 0 ? 0.2f : 1f / (r.nextBoolean() ? 60 : 120));
                finite(game.heroX(), game.heroY());
                check(game.heroY() > -1500 && game.heroY() < 3000, "角色飞出世界 y=" + game.heroY());
                Rig rig = game.hero.rig;
                for (float v : rig.p) finite(v);
                seen |= 1 << game.heroState();
                far = Math.max(far, game.distance());
                if (f % 7 == 0) {
                    game.render(g);
                    check(g.depth == 0, "save/restore 不配对");
                }
            }
            check(!demo || far > 1000, "演示局没有前进 distance=" + far);
        }
        int moves = ((1 << Hero.NAMES.length) - 1) & ~(1 << Hero.IDLE); // 一开局就在跑，站立不算
        check((seen & moves) == moves, "有招式从没出现过 mask=" + Integer.toBinaryString(seen));
        System.out.println("通过：" + games + " 局 × 90 秒");
    }
}
