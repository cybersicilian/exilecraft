package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Read-only optional TFMG diagnostic. The caller must authorize the viewer. */
public final class EquipmentTFMG {
    private static final String OVEN = "com.drmangotea.tfmg.content.machinery.metallurgy.coke_oven.CokeOvenBlockEntity";
    private EquipmentTFMG() {}

    /** Reads the addressed controller only; it never follows a member into another chunk. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || side == null || !level.hasChunkAt(at)) return null;
        if (!"tfmg:coke_oven".equals(BuiltInRegistries.BLOCK.getKey(
                level.getBlockState(at).getBlock()).toString())) return null;
        BlockEntity be = level.getBlockEntity(at);
        if (be == null || be.isRemoved() || be.getLevel()!=level || !at.equals(be.getBlockPos())
                || level.getBlockState(at)!=be.getBlockState() || !be.getClass().getName().equals(OVEN)) return null;
        try {
            Class<?> type = be.getClass();
            Object controller = type.getMethod("isController").invoke(be);
            if (!(controller instanceof Boolean)) return null;
            if (!((Boolean) controller)) return "Inspect the oven controller";
            Object first = type.getField("primaryTank").get(be);
            Object second = type.getField("secondaryTank").get(be);
            if (!(first instanceof IFluidHandler primary) || !(second instanceof IFluidHandler secondary)
                    || primary.getTanks() != 1 || secondary.getTanks() != 1) return null;
            Object recipe = type.getField("currentRecipe").get(be);
            return describe(recipe != null, primary.getFluidInTank(0).getAmount(), primary.getTankCapacity(0),
                    secondary.getFluidInTank(0).getAmount(), secondary.getTankCapacity(0));
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }

    static String describe(boolean selected, int primary, int primaryCapacity, int secondary, int secondaryCapacity) {
        if (primary < 0 || primaryCapacity <= 0 || primary > primaryCapacity
                || secondary < 0 || secondaryCapacity <= 0 || secondary > secondaryCapacity) return null;
        return (selected ? "Recipe selected (progress unknown)" : "No recipe selected")
                + " • Primary " + primary + "/" + primaryCapacity + " mB"
                + " • Secondary " + secondary + "/" + secondaryCapacity + " mB"
                + (primary == primaryCapacity || secondary == secondaryCapacity ? " • Tank full" : "");
    }
}
