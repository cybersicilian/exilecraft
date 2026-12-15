package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The toilet's one moving part (#1842): the night soil in its bowl, which rises with what the toilet holds. It keeps
 * nothing: the count is the block's own state ({@link ToiletBlock#NIGHT_SOIL}), and the part reads it.
 */
@KeepsState.Exempt("keeps nothing: its part reads the night soil in the block's state")
public final class ToiletBlockEntity extends FixtureBlockEntity {
    public static final int SOIL = 0;

    public ToiletBlockEntity(BlockPos pos, BlockState state) { super(ExileContinence.TOILET_BE.get(), pos, state, 1); }

    @Override
    public float want(int part) {
        BlockState state = getBlockState();
        return state.hasProperty(ToiletBlock.NIGHT_SOIL) ? state.getValue(ToiletBlock.NIGHT_SOIL) / (float) ToiletBlock.CAPACITY : 0;
    }
}
