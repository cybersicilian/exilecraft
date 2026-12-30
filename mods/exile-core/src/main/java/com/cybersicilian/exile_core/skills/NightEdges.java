package com.cybersicilian.exile_core.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Dark Eyes. Trace visible jambs and the lip of a drop for the wearer alone. */
final class NightEdges {
    private NightEdges() {}

    static void show(ServerPlayer player, ServerLevel level) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        BlockPos feet = player.blockPosition();
        int rays = 0, shown = 0;
        for (BlockPos pos : BlockPos.withinManhattan(feet, 6, 2, 6)) {
            Vec3 floor = Vec3.atBottomCenterOf(pos);
            Vec3 delta = floor.add(0, 1, 0).subtract(eye);
            if (delta.dot(look) <= 0 || delta.lengthSqr() > 49 || !level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            boolean door = state.is(BlockTags.DOORS);
            if (door && level.getBlockState(pos.below()).is(BlockTags.DOORS)) continue;
            if (!door && (!state.isAir() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP))) continue;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(side);
                if (!level.hasChunkAt(next)) continue;
                Vec3 edge = floor.relative(side, 0.45).add(0, 0.08, 0);
                boolean jamb = level.getBlockState(next).isSolidRender(level, next)
                        && level.getBlockState(next.above()).isSolidRender(level, next.above());
                if (jamb) {
                    if (!door && (!level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.relative(side.getClockWise()))
                            || !level.isEmptyBlock(pos.relative(side.getCounterClockWise()))
                            || !level.getBlockState(pos.relative(side.getOpposite())).isSolid())) continue;
                    edge = edge.add(0, 0.92, 0);
                } else if (door || !level.isEmptyBlock(next) || !level.isEmptyBlock(next.below())
                        || !level.isEmptyBlock(next.below(2))) continue;
                if (++rays > 16) return;
                var hit = level.clip(new ClipContext(eye, edge, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.MISS && !hit.getBlockPos().equals(pos)) continue;
                if (hit.getType() != HitResult.Type.MISS) edge = hit.getLocation().lerp(eye, 0.015);
                for (int step = -1; step <= 1; step++) {
                    Vec3 point = edge.relative(jamb ? Direction.UP : side.getClockWise(), step * (jamb ? 0.72 : 0.3));
                    level.sendParticles(player, ParticleTypes.END_ROD, false, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                }
                if (++shown == 6) return;
            }
        }
    }
}
