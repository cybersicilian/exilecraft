package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.hbm.ntm.api.ReactorUpgrades;
import com.hbm.ntm.rbmk.sim.Boost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The port's {@link ReactorUpgrades}, answered by the pack's machine upgrades (#2525; docs/plans/multiblock-upgrades.md
 * § 1; plan § 2.1's table): the formed reactor's definition gives 6 slots at Act 8, and {@code MachineUpgrades.read}
 * searches its footprint (shield, console, columns, lids), so Oritech's addons are its first grade. Speed drives the
 * rods, efficiency lowers burnup, capacity raises the heat limit and the boilers' draw, each chambers step lets the
 * console address two more columns a side (19 at most), yield raises the outgasser's output.
 */
public final class HbmReactorUpgrades implements ReactorUpgrades {
    /** Columns a side one chambers step adds. */
    static final int GRID_PER_CHAMBER = 4;

    private HbmReactorUpgrades() {}

    static void install() { ReactorUpgrades.install(new HbmReactorUpgrades()); }

    @Override
    public Boost read(ServerLevel level, BlockPos console) {
        return FormedParts.master(level, console).map(m -> boost(MachinePanels.upgrades(m).stats())).orElse(Boost.NONE);
    }

    /** The reactor's multipliers from the pack's summed upgrade stats. */
    static Boost boost(UpgradeStats s) {
        if (s.count() == 0) return Boost.NONE;
        return new Boost(1 / s.workTime(), s.fuel(), s.capacity(), Boost.BASE_GRID + GRID_PER_CHAMBER * (s.jobs() - 1), 1 + s.yield());
    }
}
