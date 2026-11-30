package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.factory.FactoryLayout;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPlots.Plot;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Builds a plot's room in the factory dimension: walls, floor and ceiling of factory wall (unbreakable, like
 * bedrock) one block outside the interior box, and the doorway cut in the middle of the front (south) wall. Built
 * once, the first time the factory forms; ports are set into the walls later by {@link FactoryPorts}.
 */
final class FactoryInterior {
    private FactoryInterior() {}

    static void buildIfNeeded(ServerLevel level, FactoryPlots plots, Plot plot) {
        if (plot.built) return;
        BlockPos min = plot.interiorMin().offset(-1, -1, -1), max = plot.interiorMax().offset(1, 1, 1);
        BlockState wall = FactoryRegistry.WALL.get().defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    boolean shell = x == min.getX() || x == max.getX() || y == min.getY() || y == max.getY()
                            || z == min.getZ() || z == max.getZ();
                    if (shell) level.setBlock(at.set(x, y, z), wall, Block.UPDATE_CLIENTS);
                }
            }
        }
        for (BlockPos door : door(plot)) level.setBlock(door, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        plots.markBuilt(plot);
    }

    /** The two doorway cells, bottom first. */
    static List<BlockPos> door(Plot plot) {
        return FactoryLayout.doorCells(plot.origin(), plot.size).stream().map(FactoryPlots::block).toList();
    }
}
