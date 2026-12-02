package com.cybersicilian.exile_wilderness.geo;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A region's ground as the claims lattice reads it (Regions.outline): the lattice points inside it, and where it meets
 * each neighbour, as the lattice steps that cross from one to the other. This is the region graph: b neighbours a when
 * a's outline has steps to b, and the steps say where and over what ground they meet (RegionCrossings reads them). The
 * lattice stays on the map, {@code pitch} blocks between points (RegionClaims lays it), so the same steps are found
 * from either side of a border.
 *
 * @param key     the region
 * @param pitch   blocks between lattice points, on the map
 * @param points  every lattice point inside the region, in the flood's order (the same on every run)
 * @param borders per neighbour, in {@link #ORDER}, the steps from a point inside to the next point over, in it
 */
public record RegionOutline(Region.Key key, int pitch, List<Point> points, Map<Region.Key, List<Step>> borders) {
    /** Regions in a fixed order (ring, then slot), so neighbours and everything read from them come out the same. */
    public static final Comparator<Region.Key> ORDER = Comparator.comparingInt(Region.Key::ring)
            .thenComparingInt(Region.Key::sx).thenComparingInt(Region.Key::sz);

    /** A lattice point, in blocks. */
    public record Point(int x, int z) {
    }

    /** One lattice step out of the region: from a point inside (ix, iz) to the next point over (ox, oz), in the neighbour. */
    public record Step(int ix, int iz, int ox, int oz) {
        /** Where the step crosses the border, near enough: its middle. */
        public int midX() {
            return Math.floorDiv(ix + ox, 2);
        }

        public int midZ() {
            return Math.floorDiv(iz + oz, 2);
        }
    }

    public RegionOutline {
        points = List.copyOf(points);
        TreeMap<Region.Key, List<Step>> sorted = new TreeMap<>(ORDER);
        borders.forEach((k, v) -> sorted.put(k, List.copyOf(v)));
        borders = Collections.unmodifiableMap(sorted);
    }

    /** A region with no ground on the lattice: the Boundary Seas, or a home run folded away into a neighbour. */
    public static RegionOutline empty(Region.Key key, int pitch) {
        return new RegionOutline(key, pitch, List.of(), Map.of());
    }

    /** The regions it touches, in {@link #ORDER}. */
    public List<Region.Key> neighbours() {
        return List.copyOf(borders.keySet());
    }

    /** The steps from this region into another; empty when they don't touch. */
    public List<Step> border(Region.Key other) {
        return borders.getOrDefault(other, List.of());
    }
}
