package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.vitals.PodFitting;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A cryopod in the Wake Hall: two blocks tall, a sleeper's casket with a glass door on its front. The lower half
 * holds the {@link CryopodBlockEntity}, which runs the wake cycle and shows the sleeper's Iteration on its panel;
 * the upper half is shell only. The door is drawn by the block entity's renderer so it can swing open; while it's
 * shut it's solid, so whoever is inside stays inside until the pod lets them go.
 */
public class CryopodBlock extends BaseEntityBlock {
    public static final MapCodec<CryopodBlock> CODEC = simpleCodec(CryopodBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        // Built facing north (the door on the z=0 side), then turned for the other three.
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape back = box(facing, 0, 0, 14, 16, 16, 16);
            VoxelShape sides = Shapes.or(box(facing, 0, 0, 0, 2, 16, 14), box(facing, 14, 0, 0, 16, 16, 14));
            VoxelShape door = box(facing, 2, 0, 0, 14, 16, 2);
            VoxelShape lower = Shapes.or(box(facing, 0, 0, 0, 16, 1, 16), back, sides);
            VoxelShape upper = Shapes.or(box(facing, 0, 14, 0, 16, 16, 16), back, sides);
            SHAPES.put(facing, new VoxelShape[]{lower, Shapes.or(lower, door), upper, Shapes.or(upper, door)});
        }
    }

    /** A box given for a north-facing pod, turned to face the given way. */
    private static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    public CryopodBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape[] s = SHAPES.get(state.getValue(FACING));
        int i = (state.getValue(HALF) == DoubleBlockHalf.LOWER ? 0 : 2) + (state.getValue(OPEN) ? 0 : 1);
        return s[i];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new CryopodBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, FrontierRegistries.CRYOPOD_ENTITY.get(), CryopodBlockEntity::serverTick);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }

    /**
     * A Heart Container is fitted here, into the pattern the pod rebuilds its sleeper from (#1176, {@link PodFitting}),
     * and the panel shows the count. Not while the pod is waking someone.
     */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!PodFitting.fits(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (!(level.getBlockEntity(lower) instanceof CryopodBlockEntity pod)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp) {
            if (pod.busy()) Cue.no(sp, Why.BUSY);
            else if (PodFitting.fit(sp, stack)) pod.fitted(sp);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A pod not mid-wake is where one sleeper hands over to another (docs/characters.md): using it opens the register. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (level.getBlockEntity(lower) instanceof CryopodBlockEntity pod && pod.busy()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Characters.openRegister(sp);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sets both halves open or shut. */
    static void setOpen(Level level, BlockPos lower, boolean open) {
        for (BlockPos p : new BlockPos[]{lower, lower.above()}) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof CryopodBlock && s.getValue(OPEN) != open) {
                level.setBlock(p, s.setValue(OPEN, open), Block.UPDATE_ALL);
            }
        }
    }
}
