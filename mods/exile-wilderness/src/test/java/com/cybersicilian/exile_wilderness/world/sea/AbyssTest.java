package com.cybersicilian.exile_wilderness.world.sea;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The abyss and its seam (docs/fathom.md): where the sea opens, how deep it runs, and who crosses. */
class AbyssTest {
    private static final Abyss ABYSS = Abyss.DEFAULT;
    private static final Sounding SOUNDING = Sounding.DEFAULT;
    /** Tectonic's sea floors in the pack: ocean near y 35, deep ocean near y 6. */
    private static final double OCEAN = 35, DEEP_OCEAN = 6;

    @Test
    void onlyTheDeepSeaOpens() {
        for (double basin = -1; basin <= 1; basin += 0.1) {
            assertEquals(0, ABYSS.share(OCEAN, basin), "an ordinary ocean floor never opens");
            assertEquals(0, ABYSS.share(70, basin), "land never opens");
        }
        assertEquals(1, ABYSS.share(DEEP_OCEAN, 1), 1e-9);
        assertEquals(0, ABYSS.share(DEEP_OCEAN, -1), "deep sea outside a basin keeps its floor");
    }

    @Test
    void closedColumnsKeepTheOverworldsFloor() {
        double sunk = SOUNDING.sink(DEEP_OCEAN);
        assertEquals(sunk, ABYSS.overworldFloor(sunk, 0));
        assertEquals(sunk, ABYSS.floor(sunk, 0, 0.3, 0.9));
    }

    @Test
    void anOpenColumnsOverworldFloorIsOutOfSightUnderTheCrossing() {
        double floor = ABYSS.overworldFloor(SOUNDING.sink(DEEP_OCEAN), 1);
        assertEquals(ABYSS.open(), floor, 1e-9);
        assertTrue(floor < Fathom.OVERWORLD_END, "under where the sea stops being the sea");
        assertTrue(Fathom.CROSS_DOWN - Fathom.OVERWORLD_END > DepthRules.IN_THE_DARK,
                "the crossing lies farther over the overworld's end than you can see in the dark");
        assertTrue(Fathom.TOP - Fathom.CROSS_UP > DepthRules.IN_THE_DARK, "and farther under the Fathom's top");
    }

    @Test
    void theFathomsFloorIsDeepAndInsideTheWorld() {
        double sunk = SOUNDING.sink(DEEP_OCEAN);
        double plain = ABYSS.floor(sunk, 1, 0, 1); // ridge noise 1: no trench
        assertEquals(ABYSS.plain(), plain, 1e-9);
        double trench = ABYSS.floor(sunk, 1, -1, 0); // ridge noise 0: the trench's axis
        assertTrue(trench < -1000, "a trench runs past 1,000");
        for (double r = -1; r <= 1; r += 0.05) {
            for (double n = -1; n <= 1; n += 0.25) {
                double f = ABYSS.floor(sunk, 1, n, r);
                assertTrue(f >= ABYSS.bottom() && f > Fathom.FLOOR + 16, "rock under the deepest floor");
                assertTrue(f < Fathom.BAND_OWN, "an open column's floor is under the band");
            }
        }
    }

    @Test
    void theWallFallsSmoothlyFromTheOverworldsFloor() {
        double sunk = SOUNDING.sink(DEEP_OCEAN);
        double before = sunk;
        for (double share = 0; share <= 1; share += 0.01) {
            double now = ABYSS.floor(sunk, share, 0, 1);
            assertTrue(now <= before + 1e-9 && now <= sunk, "the floor only falls as the column opens");
            before = now;
        }
    }

    @Test
    void theSeamHasHysteresisAndSitsInTheSharedBand() {
        assertTrue(Fathom.FLOOR < Fathom.BAND_OWN && Fathom.BAND_OWN < Fathom.BAND_BLEND);
        assertTrue(Fathom.BAND_BLEND < Fathom.CROSS_DOWN && Fathom.CROSS_DOWN < Fathom.CROSS_UP && Fathom.CROSS_UP < Fathom.TOP);
        assertTrue(SOUNDING.floor() < Fathom.CROSS_DOWN, "the overworld's closed deeps reach under the crossing height");
        assertEquals(0, Math.floorMod(Fathom.FLOOR, 16));
        assertEquals(0, Math.floorMod(Fathom.TOP, 16));
        assertTrue(63 - Fathom.CROSS_DOWN > DepthRules.MIDNIGHT, "you cross in midnight water");
    }

    @Test
    void onlyTheSeaOverTheAbyssCrossesDown() {
        assertEquals(Seam.Move.DOWN, Seam.move(false, -21, true, 1));
        assertEquals(Seam.Move.STAY, Seam.move(false, -19, true, 1), "not yet deep enough");
        assertEquals(Seam.Move.STAY, Seam.move(false, -30, true, 0), "a closed column crosses nothing");
        assertEquals(Seam.Move.STAY, Seam.move(false, -30, false, 1), "a dry cave crosses nothing");
    }

    @Test
    void risingOrLeavingTheAbyssInTheBandCrossesUp() {
        assertEquals(Seam.Move.UP, Seam.move(true, -11, true, 1));
        assertEquals(Seam.Move.STAY, Seam.move(true, -15, true, 1), "between the two heights nothing moves");
        assertEquals(Seam.Move.STAY, Seam.move(false, -15, true, 1));
        assertEquals(Seam.Move.UP, Seam.move(true, -25, true, 0), "over a closed column the band's sea is the overworld's");
        assertEquals(Seam.Move.STAY, Seam.move(true, -200, true, 0), "deep under a closed column is the Fathom's");
        assertEquals(Seam.Move.STAY, Seam.move(false, -25, true, Seam.OPEN_ENOUGH / 2),
                "and nothing crosses straight back at the abyss's edge");
    }
}
