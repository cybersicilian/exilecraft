package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Record a pest's actual movement between a sheltered den and its feeding ground. */
final class PestTrails {
    private static final String TRAIL = "droppings";
    private static final int LENGTH = 24;
    private PestTrails() {}

    private static boolean shelter(ServerLevel level, BlockPos b) {
        if (!level.hasChunkAt(b) || level.canSeeSky(b) || !level.getBlockState(b).getCollisionShape(level,b).isEmpty()) return false;
        if (level.getBlockState(b.below()).getCollisionShape(level,b.below()).isEmpty()) return false;
        int walls = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var at = b.relative(side);
            if (level.hasChunkAt(at) && level.getBlockState(at).isSolidRender(level,at)) walls++;
        }
        return walls >= 2 && walls < 4;
    }

    static void track(ServerLevel level, Mob pest) {
        var d = state(pest);
        var here = pest.blockPosition();
        if (active(pest,"smoked")) {
            var out = BlockPos.of(d.getLong("exit"));
            pest.setTarget(null);
            if (level.canSeeSky(here)) d.remove("smoked");
            else if (level.hasChunkAt(out)) pest.getNavigation().moveTo(out.getX()+.5,out.getY(),out.getZ()+.5,1.5);
            return;
        }
        var trail = d.getLongArray(TRAIL);
        if (trail.length > 0) {
            var mouth = BlockPos.of(trail[0]);
            if (!mouth.closerThan(here,32) || !shelter(level,mouth)) {
                d.remove(TRAIL);
                trail = new long[0];
            }
        }
        if (trail.length == 0) {
            if (!shelter(level,here)) return;
            d.putLong("den",here.asLong());
            d.putLongArray(TRAIL,new long[]{here.asLong()});
            return;
        }
        var entrance = BlockPos.of(trail[0]);
        if (trail.length > 1 && entrance.equals(here)) {
            d.putLongArray(TRAIL,new long[]{here.asLong()});
            return;
        }
        if (pest.getTarget() == null && pest.getNavigation().isDone() && trail.length > 4 && pest.tickCount % 200 == 0)
            pest.getNavigation().moveTo(entrance.getX()+.5,entrance.getY(),entrance.getZ()+.5,1);
        if (BlockPos.of(trail[trail.length-1]).distSqr(here) >= 4 && trail.length < LENGTH) {
            trail = Arrays.copyOf(trail,trail.length+1);
            trail[trail.length-1] = here.asLong();
            d.putLongArray(TRAIL,trail);
        }
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(pest) > 1024 || !has(p,"pest_control.find_the_hole")) continue;
            for (long point : trail) {
                var b = BlockPos.of(point);
                if (b.closerToCenterThan(p.position(),6)) show(p,b);
            }
        }
    }

    private static void show(ServerPlayer p, BlockPos b) {
        p.serverLevel().sendParticles(p,new BlockParticleOption(ParticleTypes.BLOCK,Blocks.BROWN_TERRACOTTA.defaultBlockState()),
                false,b.getX()+.5,b.getY()+.1,b.getZ()+.5,4,.12,.02,.12,0);
    }

    static boolean follow(PerkAction c) {
        for (Mob pest : near(c.p,Mob.class,36)) {
            if (!pest.getType().is(NicheActs.VERMIN)) continue;
            var trail = state(pest).getLongArray(TRAIL);
            if (trail.length < 2 || !shelter(c.l,BlockPos.of(trail[0]))) continue;
            for (int i = trail.length - 1; i >= 0; i--) {
                if (BlockPos.of(trail[i]).distSqr(c.b) > 4) continue;
                for (int j = i; j > 0; j--) {
                    var at = BlockPos.of(trail[j]);
                    show(c.p,at);
                    line(c.p,at.getCenter(),BlockPos.of(trail[j-1]).getCenter());
                }
                NavigationPerks.lead(c.p,BlockPos.of(trail[0]),300);
                return true;
            }
        }
        return false;
    }

    static boolean smoke(ServerLevel level, BlockPos fire) {
        var exits = new ArrayList<BlockPos>();
        for (var at : BlockPos.withinManhattan(fire,4,2,4)) {
            if (at.equals(fire) || !level.hasChunkAt(at) || !level.canSeeSky(at)
                    || !level.isEmptyBlock(at) || !level.isEmptyBlock(at.above())
                    || !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)) continue;
            exits.add(at.immutable());
        }
        if (exits.isEmpty()) return false;
        exits.sort(Comparator.comparingDouble(fire::distSqr));
        boolean moved = false;
        for (Mob pest : level.getEntitiesOfClass(Mob.class,new AABB(fire).inflate(12),
                m -> m.isAlive() && m.getType().is(NicheActs.VERMIN) && !level.canSeeSky(m.blockPosition()))) {
            for (int i = 0; i < Math.min(6,exits.size()); i++) {
                var out = exits.get(i);
                var route = pest.getNavigation().createPath(out,0);
                if (route == null || !route.canReach() || !pest.getNavigation().moveTo(route,1.5)) continue;
                pest.setTarget(null);
                state(pest).putLong("exit",out.asLong());
                start(pest,"smoked",200);
                moved = true;
                break;
            }
        }
        return moved;
    }
}
