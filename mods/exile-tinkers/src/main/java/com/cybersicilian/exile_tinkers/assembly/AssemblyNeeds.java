package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunPlans;
import com.cybersicilian.exile_tinkers.jewel.Jewelry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.tinkerstation.building.ToolBuildingRecipe;

/** Read incomplete layouts with the same ordered predicates as ToolPlans.match. Never change a laid stack. */
final class AssemblyNeeds {
    private AssemblyNeeds() {}

    static void show(ServerPlayer player, BlockPos pos, List<ItemStack> laid) {
        ItemStack next = next(player.serverLevel(), laid);
        if (next.isEmpty()) Cue.no(player, pos, Why.MISSING);
        else Cue.want(player, pos, next);
    }

    /** An ambiguous tool is stock only when it fills an open fitting on a compatible layout. */
    static boolean fitting(Level level, List<ItemStack> laid, ItemStack held) {
        if (laid.isEmpty()) return false;
        return visit(level, laid, gap -> gap.accepts(held));
    }

    /** Show one useful next step. Prefer the shortest completion, then the earliest act and stable recipe id. */
    static ItemStack next(Level level, List<ItemStack> laid) {
        if (laid.isEmpty()) return ItemStack.EMPTY;
        List<Gap> options = new ArrayList<>();
        visit(level, laid, gap -> { options.add(gap); return false; });
        return options.stream().sorted(Comparator.comparingInt(Gap::remaining)
                .thenComparingInt(Gap::act).thenComparing(Gap::id))
                .map(Gap::example).filter(s -> !s.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
    }

    private record Gap(int remaining, int act, String id, ItemStack part, List<Ingredient> fittings) {
        boolean accepts(ItemStack held) {
            return fittings.stream().anyMatch(f -> f.test(held));
        }

        ItemStack example() {
            if (!part.isEmpty()) return part;
            for (Ingredient fitting : fittings) {
                for (ItemStack option : fitting.getItems()) {
                    if (!option.isEmpty() && fitting.test(option)) return option;
                }
            }
            return ItemStack.EMPTY;
        }
    }

    private static boolean visit(Level level, List<ItemStack> laid, Predicate<Gap> visit) {
        var gunParts = GunBuild.parts();
        if (laid.stream().anyMatch(s -> gunParts.contains(s.getItem()))) {
            for (var spec : GunPlans.INSTANCE.specs()) {
                var missing = missing(GunPlans.inputs(spec), laid);
                if (missing.isEmpty()) continue;
                int first = missing.getFirst();
                ItemStack part = first < gunParts.size() ? new ItemStack(gunParts.get(first)) : ItemStack.EMPTY;
                if (visit.test(gap(missing, gunParts.size(), spec.fittings(), spec.act(), spec.id().toString(), part))) return true;
            }
            return false;
        }
        if (laid.stream().anyMatch(s -> s.has(Jewelry.SET_GEM.get()))) return false;
        for (var holder : level.getRecipeManager().getAllRecipesFor(TinkerRecipeTypes.TINKER_STATION.get())) {
            if (!(holder.value() instanceof ToolBuildingRecipe recipe) || !ToolPlans.offStation(recipe)) continue;
            var missing = missing(ToolPlans.partsOf(recipe), laid);
            if (missing.isEmpty()) continue;
            var parts = recipe.getToolParts();
            int first = missing.getFirst();
            ItemStack part = first < parts.size() ? new ItemStack(parts.get(first).asItem()) : ItemStack.EMPTY;
            if (visit.test(gap(missing, parts.size(), recipe.getExtraRequirements(), 0, holder.id().toString(), part))) return true;
        }
        return false;
    }

    private static Gap gap(List<Integer> missing, int parts, List<Ingredient> extras, int act, String id, ItemStack part) {
        List<Ingredient> fittings = new ArrayList<>();
        for (int index : missing) if (index >= parts) fittings.add(extras.get(index - parts));
        return new Gap(missing.size(), act, id, part, fittings);
    }

    /** Empty means complete or incompatible. One laid stack satisfies only one slot, even for repeated inputs. */
    static <T> List<Integer> missing(List<Predicate<T>> wanted, List<T> laid) {
        if (laid.size() >= wanted.size()) return List.of();
        List<T> left = new ArrayList<>(laid);
        List<Integer> open = new ArrayList<>();
        for (int i = 0; i < wanted.size(); i++) {
            int j = 0;
            while (j < left.size() && !wanted.get(i).test(left.get(j))) j++;
            if (j == left.size()) open.add(i);
            else left.remove(j);
        }
        return left.isEmpty() ? open : List.of();
    }
}
