package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.lockpick.LockRules;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Find a unique lateral partner. The secondary block gets no interaction event, so check both locks here. */
public final class PairedOpenings {
    private PairedOpenings() {}

    public static List<BlockPos> find(Level level, BlockPos origin, Player player) {
        List<BlockPos> single = List.of(origin);
        if (!(level instanceof ServerLevel server) || !level.hasChunkAt(origin)) return single;
        BlockState first = level.getBlockState(origin);
        if (!first.hasProperty(BlockStateProperties.HORIZONTAL_FACING) || !allowed(server, origin, player)) return single;
        Direction right = first.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        BlockPos a = origin.relative(right), b = origin.relative(right.getOpposite());
        boolean leftHinge = first.getBlock() instanceof DoorBlock && first.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT;
        boolean toRight = matches(level, a, first, leftHinge);
        boolean toLeft = matches(level, b, first, !leftHinge);
        if (toRight == toLeft) return single;
        BlockPos mate = toRight ? a : b;
        // A row of three gates or hatches has no unique pairing from both directions.
        if (!(first.getBlock() instanceof DoorBlock)
                && matches(level, mate.relative(toRight ? right : right.getOpposite()), first, true)) return single;
        return allowed(server, mate, player) ? List.of(origin, mate) : single;
    }

    private static boolean matches(Level level, BlockPos pos, BlockState first, boolean hingeMatches) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState second = level.getBlockState(pos);
        if (!second.is(first.getBlock())) return false;
        Direction facing = first.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction other = second.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (first.getBlock() instanceof FenceGateBlock) return facing.getAxis() == other.getAxis();
        if (facing != other) return false;
        if (first.getBlock() instanceof DoorBlock) {
            return hingeMatches && first.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && second.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && first.getValue(DoorBlock.HINGE) != second.getValue(DoorBlock.HINGE);
        }
        return first.getBlock() instanceof TrapDoorBlock && first.getValue(TrapDoorBlock.HALF) == second.getValue(TrapDoorBlock.HALF);
    }

    private static boolean allowed(ServerLevel level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer p) return !Locks.keepsOut(level, pos, p);
        return Locks.at(level, pos).filter(lock -> LockRules.shut(lock.nightly(), level.getDayTime())).isEmpty();
    }
}
