package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only optional diagnostics for the native CelesTech implant table tiers I–V. */
public final class EquipmentCE09 {
    private static final String NATIVE_BE = "com.crist.celestech.implantes.mesa.MesaImplantesBE";
    private EquipmentCE09() {}

    /** The caller must authenticate; at must be the loaded controller, not a member block. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        int tier = switch (id) {
            case "celestech:implant_table" -> 1;
            case "celestech:implant_table_2" -> 2;
            case "celestech:implant_table_3" -> 3;
            case "celestech:implant_table_4" -> 4;
            case "celestech:implant_table_5" -> 5;
            default -> 0;
        };
        if (tier == 0) return null;
        BlockEntity be = level.getBlockEntity(at);
        if (be == null || !be.getClass().getName().equals(NATIVE_BE)) return null;
        try {
            Class<?> type = be.getClass();
            Object nativeTier = type.getMethod("nivel").invoke(be);
            Object formed = type.getMethod("isFormado").invoke(be);
            Object crafting = type.getMethod("fabricando").invoke(be);
            Object state = type.getMethod("estado").invoke(be);
            if (!(nativeTier instanceof Integer n) || n != tier || !(formed instanceof Boolean f)
                    || !(crafting instanceof Boolean c) || !(state instanceof Enum<?> s)) return null;
            String phase = switch (s.name()) {
                case "REPOSO" -> "idle";
                case "ARRANCANDO" -> "starting";
                case "FUNCIONANDO" -> "running";
                case "APAGANDO" -> "stopping";
                default -> null;
            };
            if (phase == null) return null;
            return "Implant table tier " + tier + " · " + (f ? "formed" : "unformed")
                    + " · " + phase + " · " + (c ? "job present" : "no job");
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }
}
