#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec4 ScreenBounds;
uniform float Progress;
uniform float Horizontal;
uniform float Style;
uniform float EffectSeed;
uniform float EffectTime;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

float hash21(vec2 point) {
    point = fract(point * vec2(123.34, 345.45));
    point += dot(point, point + 34.345 + EffectSeed * 71.3);
    return fract(point.x * point.y);
}

float valueNoise(vec2 point) {
    vec2 cell = floor(point);
    vec2 local = fract(point);
    local = local * local * (3.0 - 2.0 * local);
    return mix(mix(hash21(cell), hash21(cell + vec2(1.0, 0.0)), local.x),
               mix(hash21(cell + vec2(0.0, 1.0)), hash21(cell + 1.0), local.x), local.y);
}

float dustNoise(vec2 point) {
    float coarse = valueNoise(point * 0.075 + EffectSeed * 19.0);
    float medium = valueNoise(point * 0.19 - EffectSeed * 31.0);
    float grit = hash21(floor(point * 0.72));
    return coarse * 0.50 + medium * 0.32 + grit * 0.18;
}

void main() {
    vec4 sampled = texture(Sampler0, texCoord0);
    if (sampled.a < 0.1) {
        discard;
    }

    vec2 size = max(ScreenBounds.zw - ScreenBounds.xy, vec2(1.0));
    vec2 local = clamp((gl_FragCoord.xy - ScreenBounds.xy) / size, 0.0, 1.0);
    // gl_FragCoord starts at the bottom, so vertical erasure is explicitly top to bottom.
    float axis = mix(1.0 - local.y, local.x, step(0.5, Horizontal));
    float noise = dustNoise(gl_FragCoord.xy + vec2(EffectTime * 6.0, -EffectTime * 3.0));
    float sweep = mix(-0.15, 1.15, smoothstep(0.0, 1.0, Progress));
    float distanceToFront = axis + (noise - 0.5) * 0.14 - sweep;

    // A sparse wake remains for a moment as irregular dust/chronal fragments.
    float fragmentNoise = hash21(floor(gl_FragCoord.xy * 0.52)
            + floor(EffectTime * vec2(2.0, -1.0)));
    bool wakeFragment = distanceToFront > -0.115 && fragmentNoise > 0.78
            && noise > 0.44;
    if (distanceToFront < 0.0 && !wakeFragment) {
        discard;
    }

    vec4 color = sampled * vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;

    float materialBand = 1.0 - smoothstep(0.015, 0.245, max(distanceToFront, 0.0));
    float granular = hash21(floor(gl_FragCoord.xy * 0.82) + EffectSeed * 113.0);
    if (Style < 0.5) {
        vec3 darkEarth = vec3(0.115, 0.052, 0.018);
        vec3 ochreDust = vec3(0.47, 0.245, 0.070);
        vec3 dust = mix(darkEarth, ochreDust, noise * 0.72 + granular * 0.28);
        float porous = smoothstep(0.08, 0.92, granular + noise * 0.28);
        color.rgb = mix(color.rgb, dust * (0.70 + porous * 0.42),
                materialBand * 0.94);
        if (wakeFragment) {
            color.rgb = dust * (0.72 + granular * 0.35);
            color.a *= smoothstep(-0.115, -0.01, distanceToFront);
        }
    } else if (Style < 1.5) {
		float pulse = 0.76 + 0.24 * sin(EffectTime * 17.0 + noise * 15.0);
        vec3 chronalDark = vec3(0.005, 0.18, 0.035);
        vec3 chronalGlow = vec3(0.10, 2.35, 0.42);
        vec3 chronal = mix(chronalDark, chronalGlow, 0.42 + noise * 0.58) * pulse;
        color.rgb = mix(color.rgb, chronal, materialBand * 0.96);
        if (wakeFragment) {
            color.rgb = chronalGlow * (0.58 + granular * 0.72);
			color.a *= smoothstep(-0.115, -0.01, distanceToFront);
		}
	} else {
		float pulse = 0.74 + 0.26 * sin(EffectTime * 19.0 + noise * 17.0);
		vec3 realityDark = vec3(0.22, 0.004, 0.002);
		vec3 realityGlow = vec3(2.65, 0.075, 0.018);
		vec3 rewritten = mix(realityDark, realityGlow, 0.38 + noise * 0.62) * pulse;
		color.rgb = mix(color.rgb, rewritten, materialBand * 0.97);
		if (wakeFragment) {
			color.rgb = realityGlow * (0.56 + granular * 0.78);
			color.a *= smoothstep(-0.115, -0.01, distanceToFront);
		}
	}

    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
