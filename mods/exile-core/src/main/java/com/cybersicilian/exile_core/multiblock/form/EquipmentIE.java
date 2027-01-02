package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Read-only drill progress. The native master owns sampling and its inventory. */
public final class EquipmentIE {
    private EquipmentIE() {}
    private record Drill(Method dummy, Method progress, Method finished) {}
    private static final ClassValue<Optional<Drill>> DRILL = new ClassValue<>() {
        @Override protected Optional<Drill> computeValue(Class<?> type) {
            if (!type.getName().equals("blusunrize.immersiveengineering.common.blocks.metal.SampleDrillBlockEntity"))
                return Optional.empty();
            try {
                return Optional.of(new Drill(type.getMethod("isDummy"), type.getMethod("getSampleProgress"),
                        type.getMethod("isSamplingFinished")));
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    /** Only read the loaded master that the caller has already authorized. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || side == null || !level.hasChunkAt(at)
                || !"immersiveengineering:sample_drill".equals(
                        BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString())) return null;
        var owner = level.getBlockEntity(at);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level || !at.equals(owner.getBlockPos())) return null;
        var access = DRILL.get(owner.getClass());
        if (access.isEmpty()) return null;
        try {
            var drill = access.get();
            Object dummy = drill.dummy().invoke(owner);
            if (!(dummy instanceof Boolean isDummy) || isDummy) return null;
            Object progress = drill.progress().invoke(owner), finished = drill.finished().invoke(owner);
            if (!(progress instanceof Float value) || !Float.isFinite(value)
                    || value < 0 || value > 1 || !(finished instanceof Boolean complete)) return null;
            return "Core sample drill • progress " + Math.round(value * 100) + "% • "
                    + (complete ? "sampling finished" : "sample incomplete");
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
