package com.cybersicilian.exile_frontier.dissonance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A shardglass cluster ({@link SourGround#SHARDGLASS_CLUSTER}, #3296; mined for shardglass): grows on any face, as
 * amethyst does, on sour ground, the spires, the glassed trees and a rift's walls. Client side it sheds a lilac mote now and then, and hums a sour
 * note when a player is within {@link #HUM_RANGE} blocks, so a rift sings as you go down it.
 */
public class ShardglassClusterBlock extends AmethystClusterBlock {
    static final double HUM_RANGE = 8.0;

    public ShardglassClusterBlock(float height, float aabbOffset, Properties properties) {
        super(height, aabbOffset, properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction out = state.getValue(FACING);
        if (random.nextInt(6) == 0) {
            level.addParticle(SwellVentBlock.LILAC, pos.getX() + 0.5 + out.getStepX() * 0.4 + (random.nextDouble() - 0.5) * 0.4,
                    pos.getY() + 0.5 + out.getStepY() * 0.4 + (random.nextDouble() - 0.5) * 0.4,
                    pos.getZ() + 0.5 + out.getStepZ() * 0.4 + (random.nextDouble() - 0.5) * 0.4, 0.0, 0.015, 0.0);
        }
        if (random.nextInt(40) != 0) return;
        if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, HUM_RANGE, false) == null) return;
        level.playLocalSound(pos, SourWilds.HUM, SoundSource.AMBIENT, 0.35F, 0.8F + random.nextFloat() * 0.4F, false);
    }
}
