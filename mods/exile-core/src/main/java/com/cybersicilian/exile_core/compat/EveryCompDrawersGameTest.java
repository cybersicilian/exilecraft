package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every Compat's Storage Drawers for modded woods ask for Resonium like the oak ones (#76, #2506). The pack's oak
 * drawer recipes (datapacks/exile-progression/data/storagedrawers/recipe/*_drawers_*.json) add a Resonium dust to the
 * shape; Every Compat writes each modded wood's drawers by copying the oak recipe it reads from the server's
 * resources, so the override should carry over. This test is the in-game check: every crafting recipe whose result is
 * one of Every Compat's drawers (an {@code everycomp:} id with {@code _drawers_} in it) must take {@code #c:dusts/resonium}. A failure lists them;
 * the fix is a per-wood override, or an ingredient rule that adds the dust. Without Every Compat or Storage Drawers it
 * passes with nothing to check.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class EveryCompDrawersGameTest {
    private static final TagKey<Item> RESONIUM =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/resonium"));

    private EveryCompDrawersGameTest() {}

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent e) {
        e.register(EveryCompDrawersGameTest.class);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void everyCompDrawersTakeResonium(GameTestHelper h) {
        if (!ModList.get().isLoaded("everycomp") || !ModList.get().isLoaded("storagedrawers")) { h.succeed(); return; }
        var access = h.getLevel().registryAccess();
        int seen = 0;
        List<String> plain = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : h.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack result = holder.value().getResultItem(access);
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(result.getItem());
            if (!id.getNamespace().equals("everycomp") || !id.getPath().contains("_drawers_")) continue;
            seen++;
            if (!takesResonium(holder.value().getIngredients())) plain.add(holder.id().toString());
        }
        ExileCore.LOGGER.info("Every Compat drawers: {} recipes checked, {} without Resonium", seen, plain.size());
        if (plain.isEmpty()) h.succeed();
        else h.fail(plain.size() + " Every Compat drawer recipes skip Resonium, e.g. " + String.join(", ", plain.stream().limit(8).toList()));
    }

    private static boolean takesResonium(List<Ingredient> ingredients) {
        for (Ingredient ingredient : ingredients) {
            for (ItemStack stack : ingredient.getItems()) if (stack.is(RESONIUM)) return true;
        }
        return false;
    }
}
