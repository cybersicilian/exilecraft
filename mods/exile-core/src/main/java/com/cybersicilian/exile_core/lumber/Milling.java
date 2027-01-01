package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile.rules.work.CutPlan;
import com.cybersicilian.exile.rules.work.Lumber;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.ToolShapelessRecipe;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.Tags;

/**
 * What the lumber mill cuts one log into (#2332, #2682): the log's plank-worth at {@link Lumber#LUMBER_MILL}'s yield (from
 * its own planks recipe, {@link Sawing#handPlanks}), shared by the {@link CutPlan} among planks, slabs, sticks and beams,
 * plus sawdust and the debarker's bark. A slab or stick share is converted by the pack's own grid recipes for that plank
 * (a row or a fitted saw cut for slabs, two stacked for sticks), at the live rate per plank. A wood with no slab recipe
 * keeps that share as planks. A beam is Hearth &amp; Timber's beam of the same wood
 * ({@code hearth_and_timber:<wood>_beam}), {@link CutPlan#BEAM_PLANKS} planks a beam; the grader sends the odd plank
 * down to sticks as an offcut, and a wood with no beam keeps its share as planks. Bark is the pack's bark strip
 * ({@code #exile_core:bark_strips}, Farmer's Delight's tree bark merged into it), none off a stripped log.
 */
public final class Milling {
    public static final TagKey<Item> BARK_STRIPS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bark_strips"));
    /** Hearth &amp; Timber's namespace, whose {@code <wood>_beam} is the mill's beam. */
    static final String BEAMS_FROM = "hearth_and_timber";

    private Milling() {}

    /** Everything one {@code log} gives on {@code plan}; empty when it doesn't saw. */
    public static List<ItemStack> cut(ServerLevel level, ItemStack log, CutPlan plan) {
        ItemStack planks = Sawing.planks(level, log, Lumber.LUMBER_MILL);
        if (planks.isEmpty()) return List.of();
        ItemStack plank = planks.copyWithCount(1);
        int[] share = plan.split(planks.getCount());
        int keep = share[CutPlan.Product.PLANKS.ordinal()];
        List<ItemStack> out = new ArrayList<>();
        int offcuts = 0;
        Optional<Item> beam = beam(plank);
        int beamShare = share[CutPlan.Product.BEAMS.ordinal()];
        if (beam.isPresent()) {
            CutPlan.Grade g = CutPlan.grade(beamShare, CutPlan.BEAM_PLANKS);
            if (g.whole() > 0) out.add(new ItemStack(beam.get(), g.whole()));
            offcuts = g.offcuts();
        } else {
            keep += beamShare;
        }
        keep += convert(level, plank, share[CutPlan.Product.SLABS.ordinal()], 3, 1, ItemTags.WOODEN_SLABS, out);
        keep += convert(level, plank, share[CutPlan.Product.STICKS.ordinal()] + offcuts, 1, 2, Tags.Items.RODS_WOODEN, out);
        if (keep > 0) out.add(0, plank.copyWithCount(keep));
        ItemStack dust = Sawing.sawdust(Lumber.LUMBER_MILL.byproducts());
        if (!dust.isEmpty()) out.add(dust);
        ItemStack bark = bark(log);
        if (!bark.isEmpty()) out.add(bark);
        return Collections.unmodifiableList(out);
    }

    /** Hearth &amp; Timber's beam of {@code plank}'s wood ({@code oak_planks} to {@code hearth_and_timber:oak_beam}), if it has one. */
    static Optional<Item> beam(ItemStack plank) {
        String path = BuiltInRegistries.ITEM.getKey(plank.getItem()).getPath();
        if (!path.endsWith("_planks")) return Optional.empty();
        String wood = path.substring(0, path.length() - "_planks".length());
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(BEAMS_FROM, wood + "_beam"));
    }

    /** The debarker's take off {@code log}: the pack's bark strip, none off a stripped log or with no bark item. */
    static ItemStack bark(ItemStack log) {
        boolean stripped = log.is(Tags.Items.STRIPPED_LOGS) || log.is(Tags.Items.STRIPPED_WOODS);
        int n = CutPlan.bark(stripped);
        if (n <= 0) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getTag(BARK_STRIPS).flatMap(t -> t.stream().findFirst())
                .map(h -> new ItemStack(h.value(), n)).orElse(ItemStack.EMPTY);
    }

    /**
     * Turns {@code share} planks into the product of a {@code w}x{@code h} grid of planks tagged {@code tag}, at that
     * recipe's rate per plank. Keep unused boards when no cut is available or a part would be fractional.
     */
    private static int convert(ServerLevel level, ItemStack plank, int share, int w, int h, TagKey<Item> tag, List<ItemStack> out) {
        if (share <= 0) return 0;
        int per = w * h;
        List<ItemStack> grid = new ArrayList<>(per);
        for (int i = 0; i < per; i++) grid.add(plank.copyWithCount(1));
        CraftingInput in = CraftingInput.of(w, h, grid);
        ItemStack made = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, in, level).stream()
                .map(r -> r.value().assemble(in, level.registryAccess()))
                .filter(s -> s.is(tag))
                .findFirst().orElse(ItemStack.EMPTY);
        // Joinery replaces a row of three with two boards and a reusable saw.
        // The mill supplies the blade. Only the boards count towards yield.
        if (made.isEmpty() && tag.equals(ItemTags.WOODEN_SLABS)) {
            made = sawCut(level, plank);
            per = 2;
        }
        if (made.isEmpty()) return share;
        // Two- and three-board recipes normally give a whole number per board.
        // A custom ratio can still be cut in full groups without discarding offcuts.
        int used = made.getCount() % per == 0 ? share : share - share % per;
        if (used > 0) out.add(made.copyWithCount(used * made.getCount() / per));
        return share - used;
    }

    /** Match this species against the active tool recipe, including pack replacements. */
    private static ItemStack sawCut(ServerLevel level, ItemStack plank) {
        for (var saw : BuiltInRegistries.ITEM.getTagOrEmpty(Sawing.SAWS)) {
            var blade = new ItemStack(saw.value());
            if (!blade.is(ToolShapelessRecipe.TOOLS)) continue;
            var in = CraftingInput.of(3, 1, List.of(plank.copyWithCount(1), plank.copyWithCount(1), blade));
            for (var holder : level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, in, level)) {
                if (!(holder.value() instanceof ToolShapelessRecipe recipe)) continue;
                ItemStack result = recipe.assemble(in, level.registryAccess());
                if (result.is(ItemTags.WOODEN_SLABS)) return result;
            }
        }
        return ItemStack.EMPTY;
    }
}
