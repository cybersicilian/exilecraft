package com.cybersicilian.exile_core.explosive.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.explosive.Casing;
import com.cybersicilian.exile_core.explosive.Explosives;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * A lit charge is drawn as its item; a bomb rabbit as a rabbit with the bomb on its back. Each charge's model picks
 * its casing's overlay by the {@code exile_core:casing} property: 0 plain, 0.5 sticky, 1 bouncy.
 */
public final class ExplosivesClient {
    public static final ResourceLocation CASING = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "casing");

    private ExplosivesClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(Explosives.THROWN_CHARGE.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0F, false));
            e.registerEntityRenderer(Explosives.BOMB_RABBIT.get(), BombRabbitRenderer::new);
        });
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> Explosives.CHARGES.values().forEach(item ->
                ItemProperties.register(item.get(), CASING, (stack, level, entity, seed) -> Casing.of(stack).ordinal() * 0.5F))));
    }
}
