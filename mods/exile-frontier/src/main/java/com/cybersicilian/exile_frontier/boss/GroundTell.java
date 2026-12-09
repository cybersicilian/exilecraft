package com.cybersicilian.exile_frontier.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a wound-up blow shows on the ground while it winds up ({@link FrontierBoss#windup}): where it will land and how
 * long is left. A ring for a blow that lands on a spot ({@link GroundMark}), a lane for one that thrusts down a line
 * ({@link GroundLane}). Each point is drawn on the ground under it ({@link #surface}), so a tell on uneven ground (a
 * peak's rocks, a slope) lies on it instead of hanging over it or sinking in (#2167).
 */
public interface GroundTell {
    /** Blocks above or below its own height a tell's point looks for the ground. */
    int REACH = 4;

    /** Draws the tell {@code progress} (0 to 1) of the way through its wind-up. */
    void draw(ServerLevel level, double progress);

    /**
     * The ground's height at ({@code x}, {@code z}) nearest {@code y}: up out of a rise the point is buried in, or down
     * to the floor under it, {@link #REACH} blocks at most; {@code y} itself where there is none in reach (a drop).
     */
    static double surface(ServerLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        if (!level.isLoaded(at)) return y;
        int from = at.getY();
        double top = top(level, at);
        if (!Double.isNaN(top)) { // buried: climb to the first open block
            for (int dy = 1; dy <= REACH; dy++) {
                double next = top(level, at.setY(from + dy));
                if (Double.isNaN(next)) return top;
                top = next;
            }
            return y;
        }
        for (int dy = 1; dy <= REACH; dy++) { // in the open: drop to the floor
            double below = top(level, at.setY(from - dy));
            if (!Double.isNaN(below)) return below;
        }
        return y;
    }

    /** The top of {@code at}'s collision shape, or NaN when nothing stands there. */
    private static double top(ServerLevel level, BlockPos at) {
        VoxelShape shape = level.getBlockState(at).getCollisionShape(level, at);
        return shape.isEmpty() ? Double.NaN : at.getY() + shape.max(Direction.Axis.Y);
    }
}
