package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Optional, read-only Oritech diagnostics; the caller owns authorization and polling. */
public final class EquipmentOR07 {
    private EquipmentOR07() {}

    /** Only reads a loaded root; side is reserved for the caller's contract. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String expected = switch (id) {
            case "oritech:hangar_door" -> "rearth.oritech.block.entity.decorative.HangarDoorBlockEntity";
            case "oritech:item_filter_block" -> "rearth.oritech.block.entity.pipes.ItemFilterBlockEntity";
            case "oritech:large_storage_block" -> "rearth.oritech.block.entity.storage.LargeStorageBlockEntity";
            case "oritech:laser_arm_block" -> "rearth.oritech.block.entity.interaction.LaserArmBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        try {
            return switch (id) {
                case "oritech:hangar_door" -> {
                    String open = property(state, "open");
                    String facing = property(state, "facing");
                    yield open == null || facing == null ? null : "Door: " + (open.equals("true") ? "open" : "closed") + "; surface: " + facing;
                }
                case "oritech:item_filter_block" -> {
                    String target = property(state, "target_dir");
                    Object settings = entity.getClass().getMethod("getFilterSettings").invoke(entity);
                    Object whitelist = settings.getClass().getMethod("useWhitelist").invoke(settings);
                    if (target == null || !(whitelist instanceof Boolean allowed)) yield null;
                    yield "Filter: " + (allowed ? "allow list" : "block list") + "; output: " + target;
                }
                case "oritech:large_storage_block" -> {
                    String assembled = property(state, "machine_assembled");
                    Object storage = entity.getClass().getField("energyStorage").get(entity);
                    Object amount = storage.getClass().getField("amount").get(storage);
                    Object capacity = storage.getClass().getField("capacity").get(storage);
                    if (assembled == null || !(amount instanceof Long) || !(capacity instanceof Long)) yield null;
                    yield (assembled.equals("true") ? "Assembled" : "Unassembled") + "; energy: " + GaugeScale.energy(amount,capacity);
                }
                case "oritech:laser_arm_block" -> {
                    String assembled = property(state, "machine_assembled");
                    if (assembled == null) yield null;
                    var store=entity.getClass().getMethod("getEnergyStorage",Direction.class).invoke(entity,side);
                    String status="Laser arm: "+(assembled.equals("true") ? "assembled":"unassembled");
                    if (store!=null) {
                        var api=Class.forName("rearth.oritech.api.energy.EnergyApi$EnergyStorage");
                        status+=" • "+GaugeScale.energy(api.getMethod("getAmount").invoke(store),
                                api.getMethod("getCapacity").invoke(store));
                    }
                    yield status;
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
