package com.cybersicilian.exile_core.compat;

import net.neoforged.bus.api.IEventBus;

/**
 * Applied Energistics 2 (mod id {@code ae2}). Engineering: placing network blocks and the crafting CPU, spatial and
 * quantum multiblocks pays their builder ({@code machine_xp/ae2.json}). Autocrafting, molecular assemblers and the IO
 * port running on their own train nothing; certus quartz clusters train Mining ({@code skill_xp/ae2.json}). AE2's
 * screens are an allowed menu.
 *
 * <p>First runs (#81): the inscriber's and charger's finish steps report to {@link MachineRuns}
 * ({@code mixin/compat/ae2/InscriberFirstRunMixin}, {@code ChargerFirstRunMixin}); the molecular assembler is
 * automation and stays silent.
 *
 * <p>Laser power (#1104): the quantum link and spatial IO run only on a beam ({@code compat/ae2/Ae2Beams}).
 *
 * <p>Wireless resupply (#543): the first worn terminal from Act 9 in range refills empty ammo slots from its network
 * ({@code compat/ae2/WirelessResupply}).
 *
 * <p>Cyberspace (#2375): the Cyberspace store is a cell whose goods stand as tiny blocks in its owner's Cyberspace
 * ({@code compat/ae2/CyberStores}, {@code CyberFloor}); a worn neural jack jacks in at a terminal ({@code CyberJack}).
 */
final class Ae2Compat {
    private Ae2Compat() {}

    static void init(IEventBus game) {
        // Build XP needs no registration: MachineBuilding pays any block in machine_xp (#544). First runs are mixins.
        com.cybersicilian.exile_core.compat.ae2.Ae2Beams.init(game);
        com.cybersicilian.exile_core.compat.ae2.WirelessResupply.init(game);
        com.cybersicilian.exile_core.compat.ae2.CyberStores.init(game);
        com.cybersicilian.exile_core.compat.ae2.CyberJack.init(game);
        if (com.cybersicilian.exile_core.storage.StorageConfig.STORAGE_11) {
            com.cybersicilian.exile_core.compat.ae2.ProjectTally.init(game);
        }
    }
}
