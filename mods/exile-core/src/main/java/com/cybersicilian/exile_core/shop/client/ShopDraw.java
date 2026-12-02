package com.cybersicilian.exile_core.shop.client;

import com.cybersicilian.exile.rules.Coins;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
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

    private ShopDraw() {}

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
            if (!coin.isEmpty()) out.add(Piece.small(coin));
            out.add(Piece.text(Long.toString(n[i]), COUNT));
            shown++;
        }
        return out;
    }

    /** A tooltip line that ends in coins drawn as icons: "Price: [gold] 1 [silver] 50", every coin unit it holds. */
    static IconLine coinLine(Component label, long copper, int color) {
        List<Piece> ps = new ArrayList<>();
        ps.add(Piece.text(label, color));
        ps.add(Piece.gap(2));
        ps.addAll(coins(copper, 4));
        return new IconLine(ps);
    }

    /** Draws pieces centred on {@code cx}, shrunk to fit {@code maxW} when they're too wide. */
    static void pieces(GuiGraphics g, Font f, List<Piece> ps, int cx, int y, int maxW) {
        if (ps.isEmpty()) return;
        int w = IconLine.width(f, ps);
        float scale = Math.min(1F, maxW / (float) w);
        g.pose().pushPose();
        g.pose().translate(cx - w * scale / 2F, y + (1 - scale) * 4F, 0);
        g.pose().scale(scale, scale, 1F);
        IconLine.draw(g, f, ps, 0, 0);
        g.pose().popPose();
    }

    private static long[] units(long copper) {
        Coins.Purse p = Coins.split(copper);
        return new long[] {p.diamond(), p.sapphire(), p.topaz(), p.garnet()};
    }
}
