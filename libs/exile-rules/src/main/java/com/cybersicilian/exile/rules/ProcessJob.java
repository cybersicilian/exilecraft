package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Objects;

/**
 * One job a process hub runs (docs/process-command-centers.md, #2669): an item's route through a room as stages, each
 * worked at a real station on that station's own clock. A <b>carry</b> stage is the hub's courier taking the item from
 * where it was to the station, at walking pace ({@link #carryTicks}); a <b>work</b> stage is the station working it, in
 * the full time the same station takes by hand; a <b>collect</b> stage waits for the product to be taken.
 *
 * <p>The hub's one timing rule is held here: a stage runs down one tick at a time, and only a stroke of hand work on a
 * work stage ({@link #stroke}) takes time off it, exactly as at the station alone. Nothing the hub does shortens a
 * stage; a carry only adds time. A stopped job (a station without power, a missing input) keeps its place and waits.
 *
 * <p>Pure: no game types. Core keeps one inside each batch and draws it on the stage board ({@link StageBoard}).
 */
public final class ProcessJob {
    /** How fast the courier walks an item across a room: a person's walking pace. */
    public static final double BLOCKS_PER_SECOND = 4.0;
    /** The shortest carry, so even a station touching the hub shows the item going over. */
    public static final int MIN_CARRY_TICKS = 10;

    /** What a stage is. */
    public enum Kind { CARRY, WORK, COLLECT }

    /** Where a stage stands, for the board. */
    public enum Status { DONE, RUNNING, WAITING, STOPPED }

    /**
     * One stage: what it is, a short id naming it for the board ({@code "carry"}, the station's kind), and its full
     * time in ticks (0 for a collect stage, which ends when the product is taken).
     */
    public record Stage(Kind kind, String what, int ticks) {
        public Stage {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(what);
            if (ticks < 0) throw new IllegalArgumentException("a stage of " + ticks + " ticks");
            if (kind == Kind.COLLECT) ticks = 0;
        }

        public static Stage carry(int ticks) { return new Stage(Kind.CARRY, "carry", ticks); }

        public static Stage work(String what, int ticks) { return new Stage(Kind.WORK, what, Math.max(1, ticks)); }

        public static Stage collect() { return new Stage(Kind.COLLECT, "collect", 0); }
    }

    private final List<Stage> stages;
    private int index;
    private int left;
    private String stopped;

    private ProcessJob(List<Stage> stages, int index, int left, String stopped) {
        if (stages.isEmpty()) throw new IllegalArgumentException("a job with no stages");
        this.stages = List.copyOf(stages);
        this.index = Math.max(0, Math.min(index, this.stages.size()));
        this.left = finished() ? 0 : Math.max(0, Math.min(left, this.stages.get(this.index).ticks()));
        this.stopped = stopped;
        skipEmpty();
    }

    /** A new job at its first stage. */
    public static ProcessJob of(List<Stage> stages) {
        return new ProcessJob(stages, 0, stages.isEmpty() ? 0 : stages.get(0).ticks(), null);
    }

    /** A job as it was saved: at stage {@code index} with {@code left} ticks of it to go, stopped for {@code why} or not. */
    public static ProcessJob restore(List<Stage> stages, int index, int left, String why) {
        return new ProcessJob(stages, index, left, why == null || why.isEmpty() ? null : why);
    }

    /** The ticks a carry of {@code blocks} takes at walking pace; never less than {@link #MIN_CARRY_TICKS}. */
    public static int carryTicks(double blocks) {
        return Math.max(MIN_CARRY_TICKS, (int) Math.ceil(Math.max(0, blocks) / BLOCKS_PER_SECOND * 20));
    }

    public List<Stage> stages() { return stages; }

    /** The stage now running (or waiting to be collected); {@link #stages()}'s size once the job is done. */
    public int index() { return index; }

    /** Ticks left on the stage now running. */
    public int left() { return left; }

    public boolean finished() { return index >= stages.size(); }

    /** The stage now, or null when the job is done. */
    public Stage current() { return finished() ? null : stages.get(index); }

    public boolean at(Kind kind) { return !finished() && stages.get(index).kind() == kind; }

    /** Why it is stopped (a short id), or null while it runs. */
    public String stopped() { return stopped; }

    /** How far the stage now is, 0 to 1 (1 for a collect stage, whose product is ready). */
    public double progress() {
        Stage s = current();
        if (s == null || s.kind() == Kind.COLLECT) return 1.0;
        return 1.0 - left / (double) Math.max(1, s.ticks());
    }

    /** Ticks to go to the end, counting every stage after this one in full. A collect stage counts none. */
    public int ticksToGo() {
        if (finished()) return 0;
        int n = left;
        for (int i = index + 1; i < stages.size(); i++) n += stages.get(i).ticks();
        return n;
    }

    /**
     * One tick. Returns the stage that ended on this tick (the job has moved to the next), or null. A stopped job, a
     * finished one and one waiting to be collected don't move.
     */
    public Stage tick() {
        if (stopped != null || finished() || at(Kind.COLLECT)) return null;
        if (--left > 0) return null;
        return advance();
    }

    /** A stroke of hand work: {@code share} of the work stage's whole time off it, as at the station alone. False off a work stage. */
    public boolean stroke(double share) {
        if (!at(Kind.WORK) || stopped != null) return false;
        left = Workshop.afterStroke(left, stages.get(index).ticks(), share);
        if (left <= 0) left = 1;   // the stroke brings it to the edge; the next tick ends it, so the end is seen once
        return true;
    }

    /** The product was taken: a job waiting at a collect stage ends. */
    public boolean collect() {
        if (!at(Kind.COLLECT)) return false;
        advance();
        return true;
    }

    /** Stops the job where it stands, for {@code why}. */
    public void stop(String why) { stopped = Objects.requireNonNull(why); }

    /** Lets a stopped job run on. */
    public void resume() { stopped = null; }

    /** Syncs a work stage's remaining ticks to a real station's own clock (e.g. Farmer's Delight's pot, #3132). */
    public void syncLeft(int ticks) {
        if (!at(Kind.WORK)) return;
        left = Math.max(1, Math.min(ticks, stages.get(index).ticks()));
    }

    /** Ends the current work stage once the real station has finished its batch, advancing to the next stage. */
    public Stage completeWork() {
        return at(Kind.WORK) ? advance() : null;
    }

    /** Where stage {@code i} stands. */
    public Status status(int i) {
        if (i < index) return Status.DONE;
        if (i > index || finished()) return finished() ? Status.DONE : Status.WAITING;
        return stopped != null ? Status.STOPPED : Status.RUNNING;
    }

    /** Ticks left on stage {@code i}: none once done, all of it while waiting. */
    public int leftOn(int i) {
        Status s = status(i);
        return s == Status.DONE ? 0 : s == Status.WAITING ? stages.get(i).ticks() : left;
    }

    /** The job with its first carry replaced by one of {@code ticks}; only before it has moved. */
    public ProcessJob withCarry(int ticks) {
        if (index != 0 || left != stages.get(0).ticks()) throw new IllegalStateException("the job has started");
        java.util.ArrayList<Stage> out = new java.util.ArrayList<>(stages.size() + 1);
        out.add(Stage.carry(ticks));
        for (Stage s : stages) if (s.kind() != Kind.CARRY || out.size() > 1) out.add(s);
        return of(out);
    }

    private Stage advance() {
        Stage ended = stages.get(index);
        index++;
        left = finished() ? 0 : stages.get(index).ticks();
        skipEmpty();
        return ended;
    }

    /** A carry or work of no time ends at once (a work stage always has a tick). */
    private void skipEmpty() {
        while (!finished() && left == 0 && stages.get(index).kind() == Kind.CARRY) {
            index++;
            left = finished() ? 0 : stages.get(index).ticks();
        }
    }
}
