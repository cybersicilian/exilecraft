package com.cybersicilian.exile_core.compat.create;

import com.cybersicilian.exile_core.crafting.AssemblyStock;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.crafting.RecipeManager;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/** A Create crafting order is a row-major list, including empty positions. It carries no width or recipe ID. */
public final class AssemblyOrders {
    private AssemblyOrders() {}

    public static List<BigItemStack> arrange(CraftingRecipe recipe, List<BigItemStack> inputs, boolean respectAmounts) {
        var ingredients = recipe.getIngredients();
        var parts = ingredients.stream().filter(i -> !i.isEmpty()).toList();
        int[] slots = AssemblyStock.assign(parts, inputs, b -> respectAmounts ? b.count : parts.size(),
                (part, b) -> !b.stack.isEmpty() && part.test(b.stack));
        if (slots.length == 0) return List.of();
        var order = new ArrayList<BigItemStack>(ingredients.size());
        int next = 0;
        for (var part : ingredients) {
            var stack = part.isEmpty() ? ItemStack.EMPTY : inputs.get(slots[next++]).stack.copyWithCount(1);
            order.add(new BigItemStack(stack, 1));
        }
        return order;
    }

    /** Preserve the full order as metadata, but pack repeated units together. Unused stock stays with Create. */
    public static List<BigItemStack> repack(InventorySummary stock, PackageOrderWithCrafts order, RandomSource random) {
        var packages = new ArrayList<BigItemStack>();
        for (var craft : order.orderedCrafts()) {
            var cells = craft.pattern().stacks();
            if (cells.size() > GridShapedRecipe.MAX * GridShapedRecipe.MAX) continue;
            var contents = new ItemStackHandler(PackageItem.SLOTS);
            var bill = new InventorySummary();
            boolean fits = true;
            for (var cell : cells) {
                if (cell.stack.isEmpty()) continue;
                var unit = cell.stack.copyWithCount(1);
                if (cell.count != 1 || !ItemHandlerHelper.insertItemStacked(contents, unit, false).isEmpty()) {
                    fits = false;
                    break;
                }
                bill.add(cell.stack, 1);
            }
            var totals = bill.getStacks();
            if (!fits || totals.isEmpty()) continue;
            int batches = craft.count();
            for (var part : totals) batches = Math.min(batches, stock.getCountOf(part.stack) / part.count);
            if (batches <= 0) continue;
            ItemStack box = PackageItem.containing(contents);
            PackageItem.setOrder(box, random.nextInt(), 0, true, 0, true, PackageOrderWithCrafts.singleRecipe(cells));
            for (var part : totals) stock.add(part.stack, -batches * part.count);
            packages.add(new BigItemStack(box, batches));
        }
        return packages;
    }

    private static RecipeManager indexed;
    private static final Map<Integer, List<RecipeHolder<CraftingRecipe>>> BY_AREA = new HashMap<>();

    /** Server thread only. A data reload replaces the recipe manager. */
    private static List<RecipeHolder<CraftingRecipe>> candidates(ServerLevel level, int area) {
        if (indexed != level.getRecipeManager()) {
            indexed = level.getRecipeManager();
            BY_AREA.clear();
            for (var hand : indexed.getAllRecipesFor(RecipeType.CRAFTING)) {
                if (GridShapedRecipe.expanded(hand.value()))
                    BY_AREA.computeIfAbsent(hand.value().getIngredients().size(), k -> new ArrayList<>()).add(hand);
            }
        }
        return BY_AREA.getOrDefault(area, List.of());
    }

    public record Batch(RecipeHolder<CraftingRecipe> hand, ItemStack output, List<ItemStack> returns) {}

    /** Only a sealed, exact single batch may drive a machine. The label alone never supplies ingredients. */
    @Nullable
    public static Batch unpack(ServerLevel level, ItemStack box) {
        if (!PackageItem.isPackage(box) || box.getCount() != 1) return null;
        var context = PackageItem.getOrderContext(box);
        if (!PackageOrderWithCrafts.hasCraftingInformation(context) || context.orderedCrafts().getFirst().count() != 1)
            return null;
        var cells = context.getCraftingInformation();
        if (cells.isEmpty() || cells.size() > GridShapedRecipe.MAX * GridShapedRecipe.MAX) return null;
        var stock = PackageItem.getContents(box);
        var supplied = new ArrayList<ItemStack>();
        for (int i = 0; i < stock.getSlots(); i++) supplied.add(stock.getStackInSlot(i).copy());
        var grid = new ArrayList<ItemStack>(cells.size());
        for (var cell : cells) {
            if (cell.stack.isEmpty()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            if (cell.count != 1) return null;
            var unit = supplied.stream().filter(s -> !s.isEmpty() && ItemStack.isSameItemSameComponents(s, cell.stack))
                    .findFirst().orElse(null);
            if (unit == null) return null;
            grid.add(unit.split(1));
        }
        if (supplied.stream().anyMatch(s -> !s.isEmpty())) return null;

        Batch match = null;
        for (var hand : candidates(level, grid.size())) {
            var recipe = (GridShapedRecipe) hand.value();
            var input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), grid);
            if (!recipe.matches(input, level)) continue;
            if (match != null) return null;
            var result = recipe.assemble(input, level.registryAccess());
            if (result.isEmpty()) return null;
            match = new Batch(hand, result, recipe.getRemainingItems(input));
        }
        return match;
    }
}
