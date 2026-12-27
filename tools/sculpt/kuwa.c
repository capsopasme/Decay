// 厚涂：八个扇区里挑最匀的那几块取平均，细碎的噪点并成一笔一笔的面，轮廓照旧利落。x 向可平铺
#include "core.h"
int main(int n, char **a) {
    for (int f = 3; f < n; f++) {
        int rad = atoi(a[1]); float q = atof(a[2]); FILE *fp = fopen(a[f], "rb"); int w, h; if (!fp || fscanf(fp, "P7\nWIDTH %d\nHEIGHT %d\nDEPTH 4\nMAXVAL 255\nTUPLTYPE RGB_ALPHA\nENDHDR\n", &w, &h) != 2) return 1;
        fseek(fp, -(long) w * h * 4, SEEK_END); unsigned char *s = malloc(w * h * 4), *o = malloc(w * h * 4); fread(s, 4, w * h, fp); fclose(fp); int tile = w >= 1024 && (strstr(a[f], "mount") || strstr(a[f], "hills") || strstr(a[f], "cliff") || strstr(a[f], "range"));
#pragma omp parallel for schedule(dynamic, 8)
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            unsigned char *c = s + (y * w + x) * 4, *d = o + (y * w + x) * 4; d[3] = c[3]; if (!c[3]) { d[0] = d[1] = d[2] = 0; continue; }
            float m[8][4] = {{0}}, v[8] = {0}, W[8] = {0};
            for (int j = -rad; j <= rad; j++) for (int i = -rad; i <= rad; i++) { if (i * i + j * j > rad * rad) continue; int X = x + i, Y = y + j; if (tile) X = wr(X, w); if (X < 0 || Y < 0 || X >= w || Y >= h) continue; unsigned char *p = s + (Y * w + X) * 4; if (!p[3]) continue;
                float g = expf(-(i * i + j * j) * 2.0f / (rad * rad)) * p[3] / 255; int k = i == 0 && j == 0 ? -1 : (int) floorf((atan2f(j, i) + 3.14159265f) / 0.78539816f) & 7;
                for (int z = 0; z < 8; z++) if (k < 0 || z == k) { float l = p[0] * 0.6f + p[1] * 0.4f; m[z][0] += g * p[0]; m[z][1] += g * p[1]; m[z][2] += g * p[2]; m[z][3] += g * l; v[z] += g * l * l; W[z] += g; } }
            float r[3] = {0}, t = 0; for (int z = 0; z < 8; z++) { if (W[z] < 1e-4f) continue; float l = m[z][3] / W[z], sd = sqrtf(maxf(0, v[z] / W[z] - l * l)), k = 1 / (1 + powf(sd * 0.12f, q)); t += k; for (int e = 0; e < 3; e++) r[e] += k * m[z][e] / W[z]; }
            for (int e = 0; e < 3; e++) d[e] = clampf(r[e] / t + 0.5f, 0, 255);
        }
        char out[256]; snprintf(out, 256, "k_%s", a[f]); fp = fopen(out, "wb"); fprintf(fp, "P7\nWIDTH %d\nHEIGHT %d\nDEPTH 4\nMAXVAL 255\nTUPLTYPE RGB_ALPHA\nENDHDR\n", w, h); fwrite(o, 4, w * h, fp); fclose(fp); free(s); free(o);
    }
    return 0;
}
