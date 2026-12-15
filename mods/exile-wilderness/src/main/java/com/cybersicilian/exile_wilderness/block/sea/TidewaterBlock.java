package com.cybersicilian.exile_wilderness.block.sea;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The film of sea over a tide flat: it creeps up and drains with {@link Tides}, a block at a time on random ticks, so
 * the flood comes in ragged. At low water it lies bare and shows the breathing holes of what is buried
 * ({@link #SHELLFISH}); dig them by hand. What was dug comes back under the next flood. It is no fluid: nothing swims
 * in it or floats on it, any block replaces it, and it drops nothing.
 */
public final class TidewaterBlock extends Block {
    public static final MapCodec<TidewaterBlock> CODEC = simpleCodec(TidewaterBlock::new);
    public static final IntegerProperty TIDE = IntegerProperty.create("tide", 0, 2);
    public static final BooleanProperty SHELLFISH = BooleanProperty.create("shellfish");
    private static final VoxelShape HOLES = box(0, 0, 0, 16, 1, 16);

    public TidewaterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TIDE, Tides.MID).setValue(SHELLFISH, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIDE, SHELLFISH);
    }

    /** Only bared holes can be aimed at: water and bare mud are looked through to the ground below. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(TIDE) == Tides.LOW && state.getValue(SHELLFISH) ? HOLES : Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos,
            BlockPos otherPos) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, other, level, pos, otherPos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, step(state, Tides.level(level), random), Block.UPDATE_CLIENTS);
    }

    /** One step toward the tide; what was dug settles back in as the flood covers the ground. */
    static BlockState step(BlockState state, int tide, RandomSource random) {
        int now = state.getValue(TIDE);
        if (now == tide) {
            return state;
        }
        int next = now + Integer.signum(tide - now);
        if (next == Tides.HIGH && !state.getValue(SHELLFISH) && random.nextInt(3) == 0) {
            state = state.setValue(SHELLFISH, true);
        }
        return state.setValue(TIDE, next);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(TIDE) != Tides.LOW || !state.getValue(SHELLFISH)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            SeaFarmBlocks.harvest(server, pos, player, "harvest/tide_flat");
            level.setBlock(pos, state.setValue(SHELLFISH, false), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.MUD_BREAK, SoundSource.BLOCKS, 1, 0.8F);
            server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 6, 0.2, 0, 0.2, 0);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
