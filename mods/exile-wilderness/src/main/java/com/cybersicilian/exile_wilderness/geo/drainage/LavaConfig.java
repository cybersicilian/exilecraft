package com.cybersicilian.exile_wilderness.geo.drainage;

import com.google.gson.JsonObject;

/**
 * Tuning for lava streams, from data/exile_wilderness/drainage/lava.json (docs/worldgen.md § Lava). Every number has a
 * default, so a file may name only what it changes.
 *
 * @param enabled    false lays no lava
 * @param ventRise   a vent's cell stands at least this many blocks over the sea's top
 * @param ventChance the share of the summits in a vent biome that hold a vent
 * @param ventSpacing the fewest cells between two vents
 * @param flows      the most flows a vent sends down its flanks (each down its own side, at least two headings apart)
 * @param minCells   the fewest cells a flow runs before it cools...
 * @param maxCells   ...and the most
 * @param minHalf    a flow's half-width at its vent, in blocks
 * @param maxHalf    its half-width once it has run spread cells
 * @param spread     cells over which a flow widens from minHalf to maxHalf
 * @param depth      the deepest lava stands in its channel, in blocks
 * @param scorch     blocks beyond the lava within which plants burn away and the ground is scorched
 * @param wind       how much a flow winds against a stream's swing (0 straight, at most Reach.MAX_WIND)
 */
public record LavaConfig(boolean enabled, int ventRise, double ventChance, int ventSpacing, int flows, int minCells,
                         int maxCells, double minHalf, double maxHalf, int spread, int depth, int scorch, double wind) {
    public static final LavaConfig DEFAULT = new LavaConfig(true, 40, 0.7, 4, 3, 4, 12, 1.2, 3.2, 6, 2, 4, 0.5);

    public static LavaConfig parse(JsonObject o) {
        LavaConfig d = DEFAULT;
        return new LavaConfig(
                !o.has("enabled") || o.get("enabled").getAsBoolean(),
                i(o, "vent_rise", d.ventRise), n(o, "vent_chance", d.ventChance), i(o, "vent_spacing", d.ventSpacing),
                i(o, "flows", d.flows), i(o, "min_cells", d.minCells), i(o, "max_cells", d.maxCells),
                n(o, "min_half_width", d.minHalf), n(o, "max_half_width", d.maxHalf), i(o, "spread", d.spread),
                i(o, "depth", d.depth), i(o, "scorch", d.scorch), n(o, "wind", d.wind));
    }

    /** A flow's half-width at the cell steps from its vent. */
    public double halfWidth(int steps) {
        return minHalf + (maxHalf - minHalf) * Math.min(1, (double) steps / Math.max(1, spread));
    }

    private static int i(JsonObject o, String k, int d) {
        return o.has(k) ? o.get(k).getAsInt() : d;
    }

    private static double n(JsonObject o, String k, double d) {
        return o.has(k) ? o.get(k).getAsDouble() : d;
    }
}
