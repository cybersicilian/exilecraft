package com.cybersicilian.exile.rules.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LineageTest {
    @Test
    void threeRungsMakeALineage() {
        assertFalse(Lineage.spans(List.of(1, 1, 2)), "two rungs, three parts");
        assertTrue(Lineage.spans(List.of(1, 4, 9)));
        assertEquals(3, Lineage.rungs(List.of(9, 1, 4, 4)));
    }

    @Test
    void theKeepersAnswerInTurn() {
        assertEquals(0, Lineage.keeper(0, 3));
        assertEquals(2, Lineage.keeper(2, 3));
        assertEquals(0, Lineage.keeper(3, 3), "the round starts again");
    }

    @Test
    void theEchoFadesRoundTheTurnAndNeverBelowTheFloor() {
        assertEquals(0.5, Lineage.share(0, 3), 1e-9);
        assertEquals(0.375, Lineage.share(1, 3), 1e-9);
        assertEquals(0.5, Lineage.share(3, 3), 1e-9);
        assertEquals(Lineage.FLOOR, Lineage.share(5, 6), 1e-9);
    }

    @Test
    void strengthLandsTheShare() {
        double s = Lineage.strength(0.5);
        assertEquals(0.5, 0.2 + 0.8 * s * s, 1e-9);
        assertEquals(0.0, Lineage.strength(0.2), 1e-9);
        assertEquals(1.0, Lineage.strength(1.0), 1e-9);
    }
}
