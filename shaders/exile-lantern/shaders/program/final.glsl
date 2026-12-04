// Exile Lantern: final. Bloom from mipmaps, exposure, the tone curve, and the pack's grade:
// parchment-warm highlights, umber shadows, blacks lifted to soot, a paper grain and a warm vignette.
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"

#ifdef VSH
out vec2 uv;
void main() {
    gl_Position = ftransform();
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
}
#endif

#ifdef FSH
/*
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA8;
const int colortex2Format = RGBA16;
const int colortex4Format = RGBA16F;
const bool colortex0Clear = true;
const bool colortex4Clear = true;
const vec4 colortex0ClearColor = vec4(0.0, 0.0, 0.0, 1.0);
const vec4 colortex1ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex2ClearColor = vec4(0.5, 0.5, 0.0, 0.0);
const vec4 colortex4ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const float ambientOcclusionLevel = 1.0;
const int noiseTextureResolution = 256;
*/
uniform sampler2D colortex0;
#ifdef BLOOM
const bool colortex0MipmapEnabled = true;
#endif
in vec2 uv;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec3 hable(vec3 x) {
    const float A = 0.22, B = 0.30, C = 0.10, D = 0.20, E = 0.01, F = 0.30;
    return ((x * (A * x + C * B) + D * E) / (x * (A * x + B) + D * F)) - E / F;
}
vec3 toneMap(vec3 x) {
    const float W = 7.0;
    return hable(x * 2.2) / hable(vec3(W));
}

vec3 sampleScene(vec2 p) {
#if DIMENSION == DIM_PRISM
    // The Prism Reach splits light at the edge of sight.
    vec2 o = (p - 0.5) * 0.004;
    return vec3(texture(colortex0, p + o).r, texture(colortex0, p).g, texture(colortex0, p - o).b);
#else
    return texture(colortex0, p).rgb;
#endif
}

void main() {
    vec3 c = sampleScene(uv);
    DayState ds = dayState();
    Place pl = currentPlace();

#ifdef BLOOM
    vec3 b = textureLod(colortex0, uv, 2.0).rgb * 0.30
           + textureLod(colortex0, uv, 3.0).rgb * 0.26
           + textureLod(colortex0, uv, 4.0).rgb * 0.20
           + textureLod(colortex0, uv, 5.0).rgb * 0.14
           + textureLod(colortex0, uv, 6.0).rgb * 0.10;
    c = mix(c, b, 0.045 * BLOOM_STRENGTH) + max(b - 0.9, 0.0) * 0.12 * BLOOM_STRENGTH;
#endif

    // Exposure follows the eye: caves and nights open up, noon stays put.
    float sky = float(eyeBrightnessSmooth.y) / 240.0;
    float lamp = float(eyeBrightnessSmooth.x) / 240.0;
    float exposure = mix(2.1, 1.0, sky);
    exposure = mix(exposure, exposure * 1.45, sky * ds.night * (1.0 - lamp * 0.5));
#if DIMENSION == DIM_NETHER || DIMENSION == DIM_KILN
    exposure = 1.25;
#elif DIMENSION == DIM_END || DIMENSION == DIM_DARK
    exposure = 1.5;
#endif
    c *= exposure * EXPOSURE;

    c = toneMap(c);
    c = toGamma(c);

    // ---- The grade ----
    float l = luma(c);
    vec3 tint = mix(pl.shadowTint, pl.lightTint, smoothstep(0.1, 0.8, l));
    tint = mix(vec3(1.0), tint, WARMTH);
    c *= tint;
    // The pack's one warm cast: parchment, strongest in the mid-tones.
    c *= mix(vec3(1.0), vec3(1.035, 1.0, 0.94), WARMTH * (1.0 - abs(l - 0.5) * 1.2));
    c = mix(vec3(luma(c)), c, SATURATION * pl.saturation);

#if DIMENSION == DIM_DARK
    // The Dark Realm's surfaces flicker and invert.
    float flick = step(0.93, valueNoise(vec2(frameTimeCounter * 3.0, 0.0))) * 0.6 + 0.08 * sin(frameTimeCounter * 0.7);
    c = mix(c, vec3(1.0) - c.gbr, saturate(flick) * 0.5);
#endif

    // Blacks rest on soot (#151417), never pure black.
    vec3 soot = vec3(0x15, 0x14, 0x17) / 255.0 * 0.7 * SOOT_FLOOR;
    c = soot + c * (1.0 - soot);

    // A warm vignette, like the edge of a page.
    vec2 q = uv - 0.5;
    float v = saturate(pow(length(q * vec2(1.0, 0.85)) * 1.35, 2.6)) * 0.32 * VIGNETTE;
    c = mix(c, c * vec3(0.86, 0.76, 0.64), v);

    // Paper grain: fixed to the screen like the page, faint in the highlights.
    vec2 px = gl_FragCoord.xy;
    float fibre = valueNoise(px * vec2(0.55, 0.18)) * 0.5 + valueNoise(px * 0.9) * 0.3 + hash12(px) * 0.2;
    c += (fibre - 0.5) * 0.028 * PARCHMENT_GRAIN * (1.0 - l * 0.7);

    // Dither to hide 8-bit banding in the sky.
    c += (hash12(px + float(frameCounter % 32)) - 0.5) / 255.0;

    outColor = vec4(saturate(c), 1.0);
}
#endif
