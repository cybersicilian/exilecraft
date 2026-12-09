package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_command.role.Task;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Every role but the guard drops its work while hostiles are near: home if it has one, else away from them. In battle
 * ({@link Alarm.Duty#SHELTER}, #1922) everyone the alarm sends in shelters until it stands down, whether or not a hostile
 * is near: at the rally point if it is a roofed room, else at home, else where they stand.
 */
public final class Shelter extends Work {
    public static final double NEAR = 12, CLEAR = 16;

    public Shelter(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        return duty == Alarm.Duty.SHELTER || !hostiles(mob, NEAR).isEmpty();
    }

    @Override
    public boolean tick() {
        if (duty == Alarm.Duty.SHELTER) {
            refuge().ifPresent(p -> walk(p, 1.5));
            return true; // until the alarm stands down ({@code RoleGoal} re-reads the duty)
        }
        List<Mob> near = hostiles(mob, CLEAR);
        if (near.isEmpty()) return false;
        Optional<BlockPos> home = home();
        if (home.isPresent()) {
            walk(home.get(), 1.5);
        } else {
            Vec3 away = mob.position().subtract(near.get(0).position()).normalize().scale(8);
            walk(BlockPos.containing(mob.position().add(away)), 1.5);
        }
        return true;
    }

    /** The roofed rally point, else home. */
    private Optional<BlockPos> refuge() {
        ServerLevel level = (ServerLevel) mob.level();
        Optional<BlockPos> rally = Alarms.rally(level, Alarms.town(level, mob));
        boolean roofed = rally.isPresent() && !level.canSeeSky(rally.get().above());
        return Alarm.shelterAtRally(rally.isPresent(), roofed) ? rally : home();
    }

    private Optional<BlockPos> home() {
        return ModList.get().isLoaded("exile_commons") ? CommonsRoles.home(mob) : Optional.empty();
    }

    @Override
    public Task task() {
        return Task.SHELTERING;
    }
}
