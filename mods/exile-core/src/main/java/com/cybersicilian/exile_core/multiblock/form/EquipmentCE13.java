package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional CelesTech 0.1.10 read-only diagnostics for an already authenticated UI.
 * Call at the native controller position; this method never loads a chunk. */
public final class EquipmentCE13 {
    private EquipmentCE13() {}

    private static final ClassValue<Methods> METHODS = new ClassValue<>() {
        @Override protected Methods computeValue(Class<?> type) {
            try {
                String name = type.getName();
                Method formed = type.getMethod("isFormado");
                return switch (name) {
                    case "com.crist.celestech.silla.SillaCirugiaBE" ->
                        new Methods(formed, type.getMethod("estado"), null);
                    case "com.crist.celestech.termoelectrico.GeneradorTermoBE" ->
                        new Methods(formed, type.getMethod("ardiendo"), type.getMethod("produccion"));
                    case "com.crist.celestech.meteorito.AntenaRastreoBE" ->
                        new Methods(formed, type.getMethod("escaneando"), null);
                    default -> new Methods(null, null, null);
                };
            } catch (ReflectiveOperationException | SecurityException e) {
                return new Methods(null, null, null);
            }
        }
    };
    private record Methods(Method formed, Method state, Method value) {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) return null;
        String expected = switch (id) {
            case "celestech:surgery_chair" -> "com.crist.celestech.silla.SillaCirugiaBE";
            case "celestech:thermoelectric_generator" -> "com.crist.celestech.termoelectrico.GeneradorTermoBE";
            case "celestech:tracking_antenna" -> "com.crist.celestech.meteorito.AntenaRastreoBE";
            default -> "";
        };
        if (!be.getClass().getName().equals(expected)) return null;
        Methods methods = METHODS.get(be.getClass());
        if (methods.formed() == null || methods.state() == null) return null;
        try {
            if (!Boolean.TRUE.equals(methods.formed().invoke(be))) return "Structure incomplete";
            Object state = methods.state().invoke(be);
            return switch (id) {
                case "celestech:surgery_chair" -> state instanceof Enum<?> e ? switch (e.name()) {
                    case "REPOSO" -> "Chair idle";
                    case "ARRANCANDO" -> "Chair starting";
                    case "FUNCIONANDO" -> "Chair operating";
                    case "APAGANDO" -> "Chair stopping";
                    default -> null;
                } : null;
                case "celestech:thermoelectric_generator" -> {
                    Object value = methods.value().invoke(be);
                    yield state instanceof Boolean burning && value instanceof Number n
                            ? (burning ? "Generating " + EnergyUnits.watts(n.intValue()) : "Not generating") : null;
                }
                case "celestech:tracking_antenna" -> state instanceof Boolean scanning
                        ? (scanning ? "Scanning" : "Not scanning") : null;
                default -> null;
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }
}
