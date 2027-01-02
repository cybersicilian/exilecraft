package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** An observation only. The caller owns authorization and current-owner validation. */
final class IEWindmillReadout {
    private IEWindmillReadout() {}
    private static final ClassValue<Optional<Method>> SPEED = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            if (!type.getName().equals("blusunrize.immersiveengineering.common.blocks.wooden.WindmillBlockEntity"))
                return Optional.empty();
            try {
                Method speed = type.getMethod("getActualTurnSpeed");
                return speed.getReturnType() == double.class ? Optional.of(speed) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };
    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)
                || !"immersiveengineering:windmill".equals(
                    BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString())) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level || !pos.equals(owner.getBlockPos())) return null;
        var method = SPEED.get(owner.getClass());
        if (method.isEmpty()) return null;
        try {
            Object value = method.get().invoke(owner);
            if (!(value instanceof Double speed) || !Double.isFinite(speed) || speed < 0) return null;
            return String.format(Locale.ROOT, "Windmill • Native turn speed %.4f", speed);
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
