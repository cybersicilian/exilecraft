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
    private static final int CLOUDS = 224;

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
        karst = living ? new Karst(model) : null;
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

    Karst karst() {
        return karst;
    }

    /** How much of the relief a place takes: none at sea, on the Foundry's land or near the clouds. */
    private double weight(int x, int z, double height) {
        if (height <= 63 || height >= CLOUDS) return 0;
        double radius = Math.hypot(x, z);
        if (radius <= FOUNDRY || radius >= shore) return 0;
        return ease((radius - FOUNDRY) / TRANSITION) * ease((shore - radius) / TRANSITION)
                * ease((height - 63) / 12) * ease((CLOUDS - height) / 80);
    }

    /** The ground in blocks with the relief and the ridges, before a cave mouth or an arch is cut. */
    double ridged(int x, int z, double height, Highlands.Vault vault) {
        double weight = weight(x, z, height);
        if (weight == 0) return height;
        // At street elevation the full Flight profile is recovered. Carry the same
        // variations up the foothills without levelling the ranges or raising sea beds.
        int h = BASE + model.height(x, z);
        double delta = h - STREET;
        if (!living()) return height + weight * delta;
        // Leave the pack's continental profile and cloud threshold in charge.
        Highlands highlands = karst.highlands();
        delta += Math.min(highlands.rise(x, z, h, vault), Math.min(124, CLOUDS - height - delta));
        double ground = height + weight * delta;
        return Math.max(ground, Math.min(CLOUDS, ground + highlands.crown(x, z, ground, vault)));
    }

    double offset(int x, int z, double original, Karst.Ground ground) {
        double height = Lift.height(original);
        if (weight(x, z, height) == 0) return original;
        double ridged = ridged(x, z, height, living() ? karst.vault(x, z, ground) : null);
        if (living()) {
            int h = (int) Math.round(ridged);
            ridged += karst.surface(x, z, h, ground) - h;
        }
        return original + (ridged - height) / Lift.BLOCKS_PER_OFFSET;
    }
}
