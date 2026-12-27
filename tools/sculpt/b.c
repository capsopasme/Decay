#include "core.h"
#define SUN v3(0.62f, 0.60f, 0.50f)
/** 从水里伸出来的石手 */
static float hand(V p, float *mat) {
    V q = roty(rotz(sub(p, v3(0, 0, 0)), 0.10f), 0.45f);
    float w = caps(q, v3(0, -2, 0), v3(0.1f, 1.6f, 0), 0.92f, 0.74f); w = smin(w, box(v3(q.x - 0.1f, q.y - 2.7f, q.z), v3(1.0f, 1.05f, 0.42f), 0.36f), 0.7f);
    static const float F[5][13] = { // 指根、两节、指尖，粗细
        {-0.75f, 3.5f, 0, -0.95f, 4.55f, 0.28f, -0.92f, 5.25f, 0.85f, -0.80f, 5.55f, 1.45f, 0.29f}, {-0.22f, 3.7f, 0, -0.30f, 4.95f, 0.22f, -0.28f, 5.80f, 0.72f, -0.2f, 6.2f, 1.30f, 0.30f},
        {0.32f, 3.68f, 0, 0.38f, 4.85f, 0.18f, 0.42f, 5.62f, 0.60f, 0.42f, 6.0f, 1.12f, 0.285f}, {0.84f, 3.4f, 0, 1.02f, 4.30f, 0.16f, 1.12f, 4.92f, 0.52f, 1.14f, 5.2f, 0.95f, 0.24f}, {-0.8f, 2.3f, 0.2f, -1.62f, 3.0f, 0.55f, -1.92f, 3.72f, 0.95f, -1.90f, 4.3f, 1.25f, 0.31f}};
    float fing = 9; for (int i = 0; i < 5; i++) { const float *f = F[i]; float r = f[12]; float d = caps(q, v3(f[0], f[1], f[2]), v3(f[3], f[4], f[5]), r * 1.12f, r); d = smin(d, caps(q, v3(f[3], f[4], f[5]), v3(f[6], f[7], f[8]), r, r * 0.92f), 0.10f); d = smin(d, caps(q, v3(f[6], f[7], f[8]), v3(f[9], f[10], f[11]), r * 0.92f, r * 0.74f), 0.10f); if (i == 3) d = maxf(d, q.y - 4.55f - 0.12f * noise(mul(q, 3), 0)); fing = minf(fing, d); }
    float d = smin(w, fing, 0.22f); if (d > 0.5f) return d * 0.85f;
    float f1, f2, id; cells(mul(q, 0.75f), 0, &f1, &f2, &id); d += 0.07f * (1 - ss(0, 0.06f, f2 - f1)) + 0.09f * fbm(mul(q, 1.6f), 5) + 0.06f * (id - 0.5f) * ss(0.02f, 0.2f, f2 - f1);
    if (mat) *mat = ss(0.62f, 0.92f, upward(hand, p, 0.06f) + 0.5f * fbm(mul(p, 2.6f), 3)) * 0.8f;
    return d * 0.8f;
}
/** 断了的水道桥：几孔高拱，顶上缺了口 */
static float aqua(V p, float *mat) {
    float cell = 3.0f, i = floorf(p.x / cell + 0.5f), x = p.x - i * cell, top = 6.4f + 0.10f * noise(v3(p.x * 2, 1, 0), 0); V q = p;
    float d = box(v3(p.x, p.y - 2.2f, p.z), v3(8.2f, 4.2f, 0.62f), 0.04f); d = maxf(d, p.y - top);
    float ar = len(v3(x, maxf(p.y - 3.75f, 0), 0)) - 1.05f; d = maxf(d, -maxf(ar, fabsf(i) > 2.4f ? 9 : -9));
    d = minf(d, box(v3(p.x, p.y - 5.35f, p.z), v3(8.35f, 0.13f, 0.78f), 0.03f)); d = minf(d, maxf(box(v3(x - cell / 2 * (x > 0 ? 1 : -1), p.y - 3.75f, p.z), v3(0.58f, 0.12f, 0.76f), 0.03f), fabsf(p.x) - 8.3f));
    float br = 0.35f * noise(v3(q.x * 1.3f, q.y * 1.3f, 2), 0) + 0.15f * noise(mul(q, 4), 0); d = maxf(d, -(len(v3((p.x - 1.7f) * 0.8f, p.y - 7.2f, 0)) - 2.35f + br)); d = maxf(d, p.x - 6.4f + 0.45f * (p.y - 3) + br); d = maxf(d, -p.x - 7.4f + br);
    if (d > 0.4f) return d * 0.8f;
    float by = p.y / 0.42f, bx = p.x / 0.78f + 0.5f * fmodf(floorf(by) + 100, 2), fx = bx - floorf(bx) - 0.5f, fy = by - floorf(by) - 0.5f; float gap = maxf(ss(0.44f, 0.5f, fabsf(fx)), ss(0.40f, 0.5f, fabsf(fy)));
    d += 0.045f * gap + 0.05f * (h1((int) floorf(bx), (int) floorf(by), 4) - 0.5f) + 0.07f * fbm(mul(q, 2.2f), 5);
    if (mat) *mat = ss(0.55f, 0.85f, upward(aqua, p, 0.05f) + 0.6f * fbm(mul(p, 2.6f), 3)) * 0.8f; return d * 0.75f;
}
/** 尖塔：拧着往上收的贝壳一样的石柱 */
static float spire(V p, float *mat) {
    float t = clampf(p.y / 9.5f, 0, 1), r = mixf(1.45f, 0.10f, powf(t, 0.85f)); float a = atan2f(p.z, p.x) + p.y * 0.95f; float rr = sqrtf(p.x * p.x + p.z * p.z); V q = p;
    float d = rr - r * (1 + 0.15f * cosf(a * 3)); d = maxf(d, p.y - 9.6f); float ring = p.y * 1.15f + a / 6.2831853f * 1; ring -= floorf(ring); d -= 0.13f * r * ss(0.0f, 0.75f, ring) * (1 - ss(0.80f, 1, ring));
    if (d > 0.6f) return d * 0.6f; d += 0.10f * fbm(mul(q, 1.8f), 5); if (mat) *mat = ss(0.5f, 0.9f, upward(spire, p, 0.05f) + 0.4f * fbm(mul(p, 3), 3)) * 0.7f; return d * 0.55f;
}
/** 石砌的堤：一层层大块条石，左右接得上 */
static float paver(V p, float *mat) {
    float by = p.y / 1.25f + 100, row = floorf(by); int R = (int) row; float n = 4, bx = p.x / 12 * n + 0.5f * (R & 1) + 0.12f * (h1(R, 3, 3) - 0.5f), fx = bx - floorf(bx) - 0.5f, fy = by - row - 0.5f; int B = wr((int) floorf(bx), 4);
    int per = PX; float jut = 0.22f * (h1(B, R, 5) - 0.5f), d = p.z + 0.2f - jut; float ex = (0.5f - fabsf(fx)) * 12 / n, ey = (0.5f - fabsf(fy)) * 1.25f, e = minf(ex, ey) + 0.10f * noise(mul(p, 2), per * 2); d += 0.34f * (1 - ss(0, 0.16f, e)); d += 0.12f * (1 - ss(0.05f, 0.5f, e));
    float chip = noise(v3(p.x * 0.75f, p.y * 0.75f, 7), 9); d += 0.55f * ss(0.28f, 0.55f, chip); PX = per; d += 0.24f * fbm(p, 6) ; if (mat) *mat = ss(0.55f, 0.95f, upward(paver, p, 0.05f) + 0.5f * noise(mul(p, 2), per * 2)) * 0.7f; PX = per; return d * 0.6f;
}
/** 浮着的断石板 */
static float W = 2, Sd = 0;
static float slab(V p, float *mat) {
    V q = v3(p.x + Sd, p.y, p.z); float d = box(v3(p.x, p.y + 0.42f, p.z), v3(W, 0.44f, 1.0f), 0.05f); float n = fbm(mul(q, 0.9f), 4); d = maxf(d, fabsf(p.x) - W + 0.10f + 0.5f * maxf(0, n + 0.1f) + 0.18f * -p.y);
    float under = ell(v3(p.x - 0.3f * W * noise(v3(Sd, 1, 1), 0), p.y + 0.75f, p.z), v3(W * 0.66f, 0.65f + 0.10f * W, 0.8f)); under += 0.30f * rock(q, 1.7f, 0.4f, 0.5f); d = smin(d, under, 0.12f); if (d > 0.5f) return d * 0.7f;
    float bx = q.x / 1.1f, fx = bx - floorf(bx) - 0.5f; d += p.y > -0.9f ? 0.06f * ss(0.45f, 0.5f, fabsf(fx)) : 0; d += 0.05f * ss(0.02f, 0.0f, fabsf(p.y + 0.34f)); d += 0.09f * fbm(mul(q, 2.6f), 5) * ss(0.0f, -0.12f, p.y); d = maxf(d, p.y - 0.02f - 0.02f * noise(mul(q, 3), 0));
    if (mat) *mat = ss(-0.10f, 0.0f, p.y + 0.14f * fbm(v3(q.x * 3, 0, q.z * 3), 3)) * 0.85f; return d * 0.6f;
}
int main(int n, char **a) {
    int all = n < 2;

#define D(name) if (all || strstr(a[1], name))
    D("hand") render(hand, (Cam){560, 720, -2.9f, 2.7f, -0.7f, 4, 4, 0.06f, 0.75f, 0.010f, 2, SUN, 0.7f, 0}, "b_hand.pam");
    D("aqua") render(aqua, (Cam){1100, 560, -8.6f, 8.0f, -0.6f, 4, 4, 0.05f, 0.75f, 0.011f, 2, SUN, 0.7f, 0}, "b_aqua.pam");
    D("spire") render(spire, (Cam){256, 720, -1.8f, 1.8f, -0.3f, 4, 4, 0.05f, 0.7f, 0.010f, 2, SUN, 0.6f, 0}, "b_spire.pam");
    D("paver") render(paver, (Cam){1024, 640, 0, 12, -7.5f, 2.2f, 2, 0, 0.7f, 0.010f, 2, SUN, 0.8f, 12}, "b_paver.pam");
    D("slab") { W = 1.5f; Sd = 3; render(slab, (Cam){320, 224, -1.72f, 1.72f, -1.9f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.5f, 0}, "b_isle0.pam"); W = 2.6f; Sd = 11; render(slab, (Cam){560, 240, -2.86f, 2.86f, -2.0f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.6f, 0}, "b_isle1.pam"); W = 4.2f; Sd = 23; render(slab, (Cam){880, 280, -4.5f, 4.5f, -2.3f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.7f, 0}, "b_isle2.pam"); }
    return 0;
}
