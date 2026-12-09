package com.cybersicilian.exile_frontier.boss.mossback;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The sleeping Engine's mound (docs/bosses/05-mossback-engine.md § Summon and arena): from outside, one of the Verdigris
 * Wilds' mossy boulders in the shrine's north quarter, with two brass pipes, its whistles, standing out of its top at
 * the tail end. The heart plinth heaps it when no Engine is awake and clears it as the Engine heaves itself out.
 * <p>Its shape lies along {@code facing} (from the plinth to the mound): {@link #LONG} blocks long, {@link #WIDE} wide and
 * {@link #HIGH} high, an ellipsoid of moss over a mossy-cobble core. It fills only air, so nothing built there is lost,
 * and clears only its own blocks.
 */
final class MossbackMound {
    private MossbackMound() {
    }

    static final double LONG = 7.0, WIDE = 5.0, HIGH = 3.0;
    private static final int REACH = 4;

    /** Heaps the mound on the floor at {@code base} (the floor's top), lying along {@code facing}. */
    static void build(ServerLevel level, BlockPos base, Direction facing) {
        forEach(base, facing, (pos, core) -> {
            if (!level.getBlockState(pos).isAir()) return;
            BlockState state = core ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        });
        // The whistles: two copper pipes at the tail end (the far side from the plinth), standing out of the top.
        BlockPos tail = base.relative(facing, 2);
        Direction side = facing.getClockWise();
        for (BlockPos pipe : new BlockPos[] {tail.relative(side), tail.relative(side.getOpposite())}) {
            BlockPos at = pipe.above(top(pipe, base, facing));
            if (level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.LIGHTNING_ROD.defaultBlockState(), Block.UPDATE_CLIENTS); // stands upright
            }
        }
    }

    /** Clears the mound's own blocks round {@code base}: the Engine has heaved itself out of it. */
    static void clear(ServerLevel level, BlockPos base, Direction facing) {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-REACH, 0, -REACH), base.offset(REACH, (int) HIGH + 1, REACH))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.LIGHTNING_ROD)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** True while the mound stands (its core block at the floor). */
    static boolean stands(ServerLevel level, BlockPos base) {
        return level.getBlockState(base).is(Blocks.MOSSY_COBBLESTONE);
    }

    private interface Cell {
        void at(BlockPos pos, boolean core);
    }

    private static void forEach(BlockPos base, Direction facing, Cell cell) {
        Direction side = facing.getClockWise();
        double a = LONG / 2.0, b = WIDE / 2.0;
        for (int l = -REACH; l <= REACH; l++) {
            for (int w = -REACH; w <= REACH; w++) {
                for (int y = 0; y < HIGH; y++) {
                    double e = (l * l) / (a * a) + (w * w) / (b * b) + (y * y) / (HIGH * HIGH);
                    if (e > 1.0) continue;
                    BlockPos pos = base.relative(facing, l).relative(side, w).above(y);
                    cell.at(pos, e < 0.35);
                }
            }
        }
    }

    /** The mound's height over {@code pipe}'s column. */
    private static int top(BlockPos pipe, BlockPos base, Direction facing) {
        Direction side = facing.getClockWise();
        int l = (pipe.getX() - base.getX()) * facing.getStepX() + (pipe.getZ() - base.getZ()) * facing.getStepZ();
        int w = (pipe.getX() - base.getX()) * side.getStepX() + (pipe.getZ() - base.getZ()) * side.getStepZ();
        double a = LONG / 2.0, b = WIDE / 2.0, rest = 1.0 - (l * l) / (a * a) - (w * w) / (b * b);
        return rest <= 0.0 ? 0 : (int) Math.ceil(HIGH * Math.sqrt(rest));
    }
}
