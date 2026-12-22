package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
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

/**
 * What a workshop's table can make (docs/workshops.md). One loader serves every workshop: the kitchen's dishes
 * ({@code exile/kitchen_recipes}, all of domain {@code kitchen}) and the other workshops'
 * ({@code exile/workshop_recipes/<domain>/*.json}, the folder naming the domain). Each file maps a key to a recipe:
 * <pre>{ "minecraft:bread": { "count": 1, "ingredients": [ { "item": "minecraft:wheat", "count": 3 } ],
 *   "needs": ["oven"], "ring": 3, "seconds": 8, "calories": 20, "xp": 10 } }</pre>
 * The key is the result item, or, when the recipe has a {@code "result": {"item", "count"}}, the recipe's own id (so
 * one item may come from two workshops' recipes). Optional: {@code byproducts} (a list of {@code {"item", "count"}}
 * that come out beside the result), {@code skills} (which skills it trains, instead of the workshop's), and
 * {@code first_xp} (paid once per player the first time they make it, through {@code ExileXp.awardFirst}),
 * {@code smoke} (air pollution put into the chunk per batch, as a lit furnace adds about 2 a minute) and {@code perks}
 * (a skill node id to what it does to this recipe: {@code half_time}, {@code one_more} result, {@code half_smoke}).
 * An ingredient is an {@code item} or a {@code tag}; {@code needs} are the workshop's appliance kinds; {@code ring} is
 * the grid ring (3 to 6), which comes with the workshop's skill. A recipe whose result or an ingredient item isn't
 * installed is skipped.
 */
public final class WorkshopRecipes extends SimpleJsonResourceReloadListener {
    /** Every workshop but the kitchen. */
    public static final WorkshopRecipes WORKSHOPS = new WorkshopRecipes("exile/workshop_recipes", null);

    /** {@code item} or {@code tag} is set (the other null), so a recipe viewer can show what goes in. */
    public record Ingredient(String label, Predicate<ItemStack> test, int count, @Nullable Item item, @Nullable TagKey<Item> tag, @Nullable String gem) {
        public Ingredient(String label, Predicate<ItemStack> test, int count, @Nullable Item item, @Nullable TagKey<Item> tag) {
            this(label, test, count, item, tag, null);
        }
        /** What a ghost of this ingredient shows: the item, or the tag's first member once tags are bound. */
        public Supplier<ItemStack> icon() {
            if (gem != null) return () -> {
                ItemStack stack = com.cybersicilian.exile_core.bestiary.GemStacks.stack(gem, "normal");
                stack.setCount(count);
                return stack;
            };
            if (item != null) return () -> new ItemStack(item, count);
            return () -> BuiltInRegistries.ITEM.getTag(tag).flatMap(set -> set.stream().findFirst())
                    .map(h -> new ItemStack(h, count)).orElse(ItemStack.EMPTY);
        }
    }

    /** What a skill node does to a recipe it names. */
    public enum Perk { HALF_TIME, ONE_MORE, HALF_SMOKE }

    /** An item and a count that come out of a recipe. */
    public record Out(Item item, int count) {
        public ItemStack stack() { return new ItemStack(item, count); }
    }

    public record Recipe(String domain, ResourceLocation id, Item output, int count, List<Out> byproducts,
                         List<Ingredient> ingredients, List<String> needs, int ring, double seconds, double calories,
                         @Nullable Double xp, List<String> skills, double firstXp, double smoke, Map<String, Perk> perks,
                         @Nullable ResourceLocation pattern) {
        public Recipe(String domain, ResourceLocation id, Item output, int count, List<Out> byproducts,
                      List<Ingredient> ingredients, List<String> needs, int ring, double seconds, double calories,
                      @Nullable Double xp, List<String> skills, double firstXp, double smoke, Map<String, Perk> perks) {
            this(domain, id, output, count, byproducts, ingredients, needs, ring, seconds, calories, xp, skills,
                    firstXp, smoke, perks, null);
        }

        /** The result; a shard bath's is doped ({@code result.dope}, {@code chemistry/ShardBath}). */
        public ItemStack result() {
            return com.cybersicilian.exile_core.chemistry.ShardBath.stamp(id, new ItemStack(output, count));
        }

        /** Whether this recipe stays locked until {@link #pattern} is learned. */
        public boolean needsPattern() { return pattern != null; }

        /** Whether a perk the worker holds does {@code what} to this recipe. */
        public boolean perk(Perk what, Predicate<String> holds) {
            for (Map.Entry<String, Perk> e : perks.entrySet()) if (e.getValue() == what && holds.test(e.getKey())) return true;
            return false;
        }

        /** The result, then each byproduct. */
        public List<ItemStack> results() {
            List<ItemStack> out = new ArrayList<>();
            out.add(result());
            for (Out b : byproducts) out.add(b.stack());
            return out;
        }
    }

    private final String fixedDomain;
    private final Map<String, Map<ResourceLocation, Recipe>> byDomain = new TreeMap<>();

    /** @param fixedDomain the domain of every file, or null when each file's first folder names it */
    public WorkshopRecipes(String directory, @Nullable String fixedDomain) {
        super(new Gson(), directory);
        this.fixedDomain = fixedDomain;
    }

    /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        byDomain.clear();
        files.forEach((file, json) -> {
            String domain = fixedDomain != null ? fixedDomain : domainOf(file);
            if (domain == null) {
                ExileCore.LOGGER.error("Workshop recipes {} sit outside a workshop folder", file);
                return;
            }
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                if (e.getKey().startsWith("_")) continue;   // a note
                try {
                    Recipe r = parse(domain, ResourceLocation.parse(e.getKey()), e.getValue().getAsJsonObject());
                    if (r != null) byDomain.computeIfAbsent(domain, d -> new TreeMap<>()).put(r.id(), r);
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad workshop recipe {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: workshop recipes {}", counts());
    }

    @Nullable
    static String domainOf(ResourceLocation file) {
        int slash = file.getPath().indexOf('/');
        return slash <= 0 ? null : file.getPath().substring(0, slash);
    }

    private String counts() {
        StringBuilder b = new StringBuilder();
        byDomain.forEach((d, m) -> b.append(b.isEmpty() ? "" : ", ").append(d).append(' ').append(m.size()));
        return b.isEmpty() ? "none" : b.toString();
    }

    @Nullable
    private static Recipe parse(String domain, ResourceLocation key, JsonObject o) {
        ResourceLocation outId = key;
        int count = GsonHelper.getAsInt(o, "count", 1);
        if (o.has("result")) {
            JsonObject res = GsonHelper.getAsJsonObject(o, "result");
            outId = ResourceLocation.parse(GsonHelper.getAsString(res, "item"));
            count = GsonHelper.getAsInt(res, "count", 1);
            if (res.has("dope")) {   // a shard bath: the result is stamped with its element and school (#1123)
                JsonObject dope = GsonHelper.getAsJsonObject(res, "dope");
                com.cybersicilian.exile_core.chemistry.ShardBath.note(key, GsonHelper.getAsString(dope, "element"),
                        GsonHelper.getAsString(dope, "school"));
            }
        }
        if (!BuiltInRegistries.ITEM.containsKey(outId)) return null;   // a mod that is not installed
        List<Ingredient> ings = new ArrayList<>();
        for (JsonElement el : GsonHelper.getAsJsonArray(o, "ingredients")) {
            Ingredient ing = ingredient(el.getAsJsonObject());
            if (ing == null) return null;   // an ingredient from a mod that is not installed
            ings.add(ing);
        }
        List<Out> by = new ArrayList<>();
        if (o.has("byproducts")) {
            for (JsonElement el : GsonHelper.getAsJsonArray(o, "byproducts")) {
                JsonObject b = el.getAsJsonObject();
                ResourceLocation id = ResourceLocation.parse(GsonHelper.getAsString(b, "item"));
                if (BuiltInRegistries.ITEM.containsKey(id)) by.add(new Out(BuiltInRegistries.ITEM.get(id), GsonHelper.getAsInt(b, "count", 1)));
            }
        }
        Double xp = o.has("xp") ? GsonHelper.getAsDouble(o, "xp") : null;
        ResourceLocation pattern = o.has("pattern") ? ResourceLocation.parse(GsonHelper.getAsString(o, "pattern"))
                : o.has("research") ? ResourceLocation.parse(GsonHelper.getAsString(o, "research")) : null;
        return new Recipe(domain, key, BuiltInRegistries.ITEM.get(outId), count, List.copyOf(by), List.copyOf(ings),
                strings(o, "needs"), GsonHelper.getAsInt(o, "ring", 3), GsonHelper.getAsDouble(o, "seconds", 10),
                GsonHelper.getAsDouble(o, "calories", 20), xp, strings(o, "skills"), GsonHelper.getAsDouble(o, "first_xp", 0),
                GsonHelper.getAsDouble(o, "smoke", 0), perks(o), pattern);
    }

    @Nullable
    private static Ingredient ingredient(JsonObject i) {
        int count = GsonHelper.getAsInt(i, "count", 1);
        if (i.has("gem")) {
            String gem = ResourceLocation.parse(GsonHelper.getAsString(i, "gem")).toString();
            ResourceLocation gemItem = ResourceLocation.parse("apotheosis:gem");
            if (!BuiltInRegistries.ITEM.containsKey(gemItem)) return null;
            return new Ingredient(gem, s -> com.cybersicilian.exile_core.bestiary.GemStacks.gem(s)
                    .filter(gem::equals).isPresent(), count, BuiltInRegistries.ITEM.get(gemItem), null, gem);
        }
        if (i.has("tag")) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(GsonHelper.getAsString(i, "tag")));
            return new Ingredient("#" + tag.location(), s -> s.is(tag), count, null, tag);
        }
        ResourceLocation id = ResourceLocation.parse(GsonHelper.getAsString(i, "item"));
        if (!BuiltInRegistries.ITEM.containsKey(id)) return null;
        Item item = BuiltInRegistries.ITEM.get(id);
        return new Ingredient(item.getDescriptionId(), s -> s.is(item), count, item, null);
    }

    private static Map<String, Perk> perks(JsonObject o) {
        Map<String, Perk> out = new TreeMap<>();
        if (o.has("perks")) for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "perks").entrySet()) {
            out.put(e.getKey(), Perk.valueOf(e.getValue().getAsString().toUpperCase(java.util.Locale.ROOT)));
        }
        return Map.copyOf(out);
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) for (JsonElement n : GsonHelper.getAsJsonArray(o, key)) out.add(n.getAsString());
        return List.copyOf(out);
    }

    /** Adds a recipe that runs with no other mod installed, for GameTests (a reload drops it). */
    public void putForTest(Recipe r) { byDomain.computeIfAbsent(r.domain(), d -> new TreeMap<>()).put(r.id(), r); }

    /** A recipe by id, in any domain. */
    @Nullable
    public Recipe get(ResourceLocation id) {
        for (Map<ResourceLocation, Recipe> m : byDomain.values()) {
            Recipe r = m.get(id);
            if (r != null) return r;
        }
        return null;
    }

    /** Every recipe, by domain then id (so cycling through them at a table is stable). */
    public List<Recipe> all() {
        List<Recipe> out = new ArrayList<>();
        byDomain.values().forEach(m -> out.addAll(m.values()));
        return out;
    }

    /** One workshop's recipes, in id order. */
    public List<Recipe> all(String domain) {
        Map<ResourceLocation, Recipe> m = byDomain.get(domain);
        return m == null ? List.of() : List.copyOf(m.values());
    }
}
