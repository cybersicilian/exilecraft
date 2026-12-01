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

// Exposure follows the eye: caves and nights open up, noon stays put.
float eyeExposure(DayState ds) {
#if defined WORLD_HOT
    float exposure = 1.25;
#elif defined WORLD_VOID
    float exposure = 1.5;
#else
    float sky = float(eyeBrightnessSmooth.y) / 240.0;
    float lamp = float(eyeBrightnessSmooth.x) / 240.0;
    float exposure = mix(2.1, 1.0, sky);
    exposure = mix(exposure, exposure * 1.45, sky * ds.night * (1.0 - lamp * 0.5));
#endif
    return exposure * EXPOSURE;
}

#ifdef BLOOM
// A coarse mip read through four bilinear taps half a texel apart: a tent filter, so the widest bloom
// rings stay round and steady instead of showing the mip's blocks swimming as the view turns.
vec3 mipTent(vec2 p, float lod) {
    vec2 h = 0.5 * exp2(lod) / vec2(viewWidth, viewHeight);
    return 0.25 * (textureLod(colortex0, p + vec2(-h.x, -h.y), lod).rgb + textureLod(colortex0, p + vec2(h.x, -h.y), lod).rgb
                 + textureLod(colortex0, p + vec2(-h.x, h.y), lod).rgb + textureLod(colortex0, p + vec2(h.x, h.y), lod).rgb);
}
#endif

#if SHARPEN > 0
// Contrast-adaptive sharpening (after AMD's CAS), worked on the developed image so it sees what you see.
// It lifts soft detail (mipped textures past a few chunks, fog-softened land) and backs off on edges that
// are already hard, so block outlines never ring. Returns the change to add to the centre pixel.
vec3 sharpenDelta(vec3 centre, float exposure) {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec3 n = toneMap(texelFetch(colortex0, p + ivec2(0, 1), 0).rgb * exposure);
    vec3 s = toneMap(texelFetch(colortex0, p - ivec2(0, 1), 0).rgb * exposure);
    vec3 e = toneMap(texelFetch(colortex0, p + ivec2(1, 0), 0).rgb * exposure);
    vec3 w = toneMap(texelFetch(colortex0, p - ivec2(1, 0), 0).rgb * exposure);
    vec3 mn = min(centre, min(min(n, s), min(e, w)));
    vec3 mx = max(centre, max(max(n, s), max(e, w)));
    vec3 amp = sqrt(saturate(min(mn, 1.0 - mx) / max(mx, 1e-4)));
    vec3 wt = -amp / mix(8.0, 5.0, float(SHARPEN) / 3.0);
    vec3 sharp = (centre + (n + s + e + w) * wt) / (1.0 + 4.0 * wt);
    return sharp - centre;
}
#endif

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
    float exposure = eyeExposure(ds);

#ifdef BLOOM
    vec3 b = textureLod(colortex0, uv, 2.0).rgb * 0.30
           + textureLod(colortex0, uv, 3.0).rgb * 0.26
           + textureLod(colortex0, uv, 4.0).rgb * 0.20
           + mipTent(uv, 5.0) * 0.14
           + mipTent(uv, 6.0) * 0.10;
    // Bloom is for light: a faint veil (it used to be 4.5%, which greyed the whole view) and a glow from
    // what is brighter than paper white, eased in so lamps don't snap a halo on.
    float bl = luma(b);
    c = mix(c, b, 0.018 * BLOOM_STRENGTH) + b * (smoothstep(0.7, 1.6, bl) * 0.08 * BLOOM_STRENGTH);
#endif

    c = toneMap(c * exposure);
#if SHARPEN > 0
    c = max(c + sharpenDelta(toneMap(texelFetch(colortex0, ivec2(gl_FragCoord.xy), 0).rgb * exposure), exposure), 0.0);
#endif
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

    // Paper grain: fixed to the screen like the page, faint in the highlights. Fibres only; the per-pixel
    // speckle it once had read as dirt on the lens, and the dither below already breaks up banding.
    vec2 px = gl_FragCoord.xy;
    float fibre = valueNoise(px * vec2(0.55, 0.18)) * 0.6 + valueNoise(px * 0.9) * 0.4;
    c += (fibre - 0.5) * 0.016 * PARCHMENT_GRAIN * (1.0 - l * 0.7);

    // Dither to hide 8-bit banding in the sky.
    c += (hash12(px + float(frameCounter % 32)) - 0.5) / 255.0;

    outColor = vec4(saturate(c), 1.0);
}
#endif
