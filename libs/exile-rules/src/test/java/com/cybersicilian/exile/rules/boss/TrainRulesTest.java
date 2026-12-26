package com.cybersicilian.exile.rules.boss;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.boss.TrainRules.Coil;
import com.cybersicilian.exile.rules.boss.TrainRules.Cut;
import com.cybersicilian.exile.rules.boss.TrainRules.Fate;
import org.junit.jupiter.api.Test;

/** #3078: cut it short. A piece under twelve cars burns out; a longer one turns out a new head. */
class TrainRulesTest {
    @Test
    void aBendOrACoilExposesThePins() {
        assertFalse(TrainRules.open(Math.nextDown(10.0), false));
        assertTrue(TrainRules.open(10.0, false));
        assertTrue(TrainRules.open(0.0, true));
        assertFalse(TrainRules.open(0.0, false));
    }

    @Test
    void anAmberCutIsAlwaysABurnout() {
        for (int c = 0; c < 99; c++) {
            Cut cut = TrainRules.cut(100, c);
            assertEquals(TrainRules.amber(100, c), cut.rearFate() == Fate.STALLS, "coupling " + c);
        }
        assertFalse(TrainRules.amber(100, 87), "twelve cars behind it can dig");
        assertTrue(TrainRules.amber(100, 88), "eleven can't");
        assertTrue(TrainRules.amber(100, 98));
        Cut eleven = TrainRules.cut(100, 88);
        assertEquals(new Cut(89, 11, Fate.RUNS, Fate.STALLS), eleven);
        assertEquals(11, eleven.burning());
        assertEquals(1, eleven.trains());
        assertEquals(0.11, TrainRules.burnout(eleven.burning(), 4), 1.0E-9, "an amber cut of 11 cars is 11% of the bar");
    }

    @Test
    void aCutInTheMiddleMakesASecondTrain() {
        Cut cut = TrainRules.cut(100, 49);
        assertEquals(new Cut(50, 50, Fate.RUNS, Fate.TURNS_OUT), cut);
        assertEquals(0, cut.burning());
        assertEquals(2, cut.trains());
    }

    @Test
    void aCutRightBehindTheHeadStallsTheHeadAndTheRestTurnsOut() {
        Cut cut = TrainRules.cut(100, 4);
        assertEquals(new Cut(5, 95, Fate.STALLS, Fate.TURNS_OUT), cut);
        assertEquals(5, cut.burning());
        assertEquals(1, cut.trains());
    }

    @Test
    void aShortTrainCutAnywhereBurnsOutWhole() {
        Cut cut = TrainRules.cut(20, 9);
        assertEquals(new Cut(10, 10, Fate.STALLS, Fate.STALLS), cut);
        assertEquals(20, cut.burning());
        assertEquals(0, cut.trains());
        assertTrue(TrainRules.amber(12, 0), "a train of twelve is amber from its head back");
    }

    @Test
    void theAmberMovesForwardWithTheTail() {
        assertFalse(TrainRules.amber(100, 80));
        assertTrue(TrainRules.amber(89, 80), "after an eleven-car burnout the same coupling is in the amber stretch");
        assertThrows(IndexOutOfBoundsException.class, () -> TrainRules.cut(89, 88));
    }

    @Test
    void aloneEachCarCountsAQuarterMoreAndPinsStopGrowingPastFour() {
        assertEquals(0.1375, TrainRules.burnout(11, 1), 1.0E-9);
        assertEquals(30.0, TrainRules.pinHealth(1000.0, 1600.0), 1.0E-9, "3% of the bar for a small group");
        assertEquals(48.0, TrainRules.pinHealth(2400.0, 1600.0), 1.0E-9, "eight players' pins are four players'");
        assertEquals(2, TrainRules.lenses(1));
        assertEquals(3, TrainRules.lenses(4));
        assertEquals(5, TrainRules.lenses(8));
        assertEquals(60, TrainRules.doubleBreachDelay(1));
        assertEquals(40, TrainRules.doubleBreachDelay(3));
        assertEquals(24, TrainRules.breachTell(0));
        assertEquals(36, TrainRules.breachTell(6));
        assertEquals(36, TrainRules.breachTell(9), "six petals at most");
    }

    @Test
    void theCoilStartsOnceAtHalfAndRingsAsWideAsTheTrainIsLong() {
        assertFalse(TrainRules.coils(501.0, 1000.0, false));
        assertTrue(TrainRules.coils(500.0, 1000.0, false));
        assertFalse(TrainRules.coils(100.0, 1000.0, true), "it coils once");
        assertEquals(24.0, TrainRules.coilRadius(100), 0.2);
        assertEquals(14.0, TrainRules.coilRadius(60), 0.4);
        assertEquals(6.0, TrainRules.coilRadius(12), 1.0E-9, "never tighter than just outside its inner turn");
    }

    @Test
    void theCoilCirclesOnceThenDrawsInToItsInnerTurn() {
        Coil coil = new Coil(10.0, -5.0, 100, 0.0, 0.5);
        double ring = coil.ring();
        int lap = (int) Math.ceil(2.0 * Math.PI * ring / 0.5);
        double[] last = null;
        for (int i = 0; i < lap; i++) {
            double[] at = coil.step();
            assertEquals(ring, Math.hypot(at[0] - 10.0, at[1] + 5.0), 1.0E-6, "it holds the ring for one lap");
            if (last != null) assertEquals(0.5, Math.hypot(at[0] - last[0], at[1] - last[1]), 0.01, "at its ground speed");
            last = at;
        }
        assertFalse(coil.drawing());
        double before = coil.radius();
        for (int i = 0; i < TrainRules.COIL_DRAW_TICKS; i++) {
            coil.step();
            assertTrue(coil.radius() <= before + 1.0E-9, "the spiral only tightens");
            before = coil.radius();
        }
        assertTrue(coil.drawing());
        assertTrue(coil.closed());
        assertEquals(TrainRules.COIL_INNER, coil.radius(), 1.0E-9);
        double[] at = coil.step();
        assertEquals(TrainRules.COIL_INNER, Math.hypot(at[0] - 10.0, at[1] + 5.0), 1.0E-6, "and holds there");
    }
}
