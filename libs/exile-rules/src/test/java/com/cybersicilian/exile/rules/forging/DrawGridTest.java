package com.cybersicilian.exile.rules.forging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Drawing the metal out on Tinkers' own pick head sprite (40 pixels), the lump at (9, 3). */
class DrawGridTest {
    private static final PixelMask PICK = PixelMask.parse(List.of(
            "................",
            "................",
            ".....######.....",
            "......#######...",
            ".......#######..",
            "..........####..",
            "...........####.",
            "............###.",
            "............###.",
            "............###.",
            ".............##.",
            "..............#."));

    private static DrawGrid.Work laid() {
        return DrawGrid.Work.lay(PICK, 9, 3);
    }

    /** Strikes the best blow until done; the finished piece. */
    private static DrawGrid.Work draw(DrawGrid.Work w) {
        for (int[] at = DrawGrid.bestBlow(w); at != null; at = DrawGrid.bestBlow(w)) {
            w = DrawGrid.blow(w, at[0], at[1], DrawGrid.Temp.WORKING).work();
        }
        return w;
    }

    @Test
    void theLumpSitsAtTheRoot() {
        DrawGrid.Work w = laid();
        assertEquals(40, PICK.count());
        assertEquals(10, w.metal().count());
        assertTrue(w.metal().has(9, 3));
        assertTrue(PICK.and(w.metal()).equals(w.metal()));
        assertEquals(30 + DrawGrid.SLACK, w.reserve());
        assertEquals(DrawGrid.Work.startReserve(PICK), w.reserve());
        assertEquals(10, w.minBlows());
        assertFalse(w.started());
    }

    @Test
    void aCastBlankStartsFurtherAlongAndStillFinishesClean() {
        DrawGrid.Work w = DrawGrid.Work.cast(PICK, 9, 3);
        assertEquals(24, w.metal().count());
        assertTrue(PICK.and(w.metal()).equals(w.metal()));
        assertEquals(16 + DrawGrid.SLACK, w.reserve());
        assertEquals(6, w.minBlows());
        assertFalse(w.started());
        DrawGrid.Work done = draw(w);
        assertTrue(done.missing().isEmpty());
    }

    @Test
    void aBlowInsideTheLinePushesMetalTowardIt() {
        DrawGrid.Work w = laid();
        DrawGrid.Blow b = DrawGrid.blow(w, 14, 11, DrawGrid.Temp.WORKING);
        assertEquals(DrawGrid.Mark.DREW, b.mark());
        assertEquals(13, b.work().metal().count());
        assertEquals(w.reserve() - DrawGrid.PUSH, b.work().reserve());
        assertEquals(1, b.work().blows());
    }

    @Test
    void everyBlowToldIsSuperiorAndUnmarked() {
        DrawGrid.Work w = draw(laid());
        assertTrue(w.done());
        assertTrue(w.missing().isEmpty());
        assertEquals(w.minBlows(), w.blows());
        assertEquals(ForgeQuality.SUPERIOR, DrawGrid.grade(w, 0, ForgeQuality.MASTERWORK, false));
        assertEquals(ForgeQuality.MASTERWORK, DrawGrid.grade(w, 0, ForgeQuality.MASTERWORK, true));
        assertEquals(ForgeQuality.PLAIN, DrawGrid.grade(w, 0, ForgeQuality.PLAIN, false));
    }

    @Test
    void aBlowOnFullMetalThinsItAndASecondTearsIt() {
        DrawGrid.Blow thin = DrawGrid.blow(laid(), 9, 3, DrawGrid.Temp.WORKING);
        assertEquals(DrawGrid.Mark.THINNED, thin.mark());
        assertTrue(thin.work().thinned().has(9, 3));
        DrawGrid.Work drawn = draw(thin.work());
        assertTrue(drawn.missing().isEmpty());
        assertEquals(ForgeQuality.FINE, DrawGrid.grade(drawn, 3, ForgeQuality.MASTERWORK, true));

        DrawGrid.Blow torn = DrawGrid.blow(thin.work(), 9, 3, DrawGrid.Temp.WORKING);
        assertEquals(DrawGrid.Mark.CRACKED, torn.mark());
        DrawGrid.Work holed = draw(torn.work());
        assertEquals(PixelMask.EMPTY.with(9, 3), holed.missing());
        assertEquals(ForgeQuality.PLAIN, DrawGrid.grade(holed, 3, ForgeQuality.MASTERWORK, true));
    }

    @Test
    void aBlowOverTheLineThrowsABurrAndOneOnBareAnvilDoesNothing() {
        DrawGrid.Work w = laid();
        DrawGrid.Blow burr = DrawGrid.blow(w, 9, 1, DrawGrid.Temp.WORKING);
        assertEquals(DrawGrid.Mark.BURRED, burr.mark());
        assertTrue(burr.work().burrs().has(9, 1));
        assertEquals(w.reserve() - 1, burr.work().reserve());
        DrawGrid.Blow bare = DrawGrid.blow(w, 1, 14, DrawGrid.Temp.WORKING);
        assertEquals(DrawGrid.Mark.MISSED, bare.mark());
        assertEquals(w.metal(), bare.work().metal());
        assertEquals(1, bare.work().blows());
        assertEquals(ForgeQuality.FINE, DrawGrid.grade(draw(burr.work()), 3, ForgeQuality.MASTERWORK, false));
    }

    @Test
    void coldMetalCracksUnlessItWorkHardens() {
        DrawGrid.Work w = laid();
        DrawGrid.Blow cold = DrawGrid.blow(w, 9, 3, DrawGrid.Temp.TOO_COLD);
        assertEquals(DrawGrid.Mark.CRACKED, cold.mark());
        assertTrue(cold.work().cracked().has(9, 3));
        assertFalse(cold.work().metal().has(9, 3));
        DrawGrid.Blow hard = DrawGrid.blow(w, 14, 11, DrawGrid.Temp.WORK_HARDENING);
        assertEquals(DrawGrid.Mark.DREW, hard.mark());
        assertEquals(2, hard.work().blows());
    }

    @Test
    void aSpentLumpLeavesTheRestMissing() {
        DrawGrid.Work w = laid();
        for (int x = 0; x < PixelMask.SIZE; x++) {
            w = DrawGrid.blow(w, x, 1, DrawGrid.Temp.WORKING).work();   // all along over the top edge
        }
        int burrs = w.burrs().count();
        assertTrue(burrs >= DrawGrid.SLACK + 2, "burrs " + burrs);
        DrawGrid.Work drawn = draw(w);
        assertTrue(drawn.done());
        assertEquals(burrs - DrawGrid.SLACK, drawn.missing().count());
        assertEquals(ForgeQuality.ROUGH, DrawGrid.grade(drawn, 0, ForgeQuality.MASTERWORK, false));
    }
}
