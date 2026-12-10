package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile.rules.world.AirEffects;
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
 *                     "comfort": 0.5, "drainage": 1.0, "ph": 6.5, "ph_recovery": 0.05 } ],
 *   "crops":      [ { "blocks": "#minecraft:crops", "demand": [0.03, 0.02, 0.02], "gives": [0, 0, 0], "ph_min": 5.5 } ],
 *   "tree_demand": [0.02, 0.01, 0.03],
 *   "default_ph_min": 5.5,
 *   "amendments": [ { "items": "exile_core:night_soil", "add": [0.3, 0.15, 0.05], "ph": 0, "radius": 0,
 *                     "replaces_bonemeal": false } ],
 *   "acid_rain":  { "clean": 20, "heavy": 400, "leach": [0.0, 0.01, 0.03], "sour": 0.05 }
 * }</pre>
 * Nutrients are nitrogen, phosphorus, potassium, each 0 to 1 ({@link SoilNutrients}). A soil's {@code base} is what it
 * holds untouched and recovers toward, {@code recovery} a day (24,000 ticks) fallow. A crop grows at full pace while
 * the soil holds {@code comfort} of its base (default half), slower as it empties below that (#2604). An amendment's
 * surplus above the base washes out at {@code recovery} times {@code drainage} a day (default 1): sand drains it fast,
 * clay holds it. A crop's {@code demand} is drawn
 * from the soil under it each growth stage; a crop no entry names draws {@code default_demand}. A crop's {@code gives}
 * (default none) goes back into its soil each stage after the draw: beans, peas and peanuts fix nitrogen, so a legume
 * year rests a field worn by grain (crop rotation, #21). {@code tree_demand} is
 * a Dynamic Trees tree's draw on its rooty soil per unit of fertility. An amendment spread on a soil (or on a crop
 * standing on one) adds {@code add} to every soil within {@code radius}; one that {@code replaces_bonemeal} does only
 * that, its own bone-meal growth refused. {@code acid_rain} (#2639): a crop that grows in the rain under air holding
 * sulphur dioxide loses up to {@code leach} more from its soil that stage, none at or below {@code clean} of sulphur
 * dioxide and all of it at {@code heavy} ({@link AcidRain}), and its pH falls by up to {@code sour} (#978), so a field
 * downwind of a roaster sours until it is limed.
 * <p>pH (#979): a soil holds its own {@code ph} (default 6.5) untouched and drifts back to it by {@code ph_recovery} a
 * day (default 0.05), from below or above. An amendment's {@code ph} (default 0) moves it: lime raises it, ammonia
 * lowers it a little. A crop grows at full pace at or above its {@code ph_min} ({@code default_ph_min} when unnamed),
 * slower below, and not at all {@link #PH_SPAN} under it ({@link #phOdds}): beets and beans mind a sour field, potatoes
 * hardly do. Trees ignore pH. pH stays between {@link #PH_LOW} and {@link #PH_HIGH}.
 */
public final class SoilTable extends SimpleJsonResourceReloadListener {
    public static final SoilTable INSTANCE = new SoilTable();
    private static final SoilNutrients DEFAULT_DEMAND = new SoilNutrients(0.03, 0.02, 0.02);
    private static final double DEFAULT_PH = 6.5, DEFAULT_PH_MIN = 5.5;
    /** How far under its {@code ph_min} a crop stops growing: odds ease linearly across it. */
    public static final double PH_SPAN = 1.5;
    /** The pH any soil stays within, however much it is limed or soured. */
    public static final double PH_LOW = 3.5, PH_HIGH = 9.0;

    /**
     * A soil block's own nutrients, how fast it recovers a day fallow, the share of its base a crop grows at full pace
     * above, how fast it drains a surplus (times its recovery), and its own pH and how far it drifts back to it a day.
     */
    public record Soil(SoilNutrients base, double recovery, double comfort, double drainage, double ph, double phRecovery) {
        /** What a crop grows at full pace above: {@code comfort} of the base. */
        public SoilNutrients comfortLevel() { return base.scaled(comfort); }
    }

    /**
     * Acid rain's leach: what a rained-on growth stage loses beyond its demand, and how far its pH falls (#978), each
     * scaled by the sulphur dioxide's pressure.
     */
    public record AcidRain(AirEffects curve, SoilNutrients leach, double sour) {
        static final AcidRain DEFAULT = new AcidRain(new AirEffects(20, 400, 1), new SoilNutrients(0, 0.01, 0.03), 0.05);

        /** The extra drawn under {@code sulphurDioxide} air units. */
        public SoilNutrients at(double sulphurDioxide) { return leach.scaled(curve.pressure(sulphurDioxide)); }

        /** How far the pH falls under {@code sulphurDioxide} air units. */
        public double souring(double sulphurDioxide) { return sour * curve.pressure(sulphurDioxide); }
    }

    /**
     * A crop's draw on its soil each growth stage, what it puts back after (a legume's nitrogen), and the pH it grows at
     * full pace above (NaN: the table's default).
     */
    public record Crop(SoilNutrients demand, SoilNutrients gives, double phMin) {}

    /** What one use of an amendment item does: nutrients added, pH moved, over {@code radius}. */
    public record Amendment(SoilNutrients add, double ph, int radius, boolean replacesBonemeal) {}

    private record Entry<T>(BlockMatch blocks, T value) {}

    private record ItemEntry(Set<Item> items, List<TagKey<Item>> tags, Amendment value) {
        boolean test(ItemStack stack) {
            if (items.contains(stack.getItem())) return true;
            for (TagKey<Item> t : tags) if (stack.is(t)) return true;
            return false;
        }
    }

    private volatile List<Entry<Soil>> soils = List.of();
    private volatile List<Entry<Crop>> crops = List.of();
    private volatile List<ItemEntry> amendments = List.of();
    private volatile SoilNutrients defaultDemand = DEFAULT_DEMAND;
    private volatile SoilNutrients treeDemand = new SoilNutrients(0.02, 0.01, 0.03);
    private volatile AcidRain acidRain = AcidRain.DEFAULT;
    private volatile double defaultPhMin = DEFAULT_PH_MIN;

    private SoilTable() { super(new Gson(), "exile/soil"); }

    /** The soil a block is, if the table names it. */
    public Optional<Soil> soil(BlockState state) {
        return state.isAir() ? Optional.empty() : last(soils, state);
    }

    /** What a crop of this state draws from its soil each growth stage. */
    public SoilNutrients demand(BlockState crop) {
        return last(crops, crop).map(Crop::demand).orElse(defaultDemand);
    }

    /** What a crop of this state puts back into its soil each growth stage ({@link SoilNutrients#EMPTY} for most). */
    public SoilNutrients gives(BlockState crop) {
        return last(crops, crop).map(Crop::gives).orElse(SoilNutrients.EMPTY);
    }

    /** The pH a crop of this state grows at full pace at or above (#979). */
    public double phMin(BlockState crop) {
        double named = last(crops, crop).map(Crop::phMin).orElse(Double.NaN);
        return Double.isNaN(named) ? defaultPhMin : named;
    }

    /** A crop's growth odds from its soil's pH: 1 at or above {@code phMin}, easing to 0 at {@link #PH_SPAN} under it. */
    public static double phOdds(double ph, double phMin) {
        return Math.clamp((ph - (phMin - PH_SPAN)) / PH_SPAN, 0, 1);
    }

    /** What a Dynamic Trees tree draws from its rooty soil per unit of fertility. */
    public SoilNutrients treeDemand() { return treeDemand; }

    /** Acid rain's leach on soil (#2639). */
    public AcidRain acidRain() { return acidRain; }

    /**
     * The amendment an item is, if it is one: its hand row, else what its makeup gives (#3180,
     * {@link com.cybersicilian.exile.rules.chemistry.MakeupReadings#soil}) for an item that isn't a block or seed, so
     * planting is never taken for spreading.
     */
    public Optional<Amendment> amendment(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        List<ItemEntry> list = amendments;
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).test(stack)) return Optional.of(list.get(i).value());
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem) return Optional.empty();
        return com.cybersicilian.exile.rules.chemistry.MakeupReadings.soil(com.cybersicilian.exile_core.chemistry.MakeupData.of(stack))
                .map(s -> new Amendment(s.add(), s.ph(), 0, true));
    }

    private static <T> Optional<T> last(List<Entry<T>> entries, BlockState state) {
        for (int i = entries.size() - 1; i >= 0; i--) if (entries.get(i).blocks().test(state)) return Optional.of(entries.get(i).value());
        return Optional.empty();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Entry<Soil>> ss = new ArrayList<>();
        List<Entry<Crop>> cs = new ArrayList<>();
        List<ItemEntry> as = new ArrayList<>();
        SoilNutrients[] demands = {DEFAULT_DEMAND, new SoilNutrients(0.02, 0.01, 0.03)};
        AcidRain[] acid = {AcidRain.DEFAULT};
        double[] phMin = {DEFAULT_PH_MIN};
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                if (o.has("default_demand")) demands[0] = npk(o.getAsJsonArray("default_demand"));
                if (o.has("tree_demand")) demands[1] = npk(o.getAsJsonArray("tree_demand"));
                if (o.has("default_ph_min")) phMin[0] = GsonHelper.getAsDouble(o, "default_ph_min");
                if (o.has("acid_rain")) {
                    JsonObject a = o.getAsJsonObject("acid_rain");
                    acid[0] = new AcidRain(new AirEffects(GsonHelper.getAsDouble(a, "clean", 20), GsonHelper.getAsDouble(a, "heavy", 400), 1),
                            npk(a.getAsJsonArray("leach")), Math.max(0, GsonHelper.getAsDouble(a, "sour", 0.05)));
                }
                if (o.has("soils")) for (JsonElement e : o.getAsJsonArray("soils")) {
                    JsonObject s = e.getAsJsonObject();
                    ss.add(new Entry<>(BlockMatch.parse(s.get("blocks")),
                            new Soil(npk(s.getAsJsonArray("base")), Math.max(0, GsonHelper.getAsDouble(s, "recovery", 0.05)),
                                    Math.clamp(GsonHelper.getAsDouble(s, "comfort", 0.5), 0, 1),
                                    Math.max(0, GsonHelper.getAsDouble(s, "drainage", 1)),
                                    Math.clamp(GsonHelper.getAsDouble(s, "ph", DEFAULT_PH), PH_LOW, PH_HIGH),
                                    Math.max(0, GsonHelper.getAsDouble(s, "ph_recovery", 0.05)))));
                }
                if (o.has("crops")) for (JsonElement e : o.getAsJsonArray("crops")) {
                    JsonObject c = e.getAsJsonObject();
                    cs.add(new Entry<>(BlockMatch.parse(c.get("blocks")), new Crop(npk(c.getAsJsonArray("demand")),
                            c.has("gives") ? npk(c.getAsJsonArray("gives")) : SoilNutrients.EMPTY,
                            GsonHelper.getAsDouble(c, "ph_min", Double.NaN))));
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
        acidRain = acid[0];
        defaultPhMin = phMin[0];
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
                GsonHelper.getAsDouble(a, "ph", 0), Math.max(0, Math.min(4, GsonHelper.getAsInt(a, "radius", 0))), GsonHelper.getAsBoolean(a, "replaces_bonemeal", false)));
    }

    private static SoilNutrients npk(JsonArray a) {
        if (a.size() != 3) throw new IllegalArgumentException("N-P-K needs three numbers");
        return new SoilNutrients(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }
}
