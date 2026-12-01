#version 150

uniform sampler2D Sampler0;

// Vertical colour split in UV space.
// texCoord0.y = 1 is the TOP of the rendered glyph, 0 is the BOTTOM
// (UV.y is flipped relative to OpenGL texture storage — see blit quad in TextFboRenderer).
// Pixels with texCoord0.y > SplitY receive TopColor; the rest receive BottomColor.
// Pass 0.5 for a 50/50 split.
uniform float SplitY;
uniform vec4  TopColor;
uniform vec4  BottomColor;
uniform vec4  HighlightColor;
uniform vec4  ShadowColor;

in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec2 uv = texCoord0;
    // ts is one texel in UV space.
    // +ts.y moves toward the TOP of the glyph (screen-up, larger uv.y).
    // -ts.y moves toward the BOTTOM of the glyph (screen-down, smaller uv.y).
    vec2 ts = 1.0 / vec2(textureSize(Sampler0, 0));

    float baseAlpha = texture(Sampler0, uv).a;
    bool isAir = baseAlpha < 0.1;

    bool tPx  = texture(Sampler0, uv + vec2(0.0,        ts.y)).a >= 0.1;  // solid above (screen-up)
    bool bPx  = texture(Sampler0, uv + vec2(0.0,       -ts.y)).a >= 0.1;  // solid below (screen-down)
    bool lPx  = texture(Sampler0, uv + vec2(-ts.x,     0.0  )).a >= 0.1;
    bool rPx  = texture(Sampler0, uv + vec2( ts.x,     0.0  )).a >= 0.1;
    bool tLPx = texture(Sampler0, uv + vec2(-ts.x,     ts.y )).a >= 0.1;
    bool tRPx = texture(Sampler0, uv + vec2( ts.x,     ts.y )).a >= 0.1;
    bool bLPx = texture(Sampler0, uv + vec2(-ts.x,    -ts.y )).a >= 0.1;
    bool bRPx = texture(Sampler0, uv + vec2( ts.x,    -ts.y )).a >= 0.1;
    bool t2Px = texture(Sampler0, uv + vec2(0.0,   2.0*ts.y )).a >= 0.1;  // 2 pixels above

    // Highlight fringe: air pixel just above the glyph (solid is below = bottom of this pixel).
    // bPx && isAir → this pixel sits at the top edge of the glyph → bright highlight.
    if (bPx && isAir) {
        if (lPx || rPx || (!bLPx && !bRPx)) {
            fragColor = HighlightColor;
            return;
        }
    }

    // Shadow fringe: air pixel just below the glyph (solid is above = top of this pixel).
    // tPx && isAir → this pixel sits at the bottom edge of the glyph → dark shadow.
    if (tPx && isAir) {
        if ((tLPx == tRPx) || lPx || rPx || !t2Px) {
            fragColor = ShadowColor;
            return;
        }
    }

    if (isAir) discard;

    // Body: vertical colour split.
    vec4 bodyColor = (uv.y > SplitY) ? TopColor : BottomColor;
    fragColor = bodyColor * vec4(1.0, 1.0, 1.0, baseAlpha);
}
