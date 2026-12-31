package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.mixin.compat.ae2.CraftingPatternAccess;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The learned-pattern gate (#2575) for AE2-family crafters: AE2's molecular assembler
 * ({@code AssemblerPatternMixin}) and ExtendedAE's Assembler Matrix crafter ({@code MatrixPatternMixin}, #2595). Only
 * ordinary and expanded crafting patterns require the original hand recipe;
 * smithing and stonecutting patterns pass. Only loaded when AE2 is.
 */
public final class Ae2Patterns {
    private Ae2Patterns() {}

    public static boolean mayPush(BlockEntity machine, IPatternDetails details, KeyCounter[] inputs) {
        return (!(details instanceof AssemblyPattern assembly) || assembly.accepts(inputs)) && mayRun(machine, details);
    }

    /** Whether {@code machine} may run {@code details}: its owner knows the pattern ({@link MachineRuns#mayRun}). */
    public static boolean mayRun(BlockEntity machine, IPatternDetails details) {
        if (details instanceof AssemblyPattern assembly)
            return machine.getLevel() != null && assembly.current(machine.getLevel()) && MachineRuns.mayRun(machine, assembly.holder());
        if (!(details instanceof CraftingPatternAccess crafting)) return true;
        RecipeHolder<?> holder = crafting.exile$recipeHolder();
        return holder == null || MachineRuns.mayRun(machine, holder);
    }
}
