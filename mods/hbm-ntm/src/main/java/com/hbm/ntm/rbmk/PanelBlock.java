package com.hbm.ntm.rbmk;

import com.hbm.ntm.api.ReactorCrew;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A piece of the RBMK console's world panel (plan § 2.1, "Diegetic"; upstream {@code TileEntityRBMKLever},
 * {@code ...KeyPad}, {@code ...Gauge} and the console's AZ-5): a block that faces you and is worked by where you press
 * on its face, never by a screen and never by a sneak mode. Each works the running reactor whose console is nearest,
 * within {@link #REACH} blocks.
 */
public abstract class PanelBlock extends HorizontalDirectionalBlock {
    /** How far from the console a panel piece reaches. */
    public static final int REACH = 16;
    /** Engineering XP for working a control. */
    static final double CONTROL_XP = 1;

    protected PanelBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /**
     * Where on the front face the press landed, as (across, up), each 0 to 1, across running left to right as the
     * presser sees it; null when the press was on another face.
     */
    static double[] onFace(BlockState state, BlockHitResult hit) {
        Direction front = state.getValue(FACING);
        if (hit.getDirection() != front) return null;
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerWithOffset(hit.getBlockPos(), 0, 0, 0));
        double across = switch (front) {
            case NORTH -> 1 - local.x;
            case SOUTH -> local.x;
            case WEST -> local.z;
            default -> 1 - local.z;
        };
        return new double[] {Math.max(0, Math.min(1, across)), Math.max(0, Math.min(1, local.y))};
    }

    /** The running reactor this piece works, or a refusal to {@code player}. */
    static Optional<RbmkReactor> reactor(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Optional<RbmkReactor> r = RbmkReactors.near(level, pos, REACH);
        if (r.isEmpty()) ReactorCrew.get().refused(player, pos, ReactorCrew.Refusal.NO_REACTOR);
        return r;
    }
}
