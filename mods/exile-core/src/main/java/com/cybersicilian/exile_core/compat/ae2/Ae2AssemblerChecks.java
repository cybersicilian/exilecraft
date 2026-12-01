package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.core.definitions.AEBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.Arrays;

/**
 * The body of {@link Ae2BeamGameTest#assemblerStopsOnASignal} (#1355, {@code AssemblerStopSignalMixin}); only loaded
 * when AE2 is. A creative cell powers the assembler, a planks pattern is pushed to it the way a grid would, and a
 * chest to its east takes what it makes. A redstone block set on it mid-craft stands in for any wiring signal: the
 * progress freezes and nothing reaches the chest until the block is taken away, then the planks arrive.
 */
final class Ae2AssemblerChecks {
    private static final BlockPos CELL = new BlockPos(1, 2, 1);
    private static final BlockPos ASSEMBLER = new BlockPos(2, 2, 1);
    private static final BlockPos CHEST = new BlockPos(3, 2, 1);
    private static final BlockPos SIGNAL = ASSEMBLER.above();

    private Ae2AssemblerChecks() {}

    @SuppressWarnings("unchecked")
    private static boolean pushPlanks(GameTestHelper helper, MolecularAssemblerBlockEntity assembler) {
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().byKey(ResourceLocation.withDefaultNamespace("oak_planks")).orElse(null);
        if (recipe == null || !(recipe.value() instanceof CraftingRecipe)) return false;
        var inputs = new ItemStack[9];
        Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_LOG);
        var pattern = PatternDetailsHelper.encodeCraftingPattern((RecipeHolder<CraftingRecipe>) recipe, inputs,
                new ItemStack(Items.OAK_PLANKS, 4), false, false);
        var details = PatternDetailsHelper.decodePattern(pattern, level);
        var held = new KeyCounter();
        held.add(AEItemKey.of(Items.OAK_LOG), 1);
        return details != null && assembler.pushPattern(details, new KeyCounter[] {held}, Direction.EAST);
    }

    private static int planks(GameTestHelper helper) {
        ChestBlockEntity chest = helper.getBlockEntity(CHEST);
        return chest.countItem(Items.OAK_PLANKS);
    }

    static void assemblerStopsOnASignal(GameTestHelper helper) {
        helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(ASSEMBLER, AEBlocks.MOLECULAR_ASSEMBLER.block());
        helper.setBlock(CHEST, Blocks.CHEST);
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ASSEMBLER);
        int[] held = new int[1];
        helper.startSequence()
                .thenIdle(20) // the grid boots
                .thenExecute(() -> helper.assertTrue(pushPlanks(helper, assembler), "The assembler refused the pattern"))
                .thenWaitUntil(() -> helper.assertTrue(assembler.getCraftingProgress() > 0, "The craft never started"))
                .thenExecute(() -> helper.setBlock(SIGNAL, Blocks.REDSTONE_BLOCK))
                .thenIdle(1)
                .thenExecute(() -> held[0] = assembler.getCraftingProgress())
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(assembler.getCraftingProgress() == held[0], "A signalled assembler kept crafting");
                    helper.assertTrue(planks(helper) == 0, "A signalled assembler finished its craft");
                    helper.setBlock(SIGNAL, Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(planks(helper) == 4, "The assembler never resumed"))
                .thenSucceed();
    }
}
