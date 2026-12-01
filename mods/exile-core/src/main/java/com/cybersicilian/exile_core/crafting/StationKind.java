package com.cybersicilian.exile_core.crafting;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One kind of grid station (design: Crafting, The grid): the station id its recipes are assigned to in
 * {@code exile/stations}, the largest grid it can grow ({@code cap}, 3 to 6, as {@link com.cybersicilian.exile.rules.CraftGrid}
 * rings), and where the grid lies on the block. Every grid station is a {@link CraftingStumpBlock} of some kind, so
 * the stump's hands-on grid, recipe-card rack, batching and renderer serve them all.
 *
 * <p>A {@code general} station takes every recipe too big for the station it was assigned to: a recipe's size marks
 * its tier, so a 4x4 goes to the smallest general station that fits it (workbench 4, engineering bench 5, grand
 * assembly table 6) unless a station file names one big enough.
 *
 * @param top      the work surface's height, in blocks
 * @param span     how much of the block's width the grid covers, in blocks
 */
public record StationKind(ResourceLocation id, int cap, float top, float span, VoxelShape shape, boolean general) {
    public StationKind {
        if (cap < 3 || cap > 6) throw new IllegalArgumentException("station cap 3..6");
    }

    private static final Map<ResourceLocation, StationKind> KINDS = new LinkedHashMap<>();

    public static final StationKind STUMP = add("crafting_stump", 3, 12, 12, Block.box(1, 0, 1, 15, 12, 15));
    public static final StationKind WORKBENCH = add("workbench", 4, 14, 14, Block.box(0, 0, 0, 16, 14, 16));
    public static final StationKind ENGINEERING_BENCH = add("engineering_bench", 5, 14, 15, Block.box(0, 0, 0, 16, 14, 16));
    public static final StationKind GRAND_ASSEMBLY_TABLE = add("grand_assembly_table", 6, 14, 15, Block.box(0, 0, 0, 16, 14, 16));
    /** The kitchen's prep table: the stump's 3x3 on a butcher's block, for dishes only (not a general station). */
    public static final StationKind PREP_TABLE = add("prep_table", 3, 12, 12, Block.box(1, 0, 1, 15, 12, 15), false);
    /** The Arcana study's table (#1499, #1185): a 3x3 bench for magic's grid recipes only (not a general station). */
    public static final StationKind ARCANA_BENCH = add("arcana_bench", 3, 14, 12, Block.box(0, 0, 0, 16, 14, 16), false);

    private static StationKind add(String path, int cap, float topPx, float spanPx, VoxelShape shape) {
        return add(path, cap, topPx, spanPx, shape, true);
    }

    private static StationKind add(String path, int cap, float topPx, float spanPx, VoxelShape shape, boolean general) {
        StationKind k = new StationKind(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path), cap,
                topPx / 16f, spanPx / 16f, shape, general);
        KINDS.put(k.id(), k);
        return k;
    }

    /** One cell's side, in blocks. */
    public float cell() { return span / cap; }

    @Nullable
    public static StationKind of(ResourceLocation station) { return KINDS.get(station); }

    /** The largest grid a station grows: its kind's cap, or 3 for a station that has no block of its own. */
    public static int capOf(ResourceLocation station) {
        StationKind k = KINDS.get(station);
        return k == null ? 3 : k.cap();
    }

    /** The smallest general station whose grid fits a recipe of this ring, or null past 6. */
    @Nullable
    public static StationKind forRing(int ring) {
        return KINDS.values().stream().filter(k -> k.general() && k.cap() >= ring)
                .min(Comparator.comparingInt(StationKind::cap)).orElse(null);
    }
}
