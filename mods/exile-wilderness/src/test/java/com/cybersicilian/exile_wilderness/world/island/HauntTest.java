package com.cybersicilian.exile_wilderness.world.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What a malignance grows and posts on taken ground (docs/places/fortress-of-solitude.md, "The haunted isles"). */
class HauntTest {
    private static final int N = 20_000;

    /** A cheap, even spread of values in [0, 1). */
    private static double roll(int i, int salt) {
        long h = (i + 1) * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xD6E8FEB86659FD93L;
        h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 32) >>> 11) / (double) (1L << 53);
    }

    private static Map<Haunt.Growth, Integer> grown(double strength) {
        Map<Haunt.Growth, Integer> out = new EnumMap<>(Haunt.Growth.class);
        for (int i = 0; i < N; i++) {
            out.merge(Haunt.growth(strength, roll(i, 1), roll(i, 2)), 1, Integer::sum);
        }
        return out;
    }

    private static Map<Haunt.Dweller, Integer> kept(double strength, boolean ruled) {
        Map<Haunt.Dweller, Integer> out = new EnumMap<>(Haunt.Dweller.class);
        for (int i = 0; i < N; i++) {
            out.merge(Haunt.dweller(strength, ruled, roll(i, 3), roll(i, 4)), 1, Integer::sum);
        }
        return out;
    }

    @Test
    void moreGrowsAndMoreIsKeptTheNearerTheSource() {
        double cover = 0, keep = 0;
        for (double s = 0; s <= 1; s += 0.05) {
            assertTrue(Haunt.cover(s) >= cover && Haunt.kept(s) >= keep, "thinner at " + s);
            cover = Haunt.cover(s);
            keep = Haunt.kept(s);
        }
        assertTrue(N - grown(0.1).getOrDefault(Haunt.Growth.NONE, 0) < N - grown(0.9).getOrDefault(Haunt.Growth.NONE, 0));
    }

    @Test
    void theFringeIsOnlyDeadBrushAndTheCoreHasItsGibbets() {
        assertEquals(EnumSet.of(Haunt.Growth.NONE, Haunt.Growth.DEAD_BUSH, Haunt.Growth.ROOTS), grown(0.1).keySet());
        Set<Haunt.Growth> half = grown(0.4).keySet();
        assertTrue(half.contains(Haunt.Growth.ORCHID) && half.contains(Haunt.Growth.SNAG));
        assertFalse(half.contains(Haunt.Growth.GRAVE) || half.contains(Haunt.Growth.BONES) || half.contains(Haunt.Growth.GIBBET));
        Set<Haunt.Growth> ruled = grown(0.6).keySet();
        assertTrue(ruled.contains(Haunt.Growth.GRAVE) && ruled.contains(Haunt.Growth.BONES) && ruled.contains(Haunt.Growth.SHRINE));
        assertFalse(ruled.contains(Haunt.Growth.GIBBET));
        assertTrue(grown(1).containsKey(Haunt.Growth.GIBBET));
    }

    @Test
    void mostGroundStaysBare() {
        for (double s = 0; s <= 1; s += 0.1) {
            assertTrue(grown(s).getOrDefault(Haunt.Growth.NONE, 0) > 0.75 * N, "crowded at " + s);
        }
    }

    @Test
    void theFringeHasBatsAndCrowsAndTheCoreTheCourt() {
        assertEquals(EnumSet.of(Haunt.Dweller.NONE, Haunt.Dweller.BATS, Haunt.Dweller.CROWS), kept(0.1, false).keySet());
        Set<Haunt.Dweller> core = kept(1, true).keySet();
        assertTrue(core.contains(Haunt.Dweller.VAMPIRE) && core.contains(Haunt.Dweller.ELDER) && core.contains(Haunt.Dweller.KNIGHT));
        assertFalse(core.contains(Haunt.Dweller.BATS) || core.contains(Haunt.Dweller.CROWS));
    }

    @Test
    void noVampireStandsWhereTheSunWouldBurnIt() {
        for (double s = 0; s <= 1; s += 0.1) {
            Set<Haunt.Dweller> open = kept(s, false).keySet();
            assertFalse(open.contains(Haunt.Dweller.VAMPIRE) || open.contains(Haunt.Dweller.ELDER), "a vampire in the sun at " + s);
        }
    }

    @Test
    void dwellersAreBounded() {
        // One post to a cell at most, and at full strength one cell in five has anyone: an island 80 across (about 35
        // cells) holds seven posts or so, and a flock is three at most.
        assertEquals(12, Haunt.CELL);
        assertTrue(Haunt.kept(1) <= 0.2 + 1e-9);
        assertTrue(N - kept(1, true).getOrDefault(Haunt.Dweller.NONE, 0) < 0.22 * N);
        for (Haunt.Dweller who : Haunt.Dweller.values()) {
            assertTrue(Haunt.count(who) <= 3);
        }
        assertEquals(0, Haunt.count(Haunt.Dweller.NONE));
    }
}
