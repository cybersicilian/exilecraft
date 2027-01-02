package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only diagnostics for the pinned CelesTech controllers; the native machine owns all work. */
public final class EquipmentCE03 {
    private EquipmentCE03() {}

    private record Access(Method formed, Method state, Method a, Method b, Method c) {}
    private static final ClassValue<Access> ACCESS = new ClassValue<>() {
        @Override protected Access computeValue(Class<?> type) {
            try {
                Method formed = type.getMethod("isFormado");
                return switch (type.getName()) {
                    case "com.crist.celestech.astillero.AstilleroBE" -> new Access(formed,
                        type.getMethod("motivo"), type.getMethod("progresoTicks"),
                        type.getMethod("totalTicks"), type.getMethod("pendientes"));
                    case "com.crist.celestech.fabricador.FabricadorBE" -> new Access(formed,
                        type.getMethod("trabajando"), type.getMethod("pausado"),
                        type.getMethod("paso"), type.getMethod("etapa"));
                    case "com.crist.celestech.supernova.CamaraSupernovaBE" -> new Access(formed,
                        type.getMethod("estado"), type.getMethod("carga"), null, null);
                    default -> new Access(null, null, null, null, null);
                };
            } catch (ReflectiveOperationException | SecurityException e) {
                return new Access(null, null, null, null, null);
            }
        }
    };

    /** Called only after the diagnostic UI authenticates its viewer. Never loads chunks. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.isLoaded(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String expected = switch (id) {
            case "celestech:rocket_shipyard" -> "com.crist.celestech.astillero.AstilleroBE";
            case "celestech:stellar_fabricator" -> "com.crist.celestech.fabricador.FabricadorBE";
            case "celestech:supernova_chamber" -> "com.crist.celestech.supernova.CamaraSupernovaBE";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity be = level.getBlockEntity(at);
        if (be == null || be.isRemoved() || !be.getClass().getName().equals(expected)) return null;
        Access access = ACCESS.get(be.getClass());
        if (access.formed() == null) return null;
        try {
            if (!Boolean.TRUE.equals(access.formed().invoke(be))) return "Structure incomplete";
            return switch (id) {
                case "celestech:rocket_shipyard" -> "Shipyard: " + shipyardState(access.state().invoke(be))
                    + "; progress " + access.a().invoke(be) + "/" + access.b().invoke(be)
                    + " ticks; queued " + access.c().invoke(be);
                case "celestech:stellar_fabricator" -> "Fabricator: "
                    + (Boolean.TRUE.equals(access.a().invoke(be)) ? "paused" :
                       Boolean.TRUE.equals(access.state().invoke(be)) ? "working" : "idle")
                    + "; step " + access.b().invoke(be) + "; tier " + access.c().invoke(be);
                case "celestech:supernova_chamber" -> "Chamber: " + chamberState(access.state().invoke(be))
                    + "; charge " + EnergyUnits.joules(((Number) access.a().invoke(be)).longValue());
                default -> null;
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static String shipyardState(Object value) {
        if (!(value instanceof Enum<?> state)) return "unknown";
        return switch (state.name()) {
            case "LISTA" -> "ready";
            case "FABRICANDO" -> "building";
            case "SIN_ENERGIA" -> "no energy";
            case "FALTAN_MATERIALES" -> "missing materials";
            case "SALIDA_LLENA" -> "output full";
            case "ESTRUCTURA_INCOMPLETA" -> "structure incomplete";
            case "SIN_RECETA" -> "no recipe";
            case "TIER_INSUFICIENTE" -> "tier too low";
            default -> "unknown";
        };
    }

    private static String chamberState(Object value) {
        if (!(value instanceof Enum<?> state)) return "unknown";
        return switch (state.name()) {
            case "INACTIVA" -> "idle";
            case "CARGANDO" -> "charging";
            case "SELLANDO" -> "sealing";
            case "COLAPSO" -> "collapse";
            case "ESTALLIDO" -> "burst";
            case "ABRIENDO" -> "opening";
            default -> "unknown";
        };
    }
}
