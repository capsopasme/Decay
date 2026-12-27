// 离线雕刻：有向距离场 + 光线步进。输出四个通道：R 主光、G 天光与遮蔽、B 材质（0 石 1 覆在上头的草、雪、苔）、A 覆盖
#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <omp.h>
typedef struct { float x, y, z; } V;
static inline V v3(float x, float y, float z) { V r = {x, y, z}; return r; }
static inline V add(V a, V b) { return v3(a.x + b.x, a.y + b.y, a.z + b.z); }
static inline V sub(V a, V b) { return v3(a.x - b.x, a.y - b.y, a.z - b.z); }
static inline V mul(V a, float k) { return v3(a.x * k, a.y * k, a.z * k); }
static inline float dot(V a, V b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
static inline float len(V a) { return sqrtf(dot(a, a)); }
static inline V norm(V a) { return mul(a, 1 / (len(a) + 1e-9f)); }
static inline float clampf(float v, float a, float b) { return v < a ? a : v > b ? b : v; }
static inline float mixf(float a, float b, float t) { return a + (b - a) * t; }
static inline float ss(float a, float b, float x) { float t = clampf((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); }
static inline float maxf(float a, float b) { return a > b ? a : b; }
static inline float minf(float a, float b) { return a < b ? a : b; }
static inline float smin(float a, float b, float k) { float h = maxf(k - fabsf(a - b), 0) / k; return minf(a, b) - h * h * k * 0.25f; }
static inline float smax(float a, float b, float k) { return -smin(-a, -b, k); }
static inline unsigned hs(int x, int y, int z) { unsigned h = (unsigned) x * 374761393u + (unsigned) y * 668265263u + (unsigned) z * 2147483647u; h = (h ^ (h >> 13)) * 1274126177u; h ^= h >> 16; return h * 2654435761u ^ (h >> 11); }
static inline float h1(int x, int y, int z) { return (hs(x, y, z) & 0xffffff) / 16777216.0f; }
static _Thread_local int PX = 0; // x 向平铺的周期（格），0 为不平铺
static inline int wr(int i, int p) { if (!p) return i; i %= p; return i < 0 ? i + p : i; }
static inline float grad(unsigned h, float x, float y, float z) {
    switch (h & 15) { case 0: return x + y; case 1: return -x + y; case 2: return x - y; case 3: return -x - y; case 4: return x + z; case 5: return -x + z; case 6: return x - z; case 7: return -x - z;
        case 8: return y + z; case 9: return -y + z; case 10: return y - z; case 11: return -y - z; case 12: return x + y; case 13: return -y + z; case 14: return -x + y; default: return -y - z; } }
static float noise(V p, int per) { // 梯度噪声 约 -1..1
    int i = (int) floorf(p.x), j = (int) floorf(p.y), k = (int) floorf(p.z);
    float x = p.x - i, y = p.y - j, z = p.z - k, u = x * x * x * (x * (x * 6 - 15) + 10), v = y * y * y * (y * (y * 6 - 15) + 10), w = z * z * z * (z * (z * 6 - 15) + 10);
    int i0 = wr(i, per), i1 = wr(i + 1, per);
#define G(a, b, c, X, Y, Z) grad(hs(a, b, c) >> 7, X, Y, Z)
    float r = mixf(mixf(mixf(G(i0, j, k, x, y, z), G(i1, j, k, x - 1, y, z), u), mixf(G(i0, j + 1, k, x, y - 1, z), G(i1, j + 1, k, x - 1, y - 1, z), u), v),
                   mixf(mixf(G(i0, j, k + 1, x, y, z - 1), G(i1, j, k + 1, x - 1, y, z - 1), u), mixf(G(i0, j + 1, k + 1, x, y - 1, z - 1), G(i1, j + 1, k + 1, x - 1, y - 1, z - 1), u), v), w);
#undef G
    return r;
}
static float fbm(V p, int oct) { float s = 0, a = 0.5f; int per = PX; for (int i = 0; i < oct; i++) { s += a * noise(p, per); p = v3(p.x * 2, p.y * 2 + 17.3f, p.z * 2 + 5.1f); per *= 2; a *= 0.5f; } return s; }
static float ridged(V p, int oct) { float s = 0, a = 0.5f, w = 1; int per = PX; for (int i = 0; i < oct; i++) { float n = 1 - fabsf(noise(p, per)); n *= n; s += a * n * w; w = clampf(n * 1.6f, 0, 1); p = v3(p.x * 2, p.y * 2 + 11.7f, p.z * 2 + 7.9f); per *= 2; a *= 0.5f; } return s; }
/** 胞状噪声：f1 最近点、f2 次近点的距离 */
static void cells(V p, int per, float *f1, float *f2, float *id) {
    int i = (int) floorf(p.x), j = (int) floorf(p.y), k = (int) floorf(p.z); float a = 9, b = 9, q = 0;
    for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
        int x = wr(i + dx, per), y = j + dy, z = k + dz;
        V c = v3(i + dx + h1(x, y, z), y + h1(x + 71, y, z), z + h1(x, y + 37, z)); float d = len(sub(p, c));
        if (d < a) { b = a; a = d; q = h1(x + 5, y + 9, z + 3); } else if (d < b) b = d;
    }
    *f1 = a; *f2 = b; *id = q;
}
static inline float box(V p, V b, float r) { V q = v3(fabsf(p.x) - b.x + r, fabsf(p.y) - b.y + r, fabsf(p.z) - b.z + r); return len(v3(maxf(q.x, 0), maxf(q.y, 0), maxf(q.z, 0))) + minf(maxf(q.x, maxf(q.y, q.z)), 0) - r; }
static inline float ell(V p, V r) { float k0 = len(v3(p.x / r.x, p.y / r.y, p.z / r.z)), k1 = len(v3(p.x / (r.x * r.x), p.y / (r.y * r.y), p.z / (r.z * r.z))); return k0 * (k0 - 1) / (k1 + 1e-6f); }
static inline float caps(V p, V a, V b, float ra, float rb) { V pa = sub(p, a), ba = sub(b, a); float h = clampf(dot(pa, ba) / dot(ba, ba), 0, 1); return len(sub(pa, mul(ba, h))) - mixf(ra, rb, h); }
static inline V rotz(V p, float a) { float c = cosf(a), s = sinf(a); return v3(c * p.x - s * p.y, s * p.x + c * p.y, p.z); }
static inline V roty(V p, float a) { float c = cosf(a), s = sinf(a); return v3(c * p.x + s * p.z, p.y, -s * p.x + c * p.z); }
static inline V rotx(V p, float a) { float c = cosf(a), s = sinf(a); return v3(p.x, c * p.y - s * p.z, s * p.y + c * p.z); }
typedef float (*Sdf)(V p, float *mat); // mat 可为 NULL；0 石 1 覆盖物
typedef struct { int w, h; float x0, x1, y0, zn, zf, pitch, step, eps; int ssn; V sun; float ao; int per; } Cam;

static float shadow(Sdf f, V p, V l, float eps, float far) { float r = 1, t = eps * 3; for (int i = 0; i < 44 && t < far; i++) { float d = f(add(p, mul(l, t)), 0); if (d < eps * 0.3f) return 0; r = minf(r, 9 * d / t); t += clampf(d * 0.8f, eps, far / 14); } return ss(0, 1, r); }

static void render(Sdf f, Cam c, const char *out) {
    unsigned char *o = calloc(c.w * c.h, 4); float px = (c.x1 - c.x0) / c.w; V l = norm(c.sun); float cp = cosf(c.pitch), sp = sinf(c.pitch);
    V dir = v3(0, -sp, -cp), up = v3(0, cp, -sp);
#pragma omp parallel for schedule(dynamic, 4)
    for (int y = 0; y < c.h; y++) { PX = c.per; for (int x = 0; x < c.w; x++) {
        float R = 0, G = 0, B = 0, A = 0;
        for (int s = 0; s < c.ssn * c.ssn; s++) {
            float sx = c.x0 + (x + (s % c.ssn + 0.5f) / c.ssn) * px, sy = c.y0 + (c.h - y - (s / c.ssn + 0.5f) / c.ssn) * px;
            V ro = add(v3(sx, 0, 0), add(mul(up, sy), mul(dir, -c.zn))); float t = 0, far = c.zn + c.zf; int hit = 0; float d = 0;
            for (int i = 0; i < 260 && t < far; i++) { d = f(add(ro, mul(dir, t)), 0); if (d < c.eps * 0.5f) { hit = 1; break; } t += maxf(d * c.step, c.eps * 0.4f); }
            if (!hit) continue;
            V p = add(ro, mul(dir, t)); float e = c.eps, m = 0; float d0 = f(p, &m);
            V n = norm(v3(f(v3(p.x + e, p.y, p.z), 0) - f(v3(p.x - e, p.y, p.z), 0), f(v3(p.x, p.y + e, p.z), 0) - f(v3(p.x, p.y - e, p.z), 0), f(v3(p.x, p.y, p.z + e), 0) - f(v3(p.x, p.y, p.z - e), 0)));
            float nl = dot(n, l), key = maxf(nl, 0); if (key > 0.01f) key *= shadow(f, add(p, mul(n, e * 2)), l, e, 26 * c.ao);
            float occ = 0, w = 1; for (int i = 1; i <= 5; i++) { float r = c.ao * (0.12f + 0.55f * i * i / 5); occ += w * maxf(0, r - f(add(p, mul(n, r)), 0)) / r; w *= 0.72f; }
            float ao = clampf(1 - occ * 0.42f, 0, 1), sky = 0.62f + 0.38f * n.y, rim = powf(1 - clampf(n.z, 0, 1), 3) * 0.35f * maxf(n.y + 0.4f, 0);
            (void) d0; R += key; G += clampf(ao * sky + rim * ao, 0, 1); B += m; A += 1;
        }
        if (A > 0) { unsigned char *q = o + (y * c.w + x) * 4; float n = c.ssn * c.ssn; q[0] = 255 * clampf(R / A, 0, 1); q[1] = 255 * clampf(G / A, 0, 1); q[2] = 255 * clampf(B / A, 0, 1); q[3] = 255 * A / n; }
    } }
    FILE *fp = fopen(out, "wb"); fprintf(fp, "P7\nWIDTH %d\nHEIGHT %d\nDEPTH 4\nMAXVAL 255\nTUPLTYPE RGB_ALPHA\nENDHDR\n", c.w, c.h); fwrite(o, 4, c.w * c.h, fp); fclose(fp); free(o);
}
/** 石头的肌理：横着的岩层、竖着的裂、细碎的坑 */
static float rock(V p, float k, float strata, float crack) {
    V q = mul(p, k); int per = PX; float wob = fbm(mul(q, 0.55f), 3); float s = q.y * 1.35f + wob * 1.5f; int il = (int) floorf(s); float fr = s - il, hard = h1(il, 7, 3);
    float ledge = ss(0, 0.30f, fr) * (1 - ss(0.55f, 1.0f, fr)) * (0.25f + 0.75f * hard), d = strata * (0.5f - ledge);
    float s2 = q.y * 5.1f + wob * 5 + 0.7f * noise(mul(q, 2.3f), 0); float f3 = s2 - floorf(s2); d += strata * 0.16f * (fabsf(f3 - 0.5f) * 2 - 0.5f);
    float f1, f2, id; cells(v3(q.x * 0.62f + wob * 0.9f, q.y * 0.22f + 0.3f * wob, q.z * 0.62f), 0, &f1, &f2, &id); float in = ss(0.02f, 0.34f, f2 - f1);
    d += crack * (1 - ss(0, 0.13f, f2 - f1)) - crack * 0.55f * (id - 0.35f) * in; (void) per;
    return d + fbm(mul(q, 1.7f), 5) * 0.34f;
}
/** 朝上的程度：给草和雪用 */
static float upward(Sdf f, V p, float e) { return (f(v3(p.x, p.y + e, p.z), 0) - f(v3(p.x, p.y - e, p.z), 0)) / (2 * e); }
/** 云：密度场步进。R 太阳照到多少 G 天光 A 不透明度 */
typedef float (*Den)(V p);
static void cloud(Den f, Cam c, const char *out, float dens, float absorb) {
    unsigned char *o = calloc(c.w * c.h, 4); float px = (c.x1 - c.x0) / c.w; V l = norm(c.sun); int N = 90; float dt = (c.zn + c.zf) / N;
#pragma omp parallel for schedule(dynamic, 4)
    for (int y = 0; y < c.h; y++) { PX = c.per; for (int x = 0; x < c.w; x++) {
        float T = 1, R = 0, G = 0; V p = v3(c.x0 + (x + 0.5f) * px, c.y0 + (c.h - y - 0.5f) * px, c.zn - dt * h1(x, y, 5));
        for (int i = 0; i < N && T > 0.01f; i++, p.z -= dt) { float d = f(p); if (d <= 0.001f) continue; d *= dens;
            float lt = 0, st = 0.16f, q = st * (0.5f + h1(x, y, i)); for (int k = 0; k < 7; k++) { lt += maxf(0, f(add(p, mul(l, q)))) * dens * st; q += st; st *= 1.45f; }
            float beer = expf(-lt * absorb) * 0.72f + 0.28f * expf(-lt * absorb * 0.22f), powder = 1 - 0.55f * expf(-d * 5), up = expf(-maxf(0, f(v3(p.x, p.y + 0.45f, p.z))) * dens * 0.9f);
            float a = 1 - expf(-d * dt); R += T * a * beer * powder; G += T * a * (0.45f + 0.55f * up); T *= 1 - a; }
        float A = 1 - T; if (A < 0.004f) continue; unsigned char *q = o + (y * c.w + x) * 4; q[0] = 255 * clampf(R / A, 0, 1); q[1] = 255 * clampf(G / A, 0, 1); q[3] = 255 * clampf(A * 1.02f, 0, 1);
    } }
    FILE *fp = fopen(out, "wb"); fprintf(fp, "P7\nWIDTH %d\nHEIGHT %d\nDEPTH 4\nMAXVAL 255\nTUPLTYPE RGB_ALPHA\nENDHDR\n", c.w, c.h); fwrite(o, 4, c.w * c.h, fp); fclose(fp); free(o);
}
