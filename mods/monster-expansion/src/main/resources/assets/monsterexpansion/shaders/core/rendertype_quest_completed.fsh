#version 150

uniform sampler2D Sampler0;

uniform vec4  ColorModulator;
uniform float GameTime;      // vanilla-populated: (gameTime % 24000 + partialTick) / 24000.0
uniform float EdgeProgress;  // 0 = fully hidden (wipe not started), 1 = fully revealed/held
uniform float Aspect;        // banner width / height, keeps the diagonal sweep angle consistent

in vec2 texCoord0;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

// Sum of plane waves travelling in different, non-aligned directions — same "chaotic
// water surface" building block used by rendertype_quest_ripple.fsh, kept here so every
// status banner shares the same calm, living-water distortion underneath its own reveal.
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

    // Aspect-corrected diagonal coordinate: 0 at the bottom-left corner, 1 at the
    // top-right corner, so the wipe front reads as a straight diagonal line regardless
    // of the banner's width/height.
    vec2  p    = texCoord0 * vec2(Aspect, 1.0);
    float diag = (p.x + p.y) / (Aspect + 1.0);

    const float feather = 0.12;

    // The wipe front travels from just off the bottom-left corner to just past the
    // top-right corner as EdgeProgress goes 0 -> 1 (fade-in), and retreats the same way
    // in reverse for the fade-out (QuestHudOverlay drives EdgeProgress back down to 0),
    // so closing mirrors opening exactly.
    float frontPos = mix(-feather, 1.0 + feather, EdgeProgress);

    // Reveal mask: opaque behind the wipe front, hidden ahead of it.
    float revealMask = 1.0 - smoothstep(frontPos - feather, frontPos + feather, diag);

    // Bright gold band riding the wipe front itself — the visible "shimmer" of the sweep.
    float sweepBand = 1.0 - smoothstep(0.0, feather, abs(diag - frontPos));

    // Slow, continuous holo-foil gleam that loops across the banner independent of the
    // reveal wipe, giving a "polished trophy card" shimmer during the hold.
    float loopPos = fract(time * 0.01);
    float shimmer = 1.0 - smoothstep(0.0, 0.15, abs(fract(diag - loopPos + 0.5) - 0.5));

    // Fine sparkle grain riding only the sweep band, not the whole banner.
    float grain = (hash(texCoord0 * 53.0 + time * 0.015) - 0.5) * sweepBand;

    // Always-on subtle water-surface ripple, present through fade-in, hold, and fade-out.
    float waterTime = time * 0.35;
    vec2  water = vec2(
        waterWave(p, waterTime),
        waterWave(p + vec2(5.2, 1.3), waterTime * 1.07 + 2.0)
    ) * 0.0035;

    vec4 color = texture(Sampler0, clamp(texCoord0 + water, 0.0, 1.0));
    color *= ColorModulator;

    vec3 gold = vec3(1.0, 0.82, 0.35);
    color.rgb += gold * (sweepBand * 0.9 + shimmer * 0.18 + grain * 0.4);

    // Warm rim glow along the banner border, fading in together with the reveal.
    float edgeDist = min(min(texCoord0.x, 1.0 - texCoord0.x), min(texCoord0.y, 1.0 - texCoord0.y));
    float rim = (1.0 - smoothstep(0.0, 0.06, edgeDist)) * revealMask;
    color.rgb += gold * rim * 0.3;

    color.a *= revealMask;

    if (color.a < 0.01) {
        discard;
    }
    fragColor = color;
}
