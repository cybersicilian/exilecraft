package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The lapidary wheel (#683, docs/gemcutting-and-jewelry.md § "The lapidary wheel"): a flat lap on a bench. A rough
 * stone, a parcel of a mineral's bulk, or a cut gem to raise is set on it by use; after that each use grinds the cell
 * aimed at ({@link LapidaryWheelBlockEntity#grind}), whatever is in hand. Sneak-use with an empty hand lifts what is
 * on the lap back off. {@link #FACING} is the way the cutter faced when placing it, so the stone's face reads the
 * right way up to them ({@link PixelFace}); {@code client/LapidaryWheelRenderer} draws the stone and its chalk.
 */
public class LapidaryWheelBlock extends BaseEntityBlock {
    public static final MapCodec<LapidaryWheelBlock> CODEC = simpleCodec(LapidaryWheelBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** The lap's height: the bench top the stone lies on. */
    public static final double HEIGHT = 12.0 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);

    public LapidaryWheelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LapidaryWheelBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel
                && !wheel.set(server, stack)) {
            int[] px = PixelFace.pixel(state.getValue(FACING), pos, hit.getLocation());
            wheel.grind(server, px[0], px[1]);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel) {
            if (player.isShiftKeyDown()) {
                wheel.lift(server);
            } else {
                int[] px = PixelFace.pixel(state.getValue(FACING), pos, hit.getLocation());
                wheel.grind(server, px[0], px[1]);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel) {
            wheel.contents().forEach(s -> Block.popResource(level, pos, s));
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
