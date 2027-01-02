package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Optional, read-only Oritech diagnostics. The caller owns authorization and polling. */
public final class EquipmentOR03 {
    private EquipmentOR03() {}

    /** Reads only the already-loaded block; side is reserved for the caller's contract. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        try {
            switch (id) {
                case "oritech:accelerator_ring": {
                    Object bend = property(state, "bent");
                    Object redstone = property(state, "redstone_state");
                    if (!(bend instanceof Integer b) || !(redstone instanceof Integer r)
                        || b < 0 || b > 2 || r < 0 || r > 3) return null;
                    return "Route: " + route(b) + "; stored signal route: "
                        + (r == 3 ? "none" : route(r));
                }
                case "oritech:accelerator_motor": {
                    BlockEntity e = entity(level, at, "rearth.oritech.block.entity.accelerator.AcceleratorMotorBlockEntity");
                    if (e == null) return null;
                    Object store = e.getClass().getMethod("getEnergyStorage", Direction.class).invoke(e, side);
                    if (store == null) return null;
                    Object amount = store.getClass().getMethod("getAmount").invoke(store);
                    Object capacity = store.getClass().getMethod("getCapacity").invoke(store);
                    if (!(amount instanceof Long) || !(capacity instanceof Long)) return null;
                    return "Laser energy: " + GaugeScale.energy(amount,capacity);
                }
                case "oritech:accelerator_sensor": {
                    BlockEntity e = entity(level, at, "rearth.oritech.block.entity.accelerator.AcceleratorSensorBlockEntity");
                    if (e == null) return null;
                    Object signal = e.getClass().getMethod("getComparatorOutput").invoke(e);
                    if (!(signal instanceof Integer n) || n < 0 || n > 15) return null;
                    return "Particle speed comparator: " + n + "/15";
                }
                case "oritech:advanced_augment_station": {
                    BlockEntity e = entity(level, at, "rearth.oritech.block.entity.augmenter.AugmentResearchStationBlockEntity");
                    Object assembled = property(state, "machine_assembled");
                    if (e == null || !(assembled instanceof Boolean b)) return null;
                    return b ? "Research station: assembled" : "Research station: unassembled";
                }
                default: return null;
            }
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }

    private static BlockEntity entity(ServerLevel level, BlockPos at, String expected) {
        BlockEntity e = level.getBlockEntity(at);
        return e != null && e.getClass().getName().equals(expected) ? e : null;
    }

    private static Object property(BlockState state, String name) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals(name)) return state.getValue(p);
        }
        return null;
    }

    private static String route(int bend) {
        return switch (bend) { case 1 -> "left"; case 2 -> "right"; default -> "straight"; };
    }
}
