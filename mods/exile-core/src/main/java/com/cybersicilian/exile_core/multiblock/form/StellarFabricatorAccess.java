package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Routes only through the fabricator's current, physical native capability. */
final class StellarFabricatorAccess {
    private static final String OWNER = "com.crist.celestech.fabricador.FabricadorBE";

    private StellarFabricatorAccess() {}

    private static boolean owner(BlockEntity owner, Direction face) {
        return owner != null && face != null && face.getAxis().isHorizontal()
                && owner.getClass().getName().equals(OWNER)
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString()
                    .equals("celestech:stellar_fabricator")
                && !owner.isRemoved() && owner.getLevel() != null
                && owner.getLevel().hasChunkAt(owner.getBlockPos())
                && owner.getLevel().getBlockEntity(owner.getBlockPos()) == owner;
    }

    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner, face) || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT, OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            // The caller still applies its native menu permission and formation checks.
            case PANEL -> true;
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner, face)) return null;
        return "Configure the native sides and feed the nine staging slots. Collect the three finished "
                + "slots through Output. Power the heads through the receiver. Choose the blueprint, "
                + "batch size and repeat mode at the fabricator console.";
    }
}
