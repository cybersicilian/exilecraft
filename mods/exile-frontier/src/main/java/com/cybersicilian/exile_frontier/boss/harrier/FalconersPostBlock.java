package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The falconer's post (docs/bosses/15-iron-harrier.md § Summon and arena, #3001): the post at the middle of the Eyrie's
 * mews deck that the lure is swung from. A Falconer's Lure used on it calls the Harrier down its own shaft, and the
 * fight is the Eyrie's ({@link HarrierEyrie}): the lamps, the iris, the nets, the mast. It faces the launch mast, and
 * that facing is how the Eyrie reads which way it was turned when it was placed. Any other hand is shown the lure.
 */
public class FalconersPostBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<FalconersPostBlock> CODEC = simpleCodec(FalconersPostBlock::new);
    private static final VoxelShape SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);
    private static final double ALONE = 128.0;

    public FalconersPostBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (!stack.is(HarrierRegistry.FALCONERS_LURE.get())) {
            if (sp != null) Cue.want(sp, pos, new ItemStack(HarrierRegistry.FALCONERS_LURE.get())); // the post wants its lure
            return ItemInteractionResult.FAIL;
        }
        HarrierEyrie eyrie = HarrierEyrie.at(server, pos);
        boolean taken = !server.getEntitiesOfClass(IronHarrierEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty();
        if (eyrie == null || taken || FalconersLureItem.callAt(server, player, eyrie) == null) {
            if (sp != null) {
                sp.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, Why.PLACE);
            }
            return ItemInteractionResult.FAIL;
        }
        stack.consume(1, player);
        return ItemInteractionResult.CONSUME;
    }
}
