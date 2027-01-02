package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Observes a loaded native casting vessel; the caller checks read permission. */
public final class CastingReadout {
    private CastingReadout() {}
    private record Cooling(Method timer, Method duration) {}
    private static final ClassValue<Optional<Cooling>> ACCESS = new ClassValue<>() {
        @Override protected Optional<Cooling> computeValue(Class<?> type) {
            if (!type.getName().equals("slimeknights.tconstruct.smeltery.block.entity.CastingBlockEntity")) return Optional.empty();
            try {
                return Optional.of(new Cooling(type.getMethod("getTimer"), type.getMethod("getCoolingTime")));
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (!id.equals("tconstruct:seared_basin") && !id.equals("tconstruct:seared_table")
                && !id.equals("tconstruct:scorched_basin") && !id.equals("tconstruct:scorched_table")) return null;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level
                || !pos.equals(entity.getBlockPos()) || state != entity.getBlockState()) return null;
        var access = ACCESS.get(entity.getClass());
        if (access.isEmpty()) return null;
        try {
            Object timer = access.get().timer().invoke(entity);
            Object duration = access.get().duration().invoke(entity);
            if (!(timer instanceof Integer ticks) || !(duration instanceof Integer total)
                    || ticks < 0 || total <= 0 || ticks > total) return null;
            return "Casting • Cooling " + ticks + " / " + total + " ticks";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
