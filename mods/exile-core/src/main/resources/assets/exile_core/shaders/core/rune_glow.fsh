#version 150
uniform sampler2D Sampler0;
uniform float GameTime;
uniform float FogStart;
uniform float FogEnd;
in vec2 uv;
in float energy;
in float distanceToEye;
out vec4 fragColor;

// Stock sigils have a dark ground (peak 40/255) and ink starting at 130/255.
// Remove that ground before filtering so even the halo leaves the floor intact.
vec3 ink(vec2 p) {
    vec3 c = texture(Sampler0, p).rgb;
    return c * smoothstep(0.18, 0.48, max(c.r, max(c.g, c.b)));
}

void main() {
    vec2 d = 1.0 / vec2(textureSize(Sampler0, 0));
    vec3 stroke = ink(uv);
    vec3 halo = vec3(0.0);
    for (int i = 0; i < 4; i++) {
        vec2 axis = vec2(i == 0 ? 1 : i == 1 ? -1 : 0, i == 2 ? 1 : i == 3 ? -1 : 0);
        vec2 crossAxis = vec2(-axis.y, axis.x);
        halo += 0.115 * ink(uv + d * axis);
        halo += 0.080 * ink(uv + d * (axis * 1.6 + crossAxis * 1.6));
        halo += 0.055 * ink(uv + d * (axis * 3.2 - crossAxis * 1.2));
    }

    // A four-second breath, with a glint travelling around the outer script.
    float t = 1884.955592 * GameTime;
    vec2 q = uv - 0.5;
    float radius = length(q);
    float sweep = max(0.0, dot(q, vec2(cos(t), sin(t))) / max(radius, 0.001));
    float glint = pow(sweep, 12.0) * smoothstep(0.18, 0.30, radius);
    // The server sets Active independently on the one step actually being executed.
    float power = smoothstep(0.36, 0.70, energy);
    float flare = smoothstep(0.80, 0.99, energy);
    float breath = 0.85 + 0.15 * sin(t - radius * 9.0);
    float fade = 1.0 - smoothstep(FogStart, max(FogStart + 0.01, FogEnd), distanceToEye);
    vec3 glow = stroke * (0.46 + power * (0.31 + 0.12 * glint))
              + halo * (0.09 + power * (0.27 + 0.16 * glint) * breath);
    vec3 fire = mix(stroke, vec3(1.0, 0.79, 0.32) * max(stroke.r, max(stroke.g, stroke.b)), 0.48);
    glow += flare * (1.12 * fire + 1.62 * halo);
    fragColor = vec4(glow, fade * (0.63 + 0.37 * energy));
}
