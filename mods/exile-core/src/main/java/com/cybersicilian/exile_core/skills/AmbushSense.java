package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.PrivateGlow;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** Nearby steps wake the sleeper. Looking around a corner never moves the player or marks a target for strangers. */
final class AmbushSense {
    private AmbushSense() {}

    static void step(VanillaGameEvent e) {
        if (e.isCanceled() || e.getVanillaEvent() != GameEvent.STEP || !(e.getLevel() instanceof ServerLevel level)
                || !(e.getCause() instanceof LivingEntity walker) || !walker.isAlive() || walker.isSpectator()
                || walker.isSteppingCarefully() || walker.isSilent()
                || !(walker instanceof Enemy || walker instanceof ServerPlayer)) return;
        for (var p : level.players()) {
            if (!p.isSleeping() || p == walker || !NicheActs.real(p) || p.isAlliedTo(walker)) continue;
            double reach = WeatherAndSensePerks.WAKE_REACH;
            if (p.distanceToSqr(e.getEventPosition()) > reach * reach) continue;
            if (walker instanceof ServerPlayer visitor && Fellows.sameParty(p,visitor)) continue;
            WeatherAndSensePerks.oneEyeOpen(p);
        }
    }

    static void peek(ServerPlayer p) {
        var level = p.serverLevel();
        var eye = p.getEyePosition();
        var at = BlockPos.containing(eye);
        Direction ahead = p.getDirection();
        for (var side : new Direction[]{ahead.getClockWise(),ahead.getCounterClockWise()}) {
            var wall = at.relative(side);
            if (!level.getBlockState(wall).isCollisionShapeFullBlock(level,wall)) continue;
            var past = at.relative(ahead);
            var end = wall.relative(ahead);
            if (!level.getBlockState(past).getCollisionShape(level,past).isEmpty()
                    || !level.getBlockState(end).getCollisionShape(level,end).isEmpty()) continue;
            Vec3 lean = eye.add(Vec3.atLowerCornerOf(ahead.getNormal()));
            if (!open(p,eye,lean)) continue;
            var round = Vec3.atLowerCornerOf(side.getNormal());
            for (var mob : level.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(10),
                    m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(p) <= 100 && !p.hasLineOfSight(m))) {
                var goal = mob.getEyePosition();
                if (goal.subtract(lean).dot(round) > 0 && open(p,lean,goal)) PrivateGlow.flash(p,mob,30);
            }
        }
    }

    static boolean open(ServerPlayer p, Vec3 from, Vec3 to) {
        var ray = new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p);
        return p.serverLevel().clip(ray).getType() == HitResult.Type.MISS;
    }

    static void warn(ServerPlayer p, LivingEntity foe, int ticks) {
        PrivateGlow.flash(p,foe,ticks);
        for (var q : Fellows.partyAwake(p)) {
            if (q != foe && q.level() == p.level() && q.isAlive() && !q.isSpectator()) PrivateGlow.flash(q,foe,ticks);
        }
    }
}
