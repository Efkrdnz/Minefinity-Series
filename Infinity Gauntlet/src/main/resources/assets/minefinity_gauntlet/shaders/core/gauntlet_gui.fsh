#version 150

uniform vec2 ScreenSize;
uniform vec2 Mouse;
uniform float Time;
uniform vec3 PrimaryColor;
uniform vec3 SecondaryColor;
uniform float Mode;
uniform float Alpha;

in vec4 vertexColor;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float value = 0.0;
    float amplitude = 0.55;
    for (int i = 0; i < 5; i++) {
        value += noise(p) * amplitude;
        p = p * 2.03 + vec2(17.1, 9.2);
        amplitude *= 0.48;
    }
    return value;
}

void main() {
    vec2 resolution = max(ScreenSize, vec2(1.0));
    vec2 uv = gl_FragCoord.xy / resolution;
    vec2 p = (gl_FragCoord.xy * 2.0 - resolution) / resolution.y;
    vec2 mouse = (Mouse * 2.0 - resolution) / resolution.y;
    float t = Time * 0.16;

    float nebula = fbm(p * 2.2 + vec2(t, -t * 0.63));
    float detail = fbm(p * 5.0 - vec2(t * 0.4, t * 0.2));
    float radial = length(p);
    float ring = exp(-22.0 * abs(radial - (0.48 + 0.035 * sin(Time * 0.7 + Mode))));
    float rays = pow(max(0.0, sin(atan(p.y, p.x) * (6.0 + mod(Mode, 3.0)) + radial * 12.0 - Time)), 8.0) / (1.0 + radial * 4.0);
    float grid = smoothstep(0.965, 1.0, cos((p.x + p.y * 0.18) * 42.0)) * smoothstep(0.15, 0.9, radial);
    float cursor = exp(-10.0 * length(p - mouse));
    float stars = step(0.992, hash21(floor(gl_FragCoord.xy / 3.0 + Mode * 29.0))) * (0.4 + 0.6 * sin(Time * 2.0 + gl_FragCoord.x));

    vec3 color = vec3(0.006, 0.008, 0.02);
    color += mix(SecondaryColor, PrimaryColor, nebula) * nebula * 0.34;
    color += PrimaryColor * (ring * 0.55 + rays * 0.15 + grid * 0.055 + cursor * 0.08);
    color += mix(vec3(1.0), PrimaryColor, 0.5) * max(stars, 0.0) * 0.65;
    color *= 1.0 - smoothstep(0.45, 1.25, radial) * 0.45;
    color += PrimaryColor * detail * 0.025;
    color *= 0.83 + 0.17 * smoothstep(0.0, 0.55, uv.y);

    if (Alpha < 0.99) {
        float edge = smoothstep(0.30, 1.15, radial);
        float wisps = smoothstep(0.48, 0.92, nebula + rays * 0.25) * edge;
        vec3 barrierColor = PrimaryColor * (0.12 + wisps * 0.58 + ring * 0.42);
        float barrierAlpha = Alpha * clamp(0.025 + edge * 0.62 + wisps * 0.18 + ring * 0.16, 0.0, 0.82);
        fragColor = vec4(barrierColor, barrierAlpha) * vertexColor;
        return;
    }

    fragColor = vec4(color, Alpha) * vertexColor;
}
