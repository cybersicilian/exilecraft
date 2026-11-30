package com.cybersicilian.exile_core.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** What every workshop table does with a recipe's ingredients: find them across its sources, take them, show them. */
public final class WorkshopCraft {
    private WorkshopCraft() {}

    /**
     * Takes a recipe's ingredients from the sources, in order; with {@code simulate}, only checks they are all there,
     * counting each slot once across ingredients. Containers left behind (a water bucket's bucket) go to
     * {@code remainders}; what was taken goes to {@code taken}.
     */
    public static boolean take(WorkshopRecipes.Recipe r, List<IItemHandler> sources, boolean simulate,
                               Consumer<ItemStack> remainders, Consumer<ItemStack> taken) {
        List<int[]> used = new ArrayList<>();   // {source, slot, count} already promised to an earlier ingredient
        for (WorkshopRecipes.Ingredient ing : r.ingredients()) {
            int need = ing.count();
            for (int h = 0; h < sources.size() && need > 0; h++) {
                IItemHandler handler = sources.get(h);
                for (int slot = 0; slot < handler.getSlots() && need > 0; slot++) {
                    ItemStack s = handler.getStackInSlot(slot);
                    if (s.isEmpty() || !ing.test().test(s)) continue;
                    int promised = 0;
                    for (int[] u : used) if (u[0] == h && u[1] == slot) promised += u[2];
                    int n = Math.min(need, s.getCount() - promised);
                    if (n <= 0) continue;
                    if (simulate) used.add(new int[] {h, slot, n});
                    else {
                        ItemStack got = handler.extractItem(slot, n, false);
                        taken.accept(got);
                        if (got.hasCraftingRemainingItem()) {
                            ItemStack rem = got.getCraftingRemainingItem();
                            for (int k = 0; k < got.getCount(); k++) remainders.accept(rem.copy());
                        }
                    }
                    need -= n;
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    /** How many of the recipe's ingredients the sources can't fill, each checked after the ones before it. */
    public static int missing(WorkshopRecipes.Recipe r, List<IItemHandler> sources) {
        int short_ = 0;
        List<WorkshopRecipes.Ingredient> done = new ArrayList<>();
        for (WorkshopRecipes.Ingredient ing : r.ingredients()) {
            done.add(ing);
            WorkshopRecipes.Recipe upTo = new WorkshopRecipes.Recipe(r.domain(), r.id(), r.output(), r.count(), List.of(),
                    List.copyOf(done), r.needs(), r.ring(), r.seconds(), r.calories(), r.xp(), r.skills(), r.firstXp(),
                    r.smoke(), r.perks());
            if (!has(upTo, sources)) {
                short_++;
                done.remove(done.size() - 1);
            }
        }
        return short_;
    }

    /** Whether every ingredient is there. */
    public static boolean has(WorkshopRecipes.Recipe r, List<IItemHandler> sources) {
        return take(r, sources, true, rem -> {}, got -> {});
    }

    /** The recipe's ingredients as items, for ghosts. */
    public static List<ItemStack> icons(WorkshopRecipes.Recipe r) {
        List<ItemStack> out = new ArrayList<>();
        for (WorkshopRecipes.Ingredient ing : r.ingredients()) {
            ItemStack s = ing.icon().get();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }
}
