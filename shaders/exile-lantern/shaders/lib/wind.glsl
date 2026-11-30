// Exile Lantern: wind in leaves and plants (shared by the terrain and shadow passes so shadows move too).
#ifndef EL_WIND
#define EL_WIND

vec3 windOffset(vec3 worldPos, int mat, bool isTop) {
#ifdef WAVING_PLANTS
    float t = frameTimeCounter;
    float gust = 0.75 + 0.25 * sin(t * 0.37 + worldPos.x * 0.02) + rainStrength * 0.8;
    if (mat == MAT_LEAVES) {
        float a = 0.032 * gust;
        return vec3(sin(t * 1.7 + worldPos.x * 0.6 + worldPos.y * 0.3),
                    sin(t * 1.3 + worldPos.z * 0.5) * 0.4,
                    cos(t * 1.5 + worldPos.z * 0.6 + worldPos.y * 0.2)) * a;
    }
    float amp = 0.0;
    if (mat == MAT_PLANT) amp = isTop ? 1.0 : 0.0;
    if (mat == MAT_PLANT_TALL) amp = isTop ? 2.0 : 1.0; // upper half: its foot matches the lower half's tip
    if (amp > 0.0) {
        vec2 w = vec2(sin(t * 2.0 + worldPos.x * 0.8 + worldPos.z * 0.4), cos(t * 1.6 + worldPos.z * 0.8 + worldPos.x * 0.3));
        return vec3(w.x, 0.0, w.y) * 0.065 * amp * gust;
    }
#endif
    return vec3(0.0);
}

#endif
