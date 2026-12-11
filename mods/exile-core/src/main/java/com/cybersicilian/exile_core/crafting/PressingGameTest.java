package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Pressing goods (Ian, 2026-12-11; docs/systems/pressing.md, #3229): no block of anything is packed in a crafting grid.
 * The exile-progression datapack removes the grids by id ({@code exile_core/exile/recipe_rules/pressing.json}) and adds
 * a Create compacting recipe per block ({@code exile_core:pressing/<ns>/<block>}), written by
 * {@code tools/progression/pressing.py}. This checks one block of each tier in the real recipe load: no crafting recipe
 * makes it, its press recipe is there and is compacting, unpacking by hand stays, and the Mechanical Press takes no iron
 * block (an iron block now needs the press). Without Create or the pack's datapack it passes with nothing to check.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PressingGameTest {
    /** One block per tier: cold, cold (the burner's own coal block), wet, hot, superheated. */
    private static final String[] BLOCKS = {
        "minecraft:hay_block", "minecraft:coal_block", "minecraft:redstone_block", "minecraft:iron_block",
        "minecraft:diamond_block"
    };
    private static final ResourceLocation COMPACTING = ResourceLocation.fromNamespaceAndPath("create", "compacting");
    private static final ResourceLocation PRESS_RECIPE =
            ResourceLocation.fromNamespaceAndPath("create", "crafting/kinetics/mechanical_press");

    private PressingGameTest() {}

    private static boolean packLoaded(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) return false;
        return h.getLevel().getServer().getPackRepository().getSelectedIds().stream()
                .anyMatch(id -> id.contains("exile-progression") || id.contains("exile_progression"));
    }

    @GameTest(template = "empty")
    public static void blocksArePressedNotCrafted(GameTestHelper h) {
        if (!packLoaded(h)) {
            ExileCore.LOGGER.info("PressingGameTest: Create or the exile-progression datapack isn't loaded; skipped");
            h.succeed();
            return;
        }
        RecipeManager recipes = h.getLevel().getRecipeManager();
        var access = h.getLevel().registryAccess();
        List<String> wrong = new ArrayList<>();
        for (String block : BLOCKS) {
            ResourceLocation id = ResourceLocation.parse(block);
            var item = BuiltInRegistries.ITEM.get(id);
            for (RecipeHolder<CraftingRecipe> r : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
                if (r.value().getResultItem(access).is(item)) wrong.add(r.id() + " still crafts " + block);
            }
            ResourceLocation press = ResourceLocation.fromNamespaceAndPath("exile_core",
                    "pressing/" + id.getNamespace() + "/" + id.getPath());
            Optional<RecipeHolder<?>> pressed = recipes.byKey(press);
            if (pressed.isEmpty()) {
                wrong.add("no press recipe " + press);
            } else {
                ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(pressed.get().value().getType());
                if (!COMPACTING.equals(type)) wrong.add(press + " is " + type + ", not create:compacting");
            }
        }
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unpackingByHandStays(GameTestHelper h) {
        if (!packLoaded(h)) {
            h.succeed();
            return;
        }
        RecipeManager recipes = h.getLevel().getRecipeManager();
        var access = h.getLevel().registryAccess();
        boolean unpack = false;
        for (RecipeHolder<CraftingRecipe> r : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = r.value().getResultItem(access);
            if (!out.is(Items.IRON_INGOT) || out.getCount() != 9) continue;
            for (Ingredient i : r.value().getIngredients()) unpack |= i.test(new ItemStack(Items.IRON_BLOCK));
        }
        h.assertTrue(unpack, "no crafting recipe unpacks an iron block into 9 ingots");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void thePressTakesNoIronBlock(GameTestHelper h) {
        if (!packLoaded(h)) {
            h.succeed();
            return;
        }
        Optional<RecipeHolder<?>> press = h.getLevel().getRecipeManager().byKey(PRESS_RECIPE);
        h.assertTrue(press.isPresent(), "the Mechanical Press has no recipe " + PRESS_RECIPE);
        for (Ingredient i : press.get().value().getIngredients()) {
            h.assertFalse(i.test(new ItemStack(Items.IRON_BLOCK)),
                    "the Mechanical Press needs an iron block, which only a press can make");
        }
        h.succeed();
    }
}
