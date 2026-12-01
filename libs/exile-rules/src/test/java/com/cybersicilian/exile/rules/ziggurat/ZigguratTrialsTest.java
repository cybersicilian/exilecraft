package com.cybersicilian.exile.rules.ziggurat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.ziggurat.ZigguratTrials.Trial;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ZigguratTrialsTest {
    @Test
    void theFirstFloorAndTheChampionFloorsAlwaysFight() {
        for (long seed = 0; seed < 6; seed++) {
            assertEquals(List.of(Trial.COMBAT), ZigguratTrials.of(seed, 1));
            for (int f : new int[] {9, 18, 27}) {
                assertEquals(Trial.COMBAT, ZigguratTrials.of(seed, f).get(0));
            }
        }
    }

    @Test
    void theEarlyFloorsShowEveryKindAndTheDeepOnesStackThem() {
        for (long seed = 0; seed < 6; seed++) {
            Set<Trial> early = EnumSet.noneOf(Trial.class);
            for (int f = 2; f <= 4; f++) {
                assertEquals(1, ZigguratTrials.of(seed, f).size());
                early.addAll(ZigguratTrials.of(seed, f));
            }
            assertEquals(EnumSet.allOf(Trial.class), early, "floors 2 to 4 rotate through all three");
            assertEquals(2, ZigguratTrials.of(seed, 12).size());
            assertEquals(3, ZigguratTrials.of(seed, 20).size());
            for (int f = 22; f <= 27; f++) {
                assertFalse(ZigguratTrials.of(seed, f).contains(Trial.PARKOUR), "no parkour in a small room, floor " + f);
            }
        }
    }

    @Test
    void aFloorIsDoneWhenEachOfItsTrialsIs() {
        List<Trial> trials = List.of(Trial.COMBAT, Trial.GLYPHS);
        assertFalse(ZigguratTrials.allDone(trials, ZigguratTrials.bit(Trial.COMBAT)));
        assertTrue(ZigguratTrials.allDone(trials, ZigguratTrials.bit(Trial.COMBAT) | ZigguratTrials.bit(Trial.GLYPHS)));
    }

    @Test
    void aScrambledPanelIsUnsolvedAndPressingTheSameGlyphsSolvesIt() {
        for (int f = 2; f <= 27; f++) {
            GlyphPanel p = GlyphPanel.scrambled(1234L + f, f);
            assertEquals(GlyphPanel.size(f), p.size());
            assertFalse(p.solved(), "floor " + f + " starts solved");
        }
        GlyphPanel p = GlyphPanel.of(3, new boolean[] {true, true, true, true, true, true, true, true, true});
        p.press(1, 1);
        assertFalse(p.lit(1, 1) || p.lit(0, 1) || p.lit(2, 1) || p.lit(1, 0) || p.lit(1, 2));
        assertTrue(p.lit(0, 0));
        p.press(1, 1);
        assertTrue(p.solved());
        p.press(0, 0); // a corner flips only three
        assertFalse(p.lit(0, 0) || p.lit(0, 1) || p.lit(1, 0));
        assertTrue(p.lit(1, 1));
    }

    @Test
    void theStonesLeadFromTheIslandToTheDeepestOpenFloorInFairHops() {
        int n = 41;
        boolean[][] ground = new boolean[n][n];
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                ground[x][z] = true; // the landing, in a corner
            }
        }
        for (int x = 18; x <= 22; x++) {
            for (int z = 18; z <= 23; z++) {
                ground[x][z] = true; // the centre
            }
        }
        for (int floor : new int[] {2, 6, 12, 20}) {
            List<ParkourCourse.Stone> stones = ParkourCourse.plan(ground, 2, 2, 99L, floor);
            assertFalse(stones.isEmpty());
            double reach = Math.max(ParkourCourse.gap(floor) + 1.5, 2.5) + 1e-9;
            ParkourCourse.Stone prev = null;
            for (ParkourCourse.Stone s : stones) {
                assertFalse(ground[s.x()][s.z()], "a stone on solid floor");
                double hop = prev == null ? fromGround(ground, s) : Math.hypot(s.x() - prev.x(), s.z() - prev.z());
                assertTrue(hop <= reach, "a hop of " + hop + " on floor " + floor);
                int below = prev == null ? 0 : prev.height();
                assertTrue(s.height() <= below || hop <= ParkourCourse.UP_REACH, "a long hop up on floor " + floor);
                if (!ParkourCourse.raised(floor)) {
                    assertEquals(0, s.height());
                }
                prev = s;
            }
            ParkourCourse.Stone goal = stones.get(stones.size() - 1);
            assertTrue(Math.hypot(goal.x() - 3, goal.z() - 3) > 15, "the goal is far from the landing");
            assertEquals(stones, ParkourCourse.plan(ground, 2, 2, 99L, floor), "the course is the seed's");
        }
    }

    private static double fromGround(boolean[][] ground, ParkourCourse.Stone s) {
        double best = Double.MAX_VALUE;
        for (int x = 0; x < ground.length; x++) {
            for (int z = 0; z < ground[0].length; z++) {
                if (ground[x][z]) {
                    best = Math.min(best, Math.hypot(s.x() - x, s.z() - z));
                }
            }
        }
        return best;
    }
}
