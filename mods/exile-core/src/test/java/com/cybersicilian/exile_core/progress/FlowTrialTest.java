package com.cybersicilian.exile_core.progress;

import static com.cybersicilian.exile_core.progress.FlowTrial.Result.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class FlowTrialTest {
    @Test void eitherDeliveryOrderWorks() {
        for (boolean leftFirst : new boolean[]{true, false}) {
            var run = new FlowTrial(5, 3, false);
            assertEquals(WAIT, run.observe(5, 3));
            assertEquals(WAIT, run.observe(leftFirst ? 6 : 5, leftFirst ? 3 : 4));
            assertEquals(SORTED, run.observe(6, 4));
        }
    }

    @Test void prefilledGoodsAndAnUnreplacedFeedDoNotCount() {
        var run = new FlowTrial(7, 1, true);
        assertEquals(WAIT, run.observe(8, 4));
        assertEquals(DRAWN, run.observe(3, 4));
        assertEquals(WAIT, run.observe(7, 4));
        assertEquals(WAIT, run.observe(6, 6));
        assertEquals(RESTORED, run.observe(9, 6));
    }

    @Test void emptyFeedCanRefillAfterProductArrives() {
        var run = new FlowTrial(1, 1, true);
        assertEquals(DRAWN, run.observe(0, 2));
        assertEquals(RESTORED, run.observe(1, 2));
    }

    @Test void aMixedOrMissingBoxCannotFinish() {
        for (boolean restock : new boolean[]{true, false}) {
            var run = new FlowTrial(3, 2, restock);
            run.observe(1, 2);
            assertEquals(INVALID, run.observe(-1, 5));
            assertEquals(INVALID, run.observe(6, -1));
        }
    }
}
