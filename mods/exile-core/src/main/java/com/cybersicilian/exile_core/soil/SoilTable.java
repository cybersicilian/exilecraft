package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.rewrite.BlockMatch;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The soil table (#2501; #21 soil nutrients), from {@code data/<ns>/exile/soil/*.json}, merged in file order (a later
 * entry for the same block or item wins):
 * <pre>{
 *   "soils":      [ { "blocks": "minecraft:farmland", "base": [0.6, 0.6, 0.6], "recovery": 0.05,
 *                     "comfort": 0.5, "drainage": 1.0 } ],
 *   "crops":      [ { "blocks": "#minecraft:crops", "demand": [0.03, 0.02, 0.02] } ],
 *   "tree_demand": [0.02, 0.01, 0.03],
 *   "amendments": [ { "items": "exile_core:night_soil", "add": [0.3, 0.15, 0.05], "radius": 0,
 *                     "replaces_bonemeal": false } ]
 * }</pre>
 * Nutrients are nitrogen, phosphorus, potassium, each 0 to 1 ({@link SoilNutrients}). A soil's {@code base} is what it
 * holds untouched and recovers toward, {@code recovery} a day (24,000 ticks) fallow. A crop grows at full pace while
 * the soil holds {@code comfort} of its base (default half), slower as it empties below that (#2604). An amendment's
 * surplus above the base washes out at {@code recovery} times {@code drainage} a day (default 1): sand drains it fast,
 * clay holds it. A crop's {@code demand} is drawn
 * from the soil under it each growth stage; a crop no entry names draws {@code default_demand}. {@code tree_demand} is
 * a Dynamic Trees tree's draw on its rooty soil per unit of fertility. An amendment spread on a soil (or on a crop
 * standing on one) adds {@code add} to every soil within {@code radius}; one that {@code replaces_bonemeal} does only
 * that, its own bone-meal growth refused.
 */
public final class SoilTable extends SimpleJsonResourceReloadListener {
    public static final SoilTable INSTANCE = new SoilTable();
    private static final SoilNutrients DEFAULT_DEMAND = new SoilNutrients(0.03, 0.02, 0.02);

    /**
     * A soil block's own nutrients, how fast it recovers a day fallow, the share of its base a crop grows at full pace
     * above, and how fast it drains a surplus (times its recovery).
     */
    public record Soil(SoilNutrients base, double recovery, double comfort, double drainage) {
        /** What a crop grows at full pace above: {@code comfort} of the base. */
        public SoilNutrients comfortLevel() { return base.scaled(comfort); }
    }

    /** What one use of an amendment item does. */
    public record Amendment(SoilNutrients add, int radius, boolean replacesBonemeal) {}

    private record Entry<T>(BlockMatch blocks, T value) {}

    private record ItemEntry(Set<Item> items, List<TagKey<Item>> tags, Amendment value) {
        boolean test(ItemStack stack) {
            if (items.contains(stack.getItem())) return true;
            for (TagKey<Item> t : tags) if (stack.is(t)) return true;
            return false;
        }
    }

    private volatile List<Entry<Soil>> soils = List.of();
    private volatile List<Entry<SoilNutrients>> crops = List.of();
    private volatile List<ItemEntry> amendments = List.of();
    private volatile SoilNutrients defaultDemand = DEFAULT_DEMAND;
    private volatile SoilNutrients treeDemand = new SoilNutrients(0.02, 0.01, 0.03);

    private SoilTable() { super(new Gson(), "exile/soil"); }

    /** The soil a block is, if the table names it. */
    public Optional<Soil> soil(BlockState state) {
        return state.isAir() ? Optional.empty() : last(soils, state);
    }

    /** What a crop of this state draws from its soil each growth stage. */
    public SoilNutrients demand(BlockState crop) {
        return last(crops, crop).orElse(defaultDemand);
    }

    /** What a Dynamic Trees tree draws from its rooty soil per unit of fertility. */
    public SoilNutrients treeDemand() { return treeDemand; }

    /** The amendment an item is, if it is one. */
    public Optional<Amendment> amendment(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        List<ItemEntry> list = amendments;
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).test(stack)) return Optional.of(list.get(i).value());
        return Optional.empty();
    }

    private static <T> Optional<T> last(List<Entry<T>> entries, BlockState state) {
        for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).blocks().test(state)) return Optional.of(entries.get(i).value());
        return Optional.empty();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Entry<Soil>> ss = new ArrayList<>();
        List<Entry<SoilNutrients>> cs = new ArrayList<>();
        List<ItemEntry> as = new ArrayList<>();
        SoilNutrients[] demands = {DEFAULT_DEMAND, new SoilNutrients(0.02, 0.01, 0.03)};
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("default_demand")) demands[0] = npk(o.getAsJsonArray("default_demand"));
                if (o.has("tree_demand")) demands[1] = npk(o.getAsJsonArray("tree_demand"));
                if (o.has("soils")) for (JsonElement e : o.getAsJsonArray("soils")) {
                    JsonObject s = e.getAsJsonObject();
                    ss.add(new Entry<>(BlockMatch.parse(s.get("blocks")),
                            new Soil(npk(s.getAsJsonArray("base")), Math.max(0, GsonHelper.getAsDouble(s, "recovery", 0.05)),
                                    Math.clamp(GsonHelper.getAsDouble(s, "comfort", 0.5), 0, 1),
                                    Math.max(0, GsonHelper.getAsDouble(s, "drainage", 1)))));
                }
                if (o.has("crops")) for (JsonElement e : o.getAsJsonArray("crops")) {
                    JsonObject c = e.getAsJsonObject();
                    cs.add(new Entry<>(BlockMatch.parse(c.get("blocks")), npk(c.getAsJsonArray("demand"))));
                }
                if (o.has("amendments")) for (JsonElement e : o.getAsJsonArray("amendments")) as.add(amendment(e.getAsJsonObject()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad soil file {}: {}", file, ex.getMessage());
            }
        });
        soils = List.copyOf(ss);
        crops = List.copyOf(cs);
        amendments = List.copyOf(as);
        defaultDemand = demands[0];
        treeDemand = demands[1];
        ExileCore.LOGGER.info("Exile Core: {} soils, {} crop demands, {} amendments", ss.size(), cs.size(), as.size());
    }

    private static ItemEntry amendment(JsonObject a) {
        Set<Item> items = new HashSet<>();
        List<TagKey<Item>> tags = new ArrayList<>();
        JsonElement names = a.get("items");
        List<JsonElement> list = new ArrayList<>();
        if (names.isJsonArray()) names.getAsJsonArray().forEach(list::add);
        else list.add(names);
        for (JsonElement n : list) {
            String name = n.getAsString();
            if (name.startsWith("#")) tags.add(TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1))));
            else BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name)).ifPresent(items::add);
        }
        return new ItemEntry(Set.copyOf(items), List.copyOf(tags), new Amendment(npk(a.getAsJsonArray("add")),
                Math.max(0, Math.min(4, GsonHelper.getAsInt(a, "radius", 0))), GsonHelper.getAsBoolean(a, "replaces_bonemeal", false)));
    }

    private static SoilNutrients npk(JsonArray a) {
        if (a.size() != 3) throw new IllegalArgumentException("N-P-K needs three numbers");
        return new SoilNutrients(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }
}
