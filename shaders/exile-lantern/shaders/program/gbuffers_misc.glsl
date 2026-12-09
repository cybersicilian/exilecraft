// Exile Lantern: the small programs. One of PROGRAM_BASIC (lines, outlines), PROGRAM_TEXTURED (particles),
// PROGRAM_CLOUDS, PROGRAM_WEATHER (rain and snow), PROGRAM_EMISSIVE (spider eyes, beacon beams, glint) or
// PROGRAM_LIGHTNING (the bolt, drawn additively as a glow: #2099).
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"

#ifdef VSH
out vec2 texUV;
out vec2 lmUV;
out vec4 glColor;
out vec3 playerPos;
void main() {
    texUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmUV = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * (33.05 / 32.0) - 1.05 / 32.0, 0.0, 1.0);
    glColor = gl_Color;
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * viewPos).xyz;
    gl_Position = gl_ProjectionMatrix * viewPos;
}
#endif

#ifdef FSH
uniform sampler2D gtexture;
in vec2 texUV;
in vec2 lmUV;
in vec4 glColor;
in vec3 playerPos;

#if defined PROGRAM_WEATHER
/* RENDERTARGETS: 4 */
layout(location = 0) out vec4 outColor;
#elif defined PROGRAM_BASIC || defined PROGRAM_EMISSIVE || defined PROGRAM_LIGHTNING
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
#else
/* RENDERTARGETS: 0,1 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;
#endif

void main() {
#if defined PROGRAM_BASIC || defined PROGRAM_LIGHTNING
    vec4 c = glColor;
#else
    vec4 c = texture(gtexture, texUV) * glColor;
#endif
    if (c.a < 0.004) discard;
    vec3 albedo = toLinear(c.rgb);
    DayState ds = dayState();
    Place pl = currentPlace();

#if defined PROGRAM_BASIC
    // Block outline: a thin soot line, never black (the pack forbids pure black).
    outColor = vec4(albedo + P_SOOT * 0.5, c.a);
#elif defined PROGRAM_TEXTURED
    vec3 light = ambientColor(ds, pl) * pow(lmUV.y, 2.0) + lampColor(lmUV.x) + sunlightColor(ds) * 0.35 * smoothstep(0.5, 1.0, lmUV.y)
               + P_SOOT_MID * 0.06;
    // Rain splashes and drips (#2099): vanilla's saturated blue squares read as confetti under this light, so a
    // strongly blue particle in the wet is drawn as pale, thin water, and fades out right at the lens.
    float blue = smoothstep(0.08, 0.25, c.b - max(c.r, c.g)) * max(rainStrength, wetness);
    albedo = mix(albedo, P_PLATINUM * (0.6 + 0.4 * luma(albedo)), blue * 0.85);
    float alpha = c.a * mix(1.0, 0.45 * smoothstep(0.6, 3.0, length(playerPos)), blue);
    if (alpha < 0.004) discard;
    outColor = vec4(albedo * light, alpha);
    outData = vec4(CODE_NONE, lmUV.y, 0.0, 1.0);
#elif defined PROGRAM_CLOUDS
    // Clouds take the sun's warmth at the turn of the day: parchment at dusk, soot-grey in storms.
    vec3 sun = sunlightColor(ds);
    vec3 amb = ambientColor(ds, pl);
    vec3 col = albedo * (amb * 1.3 + sun * 0.42);
    col = mix(col, col * mix(vec3(1.0), vec3(1.25, 0.95, 0.72), CLOUD_WARMTH), ds.twilight);
    col = mix(col, vec3(luma(col)) * 0.6, rainStrength * 0.6);
    outColor = vec4(col, c.a * 0.85);
    outData = vec4(CODE_CLOUD / 255.0, 1.0, 0.0, 1.0);
#elif defined PROGRAM_WEATHER
    vec3 col = albedo * (ambientColor(ds, pl) * 1.4 + lampColor(lmUV.x) * 0.6 + sunlightColor(ds) * 0.08);
    // Thinner near the lens, so a storm boss stays in view through the curtain (#2099).
    float a = c.a * 0.55 * mix(0.25, 1.0, smoothstep(1.5, 7.0, length(playerPos)));
    outColor = vec4(col * a, a); // premultiplied into the translucent layer
#elif defined PROGRAM_EMISSIVE
    outColor = vec4(albedo * 2.0, c.a);
#elif defined PROGRAM_LIGHTNING
    // Vanilla stacks the bolt and its branches as faint additive layers; drawn as lit geometry they fused into one
    // pale tube. Here each layer glows blue-white and adds up where they overlap, and the bolt flickers.
    float flicker = 0.75 + 0.25 * sin(frameTimeCounter * 61.0) * sin(frameTimeCounter * 23.0 + 1.3);
    vec3 glow = mix(P_RES_LIGHT, vec3(1.0), c.a) * (3.0 * flicker);
    outColor = vec4(glow * c.a, c.a);
#endif
}
#endif
