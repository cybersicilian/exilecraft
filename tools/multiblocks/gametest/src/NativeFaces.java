package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Read only the side-specific handlers a cable can actually obtain. An
 * empty store can prove the exposed area, not its allowed product mix. */
final class NativeFaces {
    private NativeFaces() {}
    static void survey(ServerLevel level, BlockPos pos, String host, String plan, String facing) {
        var sides=new StringBuilder();
        for (var side:Direction.values()) {
            var items=level.getCapability(Capabilities.ItemHandler.BLOCK,pos,side);
            var fluid=level.getCapability(Capabilities.FluidHandler.BLOCK,pos,side);
            var energy=level.getCapability(Capabilities.EnergyStorage.BLOCK,pos,side);
            sides.append(' ').append(side.getName()).append('=')
                    .append(items==null?0:items.getSlots()).append(',')
                    .append(fluid==null?0:fluid.getTanks()).append(',')
                    .append(energy!=null && energy.canReceive()?1:0).append(',')
                    .append(energy!=null && energy.canExtract()?1:0);
        }
        System.out.println("M3845-PORTS "+host+" "+plan+" "+facing+sides);
    }
}
