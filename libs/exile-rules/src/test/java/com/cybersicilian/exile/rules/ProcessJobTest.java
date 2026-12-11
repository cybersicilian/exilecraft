package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessJobTest {
    private static ProcessJob lab(int carry, int work) {
        return ProcessJob.of(List.of(ProcessJob.Stage.carry(carry), ProcessJob.Stage.work("tub", work), ProcessJob.Stage.collect()));
    }

    /** Runs it until the work stage ends; the ticks that took. */
    private static int ticksToWorkEnd(ProcessJob j) {
        int n = 0;
        while (true) {
            n++;
            ProcessJob.Stage ended = j.tick();
            if (ended != null && ended.kind() == ProcessJob.Kind.WORK) return n;
            if (n > 100_000) throw new AssertionError("never ended");
        }
    }

    @Test
    void aCarryIsWalkingPaceAndNeverInstant() {
        assertEquals(ProcessJob.MIN_CARRY_TICKS, ProcessJob.carryTicks(0));
        assertEquals(ProcessJob.MIN_CARRY_TICKS, ProcessJob.carryTicks(1));
        assertEquals(40, ProcessJob.carryTicks(8));     // 8 blocks at 4 a second: 2 s
        assertEquals(53, ProcessJob.carryTicks(10.5));   // 52.5 ticks, rounded up
    }

    @Test
    void theWorkStageTakesItsFullTimeAfterTheCarry() {
        ProcessJob j = lab(20, 300);
        assertEquals(320, ticksToWorkEnd(j));   // the hub adds the carry; it never shortens the work
        assertTrue(j.at(ProcessJob.Kind.COLLECT));
        assertEquals(1.0, j.progress());
    }

    @Test
    void theHubNeverMakesWorkFasterThanByHand() {
        ProcessJob byHand = ProcessJob.of(List.of(ProcessJob.Stage.work("tub", 300)));
        ProcessJob byHub = lab(10, 300);
        assertTrue(ticksToWorkEnd(byHub) >= ticksToWorkEnd(byHand));
    }

    @Test
    void strokesSpeedOnlyTheWorkStageAsAtTheStationAlone() {
        ProcessJob j = lab(20, 200);
        assertFalse(j.stroke(0.25), "a stroke on the carry does nothing");
        for (int i = 0; i < 20; i++) j.tick();
        assertTrue(j.at(ProcessJob.Kind.WORK));
        assertTrue(j.stroke(0.25));
        assertEquals(Workshop.afterStroke(200, 200, 0.25), j.left());
    }

    @Test
    void aStoppedJobWaitsInPlace() {
        ProcessJob j = lab(10, 100);
        for (int i = 0; i < 15; i++) j.tick();
        int left = j.left();
        j.stop("power");
        for (int i = 0; i < 50; i++) assertNull(j.tick());
        assertEquals(left, j.left());
        assertEquals(ProcessJob.Status.STOPPED, j.status(1));
        assertFalse(j.stroke(0.5), "no stroke while stopped");
        j.resume();
        assertEquals(ProcessJob.Status.RUNNING, j.status(1));
    }

    @Test
    void collectEndsTheJob() {
        ProcessJob j = lab(10, 10);
        ticksToWorkEnd(j);
        assertNull(j.tick(), "a collect stage waits");
        assertTrue(j.collect());
        assertTrue(j.finished());
        assertEquals(0, j.ticksToGo());
        assertEquals(ProcessJob.Status.DONE, j.status(2));
    }

    @Test
    void statusesAndTimesPerStage() {
        ProcessJob j = lab(10, 100);
        assertEquals(110, j.ticksToGo());
        for (int i = 0; i < 12; i++) j.tick();
        assertEquals(ProcessJob.Status.DONE, j.status(0));
        assertEquals(ProcessJob.Status.RUNNING, j.status(1));
        assertEquals(ProcessJob.Status.WAITING, j.status(2));
        assertEquals(0, j.leftOn(0));
        assertEquals(98, j.leftOn(1));
        assertEquals(98, j.ticksToGo());
    }

    @Test
    void restoreAndCarry() {
        ProcessJob j = ProcessJob.restore(lab(10, 100).stages(), 1, 40, "");
        assertEquals(40, j.left());
        assertNull(j.stopped());
        ProcessJob fresh = ProcessJob.of(List.of(ProcessJob.Stage.work("tub", 50), ProcessJob.Stage.collect())).withCarry(30);
        assertEquals(ProcessJob.Kind.CARRY, fresh.current().kind());
        assertEquals(30, fresh.left());
        assertEquals(3, fresh.stages().size());
        assertThrows(IllegalStateException.class, () -> j.withCarry(5));
        ProcessJob.Stage ended = fresh.tick();
        assertNull(ended);
        assertSame(fresh.stages().get(0), fresh.current());
    }

    @Test
    void stagesAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> ProcessJob.of(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ProcessJob.Stage(ProcessJob.Kind.WORK, "tub", -1));
        assertEquals(1, ProcessJob.Stage.work("tub", 0).ticks());
    }

    @org.junit.jupiter.api.Test
    void realClockSyncsAndCompletesWork() {
        ProcessJob j = lab(10, 200);
        for (int i = 0; i < 10; i++) j.tick();
        assertTrue(j.at(ProcessJob.Kind.WORK));
        j.syncLeft(120);
        assertEquals(120, j.left());
        j.syncLeft(0);
        assertEquals(1, j.left());
        ProcessJob.Stage ended = j.completeWork();
        assertEquals(ProcessJob.Kind.WORK, ended.kind());
        assertTrue(j.at(ProcessJob.Kind.COLLECT));
    }
}
