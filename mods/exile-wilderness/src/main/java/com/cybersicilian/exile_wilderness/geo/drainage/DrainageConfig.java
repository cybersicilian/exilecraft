package com.cybersicilian.exile_wilderness.geo.drainage;

import com.google.gson.JsonObject;

/**
 * Tuning for the drainage plan, from data/exile_wilderness/drainage/overworld.json. Every number has a default, so a
 * file may name only what it changes.
 *
 * @param enabled     false leaves the land as the terrain made it
 * @param cell        blocks per side of the plan's grid cells
 * @param streamArea  catchment (in cells of full rain) a stream needs before it shows
 * @param dryFloor    the least rain the driest climate gets, as a share of the wettest's
 * @param lakeDepth   a basin no stream runs through still holds a lake when at least this deep...
 * @param lakeCells   ...and at least this many cells across
 * @param lakeMaxDepth deepest a lake stands over its floor; deeper basins drain underground below their brim
 * @param lakeMaxCells most cells a lake covers; a bigger basin's lake stands lower and drains underground
 * @param minHalf     the half-width every stream has in blocks, before what it carries adds to it
 * @param widthScale  half-width added per square root of catchment over widthArea
 * @param widthArea   the catchment (in cells of full rain) that adds one widthScale; at streamArea, a headwater's width
 * @param maxHalf     the widest half-width
 * @param tunnelCover ground deeper than this over a stream makes a tunnel rather than an open cut (a gorge up to
 *                    this deep); a river is cut open however deep ({@link #tunnels}); the valley's sides are cut no
 *                    deeper than this either
 * @param headroom    air over a tunnel's water
 * @param jitter      how far a cell's node wanders from its centre, as a share of the cell
 * @param bow         how much reaches wind from side to side: 0.15 the usual swing, 0 straight, at most 1.5 times
 *                    the usual
 * @param current     the push a river biome's current gives what floats or swims in it, blocks per tick per tick (the
 *                    plan's own streams run by their water)
 * @param riverArea   catchment at its end that makes a stream's course a river, for its name
 */
public record DrainageConfig(boolean enabled, int cell, double streamArea, double dryFloor, int lakeDepth, int lakeCells,
                             int lakeMaxDepth, int lakeMaxCells, double minHalf, double widthScale, double widthArea,
                             double maxHalf, int tunnelCover, int headroom, double jitter, double bow, double current,
                             double riverArea) {
    public static final DrainageConfig DEFAULT = new DrainageConfig(true, 32, 8, 0.15, 3, 2, 12, 600, 0.4, 1.7, 8, 16.0,
            8, 2, 0.3, 0.15, 0.015, 200);

    public static DrainageConfig parse(JsonObject o) {
        DrainageConfig d = DEFAULT;
        return new DrainageConfig(
                !o.has("enabled") || o.get("enabled").getAsBoolean(),
                i(o, "cell", d.cell), n(o, "stream_area", d.streamArea), n(o, "dry_floor", d.dryFloor),
                i(o, "lake_depth", d.lakeDepth), i(o, "lake_cells", d.lakeCells),
                i(o, "lake_max_depth", d.lakeMaxDepth), i(o, "lake_max_cells", d.lakeMaxCells),
                n(o, "min_half_width", d.minHalf), n(o, "width_scale", d.widthScale), n(o, "width_area", d.widthArea),
                n(o, "max_half_width", d.maxHalf),
                i(o, "tunnel_cover", d.tunnelCover), i(o, "headroom", d.headroom),
                n(o, "jitter", d.jitter), n(o, "bow", d.bow), n(o, "current", d.current),
                n(o, "river_area", d.riverArea));
    }

    /** A stream's half-width for its catchment: widthScale more for each square root of widthArea cells drained. */
    public double halfWidth(double catchment) {
        return Math.min(maxHalf, minHalf + widthScale * Math.sqrt(Math.max(0, catchment) / widthArea));
    }

    /**
     * True when water with this catchment, under this many blocks of ground, runs in a tunnel. A river (a stream whose
     * catchment reaches riverArea) never does: it cuts its valley open through high ground, however deep (Ian,
     * 2026-12-10, #3192), so only smaller streams, and water too little to be a stream, tunnel.
     */
    public boolean tunnels(double catchment, int cover) {
        return cover > tunnelCover && catchment < Math.max(streamArea, riverArea);
    }

    /** How deep a stream of that half-width runs below its water's top, the top block counted. */
    public static int depth(double halfWidth) {
        return Math.max(1, Math.min(5, 1 + (int) Math.round(halfWidth * 0.5)));
    }

    private static int i(JsonObject o, String k, int d) {
        return o.has(k) ? o.get(k).getAsInt() : d;
    }

    private static double n(JsonObject o, String k, double d) {
        return o.has(k) ? o.get(k).getAsDouble() : d;
    }
}
