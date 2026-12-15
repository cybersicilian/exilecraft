package com.cybersicilian.exile_core.world.prep;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Making a world, staged and measured: what a server does between "Create World" (or opening a save) and its first
 * tick, as named stages with progress, so the loading screen shows a real bar with live detail and the log a
 * breakdown (Ian, 2026-12-01: "World generation should show a proper progress bar and live feedback").
 *
 * <p>Any mod declares its stages once, at construction ({@link #declare}), and reports into them from any thread
 * ({@link Stage}). The integrated server's loading screen reads {@link #snapshot()} from the render thread
 * ({@code client.prep.PrepPanel}); a dedicated server logs each stage's time. Stages sort by {@code order}. Beginning
 * a stage skips every earlier one still pending (it had nothing to do: an old world's drainage is already read) and
 * ends every earlier open-ended one (a stage with no end of its own, such as opening the world). Vanilla's own steps
 * are declared here and driven by {@link PrepLifecycle}.
 */
public final class WorldPrep {
    public enum State { PENDING, ACTIVE, DONE, SKIPPED }

    /**
     * One stage as the screen draws it; {@code total} 0 means its progress isn't counted. {@code at} is how far an
     * active stage has got, 0 to 1, never less than it has shown before ({@link Stage#share}); {@code tally} is false
     * when {@code done} and {@code total} count only one part of the stage, so they are not worth printing.
     */
    public record Row(String id, Component label, State state, long done, long total, long millis, double seconds,
                      @Nullable Component detail, double at, boolean tally) {
        public boolean counted() {
            return total > 0;
        }

        /** How far along, 0 to 1: counted work, else a guess from the time it usually takes. */
        public double fraction() {
            return switch (state) {
                case PENDING -> 0;
                case DONE, SKIPPED -> 1;
                case ACTIVE -> at;
            };
        }

        /**
         * The stage's weight in the whole bar, in seconds: what it took once done, what it has taken plus what it
         * still looks to need while under way, its usual time before it begins, and nothing when skipped. So the bar
         * moves with the time spent, not with how many stages are behind it (a long stage no longer counts for as
         * little as a short one).
         */
        double weight() {
            return switch (state) {
                case PENDING -> seconds;
                case SKIPPED -> 0;
                case DONE -> Math.max(0.05, millis / 1000.0);
                case ACTIVE -> millis / 1000.0 + secondsLeft();
            };
        }

        /** Seconds of work left: from its rate when counted, else what's left of its usual time. */
        double secondsLeft() {
            if (state != State.ACTIVE) {
                return state == State.PENDING ? seconds : 0;
            }
            double f = fraction();
            double spent = millis / 1000.0;
            return (counted() || !tally) && f > 0.02 ? spent * (1 - f) / f : Math.max(1, seconds - spent);
        }
    }

    /** The whole prep: the stages in order, the one being waited on, and the bar's fraction. */
    public record Snapshot(boolean running, boolean finished, long millis, double fraction, List<Row> rows,
                           @Nullable Row headline) {
        /** Seconds left on the headline stage, when its work is counted; -1 otherwise. */
        public double headlineSecondsLeft() {
            return headline != null && headline.counted() && headline.fraction() > 0.02 ? headline.secondsLeft() : -1;
        }
    }

    private static final List<Stage> STAGES = new CopyOnWriteArrayList<>();
    private static final List<Consumer<MinecraftServer>> BEFORE_SPAWN = new CopyOnWriteArrayList<>();
    private static volatile long startedAt;
    /** The most the whole bar has shown in this prep: it never goes back (Ian, 2026-12-13). */
    private static double shown;
    private static volatile long finishedAt;

    private WorldPrep() {
    }

    /**
     * Declares a stage, once, at mod construction.
     *
     * @param id      {@code modid:name}; the label's translation key is {@code world_prep.modid.name}
     * @param order   where it falls in the list; vanilla's are 0 (opening), 15 (choosing a new world's start), 20 (other dimensions), 30 (spawn), 50
     *                (waking the world's systems)
     * @param seconds about how long it takes on a quiet machine, for the bar's weights and uncounted progress
     * @param english the label when no language file names it
     */
    public static Stage declare(String id, int order, double seconds, String english) {
        Stage s = new Stage(id, order, seconds, Component.translatableWithFallback("world_prep." + id.replace(':', '.'), english));
        synchronized (STAGES) {
            STAGES.removeIf(o -> o.id.equals(id));
            List<Stage> sorted = new ArrayList<>(STAGES);
            sorted.add(s);
            sorted.sort(Comparator.comparingInt((Stage o) -> o.order));
            STAGES.clear();
            STAGES.addAll(sorted);
        }
        return s;
    }

    /** Runs once every level is made and before the spawn is prepared: the first moment all terrain is wired. */
    public static void beforeSpawn(Consumer<MinecraftServer> hook) {
        BEFORE_SPAWN.add(hook);
    }

    /** True from the server's start until its first tick. */
    public static boolean running() {
        return startedAt != 0 && finishedAt == 0;
    }

    public static synchronized Snapshot snapshot() {
        long now = Util.getMillis();
        List<Row> rows = new ArrayList<>(STAGES.size());
        double weight = 0;
        double sum = 0;
        Row headline = null;
        for (Stage s : STAGES) {
            Row r = s.row(now);
            rows.add(r);
            double w = r.weight();
            weight += w;
            sum += w * r.fraction();
            if (r.state() == State.ACTIVE && (headline == null || r.secondsLeft() >= headline.secondsLeft())) {
                headline = r;
            }
        }
        long started = startedAt;
        boolean finished = finishedAt != 0;
        long millis = started == 0 ? 0 : (finished ? finishedAt : now) - started;
        double fraction = finished ? 1 : weight > 0 ? Math.min(1, sum / weight) : 0;
        if (started != 0) {
            fraction = shown = Math.max(shown, fraction);
        }
        return new Snapshot(running(), finished, millis, fraction, List.copyOf(rows), headline);
    }

    static void start() {
        for (Stage s : STAGES) {
            s.reset();
        }
        synchronized (WorldPrep.class) {
            shown = 0;
        }
        finishedAt = 0;
        startedAt = Util.getMillis();
    }

    static void runBeforeSpawn(MinecraftServer server) {
        for (Consumer<MinecraftServer> hook : BEFORE_SPAWN) {
            try {
                hook.accept(server);
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("World prep: a before-spawn hook failed", ex);
            }
        }
    }

    static void finish() {
        if (!running()) {
            return;
        }
        long now = Util.getMillis();
        StringBuilder log = new StringBuilder();
        for (Stage s : STAGES) {
            s.close(now);
            if (s.state == State.DONE) {
                log.append(log.isEmpty() ? "" : ", ").append(s.english()).append(' ').append(seconds(s.ended - s.began));
            }
        }
        finishedAt = now;
        ExileCore.LOGGER.info("World prep: ready in {} ({})", seconds(now - startedAt), log);
    }

    static void stop() {
        startedAt = 0;
        finishedAt = 0;
    }

    static String seconds(long millis) {
        return String.format("%.1f s", millis / 1000.0);
    }

    /** Begins {@code s}: skips the pending stages before it and ends the open-ended ones. */
    private static void beganAt(Stage s, long now) {
        for (Stage o : STAGES) {
            if (o == s || o.order >= s.order) {
                continue;
            }
            if (o.state == State.PENDING) {
                o.state = State.SKIPPED;
            } else if (o.state == State.ACTIVE && o.openEnded) {
                o.endAt(now);
            }
        }
    }

    /** One stage of making a world; every method is safe from any thread and does nothing outside a prep. */
    public static final class Stage {
        private final String id;
        private final int order;
        private final double seconds;
        private final Component label;
        private boolean openEnded;
        private volatile State state = State.PENDING;
        private volatile long began;
        private volatile long ended;
        private final java.util.concurrent.atomic.LongAdder done = new java.util.concurrent.atomic.LongAdder();
        private volatile long total;
        private volatile @Nullable Component detail;
        /** The part of the stage its counts fill now ({@link #share}), and the most it has shown. */
        private volatile double lo;
        private volatile double hi = 1;
        private double best;

        private Stage(String id, int order, double seconds, Component label) {
            this.id = id;
            this.order = order;
            this.seconds = seconds;
            this.label = label;
        }

        /** Marks a stage that ends when a later one begins, having no end of its own. */
        public Stage openEnded() {
            this.openEnded = true;
            return this;
        }

        public void begin() {
            begin(0);
        }

        /** Begins with {@code total} units of work to count off (0: uncounted). */
        public synchronized void begin(long total) {
            if (!running() || state == State.ACTIVE || state == State.DONE) {
                return;
            }
            long now = Util.getMillis();
            done.reset();
            this.total = Math.max(0, total);
            this.detail = null;
            this.lo = 0;
            this.hi = 1;
            this.best = 0;
            this.began = now;
            this.state = State.ACTIVE;
            beganAt(this, now);
        }

        /**
         * For a stage made of parts one after another: what it counts from now on fills only {@code from} to
         * {@code to} of its bar (0 to 1), so a new part's count starting again from nothing doesn't send the bar back.
         * Clears the count; until the part counts anything the bar waits at {@code from}.
         */
        public synchronized void share(double from, double to) {
            if (state == State.ACTIVE) {
                lo = Math.max(0, Math.min(1, from));
                hi = Math.max(lo, Math.min(1, to));
                total = 0;
                done.reset();
            }
        }

        /** Counts off {@code n} units. */
        public void advance(long n) {
            if (state == State.ACTIVE) {
                done.add(n);
            }
        }

        /** Sets the units done so far. */
        public void progress(long doneSoFar, long newTotal) {
            if (state == State.ACTIVE) {
                total = Math.max(0, newTotal);
                done.reset();
                done.add(doneSoFar);
            }
        }

        /** A line under the stage's name: what it's at now. */
        public void detail(@Nullable Component text) {
            if (state == State.ACTIVE) {
                detail = text;
            }
        }

        public synchronized void end() {
            if (state == State.ACTIVE) {
                endAt(Util.getMillis());
                ExileCore.LOGGER.info("World prep: {} in {}", english(), seconds(ended - began));
            }
        }

        public boolean active() {
            return state == State.ACTIVE;
        }

        private void endAt(long now) {
            ended = now;
            state = State.DONE;
        }

        private void close(long now) {
            if (state == State.ACTIVE) {
                endAt(now);
            } else if (state == State.PENDING) {
                state = State.SKIPPED;
            }
        }

        private synchronized void reset() {
            state = State.PENDING;
            done.reset();
            total = 0;
            detail = null;
            began = 0;
            ended = 0;
            lo = 0;
            hi = 1;
            best = 0;
        }

        private String english() {
            return label.getString();
        }

        private synchronized Row row(long now) {
            State st = state;
            long millis = switch (st) {
                case ACTIVE -> now - began;
                case DONE -> ended - began;
                default -> 0;
            };
            long d = done.sum();
            long t = total;
            boolean whole = lo == 0 && hi == 1;
            if (st == State.ACTIVE) {
                double part = t > 0 ? Math.min(1, (double) d / t)
                        : whole ? Math.min(0.95, 1 - Math.exp(-millis / 1000.0 / Math.max(1, seconds))) : 0;
                best = Math.max(best, lo + (hi - lo) * part);
            }
            return new Row(id, label, st, d, t, millis, seconds, detail, best, whole);
        }
    }
}
