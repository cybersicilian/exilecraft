package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.bestiary.BestiaryInit;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Ledger on the client: its key (J), the pages the server sends, and a ribbon on top of the inventory window that
 * opens it, with a brass dot while something waits to be chosen and a quill dot for an unread note. The Ledger's part
 * of the HUD plate is {@link LedgerHud}.
 */
public final class LedgerClient {
    public static final KeyMapping OPEN = new KeyMapping("key.exile_core.ledger", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, "key.categories.exile_core");

    static LedgerView latest;

    private LedgerClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        Ledger.onPages = p -> {
            latest = LedgerView.read(p.data());
            com.cybersicilian.exile_core.ledger.FishingPage.latest = com.cybersicilian.exile_core.ledger.FishingPage.read(p.data().getCompound("fishing"));
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.update(latest);
        };
        BestiaryInit.openBook = LedgerClient::openBestiary;
        Ledger.onGain = LedgerHud::gain;
        Ledger.onNoted = LedgerHud::noted;
        Ledger.onHud = LedgerHud::hud;
        Ledger.onLed = LedgerHud::led;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN.consumeClick()) if (mc.player != null && mc.screen == null) open();
        });
        NeoForge.EVENT_BUS.addListener(LedgerClient::ribbon);
        NeoForge.EVENT_BUS.addListener(LedgerClient::ribbonClick);
        NearbyPanel.init();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new LedgerScreen(latest));
        PacketDistributor.sendToServer(new Ledger.Open());
    }

    /** Called when the Ledger shows its Notes page. */
    static void notesRead() { LedgerHud.notesRead(); }

    /** The Artificer's Bestiary in hand: the Ledger, opened on its Bestiary spread. */
    public static void openBestiary() {
        LedgerScreen.lastSpread = LedgerScreen.Spread.BESTIARY;
        open();
    }

    /** Called when the Ledger shows its Leads page. */
    static void leadsRead() { LedgerHud.leadsRead(); }

    /** Called when the Ledger shows its Places page. */
    static void placesRead() { LedgerHud.placesRead(); }

    // ---- The ribbon on the inventory --------------------------------------------------------------------------

    static final int RIBBON_W = 18, RIBBON_H = 16;

    static int[] ribbonAt(AbstractContainerScreen<?> s) {
        return new int[] {s.getGuiLeft() + s.getXSize() - RIBBON_W - 8, InventoryViews.top(s) - RIBBON_H + 3};
    }

    static void ribbon(ScreenEvent.Render.Post e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int[] at = ribbonAt(s);
        int x = at[0], y = at[1];
        boolean hover = e.getMouseX() >= x && e.getMouseX() < x + RIBBON_W && e.getMouseY() >= y && e.getMouseY() < y + RIBBON_H;
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);
        g.fill(x, y - (hover ? 2 : 0), x + RIBBON_W, y + RIBBON_H, hover ? 0xFF9A3428 : 0xFF8A2A22);
        g.fill(x + 3, y + 3 - (hover ? 2 : 0), x + RIBBON_W - 3, y + 11, 0xFFEADCB8);   // a tiny open book
        g.fill(x + RIBBON_W / 2, y + 3 - (hover ? 2 : 0), x + RIBBON_W / 2 + 1, y + 11, 0xFFB8913E);
        if (LedgerHud.notesUnread || LedgerHud.leadsUnread || LedgerHud.placesUnread) {   // a new note, lead or place: a pale quill dot at the ribbon's foot
            g.fill(x + 1, y + RIBBON_H - 5, x + 5, y + RIBBON_H - 1, 0xFF8C785A);
            g.fill(x + 2, y + RIBBON_H - 4, x + 4, y + RIBBON_H - 2, 0xFFF4E8C8);
        }
        if (LedgerHud.hud.waiting()) {
            g.fill(x + RIBBON_W - 5, y - 1, x + RIBBON_W, y + 4, 0xFF7A5A22);
            g.fill(x + RIBBON_W - 4, y, x + RIBBON_W - 1, y + 3, 0xFFFFD27A);
        }
        pinSlip(g, x - 13, y + 2);
        g.pose().popPose();
        if (hover) {
            g.renderTooltip(Minecraft.getInstance().font, Component.translatable("exile_core.ledger.ribbon", OPEN.getTranslatedKeyMessage()),
                    e.getMouseX(), e.getMouseY());
        }
    }

    /**
     * The pinned lead's next step (#263), sketched faintly on a paper slip tucked beside the ribbon: the item its
     * Leads page draws, at a small size under a wash of paper. No words or numbers; the page has those.
     */
    private static void pinSlip(GuiGraphics g, int x, int y) {
        Ledger.Pin pin = LedgerHud.hud.pin();
        if (pin.none()) return;
        ItemStack sketch = LedgerScreen.sketch(pin.line());
        if (sketch.isEmpty()) return;
        g.fill(x, y, x + 12, y + 12, 0xFFD9C79E);
        g.fill(x + 1, y + 1, x + 11, y + 11, 0xFFEADCB8);
        g.pose().pushPose();
        g.pose().translate(x + 1, y + 1, 0);
        g.pose().scale(0.625f, 0.625f, 1f);
        g.renderFakeItem(sketch, 0, 0);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // over the item: a pale wash, so it reads as a pencil sketch
        g.fill(x + 1, y + 1, x + 11, y + 11, 0x70EADCB8);
        g.pose().popPose();
    }

    static void ribbonClick(ScreenEvent.MouseButtonPressed.Pre e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        if (s == null || e.getButton() != 0) return;
        int[] at = ribbonAt(s);
        if (e.getMouseX() >= at[0] && e.getMouseX() < at[0] + RIBBON_W && e.getMouseY() >= at[1] - 2 && e.getMouseY() < at[1] + RIBBON_H) {
            e.setCanceled(true);
            open();
        }
    }
}
