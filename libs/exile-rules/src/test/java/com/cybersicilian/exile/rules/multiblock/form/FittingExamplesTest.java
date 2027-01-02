package com.cybersicilian.exile.rules.multiblock.form;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Mount;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FittingExamplesTest {
    private static final Mount A = new Mount("panel", List.of(1, 0, 0), List.of(0, -1));
    private static final Mount B = new Mount("panel", List.of(1, 0, 0), List.of(0, 1));

    private static InterfacePlan plan(String row, boolean accepts, List<List<Integer>> mask) {
        return new InterfacePlan("C", List.of(List.of(row)), "F", List.of(), Map.of(),
                InterfacePlan.GRADES, mask, Map.of(), List.of(List.of(A), List.of(B)),
                List.of(), Map.of(), List.of(), accepts ? Set.of("panel", "signal") : Set.of("panel"),
                null, List.of(), "primitive");
    }

    @Test void reservedServiceLaneMustReachOpenAirAndNeverAdmitsAFitting() {
        var lane = List.of(List.of(0, 0, 2, 0, -1));
        var open = service(List.of(" C ", "   ", "F F"), lane);
        for (int turn = 0; turn < 4; turn++) {
            var at = new InterfacePlan.Offset(-1, 0, 2).turn(turn);
            var normal = new InterfacePlan.Offset(0, 0, -1).turn(turn);
            assertFalse(open.allows(at, turn, "panel", normal.x(), normal.z()));
        }
        assertThrows(IllegalArgumentException.class, () -> service(List.of(" C ", "F  ", "F F"), lane));
        assertThrows(IllegalArgumentException.class, () -> service(List.of("FC ", "   ", "F F"), lane));
        assertThrows(IllegalArgumentException.class, () -> service(List.of(" C ", "   ", "F F"),
                List.of(List.of(0, 0, 2, 0, 0))));
    }

    private static InterfacePlan service(List<String> rows, List<List<Integer>> blocked) {
        return new InterfacePlan("C", List.of(rows), "F", List.of(), Map.of("receiver", "controller"),
                InterfacePlan.GRADES, blocked, Map.of(), List.of(), List.of(), Map.of(), List.of(),
                Set.of("panel", "signal"), null, List.of(), "primitive");
    }

    @Test void secondKitUsesSeparateFreeFrameAndNeverMutatesTheSource() {
        var p = plan("CFF", true, List.of());
        var examples = FittingExamples.forPlan(p);
        assertEquals(List.of(A), examples.getFirst());
        assertEquals(List.of(B), p.arrangements().getLast());
        assertEquals(B, examples.getLast().getFirst());
        var signal = examples.getLast().getLast();
        assertEquals("signal", signal.role());
        assertEquals(2, signal.at(0).x());
        for (int t = 0; t < 4; t++) {
            var dir = signal.normal(t);
            assertTrue(p.allows(signal.at(t), t, signal.role(), dir.x(), dir.z()));
        }
        assertEquals(examples, FittingExamples.forPlan(p));
        assertThrows(UnsupportedOperationException.class, () -> examples.getLast().add(A));
    }

    @Test void independentSecondFaceAndDisconnectedCases() {
        var single = plan("CF", true, List.of());
        var signal = FittingExamples.forPlan(single).getLast().getLast();
        assertEquals("signal", signal.role());
        assertEquals(B.at(0), signal.at(0));
        assertNotEquals(B.normal(0), signal.normal(0));
        var blocked = plan("CF", true, List.of(List.of(1,0,0,0,-1), List.of(1,0,0,1,0)));
        assertSame(blocked.arrangements(), FittingExamples.forPlan(blocked));
        var noWire = plan("CFF", false, List.of());
        assertSame(noWire.arrangements(), FittingExamples.forPlan(noWire));
    }
}
