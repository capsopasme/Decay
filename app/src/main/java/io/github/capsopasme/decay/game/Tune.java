package io.github.capsopasme.decay.game;

/**
 * 声音，全部现场合成，不带一个音频文件。每处天地各有一套和声和琴音，跑得越久鼓点越满；
 * 头目来了换成急促的低音，骑上坐骑多一条旋律。捡光屑弹的是当下和弦里的音，所以怎么捡都不跑调。
 * 纯 Java：{@link #render} 由外头的音频线程来要数据，{@link #play} 随便哪个线程都能叫。
 */
public final class Tune {
    public static final int RATE = 48000;

    // ---------------------------------------------------------------- 外头递进来的

    private static final int QUEUE = 64;
    private final int[] what = new int[QUEUE], arg = new int[QUEUE];
    private volatile int tail;
    private int headAt;
    private volatile boolean mute, low;
    private volatile int wantPlay, wantPlace, wantFight;
    private volatile float wantHeat;
    private volatile boolean wantRide, wantStill;

    void play(int id, int a) {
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

    /** playing：1 在跑，0 标题，-1 人没了；fight：1 精英，2 头目 */
    void pump(int playing, int place, float heat, int fight, boolean ride, boolean still) {
        wantPlay = playing;
        wantPlace = place;
        wantHeat = heat;
        wantFight = fight;
        wantRide = ride;
        wantStill = still;
    }

    // ---------------------------------------------------------------- 乐器：开头一次做好

    private static final int KEYS = 8, KEY_LOW = 40, KEY_STEP = 7;
    private float[][] keys, plucks, bells, reeds;
    private float[] bass, saw, kick, snare, hat, tom, rim, shaker, boom, whoosh, slash, thud, crack, glassy, swell, growl;
    private volatile boolean built;
    private final Rng rng = new Rng(2024);

    /** 合成全部音色，费上百毫秒，放在后台线程里做 */
    public void build() {
        if (built) return;
        keys = new float[KEYS][];
        plucks = new float[KEYS][];
        bells = new float[KEYS][];
        reeds = new float[KEYS][];
        for (int i = 0; i < KEYS; i++) {
            float f = hz(KEY_LOW + i * KEY_STEP);
            keys[i] = piano(f, 2.6f - 0.16f * i);
            plucks[i] = kalimba(f);
            bells[i] = bell(f);
            reeds[i] = accordion(f);
        }
        bass = lowSaw(55, 0.075f);
        saw = lowSaw(220, 0.16f);
        kick = drum(0.30f, 150, 46, 34, 12, 0.10f);
        tom = drum(0.42f, 170, 84, 16, 8, 0.12f);
        snare = snare();
        hat = grain(0.05f, 85, 0.95f);
        shaker = grain(0.075f, 42, 0.8f);
        rim = wood();
        boom = drum(1.5f, 88, 31, 6, 3.2f, 0.7f);
        thud = drum(0.20f, 120, 52, 26, 19, 0.5f);
        whoosh = sweep(0.34f, 420, 1900, 650, 8, 0.9f);
        slash = sweep(0.20f, 1700, 7200, 4200, 16, 0.6f);
        crack = grain(0.16f, 30, 0.35f);
        glassy = shards();
        swell = sweep(1.5f, 200, 1500, 5200, -1.1f, 1.1f);
        growl = growl();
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

    /** 软槌的琴：几个略微走音的分音，高的先散；起头有一点木头声 */
    private float[] piano(float f, float seconds) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        for (int k = 1; k <= 7; k++) {
            float g = (float) Math.pow(0.52, k - 1) * (k == 2 ? 0.8f : 1), d = 1.5f + 0.9f * k + f * 0.0022f * k, r = k * (1 + 0.0004f * k * k);
            if (f * r > 14000) break;
            for (int s = -1; s <= 1; s += 2) {
                double p = rng.next() * 6, w = 2 * Math.PI * f * r * (1 + s * 0.0007) / RATE;
                for (int i = 0; i < n; i++, p += w) out[i] += 0.5f * g * (float) (Math.sin(p) * Math.exp(-d * i / RATE));
            }
        }
        float lp = 0;
        for (int i = 0; i < n; i++) {
            lp += (rng.range(-1, 1) - lp) * 0.12f;
            out[i] = (out[i] + lp * 0.5f * (float) Math.exp(-60f * i / RATE)) * Math.min(1, i / 110f);
        }
        return level(out, 0.85f);
    }

    /** 拇指琴：基音加一个高得多的、很快就没了的分音 */
    private float[] kalimba(float f) {
        int n = (int) (RATE * 1.1f);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            out[i] = (float) (Math.sin(2 * Math.PI * f * t) * Math.exp(-5 * t) + 0.30 * Math.sin(2 * Math.PI * f * 2.003 * t) * Math.exp(-9 * t) + 0.22 * Math.sin(2 * Math.PI * f * 5.42 * t) * Math.exp(-26 * t)) * Math.min(1, i / 40f);
        }
        return level(out, 0.85f);
    }

    /** 手风琴：每个音两三片略微走音的簧，一推一收 */
    private float[] accordion(float f) {
        int n = (int) (RATE * 0.52f);
        float[] out = new float[n];
        for (int k = 1; k <= 8; k++) {
            if (f * k > 9000) break;
            float g = (k % 2 == 1 ? 1 : 0.55f) / (float) Math.pow(k, 1.25);
            for (int s = -1; s <= 1; s++) {
                double p = rng.next() * 6, w = 2 * Math.PI * f * k * (1 + s * 0.0038) / RATE;
                for (int i = 0; i < n; i++, p += w) out[i] += g * (float) Math.sin(p);
            }
        }
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            out[i] *= Math.min(1, t / 0.022f) * (t < 0.22f ? 1 : (float) Math.exp(-9 * (t - 0.22f)));
        }
        return level(out, 0.55f);
    }

    /** 冰铃 */
    private float[] bell(float f) {
        int n = (int) (RATE * 2.2f);
        float[] out = new float[n], r = {1, 2.01f, 2.99f, 4.17f, 5.43f, 6.8f}, g = {1, 0.42f, 0.30f, 0.20f, 0.13f, 0.08f}, d = {1.9f, 2.8f, 3.7f, 5.5f, 8, 12};
        for (int k = 0; k < r.length; k++) {
            if (f * r[k] > 15000) break;
            double p = 0, w = 2 * Math.PI * f * r[k] / RATE;
            for (int i = 0; i < n; i++, p += w) out[i] += g[k] * (float) (Math.sin(p) * Math.exp(-d[k] * i / RATE)) * Math.min(1, i / 60f);
        }
        return level(out, 0.8f);
    }

    /** 滤过的锯齿，一秒一圈能接上 */
    private float[] lowSaw(int f, float open) {
        float[] out = new float[RATE];
        for (int k = 1; k * f < 9000; k++) {
            float g = 1f / k / (1 + (k * f * open / 90) * (k * f * open / 90));
            for (int i = 0; i < RATE; i++) out[i] += g * (float) (Math.sin(2 * Math.PI * f * k * i / RATE) + 0.6 * Math.sin(2 * Math.PI * (f * k + 1) * i / RATE + k * 1.7) + 0.6 * Math.sin(2 * Math.PI * (f * k - 1) * i / RATE + k * 0.6));
        }
        float m = 0;
        for (float v : out) m = Math.max(m, Math.abs(v));
        for (int i = 0; i < RATE; i++) out[i] *= 0.7f / m;
        return out;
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
            out[i] = ((float) Math.sin(p) * (float) Math.exp(-decay * t) + skin * lp * (float) Math.exp(-decay * 4.5f * t)) * Math.min(1, i / 30f);
        }
        return level(out, 0.95f);
    }

    private float[] snare() {
        int n = (int) (RATE * 0.24f);
        float[] out = new float[n];
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE, v = rng.range(-1, 1);
            lp += (v - lp) * 0.45f;
            out[i] = (float) (0.55 * Math.sin(2 * Math.PI * 190 * t) * Math.exp(-28 * t) + (v - 0.6 * lp) * Math.exp(-19 * t)) * Math.min(1, i / 16f);
        }
        return level(out, 0.8f);
    }

    private float[] wood() {
        int n = (int) (RATE * 0.07f);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            float t = i / (float) RATE;
            out[i] = (float) ((Math.sin(2 * Math.PI * 1180 * t) + 0.5 * Math.sin(2 * Math.PI * 1890 * t)) * Math.exp(-80 * t)) * Math.min(1, i / 12f);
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

    /** 一阵风：带通的噪声，中心频率从 f0 到 f1 再到 f2；decay 为负就是越来越响 */
    private float[] sweep(float seconds, float f0, float f1, float f2, float decay, float width) {
        int n = (int) (RATE * seconds);
        float[] out = new float[n];
        float lo = 0, band = 0;
        for (int i = 0; i < n; i++) {
            float u = i / (float) n, f = u < 0.35f ? M.lerp(f0, f1, u / 0.35f) : M.lerp(f1, f2, (u - 0.35f) / 0.65f);
            float k = 2 * (float) Math.sin(Math.PI * f / RATE), in = rng.range(-1, 1), hi = in - lo - width * band;
            band += k * hi;
            lo += k * band;
            out[i] = band * (float) Math.exp(-decay * u * seconds) * M.smooth(0, 0.10f, u) * M.smooth(1, decay < 0 ? 0.94f : 0.6f, u);
        }
        return level(out, 0.8f);
    }

    /** 哗啦一下碎了 */
    private float[] shards() {
        int n = (int) (RATE * 0.8f);
        float[] out = new float[n];
        for (int k = 0; k < 26; k++) {
            float at = rng.next() * rng.next() * 0.28f, f = rng.range(2100, 8200), d = rng.range(16, 44), g = rng.range(0.2f, 1);
            for (int i = (int) (at * RATE), j = 0; i < n; i++, j++) out[i] += g * (float) (Math.sin(2 * Math.PI * f * j / RATE) * Math.exp(-d * j / RATE)) * Math.min(1, j / 14f);
        }
        return level(out, 0.7f);
    }

    /** 庞然大物的低吼 */
    private float[] growl() {
        int n = (int) (RATE * 1.5f);
        float[] out = new float[n];
        double p = 0, q = 0;
        float lp = 0, l2 = 0;
        for (int i = 0; i < n; i++) {
            float t = i / (float) n, f = 66 + 30 * M.sin(t * 3.1f) - 24 * t;
            p += f / RATE;
            p -= Math.floor(p);
            q += (f * 1.012f + 5 * M.sin(t * 70)) / RATE;
            q -= Math.floor(q);
            float v = (float) (2 * p - 1 + 2 * q - 1) + 0.7f * rng.range(-1, 1);
            float k = 0.035f + 0.09f * M.smooth(0, 0.25f, t) * M.smooth(1, 0.4f, t);
            lp += (v - lp) * k;
            l2 += (lp - l2) * k * 2;
            out[i] = l2 * M.smooth(0, 0.08f, t) * M.smooth(1, 0.45f, t) * (0.75f + 0.25f * M.sin(i * 0.0042f));
        }
        return level(out, 0.9f);
    }

    // ---------------------------------------------------------------- 发声

    private static final int VOICES = 44;
    private final float[][] wave = new float[VOICES][];
    private final double[] pos = new double[VOICES];
    private final float[] rate = new float[VOICES], volL = new float[VOICES], volR = new float[VOICES], wet = new float[VOICES], hold = new float[VOICES], env = new float[VOICES];
    private final int[] delay = new int[VOICES];
    private final boolean[] music = new boolean[VOICES];
    private int nextVoice;
    private boolean scoring;

    private int voice(float[] s, float speed, float vol, float pan, float send, float later) {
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
        hold[v] = 0;
        env[v] = 1;
        music[v] = scoring;
        return v;
    }

    private void note(float[][] bank, float midi, float vol, float pan, float send, float later) {
        int k = Math.max(0, Math.min(KEYS - 1, Math.round((midi - KEY_LOW) / KEY_STEP)));
        voice(bank[k], (float) Math.pow(2, (midi - KEY_LOW - k * KEY_STEP) / 12), vol, pan, send, later);
    }

    /** 会一直响的那种音色，响 seconds 秒就收 */
    private void tone(float[] loop, float base, float midi, float seconds, float vol, float pan, float send) {
        int v = voice(loop, hz(midi) / base, vol, pan, send, 0);
        hold[v] = seconds * RATE;
        env[v] = 0;
    }

    // ---------------------------------------------------------------- 谱子

    /** 每处天地：主音、快慢、四小节的和弦（根音和三个和弦音，相对主音的半音数）、旋律（相对主音，-99 不响） */
    private static final int[] HOME = {62, 58, 66, 64, 67, 57, 55, 53, 60, 65, 62, 57};
    private static final float[] PACE = {118, 104, 112, 108, 114, 110, 100, 116, 92, 122, 102, 96};
    private static final int[][][] CHORD = {
            {{0, 4, 7, 14}, {-5, 2, 7, 11}, {-3, 4, 9, 12}, {-7, 0, 5, 9}},
            {{0, 7, 11, 16}, {-3, 4, 7, 12}, {-7, 0, 4, 9}, {-5, 2, 5, 9}},
            {{0, 3, 7, 10}, {-4, 3, 8, 12}, {3, 7, 10, 15}, {-2, 5, 10, 14}},
            {{0, 3, 7, 14}, {-4, 3, 7, 12}, {-7, 0, 5, 8}, {-2, 2, 5, 10}},
            {{0, 4, 7, 9}, {-3, 4, 7, 12}, {2, 7, 9, 14}, {-5, 2, 7, 9}},
            {{0, 4, 7, 12}, {1, 5, 8, 13}, {-2, 5, 8, 10}, {0, 4, 7, 12}},
            {{0, 3, 7, 12}, {-4, 3, 8, 12}, {-7, 0, 5, 8}, {-2, 2, 5, 10}},
            {{0, 7, 12, 14}, {-2, 5, 10, 14}, {-4, 3, 7, 12}, {-5, 2, 7, 11}},
            {{0, 3, 7, 14}, {2, 6, 9, 14}, {-4, 3, 7, 11}, {-5, -1, 2, 7}},
            {{0, 4, 7, 12}, {-7, 0, 5, 9}, {-5, 2, 7, 11}, {0, 4, 7, 12}},
            {{0, 7, 12, 16}, {-3, 4, 9, 14}, {-7, 0, 9, 12}, {-5, 2, 7, 14}},
            {{0, 7, 12, 15}, {-2, 5, 10, 14}, {-5, 2, 7, 10}, {-4, 3, 8, 12}}};
    private static final int[][] TUNE = {
            {16, -99, -99, 14, -99, 12, -99, 14, 16, -99, 19, -99, -99, -99, 14, -99, 12, -99, -99, 9, -99, 12, -99, 14, 16, -99, -99, 14, 12, -99, -99, -99,
                    16, -99, -99, 14, -99, 12, -99, 16, 19, -99, 21, -99, -99, -99, 19, -99, 17, -99, -99, 16, -99, 14, -99, 12, 14, -99, -99, -99, -99, -99, -99, -99},
            {19, -99, -99, -99, 16, -99, -99, -99, 14, -99, 16, -99, -99, -99, -99, -99, 16, -99, -99, -99, 12, -99, -99, 11, 12, -99, -99, -99, -99, -99, -99, -99,
                    9, -99, -99, 12, -99, -99, 16, -99, 14, -99, -99, -99, 12, -99, -99, -99, 14, -99, -99, 17, -99, -99, 16, -99, 14, -99, -99, -99, -99, -99, -99, -99},
            {12, -99, 15, -99, -99, 17, -99, 15, -99, 12, -99, -99, 10, -99, -99, -99, 12, -99, 15, -99, -99, 19, -99, 17, -99, 15, -99, -99, 12, -99, -99, -99,
                    22, -99, 19, -99, -99, 17, -99, 19, -99, 15, -99, -99, 17, -99, -99, -99, 14, -99, 17, -99, -99, 15, -99, 12, -99, 10, -99, -99, 12, -99, -99, -99},
            {19, -99, -99, 15, -99, -99, 14, -99, 15, -99, -99, -99, -99, -99, -99, -99, 19, -99, -99, 20, -99, -99, 19, -99, 15, -99, -99, -99, -99, -99, -99, -99,
                    17, -99, -99, 15, -99, -99, 12, -99, 14, -99, -99, 15, -99, -99, -99, -99, 14, -99, -99, 10, -99, -99, 14, -99, 12, -99, -99, -99, -99, -99, -99, -99},
            // 灯城：宫商角徵羽
            {12, -99, -99, 14, 16, -99, 19, -99, 16, -99, 14, -99, 12, -99, 9, -99, 7, -99, -99, 9, 12, -99, 14, -99, 12, -99, -99, -99, -99, -99, -99, -99,
                    16, -99, -99, 19, 21, -99, 19, -99, 16, -99, 19, -99, 14, -99, -99, -99, 12, -99, 14, 16, 14, -99, 12, -99, 9, -99, 12, -99, -99, -99, -99, -99},
            // 赤砂遗都：带半音的古调
            {12, -99, 13, 16, -99, -99, 17, 16, 13, -99, 12, -99, -99, -99, -99, -99, 16, -99, 17, 19, -99, -99, 20, 19, 17, -99, 16, -99, -99, -99, -99, -99,
                    19, -99, 20, 22, -99, 20, 19, -99, 17, -99, 16, 17, 16, -99, 13, -99, 12, -99, -99, 13, 16, -99, 13, -99, 12, -99, -99, -99, -99, -99, -99, -99},
            // 熔炉深渊：低沉的号子
            {12, -99, -99, -99, 12, -99, 15, -99, 14, -99, -99, -99, -99, -99, -99, -99, 12, -99, -99, -99, 10, -99, 12, -99, 7, -99, -99, -99, -99, -99, -99, -99,
                    15, -99, -99, -99, 15, -99, 17, -99, 19, -99, -99, -99, 17, -99, 15, -99, 14, -99, -99, 12, -99, -99, 10, -99, 12, -99, -99, -99, -99, -99, -99, -99},
            // 坠云港：迎风扬帆的号角
            {7, -99, 12, -99, -99, -99, 14, 15, 19, -99, -99, -99, 17, -99, 15, -99, 14, -99, -99, -99, 10, -99, 14, -99, 12, -99, -99, -99, -99, -99, -99, -99,
                    19, -99, 22, -99, -99, -99, 19, 17, 15, -99, -99, 17, 19, -99, -99, -99, 17, -99, 15, -99, 14, -99, -99, -99, 12, -99, -99, -99, -99, -99, -99, -99},
            // 禁页书库：八音盒似的慢曲
            {19, -99, -99, 15, -99, -99, 12, -99, 18, -99, -99, 14, -99, -99, -99, -99, 19, -99, -99, 15, -99, -99, 12, -99, 11, -99, -99, 14, -99, -99, -99, -99,
                    22, -99, -99, 19, -99, -99, 15, -99, 21, -99, -99, 18, -99, -99, -99, -99, 20, -99, -99, 19, -99, -99, 15, -99, 14, -99, -99, -99, -99, -99, -99, -99},
            // 水车镇：蹦蹦跳跳的集市小调
            {12, -99, -99, 16, 19, -99, 16, -99, 12, -99, -99, 14, 16, -99, 12, -99, 17, -99, -99, 21, 17, -99, 16, -99, 17, -99, -99, 19, 21, -99, -99, -99,
                    19, -99, -99, 23, 19, -99, 17, -99, 14, -99, -99, 16, 17, -99, 14, -99, 16, -99, -99, 14, 12, -99, 14, -99, 12, -99, -99, -99, -99, -99, -99, -99},
            // 霁雪朱阙：雪后初晴，檐铃似的宫调
            {19, -99, -99, -99, 21, -99, 19, -99, 16, -99, -99, 14, 16, -99, -99, -99, 14, -99, -99, 12, 14, -99, 16, -99, 19, -99, -99, -99, -99, -99, -99, -99,
                    21, -99, -99, -99, 24, -99, 21, -99, 19, -99, -99, 16, 19, -99, -99, -99, 16, -99, 14, -99, 12, -99, -99, 14, 12, -99, -99, -99, -99, -99, -99, -99},
            // 残阳剑冢：一支孤零零的羽调
            {12, -99, -99, -99, 15, -99, -99, 17, 19, -99, -99, -99, -99, -99, 17, -99, 15, -99, -99, 12, 10, -99, -99, -99, 12, -99, -99, -99, -99, -99, -99, -99,
                    19, -99, -99, 22, 24, -99, -99, -99, 22, -99, 19, -99, 17, -99, -99, -99, 15, -99, 17, -99, 15, -99, 12, -99, 10, -99, -99, 12, -99, -99, -99, -99}};
    private static final int[][] FIGURE = {{0, 2, 3, 2, 1, 2, 3, 2}, {0, 1, 2, 3, 2, 1, 2, 1}, {0, 3, 1, 2, 0, 3, 2, 1}, {3, 2, 1, 2, 3, 1, 2, 0}, {0, 2, 1, 3, 2, 3, 1, 2}, {0, 1, 2, 3, 2, 3, 1, 2}, {0, 0, 2, 1, 0, 0, 3, 2}, {0, 0, 1, 2, 0, 0, 3, 2}, {0, 1, 2, 3, 1, 2, 3, 2}, {0, 2, 1, 2, 3, 2, 1, 2}, {0, 2, 3, 1, 3, 2, 3, 1}, {0, 2, 1, 3, 0, 1, 2, 1}};
    /** 头目的低音 */
    private static final int[] RIFF = {0, 0, 12, 0, 0, 10, 0, 7, 0, 0, 12, 0, 13, 12, 7, 6};
    private static final int[] DOOM = {0, 0, -4, -2};

    private double beatAt;
    private int sixteenth, place, pentAt;
    private float calm, padVol, dull = 1;
    private boolean fighting;

    private int chordNote(int bar, int i) {
        int[] c = CHORD[place][bar & 3];
        return HOME[place] + c[Math.floorMod(i, 4)] + 12 * Math.floorDiv(i, 4);
    }

    private float[][] bank() {
        return place == Biome.GLOW || place == Biome.CITY || place == Biome.DUNES || place == Biome.LIBRARY || place == Biome.TOMB ? plucks : place == Biome.FROST ? bells : place == Biome.VILLAGE ? reeds : keys;
    }

    private void beat() {
        int s = sixteenth & 15, bar = sixteenth >> 4;
        if (s == 0) {
            place = Math.floorMod(wantPlace, HOME.length);
            fighting = wantFight > 1;
        }
        scoring = true;
        float v = calm, heat = wantHeat;
        boolean ride = wantRide, idle = wantPlay == 0;
        int home = HOME[place];
        if (v > 0.03f) {
            if (place == Biome.VILLAGE && (bar & 7) == 0 && (s == 0 || s == 8)) note(bells, home - 12, (s == 0 ? 0.20f : 0.13f) * v, 0.5f, 0.85f, 0); // 远处钟楼的钟
            if (place == Biome.PALACE && (bar & 3) == 0 && s == 0) note(bells, home, 0.17f * v, 0.45f, 0.9f, 0); // 山门里的钟
            if (place == Biome.TOMB && !idle && (bar & 3) == 3 && s == 8) voice(glassy, 1.7f, 0.05f * v, -0.5f, 0.8f, 0); // 风吹过剑丛，远远一声铮
            if (fighting) battle(s, bar, v);
            else {
                int[] c = CHORD[place][bar & 3];
                // 琶音
                if ((s & 1) == 0) {
                    int k = FIGURE[place][s >> 1];
                    note(bank(), home + c[k] + (place == Biome.FROST ? 12 : 0), (s % 8 == 0 ? 0.20f : 0.13f) * v * (idle ? 1.1f : 1), s % 4 == 0 ? -0.45f : 0.45f, 0.4f, 0);
                } else if (heat > 0.35f && !idle && (s == 3 || s == 11 || s == 14)) note(bank(), home + c[(s >> 1) & 3] + 12, 0.08f * v, 0.2f, 0.5f, 0);
                if (s == 0) note(keys, home + c[0] - 12, 0.26f * v, -0.1f, 0.35f, 0);
                if (!idle) {
                    // 低音
                    int[] at = place == Biome.MIRROR ? new int[]{0, 7, 10} : place == Biome.DUNES ? new int[]{0, 3, 6, 8, 11} : place == Biome.FORGE ? new int[]{0, 4, 8, 12} : place == Biome.DOCK ? new int[]{0, 6, 8, 14} : place == Biome.LIBRARY || place == Biome.VILLAGE ? new int[]{0, 8} : place == Biome.TOMB ? new int[]{0, 6, 8} : place == Biome.PALACE ? new int[]{0, 7, 10} : new int[]{0, 3, 6, 10, 14};
                    if (place == Biome.FORGE && (s == 4 || s == 12)) note(bells, home + 36 + (s == 12 ? 3 : 0), 0.10f * v, s == 4 ? -0.4f : 0.4f, 0.12f, 0); // 远处的打铁声
                    for (int q : at) if (q == s) tone(bass, 55, home + c[0] - 24 + (s == 10 || place == Biome.VILLAGE && s == 8 ? 7 : 0), 0.20f, 0.30f * v, 0, 0.05f);
                    if (place == Biome.VILLAGE && (s == 4 || s == 12)) for (int k = 1; k < 3; k++) note(reeds, home + c[k], 0.09f * v, k == 1 ? -0.3f : 0.3f, 0.2f, 0); // 嘣——嚓里的那个“嚓”
                    // 鼓
                    boolean half = place == Biome.MIRROR && heat < 0.5f;
                    if (s == 0 || s == 8 && !half || s == 10 && half || heat > 0.3f && s == 6 || heat > 0.7f && s == 14) voice(kick, 1, 0.50f * v, 0, 0.04f, 0);
                    if (half ? s == 8 : s == 4 || s == 12) voice(snare, place == Biome.GLOW ? 1.25f : 1, (0.13f + 0.12f * Math.min(1, heat + (ride ? 0.5f : 0))) * v, 0.05f, 0.22f, 0);
                    if ((s & 1) == 0) voice(shaker, 1, (s % 4 == 2 ? 0.12f : 0.06f) * v, 0.35f, 0.05f, 0);
                    else if (heat > 0.45f || ride) voice(hat, 1, 0.05f * v, -0.3f, 0.03f, 0);
                    if (wantFight == 1 && (s % 4 == 0 || s == 7 || s == 15)) voice(tom, s % 8 == 0 ? 0.8f : 1.15f, 0.26f * v, 0.2f, 0.2f, 0);
                    if ((bar & 7) == 7 && s >= 12) voice(tom, 1.35f - 0.12f * (s - 12), 0.24f * v, 0, 0.2f, 0);
                }
                // 旋律：骑着坐骑一定有；平时八小节里唱四小节
                int m = TUNE[place][(sixteenth >> 0) & 63];
                if (m > -90 && (ride || !idle && (bar & 7) >= 4 || idle)) {
                    note(ride ? keys : bank(), home + m, (ride ? 0.34f : 0.21f) * v, 0.1f, 0.5f, 0);
                    if (ride) note(bells, home + m + 12, 0.10f * v, -0.1f, 0.5f, 0);
                }
            }
        }
        int[] c = CHORD[place][bar & 3];
        for (int k = 0; k < 3; k++) padWant[k] = hz(fighting ? home - 12 + DOOM[bar & 3] + (k == 0 ? 0 : k == 1 ? 7 : 12 + 3) : home + c[k + 1] - 12) / 220f;
        sixteenth++;
        scoring = false;
    }

    private void battle(int s, int bar, float v) {
        int home = HOME[place] - 24 + DOOM[bar & 3];
        tone(bass, 55, home + RIFF[s], 0.09f, 0.34f * v, 0, 0.05f);
        if (s % 4 == 0) voice(kick, 1, 0.56f * v, 0, 0.05f, 0);
        if (s == 4 || s == 12) voice(snare, 1, 0.28f * v, 0, 0.25f, 0);
        if ((s & 1) == 0) voice(hat, 1, (s % 4 == 2 ? 0.12f : 0.06f) * v, 0.3f, 0.05f, 0);
        if (s == 3 || s == 6 || s == 11 || s == 14) voice(tom, s == 14 ? 0.8f : 1.1f, 0.24f * v, -0.2f, 0.2f, 0);
        if (s == 0 || s == 6 || s == 12 && (bar & 1) == 1) for (int k = 0; k < 3; k++) tone(saw, 220, home + 24 + (k == 0 ? 0 : k == 1 ? 7 : 15), 0.13f, 0.10f * v, k * 0.4f - 0.4f, 0.35f);
        if ((s & 1) == 0 && (bar & 3) >= 2) note(bank(), home + 36 + new int[]{0, 3, 7, 12, 15, 12, 7, 3}[s >> 1], 0.13f * v, s % 4 == 0 ? -0.4f : 0.4f, 0.4f, 0);
        if ((bar & 3) == 3 && s >= 12) voice(snare, 1.1f, (0.12f + 0.05f * (s - 12)) * v, 0, 0.2f, 0);
    }

    // ---------------------------------------------------------------- 动静

    private static final int[] PENT = {0, 1, 2, 3};

    private void handle(int id, int a) {
        int bar = Math.max(0, sixteenth - 1) >> 4;
        switch (id) {
            case Cue.JUMP:
                voice(whoosh, 1.35f, 0.17f, -0.1f, 0.1f, 0);
                break;
            case Cue.FLIP:
                voice(whoosh, 1.8f, 0.22f, 0, 0.15f, 0);
                break;
            case Cue.DIVE:
                voice(whoosh, 0.85f, 0.34f, 0, 0.1f, 0);
                break;
            case Cue.SLIDE:
                voice(whoosh, 0.62f, 0.26f, 0, 0.1f, 0);
                voice(shaker, 0.6f, 0.20f, 0, 0.1f, 0);
                break;
            case Cue.LAND:
                voice(thud, 1.25f, 0.24f, 0, 0.05f, 0);
                break;
            case Cue.SLAM:
                voice(thud, 0.75f, 0.60f, 0, 0.2f, 0);
                voice(crack, 0.7f, 0.22f, 0, 0.2f, 0);
                break;
            case Cue.SLASH:
                voice(slash, a >= 3 ? 0.62f : 1 + 0.08f * a, a >= 3 ? 0.44f : 0.30f, 0.1f, 0.15f, 0);
                if (a == 4) voice(boom, 1.6f, 0.4f, 0, 0.2f, 0.03f);
                break;
            case Cue.HIT:
                voice(thud, a > 0 ? 2.1f : 1.5f, a > 0 ? 0.16f : 0.42f, 0.1f, 0.1f, 0);
                voice(crack, a > 0 ? 2.2f : 1.5f, a > 0 ? 0.10f : 0.30f, 0.1f, 0.12f, 0);
                break;
            case Cue.KILL:
                voice(glassy, a > 0 ? 0.7f : 1, a > 0 ? 0.55f : 0.36f, 0.1f, 0.35f, 0);
                voice(boom, a > 0 ? 1 : 1.9f, a > 0 ? 0.8f : 0.40f, 0, 0.3f, 0);
                break;
            case Cue.THROW:
                voice(slash, a > 0 ? 1.25f : 1.75f, a > 0 ? 0.40f : 0.12f, 0.1f, a > 0 ? 0.3f : 0.06f, 0);
                break;
            case Cue.GLINT: {
                int k = Math.min(15, a - 1);
                note(place == Biome.GLOW ? plucks : bells, chordNote(bar, k % 8 + 4) + (k >= 8 ? 12 : 0), 0.20f, 0.15f, 0.35f, 0);
                break;
            }
            case Cue.SKILL:
            case Cue.ITEM:
                for (int i = 0; i < 4; i++) note(bells, chordNote(bar, 4 + i), 0.24f, -0.2f + 0.15f * i, 0.5f, i * 0.05f);
                if (a > 0) voice(whoosh, 0.6f, 0.4f, 0, 0.3f, 0);
                break;
            case Cue.WIND: // 抬手：冲着脚来的声音低、冲着头来的高，闭着眼也分得清
                voice(rim, a > 0 ? 0.70f : 1.55f, 0.42f, 0.35f, 0.25f, 0);
                tone(saw, 220, a > 0 ? 45 : 69, 0.16f, 0.13f, 0.35f, 0.3f);
                if (a > 1) { // 得翻一下的：低音连着两声
                    voice(rim, 0.70f, 0.42f, 0.35f, 0.25f, 0.13f);
                    tone(saw, 220, 52, 0.16f, 0.13f, 0.35f, 0.3f);
                }
                break;
            case Cue.TICK: // 预备：清清脆脆一下
                voice(rim, a > 0 ? 1.05f : 2.1f, 0.34f, 0.15f, 0.12f, 0);
                note(bells, a > 0 ? 72 : 84, 0.16f, 0.15f, 0.25f, 0);
                break;
            case Cue.FIRE:
                voice(whoosh, a > 0 ? 0.75f : 1.1f, 0.34f, 0.4f, 0.2f, 0);
                voice(thud, 1.7f, 0.22f, 0.4f, 0.1f, 0);
                break;
            case Cue.TOLL: // 熔钟：一记沉钟；a > 0 是哑了的那一声闷响
                if (a > 0) {
                    voice(thud, 0.5f, 0.80f, 0, 0.3f, 0);
                    voice(crack, 0.5f, 0.45f, 0, 0.3f, 0);
                    note(bells, 37, 0.22f, 0, 0.3f, 0);
                    break;
                }
                note(bells, 38, 0.66f, -0.1f, 0.7f, 0);
                note(bells, 45, 0.40f, 0.12f, 0.7f, 0.012f);
                note(bells, 53, 0.18f, 0, 0.6f, 0.02f);
                voice(boom, 1.15f, 0.50f, 0, 0.35f, 0);
                break;
            case Cue.BEAM:
                voice(boom, 1.5f, 0.55f, 0.1f, 0.3f, 0);
                tone(saw, 220, 38, 0.30f, 0.30f, 0, 0.3f);
                voice(slash, 0.5f, 0.35f, 0, 0.3f, 0);
                break;
            case Cue.SHOCK:
                voice(boom, a > 0 ? 1.8f : 1.25f, a > 0 ? 0.34f : 0.62f, 0.2f, 0.25f, 0);
                voice(crack, 0.8f, 0.25f, 0.2f, 0.2f, 0);
                break;
            case Cue.HURT:
                voice(thud, 0.6f, 0.75f, 0, 0.25f, 0);
                voice(glassy, 0.8f, 0.25f, 0, 0.3f, 0);
                tone(saw, 220, 41, 0.25f, 0.22f, -0.2f, 0.3f);
                tone(saw, 220, 42, 0.25f, 0.18f, 0.2f, 0.3f);
                break;
            case Cue.FALL:
                voice(whoosh, 0.5f, 0.5f, 0, 0.4f, 0);
                tone(saw, 220, 38, 0.35f, 0.2f, 0, 0.4f);
                break;
            case Cue.DEATH:
                voice(boom, 0.8f, 0.8f, 0, 0.5f, 0);
                for (int i = 0; i < 6; i++) note(keys, HOME[place] + 12 - new int[]{0, 2, 5, 7, 9, 12}[i], 0.40f * (1 - i * 0.08f), 0, 0.6f, 0.10f + i * 0.17f);
                break;
            case Cue.SPRING:
                voice(thud, 1.9f, 0.30f, 0, 0.1f, 0);
                note(plucks, chordNote(bar, 4), 0.34f, 0, 0.3f, 0);
                note(plucks, chordNote(bar, 6), 0.30f, 0, 0.3f, 0.05f);
                note(plucks, chordNote(bar, 8), 0.26f, 0, 0.3f, 0.10f);
                break;
            case Cue.GUST:
                voice(whoosh, 0.5f, 0.42f, -0.2f, 0.3f, 0);
                voice(swell, 1.6f, 0.16f, 0.2f, 0.3f, 0);
                break;
            case Cue.RAIL:
                voice(glassy, 1.6f, 0.18f, 0, 0.3f, 0);
                for (int i = 0; i < 3; i++) note(bells, chordNote(bar, 5 + i), 0.18f, 0.2f, 0.4f, i * 0.045f);
                break;
            case Cue.GRAZE:
                note(bells, chordNote(bar, 8), 0.24f, 0.1f, 0.6f, 0);
                voice(whoosh, 2.1f, 0.26f, 0.2f, 0.3f, 0);
                break;
            case Cue.SHELL:
                if (a > 0) voice(glassy, 1.15f, 0.5f, 0, 0.4f, 0);
                note(bells, chordNote(bar, 6), 0.3f, 0, 0.6f, 0);
                note(bells, chordNote(bar, 8), 0.26f, 0, 0.6f, 0.06f);
                break;
            case Cue.SMASH:
                voice(crack, rng.range(0.8f, 1.2f), 0.30f, 0.1f, 0.15f, 0);
                voice(thud, rng.range(1.1f, 1.5f), 0.36f, 0, 0.12f, 0);
                break;
            case Cue.BOSS:
                voice(boom, 0.7f, 0.95f, 0, 0.5f, 0);
                voice(swell, 0.8f, 0.42f, 0, 0.5f, 0);
                voice(growl, a == 5 ? 1.2f : a == 6 ? 0.7f : a == 7 ? 1.34f : a == 8 ? 0.58f : a == 9 ? 1.08f : 0.85f + 0.12f * a, 0.5f, 0.3f, 0.5f, 0.9f);
                break;
            case Cue.ROAR: // a 是首领号加一；后三位各有各的嗓门：偶师尖、空船沉、书吏哑
                voice(growl, a == 0 ? 1.7f : a == 6 ? 1.36f : a == 7 ? 0.68f : a == 8 ? 1.5f : a == 9 ? 0.56f : a == 10 ? 1.12f : 0.85f + 0.16f * a, a == 0 ? 0.38f : 0.75f, 0.25f, 0.45f, 0);
                if (a > 0) voice(boom, 1, 0.6f, 0, 0.4f, 0);
                break;
            case Cue.PHASE:
                voice(growl, 1.25f, 0.7f, 0.2f, 0.5f, 0);
                voice(boom, 1.2f, 0.7f, 0, 0.4f, 0);
                voice(glassy, 0.6f, 0.3f, 0, 0.5f, 0);
                break;
            case Cue.SLAIN:
                voice(boom, 0.65f, 1, 0, 0.6f, 0);
                voice(glassy, 0.6f, 0.6f, 0, 0.6f, 0);
                for (int i = 0; i < 9; i++) note(keys, chordNote(0, i), 0.40f, -0.5f + i * 0.12f, 0.5f, 0.25f + i * 0.07f);
                for (int i = 0; i < 4; i++) note(bells, chordNote(0, 8 + i), 0.3f, 0, 0.6f, 0.95f + i * 0.08f);
                break;
            case Cue.RITE:
                voice(swell, 0.62f, 0.6f, 0, 0.6f, 0);
                voice(boom, 0.6f, 0.7f, 0, 0.6f, 0);
                for (int i = 0; i < 8; i++) note(bells, HOME[place] + 12 + new int[]{0, 3, 7, 12, 15, 19, 24, 27}[i], 0.28f, -0.6f + i * 0.17f, 0.8f, 0.35f + i * 0.14f);
                break;
            case Cue.STAR:
                if (a > 0) voice(slash, rng.range(0.9f, 1.5f), 0.22f, rng.range(-0.2f, 0.5f), 0.3f, 0);
                else voice(whoosh, 0.6f, 0.7f, 0, 0.5f, 0);
                voice(crack, rng.range(0.9f, 1.6f), 0.2f, 0.2f, 0.3f, 0);
                break;
            case Cue.START:
                voice(swell, 1.6f, 0.3f, 0, 0.4f, 0);
                for (int i = 0; i < 5; i++) note(keys, chordNote(0, 2 + i), 0.34f, -0.3f + i * 0.15f, 0.5f, i * 0.06f);
                break;
            case Cue.HEART:
                note(keys, chordNote(bar, 5), 0.4f, 0, 0.5f, 0);
                note(keys, chordNote(bar, 6), 0.4f, 0, 0.5f, 0.08f);
                note(bells, chordNote(bar, 8), 0.34f, 0, 0.6f, 0.16f);
                break;
            case Cue.FREEZE:
                if (a == 0) {
                    voice(boom, 1.3f, 0.7f, 0, 0.6f, 0);
                    voice(glassy, 0.45f, 0.5f, 0, 0.7f, 0);
                    voice(swell, 2.6f, 0.3f, 0, 0.5f, 0);
                } else voice(glassy, 1.3f, 0.35f, 0, 0.5f, 0);
                break;
            case Cue.RIFT:
                voice(boom, 1.1f, 0.8f, 0, 0.35f, 0);
                for (int i = 0; i < 9; i++) voice(i % 2 == 0 ? crack : glassy, 0.7f + 0.1f * i, 0.22f, -0.3f + i * 0.1f, 0.25f, i * 0.06f);
                break;
            case Cue.RIDE:
                voice(boom, 1, 0.7f, 0, 0.5f, 0);
                voice(swell, 1.5f, 0.40f, 0, 0.5f, 0);
                for (int i = 0; i < 7; i++) note(keys, chordNote(bar, 2 + i), 0.34f, -0.4f + i * 0.13f, 0.5f, 0.12f + i * 0.05f);
                break;
            case Cue.ALIGHT:
                voice(whoosh, 0.8f, 0.4f, 0, 0.3f, 0);
                note(keys, chordNote(bar, 6), 0.3f, 0, 0.5f, 0);
                note(keys, chordNote(bar, 4), 0.3f, 0, 0.5f, 0.09f);
                break;
            case Cue.WHOOSH:
                voice(whoosh, a > 0 ? 0.55f : 0.95f, a > 0 ? 0.55f : 0.34f, a > 0 ? 0 : 0.3f, 0.3f, 0);
                break;
            case Cue.TRAVEL:
                voice(swell, 0.8f, 0.28f, 0, 0.6f, 0);
                for (int i = 0; i < 4; i++) note(bells, HOME[a % HOME.length] + CHORD[a % HOME.length][0][i] + 12, 0.22f, -0.3f + i * 0.2f, 0.7f, 0.9f + i * 0.14f);
                break;
            case Cue.CINE: // 躲过一招：心口咚的一下，气流倒灌
                voice(boom, 1.7f, 0.42f, 0, 0.5f, 0);
                voice(swell, 2.4f, 0.22f, 0, 0.6f, 0);
                note(bells, chordNote(bar, 9), 0.16f, 0.3f, 0.8f, 0.06f);
                break;
            case Cue.COUNTER: // 返照：两刀一前一后，余音一串
                voice(slash, 0.8f, 0.55f, -0.3f, 0.35f, 0);
                voice(slash, 1.15f, 0.55f, 0.35f, 0.35f, 0.09f);
                voice(boom, 1.4f, 0.55f, 0, 0.4f, 0.16f);
                for (int i = 0; i < 4; i++) note(bells, chordNote(bar, 6 + i), 0.22f, -0.3f + i * 0.2f, 0.7f, 0.2f + i * 0.05f);
                break;
            case Cue.VOID: // 归墟：先往里吸（倒着涨的风），最后闷闷一炸
                if (a == 0) {
                    voice(swell, 0.7f, 0.5f, 0, 0.5f, 0);
                    voice(growl, 1.9f, 0.22f, 0, 0.6f, 0);
                } else {
                    voice(boom, 0.75f, 0.85f, 0, 0.6f, 0);
                    voice(glassy, 0.55f, 0.35f, 0, 0.7f, 0);
                }
                break;
            case Cue.BOW: // 落月弓：拉弦，松手
                if (a == 0) {
                    voice(swell, 2.2f, 0.34f, 0, 0.4f, 0);
                    for (int i = 0; i < 3; i++) note(plucks, chordNote(bar, 3 + i * 2), 0.18f, -0.2f + 0.2f * i, 0.4f, i * 0.09f);
                } else {
                    voice(slash, 0.55f, 0.6f, 0.2f, 0.45f, 0);
                    voice(boom, 1.3f, 0.5f, 0, 0.45f, 0);
                    note(bells, chordNote(bar, 10), 0.34f, 0.2f, 0.8f, 0);
                    note(bells, chordNote(bar, 12), 0.26f, 0.3f, 0.8f, 0.08f);
                }
                break;
            case Cue.BLOOM: // 繁花：一层层铃音开出去
                for (int i = 0; i < 9; i++) note(bells, chordNote(bar, 3 + i), 0.18f, -0.6f + i * 0.15f, 0.8f, i * 0.045f);
                voice(swell, 1.9f, 0.18f, 0, 0.6f, 0);
                break;
            case Cue.FIREFLY:
                for (int i = 0; i < 5; i++) note(plucks, chordNote(bar, 8 + (i * 3) % 7), 0.16f, rng.range(-0.6f, 0.6f), 0.7f, i * 0.07f);
                break;
            case Cue.MIRROR: // 镜天：天地一翻
                voice(glassy, 0.5f, 0.4f, 0, 0.8f, 0);
                voice(swell, 1.1f, 0.35f, 0, 0.6f, 0);
                for (int i = 0; i < 6; i++) note(bells, chordNote(bar, 11 - i), 0.22f, 0.4f - i * 0.15f, 0.8f, i * 0.06f);
                break;
            case Cue.COMET:
                voice(whoosh, 0.45f, 0.6f, 0, 0.5f, 0);
                voice(boom, 1.2f, 0.45f, 0, 0.4f, 0);
                break;
            case Cue.UI:
                note(plucks, a > 0 ? 79 : 72, 0.30f, 0, 0.35f, 0);
                note(plucks, a > 0 ? 86 : 76, 0.20f, 0, 0.35f, 0.05f);
                break;
            case Cue.WIN:
                voice(boom, 0.9f, 0.6f, 0, 0.6f, 0);
                for (int i = 0; i < 8; i++) note(keys, HOME[place] + new int[]{0, 4, 7, 12, 16, 19, 24, 28}[i], 0.30f, -0.5f + i * 0.14f, 0.7f, i * 0.09f);
                for (int i = 0; i < 4; i++) note(bells, HOME[place] + 24 + new int[]{0, 7, 12, 16}[i], 0.24f, 0, 0.8f, 0.75f + i * 0.12f);
                break;
            case Cue.WARD: // 死气：a=0 翻起来（一声倒吸），a=1 挡下一下（闷响带碎裂）
                if (a == 0) {
                    voice(swell, 2.4f, 0.55f, 0, 0.5f, 0);
                    voice(growl, 1.5f, 0.30f, 0, 0.4f, 0);
                    note(bells, 50, 0.16f, -0.2f, 0.7f, 0.02f);
                    note(bells, 51, 0.14f, 0.2f, 0.7f, 0.02f);
                } else {
                    voice(boom, 1.25f, 0.66f, 0, 0.4f, 0);
                    voice(glassy, 0.62f, 0.45f, 0.1f, 0.5f, 0);
                    voice(slash, 0.45f, 0.35f, -0.1f, 0.4f, 0);
                    note(bells, 62, 0.20f, 0, 0.8f, 0.05f);
                }
                break;
            case Cue.DART: // 四样飞行道具出手各一种声
                if (a == 0) {
                    voice(slash, 1.35f, 0.22f, 0.1f, 0.1f, 0);
                    note(plucks, chordNote(bar, 5), 0.22f, 0.1f, 0.3f, 0);
                } else if (a == 1) {
                    voice(whoosh, 1.9f, 0.28f, 0.1f, 0.1f, 0);
                    voice(shaker, 1.4f, 0.22f, 0.1f, 0.2f, 0);
                } else if (a == 2) {
                    voice(slash, 2.1f, 0.18f, 0.1f, 0.3f, 0);
                    note(bells, chordNote(bar, 11), 0.14f, 0.2f, 0.6f, 0);
                } else {
                    voice(crack, 2.4f, 0.26f, 0.1f, 0.2f, 0);
                    voice(slash, 1.6f, 0.26f, 0, 0.2f, 0);
                }
                break;
            case Cue.BURST: // 爆开：a=0 焚符，a=1 裂棱，a=2 跳星落地
                if (a == 0) {
                    voice(boom, 1.7f, 0.46f, 0.2f, 0.3f, 0);
                    voice(crack, 1.1f, 0.24f, 0.2f, 0.3f, 0);
                } else if (a == 1) {
                    voice(glassy, 1.5f, 0.30f, 0.2f, 0.4f, 0);
                    note(bells, chordNote(bar, 10), 0.14f, 0.3f, 0.6f, 0.01f);
                    note(bells, chordNote(bar, 12), 0.12f, -0.1f, 0.6f, 0.05f);
                } else {
                    voice(thud, 2.3f, 0.24f, 0.2f, 0.1f, 0);
                    note(plucks, chordNote(bar, 7), 0.18f, 0.2f, 0.4f, 0);
                }
                break;
            case Cue.ZAP:
                voice(crack, 1.8f, 0.34f, rng.range(-0.3f, 0.3f), 0.3f, 0);
                tone(saw, 220, 74, 0.10f, 0.12f, 0.3f, 0.3f);
                break;
            case Cue.TIDE:
                voice(whoosh, 0.34f, 0.70f, -0.4f, 0.5f, 0);
                voice(whoosh, 0.55f, 0.55f, 0.3f, 0.5f, 0.14f);
                voice(boom, 0.7f, 0.55f, 0, 0.5f, 0.05f);
                voice(shaker, 0.45f, 0.40f, 0.2f, 0.6f, 0.22f);
                break;
            case Cue.SEAL: // a=0 落下来的风声，a=1 盖下去
                if (a == 0) {
                    voice(whoosh, 0.4f, 0.5f, 0, 0.4f, 0);
                    voice(swell, 1.4f, 0.3f, 0, 0.4f, 0);
                } else {
                    voice(boom, 0.62f, 0.90f, 0, 0.5f, 0);
                    voice(thud, 0.45f, 0.75f, 0, 0.3f, 0);
                    voice(crack, 0.5f, 0.40f, 0, 0.4f, 0.02f);
                    note(bells, 43, 0.34f, 0, 0.7f, 0.03f);
                }
                break;
            case Cue.DISC: // a=0 镜出来，a=1 照回去一下
                if (a == 0) {
                    voice(glassy, 0.75f, 0.30f, 0, 0.7f, 0);
                    for (int i = 0; i < 3; i++) note(bells, chordNote(bar, 7 + 2 * i), 0.20f, -0.2f + 0.2f * i, 0.8f, i * 0.07f);
                } else {
                    voice(rim, 2.4f, 0.30f, 0.3f, 0.3f, 0);
                    note(bells, chordNote(bar, 12), 0.20f, 0.3f, 0.7f, 0);
                }
                break;
            case Cue.SWING:
                voice(whoosh, 1.1f, 0.30f, -0.2f, 0.2f, 0);
                note(plucks, chordNote(bar, 6), 0.26f, 0, 0.4f, 0);
                note(plucks, chordNote(bar, 9), 0.18f, 0, 0.4f, 0.09f);
                break;
            default:
                break;
        }
    }

    // ---------------------------------------------------------------- 混音

    private final float[][] comb = {new float[1687], new float[1601], new float[2053], new float[2251]};
    private final float[][] pass = {new float[389], new float[307]};
    private final int[] combAt = new int[4], passAt = new int[2];
    private final float[] damp = new float[4];
    private final float[] padRate = {0.5f, 0.75f, 1}, padWant = {0.5f, 0.75f, 1};
    private final double[] padPos = new double[3];
    private float loud = 1, press = 1, lpL, lpR;

    private float loop(float[] s, double p) {
        int k = (int) p;
        float f = (float) (p - k);
        return s[k] + (s[k + 1 == s.length ? 0 : k + 1] - s[k]) * f;
    }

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
        boolean still = wantStill;
        double pace = RATE * 60.0 / (fighting ? 138 : PACE[place] * (1 + 0.12f * Math.min(1.2f, wantHeat))) / 4 * (still ? 2.2 : 1);
        float aim = wantPlay < 0 ? 0 : wantPlay == 0 ? 0.8f : 1, volume = mute ? 0 : low ? 0.25f : 1;
        for (int i = 0; i < frames; i++) {
            if (--beatAt <= 0) {
                beatAt += pace;
                beat();
            }
            calm += (aim - calm) * 0.00003f;
            dull += ((still ? 0.035f : 1) - dull) * 0.0004f;
            float ml = 0, mr = 0, l = 0, r = 0, send = 0;
            for (int v = 0; v < VOICES; v++) {
                float[] s = wave[v];
                if (s == null) continue;
                if (delay[v] > 0) {
                    delay[v]--;
                    continue;
                }
                double p = pos[v];
                float x, e = 1;
                if (hold[v] != 0) { // 一直响的那种
                    if (hold[v] > 1) {
                        hold[v]--;
                        env[v] += (1 - env[v]) * 0.012f;
                    } else {
                        env[v] *= 0.9990f;
                        if (env[v] < 0.002f) {
                            wave[v] = null;
                            continue;
                        }
                    }
                    if (p >= s.length) p -= s.length;
                    x = loop(s, p);
                    e = env[v];
                } else {
                    int k = (int) p;
                    if (k + 1 >= s.length) {
                        wave[v] = null;
                        continue;
                    }
                    x = s[k] + (s[k + 1] - s[k]) * (float) (p - k);
                }
                x *= e;
                if (music[v]) {
                    ml += x * volL[v];
                    mr += x * volR[v];
                } else {
                    l += x * volL[v];
                    r += x * volR[v];
                }
                send += x * (volL[v] + volR[v]) * 0.5f * wet[v];
                pos[v] = p + rate[v];
            }
            padVol += ((fighting ? 0.040f : 0.055f) * calm - padVol) * 0.00004f;
            if (padVol > 0.0005f) {
                float x = 0;
                for (int k = 0; k < 3; k++) {
                    padRate[k] += (padWant[k] - padRate[k]) * 0.0006f;
                    padPos[k] += padRate[k];
                    if (padPos[k] >= saw.length) padPos[k] -= saw.length;
                    x += loop(saw, padPos[k]);
                }
                ml += x * padVol;
                mr += x * padVol;
                send += x * padVol * 0.6f;
            }
            lpL += (ml - lpL) * dull; // 时停：乐声像隔着一层水
            lpR += (mr - lpR) * dull;
            l += lpL;
            r += lpR;
            float tail = 0;
            for (int c = 0; c < 4; c++) {
                float[] b = comb[c];
                float y = b[combAt[c]];
                damp[c] += (y - damp[c]) * 0.50f;
                b[combAt[c]] = send + damp[c] * 0.82f;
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
            l += tail;
            r += tail * 0.92f;
            loud += (volume - loud) * 0.0005f;
            l *= loud * 0.95f;
            r *= loud * 0.95f;
            float peak = Math.max(Math.abs(l), Math.abs(r)); // 压一压，别爆
            press = peak * press > 0.92f ? 0.92f / peak : press + (1 - press) * 0.00006f;
            out[i * 2] = l * press;
            out[i * 2 + 1] = r * press;
        }
    }
}
