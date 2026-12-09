package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.larder.TankLoads;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/**
 * Brewin' and Chewin's keg tank carries a drink's loads through pipes (#2825): fluid drawn off it carries one serving's
 * loads on the stack ({@link TankLoads#stamp(FluidStack, FluidStack)}),
 * and loaded fluid put in is kept bare (so the keg's pouring recipes, which match the fluid's components, still match)
 * while its keg pools the loads ({@link TankLoads.Vessel}, {@code KegLoadsMixin}). A drain naming loaded fluid is
 * matched against the bare tank. The keg's own pours and ferments pass through as they were: the keg answers them as
 * they are. Without a keg (a tank not made by one) every call is FluidTank's own. Pseudo: skipped without the mod.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.neoforge.container.KegFluidTankNeoForge")
abstract class KegTankLoadsMixin extends FluidTank implements TankLoads.Piped {
    @Unique
    private TankLoads.Vessel exile$owner;

    private KegTankLoadsMixin(int capacity) { super(capacity); }

    @Override
    public void exile$vessel(TankLoads.Vessel owner) {
        exile$owner = owner;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (exile$owner == null) return super.fill(resource, action);
        if (action.simulate()) return super.fill(TankLoads.unloaded(resource), action);
        exile$owner.exile$incoming(resource);   // the tank's change callback pools what it carries
        try {
            return super.fill(TankLoads.unloaded(resource), action);
        } finally {
            exile$owner.exile$incoming(FluidStack.EMPTY);
        }
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        // FluidTank matches the bare tank, then drains by amount below, which puts the loads back on
        return super.drain(exile$owner == null ? resource : TankLoads.unloaded(resource), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (exile$owner == null) return super.drain(maxDrain, action);
        FluidStack loads = exile$owner.exile$outgoing(getFluid());   // read first: a tank drained dry forgets them
        return TankLoads.withLoadsOf(super.drain(maxDrain, action), loads);
    }
}
