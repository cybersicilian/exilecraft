package com.cybersicilian.exile_legends.raids.roles;

import java.util.EnumSet;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Every raider's march (#1906): with nobody to fight, it walks to its aim, the spot outside the stretch of its side its
 * role reads weakest, then on the target. When it has gained no ground for {@link #STILL} ticks it is stuck at something
 * it can't walk past, and its role works it ({@link #stuck}): a fighter waits for a way round, a climber climbs, a sapper
 * digs, a breacher breaks. It is freed once it has come {@link #FREED} blocks on from where it stuck.
 */
class MarchGoal extends Goal {
    static final int PRIORITY = 3;
    /** Within this many blocks (on the level) of its aim a raider has reached it. */
    static final double REACHED = 2.5;
    /** Within this many blocks of the target it stops marching: it is in the square. */
    static final double STOP = 6;
    /** Ticks with no ground gained before a raider is stuck. */
    static final int STILL = 40;
    /** A stuck raider is free again once it is this many blocks nearer than where it stuck. */
    static final double FREED = 3;
    /** A stuck raider looks for a way round this often. */
    static final int RETRY = 40;
    protected final Mob mob;
    private BlockPos last;
    private double best = Double.MAX_VALUE, stuckAt;
    private int still, retry;
    private boolean stuck;

    MarchGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() == null && heading() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        reset();
    }

    private void reset() {
        best = Double.MAX_VALUE;
        still = 0;
        retry = 0;
        if (stuck) freed();
        stuck = false;
    }

    /** Where it walks now: its aim until reached, then the target; null once in the square. */
    @Nullable
    BlockPos heading() {
        Optional<BlockPos> aim = RaiderRoles.aim(mob);
        if (aim.isPresent()) {
            if (flat(aim.get()) > REACHED) return aim.get();
            RaiderRoles.reached(mob);
        }
        return RaiderRoles.goal(mob).filter(g -> flat(g) > STOP).orElse(null);
    }

    /** Distance on the level to the middle of {@code p}. */
    double flat(BlockPos p) {
        double dx = p.getX() + 0.5 - mob.getX(), dz = p.getZ() + 0.5 - mob.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public void tick() {
        BlockPos h = heading();
        if (h == null) return;
        if (!h.equals(last)) {
            last = h;
            reset();
        }
        double d = flat(h);
        if (stuck) {
            if (d < stuckAt - FREED) {
                reset();
            } else {
                // Stuck short of its aim: the aim was only a way in, so it goes on at the target from here.
                if (RaiderRoles.aim(mob).isPresent()) {
                    RaiderRoles.reached(mob);
                    return;
                }
                stuck(h);
                return;
            }
        }
        if (d < best - 1) {
            best = d;
            still = 0;
        } else if (++still >= STILL) {
            stuck = true;
            stuckAt = d;
            mob.getNavigation().stop();
            return;
        }
        if (mob.getNavigation().isDone()) walk(h, 1.0);
    }

    /** At a wall it can't pass: a fighter looks for a way round now and then (a gate opened, a breach made). */
    void stuck(BlockPos h) {
        if (++retry % RETRY == 0 && mob.onGround() && !mob.horizontalCollision) walk(h, 1.0);
    }

    /** Freed from where it stuck. */
    void freed() {
    }

    void walk(BlockPos h, double speed) {
        mob.getNavigation().moveTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, speed);
    }

    /** Pushes straight at {@code h}, path or none: for a raider whose way is over, under or through the wall. */
    void press(BlockPos h, double speed) {
        mob.getMoveControl().setWantedPosition(h.getX() + 0.5, mob.getY(), h.getZ() + 0.5, speed);
    }
}
