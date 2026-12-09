package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Task;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * Under an alert a townsperson keeps near home ({@link Alarm.Duty#NEAR_HOME}, #1922): one who has wandered further than
 * {@link Alarm#HOME_LEASH} walks back until half that, then goes about its day again.
 */
public final class NearHome extends Work {
    private BlockPos home;

    public NearHome(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        Optional<BlockPos> h = ModList.get().isLoaded("exile_commons") ? CommonsRoles.home(mob) : Optional.empty();
        home = h.filter(p -> p.distSqr(mob.blockPosition()) > (double) Alarm.HOME_LEASH * Alarm.HOME_LEASH).orElse(null);
        return home != null;
    }

    @Override
    public boolean tick() {
        return home != null && !walk(home, Alarm.HOME_LEASH / 2.0);
    }

    @Override
    public Task task() {
        return Task.HOMEWARD;
    }
}
