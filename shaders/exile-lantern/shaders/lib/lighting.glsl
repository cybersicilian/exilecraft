// Exile Lantern: forward lighting for every lit surface (terrain, entities, block entities, hand).
#ifndef EL_LIGHTING
#define EL_LIGHTING

// GGX specular for one light, energy scaled to sit beside the Lambert term.
vec3 ggxSpecular(vec3 n, vec3 l, vec3 v, float smoothness, vec3 f0) {
    float rough = max(pow(1.0 - smoothness, 2.0), 0.02);
    float a2 = rough * rough;
    vec3 h = normalize(l + v);
    float NdotH = saturate(dot(n, h)), NdotL = saturate(dot(n, l)), NdotV = max(dot(n, v), 1e-3), VdotH = saturate(dot(v, h));
    float d = a2 / (PI * pow(NdotH * NdotH * (a2 - 1.0) + 1.0, 2.0));
    float k = rough * 0.5;
    float g = (NdotL / (NdotL * (1.0 - k) + k)) * (NdotV / (NdotV * (1.0 - k) + k));
    vec3 F = f0 + (1.0 - f0) * pow(1.0 - VdotH, 5.0);
    return F * (d * g / max(4.0 * NdotV, 1e-3));
}

vec3 envFresnel(float NdotV, vec3 f0, float smoothness) {
    return f0 + (max(vec3(smoothness), f0) - f0) * pow(1.0 - saturate(NdotV), 5.0);
}

struct Surface {
    vec3 albedo;      // linear
    vec3 viewNormal;  // geometric normal (shadow bias)
    vec3 shadeNormal; // with the material's relief
    float smoothness;
    vec3 f0;
    float metal;
    float sss;
    float mapEmission;
    vec3 playerPos;   // camera-relative world position
    vec2 lm;          // block, sky (0..1)
    int mat;
    float ao;
    vec2 screen;      // pixel coordinate, for dither
};

void plainSurface(inout Surface s) {
    s.shadeNormal = s.viewNormal; s.smoothness = 0.1; s.f0 = vec3(0.035); s.metal = 0.0; s.sss = 0.0; s.mapEmission = 0.0;
}

// How strongly a texel glows, by material. Emission is in units of the albedo.
float emission(Surface s, out vec3 tint) {
    tint = vec3(1.0);
    float l = luma(s.albedo);
    if (s.mat == MAT_GLOW) return 1.6;
    if (s.mat == MAT_LAVA) { tint = vec3(1.0, 0.85, 0.7); return 2.2; }
    if (s.mat == MAT_FLAME) {
        // Only the flame and the hot glass of a lamp glow, not its iron cage.
        float hot = smoothstep(0.22, 0.6, l) * smoothstep(0.0, 0.25, s.albedo.r - s.albedo.b);
    #ifdef LAMP_FLICKER
        float f = 0.9 + 0.1 * valueNoise(vec2(frameTimeCounter * 7.0, floor(s.playerPos.x + cameraPosition.x) * 3.1 + floor(s.playerPos.z + cameraPosition.z)));
    #else
        float f = 1.0;
    #endif
        return hot * 2.4 * f;
    }
    if (s.mat == MAT_RESONANCE) {
        // Resonance is the one blue-white in the pack; only those texels breathe.
        vec3 c = s.albedo;
        float blueWhite = smoothstep(0.03, 0.12, c.b - c.r) * smoothstep(0.25, 0.6, l) + smoothstep(0.75, 0.95, l) * 0.6;
        tint = P_RES_LIGHT / max(luma(P_RES_LIGHT), 1e-3) * 0.6 + 0.4;
        return saturate(blueWhite) * 2.6 * resonanceBreath();
    }
#ifdef FOUNDRY_HEAT
    if (s.mat == MAT_FOUNDRY) {
        // Banked heat: the reddest, darkest texels (the mortar lines) hold a faint ember that breathes very slowly.
        float red = smoothstep(0.02, 0.10, s.albedo.r - max(s.albedo.g, s.albedo.b)) * (1.0 - smoothstep(0.05, 0.25, l));
        float breath = 0.6 + 0.4 * sin(frameTimeCounter * (TAU / 23.0) + (s.playerPos.x + s.playerPos.z + cameraPosition.x + cameraPosition.z) * 0.15);
        tint = vec3(2.2, 0.8, 0.35);
        return red * 0.9 * breath;
    }
#endif
    return 0.0;
}

vec3 shadeSurface(Surface s, DayState ds, Place pl) {
    vec3 worldNormal = mat3(gbufferModelViewInverse) * s.viewNormal;
    vec3 n = s.shadeNormal;
    vec3 lightDir = normalize(shadowLightPosition);
    float NdotLgeo = dot(s.viewNormal, lightDir);
    float NdotL = dot(n, lightDir) * smoothstep(-0.05, 0.1, NdotLgeo); // relief never lights a face turned away
    bool foliage = s.mat == MAT_LEAVES || s.mat == MAT_PLANT || s.mat == MAT_PLANT_TALL;
    float sss = max(s.sss, foliage ? 0.6 : 0.0);
    // Foliage takes light from both sides so leaves never go flat grey; it also glows when backlit.
    float diffuse = foliage ? (0.55 + 0.45 * abs(NdotLgeo)) : saturate(NdotL);
    vec3 viewDir = normalize(mat3(gbufferModelView) * s.playerPos);
    vec3 V = -viewDir;

    // Sky access: kills sunlight in caves beyond the shadow distance.
    float skyAccess = smoothstep(0.35, 0.95, s.lm.y);

    vec3 sun = vec3(0.0);
    vec3 spec = vec3(0.0);
#if defined HAS_SUN
    vec3 sunCol = sunlightColor(ds);
    vec3 vis = vec3(skyAccess);
  // Iris lists a toggle only if some file tests it with a bare "#ifdef NAME" line: not "#if defined", no trailing comment.
  #ifdef SHADOWS
    #ifndef PROGRAM_DH // Distant Horizons land lies past the shadow map
    // A window's far side (#1601) lies outside this world's shadow map: it takes the sky-access term alone.
    if ((diffuse > 0.001 || sss > 0.0) && skyAccess > 0.001 && exileWindow == 0) vis *= sampleShadow(s.playerPos, worldNormal, saturate(abs(NdotLgeo)), s.screen);
    #endif
  #endif
    sun = sunCol * diffuse * vis;
    if (sss > 0.0) {
        // Subsurface glow: light through a redwood canopy turns gold-green.
        float back = pow(saturate(dot(viewDir, lightDir)), 4.0);
        sun += sunCol * vis * back * sss * vec3(1.0, 0.95, 0.6);
    }
  #ifdef SPECULAR
    // Only faces the sun actually reaches get its highlight (most of a shadowed scene skips GGX outright).
    if (NdotL > 0.0 && max(vis.r, max(vis.g, vis.b)) > 0.001)
        spec += sunCol * vis * ggxSpecular(n, lightDir, V, s.smoothness, s.f0) * NdotL;
  #endif
#endif

    // Sky ambient: brighter from above, darker under overhangs; the lightmap carries vanilla's flood fill.
    vec3 shadeWorldN = mat3(gbufferModelViewInverse) * n;
    float upness = shadeWorldN.y * 0.5 + 0.5;
    vec3 amb = ambientColor(ds, pl) * (pow(s.lm.y, 2.2) * (0.6 + 0.4 * upness));
#ifndef HAS_SKY
    amb = ambientColor(ds, pl) * (0.75 + 0.25 * upness);
#endif

    // Lamplight; the light you hold also counts, so a torch in hand lights a cave.
    float handLight = float(heldBlockLightValue) / 15.0 * (1.0 - smoothstep(0.0, 12.0, length(s.playerPos)));
    vec3 lamp = lampColor(max(s.lm.x, handLight * 0.85));

    // The Foundry's soot-red breath fills its halls even where no lamp is lit.
    vec3 foundry = mix(P_MOLTEN_DK, P_COPPER, 0.25) * 0.07 * foundryWeight();

    // The floor: dark is soot, never black. Night vision lifts it.
    vec3 floorLight = P_SOOT_MID * 0.06 + vec3(0.25, 0.27, 0.3) * nightVision;

#ifdef PROGRAM_TERRAIN
    // A window's far side (Exile Portals, #1601) is lit by its own world's rules, not this one's: that world's ambient
    // (flat where it has no sky, as its own folder does), no sun where it has none, and no Foundry breath from here.
    if (exileWindow > 0) {
        int farDim = exileWindow - 1;
        vec3 farAmb = ambientOf(farDim, ds, placeOf(farDim));
        amb = worldHasSky(farDim) ? farAmb * (pow(s.lm.y, 2.2) * (0.6 + 0.4 * upness)) : farAmb * (0.75 + 0.25 * upness);
        if (!worldHasSky(farDim)) { sun = vec3(0.0); spec = vec3(0.0); }
        foundry = vec3(0.0);
    }
#endif

    vec3 light = (sun + amb + lamp + foundry + floorLight) * s.ao;
    vec3 diffuseAlbedo = s.albedo * (1.0 - s.metal);

#ifdef SPECULAR
    // Reflections of the sky (and a little lamplight) on polished, metal and wet faces.
    float NdotV = saturate(dot(n, V));
    vec3 Fenv = envFresnel(NdotV, s.f0, s.smoothness);
    float gloss = s.smoothness * s.smoothness;
    // The reflected sky only shows on glossy faces. Matte stone and dirt (gloss about 0.015) take the ambient
    // instead, which is what the mix gave them anyway, and save the whole sky gradient per pixel.
    vec3 env = amb * 1.5;
    if (gloss > 0.04) {
        vec3 R = mat3(gbufferModelViewInverse) * reflect(viewDir, n);
        vec3 skyR = skyGradient(normalize(vec3(R.x, abs(R.y) * 0.8 + 0.2 * R.y, R.z)), ds, pl);
        env = mix(env, skyR, gloss);
    }
    env = env * skyAccess * s.ao + lamp * 0.25 * gloss;
    spec += env * Fenv;
    diffuseAlbedo *= 1.0 - Fenv * 0.5;
    // Metals are lit only through their reflections, tinted by the metal itself.
    vec3 metalLit = s.metal > 0.0 ? s.albedo * (amb * 0.35 + lamp * 0.5 + sun * 0.25) * s.metal : vec3(0.0);
#else
    vec3 metalLit = s.albedo * light * s.metal;
#endif

    vec3 tint;
    float e = max(emission(s, tint), s.mapEmission * 2.4);
    return diffuseAlbedo * light + metalLit + spec + s.albedo * tint * e;
}

#endif
