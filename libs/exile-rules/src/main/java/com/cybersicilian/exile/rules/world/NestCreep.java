package com.cybersicilian.exile.rules.world;

import java.util.Optional;

/**
 * Nests creep (#1146, biters played for horror): a nest spreads a blight round itself, and now and then founds a new
 * nest a step closer to the strongest polluter in reach. Pure rules, no Minecraft types: which column a blight sample
 * reads, how likely a nest is to creep in one pollution step, and where the new nest goes. Exile Core's pollution step
 * runs them on the nests it finds among block entities, so nothing is ticked per block.
 */
public final class NestCreep {
    private NestCreep() {}

    /**
     * A column in the disc of {@code radius} round a nest, from two uniform draws in [0, 1): {@code {dx, dz}}. The
     * square root spreads samples evenly over the disc's area rather than bunching them at the middle.
     */
    public static int[] column(int radius, double u, double v) {
        double r = Math.sqrt(u) * radius, a = v * Math.PI * 2;
        return new int[] {(int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r)};
    }

    /** The chance that a nest creeps in one step of {@code stepSeconds}, to creep about once per {@code minutes}. */
    public static double chance(double stepSeconds, double minutes) {
        if (minutes <= 0 || stepSeconds <= 0) return 0;
        return Math.min(1, stepSeconds / (minutes * 60));
    }

    /**
     * Where a nest at ({@code nx}, {@code nz}) founds the next one, creeping on a polluter at ({@code px}, {@code pz}):
     * {@code step} blocks straight toward it, turned by {@code wobble} radians so a line of nests bends like a growth,
     * not a ruler. Empty when the nest is already within {@code stopShort + step} of the polluter: nests besiege a
     * factory from its edge and never found inside it, so the creep halts where a defence can meet it.
     */
    public static Optional<int[]> spot(int nx, int nz, int px, int pz, int step, int stopShort, double wobble) {
        double dx = px - nx, dz = pz - nz, d = Math.sqrt(dx * dx + dz * dz);
        if (step <= 0 || d < stopShort + step) return Optional.empty();
        double a = Math.atan2(dz, dx) + wobble;
        return Optional.of(new int[] {nx + (int) Math.round(Math.cos(a) * step), nz + (int) Math.round(Math.sin(a) * step)});
    }

    /** Whether a spot is at least {@code min} blocks (horizontally) from the level's spawn: the act ring's line. */
    public static boolean farFromSpawn(int x, int z, int spawnX, int spawnZ, int min) {
        double dx = x - spawnX, dz = z - spawnZ;
        return dx * dx + dz * dz >= (double) min * min;
    }
}
