package com.cybersicilian.exile_core.mine.client;

import com.cybersicilian.exile_core.mine.DavyLampItem;
import com.cybersicilian.exile_core.mine.DeepMine;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** The Davy lamp's flame on its model (#321): steady, tall and blue, or sunk low. */
public final class DeepMineClient {
    private DeepMineClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(
                DeepMine.DAVY_LAMP.get(), DavyLampItem.FLAME_PROPERTY,
                (stack, level, entity, seed) -> DavyLampItem.flame(stack).ordinal())));
    }
}
