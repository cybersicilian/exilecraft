package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional, server-side, read-only CelesTech diagnostics. The caller authenticates access. */
public final class EquipmentCE12 {
    private EquipmentCE12() {}

    private record Spec(String type, String state, String number, String label) {}
    private static final Map<String, Spec> SPECS = Map.of(
        "celestech:solar_panel", new Spec("com.crist.celestech.solar.PanelSolarBE", "estado", "produccion", "power"),
        "celestech:star_radar", new Spec("com.crist.celestech.radar.RadarBE", "estado", "pausa", "pause code"),
        "celestech:stellar_cannon", new Spec("com.crist.celestech.canon.CanonBE", "estado", "pausa", "pause code"),
        "celestech:structure_loader", new Spec("com.crist.celestech.ensamblador.CargadorEstructurasBE", "trabajando", "progresoTicks", "progress ticks")
    );

    /** Root only; never resolves a part, loads chunks, calls controls, or changes native state. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        Spec spec = SPECS.get(id);
        if (spec == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(spec.type())) return null;
        try {
            Method state = entity.getClass().getMethod(spec.state());
            Method number = entity.getClass().getMethod(spec.number());
            Object s = state.invoke(entity);
            Object n = number.invoke(entity);
            if (!(s instanceof Enum<?> || s instanceof Boolean) || !(n instanceof Integer)) return null;
            String status = s instanceof Enum<?> e ? e.name() : ((Boolean) s ? "working" : "idle");
            return status + " · " + ("power".equals(spec.label()) ? EnergyUnits.watts((Integer)n) : n + " " + spec.label());
        } catch (ReflectiveOperationException | SecurityException e) {
            return null;
        }
    }
}
