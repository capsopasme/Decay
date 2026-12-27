package io.github.capsopasme.decay.game;

/**
 * 现算的立体：球、管、旋成体、环、薄片，攒成一只活物，按远近排好再画。
 * 和离线雕好的石头用同一套光（左上的主光、天光、边光），所以站在一起不打架。
 *
 * 坐标：x 向右，y 向上，z 朝观众；{@link #begin} 定好落在画面哪一点、放多大。变换一律是旋转加平移，粗细都写在形体自己身上。
 */
final class Form {
    private static final int VERTS = 9000, IDX = 40000, PARTS = 260, SKINS = 12;

    private final float[] xy = new float[VERTS * 2], uv = new float[VERTS * 2], pz = new float[VERTS];
    private final int[] col = new int[VERTS];
    private final short[] idx = new short[IDX], out = new short[IDX];
    private int nv, ni;

    private final int[] from = new int[PARTS], to = new int[PARTS], skinOf = new int[PARTS], order = new int[PARTS];
    private final float[] depth = new float[PARTS];
    private int parts;

    /** 每种料子：暗处、亮处、边光、烧起来的颜色、凹凸、油亮 */
    private final float[][] skins = new float[SKINS][];
    private int skin;

    private Gfx g;
    private final Tex noise;
    private float ox, oy, k, time;
    /** 整体：化掉几成、不透明度、闪白 */
    float melt, alpha = 1, flash;

    /** 旋转（按行）和平移 */
    private float[] r = new float[12];
    private final float[][] stack = new float[24][12];
    private int top;

    private final float[] u = new float[18];

    Form(Tex noise) {
        this.noise = noise;
    }

    static float[] skin(float s0, float s1, float s2, float l0, float l1, float l2, float r0, float r1, float r2, float e0, float e1, float e2, float bump, float gloss) {
        return new float[]{s0, s1, s2, l0, l1, l2, r0, r1, r2, e0, e1, e2, bump, gloss};
    }

    Form begin(Gfx g, float x, float y, float scale, float time, float[]... skins) {
        this.g = g;
        ox = x;
        oy = y;
        k = scale;
        this.time = time;
        System.arraycopy(skins, 0, this.skins, 0, skins.length);
        nv = ni = parts = top = 0;
        skin = 0;
        melt = flash = 0;
        alpha = 1;
        java.util.Arrays.fill(r, 0);
        r[0] = r[4] = r[8] = 1;
        return this;
    }

    void skin(int i) {
        skin = i;
    }

    // ---------------------------------------------------------------- 坐标系

    void push() {
        System.arraycopy(r, 0, stack[top++], 0, 12);
    }

    void pop() {
        System.arraycopy(stack[--top], 0, r, 0, 12);
    }

    void move(float x, float y, float z) {
        r[9] += r[0] * x + r[1] * y + r[2] * z;
        r[10] += r[3] * x + r[4] * y + r[5] * z;
        r[11] += r[6] * x + r[7] * y + r[8] * z;
    }

    /** 绕 z 轴（画面里逆时针） */
    void turnZ(float a) {
        spin(0, 1, a);
    }

    /** 绕 x 轴（顶朝观众倒） */
    void turnX(float a) {
        spin(1, 2, a);
    }

    /** 绕 y 轴（右边转向远处） */
    void turnY(float a) {
        spin(2, 0, a);
    }

    private void spin(int i, int j, float a) {
        float c = M.cos(a), s = M.sin(a);
        for (int row = 0; row < 9; row += 3) {
            float p = r[row + i], q = r[row + j];
            r[row + i] = p * c + q * s;
            r[row + j] = q * c - p * s;
        }
    }

    /** 眼下这个坐标系里的一点落在画面哪儿 */
    float sx(float x, float y, float z) {
        return ox + k * (r[0] * x + r[1] * y + r[2] * z + r[9]);
    }

    float sy(float x, float y, float z) {
        return oy - k * (r[3] * x + r[4] * y + r[5] * z + r[10]);
    }

    float depth(float x, float y, float z) {
        return r[6] * x + r[7] * y + r[8] * z + r[11];
    }

    // ---------------------------------------------------------------- 底层

    private int base;

    private boolean open(int v, int i) {
        if (nv + v > VERTS || ni + i > IDX || parts >= PARTS) return false;
        base = nv;
        from[parts] = ni;
        return true;
    }

    /** bias 往前挪多少（排远近用） */
    private void close(float bias) {
        if (ni == from[parts]) return;
        float z = 0;
        for (int i = base; i < nv; i++) z += pz[i];
        depth[parts] = z / Math.max(1, nv - base) + bias;
        to[parts] = ni;
        skinOf[parts] = skin;
        parts++;
    }

    private void v(float x, float y, float z, float nx, float ny, float nz, float s, float t, float hot) {
        float wx = r[0] * nx + r[1] * ny + r[2] * nz, wy = r[3] * nx + r[4] * ny + r[5] * nz, wz = r[6] * nx + r[7] * ny + r[8] * nz;
        float d = (float) Math.sqrt(wx * wx + wy * wy + wz * wz) + 1e-5f;
        xy[nv * 2] = sx(x, y, z);
        xy[nv * 2 + 1] = sy(x, y, z);
        pz[nv] = depth(x, y, z);
        uv[nv * 2] = s;
        uv[nv * 2 + 1] = t;
        int a = 255 - (int) (127 * M.clamp(hot, 0, 1));
        col[nv++] = a << 24 | b(wx / d) << 16 | b(wy / d) << 8 | b(wz / d);
    }

    private static int b(float n) {
        return (int) (M.clamp(n * 0.5f + 0.5f, 0, 1) * 255 + 0.5f);
    }

    /** 背朝观众的不要 */
    private void tri(int a, int b, int c) {
        float x0 = xy[a * 2], y0 = xy[a * 2 + 1];
        if ((xy[b * 2] - x0) * (xy[c * 2 + 1] - y0) - (xy[b * 2 + 1] - y0) * (xy[c * 2] - x0) >= 0) return;
        any(a, b, c);
    }

    private void any(int a, int b, int c) {
        idx[ni++] = (short) a;
        idx[ni++] = (short) b;
        idx[ni++] = (short) c;
    }

    // ---------------------------------------------------------------- 形体

    /** 椭球 */
    void ball(float x, float y, float z, float rx, float ry, float rz, float hot) {
        ball(x, y, z, rx, ry, rz, hot, hot);
    }

    /** 从顶到底烧红的程度可以不同 */
    void ball(float x, float y, float z, float rx, float ry, float rz, float hotTop, float hotLow) {
        float big = Math.max(rx, Math.max(ry, rz)) * k;
        int n = big > 60 ? 22 : big > 26 ? 16 : big > 10 ? 11 : 8, m = n * 2 / 3;
        if (!open((n + 1) * (m + 1), n * m * 6)) return;
        for (int i = 0; i <= m; i++) {
            float a = M.PI * i / m, sa = M.sin(a), ca = i == 0 ? 1 : i == m ? -1 : M.cos(a);
            for (int j = 0; j <= n; j++) {
                float b = M.TAU * j / n, nx = sa * M.cos(b), nz = sa * M.sin(b);
                v(x + rx * nx, y + ry * ca, z + rz * nz, nx / rx, ca / ry, nz / rz, b * (rx + rz) * 0.7f + x, a * ry + y * 2, M.lerp(hotTop, hotLow, i / (float) m));
            }
        }
        for (int i = 0; i < m; i++) for (int j = 0; j < n; j++) {
            int p = base + i * (n + 1) + j, q = p + n + 1;
            tri(p, p + 1, q);
            tri(q, p + 1, q + 1);
        }
        close(0);
    }

    /** 绕 y 轴旋成的壳：p 依次是 (半径, 高度)，从上往下给；inside 为真时连里壁一起画（钟、裙摆） */
    void lathe(float[] p, float hotTop, float hotLow, boolean inside, float bias) {
        int m = p.length / 2;
        float big = 0;
        for (int i = 0; i < m; i++) big = Math.max(big, p[i * 2]);
        int n = big * k > 50 ? 24 : big * k > 18 ? 16 : 11;
        if (!open((n + 1) * m, n * m * 6)) return;
        for (int i = 0; i < m; i++) {
            int a = Math.max(0, i - 1), b = Math.min(m - 1, i + 1);
            float dr = p[b * 2] - p[a * 2], dy = p[b * 2 + 1] - p[a * 2 + 1], d = M.hypot(dr, dy) + 1e-4f, nr = -dy / d, ny = dr / d;
            for (int j = 0; j <= n; j++) {
                float t = M.TAU * j / n, c = M.cos(t), s = M.sin(t), rr = p[i * 2] + wavy(t, i / (float) (m - 1));
                v(rr * c, p[i * 2 + 1] + frill * M.sin(t * frills + frillAt) * i / (m - 1), rr * s, nr * c, ny, nr * s, t * big, p[i * 2 + 1], M.lerp(hotTop, hotLow, i / (float) (m - 1)));
            }
        }
        for (int i = 0; i + 1 < m; i++) for (int j = 0; j < n; j++) {
            int q0 = base + i * (n + 1) + j, q1 = q0 + n + 1;
            if (inside) {
                any(q0, q0 + 1, q1);
                any(q1, q0 + 1, q1 + 1);
            } else {
                tri(q0, q0 + 1, q1);
                tri(q1, q0 + 1, q1 + 1);
            }
        }
        close(bias);
    }

    /** 旋成体的底边起伏多少、几个褶、走到哪儿了；画完记得归零 */
    float frill, frills = 7, frillAt, ripple;

    private float wavy(float t, float u) {
        return ripple * u * M.sin(t * frills + frillAt * 1.3f);
    }

    /** 一根管子，过这些点；p 每四个一组：x、y、z、半径 */
    void tube(float[] p, int n, float hot0, float hot1) {
        float big = 0;
        for (int i = 0; i < n; i++) big = Math.max(big, p[i * 4 + 3]);
        int m = big * k > 24 ? 14 : big * k > 8 ? 10 : 7;
        if (n < 2 || !open((m + 1) * n + 2, n * m * 6 + m * 6)) return;
        float ux = 0, uy = 0, uz = 0, run = 0;
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1) * 4, b = Math.min(n - 1, i + 1) * 4, o = i * 4;
            float tx = p[b] - p[a], ty = p[b + 1] - p[a + 1], tz = p[b + 2] - p[a + 2], d = len(tx, ty, tz);
            tx /= d;
            ty /= d;
            tz /= d;
            if (i == 0) { // 随便找一根和它垂直的
                if (Math.abs(tz) < 0.8f) {
                    ux = -ty;
                    uy = tx;
                    uz = 0;
                } else {
                    ux = 0;
                    uy = -tz;
                    uz = ty;
                }
            }
            float dot = ux * tx + uy * ty + uz * tz;
            ux -= dot * tx;
            uy -= dot * ty;
            uz -= dot * tz;
            d = len(ux, uy, uz);
            ux /= d;
            uy /= d;
            uz /= d;
            float wx = ty * uz - tz * uy, wy = tz * ux - tx * uz, wz = tx * uy - ty * ux, q = p[o + 3];
            float hot = M.lerp(hot0, hot1, i / (n - 1f));
            for (int j = 0; j <= m; j++) {
                float t = M.TAU * j / m, c = M.cos(t), s = M.sin(t), nx = ux * c + wx * s, ny = uy * c + wy * s, nz = uz * c + wz * s;
                v(p[o] + nx * q, p[o + 1] + ny * q, p[o + 2] + nz * q, nx, ny, nz, t * big * 1.2f + p[0], run, hot);
            }
            if (i + 1 < n) run += len(p[o + 4] - p[o], p[o + 5] - p[o + 1], p[o + 6] - p[o + 2]);
        }
        int near = depth(p[0], p[1], p[2]) < depth(p[n * 4 - 4], p[n * 4 - 3], p[n * 4 - 2]) ? 0 : 1; // 远的那头先画
        for (int c = 0; c + 1 < n; c++) {
            int i = near == 0 ? c : n - 2 - c;
            for (int j = 0; j < m; j++) {
                int q0 = base + i * (m + 1) + j, q1 = q0 + m + 1;
                tri(q0, q1, q0 + 1);
                tri(q1, q1 + 1, q0 + 1);
            }
        }
        close(0);
    }

    private static float len(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z) + 1e-5f;
    }

    private final float[] two = new float[8];

    void rod(float x0, float y0, float z0, float r0, float x1, float y1, float z1, float r1, float hot0, float hot1) {
        two[0] = x0;
        two[1] = y0;
        two[2] = z0;
        two[3] = r0;
        two[4] = x1;
        two[5] = y1;
        two[6] = z1;
        two[7] = r1;
        tube(two, 2, hot0, hot1);
    }

    private final float[] arc = new float[13 * 4];

    /** 弯着的一根（二次曲线），两头粗细各给 */
    void bend(float x0, float y0, float z0, float cx, float cy, float cz, float x1, float y1, float z1, float r0, float r1, int n, float hot0, float hot1) {
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, w = 1 - u, a = w * w, b = 2 * w * u, c = u * u;
            arc[i * 4] = a * x0 + b * cx + c * x1;
            arc[i * 4 + 1] = a * y0 + b * cy + c * y1;
            arc[i * 4 + 2] = a * z0 + b * cz + c * z1;
            arc[i * 4 + 3] = M.lerp(r0, r1, u);
        }
        tube(arc, n + 1, hot0, hot1);
    }

    /** 平放在 xz 面里的圆环：截面是个扁方，wide 是径向的宽、tall 是高；拆成几截，好和穿过它的东西分前后 */
    void ring(float radius, float wide, float tall, int cuts, float hotOut, float hotIn, int teeth) {
        for (int c = 0; c < cuts; c++) {
            int n = Math.max(3, 60 / cuts);
            if (!open((n + 1) * 8, n * 4 * 6)) return;
            for (int i = 0; i <= n; i++) {
                float t = M.TAU * (c + i / (float) n) / cuts, cs = M.cos(t), sn = M.sin(t), notch = teeth > 0 && M.sin(t * teeth) > 0.55f ? 0.72f : 1;
                float r0 = radius - wide / 2, r1 = radius + wide / 2 * notch, h = tall / 2, s = t * radius;
                v(r1 * cs, h, r1 * sn, 0, 1, 0, s, r1, hotIn * 0.4f);
                v(r0 * cs, h, r0 * sn, 0, 1, 0, s, r0, hotIn * 0.4f);
                v(r0 * cs, h, r0 * sn, -cs, 0, -sn, s, 0, hotIn);
                v(r0 * cs, -h, r0 * sn, -cs, 0, -sn, s, tall, hotIn);
                v(r0 * cs, -h, r0 * sn, 0, -1, 0, s, r0, hotIn * 0.4f);
                v(r1 * cs, -h, r1 * sn, 0, -1, 0, s, r1, hotIn * 0.4f);
                v(r1 * cs, -h, r1 * sn, cs, 0, sn, s, tall, hotOut);
                v(r1 * cs, h, r1 * sn, cs, 0, sn, s, 0, hotOut);
            }
            for (int i = 0; i < n; i++) for (int f = 0; f < 8; f += 2) {
                int p = base + i * 8 + f, q = p + 8;
                tri(p, p + 1, q);
                tri(q, p + 1, q + 1);
            }
            close(0);
        }
    }

    /** 薄片：n x m 个点，p 是 x,y,z；两面都看得见 */
    void sheet(float[] p, int n, int m, float hot0, float hot1, float bias) {
        if (!open(n * m, (n - 1) * (m - 1) * 6)) return;
        for (int i = 0; i < n; i++) for (int j = 0; j < m; j++) {
            int a = Math.max(0, i - 1) * m + j, b = Math.min(n - 1, i + 1) * m + j, c = i * m + Math.max(0, j - 1), d = i * m + Math.min(m - 1, j + 1), o = (i * m + j) * 3;
            float ax = p[b * 3] - p[a * 3], ay = p[b * 3 + 1] - p[a * 3 + 1], az = p[b * 3 + 2] - p[a * 3 + 2];
            float bx = p[d * 3] - p[c * 3], by = p[d * 3 + 1] - p[c * 3 + 1], bz = p[d * 3 + 2] - p[c * 3 + 2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            if (r[6] * nx + r[7] * ny + r[8] * nz < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
            }
            v(p[o], p[o + 1], p[o + 2], nx, ny, nz, p[o], p[o + 2] + p[o + 1], M.lerp(hot0, hot1, i / (n - 1f)));
        }
        for (int i = 0; i + 1 < n; i++) for (int j = 0; j + 1 < m; j++) {
            int q = base + i * m + j;
            any(q, q + 1, q + m);
            any(q + m, q + 1, q + m + 1);
        }
        close(bias);
    }

    /** 尖棱：四面的锥子（獠牙、碎片、晶刺），从 (x0..) 指向 (x1..) */
    void spike(float x0, float y0, float z0, float x1, float y1, float z1, float wide, float hot0, float hot1) {
        rod(x0, y0, z0, wide, x1, y1, z1, 0.6f, hot0, hot1);
    }

    // ---------------------------------------------------------------- 画

    void end() {
        for (int i = 0; i < parts; i++) { // 件数不多，插着排就行
            int j = i;
            while (j > 0 && depth[order[j - 1]] > depth[i]) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = i;
        }
        int n = 0;
        for (int i = 0; i < parts; i++) {
            int p = order[i];
            System.arraycopy(idx, from[p], out, n, to[p] - from[p]);
            n += to[p] - from[p];
            if (i + 1 < parts && skinOf[order[i + 1]] == skinOf[p]) continue;
            flush(skinOf[p], n);
            n = 0;
        }
        parts = nv = ni = 0;
    }

    private final int[] seen = new int[VERTS], slot = new int[VERTS];
    private int pass;
    private final float[] xy1 = new float[VERTS * 2], uv1 = new float[VERTS * 2];
    private final int[] col1 = new int[VERTS];

    private void flush(int s, int n) {
        pass++;
        int m = 0;
        for (int i = 0; i < n; i++) { // 只送用得着的点
            int q = out[i];
            if (seen[q] != pass) {
                seen[q] = pass;
                slot[q] = m;
                xy1[m * 2] = xy[q * 2];
                xy1[m * 2 + 1] = xy[q * 2 + 1];
                uv1[m * 2] = uv[q * 2];
                uv1[m * 2 + 1] = uv[q * 2 + 1];
                col1[m++] = col[q];
            }
            out[i] = (short) slot[q];
        }
        u[0] = time;
        System.arraycopy(skins[s], 0, u, 1, 12);
        u[13] = skins[s][12];
        u[14] = skins[s][13];
        u[15] = melt;
        u[16] = alpha;
        u[17] = flash;
        g.shaded(Paints.FORM, u, noise, null, null, xy1, uv1, col1, m, out, n, false);
    }
}
