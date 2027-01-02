package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;

/** Keep the mill's paid, single-stroke clock and its preview in step. */
final class EscapementMill {
    private EscapementMill() {}

    private static boolean isMill(FormedMachine machine) {
        String id = machine.definition().toString();
        return id.equals("exile_core:escapement_mill_works")
                || id.equals("exile_framed:exile_core/escapement_mill_works");
    }

    static boolean due(FormedMachine machine, long now, long ready) {
        if (isMill(machine)) return now >= ready;
        return WorkDeadline.due(now, ready, machine.controllerPos().asLong(), 5);
    }

    static int previewTicks(FormedMachine machine, int base, UpgradeStats stats) {
        if (!isMill(machine)) return stats.ticks(base);
        return CycleRemainder.preview(machine.data(), base * stats.workTime());
    }
}
