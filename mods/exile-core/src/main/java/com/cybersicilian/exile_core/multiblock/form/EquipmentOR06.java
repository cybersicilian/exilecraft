package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only, root-only diagnostics for the pinned Oritech machines. The caller owns access control. */
public final class EquipmentOR06 {
    private EquipmentOR06() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String expected = switch (id) {
            case "oritech:enchantment_catalyst_block" -> "rearth.oritech.block.entity.arcane.EnchantmentCatalystBlockEntity";
            case "oritech:foundry_block" -> "rearth.oritech.block.entity.processing.FoundryBlockEntity";
            case "oritech:fragment_forge_block" -> "rearth.oritech.block.entity.processing.FragmentForgeBlockEntity";
            case "oritech:fuel_generator_block" -> "rearth.oritech.block.entity.generators.FuelGeneratorEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        try {
            Class<?> type = entity.getClass();
            if (id.equals("oritech:enchantment_catalyst_block")) {
                int souls = type.getField("collectedSouls").getInt(entity);
                int capacity = type.getField("maxSouls").getInt(entity);
                return "Souls: " + souls + " / " + capacity;
            }
            Object energy = type.getField("energyStorage").get(entity);
            long stored = (long) energy.getClass().getMethod("getAmount").invoke(energy);
            long capacity = (long) energy.getClass().getMethod("getCapacity").invoke(energy);
            int progress = type.getField("progress").getInt(entity);
            boolean recent = (boolean) type.getMethod("isActivelyWorking").invoke(entity);
            if (id.equals("oritech:foundry_block") || id.equals("oritech:fragment_forge_block")) {
                boolean assembled = (boolean) type.getMethod("isActive", net.minecraft.world.level.block.state.BlockState.class)
                        .invoke(entity, level.getBlockState(at));
                float speed = (float) type.getMethod("getSpeedMultiplier").invoke(entity);
                float efficiency = (float) type.getMethod("getEfficiencyMultiplier").invoke(entity);
                return "Energy: " + GaugeScale.energy(stored, capacity) + " | Progress: " + progress
                        + " ticks | " + (assembled ? "Assembled" : "Unassembled")
                        + " | " + (recent ? "Worked recently" : "No recent work")
                        + " | Duration multiplier: " + speed + " | Efficiency multiplier: " + efficiency;
            }
            String progressLabel = id.equals("oritech:fuel_generator_block") ? "Burn remaining: " : "Progress: ";
            return "Energy: " + GaugeScale.energy(stored,capacity) + " | " + progressLabel + progress
                    + " ticks | " + (recent ? "Worked recently" : "No recent work");
        } catch (ReflectiveOperationException | RuntimeException incompatible) {
            return null;
        }
    }
}
