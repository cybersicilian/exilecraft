package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * Enlistment's view of Exile Command, called only once {@link #loaded} says it is there: a recruit becomes a unit the
 * town's posts order, guarding until a commander gives it another role, and its own mob again when discharged.
 */
final class CommandUnits {
    private CommandUnits() {
    }

    static boolean loaded() {
        return ModList.get().isLoaded("exile_command");
    }

    static void enlist(PathfinderMob mob) {
        Roles.enlist(mob, RoleKind.GUARD);
    }

    static void discharge(PathfinderMob mob) {
        Roles.discharge(mob);
    }
}
