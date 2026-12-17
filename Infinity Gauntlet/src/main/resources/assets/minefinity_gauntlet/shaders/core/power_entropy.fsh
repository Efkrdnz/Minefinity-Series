#version 150

uniform float Time;

in vec2 texCoord0;
in vec4 fxData;
out vec4 fragColor;

float hash21(vec2 p, float seed) {
    return fract(sin(dot(p, vec2(127.1, 311.7)) + seed * 19.19) * 43758.5453);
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
    float sum = 0.0;
    float weight = 0.55;
    for (int octave = 0; octave < 5; octave++) {
        sum += valueNoise(p, seed + float(octave) * 7.31) * weight;
        p = p * 2.03 + vec2(3.17, -1.83);
        weight *= 0.49;
    }
    return sum;
}

mat2 rotate2d(float angle) {
    float s = sin(angle);
    float c = cos(angle);
    return mat2(c, -s, s, c);
}

void main() {
    float mode = fxData.r;
    float age = fxData.g;
    float seed = fxData.b * 97.0 + 0.73;
    float opacity = fxData.a;
    vec2 p = texCoord0 * 2.0 - 1.0;

    float localTime = Time * mix(0.52, 1.45, mode) + seed;
    p = rotate2d(seed * 2.73 + sin(localTime * 0.21) * 0.17) * p;

    bool auraProfile = mode < 0.18;
    bool trailProfile = mode >= 0.38 && mode < 0.62;
    bool destructionProfile = mode >= 0.67;

    vec2 aspect = auraProfile ? vec2(1.48, 0.70) : (trailProfile ? vec2(0.72, 1.35) : vec2(0.92, 1.05));
    vec2 flow = vec2(localTime * (trailProfile ? -0.72 : 0.21), localTime * (auraProfile ? -0.44 : 0.16));
    float warpA = fbm(p * 2.25 + flow, seed);
    float warpB = fbm(p.yx * 3.10 - flow * 0.63 + vec2(6.4, -2.7), seed + 13.0);
    vec2 q = p + vec2(warpA - 0.48, warpB - 0.52) * (destructionProfile ? 0.72 : 0.48);
    q += vec2(0.14 * p.y * p.y - 0.09, -0.11 * p.x + 0.07 * p.x * p.x);

    float coarse = fbm(q * 3.2 + vec2(-localTime * 0.18, localTime * 0.12), seed + 29.0);
    float fine = fbm(q * 8.7 - vec2(localTime * 0.33, localTime * 0.19), seed + 51.0);
    float lopsidedDistance = length(q * aspect + vec2((coarse - 0.5) * 0.25, (warpB - 0.5) * 0.19));
    lopsidedDistance += p.x * 0.10 - p.y * 0.055 + (fine - 0.5) * 0.30;
    float envelope = 1.0 - smoothstep(0.38, 1.16, lopsidedDistance);

    float ridge = 1.0 - abs(fine * 2.0 - 1.0);
    ridge = pow(clamp(ridge, 0.0, 1.0), destructionProfile ? 7.0 : 10.0);
    float brokenCells = smoothstep(0.61, 0.88, coarse + ridge * 0.18);
    float voidCuts = smoothstep(0.73, 0.94, fbm(q * 5.4 + vec2(8.1, -4.6), seed + 71.0));

    float slashOffset = (warpA - 0.5) * 0.56 + sin(seed * 5.0) * 0.13;
    float slash = 1.0 - smoothstep(0.025, 0.15, abs(q.y - q.x * (0.22 + seed * 0.013) - slashOffset));
    slash *= 1.0 - smoothstep(0.48, 1.42, abs(q.x) + abs(q.y) * 0.34);
    float counterSlash = 1.0 - smoothstep(0.018, 0.10, abs(q.y + q.x * 0.77 + (warpB - 0.5) * 0.38));
    counterSlash *= 1.0 - smoothstep(0.30, 1.10, abs(q.y) + abs(q.x) * 0.46);

    float density = envelope * (0.36 + brokenCells * 0.72 + ridge * 1.18 + slash * 0.82 + counterSlash * 0.48);
    density *= 1.0 - voidCuts * (destructionProfile ? 0.42 : 0.62);
    density = clamp(density, 0.0, 1.45);

    float lifeFade = auraProfile ? 1.0 : 1.0 - smoothstep(0.70, 1.0, age);
	float ignition = 0.35 + smoothstep(0.0, 0.12, age) * 0.65;
    density *= lifeFade * ignition;

    vec3 abyss = vec3(0.055, 0.002, 0.18);
    vec3 violet = vec3(0.54, 0.015, 1.35);
    vec3 magenta = vec3(1.48, 0.025, 1.05);
    vec3 electricBlue = vec3(0.16, 0.48, 1.72);
    vec3 hotCore = vec3(2.15, 1.30, 2.55);

    vec3 color = mix(abyss, violet, clamp(coarse * 1.22, 0.0, 1.0));
    color = mix(color, magenta, brokenCells * (0.42 + mode * 0.38));
    color += electricBlue * counterSlash * (0.45 + mode * 0.55);
    color += hotCore * ridge * ridge * (destructionProfile ? 1.12 : 0.62);
    color *= 0.76 + fine * 0.58;

    float alpha = clamp(density * opacity, 0.0, 1.0);
    if (alpha < 0.012)
        discard;
    fragColor = vec4(color, alpha);
}
