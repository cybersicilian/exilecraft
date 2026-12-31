package com.cybersicilian.exile.compat.manifold;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.skills.ExileSkills;
import io.github.stainlessstasis.manifold.factory_component.machine.MachinePace;

/**
 * Engineering's machine speed on Manifold's machines (#1266): a factory machine runs at the best
 * {@code engineering.machine_speed} bonus of whoever built or has opened it (up to 20% faster at 99). Manifold reads
 * the pace only when a machine is placed or opened, so the bonus costs nothing per tick.
 *
 * <p>Machine upgrades (#2408): the site pace is the speed of the upgrades against the machine's blocks
 * (read through {@link MachineUpgrades}, #2406), {@code 1 / workTime − 1}, so a +25% speed upgrade is a pace of 0.25 on top of the
 * engineer's. Core quality falls back to Act 6's grade (most Satiscraftory machines are Act 6). Manifold reads it on
 * load, on a neighbour change and when the machine is opened. Miners recheck the casing periodically; the upgrades' {@code addon_used} light is
 * not set here, since nothing keeps the last read to dim.
 */
public final class ManifoldPace {
    static final String STAT = "engineering.machine_speed";
    static final int ACT = 6;

    private ManifoldPace() {}

    public static void install() {
        MachinePace.install(p -> ExileSkills.bonus(p, STAT));
        MachinePace.installSite((level, footprint) -> {
            // Only speed and its extenders affect this adapter. Other blocks must not spend a pace slot.
            UpgradeStats s = MachineUpgrades.read(level, footprint, MachineUpgrades.DEFAULT_SLOTS, ACT,
                    kind -> "speed".equals(kind) || "extender".equals(kind)).stats();
            return s.count() == 0 ? 0 : 1 / s.workTime() - 1;
        });
    }
}
