package com.cybersicilian.exile_core.hints.client;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Picking on the exact plane drawn last frame. Coordinates are relative to the card's upper-right corner. */
final class CardHit {
    enum Part { OUTSIDE, BODY, CLOSE }
    static final int RADIUS = 6, HIT_RADIUS = RADIUS + 2;
    private final Matrix3f inverse = new Matrix3f();
    private float width, height;

    void project(Matrix4f clip, float right, float top, float bottom) {
        width = 2 * right;
        height = bottom - top;
        // At local z=0 the card maps to clip x,y,w. Invert just that plane, including camera bob and zoom.
        inverse.set(clip.m00(), clip.m01(), clip.m03(),
                    clip.m10(), clip.m11(), clip.m13(),
                    clip.m30() + right * clip.m00() + top * clip.m10(),
                    clip.m31() + right * clip.m01() + top * clip.m11(),
                    clip.m33() + right * clip.m03() + top * clip.m13()).invert();
    }

    /** Normalized device coordinates. The crosshair is (0,0) and the top left is (-1,1). */
    Part at(float x, float y) {
        float w = inverse.m02() * x + inverse.m12() * y + inverse.m22();
        if (!(w > 0)) return Part.OUTSIDE;
        float dx = (inverse.m00() * x + inverse.m10() * y + inverse.m20()) / w;
        float dy = (inverse.m01() * x + inverse.m11() * y + inverse.m21()) / w;
        if (Math.abs(dx) <= HIT_RADIUS && Math.abs(dy) <= HIT_RADIUS) return Part.CLOSE;
        return dx >= -width && dx <= 0 && dy >= 0 && dy <= height ? Part.BODY : Part.OUTSIDE;
    }
}
