package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Optional, read-only Oritech diagnostics; the caller owns authorization and polling. */
public final class EquipmentOR04 {
    private EquipmentOR04() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String expected = switch (id) {
            case "oritech:arcane_augment_station" -> "rearth.oritech.block.entity.augmenter.AugmentResearchStationBlockEntity";
            case "oritech:atomic_forge_block" -> "rearth.oritech.block.entity.processing.AtomicForgeBlockEntity";
            case "oritech:augment_application_block" -> "rearth.oritech.block.entity.augmenter.AugmentApplicationEntity";
            case "oritech:big_solar_panel_block" -> "rearth.oritech.block.entity.generators.BigSolarPanelEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        Boolean assembled = assembled(state);
        if (assembled == null) return null;
        String result = assembled ? "Assembled" : "Unassembled";
        try {
            if (id.equals("oritech:atomic_forge_block")) {
                Object storage = field(entity, "energyStorage");
                Object amount = field(storage, "amount"), capacity = field(storage, "capacity");
                if (!(amount instanceof Long energy) || !(capacity instanceof Long maximum)) return null;
                return result + "; charge: " + GaugeScale.energy(energy,maximum);
            }
            if (id.equals("oritech:augment_application_block")) {
                Object stations = field(entity, "availableStations"), research = field(entity, "researchedAugments");
                if (!(stations instanceof Map<?, ?> map) || !(research instanceof Set<?> set)) return null;
                int working = 0;
                for (Object station : map.values()) {
                    if (station == null) continue;
                    Object value = field(station, "working");
                    if (!(value instanceof Boolean busy)) return null;
                    if (busy) working++;
                }
                return result + "; cached active research: " + working + "; researched: " + set.size();
            }
            if (id.equals("oritech:big_solar_panel_block")) {
                int sky = level.getBrightness(LightLayer.SKY, at);
                Object producing = entity.getClass().getMethod("isProducing").invoke(entity);
                Object storage = entity.getClass().getMethod("getEnergyStorage", Direction.class).invoke(entity, side);
                Class<?> api = Class.forName("rearth.oritech.api.energy.EnergyApi$EnergyStorage");
                Object amount = api.getMethod("getAmount").invoke(storage);
                Object capacity = api.getMethod("getCapacity").invoke(storage);
                if (!(producing instanceof Boolean ready) || !(amount instanceof Long) || !(capacity instanceof Long)) return null;
                return result + "; sky light: " + sky + "; " + (level.isNight() ? "night" : "day")
                        + "; " + (ready ? "Production conditions met" : "Production conditions not met")
                        + "; stored: " + GaugeScale.energy(amount, capacity);
            }
            return result + "; research station";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        if (target == null) throw new NoSuchFieldException(name);
        Field field = target.getClass().getField(name);
        return field.get(target);
    }

    private static Boolean assembled(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("machine_assembled")) {
                Comparable<?> value = state.getValue(property);
                return value instanceof Boolean result ? result : null;
            }
        }
        return null;
    }
}
