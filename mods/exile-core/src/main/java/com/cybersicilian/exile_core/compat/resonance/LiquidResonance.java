package com.cybersicilian.exile_core.compat.resonance;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Liquid Resonance, the one magic fluid in the world (docs/progression/magic-roots.md, Hold). It is Create:
 * Enchantment Industry's experience fluid under the pack's name (decisions R7 and R10), so every fluid in
 * {@code #c:experience} counts as it on the way in; what comes out is always CEI's.
 */
public final class LiquidResonance {
    public static final String MOD = "create_enchantment_industry";
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MOD, "experience");

    private LiquidResonance() {}

    /** CEI's fluid, or {@link Fluids#EMPTY} when CEI is missing. */
    public static Fluid fluid() {
        return BuiltInRegistries.FLUID.getOptional(ID).orElse(Fluids.EMPTY);
    }

    public static FluidStack stack(int mb) {
        Fluid fluid = fluid();
        return mb <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, mb);
    }

    public static boolean is(FluidStack stack) {
        if (stack.isEmpty()) return false;
        return stack.is(Tags.Fluids.EXPERIENCE) || (stack.getFluid() == fluid() && stack.getFluid() != Fluids.EMPTY);
    }
}
