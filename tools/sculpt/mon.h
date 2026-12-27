// 怪物的零件：和场景同一套距离场，但不烤光，烤法线——手机上现打光，零件怎么转明暗都对。
// 每件两张：_n 法线 xy、遮蔽、覆盖；_m 第三种料子占几成、烧红几成、镶边占几成
#include "core.h"
static float SCALE = 1;          // 预览时调小
static int FINE = 2;             // 每边几条光线
static _Thread_local float TH, HT, TR, DK = 1; // 最近那一处的料子
#define SOLID float d = 99, th = 0, ht = 0, tr = 0
#define PUT(e, a, b, c) do { float _e = (e); if (_e < d) { d = _e; th = (a); ht = (b); tr = (c); } } while (0)
#define DONE(k) do { DK = (k); TH = th; HT = ht; TR = tr; return d * (k); } while (0)
typedef float (*Part)(V p);
#define PPU 54.0f                // 一个单位四十个世界像素，一个世界像素一点三五个图素

static void save4(const char *name, const char *tail, unsigned char *o, int w, int h) {
    char f[128]; snprintf(f, 128, "%s_%s.pam", name, tail); FILE *fp = fopen(f, "wb");
    fprintf(fp, "P7\nWIDTH %d\nHEIGHT %d\nDEPTH 4\nMAXVAL 255\nTUPLTYPE RGB_ALPHA\nENDHDR\n", w, h); fwrite(o, 4, w * h, fp); fclose(fp);
}
static void note(const char *name, float ax, float ay, int w, int h) { char f[128]; snprintf(f, 128, "%s.txt", name); FILE *fp = fopen(f, "w"); fprintf(fp, "%f %f %d %d\n", ax, ay, w, h); fclose(fp); }
static unsigned char q8(float v) { return (unsigned char) (255 * clampf(v, 0, 1) + 0.5f); }

/** 正交、沿 -z 看过去；原点就是转轴。step 是步进打几折，ao 是遮蔽看多远 */
static void cast(Part f, float x0, float x1, float y0, float y1, float zn, float zf, float step, float ao, const char *name) {
    float ppu = PPU * SCALE; int w = (int) ((x1 - x0) * ppu), h = (int) ((y1 - y0) * ppu); unsigned char *n = calloc(w * h, 4), *m = calloc(w * h, 4); float eps = 0.0045f / SCALE;
#pragma omp parallel for schedule(dynamic, 2)
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
        V N = v3(0, 0, 0); float O = 0, a = 0, b = 0, c = 0; int A = 0;
        for (int s = 0; s < FINE * FINE; s++) {
            V p = v3(x0 + (x + (s % FINE + 0.5f) / FINE) / ppu, y1 - (y + (s / FINE + 0.5f) / FINE) / ppu, zn); int hit = 0;
            for (int i = 0; i < 220 && p.z > -zf; i++) { float d = f(p); if (d < eps * 0.6f) { hit = 1; break; } p.z -= maxf(d * step, eps * 0.5f); }
            if (!hit) continue;
            f(p); float t0 = TH, t1 = HT, t2 = TR, e = eps * 1.6f;
            V g = norm(v3(f(v3(p.x + e, p.y, p.z)) - f(v3(p.x - e, p.y, p.z)), f(v3(p.x, p.y + e, p.z)) - f(v3(p.x, p.y - e, p.z)), f(v3(p.x, p.y, p.z + e)) - f(v3(p.x, p.y, p.z - e))));
            float occ = 0, k = 1; for (int i = 1; i <= 5; i++) { float r = ao * (0.10f + 0.5f * i * i / 5); occ += k * maxf(0, r - f(add(p, mul(g, r))) / DK * 0.96f) / r; k *= 0.74f; }
            N = add(N, g); O += clampf(1 - occ * 0.46f, 0, 1); a += t0; b += t1; c += t2; A++;
        }
        if (!A) continue;
        N = norm(N); unsigned char *u = n + (y * w + x) * 4, *v = m + (y * w + x) * 4;
        u[0] = q8(N.x * 0.5f + 0.5f); u[1] = q8(N.y * 0.5f + 0.5f); u[2] = q8(O / A); u[3] = 255 * A / (FINE * FINE); v[0] = q8(a / A); v[1] = q8(b / A); v[2] = q8(c / A); v[3] = u[3];
    }
    save4(name, "n", n, w, h); save4(name, "m", m, w, h); note(name, -x0 * ppu, y1 * ppu, w, h); free(n); free(m); printf("%s %dx%d\n", name, w, h);
}

/** 平的东西（布、翅膀）：o 是 高、覆盖、三料、烧红、镶边、遮蔽 */
typedef void (*Flat)(float x, float y, float *o);
static void press(Flat f, float x0, float x1, float y0, float y1, float bump, const char *name) {
    float ppu = PPU * SCALE; int w = (int) ((x1 - x0) * ppu), h = (int) ((y1 - y0) * ppu); unsigned char *n = calloc(w * h, 4), *m = calloc(w * h, 4);
#pragma omp parallel for schedule(dynamic, 2)
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
        float N[2] = {0}, S[4] = {0}, A = 0;
        for (int s = 0; s < 9; s++) {
            float X = x0 + (x + (s % 3 + 0.5f) / 3) / ppu, Y = y1 - (y + (s / 3 + 0.5f) / 3) / ppu, o[6] = {0}, a[6] = {0}, b[6] = {0}, e = 0.4f / ppu; f(X, Y, o); if (o[1] <= 0.01f) continue;
            f(X + e, Y, a); f(X, Y + e, b); if (a[1] <= 0.01f) a[0] = o[0]; if (b[1] <= 0.01f) b[0] = o[0]; float k = clampf(o[1], 0, 1);
            N[0] += k * (o[0] - a[0]) / e * bump; N[1] += k * (o[0] - b[0]) / e * bump; for (int i = 0; i < 3; i++) S[i] += k * o[2 + i]; S[3] += k * o[5]; A += k;
        }
        if (A <= 0.02f) continue;
        V g = norm(v3(N[0] / A, N[1] / A, 1)); unsigned char *u = n + (y * w + x) * 4, *v = m + (y * w + x) * 4;
        u[0] = q8(g.x * 0.5f + 0.5f); u[1] = q8(g.y * 0.5f + 0.5f); u[2] = q8(S[3] / A); u[3] = q8(A / 9); for (int i = 0; i < 3; i++) v[i] = q8(S[i] / A); v[3] = u[3];
    }
    save4(name, "n", n, w, h); save4(name, "m", m, w, h); note(name, -x0 * ppu, y1 * ppu, w, h); free(n); free(m); printf("%s %dx%d\n", name, w, h);
}

/** 弯着的一根，粗细从 r0 到 r1；*t 是最近处走到几成 */
static float bez(V p, V a, V c, V b, float r0, float r1, int n, float *t) {
    float best = 99, bt = 0; V q = a; float bnd = maxf(len(sub(a, c)), len(sub(c, b))); V mid = mul(add(add(a, b), mul(c, 2)), 0.25f); float far = len(sub(p, mid)) - bnd * 1.25f - maxf(r0, r1); if (far > 1.0f) { if (t) *t = 0; return far; }
    for (int i = 1; i <= n; i++) { float u = i / (float) n, w = 1 - u; V r = add(add(mul(a, w * w), mul(c, 2 * w * u)), mul(b, u * u)); V pa = sub(p, q), ba = sub(r, q); float h = clampf(dot(pa, ba) / dot(ba, ba), 0, 1), v = (i - 1 + h) / n, e = len(sub(pa, mul(ba, h))) - mixf(r0, r1, v); if (e < best) { best = e; bt = v; } q = r; }
    if (t) *t = bt; return best;
}
/** 犄角：一节一节的环，尖上收细 */
static float horn(V p, V a, V c, V b, float r, float rings, float *t) { float u, d = bez(p, a, c, b, r, 0.02f, 14, &u); if (d < 0.25f) d -= 0.10f * r * (1 - u) * powf(0.5f + 0.5f * sinf(u * rings * 6.28f), 2) - 0.04f * r; if (t) *t = u; return d; }
static inline V mir(V p) { return v3(p.x, p.y, fabsf(p.z)); }
/** 磕碰和锈蚀 */
static float wear(V p, float k) { return k * (fbm(mul(p, 3.1f), 4) + 0.6f * maxf(0, noise(mul(p, 7.3f), 0) - 0.25f)); }
/** 裂纹：离最近的缝多近，0..1 */
static float crackle(V p, float k, float wide) { float a, b, id; cells(v3(p.x * k + 0.4f * noise(mul(p, k * 1.7f), 0), p.y * k + 0.4f * noise(add(mul(p, k * 1.7f), v3(9, 3, 1)), 0), p.z * k), 0, &a, &b, &id); return 1 - ss(0, wide, b - a); }
