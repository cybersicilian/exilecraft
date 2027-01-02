package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor.Pass;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A pinned lens is a request for a live calibration on this line. No samples are copied into the cutter. */
record BoreOrders(FormedMachine machine) implements QueuedProcessor.Line {
    @Override public String unit() { return "cuts"; }
    @Override public Component name(int plan) { return Component.translatable("exile_core.machine.production.bore"); }
    @Override public List<ItemStack> inputs() {
        return Bays.line(machine).stream().map(DeepBore::lens).filter(s -> !s.isEmpty()).toList();
    }
    @Override public boolean accepts(ItemStack stack) {
        return BoreSpec.of(machine.definition()).lens(stack).isPresent();
    }

    @Override public Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
        var pass = attempt(filter, target, execute);
        if (execute && pass.units() == 0) {
            var prior = com.cybersicilian.exile_core.multiblock.form.MachineActivity.state(machine.data());
            if (!prior.contains("attempt") || prior.getLong("attempt") != machine.level().getGameTime())
                BoreWork.stopped(machine, pass.status().name().toLowerCase(java.util.Locale.ROOT));
        }
        return pass;
    }

    private Pass attempt(ItemStack filter, int target, boolean execute) {
        if (BoreWork.pending(machine)) return Pass.stop(Status.FULL);
        var level = (ServerLevel) machine.level();
        var chosen = filter.isEmpty() ? DeepBore.calibration(machine) : inputs().stream()
                .filter(s -> ItemStack.isSameItemSameComponents(s, filter)).findFirst().orElse(ItemStack.EMPTY);
        var spec = BoreSpec.of(machine.definition());
        var lens = spec.lens(chosen).orElse(null);
        if (!filter.isEmpty() && lens == null) return Pass.stop(Status.INPUT);
        if (lens != null && lens.fluidLens()) {
            var receiver = BoreWork.receiver(machine);
            var well = receiver == null ? null : receiver.tank();
            if (well == null) return Pass.stop(Status.FULL);
            long stored = 0;
            for (int i = 0; i < well.getTanks(); i++) {
                var contents = well.getFluidInTank(i);
                if (contents.getFluid() == lens.fluid()) stored += contents.getAmount();
            }
            if (target > 0 && stored >= (long) target * lens.mb()) return Pass.stop(Status.STOCKED);
            if (well.fill(new FluidStack(lens.fluid(), lens.mb()), IFluidHandler.FluidAction.SIMULATE) < lens.mb())
                return Pass.stop(Status.FULL);
        } else {
            var spoil = DeepBore.items(machine, level);
            if (spoil == null) return Pass.stop(Status.FULL);
            long stored = 0;
            for (int i = 0; i < spoil.getSlots(); i++) {
                var stack = spoil.getStackInSlot(i);
                if (lens == null || stack.is(lens.spoil())) stored += stack.getCount();
            }
            if (target > 0 && stored >= target) return Pass.stop(Status.STOCKED);
            if (!BorePanel.room(spoil, spec, lens)) return Pass.stop(Status.FULL);
        }
        if (DeepBore.charge(machine) < DeepBore.CUT_FE) return Pass.stop(Status.POWER);
        if (execute && DeepBore.cut(machine, level, 1, chosen).step() != DeepBore.Step.CUT)
            return Pass.stop(Status.FULL);
        return Pass.ready(1);
    }
}
