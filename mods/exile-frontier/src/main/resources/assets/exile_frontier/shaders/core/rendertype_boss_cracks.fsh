#version 150

#moj_import <fog.glsl>

// A parted mob's damage (Exile Frontier's BossCracks). The damage map's alpha is how early a texel shows (254 at the
// first blow, 1 at the last, 0 never) and the vertex alpha is the bone's threshold (1 - its damage), so a texel shows
// once the damage reaches it, as vanilla's dragon dissolve tests. The texels nearest the threshold are the damage's
// growing edge and glint, blood red where the texel is wet (a wound); flags ride in each colour's lowest bit: blue's
// glows (a molten fissure), green's is wet, red's never glints (the dark fringe). The rest take the world's light.
// Vanilla's entity shading, hurt flash and fog otherwise, as rendertype_entity_cutout_no_cull.

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 crack = texture(Sampler0, texCoord0);
    if (crack.a <= 0.0 || crack.a < vertexColor.a) {
        discard;
    }
    float glow = mod(floor(crack.b * 255.0 + 0.5), 2.0);
    float wet = mod(floor(crack.g * 255.0 + 0.5), 2.0);
    float quiet = mod(floor(crack.r * 255.0 + 0.5), 2.0);
    float tip = (1.0 - quiet) * (1.0 - clamp((crack.a - vertexColor.a) * 255.0 / 16.0, 0.0, 1.0));
    vec3 glint = mix(vec3(1.0, 0.96, 0.86), vec3(0.95, 0.16, 0.12), wet);
    vec4 color = vec4(mix(crack.rgb, glint, tip * 0.6), 1.0);
    color.rgb *= mix(vertexColor.rgb, vec3(1.0), glow) * ColorModulator.rgb;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    color.rgb *= mix(lightMapColor.rgb, vec3(1.0), glow);
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
