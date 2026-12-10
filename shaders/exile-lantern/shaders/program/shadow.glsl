// Exile Lantern: the shadow pass. Leaves and plants sway here too, so their shadows move with them.
#define PROGRAM_SHADOW
#include "/lib/settings.glsl"
#include "/lib/common.glsl"
#include "/lib/shadows.glsl"
#include "/lib/wind.glsl"

#ifdef VSH
in vec4 mc_Entity;
in vec4 mc_midTexCoord;
out vec2 texUV;
out vec4 glColor;
flat out int mat;

void main() {
    texUV = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    glColor = gl_Color;
    mat = terrainMat(int(mc_Entity.x + 0.5)); // a Glow Coat's flag off (#1596), so painted leaves still sway
    vec4 shadowView = gl_ModelViewMatrix * gl_Vertex;
    vec3 playerPos = (shadowModelViewInverse * shadowView).xyz;
    playerPos += windOffset(playerPos + cameraPosition, mat, texUV.y < mc_midTexCoord.y);
    gl_Position = gl_ProjectionMatrix * (shadowModelView * vec4(playerPos, 1.0));
    gl_Position.xyz = distortShadow(gl_Position.xyz);
}
#endif

#ifdef FSH
uniform sampler2D gtexture;
in vec2 texUV;
in vec4 glColor;
flat in int mat;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

void main() {
    // Water casts no shadow of its own: depth colour and absorption darken what lies under it.
    if (mat == MAT_WATER) discard;
    vec4 tex = texture(gtexture, texUV) * glColor;
    if (tex.a < 0.1) discard;
    outColor = tex;
}
#endif
