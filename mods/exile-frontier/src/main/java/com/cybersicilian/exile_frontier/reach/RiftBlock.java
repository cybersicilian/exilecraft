package com.cybersicilian.exile_frontier.reach;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A raw rift (#2377, kept to what the stabilizer needs; docs/progression/acts/act-10-reaches.md § The door): a tear in
 * the air that leads to one Reach, the one whose tag {@code #exile_frontier:rifts/<reach>} holds the block. It has no
 * body (nothing collides with it) and cannot be broken. Left alone it closes on its own ({@link #CLOSE_CHANCE} a random
 * tick, about an hour on average); a crying-obsidian anchor within {@link #ANCHOR_REACH} blocks (a rift stabilizer's)
 * holds it open. The spill, the seal verbs, the scar and the see-through window are the rest of #2377.
 */
public class RiftBlock extends Block {
    /** One random tick in this many closes an unanchored rift. */
    static final int CLOSE_CHANCE = 50;
    /** How near a crying-obsidian anchor must stand to hold the rift open (the stabilizer's window is 3 wide). */
    static final int ANCHOR_REACH = 3;
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

    public RiftBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (anchored(level, pos) || random.nextInt(CLOSE_CHANCE) != 0) return;
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        RiftFinds.closed(level, pos);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.0f, 0.6f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 32, 0.3, 0.6, 0.3, 0.05);
    }

    /** Whether a crying-obsidian anchor stands near enough to hold the rift open. */
    static boolean anchored(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-ANCHOR_REACH, -ANCHOR_REACH, -ANCHOR_REACH), pos.offset(ANCHOR_REACH, ANCHOR_REACH, ANCHOR_REACH))) {
            if (level.getBlockState(p).is(Blocks.CRYING_OBSIDIAN)) return true;
        }
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.3 + random.nextDouble() * 0.4,
                pos.getY() + random.nextDouble(), pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.05, 0);
    }
}
