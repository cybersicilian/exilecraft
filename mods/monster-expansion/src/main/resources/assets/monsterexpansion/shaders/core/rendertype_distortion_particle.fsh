#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4  ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4  FogColor;
uniform float GameTime;

in float vertexDistance;
in vec2  texCoord0;
in vec4  vertexColor;

out vec4 fragColor;

void main() {
    float time = GameTime * 24000.0;

    // Amplitude capped at 0.002 atlas UV units — ~6% of a 16px sprite in a 512px atlas,
    // producing a visible shimmer without bleeding into neighbouring sprites.
    const float amplitude = 0.002;
    const float frequency = 4.0;
    const float speed     = 0.08;

    float waveX = sin(texCoord0.y * 6.28318 * frequency + time * speed          ) * amplitude;
    float waveY = cos(texCoord0.x * 6.28318 * frequency + time * speed + 1.5708 ) * amplitude;
    vec2 distortedUV = texCoord0 + vec2(waveX, waveY);

    vec4 color = texture(Sampler0, distortedUV) * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
