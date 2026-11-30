package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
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

    /** Sets a unit's role from a post; the unit drops what it was doing for the new role (and any station). */
    public static void set(PathfinderMob mob, RoleKind role) {
        mob.setData(CommandRegistries.ROLE, role);
        if (role != RoleKind.WORKER) mob.removeData(CommandRegistries.STATION);
        mob.getNavigation().stop();
        task(mob, Task.IDLE);
    }

    /**
     * Gives a unit a station to work (a WORK order from {@code employer}): its role becomes WORKER, any standing order
     * ends, and a townsperson is hired on its town's books for a daily wage (Exile Commons).
     */
    public static void assign(PathfinderMob mob, BlockPos station, UUID employer) {
        mob.removeData(CommandRegistries.ORDER);
        mob.setData(CommandRegistries.STATION, station.immutable());
        set(mob, RoleKind.WORKER);
        if (commons() && mob.level() instanceof ServerLevel level) CommonsRoles.hire(level, mob, station, employer);
    }

    /** The station a worker works, if it has one. */
    public static Optional<BlockPos> station(PathfinderMob mob) {
        return mob.hasData(CommandRegistries.STATION) ? Optional.of(mob.getData(CommandRegistries.STATION)) : Optional.empty();
    }

    /** Takes a worker off its station: it goes back to its default role. Anyone else keeps theirs. */
    public static void unassign(PathfinderMob mob) {
        if (role(mob) != RoleKind.WORKER) return;
        if (commons() && mob.level() instanceof ServerLevel level) CommonsRoles.release(level, mob);
        mob.removeData(CommandRegistries.STATION);
        mob.removeData(CommandRegistries.ROLE);
        mob.getNavigation().stop();
        task(mob, Task.IDLE);
    }

    public static Task task(PathfinderMob mob) {
        return mob.getData(CommandRegistries.TASK);
    }

    public static void task(PathfinderMob mob, Task task) {
        mob.setData(CommandRegistries.TASK, task);
    }

    private static boolean commons() {
        return ModList.get().isLoaded("exile_commons");
    }

    /** The unit's profession (a Commons townsperson's job), if it has one. */
    public static Optional<String> profession(PathfinderMob mob) {
        return ModList.get().isLoaded("exile_commons") ? CommonsRoles.profession(mob) : Optional.empty();
    }
}
