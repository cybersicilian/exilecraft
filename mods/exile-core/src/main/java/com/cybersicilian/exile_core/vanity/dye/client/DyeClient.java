package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
import com.cybersicilian.exile_core.vanity.dye.WearableDyeItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Client side of wearable dyes: the dye shader, the vial's liquid tint, and dyed leather's tint (its plain dye, as
 * {@code base_color}, over a pale hide of its own so light dyes read, #2747 and #2788). The slots' frames and the narrowed preview
 * are {@code vanity/client/VanityClient}'s; the armour and cloak hooks call {@link DyedBuffers}.
 */
public final class DyeClient {
    private DyeClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(DyeShader::register);
        // The same neutral hide as dyed leather, in a sun-bleached tan.
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> 0xFFFFCF86, CampfireRegistry.DRY_LEATHER.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> tint == 0 ? 0xFF000000 | WearableDyeItem.liquid(stack) : 0xFFFFFFFF, Dyes.WEARABLE_DYE.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, tint) -> {
            DyeColor c = stack.get(DataComponents.BASE_COLOR);
            return tint == 0 && c != null ? 0xFF000000 | c.getTextureDiffuseColor() : 0xFFFFFFFF;
        }, Items.LEATHER));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(Items.LEATHER,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dyed"),
                (stack, level, entity, seed) -> stack.has(DataComponents.BASE_COLOR) ? 1f : 0f)));
    }
}
