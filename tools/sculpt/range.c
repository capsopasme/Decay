// 山脉：先堆出高度，再让几十万滴水冲一遍，冲出沟壑和扇面，然后按侧俯视投成一条左右接得上的长卷
#include "core.h"
#define W 2048
static int D = 640; static float *H, *S0;
static inline float *at(int x, int z) { return H + (z < 0 ? 0 : z >= D ? D - 1 : z) * W + (x & (W - 1)); }
static float hb(float x, float z) { int i = floorf(x), k = floorf(z); float u = x - i, v = z - k; return mixf(mixf(*at(i, k), *at(i + 1, k), u), mixf(*at(i, k + 1), *at(i + 1, k + 1), u), v); }
static unsigned rs = 1; static float rnd() { rs = rs * 1664525u + 1013904223u; return (rs >> 8) / 16777216.0f; }
static void rain(int n, float cap, float ero, float dep) {
    static float br[7][7]; float sum = 0; for (int j = 0; j < 7; j++) for (int i = 0; i < 7; i++) { br[j][i] = maxf(0, 3.4f - hypotf(i - 3, j - 3)); sum += br[j][i]; } for (int j = 0; j < 7; j++) for (int i = 0; i < 7; i++) br[j][i] /= sum;
    for (int k = 0; k < n; k++) {
        float x = rnd() * W, z = rnd() * (D - 2), dx = 0, dz = 0, sp = 1, wa = 1, sd = 0;
        for (int t = 0; t < 70; t++) {
            int i = floorf(x), j = floorf(z); float u = x - i, v = z - j, a = *at(i, j), b = *at(i + 1, j), c = *at(i, j + 1), d = *at(i + 1, j + 1), gx = mixf(b - a, d - c, v), gz = mixf(c - a, d - b, u), h = mixf(mixf(a, b, u), mixf(c, d, u), v);
            dx = dx * 0.06f - gx * 0.94f; dz = dz * 0.06f - gz * 0.94f; float l = hypotf(dx, dz); if (l < 1e-6f) break; dx /= l; dz /= l; float nx = x + dx, nz = z + dz; if (nz < 0 || nz >= D - 1) break;
            float dh = hb(nx, nz) - h, q = maxf(-dh, 0.01f) * sp * wa * cap;
            if (sd > q || dh > 0) { float e = dh > 0 ? minf(dh, sd) : (sd - q) * dep; sd -= e; *at(i, j) += e * (1 - u) * (1 - v); *at(i + 1, j) += e * u * (1 - v); *at(i, j + 1) += e * (1 - u) * v; *at(i + 1, j + 1) += e * u * v; }
            else { float e = minf((q - sd) * ero, -dh); for (int m = -3; m <= 3; m++) for (int n2 = -3; n2 <= 3; n2++) if (j + m >= 0 && j + m < D) *at(i + n2, j + m) -= e * br[m + 3][n2 + 3]; sd += e; }
            sp = sqrtf(maxf(0, sp * sp - dh * 0.9f)); if (sp > 8) sp = 8; wa *= 0.985f; x = nx; z = nz; if (x < 0) x += W; if (x >= W) x -= W;
        }
    }
}
int main(int n, char **a) { // 输出 种类 种子 高度 俯角
    const char *kind = a[2]; int snow = !strcmp(kind, "snow"); if (snow) kind = "alp"; int seed = atoi(a[3]); float tall = atof(a[4]), pitch = atof(a[5]); int OH = atoi(a[6]); D = n > 7 ? atoi(a[7]) : 640; rs = seed * 7919 + 1; H = calloc(W * D, 4);
    int isl = !strcmp(kind, "isles"), alp = !strcmp(kind, "alp"), dune = !strcmp(kind, "dune"), mesa = !strcmp(kind, "mesa");
#pragma omp parallel for
    for (int z = 0; z < D; z++) for (int x = 0; x < W; x++) {
        PX = 8; float u = x * 8.0f / W, v = z * 8.0f / W; V p = v3(u, seed * 3.7f, v + seed); float wx = 0.35f * noise(v3(u * 1.0f, seed + 40.5f, v), 8), wz = 0.35f * noise(v3(u, seed + 60.5f, v), 8); V q = v3(u + wx, p.y, p.z + wz);
        float h, f = z / (float) D;
        if (alp) { float big = 0.5f + 0.9f * noise(v3(u * 0.5f, seed + 9.3f, v * 0.5f), 4), r = 1 - fabsf(noise(q, 8)) * 1.9f, r2 = 1 - fabsf(noise(v3(q.x * 2, q.y + 7, q.z * 2), 16)) * 1.9f; h = clampf(big, 0.12f, 1.2f) * (0.62f * r * fabsf(r) + 0.30f * r2 * (0.4f + 0.6f * r)) + 0.12f * fbm(v3(q.x * 4, q.y, q.z * 4), 1); PX = 32; h += 0.05f * fbm(v3(q.x * 4, q.y + 3, q.z * 4), 4); h *= ss(-0.05f, 0.45f, f) * (1 - 0.35f * ss(0.7f, 1, f)); }
        else if (!strcmp(kind, "isles")) { float b = -0.42f + 1.7f * fbm(v3(q.x, q.y, q.z * 1.4f), 3) + 0.55f * maxf(0, noise(v3(u * 0.5f, seed + 3.3f, v), 4)); PX = 32; h = b < 0 ? b * 0.2f : 0.55f * ss(0, 0.10f, b) + 0.45f * ss(0.12f, 0.42f, b); h += (b > 0 ? 0.05f : 0) * fbm(v3(q.x * 4, q.y + 3, q.z * 4), 4); h *= ss(0, 0.2f, f); }
        else if (mesa) { float b = 0.45f + 1.3f * fbm(v3(q.x, q.y, q.z), 3); PX = 8; h = 0; for (int i = 0; i < 5; i++) { float t = i / 5.0f; h += 0.2f * ss(t + 0.02f, t + 0.10f, b); } h = h * 0.8f + 0.2f * clampf(b, 0, 1); PX = 32; h += 0.02f * fbm(v3(q.x * 4, q.y + 3, q.z * 4), 4); h *= ss(-0.05f, 0.3f, f); }
        else { h = 0.5f + 0.9f * noise(v3(u * 0.5f + wx * 0.4f, seed + 2.5f, v * 0.9f), 4) + 0.35f * noise(v3(u, seed + 12.5f, v * 1.6f), 8); if (dune) { float r = 1 - fabsf(noise(v3(q.x * 1.0f, seed + 22.5f, q.z * 2.4f), 8)) * 2; h = 0.35f * h + 0.5f * maxf(r, -0.4f); } h *= 0.55f + 0.45f * f; }
        H[z * W + x] = h * tall;
    }
    if (alp) rain(520000, 2.6f, 0.34f, 0.22f); if (isl) rain(200000, 2.0f, 0.22f, 0.25f); if (mesa) rain(260000, 2.0f, 0.22f, 0.25f); if (dune) rain(20000, 1, 0.05f, 0.1f);
    // 光、影、遮蔽
    float *K = malloc(W * D * 4), *G = malloc(W * D * 4), *M = malloc(W * D * 4); V l = norm(v3(0.62f, 0.60f, -0.40f));
#pragma omp parallel for schedule(dynamic, 8)
    for (int z = 0; z < D; z++) for (int x = 0; x < W; x++) {
        float h = *at(x, z); V nn = norm(v3(*at(x - 1, z) - *at(x + 1, z), 2, *at(x, z - 1) - *at(x, z + 1))); float k = maxf(0, dot(nn, l)), sh = 1;
        for (float t = 3; t < 420 && k > 0; t *= 1.09f) { float zz = z + l.z * t; if (zz < 0) break; float y = h + l.y * t + 0.6f, d = y - hb(x + l.x * t, zz); if (d < 0) { sh = 0; break; } sh = minf(sh, d * 14 / t); }
        float oc = 0; for (int d = 0; d < 12; d++) { float an = d * 0.5236f, m = 0; for (float r = 2; r < 90; r *= 1.5f) m = maxf(m, (hb(x + cosf(an) * r, clampf(z + sinf(an) * r, 0, D - 2)) - h) / r); oc += m / sqrtf(1 + m * m); }
        K[z * W + x] = k * ss(0, 1, sh); G[z * W + x] = clampf(1 - oc / 12 * 1.05f, 0, 1) * (0.62f + 0.38f * nn.y);
        float st = nn.y + 0.10f * noise(v3(x * 0.05f, 3, z * 0.05f), 0); M[z * W + x] = snow ? ss(0.30f, 0.56f, st) * ss(tall * 0.02f, tall * 0.12f, h) : alp ? ss(0.60f, 0.80f, st) * ss(tall * 0.10f, tall * 0.34f, h + 24 * noise(v3(x * 0.012f, 9, z * 0.012f), 0)) : mesa || isl ? ss(0.88f, 0.98f, st) : ss(0.55f, 0.80f, st);
    }
    int SS = 3; unsigned char *o = calloc(W * OH, 4); float cp = cosf(pitch), sp = sinf(pitch);
#pragma omp parallel
    { float *acc = malloc(OH * SS * 16);
#pragma omp for
    for (int x = 0; x < W; x++) {
        memset(acc, 0, OH * SS * 16); float top = -1; int NZ = (D - 1) * 3;
        for (int i = 0; i < NZ; i++) { float z = i / 3.0f; int k = (int) z; float v = z - k, h = mixf(*at(x, k), *at(x, k + 1), v), y = (h * cp + z * sp) * SS; if (y <= top) continue; int y0 = (int) ceilf(maxf(top, 0)), y1 = (int) floorf(y); int o0 = k * W + x, o1 = minf(k + 1, D - 1) * W + x;
            if (isl && h < 0.6f) { top = y; continue; }
            for (int yy = y0; yy <= y1 && yy < OH * SS; yy++) { float *q = acc + yy * 4; q[0] = mixf(K[o0], K[o1], v); q[1] = mixf(G[o0], G[o1], v); q[2] = mixf(M[o0], M[o1], v); q[3] = 1; } top = y; }
        for (int y = 0; y < OH; y++) { float r[4] = {0}; for (int s = 0; s < SS; s++) { float *q = acc + ((OH - 1 - y) * SS + s) * 4; for (int e = 0; e < 4; e++) r[e] += q[e]; } if (r[3] < 0.5f) continue; unsigned char *q = o + (y * W + x) * 4; for (int e = 0; e < 3; e++) q[e] = 255 * clampf(r[e] / r[3], 0, 1); q[3] = 255 * r[3] / SS; }
    } free(acc); }
    FILE *fp = fopen(a[1], "wb"); fprintf(fp, "P7\nWIDTH %d\nHEIGHT %d\nDEPTH 4\nMAXVAL 255\nTUPLTYPE RGB_ALPHA\nENDHDR\n", W, OH); fwrite(o, 4, W * OH, fp); fclose(fp); return 0;
}
