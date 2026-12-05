// Exile Lantern: the sky. PROGRAM_SKYBASIC draws the dome (our gradient, the broken starfield, the
// Hollow Star); PROGRAM_SKYTEXTURED tints vanilla's sun and moon.
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/atmosphere.glsl"
#include "/lib/stars.glsl"

uniform int renderStage;

#ifdef VSH
out vec4 glColor;
out vec2 texUV;
void main() {
    gl_Position = ftransform();
    glColor = gl_Color;
    texUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
}
#endif

#ifdef FSH
in vec4 glColor;
in vec2 texUV;
#ifdef PROGRAM_SKYTEXTURED
uniform sampler2D gtexture;
#endif

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec3 skyAt(vec3 worldDir) {
    DayState ds = dayState();
    Place pl = currentPlace();
    vec3 c = skyGradient(worldDir, ds, pl);
    float nightness = saturate(1.0 - ds.day - ds.twilight * 0.5);
#if DIMENSION == DIM_SPACE
    nightness = 1.0; // no air to hide them: stars by day too
#endif
    float clear = 1.0 - rainStrength;
#ifdef STARFIELD
    if (worldDir.y > -0.05) c += starfield(worldDir, nightness * clear * smoothstep(-0.05, 0.12, worldDir.y));
#endif
#ifdef HOLLOW_STAR
    float cover;
    c = hollowStar(worldDir, c, nightness, cover);
#endif
    return c;
}

void main() {
    vec3 view = screenToView(vec3(gl_FragCoord.xy / vec2(viewWidth, viewHeight), 1.0));
    vec3 worldDir = normalize(viewToWorld(view));
#ifdef PROGRAM_SKYBASIC
  #if defined MC_RENDER_STAGE_STARS
    if (renderStage == MC_RENDER_STAGE_STARS) discard; // ours replace vanilla's
  #endif
  #if defined MC_RENDER_STAGE_SUNSET
    if (renderStage == MC_RENDER_STAGE_SUNSET) discard; // the gradient already carries the sunset
  #endif
    outColor = vec4(skyAt(worldDir), 1.0);
#else
    vec4 tex = texture(gtexture, texUV) * glColor;
  #if DIMENSION == DIM_END || DIMENSION == DIM_DARK
    // The End's sky box is replaced by our own void with its stars (composite paints it).
    discard;
  #else
    // Sun starglass-warm, moon platinum-cool; both dimmed by rain. Vanilla's sprites are pixel squares on opaque
    // black: drawn additively (shaders.properties) so the black adds nothing, and masked to a disc with a soft limb,
    // so no square edge shows against our sky or blooms (#2087). The moon keeps its phase from its sprite.
    bool isSun = dot(worldDir, sunDirWorld()) > 0.0;
    vec3 c;
    if (isSun) {
        float r = length(texUV - 0.5) * 2.0; // 0 at the quad's centre, 1 at its edge; vanilla's sun spans 0.5
        c = P_STARGLASS * 2.2 * (smoothstep(0.30, 0.22, r) + exp(-r * r * 14.0) * 0.5) * glColor.a;
    } else {
        vec2 cell = fract(texUV * vec2(4.0, 2.0)); // the phase's cell in moon_phases.png (4 x 2)
        float r = length(cell - 0.5) * 2.0;
        c = toLinear(tex.rgb) * P_PLATINUM * 1.1 * smoothstep(0.44, 0.36, r);
    }
    outColor = vec4(c * (1.0 - rainStrength * 0.9), 1.0);
  #endif
#endif
}
#endif
