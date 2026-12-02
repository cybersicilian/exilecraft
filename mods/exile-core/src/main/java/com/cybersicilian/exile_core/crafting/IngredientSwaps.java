package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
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
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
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
 * A value starting with {@code #} is an item tag. An entry whose either side isn't registered is skipped. Recipes
 * whose ingredient list is a copy are untouched (logged); those need their own override.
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

    static void rewrite(MinecraftServer server) {
        Map<Item, String> table = INSTANCE.swaps;
        IngredientRoles roles = IngredientRoles.INSTANCE;
        if (table.isEmpty() && !roles.active()) return;
        Map<Item, Ingredient> resolved = new HashMap<>();
        int changed = 0;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            NonNullList<Ingredient> list;
            try {
                list = recipe.getIngredients();
            } catch (RuntimeException ex) {
                continue;
            }
            String id = holder.id().toString();
            for (int i = 0; i < list.size(); i++) {
                Item cut = onlyCut(list.get(i), table);
                IngredientRoles.Role role = cut == null && roles.active() ? roles.match(id, list.get(i)) : null;
                Ingredient to = cut != null ? resolved.computeIfAbsent(cut, c -> target(table.get(c)))
                        : role != null ? Ingredient.of(role.to()) : null;
                if (to == null) continue;
                boolean set;
                try {
                    list.set(i, to);
                    // Stonecutting, smelting and other single-ingredient recipes hand out a fresh list on every call,
                    // so the set above lands on a copy: look again before counting it (#1624).
                    NonNullList<Ingredient> after = recipe.getIngredients();
                    set = i < after.size() && after.get(i) == to;
                } catch (RuntimeException ex) {
                    set = false;
                }
                if (role != null) {
                    roles.landed(role, set);   // a role's one-ingredient recipes wait for #1624; check_roles.py lists them
                } else if (set) {
                    changed++;
                } else {
                    ExileCore.LOGGER.warn("Recipe {} asks for the cut {} but its ingredients can't be re-pointed: give it"
                            + " an override", holder.id(), BuiltInRegistries.ITEM.getKey(cut));
                }
            }
        }
        if (changed > 0) ExileCore.LOGGER.info("Re-pointed {} ingredients that asked for cut parts", changed);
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
