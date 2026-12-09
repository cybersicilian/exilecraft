package com.cybersicilian.exile.rules.assembly;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssemblyRulesTest {
    private static final ForgeQuality R = ForgeQuality.ROUGH;
    private static final ForgeQuality P = ForgeQuality.PLAIN;
    private static final ForgeQuality F = ForgeQuality.FINE;
    private static final ForgeQuality S = ForgeQuality.SUPERIOR;
    private static final ForgeQuality M = ForgeQuality.MASTERWORK;

    @Test
    void seatTakesTheSway() {
        Fitting.Joint j = Fitting.strike(Fitting.Joint.fresh(3), Fitting.Side.MIDDLE, 0.0, false);
        assertTrue(j.seated());
        assertEquals(0, j.tilt());
        assertEquals(3, Fitting.strike(Fitting.Joint.fresh(3), Fitting.Side.MIDDLE, 1.0, false).tilt());
        assertEquals(-2, Fitting.strike(Fitting.Joint.fresh(3), Fitting.Side.LEFT, -0.6, false).tilt());
    }

    @Test
    void blowsPushAwayFromTheirSide() {
        Fitting.Joint seated = new Fitting.Joint(true, 2, 0, 3);
        assertEquals(1, Fitting.strike(seated, Fitting.Side.RIGHT, 0.0, false).tilt());
        assertEquals(3, Fitting.strike(seated, Fitting.Side.LEFT, 0.0, false).tilt());
        assertEquals(2, Fitting.strike(seated, Fitting.Side.MIDDLE, 0.0, false).tilt());
        assertEquals(1, Fitting.strike(seated, Fitting.Side.MIDDLE, 0.0, false).driven());
    }

    @Test
    void lateInTheSwayWobblesUnlessSteady() {
        Fitting.Joint seated = new Fitting.Joint(true, 0, 0, 3);
        assertEquals(1, Fitting.strike(seated, Fitting.Side.MIDDLE, 0.9, false).tilt());
        assertEquals(-1, Fitting.strike(seated, Fitting.Side.MIDDLE, -0.95, false).tilt());
        assertEquals(0, Fitting.strike(seated, Fitting.Side.MIDDLE, 0.9, true).tilt());
    }

    @Test
    void theLastDriveLocksAndAWorstSeatCanBeSaved() {
        Fitting.Joint j = Fitting.strike(Fitting.Joint.fresh(3), Fitting.Side.MIDDLE, 1.0, false);
        assertEquals(3, j.tilt());
        for (int i = 0; i < 3; i++) {
            assertFalse(j.locked());
            j = Fitting.strike(j, Fitting.Side.RIGHT, 0.0, false);
        }
        assertTrue(j.locked());
        assertEquals(0, j.tilt());
        assertEquals(M, Fitting.grade(j.tilt()));
        assertEquals(j, Fitting.strike(j, Fitting.Side.LEFT, 0.0, false));
    }

    @Test
    void leanCostsAGradePerStep() {
        assertEquals(M, Fitting.grade(0));
        assertEquals(S, Fitting.grade(-1));
        assertEquals(F, Fitting.grade(2));
        assertEquals(P, Fitting.grade(-3));
        assertEquals(R, Fitting.grade(4));
        assertEquals(R, Fitting.grade(9));
        assertEquals(2, Fitting.drivesFor(1));
    }

    @Test
    void swayIsPeriodic() {
        assertEquals(Fitting.sway(3, 7), Fitting.sway(3 + Fitting.SWAY_PERIOD, 7), 1e-9);
        assertEquals(0.0, Fitting.sway(0, 0), 1e-9);
        assertEquals(Fitting.Side.RIGHT, Fitting.Side.of(0.3));
        assertEquals(Fitting.Side.MIDDLE, Fitting.Side.of(-0.05));
        assertEquals(Fitting.Side.LEFT, Fitting.Side.of(-0.3));
    }

    @Test
    void toolGradeIsHalfPartsHalfFit() {
        assertEquals(M, ToolGrade.of(List.of(M, M, M), M));
        assertEquals(S, ToolGrade.of(List.of(M, M, S), S));
        assertEquals(M, ToolGrade.of(List.of(M, M, S), M));   // 3.67 and 4: 3.83 rounds up
        assertEquals(F, ToolGrade.of(List.of(M, M), R));        // a sloppy fit spoils good parts
        assertEquals(P, ToolGrade.of(List.of(P, P), P));
        assertEquals(S, ToolGrade.of(List.of(S, P), M));        // 2.5 and 4: 3.25
        assertEquals(F, ToolGrade.of(List.of(F), S));           // 2.5 rounds half down
        assertEquals(P, ToolGrade.of(List.of(), P));
        assertEquals(F, ToolGrade.ofParts(List.of(S, P)));
        assertEquals(P, ToolGrade.ofParts(List.of(F, P)));     // 1.5 rounds half down
        assertEquals(S, ToolGrade.ofParts(List.of(M, F)));
    }

    @Test
    void aSoftMalletTruesTheSeatButNotADrivenHead() {
        Fitting.Joint seated = Fitting.strike(Fitting.Joint.fresh(3), Fitting.Side.MIDDLE, 1.0, false);
        assertEquals(Fitting.SEAT_SWING, seated.tilt());
        Fitting.Joint tapped = Fitting.tap(seated);
        assertEquals(Fitting.SEAT_SWING - 1, tapped.tilt());
        assertEquals(0, tapped.driven(), "a tap drives nothing");
        Fitting.Joint straight = Fitting.tap(Fitting.tap(tapped));
        assertEquals(0, straight.tilt());
        assertFalse(Fitting.trues(straight), "a straight head needs no truing");
        assertEquals(straight, Fitting.tap(straight));
        Fitting.Joint driven = Fitting.strike(seated, Fitting.Side.MIDDLE, 0.0, false);
        assertFalse(Fitting.trues(driven), "once driven, only the hammer moves it");
        assertEquals(driven, Fitting.tap(driven));
        assertFalse(Fitting.trues(Fitting.Joint.fresh(3)), "nothing seated, nothing to true");
    }
}
