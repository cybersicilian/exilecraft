package com.cybersicilian.exile_core.anim.client;

import static com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf.*;
import static com.cybersicilian.exile_core.anim.client.ToolMechanism.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ToolMechanismTest {
    private static Vector3f point(ToolMechanism rig, Leaf part, float t, float x, float y) {
        var pose = new PoseStack();
        rig.move(pose, part, t);
        return new Vector3f(x / 16, 1 - y / 16, .5f).mulPosition(pose.last().pose()).mul(16);
    }

    @Test
    void pestleSweepsInsideFixedBowl() {
        assertEquals(MOVING, MORTAR.leaf(11, 1, ""));
        assertEquals(MOVING, MORTAR.leaf(7, 9, ""));
        assertEquals(PIN, MORTAR.leaf(5, 4, ""));
        assertEquals(LIP, MORTAR.leaf(7, 10, ""));
        assertEquals(-1, MORTAR.backing(11, 1, MOVING));
        assertTrue(MORTAR.backing(8, 8, MOVING) >= 0);
        assertTrue(LOAD.travel(.5f).dy() > 2);
        assertEquals(MORTAR.leaf(8, 8, ""), LOAD.leaf(8, 8, ""));
        float low = 16, high = 0;
        for (int i = 0; i <= 160; i++) {
            float t = i / 160f;
            var head = point(MORTAR, MOVING, t, 8, 9);
            var grip = point(MORTAR, MOVING, t, 11, 1);
            assertEquals(Math.sqrt(73), head.distance(grip), .0001);
            assertTrue(head.x > 5 && head.x < 11 && head.y > 6 && head.y < 9);
            assertEquals(0, point(MORTAR, LIP, t, 7, 10).distance(new Vector3f(7, 6, 8)), .0001);
            low = Math.min(low, head.x);
            high = Math.max(high, head.x);
        }
        assertTrue(high - low > 2);
    }

    @Test
    void gripAndBarrelStayOnTheirOwnAxes() {
        assertEquals(PIN, DRILL.leaf(6, 12, ""));
        assertEquals(MOVING, DRILL.leaf(3, 2, ""));
        assertEquals(3.5, point(DRILL, MOVING, 1, 3, 2).distance(point(DRILL, MOVING, -1, 3, 2)), .001);
        var forward = point(DRILL, SPINDLE, .25f, 8.5f, 8);
        var backward = point(DRILL, SPINDLE, -.25f, 8.5f, 8);
        assertTrue(forward.z < 8 && backward.z > 8);
        assertEquals(16, forward.z + backward.z, .0001);
        for (int i = 0; i <= 80; i++) {
            var movement = ROLLER.travel(i / 80f);
            assertEquals(movement.dx(), 1.5 * Math.toRadians(movement.degrees()), .0001);
        }
    }

    @Test
    void movingToolsReturnToRestAndSurveyPivotsStayFixed() {
        for (var rig : new ToolMechanism[]{MORTAR, LOAD, SKETCH, ASSAY, STRIKER, CUTTER, ROLLER}) {
            assertEquals(rig.travel(0), rig.travel(1));
            assertNotEquals(rig.travel(0), rig.travel(.375f));
        }
        for (int degrees = -180; degrees <= 180; degrees += 5) {
            var pivot = point(COMPASS, MOVING, degrees, 7.5f, 9.5f);
            assertEquals(0, pivot.distance(new Vector3f(7.5f, 6.5f, 8)), .0001);
        }
        assertEquals(PIN, THEODOLITE.leaf(8, 12, ""));
        assertEquals(MOVING, SEXTANT.leaf(7, 9, ""));
    }
}
