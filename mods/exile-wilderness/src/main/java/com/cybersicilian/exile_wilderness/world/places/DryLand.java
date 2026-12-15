package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.world.capital.CapitalStructure;
import com.cybersicilian.exile_core.world.WaterPlan;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.island.SkyIslandStructure;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkStructure;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Land structures start on dry land (Ian, 2026-12-01: "there are a number of places here that can't spawn in water;
 * so you'll need to fix that"). Many mods' structures list broad biome tags (#c:is_overworld and the like), so they
 * would start on the open sea, a lake or a river and stand on the water. A start a structure's own test found is
 * refused when water stands over the ground in its column and the start stands in that water or on it: not far below
 * it, as a dungeon under the sea does, nor far above, as a sky island does. Structures that belong on water keep
 * their starts: those whose every biome is water ({@link LevelTerrain}: ocean, river, shore, marsh), those tagged
 * {@code #exile_wilderness:starts_on_water} (bridges, ships, sea islands whose lists also name land), and Exile's
 * landmarks and sky islands, which site themselves (the two wonders, Olsyippius in its sea and the Mines of Thanok,
 * site themselves too and never ask: they replace the test). DryLandMixin runs it after Structure.findValidGenerationPoint,
 * which chunk generation, /locate and the world map's forecast all call, so the three agree.
 *
 * <p>The noise shows only the sea's water: streams, rivers and lakes are the drainage plan's, painted into the ground
 * after every structure stands, so a house could start on a planned river and be left on a dirt pad over it (Ian,
 * 2026-12-10, "more river shittery"). A surface start is also refused where the plan ({@link WaterPlan}) puts a river
 * or lake at the start or near it, or a stream right under it ({@link #onPlannedWater}). A bridge, which belongs on
 * water, is refused instead when the plan puts water under one of its ends ({@link BridgeEnds}).
 */
public final class DryLand {
    public static final TagKey<Structure> ON_WATER =
            TagKey.create(Registries.STRUCTURE, ExileWilderness.id("starts_on_water"));
    /** How far from the water's floor or surface a start still counts as standing in it or on it. */
    static final int NEAR = 8;

    /** Per structure: whether it belongs on water (biomes and tags don't change while a world runs). */
    private static final Map<Structure, Boolean> WATERY = new ConcurrentHashMap<>();
    /** Starts refused so far, by structure, for the world map's report. */
    private static final Map<String, LongAdder> REFUSED = new ConcurrentHashMap<>();

    private DryLand() {
    }

    /** True when this start would stand on water and the structure doesn't belong there. */
    public static boolean refuses(Structure structure, Structure.GenerationContext ctx, Structure.GenerationStub stub) {
        if (onWater(structure, ctx)) {
            return BridgeEnds.refuses(structure, ctx, stub) && count(structure, ctx, " (bridge end on planned water)");
        }
        BlockPos start = stub.position();
        ChunkGenerator gen = ctx.chunkGenerator();
        int floor = gen.getFirstOccupiedHeight(start.getX(), start.getZ(), Heightmap.Types.OCEAN_FLOOR_WG,
                ctx.heightAccessor(), ctx.randomState());
        int surface = gen.getFirstOccupiedHeight(start.getX(), start.getZ(), Heightmap.Types.WORLD_SURFACE_WG,
                ctx.heightAccessor(), ctx.randomState());
        boolean sea = surface > floor && start.getY() >= floor - NEAR && start.getY() <= surface + NEAR;
        boolean planned = !sea && start.getY() >= surface - NEAR && start.getY() <= surface + NEAR
                && gen.getBiomeSource() instanceof RingBiomeSource && onPlannedWater(start.getX(), start.getZ());
        if (!sea && !planned) {
            return false;
        }
        return count(structure, ctx, "");
    }

    /** Counts a refused start for the report, under the structure's id and why; always true. */
    private static boolean count(Structure structure, Structure.GenerationContext ctx, String why) {
        String id = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE).getResourceKey(structure)
                .map(k -> k.location().toString()).orElse("unknown");
        REFUSED.computeIfAbsent(id + why, k -> new LongAdder()).increment();
        return true;
    }

    /** How far out from a start the plan is read for a river or lake: about a small house's half width. */
    static final int PLANNED_REACH = 6;

    /**
     * True when the drainage plan puts a river or lake at (x, z) or {@link #PLANNED_REACH} blocks off it on either
     * axis, or a stream at (x, z) itself. Five answers a start, as {@link WaterPlan} asks; no plan yet reads as dry.
     */
    static boolean onPlannedWater(int x, int z) {
        WaterPlan.Kind here = WaterPlan.at(x, z);
        if (here == WaterPlan.Kind.STREAM || wide(here)) {
            return true;
        }
        return wide(WaterPlan.at(x + PLANNED_REACH, z)) || wide(WaterPlan.at(x - PLANNED_REACH, z))
                || wide(WaterPlan.at(x, z + PLANNED_REACH)) || wide(WaterPlan.at(x, z - PLANNED_REACH));
    }

    private static boolean wide(WaterPlan.Kind k) {
        return k == WaterPlan.Kind.RIVER || k == WaterPlan.Kind.LAKE;
    }

    /**
     * True for a structure that may start on water. A capital chooses and levels its own ground (CapitalStructure) and
     * has one spot in the world, so refusing it here left the world without that city (#3449).
     */
    static boolean onWater(Structure structure, Structure.GenerationContext ctx) {
        return WATERY.computeIfAbsent(structure, s -> s instanceof LandmarkStructure || s instanceof SkyIslandStructure
                || s instanceof CapitalStructure
                || ctx.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(s).is(ON_WATER)
                || allWater(s.biomes()));
    }

    private static boolean allWater(HolderSet<Biome> biomes) {
        if (biomes.size() == 0) {
            return false;
        }
        for (Holder<Biome> b : biomes) {
            switch (LevelTerrain.classify(b)) {
                case OCEAN, RIVER, SHORE, MARSH -> {
                }
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    /** The starts refused so far, most first: "id n" joined by commas, or "none". */
    public static String report() {
        if (REFUSED.isEmpty()) {
            return "none";
        }
        return REFUSED.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, LongAdder> e) -> e.getValue().sum()).reversed())
                .map(e -> e.getKey() + " " + e.getValue().sum()).collect(Collectors.joining(", "));
    }

    /** The refusals so far, by structure id. */
    public static Map<String, Long> refused() {
        return REFUSED.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().sum()));
    }
}
