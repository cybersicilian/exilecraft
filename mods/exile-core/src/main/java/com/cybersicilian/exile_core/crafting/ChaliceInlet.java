package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** All four inlet faces share the existing cup bits and one fractional measure. No parallel inventory. */
record ChaliceInlet(com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity master) implements IFluidHandler {
    private static final TagKey<Fluid> BLOOD = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,"cairn_blood"));
    private static final String PARTIAL = "cairn_partial";

    static int partial(FormedMachine m) { return m.data().getInt(PARTIAL); }

    static int amount(FormedMachine m) {
        return RitualRules.volume(HeartbloodCircle.cups(m),partial(m));
    }

    static int available(FormedMachine m) {
        return RitualRules.openCup(HeartbloodCircle.cups(m),partial(m));
    }

    private boolean live() {
        return !master.isRemoved() && HeartbloodCircle.master(master.level(),master.controllerPos().above())==master;
    }

    @Override public int getTanks() { return 1; }
    @Override public int getTankCapacity(int tank) { return tank==0 ? 4*RitualRules.CUP_MB : 0; }

    @Override public FluidStack getFluidInTank(int tank) {
        if (tank!=0 || !live() || amount(master)==0) return FluidStack.EMPTY;
        // The pack's altar presents its blood as Liquid Resonance at the pipe face.
        Fluid fluid = LiquidResonance.fluid();
        if (fluid==Fluids.EMPTY)
            fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse("neovitae:essentia_vitae"));
        return fluid==Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid,amount(master));
    }

    @Override public boolean isFluidValid(int tank, FluidStack resource) {
        return tank==0 && !resource.isEmpty() && resource.is(BLOOD);
    }

    @Override public int fill(FluidStack resource, FluidAction action) {
        if (!isFluidValid(0,resource) || !live() || !MachineSettings.running(master)) return 0;
        int mask = HeartbloodCircle.cups(master);
        int was = partial(master);
        var fill = RitualRules.pump(mask,was,resource.getAmount());
        if (fill.accepted()>0 && action.execute()) {
            HeartbloodEffects.poured(master,fill.cups() & ~mask,RitualRules.firstCup(mask,false),
                    HeartbloodCircle.partialCup(master));
            for (int i=0;i<4;i++) if (((mask^fill.cups()) & 1<<i)!=0) master.data().putBoolean("cup_"+i,true);
            master.data().putInt(PARTIAL,fill.partial());
            master.data().putBoolean("awakened",fill.cups()!=0);
            RitualWork.pumped(master, mask, was, fill.accepted());
            master.changed();
        }
        return fill.accepted();
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
    @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
}
