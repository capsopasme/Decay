#include "core.h"
#define SUN v3(0.62f, 0.66f, 0.46f)
/** 天然石拱：两条粗腿一道梁，顶上长草 */
static float archBase(V p) {
    V q = p; q.x += 0.35f * noise(mul(p, 0.45f), 0); q.y += 0.2f * noise(v3(p.x * 0.6f, 3, p.z), 0); q.z *= 1.1f;
    float a = atan2f(q.y - 0.4f, q.x + 0.2f), R = 3.5f, rr = sqrtf((q.x + 0.2f) * (q.x + 0.2f) * 0.72f + (q.y - 0.4f) * (q.y - 0.4f));
    float thick = 0.78f + 0.50f * ss(1.3f, 2.4f, a) + 0.18f * ss(0.6f, 0, fabsf(a - 1.6f));
    float d = q.y < 0.2f ? 9 : len(v3((rr - R) * 0.92f, 0, q.z)) - thick;
    d = smin(d, caps(q, v3(-5.2f, -1.5f, 0), v3(-3.9f, 2.2f, 0), 2.1f, 1.15f), 1.0f);
    d = smin(d, caps(q, v3(4.5f, -1.5f, 0), v3(3.5f, 2.0f, 0), 1.5f, 0.72f), 0.9f);
    d = smin(d, ell(sub(q, v3(-6.4f, -0.9f, 0.4f)), v3(1.6f, 1.6f, 1.4f)), 0.8f);
    return smin(d, ell(sub(q, v3(5.9f, -1.0f, 0.5f)), v3(1.4f, 1.1f, 1.2f)), 0.6f);
}
static float arch(V p, float *mat) {
    float d = archBase(p); if (d > 1.2f) return d - 0.8f;
    d += 0.40f * rock(p, 0.9f, 0.62f, 0.34f);
    if (mat) *mat = ss(0.50f, 0.80f, upward(arch, p, 0.10f) + 0.5f * fbm(mul(p, 2.2f), 3)) * ss(0.5f, 3.2f, p.y);
    return d;
}
/** 二维值噪声带导数，做受侵蚀的山 */
static V dn(float x, float z, int per, int seed) {
    int i = (int) floorf(x), k = (int) floorf(z); float u = x - i, v = z - k; int a0 = wr(i, per), a1 = wr(i + 1, per);
    float a = h1(a0, seed, k), b = h1(a1, seed, k), c = h1(a0, seed, k + 1), d = h1(a1, seed, k + 1);
    float ux = u * u * u * (u * (u * 6 - 15) + 10), vx = v * v * v * (v * (v * 6 - 15) + 10), du = 30 * u * u * (u * (u - 2) + 1), dv = 30 * v * v * (v * (v - 2) + 1);
    float k1 = b - a, k2 = c - a, k4 = a - b - c + d;
    return v3(a + k1 * ux + k2 * vx + k4 * ux * vx, du * (k1 + k4 * vx), dv * (k2 + k4 * ux));
}
static float erode(float x, float z, int oct, int seed) {
    float s = 0, a = 1, dx = 0, dz = 0; int per = PX;
    for (int i = 0; i < oct; i++) { V n = dn(x, z, per, seed + i); float r = 1 - fabsf(2 * n.x - 1); float sg = n.x > 0.5f ? -2 : 2; dx += sg * n.y * a; dz += sg * n.z * a; s += a * r * r / (1 + 0.55f * (dx * dx + dz * dz)); a *= 0.47f; x = 2 * x + 0.5f * 0; z = 2 * z + 3.1f; per *= 2; }
    return s;
}
static int mseed = 1; static float mtall = 5.2f;
/** 远山：一整条，左右接得上 */
static float mount(V p, float *mat) {
    float x = p.x * 0.25f, z = p.z * 0.25f, wx = 0.22f * noise(v3(x * 2, 3.3f, z * 2), PX * 2), env = ss(5.5f, 0.0f, p.z);
    float big = 0.35f + 0.95f * dn(x * 0.5f, z * 0.5f + 7.7f, PX / 2, 91 + mseed).x, h = erode(x + wx, z + 0.7f, 8, mseed * 17) * mtall * env * big - 0.35f * maxf(p.z, 0) * 0.2f;
    if (mat) *mat = ss(0.42f, 0.74f, upward(mount, p, 0.04f) * 1.55f + 0.10f * (h - mtall * 0.5f)) * ss(mtall * 0.20f, mtall * 0.5f, h + 0.9f * noise(mul(p, 0.8f), 0));
    return (p.y - h) * 0.36f;
}
/** 近处的丘陵：草坡，坡脚露着几块石头 */
static float hills(V p, float *mat) {
    float x = p.x * 0.25f, z = p.z * 0.25f; float h = 1.9f * dn(x * 0.5f, z * 0.5f, PX / 2, 5).x + 1.0f * dn(x, z, PX, 8).x + 0.26f * dn(x * 2, z * 2, PX * 2, 12).x - 0.42f * maxf(p.z, 0) - 0.3f;
    float r = erode(x * 2, z * 2 + 4, 6, 33), out = ss(1.02f, 1.36f, r); h += out * 0.55f + 0.02f * fbm(mul(p, 4), 3);
    if (mat) *mat = 1 - ss(0.12f, 0.45f, out);
    return (p.y - h) * 0.55f;
}
/** 巨环：旧文明留下的，半截埋在土里，缺了一块 */
static float ring(V p, float *mat) {
    V q = rotz(v3(p.x, p.y - 2.3f, p.z), 0.16f); q = roty(q, 0.42f); float a = atan2f(q.y, q.x), R = 4.6f, rr = sqrtf(q.x * q.x + q.y * q.y);
    float n = 26, seg = a / 6.2831853f * n, fs = seg - floorf(seg), ia = floorf(seg), jit = 0.05f * (h1((int) ia, 3, 1) - 0.5f);
    V u = v3(rr - R - jit, (fs - 0.5f) * 6.2831853f * R / n, q.z); float d = box(u, v3(0.62f, 0.535f, 0.46f), 0.06f);
    float g = maxf(0.10f - fabsf(fabsf(rr - R) - 0.30f), 0); d = maxf(d, -box(v3(fabsf(rr - R) - 0.30f, 0, fabsf(q.z) - 0.5f), v3(0.045f, 9, 0.10f), 0.01f)); (void) g;
    float m9 = fmodf(ia + 260, 3) < 1 ? len(v3(rr - R, u.y, 0)) - 0.17f : 9; d = maxf(d, -maxf(m9, 0.36f - fabsf(q.z)));
    float cut = a - 0.55f; d = maxf(d, (0.24f + 0.07f * noise(v3(q.x * 2, q.y * 2, q.z * 2), 0) - fabsf(cut)) * R * 0.9f);
    if (d > 0.5f) return d * 0.8f;
    d += 0.045f * fbm(mul(q, 3.2f), 5) + 0.05f * ss(0.25f, 0.6f, noise(mul(q, 1.3f), 0));
    if (mat) *mat = ss(0.55f, 0.85f, upward(ring, p, 0.06f) + 0.55f * fbm(mul(p, 2.6f), 3));
    return d * 0.8f;
}
/** 立石：带一道竖缝和一圈浅刻 */
static float mono(V p, float *mat) {
    V q = rotz(p, -0.05f); q = roty(q, -0.5f); float w = mixf(1.05f, 0.72f, ss(-1, 7, q.y)); float d = box(v3(q.x / w, q.y - 2.6f, q.z / w), v3(1, 4.4f, 0.62f), 0.10f) * 0.8f;
    d = smax(d, dot(sub(q, v3(0, 6.6f, 0)), norm(v3(0.55f, 1, 0.1f))), 0.1f);
    d = maxf(d, -box(v3(q.x, q.y - 4.1f, q.z - 0.6f), v3(0.07f, 1.35f, 0.5f), 0.02f)); float r = len(v3(q.x, q.y - 4.1f, 0)); d = maxf(d, -maxf(fabsf(r - 0.56f) - 0.05f, 0.40f - q.z)); 
    if (d > 0.5f) return d; d += 0.10f * rock(p, 1.3f, 0.5f, 0.35f);
    if (mat) *mat = maxf(ss(0.6f, 0.9f, upward(mono, p, 0.06f) + 0.5f * fbm(mul(p, 3), 3)), ss(1.2f, -0.6f, p.y + 0.7f * fbm(mul(p, 1.5f), 3)));
    return d;
}
/** 风吹歪的伞松：B 通道 1 是叶子 */
static float tree(V p, float *mat) {
    V t0 = v3(0, -0.6f, 0), t1 = v3(0.35f, 1.4f, 0), t2 = v3(0.1f, 2.9f, 0.1f), t3 = v3(-0.7f, 4.3f, 0);
    float w = smin(caps(p, t0, t1, 0.30f, 0.20f), caps(p, t1, t2, 0.20f, 0.155f), 0.1f); w = smin(w, caps(p, t2, t3, 0.155f, 0.09f), 0.08f);
    w = smin(w, caps(p, v3(0.24f, 2.2f, 0), v3(1.5f, 3.9f, 0.2f), 0.12f, 0.06f), 0.1f); w = smin(w, caps(p, v3(0.1f, 3.1f, 0), v3(-2.0f, 4.0f, -0.2f), 0.10f, 0.05f), 0.1f); w += 0.03f * noise(v3(p.x * 7, p.y * 2, p.z * 7), 0);
    static const float C[][6] = {{-0.6f, 4.75f, 0, 1.75f, 0.52f, 1.3f}, {-2.2f, 4.35f, -0.2f, 1.15f, 0.36f, 0.9f}, {1.55f, 4.25f, 0.2f, 1.25f, 0.38f, 1.0f}, {0.4f, 5.2f, 0.1f, 1.15f, 0.42f, 0.9f}, {-1.5f, 5.05f, 0.2f, 0.9f, 0.34f, 0.8f}, {2.5f, 3.75f, 0.2f, 0.62f, 0.22f, 0.5f}, {-3.1f, 3.95f, 0, 0.62f, 0.22f, 0.5f}};
    float c = 9; for (int i = 0; i < 7; i++) c = smin(c, ell(sub(p, v3(C[i][0], C[i][1], C[i][2])), v3(C[i][3], C[i][4], C[i][5])), 0.18f);
    if (c < 0.6f) { float f1, f2, id; cells(mul(p, 3.1f), 0, &f1, &f2, &id); c += 0.20f * (f1 - 0.42f) + 0.13f * fbm(mul(p, 5.5f), 3); }
    if (mat) *mat = c < w ? 1 : 0; return minf(w, c) * 0.72f;
}
/** 崖面：贴在地里的那一片，左右接得上；y=0 是地面。大块的面，纹理要静，别抢了戏 */
static float cliff(V p, float *mat) {
    V q = p; int per = PX; PX = per / 2; float d = p.z + 0.25f, wob = fbm(mul(q, 0.5f), 2), s = q.y * 0.42f + wob * 1.1f; int il = (int) floorf(s); float fr = s - il, hard = h1(il, 7, 3);
    d -= ss(0, 0.40f, fr) * (1 - ss(0.45f, 1.0f, fr)) * (0.3f + 0.7f * hard) * 0.36f;
    float f1, f2, id; V k = v3(q.x * 0.25f + 0.25f * noise(mul(q, 0.5f), per / 2), q.y * 0.20f + 0.25f * wob, 0.5f); cells(k, per / 4, &f1, &f2, &id); d += 0.30f * (1 - ss(0, 0.09f, f2 - f1)) - 0.45f * (id - 0.4f) * ss(0.02f, 0.4f, f2 - f1);
    d += 0.42f * fbm(mul(q, 0.5f), 7); PX = per * 2;
    if (mat) *mat = ss(0.60f, 0.98f, upward(cliff, p, 0.05f) + 0.4f * fbm(mul(p, 2), 3)) * ss(-3.5f, -0.5f, p.y) * 0.8f;
    PX = per; return d * 0.6f;
}
/** 浮岛 */
static float isleW = 3, isleS = 0;
static float isle(V p, float *mat) {
    float W = isleW, u = p.x / W, e = sqrtf(maxf(0, 1 - u * u)); V q = v3(p.x, p.y, p.z + isleS);
    float depth = (0.5f + 1.5f * e * e * (0.75f + 0.5f * noise(v3(q.x * 0.9f, 3 + isleS, 0), 0))) * minf(1.35f, 0.55f + W * 0.24f);
    float d = ell(v3(p.x, p.y + 0.02f, p.z), v3(W, 0.32f, 1.15f)); float cone = maxf(len(v3(p.x / W, 0, p.z / 1.1f)) - (1 - ss(0, 1, -p.y / depth) * 0.98f), -p.y - depth) ; cone = maxf(cone * 0.7f, p.y + 0.05f);
    d = smin(d, cone, 0.35f); if (d > 0.8f) return d * 0.7f; d += 0.28f * rock(q, 1.6f, 0.5f, 0.42f) * ss(0.12f, -0.25f, p.y);
    d = maxf(d, p.y - 0.10f - 0.03f * noise(mul(q, 2), 0));
    if (mat) *mat = ss(-0.16f, 0.02f, p.y + 0.22f * fbm(v3(q.x * 2.6f, 0, q.z * 2), 3));
    return d * 0.62f;
}
static float cs = 0;
static float cumulus(V p) { // 平底、顶上翻着花
    float d = -9; for (int i = 0; i < 15; i++) { float u = i / 14.0f * 2 - 1, r0 = h1(i, (int) cs, 1), r1 = h1(i, (int) cs, 2); V c = v3(u * 4.7f + (r0 - 0.5f) * 0.8f, (1 - u * u) * (0.5f + 2.5f * r1) + 0.35f, (r0 - 0.5f) * 1.6f); float r = 0.75f + 1.15f * (1 - u * u) * (0.5f + 0.6f * h1(i, (int) cs, 3)); d = smax(d, 1 - len(v3((p.x - c.x) * 0.85f, p.y - c.y, p.z - c.z)) / r, 0.35f); }
    if (d < -0.75f) return 0; V q = v3(p.x + cs * 7, p.y, p.z); float f1, f2, id, g1, g2; cells(mul(q, 1.25f), 0, &f1, &f2, &id); cells(mul(q, 2.9f), 0, &g1, &g2, &id); float n = 0.32f * fbm(mul(q, 1.1f), 5) + 0.42f * (0.60f - f1) + 0.20f * (0.55f - g1);
    return clampf((d + n * 0.95f) * 3.0f, 0, 1) * ss(-0.25f, 0.55f, p.y + 0.18f * noise(mul(q, 1.1f), 0));
}
int main(int n, char **a) {
    int all = n < 2;
#define DO(name) if (all || strstr(a[1], name))
    DO("arch") render(arch, (Cam){1024, 560, -8.2f, 8.2f, -1.2f, 6, 6, 0.10f, 0.66f, 0.014f, 2, SUN, 1.0f, 0}, "a_arch.pam");
    DO("ring") render(ring, (Cam){900, 640, -6.0f, 6.0f, -0.6f, 7, 7, 0.06f, 0.75f, 0.011f, 2, SUN, 0.8f, 0}, "a_ring.pam");
    DO("mono") render(mono, (Cam){256, 512, -1.9f, 1.9f, -0.7f, 4, 4, 0.08f, 0.7f, 0.012f, 2, SUN, 0.6f, 0}, "a_mono.pam");
    DO("tree") render(tree, (Cam){640, 512, -4.0f, 3.4f, -0.25f, 4, 4, 0.05f, 0.75f, 0.010f, 3, SUN, 0.5f, 0}, "a_tree.pam");
    DO("mount") { render(mount, (Cam){2048, 512, 0, 32, 0.3f, 9, 9, 0.10f, 0.9f, 0.012f, 2, SUN, 0.9f, 8}, "a_mount.pam"); mseed = 5; mtall = 3.4f; render(mount, (Cam){2048, 400, 0, 32, 0.2f, 9, 9, 0.12f, 0.9f, 0.012f, 2, SUN, 0.9f, 8}, "a_mount2.pam"); }
    DO("hills") render(hills, (Cam){2048, 384, 0, 32, -1.6f, 9, 5, 0.16f, 0.9f, 0.012f, 2, SUN, 0.8f, 8}, "a_hills.pam");
    DO("cliff") render(cliff, (Cam){1024, 640, 0, 12, -7.5f, 2.2f, 2, 0.0f, 0.7f, 0.010f, 2, SUN, 0.8f, 12}, "a_cliff.pam");
    DO("isle") { isleW = 1.5f; isleS = 3; render(isle, (Cam){320, 256, -1.72f, 1.72f, -2.2f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.5f, 0}, "a_isle0.pam"); isleW = 2.6f; isleS = 11; render(isle, (Cam){560, 320, -2.86f, 2.86f, -2.6f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.6f, 0}, "a_isle1.pam"); isleW = 4.2f; isleS = 23; render(isle, (Cam){880, 360, -4.5f, 4.5f, -3.1f, 3, 3, 0.10f, 0.7f, 0.010f, 2, SUN, 0.7f, 0}, "a_isle2.pam"); }
    DO("cloud") for (int i = 0; i < 4; i++) { cs = i * 3 + 1; char f[32]; sprintf(f, "cloud%d.pam", i); cloud(cumulus, (Cam){640, 384, -6.6f, 6.6f, -0.7f, 3.2f, 3.2f, 0, 1, 0.01f, 1, v3(0.62f, 0.62f, 0.30f), 1, 0}, f, 3.2f, 1.0f); }
    return 0;
}
