package io.github.capsopasme.decay.game;

/**
 * 骸：一条只剩骨头的长龙，肋骨里烧着火。昂首是要扑；扎进地里就看哪儿冒火星，它会从那儿窜出来；仰头吸气是要喷；
 * 拆下来的骨矛一根根点着了才飞；从身后探出尾刃，看它停在哪一层。半血以后火从骨缝里烧成青白。
 */
final class Wyrm extends Titan {
    private static final int LUNGE = 0, BURROW = 1, BREATH = 2, SPEARS = 3, TAIL = 4;
    private static final float U = 56;

    /** 头走过的路；身子一节节跟着 */
    private static final int PATH = 620, LINKS = 21;
    private final float[] hx = new float[PATH], hy = new float[PATH];
    private int head;
    private int hops, hop;
    private float gape;
    /** 尾刃：探出来几成、甩到哪儿了 */
    private float tailOut, tailX, tailY;

    Wyrm(Skim game) {
        super(game, WYRM);
    }

    @Override
    void enter() {
        head = 0;
        tailOut = gape = 0;
        for (int i = 0; i < PATH; i++) {
            hx[i] = x + i * 6;
            hy[i] = y;
        }
    }

    private void rewind() {
        for (int i = 0; i < PATH; i++) {
            int k = (head - i + PATH) % PATH;
            hx[k] = game.hero.x + off + i * 6;
            hy[k] = base + lift + i * 1.5f;
        }
    }

    @Override
    float homeX() {
        return 700 + 90 * M.sin(age * 1.0f);
    }

    @Override
    float homeY() {
        return 330 + 95 * M.sin(age * 2.0f);
    }

    @Override
    float muzzleX() {
        return -190;
    }

    @Override
    float muzzleY() {
        return -14;
    }

    @Override
    float girth() {
        return 112;
    }

    @Override
    boolean dashing() {
        return act == LUNGE;
    }

    @Override
    boolean open() {
        return super.open() && !(act == LUNGE && at > wind && off < 200) && lift > 60;
    }

    @Override
    boolean buried() {
        return act == BURROW;
    }

    @Override
    float plan() {
        float g = gap();
        int m = roll(LUNGE, BURROW, BREATH, SPEARS, TAIL);
        switch (m) {
            case LUNGE:
                queue(LUNGE, flip(), 0);
                if (angry) queue(LUNGE, flip(), 0);
                break;
            case BREATH:
                queue(BREATH, flip(), 0);
                if (angry) queue(TAIL, flip(), 0);
                break;
            case SPEARS: {
                int n = angry ? 5 : 3;
                for (int i = 0; i < n; i++) queue(SPEARS, flip(), i * g);
                break;
            }
            case TAIL:
                queue(TAIL, flip(), 0);
                queue(TAIL, flip(), 0);
                break;
            default:
                queue(BURROW, LOW, 0);
        }
        return 0.9f;
    }

    @Override
    void begin() {
        switch (act) {
            case LUNGE:
                wind = tell(1.25f);
                tail = 1.45f;
                break;
            case BURROW:
                hops = angry ? 3 : 2;
                hop = 0;
                wind = tell(1.60f);
                rain(wind, hops, HOP, 2);
                tail = hops * HOP + 0.4f;
                break;
            case BREATH:
                wind = tell(1.40f);
                ray(wind, aim, 0.42f);
                tail = 0.7f;
                break;
            case SPEARS:
                wind = 0.62f;
                tail = 0.12f;
                break;
            default:
                wind = tell(1.20f);
                swing(wind, aim);
                tail = 0.42f;
        }
        warn(aim);
    }

    /** 每一窜隔多久 */
    private static final float HOP = 1.24f;

    @Override
    void release() {
        if (act == SPEARS) shoot(Peril.SPEAR, aim, 1.35f);
        else if (act == TAIL) {
            game.tune.play(Cue.SLASH, 3);
            game.jolt(0.45f, 2);
        } else if (act == LUNGE) game.tune.play(Cue.WHOOSH, 1);
        else if (act == BURROW) game.tune.play(Cue.ROAR, 1);
    }

    @Override
    void perform(float dt) {
        if (act == LUNGE) {
            dash();
            if (at > wind + 1.40f || off < -900) {
                off = 1500;
                lift = 600;
                act = -1;
                rewind();
            }
            return;
        }
        if (act == BURROW) {
            burrow();
            return;
        }
        float up = act == BREATH && at < wind ? 90 * M.smooth(0.1f, 0.5f, at / wind) - (aim == LOW ? 250 : 190) * M.smooth(0.62f, 0.95f, at / wind) : act == BREATH ? aim == LOW ? -160 : -100 : 0;
        off = M.approach(off, homeX() + (act == BREATH ? 70 : 0), 3, dt);
        lift = M.approach(lift, (act == BREATH ? 330 : homeY()) + up, 6, dt);
    }

    /** 先一头扎进前面的地里，再从冒火星的地方一次次窜出来，从人头顶上翻过去，扎进他身后 */
    private void burrow() {
        float dive = 0.62f, deep = -320, near = game.hero.pace * 0.44f;
        if (at < wind) {
            float u = at / wind;
            if (u < dive) {
                float q = u / dive;
                off = fromOff + 90 * M.sin(M.PI * Math.min(1, q * 1.6f)) - (fromOff - 430) * M.smooth(0.35f, 1, q);
                lift = fromLift + 190 * M.sin(M.PI * Math.min(1, q * 1.7f)) - (fromLift - deep) * M.smooth(0.42f, 1, q);
                if (q > 0.74f && lift < 40 && game.rng.next() < 0.8f) spray(game.hero.x + off);
            } else {
                off = M.lerp(430, near, M.smooth(dive, 1, u));
                lift = deep;
                if (u > 0.8f && game.rng.next() < 0.5f) spray(game.hero.x + game.hero.pace * (wind - at + 0.44f));
            }
            return;
        }
        float s = at - wind, air = 1.0f;
        int k = Math.min(hops - 1, (int) (s / HOP));
        float q = s - k * HOP;
        if (q < air) {
            float u = q / air;
            off = M.lerp(near + 20, -near - 90, u);
            lift = deep + 900 * (float) Math.pow(M.sin(M.PI * (0.06f + 0.92f * u)), 0.72);
            if (Math.abs(lift) < 70 && game.rng.next() < 0.8f) spray(game.hero.x + off);
        } else if (k < hops - 1) {
            off = M.lerp(-near - 90, near + 20, (q - air) / (HOP - air));
            lift = deep;
        } else { // 从后头绕一大圈，又从前面冒出来
            off = 1500;
            lift = 600;
            act = -1;
            rewind();
        }
    }

    private void spray(float at) {
        float g = game.road.hill(at);
        if (g <= Road.NONE) g = base;
        game.motes.burst(Motes.CHIP, at, g + 10, 3, 620, game.hero.vx * 0.4f, 12, 0.8f, 0xFF5A4A5A, 0xFF2A2030);
        game.motes.burst(Motes.SPARK, at, g + 10, 3, 700, game.hero.vx * 0.4f, 4, 0.5f, 0xFFFF7A2A, 0xFFFFD090);
        game.jolt(0.2f, 0);
    }

    @Override
    void follow(float dt) {
        head = (head + 1) % PATH;
        hx[head] = x;
        hy[head] = y;
        // 脸朝着人，身子就得拖在右边：走过的路往右淌得比人跑得还快
        float drag = game.hero.vx * dt * (act == LUNGE && at > wind || act == BURROW ? 1.0f : 1.42f);
        for (int i = 0; i < PATH; i++) if (i != head) hx[i] += drag;
        float want = act == BREATH ? at < wind ? 0.10f + 0.75f * M.smooth(0.45f, 0.95f, at / wind) : 0.9f : act == LUNGE ? at < wind ? 0.15f + 0.5f * M.smooth(0.3f, 0.9f, at / wind) : off > 40 ? 0.85f : 0.1f : act == BURROW ? 0.35f : act == SPEARS ? 0.25f : 0.10f + 0.07f * M.sin(age * 2.6f);
        gape = M.approach(gape, want, 12, dt);
        tail(dt);
    }

    /** 尾巴：从画面右边探进来，停在要扫的那一层，再甩过去 */
    private void tail(float dt) {
        boolean on = act == TAIL;
        tailOut = M.approach(tailOut, on && at < wind + 0.32f ? 1 : 0, on ? 7 : 5, dt);
        if (!on) return;
        float rest = aim == LOW ? 70 : 165;
        if (at < wind) {
            float u = at / wind, back = M.smooth(0.55f, 0.95f, u);
            tailX = 560 + 130 * back + 10 * M.sin(age * 9);
            tailY = M.lerp(330, rest, M.smooth(0.05f, 0.45f, u));
        } else {
            float s = M.clamp((at - wind + 0.07f) / 0.24f, 0, 1);
            tailX = M.lerp(690, -420, 1 - (1 - s) * (1 - s));
            tailY = rest - (aim == LOW ? 34 : 30) * s;
        }
    }

    @Override
    void shift(float dx) {
        super.shift(dx);
        for (int i = 0; i < PATH; i++) hx[i] += dx;
    }

    // ---------------------------------------------------------------- 模样

    private float bx, by, ba;

    /** 从头往后 d 远的地方 */
    private void along(float d) {
        float run = 0;
        int i = head;
        for (int n = 1; n < PATH - 1; n++) {
            int j = (i + PATH - 1) % PATH;
            float dx = hx[j] - hx[i], dy = hy[j] - hy[i], l = M.hypot(dx, dy);
            if (run + l >= d) {
                float u = (d - run) / (l + 1e-4f);
                bx = hx[i] + dx * u;
                by = hy[i] + dy * u;
                ba = (float) Math.atan2(dy, dx);
                return;
            }
            run += l;
            i = j;
        }
        bx = hx[i] + (d - run);
        by = hy[i];
        ba = 0;
    }

    private final float[] spine = new float[32], rear = new float[20], lash = new float[26];

    /** 从头后头 from 到 to 这一段身子走过的路，换成单位坐标 */
    private void trace(float[] line, int n, float from, float to) {
        for (int i = 0; i < n; i++) {
            along(M.lerp(from, to, i / (n - 1f)));
            line[i * 2] = (bx - x) / U;
            line[i * 2 + 1] = (by - y) / U + 0.10f * M.sin(age * 2 - i * 0.55f);
        }
    }

    @Override
    void draw(Gfx g, View v) {
        float c = act >= 0 && at < wind ? charge : charge * 0.7f, sx = v.sx(x, 0), sy = v.sy(y, 0), melt = melt();
        int hot = M.mix(0xFFFF6A22, 0xFF6AA8FF, fury);
        g.glow(sx + 120, sy, 420, M.alpha(M.alpha(hot, 0.34f), 1 - melt), false);
        Puppet d = game.puppet.begin(g, Puppet.WYRM, sx, sy, U);
        d.charge = 0.6f * c;
        d.flash = flash * 0.4f;
        d.melt = melt;
        d.alpha = 1 - M.smooth(0.55f, 1, melt);
        // 从尾到头：尾刃、细的后半截脊、带肋的前半截脊
        along(690);
        float tx = (bx - x) / U, ty = (by - y) / U, ta = M.clamp(ba, -1.9f, 1.9f);
        d.push();
        d.at(tx, ty, ta + 0.37f + 0.12f * M.sin(age * 2.4f), 0.52f, 0.52f);
        d.put(PuppetArt.S_TAIL, 0.85f);
        d.pop();
        trace(rear, 10, 420, 700);
        d.strip(PuppetArt.S_SPINE2, rear, 10, 0.80f, true, 0.86f);
        trace(spine, 16, 34, 450);
        d.strip(PuppetArt.S_SPINE, spine, 16, 0.78f, true, 1);
        along(52);
        float nod = M.clamp(ba, -1.0f, 1.0f) * 0.72f + (act == LUNGE && at < wind ? -0.45f * c : 0) + (act == BREATH ? at < wind ? -0.62f * M.smooth(0.05f, 0.45f, at / wind) + 0.75f * M.smooth(0.62f, 0.95f, at / wind) : aim == LOW ? 0.16f : 0.06f : 0);
        d.push();
        d.at(-0.55f, 0.05f, nod);
        d.push();
        d.at(0.70f, -0.09f, gape - 0.34f);
        d.put(PuppetArt.S_JAW, 0.92f);
        d.pop();
        d.put(PuppetArt.S_SKULL);
        float ex = d.sx(-1.14f, 0.49f), ey = d.sy(-1.14f, 0.49f), mx = d.sx(-2.5f, -0.3f), my = d.sy(-2.5f, -0.3f);
        d.pop();
        d.end();
        if (melt > 0) return;
        g.glow(ex, ey, 26 + 26 * c, M.alpha(hot, 0.8f), false);
        g.glow(ex, ey, 9, 0xFFFFF4E0, false);
        if (act == BREATH) {
            float in = at < wind ? M.smooth(0.2f, 0.95f, at / wind) : 1;
            g.glow(mx, my, 120 * in, M.alpha(hot, 0.8f * in), false);
            g.glow(mx, my, 40 * in, M.alpha(0xFFFFF6E8, in), false);
            if (at < wind && game.rng.next() < 0.6f) { // 往嘴里吸
                float a = game.rng.range(2.2f, 4.1f), r = game.rng.range(160, 330);
                game.motes.emit(Motes.SPARK, x + muzzleX() + r * M.cos(a), y + muzzleY() + r * M.sin(a), game.hero.vx - 2.4f * r * M.cos(a), -2.4f * r * M.sin(a), 3.4f, 0.36f, hot);
            }
        }
        if (act == SPEARS && at < wind) { // 头顶上悬着的那根先亮起来
            float u = at / wind, px = sx - 60, py = sy - 190 + 60 * u * u;
            game.gear.spear(g, px, py, 74, -0.2f * (1 - u), M.smooth(0, 0.3f, u));
        }
        if (act == LUNGE && at < wind) game.gear.lane(g, v, x, aim, at / wind);
    }

    /** 尾刃在路前头那一层，画在最上面 */
    @Override
    void drawNear(Gfx g, View v) {
        if (tailOut < 0.02f || melt() > 0) return;
        float ox = game.hero.x, tx = tailX + 700 * (1 - tailOut), sx = v.sx(ox + tx, 0), sy = v.sy(base + tailY, 0);
        boolean go = act == TAIL && at >= wind - 0.07f;
        if (go) {
            float s = M.clamp((at - wind + 0.07f) / 0.24f, 0, 1);
            game.gear.streak(g, v.sx(ox + 760, 0), sy, sx - 160, sy, 46, M.mix(0xFFFF5A1C, 0xFF5A9CFF, fury), 0xFFFFF2DC, 1 - M.smooth(0.6f, 1, s));
        }
        Puppet d = game.puppet.begin(g, Puppet.WYRM, sx, sy, U);
        d.charge = act == TAIL ? 0.3f + 0.7f * M.clamp(at / wind, 0, 1) : 0;
        int n = 13;
        for (int i = 0; i < n; i++) { // 一截脊从右边伸过来：远处（身子那头）粗，近刃处细
            float u = 1 - i / (n - 1f);
            lash[i * 2] = 0.5f + u * 9.0f;
            lash[i * 2 + 1] = 3.4f * u * u + 0.5f * M.sin(age * 3 - i * 0.6f) * u;
        }
        d.strip(PuppetArt.S_SPINE, lash, n, -0.56f, true, 0.85f);
        d.push();
        d.at(0.8f, 0.1f, go ? 0 : 0.10f * M.sin(age * 7), -0.95f, 0.95f);
        d.put(PuppetArt.S_TAIL);
        d.pop();
        d.end();
        g.glow(sx - 110, sy, 90, M.alpha(M.mix(0x90FF6A22, 0x906AA8FF, fury), tailOut), false);
    }
}
