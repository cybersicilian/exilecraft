package com.hbm.ntm.api;

import com.hbm.ntm.rbmk.sim.Boost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * What the pack's machine upgrades do to a formed RBMK (docs/plans/hbm-port.md § 2.1, "Upgrades on the pack's model";
 * #2525). The port never imports the pack's code (plan § 3, point 4), so it only declares this seam: the reactor asks
 * {@link #get()} for its {@link Boost} every few seconds, and the pack installs the real reader at load time (Exile
 * Core's {@code MachineUpgrades.read(level, footprint, 6, 8)} over the shield and lid). Until it does, every reactor
 * runs with {@link Boost#NONE}.
 */
public interface ReactorUpgrades {
    /** The multipliers for the reactor whose console stands at {@code console}. */
    Boost read(ServerLevel level, BlockPos console);

    /** No pack installed: no upgrades. */
    ReactorUpgrades NONE = (level, console) -> Boost.NONE;

    static ReactorUpgrades get() { return Holder.upgrades; }

    /** Installs the pack's reader (null puts {@link #NONE} back). */
    static void install(ReactorUpgrades upgrades) { Holder.upgrades = upgrades == null ? NONE : upgrades; }

    final class Holder {
        private static volatile ReactorUpgrades upgrades = NONE;

        private Holder() {}
    }
}
