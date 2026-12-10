/**
Credit - Scannable by Sangar: https://modrinth.com/mod/scannable | https://www.curseforge.com/minecraft/mc-mods/scannable
Code adapted from: https://github.com/MightyPirates/Scannable/blob/1.21.1/common/src/main/resources/assets/scannable/shaders/core/scan_effect.fsh
*/

#version 150

uniform mat4 InvViewProjMat;
uniform vec3 CamPos;
uniform vec3 Center;
uniform float Radius;

uniform sampler2D DepthTex;

in vec2 texCoord;
out vec4 fragColor;

const float width = 10;
const float sharpness = 10;
const vec4 outerColor   = vec4(0.0, 0.9, 1.0, 1.0);
const vec4 midColor     = vec4(0.0, 0.4, 0.8, 1.0);
const vec4 innerColor   = vec4(0.0, 0.1, 0.3, 1.0);
const vec4 scanlineColor= vec4(0.2, 1.0, 0.8, 1.0);

float scanlines() {
    float line = sin(gl_FragCoord.y * 1.5) * 0.5 + 0.5;
    return step(1.25, line);
}

vec3 worldpos(float depth) {
    vec4 clipSpacePosition = vec4(texCoord * 2.0 - 1.0, depth, 1.0);
    vec4 viewSpacePosition = InvViewProjMat * clipSpacePosition;
    viewSpacePosition /= viewSpacePosition.w;

    return CamPos + viewSpacePosition.xyz;
}

void main() {
    vec4 color = vec4(0, 0, 0, 0);

    float depth = texture(DepthTex, texCoord).r;
    vec3 fragWorldPos = worldpos(depth);
    float dist = distance(fragWorldPos, Center);

    if (dist < Radius && dist > Radius - width && depth < 1) {
        float diff = 1.0 - (Radius - dist) / width;
        vec4 edge = mix(midColor, outerColor, pow(diff, sharpness));
        color = mix(innerColor, edge, diff) + scanlines() * scanlineColor;
        color *= diff;
    }

    fragColor = color;
}
