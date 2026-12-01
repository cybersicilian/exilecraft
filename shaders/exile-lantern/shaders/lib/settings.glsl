// Exile Lantern: options. Iris reads every "#define X v // [..]" line as a menu option.
// Quality tiers (Candle, Lantern, Hearth, Starglass) are profiles in shaders.properties.

// ---- Shadows ----
#define SHADOWS                     // Sun and moon shadows. Off in Candle.
#define SHADOW_FILTER 1             // [0 1 2 3] 0 hard, 1 4 taps, 2 8 taps, 3 16 taps
//#define COLORED_SHADOWS           // Stained glass and leaves tint sunlight. Hearth and up.
const int shadowMapResolution = 2048;   // [1024 1536 2048 3072 4096]
const float shadowDistance = 96.0;      // [48.0 64.0 96.0 128.0 160.0 192.0]
const float shadowDistanceRenderMul = 1.0;
const float sunPathRotation = -22.0;    // [-40.0 -30.0 -22.0 -15.0 0.0 15.0 22.0 30.0 40.0]
const bool shadowHardwareFiltering = true;
#define SHADOW_DISTORT 0.86

// ---- Materials ----
#define PBR_MODE 2                  // [0 1 2] 0 off, 1 resource-pack maps only, 2 maps plus a generated fallback
#define NORMAL_STRENGTH 1.0         // [0.25 0.5 0.75 1.0 1.25 1.5 2.0]
#define SPECULAR                    // Sun glints and sky reflections on polished stone, tiles, metal and wet ground.
#define POM                         // Parallax depth: bricks, cobbles and tiles get real relief.
#define POM_SAMPLES 12              // [8 12 16 24 32]
#define POM_DEPTH 0.20              // [0.10 0.15 0.20 0.25 0.30 0.40 0.50]
//#define GENERATED_DEPTH           // Parallax on textures without a height map, made from the texture itself. Hearth and up.
#define POM_DISTANCE 24.0           // [12.0 16.0 24.0 32.0 48.0]

// ---- World ----
#define WAVING_PLANTS               // Leaves, grass and crops move in the wind.
#define WATER_STYLE 1               // [0 1 2] 0 flat, 1 sky reflections, 2 screen-space reflections
#define WATER_WAVES 1.0             // [0.0 0.5 1.0 1.5 2.0]
//#define LIGHT_SHAFTS              // Sunbeams through redwood canopies and cave mouths. Hearth and up.
#define LIGHT_SHAFT_SAMPLES 16      // [8 12 16 24 32]
#define HEAT_HAZE                   // Air shimmers over lava and in the Nether.
#define HEAT_HAZE_STRENGTH 1.0      // [0.25 0.5 0.75 1.0 1.5 2.0] How far hot air bends the view when a gust of heat comes through.
#define LAMP_FLICKER                // Torches, lanterns and campfires breathe.

// ---- Sky ----
#define STARFIELD                   // The broken starfield, with gaps where stars fell.
#define HOLLOW_STAR                 // The star that never fell, always overhead.
#define STAR_DENSITY 1.0            // [0.5 0.75 1.0 1.25 1.5]
#define CLOUD_WARMTH 1.0            // [0.0 0.5 1.0]

// ---- Places ----
#define RING_GRADING                // Each ring round the Foundry has its own air and colour.
#define RESONANCE_PULSE             // Resonance glows breathe slowly (cryopods, seals, gates).
#define FOUNDRY_HEAT                // Foundry stone keeps a banked heat in its mortar.
#define FOG_DENSITY 1.0             // [0.25 0.5 0.75 1.0 1.25 1.5 2.0]

// ---- Lens and grade ----
#define BLOOM                       // Soft bloom from mipmaps (cheap). Off in Candle.
#define BLOOM_STRENGTH 1.0          // [0.25 0.5 0.75 1.0 1.5 2.0]
#define EXPOSURE 1.0                // [0.6 0.7 0.8 0.9 1.0 1.1 1.2 1.4 1.6]
#define SATURATION 1.0              // [0.6 0.7 0.8 0.9 1.0 1.1 1.2 1.3]
#define WARMTH 1.0                  // [0.0 0.25 0.5 0.75 1.0 1.25 1.5]
#define SOOT_FLOOR 1.0              // [0.0 0.5 1.0] Blacks lift to soot; the pack never uses pure black.
#define VIGNETTE 1.0                // [0.0 0.5 1.0 1.5]
#define PARCHMENT_GRAIN 1.0         // [0.0 0.5 1.0 2.0]
#define SHARPEN 2                   // [0 1 2 3] Crisper far textures and fog-softened land. 0 off, 3 strongest.

