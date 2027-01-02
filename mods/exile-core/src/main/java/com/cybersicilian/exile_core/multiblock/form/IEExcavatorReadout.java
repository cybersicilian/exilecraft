package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Observation only: native IE master and its state remain authoritative. */
final class IEExcavatorReadout {
    private static final String MASTER = "blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster";
    private static final String HELPER = "blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelper";
    private static final String LOGIC = "blusunrize.immersiveengineering.common.blocks.multiblocks.logic.";
    private IEExcavatorReadout() {}

    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        String stateClass = switch (id) {
            case "immersiveengineering:excavator" -> LOGIC + "ExcavatorLogic$State";
            case "immersiveengineering:bucket_wheel" -> LOGIC + "BucketWheelLogic$State";
            default -> null;
        };
        if (stateClass == null) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level || !pos.equals(owner.getBlockPos())
                || !owner.getClass().getName().equals(MASTER)) return null;
        try {
            ClassLoader loader = owner.getClass().getClassLoader();
            Class<?> master = Class.forName(MASTER, false, loader);
            Class<?> helperType = Class.forName(HELPER, false, loader);
            Object helper = master.getMethod("getHelper").invoke(owner);
            if (helper == null || !helperType.isInstance(helper)) return null;
            Object state = helperType.getMethod("getState").invoke(helper);
            if (state == null || !state.getClass().getName().equals(stateClass)) return null;
            if (id.endsWith(":bucket_wheel")) return "Bucket wheel • native master present";
            Object active = state.getClass().getMethod("isActive").invoke(state);
            if (!(active instanceof Boolean running)) return null;
            return "Excavator • native " + (running ? "active" : "inactive");
        } catch (ReflectiveOperationException | SecurityException | LinkageError unavailable) {
            return null;
        }
    }
}
