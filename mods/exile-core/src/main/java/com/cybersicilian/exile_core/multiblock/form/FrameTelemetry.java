package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost.Input;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import com.cybersicilian.exile_core.wiring.WireSignals;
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

    /** An optional native adapter may only add a veto to its original work decision. */
    public interface SignalConsumer {}

    public static Input nativeInput(Level level,BlockPos root) {
        return level instanceof ServerLevel server ? NativeSignals.read(server,root) : Input.UNAVAILABLE;
    }
    /** Only inhibit an existing work decision. A missing panel preserves native behavior. */
    public static boolean nativeInhibited(net.minecraft.world.level.block.entity.BlockEntity host) {
        var level=host.getLevel();
        if (level==null) return true;
        if (level.isClientSide) return false;
        Input input=nativeInput(level,host.getBlockPos());
        return input!=Input.LEGACY && input!=Input.HIGH;
    }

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
        var plan=FramePlans.fitted(m);
        if (plan==null || m.knownLayout().isEmpty()) return null;
        var ports=plan.ports();
        var port=ports.getOrDefault("receiver",ports.get("generator"));
        // A generator's grid output remains distinct from its laser ignition charge.
        if (port==null && ports.containsKey("optical")) {
            long cap=com.cybersicilian.exile_core.compat.FormedBeams.capacity(m.definition());
            long have=com.cybersicilian.exile_core.compat.ae2.BeamCharge.get(m);
            if (cap<=0 || have<0 || have>cap) return null;
            return new Reading(m.controllerPos(),
                    new ChargeSignal(have*EnergyUnits.JOULES_PER_FE,cap*EnergyUnits.JOULES_PER_FE,1));
        }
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

    /** Maximum of independent valid inputs. No early success may conceal a fault on a
     * different face. Relay requests remain separate from the physical 0–15 reading. */
    public static java.util.OptionalInt strength(FormedMasterBlockEntity master) {
        var level=master.level();
        if (level==null || level.isClientSide || !level.shouldTickBlocksAt(master.controllerPos()))
            return java.util.OptionalInt.empty();
        int highest=0;
        for (var offset:master.frameOffsets()) {
            var at=master.controllerPos().offset(offset);
            if (!level.isLoaded(at) || !level.shouldTickBlocksAt(at)
                    || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || FormedParts.loadedMaster(level,at).orElse(null)!=master) return java.util.OptionalInt.empty();
            if (!part.fitted()) continue;
            for (var side:part.rack().faces()) {
                if (part.rack().role(side)!=FrameSocket.Role.SIGNAL) continue;
                if (!FrameSocket.allows(master,at,FrameSocket.Role.SIGNAL,side)) return java.util.OptionalInt.empty();
                var input=WireSignals.measure(level,at,side);
                if (input.isEmpty()) return java.util.OptionalInt.empty();
                highest=Math.max(highest,input.getAsInt());
            }
        }
        return java.util.OptionalInt.of(highest);
    }

    public static boolean wired(FormedMasterBlockEntity master) {
        return strength(master).orElse(0)>0;
    }

    /** A cable may draw its socket only on a fitted circuit face. Ownership and
     * admission are checked again by the consumer before work or transfer. */
    public static boolean contact(Level level,BlockPos at,Direction face) {
        if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                || part.isRemoved() || !part.fitted()) return false;
        var role=part.rack().role(face);
        return role==FrameSocket.Role.SIGNAL || role==FrameSocket.Role.METER || role==FrameSocket.Role.RELAY
                || role==FrameSocket.Role.PANEL;
    }

    public static boolean demand(Level level,BlockPos pos) { return demand(level,pos,false); }

    static boolean demand(Level level,BlockPos pos,boolean alarm) {
        if (level.isClientSide || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof FormedPartBlockEntity part)
                || !part.fitted()) return false;
        var m=FormedParts.loadedMaster(level,pos).orElse(null);
        if (m!=null && level.shouldTickBlocksAt(pos) && level.shouldTickBlocksAt(m.controllerPos()))
        for (var side:part.rack().faces()) {
            var role=part.rack().role(side);
            var device=part.rack().signal(side);
            if ((role==FrameSocket.Role.RELAY || role==FrameSocket.Role.PANEL
                    || alarm && role==FrameSocket.Role.SIGNAL && device!=null
                    && device.value(level.getGameTime()).active()) && part.rack().demand(side)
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
                    case DRAIN -> Link.FLUID_OUT;
                    case RECEIVER -> Link.POWER_IN;
                    case OPTICAL -> Link.BEAM;
                    case GENERATOR -> Link.POWER_OUT;
                    default -> null;
                };
                if (link==null) continue;
                var route=FramePort.resolve(level,at,face,role,role);
                if (route==null || route.link().master()!=master || !route.open()) continue;
                boolean bound=switch (role) {
                    case INPUT, OUTPUT -> route.items()!=null;
                    case RECEIVER, GENERATOR -> FormedEnergyFaces.at(level,route.target())!=null;
                    case OPTICAL -> FrameOptics.routed(route) && route.rates().policy().enabled();
                    case FLUID, DRAIN -> route.fluids()!=null;
                    default -> false;
                };
                if (bound) ports.add(new MachinePanel.Port(link,at,route.plan().ports().get(role.getSerializedName()),
                        MachinePanel.Access.FITTED,face));
            }
        }
        return List.copyOf(ports);
    }
}
