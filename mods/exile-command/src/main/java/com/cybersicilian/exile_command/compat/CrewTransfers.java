package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_commons.world.Payroll;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;

/** A panel can take the viewer's own station worker directly. No RELEASE between shifts. */
final class CrewTransfers {
    private CrewTransfers() {}

    static boolean allowed(ServerPlayer p, PathfinderMob body, BlockPos from, BlockPos to) {
        if (!ExileSkills.has(p, "middle_management.restructuring") || !p.isAlive() || !p.mayBuild() || p.isSpectator()
                || !(body instanceof TownspersonEntity hand) || hand.isBound() || hand.isBaby() || hand.isMigrating()
                || Roles.role(hand) != RoleKind.WORKER || from.equals(to) || !access(p, from) || !access(p, to)
                || Payroll.contract(p.serverLevel(), hand).isPresent()) return false;
        var speaker = TownTopics.speaker(p.serverLevel(), hand).orElse(null);
        if (speaker == null || speaker.person().isChild(speaker.town().settlement.day)) return false;
        var job = speaker.person().employment;
        return job != null && job.station == from.asLong() && job.employer.equals(Characters.id(p))
                && job.dimension.equals(p.level().dimension().location().toString());
    }

    private static boolean access(ServerPlayer p, BlockPos at) {
        var level = p.serverLevel();
        return level.isLoaded(at) && level.getWorldBorder().isWithinBounds(at)
                && level.mayInteract(p, at) && !Locks.keepsOut(level, at, p) && CoreWork.isStation(level, at);
    }
}
