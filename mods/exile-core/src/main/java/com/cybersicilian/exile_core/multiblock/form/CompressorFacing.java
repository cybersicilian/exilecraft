package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Passive orientation only. The compressor's own menu remains the authority for side configuration. */
final class CompressorFacing {
    private CompressorFacing() {}

    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!"avaritia".equals(id.getNamespace())) return null;
        switch (id.getPath()) {
            case "neutron_compressor", "dense_neutron_compressor", "denser_neutron_compressor",
                    "densest_neutron_compressor" -> { }
            default -> { return null; }
        }
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return null;
        Direction front = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return "Compressor front " + front.getName() + " • Viewed face " + side.getName();
    }
}
