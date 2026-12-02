package com.cybersicilian.exile.rules.weather;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Thunderheads over the cloud sea (#1608, the Welkin): above the clouds no rain falls, but storms tower up out of the
 * sea, and they build where warm air climbs, over the peaks that break it. Near each player, now and then, a cell
 * forms over the highest of a few sampled spots (more readily when that is a summit standing clear of the sea),
 * drifts with the wind, swells, holds and dies away. Each cell is a {@link Storm.Kind#THUNDER} storm with no rain, so
 * everything that asks whether it is thundering (the Storm Lens, the Gale Orrery, lightning seeking metal) works
 * above the clouds. Pure: the caller samples the ground and owns time.
 */
public final class CloudSea {
    private CloudSea() {}

    /**
     * How the sea's storms behave.
     *
     * @param every      seconds between a player's chances of a new cell nearby
     * @param chance     the chance then over open cloud
     * @param peakChance the chance when the highest spot sampled is a summit standing {@code peakRise} above the sea
     * @param reach      blocks around the player that cells form within, and that {@code maxNear} counts
     * @param samples    spots sampled for the highest
     * @param seaTop     the cloud sea's top (block height)
     * @param peakRise   blocks above the sea that make a summit
     * @param minRadius  smallest cell, blocks
     * @param maxRadius  largest cell, blocks
     * @param minLife    shortest life, seconds
     * @param maxLife    longest life, seconds
     * @param maxNear    no new cell while this many are within {@code reach}
     * @param flashes    lightning flashes a second at a cell's full strength
     */
    public record Config(int every, double chance, double peakChance, int reach, int samples, int seaTop, int peakRise,
                         double minRadius, double maxRadius, int minLife, int maxLife, int maxNear, double flashes) {
        /** About one cell in eight minutes over open cloud, one in three around a summit; three to eight minutes each. */
        public static Config welkin(int seaTop) {
            return new Config(60, 0.12, 0.33, 384, 8, seaTop, 48, 48, 112, 180, 480, 2, 0.2);
        }
    }

    /** The ground's height at a column (NaN where it isn't known: read as no ground). */
    @FunctionalInterface
    public interface Ground {
        double height(int x, int z);
    }

    /**
     * One thunderhead.
     *
     * @param id     stable while it lives
     * @param x      centre, block x
     * @param z      centre, block z
     * @param radius blocks it covers
     * @param vx     drift along x, blocks a second
     * @param vz     drift along z, blocks a second
     * @param age    seconds since it formed
     * @param life   seconds it lives
     */
    public record Cell(long id, double x, double z, double radius, double vx, double vz, int age, int life) {
        /** Whether the column at (px, pz) is under it. */
        public boolean covers(double px, double pz) {
            double dx = px - x, dz = pz - z;
            return dx * dx + dz * dz <= radius * radius;
        }

        /** 0 to 1: it builds over the first quarter of its life, holds, and fades over the last quarter. */
        public double strength() {
            if (life <= 0 || age >= life) return 0;
            double t = (double) age / life;
            return Math.min(1, Math.min(t, 1 - t) * 4);
        }

        public boolean spent() { return age >= life; }

        /** {@code seconds} on: older, and moved along its drift. */
        public Cell aged(int seconds) {
            return new Cell(id, x + vx * seconds, z + vz * seconds, radius, vx, vz, age + seconds, life);
        }

        /** As the pack's rules see it: a dry thunderstorm, as strong as it is now. */
        public Storm storm() {
            return new Storm(id, Storm.Kind.THUNDER, -1, x, z, radius, vx / 20, vz / 20, false, strength());
        }
    }

    /** Every cell {@code seconds} on, the spent ones gone. */
    public static List<Cell> age(List<Cell> cells, int seconds) {
        List<Cell> out = new ArrayList<>(cells.size());
        for (Cell c : cells) {
            Cell next = c.aged(seconds);
            if (!next.spent()) out.add(next);
        }
        return out;
    }

    /** How many cells cover or come within {@code reach} of (px, pz) (by their centres). */
    public static int near(List<Cell> cells, double px, double pz, double reach) {
        int n = 0;
        for (Cell c : cells) {
            double dx = c.x() - px, dz = c.z() - pz, r = reach + c.radius();
            if (dx * dx + dz * dz <= r * r) n++;
        }
        return n;
    }

    /**
     * A player's chance of a new cell (call every {@link Config#every} seconds for each player): none while
     * {@link Config#maxNear} are about; else over the highest of the sampled spots, more readily on a summit. The new
     * cell drifts at ({@code vx}, {@code vz}) blocks a second (the wind there).
     */
    public static Optional<Cell> build(Config c, List<Cell> cells, double px, double pz, Ground ground,
                                       RandomGenerator rng, long id, double vx, double vz) {
        if (near(cells, px, pz, c.reach()) >= c.maxNear()) return Optional.empty();
        double bestX = px, bestZ = pz, best = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < c.samples(); i++) {
            double angle = rng.nextDouble() * Math.PI * 2, dist = Math.sqrt(rng.nextDouble()) * c.reach();
            double sx = px + Math.cos(angle) * dist, sz = pz + Math.sin(angle) * dist;
            double h = ground.height((int) Math.floor(sx), (int) Math.floor(sz));
            if (Double.isNaN(h)) h = Double.NEGATIVE_INFINITY;
            if (i == 0 || h > best) {
                best = h;
                bestX = sx;
                bestZ = sz;
            }
        }
        boolean summit = best >= c.seaTop() + c.peakRise();
        if (rng.nextDouble() >= (summit ? c.peakChance() : c.chance())) return Optional.empty();
        double radius = c.minRadius() + rng.nextDouble() * (c.maxRadius() - c.minRadius());
        int life = c.minLife() + rng.nextInt(Math.max(1, c.maxLife() - c.minLife() + 1));
        return Optional.of(new Cell(id, bestX, bestZ, radius, vx, vz, 0, life));
    }

    /** The cells within {@code radius} of (px, pz) (by edge), as storms. */
    public static List<Storm> storms(List<Cell> cells, double px, double pz, double radius) {
        List<Storm> out = new ArrayList<>();
        for (Cell c : cells) {
            double dx = c.x() - px, dz = c.z() - pz, r = radius + c.radius();
            if (dx * dx + dz * dz <= r * r) out.add(c.storm());
        }
        return out;
    }

    /** The chance of a flash from {@code cell} in one second. */
    public static double flashChance(Config c, Cell cell) {
        return c.flashes() * cell.strength();
    }
}
