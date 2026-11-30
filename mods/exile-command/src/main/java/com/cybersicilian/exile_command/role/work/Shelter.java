package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.role.Task;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Every role but the guard drops its work while hostiles are near: home if it has one, else away from them. */
public final class Shelter extends Work {
    public static final double NEAR = 12, CLEAR = 16;

    public Shelter(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        return !hostiles(mob, NEAR).isEmpty();
    }

    @Override
    public boolean tick() {
        List<Mob> near = hostiles(mob, CLEAR);
        if (near.isEmpty()) return false;
        Optional<BlockPos> home = ModList.get().isLoaded("exile_commons") ? CommonsRoles.home(mob) : Optional.empty();
        if (home.isPresent()) {
            walk(home.get(), 1.5);
        } else {
            Vec3 away = mob.position().subtract(near.get(0).position()).normalize().scale(8);
            walk(BlockPos.containing(mob.position().add(away)), 1.5);
        }
        return true;
    }

    @Override
    public Task task() {
        return Task.SHELTERING;
    }
}
