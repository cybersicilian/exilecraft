package com.cybersicilian.primal.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ForgeTest {
    @Test
    void anIngotLiesAsASquareInTheMiddle() {
        Forge.Work w = Forge.add(Forge.Work.EMPTY, 16);
        assertEquals(16, w.voxels());
        assertEquals(Grid.parse(List.of("........", "........", "..####..", "..####..", "..####..", "..####..")), w.cells());
        Forge.Work two = Forge.add(w, 16);
        assertEquals(32, two.voxels());
        assertTrue((two.cells() & w.cells()) == w.cells(), "more stock goes round what is there");
        assertFalse(Forge.room(Forge.add(two, 32), 1));
    }

    @Test
    void drawingPushesAwayAndUpsettingPullsBack() {
        Forge.Work w = Forge.add(Forge.Work.EMPTY, 16);
        // The smith stands south of the anvil facing north (dz -1): draw moves north.
        Forge.Result r = Forge.strike(w, 0L, 3, 2, Forge.Stroke.DRAW, 0, -1, true, 0);
        assertEquals(Forge.Outcome.MOVED, r.outcome());
        assertEquals(3, r.toX());
        assertEquals(1, r.toZ());
        assertTrue(Grid.has(r.work().cells(), 3, 1));
        assertFalse(Grid.has(r.work().cells(), 3, 2));
        assertEquals(0, r.work().mistakes());
        Forge.Result blocked = Forge.strike(w, 0L, 3, 3, Forge.Stroke.DRAW, 0, -1, true, 0);
        assertEquals(Forge.Outcome.BLOCKED, blocked.outcome(), "the metal north of it is in the way");
        assertEquals(1, blocked.work().mistakes());
        Forge.Result upset = Forge.strike(w, 0L, 3, 5, Forge.Stroke.UPSET, 0, -1, true, 0);
        assertEquals(Forge.Outcome.MOVED, upset.outcome());
        assertEquals(6, upset.toZ(), "upset pulls toward the smith");
    }

    @Test
    void cuttingIntoThePatternIsAMistake() {
        Forge.Work w = Forge.add(Forge.Work.EMPTY, 16);
        long pattern = Grid.parse(List.of("........", "........", "..###...", "..####..", "..####..", "..####.."));
        Forge.Result r = Forge.strike(w, pattern, 5, 2, Forge.Stroke.CUT, 0, 0, true, 0);
        assertEquals(Forge.Outcome.DONE, r.outcome());
        assertEquals(0, r.work().mistakes());
        Forge.Result bad = Forge.strike(w, pattern, 2, 2, Forge.Stroke.CUT, 0, 0, true, 0);
        assertEquals(1, bad.work().mistakes());
        Forge.Work short_ = Forge.strike(Forge.strike(bad.work(), pattern, 5, 2, Forge.Stroke.CUT, 0, 0, true, 0).work(),
                pattern, 3, 2, Forge.Stroke.CUT, 0, 0, true, 0).work();
        assertFalse(Forge.enough(short_, pattern), "13 voxels can't make a 15-voxel pattern");
    }

    @Test
    void coldMetalStrainsUntilAnnealed() {
        Forge.Work w = Forge.add(Forge.Work.EMPTY, 4);
        assertEquals(Forge.Outcome.TOO_COLD, Forge.strike(w, 0L, 3, 3, Forge.Stroke.DRAW, 0, -1, false, 0).outcome());
        Forge.Result r = Forge.strike(w, 0L, 3, 3, Forge.Stroke.DRAW, 0, -1, false, 2);
        assertEquals(Forge.Outcome.MOVED, r.outcome());
        r = Forge.strike(r.work(), 0L, 4, 3, Forge.Stroke.DRAW, 0, -1, false, 2);
        assertEquals(2, r.work().strain());
        Forge.Result stuck = Forge.strike(r.work(), 0L, 3, 4, Forge.Stroke.DRAW, 0, -1, false, 2);
        assertEquals(Forge.Outcome.STRAINED, stuck.outcome());
        assertEquals(0, stuck.work().annealed().strain());
        assertEquals(Forge.Outcome.MOVED, Forge.strike(stuck.work(), 0L, 3, 4, Forge.Stroke.DRAW, 0, -1, true, 2).outcome(),
                "hot metal moves however strained it was");
    }

    @Test
    void choosingNeedsEnoughMetal() {
        long small = Grid.parse(List.of("####"));
        long big = Grid.parse(List.of("########", "########", "########"));
        Forge.Work w = Forge.add(Forge.Work.EMPTY, 16);
        assertEquals(1, Forge.choose(w, List.of(big, small)));
        assertEquals(1, Forge.next(w, List.of(big, small), 1));
        assertEquals(-1, Forge.choose(Forge.add(Forge.Work.EMPTY, 2), List.of(big, small)));
    }

    @Test
    void facingIsTheDominantAxisTowardTheAnvil() {
        assertArrayEquals(new int[]{0, -1}, Forge.facing(0.5, 2.0, 0.5, 0.5));
        assertArrayEquals(new int[]{1, 0}, Forge.facing(-2.0, 0.6, 0.5, 0.5));
    }
}
