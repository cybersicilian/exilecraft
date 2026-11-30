package com.cybersicilian.exile_core.compat;

import net.neoforged.bus.api.IEventBus;

/**
 * Oritech, the pack's fork in mods/oritech (mod id {@code oritech}). Engineering: placing controllers, machine cores,
 * addons and reactor and accelerator parts pays their builder ({@code machine_xp/oritech.json}); nickel, uranium and
 * platinum ores train Mining ({@code skill_xp/oritech.json}). Machines running on their own train nothing.
 *
 * <p>TODO(first runs): the fork is ours, so it needs no mixin. Its {@code MachineBlockEntity} should call
 * {@link MachineBuilding#firstRun} with the recipe id when it finishes a recipe, against Exile Core as a compileOnly
 * dependency of the fork. That change lives in mods/oritech, not here. See docs/wiring.md.
 */
final class OritechCompat {
    private OritechCompat() {}

    static void init(IEventBus game) {
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First-run hooks go here.
    }
}
