// 三个头目：月蛾、骸、天环
#include "mon.h"

/** 一张脸：朝 -x；1 个单位大约是额到下巴的一半 */
static float face(V f, float *seam, float closed) {
    V g = mir(f); float a = ell(f, v3(0.62f, 1.02f, 0.66f)); a = smin(a, ell(sub(f, v3(-0.10f, -0.62f, 0)), v3(0.44f, 0.46f, 0.36f)), 0.25f);
    a = smin(a, ell(sub(g, v3(-0.36f, -0.16f, 0.32f)), v3(0.24f, 0.30f, 0.24f)), 0.18f); // 颧骨
    a = smin(a, bez(g, v3(-0.60f, 0.20f, 0.04f), v3(-0.62f, 0.40f, 0.26f), v3(-0.36f, 0.28f, 0.56f), 0.07f, 0.05f, 6, 0), 0.12f); // 眉弓
    a = smax(a, -ell(sub(g, v3(-0.66f, 0.10f, 0.30f)), v3(0.17f, 0.12f, 0.20f)), 0.09f);
    float lid = ell(sub(g, v3(-0.44f, 0.07f, 0.29f)), v3(0.15f, 0.12f, 0.18f)); a = smin(a, lid, 0.03f); float slit = fabsf(g.y - 0.03f + 0.5f * (g.z - 0.29f) * (g.z - 0.29f) * 3 - 0.10f * (g.z - 0.29f)); float open = maxf(slit - 0.045f * (1 - closed) * ss(0.20f, 0.05f, fabsf(g.z - 0.30f)), maxf(fabsf(g.z - 0.30f) - 0.19f, f.x + 0.2f)); a = maxf(a, -maxf(open - 0.012f, a - 0.03f));
    a = smin(a, bez(f, v3(-0.58f, 0.24f, 0), v3(-0.68f, 0.0f, 0), v3(-0.80f, -0.22f, 0), 0.055f, 0.085f, 6, 0), 0.10f); a = smin(a, ell(sub(g, v3(-0.66f, -0.25f, 0.09f)), v3(0.08f, 0.06f, 0.07f)), 0.05f); // 鼻
    a = smin(a, ell(sub(f, v3(-0.60f, -0.47f, 0)), v3(0.12f, 0.055f, 0.20f)), 0.05f); a = smin(a, ell(sub(f, v3(-0.58f, -0.58f, 0)), v3(0.12f, 0.065f, 0.16f)), 0.05f); a += 0.020f * ss(0.03f, 0.0f, fabsf(f.y + 0.525f + 0.10f * g.z * g.z)) * ss(0.24f, 0.16f, g.z) * (f.x < 0); // 唇
    a = smin(a, ell(sub(f, v3(-0.44f, -0.88f, 0)), v3(0.17f, 0.15f, 0.17f)), 0.12f); if (seam) *seam = open; return a;
}

// ---------------------------------------------------------------- 月蛾
static float mbody(V p0) {
    V p = roty(p0, -0.60f), m = mir(p); SOLID; V f = mul(sub(p, v3(-0.34f, 1.22f, 0)), 1.55f); float open, a = face(f, &open, 0) / 1.55f;
    float mk = ss(0.03f, 0.012f, fabsf(mir(f).z - 0.30f - 0.05f * f.y)) * ss(-0.10f, -0.2f, f.y) * ss(-0.85f, -0.6f, f.y) * (f.x < 0); PUT(a, 1, 0, mk); PUT(a + 0.05f, 1, 1, 0); // 瓷面，眼里透着光
    // 一圈毛领：一绺一绺往外炸
    V c = sub(p, v3(0.18f, 0.22f, 0)); float an = atan2f(c.z, -c.x), ln = 0; (void) ln; float fur = ell(c, v3(0.98f, 0.60f, 1.02f)); if (fur < 0.6f) { float st = noise(v3(an * 7, c.y * 2.2f, 1), 0), s2 = noise(v3(an * 17, c.y * 3.0f + st, 4), 0); fur -= 0.17f * fabsf(st) + 0.10f * fabsf(s2) + 0.05f * noise(v3(an * 34, c.y * 5, 8), 0); } PUT(fur, 1, 0, 0);
    V c2 = sub(p, v3(0.24f, 0.88f, 0)); float an2 = atan2f(c2.z, -c2.x), f2 = ell(c2, v3(0.66f, 0.42f, 0.70f)); if (f2 < 0.5f) f2 -= 0.14f * fabsf(noise(v3(an2 * 8, c2.y * 2.5f, 3), 0)) + 0.07f * fabsf(noise(v3(an2 * 19, c2.y * 4, 9), 0)); PUT(f2, 1, 0, 0);
    float tx = ell(sub(p, v3(0.14f, -0.42f, 0)), v3(0.56f, 0.72f, 0.56f)); tx -= 0.02f * sinf(p.y * 20); PUT(tx, 0, 0, 0); for (int i = 0; i < 3; i++) { float y = -0.18f - 0.27f * i, r = 0.58f - 0.05f * i, b = len(v3(len(v3(p.x - 0.14f, 0, p.z)) - r, p.y - y - 0.10f * m.z, 0)) - 0.035f; PUT(b, 0, 0, 1); }
    // 头盖和月冠
    float hair = ell(sub(p, v3(0.02f, 1.52f, 0)), v3(0.52f, 0.66f, 0.50f)); hair = maxf(hair, -(p.x + 0.24f + 0.55f * (1.55f - p.y))); hair -= 0.018f * sinf(atan2f(p.z, p.x) * 20); PUT(hair, 0, 0, 0);
    V k = sub(p, v3(-0.36f, 1.98f, 0)); float ro = len(v3(0, k.y - 0.22f, k.z)) - 0.62f, ri = len(v3(0, k.y - 0.44f, k.z)) - 0.58f, moon = maxf(maxf(ro, -ri), fabsf(k.x + 0.12f * k.y) - 0.045f); PUT(moon * 0.9f, 0, ss(0.05f, 0.02f, fabsf(ro + 0.10f)) * 0.8f, 1); // 顶着一弯月
    PUT(len(sub(p, v3(-0.44f, 1.88f, 0))) - 0.10f, 0, 1, 0); for (int i = 0; i < 4; i++) { V s = v3(-0.32f + 0.05f * i, 1.86f - 0.10f * i, 0.24f + 0.11f * i); PUT(horn(m, s, add(s, v3(0.06f, 0.36f - 0.05f * i, 0.08f)), add(s, v3(0.26f, 0.66f - 0.12f * i, 0.18f + 0.05f * i)), 0.055f, 2, 0), 0, 0, 1); }
    DONE(0.60f);
}
/** 腹：一节压一节的长裙摆似的，往下收尖 */
static float abdo(V p0) {
    V p = roty(p0, -0.4f); SOLID; float v = clampf(-p.y / 4.6f, 0, 1), r = 0.60f * powf(1 - v, 0.62f) * (0.80f + 0.55f * ss(0, 0.25f, v)) + 0.015f, sg = v * 11, fr = sg - floorf(sg); float a = len(v3(p.x, 0, p.z)) - r * (0.90f + 0.13f * fr); a = maxf(a, maxf(p.y, -p.y - 4.62f)); float an = atan2f(p.z, p.x); a -= 0.02f * fabsf(sinf(an * 9)) * fr; float e = ss(0.80f, 0.90f, fr), sp = ss(0.26f, 0.18f, len(v3((fmodf(an + 6.2831f + 0.4f, 1.2566f) - 0.628f) * r, (fr - 0.45f) * 0.38f, 0)) * 2.2f); PUT(a * 0.8f, 0.35f + 0.65f * (1 - fr), sp * 0.9f, e); DONE(0.62f);
}
/** 触角：一根弯着的羽 */
static void ant(float x, float y, float *o) {
    float t = clampf(x / 3.4f, 0, 1), mid = 0.55f * sinf(t * 3.0f) , dy = y - mid, w = 0.62f * powf(sinf(3.14159f * (0.06f + 0.90f * t)), 0.8f); if (x < 0 || x > 3.4f) return; float ax = 0.055f * (1 - t) + 0.015f; if (fabsf(dy) < ax) { o[0] = 0.4f + sqrtf(ax * ax - dy * dy); o[1] = 1; o[2] = 0; o[4] = 1; o[5] = 1; return; }
    if (fabsf(dy) > w) return; float s = (x - fabsf(dy) * 0.55f) * 5.2f, fr = s - floorf(s), k = fabsf(fr - 0.5f) * 2, wd = 0.86f * (1 - 0.45f * fabsf(dy) / w); if (k > wd) return; o[0] = 0.2f + 0.05f * (1 - k * k / (wd * wd)); o[1] = ss(wd, wd - 0.25f, k); o[2] = 0.7f; o[3] = 0.6f * ss(0.75f, 1, fabsf(dy) / w); o[4] = 0; o[5] = 0.8f;
}
/** 细长的胳膊：从肩往下，肘、腕、长爪 */
static float marm(V p) {
    SOLID; V a = v3(0, 0, 0), b = v3(-0.10f, -1.55f, 0.05f), c = v3(0, -3.0f, 0); (void) c; float u = caps(p, a, b, 0.16f, 0.085f); u -= 0.02f * ss(0.4f, 1, sinf(p.y * 14)); PUT(u, 0, 0, 0); PUT(ell(sub(p, b), v3(0.13f, 0.17f, 0.13f)), 0, 0, 1); PUT(ell(p, v3(0.24f, 0.30f, 0.22f)), 1, 0, 0); PUT(horn(p, v3(0, -0.10f, 0), v3(0.14f, 0.3f, 0), v3(0.40f, 0.42f, 0), 0.10f, 3, 0), 0, 0, 1); DONE(0.8f);
}
/** 前翅：从原点往右上张开 */
static float lobe(float a, float *k, int n, float (*tab)[2]) { (void) k; for (int i = 0; i + 1 < n; i++) if (a <= tab[i + 1][0]) return mixf(tab[i][1], tab[i + 1][1], ss(0, 1, (a - tab[i][0]) / (tab[i + 1][0] - tab[i][0]))); return tab[n - 1][1]; }
static void moth(float x, float y, float *o, int fore) {
    static float F[][2] = {{-0.62f, 0.4f}, {-0.50f, 4.3f}, {-0.30f, 5.0f}, {0.05f, 5.3f}, {0.42f, 6.4f}, {0.74f, 8.3f}, {0.86f, 8.0f}, {0.96f, 5.4f}, {1.10f, 3.0f}, {1.20f, 0.6f}}, H[][2] = {{-1.72f, 0.5f}, {-1.60f, 6.3f}, {-1.50f, 9.4f}, {-1.40f, 9.0f}, {-1.28f, 5.2f}, {-1.00f, 4.7f}, {-0.6f, 5.2f}, {-0.2f, 5.0f}, {0.15f, 4.2f}, {0.38f, 0.6f}};
    float a = atan2f(y, x), r = len(v3(x, y, 0)), R = fore ? lobe(a, 0, 10, F) : lobe(a, 0, 10, H); float n1 = noise(v3(a * 6, r * 0.7f, fore), 0); R *= 1 + 0.018f * sinf(a * 46) + 0.03f * n1; float lo = fore ? -0.60f : -1.71f, hi = fore ? 1.18f : 0.36f; if (a < lo || a > hi || r > R || r < 0.02f) return; float u = r / R;
    if (!fore && u > 0.92f && a > -0.9f) { float b = 0.03f * fabsf(sinf(a * 23)); if (u > 1 - b) return; }
    // 翅脉：从根上散出去，走到半路分叉
    float av = (a - lo) / (hi - lo) * (fore ? 9 : 10) + 0.35f * noise(v3(r * 0.5f, a * 2, 2), 0), fv = av - floorf(av), d1 = fabsf(fv - 0.5f) * r * (hi - lo) / (fore ? 9 : 10), split = ss(0.52f, 0.60f, u), d2 = fabsf(fabsf(fv - 0.5f) - 0.26f * split * ss(0.5f, 0.9f, u)) * r * (hi - lo) / (fore ? 9 : 10); float vein = ss(0.050f, 0.012f, u > 0.52f ? minf(d2, d1 + (split) * 0.10f) : d1) * ss(0.0f, 0.10f, u);
    float cross = ss(0.05f, 0.015f, fabsf(u - 0.53f - 0.05f * sinf(av * 3.1f)) * R * 0.8f); vein = maxf(vein, cross * 0.8f);
    float grain = noise(v3(x * 26, y * 26, 0), 0) * 0.5f + noise(v3(a * 160, r * 5, 3), 0) * 0.5f, pud = 0.055f * sinf(clampf(fv, 0, 1) * 3.14159f);
    float wav1 = fabsf(u - 0.80f - 0.025f * sinf(av * 6.283f) - 0.02f * n1), wav2 = fabsf(u - 0.865f - 0.022f * sinf(av * 6.283f)), band = maxf(ss(0.020f, 0.008f, wav1), ss(0.011f, 0.004f, wav2)); float rimm = ss(0.955f, 0.985f, u); if (!fore && a < -1.2f) band *= ss(0.75f, 0.5f, u);
    // 眼斑
    float ea = fore ? 0.30f : -0.52f, er = fore ? 3.35f : 2.75f, ew = fore ? 0.98f : 0.80f; V e = v3((x - er * cosf(ea)), (y - er * sinf(ea)), 0); float ed = len(v3(e.x * cosf(ea) + e.y * sinf(ea), (-e.x * sinf(ea) + e.y * cosf(ea)) * 1.12f, 0)) / ew; float ring = ss(1.0f, 0.96f, ed), gold = ss(0.95f, 0.90f, ed) * ss(0.74f, 0.79f, ed), dark = ss(0.76f, 0.72f, ed), iris = ss(0.56f, 0.50f, ed) * ss(0.22f, 0.27f, ed), ray = 0.6f + 0.4f * sinf(atan2f(e.y, e.x) * 26), pupil = ss(0.18f, 0.13f, ed);
    float light = clampf(ss(0.10f, 0.62f, u) * (1.0f - 0.75f * ss(0.70f, 0.84f, u)) + 0.18f * n1 + 0.20f * ss(0.86f, 0.93f, u), 0, 1); light = mixf(light, 0.08f, ring); light = mixf(light, 0, vein * 0.85f); if (!fore && a < -1.2f) light = mixf(light, 0.75f, ss(0.5f, 0.8f, u) * (1 - vein));
    o[0] = pud * (1 - ring) + 0.035f * vein + 0.012f * grain + 0.05f * gold - 0.03f * dark + 0.02f * band + 0.03f * ss(0.93f, 1.0f, u); o[1] = ss(0, 0.012f, 1 - u); o[2] = light; o[3] = clampf(iris * ray + pupil * 0.9f + 0.55f * rimm * (0.5f + 0.5f * sinf(av * 6.283f)), 0, 1); o[4] = clampf(maxf(maxf(gold, band * 0.9f), vein * ss(0.30f, 0.05f, u)), 0, 1); o[5] = clampf(0.62f + 0.30f * u + 0.10f * grain - 0.25f * vein, 0, 1);
}
static void wfore(float x, float y, float *o) { moth(x, y, o, 1); }
static void whind(float x, float y, float *o) { moth(x, y, o, 0); }

// ---------------------------------------------------------------- 骸
/** 头骨：原点在颈上，吻朝左伸出去 */
static float skull(V p0) {
    V p = roty(p0, -0.42f), m = mir(p); SOLID;
    float a = ell(sub(p, v3(-0.62f, 0.50f, 0)), v3(0.98f, 0.60f, 0.66f)), t; V s0 = p; s0.z *= 0.80f; float sn = bez(s0, v3(-1.1f, 0.42f, 0), v3(-2.4f, 0.52f, 0), v3(-3.55f, 0.06f, 0), 0.46f, 0.20f, 10, &t); a = smin(a, sn, 0.30f); a = smax(a, -(p.y + 0.12f - 0.02f * p.x), 0.06f); // 上颌底下是平的
    a = smin(a, bez(m, v3(-0.75f, 0.92f, 0.34f), v3(-1.5f, 1.02f, 0.44f), v3(-2.3f, 0.60f, 0.24f), 0.15f, 0.07f, 8, 0), 0.10f); // 眉脊一直连到鼻梁
    a = smin(a, bez(m, v3(-0.10f, 0.16f, 0.55f), v3(-0.9f, -0.10f, 0.86f), v3(-1.9f, 0.12f, 0.42f), 0.12f, 0.09f, 8, 0), 0.08f); // 颧弓
    V e = sub(m, v3(-1.18f, 0.52f, 0.50f)); float so = ell(rotz(e, 0.25f), v3(0.36f, 0.23f, 0.34f)); a = smax(a, -so, 0.06f); float so2 = ell(sub(m, v3(-0.45f, 0.42f, 0.66f)), v3(0.30f, 0.22f, 0.24f)); a = smax(a, -so2, 0.06f); // 眼窝、颞孔
    a = smax(a, -ell(rotz(sub(m, v3(-2.35f, 0.38f, 0.42f)), 0.1f), v3(0.42f, 0.12f, 0.20f)), 0.05f); a = smax(a, -ell(rotz(sub(m, v3(-3.32f, 0.20f, 0.17f)), -0.5f), v3(0.17f, 0.075f, 0.10f)), 0.03f);
    if (a < 0.3f) { float cr = crackle(p, 1.15f, 0.035f) * ss(-0.1f, 0.3f, noise(mul(p, 0.8f), 0) + 0.15f); a += 0.030f * cr + 0.035f * fbm(mul(p, 2.6f), 5) + 0.012f * noise(v3(p.x * 4, p.y * 22, p.z * 22), 0); PUT(a, 0, cr * 0.75f * ss(-1.6f, -0.2f, p.x), 0); } else PUT(a, 0, 0, 0);
    PUT(ell(sub(m, v3(-1.14f, 0.50f, 0.36f)), v3(0.16f, 0.13f, 0.14f)), 0, 1, 0); PUT(ell(sub(p, v3(-0.6f, 0.36f, 0)), v3(0.72f, 0.34f, 0.40f)), 0, 1, 0);
    for (int i = 0; i < 11; i++) { float u = i / 10.0f, x = -3.52f + 2.45f * u, z = 0.10f + 0.36f * ss(0, 0.9f, u), l = (i == 1 || i == 3 ? 0.62f : 0.32f + 0.10f * h1(i, 3, 3)) * (1 - 0.35f * u); PUT(bez(m, v3(x, 0.02f, z), v3(x - 0.02f, -0.14f - l * 0.4f, z + 0.05f), v3(x + 0.10f, -0.10f - l, z + 0.01f), 0.085f, 0.008f, 4, 0), 0, 0, 0); }
    PUT(horn(m, v3(-0.30f, 0.96f, 0.36f), v3(0.95f, 1.75f, 0.92f), v3(2.55f, 1.05f, 1.02f), 0.25f, 17, &t), 0.75f, 0.7f * ss(0.82f, 1, t), ss(0.10f, 0.07f, t)); PUT(horn(m, v3(0.02f, 0.62f, 0.56f), v3(0.85f, 0.85f, 1.05f), v3(1.65f, 0.10f, 1.05f), 0.17f, 12, &t), 0.75f, 0.7f * ss(0.82f, 1, t), 0); PUT(horn(m, v3(-0.05f, 0.12f, 0.58f), v3(0.42f, -0.05f, 0.86f), v3(0.80f, -0.52f, 0.80f), 0.12f, 8, &t), 0.75f, 0, 0);
    for (int i = 0; i < 5; i++) { float x = -0.35f - 0.52f * i; PUT(horn(p, v3(x, 1.02f - 0.10f * i, 0), v3(x + 0.12f, 1.35f - 0.14f * i, 0), v3(x + 0.48f, 1.58f - 0.19f * i, 0), 0.11f - 0.012f * i, 3, &t), 0.6f, 0.6f * ss(0.8f, 1, t), 0); } PUT(horn(p, v3(-3.25f, 0.24f, 0), v3(-3.45f, 0.55f, 0), v3(-3.10f, 0.98f, 0), 0.14f, 6, &t), 0.7f, 0.6f * ss(0.8f, 1, t), 0);
    DONE(0.62f);
}
static float jaw(V p0) { // 下颌：原点在关节上
    V p = roty(p0, -0.42f), m = mir(p); SOLID; float a = bez(m, v3(0.02f, 0.05f, 0.52f), v3(-0.75f, -0.62f, 0.50f), v3(-2.75f, -0.10f, 0.13f), 0.16f, 0.11f, 10, 0); a = smin(a, caps(p, v3(-2.55f, -0.16f, 0), v3(-2.85f, -0.04f, 0), 0.17f, 0.13f), 0.12f); a = smin(a, bez(m, v3(-0.40f, -0.34f, 0.52f), v3(-0.10f, -0.66f, 0.55f), v3(0.22f, -0.72f, 0.52f), 0.12f, 0.03f, 5, 0), 0.08f); a += 0.03f * fbm(mul(p, 2.8f), 4); PUT(a, 0, 0, 0);
    for (int i = 0; i < 10; i++) { float u = i / 9.0f, x = -2.82f + 2.05f * u, z = 0.11f + 0.34f * ss(0, 0.9f, u), y = -0.05f - 0.24f * sinf(u * 2.6f), l = (i == 1 || i == 2 ? 0.55f : 0.28f + 0.1f * h1(i, 7, 7)) * (1 - 0.35f * u); PUT(bez(m, v3(x, y, z), v3(x - 0.03f, y + l * 0.55f, z + 0.03f), v3(x + 0.07f, y + 0.08f + l, z), 0.075f, 0.008f, 4, 0), 0, 0, 0); } PUT(horn(p, v3(-2.6f, -0.24f, 0), v3(-2.75f, -0.5f, 0), v3(-2.45f, -0.82f, 0), 0.10f, 4, 0), 0.7f, 0, 0); DONE(0.68f);
}
/** 一节脊椎连着一对肋：前面的肋在外 */
static float vert(V p0) {
    V p = roty(p0, -0.30f), m = mir(p); SOLID; float a = len(v3(0, p.y, p.z)) - 0.34f - 0.09f * powf(fabsf(p.x) / 0.42f, 2); a = smax(a, fabsf(p.x) - 0.42f, 0.05f); a = smin(a, caps(m, v3(0, 0.10f, 0.25f), v3(0.10f, 0.18f, 0.66f), 0.13f, 0.08f), 0.10f); a += 0.035f * fbm(mul(p, 3), 4); PUT(a, 0, ss(0.08f, 0.02f, fabsf(fabsf(p.x) - 0.40f)) * 0.0f, 0);
    float t, sp = bez(p, v3(0, 0.26f, 0), v3(0.16f, 0.95f, 0), v3(0.82f, 1.62f, 0), 0.17f, 0.02f, 9, &t); PUT(sp + 0.02f * noise(mul(p, 5), 0), 0, 0.65f * ss(0.70f, 1, t), 0); PUT(ell(sub(p, v3(0.02f, 0, 0)), v3(0.50f, 0.20f, 0.20f)), 0, 1, 0);
    float rb = bez(m, v3(0.02f, 0.06f, 0.30f), v3(0.35f, -0.35f, 1.75f), v3(-0.10f, -2.35f, 0.55f), 0.135f, 0.035f, 14, &t); PUT(rb + 0.02f * noise(mul(p, 4), 0), 0, 0.5f * ss(0.80f, 1, t), 0); DONE(0.7f);
}
/** 尾刃 */
static float tailb(V p) {
    SOLID; float t, s = bez(p, v3(0, 0, 0), v3(0.8f, 0.10f, 0), v3(1.5f, 0, 0), 0.22f, 0.16f, 6, &t) - 0.03f * sinf(p.x * 14); PUT(s, 0, 0, 0); V c = sub(p, v3(2.55f, -1.55f, 0)); float ro = len(v3(c.x * 0.80f, c.y, 0)) - 2.15f, ri = len(v3((c.x + 0.05f) * 0.80f, c.y + 0.62f, 0)) - 2.02f, b = maxf(maxf(ro, -ri), 1.1f - p.x); b = maxf(b, ro + 0.05f - 0.10f * fabsf(sinf(p.x * 7))); b = maxf(b, fabsf(p.z) - 0.012f - 0.10f * ss(0, 0.4f, ri)) * 0.8f; PUT(b, 0.0f, ss(0.10f, 0.02f, ri) * 0.7f, 0); for (int i = 0; i < 3; i++) PUT(horn(p, v3(0.35f + 0.42f * i, 0.12f, 0), v3(0.35f + 0.42f * i, 0.5f, 0), v3(0.75f + 0.45f * i, 0.78f, 0), 0.10f, 3, 0), 0.6f, 0, 0); DONE(0.7f);
}

// ---------------------------------------------------------------- 天环：一张脸、两只手、一圈刃
static float mask(V p0) {
    V p = roty(p0, -0.52f); SOLID; float K = 2.45f; V f = mul(p, 1 / K); float open, a = face(f, &open, 0.55f) * K; float back = p.x - 0.55f; a = smax(a, back, 0.1f); // 只有半张壳
    if (a < 0.5f) { float cr = crackle(add(p, v3(7, 2, 5)), 0.62f, 0.022f) * ss(0.0f, 0.35f, noise(mul(add(p, v3(3, 9, 1)), 0.55f), 0) + 0.22f); float brow = ss(0.05f, 0.02f, fabsf(len(v3(0, f.y - 0.62f, f.z * 0.9f)) - 0.16f)) * (f.x < 0); float tear = ss(0.035f, 0.015f, fabsf(mir(f).z - 0.30f)) * ss(-0.06f, -0.14f, f.y) * ss(-0.95f, -0.80f, f.y) * (f.x < 0); a += 0.05f * cr - 0.02f * brow + 0.03f * tear + 0.03f * fbm(mul(p, 1.6f), 5); PUT(a, 0, cr * 0.95f, maxf(brow, tear)); } else PUT(a, 0, 0, 0); PUT(a + 0.16f, 1, 1, 0);
    // 冠：一圈宽箍，上头立着七片光芒
    float band = maxf(fabsf(len(v3((p.x - 0.10f) * 1.02f, 0, p.z * 0.98f)) - 1.55f) - 0.09f, fabsf(p.y - 1.62f - 0.12f * p.x) - 0.24f); band = maxf(band, back); float gr = ss(0.05f, 0.02f, fabsf(fabsf(p.y - 1.62f - 0.12f * p.x) - 0.14f)); PUT(band + 0.02f * gr, 0, 0, 1); for (int i = -3; i <= 3; i++) { float an = 3.14159f + i * 0.40f; V b = v3(0.10f + 1.50f * cosf(an), 1.80f, 1.55f * sinf(an)), e = add(b, v3(-0.10f + 0.12f * abs(i), 1.55f - 0.26f * abs(i), 0.42f * i * 0.5f)); V q = sub(p, b), d2 = sub(e, b); float h = clampf(dot(q, d2) / dot(d2, d2), 0, 1); V r = sub(q, mul(d2, h)); float w = 0.21f * (1 - h) * (1 + 1.2f * h) + 0.012f; float sp = maxf(len(r) - w, fabsf(r.x * cosf(an) + r.z * sinf(an)) - 0.05f); PUT(sp * 0.8f, 0, ss(0.05f, 0.02f, len(r)) * ss(0.9f, 0.5f, h) * 0.9f, 1); } PUT(len(sub(p, v3(-1.52f, 1.62f, 0))) - 0.19f, 0, 1, 0);
    for (int s = -1; s <= 1; s += 2) { V q = sub(p, v3(0.18f, -0.55f, 1.55f * s)); float r = len(v3(len(v3(q.x, q.y, 0)) - 0.34f, q.z, 0)) - 0.07f; PUT(r, 0, 0, 1); PUT(caps(q, v3(0, -0.36f, 0), v3(0, -1.25f, 0), 0.05f, 0.09f), 0, 0, 1); PUT(ell(sub(q, v3(0, -1.42f, 0)), v3(0.12f, 0.24f, 0.12f)), 0, 0.9f, 0); }
    DONE(0.62f);
}
/** 手：掌心朝观众，指头朝上；curl 是每根指头每个关节弯多少 */
typedef struct { float curl[5], spread, thumb; } Hand;
static float hand(V p, const Hand *H, float *o3, float *oh, float *ot) {
    SOLID; float pl = box(sub(p, v3(0, 0.95f, 0)), v3(0.86f, 0.88f, 0.30f), 0.26f); pl = smin(pl, ell(sub(p, v3(0.52f, 0.55f, 0.16f)), v3(0.42f, 0.62f, 0.32f)), 0.2f); pl = smin(pl, caps(p, v3(0, 0.30f, 0), v3(0, -0.30f, 0), 0.62f, 0.52f), 0.25f); // 掌
    float ln = 9; ln = minf(ln, fabsf(len(v3(p.x - 0.95f, p.y - 0.30f, 0)) - 0.78f)); ln = minf(ln, fabsf(p.y - 1.28f + 0.25f * p.x * p.x)); float g = ss(0.05f, 0.015f, ln) * (p.z > 0.1f); float cr = crackle(add(p, v3(2, 7, 3)), 0.95f, 0.030f) * ss(0.9f, -0.1f, p.y); if (pl < 0.3f) pl += 0.03f * g + 0.04f * cr + 0.02f * fbm(mul(p, 2.2f), 4); PUT(pl, 0, cr * 0.9f, 0); float ey = len(v3(p.x, p.y - 0.92f, 0)); PUT(maxf(fabsf(ey - 0.30f) - 0.035f, fabsf(p.z - 0.29f) - 0.05f), 0, 0, 1); PUT(ell(sub(p, v3(0, 0.92f, 0.22f)), v3(0.24f, 0.13f, 0.13f)), 0, 1, 0); // 掌心一只眼
    for (int i = 0; i < 4; i++) { float x = -0.66f + 0.44f * i, l = (i == 1 || i == 2 ? 1 : i == 0 ? 0.88f : 0.76f), sp = (i - 1.5f) * H->spread, c = H->curl[i]; V b = v3(x, 1.76f - 0.06f * abs(i * 2 - 3) * 0.5f, 0); V q = rotz(sub(p, b), sp); float r = 0.215f; for (int k = 0; k < 3; k++) { q = rotx(q, c); float L = (k == 0 ? 0.78f : k == 1 ? 0.56f : 0.42f) * l, sg = caps(q, v3(0, 0.05f, 0), v3(0, L, 0), r, r * 0.88f); sg += 0.012f * fbm(mul(q, 4), 3); PUT(sg, 0, 0, 0); float rg = maxf(len(v3(q.x, 0, q.z)) - r * 1.13f, fabsf(q.y - (k == 0 ? L * 0.52f : L)) - (k == 0 ? 0.085f : 0.035f)); PUT(rg, 0, 0, 1); if (k == 2) { float cl = bez(q, v3(0, L, -0.04f), v3(0, L + 0.32f, -0.04f), v3(0, L + 0.55f, 0.14f), 0.155f, 0.012f, 6, 0); PUT(cl, 0, 0, 1); } q = sub(q, v3(0, L, 0)); r *= 0.90f; } }
    { V q = rotz(sub(p, v3(0.72f, 0.42f, 0.12f)), H->thumb); float r = 0.25f; for (int k = 0; k < 2; k++) { q = rotx(q, H->curl[4]); if (k) q = rotz(q, -0.25f); float L = k ? 0.52f : 0.80f; PUT(caps(q, v3(0, 0, 0), v3(0, L, 0), r, r * 0.86f), 0, 0, 0); PUT(maxf(len(v3(q.x, 0, q.z)) - r * 1.10f, fabsf(q.y - L * (k ? 1 : 0.55f)) - 0.05f), 0, 0, 1); if (k) PUT(bez(q, v3(0, L, -0.04f), v3(0, L + 0.28f, -0.04f), v3(0, L + 0.46f, 0.12f), 0.16f, 0.012f, 5, 0), 0, 0, 1); q = sub(q, v3(0, L, 0)); r *= 0.9f; } }
    float cf = maxf(fabsf(len(v3(p.x, 0, p.z * 1.15f)) - 0.70f + 0.14f * (p.y + 0.4f)) - 0.07f, fabsf(p.y + 0.42f) - 0.34f); float an = atan2f(p.z, p.x), et = maxf(ss(0.05f, 0.02f, fabsf(fabsf(p.y + 0.42f) - 0.24f)), 0) ; cf -= 0.03f * et + 0.02f * (sinf(an * 12) > 0) * (fabsf(p.y + 0.42f) < 0.18f); PUT(cf, 0, 0, 1); // 镯
    float brk = caps(p, v3(0, -0.7f, 0), v3(0.05f, -1.25f, 0), 0.50f, 0.34f) + 0.16f * noise(mul(p, 2.8f), 0); PUT(brk, 1, crackle(p, 1.6f, 0.10f), 0); for (int i = 0; i < 5; i++) { V c = v3(0.36f * (h1(i, 1, 1) - 0.5f) * 2, -1.42f - 0.22f * i, 0.2f * (h1(i, 2, 1) - 0.5f)); PUT(box(rotz(sub(p, c), i * 1.3f), v3(0.13f - 0.015f * i, 0.09f, 0.10f), 0.02f), 1, 0.35f, 0); } // 断口：烧着，掉着碎块
    *o3 = th; *oh = ht; *ot = tr; return d;
}
static const Hand PALM = {{0.10f, 0.06f, 0.08f, 0.14f, 0.12f}, 0.14f, 0.85f}, FIST = {{1.42f, 1.46f, 1.44f, 1.40f, 0.75f}, 0.0f, 0.62f}, FLICK = {{0.10f, 1.05f, 1.25f, 1.35f, 0.62f}, 0.06f, 0.45f}, GRASP = {{0.42f, 0.38f, 0.40f, 0.46f, 0.40f}, 0.16f, 0.95f};
#define HAND(nm, H, R) static float nm(V p0) { V p = p0; R; float d = hand(p, &H, &TH, &HT, &TR); DK = 0.62f; return d * 0.62f; }
HAND(palm, PALM, p = roty(p, 0.42f))
HAND(fist, FIST, p = roty(rotz(p, 0.0f), 1.15f))
HAND(flick, FLICK, p = roty(p, 1.05f))
HAND(grasp, GRASP, p = roty(p, -0.95f))
/** 光轮上的一片刃：尖朝上 */
static float blade(V p) { SOLID; float w = 0.42f * ss(-0.35f, 0.5f, p.y) * (1 - 0.92f * ss(0.4f, 3.1f, p.y)) + 0.05f; float a = maxf(fabsf(p.x) - w, maxf(-p.y - 0.3f, p.y - 3.1f)); a = maxf(a, fabsf(p.z) + 0.24f * fabsf(p.x) - 0.12f) * 0.8f; float ln = ss(0.045f, 0.015f, fabsf(p.x)) * ss(0.35f, 0.6f, p.y), e = ss(0.10f, 0.05f, w - fabsf(p.x)); a += 0.02f * ln; PUT(a, 0, ln, e); PUT(ell(sub(p, v3(0, 0.02f, 0)), v3(0.30f, 0.24f, 0.17f)), 0, 0, 1); PUT(len(sub(p, v3(0, 0.02f, 0.14f))) - 0.11f, 0, 1, 0); DONE(0.75f); }
/** 光轮的一段：半径 6，三十度，弦朝下 */
static float seg(V p) { SOLID; V q = v3(p.x, p.y + 6, 0); float r = len(q), a = atan2f(q.x, q.y); float b = maxf(maxf(fabsf(r - 6) - 0.26f, fabsf(p.z) - 0.15f), (fabsf(a) - 0.2618f) * 6); float l1 = ss(0.03f, 0.01f, fabsf(fabsf(r - 6) - 0.17f)), nt = sinf(a * 6 * 7); b += 0.02f * l1 + 0.02f * (nt > 0.2f) * (fabsf(r - 6) < 0.11f); PUT(b, (fabsf(r - 6) < 0.13f) * 0.8f, (nt > 0.2f) * (fabsf(r - 6) < 0.10f) * 0.85f, fabsf(r - 6) > 0.13f); PUT(maxf(len(v3(q.x - 6 * sinf(-0.2618f), q.y - 6 * cosf(0.2618f), 0)) - 0.36f, fabsf(p.z) - 0.2f), 0, 0, 1); DONE(0.8f); }

int main(int n, char **a) {
    if (getenv("QUICK")) { SCALE = atof(getenv("QUICK")); FINE = getenv("FINE") ? atoi(getenv("FINE")) : 1; }
#define DO(name) if (n < 2 || strstr(a[1], name))
    DO("mbody") cast(mbody, -1.45f, 1.55f, -1.25f, 2.75f, 1.6f, 1.6f, 0.9f, 0.18f, "m_body");
    DO("abdo") cast(abdo, -0.85f, 0.85f, -4.7f, 0.05f, 0.9f, 0.9f, 0.9f, 0.2f, "m_abdo");
    DO("ant") press(ant, -0.05f, 3.45f, -0.75f, 1.2f, 1.0f, "m_ant");
    DO("marm") cast(marm, -0.4f, 0.55f, -1.85f, 0.55f, 0.5f, 0.5f, 0.9f, 0.2f, "m_arm");
    DO("mwing") { float k = SCALE; SCALE *= 0.92f; press(wfore, -0.15f, 6.7f, -2.75f, 6.5f, 1.0f, "m_fore"); press(whind, -0.95f, 5.2f, -9.45f, 1.7f, 1.0f, "m_hind"); SCALE = k; }
    DO("skull") cast(skull, -3.95f, 2.75f, -1.0f, 2.1f, 1.5f, 1.5f, 0.9f, 0.28f, "s_skull");
    DO("jaw") cast(jaw, -3.15f, 0.6f, -1.1f, 0.85f, 1.0f, 1.0f, 0.9f, 0.24f, "s_jaw");
    DO("vert") cast(vert, -0.85f, 1.15f, -2.6f, 1.75f, 1.6f, 1.6f, 0.9f, 0.28f, "s_vert");
    DO("tailb") cast(tailb, -0.35f, 5.4f, -1.75f, 0.95f, 0.5f, 0.5f, 0.9f, 0.2f, "s_tail");
    DO("mask") cast(mask, -2.45f, 2.35f, -3.35f, 3.55f, 2.2f, 2.2f, 0.9f, 0.40f, "c_mask");
    DO("palm") cast(palm, -1.95f, 2.15f, -2.55f, 4.35f, 1.8f, 1.8f, 0.9f, 0.30f, "c_palm");
    DO("fist") cast(fist, -1.75f, 1.75f, -2.55f, 3.0f, 2.2f, 2.2f, 0.9f, 0.30f, "c_fist");
    DO("flick") cast(flick, -2.2f, 1.95f, -2.55f, 4.2f, 2.4f, 2.4f, 0.9f, 0.30f, "c_flick");
    DO("grasp") cast(grasp, -2.4f, 1.95f, -2.55f, 4.0f, 2.4f, 2.4f, 0.9f, 0.30f, "c_grasp");
    DO("blade") cast(blade, -0.5f, 0.5f, -0.35f, 3.15f, 0.3f, 0.3f, 0.9f, 0.2f, "c_blade"); DO("seg") cast(seg, -1.95f, 1.95f, -0.7f, 0.45f, 0.3f, 0.3f, 0.9f, 0.2f, "c_seg");
    return 0;
}
