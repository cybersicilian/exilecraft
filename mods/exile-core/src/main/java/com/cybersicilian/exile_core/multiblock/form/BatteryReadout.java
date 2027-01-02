package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Read only the targeted face of a pinned battery. The caller enforces read rights. */
public final class BatteryReadout {
    private BatteryReadout() {}
    private static final String BASE = "electrodynamics.common.tile.electricitygrid.batteries.";
    private static final Map<String, String> OWNERS = Map.of(
            "electrodynamics:batterybox", BASE + "TileBatteryBox",
            "electrodynamics:lithiumbatterybox", BASE + "TileLithiumBatteryBox",
            "electrodynamics:carbynebatterybox", BASE + "TileCarbyneBatteryBox");

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        String owner = OWNERS.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if (owner == null) return null;
        var tile = level.getBlockEntity(pos);
        if (tile == null || tile.isRemoved() || tile.getLevel() != level || !pos.equals(tile.getBlockPos())
                || state != tile.getBlockState() || !owner.equals(tile.getClass().getName())) return null;
        var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        if (energy == null) return null;
        int stored = energy.getEnergyStored(), capacity = energy.getMaxEnergyStored();
        if (stored < 0 || capacity <= 0 || stored > capacity) return null;
        return format(stored, capacity);
    }

    static String format(int stored, int capacity) {
        return "Energy " + GaugeScale.energy((long) stored * EnergyUnits.JOULES_PER_FE,
                (long) capacity * EnergyUnits.JOULES_PER_FE);
    }
}
