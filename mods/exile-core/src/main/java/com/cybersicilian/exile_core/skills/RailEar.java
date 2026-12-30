package com.cybersicilian.exile_core.skills;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import static net.minecraft.core.Direction.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FeatKit.*;

/** Follow joined faces only, never load distant chunks or listen to traffic on a parallel track. */
final class RailEar {
    static boolean listen(PerkAction c) {
        if (!(c.s.getBlock() instanceof BaseRailBlock)) return ModList.get().isLoaded("create") && Pipes.listen(c);
        var carts = c.l.getEntitiesOfClass(AbstractMinecart.class, new AABB(c.b).inflate(96),
                cart -> cart.getDeltaMovement().lengthSqr() > .0001);
        if (carts.isEmpty()) return false;
        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(c.b);
        while (!queue.isEmpty() && visited.size() < 192) {
            var at = queue.remove();
            if (!visited.add(at)) continue;
            var shape = shape(c, at);
            if (shape == null) continue;
            for (var cart : carts) {
                var pos = cart.blockPosition();
                if (pos.equals(at) || pos.below().equals(at) && shape.isAscending() && shape(c, pos) == null) {
                    sound(c.p, SoundEvents.MINECART_RIDING, .8f);
                    glance(c.p, cart);
                    return c.say(label(cart));
                }
            }
            for (var side : Direction.Plane.HORIZONTAL) {
                int rise = height(shape, side);
                if (rise < 0) continue;
                for (int other = 0; other <= 1; other++) {
                    var next = at.relative(side).offset(0, rise - other, 0);
                    if (visited.contains(next)) continue;
                    var match = shape(c, next);
                    if (match != null && height(match, side.getOpposite()) == other) queue.add(next);
                }
            }
        }
        return false;
    }

    private static RailShape shape(PerkAction c, BlockPos pos) { return shape(c.l,pos,null); }

    static RailShape shape(net.minecraft.server.level.ServerLevel level, BlockPos pos, AbstractMinecart cart) {
        if (!level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof BaseRailBlock rail ? rail.getRailDirection(state,level,pos,cart) : null;
    }

    static int height(RailShape shape, Direction d) {
        if (d.getAxis().isVertical()) return -1;
        return switch (shape) {
            case ASCENDING_NORTH -> slope(d, NORTH);
            case ASCENDING_SOUTH -> slope(d, SOUTH);
            case ASCENDING_EAST -> slope(d, EAST);
            case ASCENDING_WEST -> slope(d, WEST);
            case NORTH_SOUTH -> d.getAxis() == Direction.Axis.Z ? 0 : -1;
            case EAST_WEST -> d.getAxis() == Direction.Axis.X ? 0 : -1;
            case NORTH_WEST -> d == NORTH || d == WEST ? 0 : -1;
            case NORTH_EAST -> d == NORTH || d == EAST ? 0 : -1;
            case SOUTH_WEST -> d == SOUTH || d == WEST ? 0 : -1;
            case SOUTH_EAST -> d == SOUTH || d == EAST ? 0 : -1;
        };
    }

    private static int slope(Direction d, Direction high) {
        return d == high ? 1 : d == high.getOpposite() ? 0 : -1;
    }

    private static final class Pipes {
        static boolean listen(PerkAction c) {
            var seen = new HashSet<BlockPos>();
            var queue = new ArrayDeque<BlockPos>();
            queue.add(c.b);
            while (!queue.isEmpty() && seen.size() < 128) {
                var at = queue.remove();
                if (!seen.add(at)) continue;
                var pipe = transport(c, at);
                if (pipe == null) continue;
                var state = c.l.getBlockState(at);
                for (Direction side : Direction.values()) {
                    if (!pipe.canHaveFlowToward(state, side)) continue;
                    var flow = pipe.getFlow(side);
                    if (flow != null && !flow.fluid.isEmpty()) {
                        sound(c.p, SoundEvents.BUCKET_FILL, .8f);
                        guide(c.p, at);
                        return c.say(flow.fluid.getHoverName().getString());
                    }
                    var next = at.relative(side);
                    if (seen.contains(next)) continue;
                    var other = transport(c, next);
                    if (other != null && other.canHaveFlowToward(c.l.getBlockState(next), side.getOpposite())) queue.add(next);
                }
            }
            return false;
        }
        private static com.simibubi.create.content.fluids.FluidTransportBehaviour transport(PerkAction c, BlockPos at) {
            if (!c.l.hasChunkAt(at)) return null;
            return com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(c.l, at,
                    com.simibubi.create.content.fluids.FluidTransportBehaviour.TYPE);
        }
    }
}
