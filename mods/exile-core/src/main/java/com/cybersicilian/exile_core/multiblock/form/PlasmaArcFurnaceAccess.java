package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Native side policy for the pinned CelesTech plasma arc furnace. */
final class PlasmaArcFurnaceAccess {
    private PlasmaArcFurnaceAccess() {}

    private static boolean owner(BlockEntity owner) {
        if (owner == null || owner.isRemoved() || owner.getLevel() == null
                || !owner.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE")
                || !BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString()
                        .equals("celestech:plasma_arc_furnace")) return false;
        var level = owner.getLevel();
        return level.hasChunkAt(owner.getBlockPos()) && level.getBlockEntity(owner.getBlockPos()) == owner;
    }

    /** Check the same physical side that the caller will query again at each operation. */
    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!owner(owner) || face == null || face.getAxis().isVertical() || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT, OUTPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield energy != null && energy.canReceive();
            }
            case PANEL -> true;
            default -> false;
        };
    }

    /** Native argon access is input-only; retain its validation and do not expose a drain. */
    public static IFluidHandler fluids(IFluidHandler original, boolean input) {
        return new IFluidHandler() {
            public int getTanks() { return original.getTanks(); }
            public FluidStack getFluidInTank(int tank) { return original.getFluidInTank(tank).copy(); }
            public int getTankCapacity(int tank) { return original.getTankCapacity(tank); }
            public boolean isFluidValid(int tank, FluidStack stack) {
                return input && original.isFluidValid(tank, stack);
            }
            public int fill(FluidStack stack, FluidAction action) {
                return input ? original.fill(stack, action) : 0;
            }
            public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
            public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!owner(owner)) return "Not a loaded plasma arc furnace controller.";
        if (face == null || face.getAxis().isVertical()) return "Choose a horizontal fitting face.";
        return "Configure the furnace's native automation port on this side for the intended service. "
                + "Feed and output use native item filters; gas accepts native argon only; power is input. "
                + "A fitting works only while its native sided capability is available.";
    }
}
