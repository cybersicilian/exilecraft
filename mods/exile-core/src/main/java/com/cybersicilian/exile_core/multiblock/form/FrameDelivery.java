package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/**
 * Active senders use the installed face and its ordinary pull allowance.
 * Hold the offer out of the master's own buffer during a receiver callback.
 * Return any change before recording the accepted amount. This deliberately
 * covers internal output buffers only, never arbitrary third-party tanks.
 */
public final class FrameDelivery {
    private FrameDelivery() {}

    public static boolean routed(FormedMachine machine) {
        return machine instanceof FormedMasterBlockEntity m && m.sealedStores();
    }

    @FunctionalInterface
    private interface Send {
        int accept(ServerLevel level,FramePort port,BlockPos neighbor,Direction side,int budget);
    }

    private static int send(FormedMachine machine, Role role, int limit, Send task) {
        if (!(machine instanceof FormedMasterBlockEntity m) || !(m.level() instanceof ServerLevel level)
                || !m.sealedStores() || !MachineSettings.ejects(m) || limit<=0) return 0;
        int total=0;
        for (var offset:m.frameOffsets()) {
            var at=m.controllerPos().offset(offset);
            if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part)
                    || !part.fitted() || !m.controllerPos().equals(part.masterPos())) continue;
            for (var face:Direction.Plane.HORIZONTAL) {
                if (part.rack().role(face)!=role) continue;
                var neighbor=at.relative(face);
                if (!level.isLoaded(neighbor) || FormedParts.loadedMaster(level,neighbor).orElse(null)==m) continue;
                var port=FramePort.resolve(level,at,face,role,role);
                if (port==null || !port.open()) continue;
                total+=task.accept(level,port,neighbor,face.getOpposite(),limit-total);
                if (total>=limit || m.isRemoved() || m.unforming()) return total;
            }
        }
        return total;
    }

    public static int liquid(FormedFluidFaces.Tank tank,int limit) {
        return send(tank.m(),Role.DRAIN,limit,(level,port,to,side,budget)->{
            var type=Capabilities.FluidHandler.BLOCK;
            var target=level.getCapability(type,to,side);
            var face=level.getCapability(type,port.part().getBlockPos(),port.face());
            if (face==null || target==null) return 0;
            var proposed=face.drain(budget,SIMULATE);
            if (proposed.isEmpty()) return 0;
            int quoted=Math.clamp(target.fill(proposed.copy(),SIMULATE),0,proposed.getAmount());
            if (quoted==0 || !port.open()) return 0;
            var allowed=face.drain(proposed.copyWithAmount(quoted),SIMULATE);
            if (allowed.isEmpty()) return 0;
            var held=tank.drain(allowed,EXECUTE);
            if (held.isEmpty()) return 0;
            int took=0;
            port.rates().delivering=true;
            try {
                took=Math.clamp(target.fill(held.copy(),EXECUTE),0,held.getAmount());
            } finally {
                port.rates().delivering=false;
                int left=held.getAmount()-took;
                if (left>0) FormedFluidFaces.Tank.put(tank.m(),tank.key(),tank.capacity(),held.copyWithAmount(left));
            }
            if (took>0) {
                port.rates().drained(took);
                port.rates().dispatched(tank,held,took);
            }
            return took;
        });
    }

    public static int energy(FormedMachine m,String buffer) {
        return energy(m,buffer,Integer.MAX_VALUE);
    }

    /** Bound the combined deliveries of every generator face on the same controller. */
    public static int energy(FormedMachine m,String buffer,int limit) {
        return send(m,Role.GENERATOR,limit,(level,port,to,side,budget)->{
            var type=Capabilities.EnergyStorage.BLOCK;
            var target=level.getCapability(type,to,side);
            var face=level.getCapability(type,port.part().getBlockPos(),port.face());
            if (face==null || target==null || !target.canReceive()) return 0;
            int proposed=face.extractEnergy(budget,true);
            if (proposed<=0) return 0;
            int quoted=Math.clamp(target.receiveEnergy(proposed,true),0,proposed);
            if (quoted==0 || !port.open()) return 0;
            int held=Math.clamp(m.data().getLong(buffer),0,face.extractEnergy(quoted,true));
            if (held<=0) return 0;
            m.data().putLong(buffer,m.data().getLong(buffer)-held);
            port.rates().delivering=true;
            int took=0;
            try {
                took=Math.clamp(target.receiveEnergy(held,false),0,held);
            } finally {
                port.rates().delivering=false;
                if (held>took) m.data().putLong(buffer,m.data().getLong(buffer)+(held-took));
            }
            if (took>0) {
                port.rates().discharged(took);
                m.changed();
            }
            return took;
        });
    }
}
