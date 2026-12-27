// 精英和小怪：戟卫、镰、浮灯、甲团、掠
#include "mon.h"

// ---------------------------------------------------------------- 破布：一长条，褶子竖着走，下摆烧得一缕一缕
static void rag(float x, float y, float *o) {
    float v = -y / 5.0f, w = 0.02f; if (v < -0.02f || v > 1) return; (void) w;
    float wave = noise(v3(v * 3.1f, 4.2f, 0), 0), edge = 0.98f - 0.30f * v + 0.10f * noise(v3(v * 9, x > 0 ? 3 : 8, 1), 0) - 0.05f * fabsf(noise(v3(v * 31, x > 0 ? 5 : 2, 1), 0)), u = x / 1.0f;
    float tail = 1.0f - 0.52f * powf(fabsf(noise(v3(x * 3.4f + 3, 1.5f, 2), 0)), 0.7f) - 0.12f * fabsf(noise(v3(x * 11, 7, 2), 0)) - 0.18f * u * u;
    float slit = 9; for (int i = 0; i < 4; i++) { float cx = -0.62f + 0.42f * i + 0.12f * noise(v3(v * 3, i * 5.0f, 0), 0), top = 0.50f + 0.24f * h1(i, 5, 1), ww = 0.20f * ss(top, 1.05f, v); if (v > top) slit = minf(slit, fabsf(x - cx) - ww); }
    float hole = 9; if (v > 0.35f) { float a, b, id; cells(v3(x * 2.2f, v * 7, 3), 0, &a, &b, &id); if (id > 0.72f) hole = a - 0.30f * ss(0.35f, 0.9f, v) * (id - 0.45f) * 1.8f; }
    float in = minf(minf(edge - fabsf(x), (tail - v) * 2.4f), minf(slit, hole)); if (in <= 0) return;
    float amp = 0.25f + 0.75f * ss(0, 0.5f, v), ph = x * 6.4f + 1.4f * wave + 1.1f * noise(v3(x * 1.2f, v * 2.4f, 5), 0), r = 1 - fabsf(sinf(ph)), f = r * r * 0.20f + 0.06f * sinf(ph * 2.3f + v * 5);
    o[0] = f * amp + 0.0022f * noise(v3(x * 30, y * 30, 0), 0) + 0.004f * noise(v3(x * 5, y * 22, 0), 0); o[1] = ss(0, 0.03f, in); o[2] = 1; o[3] = ss(0.10f, 0.0f, in) * ss(0.38f, 0.75f, v); o[4] = ss(0.055f, 0.02f, fabsf(v - 0.045f)) * 0.9f; o[5] = clampf(0.40f + 0.75f * r + 0.2f * (1 - amp), 0, 1) * mixf(1, 0.72f, v);
}

// ---------------------------------------------------------------- 戟卫
#define FACE(p) roty(p, -0.62f)
static float helm(V p0) {
    V p = FACE(p0), m = mir(p); SOLID;
    float a = ell(sub(p, v3(0.05f, 0.78f, 0)), v3(0.60f, 0.70f, 0.52f)); // 盔顶
    a = smin(a, ell(sub(p, v3(-0.24f, 0.42f, 0)), v3(0.40f, 0.52f, 0.40f)), 0.18f);
    a = smax(a, dot(sub(m, v3(-0.60f, 0.40f, 0)), norm(v3(-0.78f, 0.05f, 0.62f))) - 0.03f, 0.06f); // 面甲中间一道锋
    a = smin(a, bez(p, v3(-0.42f, 0.42f, 0), v3(-0.66f, 0.16f, 0), v3(-0.70f, -0.16f, 0), 0.22f, 0.05f, 6, 0), 0.12f); a = smax(a, -(p.y + 0.10f + 0.36f * p.x), 0.05f);
    float slit = maxf(fabsf(p.y - 0.62f - 0.62f * (m.z - 0.18f) + 0.02f) - 0.062f + 0.05f * (0.40f - m.z), maxf(0.05f - m.z, m.z - 0.44f)), eye = maxf(slit, p.x + 0.05f); // 斜挑着的眼缝
    float vents = 9; for (int i = 0; i < 3; i++) vents = minf(vents, maxf(maxf(fabsf(m.z - 0.13f - 0.10f * i) - 0.018f, fabsf(p.y - 0.26f + 0.05f * i) - 0.13f + 0.02f * i), p.x + 0.1f));
    float shell = maxf(maxf(a, -eye), -vents); shell += wear(p, 0.012f); float brow = ss(0.06f, 0.03f, fabsf(p.y - 0.90f - 0.55f * (m.z - 0.1f) + 0.25f * (p.x + 0.4f)));
    shell -= 0.028f * brow; float keel = ss(0.055f, 0.02f, m.z) * ss(0.2f, -0.1f, p.x); shell -= 0.02f * keel; PUT(shell, 0, 0, maxf(brow, keel * 0.8f));
    PUT(a + 0.07f, 0, 1, 0); // 缝里头是火
    float fin = maxf(fabsf(p.z) - 0.035f - 0.02f * ss(1.6f, 1.2f, p.y), len(v3(p.x - 0.14f, (p.y - 0.74f) * 0.86f, 0)) - 0.92f); fin = maxf(fin, -(len(v3(p.x - 0.14f, (p.y - 0.74f) * 0.86f, 0)) - 0.55f)); fin = maxf(fin, -p.x - 0.35f - 0.4f * (p.y - 1.2f)); fin = maxf(fin, 0.55f - p.y);
    PUT(fin + 0.025f * sinf(atan2f(p.y - 0.74f, p.x - 0.14f) * 26) * 0.5f, 0, 0, 0.75f);
    float t, h = horn(m, v3(0.02f, 1.00f, 0.42f), v3(0.72f, 1.10f, 1.10f), v3(0.26f, 2.45f, 0.98f), 0.185f, 13, &t); PUT(h, 0, 0.75f * ss(0.72f, 1.0f, t), ss(0.13f, 0.09f, t));
    for (int i = 0; i < 3; i++) { float y = -0.06f - 0.17f * i, r = 0.44f + 0.075f * i, l = maxf(fabsf(len(v3(p.x - 0.10f, 0, p.z * 1.06f)) - r + 0.28f * (p.y - y)) - 0.03f, fabsf(p.y - y) - 0.11f); PUT(l + wear(p, 0.01f), 0, 0, ss(-0.055f, -0.085f, p.y - y)); }
    DONE(0.72f);
}
static float chest(V p0) {
    V p = roty(p0, -0.50f), m = mir(p); SOLID;
    float a = ell(sub(p, v3(0.02f, 1.62f, 0)), v3(0.66f, 0.62f, 1.02f)); a = smin(a, ell(sub(m, v3(-0.30f, 1.42f, 0.36f)), v3(0.52f, 0.52f, 0.48f)), 0.16f); a = smin(a, caps(p, v3(0.04f, 0.10f, 0), v3(0.02f, 0.95f, 0), 0.40f, 0.44f), 0.34f);
    a = smax(a, dot(sub(m, v3(-0.80f, 1.45f, 0)), norm(v3(-0.86f, 0.10f, 0.50f))) - 0.04f, 0.08f);
    a = smax(a, p.y - 2.16f - 0.2f * m.z, 0.06f);
    if (a < 0.4f) {
        float lame = p.y < 0.86f ? 0.055f * (1 - (p.y * 4.4f - floorf(p.y * 4.4f))) : 0; a -= lame; // 腹甲一片压一片
        float bow = fabsf(len(v3(0, p.y - 1.50f, m.z - 0.42f)) - 0.40f), g = ss(0.045f, 0.015f, bow) * ss(0.1f, -0.2f, p.x); a += 0.030f * g; // 胸口两道弧
        float trim = maxf(ss(0.07f, 0.04f, fabsf(p.y - 0.90f - 0.35f * m.z)), ss(0.07f, 0.03f, fabsf(p.y - 2.02f - 0.2f * m.z))); a -= 0.03f * trim;
        float cr = crackle(add(p, v3(3, 0, 1)), 1.5f, 0.06f) * ss(0.95f, 0.2f, len(sub(p, v3(-0.75f, 1.35f, 0)))); a += 0.03f * cr;
        a += wear(p, 0.014f); PUT(a, 0, cr * 0.9f, trim);
    } else PUT(a, 0, 0, 0);
    float gem = len(v3(p.x + 0.80f, p.y - 1.42f, p.z)) - 0.15f; PUT(gem, 0, 1, 0); float rim = len(v3(len(v3(0, p.y - 1.42f, p.z)) - 0.20f, p.x + 0.78f, 0)) - 0.055f; PUT(rim, 0, 0, 1); // 胸口一炉火
    float neck = maxf(fabsf(len(v3(p.x - 0.02f, 0, p.z)) - 0.50f - 0.35f * (p.y - 2.1f)) - 0.045f, fabsf(p.y - 2.22f - 0.10f * p.x) - 0.17f); PUT(neck, 0, 0, ss(0.10f, 0.14f, p.y - 2.22f - 0.10f * p.x));
    float belt = maxf(fabsf(len(v3(p.x, 0, p.z)) - 0.52f) - 0.07f, fabsf(p.y - 0.04f) - 0.11f); PUT(belt - 0.02f * (sinf(atan2f(p.z, p.x) * 14) > 0.3f), 0, 0, 1);
    for (int i = 0; i < 5; i++) { float an = 3.14f + (i - 2) * 0.72f; V c = v3(cosf(an) * 0.58f, 0, sinf(an) * 0.58f), q = sub(p, c); float ca = cosf(an), sa = sinf(an), r = q.x * ca + q.z * sa, s = -q.x * sa + q.z * ca; float t = box(v3(r - 0.05f + 0.16f * (q.y + 0.1f), q.y + 0.46f, s), v3(0.035f, 0.42f, 0.27f - 0.12f * ss(-0.5f, -0.9f, q.y)), 0.02f); float e = ss(0.055f, 0.02f, minf(0.27f - fabsf(s), q.y + 0.88f)); PUT(t - 0.012f * e, 0, 0, e); } // 裙甲
    DONE(0.70f);
}
static float paul(V p0) {
    V p = rotz(roty(p0, -0.35f), 0.12f); SOLID;
    for (int i = 0; i < 4; i++) { float k = 1 - 0.09f * i; V q = v3(p.x, p.y + 0.24f * i, p.z); float s = fabsf(ell(q, v3(0.72f * k, 0.52f * k, 0.66f * k))) - 0.03f; float cut = -(q.y - (i ? -0.10f : -0.04f) + 0.10f * cosf(q.x * 4)); s = maxf(s, cut); float e = ss(0.10f, 0.05f, -cut); PUT(s - 0.012f * e + wear(p, 0.012f), 0, 0, e); }
    float t, a = horn(p, v3(0.10f, 0.42f, 0.10f), v3(0.40f, 0.95f, 0.10f), v3(0.02f, 1.42f, 0.0f), 0.15f, 7, &t); PUT(a, 0, 0.8f * ss(0.7f, 1, t), ss(0.16f, 0.1f, t)); a = horn(p, v3(-0.34f, 0.30f, 0.12f), v3(-0.34f, 0.72f, 0.14f), v3(-0.62f, 0.95f, 0.1f), 0.11f, 6, &t); PUT(a, 0, 0.8f * ss(0.7f, 1, t), 0); a = horn(p, v3(0.46f, 0.22f, 0.12f), v3(0.86f, 0.42f, 0.12f), v3(0.78f, 0.86f, 0.1f), 0.10f, 6, &t); PUT(a, 0, 0.8f * ss(0.7f, 1, t), 0);
    float boss = len(sub(p, v3(-0.05f, 0.10f, 0.62f))) - 0.13f; PUT(boss, 0, 0, 1); DONE(0.72f);
}
static float arm(V p) { // 上臂，从肩往下
    SOLID; float a = caps(p, v3(0, 0, 0), v3(0, -1.35f, 0), 0.25f, 0.20f); a -= 0.02f * sinf(p.y * 24); PUT(a, 0.0f, 0, 0); float pl = maxf(fabsf(caps(p, v3(0, -0.25f, 0), v3(0, -1.0f, 0), 0.32f, 0.27f)) - 0.025f, -p.z + 0.02f); pl = maxf(pl, maxf(-1.10f - p.y, p.y + 0.18f)); PUT(pl + wear(p, 0.01f), 0, 0, maxf(ss(-0.99f, -1.05f, p.y), ss(-0.27f, -0.22f, p.y))); DONE(0.75f);
}
static float fore(V p) { // 前臂和握紧的拳头，从肘往下
    SOLID; float a = caps(p, v3(0, 0, 0), v3(0, -1.0f, 0), 0.22f, 0.17f); PUT(a, 0, 0, 0);
    float r = mixf(0.36f, 0.22f, ss(0, -1.0f, p.y)), v = maxf(fabsf(len(v3(p.x, 0, p.z)) - r) - 0.03f, maxf(-0.98f - p.y, p.y - 0.10f + 0.35f * p.x)); float g = ss(0.03f, 0.01f, fabsf(fabsf(p.x + 0.02f) - 0.10f)) * ss(-0.9f, -0.7f, p.y); PUT(v + 0.018f * g + wear(p, 0.01f), 0, 0, maxf(ss(-0.88f, -0.94f, p.y), ss(-0.02f, 0.04f, p.y - 0.10f + 0.35f * p.x + 0.08f)));
    float t, h = horn(p, v3(0.22f, 0.0f, 0.05f), v3(0.62f, 0.10f, 0.05f), v3(0.86f, 0.52f, 0.0f), 0.13f, 7, &t); PUT(h, 0, 0.7f * ss(0.75f, 1, t), 0);
    float f = box(sub(p, v3(0, -1.20f, 0)), v3(0.20f, 0.19f, 0.20f), 0.09f); PUT(f, 0, 0, 0); for (int i = 0; i < 4; i++) { float y = -1.06f - 0.093f * i; PUT(caps(p, v3(-0.17f, y, 0.20f), v3(0.13f, y - 0.01f, 0.23f), 0.062f, 0.058f), 0, 0, 0); PUT(len(sub(p, v3(-0.18f, y, 0.17f))) - 0.068f, 0, 0, 0.9f); } PUT(caps(p, v3(0.14f, -1.03f, 0.10f), v3(-0.06f, -1.0f, 0.27f), 0.07f, 0.06f), 0, 0, 0); DONE(0.75f);
}
/** 戟：杆顺着 x，原点在前手握的地方；月牙刃朝下 */
static float glaive(V p) {
    SOLID; float s = len(v3(0, p.y, p.z)) - 0.075f; s = maxf(s, maxf(-2.9f - p.x, p.x - 4.5f)); float wrap = sinf(p.x * 22 + atan2f(p.z, p.y)); float gr = ss(-1.4f, -1.2f, p.x) * ss(1.3f, 1.1f, p.x); s -= 0.012f * wrap * gr; PUT(s, gr * 0.8f, 0, 0);
    for (int i = 0; i < 5; i++) { static const float X[5] = {-2.85f, -1.45f, 1.45f, 3.05f, 3.55f}; float r = maxf(len(v3(0, p.y, p.z)) - 0.125f, fabsf(p.x - X[i]) - (i == 3 ? 0.10f : 0.07f)); PUT(r, 0, 0, 1); }
    PUT(ell(sub(p, v3(-3.05f, 0, 0)), v3(0.24f, 0.12f, 0.12f)), 0, 0, 1);
    float q = len(v3(p.x - 3.05f, p.y + 0.02f, 0)), an = atan2f(-(p.y + 0.02f), p.x - 3.05f); (void) q; (void) an;
    V c = sub(p, v3(3.30f, 0.62f, 0)); float R = len(v3(c.x, c.y, 0)), outer = R - 2.05f, inner = len(v3(c.x, c.y - 0.86f, 0)) - 1.98f, moon = smax(outer, -inner, 0.015f); moon = maxf(moon, p.y + 0.12f); // 月牙
    float thick = 0.10f * ss(0.0f, -0.55f, outer) + 0.012f, bl = maxf(moon, fabsf(p.z) - thick) * 0.8f; float bevel = ss(0.03f, 0.012f, fabsf(outer + 0.26f)); float rune = ss(0.045f, 0.015f, fabsf(outer + 0.40f)) * (sinf(atan2f(c.y, c.x) * 30) > -0.2f ? 1 : 0); bl += 0.012f * bevel; PUT(bl, 1, rune, ss(-0.52f, -0.60f, p.y * 0 + outer) * 0.0f);
    float hold = box(sub(p, v3(3.30f, -0.30f, 0)), v3(0.30f, 0.26f, 0.13f), 0.05f); PUT(hold, 0, 0, 1); PUT(len(sub(p, v3(3.30f, -0.28f, 0.13f))) - 0.09f, 0, 1, 0);
    float tip = maxf(fabsf(p.y) * 0.96f + 0.20f * (p.x - 4.4f) - 0.22f * ss(3.6f, 4.1f, p.x), fabsf(p.z) + 0.09f * (p.x - 4.2f) - 0.07f); tip = maxf(tip, 3.62f - p.x); tip += 0.02f * ss(0.03f, 0.0f, fabsf(p.y)); PUT(tip * 0.85f, 1, ss(0.025f, 0.0f, fabsf(p.y)) * ss(5.3f, 4.4f, p.x) * 0.8f, 0);
    float t, hk = horn(p, v3(3.25f, 0.10f, 0), v3(3.25f, 0.72f, 0), v3(2.72f, 0.98f, 0), 0.12f, 5, &t); PUT(hk, 0.6f, 0, 0.4f); DONE(0.72f);
}

// ---------------------------------------------------------------- 镰：兜帽底下一张瓷面
static float hood(V p0) {
    V p = roty(p0, -0.66f), m = mir(p); SOLID;
    V q = p; q.x += 0.10f * noise(v3(p.x * 1.4f, p.y * 1.1f, p.z * 1.4f), 0); float peak = caps(q, v3(0.16f, 1.25f, 0), v3(1.00f, 1.90f, 0), 0.52f, 0.05f), s = smin(ell(sub(q, v3(0.10f, 0.72f, 0)), v3(0.86f, 0.98f, 0.76f)), peak, 0.35f); // 往后拖着尖
    s = smin(s, ell(sub(q, v3(0.20f, -0.42f, 0)), v3(1.05f, 0.62f, 1.10f)), 0.35f);
    float fold = 0.045f * sinf(atan2f(p.y - 0.4f, p.x - 0.5f) * 15 + 3 * noise(mul(p, 1.6f), 0)) + 0.03f * noise(mul(p, 4), 0); float hollow = ell(sub(q, v3(-0.72f, 0.60f, 0)), v3(0.98f, 0.80f, 0.53f)); float cl = smax(s + fold, -hollow, 0.06f); cl = maxf(cl, -p.y - 0.80f + 0.22f * fabsf(noise(v3(p.x * 5, 0, p.z * 5), 0)));
    float hem = ss(0.10f, 0.05f, fabsf(hollow)) * (s > -0.25f); PUT(cl, 1, 0, hem);
    // 瓷面：细长、没有嘴，一道竖裂
    V f = sub(p, v3(-0.18f, 0.56f, 0)); V g = mir(f); float a = ell(f, v3(0.40f, 0.66f, 0.42f)); a = smin(a, ell(sub(g, v3(-0.20f, -0.10f, 0.20f)), v3(0.16f, 0.26f, 0.16f)), 0.14f); a = smin(a, caps(f, v3(-0.36f, 0.24f, 0), v3(-0.46f, -0.14f, 0), 0.05f, 0.08f), 0.10f);
    float ey = ell(rotx(sub(g, v3(-0.36f, 0.10f, 0.20f)), -0.42f), v3(0.20f, 0.052f, 0.135f)); a = smax(a, -ey, 0.03f); float cr = ss(0.022f, 0.006f, fabsf(f.z - 0.06f - 0.05f * noise(v3(1, f.y * 5, 0), 0))) * ss(0.02f, 0.14f, f.y) * (f.x < 0); a += 0.03f * cr; float mk = ss(0.028f, 0.012f, fabsf(g.z - 0.20f - 0.03f * f.y)) * ss(-0.02f, -0.10f, f.y) * ss(-0.52f, -0.40f, f.y); PUT(a, 0, cr, mk); PUT(ell(sub(f, v3(0.06f, 0, 0)), v3(0.36f, 0.5f, 0.36f)), 0, 1, 0); (void) m;
    DONE(0.66f);
}
static float ribs(V p0) { // 胸腔：骨头外头缠着布
    V p = roty(p0, -0.55f), m = mir(p); SOLID; float sp = caps(p, v3(0.30f, -0.3f, 0), v3(0.22f, 2.0f, 0), 0.11f, 0.10f) - 0.035f * sinf(p.y * 17); PUT(sp, 0, 0, 0);
    for (int i = 0; i < 6; i++) { float y = 1.75f - 0.28f * i, r = 0.66f - 0.05f * abs(i - 2); float t, a = bez(m, v3(0.24f, y, 0.05f), v3(0.20f, y + 0.02f, r * 1.5f), v3(-0.50f, y - 0.24f, 0.20f), 0.062f, 0.045f, 9, &t); PUT(a, 0, 0, 0); }
    PUT(caps(p, v3(-0.52f, 1.62f, 0), v3(-0.46f, 0.55f, 0), 0.085f, 0.05f), 0, 0, 0); PUT(caps(m, v3(-0.36f, 1.86f, 0.05f), v3(0.02f, 1.98f, 0.92f), 0.08f, 0.10f), 0, 0, 0); PUT(ell(sub(p, v3(-0.06f, 1.12f, 0)), v3(0.24f, 0.34f, 0.24f)), 0, 1, 0);
    float w = ell(sub(p, v3(0.10f, 1.95f, 0)), v3(0.80f, 0.34f, 1.12f)) + 0.05f * sinf(p.y * 16 + p.x * 5 + 2 * noise(mul(p, 2), 0)); PUT(w, 1, 0, ss(0.04f, 0.01f, fabsf(p.y - 1.72f)) * 0.8f); DONE(0.7f);
}
/** 枯长的手，虚握着；从腕往下 */
static float claw(V p) {
    SOLID; float w = caps(p, v3(0.05f, 0.55f, 0), v3(0, -0.10f, 0), 0.085f, 0.10f); PUT(w, 0, 0, 0); PUT(maxf(fabsf(len(v3(p.x - 0.04f, 0, p.z)) - 0.15f) - 0.03f, fabsf(p.y - 0.28f) - 0.08f), 0, 0, 1); float pm = box(sub(p, v3(-0.02f, -0.30f, 0)), v3(0.17f, 0.22f, 0.08f), 0.07f); PUT(pm, 0, 0, 0);
    for (int i = 0; i < 4; i++) { float x = -0.16f + 0.105f * i, l = 0.40f - 0.05f * abs(i - 1), sp = (x + 0.02f) * 0.9f; V a = v3(x, -0.46f, 0.03f), b = v3(x + sp * 0.35f, -0.46f - l, 0.20f), c = v3(x + sp * 0.4f - 0.02f, -0.62f - l * 1.35f, 0.12f), e = v3(x + sp * 0.3f - 0.06f, -0.74f - l * 1.9f, -0.10f); PUT(caps(p, a, b, 0.058f, 0.045f), 0, 0, 0); PUT(len(sub(p, b)) - 0.062f, 0, 0, 0); PUT(caps(p, b, c, 0.045f, 0.038f), 0, 0, 0); PUT(caps(p, c, e, 0.045f, 0.008f), 0, 0.85f * ss(c.y, e.y, p.y), 0); }
    PUT(caps(p, v3(0.14f, -0.22f, 0.04f), v3(0.36f, -0.46f, 0.16f), 0.055f, 0.045f), 0, 0, 0); PUT(caps(p, v3(0.36f, -0.46f, 0.16f), v3(0.36f, -0.86f, 0.12f), 0.045f, 0.008f), 0, 0.85f * ss(-0.5f, -0.86f, p.y), 0); DONE(0.78f);
}
/** 大镰：杆顺着 x，刃往左下弯 */
static float scythe(V p) {
    SOLID; float t, s = bez(p, v3(-2.9f, 0.10f, 0), v3(0.2f, -0.34f, 0), v3(3.3f, 0.34f, 0), 0.085f, 0.075f, 16, &t); s -= 0.030f * powf(0.5f + 0.5f * sinf(t * 74), 3); PUT(s, 0, 0, 0); // 一节节脊骨似的杆
    for (int i = 0; i < 3; i++) { static const float X[3] = {0.05f, 0.42f, 0.90f}; float u = X[i], w = 1 - u; V c = v3(w * w * -2.9f + 2 * w * u * 0.2f + u * u * 3.3f, w * w * 0.10f + 2 * w * u * -0.34f + u * u * 0.34f, 0); PUT(ell(sub(p, c), v3(0.10f, 0.16f, 0.16f)), 0, 0, 1); }
    V c = sub(p, v3(1.10f, -2.05f, 0)); float ro = len(v3(c.x, c.y * 0.92f, 0)) - 3.12f, ri = len(v3(c.x + 0.42f, (c.y + 0.62f) * 0.92f, 0)) - 2.98f, bl = maxf(ro, -ri); float an = atan2f(c.y, c.x); bl = maxf(bl, p.x - 3.45f); bl = maxf(bl, -p.y - 1.9f); (void) an;
    float saw = ro + 0.05f - 0.09f * fabsf(sinf(an * 13)) * ss(0.5f, 1.3f, an); bl = maxf(bl, saw); float edge = -ri; float thick = 0.010f + 0.085f * ss(0.0f, 0.36f, -edge); float bb = maxf(bl, fabsf(p.z) - thick) * 0.8f; float line = ss(0.035f, 0.012f, fabsf(-edge - 0.22f)), rn = ss(0.05f, 0.02f, fabsf(ro + 0.17f)) * (sinf(an * 40) > 0 ? 1 : 0.0f); bb += 0.012f * line; PUT(bb, 1, maxf(rn, ss(0.05f, 0.0f, -edge) * 0.5f), 0);
    float hub = ell(sub(p, v3(3.05f, 0.26f, 0)), v3(0.36f, 0.30f, 0.20f)); PUT(hub + 0.03f * noise(mul(p, 6), 0), 0, 0, 1); PUT(len(sub(p, v3(3.02f, 0.24f, 0.17f))) - 0.11f, 0, 1, 0); float k = horn(p, v3(3.2f, 0.40f, 0), v3(3.72f, 0.72f, 0), v3(3.80f, 1.20f, 0), 0.13f, 7, &t); PUT(k, 0, 0.7f * ss(0.7f, 1, t), 0); DONE(0.68f);
}

// ---------------------------------------------------------------- 浮灯：一盏骨笼
static float lamp(V p0) {
    V p = roty(p0, -0.3f); SOLID; float an = atan2f(p.z, p.x), r = len(v3(p.x, 0, p.z));
    float cap = maxf(fabsf(r - 0.86f + 0.95f * powf(clampf((p.y - 0.62f) / 0.75f, 0, 1), 0.65f)) - 0.04f, maxf(0.56f - p.y, p.y - 1.36f)); cap -= 0.030f * powf(fabsf(cosf(an * 4)), 8); PUT(cap + wear(p, 0.01f), 0, 0, ss(0.70f, 0.64f, p.y)); // 顶盖
    PUT(ell(sub(p, v3(0, 1.38f, 0)), v3(0.14f, 0.12f, 0.14f)), 0, 0, 1); float ring = len(v3(len(v3(p.x, p.y - 1.66f, 0)) - 0.17f, p.z, 0)) - 0.042f; PUT(ring, 0, 0, 1);
    for (int i = 0; i < 6; i++) { float a = i * 1.0472f + 0.35f; V o = v3(cosf(a), 0, sinf(a)); float t, b = bez(p, add(mul(o, 0.72f), v3(0, 0.60f, 0)), add(mul(o, 1.10f), v3(0, -0.10f, 0)), add(mul(o, 0.34f), v3(0, -0.72f, 0)), 0.075f, 0.055f, 9, &t); PUT(b - 0.02f * sinf(t * 40) * 0.5f, 0, 0, 0); float h = horn(p, add(mul(o, 0.80f), v3(0, 0.66f, 0)), add(mul(o, 1.22f), v3(0, 0.76f, 0)), add(mul(o, 1.28f), v3(0, 1.18f, 0)), 0.085f, 4, &t); PUT(h, 0, 0.6f * ss(0.7f, 1, t), 0.3f); }
    float base = ell(sub(p, v3(0, -0.76f, 0)), v3(0.42f, 0.16f, 0.42f)); PUT(base, 0, 0, 1); float t, st = horn(p, v3(0, -0.84f, 0), v3(0.02f, -1.1f, 0), v3(0, -1.42f, 0), 0.15f, 5, &t); PUT(st, 0, ss(0.6f, 1, t), 0);
    DONE(0.7f);
}

// ---------------------------------------------------------------- 甲团：一片背甲、一个头
static float plate(V p0) {
    V p = rotx(p0, -0.62f); SOLID; float a = fabsf(ell(sub(p, v3(0, -0.10f, 0)), v3(0.46f, 0.46f, 0.80f))) - 0.045f; a = maxf(a, -p.y - 0.06f + 0.10f * cosf(p.z * 5)); float rib = 0.030f * powf(fabsf(cosf(p.z * 7.5f)), 6); a -= rib; float e = ss(0.11f, 0.05f, p.y + 0.06f - 0.10f * cosf(p.z * 5)), seam = 0; PUT(a + wear(p, 0.014f) + 0.02f * seam, 0, seam, e);
    float t; for (int i = -1; i <= 1; i++) { float h = horn(p, v3(0.02f, 0.32f - 0.10f * i * i, 0.36f * i), v3(0.10f, 0.62f, 0.44f * i), v3(0.44f, 0.94f - 0.26f * i * i, 0.52f * i), 0.12f - 0.03f * i * i, 5, &t); PUT(h, 0, 0.9f * ss(0.6f, 1, t), ss(0.16f, 0.1f, t)); } DONE(0.72f);
}
static float bug(V p0) {
    V p = roty(p0, -0.45f), m = mir(p); SOLID; float a = ell(p, v3(0.50f, 0.40f, 0.52f)); a = smin(a, ell(sub(p, v3(-0.40f, -0.08f, 0)), v3(0.30f, 0.24f, 0.30f)), 0.15f); float br = ss(0.05f, 0.02f, fabsf(p.y - 0.14f - 0.3f * (p.x + 0.4f))); a -= 0.025f * br; PUT(a + wear(p, 0.014f), 0, 0, br);
    float t; PUT(horn(p, v3(-0.42f, 0.18f, 0), v3(-0.92f, 0.36f, 0), v3(-0.94f, 1.02f, 0), 0.15f, 8, &t), 0, 0.8f * ss(0.7f, 1, t), 0); PUT(horn(m, v3(-0.46f, -0.18f, 0.18f), v3(-0.98f, -0.30f, 0.44f), v3(-1.06f, 0.06f, 0.06f), 0.10f, 5, &t), 0, 0.7f * ss(0.7f, 1, t), 0.5f); PUT(ell(sub(m, v3(-0.42f, 0.05f, 0.33f)), v3(0.10f, 0.06f, 0.08f)), 0, 1, 0); DONE(0.72f);
}

// ---------------------------------------------------------------- 掠：鸟骨面具，一身长羽
static float raven(V p0) {
    V p = roty(p0, -0.38f), m = mir(p); SOLID; float a = ell(sub(p, v3(0.55f, -0.02f, 0)), v3(0.98f, 0.42f, 0.40f)); a = smin(a, caps(p, v3(-0.35f, 0.16f, 0), v3(0.2f, 0.06f, 0), 0.27f, 0.36f), 0.2f); a = smin(a, caps(p, v3(1.2f, -0.02f, 0), v3(1.9f, 0.08f, 0), 0.24f, 0.08f), 0.2f); float f1, f2, id; cells(v3(p.x * 2.4f + 0.8f * fabsf(p.y), p.y * 5.6f, p.z * 5.6f), 0, &f1, &f2, &id); a += 0.075f * (f1 - 0.5f) - 0.012f * sinf(p.x * 46 + id * 6); PUT(a, 0, 0, 0);
    V q = sub(p, v3(-0.62f, 0.22f, 0)); V n = mir(q); float s = ell(q, v3(0.34f, 0.27f, 0.25f)); float t, bk = bez(q, v3(-0.18f, 0.02f, 0), v3(-0.62f, 0.10f, 0), v3(-1.04f, -0.26f, 0), 0.17f, 0.015f, 10, &t); s = smin(s, bk, 0.10f); float ey = ell(sub(n, v3(-0.10f, 0.05f, 0.24f)), v3(0.13f, 0.075f, 0.12f)); s = smax(s, -ey, 0.03f); float ln = ss(0.018f, 0.006f, fabsf(q.y + 0.02f + 0.10f * q.x * q.x * 1.2f + 0.02f)) * ss(-0.18f, -0.32f, q.x); s += 0.02f * ln; PUT(s + wear(q, 0.008f), 1, 0, ss(0.05f, 0.02f, fabsf(q.x - 0.16f)) * 0.9f); PUT(ell(sub(n, v3(-0.08f, 0.05f, 0.10f)), v3(0.16f, 0.10f, 0.10f)), 0, 1, 0); // 白骨面具
    for (int i = 0; i < 4; i++) { float h = bez(m, v3(-0.42f + 0.10f * i, 0.42f - 0.03f * i, 0.06f), v3(-0.1f + 0.12f * i, 0.70f - 0.06f * i, 0.10f), v3(0.34f + 0.16f * i, 0.72f - 0.10f * i, 0.12f), 0.07f, 0.01f, 7, &t); PUT(h, 0, 0, 0); } // 冠羽
    for (int i = 0; i < 3; i++) { V b = v3(0.62f - 0.10f * i, -0.62f, 0.22f); PUT(caps(m, v3(0.62f, -0.34f, 0.18f), b, 0.05f, 0.04f), 1, 0, 0.5f); PUT(horn(m, b, add(b, v3(-0.12f, -0.12f, 0.02f)), add(b, v3(-0.16f + 0.05f * i, -0.34f, 0)), 0.05f, 2, &t), 1, 0.5f * ss(0.6f, 1, t), 0); } DONE(0.68f);
}
/** 一片羽毛盖在一堆羽毛上：px 沿羽轴、py 横着 */
static int feather(float x, float y, float bx, float by, float an, float l, float w, float *o, float lift, float hot) {
    float c = cosf(an), s = sinf(an), u = ((x - bx) * c + (y - by) * s) / l, v = (-(x - bx) * s + (y - by) * c); if (u < 0 || u > 1) return 0; v += 0.10f * l * u * u * 0.6f; float ww = w * (0.55f + 0.45f * ss(0, 0.35f, u)) * sqrtf(maxf(0, 1 - powf(u, 7))) * (1 - 0.10f * ss(0.55f, 0.6f, u) * (v > 0)); float q = v / ww; if (fabsf(q) > 1) return 0; float barb = sinf((u * l * 1.0f - fabsf(v) * 0.9f) * 90) * 0.5f + 0.5f, split = ss(0.10f, 0.0f, fabsf(q - 0.55f + 0.3f * u) ) * ss(0.35f, 0.6f, u) * 0.6f;
    o[0] = lift + 0.055f * (1 - q * q) + 0.030f * ss(0.12f, 0.0f, fabsf(q)) + 0.006f * barb - 0.03f * split; o[1] = 1; o[2] = 0.0f; o[3] = hot * ss(0.72f, 1.0f, u); o[4] = ss(0.10f, 0.04f, fabsf(q)) * 0.75f * (1 - u); o[5] = clampf(0.50f + 0.5f * (q * 0.5f + 0.5f) + 0.25f * u, 0, 1) * (0.85f + 0.15f * barb); return 1;
}
/** 右翼展开，肩在原点，往上往后张 */
static void wing(float x, float y, float *o) {
    float b[6]; V S = v3(0, 0, 0), E = v3(0.70f, 1.15f, 0), W = v3(0.30f, 2.45f, 0); (void) S;
    for (int i = 0; i < 9; i++) { float u = i / 8.0f, an = mixf(-0.30f, 1.52f, u); float px = mixf(E.x, W.x, ss(0.0f, 0.7f, u)), py = mixf(E.y, W.y, ss(0, 0.7f, u)); if (feather(x, y, px - 0.05f, py, an, 2.05f + 1.05f * sinf(3.14f * (0.25f + 0.62f * u)), 0.24f, b, 0.10f + 0.012f * i, 0.8f)) memcpy(o, b, sizeof b); }
    for (int i = 0; i < 7; i++) { float u = i / 6.0f; if (feather(x, y, mixf(0.05f, 0.66f, u), mixf(0.05f, 1.2f, u), mixf(-0.62f, -0.18f, u), 1.75f + 0.25f * u, 0.25f, b, 0.22f + 0.012f * i, 0)) memcpy(o, b, sizeof b); }
    for (int r = 0; r < 3; r++) for (int i = 0; i < 12; i++) { float u = (i + 0.5f * (r & 1)) / 11.0f; float px, py; if (u < 0.5f) { px = mixf(0, E.x, u * 2); py = mixf(0, E.y, u * 2); } else { px = mixf(E.x, W.x, u * 2 - 1); py = mixf(E.y, W.y, u * 2 - 1); } float an = mixf(-0.62f, 1.05f, ss(0.2f, 1, u)); if (feather(x, y, px - 0.10f, py, an, 1.10f - 0.30f * r, 0.17f - 0.02f * r, b, 0.36f + 0.12f * r + 0.003f * i, 0)) memcpy(o, b, sizeof b); }
    V p = v3(x, y, 0); float a = minf(caps(p, v3(0, 0, 0), E, 0.17f, 0.14f), caps(p, E, W, 0.14f, 0.07f)); if (a < 0) { o[0] = 0.72f + 0.9f * sqrtf(minf(0.16f, -a)) * 0.35f + 0.02f * noise(v3(x * 14, y * 14, 0), 0); o[1] = 1; o[2] = 0; o[3] = 0; o[4] = ss(0.05f, 0.02f, len(sub(p, E)) - 0.10f) * 0.9f; o[5] = 0.9f; }
    float hk = caps(p, W, add(W, v3(-0.22f, 0.40f, 0)), 0.07f, 0.01f); if (hk < 0) { o[0] = 0.8f - hk; o[1] = 1; o[2] = 1; o[3] = 0.5f * ss(2.5f, 2.9f, y); o[4] = 0; o[5] = 1; }
}
static void tail(float x, float y, float *o) { float b[6]; for (int k = 0; k < 7; k++) { int i = k < 6 ? (k % 2 ? 6 - k / 2 : k / 2) : 3; float a = (i - 3) * 0.13f; if (feather(x, y, 0, a * 0.2f, a, 2.6f - 0.16f * fabsf(i - 3.0f) * 1.3f, 0.21f, b, 0.1f + 0.05f * k, 0.7f)) memcpy(o, b, sizeof b); } }

int main(int n, char **a) {
    if (getenv("QUICK")) { SCALE = atof(getenv("QUICK")); FINE = getenv("FINE") ? atoi(getenv("FINE")) : 1; }
#define DO(name) if (n < 2 || strstr(a[1], name))
    DO("rag") press(rag, -1.15f, 1.15f, -5.1f, 0.12f, 1.0f, "rag");
    DO("helm") cast(helm, -1.35f, 1.55f, -0.75f, 2.75f, 1.9f, 1.9f, 0.9f, 0.30f, "w_helm");
    DO("chest") cast(chest, -1.45f, 1.45f, -1.05f, 2.55f, 1.6f, 1.6f, 0.9f, 0.34f, "w_chest");
    DO("paul") cast(paul, -1.0f, 1.15f, -1.05f, 1.55f, 1.2f, 1.2f, 0.9f, 0.26f, "w_paul");
    DO("warm") cast(arm, -0.45f, 0.45f, -1.65f, 0.35f, 0.6f, 0.6f, 0.9f, 0.2f, "w_arm");
    DO("fore") cast(fore, -0.55f, 1.0f, -1.55f, 0.62f, 0.6f, 0.6f, 0.9f, 0.2f, "w_fore");
    DO("glaive") cast(glaive, -3.4f, 5.75f, -1.55f, 1.15f, 0.5f, 0.5f, 0.9f, 0.22f, "w_glaive");
    DO("hood") cast(hood, -1.45f, 1.75f, -1.2f, 2.1f, 1.6f, 1.6f, 0.9f, 0.12f, "r_hood");
    DO("ribs") cast(ribs, -1.35f, 1.35f, -0.5f, 2.45f, 1.5f, 1.5f, 0.9f, 0.30f, "r_ribs");
    DO("claw") cast(claw, -0.55f, 0.62f, -1.65f, 0.72f, 0.5f, 0.5f, 0.9f, 0.18f, "r_claw"), cast(claw, -0.55f, 0.62f, -1.65f, 0.72f, 0.5f, 0.5f, 0.9f, 0.18f, "m_claw");
    DO("scythe") cast(scythe, -3.15f, 4.4f, -2.05f, 1.35f, 0.5f, 0.5f, 0.9f, 0.24f, "r_scythe");
    DO("lamp") cast(lamp, -1.55f, 1.55f, -1.5f, 1.95f, 1.6f, 1.6f, 0.9f, 0.24f, "l_lamp");
    DO("plate") cast(plate, -0.7f, 0.95f, -0.45f, 1.1f, 1.1f, 1.1f, 0.9f, 0.24f, "b_plate");
    DO("bug") cast(bug, -1.35f, 0.75f, -0.62f, 1.15f, 0.9f, 0.9f, 0.9f, 0.22f, "b_head");
    DO("raven") cast(raven, -1.95f, 2.15f, -1.15f, 1.15f, 0.9f, 0.9f, 0.9f, 0.22f, "k_body");
    DO("wing") press(wing, -0.75f, 4.1f, -1.75f, 5.6f, 1.0f, "k_wing"); DO("tail") press(tail, -0.1f, 2.8f, -1.35f, 1.35f, 1.0f, "k_tail");
    return 0;
}
