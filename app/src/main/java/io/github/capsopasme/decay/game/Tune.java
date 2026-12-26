package io.github.capsopasme.decay.game;

/**
 * 声音，全部现场合成，不带一个音频文件：拨弦（古筝那样的）、大鼓、梆子、编钟、锣、鞭炮、鸡叫。
 * 每斩一下弹一个音，一直不断地斩下去，弹出来的就是《茉莉花》。
 * 纯 Java：{@link #render} 由外头的音频线程来要数据，{@link #play} 随便哪个线程都能叫。
 */
public final class Tune {
    public static final int RATE = 48000;
    static final int JUMP = 0, FLIP = 1, LAND = 2, SLAM = 3, DASH = 4, SLASH = 5, CLOSE = 6, SMASH = 7, BELL = 8, HURT = 9, DEATH = 10, BIRTHDAY = 11,
            GONG = 12, MASK = 13, SHELL = 14, NIGHT = 15, DAWN = 16, FULL = 17, KICK = 18, ROCKET = 19, GIFT = 20, CRACK = 21, SLAY = 22, PEACH = 23,
            GRAZE = 24, CROW = 25, POUNCE = 26, DART = 27, FIZZ = 28, BURST = 29, LOTUS = 30, DIVE = 31, SLIDE = 32, DRUM = 33, BORN = 34,
            SPRING = 35, GUST = 36, CLANG = 37, PARRY = 38, BREAK = 39, HIT = 40, FELL = 41, TROUPE = 42, GLINT = 43, SHOT = 44;

    // ---------------------------------------------------------------- 外头递进来的

    private static final int QUEUE = 64;
    private final int[] what = new int[QUEUE], arg = new int[QUEUE];
    private volatile int tail;
    private int headAt;
    private volatile boolean mute, low;
    private volatile int wantMood = 0;
    private volatile float wantHeat;
    private volatile int wantChain;
    private volatile boolean wantNight, wantFight;

    public void play(int id, int a) {
        synchronized (what) {
            what[tail & QUEUE - 1] = id;
            arg[tail & QUEUE - 1] = a;
            tail++;
        }
    }

    void mute(boolean on) {
        mute = on;
    }

    public boolean muted() {
        return mute;
    }

    /** 停下来的时候压低 */
    void duck(boolean on) {
        low = on;
    }

    /** 四时换一副配器；-1 是人没了，乐声也歇了 */
    void mood(int season) {
        wantMood = season;
    }

    void pump(float dt, int chain, float heat, boolean night, boolean fight) {
        wantFight = fight;
        wantChain = chain;
        wantHeat = heat;
        wantNight = night;
    }

    // ---------------------------------------------------------------- 乐器：开头一次做好

    private static final int PLUCKS = 9, PLUCK_LOW = 38, PLUCK_STEP = 5;
    private float[][] pluck, chime;
    /** 每根弦实际的音高差多少，弹的时候补回来 */
    private final float[] tuning = new float[PLUCKS];
    private float[] bigDrum, smallDrum, block, shaker, gong, slash, whoosh, thud, pop, crow, growl, whistle, boom, fizz, reed;
    private volatile boolean built;
    private final Rng rng = new Rng(2024);

    /** 合成全部音色，费上百毫秒，放在后台线程里做 */
    public void build() {
        if (built) return;
        pluck = new float[PLUCKS][];
        for (int i = 0; i < PLUCKS; i++) {
            float f = hz(PLUCK_LOW + i * PLUCK_STEP);
            pluck[i] = string(f, i < 2 ? 2.2f : 1.7f, 0.34f + 0.03f * i);
            tuning[i] = f / pitch(pluck[i], f);
        }
        chime = new float[3][];
        for (int i = 0; i < 3; i++) chime[i] = bell(hz(62 + i * 7), 1.9f);
        bigDrum = drum(0.75f, 132, 58, 13, 6.5f, 0.35f);
        smallDrum = drum(0.32f, 230, 128, 22, 13, 0.30f);
        block = wood();
        shaker = grain(0.05f, 90, 0.75f);
        gong = gong();
        slash = sweep(0.20f, 1500, 7600, 5200, 17, 0.55f);
        whoosh = sweep(0.32f, 500, 2100, 700, 9, 0.8f);
        thud = drum(0.22f, 105, 48, 26, 17, 0.55f);
        pop = grain(0.09f, 46, 0.25f);
        crow = rooster();
        growl = tiger();
        whistle = whistle();
        boom = drum(1.1f, 90, 34, 7, 4.2f, 0.9f);
        fizz = sweep(0.9f, 3000, 6500, 5000, 2.4f, 0.9f);
        reed = reed();
        built = true;
    }

    static float hz(float midi) {
        return 440 * (float) Math.pow(2, (midi - 69) / 12);
    }

    private static float[] level(float[] s, float peak) {
        float m = 1e-6f;
        for (float v : s) m = Math.max(m, Math.abs(v));
        for (int i = 0; i < s.length; i++) s[i] *= peak / m;
        int fade = Math.min(s.length / 4, 900); // 收尾别咔哒一声
        for (int i = 0; i < fade; i++) s[s.length - 1 - i] *= i / (float) fade;
        return s;
    }

    /** 量一量实际响在哪个频率上（自相关） */
    private static float pitch(float[] s, float f) {
        int from = RATE / 5, n = RATE / 4, guess = Math.round(RATE / f), best = guess;
        double top = -1e9;
        double[] r = new double[2 * 6 + 3];
        int lo = guess - 6;
        for (int d = -1; d <= 13; d++) {
            double sum = 0;
            for (int i = 0; i < n; i++) sum += s[from + i] * s[from + i + (lo + d) * 1];
            r[d + 1] = sum;
            if (d >= 0 && d <= 12 && sum > top) {
                top = sum;
                best = d;
            }
        }
        double a = r[best], b = r[best + 1], c = r[best + 2], off = 0.5 * (a - c) / (a - 2 * b + c);
        return (float) (RATE / (lo + best + off));
    }

    /** 拨弦：一截噪声在回路里转，越转越圆 */
    private float[] string(float f, float seconds, float bright) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        float period = RATE / f - 0.5f;
        int len = (int) period;
        float frac = period - len;
        float[] loop = new float[len + 2];
        float lp = 0;
        for (int i = 0; i < loop.length; i++) {
            lp += (rng.range(-1, 1) - lp) * bright;
            loop[i] = lp;
        }
        int pick = Math.max(1, (int) (period * 0.14f)); // 义甲拨在靠岳山的地方
        float[] ex = loop.clone();
        for (int i = 0; i < loop.length; i++) loop[i] = ex[i] - 0.82f * ex[(i + loop.length - pick) % loop.length];
        int at = 0;
        float keep = (float) Math.pow(0.001, 1 / (f * seconds * 1.05)), last = 0, dc = 0;
        for (int i = 0; i < n; i++) {
            int b = (at + 1) % loop.length;
            float a0 = loop[at], a1 = loop[b], v = a0 + (a1 - a0) * (1 - frac);
            float y = keep * (0.70f * v + 0.30f * last);
            last = v;
            loop[at] = y;
            at = b;
            dc += (v - dc) * 0.003f;
            out[i] = (v - dc) * Math.min(1, i / 24f);
        }
        return level(out, 0.9f);
    }

    /** 编钟：几个不谐和的分音，高的先散 */
    private float[] bell(float f, float seconds) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        float[] r = {1, 1.19f, 2.0f, 2.74f, 3.76f, 5.4f}, g = {1, 0.45f, 0.55f, 0.32f, 0.20f, 0.12f}, d = {2.6f, 3.4f, 4.6f, 7, 11, 17};
        for (int k = 0; k < r.length; k++) {
            double p = 0, w = 2 * Math.PI * f * r[k] / RATE;
            for (int i = 0; i < n; i++, p += w) out[i] += g[k] * (float) (Math.sin(p) * Math.exp(-d[k] * i / RATE)) * Math.min(1, i / 60f);
        }
        return level(out, 0.8f);
    }

    /** 鼓：音高往下一滑，带一点皮子的噪声 */
    private float[] drum(float seconds, float f0, float f1, float fall, float decay, float skin) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        double p = 0;
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE, f = f1 + (f0 - f1) * (float) Math.exp(-fall * t);
            p += 2 * Math.PI * f / RATE;
            lp += (rng.range(-1, 1) - lp) * 0.16f;
            out[i] = (float) (Math.sin(p) + 0.28 * Math.sin(p * 1.59) * Math.exp(-decay * 2 * t)) * (float) Math.exp(-decay * t) + skin * lp * (float) Math.exp(-decay * 4.5f * t);
            out[i] *= Math.min(1, i / 30f);
        }
        return level(out, 0.95f);
    }

    private float[] wood() {
        int n = (int) (RATE * 0.09f);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            out[i] = (float) ((Math.sin(2 * Math.PI * 940 * t) + 0.6 * Math.sin(2 * Math.PI * 1530 * t)) * Math.exp(-62 * t)) * Math.min(1, i / 12f);
        }
        return level(out, 0.7f);
    }

    private float[] grain(float seconds, float decay, float high) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float v = rng.range(-1, 1);
            lp += (v - lp) * 0.35f;
            out[i] = (v * (1 - high) + (v - lp) * high) * (float) Math.exp(-decay * i / RATE) * Math.min(1, i / 20f);
        }
        return level(out, 0.8f);
    }

    /** 一阵风：带通的噪声，中心频率从 f0 到 f1 再到 f2 */
    private float[] sweep(float seconds, float f0, float f1, float f2, float decay, float width) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        float lo = 0, band = 0;
        for (int i = 0; i < n; i++) {
            float u = i / (float) n, f = u < 0.35f ? M.lerp(f0, f1, u / 0.35f) : M.lerp(f1, f2, (u - 0.35f) / 0.65f);
            float k = 2 * (float) Math.sin(Math.PI * f / RATE), in = rng.range(-1, 1), hi = in - lo - width * band;
            band += k * hi;
            lo += k * band;
            out[i] = band * (float) Math.exp(-decay * u * seconds) * M.smooth(0, 0.10f, u) * M.smooth(1, 0.6f, u);
        }
        return level(out, 0.8f);
    }

    private float[] gong() {
        int n = (int) (RATE * 3.2f);
        float[] out = new float[n];
        float[] r = {1, 1.48f, 1.97f, 2.31f, 2.93f, 3.71f, 4.6f, 5.83f, 7.1f};
        for (int k = 0; k < r.length; k++) {
            double p = rng.next() * 6, w = 2 * Math.PI * 92 * r[k] / RATE;
            float d = 0.9f + 0.32f * k, slow = 1 + 0.6f * k, g = 1f / (1 + 0.35f * k);
            for (int i = 0; i < n; i++, p += w) {
                float t = i / (float) RATE;
                out[i] += g * (float) (Math.sin(p + 0.5 * Math.sin(2 * Math.PI * slow * t)) * Math.exp(-d * t)) * (k < 3 ? Math.min(1, t / 0.004f) : M.smooth(0, 0.05f * k, t));
            }
        }
        return level(out, 0.85f);
    }

    /** 公鸡：喔——喔喔—— */
    private float[] rooster() {
        int n = (int) (RATE * 0.62f);
        float[] out = new float[n];
        double p = 0;
        float b1 = 0, l1 = 0, b2 = 0, l2 = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE, f = t < 0.10f ? M.lerp(430, 640, t / 0.10f) : t < 0.17f ? M.lerp(600, 700, (t - 0.10f) / 0.07f) : t < 0.42f ? 860 + 50 * M.sin(t * 60) : M.lerp(840, 420, (t - 0.42f) / 0.2f);
            float gate = t < 0.09f ? 1 : t < 0.115f ? 0.1f : t < 0.165f ? 0.9f : t < 0.19f ? 0.1f : 1;
            p += f / RATE;
            p -= Math.floor(p);
            float saw = (float) (2 * p - 1) + 0.18f * rng.range(-1, 1);
            float k1 = 2 * (float) Math.sin(Math.PI * 1250 / RATE), h1 = saw - l1 - 0.35f * b1;
            b1 += k1 * h1;
            l1 += k1 * b1;
            float k2 = 2 * (float) Math.sin(Math.PI * 2700 / RATE), h2 = saw - l2 - 0.3f * b2;
            b2 += k2 * h2;
            l2 += k2 * b2;
            out[i] = (b1 + 0.6f * b2) * gate * Math.min(1, i / 200f) * M.smooth(0.62f, 0.48f, t);
        }
        return level(out, 0.6f);
    }

    private float[] tiger() {
        int n = (int) (RATE * 0.30f);
        float[] out = new float[n];
        double p = 0;
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            p += (190 - 260 * t + 18 * M.sin(t * 190)) / RATE;
            p -= Math.floor(p);
            lp += (((float) (2 * p - 1)) + 0.5f * rng.range(-1, 1) - lp) * 0.10f;
            out[i] = lp * M.smooth(0, 0.04f, t) * M.smooth(0.30f, 0.12f, t);
        }
        return level(out, 0.7f);
    }

    private float[] whistle() {
        int n = (int) (RATE * 1.5f);
        float[] out = new float[n];
        double p = 0;
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n;
            p += 2 * Math.PI * (700 + 2300 * t * t + 30 * M.sin(i * 0.004f)) / RATE;
            lp += (rng.range(-1, 1) - lp) * 0.3f;
            out[i] = (0.5f * (float) Math.sin(p) + 0.5f * lp) * M.smooth(0, 0.05f, t) * M.smooth(1, 0.9f, t) * (0.5f + 0.5f * t);
        }
        return level(out, 0.6f);
    }

    /** 笙：几根簧一起长长地响，做成首尾能接上的一段 */
    private float[] reed() {
        int n = RATE; // 一秒正好一圈，频率取整数就接得上
        float[] out = new float[n];
        for (int k = 1; k <= 7; k++) {
            float g = (k % 2 == 1 ? 1f : 0.55f) / (k * 1.25f);
            for (int i = 0; i < n; i++) out[i] += g * (float) (Math.sin(2 * Math.PI * 220 * k * i / RATE) + 0.7 * Math.sin(2 * Math.PI * (220 * k + 1) * i / RATE + k));
        }
        float m = 0;
        for (float v : out) m = Math.max(m, Math.abs(v));
        for (int i = 0; i < n; i++) out[i] *= 0.5f / m;
        return out;
    }

    // ---------------------------------------------------------------- 发声

    private static final int VOICES = 40;
    private final float[][] wave = new float[VOICES][];
    private final double[] pos = new double[VOICES];
    private final float[] rate = new float[VOICES], volL = new float[VOICES], volR = new float[VOICES], wet = new float[VOICES];
    private final int[] delay = new int[VOICES];
    private int nextVoice;

    private void voice(float[] s, float speed, float vol, float pan, float send, float later) {
        int v = -1;
        for (int i = 0; i < VOICES; i++) {
            int k = (nextVoice + i) % VOICES;
            if (wave[k] == null) {
                v = k;
                break;
            }
        }
        if (v < 0) v = nextVoice;
        nextVoice = (v + 1) % VOICES;
        wave[v] = s;
        pos[v] = 0;
        rate[v] = speed;
        volL[v] = vol * (float) Math.sqrt(0.5f * (1 - pan));
        volR[v] = vol * (float) Math.sqrt(0.5f * (1 + pan));
        wet[v] = send;
        delay[v] = (int) (later * RATE);
    }

    private void note(float midi, float vol, float pan, float later) {
        int k = Math.max(0, Math.min(PLUCKS - 1, Math.round((midi - PLUCK_LOW) / PLUCK_STEP)));
        voice(pluck[k], (float) Math.pow(2, (midi - PLUCK_LOW - k * PLUCK_STEP) / 12) * tuning[k], vol, pan, 0.35f, later);
    }

    private void chime(float midi, float vol, float later) {
        int k = Math.max(0, Math.min(2, Math.round((midi - 62) / 7)));
        voice(chime[k], (float) Math.pow(2, (midi - 62 - k * 7) / 12), vol, 0.1f, 0.5f, later);
    }

    /** 《茉莉花》，清时就有的小调；数字是简谱，高低八度用加减 7 表示 */
    private static final int[] JASMINE = {3, 3, 5, 6, 8, 8, 6, 5, 5, 6, 5, 3, 3, 5, 6, 8, 8, 6, 5, 5, 6, 5, 5, 5, 5, 3, 5, 6, 6, 5, 3, 2, 3, 5, 3, 2, 1, 1, 2, 1,
            3, 2, 1, 3, 2, 3, 5, 6, 8, 5, 2, 3, 5, 2, 3, 1, -1, -2, -1, 1, 2, 3, 1, 2, 1, -1, -2};
    private static final int[] MAJOR = {0, 2, 4, 5, 7, 9, 11};
    private static final int KEY = 62; // D

    /** 简谱换成音高：1 是主音，8 是高八度的 1，-1 是低八度的 6，-2 是低八度的 5 */
    private static int degree(int n) {
        if (n < 0) n += 7;
        else return KEY + MAJOR[(n - 1) % 7] + 12 * ((n - 1) / 7);
        return KEY - 12 + MAJOR[n - 1];
    }

    private static final int[] FIVE = {0, 2, 4, 7, 9, 12};

    private static int step5(int i) { // 五声音阶往上数第 i 个
        return FIVE[i % 5] + 12 * (i / 5);
    }

    private void handle(int id, int a) {
        switch (id) {
            case JUMP:
                voice(whoosh, 1.25f, 0.20f, -0.1f, 0.1f, 0);
                break;
            case FLIP:
                voice(whoosh, 1.7f, 0.26f, 0, 0.15f, 0);
                break;
            case DIVE:
                voice(whoosh, 0.9f, 0.34f, 0, 0.1f, 0);
                break;
            case SLIDE:
                voice(whoosh, 0.62f, 0.26f, 0, 0.1f, 0);
                break;
            case LAND:
                voice(thud, 1.2f, 0.26f, 0, 0.05f, 0);
                break;
            case SLAM:
                voice(thud, 0.8f, 0.62f, 0, 0.2f, 0);
                break;
            case DASH:
                voice(slash, 0.72f, 0.20f, -0.2f, 0.2f, 0);
                break;
            case SLASH:
            case CLOSE:
            case SMASH: {
                int n = degree(JASMINE[Math.max(0, a - 1) % JASMINE.length]);
                voice(slash, id == SMASH ? 0.85f : 1.05f, id == SMASH ? 0.18f : 0.30f, 0.15f, 0.15f, 0);
                note(n + 12, id == SMASH ? 0.42f : 0.62f, 0.12f, 0.004f);
                if (id == CLOSE) {
                    chime(n + 12, 0.30f, 0.004f);
                    note(n, 0.34f, -0.1f, 0.012f);
                    voice(smallDrum, 1.1f, 0.38f, 0, 0.15f, 0);
                } else voice(smallDrum, 1.35f, 0.20f, 0, 0.1f, 0);
                break;
            }
            case BELL: {
                int n = degree(JASMINE[Math.max(0, a - 1) % JASMINE.length]);
                chime(n + 12, 0.66f, 0);
                voice(slash, 1.2f, 0.14f, 0.1f, 0.1f, 0);
                break;
            }
            case KICK:
                voice(bigDrum, 1.7f, 0.5f, 0.1f, 0.2f, 0);
                if (a > 0) note(degree(JASMINE[(a - 1) % JASMINE.length]) + 12, 0.5f, 0.2f, 0.01f);
                break;
            case DRUM:
                voice(bigDrum, 1, 0.95f, 0, 0.35f, 0);
                voice(thud, 1.5f, 0.4f, 0, 0.1f, 0);
                break;
            case HURT:
                voice(thud, 0.6f, 0.8f, 0, 0.25f, 0);
                note(39, 0.55f, -0.2f, 0);
                note(45, 0.42f, 0.2f, 0.02f);
                break;
            case DEATH:
                voice(gong, 0.72f, 0.7f, 0, 0.5f, 0);
                for (int i = 0; i < 8; i++) note(KEY + 12 + step5(9 - i) - 12, 0.42f * (1 - i * 0.07f), 0.1f, 0.10f + i * 0.13f);
                note(38, 0.7f, 0, 1.25f);
                break;
            case BIRTHDAY:
                for (int i = 0; i < 6; i++) note(KEY + 12 + step5(i + Math.min(3, a / 3)), 0.44f, -0.3f + i * 0.12f, i * 0.055f);
                voice(gong, 1.6f, 0.30f, 0, 0.4f, 0);
                break;
            case GONG:
                voice(gong, 1, 0.8f, 0, 0.5f, 0);
                for (int i = 0; i < 4; i++) voice(bigDrum, 1.1f, 0.4f + 0.12f * i, 0, 0.3f, 0.30f + i * 0.13f);
                break;
            case MASK:
                voice(growl, 0.8f, 0.5f, 0.2f, 0.4f, 0);
                break;
            case SHELL:
                chime(a == 0 ? 74 : 69, 0.35f, 0);
                if (a > 0) voice(thud, 1.4f, 0.4f, 0, 0.2f, 0);
                break;
            case NIGHT:
                voice(gong, 0.6f, 0.85f, 0, 0.7f, 0);
                voice(boom, 0.8f, 0.8f, 0, 0.4f, 0);
                for (int i = 0; i < 9; i++) note(KEY - 3 + step5(9 - i), 0.32f, 0.5f - i * 0.12f, i * 0.035f);
                break;
            case DAWN:
                for (int i = 0; i < 9; i++) note(KEY + step5(i), 0.36f, -0.5f + i * 0.12f, i * 0.04f);
                chime(74, 0.4f, 0.34f);
                break;
            case FULL:
                chime(69, 0.4f, 0);
                chime(74, 0.4f, 0.12f);
                chime(81, 0.4f, 0.24f);
                break;
            case GIFT:
                for (int i = 0; i < 5; i++) note(KEY + 12 + step5(i * 2 % 7), 0.4f, 0.2f, i * 0.07f);
                chime(86, 0.35f, 0.30f);
                break;
            case PEACH:
                note(KEY + 24, 0.5f, 0, 0);
                note(KEY + 28, 0.5f, 0.1f, 0.06f);
                note(KEY + 31, 0.5f, 0.2f, 0.12f);
                chime(86, 0.3f, 0.12f);
                break;
            case GRAZE:
                voice(block, 1.5f, 0.28f, 0.2f, 0.2f, 0);
                break;
            case CRACK: // 噼里啪啦
                for (int i = 0; i < 15; i++) voice(pop, rng.range(0.6f, 1.5f), rng.range(0.35f, 0.75f), rng.range(-0.5f, 0.5f), 0.25f, i * 0.028f + rng.range(0, 0.02f));
                voice(boom, 1.6f, 0.5f, 0, 0.2f, 0);
                break;
            case CROW:
                voice(crow, 1, 0.42f, 0.4f, 0.25f, 0);
                break;
            case POUNCE:
                voice(growl, 1.25f, 0.42f, 0.35f, 0.15f, 0);
                break;
            case DART:
                voice(slash, 1.5f, 0.2f, 0.4f, 0.1f, 0);
                break;
            case FIZZ:
                voice(fizz, 1, 0.22f, 0.4f, 0.1f, 0);
                break;
            case ROCKET:
                voice(whistle, 1, 0.42f, 0, 0.3f, 0);
                voice(boom, 1.8f, 0.5f, 0, 0.2f, 0);
                break;
            case BURST:
                voice(boom, 1, 0.9f, 0, 0.45f, 0);
                for (int i = 0; i < 20; i++) voice(pop, rng.range(1.2f, 2.4f), rng.range(0.10f, 0.30f), rng.range(-0.8f, 0.8f), 0.4f, 0.15f + i * 0.035f + rng.range(0, 0.03f));
                break;
            case SLAY:
                voice(gong, 1.2f, 0.9f, 0, 0.6f, 0);
                voice(boom, 0.9f, 0.9f, 0, 0.4f, 0);
                for (int i = 0; i < 12; i++) note(KEY + step5(i), 0.42f, -0.6f + i * 0.1f, 0.05f + i * 0.045f);
                for (int i = 0; i < 18; i++) voice(pop, rng.range(0.8f, 2), rng.range(0.2f, 0.45f), rng.range(-0.8f, 0.8f), 0.4f, 0.2f + i * 0.05f);
                break;
            case LOTUS:
                voice(boom, 1.3f, 0.7f, 0, 0.4f, 0);
                note(50, 0.5f, -0.2f, 0);
                note(57, 0.5f, 0.2f, 0.03f);
                note(62, 0.5f, 0, 0.06f);
                break;
            case SPRING: // 竹子绷的一声
                voice(block, 0.7f, 0.42f, 0, 0.2f, 0);
                for (int i = 0; i < 3; i++) note(KEY + 7 + i * 5, 0.42f - 0.08f * i, 0, i * 0.035f);
                voice(whoosh, 1.35f, 0.22f, 0, 0.15f, 0.04f);
                break;
            case GUST:
                voice(whoosh, 0.55f, 0.42f, -0.2f, 0.3f, 0);
                voice(whoosh, 0.8f, 0.30f, 0.3f, 0.3f, 0.16f);
                for (int i = 0; i < 5; i++) note(KEY + 12 + step5(i), 0.16f, -0.3f + i * 0.15f, 0.05f + i * 0.05f);
                break;
            case CLANG:
                chime(86 + step5(a & 3), 0.20f, 0);
                voice(pop, 1.9f, 0.34f, 0.1f, 0.12f, 0);
                voice(block, 2.1f, 0.24f, 0.1f, 0.1f, 0);
                break;
            case PARRY: // 当的一声，余音很长
                chime(91, a > 0 ? 0.55f : 0.30f, 0);
                chime(98, a > 0 ? 0.34f : 0.20f, 0.01f);
                voice(slash, 1.6f, 0.26f, 0, 0.2f, 0);
                if (a > 0) voice(smallDrum, 0.9f, 0.6f, 0, 0.2f, 0);
                break;
            case BREAK:
                voice(gong, a > 0 ? 1.3f : 1.9f, a > 0 ? 0.55f : 0.36f, 0, 0.35f, 0);
                voice(bigDrum, 1.4f, 0.6f, 0, 0.2f, 0);
                for (int i = 0; i < 5; i++) voice(pop, rng.range(0.9f, 1.8f), 0.28f, rng.range(-0.4f, 0.4f), 0.2f, i * 0.02f);
                break;
            case HIT: {
                int n = degree(JASMINE[Math.max(0, a - 1) % JASMINE.length]);
                voice(slash, 0.95f, 0.26f, 0.1f, 0.12f, 0);
                voice(thud, 1.9f, 0.42f, 0, 0.08f, 0);
                note(n + 12, 0.5f, 0.1f, 0.004f);
                break;
            }
            case FELL: // 散了架，哗啦一地
                voice(gong, 1.6f, 0.36f, 0, 0.4f, 0);
                voice(thud, 1, 0.5f, 0, 0.2f, 0);
                for (int i = 0; i < 9; i++) voice(block, rng.range(0.8f, 1.9f), rng.range(0.12f, 0.26f), rng.range(-0.5f, 0.5f), 0.2f, 0.03f + i * 0.045f);
                for (int i = 0; i < 4; i++) note(KEY + 12 + step5(4 - i), 0.34f, 0, i * 0.05f);
                break;
            case TROUPE: { // 开场锣鼓：越敲越急
                float at = 0;
                for (int i = 0; i < 12; i++) {
                    voice(smallDrum, 1.15f, 0.26f + 0.02f * i, 0.1f, 0.15f, at);
                    if (i % 4 == 0) voice(gong, 2.2f, 0.24f, -0.2f, 0.25f, at);
                    at += 0.15f - 0.009f * i;
                }
                voice(gong, a > 0 ? 0.85f : 1.25f, a > 0 ? 0.9f : 0.5f, 0, 0.45f, at);
                if (a > 0) for (int i = 0; i < 3; i++) voice(bigDrum, 0.9f, 0.7f, 0, 0.35f, at + i * 0.2f);
                break;
            }
            case GLINT:
                if (a > 0) voice(growl, 1.5f, 0.34f, 0.2f, 0.2f, 0);
                else chime(103, 0.17f, 0);
                break;
            case SHOT:
                voice(slash, 1.9f, 0.22f, 0.4f, 0.1f, 0);
                voice(block, 0.8f, 0.24f, 0.4f, 0.1f, 0);
                break;
            case BORN:
                voice(gong, 1.35f, 0.45f, 0, 0.5f, 0);
                for (int i = 0; i < 5; i++) note(KEY + 12 + step5(i), 0.4f, 0, i * 0.06f);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 伴奏

    private double beatAt;
    private int sixteenth;
    private float calm = 0, padVol;
    private int mood;
    /** 每小节的根音（相对主音的半音数）：昼里明朗，夜里转到小调上 */
    private static final int[][] ROOT = {{0, 9, 5, 7}, {0, 5, 9, 7}, {9, 5, 0, 7}, {0, 7, 9, 5}};
    private static final int[] DARK = {9, 5, 9, 4};
    private static final int[][] FIGURE = {{0, 2, 4, 5, 4, 2, 4, 1}, {0, 4, 2, 4, 5, 4, 2, 4}, {0, 1, 2, 4, 2, 5, 4, 2}, {4, 2, 5, 4, 7, 5, 4, 2}};

    private static int nearFive(int semis) { // 靠到最近的五声音上，怎么叠都不打架
        int o = Math.floorMod(semis, 12), base = semis - o, best = 0;
        for (int v : FIVE) if (Math.abs(v - o) < Math.abs(best - o)) best = v;
        return base + best;
    }

    private void beat() {
        boolean night = wantNight;
        int s = sixteenth & 15, bar = sixteenth >> 4;
        int root = night ? DARK[bar & 3] : ROOT[mood][bar & 3], heat = wantChain >= 12 || night ? 2 : wantChain >= 4 || wantHeat > 0.45f ? 1 : 0;
        if (calm > 0.05f) {
            float v = calm;
            if (s == 0 || s == 10 && (bar & 1) == 1 || s == 8) note(KEY - 24 + root + (s == 8 ? 7 : 0), (s == 0 ? 0.34f : 0.22f) * v, -0.15f, 0);
            if ((s & 1) == 0) { // 分解和弦
                int k = FIGURE[(bar + mood) & 3][s >> 1];
                boolean skip = heat == 0 && (s == 6 || s == 14);
                if (!skip) note(KEY + nearFive(root + step5(k) - (root > 6 ? 12 : 0)), (s % 8 == 0 ? 0.19f : 0.13f) * v, s % 4 == 0 ? -0.4f : 0.4f, 0);
            }
            if (s == 4 || s == 12) voice(block, 1, 0.16f * v, 0.35f, 0.15f, 0);
            if (heat > 0 && (s & 1) == 0) voice(shaker, 1, (s % 4 == 2 ? 0.13f : 0.07f) * v, -0.3f, 0.05f, 0);
            if (s == 0 || heat > 0 && s == 6 || heat > 1 && (s == 10 || s == 8)) voice(bigDrum, heat > 1 ? 1.15f : 1.3f, (s == 0 ? 0.30f : 0.22f) * v, 0, 0.15f, 0);
            if (wantFight) { // 打起来了：戏台上的急急风
                boolean roll = (bar & 1) == 1 && s >= 8;
                if (roll || (s & 1) == 0) voice(smallDrum, 1.25f, (s % 4 == 0 ? 0.26f : 0.13f) * v, 0.15f, 0.12f, 0);
                if (s == 0 || s == 6) voice(gong, 2.3f, (s == 0 ? 0.17f : 0.10f) * v, -0.2f, 0.2f, 0);
                if (s == 0 || s == 3 || s == 8 || s == 11) voice(bigDrum, 1.35f, 0.24f * v, 0, 0.15f, 0);
            }
            if (heat > 1 && !wantFight && (s == 4 || s == 12)) voice(smallDrum, 1, 0.24f * v, 0.1f, 0.15f, 0);
            if (heat > 1 && (bar & 3) == 3 && s >= 12) voice(smallDrum, 1.2f + (s - 12) * 0.08f, 0.20f * v, 0.2f, 0.15f, 0);
        }
        for (int k = 0; k < 3; k++) padWant[k] = (float) Math.pow(2, (KEY - 57 - 12 + nearFive(root + THIRD[k])) / 12.0); // 簧片录的是 220Hz（A3，57）
        sixteenth++;
    }

    private static final int[] THIRD = {0, 7, 12};

    // ---------------------------------------------------------------- 混音

    private final float[][] comb = {new float[1687], new float[1601], new float[2053], new float[2251]};
    private final float[][] pass = {new float[389], new float[307]};
    private final int[] combAt = new int[4], passAt = new int[2];
    private final float[] damp = new float[4];
    private float ceiling = 1, loud = 1;

    /** 往 out 里写 frames 帧立体声（左右交错），-1..1 */
    public void render(float[] out, int frames) {
        if (!built) {
            java.util.Arrays.fill(out, 0, frames * 2, 0);
            return;
        }
        while (headAt != tail) {
            int id, a;
            synchronized (what) {
                if (tail - headAt > QUEUE) headAt = tail - QUEUE;
                id = what[headAt & QUEUE - 1];
                a = arg[headAt & QUEUE - 1];
                headAt++;
            }
            handle(id, a);
        }
        if (wantMood >= 0) mood = wantMood & 3;
        double pace = RATE * 60.0 / (112 + 26 * Math.min(1.2f, wantHeat) + (wantNight ? 10 : 0)) / 4;
        float aim = wantMood < 0 ? 0 : 1;
        for (int i = 0; i < frames; i++) {
            if (--beatAt <= 0) {
                beatAt += pace;
                beat();
            }
            calm += (aim - calm) * 0.00002f;
            float l = 0, r = 0, send = 0;
            for (int v = 0; v < VOICES; v++) {
                float[] s = wave[v];
                if (s == null) continue;
                if (delay[v] > 0) {
                    delay[v]--;
                    continue;
                }
                double p = pos[v];
                int k = (int) p;
                if (k + 1 >= s.length) {
                    wave[v] = null;
                    continue;
                }
                float f = (float) (p - k), x = s[k] + (s[k + 1] - s[k]) * f;
                l += x * volL[v];
                r += x * volR[v];
                send += x * (volL[v] + volR[v]) * 0.5f * wet[v];
                pos[v] = p + rate[v];
            }
            // 垫在底下的笙
            padVol += (0.050f * calm - padVol) * 0.00004f;
            if (padVol > 0.0005f) {
                float x = pad(0) + 0.8f * pad(1) + 0.6f * pad(2);
                l += x * padVol;
                r += x * padVol;
                send += x * padVol * 0.5f;
            }
            float tail = 0;
            for (int c = 0; c < 4; c++) {
                float[] b = comb[c];
                float y = b[combAt[c]];
                damp[c] += (y - damp[c]) * 0.55f;
                b[combAt[c]] = send + damp[c] * 0.80f;
                if (++combAt[c] == b.length) combAt[c] = 0;
                tail += y;
            }
            tail *= 0.25f;
            for (int c = 0; c < 2; c++) {
                float[] b = pass[c];
                float y = b[passAt[c]], in = tail + y * 0.5f;
                b[passAt[c]] = in;
                tail = y - in * 0.5f;
                if (++passAt[c] == b.length) passAt[c] = 0;
            }
            l = (l + tail * 0.8f) * 1.15f;
            r = (r + tail * 0.7f) * 1.15f;
            // 太响就整体压一压，不削顶
            float peak = Math.max(Math.abs(l), Math.abs(r));
            ceiling = peak * ceiling > 0.92f ? 0.92f / peak : Math.min(1, ceiling + 0.00002f);
            loud += ((mute ? 0 : low ? 0.22f : 1) - loud) * 0.0006f;
            float vol = loud * ceiling;
            out[i * 2] = l * vol;
            out[i * 2 + 1] = r * vol;
        }
    }

    private final double[] padAt = new double[3];
    private final float[] padRate = {1, 1, 1}, padWant = {1, 1, 1};

    private float pad(int k) {
        padRate[k] += (padWant[k] - padRate[k]) * 0.0004f;
        double p = padAt[k];
        int i = (int) p;
        float f = (float) (p - i), v = reed[i] + (reed[(i + 1) % reed.length] - reed[i]) * f;
        p += padRate[k];
        if (p >= reed.length) p -= reed.length;
        padAt[k] = p;
        return v;
    }
}
