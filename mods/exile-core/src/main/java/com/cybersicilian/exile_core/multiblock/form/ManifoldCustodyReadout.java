package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Passive occupied-slot count on the authorized native container face. */
public final class ManifoldCustodyReadout {
    private ManifoldCustodyReadout() {}

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        if (!BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("manifold:container")) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level || !pos.equals(owner.getBlockPos())
                || owner.getBlockState() != state || !owner.getClass().getName().equals(
                "io.github.stainlessstasis.manifold.factory_component.container.ContainerBlockEntity")) return null;
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (items == null || items.getSlots() != 27) return null;
        int occupied = 0;
        for (int slot = 0; slot < 27; slot++) if (!items.getStackInSlot(slot).isEmpty()) occupied++;
        return "Occupied slots " + occupied + "/27";
    }
}
