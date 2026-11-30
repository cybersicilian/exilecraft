package io.github.stainlessstasis.manifold.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class FactoryUtils {
    public static Direction getOutputDirection(BlockPos pos, BlockPos outputPos) {
        // 1.21.1 port: getNearest has no fallback argument here; a zero vector already gives NORTH.
        return Direction.getNearest(
                (float) (outputPos.getX() - pos.getX()),
                0f,
                (float) (outputPos.getZ() - pos.getZ())
        );
    }
}
