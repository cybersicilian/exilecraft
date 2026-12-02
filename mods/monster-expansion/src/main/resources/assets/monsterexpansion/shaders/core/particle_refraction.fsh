#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4  ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4  FogColor;
uniform vec2  ScreenSize;

in float vertexDistance;
in vec2  texCoord0;
in vec4  vertexColor;

out vec4 fragColor;

void main() {
    vec4 distortMap = texture(Sampler0, texCoord0);
    if (distortMap.a < 0.05) discard;

    float luma     = dot(distortMap.rgb, vec3(0.299, 0.587, 0.114));
    float strength = luma * distortMap.a * 0.08;

    vec2 screenUV     = gl_FragCoord.xy / ScreenSize;
    vec2 uvFromCenter = screenUV - vec2(0.5);
    vec4 sceneColor   = texture(Sampler1, screenUV + uvFromCenter * strength);

    // Darken the background slightly and add a cool-blue glass cast so the
    // sphere reads against uniform sky, not just against textured blocks.
    vec3 glassRgb = sceneColor.rgb * 0.99;
    glassRgb = mix(glassRgb, vec3(0.72, 0.88, 1.0), 0.02);

    vec4 result = linear_fog(vec4(glassRgb, sceneColor.a), vertexDistance, FogStart, FogEnd, FogColor);
    fragColor   = vec4(result.rgb, distortMap.a * vertexColor.a * ColorModulator.a);
}
