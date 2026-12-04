package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;

/** Roles' view of Exile Commons, called only once {@code ModList} says it is loaded: jobs, homes and towns. */
public final class CommonsRoles {
    private CommonsRoles() {
    }

    /** A townsperson's job (its outfit is its profession id), else empty. */
    public static Optional<String> profession(PathfinderMob mob) {
        if (!(mob instanceof TownspersonEntity t) || t.outfit().isEmpty()) return Optional.empty();
        return Optional.of(t.outfit());
    }

    /** Where a townsperson shelters: its home. */
    public static Optional<BlockPos> home(PathfinderMob mob) {
        return mob instanceof TownspersonEntity t ? Optional.ofNullable(t.home()) : Optional.empty();
    }

    /** The centre of the town {@code pos} is in, if any. */
    public static Optional<BlockPos> townCenter(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).map(t -> t.center);
    }

    public static boolean inTown(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).townAt(level, pos).isPresent();
    }
}
