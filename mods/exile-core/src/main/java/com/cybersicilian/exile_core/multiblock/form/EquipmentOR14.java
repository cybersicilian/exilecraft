package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only optional Oritech diagnostics. The caller owns authorization and polling. */
public final class EquipmentOR14 {
    private EquipmentOR14() {}

    /** Reads only the loaded block entity; side is reserved for the caller's contract. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String expected = switch (id) {
            case "oritech:small_storage_block" -> "rearth.oritech.block.entity.storage.SmallStorageBlockEntity";
            case "oritech:small_tank_block" -> "rearth.oritech.block.entity.storage.SmallTankEntity";
            case "oritech:spawner_controller_block" -> "rearth.oritech.block.entity.arcane.SpawnerControllerBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        try {
            if (id.equals("oritech:spawner_controller_block")) {
                Object mob = field(entity, "mobNbt");
                Object cage = field(entity, "hasCage");
                Object souls = field(entity, "collectedSouls");
                Object max = field(entity, "maxSouls");
                if (!(mob instanceof CompoundTag tag) || !(cage instanceof Boolean c)
                    || !(souls instanceof Integer count) || !(max instanceof Integer capacity)) return null;
                return "Template: " + (tag.isEmpty() ? "none" : "set") + "; last cage check: "
                    + (c ? "passed" : "not passed") + "; souls: " + count + "/" + capacity;
            }
            boolean energy = id.equals("oritech:small_storage_block");
            Object storage = field(entity, energy ? "energyStorage" : "fluidStorage");
            if (storage == null) return null;
            Object amount = storage.getClass().getMethod("getAmount").invoke(storage);
            Object capacity = storage.getClass().getMethod("getCapacity").invoke(storage);
            if (!(amount instanceof Long current) || !(capacity instanceof Long max)) return null;
            return energy ? "Energy " + EnergyUnits.joules(current) + " / " + EnergyUnits.joules(max)
                    : "Fluid " + GaugeScale.tank(current,max);
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getField(name);
        return field.get(target);
    }
}
