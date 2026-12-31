package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.recipes.Patterns;
import com.cybersicilian.exile_core.storage.StorageConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;

import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * The body of {@link Ae2BeamGameTest#assemblerStopsOnASignal} (#1355, {@code AssemblerStopSignalMixin}); only loaded
 * when AE2 is. A creative cell powers the assembler, a planks pattern is pushed to it the way a grid would, and a
 * dropper to its east takes what it makes. A redstone block set on it mid-craft stands in for any wiring signal: the
 * progress freezes and nothing reaches the dropper until the block is taken away, then the planks arrive. Also the body
 * of {@link Ae2BeamGameTest#assemblerNeedsItsOwnersPattern} (#2575, {@code AssemblerPatternMixin}) and
 * {@link Ae2BeamGameTest#assemblerMatrixNeedsItsOwnersPattern} (#2595, {@code MatrixPatternMixin}).
 */
final class Ae2AssemblerChecks {
    private static final BlockPos CELL = new BlockPos(1, 2, 1);
    private static final BlockPos ASSEMBLER = new BlockPos(2, 2, 1);
    private static final BlockPos OUTPUT = new BlockPos(3, 2, 1);
    private static final BlockPos SIGNAL = ASSEMBLER.above();
    private static final ResourceLocation PLANKS = ResourceLocation.withDefaultNamespace("oak_planks");

    private Ae2AssemblerChecks() {}

    /** An encoded crafting pattern for oak planks from one log, or null without the recipe. */
    @Nullable
    @SuppressWarnings("unchecked")
    private static IPatternDetails planksPattern(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().byKey(PLANKS).orElse(null);
        if (recipe == null || !(recipe.value() instanceof CraftingRecipe)) return null;
        var inputs = new ItemStack[9];
        Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_LOG);
        var pattern = PatternDetailsHelper.encodeCraftingPattern((RecipeHolder<CraftingRecipe>) recipe, inputs,
                new ItemStack(Items.OAK_PLANKS, 4), false, false);
        return PatternDetailsHelper.decodePattern(pattern, level);
    }

    /** The one log a planks job carries, as a grid hands it over. */
    private static KeyCounter[] oneLog() {
        var held = new KeyCounter();
        held.add(AEItemKey.of(Items.OAK_LOG), 1);
        return new KeyCounter[] {held};
    }

    private static boolean pushPlanks(GameTestHelper helper, MolecularAssemblerBlockEntity assembler) {
        IPatternDetails details = planksPattern(helper);
        return details != null && assembler.pushPattern(details, oneLog(), Direction.EAST);
    }

    private static void placeOutput(GameTestHelper helper) {
        // A dropper can receive building blocks without pulling from the assembler.
        ItemStack planks = new ItemStack(Items.OAK_PLANKS, 4);
        if (StorageConfig.itemsOnly()) {
            helper.setBlock(OUTPUT, Blocks.CHEST);
            ChestBlockEntity chest = helper.getBlockEntity(OUTPUT);
            helper.assertFalse(chest.canPlaceItem(0, planks), "An items-only chest accepted planks");
        }
        helper.setBlock(OUTPUT, Blocks.DROPPER);
        DropperBlockEntity output = helper.getBlockEntity(OUTPUT);
        helper.assertTrue(output.isEmpty() && output.canPlaceItem(0, planks), "The dropper cannot receive planks");
    }

    private static int planks(GameTestHelper helper) {
        DropperBlockEntity output = helper.getBlockEntity(OUTPUT);
        return output.countItem(Items.OAK_PLANKS);
    }

    static void assemblerStopsOnASignal(GameTestHelper helper) {
        placeOutput(helper);
        helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(ASSEMBLER, AEBlocks.MOLECULAR_ASSEMBLER.block());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ASSEMBLER);
        // an owner who knows the planks pattern, or the assembler refuses it (#2575)
        UUID owner = UUID.randomUUID();
        assembler.setData(CompatAttachments.MACHINE_OWNER, owner);
        Patterns.learn(helper.getLevel().getServer(), owner, PLANKS);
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
                .thenWaitUntil(() -> helper.assertTrue(planks(helper) == 4, "The assembler did not deliver four planks after the signal cleared"))
                .thenSucceed();
    }

    /**
     * Learned patterns (#2575): an owned assembler refuses a pushed planks pattern its owner has never made by hand (the
     * provider keeps the logs), and takes it once the owner knows it.
     */
    static void assemblerNeedsItsOwnersPattern(GameTestHelper helper) {
        if (Patterns.rule(PLANKS).crafts() <= 0) { helper.fail("the pattern rules ask no hand crafts of " + PLANKS); return; }
        placeOutput(helper);
        helper.setBlock(CELL, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(ASSEMBLER, AEBlocks.MOLECULAR_ASSEMBLER.block());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ASSEMBLER);
        UUID owner = UUID.randomUUID();
        assembler.setData(CompatAttachments.MACHINE_OWNER, owner);
        helper.startSequence()
                .thenIdle(20) // the grid boots
                .thenExecute(() -> {
                    helper.assertFalse(pushPlanks(helper, assembler), "The assembler took a pattern its owner never learned");
                    Patterns.learn(helper.getLevel().getServer(), owner, PLANKS);
                    helper.assertTrue(pushPlanks(helper, assembler), "The assembler refused a pattern its owner knows");
                })
                .thenWaitUntil(() -> helper.assertTrue(planks(helper) == 4, "The learned pattern did not deliver four planks"))
                .thenSucceed();
    }

    private static final ResourceLocation MATRIX_CRAFTER = ResourceLocation.fromNamespaceAndPath("extendedae", "assembler_matrix_crafter");

    /**
     * Learned patterns in ExtendedAE's Assembler Matrix (#2595): an owned crafter refuses a planks job its owner never
     * made by hand, and the gate lets it through once the owner knows it. A lone crafter, not a formed matrix: its
     * {@code pushJob} is the matrix's one door for jobs, and a crafter with no cluster can only be asked to refuse
     * (taking a job, it would report to the cluster it lacks), so the learned side is asked of the gate itself.
     * ExtendedAE is named by id and its method by reflection, so Core needs no ExtendedAE on its classpath.
     */
    static void assemblerMatrixNeedsItsOwnersPattern(GameTestHelper helper) {
        var block = BuiltInRegistries.BLOCK.getOptional(MATRIX_CRAFTER).orElse(null);
        if (block == null) { helper.succeed(); return; } // ExtendedAE is not in this run
        if (Patterns.rule(PLANKS).crafts() <= 0) { helper.fail("the pattern rules ask no hand crafts of " + PLANKS); return; }
        IPatternDetails details = planksPattern(helper);
        if (details == null) { helper.fail("no planks pattern"); return; }
        helper.setBlock(ASSEMBLER, block);
        BlockEntity crafter = helper.getBlockEntity(ASSEMBLER);
        UUID owner = UUID.randomUUID();
        crafter.setData(CompatAttachments.MACHINE_OWNER, owner);
        try {
            Object took = crafter.getClass().getMethod("pushJob", IPatternDetails.class, KeyCounter[].class)
                    .invoke(crafter, details, oneLog());
            helper.assertFalse(Boolean.TRUE.equals(took), "The matrix crafter took a pattern its owner never learned");
        } catch (NoSuchMethodException | IllegalAccessException e) {
            helper.fail("ExtendedAE's crafter has no pushJob to gate: " + e);
            return;
        } catch (InvocationTargetException e) {
            helper.fail("The matrix crafter went past the gate to its threads: " + e.getCause());
            return;
        }
        Patterns.learn(helper.getLevel().getServer(), owner, PLANKS);
        helper.assertTrue(Ae2Patterns.mayRun(crafter, details), "The gate refused a pattern the crafter's owner knows");
        helper.succeed();
    }
}
