package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Arrays;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The vanilla crafting table is gone (its recipe is removed by the exile-progression data pack): the crafting stump is
 * the first station, and nothing should be done two ways. About two dozen recipes in other mods still ask for a
 * crafting table as a part (Chipped benches, Oritech's assembler, a Tinkers modifier...). Rather than override each
 * mod's file, every ingredient that is only a crafting table is re-pointed to {@code #exile_core:crafting_stumps}
 * after recipes load (server start and every /reload), so new mods are covered too. Recipes whose ingredient list is
 * a copy are untouched; those would need their own override.
 */
public final class CraftingTableIngredients {
    public static final TagKey<Item> STUMPS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crafting_stumps"));

    @SubscribeEvent
    public void onServerStarting(ServerAboutToStartEvent e) { rewrite(e.getServer()); }

    @SubscribeEvent
    public void onTags(TagsUpdatedEvent e) {
        if (e.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) rewrite(server);
    }

    static void rewrite(MinecraftServer server) {
        Ingredient stumps = Ingredient.of(STUMPS);
        int changed = 0;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            NonNullList<Ingredient> list;
            try {
                list = recipe.getIngredients();
            } catch (RuntimeException ex) {
                continue;
            }
            for (int i = 0; i < list.size(); i++) {
                if (!onlyCraftingTable(list.get(i))) continue;
                try {
                    list.set(i, stumps);
                    changed++;
                } catch (UnsupportedOperationException ex) {
                    ExileCore.LOGGER.warn("Recipe {} asks for a crafting table but its ingredients can't be re-pointed", holder.id());
                }
            }
        }
        if (changed > 0) ExileCore.LOGGER.info("Re-pointed {} crafting table ingredients to the crafting stump", changed);
    }

    private static boolean onlyCraftingTable(Ingredient ing) {
        if (ing.isEmpty()) return false;
        ItemStack[] items = ing.getItems();
        return items.length > 0 && Arrays.stream(items).allMatch(s -> s.is(Items.CRAFTING_TABLE));
    }
}
