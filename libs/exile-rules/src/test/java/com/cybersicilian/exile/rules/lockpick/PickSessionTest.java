package com.cybersicilian.exile.rules.lockpick;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.lockpick.PickSession.Feel;
import java.util.function.DoubleSupplier;
import org.junit.jupiter.api.Test;

class PickSessionTest {
    private static final DoubleSupplier NEVER = () -> 0.999;
    private static final DoubleSupplier ALWAYS = () -> 0.0;

    private static PickSession session(LockTier tier, long seed) {
        return PickSession.of(seed, LockRules.difficulty(tier, 0, 0));
    }

    /** Lifts the binding pin home, as a picker who knows the lock would; returns the last feel. */
    private static Feel liftHome(PickSession s, DoubleSupplier roll) {
        int pin = s.binding();
        Feel f;
        do f = s.lift(pin, roll); while (f == Feel.STIFF || f == Feel.FALSE_SET);
        return f;
    }

    @Test
    void theSameLockAlwaysHasTheSamePins() {
        PickSession a = session(LockTier.BRASS, 42), b = session(LockTier.BRASS, 42);
        for (int i = 0; i < a.pins(); i++) assertEquals(a.height(i), b.height(i));
        assertEquals(a.binding(), b.binding());
    }

    @Test
    void anIronLockOpensToAPickerWhoKnowsIt() {
        PickSession s = session(LockTier.IRON, 7);
        assertEquals(3, s.pins());
        assertEquals(Feel.CLICK, liftHome(s, ALWAYS), "iron never oversets");
        assertEquals(Feel.CLICK, liftHome(s, ALWAYS));
        assertEquals(Feel.OPEN, liftHome(s, ALWAYS));
        assertTrue(s.open());
        assertEquals(0, s.drops());
    }

    @Test
    void aPinThatDoesNotBindSpringsBackAndCostsTension() {
        PickSession s = session(LockTier.BRASS, 3);
        int other = (s.binding() + 1) % s.pins();
        int before = s.tension();
        assertEquals(Feel.SPRING, s.lift(other, NEVER));
        assertEquals(before - 1, s.tension());
        assertEquals(0, s.lifts()[other]);
    }

    @Test
    void featherTouchSpringsCostNothing() {
        PickSession s = PickSession.of(3, LockRules.difficulty(LockTier.BRASS, 0, 0).withFreeSprings());
        int other = (s.binding() + 1) % s.pins();
        int before = s.tension();
        for (int i = 0; i < 50; i++) assertEquals(Feel.SPRING, s.lift(other, NEVER));
        assertEquals(before, s.tension());
    }

    @Test
    void aSetPinCostsNothingMore() {
        PickSession s = session(LockTier.IRON, 11);
        int first = s.binding();
        liftHome(s, NEVER);
        int before = s.tension();
        assertEquals(Feel.ALREADY_SET, s.lift(first, NEVER));
        assertEquals(before, s.tension());
        assertTrue(s.looksSet()[first]);
    }

    @Test
    void runningOutOfTensionDropsEveryPin() {
        PickSession s = session(LockTier.IRON, 5);
        int other = (s.binding() + 1) % s.pins();
        Feel last = null;
        for (int i = 0; i < s.difficulty().tension(); i++) last = s.lift(other, NEVER);
        assertEquals(Feel.SLIP, last);
        assertEquals(1, s.drops());
        assertEquals(s.difficulty().tension(), s.tension(), "tension is full again for the next try");
        assertEquals(1, LockRules.wear(LockTier.IRON, last));
        assertEquals(0, LockRules.wear(LockTier.IRON, Feel.CLICK));
    }

    @Test
    void brassWorstLayoutFitsTheStartingBudgetButNotEighteenOrNineteenLifts() {
        assertEquals(20, LockRules.difficulty(LockTier.BRASS, 0, 0).tension());
        assertTrue(LockTier.BRASS.tension >= LockTier.BRASS.pins * LockTier.BRASS.maxHeight);
        for (int budget = 18; budget <= 20; budget++) {
            LockRules.Difficulty difficulty = new LockRules.Difficulty(LockTier.BRASS, budget, 0.2, false);
            for (boolean feather : new boolean[] {false, true}) {
                PickSession s = PickSession.of(35L, feather ? difficulty.withFreeSprings() : difficulty);
                for (int pin = 0; pin < s.pins(); pin++) assertEquals(4, s.height(pin));
                Feel last = null;
                for (int lift = 0; lift < budget; lift++) last = s.lift(s.binding(), NEVER);
                assertEquals(budget == 20 ? Feel.OPEN : Feel.SLIP, last);
                assertEquals(budget == 20 ? 0 : 1, s.drops());
            }
        }
    }

    @Test
    void worstBrassLayoutStillPunishesLoosePinsAndOversets() {
        PickSession loose = session(LockTier.BRASS, 35L);
        int other = (loose.binding() + 1) % loose.pins();
        assertEquals(Feel.SPRING, loose.lift(other, NEVER));
        Feel last = null;
        for (int lift = 1; lift < 20; lift++) last = loose.lift(loose.binding(), NEVER);
        assertEquals(Feel.SLIP, last);
        assertEquals(1, loose.drops());

        PickSession feather = PickSession.of(35L, LockRules.difficulty(LockTier.BRASS, 0, 0).withFreeSprings());
        assertEquals(Feel.SPRING, feather.lift((feather.binding() + 1) % feather.pins(), NEVER));
        for (int lift = 0; lift < 20; lift++) last = feather.lift(feather.binding(), NEVER);
        assertEquals(Feel.OPEN, last);
        assertEquals(0, feather.drops());

        PickSession overset = session(LockTier.BRASS, 35L);
        assertEquals(Feel.OVERSET, liftHome(overset, ALWAYS));
        assertEquals(1, overset.drops());
        assertEquals(LockTier.BRASS.wear, LockRules.wear(LockTier.BRASS, Feel.OVERSET));
    }

    @Test
    void brassOversetsWhenTheOddsSaySo() {
        PickSession s = session(LockTier.BRASS, 9);
        assertEquals(Feel.OVERSET, liftHome(s, ALWAYS));
        assertEquals(1, s.drops());
        for (int lift : s.lifts()) assertEquals(0, lift);
    }

    @Test
    void steelSpoolsGiveAFalseSetThatFeelsLikeAClick() {
        boolean seen = false;
        for (long seed = 0; seed < 20 && !seen; seed++) {
            PickSession s = PickSession.of(seed, LockRules.difficulty(LockTier.STEEL, 2, 1));
            while (!s.open()) {
                int pin = s.binding();
                Feel f = s.lift(pin, NEVER);
                if (f == Feel.FALSE_SET) {
                    seen = true;
                    assertTrue(s.spool(pin));
                    assertEquals(Feel.CLICK, f.felt());
                    assertTrue(s.looksSet()[pin], "a false set looks home");
                    assertEquals(pin, s.binding(), "but the spool still binds");
                }
            }
        }
        assertTrue(seen);
    }

    @Test
    void eachSteelLockHasItsSpools() {
        PickSession s = session(LockTier.STEEL, 1);
        int spools = 0;
        for (int i = 0; i < s.pins(); i++) if (s.spool(i)) {
            spools++;
            assertTrue(s.height(i) >= 2);
        }
        assertEquals(LockTier.STEEL.spools, spools);
    }

    @Test
    void liftingAPinThatIsNotThereIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> session(LockTier.IRON, 1).lift(3, NEVER));
    }
}
