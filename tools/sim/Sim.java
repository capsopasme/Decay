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

        public void tris(Tex t, float[] xy, float[] uv, int[] colors, int verts, short[] idx, int count, int lift, boolean add) {
            check(xy.length >= verts * 2 && colors.length >= verts, "顶点数组太短");
            check(uv == null || uv.length >= verts * 2, "uv 数组太短");
            for (int i = 0; i < verts * 2; i++) finite(xy[i]);
            for (int i = 0; i < count; i++) check(idx[i] >= 0 && idx[i] < verts, "索引越界");
        }

        public void shaded(int shader, float[] u, Tex noise, Tex tex, Tex map, float[] xy, float[] uv, int[] colors, int verts,
                           short[] idx, int count, boolean add) {
            finite(u);
            check(u.length >= floatsOf(shader), "着色器参数太少");
            check(Shaders.CHILDREN[shader].length < 3 || map != null, "缺体积图");
            tris(tex, xy, uv, colors, verts, idx, count, 0, add);
        }

        private static int floatsOf(int shader) {
            int n = 0;
            for (String s : Shaders.FLOATS[shader]) n += s.charAt(s.length() - 1) - '0';
            return n;
        }

        public void effect(int shader, float l, float t, float r, float b, float[] u, Tex t0, Tex t1) {
            finite(l, t, r, b);
            finite(u);
        }

        private int layers;

        public void openLayer() {
            layers++;
            depth += 1000;
        }

        public void closeLayer(float blur, float[] lens) {
            finite(blur);
            if (lens != null) {
                finite(lens);
                check(lens.length >= floatsOf(Shaders.LENS), "镜片参数太少");
            }
            check(--layers >= 0, "层没有配对");
            depth -= 1000;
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
        game.hero.x = 0; // 回到开局那块长地上，免得跑进沟里
        swipe(game, 0, 90);
        expect(game, Hero.SLIDE, "地面下滑");
        run(game, 1.2f);
        game.hero.x = 0;
        swipe(game, 120, 0);
        expect(game, Hero.DASH, "右滑");
        run(game, 1.0f);
        game.hero.x = 0;
        run(game, 0.2f);
        game.down(600, 400);
        run(game, 0.75f);
        expect(game, Hero.GLIDE, "按住");
        game.up();
        arts(assets);
        cancels(assets);
        blades(assets);
        cliffs(assets);
        lotus(assets);
    }

    private static Game fresh(Assets assets) {
        Game game = new Game(s -> {
        }, 4, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        run(game, 0.6f);
        return game;
    }

    private static final String[] ACTS = {"跳", "下", "冲", "", "", "斩", "笠", "噬", "莲"};

    /** 除大招外，任何动作进行中按任何别的动作，都要在一帧内接管 */
    private static void cancels(Assets assets) {
        int[] acts = {0, 1, 2, 5, 6, 7, 8};
        for (boolean air : new boolean[]{false, true}) {
            for (int first : acts) {
                for (int second : acts) {
                    if (first == second) continue;
                    where = (air ? "空中" : "地面") + " " + ACTS[first] + " 接 " + ACTS[second];
                    Game game = fresh(assets);
                    game.hero.x = 0;
                    if (air) { // 直接放到半空，空中动作都还没用过
                        game.press(0);
                        run(game, 0.02f);
                        game.hero.y = 420;
                        run(game, 0.02f);
                    }
                    game.press(first);
                    run(game, 0.03f);
                    int before = game.hero.state;
                    game.press(second);
                    int after = game.hero.state;
                    int[] want = {after == Hero.FLIP ? Hero.FLIP : Hero.JUMP, game.hero.grounded ? Hero.SLIDE : Hero.WINDUP,
                            Hero.DASH, 0, 0, Hero.CUT, Hero.HAT, Hero.DEVOUR, Hero.LOTUS};
                    check(after == want[second], "没有立刻接管：" + before + " -> " + after);
                }
            }
        }
        where = "大招不可打断";
        Game game = fresh(assets);
        game.press(9);
        run(game, 0.5f);
        for (int a : acts) game.press(a);
        expect(game, Hero.ECLIPSE, "大招途中乱按");
    }

    /** 跑空坠崖：在崖沿以下按一次跳要能翻上去；贴着崖壁滑落时也一样 */
    private static void cliffs(Assets assets) {
        int vaults = 0, clings = 0;
        for (int seed = 0; seed < 24; seed++) {
            for (int mode = 0; mode < 2; mode++) {
                where = "翻崖 seed=" + seed + " mode=" + mode;
                Game game = new Game(s -> {
                }, seed, assets);
                game.resize(1600, 0, 0);
                game.setAuto(false);
                boolean pressed = false, wasLow = false;
                for (int f = 0; f < 120 * 6 && !wasLow; f++) {
                    game.update(1f / 120);
                    Hero h = game.hero;
                    World.Platform lip = h.grounded ? null : game.world.lip(h.x, h.y);
                    if (h.state == Hero.WALL) clings++;
                    boolean ready = mode == 0 ? lip != null && h.y < lip.top - 60 && h.vy < 0 && h.coyote <= 0 : h.state == Hero.WALL && h.t > 0.3f;
                    if (!pressed && ready) {
                        pressed = true;
                        game.press(0);
                        check(h.state == Hero.VAULT, "应当翻崖，实际是 " + h.state);
                        run(game, 1.0f);
                        check(h.grounded && h.y >= lip.top - 90 && h.x > lip.x0, "应当站上崖顶 y=" + h.y + " top=" + lip.top);
                        vaults++;
                        wasLow = true;
                    }
                }
            }
        }
        // 什么都不按：抠住一次、滑到底、掉下去复活，不能反复抠住又松开
        for (int seed = 0; seed < 12; seed++) {
            where = "滑落 seed=" + seed;
            Game game = new Game(s -> {
            }, seed, assets);
            game.resize(1600, 0, 0);
            game.setAuto(false);
            int grabs = 0, last = 0;
            for (int f = 0; f < 120 * 5; f++) {
                game.update(1f / 120);
                if (game.hero.state == Hero.WALL && last != Hero.WALL) grabs++;
                last = game.hero.state;
            }
            check(grabs <= 3, "反复抠住崖壁 " + grabs + " 次");
        }
        check(vaults >= 20 && clings > 0, "翻崖用例没有覆盖到 " + vaults + " / " + clings);
    }

    /** 摆一个血厚的靶子在前方 */
    private static Combat.Dummy target(Game game, float ahead, float hp) {
        for (Combat.Dummy d : game.combat.dummies) d.alive = false;
        Combat.Dummy d = game.combat.dummies[0];
        d.alive = true;
        d.x = game.hero.x + ahead;
        d.base = d.y = d.hover = 0;
        d.hp = d.shown = hp;
        d.vx = d.vy = 0;
        d.thrown = false;
        return d;
    }

    /** 三段掷影都是平射、都打得到；第三段收指引爆比单纯扎中更疼。换影能把人送到斗笠那里 */
    private static void blades(Assets assets) {
        where = "掷影";
        Game game = fresh(assets);
        game.hero.x = 0;
        Combat.Dummy d = target(game, 380, 1000);
        float[] mark = new float[4];
        mark[0] = d.hp;
        for (int i = 0; i < 3; i++) {
            game.press(5);
            for (int f = 0; f < (i == 2 ? 130 : 26); f++) {
                float[] y = new float[game.combat.blades.length];
                for (int k = 0; k < y.length; k++) y[k] = game.combat.blades[k].phase == Combat.Blade.FLY ? game.combat.blades[k].y : Float.NaN;
                game.update(1f / 120);
                for (int k = 0; k < y.length; k++) {
                    Combat.Blade b = game.combat.blades[k];
                    check(Float.isNaN(y[k]) || b.phase != Combat.Blade.FLY || b.y == y[k], "影刃应当水平飞行");
                }
            }
            mark[i + 1] = d.hp;
        }
        check(mark[1] < mark[0] && mark[2] < mark[1] && mark[3] < mark[2] - 80, "三段伤害不对 " + java.util.Arrays.toString(mark));
        System.out.printf("掷影伤害：一线 %.0f  千本 %.0f  悬刃含引爆 %.0f%n", mark[0] - mark[1], mark[1] - mark[2], mark[2] - mark[3]);

        where = "换影";
        game = fresh(assets);
        game.hero.x = 0;
        d = target(game, 640, 1000);
        game.press(6);
        run(game, 0.8f);
        float ground = 1000 - d.hp, hatX = game.combat.hatX;
        check(ground > 60, "绞杀伤害太低 " + ground);
        game.press(6);
        check(Math.abs(game.hero.x - hatX) < 1 && !game.combat.hatOut(), "应当换到斗笠所在处");
        check(1000 - d.hp > ground + 30, "换影应当再打一次");
        run(game, 1f);

        where = "掷笠未归就开大";
        game = fresh(assets);
        game.press(6);
        run(game, 0.5f);
        check(game.combat.hatOut(), "斗笠应还在外面");
        game.combat.energy = 1;
        game.press(9);
        run(game, 0.02f);
        check(game.hero.state == Hero.ECLIPSE && !game.combat.hatOut(), "开大时斗笠应当回到头上");
        run(game, 3.5f);
    }

    /** 墨莲：四面八方都打得到，伤害随距离单调递减，半径之外不受影响 */
    private static void lotus(Assets assets) {
        where = "墨莲";
        Game game = fresh(assets);
        game.hero.x = 0;
        run(game, 0.05f);
        Combat c = game.combat;
        for (Combat.Dummy d : c.dummies) d.alive = false;
        float[][] at = {{-700, 0}, {-420, 0}, {-160, 0}, {160, 0}, {420, 0}, {700, 0}, {0, 330}, {-300, 300}, {300, 300}, {1300, 0}};
        game.press(8);
        run(game, Hero.CUT_HIT[0] + 0.06f); // 快出手了再摆靶子，免得跑动让距离变了
        for (int i = 0; i < at.length; i++) {
            Combat.Dummy d = c.dummies[i];
            d.alive = true;
            d.x = game.hero.x + at[i][0];
            d.base = 0;
            d.hover = d.y = at[i][1];
            d.hp = d.shown = 1000;
            d.vx = d.vy = 0;
            d.thrown = false;
        }
        run(game, 1.2f);
        float[] lost = new float[at.length];
        for (int i = 0; i < at.length; i++) lost[i] = 1000 - c.dummies[i].hp;
        for (int i = 0; i < 9; i++) check(lost[i] > 20, "方向 " + i + " 没有波及");
        check(lost[2] > lost[1] * 1.3f && lost[1] > lost[0] * 1.2f, "左侧伤害应随距离衰减");
        check(lost[3] > lost[4] * 1.3f && lost[4] > lost[5] * 1.2f, "右侧伤害应随距离衰减");
        check(lost[9] == 0, "半屏之外不该受伤");
        System.out.printf("墨莲伤害：160→%.0f  420→%.0f  700→%.0f  半径 %.0f%n", lost[3], lost[4], lost[5], c.lotusR);
    }

    private static void press(Game game, int button) {
        // 技能键摆在右下角，位置和 Game 里的一致
        float[] x = {84, 232, 208, 96, 62}, y = {612, 650, 540, 476, 360};
        game.down(9, 1600 - 26 - x[button], y[button]);
        game.up(9);
    }

    /** 五个技能键各出各的招，普攻能接三段，靶子打得着 */
    private static void arts(Assets assets) {
        where = "招式";
        int[] hits = {0};
        Game game = new Game(s -> hits[0]++, 4, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        run(game, 0.6f);
        press(game, 0);
        expect(game, Hero.CUT, "斩");
        press(game, 0);
        run(game, 0.16f);
        check(game.hero.state == Hero.CUT && game.hero.combo == 1, "连按应接第二段");
        press(game, 0);
        run(game, 0.16f);
        check(game.hero.state == Hero.CUT && game.hero.combo == 2, "连按应接第三段");
        run(game, 1.2f);
        game.hero.x = 0;
        press(game, 1);
        expect(game, Hero.HAT, "笠");
        run(game, 0.2f);
        check(game.combat.hatPhase == Combat.OUT, "斗笠应已脱手");
        run(game, 0.5f);
        check(game.combat.hatPhase == Combat.DWELL, "斗笠应停在远处绞杀");
        run(game, 2.0f);
        check(!game.combat.hatOut(), "斗笠应已飞回");
        check(!game.combat.ready(0), "笠刃应在冷却");
        game.hero.x = 0;
        press(game, 2);
        expect(game, Hero.DEVOUR, "噬");
        run(game, 1.0f);
        game.hero.x = 0;
        press(game, 3);
        expect(game, Hero.LOTUS, "莲");
        run(game, 1.0f);
        game.hero.x = 0;
        float ahead = game.combat.nearest(0, 0);
        check(ahead < 100000, "前方应该有靶子");
        press(game, 4);
        expect(game, Hero.ECLIPSE, "蚀");
        run(game, 3.0f); // 落笔前后有慢动作，比动作本身的时长要久
        check(game.combat.energy < 1, "蚀日应耗掉蓄力");
        for (Combat.Dummy d : game.combat.dummies) check(!d.alive || d.x > 1000, "蚀日应扫清身前的靶子");
        run(game, 1.8f);
        check(game.hero.state != Hero.ECLIPSE, "蚀日应当收招");
        check(hits[0] > 0, "应当有震动反馈");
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
                if (!demo && r.nextInt(14) == 0) game.press(r.nextInt(10));
                if (!demo && r.nextInt(900) == 0) game.combat.energy = 1;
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
        int moves = ((1 << Hero.NAMES.length) - 1) & ~(1 << Hero.IDLE); // 一开局就在跑，站立不算（含出招）
        check((seen & moves) == moves, "有招式从没出现过 mask=" + Integer.toBinaryString(seen));
        System.out.println("通过：" + games + " 局 × 90 秒");
    }
}
