package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.pageW;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Where a Ledger page draws and how it answers: the two pages' left edges, the writing area's top and bottom, the
 * mouse, the hotspot list and the line back to the server. Every page class takes one of these, and so does a page
 * another mod adds ({@link LedgerPages}).
 */
public record LedgerCtx(GuiGraphics g, Font font, LedgerView view, int lx, int rx, int top, int bottom, int mouseX, int mouseY,
                 BestiaryPage.Hot hot, BiConsumer<Ledger.Action, String> send) {
    /** The width a page writes in: its column less a small margin. */
    public static int w() { return pageW() - 6; }

    public void text(Component c, int x, int y, int colour) { LedgerInk.text(g, font, c, x, y, colour); }

    public void right(String s, int xRight, int y, int colour) { LedgerInk.right(g, font, s, xRight, y, colour); }

    public int wrap(Component c, int x, int y, int colour) { return LedgerInk.wrap(g, font, c, x, y, w(), colour); }

    public void header(Component c, int x) { header(c, x, top); }

    public void header(Component c, int x, int y) { LedgerInk.header(g, font, c, x, y); }

    static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }
}
