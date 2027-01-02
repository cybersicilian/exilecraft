package com.cybersicilian.exile_core.data;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.DishFamilies;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.Nutrients;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The one food table (Design tab: Calories and cuisine; food tab: Dishes by tier, Preservation and storage), from
 * {@code data/<ns>/exile/foods/*.json}:
 * <pre>{ "minecraft:bread": { "calories": 500, "carbs": 16, "protein": 4, "fat": 1, "vitamins": 0,
 *   "tier": "cooked", "group": "bread", "poison": 0, "table_effect": "steady_hands", "minutes": 10 } }</pre>
 * {@code table_effect} names the work verb a dish carries (Skills and perks tab: dishes carry table effects; never a
 * skill boost) for {@code minutes} (10 when absent).
 * Optional {@code durability_servings} means one point of durability is one bite of the whole row.
 * Optional {@code variety} groups flavours for repeats, variety hearts and first-cook credit.
 * {@code group} gives the food tab's shelf life; {@code fresh_days}/{@code rot_days} override it, and the old
 * {@code spoil_days} means rotten at that day. A food with no row falls back to its vanilla nutrition x
 * {@link #FALLBACK_CALORIES_PER_POINT}, all carbs, with its tier from the {@code exile_core:food/<tier>} item tags,
 * so an unlisted mod food still feeds you but never balances a diet.
 */
public final class FoodTable extends SimpleJsonResourceReloadListener {
    public static final FoodTable INSTANCE = new FoodTable();
    public static final int FALLBACK_CALORIES_PER_POINT = 120;

    /** A row: the food, its table effect if any, and its Cooking XP if it overrides the tier default. */
    public record Entry(Food food, Cuisine.TableEffectSpec tableEffect, Double xp, boolean durabilityServings) {}

    private final VariantTable<Entry> foods = new VariantTable<>();

    private DishFamilies families = new DishFamilies(Map.of());

    public DishFamilies families() { return families; }
    public String dishKey(String item) { return families.key(item); }

    /** Check the original item keys too, so old cooking firsts survive a family merge. */
    public boolean firstCook(Progress progress, String item) {
        if (families.seen(item, id -> progress.seen("cook:" + id))) return false;
        return progress.first("cook:" + item) > 1;
    }

    private FoodTable() { super(new Gson(), "exile/foods"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        load(files);
    }

    /** Both the eating event and remote tooltips use the server's food definitions. */
    public void load(Map<ResourceLocation, JsonElement> files) {
        foods.clear();
        var profiles = new Profiles();
        Map<String, String> groups = new HashMap<>();
        files.forEach((file, json) -> {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                try {
                    JsonObject row = e.getValue().getAsJsonObject();
                    String id = e.getKey();
                    String group = row.has("variety") ? row.get("variety").getAsString().trim() : "";
                    foods.put(ResourceLocation.parse(id), profiles.parse(id, row));
                    if (group.isEmpty()) groups.remove(id);
                    else groups.put(id, group);
                } catch (RuntimeException ex) {
                    ExileCore.LOGGER.error("Bad food {} in {}: {}", e.getKey(), file, ex.getMessage());
                }
            }
        });
        families = new DishFamilies(groups);
        ExileCore.LOGGER.info("Exile Core: {} foods", foods.size());
    }

    /** Only immutable nutritional data is shared. The food ID, servings and firsts remain distinct. */
    private static final class Profiles {
        private final ObjectOpenHashSet<Nutrients> nutrients = new ObjectOpenHashSet<>();
        private final ObjectOpenHashSet<Spoilage.Shelf> shelves = new ObjectOpenHashSet<>();
        private final ObjectOpenHashSet<Cuisine.TableEffectSpec> effects = new ObjectOpenHashSet<>();

        Entry parse(String id, JsonObject o) {
            Nutrients n = new Nutrients(JsonTables.num(o, "carbs", 0), JsonTables.num(o, "protein", 0),
                    JsonTables.num(o, "fat", 0), JsonTables.num(o, "vitamins", 0));
            FoodTier tier = o.has("tier") ? FoodTier.byId(o.get("tier").getAsString())
                    .orElseThrow(() -> new IllegalArgumentException("unknown tier")) : FoodTier.RAW;
            Spoilage.Shelf shelf = Spoilage.Shelf.NEVER;
            if (o.has("group")) {
                shelf = Spoilage.FoodGroup.byId(o.get("group").getAsString())
                        .orElseThrow(() -> new IllegalArgumentException("unknown group")).shelf();
            } else if (o.has("spoil_days")) {
                shelf = Spoilage.Shelf.ofRotDays(JsonTables.num(o, "spoil_days", 0));
            }
            if (o.has("fresh_days") || o.has("rot_days")) {
                shelf = new Spoilage.Shelf(JsonTables.num(o, "fresh_days", shelf.freshDays()),
                        JsonTables.num(o, "rot_days", shelf.rotDays()),
                        !o.has("rots") || o.get("rots").getAsBoolean());
            }
            Food food = new Food(id, (int) JsonTables.num(o, "calories", 0), nutrients.addOrGet(n),
                    shelves.addOrGet(shelf), tier, JsonTables.num(o, "poison", 0));
            Cuisine.TableEffectSpec effect = null;
            if (o.has("table_effect")) {
                effect = effects.addOrGet(new Cuisine.TableEffectSpec(o.get("table_effect").getAsString(),
                        JsonTables.num(o, "minutes", 10)));
            }
            Double xp = o.has("xp") ? JsonTables.num(o, "xp", 0) : null;
            return new Entry(food, effect, xp, o.has("durability_servings") && o.get("durability_servings").getAsBoolean());
        }
    }

    /** The row for an item, or null when the table has none. */
    public Entry entry(Item item) { return foods.get(BuiltInRegistries.ITEM.getKey(item)); }

    /** These foods already keep their own remainder. Their final use consumes the item. */
    public boolean durabilityServings(ItemStack stack) {
        Entry row = entry(stack.getItem());
        return row != null && row.durabilityServings();
    }

    /** The food profile for an eaten stack, or null when it is not food. */
    public Food forStack(ItemStack stack, FoodProperties vanilla) {
        Entry e = entry(stack.getItem());
        if (e != null) {
            if (!e.durabilityServings()) return e.food();
            int count = stack.getMaxDamage();
            int index = stack.getDamageValue();
            return index < 0 || index >= count ? null : e.food().bite(index, count);
        }
        if (vanilla == null) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        int cal = vanilla.nutrition() * FALLBACK_CALORIES_PER_POINT;
        return new Food(id.toString(), cal, new Nutrients(vanilla.nutrition(), 0, 0, 0), Spoilage.Shelf.NEVER, tagTier(stack));
    }

    /** A food's tier from the {@code exile_core:food/<tier>} item tags, for foods with no row; raw when untagged. */
    public static FoodTier tagTier(ItemStack stack) {
        for (FoodTier t : new FoodTier[] {FoodTier.COMPLEX, FoodTier.COOKED, FoodTier.CAMPFIRE}) {
            if (stack.is(TIER_TAGS.get(t))) return t;
        }
        return FoodTier.RAW;
    }

    private static final Map<FoodTier, TagKey<Item>> TIER_TAGS = new HashMap<>();

    static {
        for (FoodTier t : FoodTier.values()) {
            TIER_TAGS.put(t, TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "food/" + t.id())));
        }
    }
}
