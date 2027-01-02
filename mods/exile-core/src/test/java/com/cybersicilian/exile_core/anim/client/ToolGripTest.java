package com.cybersicilian.exile_core.anim.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.anim.client.ToolGrip.Kind;
import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import org.junit.jupiter.api.Test;

class ToolGripTest {
    @Test
    void drawingHandTracksQuillWhileSupportHoldsBook() {
        assertEquals(Leaf.MOVING, ToolMechanism.SKETCH.leaf(9, 5, ""));
        assertEquals(Leaf.PIN, ToolMechanism.SKETCH.leaf(2, 11, ""));
        for (boolean first : new boolean[]{true, false}) for (boolean left : new boolean[]{true, false}) {
            var rest = new ToolGrip(Kind.SKETCH, 0, left);
            float travel = 0;
            for (int i = 0; i <= 160; i++) {
                float t = i / 160f;
                var grip = new ToolGrip(Kind.SKETCH, t, left);
                var pose = grip.surface(first);
                ToolMechanism.SKETCH.move(pose, Leaf.MOVING, t);
                var quill = pose.last().pose().transformPosition(new org.joml.Vector3f(9.5f, 11, 8).div(16));
                assertEquals(0, quill.distance(grip.wrist(true, first)), .0001f);
                assertEquals(0, rest.wrist(false, first).distance(grip.wrist(false, first)), .0001f);
                travel = Math.max(travel, rest.wrist(true, first).distance(quill));
            }
            assertTrue(travel > .03f);
        }
    }

    @Test
    void contactsStayWithinReachAndClearOfEachOther() {
        for (var kind : Kind.values()) for (boolean left : new boolean[]{false, true}) {
            for (int i = 0; i <= 160; i++) {
                float t = i / 160f;
                float phase = switch (kind) {
                    case SEXTANT -> 50 * t - 25;
                    case THEODOLITE -> 63 * t - 31.5f;
                    case DRILL -> 2 * t - 1;
                    default -> t;
                };
                var grip = new ToolGrip(kind, phase, left);
                var main = grip.wrist(true, false);
                var support = grip.wrist(false, false);
                float shoulder = (left ? -5 : 5) / 16f;
                assertTrue(main.distance(shoulder, -.125f, 0) <= .75f, grip::toString);
                assertTrue(support.distance(-shoulder, -.125f, 0) <= .75f, grip::toString);
                assertTrue(main.distance(support) > .20f, grip::toString);
                assertTrue(grip.wrist(true, true).distance(grip.wrist(false, true)) > .20f, grip::toString);
            }
        }
    }
}
