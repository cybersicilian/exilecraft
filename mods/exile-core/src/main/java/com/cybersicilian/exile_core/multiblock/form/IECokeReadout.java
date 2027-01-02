package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Reads the authorized, loaded native master only; no cached handle or fluid transfer. */
public final class IECokeReadout {
    private IECokeReadout() {}
    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)
                || !"immersiveengineering:coke_oven".equals(BuiltInRegistries.BLOCK.getKey(
                        level.getBlockState(pos).getBlock()).toString())) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level
                || !pos.equals(owner.getBlockPos()) || owner.getBlockState() != level.getBlockState(pos)
                || !owner.getClass().getName().equals("blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster")) return null;
        try {
            ClassLoader loader = owner.getClass().getClassLoader();
            Class<?> master = Class.forName("blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster", false, loader);
            Class<?> helperType = Class.forName("blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelperMaster", false, loader);
            Object helper = master.getMethod("getHelper").invoke(owner);
            Object state = helperType.getMethod("getState").invoke(helper);
            if (state == null || !state.getClass().getName().equals("blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic$State")) return null;
            Object tank = state.getClass().getMethod("getTank").invoke(state);
            if (!(tank instanceof FluidTank fluid)) return null;
            int amount = fluid.getFluidAmount(), capacity = fluid.getCapacity();
            if (amount < 0 || capacity <= 0 || amount > capacity) return null;
            String contents = amount == 0 ? "empty" : BuiltInRegistries.FLUID.getKey(fluid.getFluid().getFluid()).toString();
            return "Coke oven • " + contents + " • fluid " + amount + " / " + capacity + " mB";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
