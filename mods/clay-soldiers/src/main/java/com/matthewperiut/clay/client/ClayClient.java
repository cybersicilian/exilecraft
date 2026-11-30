package com.matthewperiut.clay.client;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.registry.ClayEntities;
import com.matthewperiut.clay.registry.ClayItems;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Client wiring: entity renderers and the doll items' colour tints. */
@EventBusSubscriber(modid = ClayMod.MOD_ID, value = Dist.CLIENT)
public final class ClayClient {
    private ClayClient() {
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        ClayEntities.SOLDIERS.values().forEach(type -> event.registerEntityRenderer(type.get(), SoldierDollRenderer::new));
        ClayEntities.HORSES.forEach((kind, type) -> event.registerEntityRenderer(type.get(),
                context -> new HorseDollRenderer(context, kind.texture())));
    }

    @SubscribeEvent
    static void itemColours(RegisterColorHandlersEvent.Item event) {
        ClayItems.SOLDIERS.forEach((colour, item) -> event.register((stack, tintIndex) -> colour.itemTint(), item.get()));
        ClayItems.HORSES.forEach((kind, item) -> event.register((stack, tintIndex) -> kind.itemTint(), item.get()));
    }
}
