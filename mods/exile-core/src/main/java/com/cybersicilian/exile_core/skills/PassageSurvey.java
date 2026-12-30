package com.cybersicilian.exile_core.skills;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.AABB;

/** Only an exhausted search behind the mouth of a tunnel proves a dead end. */
final class PassageSurvey {
    private static final int BUDGET = 1024;
    private record Step(BlockPos pos, boolean entered) {}

    static boolean inspect(PerkAction c) {
        var start = c.p.blockPosition();
        var facing = c.p.getDirection();
        var queue = new ArrayDeque<Step>();
        var seen = new HashSet<BlockPos>();
        var first = start.relative(facing);
        if (!c.l.hasChunkAt(first)) return c.say("?");
        var opening = landing(c, first);
        if (opening == null) return c.say("Dead end");
        queue.add(new Step(opening, false));
        seen.add(opening);
        boolean uncertain = false;
        while (!queue.isEmpty()) {
            var step = queue.remove();
            var pos = step.pos();
            if (!pos.closerThan(start, 2) && c.l.canSeeSky(pos.above())) return FeatKit.guide(c.p, pos);
            boolean entered = step.entered() || !pos.closerThan(start, 3);
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                boolean shaft = side.getAxis().isVertical();
                if (!shaft && !entered && side == facing.getOpposite()) continue;
                if (!c.l.hasChunkAt(next)) {
                    uncertain = true;
                    continue;
                }
                if (shaft && !climb(c, pos) && !climb(c, next)) continue;
                var at = shaft ? (clear(c, next) && (climb(c, next) || floor(c, next)
                        || side == Direction.UP && climb(c, pos)) ? next : null) : landing(c, next);
                if (at == null || seen.contains(at)) continue;
                // Crossing the entrance plane beside the surveyed opening means a second way out.
                int depth = (at.getX() - start.getX()) * facing.getStepX()
                        + (at.getZ() - start.getZ()) * facing.getStepZ();
                if (depth <= 0) {
                    if (entered && !at.closerThan(start, 2)) return FeatKit.guide(c.p, at);
                    continue;
                }
                seen.add(at);
                if (seen.size() > BUDGET) return c.say("?");
                queue.add(new Step(at, entered));
            }
        }
        return c.say(uncertain ? "?" : "Dead end");
    }

    private static BlockPos landing(PerkAction c, BlockPos next) {
        for (int offset = 1; offset >= -1; offset--) {
            var at = next.above(offset);
            if (c.l.isOutsideBuildHeight(at)) continue;
            if ((floor(c, at) || climb(c, at)) && clear(c, at)
                    && (offset != 1 || c.l.getBlockState(next.above(2)).getCollisionShape(c.l, next.above(2)).isEmpty()))
                return at;
        }
        return null;
    }

    private static boolean climb(PerkAction c, BlockPos at) {
        return c.l.getBlockState(at).is(BlockTags.CLIMBABLE);
    }

    private static boolean floor(PerkAction c, BlockPos at) {
        var support = c.l.getBlockState(at.below());
        return support.isFaceSturdy(c.l, at.below(), Direction.UP)
                || support.is(BlockTags.STAIRS) || support.is(BlockTags.SLABS);
    }

    private static boolean clear(PerkAction c, BlockPos at) {
        return !c.l.isOutsideBuildHeight(at) && c.l.noCollision(c.p, new AABB(
                at.getX() + .2, at.getY(), at.getZ() + .2, at.getX() + .8, at.getY() + 1.8, at.getZ() + .8));
    }
}
