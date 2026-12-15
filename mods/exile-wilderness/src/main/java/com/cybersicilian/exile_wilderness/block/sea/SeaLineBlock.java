package com.cybersicilian.exile_wilderness.block.sea;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A line hung in the sea to farm it (calls dashboard csea-3, 2026-12-14): it hangs from a float, a post, a deck or the
 * length of line above it, and grows only under salt water. An {@link Crop#OYSTER oyster rope} wants room, so ropes
 * side by side starve each other; a {@link Crop#KELP kelp line} wants daylight, so it grows near the surface under open
 * sky. Grown, a line is picked by hand and starts again; cut, it gives back only the line.
 */
public final class SeaLineBlock extends Block implements SimpleWaterloggedBlock {
    /** What the line grows, the harvest table it rolls and how many random ticks a stage takes on average. */
    public enum Crop {
        OYSTER("harvest/oyster_rope", 5), KELP("harvest/kelp_line", 3);

        final String table;
        final int slowness;

        Crop(String table, int slowness) {
            this.table = table;
            this.slowness = slowness;
        }
    }

    /** Biomes whose water is the sea's: the oceans and their shores. */
    public static final TagKey<Biome> SALT_WATER = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "salt_water"));
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 16, 12);

    private final Crop crop;

    public SeaLineBlock(Crop crop, Properties properties) {
        super(properties);
        this.crop = crop;
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState().setValue(WATERLOGGED,
                ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER);
        return state.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos above = pos.above();
        return level.getBlockState(above).is(this) || Block.canSupportCenter(level, above, Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos,
            BlockPos otherPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (side == Direction.UP && !state.canSurvive(level, pos)) {
            return state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, other, level, pos, otherPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(AGE) < 3;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(crop.slowness) == 0 && grows(state, level, pos)) {
            level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), Block.UPDATE_CLIENTS);
        }
    }

    /** Is this length of line where its crop grows? */
    boolean grows(BlockState state, ServerLevel level, BlockPos pos) {
        if (!state.getValue(WATERLOGGED) || !level.getBiome(pos).is(SALT_WATER)) {
            return false;
        }
        if (crop == Crop.KELP) {
            return level.getBrightness(LightLayer.SKY, pos) >= 9;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).is(this)) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < 3) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            SeaFarmBlocks.harvest(server, pos, player, crop.table);
            level.setBlock(pos, state.setValue(AGE, 0), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.WET_GRASS_BREAK, SoundSource.BLOCKS, 1, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
