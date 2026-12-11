package com.cybersicilian.exile_wilderness.world.motif;

import com.cybersicilian.exile_core.world.structure.PieceView;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import com.cybersicilian.exile_wilderness.block.LogStrapBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Structure builders tie down woodpiles and log bundles with a plain rail. A flat straight rail lying on a log
 * (#minecraft:logs: logs, wood and their stripped forms) becomes a log strap, so rails turn up where a track runs and
 * not on every woodpile (#1451). A sloped rail climbing toward a log (the strap going over the pile's shoulder, from
 * the ground or from a lower log onto a higher one, as the village woodpiles lay them) becomes a draped strap (Ian,
 * 2026-12-11). Rails on anything else, and curves, stay rails.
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

    /** A curved rail is track, not a strap: {@code fromRail} has no strap for it and it stays a rail. */
    @Override
    public void apply(PieceView view, BlockPos pos, BlockState state) {
        RailShape shape = state.getValue(RailBlock.SHAPE);
        Direction climb = LogStrapBlock.climb(shape);
        BlockState below = view.at(pos.below());
        boolean strapped = climb == null
                ? below != null && below.is(BlockTags.LOGS)
                : below != null && !below.isAir() && isLog(view.at(pos.relative(climb)));
        if (strapped) {
            BlockState strap = WildBlocks.LOG_STRAP.get().fromRail(shape);
            if (strap != null) {
                view.put(pos, strap);
            }
        }
    }

    private static boolean isLog(BlockState state) {
        return state != null && state.is(BlockTags.LOGS);
    }
}
