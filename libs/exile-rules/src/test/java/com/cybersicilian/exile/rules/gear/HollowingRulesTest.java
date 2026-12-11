package com.cybersicilian.exile.rules.gear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.gear.HollowingRules.Outcome;
import com.cybersicilian.exile.rules.gear.HollowingRules.Table;
import java.util.EnumSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HollowingRulesTest {
    @Test
    void parsesDataTableAndRollsAllFourOutcomes() {
        String json = """
                {
                  "overcap_bonus": 0.30,
                  "max_sockets": 5,
                  "outcomes": {
                    "overcap": 30,
                    "add_socket": 20,
                    "strip_affix": 25,
                    "sealed": 25
                  }
                }
                """;
        Table t = HollowingRules.parse(json);
        assertEquals(0.30f, t.overcapBonus(), 1e-6);
        assertEquals(5, t.maxSockets());
        assertEquals(30, t.weight(Outcome.OVERCAP));
        assertEquals(20, t.weight(Outcome.ADD_SOCKET));
        assertEquals(25, t.weight(Outcome.STRIP_AFFIX));
        assertEquals(25, t.weight(Outcome.SEALED));

        EnumSet<Outcome> seen = EnumSet.noneOf(Outcome.class);
        for (int i = 0; i < 100; i++) seen.add(t.roll(i / 100.0, true, 1));
        assertEquals(EnumSet.allOf(Outcome.class), seen);
    }

    @Test
    void skipsIneligibleOutcomesWhenAtSocketCapOrWithoutAffixes() {
        Table t = Table.DEFAULT;
        for (int i = 0; i < 100; i++) {
            Outcome atCap = t.roll(i / 100.0, true, t.maxSockets());
            assertFalse(atCap == Outcome.ADD_SOCKET, "should not add socket past cap");
            Outcome noAffix = t.roll(i / 100.0, false, 0);
            assertTrue(noAffix == Outcome.ADD_SOCKET || noAffix == Outcome.SEALED);
        }
        Table empty = new Table(Map.of(Outcome.OVERCAP, 0, Outcome.ADD_SOCKET, 0, Outcome.STRIP_AFFIX, 0, Outcome.SEALED, 0), 0.25f, 4);
        assertEquals(Outcome.SEALED, empty.roll(0.5, true, 0));
    }
}
