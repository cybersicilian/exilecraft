package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_core.cue.Cue;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The keyhole at the Great Dial's arbor (docs/bosses/16-escapement.md § Summon; #3453): the Winding Key is wound in it
 * ({@link WindingKeyItem}). Wound through, the arbor opens ({@link #OPEN}): the block stands aside (no collision) and
 * the Escapement climbs out of the shaft where it was; the dial's centre is the keyhole. It closes again when no clock
 * stands near it (a kill or a wipe), looked for every {@link #LOOK} ticks while it is open. Any other hand is shown the
 * key. It is the dial's own plate: it never breaks.
 */
public class DialKeyholeBlock extends Block {
    public static final MapCodec<DialKeyholeBlock> CODEC = simpleCodec(DialKeyholeBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    /** Ticks between an open arbor's looks for its clock, and how near the clock counts. */
    static final int LOOK = 100;
    static final double NEAR = 64.0;

    public DialKeyholeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    /** Open, the arbor is a shaft the clock stands in. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    /** The arbor opens for the clock; it looks for it from now on. */
    static void open(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DialKeyholeBlock) || state.getValue(OPEN)) return;
        level.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), LOOK);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (state.getValue(OPEN) && !level.isClientSide) level.scheduleTick(pos, this, LOOK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) return;
        boolean clock = !level.getEntitiesOfClass(EscapementEntity.class, new AABB(pos).inflate(NEAR),
                e -> e.isAlive() || e.isDeadOrDying() && !e.isRemoved()).isEmpty();
        if (clock) level.scheduleTick(pos, this, LOOK);
        else level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_ALL);
    }

    /** A hand without the key is shown it; the key itself winds from its own use ({@link WindingKeyItem#useOn}). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(EscapementRegistry.WINDING_KEY.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp && !state.getValue(OPEN)) {
            Cue.want(sp, pos, new ItemStack(EscapementRegistry.WINDING_KEY.get()));
        }
        return level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL;
    }
}
