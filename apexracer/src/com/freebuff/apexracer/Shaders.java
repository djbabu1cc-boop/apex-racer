package com.freebuff.apexracer;

final class Shaders {
    private Shaders() {}

    static final String OBJECT_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNormal;\n" +
            "layout(location=2) in vec2 aUV;\n" +
            "layout(location=3) in vec3 aColor;\n" +
            "layout(location=4) in float aShine;\n" +
            "uniform mat4 uMVP;\n" +
            "uniform mat4 uModel;\n" +
            "out vec3 vWorld;\n" +
            "out vec3 vNormal;\n" +
            "out vec2 vUV;\n" +
            "out vec3 vColor;\n" +
            "out float vShine;\n" +
            "void main(){\n" +
            "  vec4 w = uModel * vec4(aPos,1.0);\n" +
            "  vWorld = w.xyz;\n" +
            "  vNormal = mat3(uModel) * aNormal;\n" +
            "  vUV = aUV;\n" +
            "  vColor = aColor;\n" +
            "  vShine = aShine;\n" +
            "  gl_Position = uMVP * vec4(aPos,1.0);\n" +
            "}\n";

    static final String OBJECT_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec3 vWorld;\n" +
            "in vec3 vNormal;\n" +
            "in vec2 vUV;\n" +
            "in vec3 vColor;\n" +
            "in float vShine;\n" +
            "uniform vec3 uCam;\n" +
            "uniform vec3 uSunDir;\n" +
            "uniform vec3 uSunColor;\n" +
            "uniform vec3 uSkyColor;\n" +
            "uniform vec3 uGroundAmb;\n" +
            "uniform vec3 uFogColor;\n" +
            "uniform float uFogDensity;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform float uTexAmount;\n" +
            "uniform vec3 uTint;\n" +
            "uniform float uEmissive;\n" +
            "uniform vec3 uEmissiveColor;\n" +
            "uniform float uAlpha;\n" +
            "out vec4 fragColor;\n" +
            "void main(){\n" +
            "  vec3 N = normalize(vNormal);\n" +
            "  if(!gl_FrontFacing) N = -N;\n" +
            "  vec3 base = vColor * uTint;\n" +
            "  if(uTexAmount > 0.001) base *= mix(vec3(1.0), texture(uTex, vUV).rgb, uTexAmount);\n" +
            "  vec3 V = normalize(uCam - vWorld);\n" +
            "  vec3 L = normalize(uSunDir);\n" +
            "  float ndl = max(dot(N,L), 0.0);\n" +
            "  float hemi = 0.5 + 0.5 * N.y;\n" +
            "  vec3 amb = mix(uGroundAmb, uSkyColor, hemi);\n" +
            "  vec3 H = normalize(L + V);\n" +
            "  float shin = 10.0 + 120.0 * vShine;\n" +
            "  float spec = pow(max(dot(N,H), 0.0), shin) * (0.04 + 0.95 * vShine);\n" +
            "  float fres = pow(1.0 - max(dot(N,V), 0.0), 4.0) * (0.05 + 0.4 * vShine);\n" +
            "  vec3 col = base * (amb + uSunColor * ndl) + uSunColor * spec * ndl + uSunColor * fres;\n" +
            "  col = mix(col, uEmissiveColor, uEmissive);\n" +
            "  float d = length(uCam - vWorld);\n" +
            "  float fog = 1.0 - exp(-pow(d * uFogDensity, 2.0));\n" +
            "  col = mix(col, uFogColor, clamp(fog, 0.0, 1.0));\n" +
            "  fragColor = vec4(col, uAlpha);\n" +
            "}\n";

    static final String SKY_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec2 aPos;\n" +
            "out vec2 vNdc;\n" +
            "void main(){ vNdc = aPos; gl_Position = vec4(aPos, 0.999, 1.0); }\n";

    static final String SKY_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec2 vNdc;\n" +
            "uniform vec3 uRight, uUp, uFwd;\n" +
            "uniform vec2 uTanFov;\n" +
            "uniform vec3 uTop, uBottom, uSunDir, uSunColor, uFogColor;\n" +
            "out vec4 fragColor;\n" +
            "float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1,311.7))) * 43758.5453); }\n" +
            "float noise(vec2 p){\n" +
            "  vec2 i = floor(p), f = fract(p);\n" +
            "  f = f*f*(3.0-2.0*f);\n" +
            "  return mix(mix(hash(i), hash(i+vec2(1,0)), f.x),\n" +
            "             mix(hash(i+vec2(0,1)), hash(i+vec2(1,1)), f.x), f.y);\n" +
            "}\n" +
            "void main(){\n" +
            "  vec3 rd = normalize(uFwd + uRight*vNdc.x*uTanFov.x + uUp*vNdc.y*uTanFov.y);\n" +
            "  float h = clamp(rd.y, 0.0, 1.0);\n" +
            "  vec3 col = mix(uBottom, uTop, pow(h, 0.55));\n" +
            "  col = mix(uFogColor, col, smoothstep(-0.06, 0.12, rd.y));\n" +
            "  if(rd.y > 0.015){\n" +
            "    vec2 uv = rd.xz / (rd.y + 0.30) * 1.5;\n" +
            "    float n = noise(uv*1.1)*0.55 + noise(uv*2.7)*0.3 + noise(uv*6.3)*0.15;\n" +
            "    n = smoothstep(0.52, 0.86, n) * smoothstep(0.015, 0.30, rd.y);\n" +
            "    col = mix(col, mix(vec3(0.97,0.97,1.0), uSunColor, 0.30), n*0.85);\n" +
            "  }\n" +
            "  float sd = max(dot(rd, normalize(uSunDir)), 0.0);\n" +
            "  col += uSunColor * pow(sd, 1400.0) * 14.0;\n" +
            "  col += uSunColor * pow(sd, 16.0) * 0.20;\n" +
            "  fragColor = vec4(col, 1.0);\n" +
            "}\n";

    static final String ROAD_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec3 vWorld;\n" +
            "in vec3 vNormal;\n" +
            "in vec2 vUV;\n" +
            "in vec3 vColor;\n" +
            "in float vShine;\n" +
            "uniform vec3 uCam;\n" +
            "uniform vec3 uSunDir;\n" +
            "uniform vec3 uSunColor;\n" +
            "uniform vec3 uSkyColor;\n" +
            "uniform vec3 uGroundAmb;\n" +
            "uniform vec3 uFogColor;\n" +
            "uniform float uFogDensity;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform float uKind;\n" +
            "out vec4 fragColor;\n" +
            "void main(){\n" +
            "  vec3 N = normalize(vNormal);\n" +
            "  if(!gl_FrontFacing) N = -N;\n" +
            "  vec3 base;\n" +
            "  if(uKind < 0.5){\n" +
            "    base = texture(uTex, vUV * vec2(3.0, 1.0)).rgb * vec3(0.42, 0.42, 0.46);\n" +
            "    float wear = 1.0 - 0.14 * (1.0 - smoothstep(0.0, 0.16, abs(vUV.x - 0.5)));\n" +
            "    base *= wear;\n" +
            "    float aa = fwidth(vUV.x) * 1.5 + 0.0008;\n" +
            "    float e = min(vUV.x, 1.0 - vUV.x);\n" +
            "    float edge = 1.0 - smoothstep(0.012 - aa, 0.014 + aa, e);\n" +
            "    float dash = step(0.55, fract(vUV.y * 0.85));\n" +
            "    float cx = abs(vUV.x - 0.5);\n" +
            "    float center = (1.0 - smoothstep(0.005, 0.008 + aa, cx)) * dash;\n" +
            "    float mark = clamp(edge + center, 0.0, 1.0);\n" +
            "    base = mix(base, vec3(0.88, 0.88, 0.84), mark * 0.92);\n" +
            "  } else {\n" +
            "    float s = step(0.5, fract(vUV.y));\n" +
            "    base = mix(vec3(0.80, 0.13, 0.11), vec3(0.90, 0.90, 0.88), s);\n" +
            "  }\n" +
            "  vec3 V = normalize(uCam - vWorld);\n" +
            "  vec3 L = normalize(uSunDir);\n" +
            "  float ndl = max(dot(N,L), 0.0);\n" +
            "  vec3 amb = mix(uGroundAmb, uSkyColor, 0.5 + 0.5*N.y);\n" +
            "  vec3 H = normalize(L + V);\n" +
            "  float spec = pow(max(dot(N,H),0.0), 60.0) * 0.18;\n" +
            "  vec3 col = base * (amb + uSunColor * ndl) + uSunColor * spec * ndl;\n" +
            "  float d = length(uCam - vWorld);\n" +
            "  float fog = 1.0 - exp(-pow(d * uFogDensity, 2.0));\n" +
            "  col = mix(col, uFogColor, clamp(fog, 0.0, 1.0));\n" +
            "  fragColor = vec4(col, 1.0);\n" +
            "}\n";

    static final String SHADOW_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=2) in vec2 aUV;\n" +
            "uniform mat4 uMVP;\n" +
            "out vec2 vUV;\n" +
            "void main(){ vUV = aUV; gl_Position = uMVP * vec4(aPos, 1.0); }\n";

    static final String SHADOW_FS =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vUV;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform float uAlpha;\n" +
            "out vec4 fragColor;\n" +
            "void main(){ fragColor = vec4(0.0, 0.0, 0.0, texture(uTex, vUV).a * uAlpha); }\n";
}
