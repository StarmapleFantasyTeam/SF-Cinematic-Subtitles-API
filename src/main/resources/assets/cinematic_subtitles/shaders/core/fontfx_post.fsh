#version 150

uniform sampler2D Sampler0;
uniform vec2 InSize;
uniform float Time;
uniform float Burst;
uniform float Chroma;
uniform float TearPx;
uniform float TearWindow;
uniform float Jitter;
uniform float Flicker;
uniform float Seed;
uniform float BloomStrength;
uniform float BloomRadius;
uniform float AlphaMult;

in vec2 texCoord;
in vec4 vertColor;

out vec4 fragColor;

float hash(float n) {
    return fract(sin(n * 127.1 + Seed * 311.7) * 43758.5453);
}

void main() {
    // 离屏缓冲方向对齐（quad 传入的 uv 以左上为原点）
    vec2 uv = vec2(texCoord.x, 1.0 - texCoord.y);
    float tick = floor(Time * 20.0);
    float jitterScale = 0.35 + 0.65 * Burst;

    // ---- 横带撕裂：波内按时间触发的带级横移 ----
    float bands = 18.0;
    float band = floor(uv.y * bands);
    float tear = 0.0;
    if (Burst > 0.001 && TearPx > 0.001) {
        float w = hash(band * 13.7 + tick * 7.3);
        if (w > 0.72) {
            tear = (hash(band * 91.3 + tick * 5.1) - 0.5) * 2.0 * TearPx / InSize.x;
        }
    }

    // ---- 微抖 ----
    float jx = (hash(tick * 3.1) - 0.5) * 2.0 * Jitter / InSize.x * jitterScale;
    float jy = (hash(tick * 5.9 + 11.0) - 0.5) * 2.0 * Jitter / InSize.y * jitterScale;
    vec2 shift = vec2(tear + jx, jy);

    // ---- RGB 色差 ----
    vec2 off = vec2(Chroma / InSize.x * jitterScale, 0.0);
    vec4 texR = texture(Sampler0, uv + shift + off);
    vec4 texG = texture(Sampler0, uv + shift);
    vec4 texB = texture(Sampler0, uv + shift - off);
    vec3 rgb = vec3(texR.r, texG.g, texB.b);
    float a = max(max(texR.a, texG.a), texB.a);

    // ---- bloom：8 方向邻域亮度加色（外扩光晕）----
    if (BloomStrength > 0.001) {
        vec3 bloom = vec3(0.0);
        float r = BloomRadius;
        bloom += texture(Sampler0, uv + shift + vec2( r, 0.0) / InSize).rgb;
        bloom += texture(Sampler0, uv + shift + vec2(-r, 0.0) / InSize).rgb;
        bloom += texture(Sampler0, uv + shift + vec2(0.0,  r) / InSize).rgb;
        bloom += texture(Sampler0, uv + shift + vec2(0.0, -r) / InSize).rgb;
        bloom += texture(Sampler0, uv + shift + vec2( r,  r) / InSize * 0.707).rgb;
        bloom += texture(Sampler0, uv + shift + vec2(-r,  r) / InSize * 0.707).rgb;
        bloom += texture(Sampler0, uv + shift + vec2( r, -r) / InSize * 0.707).rgb;
        bloom += texture(Sampler0, uv + shift + vec2(-r, -r) / InSize * 0.707).rgb;
        bloom /= 8.0;
        rgb += bloom * BloomStrength;
        a = max(a, length(bloom) * min(1.0, BloomStrength));
    }

    // ---- alpha 闪烁（波内）----
    if (Burst > 0.001 && Flicker > 0.001) {
        a *= mix(1.0, hash(tick * 9.7 + 3.0), Flicker * Burst);
    }

    // ---- 轻扫描线（低幅度，光敏友好）----
    float scan = 0.95 + 0.05 * sin(uv.y * InSize.y * 1.5 + Time * 8.0);
    fragColor = vec4(rgb * scan, a) * vertColor * vec4(1.0, 1.0, 1.0, AlphaMult);
}
