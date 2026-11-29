// Exile Lantern: composite. Joins the opaque scene and the translucent layer: water depth colour,
// refraction and reflections, fog per place, heat haze, the sky for skyless worlds, and sunbeams.
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/stars.glsl"
#include "/lib/water.glsl"

#ifdef VSH
out vec2 uv;
void main() {
    gl_Position = ftransform();
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
}
#endif

#ifdef FSH
uniform sampler2D colortex0; // opaque scene, linear HDR
uniform sampler2D colortex1; // r code, g sky light
uniform sampler2D colortex2; // translucent normal (oct)
uniform sampler2D colortex4; // translucent layer, premultiplied
uniform sampler2D depthtex0; // with translucents
uniform sampler2D depthtex1; // opaque only
#ifdef DISTANT_HORIZONS
uniform sampler2D dhDepthTex0; // Distant Horizons far land and water
uniform sampler2D dhDepthTex1; // far land only
uniform mat4 dhProjectionInverse;
#endif

in vec2 uv;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec3 skyBehind(vec3 worldDir, DayState ds, Place pl) {
    vec3 c = skyGradient(worldDir, ds, pl);
#if DIMENSION == DIM_END || DIMENSION == DIM_DARK
  #ifdef STARFIELD
    c += starfield(worldDir, 1.0) * 0.8;
  #endif
  #ifdef HOLLOW_STAR
    float cover;
    c = hollowStar(worldDir, c, 1.0, cover);
  #endif
#endif
    return c;
}

#if WATER_STYLE == 2
vec3 traceReflection(vec3 viewPos, vec3 viewN, float dither, out float hit) {
    hit = 0.0;
    vec3 dir = reflect(normalize(viewPos), viewN);
    if (dir.z > 0.0 && viewPos.z > -2.0) return vec3(0.0); // toward the camera: nothing on screen to see
    float stepLen = 0.6;
    vec3 p = viewPos + dir * stepLen * (0.5 + dither);
    for (int i = 0; i < 20; i++) {
        vec3 s = projectAndDivide(gbufferProjection, p) * 0.5 + 0.5;
        if (any(lessThan(s.xy, vec2(0.0))) || any(greaterThan(s.xy, vec2(1.0)))) break;
        float sd = texture(depthtex1, s.xy).r;
        vec3 sv = screenToView(vec3(s.xy, sd));
        if (p.z < sv.z && sv.z - p.z < stepLen * 2.5 && sd < 1.0) {
            // refine
            vec3 a = p - dir * stepLen, b = p;
            for (int j = 0; j < 4; j++) {
                vec3 m = (a + b) * 0.5;
                vec3 ms = projectAndDivide(gbufferProjection, m) * 0.5 + 0.5;
                vec3 mv = screenToView(vec3(ms.xy, texture(depthtex1, ms.xy).r));
                if (m.z < mv.z) b = m; else a = m;
            }
            vec3 bs = projectAndDivide(gbufferProjection, b) * 0.5 + 0.5;
            vec2 edge = smoothstep(0.0, 0.08, bs.xy) * (1.0 - smoothstep(0.92, 1.0, bs.xy));
            hit = edge.x * edge.y;
            return texture(colortex0, bs.xy).rgb;
        }
        stepLen *= 1.32;
        p += dir * stepLen;
    }
    return vec3(0.0);
}
#endif

#ifdef LIGHT_SHAFTS
float sunbeams(vec2 coord, float dither, out vec2 sunUV) {
    vec4 clip = gbufferProjection * vec4(shadowLightPosition, 1.0);
    sunUV = vec2(-1.0);
    if (clip.w <= 0.0) return 0.0;
    sunUV = clip.xy / clip.w * 0.5 + 0.5;
    vec2 delta = (sunUV - coord) / float(LIGHT_SHAFT_SAMPLES);
    vec2 p = coord + delta * dither;
    float acc = 0.0;
    for (int i = 0; i < LIGHT_SHAFT_SAMPLES; i++) {
        vec2 q = clamp(p, 0.0, 1.0);
        acc += step(1.0, texture(depthtex0, q).r);
        p += delta;
    }
    acc /= float(LIGHT_SHAFT_SAMPLES);
    float radial = 1.0 - smoothstep(0.0, 0.75, length((sunUV - coord) * vec2(viewWidth / viewHeight, 1.0)));
    return acc * radial;
}
#endif

#ifdef HEAT_HAZE
// Heat haze: a fine shimmer over hot things, never a steady warp of the whole view.
// Where: the Nether, the Kiln and the Foundry's deep halls (or with your eyes in lava).
// What: pixels on or just above hot surfaces (colortex1.b, from surfaceHeat), plus a faint floor.
// When: in gusts. A slow noise on time and on world position lets it swell for a few seconds, then calm.
vec2 heatHaze(vec2 uv) {
  #if DIMENSION == DIM_NETHER || DIMENSION == DIM_KILN
    float region = 1.0;
  #else
    float region = foundryWeight();
  #endif
    float inLava = isEyeInWater == 2 ? 1.0 : 0.0;
    if (region + inLava <= 0.0) return uv;

    // Heat rises: gather from this pixel and a short column below it on screen.
    float heat = texture(colortex1, uv).b;
    const vec2 taps[5] = vec2[](vec2(0.0, -1.0), vec2(0.0, -2.0), vec2(-0.8, -1.5), vec2(0.8, -1.5), vec2(0.0, -3.2));
    for (int i = 0; i < 5; i++) {
        vec2 q = uv + taps[i] * vec2(0.012, 0.022);
        heat = max(heat, texture(colortex1, q).b * (1.0 - 0.15 * abs(taps[i].y)));
    }
    float weight = max(region * (0.08 + 0.92 * heat), inLava);
    if (weight < 0.02) return uv;

    float dh = texture(depthtex1, uv).r;
    vec3 view = screenToView(vec3(uv, dh));
    float dist = length(view);
    vec3 world = viewToWorld(view) + cameraPosition;

    // Gusts: half the timing is shared by the whole view, half drifts across the world, so calm stretches
    // come for everyone and a gust walks over a lava lake rather than switching on at once.
    float t = frameTimeCounter;
    float global = valueNoise(vec2(t * 0.06, 7.3));
    float local = valueNoise3(vec3(world.xz * 0.035, t * 0.11));
    float gust = smoothstep(0.52, 0.80, global * 0.55 + local * 0.45);
    gust = max(gust, inLava);
    if (gust <= 0.0) return uv;

    // Fine, rising ripples; small enough to read as shimmer. No warp on what is right in front of you.
    float near = smoothstep(2.0, 10.0, dist);
    float amt = HEAT_HAZE_STRENGTH * 0.0011 * weight * gust * near;
    vec2 w = vec2(valueNoise(uv * vec2(54.0, 30.0) - vec2(0.0, t * 0.9)),
                  valueNoise(uv * vec2(30.0, 54.0) - vec2(t * 0.35, t * 0.7))) - 0.5;
    return uv + w * amt * 2.0;
}
#endif

void main() {
    DayState ds = dayState();
    Place pl = currentPlace();
    vec2 coord = uv;
    float dither = hash12(gl_FragCoord.xy + float(frameCounter % 64) * 17.0);

#ifdef HEAT_HAZE
    coord = heatHaze(uv);
#endif

    float d0 = texture(depthtex0, coord).r;
    float d1 = texture(depthtex1, coord).r;
    vec4 data = texture(colortex1, coord);
    float code = floor(data.r * 255.0 + 0.5);
    float skyLight = data.g;
    vec4 layer = texture(colortex4, coord);

    vec3 view0 = screenToView(vec3(coord, d0));
    vec3 view1 = screenToView(vec3(coord, d1));
    // Something solid behind / in front: near-world depth, or Distant Horizons land where the near world is empty.
    bool solid0 = d0 < 1.0, solid1 = d1 < 1.0;
#ifdef DISTANT_HORIZONS
    if (!solid1) {
        float e1 = texture(dhDepthTex1, coord).r;
        if (e1 < 1.0) { solid1 = true; view1 = projectAndDivide(dhProjectionInverse, vec3(coord, e1) * 2.0 - 1.0); }
    }
    if (!solid0) {
        float e0 = texture(dhDepthTex0, coord).r;
        if (e0 < 1.0) { solid0 = true; view0 = projectAndDivide(dhProjectionInverse, vec3(coord, e0) * 2.0 - 1.0); }
        else if (solid1) view0 = view1;
    }
#endif
    vec3 dirWorld = normalize(viewToWorld(view0));
    float dist0 = length(view0);
    float dist1 = length(view1);

    bool isWater = code == CODE_WATER && d0 < d1;
    vec3 base;

    // ---- What lies behind the translucent layer ----
    if (isWater && isEyeInWater == 0) {
        vec3 n = octDecode(texture(colortex2, coord).xy);
        float depthIn = max(dist1 - dist0, 0.0);
        vec2 rcoord = coord + n.xy * 0.035 * saturate(depthIn / 6.0) / max(dist0 * 0.05, 1.0);
        float rd = texture(depthtex1, rcoord).r;
        if (rd < d0) rcoord = coord; // never pull in what is above the water
        base = texture(colortex0, rcoord).rgb;
        vec3 rview = screenToView(vec3(rcoord, texture(depthtex1, rcoord).r));
        float through = max(length(rview) - dist0, 0.0);
        if (texture(depthtex1, rcoord).r >= 1.0) through = 64.0;
        vec3 absorb = waterAbsorb(through);
        base = base * absorb + waterScatter(ds, pl, skyLight) * (1.0 - absorb);
    } else {
        base = texture(colortex0, coord).rgb;
    }

    // Skyless worlds: paint the sky where nothing was drawn.
#if DIMENSION == DIM_NETHER || DIMENSION == DIM_END || DIMENSION == DIM_KILN || DIMENSION == DIM_DARK
    if (!solid1) base = skyBehind(normalize(viewToWorld(view1)), ds, pl);
#endif

    // ---- Fog on the opaque scene ----
    bool skip = code == CODE_HAND || code == CODE_CLOUD;
    if (!skip && (solid1 || isEyeInWater != 0)) {
        float dist = solid1 ? dist1 : far * 1.5;
        vec3 wp = viewToWorld(view1) + cameraPosition;
        vec4 fog = fogFor(normalize(viewToWorld(view1)), dist, wp.y, ds, pl);
        base = mix(fog.rgb, base, fog.a);
    }
    if (code == CODE_CLOUD && isEyeInWater == 0) {
        // Clouds fade softly into the horizon rather than taking ground fog.
        vec3 hz = skyGradient(normalize(viewToWorld(view1)), ds, pl);
        base = mix(base, hz, smoothstep(0.0, 0.18, 0.18 - normalize(viewToWorld(view1)).y) * 0.6);
    }

    // ---- The translucent layer ----
    vec3 col = base;
    if (d0 < d1 || layer.a > 0.0) {
        vec4 fog0 = vec4(0.0, 0.0, 0.0, 1.0);
        if (solid0) fog0 = fogFor(dirWorld, dist0, (viewToWorld(view0) + cameraPosition).y, ds, pl);
        if (isWater) {
            vec3 viewN = octDecode(texture(colortex2, coord).xy);
            vec3 V = normalize(view0);
            if (isEyeInWater == 0) {
#if WATER_STYLE >= 1
                float F = fresnelSchlick(dot(-V, viewN), 0.02);
                vec3 rWorld = viewToWorld(reflect(V, viewN));
                rWorld.y = abs(rWorld.y);
                vec3 refl = skyGradient(normalize(rWorld), ds, pl) * smoothstep(0.3, 0.9, skyLight);
                refl += P_SOOT_MID * 0.05;
  #if WATER_STYLE == 2
                float hit;
                vec3 ssr = traceReflection(view0, viewN, dither, hit);
                refl = mix(refl, ssr, hit);
  #endif
                // The sun's glint on the water.
  #if defined HAS_SUN
                float spec = pow(saturate(dot(reflect(V, viewN), normalize(sunPosition))), 300.0);
                refl += sunlightColor(ds) * spec * 6.0 * smoothstep(0.8, 1.0, skyLight);
  #endif
                col = mix(base, refl, F);
#endif
            } else {
                // From below, the surface is a bright, shifting window.
                col = mix(base, waterScatter(ds, pl, skyLight) * 2.0, 0.25);
            }
            col = col * (1.0 - layer.a) + layer.rgb;
            col = mix(fog0.rgb, col, fog0.a);
        } else {
            vec3 lrgb = mix(fog0.rgb * layer.a, layer.rgb, fog0.a);
            col = base * (1.0 - layer.a) + lrgb;
        }
    }

    // ---- Sunbeams ----
#if defined LIGHT_SHAFTS && defined HAS_SUN
    if (isEyeInWater == 0) {
        vec2 sunUV;
        float beams = sunbeams(uv, dither, sunUV);
        float onSun = saturate(dot(normalize(view0), normalize(shadowLightPosition)));
        float strength = pl.shafts * (1.0 - rainStrength) * mix(0.18, 1.0, ds.day) * (0.35 + 0.65 * pow(onSun, 3.0));
        // Beams show only where the eye has open sky about it, or at a cave mouth.
        strength *= 0.4 + 0.6 * float(eyeBrightnessSmooth.y) / 240.0;
        col += sunlightColor(ds) * mix(vec3(1.0), pl.fogTint, 0.6) * beams * strength * 0.12;
    }
#endif

    outColor = vec4(col, 1.0);
}
#endif
