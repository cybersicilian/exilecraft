package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.google.gson.JsonObject;

/**
 * The shape of a sea region's water, so the map isn't a wall of "Seas" (Ian, 2026-12-01: "bodies of water need more
 * variety"). Rays go out from the region's middle on evenly spread bearings, each until it meets land or runs out of
 * reach, and the pattern of hits says what the water is:
 * <ul>
 *   <li>a <b>strait</b>: land close on two opposite bearings (the narrowest crossing under strait_width) and open water
 *       in at least two separate directions, so it runs between two shores and out at both ends;</li>
 *   <li>a <b>bay</b>: land on at least bay_hits bearings with the open ones (if any) all together, so the water is held
 *       on most sides and opens one way;</li>
 *   <li>the open <b>deeps</b>: land on open_hits bearings or fewer;</li>
 *   <li>else a plain <b>sea</b> among the islands.</li>
 * </ul>
 * Lengths are in region spacings, so the reading scales with region_size. Pure: the terrain's ground is all it reads
 * (rays x reach / step biome lookups a region, a few hundred). On the 2026-12-01 export of seed 7345393490440590965 it
 * read 210 sea regions as 147 seas, 30 straits, 26 bays and 7 deeps.
 */
public record SeaShape(int rays, double reach, double straitWidth, int bayHits, int openHits) {
    public static final SeaShape DEFAULT = new SeaShape(16, 1.5, 0.67, 11, 3);

    /** From overworld.json's sea_shape (reach and strait_width in region spacings); missing keys keep the defaults. */
    public static SeaShape parse(JsonObject o) {
        if (o == null) {
            return DEFAULT;
        }
        return new SeaShape(o.has("rays") ? o.get("rays").getAsInt() : DEFAULT.rays,
                o.has("reach") ? o.get("reach").getAsDouble() : DEFAULT.reach,
                o.has("strait_width") ? o.get("strait_width").getAsDouble() : DEFAULT.straitWidth,
                o.has("bay_hits") ? o.get("bay_hits").getAsInt() : DEFAULT.bayHits,
                o.has("open_hits") ? o.get("open_hits").getAsInt() : DEFAULT.openHits);
    }

    /** The kind of water a sea region is, read from (x, z), its middle; regionSize scales reach and width. */
    public RegionKind classify(Terrain terrain, int x, int z, int regionSize) {
        int n = Math.max(8, rays - rays % 2); // an even count, so every bearing has its opposite
        double far = reach * regionSize;
        double step = Math.max(16, far / 48);
        double[] hit = new double[n]; // distance to land on each bearing, or -1 for none in reach
        int hits = 0;
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n;
            hit[i] = -1;
            for (double t = step; t <= far; t += step) {
                if (terrain.ground((int) Math.round(x + t * Math.cos(a)), (int) Math.round(z + t * Math.sin(a))) != Ground.OCEAN) {
                    hit[i] = t;
                    hits++;
                    break;
                }
            }
        }
        int openRuns = 0; // separate stretches of open bearings round the circle
        double narrowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            if (hit[i] < 0 && hit[(i + n - 1) % n] >= 0) {
                openRuns++;
            }
            int o = (i + n / 2) % n;
            if (i < n / 2 && hit[i] >= 0 && hit[o] >= 0) {
                narrowest = Math.min(narrowest, hit[i] + hit[o]);
            }
        }
        double scaled = n / 16.0; // the hit counts are given for sixteen bearings
        if (hits == 0) {
            return RegionKind.DEEPS;
        }
        if (openRuns >= 2 && narrowest <= straitWidth * regionSize) {
            return RegionKind.STRAIT;
        }
        if (hits >= bayHits * scaled && openRuns <= 1) {
            return RegionKind.BAY;
        }
        return hits <= openHits * scaled ? RegionKind.DEEPS : RegionKind.SEA;
    }
}
