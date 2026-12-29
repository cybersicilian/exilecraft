package com.cybersicilian.exile_core.hints.client;

import static org.junit.jupiter.api.Assertions.*;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import static com.cybersicilian.exile_core.hints.client.CardHit.Part.*;
import org.junit.jupiter.api.Test;

class CardFocusTest {
    private static float distance(float x, float y, float w) {
        return HintCards.distanceSquared(new Vector4f(x, y, 0, w), 0.2f, 0.1f, 2);
    }

    @Test void crosshairSelectsOnlyTheCornerAndAllowsSomeAimTolerance() {
        var hit = new CardHit();
        var clip = new Matrix4f().scale(0.01f, -0.02f, 1).translate(-80, 60, 0);
        hit.project(clip, 80, -60, 0);
        assertEquals(CLOSE, hit.at(0, 0));
        assertEquals(CLOSE, hit.at(0.07f, -0.14f));
        assertEquals(OUTSIDE, hit.at(0.09f, 0));
        assertEquals(BODY, hit.at(-0.09f, -0.18f));
        assertEquals(BODY, hit.at(-0.8f, -0.6f));
    }

    @Test void cursorFollowsMovingAndResizedCardsThroughTheDrawTransform() {
        var hit = new CardHit();
        for (float z : new float[]{-2, -10}) {
            for (float right : new float[]{32, 75}) {
                Matrix4f m = new Matrix4f().perspective(1.1f, 1.8f, 0.05f, 256)
                        .rotateZ(0.1f).translate(0.15f, 0.1f, z).rotateY(0.15f).scale(0.005f, -0.005f, 0.005f);
                hit.project(m, right, -40, 40);
                Vector4f corner = new Vector4f(right, -40, 0, 1).mul(m);
                assertEquals(CLOSE, hit.at(corner.x / corner.w, corner.y / corner.w));
                Vector4f other = new Vector4f(-right + 2, -38, 0, 1).mul(m);
                assertEquals(BODY, hit.at(other.x / other.w, other.y / other.w));
            }
        }
    }

    @Test void behindCameraAndDegenerateCardsCannotTakeClicks() {
        var hit = new CardHit();
        hit.project(new Matrix4f().perspective(1, 1, 0.1f, 128).translate(0, 0, 5), 40, -10, 10);
        assertEquals(OUTSIDE, hit.at(0, 0));
        hit.project(new Matrix4f().zero(), 40, -10, 10);
        assertEquals(OUTSIDE, hit.at(0, 0));
    }

    @Test void ordersByScreenDistanceAcrossDepthAndWideScreens() {
        assertEquals(0, distance(0, 0, 1));
        assertTrue(distance(0.5f, 0, 4) < distance(0, 0.3f, 1));
        assertTrue(distance(0.2f, 0, 1) > distance(0, 0.3f, 1));
    }

    @Test void partiallyVisibleCardsCanCloseButHiddenOnesLeaveRecallAlone() {
        assertTrue(Float.isFinite(distance(-1.1f, 0, 1)));
        assertTrue(Float.isFinite(distance(0, 1.05f, 1)));
        assertEquals(Float.POSITIVE_INFINITY, distance(1.3f, 0, 1));
        assertEquals(Float.POSITIVE_INFINITY, distance(0, -1.2f, 1));
        assertEquals(Float.POSITIVE_INFINITY, distance(0, 0, 0));
        assertEquals(Float.POSITIVE_INFINITY, distance(0, 0, -1));
    }
}
