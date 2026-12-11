package com.cybersicilian.exile.rules.forging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Melt flaws (#304) on Tinkers' pick head sprite, as in {@link DrawGridTest}. */
class MeltFlawsTest {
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
    private static final long SEED = 42L;

    private static DrawGrid.Work laid() {
        return DrawGrid.Work.lay(PICK, 9, 3);
    }

    /** Strikes the best blow for a smith of {@code level} until the piece is done; the piece and its flaws. */
    private static Object[] forge(DrawGrid.Work w, MeltFlaws f, int level) {
        for (int[] at = f.bestBlow(w, level); at != null && !f.done(w, level); at = f.bestBlow(w, level)) {
            MeltFlaws.Struck s = f.blow(w, at[0], at[1], DrawGrid.Temp.WORKING);
            w = s.blow().work();
            f = s.flaws();
        }
        return new Object[]{w, f};
    }

    @Test
    void washedOreIsCleanAndRawSmeltedIsNot() {
        assertEquals(0, MeltFlaws.count(MeltFlaws.WASHED));
        assertEquals(0, MeltFlaws.count(MeltFlaws.CLEAN));
        assertEquals(1, MeltFlaws.count(0.9));
        assertEquals(2, MeltFlaws.count(MeltFlaws.RAW_SMELTED));
        assertEquals(MeltFlaws.MAX_FLAWS, MeltFlaws.count(0.0));
        assertTrue(MeltFlaws.lay(laid(), MeltFlaws.WASHED, SEED).slag().isEmpty());
        assertEquals(2, MeltFlaws.lay(laid(), MeltFlaws.RAW_SMELTED, SEED).slag().count());
    }

    @Test
    void flawsLieInThePieceOffTheRootAndFollowTheSeed() {
        MeltFlaws f = MeltFlaws.lay(laid(), 0.0, SEED);
        assertEquals(f, MeltFlaws.lay(laid(), 0.0, SEED));
        assertEquals(f.slag(), f.slag().and(PICK));
        assertFalse(f.slag().has(9, 3));
    }

    @Test
    void onlySmithingSixtyReadsThem() {
        MeltFlaws f = MeltFlaws.lay(laid(), MeltFlaws.RAW_SMELTED, SEED);
        assertTrue(f.shown(59).isEmpty());
        assertEquals(f.slag(), f.shown(MeltFlaws.READ_LEVEL));
    }

    @Test
    void aBlowOnSlagWorksItOutWithoutThinning() {
        DrawGrid.Work w = laid();
        MeltFlaws f = new MeltFlaws(PixelMask.EMPTY.with(9, 2));
        assertTrue(w.metal().has(9, 2));
        MeltFlaws.Struck s = f.blow(w, 9, 2, DrawGrid.Temp.WORKING);
        assertTrue(s.worked());
        assertTrue(s.flaws().slag().isEmpty());
        assertTrue(s.blow().work().thinned().isEmpty());
        assertEquals(1, s.blow().work().blows());
        MeltFlaws.Struck cold = f.blow(w, 9, 2, DrawGrid.Temp.TOO_COLD);
        assertFalse(cold.worked());
        assertEquals(DrawGrid.Mark.CRACKED, cold.blow().mark());
    }

    @Test
    void anUnskilledSmithFinishesWithTheSlagAndACappedGrade() {
        DrawGrid.Work start = laid();
        MeltFlaws f = MeltFlaws.lay(start, MeltFlaws.RAW_SMELTED, SEED);
        Object[] done = forge(f.price(start), f, 0);
        DrawGrid.Work w = (DrawGrid.Work) done[0];
        MeltFlaws left = (MeltFlaws) done[1];
        assertTrue(w.missing().isEmpty());
        assertEquals(2, left.left(w).count());
        assertEquals(ForgeQuality.PLAIN, left.cap(w));
        assertEquals(ForgeQuality.PLAIN, left.grade(w, 0.0, ForgeQuality.MASTERWORK, true));
    }

    @Test
    void smithingSixtyWorksEveryFlawOutAndKeepsTheGrade() {
        DrawGrid.Work start = laid();
        MeltFlaws f = MeltFlaws.lay(start, MeltFlaws.RAW_SMELTED, SEED);
        Object[] done = forge(f.price(start), f, MeltFlaws.READ_LEVEL);
        DrawGrid.Work w = (DrawGrid.Work) done[0];
        MeltFlaws left = (MeltFlaws) done[1];
        assertTrue(left.left(w).isEmpty());
        assertTrue(left.done(w, MeltFlaws.READ_LEVEL));
        assertNull(left.bestBlow(w, MeltFlaws.READ_LEVEL));
        assertEquals(ForgeQuality.MASTERWORK, left.cap(w));
        DrawGrid.Work clean = (DrawGrid.Work) forge(start, MeltFlaws.NONE, 0)[0];
        assertEquals(DrawGrid.grade(clean, 0.0, ForgeQuality.MASTERWORK, false),
                left.grade(w, 0.0, ForgeQuality.MASTERWORK, false));
    }

    @Test
    void capFallsAGradePerFlaw() {
        DrawGrid.Work w = laid();
        PixelMask metal = w.metal();
        int[] cells = new int[3];
        int k = 0;
        for (int i = 0; i < 256 && k < 3; i++) {
            if (metal.has(i % 16, i / 16)) {
                cells[k++] = i;
            }
        }
        PixelMask slag = PixelMask.EMPTY;
        ForgeQuality[] expected = {ForgeQuality.FINE, ForgeQuality.PLAIN, ForgeQuality.ROUGH};
        for (int j = 0; j < 3; j++) {
            slag = slag.with(cells[j] % 16, cells[j] / 16);
            assertEquals(expected[j], new MeltFlaws(slag).cap(w));
        }
    }
}
