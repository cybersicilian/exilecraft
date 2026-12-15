package com.cybersicilian.exile.rules.economy;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile.rules.Scaling;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BeadDropsTest {
    private static final BeadDrops.Table T = BeadDrops.DEFAULT;

    private static int mid(int act) {
        return (Scaling.ACT_BANDS[act][0] + Scaling.ACT_BANDS[act][1]) / 2;
    }

    @Test
    void onlyAPlayersKillOfAnOrdinaryHostilePays() {
        assertTrue(BeadDrops.pays(true, false, true, false));
        assertFalse(BeadDrops.pays(false, false, true, false), "a cow pays nothing");
        assertFalse(BeadDrops.pays(true, true, true, false), "a boss pays its own fixed beads");
        assertFalse(BeadDrops.pays(true, false, false, false), "a fall, a golem or lava mints no money");
        assertFalse(BeadDrops.pays(true, false, true, true), "nor does a machine's fake player");
    }

    @Test
    void aCommonMobIsWorthItsActsRowAtTheBandsMiddle() {
        for (int act = 0; act < Scaling.ACT_BANDS.length; act++) {
            assertEquals(T.acts().get(act), BeadDrops.common(T, mid(act)), T.acts().get(act) * 0.03, "act " + act);
        }
        assertEquals(12, BeadDrops.common(T, 1));
        assertEquals(2500, BeadDrops.common(T, Scaling.MAX_LEVEL));
    }

    @Test
    void worthNeverFallsAsTheLevelRises() {
        double last = 0;
        for (int level = 1; level <= Scaling.MAX_LEVEL; level++) {
            double now = BeadDrops.common(T, level);
            assertTrue(now >= last, "level " + level);
            last = now;
        }
    }

    @Test
    void aLevelBetweenTwoMiddlesTakesTheGeometricStep() {
        double a = (1 + 50) / 2.0, b = (50 + 120) / 2.0;
        int level = 55;
        double want = 12 * Math.pow(20 / 12.0, (level - a) / (b - a));
        assertEquals(want, BeadDrops.common(T, level), 1e-9);
    }

    @Test
    void rolesShareTheCommonWorth() {
        assertEquals(6, BeadDrops.worth(T, 1, "swarm", 4, false));
        assertEquals(12, BeadDrops.worth(T, 1, "common", 20, false));
        assertEquals(18, BeadDrops.worth(T, 1, "skirmisher", 16, false));
        assertEquals(60, BeadDrops.worth(T, 1, "bruiser", 60, false));
        assertEquals(300, BeadDrops.worth(T, 1, "bruiser", 60, true), "an elite pays five times over");
    }

    @Test
    void aMobWithNoRoleIsSizedByItsHealthInsideTheWindow() {
        assertEquals(12, BeadDrops.worth(T, 1, null, 20, false));
        assertEquals(24, BeadDrops.worth(T, 1, null, 40, false));
        assertEquals(6, BeadDrops.worth(T, 1, null, 1, false), "never under half a common mob");
        assertEquals(120, BeadDrops.worth(T, 1, null, 5000, false), "never over ten");
        assertEquals(6, BeadDrops.worth(T, 1, null, 0, false));
        assertEquals(24, BeadDrops.worth(T, 1, "a role nobody listed", 40, false));
    }

    @Test
    void aKillStraysByTheSpreadAndAlwaysPaysABead() {
        assertEquals(8, BeadDrops.roll(T, 1, "common", 20, false, 0));
        assertEquals(12, BeadDrops.roll(T, 1, "common", 20, false, 0.5));
        assertEquals(16, BeadDrops.roll(T, 1, "common", 20, false, 0.9999999));
        var tiny = new BeadDrops.Table(List.of(1L), Map.of("swarm", 0.1), new BeadDrops.Unlisted(20, 0.5, 10), 1, 0.5);
        assertEquals(1, BeadDrops.roll(tiny, 1, "swarm", 4, false, 0), "at least one garnet");
    }

    @Test
    void theLateGamePaysInBiggerBeads() {
        long early = BeadDrops.roll(T, mid(0), "common", 20, false, 0.5);
        long late = BeadDrops.roll(T, Scaling.MAX_LEVEL, "bruiser", 60, false, 0.5);
        assertEquals(0, Coins.split(early).topaz());
        assertEquals(12, Coins.split(early).garnet());
        assertEquals(1, Coins.split(late).sapphire(), "12,500 garnets is a sapphire bead and 25 topaz");
        assertEquals(25, Coins.split(late).topaz());
    }

    @Test
    void aShortTableStopsAtItsLastAct() {
        var two = new BeadDrops.Table(List.of(10L, 40L), Map.of("common", 1.0), new BeadDrops.Unlisted(20, 0.5, 10), 2, 0);
        assertEquals(40, BeadDrops.common(two, 900));
        assertEquals(80, BeadDrops.roll(two, 900, "common", 20, true, 0.3), "no spread, an elite's double");
    }

    @Test
    void aBadTableIsRefused() {
        var window = new BeadDrops.Unlisted(20, 0.5, 10);
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(), Map.of(), window, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(10L, 5L), Map.of(), window, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(0L), Map.of(), window, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(5L), Map.of("x", 0.0), window, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(5L), Map.of(), window, 0.5, 0));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(5L), Map.of(), window, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Table(List.of(5L), Map.of(), null, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Unlisted(0, 0.5, 10));
        assertThrows(IllegalArgumentException.class, () -> new BeadDrops.Unlisted(20, 2, 1));
    }
}
