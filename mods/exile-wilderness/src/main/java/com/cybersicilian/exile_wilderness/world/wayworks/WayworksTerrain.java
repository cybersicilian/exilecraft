package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.world.sky.Lift;

/** Flight supplies the local channel, bank and hill profile on the pack's continents.
 * Keep the entire Foundry exclusion and fade out before the Boundary Seas' shore.
 * High peaks retain the same offset for the Welkin crossing and its reach test.
 */
final class WayworksTerrain {
    private static final int FOUNDRY = 512;
    private static final int TRANSITION = 192;
    private static final int BASE = 54;
    private static final int STREET = 77;

    private final Relief model;
    private final long seed;
    private final int shore;
    private final Karst karst;

    WayworksTerrain(long seed, int shore) {
        this(seed, shore, false);
    }

    WayworksTerrain(long seed, int shore, boolean living) {
        this.seed = seed;
        this.shore = shore;
        this.model = Relief.forSeed(seed);
        karst = living ? new Karst(model, (x,z) -> BASE + model.height(x,z)) : null;
    }

    boolean living() {
        return karst != null;
    }

    long seed() {
        return seed;
    }

    int shore() {
        return shore;
    }

    private static double ease(double t) {
        t = Math.clamp(t, 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    double offset(int x, int z, double original) {
        double height = Lift.height(original);
        if (height <= 63 || height >= 224) return original;
        double radius = Math.hypot(x, z);
        if (radius <= FOUNDRY || radius >= shore) return original;
        double weight = ease((radius - FOUNDRY) / TRANSITION) * ease((shore - radius) / TRANSITION)
                * ease((height - 63) / 12) * ease((224 - height) / 80);
        // At street elevation the full Flight profile is recovered. Carry the same
        // variations up the foothills without levelling the ranges or raising sea beds.
        int h = BASE + model.height(x, z);
        double delta = h - STREET;
        if (living()) {
            // Leave the pack's continental profile and cloud threshold in charge.
            double local = karst.surface(x, z, h) - h;
            delta += Math.min(local, Math.min(124, 224 - height - delta));
        }
        return original + weight * delta / Lift.BLOCKS_PER_OFFSET;
    }
}
