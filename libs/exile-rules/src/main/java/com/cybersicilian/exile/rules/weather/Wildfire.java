package com.cybersicilian.exile.rules.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Wildfire: lightning on tinder-dry land lights a fire that runs downwind. Land is tinder when no rain has fallen on
 * it for {@link Config#dryDays} game days (half that in summer, twice in winter) and its biome is warm enough and not
 * wet (jungles and swamps don't burn this way). A lit wildfire is a front: every step it moves downwind and lights the
 * fuel at its edge; it dies when rain falls on it, when it finds no fuel for a few steps (a firebreak, a river, bare
 * stone), or when it has burned its life out. Vanilla fire does the burning; the front only carries it.
 */
public final class Wildfire {
    /**
     * @param dryDays         game days without rain before land is tinder
     * @param minTemperature  a biome's base temperature must be at least this (no wildfire on snow)
     * @param maxDownfall     and its downfall at most this (no wildfire in jungle or swamp)
     * @param stepTicks       ticks between steps of a front
     * @param lifeSteps       steps a front lives at most
     * @param ignitionsPerStep fires a step lights at most
     * @param reach           blocks ahead of the front's centre that it lights, before wind
     * @param starvedSteps    steps in a row without fuel that put a front out
     * @param maxFronts       fronts alive at once in one world, so one bad summer can't run away with the server
     */
    public record Config(double dryDays, double minTemperature, double maxDownfall, int stepTicks, int lifeSteps,
            int ignitionsPerStep, int reach, int starvedSteps, int maxFronts) {
        public static final Config DEFAULT = new Config(3, 0.5, 0.8, 40, 90, 6, 4, 4, 4);
    }

    /** The season's effect on drying: summer dries land twice as fast, winter half as fast. */
    public enum Season { SPRING, SUMMER, AUTUMN, WINTER, NONE }

    private Wildfire() {}

    /** Ticks without rain after which land is tinder, in the given season. */
    public static long tinderAfter(Config c, Season season) {
        double days = switch (season) {
            case SUMMER -> c.dryDays() / 2;
            case WINTER -> c.dryDays() * 2;
            default -> c.dryDays();
        };
        return (long) (days * Forecast.DAY);
    }

    /** Whether land that last saw rain {@code ticksSinceRain} ago, in a biome of this temperature and downfall, burns. */
    public static boolean tinder(Config c, long ticksSinceRain, double temperature, double downfall, Season season) {
        return temperature >= c.minTemperature() && downfall <= c.maxDownfall() && ticksSinceRain >= tinderAfter(c, season);
    }

    /**
     * Where one step lights fires, as (dx, dz) offsets from the front's centre: a fan pointing downwind, narrower and
     * longer the stronger the wind. {@code windX, windZ} is the wind's push (blocks per tick, any scale; only the
     * direction and a rough strength matter); with no wind the fan is a full circle.
     */
    public static List<int[]> sparks(Config c, double windX, double windZ, RandomGenerator rng) {
        double speed = Math.hypot(windX, windZ);
        double heading = Math.atan2(windZ, windX);
        double spread = speed < 1e-6 ? Math.PI : Math.PI / (2 + 4 * Math.min(1, speed));
        int reach = c.reach() + (int) Math.round(c.reach() * Math.min(1, speed));
        List<int[]> out = new ArrayList<>(c.ignitionsPerStep());
        for (int i = 0; i < c.ignitionsPerStep(); i++) {
            double a = heading + (rng.nextDouble() * 2 - 1) * spread;
            double r = 1 + rng.nextDouble() * (reach - 1);
            out.add(new int[] {(int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r)});
        }
        return out;
    }

    /** How far the front's centre moves downwind each step, in blocks: 1 in a breeze, up to 3 in a gale. */
    public static double drift(double windX, double windZ) {
        return 1 + 2 * Math.min(1, Math.hypot(windX, windZ));
    }
}
