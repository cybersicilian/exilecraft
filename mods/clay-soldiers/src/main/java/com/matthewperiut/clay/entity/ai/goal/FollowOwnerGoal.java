package com.matthewperiut.clay.entity.ai.goal;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

/**
 * The owner layer's following, for owned soldiers with nothing to fight: walk toward the owner once they are more than
 * {@code startDistance} away, stop within {@code stopDistance}. Never teleports. With the owner offline or in another
 * dimension, {@link SoldierDollEntity#getOwner()} is null and the soldier stays where it is.
 */
public class FollowOwnerGoal extends Goal {
    private final SoldierDollEntity soldier;
    private final double speed;
    private final float startDistanceSqr;
    private final float stopDistanceSqr;
    @Nullable
    private LivingEntity owner;
    private int recalcPath;

    public FollowOwnerGoal(SoldierDollEntity soldier, double speed, float startDistance, float stopDistance) {
        this.soldier = soldier;
        this.speed = speed;
        this.startDistanceSqr = startDistance * startDistance;
        this.stopDistanceSqr = stopDistance * stopDistance;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!soldier.isOwned() || soldier.getTarget() != null) {
            return false;
        }
        LivingEntity found = soldier.getOwner();
        if (found == null || found.isSpectator() || soldier.distanceToSqr(found) <= startDistanceSqr) {
            return false;
        }
        owner = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return owner != null && owner.isAlive() && owner.level() == soldier.level() && soldier.getTarget() == null
                && !soldier.getNavigation().isDone() && soldier.distanceToSqr(owner) > stopDistanceSqr;
    }

    @Override
    public void start() {
        recalcPath = adjustedTickDelay(10);
        if (owner != null) {
            soldier.getNavigation().moveTo(owner, speed);
        }
    }

    @Override
    public void stop() {
        owner = null;
        soldier.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (owner == null) {
            return;
        }
        soldier.getLookControl().setLookAt(owner, 10.0F, soldier.getMaxHeadXRot());
        if (--recalcPath <= 0) {
            recalcPath = adjustedTickDelay(10);
            soldier.getNavigation().moveTo(owner, speed);
        }
    }
}
