package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.cybersicilian.exile_core.vanity.dye.WearableDyeItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Client side of wearable dyes: the dye shader and the vial's liquid tint. The slots' frames and the narrowed preview
 * are {@code vanity/client/VanityClient}'s; the armour and cloak hooks call {@link DyedBuffers}.
 */
public final class DyeClient {
    private DyeClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(DyeShader::register);
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> tint == 0 ? 0xFF000000 | WearableDyeItem.liquid(stack) : 0xFFFFFFFF, Dyes.WEARABLE_DYE.get()));
    }
}
