package com.cybersicilian.exile_command.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/**
 * The town's menders on Exile Core's shared repair list (#1911, {@code RepairCrews}): a spot another crew has taken
 * (MineTorio's construction robots, a ghost promised to one) is left to it, and a spot a mender takes holds the other
 * crews off for {@link #HOLD} ticks, given back if it drops the job. Every Core type is named only inside a method that
 * has checked Core is loaded; without it nothing is claimed.
 */
public final class CoreRepairs {
    /** How long a mender's claim holds the other crews off: two minutes, more than a walk to the stores and back. */
    public static final int HOLD = 2400;

    private CoreRepairs() {
    }

    private static boolean present() {
        return ModList.get().isLoaded("exile_core");
    }

    /** Whether another crew has taken the spot at {@code pos}. */
    public static boolean claimed(ServerLevel level, BlockPos pos) {
        return present() && com.cybersicilian.exile_core.api.RepairCrews.claimed(level, pos);
    }

    /** A mender takes the spot at {@code pos}: the other crews leave it for {@link #HOLD} ticks. */
    public static void take(ServerLevel level, BlockPos pos) {
        if (present()) com.cybersicilian.exile_core.api.RepairCrews.hold(level, pos, level.getGameTime() + HOLD);
    }

    /** A mender dropped the spot at {@code pos} unmended: the other crews may take it again. */
    public static void release(ServerLevel level, BlockPos pos) {
        if (present()) com.cybersicilian.exile_core.api.RepairCrews.hold(level, pos, level.getGameTime());
    }
}
