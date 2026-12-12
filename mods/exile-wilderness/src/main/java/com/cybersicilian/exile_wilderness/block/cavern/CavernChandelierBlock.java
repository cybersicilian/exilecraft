package com.cybersicilian.exile_wilderness.block.cavern;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ceiling-hung stone & metal chandelier ({@code larvikite_chandelier} and {@code marble_chandelier}). */
public class CavernChandelierBlock extends Block implements SimpleWaterloggedBlock {
    public static final MapCodec<CavernChandelierBlock> CODEC = simpleCodec(p -> new CavernChandelierBlock(p, false));
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(1, 2, 1, 15, 16, 15);

    private final boolean flame;

    public CavernChandelierBlock(Properties properties, boolean flame) {
        super(properties);
        this.flame = flame;
        registerDefaultState(stateDefinition.any().setValue(LIT, true).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean water = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        BlockState state = defaultBlockState().setValue(WATERLOGGED, water).setValue(LIT, !(flame && water));
        return state.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        BlockState support = level.getBlockState(above);
        return Block.canSupportCenter(level, above, Direction.DOWN)
                || support.getBlock() instanceof ChainBlock
                || support.is(BlockTags.WALLS)
                || support.is(BlockTags.FENCES);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.UP && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            if (flame && state.getValue(LIT)) {
                return state.setValue(LIT, false);
            }
        }
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (flame && state.getValue(WATERLOGGED)) return InteractionResult.PASS;
        boolean next = !state.getValue(LIT);
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(LIT, next), Block.UPDATE_ALL);
            level.playSound(null, pos,
                    flame ? (next ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH)
                            : SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.BLOCKS, 0.6F, next ? 1.15F : 0.85F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || random.nextInt(3) != 0) return;
        double[][] tips = {{0.22, 0.5}, {0.78, 0.5}, {0.5, 0.22}, {0.5, 0.78}};
        double[] tip = tips[random.nextInt(tips.length)];
        if (flame) {
            level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + tip[0], pos.getY() + 0.52, pos.getZ() + tip[1], 0, 0, 0);
        } else {
            level.addParticle(ParticleTypes.GLOW, pos.getX() + tip[0], pos.getY() + 0.25, pos.getZ() + tip[1], 0, 0, 0);
        }
    }
}
