package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Carries out a unit's standing order. It runs at priority 0 and holds MOVE and LOOK, so while a unit has an order
 * nothing below it (fleeing, wandering, going home, its role) can move it. MOVE walks its waypoints in turn, then
 * holds; ATTACK_MOVE and PATROL fight what they meet on the way and then carry on; HOLD fights by its stance.
 */
public final class OrderGoal extends Goal {
    private final PathfinderMob mob;
    private final Combat combat;

    public OrderGoal(PathfinderMob mob) {
        this.mob = mob;
        this.combat = new Combat(mob);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Gives every unit ({@link Roles#unit}) the goal once when it joins a server level. */
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob m) || !Roles.unit(m)) return;
        attach(m);
    }

    /** Gives the mob the goal unless it has it (also for a mob enlisted while in the world, {@link Roles#enlist}). */
    public static void attach(PathfinderMob m) {
        for (WrappedGoal g : m.goalSelector.getAvailableGoals()) if (g.getGoal() instanceof OrderGoal) return;
        m.goalSelector.addGoal(0, new OrderGoal(m));
    }

    @Override
    public boolean canUse() {
        return mob.hasData(CommandRegistries.ORDER) && !mob.isPassenger();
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
        combat.stop();
        Roles.task(mob, Task.IDLE);
    }

    @Override
    public void tick() {
        combat.tick();
        Order order = mob.getData(CommandRegistries.ORDER);
        boolean fighting = switch (order.kind()) {
            case MOVE -> {
                if (combat.near(order.post(), 1.5)) set(order.arrived());
                else combat.walk(order.post());
                yield false;
            }
            case ATTACK_MOVE, PATROL -> {
                LivingEntity foe = combat.foeOnTheWay(order.stance());
                if (foe != null) {
                    combat.fight(foe);
                    yield true;
                }
                mob.setTarget(null);
                if (combat.near(order.post(), 1.5)) set(order.arrived());
                else combat.walk(order.post());
                yield false;
            }
            case HOLD -> combat.hold(order.post(), order.stance());
            case ATTACK -> {
                Entity t = order.target().map(((ServerLevel) mob.level())::getEntity).orElse(null);
                if (t instanceof LivingEntity living && living.isAlive()) {
                    combat.fight(living);
                    yield true;
                }
                set(Order.hold(mob.blockPosition()).withStance(order.stance()));
                yield false;
            }
            case RELEASE, STANCE, WORK -> {
                mob.removeData(CommandRegistries.ORDER); // never stored, but harmless if it is
                yield false;
            }
        };
        Roles.task(mob, fighting ? Task.FIGHTING : Task.ORDERED);
    }

    private void set(Order next) {
        mob.setData(CommandRegistries.ORDER, next);
    }
}
