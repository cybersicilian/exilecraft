package com.cybersicilian.exile.rules.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SceneMathTest {
    private static void near(V3 want, V3 got) {
        assertTrue(want.sub(got).length() < 1e-9, () -> "want " + want + " got " + got);
    }

    @Test
    void aFrameFacingSouthPutsItsRightToTheWest() {
        Frame south = new Frame(new V3(100, 64, 100), 0);
        near(new V3(100, 64, 103), south.toWorld(new V3(0, 0, 3)));
        near(new V3(98, 65, 100), south.toWorld(new V3(2, 1, 0)));
    }

    @Test
    void aFrameFacingEastTurnsItsAxes() {
        Frame east = new Frame(V3.ZERO, -90);
        near(new V3(5, 0, 0), east.toWorld(new V3(0, 0, 5)));
        near(new V3(0, 0, 2), east.toWorld(new V3(2, 0, 0)));
    }

    @Test
    void lookingAlongForwardGivesTheFramesYaw() {
        for (double yaw : new double[] {0, 45, 90, -90, 180}) {
            double[] yp = new Frame(V3.ZERO, yaw).forward().yawPitch();
            assertEquals(0.0, Math.IEEEremainder(yp[0] - yaw, 360.0), 1e-9);
            assertEquals(0.0, yp[1], 1e-9);
        }
        assertEquals(-45.0, new V3(0, 1, 1).yawPitch()[1], 1e-9);
    }

    @Test
    void beatsBecomeTicks() {
        assertEquals(20.0, SceneTime.beatsToTicks(2, 120), 1e-9);
        assertEquals(1200.0 / 7.0, SceneTime.beatsToTicks(60.0 / 7.0, 60), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> SceneTime.beatsToTicks(1, 0));
    }

    @Test
    void theLetterboxSlidesInAndOut() {
        assertEquals(0.0, SceneTime.letterbox(0, 100, 10, 10), 1e-9);
        assertEquals(1.0, SceneTime.letterbox(50, 100, 10, 10), 1e-9);
        assertEquals(0.5, SceneTime.letterbox(5, 100, 10, 10), 1e-9);
        assertEquals(0.0, SceneTime.letterbox(100, 100, 10, 10), 1e-9);
        assertEquals(0.0, SceneTime.letterbox(120, 100, 10, 10), 1e-9);
    }

    @Test
    void aRampTakesTheLatestStep() {
        Ramp frost = new Ramp(List.of(new Ramp.Step(0, 1, 1, 0), new Ramp.Step(30, 1, 0, 20)));
        assertEquals(0.0, Ramp.NONE.at(10), 1e-9);
        assertEquals(1.0, frost.at(0), 1e-9);
        assertEquals(1.0, frost.at(29), 1e-9);
        assertEquals(0.5, frost.at(40), 1e-9);
        assertEquals(0.0, frost.at(60), 1e-9);
        assertEquals(0.0, new Ramp(List.of(new Ramp.Step(5, 1, 1, 0))).at(4), 1e-9);
    }
}
