package com.cybersicilian.exile_core.lore.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.lore.LoreBooks;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * A lore book's cover by its kind (#2925): the item model's overrides read {@code exile_core:cover}, 0 a journal, 0.5
 * field notes, 1 a treatise. The kind is the book's {@code custom_data.kind} where its loot or maker wrote one; else a
 * {@code treatise_} id is a treatise and any other book a journal (the client has no book table to look it up in).
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LoreBookClient {
    private LoreBookClient() {}

    @SubscribeEvent
    static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> ItemProperties.register(LoreBooks.BOOK.get(),
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cover"), (stack, level, entity, seed) -> cover(stack)));
    }

    static float cover(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String kind = tag.getString("kind");
        if (kind.isEmpty()) kind = tag.getString("book").contains(":treatise_") ? "treatise" : "journal";
        return switch (kind) {
            case "treatise" -> 1f;
            case "field_notes" -> 0.5f;
            default -> 0f;
        };
    }
}
