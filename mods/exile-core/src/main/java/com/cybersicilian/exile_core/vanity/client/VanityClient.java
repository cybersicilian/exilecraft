package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of vanity: the slot frames in the inventory, the empty-slot tooltip, the cloak layer and its tint. */
public final class VanityClient {
    private VanityClient() {}

    private static final int DARK = 0xFF373737, LIGHT = 0xFFFFFFFF, INNER = 0xFF8B8B8B, VANITY_INNER = 0xFF8E8296;

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (PlayerSkin.Model model : e.getSkins()) {
                if (e.getSkin(model) instanceof PlayerRenderer r) r.addLayer(new CloakLayer(r, e.getEntityModels()));
            }
        });
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> tint == 0 ? CloakItem.color(stack).getTextureDiffuseColor() : 0xFFFFFFFF, Vanity.CLOAK.get()));
        NeoForge.EVENT_BUS.addListener(VanityClient::frames);
        NeoForge.EVENT_BUS.addListener(VanityClient::emptyTooltip);
    }

    /** Frames for the slots the inventory texture has none for: four vanity places, the cape, the moved offhand. */
    private static void frames(ContainerScreenEvent.Render.Background e) {
        if (!(e.getContainerScreen() instanceof InventoryScreen screen)) return;
        GuiGraphics g = e.getGuiGraphics();
        int left = screen.getGuiLeft(), top = screen.getGuiTop();
        for (Slot s : screen.getMenu().slots) {
            if (s instanceof VanitySlot) frame(g, left + s.x, top + s.y, VANITY_INNER);
        }
        frame(g, left + Vanity.OFFHAND_X, top + Vanity.BOTTOM_Y, INNER);
    }

    private static void frame(GuiGraphics g, int x, int y, int inner) {
        g.fill(x - 1, y - 1, x + 17, y + 17, DARK);
        g.fill(x, y, x + 17, y + 17, LIGHT);
        g.fill(x, y, x + 16, y + 16, inner);
    }

    /** An empty vanity slot says what it is for. */
    private static void emptyTooltip(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen screen)) return;
        if (!(screen.getSlotUnderMouse() instanceof VanitySlot slot) || slot.hasItem()) return;
        if (!screen.getMenu().getCarried().isEmpty()) return;
        Component tip = Component.translatable("exile_core.vanity.slot." + slot.place().name().toLowerCase(java.util.Locale.ROOT));
        e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tip, e.getMouseX(), e.getMouseY());
    }
}
