package com.cybersicilian.exile_legends.raids.defence;

import com.cybersicilian.exile_legends.ExileLegends;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Tells the Command Post what the raiders read (#1908), when Exile Command is there. Kept apart from
 * {@link CommandDefence} so nothing of Command's is touched without it.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class DefenceHooks {
    private DefenceHooks() {
    }

    @SubscribeEvent
    static void onSetup(FMLCommonSetupEvent e) {
        if (CommandDefence.loaded()) e.enqueueWork(CommandDefence::install);
    }
}
