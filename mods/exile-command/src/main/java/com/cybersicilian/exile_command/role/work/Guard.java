package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.post.Defences;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.fml.ModList;

/**
 * Walks a beat, pausing at each end, and fights any hostile it sees within {@link #SIGHT} blocks. A guard never
 * shelters. Units without an attack only close in (an iron golem has its own). The town's alarm (#1922) sets the beat:
 * in peace home and the town's centre; under an alert the rally point and the centre; in battle it holds the muster
 * point (the bell that rang, else the rally point). A guard who sees an invader before the battle starts runs to the
 * nearest alarm bell and rings it.
 */
public final class Guard extends Work {
    public static final double SIGHT = 16;
    private static final int PAUSE = 100, SWING = 20;
    /** A bell it can't reach in this many ticks is left: it fights instead. */
    private static final int RING_GIVE_UP = 400;

    private final List<BlockPos> route = new ArrayList<>();
    private int leg, pause, cooldown, running;
    private Mob foe;
    private BlockPos bell;

    public Guard(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        route.clear();
        ServerLevel level = (ServerLevel) mob.level();
        boolean commons = ModList.get().isLoaded("exile_commons");
        if (duty == Alarm.Duty.HOLD) {
            route.add(Alarms.muster(level, mob));
        } else {
            UUID town = Alarms.town(level, mob);
            Optional<BlockPos> rally = duty == Alarm.Duty.WATCH ? Alarms.rally(level, town) : Optional.empty();
            if (rally.isPresent()) route.add(rally.get());
            else if (commons) CommonsRoles.home(mob).ifPresent(route::add);
            if (commons) CommonsRoles.townCenter(level, mob.blockPosition()).ifPresent(route::add);
        }
        return !route.isEmpty() || foe().isPresent();
    }

    private Optional<Mob> foe() {
        return hostiles(mob, SIGHT).stream().filter(mob::hasLineOfSight).min(Comparator.comparingDouble(mob::distanceToSqr));
    }

    @Override
    public boolean tick() {
        if (cooldown > 0) cooldown--;
        if (foe == null || !foe.isAlive() || mob.distanceToSqr(foe) > SIGHT * SIGHT * 1.5) {
            foe = foe().orElse(null);
            if (foe != null) sighted(foe);
        }
        if (bell != null) {
            ringBell();
            return true;
        }
        if (foe != null) {
            fight();
            return true;
        }
        if (route.isEmpty()) return false;
        if (pause > 0) {
            pause--;
            return true;
        }
        if (walk(route.get(leg % route.size()), 2.0)) {
            leg++;
            pause = PAUSE;
        }
        return true;
    }

    /** An invader seen before the town is at battle: off to the nearest bell. */
    private void sighted(Mob seen) {
        if (bell != null || duty == Alarm.Duty.HOLD || !Defences.invader(seen)) return;
        bell = Alarms.nearestBell((ServerLevel) mob.level(), mob.blockPosition(), Alarms.BELL_REACH).orElse(null);
        running = 0;
    }

    private void ringBell() {
        if (walk(bell, 2.5)) {
            mob.swing(InteractionHand.MAIN_HAND);
            Alarms.ring((ServerLevel) mob.level(), bell);
            bell = null;
        } else if (++running > RING_GIVE_UP) {
            bell = null;
        }
    }

    private void fight() {
        mob.getLookControl().setLookAt(foe, 30F, 30F);
        double reach = mob.getBbWidth() * 2 + foe.getBbWidth();
        if (mob.distanceToSqr(foe) > reach * reach) {
            mob.getNavigation().moveTo(foe, 1.1);
        } else if (cooldown == 0 && mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(foe);
            cooldown = SWING;
        }
    }

    @Override
    public void stop() {
        super.stop();
        foe = null;
        bell = null;
    }

    @Override
    public Task task() {
        if (bell != null) return Task.RINGING;
        if (foe != null) return Task.FIGHTING;
        return duty == Alarm.Duty.HOLD ? Task.MUSTERING : Task.PATROLLING;
    }
}
