package io.github.capsopasme.decay.game;

/** 会伤人的一样东西。凡是要命的都能预报 s 秒之后占着哪一块，机器人探路和贴身闪避都靠它 */
final class Peril {
    /** 地上长出来的红晶（跳；最高那种要翻）；倒挂的悬晶（滑）；摆锤；滚石（跳）；火弹；横扫的光（低的跳、高的滑）；贴地的震波（跳）；天上砸下来的火柱（落地还留着刺，跳）；滚过来的月亮（翻）；熔钟震出来的声环（低的跳、高的滑） */
    static final int THORN = 0, GATE = 1, BALL = 2, BOULDER = 3, FIRE = 4, BEAM = 5, SHOCK = 6, PILLAR = 7, MOON = 8, WAVE = 9;
    /** 压过来的布景板（note：0 窗下半截，1 窗上头，2 门）；提线的傀儡（note：0 走地的，1 悬空的）；抛下来的船锚；写出来的墨字；照着人重演的墨影；漫开的墨池 */
    static final int FLAT = 10, PUPPET = 11, ANCHOR = 12, INK = 13, ECHO = 14, POOL = 15;
    /** 越滚越大的雪团（last 秒滚到最大，k 是最大的半径）；一整片垂下来的冰帘（k 是半边多宽，得一直贴着地滑过去） */
    static final int SNOW = 16, VEIL = 17;
    /**
     * 越往后才越多的五样，都照着“主角离 x 还有几秒”来动，跑得快慢都刚好在 x 处碰头：
     * 惊晶（到跟前才窜出来，note 0、1、4 是地上的三种个头，HUNG 是头顶砸下来的）；浮隙（一堵晶墙，只留一道口子，口子在三层里乱窜，到跟前才定下来）；
     * 飞矢（note 是哪一层：0 贴地、1 齐头、2 半空——那种站着别动就过去了）；星环上绕着转的晶球；迎面涌来（或者从身后追来）的晶浪
     */
    static final int SNAP = 18, SLUICE = 19, SHARD = 20, ORB = 21, SURGE = 22;
    static final int HUNG = 5;
    /** 浮隙三层口子的下沿、上沿；飞矢三层各飞多高 */
    static final float[] GAP_LOW = {-60, 116, 330}, GAP_TOP = {62, 412, 720}, FLY = {28, 94, 226};
    static final float ORB_R = 30, CREST = 94;
    static final float SNOW_SMALL = 40;
    /** 布景板上的窗：台沿和楣梁离地多高；门洞多高；板子多高 */
    static final float SILL = 136, LINTEL = 404, DOOR = 88, FLAT_TOP = 720;
    /** 滚过来的月亮有多大：一跳过不去 */
    static final float MOON_R = 134;

    int kind, note;
    float x, y, vx, vy, age, seed, k = 1;
    /** 先亮多久才要命、要命多久；一条带子离地多高 */
    float wind, last, low, high;
    /** 照着主角动的那几样：碰头的地方（x、y 是它此刻真在的地方） */
    float home, rise;
    boolean live, passed, back;
    /** 是精英或头目放出来的：贴身躲过它才值得给一个镜头 */
    boolean foe;
    /** 什么时候放出来的（自检用） */
    float born;
    /** 还没落地的震波跟着人走得多快 */
    float drift;
    /** 震波的模样（写在 low 里，0 是红晶）：冰棱、碎石；火柱的模样（写在 note 里）从 4 起是地里长出来的：剑尖、墓碑 */
    static final float FROST = 1, RUBBLE = 2;
    static final int BLADES = 4, GRAVES = 5;
    /** 冻住的、碎了的不伤人 */
    boolean still;
    /** 墨影重演的那一段、晚几秒 */
    Trail trail;
    float delay;

    /** 火弹的几种模样（写在 last 里）：火球、余烬蛾、刃波、骨矛、轮刃、墨团、甲皇推过来的小太阳……冰霜蠕虫从身后吸过来的冰、剑魔的翎、碑傀的灯火、石狮的绣球、剑魔平刺出来的剑 */
    static final float BALLFIRE = 0, EMBERMOTH = 1, CRESCENT = 2, SPEAR = 3, CHAKRAM = 4, SHADE = 5, SUNBALL = 6, MAGMA = 7, CANNON = 8, CROSS = 9, LEAF = 10, ICE = 11, PLUME = 12, WISP = 13, STONE = 14, EDGE = 15;

    static final float[] THORN_W = {38, 66, 104, 56, 46}, THORN_H = {76, 98, 108, 150, 312};
    static final float GATE_W = 88, GATE_LOW = 66, GATE_TOP = 360, CHAIN = 330, SWAY = 0.95f, BALL_R = 52, ROCK_R = 56;

    /** 摆锤：note 是挂得多高 */
    float angle(float s) {
        return SWAY * M.sin((age + s) * 2.3f + seed * M.TAU);
    }

    /** 雪团 s 秒后滚到多大 */
    float round(float s) {
        return M.lerp(SNOW_SMALL, k, M.smooth(0, last, age + s));
    }

    /** 先跟着人走、到点才自己动的那几样 */
    boolean follows() {
        return kind == FLAT || kind == PUPPET || kind == INK || kind == ECHO;
    }

    /** 露底还不到 late 秒：人还没反应过来 */
    boolean unseen(float hx, float late) {
        return kind == SNAP ? sprung(0, hx) < late : kind == SLUICE ? due(hx) > wind - late : timed() && kind != ORB && due(hx) > wind - late;
    }

    /** 照着主角还有几秒跑到来动的 */
    boolean timed() {
        return kind >= SNAP && kind <= SURGE;
    }

    /** 主角在 hx 的时候，离碰头还有几秒 */
    float due(float hx) {
        return (home - hx) / Math.max(240, drift);
    }

    /** 这一步它该在哪儿 */
    void follow(float hx, Road road) {
        if (kind == SHARD || kind == SURGE) {
            x = meets(hx);
            float g = road.hill(x);
            if (g > Road.NONE) rise = g;
            y = rise + (kind == SHARD ? FLY[note] : 0);
        } else if (kind == ORB) {
            float a = spin(due(hx));
            x = home + low * M.cos(a);
            y = rise + low * M.sin(a);
        }
    }

    /** 惊晶窜出来多久了；负数就是还没动静。s 秒后主角在 hx */
    float sprung(float s, float hx) {
        return last >= 0 ? last + s : wind - due(hx);
    }

    /** 浮隙：从定下来往回数第 n 手停在哪一层（第 0 手就是最后那一层） */
    private int lane(int n) {
        int at = (int) low;
        for (int i = 1; i <= n; i++) at = (at + (M.hash((int) (seed * 911) + i * 17) < 0.5f ? 1 : 2)) % 3;
        return at;
    }

    /** 浮隙此刻的口子：o[0] 下沿、o[1] 上沿（离地多高）。@return 已经定下来了 */
    boolean gap(float due, float[] o) {
        float over = due - wind;
        int n = over <= 0 ? 0 : 1 + (int) (over / high);
        float u = M.smooth(0, 0.15f, n == 0 ? -over : n * high - over);
        int from = lane(n + 1), to = lane(n);
        o[0] = M.lerp(GAP_LOW[from], GAP_LOW[to], u);
        o[1] = M.lerp(GAP_TOP[from], GAP_TOP[to], u);
        return n == 0;
    }

    /** 迎面飞来的两样，主角在 hx 时它到了哪儿：离多远就按几成的远近再往外退，所以一定在 home 处碰头 */
    float meets(float hx) {
        return home + (home - hx) * k;
    }

    float spin(float due) {
        return seed * M.TAU + high * due;
    }

    /** s 秒后那几样在哪儿：没出手的时候还贴着人走，drift 是他的快慢，vx 是出手以后自己的快慢 */
    float ahead(float s) {
        return age < wind ? x + drift * (wind - age) + vx * (age + s - wind) : x + vx * s;
    }

    /**
     * s 秒后占着的那一块：左、下、右、上。不伤人时返回 false。hx 是那时主角在哪儿（整条带子的那种，跟着他脚下的地面走）
     */
    boolean box(float s, float hx, Road road, float[] o) {
        if (!live || still) return false;
        float at = age + s;
        switch (kind) {
            case THORN:
                set(o, x - THORN_W[note], y - 30, x + THORN_W[note], y + THORN_H[note]);
                return true;
            case GATE:
                if (note == 1) set(o, x - 44, y + 86, x + 6, y + 188); // 甬道口的石檐：迎面撞上才疼
                else set(o, x - GATE_W, y + GATE_LOW, x + GATE_W, y + GATE_TOP);
                return true;
            case BALL: {
                float a = angle(s), cx = x + CHAIN * M.sin(a), cy = y - CHAIN * M.cos(a), r = BALL_R * 0.84f;
                set(o, cx - r, cy - r, cx + r, cy + r);
                return true;
            }
            case BOULDER: {
                float cx = x + vx * s, g = road.hill(cx), cy = s < 0.05f || g <= Road.NONE ? y : g + ROCK_R, r = ROCK_R * 0.80f;
                set(o, cx - r, cy - r, cx + r, cy + r);
                return true;
            }
            case FIRE: {
                if (back) return false;
                float cx = x + vx * s, cy = y + vy * s, r = 17 * k;
                if (note == 1) { // 贴着地飞的
                    float g = road.hill(cx);
                    if (g > Road.NONE) cy = g + low;
                }
                set(o, cx - r, cy - r, cx + r, cy + r);
                return true;
            }
            case BEAM: {
                if (at < wind || at > wind + last) return false;
                float g = road.ground(hx, y + 400);
                if (g <= Road.NONE) g = y;
                set(o, hx - 3000, g + low, hx + 3000, g + high);
                return true;
            }
            case SHOCK: {
                if (at < wind) return false;
                float cx = age < wind ? x + drift * (wind - age) : x + vx * s, g = road.hill(cx); // 落地之前一直跟着人走
                if (g <= Road.NONE) return false;
                set(o, cx - 30, g - 20, cx + (k > 2 ? 90 : 36), g + 62 * k);
                return true;
            }
            case PILLAR: {
                if (at < wind || at > wind + last) return false;
                float g = road.hill(x);
                if (g <= Road.NONE) g = y;
                set(o, x - 40, g - 20, x + 40, g + (at < wind + 0.16f ? 1200 : 66));
                return true;
            }
            case MOON: {
                float cx = x + vx * s;
                set(o, cx - 84, y - MOON_R, cx + 84, y + MOON_R * 0.80f);
                return true;
            }
            case WAVE: { // last 秒走完 seed 这段路，一直照着主角脚下算
                if (at < wind || at > wind + last * 1.5f) return false;
                float cx = hx + seed * (1 - (at - wind) / last), g = road.hill(cx);
                if (g <= Road.NONE) g = y;
                set(o, cx - 26, g + low, cx + 26, g + high);
                return true;
            }
            case FLAT:
            case PUPPET:
            case INK: {
                if (at < wind) return false;
                float cx = ahead(s), g = road.hill(cx), half = kind == INK ? k : kind == FLAT ? 34 : 28;
                if (g <= Road.NONE) g = y;
                set(o, cx - half, g + low, cx + half, g + high);
                return true;
            }
            case ECHO: {
                if (at < wind) return false;
                float cx = ahead(s), g = road.hill(cx), then = trail.now + s - delay, h = trail.height(then);
                if (g <= Road.NONE) g = y;
                set(o, cx - 20, g + h + 4, cx + 20, g + h + trail.tall(then) - 8);
                return true;
            }
            case SNOW: {
                float cx = x + vx * s, g = road.hill(cx), r = round(s);
                if (g <= Road.NONE) g = y - r;
                set(o, cx - 0.62f * r, g - 20, cx + 0.62f * r, g + 1.74f * r);
                return true;
            }
            case VEIL: {
                if (at < wind) return false;
                float g = road.hill(x);
                if (g <= Road.NONE) g = y;
                set(o, x - k, g + GATE_LOW, x + k, g + 460);
                return true;
            }
            case SNAP: {
                if (sprung(s, hx) < 0.04f) return false;
                if (note == HUNG) set(o, x - 62, y + GATE_LOW, x + 62, y + GATE_TOP);
                else set(o, x - THORN_W[note], y - 30, x + THORN_W[note], y + THORN_H[note]);
                return true;
            }
            case SLUICE: {
                gap(due(hx), edge);
                if (note == 0 && edge[0] < 8) return false;
                set(o, x - 26, note == 0 ? y - 30 : y + edge[1], x + 26, note == 0 ? y + edge[0] : y + 1500);
                return true;
            }
            case SHARD: {
                float due = due(hx), cx = meets(hx), g = road.hill(cx);
                if (due > wind) return false;
                if (g <= Road.NONE) g = rise;
                set(o, cx - 34, g + FLY[note] - 15, cx + 34, g + FLY[note] + 15);
                return true;
            }
            case ORB: {
                float a = spin(due(hx)), cx = home + low * M.cos(a), cy = rise + low * M.sin(a), r = ORB_R * 0.80f;
                set(o, cx - r, cy - r, cx + r, cy + r);
                return true;
            }
            case SURGE: {
                float due = due(hx), cx = meets(hx), g = road.hill(cx);
                if (due > wind || g <= Road.NONE) return false;
                set(o, cx - 36, g - 20, cx + 36, g + CREST);
                return true;
            }
            case ANCHOR:
            case POOL: {
                if (at < wind || last > 0 && at > wind + last) return false;
                float cx = age < wind ? x + drift * (wind - age) : x, g = road.hill(cx); // 锚没落地之前跟着人走
                if (g <= Road.NONE) g = y;
                if (kind == ANCHOR) set(o, cx - 42, g - 20, cx + 42, g + 118);
                else set(o, cx - k, g - 60, cx + k, g + 34);
                return true;
            }
            default:
                return false;
        }
    }

    private static final float[] edge = new float[2];

    private static void set(float[] o, float l, float b, float r, float t) {
        o[0] = l;
        o[1] = b;
        o[2] = r;
        o[3] = t;
    }

    /** 打得碎的 */
    boolean brittle() {
        return kind != BEAM && kind != PILLAR && kind != SHOCK && kind != ANCHOR && kind != POOL && !(kind == GATE && note == 1); // 甬道口的石檐打不碎
    }
}
