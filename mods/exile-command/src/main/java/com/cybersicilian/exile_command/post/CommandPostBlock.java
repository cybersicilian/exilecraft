package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_command.CommandConfig;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The command post: a map table. Used where its rules hold, it opens the tactical view. Used with a spotter's glass
 * (#2983) it takes the glass as a fitting ({@link #SPOTTER}): its view can then call fire control's cannons on a spot.
 * Broken, it gives the glass back.
 */
public final class CommandPostBlock extends Block {
    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (PostRules.commons()) lines.add(Component.translatable("message.exile_command.room_hint"));
        lines.add(Component.translatable("message.exile_command.height_hint", CommandConfig.minElevation()));
        lines.add(Component.translatable("message.exile_command.controls_hint"));
    }

    /** A spotter's glass is fitted. */
    public static final BooleanProperty SPOTTER = BooleanProperty.create("spotter");

    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 11, 0, 16, 14, 16),
            Block.box(1, 0, 1, 3, 11, 3), Block.box(13, 0, 1, 15, 11, 3),
            Block.box(1, 0, 13, 3, 11, 15), Block.box(13, 0, 13, 15, 11, 15));

    public CommandPostBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SPOTTER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPOTTER);
    }

    /** Whether the post at {@code pos} has a spotter's glass fitted. */
    public static boolean spotter(BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.hasProperty(SPOTTER) && s.getValue(SPOTTER);
    }

    /** A spotter's glass fits a post that has none; anything else in hand opens the view as an empty hand would. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(com.cybersicilian.exile_command.CommandRegistries.SPOTTERS_GLASS.get()) || state.getValue(SPOTTER)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(SPOTTER, true), Block.UPDATE_ALL);
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel server)) return InteractionResult.PASS;
        Optional<Component> problem = PostRules.problem(server, pos);
        if (problem.isPresent()) {
            Cue.no(sp, pos, Why.PLACE);
            // Inspect the survey on the table. Keep the actual height and required height together.
            Words.read(sp, getName(), problem.get());
            return InteractionResult.CONSUME;
        }
        Sessions.open(sp, pos);
        return InteractionResult.CONSUME;
    }
}
