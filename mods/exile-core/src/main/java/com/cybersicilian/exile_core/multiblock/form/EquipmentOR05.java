package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Read-only native root diagnostics. Caller owns authentication and presentation. */
public final class EquipmentOR05 {
    private EquipmentOR05() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        var state = level.getBlockState(at);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        if (!id.equals("oritech:bio_generator_block") && !id.equals("oritech:black_hole_block")
                && !id.equals("oritech:destroyer_block") && !id.equals("oritech:drone_port_block")) return null;
        var entity = level.getBlockEntity(at);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level) return null;
        if (id.equals("oritech:black_hole_block")) return "Black hole present; native hazard active";
        Boolean assembled = null;
        for (var property : state.getProperties()) {
            if (property instanceof BooleanProperty flag && flag.getName().equals("machine_assembled")) {
                assembled = state.getValue(flag);
                break;
            }
        }
        if (assembled == null) return null;
        var label = id.equals("oritech:bio_generator_block") ? "Bio generator"
                : id.equals("oritech:destroyer_block") ? "Destroyer" : "Drone port";
        var result = label + (assembled ? ": assembled" : ": unassembled");
        // Query only the native sided energy view; absence is not a machine fault.
        if (side != null && !id.equals("oritech:destroyer_block")) {
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side);
            if (energy != null) result += "; energy " + EnergyUnits.joules(energy.getEnergyStored()) + " / " + EnergyUnits.joules(energy.getMaxEnergyStored());
        }
        return result;
    }
}
