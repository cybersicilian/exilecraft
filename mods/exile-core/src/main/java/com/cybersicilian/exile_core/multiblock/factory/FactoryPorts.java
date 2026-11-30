package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.factory.FactoryLayout;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Cell;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Port;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Side;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Size;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPlots.Plot;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pairs the ports in a factory building's shell with ports in its room's walls ({@link FactoryLayout#interiorPort}):
 * each port standing in one of the definition's addon slots gets a twin in the same face of the room, at the same
 * relative place, with the same role. Interior ports no longer paired go back to wall. Called each time the building
 * forms or changes; {@link #unpair} cuts every pair when it breaks.
 */
final class FactoryPorts {
    private FactoryPorts() {}

    static void pair(ServerLevel outside, BlockPos controller, MultiblockPattern pattern, int rotation,
                     ServerLevel factory, FactoryPlots plots, Plot plot) {
        MultiblockPattern.Bounds b0 = pattern.bounds(0);
        Size exterior = new Size(b0.maxX() - b0.minX() + 1, b0.maxY() - b0.minY() + 1, b0.maxZ() - b0.minZ() + 1);
        Set<BlockPos> used = new HashSet<>();
        for (char key : pattern.addonSlots()) {
            List<MultiblockPattern.Cell> local = pattern.cellsOf(key, 0), world = pattern.cellsOf(key, rotation);
            for (int i = 0; i < local.size() && i < world.size(); i++) {
                MultiblockPattern.Cell w = world.get(i);
                BlockPos out = controller.offset(w.dx(), w.dy(), w.dz());
                if (!(outside.getBlockEntity(out) instanceof FactoryPortBlockEntity outer)) continue;
                MultiblockPattern.Cell l = local.get(i);
                Cell cell = new Cell(l.dx() - b0.minX(), l.dy() - b0.minY(), l.dz() - b0.minZ());
                Optional<Port> port = FactoryLayout.interiorPort(cell, exterior, plot.origin(), plot.size);
                if (port.isEmpty()) continue;
                BlockPos in = FactoryPlots.block(port.get().cell());
                if (!used.add(in)) { outer.unlink(); continue; }   // two shell ports on one wall cell: the first wins
                Side side = port.get().side();
                BlockState inner = FactoryRegistry.PORT.get().defaultBlockState()
                        .setValue(FactoryPortBlock.ROLE, outer.getBlockState().getValue(FactoryPortBlock.ROLE));
                if (factory.getBlockState(in) != inner) factory.setBlock(in, inner, Block.UPDATE_ALL);
                if (!(factory.getBlockEntity(in) instanceof FactoryPortBlockEntity twin)) continue;
                outer.link(false, factory.dimension(), in, outward(side, rotation));
                twin.link(true, outside.dimension(), out, outward(side, 0).getOpposite());
            }
        }
        for (BlockPos old : plot.ports) {
            if (!used.contains(old) && factory.getBlockState(old).is(FactoryRegistry.PORT.get())) {
                factory.setBlock(old, FactoryRegistry.WALL.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        plots.setPorts(plot, used);
    }

    /**
     * Cuts every pair of this plot (the building broke); the room keeps its port blocks for when it forms again. A
     * pair passes only while both ends name each other, so unlinking the inside ends silences the shell's ports too.
     */
    static void unpair(ServerLevel factory, Plot plot) {
        for (BlockPos in : plot.ports) {
            if (factory.isLoaded(in) && factory.getBlockEntity(in) instanceof FactoryPortBlockEntity twin) twin.unlink();
        }
    }

    /** A face's outward normal in world axes, for a structure turned {@code rotation} quarter turns clockwise. */
    static Direction outward(Side side, int rotation) {
        int x = side.nx, z = side.nz;
        for (int i = 0; i < Math.floorMod(rotation, 4); i++) { int t = x; x = -z; z = t; }
        if (side.ny != 0) return side.ny > 0 ? Direction.UP : Direction.DOWN;
        return Direction.fromDelta(x, 0, z);
    }
}
