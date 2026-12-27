#include "core.h"
#define SUN v3(0.55f, 0.72f, 0.42f)
/** 巨树的树干一根根排过去，根脚张开；左右接得上 */
static float tw = 24; static int tn = 6; static float tr0 = 0.85f;
static float trunks(V p, float *mat) {
    float d = 9; int per = PX;
    for (int i = -1; i <= tn; i++) { int k = wr(i, tn); float cx = (i + 0.5f + 0.55f * (h1(k, 1, tn) - 0.5f)) * tw / tn, cz = (h1(k, 2, tn) - 0.5f) * 3.0f, r = tr0 * (0.55f + 0.8f * h1(k, 3, tn)), x = p.x - cx - 0.22f * sinf(p.y * 0.35f + k * 2), z = p.z - cz; float rr = sqrtf(x * x + z * z); if (rr > r * 3.6f + 1.2f && p.y < 3) { d = minf(d, rr - r * 3.4f); continue; } float a = atan2f(z, x);
        float fl = expf(-maxf(p.y, 0) * 0.9f), rad = r * (1 + 0.10f * cosf(a * 5 + k) + 1.9f * fl * powf(0.5f + 0.5f * cosf(a * 4 + k * 1.7f), 2.2f) + 0.35f * fl); rad *= 1 + 0.14f * expf((p.y - 9) * 0.8f); float t = rr - rad; if (t < 0.6f) t += 0.16f * r * fabsf(noise(v3(a * 2.4f + k * 9, p.y * 0.32f, k), 0)) * 2 - 0.08f; d = smin(d, t, 0.25f); }
    if (d < 0.6f) d += 0.10f * fbm(v3(p.x * 1.0f, p.y * 0.5f, p.z), 4);
    float g = p.y - 0.25f - 0.30f * noise(v3(p.x * 0.5f, 3, p.z * 0.5f), per / 2 > 0 ? per / 2 : 0); d = smin(d, g, 0.5f);
    if (mat) *mat = maxf(ss(0.35f, 0.9f, upward(trunks, p, 0.06f) + 0.3f * noise(mul(p, 2), per * 2)), 0.75f * ss(2.2f, 0.2f, p.y + 1.2f * noise(mul(p, 1), per)) );
    return d * 0.55f;
}
/** 大伞菌：伞盖底下的褶会发光（B 通道） */
static float cap = 0;
static float shroomV = 0;
static float shroom(V p, float *mat) {
    float s = shroomV; V q = v3(p.x - 0.25f * sinf(p.y * 0.55f + s), p.y, p.z); float st = sqrtf(q.x * q.x + q.z * q.z) - mixf(0.46f, 0.24f, ss(0, 3.6f, q.y)) - 0.25f * expf(-maxf(q.y, 0) * 2.2f); st = maxf(st, q.y - 4.2f); st = maxf(st, -q.y - 0.4f);
    V c = v3(q.x, q.y - 4.0f, q.z); float R = 2.45f, r = sqrtf(c.x * c.x + c.z * c.z), u = clampf(r / R, 0, 1); float topy = 1.25f * sqrtf(maxf(0, 1 - powf(u, 2.3f))) - 0.20f, boty = 0.34f * (1 - u * u) - 0.28f * u - 0.05f;
    float a = atan2f(c.z, c.x), gill = 0.05f * cosf(a * 42) * ss(0.12f, 0.35f, u) ; float d1 = c.y - topy, d2 = boty - c.y + gill, cp = maxf(maxf(d1 * 0.7f, d2 * 0.7f), r - R); float d = smin(cp, st, 0.12f); if (d > 0.5f) return d * 0.7f;
    float f1, f2, id; cells(mul(c, 1.25f), 0, &f1, &f2, &id); if (c.y > topy - 0.3f) d -= 0.06f * ss(0.34f, 0.22f, f1); d += 0.03f * fbm(mul(q, 3), 4);
    if (mat) { float under = ss(0.10f, -0.05f, c.y - boty - 0.08f) * (cp < st + 0.05f ? 1 : 0), spot = c.y > topy - 0.35f ? ss(0.36f, 0.24f, f1) : 0; *mat = maxf(under, spot * 0.9f); } return d * 0.62f;
}
/** 一丛小菌 */
static float tuft(V p, float *mat) {
    float d = 9, m = 0; for (int i = 0; i < 7; i++) { float r0 = h1(i, 5, 1), x0 = (i - 3) * 0.55f + 0.3f * (r0 - 0.5f), z0 = (h1(i, 6, 1) - 0.5f) * 1.0f, H = 0.7f + 1.5f * h1(i, 7, 1) * (1 - fabsf(i - 3) / 5.0f), R = 0.26f + 0.30f * h1(i, 8, 1), le = (i - 3) * 0.10f; V q = v3(p.x - x0 - le * p.y, p.y, p.z - z0); float s = maxf(sqrtf(q.x * q.x + q.z * q.z) - 0.07f, q.y - H); float r = sqrtf(q.x * q.x + q.z * q.z), u = clampf(r / R, 0, 1), c = maxf(maxf((q.y - H - R * 0.62f * sqrtf(maxf(0, 1 - u * u))) * 0.7f, H - 0.04f * u - q.y - 0.02f), r - R); if (c < d) { d = c; m = 1; } if (s < d) { d = s; m = 0.25f; } }
    float g = p.y + 0.02f; (void) g; if (mat) *mat = m; return d * 0.6f;
}
/** 蕨 */
static float fern(V p, float *mat) {
    float d = 9; for (int i = 0; i < 9; i++) { float a = -1.25f + 2.5f * i / 8, L = 2.1f - 0.5f * fabsf(a) * fabsf(a) * 0.4f, z0 = (h1(i, 2, 9) - 0.5f) * 0.9f; for (int k = 0; k < 9; k++) { float t0 = k / 9.0f, t1 = (k + 1) / 9.0f; float x0 = sinf(a) * L * t0, y0 = cosf(a) * L * t0 - 0.62f * t0 * t0 * fabsf(sinf(a)) * L, x1 = sinf(a) * L * t1, y1 = cosf(a) * L * t1 - 0.62f * t1 * t1 * fabsf(sinf(a)) * L; d = minf(d, caps(p, v3(x0, y0, z0), v3(x1, y1, z0), 0.028f, 0.02f)); float l = 0.40f * sinf(3.0f * (t0 * 0.85f + 0.12f)), nx = -(y1 - y0), ny = x1 - x0, n = hypotf(nx, ny) + 1e-5f; nx /= n; ny /= n; for (int s = -1; s <= 1; s += 2) d = minf(d, caps(p, v3(x1, y1, z0), v3(x1 + s * nx * l + (x1 - x0) * 0.8f, y1 + s * ny * l + (y1 - y0) * 0.8f - 0.04f, z0 + 0.10f * l), 0.055f, 0.012f)); } }
    if (mat) *mat = 0.7f; return d * 0.9f;
}
/** 土里盘着的根，左右接得上 */
static float roots(V p, float *mat) {
    int per = PX; float d = p.z + 0.35f; PX = 6; d += 0.35f * fbm(mul(p, 0.5f), 6); float r = 9; for (int i = 0; i < 9; i++) { float y0 = -0.5f - i * 0.86f - 0.5f * h1(i, 1, 4), f = 0.5235988f * (1 + (i & 1)), am = 0.55f + 0.4f * h1(i, 2, 4), ph = i * 2.1f; float yy = y0 + am * sinf(p.x * f + ph) + 0.22f * sinf(p.x * f * 3 + ph * 2), slope = 1 / sqrtf(1 + powf(am * f * cosf(p.x * f + ph), 2)); float zz = -0.15f + 0.30f * sinf(p.x * f * 2 + i); float R = 0.34f - 0.02f * i; r = smin(r, sqrtf(powf((p.y - yy) * slope, 2) + powf(p.z - zz, 2)) - R * (0.8f + 0.25f * sinf(p.x * f + i)), 0.14f); }
    PX = 12; if (r < 0.5f) r += 0.06f * fbm(v3(p.x, p.y * 3, p.z * 3), 4); d = smin(d, r, 0.18f); if (mat) *mat = ss(0.45f, 0.95f, upward(roots, p, 0.05f) + 0.5f * noise(v3(p.x * 2, p.y * 2, p.z), 24)) * ss(-6, -0.5f, p.y); PX = per; return d * 0.6f;
}
/** 搭在半空的层孔菌：当平台踩 */
static float W = 2, Sd = 0;
static float shelf(V p, float *mat) {
    float d = 9, m = 0; V q = v3(p.x + Sd, p.y, p.z); int n = W > 3 ? 3 : 2; for (int i = 0; i < n; i++) { float w = W * (1 - 0.30f * i), y0 = -0.62f * i, x0 = (i ? (h1(i, (int) Sd, 1) - 0.5f) * W * 0.7f : 0); V c = v3((p.x - x0) / w, p.y - y0, p.z / 1.15f); float r = sqrtf(c.x * c.x + c.z * c.z) + 0.05f * noise(v3(q.x * 1.2f, i, q.z), 0) * (i ? 1 : 0.3f), u = clampf(r, 0, 1); float thick = (0.20f + 0.42f * (1 - u * u)); float t = maxf(maxf(c.y - 0.06f + 0.10f * u * u * u * (i ? 1 : 0.2f), -c.y - thick), (r - 1) * w * 0.8f); float ringy = 0.035f * sinf(r * 26); t += c.y > -0.05f ? ringy * 0.3f : 0.03f * cosf(q.x * 26); if (t < d) { d = t; m = ss(-0.10f, -0.22f, c.y) * 0.95f + ss(0.86f, 0.98f, u) * 0.6f; } }
    d += 0.03f * fbm(mul(q, 2.5f), 4) * ss(0.02f, -0.1f, p.y); if (mat) *mat = clampf(m, 0, 1); return d * 0.6f;
}
int main(int n, char **a) {
    int all = n < 2;
#define D(name) if (all || strstr(a[1], name))
    D("trunk") { tn = 9; tr0 = 0.62f; tw = 32; render(trunks, (Cam){2048, 640, 0, 32, -0.4f, 5, 4, 0.06f, 0.8f, 0.014f, 2, SUN, 0.9f, 32}, "c_far.pam"); tn = 5; tr0 = 1.0f; tw = 24; render(trunks, (Cam){2048, 768, 0, 24, -0.5f, 6, 4, 0.08f, 0.8f, 0.012f, 2, SUN, 0.9f, 24}, "c_mid.pam"); }
    D("shroom") { shroomV = 1; render(shroom, (Cam){520, 600, -2.7f, 2.7f, -0.35f, 4, 4, -0.10f, 0.75f, 0.009f, 2, SUN, 0.6f, 0}, "c_shroom.pam"); }
    D("tuft") render(tuft, (Cam){320, 224, -2.3f, 2.3f, -0.1f, 3, 3, -0.04f, 0.8f, 0.009f, 3, SUN, 0.35f, 0}, "c_tuft.pam");
    D("fern") render(fern, (Cam){420, 256, -2.4f, 2.4f, -0.1f, 3, 3, 0.05f, 0.9f, 0.008f, 3, SUN, 0.35f, 0}, "c_fern.pam");
    D("roots") render(roots, (Cam){1024, 640, 0, 12, -7.5f, 2.2f, 2, 0, 0.7f, 0.010f, 2, SUN, 0.8f, 12}, "c_roots.pam");
    D("shelf") { W = 1.5f; Sd = 3; render(shelf, (Cam){320, 224, -1.72f, 1.72f, -1.8f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.5f, 0}, "c_isle0.pam"); W = 2.6f; Sd = 11; render(shelf, (Cam){560, 224, -2.86f, 2.86f, -1.8f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.6f, 0}, "c_isle1.pam"); W = 4.2f; Sd = 23; render(shelf, (Cam){880, 256, -4.5f, 4.5f, -2.1f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.7f, 0}, "c_isle2.pam"); }
    return 0;
}
