#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform sampler2D SphereDataSampler;

uniform vec2 InSize;
uniform float EffectTime;
uniform int SphereCount;

in vec2 texCoord;

out vec4 fragColor;

// Matches DistortionFieldHandler.MAX_SOURCES - the data texture is this many texels wide.
const int MAX_SPHERES = 64;

vec2 sphereOffset(vec2 uv, vec4 sphere, float aspect) {
    if (sphere.z <= 0.0) return vec2(0.0);

    vec2 toPixel = (uv - sphere.xy) * vec2(aspect, 1.0);
    float dist = length(toPixel);
    float falloff = clamp(1.0 - dist / sphere.z, 0.0, 1.0);
    if (falloff <= 0.0) return vec2(0.0);

    vec2 dir = dist > 0.0001 ? toPixel / dist : vec2(0.0);

    float wave = sin(dist * 28.0 - EffectTime * 10.0);
    // Sharpened sine: stays near zero except close to each peak/trough, producing distinct
    // travelling rings (like an actual sound/water ripple) instead of one smooth, continuous
    // radial pull across the whole disc, which read as gravitational lensing rather than a ripple.
    float ring = pow(abs(wave), 4.0) * sign(wave);

    float warp = falloff * sphere.w * 0.3 * ring;
    return dir * (warp / vec2(aspect, 1.0));
}

void main() {
    vec2 uv = texCoord;
    float aspect = InSize.x / InSize.y;
    float sceneDepth = texture(DepthSampler, uv).r;

    vec2 offset = vec2(0.0);
    for (int i = 0; i < MAX_SPHERES; i++) {
        if (i >= SphereCount) break;
        vec4 sphere = texelFetch(SphereDataSampler, ivec2(i, 0), 0);
        float sourceDepth = texelFetch(SphereDataSampler, ivec2(i, 1), 0).r;
        // Empirically the opposite of textbook reverse-Z here: a LOWER depth value is closer to the
        // camera in this buffer. If something already drawn at this pixel is closer than the
        // source, the source is behind it - don't bend it, or the ripple would visibly warp
        // geometry standing between the camera and the sound mine.
        if (sceneDepth < sourceDepth - 0.0005) continue;
        offset += sphereOffset(uv, sphere, aspect);
    }

    // Alpha is forced to 1 regardless of the source scene's alpha: under a shader pack the sky/
    // horizon can carry non-1 alpha used for the pack's own compositing, and the vanilla "blit"
    // pass that follows this one alpha-blends - without this the horizon blended toward black.
    fragColor = vec4(texture(DiffuseSampler, uv + offset).rgb, 1.0);
}
