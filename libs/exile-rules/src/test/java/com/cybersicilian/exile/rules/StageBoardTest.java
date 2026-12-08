package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StageBoardTest {
    private static ProcessJob job(int carry, int work) {
        return ProcessJob.of(List.of(ProcessJob.Stage.carry(carry), ProcessJob.Stage.work("tub", work), ProcessJob.Stage.collect()));
    }

    @Test
    void aRowHasAChipPerStage() {
        ProcessJob j = job(10, 100);
        for (int i = 0; i < 30; i++) j.tick();
        StageBoard.Row<String> r = StageBoard.row("a", j);
        assertEquals(3, r.chips().size());
        assertEquals(ProcessJob.Status.DONE, r.chips().get(0).status());
        assertEquals(ProcessJob.Status.RUNNING, r.chips().get(1).status());
        assertEquals(80, r.chips().get(1).ticksLeft());
        assertEquals(ProcessJob.Status.WAITING, r.chips().get(2).status());
        assertEquals(80, r.ticksToGo());
        assertFalse(r.stopped());
        assertFalse(r.ready());
    }

    @Test
    void stoppedRowsComeFirstAndCarryWhy() {
        ProcessJob a = job(10, 100), b = job(10, 100), c = job(10, 100);
        b.stop("power");
        List<StageBoard.Row<String>> rows = StageBoard.board(List.of(new StageBoard.Entry<>("a", a),
                new StageBoard.Entry<>("b", b), new StageBoard.Entry<>("c", c)), false);
        assertEquals(List.of("b", "a", "c"), rows.stream().map(StageBoard.Row::key).toList());
        assertEquals("power", rows.get(0).chips().get(0).why());
        assertEquals(List.of("b"), StageBoard.board(List.of(new StageBoard.Entry<>("a", a), new StageBoard.Entry<>("b", b)), true)
                .stream().map(StageBoard.Row::key).toList());
    }

    @Test
    void theTallyCountsRunningStoppedAndReady() {
        ProcessJob running = job(10, 100), stopped = job(10, 100), ready = job(10, 5);
        stopped.stop("power");
        for (int i = 0; i < 20; i++) ready.tick();
        assertTrue(ready.at(ProcessJob.Kind.COLLECT));
        List<StageBoard.Row<Integer>> rows = StageBoard.board(List.of(new StageBoard.Entry<>(1, running),
                new StageBoard.Entry<>(2, stopped), new StageBoard.Entry<>(3, ready)), false);
        assertEquals(new StageBoard.Tally(1, 1, 1), StageBoard.tally(rows));
        assertTrue(rows.get(2).ready());
    }

    @Test
    void finishedJobsLeaveAndTheBoardIsCapped() {
        List<StageBoard.Entry<Integer>> jobs = new ArrayList<>();
        for (int i = 0; i < StageBoard.MAX_ROWS + 3; i++) jobs.add(new StageBoard.Entry<>(i, job(10, 10)));
        ProcessJob done = job(10, 1);
        for (int i = 0; i < 20; i++) done.tick();
        done.collect();
        jobs.add(new StageBoard.Entry<>(99, done));
        List<StageBoard.Row<Integer>> rows = StageBoard.board(jobs, false);
        assertEquals(StageBoard.MAX_ROWS, rows.size());
        assertTrue(rows.stream().noneMatch(r -> r.key() == 99));
    }
}
