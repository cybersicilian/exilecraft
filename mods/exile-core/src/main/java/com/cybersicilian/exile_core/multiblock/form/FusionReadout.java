package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Read the fusion core's public activity flag; the caller owns read authorization. */
public final class FusionReadout {
    private FusionReadout() {}

    private static final ClassValue<Optional<Method>> ACTIVITY = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            if (!type.getName().equals("com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore")) {
                return Optional.empty();
            }
            try {
                Method method = type.getMethod("isCrafting");
                return method.getReturnType() == boolean.class ? Optional.of(method) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)
                || !"draconicevolution:crafting_core".equals(
                    BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString())) return null;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level || !pos.equals(entity.getBlockPos())) return null;
        var activity = ACTIVITY.get(entity.getClass());
        if (activity.isEmpty()) return null;
        try {
            Object value = activity.get().invoke(entity);
            if (!(value instanceof Boolean crafting)) return null;
            return crafting ? "Fusion core • Crafting" : "Fusion core • Idle";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
