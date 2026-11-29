package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of storage: stick posts (ropes, floor, tally slate), piles, and the lock drawn on locked slots. */
public final class StorageClient {
    private static final ResourceLocation LOCKED_SLOT =
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/gui/locked_slot.png");

    private StorageClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(StockpileRegistry.STICK_POST_BE.get(), PostRenderer::new);
            e.registerBlockEntityRenderer(StockpileRegistry.PILE_BE.get(), PileRenderer::new);
        });
        NeoForge.EVENT_BUS.addListener(StorageClient::drawLocks);
    }

    private static void drawLocks(ContainerScreenEvent.Render.Foreground e) {
        Player player = Minecraft.getInstance().player;
        if (!InventoryLock.active(player)) return;
        for (Slot slot : e.getContainerScreen().getMenu().slots) {
            if (!slot.isActive() || !(slot.container instanceof Inventory)) continue;
            if (InventoryLock.isLocked(player, slot.getContainerSlot())) {
                e.getGuiGraphics().blit(LOCKED_SLOT, slot.x, slot.y, 0f, 0f, 16, 16, 16, 16);
            }
        }
    }
}
