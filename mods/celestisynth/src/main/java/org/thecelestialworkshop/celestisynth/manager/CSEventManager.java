package org.thecelestialworkshop.celestisynth.manager;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import org.thecelestialworkshop.celestisynth.api.animation.player.CSAnimator;
import org.thecelestialworkshop.celestisynth.client.events.CSClientMiscEvents;
import org.thecelestialworkshop.celestisynth.client.events.CSClientSetupEvents;
import org.thecelestialworkshop.celestisynth.common.events.CSCommonMiscEvents;
import org.thecelestialworkshop.celestisynth.common.events.CSCommonSetupEvents;
import org.thecelestialworkshop.celestisynth.common.registry.CSAttributes;

public final class CSEventManager {

    static void registerEvents(IEventBus modBus, IEventBus forgeBus) {
        if (FMLEnvironment.dist.isClient()) {
            modBus.register(CSClientSetupEvents.class);
            forgeBus.register(CSClientMiscEvents.class);
            modBus.addListener(CSAnimator::registerAnimationLayer);
        }
        modBus.register(CSCommonSetupEvents.CSModSetupEvents.class);
        modBus.addListener(CSNetworkManager::registerPayloads);
        modBus.addListener(CSAttributes::modifyEntityAttributes);
        forgeBus.register(CSCommonSetupEvents.CSForgeSetupEvents.class);
        forgeBus.register(CSCommonMiscEvents.class);
        forgeBus.register(CSCommandsManager.class);
    }
}
