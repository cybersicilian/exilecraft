#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;

uniform vec4  ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4  FogColor;
uniform vec2  ScreenSize;

in float vertexDistance;
in vec4  vertexColor;
in vec4  lightMapColor;
in vec4  overlayColor;
in vec2  texCoord0;

out vec4 fragColor;

void main() {
    vec4 distortMap = texture(Sampler0, texCoord0);
    if (distortMap.a < 0.05) discard;

    float luma     = dot(distortMap.rgb, vec3(0.299, 0.587, 0.114));
    float strength = luma * distortMap.a * 0.10;

    vec2 screenUV     = gl_FragCoord.xy / ScreenSize;
    vec2 uvFromCenter = screenUV - vec2(0.5);
    vec4 sceneColor   = texture(Sampler3, screenUV + uvFromCenter * strength);

    vec4 result = linear_fog(sceneColor, vertexDistance, FogStart, FogEnd, FogColor);
    fragColor = vec4(result.rgb, distortMap.a * vertexColor.a * ColorModulator.a);
}
