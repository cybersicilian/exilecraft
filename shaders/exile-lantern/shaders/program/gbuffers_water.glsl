// Exile Lantern: translucent terrain (water, glass, ice, slime, honey) and translucent hand items.
// Writes the translucent layer premultiplied to colortex4; composite does refraction, depth colour and reflections.
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/shadows.glsl"
#include "/lib/lighting.glsl"
#include "/lib/water.glsl"

#ifdef VSH
in vec4 mc_Entity;

out vec2 texUV;
out vec2 lmUV;
out vec4 glColor;
out vec3 viewNormal;
out vec3 playerPos;
flat out int mat;
flat out float paintGlow; // Glow Coat paint (#1596)

void main() {
    texUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmUV = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * (33.05 / 32.0) - 1.05 / 32.0, 0.0, 1.0);
    glColor = gl_Color;
    viewNormal = safeNormalize(gl_NormalMatrix * gl_Normal, vec3(0.0, 0.0, 1.0));
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * viewPos).xyz;
    int id = int(mc_Entity.x + 0.5);
    mat = terrainMat(id);
    paintGlow = paintGlowOf(id);
    gl_Position = gl_ProjectionMatrix * viewPos;
}
#endif

#ifdef FSH
uniform sampler2D gtexture;

in vec2 texUV;
in vec2 lmUV;
in vec4 glColor;
in vec3 viewNormal;
in vec3 playerPos;
flat in int mat;
flat in float paintGlow;

/* RENDERTARGETS: 4,1,2 */
layout(location = 0) out vec4 outLayer;
layout(location = 1) out vec4 outData;
layout(location = 2) out vec4 outNormal;

void main() {
    vec4 tex = texture(gtexture, texUV) * glColor;
    DayState ds = dayState();
    Place pl = currentPlace();
    vec3 n = safeNormalize(viewNormal, vec3(0.0, 0.0, 1.0));

    if (mat == MAT_WATER) {
        // Only the top of the water ripples; sides and undersides stay flat.
        vec3 wn = mat3(gbufferModelViewInverse) * n;
        if (wn.y > 0.5) {
            vec3 worldPos = playerPos + cameraPosition;
            float fade = 1.0 - smoothstep(24.0, 96.0, length(playerPos)); // calm far away, no shimmer
            wn = waterNormal(worldPos.xz, mix(0.35, 1.0, fade));
            n = normalize(mat3(gbufferModelView) * wn);
        }
        // A faint trace of the water texture's own streaks so it still reads as Minecraft water.
        Surface s;
        s.albedo = toLinear(tex.rgb) * 0.5;
        s.viewNormal = n; s.playerPos = playerPos; s.lm = lmUV; s.mat = MAT_WATER; s.ao = 1.0; s.screen = gl_FragCoord.xy;
        plainSurface(s);
        vec3 lit = shadeSurface(s, ds, pl);
        float a = 0.10;
        outLayer = vec4(lit * a, a);
        outData = vec4(CODE_WATER / 255.0, lmUV.y, 0.0, 1.0);
        outNormal = vec4(octEncode(n), 0.0, 1.0);
        return;
    }

    if (tex.a < 0.01) discard;
    Surface s;
    s.albedo = toLinear(tex.rgb);
    s.viewNormal = n; s.playerPos = playerPos; s.lm = lmUV; s.mat = mat; s.ao = 1.0; s.screen = gl_FragCoord.xy;
    plainSurface(s);
    s.smoothness = 0.9; s.f0 = vec3(0.04); // glass and ice catch the sun
    s.mapEmission = paintGlow * PAINT_GLOW_EMISSION; // a Glow Coat glows like glowstone
    vec3 lit = shadeSurface(s, ds, pl);
    float a = tex.a;
    outLayer = vec4(lit * a, a);
    outData = vec4(CODE_GLASS / 255.0, lmUV.y, 0.0, 1.0);
    outNormal = vec4(octEncode(n), 0.0, 1.0);
}
#endif
