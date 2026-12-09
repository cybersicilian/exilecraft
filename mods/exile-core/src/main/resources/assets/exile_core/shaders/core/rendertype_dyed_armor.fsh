#version 150

// A dyed piece (Exile Core wearable dyes, docs/dyes.md "Drawing"). The piece's own texture gives the shape and shading:
// its luminance is mapped through the dye's program and palette. Patterns are worked in the texture's own pixels, so
// they stay pixel art. Program numbers are DyeProgram's ordinals (docs/progression/dyes.json "programs" order).

#moj_import <fog.glsl>

#define TINT 0
#define BRIGHT 1
#define DEEP 2
#define AGED 3
#define LUSTRE 4
#define BLEND 5
#define GLOW 6
#define FLOW 7
#define EMBER 8
#define STARS 9
#define PHASE 10
#define SHADE 11
#define INVERT 12
#define OOZE 13
#define DRIFT 14
#define FROST 15
#define SHEEN 16
#define STATUS 17

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;

uniform int Program;
uniform float Palette[24];
uniform int PaletteSize;
uniform float Speed;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightColor;
in vec4 overlayColor;
in vec2 texCoord0;
in vec3 normal;
in vec3 viewDir;

out vec4 fragColor;

vec3 pal(int i) {
    int k = clamp(i, 0, PaletteSize - 1) * 3;
    return vec3(Palette[k], Palette[k + 1], Palette[k + 2]);
}

// 0..1 across the palette, end to end.
vec3 ramp(float x) {
    if (PaletteSize <= 1) return pal(0);
    float f = clamp(x, 0.0, 1.0) * float(PaletteSize - 1);
    int i = min(int(f), PaletteSize - 2);
    return mix(pal(i), pal(i + 1), f - float(i));
}

// Around the palette and back to its first colour, for colours that keep flowing.
vec3 cycle(float x) {
    float f = fract(x) * float(PaletteSize);
    int i = int(f);
    int j = i + 1 >= PaletteSize ? 0 : i + 1;
    return mix(pal(i), pal(j), smoothstep(0.0, 1.0, f - float(i)));
}

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

vec3 saturated(vec3 c, float s) { return clamp(mix(vec3(luma(c)), c, s), 0.0, 1.0); }

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    float alpha = tex.a * vertexColor.a;
    if (alpha < 0.1) {
        discard;
    }
    vec2 px = floor(texCoord0 * vec2(textureSize(Sampler0, 0)));   // the texture's own pixel
    float t = GameTime * 1200.0 * Speed;                             // seconds (GameTime wraps every 20 minutes)
    float l = luma(tex.rgb * vertexColor.rgb);
    float shade = 0.25 + 0.95 * l;
    float facing = abs(dot(normalize(normal), normalize(viewDir)));
    float rim = 1.0 - facing;
    float lit = 0.0;   // 1 for the programs that make their own light (a float, not a bool: Veil rewrites the light line)
    vec3 col;

    if (Program == TINT || Program == BLEND || Program == STATUS) {
        // the colour came per vertex (a plain dye, a blend's height, a status reading); shading from the texture
        col = vertexColor.rgb * (0.25 + 0.95 * luma(tex.rgb));
    } else if (Program == BRIGHT) {
        col = saturated(mix(pal(0), vec3(1.0), 0.2), 1.35) * (0.45 + 0.75 * l);
    } else if (Program == DEEP) {
        col = pal(0) * 0.7 * (0.1 + 1.05 * l * l);
    } else if (Program == AGED) {
        vec3 c = mix(pal(0), vec3(0.47, 0.36, 0.24), 0.35);
        col = mix(c, vec3(luma(c)), 0.25) * vec3(1.0, 0.94, 0.82) * shade;
    } else if (Program == LUSTRE) {
        vec3 c = pal(0) * shade;
        vec3 pearl = 0.5 + 0.5 * cos(6.2832 * (facing * 1.3 + vec3(0.0, 0.33, 0.67)));
        col = mix(c, c * 0.6 + pearl * 0.55, pow(rim, 1.5) * 0.7) + pow(facing, 12.0) * 0.25;
    } else if (Program == GLOW) {
        lit = 1.0;
        col = ramp(l) * (0.55 + 0.65 * l) * (0.82 + 0.18 * sin(t * 1.6));
    } else if (Program == FLOW) {
        float x = (px.x + px.y * 0.6) / 24.0 - t * 0.12 + 0.15 * sin(px.y / 5.0 + t);
        col = cycle(x) * shade;
    } else if (Program == EMBER) {
        lit = 1.0;
        float n = noise(vec2(px.x * 0.35, px.y * 0.35 + t * 1.6)) * 0.65 + noise(vec2(px.x * 0.8 + 7.0, px.y * 0.8 + t * 2.7)) * 0.35;
        float heat = clamp(n * (0.55 + 0.6 * l), 0.0, 1.0);
        col = ramp(heat) * (0.6 + 0.8 * heat);
    } else if (Program == STARS) {
        lit = 1.0;
        float h = hash(floor(px + vec2(t * 0.8, t * 0.3)));
        float star = step(0.94, h) * (0.55 + 0.45 * sin(t * 3.0 + h * 40.0));
        col = mix(pal(0) * (0.6 + 0.6 * l), pal(1), star);
    } else if (Program == PHASE) {
        col = pal(0) * (0.5 + 0.7 * l);
        float flicker = 0.75 + 0.25 * sin(t * 6.0 + px.y * 0.7) * sin(t * 2.3);
        alpha *= clamp((0.25 + 0.6 * rim) * flicker, 0.12, 0.9);
    } else if (Program == SHADE) {
        col = pal(0) * (0.3 + 0.7 * l) + pal(1) * pow(rim, 3.0) * 0.9;
    } else if (Program == INVERT) {
        col = (vec3(1.0) - tex.rgb * vertexColor.rgb) * mix(vec3(1.0), pal(0), 0.6);
    } else if (Program == OOZE) {
        float blob = smoothstep(0.55, 0.62, noise(px * 0.18 + vec2(t * 0.15, t * 0.35)));
        col = mix(pal(0) * shade, pal(1) * (0.6 + 0.6 * l), blob) + blob * pow(facing, 6.0) * 0.15;
    } else if (Program == DRIFT) {
        float fall = 1.5 + 2.0 * hash(vec2(px.x, 3.0));
        float grain = step(0.86, hash(vec2(px.x, floor(px.y - t * fall))));
        col = mix(pal(0) * shade, pal(1) * (0.7 + 0.5 * l), grain);
    } else if (Program == FROST) {
        float h = hash(px);
        float glint = step(0.93, h) * pow(max(0.0, sin(facing * 18.0 + h * 50.0 + t * 0.5)), 12.0);
        col = mix(pal(0), vec3(0.85, 0.95, 1.0), 0.15) * shade + pal(1) * glint * 1.2;
    } else if (Program == SHEEN) {
        col = ramp(facing * 1.15 - 0.05 + (l - 0.5) * 0.4) * (0.35 + 0.9 * l) + pal(PaletteSize - 1) * pow(facing, 16.0) * 0.4;
    } else {
        col = tex.rgb * vertexColor.rgb;
    }

    // vanilla's order and one plain light line, so Veil's dynamic-buffer pass can parse it (#2958)
    vec4 color = vec4(clamp(col, 0.0, 1.0), alpha);
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color.rgb *= mix(lightColor.rgb, vec3(1.0), lit);
    color *= ColorModulator;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
