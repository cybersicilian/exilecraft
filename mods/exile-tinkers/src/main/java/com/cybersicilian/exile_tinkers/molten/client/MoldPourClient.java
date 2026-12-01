package com.cybersicilian.exile_tinkers.molten.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.molten.MoldPour;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * The filled mold's molten face (model tint 0) takes the colour its pouring recipe set ({@code minecraft:dyed_color},
 * the average of the metal's still fluid texture, computed by the generator). Tinkers' fluids carry their colour in
 * their textures, not as a tint, so there is no fluid tint to read here.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MoldPourClient {
    private static final int WHITE = 0xFFFFFFFF;

    private MoldPourClient() {
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> tint == 0 ? DyedItemColor.getOrDefault(stack, WHITE) : WHITE,
                MoldPour.FILLED_INGOT_MOLD.get());
    }
}
