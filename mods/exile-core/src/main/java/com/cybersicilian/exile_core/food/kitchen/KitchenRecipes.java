package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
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
 * The dishes a Cook's Table can make (food tab: What a complex dish asks of the kitchen), from
 * {@code data/<ns>/exile/kitchen_recipes/*.json}, keyed by the dish item:
 * <pre>{ "minecraft:bread": { "count": 1, "ingredients": [ { "item": "minecraft:wheat", "count": 3 } ],
 *   "needs": ["oven"], "ring": 3, "seconds": 8, "calories": 20, "xp": 10 } }</pre>
 * An ingredient is an {@code item} or a {@code tag}. {@code needs} are appliance kinds (the
 * {@code exile_core:kitchen/<kind>} block tags). {@code ring} is the kitchen grid ring the dish needs (3 to 6), which
 * comes with Cooking level. {@code xp} is optional; the tier default applies without it. Which dishes a player
 * knows will come from research (Skills and perks tab); until then every listed dish is known.
 */
public final class KitchenRecipes extends SimpleJsonResourceReloadListener {
    public static final KitchenRecipes INSTANCE = new KitchenRecipes();

    /** {@code item} or {@code tag} is set (the other null), so a recipe viewer can show what goes in. */
    public record Ingredient(String label, Predicate<ItemStack> test, int count, Item item, TagKey<Item> tag) {
        /** What a ghost of this ingredient shows (the item, or the tag's first member once tags are bound). */
        public java.util.function.Supplier<ItemStack> icon() {
            return () -> item != null ? new ItemStack(item, count)
                    : BuiltInRegistries.ITEM.getTag(tag).flatMap(set -> set.stream().findFirst())
                            .map(h -> new ItemStack(h, count)).orElse(ItemStack.EMPTY);
        }
    }

    public record Recipe(ResourceLocation id, Item output, int count, List<Ingredient> ingredients, List<String> needs,
                         int ring, double seconds, double calories, Double xp) {
        public ItemStack result() { return new ItemStack(output, count); }
    }

    private final Map<ResourceLocation, Recipe> recipes = new TreeMap<>();

    private KitchenRecipes() { super(new Gson(), "exile/kitchen_recipes"); }

    /** Loads the files directly (a remote client's copy, from {@code viewer/ViewerTables}). */
    public void load(Map<ResourceLocation, JsonElement> files) { apply(files, null, null); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        recipes.clear();
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                try {
                    ResourceLocation id = ResourceLocation.parse(e.getKey());
                    if (!BuiltInRegistries.ITEM.containsKey(id)) continue;   // a mod that is not installed
                    recipes.put(id, parse(id, e.getValue().getAsJsonObject()));
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad kitchen recipe {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        ExileCore.LOGGER.info("Exile Core: {} kitchen recipes", recipes.size());
    }

    private static Recipe parse(ResourceLocation id, JsonObject o) {
        List<Ingredient> ings = new ArrayList<>();
        for (JsonElement el : GsonHelper.getAsJsonArray(o, "ingredients")) {
            JsonObject i = el.getAsJsonObject();
            int count = GsonHelper.getAsInt(i, "count", 1);
            if (i.has("tag")) {
                TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(GsonHelper.getAsString(i, "tag")));
                ings.add(new Ingredient("#" + tag.location(), s -> s.is(tag), count, null, tag));
            } else {
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(GsonHelper.getAsString(i, "item")));
                ings.add(new Ingredient(item.getDescriptionId(), s -> s.is(item), count, item, null));
            }
        }
        List<String> needs = new ArrayList<>();
        if (o.has("needs")) for (JsonElement n : GsonHelper.getAsJsonArray(o, "needs")) needs.add(n.getAsString());
        Double xp = o.has("xp") ? GsonHelper.getAsDouble(o, "xp") : null;
        return new Recipe(id, BuiltInRegistries.ITEM.get(id), GsonHelper.getAsInt(o, "count", 1), List.copyOf(ings),
                List.copyOf(needs), GsonHelper.getAsInt(o, "ring", 3), GsonHelper.getAsDouble(o, "seconds", 10),
                GsonHelper.getAsDouble(o, "calories", 20), xp);
    }

    public Recipe get(ResourceLocation id) { return recipes.get(id); }

    /** Every dish, in id order (so cycling through them at the table is stable). */
    public List<Recipe> all() { return List.copyOf(recipes.values()); }
}
