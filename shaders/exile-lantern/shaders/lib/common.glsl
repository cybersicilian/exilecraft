// Exile Lantern: shared uniforms, constants and helpers.
#ifndef EL_COMMON
#define EL_COMMON

// Dimensions (each world folder defines DIMENSION before including a program).
#define DIM_OVERWORLD 0
#define DIM_NETHER    1
#define DIM_END       2
#define DIM_GEARWARD  3
#define DIM_KILN      4
#define DIM_STORMWIRE 5
#define DIM_PRISM     6
#define DIM_DARK      7
#define DIM_AETHER    8   // The Aether: high, bright air over the clouds
#define DIM_TWILIGHT  9   // Twilight Forest: the dusk that never ends
#define DIM_OTHERSIDE 10  // Deeper Darker's Otherside: sculk under a stone sky
#define DIM_SPACE     11  // Cosmonautics' Moon and deep space: no air
#define DIM_ELSEWHERE 12  // any other world (pocket dimensions, AE2 spatial, Ars jars): overworld light, no rings
#ifndef DIMENSION
#define DIMENSION DIM_OVERWORLD
#endif
// World classes, so a new dimension joins one place instead of every #if.
#if DIMENSION == DIM_NETHER || DIMENSION == DIM_KILN
#define WORLD_HOT   // skyless, molten below
#elif DIMENSION == DIM_END || DIMENSION == DIM_DARK || DIMENSION == DIM_OTHERSIDE
#define WORLD_VOID  // skyless, near-black
#else
#define HAS_SKY
#define HAS_SUN
#endif
// The same classes at run time, for a world other than this folder's: a window's far side (Exile Portals, #1601).
bool worldHot(int dim) { return dim == DIM_NETHER || dim == DIM_KILN; }
bool worldVoid(int dim) { return dim == DIM_END || dim == DIM_DARK || dim == DIM_OTHERSIDE; }
bool worldHasSky(int dim) { return !worldHot(dim) && !worldVoid(dim); } // a world with a sky has a sun too

// Material ids from block.properties / entity.properties.
#define MAT_NONE      0
#define MAT_LEAVES    10001
#define MAT_PLANT     10002
#define MAT_PLANT_TALL 10003
#define MAT_WATER     10010
#define MAT_FLAME     10020
#define MAT_GLOW      10021
#define MAT_LAVA      10022
#define MAT_RESONANCE 10030
#define MAT_FOUNDRY   10031
#define MAT_GLASS     10040
#define MAT_GLOSSY    10050
#define MAT_POLISHED  10051
#define MAT_METAL     10052
#define MAT_WORN_METAL 10053

// Paint's Glow Coat (#1596): Exile Core adds MAT_PAINT_GLOW to a glow-coated block's own id (Iris's per-vertex block
// id, set in its Sodium mesher hook), so the block keeps its material and also glows. Terrain programs split the id with
// terrainMat() and paintGlowOf(); PAINT_GLOW_EMISSION is glowstone's strength (MAT_GLOW's 1.6) as a map emission.
#define MAT_PAINT_GLOW 20000
#define PAINT_GLOW_EMISSION (1.6 / 2.4)
int terrainMat(int id) { return id >= MAT_PAINT_GLOW ? id - MAT_PAINT_GLOW : id; }
float paintGlowOf(int id) { return id >= MAT_PAINT_GLOW ? 1.0 : 0.0; }

// colortex1: r material code (* 255), g sky light, b heat (surfaceHeat, read by the heat haze).
// colortex1 material codes (r channel * 255).
#define CODE_NONE   0.0
#define CODE_WATER  1.0
#define CODE_GLASS  2.0
#define CODE_CLOUD  3.0
#define CODE_HAND   4.0
// A window's far side (#1601): CODE_WINDOW + the DIM_* code of the world it shows, so composite fogs it by that world.
#define CODE_WINDOW 64.0

uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform mat4 shadowModelView;
uniform mat4 shadowModelViewInverse;
uniform mat4 shadowProjection;

uniform vec3 cameraPosition;
uniform vec3 sunPosition;
uniform vec3 moonPosition;
uniform vec3 shadowLightPosition;
uniform vec3 fogColor;
uniform vec3 skyColor;

uniform float frameTimeCounter;
uniform float rainStrength;
uniform float wetness;
uniform float viewWidth;
uniform float viewHeight;
uniform float near;
uniform float far;
uniform float nightVision;
uniform float blindness;
uniform float darknessFactor;
uniform float sunAngle;
// The globe's sky (Exile Core, docs/sky.md): its frame's axes and the celestial pole in world axes; zero off the globe.
uniform vec3 exileSkyX;
uniform vec3 exileSkyY;
uniform vec3 exileSkyZ;
uniform vec3 exileNorthPole;
uniform float exileStarsHome; // 1 once the Hollow Star has fallen and the stars are home (Exile Core), else 0
uniform vec2 exileMist; // ground mist round the camera: thickness 0..1, height of its top
// Where fog has to end so chunks load inside it (Exile Core's FogCover): blocks from the camera, measured level, set
// while nothing is drawn beyond the loaded chunks there (no Distant Horizons, or no far land made yet); else 0.
uniform float exileFogFar;
#ifdef DISTANT_HORIZONS
uniform vec2 exileActFog; // horizontal start and end in blocks, zero end leaves the horizon open
#endif
// Exile Portals (#1601) sets this on the terrain programs only while a window's far mesh draws: 1 + the DIM_* code of
// the world the window shows (from this pack's dimension.properties), else 0. Packs that don't declare it get the
// mod's unshaded fallback instead.
uniform int exileWindow;
uniform float screenBrightness;

uniform int worldTime;
uniform int isEyeInWater;
uniform int frameCounter;
uniform int heldBlockLightValue;
uniform int moonPhase;
uniform ivec2 eyeBrightnessSmooth;

// Where fog closes over the land: the vanilla render distance, or Distant Horizons' when it draws far land.
// Iris defines DISTANT_HORIZONS only while DH is loaded and the pack has dh_ programs.
#ifdef DISTANT_HORIZONS
uniform int dhRenderDistance;
float fogFar() { return max(far, float(dhRenderDistance)); }
#else
float fogFar() { return far; }
#endif

// Custom uniforms (shaders.properties). Smoothed 0..1 weights of the biome you stand in.
uniform float biomeSwamp;
uniform float biomeDry;
uniform float biomeCold;
uniform float biomeForest;
uniform float biomeJungle;
uniform float biomeMushroom;

const float PI = 3.14159265;
const float TAU = 6.28318531;

float saturate(float x) { return clamp(x, 0.0, 1.0); }
vec3 saturate(vec3 x) { return clamp(x, 0.0, 1.0); }
float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

// Inf or NaN, read from the bits: a fast-math compiler (Apple's GL runs on Metal) may fold isnan() and NaN compares away.
bool notFinite(float x) { return (floatBitsToUint(x) & 0x7F800000u) == 0x7F800000u; }
bool notFinite(vec3 v) { return notFinite(v.x) || notFinite(v.y) || notFinite(v.z); }
// A unit vector, or the fallback when v has no direction (zero, NaN or Inf). Mods hand the pack degenerate frames (a
// bone scaled flat, a model's broken tangent); normalised as they come, one NaN pixel spread through bloom's mips into
// a black block a coarse texel wide over the bosses (the boss trailer, 2026-12-03).
vec3 safeNormalize(vec3 v, vec3 fallback) {
    float d = dot(v, v);
    return (notFinite(d) || d < 1e-20) ? fallback : v * inversesqrt(d);
}
// Some unit direction at right angles to the unit vector n.
vec3 anyPerpendicular(vec3 n) { return normalize(cross(n, abs(n.y) < 0.99 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0))); }
// Colour that is a number: NaN and Inf become black and the rest stays inside half floats, so a bad pixel stays one
// pixel instead of poisoning every mip final blooms from.
vec3 finiteColor(vec3 c) { return notFinite(c) ? vec3(0.0) : min(c, vec3(60000.0)); }
vec3 toLinear(vec3 c) { return pow(c, vec3(2.2)); }
vec3 toGamma(vec3 c) { return pow(max(c, 0.0), vec3(1.0 / 2.2)); }
vec3 hex(int h) { return toLinear(vec3((h >> 16) & 255, (h >> 8) & 255, h & 255) / 255.0); }

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}
// Interleaved gradient noise (Jimenez 2014): neighbouring pixels get well-spread values, so few-tap filters
// rotated by it read as a smooth gradient rather than the clumpy grain white noise gives.
float ign(vec2 px) { return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715)))); }
float hash13(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}
float valueNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i), b = hash12(i + vec2(1, 0)), c = hash12(i + vec2(0, 1)), d = hash12(i + vec2(1, 1));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
float valueNoise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i), n100 = hash13(i + vec3(1, 0, 0)), n010 = hash13(i + vec3(0, 1, 0)), n110 = hash13(i + vec3(1, 1, 0));
    float n001 = hash13(i + vec3(0, 0, 1)), n101 = hash13(i + vec3(1, 0, 1)), n011 = hash13(i + vec3(0, 1, 1)), n111 = hash13(i + vec3(1, 1, 1));
    return mix(mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y), mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y), f.z);
}

vec3 projectAndDivide(mat4 m, vec3 p) { vec4 h = m * vec4(p, 1.0); return h.xyz / h.w; }
vec3 screenToView(vec3 screen) { return projectAndDivide(gbufferProjectionInverse, screen * 2.0 - 1.0); }
vec3 viewToWorld(vec3 view) { return mat3(gbufferModelViewInverse) * view; } // direction / camera-relative
float linearDepth(float d) { return (2.0 * near * far) / (far + near - (d * 2.0 - 1.0) * (far - near)); }

vec2 octEncode(vec3 n) {
    n /= abs(n.x) + abs(n.y) + abs(n.z);
    vec2 e = n.z >= 0.0 ? n.xy : (1.0 - abs(n.yx)) * vec2(n.x >= 0.0 ? 1.0 : -1.0, n.y >= 0.0 ? 1.0 : -1.0);
    return e * 0.5 + 0.5;
}
vec3 octDecode(vec2 e) {
    e = e * 2.0 - 1.0;
    vec3 n = vec3(e, 1.0 - abs(e.x) - abs(e.y));
    float t = max(-n.z, 0.0);
    n.xy += vec2(n.x >= 0.0 ? -t : t, n.y >= 0.0 ? -t : t);
    return normalize(n);
}

// How hot a surface reads for the heat haze (stored in colortex1.b): lava fully, flames and Foundry
// mortar a little, anything else only when it sits right against a light-15 source (lava, fire, glowstone).
float surfaceHeat(int m, float blockLight) {
    if (m == MAT_LAVA) return 1.0;
    float h = smoothstep(0.88, 0.97, blockLight) * 0.3;
    if (m == MAT_FLAME) h = max(h, 0.45);
    if (m == MAT_FOUNDRY) h = max(h, 0.3);
    return h;
}

// The Resonance breath: one slow cycle (about 11 s), shared by every Resonance glow so they pulse together.
float resonanceBreath() {
#ifdef RESONANCE_PULSE
    return 0.78 + 0.22 * sin(frameTimeCounter * (TAU / 11.0));
#else
    return 1.0;
#endif
}

#endif
