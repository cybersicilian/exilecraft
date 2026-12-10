package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.inventory.InventoryLayout;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The Ledger on the inventory: a button with the shut book, over your own grid's result, that opens it where you left
 * it; closing the book goes back to the inventory. A gilt gem in its top corner while a level-up waits to be chosen, a
 * pale one at its foot for an unread note or place, both said in its tooltip. Exile's inventory and a worn backpack's
 * place their own; here it joins vanilla's inventory and creative's inventory tab.
 */
public final class LedgerButton extends AbstractButton {
    public static final int W = 18, H = 16;
    private static final ResourceLocation PLAIN = dusk("button"), LIT = dusk("button_hover"), BOOK = LedgerScreen.sprite("book");
    /** On creative's inventory tab, over the slot that destroys things. */
    private static final int CREATIVE_X = 172, CREATIVE_Y = 6;

    private Component said;

    public LedgerButton(int x, int y) {
        super(x, y, W, H, Component.translatable("exile_core.ledger.title"));
    }

    private static ResourceLocation dusk(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "dusk/" + name);
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof CreativeModeInventoryScreen s) e.addListener(on(s, CREATIVE_X, CREATIVE_Y));
            else if (e.getScreen() instanceof InventoryScreen s) e.addListener(on(s, InventoryLayout.LEDGER_X, InventoryLayout.LEDGER_Y));
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre e) -> {   // creative changes tabs without a new screen
            if (!(e.getScreen() instanceof CreativeModeInventoryScreen s)) return;
            for (GuiEventListener l : s.children()) if (l instanceof LedgerButton b) b.visible = s.isInventoryOpen();
        });
    }

    private static LedgerButton on(AbstractContainerScreen<?> s, int x, int y) {
        return new LedgerButton(s.getGuiLeft() + x, s.getGuiTop() + y);
    }

    @Override
    public void onPress() { LedgerClient.over(Minecraft.getInstance().screen); }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
        boolean lit = isHoveredOrFocused();
        if (lit) name();
        int x = getX(), y = getY();
        g.blitSprite(lit ? LIT : PLAIN, x, y, W, H);
        g.blitSprite(BOOK, x + (W - 16) / 2, y + (H - 16) / 2, 16, 16);
        if (LedgerHud.hud.waiting()) gem(g, x + W - 3, y + 2, Dusk.GILT_HI);
        if (unread()) gem(g, x + 2, y + H - 3, Dusk.TEXT);
    }

    private static boolean unread() { return LedgerHud.notesUnread || LedgerHud.placesUnread; }

    private static void gem(GuiGraphics g, int cx, int cy, int rgb) {
        DuskArt.diamond(g, cx, cy, 2, DuskArt.opaque(Dusk.EDGE));
        DuskArt.diamond(g, cx, cy, 1, DuskArt.opaque(rgb));
    }

    /** The book and its key, and what each gem on it means. */
    private void name() {
        MutableComponent words = Component.translatable("exile_core.ledger.button", LedgerClient.OPEN.getTranslatedKeyMessage());
        if (LedgerHud.hud.waiting()) words.append("\n").append(Component.translatable("exile_core.ledger.drafts_waiting", LedgerHud.hud.drafts()));
        if (unread()) words.append("\n").append(Component.translatable("exile_core.ledger.unread"));
        if (words.equals(said)) return;
        said = words;
        setTooltip(Tooltip.create(words));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
}
