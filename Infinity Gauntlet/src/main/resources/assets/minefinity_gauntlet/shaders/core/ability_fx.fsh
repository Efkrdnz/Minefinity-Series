#version 150

uniform float Time;

in vec2 texCoord0;
in vec4 fxData;
out vec4 fragColor;

float hash21(vec2 point, float seed) {
    return fract(sin(dot(point, vec2(127.1, 311.7)) + seed * 17.17) * 43758.5453);
}

float valueNoise(vec2 point, float seed) {
    vec2 cell = floor(point);
    vec2 local = fract(point);
    local = local * local * (3.0 - 2.0 * local);
    float a = hash21(cell, seed);
    float b = hash21(cell + vec2(1.0, 0.0), seed);
    float c = hash21(cell + vec2(0.0, 1.0), seed);
    float d = hash21(cell + vec2(1.0, 1.0), seed);
    return mix(mix(a, b, local.x), mix(c, d, local.x), local.y);
}

float fbm(vec2 point, float seed) {
    float total = 0.0;
    float weight = 0.54;
    for (int octave = 0; octave < 5; octave++) {
        total += valueNoise(point, seed + float(octave) * 11.31) * weight;
        point = point * 2.04 + vec2(2.71, -1.93);
        weight *= 0.48;
    }
    return total;
}

mat2 rotate2d(float angle) {
    float sine = sin(angle);
    float cosine = cos(angle);
    return mat2(cosine, -sine, sine, cosine);
}

float lineDistance(vec2 point, vec2 first, vec2 second) {
    vec2 axis = second - first;
    float progress = clamp(dot(point - first, axis) / max(dot(axis, axis), 0.0001), 0.0, 1.0);
    return length(point - first - axis * progress);
}

void palette(float stone, float seed, float noiseValue, out vec3 lowColor, out vec3 highColor, out vec3 coreColor) {
    if (stone < 0.5) {
        lowColor = vec3(0.025, 0.20, 0.68);
        highColor = vec3(0.18, 0.82, 1.85);
        coreColor = vec3(0.78, 0.98, 2.25);
    } else if (stone < 1.5) {
        lowColor = vec3(0.16, 0.01, 0.46);
        highColor = vec3(0.88, 0.06, 1.62);
        coreColor = vec3(2.10, 0.82, 2.48);
    } else if (stone < 2.5) {
        lowColor = vec3(0.42, 0.006, 0.035);
        highColor = vec3(1.72, 0.07, 0.18);
        coreColor = vec3(2.48, 0.84, 0.66);
    } else if (stone < 3.5) {
        lowColor = vec3(0.012, 0.33, 0.12);
        highColor = vec3(0.14, 1.48, 0.48);
        coreColor = vec3(0.88, 2.25, 1.08);
    } else if (stone < 4.5) {
        lowColor = vec3(0.48, 0.07, 0.006);
        highColor = vec3(1.82, 0.42, 0.025);
        coreColor = vec3(2.48, 1.58, 0.48);
    } else if (stone < 5.5) {
        lowColor = vec3(0.48, 0.25, 0.006);
        highColor = vec3(1.82, 1.18, 0.06);
        coreColor = vec3(2.55, 2.24, 0.74);
    } else {
        vec3 first = 0.5 + 0.5 * cos(vec3(0.0, 2.1, 4.2) + seed * 0.07 + Time * 0.65);
        vec3 second = 0.5 + 0.5 * cos(vec3(1.5, 3.6, 5.7) + noiseValue * 4.0 - Time * 0.42);
        lowColor = first * 0.56;
        highColor = first * 0.70 + second * 0.92;
        coreColor = vec3(1.65) + second * 0.72;
    }
}

void main() {
    float encodedProfile = floor(fxData.r * 255.0 + 0.5);
    float stone = floor(encodedProfile / 32.0);
    float profile = mod(encodedProfile, 32.0);
    float material = mod(profile, 16.0);
    float age = fxData.g;
    float seed = fxData.b * 251.0 + floor(profile / 16.0) * 43.17 + 0.37;
    float opacity = fxData.a;
    vec2 point = texCoord0 * 2.0 - 1.0;
    float localTime = Time * (0.74 + mod(material, 5.0) * 0.13) + seed;

    float warpFirst = fbm(point * 2.35 + vec2(localTime * 0.17, -localTime * 0.21), seed);
    float warpSecond = fbm(point.yx * 3.17 + vec2(-localTime * 0.13, localTime * 0.19), seed + 19.0);
    vec2 warped = point + vec2(warpFirst - 0.5, warpSecond - 0.5) * 0.34;
    float coarse = fbm(warped * 3.05, seed + 37.0);
    float fine = fbm(warped * 8.6 - vec2(localTime * 0.24, localTime * 0.18), seed + 61.0);
    float radial = length(warped);
    float edge = 1.0 - smoothstep(0.54, 1.12, radial + (fine - 0.5) * 0.20);
    float ridge = pow(clamp(1.0 - abs(fine * 2.0 - 1.0), 0.0, 1.0), 7.0);
    float density = edge * (0.32 + coarse * 0.50 + ridge * 0.72);
    float core = ridge * edge;

    if (material > 0.5 && material < 1.5) {
        float rim = 1.0 - smoothstep(0.035, 0.17, abs(radial - 0.67 - (coarse - 0.5) * 0.13));
        float stars = step(0.965, hash21(floor(point * 18.0), seed)) * edge;
        density = rim * 1.25 + stars * 1.4 + edge * coarse * 0.22;
        core = rim + stars;
    } else if (material > 1.5 && material < 2.5) {
        float slash = 1.0 - smoothstep(0.018, 0.13, abs(warped.y - warped.x * 0.42 - (warpFirst - 0.5) * 0.45));
        float counterSlash = 1.0 - smoothstep(0.014, 0.09, abs(warped.y + warped.x * 0.81 + (warpSecond - 0.5) * 0.35));
        density = edge * (coarse * 0.42 + ridge * 1.12 + slash * 0.86 + counterSlash * 0.54);
        core = ridge + slash * 0.35;
    } else if (material > 2.5 && material < 3.5) {
        vec2 cells = abs(fract((warped + vec2(localTime * 0.025, 0.0)) * 5.0) - 0.5);
        float seams = 1.0 - smoothstep(0.035, 0.12, min(cells.x, cells.y));
        float missing = step(0.30, hash21(floor(warped * 5.0), seed));
        density = edge * (seams * missing + ridge * 0.54 + coarse * 0.28);
        core = seams * missing;
    } else if (material > 3.5 && material < 4.5) {
        float angle = atan(point.y, point.x);
        float rings = 1.0 - smoothstep(0.018, 0.065, abs(fract(radial * 5.0 - localTime * 0.08) - 0.5));
        float ticks = step(0.72, cos(angle * 12.0 + seed)) * (1.0 - smoothstep(0.45, 0.92, radial));
        float hand = 1.0 - smoothstep(0.018, 0.065, lineDistance(point, vec2(0.0), vec2(cos(localTime), sin(localTime)) * 0.72));
        density = edge * (rings * 0.72 + ticks * 0.82 + hand * 1.1 + coarse * 0.20);
        core = hand + ticks * 0.5;
    } else if (material > 4.5 && material < 5.5) {
        vec2 flowing = vec2(warped.x * 1.25, warped.y + localTime * 0.19 + sin(warped.x * 5.0 + seed) * 0.16);
        float wisp = pow(clamp(1.0 - abs(flowing.x) * 1.25, 0.0, 1.0), 2.4) * (0.35 + fine);
        density = edge * (wisp + ridge * 0.62 + coarse * 0.18);
        core = wisp * ridge;
    } else if (material > 5.5 && material < 6.5) {
        vec2 grid = abs(fract(warped * 6.0) - 0.5);
        float circuit = 1.0 - smoothstep(0.025, 0.095, min(grid.x, grid.y));
        float pulse = step(0.55, fract((warped.x + warped.y) * 2.0 - localTime * 0.35));
        density = edge * (circuit * (0.38 + pulse * 0.82) + ridge * 0.45);
        core = circuit * pulse;
    } else if (material > 6.5 && material < 7.5) {
        float angle = atan(warped.y, warped.x);
        float spiral = 1.0 - smoothstep(0.025, 0.11, abs(sin(angle * 3.0 - radial * 12.0 + localTime * 1.7)));
        density = edge * (spiral * 0.86 + ridge * 0.88 + coarse * 0.35);
        core = spiral * ridge + ridge * 0.42;
    } else if (material > 7.5 && material < 8.5) {
        float crackA = 1.0 - smoothstep(0.012, 0.075, abs(warped.y - warped.x * (0.25 + coarse * 0.7)));
        float crackB = 1.0 - smoothstep(0.012, 0.065, abs(warped.x + warped.y * 0.62 + (fine - 0.5) * 0.35));
        density = edge * (crackA + crackB * 0.75 + ridge * 0.48);
        core = crackA + crackB;
    } else if (material > 8.5 && material < 9.5) {
        vec2 grid = abs(fract(point * 7.0 + vec2(0.0, -localTime * 0.08)) - 0.5);
        float lines = 1.0 - smoothstep(0.018, 0.065, min(grid.x, grid.y));
        density = edge * (lines * 0.92 + coarse * 0.24);
        core = lines;
    } else if (material > 9.5 && material < 10.5) {
        vec2 cell = floor(warped * 12.0);
        float threshold = hash21(cell, seed);
        float dissolve = smoothstep(age - 0.24, age + 0.10, threshold);
        density = edge * dissolve * (0.35 + ridge * 1.25 + coarse * 0.45);
        core = ridge * dissolve;
    } else if (material > 10.5 && material < 11.5) {
        vec2 hexPoint = vec2(warped.x * 1.1547, warped.y + warped.x * 0.5);
        vec2 hexGrid = abs(fract(hexPoint * 4.5) - 0.5);
        float cells = 1.0 - smoothstep(0.035, 0.11, min(hexGrid.x, hexGrid.y));
        float rim = 1.0 - smoothstep(0.025, 0.10, abs(radial - 0.74));
        density = edge * cells * 0.54 + rim * 1.25;
        core = cells * rim + rim * 0.45;
    } else if (material > 11.5 && material < 12.5) {
        float vertical = 1.0 - smoothstep(0.055, 0.15, abs(warped.x));
        float horizontal = 1.0 - smoothstep(0.055, 0.15, abs(warped.y));
        float crossShape = max(vertical * (1.0 - smoothstep(0.30, 0.78, abs(warped.y))), horizontal * (1.0 - smoothstep(0.30, 0.78, abs(warped.x))));
        density = edge * (crossShape * 1.1 + ridge * 0.52 + coarse * 0.24);
        core = crossShape;
    } else if (material > 12.5 && material < 13.5) {
        float angle = atan(point.y, point.x);
        float spikes = pow(max(0.0, cos(angle * 6.0 + localTime * 0.45)), 8.0);
        float ring = 1.0 - smoothstep(0.025, 0.095, abs(radial - 0.62));
        density = edge * coarse * 0.25 + ring * (0.62 + spikes * 1.2);
        core = spikes * ring;
    } else if (material > 13.5 && material < 14.5) {
        float horizon = 1.0 - smoothstep(0.025, 0.11, abs(radial - 0.52 - (coarse - 0.5) * 0.09));
        float outer = (1.0 - smoothstep(0.46, 1.02, radial)) * smoothstep(0.34, 0.55, radial);
        density = horizon * 1.35 + outer * ridge * 0.72;
        core = horizon;
    } else if (material > 14.5) {
        float sweep = 1.0 - smoothstep(0.025, 0.11, abs(point.y - (fract(localTime * 0.19) * 2.4 - 1.2)));
        float brackets = max(1.0 - smoothstep(0.02, 0.075, abs(abs(point.x) - 0.68)), 1.0 - smoothstep(0.02, 0.075, abs(abs(point.y) - 0.68)));
        brackets *= 1.0 - smoothstep(0.52, 0.98, radial);
        density = edge * (coarse * 0.18 + sweep * 0.88 + brackets * 0.82 + ridge * 0.34);
        core = sweep + brackets * 0.45;
    }

    vec3 lowColor;
    vec3 highColor;
    vec3 coreColor;
    palette(stone, seed, coarse, lowColor, highColor, coreColor);
    vec3 color = mix(lowColor, highColor, clamp(coarse * 1.15 + density * 0.18, 0.0, 1.0));
    color += coreColor * clamp(core, 0.0, 1.5) * 0.82;
    color *= 0.74 + fine * 0.54;

    float ignition = 0.35 + smoothstep(0.0, 0.08, age) * 0.65;
    float alpha = clamp(density * opacity * ignition, 0.0, 1.0);
    if (alpha < 0.012)
        discard;
    fragColor = vec4(color, alpha);
}
