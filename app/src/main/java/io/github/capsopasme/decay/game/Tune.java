package io.github.capsopasme.decay.game;

/**
 * 声音，全部现场合成，不带一个音频文件。每处天地各有一套和声和琴音，跑得越久鼓点越满；
 * 头目来了换成急促的低音，骑上坐骑多一条旋律。捡光屑弹的是当下和弦里的音，所以怎么捡都不跑调。
 * 纯 Java：{@link #render} 由外头的音频线程来要数据，{@link #play} 随便哪个线程都能叫。
 */
public final class Tune {
    /** 血海祖庭的曲子、收场时的余音：不是天地，单独两份谱 */
    static final int ALTAR = Biome.COUNT, ASHES = Biome.COUNT + 1;
    /** 32kHz (Nyquist 16kHz > 全部乐器最高泛音 15kHz)：无听感损失，CPU 与内存直降 33% */
    public static final int RATE = 32000;
    private static final float RATE_SCALE = 48000f / RATE;

    // ---------------------------------------------------------------- 外头递进来的

    private static final int QUEUE = 64;
    private final int[] what = new int[QUEUE], arg = new int[QUEUE];
    private volatile int tail;
    private int headAt;
    private volatile boolean mute, low;
    private volatile float masterGain = 1.0f;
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

    public void setGain(float g) {
        masterGain = M.clamp(g, 0f, 1f);
        mute = masterGain <= 0.001f;
    }

    void mute(boolean on) {
        mute = on;
        if (!on && masterGain <= 0.001f) masterGain = 1.0f;
    }

    public boolean muted() {
        return mute;
    }

    /** 静音且淡出完毕时可进入零消耗休眠 */
    public boolean silent() {
        return mute && loud < 0.0005f;
    }

    /** 静音休眠期间清空队列，保持状态同步 */
    public void advanceSilent(int frames) {
        if (headAt != tail) {
            synchronized (what) {
                headAt = tail;
            }
        }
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
    /** 鬼域专用：八音盒、远处的唢呐、没有字的哼唱、小锣、贴着耳朵的一口气 */
    private float[] tine, tineHigh, shawm, hum, gong, breath;
    /** 血海祖庭专用：琵琶、堂鼓、大钹 */
    private float[][] pipa;
    private float[] hall, cymbal;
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
        tine = tine(hz(72));
        tineHigh = tine(hz(84));
        shawm = loop(440, 20, new float[]{1180, 2750, 4100}, new float[]{420, 620, 700}, new float[]{1, 0.75f, 0.25f}, 0.10f, 0);
        hum = loop(330, 11, new float[]{420, 900, 2750}, new float[]{190, 230, 420}, new float[]{1, 0.34f, 0.06f}, 0.02f, 0.5f);
        gong = gong();
        breath = breath();
        pipa = new float[KEYS][];
        for (int i = 0; i < KEYS; i++) pipa[i] = pipa(hz(KEY_LOW + i * KEY_STEP));
        hall = drum(0.95f, 132, 61, 15, 4.6f, 0.34f);
        cymbal = cymbal();
        built = true;
    }

    /** 琵琶：拨一下弦，短短一段噪声在弦上来回跑，每过一趟就钝一点 */
    private float[] pipa(float f) {
        int n = (int) (RATE * 1.25f);
        float[] out = new float[n];
        float len = RATE / f - 0.5f;
        int whole = (int) len;
        float part = len - whole, lp = 0;
        float[] line = new float[whole + 2];
        for (int i = 0; i < line.length; i++) {
            lp += (rng.range(-1, 1) - lp) * 0.62f;
            line[i] = lp;
        }
        int at = 0, size = line.length;
        float last = 0, keep = (float) Math.pow(0.004, 1 / (f * (f > 300 ? 0.95 : 1.5)));
        for (int i = 0; i < n; i++) {
            float a = line[(at + 1) % size], b = line[at], x = b * part + a * (1 - part), y = (0.56f * x + 0.44f * last) * keep;
            last = x;
            out[i] = x;
            line[at] = y;
            at = (at + 1) % size;
        }
        for (int i = 0; i < n; i++) { // 指甲刮弦的那一下，和琴腹的一点嗡
            float t = i / (float) RATE;
            out[i] = (out[i] + 0.35f * rng.range(-1, 1) * (float) Math.exp(-420 * t) + 0.10f * (float) (Math.sin(2 * Math.PI * 290 * t) * Math.exp(-22 * t))) * Math.min(1, i / 10f);
        }
        return level(out, 0.85f);
    }

    /** 大钹：一把不成倍数的金属分音，掺着沙沙的高频 */
    private float[] cymbal() {
        int n = (int) (RATE * 1.6f);
        float[] out = new float[n];
        for (int k = 0; k < 22; k++) {
            float f = 420 + 7200 * (float) Math.pow(rng.next(), 1.3), d = 2.2f + 5.5f * rng.next(), g = rng.range(0.3f, 1);
            double p = rng.next() * 6, w = 2 * Math.PI * f / RATE;
            for (int i = 0; i < n; i++, p += w) out[i] += g * (float) (Math.sin(p) * Math.exp(-d * i / RATE));
        }
        float lp = 0;
        for (int i = 0; i < n; i++) {
            float v = rng.range(-1, 1), t = i / (float) RATE;
            lp += (v - lp) * 0.3f;
            out[i] = (out[i] * 0.5f + (v - lp) * 5 * (float) Math.exp(-3.4 * t)) * Math.min(1, i / 24f);
        }
        return level(out, 0.7f);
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

    /** 八音盒的一根齿：拨的那一下有金属的脆，余音细细的 */
    private float[] tine(float f) {
        int n = (int) (RATE * 1.9f);
        float[] out = new float[n], r = {1, 2.002f, 3.01f, 6.27f, 9.1f}, g = {1, 0.22f, 0.10f, 0.30f, 0.14f}, d = {2.6f, 4.2f, 7, 13, 30};
        for (int k = 0; k < r.length; k++) {
            if (f * r[k] > 15000) break;
            double p = 0, w = 2 * Math.PI * f * r[k] / RATE;
            for (int i = 0; i < n; i++, p += w) out[i] += g[k] * (float) (Math.sin(p) * Math.exp(-d[k] * i / RATE));
        }
        float lp = 0;
        for (int i = 0; i < n; i++) {
            lp += (rng.range(-1, 1) - lp) * 0.5f;
            out[i] = (out[i] + lp * 0.30f * (float) Math.exp(-260f * i / RATE)) * Math.min(1, i / 26f);
        }
        return level(out, 0.85f);
    }

    /** 一秒一圈能接上的长音：各次谐波照几个共振峰给高低；air 是掺进去的气声 */
    private float[] loop(int f, int most, float[] at, float[] wide, float[] tall, float floor, float air) {
        float[] out = new float[RATE];
        for (int k = 1; k <= most; k++) {
            float q = f * k, g = floor;
            if (q > 14000) break;
            for (int j = 0; j < at.length; j++) g += tall[j] * (float) Math.exp(-((q - at[j]) / wide[j]) * ((q - at[j]) / wide[j]));
            g /= (float) Math.pow(k, 0.35);
            double a = rng.next() * 6, b = rng.next() * 6;
            for (int i = 0; i < RATE; i++) out[i] += g * (float) (Math.sin(2 * Math.PI * q * i / RATE + a) + 0.45 * Math.sin(2 * Math.PI * (q + 1 + k / 4) * i / RATE + b));
        }
        for (int m = 0; m < (air > 0 ? 90 : 0); m++) { // 气声：一把零散的整数频率，首尾照样接得上
            int q = (int) rng.range(500, 4200);
            float g = 0.02f;
            for (int j = 0; j < at.length; j++) g += tall[j] * (float) Math.exp(-((q - at[j]) / (wide[j] * 1.6f)) * ((q - at[j]) / (wide[j] * 1.6f)));
            double a = rng.next() * 6;
            for (int i = 0; i < RATE; i++) out[i] += air * 0.16f * g * (float) Math.sin(2 * Math.PI * q * i / RATE + a);
        }
        float m = 1e-6f;
        for (float v : out) m = Math.max(m, Math.abs(v));
        for (int i = 0; i < RATE; i++) out[i] *= 0.7f / m;
        return out;
    }

    /** 小锣：敲下去音高往上一翘 */
    private float[] gong() {
        int n = (int) (RATE * 1.5f);
        float[] out = new float[n], r = {1, 1.51f, 2.04f, 2.72f, 3.63f, 4.41f, 5.7f}, g = {1, 0.7f, 0.55f, 0.5f, 0.35f, 0.25f, 0.18f}, d = {3.0f, 3.6f, 4.4f, 5.5f, 7, 9, 13};
        for (int k = 0; k < r.length; k++) {
            double p = 0;
            for (int i = 0; i < n; i++) {
                float t = i / (float) RATE, f = 500 * r[k] * (0.90f + 0.15f * (float) (1 - Math.exp(-7 * t)));
                p += 2 * Math.PI * f / RATE;
                out[i] += g[k] * (float) (Math.sin(p) * Math.exp(-d[k] * t)) * Math.min(1, i / 40f);
            }
        }
        return level(out, 0.7f);
    }

    /** 一口气，像有人在耳朵边上吐出来 */
    private float[] breath() {
        int n = (int) (RATE * 1.3f);
        float[] out = new float[n];
        float[] f = {620, 1250, 2900}, g = {1, 0.8f, 0.5f};
        for (int b = 0; b < 3; b++) {
            float lo = 0, band = 0;
            for (int i = 0; i < n; i++) {
                float u = i / (float) n, k = 2 * (float) Math.sin(Math.PI * f[b] * (1.12f - 0.30f * u) / RATE), hi = rng.range(-1, 1) - lo - 0.28f * band;
                band += k * hi;
                lo += k * band;
                out[i] += g[b] * band * M.smooth(0, 0.22f, u) * (float) Math.pow(1 - u, 1.6);
            }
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
    /** 滑音：要滑到的快慢、每一小块走几成（0 不滑）；颤音的深浅、走到哪儿了 */
    private final float[] goal = new float[VOICES], slide = new float[VOICES], quiver = new float[VOICES], phase = new float[VOICES];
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
        slide[v] = quiver[v] = 0;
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

    /** 滑着进来、带着颤的长音：from 是从差几个半音的地方滑上来 */
    private void bent(float[] loop, float base, float midi, float from, float speed, float shiver, float seconds, float vol, float pan, float send) {
        int v = voice(loop, hz(midi + from) / base, vol, pan, send, 0);
        hold[v] = seconds * RATE;
        env[v] = 0;
        goal[v] = hz(midi) / base;
        slide[v] = speed;
        quiver[v] = shiver;
        phase[v] = 0;
    }

    /** 八音盒上的一个音 */
    private void box(float midi, float vol, float pan, float send, float later) {
        boolean up = midi >= 78;
        voice(up ? tineHigh : tine, (float) Math.pow(2, (midi - (up ? 84 : 72)) / 12), vol, pan, send, later);
    }

    // ---------------------------------------------------------------- 谱子

    /** 每处天地：主音、快慢、四小节的和弦（根音和三个和弦音，相对主音的半音数）、旋律（相对主音，-99 不响） */
    private static final int[] HOME = {62, 58, 66, 64, 67, 57, 55, 53, 60, 65, 62, 57, 59, 62, 62};
    private static final float[] PACE = {118, 104, 112, 108, 114, 110, 100, 116, 92, 122, 102, 96, 90, 128, 74};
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
            {{0, 7, 12, 15}, {-2, 5, 10, 14}, {-5, 2, 7, 10}, {-4, 3, 8, 12}},
            {{0, 7, 12, 13}, {-4, 5, 8, 13}, {1, 5, 8, 17}, {-5, 1, 7, 12}},
            {{0, 7, 12, 15}, {-4, 3, 8, 12}, {-7, 5, 8, 12}, {-5, 2, 7, 11}},
            {{0, 7, 12, 16}, {-3, 4, 9, 12}, {-7, 5, 9, 12}, {-5, 2, 7, 14}}};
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
                    19, -99, -99, 22, 24, -99, -99, -99, 22, -99, 19, -99, 17, -99, -99, -99, 15, -99, 17, -99, 15, -99, 12, -99, 10, -99, -99, 12, -99, -99, -99, -99},
            // 鬼域：另有一份谱子（见 wake），这里只在骑着坐骑时用
            {19, -99, -99, 20, -99, -99, 19, -99, -99, -99, 17, -99, -99, -99, 13, -99, 12, -99, -99, -99, -99, -99, 13, -99, 17, -99, -99, -99, 12, -99, -99, -99,
                    19, -99, -99, 20, -99, -99, 24, -99, -99, -99, 20, -99, -99, -99, 19, -99, 17, -99, -99, -99, -99, -99, -99, -99, 13, -99, -99, -99, 12, -99, -99, -99},
            // 血海祖庭：另有一份谱子（见 feud）
            {12, -99, -99, -99, -99, -99, 10, -99, 12, -99, -99, -99, 15, -99, -99, -99, 17, -99, -99, -99, -99, -99, -99, -99, 15, -99, 12, -99, 10, -99, -99, -99,
                    8, -99, -99, -99, -99, -99, 10, -99, 12, -99, -99, -99, -99, -99, -99, -99, 10, -99, -99, -99, 5, -99, -99, -99, 7, -99, -99, -99, -99, -99, -99, -99},
            // 尘归于海：同一支曲子，换成了明亮的调，慢慢地弹
            {12, -99, -99, -99, -99, -99, 11, -99, 12, -99, -99, -99, 16, -99, -99, -99, 19, -99, -99, -99, -99, -99, -99, -99, 16, -99, 12, -99, 9, -99, -99, -99,
                    9, -99, -99, -99, -99, -99, 11, -99, 12, -99, -99, -99, -99, -99, -99, -99, 14, -99, -99, -99, 11, -99, -99, -99, 12, -99, -99, -99, -99, -99, -99, -99}};
    /** 鬼域的摇篮曲（八音盒）：一共八小节，第四小节末了那个音总是不对 */
    private static final int[] LULL = {
            19, -99, -99, 20, -99, -99, 19, -99, -99, -99, 17, -99, -99, -99, 13, -99, 12, -99, -99, -99, -99, -99, 13, -99, 17, -99, -99, -99, 12, -99, -99, -99,
            19, -99, -99, 20, -99, -99, 24, -99, -99, -99, 20, -99, -99, -99, 19, -99, 17, -99, -99, -99, -99, -99, -99, -99, 18, -99, -99, -99, -99, -99, -99, -99,
            24, -99, -99, 25, -99, -99, 24, -99, -99, -99, 20, -99, -99, -99, 19, -99, 20, -99, -99, -99, -99, -99, 19, -99, 17, -99, -99, -99, 13, -99, -99, -99,
            12, -99, -99, 13, -99, -99, 17, -99, -99, -99, 13, -99, -99, -99, 8, -99, 12, -99, -99, -99, -99, -99, -99, -99, -99, -99, -99, -99, -99, -99, -99, -99};
    /** 隔着水传过来的唢呐：音、响几个十六分；喜乐的架子，吹成了丧的 */
    private static final int[][] SHAWM = {{0, 12, 6}, {6, 13, 1}, {7, 12, 1}, {8, 17, 8}, {16, 19, 4}, {20, 20, 2}, {22, 19, 2}, {24, 17, 4}, {28, 13, 4}, {32, 12, 12}, {44, 7, 2}, {46, 8, 2}, {48, 12, 13},
            {64, 24, 6}, {70, 25, 1}, {71, 24, 1}, {72, 20, 6}, {78, 19, 2}, {80, 17, 4}, {84, 18, 2}, {86, 17, 2}, {88, 13, 4}, {92, 12, 4}, {96, 13, 6}, {102, 12, 2}, {104, 8, 4}, {108, 7, 4}, {112, 12, 15}};
    /** 没有字的哼唱：一小节一个长音 */
    private static final int[] CROON = {12, 13, 17, 13, 12, 8, 13, 12};
    private static final int[][] FIGURE = {{0, 2, 3, 2, 1, 2, 3, 2}, {0, 1, 2, 3, 2, 1, 2, 1}, {0, 3, 1, 2, 0, 3, 2, 1}, {3, 2, 1, 2, 3, 1, 2, 0}, {0, 2, 1, 3, 2, 3, 1, 2}, {0, 1, 2, 3, 2, 3, 1, 2}, {0, 0, 2, 1, 0, 0, 3, 2}, {0, 0, 1, 2, 0, 0, 3, 2}, {0, 1, 2, 3, 1, 2, 3, 2}, {0, 2, 1, 2, 3, 2, 1, 2}, {0, 2, 3, 1, 3, 2, 3, 1}, {0, 2, 1, 3, 0, 1, 2, 1}, {0, 2, 3, 1, 2, 3, 1, 2}, {0, 1, 2, 3, 1, 2, 3, 2}, {0, 1, 2, 3, 2, 1, 2, 3}};
    /** 血海祖庭的主调（唢呐）：{第几个十六分、音、响几个十六分}，十六小节 */
    private static final int[][] BLOOD = {{0, 12, 6}, {6, 10, 2}, {8, 12, 4}, {12, 15, 4}, {16, 17, 8}, {24, 15, 2}, {26, 12, 2}, {28, 10, 4}, {32, 8, 6}, {38, 10, 2}, {40, 12, 8}, {48, 10, 4}, {52, 5, 4}, {56, 7, 8},
            {64, 12, 6}, {70, 15, 2}, {72, 17, 4}, {76, 19, 4}, {80, 22, 6}, {86, 19, 2}, {88, 17, 8}, {96, 20, 4}, {100, 19, 2}, {102, 17, 2}, {104, 15, 4}, {108, 17, 4}, {112, 19, 11}, {123, 18, 2}, {125, 19, 3},
            {128, 24, 6}, {134, 22, 2}, {136, 24, 4}, {140, 27, 4}, {144, 22, 8}, {152, 19, 4}, {156, 22, 4}, {160, 20, 6}, {166, 22, 2}, {168, 24, 4}, {172, 20, 4}, {176, 22, 4}, {180, 19, 4}, {184, 17, 8},
            {192, 15, 4}, {196, 19, 4}, {200, 22, 6}, {206, 24, 2}, {208, 25, 8}, {216, 24, 4}, {220, 20, 4}, {224, 24, 4}, {228, 22, 2}, {230, 20, 2}, {232, 19, 4}, {236, 17, 4}, {240, 19, 10}, {250, 18, 3}, {253, 19, 3}};
    /** 一小节一个低音 */
    private static final int[] TREAD = {0, 0, -4, -2, 0, 0, -7, -5, 0, -2, -4, -2, 3, 1, -4, -5};
    /** 二阶段的低音：跑起来的十六分 */
    private static final int[] CHARGE = {0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 0, 12, 0, 10, 12, 7};
    /** 琵琶的轮指：第几个十六分弹（相对和弦音的第几个） */
    private static final int[] PICK = {0, -1, 1, 2, -1, 3, 2, -1, 1, -1, 3, 2, -1, 1, 2, 3};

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
        return place == Biome.GLOW || place == Biome.CITY || place == Biome.DUNES || place == Biome.LIBRARY || place == Biome.TOMB || place == Biome.GHOST ? plucks : place == Biome.FROST ? bells : place == Biome.VILLAGE ? reeds : keys;
    }

    private static final int[] BASS_MIRROR = {0, 7, 10}, BASS_DUNES = {0, 3, 6, 8, 11}, BASS_FORGE = {0, 4, 8, 12},
            BASS_DOCK = {0, 6, 8, 14}, BASS_LIB = {0, 8}, BASS_TOMB = {0, 6, 8}, BASS_DEF = {0, 3, 6, 10, 14};
    private static final int[] BATTLE_ARP = {0, 3, 7, 12, 15, 12, 7, 3};
    private static final int[] DEATH_ARP = {0, 2, 5, 7, 9, 12};
    private static final int[] RITE_ARP = {0, 3, 7, 12, 15, 19, 24, 27};
    private static final int[] WIN_ARP1 = {0, 4, 7, 12, 16, 19, 24, 28}, WIN_ARP2 = {0, 7, 12, 16};

    private static int[] bassPattern(int p) {
        switch (p) {
            case Biome.MIRROR:
            case Biome.PALACE:
                return BASS_MIRROR;
            case Biome.DUNES:
                return BASS_DUNES;
            case Biome.FORGE:
                return BASS_FORGE;
            case Biome.DOCK:
                return BASS_DOCK;
            case Biome.LIBRARY:
            case Biome.VILLAGE:
            case Biome.GHOST:
                return BASS_LIB;
            case Biome.TOMB:
                return BASS_TOMB;
            default:
                return BASS_DEF;
        }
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
            if (place == ALTAR) feud(s, bar, v, heat, fighting, idle);
            else if (fighting) {
                battle(s, bar, v);
                if (place == Biome.GHOST && (bar & 1) == 0 && s == 0) voice(gong, 0.8f, 0.10f * v, 0.3f, 0.6f, 0);
            } else if (place == Biome.GHOST) wake(s, bar, v, heat, ride, idle);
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
                    int[] at = bassPattern(place);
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
        for (int k = 0; k < 3; k++) padWant[k] = hz(place == ALTAR ? HOME[ALTAR] - 12 + TREAD[bar & 15] + (k == 0 ? 0 : k == 1 ? 7 : 12) : fighting ? home - 12 + DOOM[bar & 3] + (k == 0 ? 0 : k == 1 ? 7 : 12 + 3) : home + c[k + 1] - 12) / 220f;
        sixteenth++;
        scoring = false;
    }

    /**
     * 鬼域：十六小节一轮。底下是心跳和一条嗡嗡的低音；前八小节八音盒哼摇篮曲，后八小节对岸吹起唢呐，
     * 当中有没有字的哼唱；四小节打一回更。跑得越久，纸灰声、堂鼓越密，八音盒也越走越不准。
     */
    private void wake(int s, int bar, float v, float heat, boolean ride, boolean idle) {
        v *= 0.80f;
        int home = HOME[place], turn = bar & 15, at = sixteenth & 255;
        int[] c = CHORD[place][bar & 3];
        float drift = 0.10f * M.sin(sixteenth * 0.05f) - 0.12f * Math.min(1, heat); // 发条慢慢松了
        // 八音盒
        int m = LULL[at & 127];
        if (m > -90 && (turn < 8 || ride || idle)) {
            box(home + m + drift, (ride ? 0.40f : 0.34f) * v, 0.20f, 0.75f, 0);
            box(home + m + 12 + drift * 1.6f, 0.07f * v, -0.35f, 0.9f, 0.02f);
        }
        if (s % 2 == 0 && (turn < 8 || s % 4 == 2)) box(home + c[FIGURE[place][s >> 1]] + 12 - drift, (s % 8 == 0 ? 0.10f : 0.06f) * v, s % 4 == 0 ? -0.55f : 0.55f, 0.6f, 0);
        // 唢呐：远，几乎只剩回声
        if (turn >= 8 && !idle) for (int[] q : SHAWM) if (q[0] == (at & 127)) {
            float long_ = (float) (q[2] * 60 / (PACE[place] * 4)) * 0.94f;
            bent(shawm, 440, home + q[1], q[2] > 2 ? -1.6f : -0.5f, 0.16f, q[2] > 3 ? 0.014f : 0, long_, (0.050f + 0.018f * Math.min(1, heat)) * v, -0.5f, 2.4f);
            if (q[2] > 3) bent(shawm, 440, home + q[1] + 0.22f, -2.1f, 0.10f, 0.018f, long_, 0.026f * v, 0.6f, 2.6f); // 还有一支跟在后头，总差那么一点
        }
        // 哼唱：滑着从一个音到另一个音
        if (s == 0 && (turn >= 4 && turn < 8 || turn >= 12 || ride)) {
            float long_ = 60f / PACE[place] * 4 * 0.98f;
            int q = CROON[bar & 7];
            bent(hum, 330, home + q, (bar & 1) == 0 ? -0.9f : 1.0f, 0.035f, 0.010f, long_, (ride ? 0.15f : 0.11f) * v, 0.35f, 1.3f);
            bent(hum, 330, home + q + ((bar & 3) == 3 ? 6 : 7), 1.2f, 0.03f, 0.013f, long_, 0.060f * v, -0.5f, 1.5f);
        }
        // 低音：一条不肯停的长音，末了往上挪半个音
        if (s == 0) tone(bass, 55, home + c[0] - 24, 60f / PACE[place] * 3.6f, 0.19f * v, 0, 0.15f);
        if (s == 0) note(keys, home + c[0] - 24, 0.22f * v, -0.1f, 0.5f, 0);
        if (s == 14 && (bar & 3) == 3) tone(bass, 55, home + 1 - 24, 0.22f, 0.20f * v, 0, 0.1f);
        // 打更：四小节一回，一慢两快
        if ((bar & 3) == 0 && s == 0 || (bar & 3) == 0 && (s == 8 || s == 11)) voice(rim, 0.62f, 0.40f * v, 0.5f, 0.7f, 0);
        if ((bar & 3) == 2 && s == 8) voice(gong, turn == 10 ? 0.72f : 1, 0.085f * v, -0.45f, 1.1f, 0);
        if (turn == 7 || turn == 15) { // 引魂铃，一串；倒着涨上来的一口气
            if (s < 8) note(bells, home + 31 + (s & 1), 0.055f * v * (1 - s / 9f), 0.6f - 0.1f * s, 0.9f, 0);
            if (s == 8) voice(swell, 1.25f, 0.15f * v, 0, 0.7f, 0);
        }
        if (idle) return;
        // 心跳：咚、咚
        if (s == 0 || s == 3) voice(kick, 0.72f, (s == 0 ? 0.62f : 0.40f) * v, 0, 0.10f, 0);
        if (s == 8 || s == 11 && heat > 0.25f) voice(kick, 0.72f, (s == 8 ? 0.50f : 0.32f) * v, 0, 0.10f, 0);
        if (s == 4 || s == 12) voice(tom, 0.62f, (0.15f + 0.16f * Math.min(1, heat)) * v, -0.2f, 0.45f, 0); // 堂鼓
        if ((s & 1) == 0) voice(shaker, s % 4 == 2 ? 0.55f : 0.75f, (s % 4 == 2 ? 0.11f : 0.05f) * v, s % 8 < 4 ? 0.5f : -0.5f, 0.25f, 0); // 纸
        if (heat > 0.40f || ride) {
            if (s == 6 || s == 14) voice(rim, 1.3f, 0.13f * v, 0.45f, 0.3f, 0);
            if ((s & 1) == 1) voice(hat, 0.7f, 0.045f * v, -0.35f, 0.1f, 0);
        }
        if (heat > 0.75f && (s == 7 || s == 10 || s == 15)) voice(tom, s == 15 ? 0.95f : 0.78f, 0.20f * v, 0.25f, 0.35f, 0);
        if (wantFight == 1 && (s % 4 == 0 || s == 7 || s == 15)) voice(tom, s % 8 == 0 ? 0.55f : 0.8f, 0.28f * v, 0.2f, 0.3f, 0);
        if ((bar & 7) == 7 && s >= 10) voice(tom, 0.6f + 0.06f * (s - 10), (0.10f + 0.03f * (s - 10)) * v, 0, 0.4f, 0);
    }

    /**
     * 血海祖庭：堂鼓、琵琶、唢呐。一阶段他只用一只手，曲子也只走半拍的鼓，琵琶冷冷地点着；
     * 二阶段（heat 满了）鼓点翻倍，低音跑成十六分，唢呐高低两支一起上，底下还有一群人在哼。
     */
    private void feud(int s, int bar, float v, float heat, boolean fight, boolean idle) {
        int turn = bar & 15, home = HOME[ALTAR], root = home + TREAD[turn], at = sixteenth & 255;
        float step = (float) (60 / (fight ? pace() : PACE[ALTAR]) / 4);
        boolean full = heat > 0.9f;
        v *= full ? 0.80f : 0.84f;
        int third = TREAD[turn] == 0 || TREAD[turn] == -5 || TREAD[turn] == -7 ? 15 : 16; // 主、下属、属用小三度，别的用大三度
        if (!fight) { // 还没动手：一记鼓，一条长音，远远一支唢呐
            if (s == 0) {
                voice(hall, 0.72f, 0.55f * v, 0, 0.6f, 0);
                tone(bass, 55, home - 24, step * 15, 0.20f * v, 0, 0.2f);
                bent(hum, 330, home + ((bar & 1) == 0 ? 0 : 1), -0.6f, 0.04f, 0.010f, step * 15.5f, 0.10f * v, 0.3f, 1.4f);
            }
            if (s == 6 || s == 7) voice(hall, 0.9f, 0.16f * v, 0.2f, 0.6f, 0);
            if ((bar & 1) == 1 && s == 8) note(pipa, home + 12, 0.30f * v, -0.3f, 0.6f, 0);
            if ((bar & 1) == 1 && s == 10) note(pipa, home + 13, 0.24f * v, 0.3f, 0.6f, 0);
            return;
        }
        // 唢呐
        for (int[] q : BLOOD) {
            if (q[0] != at) continue;
            if (!full && turn < 4 && (sixteenth >> 8 & 1) == 0) break; // 头四小节让给鼓
            float long_ = q[2] * step * 0.95f;
            bent(shawm, 440, home + q[1], q[2] > 3 ? -1.2f : -0.4f, 0.22f, q[2] > 3 ? 0.012f : 0.004f, long_, (full ? 0.19f : 0.135f) * v, -0.15f, full ? 0.7f : 1.1f);
            if (full && q[2] > 1) bent(shawm, 440, home + q[1] - (turn >= 8 ? 5 : 12), -0.8f, 0.18f, 0.014f, long_, 0.095f * v, 0.45f, 0.9f);
        }
        // 琵琶
        int p = PICK[s];
        if (p >= 0 && (full || (bar & 1) == 1 || s < 6)) {
            int q = root + (p == 0 ? 0 : p == 1 ? 7 : p == 2 ? 12 : third) + (full && turn >= 8 ? 12 : 0);
            note(pipa, q, (s % 4 == 0 ? 0.40f : 0.28f) * (full ? 0.75f : 1) * v, s % 2 == 0 ? -0.45f : 0.45f, 0.28f, 0);
        }
        if ((turn & 3) == 3 && s >= 12) for (int k = 0; k < 2; k++) note(pipa, root + 24 + (s & 1), (0.12f + 0.04f * (s - 12)) * v, 0.1f, 0.35f, k * step * 0.5f); // 句尾一串轮指
        // 低音
        if (full) tone(bass, 55, root - 24 + CHARGE[s], step * 0.85f, 0.32f * v, 0, 0.05f);
        else if (s == 0 || s == 6 || s == 10 || s == 14) tone(bass, 55, root - 24 + (s == 14 ? 7 : 0), step * (s == 0 ? 4.5f : 1.8f), 0.32f * v, 0, 0.06f);
        // 鼓
        if (full) {
            if (s % 4 == 0 || s == 10) voice(kick, 1, (s % 8 == 0 ? 0.56f : 0.42f) * v, 0, 0.05f, 0);
            if (s == 4 || s == 12) voice(snare, 0.92f, 0.27f * v, 0, 0.28f, 0);
            if (s == 0 || s == 3 || s == 6 || s == 8 || s == 11 || s == 14) voice(hall, s == 0 ? 0.78f : s == 14 ? 1.18f : 1, (s == 0 ? 0.50f : 0.26f) * v, s % 4 == 3 ? -0.3f : 0.25f, 0.28f, 0);
            voice(hat, 1, (s % 4 == 2 ? 0.11f : 0.05f) * v, 0.3f, 0.05f, 0);
            if (s == 0) for (int k = 0; k < 2; k++) bent(hum, 330, root + (k == 0 ? 0 : 7), -0.5f, 0.06f, 0.010f, step * 15.5f, 0.10f * v, k == 0 ? -0.5f : 0.5f, 0.9f);
            if (s == 0 || s == 6 || s == 12 && (bar & 1) == 1) for (int k = 0; k < 3; k++) tone(saw, 220, root + (k == 0 ? 0 : k == 1 ? 7 : third), 0.13f, 0.085f * v, k * 0.4f - 0.4f, 0.35f);
        } else {
            if (s == 0 || s == 10) voice(kick, 0.9f, 0.52f * v, 0, 0.08f, 0);
            if (s == 0 || s == 6 || s == 8 || s == 14) voice(hall, s == 0 ? 0.74f : s == 8 ? 0.86f : 1.1f, (s == 0 ? 0.62f : s == 8 ? 0.44f : 0.22f) * v, s == 6 ? -0.3f : s == 14 ? 0.3f : 0, 0.34f, 0);
            if (s == 4 || s == 12) voice(rim, s == 4 ? 0.8f : 0.62f, 0.30f * v, 0.35f, 0.35f, 0);
            if ((s & 1) == 0) voice(shaker, 0.8f, (s % 4 == 2 ? 0.10f : 0.05f) * v, -0.35f, 0.08f, 0);
        }
        if ((turn == 0 || turn == 8) && s == 0) voice(cymbal, 0.9f, 0.20f * v, 0.2f, 0.4f, 0);
        if ((turn & 3) == 0 && s == 0) voice(gong, 0.46f, 0.16f * v, -0.2f, 0.7f, 0);
        if ((turn & 7) == 7 && s >= 8) voice(hall, 0.8f + 0.05f * (s - 8), (0.12f + 0.04f * (s - 8)) * v, 0.5f - 0.12f * (s - 8), 0.3f, 0); // 一串催上去的鼓
        if ((turn & 7) == 7 && s == 8) voice(swell, 1.35f, 0.16f * v, 0, 0.5f, 0);
    }

    /** 打起来的时候一分钟多少拍 */
    private double pace() {
        return place != ALTAR ? 138 : wantHeat > 0.9f ? 150 : 126;
    }

    private void battle(int s, int bar, float v) {
        int home = HOME[place] - 24 + DOOM[bar & 3];
        tone(bass, 55, home + RIFF[s], 0.09f, 0.34f * v, 0, 0.05f);
        if (s % 4 == 0) voice(kick, 1, 0.56f * v, 0, 0.05f, 0);
        if (s == 4 || s == 12) voice(snare, 1, 0.28f * v, 0, 0.25f, 0);
        if ((s & 1) == 0) voice(hat, 1, (s % 4 == 2 ? 0.12f : 0.06f) * v, 0.3f, 0.05f, 0);
        if (s == 3 || s == 6 || s == 11 || s == 14) voice(tom, s == 14 ? 0.8f : 1.1f, 0.24f * v, -0.2f, 0.2f, 0);
        if (s == 0 || s == 6 || s == 12 && (bar & 1) == 1) for (int k = 0; k < 3; k++) tone(saw, 220, home + 24 + (k == 0 ? 0 : k == 1 ? 7 : 15), 0.13f, 0.10f * v, k * 0.4f - 0.4f, 0.35f);
        if ((s & 1) == 0 && (bar & 3) >= 2) note(bank(), home + 36 + BATTLE_ARP[s >> 1], 0.13f * v, s % 4 == 0 ? -0.4f : 0.4f, 0.4f, 0);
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
                for (int i = 0; i < 6; i++) note(keys, HOME[place] + 12 - DEATH_ARP[i], 0.40f * (1 - i * 0.08f), 0, 0.6f, 0.10f + i * 0.17f);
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
                for (int i = 0; i < 8; i++) note(bells, HOME[place] + 12 + RITE_ARP[i], 0.28f, -0.6f + i * 0.17f, 0.8f, 0.35f + i * 0.14f);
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
                for (int i = 0; i < 8; i++) note(keys, HOME[place] + WIN_ARP1[i], 0.30f, -0.5f + i * 0.14f, 0.7f, i * 0.09f);
                for (int i = 0; i < 4; i++) note(bells, HOME[place] + 24 + WIN_ARP2[i], 0.24f, 0, 0.8f, 0.75f + i * 0.12f);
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
            case Cue.SNAP: // 惊晶窜出来：a=0 从地里，a=1 从头顶
                voice(glassy, a > 0 ? 0.95f : 1.35f, 0.34f, 0.3f, 0.3f, 0);
                voice(thud, a > 0 ? 1.1f : 1.7f, 0.34f, 0.3f, 0.12f, 0);
                if (a > 0) voice(whoosh, 1.2f, 0.26f, 0.3f, 0.2f, 0);
                break;
            case Cue.GATE: // 浮隙：a=0 来回挪的那一声，再往后是锁死在哪一层（越高音越高）
                if (a == 0) voice(rim, 1.0f, 0.22f, 0.35f, 0.2f, 0);
                else {
                    voice(thud, 1.25f, 0.36f, 0.3f, 0.2f, 0);
                    voice(rim, 0.55f + 0.22f * a, 0.34f, 0.3f, 0.3f, 0);
                    note(bells, chordNote(bar, 3 + 2 * a), 0.20f, 0.3f, 0.4f, 0);
                }
                break;
            case Cue.SURGE: // 晶浪：a=1 从背后追上来的，声音也从左边来
                voice(whoosh, 0.40f, 0.55f, a > 0 ? -0.8f : 0.6f, 0.4f, 0);
                voice(glassy, 0.6f, 0.26f, a > 0 ? -0.7f : 0.5f, 0.5f, 0.05f);
                voice(boom, 1.1f, 0.38f, a > 0 ? -0.5f : 0.3f, 0.3f, 0);
                if (a > 0) tone(saw, 220, 50, 0.20f, 0.14f, -0.6f, 0.3f);
                break;
            case Cue.CRACK: // 脚下的路要塌
                voice(crack, 0.62f, 0.34f, 0.1f, 0.25f, 0);
                voice(crack, 0.9f, 0.20f, 0.3f, 0.25f, 0.07f);
                voice(boom, 1.5f, 0.30f, 0, 0.25f, 0.03f);
                break;
            case Cue.TIER: // 又上一重：鼓一记，一串往上去的音，越往后串得越长
                voice(boom, 1.05f, 0.62f, 0, 0.5f, 0);
                voice(swell, 1.9f, 0.26f, 0, 0.5f, 0);
                for (int i = 0; i < 4 + Math.min(5, a / 2); i++) note(place == Biome.GHOST ? plucks : keys, chordNote(bar, 2 + i), 0.34f, -0.4f + 0.12f * i, 0.5f, 0.06f + i * 0.055f);
                note(bells, chordNote(bar, 8), 0.22f, 0.2f, 0.7f, 0.34f);
                break;
            case Cue.CHAIN: // 连着过了十关、二十关
                for (int i = 0; i < 3 + Math.min(4, a); i++) note(bells, chordNote(bar, 5 + i + Math.min(3, a)), 0.17f, -0.3f + 0.12f * i, 0.5f, i * 0.045f);
                break;
            case Cue.HUSH: // 回头：乐声一刀切断，只剩一个弹错的音、一口气、两下心跳
                hushLeft = (int) (1.95f * RATE);
                voice(slash, 0.42f, 0.16f, 0, 0.9f, 0);
                box(HOME[Biome.GHOST] + 18.4f, 0.34f, 0.5f, 1.0f, 0.34f);
                voice(breath, 1, 0.34f, -0.95f, 0.25f, 0.62f);
                voice(breath, 0.84f, 0.24f, 0.95f, 0.25f, 1.02f);
                voice(kick, 0.60f, 0.55f, 0, 0.2f, 0.70f);
                voice(kick, 0.60f, 0.38f, 0, 0.2f, 0.94f);
                voice(swell, 1.9f, 0.30f, 0, 0.6f, 1.18f);
                voice(gong, 0.60f, 0.22f, 0, 0.9f, 1.93f);
                break;
            case Cue.BRUSH: // 走笔：a=0 落笔，a=1 提笔，a=2 盖印
                if (a == 0) {
                    voice(whoosh, 0.72f, 0.20f, 0.2f, 0.15f, 0);
                    voice(shaker, 0.42f, 0.26f, 0.2f, 0.2f, 0);
                    note(plucks, chordNote(bar, 3), 0.26f, 0.1f, 0.5f, 0);
                } else if (a == 1) {
                    voice(whoosh, 1.7f, 0.16f, 0.2f, 0.15f, 0);
                    note(plucks, chordNote(bar, 6), 0.20f, 0.2f, 0.5f, 0);
                    note(plucks, chordNote(bar, 8), 0.16f, 0.3f, 0.5f, 0.06f);
                } else {
                    voice(thud, 0.9f, 0.60f, 0.1f, 0.25f, 0);
                    voice(rim, 0.5f, 0.40f, 0.1f, 0.3f, 0);
                    for (int i = 0; i < 6; i++) note(plucks, chordNote(bar, 4 + i), 0.26f, -0.4f + 0.16f * i, 0.6f, 0.05f + i * 0.05f);
                }
                break;
            case Cue.WASH:
                voice(whoosh, 0.5f, 0.24f, 0, 0.4f, 0);
                break;
            case Cue.PALM: // 隔空一掌：先一口倒吸，随后一声闷炮，末了风声拖出去；a=1 是对掌推过去的那一下
                voice(boom, a > 0 ? 0.82f : 1.02f, 0.95f, 0, 0.45f, 0);
                voice(hall, 0.6f, 0.60f, 0, 0.3f, 0);
                voice(cymbal, 0.62f, 0.20f, 0.1f, 0.5f, 0);
                voice(whoosh, 0.36f, 0.70f, 0.3f, 0.5f, 0.02f);
                voice(whoosh, 0.24f, 0.45f, -0.3f, 0.7f, 0.10f);
                break;
            case Cue.CLAW: // 一爪：几道一前一后地撕过去
                for (int i = 0; i < 4; i++) voice(slash, 0.72f + 0.10f * i, 0.34f - 0.05f * i, -0.3f + 0.2f * i, 0.3f, i * 0.018f);
                voice(thud, 0.9f, 0.34f, 0, 0.1f, 0.02f);
                break;
            case Cue.FIST: // 拳脚：a 越大越沉
                voice(hall, 1.5f - 0.3f * a, 0.34f + 0.14f * a, 0, 0.12f, 0);
                voice(crack, 1.1f - 0.2f * a, 0.30f + 0.08f * a, 0.1f, 0.15f, 0);
                if (a > 1) voice(boom, 1.5f, 0.45f, 0, 0.3f, 0);
                break;
            case Cue.NAIL: // 棺钉：铁钉砸进木头
                voice(thud, 0.66f, 0.62f, 0, 0.25f, 0);
                voice(rim, 0.42f, 0.55f, 0.1f, 0.4f, 0);
                note(bells, 44 + 1.3f * (a % 4), 0.26f, 0, 0.6f, 0.005f);
                break;
            case Cue.COFFIN: // a=0 整片天合上了：乐声一刀切断，只剩盖子落下来；a=1 劈开
                if (a == 0) {
                    hushLeft = (int) (1.5f * RATE);
                    voice(swell, 1.5f, 0.50f, 0, 0.5f, 0);
                    voice(boom, 0.50f, 1, 0, 0.7f, 0.92f);
                    voice(hall, 0.45f, 0.90f, 0, 0.6f, 0.92f);
                    note(bells, 38, 0.44f, 0, 0.9f, 0.95f);
                    voice(breath, 0.8f, 0.24f, -0.8f, 0.5f, 1.3f);
                } else {
                    voice(glassy, 0.5f, 0.70f, 0, 0.6f, 0);
                    voice(cymbal, 0.8f, 0.42f, 0, 0.6f, 0);
                    voice(boom, 0.8f, 0.90f, 0, 0.5f, 0);
                    for (int i = 0; i < 7; i++) note(pipa, chordNote(bar, 3 + i), 0.34f, -0.5f + 0.16f * i, 0.5f, 0.05f + i * 0.035f);
                }
                break;
            default:
                break;
        }
    }

    /** 回头还剩多少帧没演完；乐声此刻开着几成 */
    private int hushLeft;
    private float gate = 1;

    // ---------------------------------------------------------------- 混音（分块声部外循环，L1 缓存友好，零 GC）

    private final float[][] comb = {new float[1123], new float[1069], new float[1367], new float[1499]};
    private final float[][] pass = {new float[257], new float[203]};
    private final int[] combAt = new int[4], passAt = new int[2];
    private final float[] damp = new float[4];
    private final float[] padRate = {0.5f, 0.75f, 1}, padWant = {0.5f, 0.75f, 1};
    private final double[] padPos = new double[3];
    private float loud = 1, press = 1, lpL, lpR, revQuiet;
    private boolean revCleared = true;

    private static final int MIX_BLOCK = 256;
    private final float[] mixML = new float[MIX_BLOCK], mixMR = new float[MIX_BLOCK];
    private final float[] mixL = new float[MIX_BLOCK], mixR = new float[MIX_BLOCK], mixSend = new float[MIX_BLOCK];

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
        if (mute && loud < 0.0005f) {
            java.util.Arrays.fill(out, 0, frames * 2, 0);
            return;
        }
        boolean still = wantStill;
        double pace = RATE * 60.0 / (fighting ? pace() : PACE[place] * (1 + 0.12f * Math.min(1.2f, wantHeat))) / 4 * (still ? 2.2 : 1);
        float aim = wantPlay < 0 ? 0 : wantPlay == 0 ? 0.8f : 1, volume = mute ? 0 : masterGain * (low ? 0.25f : 1);
        float kCalm = 0.00003f * RATE_SCALE, kDull = 0.0004f * RATE_SCALE, kPad = 0.00004f * RATE_SCALE;
        float kPadR = 0.0006f * RATE_SCALE, kLoud = 0.0005f * RATE_SCALE, kPress = 0.00006f * RATE_SCALE;
        float holdAtk = 0.012f * RATE_SCALE, holdRel = (float) Math.pow(0.9990, RATE_SCALE);

        int done = 0;
        while (done < frames) {
            if (beatAt <= 0) {
                beatAt += pace;
                beat();
            }
            int n = Math.min(MIX_BLOCK, frames - done);
            int toBeat = (int) Math.ceil(beatAt);
            if (toBeat < n) n = Math.max(1, toBeat);
            beatAt -= n;

            float[] mL = mixML, mR = mixMR, dL = mixL, dR = mixR, snd = mixSend;
            java.util.Arrays.fill(mL, 0, n, 0f);
            java.util.Arrays.fill(mR, 0, n, 0f);
            java.util.Arrays.fill(dL, 0, n, 0f);
            java.util.Arrays.fill(dR, 0, n, 0f);
            java.util.Arrays.fill(snd, 0, n, 0f);

            hushLeft = Math.max(0, hushLeft - n);
            gate += ((hushLeft > 0 ? 0 : 1) - gate) * (hushLeft > 0 ? 0.35f : 0.06f);
            if (gate > 0.999f) gate = 1;

            // 1. 声部外循环：仅遍历活跃声部，主路径（一次性音色）无分支无越界检查
            for (int v = 0; v < VOICES; v++) {
                float[] s = wave[v];
                if (s == null) continue;
                int start = 0;
                int dl = delay[v];
                if (dl > 0) {
                    if (dl >= n) {
                        delay[v] = dl - n;
                        continue;
                    }
                    start = dl;
                    delay[v] = 0;
                }
                if (slide[v] > 0) { // 滑音、颤音一小块一小块地挪
                    rate[v] += (goal[v] - rate[v]) * slide[v];
                    phase[v] += 0.0055f * 2 * M.PI * n / RATE * 1000;
                }
                float[] dstL = music[v] ? mL : dL;
                float[] dstR = music[v] ? mR : dR;
                float open = music[v] ? gate : 1, vL = volL[v] * open, vR = volR[v] * open, wS = (vL + vR) * 0.5f * wet[v], r = quiver[v] > 0 ? rate[v] * (1 + quiver[v] * M.sin(phase[v])) : rate[v];
                int sLen = s.length;
                if (hold[v] == 0) {
                    double p = pos[v];
                    int maxK = sLen - 1;
                    int avail = (int) ((maxK - p) / r);
                    int end = start + Math.min(n - start, Math.max(0, avail));
                    for (int i = start; i < end; i++) {
                        int k = (int) p;
                        float x = s[k] + (s[k + 1] - s[k]) * (float) (p - k);
                        dstL[i] += x * vL;
                        dstR[i] += x * vR;
                        snd[i] += x * wS;
                        p += r;
                    }
                    if (end < n) {
                        int k = (int) p;
                        if (k + 1 < sLen) {
                            float x = s[k] + (s[k + 1] - s[k]) * (float) (p - k);
                            dstL[end] += x * vL;
                            dstR[end] += x * vR;
                            snd[end] += x * wS;
                            p += r;
                            if ((int) p + 1 >= sLen) wave[v] = null;
                        } else {
                            wave[v] = null;
                        }
                    }
                    pos[v] = p;
                } else {
                    double p = pos[v];
                    float h = hold[v], e = env[v];
                    for (int i = start; i < n; i++) {
                        if (h > 1) {
                            h--;
                            e += (1 - e) * holdAtk;
                        } else {
                            e *= holdRel;
                            if (e < 0.002f) {
                                wave[v] = null;
                                break;
                            }
                        }
                        if (p >= sLen) p -= sLen;
                        int k = (int) p;
                        int k1 = k + 1 == sLen ? 0 : k + 1;
                        float x = (s[k] + (s[k1] - s[k]) * (float) (p - k)) * e;
                        dstL[i] += x * vL;
                        dstR[i] += x * vR;
                        snd[i] += x * wS;
                        p += r;
                    }
                    pos[v] = p;
                    hold[v] = h;
                    env[v] = e;
                }
            }

            // 2. 铺底 Pad（3 声部锯齿外循环）
            float padTarget = (fighting ? 0.040f : 0.055f) * calm;
            if (padVol > 0.0005f || padTarget > 0.0005f) {
                float[] sw = saw;
                int swLen = sw.length;
                float pv = padVol;
                for (int k = 0; k < 3; k++) {
                    double pp = padPos[k];
                    float pr = padRate[k], pw = padWant[k];
                    float lpv = pv;
                    for (int i = 0; i < n; i++) {
                        lpv += (padTarget - lpv) * kPad;
                        pr += (pw - pr) * kPadR;
                        pp += pr;
                        if (pp >= swLen) pp -= swLen;
                        int idx = (int) pp;
                        int idx1 = idx + 1 == swLen ? 0 : idx + 1;
                        float x = (sw[idx] + (sw[idx1] - sw[idx]) * (float) (pp - idx)) * lpv * gate;
                        mL[i] += x;
                        mR[i] += x;
                        snd[i] += x * 0.6f;
                    }
                    padPos[k] = pp;
                    padRate[k] = pr;
                    if (k == 2) padVol = lpv;
                }
            }

            // 3. 块级低通 + 混响（静音尾音衰减完毕自动跳过）+ 限幅输出
            boolean hasSend = padVol > 0.0005f;
            if (!hasSend) {
                for (int i = 0; i < n; i++) {
                    if (snd[i] > 0.0001f || snd[i] < -0.0001f) {
                        hasSend = true;
                        break;
                    }
                }
            }
            if (hasSend) {
                revQuiet = 3.5f;
                revCleared = false;
            } else if (revQuiet > 0) {
                revQuiet -= n / (float) RATE;
            }
            boolean runRev = revQuiet > 0;
            if (!runRev && !revCleared) {
                revCleared = true;
                for (int c = 0; c < 4; c++) {
                    java.util.Arrays.fill(comb[c], 0f);
                    damp[c] = 0f;
                    combAt[c] = 0;
                }
                for (int p = 0; p < 2; p++) {
                    java.util.Arrays.fill(pass[p], 0f);
                    passAt[p] = 0;
                }
            }
            float[] c0 = comb[0], c1 = comb[1], c2 = comb[2], c3 = comb[3];
            float[] p0 = pass[0], p1 = pass[1];
            int ci0 = combAt[0], ci1 = combAt[1], ci2 = combAt[2], ci3 = combAt[3];
            int pi0 = passAt[0], pi1 = passAt[1];
            int cl0 = c0.length, cl1 = c1.length, cl2 = c2.length, cl3 = c3.length;
            int pl0 = p0.length, pl1 = p1.length;
            float dm0 = damp[0], dm1 = damp[1], dm2 = damp[2], dm3 = damp[3];
            float dullAim = still ? 0.035f : 1f;
            float cCalm = calm, cDull = dull, cLpL = lpL, cLpR = lpR, cLoud = loud, cPress = press;
            int outOff = done * 2;
            for (int i = 0; i < n; i++) {
                cCalm += (aim - cCalm) * kCalm;
                cDull += (dullAim - cDull) * kDull;
                cLpL += (mL[i] - cLpL) * cDull;
                cLpR += (mR[i] - cLpR) * cDull;
                float tail = 0f;
                if (runRev) {
                    float sIn = snd[i];
                    float y0 = c0[ci0]; dm0 += (y0 - dm0) * 0.50f; c0[ci0] = sIn + dm0 * 0.82f; if (++ci0 == cl0) ci0 = 0;
                    float y1 = c1[ci1]; dm1 += (y1 - dm1) * 0.50f; c1[ci1] = sIn + dm1 * 0.82f; if (++ci1 == cl1) ci1 = 0;
                    float y2 = c2[ci2]; dm2 += (y2 - dm2) * 0.50f; c2[ci2] = sIn + dm2 * 0.82f; if (++ci2 == cl2) ci2 = 0;
                    float y3 = c3[ci3]; dm3 += (y3 - dm3) * 0.50f; c3[ci3] = sIn + dm3 * 0.82f; if (++ci3 == cl3) ci3 = 0;
                    tail = (y0 + y1 + y2 + y3) * 0.25f;
                    float py0 = p0[pi0], pin0 = tail + py0 * 0.5f; p0[pi0] = pin0; tail = py0 - pin0 * 0.5f; if (++pi0 == pl0) pi0 = 0;
                    float py1 = p1[pi1], pin1 = tail + py1 * 0.5f; p1[pi1] = pin1; tail = py1 - pin1 * 0.5f; if (++pi1 == pl1) pi1 = 0;
                }
                cLoud += (volume - cLoud) * kLoud;
                float g = cLoud * 0.95f;
                float l = (dL[i] + cLpL + tail) * g;
                float r = (dR[i] + cLpR + tail * 0.92f) * g;
                float peak = Math.max(Math.abs(l), Math.abs(r));
                cPress = peak * cPress > 0.92f ? 0.92f / peak : cPress + (1 - cPress) * kPress;
                out[outOff++] = l * cPress;
                out[outOff++] = r * cPress;
            }
            if (runRev) {
                combAt[0] = ci0; combAt[1] = ci1; combAt[2] = ci2; combAt[3] = ci3;
                passAt[0] = pi0; passAt[1] = pi1;
                damp[0] = dm0; damp[1] = dm1; damp[2] = dm2; damp[3] = dm3;
            }
            calm = cCalm; dull = cDull; lpL = cLpL; lpR = cLpR; loud = cLoud; press = cPress;
            done += n;
        }
    }
}
