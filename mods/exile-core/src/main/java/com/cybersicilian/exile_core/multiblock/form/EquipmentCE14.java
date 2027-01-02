package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Read-only readings for an authenticated diagnostic caller; native pumping remains authoritative. */
public final class EquipmentCE14 {
    private EquipmentCE14() {}

    private record Access(Method state, Method source, Method tanks) {}
    private static final ClassValue<Optional<Access>> ACCESS = new ClassValue<>() {
        @Override protected Optional<Access> computeValue(Class<?> type) {
            if (!type.getName().equals("com.crist.celestech.bomba.BombaAguaBE")) return Optional.empty();
            try {
                return Optional.of(new Access(type.getMethod("estado"), type.getMethod("hayAgua"),
                        type.getMethod("tanques")));
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    /** Reads only a loaded controller root. The contact side is reserved for the caller. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.isLoaded(at)) return null;
        if (!"celestech:water_pump".equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString())) return null;
        Object be = level.getBlockEntity(at);
        if (be == null) return null;
        Optional<Access> access = ACCESS.get(be.getClass());
        if (access.isEmpty()) return null;
        try {
            Access a = access.get();
            Object state = a.state().invoke(be), source = a.source().invoke(be), tanks = a.tanks().invoke(be);
            if (!(state instanceof Integer status) || !(source instanceof Boolean found)
                    || !(tanks instanceof FluidTank[] fluid) || fluid.length != 1 || fluid[0] == null) return null;
            return "Water pump: " + (status == 1 ? "pumping" : "not pumping")
                    + " • " + (found ? "source located" : "no source located")
                    + " • water " + fluid[0].getFluidAmount() + "/" + fluid[0].getCapacity() + " mB";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
