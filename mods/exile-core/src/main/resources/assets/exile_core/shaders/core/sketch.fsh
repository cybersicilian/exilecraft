#version 150

// A naturalist's pencil sketch of whatever was drawn into Sampler0 (SketchFrame): the outline and the creases come
// from edges in brightness and in coverage, the shading from cross-hatching laid in screen space by how dark the
// colour is, and a little grain so the line wavers like graphite. Under the pencil, a watercolour wash of the subject's
// own colours, as much as Wash says (0 a bare sketch, 1 fully painted): first a few pale, grey-leaning blotches, then
// more of the body, truer and deeper, with pigment pooled at the wash's ragged edges and grain where it settled.
// Only ink and paint are written; the page shows through.

uniform sampler2D Sampler0;
uniform vec2 TexelSize;   // one framebuffer pixel in UV
uniform float Spacing;    // hatch pitch in framebuffer pixels (scaled with the GUI)
uniform vec4 InkColor;
uniform float Wash;       // how much of the subject is painted, 0 to 1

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

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float blots(vec2 p) {
    return 0.6 * noise(p) + 0.4 * noise(p * 2.3 + 7.1);
}

// One family of parallel strokes: 1 on a stroke, 0 between, the strokes about a pixel and a half wide.
float strokes(vec2 p, vec2 dir, float offset) {
    float d = mod(dot(p, dir) + offset, Spacing);
    return 1.0 - smoothstep(0.6, 1.6, min(d, Spacing - d));
}

// The wash: the subject's colours softened over a ring of samples, so the paint is flatter than the model and runs a
// little past the pencil line. rgb is the pigment, a how much of it lies here.
vec4 wash(vec2 p) {
    vec2 r = TexelSize * Spacing * 0.9;
    vec3 sum = vec3(0.0);
    float weight = 0.0, soft = 0.0;
    for (int i = 0; i < 12; i++) {
        float t = float(i) * 0.5236;   // a twelfth of a turn
        float ring = i < 6 ? 1.0 : 2.0;
        vec4 c = texture(Sampler0, texCoord0 + r * ring * vec2(cos(t + ring), sin(t + ring)));
        sum += c.rgb * c.a;
        weight += c.a;
        soft += c.a;
    }
    vec4 here = texture(Sampler0, texCoord0);
    sum += here.rgb * here.a * 2.0;
    weight += here.a * 2.0;
    soft = (soft + here.a * 2.0) / 14.0;
    if (weight < 0.001) return vec4(0.0);
    vec3 colour = sum / weight;

    // where the paint has reached: low-frequency blotches that fill in as Wash rises, with ragged, bled edges
    float spread = Wash * 1.2;
    float reached = smoothstep(0.0, 0.18, spread - blots(p / (Spacing * 7.0)));
    float edge = soft + (blots(p / (Spacing * 1.6) + 3.7) - 0.5) * 0.45;
    float body = smoothstep(0.3, 0.55, edge) * reached;
    if (body < 0.01) return vec4(0.0);

    // early washes are pale and grey-leaning, later ones true to the creature and deeper
    float grey = dot(colour, vec3(0.299, 0.587, 0.114));
    colour = mix(vec3(grey), colour, 0.35 + 0.65 * Wash);
    colour = mix(colour, colour * colour * 1.1, 0.25 * Wash);   // pigment darkens where it is laid on thick
    float pooled = (1.0 - smoothstep(0.3, 0.55, edge)) * smoothstep(0.2, 0.32, edge);   // the dried rim of a wash
    float grain = 0.82 + 0.18 * hash(floor(p / max(1.0, Spacing / 3.0)) + 11.0);
    float a = body * (0.22 + 0.48 * Wash + 0.3 * pooled) * grain;
    return vec4(colour * (1.0 - 0.25 * pooled), clamp(a, 0.0, 0.85));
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
    hatch *= a * 0.55 * (1.0 - 0.45 * Wash);   // the paint carries the shading the hatching did

    float grain = 0.7 + 0.3 * hash(floor(p / max(1.0, Spacing / 4.0)));
    float ink = clamp(max(outline, creases * 0.8) + hatch, 0.0, 1.0) * grain * InkColor.a;

    vec4 paint = Wash > 0.001 ? wash(p) : vec4(0.0);
    float out_a = ink + paint.a * (1.0 - ink);   // pencil over paint
    if (out_a < 0.02) discard;
    fragColor = vec4((InkColor.rgb * ink + paint.rgb * paint.a * (1.0 - ink)) / out_a, out_a);
}
