package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.crafting.pattern.AECraftingPattern;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.recipes.Patterns;
import java.util.Arrays;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DropperBlockEntity;

/** Exercise the actual AE pattern codec and every available assembly, then push one through a powered block. */
final class AssemblyPatternChecks {
    private AssemblyPatternChecks() {}

    static void run(GameTestHelper h) {
        var level = h.getLevel();
        AssemblyPattern largest = null;
        int area = 0;
        var overflow = new HashMap<String, Integer>();
        for (var holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!(holder.value() instanceof GridShapedRecipe recipe) || recipe.canCraftInDimensions(3, 3)
                    || recipe.isIncomplete()) continue;
            var encoded = AssemblyEncoder.pattern(level, holder, key -> 0);
            // An expanded hand grid may require more stacks than a molecular assembler can hold.
            // Count the actual stock selected at equal rank, including unstackable cells.
            int slots = requiredSlots(recipe);
            if (slots > AECraftingPattern.CRAFTING_GRID_SLOTS) {
                h.assertTrue(encoded.isEmpty(), "Overfull assembly accepted " + holder.id());
                overflow.put(holder.id().toString(), slots);
                System.out.println("M3849-ASSEMBLY-OVERFLOW " + holder.id() + " " + slots);
                continue;
            }
            h.assertFalse(encoded.isEmpty(), "No assembly pattern for " + holder.id() + " (" + slots + " slots)");
            var restored = ItemStack.parse(level.registryAccess(), encoded.save(level.registryAccess())).orElseThrow();
            if (!(PatternDetailsHelper.decodePattern(restored, level) instanceof AssemblyPattern pattern)) {
                h.fail("Lost assembly on reload " + holder.id());
                return;
            }
            var supplied = delivery(pattern);
            h.assertTrue(pattern.accepts(supplied), "Refused complete batch " + holder.id());
            var grid = new ItemStack[9];
            Arrays.fill(grid, ItemStack.EMPTY);
            pattern.fillCraftingGrid(supplied, (slot, stack) -> grid[slot] = stack);
            for (var counter : supplied) {
                counter.removeZeros();
                h.assertTrue(counter.isEmpty(), "Leftover stock for " + holder.id());
            }
            var packed = CraftingInput.of(3, 3, Arrays.asList(grid));
            var result = pattern.assemble(packed, level);
            h.assertTrue(ItemStack.matches(result, recipe.getResultItem(level.registryAccess())), "Wrong batch " + holder.id());
            int paid = Arrays.stream(grid).mapToInt(ItemStack::getCount).sum();
            long required = recipe.getIngredients().stream().filter(part -> !part.isEmpty()).count();
            h.assertTrue(paid == required, "Wrong ingredient count " + holder.id());
            int returns = pattern.getRemainingItems(packed).stream().mapToInt(ItemStack::getCount).sum();
            int expected = Arrays.stream(grid).filter(ItemStack::hasCraftingRemainingItem).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(returns == expected, "Wrong container count " + holder.id());
            grid[0] = grid[0].copyWithCount(grid[0].getCount() - 1);
            h.assertTrue(pattern.assemble(CraftingInput.of(3, 3, Arrays.asList(grid)), level).isEmpty(),
                    "Short batch accepted " + holder.id());
            if (recipe.getWidth() * recipe.getHeight() > area) {
                area = recipe.getWidth() * recipe.getHeight();
                largest = pattern;
            }
        }
        if (Boolean.getBoolean("exile.qa.paid")) {
            h.assertTrue(overflow.getOrDefault("exile_core:cobalt_mounted_fusion_reactor_bay_governor", 0) == 10,
                    "The governor needs ten separate input stacks");
            h.assertTrue(overflow.getOrDefault("exile_core:cobalt_mounted_yard_fusion_reactor", 0) == 11,
                    "The yard reactor needs eleven separate input stacks");
        }
        // The small dev profile can lack suppliers for the late-game metal tags.
        if (net.neoforged.fml.ModList.get().isLoaded("oritech"))
            h.assertTrue(area == 36, "No complete 6×6 recipe in the combined pack");
        if (largest == null) h.succeed();
        else push(h, largest);
    }

    private static int requiredSlots(GridShapedRecipe recipe) {
        var quantities = new HashMap<AEItemKey, Integer>();
        for (var part : recipe.getIngredients()) {
            if (part.isEmpty()) continue;
            var selected = Arrays.stream(part.getItems())
                    .filter(stack -> !stack.isEmpty() && part.test(stack))
                    .findFirst().orElseThrow();
            quantities.merge(AEItemKey.of(selected), 1, Integer::sum);
        }
        int slots = 0;
        for (var entry : quantities.entrySet()) {
            slots += Math.ceilDiv(entry.getValue(), entry.getKey().getMaxStackSize());
        }
        return slots;
    }

    private static KeyCounter[] delivery(AssemblyPattern pattern) {
        var inputs = pattern.getInputs();
        var table = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            var stack = inputs[i].getPossibleInputs()[0];
            table[i] = new KeyCounter();
            table[i].add(stack.what(), stack.amount() * inputs[i].getMultiplier());
        }
        return table;
    }

    private static void push(GameTestHelper h, AssemblyPattern pattern) {
        var pos = new BlockPos(2, 2, 1);
        h.setBlock(pos.west(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        h.setBlock(pos.east(), Blocks.DROPPER);
        h.setBlock(pos, AEBlocks.MOLECULAR_ASSEMBLER.block());
        MolecularAssemblerBlockEntity assembler = h.getBlockEntity(pos);
        DropperBlockEntity out = h.getBlockEntity(pos.east());
        UUID owner = UUID.randomUUID();
        assembler.setData(CompatAttachments.MACHINE_OWNER, owner);
        var id = pattern.holder().id();
        var expected = pattern.holder().value().getResultItem(h.getLevel().registryAccess());
        h.startSequence().thenIdle(20).thenExecute(() -> {
            var stock = delivery(pattern);
            if (!Patterns.knows(h.getLevel().getServer(), owner, id)) {
                h.assertFalse(assembler.pushPattern(pattern, stock, Direction.EAST), "Unlearned assembly");
                h.assertTrue(pattern.accepts(stock), "Refusal drained inputs");
                Patterns.learn(h.getLevel().getServer(), owner, id);
            }
            var shortJob = delivery(pattern);
            int last = shortJob.length - 1;
            var input = pattern.getInputs()[last].getPossibleInputs()[0].what();
            shortJob[last].remove(input, 1);
            h.assertFalse(assembler.pushPattern(pattern, shortJob, Direction.EAST), "Incomplete delivery");
            shortJob[last].add(input, 1);
            h.assertTrue(pattern.accepts(shortJob), "Short delivery drained other inputs");
            shortJob[last].add(input, 1);
            h.assertFalse(assembler.pushPattern(pattern, shortJob, Direction.EAST), "Extra item accepted");
            shortJob[last].remove(input, 1);
            h.assertTrue(pattern.accepts(shortJob), "Oversized delivery drained inputs");
            h.assertTrue(assembler.pushPattern(pattern, stock, Direction.EAST), "Learned assembly refused");
        }).thenWaitUntil(() -> h.assertTrue(out.countItem(expected.getItem()) == expected.getCount(),
                "Missing assembly output " + id)).thenSucceed();
    }
}
