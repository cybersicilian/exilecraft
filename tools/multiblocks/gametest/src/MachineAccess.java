package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.BlockCapability;

/** Inspect mounted faces by walking real block entities. No plan-derived expected position. */
public record MachineAccess(BlockPos at,Direction side) {
    public static MachineAccess find(FormedMasterBlockEntity m,FrameSocket.Role role) {
        for (var offset:m.frameOffsets()) {
            var at=m.getBlockPos().offset(offset);
            if (!(m.level().getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()) continue;
            for (var side:part.rack().faces()) if (part.rack().role(side)==role) return new MachineAccess(at,side);
        }
        throw new IllegalStateException("Missing "+role+" on "+m.definition());
    }
    public static <T> T handler(FormedMasterBlockEntity m,FrameSocket.Role role,BlockCapability<T,Direction> kind) {
        var face=find(m,role);
        var bound=m.level().getCapability(kind,face.at,face.side);
        if (bound==null) throw new IllegalStateException("No active "+role+" on "+m.definition()+" at "+face);
        return bound;
    }
}
