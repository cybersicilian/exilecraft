// Exile Lantern: shadow map distortion and filtering.
#ifndef EL_SHADOWS
#define EL_SHADOWS

vec3 distortShadow(vec3 p) {
    float f = length(p.xy) * SHADOW_DISTORT + (1.0 - SHADOW_DISTORT);
    return vec3(p.xy / f, p.z * 0.2);
}

#if defined SHADOWS && defined HAS_SUN && !defined PROGRAM_SHADOW
uniform sampler2DShadow shadowtex0;
uniform sampler2DShadow shadowtex1;
#ifdef COLORED_SHADOWS
uniform sampler2D shadowcolor0;
#endif

// Rotated Poisson-style disc; the rotation per pixel turns banding into fine grain.
const vec2 shadowDisc[16] = vec2[16](
    vec2(-0.613, 0.617), vec2(0.170, -0.040), vec2(-0.299, 0.791), vec2(0.645, 0.493),
    vec2(-0.651, -0.717), vec2(0.421, 0.027), vec2(-0.817, -0.271), vec2(-0.705, -0.668),
    vec2(0.977, -0.108), vec2(0.063, -0.729), vec2(0.247, 0.898), vec2(-0.408, -0.113),
    vec2(0.511, -0.577), vec2(-0.135, 0.411), vec2(0.873, 0.435), vec2(-0.034, -0.971)
);

// playerPos: camera-relative world position. Returns visible sunlight (rgb, tinted when coloured shadows are on).
vec3 sampleShadow(vec3 playerPos, vec3 worldNormal, float NdotL, vec2 screenCoord) {
    float dist = length(playerPos);
    if (dist > shadowDistance) return vec3(1.0);
    // Normal offset keeps acne off without peter-panning.
    vec3 offsetPos = playerPos + worldNormal * (0.04 + dist * 0.0025) * (1.6 - NdotL);
    vec3 sp = (shadowProjection * (shadowModelView * vec4(offsetPos, 1.0))).xyz;
    sp = distortShadow(sp) * 0.5 + 0.5;
    sp.z -= 0.00012;

    float angle = ign(screenCoord) * TAU; // fixed per pixel (no crawl), evenly spread so the penumbra reads smooth
    mat2 rot = mat2(cos(angle), -sin(angle), sin(angle), cos(angle));
    float radius = 1.2 / float(shadowMapResolution) * mix(1.0, 2.4, smoothstep(10.0, shadowDistance, dist));

#if SHADOW_FILTER == 0
    float s = texture(shadowtex0, sp);
    #define TAPS 1
#else
  #if SHADOW_FILTER == 1
    #define TAPS 4
  #elif SHADOW_FILTER == 2
    #define TAPS 8
  #else
    #define TAPS 16
  #endif
    float s = 0.0;
    for (int i = 0; i < TAPS; i++) {
        vec2 o = rot * shadowDisc[i * (16 / TAPS)] * radius;
        s += texture(shadowtex0, vec3(sp.xy + o, sp.z));
    }
    s /= float(TAPS);
#endif
    vec3 light = vec3(s);
#ifdef COLORED_SHADOWS
    // Where something translucent (glass, ice, water) is between us and the sun, tint the light.
    float opaque = texture(shadowtex1, sp);
    if (opaque > s + 0.01) {
        vec4 tint = texture(shadowcolor0, sp.xy);
        light = mix(light, toLinear(tint.rgb) * opaque, (opaque - s));
    }
#endif
    // Fade into the plain sky-light term at the shadow distance's edge.
    return mix(light, vec3(1.0), smoothstep(shadowDistance * 0.82, shadowDistance, dist));
}
#endif

#endif
