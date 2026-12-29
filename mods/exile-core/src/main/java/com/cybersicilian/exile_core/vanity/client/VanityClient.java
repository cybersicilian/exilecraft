package com.cybersicilian.exile_core.vanity.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.accessory.ArmorSlots;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityHidePayload;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.VanityOutfitPayload;
import com.cybersicilian.exile_core.vanity.VanityLayout;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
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
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Client side of vanity: the slot frames in every inventory view ({@link InventoryViews}: vanilla's, Exile's, a worn
 * backpack's) for the vanity places and row dyes, their empty-slot tooltips, the strip they stand in right of Exile's
 * and the backpack's panels, the preview narrowed for the dye column on vanilla's screen, the cloak
 * and clothes layers and their tints, and each place's eye, left of it, that hides its row or shows it again.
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
    /** How wide the strip's pieces are in the texture (tools/gui/dusk_textures.py drew it for one pair of columns). */
    private static final int TEXTURE_W = 50;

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
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> Clothes.ALL.forEach(i -> e.register((stack, tint) -> {
            Clothes.Piece p = i.get().piece();
            if (tint == 0 && p.cloth()) return 0xFF000000 | i.get().colour(stack);
            return tint == p.secondLayer() ? 0xFF000000 | i.get().second(stack) : 0xFFFFFFFF;
        }, i.get())));
        NeoForge.EVENT_BUS.addListener(VanityClient::frames);
        NeoForge.EVENT_BUS.addListener(VanityClient::emptyTooltip);
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            if (e.getItemStack().is(Vanity.VANITY_HEAD)) {
                e.getToolTip().add(Component.translatable("exile_core.vanity.slot.head").withStyle(ChatFormatting.GRAY));
            } else if (e.getItemStack().is(ArmorSlots.WORN_AS_ARMOR) && e.getEntity() != null) {
                var slot = e.getEntity().getEquipmentSlotForItem(e.getItemStack());
                if (slot.getType() == net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR) {
                    e.getToolTip().add(Component.translatable("exile_core.equipment." + slot.getName()).withStyle(ChatFormatting.GRAY));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(VanityClient::clickEye);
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
        Player me = Minecraft.getInstance().player;
        if (me == null) return;
        for (Slot s : screen.getMenu().slots) {
            if (!(s instanceof VanitySlot v) || !v.isActive()) continue;
            boolean hidden = Vanity.hidden(me, v.place());
            if (hidden) {   // the row's wells dimmed: nothing in it is drawn
                g.fill(left + s.x, top + s.y, left + s.x + 16, top + s.y + 16, 0x90000000);
                Slot dye = dyeOf(screen, v.place());
                if (dye != null) g.fill(left + dye.x, top + dye.y, left + dye.x + 16, top + dye.y + 16, 0x90000000);
            }
            if (eyeRoom(screen, s)) eye(g, left + s.x - EYE_OFF, top + s.y + 6, hidden);
        }
        if (screen instanceof InventoryScreen) frame(g, left + Vanity.OFFHAND_X, top + Vanity.BOTTOM_Y, INNER);
        Rect2i tabs = outfitTabs(screen);
        if (tabs != null) {
            int worn = me.getData(Vanity.ITEMS.get()).outfit();
            for (int o = 0; o < VanityItems.OUTFITS; o++) tab(g, left + tabs.getX() + o * (TAB_W + TAB_GAP), top + tabs.getY(), o, o == worn);
        }
    }

    /** The outfit tabs (#2152): small tabs in the strip's top cap, over the head row, one per outfit, marked by pips. */
    private static final int TAB_W = 8, TAB_H = 5, TAB_GAP = 2, TAB_LIFT = 7;

    /** Where the outfit tabs stand in menu pixels (x, y of the first; width and height of the row), or null when the view has no head row. */
    private static Rect2i outfitTabs(AbstractContainerScreen<?> screen) {
        Slot head = null, dye = null;
        for (Slot s : screen.getMenu().slots) {
            if (s instanceof VanitySlot v && v.place() == Place.HEAD && v.isActive()) head = s;
            if (s instanceof DyeSlot d && d.row() == Place.HEAD && d.isActive()) dye = s;
        }
        if (head == null) return null;
        int x = dye == null ? head.x : Math.min(head.x, dye.x);
        return new Rect2i(x, head.y - TAB_LIFT, VanityItems.OUTFITS * (TAB_W + TAB_GAP) - TAB_GAP, TAB_H);
    }

    /** One outfit tab: lit while worn, dim otherwise, with one to three pips for its number. */
    private static void tab(GuiGraphics g, int x, int y, int outfit, boolean worn) {
        int ink = worn ? 0xFFD8C8A4 : 0xFF5A4A3C, pip = worn ? 0xFF2A2018 : 0xFFA89A84;
        g.fill(x, y, x + TAB_W, y + TAB_H, 0xFF2A2018);
        g.fill(x + 1, y + 1, x + TAB_W - 1, y + TAB_H, ink);
        int pips = outfit + 1, px = x + (TAB_W - (pips * 2 - 1)) / 2;
        for (int k = 0; k < pips; k++) g.fill(px + k * 2, y + 2, px + k * 2 + 1, y + 3, pip);
    }

    /** The outfit tab under the pointer, or -1. */
    private static int tabAt(AbstractContainerScreen<?> screen, double mx, double my) {
        Rect2i tabs = outfitTabs(screen);
        if (tabs == null) return -1;
        int x = (int) Math.floor(mx) - screen.getGuiLeft() - tabs.getX(), y = (int) Math.floor(my) - screen.getGuiTop() - tabs.getY();
        if (x < 0 || y < 0 || y >= TAB_H || x >= tabs.getWidth() || x % (TAB_W + TAB_GAP) >= TAB_W) return -1;
        return x / (TAB_W + TAB_GAP);
    }

    /** Where a place's eye stands: this far left of its slot, in the strip's inset or gap. */
    private static final int EYE_OFF = 6, EYE_W = 5, EYE_H = 16;

    /** An eye five pixels wide: open in the light, shut and struck through while the row is hidden. */
    private static void eye(GuiGraphics g, int x, int y, boolean shut) {
        int ink = shut ? 0xFF6A5A4C : 0xFFD8C8A4, pupil = 0xFF2A2018;
        if (shut) {
            g.fill(x, y + 2, x + 5, y + 3, ink);
            g.fill(x + 1, y + 3, x + 2, y + 4, ink);
            g.fill(x + 3, y + 3, x + 4, y + 4, ink);
            return;
        }
        g.fill(x + 1, y, x + 4, y + 1, ink);
        g.fill(x, y + 1, x + 5, y + 2, ink);
        g.fill(x + 2, y + 1, x + 3, y + 2, pupil);
        g.fill(x + 1, y + 2, x + 4, y + 3, ink);
    }

    /** Whether there is room for a slot's eye left of it: no other slot stands there (vanilla's screen has none). */
    private static boolean eyeRoom(AbstractContainerScreen<?> screen, Slot s) {
        int x0 = s.x - EYE_OFF, x1 = s.x - 1;
        for (Slot o : screen.getMenu().slots) {
            if (o != s && o.isActive() && o.x - 1 < x1 && o.x + 17 > x0 && o.y - 1 < s.y + 16 && o.y + 17 > s.y) return false;
        }
        return true;
    }

    private static Slot dyeOf(AbstractContainerScreen<?> screen, Place p) {
        for (Slot s : screen.getMenu().slots) if (s instanceof DyeSlot d && d.row() == p && d.isActive()) return s;
        return null;
    }

    /** The vanity place whose eye is under the pointer, or null. */
    private static VanitySlot eyeAt(AbstractContainerScreen<?> screen, double mx, double my) {
        int x = (int) Math.floor(mx) - screen.getGuiLeft(), y = (int) Math.floor(my) - screen.getGuiTop();
        for (Slot s : screen.getMenu().slots) {
            if (s instanceof VanitySlot v && v.isActive() && x >= s.x - EYE_OFF && x < s.x - EYE_OFF + EYE_W && y >= s.y && y < s.y + EYE_H
                    && eyeRoom(screen, s)) return v;
        }
        return null;
    }

    /** A click on an eye hides its row or shows it again, for everyone who sees the wearer. */
    private static void clickEye(ScreenEvent.MouseButtonPressed.Pre e) {
        AbstractContainerScreen<?> screen = InventoryViews.of(e.getScreen());
        if (screen == null || e.getButton() != 0 || !screen.getMenu().getCarried().isEmpty()) return;
        int outfit = tabAt(screen, e.getMouseX(), e.getMouseY());
        VanitySlot v = eyeAt(screen, e.getMouseX(), e.getMouseY());
        if (outfit >= 0) PacketDistributor.sendToServer(new VanityOutfitPayload(outfit));
        else if (v != null) PacketDistributor.sendToServer(VanityHidePayload.of(v.place()));
        else return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        e.setCanceled(true);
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
        band(g, x, y, w, STRIP_V, CAP);
        for (int k = 0; k < rows; k++) band(g, x, y + CAP + k * SLOT, w, STRIP_V + CAP, SLOT);
        band(g, x, y + CAP + rows * SLOT, w, STRIP_V + CAP + SLOT, CAP);
    }

    /**
     * One band of the strip's texture at any width: its left part, its middle column stretched (the texture's band is
     * {@link #TEXTURE_W} wide, the strip now wider), its right part.
     */
    private static void band(GuiGraphics g, int x, int y, int w, int v, int h) {
        int half = TEXTURE_W / 2;
        g.blit(KIT, x, y, STRIP_U, v, half, h);
        for (int i = half; i < w - half; i++) g.blit(KIT, x + i, y, STRIP_U + half, v, 1, h);
        g.blit(KIT, x + w - half, y, STRIP_U + TEXTURE_W - half, v, half, h);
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
        if (!screen.getMenu().getCarried().isEmpty()) return;
        VanitySlot eye = eyeAt(screen, e.getMouseX(), e.getMouseY());
        Player me = Minecraft.getInstance().player;
        int outfit = tabAt(screen, e.getMouseX(), e.getMouseY());
        if (outfit >= 0 && me != null) {
            boolean worn = me.getData(Vanity.ITEMS.get()).outfit() == outfit;
            Component tip = Component.translatable(worn ? "exile_core.vanity.outfit_worn" : "exile_core.vanity.outfit", outfit + 1);
            e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tip, e.getMouseX(), e.getMouseY());
            return;
        }
        if (eye != null && me != null) {
            String row = Component.translatable("exile_core.vanity.row." + eye.place().name().toLowerCase(java.util.Locale.ROOT)).getString();
            Component tip = Component.translatable(Vanity.hidden(me, eye.place()) ? "exile_core.vanity.show" : "exile_core.vanity.hide", row);
            e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tip, e.getMouseX(), e.getMouseY());
            return;
        }
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || slot.hasItem()) return;
        String key = slot instanceof VanitySlot v ? "exile_core.vanity.slot." + v.place().name()
                : slot instanceof DyeSlot d ? "exile_core.dye.slot." + d.row().name() : null;
        if (key == null) return;
        Component tip = Component.translatable(key.toLowerCase(java.util.Locale.ROOT));
        e.getGuiGraphics().renderTooltip(Minecraft.getInstance().font, tip, e.getMouseX(), e.getMouseY());
    }
}
