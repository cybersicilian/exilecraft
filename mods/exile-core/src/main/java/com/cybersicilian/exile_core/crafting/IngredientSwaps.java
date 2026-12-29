package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mixin.AbstractCookingRecipeAccess;
import com.cybersicilian.exile_core.mixin.SingleItemRecipeAccess;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Cut parts never leave a hole (rule 9): when the pack cuts an item that other mods' recipes ask for as a part (the
 * crafting table for the stump, #170; the redstone machines Create replaces; the furnaces for the kiln hatch and the
 * blast furnace; vanilla gear for its Tinkers build), every ingredient that is only that item is re-pointed to its
 * replacement after recipes load (server start and every /reload), so mods added later are covered too, without an
 * override file per recipe.
 *
 * <p>The table is data, {@code data/<ns>/exile/ingredient_swaps/*.json}:
 * <pre>{ "swaps": { "minecraft:piston": "create:mechanical_piston", "minecraft:crafting_table": "#exile_core:crafting_stumps" } }</pre>
 * A value starting with {@code #} is an item tag. An entry whose either side isn't registered is skipped. Stonecutting
 * and cooking recipes, whose ingredient list is a copy, are re-pointed on their field (#1624); another mod's recipe
 * whose list is a copy is untouched (logged) and needs its own override. A recipe whose type lists no ingredients at
 * all (a custom type that keeps them elsewhere) can't be seen: the rewrite logs those types once per load.
 */
public final class IngredientSwaps extends SimpleJsonResourceReloadListener {
    public static final IngredientSwaps INSTANCE = new IngredientSwaps();

    private volatile Map<Item, String> swaps = Map.of();

    private IngredientSwaps() { super(new Gson(), "exile/ingredient_swaps"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<Item, String> out = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                JsonObject table = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "swaps");
                for (Map.Entry<String, JsonElement> e : table.entrySet()) {
                    BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(e.getKey()))
                            .ifPresent(item -> out.put(item, e.getValue().getAsString()));
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad ingredient-swap file {}: {}", file, ex.getMessage());
            }
        });
        swaps = Map.copyOf(out);
    }

    /** Registers the table, the ingredient roles ({@link IngredientRoles}) and the rewrite on the game bus. */
    public static void register(net.neoforged.bus.api.IEventBus gameBus) {
        gameBus.addListener((AddReloadListenerEvent e) -> {
            e.addListener(INSTANCE);
            e.addListener(IngredientRoles.INSTANCE);
        });
        gameBus.register(new Rewriter());
    }

    /** The replacement ingredient, or null when the target isn't registered. */
    private static Ingredient target(String to) {
        if (to.startsWith("#")) return Ingredient.of(TagKey.create(Registries.ITEM, ResourceLocation.parse(to.substring(1))));
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(to)).map(i -> Ingredient.of(i)).orElse(null);
    }

    /** The cut item this ingredient asks for, when it asks for nothing else. */
    private static Item onlyCut(Ingredient ing, Map<Item, String> table) {
        if (ing.isEmpty()) return null;
        ItemStack[] items = ing.getItems();
        if (items.length == 0) return null;
        Item first = items[0].getItem();
        if (!table.containsKey(first)) return null;
        return Arrays.stream(items).allMatch(s -> s.is(first)) ? first : null;
    }

    /**
     * Sets slot {@code i} of a recipe to {@code to}; false when it didn't land. Stonecutting and cooking recipes hand
     * out a fresh list on every call, so a set on the list lands on a copy: their one ingredient is set on the field
     * instead (#1624). Other mods' one-ingredient recipes that copy still need an override. Package-visible for
     * {@link IngredientSwapsGameTest}.
     */
    static boolean put(Recipe<?> recipe, NonNullList<Ingredient> list, int i, Ingredient to) {
        try {
            list.set(i, to);
            if (holds(recipe, i, to)) return true;
            if (i != 0) return false;
            if (recipe instanceof SingleItemRecipeAccess one) one.exile$setIngredient(to);
            else if (recipe instanceof AbstractCookingRecipeAccess cooked) cooked.exile$setIngredient(to);
            else return false;
            return holds(recipe, i, to);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static boolean holds(Recipe<?> recipe, int i, Ingredient to) {
        NonNullList<Ingredient> now = recipe.getIngredients();
        return i < now.size() && now.get(i) == to;
    }

    /** Keep a direct exchange from the old item to its replacement. Swapping here would require
     * the finished item to make itself, as with a recovered vanilla cauldron (#3755). */
    static boolean converts(Recipe<?> recipe, String target, HolderLookup.Provider registries) {
        if (recipe.getClass() != ShapelessRecipe.class || recipe.getIngredients().size() != 1
                || target.startsWith("#")) return false;
        ItemStack result = recipe.getResultItem(registries);
        return result.getCount() == 1 && result.getComponentsPatch().isEmpty()
                && target.equals(BuiltInRegistries.ITEM.getKey(result.getItem()).toString());
    }

    static void rewrite(MinecraftServer server) {
        Map<Item, String> table = INSTANCE.swaps;
        IngredientRoles roles = IngredientRoles.INSTANCE;
        if (table.isEmpty() && !roles.active()) return;
        Map<Item, Ingredient> resolved = new HashMap<>();
        Map<String, Integer> unseen = new TreeMap<>();   // recipe type -> recipes that list no ingredients (#1624)
        int changed = 0;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            NonNullList<Ingredient> list;
            String type = String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()));
            try {
                list = recipe.getIngredients();
            } catch (RuntimeException ex) {
                unseen.merge(type, 1, Integer::sum);
                continue;
            }
            if (list.isEmpty() && !(recipe instanceof CustomRecipe)) unseen.merge(type, 1, Integer::sum);
            String id = holder.id().toString();
            for (int i = 0; i < list.size(); i++) {
                Item cut = onlyCut(list.get(i), table);
                if (cut != null && converts(recipe, table.get(cut), server.registryAccess())) continue;
                IngredientRoles.Role role = cut == null && roles.active() ? roles.match(id, list.get(i)) : null;
                Ingredient to = cut != null ? resolved.computeIfAbsent(cut, c -> target(table.get(c)))
                        : role != null ? Ingredient.of(role.to()) : null;
                if (to == null) continue;
                boolean set = put(recipe, list, i, to);
                if (role != null) {
                    roles.landed(role, set);   // check_roles.py lists the slots a role can't reach
                } else if (set) {
                    changed++;
                } else {
                    ExileCore.LOGGER.warn("Recipe {} asks for the cut {} but its ingredients can't be re-pointed: give it"
                            + " an override", holder.id(), BuiltInRegistries.ITEM.getKey(cut));
                }
            }
        }
        if (changed > 0) ExileCore.LOGGER.info("Re-pointed {} ingredients that asked for cut parts", changed);
        if (!unseen.isEmpty()) {
            ExileCore.LOGGER.info("{} recipes list no ingredients, so cut-part swaps and ingredient roles can't reach them"
                    + " (one that asks for a cut part needs an override), by type: {}",
                    unseen.values().stream().mapToInt(Integer::intValue).sum(), unseen);
        }
        roles.report();
    }

    /** Runs the rewrite once recipes and tags are in: at server start and after every /reload. */
    public static final class Rewriter {
        @SubscribeEvent
        public void onServerStarting(ServerAboutToStartEvent e) { rewrite(e.getServer()); }

        @SubscribeEvent
        public void onTags(TagsUpdatedEvent e) {
            if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) rewrite(server);
        }
    }
}
