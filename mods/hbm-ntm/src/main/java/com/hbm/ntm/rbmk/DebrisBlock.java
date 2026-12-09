package com.hbm.ntm.rbmk;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Melted-down core (upstream {@code pribris}, {@code pribris_radiating} and {@code pribris_burning} in one block): what
 * a meltdown leaves of the columns, and what its blown lids land as. It smokes. Its danger is the land: the meltdown
 * writes contamination on the chunks around it, and debris carried doses like enriched uranium (Exile Core's exposure
 * tag).
 */
public final class DebrisBlock extends Block {
    public DebrisBlock(Properties props) { super(props); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rand) {
        if (rand.nextInt(4) != 0) return;
        level.addParticle(ParticleTypes.SMOKE, pos.getX() + rand.nextDouble(), pos.getY() + 1.05, pos.getZ() + rand.nextDouble(), 0, 0.03, 0);
    }
}
