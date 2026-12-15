package com.cybersicilian.exile_core.cyber;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #2375: the Cyberspace store's limits are its floor's: 63 kinds, and 64 tiny blocks (stacks) a kind. */
class StoreLedgerTest {
    private static StoreLedger<String> ledger() {
        // Pearls stack to 16, a sword to 1, everything else to 64.
        return new StoreLedger<>(k -> k.equals("pearl") ? 16 : k.equals("sword") ? 1 : 64);
    }

    @Test
    void aKindFillsItsCellAtSixtyFourStacks() {
        StoreLedger<String> s = ledger();
        assertEquals(4096, s.insert("cobble", 5000, false), "64 stacks of 64");
        assertEquals(0, s.insert("cobble", 1, false), "the cell is full");
        assertEquals(64, s.blocks("cobble"));
        assertEquals(1024, s.insert("pearl", 2000, false), "64 stacks of 16");
        assertEquals(64, s.insert("sword", 100, false), "64 stacks of one");
    }

    @Test
    void oneTinyBlockAStackBegun() {
        StoreLedger<String> s = ledger();
        s.insert("cobble", 1, false);
        assertEquals(1, s.blocks("cobble"));
        s.insert("cobble", 63, false);
        assertEquals(1, s.blocks("cobble"));
        s.insert("cobble", 1, false);
        assertEquals(2, s.blocks("cobble"));
        assertEquals(0, s.blocks("nothing"));
    }

    @Test
    void sixtyThreeKindsAndNoMore() {
        StoreLedger<String> s = ledger();
        for (int i = 0; i < StoreLedger.KINDS; i++) assertEquals(1, s.insert("kind" + i, 1, false));
        assertEquals(0, s.insert("one_more", 1, false), "the floor has no cell left");
        assertEquals(5, s.insert("kind7", 5, false), "a kind already there still grows");
        assertFalse(s.full(), "cells with room");
        assertEquals(1, s.extract("kind0", 1, false));
        assertEquals(1, s.insert("one_more", 1, false), "an emptied cell is free again");
        assertEquals(StoreLedger.KINDS, s.kinds());
    }

    @Test
    void simulatingChangesNothing() {
        StoreLedger<String> s = ledger();
        assertEquals(10, s.insert("cobble", 10, true));
        assertTrue(s.isEmpty());
        s.insert("cobble", 10, false);
        assertEquals(4, s.extract("cobble", 4, true));
        assertEquals(10, s.count("cobble"));
        assertEquals(10, s.extract("cobble", 99, false), "it gives what it has");
        assertFalse(s.holds("cobble"));
    }

    @Test
    void theCellsKeepTheOrderTheKindsCame() {
        StoreLedger<String> s = ledger();
        for (String k : List.of("b", "a", "c")) s.insert(k, 1, false);
        s.insert("a", 1, false);
        assertEquals(List.of("b", "a", "c"), List.copyOf(s.held().keySet()));
    }

    @Test
    void fullWhenEveryCellIsFull() {
        StoreLedger<String> s = new StoreLedger<>(k -> 1);
        for (int i = 0; i < StoreLedger.KINDS; i++) s.insert("k" + i, StoreLedger.BLOCKS, false);
        assertTrue(s.full());
        s.extract("k3", 1, false);
        assertFalse(s.full());
    }
}
