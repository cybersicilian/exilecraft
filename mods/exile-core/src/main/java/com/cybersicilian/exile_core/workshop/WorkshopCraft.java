package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.WorkCrates;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
        for (boolean s : shortOnes(r, sources)) if (s) short_++;
        return short_;
    }

    /** Which of the recipe's ingredients the sources can't fill, each checked after the ones before it. */
    public static boolean[] shortOnes(WorkshopRecipes.Recipe r, List<IItemHandler> sources) {
        boolean[] out = new boolean[r.ingredients().size()];
        List<WorkshopRecipes.Ingredient> done = new ArrayList<>();
        for (int k = 0; k < out.length; k++) {
            done.add(r.ingredients().get(k));
            WorkshopRecipes.Recipe upTo = new WorkshopRecipes.Recipe(r.domain(), r.id(), r.output(), r.count(), List.of(),
                    List.copyOf(done), r.needs(), r.ring(), r.seconds(), r.calories(), r.xp(), r.skills(), r.firstXp(),
                    r.smoke(), r.perks());
            if (!has(upTo, sources)) {
                out[k] = true;
                done.remove(done.size() - 1);
            }
        }
        return out;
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

    // ---- A townsperson at a table (#1160, #1233): what every table worked as a station shares ---------------------

    /** What an <i>out</i> crate touching {@code table} orders: the first of {@code makeable} that makes its lid sample. */
    public static Optional<WorkshopRecipes.Recipe> ordered(ServerLevel level, BlockPos table, List<WorkshopRecipes.Recipe> makeable) {
        ItemStack want = WorkCrates.order(level, table);
        if (want.isEmpty()) return Optional.empty();
        for (WorkshopRecipes.Recipe r : makeable) if (r.output() == want.getItem()) return Optional.of(r);
        return Optional.empty();
    }

    /** The step of an order short of ingredients: they come from the <i>in</i> crates, ghosted for the worker's cue. */
    public static Step.Load fetch(WorkshopRecipes.Recipe r) {
        return Step.Load.of("ingredients", s -> r.ingredients().stream().anyMatch(i -> i.test().test(s)),
                icons(r).toArray(ItemStack[]::new));
    }
}
