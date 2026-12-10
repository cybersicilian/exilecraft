package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.Turrets.Aim;
import com.cybersicilian.exile.rules.Turrets.Candidate;
import java.util.List;
import org.junit.jupiter.api.Test;

class TurretsTest {
    @Test
    void picksTheNearestInSight() {
        List<Candidate> c = List.of(new Candidate(10, 0, 0, false, true), new Candidate(4, 0, 0, false, true),
                new Candidate(2, 0, 0, false, false));
        assertEquals(1, Turrets.pick(c, 16));
    }

    @Test
    void raidersComeFirstEvenWhenFarther() {
        List<Candidate> c = List.of(new Candidate(3, 0, 0, false, true), new Candidate(12, 0, 0, true, true));
        assertEquals(1, Turrets.pick(c, 16));
    }

    @Test
    void nobodyInRangeOrSightMeansNoShot() {
        assertEquals(-1, Turrets.pick(List.of(new Candidate(20, 0, 0, true, true), new Candidate(3, 0, 0, true, false)), 16));
        assertEquals(-1, Turrets.pick(List.of(), 16));
    }

    @Test
    void priorityPicksFliersOrTheStrongestOrTheNearest() {
        Candidate raider = new Candidate(12, 0, 0, true, true, false, 20);
        Candidate bat = new Candidate(9, 4, 0, false, true, true, 6);
        Candidate ogre = new Candidate(14, 0, 0, false, true, false, 80);
        Candidate near = new Candidate(3, 0, 0, false, true, false, 10);
        List<Candidate> c = List.of(raider, bat, ogre, near);
        assertEquals(0, Turrets.pick(c, 16, Turrets.Priority.RAIDERS));
        assertEquals(1, Turrets.pick(c, 16, Turrets.Priority.FLIERS));
        assertEquals(2, Turrets.pick(c, 16, Turrets.Priority.STRONGEST));
        assertEquals(3, Turrets.pick(c, 16, Turrets.Priority.NEAREST));
        // With no flier in reach, fliers-first falls back to raiders first.
        assertEquals(0, Turrets.pick(List.of(raider, ogre, near), 16, Turrets.Priority.FLIERS));
        assertEquals(Turrets.Priority.RAIDERS, Turrets.Priority.STRONGEST.next());
    }

    @Test
    void yawFollowsMinecraftsConvention() {
        assertEquals(0f, Turrets.aim(0, 0, 10, 3, 0).yaw(), 1e-4);      // +Z (south)
        assertEquals(90f, Turrets.aim(-10, 0, 0, 3, 0).yaw(), 1e-4);    // -X (west)
        assertEquals(-90f, Turrets.aim(10, 0, 0, 3, 0).yaw(), 1e-4);    // +X (east)
    }

    @Test
    void aFlatShotPointsStraightAtTheTarget() {
        Aim a = Turrets.aim(10, 10, 0, 3, 0);
        assertEquals(45f, a.elevation(), 1e-4);
        assertEquals(-45f, a.xRot(), 1e-4);
    }

    @Test
    void aFallingShotAimsAboveTheTargetAndLandsOnIt() {
        double v = Turrets.ARROW.speed(), g = Turrets.ARROW.gravity();
        Aim a = Turrets.aim(16, 0, 0, v, g);
        assertNotNull(a);
        assertTrue(a.elevation() > 0 && a.elevation() < 10, "a low arc, a little above level: " + a.elevation());
        // Fly it without drag: it should come down within a block of the target.
        double th = Math.toRadians(a.elevation()), vx = v * Math.cos(th), vy = v * Math.sin(th), x = 0, y = 0;
        while (x < 16) { x += vx; y += vy; vy -= g; }
        assertEquals(0, y, 1.0);
    }

    @Test
    void aMusketShotAimsAlmostLevelAcrossItsWholeReach() {
        Aim a = Turrets.aim(Turrets.GUN.range(), 0, 0, Turrets.GUN.speed(), Turrets.GUN.gravity());
        assertNotNull(a);
        assertTrue(a.elevation() >= 0 && a.elevation() < 1, "a bullet barely falls over 24 blocks: " + a.elevation());
    }

    @Test
    void aTargetBeyondReachHasNoAim() {
        assertNull(Turrets.aim(500, 0, 0, 1.0, 0.05));
    }

    @Test
    void straightUpOrDown() {
        assertEquals(90f, Turrets.aim(0, 5, 0, 3, 0.05).elevation(), 1e-4);
        assertEquals(-90f, Turrets.aim(0, -5, 0, 3, 0.05).elevation(), 1e-4);
    }

    @Test
    void firesOncePerInterval() {
        assertTrue(Turrets.ready(100, 80, 20));
        assertFalse(Turrets.ready(99, 80, 20));
        assertTrue(Turrets.ready(5, 80, 20));   // the clock went back
    }

    @Test
    void aTrapSeesOnlyWhatStandsBeforeItsFace() {
        // facing south (+z)
        assertTrue(Turrets.inCone(0, -0.5, 6, 0, 1, Turrets.TRAP_CONE), "straight ahead, a little low");
        assertTrue(Turrets.inCone(3, 0, 6, 0, 1, Turrets.TRAP_CONE), "about 27 degrees off");
        assertFalse(Turrets.inCone(6, 0, 3, 0, 1, Turrets.TRAP_CONE), "about 63 degrees off");
        assertFalse(Turrets.inCone(0, 0, -4, 0, 1, Turrets.TRAP_CONE), "behind it");
        assertTrue(Turrets.inCone(6, 0, 3, 0, 1, Turrets.TRAP_FRONT), "anywhere before its face on a trigger");
        assertFalse(Turrets.inCone(0, 0, -4, 0, 1, Turrets.TRAP_FRONT), "never behind it");
        assertFalse(Turrets.inCone(0, 8, 0.5, 0, 1, Turrets.TRAP_CONE), "nearly overhead");
    }

    @Test
    void profilesRefuseNonsense() {
        assertThrows(IllegalArgumentException.class, () -> new Turrets.Profile(0, 20, 3, 0.05));
        assertThrows(IllegalArgumentException.class, () -> new Turrets.Profile(16, 20, 3, -1));
    }
}
