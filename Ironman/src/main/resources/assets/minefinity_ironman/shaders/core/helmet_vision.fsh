#version 150

uniform vec2 ScreenSize;
uniform float Time;
uniform float Intensity;

in vec4 vertexColor;
out vec4 fragColor;

// Axis-aligned soft rectangle in normalized screen space.
float rect(vec2 uv, vec2 lo, vec2 hi, vec2 feather) {
    vec2 lower = smoothstep(lo - feather, lo + feather, uv);
    vec2 upper = 1.0 - smoothstep(hi - feather, hi + feather, uv);
    return lower.x * lower.y * upper.x * upper.y;
}

void main() {
    vec2 resolution = max(ScreenSize, vec2(1.0));
    float aspect = resolution.x / max(resolution.y, 1.0);
    vec2 uv = gl_FragCoord.xy / resolution;
    vec2 centered = uv * 2.0 - 1.0;
    centered.x *= aspect;

    float radius = length(centered);

    // Visor aperture. Fully clear through the middle so the frame never competes with combat,
    // closing to an opaque rim only past the edge of comfortable view.
    float aperture = smoothstep(0.72, 1.34, radius);
    float rim = smoothstep(1.06, 1.62, radius);

    float scan = 0.5 + 0.5 * sin(gl_FragCoord.y * 3.14159265);
    float sweep = exp(-150.0 * abs(uv.y - fract(Time * 0.08)));

    // Matched pixel thickness on both axes: a bar measured in normalized height is a different
    // number of pixels than the same figure measured in normalized width.
    float thickness = 0.0055;
    float thicknessX = thickness / aspect;
    vec2 feather = vec2(thicknessX * 0.45, thickness * 0.45);

    float leftRail = rect(uv, vec2(0.009, 0.13), vec2(0.009 + thicknessX * 1.6, 0.87), feather);
    float rightRail = rect(uv, vec2(0.991 - thicknessX * 1.6, 0.13), vec2(0.991, 0.87), feather);
    float topGuide = rect(uv, vec2(0.17, 0.974), vec2(0.83, 0.974 + thickness), feather);
    float bottomGuide = rect(uv, vec2(0.17, 0.026 - thickness), vec2(0.83, 0.026), feather);

    // Corner brackets carry most of the "helmet display" read, so they are the brightest element.
    float marginX = 0.026;
    float marginY = 0.044;
    float armX = 0.052 / aspect;
    float armY = 0.052;
    float top = 1.0 - marginY;
    float bottom = marginY;
    float right = 1.0 - marginX;

    float brackets =
          rect(uv, vec2(marginX, top - thickness), vec2(marginX + armX, top), feather)
        + rect(uv, vec2(marginX, top - armY), vec2(marginX + thicknessX, top), feather)
        + rect(uv, vec2(right - armX, top - thickness), vec2(right, top), feather)
        + rect(uv, vec2(right - thicknessX, top - armY), vec2(right, top), feather)
        + rect(uv, vec2(marginX, bottom), vec2(marginX + armX, bottom + thickness), feather)
        + rect(uv, vec2(marginX, bottom), vec2(marginX + thicknessX, bottom + armY), feather)
        + rect(uv, vec2(right - armX, bottom), vec2(right, bottom + thickness), feather)
        + rect(uv, vec2(right - thicknessX, bottom), vec2(right, bottom + armY), feather);
    brackets = clamp(brackets, 0.0, 1.0);

    vec3 cyan = vec3(0.16, 0.86, 1.00);
    vec3 warm = vec3(1.00, 0.32, 0.16);
    vec3 shade = vec3(0.008, 0.030, 0.044);

    float cyanMask = leftRail + topGuide + bottomGuide + brackets;
    vec3 color = shade * (aperture * 0.6 + rim * 0.4);
    color += cyan * clamp(cyanMask + sweep * 0.35 + scan * 0.05, 0.0, 1.0);
    color += warm * rightRail;

    float alpha = aperture * 0.30 + rim * 0.34;
    alpha += scan * 0.020 + sweep * 0.075;
    alpha += (leftRail + rightRail) * 0.62;
    alpha += (topGuide + bottomGuide) * 0.42;
    alpha += brackets * 0.72;

    fragColor = vec4(color, clamp(alpha * Intensity, 0.0, 0.78)) * vertexColor;
}
