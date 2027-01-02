package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional, read-only Oritech diagnostics; caller owns authorization and polling. */
public final class EquipmentOR09 {
    private EquipmentOR09() {}

    /** Read the loaded controller only; side is reserved for the caller's contract. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String expected = switch (id) {
            case "oritech:power_pole_block" -> "rearth.oritech.block.entity.interaction.PowerPoleEntity";
            case "oritech:powered_furnace_block" -> "rearth.oritech.block.entity.processing.PoweredFurnaceBlockEntity";
            case "oritech:pulverizer_block" -> "rearth.oritech.block.entity.processing.PulverizerBlockEntity";
            case "oritech:pump_block" -> "rearth.oritech.block.entity.interaction.PumpBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        try {
            if (id.equals("oritech:power_pole_block")) {
                Object connections = entity.getClass().getMethod("getConnections").invoke(entity);
                return connections instanceof Set<?> links ? "Pole connections: " + links.size() : null;
            }
            if (id.equals("oritech:pump_block")) {
                Object energy = storage(entity, "getEnergyStorage",side);
                Object fluid = storage(entity, "getFluidStorage",side);
                Long energyAmount = number(energy, "getAmount"), energyCapacity = number(energy, "getCapacity");
                Long fluidAmount = number(fluid, "getAmount"), fluidCapacity = number(fluid, "getCapacity");
                if (energyAmount == null || energyCapacity == null || fluidAmount == null || fluidCapacity == null) return null;
                return "Energy: " + GaugeScale.energy(energyAmount,energyCapacity) + "; fluid: " + GaugeScale.tank(fluidAmount,fluidCapacity)
                        + "; signal input: " + level.getBestNeighborSignal(at);
            }
            Object progress = field(entity, "progress");
            Object energy = field(entity, "energyStorage");
            Object amount = field(energy, "amount"), capacity = field(energy, "capacity");
            if (!(progress instanceof Integer ticks) || !(amount instanceof Long stored) || !(capacity instanceof Long max)) return null;
            boolean recent = (boolean) entity.getClass().getMethod("isActivelyWorking").invoke(entity);
            float speed = (float) entity.getClass().getMethod("getSpeedMultiplier").invoke(entity);
            float efficiency = (float) entity.getClass().getMethod("getEfficiencyMultiplier").invoke(entity);
            String formation = "";
            if (id.equals("oritech:powered_furnace_block")) {
                boolean assembled = (boolean) entity.getClass()
                        .getMethod("isActive", net.minecraft.world.level.block.state.BlockState.class)
                        .invoke(entity, level.getBlockState(at));
                formation = assembled ? "; assembled" : "; unassembled";
            }
            return "Progress: " + ticks + " ticks; energy: " + GaugeScale.energy(stored,max)
                    + formation + (recent ? "; worked recently" : "; no recent work")
                    + "; duration multiplier: " + speed + "; efficiency multiplier: " + efficiency;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        if (target == null) throw new NoSuchFieldException(name);
        Field field = target.getClass().getField(name);
        return field.get(target);
    }

    private static Object storage(Object entity, String name,Direction side) throws ReflectiveOperationException {
        Method method = entity.getClass().getMethod(name, Direction.class);
        return method.invoke(entity, side);
    }

    private static Long number(Object target, String method) throws ReflectiveOperationException {
        if (target == null) return null;
        Object value = target.getClass().getMethod(method).invoke(target);
        return value instanceof Long n ? n : null;
    }
}
