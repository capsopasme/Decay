package io.github.capsopasme.decay.game;

/**
 * 蚀日的时间轴与画面。一镜到底，不切：
 *
 * 双手自身侧抬起，连结三印，手过处空中留墨，身后的日晷走满一圈 -> 一指轻轻点在虚空里，像点破水面；
 * 墨色的涟漪从指尖荡开，起初极慢，越荡越快，漫过之处天地反相、褪色、冻住 -> 静
 * -> 拂袖一划，裂隙与涟漪正相反：一瞬崩开，然后越张越慢，几乎停住 -> 两指一合，裂隙由慢到快猛然合拢
 * -> 颜色随第二道涟漪回来，断了的东西这才断开。
 *
 * 人始终画在时停之外：天地都停了，只有他和他的披风还在动。
 */
final class Eclipse {
    static final float[] SEALS = {0.52f, 0.92f, 1.34f};
    static final float STOP = 1.70f, DRAW = 3.02f, TEAR = 3.10f, SHUT = 4.16f, FLOW = 4.62f;
    /** 涟漪漫过整个画面要多久；合拢要多久；闭合后终段冲击持续多久 */
    static final float SPREAD = 1.06f, CLOSE = 0.34f, BLAST = 0.80f;
    /** 默认裂隙走向（画面里没有明确敌人时才用） */
    private static final float DEF_DIR = -11 * M.DEG;
    private float ex = M.cos(DEF_DIR), ey = M.sin(DEF_DIR);
    private float nx = -M.sin(DEF_DIR), ny = M.cos(DEF_DIR);

    private final Assets as;
    private final Batch batch = new Batch();
    private final Brush brush = new Brush();
    private final float[] u = new float[25], tri = new float[6];
    private final float[] shardV = new float[44 * 6];
    private final int[] shardCol = new int[44];
    private final boolean[] shardOn = new boolean[44];

    /** 裂隙穿过的那一点（屏幕）、镜头倍数，每帧由 {@link #lens} 记下 */
    private float px, py, zoom = 1;

    Eclipse(Assets as) {
        this.as = as;
    }

    private static float smooth(float a, float b, float x) {
        return M.smooth(a, b, x);
    }

    private static float out(float k) {
        k = 1 - M.clamp(k, 0, 1);
        return 1 - k * k * k;
    }

    // ---------------------------------------------------------------- 时间

    /** 天地间时间的流速 */
    static float flow(float t) {
        if (t < STOP) return 1;
        return t < FLOW ? M.clamp(1 - (t - STOP) / 0.22f, 0, 1) : smooth(FLOW, FLOW + 0.5f, t);
    }

    /** 时停那层滤镜是否要开 */
    static boolean halted(float t) {
        return t >= STOP && t < FLOW + 0.88f;
    }

    /** 天色沉下去的程度 */
    static float dusk(float t) {
        if (t < 0) return 0;
        return 0.66f * smooth(0.05f, 1.45f, t) * smooth(FLOW + 0.75f, FLOW + 0.05f, t);
    }

    /** 残日挪到人身后、变成黑轮的程度 */
    static float behind(float t) {
        if (t < 0) return 0;
        return smooth(0.08f, 1.40f, t) * smooth(Hero.ULT_TIME + 0.25f, FLOW + 0.25f, t);
    }

    static boolean showing(float t) {
        return t >= 0 && t < Hero.ULT_TIME - 0.1f;
    }

    /** 先猛后缓：头一下就崩开大半，剩下的越走越慢 */
    private static float burst(float k) {
        return k <= 0 ? 0 : 0.56f * out(k / 0.085f) + 0.44f * (1 - (float) Math.exp(-2.2f * k));
    }

    /** 裂隙开到多宽（逻辑像素，半宽） */
    private static float width(float t) {
        if (t < DRAW) return 0;
        float k = M.clamp((t - SHUT) / CLOSE, 0, 1), open = t < TEAR ? 0.9f : 0.9f + 60 * burst(t - TEAR);
        return open * (1 - k * k * k); // 合拢时反过来，由慢到快
    }

    /** 从指尖往两头撕开、再从两头合拢 */
    private static float reach(float t, float full) {
        if (t < DRAW) return 0;
        float go = 0.30f * out((t - DRAW) / 0.07f) + 0.70f * out((t - TEAR) / 0.10f) * (t > TEAR ? 1 : 0), back = M.clamp((t - SHUT) / CLOSE, 0, 1);
        return full * go * (1 - back * back * back * back);
    }

    /** 两半天地错开多少：崩开时猛地一错，合拢时带着余颤弹回来 */
    private static float slip(float t) {
        if (t < DRAW) return 0;
        float s = 2.5f + 23 * burst(t - TEAR), k = t - SHUT - CLOSE;
        return k < 0 ? s * (1 - 0.35f * smooth(SHUT, SHUT + CLOSE, t)) : s * 0.65f * (float) Math.exp(-k * 9) * M.cos(k * 34);
    }

    // ---------------------------------------------------------------- 滤镜参数

    /** 涟漪前沿：起初只在指尖像水面落珠般缓缓荡开，中后段剧烈加速轰向画边 */
    static float front(float k) {
        if (k <= 0) return 0;
        k = M.clamp(k, 0, 1.22f);
        float slow = 110f * M.smooth(0, 0.34f, k) + 65f * k;
        float k2 = k * k;
        return slow + 2205f * k2 * k2;
    }

    /** 涟漪前沿的相对推进速度（0.18..1.35）：越快，折射壁与冲击感越猛 */
    static float frontVel(float k) {
        k = M.clamp(k, 0, 1.15f);
        return M.clamp(0.18f + 1.15f * k * k * k, 0.18f, 1.35f);
    }

    /** 闭合后自裂痕爆开的水震波前沿 */
    static float blastFront(float k) {
        if (k <= 0) return 0;
        k = M.clamp(k, 0, 1.28f);
        return 2400f * (0.28f * k + 0.72f * k * k);
    }

    float[] lens(float t, int side, float hx, float hy, float cx, float cy, float z, float clock) {
        return lens(t, hx, hy, cx, cy, side * M.cos(DEF_DIR), M.sin(DEF_DIR), z, clock);
    }

    /**
     * @param hx,hy     指尖点过的那一处在屏幕上的位置
     * @param cx,cy     裂隙穿过的敌人中心在屏幕上的位置
     * @param dirX,dirY 裂隙走向（由主角指向敌人的屏幕矢量）
     */
    float[] lens(float t, float hx, float hy, float cx, float cy, float dirX, float dirY, float z, float clock) {
        px = cx;
        py = cy;
        zoom = z;
        float dLen = M.hypot(dirX, dirY);
        if (dLen > 1e-3f) {
            ex = dirX / dLen;
            ey = dirY / dLen;
        } else {
            ex = M.cos(DEF_DIR);
            ey = M.sin(DEF_DIR);
        }
        float sgn = ex < 0 ? -1f : 1f;
        nx = -ey * sgn;
        ny = ex * sgn;

        float k = (t - STOP) / SPREAD;
        float v1 = frontVel(k);
        float bk = (t - FLOW) / 0.62f;
        u[3] = clock % 64;
        u[4] = hx;
        u[5] = hy;
        u[6] = k > 1.14f ? 0 : front(k);
        u[7] = k < 0.34f ? 0 : k > 1.6f ? 6000 : front(k - 0.34f);
        u[8] = t < FLOW ? 0 : blastFront(bk);
        u[9] = 0.96f;
        u[10] = cx;
        u[11] = cy;
        u[12] = ex;
        u[13] = ey;
        u[14] = reach(t, 1250);
        u[15] = reach(t, 1350);
        u[16] = width(t) * z;
        u[17] = slip(t) * z;
        u[18] = smooth(DRAW, TEAR + 0.03f, t) * smooth(SHUT + CLOSE + 0.10f, SHUT + CLOSE - 0.12f, t);
        u[19] = M.lerp(64, 186, burst(t - TEAR)) * z;
        float strike = t >= TEAR ? Math.max(1 - (t - TEAR) / 0.45f, 0) : 0;
        float shutPeak = t >= SHUT + CLOSE - 0.06f && t < FLOW + 0.20f
                ? smooth(SHUT + CLOSE - 0.06f, SHUT + CLOSE + 0.01f, t) * smooth(FLOW + 0.20f, FLOW + 0.02f, t)
                : 0;
        u[20] = t < DRAW ? 0 : 0.74f + 1.5f * strike * strike + 2.2f * shutPeak;
        // u[21] (u_glass.w): < 0 表示闭合瞬间向缝内坍缩聚能，> 0 表示闭合后终段爆破冲击进度 (0..1)
        if (t >= FLOW && t < FLOW + BLAST) {
            u[21] = M.clamp((t - FLOW) / BLAST, 0.002f, 1.0f);
        } else if (t >= SHUT + CLOSE - 0.05f && t < FLOW) {
            float pinch = smooth(SHUT + CLOSE - 0.05f, SHUT + CLOSE + 0.02f, t) * (0.72f + 0.28f * smooth(SHUT + CLOSE, FLOW - 0.01f, t));
            u[21] = -Math.max(0.01f, pinch);
        } else {
            u[21] = 0;
        }
        // 3D 水波前锋宽度、3D 液面折射/起伏深度（随速度由慢到快剧增）、终段爆破水波强度
        u[22] = 16f + 36f * v1;
        u[23] = 11f + 38f * v1;
        float bDecay = t >= FLOW ? Math.max(0, 1 - (t - FLOW) / 0.72f) : 0;
        u[24] = 16f + 42f * bDecay * bDecay;
        return u;
    }

    // ---------------------------------------------------------------- 日晷（画在世界层里，跟着一起冻住、一起被撕开）

    void dial(Gfx g, float t, float sx, float sy, float size) {
        if (t < 0 || t > Hero.ULT_TIME + 0.2f) return;
        float show = smooth(0.15f, 0.45f, t) * smooth(Hero.ULT_TIME, FLOW + 0.3f, t), r = 132 * size;
        if (show <= 0.01f) return;
        // 每结一印走三分之一圈，咔地停住，微微回弹
        float turn = 0, lit = 0;
        for (float s : SEALS) {
            float k = t - s;
            if (k <= 0) continue;
            float e = smooth(0, 0.42f, k);
            turn += e / 3;
            lit += e / 3;
        }
        if (t > FLOW) turn += (t - FLOW) * (t - FLOW) * 1.4f;
        float spin = turn * M.TAU;
        for (int ringNo = 0; ringNo < 2; ringNo++) {
            float rr = r * (ringNo == 0 ? 1 : 1.24f);
            arc(g, sx, sy, rr, -M.PI / 2, M.TAU * Math.min(1, lit), ringNo == 0 ? 2.6f : 1.4f, M.alpha(ringNo == 0 ? 0xF0D8C4FF : 0xB09468E0, show));
        }
        batch.begin(g, as.soft, false);
        for (int i = 0; i < 60; i++) { // 刻度：十二辰长，余者短；还没走到的暗着
            float a = -M.PI / 2 + i / 60f * M.TAU, on = i / 60f <= lit + 0.001f ? 1 : 0.22f;
            boolean big = i % 5 == 0;
            float r0 = r * (big ? 1.045f : 1.09f), r1 = r * (big ? 1.20f : 1.15f), c = M.cos(a), s = M.sin(a);
            batch.line(sx + c * r0, sy + s * r0, sx + c * r1, sy + s * r1, big ? 3.4f : 1.5f, big ? 1.6f : 1.0f, M.alpha(0xF0F2E8FF, on * show), M.alpha(0xF09A6CF0, on * show));
        }
        // 晷影：一道细长的针，随印转动
        float a = -M.PI / 2 + spin, c = M.cos(a), s = M.sin(a);
        batch.line(sx + c * r * 0.10f, sy + s * r * 0.10f, sx + c * r * 1.16f, sy + s * r * 1.16f, 7, 0.8f, M.alpha(0xD0120820, show), M.alpha(0xF0F4ECFF, show));
        batch.line(sx + c * r * 0.30f, sy + s * r * 0.30f, sx + c * r * 1.16f, sy + s * r * 1.16f, 1.8f, 0.6f, M.alpha(0xF0C8A4FF, show), M.alpha(0xFFFFFFFF, show));
        batch.end();
    }

    /** 背后是石壁或洞底时，黑轮画到石壁前面来：一圈紫冕、一轮纯黑，再套上日晷 */
    void orb(Gfx g, float t, float sx, float sy, float size) {
        float k = behind(t), r = 107 * size;
        if (k <= 0.02f) return;
        for (int i = 0; i < 3; i++) g.glow(sx, sy, r * (2.5f - 0.45f * i + 0.05f * M.sin(t * 5 + i)), M.alpha(0x6A6A34D8, k), true);
        batch.begin(g, as.puff, true);
        for (int i = 0; i < 18; i++) { // 翻涌的冕
            float a = i * M.TAU / 18 + t * 0.35f, q = r * (1.02f + 0.16f * M.noise(i * 1.7f + t * 1.6f));
            batch.sprite(sx + M.cos(a) * q, sy + M.sin(a) * q, r * 0.36f, r * 0.30f, a + t, M.alpha(0x808A50F0, k));
        }
        batch.end();
        g.circle(sx, sy, r, M.alpha(0xFF05020B, k));
        dial(g, t, sx, sy, size);
    }

    private void arc(Gfx g, float x, float y, float r, float from, float sweep, float w, int color) {
        if (sweep < 0.02f) return;
        for (int part = 0; part < 2; part++) { // 一笔最多 48 点，分两段画
            brush.begin();
            for (int i = 0; i <= 40; i++) {
                float a = from + sweep * (part + i / 40f) / 2;
                brush.add(x + M.cos(a) * r, y + M.sin(a) * r, w, color);
            }
            brush.draw(g, as.soft, false);
        }
    }

    // ---------------------------------------------------------------- 手上的印

    /** 手过留墨：两只手最近走过的路（相对脚下那一点） */
    private static final int INK = 40;
    private final float[][] path = new float[2][INK * 2];
    private int inked;

    /** 每步记一次；t 是大招演到哪儿了 */
    void trace(Rig rig, float x, float y, float t) {
        if (t < 0.30f) {
            inked = 0;
            return;
        }
        if (++skip % 2 != 0 || t > STOP + 0.5f) return;
        for (int h = 0; h < 2; h++) {
            System.arraycopy(path[h], 0, path[h], 2, INK * 2 - 2);
            int j = h == 0 ? Rig.HAND_N : Rig.HAND_F;
            path[h][0] = rig.x(j) - rig.oblX * rig.z(j) - x;
            path[h][1] = rig.y(j) - Rig.OBL_Y * rig.z(j) - y;
        }
        inked = Math.min(INK, inked + 1);
    }

    private int skip;

    /** 人身前的一层：手迹、三枚印记、点出去的那一指。坐标先按主角的左右算，再翻到真实画面上 */
    void seals(Gfx g, float t, View v, Rig rig, int side, float w, float z, float ox, float oy) {
        if (t > STOP + 0.9f) return;
        g.save();
        if (side < 0) g.affine(-1, 0, 0, 1, w, 0);
        g.translate(ox * (1 - z), oy * (1 - z));
        g.affine(z, 0, 0, z, 0, 0);
        float fade = smooth(STOP + 0.35f, STOP - 0.05f, t), hx = v.sx(rootX, 0), hy = v.sy(rootY, 0);
        for (int h = 0; h < 2 && inked > 3 && fade > 0.01f; h++) {
            for (int layer = 0; layer < 2; layer++) {
                brush.begin();
                for (int i = 0; i < inked; i++) {
                    float s = i / (INK - 1f), k = (1 - s) * fade, body = M.sin(M.PI * M.clamp(0.10f + s * 0.95f, 0, 1));
                    brush.add(hx + path[h][i * 2], hy - path[h][i * 2 + 1], (layer == 0 ? 6.4f : 1.5f) * body + 0.15f,
                            M.alpha(layer == 0 ? 0xB0301A58 : h == 0 ? 0xFFF0E6FF : 0xD0BFA0F6, k));
                }
                brush.draw(g, layer == 0 ? as.dry : as.soft, false);
            }
        }
        float nearX = v.sx(rig.x(Rig.HAND_N), rig.z(Rig.HAND_N)), nearY = v.sy(rig.y(Rig.HAND_N), rig.z(Rig.HAND_N));
        for (int i = 0; i < SEALS.length; i++) { // 印记：一笔圆，中间一画，淡淡地亮一下就化开
            float k = (t - SEALS[i]) / 0.55f;
            if (k < 0 || k >= 1) continue;
            float e = out(k), a = (1 - k) * smooth(0, 0.12f, k), r = 7 + 15 * e;
            g.glow(nearX, nearY, 24, M.alpha(0xB0B48CFF, a), true);
            arc(g, nearX, nearY, r, -1.2f + i * 2.1f + k * 0.8f, 5.3f * e, 0.8f, M.alpha(0xF0EADCFF, a));
        }
        // 指尖凝出的一滴墨：聚拢、发亮，点出去的一刻落进虚空
        float gather = smooth(SEALS[2] + 0.05f, STOP - 0.04f, t) * smooth(STOP + 0.30f, STOP, t);
        if (gather > 0.01f) {
            g.glow(nearX, nearY, 24 * gather, M.alpha(0xC0B890FF, gather), true);
            g.circle(nearX, nearY, 3.4f * gather, M.alpha(0xFF0D0618, gather));
            g.glow(nearX - 1, nearY - 1.2f, 2.2f * gather, M.alpha(0xFFFFFFFF, gather), true);
            batch.begin(g, as.soft, false);
            for (int i = 0; i < 14; i++) { // 四周的气慢慢往指尖收
                float life = (M.hash(i * 7) + t * 1.5f) % 1, r = 74 * (1 - life) * (1 - life) + 5, a = M.hash(i * 3) * M.TAU + life * 2.2f, b = a - 0.22f;
                batch.line(nearX + M.cos(a) * r, nearY + M.sin(a) * r, nearX + M.cos(b) * (r + 9), nearY + M.sin(b) * (r + 9), 1.1f, 0.3f, M.alpha(0xE0D8C0FF, gather * life), 0x00D8C0FF);
            }
            batch.end();
        }
        g.restore();
    }

    /** 人脚下那一点，手迹以它为准 */
    float rootX, rootY;

    // ---------------------------------------------------------------- 碎片、余痕

    /** 从裂口崩出来的空间碎片：极慢地翻着，合拢时全被吸回去；闭合终段随冲击炸开四散（分批绘制减少 DrawCall） */
    void shards(Gfx g, float t, boolean front) {
        if (t < DRAW) return;
        float life = t - TEAR;
        if (life > 0 && t < SHUT + CLOSE) {
            float pull = (float) Math.pow(M.clamp((t - SHUT) / CLOSE, 0, 1), 2.4), spread = burst(life) * (1 - pull);
            boolean any = false;
            for (int i = front ? 0 : 1; i < 44; i += front ? 5 : 1) {
                shardOn[i] = false;
                if (!front && i % 5 == 0) continue;
                float s = (M.hash(i * 7 + 1) * 1.85f - 0.92f) * 860, side = i % 2 == 0 ? 1 : -1, h1 = M.hash(i * 13), h2 = M.hash(i * 5 + 3);
                float off = side * (8 + (26 + 150 * h1 * h1) * spread) * zoom, slide = (h2 - 0.4f) * 70 * spread;
                float x = px + ex * (s + slide) + nx * off, y = py + ey * (s + slide) + ny * off;
                float r = (front ? 13 : 5) + (front ? 16 : 14) * h2, a = h1 * M.TAU + (h2 - 0.5f) * 1.9f * life + 5 * pull * (h1 - 0.5f), tilt = M.sin(h2 * 9 + life * (0.7f + h1));
                r *= (1 - 0.8f * pull) * smooth(0, 0.14f, life);
                if (r < 1) continue;
                int o = i * 6;
                for (int k = 0; k < 3; k++) {
                    float b = a + k * M.TAU / 3 + (M.hash(i * 3 + k) - 0.5f) * 1.1f, rr = r * (0.65f + 0.7f * M.hash(i * 11 + k));
                    shardV[o + k * 2] = x + M.cos(b) * rr;
                    shardV[o + k * 2 + 1] = y + M.sin(b) * rr * (0.35f + 0.65f * Math.abs(tilt));
                }
                float gleam = (float) Math.pow(Math.max(0, tilt), 6);
                shardCol[i] = M.mix(0x80584A90, 0xF0F4ECFF, 0.25f * (0.5f + 0.5f * tilt) + 0.75f * gleam);
                shardOn[i] = true;
                any = true;
            }
            if (any) {
                for (int i = front ? 0 : 1; i < 44; i += front ? 5 : 1) {
                    if (!shardOn[i]) continue;
                    System.arraycopy(shardV, i * 6, tri, 0, 6);
                    g.poly(tri, 3, shardCol[i]);
                }
                batch.begin(g, as.soft, false);
                for (int i = front ? 0 : 1; i < 44; i += front ? 5 : 1) {
                    if (!shardOn[i]) continue;
                    int o = i * 6;
                    for (int k = 0; k < 3; k++) {
                        int q = (k + 1) % 3;
                        batch.line(shardV[o + k * 2], shardV[o + k * 2 + 1], shardV[o + q * 2], shardV[o + q * 2 + 1], 1.0f, 0.7f, k == 0 ? 0xF0FFFFFF : 0xA0C4A8FF, k == 0 ? 0xC0D8C4FF : 0x60A080F0);
                    }
                }
                batch.end();
            }
        }
        if (!front) scar(g, t);
    }

    /** 裂隙中线在走向 s 处偏离多少：和着色器查的是同一张噪声，光痕才和裂隙严丝合缝 */
    private float bent(float s) {
        return (sample(s * 0.115f + 31, 17, 16) - 0.5f) * 46 + (sample(s * 0.62f + 7, 93, 8) - 0.5f) * 17;
    }

    private float sample(float x, float y, int shift) {
        Tex n = as.noise;
        x -= 0.5f;
        y -= 0.5f;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0, sum = 0;
        for (int i = 0; i < 4; i++) {
            int px = Math.floorMod(x0 + (i & 1), n.w), py = Math.floorMod(y0 + (i >> 1), n.h);
            sum += ((i & 1) == 0 ? 1 - fx : fx) * (i < 2 ? 1 - fy : fy) * (n.px[py * n.w + px] >> shift & 255) / 255f;
        }
        return sum;
    }

    /** 闭合坍缩光缝 + 终段爆破冲击：聚能白芒 -> 十字斩爆 -> 双重冲击环 -> 沿法线猛烈炸飞的空间裂片 */
    private void scar(Gfx g, float t) {
        float k = t - SHUT - CLOSE + 0.05f;
        if (k < 0 || t > FLOW + 0.90f) return;
        float fall = t - FLOW;

        // 1. 闭合瞬间在敌方中心聚拢的奇点白芒，以及爆破头一瞬的强烈核闪
        if (fall < 0.24f) {
            float pinch = smooth(0, 0.07f, k) * smooth(0.24f, 0.0f, Math.max(0, fall));
            float flash = fall >= 0 ? (1 - fall / 0.24f) * (1 - fall / 0.24f) : 0;
            g.glow(px, py, (78 + 165 * flash) * zoom, M.alpha(0xD89862FF, pinch * 0.7f + flash * 0.85f), true);
            g.glow(px, py, (28 + 62 * flash) * zoom, M.alpha(0xFFFFFFFF, pinch * 0.85f + flash), true);
        }

        batch.begin(g, as.soft, true);
        // 2. 闭合白炽光痕（沿着裂隙原本的弯曲中线，与着色器完全贴合）
        float glow = smooth(FLOW + 0.34f, FLOW - 0.02f, t) * smooth(0, 0.08f, k);
        if (glow > 0.01f) {
            float surgeW = fall >= 0 && fall < 0.22f ? 1 + 2.4f * (1 - fall / 0.22f) : 1;
            for (int i = 0; i < 84; i++) {
                float a = i / 84f, b = (i + 1) / 84f, s0 = M.lerp(-880, 920, a), s1 = M.lerp(-880, 920, b);
                float keep = smooth(0.18f, 0.48f, M.noise(i * 0.36f) + glow * 0.78f - 0.32f) * glow;
                if (keep < 0.01f) continue;
                float w0 = bent(s0), w1 = bent(s1);
                float x0 = px + ex * s0 + nx * w0, y0 = py + ey * s0 + ny * w0;
                float x1 = px + ex * s1 + nx * w1, y1 = py + ey * s1 + ny * w1;
                batch.line(x0, y0, x1, y1, 8.5f * surgeW, 8.5f * surgeW, M.alpha(0x98884CFF, keep), M.alpha(0x98884CFF, keep));
                batch.line(x0, y0, x1, y1, 2.0f * surgeW, 2.0f * surgeW, M.alpha(0xFFFFFFFF, keep), M.alpha(0xFFFFFFFF, keep));
            }
        }

        // 3. 敌心十字闪芒（闭合聚能 -> 终段爆开的锐利交叉斩光）
        if (fall < 0.28f) {
            float star = fall < 0 ? smooth(0, 0.12f, k) * 0.85f : (1 - fall / 0.28f);
            float eLen = (fall < 0 ? 180 + 240 * star : 620 * out(fall / 0.16f) + 260) * zoom;
            float nLen = (fall < 0 ? 52 + 68 * star : 340 * out(fall / 0.18f) + 80) * zoom;
            float thick = (fall < 0 ? 3.5f + 4.5f * star : 11f * star * star + 1.5f) * zoom;
            int coreC = M.alpha(0xFFFFFFFF, star), haloC = M.alpha(0xC8A474FF, star * 0.85f);
            batch.line(px - ex * eLen, py - ey * eLen, px + ex * eLen, py + ey * eLen, thick * 2.2f, thick * 2.2f, haloC, haloC);
            batch.line(px - ex * eLen, py - ey * eLen, px + ex * eLen, py + ey * eLen, thick * 0.6f, thick * 0.6f, coreC, coreC);
            batch.line(px - nx * nLen, py - ny * nLen, px + nx * nLen, py + ny * nLen, thick * 1.6f, thick * 1.6f, haloC, haloC);
            batch.line(px - nx * nLen, py - ny * nLen, px + nx * nLen, py + ny * nLen, thick * 0.45f, thick * 0.45f, coreC, coreC);
        }

        // 4. 终段双重水震冲击环 + 沿法线猛烈炸飞的空间光屑
        if (fall > 0) {
            for (int ring = 0; ring < 2; ring++) {
                float q = fall - ring * 0.09f, dur = ring == 0 ? 0.46f : 0.40f;
                if (q <= 0 || q >= dur) continue;
                float u0 = q / dur, rr = (26 + (ring == 0 ? 740 : 480) * out(u0)) * zoom;
                float al = (1 - u0) * (1 - u0) * (ring == 0 ? 0.95f : 0.72f);
                float rw = (ring == 0 ? 8.5f : 4.5f) * (1 - u0 * 0.72f) * zoom;
                int c0 = M.alpha(ring == 0 ? 0xFFF4ECFF : 0xFFBC94FF, al);
                int c1 = M.alpha(0xA07E46F6, al * 0.65f);
                int segs = 40;
                for (int i = 0; i < segs; i++) {
                    float a0 = i * M.TAU / segs, a1 = (i + 1) * M.TAU / segs;
                    float x0 = px + M.cos(a0) * rr, y0 = py + M.sin(a0) * rr;
                    float x1 = px + M.cos(a1) * rr, y1 = py + M.sin(a1) * rr;
                    batch.line(x0, y0, x1, y1, rw * 2.4f, rw * 2.4f, c1, c1);
                    batch.line(x0, y0, x1, y1, rw * 0.65f, rw * 0.65f, c0, c0);
                }
            }
            for (int i = 0; i < 64; i++) {
                float s = (M.hash(i * 7) * 1.85f - 0.92f) * 860, side = (i & 1) == 0 ? 1 : -1;
                float late = M.hash(i * 3) * 0.08f, q = fall - late;
                if (q <= 0 || q > 0.78f) continue;
                float h1 = M.hash(i * 5), h2 = M.hash(i * 11), h3 = M.hash(i * 13);
                float drag = 1 - (float) Math.exp(-5.4f * q);
                float distN = side * (45 + 310 * h1 * h1) * drag * zoom;
                float distE = (h2 - 0.5f) * 160 * drag * zoom;
                float w0 = bent(s);
                float x = px + ex * (s + distE) + nx * (w0 + distN);
                float y = py + ey * (s + distE) + ny * (w0 + distN) + 190 * q * q * (0.35f + 0.65f * h2);
                float fade = 1 - M.clamp(q / 0.78f, 0, 1);
                float spd = (1 - drag) * (16 + 26 * h1) + 4;
                float vx = nx * side * spd + ex * (h2 - 0.5f) * 6, vy = ny * side * spd + ey * (h2 - 0.5f) * 6;
                int c = M.alpha(i % 3 == 0 ? 0xFFFFFFFF : i % 3 == 1 ? 0xF0CCB0FF : 0xE08A5AFF, fade * fade * (0.65f + 0.35f * M.sin(t * 36 + i)));
                batch.line(x - vx * 0.5f, y - vy * 0.5f, x + vx * 0.5f, y + vy * 0.5f, 2.2f * (0.4f + 0.6f * h3), 0.5f, c, M.alpha(c, 0.15f));
            }
        }
        batch.end();
    }

    // ---------------------------------------------------------------- 题字与黑边

    void title(Gfx g, float t, float w, float h, float left) {
        if (t < 0) return;
        float bar = 46 * smooth(0, 0.7f, t) * smooth(Hero.ULT_TIME, FLOW + 0.2f, t);
        if (bar > 0.5f) {
            g.rect(0, 0, w, bar, 0xFF08050C);
            g.rect(0, h - bar, w, h, 0xFF08050C);
        }
        float title = smooth(STOP + 0.98f, STOP + 1.10f, t) * smooth(DRAW + 0.06f, DRAW - 0.12f, t);
        if (title > 0.01f) {
            float x = left + 130;
            for (int i = 0; i < 2; i++) {
                String glyph = i == 0 ? "蚀" : "日";
                float y = 236 + i * 104 - (1 - title) * 10;
                g.text(glyph, x + 4, y + 4, 94, M.alpha(0xD08A38E8, title), Gfx.CENTER);
                g.text(glyph, x, y, 94, M.alpha(0xFFF6F0FA, title), Gfx.CENTER);
            }
            g.rect(x - 15, 372, x + 15, 402, M.alpha(0xF0B8352C, title));
            g.text("朽", x, 396, 23, M.alpha(0xFFF6E8DC, title), Gfx.CENTER);
        }
    }
}
