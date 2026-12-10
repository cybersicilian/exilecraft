// Exile Lantern: Distant Horizons far land (dh_terrain), far water (dh_water) and DH's own objects (dh_generic:
// its clouds and far beacon beams). Stubs define PROGRAM_DH and one of PROGRAM_DH_TERRAIN, PROGRAM_DH_WATER or
// PROGRAM_DH_GENERIC. Lit like the near world but plain: DH draws untextured LODs, and they lie past the shadow
// map, so no parallax, maps or shadows. Composite fogs them with the same fogFor() as near land.
// dh_generic must exist: without it Iris hands DH a null program and DH shuts its whole renderer down.
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/lighting.glsl"
#include "/lib/water.glsl"

#ifdef VSH
out vec2 lmUV;
out vec4 glColor;
out vec3 viewNormal;
out vec3 playerPos;
#ifdef PROGRAM_DH_GENERIC
flat out float glow; // 1 for a beacon beam (DH's ILLUMINATED material, 15), 0 for a cloud
#endif

void main() {
#ifdef PROGRAM_DH_GENERIC
#ifdef DISTANT_HORIZONS
    glow = dhMaterialId == 15 ? 1.0 : 0.0; // dhMaterialId is Iris's, injected into dh_generic only
#else
    glow = 0.0;
#endif
#endif
    lmUV = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * (33.05 / 32.0) - 1.05 / 32.0, 0.0, 1.0);
    glColor = gl_Color;
    viewNormal = safeNormalize(gl_NormalMatrix * gl_Normal, vec3(0.0, 0.0, 1.0));
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * viewPos).xyz;
    gl_Position = ftransform();
}
#endif

#ifdef FSH
in vec2 lmUV;
in vec4 glColor;
in vec3 viewNormal;
in vec3 playerPos;
#ifdef PROGRAM_DH_GENERIC
flat in float glow;
#endif

#ifdef PROGRAM_DH_WATER
/* RENDERTARGETS: 4,1,2 */
layout(location = 0) out vec4 outLayer;
layout(location = 1) out vec4 outData;
layout(location = 2) out vec4 outNormal;
#else
/* RENDERTARGETS: 0,1 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;
#endif

#ifdef PROGRAM_DH_GENERIC
void main() {
    if (glColor.a < 0.004) discard;
    vec3 albedo = toLinear(glColor.rgb);
    if (glow > 0.5) {
        // A far beacon beam glows like the near one (gbuffers_beaconbeam); inside the near world vanilla draws it.
        if (length(playerPos) < far * 0.5) discard;
        outColor = vec4(albedo * 2.0, glColor.a);
        outData = vec4(CODE_NONE, 1.0, 0.0, 1.0);
        return;
    }
    // DH's clouds, shaded as gbuffers_clouds shades the near ones: the sun's warmth at the turn of the day, soot-grey
    // in storms. CODE_CLOUD keeps ground fog off them; composite fades them into the horizon instead.
    DayState ds = dayState();
    Place pl = currentPlace();
    vec3 col = albedo * (ambientColor(ds, pl) * 1.3 + sunlightColor(ds) * 0.42);
    col = mix(col, col * mix(vec3(1.0), vec3(1.25, 0.95, 0.72), CLOUD_WARMTH), ds.twilight);
    col = mix(col, vec3(luma(col)) * 0.6, rainStrength * 0.6);
    outColor = vec4(col, glColor.a * 0.85);
    outData = vec4(CODE_CLOUD / 255.0, 1.0, 0.0, 1.0);
}
#else
void main() {
    // Inside the near world the real chunks are drawn; DH only fills what lies beyond (or isn't loaded yet).
    if (length(playerPos) < far * 0.5) discard;
    DayState ds = dayState();
    Place pl = currentPlace();

    Surface s;
    s.albedo = toLinear(glColor.rgb);
    s.viewNormal = safeNormalize(viewNormal, vec3(0.0, 0.0, 1.0));
    s.playerPos = playerPos; s.lm = lmUV; s.mat = MAT_NONE; s.ao = 1.0; s.screen = gl_FragCoord.xy;
    plainSurface(s);

#ifdef PROGRAM_DH_WATER
    // Far water: the depth colour composite gives near water, baked in, since DH has no floor under it to see.
    s.albedo = mix(s.albedo, waterScatter(ds, pl, lmUV.y), 0.6);
    s.smoothness = 0.9; s.f0 = vec3(0.02);
    vec3 lit = shadeSurface(s, ds, pl);
    float a = 0.85;
    outLayer = vec4(lit * a, a);
    outData = vec4(CODE_GLASS / 255.0, lmUV.y, 0.0, 1.0);
    outNormal = vec4(octEncode(s.viewNormal), 0.0, 1.0);
#else
    outColor = vec4(shadeSurface(s, ds, pl), 1.0);
    outData = vec4(CODE_NONE, lmUV.y, 0.0, 1.0);
#endif
}
#endif // PROGRAM_DH_GENERIC
#endif
