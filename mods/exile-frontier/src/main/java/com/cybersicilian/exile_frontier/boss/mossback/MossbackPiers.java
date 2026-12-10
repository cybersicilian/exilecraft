package com.cybersicilian.exile_frontier.boss.mossback;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The shrine's four piers stood up on ground that has none (#2950), for a fight away from the shrine: the Recurrence's
 * arena. The shrine's own numbers (docs/bosses/05-mossback-engine.md, Summon and arena): four 3×3 piers of shrine stone
 * at (±8, ±8) round the centre, 5 high over the floor, their footings 4 deep under it, so a burrow that meets one
 * flips the Engine ({@link MossbackBurrow#FOOTINGS}). The caller notes what stood in {@link #boxes} first and puts it
 * back when the fight is over.
 */
public final class MossbackPiers {
    /** Where a pier stands from the centre, on both axes. */
    static final int OUT = 8;
    private static final int HALF = 1, HIGH = 5, DEEP = 4;

    private MossbackPiers() {
    }

    /** The four piers' boxes round {@code floor} (the block the Engine stands in), footings and all. */
    public static List<BoundingBox> boxes(BlockPos floor) {
        List<BoundingBox> out = new ArrayList<>(4);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = floor.getX() + sx * OUT, z = floor.getZ() + sz * OUT;
                out.add(new BoundingBox(x - HALF, floor.getY() - DEEP, z - HALF,
                        x + HALF, floor.getY() + HIGH - 1, z + HALF));
            }
        }
        return out;
    }

    /** Stands the four piers round {@code floor}: stone brick, a chiseled top course. */
    public static void build(ServerLevel level, BlockPos floor) {
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState top = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        for (BoundingBox box : boxes(floor)) {
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                level.setBlock(p, p.getY() == box.maxY() ? top : stone, Block.UPDATE_ALL);
            }
        }
    }
}
