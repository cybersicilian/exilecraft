package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.boss.Tempered.Form;
import com.cybersicilian.exile.rules.boss.Tempered.Lodestar;
import org.junit.jupiter.api.Test;

/** #3380: a beaten boss returns Starborn once the Seal is broken, with one new move and plates off its broken parts. */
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
        assertEquals(1, Tempered.plates(Form.STARBORN, false, false));
        assertEquals(0, Tempered.plates(Form.STARBORN, true, false), "a regrown leg broken again pays nothing");
        assertEquals(0, Tempered.plates(Form.BASE, false, false), "the form you first beat drops no Starborn part");
        assertEquals(0, Tempered.plates(Form.STARBORN, false, true), "the Recurrence's bosses drop nothing");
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
