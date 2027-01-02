package com.cybersicilian.exile_core.compat.create.tank;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;

/** Inspect only the footprint Create actually selected, before splitting any
 * controller. A vacant origin cannot vouch for two different stored fluids.
 * A controller crossing the top of a candidate must never be partly drained. */
public final class TankFormation {
    private TankFormation() {}

    public static boolean accepts(TierTankEntity root, int side, int blocks) {
        if (root.isolated() || !root.isController() || side < 1 || side > root.grade().width()
                || blocks < 1 || blocks % (side * side) != 0) return false;
        int layers = blocks / (side * side);
        if (layers > root.grade().height()) return false;
        var low = root.getBlockPos();
        return compatible(root, low, low.offset(side - 1, layers - 1, side - 1), false);
    }

    /** FluidTankItem has already placed the clicked block. Missing cells may
     * still be filled by its usual layer placement, never across another grade. */
    public static boolean acceptsLayer(TierTankEntity root, Direction face) {
        if (root.isolated() || root.getHeight() >= root.grade().height()) return false;
        if (root.getWidth() == 1) return true;
        var low = root.getBlockPos();
        int end = root.getWidth() - 1;
        var anchor = face == Direction.DOWN ? low.below() : low.above(root.getHeight());
        return compatible(root, anchor, anchor.offset(end, 0, end), true);
    }

    private static boolean compatible(TierTankEntity root, BlockPos low, BlockPos high, boolean partial) {
        var level = root.getLevel();
        if (level == null) return false;
        var fluid = root.getTankInventory().getFluid();
        for (var at : BlockPos.betweenClosed(low, high)) {
            if (!level.hasChunkAt(at)) return false;
            if (partial && !FluidTankBlock.isTank(level.getBlockState(at))) continue;
            if (!(level.getBlockEntity(at) instanceof TierTankEntity part)
                    || part.getType() != root.getType() || part.isRemoved()) return false;
            if (!(part.getControllerBE() instanceof TierTankEntity owner)
                    || !owner.isController() || owner.isRemoved() || !inside(owner, low, high, at)) return false;
            if (part != owner) continue;
            if (owner.isolated()) return false;
            var donor = owner.getTankInventory().getFluid();
            if (donor.isEmpty()) continue;
            if (!fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, donor)) return false;
            fluid = donor;
        }
        return true;
    }

    private static boolean inside(TierTankEntity owner, BlockPos lo, BlockPos hi, BlockPos at) {
        int x = owner.getBlockPos().getX(), y = owner.getBlockPos().getY(), z = owner.getBlockPos().getZ();
        int endX = x + owner.getWidth() - 1, endY = y + owner.getHeight() - 1, endZ = z + owner.getWidth() - 1;
        return lo.getX() <= x && lo.getY() <= y && lo.getZ() <= z
                && hi.getX() >= endX && hi.getY() >= endY && hi.getZ() >= endZ
                && x <= at.getX() && at.getX() <= endX && y <= at.getY() && at.getY() <= endY
                && z <= at.getZ() && at.getZ() <= endZ;
    }
}
