package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Reads the native current meter on its loaded master; authorization belongs to the caller. */
public final class IEPInstrument {
    private IEPInstrument() {}
    private record Meter(Method dummy, Method average) {}
    private static final ClassValue<Optional<Meter>> METERS = new ClassValue<>() {
        @Override protected Optional<Meter> computeValue(Class<?> type) {
            if (!type.getName().equals("blusunrize.immersiveengineering.common.blocks.metal.EnergyMeterBlockEntity")) return Optional.empty();
            try {
                return Optional.of(new Meter(type.getMethod("isDummy"), type.getMethod("getAveragePower")));
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)
                || !"immersiveengineering:current_transformer".equals(
                    BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString())) return null;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level || !pos.equals(entity.getBlockPos())) return null;
        var access = METERS.get(entity.getClass());
        if (access.isEmpty()) return null;
        try {
            var meter = access.get();
            if (!Boolean.FALSE.equals(meter.dummy().invoke(entity))) return null;
            Object average = meter.average().invoke(entity);
            if (!(average instanceof Integer power) || power < 0) return null;
            return "Current transformer • Average power " + power + " Flux/t";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
