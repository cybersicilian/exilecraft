package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Weighing Hall's altar and the great scales on it (docs/bosses/27-anu.md § Summon and arena, #3099). A Canopic
 * Heart set in its left pan sinks the pan, cracks the floor seal before it, and Anu rises out of the floor
 * ({@link AnuHall#wake}). It faces down the hall, and that facing is how the hall reads which way it was turned when it
 * was placed.
 *
 * <p>Its {@link #PAN} says where the heart is:
 * <ul>
 *   <li>{@link Pan#EMPTY}: the scales hang level and the left pan is bare. It takes a Canopic Heart; any other hand
 *   is shown one.</li>
 *   <li>{@link Pan#SUNK}: the heart weighs the pan down while he is up.</li>
 *   <li>{@link Pan#HEART}: the hall emptied and he sank back, and the heart came back to the pan: it is not spent on
 *   a reset, only on a kill. A bare hand on the altar presses the pan down again and he rises.</li>
 * </ul>
 */
public class WeighingAltarBlock extends HorizontalDirectionalBlock {
    /** Where the heart is. */
    public enum Pan implements StringRepresentable {
        EMPTY, HEART, SUNK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<WeighingAltarBlock> CODEC = simpleCodec(WeighingAltarBlock::new);
    public static final EnumProperty<Pan> PAN = EnumProperty.create("pan", Pan.class);
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 16.0, 14.0);

    public WeighingAltarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PAN, Pan.EMPTY));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PAN);
    }

    /** Set by hand, it looks down the hall away from whoever set it, as the hall's own looks from its north wall. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** The heart in the pan glows. */
    public static int light(BlockState state) {
        return state.getValue(PAN) == Pan.EMPTY ? 0 : 7;
    }

    /** A Canopic Heart set in the empty left pan. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(PAN) != Pan.EMPTY) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        if (!stack.is(AnuRegistry.CANOPIC_HEART.get())) {
            if (sp != null) Cue.want(sp, pos, new ItemStack(AnuRegistry.CANOPIC_HEART.get())); // the pan wants its heart
            return ItemInteractionResult.FAIL;
        }
        if (!wake(server, pos, player)) return ItemInteractionResult.FAIL;
        stack.consume(1, player);
        return ItemInteractionResult.CONSUME;
    }

    /** A bare hand on the altar while the heart rests in its pan (after a reset): the pan is pressed down again. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(PAN) != Pan.HEART) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        return wake(server, pos, player) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }

    /** The pan sinks and he rises, unless he is already up or the altar stands in no hall he can rise in. */
    private static boolean wake(ServerLevel server, BlockPos pos, Player player) {
        AnuHall hall = AnuHall.at(server, pos);
        if (hall != null && hall.wake(server, player) != null) return true;
        if (player instanceof ServerPlayer sp) {
            sp.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F);
            Cue.no(sp, pos, Why.PLACE);
        }
        return false;
    }
}
