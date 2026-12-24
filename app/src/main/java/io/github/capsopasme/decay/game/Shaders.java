package io.github.capsopasme.decay.game;

/** AGSL 着色器源码。电脑预览用同一份（SkSL 兼容）。 */
public final class Shaders {
    public static final int SKY = 0, SMOKE = 1;
    public static final int COUNT = 2;
    /** 每个着色器的浮点参数名与长度、贴图参数名 */
    public static final String[][] FLOATS = {{"res:2", "time:1", "scroll:1", "sun:2"}, {"origin:2", "cell:1", "time:1", "size:2", "gain:1"}};
    public static final String[][] CHILDREN = {{"noise"}, {"noise", "dens"}};

    public static final String[] SRC = {
            // ---- 宣纸天色：朱砂残日、淡墨流云、地平线的雾
            "uniform shader noise;\n"
                    + "uniform float2 res;\n"
                    + "uniform float time;\n"
                    + "uniform float scroll;\n"
                    + "uniform float2 sun;\n"
                    + "half4 main(float2 p) {\n"
                    + "  float h = p.y / res.y;\n"
                    + "  float3 col = mix(float3(0.925,0.912,0.892), float3(0.962,0.955,0.930), smoothstep(0.0,0.55,h));\n"
                    + "  col = mix(col, float3(0.80,0.79,0.82), smoothstep(0.55,1.0,h));\n"
                    + "  float2 q = p + float2(scroll*0.03, 0.0);\n"
                    + "  col -= (noise.eval(q*1.1).r - 0.5) * 0.030;\n"
                    + "  float w = noise.eval(q*float2(0.10,0.34) + float2(time*1.3, 0.0)).g*0.7\n"
                    + "          + noise.eval(q*float2(0.27,0.80) + float2(time*3.0, 40.0)).b*0.3;\n"
                    + "  col = mix(col, float3(0.60,0.57,0.68), smoothstep(0.52,0.80,w) * 0.42 * (1.0 - smoothstep(0.10,0.66,h)));\n"
                    + "  float d = distance(p, sun) + (noise.eval(p*0.9).b - 0.5)*16.0 + (noise.eval(p*3.1).r - 0.5)*7.0;\n"
                    + "  float disc = smoothstep(108.0, 101.0, d);\n"
                    + "  float3 red = mix(float3(0.72,0.16,0.14), float3(0.89,0.42,0.28), smoothstep(-90.0,100.0, p.y - sun.y));\n"
                    + "  red += (noise.eval(q*float2(0.5,1.7)).g - 0.5) * 0.16;\n"
                    + "  col = mix(col, red, disc * 0.90);\n"
                    + "  col = mix(col, float3(0.90,0.55,0.45), (1.0 - smoothstep(105.0, 215.0, d)) * (1.0 - disc) * 0.22);\n"
                    + "  float band = noise.eval(float2(p.x*0.16 + scroll*0.05 + time*4.0, p.y*0.9)).r;\n"
                    + "  float cloud = smoothstep(0.50,0.78,band) * (1.0 - smoothstep(14.0, 52.0, abs(p.y - sun.y - 34.0)));\n"
                    + "  col = mix(col, float3(0.955,0.945,0.920), cloud * 0.92);\n"
                    + "  return half4(col, 1.0);\n"
                    + "}\n",
            // ---- 护身死气：把烟场放大，用噪声扭出丝缕，做出墨色晕开和边缘的水痕
            "uniform shader noise;\n"
                    + "uniform shader dens;\n"
                    + "uniform float2 origin;\n"
                    + "uniform float cell;\n"
                    + "uniform float time;\n"
                    + "uniform float2 size;\n"
                    + "uniform float gain;\n"
                    + "half4 main(float2 p) {\n"
                    + "  float2 g = (p - origin) / cell;\n"
                    + "  float2 n1 = noise.eval(p*0.42 + float2(time*19.0, time*27.0)).rg - 0.5;\n"
                    + "  float2 n2 = noise.eval(p*1.35 + float2(-time*44.0, time*58.0)).gb - 0.5;\n"
                    + "  g += n1*13.0 + n2*4.5;\n"
                    + "  if (g.x < 0.5 || g.y < 0.5 || g.x > size.x - 0.5 || g.y > size.y - 0.5) return half4(0.0);\n"
                    + "  half4 s = dens.eval(g);\n"
                    + "  float d = s.r;\n"
                    + "  float v = s.g;\n"
                    + "  if (d + v < 0.012) return half4(0.0);\n"
                    + "  float grain = noise.eval(p*float2(0.8,2.3) + float2(time*70.0, time*31.0)).b;\n"
                    + "  float body = smoothstep(0.035, 0.80, d * (0.35 + 1.3*grain));\n"
                    + "  float edge = smoothstep(0.08,0.17,d) * (1.0 - smoothstep(0.17,0.30,d));\n"
                    + "  float a = body*0.68 + edge*0.40*grain;\n"
                    + "  float3 col = mix(float3(0.27,0.23,0.34), float3(0.10,0.04,0.18), body);\n"
                    + "  float ridge = clamp(1.0 - abs(noise.eval(p*float2(0.7,1.5) + n1*26.0 + float2(time*31.0, time*83.0)).g - 0.5)*3.4, 0.0, 1.0);\n"
                    + "  float va = smoothstep(0.08, 0.78, v * (0.14 + 0.45*grain + 1.35*ridge*ridge));\n"
                    + "  col = mix(col, float3(0.52,0.22,0.86), va);\n"
                    + "  a = max(a, va*0.66);\n"
                    + "  a *= gain;\n"
                    + "  return half4(col*a, a);\n"
                    + "}\n"
    };
}
