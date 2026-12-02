package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageConfig;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.cybersicilian.exile_wilderness.world.rings.RingCells;
import java.nio.file.Path;

/**
 * A whole world's plan for a seed, without Minecraft: the overworld's real ring cells on its sphere (GeoFixtures.globe),
 * the shipped geography and drainage tuning, and a stand-in for the terrain noise (continents, ranges, hills, river
 * biomes, marshes, beaches, snow and woods), every field sampled where the column stands on the ball (docs/globe.md
 * rule 1). The drainage plan is solved over it as Drainage does in game: a grid of the plan's cells to the world border,
 * read as the sphere's map, every surface from the terrain.
 */
final class SeededWorld {
    static final int SEA = 63;
    private static final Path DRAINAGE = Path.of("src/main/resources/data/exile_wilderness/drainage/overworld.json");
    /** The world border's radius, which the drainage grid covers (rings/overworld.json world_border). */
    private static final int BORDER = 10_000;

    final long seed;
    final RingCells cells;
    final Terrain terrain;
    final Watercourses courses;
    final Geography geography;
    /** Milliseconds to read the plan's surface and solve it. */
    final long planMillis;

    private SeededWorld(long seed) {
        this.seed = seed;
        this.cells = GeoFixtures.globe(seed);
        double r = cells.sphereRadius();
        this.terrain = GeoFixtures.terrain((x, z) -> ground(seed, r, x, z), (x, z) -> height(seed, r, x, z));
        long t0 = System.nanoTime();
        DrainageConfig config = DrainageConfig.parse(GeoFixtures.read(DRAINAGE));
        DrainageGrid grid = DrainageGrid.around(BORDER, config.cell(), SEA, 2).onSphere(r);
        for (int k = 0; k < grid.cells(); k++) {
            grid.surface()[k] = grid.sink(k) ? 40
                    : height(seed, r, (int) grid.centre(grid.col(k)), (int) grid.centre(grid.row(k)));
        }
        Channel channel = new Channel(DrainagePlan.solve(grid, null, config), seed);
        this.courses = Watercourses.of(channel, config.riverArea());
        this.planMillis = (System.nanoTime() - t0) / 1_000_000;
        this.geography = new Geography(seed, cells, terrain, GeoFixtures.voices(),
                Geography.Config.parse(GeoFixtures.json("overworld.json")), Runnable::run, () -> courses);
    }

    static SeededWorld of(long seed) {
        return new SeededWorld(seed);
    }

    /** Value noise on the ball at the column, lattice {@code scale} blocks apart. */
    private static double field(long seed, double[] p, double scale, int salt) {
        return Seeded.noise3(seed, p[0] / scale, p[1] / scale, p[2] / scale, salt);
    }

    /** How far the column's continent stands out of the sea, in blocks (negative offshore); land round the Foundry. */
    private static double land(long seed, double[] p, double x, double z) {
        double c = 0.6 * field(seed, p, 2400, 11) + 0.3 * field(seed, p, 900, 12) + 0.1 * field(seed, p, 300, 13);
        c += 0.2 * Math.max(0, 1 - Math.hypot(x, z) / 3000);
        return (c - 0.45) * 300;
    }

    /** How near a river biome's line the column is: 0 on it, rising either side. */
    private static double riverLine(long seed, double[] p) {
        return Math.abs(field(seed, p, 800, 41) - 0.5);
    }

    static int height(long seed, double r, int x, int z) {
        double[] p = GlobeMap.toSphere(x, z, r);
        double land = land(seed, p, x, z);
        double belt = Math.max(0, field(seed, p, 3000, 21) - 0.5) * 2;
        double ridge = 1 - Math.abs(2 * field(seed, p, 600, 22) - 1);
        double hills = (0.7 * field(seed, p, 320, 31) + 0.3 * field(seed, p, 110, 32) - 0.5) * 36;
        double h = SEA + land + hills + (land > 0 ? belt * ridge * ridge * 170 : 0);
        double river = riverLine(seed, p);
        if (land > 4 && river < 0.03 && h > SEA + 1) { // a river biome's valley, eased down to just over the sea
            double t = river / 0.03;
            h = SEA + 1 + (h - SEA - 1) * t * t * (3 - 2 * t);
        }
        return (int) Math.round(h);
    }

    static Ground ground(long seed, double r, int x, int z) {
        double[] p = GlobeMap.toSphere(x, z, r);
        double land = land(seed, p, x, z);
        if (land > 4 && riverLine(seed, p) < 0.006) {
            return Ground.RIVER; // its water stands at the sea's top, inland
        }
        int h = height(seed, r, x, z);
        if (h < SEA - 1) {
            return Ground.OCEAN;
        }
        if (h <= SEA + 3 && land < 12) {
            return Ground.SHORE;
        }
        if (h >= SEA + 115) {
            return Ground.PEAK;
        }
        if (h >= SEA + 90) {
            return Ground.SNOW;
        }
        if (h < SEA + 16 && field(seed, p, 900, 51) > 0.68) {
            return Ground.MARSH;
        }
        if (field(seed, p, 1500, 61) > 0.74) {
            return Ground.DRY;
        }
        return field(seed, p, 500, 71) > 0.5 ? Ground.WOOD : Ground.OPEN;
    }
}
