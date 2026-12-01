#version 150

uniform sampler2D Sampler0;

uniform vec4  ColorModulator;
uniform float GameTime;      // vanilla-populated: (gameTime % 24000 + partialTick) / 24000.0
uniform float EdgeProgress;  // 0 = collapsed to center point, 1 = fully revealed/held
uniform float Aspect;        // banner width / height, keeps the reveal disk circular on screen

in vec2 texCoord0;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// Sum of plane waves travelling in different, non-aligned directions at different
// frequencies/speeds/phases — a standard "chaotic water surface" building block.
// Using dot(p, dir) instead of dist-from-center avoids any single point source, so
// this doesn't read as ripples radiating from a drip.
float waterWave(vec2 p, float t) {
    float w = 0.0;
    w += sin(dot(p, vec2( 0.80,  0.60)) * 14.0 - t * 0.9);
    w += sin(dot(p, vec2(-0.45,  0.90)) * 10.0 - t * 1.3 + 1.7);
    w += sin(dot(p, vec2( 0.30, -0.95)) * 18.0 - t * 0.6 + 3.1);
    w += sin(dot(p, vec2(-0.95, -0.30)) * 22.0 - t * 1.7 + 4.2);
    return w * 0.25;
}

void main() {
    float time = GameTime * 24000.0;

    vec2  centered = (texCoord0 - 0.5) * vec2(Aspect, 1.0);
    float dist     = length(centered);
    vec2  dir      = dist > 1e-5 ? centered / dist : vec2(0.0);

    // Always-on subtle water-surface ripple (present through fade-in, hold, and fade-out).
    // Two decorrelated wave fields drive the X and Y offsets independently so the
    // distortion flows across the banner like a real water surface, not a single
    // expanding ring.
    vec2  wp        = texCoord0 * vec2(Aspect, 1.0);
    float waterTime = time * 0.35;
    vec2  water     = vec2(
        waterWave(wp, waterTime),
        waterWave(wp + vec2(5.2, 1.3), waterTime * 1.07 + 2.0)
    ) * 0.0035;

    // Reveal radius grows from the center point out past the farthest corner as
    // EdgeProgress goes 0 -> 1 (fade-in), and shrinks back to the center for
    // EdgeProgress 1 -> 0 (fade-out) — QuestHudOverlay drives EdgeProgress symmetrically
    // so the exit is a literal mirror of the entry.
    const float feather      = 0.14;
    float       maxRadius    = length(vec2(Aspect, 1.0) * 0.5) + feather;
    float       revealRadius = EdgeProgress * maxRadius;

    // Band centered on the traveling reveal edge — drives both the shockwave UV
    // distortion and the heat-haze noise, so both radiate outward from the banner
    // center together with the reveal front instead of blanketing the whole banner.
    float ringBand = smoothstep(revealRadius - feather, revealRadius, dist)
                    * (1.0 - smoothstep(revealRadius, revealRadius + feather, dist));

    vec2 noiseUV = vec2(hash(texCoord0 * 37.0 + time * 0.02),
                         hash(texCoord0 * 41.0 - time * 0.017)) - 0.5;

    vec2 distortedUV = texCoord0
        + water
        + dir * (ringBand * 0.05)
        + noiseUV * ringBand * 0.05;

    vec4 color = texture(Sampler0, clamp(distortedUV, 0.0, 1.0));
    color *= ColorModulator;

    // Per-pixel reveal mask: opaque inside the current reveal radius, hidden (with a
    // feathered edge) outside it — this is what makes the fade itself read as a central
    // expanding/contracting disk instead of a flat whole-banner cross-fade.
    float revealMask = 1.0 - smoothstep(revealRadius, revealRadius + feather, dist);
    color.a *= revealMask;

    if (color.a < 0.01) {
        discard;
    }
    fragColor = color;
}
