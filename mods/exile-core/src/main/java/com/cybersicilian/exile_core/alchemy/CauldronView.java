package com.cybersicilian.exile_core.alchemy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * What the client draws on the cauldron's liquid (Alchemy tab, the map; no screen): the map's radii and how far the
 * fog has cleared, the marker, the queued path (from Alchemy 10), the visible nodes and curdle patches, and the far
 * regions whose reagents the steersman has used. Coordinates are map units; arrays are flattened, in hundredths.
 * Depth (#1219) is z: up into the steam, down into the sediment, within {@code depth} either way.
 *
 * @param path    x, y, z per queued vertex
 * @param nodes   x, y, z (0 while in fog), catch radius, kind ordinal, state (0 open, 1 brewed, 2 heating) per node
 * @param nodeIds each visible node's effect id, in the same order as {@code nodes}
 * @param curdles x, y, z, radius, live (1 when it would spoil this brew; a keyed patch whose key isn't in it is 0) per patch
 * @param far     from and to bearings per visible far region
 * @param water   thirds of plain water left (3 once anything goes in): sets how high the liquid stands
 * @param mapId   the base's map id, which remembered recipes are keyed by (#1220)
 * @param fresh   nothing has gone in yet, so a recipe can be followed here
 * @param stir    map units one stroke of the steersman's paddle moves the marker, for the scheme's stroke mark
 * @param preview the steersman sees paths before they are stirred (Alchemy 10): the queued path and the hand's ghosts
 * @param ready   the kind of the finished brew waiting to be bottled ({@code BrewKind.id()}), or "" while none is
 * @param vials   doses still to bottle once bottling has begun, else -1
 */
public record CauldronView(boolean liquid, String base, float inner, float outer, float depth, float clear, float markerX,
                           float markerY, float markerZ, boolean sludge, boolean bottling, int heat, int pumps, int[] path,
                           int[] nodes, String[] nodeIds, int[] curdles, int[] far, int effects, int water,
                           String mapId, boolean fresh, float stir, boolean preview, String ready, int vials) {
    /** Ints per node, per queued vertex and per curdle in the flattened arrays. */
    public static final int NODE = 6, POINT = 3, CURDLE = 5;
    public static final CauldronView EMPTY = new CauldronView(false, "", 1, 1, 0.5f, 0, 0, 0, 0, false, false, 0, 3,
            new int[0], new int[0], new String[0], new int[0], new int[0], 0, 3, "", false, 0, false, "", -1);

    static CauldronView read(CompoundTag v) {
        if (!v.contains("base")) return EMPTY;
        float inner = v.getFloat("inner");
        return new CauldronView(true, v.getString("base"), inner, Math.max(0.1f, v.getFloat("outer")),
                Math.max(0.1f, v.contains("depth") ? v.getFloat("depth") : inner / 2), v.getFloat("clear"), v.getFloat("mx"),
                v.getFloat("my"), v.getFloat("mz"), v.getBoolean("sludge"), v.getBoolean("bottling"),
                v.getInt("heat"), v.getInt("pumps"), v.getIntArray("path"), v.getIntArray("nodes"), ids(v),
                v.getIntArray("curdles"), v.getIntArray("far"), v.getInt("effects"),
                v.contains("water") ? v.getInt("water") : 3, v.contains("map") ? v.getString("map") : v.getString("base"),
                v.getBoolean("fresh"), v.getFloat("stir"), v.getBoolean("preview"), v.getString("ready"),
                v.contains("vials") ? v.getInt("vials") : -1);
    }

    private static String[] ids(CompoundTag v) {
        ListTag l = v.getList("node_ids", Tag.TAG_STRING);
        String[] out = new String[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.getString(i);
        return out;
    }
}
