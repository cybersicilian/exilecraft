package com.cybersicilian.exile.rules.combat;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.combat.ParryWindow.Outcome;
import org.junit.jupiter.api.Test;

/** #731: a guard raised 0 to 10 ticks before the impact parries, held longer blocks, none (or turned away) is hit. */
class ParryWindowTest {
    private static final long IMPACT = 1_000;

    @Test
    void raisedWithinTheWindowParries() {
        for (int before = 0; before <= ParryWindow.WINDOW; before++) {
            assertSame(Outcome.PARRY, ParryWindow.judge(IMPACT - before, IMPACT, true, true), before + " ticks before");
        }
    }

    @Test
    void heldLongerBlocks() {
        assertSame(Outcome.BLOCK, ParryWindow.judge(IMPACT - ParryWindow.WINDOW - 1, IMPACT, true, true));
        assertSame(Outcome.BLOCK, ParryWindow.judge(IMPACT - 400, IMPACT, true, true));
        assertSame(Outcome.BLOCK, ParryWindow.judge(ParryWindow.NEVER, IMPACT, true, true), "up since before we watched");
    }

    @Test
    void noGuardOrTurnedAwayIsHit() {
        assertSame(Outcome.HIT, ParryWindow.judge(IMPACT - 3, IMPACT, false, true));
        assertSame(Outcome.HIT, ParryWindow.judge(IMPACT - 3, IMPACT, true, false));
    }

    @Test
    void theFlashFallsInsideTheWindowEvenWithPing() {
        assertTrue(ParryWindow.FLASH_LEAD <= ParryWindow.WINDOW);
        assertSame(Outcome.PARRY, ParryWindow.judge(IMPACT - ParryWindow.FLASH_LEAD + 2, IMPACT, true, true),
                "raised on the flash, seen 2 ticks late");
        assertTrue(ParryWindow.early(IMPACT - ParryWindow.FLASH_LEAD - 1, IMPACT));
        assertFalse(ParryWindow.early(IMPACT - ParryWindow.FLASH_LEAD, IMPACT));
        assertFalse(ParryWindow.early(ParryWindow.NEVER, IMPACT));
    }

    @Test
    void damageByOutcome() {
        assertEquals(0, ParryWindow.damage(Outcome.PARRY, 0.3, 0.15));
        assertEquals(0.15, ParryWindow.damage(Outcome.BLOCK, 0.3, 0.15));
        assertEquals(0.3, ParryWindow.damage(Outcome.HIT, 0.3, 0.15));
    }

    @Test
    void facingIsWithinAQuarterTurn() {
        assertTrue(ParryWindow.faces(0, 1, 0.2, 1));
        assertTrue(ParryWindow.faces(0, 1, 1, 0.01));
        assertFalse(ParryWindow.faces(0, 1, 1, 0));
        assertFalse(ParryWindow.faces(0, 1, 0, -1));
    }
}
