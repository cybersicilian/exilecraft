package com.cybersicilian.exile_scp.stalker;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** EX-006 Stalker's two judgements: lit ground and being watched. */
class StalkerRulesTest {
    @Test
    void torchlightIsLitAndDuskIsNot() {
        assertTrue(StalkerRules.lit(14));
        assertTrue(StalkerRules.lit(StalkerRules.LIT));
        assertFalse(StalkerRules.lit(StalkerRules.LIT - 1));
        assertFalse(StalkerRules.lit(0));
    }

    @Test
    void lookingStraightAtItWatchesAndLookingAwayDoesNot() {
        assertTrue(StalkerRules.watched(0, 0, 1, 0, 0, 10));
        assertTrue(StalkerRules.watched(0, 0, 1, 1, 0, 10));     // a little off the look
        assertFalse(StalkerRules.watched(0, 0, 1, 10, 0, 1));    // to the side
        assertFalse(StalkerRules.watched(0, 0, 1, 0, 0, -10));   // behind
    }
}
