package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.AmmoRefill.Move;
import com.cybersicilian.exile.rules.AmmoRefill.Slot;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AmmoRefillTest {
    private static Map<String, Integer> stock(Object... kv) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        return m;
    }

    private static int stack(String item) { return 64; }

    @Test
    void aHeldSlotTakesMoreOfTheSameUpToAStack() {
        List<Move<String>> moves = AmmoRefill.plan(List.of(new Slot<>("arrow", 40, 64)), stock("arrow", 100), AmmoRefillTest::stack);
        assertEquals(List.of(new Move<>(0, "arrow", 24)), moves);
    }

    @Test
    void aHeldSlotNeverTakesAnotherItem() {
        List<Move<String>> moves = AmmoRefill.plan(List.of(new Slot<>("arrow", 40, 64)), stock("spectral_arrow", 100), AmmoRefillTest::stack);
        assertTrue(moves.isEmpty());
    }

    @Test
    void anEmptySlotTakesWhatTheStoreHoldsMostOf() {
        List<Move<String>> moves = AmmoRefill.plan(List.of(new Slot<>(null, 0, 0)),
                stock("arrow", 10, "spectral_arrow", 30), AmmoRefillTest::stack);
        assertEquals(List.of(new Move<>(0, "spectral_arrow", 30)), moves);
    }

    @Test
    void topUpsComeBeforeEmptySlotsPick() {
        // Slot 0 is empty and comes first, but slot 1's top-up is served first, so slot 0 sees what is left.
        List<Move<String>> moves = AmmoRefill.plan(List.of(new Slot<>(null, 0, 0), new Slot<>("arrow", 4, 64)),
                stock("arrow", 70, "tipped_arrow", 20), AmmoRefillTest::stack);
        assertEquals(List.of(new Move<>(1, "arrow", 60), new Move<>(0, "tipped_arrow", 20)), moves);
    }

    @Test
    void tiesGoToTheStoresFirstItem() {
        List<Move<String>> moves = AmmoRefill.plan(List.of(new Slot<>(null, 0, 0)), stock("b", 8, "a", 8), AmmoRefillTest::stack);
        assertEquals("b", moves.get(0).item());
    }

    @Test
    void anEmptySlotTakesAtMostAStackOfItsItem() {
        List<Move<String>> moves = AmmoRefill.plan(List.of(new Slot<>(null, 0, 0), new Slot<>(null, 0, 0)),
                stock("round", 40), item -> 16);
        assertEquals(List.of(new Move<>(0, "round", 16), new Move<>(1, "round", 16)), moves);
        assertEquals(32, AmmoRefill.total(moves));
    }

    @Test
    void anEmptyStoreMovesNothing() {
        assertTrue(AmmoRefill.plan(List.of(new Slot<>(null, 0, 0), new Slot<>("arrow", 1, 64)), stock(), AmmoRefillTest::stack).isEmpty());
    }

    @Test
    void aFullSlotTakesNothing() {
        assertTrue(AmmoRefill.plan(List.of(new Slot<>("arrow", 64, 64)), stock("arrow", 64), AmmoRefillTest::stack).isEmpty());
    }
}
