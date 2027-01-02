package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Optional, read-only diagnostics at a loaded native controller or tank root.
 * The caller must authenticate the viewer and pass the actual queried face. */
public final class EquipmentCE05 {
    private EquipmentCE05() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (!level.hasChunkAt(at) || level.getBlockEntity(at) == null) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        return switch (id) {
            case "celestech:drone_hangar", "celestech:energy_bank" -> {
                var port = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
                if (port == null || port.getMaxEnergyStored() <= 0) yield null;
                yield "Energy: " + EnergyUnits.joules(port.getEnergyStored()) + " / " + EnergyUnits.joules(port.getMaxEnergyStored());
            }
            case "celestech:fluid_tank_1", "celestech:fluid_tank_2" -> {
                yield CelesTankReading.read(level, at, side, "Fluid");
            }
            default -> null;
        };
    }
}
