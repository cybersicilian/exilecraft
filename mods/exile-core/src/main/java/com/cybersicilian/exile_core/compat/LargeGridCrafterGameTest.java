package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.crafting.rules.LargeGridRecipes;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.GroupedItems;
import net.createmod.catnip.math.Pointing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Check the final manager after conditions, fittings, recipe cuts and Create's own codec. */
@PrefixGameTestTemplate(false)
public final class LargeGridCrafterGameTest {
    private LargeGridCrafterGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void expandedGridsRunInMechanicalCrafters(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        var pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_crafter")));
        var crafter = h.getBlockEntity(pos);
        var player = MockPlayers.join(h, "grid_owner");
        try {
            var owner = Characters.id(player);
            crafter.setData(CompatAttachments.MACHINE_OWNER, owner);
            boolean square = false;
            for (var holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
                if (!(holder.value() instanceof GridShapedRecipe hand) || hand.canCraftInDimensions(3, 3)) continue;
                String id = LargeGridRecipes.poweredId(holder.id().toString());
                var partner = manager.byKey(ResourceLocation.parse(id)).orElseThrow();
                if (!(partner.value() instanceof MechanicalCraftingRecipe drive)) {
                    h.fail("Wrong Create recipe type for " + id);
                    return;
                }
                int width = hand.getWidth(), height = hand.getHeight();
                h.assertTrue(width == drive.getWidth() && height == drive.getHeight(), "Wrong dimensions for " + id);
                var result = hand.getResultItem(level.registryAccess());
                h.assertTrue(ItemStack.matches(result, drive.getResultItem(level.registryAccess())), "Wrong batch for " + id);
                // A reduced dev pack can have recipes for metals with no supplier installed.
                if (hand.isIncomplete()) continue;
                var grid = group(hand, false);
                h.assertTrue(drive.matches(MechanicalCraftingInput.of(grid), level), "Wrong stock for " + id);
                h.assertTrue(drive.matches(MechanicalCraftingInput.of(group(hand, true)), level), "Wrong mirror for " + id);
                if (width != CraftGrid.MAX || height != CraftGrid.MAX) continue;
                square = true;
                MachineRuns.ticking(crafter);
                try {
                    if (!Patterns.knows(level.getServer(), owner, holder.id())) {
                        h.assertTrue(RecipeGridHandler.tryToApplyRecipe(level, grid) == null, "Unlearned " + id);
                        Patterns.learn(level.getServer(), owner, holder.id());
                    }
                    var made = RecipeGridHandler.tryToApplyRecipe(level, grid);
                    h.assertTrue(made != null && ItemStack.matches(result, made), "Crafter failed " + id);
                } finally {
                    MachineRuns.ticking(null);
                }
            }
            if (net.neoforged.fml.ModList.get().isLoaded("ae2") && net.neoforged.fml.ModList.get().isLoaded("oritech"))
                h.assertTrue(square, "No complete 6×6 assembly exercised in the pack");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", timeoutTicks = 400)
    public static void expandedOrdersKeepEveryPart(GameTestHelper h) {
        com.cybersicilian.exile_core.compat.create.AssemblyOrderChecks.run(h);
    }

    /** Feed every row right, then down. Covered crafters keep the empty spaces between parts. */
    private static GroupedItems group(GridShapedRecipe hand, boolean mirror) {
        GroupedItems rows = null;
        int width = hand.getWidth();
        for (int y = 0; y < hand.getHeight(); y++) {
            GroupedItems row = null;
            for (int x = 0; x < width; x++) {
                var slot = hand.getIngredients().get(y * width + (mirror ? width - 1 - x : x));
                var next = new GroupedItems(slot.isEmpty() ? ItemStack.EMPTY : slot.getItems()[0].copy());
                if (row != null) row.mergeOnto(next, Pointing.RIGHT);
                row = next;
            }
            if (rows != null) rows.mergeOnto(row, Pointing.DOWN);
            rows = row;
        }
        rows.calcStats();
        return rows;
    }
}
