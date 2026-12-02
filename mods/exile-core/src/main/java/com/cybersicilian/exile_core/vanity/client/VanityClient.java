package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client side of vanity: the slot frames in every inventory view ({@link InventoryViews}: vanilla's, Exile's, a worn
 * backpack's) for the vanity places and row dyes, their empty-slot tooltips, the strip they stand in right of Exile's
 * and the backpack's panels, the preview narrowed for the dye column on vanilla's screen, the cloak
 * and clothes layers and their tints.
 */
public final class VanityClient {
    private VanityClient() {}

    /** A well's inside; a vanity place's is plum, so it reads as a look and not as armour. */
    private static final int INNER = DuskArt.opaque(Dusk.SLOT), VANITY_INNER = 0xFF1A1018;
    /** Where vanilla's inventory screen starts the player preview's box, from the panel's left. */
    private static final int PREVIEW_X = 26;
    /** The strip's pieces in Exile's inventory texture (tools/gui/dusk_textures.py): top cap, one slot row's band, bottom cap. */
    public static final ResourceLocation KIT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/gui/container/inventory.png");
    private static final int STRIP_U = 176, STRIP_V = 32, CAP = 7, SLOT = 18, TUCK = 3;

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (PlayerSkin.Model model : e.getSkins()) {
                if (e.getSkin(model) instanceof PlayerRenderer r) {
                    r.addLayer(new CloakLayer(r, e.getEntityModels()));
                    r.addLayer(new ClothesLayer(r));
                }
            }
        });
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register(
                (stack, tint) -> tint == 0 ? CloakItem.color(stack).getTextureDiffuseColor() : 0xFFFFFFFF, Vanity.CLOAK.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> Clothes.ALL.forEach(i -> e.register((stack, tint) ->
                tint == 0 && i.get().piece().cloth() ? 0xFF000000 | i.get().colour(stack) : 0xFFFFFFFF, i.get())));
        NeoForge.EVENT_BUS.addListener(VanityClient::frames);
        NeoForge.EVENT_BUS.addListener(VanityClient::emptyTooltip);
    }

    /** Frames for the vanity places and row dyes, which no panel texture has wells for; on vanilla's, the moved offhand. */
    private static void frames(ContainerScreenEvent.Render.Background e) {
        AbstractContainerScreen<?> screen = InventoryViews.of(e.getContainerScreen());
        if (screen == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int left = screen.getGuiLeft(), top = screen.getGuiTop();
        for (Slot s : screen.getMenu().slots) {
            if (s.container instanceof VanityContainer && s.isActive()) frame(g, left + s.x, top + s.y, VANITY_INNER);
        }
        if (screen instanceof InventoryScreen) frame(g, left + Vanity.OFFHAND_X, top + Vanity.BOTTOM_Y, INNER);
    }

    private static void frame(GuiGraphics g, int x, int y, int inner) {
        DuskArt.slot(g, x - 1, y - 1, 18, 18);
        g.fill(x, y, x + 16, y + 16, inner);
    }

    /**
     * The strip's backing right of a panel whose right edge is at {@code right}, holding {@code rows} slot rows from
     * the slot row {@code top} (screen pixels, as {@link VanityLayout#strip}). Drawn before the panel, which covers
     * its tucked edge; the frames go over it.
     */
    public static void strip(GuiGraphics g, int right, int top, int rows) {
        int x = right - TUCK, y = top - 1 - CAP, w = TUCK + VanityLayout.STRIP_WIDTH;
        g.blit(KIT, x, y, STRIP_U, STRIP_V, w, CAP);
        for (int k = 0; k < rows; k++) g.blit(KIT, x, y + CAP + k * SLOT, STRIP_U, STRIP_V + CAP, w, SLOT);
        g.blit(KIT, x, y + CAP + rows * SLOT, STRIP_U, STRIP_V + CAP + SLOT, w, CAP);
    }

    /** The strip {@link #strip} draws, in screen pixels: a click there is not outside, a recipe viewer keeps clear. */
    public static Rect2i stripArea(int right, int top, int rows) {
        return new Rect2i(right, top - 1 - CAP, VanityLayout.STRIP_WIDTH, CAP * 2 + rows * SLOT);
    }

    /**
     * Vanilla's preview box cut back to end one pixel before the dye column (its right edge redrawn there); returns the
     * preview's new right edge. Called as the inventory screen draws its background, before the player is drawn.
     */
    public static int narrowPreview(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int edge = x1 - PREVIEW_X + VanityLayout.VANILLA.dyeX() - 2;   // the box's frame: a dark row above y1, a light column and row at x2, y2
        g.fill(edge + 1, y1 - 1, x2 + 1, y2 + 1, DuskArt.opaque(Dusk.PANEL));
        g.fill(edge, y1 - 1, edge + 1, y2 + 1, DuskArt.opaque(Dusk.SLOT_EDGE));
        return Math.min(edge, x2);
    }

    /** An empty vanity or dye slot says what it is for. */
    private static void emptyTooltip(ScreenEvent.Render.Post e) {
        AbstractContainerScreen<?> screen = InventoryViews.of(e.getScreen());
        if (screen == null) return;
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || slot.hasItem() || !screen.getMenu().getCarried().isEmpty()) return;
        String key = slot instanceof VanitySlot v ? "exile_core.vanity.slot." + v.place().name()
                : slot instanceof DyeSlot d ? "exile_core.dye.slot." + d.row().name() : null;
        if (key == null) return;
        Component tip = Component.translatable(key.toLowerCase(java.util.Locale.ROOT));
        e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tip, e.getMouseX(), e.getMouseY());
    }
}
