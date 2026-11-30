package com.cybersicilian.exile_wilderness.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A rushlight: a peeled rush dipped in tallow, stood upright and lit (#471). A dim, cheap light that burns down: a
 * quarter of a day after it is set, it gutters out with a hiss and a curl of smoke and leaves nothing behind.
 */
public final class RushlightBlock extends TorchBlock {
    public static final MapCodec<RushlightBlock> CODEC = simpleCodec(RushlightBlock::new);
    /** How long one burns, in ticks: a quarter of a day. */
    public static final int BURN_TICKS = 6000;

    public RushlightBlock(Properties properties) {
        super(ParticleTypes.SMALL_FLAME, properties);
    }

    @Override
    public MapCodec<RushlightBlock> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this)) {
            level.scheduleTick(pos, this, BURN_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.6F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 4, 0.02, 0.05, 0.02, 0.01);
    }
}
