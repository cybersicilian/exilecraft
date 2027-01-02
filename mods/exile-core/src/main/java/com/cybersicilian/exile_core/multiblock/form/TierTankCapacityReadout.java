package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.compat.create.tank.TierTankEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Local controller inventory only. Call after the normal read permission check. */
public final class TierTankCapacityReadout {
    private TierTankCapacityReadout() {}

    public static String read(ServerLevel level, BlockPos pos, BlockEntity owner) {
        if (level == null || pos == null || !level.hasChunkAt(pos)
                || !(owner instanceof TierTankEntity tank) || owner.isRemoved()
                || owner.getLevel() != level || !pos.equals(owner.getBlockPos())
                || level.getBlockEntity(pos) != owner || level.getBlockState(pos) != owner.getBlockState()) return null;
        // Never resolve another cell or report a member's empty local inventory as the shared store.
        if (!tank.isController()) return "Tank capacity unavailable • inspect controller";
        var inventory = tank.getTankInventory();
        int stored = inventory.getFluidAmount(), capacity = inventory.getCapacity();
        if (stored < 0 || capacity <= 0) return null;
        long missing = Math.max(0L, (long) capacity - stored);
        long excess = Math.max(0L, (long) stored - capacity);
        return "Fluid " + stored + "/" + capacity + " mB • Missing " + missing + " mB"
                + (excess > 0 ? " • Excess " + excess + " mB" : "");
    }
}
