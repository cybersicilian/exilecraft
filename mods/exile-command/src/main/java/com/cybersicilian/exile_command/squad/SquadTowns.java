package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * Which town a post's squads belong to, and where a soldier's home stores are. With Exile Commons a town is its
 * settlement; without it, posts act everywhere, so each dimension is one town.
 */
public final class SquadTowns {
    private SquadTowns() {
    }

    private static boolean commons() {
        return ModList.get().isLoaded("exile_commons");
    }

    /** The key a post's squads are saved under. */
    public static UUID key(ServerLevel level, BlockPos post) {
        if (commons()) {
            var town = CommonsPosts.town(level, post);
            if (town.isPresent()) return town.get();
        }
        return UUID.nameUUIDFromBytes(("exile_command:" + level.dimension().location()).getBytes(StandardCharsets.UTF_8));
    }

    /** Where a soldier eats from with no supply crate set: the stores near its home, else its town's hall, else where it stands. */
    public static BlockPos home(ServerLevel level, PathfinderMob mob) {
        if (!commons()) return mob.blockPosition();
        return CommonsRoles.home(mob).or(() -> CommonsRoles.townCenter(level, mob.blockPosition())).orElse(mob.blockPosition());
    }
}
