package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.order.OrderGoal;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * The role API the post's view and the role goals share. A unit's role is saved on it once a commander sets it;
 * until then it comes from {@link RoleDefaults}. Its task is transient, written by whatever is driving it.
 */
public final class Roles {
    /**
     * Persistent-data key another mod writes on one mob to give it a role and the autopilot without this mod as a
     * dependency, e.g. {@code "medic"} on Exile Legends' Umvuthana crane envoy (#1281). The mob isn't made commandable
     * by it: no post can order it; it only works its role.
     */
    public static final String HINT = "exile_command.role";
    /**
     * Persistent-data flag that enlists one mob as a unit without its type being in the commandable tag, e.g. an
     * allied faction's fighter recruited by a town (Exile Legends, #1282): posts order it like any unit, and other
     * units don't take it for a hostile though it is an {@code Enemy}. Set and cleared by {@link #enlist} and
     * {@link #discharge}.
     */
    public static final String ENLISTED = "exile_command.enlisted";

    private Roles() {
    }

    /** Whether posts may order this mob: its type is in {@code #exile_command:commandable}, or it is {@link #ENLISTED}. */
    public static boolean unit(Entity e) {
        return e.getType().is(CommandRegistries.COMMANDABLE) || e.getPersistentData().getBoolean(ENLISTED);
    }

    /** Enlists a mob already in the world as a unit working {@code role} until a commander changes it. */
    public static void enlist(PathfinderMob mob, RoleKind role) {
        mob.getPersistentData().putBoolean(ENLISTED, true);
        mob.getPersistentData().putString(HINT, role.getSerializedName());
        mob.setPersistenceRequired();
        OrderGoal.attach(mob);
        RoleGoal.attach(mob);
    }

    /** Ends an {@link #enlist}: no post orders it again, its order, role and squad go, and it is its own mob again. */
    public static void discharge(PathfinderMob mob) {
        if (mob.getServer() != null) com.cybersicilian.exile_command.squad.SquadData.get(mob.getServer()).leave(mob.getUUID());
        mob.getPersistentData().remove(ENLISTED);
        mob.getPersistentData().remove(HINT);
        mob.removeData(CommandRegistries.ORDER);
        mob.removeData(CommandRegistries.ROLE);
        mob.removeData(CommandRegistries.STATION);
        mob.getNavigation().stop();
        task(mob, Task.IDLE);
    }

    public static RoleKind role(PathfinderMob mob) {
        if (mob.hasData(CommandRegistries.ROLE)) return mob.getData(CommandRegistries.ROLE);
        RoleKind hinted = hint(mob);
        if (hinted != null) return hinted;
        return RoleDefaults.INSTANCE.of(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString(), profession(mob));
    }

    /** The role another mod gave this mob ({@link #HINT}), or null. */
    @javax.annotation.Nullable
    public static RoleKind hint(PathfinderMob mob) {
        String name = mob.getPersistentData().getString(HINT);
        return name.isEmpty() ? null : RoleKind.byName(name, null);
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
        tryAssign(mob, station, employer);
    }

    public static boolean tryAssign(PathfinderMob mob, BlockPos station, UUID employer) {
        return post(mob, RoleKind.WORKER, station, station, employer);
    }

    /**
     * Hires a unit as a district hand (#2465, a WORK order on district ground): its role becomes DISTRICT, it works the
     * district holding {@code spot} whatever its trade, and a townsperson goes on its town's books for the daily wage,
     * paid from the Work Crates beside {@code pay} (the district's in crate).
     */
    public static void hireForDistrict(PathfinderMob mob, BlockPos spot, BlockPos pay, UUID employer) {
        tryHireForDistrict(mob, spot, pay, employer);
    }

    public static boolean tryHireForDistrict(PathfinderMob mob, BlockPos spot, BlockPos pay, UUID employer) {
        return post(mob, RoleKind.DISTRICT, spot, pay, employer);
    }

    /** A stale offer must leave the previous order, station, navigation and role intact. */
    private static boolean post(PathfinderMob mob, RoleKind role, BlockPos spot, BlockPos pay, UUID employer) {
        if (!(mob.level() instanceof ServerLevel level)) return false;
        if (commons() && !CommonsRoles.tryHire(level, mob, pay, employer)) return false;
        mob.removeData(CommandRegistries.ORDER);
        set(mob, role);
        mob.setData(CommandRegistries.STATION, spot.immutable());
        return true;
    }

    /** Other commanders' existing orders pause during a day hire and resume on release. */
    public static boolean permitsOrder(PathfinderMob mob, @javax.annotation.Nullable UUID by) {
        return !commons() || !(mob.level() instanceof ServerLevel level) || CommonsRoles.permitsOrder(level, mob, by);
    }

    static boolean followingEmployer(PathfinderMob mob) {
        return commons() && mob.level() instanceof ServerLevel level && CommonsRoles.onDayHire(level, mob);
    }

    /** The station a worker works (or the district ground a hired district hand was put on), if it has one. */
    public static Optional<BlockPos> station(PathfinderMob mob) {
        return mob.hasData(CommandRegistries.STATION) ? Optional.of(mob.getData(CommandRegistries.STATION)) : Optional.empty();
    }

    /** Takes a worker off its station: it goes back to its default role. Anyone else keeps theirs. */
    public static void unassign(PathfinderMob mob) {
        RoleKind role = role(mob);
        if (role != RoleKind.WORKER && !(role == RoleKind.DISTRICT && mob.hasData(CommandRegistries.STATION))) return;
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
