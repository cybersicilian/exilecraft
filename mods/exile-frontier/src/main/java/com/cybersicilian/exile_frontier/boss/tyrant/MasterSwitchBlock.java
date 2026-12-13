package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_core.cue.Cue;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Master Switch at the throne spire's base (docs/bosses/18-arc-tyrant.md § Summon and arena, Call; #3459): a
 * knife switch that takes a Fulgurium fuse plate ({@link FusePlateItem}). Held closed, it calls the Arc Tyrant down
 * the throne, whose foot is the block behind the switch ({@link #throne}). It stays {@link #CLOSED} while a Tyrant
 * stands near and springs open once none does (a kill or a wipe), looked for every {@link #LOOK} ticks. Any other hand
 * is shown the plate. It is the Ring Main's own gear: it never breaks.
 */
public class MasterSwitchBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<MasterSwitchBlock> CODEC = simpleCodec(MasterSwitchBlock::new);
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");
    static final int LOOK = 100;
    static final double NEAR = 64.0;

    public MasterSwitchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(CLOSED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CLOSED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** The throne's foot: the block the switch's back is against. */
    static BlockPos throne(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING).getOpposite());
    }

    /** The switch is thrown: it looks for its Tyrant from now on. */
    static void close(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof MasterSwitchBlock) || state.getValue(CLOSED)) return;
        level.setBlock(pos, state.setValue(CLOSED, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), LOOK);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (state.getValue(CLOSED) && !level.isClientSide) level.scheduleTick(pos, this, LOOK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(CLOSED)) return;
        boolean tyrant = !level.getEntitiesOfClass(ArcTyrantEntity.class, new AABB(pos).inflate(NEAR),
                e -> e.isAlive() || e.isDeadOrDying() && !e.isRemoved()).isEmpty();
        if (tyrant) {
            level.scheduleTick(pos, this, LOOK);
        } else {
            level.setBlock(pos, state.setValue(CLOSED, false), Block.UPDATE_ALL);
            TyrantRig.sound(level, net.minecraft.world.phys.Vec3.atCenterOf(pos), TyrantRig.S_BREAKER_RETURN, 2.0F, 0.7F);
        }
    }

    /** A hand without the plate is shown it; the plate itself closes the switch from its own use. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(TyrantRegistry.FUSE_PLATE.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp && !state.getValue(CLOSED)) {
            Cue.want(sp, pos, new ItemStack(TyrantRegistry.FUSE_PLATE.get()));
        }
        return level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL;
    }
}
