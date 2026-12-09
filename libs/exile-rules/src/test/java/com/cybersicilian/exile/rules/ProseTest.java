package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** What a card folds away at rest. */
class ProseTest {
    @Test
    void sentencesAreProse() {
        assertTrue(Prose.is("Lay items on the top and use a side to craft once", false));
        assertTrue(Prose.is("§7It is never used up.", false));
        assertTrue(Prose.is("Shoots hostiles within 16 blocks, raiders first, with arrows from racks", false));
    }

    @Test
    void figuresAndNamesAreNot() {
        assertFalse(Prose.is("+10% Movement Speed", false));
        assertFalse(Prose.is("Hits have a 10% chance to inflict Bleeding", false));
        assertFalse(Prose.is("When in Main Hand:", false));
        assertFalse(Prose.is("Protection IV", false));
        assertFalse(Prose.is("Hold [Shift] for Summary", false));
        assertFalse(Prose.is("  ", true));
    }

    @Test
    void aWrappedSentenceGoesOn() {
        assertTrue(Prose.is("the block.", true));
        assertFalse(Prose.is("the block", false));
        assertFalse(Prose.is("Sharpness V", true));
    }
}
