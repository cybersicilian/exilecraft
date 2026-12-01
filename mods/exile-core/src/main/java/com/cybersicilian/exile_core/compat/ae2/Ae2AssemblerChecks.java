package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.core.definitions.AEBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;

/**
 * The body of {@link Ae2BeamGameTest#assemblerStopsOnASignal}; only loaded when AE2 is. A powered assembler with a
 * planks pattern and a log in its grid makes nothing while a redstone block sits on it, and crafts once it is taken
 * away (#1355, {@code AssemblerStopSignalMixin}).
 */
final class Ae2AssemblerChecks {
    /** The assembler's inventory: grid slots 0-8, the result in 9, then the pattern slot. */
    private static final int RESULT_SLOT = 9;
    private static final int PATTERN_SLOT = 10;

    private Ae2AssemblerChecks() {}

    @SuppressWarnings("unchecked")
    static void assemblerStopsOnASignal(GameTestHelper helper) {
        BlockPos cell = new BlockPos(1, 2, 1);
        BlockPos spot = new BlockPos(2, 2, 1);
        BlockPos signal = new BlockPos(2, 3, 1);
        var recipe = helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("oak_planks")).orElse(null);
        if (recipe == null || !(recipe.value() instanceof CraftingRecipe)) {
            helper.fail("No oak planks crafting recipe to encode");
            return;
        }
        ItemStack[] grid = new ItemStack[9];
        java.util.Arrays.fill(grid, ItemStack.EMPTY);
        grid[0] = new ItemStack(Items.OAK_LOG);
        ItemStack pattern = PatternDetailsHelper.encodeCraftingPattern((RecipeHolder<CraftingRecipe>) recipe, grid,
                new ItemStack(Items.OAK_PLANKS, 4), false, false);
        helper.setBlock(cell, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(spot, AEBlocks.MOLECULAR_ASSEMBLER.block());
        helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
        if (!(helper.getBlockEntity(spot) instanceof MolecularAssemblerBlockEntity assembler)) {
            helper.fail("No molecular assembler");
            return;
        }
        var inv = assembler.getInternalInventory();
        inv.insertItem(PATTERN_SLOT, pattern, false);
        inv.insertItem(0, new ItemStack(Items.OAK_LOG), false);
        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(inv.getStackInSlot(RESULT_SLOT).isEmpty(), "A signalled assembler crafted");
                    helper.assertTrue(inv.getStackInSlot(0).is(Items.OAK_LOG), "A signalled assembler used its log");
                    helper.setBlock(signal, Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(inv.getStackInSlot(RESULT_SLOT).is(Items.OAK_PLANKS),
                        "The assembler never crafted once the signal dropped"))
                .thenSucceed();
    }
}
