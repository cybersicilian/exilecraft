package com.cybersicilian.exile.rules.work.job;

import java.util.List;
import org.junit.jupiter.api.Test;
import static com.cybersicilian.exile.rules.work.WorkPriority.*;
import static com.cybersicilian.exile.rules.work.job.WorkPlan.Work.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkPlanTest {
    @Test void everyWorkPlanRoundTripsAndIsolatesTheEditedCell() {
        for (int n = 0; n <= WorkPlan.MASK; n++) {
            var p = new WorkPlan(n);
            assertEquals(n, p.bits());
            for (var job : WorkPlan.Work.values()) {
                var change = p.with(job, p.rank(job).step(1));
                assertNotEquals(p.rank(job), change.rank(job));
                assertEquals(p, change.with(job, change.rank(job).step(-1)));
            }
        }
    }

    @Test void workBeforeLeisureAndStableTies() {
        var order = List.of(WorkRota.Duty.HAUL, WorkRota.Duty.MAKE, WorkRota.Duty.DIG, WorkRota.Duty.FELL);
        var p = WorkPlan.DEFAULT.with(FELL, FIRST).with(HAUL, LAST).with(MAKE, OFF);
        assertSame(order, WorkPlan.DEFAULT.shifts(order));
        assertEquals(List.of(WorkRota.Duty.FELL, WorkRota.Duty.DIG, WorkRota.Duty.HAUL), p.shifts(order));
        assertEquals(List.of(WorkRota.Duty.DIG, WorkRota.Duty.FELL, WorkRota.Duty.HAUL),
                p.with(FELL, NORMAL).shifts(order));
        assertTrue(p.shifts(List.of(WorkRota.Duty.MAKE)).isEmpty());
        assertFalse(p.shifts(order).contains(WorkRota.Duty.BUILD));
    }
}
