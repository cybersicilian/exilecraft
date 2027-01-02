package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.power.ElectricHeater;
import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Passive observations only. The caller must enforce the existing diagnostic rights. */
final class PowerDeviceReadout {
    private PowerDeviceReadout() {}

    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("exile_core")) return null;
        var owner = level.getBlockEntity(pos);
        if (owner == null || owner.isRemoved() || owner.getLevel() != level
                || !pos.equals(owner.getBlockPos()) || state != owner.getBlockState()) return null;
        return switch (id.getPath()) {
            case "electric_heater" -> state.hasProperty(ElectricHeater.HEAT)
                    ? "Heater • " + state.getValue(ElectricHeater.HEAT).getSerializedName() : null;
            case "electrolysis_cell" -> owner instanceof ApplianceBlockEntity cell
                    ? "Cell • " + (cell.powered() ? "Powered" : "Unpowered") + " • "
                        + (cell.working() ? "Batch present" : cell.busy() ? "Output ready" : "Idle") : null;
            case "geothermal_crucible", "leyline_tap" -> state.hasProperty(BlockStateProperties.LIT)
                    ? "Recent activity • " + (state.getValue(BlockStateProperties.LIT) ? "Lit" : "Unlit") : null;
            default -> null;
        };
    }
}
