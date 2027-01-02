package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only snapshot. The caller owns authentication, rate limiting and display. */
public final class EquipmentOR13 {
    private EquipmentOR13() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String type = switch (id) {
            case "oritech:fertilizer_block" -> "rearth.oritech.block.entity.interaction.FertilizerBlockEntity";
            case "oritech:placer_block" -> "rearth.oritech.block.entity.interaction.PlacerBlockEntity";
            default -> null;
        };
        if (type == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(type)) return null;
        try {
            Class<?> cls = entity.getClass();
            Object energy = cls.getField("energyStorage").get(entity);
            long amount = energy.getClass().getField("amount").getLong(energy);
            long capacity = energy.getClass().getField("capacity").getLong(energy);
            Object value = cls.getField("inventory").get(entity);
            if (!(value instanceof Container inventory) || inventory.getContainerSize() < 1) return null;
            Object min = cls.getMethod("getAreaMin").invoke(entity);
            Object max = cls.getMethod("getAreaMax").invoke(entity);
            boolean disabled = cls.getField("disabledViaRedstone").getBoolean(entity);
            String label = id.equals("oritech:fertilizer_block") ? "Fertilizer" : "Placer";
            String frame = min == null || max == null ? "frame not configured" : "frame bounds stored";
            String phase = min == null || max == null ? "" : (Boolean.TRUE.equals(cls.getMethod("isMoving").invoke(entity)) ? "; phase: moving" : "; phase: working or waiting");
            return label + "; " + frame + phase + "; signal interlock • disabled: " + disabled
                    + "; energy: " + GaugeScale.energy(amount,capacity)
                    + "; input: " + (inventory.getItem(0).isEmpty() ? "empty" : "occupied");
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }
}
