#version 150

uniform vec2 RectOrigin;
uniform vec2 RectSize;
uniform float Time;
uniform vec3 PrimaryColor;
uniform vec3 SecondaryColor;
uniform float Mode;
uniform float InstalledMask;

in vec4 vertexColor;
in vec2 guiPosition;
out vec4 fragColor;

const float PI = 3.14159265359;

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
    for (int i = 0; i < 4; i++) {
        value += noise(p) * amplitude;
        p = p * 2.03 + vec2(13.7, 7.9);
        amplitude *= 0.48;
    }
    return value;
}

float roundedBox(vec2 p, vec2 halfSize, float radius) {
    vec2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

vec3 stoneColor(float stone) {
    if (stone < 0.5) return vec3(0.298, 0.796, 1.000);
    if (stone < 1.5) return vec3(0.894, 0.333, 1.000);
    if (stone < 2.5) return vec3(1.000, 0.290, 0.333);
    if (stone < 3.5) return vec3(0.302, 1.000, 0.569);
    if (stone < 4.5) return vec3(1.000, 0.678, 0.259);
    return vec3(1.000, 0.914, 0.357);
}

float installed(float stone) {
    return step(0.5, mod(floor(InstalledMask / pow(2.0, stone)), 2.0));
}

void main() {
    vec2 size = max(RectSize, vec2(1.0));
    vec2 local = guiPosition - RectOrigin;
    vec2 uv = local / size;
    float aspect = size.x / size.y;
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float t = Time;

    float distanceToBox = roundedBox(local - size * 0.5, size * 0.5 - vec2(0.75), 5.0);
    float shape = 1.0 - smoothstep(-0.10, 0.85, distanceToBox);
    if (shape <= 0.001)
        discard;

    float vignette = 1.0 - smoothstep(0.08, 0.82, length((uv - 0.5) * vec2(0.72, 1.0)));
    float grain = hash21(floor(local * 1.5) + floor(t * 7.0));
    vec3 color = mix(vec3(0.012, 0.014, 0.024), SecondaryColor * 0.115,
            0.34 + uv.y * 0.18 + vignette * 0.12);
    float pattern = 0.0;
    vec3 patternColor = PrimaryColor;

    if (Mode < 0.5) {
        // Space: sparse stars caught inside moving orbital arcs.
        float stars = step(0.965, hash21(floor(local / 3.0)))
                * (0.45 + 0.55 * sin(t * 2.7 + local.x * 0.41));
        vec2 orbitPoint = p - vec2(0.12 * sin(t * 0.25), 0.02);
        float radius = length(orbitPoint);
        float rings = exp(-170.0 * abs(radius - 0.25 - 0.025 * sin(t * 0.8)))
                + exp(-210.0 * abs(radius - 0.39 + 0.018 * sin(t * 0.63)));
        float warp = pow(max(0.0, cos(atan(orbitPoint.y, orbitPoint.x) * 7.0
                - radius * 25.0 + t * 1.4)), 13.0) / (1.0 + radius * 8.0);
        pattern = stars * 1.5 + rings + warp * 0.55;
    } else if (Mode < 1.5) {
        // Power: a central bolt with branching, violet fractures.
        float boltX = 0.10 * sin(p.y * 13.0 + t * 4.2)
                + 0.045 * sin(p.y * 31.0 - t * 2.3);
        float bolt = exp(-105.0 * abs(p.x - boltX));
        float branchA = exp(-125.0 * abs(p.x + p.y * 0.68
                - 0.11 * sin(p.y * 22.0 + t * 3.0))) * (1.0 - smoothstep(0.02, 0.36, abs(p.y)));
        float branchB = exp(-130.0 * abs(p.x - p.y * 0.77
                + 0.08 * sin(p.y * 19.0 - t * 2.4))) * (1.0 - smoothstep(0.03, 0.33, abs(p.y)));
        float pulse = 0.56 + 0.44 * sin(t * 6.0) * sin(t * 6.0);
        pattern = (bolt * 1.35 + branchA * 0.75 + branchB * 0.62) * pulse;
    } else if (Mode < 2.5) {
        // Reality: a rewriting fracture lattice with horizontal displacement bands.
        float distortion = (noise(vec2(floor(uv.y * 14.0), floor(t * 8.0))) - 0.5) * 0.12;
        vec2 rp = p + vec2(distortion, 0.0);
        float shardsA = pow(abs(cos((rp.x + rp.y * 0.72) * 22.0 + t * 0.9)), 32.0);
        float shardsB = pow(abs(cos((rp.x - rp.y * 1.13) * 28.0 - t * 0.7)), 38.0);
        float rewrite = step(0.87, noise(vec2(uv.y * 24.0 - t * 2.0, t * 0.3)))
                * (1.0 - smoothstep(0.25, 0.95, abs(p.x)));
        pattern = shardsA * 0.52 + shardsB * 0.45 + rewrite * 0.75;
    } else if (Mode < 3.5) {
        // Time: concentric clockwork, rotating ticks and two hands.
        float radius = length(p);
        float angle = atan(p.y, p.x);
        float ringA = exp(-175.0 * abs(radius - 0.22));
        float ringB = exp(-180.0 * abs(radius - 0.38));
        float ticks = pow(max(0.0, cos(angle * 12.0)), 28.0)
                * exp(-55.0 * abs(radius - 0.34));
        vec2 handA = vec2(cos(t * 0.75), sin(t * 0.75));
        vec2 handB = vec2(cos(-t * 0.21), sin(-t * 0.21));
        float lineA = exp(-105.0 * abs(p.x * handA.y - p.y * handA.x))
                * step(0.0, dot(p, handA)) * (1.0 - smoothstep(0.02, 0.34, radius));
        float lineB = exp(-125.0 * abs(p.x * handB.y - p.y * handB.x))
                * step(0.0, dot(p, handB)) * (1.0 - smoothstep(0.02, 0.25, radius));
        pattern = ringA * 0.60 + ringB * 0.42 + ticks * 0.70 + lineA * 0.46 + lineB * 0.38;
    } else if (Mode < 4.5) {
        // Soul: vertical wisps and embers rising through the panel.
        vec2 sp = vec2(p.x * 5.0 + sin(p.y * 9.0 + t) * 0.35, p.y * 3.2 + t * 0.72);
        float wisps = smoothstep(0.48, 0.79, fbm(sp)) * (1.0 - smoothstep(0.04, 0.62, abs(p.x)));
        float secondWisp = smoothstep(0.54, 0.82, fbm(sp * 1.21 + vec2(7.0, 3.0)));
        float embers = step(0.975, hash21(floor(vec2(local.x / 4.0, local.y / 3.0 - t * 8.0))))
                * (0.4 + 0.6 * sin(t * 4.0 + local.x));
        pattern = wisps * 0.82 + secondWisp * 0.33 + embers * 1.2;
    } else if (Mode < 5.5) {
        // Mind: an iris framed by a quiet neural lattice.
        vec2 eye = vec2(p.x * 0.72, p.y * 2.2);
        float iris = exp(-105.0 * abs(length(eye) - 0.22));
        float pupil = exp(-68.0 * length(eye));
        vec2 gridCell = abs(fract((p + vec2(t * 0.012, 0.0)) * vec2(9.0, 13.0)) - 0.5);
        float neural = smoothstep(0.47, 0.50, max(gridCell.x, gridCell.y));
        float nodes = step(0.965, hash21(floor((p + 1.0) * vec2(12.0, 16.0))))
                * (0.65 + 0.35 * sin(t * 3.0 + local.y));
        float rays = pow(max(0.0, cos(atan(p.y, p.x) * 10.0 + t * 0.35)), 20.0)
                / (1.0 + length(p) * 9.0);
        pattern = iris * 0.75 + pupil * 0.33 + neural * 0.22 + nodes + rays * 0.32;
    } else {
        // Infinity: six orbiting gems and a continuous spectrum around the stone matrix.
        vec2 orbitP = p;
        vec3 orbitColor = vec3(0.0);
        float orbitGlow = 0.0;
        for (int i = 0; i < 6; i++) {
            float fi = float(i);
            float angle = fi * PI / 3.0 + t * 0.18;
            vec2 gem = vec2(cos(angle) * min(0.52, aspect * 0.34), sin(angle) * 0.30);
            float glow = exp(-620.0 * dot(orbitP - gem, orbitP - gem));
            float isInstalled = installed(fi);
            orbitColor += stoneColor(fi) * glow * mix(0.10, 1.25, isInstalled);
            orbitGlow += glow * mix(0.08, 0.82, isInstalled);
        }
        float sweepIndex = mod((atan(p.y, p.x) / (2.0 * PI) + 0.5) * 6.0 - t * 0.22, 6.0);
        float colorIndex = floor(sweepIndex);
        vec3 sweepColor = mix(stoneColor(colorIndex), stoneColor(mod(colorIndex + 1.0, 6.0)), fract(sweepIndex));
        float rimSweep = exp(-80.0 * abs(length(vec2(p.x * 0.70, p.y)) - 0.39));
        float completePulse = step(62.5, InstalledMask) * (0.35 + 0.35 * sin(t * 2.6));
        patternColor = sweepColor;
        color += orbitColor * 0.43;
        pattern = rimSweep * 0.42 + orbitGlow * 0.22 + completePulse * exp(-10.0 * length(p));
    }

    color += patternColor * pattern * 0.23;
    color += PrimaryColor * grain * 0.012;

    float border = smoothstep(-3.2, -1.15, distanceToBox)
            * (1.0 - smoothstep(-0.45, 0.55, distanceToBox));
    float inset = exp(-1.45 * abs(distanceToBox + 3.7));
    float borderPulse = 0.82 + 0.18 * sin(t * 1.8 + uv.x * 7.0);
    color = mix(color, PrimaryColor, border * 0.76 * borderPulse);
    color += SecondaryColor * inset * 0.12;

    float alpha = shape * (0.955 + border * 0.035);
    fragColor = vec4(color, alpha) * vertexColor;
}
