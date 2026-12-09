package com.cybersicilian.exile_wilderness.block.sky;

import com.cybersicilian.exile_core.world.SkyGround;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Starmoss (docs/sky-life.md): a pale moss that hangs under the floating islands' rock, so it is scraped from below. It
 * holds to the underside of any sturdy block; it spreads, slowly, to the underside of a neighbouring block only high
 * up, where the sky crops grow (Exile Core's {@code SkyGround}: the Welkin, or the overworld from the minor islands'
 * height up). It glints faintly at night. Broken, it drops itself: the alchemy
 * scheme's starmoss.
 */
public class StarmossBlock extends Block {
    public static final MapCodec<StarmossBlock> CODEC = simpleCodec(StarmossBlock::new);
    private static final VoxelShape SHAPE = box(1.0, 12.0, 1.0, 15.0, 16.0, 15.0);
    /** A spread is tried on about one random tick in this many, so a clump fills in over days. */
    private static final int SPREAD_ODDS = 12;

    public StarmossBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Hangs from the underside of a sturdy block. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos up = pos.above();
        return level.getBlockState(up).isFaceSturdy(level, up, Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos,
                                     BlockPos otherPos) {
        return dir == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    /** Creeps to a neighbouring underside, high up. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(SPREAD_ODDS) != 0) return;
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        BlockPos to = pos.relative(d);
        if (!level.isEmptyBlock(to) || !canSurvive(state, level, to)) return;
        if (!SkyGround.skyward(level, to)) return;
        level.setBlockAndUpdate(to, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.isNight() && random.nextInt(24) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + random.nextDouble(), pos.getY() + 0.7,
                    pos.getZ() + random.nextDouble(), 0, -0.01, 0);
        }
    }
}
