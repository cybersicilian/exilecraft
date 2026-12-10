package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A process hub's stage board (docs/process-command-centers.md, #2669): every job the hub runs as one row, a chip per
 * stage (done, running with its time left, waiting with its full time, stopped with why). The plate shows the tally,
 * the panel's Jobs band the rows. Stopped rows come first, so what needs a hand is on top; the rest keep the order they
 * were given (the order the jobs started). Pure; {@code K} is whatever the caller keys a job by (an appliance's place).
 */
public final class StageBoard {
    /** The most rows a board shows; the plate and panel have room for no more. */
    public static final int MAX_ROWS = 8;

    private StageBoard() {}

    /** One stage on the board. {@code why} is the stopped job's reason, else null. */
    public record Chip(ProcessJob.Kind kind, String what, ProcessJob.Status status, int ticksLeft, String why) {}

    /** One job: its key, a chip per stage, and the ticks to go to its end. */
    public record Row<K>(K key, List<Chip> chips, int ticksToGo) {
        public boolean stopped() { return chips.stream().anyMatch(c -> c.status() == ProcessJob.Status.STOPPED); }

        /** Whether only its collect stage is left: the product is ready. */
        public boolean ready() {
            return chips.stream().allMatch(c -> c.status() == ProcessJob.Status.DONE
                    || c.kind() == ProcessJob.Kind.COLLECT && c.status() == ProcessJob.Status.RUNNING);
        }
    }

    /** How many jobs run, are stopped and are ready, for the plate. */
    public record Tally(int running, int stopped, int ready) {
        public int total() { return running + stopped + ready; }
    }

    /** A job keyed by {@code key}. */
    public record Entry<K>(K key, ProcessJob job) {}

    /** The row for one job. */
    public static <K> Row<K> row(K key, ProcessJob job) {
        List<Chip> chips = new ArrayList<>(job.stages().size());
        for (int i = 0; i < job.stages().size(); i++) {
            ProcessJob.Stage s = job.stages().get(i);
            ProcessJob.Status st = job.status(i);
            chips.add(new Chip(s.kind(), s.what(), st, job.leftOn(i), st == ProcessJob.Status.STOPPED ? job.stopped() : null));
        }
        return new Row<>(key, List.copyOf(chips), job.ticksToGo());
    }

    /** The board: a row per unfinished job, stopped first, at most {@link #MAX_ROWS}; only stopped ones when asked. */
    public static <K> List<Row<K>> board(List<Entry<K>> jobs, boolean stoppedOnly) {
        List<Row<K>> rows = new ArrayList<>();
        for (Entry<K> e : jobs) {
            if (e.job().finished()) continue;
            Row<K> r = row(e.key(), e.job());
            if (!stoppedOnly || r.stopped()) rows.add(r);
        }
        rows.sort(Comparator.comparing((Row<K> r) -> !r.stopped()));   // stable: the given order within each group
        return List.copyOf(rows.subList(0, Math.min(MAX_ROWS, rows.size())));
    }

    /** The tally of a board's rows. */
    public static Tally tally(List<? extends Row<?>> rows) {
        int running = 0, stopped = 0, ready = 0;
        for (Row<?> r : rows) {
            if (r.stopped()) stopped++;
            else if (r.ready()) ready++;
            else running++;
        }
        return new Tally(running, stopped, ready);
    }
}
