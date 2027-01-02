package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Observer for external draws only. The automatic spout records what its target actually took
 * after refunding short fills. Its internal reservation never goes through this adapter. */
record SpringOutlet(FormedFluidFaces.Tank tank, BlockPos at, String event) implements IFluidHandler {
    static SpringOutlet face(FormedMachine m,String part) {
        var cells=m.layout().cellsOf(part);
        var pos=cells.size()==1 ? m.worldPos(cells.getFirst()) : null;
        return new SpringOutlet(SpringHouse.tank(m),pos,"spring_draw");
    }

    @Override public int getTanks() { return tank.getTanks(); }
    @Override public int getTankCapacity(int slot) { return tank.getTankCapacity(slot); }
    @Override public FluidStack getFluidInTank(int slot) { return tank.getFluidInTank(slot); }
    @Override public boolean isFluidValid(int slot,FluidStack resource) { return tank.isFluidValid(slot,resource); }
    @Override public int fill(FluidStack resource,FluidAction action) { return tank.fill(resource,action); }
    @Override public FluidStack drain(int max,FluidAction action) { return observe(tank.drain(max,action),action); }
    @Override public FluidStack drain(FluidStack requested,FluidAction action) {
        return observe(tank.drain(requested,action),action);
    }

    private FluidStack observe(FluidStack removed,FluidAction action) {
        if (!removed.isEmpty() && action.execute()) {
            var m=tank.m();
            MachineActivity.emit(m,event,12,at,null,ItemStack.EMPTY,removed.getAmount(),-1,SpringHouse.held(m));
            m.changed();
        }
        return removed;
    }
}
