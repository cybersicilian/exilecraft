package com.cybersicilian.exile_wilderness.world.rings;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * How far apart two biomes' places in the world are, so a stand-in fits the climate and the ground of the biome it
 * replaces. Plain numbers and a generic key, no Minecraft types, so it is tested without a game.
 *
 * <p>A biome's {@link Niche} has two parts. The climate map's part is where the world actually puts the biome: the mean
 * of the noise parameters over the columns it holds (temperature and humidity are the climate; continentalness,
 * erosion and weirdness are the ground's shape, which is Tectonic's terrain). The biome's own part is its temperature,
 * rainfall and whether it snows. Both count when both biomes were seen on the map; a biome too rare to be seen is
 * judged on its own part alone, weighted up to match.
 */
public final class ClimateMatch {
    /** Noise parameter order in {@link Niche#map}. */
    public static final int TEMPERATURE = 0, HUMIDITY = 1, CONTINENTALNESS = 2, EROSION = 3, WEIRDNESS = 4, DIMS = 5;
    /** Climate counts most, then the ground's broad shape; weirdness (peaks against valleys) least. */
    private static final double[] WEIGHT = {1.0, 1.0, 0.7, 0.7, 0.35};
    /** Snowing where the original rains (or the reverse) is the most visible break, so it costs the most. */
    static final double SNOW_BREAK = 1.0;
    /** Below this distance a biome may stand in for another; above it, the place would read wrong. */
    public static final double FITS = 0.45;

    private ClimateMatch() {
    }

    /**
     * A biome's place: {@code map} is the mean noise parameters where the climate map put it, or null when it was not
     * seen; {@code temperature} and {@code downfall} are the biome's own; {@code snowy} if its rain falls as snow.
     */
    public record Niche(double[] map, double temperature, double downfall, boolean snowy) {
    }

    /** Distance between two niches; 0 for the same place, about 1 or more for places that would read wrong. */
    public static double distance(Niche a, Niche b) {
        double own = 0.5 * Math.abs(a.temperature() - b.temperature()) + 0.35 * Math.abs(a.downfall() - b.downfall())
                + (a.snowy() == b.snowy() ? 0 : SNOW_BREAK);
        if (a.map() == null || b.map() == null) {
            return own * 2;
        }
        double sq = 0;
        for (int d = 0; d < DIMS; d++) {
            double diff = (a.map()[d] - b.map()[d]) * WEIGHT[d];
            sq += diff * diff;
        }
        return own + Math.sqrt(sq);
    }

    /**
     * The candidates nearest to {@code original}, nearest first: the best and any within {@code slack} of it (as a
     * fraction, plus a small floor), at most {@code max}. A caller picks among them per region so neighbouring regions
     * vary without leaving the climate. Empty when there are no candidates.
     */
    public static <T> List<T> nearest(Niche original, Collection<T> candidates, Function<T, Niche> niche,
                                      int max, double slack) {
        record Scored<T>(T value, double d) {
        }
        List<Scored<T>> scored = new ArrayList<>();
        for (T c : candidates) {
            scored.add(new Scored<>(c, distance(original, niche.apply(c))));
        }
        scored.sort(Comparator.comparingDouble(Scored::d));
        List<T> out = new ArrayList<>();
        if (scored.isEmpty()) {
            return out;
        }
        double limit = scored.get(0).d() * (1 + slack) + 0.03;
        for (Scored<T> s : scored) {
            if (out.size() >= max || s.d() > limit) {
                break;
            }
            out.add(s.value());
        }
        return out;
    }

    /**
     * The candidates within {@code reach} of {@code original}, nearest first (ties in the candidates' order), at most
     * {@code max}: the biomes that may share its climate slot (docs/biome-expansion.md). Unlike
     * {@link #nearest}, the limit is absolute, so the original itself (distance 0) doesn't shut its neighbours out.
     */
    public static <T> List<T> within(Niche original, Collection<T> candidates, Function<T, Niche> niche,
                                     double reach, int max) {
        return within(original, candidates, niche, reach, max, c -> false);
    }

    /**
     * As above, but the candidates {@code first} accepts take their places before the rest, nearest first among
     * themselves. A palette-only biome (#1654) is placed by sharing alone, while a candidate the climate map never
     * showed is judged on its own climate (doubled, {@link #distance}), so a rare biome with the slot's very
     * temperature and rainfall scores 0 and would always beat it (#1659).
     */
    public static <T> List<T> within(Niche original, Collection<T> candidates, Function<T, Niche> niche,
                                     double reach, int max, Predicate<T> first) {
        record Scored<T>(T value, double d, boolean first) {
        }
        List<Scored<T>> scored = new ArrayList<>();
        for (T c : candidates) {
            double d = distance(original, niche.apply(c));
            if (d <= reach) {
                scored.add(new Scored<>(c, d, first.test(c)));
            }
        }
        scored.sort(Comparator.comparing((Scored<T> s) -> !s.first()).thenComparingDouble(Scored::d));
        List<T> out = new ArrayList<>();
        for (int i = 0; i < scored.size() && out.size() < max; i++) {
            out.add(scored.get(i).value());
        }
        return out;
    }

    /** True when {@code stand} may stand in for {@code original} without the place reading wrong. */
    public static boolean fits(Niche original, Niche stand) {
        return distance(original, stand) <= FITS;
    }
}
