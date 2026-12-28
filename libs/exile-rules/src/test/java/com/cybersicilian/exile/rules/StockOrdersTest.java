package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StockOrdersTest {
    private record Job(String output) {}

    @Test void simultaneousPlansHaveOneWinnerAndRestartReadsTheRunningJob() {
        var live = new ArrayList<Job>();
        for (int i = 0; i < 2; i++) assertTrue(StockOrders.needed("gear", 32, 24, 8, live, Job::output));
        for (int i = 0; i < 2; i++)
            if (StockOrders.needed("gear", 32, 24, 8, live, Job::output)) live.add(new Job("gear"));
        assertEquals(1, live.size());
        var restored = live.stream().map(j -> new Job(new String(j.output()))).toList();
        assertFalse(StockOrders.needed("gear", 32, 24, 8, restored, Job::output));
        assertFalse(StockOrders.needed("gear", 32, 32, 8, List.<Job>of(), Job::output));
        assertTrue(StockOrders.needed("gear", 32, 24, 8, List.<Job>of(), Job::output));
    }

    @Test void noCrossGridLockAndDistinctOutputsRemainIndependent() {
        var busy = List.of(new Job(null), new Job("red"));
        assertTrue(StockOrders.needed("blue", 2, 1, 8, busy, Job::output));
        assertTrue(StockOrders.needed("red", 2, 1, 8, List.<Job>of(), Job::output));
        assertFalse(StockOrders.needed("blue", 2, 1, 0, busy, Job::output));
        assertFalse(StockOrders.needed("red", Long.MAX_VALUE, Long.MAX_VALUE - 1, 8, busy, Job::output));
        assertFalse(StockOrders.needed(null, 2, 1, 1, busy, Job::output));
    }
}
