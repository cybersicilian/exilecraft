package com.cybersicilian.exile_core.inventory.client;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Who you are, on a plate over the inventory's top edge, whichever view is open: your name and your level in a cut gem. */
public final class InventoryPlate {
    private static final int H = 15, RAISE = 10, PAD = 8, GEM = 8;

    private InventoryPlate() {}

    public static void init() { NeoForge.EVENT_BUS.addListener(InventoryPlate::draw); }

    private static void draw(ScreenEvent.Render.Post e) {
        AbstractContainerScreen<?> s = InventoryViews.of(e.getScreen());
        LocalPlayer p = Minecraft.getInstance().player;
        if (s == null || p == null) return;
        Font font = Minecraft.getInstance().font;
        GuiGraphics g = e.getGuiGraphics();
        int level = LedgerHud.characterLevel();
        int gem = level > 0 ? 2 * GEM + 5 : 0;
        String name = font.plainSubstrByWidth(Characters.name(p), s.getXSize() - 2 * PAD - gem - 64);
        int w = font.width(name) + 2 * PAD + gem;
        int x = s.getGuiLeft() + (s.getXSize() - w) / 2, y = InventoryViews.top(s) - RAISE;
        g.pose().pushPose();
        g.pose().translate(0, 0, 150);   // over the panel and its slots, under what is carried
        g.fill(x, y, x + w, y + H, DuskArt.opaque(Dusk.EDGE));
        g.fill(x + 1, y + 1, x + w - 1, y + H - 1, DuskArt.opaque(Dusk.LINE));
        g.fill(x + 2, y + 2, x + w - 2, y + H - 2, DuskArt.opaque(Dusk.PANEL));
        g.drawString(font, name, x + PAD, y + 4, DuskArt.opaque(Dusk.HEADING), true);
        if (level > 0) {
            int cx = x + w - PAD - GEM + 1, cy = y + H / 2;
            DuskArt.diamond(g, cx, cy, GEM - 1, DuskArt.opaque(Dusk.LINE));
            DuskArt.diamond(g, cx, cy, GEM - 2, DuskArt.opaque(Dusk.SLOT));
            String n = Integer.toString(level);
            g.drawString(font, n, cx - font.width(n) / 2 + 1, cy - 3, DuskArt.opaque(Dusk.TEXT), true);
        }
        g.pose().popPose();
    }
}
