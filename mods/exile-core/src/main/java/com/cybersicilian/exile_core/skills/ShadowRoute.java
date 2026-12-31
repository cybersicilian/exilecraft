package com.cybersicilian.exile_core.skills;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Choose a connected crossing. Prefer the dimmest peak, then the least total exposure and distance. */
final class ShadowRoute {
    private ShadowRoute() {}
    private record Step(BlockPos pos, int cost, Step from) implements Comparable<Step> {
        @Override public int compareTo(Step other) { return Integer.compare(cost,other.cost); }
    }

    static List<BlockPos> across(BlockPos start, Direction facing, ToIntFunction<BlockPos> light) {
        var costs = new HashMap<BlockPos,Integer>();
        var work = new PriorityQueue<Step>();
        var finish = new Step(start,0,null);
        int depth = 0;
        work.add(finish);
        costs.put(start,0);
        while (!work.isEmpty()) {
            var step = work.poll();
            if (step.cost()!=costs.get(step.pos())) continue;
            int forward = (step.pos().getX()-start.getX())*facing.getStepX()
                    + (step.pos().getZ()-start.getZ())*facing.getStepZ();
            if (forward > depth) {
                depth = forward;
                finish = step;
                if (depth==12) break;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                var at = step.pos().relative(d);
                if (Math.abs(at.getX()-start.getX())>12 || Math.abs(at.getZ()-start.getZ())>12) continue;
                int value=light.applyAsInt(at);
                if (value<0) continue;
                int cost=Math.max(value,step.cost()/16384)*16384 + step.cost()%16384 + 1 + value;
                if (costs.getOrDefault(at,Integer.MAX_VALUE)<=cost) continue;
                costs.put(at,cost);
                work.add(new Step(at,cost,step));
            }
        }
        var path=new ArrayList<BlockPos>();
        for (; finish.from()!=null; finish=finish.from()) path.add(finish.pos());
        return path.reversed();
    }

    private static int light(ServerLevel level,BlockPos b) {
        if (!level.hasChunkAt(b) || !level.getBlockState(b.below()).isFaceSturdy(level,b.below(),Direction.UP)
                || !level.getBlockState(b).getCollisionShape(level,b).isEmpty()
                || !level.getBlockState(b.above()).getCollisionShape(level,b.above()).isEmpty()
                || !level.getFluidState(b).isEmpty() || level.getBlockState(b).is(net.minecraft.tags.BlockTags.FIRE)) return -1;
        return level.getMaxLocalRawBrightness(b);
    }

    static void show(ServerPlayer p) {
        var level=p.serverLevel();
        var cache=new HashMap<BlockPos,Integer>();
        for (var at:across(p.blockPosition(),p.getDirection(),q->cache.computeIfAbsent(q,b->light(level,b))).stream().limit(24).toList())
            level.sendParticles(p,ParticleTypes.SOUL_FIRE_FLAME,false,at.getX()+.5,at.getY()+.06,at.getZ()+.5,1,0,0,0,0);
    }
}
