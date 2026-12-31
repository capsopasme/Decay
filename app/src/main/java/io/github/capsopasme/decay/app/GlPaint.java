package io.github.capsopasme.decay.app;

/** {@link io.github.capsopasme.decay.game.Paints} 里那些着色器的 GLSL 源码，次序一一对应 */
final class GlPaint {
    private static final String HEAD = """
            #version 300 es
            precision highp float;
            uniform sampler2D u_noise;
            uniform sampler2D u_tex;
            uniform vec2 u_invTex;
            in vec2 v_uv;
            in mediump vec4 v_col;
            out mediump vec4 outColor;
            mediump vec4 nz(vec2 p) { return texture(u_noise, p * 0.00390625); }
            """;

    static final String[] FS = {
            // RELIEF
            HEAD + """
            uniform mediump vec3 u_s0, u_l0, u_s1, u_l1, u_fog;
            uniform float u_time;
            uniform mediump float u_glow;
            void main() {
              mediump vec3 q = v_col.rgb / max(v_col.a, 0.004);
              vec2 uv = v_uv;
              if (q.b > 0.01) uv.x += q.b * 26.0 * (sin(u_time * 1.7 + uv.x * 0.011) + 0.45 * sin(u_time * 4.1 + uv.x * 0.047));
              mediump vec4 t = texture(u_tex, uv * u_invTex);
              if (t.a < 0.004) discard;
              mediump vec3 c = t.rgb / t.a;
              mediump vec3 rock = u_s0 * c.g + u_l0 * c.r;
              mediump vec3 over = u_s1 * c.g + u_l1 * c.r;
              mediump vec3 col = mix(rock, over, c.b) * q.g;
              col += u_l1 * u_glow * c.b * c.b * (0.55 + 0.45 * c.g);
              col = mix(col, u_fog, q.r);
              mediump float a = t.a * v_col.a;
              outColor = vec4(col * a, a);
            }
            """,
            // HEAVEN
            HEAD + """
            uniform vec2 u_res;
            uniform float u_time, u_scroll, u_lift;
            uniform mediump vec3 u_top, u_mid, u_low, u_sunc;
            uniform vec3 u_sun;
            uniform mediump float u_star, u_aurora, u_moon;
            void main() {
              vec2 p = v_uv;
              float h = (p.y - u_lift * 0.05) / u_res.y;
              mediump vec3 col = mix(u_top, u_mid, smoothstep(-0.05, 0.46, h));
              col = mix(col, u_low, smoothstep(0.34, 0.80, h));
              float d = distance(p, u_sun.xy) / u_sun.z;
              mediump float halo = 1.0 / (1.0 + d * d * 0.16);
              col += u_sunc * (halo * halo * 0.34 + 0.13 / (1.0 + d * 0.42)) * (1.0 - 0.55 * u_moon);
              if (u_star > 0.01) {
                for (int k = 0; k < 2; k++) {
                  float gs = k == 0 ? 0.021 : 0.058;
                  vec2 g = p * gs, c = floor(g), f = fract(g) - 0.5;
                  vec3 r = fract(sin(vec3(dot(c, vec2(127.1, 311.7)), dot(c, vec2(269.5, 183.3)), dot(c, vec2(419.2, 371.9)))) * 43758.5453);
                  float dd = length(f - (r.xy - 0.5) * 0.8) / gs;
                  mediump float on = step(k == 0 ? 0.45 : 0.62, r.z), sz = k == 0 ? 1.2 + 1.6 * r.x * r.x : 0.9;
                  mediump float s = on * (smoothstep(sz + 0.8, sz * 0.4, dd) + (k == 0 ? 0.30 * r.x * r.x / (1.0 + dd * dd * 0.10) : 0.0)) * (0.60 + 0.40 * sin(u_time * (0.8 + 2.6 * r.x) + r.y * 40.0));
                  col += vec3(0.92, 0.95, 1.0) * s * u_star * (k == 0 ? 1.0 : 0.55) * smoothstep(0.72, 0.20, h);
                }
                mediump float river = nz(vec2(p.x * 0.16 + p.y * 0.30, p.y * 0.34 - p.x * 0.10) + 20.0).g;
                river *= smoothstep(260.0, 0.0, abs(p.y - 190.0 - (p.x - u_res.x * 0.5) * -0.26));
                col += mix(u_mid, vec3(0.75, 0.70, 0.95), 0.5) * river * 0.30 * u_star * smoothstep(0.75, 0.2, h);
              }
              if (u_aurora > 0.01) {
                mediump float sum = 0.0; mediump vec3 ac = vec3(0.0);
                for (int i = 0; i < 3; i++) {
                  float fi = float(i);
                  float x = p.x * (0.0021 + 0.0007 * fi) + fi * 2.1 + u_time * (0.05 + 0.02 * fi) + u_scroll * 0.00001;
                  float base = 210.0 + 60.0 * fi + 66.0 * sin(x * 1.7) + 34.0 * sin(x * 3.9 + u_time * 0.21);
                  mediump float ray = nz(vec2(p.x * 1.1 + 60.0 * sin(x * 2.3) + fi * 77.0, u_time * 2.4 + fi * 50.0)).r;
                  float up = base - p.y;
                  mediump float v = smoothstep(-14.0, 26.0, up) * exp(-max(up, 0.0) / (70.0 + 170.0 * ray)) * (0.25 + 0.95 * ray);
                  ac += v * mix(vec3(0.24, 1.0, 0.72), vec3(0.62, 0.36, 1.0), clamp(up / 230.0 + 0.16 * fi, 0.0, 1.0));
                }
                col += ac * u_aurora * 0.62;
              }
              mediump float disc = smoothstep(1.03, 0.97, d);
              if (disc > 0.0) {
                mediump vec3 face = u_sunc;
                if (u_moon > 0.01) {
                  vec2 q = (p - u_sun.xy) / u_sun.z;
                  mediump float sea = nz(q * 26.0 + 120.0).r * 0.6 + nz(q * 60.0 + 20.0).g * 0.4;
                  face = mix(face, u_sunc * mix(0.72, 1.02, smoothstep(0.30, 0.62, sea)) * (0.80 + 0.20 * sqrt(max(0.0, 1.0 - dot(q, q)))), u_moon);
                }
                col = mix(col, max(face, col), disc);
              }
              mediump float wisp = nz(vec2(p.x * 0.10 + u_scroll * 0.004 + u_time * 1.2, h * 330.0)).g * 0.62 + nz(vec2(p.x * 0.33 + u_scroll * 0.008 + u_time * 2.0, h * 700.0 + 60.0)).b * 0.38;
              wisp = smoothstep(0.52, 0.86, wisp) * smoothstep(0.02, 0.16, h) * smoothstep(0.62, 0.30, h);
              col = mix(col, mix(u_low, u_sunc, 0.45), wisp * 0.34 * (1.0 - 0.7 * u_star));
              col += (nz(p * 3.7 + 11.0).r - 0.5) * 0.012;
              outColor = vec4(col, 1.0);
            }
            """,
            // MIRROR
            HEAD + """
            uniform float u_y0, u_time, u_scroll, u_sun;
            uniform mediump vec3 u_low, u_mid, u_sunc;
            void main() {
              vec2 p = v_uv;
              float d = p.y - u_y0, far = 1.0 / (0.10 + d * 0.022);
              mediump float n = nz(vec2((p.x + u_scroll) * 0.20 * far + u_time * 2.0, d * 3.4 * far + 30.0 - u_time)).r * 0.6 + nz(vec2((p.x + u_scroll) * 0.52 * far - u_time * 3.0, d * 6.0 * far + 80.0)).g * 0.4;
              mediump float k = clamp(d / 170.0, 0.0, 1.0);
              mediump vec3 c = mix(u_low * 0.97, u_mid * 0.88, k);
              c = mix(c, u_low * 1.06, smoothstep(0.54, 0.72, n) * 0.34);
              c = mix(c, u_mid * 0.72, smoothstep(0.44, 0.28, n) * 0.30 * k);
              float dx = (p.x - u_sun) / (30.0 + d * 0.75);
              c += u_sunc * exp(-dx * dx) * (0.18 + 0.75 * smoothstep(0.48, 0.64, n));
              outColor = vec4(min(c, 1.0), 1.0);
            }
            """,
            // VEIL
            HEAD + """
            uniform mediump vec3 u_c;
            uniform float u_time, u_scroll;
            uniform mediump float u_k;
            uniform vec2 u_y;
            void main() {
              vec2 p = v_uv;
              mediump float n = nz(vec2(p.x * 0.11 + u_scroll * 0.11 + u_time * 3.0, p.y * 0.34 + u_time * 0.8)).r * 0.6 + nz(vec2(p.x * 0.29 + u_scroll * 0.29 - u_time * 2.0, p.y * 0.8 + 50.0)).g * 0.4;
              mediump float h = (p.y - u_y.x) / (u_y.y - u_y.x);
              mediump float a = smoothstep(0.0, 0.75, h + (n - 0.5) * 0.75) * u_k;
              outColor = vec4(u_c * a, a);
            }
            """,
            // SILK
            HEAD + """
            uniform float u_time, u_len;
            uniform mediump vec3 u_a, u_b;
            uniform mediump float u_soft;
            void main() {
              mediump float u = v_uv.x / u_len, v = v_uv.y;
              mediump float n = nz(vec2(v_uv.x * 0.30 - u_time * 90.0, v * 22.0 + 40.0)).r;
              mediump float f = nz(vec2(v_uv.x * 0.9 - u_time * 160.0, v * 60.0)).g;
              mediump float edge = smoothstep(1.0, 1.0 - u_soft, abs(v));
              mediump float core = exp(-v * v * 9.0);
              mediump vec3 c = mix(u_a, u_b, clamp(u + (n - 0.5) * 0.5 + v * 0.18, 0.0, 1.0));
              mediump float a = edge * (0.34 + 0.42 * smoothstep(0.30, 0.75, n) + 0.30 * core) * v_col.a;
              c = c * a + vec3(1.0) * core * f * f * 0.55 * v_col.a;
              outColor = vec4(c, a * 0.80);
            }
            """,
            // WING
            HEAD + """
            uniform float u_time;
            uniform mediump vec3 u_a, u_b, u_c;
            uniform mediump float u_lit, u_charge, u_melt;
            float eye(vec2 p, vec2 c, float r) { return length((p - c) * vec2(1.0, 1.0)) / r; }
            void main() {
              vec2 p = v_uv;
              mediump vec4 n = nz(p * vec2(90.0, 120.0)), m = nz(p * vec2(340.0, 60.0) + 40.0);
              float edge = 0.97 - 0.05 * sin(p.x * 34.0) - 0.035 * (n.r - 0.5) * 2.0;
              if (p.y > edge) discard;
              mediump float dust = 0.80 + 0.36 * (m.g - 0.5) + 0.30 * (n.b - 0.5);
              mediump vec3 c = mix(u_a, u_b, smoothstep(0.05, 0.85, p.x + 0.35 * (n.r - 0.5)));
              float ang = p.y / (0.12 + p.x) * 3.4;
              mediump float vein = smoothstep(0.10, 0.0, abs(fract(ang + 0.10 * n.g) - 0.5) - 0.02 * (1.0 - p.x)) * smoothstep(0.02, 0.2, p.x);
              c = mix(c, u_a * 0.55, vein * 0.55);
              mediump float band = smoothstep(0.030, 0.0, abs(p.y - 0.80 - 0.03 * sin(p.x * 20.0) - 0.02 * (n.g - 0.5)) - 0.018) + 0.6 * smoothstep(0.02, 0.0, abs(p.y - 0.70 - 0.05 * sin(p.x * 11.0)) - 0.006);
              c = mix(c, u_c, band * 0.62);
              float e = eye(p, vec2(0.60, 0.44), 0.17);
              mediump float ring = smoothstep(1.0, 0.94, e);
              c = mix(c, u_a * 0.35, ring);
              c = mix(c, u_c, ring * smoothstep(0.80, 0.70, e));
              c = mix(c, u_a * 0.25, ring * smoothstep(0.56, 0.48, e));
              c += u_c * (0.5 + 1.4 * u_charge) * smoothstep(0.34, 0.05, e);
              c += u_c * smoothstep(0.93, 1.0, p.y / edge) * 0.5;
              c = c * dust * u_lit + u_c * (0.10 + 0.55 * u_charge) * (vein * 0.7 + band * 0.6) * (0.7 + 0.3 * sin(u_time * 5.0 + p.x * 9.0));
              mediump float gone = nz(p * 150.0 + 9.0).r * 0.7 + n.g * 0.3 - u_melt * 1.15;
              if (gone < 0.0) discard;
              c += u_c * smoothstep(0.10, 0.0, gone) * step(0.001, u_melt) * 1.6;
              mediump float al = v_col.a * 0.96;
              outColor = vec4(c * al, al);
            }
            """,
            // FORM
            HEAD + """
            uniform float u_time;
            uniform mediump vec3 u_s, u_l, u_r, u_e;
            uniform mediump vec4 u_p;
            uniform mediump float u_flash;
            void main() {
              mediump vec3 q = v_col.rgb / max(v_col.a, 0.004);
              mediump float g = clamp((1.0 - v_col.a) * 2.0, 0.0, 1.0);
              mediump vec4 z = nz(v_uv), y = nz(v_uv * 2.9 + 31.0);
              mediump vec3 n = q * 2.0 - 1.0;
              n = normalize(n + vec3((z.r - 0.5) * 1.5 + (y.g - 0.5) * 0.8, (z.g - 0.5) * 1.5 + (y.b - 0.5) * 0.8, 0.0) * u_p.x);
              if (u_p.z > 0.001) {
                mediump float hold = z.b * 0.6 + y.r * 0.4 - u_p.z * 1.1;
                if (hold < 0.0) discard;
                g = max(g, smoothstep(0.12, 0.0, hold));
              }
              mediump float key = smoothstep(0.02, 0.92, dot(n, vec3(-0.46, 0.74, 0.49)) + (y.r - 0.5) * 0.16);
              mediump float sky = 0.62 + 0.38 * n.y;
              mediump float rim = pow(1.0 - clamp(n.z, 0.0, 1.0), 2.6) * (0.45 + 0.55 * n.y);
              mediump float shine = pow(max(dot(n, vec3(-0.27, 0.44, 0.86)), 0.0), 26.0);
              mediump vec3 c = u_s * sky * (0.86 + 0.28 * z.b) + u_l * key + u_r * rim + (u_l * 0.7 + 0.3) * shine * u_p.y;
              mediump float crack = (1.0 - smoothstep(0.015, 0.075, abs(z.g - 0.5))) * smoothstep(0.04, 0.55, g);
              mediump float hot = clamp(smoothstep(0.55, 1.0, g) + crack, 0.0, 1.0);
              c = mix(c, u_e * (1.05 + 0.25 * sin(u_time * 7.0 + v_uv.x * 0.05)) + vec3(0.35) * smoothstep(0.85, 1.0, g), hot);
              c = mix(c, vec3(1.0), u_flash);
              outColor = vec4(c * u_p.w, u_p.w);
            }
            """,
            // GRADE
            """
            #version 300 es
            precision highp float;
            uniform sampler2D u_noise;
            uniform sampler2D u_content;
            uniform vec2 u_invContent;
            uniform vec4 u_frame, u_wave;
            uniform vec2 u_focus, u_smear;
            uniform float u_radial, u_split, u_line, u_sun, u_time, u_scroll;
            uniform mediump vec3 u_sea, u_sunc, u_cold;
            uniform mediump float u_bloom, u_dark, u_grey, u_glowK;
            uniform sampler2D u_glow;
            uniform mediump vec4 u_flash;
            in vec2 v_uv;
            in mediump vec4 v_col;
            out mediump vec4 outColor;
            mediump vec4 nz(vec2 p) { return texture(u_noise, p * 0.00390625); }
            vec2 cu(vec2 q) { vec2 c = q * u_frame.x + u_frame.yz; return vec2(c.x * u_invContent.x, 1.0 - c.y * u_invContent.y); }
            mediump vec3 at(vec2 q) {
              if (q.y <= u_line) return textureLod(u_content, cu(q), 0.0).rgb;
              float d = q.y - u_line, wx = q.x + u_scroll, f = 1.0 / (0.55 + d * 0.0052);
              mediump float a = nz(vec2(wx * 0.16 * f + u_time * 4.0, d * 1.5 * f - u_time * 5.0)).r, b = nz(vec2(wx * 0.42 * f - u_time * 7.0, d * 3.6 * f + 60.0)).g, n = a * 0.6 + b * 0.4;
              vec2 m = vec2(q.x + (a - 0.5) * (5.0 + d * 0.16), u_line - d * 0.94 + (b - 0.5) * (3.0 + d * 0.20));
              m.y = min(m.y, u_line - 0.5);
              mediump vec3 c = textureLod(u_content, cu(m), clamp(d * 0.006, 0.0, 1.6)).rgb;
              mediump float k = clamp(0.10 + d * 0.0030, 0.0, 0.62);
              c = mix(c * 0.94, u_sea, k);
              c = mix(c, c * 1.22 + 0.03, smoothstep(0.54, 0.70, n) * 0.55);
              c *= 1.0 - 0.16 * smoothstep(0.44, 0.30, n);
              float dx = (q.x - u_sun) / (60.0 + d * 0.9);
              c += u_sunc * exp(-dx * dx) * smoothstep(0.52, 0.66, n) * 0.46;
              c += vec3(0.30) * smoothstep(3.2, 0.2, abs(d - 2.0 - 3.0 * (a - 0.5))) * (0.35 + 0.65 * b);
              return min(c, 1.0);
            }
            void main() {
              vec2 q = (v_uv - u_frame.yz) / u_frame.x;
              if (u_wave.w > 0.01) {
                vec2 d = q - u_wave.xy; float r = length(d) + 0.001, s = r - u_wave.z;
                q -= d / r * u_wave.w * exp(-s * s / 2600.0) * (s > 0.0 ? 1.0 : 0.55);
              }
              vec2 f = q - u_focus;
              mediump float away = smoothstep(70.0, 430.0, length(f * vec2(1.0, 1.25)));
              vec2 run = (f * u_radial + u_smear) * away, tint = normalize(f + 0.001) * u_split * away;
              float span = (length(run) + length(tint) * 2.0) * u_frame.x;
              mediump vec3 col;
              if (away < 0.001 || span < 0.6) col = at(q);
              else {
                int taps = span < 5.0 ? 5 : (span < 14.0 ? 9 : 13);
                mediump float inv = 1.0 / float(taps - 1), tone = 0.45 + 1.5 * clamp(u_split / 12.0, 0.0, 1.0);
                mediump vec3 sum = vec3(0.0), total = vec3(0.0);
                for (int i = 0; i < 13; i++) {
                  if (i >= taps) break;
                  mediump float t = float(i) * inv - 0.5;
                  mediump vec3 w = (1.0 - abs(t)) * vec3(1.0 - tone * t, 1.0, 1.0 + tone * t);
                  sum += at(q + run * t + tint * t * 2.0) * w; total += w;
                }
                col = sum / total;
              }
              vec2 g = cu(vec2(q.x, min(q.y, u_line)));
              vec2 o = u_invContent * 12.0;
              mediump vec3 b = textureLod(u_content, g + vec2(o.x, o.y * 0.4), 4.0).rgb + textureLod(u_content, g + vec2(-o.x * 0.4, o.y), 4.0).rgb + textureLod(u_content, g + vec2(-o.x, -o.y * 0.4), 4.0).rgb + textureLod(u_content, g + vec2(o.x * 0.4, -o.y), 4.0).rgb;
              mediump vec3 b2 = textureLod(u_content, g + o * 2.2, 5.6).rgb + textureLod(u_content, g - o * 2.2, 5.6).rgb + textureLod(u_content, g + vec2(o.x, -o.y) * 2.2, 5.6).rgb + textureLod(u_content, g + vec2(-o.x, o.y) * 2.2, 5.6).rgb;
              b = b * 0.25; b2 = b2 * 0.25;
              mediump vec3 hot = max(b - 0.62, 0.0) * 1.1 + max(b2 - 0.55, 0.0) * 1.2;
              col = 1.0 - (1.0 - col) * (1.0 - min(hot * u_bloom, 0.85));
              mediump vec3 halo = textureLod(u_glow, g, 0.0).rgb * u_glowK;
              col = 1.0 - (1.0 - col) * (1.0 - min(halo, 0.9));
              col = mix(col, col * col * (3.0 - 2.0 * col), 0.22);
              vec2 v = (v_uv - u_frame.yz) * u_invContent - 0.5;
              col *= 1.0 - u_dark * smoothstep(0.36, 0.86, length(v * vec2(1.0, 1.15))) * vec3(1.06, 0.92, 0.66); // 往冷里沉，不是往灰里沉：亮天的四角才不发脏
              mediump float lum = dot(col, vec3(0.30, 0.56, 0.14));
              col = mix(col, lum * u_cold, u_grey);
              col = mix(col, u_flash.rgb, u_flash.a);
              outColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
            """,
            // BEAM
            HEAD + """
            uniform float u_time, u_len;
            uniform mediump vec3 u_a, u_b;
            uniform mediump float u_grow;
            void main() {
              float v = abs(v_uv.y);
              mediump float n = nz(vec2(v_uv.x * 0.42 + u_time * 420.0, v_uv.y * 16.0 + u_time * 20.0)).r * 0.6 + nz(vec2(v_uv.x * 1.2 + u_time * 700.0, v_uv.y * 40.0 + 50.0)).g * 0.4;
              mediump float wide = u_grow * (0.62 + 0.38 * n);
              mediump float body = smoothstep(wide + 0.04, wide * 0.55, v), core = smoothstep(wide * 0.55, wide * 0.10, v);
              mediump float ends = smoothstep(0.0, 40.0, v_uv.x) * smoothstep(0.0, 40.0, u_len - v_uv.x);
              mediump vec3 c = mix(u_a, u_b, core);
              mediump float a = body * ends * v_col.a;
              outColor = vec4(c * a + u_b * core * 0.35 * a, a * (0.55 + 0.45 * core));
            }
            """,
            // GLASS
            HEAD + """
            uniform float u_time;
            uniform mediump vec3 u_a, u_b, u_l;
            uniform mediump float u_stars;
            void main() {
              vec2 p = v_uv;
              float r = length(p);
              if (r > 1.0) discard;
              mediump float z = sqrt(1.0 - r * r);
              vec2 s = p / (0.55 + 0.45 * z);
              float t = u_time * 0.7, ca = cos(t + r * 2.4), sa = sin(t + r * 2.4);
              vec2 w = vec2(s.x * ca - s.y * sa, s.x * sa + s.y * ca);
              mediump float n = nz(w * 34.0 + 60.0).r * 0.6 + nz(w * 80.0 + 20.0).g * 0.4;
              mediump vec3 c = mix(u_a, u_b, smoothstep(0.32, 0.72, n + 0.18 * p.y));
              mediump float rim = pow(1.0 - z, 1.7);
              c = c * (0.62 + 0.55 * z) + u_l * rim * 0.95;
              c += vec3(1.0) * smoothstep(0.22, 0.05, length((p - vec2(-0.36, -0.44)) * vec2(1.0, 1.5))) * 0.85;
              c += u_l * smoothstep(0.75, 1.0, r) * smoothstep(0.1, 0.9, p.y) * 0.5;
              vec2 g = w * 7.0; vec2 f = fract(g) - 0.5; float h = fract(sin(dot(floor(g), vec2(12.98, 78.23))) * 43758.5);
              c += vec3(1.0) * step(0.80, h) * smoothstep(0.16, 0.02, length(f)) * u_stars * z;
              mediump float a = smoothstep(1.0, 0.95, r) * v_col.a;
              outColor = vec4(c * a, a * 0.96);
            }
            """,
            // LIMB
            HEAD + """
            uniform sampler2D u_vol;
            uniform float u_time;
            uniform mediump vec3 u_s0, u_l0, u_s1, u_l1, u_s2, u_l2, u_rim, u_hot;
            uniform mediump vec4 u_p;
            void main() {
              vec2 st = v_uv * u_invTex;
              mediump vec4 t = texture(u_tex, st);
              if (t.a < 0.01) discard;
              mediump vec3 q = t.rgb / t.a, m = texture(u_vol, st).rgb;
              mediump vec4 k = v_col / max(v_col.a, 0.004);
              mediump float bb = k.b * 255.0, mir = step(127.5, bb), shade = (bb - 128.0 * mir) / 127.0;
              mediump vec2 r = k.rg * 2.0 - 1.0, w = q.rg * 2.0 - 1.0;
              w.x *= 1.0 - 2.0 * mir;
              mediump vec3 n = vec3(r.x * w.x - r.y * w.y, r.y * w.x + r.x * w.y, 0.0);
              n.z = sqrt(max(0.0, 1.0 - dot(w, w)));
              mediump float ao = q.b, heat = m.g;
              if (u_p.y > 0.001) {
                mediump float hold = nz(v_uv * 0.55).r * 0.55 + nz(v_uv * 1.7 + 30.0).g * 0.45 - u_p.y * 1.12;
                if (hold < 0.0) discard;
                heat = max(heat, smoothstep(0.10, 0.0, hold));
              }
              mediump vec3 s = mix(mix(u_s0, u_s2, m.r), u_s1, m.b), l = mix(mix(u_l0, u_l2, m.r), u_l1, m.b);
              mediump float key = smoothstep(0.0, 0.95, dot(n, vec3(-0.50, 0.70, 0.51))) * smoothstep(0.18, 0.80, ao);
              mediump float rim = 1.0 - n.z; rim = rim * rim * (0.42 + 0.58 * n.y) * ao;
              mediump float h = max(dot(n, vec3(-0.28, 0.40, 0.87)), 0.0), h8 = h * h; h8 *= h8; h8 *= h8;
              mediump float spec = h8 * h8 * h8 * h8 * (0.34 + 0.55 * m.b) + h8 * 0.09;
              mediump vec3 c = (s * (0.72 + 0.52 * n.y) * ao * 1.25 + l * key + u_rim * rim * 0.95 + (l * 0.6 + 0.4) * spec * ao) * (0.30 + 0.70 * shade);
              mediump float beat = 0.86 + 0.14 * sin(u_time * 5.0 + v_uv.x * 0.03);
              c = c * (1.0 - heat) + u_hot * heat * (0.80 + 0.75 * u_p.x) * beat + heat * heat * (0.10 + 0.62 * u_p.x);
              c += u_hot * u_p.x * 0.10 * ao;
              c = mix(c, vec3(1.0), u_p.z);
              mediump float al = t.a * u_p.w;
              outColor = vec4(min(c, 1.0) * al, al);
            }
            """,
            // SLASH
            HEAD + """
            uniform float u_time;
            uniform mediump vec3 u_a, u_b;
            uniform mediump float u_grow, u_fade;
            void main() {
              mediump float u = v_uv.x, v = v_uv.y;
              mediump float n = nz(vec2(u * 60.0 - u_time * 30.0, v * 46.0)).r, f = nz(vec2(u * 26.0 - u_time * 50.0, v * 150.0 + 40.0)).g;
              mediump float tail = smoothstep(0.0, 0.75, u) , tip = smoothstep(1.0, 0.985, u);
              mediump float wide = tail * u_grow, in0 = 1.0 - wide;
              mediump float body = smoothstep(in0 - 0.02, in0 + 0.35 * wide + 0.02, v + (n - 0.5) * 0.30 * wide) * smoothstep(1.0, 0.985, v);
              mediump float edge = smoothstep(0.86, 0.97, v) * smoothstep(1.0, 0.985, v), str = smoothstep(0.42, 0.72, f);
              mediump float a = (body * (0.42 + 0.58 * str) + edge) * tail * tip * u_fade;
              a *= smoothstep(1.0 - u_fade * 1.4, 1.2 - u_fade * 1.2, 0.3 + 0.7 * n + 0.35 * edge);
              mediump vec3 c = mix(u_a, u_b, clamp(edge + body * v * v * 0.55 * str, 0.0, 1.0));
              a = min(a, 1.0) * v_col.a;
              outColor = vec4(c * a + u_b * edge * a * 0.35, a * (0.60 + 0.40 * edge));
            }
            """,
            // ASH
            HEAD + """
            uniform float u_time;
            uniform vec2 u_box, u_org;
            uniform mediump vec4 u_dir, u_p;
            uniform mediump float u_k;
            uniform mediump vec3 u_hot, u_rim;
            void main() {
              mediump vec4 t = texture(u_tex, v_uv * u_invTex);
              if (t.a < 0.008) discard;
              vec3 q = v_col.rgb / max(v_col.a, 0.004);
              vec2 p = q.rg * u_box;
              mediump vec3 c = t.rgb / t.a * q.b;
              mediump float n = nz(p * 0.55 + 13.0).r * 0.62 + nz(p * 1.9 + 71.0).r * 0.38, f = nz(p * 5.1 + 7.0).g;
              mediump float d = length((p - u_org) / u_box) * 1.6;
              mediump float e = dot(q.rg, u_dir.xy) + u_dir.z * d + max(0.0, -u_dir.z) + max(0.0, -u_dir.y) + (n - 0.5) * u_dir.w - u_k;
              mediump float keep = smoothstep(-0.008, 0.008, e);
              mediump float flake = (1.0 - keep) * smoothstep(-0.20, -0.02, e) * smoothstep(0.56, 0.62, f + 0.30 * smoothstep(-0.14, 0.0, e));
              mediump float a = max(keep, flake);
              if (a < 0.01) discard;
              mediump float lum = dot(c, vec3(0.30, 0.55, 0.15));
              if (u_p.w > 0.0) { // 结冰：从脚底往上爬，前沿一圈白霜，里头一丝丝的冰纹
                mediump float up = u_p.w * 1.35 - (1.0 - q.g) - (n - 0.5) * 0.34, ice = smoothstep(0.0, 0.06, up), vein = smoothstep(0.035, 0.0, abs(nz(p * vec2(1.3, 1.1)).g - 0.5)) + smoothstep(0.02, 0.0, abs(nz(p * vec2(2.7, 2.2) + 40.0).r - 0.5)) * 0.6;
                mediump vec3 blue = mix(vec3(0.13, 0.30, 0.52), vec3(0.86, 0.96, 1.0), smoothstep(0.12, 0.92, lum * 0.80 + 0.32 * (f - 0.35))) + vec3(0.22, 0.28, 0.32) * vein;
                c = mix(c, blue, ice * 0.92);
                c += vec3(0.75, 0.90, 1.0) * smoothstep(0.10, 0.0, abs(up - 0.03));
              }
              if (u_p.z > 0.0) { // 烧成铁水：先从暗处透红，再整个亮起来，上头漂着一层黑皮
                mediump float flow = nz(p * vec2(1.7, 0.75) + vec2(0.0, -u_time * 42.0)).r * 0.6 + nz(p * vec2(3.6, 1.6) + vec2(9.0, -u_time * 70.0)).g * 0.4;
                mediump float hot = smoothstep(0.0, 1.0, u_p.z * 1.7 - 0.62 * lum - 0.25 * f);
                mediump vec3 lava = mix(vec3(0.62, 0.10, 0.02), vec3(1.0, 0.44, 0.08), smoothstep(0.30, 0.52, flow));
                lava = mix(lava, vec3(1.0, 0.90, 0.55), smoothstep(0.54, 0.74, flow));
                lava = mix(lava, vec3(0.10, 0.05, 0.05), u_dir.x * smoothstep(0.62, 0.38, flow));
                c = mix(c, lava * (0.42 + 1.25 * lum), hot * (0.80 + 0.20 * u_dir.x));
              }
              mediump float ember = smoothstep(u_p.y, 0.0, e), coal = smoothstep(u_p.x + u_p.y, u_p.y * 0.4, e);
              c = mix(c, c * vec3(0.16, 0.12, 0.16), coal * 0.9);
              c = mix(c, u_rim, ember * (0.55 + 0.45 * f));
              c = mix(c, u_hot, smoothstep(u_p.y * 0.5, 0.0, e) * (0.6 + 0.6 * f));
              a *= t.a * v_col.a;
              outColor = vec4(min(c, vec3(1.3)) * a, a * (1.0 - 0.60 * ember));
            }
            """,
            // ORB
            """
            #version 300 es
            precision highp float;
            uniform sampler2D u_content;
            uniform vec2 u_invContent;
            uniform vec4 u_frame, u_orb;
            uniform float u_k, u_time;
            uniform mediump vec3 u_rim;
            in vec2 v_uv;
            in mediump vec4 v_col;
            out mediump vec4 outColor;
            vec2 cu(vec2 q) { vec2 c = q * u_frame.x + u_frame.yz; return vec2(c.x * u_invContent.x, 1.0 - c.y * u_invContent.y); }
            void main() {
              vec2 q = (v_uv - u_frame.yz) / u_frame.x, d = q - u_orb.xy;
              float r = length(d) / u_orb.z;
              if (r > 1.12) { outColor = vec4(0.0); return; }
              float in6 = pow(min(r, 1.0), 6.0), f = 1.0 - 0.30 * in6 * u_k;
              vec2 s = d / u_orb.w * f, e = d / u_orb.w * 0.020 * in6 * u_k;
              mediump vec3 c = vec3(texture(u_content, cu(u_orb.xy + s + e)).r, texture(u_content, cu(u_orb.xy + s)).g, texture(u_content, cu(u_orb.xy + s - e)).b);
              vec2 n = d / u_orb.z;
              mediump float fres = pow(min(r, 1.0), 9.0), up = 0.5 - 0.5 * n.y;
              c = mix(c, u_rim * (0.35 + 0.65 * up), fres * 0.72 * u_k);
              vec2 h = n - vec2(-0.40, -0.60), h2 = mat2(0.83, 0.55, -0.55, 0.83) * h;
              mediump float shine = exp(-(h2.x * h2.x * 22.0 + h2.y * h2.y * 150.0)) * 0.80;
              vec2 g = n - vec2(0.52, 0.62);
              shine += exp(-dot(g, g) * 26.0) * 0.22;
              shine += smoothstep(0.035, 0.0, abs(r - 0.93)) * smoothstep(0.2, 0.9, dot(n, vec2(0.58, 0.81))) * 0.55;
              c += shine * u_k;
              mediump float a = smoothstep(1.0, 1.0 - 2.4 / u_orb.z, r);
              mediump float halo = smoothstep(1.12, 1.0, r) * (1.0 - a) * 0.45 * u_k;
              outColor = vec4(c * a + u_rim * halo, a + halo * 0.4);
            }
            """,
    };

    private GlPaint() {
    }
}
