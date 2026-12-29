package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.RoadGrade;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The one table of road surfaces (#1465): which road a carried material makes. Town roads ({@link RoadWorks}) and the
 * player's {@link RoadTamperItem} both read it, so a town road and a player road come from the same list.
 * {@code data/<ns>/exile/road_surfaces/*.json}: {@code {"bare": block id, "town": item id, "surfaces": {item id: block id}}}.
 * {@code bare} is the road made with nothing carried (a dirt path); {@code town} names the material town roads are paved
 * with; later files add to and override {@code surfaces}. A carried road block lays itself. Every surface must count
 * as a Via Romana path block ({@code pack/config/via_romana.json}; {@code tools/progression/check_road_surfaces.py}).
 */
public final class RoadSurfaces extends SimpleJsonResourceReloadListener {
    public static final RoadSurfaces INSTANCE = new RoadSurfaces();
    /** Before the table loads (and if it names nothing): Macaw's cobblestone paving, else a dirt path. */
    private static final ResourceLocation TOWN_FALLBACK = ResourceLocation.parse("mcwpaths:cobblestone_square_paving");
    /** Tamped earth, the road made with nothing carried unless the table says otherwise. */
    private static final ResourceLocation DIRT_PATH = ResourceLocation.withDefaultNamespace("dirt_path");

    /** The loaded table: carried item to road block, the bare road, and the town material. */
    private record Table(Map<ResourceLocation, ResourceLocation> surfaces, ResourceLocation bare,
                         Optional<ResourceLocation> town, Map<RoadGrade, ResourceLocation> grades) {
    }

    private static volatile Table table = new Table(Map.of(), DIRT_PATH, Optional.empty(), Map.of());

    private RoadSurfaces() {
        super(new Gson(), "exile/road_surfaces");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, ResourceLocation> surfaces = new LinkedHashMap<>();
        Map<RoadGrade, ResourceLocation> grades = new EnumMap<>(RoadGrade.class);
        ResourceLocation bare = DIRT_PATH;
        Optional<ResourceLocation> town = Optional.empty();
        for (var file : files.entrySet()) {
            try {
                JsonObject o = file.getValue().getAsJsonObject();
                if (o.has("bare")) bare = ResourceLocation.parse(o.get("bare").getAsString());
                if (o.has("town")) town = Optional.of(ResourceLocation.parse(o.get("town").getAsString()));
                if (o.has("grades")) for (var e : o.getAsJsonObject("grades").entrySet()) {
                    RoadGrade grade = RoadGrade.valueOf(e.getKey().toUpperCase(Locale.ROOT));
                    grades.put(grade, ResourceLocation.parse(e.getValue().getAsString()));
                }
                if (o.has("surfaces")) for (var e : o.getAsJsonObject("surfaces").entrySet()) {
                    if (e.getKey().startsWith("_")) continue;
                    surfaces.put(ResourceLocation.parse(e.getKey()), ResourceLocation.parse(e.getValue().getAsString()));
                }
            } catch (RuntimeException ex) {
                ExileCommons.LOG.error("Road surfaces {} is invalid: {}", file.getKey(), ex.toString());
            }
        }
        table = new Table(Map.copyOf(surfaces), bare, town, Map.copyOf(grades));
    }

    /** The road laid with nothing carried: tamped earth. */
    public static BlockState bare() {
        return block(table.bare()).orElse(Blocks.DIRT_PATH.defaultBlockState());
    }

    /** The surface town roads are paved with: the town material's road. */
    public static BlockState town() {
        Table t = table;
        return t.town().map(t.surfaces()::get).flatMap(RoadSurfaces::block)
                .or(() -> block(TOWN_FALLBACK)).orElse(Blocks.DIRT_PATH.defaultBlockState());
    }

    /** Grade overrides name materials in the same chartable table as the tamper. Older packs keep their town road. */
    public static BlockState town(RoadGrade grade) {
        Table t = table;
        ResourceLocation material = t.grades().get(grade);
        return material == null ? town() : block(t.surfaces().get(material)).orElseGet(RoadSurfaces::town);
    }

    /** The road a carried stack makes: its material's surface, or itself when it is a road block of the table. */
    public static Optional<BlockState> of(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        Table t = table;
        ResourceLocation road = t.surfaces().get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (road != null) return block(road);
        if (stack.getItem() instanceof BlockItem item) {
            ResourceLocation self = BuiltInRegistries.BLOCK.getKey(item.getBlock());
            if (t.surfaces().containsValue(self)) return Optional.of(item.getBlock().defaultBlockState());
        }
        return Optional.empty();
    }

    /** True when the block is one of the table's roads (or the bare road). */
    public static boolean isRoad(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        Table t = table;
        return id.equals(t.bare()) || t.surfaces().containsValue(id);
    }

    private static Optional<BlockState> block(ResourceLocation id) {
        return id == null ? Optional.empty()
                : BuiltInRegistries.BLOCK.getOptional(id).filter(b -> b != Blocks.AIR).map(Block::defaultBlockState);
    }
}
