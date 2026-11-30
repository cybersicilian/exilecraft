package com.matthewperiut.clay.entity.ai.goal;

import java.util.EnumSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Upstream's melee for tiny mobs: chase, nudge toward the target (or push the horse being ridden), and strike in reach. */
public class MeleeAttackTinyGoal extends Goal {
    private static final double REACH_SQR = 1.0;
    private static final double NUDGE = 0.0125;
    protected final PathfinderMob mob;
    private final double speed;
    private Path path;
    private long lastUpdateTime;

    public MeleeAttackTinyGoal(PathfinderMob mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        long time = mob.level().getGameTime();
        if (time - lastUpdateTime < 20L) {
            return false;
        }
        lastUpdateTime = time;
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        path = mob.getNavigation().createPath(target, 0);
        return path != null || REACH_SQR >= mob.distanceToSqr(target);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || !mob.isWithinRestriction(target.blockPosition())) {
            return false;
        }
        return !(target instanceof Player player) || !player.isSpectator() && !player.isCreative();
    }

    @Override
    public void start() {
        mob.getNavigation().moveTo(path, speed);
        mob.setAggressive(true);
    }

    @Override
    public void stop() {
        if (!EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(mob.getTarget())) {
            mob.setTarget(null);
        }
        mob.setAggressive(false);
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) {
            return;
        }
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (mob.getSensing().hasLineOfSight(target)) {
            mob.getNavigation().moveTo(target, speed);
            nudgeToward(target.position().subtract(mob.position()));
        }
        if (mob.distanceToSqr(target) <= REACH_SQR) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(target);
        }
    }

    private void nudgeToward(Vec3 direction) {
        Entity mover = mob.getVehicle() != null ? mob.getVehicle() : mob;
        double length = direction.length();
        if (length > 1.0E-6) {
            mover.push(direction.x / length * NUDGE, direction.y / length * NUDGE, direction.z / length * NUDGE);
        }
    }
}
