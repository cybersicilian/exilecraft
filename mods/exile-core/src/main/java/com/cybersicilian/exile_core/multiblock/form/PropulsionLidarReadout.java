package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Passive observation of the installed lidar's own redstone output, not a distance measurement. */
final class PropulsionLidarReadout {
    private PropulsionLidarReadout() {}
    private static final ClassValue<Optional<Method>> SIGNAL = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            if (!type.getName().equals("dev.propulsionteam.propulsionsimulated.content.lidar.LidarBlockEntity"))
                return Optional.empty();
            try {
                Method method = type.getMethod("getSignal");
                return method.getReturnType() == int.class ? Optional.of(method) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)
                || !"createpropulsion:lidar".equals(
                        BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString())) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level || !pos.equals(owner.getBlockPos())
                || owner.getBlockState() != level.getBlockState(pos)) return null;
        var method = SIGNAL.get(owner.getClass());
        if (method.isEmpty()) return null;
        try {
            Object value = method.get().invoke(owner);
            if (!(value instanceof Integer signal) || signal < 0 || signal > 15) return null;
            return "Lidar • Signal " + signal + "/15";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
