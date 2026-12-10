package com.cybersicilian.exile_core.workshop;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * An electric appliance's fluid products leave it into a tank beside it (#2294): the electrolysis cell's hydrogen,
 * oxygen and chlorine come out as buckets, the bucket being the batch's measure, and each bucket a touching tank (a
 * Create fluid tank, any block with a fluid handler) takes whole is poured there and comes back empty. A bucket no
 * tank has room for stays full, so nothing is lost and a cell with no tank works as before.
 */
final class TankPour {
    private TankPour() {}

    /** What is left of {@code made} once its full containers are poured into tanks touching {@code pos}. */
    static List<ItemStack> pour(ServerLevel sl, BlockPos pos, ItemStack made) {
        if (made.isEmpty() || made.getCapability(Capabilities.FluidHandler.ITEM) == null) return List.of(made);
        List<ItemStack> left = new ArrayList<>();
        int full = made.getCount();
        for (int i = 0; i < made.getCount(); i++) {
            ItemStack one = made.copyWithCount(1);
            IFluidHandlerItem item = one.getCapability(Capabilities.FluidHandler.ITEM);
            if (item == null) break;
            FluidStack fluid = item.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
            if (fluid.isEmpty() || !fill(sl, pos, fluid)) break;
            item.drain(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
            ItemStack empty = item.getContainer();
            if (!empty.isEmpty()) merge(left, empty);
            full--;
        }
        if (full > 0) left.add(0, made.copyWithCount(full));
        return left;
    }

    /** Fills a touching tank that takes the whole of {@code fluid}; false when none does. */
    private static boolean fill(ServerLevel sl, BlockPos pos, FluidStack fluid) {
        for (Direction d : Direction.values()) {
            IFluidHandler tank = sl.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(d), d.getOpposite());
            if (tank == null || tank.fill(fluid.copy(), IFluidHandler.FluidAction.SIMULATE) < fluid.getAmount()) continue;
            tank.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE);
            return true;
        }
        return false;
    }

    private static void merge(List<ItemStack> into, ItemStack s) {
        for (ItemStack t : into) {
            if (ItemStack.isSameItemSameComponents(t, s) && t.getCount() < t.getMaxStackSize()) {
                t.grow(s.getCount());
                return;
            }
        }
        into.add(s);
    }
}
