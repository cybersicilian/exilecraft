package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Passive native comparator observations. The caller must enforce read permission. */
final class GeneratorSignal {
    private GeneratorSignal() {}

    private record Device(String owner, String label) {}
    private static final Map<String, Device> DEVICES = Map.ofEntries(
            Map.entry("electrodynamics:coalgenerator", new Device("electrodynamics.common.tile.electricitygrid.generators.TileCoalGenerator", "Heat comparator")),
            Map.entry("electrodynamics:combustionchamber", new Device("electrodynamics.common.tile.electricitygrid.generators.TileCombustionChamber", "Running comparator")),
            Map.entry("electrodynamics:electricpump", new Device("electrodynamics.common.tile.pipelines.fluid.TileElectricPump", "Generating comparator")),
            Map.entry("electrodynamics:coolantresavoir", new Device("electrodynamics.common.tile.machines.quarry.TileCoolantResavoir", "Coolant comparator")),
            Map.entry("electrodynamics:chemicalcrystallizer", new Device("electrodynamics.common.tile.machines.TileChemicalCrystallizer", "Native comparator")),
            Map.entry("electrodynamics:chemicalmixer", new Device("electrodynamics.common.tile.machines.TileChemicalMixer", "Native comparator")),
            Map.entry("electrodynamics:electrolyticseparator", new Device("electrodynamics.common.tile.machines.TileElectrolyticSeparator", "Native comparator")),
            Map.entry("electrodynamics:energizedalloyer", new Device("electrodynamics.common.tile.machines.TileEnergizedAlloyer", "Native comparator")),
            Map.entry("electrodynamics:fermentationplant", new Device("electrodynamics.common.tile.machines.TileFermentationPlant", "Native comparator")));
    private static final ClassValue<Optional<Method>> METHODS = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            if (DEVICES.values().stream().noneMatch(device -> device.owner().equals(type.getName()))) return Optional.empty();
            try {
                Method method = type.getMethod("getComparatorSignal", Level.class);
                return method.getReturnType() == int.class ? Optional.of(method) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.isLoaded(pos)) return null;
        var device = DEVICES.get(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString());
        if (device == null) return null;
        var tile = level.getBlockEntity(pos);
        if (tile == null || tile.isRemoved() || tile.getLevel() != level || !pos.equals(tile.getBlockPos())
                || !device.owner().equals(tile.getClass().getName())) return null;
        var method = METHODS.get(tile.getClass());
        if (method.isEmpty()) return null;
        try {
            Object result = method.get().invoke(tile, level);
            if (!(result instanceof Integer signal) || signal < 0 || signal > 15) return null;
            return device.label() + " " + signal + "/15";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
