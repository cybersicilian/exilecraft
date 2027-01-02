package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Read-only diagnostics for the four assigned CelesTech gas tanks. */
public final class EquipmentCE07 {
    private EquipmentCE07() {}

    /** Call only after diagnostic access has been authorized. Null means unavailable or unsupported. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (!level.hasChunkAt(at) || level.getBlockEntity(at) == null) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        if (!id.equals("celestech:gas_tank_1") && !id.equals("celestech:gas_tank_2")
                && !id.equals("celestech:gas_tank_3") && !id.equals("celestech:gas_tank_4")) return null;
        return CelesTankReading.read(level, at, side, "Gas");
    }
}
