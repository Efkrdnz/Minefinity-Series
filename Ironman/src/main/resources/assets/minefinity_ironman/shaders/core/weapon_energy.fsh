#version 150

uniform float Time;

in vec2 texCoord0;
in vec4 fxData;
out vec4 fragColor;

float hash21(vec2 p, float seed) {
    return fract(sin(dot(p, vec2(127.1, 311.7)) + seed * 17.17) * 43758.5453);
}

float valueNoise(vec2 p, float seed) {
    vec2 cell = floor(p);
    vec2 local = fract(p);
    local = local * local * (3.0 - 2.0 * local);
    float a = hash21(cell, seed);
    float b = hash21(cell + vec2(1.0, 0.0), seed);
    float c = hash21(cell + vec2(0.0, 1.0), seed);
    float d = hash21(cell + vec2(1.0, 1.0), seed);
    return mix(mix(a, b, local.x), mix(c, d, local.x), local.y);
}

float fbm(vec2 p, float seed) {
    float value = 0.0;
    float weight = 0.56;
    for (int octave = 0; octave < 4; octave++) {
        value += valueNoise(p, seed + float(octave) * 9.13) * weight;
        p = p * 2.07 + vec2(2.31, -1.77);
        weight *= 0.48;
    }
    return value;
}

void main() {
    float mode = fxData.r;
    float age = fxData.g;
    float seed = fxData.b * 101.0 + 0.37;
    float opacity = fxData.a;
    vec2 uv = texCoord0;
    vec2 p = uv * 2.0 - 1.0;

    float flow = Time * (2.2 + mode * 3.4) + seed;
    float coarse = fbm(vec2(uv.x * 8.0 - flow, uv.y * 3.4 + flow * 0.17), seed);
    float fine = fbm(vec2(uv.x * 19.0 + flow * 1.7, uv.y * 7.0 - flow * 0.31), seed + 23.0);
    float pulse = 0.72 + 0.28 * sin((uv.x * 15.0 - flow * 3.1) + fine * 4.0);
    float broken = smoothstep(0.34, 0.82, coarse + fine * 0.38);

    vec3 cyan = vec3(0.05, 0.78, 1.70);
    vec3 paleCyan = vec3(0.65, 1.55, 2.35);
    vec3 whiteCore = vec3(2.20, 2.42, 2.60);
    vec3 amber = vec3(1.90, 0.48, 0.035);
    vec3 gold = vec3(2.20, 1.25, 0.18);
    vec3 smoke = vec3(0.34, 0.38, 0.44);

    vec3 color;
    float alpha;
    bool arcFlash = mode > 0.895 && mode < 0.925;
    bool flareProfile = mode > 0.72;
    if (arcFlash) {
        float radius = length(p);
        float disc = 1.0 - smoothstep(0.18, 0.98, radius);
        float hotCore = 1.0 - smoothstep(0.0, 0.34, radius);
        float ring = 1.0 - smoothstep(0.035, 0.13,
                abs(radius - mix(0.25, 0.72, age)));
        float angle = atan(p.y, p.x);
        float spokes = pow(abs(sin(angle * 7.0 + seed + flow * 0.62)), 18.0)
                * (1.0 - smoothstep(0.16, 0.92, radius));
        float shimmer = 0.72 + fine * 0.36 + sin(flow * 1.7 + radius * 24.0) * 0.08;
        alpha = (disc * (0.42 + hotCore * 0.62) + ring * 0.74 + spokes * 0.30)
                * shimmer;
        color = mix(cyan, paleCyan, 0.48 + fine * 0.34);
        color += whiteCore * (hotCore * 0.94 + ring * 0.46);
    } else if (flareProfile) {
        float radius = length(p + vec2((coarse - 0.5) * 0.10, (fine - 0.5) * 0.08));
        float disc = 1.0 - smoothstep(0.28, 1.0, radius);
        float ring = 1.0 - smoothstep(0.05, 0.22, abs(radius - mix(0.28, 0.78, age)));
        float spokes = pow(abs(sin(atan(p.y, p.x) * 5.0 + seed + flow)), 13.0);
        alpha = disc * (0.34 + broken * 0.48) + ring * 0.82 + spokes * disc * 0.24;
        if (mode > 0.91) {
            color = mix(paleCyan, whiteCore, disc * 0.72 + fine * 0.20);
        } else if (mode > 0.83) {
            color = mix(smoke, amber, broken * 0.48) * (0.48 + disc * 0.62);
        } else {
            color = mix(amber, gold, coarse);
            color += whiteCore * ring * 0.82;
        }
    } else {
        float surface = 0.60 + broken * 0.42 + pulse * 0.32;
        alpha = surface;
        if (mode < 0.19) {
            color = mix(cyan, paleCyan, fine);
            if (mode < 0.11)
                color = mix(paleCyan, whiteCore, 0.68 + fine * 0.25);
        } else if (mode < 0.43) {
            color = mix(cyan, paleCyan, coarse);
            if (mode < 0.30)
                color = mix(paleCyan, whiteCore, 0.76 + fine * 0.20);
            alpha *= 0.78 + pulse * 0.35;
        } else {
            color = mix(amber, gold, coarse);
            if (mode < 0.53)
                color = mix(gold, whiteCore, 0.42 + fine * 0.28);
            alpha *= 0.70 + broken * 0.45;
        }
    }

    float lifeFade = 1.0 - smoothstep(0.78, 1.0, age);
    alpha = clamp(alpha * opacity * max(0.12, lifeFade), 0.0, 1.0);
    if (alpha < 0.012)
        discard;
    fragColor = vec4(color, alpha);
}
