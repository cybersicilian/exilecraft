package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.recipes.IdPatterns;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Ingredient roles: a job several materials can do (holding things together, setting a jelly) and the recipes that ask
 * for it in that sense. A slime ball glues a lead and sets a jello, but bounces a slime block; only the first two are
 * the role's, so a role names its recipes rather than taking every slot the item fills (docs/progression/
 * design-calls-ingredient-roles.md).
 *
 * <p>The table is data, one file per role, {@code data/<ns>/exile/ingredient_roles/<role>.json}:
 * <pre>{ "role": "#exile_core:binders",
 *   "stands_for": ["minecraft:slime_ball", "#c:slime_balls"],
 *   "recipes": ["minecraft:lead", "tide:bobbers/*"],
 *   "except": [] }</pre>
 * In a recipe whose id matches {@code recipes} and not {@code except} (ids or globs, as recipe rules read them), an
 * ingredient that asks only for a {@code stands_for} item, or is exactly a {@code stands_for} tag, becomes the role's
 * tag. The role tag holds the original too, so nothing that worked before stops working. {@link IngredientSwaps}
 * applies roles in the same pass as its swaps, after recipes and tags load.
 */
public final class IngredientRoles extends SimpleJsonResourceReloadListener {
    public static final IngredientRoles INSTANCE = new IngredientRoles();

    /** One role: what it stands in for, in which recipes, and the tag it becomes. */
    record Role(ResourceLocation id, TagKey<Item> to, Set<Item> items, Set<TagKey<Item>> tags, IdPatterns recipes,
                IdPatterns except) {
        boolean covers(String recipeId) { return recipes.matches(recipeId) && !except.matches(recipeId); }

        boolean standsFor(Ingredient ing) {
            if (ing.isEmpty()) return false;
            if (!ing.isCustom()) {
                Ingredient.Value[] values = ing.getValues();
                if (values.length == 1 && values[0] instanceof Ingredient.TagValue tv && tags.contains(tv.tag())) return true;
            }
            ItemStack[] stacks = ing.getItems();
            if (stacks.length == 0 || !items.contains(stacks[0].getItem())) return false;
            Item first = stacks[0].getItem();
            for (ItemStack s : stacks) if (!s.is(first)) return false;
            return true;
        }
    }

    private volatile List<Role> roles = List.of();
    private final Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
    private final Map<ResourceLocation, Integer> missed = new LinkedHashMap<>();

    private IngredientRoles() { super(new Gson(), "exile/ingredient_roles"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Role> out = new ArrayList<>();
        files.forEach((file, json) -> {
            try {
                out.add(parse(file, json.getAsJsonObject()));
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad ingredient-role file {}: {}", file, ex.getMessage());
            }
        });
        roles = List.copyOf(out);
    }

    private static Role parse(ResourceLocation file, JsonObject o) {
        String to = GsonHelper.getAsString(o, "role");
        if (!to.startsWith("#")) throw new IllegalArgumentException("role must be an item tag (#ns:path), got " + to);
        Set<Item> items = new HashSet<>();
        Set<TagKey<Item>> tags = new HashSet<>();
        for (String s : strings(GsonHelper.getAsJsonArray(o, "stands_for"))) {
            if (s.startsWith("#")) tags.add(tag(s));
            else BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(s)).ifPresent(items::add);
        }
        return new Role(file, tag(to), Set.copyOf(items), Set.copyOf(tags),
                new IdPatterns(strings(GsonHelper.getAsJsonArray(o, "recipes"))),
                new IdPatterns(strings(GsonHelper.getAsJsonArray(o, "except", new JsonArray()))));
    }

    private static TagKey<Item> tag(String s) { return TagKey.create(Registries.ITEM, ResourceLocation.parse(s.substring(1))); }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(e -> out.add(e.getAsString()));
        return out;
    }

    boolean active() { return !roles.isEmpty(); }

    /** The role that stands in for this recipe's slot, or null when none does. */
    Role match(String recipeId, Ingredient ing) {
        for (Role role : roles) {
            if (role.covers(recipeId) && role.standsFor(ing)) return role;
        }
        return null;
    }

    /** Counts a slot a role re-pointed, or one it couldn't reach (a one-ingredient recipe's copied list, #1624). */
    void landed(Role role, boolean set) {
        (set ? counts : missed).merge(role.id(), 1, Integer::sum);
    }

    /** Logs and clears how many slots each role took in the pass that just ran. */
    void report() {
        if (!counts.isEmpty()) ExileCore.LOGGER.info("Ingredient roles re-pointed {}", counts);
        if (!missed.isEmpty()) ExileCore.LOGGER.info("Ingredient roles left {} in one-ingredient recipes (#1624)", missed);
        counts.clear();
        missed.clear();
    }
}
