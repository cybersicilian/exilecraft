package com.cybersicilian.exile.rules.alchemy;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Learning the map (Alchemy tab): the map is fogged at first and Alchemy levels clear it in rings (1, 20, 45, 70),
 * four equal bands of the inner map from the centre out. Each far region of the resonant base's outer ring clears
 * once you have used its fantasy element's reagent. First isolating an element at the Chemist's bench clears a patch of
 * the inner map around where its salt lands (chemistry-early.md §4.3, #1122), beside the rings. Fog clears by plan
 * position (x, y): depth (#1219) neither hides nor reveals.
 */
public final class AlchemyFog {
    public static final int RINGS = 4;

    private AlchemyFog() {}

    /** The ring a point sits in, 1 (centre) to 4 (inner edge); 0 for the outer ring. */
    public static int ringOf(AlchemyMap map, Vec2 p) {
        double d = p.length();
        if (d > map.innerRadius()) return 0;
        int ring = (int) Math.floor(d / (map.innerRadius() / RINGS)) + 1;
        return Math.min(RINGS, ring);
    }

    /** Whether a point is clear of fog for a brewer of this level who has used these elements' reagents. */
    public static boolean visible(AlchemyMap map, Vec2 p, int level, Set<String> usedElements) {
        int ring = ringOf(map, p);
        if (ring > 0) return ring <= AlchemySkill.fogRingsCleared(level);
        Optional<AlchemyMap.FarRegion> region = map.farRegionAt(p);
        return region.isPresent() && usedElements.contains(region.get().element());
    }

    /** As {@link #visible(AlchemyMap, Vec2, int, Set)}, and also clear within {@code radius} of an inner-map patch. */
    public static boolean visible(AlchemyMap map, Vec2 p, int level, Set<String> usedElements, List<Vec2> patches, double radius) {
        if (visible(map, p, level, usedElements)) return true;
        if (ringOf(map, p) == 0) return false;
        for (Vec2 c : patches) if (p.distance(c) <= radius) return true;
        return false;
    }

    /** Radius out to which the inner map is clear at this level. */
    public static double clearRadius(AlchemyMap map, int level) {
        return map.innerRadius() * AlchemySkill.fogRingsCleared(level) / RINGS;
    }
}
