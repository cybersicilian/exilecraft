package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile.rules.realm.world.Feature;
import java.util.List;

/**
 * Something else the world plan knows of a region at seed time (#1674): ore bodies, cave mouths, volcanic ground,
 * other generators' structure starts. {@link RegionFeatures} reads the terrain's own features; each source adds its
 * features after them, in the order the sources were given. A source must be a pure function of the seed and the
 * region, safe on any thread, and must claim no name: it is asked on the survey's pool
 * ({@link RegionFeatures#prepare}) as well as on the reading's thread.
 */
@FunctionalInterface
public interface SeedSource {
    /** The source's features inside the region, in a fixed order; empty for a region with no ground on the lattice. */
    List<Feature> in(RegionOutline outline);
}
