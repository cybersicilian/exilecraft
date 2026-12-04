package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.role.Task;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One role's job, driven by {@code RoleGoal}: look for work about once a second, then tick it until it is done or
 * the unit is ordered, sheltered or given another role. Shared walking and lookup helpers live here.
 */
public abstract class Work {
    protected final PathfinderMob mob;
    private BlockPos walkingTo;
    private int repath;

    protected Work(PathfinderMob mob) {
        this.mob = mob;
    }

    /** Looks for work; true starts it. */
    public abstract boolean find();

    /** One tick of the work; false when it is done. */
    public abstract boolean tick();

    /** Called when the work ends for any reason: put back what is carried. */
    public void stop() {
        walkingTo = null;
        mob.getNavigation().stop();
    }

    public abstract Task task();

    /** What the roster shows while there is nothing to do. */
    public Task idleTask() {
        return Task.IDLE;
    }

    /** Walks toward {@code to}; true once within {@code reach} blocks of its centre. */
    protected boolean walk(BlockPos to, double reach) {
        Vec3 c = Vec3.atBottomCenterOf(to);
        if (mob.distanceToSqr(c) <= reach * reach) {
            mob.getNavigation().stop();
            return true;
        }
        if (!to.equals(walkingTo) || --repath <= 0 || mob.getNavigation().isDone()) {
            mob.getNavigation().moveTo(c.x, c.y, c.z, 0.9);
            walkingTo = to;
            repath = 20;
        }
        mob.getLookControl().setLookAt(c.x, c.y + 0.5, c.z);
        return false;
    }

    /** Hostiles within {@code r} blocks. */
    public static List<Mob> hostiles(PathfinderMob mob, double r) {
        AABB box = mob.getBoundingBox().inflate(r);
        return mob.level().getEntitiesOfClass(Mob.class, box, e -> e instanceof Enemy && e.isAlive());
    }
}
