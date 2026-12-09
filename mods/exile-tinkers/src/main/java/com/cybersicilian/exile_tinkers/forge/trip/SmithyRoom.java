package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlockEntity;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The smithy hub's room (#2674): what stands within {@link SmithyHub#ROOM_XZ} blocks of the trip-hammer forge's shaft
 * (and {@link SmithyHub#ROOM_Y} up and down). The nearest bloomery hearth (a blast furnace taphole), quench bath and
 * assembly bench, and every chest and barrel as a store. The hearth and anvil are the forge's own. Scanned again every
 * {@link SmithyHub#ROOM_TICKS}, so a station set down or broken is seen soon.
 */
record SmithyRoom(long scanned, @Nullable BlockPos bloomery, @Nullable BlockPos bath, @Nullable BlockPos bench,
                  List<BlockPos> stores) {

    static SmithyRoom scan(FormedMachine m, long now) {
        Level level = m.level();
        BlockPos c = m.controllerPos();
        BlockPos bloomery = null, bath = null, bench = null;
        List<BlockPos> stores = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-SmithyHub.ROOM_XZ, -SmithyHub.ROOM_Y, -SmithyHub.ROOM_XZ),
                c.offset(SmithyHub.ROOM_XZ, SmithyHub.ROOM_Y, SmithyHub.ROOM_XZ))) {
            if (!level.isLoaded(p)) continue;
            BlockState state = level.getBlockState(p);
            if (state.isAir()) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof BlastFurnaceBlockEntity) bloomery = nearer(c, bloomery, p);
            else if (be instanceof AssemblyBlockEntity) bench = nearer(c, bench, p);
            else if (state.is(Tags.Blocks.CHESTS) || state.is(Tags.Blocks.BARRELS)) stores.add(p.immutable());
            else if (ForgeTable.quenchAt(state, level.getFluidState(p)).isPresent()) bath = nearer(c, bath, p);
        }
        stores.sort((a, b) -> Double.compare(a.distSqr(c), b.distSqr(c)));
        return new SmithyRoom(now, bloomery, bath, bench, List.copyOf(stores));
    }

    private static BlockPos nearer(BlockPos c, @Nullable BlockPos have, BlockPos p) {
        return have == null || p.distSqr(c) < have.distSqr(c) ? p.immutable() : have;
    }

    @Nullable
    IItemHandler handler(Level level, BlockPos at) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
    }

    @Nullable
    BlastFurnaceBlockEntity bloomeryAt(Level level) {
        return bloomery != null && level.getBlockEntity(bloomery) instanceof BlastFurnaceBlockEntity b ? b : null;
    }
}
