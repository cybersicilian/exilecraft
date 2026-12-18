package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The throne in the sanctum of the Fortress of Solitude (docs/places/fortress-of-solitude.md). A lieutenant's Signet,
 * or the Sexton's Register, pressed into its arm ({@link LichLordRegistry#SIGNETS}) raises the Pale Court behind the
 * keep and calls the Dread Lich onto it ({@link PaleCourt#call}). What was pressed in stays ({@link #SIGNET}) while he
 * stands: a court left empty puts him back under with it still here, and a bare hand calls him again; a kill spends it.
 */
public class LichThroneBlock extends Block {
    /** The way whoever sits it would face: down the hall. The court rises the other way. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty SIGNET = BooleanProperty.create("signet");

    public LichThroneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(SIGNET, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SIGNET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(SIGNET) || !stack.is(LichLordRegistry.SIGNETS)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        if (PaleCourt.call(server, player, pos, state.getValue(FACING)) == null) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.PLACE);
            return ItemInteractionResult.FAIL;
        }
        stack.consume(1, player);
        server.setBlock(pos, state.setValue(SIGNET, true), Block.UPDATE_ALL);
        return ItemInteractionResult.SUCCESS;
    }

    /** The signet is still here and he is not: a bare hand calls him again. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(SIGNET)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && !PaleCourt.standing(server, pos, state.getValue(FACING))) {
            PaleCourt.call(server, player, pos, state.getValue(FACING));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The signet is spent (he fell): the throne's arm is empty. */
    public static void spend(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LichThroneBlock && state.getValue(SIGNET)) {
            level.setBlock(pos, state.setValue(SIGNET, false), Block.UPDATE_ALL);
        }
    }
}
