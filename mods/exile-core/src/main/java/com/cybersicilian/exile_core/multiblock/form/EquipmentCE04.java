package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Read-only native controller readings. The caller authenticates the diagnostic UI. */
public final class EquipmentCE04 {
    private EquipmentCE04() {}

    private record Access(Method first, Method second, Method third) {}
    private static final ClassValue<Optional<Access>> ACCESS = new ClassValue<>() {
        @Override protected Optional<Access> computeValue(Class<?> type) {
            try {
                return switch (type.getName()) {
                    case "com.crist.celestech.aire.TomaAireBE" -> Optional.of(new Access(
                            type.getMethod("trabaja"), type.getMethod("deposito"), null));
                    case "com.crist.celestech.cargador.CargadorBE" -> Optional.of(new Access(
                            type.getMethod("fase"), type.getMethod("nivelEnergia"), null));
                    case "com.crist.celestech.colector.ColectorOscuraBE" -> Optional.of(new Access(
                            type.getMethod("fase"), type.getMethod("avance"), type.getMethod("salidaLlena")));
                    default -> Optional.empty();
                };
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    /** Root positions only; side is reserved for the caller's contact contract. Null means unavailable. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.isLoaded(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String expected = switch (id) {
            case "celestech:air_intake" -> "com.crist.celestech.aire.TomaAireBE";
            case "celestech:charger" -> "com.crist.celestech.cargador.CargadorBE";
            case "celestech:dark_matter_collector" -> "com.crist.celestech.colector.ColectorOscuraBE";
            default -> null;
        };
        if (expected == null) return null;
        Object be = level.getBlockEntity(at);
        if (be == null || !be.getClass().getName().equals(expected)) return null;
        Optional<Access> access = ACCESS.get(be.getClass());
        if (access.isEmpty()) return null;
        try {
            Access a = access.get();
            Object first = a.first().invoke(be), second = a.second().invoke(be);
            if (id.equals("celestech:air_intake") && first instanceof Boolean active && second instanceof FluidTank tank)
                return "Air intake: " + (active ? "working" : "idle") + " • air " + tank.getFluidAmount() + "/" + tank.getCapacity() + " mB";
            if (id.equals("celestech:charger") && first instanceof Enum<?> phase && second instanceof Float charge && Float.isFinite(charge))
                return "Charger: " + phase.name().toLowerCase(Locale.ROOT) + " • energy " + Math.round(charge * 100) + "%";
            if (id.equals("celestech:dark_matter_collector") && first instanceof Enum<?> phase && second instanceof Float progress && Float.isFinite(progress)) {
                Object full = a.third().invoke(be);
                if (full instanceof Boolean outputFull)
                    return "Collector: " + phase.name().toLowerCase(Locale.ROOT) + " • progress " + Math.round(progress * 100) + "%" + (outputFull ? " • output full" : "");
            }
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
        return null;
    }
}
