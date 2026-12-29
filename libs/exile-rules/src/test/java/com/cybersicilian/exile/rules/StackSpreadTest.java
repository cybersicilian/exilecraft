package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class StackSpreadTest {
    @Test void evenSplitKeepsTheRemainderAndCountsEachSlotOnce() {
        long path = 1L | 2L | 1L | (1L << 35);
        var plan = StackSpread.plan(36, path, 10, StackSpread.EVEN, i -> 64);
        assertEquals(3, plan.each());
        assertEquals(9, plan.used());
        assertEquals(3, plan.amount(35, 64));
        assertEquals(0, plan.amount(34, 64));
    }

    @Test void fixedAmountRespectsExistingStacksAndTheHand() {
        assertEquals(3, StackSpread.plan(9, 7, 64, 1, i -> 64).used());
        var four = StackSpread.plan(9, 7, 16, 4, i -> i == 1 ? 1 : 16);
        assertEquals(9, four.used());
        assertEquals(1, four.amount(1, 1));
        assertEquals(2, StackSpread.plan(9, 7, 7, Integer.MAX_VALUE, i -> 64).each());
    }

    @Test void invalidOrStaleSelectionsMoveNothing() {
        for (long mask : new long[]{0, -1, 512, 513, Long.MIN_VALUE})
            assertEquals(StackSpread.NONE, StackSpread.plan(9, mask, 64, 1, i -> fail()));
        assertEquals(StackSpread.NONE, StackSpread.plan(9, 7, 2, 1, i -> 64));
        assertEquals(StackSpread.NONE, StackSpread.plan(9, 7, 8, -1, i -> 64));
        assertEquals(StackSpread.NONE, StackSpread.plan(9, 7, 8, 0, i -> i == 1 ? 0 : 64));
    }

    @Test void previewAndDebitAgreeFromStumpToLargestBench() {
        for (int n = 1; n <= 36; n++) for (int held = n; held <= 99; held++)
            for (int limit : new int[]{0, 1, 2, 16, 99}) {
                var plan = StackSpread.plan(36, (1L << n) - 1, held, limit, i -> i + 1);
                int sum = 0;
                for (int i = 0; i < 36; i++) sum += plan.amount(i, i + 1);
                assertEquals(sum, plan.used());
                assertTrue(sum >= n && sum <= held);
            }
    }
}
