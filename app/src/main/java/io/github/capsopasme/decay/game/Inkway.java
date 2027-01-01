package io.github.capsopasme.decay.game;

/**
 * 走笔：手指按在哪个高低，前头那管大笔就把墨画到哪个高低，人踏着自己画的墨走。
 * 下坡越滑越快，上坡攒成一跃：松手墨就断了，人从断处飞出去；再按下去又起一笔，从脚底下一直接到指尖。
 * 落回墨上时身子的去势和墨的坡度合得上，叫顺势，再快一截。前头有一行朱砂的描红，照着描完一段叫一气呵成。
 * 笔尖扫着的机关、妖怪一笔勾销；走过去的墨化成远山，山上自己长出松、竹、亭子，惊起几只鸟。
 */
final class Inkway {
    private static final int INK = 2, N = 190;
    /** 一格墨多宽；笔尖比人靠前多少；画的天地有多高 */
    private static final float STEP = 22, REACH = 540, LOW = 34, HIGH = 660, FALL = 2050;

    private final Soar s;
    private final Skim game;
    private final Puppet p;
    /** 一格一格的墨：在哪儿、多高、画上去多久了（负的是还没流到）、第几笔 */
    private final float[] ix = new float[N], iy = new float[N], it = new float[N];
    private final int[] id = new int[N], seed = new int[N];
    private int size, strokes, serial;
    /** 人在墨上；笔正按着；指尖要的高低、笔尖此刻的高低（世界）；笔按下去几成 */
    boolean riding, down;
    float want, penY, press;
    private float vy, slope, air, peak, speed, turn;
    private boolean sole;
    /** 顺势连着几回；刚才说的那句话 */
    int flow;
    private String said = "";
    private float saidAge = 9, sealAge = 9, sealX, sealY;
    private int sealWord;
    /** 描红从哪儿起、画到第几段；这一段描中了几成 */
    private float copyX;
    private int part = -1, good, all;
    private float bite, drip, nextDot, clock;
    private static final float PAGE = 1900;
    private static final String[] SEAL = {"一气呵成", "笔走龙蛇", "行云流水", "力透纸背"};

    Inkway(Soar soar, Assets.Loader l) {
        s = soar;
        game = soar.game;
        p = new Puppet(l, new String[]{"f_ink", "f_brush"}, new float[][][]{FlightArt.INK, FlightArt.BRUSHES});
    }

    void begin(boolean aloft) {
        Runner h = game.hero;
        size = 0;
        riding = down = sole = false;
        vy = aloft ? 260 : 860;
        slope = air = press = turn = 0;
        peak = h.y;
        want = s.base + 300;
        penY = want;
        speed = 1.1f;
        flow = 0;
        saidAge = sealAge = 9;
        copyX = h.x + 1250;
        nextDot = copyX;
        part = -1;
        good = all = 0;
    }

    void clear() {
        size = 0;
        saidAge = sealAge = 9;
    }

    void shift(float dx) {
        for (int i = 0; i < size; i++) ix[i] += dx;
        copyX += dx;
        nextDot += dx;
        sealX += dx;
    }

    /** 上划下划也认：把笔提起、按下一截 */
    void nudge(int d) {
        want = M.clamp(want + 150 * d, s.base + LOW, s.base + HIGH);
    }

    // ---------------------------------------------------------------- 描红

    /** 描红在那一处多高（离路面）；这儿该提笔就是 NONE */
    private float copy(float x) {
        float q = (x - copyX) / PAGE;
        if (q < 0) return Road.NONE;
        int k = (int) q, kind = (int) (M.hash(k * 7 + 31) * 5) % 5;
        if (k == 0) kind = 0;
        float u = q - k;
        switch (kind) {
            case 0: // 一捺：高处滑下来，到底一挑，飞出去
                return u > 0.70f ? Road.NONE : 430 - 370 * M.smooth(0.05f, 0.42f, u) + 250 * M.smooth(0.44f, 0.72f, u);
            case 1: // 两个浪
                return u > 0.86f ? Road.NONE : 250 + 165 * M.cos(u * M.TAU * 2.0f) * (1 - 0.15f * u);
            case 2: // 山字：三个尖，中间最高
                return u > 0.88f ? Road.NONE : 90 + Math.max(Math.max(210 * tent(u, 0.14f, 0.16f), 440 * tent(u, 0.44f, 0.22f)), 230 * tent(u, 0.74f, 0.16f));
            case 3: // 两段短撇，当中提一次笔
                return u > 0.34f && u < 0.50f || u > 0.84f ? Road.NONE : u < 0.42f ? 400 - 300 * M.smooth(0, 0.20f, u) + 150 * M.smooth(0.20f, 0.34f, u) : 420 - 330 * M.smooth(0.50f, 0.70f, u) + 190 * M.smooth(0.70f, 0.84f, u);
            default: // 悬腕：一路往上，越提越陡
                return u > 0.76f ? Road.NONE : 70 + 470 * u * u / (0.76f * 0.76f);
        }
    }

    private static float tent(float u, float at, float wide) {
        return M.smooth(0, 1, 1 - Math.min(1, Math.abs(u - at) / wide));
    }

    /** 描红一路摆着光屑；提笔的空当里照着飞出去的弧摆几粒 */
    private void dots() {
        Runner h = game.hero;
        float end = h.x + h.pace * Math.max(0, s.span - s.t - 0.6f) * 1.15f;
        while (nextDot < Math.min(h.x + 2100, end)) {
            float at = nextDot;
            nextDot += 92;
            float c = copy(at);
            if (c <= Road.NONE) {
                float back = 0;
                while (back < 700 && copy(at - back) <= Road.NONE) back += 30;
                float y0 = copy(at - back), y1 = copy(at - back - 60), k = M.clamp((y0 - y1) / 60, -0.3f, 1.1f), sec = back / (h.pace * 1.3f);
                c = y0 + (k * h.pace * 1.3f + 240) * sec - 0.5f * FALL * sec * sec;
                if (y1 <= Road.NONE || c < 60) continue;
            }
            float floor = game.road.hill(at);
            if (floor <= Road.NONE || Math.abs(floor - s.base) > 200) floor = s.base;
            game.loot(Loot.GLINT, at, floor + c + 52);
        }
    }

    // ---------------------------------------------------------------- 写

    private void add(float x, float y, float age) {
        if (size == N) {
            System.arraycopy(ix, 1, ix, 0, N - 1);
            System.arraycopy(iy, 1, iy, 0, N - 1);
            System.arraycopy(it, 1, it, 0, N - 1);
            System.arraycopy(id, 1, id, 0, N - 1);
            System.arraycopy(seed, 1, seed, 0, N - 1);
            size--;
        }
        ix[size] = x;
        iy[size] = y;
        it[size] = age;
        seed[size] = serial++;
        id[size++] = strokes;
    }

    /** 那一处的墨有多高，没有就是 NONE；顺手把坡度留在 lean 里 */
    private float lean;

    private float ink(float x) {
        for (int i = size - 2; i >= 0; i--) {
            if (ix[i] > x) continue;
            if (ix[i + 1] < x || id[i] != id[i + 1]) return Road.NONE;
            float w = ix[i + 1] - ix[i] + 1e-3f, u = (x - ix[i]) / w;
            float k0 = i > 0 && id[i - 1] == id[i] ? (iy[i + 1] - iy[i - 1]) / (ix[i + 1] - ix[i - 1]) : (iy[i + 1] - iy[i]) / w;
            float k1 = i + 2 < size && id[i + 2] == id[i] ? (iy[i + 2] - iy[i]) / (ix[i + 2] - ix[i]) : (iy[i + 1] - iy[i]) / w;
            lean = M.lerp(k0, k1, u);
            return M.lerp(iy[i], iy[i + 1], u) + (k0 - k1) * w * u * (1 - u) * 0.5f;
        }
        return Road.NONE;
    }

    /** 落笔：从脚底下（还踩着上一笔的话，从那一笔的梢上）一笔接到指尖 */
    private void touch(float tip, float aim) {
        Runner h = game.hero;
        float x0 = h.x + 8, y0 = h.y, k0 = M.clamp((riding ? slope : vy / Math.max(400, h.vx)), -1, 0.9f);
        boolean join = riding && size > 1 && ix[size - 1] > h.x + STEP;
        if (join) {
            x0 = ix[size - 1];
            y0 = iy[size - 1];
            k0 = M.clamp((iy[size - 1] - iy[size - 2]) / STEP, -1, 1);
        } else {
            strokes++;
            add(x0 - 30, y0 - k0 * 30, 0.2f);
            riding = true;
            sole = false;
            slope = k0;
            vy = 0;
        }
        float w = tip - x0;
        penY = M.clamp(aim, y0 - 0.95f * w, y0 + 0.95f * w);
        int n = Math.max(1, Math.round(w / STEP));
        for (int i = 1; i <= n; i++) {
            float u = i / (float) n, a = u * u, b = a * u;
            add(x0 + w * u, y0 * (2 * b - 3 * a + 1) + k0 * w * (b - 2 * a + u) + penY * (3 * a - 2 * b), -0.14f * u);
        }
        down = true;
        game.tune.play(Cue.BRUSH, 0);
        game.jolt(0.05f, 1);
        for (int i = 0; i < 8; i++) s.drop(tip + s.rng.range(-20, 30), penY + s.rng.range(-10, 20), s.rng.range(-200, 300), s.rng.range(-120, 420));
    }

    float tipX() {
        return game.hero.x + REACH;
    }

    private void write(float dt, float speedNow) {
        float fy = game.fingerAt(), tip = tipX();
        boolean on;
        if (game.auto) { // 机器人照着描红写
            float c = copy(tip + 20);
            on = c > Road.NONE || tip < copyX && s.t > 0.35f;
            if (c > Road.NONE) want = s.base + c;
        } else {
            on = game.touching() || game.hero.holding;
            if (on && fy > Road.NONE) want = fy;
        }
        want = M.clamp(want, s.base + LOW, s.base + HIGH);
        on &= s.t > 0.12f && s.t < s.span - 0.15f;
        float aim = M.clamp(s.roofs(tip, want, want - s.base > 300), s.base + LOW, s.base + HIGH + 200);
        if (on && !down) touch(tip, aim);
        else if (on) {
            float gap = tip - ix[size - 1];
            int n = (int) (gap / STEP);
            for (int i = 0; i < n; i++) {
                float to = M.lerp(penY, aim, 1 - (float) Math.exp(-15 * dt / n)), most = 1.12f * STEP, was = iy[size - 1];
                penY = M.clamp(to, was - most, was + most);
                add(ix[size - 1] + STEP, penY, 0);
                trace(ix[size - 1], penY - s.base);
            }
            if (n == 0) penY = M.approach(penY, M.clamp(aim, iy[size - 1] - 1.12f * gap, iy[size - 1] + 1.12f * gap), 15, dt);
        } else {
            if (down) {
                down = false;
                game.tune.play(Cue.BRUSH, 1);
            }
            penY = M.approach(penY, aim + 40, 8, dt);
        }
        press = M.approach(press, down ? 1 : 0, 14, dt);
        if (down) {
            drip -= dt;
            if (drip < 0) {
                drip = 0.05f;
                s.drop(tip + s.rng.range(-16, 16), penY + s.rng.range(-8, 10), s.rng.range(-120, 260), s.rng.range(-60, 220));
            }
        }
    }

    /** 描得准不准：一段一段地数 */
    private void trace(float x, float y) {
        float q = (x - copyX) / PAGE;
        if (q < 0) return;
        float c = copy(x);
        if (c > Road.NONE) {
            part = (int) q;
            all++;
            if (Math.abs(c - y) < 62) good++;
        }
    }

    private void judge() {
        if (part < 0 || all == 0) return;
        float q = (tipX() - copyX) / PAGE;
        boolean gap = copy(tipX()) <= Road.NONE && q - part > 0.6f;
        if ((int) q <= part && !gap) return;
        float u = good / (float) all;
        if (all > 24 && u > 0.74f) { // 一段描完了：盖个印
            sealAge = 0;
            sealWord = (sealWord + 1) % SEAL.length;
            sealX = tipX() - 40;
            sealY = Math.max(penY, s.base + 200) + 150;
            game.bonus += 30;
            game.tune.play(Cue.BRUSH, 2);
            game.jolt(0.25f, 2);
            game.lens.rush(0.03f);
            s.span += 0.35f;
            for (int i = 0; i < 9; i++) game.loot(Loot.GLINT, sealX + 120 + 46 * i, sealY - 60 + 90 * M.sin(i * M.PI / 8));
        }
        part = -1;
        good = all = 0;
    }

    private void say(String w) {
        said = w;
        saidAge = 0;
    }

    // ---------------------------------------------------------------- 走

    /** 这一步走到哪儿：横的归 {@link Soar}，竖的从这儿来 */
    float move(float dt, float x, float oy) {
        Runner h = game.hero;
        write(dt, h.vx);
        float v = (x - h.x) / dt, y;
        if (riding) {
            y = ink(x);
            if (y <= Road.NONE) { // 墨断了：飞出去
                riding = false;
                float k = slope;
                vy = k * v + 250 + 330 * M.smooth(0.15f, 0.8f, k);
                air = 0;
                peak = oy;
                turn = k > 0.25f ? 1 : 0;
                y = oy + vy * dt;
                if (vy > 420) {
                    game.tune.play(Cue.FLIP, 1);
                    game.lens.rush(0.04f);
                    for (int i = 0; i < 10; i++) s.drop(x - 20 + s.rng.range(-30, 30), oy + s.rng.range(-10, 10), s.rng.range(-420, 60), s.rng.range(-60, 360));
                }
            } else {
                slope = M.approach(slope, lean, 20, dt);
                speed += (-slope * 1.5f - (speed - 1.14f) * 0.75f) * dt;
                air = 0;
            }
        } else {
            air += dt;
            vy -= FALL * dt * (vy > 0 ? 0.86f : 1);
            y = oy + vy * dt;
            peak = Math.max(peak, y);
            float q = ink(x), floor = s.base + 22;
            for (Road.Roof r : game.road.roofs) if (r.live && x > r.x0 - 60 && x < r.x1 + 60) { // 甬道顶上那块石头
                if (oy >= r.top - 6) floor = Math.max(floor, r.top + 8);
                else if (y > r.under - Runner.TALL - 8) {
                    y = Math.max(floor, r.under - Runner.TALL - 8);
                    vy = Math.min(vy, 0);
                }
            }
            if (q > Road.NONE && y <= q && oy > q - 60 && vy < lean * v + 40) {
                float off = (float) Math.abs(Math.atan2(vy, v) - Math.atan(lean));
                land(off < 0.34f, x, q);
                slope = lean;
                riding = true;
                y = q;
            } else if (y <= floor) { // 贴着地：脚底下自己洇出一线墨，伤不着
                if (!sole && air > 0.25f) land(false, x, floor);
                y = floor;
                vy = 0;
                air = 0;
                slope = M.approach(slope, 0, 10, dt);
                sole = true;
            } else sole = false;
            speed += (1.12f - speed) * 0.4f * dt;
        }
        speed = M.clamp(speed, 1.0f, 1.72f);
        return y;
    }

    private void land(boolean smooth, float x, float y) {
        boolean far = air > 0.55f;
        if (smooth && far) {
            flow++;
            speed += 0.16f;
            game.bonus += 6 * Math.min(8, flow);
            say(flow < 2 ? "顺势" : "顺势 ×" + flow);
            game.tune.play(Cue.GLINT, 4 + Math.min(10, flow * 2));
            game.lens.rush(0.05f);
            game.motes.ring(x, y + 6, 170 + 12 * flow, 0.45f, 6, 500, 0xC8FFE9C0);
        } else {
            if (!smooth) flow = 0;
            game.tune.play(Cue.LAND, 0);
        }
        game.jolt(smooth ? 0.10f : 0.2f, 1);
        for (int i = 0; i < 9; i++) s.drop(x + s.rng.range(-40, 40), y + s.rng.range(0, 8), s.rng.range(-360, 260), s.rng.range(40, 420));
        air = 0;
        turn = 0;
    }

    float swift() {
        return speed - 1;
    }

    /** 身子怎么摆：腾空攒足了劲就翻一个，落回墨上顺着坡 */
    void pose(Runner h, float dt) {
        if (!riding && turn > 0 && air < 0.62f && vy > -700) {
            h.stance = Runner.OPEN;
            h.pitch = -360 * M.smooth(0.04f, 0.60f, air);
            h.stiff = 30;
        } else {
            h.stance = riding || sole ? slope < -0.35f ? Runner.CARVE : Runner.SURF : Runner.OPEN;
            h.pitch = riding || sole ? -M.clamp((float) Math.toDegrees(Math.atan(slope)), -42, 42) * 0.85f : M.clamp(-vy * 0.012f, -16, 14);
            h.stiff = 16;
            if (turn > 0 && air >= 0.62f) turn = 0;
        }
    }

    void step(float dt) {
        clock += dt;
        saidAge += dt;
        sealAge += dt;
        for (int i = 0; i < size; i++) it[i] += dt;
        int cut = 0;
        while (cut < size && ix[cut] < game.hero.x - 1500) cut++;
        if (cut > 0) {
            size -= cut;
            System.arraycopy(ix, cut, ix, 0, size);
            System.arraycopy(iy, cut, iy, 0, size);
            System.arraycopy(it, cut, it, 0, size);
            System.arraycopy(id, cut, id, 0, size);
            System.arraycopy(seed, cut, seed, 0, size);
        }
    }

    /** 正飞着：摆描红、数描得准不准、笔尖扫着什么勾掉什么 */
    void live(float dt) {
        dots();
        judge();
        if (!down) return;
        float tip = tipX();
        for (Peril q : game.perils) if (q.live && Math.abs(q.x - tip) < 96 && Math.abs(q.y - penY) < 190) game.shatter(q, true);
        bite -= dt;
        if (bite > 0) return;
        for (Mob m : game.mobs) {
            if (!m.live || Math.abs(m.x - tip) > 130 || Math.abs(m.midY() - penY) > 200) continue;
            game.strike(m, 16, true);
            bite = 0.16f;
        }
        if (game.titan.live && Math.abs(game.titan.x - tip) < game.titan.girth() + 60) {
            game.titan.hit(8, tip, penY);
            bite = 0.2f;
        }
    }

    // ---------------------------------------------------------------- 画

    private float white;

    void tone(float w) {
        white = w;
    }

    private int ink(float thin, float a) {
        return M.alpha(M.mix(M.mix(0xFF10131C, 0xFF4A5468, thin), M.mix(0xFFF2F4FF, 0xFFA8B8E8, thin), white), M.clamp(a, 0, 1));
    }

    private float wide(int i) { // 提按：下笔重、走得快就轻，一笔两头尖
        float k = i > 0 && id[i - 1] == id[i] ? (iy[i] - iy[i - 1]) / STEP : 0, w = 25 - 11 * M.clamp(k, -0.4f, 1) + 15 * (M.lerp(M.hash(seed[i] / 8 * 3), M.hash(seed[i] / 8 * 3 + 3), seed[i] % 8 / 8f) - 0.5f);
        int a = 0, b = 0;
        while (a < 5 && i - a > 0 && id[i - a - 1] == id[i]) a++;
        while (b < 5 && i + b + 1 < size && id[i + b + 1] == id[i]) b++;
        return w * (0.25f + 0.15f * a) * (b < 5 && !(down && id[i] == strokes) ? 0.15f + 0.17f * b : 1);
    }

    /** 垫在人身后：远山、草木、描红、墨 */
    void behind(Gfx g, View v, float a) {
        float end = a;
        mountains(g, v, end);
        if (s.kind == Loot.BRUSH) copybook(g, v, a);
        line(g, v, end);
        if (s.kind == Loot.BRUSH) pen(g, v, a);
        seal(g, v);
    }

    private void mountains(Gfx g, View v, float a) {
        if (size < 2) return;
        Mesh m = game.mesh.begin(g);
        for (int i = 0; i + 1 < size; i++) { // 墨往下洇开，成了山
            if (id[i] != id[i + 1] || it[i + 1] < 0) continue;
            float x0 = v.sx(ix[i], 0), x1 = v.sx(ix[i + 1], 0), y0 = v.sy(iy[i], 0), y1 = v.sy(iy[i + 1], 0), q0 = soak(i) * a, q1 = soak(i + 1) * a;
            float d0 = 40 + 430 * grown(i), d1 = 40 + 430 * grown(i + 1);
            m.quad(x0, y0, x1, y1, x1, y1 + d1 * 0.22f, x0, y0 + d0 * 0.22f, ink(0.30f, 0.74f * q0), ink(0.30f, 0.74f * q1), ink(0.6f, 0.40f * q1), ink(0.6f, 0.40f * q0));
            m.quad(x0, y0 + d0 * 0.22f, x1, y1 + d1 * 0.22f, x1, y1 + d1, x0, y0 + d0, ink(0.6f, 0.40f * q0), ink(0.6f, 0.40f * q1), ink(0.8f, 0), ink(0.8f, 0));
        }
        m.end();
        p.begin(g, 1, 0, 0, 1);
        p.rimGain = 0;
        p.wash = M.mix(0xFF1A1F2B, 0xFFE4EAFF, white);
        for (int pass = 0; pass < 2; pass++) for (int i = 2; i + 2 < size; i++) { // 先远处的峰，再近处的树
            if (id[i - 2] != id[i + 2]) continue;
            int seed = this.seed[i];
            if (pass == 0 ? seed % 11 != 0 : seed % 7 != 0) continue;
            float r = M.hash(seed * 31 + 7), k = (iy[i + 2] - iy[i - 2]) / (ix[i + 2] - ix[i - 2]), t = it[i] - 0.10f - 0.25f * M.hash(seed);
            if (t <= 0) continue;
            float pop = M.smooth(0, 0.5f, t), over = 1 + 0.16f * M.sin(Math.min(1, t / 0.7f) * M.PI) * (1 - Math.min(1, t / 0.9f)), x = v.sx(ix[i], 0), y = -v.sy(iy[i], 0), q = a * fade(i);
            if (pass == 0) {
                p.push();
                p.at(x - 40 * M.hash(seed + 3), y - 170 - 60 * r + 60 * pop, 0, (r < 0.5f ? 1 : -1) * (0.95f + 0.5f * r), (0.95f + 0.5f * r) * (0.5f + 0.5f * pop));
                p.put(r < 0.55f ? FlightArt.MOUNT0 : FlightArt.MOUNT1, 1, 0.72f * pop * q);
                p.pop();
                continue;
            }
            if (r > 0.80f) { // 惊起来的鸟
                for (int b = 0; b < 3; b++) {
                    float f = t * 1.3f + b * 0.2f;
                    p.push();
                    p.at(x + 60 * f + 46 * b, y + 60 + 150 * f - 22 * b, 0.1f, 0.9f - 0.12f * b, 0.9f - 0.12f * b);
                    p.put(M.sin(clock * 11 + b * 1.7f + seed) > 0 ? FlightArt.BIRD0 : FlightArt.BIRD1, 1, 0.9f * q * M.smooth(0, 0.2f, t) * M.smooth(2.6f, 1.6f, t));
                    p.pop();
                }
                continue;
            }
            if (Math.abs(k) > 0.62f) continue;
            int part = r < 0.22f ? FlightArt.PINE0 : r < 0.40f ? FlightArt.PINE1 : r < 0.54f ? FlightArt.BAMBOO0 : r < 0.70f ? FlightArt.BAMBOO1 : Math.abs(k) < 0.25f ? FlightArt.PAVILION : FlightArt.PINE1;
            float big = (0.78f + 0.42f * M.hash(seed * 5 + 1)) * (part == FlightArt.PAVILION ? 0.9f : 1), sway = 0.02f * M.sin(clock * 1.7f + seed);
            p.push();
            p.at(x, y - 5, k * 0.35f + sway, big * (M.hash(seed + 9) < 0.5f ? -1 : 1) * (0.55f + 0.45f * pop), big * pop * over);
            p.put(part, 1, 0.86f * q);
            p.pop();
        }
        p.end();
        p.wash = -1;
    }

    private float soak(int i) {
        int a = 0, b = 0; // 一笔的两头，底下的山也跟着化开
        while (a < 9 && i - a > 0 && id[i - a - 1] == id[i]) a++;
        while (b < 9 && i + b + 1 < size && id[i + b + 1] == id[i]) b++;
        return M.smooth(0, 0.5f, it[i]) * fade(i) * M.smooth(0, 9, a) * (down && id[i] == strokes ? 1 : M.smooth(0, 9, b));
    }

    private float grown(int i) {
        return M.smooth(0, 1.4f, it[i]);
    }

    private float fade(int i) {
        return s.kind == Loot.BRUSH ? 1 : M.smooth(1.0f, 0, s.gone);
    }

    /** 前头的描红：一行朱砂细点 */
    private void copybook(Gfx g, View v, float a) {
        float from = Math.max(copyX, tipX() + 24), to = game.hero.x + 2000;
        int n = (int) Math.ceil((from - copyX) / 26);
        Mesh m = game.mesh.begin(g);
        for (float x = copyX + n * 26; x < to; x += 26) {
            float c = copy(x), d = copy(x + 15);
            if (c <= Road.NONE || d <= Road.NONE) continue;
            float q = a * M.smooth(to, to - 500, x) * M.smooth(0, 90, x - from + 60);
            m.line(v.sx(x, 0), v.sy(s.base + c, 0), v.sx(x + 15, 0), v.sy(s.base + d, 0), 5, 5, M.alpha(0xFFE8483C, 0.62f * q), M.alpha(0xFFE8483C, 0.62f * q));
        }
        m.end();
    }

    private final float[] lx = new float[2 * N];

    private void line(Gfx g, View v, float a) {
        if (size < 2) return;
        Mesh m = game.mesh.begin(g);
        for (int pass = 0; pass < 3; pass++) { // 先一圈洇开的水，再浓墨，再一丝高光
            for (int i = 0; i < size; ) {
                int j = i;
                while (j + 1 < size && id[j + 1] == id[i] && it[j + 1] >= 0) j++;
                if (j > i && it[i] >= 0) {
                    m.strip();
                    for (int k = i; k <= j; k++) {
                        int k0 = Math.max(i, k - 1), k1 = Math.min(j, k + 1);
                        float tx = ix[k1] - ix[k0], ty = -(iy[k1] - iy[k0]), l = M.hypot(tx, ty) + 1e-4f, w = wide(k), x = v.sx(ix[k], 0), y = v.sy(iy[k], 0) + w * 0.5f, wet = M.smooth(1.3f, 0.1f, it[k]), q = a * fade(k);
                        float up = pass == 0 ? w * 0.9f + 5 + 7 * wet : pass == 1 ? w * 0.62f : w * 0.34f, dn = pass == 0 ? w * 1.2f + 8 + 10 * wet : pass == 1 ? w * 0.72f : w * 0.34f - 3.4f;
                        float nx = -ty / l, ny = tx / l;
                        int c = pass == 0 ? ink(0.5f, 0.24f * q) : pass == 1 ? ink(0, 0.96f * q) : M.alpha(M.mix(0xFF9FB4E8, 0xFF4A5A98, white), (0.16f + 0.5f * wet) * q);
                        int c2 = pass == 0 ? ink(0.5f, 0) : c;
                        m.pair(x - nx * up, y - ny * up, pass == 0 ? c2 : c, x + nx * (pass == 2 ? -dn : dn), y + ny * (pass == 2 ? -dn : dn), pass == 0 ? c : c);
                    }
                }
                i = j + 1;
            }
        }
        for (int f = 0; f < 7; f++) for (int i = 0; i + 1 < size; i++) { // 飞白：笔肚子上开了岔，一丝一丝时断时续
            if (id[i] != id[i + 1] || it[i + 1] < 0) continue;
            float w0 = wide(i), w1 = wide(i + 1), off = f < 2 ? -0.60f - 0.09f * f : 0.74f + 0.115f * (f - 2), k = (iy[i + 1] - iy[i]) / (ix[i + 1] - ix[i]), q = a * fade(i) * M.smooth(0, 0.1f, it[i]);
            float a0 = dry(seed[i], f), a1 = dry(seed[i + 1], f);
            if (a0 + a1 < 0.04f) continue;
            float x0 = v.sx(ix[i], 0) + k * w0 * off, x1 = v.sx(ix[i + 1], 0) + k * w1 * off, y0 = v.sy(iy[i], 0) + w0 * (0.5f + off), y1 = v.sy(iy[i + 1], 0) + w1 * (0.5f + off);
            m.line(x0, y0, x1 + 1, y1, w0 * 0.11f + 0.5f, w1 * 0.11f + 0.5f, ink(0.1f, a0 * q), ink(0.1f, a1 * q));
        }
        m.end();
        if (sole && s.kind == Loot.BRUSH) { // 贴地那一线
            float x = v.sx(game.hero.x, 0), y = v.sy(game.hero.y, 0) + 5;
            m = game.mesh.begin(g);
            m.line(x - 260, y, x - 20, y, 1, 9, ink(0, 0), ink(0, 0.9f * a));
            m.line(x - 20, y, x + 70, y, 9, 0, ink(0, 0.9f * a), ink(0, 0.5f * a));
            m.end();
        }
    }

    /** 第 f 根毫在第 n 格上还有多少墨 */
    private static float dry(int n, int f) {
        int k = n / 7;
        float u = n % 7 / 7f, w = M.lerp(M.hash(k * 13 + f * 101), M.hash(k * 13 + 13 + f * 101), u);
        return M.smooth(0.34f + 0.05f * f, 0.66f + 0.04f * f, w) * (0.9f - 0.08f * f);
    }

    private void pen(Gfx g, View v, float a) {
        float x = v.sx(tipX(), 0), y = v.sy(penY, 0), k = down ? M.clamp((iy[size - 1] - iy[Math.max(0, size - 4)]) / (3 * STEP), -1, 1) : 0;
        g.glow(x, y, 90 + 30 * press, M.alpha(M.mix(0xFFFFF6E0, 0xFF0A0E20, white * 0.5f), 0.45f * a), false);
        g.glow(x, y, 54, M.alpha(0xFFFFD890, 0.35f * press * a), true);
        p.begin(g, 1, x, y, 1);
        p.rimColor = 0xFFFFF0D8;
        p.rimGain = 0.5f + 0.5f * white;
        p.alpha = a * (0.55f + 0.45f * press);
        p.wash = -1;
        float bob = 1 - press;
        p.at(8 * bob, 26 * bob + 4 * M.sin(clock * 5) * bob, -0.50f - 0.20f * k + 0.05f * M.sin(clock * 3.1f), 1, 1 - 0.05f * press);
        p.put(FlightArt.PEN);
        p.end();
        p.rimGain = 1;
    }

    private void seal(Gfx g, View v) {
        if (sealAge > 1.8f) return;
        float t = sealAge, hit = M.smooth(0, 0.10f, t), a = hit * M.smooth(1.8f, 1.2f, t), k = 2.1f - 1.1f * hit + 0.06f * M.smooth(0.25f, 0.10f, t), x = v.sx(sealX, 0), y = v.sy(sealY, 0);
        p.begin(g, 1, x, y, k);
        p.rimGain = 0;
        p.alpha = a;
        p.wash = 0xFFC8281E;
        p.at(0, 0, 0.05f);
        p.put(FlightArt.CHOP);
        p.end();
        p.wash = -1;
        p.rimGain = 1;
        String w = SEAL[sealWord];
        for (int i = 0; i < 4; i++) g.text(w.substring(i, i + 1), x + (i < 2 ? 25 : -25) * k, y + (i % 2 == 0 ? -9 : 42) * k, 47 * k, M.alpha(0xFFFFF4E4, a), Gfx.CENTER);
    }

    void front(Gfx g, View v, float a) {
        if (saidAge > 0.8f || s.kind != Loot.BRUSH) return;
        float t = saidAge, q = M.smooth(0, 0.08f, t) * M.smooth(0.8f, 0.5f, t) * a, x = v.sx(game.hero.x, 0) + 10, y = v.sy(game.hero.y + 200 + 34 * t, 0);
        g.text(said, x + 2, y + 2, 42, M.alpha(0xB0100C1C, q), Gfx.CENTER);
        g.text(said, x, y, 42, M.alpha(0xFFFFE8B0, q), Gfx.CENTER);
    }

    /** 路上等着人捡的：一管小笔，正写着一道弯 */
    void token(Gfx g, float x, float y, float k, float time) {
        float u = (time * 0.55f) % 1.35f, w = Math.min(1, u);
        Mesh m = game.mesh.begin(g);
        float px = 0, py = 0;
        for (int i = 0; i <= 18; i++) {
            float q = i / 18f;
            if (q > w) break;
            float ax = x + (-46 + 78 * q) * k, ay = y + (24 - 24 * M.sin(q * 4.6f) * (1 - 0.3f * q)) * k;
            if (i > 0) m.line(px, py, ax, ay, (3 + 6 * M.sin(q * M.PI)) * k, (3 + 6 * M.sin(q * M.PI)) * k, ink(0, 0.95f), ink(0, 0.95f));
            px = ax;
            py = ay;
        }
        m.end();
        p.begin(g, 1, px, py, 1);
        p.rimColor = 0xFFFFF0D8;
        p.rimGain = 0.9f;
        p.alpha = 1;
        p.wash = -1;
        p.at(0, 0, -0.55f + 0.08f * M.sin(time * 5), 0.22f * k, 0.22f * k);
        p.put(FlightArt.PEN);
        p.end();
        p.rimGain = 1;
    }
}
