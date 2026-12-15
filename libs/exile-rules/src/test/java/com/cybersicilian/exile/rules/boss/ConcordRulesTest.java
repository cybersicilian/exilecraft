package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.ConcordRules.Coupling;
import com.cybersicilian.exile.rules.boss.ConcordRules.Couplings;
import com.cybersicilian.exile.rules.boss.ConcordRules.Engine;
import com.cybersicilian.exile.rules.boss.ConcordRules.Lever;
import com.cybersicilian.exile.rules.boss.ConcordRules.Quarry;
import com.cybersicilian.exile.rules.boss.ConcordRules.State;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** #2074: uncouple it. Each coupling springs by its own lever, and each locked one covers another engine. */
class ConcordRulesTest {
    private static Couplings whole(boolean dissonant) {
        return new Couplings(EnumSet.allOf(Engine.class), dissonant);
    }

    private static void run(Couplings c, int ticks) {
        for (int i = 0; i < ticks; i++) c.tick();
    }

    @Test
    void eachCouplingSpringsOnlyByItsOwnLever() {
        Couplings c = whole(false);
        assertTrue(c.pull(Lever.STALL));
        assertEquals(State.SPRUNG, c.state(Coupling.PERCH));
        assertEquals(State.LOCKED, c.state(Coupling.REINS));
        assertEquals(State.LOCKED, c.state(Coupling.BEDPLATE));
        assertFalse(c.pull(Lever.STALL), "a sprung perch does not spring again");
        assertTrue(c.pull(Lever.KNOT));
        assertEquals(State.SPRUNG, c.state(Coupling.REINS));
        assertEquals(State.LOCKED, c.state(Coupling.BEDPLATE));
    }

    @Test
    void lockedReinsCheckTheLungeSoTheBedplateCannotSpring() {
        Couplings c = whole(false);
        assertEquals(24.0, c.lungeReach(30.0), 1.0E-9);
        assertFalse(c.canStretch());
        assertFalse(c.pull(Lever.OVERREACH));
        assertFalse(c.boltsBare(), "the worm never stretched");
        assertFalse(c.hitBolts(1.0));
        assertTrue(c.pull(Lever.KNOT));
        assertEquals(30.0, c.lungeReach(30.0), 1.0E-9);
        assertFalse(c.pull(Lever.OVERREACH), "an overreach bares the bolts; blows shear them");
        assertTrue(c.boltsBare());
        assertFalse(c.hitBolts(0.01));
        assertTrue(c.hitBolts(0.01));
        assertEquals(State.SPRUNG, c.state(Coupling.BEDPLATE));
        assertFalse(c.carried());
    }

    @Test
    void withThePerchOutTheWormTakesTheWarmestThing() {
        Couplings c = whole(false);
        assertEquals(Quarry.MARK, c.lungeQuarry());
        c.pull(Lever.STALL);
        assertEquals(Quarry.WARMEST, c.lungeQuarry());
        assertFalse(c.attacks(Engine.HARRIER));
        assertTrue(c.attacks(Engine.FOREMAN));
        assertEquals(ConcordRules.WEAK, c.weak(Engine.HARRIER), 1.0E-9);
        assertEquals(1.0, c.weak(Engine.LEVIATHAN), 1.0E-9);
        run(c, ConcordRules.SPRUNG_TICKS);
        assertEquals(State.RELOCKING, c.state(Coupling.PERCH));
        assertEquals(1.0, c.weak(Engine.HARRIER), 1.0E-9);
        run(c, ConcordRules.RELOCK_TICKS);
        assertEquals(State.LOCKED, c.state(Coupling.PERCH));
        assertEquals(Quarry.MARK, c.lungeQuarry());
    }

    @Test
    void aCouplingSprungThreeTimesGoesCold() {
        Couplings c = whole(false);
        for (int i = 0; i < ConcordRules.COLD_AFTER; i++) {
            assertTrue(c.pull(Lever.STALL), "spring " + i);
            run(c, ConcordRules.SPRUNG_TICKS + ConcordRules.RELOCK_TICKS);
        }
        assertEquals(State.COLD, c.state(Coupling.PERCH));
        assertTrue(c.holds(Coupling.PERCH));
        assertFalse(c.lit(Coupling.PERCH));
        assertFalse(c.pull(Lever.STALL), "a cold coupling does not spring");
        run(c, ConcordRules.WARM_TICKS + 10);
        assertEquals(State.COLD, c.state(Coupling.PERCH), "it stays cold for the phase");

        Couplings d = whole(true);
        for (int i = 0; i < ConcordRules.COLD_AFTER; i++) {
            d.pull(Lever.STALL);
            run(d, ConcordRules.SPRUNG_TICKS + ConcordRules.RELOCK_TICKS);
        }
        assertEquals(State.COLD, d.state(Coupling.PERCH));
        run(d, ConcordRules.WARM_TICKS);
        assertEquals(State.LOCKED, d.state(Coupling.PERCH), "Dissonant warms it");
        assertTrue(d.pull(Lever.STALL));
    }

    @Test
    void allThreeSprungHangsItOpen() {
        Couplings c = whole(false);
        c.pull(Lever.STALL);
        c.pull(Lever.KNOT);
        assertFalse(c.hanging());
        c.pull(Lever.OVERREACH);
        assertTrue(c.hitBolts(ConcordRules.BOLT_SHARE));
        assertTrue(c.allSprung() && c.hanging() && c.hungOpen());
        assertEquals(ConcordRules.HANGING, c.weak(Engine.FOREMAN), 1.0E-9);
        run(c, ConcordRules.OPEN_TICKS);
        assertFalse(c.hanging());
        assertTrue(c.hungOpen());
        assertTrue(ConcordRules.splits(0.69, c.hungOpen()), "the Split comes early under 70%");
        assertFalse(ConcordRules.splits(0.69, false));
        assertFalse(ConcordRules.splits(0.75, true));
        assertTrue(ConcordRules.splits(0.6, false));
    }

    @Test
    void theSplitHandsTheBarOutInEqualShares() {
        assertEquals(0.2, ConcordRules.share(0.6, 3), 1.0E-9);
        assertEquals(0.0, ConcordRules.share(0.6, 0), 1.0E-9);
    }

    @Test
    void anEngineKeptOutNeverJoinsPhaseThree() {
        Set<Engine> none = EnumSet.noneOf(Engine.class);
        Set<Engine> in = ConcordRules.reaches(none, true, false, false);
        assertEquals(EnumSet.of(Engine.LEVIATHAN, Engine.FOREMAN), in);
        assertTrue(ConcordRules.couples(in));
        assertEquals(EnumSet.of(Coupling.REINS, Coupling.BEDPLATE), ConcordRules.couplings(in));
        Couplings c = new Couplings(in, false);
        assertFalse(c.has(Coupling.PERCH));
        assertFalse(c.pull(Lever.STALL));
        assertEquals(Quarry.WARMEST, c.lungeQuarry(), "nothing sees for it");
        assertEquals(1.25, ConcordRules.missingBonus(1), 1.0E-9);

        Set<Engine> noCrane = ConcordRules.reaches(none, false, true, false);
        assertFalse(ConcordRules.couples(noCrane), "the worm and the Harrier have no coupling between them");
        Set<Engine> spent = ConcordRules.reaches(EnumSet.of(Engine.LEVIATHAN), false, false, false);
        assertEquals(EnumSet.of(Coupling.PERCH), ConcordRules.couplings(spent));
        Set<Engine> last = ConcordRules.reaches(EnumSet.of(Engine.FOREMAN), true, false, false);
        assertEquals(EnumSet.of(Engine.LEVIATHAN), last);
        assertFalse(ConcordRules.couples(last), "the last engine standing fights alone");
        assertEquals(1.5, ConcordRules.missingBonus(2), 1.0E-9);
    }

    @Test
    void dissonantRecouplesTwice() {
        assertTrue(ConcordRules.recouples(0.3, false, 0));
        assertFalse(ConcordRules.recouples(0.31, false, 0));
        assertFalse(ConcordRules.recouples(0.1, false, 1));
        assertTrue(ConcordRules.recouples(0.45, true, 0));
        assertFalse(ConcordRules.recouples(0.3, true, 1));
        assertTrue(ConcordRules.recouples(0.2, true, 1));
        assertFalse(ConcordRules.recouples(0.1, true, 2));
        assertEquals(2, ConcordRules.marks(8));
        assertEquals(1, ConcordRules.marks(4));
        assertEquals(ConcordRules.SORTIE_SOLO, ConcordRules.sortieEvery(1));
    }
}
