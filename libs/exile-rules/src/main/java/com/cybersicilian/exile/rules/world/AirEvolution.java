package com.cybersicilian.exile.rules.world;

import java.util.Map;

/**
 * Raids that grow with all the smoke ever made (Factorio's evolution; #1115, design-calls-factory-games row 10). A
 * level keeps a running total of the air its chunks emitted; evolution climbs from 0 toward 1 with it and never falls,
 * {@code 1 - 0.5^(total / half)}, so the first factory years matter most and it saturates instead of running away.
 * Scrubbing does not take the total back: a scrubber on the stack nets out its chunk's emission before it counts.
 */
public final class AirEvolution {
    private AirEvolution() {}

    /** 0 to 1 from the cumulative total; {@code half} is the total at which it reaches 0.5 (0 or less: always 0). */
    public static double of(double cumulative, double half) {
        if (half <= 0 || cumulative <= 0) return 0;
        return 1 - Math.pow(0.5, cumulative / half);
    }

    /** What one step adds to the total: each chunk's net emission, where positive. */
    public static double emitted(Map<Long, Double> emission) {
        double t = 0;
        for (double e : emission.values()) if (e > 0) t += e;
        return t;
    }
}
