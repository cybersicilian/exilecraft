package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;

/** Read-only snapshot; the caller owns authorization, rate limiting and presentation. */
public final class EquipmentOR12 {
    private EquipmentOR12() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String type = switch (id) {
            case "oritech:charger_block" -> "rearth.oritech.block.entity.interaction.ChargerBlockEntity";
            case "oritech:creative_storage_block" -> "rearth.oritech.block.entity.storage.CreativeStorageBlockEntity";
            case "oritech:creative_tank_block" -> "rearth.oritech.block.entity.storage.SmallTankEntity";
            case "oritech:enchanter_block" -> "rearth.oritech.block.entity.arcane.EnchanterBlockEntity";
            default -> null;
        };
        if (type == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(type)) return null;
        try {
            if (id.equals("oritech:creative_tank_block")) {
                if (!entity.getClass().getField("isCreative").getBoolean(entity)) return null;
                return "Creative tank; " + fluid(entity.getClass().getField("fluidStorage").get(entity));
            }
            if (id.equals("oritech:creative_storage_block")) {
                return "Creative energy storage; " + energy(entity.getClass().getField("energyStorage").get(entity));
            }
            Object storage = entity.getClass().getMethod("getEnergyStorage", Direction.class).invoke(entity, side);
            Object value = entity.getClass().getField("inventory").get(entity);
            if (!(value instanceof Container inventory) || inventory.getContainerSize()<2) return null;
            String slots = "; input: " + (inventory.getItem(0).isEmpty() ? "empty" : "occupied")
                    + "; output: " + (inventory.getItem(1).isEmpty() ? "empty" : "occupied");
            if (id.equals("oritech:charger_block")) {
                Object tank = entity.getClass().getMethod("getFluidStorage", Direction.class).invoke(entity, side);
                return "Charger; " + energy(storage) + "; " + fluid(tank) + slots;
            }
            int progress = entity.getClass().getField("progress").getInt(entity);
            int max = entity.getClass().getField("maxProgress").getInt(entity);
            Object selection = entity.getClass().getField("selectedEnchantment").get(entity);
            if (selection == null) return null;
            return "Enchanter; " + energy(storage) + slots + "; selected: " + selection
                    + "; progress: " + progress + "/" + max;
        } catch (ReflectiveOperationException | SecurityException | LinkageError | NullPointerException e) {
            return null;
        }
    }

    private static String energy(Object storage) throws ReflectiveOperationException {
        long amount = storage.getClass().getField("amount").getLong(storage);
        long capacity = storage.getClass().getField("capacity").getLong(storage);
        return "energy: " + GaugeScale.energy(amount,capacity);
    }

    private static String fluid(Object storage) throws ReflectiveOperationException {
        Object value = storage.getClass().getMethod("getFluid").invoke(storage);
        if (!(value instanceof Fluid fluid)) throw new ReflectiveOperationException("unexpected fluid");
        long amount = ((Number) storage.getClass().getMethod("getAmount").invoke(storage)).longValue();
        long capacity = ((Number) storage.getClass().getMethod("getCapacity").invoke(storage)).longValue();
        return "fluid: " + BuiltInRegistries.FLUID.getKey(fluid) + " " + GaugeScale.tank(amount,capacity);
    }
}
