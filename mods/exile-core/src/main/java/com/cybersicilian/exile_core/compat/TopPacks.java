package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Core's built-in client packs ({@code resourcepacks/<name>} in its jar), always on and above every mod's assets. An
 * override of another mod's strings or textures goes in one of these rather than in Core's own assets, so it wins
 * whatever the mod load order (Core loads before some mods it overrides, for their events or capabilities).
 */
public final class TopPacks {
    private TopPacks() {}

    public static void register(IEventBus modBus, String name, String title) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "resourcepacks/" + name);
        modBus.addListener((AddPackFindersEvent e) -> {
            if (e.getPackType() != PackType.CLIENT_RESOURCES) return;
            e.addPackFinders(path, PackType.CLIENT_RESOURCES, Component.literal(title), PackSource.BUILT_IN, true,
                    Pack.Position.TOP);
        });
    }
}
