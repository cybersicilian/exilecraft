package com.cybersicilian.exile_core.recipes.page;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** What a recipe page draws in ink between its things: sprites {@code ledger/recipe/*}, drawn by tools/gui/recipe_sprites.py. */
public enum Plate {
    EMPTY_ARROW("arrow", 24, 17), FULL_ARROW("arrow_full", 24, 17), EMPTY_FLAME("flame", 14, 14), FULL_FLAME("flame_full", 14, 14),
    PLUS("plus", 13, 13), SHAPELESS("shapeless", 9, 8), SLOT("slot", 18, 18), LARGE_SLOT("slot_large", 26, 26), CATALYST("catalyst", 6, 6);

    final ResourceLocation sprite;
    public final int w, h;

    Plate(String name, int w, int h) {
        sprite = ResourceLocation.fromNamespaceAndPath("exile_core", "ledger/recipe/" + name);
        this.w = w;
        this.h = h;
    }

    /** It as a kind's icon, set in the middle of the 16 x 16. */
    public com.cybersicilian.exile_core.recipes.PageKind.Icon icon() { return (g, x, y) -> draw(g, x + (16 - w) / 2, y + (16 - h) / 2); }

    /** The mark on a thing that is needed and not used up: a ring of ink in the corner. */
    public static void catalyst(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        CATALYST.draw(g, x - 1, y - 1);
        g.pose().popPose();
    }

    public void draw(GuiGraphics g, int x, int y) { g.blitSprite(sprite, x, y, w, h); }

    /** The part of it {@code done} of the way along, from the left, or from the foot up when {@code rising}. */
    public void part(GuiGraphics g, int x, int y, float done, boolean rising) {
        int n = Math.round((rising ? h : w) * Math.max(0, Math.min(1, done)));
        if (n <= 0) return;
        if (rising) g.blitSprite(sprite, w, h, 0, h - n, x, y + h - n, w, n);
        else g.blitSprite(sprite, w, h, 0, 0, x, y, n, h);
    }
}
