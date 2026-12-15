package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.boss.Tempered.Form;
import com.cybersicilian.exile.rules.boss.Tempered.Lodestar;
import com.cybersicilian.exile.rules.boss.Tempered.Plating;
import org.junit.jupiter.api.Test;

/**
 * #3380: a beaten boss returns Starborn once the Seal is broken, with one new move and plates off its broken parts.
 * #3509: the plates cannot be farmed from a shrine that resets, the Recurrence meets the returned form, and the plate
 * is armour plating too.
 */
class TemperedTest {
    @Test
    void returnsOnlyAfterTheSealAndOnlyIfBeaten() {
        assertEquals(Form.BASE, Tempered.wakes(false, false));
        assertEquals(Form.BASE, Tempered.wakes(false, true), "beaten, but the Seal holds");
        assertEquals(Form.BASE, Tempered.wakes(true, false), "the Seal is broken, but it was never beaten");
        assertEquals(Form.STARBORN, Tempered.wakes(true, true));
        assertTrue(Tempered.returns(true, true));
    }

    @Test
    void aTrialKeepsTheTwoFormsApart() {
        assertEquals("mossback_engine", Tempered.trialId("mossback_engine", Form.BASE));
        assertEquals("mossback_engine_starborn", Tempered.trialId("mossback_engine", Form.STARBORN));
        assertEquals(Form.STARBORN, Tempered.formOf("mossback_engine_starborn"));
        assertEquals(Form.BASE, Tempered.formOf("mossback_engine"));
        assertEquals(Form.BASE, Tempered.formOf("_starborn"), "a suffix with no boss names no form");
        assertEquals("mossback_engine", Tempered.bossOf("mossback_engine_starborn"));
        assertEquals("gale_orrery", Tempered.bossOf("gale_orrery"));
        assertEquals(Form.STARBORN, Form.byId("Starborn").orElseThrow());
        assertTrue(Form.byId("tempered").isEmpty());
        assertTrue(Form.byId(null).isEmpty());
    }

    @Test
    void itComesBackInTheSealsBand() {
        int[] home = Scaling.ACT_BANDS[3], seal = Scaling.ACT_BANDS[Tempered.SEAL_ACT];
        assertEquals(seal[0], Tempered.level(home[0], 3), "the bottom of its band is the bottom of the Seal's");
        assertEquals(seal[1], Tempered.level(home[1], 3), "the top of its band is the top of the Seal's");
        int mid = Tempered.level(3);
        assertTrue(mid > seal[0] && mid < seal[1], "unleveled, it returns in the middle of the Seal's band: " + mid);
        assertEquals(700, Tempered.level(700, 8), "a boss of the Seal's own act keeps its level");
        assertEquals(900, Tempered.level(900, 10), "and so does a later one");
    }

    @Test
    void eachBrokenPartPaysOnePlateOnce() {
        assertEquals(1, Tempered.plates(Form.STARBORN, false, false, true));
        assertEquals(0, Tempered.plates(Form.STARBORN, true, false, true), "a regrown leg broken again pays nothing");
        assertEquals(0, Tempered.plates(Form.BASE, false, false, true), "the form you first beat drops no Starborn part");
        assertEquals(0, Tempered.plates(Form.STARBORN, false, true, true), "the Recurrence's bosses drop nothing");
    }

    /** #3509: a shrine that resets wakes a new Engine, and its legs must not pay again at every crank. */
    @Test
    void aResetShrineCannotFarmPlates() {
        long first = 5000L;
        assertTrue(Tempered.rested(first, -1L), "a part that never paid is rested");
        assertEquals(0, Tempered.plates(Form.STARBORN, false, false, Tempered.rested(first + 200, first)),
                "a new Engine's leg paid again minutes after the last one's");
        assertEquals(0, Tempered.plates(Form.STARBORN, false, false, Tempered.rested(first + Tempered.PLATE_REST - 1, first)));
        assertEquals(1, Tempered.plates(Form.STARBORN, false, false, Tempered.rested(first + Tempered.PLATE_REST, first)),
                "a day of world time on, the part pays again");
        assertFalse(Tempered.rested(first - 10, first), "a clock run backwards does not pay");
        assertEquals(24000L, Tempered.PLATE_REST, "the rest is one day of world time");
    }

    @Test
    void theRecurrenceMeetsTheReturnedFormAndStillPaysNothing() {
        assertEquals(Form.STARBORN, Tempered.recurs(true), "the Mossback rung is Starborn");
        assertEquals(Form.BASE, Tempered.recurs(false), "a rung with no returned form is the boss as it was");
        assertEquals(0, Tempered.plates(Tempered.recurs(true), false, true, true), "and its broken legs drop no plate");
    }

    @Test
    void thePlatingDrawsWhatSeesASneakingWearer() {
        assertEquals(Plating.PULL, Plating.pull(6.0, true, 0.0), 1e-9);
        assertEquals(0.0, Plating.pull(6.0, false, 0.0), "a foe behind a wall is not drawn");
        assertEquals(0.0, Plating.pull(Plating.REACH + 0.1, true, 0.0), "past its reach");
        assertEquals(0.0, Plating.pull(Plating.HELD, true, 0.0), "already at arm's length");
        assertEquals(0.05, Plating.pull(Plating.HELD + 0.05, true, 0.0), 1e-9, "the last step stops at arm's length");
        assertEquals(0.0, Plating.pull(6.0, true, 1.0), "a boss that cannot be shoved is not drawn");
        assertEquals(Plating.PULL / 2, Plating.pull(6.0, true, 0.5), 1e-9);
        assertEquals(Plating.PULL, Plating.pull(6.0, true, -0.5), 1e-9, "a negative resistance draws no harder");
        assertTrue(Plating.PULL < Lodestar.PULL && Plating.REACH < Lodestar.REACH, "the plate is less than the heart it came off");
    }

    @Test
    void theDrawNeverSlowsAFoe() {
        assertEquals(Plating.PULL, Plating.add(Plating.PULL, 0.0), 1e-9, "a foe standing is set walking in");
        assertEquals(Plating.PULL + 0.2, Plating.add(Plating.PULL, -0.2), 1e-9, "a foe backing off is turned round");
        assertEquals(0.0, Plating.add(Plating.PULL, 0.3), "a foe charging faster than the draw keeps its speed");
        assertEquals(0.0, Plating.add(0.0, -0.2), "no draw, nothing added");
    }

    @Test
    void theLodestarDrawsOnlyWhatTheHeartSees() {
        assertEquals(Lodestar.PULL, Lodestar.pull(10.0, false), 1e-9);
        assertEquals(0.0, Lodestar.pull(10.0, true), "behind a pier nothing draws you");
        assertEquals(0.0, Lodestar.pull(Lodestar.REACH + 0.1, false), "past its reach");
        assertEquals(0.0, Lodestar.pull(Lodestar.HELD, false), "against the shell already");
        assertEquals(0.1, Lodestar.pull(Lodestar.HELD + 0.1, false), 1e-9, "the last step stops at the shell");
    }

    @Test
    void theDrawFollowsItsTell() {
        assertFalse(Lodestar.drawing(0));
        assertFalse(Lodestar.drawing(Lodestar.TELL - 1), "the rings show before anyone is drawn");
        assertTrue(Lodestar.drawing(Lodestar.TELL));
        assertTrue(Lodestar.drawing(Lodestar.TELL + Lodestar.DRAW - 1));
        assertFalse(Lodestar.drawing(Lodestar.TELL + Lodestar.DRAW));
        assertTrue(Lodestar.TELL >= 20, "the rung's least tell is 20 ticks");
    }

    @Test
    void standingInTheOpenEndsInTheFlare() {
        assertTrue(Lodestar.flared(Lodestar.drawnTo(Lodestar.REACH)), "from the edge of its sight you are drawn into the flare");
        assertTrue(Lodestar.flared(Lodestar.drawnTo(8.0)));
        assertEquals(Lodestar.HELD, Lodestar.drawnTo(6.0), 1e-9, "and no nearer than the shell");
        assertFalse(Lodestar.flared(Lodestar.REACH), "a body the heart never drew stays out of it");
        assertTrue(Lodestar.flared(Lodestar.RING));
        assertFalse(Lodestar.flared(Lodestar.RING + 0.01));
    }
}
