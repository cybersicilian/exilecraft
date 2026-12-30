package com.cybersicilian.exile.rules.command;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Instructions for a site. Priority governs the next job a free hand seeks. A bill is a forecast, never a payment. */
public final class BuildQueue {
    private BuildQueue() {}

    public enum Mode {
        FIRST, NORMAL, PAUSED, DRAFT;

        public boolean held() { return this == PAUSED || this == DRAFT; }

        public static Mode saved(String id) {
            for (Mode m : values()) if (m.name().equals(id)) return m;
            return NORMAL;
        }

        public Mode prioritize() { return this == FIRST ? NORMAL : FIRST; }
    }

    /** Stable across saves. A reply for an earlier stage, or before somebody changed the order, cannot apply. */
    public record Policy(Mode mode, Mode resume, long revision) {
        public static final Policy DEFAULT = new Policy(Mode.NORMAL, Mode.NORMAL, 0);

        /** A draft occupies land. Only its first TOGGLE can put it on the active queue. */
        public static final Policy DRAFT = new Policy(Mode.DRAFT, Mode.NORMAL, 0);

        public boolean paused() { return mode.held(); }
        public boolean erasable(long seen) { return seen == revision && mode == Mode.DRAFT; }

        public Optional<Policy> change(long seen, Change action) {
            if (seen != revision || action == Change.PRIORITY && paused()) return Optional.empty();
            // Erasure is a guarded change of the town's site list. It can never activate or pause work.
            return switch (action) {
                case ERASE_DRAFT -> Optional.empty();
                case PRIORITY -> Optional.of(new Policy(mode.prioritize(), Mode.NORMAL, revision + 1));
                case TOGGLE -> Optional.of(paused() ? new Policy(resume, Mode.NORMAL, revision + 1)
                        : new Policy(Mode.PAUSED, mode, revision + 1));
            };
        }
    }

    public enum Change { PRIORITY, TOGGLE, ERASE_DRAFT }

    /** Work is handed out before it stands. Save 100 percent for the finished building. */
    public static int progress(int cursor, int outstanding, int skipped, int steps) {
        long placed = Math.max(0L, (long) cursor - outstanding - skipped);
        return (int) Math.min(99L, placed * 100 / Math.max(1, steps));
    }

    /** Walk bills in queue order. Paused lots can show what is on hand but have no claim on it. */
    public static final class Stock<K> {
        private final Map<K, Long> free;

        public Stock(Map<K, Long> available) { free = new HashMap<>(available); }

        public int available(K key, int required, boolean paused) {
            long have = Math.max(0L, free.getOrDefault(key, 0L));
            if (!paused) free.put(key, Math.max(0L, have - Math.max(0, required)));
            return (int) Math.min(Integer.MAX_VALUE, have);
        }
    }
}
