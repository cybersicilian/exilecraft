package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional CelesTech readout. The caller must authorize the diagnostic viewer. */
public final class EquipmentCE11 {
    private EquipmentCE11() {}

    /** Reads only the loaded pulverizer controller; never resolves or loads a remote part. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        if (!"celestech:resonant_pulverizer".equals(
                BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString())) return null;
        BlockEntity be = level.getBlockEntity(at);
        if (be == null || !be.getClass().getName().equals("com.crist.celestech.procesado.ProcesadoBE")) return null;
        try {
            Class<?> type = be.getClass();
            Object formed = type.getMethod("isFormado").invoke(be);
            Object state = type.getMethod("estado").invoke(be);
            Object pause = type.getMethod("pausa").invoke(be);
            if (!(formed instanceof Boolean) || !(state instanceof Enum<?>) || !(pause instanceof Integer)) return null;
            if (!((Boolean) formed)) return "Pulverizer: unformed";
            String phase = switch (((Enum<?>) state).name()) {
                case "REPOSO" -> "idle";
                case "ARRANQUE" -> "starting";
                case "FUNCIONANDO" -> "running";
                case "APAGADO" -> "stopping";
                default -> null;
            };
            if (phase == null) return null;
            String reason = switch ((Integer) pause) {
                case 0 -> "";
                case 1 -> "; no input";
                case 2 -> "; insufficient power";
                case 3 -> "; output full";
                case 4 -> "; preheating";
                case 5 -> "; overload";
                case 6 -> "; switched off";
                default -> "; pause reason unknown";
            };
            return "Pulverizer animation: " + phase + reason;
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }
}
