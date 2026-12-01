package com.cybersicilian.exile_core.paint.client;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import net.minecraft.core.BlockPos;

/**
 * A level that draws carried blocks with their paint: a moving contraption's own copy of its blocks (Create's
 * {@code VirtualRenderWorld} and the wrappers over it, through {@code mixin/compat/create}). The draw paths ask it for a
 * block's paint ({@link PaintView#in}) instead of the shown level.
 */
public interface PaintedLevel {
    /** The paint of the block at {@code pos} in this level's own coordinates, 0 when unpainted. */
    int exile$paintAt(BlockPos pos);

    /** The paint this level draws with, by position in its own coordinates (a live view: later changes show). */
    default void exile$usePaint(Long2IntMap paint) {}
}
