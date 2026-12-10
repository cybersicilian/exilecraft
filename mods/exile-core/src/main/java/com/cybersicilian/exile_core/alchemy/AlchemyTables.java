package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyIngredient;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/**
 * The alchemy data tables (Alchemy tab), each a folder under {@code data/<ns>/exile/}:
 * <ul>
 *   <li>{@code alchemy_maps}: one map per base (file name is the map id): radii, fill items, nodes, curdles, far regions.
 *   Nodes and curdles carry an optional depth {@code z} (#1219); position alone decides what brews (no reagent keys,
 *   Ian 1 Dec 2026). A map may set its {@code depth} range (default half its inner radius)</li>
 *   <li>{@code alchemy_ingredients}: ingredient paths and the items that count as them; salts and their turn. A path
 *   leg is {@code [east, north]} or {@code [east, north, up]}</li>
 *   <li>{@code alchemy_effects}: what each brewed effect does when drunk, thrown or struck</li>
 *   <li>{@code alchemy_finishes}: the items that add each finish at the Alchemy bench</li>
 * </ul>
 * Item keys are ids ("minecraft:dandelion") or tags ("#c:dyes").
 */
public final class AlchemyTables {
    private AlchemyTables() {}

    public record MapEntry(AlchemyMap map, int act, List<String> fill) {}

    public record Ingredient(AlchemyIngredient rules, List<String> items) {}

    public record Salt(String id, double degrees, List<String> items) {}

    public record AttributeSpec(ResourceLocation id, double amount, AttributeModifier.Operation operation) {}

    public record OnHit(String mobEffect, double seconds, double ignite, boolean confetti, boolean custom) {}

    /** One effect of the roster. Exactly the mechanisms its JSON names apply. */
    public record EffectSpec(String id, BrewKind kind, int act, double seconds, int charges, int hits, String mobEffect,
                             int amplifierBonus, AttributeSpec attribute, boolean custom, String instant,
                             double heal, double mana, OnHit onHit, boolean sludge, List<String> ingredients,
                             List<String> wards) {}

    private static final Map<String, MapEntry> MAPS = new LinkedHashMap<>();
    private static final Map<String, Ingredient> INGREDIENTS = new LinkedHashMap<>();
    /** Bumped on each roster reload, so the ingredients derived from makeup (#976) are rebuilt after it. */
    private static int rosterStamp;
    private static final Map<String, Salt> SALTS = new LinkedHashMap<>();
    private static final Map<String, EffectSpec> EFFECTS = new HashMap<>();
    /** The effects that keep mob effects off their drinker while they last ({@code wards}, #1473). */
    private static List<EffectSpec> warding = List.of();
    private static final Map<AlchemyFinish, List<String>> FINISHES = new LinkedHashMap<>();

    public static final Listener MAPS_LISTENER = new Listener("exile/alchemy_maps", AlchemyTables::loadMaps);
    public static final Listener INGREDIENTS_LISTENER = new Listener("exile/alchemy_ingredients", AlchemyTables::loadIngredients);
    public static final Listener EFFECTS_LISTENER = new Listener("exile/alchemy_effects", AlchemyTables::loadEffects);
    public static final Listener FINISHES_LISTENER = new Listener("exile/alchemy_finishes", AlchemyTables::loadFinishes);

    /** A JSON folder listener handing its files to a loader. */
    public static final class Listener extends SimpleJsonResourceReloadListener {
        private final Consumer<Map<ResourceLocation, JsonElement>> loader;

        Listener(String folder, Consumer<Map<ResourceLocation, JsonElement>> loader) {
            super(new Gson(), folder);
            this.loader = loader;
        }

        /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
        public void load(Map<ResourceLocation, JsonElement> files) { loader.accept(files); }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            loader.accept(files);
        }
    }

    // --- lookups ---------------------------------------------------------------------------------------------

    public static MapEntry map(String id) { return id == null ? null : MAPS.get(id); }

    public static Collection<MapEntry> maps() { return MAPS.values(); }

    public static AlchemyIngredient ingredient(String id) {
        Ingredient i = ingredientEntry(id);
        return i == null ? null : i.rules();
    }

    /** The roster's ingredient {@code id}, or the one derived from the makeup of the item with that id (#976). */
    public static Ingredient ingredientEntry(String id) {
        Ingredient i = INGREDIENTS.get(id);
        return i != null ? i : derived().get(id);
    }

    /** Every ingredient's rules by id, roster and derived, for the solver that re-solves old recipes (#1219). */
    public static Map<String, AlchemyIngredient> ingredientRules() {
        Map<String, AlchemyIngredient> out = new LinkedHashMap<>();
        INGREDIENTS.forEach((id, i) -> out.put(id, i.rules()));
        derived().forEach((id, i) -> out.putIfAbsent(id, i.rules()));
        return out;
    }

    private static Map<String, Ingredient> derived() { return DerivedIngredients.all(INGREDIENTS.values(), rosterStamp); }

    public static EffectSpec effect(String id) { return EFFECTS.get(id); }

    public static Collection<EffectSpec> effects() { return List.copyOf(EFFECTS.values()); }

    /** The effects whose {@code wards} list mob effects they clear and keep off ({@link WardVerbs}). */
    public static List<EffectSpec> warding() { return warding; }

    public static Salt salt(String id) { return SALTS.get(id); }

    /** Every salt, and every finish with the items that add it (for the recipe viewer). */
    public static Collection<Salt> salts() { return List.copyOf(SALTS.values()); }
    public static Collection<Ingredient> ingredients() {
        List<Ingredient> out = new ArrayList<>(INGREDIENTS.values());
        out.addAll(derived().values());
        return List.copyOf(out);
    }
    public static Map<AlchemyFinish, List<String>> finishes() { return Map.copyOf(FINISHES); }

    /** The ingredient this stack counts as: the roster's (by id or tag), else one derived from its makeup, or null. */
    public static Ingredient ingredientFor(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Ingredient i : INGREDIENTS.values()) if (matchesAny(stack, i.items())) return i;
        return DerivedIngredients.of(stack, INGREDIENTS.values(), rosterStamp);
    }

    public static Salt saltFor(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Salt s : SALTS.values()) if (matchesAny(stack, s.items())) return s;
        return null;
    }

    /** The map this stack fills an empty cauldron with, or null. */
    public static MapEntry mapFilledBy(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (MapEntry m : MAPS.values()) if (matchesAny(stack, m.fill())) return m;
        return null;
    }

    public static AlchemyFinish finishFor(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Map.Entry<AlchemyFinish, List<String>> e : FINISHES.entrySet()) if (matchesAny(stack, e.getValue())) return e.getKey();
        return null;
    }

    public static boolean matchesAny(ItemStack stack, List<String> keys) {
        for (String k : keys) if (matches(stack, k)) return true;
        return false;
    }

    public static boolean matches(ItemStack stack, String key) {
        try {
            if (key.startsWith("#")) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1))));
            return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(key));
        } catch (RuntimeException e) {
            return false;
        }
    }

    // --- loaders ---------------------------------------------------------------------------------------------

    private static void loadMaps(Map<ResourceLocation, JsonElement> files) {
        MAPS.clear();
        files.forEach((file, json) -> {
            try {
                JsonObject o = json.getAsJsonObject();
                String id = file.getPath();
                List<AlchemyMap.Node> nodes = new ArrayList<>();
                for (JsonElement e : GsonHelper.getAsJsonArray(o, "nodes", new JsonArray())) {
                    JsonObject n = e.getAsJsonObject();
                    nodes.add(new AlchemyMap.Node(GsonHelper.getAsString(n, "id"),
                            BrewKind.byId(GsonHelper.getAsString(n, "kind")).orElseThrow(), point(n),
                            GsonHelper.getAsDouble(n, "radius", 1.0),
                            n.has("element") ? GsonHelper.getAsString(n, "element") : null,
                            GsonHelper.getAsDouble(n, "xp", 6)));
                }
                List<AlchemyMap.Curdle> curdles = new ArrayList<>();
                for (JsonElement e : GsonHelper.getAsJsonArray(o, "curdles", new JsonArray())) {
                    JsonObject c = e.getAsJsonObject();
                    curdles.add(new AlchemyMap.Curdle(point(c), GsonHelper.getAsDouble(c, "radius")));
                }
                List<AlchemyMap.FarRegion> far = new ArrayList<>();
                for (JsonElement e : GsonHelper.getAsJsonArray(o, "far_regions", new JsonArray())) {
                    JsonObject r = e.getAsJsonObject();
                    far.add(new AlchemyMap.FarRegion(GsonHelper.getAsString(r, "element"),
                            GsonHelper.getAsDouble(r, "from"), GsonHelper.getAsDouble(r, "to")));
                }
                double inner = GsonHelper.getAsDouble(o, "inner_radius");
                AlchemyMap map = new AlchemyMap(id, GsonHelper.getAsString(o, "base", id), inner,
                        GsonHelper.getAsDouble(o, "outer_radius", inner), GsonHelper.getAsDouble(o, "depth", inner / 2),
                        nodes, curdles, far);
                MAPS.put(id, new MapEntry(map, GsonHelper.getAsInt(o, "act", 0), strings(o, "fill")));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad alchemy map {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} alchemy maps", MAPS.size());
    }

    /** A node's or curdle's centre: x, y and its depth z (0, on the surface, when absent). */
    private static Vec3 point(JsonObject o) {
        return new Vec3(GsonHelper.getAsDouble(o, "x"), GsonHelper.getAsDouble(o, "y"), GsonHelper.getAsDouble(o, "z", 0));
    }

    private static void loadIngredients(Map<ResourceLocation, JsonElement> files) {
        rosterStamp++;
        INGREDIENTS.clear();
        SALTS.clear();
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "ingredients", new JsonObject()).entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    List<Vec3> legs = new ArrayList<>();
                    for (JsonElement l : GsonHelper.getAsJsonArray(o, "path")) {
                        JsonArray a = l.getAsJsonArray();   // [east, north], or [east, north, up] for a reagent (#1219)
                        legs.add(new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.size() > 2 ? a.get(2).getAsDouble() : 0));
                    }
                    String element = o.has("element") ? GsonHelper.getAsString(o, "element") : null;
                    INGREDIENTS.put(e.getKey(), new Ingredient(new AlchemyIngredient(e.getKey(), legs, element), strings(o, "items")));
                }
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(root, "salts", new JsonObject()).entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    SALTS.put(e.getKey(), new Salt(e.getKey(), GsonHelper.getAsDouble(o, "degrees"), strings(o, "items")));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad alchemy ingredients {}: {}", file, ex.getMessage());
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} alchemy ingredients, {} salts", INGREDIENTS.size(), SALTS.size());
    }

    private static void loadEffects(Map<ResourceLocation, JsonElement> files) {
        EFFECTS.clear();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json.getAsJsonObject(), "effects").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    AttributeSpec attr = null;
                    if (o.has("attribute")) {
                        JsonObject a = GsonHelper.getAsJsonObject(o, "attribute");
                        attr = new AttributeSpec(ResourceLocation.parse(GsonHelper.getAsString(a, "id")),
                                GsonHelper.getAsDouble(a, "amount"), operation(GsonHelper.getAsString(a, "operation", "add_value")));
                    }
                    OnHit hit = null;
                    if (o.has("on_hit")) {
                        JsonObject h = GsonHelper.getAsJsonObject(o, "on_hit");
                        hit = new OnHit(h.has("mob_effect") ? GsonHelper.getAsString(h, "mob_effect") : null,
                                GsonHelper.getAsDouble(h, "seconds", 0), GsonHelper.getAsDouble(h, "ignite", 0),
                                GsonHelper.getAsBoolean(h, "confetti", false), GsonHelper.getAsBoolean(h, "custom", false));
                    }
                    EFFECTS.put(e.getKey(), new EffectSpec(e.getKey(),
                            BrewKind.byId(GsonHelper.getAsString(o, "kind", "draught")).orElse(BrewKind.DRAUGHT),
                            GsonHelper.getAsInt(o, "act", 0), GsonHelper.getAsDouble(o, "seconds", 0),
                            GsonHelper.getAsInt(o, "charges", 3), GsonHelper.getAsInt(o, "hits", 20),
                            o.has("mob_effect") ? GsonHelper.getAsString(o, "mob_effect") : null,
                            GsonHelper.getAsInt(o, "amplifier_bonus", 0), attr,
                            GsonHelper.getAsBoolean(o, "custom", false),
                            o.has("instant") ? GsonHelper.getAsString(o, "instant") : null,
                            GsonHelper.getAsDouble(o, "heal", 0), GsonHelper.getAsDouble(o, "mana", 0), hit,
                            GsonHelper.getAsBoolean(o, "sludge", false), strings(o, "ingredients"), strings(o, "wards")));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad alchemy effects {}: {}", file, ex.getMessage());
            }
        });
        warding = EFFECTS.values().stream().filter(s -> !s.wards().isEmpty()).toList();
        ExileCore.LOGGER.info("Exile Core: {} alchemy effects", EFFECTS.size());
    }

    private static void loadFinishes(Map<ResourceLocation, JsonElement> files) {
        FINISHES.clear();
        files.forEach((file, json) -> {
            try {
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(json.getAsJsonObject(), "finishes").entrySet()) {
                    AlchemyFinish f = AlchemyFinish.byId(e.getKey()).orElseThrow(() -> new IllegalArgumentException("unknown finish " + e.getKey()));
                    // several files may name the same finishing item (the roster and a material's own file); keep it once
                    List<String> items = FINISHES.computeIfAbsent(f, k -> new ArrayList<>());
                    for (JsonElement i : e.getValue().getAsJsonArray()) if (!items.contains(i.getAsString())) items.add(i.getAsString());
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad alchemy finishes {}: {}", file, ex.getMessage());
            }
        });
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (!o.has(key)) return out;
        for (JsonElement e : GsonHelper.getAsJsonArray(o, key)) out.add(e.getAsString());
        return out;
    }

    private static AttributeModifier.Operation operation(String s) {
        return switch (s) {
            case "add_multiplied_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "add_multiplied_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            default -> AttributeModifier.Operation.ADD_VALUE;
        };
    }
}
