package com.cybersicilian.exile_core.compat.emi;

import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.inventory.HandGrid;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.StandardRecipeHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

/**
 * EMI's "+" for your own 3x3 grid, in whichever menu hosts it ({@link HandGrid.Host}): a page your own grid can make
 * ({@link StationPages.OwnGrid}) fills the cells it names, and only while they lie inside your ring, so EMI never
 * offers what the grid would refuse. What it draws from is the menu's carried slots ({@code inputs}).
 */
final class OwnGridHandler<T extends AbstractContainerMenu & HandGrid.Host> implements StandardRecipeHandler<T> {
    private final Function<T, List<Slot>> inputs;

    OwnGridHandler(Function<T, List<Slot>> inputs) { this.inputs = inputs; }

    @Override
    public List<Slot> getInputSources(T menu) { return inputs.apply(menu); }

    @Override
    public List<Slot> getCraftingSlots(T menu) { return menu.handCells(); }

    @Override
    public List<Slot> getCraftingSlots(EmiRecipe recipe, T menu) {
        if (!(recipe instanceof StationPages.OwnGrid page)) return List.of();
        List<Slot> cells = menu.handCells(), out = new ArrayList<>();
        for (int i : page.ownCells()) out.add(cells.get(i));
        return out;
    }

    @Override
    public Slot getOutputSlot(T menu) { return menu.handResult(); }

    @Override
    public boolean supportsRecipe(EmiRecipe recipe) { return recipe instanceof StationPages.OwnGrid; }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<T> context) {
        return fits(recipe, context.getScreenHandler().handGrid().ringNow()) && StandardRecipeHandler.super.canCraft(recipe, context);
    }

    /** Whether every cell the page fills lies inside ring {@code ring}. */
    static boolean fits(EmiRecipe recipe, int ring) {
        if (!(recipe instanceof StationPages.OwnGrid page)) return false;
        for (int i : page.ownCells()) if (CraftGrid.ringOf(i / HandGrid.SIZE, i % HandGrid.SIZE) > ring) return false;
        return true;
    }
}
