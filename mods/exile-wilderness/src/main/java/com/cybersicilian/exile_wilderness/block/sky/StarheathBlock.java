package com.cybersicilian.exile_wilderness.block.sky;

import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Starheath (#3393, docs/sky-life.md): the summits' own plant, a low cushion that grows only above the cloud sea, in the
 * Welkin from y {@link #MIN_Y} up, on snow, stone or turf. Shut by day; under the stars it opens and glints. Used open,
 * it gives a starheath flower and shuts until the next night: the Starwatch's chart ink and an alchemy ingredient.
 * Verb: gather by night. Broken, it drops itself, so it can be moved, but it holds only at that height and opens only in the Welkin.
 */
public class StarheathBlock extends BaseEntityBlock {
    public static final MapCodec<StarheathBlock> CODEC = simpleCodec(StarheathBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** The lowest it grows: clear above the cloud sea's fog. */
    public static final int MIN_Y = 320;
    private static final VoxelShape SHAPE = box(1.0, 0.0, 1.0, 15.0, 6.0, 15.0);

    public StarheathBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected MapCodec<StarheathBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StarheathBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Whether {@code pos} is a starheath's place: the Welkin, above the cloud sea's fog. */
    public static boolean place(LevelReader level, BlockPos pos) {
        return level instanceof Level l && l.dimension() == Welkin.LEVEL && pos.getY() >= MIN_Y;
    }

    /** On snow, stone or turf, at {@link #MIN_Y} or higher; worldgen's simple_block places it only where this holds. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (pos.getY() < MIN_Y) return false;
        BlockState under = level.getBlockState(pos.below());
        boolean ground = under.is(BlockTags.DIRT) || under.is(BlockTags.BASE_STONE_OVERWORLD) || under.is(Blocks.SNOW_BLOCK)
                || under.is(Blocks.CALCITE);
        return ground && under.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos,
                                     BlockPos otherPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    /** Opens at dusk where it grows, shuts at dawn anywhere. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean want = eligible(level, pos);
        if (state.getValue(OPEN) != want) level.setBlock(pos, state.setValue(OPEN, want), Block.UPDATE_CLIENTS);
    }

    private boolean eligible(Level level, BlockPos pos) {
        // The skylight cache can still describe open sky in the tick a solid lid was set on the plant.
        BlockPos above = pos.above();
        return level.isNight() && place(level, pos) && level.canSeeSky(above)
                && level.getBlockState(above).getLightBlock(level, above) < level.getMaxLightLevel()
                && level.getBlockEntity(pos) instanceof StarheathBlockEntity plant
                && plant.available(level.getDayTime());
    }

    /** Gathered open: one flower, and the cushion shuts until the next night. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(OPEN)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (!eligible(level, pos)) {
                level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS);
                return InteractionResult.PASS;
            }
            ((StarheathBlockEntity) level.getBlockEntity(pos)).pick(level.getDayTime());
            Block.popResource(level, pos, new ItemStack(SkyBlocks.STARHEATH_FLOWER.get()));
            level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.6f, 1.4f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN) && random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.4,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.004, 0);
        }
    }
}
