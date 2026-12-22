package com.cybersicilian.exile.rules;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure provocation spawn rule (#3375; docs/inspiration/2026-12-06-mobs-for-scaling.md § P4 and § 3 row 3):
 * per-region action counters that warn when crossing {@code warnAt} and trigger a spawned response when crossing
 * {@code spawnAt}, resetting the counter and enforcing an act floor and cooldown.
 *
 * <p>Pure: zero Minecraft classes.
 */
public final class ProvocationRules {
    private ProvocationRules() {}

    /** Canonical outcome of advancing a provocation counter. */
    public enum Outcome {
        QUIET, WARN, SPAWN
    }

    /** One provocation table row: felling, over_hunting, deep_drilling, or custom data rows. */
    public record Row(String id, int minAct, int warnAt, int spawnAt, long cooldownTicks, String warningCue,
                      List<String> entities, int count, String dropItem) {
        public Row {
            entities = List.copyOf(entities);
            if (warnAt < 1) warnAt = 1;
            if (spawnAt <= warnAt) spawnAt = warnAt + 1;
            if (count < 1) count = 1;
            if (dropItem == null) dropItem = "";
        }
    }

    /** Result of recording one provocation step in a region. */
    public record Step(Outcome outcome, Row row, int counter) {}

    /** Key into regional counters: 8x8 chunk region key and provocation row id. */
    public record Key(long regionKey, String rowId) {}

    /** Tracks regional action counters and cooldowns across regions. */
    public static final class Tracker {
        private final Map<Key, Integer> counts = new HashMap<>();
        private final Map<Key, Long> lastSpawns = new HashMap<>();

        public int count(long regionKey, String rowId) {
            return counts.getOrDefault(new Key(regionKey, rowId), 0);
        }

        public long lastSpawn(long regionKey, String rowId) {
            return lastSpawns.getOrDefault(new Key(regionKey, rowId), Long.MIN_VALUE);
        }

        public void restore(long regionKey, String rowId, int count, long lastSpawnTick) {
            Key k = new Key(regionKey, rowId);
            if (count > 0) counts.put(k, count);
            if (lastSpawnTick != Long.MIN_VALUE) lastSpawns.put(k, lastSpawnTick);
        }

        public void reset(long regionKey, String rowId) {
            counts.remove(new Key(regionKey, rowId));
        }

        public Map<Key, Integer> allCounts() { return Map.copyOf(counts); }

        public Map<Key, Long> allLastSpawns() { return Map.copyOf(lastSpawns); }

        /**
         * Adds {@code amount} for {@code row} in {@code regionKey} at {@code act} and world {@code tick}. Returns
         * {@link Outcome#WARN} when crossing {@code warnAt}, {@link Outcome#SPAWN} when crossing {@code spawnAt} (which
         * clears the counter and begins cooldown), else {@link Outcome#QUIET}.
         */
        public Step record(long regionKey, Row row, int amount, int act, long tick) {
            return record(regionKey, row, row.id(), amount, act, tick);
        }

        /** A distinct counter key permits independent populations under the same rule. */
        public Step record(long regionKey, Row row, String counterId, int amount, int act, long tick) {
            Key key = new Key(regionKey, counterId);
            int before = counts.getOrDefault(key, 0);
            if (amount <= 0 || act < row.minAct()) {
                return new Step(Outcome.QUIET, row, before);
            }
            long last = lastSpawns.getOrDefault(key, Long.MIN_VALUE);
            if (last != Long.MIN_VALUE && tick - last < row.cooldownTicks()) {
                return new Step(Outcome.QUIET, row, before);
            }
            int after = (int) Math.min(Integer.MAX_VALUE, (long) before + amount);
            if (before < row.warnAt() && after >= row.warnAt()) {
                counts.put(key, Math.min(after, row.spawnAt() - 1));
                return new Step(Outcome.WARN, row, counts.get(key));
            }
            if (before < row.spawnAt() && after >= row.spawnAt()) {
                counts.remove(key);
                lastSpawns.put(key, tick);
                return new Step(Outcome.SPAWN, row, row.spawnAt());
            }
            counts.put(key, after);
            return new Step(Outcome.QUIET, row, after);
        }
    }
}
