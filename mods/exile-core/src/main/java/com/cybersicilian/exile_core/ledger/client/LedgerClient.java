package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.bestiary.BestiaryInit;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.page.CorePages;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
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
 * of the HUD plate is {@link LedgerHud}. In a world the pause menu's Options opens the book's back, its settings.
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
            com.cybersicilian.exile_core.ledger.ChartPage.latest = com.cybersicilian.exile_core.ledger.ChartPage.read(p.data().getCompound("chart"));
            com.cybersicilian.exile_core.ledger.HistoryPage.latest = com.cybersicilian.exile_core.ledger.HistoryPage.read(p.data().getCompound("history"));
            com.cybersicilian.exile_core.ledger.TonguesPage.latest = com.cybersicilian.exile_core.ledger.TonguesPage.read(p.data());
            if (Minecraft.getInstance().screen instanceof LedgerScreen s) s.update(latest);
        };
        BestiaryInit.openBook = LedgerClient::openBestiary;
        Ledger.onGain = LedgerHud::gain;
        Ledger.onNoted = LedgerHud::noted;
        Ledger.onHud = LedgerHud::hud;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (OPEN.consumeClick()) if (mc.player != null && mc.screen == null) open();
        });
        NeoForge.EVENT_BUS.addListener(LedgerClient::ribbon);
        NeoForge.EVENT_BUS.addListener(LedgerClient::ribbonClick);
        NearbyPanel.init();
        BodyPlates.init(modBus);
        RecipeKeys.init(modBus);
        RecipeBook.add(CorePages::write);
        NeoForge.EVENT_BUS.addListener(LedgerClient::optionsInBook);
    }

    /** In a world, the pause menu's Options opens the back of the Ledger, where the settings are written. */
    static void optionsInBook(ScreenEvent.Opening e) {
        if (e.getNewScreen() instanceof net.minecraft.client.gui.screens.options.OptionsScreen
                && e.getCurrentScreen() instanceof net.minecraft.client.gui.screens.PauseScreen pause
                && Minecraft.getInstance().player != null) {
            e.setNewScreen(LedgerScreen.settings(pause));
        }
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new LedgerScreen(latest));
        PacketDistributor.sendToServer(new Ledger.Open());
    }

    /** The Ledger open over another screen, which it goes back to when it closes. */
    static LedgerScreen over(Screen parent) {
        LedgerScreen s = LedgerScreen.over(parent);
        Minecraft.getInstance().setScreen(s);
        PacketDistributor.sendToServer(new Ledger.Open());
        return s;
    }

    /** Called when the Ledger shows its Diary. */
    static void notesRead() { LedgerHud.notesRead(); }

    /** The Artificer's Bestiary in hand: the Ledger, opened on its Bestiary spread. */
    public static void openBestiary() {
        LedgerScreen.lastSpread = LedgerScreen.Spread.BESTIARY;
        open();
    }

    /** The Bestiary the server last sent with the Ledger's pages; empty until it has sent any. */
    public static com.cybersicilian.exile_core.bestiary.BestiaryView bestiary() {
        LedgerView view = latest;
        return view == null ? com.cybersicilian.exile_core.bestiary.BestiaryView.EMPTY : view.bestiary();
    }

    /** Asks the server for the Ledger's pages without opening the book, for in-world devices that show them. */
    public static void requestPages() {
        PacketDistributor.sendToServer(new Ledger.Open());
    }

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
        if (LedgerHud.notesUnread || LedgerHud.placesUnread) {   // a new note or place: a pale quill dot at the ribbon's foot
            g.fill(x + 1, y + RIBBON_H - 5, x + 5, y + RIBBON_H - 1, 0xFF8C785A);
            g.fill(x + 2, y + RIBBON_H - 4, x + 4, y + RIBBON_H - 2, 0xFFF4E8C8);
        }
        if (LedgerHud.hud.waiting()) {
            g.fill(x + RIBBON_W - 5, y - 1, x + RIBBON_W, y + 4, 0xFF7A5A22);
            g.fill(x + RIBBON_W - 4, y, x + RIBBON_W - 1, y + 3, 0xFFFFD27A);
        }
        g.pose().popPose();
        if (hover) {
            g.renderTooltip(Minecraft.getInstance().font, Component.translatable("exile_core.ledger.ribbon", OPEN.getTranslatedKeyMessage()),
                    e.getMouseX(), e.getMouseY());
        }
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
