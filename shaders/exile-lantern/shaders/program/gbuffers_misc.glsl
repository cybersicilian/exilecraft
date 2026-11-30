// Exile Lantern: the small programs. One of PROGRAM_BASIC (lines, outlines), PROGRAM_TEXTURED (particles),
// PROGRAM_CLOUDS, PROGRAM_WEATHER (rain and snow) or PROGRAM_EMISSIVE (spider eyes, beacon beams, glint).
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
#elif defined PROGRAM_BASIC || defined PROGRAM_EMISSIVE
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
#else
/* RENDERTARGETS: 0,1 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;
#endif

void main() {
#if defined PROGRAM_BASIC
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
    outColor = vec4(albedo * light, c.a);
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
    float a = c.a * 0.55;
    outColor = vec4(col * a, a); // premultiplied into the translucent layer
#elif defined PROGRAM_EMISSIVE
    outColor = vec4(albedo * 2.0, c.a);
#endif
}
#endif
