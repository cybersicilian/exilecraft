package com.cybersicilian.exile.rules.command;

import com.cybersicilian.exile.rules.command.StreetPlan.Lot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StreetPlanTest {
    @Test void draggingBothWaysRetainsAnAlleyAndMatchesTheRotatedFootprints() {
        Lot start = new Lot(-12, 7);
        assertEquals(List.of(start), StreetPlan.draw(8, 5, 0, start, start).lots());
        assertEquals(List.of(start, new Lot(-2, 7), new Lot(8, 7)),
                StreetPlan.draw(8, 5, 0, start, new Lot(8, 10)).lots());
        assertEquals(List.of(start, new Lot(-19, 7), new Lot(-26, 7)),
                StreetPlan.draw(8, 5, 1, start, new Lot(-27, 3)).lots());
        assertEquals(List.of(start, new Lot(-12, -3), new Lot(-12, -13)),
                StreetPlan.draw(8, 5, 3, start, new Lot(-10, -14)).lots());
        assertEquals(List.of(start, new Lot(-12, 14)),
                StreetPlan.draw(8, 5, 2, start, new Lot(-11, 20)).lots());
    }

    @Test void theWholeStreetMustFitBeforeTheFirstLotCanBeIssued() {
        var street = StreetPlan.draw(8, 7, 0, new Lot(0, 0), new Lot(70, 0));
        assertFalse(street.tooLong());
        assertEquals(8, street.survey(Optional::of).orElseThrow().size());
        assertTrue(street.survey(p -> p.x() == 60 ? Optional.empty() : Optional.of(p)).isEmpty());
        var longLine = StreetPlan.draw(8, 7, 0, new Lot(Integer.MIN_VALUE, 0), new Lot(Integer.MAX_VALUE, 0));
        assertTrue(longLine.tooLong());
        assertTrue(longLine.survey(p -> { throw new AssertionError("Out of range"); }).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> StreetPlan.draw(0, 10, 0, new Lot(0, 0), new Lot(0, 0)));
    }

    @Test void thePreviewNeverOverlapsEvenForEvenWidthsAndNegativeCoordinates() {
        for (int w = 1; w <= 36; w++) for (int d = 1; d <= 36; d++)
            for (int r = 0; r < 4; r++) for (Lot end : List.of(new Lot(-97, 8), new Lot(33, 108))) {
                var plan = StreetPlan.draw(w, d, r, new Lot(-23, -19), end);
                assertTrue(plan.lots().size() <= StreetPlan.LIMIT);
                for (int i = 1; i < plan.lots().size(); i++) {
                    int dx = Math.abs(plan.lots().get(i).x() - plan.lots().get(i - 1).x());
                    int dz = Math.abs(plan.lots().get(i).z() - plan.lots().get(i - 1).z());
                    assertTrue(dx == plan.width() + StreetPlan.ALLEY && dz == 0
                            || dz == plan.depth() + StreetPlan.ALLEY && dx == 0);
                }
            }
    }
}
