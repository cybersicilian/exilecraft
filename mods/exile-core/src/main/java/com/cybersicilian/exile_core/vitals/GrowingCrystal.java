package com.cybersicilian.exile_core.vitals;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A crystal still growing (shard, bud, cluster): random ticks grow it where its kind grows ({@link Crystals#growth}). */
public class GrowingCrystal extends AmethystClusterBlock {
    final Crystals.Kind kind;
    final Crystals.Stage stage;

    public GrowingCrystal(Crystals.Kind kind, Crystals.Stage stage, Properties properties) {
        super(stage.height, stage.offset, properties);
        this.kind = kind;
        this.stage = stage;
    }

    @Override
    public void animateTick(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, RandomSource random) {
        Crystals.ambient(kind, level, pos, random, (stage.ordinal() + 1) / 4f);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        float pace = Crystals.growth(kind, level, pos);
        if (pace > 0 && random.nextFloat() < Crystals.GROW_CHANCE * pace) Crystals.advance(level, pos);
    }
}
