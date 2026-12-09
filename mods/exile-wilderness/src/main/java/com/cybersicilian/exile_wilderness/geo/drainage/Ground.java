package com.cybersicilian.exile_wilderness.geo.drainage;

/** The ground's height at a column, as the terrain makes it (before anything is built). Must be safe from any thread. */
@FunctionalInterface
public interface Ground {
    /** No nearby answer to start from. */
    int NO_GUESS = Integer.MIN_VALUE;

    /**
     * The y of the top solid block at (x, z).
     *
     * @param guess a nearby column's answer, where a reader can start its search, or {@link #NO_GUESS}
     */
    int at(int x, int z, int guess);
}
