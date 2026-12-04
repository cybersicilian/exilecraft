package com.cybersicilian.exile_core.ui.client;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * A slot you don't have yet, shown in its place and blocked out: the well filled level with the panel's parchment and
 * hatched, so every slot you can grow into is visible and none reads as usable. One look for the inventory's pack
 * rows, its accessory places, your own grid's other cells, and locked rows in any screen. The sprite is drawn by
 * {@code tools/gui/kit_textures.py}.
 */
public final class BlockedSlot {
    public static final ResourceLocation SPRITE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "inventory/blocked");

    private BlockedSlot() {}

    /** Blocks out the slot whose item sits at x, y (its well is one pixel further out on each side). */
    public static void draw(GuiGraphics g, int x, int y) {
        g.blitSprite(SPRITE, x - 1, y - 1, 18, 18);
    }

    /** Whether the point is over the slot whose item sits at x, y. */
    public static boolean over(int x, int y, double px, double py) {
        return px >= x - 1 && px < x + 17 && py >= y - 1 && py < y + 17;
    }
}
