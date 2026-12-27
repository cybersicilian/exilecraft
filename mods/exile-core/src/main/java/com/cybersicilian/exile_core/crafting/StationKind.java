package com.cybersicilian.exile_core.crafting;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.storage.Shelf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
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
 * @param shelf    the shelf under the top, or null (a stump, the prep table's block)
 * @param tray     whether its top is a parts tray rather than a grid (docs/crafting-stations.md): the makings lie a
 *                 stack per place, a recipe matches as a bill of materials ({@link TrayWork}), and it is worked with
 *                 strokes, its places from its family's ladder ({@code crafting/tier/StationLadders}). For the artisan
 *                 families' stations; general crafting keeps its grid (Ian, 2026-12-03: "the crafting grid can still
 *                 be used, it's just for these artisinal processes, I want something else"), tiered by its ladder
 */
public record StationKind(ResourceLocation id, int cap, float top, float span, VoxelShape shape, boolean general,
                          @Nullable Shelf.Layout shelf, boolean tray) {
    public StationKind {
        if (cap < 3 || cap > 6) throw new IllegalArgumentException("station cap 3..6");
    }

    private static final Map<ResourceLocation, StationKind> KINDS = new LinkedHashMap<>();

    /**
     * The grid benches' shelf (tools/textures/works_room.py, {@code shelf}; Ian, 2026-12-02: "Things like the workbench should have
     * storage space underneath and show items on their shelves"): six places, a crate's worth, three at the front of the
     * bottom board and three on the step behind it. You use it by pointing under the top on the front, the face it is
     * reached from (#2549); the top's edge and the other three sides stay the grid's, so a use there crafts.
     */
    public static final Shelf.Layout BENCH_SHELF = new Shelf.Layout(Part.of("shelf", 0, 0, 0, 16, 11, 1), List.of(
            new Vec3(4.5, 4, 4.5), new Vec3(8, 4, 4.5), new Vec3(11.5, 4, 4.5),
            new Vec3(4.5, 6, 10.5), new Vec3(8, 6, 10.5), new Vec3(11.5, 6, 10.5)), 0.3f);

    private static final VoxelShape BENCH = Block.box(0, 0, 0, 16, 14, 16);

    public static final StationKind STUMP = add("crafting_stump", 3, 12, 12, Block.box(1, 0, 1, 15, 12, 15), true, null, false);
    /** The joinery's ladder (docs/crafting-stations.md): workbench, engineering bench, grand assembly table, tiered grids. */
    public static final StationKind WORKBENCH = add("workbench", 4, 14, 14, BENCH, true, BENCH_SHELF, false);
    public static final StationKind ENGINEERING_BENCH = add("engineering_bench", 5, 14, 15, BENCH, true, BENCH_SHELF, false);
    public static final StationKind GRAND_ASSEMBLY_TABLE = add("grand_assembly_table", 6, 14, 15, BENCH, true, BENCH_SHELF, false);
    /**
     * The kitchen's prep table, for dishes only (not a general station): a parts tray on a butcher's block, its places
     * (4 to 12, a 4-wide tray) from the kitchen's ladder (#2129, exile/station_ladders/kitchen.json).
     */
    public static final StationKind PREP_TABLE = add("prep_table", 4, 12, 14, Block.box(1, 0, 1, 15, 12, 15), false, null, true);
    /**
     * The Arcana study's table (#1499, #1185), for magic's recipes only (not a general station): a parts tray, its places
     * (4 to 12) from the Arcana ladder (#2130, exile/station_ladders/arcana.json).
     */
    public static final StationKind ARCANA_BENCH = add("arcana_bench", 4, 14, 14, BENCH, false, BENCH_SHELF, true);

    /** Six offering wells on the back two rows. The front row is the altar's basin. */
    public static final StationKind HEARTBLOOD_ALTAR = add("heartblood_altar", 3, 14, 12, BENCH, false, null, true);

    /**
     * The textile room's sewing table (#1809), for cloth and leather goods only (not a general station): a parts tray,
     * its places (4 to 12) from the sewing ladder (exile/station_ladders/sewing.json). It owns every recipe whose result
     * is in {@code #exile_core:sewn} (exile/stations/sewing_table.json) and trains Tailoring by ingredient.
     */
    public static final StationKind SEWING_TABLE = add("sewing_table", 4, 14, 14, BENCH, false, BENCH_SHELF, true);

    private static StationKind add(String path, int cap, float topPx, float spanPx, VoxelShape shape, boolean general,
                                   @Nullable Shelf.Layout shelf, boolean tray) {
        StationKind k = new StationKind(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path), cap,
                topPx / 16f, spanPx / 16f, shape, general, shelf, tray);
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
