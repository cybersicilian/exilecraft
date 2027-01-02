package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only native status for an authenticated diagnostic caller. No chunk loads or transfers. */
public final class EquipmentCE10 {
    private EquipmentCE10() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        BlockEntity be = level.getBlockEntity(at);
        if (be == null || be.isRemoved()) return null;
        String type = be.getClass().getName();
        try {
            return switch (id) {
                case "celestech:matter_compactor" -> type.equals("com.crist.celestech.compactador.CompactadorBE")
                        ? "Compactor: " + active(be) + "; input " + number(be, "cosasDentro").intValue()
                            + "; cycle " + number(be, "progreso").intValue() + "/" + number(be, "ticksCiclo").intValue()
                            + (flag(be, "salidaLlena") ? "; output full" : "") : null;
                case "celestech:matter_injector" -> type.equals("com.crist.celestech.inyector.InyectorBE")
                        ? "Injector: " + active(be) + "; matter " + number(be, "materia").intValue() : null;
                case "celestech:nebula_condenser" -> type.equals("com.crist.celestech.condensador.CondensadorBE")
                        ? "Condenser: " + active(be) + "; condensation " + percent(be) + "%" : null;
                default -> null;
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) {
            return null;
        }
    }

    private static Object get(BlockEntity be, String name) throws ReflectiveOperationException {
        Method method = be.getClass().getMethod(name);
        return method.invoke(be);
    }
    private static boolean flag(BlockEntity be, String name) throws ReflectiveOperationException {
        return (Boolean) get(be, name);
    }
    private static Number number(BlockEntity be, String name) throws ReflectiveOperationException {
        return (Number) get(be, name);
    }
    private static String active(BlockEntity be) throws ReflectiveOperationException {
        return flag(be, "trabajando") ? "working" : "not working";
    }
    private static int percent(BlockEntity be) throws ReflectiveOperationException {
        float value = number(be, "progresoCondensado").floatValue();
        if (!Float.isFinite(value)) throw new IllegalStateException("Non-finite progress");
        return Math.round(Math.max(0f, Math.min(1f, value)) * 100f);
    }
}
