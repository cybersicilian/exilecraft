package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CoreSkills;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

/**
 * Carries out a unit's standing order. It runs at priority 0 and holds MOVE and LOOK, so while a unit has an order
 * nothing below it (fleeing, wandering, going home, its role) can move it. MOVE walks its waypoints in turn, then
 * holds; ATTACK_MOVE and PATROL fight what they meet on the way and then carry on; HOLD fights by its stance.
 * VOLLEY looses at its spot on the beat and SHIELD_WALL holds its slot shield up; either turns into HOLD where the
 * unit stands once it has no bow or no shield left.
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

    /**
     * A unit blocking in a shield wall wears its shield as a player's is worn (1 plus the blow, for a blow of 3 or
     * more), so a wall can be ground down; a broken shield breaks the unit out of the wall.
     */
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || !(event.getEntity() instanceof PathfinderMob m) || m.level().isClientSide()
                || !m.hasData(CommandRegistries.ORDER) || m.getData(CommandRegistries.ORDER).kind() != OrderKind.SHIELD_WALL) return;
        float blow = event.shieldDamage();
        if (blow >= 3) m.getOffhandItem().hurtAndBreak(1 + Mth.floor(blow), m, EquipmentSlot.OFFHAND);
    }

    @Override
    public boolean canUse() {
        return mob.hasData(CommandRegistries.ORDER)
                && Roles.permitsOrder(mob, mob.getData(CommandRegistries.ORDER).by().orElse(null))
                && (!mob.isPassenger() || com.cybersicilian.exile_command.squad.GunCrew.isGun(mob.getVehicle()));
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
        if (CoreSkills.resting(mob, order.by().orElse(null))) {
            combat.stop();
            Roles.task(mob, Task.ORDERED);
            return;
        }
        if (order.kind() != OrderKind.SHIELD_WALL) combat.lower();
        if (order.kind() != OrderKind.VOLLEY) combat.ease();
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
            case HOLD -> {
                BlockPos post = CoreSkills.post(mob, order.by().orElse(null), order.post());
                boolean busy = combat.hold(post, order.stance());
                // A drawn formation's slot (#2619): at rest on it, turn the way the shape faces.
                if (!busy && order.aim().isPresent() && combat.near(post, 1.5)) combat.face(post, order.aim().get());
                yield busy;
            }
            case ATTACK -> {
                Entity t = order.target().map(((ServerLevel) mob.level())::getEntity).orElse(null);
                if (t instanceof LivingEntity living && living.isAlive()) {
                    combat.fight(living);
                    yield true;
                }
                set(Order.hold(mob.blockPosition()).withStance(order.stance()));
                yield false;
            }
            case VOLLEY -> {
                BlockPos aim = order.aim().orElse(order.post());
                if (!com.cybersicilian.exile_command.squad.GunCrew.tickVolley(mob, aim) && !combat.volley(aim)) {
                    set(Order.hold(mob.blockPosition()).withStance(order.stance()));
                }
                yield false;
            }
            case SHIELD_WALL -> {
                if (!combat.wall(order.post(), order.aim().orElse(order.post()))) set(Order.hold(mob.blockPosition()).withStance(order.stance()));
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
        // An exhausted volley, a lost target or a broken shield still belongs to the same commander.
        var by = mob.getData(CommandRegistries.ORDER).by();
        mob.setData(CommandRegistries.ORDER, by.map(next::by).orElse(next));
    }
}
