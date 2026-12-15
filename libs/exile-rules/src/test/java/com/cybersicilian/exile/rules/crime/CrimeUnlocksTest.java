package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrimeUnlocksTest {
    @Test
    void aShivIsPulledOnceASentence() {
        assertTrue(CrimeUnlocks.shivs(45, false));
        assertFalse(CrimeUnlocks.shivs(45, true), "the bed frame gives one blade");
        assertFalse(CrimeUnlocks.shivs(44, false));
    }

    @Test
    void noCellHoldsAnEscapeArtistPastOneNight() {
        assertFalse(CrimeUnlocks.slips(99, 4, 4, -1), "the day they were put in, the lock holds");
        assertTrue(CrimeUnlocks.slips(99, 4, 5, -1), "at the first dawn it gives");
        assertFalse(CrimeUnlocks.slips(99, 4, 5, 5), "once a dawn");
        assertTrue(CrimeUnlocks.slips(99, 4, 6, 5), "and again the next, if they stayed");
        assertFalse(CrimeUnlocks.slips(98, 4, 9, -1));
        assertFalse(CrimeUnlocks.slips(99, -1, 9, -1), "a sentence not yet counted has no first night");
    }

    @Test
    void aTownsAnimalIsRebrandedAndOneGoesUnmissedInAStampede() {
        assertTrue(CrimeUnlocks.rebrands(45, true));
        assertFalse(CrimeUnlocks.rebrands(45, false), "nobody's animal has no mark to lose");
        assertFalse(CrimeUnlocks.rebrands(44, true));
        assertTrue(CrimeUnlocks.busy(100, 100));
        assertTrue(CrimeUnlocks.busy(100, 100 + CrimeUnlocks.STAMPEDE_TICKS - 1));
        assertFalse(CrimeUnlocks.busy(100, 100 + CrimeUnlocks.STAMPEDE_TICKS), "a minute on they have rounded them up");
        assertFalse(CrimeUnlocks.busy(100, 99));
        assertEquals(0, CrimeUnlocks.missed(1, true), "the one you took is not missed");
        assertEquals(2, CrimeUnlocks.missed(3, true), "only one");
        assertEquals(3, CrimeUnlocks.missed(3, false));
        assertEquals(0, CrimeUnlocks.missed(0, true));
    }

    @Test
    void aWitnessFarOffOrInTheDarkNamesAStranger() {
        assertTrue(CrimeUnlocks.stranger(70, 17, 15), "from far off");
        assertTrue(CrimeUnlocks.stranger(70, 3, 7), "in the dark");
        assertFalse(CrimeUnlocks.stranger(70, 16, 8), "near and lit, they know you");
        assertFalse(CrimeUnlocks.stranger(69, 40, 0));
    }

    @Test
    void theRestOfAPackFleeOneStruckDown() {
        assertTrue(CrimeUnlocks.flees(70, true, false, 12));
        assertFalse(CrimeUnlocks.flees(70, true, false, 12.5), "too far to have seen");
        assertFalse(CrimeUnlocks.flees(70, false, false, 3), "another kind is not its pack");
        assertFalse(CrimeUnlocks.flees(70, true, true, 3), "a boss does not run");
        assertFalse(CrimeUnlocks.flees(69, true, false, 3));
    }

    @Test
    void aShakenKeeperSellsAtAThirdOffAndAProtectedOnePaysWeekly() {
        assertEquals(1.2, CrimeUnlocks.shaken(1.2, false), 1e-9);
        assertEquals(0.8, CrimeUnlocks.shaken(1.2, true), 1e-9);
        assertTrue(CrimeUnlocks.protectionDue(-1, 3), "the first week is due at the deal");
        assertFalse(CrimeUnlocks.protectionDue(3, 9));
        assertTrue(CrimeUnlocks.protectionDue(3, 10));
        assertEquals(CrimeUnlocks.PROTECTION_COPPER, CrimeUnlocks.protection(500));
        assertEquals(0, CrimeUnlocks.protection(CrimeUnlocks.PROTECTION_COPPER - 1), "an empty till pays nothing that week");
    }
}
