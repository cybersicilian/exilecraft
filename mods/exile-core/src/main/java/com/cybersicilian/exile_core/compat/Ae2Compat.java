package com.cybersicilian.exile_core.compat;

import net.neoforged.bus.api.IEventBus;

/**
 * Applied Energistics 2 (mod id {@code ae2}). Engineering: placing network blocks and the crafting CPU, spatial and
 * quantum multiblocks pays their builder ({@code machine_xp/ae2.json}). Autocrafting, molecular assemblers and the IO
 * port running on their own train nothing; certus quartz clusters train Mining ({@code skill_xp/ae2.json}). AE2's
 * screens are an allowed menu.
 *
 * <p>TODO(first runs): AE2 has no event for an inscriber or charger finishing a recipe. A mixin on the inscriber's and
 * charger's finish step should call {@link MachineBuilding#firstRun}; the molecular assembler is automation and
 * should stay silent. See docs/wiring.md.
 *
 * <p>Laser power (#1104): the quantum link and spatial IO run only on a beam ({@code compat/ae2/Ae2Beams}).
 */
final class Ae2Compat {
    private Ae2Compat() {}

    static void init(IEventBus game) {
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First-run hooks go here.
        com.cybersicilian.exile_core.compat.ae2.Ae2Beams.init(game);
    }
}
