package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.work.CutPlan;
import com.cybersicilian.exile.rules.work.Lumber;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.Tags;

/**
 * What the lumber mill cuts one log into (#2332): the log's plank-worth at {@link Lumber#LUMBER_MILL}'s yield (from its
 * own planks recipe, {@link Sawing#handPlanks}), shared by the {@link CutPlan} among planks, slabs and sticks, plus
 * sawdust. A slab or stick share is converted by the pack's own grid recipes for that plank (three planks in a row to
 * slabs, two stacked to sticks), at that recipe's rate a plank, so a wood with no slab recipe keeps that share as planks, never loses it.
 */
public final class Milling {
    private Milling() {}

    /** Everything one {@code log} gives on {@code plan}; empty when it doesn't saw. */
    public static List<ItemStack> cut(ServerLevel level, ItemStack log, CutPlan plan) {
        ItemStack planks = Sawing.planks(level, log, Lumber.LUMBER_MILL);
        if (planks.isEmpty()) return List.of();
        ItemStack plank = planks.copyWithCount(1);
        int[] share = plan.split(planks.getCount());
        int keep = share[CutPlan.Product.PLANKS.ordinal()];
        List<ItemStack> out = new ArrayList<>();
        keep += convert(level, plank, share[CutPlan.Product.SLABS.ordinal()], 3, 1, ItemTags.WOODEN_SLABS, out);
        keep += convert(level, plank, share[CutPlan.Product.STICKS.ordinal()], 1, 2, Tags.Items.RODS_WOODEN, out);
        if (keep > 0) out.add(0, plank.copyWithCount(keep));
        ItemStack dust = Sawing.sawdust(Lumber.LUMBER_MILL.byproducts());
        if (!dust.isEmpty()) out.add(dust);
        return Collections.unmodifiableList(out);
    }

    /**
     * Turns {@code share} planks into the product of a {@code w}x{@code h} grid of planks tagged {@code tag}, at that
     * recipe's rate a plank (the mill cuts each board to size, so a single plank's share converts too), adding it to
     * {@code out}; returns the planks left over: none, or all of them when there is no such recipe.
     */
    private static int convert(ServerLevel level, ItemStack plank, int share, int w, int h,
                               net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag, List<ItemStack> out) {
        if (share <= 0) return 0;
        int per = w * h;
        List<ItemStack> grid = new ArrayList<>(per);
        for (int i = 0; i < per; i++) grid.add(plank.copyWithCount(1));
        CraftingInput in = CraftingInput.of(w, h, grid);
        ItemStack made = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, in, level).stream()
                .map(r -> r.value().assemble(in, level.registryAccess()))
                .filter(s -> s.is(tag))
                .findFirst().orElse(ItemStack.EMPTY);
        int count = made.isEmpty() ? 0 : share * made.getCount() / per;   // the recipe's rate a plank: 2 slabs, 2 sticks
        if (count <= 0) return share;
        out.add(made.copyWithCount(count));
        return 0;
    }
}
