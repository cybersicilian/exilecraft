package com.cybersicilian.exile_frontier.eldritch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The eye stone (#2380): it knows when it is watched. While a player within {@value #REACH} blocks looks straight at
 * it with nothing in the way, it is {@link #WATCHED}: its eye lights (the tell) and it gives a full redstone signal
 * on every side. Look away and it goes dark. So a door can open for a glance, or shut for one.
 *
 * <p>It checks every {@value #EVERY} ticks only while a player is near; with nobody near it sleeps until a random
 * tick or a placement wakes it, so the islands' thousands of eyes cost nothing.
 */
public final class EyeStoneBlock extends Block {
    public static final BooleanProperty WATCHED = BooleanProperty.create("watched");
    /** How far it sees a watcher, how often it looks (ticks), and how tight the gaze must be (cosine of the angle). */
    static final int REACH = 16, EVERY = 10;
    static final double GAZE = 0.985;

    public EyeStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WATCHED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATCHED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(this)) level.scheduleTick(pos, this, EVERY);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, EVERY);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Vec3 centre = Vec3.atCenterOf(pos);
        boolean near = false, watched = false;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.distanceToSqr(centre) > REACH * REACH) continue;
            near = true;
            if (looksAt(player.getEyePosition(), player.getLookAngle(), pos) && sees(level, player, pos)) {
                watched = true;
                break;
            }
        }
        if (state.getValue(WATCHED) != watched) level.setBlock(pos, state.setValue(WATCHED, watched), Block.UPDATE_ALL);
        if (near) level.scheduleTick(pos, this, EVERY);
    }

    /** Whether a gaze from {@code eye} along the unit vector {@code look} points at the block at {@code pos}. */
    static boolean looksAt(Vec3 eye, Vec3 look, BlockPos pos) {
        Vec3 to = Vec3.atCenterOf(pos).subtract(eye);
        double distance = to.length();
        return distance < 1.0e-3 || to.scale(1.0 / distance).dot(look) >= GAZE;
    }

    /** Whether nothing solid stands between the player's eye and the block. */
    private static boolean sees(ServerLevel level, ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = level.clip(new ClipContext(player.getEyePosition(), Vec3.atCenterOf(pos),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(WATCHED) ? 15 : 0;
    }
}
