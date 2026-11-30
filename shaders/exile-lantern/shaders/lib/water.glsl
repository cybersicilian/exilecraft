// Exile Lantern: water. Verdigris-green depths, slow wind-driven ripples, parchment-warm reflections.
#ifndef EL_WATER
#define EL_WATER

float waveHeight(vec2 p) {
    float t = frameTimeCounter;
    vec2 wind = vec2(0.8, 0.6);
    float h = 0.0;
    h += valueNoise(p * 0.18 + wind * t * 0.20) * 0.55;
    h += valueNoise(p * 0.45 - wind.yx * t * 0.35) * 0.30;
    h += valueNoise(p * 1.10 + vec2(-wind.x, wind.y) * t * 0.60) * 0.15;
    return h;
}

// World-space normal of the water surface at a world position (xz).
vec3 waterNormal(vec2 worldXZ, float strength) {
    const float e = 0.08;
    float h0 = waveHeight(worldXZ);
    float hx = waveHeight(worldXZ + vec2(e, 0.0));
    float hz = waveHeight(worldXZ + vec2(0.0, e));
    vec2 g = vec2(h0 - hx, h0 - hz) / e * 0.18 * strength * WATER_WAVES;
    return normalize(vec3(g.x, 1.0, g.y));
}

// Light absorbed per block travelled through water: red goes first, then green, leaving verdigris.
vec3 waterAbsorb(float dist) {
    const vec3 k = vec3(0.32, 0.075, 0.095);
    return exp(-k * dist);
}
vec3 waterScatter(DayState ds, Place pl, float skyLight) {
    vec3 lit = sunlightColor(ds) * 0.05 + ambientColor(ds, pl) * 0.35;
    return P_VERDIGRIS * lit * mix(0.25, 1.0, skyLight);
}

float fresnelSchlick(float cosT, float f0) { return f0 + (1.0 - f0) * pow(1.0 - saturate(cosT), 5.0); }

#endif
