package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import java.util.ArrayList;
import java.util.List;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;


/** Only passive storage readings enter the signal graph. Never read a controller's resulting
 * running state while evaluating its input, even in a feedback loop. */
public final class FrameTelemetry {
    private FrameTelemetry() {}
    public record Reading(BlockPos store, ChargeSignal charge) {}

    public static Reading sample(Level level, BlockPos pos, Direction facing) {
        if (!level.isLoaded(pos)) return null;
        if (!(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part) || !part.fitted()
                || facing==null) return null;
        var role=part.rack().role(facing);
        if (role!=FrameSocket.Role.PANEL && role!=FrameSocket.Role.METER) return null;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        return m!=null && FrameSocket.allows(m,pos,role,facing) ? local(m) : null;
    }

    static Reading local(FormedMasterBlockEntity m) {
        var level=m.level();
        var plan=FramePlans.get(m.definition(),m.spec());
        if (plan==null || m.knownLayout().isEmpty()) return null;
        var ports=plan.ports();
        var port=ports.getOrDefault("receiver",ports.get("generator"));
        if (port==null) return null;
        var cells=m.layout().cellsOf(port);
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
                || !part.fitted()) return false;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        if (m!=null) for (var side:part.rack().faces()) {
            var role=part.rack().role(side);
            if ((role==FrameSocket.Role.RELAY || role==FrameSocket.Role.PANEL) && part.rack().demand(side)
                    && FrameSocket.allows(m,pos,role,side)) return true;
        }
        return false;
    }

    /** Fitted hatches are alternate routes to existing stores. Use the capability's own
     * resolver and mask. Reading the panel never simulates a transfer or consumes a lane. */
    public static List<MachinePanel.Port> connections(FormedMasterBlockEntity master) {
        var level=master.level();
        if (master.frameOffsets().isEmpty() || level==null || level.isClientSide) return List.of();
        var ports=new ArrayList<MachinePanel.Port>();
        for (var offset:master.frameOffsets()) {
            var at=master.controllerPos().offset(offset);
            if (!level.isLoaded(at)) continue;
            if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()) continue;
            for (var face:part.rack().faces()) {
                var role=part.rack().role(face);
                var link=switch (role) {
                    case INPUT -> Link.ITEM_IN;
                    case OUTPUT -> Link.ITEM_OUT;
                    case FLUID -> Link.FLUID_IN;
                    case RECEIVER -> Link.POWER_IN;
                    case GENERATOR -> Link.POWER_OUT;
                    default -> null;
                };
                if (link==null) continue;
                var route=FramePort.resolve(level,at,face,role,role);
                if (route==null || route.link().master()!=master || !route.open()) continue;
                boolean bound=switch (role) {
                    case INPUT, OUTPUT -> FormedItemFaces.at(level,route.target())!=null;
                    case RECEIVER, GENERATOR -> FormedEnergyFaces.at(level,route.target())!=null;
                    case FLUID -> FormedFluidFaces.at(level,route.target())!=null;
                    default -> false;
                };
                if (bound) ports.add(new MachinePanel.Port(link,at,route.plan().ports().get(role.getSerializedName()),
                        MachinePanel.Access.FITTED,face));
            }
        }
        return List.copyOf(ports);
    }
}
