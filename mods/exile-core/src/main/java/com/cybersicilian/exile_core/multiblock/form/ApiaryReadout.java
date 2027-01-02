package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Public block-state observations only. The caller authorizes access. */
public final class ApiaryReadout {
    private ApiaryReadout() {}

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("complicated_bees")) return null;
        String owner;
        String property;
        String label;
        switch (id.getPath()) {
            case "bee_sorter" -> { owner = "BeeSorterBlockEntity"; property = "enabled"; label = "Enabled"; }
            case "centrifuge" -> { owner = "CentrifugeBlockEntity"; property = "powered"; label = "Powered"; }
            case "furnace_generator" -> { owner = "FurnaceGeneratorBlockEntity"; property = "powered"; label = "Powered"; }
            case "honey_generator" -> { owner = "HoneyGeneratorBlockEntity"; property = "powered"; label = "Powered"; }
            case "gyrofuge_controller" -> { owner = "gyrofuge.GyrofugeControllerBlockEntity"; property = "assembled"; label = "Assembly"; }
            case "mellarium_base" -> { owner = "mellarium.MellariumBaseBlockEntity"; property = "assembled"; label = "Assembly"; }
            case "mellarium_controller" -> { owner = "mellarium.MellariumControllerBlockEntity"; property = "assembled"; label = "Assembly"; }
            default -> { return null; }
        }
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level
                || !pos.equals(entity.getBlockPos()) || state != entity.getBlockState()
                || !entity.getClass().getName().equals("com.accbdd.complicated_bees.block.entity." + owner)) return null;
        String value = ServiceSite.property(state, property);
        if (property.equals("assembled")) {
            if (!value.equals("none") && !value.equals("side") && !value.equals("top")) return null;
        } else if (!value.equals("true") && !value.equals("false")) return null;
        return label + " " + value;
    }
}
