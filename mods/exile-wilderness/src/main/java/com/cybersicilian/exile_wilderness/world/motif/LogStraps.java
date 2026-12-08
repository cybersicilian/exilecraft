package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceView;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Structure builders tie down woodpiles and log bundles with a plain rail. A flat straight rail lying on a log
 * (#minecraft:logs: logs, wood and their stripped forms) becomes a log strap, so rails turn up where a track runs and
 * not on every woodpile. Rails on anything else stay rails (#1451).
 */
final class LogStraps implements Motif {
    @Override
    public String id() {
        return "log_strap";
    }

    @Override
    public boolean starts(BlockState template) {
        return template.is(Blocks.RAIL);
    }

    /** A curved or sloped rail is track, not a strap: {@code fromRail} has no strap for it and it stays a rail. */
    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        BlockState below = view.at(pos.below());
        if (below != null && below.is(BlockTags.LOGS)) {
            BlockState strap = WildBlocks.LOG_STRAP.get().fromRail(state.getValue(RailBlock.SHAPE));
            if (strap != null) {
                view.put(pos, strap);
            }
        }
    }
}
