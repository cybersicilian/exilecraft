package com.cybersicilian.exile.rules.sea;

import java.util.Optional;

/** Deterministic, bounded survey for one sea capital. Terrain is supplied by the host world. */
public final class HoldSite {
    public static final int GRID = 65, SPACING = 256, COUNT = GRID * GRID, FOOTPRINT = 24;
    public static final int MIN_FLOOR = -469, MAX_FLOOR = -100, MAX_SLOPE = 20;

    private HoldSite() {}

    @FunctionalInterface public interface Floor { double at(int x, int z); }
    public record Site(int x, int z, int floor) {}

    /** A permutation of the candidate grid: independent of chunk generation and exploration order. */
    public static Optional<Site> choose(long seed, Floor floor) {
        int start = (int) Math.floorMod(seed ^ (seed >>> 32), COUNT);
        // COUNT is odd and divisible by 5 and 13; this fixed stride is coprime to it.
        for (int i = 0; i < COUNT; i++) {
            int n = (start + i * 31) % COUNT;
            int x = (n % GRID - GRID / 2) * SPACING + 8;
            int z = (n / GRID - GRID / 2) * SPACING + 8;
            double centre = floor.at(x, z);
            if (!valid(centre)) continue;
            boolean viable = true;
            double low = centre, high = centre;
            for (int dx = -FOOTPRINT; dx <= FOOTPRINT && viable; dx += FOOTPRINT) {
                for (int dz = -FOOTPRINT; dz <= FOOTPRINT; dz += FOOTPRINT) {
                    double h = floor.at(x + dx, z + dz);
                    if (!valid(h)) { viable = false; break; }
                    low = Math.min(low, h);
                    high = Math.max(high, h);
                    if (high - low > MAX_SLOPE) { viable = false; break; }
                }
            }
            if (viable) return Optional.of(new Site(x, z, (int) Math.ceil(centre)));
        }
        return Optional.empty();
    }

    private static boolean valid(double floor) {
        return Double.isFinite(floor) && floor >= MIN_FLOOR && floor <= MAX_FLOOR;
    }
}
