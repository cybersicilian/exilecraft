package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.fml.ModList;

/**
 * Walks between its home and the town's centre, pausing at each, and fights any hostile it sees within
 * {@link #SIGHT} blocks. A guard never shelters. Units without an attack only close in (an iron golem has its own).
 */
public final class Guard extends Work {
    public static final double SIGHT = 16;
    private static final int PAUSE = 100, SWING = 20;

    private final List<BlockPos> route = new ArrayList<>();
    private int leg, pause, cooldown;
    private Mob foe;

    public Guard(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        route.clear();
        if (ModList.get().isLoaded("exile_commons")) {
            CommonsRoles.home(mob).ifPresent(route::add);
            CommonsRoles.townCenter((ServerLevel) mob.level(), mob.blockPosition()).ifPresent(route::add);
        }
        return !route.isEmpty() || foe() .isPresent();
    }

    private Optional<Mob> foe() {
        return hostiles(mob, SIGHT).stream().filter(mob::hasLineOfSight).min(Comparator.comparingDouble(mob::distanceToSqr));
    }

    @Override
    public boolean tick() {
        if (cooldown > 0) cooldown--;
        if (foe == null || !foe.isAlive() || mob.distanceToSqr(foe) > SIGHT * SIGHT * 1.5) foe = foe().orElse(null);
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
    }

    @Override
    public Task task() {
        return foe != null ? Task.FIGHTING : Task.PATROLLING;
    }
}
