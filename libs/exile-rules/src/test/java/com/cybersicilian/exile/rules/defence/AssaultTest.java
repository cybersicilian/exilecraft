package com.cybersicilian.exile.rules.defence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AssaultTest {
    static final Front OPEN = Front.OPEN;
    static final Front LIPPED = new Front(4, true, true, 3, 0);
    static final Front LIPLESS = new Front(4, true, false, 3, 0);
    static final Front SHALLOW = new Front(4, true, true, 0, 0);

    @Test
    void theFanSpansAnEighthAroundTheSide() {
        assertEquals(1.0, Assault.bearing(1.0, Assault.FAN / 2), 1e-9);
        assertEquals(1.0 - Assault.SPREAD, Assault.bearing(1.0, 0), 1e-9);
        assertEquals(1.0 + Assault.SPREAD, Assault.bearing(1.0, Assault.FAN - 1), 1e-9);
    }

    @Test
    void eachRoleMarchesAtItsOwnWeakPoint() {
        List<Front> fan = List.of(LIPPED, SHALLOW, LIPPED, LIPLESS, LIPPED);
        assertEquals(3, Assault.aim(RaidRole.CLIMBER, fan), "climbers go where there is no lip");
        assertEquals(1, Assault.aim(RaidRole.SAPPER, fan), "sappers go where the footing is shallow");
        assertEquals(2, Assault.aim(RaidRole.THIEF, fan), "a role the walls don't answer keeps to the middle");
        assertEquals(-1, Assault.aim(RaidRole.FIGHTER, List.of()));
        // Equals go to the one nearer the middle.
        assertEquals(1, Assault.aim(RaidRole.FIGHTER, List.of(OPEN, OPEN, LIPPED, LIPPED, OPEN)));
    }

    @Test
    void aRaiderAimsJustOutsideItsBarrierOrAtTheMiddle() {
        assertEquals(20 + Assault.STAND_OFF, Assault.aimAt(20, 6));
        assertEquals(6, Assault.aimAt(-1, 6));
    }

    @Test
    void sappersDigWhatIsSofterThanStoneBricks() {
        assertTrue(Assault.saps(0.5F, 0.5F, false), "dirt");
        assertTrue(Assault.saps(1.5F, 5.9F, false), "just under the stone-brick line");
        assertFalse(Assault.saps(1.5F, 6.0F, false), "stone bricks hold");
        assertFalse(Assault.saps(0F, 0F, true), "water holds");
        assertFalse(Assault.saps(-1F, 0F, false), "bedrock holds");
        assertTrue(Assault.digTicks(0.5F) < Assault.digTicks(1.5F));
        assertEquals(100, Assault.digTicks(50F));
    }

    private static Assault.Ahead ahead(String feet, String head, boolean overOpen, boolean ownOverOpen, int depth) {
        return new Assault.Ahead(feet.equals("open"), feet.equals("soft"), head.equals("open"), head.equals("soft"),
                overOpen, ownOverOpen, depth);
    }

    @Test
    void aSapperDigsThroughAWallOfEarth() {
        assertEquals(Assault.Dig.FEET, Assault.sap(ahead("soft", "soft", false, true, 0)));
        assertEquals(Assault.Dig.HEAD, Assault.sap(ahead("open", "soft", false, true, 0)));
        assertEquals(Assault.Dig.WALK, Assault.sap(ahead("open", "open", false, true, 0)));
        assertEquals(Assault.Dig.WALK, Assault.sap(ahead("hard", "open", true, true, 0)), "a step up is walked");
    }

    @Test
    void aSapperGoesUnderAHardWallAndUpPastIt() {
        // At a stone-brick wall: down, and down again (the wall's foot still at its head), then along under it.
        assertEquals(Assault.Dig.DOWN, Assault.sap(ahead("hard", "hard", false, true, 0)));
        assertEquals(Assault.Dig.DOWN, Assault.sap(ahead("soft", "hard", false, true, 1)));
        assertEquals(Assault.Dig.FEET, Assault.sap(ahead("soft", "soft", false, true, 2)));
        // Under the wall it can't climb out yet, so it digs on rather than leave a step.
        assertEquals(Assault.Dig.FEET, Assault.sap(ahead("soft", "soft", true, false, 2)));
        assertEquals(Assault.Dig.HEAD, Assault.sap(ahead("open", "soft", true, false, 2)));
        // Past it, with sky over its head: dig the block at the head and climb the step left at the feet.
        assertEquals(Assault.Dig.HEAD, Assault.sap(ahead("soft", "soft", true, true, 2)));
        assertEquals(Assault.Dig.WALK, Assault.sap(ahead("soft", "open", true, true, 2)));
    }

    @Test
    void aDeepFootingStopsASapper() {
        assertEquals(Assault.Dig.DOWN, Assault.sap(ahead("hard", "hard", false, true, Assault.MAX_DEPTH - 1)));
        assertEquals(Assault.Dig.STUCK, Assault.sap(ahead("hard", "hard", false, true, Assault.MAX_DEPTH)));
    }

    @Test
    void aShieldTurnsOnlyShotsFromInFront() {
        // Facing south (yaw 0) is +z.
        assertTrue(Assault.shields(0F, 0, 5));
        assertTrue(Assault.shields(0F, 2, 5), "a little off the line still meets it");
        assertFalse(Assault.shields(0F, 5, 0), "from the side it hits");
        assertFalse(Assault.shields(0F, 0, -5), "from behind it hits");
        assertTrue(Assault.shields(90F, -5, 0), "facing west is -x");
        assertFalse(Assault.shields(0F, 0, 0));
    }

    @Test
    void anArcherKeepsItsDistance() {
        assertEquals(-1, Assault.keep(3));
        assertEquals(0, Assault.keep(10));
        assertEquals(1, Assault.keep(20));
    }

    @Test
    void bombardHoldsBeyondTheArrowsAndItsShellLandsOnTheMark() {
        assertEquals(-1, Assault.keep(30, Assault.BOMBARD_NEAR, Assault.BOMBARD_FAR));
        assertEquals(0, Assault.keep(50, Assault.BOMBARD_NEAR, Assault.BOMBARD_FAR));
        assertEquals(1, Assault.keep(70, Assault.BOMBARD_NEAR, Assault.BOMBARD_FAR));
        double[] v = Assault.lob(48, -3, 12, Assault.SHELL_FLIGHT);
        double x = 0, y = 0, z = 0, vx = v[0], vy = v[1], vz = v[2];
        for (int t = 0; t < Assault.SHELL_FLIGHT; t++) {
            vy -= Assault.SHELL_GRAVITY;
            x += vx;
            y += vy;
            z += vz;
            vx *= Assault.SHELL_DRAG;
            vy *= Assault.SHELL_DRAG;
            vz *= Assault.SHELL_DRAG;
        }
        assertEquals(48, x, 1e-6);
        assertEquals(-3, y, 1e-6);
        assertEquals(12, z, 1e-6);
    }
}
