package com.cybersicilian.exile_wilderness.world.motif;

import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Which glass suits a wall: crude glass in wood, cobble and mud, leaded glass in dressed stone and metal (each stone
 * its own lead pattern, so a building's windows match), crystal in quartz and marble. Plain strings, no game classes.
 */
enum Glaze {
    CRUDE("exile_wilderness:crude_glass"),
    SQUARE("chipped:square_leaded_glass"),
    LARGE_DIAMOND("chipped:large_diamond_leaded_glass"),
    SMALL_DIAMOND("chipped:small_diamond_leaded_glass"),
    RASTER("chipped:raster_leaded_glass"),
    VERTICAL("chipped:vertical_leaded_glass"),
    CRYSTAL("exile_wilderness:crystal_glass");

    /** The colours tall windows in dressed stone are stained. */
    private static final List<String> COLOURS = List.of("red", "blue", "green", "yellow", "purple");
    /** A window as big as this is a glasshouse or a glass wall, not a stained light. */
    private static final int STAINED_CELLS = 16;

    /** Part of a wall block's id to the glass it calls for; the first part an id holds decides. */
    private static final List<Map.Entry<String, Glaze>> WALLS = List.of(
            Map.entry("cobble", CRUDE), Map.entry("mud", CRUDE), Map.entry("dirt", CRUDE), Map.entry("planks", CRUDE),
            Map.entry("_log", CRUDE), Map.entry("_wood", CRUDE), Map.entry("wool", CRUDE), Map.entry("thatch", CRUDE),
            Map.entry("quartz", CRYSTAL), Map.entry("marble", CRYSTAL), Map.entry("calcite", CRYSTAL),
            Map.entry("purpur", CRYSTAL), Map.entry("prismarine", CRYSTAL), Map.entry("gilded", CRYSTAL),
            Map.entry("polished_diorite", CRYSTAL),
            Map.entry("copper", VERTICAL), Map.entry("brass", VERTICAL), Map.entry("iron_block", VERTICAL),
            Map.entry("deepslate", SMALL_DIAMOND), Map.entry("blackstone", SMALL_DIAMOND),
            Map.entry("nether_brick", SMALL_DIAMOND), Map.entry("basalt", SMALL_DIAMOND),
            Map.entry("stone_brick", SQUARE), Map.entry("tuff_brick", SQUARE),
            Map.entry("sandstone", RASTER), Map.entry("polished_", RASTER), Map.entry("smooth_", RASTER),
            Map.entry("brick", LARGE_DIAMOND), Map.entry("plaster", LARGE_DIAMOND));

    private final String block;

    Glaze(String block) {
        this.block = block;
    }

    /** The glass a wall block of this id path calls for; null for one that says nothing (furniture, air, soil). */
    @Nullable
    static Glaze of(String path) {
        if (path.contains("glass")) {
            return null;
        }
        for (Map.Entry<String, Glaze> wall : WALLS) {
            if (path.contains(wall.getKey())) {
                return wall.getValue();
            }
        }
        return null;
    }

    private boolean leaded() {
        return this != CRUDE && this != CRYSTAL;
    }

    /**
     * The block for a window of {@code cells} cells, {@code width} by {@code height}. A tall light in dressed stone (a
     * chapel's, a great hall's) is stained, its colour picked by {@code where}.
     */
    String block(int width, int height, int cells, int where) {
        if (leaded() && cells <= STAINED_CELLS && (height >= 4 || height == 3 && width >= 2)) {
            return "chipped:square_" + COLOURS.get(Math.floorMod(where, COLOURS.size())) + "_stained_glass";
        }
        return block;
    }
}
