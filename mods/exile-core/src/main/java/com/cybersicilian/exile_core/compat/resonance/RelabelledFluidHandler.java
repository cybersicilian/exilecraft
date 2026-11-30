package com.cybersicilian.exile_core.compat.resonance;

import java.util.function.Supplier;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * The Liquid Resonance face for a vessel that already pipes its own fluid at 1 mB = 1 R, such as Neo Vitae's altar
 * and its Essentia Vitae (#384). The vessel's own handler does all the work (its tanks, rates and limits); this only
 * renames the fluid: Liquid Resonance in becomes the vessel's fluid, and what a pipe drains comes out as Liquid
 * Resonance. The vessel's own fluid still goes in, and still comes out when asked for by name.
 */
public record RelabelledFluidHandler(IFluidHandler own, Supplier<? extends Fluid> ownFluid) implements IFluidHandler {

    private boolean isOwn(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == ownFluid.get();
    }

    private FluidStack asOwn(int mb) {
        return mb <= 0 ? FluidStack.EMPTY : new FluidStack(ownFluid.get(), mb);
    }

    /** The vessel's fluid, shown as Liquid Resonance; anything else as it is. */
    private static FluidStack asResonance(FluidStack stack, boolean relabel) {
        return relabel ? LiquidResonance.stack(stack.getAmount()) : stack;
    }

    @Override
    public int getTanks() {
        return own.getTanks();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        FluidStack inside = own.getFluidInTank(tank);
        return asResonance(inside, isOwn(inside));
    }

    @Override
    public int getTankCapacity(int tank) {
        return own.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return own.isFluidValid(tank, LiquidResonance.is(stack) ? asOwn(stack.getAmount()) : stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return own.fill(LiquidResonance.is(resource) ? asOwn(resource.getAmount()) : resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (LiquidResonance.is(resource)) return asResonance(own.drain(asOwn(resource.getAmount()), action), true);
        return own.drain(resource, action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        FluidStack out = own.drain(maxDrain, action);
        return asResonance(out, isOwn(out));
    }
}
