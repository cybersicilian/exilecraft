package com.cybersicilian.exile.rules;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Pure rule for Via Romana night road elites (#3378; docs/inspiration/2026-12-06-mobs-for-scaling.md § P6 and § 3 row 6):
 * at most one named elite patrols a region's charted Via Romana per night in Act 2+ regions at that region's act level,
 * never by day and never below Act 2; its kill pays the region's road bounty and clears the region for that night.
 *
 * <p>Pure: zero Minecraft classes.
 */
public final class RoadElites {
    /** Earliest regional act that spawns night road elites. */
    public static final int MIN_ACT = 2;
    /** Base road bounty in copper per act (100 copper = 1 silver bead per act). */
    public static final long BASE_BOUNTY_COPPER = 100L;

    private RoadElites() {}

    /** Placement descriptor for one regional road elite. */
    public record EliteSpec(long regionKey, int act, int level, String title, long bountyCopper) {}

    /** Minimum Exile level for {@code act} in {@link Scaling#ACT_BANDS}. */
    public static int levelForAct(int act) {
        int clamped = Math.max(0, Math.min(act, Scaling.ACT_BANDS.length - 1));
        return Scaling.ACT_BANDS[clamped][0];
    }

    /** Copper road bounty for clearing an Act {@code act} region's night road elite (0 below Act 2). */
    public static long bountyForAct(int act) {
        return act < MIN_ACT ? 0L : (long) act * BASE_BOUNTY_COPPER;
    }

    /** Tracks active and slain road elites across regions for the current night index. */
    public static final class PatrolTracker {
        private long currentNight = Long.MIN_VALUE;
        private final Set<Long> activeRegions = new HashSet<>();
        private final Set<Long> clearedRegions = new HashSet<>();

        private void advanceNight(long nightIndex) {
            if (nightIndex != currentNight) {
                currentNight = nightIndex;
                activeRegions.clear();
                clearedRegions.clear();
            }
        }

        /**
         * Attempts to place a road elite in {@code regionKey} at {@code nightIndex}. Places at most one per region per
         * night when {@code night && onRoad && act >= MIN_ACT}.
         */
        public Optional<EliteSpec> tryPlace(long regionKey, int act, boolean night, boolean onRoad,
                                            long nightIndex, String title) {
            advanceNight(nightIndex);
            if (!night || !onRoad || act < MIN_ACT) return Optional.empty();
            if (activeRegions.contains(regionKey) || clearedRegions.contains(regionKey)) return Optional.empty();
            activeRegions.add(regionKey);
            return Optional.of(new EliteSpec(regionKey, act, levelForAct(act), title, bountyForAct(act)));
        }

        /** Records killing {@code regionKey}'s road elite at {@code nightIndex} and returns the bounty owed. */
        public long recordKill(long regionKey, int act, long nightIndex) {
            advanceNight(nightIndex);
            if (act < MIN_ACT || clearedRegions.contains(regionKey)) return 0L;
            activeRegions.remove(regionKey);
            clearedRegions.add(regionKey);
            return bountyForAct(act);
        }

        public boolean isActive(long regionKey) { return activeRegions.contains(regionKey); }

        public boolean isCleared(long regionKey) { return clearedRegions.contains(regionKey); }
    }
}
