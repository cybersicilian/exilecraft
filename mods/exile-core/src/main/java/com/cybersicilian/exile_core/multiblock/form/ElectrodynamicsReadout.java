package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Passive diagnostic for the four pinned compressor controllers. The caller must enforce read access. */
public final class ElectrodynamicsReadout {
    private ElectrodynamicsReadout() {}

    private static final String PREFIX = "electrodynamics.common.tile.pipelines.gas.gastransformer.compressor.";
    private static final Map<String, String> OWNERS = Map.of(
            "electrodynamics:compressor", PREFIX + "GenericTileBasicCompressor$TileCompressor",
            "electrodynamics:decompressor", PREFIX + "GenericTileBasicCompressor$TileDecompressor",
            "electrodynamics:advancedcompressor", PREFIX + "GenericTileAdvancedCompressor$TileAdvancedCompressor",
            "electrodynamics:advanceddecompressor", PREFIX + "GenericTileAdvancedCompressor$TileAdvancedDecompressor");
    private static final ClassValue<Optional<Method>> ACCESS = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            if (!OWNERS.containsValue(type.getName())) return Optional.empty();
            try {
                Method method = type.getMethod("getPressureMultiplier");
                return method.getReturnType() == double.class ? Optional.of(method) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    /** Returns a dimensionless native multiplier, never a measured pressure or running state. */
    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.isLoaded(pos)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        String expected = OWNERS.get(id);
        if (expected == null) return null;
        var tile = level.getBlockEntity(pos);
        if (tile == null || tile.isRemoved() || tile.getLevel() != level || !pos.equals(tile.getBlockPos())
                || level.getBlockState(pos) != tile.getBlockState()
                || !expected.equals(tile.getClass().getName())) return null;
        try {
            var method = ACCESS.get(tile.getClass());
            if (method.isEmpty()) return null;
            Object value = method.get().invoke(tile);
            if (!(value instanceof Double multiplier) || !Double.isFinite(multiplier) || multiplier < 0) return null;
            return String.format(Locale.ROOT, "Pressure multiplier %.3f ×", multiplier);
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
