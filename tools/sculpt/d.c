#include "core.h"
#define SUN v3(0.66f, 0.55f, 0.48f)
/** 冰晶：六棱柱一根根斜插着 */
static float prism(V p, float r, float h) { float a = 0.8660254f, x = fabsf(p.x), z = fabsf(p.z), d = maxf(x * a + z * 0.5f, z) - r; float cap = (p.y - h) + (x * 0.62f + z * 0.62f) * 1.25f; return maxf(maxf(d, cap * 0.7f), -p.y - 0.6f); }
static int cn = 9; static float cS = 1;
static float crystal(V p, float *mat) {
    float d = 9; for (int i = 0; i < cn; i++) { float u = cn > 1 ? i / (cn - 1.0f) * 2 - 1 : 0, r0 = h1(i, 3, (int) cS), r1 = h1(i, 5, (int) cS); V q = sub(p, v3(u * 1.9f, -0.2f, (r0 - 0.5f) * 1.6f)); q = rotz(q, u * 0.62f + (r1 - 0.5f) * 0.22f); q = roty(q, i * 1.3f); q = rotx(q, (r0 - 0.5f) * 0.3f); d = minf(d, prism(q, 0.30f + 0.32f * r1 * (1 - u * u * 0.5f), (4.9f - 3.1f * fabsf(u)) * (0.62f + 0.5f * r0))); }
    if (d < 0.3f) d += 0.012f * noise(mul(p, 2.5f), 0) + 0.02f * fabsf(noise(v3(p.x * 1.2f, p.y * 5, p.z * 1.2f), 0));
    float g = p.y - 0.28f * expf(-p.x * p.x * 0.10f) - 0.10f * noise(mul(p, 1.1f), 0) + ss(1.9f, 3.0f, fabsf(p.x)) * 0.5f; if (mat) *mat = g < d ? 1 : ss(0.72f, 0.96f, upward(crystal, p, 0.04f)) * 0.9f; return smin(d, maxf(g, fabsf(p.z) - 1.6f), 0.10f) * 0.75f;
}
/** 压着雪的杉 */
static float pine(V p, float *mat) {
    float d = caps(p, v3(0, -0.5f, 0), v3(0, 6.6f, 0), 0.20f, 0.03f), sn = 9; float a = atan2f(p.z, p.x), r = sqrtf(p.x * p.x + p.z * p.z);
    for (int i = 0; i < 8; i++) { float y0 = 0.9f + i * 0.74f, R = 1.95f - i * 0.225f, dr = 0.55f + 0.06f * i, u = clampf(r / R, 0, 1.2f); float lob = 0.12f * sinf(a * 7 + i * 2.1f) + 0.07f * sinf(a * 17 + i), yy = y0 + dr * (1 - u) * 1.15f - 0.30f * u * u + 0.02f; float t = maxf(maxf((p.y - yy) * 0.62f, (yy - 0.20f - 0.30f * (1 - u) - p.y) * 0.62f), (r - R * (1 + lob)) * 0.7f); d = minf(d, t); }
    if (d < 0.4f) { d += 0.09f * noise(v3(p.x * 5, p.y * 6, p.z * 5), 0) + 0.05f * noise(mul(p, 11), 0); } (void) sn; if (mat) *mat = ss(0.30f, 0.62f, upward(pine, p, 0.07f) + 0.35f * noise(mul(p, 2.2f), 0)); return d * 0.6f;
}
/** 冻住的浪：一道卷起来的冰拱 */
static float wave(V p, float *mat) {
    float a = atan2f(p.y - 1.2f, p.x); if (a < -1.2f) a += 6.2831853f; float R = 3.4f + 0.55f * a, rr = hypotf(p.x, p.y - 1.2f), th = 0.25f + 0.62f * ss(0.1f, 2.9f, a); float d = a > -0.35f ? (fabsf(rr - R) - th) : 9; d = maxf(d, fabsf(p.z) - 1.5f + 0.5f * ss(1.5f, 0, a)); d = maxf(d, (-0.30f - a) * 2);
    d = smin(d, ell(sub(p, v3(-4.6f, -0.6f, 0)), v3(2.6f, 1.9f, 1.8f)), 0.9f); d = smin(d, p.y + 0.15f + 0.1f * noise(mul(p, 1), 0) + ss(4, 6, fabsf(p.x + 1.5f)), 0.6f); if (d > 0.6f) return d * 0.6f; d += 0.10f * fabsf(noise(v3(a * 9, rr * 0.8f, p.z * 1.6f), 0)) + 0.09f * fbm(mul(p, 1.3f), 5);
    float ic = 9; if (a > -0.3f && a < 1.5f) { float k = a * 9, f = k - floorf(k) - 0.5f; (void) f; } (void) ic; if (mat) *mat = ss(0.45f, 0.85f, upward(wave, p, 0.06f) + 0.3f * fbm(mul(p, 2), 3)); return d * 0.55f;
}
/** 冰壁：大块的断面，里头有白裂，左右接得上 */
static float ice(V p, float *mat) {
    int per = PX; float f1, f2, id; cells(v3(p.x * 0.25f, p.y * 0.17f, 0.5f), 3, &f1, &f2, &id); float d = p.z + 0.25f - 0.55f * (id - 0.45f) * ss(0, 0.10f, f2 - f1) + 0.22f * (1 - ss(0, 0.05f, f2 - f1)); float g1, g2, gd; cells(v3(p.x * 0.5f + 0.3f, p.y * 0.30f, 1.5f), 6, &g1, &g2, &gd); d -= 0.20f * (gd - 0.5f) * ss(0, 0.08f, g2 - g1); float tilt = (id - 0.5f) * 0.30f; d += tilt * (p.y * 0.17f - floorf(p.y * 0.17f)); PX = 6; d += 0.14f * fbm(v3(p.x * 0.5f, p.y * 0.25f, p.z), 5); PX = per;
    if (mat) *mat = maxf(ss(0.65f, 0.95f, upward(ice, p, 0.05f)), 0.85f * ss(0.022f, 0.004f, fabsf(g2 - g1)) * ss(0.45f, 0.7f, gd)); return d * 0.6f;
}
/** 雪檐：地面上厚厚一层雪，底下挂着冰凌；左右接得上 */
static float eave(V p, float *mat) {
    int per = PX; float n = noise(v3(p.x * 0.5f, 1, 1), per / 2), n2 = noise(v3(p.x * 1.0f, 5, 1), per); float top = 0.10f + 0.10f * n + 0.05f * n2, low = -0.40f + 0.26f * n2 + 0.20f * n; float mid = (top + low) / 2, hf = (top - low) / 2; float d = sqrtf(powf(maxf(fabsf(p.y - mid) - hf + 0.22f, 0), 2) + powf(maxf(fabsf(p.z) - 0.35f, 0), 2)) - 0.22f; d += 0.02f * noise(mul(p, 4), per * 4);
    float ic = 9; for (int i = 0; i < 30; i++) { float x0 = (i + h1(i, 1, 8)) * 12 / 30.0f, L = 0.25f + 0.95f * powf(h1(i, 2, 8), 2.2f), dx = p.x - x0; dx -= 12 * roundf(dx / 12); float t = clampf((low + 0.15f - p.y) / L, 0, 1); ic = minf(ic, maxf(hypotf(dx, p.z - 0.18f) - 0.085f * (1 - t), low - L + 0.15f - p.y)); }
    ic = maxf(ic, p.y - low - 0.2f);
    if (mat) *mat = d < ic ? 1 : 0.55f; return minf(d, ic) * 0.7f;
}
static float W = 2, Sd = 0;
static float floe(V p, float *mat) {
    V q = v3(p.x + Sd, p.y, p.z); float d = 9; int n = (int) (W * 2.4f) + 2; for (int i = 0; i < n; i++) { float u = (i + 0.5f) / n * 2 - 1, r0 = h1(i, (int) Sd, 1), L = (0.5f + 1.5f * (1 - u * u) * (0.55f + 0.6f * r0)) * minf(1.3f, 0.6f + W * 0.2f); V c = sub(p, v3(u * W * 0.86f, -0.15f, (r0 - 0.5f) * 0.9f)); c.y = -c.y; c = rotz(c, u * 0.34f); d = minf(d, prism(roty(c, i * 0.9f), 0.40f + 0.18f * r0, L)); }
    if (d < 0.3f) d += 0.03f * fabsf(noise(v3(p.x * 1.4f, p.y * 4, p.z), 0)); float top = box(v3(p.x, p.y + 0.12f, p.z), v3(W, 0.20f, 1.0f), 0.17f) + 0.05f * noise(mul(q, 1.6f), 0); d = maxf(d, p.y + 0.02f); float s = smin(d, top, 0.08f); if (mat) *mat = top < d + 0.05f ? 1 : ss(0.03f, 0, d) * 0.12f; return s * 0.7f;
}
int main(int n, char **a) {
    int all = n < 2;
#define D(name) if (all || strstr(a[1], name))
    D("crystal") { render(crystal, (Cam){520, 512, -3.2f, 3.2f, -0.35f, 4, 4, 0.06f, 0.8f, 0.009f, 3, SUN, 0.5f, 0}, "d_crystal.pam"); cn = 5; cS = 4; render(crystal, (Cam){320, 288, -3.0f, 3.0f, -0.35f, 4, 4, 0.06f, 0.8f, 0.010f, 3, SUN, 0.5f, 0}, "d_shard.pam"); }
    D("pine") render(pine, (Cam){360, 560, -2.4f, 2.4f, -0.2f, 4, 4, 0.10f, 0.8f, 0.010f, 3, SUN, 0.5f, 0}, "d_pine.pam");
    D("wave") render(wave, (Cam){900, 560, -8.0f, 6.0f, -0.6f, 5, 5, 0.06f, 0.7f, 0.013f, 2, SUN, 0.8f, 0}, "d_wave.pam");
    D("wall") render(ice, (Cam){1024, 640, 0, 12, -7.5f, 2.2f, 2, 0, 0.7f, 0.010f, 2, SUN, 0.8f, 12}, "d_ice.pam");
    D("eave") render(eave, (Cam){1024, 200, 0, 12, -0.84f, 2, 2, 0.05f, 0.8f, 0.008f, 3, SUN, 0.35f, 12}, "d_edge.pam");
    D("floe") { W = 1.5f; Sd = 3; render(floe, (Cam){320, 256, -1.72f, 1.72f, -2.2f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.5f, 0}, "d_isle0.pam"); W = 2.6f; Sd = 11; render(floe, (Cam){560, 288, -2.86f, 2.86f, -2.4f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.6f, 0}, "d_isle1.pam"); W = 4.2f; Sd = 23; render(floe, (Cam){880, 320, -4.5f, 4.5f, -2.7f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.7f, 0}, "d_isle2.pam"); }
    return 0;
}
