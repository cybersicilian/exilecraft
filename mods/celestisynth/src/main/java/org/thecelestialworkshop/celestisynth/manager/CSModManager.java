package org.thecelestialworkshop.celestisynth.manager;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;

public final class CSModManager {

    public static void registerAll(IEventBus modBus, IEventBus forgeBus, ModContainer container) {
        CSConfigManager.registerConfigs(container);
        CSRegistryManager.registerRegistries(modBus);
        CSEventManager.registerEvents(modBus, forgeBus);
    }
}
