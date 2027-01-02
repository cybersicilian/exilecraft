package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Policy for extending a launch platform's existing, configured native face. */
final class LaunchPlatformAccess {
    private static final String OWNER = "com.crist.celestech.plataforma.PlataformaBE";
    private static final String BLOCK = "celestech:launch_platform";

    private LaunchPlatformAccess() {}

    private static boolean platform(BlockEntity owner) {
        return owner != null && !owner.isRemoved() && owner.getLevel() != null
                && owner.getClass().getName().equals(OWNER)
                && BuiltInRegistries.BLOCK.getKey(owner.getBlockState().getBlock()).toString().equals(BLOCK)
                && owner.getLevel().hasChunkAt(owner.getBlockPos())
                && owner.getLevel().getBlockEntity(owner.getBlockPos()) == owner;
    }

    /** Check the actual side, including native formation and port configuration, on every use. */
    static boolean permits(BlockEntity owner, Direction face, FrameSocket.Role role) {
        if (!platform(owner) || face == null || role == null) return false;
        var level = owner.getLevel();
        var pos = owner.getBlockPos();
        return switch (role) {
            case INPUT -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face) != null;
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, face) != null;
            case RECEIVER -> {
                var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face);
                yield power != null && power.canReceive();
            }
            default -> false;
        };
    }

    static String inspect(BlockEntity owner, Direction face) {
        if (!platform(owner) || face == null) return "Launch platform or physical face unavailable.";
        return "Configure the controller side. Supply liquid hydrogen and liquid oxygen through Fluid Input. "
                + "Use Input for the mission tablet and 16 rocket-part slots. Keep the unloading hold free. "
                + "Confirm clearance and launch at the platform console.";
    }

    /** Native propellant tanks are fill-only. */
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
            public FluidStack drain(FluidStack stack, FluidAction action) {
                return FluidStack.EMPTY;
            }
            public FluidStack drain(int amount, FluidAction action) {
                return FluidStack.EMPTY;
            }
        };
    }
}
