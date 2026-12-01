package com.cybersicilian.exile_frontier.ziggurat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A block that twinkles: the ziggurat's seals. {@link #glint} is the shared sparkle for every Sands block. */
public class GlintBlock extends Block {
    public GlintBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        glint(level, pos, random, 4);
    }

    /** One time in {@code odds}, a glint just off a random open face of the block. */
    public static void glint(Level level, BlockPos pos, RandomSource random, int odds) {
        if (random.nextInt(odds) != 0) {
            return;
        }
        Direction face = Direction.getRandom(random);
        if (!level.getBlockState(pos.relative(face)).isAir()) {
            return;
        }
        double x = pos.getX() + 0.5 + face.getStepX() * 0.55 + (face.getStepX() == 0 ? random.nextDouble() - 0.5 : 0);
        double y = pos.getY() + 0.5 + face.getStepY() * 0.55 + (face.getStepY() == 0 ? random.nextDouble() - 0.5 : 0);
        double z = pos.getZ() + 0.5 + face.getStepZ() * 0.55 + (face.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0);
        level.addParticle(ZigguratRegistry.GLINT.get(), x, y, z, 0.0, 0.004, 0.0);
    }
}
