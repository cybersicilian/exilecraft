// Exile Lantern: materials. Reads LabPBR 1.3 maps (_n: normal XY DirectX, AO, height; _s: smoothness, F0,
// porosity/SSS, emission). Where a texture has no maps (vanilla and most mods), it builds a fallback from the
// albedo: a relief normal and height from the texel pattern, and smoothness and metalness from the block id.
#ifndef EL_PBR
#define EL_PBR

uniform sampler2D normals;
uniform sampler2D specular;
uniform ivec2 atlasSize;

struct Material {
    vec3 normal;      // view space
    float smoothness; // perceptual
    vec3 f0;
    float metal;
    float porosity;
    float sss;
    float emission;   // 0..1 from the map
    float ao;
};

// Smoothness and metalness by block id where no _s map exists.
void fallbackSpecular(int mat, vec3 albedo, inout Material m) {
    m.smoothness = 0.12; m.f0 = vec3(0.035); m.metal = 0.0; m.porosity = 0.35;
    if (mat == MAT_GLOSSY)   { m.smoothness = 0.72; m.porosity = 0.0; }
    if (mat == MAT_POLISHED) { m.smoothness = 0.48; m.porosity = 0.05; }
    if (mat == MAT_METAL)    { m.smoothness = 0.62; m.f0 = albedo; m.metal = 1.0; m.porosity = 0.0; }
    if (mat == MAT_WORN_METAL) { m.smoothness = 0.36; m.f0 = mix(vec3(0.04), albedo, 0.7); m.metal = 0.7; m.porosity = 0.0; }
    if (mat == MAT_FOUNDRY)  { m.smoothness = 0.30; m.porosity = 0.1; }
    if (mat == MAT_RESONANCE){ m.smoothness = 0.70; m.porosity = 0.0; }
    if (mat == MAT_LEAVES || mat == MAT_PLANT || mat == MAT_PLANT_TALL) { m.smoothness = 0.22; m.sss = 0.6; m.porosity = 0.6; }
    if (mat == MAT_GLASS)    { m.smoothness = 0.9; m.porosity = 0.0; }
}

// Relief strength by id: stone and bricks read deeply, plants and glass stay flat.
float reliefStrength(int mat) {
    if (mat == MAT_LEAVES || mat == MAT_PLANT || mat == MAT_PLANT_TALL || mat == MAT_GLASS || mat == MAT_WATER) return 0.0;
    if (mat == MAT_FLAME || mat == MAT_GLOW || mat == MAT_LAVA) return 0.3;
    if (mat == MAT_GLOSSY || mat == MAT_METAL) return 0.45;
    return 1.0;
}

// Wrap a coordinate inside its sprite on the atlas.
vec2 spriteWrap(vec2 uv, vec4 sprite) { return sprite.zw + fract((uv - sprite.zw) / sprite.xy) * sprite.xy; }

float albedoHeight(vec2 uv, vec4 sprite) {
    vec3 c = textureLod(gtexture, spriteWrap(uv, sprite), 0.0).rgb;
    return luma(c);
}

// Generated relief normal (tangent space) from the albedo's light and dark texels.
// Three taps (this texel, the next across, the next down): a forward difference, a quarter cheaper than a
// central one. The step is one texel rather than two, so the gain doubles to keep the old depth.
vec3 generatedNormal(vec2 uv, vec4 sprite, float strength) {
    vec2 t = 1.0 / vec2(atlasSize);
    float c = albedoHeight(uv, sprite);
    float r = albedoHeight(uv + vec2(t.x, 0.0), sprite);
    float u = albedoHeight(uv + vec2(0.0, t.y), sprite);
    vec2 g = vec2(c - r, c - u) * 3.2 * strength * NORMAL_STRENGTH;
    return normalize(vec3(g, 1.0));
}

// Generated relief is texel-scale: past about 32 blocks a texel is under a pixel and the relief only shimmers
// (and its full-resolution taps thrash the texture cache), so it fades out there and is skipped beyond.
#define GENERATED_RELIEF_FAR 40.0
float generatedReliefFade(float dist) { return 1.0 - smoothstep(GENERATED_RELIEF_FAR * 0.6, GENERATED_RELIEF_FAR, dist); }

bool hasNormalMap(vec4 n) { return !(abs(n.r - 0.5) < 0.01 && abs(n.g - 0.5) < 0.01 && n.a > 0.99) && (n.r + n.g) > 0.0; }
bool hasSpecularMap(vec4 s) { return (s.r + s.g + s.b) > 0.0 || (s.a > 0.0 && s.a < 0.999); }

#ifdef POM
// Parallax occlusion: march the height (the map's, or the albedo's when generated depth is on).
vec2 parallax(vec2 uv, vec4 sprite, vec3 tangentView, bool useMap, float strength, vec2 dx, vec2 dy, out float depth) {
    depth = 0.0;
    if (tangentView.z > -0.05) return uv;
    vec2 local = (uv - sprite.zw) / sprite.xy;
    vec2 stepUV = tangentView.xy / -tangentView.z * POM_DEPTH * strength / float(POM_SAMPLES);
    float stepH = 1.0 / float(POM_SAMPLES);
    float h = 1.0, sampleH = 1.0;
    for (int i = 0; i < POM_SAMPLES; i++) {
        vec2 c = sprite.zw + fract(local) * sprite.xy;
        sampleH = useMap ? textureGrad(normals, c, dx, dy).a : smoothstep(0.08, 0.75, luma(textureGrad(gtexture, c, dx, dy).rgb));
        if (sampleH >= h) break;
        h -= stepH;
        local += stepUV;
    }
    depth = 1.0 - h;
    return sprite.zw + fract(local) * sprite.xy;
}
#endif

// generatedFade: how much generated relief a surface without a normal map may get (0 none, 1 full).
Material readMaterial(int mat, vec3 albedo, vec2 uv, vec2 dx, vec2 dy,
                      vec4 sprite, mat3 tbn, float generatedFade) {
    Material m;
    m.sss = 0.0; m.emission = 0.0; m.ao = 1.0;
    vec3 tn = vec3(0.0, 0.0, 1.0);
#if PBR_MODE > 0
    vec4 nm = textureGrad(normals, uv, dx, dy);
    vec4 sm = textureGrad(specular, uv, dx, dy);
    if (hasNormalMap(nm)) {
        vec2 xy = nm.rg * 2.0 - 1.0;
        tn = normalize(vec3(xy * NORMAL_STRENGTH, sqrt(saturate(1.0 - dot(xy, xy)))));
        m.ao = nm.b;
    }
  #if PBR_MODE > 1
    else if (generatedFade > 0.0 && all(greaterThan(sprite.xy, vec2(0.0)))) {
        float rs = reliefStrength(mat) * generatedFade;
        if (rs > 0.0) tn = generatedNormal(uv, sprite, rs);
    }
  #endif
    if (hasSpecularMap(sm)) {
        m.smoothness = sm.r;
        int g = int(sm.g * 255.0 + 0.5);
        if (g >= 230) {
            m.metal = 1.0;
            m.f0 = albedo;
            if (g == 230) m.f0 = vec3(0.531, 0.512, 0.496);      // iron
            else if (g == 231) m.f0 = vec3(0.944, 0.776, 0.373); // gold
            else if (g == 234) m.f0 = vec3(0.955, 0.638, 0.538); // copper
            else if (g == 236) m.f0 = vec3(0.673, 0.637, 0.585); // platinum
            else if (g == 237) m.f0 = vec3(0.962, 0.949, 0.922); // silver
        } else {
            m.metal = 0.0;
            m.f0 = vec3(max(sm.g, 0.02));
        }
        int b = int(sm.b * 255.0 + 0.5);
        m.porosity = b < 65 ? float(b) / 64.0 : 0.0;
        m.sss = b >= 65 ? float(b - 65) / 190.0 : 0.0;
        m.emission = sm.a < 0.999 ? sm.a * (255.0 / 254.0) : 0.0;
    } else {
        fallbackSpecular(mat, albedo, m);
    }
#else
    fallbackSpecular(mat, albedo, m);
#endif
    m.normal = safeNormalize(tbn * tn, tbn[2]);
    return m;
}

#endif
