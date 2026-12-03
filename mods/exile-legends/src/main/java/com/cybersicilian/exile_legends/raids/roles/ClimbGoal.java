package com.cybersicilian.exile_legends.raids.roles;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * A climber's march (docs/invasions-and-defense.md: it climbs any wall face; it can't climb past an overhang): stuck at a
 * wall, it presses on at its heading and climbs the face it presses against, as a spider does, whatever mob it is. A lip
 * at the top is a ceiling it can't climb past, so it hangs under it.
 */
final class ClimbGoal extends MarchGoal {
    /** How fast it climbs: a spider's pace. */
    static final double CLIMB = 0.2;

    ClimbGoal(Mob mob) {
        super(mob);
    }

    @Override
    void stuck(BlockPos h) {
        press(h, 1.0);
        if (!mob.horizontalCollision) return;
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(v.x, CLIMB, v.z);
        mob.resetFallDistance();
    }
}
