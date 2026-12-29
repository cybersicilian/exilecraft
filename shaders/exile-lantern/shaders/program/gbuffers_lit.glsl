// Exile Lantern: every opaque lit surface. Stubs define one of PROGRAM_TERRAIN, PROGRAM_ENTITIES,
// PROGRAM_BLOCK or PROGRAM_HAND before including this file.
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/shadows.glsl"
#include "/lib/lighting.glsl"
#include "/lib/wind.glsl"

#if defined PROGRAM_TERRAIN || defined PROGRAM_BLOCK
#define WORLD_SURFACE // gets generated materials and parallax
#endif

#ifdef VSH
in vec4 mc_Entity;
in vec4 mc_midTexCoord;
in vec4 at_tangent;

out vec2 texUV;
out vec2 lmUV;
out vec4 glColor;
out vec3 viewNormal;
out vec3 viewTangent;
out vec3 viewBinormal;
out vec3 playerPos;
out vec4 sprite; // xy size, zw min corner, on the atlas
flat out int mat;
flat out float paintGlow; // Glow Coat paint (#1596)

void main() {
    texUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmUV = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    lmUV = clamp(lmUV * (33.05 / 32.0) - 1.05 / 32.0, 0.0, 1.0);
    glColor = gl_Color;
    viewNormal = safeNormalize(gl_NormalMatrix * gl_Normal, vec3(0.0, 0.0, 1.0));
    viewTangent = safeNormalize(gl_NormalMatrix * at_tangent.xyz, anyPerpendicular(viewNormal));
    viewBinormal = safeNormalize(gl_NormalMatrix * cross(at_tangent.xyz, gl_Normal) * sign(at_tangent.w),
                                 cross(viewNormal, viewTangent));
    vec2 mid = (gl_TextureMatrix[0] * mc_midTexCoord).xy;
    vec2 half_ = abs(texUV - mid);
    sprite = vec4(half_ * 2.0, mid - half_);
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * viewPos).xyz;
    mat = MAT_NONE;
    paintGlow = 0.0;
#ifdef PROGRAM_TERRAIN
    int id = int(mc_Entity.x + 0.5);
    mat = terrainMat(id);
    paintGlow = paintGlowOf(id);
    bool isTop = texUV.y < mid.y;
    playerPos += windOffset(playerPos + cameraPosition, mat, isTop);
#endif
    gl_Position = gl_ProjectionMatrix * (gbufferModelView * vec4(playerPos, 1.0));
}
#endif

#ifdef FSH
uniform sampler2D gtexture;
#include "/lib/pbr.glsl"
#ifdef PROGRAM_ENTITIES
uniform vec4 entityColor;
#endif
#ifdef PROGRAM_BLOCK
uniform int blockEntityId;
#endif

in vec2 texUV;
in vec2 lmUV;
in vec4 glColor;
in vec3 viewNormal;
in vec3 viewTangent;
in vec3 viewBinormal;
in vec3 playerPos;
in vec4 sprite;
flat in int mat;
flat in float paintGlow;

/* RENDERTARGETS: 0,1 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;

void main() {
    int m = mat;
#ifdef PROGRAM_BLOCK
    m = blockEntityId;
#endif
    vec3 N = safeNormalize(viewNormal, vec3(0.0, 0.0, 1.0));
    vec3 T = safeNormalize(viewTangent, anyPerpendicular(N));
    mat3 tbn = mat3(T, safeNormalize(viewBinormal, cross(N, T)), N);
    // Measure the pixel footprint before branching, marching or wrapping inside a sprite.
    // A depth step or a wrap between adjacent pixels otherwise selects a much coarser mip (#3783).
    vec2 dx = dFdx(texUV), dy = dFdy(texUV);
    vec2 uv = texUV;
    float pomDepth = 0.0;

#if defined POM && defined WORLD_SURFACE && PBR_MODE > 0
    // Depth: only up close, only on faces with relief to give.
    float dist = length(playerPos);
    if (dist < POM_DISTANCE && reliefStrength(m) > 0.5 && all(greaterThan(sprite.xy, vec2(0.0)))) {
        vec4 nm = textureGrad(normals, texUV, dx, dy);
        bool useMap = hasNormalMap(nm) && nm.a < 0.999;
        bool generated = false;
  // A bare "#ifdef NAME" line so Iris lists the toggle (it ignores "#if defined" and an #ifdef with a trailing comment).
  #ifdef GENERATED_DEPTH
    #if PBR_MODE > 1
        generated = !hasNormalMap(nm);
    #endif
  #endif
        if (useMap || generated) {
            vec3 tv = normalize(transpose(tbn) * normalize(mat3(gbufferModelView) * playerPos));
            float fade = 1.0 - smoothstep(POM_DISTANCE * 0.6, POM_DISTANCE, dist);
            uv = parallax(texUV, sprite, tv, useMap, fade * (generated ? 0.6 : 1.0), dx, dy, pomDepth);
        }
    }
#endif

    vec4 tex = textureGrad(gtexture, uv, dx, dy) * glColor;
    if (tex.a < 0.1) discard;
#ifdef PROGRAM_ENTITIES
    tex.rgb = mix(tex.rgb, entityColor.rgb, entityColor.a);
#endif

    Surface s;
    s.albedo = toLinear(tex.rgb);
    s.viewNormal = N;
    s.playerPos = playerPos;
    s.lm = lmUV;
    s.mat = m;
    s.ao = 1.0;
    s.screen = gl_FragCoord.xy;

#ifdef WORLD_SURFACE
    float generatedFade = generatedReliefFade(length(playerPos));
#else
    float generatedFade = 0.0; // entities and held items use real maps only
#endif
    Material mt = readMaterial(m, s.albedo, uv, dx, dy, sprite, tbn, generatedFade);
    s.shadeNormal = mt.normal;
    s.smoothness = mt.smoothness;
    s.f0 = mt.f0;
    s.metal = mt.metal;
    s.sss = mt.sss;
    s.mapEmission = max(mt.emission, paintGlow * PAINT_GLOW_EMISSION); // a Glow Coat glows like glowstone
    s.ao = mt.ao * (1.0 - pomDepth * 0.5);

    // Rain soaks porous things darker and pools on flat, open ground.
    float wet = wetness * smoothstep(0.85, 0.97, s.lm.y);
#if !defined HAS_SKY
    wet = 0.0;
#endif
    float up = (mat3(gbufferModelViewInverse) * N).y;
    s.albedo *= 1.0 - wet * (0.12 + 0.3 * mt.porosity);
    s.smoothness = mix(s.smoothness, 0.92, wet * smoothstep(0.7, 0.98, up) * 0.85);
    s.shadeNormal = normalize(mix(s.shadeNormal, N, wet * smoothstep(0.7, 0.98, up)));

    DayState ds = dayState();
    Place pl = currentPlace();
    vec3 col = shadeSurface(s, ds, pl);

    outColor = vec4(col, tex.a);
#ifdef PROGRAM_HAND
    outData = vec4(CODE_HAND / 255.0, s.lm.y, 0.0, 1.0);
#else
    outData = vec4(CODE_NONE, s.lm.y, surfaceHeat(m, s.lm.x), 1.0);
  #ifdef PROGRAM_TERRAIN
    if (exileWindow > 0) outData.r = (CODE_WINDOW + float(exileWindow - 1)) / 255.0; // composite fogs it by its world
  #endif
#endif
}
#endif
