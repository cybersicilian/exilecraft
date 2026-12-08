package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An open trapdoor at a piece's edge, standing one high on a floor with its panel facing out of the piece, is a
 * railing too: the same balcony rail as {@link Railings}. What lies past the panel is the neighbouring piece's, which is
 * not placed yet, so this judges by the trapdoor alone: the builder stood an upright panel there, and a rail is an
 * upright panel, so it is never worse than the trapdoor whatever the neighbour sets. Panelling is told apart by its
 * height (an open trapdoor facing the same way over it) and by a wall at its back. 1,289 edge trapdoors in the
 * pack's templates (2026-12-02 scan, #1865).
 */
final class EdgeRailings implements Motif {
    @Override
    public String id() {
        return "edge_railing";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.getBlock() instanceof TrapDoorBlock;
    }

    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        if (!state.getValue(TrapDoorBlock.OPEN) || state.getValue(TrapDoorBlock.WATERLOGGED)) {
            return;
        }
        Direction panel = state.getValue(TrapDoorBlock.FACING).getOpposite();
        BlockPos out = pos.relative(panel);
        if (view.at(out) != null || view.at(out.below()) != null) {
            return; // inside the piece: Railings' and Shutters' call
        }
        if (!view.isSolid(pos.below()) || view.isSolid(pos.relative(panel.getOpposite()))
                || panelling(view, pos.above(), state)) {
            return;
        }
        Railings.rail(view, pos, state, panel);
    }

    private static boolean panelling(PieceView view, BlockPos pos, BlockState rail) {
        BlockState next = view.at(pos);
        return next != null && next.getBlock() instanceof TrapDoorBlock && next.getValue(TrapDoorBlock.OPEN)
                && next.getValue(TrapDoorBlock.FACING) == rail.getValue(TrapDoorBlock.FACING);
    }
}
