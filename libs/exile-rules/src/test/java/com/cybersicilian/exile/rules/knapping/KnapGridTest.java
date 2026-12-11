package com.cybersicilian.exile.rules.knapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class KnapGridTest {
    /** A blade: a two-wide strip down the middle. */
    private static final long BLADE = KnapGrid.parse(List.of(
            "...##...",
            "...##...",
            "...##...",
            "...##...",
            "...##...",
            "...##...",
            "...##...",
            "...##..."));
    /** A pick head: the top two rows. */
    private static final long PICK = KnapGrid.parse(List.of(
            "########",
            "########"));

    @Test
    void parseReadsRowsTopFirstAndPadsShortRows() {
        long m = KnapGrid.parse(List.of("#", ".#"));
        assertTrue(KnapGrid.has(m, 0, 0));
        assertTrue(KnapGrid.has(m, 1, 1));
        assertFalse(KnapGrid.has(m, 1, 0));
        assertFalse(KnapGrid.has(m, 7, 7));
        assertEquals(2, Long.bitCount(m));
    }

    @Test
    void parseRejectsBadPatterns() {
        assertThrows(IllegalArgumentException.class, () -> KnapGrid.parse(List.of("........")));
        assertThrows(IllegalArgumentException.class, () -> KnapGrid.parse(List.of("#########")));
        assertThrows(IllegalArgumentException.class, () -> KnapGrid.parse(List.of("#o")));
        assertThrows(IllegalArgumentException.class, () -> KnapGrid.parse(List.of(
                "#", "#", "#", "#", "#", "#", "#", "#", "#")));
        assertThrows(IllegalArgumentException.class, () -> KnapGrid.parse(List.of(
                "########", "########", "########", "########",
                "########", "########", "########", "########")));
    }

    @Test
    void renderRoundTrips() {
        String rows = KnapGrid.render(BLADE);
        assertEquals(BLADE, KnapGrid.parse(List.of(rows.split("\n"))));
    }

    @Test
    void strikingAChipOutsideThePatternChipsIt() {
        KnapGrid.Strike s = KnapGrid.strike(KnapGrid.FULL, BLADE, 0, 0);
        assertEquals(KnapGrid.Outcome.CHIPPED, s.outcome());
        assertFalse(KnapGrid.has(s.chips(), 0, 0));
        assertEquals(64 - 16 - 1, KnapGrid.left(s.chips(), BLADE));
    }

    @Test
    void strikingAnEmptyCellDoesNothing() {
        long chips = KnapGrid.remove(KnapGrid.FULL, 0, 0);
        KnapGrid.Strike s = KnapGrid.strike(chips, BLADE, 0, 0);
        assertEquals(KnapGrid.Outcome.EMPTY, s.outcome());
        assertEquals(chips, s.chips());
        assertEquals(KnapGrid.Outcome.EMPTY, KnapGrid.strike(chips, BLADE, 8, 0).outcome());
        assertEquals(KnapGrid.Outcome.EMPTY, KnapGrid.strike(chips, BLADE, -1, 3).outcome());
    }

    @Test
    void strikingAChipThePatternKeepsNicksIt() {
        KnapGrid.Strike s = KnapGrid.strike(KnapGrid.FULL, BLADE, 3, 4);
        assertEquals(KnapGrid.Outcome.CHIPPED, s.outcome());
        assertEquals(1, KnapGrid.nicks(s.chips(), BLADE));
        assertTrue(KnapGrid.fits(s.chips(), BLADE));
    }

    @Test
    void theStoneCracksOneNickBeforeItBreaks() {
        assertFalse(KnapGrid.cracked(KnapGrid.FULL, BLADE));
        assertFalse(KnapGrid.cracked(KnapGrid.FULL, 0L));
        long chips = KnapGrid.FULL;
        for (int y = 0; y < KnapGrid.BREAK_AT - 1; y++) {
            assertFalse(KnapGrid.cracked(chips, BLADE));
            chips = KnapGrid.strike(chips, BLADE, 3, y).chips();
        }
        assertTrue(KnapGrid.cracked(chips, BLADE));
        // chips outside the pattern never crack it
        assertFalse(KnapGrid.cracked(KnapGrid.remove(KnapGrid.FULL, 0, 0), BLADE));
        assertEquals(KnapGrid.Outcome.RUINED, KnapGrid.strike(chips, BLADE, 4, 0).outcome());
    }

    @Test
    void theStoneBreaksAtTheSameNickAWhittledPieceSplits() {
        assertEquals(CarveGrid.SPLIT_AT, KnapGrid.BREAK_AT);
        long chips = KnapGrid.FULL;
        KnapGrid.Strike s = null;
        for (int y = 0; y < KnapGrid.BREAK_AT; y++) {
            s = KnapGrid.strike(chips, BLADE, 3, y);
            chips = s.chips();
            assertEquals(y + 1 < KnapGrid.BREAK_AT ? KnapGrid.Outcome.CHIPPED : KnapGrid.Outcome.RUINED, s.outcome());
        }
        assertFalse(KnapGrid.fits(chips, BLADE));
        assertEquals(0, KnapGrid.left(chips, BLADE));
    }

    @Test
    void aNickedPieceStillFinishesAndKeepsItsNicks() {
        long chips = KnapGrid.strike(KnapGrid.FULL, BLADE, 3, 0).chips();
        chips = KnapGrid.strike(chips, BLADE, 4, 7).chips();
        KnapGrid.Outcome last = null;
        for (int y = 0; y < KnapGrid.SIZE; y++) {
            for (int x = 0; x < KnapGrid.SIZE; x++) {
                if (!KnapGrid.has(BLADE, x, y)) {
                    KnapGrid.Strike s = KnapGrid.strike(chips, BLADE, x, y);
                    chips = s.chips();
                    last = s.outcome();
                }
            }
        }
        assertEquals(KnapGrid.Outcome.DONE, last);
        assertTrue(KnapGrid.done(chips, BLADE));
        assertEquals(KnapGrid.BREAK_AT - 1, KnapGrid.nicks(chips, BLADE));
    }

    @Test
    void knockingOffEverythingElseFinishesThePiece() {
        long chips = KnapGrid.FULL;
        KnapGrid.Outcome last = null;
        for (int y = 0; y < KnapGrid.SIZE; y++) {
            for (int x = 0; x < KnapGrid.SIZE; x++) {
                if (!KnapGrid.has(BLADE, x, y)) {
                    KnapGrid.Strike s = KnapGrid.strike(chips, BLADE, x, y);
                    chips = s.chips();
                    last = s.outcome();
                }
            }
        }
        assertEquals(KnapGrid.Outcome.DONE, last);
        assertTrue(KnapGrid.done(chips, BLADE));
        assertEquals(0, KnapGrid.left(chips, BLADE));
    }

    @Test
    void firstStrikePicksTheFirstPatternThatDoesNotKeepThatChip() {
        List<Long> patterns = List.of(PICK, BLADE);
        // (0, 0) is kept by the pick head but not by the blade.
        assertEquals(1, KnapGrid.choose(KnapGrid.FULL, patterns, 0, 0));
        // (0, 5) is kept by neither: the first wins.
        assertEquals(0, KnapGrid.choose(KnapGrid.FULL, patterns, 0, 5));
        // (3, 0) is kept by both.
        assertEquals(-1, KnapGrid.choose(KnapGrid.FULL, patterns, 3, 0));
    }

    @Test
    void cyclingSkipsPatternsThatNoLongerFit() {
        List<Long> patterns = List.of(PICK, BLADE);
        assertEquals(0, KnapGrid.next(KnapGrid.FULL, patterns, -1));
        assertEquals(1, KnapGrid.next(KnapGrid.FULL, patterns, 0));
        assertEquals(0, KnapGrid.next(KnapGrid.FULL, patterns, 1));
        // A nick or two still lets the pick head be made.
        long chips = KnapGrid.remove(KnapGrid.remove(KnapGrid.FULL, 0, 0), 1, 0);
        assertEquals(0, KnapGrid.next(chips, patterns, -1));
        // Three of its chips gone and it can't be made any more.
        chips = KnapGrid.remove(chips, 2, 0);
        assertEquals(1, KnapGrid.next(chips, patterns, -1));
        assertEquals(1, KnapGrid.next(chips, patterns, 1));
        // With three blade chips gone too, nothing fits.
        chips = KnapGrid.remove(KnapGrid.remove(KnapGrid.remove(chips, 3, 7), 4, 7), 3, 6);
        assertEquals(-1, KnapGrid.next(chips, patterns, 1));
    }
}
