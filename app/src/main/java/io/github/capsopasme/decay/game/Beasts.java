package io.github.capsopasme.decay.game;

/**
 * 水墨画出来的飞行道具：聚气成形的剑、墨龙、大雁、云鲲。墨在亮处是黑的，到了夜里翻成月白，哪张地图上都看得清。
 * 怎么飞归 {@link Soar} 管，这儿只管画。
 */
final class Beasts {
    private static final int INK = 0, BEAST = 1;
    private final Soar s;
    private final Puppet p;
    private float clock, white;

    Beasts(Soar soar, Assets.Loader l) {
        s = soar;
        p = new Puppet(l, new String[]{"f_ink", "f_beast"}, new float[][][]{FlightArt.INK, FlightArt.BEAST});
    }

    void step(float dt) {
        clock += dt;
        float[] c = s.game.scape.tone();
        float lum = 0.30f * c[0] + 0.56f * c[1] + 0.14f * c[2];
        white = M.approach(white, M.smooth(0.50f, 0.40f, lum), 3, dt);
    }

    /** 墨色：0 浓墨、1 淡墨；夜里翻成月白 */
    private int ink(float thin) {
        return M.mix(M.mix(0xFF10131C, 0xFF4A5468, thin), M.mix(0xFFF2F4FF, 0xFFA8B8E8, thin), white);
    }

    private void on(Gfx g, int sheet, float x, float y, float a) {
        p.begin(g, sheet, x, y, 1);
        p.rimGain = 0;
        p.wash = sheet == INK ? ink(0) : -1;
        p.alpha = a;
    }

    /** 活物：浓淡是画好的，夜里描一圈月白的边 */
    private void beast(Gfx g, float x, float y, float a) {
        on(g, BEAST, x, y, a);
        p.rimColor = 0xFFE4ECFF;
        p.rimGain = 0.25f + 1.0f * white;
        p.rimK = 0.9f;
        int k = (int) (255 * (1 - 0.06f * white));
        p.wash = 0xFF000000 | k << 16 | k << 8 | 255;
    }

    private void off() {
        p.end();
        p.wash = -1;
        p.rimGain = p.rimK = 1;
    }

    /** 垫在墨底下的一团：亮处垫一点白雾，暗处垫一点夜色 */
    private void bed(Gfx g, float x, float y, float r, float a) {
        g.glow(x, y, r, M.alpha(M.mix(0xFFF4F0E6, 0xFF0A0E20, white), 0.34f * a), false);
    }

    // ---------------------------------------------------------------- 总管

    /** 散在原处的剑、蹬开的雁：道具收了也接着演完 */
    void remains(Gfx g, View v) {
        for (int i = 0; i < Soar.GHOSTS; i++) if (s.ghostT[i] < 0.62f) melt(g, v.sx(s.ghostX[i], 0), v.sy(s.ghostY[i], 0), s.ghostT[i] / 0.62f);
    }

    void behind(Gfx g, View v, float a) {
        Runner h = s.game.hero;
        float x = v.sx(h.x, 0), y = v.sy(h.y, 0);
        switch (s.kind) {
            case Loot.SWORD:
                sword(g, v, x, y, a);
                break;
            case Loot.DRAGON:
                dragon(g, v, x, y, a);
                break;
            case Loot.GOOSE:
                geese(g, v, x, y, a);
                break;
            default:
                clouds(g, v, a, false);
                whale(g, v, x, y, a);
                break;
        }
    }

    void front(Gfx g, View v, float a) {
        Runner h = s.game.hero;
        if (s.kind == Loot.KUN) clouds(g, v, a, true);
        else if (s.kind == Loot.DRAGON) mane(g, v.sx(h.x, 0), v.sy(h.y, 0), a);
        else if (s.kind == Loot.GOOSE) beatRing(g, v, a);
    }

    // ---------------------------------------------------------------- 御剑：聚气为剑

    /**
     * 剑不是一件东西，是一口气：先有几缕墨往一处走，走着走着收成剑脊，再凝成剑锋；身后一笔飞白。
     * formed 是聚起来多久了
     */
    private void sword(Gfx g, View v, float x, float y, float a) {
        Runner h = s.game.hero;
        float pitch = M.clamp((float) Math.atan2(h.vy, Math.max(200, h.vx)), -0.5f, 0.5f) * 0.8f, f = s.formed, cx = x + 34, cy = y + 10;
        float gather = M.smooth(0, 0.12f, f) * M.smooth(0.46f, 0.26f, f), solid = M.smooth(0.16f, 0.36f, f), breath = M.sin(s.t * 3.4f);
        bed(g, cx, cy, 250, a);
        stroke(g, v, x, cy, a);
        // 四下里的气往剑上走：一缕一缕，越近越快
        on(g, INK, cx, cy, a);
        for (int i = 0; i < 7; i++) {
            float u = (f * (f < 0.6f ? 2.4f : 0.8f) + M.hash(i * 7)) % 1, ang = M.TAU * M.hash(i * 3 + 1), r = (1 - u * u) * (f < 0.6f ? 240 : 130), q = M.sin(u * M.PI);
            p.push();
            p.at(-60 + 210 * (M.hash(i * 5) - 0.5f) + M.cos(ang) * r, M.sin(ang) * r * 0.62f, ang + 1.3f + u * 1.4f, 0.62f - 0.24f * u, 0.62f - 0.24f * u);
            p.put(FlightArt.WISP0 + i % 4, 1, q * (f < 0.6f ? 0.85f : 0.42f));
            p.pop();
        }
        p.push();
        p.at(0, 0, pitch);
        if (gather > 0.01f) { // 将成未成
            p.push();
            p.at(20 * (1 - solid), 0, 0, 0.62f + 0.10f * (1 - solid), (0.62f) * (1.5f - 0.5f * M.smooth(0, 0.4f, f)));
            p.put(FlightArt.GATHER, 1, gather);
            p.pop();
        }
        if (solid > 0.01f) {
            p.push(); // 剑身外头那层没收住的气，轻轻地吐纳
            p.at(-8, 0, 0, 0.62f, 0.62f * (1.12f + 0.10f * breath));
            p.put(FlightArt.GATHER, 1, 0.34f * solid);
            p.pop();
            p.at(0, 0, 0, 0.60f, 0.60f * (0.86f + 0.14f * solid));
            p.put(FlightArt.SWORD, 1, solid);
        }
        p.pop();
        off();
        if (solid > 0.5f) { // 锋口上一线寒光，从格跑到尖
            float run = (s.t * 0.9f) % 1.3f;
            if (run < 1) {
                float along = M.lerp(-40, 205, run), sx = cx + M.cos(pitch) * along, sy = cy - M.sin(pitch) * along;
                Mesh m = s.game.mesh.begin(g);
                m.additive(true);
                m.line(sx - 46 * M.cos(pitch), sy + 46 * M.sin(pitch), sx, sy, 0, 3.2f, 0x00FFFFFF, M.alpha(0xFFFFFFFF, 0.9f * M.sin(run * M.PI) * a));
                m.end();
                g.glow(sx, sy, 20, M.alpha(0xFFDDEBFF, 0.7f * M.sin(run * M.PI) * a), true);
            }
        }
    }

    private final float[] line = new float[2 * 24];

    /** 身后那一笔飞白：顺着走过的路拖，换层的地方自然就弯过去 */
    private void stroke(Gfx g, View v, float x, float y, float a) {
        on(g, INK, 0, 0, a);
        for (int k = 0; k < 3; k++) {
            int n = 18;
            float len = 560 - 130 * k, off = (k - 1) * 13;
            for (int i = 0; i < n; i++) { // 从尾到头
                float u = i / (n - 1f), back = len * (1 - u);
                line[i * 2] = x - 116 - back;
                float py = v.sy(s.pastY((int) (back / 7)), 0) + 10 + off;
                line[i * 2 + 1] = -(M.lerp(y + off, py, M.smooth(0, 60, back)) + 5 * M.sin(u * 7 - s.t * 8 + k * 2));
            }
            p.strip(FlightArt.DRY0 + k, line, n, k == 0 ? 0.80f : 0.95f, true, 1);
        }
        off();
    }

    /** 散掉：剑化成一团墨，往后头流开 */
    private void melt(Gfx g, float x, float y, float u) {
        float a = 1 - u;
        on(g, INK, x, y, a);
        p.push();
        p.at(-70 * u, 14 * u, 0, 0.62f + 0.16f * u, 0.62f + 0.40f * u);
        p.put(FlightArt.MELT, 1, a);
        p.pop();
        if (u < 0.4f) {
            p.push();
            p.at(0, 0, 0, 0.60f, 0.60f * (1 - 0.5f * u));
            p.put(FlightArt.SWORD, 1, 1 - u / 0.4f);
            p.pop();
        }
        for (int i = 0; i < 4; i++) {
            p.push();
            p.at(-150 + 100 * i - 60 * u, (30 + 40 * M.hash(i * 3)) * u * (i % 2 == 0 ? 1 : -1), i * 1.3f + u * 2, 0.5f + 0.4f * u, 0.5f + 0.4f * u);
            p.put(FlightArt.WISP0 + i, 1, 0.7f * a * M.smooth(0, 0.2f, u));
            p.pop();
        }
        off();
    }

    // ---------------------------------------------------------------- 墨龙

    private static final float BODY = 640;

    private void dragon(Gfx g, View v, float x, float y, float a) {
        float len = s.length, tail = 470;
        bed(g, x, y + 30, 300, a);
        beast(g, 0, 0, a);
        // 四只爪子在身子后头划
        for (int i = 0; i < 4; i++) {
            float d = i < 2 ? 190 + 46 * i : Math.min(len - 260, 560) + 46 * i;
            if (d > len - 120) continue;
            joint(v, d);
            p.push();
            p.at(jx, jy - 22, slope * 0.8f + 0.42f * M.sin(s.t * 6 + i * 1.6f) - 0.2f, i % 2 == 0 ? 0.66f : 0.80f, i % 2 == 0 ? 0.66f : 0.80f);
            p.put(FlightArt.CLAW0 + i, i % 2 == 0 ? 0.72f : 1);
            p.pop();
        }
        // 尾巴
        int n = 20;
        for (int i = 0; i < n; i++) {
            float u = i / (n - 1f);
            joint(v, len - tail * u);
            line[i * 2] = jx;
            line[i * 2 + 1] = jy + 34 * (1 - u) * (1 - u) * M.sin(s.t * 5 - u * 4);
        }
        p.strip(FlightArt.TAIL, line, n, 1.02f, true, 1);
        // 身子：一段一段接，长了就多接一段
        float body = len - tail - 70;
        int parts = Math.max(1, Math.round(body / BODY));
        for (int k = 0; k < parts; k++) {
            float d0 = 70 + body - body * k / parts, d1 = 70 + body - body * (k + 1) / parts;
            n = 22;
            for (int i = 0; i < n; i++) {
                joint(v, M.lerp(d0 + (k == 0 ? 8 : 1), d1 - (k == parts - 1 ? 40 : 1), i / (n - 1f)));
                line[i * 2] = jx;
                line[i * 2 + 1] = jy;
            }
            p.strip(FlightArt.BODY, line, n, 1, true, 1);
        }
        // 吃下去的那一口，亮着往后头传
        off();
        if (s.gulp > 0.01f) {
            joint(v, 60 + (1 - s.gulp) * 420);
            g.glow(jx, -jy, 74, M.alpha(0xFFFFE6A0, 0.7f * s.gulp * a), true);
        }
        head(g, v, x, y, a);
    }

    private float jx, jy, slope;

    /** 龙身上离头 d 远的那一点：画面横坐标，和朝上为正的纵坐标 */
    private void joint(View v, float d) {
        s.spine(d + 14);
        float x1 = v.sx(s.spineX(), 0), y1 = -v.sy(s.spineY(), 0);
        s.spine(d - 14);
        slope = (float) Math.atan2(-v.sy(s.spineY(), 0) - y1, v.sx(s.spineX(), 0) - x1);
        s.spine(d);
        jx = v.sx(s.spineX(), 0);
        jy = -v.sy(s.spineY(), 0);
    }

    private float hx, hy, ht;

    private void head(Gfx g, View v, float x, float y, float a) {
        joint(v, 34);
        Runner h = s.game.hero;
        ht = M.clamp((float) Math.atan2(h.vy, Math.max(300, h.vx)), -0.55f, 0.55f) * 0.75f + 0.04f * M.sin(s.t * 3);
        hx = jx + 62;
        hy = jy + 6;
        beast(g, 0, 0, a);
        p.push();
        p.at(hx, hy, ht);
        for (int i = 0; i < 2; i++) { // 颈后的鬃，一前一后地飘
            p.push();
            p.at(-70 - 26 * i, 10 - 8 * i, 0.16f * M.sin(s.t * 4 - i) - 0.15f + 0.3f * i, 0.95f, 0.95f);
            p.put(FlightArt.MANE0 + i, 0.92f);
            p.pop();
        }
        float gape = 0.05f + 0.34f * s.gulp + 0.04f * M.sin(s.t * 2.2f);
        p.push();
        p.at(56, -26, -gape);
        p.put(FlightArt.JAW);
        p.pop();
        p.put(FlightArt.HEAD);
        for (int i = 0; i < 2; i++) whisker(i);
        p.pop();
        off();
        float ex = 72, ey = 12, cs = M.cos(ht), sn = M.sin(ht); // 眼里一点青
        g.glow(hx + ex * cs - ey * sn, -(hy + ex * sn + ey * cs), 26, M.alpha(0xFF6AF0D8, 0.55f * a), true);
    }

    private void whisker(int i) {
        int n = 14;
        for (int k = 0; k < n; k++) { // 从鼻尖往后拖
            float u = k / (n - 1f);
            line[k * 2] = 126 - 190 * u - 26 * i;
            line[k * 2 + 1] = -8 + (i == 0 ? 46 : -34) * u + (8 + 22 * u) * M.sin(s.t * 6.4f - u * 5 + i * 1.9f) * u;
        }
        for (int k = 0; k < n / 2; k++) for (int c = 0; c < 2; c++) { // 画里是从左往右长的
            float q = line[k * 2 + c];
            line[k * 2 + c] = line[(n - 1 - k) * 2 + c];
            line[(n - 1 - k) * 2 + c] = q;
        }
        p.strip(FlightArt.WHISK0 + i, line, n, 0.22f, true, 1);
    }

    /** 压在人身前的一缕鬃：人是骑在里头的，不是贴在上头 */
    private void mane(Gfx g, float x, float y, float a) {
        beast(g, 0, 0, a * 0.96f);
        p.at(hx - 88, hy - 8, ht + 0.12f * M.sin(s.t * 4.4f + 1) + 0.06f, 0.62f, 0.62f);
        p.put(FlightArt.MANE0);
        off();
    }

    // ---------------------------------------------------------------- 踏雁

    private final class Feathers implements Puppet.Warp {
        float bend;

        @Override
        public void bend(float[] q) {
            float w = M.clamp(-q[0] / 330, 0, 1.1f);
            q[1] += bend * w * w * 150;
            q[0] += Math.abs(bend) * w * w * 26;
            q[2] = 1 - 0.10f * w * bend;
        }
    }

    private final Feathers feathers = new Feathers();

    /** 一只雁：phase 是扇到哪儿了；stoop 是被踩得一沉 */
    private void goose(float x, float y, float k, float phase, float tilt, float shade) {
        float beat = M.sin(phase), lag = M.sin(phase - 0.9f);
        p.push();
        p.at(x, y + 9 * k * beat, tilt, k, k);
        p.push(); // 远的那只翅膀
        p.at(8, 2, -0.10f - 0.62f * beat, 0.80f, 0.80f * (0.42f + 0.58f * Math.abs(M.cos(phase * 0.5f + 0.4f))));
        feathers.bend = 0.55f * lag;
        p.grid(FlightArt.WING0, 8, 4, feathers);
        p.pop();
        p.put(FlightArt.GOOSE, shade);
        p.push();
        p.at(-6, -4, -0.04f - 0.74f * beat, 1, 1 * (0.50f + 0.50f * Math.abs(M.cos(phase * 0.5f))));
        feathers.bend = 0.75f * lag;
        p.grid(FlightArt.WING0, 9, 4, feathers);
        p.pop();
        p.pop();
    }

    private void geese(Gfx g, View v, float x, float y, float a) {
        beast(g, 0, 0, a * 0.62f);
        for (int i = 1; i < 8; i++) { // 远处那一行人字
            int row = (i + 1) / 2, side = i % 2 == 0 ? 1 : -1;
            goose(x + 420 - row * 128 + 24 * M.sin(s.t * 0.7f), -(v.sy(s.base + 520, 0) - side * row * 34 + 8 * M.sin(s.t * 1.3f + i)), 0.34f, s.t * 8.6f + i * 1.1f, 0.03f, 0.9f);
        }
        off();
        float gx, gy, tilt = 0.03f;
        if (s.perch == 1) {
            gx = x - 4;
            gy = y + 34;
            tilt = -0.14f * M.sin(Math.min(1, s.leapT / 0.3f) * M.PI);
        } else { // 还在半空：下一只正从前头飞来接
            float left = s.leapSpan - s.leapT;
            gx = v.sx(s.toX, 0) + 330 * left;
            gy = v.sy(s.toY, 0) + 34 + 120 * left * left;
        }
        float nx = gx + 640, ny = v.sy(s.base + 300, 0) - 40 * M.sin(s.t * 0.9f); // 再下一只
        bed(g, gx, gy, 230, 1.5f * a);
        bed(g, nx, ny, 200, 1.2f * a);
        beast(g, 0, 0, a);
        if (s.leftT < 0.9f) { // 刚蹬开的那只，沉下去再自己飞起来
            float u = s.leftT / 0.9f;
            p.alpha = a * (1 - u * u);
            goose(v.sx(s.leftX - 240 * u, 0), -v.sy(s.leftY - 90 * M.sin(u * 2.4f), 0), 1, s.t * 10, -0.30f * M.sin(u * M.PI), 1);
            p.end();
            p.alpha = a;
        }
        goose(gx, -gy, 1.06f, s.t * (s.perch == 1 ? 13 : 9), tilt, 1);
        p.alpha = 0.92f * a;
        goose(nx, -ny, 0.9f, s.t * 9 + 2, 0.02f, 1);
        off();
    }

    /** 雁背上一圈墨：收到底的那一下点，就是踩准了 */
    private void beatRing(Gfx g, View v, float a) {
        Runner h = s.game.hero;
        float cx, cy, u;
        if (s.perch == 0) {
            u = M.clamp((s.leapSpan - s.leapT) / 0.42f, 0, 1);
            cx = v.sx(s.toX, 0);
            cy = v.sy(s.toY, 0) + 8;
        } else {
            u = 0;
            cx = v.sx(h.x, 0);
            cy = v.sy(h.y, 0) + 8;
        }
        if (u < 1 && s.span - s.t > 0.6f) {
            boolean now = s.perch == 1 && s.leapT < Soar.LATE;
            float k = (1.15f + 1.5f * u) * 0.62f, q = s.perch == 1 ? now ? 1 : 0.35f : 1 - u;
            on(g, INK, cx, cy, a * q);
            if (now) p.wash = 0xFFFFD27A;
            p.at(0, 0, 0, k, k * 0.42f);
            p.at(0, 0, -s.t * 2.2f);
            p.put(FlightArt.RING);
            off();
            if (now) g.glow(cx, cy, 150, M.alpha(0xFFFFD27A, 0.45f * a), true);
        }
        if (s.judged > 0 && s.judgedAge < 0.7f) {
            float t = s.judgedAge, q = M.smooth(0, 0.08f, t) * M.smooth(0.7f, 0.4f, t);
            String word = s.combo < 2 ? "踏准" : "踏准 ×" + s.combo;
            float tx = v.sx(h.x, 0) + 10, ty = v.sy(h.y + 190 + 30 * t, 0);
            g.text(word, tx + 2, ty + 2, 42, M.alpha(0xB0100C1C, q), Gfx.CENTER);
            g.text(word, tx, ty, 42, M.alpha(0xFFFFE8B0, q), Gfx.CENTER);
        }
    }

    // ---------------------------------------------------------------- 云鲲

    private final class Swim implements Puppet.Warp {
        float wave, lean;

        @Override
        public void bend(float[] q) {
            float w = M.clamp(-(q[0] - 40) / 900, -0.4f, 1), k = w * Math.abs(w);
            q[1] += 74 * k * M.sin(wave - w * 2.6f) - 90 * k * lean;
            q[0] += 10 * k * M.cos(wave - w * 2.6f);
        }
    }

    private final Swim swim = new Swim();

    private void whale(Gfx g, View v, float x, float y, float a) {
        Runner h = s.game.hero;
        float rot = M.clamp((float) Math.atan2(s.vy, 1100), -0.62f, 0.62f) * 0.8f;
        beast(g, x, y, a);
        p.rimGain *= 0.7f;
        swim.wave = s.t * 3.2f;
        swim.lean = M.clamp(s.vy / 900, -1, 1);
        p.at(-40, -36, rot, 0.80f, 0.80f);
        p.grid(FlightArt.KUN, 18, 7, swim);
        off();
        if (s.charge > 0.02f) { // 蓄着势：背上一圈圈水光往身上收
            Mesh m = s.game.mesh.begin(g);
            m.additive(true);
            for (int i = 0; i < 3; i++) {
                float u = (s.t * 1.6f + i / 3f) % 1, r = 250 * (1 - u) + 40;
                m.arc(x, y - 20, r, 4 * u + 1, 0, M.TAU, false, M.alpha(0xFFA8F0F0, 0.6f * s.charge * M.sin(u * M.PI) * a));
            }
            m.end();
            g.glow(x, y - 20, 170, M.alpha(0xFF7AE8E8, 0.35f * s.charge * a), true);
        }
    }

    /** 云海：底下一层在鲲身后，上头一层盖住它的肚子 */
    private void clouds(Gfx g, View v, float a, boolean near) {
        float in = a * M.smooth(0, 0.8f, s.t) * M.smooth(0, 0.8f, s.span + 0.6f - s.t), w = s.game.width, y = v.sy(s.sea, 0), step = near ? 190 : 230, par = near ? 1 : 0.8f;
        double run = s.game.scape.origin + v.camX * par;
        float z = Math.max(0.5f, s.game.zoom), half = w / z + 420, mid = v.sx(s.game.hero.x, 0) + 240;
        Mesh m = s.game.mesh.begin(g);
        float[] c = s.game.scape.tone(); // 云海沾着这片天的颜色
        int sky = 0xFF000000 | (int) (255 * M.clamp(c[0], 0, 1)) << 16 | (int) (255 * M.clamp(c[1], 0, 1)) << 8 | (int) (255 * M.clamp(c[2], 0, 1));
        int mist = M.mix(M.mix(0xFFF2F6F4, 0xFF8AA4B4, white), sky, 0.34f), low = M.mix(M.mix(0xFFD4E2E2, 0xFF2A4054, white), sky, 0.45f);
        float top = y + (near ? 62 : 26);
        m.quad(mid - half, top, mid + half, top, mid + half, top + 120, mid - half, top + 120, M.alpha(mist, 0), M.alpha(mist, 0), M.alpha(mist, 0.80f * in), M.alpha(mist, 0.80f * in));
        m.quad(mid - half, top + 120, mid + half, top + 120, mid + half, top + 900, mid - half, top + 900, M.alpha(mist, 0.80f * in), M.alpha(mist, 0.80f * in), M.alpha(low, 0.94f * in), M.alpha(low, 0.94f * in));
        m.end();
        beast(g, 0, 0, in);
        p.rimGain = 0;
        int tint = M.mix(M.mix(0xFFFFFFFF, 0xFF9AB4CC, white), sky, 0.16f);
        p.wash = near ? tint : M.mix(tint, 0xFF8AA0B8, 0.35f);
        for (int row = 0; row < (near ? 3 : 1); row++) { // 近处再压两排，越近越大、越淡、走得越快
            float big = 1 + 0.55f * row, gap = step * (1 + 0.45f * row), drop = near ? 74 + 165 * row : 30;
            double pass = run + v.camX * 0.28f * row;
            if (row > 0) p.wash = M.mix(tint, mist, 0.45f + 0.15f * row);
            p.alpha = in * (1 - 0.32f * row);
            long first = (long) Math.floor((pass - half) / gap);
            for (int i = 0; i < 2 * half / gap + 2; i++) {
                long n = first + i;
                int seed = (int) (n * 31 + (near ? 7 : 3) + row * 131);
                float cx = (float) (n * gap - pass) + mid + (row > 0 ? 150 * (M.hash(seed + 9) - 0.5f) : 0), bob = (9 + 4 * row) * M.sin(clock * (1.5f - 0.3f * row) + seed), k = big * (near ? 0.92f : 0.80f) * (0.8f + 0.45f * M.hash(seed));
                float wash = row > 0 ? 0 : M.smooth(0.7f, 0, s.breach) * M.smooth(560, 60, Math.abs(cx - mid + 240)) * 70;
                p.push();
                p.at(cx + 60 * (M.hash(seed + 1) - 0.5f), -(y + drop + 26 * M.hash(seed + 2) - bob - wash), 0.05f * M.sin(clock + seed), M.hash(seed + 3) < 0.5f ? -k : k, k);
                p.put(M.hash(seed + 4) < (row == 0 ? 0.62f : 0.35f) ? FlightArt.WAVE0 + (int) (M.hash(seed + 5) * 3) % 3 : FlightArt.PUFF0 + (int) (M.hash(seed + 6) * 3) % 3);
                p.pop();
            }
        }
        off();
        if (near && s.breach < 0.8f) { // 出水、入水那一下的浪花
            float u = s.breach / 0.8f, x = v.sx(s.game.hero.x, 0);
            beast(g, x, y + 40, in * (1 - u * u));
            p.rimGain = 0;
            for (int i = -1; i <= 1; i += 2) {
                p.push();
                p.at(i * (90 + 210 * u), 60 * M.sin(u * M.PI), i * -0.3f * u, i * (0.9f + 0.5f * u), 0.9f + 0.7f * M.sin(u * M.PI));
                p.put(FlightArt.WAVE1);
                p.pop();
            }
            off();
        }
    }

    // ---------------------------------------------------------------- 飘着的羽毛和墨点

    void bits(Gfx g, View v, float[] x, float[] y, float[] vx, float[] vy, float[] t, float[] life, float[] size, int kind) {
        on(g, BEAST, 0, 0, 1);
        p.wash = -1;
        for (int i = 0; i < x.length; i++) { // 羽毛翻着往下飘
            if (t[i] >= life[i] || size[i] <= 10) continue;
            float u = t[i] / life[i], a = M.smooth(0, 0.08f, u) * (1 - u * u), flat = M.sin(t[i] * 4.4f + i * 1.7f), k = size[i] / 34;
            p.push();
            p.at(v.sx(x[i], 0), -v.sy(y[i], 0), t[i] * 2.2f * (i % 2 == 0 ? 1 : -1) + i, k, k * (0.35f + 0.65f * Math.abs(flat)));
            p.put(FlightArt.PLUME0 + i % 3, 1, a);
            p.pop();
        }
        p.end();
        on(g, INK, 0, 0, 1);
        if (kind == Loot.KUN) p.wash = M.mix(0xFFEAF4F4, 0xFFB8D4E0, white);
        for (int i = 0; i < x.length; i++) { // 墨点
            if (t[i] >= life[i] || size[i] > 10) continue;
            float u = t[i] / life[i], k = size[i] / 46;
            p.push();
            p.at(v.sx(x[i], 0), -v.sy(y[i], 0), (float) Math.atan2(vy[i], vx[i]), k * (1 + 0.0012f * Math.abs(vx[i])), k);
            p.put(FlightArt.SPLAT1 + i % 2, 1, 1 - u * u);
            p.pop();
        }
        off();
    }

    // ---------------------------------------------------------------- 路上等着人捡的

    void token(Gfx g, int kind, float x, float y, float k, float time) {
        bed(g, x, y, 96, 1.4f);
        on(g, INK, x, y, 1); // 都悬在一笔圆相里
        p.at(0, 0, -time * 0.7f, 0.50f * k, 0.50f * k);
        p.put(FlightArt.RING, 1, kind == Loot.SWORD ? 0.75f : 0.5f);
        off();
        switch (kind) {
            case Loot.SWORD: { // 一口将成未成的剑
                on(g, INK, x, y, 1);
                float form = 0.5f + 0.5f * M.sin(time * 1.7f);
                p.at(0, 0, 0.72f + 0.08f * M.sin(time * 1.6f), 0.24f * k, 0.24f * k);
                p.put(FlightArt.SWORD, 1, 0.55f + 0.45f * form);
                p.put(FlightArt.GATHER, 1, 0.7f * (1 - form));
                off();
                break;
            }
            case Loot.DRAGON: // 盘成一团的小龙
                beast(g, x, y, 1);
                int n = 22;
                for (int i = 0; i < n; i++) {
                    float u = i / (n - 1f), a = 3.9f - u * 5.6f + time * 0.5f, r = (30 + 24 * u) * k;
                    line[i * 2] = M.cos(a) * r;
                    line[i * 2 + 1] = M.sin(a) * r * 0.86f;
                }
                p.strip(FlightArt.TAIL, line, n, 0.30f * k, true, 1);
                float a1 = 3.9f - 5.6f + time * 0.5f;
                p.at(M.cos(a1) * 54 * k, M.sin(a1) * 54 * k * 0.86f, a1 - M.PI / 2, 0.36f * k, 0.36f * k);
                p.put(FlightArt.HEAD);
                off();
                break;
            case Loot.GOOSE:
                beast(g, x + 10, y, 1);
                goose(0, 0, 0.44f * k, time * 7, 0.06f, 1);
                off();
                break;
            default:
                beast(g, x, y, 1);
                swim.wave = time * 3;
                swim.lean = 0;
                p.at(42 * k, -4, 0.06f * M.sin(time * 1.4f), 0.17f * k, 0.17f * k);
                p.grid(FlightArt.KUN, 12, 4, swim);
                p.pop0();
                p.at(-20 * k, -26 * k, 0, 0.26f * k, 0.26f * k);
                p.put(FlightArt.WAVE1);
                p.at(200, -10, 0);
                p.put(FlightArt.WAVE2);
                off();
        }
    }
}
