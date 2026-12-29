package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import com.cybersicilian.exile_core.ui.client.BlockedSlot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client side of storage: stick posts (ropes, floor, tally slate) and the roping guide ({@link RopeGuide}), piles, gear
 * racks, and your own locked inventory rows. In play your own rows stop at one and the backpack you wear carries the
 * rest (#16), and the inventory shows the pack's rows as its own; so in any other screen your locked rows show blocked
 * out ({@link BlockedSlot}), and pointing at one says where the rest of your things are.
 */
public final class StorageClient {
    /** Where this frame's blocked slots are, in screen pixels, for the hover text. */
    private static final List<int[]> BLOCKED = new ArrayList<>();

    private StorageClient() {}

    public static void init(IEventBus modBus) {
        BookcaseModel.init(modBus);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(StockpileRegistry.STICK_POST_BE.get(), PostRenderer::new);
            e.registerBlockEntityRenderer(StockpileRegistry.PILE_BE.get(), PileRenderer::new);
            e.registerBlockEntityRenderer(StorageRegistry.STORAGE_BOX_BE.get(), GearRackRenderer::new);   // draws racks only
        });
        // The parts pouch swaps to its filled model as vanilla's bundle does, by count out of 512.
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() ->
                net.minecraft.client.renderer.item.ItemProperties.register(StorageRegistry.PARTS_POUCH.get(),
                        net.minecraft.resources.ResourceLocation.withDefaultNamespace("filled"),
                        (stack, level, entity, seed) -> com.cybersicilian.exile_core.storage.pouch.PartsPouchItem.fullness(stack))));
        RopeGuide.init();
        NeoForge.EVENT_BUS.addListener(StorageClient::drawLocks);
        NeoForge.EVENT_BUS.addListener(StorageClient::hover);
    }

    private static void drawLocks(ContainerScreenEvent.Render.Foreground e) {
        BLOCKED.clear();
        Player player = Minecraft.getInstance().player;
        if (!InventoryLock.active(player)) return;
        AbstractContainerScreen<?> screen = e.getContainerScreen();
        GuiGraphics g = e.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);   // over the slot's own highlight
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive() || !(slot.container instanceof Inventory)) continue;
            if (!InventoryLock.isLocked(player, slot.getContainerSlot())) continue;
            BlockedSlot.draw(g, slot.x, slot.y);
            BLOCKED.add(new int[] {screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y});
        }
        g.pose().popPose();
    }

    private static void hover(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> screen) || !screen.getMenu().getCarried().isEmpty()) return;
        for (int[] at : BLOCKED) {
            if (BlockedSlot.over(at[0], at[1], e.getMouseX(), e.getMouseY())) {
                e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, Component.translatable("exile_core.inventory.pack_rows"),
                        e.getMouseX(), e.getMouseY());
                return;
            }
        }
    }
}
