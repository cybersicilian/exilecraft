package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.squad.Payday;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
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

    /**
     * Takes one matching item for a recruit's upkeep from its squad's supply crate: empty when it is in no squad or
     * its squad has no crate standing (the stores stand in then), else what was taken (empty if the crate is short).
     */
    static Optional<ItemStack> fromSquadCrate(ServerLevel level, PathfinderMob mob, Predicate<ItemStack> what) {
        return Payday.fromCrate(level, mob, what, 1);
    }
}
