package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * The role API the post's view and the role goals share. A unit's role is saved on it once a commander sets it;
 * until then it comes from {@link RoleDefaults}. Its task is transient, written by whatever is driving it.
 */
public final class Roles {
    private Roles() {
    }

    public static RoleKind role(PathfinderMob mob) {
        if (mob.hasData(CommandRegistries.ROLE)) return mob.getData(CommandRegistries.ROLE);
        return RoleDefaults.INSTANCE.of(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString(), profession(mob));
    }

    /** Sets a unit's role from a post; the unit drops what it was doing for the new role. */
    public static void set(PathfinderMob mob, RoleKind role) {
        mob.setData(CommandRegistries.ROLE, role);
        mob.getNavigation().stop();
        task(mob, Task.IDLE);
    }

    public static Task task(PathfinderMob mob) {
        return mob.getData(CommandRegistries.TASK);
    }

    public static void task(PathfinderMob mob, Task task) {
        mob.setData(CommandRegistries.TASK, task);
    }

    /** The unit's profession (a Commons townsperson's job), if it has one. */
    public static Optional<String> profession(PathfinderMob mob) {
        return ModList.get().isLoaded("exile_commons") ? CommonsRoles.profession(mob) : Optional.empty();
    }
}
