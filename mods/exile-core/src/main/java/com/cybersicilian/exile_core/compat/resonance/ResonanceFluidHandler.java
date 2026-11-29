package com.cybersicilian.exile_core.compat.resonance;

import com.cybersicilian.exile.rules.units.ResonanceUnit;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * A vessel's Liquid Resonance face (#384): one tank that Create pipes, pumps, spouts and drains fill and empty. The
 * rates and the whole-mB rounding are {@link ResonanceUnit}'s. Holds no state of its own, so a fresh one per
 * capability query is fine.
 */
public record ResonanceFluidHandler(ResonanceStore store) implements IFluidHandler {

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return tank == 0 ? LiquidResonance.stack(store.unit().wholeMb(store.stored())) : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return tank == 0 ? store.unit().wholeMb(store.capacity()) : 0;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank == 0 && LiquidResonance.is(stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (!LiquidResonance.is(resource)) return 0;
        ResonanceUnit unit = store.unit();
        int mb = Math.min(unit.fillable(store.stored(), store.capacity(), resource.getAmount()), unit.wholeMb(store.maxIn()));
        if (mb > 0 && action.execute()) store.add(unit.fromMb(mb));
        return mb;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return LiquidResonance.is(resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        ResonanceUnit unit = store.unit();
        int mb = Math.min(unit.drainable(store.stored(), maxDrain), unit.wholeMb(store.maxOut()));
        FluidStack out = LiquidResonance.stack(mb);
        if (!out.isEmpty() && action.execute()) store.add(-unit.fromMb(mb));
        return out;
    }
}
