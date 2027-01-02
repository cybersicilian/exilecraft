package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Optional, read-only diagnostics for the tier-five CelesTech gas tank. */
public final class EquipmentCE08 {
    private EquipmentCE08() {}

    /** Returns null for unsupported, unloaded, or inaccessible equipment. The caller owns authentication. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        String id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString();
        if (!id.equals("celestech:gas_tank_5")) return null;
        if (level.getBlockEntity(at) == null) return null;
        return CelesTankReading.read(level, at, side, "Gas");
    }
}
