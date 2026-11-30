package com.cybersicilian.exile_wilderness.geo;

/**
 * What geography reads from the world: the kind of ground at a column (from its biome, cheap) and the height of the
 * land there (from the terrain noise, dearer). Both must be pure functions of the seed, so names never depend on
 * what has generated. The mod reads them from the chunk generator; tests use a function.
 */
public interface Terrain {
    /** The broad kind of ground a column's biome is. */
    enum Ground {
        OCEAN, RIVER, SHORE, MARSH, WOOD, OPEN, DRY, SNOW, PEAK;

        public boolean water() {
            return this == OCEAN || this == RIVER;
        }
    }

    Ground ground(int x, int z);

    /** The land (or sea-floor) height at the column. */
    int height(int x, int z);

    int seaLevel();
}
