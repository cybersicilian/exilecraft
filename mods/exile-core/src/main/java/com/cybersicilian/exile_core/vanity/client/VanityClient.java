package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import com.cybersicilian.exile_core.vanity.dye.Dyes;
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

/**
 * Client side of vanity: the slot frames in the inventory (vanity places and row dyes), the empty-slot tooltips, the
 * preview narrowed for the dye column, the cloak layer and its tint.
 */
public final class VanityClient {
    private VanityClient() {}

    private static final int DARK = 0xFF373737, LIGHT = 0xFFFFFFFF, INNER = 0xFF8B8B8B, VANITY_INNER = 0xFF8E8296;
    private static final int PANEL = 0xFFC6C6C6, CORNER = 0xFF8B8B8B;
    /** Where vanilla's inventory screen starts the player preview's box, from the panel's left. */
    private static final int PREVIEW_X = 26;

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
            if (s instanceof VanitySlot || s instanceof DyeSlot) frame(g, left + s.x, top + s.y, VANITY_INNER);
        }
        frame(g, left + Vanity.OFFHAND_X, top + Vanity.BOTTOM_Y, INNER);
    }

    private static void frame(GuiGraphics g, int x, int y, int inner) {
        g.fill(x - 1, y - 1, x + 17, y + 17, DARK);
        g.fill(x, y, x + 17, y + 17, LIGHT);
        g.fill(x, y, x + 16, y + 16, inner);
    }

    /**
     * Vanilla's preview box cut back to end one pixel before the dye column (its right edge redrawn there); returns the
     * preview's new right edge. Called as the inventory screen draws its background, before the player is drawn.
     */
    public static int narrowPreview(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int edge = x1 - PREVIEW_X + Dyes.BODY_X - 2;   // the box's frame: a dark row above y1, a light column and row at x2, y2
        g.fill(edge + 1, y1 - 1, x2 + 1, y2 + 1, PANEL);
        g.fill(edge, y1 - 1, edge + 1, y1, CORNER);
        g.fill(edge, y1, edge + 1, y2 + 1, LIGHT);
        return Math.min(edge, x2);
    }

    /** An empty vanity or dye slot says what it is for. */
    private static void emptyTooltip(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen screen)) return;
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || slot.hasItem() || !screen.getMenu().getCarried().isEmpty()) return;
        String key = slot instanceof VanitySlot v ? "exile_core.vanity.slot." + v.place().name()
                : slot instanceof DyeSlot d ? "exile_core.dye.slot." + d.row().name() : null;
        if (key == null) return;
        Component tip = Component.translatable(key.toLowerCase(java.util.Locale.ROOT));
        e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tip, e.getMouseX(), e.getMouseY());
    }
}
