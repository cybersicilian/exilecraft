package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Drawing for the shop window: vanilla-style panels and slots, and prices as coin icons with counts (Ian: icons,
 * not letters), the same coins the purse shows.
 */
final class ShopDraw {
    static final int PANEL = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, SHADE = 0xFF555555, EDGE = 0xFF000000;
    static final int SLOT = 0xFF8B8B8B, SLOT_DARK = 0xFF373737;
    static final int HOVER = 0xFFB4B4B4, WANTED = 0xFF7FA36B, SOLD_OUT = 0xFF6E5252;
    static final int TEXT = 0xFF404040, COUNT = 0xFFFFFFFF;
    /** A small icon's size: half an item, so 16-pixel art stays crisp. */
    static final int ICON = 8;

    private ShopDraw() {}

    /** One run of a price label: text in a colour, a small item icon, or a gap. */
    record Piece(String text, int color, ItemStack icon, int gap) {
        static Piece text(String t, int color) { return new Piece(t, color, ItemStack.EMPTY, 0); }

        static Piece icon(ItemStack s) { return new Piece("", 0, s, 0); }

        static Piece gap(int px) { return new Piece("", 0, ItemStack.EMPTY, px); }

        int width(Font f) {
            if (gap > 0) return gap;
            return icon.isEmpty() ? f.width(text) : ICON;
        }
    }

    /** The window: grey with a light top-left and dark bottom-right bevel, like vanilla's inventory. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, EDGE);
        g.fill(x, y + 1, x + w, y + h - 1, EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PANEL);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, LIGHT);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, LIGHT);
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, SHADE);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, SHADE);
    }

    /** A sunken slot: dark top-left edge, white bottom-right edge, {@code fill} inside. */
    static void slot(GuiGraphics g, int x, int y, int w, int h, int fill) {
        g.fill(x, y, x + w, y + h, SLOT_DARK);
        g.fill(x + 1, y + 1, x + w, y + h, LIGHT);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    /**
     * An amount as coin icons with counts, largest coin first: a sapphire bead then "1", a topaz bead then "50". At
     * most {@code parts} coins (the tile shows two; the tooltip shows all four).
     */
    static List<Piece> coins(long copper, int parts) {
        List<Piece> out = new ArrayList<>();
        long[] n = units(copper);
        int shown = 0;
        for (int i = 0; i < 4 && shown < parts; i++) {
            if (n[i] == 0 && !(i == 3 && shown == 0)) continue;
            if (shown > 0) out.add(Piece.gap(2));
            ItemStack coin = Purse.coin(Purse.Kind.values()[3 - i], 1);
            if (!coin.isEmpty()) out.add(Piece.icon(coin));
            out.add(Piece.text(Long.toString(n[i]), COUNT));
            shown++;
        }
        return out;
    }

    static int width(Font f, List<Piece> ps) {
        int w = -1;
        for (Piece p : ps) w += p.width(f) + 1;
        return Math.max(0, w);
    }

    /** Draws pieces centred on {@code cx}, shrunk to fit {@code maxW} when they're too wide. */
    static void pieces(GuiGraphics g, Font f, List<Piece> ps, int cx, int y, int maxW) {
        if (ps.isEmpty()) return;
        int w = width(f, ps);
        float scale = Math.min(1F, maxW / (float) w);
        g.pose().pushPose();
        g.pose().translate(cx - w * scale / 2F, y + (1 - scale) * 4F, 0);
        g.pose().scale(scale, scale, 1F);
        draw(g, f, ps, 0, 0);
        g.pose().popPose();
    }

    /** Draws pieces left to right from (x, y), text on the icons' baseline. */
    static void draw(GuiGraphics g, Font f, List<Piece> ps, int x, int y) {
        for (Piece p : ps) {
            if (p.gap > 0) {
                // a gap draws nothing
            } else if (p.icon.isEmpty()) {
                g.drawString(f, p.text, x, y, p.color, true);
            } else {
                g.pose().pushPose();
                g.pose().translate(x, y - 0.5F, 0);
                g.pose().scale(0.5F, 0.5F, 1F);
                g.renderFakeItem(p.icon, 0, 0);
                g.pose().popPose();
            }
            x += p.width(f) + 1;
        }
    }

    private static long[] units(long copper) {
        Coins.Purse p = Coins.split(copper);
        return new long[] {p.diamond(), p.sapphire(), p.topaz(), p.garnet()};
    }
}
