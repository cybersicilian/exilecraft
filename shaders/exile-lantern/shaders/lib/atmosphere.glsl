// Exile Lantern: the air. Time of day, the six rings round the Sunken Foundry, every dimension's fog and sky.
#ifndef EL_ATMOSPHERE
#define EL_ATMOSPHERE

// ---------------------------------------------------------------------------------------------
// Palette (the pack's palette.json ramps, in linear light).
#define P_SOOT        hex(0x151417)
#define P_SOOT_MID    hex(0x232126)
#define P_PARCHMENT   hex(0xe9dcb6)
#define P_PARCH_MID   hex(0xc9b48a)
#define P_PARCH_DARK  hex(0x8c7853)
#define P_STARGLASS   hex(0xf8ebbd)
#define P_MOLTEN      hex(0xdc6420)
#define P_MOLTEN_LT   hex(0xf8993a)
#define P_MOLTEN_DK   hex(0x5c1a0c)
#define P_RESONANCE   hex(0x9fcdef)
#define P_RES_LIGHT   hex(0xcfe9fb)
#define P_VERDIGRIS   hex(0x3a6b5e)
#define P_VERD_DARK   hex(0x24443d)
#define P_PLATINUM    hex(0xa3b0c4)
#define P_BRASS       hex(0xcfa94e)
#define P_COPPER      hex(0xa8562f)
#define P_IRON        hex(0x55555d)

// ---------------------------------------------------------------------------------------------
// Time of day.
struct DayState {
    float sunH;      // sun height, -1..1
    float day;       // 0 night .. 1 full day
    float twilight;  // peaks at sunrise and sunset
    float night;
    float morning;   // 1 at dawn, used for low mist
};

DayState dayState() {
    DayState s;
    vec3 up = gbufferModelView[1].xyz;
    s.sunH = dot(normalize(sunPosition), up);
    s.day = smoothstep(-0.06, 0.22, s.sunH);
    s.twilight = exp(-abs(s.sunH + 0.02) * 9.0);
    s.night = 1.0 - smoothstep(-0.2, 0.02, s.sunH);
    // sunAngle: 0 sunrise, 0.25 noon, 0.5 sunset.
    float a = fract(sunAngle + 0.08);
    s.morning = smoothstep(0.0, 0.05, a) * (1.0 - smoothstep(0.08, 0.2, a));
    return s;
}

// ---------------------------------------------------------------------------------------------
// Places. A place is everything the air does in one region: fog, grade and sunbeams.
struct Place {
    vec3 fogTint;       // multiplies the sky-matched fog colour
    float fogDensity;   // multiplier
    float lowMist;      // extra fog hugging the ground near sea level
    vec3 horizon;       // horizon colour at noon
    vec3 zenith;        // zenith colour at noon
    vec3 shadowTint;    // grade: what the shadows lean toward
    vec3 lightTint;     // grade: what the highlights lean toward
    float saturation;
    float shafts;       // sunbeam strength
};

Place placeMix(Place a, Place b, float t) {
    Place p;
    p.fogTint = mix(a.fogTint, b.fogTint, t);
    p.fogDensity = mix(a.fogDensity, b.fogDensity, t);
    p.lowMist = mix(a.lowMist, b.lowMist, t);
    p.horizon = mix(a.horizon, b.horizon, t);
    p.zenith = mix(a.zenith, b.zenith, t);
    p.shadowTint = mix(a.shadowTint, b.shadowTint, t);
    p.lightTint = mix(a.lightTint, b.lightTint, t);
    p.saturation = mix(a.saturation, b.saturation, t);
    p.shafts = mix(a.shafts, b.shafts, t);
    return p;
}

Place makePlace(vec3 fogTint, float dens, float mist, vec3 horizon, vec3 zenith, vec3 sh, vec3 li, float sat, float shafts) {
    Place p;
    p.fogTint = fogTint; p.fogDensity = dens; p.lowMist = mist; p.horizon = horizon; p.zenith = zenith;
    p.shadowTint = sh; p.lightTint = li; p.saturation = sat; p.shafts = shafts;
    return p;
}

// The overworld rings (docs/worldgen.md, "The world in rings"): radius from the Foundry at 0,0.
//   Wake 0-600, Settling 600-1500, Frontier 1500-2700, Hardlands 2700-3900, Outlands 3900-5000, Beyond.
Place ringPlace(int i) {
    if (i == 0) // Wake: a gentle parchment-gold morning; where you wake.
        return makePlace(vec3(1.00, 0.95, 0.84), 0.85, 0.6, hex(0xd6d0bc), hex(0x4374b8), vec3(1.02, 0.98, 0.95), vec3(1.04, 1.0, 0.92), 1.00, 1.0);
    if (i == 1) // Settling: grey-green mist in the taiga and dark forest.
        return makePlace(vec3(0.86, 0.94, 0.90), 1.25, 1.3, hex(0xbcc4b8), hex(0x4a73a6), vec3(0.96, 1.0, 0.98), vec3(1.0, 1.0, 0.96), 0.94, 1.0);
    if (i == 2) // Frontier: amber redwood haze; tall sunbeams.
        return makePlace(vec3(1.06, 0.90, 0.72), 1.15, 0.9, hex(0xdcc8a4), hex(0x4a78b0), vec3(1.04, 0.96, 0.90), vec3(1.05, 0.98, 0.88), 1.06, 1.7);
    if (i == 3) // Hardlands: thin, cold, clear air.
        return makePlace(vec3(0.90, 0.97, 1.06), 0.65, 0.4, hex(0xc8d2dc), hex(0x3f70b6), vec3(0.95, 0.98, 1.04), vec3(1.0, 1.0, 1.02), 0.90, 0.8);
    if (i == 4) // Outlands: volcanic ash, ochre and sulphur.
        return makePlace(vec3(1.02, 0.86, 0.72), 1.55, 0.8, hex(0xc6ae90), hex(0x5b6e94), vec3(1.0, 0.92, 0.88), vec3(1.04, 0.96, 0.86), 0.88, 1.1);
    // Beyond: the plain world past the map.
    return makePlace(vec3(1.0), 1.0, 0.8, hex(0xccc9bc), hex(0x4a74ae), vec3(1.0), vec3(1.0), 1.0, 1.0);
}

Place biomeAdjust(Place p) {
    // Biome weights come smoothed from shaders.properties, so crossing a border fades over a few seconds.
    p = placeMix(p, makePlace(vec3(0.72, 0.86, 0.62), 2.1, 2.2, hex(0xa5ab8c), hex(0x5d7184), vec3(0.94, 1.0, 0.92), vec3(0.98, 1.0, 0.9), 0.86, 0.9), biomeSwamp);
    p = placeMix(p, makePlace(vec3(1.06, 0.95, 0.80), 0.55, 0.1, hex(0xe2d2aa), hex(0x5b7fae), vec3(1.04, 0.98, 0.92), vec3(1.06, 1.0, 0.9), 1.0, 0.8), biomeDry);
    p = placeMix(p, makePlace(vec3(0.92, 0.98, 1.08), 0.9, 0.5, hex(0xd0d8e0), hex(0x5378a8), vec3(0.95, 0.98, 1.05), vec3(1.0, 1.0, 1.03), 0.86, 0.8), biomeCold);
    p = placeMix(p, makePlace(vec3(0.84, 0.96, 0.82), 1.6, 1.4, hex(0xb8c4a4), hex(0x557a96), vec3(0.96, 1.02, 0.94), vec3(1.0, 1.02, 0.92), 1.06, 1.5), biomeJungle);
    p = placeMix(p, makePlace(vec3(0.96, 0.86, 0.98), 1.3, 1.6, hex(0xc4b4c0), hex(0x5e6c94), vec3(1.0, 0.95, 1.02), vec3(1.02, 0.98, 1.02), 0.95, 1.0), biomeMushroom);
    p.shafts *= 1.0 + 0.5 * biomeForest;
    return p;
}

// A world's air by its DIM_* code. Where the code is this folder's DIMENSION the compiler folds the branches away; a
// window's far side (Exile Portals, #1601) asks at run time. The overworld's rings and the biome weights belong to
// where the camera stands, so the overworld and elsewhere give the plain air here and currentPlace() adds them.
Place placeOf(int dim) {
    if (dim == DIM_NETHER)
        // The reworked Nether, reached only through the Foundry: soot above, molten glow below.
        return makePlace(vec3(1.0), 1.0, 0.0, P_MOLTEN_DK, P_SOOT_MID, vec3(1.06, 0.92, 0.88), vec3(1.08, 0.96, 0.84), 0.92, 0.0);
    if (dim == DIM_END)
        return makePlace(vec3(1.0), 1.0, 0.0, hex(0x33303a), P_SOOT, vec3(0.98, 0.96, 1.04), vec3(1.0, 1.0, 1.04), 0.85, 0.0);
    if (dim == DIM_GEARWARD)
        // Reach of motion: brass haze over endless works.
        return makePlace(vec3(1.06, 0.96, 0.78), 1.1, 0.8, hex(0xd8c08a), hex(0x6e6a5c), vec3(1.04, 0.98, 0.9), vec3(1.06, 1.0, 0.86), 0.95, 1.3);
    if (dim == DIM_KILN)
        // Reach of heat: a sky like the inside of a kiln.
        return makePlace(vec3(1.1, 0.82, 0.6), 1.4, 0.4, P_MOLTEN_LT, P_MOLTEN_DK, vec3(1.06, 0.92, 0.86), vec3(1.08, 0.96, 0.82), 0.95, 0.0);
    if (dim == DIM_STORMWIRE)
        // Reach of current: iron-grey storm light.
        return makePlace(vec3(0.9, 0.95, 1.06), 1.2, 0.6, hex(0x8d99a5), hex(0x36363d), vec3(0.95, 0.98, 1.05), vec3(1.0, 1.0, 1.04), 0.8, 0.6);
    if (dim == DIM_PRISM)
        // Reach of light: pale starglass air that splits at the edges.
        return makePlace(vec3(1.04, 1.02, 0.96), 0.7, 0.3, hex(0xfff9e6), hex(0xa3b0c4), vec3(1.0, 0.98, 1.04), vec3(1.04, 1.02, 0.96), 1.1, 1.4);
    if (dim == DIM_DARK)
        return makePlace(vec3(0.9), 1.3, 0.0, P_SOOT_MID, P_SOOT, vec3(0.96, 0.95, 1.04), vec3(1.0, 0.98, 1.04), 0.6, 0.0);
    if (dim == DIM_AETHER)
        // Above the clouds: thin cold-gold air, the sky deep blue overhead, little fog, long sunbeams.
        return makePlace(vec3(1.02, 1.0, 0.96), 0.45, 0.0, hex(0xe6e2d2), hex(0x3a6cc0), vec3(0.97, 0.99, 1.04), vec3(1.05, 1.02, 0.94), 1.04, 1.6);
    if (dim == DIM_TWILIGHT)
        // The forest's endless dusk: violet overhead, moss-green mist in the trees.
        return makePlace(vec3(0.82, 0.92, 0.86), 1.5, 1.8, hex(0x8a8fa0), hex(0x2e3156), vec3(0.94, 1.0, 1.04), vec3(1.02, 1.0, 0.94), 0.92, 1.2);
    if (dim == DIM_OTHERSIDE)
        // Sculk under a stone sky: verdigris-soot, the one cold teal.
        return makePlace(vec3(0.8, 0.95, 0.95), 1.6, 0.0, hex(0x1d3a3c), P_SOOT, vec3(0.92, 1.0, 1.02), vec3(0.96, 1.02, 1.02), 0.7, 0.0);
    if (dim == DIM_SPACE)
        // No air: no fog, no mist, a hard white sun on grey dust.
        return makePlace(vec3(1.0), 0.0, 0.0, P_SOOT_MID, P_SOOT, vec3(0.98, 0.98, 1.02), vec3(1.0, 1.0, 1.0), 0.85, 0.0);
    // The overworld past the rings, and another world with a sky (pocket dimensions, spatial storage): the plain air.
    return ringPlace(5);
}

Place currentPlace() {
#if DIMENSION == DIM_ELSEWHERE
    // Another world with a sky: the plain air, no rings, no Foundry.
    return biomeAdjust(ringPlace(5));
#elif DIMENSION != DIM_OVERWORLD
    return placeOf(DIMENSION);
#else
    float d = length(cameraPosition.xz);
  #ifdef RING_GRADING
    const float edges[5] = float[5](600.0, 1500.0, 2700.0, 3900.0, 5000.0);
    const float band = 180.0; // ring borders wander (Voronoi cells), so fade over a wide band
    int i = 0;
    for (int k = 0; k < 5; k++) if (d > edges[k] - band) i = k + 1;
    Place p = ringPlace(i);
    if (i > 0) {
        float t = smoothstep(edges[i - 1] - band, edges[i - 1] + band, d);
        p = placeMix(ringPlace(i - 1), ringPlace(i), t);
    }
  #else
    Place p = ringPlace(5);
  #endif
    return biomeAdjust(p);
#endif
}

// How much of the Sunken Foundry you are inside: near the centre and out of the sky.
float foundryWeight() {
#if DIMENSION == DIM_OVERWORLD
    float d = length(cameraPosition.xz);
    float underground = 1.0 - smoothstep(20.0, 120.0, float(eyeBrightnessSmooth.y));
    return (1.0 - smoothstep(380.0, 520.0, d)) * underground * (1.0 - smoothstep(40.0, 70.0, cameraPosition.y));
#else
    return 0.0;
#endif
}

// ---------------------------------------------------------------------------------------------
// Light colours.
vec3 sunlightColor(DayState s) {
#if DIMENSION == DIM_SPACE
    return mix(vec3(1.0, 0.98, 0.95) * 3.0, P_PLATINUM * 0.25, 1.0 - s.day);
#elif defined HAS_SUN
    vec3 noon = vec3(1.0, 0.92, 0.80) * 2.4;            // parchment-warm white
    vec3 low = mix(P_MOLTEN_LT, P_STARGLASS, 0.35) * 1.5; // copper-gold at the horizon
    vec3 moon = mix(P_PLATINUM, vec3(0.5, 0.56, 0.7), 0.5) * 0.22;
    vec3 c = mix(low, noon, smoothstep(0.05, 0.45, s.sunH));
    c = mix(moon, c, s.day);
    c *= 1.0 - rainStrength * 0.75;
  #if DIMENSION == DIM_STORMWIRE
    c *= vec3(0.85, 0.92, 1.05);
  #endif
    return c * mix(1.0, 0.8, smoothstep(0.0, 1.0, s.twilight) * (1.0 - s.day)); // dip at the turn
#else
    return vec3(0.0);
#endif
}

// A world's ambient light by its DIM_* code (folded where it is this folder's DIMENSION; run time for a window, #1601).
vec3 ambientOf(int dim, DayState s, Place p) {
    if (dim == DIM_NETHER) return mix(P_MOLTEN_DK, P_MOLTEN, 0.25) * 0.55;
    if (dim == DIM_END) return hex(0x33303a) * 0.9 + P_PLATINUM * 0.05;
    if (dim == DIM_KILN) return mix(P_MOLTEN_DK, P_MOLTEN, 0.4) * 0.7;
    if (dim == DIM_DARK) return P_SOOT_MID * 0.6;
    if (dim == DIM_OTHERSIDE) return mix(P_SOOT_MID, P_VERD_DARK, 0.45) * 0.7;
    if (dim == DIM_SPACE) return P_SOOT_MID * 0.35 + P_PLATINUM * 0.03; // no sky to fill the shadows
    vec3 day = mix(p.zenith, p.horizon, 0.35) * 0.62;
    vec3 night = vec3(0.07, 0.085, 0.13) * 0.55;
    vec3 c = mix(night, day, s.day);
    c = mix(c, c * vec3(1.15, 0.92, 0.78), s.twilight * 0.5);
    return c * (1.0 - rainStrength * 0.45);
}

vec3 ambientColor(DayState s, Place p) { return ambientOf(DIMENSION, s, p); }

// Lamplight: everything that burns is warm (molten and starglass), never white.
vec3 lampColor(float blockLight) {
    vec3 c = mix(P_MOLTEN_LT, P_STARGLASS, 0.30) * 1.25;
    float curve = pow(blockLight, 3.2) * 1.4 + pow(blockLight, 9.0) * 0.8;
    return c * curve;
}

// ---------------------------------------------------------------------------------------------
// The sky's colour in a world-space direction (no stars). Fog takes this colour too, so far land
// melts into exactly the sky behind it.
vec3 sunDirWorld() { return normalize(mat3(gbufferModelViewInverse) * sunPosition); }

// A world's sky by its DIM_* code (folded where it is this folder's DIMENSION; run time for a window, #1601).
vec3 skyGradientOf(int dim, vec3 dir, DayState s, Place p) {
    if (dim == DIM_NETHER) {
        float h = dir.y * 0.5 + 0.5;
        return mix(P_MOLTEN_DK * 0.9, P_SOOT * 0.6, smoothstep(0.2, 0.8, h));
    }
    if (worldVoid(dim) || dim == DIM_SPACE) return mix(p.horizon, p.zenith, saturate(dir.y)) * 0.5;
    if (dim == DIM_KILN) {
        float h = dir.y * 0.5 + 0.5;
        return mix(P_MOLTEN_LT * 0.9, P_MOLTEN_DK, smoothstep(0.3, 0.9, h));
    }
    vec3 sd = sunDirWorld();
    float up = saturate(dir.y);
    float hor = pow(1.0 - up, 4.5);
    // Noon.
    vec3 c = mix(p.zenith, p.horizon, hor);
    // Sunrise and sunset: copper horizon, starglass near the sun, a dusk-blue zenith.
    vec3 dusk = mix(hex(0x2c3656), mix(P_COPPER, P_MOLTEN_LT, 0.45) * 0.8, pow(hor, 1.6));
    float towardSun = saturate(dot(normalize(dir.xz + 1e-4), normalize(sd.xz + 1e-4)) * 0.5 + 0.5);
    dusk = mix(dusk, mix(dusk, P_STARGLASS * 0.75, pow(hor, 3.0)), pow(towardSun, 3.0));
    c = mix(c, dusk, s.twilight * 0.9);
    // Night: deep blue-soot, never black.
    vec3 nightC = mix(hex(0x0b0e17), hex(0x1c2131), hor);
    c = mix(nightC, c, saturate(s.day + s.twilight * 0.6));
    // Sun glow.
    float mu = dot(dir, sd);
    c += P_STARGLASS * (pow(saturate(mu), 12.0) * 0.35 + pow(saturate(mu), 400.0) * 2.5) * s.day * (1.0 - rainStrength);
    c += P_MOLTEN_LT * pow(saturate(mu), 12.0) * s.twilight * 0.3 * (1.0 - rainStrength);
    // Below the horizon fades to the ground-haze colour so the void plane never shows.
    c = mix(c, p.horizon * mix(0.12, 0.6, s.day), smoothstep(0.0, -0.25, dir.y));
    // Rain greys it all, horizon included.
    c = mix(c, vec3(luma(c)) * vec3(0.95, 0.97, 1.0) * 0.7, rainStrength * 0.75);
    return c;
}

vec3 skyGradient(vec3 dir, DayState s, Place p) { return skyGradientOf(DIMENSION, dir, s, p); }

// ---------------------------------------------------------------------------------------------
// Fog. Returns transmittance in w (1 = clear) and in-scattered colour in rgb. fogOf takes the world by its DIM_* code
// and the camera's own place as numbers: fw the Sunken Foundry weight, caveDark how far from the sky the eye is (0..1),
// mist the ground mist round the camera (exileMist). fogFor is this folder's world from where the camera stands, and
// closes at the loaded edge (exileFogFar) while nothing is drawn beyond it; a
// window's far side (#1601) calls fogOf with its own world.
vec4 fogOf(int dim, vec3 worldDir, float dist, float worldY, DayState s, Place p, float fw, float caveDark, vec2 mist) {
    vec3 col;
    float density, edge;
    if (dim == DIM_NETHER) {
        // Two layers: molten glow near the lava sea, soot above.
        float low = 1.0 - smoothstep(31.0, 90.0, worldY);
        col = mix(P_SOOT_MID * 1.2, mix(P_MOLTEN_DK, P_MOLTEN, 0.35) * 1.3, low);
        density = 0.010 + 0.012 * low;
        edge = smoothstep(fogFar() * 0.45, fogFar() * 0.95, dist);
    } else if (worldVoid(dim)) {
        col = mix(p.horizon, P_PLATINUM * 0.15, 0.2) * 0.6;
        density = dim == DIM_OTHERSIDE ? 0.009 : 0.004;
        edge = smoothstep(fogFar() * 0.6, fogFar(), dist);
    } else {
        col = skyGradientOf(dim, worldDir, s, p) * p.fogTint;
        density = 0.0018 * p.fogDensity;
        density += rainStrength * 0.006;
        // Ground mist: thick at dawn, hugging sea level, thin by noon.
        float lowMist = p.lowMist * (0.25 + 0.75 * s.morning + 0.4 * s.night) * exp(-max(worldY - 62.0, 0.0) / 14.0);
        density += 0.006 * lowMist;
        // Dawn mist lying in low ground (Exile Wilderness): thick under its top, clear above.
        density += 0.03 * mist.x * (1.0 - smoothstep(mist.y, mist.y + 5.0, worldY));
        density *= mix(1.0, 0.65, s.day * (1.0 - s.twilight)); // noon air is clearest
        edge = smoothstep(fogFar() * 0.72, fogFar() * 1.0, dist);
    }
    density *= FOG_DENSITY;

    // The Sunken Foundry: soot-red air that smells of old fires.
    col = mix(col, mix(P_SOOT_MID, P_MOLTEN_DK, 0.55), fw);
    density = mix(density, 0.022, fw * 0.7);

    // In caves with no sky, fog darkens to soot rather than glowing like the sky.
    if (worldHasSky(dim)) col = mix(col, P_SOOT_MID * 0.6, caveDark * (1.0 - fw) * 0.85);

    // Being inside a fluid.
    if (isEyeInWater == 1) { col = mix(P_VERD_DARK, P_VERDIGRIS, 0.35) * mix(0.15, 0.6, float(eyeBrightnessSmooth.y) / 240.0); density = 0.06; edge = 0.0; }
    if (isEyeInWater == 2) { col = P_MOLTEN * 1.5; density = 1.2; edge = 0.0; }
    if (isEyeInWater == 3) { col = P_PLATINUM * 0.9; density = 0.9; edge = 0.0; }

    float t = exp(-dist * density);
    t = min(t, 1.0 - edge);
    // Blindness and the Warden's darkness close in.
    float closeIn = max(blindness, darknessFactor);
    if (closeIn > 0.0) {
        t = min(t, 1.0 - smoothstep(2.0, 12.0, dist) * closeIn);
        col = mix(col, P_SOOT * 0.3, closeIn);
    }
    return vec4(col, t);
}

vec4 fogFor(vec3 worldDir, float dist, float worldY, DayState s, Place p) {
    float caveDark = 1.0 - smoothstep(0.0, 0.6, float(eyeBrightnessSmooth.y) / 240.0);
    vec4 fog = fogOf(DIMENSION, worldDir, dist, worldY, s, p, foundryWeight(), caveDark, exileMist);
    // The loaded edge: where no far land stands behind new chunks, they arrive inside the fog, never in clear view.
    // A cylinder round the camera, as chunks load, so looking down from a height closes nothing extra.
    if (isEyeInWater == 0) {
        float horizontal = dist * length(worldDir.xz);
        if (exileFogFar > 0.0)
            fog.a = min(fog.a, 1.0 - smoothstep(exileFogFar * 0.85, exileFogFar, horizontal));
#ifdef DISTANT_HORIZONS
        // The act trims only distant land. Avoid smoothstep on coincident planes at the loaded edge.
        if (exileActFog.y > 0.0 && horizontal > exileActFog.x) {
            if (horizontal >= exileActFog.y) fog.a = 0.0;
            else fog.a = min(fog.a, 1.0 - smoothstep(exileActFog.x, exileActFog.y, horizontal));
        }
#endif
    }
    return fog;
}

// Fog on a window's far side (#1601): its own world's fog, with the surface's own sky light standing in for the eye's
// (a cave seen from under open sky still fogs like a cave) and none of the camera's Foundry or ground mist.
vec4 windowFog(int dim, vec3 worldDir, float dist, float worldY, DayState s, float skyLight) {
    return fogOf(dim, worldDir, dist, worldY, s, placeOf(dim), 0.0, 1.0 - smoothstep(0.0, 0.6, skyLight), vec2(0.0));
}

#endif
