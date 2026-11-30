package com.cybersicilian.exile.rules.accessory;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.accessory.Mirrors.Link;
import com.cybersicilian.exile.rules.accessory.Mirrors.Mirror;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AccessoryRulesTest {
    /** A stack is a string; "" is empty; its hash is the string's. */
    private final Mirrors<String> mirrors = new Mirrors<>(String::hashCode, String::isEmpty);

    @Test
    void combinationMatchesInAnyOrderOneToOne() {
        List<String> needs = List.of("bottle", "hoppers", "#brass");
        int[] got = ComboMatch.assign(needs, List.of("brass_plate", "hoppers", "bottle"),
                (n, i) -> n.startsWith("#") ? i.startsWith(n.substring(1)) : n.equals(i));
        assertArrayEquals(new int[] {2, 1, 0}, got);
    }

    @Test
    void combinationRefusesExtrasAndMissingParts() {
        assertNull(ComboMatch.assign(List.of("a", "b"), List.of("a", "b", "c"), String::equals));
        assertNull(ComboMatch.assign(List.of("a", "b"), List.of("a", "a"), String::equals));
    }

    @Test
    void combinationBacktracksWhenAGreedyPickBlocksALaterNeed() {
        // "any" would take "x" first; then "x" has nothing left unless the search backtracks.
        int[] got = ComboMatch.assign(List.of("any", "x"), List.of("x", "y"),
                (n, i) -> n.equals("any") || n.equals(i));
        assertArrayEquals(new int[] {1, 0}, got);
    }

    @Test
    void flattenKeepsTheHostsPartsFirst() {
        assertEquals(List.of("a", "b", "c", "d"), ComboMatch.flatten(List.of("a"), List.of(List.of("b", "c"), List.of("d"))));
    }

    @Test
    void mirrorsAreBuiltFromHostsInSlotOrder() {
        Mirrors.Plan<String> plan = mirrors.plan(Map.of(2, List.of("c"), 0, List.of("a", "b")), List.of());
        assertTrue(plan.rebuild());
        assertEquals(List.of("a", "b", "c"), plan.wear().stream().map(Mirror::stack).toList());
        assertEquals(new Link(2, 0, "c".hashCode()), plan.wear().get(2).link());
    }

    @Test
    void unchangedMirrorsAreLeftAlone() {
        Mirrors.Plan<String> first = mirrors.plan(Map.of(0, List.of("a")), List.of());
        Mirrors.Plan<String> second = mirrors.plan(Map.of(0, List.of("a")), first.wear());
        assertFalse(second.rebuild());
        assertTrue(second.hostUpdates().isEmpty());
    }

    @Test
    void aWornChangeIsWrittenBackToItsHost() {
        Mirror<String> worn = new Mirror<>("a-worn", new Link(0, 0, "a".hashCode()));
        Mirrors.Plan<String> plan = mirrors.plan(Map.of(0, List.of("a", "b")), List.of(worn));
        assertEquals(Map.of(0, List.of("a-worn", "b")), plan.hostUpdates());
        assertEquals("a-worn", plan.wear().get(0).stack());
    }

    @Test
    void aUsedUpPartLeavesItsHost() {
        Mirror<String> gone = new Mirror<>("", new Link(0, 0, "a".hashCode()));
        Mirrors.Plan<String> plan = mirrors.plan(Map.of(0, List.of("a", "b")), List.of(gone));
        assertEquals(Map.of(0, List.of("b")), plan.hostUpdates());
        assertEquals(new Link(0, 0, "b".hashCode()), plan.wear().get(0).link());
    }

    @Test
    void anEmptiedSlotWithoutItsLinkStillCountsAsItsPartUsedUp() {
        Mirror<String> a = new Mirror<>("a", new Link(0, 0, "a".hashCode()));
        Mirror<String> emptied = new Mirror<>("", null);
        Mirrors.Plan<String> plan = mirrors.plan(Map.of(0, List.of("a", "b")), List.of(a, emptied));
        assertEquals(Map.of(0, List.of("a")), plan.hostUpdates());
        assertEquals(1, plan.wear().size());
    }

    @Test
    void aSwappedHostIsNotWrittenOver() {
        // The mirror came from a host holding "a"; the slot now holds a host whose part 0 is "z".
        Mirror<String> stale = new Mirror<>("a-worn", new Link(0, 0, "a".hashCode()));
        Mirrors.Plan<String> plan = mirrors.plan(Map.of(0, List.of("z")), List.of(stale));
        assertTrue(plan.hostUpdates().isEmpty());
        assertEquals("z", plan.wear().get(0).stack());
        assertTrue(plan.rebuild());
    }

    @Test
    void takingTheHostOffClearsItsMirrors() {
        Mirror<String> worn = new Mirror<>("a", new Link(0, 0, "a".hashCode()));
        Mirrors.Plan<String> plan = mirrors.plan(Map.of(), List.of(worn));
        assertTrue(plan.rebuild());
        assertTrue(plan.wear().isEmpty());
    }
}
