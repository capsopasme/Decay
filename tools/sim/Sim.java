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

        public void closeLayer(float blur, int lens, float[] u, Tex noise) {
            finite(blur);
            if (u != null) {
                finite(u);
                check(u.length >= floatsOf(lens), "镜片参数太少");
                check(noise != null || !Shaders.CHILDREN[lens][0].equals("noise"), "缺噪声");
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

    /** 右半边空处的手势 */
    private static final float GX = 860, GY = 330;

    private static void swipe(Game game, float dx, float dy) {
        game.down(3, GX, GY);
        game.update(1f / 120);
        game.move(3, GX + dx, GY + dy);
        game.up(3);
        game.update(1f / 120);
    }

    private static void tap(Game game) {
        game.down(3, GX, GY);
        game.update(1f / 120);
        game.up(3);
        game.update(1f / 120);
    }

    private static void expect(Game game, int state, String gesture) {
        check(game.heroState() == state, gesture + " 应出「" + Hero.NAMES[state] + "」，实际是状态 " + game.heroState());
    }

    /** 站到地图上某处（真实坐标） */
    private static void put(Game game, float x) {
        put(game, x, 5000);
    }

    private static void put(Game game, float x, float below) {
        Hero h = game.hero;
        h.x = x * game.world.side;
        h.y = game.world.groundBelow(h.x, below);
        h.vy = 0;
        h.grounded = true;
        h.set(h.want > 0.1f ? Hero.RUN : Hero.IDLE);
    }

    /** 每个手势都要出对应的招式 */
    private static void gestures(Assets assets) {
        where = "手势";
        Game game = new Game(s -> {
        }, 4, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        run(game, 1.0f);
        expect(game, Hero.IDLE, "开局");
        game.down(1, 300, 500);
        game.move(1, 380, 500);
        run(game, 0.6f);
        expect(game, Hero.RUN, "摇杆往右推");
        check(game.world.side == 1 && game.hero.vx > 600, "应当往右疾走 " + game.hero.vx);
        game.move(1, 300, 505);
        run(game, 0.6f);
        expect(game, Hero.IDLE, "摇杆回中");
        check(Math.abs(game.hero.vx) < 20, "应当站住 " + game.hero.vx);
        game.move(1, 220, 500);
        run(game, 0.8f);
        check(game.world.side == -1 && game.hero.state == Hero.RUN && game.hero.vx > 600, "应当转身往左疾走");
        game.move(1, 272, 500);
        run(game, 0.8f);
        check(game.hero.vx > 120 && game.hero.vx < 260, "轻推应当踱步 " + game.hero.vx);
        game.move(1, 380, 500);
        run(game, 0.8f);
        check(game.world.side == 1 && game.hero.vx > 600, "应当转回右边");
        game.move(1, 390, 600);
        game.update(1f / 120);
        expect(game, Hero.SLIDE, "摇杆往下拖");
        game.up(1);
        run(game, 1.0f);
        expect(game, Hero.IDLE, "松手");
        put(game, 0);
        tap(game);
        expect(game, Hero.JUMP, "点一下");
        run(game, 0.15f);
        tap(game);
        expect(game, Hero.FLIP, "空中再点");
        swipe(game, 0, 90);
        expect(game, Hero.WINDUP, "空中下滑");
        run(game, 1.6f);
        put(game, 0);
        swipe(game, 0, 90);
        expect(game, Hero.SLIDE, "地面下滑");
        run(game, 1.2f);
        put(game, 0);
        swipe(game, 120, 0);
        expect(game, Hero.DASH, "右滑");
        run(game, 1.0f);
        sweep(game);
        swipe(game, -120, 0);
        expect(game, Hero.DASH, "左滑");
        check(game.world.side == -1, "左滑应当往左瞬步");
        run(game, 1.0f);
        put(game, 0);
        if (game.world.side < 0) game.about();
        target(game, 400, 1000);
        swipe(game, -120, 0);
        expect(game, Hero.DASH, "对着敌人往后滑");
        check(game.world.side == 1 && game.hero.way < 0, "眼前有敌人时往后滑，应当面朝着它撤开");
        run(game, 1.0f);
        put(game, 0);
        game.down(3, GX, GY);
        run(game, 0.75f);
        expect(game, Hero.GLIDE, "按住");
        game.up(3);
        run(game, 1.5f);
        put(game, 0);
        swipe(game, 0, -90);
        expect(game, Hero.JUMP, "上滑");
        run(game, 1.2f);
        game.up(3);
        put(game, 0);
        game.down(9, 1600 - 26 - Game.BUTTON_X[1], Game.BUTTON_Y[1]);
        run(game, 0.1f);
        expect(game, Hero.GUARD, "格挡键");
        game.up(9);
        run(game, 0.3f);
        // 指头按着普攻键不抬，滑一下也是瞬影
        put(game, 0);
        game.down(9, 1600 - 26 - Game.BUTTON_X[0], Game.BUTTON_Y[0]);
        run(game, 0.06f);
        game.move(9, 1600 - 26 - Game.BUTTON_X[0] + 80, Game.BUTTON_Y[0]);
        expect(game, Hero.DASH, "从普攻键上滑");
        game.up(9);
        run(game, 0.6f);
        // 键与键之间不许挤在一起，也不许出屏
        for (int i = 0; i < Game.BUTTON_X.length; i++) {
            check(Game.BUTTON_X[i] >= Game.BUTTON_R[i] * 1.0f && Game.BUTTON_Y[i] + Game.BUTTON_R[i] < 712 && Game.BUTTON_Y[i] - Game.BUTTON_R[i] > 110, "键出了边 " + i);
            for (int k = 0; k < i; k++) check(M.hypot(Game.BUTTON_X[i] - Game.BUTTON_X[k], Game.BUTTON_Y[i] - Game.BUTTON_Y[k]) > (Game.BUTTON_R[i] + Game.BUTTON_R[k]) * 1.2f, "两个键挤在一起 " + i + " " + k);
        }
        fighting(assets);
        turning(assets);
        terrain(assets);
        arts(assets);
        cancels(assets);
        blades(assets);
        foes(assets);
        halt(assets);
        cliffs(assets);
        lotus(assets);
    }

    private static Game fresh(Assets assets) {
        Game game = new Game(s -> {
        }, 4, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        put(game, -430);
        game.press(11);
        run(game, 0.6f);
        return game;
    }

    /** 转身的那一瞬：画面上每一处都不许跳。骨架、披风镜像之后要和原来严丝合缝 */
    private static void turning(Assets assets) {
        int[] mirror = {Rig.PELVIS, Rig.WAIST, Rig.CHEST, Rig.NECK, Rig.HEAD, Rig.SH_F, Rig.EL_F, Rig.WR_F, Rig.HAND_F, Rig.SH_N, Rig.EL_N, Rig.WR_N, Rig.HAND_N,
                Rig.HIP_FAR, Rig.KN_F, Rig.AN_F, Rig.TOE_F, Rig.HIP_N, Rig.KN_N, Rig.AN_N, Rig.TOE_N};
        for (int act : new int[]{-1, 0, 5, 7}) {
            where = "转身 " + act;
            Game game = fresh(assets);
            if (act >= 0) game.press(act);
            run(game, 0.13f);
            Rig a = new Rig();
            a.copyFrom(game.hero.rig);
            float x = game.hero.x, camera = game.screenX();
            float[] cape = game.capeX();
            game.about();
            Rig b = game.hero.rig;
            check(game.hero.x == -x && Math.abs(game.screenX() - camera) < 0.5f, "人在画面上跳了 " + camera + " -> " + game.screenX());
            for (int j = 0; j < Rig.COUNT; j++) {
                int k = mirror[j];
                float d = M.hypot(M.hypot(a.x(j) + b.x(k), a.y(j) - b.y(k)), a.z(j) - b.z(k));
                check(d < 0.6f, "关节 " + j + " 跳了 " + d);
            }
            float[] after = game.capeX();
            for (int i = 0; i < cape.length; i++) check(Math.abs(cape[i] + after[i]) < 0.01f, "披风跳了");
            game.press(12);
            run(game, 0.8f);
            game.about();
            check(game.world.side == 1, "转两次应当回到原来");
        }
    }

    /** 各种地形各测一遍：坡、索桥、朽石、水面、穿下悬台、风口、两壁蹬跳、撞顶 */
    private static void terrain(Assets assets) {
        where = "地图";
        World w = new World();
        for (World.Nest n : w.nests) check(n.y > World.NONE + 1 && w.solid(n.x, n.y + 30) == null, "窝没落在地上 " + n.x + " " + n.y);
        for (World.Relic q : w.relics) check(q.y > World.NONE + 1, "摆设悬空了 " + q.kind + " @" + q.x);
        for (float x = w.left + 30; x < w.right; x += 60) check(w.groundBelow(x, 6000) > w.bottom, "没有底的地方 " + x);

        where = "下坡";
        Game game = fresh(assets);
        put(game, 19500);
        run(game, 0.6f);
        check(game.hero.grounded && game.hero.state == Hero.RUN, "跑下坡时应当贴着地");
        game.press(1);
        run(game, 0.9f);
        check(game.hero.state == Hero.SLIDE && game.hero.vx > Hero.SPEED * 1.5f, "下坡掠地应当越滑越快 " + game.hero.vx);

        where = "索桥";
        game = fresh(assets);
        put(game, 4500, 400);
        World.Mass deck = game.world.under(4500, 400);
        check(deck.kind == World.BRIDGE, "应当在桥上");
        float slack = deck.topAt(4600);
        game.press(12);
        run(game, 0.8f);
        check(deck.topAt(game.hero.x) < slack - 4 || deck.bob[13] < -4, "桥应当被压下去");
        check(game.hero.grounded, "应当站在桥上");

        where = "朽石";
        game = fresh(assets);
        game.press(12);
        World.Mass stone = null;
        for (World.Mass m : game.world.list) if (m.kind == World.ROT && m.x0 < World.ABYSS - 3000) stone = m;
        put(game, (stone.x0 + stone.x1) / 2, stone.top[0] + 40);
        game.hero.vx = 0;
        run(game, 0.4f);
        check(game.hero.grounded && stone.here(), "朽石不该一踩就塌");
        run(game, 0.6f);
        check(!stone.here() && !game.hero.grounded, "踩久了应当塌");
        run(game, World.ROT_BACK + 0.3f);
        check(stone.here(), "过一阵应当重新聚拢");

        where = "踏水";
        game = fresh(assets);
        put(game, 8300, 0);
        run(game, 0.5f);
        check(game.hero.grounded && game.hero.feet.kind == World.WATER && Math.abs(game.hero.y + 60) < 1, "应当踏在水面上 " + game.hero.y);

        where = "穿下悬台";
        game = fresh(assets);
        game.press(12);
        put(game, 780, 500);
        game.hero.vx = 0;
        run(game, 0.3f);
        float high = game.hero.y;
        game.press(1);
        run(game, 1.2f);
        check(game.hero.grounded && game.hero.y < high - 250, "应当穿下去");

        where = "风口";
        game = fresh(assets);
        game.press(12);
        put(game, 5150, -900);
        game.hero.vx = 0;
        run(game, 0.2f);
        game.press(0);
        game.press(3);
        float top = -9999;
        for (int f = 0; f < 120 * 4; f++) {
            game.press(3);
            game.update(1f / 120);
            top = Math.max(top, game.hero.y);
        }
        check(top > 100, "御风应当被托到桥那么高 " + top);

        where = "两壁蹬跳";
        game = fresh(assets);
        game.world.winds.clear();
        put(game, 11900, -900); // 天坑：右壁从谷底直通地面，一次够不着顶
        for (int f = 0; f < 120 * 40 && game.hero.y < 0; f++) {
            Hero h = game.hero;
            if (h.grounded && f % 60 == 0) game.press(0);
            if (h.state == Hero.WALL && h.t > 0.1f) game.press(0);
            game.update(1f / 120);
        }
        run(game, 1f);
        check(game.hero.y > 0, "应当能一路蹬上来 " + game.hero.y);

        where = "撞顶";
        game = fresh(assets);
        put(game, 7000, -900);
        run(game, 0.2f);
        for (int k = 0; k < 3; k++) {
            game.press(0);
            run(game, 0.12f);
            game.press(0);
            run(game, 0.7f);
            check(game.world.solid(game.hero.x, game.hero.y + 40) == null && game.hero.y < -560, "钻进洞顶里了 " + game.hero.y);
        }
    }

    private static final String[] ACTS = {"跳", "下", "冲", "", "", "掷", "笠", "噬", "莲"};

    /** 除大招外，任何动作进行中按任何别的动作，都要在一帧内接管 */
    private static void cancels(Assets assets) {
        int[] acts = {0, 1, 2, 5, 6, 7, 8};
        for (boolean air : new boolean[]{false, true}) {
            for (int first : acts) {
                for (int second : acts) {
                    if (first == second) continue;
                    where = (air ? "空中" : "地面") + " " + ACTS[first] + " 接 " + ACTS[second];
                    Game game = fresh(assets);
                    put(game, 0);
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
                            Hero.DASH, 0, 0, after == Hero.MELEE ? Hero.MELEE : Hero.CUT, Hero.HAT, Hero.DEVOUR, Hero.LOTUS};
                    check(after == want[second], "没有立刻接管：" + before + " -> " + after);
                }
            }
        }
        where = "大招不可打断";
        Game game = fresh(assets);
        put(game, 0);
        game.press(9);
        run(game, 0.5f);
        for (int a : acts) game.press(a);
        expect(game, Hero.ECLIPSE, "大招途中乱按");
    }

    /** 翻崖：跑着跳起来、下落时再按一次要能翻上去；抠住崖壁再按也一样。左右两个方向都试 */
    private static void cliffs(Assets assets) {
        // 崖前的起点、方向、崖面、起跳处离崖面多远
        float[][] at = {{12420, 1, 13000}, {13150, 1, 13600}, {27650, 1, 28100}, {28200, 1, 28640}, {14620, -1, 14300}};
        for (float[] c : at) {
            for (int mode = 0; mode < 2; mode++) {
                where = "翻崖 " + c[2] + " mode=" + mode;
                Game game = fresh(assets);
                sweep(game);
                put(game, c[0]);
                game.press(c[1] > 0 ? 11 : 10);
                boolean hopped = false, done = false;
                for (int f = 0; f < 120 * 4 && !done; f++) {
                    game.update(1f / 120);
                    Hero h = game.hero;
                    float gap = Math.abs(c[2] - game.heroX());
                    if (!hopped && h.grounded && (mode == 0 ? gap < 300 : gap < 40)) {
                        hopped = true;
                        game.press(0);
                    } else if (hopped && (mode == 0 ? !h.grounded && h.vy < 20 : h.state == Hero.WALL && h.t > 0.25f)) {
                        World.Mass lip = game.world.lip(h.x, h.y);
                        check(lip != null, "够不着崖沿 gap=" + gap + " y=" + h.y);
                        float brow = game.world.brow(lip);
                        game.press(0);
                        check(h.state == Hero.VAULT, "应当翻崖，实际是 " + h.state);
                        run(game, 0.72f);
                        check(h.y >= brow - 60 && Math.signum(game.heroX() - c[2]) == c[1], "应当站上崖顶 y=" + h.y + " top=" + brow);
                        done = true;
                    }
                }
                check(done, "没有翻上去 x=" + game.heroX() + " y=" + game.heroY() + " state=" + game.heroState());
            }
        }
    }

    private static void sweep(Game game) {
        for (Foe d : game.combat.foes) d.alive = false;
        for (Foe d : game.combat.foes) d.gone = 9;
        game.world.nests.clear();
        game.combat.lull = 0;
    }

    private static Foe foe(Game game, int slot, int kind, float ahead) {
        Foe d = game.combat.foes[slot];
        float x = game.hero.x + ahead;
        d.spawn(kind, x, game.world.groundBelow(x, game.hero.y + 120), 0, 0);
        return d;
    }

    /** 摆一只血厚、不还手的霜魄当靶子 */
    private static Foe target(Game game, float ahead, float hp) {
        sweep(game);
        Foe d = foe(game, 0, Foe.FROST, ahead);
        d.hp = d.shown = hp;
        d.cool = 1e9f;
        return d;
    }

    /** 小怪：各自都会出手、打得中一直往前跑的人；瞬步能躲；怒菇的伞踩得上去 */
    private static void foes(Assets assets) {
        String[] name = {"怒菇", "霜魄", "三目龙"};
        for (int kind = 0; kind < 3; kind++) {
            where = "小怪 " + name[kind];
            int struck = 0, hurt = 0, hurtDashing = 0;
            for (int k = 0; k < 16; k++) {
                for (int dodge = 0; dodge < (kind == Foe.SHROOM ? 2 : 3); dodge++) {
                    Game game = fresh(assets);
                    put(game, 7450, 0); // 水面最平，不受坡度影响
                    sweep(game);
                    Foe d = foe(game, 0, kind, 700 + 25 * k);
                    d.cool = 0;
                    boolean out = false, moved = false;
                    for (int f = 0; f < 400; f++) {
                        if (dodge > 0 && !moved && (kind == Foe.FROST ? d.act == Foe.WIND && d.t > 0.33f : d.act == Foe.STRIKE && d.t > (kind == Foe.SHROOM ? 0.44f : 0.34f))) {
                            moved = true; // 看准了躲：怒菇落下时瞬步，拳头收到底、龙扑下来时起跳
                            game.press(kind == Foe.SHROOM ? 2 : dodge == 1 ? 0 : 1); // 或者从底下掠过去
                        }
                        game.update(1f / 120);
                        out |= d.act == Foe.STRIKE;
                        if (dodge > 0 && out && d.act == Foe.ROAM) break; // 只看躲不躲得开这一下
                    }
                    if (dodge == 0) {
                        if (out) struck++;
                        if (game.souls < Game.SOULS) hurt++;
                    } else if (game.souls < Game.SOULS) {
                        hurtDashing++;
                    }
                }
            }
            System.out.printf("%s：16 次里出手 %d 次，打中 %d 次；看准了躲只中 %d 次%n", name[kind], struck, hurt, hurtDashing);
            check(struck >= 12, "几乎不出手 " + struck);
            check(hurt >= 2, "从来打不中人 " + hurt);
            check(hurtDashing <= hurt / 3, "看准了也躲不开 " + hurtDashing);
        }
        where = "踩伞";
        Game game = fresh(assets);
        put(game, 0);
        sweep(game);
        Foe d = foe(game, 0, Foe.SHROOM, 170);
        d.cool = 9;
        game.hero.y = 260;
        game.hero.grounded = false;
        game.hero.set(Hero.JUMP);
        game.hero.vy = -500;
        float top = 0;
        for (int f = 0; f < 90; f++) {
            game.update(1f / 120);
            top = Math.max(top, game.hero.vy);
        }
        check(top > 800, "踩在伞上应当弹起来 " + top);
        check(d.hp < d.max, "被踩的怒菇应当掉血");
        where = "撞开";
        game = fresh(assets);
        put(game, 0);
        sweep(game);
        d = foe(game, 0, Foe.SHROOM, 200);
        d.cool = 9;
        run(game, 0.8f);
        check(d.hp < d.max && game.souls == Game.SOULS, "走着的怒菇只会被撞开，不该伤到人");
        where = "背后来敌";
        game = fresh(assets);
        game.press(12);
        run(game, 0.6f);
        put(game, 0);
        sweep(game);
        d = foe(game, 0, Foe.FROST, -330);
        d.cool = 1e9f;
        game.press(5);
        check(game.world.side == -1, "没推摇杆时应当转向背后的小怪");
        run(game, 0.5f);
        check(d.hp < d.max, "转过身来应当打得到");
        check(game.wounded(game.hero.x, game.hero.y, TAP) == Combat.HURT && game.souls < Game.SOULS, "站着也该会挨打");
        where = "魂火灭尽";
        for (int i = 0; i < Game.SOULS; i++) {
            check(game.souls > 0, "还没灭尽就重聚了");
            game.wounded(game.hero.x, game.hero.y, TAP);
            run(game, 1.3f);
        }
        check(game.souls >= Game.SOULS - 2, "灭尽后应当重聚回满 " + game.souls);
    }

    /** 时停：天地冻住、他还能动；时间流动后范围内的小怪由近及远断开 */
    private static void halt(Assets assets) {
        where = "时停";
        Game game = fresh(assets);
        put(game, 0);
        sweep(game);
        Foe[] d = {foe(game, 0, Foe.SHROOM, 300), foe(game, 1, Foe.FROST, 620), foe(game, 2, Foe.DRAKE, 900)};
        game.combat.energy = 1;
        game.press(9);
        while (game.combat.ultAge < Eclipse.STOP + 0.26f) game.update(1f / 120);
        float[] x = {d[0].x, d[1].x, d[2].x}, y = {d[0].y, d[1].y, d[2].y};
        float hand = game.hero.rig.y(Rig.HAND_N), moved = 0;
        while (game.combat.ultAge < Eclipse.FLOW - 0.02f) {
            game.update(1f / 120);
            moved = Math.max(moved, Math.abs(game.hero.rig.y(Rig.HAND_N) - hand));
        }
        for (int i = 0; i < 3; i++) check(d[i].x == x[i] && d[i].y == y[i] && d[i].alive, "时停里小怪不该动、也不该先倒下");
        check(moved > 10, "时停里主角应当还能动");
        float[] fell = new float[3];
        while (game.combat.ultAge >= 0) {
            game.update(1f / 120);
            for (int i = 0; i < 3; i++) if (!d[i].alive && fell[i] == 0) fell[i] = game.combat.ultAge;
        }
        check(fell[0] > 0 && fell[1] > fell[0] && fell[2] > fell[1], "应当由近及远断开 " + java.util.Arrays.toString(fell));
    }

    /** 三段掷影都是平射、都打得到；第三段收指引爆比单纯扎中更疼。换影能把人送到斗笠那里 */
    private static void blades(Assets assets) {
        where = "掷影";
        Game game = fresh(assets);
        put(game, 0);
        Foe d = target(game, 380, 1000);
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
        put(game, 0);
        d = target(game, 640, 1000);
        game.press(6);
        run(game, 0.8f);
        float ground = 1000 - d.hp, hatX = game.combat.hatX;
        check(ground > 60, "绞杀伤害太低 " + ground);
        game.press(6);
        check(Math.abs(game.hero.x - hatX) < 1 && !game.combat.hatOut(), "应当换到斗笠所在处");
        check(1000 - d.hp > ground + 30, "换影应当再打一次");
        run(game, 1f);

        where = "崖下换影";
        for (int drop = 60; drop <= 420; drop += 60) {
            game = fresh(assets);
            sweep(game);
            game.hero.x = 13600 - 60;
            game.hero.y = 1120 - drop;
            game.hero.vy = -100;
            game.hero.grounded = false;
            game.hero.set(Hero.JUMP);
            game.press(6);
            run(game, 0.45f);
            check(game.combat.hatOut() && game.world.solid(game.combat.hatX, game.combat.hatY) == null, "斗笠飞进山里了 drop=" + drop);
            game.press(6);
            check(game.world.solid(game.hero.x, game.hero.y + 20) == null, "人被换进山里了 drop=" + drop);
        }

        where = "掷笠未归就开大";
        game = fresh(assets);
        game.press(6);
        run(game, 0.5f);
        check(game.combat.hatOut(), "斗笠应还在外面");
        game.combat.energy = 1;
        game.press(9);
        run(game, 0.02f);
        check(game.hero.state == Hero.ECLIPSE && !game.combat.hatOut(), "开大时斗笠应当回到头上");
        run(game, 5f);
    }

    /** 墨莲：四面八方都打得到，伤害随距离单调递减，半径之外不受影响 */
    private static void lotus(Assets assets) {
        where = "墨莲";
        Game game = fresh(assets);
        put(game, 0);
        run(game, 0.05f);
        Combat c = game.combat;
        sweep(game);
        float[][] at = {{-700, 0}, {-420, 0}, {-160, 0}, {160, 0}, {420, 0}, {700, 0}, {0, 330}, {-300, 300}, {300, 300}, {1300, 0}};
        game.press(8);
        run(game, Hero.CUT_HIT[0] + 0.06f); // 快出手了再摆靶子，免得跑动让距离变了
        for (int i = 0; i < at.length; i++) {
            Foe d = foe(game, i, Foe.FROST, at[i][0]);
            d.hover = d.y = at[i][1];
            d.hp = d.shown = 1000;
            d.cool = 1e9f;
        }
        run(game, 1.2f);
        float[] lost = new float[at.length];
        for (int i = 0; i < at.length; i++) lost[i] = 1000 - c.foes[i].hp;
        for (int i = 0; i < 9; i++) check(lost[i] > 20, "方向 " + i + " 没有波及");
        check(lost[2] > lost[1] * 1.3f && lost[1] > lost[0] * 1.2f, "左侧伤害应随距离衰减");
        check(lost[3] > lost[4] * 1.3f && lost[4] > lost[5] * 1.2f, "右侧伤害应随距离衰减");
        check(lost[9] == 0, "半屏之外不该受伤");
        System.out.printf("墨莲伤害：160→%.0f  420→%.0f  700→%.0f  半径 %.0f%n", lost[3], lost[4], lost[5], c.lotusR);
    }

    private static void press(Game game, int button) {
        game.down(9, 1600 - 26 - Game.BUTTON_X[button], Game.BUTTON_Y[button]);
        game.up(9);
    }

    /** 五个技能键各出各的招，普攻能接三段，靶子打得着 */
    // ---------------------------------------------------------------- 格斗机制：体力、无敌帧、硬直、受身、袖刃

    private static float real(Game game) {
        return game.hero.x * game.world.side;
    }

    private static Game quiet(Assets assets) {
        Game game = fresh(assets);
        sweep(game);
        game.press(12);
        put(game, 0);
        run(game, 0.4f);
        put(game, 0);
        return game;
    }

    private static void fighting(Assets assets) {
        where = "瞬影 体力";
        Game game = quiet(assets);
        Hero h = game.hero;
        int went = 0;
        for (int i = 0; i < 6; i++) {
            float x = real(game);
            if (h.dash(1)) went++;
            run(game, 0.24f);
            if (i == 0) check(real(game) - x > 380 && real(game) - x < 620, "一次瞬影该有多远 " + (real(game) - x));
            if (i == 0) check(h.state != Hero.DASH, "该收招了");
        }
        check(went == 4, "满体力应当连着四次 " + went);
        run(game, 4);
        check(h.vigor == Hero.VIGOR, "歇够了应当回满 " + h.vigor);

        where = "瞬影 无敌帧";
        for (int to = -1; to <= 1; to += 2) {
            int safe = 0, brushes = 0;
            for (int f = 0; f < 40; f++) {
                game = quiet(assets);
                h = game.hero;
                h.dash(to);
                run(game, f / 120f);
                float vigor = h.vigor;
                boolean miss = game.wounded(h.x + 40, h.y + 70, HEAVY) == Combat.MISS;
                if (miss && f == safe) safe++;
                if (h.vigor > vigor) brushes++;
            }
            check(safe >= 21 && safe <= 27, (to > 0 ? "前闪" : "后撤") + "的无敌帧 " + safe);
            check(brushes >= 16 && brushes <= 20 && brushes < safe, "虚蹈只在头 0.15 秒 " + brushes);
            System.out.printf("瞬影%s：无敌 %.3f 秒，其中虚蹈 %.3f 秒%n", to > 0 ? "" : "·后撤", safe / 120f, brushes / 120f);
        }
        game = quiet(assets);
        game.hero.dash(1);
        run(game, 0.05f);
        check(game.wounded(game.hero.x, game.hero.y + 70, BLIGHT) == Combat.HURT, "弥漫在四周的躲不过");
        where = "后撤";
        game = quiet(assets);
        float at = real(game);
        game.press(18);
        run(game, 0.3f);
        check(real(game) < at - 200 && game.world.side == 1, "后撤应当面朝前往后退 " + (real(game) - at));

        where = "穿过去的招不补刀";
        game = quiet(assets);
        game.hero.dash(1);
        run(game, 0.17f);
        check(game.wounded(game.hero.x, game.hero.y + 70, BLOW) == Combat.MISS, "无敌帧里");
        run(game, 0.08f);
        check(game.wounded(game.hero.x, game.hero.y + 70, BLOW) == Combat.MISS, "同一招的尾巴不该补上");
        check(game.wounded(game.hero.x, game.hero.y + 70, HEAVY) == Combat.HURT, "另一招就该打中");
        where = "虚蹈";
        game = quiet(assets);
        Foe d = target(game, 420, 1000);
        d.cool = 0;
        game.hero.dash(1);
        run(game, 0.04f);
        game.wounded(game.hero.x + 40, game.hero.y + 70, BLOW);
        run(game, 0.1f);
        run(game, 0.2f);
        check(game.wounded(game.hero.x, game.hero.y + 70, BLOW) == Combat.MISS, "天地还慢着，不该又被那一下蹭到");
        check(game.combat.tempo < 0.5f && game.combat.riposte > 0, "擦身而过之后对手应当慢下来 " + game.combat.tempo);
        run(game, 1.4f);
        check(game.combat.tempo > 0.95f, "一会儿就该恢复 " + game.combat.tempo);

        where = "硬直";
        Strike[] tests = {TAP, BLOW};
        for (int i = 0; i < 2; i++) {
            game = quiet(assets);
            h = game.hero;
            check(game.wounded(h.x + 60, h.y + 70, tests[i]) == Combat.HURT && h.state == Hero.REEL, "挨打应当有硬直 " + h.state);
            float stun = 0;
            while (h.state == Hero.REEL && stun < 2) {
                game.press(5);
                game.update(1f / 120);
                stun += 1f / 120;
            }
            check(h.state == Hero.CUT, "硬直里按的招，一解开就该出 " + h.state);
            check(stun > Strike.STUN[i] && stun < Strike.STUN[i] + 0.55f, "硬直长短不对 " + stun);
            check(real(game) < -4, "应当被震退 " + real(game));
        }
        where = "击飞";
        for (boolean tech : new boolean[]{false, true}) {
            game = quiet(assets);
            h = game.hero;
            game.wounded(h.x + 60, h.y + 70, HEAVY);
            check(h.state == Hero.THROWN && !h.grounded, "重招应当掀飞");
            boolean lay = false;
            float t = 0;
            for (; t < 4 && (h.state == Hero.THROWN || h.state == Hero.DOWN); t += 1f / 120) {
                if (tech && t > 0.3f && t < 0.32f) game.press(2);
                game.update(1f / 120);
                lay |= h.state == Hero.DOWN;
            }
            check(tech != lay && t < 2.4f, (tech ? "受身应当免去倒地" : "没受身就该摔在地上") + " " + t);
            check(!tech || h.vigor < Hero.VIGOR, "受身要花体力");
        }
        where = "挨过之后的无敌";
        game = quiet(assets);
        game.wounded(game.hero.x, game.hero.y, BLOW);
        run(game, 0.5f);
        check(game.wounded(game.hero.x, game.hero.y, BLOW) == Combat.MISS, "刚挨过不该再挨");

        where = "格挡硬直";
        game = quiet(assets);
        h = game.hero;
        game.press(16);
        run(game, 0.5f);
        game.wounded(h.x + 60, h.y + 70, HEAVY);
        game.press(5);
        check(h.state == Hero.GUARD, "挡下重招那一瞬不该立刻还手 " + h.state);
        game.press(2);
        check(h.state == Hero.DASH, "但随时可以闪开 " + h.state);

        where = "滑铲";
        game = quiet(assets);
        h = game.hero;
        game.press(11);
        run(game, 0.3f);
        game.press(1);
        run(game, 0.08f);
        check(h.state == Hero.SLIDE && h.tall() < 60, "滑铲应当压得很低 " + h.tall());
        float side = game.world.side, hx = h.x * side;
        check(!Nemesis.strike(h, game.combat, game.world, hx - 200, hx + 200, h.y + 62, h.y + 130, BLOW), "横着来的应当从头顶过去");
        check(Nemesis.strike(h, game.combat, game.world, hx - 200, hx + 200, h.y + 5, h.y + 40, BLOW), "贴地的还是躲不过");

        where = "袖刃";
        game = quiet(assets);
        h = game.hero;
        d = target(game, 150, 5000);
        run(game, 0.02f);
        press(game, 0);
        expect(game, Hero.MELEE, "贴身普攻");
        float[] mark = new float[5];
        mark[0] = d.hp;
        for (int i = 0; i < 4; i++) {
            check(h.state == Hero.MELEE && h.combo == i, "袖刃第 " + i + " 段 " + h.state + " " + h.combo);
            for (int f = 0; f < 200 && h.state == Hero.MELEE && h.combo == i; f++) {
                if (f == 8 && i < 3) press(game, 0);
                game.update(1f / 120);
                d.x = h.x + 150; // 钉在跟前
            }
            mark[i + 1] = d.hp;
            check(mark[i + 1] < mark[i], "第 " + i + " 段没打中");
        }
        System.out.printf("袖刃伤害：%.0f %.0f %.0f %.0f%n", mark[0] - mark[1], mark[1] - mark[2], mark[2] - mark[3], mark[3] - mark[4]);
        check(mark[3] - mark[4] > 2 * (mark[0] - mark[1]), "收尾那一刀应当最重");
        run(game, 0.6f);
        d.x = h.x + 700;
        game.update(1f / 120);
        press(game, 0);
        expect(game, Hero.CUT, "离远了的普攻");

        where = "打断小怪";
        game = quiet(assets);
        d = target(game, 150, 1000);
        d.cool = 0;
        d.act = Foe.WIND;
        d.t = 0.1f;
        game.combat.slash(1, game.hero.x, game.hero.y);
        check(d.act != Foe.WIND, "起手时挨了一下重的，应当打断");

        where = "架势";
        game = versus(assets, 0, 0, 30800);
        run(game, 0.3f);
        for (int i = 0; i < 30 && game.boss.act != Boss.WEARY; i++) {
            game.boss.unsettle(0.05f);
            game.update(1f / 120);
        }
        check(game.boss.act == Boss.WEARY && game.boss.broken > 0.5f, "架势满了应当失势");
        game = within(assets, 0, 0);
        for (int i = 0; i < 30 && !game.shade.bare(); i++) {
            game.shade.unsettle(0.05f);
            game.update(1f / 120);
        }
        check(game.shade.bare(), "朔的架势满了也应当露出破绽");
    }

    private static void arts(Assets assets) {
        where = "招式";
        int[] hits = {0};
        Game game = new Game(s -> hits[0]++, 4, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        run(game, 1.0f);
        put(game, 0);
        sweep(game);
        game.press(11);
        run(game, 0.2f);
        press(game, 0);
        expect(game, Hero.CUT, "斩");
        press(game, 0);
        run(game, 0.16f);
        check(game.hero.state == Hero.CUT && game.hero.combo == 1, "连按应接第二段");
        press(game, 0);
        run(game, 0.16f);
        check(game.hero.state == Hero.CUT && game.hero.combo == 2, "连按应接第三段");
        run(game, 1.2f);
        put(game, 0);
        press(game, 2);
        expect(game, Hero.HAT, "笠");
        run(game, 0.2f);
        check(game.combat.hatPhase == Combat.OUT, "斗笠应已脱手");
        run(game, 0.5f);
        check(game.combat.hatPhase == Combat.DWELL, "斗笠应停在远处绞杀");
        run(game, 2.0f);
        check(!game.combat.hatOut(), "斗笠应已飞回");
        check(!game.combat.ready(0), "笠刃应在冷却");
        put(game, 0);
        press(game, 3);
        expect(game, Hero.DEVOUR, "噬");
        run(game, 1.0f);
        put(game, 0);
        press(game, 4);
        expect(game, Hero.LOTUS, "莲");
        run(game, 1.0f);
        put(game, 0);
        sweep(game);
        foe(game, 0, Foe.SHROOM, 420);
        float ahead = game.combat.nearest(game.hero.x, game.hero.y);
        check(ahead < 100000, "前方应该有靶子");
        press(game, 5);
        expect(game, Hero.ECLIPSE, "蚀");
        run(game, Eclipse.FLOW + 0.6f);
        check(game.combat.energy < 1, "蚀日应耗掉蓄力");
        for (Foe d : game.combat.foes) check(!d.alive || Math.abs(d.x - game.hero.x) > 700, "蚀日应扫清身边的小怪");
        run(game, 1.0f);
        check(game.hero.state != Hero.ECLIPSE, "蚀日应当收招");
        check(hits[0] > 0, "应当有震动反馈");
    }

    // ---------------------------------------------------------------- 「晦」

    /** 站在场上某处，让它只出这一招 */
    private static Game versus(Assets assets, int stage, int move, float x) {
        Game game = new Game(s -> {
        }, 3, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        game.start(x, 2100);
        run(game, 0.3f);
        game.duel(stage, move);
        return game;
    }

    /** 挨着这一招掉了几朵魂火；react 每步回调一次，用来躲 */
    private static float toll(Game game, float seconds, java.util.function.Consumer<Game> react) {
        float from = game.souls;
        for (int i = 0; i < seconds * 120; i++) {
            if (react != null) react.accept(game);
            game.update(1f / 120);
            if (game.boss.act == Boss.REST || game.boss.act == Boss.WEARY) break;
        }
        return from - game.souls;
    }

    private static void duel(Assets assets) {
        where = "晦";
        float[] spot = {0, 30650, 30650, 30650, 30700, 30600, 30600};
        for (int stage = 0; stage < 3; stage++) {
            for (int move = Boss.SWEEP; move <= Boss.GLARE; move++) {
                where = "晦 第 " + stage + " 段 " + Boss.MOVES[move];
                check(toll(versus(assets, stage, move, spot[move]), 9, null) >= 0.9f, "站着不动应该挨打");
            }
        }
        where = "晦 躲招";
        // 裁：低的跳，高的滑
        for (int stage = 0; stage < 2; stage++) {
            Game game = versus(assets, stage, Boss.SWEEP, 30500);
            check(toll(game, 4, q -> {
                for (Boss.Edge e : q.boss.edges) {
                    float ahead = (q.hero.x * q.world.side - e.x) * e.dir - Boss.HALF;
                    boolean soon = e.mode == Boss.Edge.AIM && e.glint > 0.8f && ahead < 220; // 离得近，看见刃口一亮就得动
                    if (!q.hero.grounded || !soon && (e.mode != Boss.Edge.FLY || ahead > 380)) continue;
                    if (e.high) q.hero.down();
                    else q.hero.jump();
                }
            }) < 0.1f, "低的跳、高的滑，应该躲得开 第 " + stage + " 段");
        }
        // 坠针：定住的时候走开
        Game game = versus(assets, 0, Boss.PIN, 30500);
        check(toll(game, 5, q -> q.press(11)) < 0.1f, "一直走就扎不到");
        // 合抱：贴到怀里
        game = versus(assets, 0, Boss.EMBRACE, 31100);
        check(toll(game, 3, null) < 0.1f, "怀里应该是空的");
        // 曝：躲进碑影
        for (int side = -1; side <= 1; side += 2) {
            game = versus(assets, 2, Boss.GLARE, Boss.HOME + side * 940);
            check(toll(game, 5, null) < 0.1f, "碑影里应该晒不到");
            game = versus(assets, 2, Boss.GLARE, Boss.HOME + side * 600);
            check(toll(game, 5, null) > 0.9f, "碑前面应该晒得到");
        }
        // 时停冻不住它；裂隙只断它一次
        where = "晦 时停";
        game = versus(assets, 0, 0, 30600);
        run(game, 0.5f);
        game.combat.energy = 1;
        float hp = game.boss.hp;
        game.press(9);
        run(game, Eclipse.STOP + 0.4f);
        float clock = game.boss.clock;
        run(game, 0.8f);
        check(game.boss.clock > clock + 0.15f, "时停里它也该在动");
        check(game.boss.hp == hp, "时停里还没断开");
        run(game, 3.6f);
        check(hp - game.boss.hp > 600 && hp - game.boss.hp < 1300, "蚀日应当结结实实断它一次，实际 " + (hp - game.boss.hp));
        // 分段：一口气打不穿
        where = "晦 分段";
        game = versus(assets, 0, 0, 30600);
        for (int i = 0; i < 40; i++) {
            game.update(1f / 120);
            game.boss.hurt(900, true, 1);
        }
        check(game.boss.stage == 1 && game.boss.hp == Boss.GATE[1] && game.boss.state == Boss.BREAK, "该停在第一道裂口上");
        run(game, Boss.BREAK_TIME + 0.2f);
        check(game.boss.state == Boss.FIGHT, "裂壳之后接着打");
        game.boss.hurt(200, false, 1);
        game.boss.retry();
        check(game.boss.hp == Boss.GATE[1] && game.boss.stage == 1, "重聚之后从这一段从头打");
        // 走远了它就睡回去，日头还给天
        game.start(28000, 1700);
        run(game, 2);
        check(game.boss.state == Boss.SLEEP && game.boss.sun < 0.2f, "人走了它该睡回去");
        game.start(30200, 2100);
        run(game, 0.2f);
        check(game.boss.state == Boss.WAKE, "再走进来它该醒");
        run(game, Boss.WAKE_TIME);
        check(game.boss.state == Boss.FIGHT, "登场演完就该开打");
        // 演示里的他要打得赢
        NullGfx g = new NullGfx();
        for (int seed = 0; seed < 6; seed++) {
            where = "晦 对决 seed=" + seed;
            game = new Game(s -> {
            }, seed, assets);
            game.resize(1600, 0, 0);
            game.start(seed % 2 == 0 ? 29500 : 32700, 2100);
            float t = 0, wounds = 0, souls = game.souls;
            for (int f = 0; t < 420 && !game.boss.beaten; f++) { // 从登场一直打到领域碎掉、日头回来
                game.update(1f / 60);
                t += 1f / 60;
                if (game.souls < souls - 0.9f) wounds++;
                souls = game.souls;
                if (f % 5 == 0) game.render(g);
                for (float v : game.boss.pose) finite(v);
                finite(game.boss.x, game.boss.y, game.boss.eyeX(), game.boss.eyeY());
                finite(game.shade.x, game.shade.y, game.shade.rot, game.shade.haloX, game.shade.orbY);
            }
            System.out.printf("  对决 %d：%.0f 秒，挨打 %.0f 次%n", seed, t, wounds);
            check(game.boss.beaten, "应当打得赢");
            check(t > 40, "倒得太快 " + t);
        }
        // 乱按着打，也不许出乱子
        for (int seed = 0; seed < 10; seed++) {
            where = "晦 乱按 seed=" + seed;
            Random r = new Random(seed * 77L + 5);
            game = versus(assets, seed % 3, -1, 30200 + r.nextInt(1800));
            for (int f = 0; f < 60 * 40; f++) {
                if (r.nextInt(11) == 0) game.press(r.nextInt(10));
                if (r.nextInt(50) == 0) game.press(10 + r.nextInt(9));
                if (r.nextInt(500) == 0) game.combat.energy = 1;
                game.update(r.nextInt(200) == 0 ? 0.2f : 1f / 60);
                finite(game.heroX(), game.heroY(), game.boss.x, game.boss.eyeX(), game.boss.eyeY());
                check(game.souls > 0 && game.souls <= Game.SOULS, "魂火数目不对 " + game.souls);
                if (f % 4 == 0) {
                    game.render(g);
                    check(g.depth == 0, "save/restore 不配对");
                }
            }
        }
    }

    // ---------------------------------------------------------------- 格挡

    private static final Strike TAP = Strike.of("试·轻", 10, Strike.FLINCH), BLOW = Strike.of("试·中", 20, Strike.KNOCK), HEAVY = Strike.of("试·重", 30, Strike.LAUNCH),
            CRUSH = Strike.of("试·崩", 200, Strike.KNOCK), DREAD = Strike.dread("试·挡不住", Strike.KNOCK), BLIGHT = Strike.blight("试·躲不过", Strike.FLINCH);

    private static void ward(Assets assets) {
        where = "格挡";
        Game game = fresh(assets);
        Hero h = game.hero;
        game.press(12);
        run(game, 0.5f);
        game.press(16);
        expect(game, Hero.GUARD, "格挡键");
        run(game, 0.4f);
        check(h.vigor < Hero.VIGOR - 4 && h.vigor > Hero.VIGOR - 7, "架着就该慢慢掉体力 " + h.vigor);
        float was = h.vigor;
        check(game.wounded(h.x + 60, h.y + 70, BLOW) == Combat.BLOCKED && game.souls == Game.SOULS && Math.abs(h.vigor - was + 20) < 0.1f, "挡住了应当只扣体力");
        run(game, 0.5f);
        check(game.wounded(h.x + 60, h.y + 70, DREAD) == Combat.HURT, "挡不住的招就是挡不住");
        run(game, 1.2f);
        check(game.wounded(h.x + 60, h.y + 70, CRUSH) == Combat.SMASHED && h.state == Hero.BROKEN && h.vigor == 0, "体力打空应当破势");
        game.press(16);
        run(game, 0.3f);
        check(h.state != Hero.GUARD, "破势之后架不起来");
        game.press(17);
        run(game, 6f);
        check(h.vigor == Hero.VIGOR && !h.shattered, "歇够了应当回满 " + h.vigor);

        where = "一直按着格挡";
        game = fresh(assets);
        h = game.hero;
        game.press(16);
        float held = 0;
        while (h.state == Hero.GUARD && held < 20) {
            game.update(1f / 120);
            held += 1f / 120;
        }
        check(held > 5 && held < 9 && h.state == Hero.BROKEN, "不能无限架着 " + held);
        System.out.printf("格挡：一直按着能架 %.1f 秒%n", held);

        where = "借势";
        game = fresh(assets);
        h = game.hero;
        h.vigor = 50;
        game.press(16);
        run(game, 0.08f);
        check(game.wounded(h.x + 60, h.y + 70, HEAVY) == Combat.PARRIED && h.vigor > 50, "刚架起来那一下应当借势 " + h.vigor);
        where = "乱按格挡";
        game = fresh(assets);
        h = game.hero;
        run(game, 0.5f);
        for (int i = 0; i < 6; i++) {
            game.press(16);
            run(game, 0.05f);
            game.press(17);
            run(game, 0.05f);
        }
        game.press(16);
        run(game, 0.05f);
        check(game.wounded(h.x + 60, h.y + 70, HEAVY) == Combat.BLOCKED, "一通乱按不该碰出借势");

        where = "格挡与别的动作";
        for (int a : new int[]{5, 6, 7, 8}) { // 出手之后随时可以收回来架住；架着也随时能出别的招
            game = fresh(assets);
            put(game, 0);
            game.press(a);
            run(game, 0.30f);
            game.press(16);
            run(game, 0.02f);
            expect(game, Hero.GUARD, "出招之后按格挡");
            game.press(a == 8 ? 0 : 2);
            check(game.hero.state == (a == 8 ? Hero.JUMP : Hero.DASH), "架着应当能随时走开 " + game.hero.state);
        }
    }

    // ---------------------------------------------------------------- 「朔」

    private static Game within(Assets assets, int stage, int move) {
        Game game = new Game(s -> {
        }, 3, assets);
        game.resize(1600, 0, 0);
        game.setAuto(false);
        run(game, 0.2f);
        game.fall(stage, move);
        if (move == Shade.PLUNGE) put(game, World.ABYSS - 1150, 200); // 头顶没有遮挡的地方
        return game;
    }

    private static float wounds(Game game, float seconds, java.util.function.Consumer<Game> react) {
        float lost = 0, souls = game.souls;
        for (int i = 0; i < seconds * 120; i++) {
            if (react != null) react.accept(game);
            game.update(1f / 120);
            if (game.souls < souls - 0.9f) lost++;
            souls = game.souls;
            if (game.shade.act == Shade.OPEN || game.shade.act == Shade.STALK) break;
        }
        return lost;
    }

    private static void shadow(Assets assets) {
        for (int stage = 0; stage < 2; stage++) {
            for (int move = Shade.SLASH; move <= (stage == 0 ? Shade.MAW : Shade.NIGHT); move++) {
                where = "朔 第 " + stage + " 段 " + Shade.MOVES[move];
                check(wounds(within(assets, stage, move), 14, null) >= 1, "站着不动应该挨打");
            }
        }
        where = "朔 坠日 有遮挡";
        Game under = within(assets, 0, Shade.PLUNGE);
        put(under, World.ABYSS - 930, 200);
        under.press(12);
        check(wounds(under, 6, null) == 0, "躲在悬台底下应该砸不到");
        where = "朔 坠日";
        check(wounds(within(assets, 0, Shade.PLUNGE), 6, q -> {
            if (q.shade.fallStep == 0 && q.shade.t > q.shade.follow()) q.press(11);
            else if (q.shade.t < 0.1f) q.press(12);
            for (int i = 0; i < Shade.WAVES; i++) if (q.shade.wt[i] < Shade.WAVE_TIME && Math.abs(q.shade.wx[i] - q.heroX()) < 170 && q.hero.grounded) q.press(0);
        }) == 0, "落点定住再走开、跳过震波，应该躲得开");

        where = "朔 掠影借势";
        Game game = within(assets, 0, Shade.SLASH);
        boolean raised = false;
        for (int f = 0; f < 120 * 3 && game.shade.act != Shade.OPEN; f++) {
            for (Shade.Line l : game.shade.lines) if (l.mode == 1 && l.wind - l.t < 0.05f && !raised) {
                raised = true;
                game.press(16);
            }
            game.update(1f / 120);
        }
        check(game.souls == Game.SOULS && game.shade.act == Shade.OPEN, "第一刀就该被借势弹开，露出破绽");

        where = "朔 识破分身";
        game = within(assets, 0, Shade.SPLIT);
        run(game, 0.4f);
        float hp = game.shade.hp;
        check(game.shade.images == 4, "该有四个影子");
        game.shade.hurt(50, false, 1);
        check(game.shade.act == Shade.OPEN && game.shade.images == 0 && hp - game.shade.hp > 50, "抢先打中真身应当破掉这一招");

        where = "朔 没破绽";
        game = within(assets, 0, 0);
        hp = game.shade.hp;
        run(game, 0.5f);
        game.shade.hurt(50, false, 1);
        check(hp - game.shade.hp < 15 && hp > game.shade.hp, "正面打应当几乎不疼");

        where = "朔 时停";
        game = within(assets, 1, Shade.HALT);
        while (game.shade.stasis <= 0) game.update(1f / 120);
        float x = game.hero.x, y = game.hero.y;
        for (int f = 0; f < 120; f++) {
            game.press(f % 10);
            game.press(16);
            game.update(1f / 120);
        }
        check(game.hero.x == x && game.hero.y == y, "时间停着，人不该动");
        for (int gap : new int[]{0, 1, 5, 6}) {
            where = "朔 时停 缺口 " + gap;
            game = within(assets, 1, Shade.HALT);
            while (game.shade.stasis <= 0) game.update(1f / 120);
            game.shade.gap = gap;
            float turn = M.cos(gap * M.TAU / Shade.BLADES) > 0 ? 11 : 10;
            boolean[] went = {false};
            check(wounds(game, 3, q -> {
                if (q.shade.stasis > 0) return;
                q.press((int) turn);
                if (!went[0] && q.shade.ringAge > Shade.STILL + 0.12f) {
                    went[0] = true;
                    q.press(2);
                }
            }) == 0, "从缺口应该出得去");
        }

        where = "朔 分段";
        game = within(assets, 0, 0);
        for (int i = 0; i < 80; i++) {
            game.update(1f / 120);
            game.shade.hurt(900, false, 1);
        }
        check(game.shade.stage == 1 && game.shade.hp == Shade.GATE[1] && game.shade.state == Shade.RAGE, "该停在裂口上");
        run(game, Shade.RAGE_TIME + 0.2f);
        check(game.shade.state == Shade.FIGHT && game.shade.act == Shade.NIGHT, "怒了之后天光全灭");
        for (int i = 0; i < 12 && game.souls > 1; i++) {
            game.wounded(game.hero.x, game.hero.y, DREAD);
            run(game, 1.3f);
        }
        game.souls = 1;
        while (game.wounded(game.hero.x, game.hero.y, DREAD) == Combat.MISS) game.update(1f / 120);
        check(game.world.inside && game.shade.hp == Shade.GATE[1] && game.shade.stage == 1 && game.souls == Game.SOULS, "魂火灭了应当还在领域里，从这一段重来");
        run(game, 1);

        where = "领域 穿底";
        for (int i = 0; i < 18; i++) { // 从哪儿掉下去都要能从天上落回来、落得住
            game = within(assets, 0, 0);
            game.press(12);
            game.hero.x = (World.ABYSS - 1550 + i * 182) * game.world.side;
            game.hero.y = -700;
            game.hero.grounded = false;
            game.hero.set(Hero.JUMP);
            float most = -9999;
            boolean landed = false;
            for (int f = 0; f < 120 * 9 && !landed; f++) {
                game.update(1f / 120);
                most = Math.max(most, game.hero.y);
                landed = game.hero.grounded;
                check(game.world.inside && Math.abs(game.heroX() - World.ABYSS) < 1760, "跑出领域了");
            }
            check(most > 1000 || landed, "没有从天上落回来 i=" + i);
        }

        where = "退出领域";
        game = within(assets, 0, 0);
        run(game, 0.5f);
        game.down(5, 1600 - 70 - 78 * 2, 46);
        game.up(5);
        run(game, 0.5f);
        check(!game.world.inside && !game.shade.present() && game.heroX() > 28000 && game.heroX() < 34000, "应当退回蚀顶外头 " + game.heroX());
        run(game, 1f);
        check(game.hero.grounded && game.souls == Game.SOULS, "应当站稳");
        game.start(30300, 2100);
        for (int f = 0; f < 60 * 14 && !game.shade.present(); f++) game.update(1f / 60);
        check(game.world.inside && game.shade.present() && game.shade.stage == 0, "壳已经碎过了，再走进来应当直接被拖进领域");

        where = "从地图重新开始";
        game.start(0, 5000);
        run(game, 1);
        check(!game.world.inside && !game.shade.present() && game.hero.grounded, "重开应当回到外头");

        // 乱按：不许陷进石头、飞出去、除零
        NullGfx g = new NullGfx();
        int went = 0, buried = 0;
        for (int seed = 0; seed < 14; seed++) {
            Random r = new Random(seed * 91L + 3);
            game = within(assets, seed % 2, -1);
            game.resize(1280 + seed % 4 * 160, 0, 0);
            for (int f = 0; f < 60 * 50; f++) {
                where = "朔 乱按 seed=" + seed + " frame=" + f + " x=" + (game.heroX() - World.ABYSS) + " y=" + game.heroY() + " act=" + game.shade.act;
                if (r.nextInt(11) == 0) game.press(r.nextInt(10));
                if (r.nextInt(40) == 0) game.press(10 + r.nextInt(9));
                if (r.nextInt(400) == 0) game.combat.energy = 1;
                if (r.nextInt(200) == 0) game.shade.hurt(200, false, 1);
                game.update(r.nextInt(200) == 0 ? 0.2f : 1f / 60);
                Shade s = game.shade;
                finite(game.heroX(), game.heroY(), s.x, s.y, s.rot, s.haloX, s.haloY, s.orbX, s.poolX, s.poolY, s.mawX, game.screenX());
                check(game.souls > 0 && game.souls <= Game.SOULS, "魂火数目不对 " + game.souls);
                Hero h = game.hero;
                buried = h.state != Hero.VAULT && game.world.solid(h.x, h.y + 26) != null ? buried + 1 : 0;
                check(buried < 6, "人陷在石头里");
                if (game.world.inside) {
                    check(Math.abs(game.heroX() - World.ABYSS) < 1760 && game.heroY() > World.DEEP - 200 && game.heroY() < 3500, "人飞出领域了");
                    check(!s.present() || Math.abs(s.x - World.ABYSS) < 2200 && s.y > -2000 && s.y < 3600, "它飞出领域了 " + s.y);
                } else {
                    went++;
                }
                if (f % 3 == 0) {
                    game.render(g);
                    check(g.depth == 0, "save/restore 不配对");
                }
            }
        }
        System.out.println("朔：各招都过了，乱按 14 局，其中打赢出去 " + went / 60 + " 秒");
        float sum = 0, lost = 0;
        for (int seed = 0; seed < 8; seed++) {
            where = "朔 对决 seed=" + seed;
            game = new Game(s -> {
            }, seed, assets);
            game.resize(1600, 0, 0);
            game.fall(0, -1);
            float t = 0, souls = game.souls;
            while (t < 300 && !game.boss.beaten) {
                game.update(1f / 60);
                t += 1f / 60;
                if (game.souls < souls - 0.9f) lost++;
                souls = game.souls;
            }
            check(game.boss.beaten, "应当打得赢");
            check(t > 45, "倒得太快 " + t);
            sum += t;
            run(game, 3);
            check(!game.world.inside && !game.shade.present() && game.abyss.phase == Abyss.OUT, "打完应当回到外头");
        }
        System.out.printf("朔：演示的他 8 场全胜，平均 %.0f 秒，每场挨打 %.1f 次%n", sum / 8, lost / 8);
    }

    /** 自动演示要能把整张地图走个来回 */
    private static void journey(Assets assets) {
        where = "走地图";
        Game game = new Game(s -> {
        }, 4, assets);
        game.resize(1600, 0, 0);
        float most = 0, least = 0, wounds = 0, souls = Game.SOULS;
        java.util.TreeSet<String> seen = new java.util.TreeSet<>();
        int f = 0;
        for (; f < 60 * 60 * 14 && (most < 31000 || least > -1000); f++) {
            game.update(1f / 60);
            most = Math.max(most, game.heroX());
            if (most >= 31000) least = Math.min(least, game.heroX());
            World.Region q = game.world.regionAt(game.hero.x, game.hero.y);
            if (q != null) seen.add(q.name);
            if (game.souls < souls - 0.9f) wounds++;
            souls = game.souls;
            if (f % (60 * 60) == 0) System.out.printf("  %d 分：x=%.0f y=%.0f%n", f / 3600, game.heroX(), game.heroY());
        }
        System.out.printf("走完一个来回 %.1f 分钟，挨打 %.0f 次，到过 %s%n", f / 3600f, wounds, seen);
        check(most >= 31000, "没走到蚀顶 " + most);
        check(least < -1000, "没走回来 " + least);
    }

    public static void main(String[] args) {
        int games = args.length > 0 ? Integer.parseInt(args[0]) : 12;
        Assets assets = new Assets(n -> new Tex(n, 512, 256));
        NullGfx g = new NullGfx();
        String only = System.getProperty("only", ""); // 例：-Donly=fight,duel 只跑这几组
        if (only.isEmpty() || only.contains("ward")) ward(assets);
        if (only.contains("fight")) fighting(assets);
        if (only.isEmpty() || only.contains("gesture")) gestures(assets);
        if (only.isEmpty() || only.contains("shade")) shadow(assets);
        if (only.isEmpty() || only.contains("duel")) duel(assets);
        if (only.isEmpty() || only.contains("journey")) journey(assets);
        if (!only.isEmpty() && !only.contains("mash")) return;
        int seen = 0, kinds = 0, wounds = 0, demos = 0, buried = 0;
        float[] starts = {0, 3600, 6500, 9000, 11200, 12600, 15400, 20500, 24500, 29500};
        for (int seed = 0; seed < games; seed++) {
            boolean demo = seed % 4 == 0; // 每四局有一局看自动演示
            Game game = new Game(s -> {
            }, seed, assets);
            game.resize(1280 + seed % 5 * 120, seed % 3 * 30, 0);
            game.setAuto(demo);
            game.start(starts[seed % starts.length], seed % 20 >= 10 ? -500 : 5000);
            Random r = new Random(seed * 31L + 7);
            float souls = Game.SOULS;
            if (demo) demos++;
            for (int f = 0; f < 60 * 90; f++) {
                where = "seed=" + seed + " frame=" + f + " x=" + game.heroX() + " y=" + game.heroY() + " state=" + game.heroState();
                if (!demo && r.nextInt(14) == 0) game.press(r.nextInt(10));
                if (!demo && r.nextInt(70) == 0) game.press(10 + r.nextInt(5));
                if (!demo && r.nextInt(120) == 0) game.press(16);
                if (!demo && r.nextInt(260) == 0) game.press(17);
                if (!demo && r.nextInt(900) == 0) game.combat.energy = 1;
                if (!demo && r.nextInt(400) == 0) { // 手势路径也走一走
                    int p = r.nextInt(3), x = r.nextInt(1200), y = 90 + r.nextInt(600);
                    game.down(p, x, y);
                    game.move(p, x + r.nextInt(300) - 150, y + r.nextInt(200) - 100);
                    if (r.nextBoolean()) game.up(p);
                    if (r.nextInt(5) == 0) game.cancel();
                }
                game.update(r.nextInt(200) == 0 ? 0.2f : 1f / (r.nextBoolean() ? 60 : 120));
                finite(game.heroX(), game.heroY());
                check(game.heroY() > game.world.bottom - 60 && game.heroY() < 6000, "角色飞出世界");
                check(game.heroX() > game.world.left - 1 && game.heroX() < game.world.right + 1, "角色跑出地图");
                Hero h = game.hero;
                buried = h.state != Hero.VAULT && game.world.solid(h.x, h.y + 26) != null ? buried + 1 : 0;
                check(buried < 6, "人陷在石头里");
                Rig rig = game.hero.rig;
                for (float v : rig.p) finite(v);
                seen |= 1 << game.heroState();
                if (demo && game.souls < souls - 0.9f) wounds++;
                souls = game.souls;
                check(game.souls > 0 && game.souls <= Game.SOULS, "魂火数目不对 " + game.souls);
                for (Foe d : game.combat.foes) {
                    finite(d.x, d.y, d.squash);
                    if (d.alive) kinds |= 1 << d.kind;
                }
                if (f % 7 == 0) {
                    game.render(g);
                    check(g.depth == 0, "save/restore 不配对");
                }
            }
        }
        int moves = (1 << Hero.NAMES.length) - 1 & ~(1 << Hero.DOWN | 1 << Hero.THROWN); // 掀飞、倒地只有 BOSS 的重招才有，另有一处专门测
        check((kinds & 7) == 7, "有小怪没出现过 " + kinds);
        check((seen & moves) == moves, "有招式从没出现过 mask=" + Integer.toBinaryString(seen));
        System.out.printf("演示里平均每分钟挨打 %.1f 次%n", wounds / (demos * 1.5f));
        System.out.println("通过：" + games + " 局 × 90 秒");
    }
}
