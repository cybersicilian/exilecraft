package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Optional CelesTech diagnostics. The caller authenticates and resolves the native root.
 * This class never loads chunks, transfers resources, or controls a machine. */
public final class EquipmentCE01 {
    private EquipmentCE01() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        String expected = switch (id) {
            case "celestech:cryogenizer" -> "com.crist.celestech.criogenia.CriogenizadorBE";
            case "celestech:gas_centrifuge" -> "com.crist.celestech.criogenia.CentrifugadoraBE";
            case "celestech:forge_core" -> "com.crist.celestech.forja.ForjaBE";
            case "celestech:dwarf_reactor" -> "com.crist.celestech.generador.GeneradorBE";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity root = level.getBlockEntity(at);
        if (root == null || root.isRemoved() || !root.getClass().getName().equals(expected)) return null;
        try {
            Object value = get(root, "energia");
            if (!(value instanceof IEnergyStorage energy)) return null;
            String result = "Energy " + EnergyUnits.joules(energy.getEnergyStored()) + " / " + EnergyUnits.joules(energy.getMaxEnergyStored());
            if (id.equals("celestech:gas_centrifuge")) {
                Object speed = get(root, "velocidad");
                if (speed instanceof Float f && Float.isFinite(f))
                    result += String.format(Locale.ROOT, "; rotor %.2f", f);
            } else if (id.equals("celestech:forge_core") || id.equals("celestech:dwarf_reactor")) {
                Object state = get(root, "estado");
                if (state instanceof Enum<?> e) result += "; state " + e.name().toLowerCase(Locale.ROOT).replace('_', ' ');
                if (id.equals("celestech:dwarf_reactor")) {
                    Object output = get(root, "produccion");
                    if (output instanceof Integer n) result += "; output " + EnergyUnits.watts(n);
                    result += DwarfDiagnostics.read(root);
                }
            }
            return result;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) {
            return null;
        }
    }

    private static Object get(BlockEntity root, String method) throws ReflectiveOperationException {
        Method getter = root.getClass().getMethod(method);
        return getter.invoke(root);
    }
}
