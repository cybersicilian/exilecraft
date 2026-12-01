package com.cybersicilian.exile_core.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A geothermal vent (#1118, Satisfactory's geyser): a fissure in the floor of the Nether and the far deep dark that
 * breathes steam forever. It is a site, never an item a survival player holds: it cannot be broken, pushed or carried,
 * so each one stays where the world put it. Capped ({@link VentCapBlock}), it heats a boiler with no fuel. Like magma,
 * it scalds whoever stands on it without stepping carefully.
 */
public final class GeothermalVentBlock extends Block {
    public GeothermalVentBlock(Properties props) {
        super(props);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && !level.isClientSide && level.getGameTime() % 10 == 0) {
            entity.hurt(level.damageSources().hotFloor(), 1.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    /** Open to the air, it breathes a column of steam and now and then a hiss and an ember. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos.above()).isAir()) return;
        double x = pos.getX() + 0.5, y = pos.getY() + 1.02, z = pos.getZ() + 0.5;
        for (int i = 0; i < 3; i++) {
            level.addAlwaysVisibleParticle(ParticleTypes.CLOUD, x + (random.nextDouble() - 0.5) * 0.4, y,
                    z + (random.nextDouble() - 0.5) * 0.4, 0, 0.08 + random.nextDouble() * 0.06, 0);
        }
        if (random.nextInt(8) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, y, z, 0, 0, 0);
            level.playLocalSound(x, y, z, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS,
                    0.25f, 0.6f + random.nextFloat() * 0.3f, false);
        }
    }
}
