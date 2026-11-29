package com.cybersicilian.exile.rules.multiblock;

import java.util.Map;

/**
 * A structure that checked out: which rotation of the pattern it stands in, where its front faces, and how many of
 * each addon kind it has ({@code addons}, capped at each kind's max; {@code found}, as many as were there).
 */
public record MultiblockMatch(int rotation, Facing facing, Map<String, Integer> addons, Map<String, Integer> found) {
    public MultiblockMatch {
        addons = Map.copyOf(addons);
        found = Map.copyOf(found);
    }

    /** The counted addons of one kind (0 if none). */
    public int addon(String kind) { return addons.getOrDefault(kind, 0); }
}
