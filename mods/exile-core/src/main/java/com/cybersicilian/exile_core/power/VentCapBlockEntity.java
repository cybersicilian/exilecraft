package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The cap's needle and flap: both read whether it stands on a vent. */
@KeepsState.Exempt("keeps nothing: its parts read the vent under it")
public final class VentCapBlockEntity extends FixtureBlockEntity {
    public static final int NEEDLE = 0, FLAP = 1;

    public VentCapBlockEntity(BlockPos pos, BlockState state) { super(GeothermalVents.CAP_BE.get(), pos, state, 2); }

    @Override
    public float want(int part) { return level != null && VentCapBlock.vented(level, worldPosition) ? 1 : 0; }
}
