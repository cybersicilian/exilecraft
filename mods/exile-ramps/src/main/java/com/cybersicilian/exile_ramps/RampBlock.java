package com.cybersicilian.exile_ramps;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.mojang.serialization.MapCodec;

/**
 * An Eco-style ramp: {@link #LENGTH} blocks long, climbing one block, so mounts, carts and walkers ride up a gentle
 * slope instead of jumping (see {@link RampShapes}). {@code facing} is the way it climbs, taken from where the placer
 * looks, so you face the step you are ramping onto.
 *
 * <p>One placement lays the whole ramp, like a bed: the clicked spot is the top piece against the step, and the rest
 * run back toward you. Placed against the side of a crossing ramp it lays a corner instead ({@link RampUnit}). It needs
 * that many replaceable blocks; anyone standing there is lifted onto it. Break any piece and the whole ramp or corner
 * goes, dropping one ramp.
 *
 * <p>Each piece is made of a stairs block ({@link RampBlockEntity}, {@link RampMaterial}) and breaks, sounds, resists
 * blasts and burns like that stairs' base block; the client model wears its textures.
 */
public class RampBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock, EntityBlock {
    /** Blocks of run for one block of rise. */
    public static final int LENGTH = 4;
    public static final MapCodec<RampBlock> CODEC = simpleCodec(RampBlock::new);
    /** 1 at the foot of the ramp, {@link #LENGTH} against the step. */
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 1, LENGTH);
    /** Straight, or the diagonal cell of a corner: outer (hip) or inner (valley), left or right as stairs are. */
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public RampBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PIECE, LENGTH)
                .setValue(SHAPE, StairsShape.STRAIGHT).setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PIECE, SHAPE, WATERLOGGED);
    }

    // --- shapes ---

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RampShapes.outline(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RampShapes.collision(state);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return RampShapes.occlusion(state);
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return type == PathComputationType.WATER && state.getFluidState().isSource();
    }

    // --- material: the piece behaves like the block its stairs are cut from ---

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RampBlockEntity(pos, state);
    }

    private static BlockState base(BlockGetter level, BlockPos pos) {
        return RampMaterial.base(RampBlockEntity.materialAt(level, pos));
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return base(level, pos).getDestroyProgress(player, level, pos);
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return base(level, pos).canHarvestBlock(level, pos, player);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return base(level, pos).getSoundType(level, pos, entity);
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return base(level, pos).getExplosionResistance(level, pos, explosion);
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return base(level, pos).getFlammability(level, pos, face);
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return base(level, pos).getFireSpreadSpeed(level, pos, face);
    }

    @Override
    public MapColor getMapColor(BlockState state, BlockGetter level, BlockPos pos, MapColor defaultColor) {
        return base(level, pos).getMapColor(level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return RampItem.of(RampBlockEntity.materialAt(level, pos));
    }

    // --- placement: one click lays the whole ramp, or a corner where it meets a crossing ramp ---

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos top = context.getClickedPos();
        RampUnit unit = RampUnit.plan(level, top, context.getHorizontalDirection(), p -> p.equals(top) || free(level, p));
        return unit == null ? null : withWater(unit.stateAt(defaultBlockState(), top), level, top);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        // The same plan getStateForPlacement made: the placer still looks the same way, and only pos has changed.
        Direction uphill = placer != null ? placer.getDirection() : Direction.NORTH;
        RampUnit unit = RampUnit.plan(level, pos, uphill, p -> p.equals(pos) || free(level, p));
        if (unit == null) unit = RampUnit.at(level, pos, state);
        Block material = RampItem.materialOf(stack);
        for (BlockPos cell : unit.cells()) {
            if (!cell.equals(pos)) level.setBlock(cell, withWater(unit.stateAt(defaultBlockState(), cell), level, cell), Block.UPDATE_ALL);
            if (level.getBlockEntity(cell) instanceof RampBlockEntity be) be.place(material, unit);
        }
        liftStandersOnto(level, unit);
    }

    private static boolean free(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).canBeReplaced();
    }

    /** Anyone standing where the ramp went down is set on its surface instead of inside it. */
    private static void liftStandersOnto(Level level, RampUnit unit) {
        for (BlockPos at : unit.cells()) {
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof RampBlock)) continue;
            double surface = at.getY() + RampShapes.surface(state.getValue(PIECE), 1);
            for (Entity e : level.getEntities((Entity) null, new AABB(at), e -> !e.isSpectator() && e.getY() < surface)) {
                e.teleportTo(e.getX(), surface, e.getZ());
            }
        }
    }

    private static BlockState withWater(BlockState state, LevelReader level, BlockPos pos) {
        return state.setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    // --- one unit: removing any cell, however it goes, takes the rest without drops; each cell's loot is one ramp ---

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        RampUnit unit = !level.isClientSide && !newState.is(this) ? RampUnit.at(level, pos, state) : null;
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (unit == null) return;
        for (BlockPos cell : unit.cells()) {
            BlockState there = level.getBlockState(cell);
            if (there.is(this) && unit.equals(RampUnit.at(level, cell, there))) {
                level.setBlock(cell, there.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    // --- water (facing rotates and mirrors in HorizontalDirectionalBlock) ---

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }
}
