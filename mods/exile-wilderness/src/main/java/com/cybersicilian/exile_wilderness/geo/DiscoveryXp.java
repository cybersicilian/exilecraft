package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exploration XP for finding a place. Ian (2026-11-29): there must be more than enough places that everyone could
 * reach Exploration 99 by finding them all, with a bonus for being the first on the server to find a place.
 *
 * So the XP is sized from a budget rather than set by hand: the world's places (counted from each kind's density per
 * square kilometre over the area inside the border) at their kind's weight and their ring's factor must add up to
 * budget_multiple times the XP of level 99. A place found for the first time by you is worth its full share; being the
 * first on the server adds first_bonus on top. Each ring out is worth ring_growth times the one inside it (Ian,
 * 2026-12-02, #1734: the first finds were worth about 18 levels each), so the rings' shares of the land are measured
 * on the ball: the map's outer rings are drawn several times their size. A place off the overworld's map (a Nether
 * fortress, a Welkin summit) is worth what one in off_map_ring is. Coming back is worth nothing. Pure: no Minecraft
 * types; the region, peak and village densities come from the seeded census (#2975, tools/globe/census.mjs), the
 * rest are estimates.
 */
public record DiscoveryXp(long level99, double budgetMultiple, double firstBonus, double ringGrowth, int offMapRing,
                          Map<String, Kind> kinds) {
    /** A kind of place: how much one is worth against the others, and how many there are per square kilometre. */
    public record Kind(double weight, double perKm2) {
    }

    public static DiscoveryXp parse(JsonObject o) {
        Map<String, Kind> kinds = new LinkedHashMap<>();
        o.getAsJsonObject("kinds").entrySet().forEach(e -> {
            JsonObject k = e.getValue().getAsJsonObject();
            kinds.put(e.getKey(), new Kind(k.get("weight").getAsDouble(), k.get("per_km2").getAsDouble()));
        });
        return new DiscoveryXp(o.get("level_99_xp").getAsLong(), o.get("budget_multiple").getAsDouble(),
                o.get("first_bonus").getAsDouble(), o.get("ring_growth").getAsDouble(),
                o.get("off_map_ring").getAsInt(), kinds);
    }

    public double ringFactor(int ring) {
        return Math.pow(ringGrowth, Math.max(0, ring));
    }

    /** The ring a place at (x, z) is paid for: its cell's, those past the last ring with the last. */
    public static int ring(Cells cells, int x, int z) {
        return Math.min(cells.ringOf(cells.cellAt(x, z)), cells.ringCount() - 1);
    }

    /**
     * The XP one unit of weight is worth in the wake (ring 0), so that every place inside the border, found once each,
     * comes to the budget.
     */
    public double unit(Cells cells, int borderRadius) {
        return budgetMultiple * level99 / Math.max(1e-9, places(cells, borderRadius));
    }

    /** What finding one place of this kind in this ring is worth to you; first on the server adds the bonus. */
    public double xp(double unit, String kind, int ring, boolean firstOnServer) {
        Kind k = kinds.get(kind);
        if (k == null) {
            return 0;
        }
        return unit * k.weight() * ringFactor(ring) * (firstOnServer ? 1 + firstBonus : 1);
    }

    /** The XP all the world's places come to at this unit, found once each (no first bonuses). */
    public double total(double unit, Cells cells, int borderRadius) {
        return unit * places(cells, borderRadius);
    }

    /**
     * The world's places, each counted at its weight and ring factor: the rings' shares of the area sampled on a grid,
     * on a globe each sample weighed by the ball area it stands for.
     */
    private double places(Cells cells, int borderRadius) {
        double ball = cells.sphereRadius();
        double ringFactor = 0;
        double area = 0;
        int step = Math.max(64, borderRadius / 50);
        for (int x = -borderRadius; x <= borderRadius; x += step) {
            for (int z = -borderRadius; z <= borderRadius; z += step) {
                double d = Math.hypot(x, z);
                if (ball > 0 && d > borderRadius) {
                    continue; // past the disc: over the pole, the same ground again
                }
                double a = ball > 0 ? GlobeMap.areaScale(d, ball) : 1;
                ringFactor += a * ringFactor(ring(cells, x, z));
                area += a;
            }
        }
        // On a globe the places stand on the disc inside the border (#2975: the square counted 400 km2 where the map
        // holds 314); a flat grid keeps the square its loop walks.
        double side = 2.0 * borderRadius / 1000.0;
        double km2 = ball > 0 ? Math.PI * side * side / 4.0 : side * side;
        double weighted = 0;
        for (Kind k : kinds.values()) {
            weighted += k.weight() * k.perKm2() * km2;
        }
        return weighted * ringFactor / Math.max(1e-9, area);
    }
}
