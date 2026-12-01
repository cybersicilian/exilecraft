package com.cybersicilian.exile_legends.raids;

import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.Random;

/**
 * Burrowers erupt (biters played for horror, docs/invasions-and-defense.md): over a heavily polluted town part of a
 * wave doesn't march in, it bursts up out of the ground inside the town, near what the wave is going for, after a
 * short tremor that tells the defenders where. MineTorio's concrete (the {@code #exile_legends:stops_burrowers} tag)
 * stops it: no eruption comes up through it, which is MineTorio's own counter to its burrowers. No Minecraft types.
 *
 * <pre>"eruption": {"min_pollution": 0.4, "share": 0.34, "delay_seconds": 25, "warning_seconds": 3}</pre>
 * In a raid force, {@code share} of the band (at least one) comes from its {@code sapper} role and erupts; in an
 * invasion the {@code erupter} groups do, and {@code share} is unused. Below {@code min_pollution} they march in.
 *
 * @param minPollution   the town's air pressure (0 to 1) from which they erupt
 * @param share          of a raid band that erupts
 * @param delaySeconds   after the band or wave is sent, when the tremor starts
 * @param warningSeconds how long the ground trembles over the spot before they burst out
 */
public record Eruption(double minPollution, double share, int delaySeconds, int warningSeconds) {
    /** An eruption comes up this far (at least) from what the wave goes for, so it isn't on top of the defenders. */
    public static final int RING_MIN = 6;
    /** And at most this far. */
    public static final int RING_MAX = 24;
    /** Spots tried before the erupters give up and march in with the rest. */
    public static final int TRIES = 16;

    /** Whether a spot's column is open to an eruption: loaded, firm ground with room, and no burrow-proof floor. */
    @FunctionalInterface
    public interface Ground {
        boolean open(int x, int z);
    }

    /** Whether a town under this air brings the burrowers up inside it. */
    public boolean erupts(double pollution) {
        return pollution >= minPollution;
    }

    /** How many of a band of {@code band} erupt: its share, at least one, never the whole band past one. */
    public int count(int band) {
        if (band <= 0 || share <= 0) return 0;
        return Math.min(band, Math.max(1, (int) Math.round(band * share)));
    }

    /**
     * Where an eruption comes up: a column {@link #RING_MIN} to {@link #RING_MAX} blocks from the goal (the polluter,
     * or the town's centre) that is inside the town's ground ({@code townRadius} of its centre) and open; empty when
     * {@link #TRIES} draws find none (a town floored in concrete has none).
     */
    public static Optional<int[]> spot(int goalX, int goalZ, int centerX, int centerZ, int townRadius, Random rng, Ground ground) {
        for (int i = 0; i < TRIES; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = RING_MIN + rng.nextDouble() * (RING_MAX - RING_MIN);
            int x = goalX + (int) Math.round(Math.cos(a) * r), z = goalZ + (int) Math.round(Math.sin(a) * r);
            double dx = x - centerX, dz = z - centerZ;
            if (dx * dx + dz * dz > (double) townRadius * townRadius) continue;
            if (ground.open(x, z)) return Optional.of(new int[] {x, z});
        }
        return Optional.empty();
    }

    /** The optional {@code "eruption"} block of a force or invasion file; throws naming what is wrong. */
    public static Optional<Eruption> parse(String id, JsonObject o) {
        if (!o.has("eruption")) return Optional.empty();
        JsonObject e = o.getAsJsonObject("eruption");
        double line = e.has("min_pollution") ? e.get("min_pollution").getAsDouble() : 0.4;
        double share = e.has("share") ? e.get("share").getAsDouble() : 0.34;
        int delay = e.has("delay_seconds") ? e.get("delay_seconds").getAsInt() : 25;
        int warning = e.has("warning_seconds") ? e.get("warning_seconds").getAsInt() : 3;
        if (share < 0 || share > 1 || delay < 0 || warning < 1) {
            throw new IllegalArgumentException(id + ": an eruption's share is 0 to 1, its delay 0 or more, its warning 1 or more");
        }
        return Optional.of(new Eruption(line, share, delay, warning));
    }
}
