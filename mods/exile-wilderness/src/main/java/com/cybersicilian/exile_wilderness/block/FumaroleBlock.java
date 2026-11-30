package com.cybersicilian.exile_wilderness.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A fumarole vent (#503's fumarole field): it puffs steam, scalds whoever stands on it without stepping carefully, and
 * its yellow crust breaks into sulphur (loot table).
 */
public class FumaroleBlock extends Block {
    public FumaroleBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && !level.isClientSide && level.getGameTime() % 10 == 0) {
            entity.hurt(level.damageSources().hotFloor(), 1.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos.above()).isAir()) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            level.addAlwaysVisibleParticle(ParticleTypes.CLOUD, pos.getX() + 0.3 + random.nextDouble() * 0.4,
                    pos.getY() + 1.05, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.06 + random.nextDouble() * 0.04, 0);
        }
    }
}
