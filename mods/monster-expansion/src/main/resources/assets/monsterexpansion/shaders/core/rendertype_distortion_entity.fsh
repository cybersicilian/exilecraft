#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4  ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4  FogColor;
uniform float GameTime;

in float vertexDistance;
in vec4  vertexColor;
in vec4  lightMapColor;
in vec4  overlayColor;
in vec2  texCoord0;
in vec4  normal;

out vec4 fragColor;

void main() {
    // GameTime = (gameTime % 24000 + partialTick) / 24000.0 in MC 1.20.1
    float time = GameTime * 24000.0;

    // Two-axis sine-wave distortion for a shimmering air / sound ripple look.
    // amplitude: visible warp on entity textures (~1.5% of UV range)
    // frequency: ~2.5 full wave cycles across UV [0,1]
    // speed: one wave cycle completes in ~6.3 s at 20 tps
    const float amplitude = 0.015;
    const float frequency = 2.5;
    const float speed     = 0.05;

    float waveX = sin(texCoord0.y * 6.28318 * frequency + time * speed          ) * amplitude;
    float waveY = cos(texCoord0.x * 6.28318 * frequency + time * speed + 1.5708 ) * amplitude * 0.6;
    vec2 distortedUV = texCoord0 + vec2(waveX, waveY);

    vec4 color = texture(Sampler0, distortedUV);
    if (color.a < 0.1) {
        discard;
    }
    color *= vertexColor * ColorModulator;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color *= lightMapColor;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
