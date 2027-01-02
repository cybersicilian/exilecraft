package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only optional diagnostics. The caller owns authorization and polling. */
public final class EquipmentOR08 {
    private EquipmentOR08() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String expected = switch (id) {
            case "oritech:laser_mirror" -> "rearth.oritech.block.entity.laser.LaserMirrorBlockEntity";
            case "oritech:laser_receiver" -> "rearth.oritech.block.entity.laser.LaserReceiverBlockEntity";
            case "oritech:lava_generator_block" -> "rearth.oritech.block.entity.generators.LavaGeneratorEntity";
            case "oritech:particle_collector_block" -> "rearth.oritech.block.entity.accelerator.ParticleCollectorBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        try {
            return switch (id) {
                case "oritech:laser_mirror" -> {
                    String powered = property(state, "powered");
                    String face = property(state, "true".equals(powered) ? "switched" : "facing");
                    yield powered == null || face == null ? null : "Beam outlet: " + face + "; signal: " + (powered.equals("true") ? "on" : "off");
                }
                case "oritech:laser_receiver" -> {
                    Object amount = entity.getClass().getMethod("getStored").invoke(entity);
                    yield amount instanceof Long ? "Receiver energy: " + com.cybersicilian.exile.rules.units.EnergyUnits.joules((Long)amount) : null;
                }
                case "oritech:lava_generator_block", "oritech:particle_collector_block" -> {
                    Object storage = entity.getClass().getMethod("getEnergyStorage", Direction.class).invoke(entity, side);
                    Class<?> api = Class.forName("rearth.oritech.api.energy.EnergyApi$EnergyStorage");
                    Object amount = api.getMethod("getAmount").invoke(storage);
                    Object capacity = api.getMethod("getCapacity").invoke(storage);
                    if (!(amount instanceof Long) || !(capacity instanceof Long)) yield null;
                    String stateText = id.equals("oritech:lava_generator_block") ? property(state, "machine_assembled") : property(state, "facing");
                    if (stateText == null) yield null;
                    yield (id.equals("oritech:lava_generator_block") ? "Assembled: " : "Collector facing: ") + stateText + "; energy: " + GaugeScale.energy(amount,capacity);
                }
                default -> null;
            };
        } catch (ReflectiveOperationException | SecurityException | LinkageError | NullPointerException e) {
            return null;
        }
    }

    private static String property(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) return state.getValue(property).toString();
        }
        return null;
    }
}
