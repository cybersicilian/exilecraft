package com.cybersicilian.exile_core.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.contraptions.actors.psi.PortableStorageInterfaceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Local Create kinetic telemetry for installed addon devices; never probes a remote controller. */
public final class AddonKineticReadout {
    private AddonKineticReadout() {}

    public static String instrument(ServerLevel level, BlockPos pos, BlockEntity owner) {
        boolean portableEnergy = owner instanceof PortableStorageInterfaceBlockEntity
                && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock())
                    .toString().equals("createaddition:portable_energy_interface");
        return owner instanceof KineticBlockEntity || portableEnergy ? CreateReadout.instrument(level, pos, owner) : null;
    }
}
