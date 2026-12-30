package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Only passive storage readings enter the signal graph. Never read a controller's resulting
 * running state while evaluating its input, even in a feedback loop. */
public final class FrameTelemetry {
    private FrameTelemetry() {}
    public record Reading(BlockPos store, ChargeSignal charge) {}

    public static Reading sample(Level level, BlockPos pos, Direction facing) {
        if (!level.isLoaded(pos)) return null;
        var state=level.getBlockState(pos);
        if (!(state.getBlock() instanceof FrameSocket) || state.getValue(FrameSocket.ROLE)!=FrameSocket.Role.METER
                || state.getValue(BlockStateProperties.HORIZONTAL_FACING)!=facing) return null;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        if (m==null || !FrameSocket.allows(m,pos,FrameSocket.Role.METER,facing) || m.knownLayout().isEmpty()) return null;
        var ports=FramePlans.get(m.definition(),m.spec()).ports();
        var cells=m.layout().cellsOf(ports.getOrDefault("receiver",ports.get("generator")));
        if (cells.isEmpty()) return null;
        var target=m.worldPos(cells.getFirst());
        if (FormedParts.loadedMaster(level,target).orElse(null)!=m) return null;
        var energy=FormedEnergyFaces.at(level,target);
        if (energy==null) return null;
        int max=energy.getMaxEnergyStored(), have=energy.getEnergyStored();
        if (max<=0 || have<0 || have>max) return null;
        return new Reading(m.controllerPos(), new ChargeSignal(have*EnergyUnits.JOULES_PER_FE,max*EnergyUnits.JOULES_PER_FE,1));
    }

    public static boolean demand(Level level, BlockPos pos) {
        if (level.isClientSide || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                || !part.demand() || !(part.getBlockState().getBlock() instanceof FrameSocket)
                || part.getBlockState().getValue(FrameSocket.ROLE)!=FrameSocket.Role.RELAY) return false;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        return m!=null && FrameSocket.allows(m,pos,FrameSocket.Role.RELAY,
                part.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
    }
}
