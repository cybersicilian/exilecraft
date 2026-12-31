package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Test the actual six sides and unsided transport API after each field retrofit. */
final class AtlasConnections {
    private AtlasConnections() {}

    static void verify(FormedMasterBlockEntity m,int variant,int refit) {
        var level=m.level();
        int mounted=0,isolated=0;
        for (var offset:m.frameOffsets()) {
            var at=m.getBlockPos().offset(offset);
            if (!(level.getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()) continue;
            for (var face:part.rack().faces()) {
                var role=part.rack().role(face);
                if (!role.rated()) continue;
                var route=FramePort.resolve(level,at,face,role,role);
                if (route==null) throw new IllegalStateException("Unbound "+role+" "+offset+" "+face);
                var kind=switch (role) {
                    case INPUT,OUTPUT -> Capabilities.ItemHandler.BLOCK;
                    case FLUID,DRAIN -> Capabilities.FluidHandler.BLOCK;
                    case RECEIVER,GENERATOR -> Capabilities.EnergyStorage.BLOCK;
                    default -> throw new IllegalStateException("Unrecognized endpoint "+role);
                };
                if (level.getCapability(kind,at,face)==null)
                    throw new IllegalStateException("No transport for "+role+" "+offset+" "+face);
                if (level.getCapability(kind,at,null)!=null)
                    throw new IllegalStateException("Unsided facade "+role);
                mounted++;
                if (level.getCapability(kind,route.target(),null)!=null)
                    throw new IllegalStateException("Unsided bypass "+role+" "+route.target());
                for (var side:Direction.values()) if (level.getCapability(kind,route.target(),side)!=null)
                    throw new IllegalStateException("Side bypass "+role+" "+route.target()+" "+side);
                if (route.kept()!=null) isolated++;
            }
        }
        System.out.println("M3845-ATLAS-PORTS "+m.definition()+" "+variant+" "+refit+" "+mounted+" "+isolated);
    }
}
