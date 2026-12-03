package com.cybersicilian.exile_legends.realm.toll;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A realm's toll post (#1914): a stout post at the side of a road where it crosses a border, its boom
 * ({@link TollBarBlock}) across the road, and on top a board in the arms of the realm you are entering with its toll
 * painted under them. {@code FACING} points across the road, the way the boom runs; the road runs along its left and
 * right. Walk up to the boom with goods and the toll comes out of your purse and the boom lifts; use the post to pay
 * from a step away. With no goods it lifts for free. Going round it is smuggling, and allowed. A road the law shuts
 * has its boom chained down ({@code law=shut}). The work is {@link TollPostEntity}'s.
 */
public class TollPostBlock extends BaseEntityBlock {
    public static final MapCodec<TollPostBlock> CODEC = simpleCodec(TollPostBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Law> LAW = EnumProperty.create("law", Law.class);
    /** The post and its board, which stands across the boom's line so the road sees its faces. */
    private static final VoxelShape ALONG_Z = Shapes.or(Block.box(5, 0, 5, 11, 24, 11), Block.box(7, 14, 2, 9, 26, 14));
    private static final VoxelShape ALONG_X = Shapes.or(Block.box(5, 0, 5, 11, 24, 11), Block.box(2, 14, 7, 14, 26, 9));

    /** The law the post keeps, as its board and boom show it. */
    public enum Law implements StringRepresentable {
        FREE, TOLLED, SHUT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public TollPostBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
                .setValue(LAW, Law.FREE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, LAW);
    }

    /** Set down by hand, the boom runs away from whoever sets it, across the road in front of them. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof TollPostEntity post) {
            post.settle(server);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TollPostEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, TollInit.POST_ENTITY.get(),
                (l, p, s, post) -> post.tick((ServerLevel) l, s));
    }

    /** One click pays the toll for what you carry, and the boom lifts. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof TollPostEntity post) {
            post.pay(sp, state, true);
        }
        return InteractionResult.CONSUME;
    }

    /** The boom goes with the post. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) TollPostEntity.clearBoom(level, pos, state.getValue(FACING));
        super.onRemove(state, level, pos, newState, moved);
    }
}
