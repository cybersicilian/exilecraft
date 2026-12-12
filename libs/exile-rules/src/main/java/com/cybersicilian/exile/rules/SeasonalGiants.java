package com.cybersicilian.exile.rules;

import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Seasonal giant rules (#3381; docs/inspiration/2026-12-06-mobs-for-scaling.md § P11 & § 3 row 9): once per local winter
 * in each hemisphere (docs/seasons.md, #2322), a giant walks toward the biggest settlement in range and smashes what is
 * built. Pure Java with no Minecraft dependencies.
 */
public final class SeasonalGiants {
    public static final int ACT_MIN = 3;
    public static final int YEAR_DAYS = Reckonings.FALL.yearDays();
    public static final double DEFAULT_RANGE = 512.0;
    public static final String ENTITY_ID = "exile_legends:winter_giant";
    public static final String INVASION_ID = "exile_legends:winter_giant";
    public static final String UNLOCK_FLAG = "boss/splinter_matriarch";

    public enum Hemisphere {
        NORTH,
        SOUTH
    }

    /** Settlement candidate considered when a hemisphere enters its local winter. */
    public record TownCandidate(UUID id, double x, double z, int population, int tier, double latitude) {
        public TownCandidate {
            if (id == null) throw new IllegalArgumentException("town id required");
        }
    }

    private SeasonalGiants() {}

    /** Globe hemisphere for a signed latitude (equator and above north, negative south). */
    public static Hemisphere hemisphere(double latitude) {
        return latitude < 0.0 ? Hemisphere.SOUTH : Hemisphere.NORTH;
    }

    /** True when the climate at {@code latitude} is experiencing local winter on {@code dayOfYear}. */
    public static boolean isLocalWinter(double dayOfYear, double latitude) {
        return LocalSeason.at(dayOfYear, latitude).season() == Season.WINTER;
    }

    /** True when {@code latitude} lies in {@code hemisphere} and stands in its local winter. */
    public static boolean isWinterInHemisphere(double dayOfYear, double latitude, Hemisphere hemisphere) {
        return hemisphere != null && hemisphere(latitude) == hemisphere && isLocalWinter(dayOfYear, latitude);
    }

    /**
     * Contiguous winter-cycle index for {@code hemisphere}. Because winter in {@link Reckonings#FALL} falls in the last
     * quarter of the north's year (and half a year offset in the south), shifting southern calendar days by half a year
     * assigns one stable index to each unbroken local winter in either hemisphere.
     */
    public static long winterCycle(long calendarDay, Hemisphere hemisphere) {
        if (hemisphere == null) throw new IllegalArgumentException("hemisphere required");
        long shift = hemisphere == Hemisphere.NORTH ? 0L : YEAR_DAYS / 2L;
        return Math.floorDiv(calendarDay + shift, YEAR_DAYS);
    }

    /** Persistence key identifying one giant occurrence per {@code (hemisphere, winterCycle)}. */
    public static String claimKey(Hemisphere hemisphere, long winterCycle) {
        if (hemisphere == null) throw new IllegalArgumentException("hemisphere required");
        return hemisphere.name().toLowerCase(Locale.ROOT) + ":" + winterCycle;
    }

    /**
     * Picks the biggest settlement in {@code candidates} that sits in {@code hemisphere}, is in local winter on
     * {@code dayOfYear}, and (when {@code maxRange > 0}) lies within {@code maxRange} blocks of {@code (originX, originZ)}.
     */
    public static Optional<TownCandidate> pickTarget(Hemisphere hemisphere, double dayOfYear,
                                                   double originX, double originZ, double maxRange,
                                                   Collection<TownCandidate> candidates) {
        if (hemisphere == null || candidates == null || candidates.isEmpty()) return Optional.empty();
        Comparator<TownCandidate> order = Comparator
                .comparingInt(TownCandidate::population).reversed()
                .thenComparing(Comparator.comparingInt(TownCandidate::tier).reversed())
                .thenComparingDouble(t -> distSq(originX, originZ, t.x(), t.z()))
                .thenComparing(TownCandidate::id);

        return candidates.stream()
                .filter(t -> t != null && isWinterInHemisphere(dayOfYear, t.latitude(), hemisphere))
                .filter(t -> maxRange <= 0.0 || distSq(originX, originZ, t.x(), t.z()) <= maxRange * maxRange)
                .min(order);
    }

    /** Convenience overload without a radial range filter ({@code maxRange <= 0}). */
    public static Optional<TownCandidate> pickTarget(Hemisphere hemisphere, double dayOfYear,
                                                   Collection<TownCandidate> candidates) {
        return pickTarget(hemisphere, dayOfYear, 0.0, 0.0, -1.0, candidates);
    }

    private static double distSq(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2;
        double dz = z1 - z2;
        return dx * dx + dz * dz;
    }

    /** Tracks at most one giant claim per local winter in each hemisphere. */
    public static final class Tracker {
        private final Set<String> claimed = new HashSet<>();

        public boolean hasClaimed(Hemisphere hemisphere, long winterCycle) {
            return claimed.contains(claimKey(hemisphere, winterCycle));
        }

        public void markClaimed(Hemisphere hemisphere, long winterCycle) {
            claimed.add(claimKey(hemisphere, winterCycle));
        }

        public Set<String> snapshot() {
            return Set.copyOf(claimed);
        }

        public void restore(Collection<String> keys) {
            claimed.clear();
            if (keys != null) claimed.addAll(keys);
        }

        /**
         * If {@code hemisphere} has not yet claimed its giant for {@code calendarDay}'s winter cycle, selects the
         * biggest valid winter settlement in range and claims the cycle upon finding one.
         */
        public Optional<TownCandidate> poll(long calendarDay, Hemisphere hemisphere, double dayOfYear,
                                            double originX, double originZ, double maxRange,
                                            Collection<TownCandidate> candidates) {
            long cycle = winterCycle(calendarDay, hemisphere);
            if (hasClaimed(hemisphere, cycle)) return Optional.empty();
            Optional<TownCandidate> target = pickTarget(hemisphere, dayOfYear, originX, originZ, maxRange, candidates);
            target.ifPresent(t -> markClaimed(hemisphere, cycle));
            return target;
        }
    }
}
