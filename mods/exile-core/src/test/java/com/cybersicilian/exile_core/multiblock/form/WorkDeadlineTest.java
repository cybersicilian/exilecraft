package com.cybersicilian.exile_core.multiblock.form;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class WorkDeadlineTest {
    @Test void expansionsReachTheirTickEvenBetweenPolls() {
        for (int poll : new int[]{5, 10, 20}) {
            for (int pos = -poll; pos < poll; pos++) {
                for (int ticks : new int[]{1, 69, 71, 74, 77, 414, 429, 444, 462}) {
                    long now = 1000 - pos;
                    for (int i = 0; i < 20; i++) {
                        long next = now + ticks;
                        assertFalse(WorkDeadline.due(now, next, pos, poll));
                        assertFalse(WorkDeadline.due(next - 1, next, pos, poll));
                        assertTrue(WorkDeadline.due(next, next, pos, poll));
                        now = next;
                    }
                }
            }
        }
    }

    @Test void inactiveAndOverdueMachinesKeepStaggeredRetries() {
        for (int poll : new int[]{5, 10, 20}) {
            for (int pos = 0; pos < poll; pos++) {
                for (long now = 200; now < 260; now++) {
                    boolean slot = (now + pos) % poll == 0;
                    assertEquals(slot, WorkDeadline.due(now, 0, pos, poll));
                    assertEquals(slot, WorkDeadline.due(now, 149, pos, poll));
                }
            }
        }
    }

    @Test void anOffPhaseDeadlineIsNotAnUnboundedRetry() {
        assertTrue(WorkDeadline.due(277, 277, 0, 10));
        assertFalse(WorkDeadline.due(278, 277, 0, 10));
        assertFalse(WorkDeadline.due(279, 277, 0, 10));
        assertTrue(WorkDeadline.due(280, 277, 0, 10));
        assertFalse(WorkDeadline.due(280, 354, 0, 10));
    }
}
