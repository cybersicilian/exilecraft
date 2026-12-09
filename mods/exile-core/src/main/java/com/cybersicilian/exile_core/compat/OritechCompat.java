package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.pollution.PollutionTable;
import java.lang.reflect.Method;
import net.neoforged.bus.api.IEventBus;

/**
 * Oritech, the pack's fork in mods/oritech (mod id {@code oritech}). Engineering: placing controllers, machine cores,
 * addons and reactor and accelerator parts pays their builder ({@code machine_xp/oritech.json}); nickel, uranium and
 * platinum ores train Mining ({@code skill_xp/oritech.json}). Machines running on their own train nothing.
 *
 * <p>First runs (#81): {@code MachineBlockEntity.craftItem} reports to {@link MachineRuns} through
 * {@code mixin/compat/oritech/OritechFirstRunMixin}, beside the echo-core mixins already on that class, so the fork
 * keeps building without Exile Core.
 *
 * <p>Smoke (#945): {@code pollution/emitters_oritech.json}'s rows (from tools/pollution/emitters.csv) are marked
 * working, and the probe here answers with {@code MachineBlockEntity.isActivelyWorking} (worked within the last 15
 * ticks), so an idle foundry or refinery is clean.
 */
final class OritechCompat {
    private OritechCompat() {}

    private static final String UPGRADABLE = "rearth.oritech.block.base.entity.UpgradableMachineBlockEntity",
            MACHINE = "rearth.oritech.block.base.entity.MachineBlockEntity";

    static void init(IEventBus game) {
        // Drive shards and echo cores (#1116): Oritech's upgradable machines take them; the rates are scaled in
        // mixin/compat/oritech through Oritech's own speed and efficiency multipliers.
        try {
            Class<?> upgradable = Class.forName(UPGRADABLE);
            MachineBoosts.addAdapter(be -> upgradable.isInstance(be));
        } catch (ClassNotFoundException absent) {
            // another Oritech build: no slot on its machines
        }
        try {
            Class<?> machine = Class.forName(MACHINE);
            Method working = machine.getMethod("isActivelyWorking");
            PollutionTable.workProbe(machine::isInstance, be -> {
                try {
                    return (boolean) working.invoke(be);
                } catch (ReflectiveOperationException | RuntimeException broken) {
                    return true;
                }
            });
        } catch (ClassNotFoundException | NoSuchMethodException absent) {
            // another Oritech build: its rows count whenever the machine stands
        }
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First runs are mixins.
    }
}
