package com.cybersicilian.exile_command.net;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimberFitTest {
    @Test void masonryBeatsAnUncoveredTimberBillOnlyWhenTheQuarryCanHelp() {
        // Four bunks, two lights, one door. Both alternatives pay for every fitting.
        assertTrue(TimberFit.cost(7, 25, 12, 81, 200) < TimberFit.cost(7, 81, 12, 29, 200));
        assertTrue(TimberFit.cost(7, 25, 90, 81, 60) > TimberFit.cost(7, 81, 90, 29, 60));
        assertTrue(TimberFit.cost(7, 25, 55, 81, 0) > TimberFit.cost(7, 81, 55, 29, 0));
        for (int wood : new int[]{0,1,7,81})
            for (int stone : new int[]{0,29,180,182})
                for (int pit : new int[]{0,29,70,200})
                    for (int trees : new int[]{0,1,12,90})
                        assertEquals(28L + wood + stone + 3L * Math.max(0, wood - trees) + 3L * Math.max(0, stone - pit),
                                TimberFit.cost(7, wood, trees, stone, pit));
    }

    @Test void nearbyTreesOnlyCoverTimberAndWoodInHandComesFirst() {
        for (int other = 0; other <= 8; ++other)
            for (int logs = 0; logs <= 100; ++logs)
                for (int trees = 0; trees <= 15; ++trees) {
                    long score = TimberFit.cost(other, logs, 4 * trees);
                    assertEquals(4L * other + logs + 3L * Math.max(0, logs - 4 * trees), score);
                    if (logs > 0) assertTrue(score > TimberFit.cost(other, 0, 0));
                }
        assertTrue(TimberFit.cost(0, 20, 20) < TimberFit.cost(0, 12, 0));
        assertEquals(7 + 3 * 4, TimberFit.cost(0, 7, 3));
        assertTrue(TimberFit.cost(Integer.MAX_VALUE, Integer.MAX_VALUE, 0) > Integer.MAX_VALUE);
    }
}
