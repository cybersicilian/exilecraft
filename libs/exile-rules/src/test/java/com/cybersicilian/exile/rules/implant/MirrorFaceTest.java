package com.cybersicilian.exile.rules.implant;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cybersicilian.exile.rules.body.BodyPart;
import org.junit.jupiter.api.Test;

class MirrorFaceTest {
    @Test
    void theReflectionKeepsTheViewersSides() {
        assertEquals(BodyPart.HEAD, MirrorFace.partAt(0.5, 0.9));
        assertEquals(BodyPart.TORSO, MirrorFace.partAt(0.5, 0.5));
        assertEquals(BodyPart.LEFT_ARM, MirrorFace.partAt(0.1, 0.5));
        assertEquals(BodyPart.RIGHT_ARM, MirrorFace.partAt(0.9, 0.5));
        assertEquals(BodyPart.LEFT_LEG, MirrorFace.partAt(0.3, 0.2));
        assertEquals(BodyPart.RIGHT_LEG, MirrorFace.partAt(0.7, 0.2));
    }

    @Test
    void edgesBelongToTheUpperAndOuterPart() {
        assertEquals(BodyPart.HEAD, MirrorFace.partAt(0.5, MirrorFace.HEAD_FROM));
        assertEquals(BodyPart.TORSO, MirrorFace.partAt(0.5, MirrorFace.TORSO_FROM));
        assertEquals(BodyPart.TORSO, MirrorFace.partAt(MirrorFace.ARM_WIDTH, 0.5));
        assertEquals(BodyPart.RIGHT_LEG, MirrorFace.partAt(0.5, 0.1));
    }

    @Test
    void offTheGlassClampsToTheNearestEdge() {
        assertEquals(BodyPart.HEAD, MirrorFace.partAt(0.5, 1.4));
        assertEquals(BodyPart.LEFT_LEG, MirrorFace.partAt(-0.2, -0.2));
        assertEquals(BodyPart.RIGHT_ARM, MirrorFace.partAt(1.3, 0.6));
    }
}
