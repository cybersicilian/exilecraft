package com.cybersicilian.exile_genomics.library;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The seed library's cabinet ({@link SeedLibrary}): drawers on its face, turned to whoever set it down. */
public final class SeedLibraryBlock extends BaseEntityBlock {
    static final MapCodec<SeedLibraryBlock> CODEC = simpleCodec(SeedLibraryBlock::new);
    static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public SeedLibraryBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) { return state.setValue(FACING, rot.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SeedLibraryEntity(pos, state); }

    /** Empty hand: the board; sneaking, every packet and seed you carry goes in. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof SeedLibraryEntity library && player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) SeedLibrary.putAll(sp, library);
            else SeedLibrary.open(sp, library);
        }
        return InteractionResult.CONSUME;
    }

    /** A packet or a seed in hand goes in; with anything else in hand the board stands up as for an empty hand. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!SeedLibrary.accepts(held) || !(level.getBlockEntity(pos) instanceof SeedLibraryEntity library)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) SeedLibrary.put(sp, library, held);
        return ItemInteractionResult.CONSUME;
    }

    /** Broken, everything comes out packed in seed packets. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SeedLibraryEntity library) {
            for (ItemStack s : library.packAll(level)) Block.popResource(level, pos, s);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
