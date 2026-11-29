package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingEvents;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.RackPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of crafting: the stump's grid renderer, the inlaid cells of the inventory grid, and the rack screen. */
public final class CraftingClient {
    private CraftingClient() {}

    private static final int WOOD = 0xFF9C7448, GRAIN = 0xFF84603A, EDGE = 0xFF5A3E22;

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(CraftingRegistry.STUMP_BE.get(), StumpRenderer::new));
        NeoForge.EVENT_BUS.addListener((ContainerScreenEvent.Render.Foreground e) -> {
            if (!(e.getContainerScreen() instanceof InventoryScreen screen)) return;
            for (Slot slot : screen.getMenu().slots) if (slot instanceof CraftingEvents.LockedSlot) inlay(e.getGuiGraphics(), slot.x, slot.y);
        });
    }

    /** A locked cell of your own grid, drawn as inlaid wood over the empty slot. */
    private static void inlay(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, EDGE);
        g.fill(x, y, x + 16, y + 16, WOOD);
        g.fill(x + 1, y + 4, x + 15, y + 5, GRAIN);
        g.fill(x + 3, y + 9, x + 13, y + 10, GRAIN);
        g.fill(x + 2, y + 13, x + 9, y + 14, GRAIN);
    }

    public static void openRack(RackPayloads.Cards msg) {
        Minecraft.getInstance().setScreen(new RackScreen(msg));
    }
}
