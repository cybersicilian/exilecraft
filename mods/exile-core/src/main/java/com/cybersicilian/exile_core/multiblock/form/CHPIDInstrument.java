package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

/** Public block-state observation; the caller must enforce read authorization. */
public final class CHPIDInstrument {
    private CHPIDInstrument() {}

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!"chipped".equals(id.getNamespace()) || !state.hasProperty(HorizontalDirectionalBlock.FACING)) return null;
        String name = switch (id.getPath()) {
            case "alchemy_bench" -> "Alchemy bench";
            case "botanist_workbench" -> "Botanist workbench";
            case "carpenters_table" -> "Carpenter's table";
            case "loom_table" -> "Loom table";
            case "mason_table" -> "Mason table";
            case "tinkering_table" -> "Tinkering table";
            default -> null;
        };
        if (name == null) return null;
        String cell = null;
        for (var entry : state.getValues().entrySet()) {
            if (entry.getKey().getName().equals("model")) cell = entry.getValue().toString();
        }
        if (!"main".equals(cell) && !"side".equals(cell)) return null;
        return name + " • " + (cell.equals("main") ? "Main cell" : "Side cell")
                + " • Facing " + state.getValue(HorizontalDirectionalBlock.FACING).getSerializedName();
    }
}
