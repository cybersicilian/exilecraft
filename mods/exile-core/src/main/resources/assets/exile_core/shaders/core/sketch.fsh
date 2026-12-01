#version 150

// A naturalist's pencil sketch of whatever was drawn into Sampler0 (SketchFrame): the outline and the creases come
// from edges in brightness and in coverage, the shading from cross-hatching laid in screen space by how dark the
// colour is, and a little grain so the line wavers like graphite. Only ink is written; the page shows through.

uniform sampler2D Sampler0;
uniform vec2 TexelSize;   // one framebuffer pixel in UV
uniform float Spacing;    // hatch pitch in framebuffer pixels (scaled with the GUI)
uniform vec4 InkColor;

in vec2 texCoord0;

out vec4 fragColor;

// Brightness with the empty background read as white paper, so nothing outside the subject is shaded.
float tone(vec2 uv) {
    vec4 c = texture(Sampler0, uv);
    return mix(1.0, dot(c.rgb, vec3(0.299, 0.587, 0.114)), c.a);
}

float cover(vec2 uv) {
    return texture(Sampler0, uv).a;
}

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// One family of parallel strokes: 1 on a stroke, 0 between, the strokes about a pixel and a half wide.
float strokes(vec2 p, vec2 dir, float offset) {
    float d = mod(dot(p, dir) + offset, Spacing);
    return 1.0 - smoothstep(0.6, 1.6, min(d, Spacing - d));
}

void main() {
    vec2 o = TexelSize * max(1.0, Spacing / 6.0);
    float tl = tone(texCoord0 + o * vec2(-1.0,  1.0)), t = tone(texCoord0 + o * vec2(0.0,  1.0)), tr = tone(texCoord0 + o * vec2(1.0,  1.0));
    float l  = tone(texCoord0 + o * vec2(-1.0,  0.0)),                                       r  = tone(texCoord0 + o * vec2(1.0,  0.0));
    float bl = tone(texCoord0 + o * vec2(-1.0, -1.0)), b = tone(texCoord0 + o * vec2(0.0, -1.0)), br = tone(texCoord0 + o * vec2(1.0, -1.0));
    float gx = (tr + 2.0 * r + br) - (tl + 2.0 * l + bl);
    float gy = (tl + 2.0 * t + tr) - (bl + 2.0 * b + br);
    float creases = smoothstep(0.12, 0.45, length(vec2(gx, gy)));

    float a = cover(texCoord0);
    float edgeA = abs(cover(texCoord0 + o * vec2(1.0, 0.0)) - cover(texCoord0 - o * vec2(1.0, 0.0)))
                + abs(cover(texCoord0 + o * vec2(0.0, 1.0)) - cover(texCoord0 - o * vec2(0.0, 1.0)));
    float outline = smoothstep(0.2, 0.8, edgeA);

    vec2 p = gl_FragCoord.xy;
    float shade = 1.0 - tone(texCoord0);
    float hatch = strokes(p, vec2(0.7071, 0.7071), 0.0) * smoothstep(0.30, 0.42, shade)
                + strokes(p, vec2(0.7071, -0.7071), 0.0) * smoothstep(0.50, 0.62, shade) * 0.9
                + strokes(p, vec2(1.0, 0.0), Spacing * 0.5) * smoothstep(0.70, 0.80, shade) * 0.8;
    hatch *= a * 0.55;

    float grain = 0.7 + 0.3 * hash(floor(p / max(1.0, Spacing / 4.0)));
    float ink = clamp(max(outline, creases * 0.8) + hatch, 0.0, 1.0) * grain;
    if (ink < 0.02) discard;
    fragColor = vec4(InkColor.rgb, InkColor.a * ink);
}
